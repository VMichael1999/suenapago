package pe.suenapago.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import pe.suenapago.bocina.BocinaService
import pe.suenapago.bocina.Connection
import pe.suenapago.data.HistoryStore
import pe.suenapago.data.Prefs
import pe.suenapago.speech.Announcer
import androidx.compose.foundation.layout.fillMaxWidth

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
    val sinVoz = tts == Announcer.Status.NO_SPANISH || tts == Announcer.Status.ERROR
    val sinSenal = lastSeen > 0 && now - lastSeen > 40 * 60_000
    val lampara = when {
        !setupDone -> Lamp.OFF to "Sin configurar"
        sinVoz -> Lamp.BAD to "Sin voz"
        conn is Connection.Offline -> Lamp.WARN to "Sin internet"
        conn is Connection.Stopped || conn is Connection.Connecting -> Lamp.WARN to "Reactivando"
        sinSenal -> Lamp.WARN to "Sin señal"
        else -> Lamp.OK to "Escuchando"
    }
    val vu = when {
        speaking -> VuEstado.HABLANDO
        lampara.first == Lamp.OK -> VuEstado.REPOSO
        else -> VuEstado.MUDO
    }

    val principal: @Composable ColumnScope.() -> Unit = {
        Marca(lampara.first, lampara.second)

        if (!setupDone) {
            SetupCard(steps)
        } else {
            // Cuando todo está bien no hay tarjeta de estado: la lámpara ya dice "Escuchando".
            when {
                sinVoz -> HeroEstado("Falta la voz en español", "Sin ella la bocina no puede hablar. Toca el botón y descarga “Español”.", Tone.BAD) {
                    Boton("Instalar voz", a::openTtsSettings, chico = true, completo = false)
                }
                conn is Connection.Offline -> HeroEstado("Sin internet", "La bocina necesita internet (WiFi o datos). Se reconecta sola apenas vuelva.", Tone.WARN, Ico.SINWIFI)
                conn is Connection.Stopped || conn is Connection.Connecting -> HeroEstado("Conectando…", "Un momento, la bocina se está encendiendo.", Tone.WARN, Ico.WIFI)
                sinSenal -> HeroEstado(
                    "El celular con Yape no responde",
                    "Última señal ${agoText(lastSeen, now)}. Revisa que ese celular tenga internet y batería.", Tone.WARN,
                )
            }
            PanelDelDia(
                history, HistoryStore.startOfToday(), vu,
                if (speaking) "Diciendo un Yape…" else "Esperando Yapes",
            )
            Acciones(
                "Repetir", Ico.REPETIR, onMostrador = { prefs.setKioskMode(true) },
                onOtro = { last?.let { announcer.say(it, state.speechRate, state.chime) } }, otroActivo = last != null,
            )
        }
    }
    val emptyText = if (setupDone) "Aquí aparecerán los Yapes que lleguen hoy." else "Termina la configuración para empezar."

    if (esAncha()) {
        // Horizontal: a la izquierda el estado y la plata de hoy; a la derecha la lista del día.
        DosPaneles(
            izquierda = principal,
            derecha = { Spacer(Modifier.height(6.dp)); ListaDeHoy(a, history, emisor = false, emptyText = emptyText, cuantos = 10) },
            pesoIzquierda = 1.1f,
        )
    } else {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            principal()
            ListaDeHoy(a, history, emisor = false, emptyText = if (setupDone) emptyText else "Termina la configuración de arriba para empezar.")
            Spacer(Modifier.height(28.dp))
        }
    }
}

/** Escanear el QR (opción principal) o escribir el código a mano. */
@Composable
private fun LinkContent(a: AppActions) {
    val ctx = LocalContext.current
    val state by Prefs.get(ctx).state.collectAsStateWithLifecycle()
    var typing by remember { mutableStateOf(false) }
    Column {
        Boton("Escanear código", { a.scanQr { a.link(it, state.server) } }, icono = Ico.CAMARA)
        Txt("No puedo escanear: escribir el código", { typing = true }, centrado = true)
    }
    if (typing) HojaEscribirCodigo({ typing = false }) { a.link(it, state.server) }
}

/** Hoja para escribir a mano el código de 24 letras y números. [onConectar] devuelve true si vinculó. */
@Composable
fun HojaEscribirCodigo(onDismiss: () -> Unit, onConectar: (String) -> Boolean) {
    var code by remember { mutableStateOf("") }
    Hoja("Escribir el código", onDismiss) {
        HojaTexto("Son 24 letras y números. Están debajo del cuadro, en el otro celular.")
        OutlinedTextField(
            value = code, onValueChange = { code = it.uppercase() },
            label = { Text("Código (24 letras y números)") },
            placeholder = { Text("ABCD-EFGH-…") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(18.dp))
        Boton("Conectar", { if (onConectar(code)) onDismiss() }, enabled = code.isNotBlank())
    }
}
