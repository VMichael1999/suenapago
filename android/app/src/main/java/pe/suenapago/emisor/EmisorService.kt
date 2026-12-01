package pe.suenapago.emisor

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import pe.suenapago.data.EventLog
import android.os.Build
import android.os.IBinder
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import pe.suenapago.KeepAlive
import pe.suenapago.R
import pe.suenapago.data.Mode
import pe.suenapago.data.Prefs
import pe.suenapago.speech.Announcer
import pe.suenapago.ui.MainActivity

/**
 * Servicio en primer plano del celular Emisor. No lee nada por sí mismo (eso lo hace
 * [YapeListenerService]); su trabajo es que Android no mate el proceso, que la voz local
 * esté lista y volver a enlazar el lector de notificaciones si se desconecta.
 */
class EmisorService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var watchdog: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Siempre primero startForeground: si se inició con startForegroundService y no se
        // llama en 5 s, Android cierra la app con error aunque luego nos detengamos.
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        try {
            ServiceCompat.startForeground(this, NOTIF_ID, buildNotification(), type)
        } catch (e: Exception) {
            // Android 12+ puede negarlo si la app está en segundo plano y con batería restringida.
            // Sin este try la app se cerraba con error y, con ella, el lector de avisos.
            EventLog.log(this, "Android no dejó iniciar el servicio en segundo plano (${e.javaClass.simpleName}). Revisa Batería > Sin restricciones.")
            _running.value = false
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_STOP || Prefs.get(this).current.mode != Mode.EMISOR) {
            _running.value = false
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        _running.value = true
        if (Prefs.get(this).current.speakLocally) Announcer.get(this)

        if (watchdog?.isActive != true) {
            EventLog.log(this, "Servicio Emisor activo")
            watchdog = scope.launch {
                var misses = 0
                delay(20_000)
                while (isActive) {
                    val ctx = this@EmisorService
                    if (!YapeListenerService.isConnected.value && YapeListenerService.hasAccess(ctx)) {
                        misses++
                        val cn = ComponentName(ctx, YapeListenerService::class.java)
                        if (misses >= 2) {
                            // requestRebind no bastó: apagar y encender el componente obliga a
                            // Android a volver a enlazar el lector (truco conocido en Samsung/Xiaomi).
                            EventLog.log(ctx, "Lector caído: forzando reconexión")
                            runCatching {
                                val pm = packageManager
                                pm.setComponentEnabledSetting(cn, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
                                pm.setComponentEnabledSetting(cn, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
                            }
                            misses = 0
                        }
                        NotificationListenerService.requestRebind(cn)
                    } else {
                        misses = 0
                    }
                    delay(60_000)
                }
            }
        }
        return START_STICKY
    }

    /** El usuario quitó la app de recientes: volver a levantarla en unos segundos. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        EventLog.log(this, "App cerrada desde recientes: sigue activa en segundo plano")
        KeepAlive.restartSoon(this)
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        scope.cancel()
        _running.value = false
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        KeepAlive.ensureChannel(this)
        val open = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, KeepAlive.CHANNEL_ACTIVE)
            .setSmallIcon(R.drawable.ic_stat_speaker)
            .setContentTitle("SuenaPago · Emisor")
            .setContentText("Atento a tus Yapes")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        private const val NOTIF_ID = 43
        private const val ACTION_STOP = "pe.suenapago.STOP_EMISOR"
        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running

        fun start(ctx: Context) {
            ContextCompat.startForegroundService(ctx, Intent(ctx, EmisorService::class.java))
        }

        fun stop(ctx: Context) {
            runCatching { ctx.startService(Intent(ctx, EmisorService::class.java).setAction(ACTION_STOP)) }
        }
    }
}
