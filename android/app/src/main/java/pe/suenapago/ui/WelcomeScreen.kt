package pe.suenapago.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import pe.suenapago.data.Mode

/** Primera pantalla: una sola pregunta, en palabras simples. */
@Composable
fun WelcomeScreen(a: AppActions) {
    val hasYape = a.isYapeInstalled()
    val intro: @Composable () -> Unit = {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 36.dp)) {
            Vumetro(VuEstado.REPOSO, barras = 7, alto = 56.dp, ancho = 10.dp, espacio = 9.dp, alInicio = true)
            Text(
                buildAnnotatedString { append("Suena"); withStyle(SpanStyle(color = Palette.Ac)) { append("Pago") } },
                Modifier.padding(top = 30.dp), color = Palette.Ink,
                style = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 40.sp, lineHeight = 44.sp, letterSpacing = (-0.03).em),
            )
            Text(
                buildAnnotatedString {
                    append("Escucha en voz alta cada Yape que te llega. ")
                    withStyle(SpanStyle(color = Palette.Ink, fontWeight = FontWeight.SemiBold)) { append("“Recibiste un Yape de 5 soles de Michael.”") }
                },
                Modifier.padding(top = 14.dp, end = 40.dp), color = Palette.Ink2,
                style = TextStyle(fontFamily = Texto, fontSize = 15.5.sp, lineHeight = 24.8.sp),
            )
        }
    }
    val eleccion: @Composable (Dp) -> Unit = { arriba ->
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = arriba)) {
            Text(
                "¿En este celular tienes Yape?", Modifier.padding(start = 4.dp, bottom = 14.dp), color = Palette.Ink,
                style = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 17.sp, letterSpacing = (-0.01).em),
            )
            Elige(
                "Sí, aquí recibo mis Yapes", "Este celular dirá en voz alta cada Yape que recibas.",
                Ico.CELULAR, recomendado = hasYape, pin = if (hasYape) "Encontramos Yape aquí" else null,
            ) { a.chooseMode(Mode.EMISOR) }
            Box(Modifier.padding(top = 12.dp)) {
                Elige(
                    "No, solo quiero que suene aquí", "Este celular será una bocina: anunciará los Yapes que lleguen a otro celular.",
                    Ico.BOCINA, recomendado = !hasYape,
                ) { a.chooseMode(Mode.BOCINA) }
            }
        }
    }
    val aviso: @Composable () -> Unit = {
        Text(
            "SuenaPago no es una app oficial de Yape ni del BCP. No pide tu clave ni mueve tu dinero: solo lee el aviso que te llega y lo dice en voz alta.",
            Modifier.padding(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 40.dp), color = Palette.Ink2,
            style = TextStyle(fontFamily = Texto, fontSize = 12.5.sp, lineHeight = 20.6.sp),
        )
    }

    if (esAncha()) {
        // Horizontal: la presentación a la izquierda y la pregunta a la derecha, sin desplazarse.
        DosPaneles(izquierda = { intro(); aviso() }, derecha = { eleccion(28.dp) })
    } else {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            intro()
            eleccion(38.dp)
            aviso()
        }
    }
}

/** Tarjeta de elección: la recomendada lleva degradado y borde de 2.dp. */
@Composable
private fun Elige(titulo: String, detalle: String, icono: Ico, recomendado: Boolean, pin: String? = null, onClick: () -> Unit) {
    val forma = MaterialTheme.shapes.large
    Column(
        Modifier.fillMaxWidth().clip(forma)
            .then(if (recomendado) Modifier.degradadoCss(165f, 0f to Palette.AcSoft, 0.72f to Palette.Surf) else Modifier.background(Palette.Surf))
            .border(if (recomendado) 2.dp else 1.dp, if (recomendado) Palette.AcLine else Palette.Line, forma)
            .clickable(role = Role.Button, onClick = onClick).padding(24.dp),
    ) {
        Row(Modifier.padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(46.dp).clip(MaterialTheme.shapes.small).background(if (recomendado) Palette.Ac else Palette.Surf2),
                contentAlignment = Alignment.Center,
            ) { Icono(icono, tint = if (recomendado) Palette.OnAc else Palette.Ink2, tamano = 25.dp) }
            Text(
                titulo, Modifier.weight(1f), color = Palette.Ink,
                style = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, lineHeight = 24.sp, letterSpacing = (-0.022).em),
            )
        }
        Text(detalle, color = Palette.Ink2, style = TextStyle(fontFamily = Texto, fontSize = 14.5.sp, lineHeight = 22.5.sp))
        if (pin != null) {
            Text(
                pin, Modifier.padding(top = 12.dp).clip(CircleShape).background(Palette.Ac).padding(horizontal = 11.dp, vertical = 5.dp), color = Palette.OnAc,
                style = TextStyle(fontFamily = Texto, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 0.06.em),
            )
        }
    }
}
