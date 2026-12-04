package pe.suenapago.speech

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Voz en la nube (estilo ElevenLabs): la persona pone su propia clave y el identificador de la voz
 * que quiera. La app no trae ni distribuye ninguna voz: solo pide el audio y lo guarda en caché
 * para que la misma frase no se vuelva a pedir (más rápido, sin internet y sin gasto repetido).
 *
 * Nunca escribe la clave en el registro. Si falla, devuelve null y el llamador usa la voz del celular.
 */
object CloudVoice {
    private const val MAX_CACHE_FILES = 120
    private const val CONNECT_MS = 4_000
    private const val READ_MS = 8_000
    /** Tras quedarse sin créditos, cuánto esperar antes de volver a probar la voz en la nube. */
    private const val PAUSA_MS = 15 * 60_000L
    @Volatile private var pausaHasta = 0L

    /** Último motivo de fallo, para mostrarlo en Ajustes (sin datos sensibles). */
    @Volatile var lastError: String? = null
        private set

    private fun dir(ctx: Context) = File(ctx.cacheDir, "voz").apply { mkdirs() }

    private fun key(voiceId: String, text: String): String =
        MessageDigest.getInstance("SHA-256").digest("$voiceId|$text".toByteArray())
            .joinToString("") { "%02x".format(it) }.take(40)

    /** Saca el código de una voz de Fish Audio: acepta el código solo, fish.audio/m/<código> o …?modelId=<código>. */
    internal fun fishId(raw: String): String {
        val t = raw.trim()
        Regex("[?&]modelId=([0-9a-fA-F]+)").find(t)?.let { return it.groupValues[1] }
        return t.substringBefore('?').trimEnd('/').substringAfterLast('/')
    }

    /** Audio ya guardado de [text], o null. */
    fun cached(ctx: Context, voiceId: String, text: String): File? =
        File(dir(ctx), key(voiceId, text) + ".mp3").takeIf { it.length() > 0 }?.also { it.setLastModified(System.currentTimeMillis()) }

    /** Devuelve el audio de [text]: de la caché o pidiéndolo. Bloquea: llamar fuera del hilo principal. */
    fun fetch(ctx: Context, fish: Boolean, apiKey: String, voiceRaw: String, text: String): File? {
        // Con Fish Audio se puede pegar el enlace de la voz (fish.audio/m/…): se toma el identificador.
        val voiceId = if (fish) fishId(voiceRaw) else voiceRaw
        cached(ctx, voiceId, text)?.let { lastError = null; return it }
        // Sin créditos o clave mala: no se insiste en cada Yape (sería esperar en vano); se usa la voz
        // del celular y se vuelve a intentar pasado un rato, por si recargaste créditos.
        if (System.currentTimeMillis() < pausaHasta) return null
        val out = File(dir(ctx), key(voiceId, text) + ".mp3")
        return try {
            val url = URL(if (fish) "https://api.fish.audio/v1/tts"
                else "https://api.elevenlabs.io/v1/text-to-speech/${java.net.URLEncoder.encode(voiceId, "UTF-8")}?output_format=mp3_44100_64")
            val c = url.openConnection() as HttpURLConnection
            c.requestMethod = "POST"
            c.connectTimeout = CONNECT_MS; c.readTimeout = READ_MS
            c.doOutput = true
            if (fish) c.setRequestProperty("Authorization", "Bearer $apiKey") else c.setRequestProperty("xi-api-key", apiKey)
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("Accept", "audio/mpeg")
            val body = (if (fish) JSONObject().put("text", text).put("reference_id", voiceId).put("format", "mp3")
                else JSONObject().put("text", text).put("model_id", "eleven_multilingual_v2")).toString()
            c.outputStream.use { it.write(body.toByteArray()) }
            val code = c.responseCode
            if (code !in 200..299) {
                lastError = when (code) {
                    401, 403 -> "La clave no es válida"
                    402 -> "Se acabaron los créditos del servicio de voz"
                    404, 422 -> "No se encontró esa voz"
                    429 -> "Se acabó el límite de tu plan"
                    else -> "El servicio respondió con error $code"
                }
                if (code == 401 || code == 402 || code == 403 || code == 429) pausaHasta = System.currentTimeMillis() + PAUSA_MS
                c.disconnect()
                return null
            }
            val tmp = File(out.path + ".tmp")
            c.inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
            c.disconnect()
            if (tmp.length() == 0L || !tmp.renameTo(out)) { tmp.delete(); lastError = "Audio vacío"; return null }
            lastError = null
            pausaHasta = 0L
            trim(ctx)
            out
        } catch (e: Exception) {
            lastError = "Sin conexión con el servicio de voz"
            null
        }
    }

    private fun trim(ctx: Context) {
        val files = dir(ctx).listFiles { f -> f.extension == "mp3" } ?: return
        if (files.size <= MAX_CACHE_FILES) return
        files.sortedBy { it.lastModified() }.take(files.size - MAX_CACHE_FILES).forEach { it.delete() }
    }

    fun clearCache(ctx: Context) { dir(ctx).listFiles()?.forEach { it.delete() } }

    fun cacheCount(ctx: Context): Int = dir(ctx).listFiles { f -> f.extension == "mp3" }?.size ?: 0
}
