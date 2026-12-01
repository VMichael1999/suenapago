package pe.suenapago.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pe.suenapago.core.Speech
import pe.suenapago.data.HistoryEntry
import pe.suenapago.data.HistoryStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Yapes de un mismo día. */
data class DayGroup(val dayStart: Long, val items: List<HistoryEntry>) {
    val totalCents: Long get() = items.sumOf { it.amountCents }
}

fun groupByDay(items: List<HistoryEntry>): List<DayGroup> =
    items.sortedByDescending { it.ts }
        .groupBy { HistoryStore.startOfDay(it.ts) }
        .map { (day, list) -> DayGroup(day, list) }
        .sortedByDescending { it.dayStart }

private val dayFmt = SimpleDateFormat("EEEE d 'de' MMMM", Locale("es", "PE"))
private val dayFmtYear = SimpleDateFormat("EEEE d 'de' MMMM 'de' yyyy", Locale("es", "PE"))

/** "Hoy", "Ayer", "Jueves 27 de noviembre", y el año si no es el actual. */
fun dayLabel(dayStart: Long, today: Long = HistoryStore.startOfToday()): String {
    val yesterday = HistoryStore.startOfDay(today - 12 * 3600_000L)
    val label = when (dayStart) {
        today -> "Hoy"
        yesterday -> "Ayer"
        else -> {
            val sameYear = SimpleDateFormat("yyyy", Locale.US).let { it.format(Date(dayStart)) == it.format(Date(today)) }
            (if (sameYear) dayFmt else dayFmtYear).format(Date(dayStart))
        }
    }
    return label.replaceFirstChar { it.uppercase() }
}

/** Historial completo agrupado por fecha, con total por día y opción de borrar. */
@Composable
fun HistoryScreen(a: AppActions, emisor: Boolean) {
    val ctx = LocalContext.current
    val store = HistoryStore.get(ctx)
    val items by store.items.collectAsStateWithLifecycle()
    val groups = remember(items) { groupByDay(items) }
    var confirmAll by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        TopBar("Historial", onBack = a::back)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            item {
                Section {
                    Text(
                        "${items.size} ${if (items.size == 1) "Yape registrado" else "Yapes registrados"} · ${Speech.money(items.sumOf { it.amountCents })} en total",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (!confirmAll) {
                        TextButton(onClick = { confirmAll = true }, enabled = items.isNotEmpty()) { Text("Borrar todo el historial") }
                    } else {
                        Text("Se borrarán todos los Yapes guardados en este celular. No se puede deshacer.",
                            style = MaterialTheme.typography.bodySmall, color = badColor())
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DangerButton("Borrar todo") { store.clear(); confirmAll = false }
                            TextButton(onClick = { confirmAll = false }) { Text("Cancelar") }
                        }
                    }
                }
            }
            if (groups.isEmpty()) item { EmptyNote("Todavía no hay Yapes registrados.") }
            groups.forEach { g ->
                item(key = "day-${g.dayStart}") { DayHeader(g, onDeleteDay = { store.deleteDay(g.dayStart) }) }
                items(g.items, key = { it.id }) { e ->
                    DeletableHistoryRow(e, meta(e, emisor), onDelete = { store.delete(e.id) })
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

fun meta(e: HistoryEntry, emisor: Boolean): String = buildString {
    append(hhmm(e.ts))
    e.code?.let { append(" · cód. ").append(it) }
    if (emisor && !e.delivered) append(" · pendiente (sin internet)")
    if (!emisor && !e.announced) append(" · no anunciado")
}

@Composable
private fun DayHeader(g: DayGroup, onDeleteDay: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    Column(Modifier.padding(top = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(dayLabel(g.dayStart), style = MaterialTheme.typography.titleMedium)
                Text(
                    "${g.items.size} ${if (g.items.size == 1) "Yape" else "Yapes"} · ${Speech.money(g.totalCents)}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!confirm) TextButton(onClick = { confirm = true }) { Text("Borrar día") }
        }
        if (confirm) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("¿Borrar los ${g.items.size} Yapes de este día?", style = MaterialTheme.typography.bodySmall,
                    color = badColor(), modifier = Modifier.weight(1f))
                DangerButton("Borrar") { onDeleteDay(); confirm = false }
                TextButton(onClick = { confirm = false }) { Text("No") }
            }
        }
    }
}

/** Fila del historial con botón de borrar y confirmación en la misma fila. */
@Composable
fun DeletableHistoryRow(e: HistoryEntry, meta: String, onDelete: () -> Unit) {
    var confirm by remember(e.id) { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (confirm) badColor() else MaterialTheme.colorScheme.outline),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (e.hidden) "Yape (contenido oculto)" else e.sender,
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!confirm) {
                Text(
                    if (e.hidden) "S/ ?" else "+ " + Speech.money(e.amountCents),
                    fontFamily = Mono, fontWeight = FontWeight.Bold, color = okColor(),
                )
                IconButton(onClick = { confirm = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Borrar este Yape", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                TextButton(onClick = { onDelete(); confirm = false }) { Text("Borrar", color = badColor()) }
                TextButton(onClick = { confirm = false }) { Text("No") }
            }
        }
    }
}

@Composable
private fun DangerButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = badColor(), contentColor = MaterialTheme.colorScheme.surface),
    ) { Text(label) }
}

/** Para las pantallas principales: Yapes de hoy y acceso al historial completo. */
@Composable
fun TodaySection(a: AppActions, items: List<HistoryEntry>, emisor: Boolean, emptyText: String) {
    val today = HistoryStore.startOfToday()
    val todays = items.filter { it.ts >= today }.sortedByDescending { it.ts }
    val days = remember(items) { items.map { HistoryStore.startOfDay(it.ts) }.distinct().size }
    val store = HistoryStore.get(LocalContext.current)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Hoy", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = { a.navigate(Route.HISTORY) }, enabled = items.isNotEmpty()) {
            Text(if (days > 1) "Historial ($days días)" else "Ver historial")
        }
    }
    if (todays.isEmpty()) EmptyNote(emptyText)
    todays.take(50).forEach { e -> DeletableHistoryRow(e, meta(e, emisor), onDelete = { store.delete(e.id) }) }
}
