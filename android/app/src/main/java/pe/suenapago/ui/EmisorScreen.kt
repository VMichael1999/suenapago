package pe.suenapago.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import pe.suenapago.AutoStart
import pe.suenapago.KeepAlive
import pe.suenapago.core.Pairing
import pe.suenapago.core.Speech
import pe.suenapago.data.HistoryStore
import pe.suenapago.data.Mode
import pe.suenapago.data.Prefs
import pe.suenapago.emisor.Dispatcher
import pe.suenapago.emisor.EmisorService
import pe.suenapago.emisor.YapeListenerService
import pe.suenapago.speech.Announcer

/** Pasos de configuración que comparten el celular con Yape y la bocina. */
@Composable
fun commonSteps(a: AppActions): List<SetupStep> {
    val ctx = LocalContext.current
    val prefs = Prefs.get(ctx)
    val state by prefs.state.collectAsStateWithLifecycle()
    val battery = a.isBatteryUnrestricted()
    val steps = mutableListOf(
        SetupStep(
            title = "Que SuenaPago nunca se apague",
            body = "Así sigue avisando aunque cierres la app o apagues la pantalla. Toca “Permitir” y luego “Permitir” otra vez en el mensaje del celular.",
            done = battery,
            action = "Permitir",
            onAction = a::requestBatteryUnrestricted,
        ),
    )
    if (AutoStart.needed) {
        steps += SetupStep(
            title = if (AutoStart.isSamsung) "Ajuste especial de Samsung" else "Ajuste especial de ${AutoStart.brandLabel}",
            body = if (AutoStart.isSamsung)
                "Samsung duerme las apps que no usas. Toca “Abrir”, entra a “Aplicaciones sin autosuspensión” (o “Apps que nunca se suspenden”) y agrega SuenaPago. Si SuenaPago no aparece en esa lista, ya está protegida: vuelve y toca “Ya lo hice”."
            else "Toca “Abrir”, busca SuenaPago en la lista y activa su interruptor (Inicio automático).",
            done = state.autostartDone,
            action = "Abrir",
            onAction = { a.openAutoStart(); prefs.setAutostartDone(true) },
            secondary = "Ya lo hice",
            onSecondary = { prefs.setAutostartDone(true) },
        )
    }
    steps += SetupStep(
        title = "Prueba el sonido",
        body = "Vamos a decir un Yape de prueba para que confirmes que se escucha.",
        done = state.soundOk,
        content = {
            SoundTest(
                onPlay = { Announcer.get(ctx).say(Speech.phraseFor(500, "Daniela Tor", null, state.speech), state.speechRate, state.chime) },
                onHeard = { prefs.setSoundOk(true) },
                onOpenVoice = a::openTtsSettings,
            )
        },
    )
    return steps
}

/** Pantalla principal del celular que tiene Yape. */
@Composable
fun EmisorScreen(a: AppActions) {
    val ctx = LocalContext.current
    val prefs = Prefs.get(ctx)
    val state by prefs.state.collectAsStateWithLifecycle()
    val history by HistoryStore.get(ctx).items.collectAsStateWithLifecycle()
    val serviceOn by EmisorService.running.collectAsStateWithLifecycle()
    val tts by Announcer.get(ctx).status.collectAsStateWithLifecycle()
    @Suppress("UNUSED_VARIABLE") val tick = a.refreshTick // recompone al volver de Ajustes del sistema

    val access = a.hasNotificationAccess()
    val steps = listOf(
        SetupStep(
            title = "Permite que SuenaPago vea los avisos de Yape",
            body = "Así sabe cuándo te yapean. Solo mira los avisos de Yape, no lee tus mensajes ni tu dinero. Toca “Dar permiso”, busca SuenaPago y activa el interruptor.",
            done = access,
            action = "Dar permiso",
            onAction = a::openNotificationAccess,
            help = {
                Text("Si el interruptor sale gris y no te deja activarlo:", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                HelpSteps(
                    "Toca el botón “Abrir ajustes de SuenaPago” de aquí abajo.",
                    "Arriba a la derecha toca los tres puntitos ⋮.",
                    "Toca “Permitir ajustes restringidos” y confirma.",
                    "Vuelve a SuenaPago y toca “Dar permiso” otra vez.",
                )
                OutlinedButton(onClick = a::openAppDetails) { Text("Abrir ajustes de SuenaPago") }
            },
        ),
    ) + commonSteps(a)
    val setupDone = steps.all { it.done }
    val sinVoz = state.speakLocally && (tts == Announcer.Status.NO_SPANISH || tts == Announcer.Status.ERROR)
    val lamparaEmisor = when {
        !setupDone -> Lamp.OFF to "Sin configurar"
        sinVoz -> Lamp.BAD to "Sin voz"
        !serviceOn -> Lamp.WARN to "Reactivando"
        else -> Lamp.OK to "Activo"
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TopBar("SuenaPago") { Lampara(lamparaEmisor.first, lamparaEmisor.second); Spacer(Modifier.width(12.dp)) }

        if (!setupDone) {
            SetupCard(steps)
        } else {
            val voiceBad = state.speakLocally && (tts == Announcer.Status.NO_SPANISH || tts == Announcer.Status.ERROR)
            when {
                !serviceOn -> StatusHero("Reactivando…", "SuenaPago se estaba apagando. Toca el botón para volver a encenderla.", Tone.WARN) {
                    Button(onClick = { KeepAlive.ensureRunning(ctx) }) { Text("Encender") }
                }
                voiceBad -> StatusHero("Falta la voz en español", "Sin ella el celular no puede hablar. Toca el botón y descarga “Español”.", Tone.BAD) {
                    Button(onClick = a::openTtsSettings) { Text("Instalar voz") }
                }
                !state.speakLocally -> StatusHero("Todo listo", "Este celular no habla: los Yapes solo suenan en la bocina conectada.", Tone.OK)
                else -> StatusHero("Todo listo", "Cada Yape que recibas sonará en voz alta, aunque cierres la app o apagues la pantalla.", Tone.OK) {
                    TextButton(onClick = {
                        Announcer.get(ctx).say(Speech.phraseFor(500, "Daniela Tor", null, state.speech), state.speechRate, state.chime, state.announceTimes)
                    }) { Text("Probar sonido") }
                }
            }
            if (!a.isYapeInstalled()) {
                StatusHero("No encontramos Yape aquí", "Si Yape está en otro celular, este debería ser la bocina.", Tone.WARN) {
                    TextButton(onClick = { a.chooseMode(Mode.BOCINA) }) { Text("Usar este celular como bocina") }
                }
            }
        }

        TodayTotal(history, HistoryStore.startOfToday())
        TodaySection(
            a, history, emisor = true,
            emptyText = if (setupDone) "Aún no llegan Yapes hoy." else "Termina la configuración de arriba para empezar.",
        )

        if (setupDone) {
            Section {
                Text("¿Quieres que también suene en otro celular?", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Por ejemplo, un celular viejo en el mostrador. Instala SuenaPago ahí, elige “No, solo quiero que suene aquí” y escanea el código.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { a.navigate(Route.PAIR) }) { Text("Mostrar código para conectar") }
                    if (state.pairing != null) {
                        OutlinedButton(onClick = { Dispatcher.sendTest(ctx) }) { Text("Probar bocina") }
                    }
                }
            }
        }
    }
}

/** Pantalla con el QR y el código para vincular bocinas. */
@Composable
fun PairScreen(a: AppActions) {
    val ctx = LocalContext.current
    val prefs = Prefs.get(ctx)
    val state by prefs.state.collectAsStateWithLifecycle()
    var confirmReset by remember { mutableStateOf(false) }
    val pairing = state.pairing

    // Quien abre esta pantalla va a vincular una bocina: para que el Yape no suene doble
    // (aquí y en la bocina), este celular deja de hablar. Se puede volver a activar abajo.
    LaunchedEffect(Unit) { if (prefs.current.speakLocally) prefs.setSpeakLocally(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TopBar("Vincular bocina", onBack = a::back)
        if (pairing == null) {
            Text("No hay código. Vuelve a elegir el modo Emisor en Ajustes.")
            return@Column
        }
        Text(
            "En el otro celular abre SuenaPago, elige Bocina y escanea este QR o escribe el código.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        val bmp = remember(pairing) { qrBitmap(pairing.toUri(), 720) }
        Image(
            bmp.asImageBitmap(), contentDescription = "Código QR de vinculación",
            modifier = Modifier.size(260.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(10.dp),
        )
        Text(
            pairing.displayCode(),
            fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = 1.sp,
            textAlign = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { a.copy("Código SuenaPago", pairing.displayCode()) }) { Text("Copiar código") }
            OutlinedButton(onClick = { a.copy("Enlace SuenaPago", pairing.toUri()) }) { Text("Copiar enlace") }
        }
        if (pairing.server != Pairing.DEFAULT_SERVER) {
            Text("Servidor: ${pairing.server}", style = MaterialTheme.typography.bodySmall)
        }
        Section {
            ToggleRow(
                "Hablar también en este celular",
                if (state.speakLocally) "Cada Yape sonará aquí y en la bocina (sonará doble)."
                else "Apagado: los Yapes solo suenan en la bocina, así no se repiten.",
                state.speakLocally, prefs::setSpeakLocally,
            )
        }
        Section {
            Text("Seguridad", style = MaterialTheme.typography.titleMedium)
            Text(
                "Quien tenga este código escuchará tus Yapes. Compártelo solo con tus bocinas. Los avisos viajan cifrados: el servidor no ve montos ni nombres.",
                style = MaterialTheme.typography.bodySmall,
            )
            if (!confirmReset) {
                TextButton(onClick = { confirmReset = true }) { Text("Generar código nuevo") }
            } else {
                Text("Las bocinas vinculadas dejarán de sonar hasta que las vuelvas a vincular.", color = badColor(), style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = {
                        prefs.setPairing(Pairing.generate(state.server)); confirmReset = false
                    }) { Text("Sí, generar nuevo") }
                    TextButton(onClick = { confirmReset = false }) { Text("Cancelar") }
                }
            }
        }
    }
}

fun qrBitmap(content: String, size: Int): android.graphics.Bitmap {
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.MARGIN to 1))
    val pixels = IntArray(size * size) { i ->
        if (matrix[i % size, i / size]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    }
    return android.graphics.Bitmap.createBitmap(pixels, size, size, android.graphics.Bitmap.Config.ARGB_8888)
}

@Suppress("unused")
private fun Modifier.fullWidth() = this.fillMaxWidth()
