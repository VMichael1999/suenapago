package pe.suenapago.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import pe.suenapago.core.Speech
import pe.suenapago.data.HistoryEntry
import pe.suenapago.data.HistoryStore
import pe.suenapago.speech.Announcer
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.animation.slideInVertically
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pe.suenapago.bocina.BocinaService
import pe.suenapago.core.Pairing
import pe.suenapago.data.Mode
import pe.suenapago.data.Prefs
import pe.suenapago.AutoStart
import pe.suenapago.KeepAlive
import pe.suenapago.emisor.Dispatcher
import pe.suenapago.emisor.EmisorService
import pe.suenapago.emisor.YapeListenerService

enum class Route { HOME, PAIR, SETTINGS, DIAGNOSTICS, HISTORY, SCAN }

/** Lo que las pantallas pueden pedirle al sistema. */
interface AppActions {
    val refreshTick: Int
    fun navigate(r: Route)
    fun back()
    fun chooseMode(m: Mode)
    /** Corta la conexión y vuelve a elegir Emisor o Bocina. El historial y los ajustes se quedan. */
    fun unlink()
    fun hasNotificationAccess(): Boolean
    fun openNotificationAccess()
    fun isBatteryUnrestricted(): Boolean
    fun requestBatteryUnrestricted()
    fun isYapeInstalled(): Boolean
    fun canPostNotifications(): Boolean
    fun requestPostNotifications()
    fun scanQr(onResult: (String) -> Unit)
    fun link(input: String, server: String): Boolean
    fun copy(label: String, text: String)
    fun toast(text: String)
    fun openTtsSettings()
    fun openAutoStart()
    fun openAppDetails()
}

class MainActivity : ComponentActivity(), AppActions {

    private val stack = mutableStateListOf(Route.HOME)
    private var tick by mutableIntStateOf(0)
    override val refreshTick: Int get() = tick

    private var pendingScan: ((String) -> Unit)? = null
    private val notifPermLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    /** Aviso breve propio (reemplaza al Toast del sistema). */
    private var toastMsg by mutableStateOf<String?>(null)

    /** Enlace suenapago://pair?… recibido al abrir la app. */
    private var deepLink by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // La app es siempre oscura: íconos claros en las barras del sistema.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // Conserva la pantalla abierta al rotar o cambiar a modo oscuro.
        savedInstanceState?.getStringArrayList(K_STACK)?.mapNotNull { n -> Route.entries.firstOrNull { it.name == n } }
            ?.takeIf { it.isNotEmpty() }?.let { stack.clear(); stack.addAll(it) }
        if (savedInstanceState == null) deepLink = intent?.data?.toString()
        setContent {
            SuenaPagoTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                            AppRoot()
                        }
                        Capas()
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(K_STACK, ArrayList(stack.map { it.name }))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.data?.toString()?.let { deepLink = it }
    }

    override fun onResume() {
        super.onResume()
        tick++ // vuelve de Ajustes del sistema: refrescar permisos
        // Si la app se abrió tras haber sido cerrada, asegura que el servicio esté corriendo.
        if (Prefs.get(this).current.mode != Mode.NONE) KeepAlive.ensureRunning(this)
    }

    @Composable
    private fun AppRoot() {
        val prefs = Prefs.get(this)
        val state by prefs.state.collectAsStateWithLifecycle()

        LaunchedEffect(deepLink) {
            val uri = deepLink ?: return@LaunchedEffect
            deepLink = null
            if (state.mode == Mode.NONE || state.mode == Mode.BOCINA) {
                prefs.setMode(Mode.BOCINA)
                link(uri, state.server)
            } else {
                toast("Este celular es Emisor. Cambia a Bocina en Ajustes para usar ese código.")
            }
        }
        LaunchedEffect(state.mode, state.keepScreenOn, state.kioskMode) {
            if ((state.mode == Mode.BOCINA && state.keepScreenOn) || (state.mode != Mode.NONE && state.kioskMode)) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        BackHandler(enabled = stack.size > 1) { back() }

        val ruta = stack.last()
        val mostrador = state.kioskMode && ruta == Route.HOME && (state.mode == Mode.EMISOR || (state.mode == Mode.BOCINA && state.pairing != null))
        val conBarra = state.mode != Mode.NONE && !mostrador && ruta in listOf(Route.HOME, Route.HISTORY, Route.SETTINGS)

        val ir: (Route) -> Unit = { destino ->
            stack.clear(); stack.add(Route.HOME)
            if (destino != Route.HOME) stack.add(destino)
        }
        val pantalla: @Composable () -> Unit = {
            if (mostrador) {
                MostradorScreen()
            } else when (ruta) {
                Route.HOME -> when (state.mode) {
                    Mode.NONE -> WelcomeScreen(this@MainActivity)
                    Mode.EMISOR -> EmisorScreen(this@MainActivity)
                    Mode.BOCINA -> BocinaScreen(this@MainActivity)
                }
                Route.PAIR -> PairScreen(this@MainActivity)
                Route.SETTINGS -> SettingsScreen(this@MainActivity)
                Route.DIAGNOSTICS -> Centrado { DiagnosticsScreen(this@MainActivity) }
                Route.HISTORY -> HistoryScreen(this@MainActivity, emisor = state.mode == Mode.EMISOR)
                Route.SCAN -> EscanerScreen(
                    this@MainActivity,
                    valido = { Pairing.parse(it, state.server) != null },
                    onListo = { txt ->
                        // Si la app se recreó (p. ej. al girar), el pedido original se perdió: vincular igual.
                        val cb = pendingScan ?: { t: String -> link(t, state.server); Unit }
                        pendingScan = null
                        back()
                        cb(txt)
                    },
                    onEscribir = { code -> link(code, state.server).also { if (it) { pendingScan = null; back() } } },
                )
            }
        }

        // En horizontal la navegación va a la izquierda: el alto es lo que más escasea.
        if (esAncha()) {
            Row(Modifier.fillMaxSize()) {
                if (conBarra) RielLateral(ruta, ir)
                Box(Modifier.weight(1f).fillMaxHeight()) { pantalla() }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) { pantalla() }
                if (conBarra) BarraInferior(ruta, ir)
            }
        }
    }

    /** Capas por encima de todo: la llegada de un Yape y el aviso breve. */
    @Composable
    private fun Capas() {
        val prefs = Prefs.get(this)
        val state by prefs.state.collectAsStateWithLifecycle()
        val history by HistoryStore.get(this).items.collectAsStateWithLifecycle()
        val announcer = Announcer.get(this)
        var llegada by remember { mutableStateOf<HistoryEntry?>(null) }
        val masNuevo = history.maxByOrNull { it.ts }
        var visto by rememberSaveable { mutableStateOf(masNuevo?.id) }

        // Solo en primer plano: con la pantalla apagada o la app atrás manda la notificación de siempre.
        LaunchedEffect(masNuevo?.id) {
            val e = masNuevo ?: return@LaunchedEffect
            if (e.id == visto) return@LaunchedEffect
            visto = e.id
            if (System.currentTimeMillis() - e.ts > 60_000) return@LaunchedEffect
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@LaunchedEffect
            // Aparece cuando la voz empieza a hablar; si no habla (p. ej. Emisor en silencio), no se muestra.
            if (withTimeoutOrNull(5_000) { announcer.speaking.first { it } } == null) return@LaunchedEffect
            val inicio = System.currentTimeMillis()
            llegada = e
            // Siempre se cierra: con tope de espera, y también si otro Yape cancela esta espera.
            try {
                withTimeoutOrNull(15_000) { announcer.speaking.first { !it } }
                delay((2_500 - (System.currentTimeMillis() - inicio)).coerceAtLeast(0))
            } finally {
                if (llegada?.id == e.id) llegada = null
            }
        }

        AnimatedVisibility(visible = llegada != null, enter = fadeIn(tween(260)), exit = fadeOut(tween(260))) {
            val e = llegada ?: return@AnimatedVisibility
            val total = history.filter { it.ts >= HistoryStore.startOfToday() }.sumOf { it.amountCents }
            val frase = if (e.hidden) Speech.HIDDEN_PHRASE else Speech.phraseFor(e.amountCents, e.sender, e.code, state.speech)
            LlegadaScreen(e, total, frase, onClose = { llegada = null })
        }

        val aviso = toastMsg
        LaunchedEffect(aviso) { if (aviso != null) { delay(2_600); if (toastMsg == aviso) toastMsg = null } }
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(bottom = 40.dp), contentAlignment = Alignment.BottomCenter) {
            AnimatedVisibility(visible = aviso != null, enter = fadeIn(tween(220)) + slideInVertically(tween(280)) { 14 }, exit = fadeOut(tween(200))) {
                Text(
                    aviso ?: "", color = Palette.Ink, style = TextStyle(fontFamily = Texto, fontSize = 14.sp),
                    modifier = Modifier.padding(horizontal = 18.dp).fillMaxWidth().clip(MaterialTheme.shapes.small).background(Palette.Surf3)
                        .padding(horizontal = 17.dp, vertical = 15.dp),
                )
            }
        }
    }

    // ---------- AppActions ----------

    override fun navigate(r: Route) { stack.add(r) }
    override fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }

    override fun chooseMode(m: Mode) {
        val prefs = Prefs.get(this)
        val prev = prefs.current.mode
        if (prev == Mode.BOCINA && m != Mode.BOCINA) BocinaService.stop(this)
        if (prev == Mode.EMISOR && m != Mode.EMISOR) {
            Dispatcher.cancelHeartbeat(this)
            EmisorService.stop(this)
        }
        if (m != prev) prefs.setPairing(null)
        prefs.setMode(m)
        if (m == Mode.EMISOR) {
            if (prefs.current.pairing == null) prefs.setPairing(Pairing.generate(prefs.current.server))
            Dispatcher.scheduleHeartbeat(this)
        }
        KeepAlive.schedule(this)
        KeepAlive.ensureRunning(this)
        stack.clear(); stack.add(Route.HOME)
        // Permiso de avisos (Android 13+): un solo "Permitir" del sistema, sin pasos extra.
        if (!canPostNotifications()) requestPostNotifications()
    }

    override fun unlink() {
        val prefs = Prefs.get(this)
        when (prefs.current.mode) {
            Mode.BOCINA -> BocinaService.stop(this)
            Mode.EMISOR -> { Dispatcher.cancelHeartbeat(this); EmisorService.stop(this) }
            Mode.NONE -> Unit
        }
        prefs.setPairing(null)
        prefs.setMode(Mode.NONE)
        stack.clear(); stack.add(Route.HOME)
        toast("Desvinculado. Tu historial se quedó guardado.")
    }

    override fun hasNotificationAccess() = YapeListenerService.hasAccess(this)

    override fun openNotificationAccess() {
        val i = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        runCatching { startActivity(i) }.onFailure { toast("Abre Ajustes > Notificaciones > Acceso a notificaciones") }
    }

    override fun isBatteryUnrestricted(): Boolean =
        (getSystemService(POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(packageName)

    @android.annotation.SuppressLint("BatteryLife")
    override fun requestBatteryUnrestricted() {
        val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
        runCatching { startActivity(i) }.onFailure {
            runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        }
    }

    override fun isYapeInstalled(): Boolean = Prefs.get(this).current.yapePackages.any {
        try {
            packageManager.getPackageInfo(it, 0); true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    override fun canPostNotifications(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    override fun requestPostNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun scanQr(onResult: (String) -> Unit) {
        pendingScan = onResult
        stack.add(Route.SCAN)
    }

    override fun link(input: String, server: String): Boolean {
        val p = Pairing.parse(input, server) ?: run {
            toast("Código no válido. Debe tener 24 letras y números.")
            return false
        }
        val prefs = Prefs.get(this)
        prefs.setPairing(p)
        prefs.lastMessageId = null
        BocinaService.start(this)
        toast("Bocina vinculada")
        return true
    }

    override fun copy(label: String, text: String) {
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) toast("Copiado")
    }

    override fun toast(text: String) { toastMsg = text }

    private companion object {
        const val K_STACK = "nav_stack"
    }

    override fun openAutoStart() = AutoStart.open(this)

    override fun openAppDetails() {
        runCatching { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) }
    }

    override fun openTtsSettings() {
        runCatching { startActivity(Intent("com.android.settings.TTS_SETTINGS")) }
            .onFailure { toast("Abre Ajustes > Accesibilidad > Texto a voz") }
    }
}
