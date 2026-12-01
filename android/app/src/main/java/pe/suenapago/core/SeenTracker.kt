package pe.suenapago.core

import org.json.JSONObject

/**
 * Decide qué pagos de un aviso son nuevos. Lógica pura (sin Android) para poder probarla.
 *
 * Yape puede:
 *  a) reemplazar el aviso con OTRO pago (aunque sea idéntico: misma persona y monto, sin código);
 *  b) actualizar el aviso agrupando el pago anterior con uno nuevo ("2 pagos", una línea por pago);
 *  c) volver a publicar el mismo aviso sin cambios.
 * Solo hay que anunciar lo nuevo. Por aviso se guarda cuántas veces se vio cada pago y la hora
 * (`when`) del último aviso de un solo pago.
 */
class SeenTracker {

    class Entry(var ts: Long, val counts: MutableMap<String, Int>, var lastWhen: Long?)

    private val map = mutableMapOf<String, Entry>()

    /**
     * [hashes]: identidad de cada pago del aviso (monto|nombre|código), sin hora.
     * [single]: el aviso trae un solo pago en su texto principal (no agrupado).
     * [whenTs]: hora que Yape puso al aviso (cambia en cada pago nuevo).
     * Devuelve los hashes que hay que anunciar (con repeticiones si hay pagos idénticos nuevos).
     */
    fun fresh(key: String, hashes: List<String>, single: Boolean, whenTs: Long, now: Long): List<String> {
        val e = map.getOrPut(key) { Entry(now, mutableMapOf(), null) }
        val out = mutableListOf<String>()
        if (single && hashes.size == 1) {
            val h = hashes[0]
            val c = e.counts[h] ?: 0
            when {
                c == 0 -> { out += h; e.counts[h] = 1 }                    // pago que no se había visto
                e.lastWhen != whenTs -> { out += h; e.counts[h] = c + 1 }  // a) mismo pago otra vez = pago nuevo
                else -> Unit                                              // c) el mismo aviso re-publicado
            }
        } else {
            // b) aviso agrupado: se anuncian solo las líneas que superan lo ya contado.
            hashes.groupingBy { it }.eachCount().forEach { (h, n) ->
                val before = e.counts[h] ?: 0
                repeat((n - before).coerceAtLeast(0)) { out += h }
                if (n > before) e.counts[h] = n
            }
        }
        e.lastWhen = whenTs
        e.ts = now
        prune(now)
        return out
    }

    fun forget(key: String): Boolean = map.remove(key) != null

    private fun prune(now: Long) {
        map.entries.removeAll { now - it.value.ts > 24 * 3600_000L }
    }

    fun toJson(): String {
        val o = JSONObject()
        map.forEach { (k, e) ->
            val c = JSONObject(); e.counts.forEach { (h, n) -> c.put(h, n) }
            o.put(k, JSONObject().put("t", e.ts).put("s", c).apply { e.lastWhen?.let { put("w", it) } })
        }
        return o.toString()
    }

    companion object {
        fun fromJson(s: String?): SeenTracker {
            val t = SeenTracker()
            if (s.isNullOrBlank()) return t
            runCatching {
                val o = JSONObject(s)
                o.keys().forEach { k ->
                    val e = o.getJSONObject(k)
                    val s2 = e.getJSONObject("s")
                    val counts = mutableMapOf<String, Int>()
                    s2.keys().forEach { h -> counts[h] = s2.getInt(h) }
                    t.map[k] = Entry(e.getLong("t"), counts, if (e.has("w")) e.getLong("w") else null)
                }
            }
            return t
        }
    }
}
