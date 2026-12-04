package pe.suenapago.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeView
import com.journeyapps.barcodescanner.DefaultDecoderFactory
import kotlinx.coroutines.delay

/**
 * Escanear el QR del Emisor, con el diseño de la app: cámara a pantalla completa atenuada, una
 * ventana cuadrada con esquinas moradas que respiran mientras busca y se ponen verdes al leer.
 * Abajo: linterna y "escribir el código" por si la cámara no ayuda. En horizontal la ventana va
 * a la izquierda y las indicaciones a la derecha.
 *
 * [valido] dice si el texto del QR es un código de SuenaPago (si no, se sigue buscando).
 * [onListo] recibe el código tras un instante en verde. [onEscribir] vincula un código escrito a mano.
 */
@Composable
fun EscanerScreen(a: AppActions, valido: (String) -> Boolean, onListo: (String) -> Unit, onEscribir: (String) -> Boolean) {
    val ctx = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val haptic = LocalHapticFeedback.current
    val ancha = esAncha()

    var permiso by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var preguntado by remember { mutableStateOf(false) }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> permiso = ok; preguntado = true }
    LaunchedEffect(Unit) { if (!permiso) pedir.launch(Manifest.permission.CAMERA) }
    // Al volver de los ajustes del sistema, revisar si ya dio el permiso.
    @Suppress("UNUSED_VARIABLE") val tick = a.refreshTick
    LaunchedEffect(a.refreshTick) {
        permiso = ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }

    val hayLinterna = remember { ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH) }
    var linterna by remember { mutableStateOf(false) }
    var leidoTexto by remember { mutableStateOf<String?>(null) }
    val leido = leidoTexto != null
    var escribir by remember { mutableStateOf(false) }
    var vista by remember { mutableStateOf<BarcodeView?>(null) }

    // Busca de a un código; si no sirve, vuelve a buscar.
    fun buscar(v: BarcodeView) {
        v.decodeSingle { r ->
            val txt = r.text ?: return@decodeSingle buscar(v)
            if (valido(txt)) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); leidoTexto = txt } else { a.toast("Ese código no es de SuenaPago"); buscar(v) }
        }
    }

    // La cámara vive con la pantalla: se pausa al salir o al ir a segundo plano.
    DisposableEffect(lifecycle, permiso, vista) {
        val v = vista
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> if (permiso) v?.resume()
                Lifecycle.Event.ON_PAUSE -> v?.pause()
                else -> {}
            }
        }
        lifecycle.addObserver(obs)
        if (permiso && v != null && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) v.resume()
        onDispose { lifecycle.removeObserver(obs); v?.pause() }
    }
    LaunchedEffect(linterna, vista) { vista?.setTorch(linterna) }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val w = maxWidth
        val h = maxHeight
        // Ventana del QR: en vertical, centrada un poco arriba; en horizontal, en el centro del lado izquierdo.
        val lado: Dp = if (ancha) minOf(h * 0.62f, 260.dp) else minOf(w * 0.68f, 280.dp)
        val centroX = if (ancha) w * 0.3f else w / 2
        val centroY = if (ancha) h / 2 else h * 0.42f

        if (permiso) {
            AndroidView(
                factory = { c ->
                    BarcodeView(c).apply {
                        decoderFactory = DefaultDecoderFactory(listOf(BarcodeFormat.QR_CODE))
                        // Lee en toda la imagen: la ventana es solo una guía para apuntar.
                        setMarginFraction(0.0)
                        buscar(this)
                        vista = this
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Velo oscuro con la ventana recortada y las esquinas.
        val t = rememberInfiniteTransition(label = "esquinas")
        val pulso by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "pulso")
        val reducido = animacionesReducidas()
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            val l = lado.toPx()
            val esquinaR = 28.dp.toPx()
            val tl = Offset(centroX.toPx() - l / 2, centroY.toPx() - l / 2)
            drawRect(Color(0xFF0B0A0E).copy(alpha = if (permiso) 0.72f else 1f))
            if (!permiso) return@Canvas
            drawRoundRect(Color.Transparent, tl, Size(l, l), CornerRadius(esquinaR), blendMode = BlendMode.Clear)

            // Cuatro esquinas: moradas respirando mientras busca, verdes al leer.
            val color = if (leido) Palette.Ok else Palette.Ac.copy(alpha = if (reducido) 1f else 0.65f + 0.35f * pulso)
            val largo = l * 0.18f
            val grosor = 5.dp.toPx()
            val r = esquinaR
            val x0 = tl.x; val y0 = tl.y; val x1 = tl.x + l; val y1 = tl.y + l
            // Un solo trazo para las cuatro: sin puntos donde se juntan arco y línea.
            val esquinas = Path().apply {
                moveTo(x0, y0 + r + largo); lineTo(x0, y0 + r); arcTo(Rect(x0, y0, x0 + 2 * r, y0 + 2 * r), 180f, 90f, false); lineTo(x0 + r + largo, y0)
                moveTo(x1 - r - largo, y0); lineTo(x1 - r, y0); arcTo(Rect(x1 - 2 * r, y0, x1, y0 + 2 * r), 270f, 90f, false); lineTo(x1, y0 + r + largo)
                moveTo(x1, y1 - r - largo); lineTo(x1, y1 - r); arcTo(Rect(x1 - 2 * r, y1 - 2 * r, x1, y1), 0f, 90f, false); lineTo(x1 - r - largo, y1)
                moveTo(x0 + r + largo, y1); lineTo(x0 + r, y1); arcTo(Rect(x0, y1 - 2 * r, x0 + 2 * r, y1), 90f, 90f, false); lineTo(x0, y1 - r - largo)
            }
            drawPath(esquinas, color, style = Stroke(grosor, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        val titulo = if (leido) "¡Listo, conectando!" else "Escanea el código del otro celular"
        val detalle = "En el celular con Yape abre SuenaPago y toca “Mostrar código para conectar”. Apunta la cámara al cuadrado."

        val sinPermiso: @Composable () -> Unit = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Icono(Ico.CAMARA, tint = Palette.Ac2, tamano = 34.dp)
                Text(
                    "Falta el permiso de la cámara", Modifier.padding(top = 14.dp), color = Palette.Ink, textAlign = TextAlign.Center,
                    style = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 21.sp, letterSpacing = (-0.02).em),
                )
                Text(
                    "Solo se usa para leer el código. También puedes escribirlo a mano.", Modifier.padding(top = 8.dp, bottom = 18.dp),
                    color = Palette.Ink2, textAlign = TextAlign.Center, style = TextStyle(fontFamily = Texto, fontSize = 14.5.sp, lineHeight = 22.sp),
                )
                Boton(
                    if (preguntado) "Abrir ajustes para dar permiso" else "Dar permiso",
                    { if (preguntado) a.openAppDetails() else pedir.launch(Manifest.permission.CAMERA) },
                    icono = Ico.CAMARA,
                )
            }
        }
        val textos: @Composable (TextAlign) -> Unit = { alinear ->
            Text(
                titulo, Modifier.fillMaxWidth(), color = if (leido) Palette.Ok else Palette.Ink, textAlign = alinear,
                style = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 21.sp, lineHeight = 25.sp, letterSpacing = (-0.02).em),
            )
            Text(
                detalle, Modifier.fillMaxWidth().padding(top = 8.dp), color = Palette.Ink2, textAlign = alinear,
                style = TextStyle(fontFamily = Texto, fontSize = 14.sp, lineHeight = 21.sp),
            )
        }
        val botones: @Composable () -> Unit = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (hayLinterna && permiso) {
                    BotonRedondo({ linterna = !linterna }, if (linterna) "Apagar la linterna" else "Encender la linterna", activo = linterna) {
                        Icono(Ico.LINTERNA, tint = if (linterna) Palette.Ac2 else Palette.Ink)
                    }
                }
                Boton("Escribir el código", { escribir = true }, Modifier.weight(1f), EstiloBoton.SOFT, Ico.TECLADO, chico = true, completo = false)
            }
        }

        // Atrás, siempre arriba a la izquierda.
        Box(Modifier.padding(start = 18.dp, top = 8.dp)) { BotonIcono(Ico.ATRAS, "Volver", a::back) }

        if (ancha) {
            Column(
                Modifier.align(Alignment.CenterEnd).width(w * 0.4f).fillMaxHeight().padding(end = 28.dp, top = 20.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                if (permiso) { textos(TextAlign.Start); Spacer(Modifier.height(22.dp)); botones() } else sinPermiso()
            }
        } else if (permiso) {
            Column(Modifier.offset(y = centroY + lado / 2 + 26.dp).fillMaxWidth().padding(horizontal = 28.dp)) {
                textos(TextAlign.Center)
            }
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 22.dp, end = 22.dp, bottom = 22.dp)) { botones() }
        } else {
            Box(Modifier.align(Alignment.Center).padding(horizontal = 28.dp)) { sinPermiso() }
        }
    }

    // Tras leer, un instante en verde antes de cerrar (lo cierra quien llamó).
    LaunchedEffect(leidoTexto) {
        val txt = leidoTexto ?: return@LaunchedEffect
        linterna = false
        delay(550)
        onListo(txt)
    }

    if (escribir) HojaEscribirCodigo({ escribir = false }) { onEscribir(it) }
}
