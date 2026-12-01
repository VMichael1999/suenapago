package pe.suenapago.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pe.suenapago.core.ParseResult
import pe.suenapago.core.Speech
import pe.suenapago.core.YapeParser
import pe.suenapago.data.CaptureLog
import pe.suenapago.data.EventLog
import pe.suenapago.data.Prefs
import pe.suenapago.emisor.YapeListenerService
import pe.suenapago.speech.Announcer

/**
 * Para confirmar el formato real de las notificaciones de Yape (fase F0 del plan)
 * y probar el lector sin esperar un Yape real.
 */
@Composable
fun DiagnosticsScreen(a: AppActions) {
    val ctx = LocalContext.current
    val prefs = Prefs.get(ctx)
    val s by prefs.state.collectAsStateWithLifecycle()
    val captures by CaptureLog.get(ctx).items.collectAsStateWithLifecycle()
    val events by EventLog.get(ctx).items.collectAsStateWithLifecycle()
    val listenerOn by YapeListenerService.isConnected.collectAsStateWithLifecycle()
    val tts by Announcer.get(ctx).status.collectAsStateWithLifecycle()
    val engine by Announcer.get(ctx).engineName.collectAsStateWithLifecycle()
    var sample by remember { mutableStateOf("Confirmación de Pago | Yape! Daniela Tor te envió un pago por S/ 5. El cód. de seguridad es: 482") }
    var confirmClear by remember { mutableStateOf(false) }
    val parsed = YapeParser.parse(sample)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TopBar("Diagnóstico", onBack = a::back)

        Section {
            CheckRow("Acceso a notificaciones", if (a.hasNotificationAccess()) "Concedido" else "No concedido", if (a.hasNotificationAccess()) Tone.OK else Tone.BAD)
            CheckRow("Servicio de lectura", if (listenerOn) "Conectado por Android" else "No conectado (abre Yape o reinicia el acceso)", if (listenerOn) Tone.OK else Tone.WARN)
            CheckRow("Voz", when (tts) {
                Announcer.Status.READY -> "Lista en español · $engine"
                Announcer.Status.STARTING -> "Iniciando…"
                Announcer.Status.NO_SPANISH -> "Sin voz en español"
                Announcer.Status.ERROR -> "Error del motor de voz"
            }, if (tts == Announcer.Status.READY) Tone.OK else Tone.WARN)
            CheckRow("Paquetes vigilados", s.yapePackages.joinToString(), Tone.NEUTRAL)
        }

        Section {
            Text("Probar el lector", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(value = sample, onValueChange = { sample = it }, label = { Text("Texto de una notificación") }, modifier = Modifier.fillMaxWidth())
            Text(YapeListenerService.describe(parsed), fontFamily = Mono, fontSize = 13.sp)
            val phrase = when (parsed) {
                is ParseResult.Payment -> Speech.phraseFor(parsed.amountCents, parsed.sender, parsed.securityCode, s.speech)
                ParseResult.HiddenContent -> Speech.HIDDEN_PHRASE
                else -> null
            }
            if (phrase != null) {
                Text("Dirá: “$phrase”", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { Announcer.get(ctx).say(phrase, s.speechRate, s.chime) }) { Text("Escuchar") }
            }
        }

        Section {
            ToggleRow(
                "Guardar avisos capturados",
                "Guarda el texto de los avisos de Yape (y de apps con “yape” o “bcp” en el nombre) para revisar el formato",
                s.captureEnabled, prefs::setCapture,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { a.copy("Avisos SuenaPago", captures.joinToString("\n\n") { dayTime(it.ts) + "\n" + it.asReport() }) },
                    enabled = captures.isNotEmpty(),
                ) { Text("Copiar todo") }
                if (!confirmClear) {
                    TextButton(onClick = { confirmClear = true }, enabled = captures.isNotEmpty()) { Text("Borrar") }
                } else {
                    TextButton(onClick = { CaptureLog.get(ctx).clear(); confirmClear = false }) { Text("Sí, borrar", color = badColor()) }
                }
            }
        }

        // Registro de actividad: qué hizo la app por dentro (sirve para ver por qué un Yape no sonó).
        Section {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Registro de actividad", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(
                    onClick = { a.copy("Registro SuenaPago", events.joinToString("\n") { dayTime(it.ts) + "  " + it.text }) },
                    enabled = events.isNotEmpty(),
                ) { Text("Copiar") }
                TextButton(onClick = { EventLog.get(ctx).clear() }, enabled = events.isNotEmpty()) { Text("Borrar") }
            }
            if (events.isEmpty()) EmptyNote("Sin actividad todavía.")
            events.take(40).forEach { e ->
                Text("${dayTime(e.ts)}  ${e.text}", fontFamily = Mono, fontSize = 12.sp)
            }
        }

        Text("Avisos capturados (${captures.size})", style = MaterialTheme.typography.titleMedium)
        if (captures.isEmpty()) {
            EmptyNote("Todavía no se capturó ningún aviso de Yape. Pide que te yapeen 1 sol y vuelve aquí.")
        }
        captures.forEach { c ->
            Section {
                Text(dayTime(c.ts), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SelectionContainer { Text(c.asReport(), fontFamily = Mono, fontSize = 12.sp) }
                TextButton(onClick = { sample = listOf(c.title, c.bigText.ifEmpty { c.text }).filter { it.isNotBlank() }.joinToString(" | ") }) {
                    Text("Probar en el lector")
                }
            }
        }
    }
}
