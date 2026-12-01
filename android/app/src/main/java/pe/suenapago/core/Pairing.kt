package pe.suenapago.core

import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Vinculación entre Emisor y Bocina.
 *
 * Un "código de vinculación" de 120 bits (24 caracteres base32) sirve para dos cosas:
 *  - derivar el canal (topic) donde el emisor publica y las bocinas escuchan;
 *  - derivar la llave AES-256-GCM con la que se cifra cada evento.
 * El servidor relay nunca ve montos ni nombres: solo bytes cifrados.
 */
data class Pairing(val code: String, val server: String) {

    val topic: String by lazy { "sp" + sha256Hex("suenapago-topic-v1|$code").take(40) }

    private val key: ByteArray by lazy { sha256("suenapago-key-v1|$code".toByteArray()) }

    fun encrypt(plain: String): String {
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        val out = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64Url.encode(iv + out)
    }

    /** null si el mensaje no fue cifrado con este código (otro emisor, basura, manipulado). */
    fun decrypt(payload: String): String? = try {
        val bytes = Base64Url.decode(payload.trim())
        if (bytes.size < 12 + 16) null else {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, bytes, 0, 12))
            String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
        }
    } catch (e: Exception) {
        null
    }

    fun toUri(): String = "suenapago://pair?c=$code&s=" + URLEncoder.encode(server, "UTF-8")

    /** "ABCD-EFGH-…" para leerlo o dictarlo. */
    fun displayCode(): String = code.chunked(4).joinToString("-")

    companion object {
        const val DEFAULT_SERVER = "https://ntfy.sh"
        private const val CODE_LEN = 24
        private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
        private val random = SecureRandom()

        fun generate(server: String = DEFAULT_SERVER): Pairing {
            val sb = StringBuilder()
            repeat(CODE_LEN) { sb.append(ALPHABET[random.nextInt(ALPHABET.length)]) }
            return Pairing(sb.toString(), normalizeServer(server))
        }

        /** Acepta el contenido del QR o el código escrito a mano (con o sin guiones/espacios). */
        fun parse(input: String, fallbackServer: String = DEFAULT_SERVER): Pairing? {
            val text = input.trim()
            if (text.startsWith("suenapago://", ignoreCase = true)) {
                val query = text.substringAfter('?', "")
                val params = query.split('&').mapNotNull {
                    val i = it.indexOf('=')
                    if (i <= 0) null else it.substring(0, i) to URLDecoder.decode(it.substring(i + 1), "UTF-8")
                }.toMap()
                val code = cleanCode(params["c"] ?: return null) ?: return null
                return Pairing(code, normalizeServer(params["s"] ?: fallbackServer))
            }
            val code = cleanCode(text) ?: return null
            return Pairing(code, normalizeServer(fallbackServer))
        }

        fun cleanCode(raw: String): String? {
            val c = raw.uppercase()
                .replace('0', 'O').replace('1', 'I').replace('8', 'B')
                .filter { it in ALPHABET }
            return if (c.length == CODE_LEN) c else null
        }

        fun normalizeServer(raw: String): String {
            var s = raw.trim().trimEnd('/')
            if (s.isEmpty()) return DEFAULT_SERVER
            if (!s.startsWith("http://") && !s.startsWith("https://")) s = "https://$s"
            return s
        }

        private fun sha256(b: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(b)
        fun sha256Hex(s: String): String = sha256(s.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}

/** Base64 URL-safe sin depender de android.util (para que funcione en tests JVM). */
object Base64Url {
    fun encode(b: ByteArray): String = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(b)
    fun decode(s: String): ByteArray = java.util.Base64.getUrlDecoder().decode(s)
}
