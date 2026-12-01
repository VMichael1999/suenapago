package pe.suenapago.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import pe.suenapago.data.Mode

/** Primera pantalla: una sola pregunta, en palabras simples. */
@Composable
fun WelcomeScreen(a: AppActions) {
    val hasYape = a.isYapeInstalled()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            buildAnnotatedString {
                append("Suena")
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.secondary)) { append("Pago") }
            },
            style = MaterialTheme.typography.displaySmall,
        )
        Text(
            "Escucha en voz alta cada Yape que te llega: “Recibiste un Yape de 5 soles de Daniela”.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("¿En este celular tienes Yape?", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 16.dp))

        ChoiceCard(
            title = "Sí, aquí recibo mis Yapes",
            detail = "Este celular dirá en voz alta cada Yape que recibas." +
                if (hasYape) " (Encontramos Yape en este celular.)" else "",
            highlighted = hasYape,
        ) { a.chooseMode(Mode.EMISOR) }

        ChoiceCard(
            title = "No, solo quiero que suene aquí",
            detail = "Este celular será una bocina: anunciará los Yapes que lleguen a otro celular que tiene Yape.",
            highlighted = !hasYape,
        ) { a.chooseMode(Mode.BOCINA) }

        Text(
            "SuenaPago no es una app oficial de Yape ni del BCP. No pide tu clave ni mueve tu dinero.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ChoiceCard(title: String, detail: String, highlighted: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (highlighted) 2.dp else 1.dp, if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
