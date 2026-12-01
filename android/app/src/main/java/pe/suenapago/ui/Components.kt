package pe.suenapago.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pe.suenapago.core.Speech
import pe.suenapago.data.HistoryEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null, onSettings: (() -> Unit)? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
        }
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).padding(start = if (onBack == null) 4.dp else 0.dp))
        trailing()
        if (onSettings != null) {
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = "Ajustes") }
        }
    }
}

@Composable
fun Section(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

enum class Tone { OK, WARN, BAD, NEUTRAL }

@Composable
fun toneColor(t: Tone): Color = when (t) {
    Tone.OK -> okColor()
    Tone.WARN -> warnColor()
    Tone.BAD -> badColor()
    Tone.NEUTRAL -> MaterialTheme.colorScheme.primary
}

@Composable
fun Pill(text: String, tone: Tone) {
    val c = toneColor(tone)
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = c,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(c.copy(alpha = 0.14f)).padding(horizontal = 9.dp, vertical = 5.dp),
    )
}

@Composable
fun Dot(tone: Tone) {
    Box(Modifier.size(10.dp).clip(CircleShape).background(toneColor(tone)))
}

/** Fila de "lista de chequeo": punto de color, título, detalle y una acción opcional. */
@Composable
fun CheckRow(title: String, detail: String, tone: Tone, action: String? = null, onAction: () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Dot(tone)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
fun ToggleRow(title: String, detail: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        AppSwitch(checked, onChange)
    }
}

/**
 * Switch con los colores de la app. Apagado: botón y borde en gris verdoso bien visibles
 * (el de Material por defecto casi desaparece sobre el fondo oscuro).
 */
@Composable
fun AppSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = cs.onPrimary,
            checkedTrackColor = cs.primary,
            checkedBorderColor = cs.primary,
            uncheckedThumbColor = cs.onSurfaceVariant,
            uncheckedTrackColor = cs.surfaceVariant,
            uncheckedBorderColor = cs.onSurfaceVariant,
        ),
    )
}

private val timeFmt = SimpleDateFormat("HH:mm", Locale("es", "PE"))
private val dayTimeFmt = SimpleDateFormat("dd/MM HH:mm", Locale("es", "PE"))

fun hhmm(ts: Long): String = timeFmt.format(Date(ts))
fun dayTime(ts: Long): String = dayTimeFmt.format(Date(ts))

fun agoText(ts: Long, now: Long = System.currentTimeMillis()): String {
    if (ts <= 0) return "nunca"
    val min = (now - ts) / 60_000
    return when {
        min < 1 -> "hace instantes"
        min < 60 -> "hace $min min"
        min < 24 * 60 -> "hace ${min / 60} h"
        else -> dayTime(ts)
    }
}

/** Total del día en grande. */
@Composable
fun TodayTotal(items: List<HistoryEntry>, startOfDay: Long) {
    val today = items.filter { it.ts >= startOfDay }
    val total = today.sumOf { it.amountCents }
    Column {
        Text(
            "Total de hoy · ${today.size} ${if (today.size == 1) "Yape" else "Yapes"}",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(Speech.money(total), style = MaterialTheme.typography.displaySmall)
    }
}

@Composable
fun HistoryRow(e: HistoryEntry, meta: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (e.hidden) "Yape (contenido oculto)" else e.sender,
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                if (e.hidden) "S/ ?" else "+ " + Speech.money(e.amountCents),
                fontFamily = Mono, fontWeight = FontWeight.Bold, color = okColor(),
            )
        }
    }
}

@Composable
fun EmptyNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 6.dp))
}
