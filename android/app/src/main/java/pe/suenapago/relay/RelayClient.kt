package pe.suenapago.relay

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import pe.suenapago.core.Pairing
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/**
 * Cliente del relay, compatible con el protocolo de ntfy (https://ntfy.sh, código abierto y autoalojable).
 *
 *  - Publicar: POST {servidor}/{topic} con el evento cifrado como cuerpo.
 *  - Escuchar: GET  {servidor}/{topic}/json?since=… — flujo de líneas JSON que queda abierto.
 *
 * El contenido va cifrado con AES-GCM (ver [Pairing]); el servidor solo ve texto ilegible.
 */
object RelayClient {

    private const val TAG = "RelayClient"

    private val publishHttp = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    // ntfy manda "keepalive" cada ~45 s; si en 100 s no llega nada, la conexión está muerta.
    private val streamHttp = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(100, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    /** Publica un evento ya serializado. Lanza IOException si falla (para reintentar). */
    suspend fun publish(pairing: Pairing, plainJson: String) = withContext(Dispatchers.IO) {
        val body = pairing.encrypt(plainJson).toRequestBody("text/plain".toMediaType())
        val req = Request.Builder()
            .url("${pairing.server}/${pairing.topic}")
            .post(body)
            .build()
        publishHttp.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Relay respondió ${resp.code}")
        }
    }

    sealed interface StreamEvent {
        data object Connected : StreamEvent
        data class Message(val id: String, val time: Long, val plainJson: String) : StreamEvent
        data class Disconnected(val reason: String, val retryInMs: Long) : StreamEvent
    }

    /**
     * Mantiene la suscripción abierta para siempre, reconectando con espera creciente.
     * Termina solo cuando se cancela la corrutina.
     */
    suspend fun listen(
        pairing: Pairing,
        sinceId: () -> String?,
        onEvent: suspend (StreamEvent) -> Unit,
    ) = withContext(Dispatchers.IO) {
        var backoff = 2_000L
        while (coroutineContext.isActive) {
            val since = sinceId()?.let { "since=$it" } ?: "since=2m"
            val req = Request.Builder()
                .url("${pairing.server}/${pairing.topic}/json?$since")
                .get()
                .build()
            val call = streamHttp.newCall(req)
            // La lectura es bloqueante: al cancelar la corrutina hay que cortar la llamada HTTP.
            val cancelHook = coroutineContext[Job]?.invokeOnCompletion { call.cancel() }
            val reason: String = try {
                call.execute().use { resp ->
                    if (!resp.isSuccessful) {
                        "HTTP ${resp.code}"
                    } else {
                        onEvent(StreamEvent.Connected)
                        backoff = 2_000L
                        val source = resp.body!!.source()
                        while (coroutineContext.isActive) {
                            val line = source.readUtf8Line() ?: break
                            if (line.isBlank()) continue
                            val o = runCatching { JSONObject(line) }.getOrNull() ?: continue
                            if (o.optString("event") != "message") continue
                            val plain = pairing.decrypt(o.optString("message")) ?: continue
                            onEvent(StreamEvent.Message(o.optString("id"), o.optLong("time") * 1000, plain))
                        }
                        "El servidor cerró la conexión"
                    }
                }
            } catch (e: CancellationException) {
                call.cancel()
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Stream caído", e)
                e.message ?: e.javaClass.simpleName
            } finally {
                cancelHook?.dispose()
            }
            if (!coroutineContext.isActive) break
            onEvent(StreamEvent.Disconnected(reason, backoff))
            delay(backoff)
            backoff = (backoff * 2).coerceAtMost(30_000L)
        }
    }
}
