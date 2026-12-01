package pe.suenapago

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import pe.suenapago.bocina.BocinaService
import pe.suenapago.data.Mode
import pe.suenapago.data.Prefs
import pe.suenapago.emisor.EmisorService
import java.util.concurrent.TimeUnit

/**
 * Mantiene SuenaPago funcionando aunque el usuario cierre la app o el sistema la mate.
 *
 * Capas, de la más fuerte a la más débil:
 *  1. Servicio en primer plano (Emisor o Bocina) con START_STICKY.
 *  2. Al quitar la app de recientes, una alarma la vuelve a levantar en 3 s.
 *  3. Vigilante de WorkManager cada 15 min.
 *  4. Arranque al encender el celular (BootReceiver).
 * En Xiaomi, Oppo, Vivo y Huawei además hace falta "Inicio automático" (ver [AutoStart]).
 */
object KeepAlive {

    private const val TAG = "KeepAlive"
    const val CHANNEL_ACTIVE = "activo"

    /** Arranca el servicio que corresponde al modo actual. Nunca lanza excepción. */
    fun ensureRunning(ctx: Context) {
        val p = Prefs.get(ctx).current
        try {
            when {
                p.mode == Mode.EMISOR -> EmisorService.start(ctx)
                p.mode == Mode.BOCINA && p.pairing != null -> BocinaService.start(ctx)
            }
        } catch (e: Exception) {
            // Android 12+ puede negar iniciar servicios desde segundo plano si la app tiene
            // restricción de batería. Con "Batería sin restricciones" no pasa.
            Log.w(TAG, "No se pudo iniciar el servicio en segundo plano", e)
        }
    }

    fun schedule(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<KeepAliveWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("keepalive", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    /** Programa un reinicio en unos segundos (se usa cuando quitan la app de recientes). */
    fun restartSoon(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            ctx, 7, Intent(ctx, RestartReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + 3_000, pi)
    }

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ACTIVE) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ACTIVE, "SuenaPago activo", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Aviso fijo que mantiene SuenaPago funcionando en segundo plano"
                    setShowBadge(false)
                }
            )
        }
    }
}

class KeepAliveWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        KeepAlive.ensureRunning(applicationContext)
        return Result.success()
    }
}

class RestartReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) = KeepAlive.ensureRunning(ctx)
}

/**
 * Pantalla de "Inicio automático" de cada marca. Sin este permiso, Xiaomi y otras marcas
 * matan la app por completo al cerrarla y nada la puede volver a abrir.
 */
object AutoStart {
    private val known = listOf(
        "xiaomi" to ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
        "redmi" to ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
        "poco" to ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
        "oppo" to ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
        "realme" to ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
        "vivo" to ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
        "huawei" to ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        "honor" to ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        // Samsung: Batería > Límites de uso en segundo plano > "Apps que nunca se suspenden".
        "samsung" to ComponentName("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
        "samsung" to ComponentName("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"),
        "samsung" to ComponentName("com.samsung.android.sm", "com.samsung.android.sm.ui.battery.BatteryActivity"),
    )

    private val brand get() = (Build.MANUFACTURER ?: "").lowercase()

    /** true en marcas que cierran apps agresivamente. */
    val needed: Boolean get() = known.any { brand.contains(it.first) }

    val isSamsung: Boolean get() = brand.contains("samsung")

    val brandLabel: String get() = (Build.MANUFACTURER ?: "tu celular").replaceFirstChar { it.uppercase() }

    /** Título de la fila en la lista de control. */
    val title: String get() = if (isSamsung) "Nunca suspender (Samsung)" else "Inicio automático ($brandLabel)"

    /** Qué tiene que hacer la persona en la pantalla que se abre. */
    val hint: String get() = if (isSamsung)
        "En “Aplicaciones sin autosuspensión” (o “Apps que nunca se suspenden”) agrega SuenaPago. Si no aparece, ya está protegida."
    else "Actívalo para que SuenaPago vuelva sola si la cierras o reinicias el celular"

    /** Abre la pantalla de inicio automático; si no existe, la ficha de la app. */
    fun open(ctx: Context) {
        val candidates = known.filter { brand.contains(it.first) }.map { Intent().setComponent(it.second) } +
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
        for (i in candidates) {
            try {
                ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: Exception) {
            }
        }
    }
}
