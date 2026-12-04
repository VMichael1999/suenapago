package pe.suenapago.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import pe.suenapago.core.Speech
import pe.suenapago.data.EventLog
import pe.suenapago.data.Prefs
import java.io.File
import java.util.Locale
import java.util.UUID

/**
 * Voz de SuenaPago. Usa el motor TextToSpeech del sistema (offline, gratis) y está pensado
 * para hablar con la app en segundo plano o la pantalla apagada:
 *  - mantiene la CPU despierta mientras habla (wake lock con tiempo límite),
 *  - pide el foco de audio para bajar la música mientras anuncia,
 *  - si está activado, sube el volumen multimedia al anunciar y lo devuelve al terminar,
 *  - si el motor de voz muere (algunas marcas lo cierran), lo reinicia y repite el anuncio.
 */
class Announcer private constructor(ctx: Context) {

    enum class Status { STARTING, READY, NO_SPANISH, ERROR }

    private val app = ctx.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val audio = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val power = app.getSystemService(Context.POWER_SERVICE) as PowerManager

    private val _status = MutableStateFlow(Status.STARTING)
    val status: StateFlow<Status> = _status
    private val _speaking = MutableStateFlow(false)
    val speaking: StateFlow<Boolean> = _speaking
    private val _lastSpoken = MutableStateFlow<String?>(null)
    val lastSpoken: StateFlow<String?> = _lastSpoken

    private data class Job(val text: String, val rate: Float, val chime: Boolean, val times: Int, val retried: Boolean = false)

    private val pending = ArrayDeque<Job>()
    private var tts: TextToSpeech? = null
    private var tone: ToneGenerator? = null

    /** Utterances en curso → el anuncio al que pertenecen (para reintentar si fallan). */
    private val inFlight = mutableMapOf<String, Job>()
    private var wakeLock: PowerManager.WakeLock? = null
    private var focusRequest: AudioFocusRequest? = null
    private var restoreVolume: Int? = null

    init { main.post { start() } }

    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    /**
     * Motores a probar, en orden: el de Google (si está instalado: viene en casi todos los
     * Android y trae español) y luego el predeterminado del celular (null). En Samsung el
     * predeterminado suele ser el de Samsung, que a veces no tiene la voz en español descargada.
     */
    private val engines: List<String?> by lazy {
        val google = "com.google.android.tts"
        val hasGoogle = runCatching { app.packageManager.getPackageInfo(google, 0); true }.getOrDefault(false)
        if (hasGoogle) listOf(google, null) else listOf(null)
    }
    private var engineIdx = 0

    private val _engineName = MutableStateFlow("")
    /** Motor de voz en uso (para Diagnóstico). */
    val engineName: StateFlow<String> = _engineName

    private fun start() {
        _status.value = Status.STARTING
        val pkg = engines.getOrNull(engineIdx)
        val listener = TextToSpeech.OnInitListener { result -> main.post { onInit(result) } }
        tts = if (pkg != null) TextToSpeech(app, listener, pkg) else TextToSpeech(app, listener)
    }

    /** Pasa al siguiente motor de la lista. Devuelve false si ya no quedan. */
    private fun tryNextEngine(): Boolean {
        if (engineIdx >= engines.size - 1) return false
        runCatching { tts?.shutdown() }
        tts = null
        engineIdx++
        start()
        return true
    }

    private fun onInit(result: Int) {
        val engine = tts
        if (result != TextToSpeech.SUCCESS || engine == null) {
            if (tryNextEngine()) return
            _status.value = Status.ERROR
            EventLog.log(app, "Voz: no se pudo iniciar ningún motor de texto a voz")
            return
        }
        engine.setAudioAttributes(attrs)
        val ok = listOf(Locale("es", "PE"), Locale("es", "US"), Locale("es", "419"), Locale("es", "MX"), Locale("es", "ES"), Locale("es"))
            .firstOrNull {
                engine.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE &&
                    engine.setLanguage(it) >= TextToSpeech.LANG_AVAILABLE
            }
        if (ok == null && tryNextEngine()) return
        _engineName.value = (runCatching { engine.defaultEngine }.getOrNull().takeIf { engines[engineIdx] == null }
            ?: engines[engineIdx] ?: "") + (ok?.let { " · ${it.toLanguageTag()}" } ?: "")
        _status.value = if (ok != null) Status.READY else Status.NO_SPANISH
        EventLog.log(app, if (ok != null) "Voz lista: ${_engineName.value}" else "Voz: ningún motor tiene español instalado")
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) { _speaking.value = true }
            override fun onDone(id: String?) { main.post { finished(id, failed = false) } }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) { main.post { finished(id, failed = true) } }
            override fun onError(id: String?, errorCode: Int) { main.post { finished(id, failed = true) } }
        })
        val queued = synchronized(pending) { pending.toList().also { pending.clear() } }
        queued.forEach { speakNow(it) }
    }

    /**
     * Dice [text] [times] veces (1 a 3), con una pausa corta entre cada repetición.
     * Si [chime] es true suena un tono corto antes, como una caja registradora.
     * Se puede llamar desde cualquier hilo.
     */
    fun say(text: String, rate: Float = 1f, chime: Boolean = true, times: Int = 1) {
        _lastSpoken.value = text
        val job = Job(text, rate, chime, times.coerceIn(1, Speech.MAX_REPEAT))
        main.post { enqueue(job) }
    }

    private fun enqueue(job: Job) {
        when (_status.value) {
            Status.STARTING -> synchronized(pending) { pending.addLast(job) }
            Status.ERROR -> restartWith(job)
            else -> speakNow(job)
        }
    }

    private fun restartWith(job: Job) {
        EventLog.log(app, "Voz: reiniciando el motor de texto a voz")
        runCatching { tts?.shutdown() }
        tts = null
        inFlight.clear()
        synchronized(pending) { pending.addLast(job) }
        engineIdx = 0
        start()
    }

    private fun speakNow(job: Job) {
        val p = Prefs.get(app).current
        if (p.cloudVoice && p.cloudKey.isNotBlank() && p.cloudVoiceId.isNotBlank()) speakCloud(job, p.cloudFish, p.cloudKey, p.cloudVoiceId)
        else speakTts(job)
    }

    /**
     * Voz en la nube: pide (o toma de la caché) el audio y lo reproduce. Si no se consigue a tiempo,
     * habla la voz del celular, así la bocina nunca se queda muda.
     */
    private fun speakCloud(job: Job, fish: Boolean, key: String, voiceId: String) {
        val id = "cloud-" + UUID.randomUUID()
        inFlight[id] = job
        beginAnnouncement()
        Thread {
            val f = CloudVoice.fetch(app, fish, key, voiceId, job.text)
            main.post {
                if (f == null) {
                    EventLog.log(app, "Voz en la nube no disponible (${CloudVoice.lastError}); se usa la del celular")
                    inFlight.remove(id)
                    speakTts(job)
                } else playCloud(f, job, id, job.times, first = true)
            }
        }.start()
    }

    private fun playCloud(f: File, job: Job, id: String, left: Int, first: Boolean) {
        if (first && job.chime) playChime()
        val mp = MediaPlayer()
        fun done(failed: Boolean) {
            runCatching { mp.release() }
            if (failed && first) { inFlight.remove(id); speakTts(job); return }
            if (!failed && left > 1) main.postDelayed({ playCloud(f, job, id, left - 1, first = false) }, REPEAT_PAUSE_MS)
            else { inFlight.remove(id); endAnnouncementIfIdle() }
        }
        try {
            mp.setAudioAttributes(attrs)
            mp.setDataSource(f.path)
            mp.setOnPreparedListener {
                runCatching { it.playbackParams = PlaybackParams().setSpeed(job.rate.coerceIn(0.5f, 2f)) }
                main.postDelayed({ _speaking.value = true; runCatching { it.start() } }, if (first && job.chime) 250 else 1)
            }
            mp.setOnCompletionListener { done(false) }
            mp.setOnErrorListener { _, _, _ -> done(true); true }
            mp.prepareAsync()
        } catch (e: Exception) { done(true) }
    }

    private fun speakTts(job: Job) {
        val engine = tts ?: return restartWith(job)
        beginAnnouncement()
        if (job.chime) playChime()
        engine.setSpeechRate(job.rate.coerceIn(0.5f, 2f))
        // Pausa corta para que el tono no se pise con la voz (sin bloquear el hilo).
        var ok = engine.playSilentUtterance(if (job.chime) 250 else 1, TextToSpeech.QUEUE_ADD, null) == TextToSpeech.SUCCESS
        repeat(job.times) { i ->
            if (i > 0) engine.playSilentUtterance(REPEAT_PAUSE_MS, TextToSpeech.QUEUE_ADD, null)
            val id = UUID.randomUUID().toString()
            inFlight[id] = job
            val res = engine.speak(job.text, TextToSpeech.QUEUE_ADD, null, id)
            if (res != TextToSpeech.SUCCESS) { inFlight.remove(id); ok = false }
        }
        if (!ok) {
            // El motor dejó de responder (p. ej. el sistema cerró su proceso): reiniciar y repetir.
            Log.w(TAG, "speak() falló; reiniciando motor")
            endAnnouncementIfIdle()
            if (!job.retried) restartWith(job.copy(retried = true))
        }
    }

    private fun finished(id: String?, failed: Boolean) {
        val job = id?.let { inFlight.remove(it) }
        if (failed && job != null && !job.retried) {
            EventLog.log(app, "Voz: error al hablar, se reintenta")
            inFlight.entries.removeAll { it.value == job }
            restartWith(job.copy(retried = true, times = 1))
            return
        }
        endAnnouncementIfIdle()
    }

    /** Red de seguridad: si algo no avisó que terminó, se da el anuncio por acabado para no quedar "hablando" para siempre. */
    private val watchdog = Runnable {
        if (inFlight.isNotEmpty() || _speaking.value) {
            EventLog.log(app, "Voz: el anuncio no terminó a tiempo; se cierra")
            inFlight.clear()
            endAnnouncementIfIdle()
        }
    }

    private fun beginAnnouncement() {
        main.removeCallbacks(watchdog)
        main.postDelayed(watchdog, 45_000)
        if (wakeLock?.isHeld != true) {
            wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SuenaPago:voz").apply {
                setReferenceCounted(false); acquire(60_000)
            }
        }
        if (focusRequest == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attrs).build().also { runCatching { audio.requestAudioFocus(it) } }
        }
        val p = Prefs.get(app).current
        if (p.boostVolume && restoreVolume == null) {
            runCatching {
                val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                val cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                val target = (max * p.volumePercent / 100f).toInt().coerceIn(1, max)
                if (cur < target) {
                    restoreVolume = cur
                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                }
            }
        }
    }

    private fun endAnnouncementIfIdle() {
        if (inFlight.isNotEmpty()) return
        main.removeCallbacks(watchdog)
        _speaking.value = false
        restoreVolume?.let { v -> runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0) } }
        restoreVolume = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) focusRequest?.let { runCatching { audio.abandonAudioFocusRequest(it) } }
        focusRequest = null
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun playChime() {
        try {
            val t = tone ?: ToneGenerator(AudioManager.STREAM_MUSIC, 85).also { tone = it }
            t.startTone(ToneGenerator.TONE_PROP_ACK, 180)
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo reproducir el tono", e)
        }
    }

    companion object {
        private const val TAG = "Announcer"
        private const val REPEAT_PAUSE_MS = 900L
        @Volatile private var instance: Announcer? = null
        fun get(ctx: Context): Announcer = instance ?: synchronized(this) {
            instance ?: Announcer(ctx.applicationContext).also { instance = it }
        }
    }
}
