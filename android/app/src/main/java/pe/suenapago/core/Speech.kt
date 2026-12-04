package pe.suenapago.core

/** Cómo se arma la frase que dice la bocina. */
enum class SpeechTemplate(val label: String) {
    FULL("Recibiste un Yape de 5 soles de Michael"),
    SHORT("Yape de Michael, 5 soles"),
    AMOUNT_ONLY("5 soles por Yape"),
}

/** Qué parte del nombre de quien yapea se dice en voz alta. */
enum class NameMode(val label: String) {
    FIRST("Solo nombre"),
    FULL("Nombre y apellido"),
    NONE("No decir el nombre"),
}

data class SpeechOptions(
    val template: SpeechTemplate = SpeechTemplate.FULL,
    val nameMode: NameMode = NameMode.FULL,
    val sayCode: Boolean = false,
    /** Frase propia con huecos {monto} y {nombre}. Vacía = se usa la plantilla de arriba. */
    val custom: String = "",
)

object Speech {

    /** Cuántas veces como máximo se repite un anuncio. */
    const val MAX_REPEAT = 3

    /** 500 → "5 soles" · 100 → "un sol" · 1250 → "12 soles con 50 céntimos" · 50 → "50 céntimos" */
    fun amountWords(cents: Long): String {
        val soles = cents / 100
        val cts = cents % 100
        val solesPart = when (soles) {
            0L -> ""
            1L -> "un sol"
            else -> "$soles soles"
        }
        val ctsPart = when (cts) {
            0L -> ""
            1L -> "un céntimo"
            else -> "$cts céntimos"
        }
        return when {
            solesPart.isEmpty() && ctsPart.isEmpty() -> "0 soles"
            solesPart.isEmpty() -> ctsPart
            ctsPart.isEmpty() -> solesPart
            else -> "$solesPart con $ctsPart"
        }
    }

    /** "Daniela Tor" → "Daniela" (FIRST) · "Daniela Tor" (FULL) · null (NONE). */
    fun spokenName(sender: String, mode: NameMode): String? {
        val clean = sender.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        if (mode == NameMode.NONE || clean.isEmpty()) return null
        return if (mode == NameMode.FIRST) clean.first() else clean.joinToString(" ")
    }

    fun phraseFor(cents: Long, sender: String, code: String?, opts: SpeechOptions): String {
        val amount = amountWords(cents)
        val name = spokenName(sender, opts.nameMode)
        val base = if (opts.custom.isNotBlank()) fillCustom(opts.custom, amount, name) else when (opts.template) {
            SpeechTemplate.FULL ->
                if (name != null) "Recibiste un Yape de $amount de $name" else "Recibiste un Yape de $amount"
            SpeechTemplate.SHORT ->
                if (name != null) "Yape de $name, $amount" else "Yape, $amount"
            SpeechTemplate.AMOUNT_ONLY -> "$amount por Yape"
        }
        return if (opts.sayCode && !code.isNullOrBlank()) {
            "$base. Código ${code.toCharArray().joinToString(" ")}"
        } else base
    }

    const val SLOT_AMOUNT = "{monto}"
    const val SLOT_NAME = "{nombre}"

    /** Rellena los huecos de la frase propia; lo demás se dice tal cual. Sin nombre, el hueco se omite. */
    fun fillCustom(template: String, amount: String, name: String?): String =
        template.replace(SLOT_AMOUNT, amount, ignoreCase = true)
            .replace(SLOT_NAME, name ?: "", ignoreCase = true)
            .replace(Regex("\\s+"), " ").trim()

    const val HIDDEN_PHRASE = "Recibiste un nuevo Yape"
    const val TEST_PHRASE = "Prueba de SuenaPago. La bocina está funcionando."

    /** "S/ 12.50" para mostrar en pantalla. */
    fun money(cents: Long): String {
        val soles = cents / 100
        val cts = (cents % 100).toString().padStart(2, '0')
        val grouped = soles.toString().reversed().chunked(3).joinToString(",").reversed()
        return "S/ $grouped.$cts"
    }
}
