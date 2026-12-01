package pe.suenapago

import android.app.Application
import pe.suenapago.bocina.BocinaService
import pe.suenapago.data.EventLog
import pe.suenapago.data.Mode
import pe.suenapago.data.Prefs
import pe.suenapago.emisor.Dispatcher

class SuenaPagoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        installCrashLogger()
        BocinaService.ensureChannel(this)
        KeepAlive.ensureChannel(this)
        val p = Prefs.get(this).current
        if (p.mode != Mode.NONE) EventLog.log(this, "App iniciada")
        if (p.mode == Mode.EMISOR && p.pairing != null) Dispatcher.scheduleHeartbeat(this)
        if (p.mode != Mode.NONE) {
            KeepAlive.schedule(this)
            KeepAlive.ensureRunning(this)
        }
    }

    /** Si la app se cae, deja el motivo en el Registro de actividad (Diagnóstico) antes de cerrarse. */
    private fun installCrashLogger() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                val where = e.stackTrace.firstOrNull { it.className.startsWith("pe.suenapago") }
                EventLog.log(this, "ERROR, la app se cerró: ${e.javaClass.simpleName}: ${e.message?.take(120)}" +
                    (where?.let { " en ${it.fileName}:${it.lineNumber}" } ?: ""))
            }
            previous?.uncaughtException(t, e)
        }
    }
}
