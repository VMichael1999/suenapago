package pe.suenapago.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import pe.suenapago.bocina.BocinaService
import pe.suenapago.bocina.Connection
import pe.suenapago.data.HistoryStore
import pe.suenapago.data.Prefs
import pe.suenapago.speech.Announcer

/** Pantalla principal del celular bocina. */
@Composable
fun BocinaScreen(a: AppActions) {
    val ctx = LocalContext.current
    val prefs = Prefs.get(ctx)
    val state by prefs.state.collectAsStateWithLifecycle()
    val conn by BocinaService.connection.collectAsStateWithLifecycle()
    val emisor by BocinaService.emisorName.collectAsStateWithLifecycle()
    val history by HistoryStore.get(ctx).items.collectAsStateWithLifecycle()
    val announcer = Announcer.get(ctx)
    val speaking by announcer.speaking.collectAsStateWithLifecycle()
    val last by announcer.lastSpoken.collectAsStateWithLifecycle()
    val tts by announcer.status.collectAsStateWithLifecycle()
    @Suppress("UNUSED_VARIABLE") val tick = a.refreshTick
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(state.pairing) { if (state.pairing != null && conn is Connection.Stopped) BocinaService.start(ctx) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }

    val steps = listOf(
        SetupStep(
            title = "Conecta con el celular que tiene Yape",
            body = "En el celular con Yape abre SuenaPago y toca “Mostrar código para conectar”. Luego toca aquí “Escanear código” y apunta la cámara al cuadrado.",
            done = state.pairing != null,
            content = { LinkContent(a) },
        ),
    ) + commonSteps(a)
    val setupDone = steps.all { it.done }
    val lastSeen = prefs.emisorLastSeen

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TopBar("SuenaPago · Bocina", onSettings = { a.navigate(Route.SETTINGS) })

        if (!setupDone) {
            SetupCard(steps)
        } else {
            when {
                tts == Announcer.Status.NO_SPANISH || tts == Announcer.Status.ERROR ->
                    StatusHero("Falta la voz en español", "Sin ella la bocina no puede hablar. Toca el botón y descarga “Español”.", Tone.BAD) {
                        OutlinedButton(onClick = a::openTtsSettings) { Text("Instalar voz") }
                    }
                conn is Connection.Offline -> StatusHero("Sin internet", "La bocina necesita internet (WiFi o datos). Se reconecta sola apenas vuelva.", Tone.WARN)
                conn is Connection.Stopped || conn is Connection.Connecting -> StatusHero("Conectando…", "Un momento, la bocina se está encendiendo.", Tone.WARN)
                lastSeen > 0 && now - lastSeen > 40 * 60_000 -> StatusHero(
                    "El celular con Yape no responde",
                    "Última señal ${agoText(lastSeen, now)}. Revisa que ese celular tenga internet y batería.", Tone.WARN,
                )
                else -> StatusHero("Escuchando", "Cada Yape que llegue al celular ${emisor?.let { "“$it”" } ?: "con Yape"} sonará aquí.", Tone.OK)
            }
            SpeakerCard(speaking, last ?: "Esperando Yapes…") {
                TextButton(onClick = { last?.let { announcer.say(it, state.speechRate, state.chime) } }, enabled = last != null) { Text("Repetir el último") }
            }
        }

        TodayTotal(history, HistoryStore.startOfToday())
        TodaySection(a, history, emisor = false, emptyText = if (setupDone) "Aquí aparecerán los Yapes que lleguen hoy." else "Termina la configuración de arriba para empezar.")
    }
}

/** Escanear el QR (opción principal) o escribir el código a mano. */
@Composable
private fun LinkContent(a: AppActions) {
    val ctx = LocalContext.current
    val state by Prefs.get(ctx).state.collectAsStateWithLifecycle()
    var typing by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BigButton("Escanear código", { a.scanQr { a.link(it, state.server) } })
        if (!typing) {
            TextButton(onClick = { typing = true }, modifier = Modifier.fillMaxWidth()) { Text("No puedo escanear: escribir el código") }
        } else {
            OutlinedTextField(
                value = code, onValueChange = { code = it.uppercase() },
                label = { Text("Código (24 letras y números)") },
                placeholder = { Text("ABCD-EFGH-…") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(onClick = { a.link(code, state.server) }, enabled = code.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                Text("Conectar")
            }
        }
    }
}

@Composable
private fun SpeakerCard(speaking: Boolean, text: String, actions: @Composable () -> Unit) {
    val t = rememberInfiniteTransition(label = "wave")
    val phase by t.animateFloat(0f, 1f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "phase")
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(vertical = 20.dp, horizontal = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(34.dp)) {
            listOf(0.4f, 0.8f, 1f, 0.7f, 0.5f).forEachIndexed { i, base ->
                val h = if (speaking) 8f + 26f * base * (if (i % 2 == 0) phase else 1f - phase) else 8f
                Box(Modifier.width(6.dp).height(h.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.primary))
            }
        }
        Text("“$text”", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onPrimaryContainer)
        actions()
    }
}
