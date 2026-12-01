package pe.suenapago.emisor

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import pe.suenapago.core.NotificationParts
import pe.suenapago.core.NotificationReader
import pe.suenapago.core.Pairing
import pe.suenapago.core.ParseResult
import pe.suenapago.core.Speech
import pe.suenapago.core.WireEvent
import pe.suenapago.core.YapeParser
import pe.suenapago.data.CaptureLog
import pe.suenapago.data.CapturedNotification
import pe.suenapago.data.EventLog
import pe.suenapago.data.Prefs
import pe.suenapago.data.SeenStore

/**
 * Escucha las notificaciones del celular y solo procesa las de Yape.
 * Android lo mantiene vivo mientras el usuario le dé "acceso a notificaciones".
 */
class YapeListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        connected.value = true
        Log.i(TAG, "Listener conectado")
        EventLog.log(applicationContext, "Lector de avisos conectado")
        // Android nos enlazó (p. ej. tras reiniciar o tras cerrar la app): levantar el servicio.
        pe.suenapago.KeepAlive.ensureRunning(applicationContext)
        // Recuperar Yapes que llegaron mientras la app estaba detenida (siguen en la barra).
        try {
            activeNotifications?.forEach { handle(applicationContext, it, catchUp = true) }
        } catch (e: Exception) {
            Log.w(TAG, "No se pudieron revisar los avisos activos", e)
        }
    }

    override fun onListenerDisconnected() {
        connected.value = false
        EventLog.log(applicationContext, "Lector de avisos desconectado: pidiendo reconexión")
        // Pide al sistema que vuelva a enlazarnos (pasa a veces tras actualizar la app).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            requestRebind(ComponentName(this, YapeListenerService::class.java))
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        try {
            handle(applicationContext, sbn, catchUp = false)
        } catch (e: Exception) {
            Log.e(TAG, "Error procesando notificación", e)
            EventLog.log(applicationContext, "Error al leer un aviso: ${e.javaClass.simpleName}")
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName in Prefs.get(applicationContext).current.yapePackages) {
            SeenStore.get(applicationContext).forget(sbn.key)
        }
    }

    companion object {
        private const val TAG = "YapeListener"

        /** Al recuperar avisos tras reconectar, solo se anuncian los de los últimos 5 minutos. */
        private const val CATCH_UP_ANNOUNCE_MS = 5 * 60_000L

        /** true mientras Android nos tiene enlazados (lo usa la UI). */
        val connected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = connected

        fun hasAccess(ctx: Context): Boolean {
            val flat = Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners") ?: return false
            val me = ComponentName(ctx, YapeListenerService::class.java)
            return flat.split(':').any { ComponentName.unflattenFromString(it) == me }
        }

        private fun extract(n: Notification): NotificationParts {
            val ex: Bundle = n.extras ?: Bundle()
            val lines = ex.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
                ?.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }.orEmpty()
            @Suppress("DEPRECATION")
            val msgs: Array<Parcelable>? = ex.getParcelableArray(Notification.EXTRA_MESSAGES)
            val messages = msgs?.mapNotNull { (it as? Bundle)?.getCharSequence("text")?.toString()?.takeIf { s -> s.isNotBlank() } }.orEmpty()
            return NotificationParts(
                title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
                text = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
                big = ex.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty(),
                sub = ex.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty(),
                lines = lines,
                messages = messages,
                ticker = n.tickerText?.toString().orEmpty(),
            )
        }

        internal fun handle(ctx: Context, sbn: StatusBarNotification, catchUp: Boolean) {
            val prefs = Prefs.get(ctx).current
            val pkg = sbn.packageName ?: return
            val isYape = pkg in prefs.yapePackages
            // En modo captura también guardamos apps "parecidas" para descubrir el paquete correcto.
            val looksLikeYape = isYape || pkg.contains("yape", true) || pkg.contains("bcp", true)
            if (!looksLikeYape) return

            val n = sbn.notification ?: return
            if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

            val parts = extract(n)
            val (payments, summary) = NotificationReader.paymentsIn(parts)

            if (prefs.captureEnabled && !catchUp) {
                CaptureLog.get(ctx).add(
                    CapturedNotification(
                        ts = System.currentTimeMillis(), pkg = pkg, title = parts.title, text = parts.text, bigText = parts.big,
                        extra = listOf(
                            "sub=${parts.sub}", "lines=${parts.lines.joinToString(" / ")}",
                            "msgs=${parts.messages.joinToString(" / ")}", "ticker=${parts.ticker}", "cat=${n.category}",
                        ).filter { !it.endsWith("=") && !it.endsWith("=null") }.joinToString(" · "),
                        result = (if (payments.size > 1) "${payments.size} pagos: " else "") +
                            payments.ifEmpty { listOf(summary) }.joinToString(" | ") { describe(it) } +
                            if (isYape) "" else " (paquete no configurado)",
                    )
                )
            }
            if (!isYape) return

            // Solo los pagos que no se habían visto en este aviso (Yape puede re-publicarlo agrupado).
            val seen = SeenStore.get(ctx)
            val eventTs = sbn.postTime.takeIf { it > 0 } ?: System.currentTimeMillis()
            val announce = !catchUp || System.currentTimeMillis() - eventTs < CATCH_UP_ANNOUNCE_MS

            if (payments.isNotEmpty()) {
                // Identidad de cada pago (sin hora). SeenTracker decide qué es nuevo:
                // un aviso de un solo pago usa además la hora (`when`) para distinguir pagos idénticos;
                // un aviso agrupado cuenta las líneas para no repetir las anteriores.
                val single = payments.size == 1 && parts.lines.isEmpty() && parts.messages.isEmpty()
                val hashes = payments.map { Pairing.sha256Hex("${it.amountCents}|${it.sender}|${it.securityCode}") }
                val fresh = seen.fresh(sbn.key, hashes, single, n.`when`).toMutableList()
                payments.zip(hashes).forEach { (pay, h) ->
                    if (!fresh.remove(h)) return@forEach
                    val id = Pairing.sha256Hex("$pkg|${sbn.key}|$h|$eventTs|${System.nanoTime()}").take(20)
                    EventLog.log(ctx, (if (catchUp) "Recuperado: " else "Yape leído: ") +
                        "${Speech.money(pay.amountCents)} de ${pay.sender}")
                    Dispatcher.onYape(
                        ctx,
                        WireEvent(WireEvent.Type.PAYMENT, id, eventTs,
                            amountCents = pay.amountCents, sender = pay.sender, code = pay.securityCode),
                        announce = announce,
                    )
                }
            } else if (summary == ParseResult.HiddenContent && prefs.announceHidden) {
                val h = "hidden|${n.`when`}"
                if (seen.fresh(sbn.key, listOf("hidden"), single = true, whenTs = n.`when`).isNotEmpty()) {
                    EventLog.log(ctx, "Yape con contenido oculto por Android")
                    val id = Pairing.sha256Hex("$pkg|${sbn.key}|$h").take(20)
                    Dispatcher.onYape(ctx, WireEvent(WireEvent.Type.HIDDEN, id, eventTs), announce = announce)
                }
            } else if (!catchUp && summary is ParseResult.Unknown) {
                EventLog.log(ctx, "Aviso de Yape no reconocido (ver Avisos capturados)")
            }
        }

        fun describe(r: ParseResult): String = when (r) {
            is ParseResult.Payment -> "PAGO ${Speech.money(r.amountCents)} de ${r.sender}" +
                (r.securityCode?.let { " · cód. $it" } ?: "")
            ParseResult.HiddenContent -> "CONTENIDO OCULTO por Android"
            is ParseResult.Ignored -> "IGNORADO: ${r.reason}"
            ParseResult.Unknown -> "NO RECONOCIDO"
        }
    }
}
