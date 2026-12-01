package pe.suenapago.emisor

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import pe.suenapago.core.Speech
import pe.suenapago.core.WireEvent
import pe.suenapago.data.HistoryEntry
import pe.suenapago.data.HistoryStore
import pe.suenapago.data.Mode
import pe.suenapago.data.Prefs
import pe.suenapago.relay.RelayClient
import pe.suenapago.speech.Announcer
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Qué hacer con un Yape detectado en el celular Emisor:
 *  1. guardarlo en el historial,
 *  2. decirlo en este mismo celular si está activado "anunciar aquí",
 *  3. enviarlo cifrado a las bocinas; si no hay internet, WorkManager reintenta.
 */
object Dispatcher {

    private const val TAG = "Dispatcher"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * [announce] es false para Yapes viejos recuperados al reconectar: se guardan y se envían
     * (la bocina decide según su antigüedad), pero no se dicen en este celular.
     */
    fun onYape(ctx: Context, event: WireEvent, announce: Boolean = true) {
        val prefs = Prefs.get(ctx).current
        val history = HistoryStore.get(ctx)
        val speakHere = prefs.speakLocally && announce
        val isNew = history.add(
            HistoryEntry(
                id = event.id,
                amountCents = event.amountCents,
                sender = event.sender,
                code = event.code,
                ts = event.ts,
                announced = speakHere,
                delivered = prefs.pairing == null,
                hidden = event.type == WireEvent.Type.HIDDEN,
            )
        )
        if (!isNew) return

        if (speakHere) speakLocally(ctx, event)
        if (prefs.mode == Mode.EMISOR && prefs.pairing != null) send(ctx, event)
    }

    fun speakLocally(ctx: Context, event: WireEvent) {
        val p = Prefs.get(ctx).current
        val text = when (event.type) {
            WireEvent.Type.PAYMENT -> {
                if (event.amountCents < p.minAmountCents) return
                Speech.phraseFor(event.amountCents, event.sender, event.code, p.speech)
            }
            WireEvent.Type.HIDDEN -> Speech.HIDDEN_PHRASE
            WireEvent.Type.TEST -> Speech.TEST_PHRASE
            WireEvent.Type.HEARTBEAT -> return
        }
        // Las pruebas se dicen una vez; los Yapes, las veces configuradas (máx. 3).
        val times = if (event.type == WireEvent.Type.TEST) 1 else p.announceTimes
        Announcer.get(ctx).say(text, p.speechRate, p.chime, times)
    }

    fun sendTest(ctx: Context) {
        val p = Prefs.get(ctx).current
        send(ctx, WireEvent(WireEvent.Type.TEST, UUID.randomUUID().toString(), System.currentTimeMillis(), p.deviceName))
    }

    private fun send(ctx: Context, event: WireEvent) {
        val pairing = Prefs.get(ctx).current.pairing ?: return
        val json = event.copy(device = Prefs.get(ctx).current.deviceName).toJson()
        scope.launch {
            try {
                RelayClient.publish(pairing, json)
                HistoryStore.get(ctx).markDelivered(event.id)
            } catch (e: Exception) {
                Log.w(TAG, "Envío directo falló, se reintenta con WorkManager", e)
                enqueueRetry(ctx, event.id, json)
            }
        }
    }

    private fun enqueueRetry(ctx: Context, id: String, json: String) {
        val req = OneTimeWorkRequestBuilder<PublishWorker>()
            .setInputData(workDataOf(PublishWorker.K_ID to id, PublishWorker.K_JSON to json))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork("pub-$id", ExistingWorkPolicy.KEEP, req)
    }

    /** Latido cada 15 min para que la bocina sepa que el emisor sigue vivo. */
    fun scheduleHeartbeat(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<HeartbeatWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("heartbeat", ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    fun cancelHeartbeat(ctx: Context) {
        WorkManager.getInstance(ctx).cancelUniqueWork("heartbeat")
    }
}

class PublishWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val pairing = Prefs.get(applicationContext).current.pairing ?: return Result.success()
        val id = inputData.getString(K_ID) ?: return Result.failure()
        val json = inputData.getString(K_JSON) ?: return Result.failure()
        // No tiene sentido anunciar un Yape de hace horas: se descarta tras 6 h de reintentos.
        if (runAttemptCount > 25) return Result.failure()
        return try {
            RelayClient.publish(pairing, json)
            HistoryStore.get(applicationContext).markDelivered(id)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val K_ID = "id"
        const val K_JSON = "json"
    }
}

class HeartbeatWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val p = Prefs.get(applicationContext).current
        if (p.mode != Mode.EMISOR) return Result.success()
        val pairing = p.pairing ?: return Result.success()
        val ev = WireEvent(WireEvent.Type.HEARTBEAT, UUID.randomUUID().toString(), System.currentTimeMillis(), p.deviceName)
        return try {
            RelayClient.publish(pairing, ev.toJson()); Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
