package pe.suenapago.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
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
        body = "Vamos a decir un Yape de prueba para que confirmes que se escucha. Sube el volumen del celular antes de tocar el botón.",
        done = state.soundOk,
        content = {
            SoundTest(
                onPlay = { Announcer.get(ctx).say(Speech.phraseFor(500, "Michael", null, state.speech), state.speechRate, state.chime) },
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
    val announcer = Announcer.get(ctx)
    val tts by announcer.status.collectAsStateWithLifecycle()
    val speaking by announcer.speaking.collectAsStateWithLifecycle()
    @Suppress("UNUSED_VARIABLE") val tick = a.refreshTick // recompone al volver de Ajustes del sistema

    val access = a.hasNotificationAccess()
    val steps = listOf(
        SetupStep(
            title = "Permite que SuenaPago vea los avisos de Yape",
            body = "Así sabe cuándo te yapean. Solo mira los avisos de Yape: no lee tus mensajes ni toca tu dinero. Toca “Dar permiso”, busca SuenaPago y activa el interruptor.",
            done = access,
            action = "Dar permiso",
            onAction = a::openNotificationAccess,
            helpTitle = "Si el interruptor sale gris",
            helpLabel = "¿El interruptor sale gris? Ver ayuda",
            help = {
                HojaTexto("Android bloquea ese permiso cuando la app se instaló fuera de la tienda. Se arregla en cuatro toques.")
                CajaAyuda(
                    "En los ajustes del celular",
                    "Toca el botón de aquí abajo.",
                    "Arriba a la derecha, los tres puntitos ⋮.",
                    "“Permitir ajustes restringidos” y confirma.",
                    "Vuelve y toca “Dar permiso” otra vez.",
                )
                Spacer(Modifier.height(18.dp))
                Boton("Abrir ajustes de SuenaPago", a::openAppDetails)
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
    val vu = when {
        speaking -> VuEstado.HABLANDO
        lamparaEmisor.first == Lamp.OK -> VuEstado.REPOSO
        else -> VuEstado.MUDO
    }

    val principal: @Composable ColumnScope.() -> Unit = {
        Marca(lamparaEmisor.first, lamparaEmisor.second)

        if (!setupDone) {
            SetupCard(steps)
        } else {
            // Cuando todo está bien no hay tarjeta de estado: la lámpara ya lo dice.
            when {
                !serviceOn -> HeroEstado("Reactivando…", "SuenaPago se estaba apagando. Toca el botón para volver a encenderla.", Tone.WARN) {
                    Boton("Encender", { KeepAlive.ensureRunning(ctx) }, chico = true, completo = false)
                }
                sinVoz -> HeroEstado("Falta la voz en español", "Sin ella el celular no puede hablar. Toca el botón y descarga “Español”.", Tone.BAD) {
                    Boton("Instalar voz", a::openTtsSettings, chico = true, completo = false)
                }
            }
            if (!a.isYapeInstalled()) {
                HeroEstado("No encontramos Yape aquí", "Si Yape está en otro celular, este debería ser la bocina.", Tone.WARN) {
                    Boton("Usar este celular como bocina", { a.chooseMode(Mode.BOCINA) }, chico = true, completo = false)
                }
            }
            PanelDelDia(
                history, HistoryStore.startOfToday(), vu,
                when {
                    speaking -> "Diciendo un Yape…"
                    !state.speakLocally -> "Este celular no habla: suenan en la bocina"
                    else -> "Escuchando tus Yapes"
                },
            )
            Acciones("Probar", Ico.PLAY, onMostrador = { prefs.setKioskMode(true) }, onOtro = {
                if (state.speakLocally || state.pairing == null) {
                    announcer.say(Speech.phraseFor(500, "Michael", null, state.speech), state.speechRate, state.chime, state.announceTimes)
                } else Dispatcher.sendTest(ctx)
            })
        }

    }
    val extra: @Composable ColumnScope.() -> Unit = {
        if (setupDone) {
            Sube(140, Modifier.fillMaxWidth()) {
                Grupo {
                    Caja {
                        FilaAjuste(
                            Ico.BOCINA, "Que también suene en otro celular", "Un celular viejo en el mostrador sirve de bocina",
                            chevron = true, onClick = { a.navigate(Route.PAIR) },
                        )
                        if (state.pairing != null) {
                            FilaAjuste(
                                Ico.PLAY, "Probar bocina", "Manda un aviso de prueba a la bocina conectada",
                                chevron = true, divisor = true, onClick = { Dispatcher.sendTest(ctx); a.toast("Aviso de prueba enviado") },
                            )
                        }
                    }
                }
            }
        }
    }
    val emptyText = if (setupDone) "Aún no llegan Yapes hoy." else "Termina la configuración para empezar."

    if (esAncha()) {
        // Horizontal: a la izquierda el estado y la plata de hoy; a la derecha la lista y la bocina.
        DosPaneles(
            izquierda = principal,
            derecha = { Spacer(Modifier.height(6.dp)); ListaDeHoy(a, history, emisor = true, emptyText = emptyText, cuantos = 10); extra() },
            pesoIzquierda = 1.1f,
        )
    } else {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            principal()
            ListaDeHoy(a, history, emisor = true, emptyText = if (setupDone) emptyText else "Termina la configuración de arriba para empezar.")
            extra()
            Spacer(Modifier.height(28.dp))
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

    if (pairing == null) {
        Column(Modifier.fillMaxSize()) {
            Nav("Vincular bocina", onBack = a::back, centrado = true)
            Text("No hay código. Vuelve a elegir el modo Emisor en Ajustes.", Modifier.padding(22.dp), color = Palette.Ink2)
        }
    } else {
        val parteQr: @Composable ColumnScope.() -> Unit = {
        Nav("Vincular bocina", onBack = a::back, centrado = true)
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 22.dp)) {
            Text(
                "Muéstrale esto\nal otro celular", color = Palette.Ink,
                style = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, lineHeight = 26.4.sp, letterSpacing = (-0.03).em),
            )
            Text(
                "Ahí abre SuenaPago, elige “No, solo quiero que suene aquí” y apunta la cámara.",
                Modifier.padding(top = 12.dp, end = 32.dp), color = Palette.Ink2,
                style = TextStyle(fontFamily = Texto, fontSize = 14.5.sp, lineHeight = 23.sp),
            )
        }
        val bmp = remember(pairing) { qrBitmap(pairing.toUri(), 720) }
        Box(Modifier.fillMaxWidth().padding(top = 20.dp), contentAlignment = Alignment.Center) {
            Image(
                bmp.asImageBitmap(), contentDescription = "Código QR de vinculación",
                modifier = Modifier.size(if (esBajita()) 220.dp else 272.dp).clip(MaterialTheme.shapes.medium).background(Color.White).padding(16.dp),
            )
        }
        }
        val parteCodigo: @Composable ColumnScope.() -> Unit = {
        val grupos = pairing.displayCode().split("-")
        Column(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 20.dp).tarjeta(MaterialTheme.shapes.small, Palette.Surf2).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val estilo = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 25.sp, letterSpacing = 0.1.em, fontFeatureSettings = "tnum")
            Text(grupos.take(3).joinToString("-"), color = Palette.Ink, style = estilo, textAlign = TextAlign.Center)
            Text(grupos.drop(3).joinToString("-"), Modifier.padding(top = 4.dp), color = Palette.Ink, style = estilo, textAlign = TextAlign.Center)
            Text("O escríbelo a mano si la cámara no ayuda", Modifier.padding(top = 6.dp), color = Palette.Ink3, style = TextStyle(fontFamily = Texto, fontSize = 12.sp))
        }
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Boton("Copiar código", { a.copy("Código SuenaPago", pairing.displayCode()); a.toast("Código copiado") }, Modifier.weight(1f), EstiloBoton.SOFT, Ico.COPIAR, chico = true, completo = false)
            Boton("Copiar enlace", { a.copy("Enlace SuenaPago", pairing.toUri()); a.toast("Enlace copiado") }, Modifier.weight(1f), EstiloBoton.SOFT, Ico.ENLACE, chico = true, completo = false)
        }
        if (pairing.server != Pairing.DEFAULT_SERVER) {
            Text("Servidor: ${pairing.server}", Modifier.padding(start = 22.dp, top = 12.dp), color = Palette.Ink3, style = MaterialTheme.typography.bodySmall)
        }
        Grupo {
            Caja {
                FilaAjuste(
                    Ico.MUDO, "Hablar también en este celular",
                    if (state.speakLocally) "Cada Yape sonará aquí y en la bocina (sonará doble)."
                    else "Apagado: los Yapes solo suenan en la bocina, así no se repiten.",
                    derecha = { AppSwitch(state.speakLocally, prefs::setSpeakLocally) },
                )
            }
        }
        Grupo("Seguridad") {
            Caja {
                Column(Modifier.padding(18.dp)) {
                    Text(
                        "Quien tenga este código escuchará tus Yapes. Compártelo solo con tus bocinas. Los avisos viajan cifrados: el servidor no ve montos ni nombres.",
                        color = Palette.Ink2, style = TextStyle(fontFamily = Texto, fontSize = 13.5.sp, lineHeight = 22.sp),
                    )
                    Txt("Generar un código nuevo", { confirmReset = true }, color = Palette.Bad)
                }
            }
        }
        }
        if (esAncha()) {
            // Horizontal: el QR a la izquierda (lo que apunta la cámara) y el código y opciones a la derecha.
            DosPaneles(izquierda = parteQr, derecha = { Spacer(Modifier.height(30.dp)); parteCodigo() })
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                parteQr()
                parteCodigo()
                Spacer(Modifier.height(40.dp))
            }
        }
    }

    if (confirmReset) Hoja("¿Generar un código nuevo?", { confirmReset = false }) {
        HojaTexto("Las bocinas vinculadas dejarán de sonar hasta que las vuelvas a vincular con el código nuevo.")
        Boton("Sí, generar uno nuevo", { prefs.setPairing(Pairing.generate(state.server)); confirmReset = false; a.toast("Código nuevo generado") }, estilo = EstiloBoton.MAL)
        Spacer(Modifier.height(10.dp))
        Boton("Cancelar", { confirmReset = false }, estilo = EstiloBoton.LINEA)
    }
}

fun qrBitmap(content: String, size: Int): android.graphics.Bitmap {
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.MARGIN to 0))
    val pixels = IntArray(size * size) { i ->
        if (matrix[i % size, i / size]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    }
    return android.graphics.Bitmap.createBitmap(pixels, size, size, android.graphics.Bitmap.Config.ARGB_8888)
}
