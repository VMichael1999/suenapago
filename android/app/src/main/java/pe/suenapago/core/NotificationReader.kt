package pe.suenapago.core

/** Todas las partes de texto de un aviso de Android (sin depender de Android, para probarlo). */
data class NotificationParts(
    val title: String = "",
    val text: String = "",
    val big: String = "",
    val sub: String = "",
    /** InboxStyle: una línea por mensaje. */
    val lines: List<String> = emptyList(),
    /** MessagingStyle: un texto por mensaje. */
    val messages: List<String> = emptyList(),
    val ticker: String = "",
) {
    val main: String get() = big.ifEmpty { text }
}

object NotificationReader {

    /** Lee un trozo de texto; si no trae el nombre, prueba anteponiendo el título del aviso. */
    private fun parsePiece(title: String, piece: String): ParseResult {
        val alone = YapeParser.parse(piece)
        if (alone is ParseResult.Payment || alone is ParseResult.Ignored || alone == ParseResult.HiddenContent) return alone
        return if (title.isBlank()) alone else YapeParser.parse("$title $piece")
    }

    /**
     * Todos los pagos que contiene el aviso, en su estado actual, y el resultado que lo resume.
     * Un aviso agrupado ("2 pagos recibidos") trae una línea por pago en textLines, en mensajes
     * o en el texto largo separado por saltos de línea.
     */
    fun paymentsIn(p: NotificationParts): Pair<List<ParseResult.Payment>, ParseResult> {
        val sources = listOf(p.lines, p.messages, p.main.split('\n').map { it.trim() }.filter { it.isNotEmpty() })
        for (src in sources) {
            val pays = src.map { parsePiece(p.title, it) }.filterIsInstance<ParseResult.Payment>()
            if (pays.isNotEmpty()) return pays to pays.first()
        }
        // Sin pagos línea por línea: el aviso completo (texto + subtexto), luego el ticker.
        val whole = parsePiece(p.title, listOf(p.main, p.sub).filter { it.isNotBlank() }.joinToString(" "))
        if (whole is ParseResult.Payment) return listOf(whole) to whole
        val tick = if (p.ticker.isNotBlank()) parsePiece(p.title, p.ticker) else ParseResult.Unknown
        if (tick is ParseResult.Payment) return listOf(tick) to tick
        val hidden = listOf(p.title, p.main, p.ticker).any { YapeParser.parse(it) == ParseResult.HiddenContent }
        return emptyList<ParseResult.Payment>() to (if (hidden) ParseResult.HiddenContent else whole)
    }
}
