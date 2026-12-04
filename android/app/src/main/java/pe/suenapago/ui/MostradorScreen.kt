package pe.suenapago.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import pe.suenapago.bocina.BocinaService
import pe.suenapago.bocina.Connection
import pe.suenapago.data.HistoryStore
import pe.suenapago.data.Prefs
import pe.suenapago.speech.Announcer

/**
 * Modo mostrador: el celular bocina vive boca arriba junto a la caja y se mira desde dos metros.
 * Una sola cosa que leer (el total), una sola cosa que tocar (repetir el último).
 */
@Composable
fun MostradorScreen() {
    val ctx = LocalContext.current
    val prefs = Prefs.get(ctx)
    val state by prefs.state.collectAsStateWithLifecycle()
    val conn by BocinaService.connection.collectAsStateWithLifecycle()
    val history by HistoryStore.get(ctx).items.collectAsStateWithLifecycle()
    val announcer = Announcer.get(ctx)
    val speaking by announcer.speaking.collectAsStateWithLifecycle()
    val tts by announcer.status.collectAsStateWithLifecycle()
    val last by announcer.lastSpoken.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }

    val hoy = history.filter { it.ts >= HistoryStore.startOfToday() }
    val ultimo = history.maxByOrNull { it.ts }
    val sinVoz = tts == Announcer.Status.NO_SPANISH || tts == Announcer.Status.ERROR
    val lastSeen = prefs.emisorLastSeen
    val sinSenal = lastSeen > 0 && now - lastSeen > 40 * 60_000
    val (lamp, palabra) = when {
        sinVoz -> Lamp.BAD to "Sin voz"
        conn is Connection.Offline -> Lamp.WARN to "Sin internet"
        conn is Connection.Stopped || conn is Connection.Connecting -> Lamp.WARN to "Reactivando"
        sinSenal -> Lamp.WARN to "Sin señal"
        else -> Lamp.OK to "Escuchando"
    }
    val vu = when {
        speaking -> VuEstado.HABLANDO
        lamp == Lamp.OK -> VuEstado.REPOSO
        else -> VuEstado.MUDO
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Lampara(lamp, palabra, Modifier.weight(1f).padding(start = 4.dp))
            BotonRedondo(onClick = { prefs.setKioskMode(false) }, descripcion = "Salir del modo mostrador") {
                Icon(Icons.Filled.Close, contentDescription = null)
            }
        }

        Column(
            Modifier.weight(1f).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
        ) {
            Vumetro(vu, alto = 92.dp, ancho = 13.dp, espacio = 9.dp)
            Text(
                "TOTAL DE HOY · ${hoy.size} ${if (hoy.size == 1) "YAPE" else "YAPES"}",
                style = MaterialTheme.typography.labelMedium, color = Palette.Ink3, textAlign = TextAlign.Center,
            )
            MontoGrande(hoy.sumOf { it.amountCents })
            Text(
                if (speaking) "Diciendo un Yape…" else "Esperando Yapes",
                style = MaterialTheme.typography.bodyLarge, color = if (speaking) Palette.Ac2 else Palette.Ink2,
            )
        }

        if (ultimo != null) {
            FilaYape(ultimo, hhmm(ultimo.ts))
            Spacer(Modifier.height(12.dp))
        }
        Button(
            onClick = { last?.let { announcer.say(it, state.speechRate, state.chime) } },
            enabled = last != null,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().height(64.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Palette.Ac, contentColor = Palette.OnAc),
        ) { Text("Repetir el último", style = MaterialTheme.typography.labelLarge) }
    }
}
