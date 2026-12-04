package pe.suenapago.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Un paso de la configuración guiada. Se muestra uno a la vez, el primero que falte.
 * [content] reemplaza el botón principal cuando el paso necesita algo propio (p. ej. la prueba de sonido).
 */
class SetupStep(
    val title: String,
    val body: String,
    val done: Boolean,
    val action: String? = null,
    val onAction: () -> Unit = {},
    val secondary: String? = null,
    val onSecondary: () -> Unit = {},
    val help: (@Composable () -> Unit)? = null,
    val content: (@Composable () -> Unit)? = null,
)

/** Tarjeta de configuración: "Paso 2 de 4", el paso actual en grande y la lista de pasos. */
@Composable
fun SetupCard(steps: List<SetupStep>) {
    val current = steps.indexOfFirst { !it.done }
    if (current < 0) return
    val step = steps[current]
    val doneCount = steps.count { it.done }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = Palette.Surf,
        border = BorderStroke(2.dp, Palette.AcLine),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                "CONFIGURACIÓN · PASO ${current + 1} DE ${steps.size}",
                style = MaterialTheme.typography.labelMedium, color = Palette.Ac2,
            )
            // Una barrita por paso, redondeada.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                steps.forEachIndexed { i, _ ->
                    Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(if (i <= doneCount) Palette.Ac else Palette.Surf3))
                }
            }
            Text(step.title, style = MaterialTheme.typography.headlineSmall)
            Text(step.body, style = MaterialTheme.typography.bodyMedium, color = Palette.Ink2)
            if (step.content != null) {
                step.content.invoke()
            } else if (step.action != null) {
                BigButton(step.action, step.onAction)
            }
            if (step.secondary != null) {
                TextButton(onClick = step.onSecondary, modifier = Modifier.fillMaxWidth()) { Text(step.secondary) }
            }
            step.help?.let { HelpToggle(it) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                steps.forEachIndexed { i, s -> StepLine(i + 1, s.title, s.done, i == current) }
            }
        }
    }
}

@Composable
fun BigButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick, modifier = modifier.fillMaxWidth().height(58.dp), shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = Palette.Ac, contentColor = Palette.OnAc),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun HelpToggle(content: @Composable () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column {
        TextButton(onClick = { open = !open }) { Text(if (open) "Ocultar ayuda" else "¿No te deja o no sabes cómo? Ver ayuda", color = Palette.Ac2) }
        AnimatedVisibility(open) {
            Surface(shape = MaterialTheme.shapes.small, color = Palette.AcSoft) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
            }
        }
    }
}

@Composable
private fun StepLine(n: Int, title: String, done: Boolean, current: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(26.dp).clip(CircleShape).background(
                when {
                    done -> Palette.OkSoft
                    current -> Palette.Ac
                    else -> Palette.Surf3
                }
            ),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(Icons.Filled.Check, contentDescription = "Hecho", tint = Palette.Ok, modifier = Modifier.size(16.dp))
            else Text("$n", fontSize = 13.sp, fontWeight = FontWeight.Bold,
                color = if (current) Palette.OnAc else Palette.Ink3)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            title, style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
            color = if (done) Palette.Ink2 else if (current) Palette.Ink else Palette.Ink3,
        )
    }
}

/** Pasos numerados dentro de una ayuda. */
@Composable
fun HelpSteps(vararg lines: String) {
    lines.forEachIndexed { i, l ->
        Row {
            Text("${i + 1}.", fontWeight = FontWeight.Bold, modifier = Modifier.width(22.dp), color = Palette.Ac2)
            Text(l, style = MaterialTheme.typography.bodyMedium, color = Palette.Ink)
        }
    }
}

/**
 * Prueba de sonido: dice una frase y pregunta "¿La escuchaste?". Si no, da soluciones simples.
 * [onHeard] marca el paso como hecho.
 */
@Composable
fun SoundTest(onPlay: () -> Unit, onHeard: () -> Unit, onOpenVoice: () -> Unit) {
    var asked by remember { mutableStateOf(false) }
    var notHeard by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BigButton(if (asked) "Volver a probar" else "Probar sonido", { onPlay(); asked = true; notHeard = false })
        if (asked && !notHeard) {
            Text("¿Escuchaste “Recibiste un Yape de 5 soles…”?", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onHeard, shape = CircleShape, modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Palette.Ac, contentColor = Palette.OnAc)) { Text("Sí, lo escuché") }
                OutlinedButton(onClick = { notHeard = true }, shape = CircleShape, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text("No escuché", color = Palette.Ink) }
            }
        }
        if (notHeard) {
            Surface(shape = MaterialTheme.shapes.small, color = Palette.AcSoft) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Prueba esto:", fontWeight = FontWeight.Bold, color = Palette.Ac2)
                    HelpSteps(
                        "Sube el volumen con los botones del costado del celular (el de música o videos).",
                        "Si sigue sin sonar, toca “Instalar voz” y descarga la voz en Español.",
                        "Vuelve aquí y toca “Volver a probar”.",
                    )
                    OutlinedButton(onClick = onOpenVoice, shape = CircleShape) { Text("Instalar voz", color = Palette.Ink) }
                }
            }
        }
    }
}
