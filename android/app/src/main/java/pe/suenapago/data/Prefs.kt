package pe.suenapago.data

import pe.suenapago.BuildConfig
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import pe.suenapago.core.NameMode
import pe.suenapago.core.Pairing
import pe.suenapago.core.Speech
import pe.suenapago.core.SpeechOptions
import pe.suenapago.core.SpeechTemplate

enum class Mode { NONE, EMISOR, BOCINA }

/** Toda la configuración de la app. Expone [state] para que la UI se actualice sola. */
class Prefs private constructor(ctx: Context) {

    private val sp: SharedPreferences = ctx.getSharedPreferences("suenapago", Context.MODE_PRIVATE)

    data class State(
        val mode: Mode,
        val pairing: Pairing?,
        val server: String,
        val yapePackages: Set<String>,
        val speakLocally: Boolean,
        val speech: SpeechOptions,
        val speechRate: Float,
        val chime: Boolean,
        /** Repetir cada anuncio de Yape (activar/desactivar). */
        val repeatEnabled: Boolean,
        /** Veces que se dice en total cuando la repetición está activa (2..3). */
        val repeatTimes: Int,
        /** Subir el volumen multimedia al anunciar (y devolverlo al terminar). */
        val boostVolume: Boolean,
        /** Volumen mínimo del anuncio, en % del máximo. */
        val volumePercent: Int,
        val minAmountCents: Long,
        val announceHidden: Boolean,
        val captureEnabled: Boolean,
        val keepScreenOn: Boolean,
        /** Modo mostrador de la bocina: cifra enorme, una sola cosa que leer. */
        val kioskMode: Boolean,
        /** Motor de voz: false = la del celular, true = voz en la nube con clave propia. */
        val cloudVoice: Boolean,
        /** true = Fish Audio (voces de la comunidad), false = ElevenLabs. */
        val cloudFish: Boolean,
        val cloudKey: String,
        val cloudVoiceId: String,
        val deviceName: String,
        val speakerName: String,
        /** La persona ya pasó por la pantalla de "inicio automático" de su marca. */
        val autostartDone: Boolean,
        /** La persona confirmó que escuchó la prueba de sonido. */
        val soundOk: Boolean,
    ) {
        /** Veces que se dice cada Yape: 1 si la repetición está apagada. */
        val announceTimes: Int get() = if (repeatEnabled) repeatTimes else 1
    }

    private val _state = MutableStateFlow(read())
    val state: StateFlow<State> = _state
    val current: State get() = _state.value

    private fun read(): State {
        val server = sp.getString(K_SERVER, null) ?: Pairing.DEFAULT_SERVER
        val code = sp.getString(K_CODE, null)
        return State(
            mode = runCatching { Mode.valueOf(sp.getString(K_MODE, Mode.NONE.name)!!) }.getOrDefault(Mode.NONE),
            pairing = code?.let { Pairing(it, sp.getString(K_PAIR_SERVER, server) ?: server) },
            server = server,
            yapePackages = sp.getStringSet(K_PACKAGES, null) ?: DEFAULT_PACKAGES,
            speakLocally = sp.getBoolean(K_SPEAK_LOCAL, true),
            speech = SpeechOptions(
                template = runCatching { SpeechTemplate.valueOf(sp.getString(K_TEMPLATE, "FULL")!!) }.getOrDefault(SpeechTemplate.FULL),
                nameMode = readNameMode(),
                sayCode = sp.getBoolean(K_SAY_CODE, false),
                custom = sp.getString(K_CUSTOM_PHRASE, "") ?: "",
            ),
            speechRate = sp.getFloat(K_RATE, 1.0f),
            chime = sp.getBoolean(K_CHIME, true),
            repeatEnabled = sp.getBoolean(K_REPEAT_ON, false),
            repeatTimes = sp.getInt(K_REPEAT_TIMES, 2).coerceIn(2, Speech.MAX_REPEAT),
            boostVolume = sp.getBoolean(K_BOOST, true),
            volumePercent = sp.getInt(K_VOLUME, 80).coerceIn(10, 100),
            minAmountCents = sp.getLong(K_MIN, 0),
            announceHidden = sp.getBoolean(K_ANNOUNCE_HIDDEN, true),
            captureEnabled = sp.getBoolean(K_CAPTURE, true),
            keepScreenOn = sp.getBoolean(K_SCREEN_ON, false),
            kioskMode = sp.getBoolean(K_KIOSK, false),
            cloudVoice = FIJA || sp.getBoolean(K_CLOUD_ON, false),
            cloudFish = if (FIJA) BuildConfig.CLOUD_PROVIDER != "eleven" else sp.getBoolean(K_CLOUD_FISH, false),
            cloudKey = if (FIJA) BuildConfig.CLOUD_KEY else sp.getString(K_CLOUD_KEY, "") ?: "",
            cloudVoiceId = (sp.getString(K_CLOUD_VOICE, "") ?: "").ifBlank { if (FIJA) BuildConfig.CLOUD_VOICE_ID else "" },
            deviceName = sp.getString(K_DEVICE, null) ?: (Build.MODEL ?: "Android"),
            speakerName = sp.getString(K_SPEAKER, null) ?: "Bocina",
            autostartDone = sp.getBoolean(K_AUTOSTART_DONE, false),
            soundOk = sp.getBoolean(K_SOUND_OK, false),
        )
    }

    /** Migra el antiguo interruptor "Decir el nombre" al nuevo selector. */
    private fun readNameMode(): NameMode {
        sp.getString(K_NAME_MODE, null)?.let { n -> NameMode.entries.firstOrNull { it.name == n }?.let { return it } }
        return if (sp.getBoolean(K_SAY_NAME, true)) NameMode.FULL else NameMode.NONE
    }

    private fun edit(block: SharedPreferences.Editor.() -> Unit) {
        sp.edit().apply(block).apply()
        _state.value = read()
    }

    fun setMode(m: Mode) = edit { putString(K_MODE, m.name) }
    fun setPairing(p: Pairing?) = edit {
        if (p == null) { remove(K_CODE); remove(K_PAIR_SERVER); remove(K_LAST_MSG_ID) }
        else { putString(K_CODE, p.code); putString(K_PAIR_SERVER, p.server) }
    }
    fun setServer(s: String) = edit { putString(K_SERVER, Pairing.normalizeServer(s)) }
    fun setYapePackages(p: Set<String>) = edit { putStringSet(K_PACKAGES, p.map { it.trim() }.filter { it.isNotEmpty() }.toSet()) }
    fun setSpeakLocally(b: Boolean) = edit { putBoolean(K_SPEAK_LOCAL, b) }
    fun setTemplate(t: SpeechTemplate) = edit { putString(K_TEMPLATE, t.name) }
    fun setNameMode(m: NameMode) = edit { putString(K_NAME_MODE, m.name) }
    fun setCustomPhrase(t: String) = edit { putString(K_CUSTOM_PHRASE, t.take(140)) }
    fun setSayCode(b: Boolean) = edit { putBoolean(K_SAY_CODE, b) }
    fun setRate(r: Float) = edit { putFloat(K_RATE, r) }
    fun setChime(b: Boolean) = edit { putBoolean(K_CHIME, b) }
    fun setRepeatEnabled(b: Boolean) = edit { putBoolean(K_REPEAT_ON, b) }
    fun setBoostVolume(b: Boolean) = edit { putBoolean(K_BOOST, b) }
    fun setVolumePercent(v: Int) = edit { putInt(K_VOLUME, v.coerceIn(10, 100)) }
    fun setRepeatTimes(n: Int) = edit { putInt(K_REPEAT_TIMES, n.coerceIn(2, Speech.MAX_REPEAT)) }
    fun setMinAmount(c: Long) = edit { putLong(K_MIN, c.coerceAtLeast(0)) }
    fun setAnnounceHidden(b: Boolean) = edit { putBoolean(K_ANNOUNCE_HIDDEN, b) }
    fun setCapture(b: Boolean) = edit { putBoolean(K_CAPTURE, b) }
    fun setKeepScreenOn(b: Boolean) = edit { putBoolean(K_SCREEN_ON, b) }
    fun setKioskMode(b: Boolean) = edit { putBoolean(K_KIOSK, b) }
    fun setCloudVoice(b: Boolean) = edit { putBoolean(K_CLOUD_ON, b) }
    fun setCloudFish(b: Boolean) = edit { putBoolean(K_CLOUD_FISH, b) }
    fun setCloudKey(s: String) = edit { putString(K_CLOUD_KEY, s.trim()) }
    fun setCloudVoiceId(s: String) = edit { putString(K_CLOUD_VOICE, s.trim()) }
    fun setDeviceName(s: String) = edit { putString(K_DEVICE, s.trim().take(30)) }
    fun setSpeakerName(s: String) = edit { putString(K_SPEAKER, s.trim().take(30)) }
    fun setAutostartDone(b: Boolean) = edit { putBoolean(K_AUTOSTART_DONE, b) }
    fun setSoundOk(b: Boolean) = edit { putBoolean(K_SOUND_OK, b) }

    /**
     * Vuelve a los valores recomendados: voz, repetición, volumen, qué anunciar, servidor y
     * paquetes de Yape. No toca el modo, la vinculación, el nombre del celular ni el historial.
     */
    fun restoreRecommended() = edit {
        listOf(
            K_SERVER, K_PACKAGES, K_SPEAK_LOCAL, K_TEMPLATE, K_SAY_NAME, K_NAME_MODE, K_REPEAT_ON,
            K_REPEAT_TIMES, K_BOOST, K_VOLUME, K_SAY_CODE, K_RATE, K_CHIME, K_MIN, K_ANNOUNCE_HIDDEN, K_CAPTURE,
        ).forEach { remove(it) }
    }

    /** Último id de mensaje del relay, para recuperar lo perdido al reconectar. */
    var lastMessageId: String?
        get() = sp.getString(K_LAST_MSG_ID, null)
        set(v) { sp.edit().putString(K_LAST_MSG_ID, v).apply() }

    /** Última vez que la bocina supo del emisor (cualquier evento). */
    var emisorLastSeen: Long
        get() = sp.getLong(K_EMISOR_SEEN, 0)
        set(v) { sp.edit().putLong(K_EMISOR_SEEN, v).apply() }

    companion object {
        /** La voz en la nube viene fijada al compilar (la clave y el proveedor de fábrica no se muestran; el código de la voz sí se puede cambiar en Ajustes). */
        val FIJA: Boolean get() = BuildConfig.CLOUD_KEY.isNotBlank()
        /** Paquete de Yape en Google Play. Se puede editar en Ajustes si cambia. */
        const val YAPE_PACKAGE = "com.bcp.innovacxion.yapeapp"
        val DEFAULT_PACKAGES = setOf(YAPE_PACKAGE)

        private const val K_MODE = "mode"
        private const val K_CODE = "pair_code"
        private const val K_PAIR_SERVER = "pair_server"
        private const val K_SERVER = "server"
        private const val K_PACKAGES = "yape_packages"
        private const val K_SPEAK_LOCAL = "speak_local"
        private const val K_TEMPLATE = "template"
        private const val K_SAY_NAME = "say_name"
        private const val K_NAME_MODE = "name_mode"
        private const val K_REPEAT_ON = "repeat_on"
        private const val K_BOOST = "boost_volume"
        private const val K_VOLUME = "volume_percent"
        private const val K_REPEAT_TIMES = "repeat_times"
        private const val K_CUSTOM_PHRASE = "custom_phrase"
        private const val K_SAY_CODE = "say_code"
        private const val K_RATE = "rate"
        private const val K_CHIME = "chime"
        private const val K_MIN = "min_amount"
        private const val K_ANNOUNCE_HIDDEN = "announce_hidden"
        private const val K_CAPTURE = "capture"
        private const val K_SCREEN_ON = "screen_on"
        private const val K_KIOSK = "kiosk_mode"
        private const val K_CLOUD_ON = "cloud_voice"
        private const val K_CLOUD_FISH = "cloud_fish"
        private const val K_CLOUD_KEY = "cloud_key"
        private const val K_CLOUD_VOICE = "cloud_voice_id"
        private const val K_DEVICE = "device_name"
        private const val K_SPEAKER = "speaker_name"
        private const val K_LAST_MSG_ID = "last_msg_id"
        private const val K_EMISOR_SEEN = "emisor_seen"
        private const val K_AUTOSTART_DONE = "autostart_done"
        private const val K_SOUND_OK = "sound_ok"

        /** Velocidades de voz que ve la persona (Lenta, Normal, Rápida). */
        val RATES = listOf("Lenta" to 0.85f, "Normal" to 1.0f, "Rápida" to 1.2f)

        @Volatile private var instance: Prefs? = null
        fun get(ctx: Context): Prefs = instance ?: synchronized(this) {
            instance ?: Prefs(ctx.applicationContext).also { instance = it }
        }
    }
}
