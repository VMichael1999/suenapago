package pe.suenapago.bocina

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import pe.suenapago.KeepAlive
import pe.suenapago.R
import pe.suenapago.core.Speech
import pe.suenapago.core.WireEvent
import pe.suenapago.data.EventLog
import pe.suenapago.data.HistoryEntry
import pe.suenapago.data.HistoryStore
import pe.suenapago.data.Mode
import pe.suenapago.data.Prefs
import pe.suenapago.emisor.Dispatcher
import pe.suenapago.relay.RelayClient
import pe.suenapago.speech.Announcer
import pe.suenapago.ui.MainActivity

/** Estado de la conexión de la bocina, para la pantalla. */
sealed interface Connection {
    data object Stopped : Connection
    data object Connecting : Connection
    data class Listening(val since: Long) : Connection
    data class Offline(val reason: String, val retryAt: Long) : Connection
}

/**
 * Servicio en primer plano del celular Bocina: mantiene abierta la suscripción al relay
 * y dice en voz alta cada Yape que llega.
 */
class BocinaService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var listeningCode: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Siempre primero startForeground (ver EmisorService).
        try {
            startInForeground("Conectando…")
        } catch (e: Exception) {
            EventLog.log(this, "Android no dejó iniciar la bocina en segundo plano (${e.javaClass.simpleName}). Revisa Batería > Sin restricciones.")
            _connection.value = Connection.Stopped
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_STOP) {
            stopEverything()
            return START_NOT_STICKY
        }
        val prefs = Prefs.get(this)
        val pairing = prefs.current.pairing
        if (prefs.current.mode != Mode.BOCINA || pairing == null) {
            stopEverything()
            return START_NOT_STICKY
        }
        Announcer.get(this) // inicializa la voz desde ya

        if (wakeLock == null) {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SuenaPago:bocina").apply {
                setReferenceCounted(false); acquire()
            }
        }

        // El vigilante llama a start() seguido: si ya escuchamos con este código, no reconectar.
        if (job?.isActive == true && listeningCode == pairing.code) return START_STICKY
        listeningCode = pairing.code
        job?.cancel()
        _connection.value = Connection.Connecting
        job = scope.launch {
            RelayClient.listen(pairing, sinceId = { prefs.lastMessageId }) { ev ->
                when (ev) {
                    RelayClient.StreamEvent.Connected -> {
                        if (_connection.value !is Connection.Listening) EventLog.log(this@BocinaService, "Bocina conectada al relay")
                        _connection.value = Connection.Listening(System.currentTimeMillis())
                        updateNotification("Escuchando Yapes")
                    }
                    is RelayClient.StreamEvent.Disconnected -> {
                        if (_connection.value is Connection.Listening) EventLog.log(this@BocinaService, "Bocina sin conexión: ${ev.reason}")
                        _connection.value = Connection.Offline(ev.reason, System.currentTimeMillis() + ev.retryInMs)
                        updateNotification("Sin conexión, reintentando…")
                    }
                    is RelayClient.StreamEvent.Message -> {
                        if (ev.id.isNotEmpty()) prefs.lastMessageId = ev.id
                        WireEvent.fromJson(ev.plainJson)?.let { onWire(it) }
                    }
                }
            }
        }
        return START_STICKY
    }

    private fun onWire(ev: WireEvent) {
        val prefs = Prefs.get(this)
        val p = prefs.current
        prefs.emisorLastSeen = System.currentTimeMillis()
        if (ev.device.isNotEmpty()) _emisorName.value = ev.device
        val age = System.currentTimeMillis() - ev.ts
        when (ev.type) {
            WireEvent.Type.HEARTBEAT -> Unit
            WireEvent.Type.TEST -> if (age < 2 * 60_000) Announcer.get(this).say(Speech.TEST_PHRASE, p.speechRate, p.chime)
            WireEvent.Type.PAYMENT, WireEvent.Type.HIDDEN -> {
                val history = HistoryStore.get(this)
                if (history.contains(ev.id)) return
                // Si la bocina estuvo desconectada mucho rato, registra lo perdido sin anunciarlo.
                val fresh = age < STALE_MS
                val loudEnough = ev.type == WireEvent.Type.HIDDEN || ev.amountCents >= p.minAmountCents
                val announce = fresh && loudEnough
                history.add(
                    HistoryEntry(ev.id, ev.amountCents, ev.sender, ev.code, ev.ts, announce,
                        hidden = ev.type == WireEvent.Type.HIDDEN)
                )
                EventLog.log(this, (if (announce) "Anunciado: " else "Registrado sin anunciar: ") +
                    if (ev.type == WireEvent.Type.HIDDEN) "Yape oculto" else "${Speech.money(ev.amountCents)} de ${ev.sender}")
                if (announce) Dispatcher.speakLocally(this, ev)
                updateNotification(
                    if (ev.type == WireEvent.Type.HIDDEN) "Último: Yape (monto oculto)"
                    else "Último: ${Speech.money(ev.amountCents)} de ${ev.sender}"
                )
            }
        }
    }

    private fun stopEverything() {
        job?.cancel(); job = null; listeningCode = null
        _connection.value = Connection.Stopped
        wakeLock?.let { if (it.isHeld) it.release() }; wakeLock = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** El usuario quitó la app de recientes: volver a levantar la bocina en unos segundos. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        KeepAlive.restartSoon(this)
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        scope.cancel()
        wakeLock?.let { if (it.isHeld) it.release() }
        if (_connection.value !is Connection.Stopped) _connection.value = Connection.Stopped
        super.onDestroy()
    }

    private fun buildNotification(text: String): Notification {
        ensureChannel(this)
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_speaker)
            .setContentTitle("SuenaPago · Bocina")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun startInForeground(text: String) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, NOTIF_ID, buildNotification(text), type)
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        runCatching { nm.notify(NOTIF_ID, buildNotification(text)) }
    }

    companion object {
        private const val CHANNEL = "bocina"
        private const val NOTIF_ID = 42
        private const val ACTION_STOP = "pe.suenapago.STOP"
        private const val STALE_MS = 10 * 60_000L

        private val _connection = MutableStateFlow<Connection>(Connection.Stopped)
        val connection: StateFlow<Connection> = _connection
        private val _emisorName = MutableStateFlow<String?>(null)
        val emisorName: StateFlow<String?> = _emisorName

        fun start(ctx: Context) {
            ContextCompat.startForegroundService(ctx, Intent(ctx, BocinaService::class.java))
        }

        fun stop(ctx: Context) {
            ctx.startService(Intent(ctx, BocinaService::class.java).setAction(ACTION_STOP))
        }

        fun ensureChannel(ctx: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = ctx.getSystemService(NotificationManager::class.java)
                if (nm.getNotificationChannel(CHANNEL) == null) {
                    nm.createNotificationChannel(
                        NotificationChannel(CHANNEL, "Bocina activa", NotificationManager.IMPORTANCE_LOW).apply {
                            description = "Muestra que la bocina está escuchando Yapes"
                            setShowBadge(false)
                        }
                    )
                }
            }
        }
    }
}

/** Al encender el celular, vuelve a arrancar la bocina o el latido del emisor. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val p = Prefs.get(ctx).current
        KeepAlive.ensureRunning(ctx)
        KeepAlive.schedule(ctx)
        if (p.mode == Mode.EMISOR && p.pairing != null) Dispatcher.scheduleHeartbeat(ctx)
    }
}
