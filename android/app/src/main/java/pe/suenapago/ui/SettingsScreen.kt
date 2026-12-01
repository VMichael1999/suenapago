package pe.suenapago.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pe.suenapago.bocina.BocinaService
import pe.suenapago.core.NameMode
import pe.suenapago.core.Speech
import pe.suenapago.core.SpeechTemplate
import pe.suenapago.core.YapeParser
import pe.suenapago.data.HistoryStore
import pe.suenapago.data.Mode
import pe.suenapago.data.Prefs
import pe.suenapago.speech.Announcer
import kotlin.math.abs

/**
 * Ajustes en dos niveles:
 *  - Simples (siempre visibles): cómo suena el nombre, cuántas veces repetir, velocidad.
 *  - Avanzados (cerrados): todo lo técnico. Vienen con valores recomendados y se pueden restablecer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(a: AppActions) {
    val ctx = LocalContext.current
    val prefs = Prefs.get(ctx)
    val s by prefs.state.collectAsStateWithLifecycle()
    var advanced by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TopBar("Ajustes", onBack = a::back)

        Section {
            Text("¿Qué nombre decir?", style = MaterialTheme.typography.titleMedium)
            NameMode.entries.forEach { m ->
                Row(
                    Modifier.fillMaxWidth().selectable(selected = s.speech.nameMode == m, onClick = { prefs.setNameMode(m) }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = s.speech.nameMode == m, onClick = { prefs.setNameMode(m) })
                    Column {
                        Text(m.label, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            when (m) {
                                NameMode.FIRST -> "“…5 soles de Daniela”"
                                NameMode.FULL -> "“…5 soles de Daniela Tor”"
                                NameMode.NONE -> "“Recibiste un Yape de 5 soles”"
                            },
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Section {
            Text("¿Cuántas veces decir cada Yape?", style = MaterialTheme.typography.titleMedium)
            val times = s.announceTimes
            Segmented(listOf("1 vez", "2 veces", "3 veces"), times - 1) { i ->
                if (i == 0) prefs.setRepeatEnabled(false) else { prefs.setRepeatTimes(i + 1); prefs.setRepeatEnabled(true) }
            }
            Text("Velocidad de la voz", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
            val rateIdx = Prefs.RATES.indices.minByOrNull { abs(Prefs.RATES[it].second - s.speechRate) } ?: 1
            Segmented(Prefs.RATES.map { it.first }, rateIdx) { i -> prefs.setRate(Prefs.RATES[i].second) }
            BigButton("Escuchar cómo suena", {
                Announcer.get(ctx).say(Speech.phraseFor(1250, "Daniela Tor", "482", s.speech), s.speechRate, s.chime, s.announceTimes)
            }, Modifier.padding(top = 4.dp))
        }

        if (s.mode == Mode.BOCINA) {
            Section {
                ToggleRow("Pantalla siempre encendida", "Útil si la bocina está en el mostrador conectada al cargador", s.keepScreenOn, prefs::setKeepScreenOn)
            }
        }

        Section {
            Text("Historial y ayuda", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = { a.navigate(Route.HISTORY) }, modifier = Modifier.fillMaxWidth()) { Text("Ver historial de Yapes") }
            OutlinedButton(onClick = {
                // Vuelve a mostrar la guía (prueba de sonido y ajuste de la marca).
                prefs.setSoundOk(false); prefs.setAutostartDone(false); a.back()
            }, modifier = Modifier.fillMaxWidth()) { Text("Revisar la configuración paso a paso") }
        }

        TextButton(onClick = { advanced = !advanced }, modifier = Modifier.fillMaxWidth()) {
            Text(if (advanced) "Ocultar opciones avanzadas" else "Opciones avanzadas")
        }
        AnimatedVisibility(advanced) { AdvancedSettings(a) }

        Text(
            "SuenaPago 0.5.2 · No es una app oficial de Yape ni del BCP.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 24.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, label ->
            SegmentedButton(
                selected = selected == i,
                onClick = { onSelect(i) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
            ) { Text(label) }
        }
    }
}

/** Opciones técnicas. Ya vienen con los valores recomendados; normalmente no hay que tocarlas. */
@Composable
private fun AdvancedSettings(a: AppActions) {
    val ctx = LocalContext.current
    val prefs = Prefs.get(ctx)
    val s by prefs.state.collectAsStateWithLifecycle()
    var minText by remember { mutableStateOf(if (s.minAmountCents == 0L) "" else (s.minAmountCents / 100.0).toString()) }
    var server by remember { mutableStateOf(s.server) }
    var pkgs by remember { mutableStateOf(s.yapePackages.joinToString(", ")) }
    var name by remember { mutableStateOf(s.deviceName) }
    var confirm by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        StatusHero(
            "Solo si sabes lo que haces",
            "Estas opciones ya vienen configuradas de la mejor forma. Cámbialas solo si te lo pide soporte.",
            Tone.WARN,
        ) {
            if (confirm != "restore") {
                TextButton(onClick = { confirm = "restore" }) { Text("Restablecer valores recomendados") }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = {
                        prefs.restoreRecommended()
                        minText = ""; server = prefs.current.server; pkgs = prefs.current.yapePackages.joinToString(", ")
                        confirm = null; a.toast("Valores recomendados restablecidos")
                    }) { Text("Restablecer") }
                    TextButton(onClick = { confirm = null }) { Text("Cancelar") }
                }
            }
        }

        Section {
            Text("Voz", style = MaterialTheme.typography.titleMedium)
            SpeechTemplate.entries.forEach { t ->
                Row(
                    Modifier.fillMaxWidth().selectable(selected = s.speech.template == t, onClick = { prefs.setTemplate(t) }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = s.speech.template == t, onClick = { prefs.setTemplate(t) })
                    Text("“${t.label}”", style = MaterialTheme.typography.bodyMedium)
                }
            }
            ToggleRow("Decir el código de seguridad", "Los 3 dígitos que confirman que el Yape es real", s.speech.sayCode, prefs::setSayCode)
            ToggleRow("Tono antes de hablar", null, s.chime, prefs::setChime)
            ToggleRow("Subir volumen al anunciar", "Si el volumen está bajo, lo sube a ${s.volumePercent}% mientras habla", s.boostVolume, prefs::setBoostVolume)
            if (s.boostVolume) {
                Text("Volumen del anuncio: ${s.volumePercent}%", style = MaterialTheme.typography.bodySmall)
                Slider(value = s.volumePercent.toFloat(), onValueChange = { prefs.setVolumePercent((it / 10).toInt() * 10) }, valueRange = 30f..100f, steps = 6)
            }
            TextButton(onClick = a::openTtsSettings) { Text("Motor de voz del celular") }
        }

        Section {
            Text("Qué anunciar", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = minText,
                onValueChange = { minText = it; prefs.setMinAmount(if (it.isBlank()) 0 else YapeParser.parseAmountCents(it) ?: 0) },
                label = { Text("Anunciar desde (S/)") }, placeholder = { Text("Vacío = todos") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
            )
            ToggleRow("Anunciar Yapes con contenido oculto", "Si Android oculta el monto, igual dice “Recibiste un nuevo Yape”", s.announceHidden, prefs::setAnnounceHidden)
            if (s.mode == Mode.EMISOR) {
                ToggleRow("Hablar en este celular", "Si lo apagas, los Yapes solo suenan en la bocina", s.speakLocally, prefs::setSpeakLocally)
            }
        }

        Section {
            Text("Este celular", style = MaterialTheme.typography.titleMedium)
            Text("Uso actual: " + if (s.mode == Mode.BOCINA) "bocina" else "celular con Yape", style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(value = name, onValueChange = { name = it; prefs.setDeviceName(it) },
                label = { Text("Nombre de este celular") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            val other = if (s.mode == Mode.BOCINA) Mode.EMISOR else Mode.BOCINA
            ConfirmButton(
                label = if (other == Mode.EMISOR) "Usar como celular con Yape" else "Usar como bocina",
                warning = "Se borrará la conexión actual.",
                open = confirm == "mode", onOpen = { confirm = "mode" }, onCancel = { confirm = null },
            ) { a.chooseMode(other); confirm = null }
            if (s.mode == Mode.BOCINA && s.pairing != null) {
                ConfirmButton("Desconectar del celular con Yape", "Esta bocina dejará de sonar hasta que la conectes otra vez.",
                    confirm == "unlink", { confirm = "unlink" }, { confirm = null }) {
                    BocinaService.stop(ctx); prefs.setPairing(null); confirm = null
                }
            }
            ConfirmButton("Borrar todo el historial", "Se borrarán todos los Yapes guardados. No se puede deshacer.",
                confirm == "clear", { confirm = "clear" }, { confirm = null }) {
                HistoryStore.get(ctx).clear(); confirm = null
            }
        }

        Section {
            Text("Soporte técnico", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = { a.navigate(Route.DIAGNOSTICS) }, modifier = Modifier.fillMaxWidth()) { Text("Diagnóstico y registro") }
            OutlinedTextField(value = server, onValueChange = { server = it },
                label = { Text("Servidor (compatible con ntfy)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { prefs.setServer(server); a.toast("Servidor guardado") }) { Text("Guardar servidor") }
            OutlinedTextField(value = pkgs, onValueChange = { pkgs = it },
                label = { Text("Paquetes de Yape (separados por coma)") }, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { prefs.setYapePackages(pkgs.split(',').toSet()); a.toast("Paquetes guardados") }) { Text("Guardar paquetes") }
        }
    }
}

@Composable
private fun ConfirmButton(label: String, warning: String, open: Boolean, onOpen: () -> Unit, onCancel: () -> Unit, onConfirm: () -> Unit) {
    if (!open) {
        OutlinedButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) { Text(label) }
    } else {
        Text(warning, color = badColor(), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onConfirm) { Text("Sí, continuar") }
            TextButton(onClick = onCancel) { Text("Cancelar") }
        }
    }
}
