package pe.suenapago.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.suenapago.core.Speech
import pe.suenapago.data.HistoryEntry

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
    val escala = remember { Animatable(if (reducido) 1f else 0.72f) }
    LaunchedEffect(entrada.id) {
        if (!reducido) escala.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow))
    }

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .clickable(onClick = onClose)
            .semantics { contentDescription = frase },
    ) {
        val w = with(density) { maxWidth.toPx() }
        val h = with(density) { maxHeight.toPx() }
        // Fondo: radial desde #3A1060 al 34 % del alto hasta #120F16.
        Box(
            Modifier.fillMaxSize().background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF3A1060), Color(0xFF120F16)),
                    center = Offset(w / 2f, h * 0.34f),
                    radius = h * 0.75f,
                ),
            ),
        )

        // Tres aros que se expanden desde el aparato: la onda de sonido.
        val centroY = maxHeight * 0.34f
        if (!reducido) {
            val t = rememberInfiniteTransition(label = "aros")
            val fase by t.animateFloat(0f, 1f, infiniteRepeatable(androidx.compose.animation.core.tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "fase")
            repeat(3) { i ->
                val p = ((fase - i * 600f / 1800f) % 1f + 1f) % 1f
                Box(
                    Modifier.align(Alignment.TopCenter).offset(y = centroY - 90.dp)
                        .size(180.dp).scale(0.5f + 1.6f * p).alpha((1f - p) * 0.45f)
                        .border(2.dp, Palette.Ac, CircleShape),
                )
            }
        }

        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        ) {
            Vumetro(VuEstado.HABLANDO, alto = 64.dp, ancho = 9.dp, espacio = 7.dp)
            Text("TE YAPEARON", style = MaterialTheme.typography.labelMedium, color = Palette.Ac2)
            Box(Modifier.scale(escala.value)) {
                if (entrada.hidden) Text("S/ ?", style = MaterialTheme.typography.displayLarge, color = Palette.Ink)
                else MontoGrande(entrada.amountCents, MaterialTheme.typography.displayLarge, Palette.Ink)
            }
            Text(
                if (entrada.hidden) "Nuevo Yape" else entrada.sender,
                style = MaterialTheme.typography.titleMedium, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                color = Palette.Ink, textAlign = TextAlign.Center,
            )
            Text(
                "${hhmm(entrada.ts)} · Hoy ${Speech.money(totalHoy)}",
                style = MaterialTheme.typography.bodyMedium, color = Palette.Ink3,
            )
        }
    }
}
