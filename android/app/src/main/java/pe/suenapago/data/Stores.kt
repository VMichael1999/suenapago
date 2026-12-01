package pe.suenapago.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar

/** Un Yape guardado en el historial (en el emisor o en la bocina). */
data class HistoryEntry(
    val id: String,
    val amountCents: Long,
    val sender: String,
    val code: String?,
    val ts: Long,
    /** true si la bocina lo dijo en voz alta (false: bajo el mínimo, viejo, o solo registrado). */
    val announced: Boolean,
    /** Solo emisor: si ya se entregó al relay. */
    val delivered: Boolean = true,
    /** Notificación con contenido oculto: monto desconocido. */
    val hidden: Boolean = false,
)

/** Historial pequeño en un archivo JSON. Suficiente para cientos de Yapes al día. */
class HistoryStore private constructor(ctx: Context) {

    private val file = File(ctx.filesDir, "history.json")
    private val _items = MutableStateFlow(load())
    val items: StateFlow<List<HistoryEntry>> = _items

    @Synchronized
    fun add(e: HistoryEntry): Boolean {
        if (_items.value.any { it.id == e.id }) return false
        val next = (listOf(e) + _items.value).take(MAX)
        _items.value = next
        save(next)
        return true
    }

    @Synchronized
    fun markDelivered(id: String) {
        val next = _items.value.map { if (it.id == id) it.copy(delivered = true) else it }
        _items.value = next
        save(next)
    }

    fun contains(id: String) = _items.value.any { it.id == id }

    @Synchronized
    fun delete(id: String) {
        val next = _items.value.filterNot { it.id == id }
        _items.value = next
        save(next)
    }

    /** Borra todos los Yapes del día que empieza en [dayStart]. */
    @Synchronized
    fun deleteDay(dayStart: Long) {
        val end = dayStart + 36 * 3600_000L // margen por cambios de hora; se filtra por día exacto
        val next = _items.value.filterNot { it.ts >= dayStart && it.ts < end && startOfDay(it.ts) == dayStart }
        _items.value = next
        save(next)
    }

    @Synchronized
    fun clear() { _items.value = emptyList(); save(emptyList()) }

    private fun load(): List<HistoryEntry> = try {
        if (!file.exists()) emptyList() else {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                HistoryEntry(
                    id = o.getString("id"),
                    amountCents = o.optLong("a"),
                    sender = o.optString("n"),
                    code = if (o.has("c")) o.getString("c") else null,
                    ts = o.getLong("ts"),
                    announced = o.optBoolean("s", true),
                    delivered = o.optBoolean("dl", true),
                    hidden = o.optBoolean("h", false),
                )
            }
        }
    } catch (e: Exception) {
        emptyList()
    }

    private fun save(list: List<HistoryEntry>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id); put("a", e.amountCents); put("n", e.sender); put("ts", e.ts)
                put("s", e.announced); put("dl", e.delivered); put("h", e.hidden)
                if (e.code != null) put("c", e.code)
            })
        }
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(file)
    }

    companion object {
        private const val MAX = 500
        @Volatile private var instance: HistoryStore? = null
        fun get(ctx: Context): HistoryStore = instance ?: synchronized(this) {
            instance ?: HistoryStore(ctx.applicationContext).also { instance = it }
        }

        fun startOfToday(): Long = startOfDay(System.currentTimeMillis())

        fun startOfDay(ts: Long): Long = Calendar.getInstance().apply {
            timeInMillis = ts
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}

/** Notificación capturada tal cual, para diagnosticar el formato real de Yape. */
data class CapturedNotification(
    val ts: Long,
    val pkg: String,
    val title: String,
    val text: String,
    val bigText: String,
    val extra: String,
    val result: String,
) {
    fun asReport(): String = buildString {
        append("paquete: ").append(pkg).append('\n')
        append("título: ").append(title).append('\n')
        append("texto: ").append(text).append('\n')
        if (bigText.isNotEmpty() && bigText != text) append("texto largo: ").append(bigText).append('\n')
        if (extra.isNotEmpty()) append("otros: ").append(extra).append('\n')
        append("resultado: ").append(result)
    }
}

class CaptureLog private constructor(ctx: Context) {
    private val file = File(ctx.filesDir, "captures.json")
    private val _items = MutableStateFlow(load())
    val items: StateFlow<List<CapturedNotification>> = _items

    @Synchronized
    fun add(c: CapturedNotification) {
        val next = (listOf(c) + _items.value).take(MAX)
        _items.value = next
        val arr = JSONArray()
        next.forEach {
            arr.put(JSONObject().apply {
                put("ts", it.ts); put("p", it.pkg); put("t", it.title); put("x", it.text)
                put("b", it.bigText); put("e", it.extra); put("r", it.result)
            })
        }
        file.writeText(arr.toString())
    }

    @Synchronized
    fun clear() { _items.value = emptyList(); file.delete() }

    private fun load(): List<CapturedNotification> = try {
        if (!file.exists()) emptyList() else {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                CapturedNotification(o.getLong("ts"), o.optString("p"), o.optString("t"), o.optString("x"),
                    o.optString("b"), o.optString("e"), o.optString("r"))
            }
        }
    } catch (e: Exception) {
        emptyList()
    }

    companion object {
        private const val MAX = 60
        @Volatile private var instance: CaptureLog? = null
        fun get(ctx: Context): CaptureLog = instance ?: synchronized(this) {
            instance ?: CaptureLog(ctx.applicationContext).also { instance = it }
        }
    }
}
