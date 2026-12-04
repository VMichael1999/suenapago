package pe.suenapago.ui

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pe.suenapago.core.NameMode
import pe.suenapago.core.Speech
import pe.suenapago.core.SpeechTemplate
import pe.suenapago.core.YapeParser
import pe.suenapago.data.HistoryStore
import pe.suenapago.data.Mode
import pe.suenapago.data.Prefs
import pe.suenapago.speech.Announcer
import pe.suenapago.speech.CloudVoice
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
    var unlinking by remember { mutableStateOf(false) }

    if (unlinking) Hoja("¿Desvincular este celular?", { unlinking = false }) {
        HojaTexto(
            (if (s.mode == Mode.EMISOR) "Las bocinas conectadas dejarán de anunciar tus Yapes. Si vuelves a usarlo para recibir Yapes, se crea un código nuevo y hay que conectarlas otra vez."
            else "Esta bocina dejará de anunciar Yapes hasta que la conectes con un código.") +
                " Tu historial y tus ajustes se quedan guardados.",
        )
        Boton("Sí, desvincular", { unlinking = false; a.unlink() }, estilo = EstiloBoton.MAL)
        Spacer(Modifier.height(10.dp))
        Boton("Cancelar", { unlinking = false }, estilo = EstiloBoton.LINEA)
    }

    val escucha: @Composable ColumnScope.() -> Unit = {

        Grupo("Cómo se escucha", arriba = 20.dp) {
            Caja {
                val frase = Speech.phraseFor(500, "Michael", null, s.speech)
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 4.dp)) {
                    Lbl("Va a decir", Modifier.padding(bottom = 10.dp))
                    Text(
                        "“$frase”", color = Palette.Ink,
                        style = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 23.sp, letterSpacing = (-0.01).em),
                    )
                    Boton(
                        "Escuchar", {
                            Announcer.get(ctx).say(frase, s.speechRate, s.chime, s.announceTimes)
                        },
                        Modifier.padding(top = 14.dp), EstiloBoton.SOFT, Ico.PLAY, chico = true,
                    )
                }
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 6.dp)) {
                    Lbl("¿Qué nombre decir?", Modifier.padding(bottom = 10.dp))
                    val modos = NameMode.entries
                    val cual = modos.indexOf(s.speech.nameMode).coerceAtLeast(0)
                    SelectorPildora(
                        modos.map { m -> when (m) { NameMode.FIRST -> "Solo nombre"; NameMode.FULL -> "Con apellido"; NameMode.NONE -> "Sin nombre" } },
                        cual, { prefs.setNameMode(modos[it]) },
                    )
                }
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)) {
                    var frasePropia by remember { mutableStateOf(s.speech.custom) }
                    Lbl("Tu propia frase (opcional)", Modifier.padding(bottom = 10.dp))
                    OutlinedTextField(
                        value = frasePropia, onValueChange = { frasePropia = it.take(140); prefs.setCustomPhrase(frasePropia) },
                        placeholder = { Text("Ej.: Llegó un yape de {monto} de {nombre}") },
                        minLines = 2, modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Boton("+ monto", { frasePropia = (frasePropia.trimEnd() + " " + Speech.SLOT_AMOUNT).trim(); prefs.setCustomPhrase(frasePropia) }, estilo = EstiloBoton.SOFT, chico = true, completo = false)
                        Boton("+ nombre", { frasePropia = (frasePropia.trimEnd() + " " + Speech.SLOT_NAME).trim(); prefs.setCustomPhrase(frasePropia) }, estilo = EstiloBoton.SOFT, chico = true, completo = false)
                        if (frasePropia.isNotBlank()) Txt("Borrar", { frasePropia = ""; prefs.setCustomPhrase("") })
                    }
                    Text(
                        "{monto} y {nombre} se cambian solos por el Yape que llegue; el resto lo dice tal cual. Vacía = frase normal.",
                        Modifier.padding(top = 8.dp), color = Palette.Ink3, style = TextStyle(fontFamily = Texto, fontSize = 12.5.sp, lineHeight = 19.sp),
                    )
                }
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)) {
                    Lbl("Velocidad de la voz", Modifier.padding(bottom = 10.dp))
                    val rateIdx = Prefs.RATES.indices.minByOrNull { abs(Prefs.RATES[it].second - s.speechRate) } ?: 1
                    SelectorPildora(Prefs.RATES.map { it.first }, rateIdx, { i -> prefs.setRate(Prefs.RATES[i].second) })
                }
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 18.dp)) {
                    Lbl("¿Cuántas veces decir cada Yape?", Modifier.padding(bottom = 10.dp))
                    SelectorPildora(
                        listOf("Una vez", "Dos veces", "Tres veces"), s.announceTimes - 1,
                        { i -> if (i == 0) prefs.setRepeatEnabled(false) else { prefs.setRepeatTimes(i + 1); prefs.setRepeatEnabled(true) } },
                    )
                }
            }
        }

    }
    val resto: @Composable ColumnScope.() -> Unit = {
        VozGrupo(s, prefs)

        if (s.mode == Mode.BOCINA) {
            Grupo("Pantalla") {
                Caja {
                    FilaAjuste(
                        Ico.PANTALLA, "Pantalla siempre encendida", "Útil si la bocina está en el mostrador conectada al cargador",
                        derecha = { AppSwitch(s.keepScreenOn, prefs::setKeepScreenOn) },
                    )
                }
            }
        }

        Grupo("Conexión") {
            Caja {
                FilaAjuste(
                    Ico.ENLACE, "Desvincular este celular",
                    if (s.mode == Mode.EMISOR) "Las bocinas conectadas dejan de sonar" else "Para conectarla con otro código",
                    chevron = true, onClick = { unlinking = true },
                )
            }
        }

        Grupo("Ayuda") {
            Caja {
                FilaAjuste(Ico.LISTA, "Historial de Yapes", chevron = true, onClick = { a.navigate(Route.HISTORY) })
                FilaAjuste(
                    Ico.CHECK, "Revisar la configuración paso a paso", chevron = true, divisor = true,
                    onClick = {
                        // Vuelve a mostrar la guía (prueba de sonido y ajuste de la marca).
                        prefs.setSoundOk(false); prefs.setAutostartDone(false); a.back()
                    },
                )
                FilaAjuste(
                    Ico.AJUSTES, if (advanced) "Ocultar opciones avanzadas" else "Opciones avanzadas", chevron = true, divisor = true,
                    onClick = { advanced = !advanced },
                )
            }
        }
        AnimatedVisibility(advanced) {
            Column(Modifier.padding(horizontal = 18.dp).padding(top = 14.dp)) { AdvancedSettings(a) }
        }

        Text(
            "SuenaPago 0.5.2 · No es una app oficial de Yape ni del BCP.",
            Modifier.padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 32.dp), color = Palette.Ink3,
            style = TextStyle(fontFamily = Texto, fontSize = 12.5.sp),
        )
    }

    if (esAncha()) {
        // Horizontal: a la izquierda cómo suena (lo que más se toca); a la derecha voz, pantalla y ayuda.
        DosPaneles(
            izquierda = { Nav("Ajustes", onBack = a::back); escucha() },
            derecha = { Spacer(Modifier.height(50.dp)); resto() },
        )
    } else {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Nav("Ajustes", onBack = a::back)
            escucha()
            resto()
        }
    }
}

/** Elegir la voz: la del celular (por defecto) o una voz en la nube con clave propia. */
@Composable
private fun VozGrupo(s: Prefs.State, prefs: Prefs) {
    val ctx = LocalContext.current
    var key by remember { mutableStateOf(s.cloudKey) }
    var voice by remember { mutableStateOf(s.cloudVoiceId) }
    var err by remember { mutableStateOf<String?>(null) }
    Grupo("Voz") {
        Caja {
            if (!Prefs.FIJA) Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = if (s.cloudVoice) 6.dp else 18.dp)) {
                Lbl("¿Qué voz usar?", Modifier.padding(bottom = 10.dp))
                SelectorPildora(listOf("La del celular", "Voz en la nube"), if (s.cloudVoice) 1 else 0, { prefs.setCloudVoice(it == 1) })
            }
            if (s.cloudVoice) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!Prefs.FIJA) SelectorPildora(listOf("ElevenLabs", "Fish Audio"), if (s.cloudFish) 1 else 0, { prefs.setCloudFish(it == 1) })
                    if (!Prefs.FIJA) OutlinedTextField(
                        value = key, onValueChange = { key = it; prefs.setCloudKey(it) },
                        label = { Text(if (s.cloudFish) "Clave de Fish Audio" else "Clave de ElevenLabs") }, singleLine = true,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = voice, onValueChange = { voice = it; prefs.setCloudVoiceId(it) },
                        label = { Text(if (s.cloudFish) "Enlace o código de la voz" else "Identificador de la voz") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Boton(
                        "Probar esta voz", {
                            val frase = Speech.phraseFor(500, "Michael", null, s.speech)
                            Announcer.get(ctx).say(frase, s.speechRate, s.chime, 1)
                            err = null
                        },
                        estilo = EstiloBoton.SOFT, icono = Ico.PLAY, chico = true, enabled = s.cloudKey.isNotBlank() && s.cloudVoiceId.isNotBlank(),
                    )
                    err?.let { Text(it, color = Palette.Ink2) }
                    Text(
                        "Usa solo voces que tengas derecho a usar. SuenaPago no trae voces de personajes ni de otras personas. " +
                            "Cada frase nueva se pide una vez y se guarda; si falla o no hay internet, habla la voz del celular.",
                        color = Palette.Ink3, style = TextStyle(fontFamily = Texto, fontSize = 12.5.sp, lineHeight = 19.sp),
                    )
                    Txt("Borrar audios guardados (${CloudVoice.cacheCount(ctx)})", { CloudVoice.clearCache(ctx); err = "Listo, se borraron los audios guardados." })
                }
            }
        }
    }
}

@Composable
private fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) =
    SelectorPildora(options, selected, onSelect)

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
