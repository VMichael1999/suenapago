package pe.suenapago.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import pe.suenapago.bocina.BocinaService
import pe.suenapago.bocina.Connection
import pe.suenapago.core.Speech
import pe.suenapago.data.HistoryStore
import pe.suenapago.data.Mode
import pe.suenapago.data.Prefs
import pe.suenapago.emisor.EmisorService
import pe.suenapago.speech.Announcer

/**
 * Modo mostrador: el celular vive boca arriba junto a la caja y se mira desde dos metros.
 * Una sola cosa que leer (el total), una sola cosa que tocar (repetir el último).
 */
@Composable
fun MostradorScreen() {
    val ctx = LocalContext.current
    val prefs = Prefs.get(ctx)
    val state by prefs.state.collectAsStateWithLifecycle()
    val conn by BocinaService.connection.collectAsStateWithLifecycle()
    val serviceOn by EmisorService.running.collectAsStateWithLifecycle()
    val history by HistoryStore.get(ctx).items.collectAsStateWithLifecycle()
    val announcer = Announcer.get(ctx)
    val speaking by announcer.speaking.collectAsStateWithLifecycle()
    val tts by announcer.status.collectAsStateWithLifecycle()
    val last by announcer.lastSpoken.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }

    val hoy = history.filter { it.ts >= HistoryStore.startOfToday() }
    val ultimo = hoy.maxByOrNull { it.ts }
    val total = rememberConteo(hoy.sumOf { it.amountCents }, 1100)
    val sinVoz = (state.mode == Mode.BOCINA || state.speakLocally) && (tts == Announcer.Status.NO_SPANISH || tts == Announcer.Status.ERROR)
    val lastSeen = prefs.emisorLastSeen
    val sinSenal = state.mode == Mode.BOCINA && lastSeen > 0 && now - lastSeen > 40 * 60_000
    val (lamp, palabra) = when {
        sinVoz -> Lamp.BAD to "Sin voz"
        state.mode == Mode.EMISOR && !serviceOn -> Lamp.WARN to "Reactivando"
        state.mode == Mode.BOCINA && conn is Connection.Offline -> Lamp.WARN to "Sin internet"
        state.mode == Mode.BOCINA && (conn is Connection.Stopped || conn is Connection.Connecting) -> Lamp.WARN to "Reactivando"
        sinSenal -> Lamp.WARN to "Sin señal"
        else -> Lamp.OK to if (state.mode == Mode.BOCINA) "Escuchando" else "Activo"
    }

    val vumetro: @Composable (Boolean) -> Unit = { bajo ->
        // En espera el vúmetro se apaga a gris oscuro; al hablar se enciende.
        Vumetro(
            if (speaking) VuEstado.HABLANDO else VuEstado.MUDO,
            barras = 9, alto = if (bajo) 64.dp else 92.dp, ancho = 13.dp, espacio = 11.dp, colorMudo = Palette.Surf3, factorMudo = 0.9f,
        )
    }
    val estado: @Composable (Modifier) -> Unit = { m ->
        Text(
            if (speaking) "Diciendo un Yape…" else "Esperando Yapes", m, textAlign = TextAlign.Center,
            color = if (speaking) Palette.Ac2 else Palette.Ink2,
            style = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = (-0.02).em),
        )
    }
    val ultimoYRepetir: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (ultimo != null) {
                UltimoYape(
                    ultimo,
                    Modifier.fillMaxWidth().tarjeta(MaterialTheme.shapes.medium).padding(horizontal = 18.dp, vertical = 16.dp),
                )
            }
            Boton(
                "Repetir el último", { last?.let { announcer.say(it, state.speechRate, state.chime) } },
                estilo = EstiloBoton.SOFT, icono = Ico.REPETIR, enabled = last != null,
            )
        }
    }

    if (esAncha()) {
        // Horizontal (el celular apoyado de lado): a la izquierda la cifra, enorme; a la derecha
        // el estado, el último Yape y repetir, al alcance del pulgar.
        Row(Modifier.fillMaxSize().padding(horizontal = 26.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Column(
                Modifier.weight(1.25f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                vumetro(true)
                Ceja("Total de hoy · ${hoy.size} ${if (hoy.size == 1) "Yape" else "Yapes"}", Palette.Ink3, Modifier.padding(top = 18.dp), size = 13f)
                MontoTexto(
                    Speech.money(total).removePrefix("S/").trim(),
                    MaterialTheme.typography.displayMedium.copy(fontSize = 96.sp, lineHeight = 96.sp), modifier = Modifier.padding(top = 6.dp),
                )
                estado(Modifier.padding(top = 6.dp))
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Lampara(lamp, palabra, Modifier.weight(1f), grande = true)
                    BotonIcono(Ico.CERRAR, "Salir del modo mostrador", { prefs.setKioskMode(false) })
                }
                Spacer(Modifier.weight(1f))
                ultimoYRepetir()
            }
        }
        return
    }

    Column(Modifier.fillMaxSize().padding(start = 26.dp, end = 26.dp, top = 16.dp, bottom = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Lampara(lamp, palabra, Modifier.weight(1f), grande = true)
            BotonIcono(Ico.CERRAR, "Salir del modo mostrador", { prefs.setKioskMode(false) })
        }

        Column(
            Modifier.weight(1f).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            vumetro(false)
            Ceja("Total de hoy · ${hoy.size} ${if (hoy.size == 1) "Yape" else "Yapes"}", Palette.Ink3, Modifier.padding(top = 26.dp), size = 13f)
            MontoTexto(
                Speech.money(total).removePrefix("S/").trim(),
                MaterialTheme.typography.displayMedium.copy(fontSize = 88.sp, lineHeight = 88.sp), modifier = Modifier.padding(top = 10.dp),
            )
            estado(Modifier.padding(top = 10.dp))
        }

        ultimoYRepetir()
        Spacer(Modifier.height(0.dp))
    }
}
