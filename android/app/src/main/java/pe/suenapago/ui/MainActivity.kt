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
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import pe.suenapago.bocina.BocinaService
import pe.suenapago.core.Pairing
import pe.suenapago.data.Mode
import pe.suenapago.data.Prefs
import pe.suenapago.AutoStart
import pe.suenapago.KeepAlive
import pe.suenapago.emisor.Dispatcher
import pe.suenapago.emisor.EmisorService
import pe.suenapago.emisor.YapeListenerService

enum class Route { HOME, PAIR, SETTINGS, DIAGNOSTICS, HISTORY }

/** Lo que las pantallas pueden pedirle al sistema. */
interface AppActions {
    val refreshTick: Int
    fun navigate(r: Route)
    fun back()
    fun chooseMode(m: Mode)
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
    private val scanLauncher = registerForActivityResult(ScanContract()) { res ->
        res.contents?.let { pendingScan?.invoke(it) }
        pendingScan = null
    }
    private val notifPermLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    /** Enlace suenapago://pair?… recibido al abrir la app. */
    private var deepLink by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Conserva la pantalla abierta al rotar o cambiar a modo oscuro.
        savedInstanceState?.getStringArrayList(K_STACK)?.mapNotNull { n -> Route.entries.firstOrNull { it.name == n } }
            ?.takeIf { it.isNotEmpty() }?.let { stack.clear(); stack.addAll(it) }
        if (savedInstanceState == null) deepLink = intent?.data?.toString()
        setContent {
            SuenaPagoTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                        AppRoot()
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
        LaunchedEffect(state.mode, state.keepScreenOn) {
            if (state.mode == Mode.BOCINA && state.keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        BackHandler(enabled = stack.size > 1) { back() }

        when (stack.last()) {
            Route.HOME -> when (state.mode) {
                Mode.NONE -> WelcomeScreen(this)
                Mode.EMISOR -> EmisorScreen(this)
                Mode.BOCINA -> BocinaScreen(this)
            }
            Route.PAIR -> PairScreen(this)
            Route.SETTINGS -> SettingsScreen(this)
            Route.DIAGNOSTICS -> DiagnosticsScreen(this)
            Route.HISTORY -> HistoryScreen(this, emisor = state.mode == Mode.EMISOR)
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
        scanLauncher.launch(
            ScanOptions()
                .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                .setPrompt("Apunta al código QR que muestra el Emisor")
                .setBeepEnabled(false)
                .setOrientationLocked(false)
        )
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

    override fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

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
