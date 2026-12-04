package pe.suenapago.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import pe.suenapago.core.Speech
import pe.suenapago.data.HistoryEntry

private val EaseAro = CubicBezierEasing(0.2f, 0.7f, 0.3f, 1f)
private val EaseMonto = CubicBezierEasing(0.16f, 1.1f, 0.3f, 1f)
private val EaseSol = CubicBezierEasing(0.3f, 0.5f, 0.5f, 1f)

/** Aparece 10.dp más abajo y sube con opacidad después de [retardo] ms. */
@Composable
private fun SubeSuave(retardo: Int, reducido: Boolean, content: @Composable () -> Unit) {
    val p = remember { Animatable(if (reducido) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reducido) p.animateTo(1f, tween(500, retardo, EaseSube)) }
    Box(Modifier.graphicsLayer { alpha = p.value; translationY = (1f - p.value) * 10.dp.toPx() }) { content() }
}

/**
 * La llegada: el momento que define la app. Cuando entra un Yape y la app está en primer plano,
 * la pantalla entera lo anuncia mientras la voz habla. Tocar la pantalla la cierra.
 *
 * [frase] es lo mismo que está diciendo la voz y sirve de descripción de accesibilidad.
 */
@Composable
fun LlegadaScreen(entrada: HistoryEntry, totalHoy: Long, frase: String, onClose: () -> Unit) {
    val density = LocalDensity.current
    val reducido = animacionesReducidas()
    val monto = remember(entrada.id) { Animatable(if (reducido) 1f else 0f) }
    LaunchedEffect(entrada.id) { if (!reducido) monto.animateTo(1f, tween(620, easing = EaseMonto)) }

    BoxWithConstraints(
        Modifier.fillMaxSize()
            // Fondo: radial elíptico (120 % × 90 %) desde #3A1060 al 34 % del alto hasta #120F16 al 72 %.
            .drawBehind {
                val rx = size.width * 1.2f; val ry = size.height * 0.9f
                val c = Offset(size.width / 2f, size.height * 0.34f)
                drawRect(Color(0xFF120F16))
                val sx = rx / ry
                withTransform({ scale(sx, 1f, pivot = c) }) {
                    drawCircle(
                        Brush.radialGradient(0f to Color(0xFF3A1060), 0.72f to Color(0xFF120F16), center = c, radius = ry),
                        radius = ry, center = c,
                    )
                }
            }
            .clickable(onClick = onClose)
            .semantics { contentDescription = frase },
    ) {
        val h = maxHeight
        val w = maxWidth
        // En horizontal el vúmetro (y sus ondas) va a la izquierda y el monto a la derecha.
        val ancha = esAncha()

        // Tres aros que se expanden desde el aparato: la onda de sonido (1.8 s, desfasados 600 ms).
        if (!reducido) {
            val t = rememberInfiniteTransition(label = "aros")
            val fase by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "fase")
            repeat(3) { i ->
                val p = ((fase - i * 600f / 1800f) % 1f + 1f) % 1f
                val e = EaseAro.transform(p)
                Box(
                    (if (ancha) Modifier.align(Alignment.TopStart).offset(x = 32.dp + (w - 64.dp) * (1.1f / 2.4f / 2f) - 110.dp, y = h * 0.5f - 110.dp)
                    else Modifier.align(Alignment.TopCenter).offset(y = h * 0.38f - 110.dp)).size(220.dp)
                        .scale(0.5f + 1.6f * e).alpha(0.75f * (1f - e))
                        .border(2.dp, Palette.Ac.copy(alpha = 0.55f), CircleShape),
                )
            }
            // Siete monedas de sol cayendo, escalonadas 110 ms.
            repeat(7) { i -> Moneda(i, w, h) }
        }

        val textos: @Composable () -> Unit = {
            SubeSuave(100, reducido) { Ceja("Te yapearon", Palette.Ac2, size = 13f) }
            Box(Modifier.padding(top = 14.dp, bottom = 10.dp).graphicsLayer { scaleX = 0.72f + 0.28f * monto.value; scaleY = scaleX; alpha = monto.value.coerceIn(0f, 1f) }) {
                if (entrada.hidden) Text("S/ ?", style = MaterialTheme.typography.displayLarge, color = Palette.Ink)
                else MontoGrande(entrada.amountCents, MaterialTheme.typography.displayLarge, Palette.Ink)
            }
            SubeSuave(220, reducido) {
                Text(
                    if (entrada.hidden) "Contenido oculto" else entrada.sender, textAlign = TextAlign.Center, color = Palette.Ink,
                    style = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = (-0.02).em),
                )
            }
            SubeSuave(320, reducido) {
                Text(
                    "${hhmm(entrada.ts)} · total de hoy ${Speech.money(totalHoy).removePrefix("S/").trim()}",
                    Modifier.padding(top = if (ancha) 14.dp else 22.dp), color = Palette.Ink3, style = TextStyle(fontFamily = Texto, fontSize = 13.5.sp),
                )
            }
        }

        if (ancha) {
            Row(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1.1f), contentAlignment = Alignment.Center) {
                    Vumetro(VuEstado.HABLANDO, barras = 7, alto = 64.dp, ancho = 9.dp, espacio = 8.dp)
                }
                Column(Modifier.weight(1.3f), horizontalAlignment = Alignment.CenterHorizontally) { textos() }
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Vumetro(VuEstado.HABLANDO, barras = 7, alto = 64.dp, ancho = 9.dp, espacio = 8.dp)
                Box(Modifier.size(34.dp))
                textos()
            }
        }
    }
}

/** Una moneda: degradado radial #FFE9A8 → #E8B54A → #B9822A, cae girando 1.5 s y se desvanece. */
@Composable
private fun Moneda(i: Int, ancho: Dp, alto: Dp) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(1500, 120 + i * 110, EaseSol)) }
    val density = LocalDensity.current
    val t = p.value
    val aparece = if (t < 0.18f) t / 0.18f else 1f - (t - 0.18f) / 0.82f
    val izq = ancho * ((8f + i * 13f + (if (i % 2 == 1) 4f else -4f)) / 100f)
    Canvas(
        Modifier.offset(x = izq, y = alto * 0.20f).size(26.dp).graphicsLayer {
            alpha = if (t == 0f) 0f else aparece.coerceIn(0f, 1f)
            translationY = with(density) { (-70f + 490f * t).dp.toPx() }
            val s = 0.5f + 0.5f * t; scaleX = s; scaleY = s
            rotationZ = 220f * t
        },
    ) {
        val r = size.minDimension / 2f
        drawCircle(Color.Black.copy(alpha = 0.25f), radius = r, center = Offset(r, r + 2.dp.toPx()))
        drawCircle(
            Brush.radialGradient(
                0f to Color(0xFFFFE9A8), 0.58f to Color(0xFFE8B54A), 1f to Color(0xFFB9822A),
                center = Offset(size.width * 0.34f, size.height * 0.30f), radius = size.width * 0.96f,
            ),
            radius = r, center = Offset(r, r),
        )
    }
}
