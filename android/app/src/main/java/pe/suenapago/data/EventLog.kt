package pe.suenapago.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Registro de lo que hace la app por dentro (lector conectado, servicio reiniciado, voz,
 * avisos leídos). Sirve para entender qué pasó cuando un Yape no sonó.
 */
class EventLog private constructor(ctx: Context) {

    data class Entry(val ts: Long, val text: String)

    private val file = File(ctx.filesDir, "eventlog.json")
    private val _items = MutableStateFlow(load())
    val items: StateFlow<List<Entry>> = _items

    @Synchronized
    fun add(text: String) {
        val next = (listOf(Entry(System.currentTimeMillis(), text)) + _items.value).take(MAX)
        _items.value = next
        runCatching {
            val arr = JSONArray()
            next.forEach { arr.put(JSONObject().put("ts", it.ts).put("t", it.text)) }
            file.writeText(arr.toString())
        }
    }

    @Synchronized
    fun clear() { _items.value = emptyList(); file.delete() }

    private fun load(): List<Entry> = try {
        if (!file.exists()) emptyList() else {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { arr.getJSONObject(it).let { o -> Entry(o.getLong("ts"), o.optString("t")) } }
        }
    } catch (e: Exception) {
        emptyList()
    }

    companion object {
        private const val MAX = 200
        @Volatile private var instance: EventLog? = null
        fun get(ctx: Context): EventLog = instance ?: synchronized(this) {
            instance ?: EventLog(ctx.applicationContext).also { instance = it }
        }

        /** Atajo: EventLog.log(ctx, "…") */
        fun log(ctx: Context, text: String) = get(ctx).add(text)
    }
}

/**
 * Recuerda qué pagos de cada aviso de Yape ya se anunciaron (ver [pe.suenapago.core.SeenTracker])
 * y lo guarda para que sobreviva si Android reinicia la app.
 */
class SeenStore private constructor(ctx: Context) {

    private val sp = ctx.getSharedPreferences("seen", Context.MODE_PRIVATE)
    private val tracker = pe.suenapago.core.SeenTracker.fromJson(sp.getString(KEY, null))

    @Synchronized
    fun fresh(notificationKey: String, hashes: List<String>, single: Boolean, whenTs: Long): List<String> {
        val out = tracker.fresh(notificationKey, hashes, single, whenTs, System.currentTimeMillis())
        sp.edit().putString(KEY, tracker.toJson()).apply()
        return out
    }

    /** El usuario descartó el aviso: si Yape publica otro con la misma clave, es un pago nuevo. */
    @Synchronized
    fun forget(notificationKey: String) {
        if (tracker.forget(notificationKey)) sp.edit().putString(KEY, tracker.toJson()).apply()
    }

    companion object {
        private const val KEY = "tracker_v2"
        @Volatile private var instance: SeenStore? = null
        fun get(ctx: Context): SeenStore = instance ?: synchronized(this) {
            instance ?: SeenStore(ctx.applicationContext).also { instance = it }
        }
    }
}
