package pe.suenapago.core

import org.json.JSONObject

/** Lo que viaja (cifrado) del Emisor a las Bocinas. */
data class WireEvent(
    val type: Type,
    val id: String,
    val ts: Long,
    val device: String = "",
    val amountCents: Long = 0,
    val sender: String = "",
    val code: String? = null,
) {
    enum class Type(val wire: String) {
        PAYMENT("pay"), HIDDEN("hidden"), TEST("test"), HEARTBEAT("hb");

        companion object {
            fun of(s: String?): Type? = entries.firstOrNull { it.wire == s }
        }
    }

    fun toJson(): String = JSONObject().apply {
        put("v", 1)
        put("t", type.wire)
        put("id", id)
        put("ts", ts)
        if (device.isNotEmpty()) put("d", device)
        if (type == Type.PAYMENT) {
            put("a", amountCents)
            put("n", sender)
            if (code != null) put("c", code)
        }
    }.toString()

    companion object {
        fun fromJson(s: String): WireEvent? = try {
            val o = JSONObject(s)
            val type = Type.of(o.optString("t")) ?: throw IllegalArgumentException("tipo")
            WireEvent(
                type = type,
                id = o.getString("id"),
                ts = o.getLong("ts"),
                device = o.optString("d", ""),
                amountCents = o.optLong("a", 0),
                sender = o.optString("n", ""),
                code = if (o.has("c")) o.getString("c") else null,
            )
        } catch (e: Exception) {
            null
        }
    }
}
