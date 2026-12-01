package pe.suenapago.core

/**
 * Resultado de leer el texto de una notificación de Yape.
 *
 * El texto exacto de Yape no está documentado públicamente, así que los patrones
 * son tolerantes y se validan con el modo Diagnóstico (captura de notificaciones reales).
 */
sealed interface ParseResult {
    /** Ingreso confirmado: alguien te envió dinero. */
    data class Payment(val amountCents: Long, val sender: String, val securityCode: String?) : ParseResult

    /** Android ocultó el contenido (notificación "sensible" en Android 15+). Sabemos que es Yape, no el monto. */
    data object HiddenContent : ParseResult

    /** Es de Yape pero no es un ingreso (solicitud de cobro, pago que tú hiciste, promoción...). */
    data class Ignored(val reason: String) : ParseResult

    /** No coincide con ningún patrón conocido. */
    data object Unknown : ParseResult
}

object YapeParser {

    /**
     * Monto en soles: "S/ 5", "S/ 0.20", "S/ .50", "S/12,5", "S/ 1500", "S/ 1,250.00", "PEN 20.00".
     * Antes "S/ 1500" se cortaba en "150": ahora se toman todos los dígitos y se exige que el
     * número termine ahí (?!\d).
     */
    private const val AMOUNT = """(?:S\s*/\.?|PEN)\s*((?:\d+(?:[.,]\d{3})*)(?:[.,]\d{1,2})?(?!\d)|[.,]\d{1,2}(?!\d))"""
    /**
     * Nombre de quien yapea. Formato real visto en Yape 3.70 (nov. 2026):
     * "Carlos Fal* te envió…" (nombre + 3 letras del apellido + asterisco) o el nombre completo.
     * Antes no se aceptaba el "*" y esos avisos no se reconocían.
     */
    private const val NAME = """([\p{L}][\p{L}\p{M}.'*\- ]{0,60}?)"""

    /** "Daniela Tor te envió un pago por S/ 5" · "Daniela Tor te yapeó S/ 5" */
    private val SENT_TO_YOU = Regex(
        """$NAME\s+te\s+(?:ha\s+)?(?:envi(?:[oó]|ado)|yape(?:[oó]|ado)|transfiri[oó]|transferido|pag(?:[oó]|ado))(?:\s+un\s+(?:pago|yape|yapeo))?\s+(?:por\s+|de\s+)?$AMOUNT""",
        RegexOption.IGNORE_CASE
    )

    /** "Recibiste un yapeo de S/ 5 de Daniela Tor" · "Recibiste S/ 5.00 de Daniela Tor" */
    private val RECEIVED_FROM = Regex(
        """recibiste\s+(?:un\s+(?:pago|yape|yapeo)\s+)?(?:de\s+|por\s+)?$AMOUNT\s+de\s+$NAME(?=$|[.,;:!|\n]|\s+(?:el|con|c[oó]d))""",
        RegexOption.IGNORE_CASE
    )

    /** "Recibiste un yapeo de Daniela Tor por S/ 5" */
    private val RECEIVED_FROM_NAME_FIRST = Regex(
        """recibiste\s+un\s+(?:pago|yape|yapeo)\s+de\s+$NAME\s+por\s+$AMOUNT""",
        RegexOption.IGNORE_CASE
    )

    private val SECURITY_CODE = Regex(
        """c[oó]d(?:igo|\.)?\s*(?:de\s*)?(?:seguridad|verificaci[oó]n)\s*(?:es)?\s*:?\s*(\d{3})\b""",
        RegexOption.IGNORE_CASE
    )

    /** Textos que indican que NO es dinero entrando. Se revisan antes que los patrones de pago. */
    private val NOT_INCOME = listOf(
        Regex("""te\s+solicit|solicitud\s+de\s+(?:pago|cobro|yape)|te\s+(?:pide|cobra)|te\s+est[aá]\s+(?:pidiendo|cobrando)""", RegexOption.IGNORE_CASE) to "solicitud de pago",
        Regex("""\byapeaste\b|\benviaste\b|\bpagaste\b|\btransferiste\b""", RegexOption.IGNORE_CASE) to "pago realizado por ti",
    )

    private val HIDDEN = Regex(
        """sensitive\s+notification\s+content\s+hidden|notification\s+content\s+hidden|^\s*content\s+hidden\s*$|contenido\s+(?:de\s+la\s+notificaci[oó]n\s+)?(?:sensible\s+)?oculto|se\s+ocult[oó]\s+el\s+contenido|notificaci[oó]n\s+sensible""",
        RegexOption.IGNORE_CASE
    )

    private val LEADING_NOISE = Regex(
        """^(?:.*?\byape\b\s*!?\s*[:.\-|]*\s*)?(?:confirmaci[oó]n\s+de\s+pago\s*[:.\-|]*\s*)?(?:yape\s*!?\s*[:.\-|]*\s*)?""",
        RegexOption.IGNORE_CASE
    )

    fun parse(raw: String?): ParseResult {
        val text = normalize(raw)
        if (text.isEmpty()) return ParseResult.Unknown
        if (HIDDEN.containsMatchIn(text)) return ParseResult.HiddenContent
        NOT_INCOME.firstOrNull { it.first.containsMatchIn(text) }?.let { return ParseResult.Ignored(it.second) }

        val code = SECURITY_CODE.find(text)?.groupValues?.get(1)

        SENT_TO_YOU.find(text)?.let { m ->
            return build(name = m.groupValues[1], amount = m.groupValues[2], code = code)
        }
        RECEIVED_FROM_NAME_FIRST.find(text)?.let { m ->
            return build(name = m.groupValues[1], amount = m.groupValues[2], code = code)
        }
        RECEIVED_FROM.find(text)?.let { m ->
            return build(name = m.groupValues[2], amount = m.groupValues[1], code = code)
        }
        return ParseResult.Unknown
    }

    private fun build(name: String, amount: String, code: String?): ParseResult {
        val cents = parseAmountCents(amount) ?: return ParseResult.Unknown
        if (cents <= 0) return ParseResult.Unknown
        return ParseResult.Payment(cents, cleanName(name), code)
    }

    internal fun normalize(raw: String?): String =
        (raw ?: "").replace(' ', ' ').replace(Regex("""\s+"""), " ").trim()

    internal fun cleanName(raw: String): String {
        var n = raw.trim()
        // El título y el cuerpo se concatenan; quita prefijos como "Confirmación de Pago Yape!"
        n = n.replace(LEADING_NOISE, "")
        // "Carlos Fal*" → "Carlos Fal": el asterisco no se dice ni se muestra.
        n = n.replace("*", "")
        n = n.trim(' ', '.', ',', ':', '-', '|', '!')
        if (n.isEmpty()) return "alguien"
        return n.split(' ').filter { it.isNotBlank() }.joinToString(" ") { w ->
            if (w.length <= 1) w.uppercase()
            else w.first().uppercase() + w.substring(1).lowercase()
        }
    }

    /**
     * "5" → 500 · "12.50" → 1250 · "12,5" → 1250 · "1,250.00" → 125000 · "1.250,00" → 125000 · "1 250" → 125000
     */
    internal fun parseAmountCents(raw: String): Long? {
        val s = raw.trim().replace(" ", "")
        if (s.isEmpty()) return null
        val lastDot = s.lastIndexOf('.')
        val lastComma = s.lastIndexOf(',')
        val decimalSep: Char? = when {
            lastDot >= 0 && lastComma >= 0 -> if (lastDot > lastComma) '.' else ','
            lastDot >= 0 -> if (s.length - lastDot - 1 in 1..2) '.' else null
            lastComma >= 0 -> if (s.length - lastComma - 1 in 1..2) ',' else null
            else -> null
        }
        val (intPart, fracPart) = if (decimalSep != null) {
            val idx = s.lastIndexOf(decimalSep)
            s.substring(0, idx) to s.substring(idx + 1)
        } else s to ""
        val intDigits = intPart.filter { it.isDigit() }
        if (intDigits.isEmpty() && fracPart.isEmpty()) return null
        val soles = intDigits.ifEmpty { "0" }.toLongOrNull() ?: return null
        val cents = when (fracPart.length) {
            0 -> 0L
            1 -> fracPart.toLong() * 10
            else -> fracPart.take(2).toLong()
        }
        return soles * 100 + cents
    }
}
