package pe.suenapago.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    var borrarTodo by remember { mutableStateOf(false) }
    var borrarDia by remember { mutableStateOf<DayGroup?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Nav("Historial", onBack = a::back, derecha = { BotonIcono(Ico.BASURA, "Borrar el historial", { if (items.isNotEmpty()) borrarTodo = true }) })
        TotalDelDia(items, HistoryStore.startOfToday())
        if (groups.isEmpty()) {
            Grupo { Caja { EmptyNote("Todavía no hay Yapes registrados.") } }
        }
        groups.forEach { g ->
            Grupo(null) {
                Row(Modifier.padding(start = 4.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ceja("${dayLabel(g.dayStart)} · ${Speech.money(g.totalCents).removePrefix("S/").trim()}", Palette.Ink3, Modifier.weight(1f))
                    Text(
                        "Borrar día", color = Palette.Ac2,
                        style = TextStyle(fontFamily = Texto, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp),
                        modifier = Modifier.clip(MaterialTheme.shapes.extraSmall).clickable { borrarDia = g }.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    g.items.forEachIndexed { i, e -> key(e.id) { DeletableHistoryRow(e, meta(e, emisor), onDelete = { store.delete(e.id) }, indice = i) } }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (borrarTodo) Hoja("¿Borrar el historial?", { borrarTodo = false }) {
        HojaTexto("Se borran los Yapes guardados en este celular. Tu dinero y tu cuenta de Yape no se tocan.")
        Boton("Borrar todo el historial", { store.clear(); borrarTodo = false }, estilo = EstiloBoton.MAL)
        Spacer(Modifier.height(10.dp))
        Boton("Cancelar", { borrarTodo = false }, estilo = EstiloBoton.LINEA)
    }
    borrarDia?.let { g ->
        Hoja("¿Borrar el día?", { borrarDia = null }) {
            HojaTexto("Se borran los ${g.items.size} Yapes de ${dayLabel(g.dayStart).lowercase()}. No se puede deshacer.")
            Boton("Borrar el día", { store.deleteDay(g.dayStart); borrarDia = null }, estilo = EstiloBoton.MAL)
            Spacer(Modifier.height(10.dp))
            Boton("Cancelar", { borrarDia = null }, estilo = EstiloBoton.LINEA)
        }
    }
}

fun meta(e: HistoryEntry, emisor: Boolean): String = buildString {
    append(hhmm(e.ts))
    e.code?.let { append(" · cód. ").append(it) }
    if (emisor && !e.delivered) append(" · pendiente (sin internet)")
    if (!emisor && !e.announced) append(" · no anunciado")
}

/** Fila del historial con botón de borrar y confirmación en la misma fila. */
@Composable
fun DeletableHistoryRow(e: HistoryEntry, meta: String, onDelete: () -> Unit, indice: Int = 0) {
    var confirm by remember(e.id) { mutableStateOf(false) }
    if (!confirm) {
        FilaYape(e, meta, indice) {
            Box(
                Modifier.size(34.dp).clip(androidx.compose.foundation.shape.CircleShape).clickable { confirm = true },
                contentAlignment = Alignment.Center,
            ) { Icono(Ico.BASURA, tint = Palette.Ink3, tamano = 19.dp) }
        }
    } else {
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(Palette.BadSoft)
                .border(1.dp, Palette.Bad.copy(alpha = 0.4f), MaterialTheme.shapes.small)
                .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("¿Borrar este Yape?", Modifier.weight(1f), color = Palette.Ink, style = TextStyle(fontFamily = Texto, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp))
            Txt("Borrar", { onDelete(); confirm = false }, color = Palette.Bad)
            Txt("No", { confirm = false }, color = Palette.Ink)
        }
    }
}

/** Para las pantallas de inicio: "Lo de hoy" (los 5 últimos) y acceso al historial completo. */
@Composable
fun ListaDeHoy(a: AppActions, items: List<HistoryEntry>, emisor: Boolean, emptyText: String) {
    val hoy = items.filter { it.ts >= HistoryStore.startOfToday() }.sortedByDescending { it.ts }
    Sube(100, Modifier.fillMaxWidth()) {
        if (hoy.isEmpty()) {
            Grupo { Caja { EmptyNote(emptyText) } }
        } else {
            Grupo("Lo de hoy") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    hoy.take(5).forEachIndexed { i, e -> FilaYape(e, meta(e, emisor), i) }
                }
                if (hoy.size > 5) Txt("Ver los ${hoy.size} de hoy", { a.navigate(Route.HISTORY) }, centrado = true)
            }
        }
    }
}
