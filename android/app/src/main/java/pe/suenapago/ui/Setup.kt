package pe.suenapago.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Un paso de la configuración guiada. Se muestra uno a la vez, el primero que falte.
 * [content] reemplaza el botón principal cuando el paso necesita algo propio (p. ej. la prueba de sonido).
 * [help] se muestra en una hoja inferior, con [helpTitle] como título y [helpLabel] como enlace.
 */
class SetupStep(
    val title: String,
    val body: String,
    val done: Boolean,
    val action: String? = null,
    val onAction: () -> Unit = {},
    val secondary: String? = null,
    val onSecondary: () -> Unit = {},
    val help: (@Composable ColumnScope.() -> Unit)? = null,
    val helpTitle: String = "Ayuda",
    val helpLabel: String = "¿No te deja o no sabes cómo? Ver ayuda",
    val content: (@Composable () -> Unit)? = null,
)

/** Tarjeta de configuración: "Paso 2 de 4", el paso actual en grande y la lista de pasos. Rebota al entrar. */
@Composable
fun SetupCard(steps: List<SetupStep>) {
    val current = steps.indexOfFirst { !it.done }
    if (current < 0) return
    val step = steps[current]
    var ayuda by remember { mutableStateOf(false) }
    val reducido = animacionesReducidas()
    val escala = remember { Animatable(if (reducido) 1f else 0.88f) }
    LaunchedEffect(Unit) { if (!reducido) escala.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)) }
    val forma = MaterialTheme.shapes.large
    Column(
        Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 18.dp)
            .graphicsLayer { scaleX = escala.value; scaleY = escala.value; alpha = ((escala.value - 0.88f) / 0.12f).coerceIn(0f, 1f) }
            .clip(forma).background(Palette.Surf).border(2.dp, Palette.AcLine, forma).padding(22.dp),
    ) {
        Ceja("Configuración · paso ${current + 1} de ${steps.size}", Palette.Ac2)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            steps.forEachIndexed { i, _ ->
                Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(if (i < current) Palette.Ac else Palette.Surf3))
            }
        }
        Text(
            step.title, Modifier.padding(bottom = 10.dp), color = Palette.Ink,
            style = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, lineHeight = 27.sp, letterSpacing = (-0.028).em),
        )
        Text(step.body, Modifier.padding(bottom = 18.dp), color = Palette.Ink2, style = TextStyle(fontFamily = Texto, fontSize = 14.5.sp, lineHeight = 23.sp))
        if (step.content != null) {
            step.content.invoke()
        } else if (step.action != null) {
            BigButton(step.action, step.onAction)
        }
        if (step.secondary != null) Txt(step.secondary, step.onSecondary, centrado = true)
        if (step.help != null) Txt(step.helpLabel, { ayuda = true }, centrado = true)
        Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            steps.forEachIndexed { i, s -> StepLine(i + 1, s.title, s.done, i == current) }
        }
    }
    if (ayuda && step.help != null) Hoja(step.helpTitle, { ayuda = false }) { step.help.invoke(this) }
}

@Composable
fun BigButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, icono: Ico? = null) =
    Boton(label, onClick, modifier, icono = icono)

@Composable
private fun StepLine(n: Int, title: String, done: Boolean, current: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        Box(
            Modifier.size(26.dp).clip(CircleShape).background(
                when {
                    done -> Palette.OkSoft
                    current -> Palette.Ac
                    else -> Palette.Surf3
                },
            ),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icono(Ico.CHECK, tint = Palette.Ok, tamano = 14.dp, trazo = 2.6f)
            else Text(
                "$n", color = if (current) Palette.OnAc else Palette.Ink3,
                style = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 12.sp),
            )
        }
        Text(
            title, color = if (done) Palette.Ink2 else if (current) Palette.Ink else Palette.Ink3,
            style = TextStyle(fontFamily = Texto, fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal, fontSize = 13.5.sp),
        )
    }
}

/** Pasos numerados dentro de una ayuda: caja lila con un título y la lista. */
@Composable
fun CajaAyuda(titulo: String, vararg lines: String) {
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(Palette.AcSoft).border(1.dp, Palette.AcLine, MaterialTheme.shapes.small).padding(16.dp),
    ) {
        Text(titulo, Modifier.padding(bottom = 10.dp), color = Palette.Ac2, style = TextStyle(fontFamily = Texto, fontWeight = FontWeight.SemiBold, fontSize = 14.sp))
        lines.forEachIndexed { i, l ->
            Row(Modifier.padding(bottom = if (i < lines.lastIndex) 4.dp else 0.dp)) {
                Text("${i + 1}.", Modifier.width(20.dp), color = Palette.Ink2, style = TextStyle(fontFamily = Texto, fontSize = 13.5.sp, lineHeight = 23.sp))
                Text(l, color = Palette.Ink2, style = TextStyle(fontFamily = Texto, fontSize = 13.5.sp, lineHeight = 23.sp))
            }
        }
    }
}

/**
 * Prueba de sonido: la frase, "Escuchar la prueba" y, después de sonar, "No se escuchó" / "Sí, se escuchó".
 * Si no se escuchó, una hoja con las tres causas más comunes. [onHeard] marca el paso como hecho.
 */
@Composable
fun SoundTest(onPlay: () -> Unit, onHeard: () -> Unit, onOpenVoice: () -> Unit) {
    var asked by remember { mutableStateOf(false) }
    var notHeard by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Palette.Surf2).border(1.dp, Palette.Line, MaterialTheme.shapes.medium).padding(18.dp),
    ) {
        Row(Modifier.padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icono(Ico.VOZ, tint = Palette.Ink2)
            Text(
                "“Recibiste un Yape de 5 soles de Daniela Tor”", Modifier.weight(1f), color = Palette.Ink,
                style = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 15.5.sp, lineHeight = 21.7.sp, letterSpacing = (-0.01).em),
            )
        }
        Boton(if (asked) "Volver a escuchar" else "Escuchar la prueba", { onPlay(); asked = true }, icono = Ico.PLAY)
        if (asked) {
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Boton("No se escuchó", { notHeard = true }, Modifier.weight(1f), EstiloBoton.SOFT, chico = true, completo = false)
                Boton("Sí, se escuchó", onHeard, Modifier.weight(1f), EstiloBoton.CLARO, chico = true, completo = false)
            }
        }
    }
    if (notHeard) Hoja("No se escuchó", { notHeard = false }) {
        HojaTexto("Casi siempre es una de estas tres, en este orden:")
        Caja {
            FilaAjuste(Ico.BOCINA, "Volumen del celular", "Súbelo con el botón del costado mientras suena")
            FilaAjuste(Ico.VOZ, "Falta la voz en español", "Ajustes del celular › Texto a voz › descargar Español", divisor = true)
            FilaAjuste(Ico.MUDO, "El celular está en silencio", "Revisa el modo No molestar", divisor = true)
        }
        Spacer(Modifier.height(18.dp))
        Boton("Abrir ajustes de voz", { notHeard = false; onOpenVoice() })
    }
}
