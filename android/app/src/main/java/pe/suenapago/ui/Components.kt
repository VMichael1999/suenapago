package pe.suenapago.ui

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.suenapago.core.Speech
import pe.suenapago.data.HistoryEntry
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos

// ───────────────────────── Estructura básica ─────────────────────────

@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null, onSettings: (() -> Unit)? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            BotonRedondo(onClick = onBack, descripcion = "Volver") { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) }
            Spacer(Modifier.width(10.dp))
        }
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).padding(start = if (onBack == null) 4.dp else 0.dp))
        trailing()
        if (onSettings != null) {
            BotonRedondo(onClick = onSettings, descripcion = "Ajustes") { Icon(Icons.Filled.Settings, contentDescription = null) }
        }
    }
}

/** Botón de ícono circular de 42.dp. */
@Composable
fun BotonRedondo(onClick: () -> Unit, descripcion: String, activo: Boolean = false, content: @Composable () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(CircleShape)
            .background(if (activo) Palette.AcSoft else Palette.Surf2)
            .border(1.dp, if (activo) Palette.AcLine else Palette.Line, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = descripcion },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides (if (activo) Palette.Ac2 else Palette.Ink),
        ) { Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) { content() } }
    }
}

/** Caja con borde de 1.dp: la profundidad se hace con línea, no con sombra. */
@Composable
fun Section(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = Palette.Surf,
        border = BorderStroke(1.dp, Palette.Line),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

enum class Tone { OK, WARN, BAD, NEUTRAL }

@Composable
fun toneColor(t: Tone): Color = when (t) {
    Tone.OK -> Palette.Ok
    Tone.WARN -> Palette.Warn
    Tone.BAD -> Palette.Bad
    Tone.NEUTRAL -> Palette.Ac
}

@Composable
fun Pill(text: String, tone: Tone) {
    val c = toneColor(tone)
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = c,
        modifier = Modifier.clip(CircleShape).background(c.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 5.dp),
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
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Palette.Ink2)
        }
        if (action != null) TextButton(onClick = onAction) { Text(action, color = Palette.Ac2) }
    }
}

@Composable
fun ToggleRow(title: String, detail: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = Palette.Ink2)
        }
        Spacer(Modifier.width(12.dp))
        AppSwitch(checked, onChange)
    }
}

/** Switch de 52 × 31.dp: pista gris apagado y morada encendido; pulgar de 25.dp. */
@Composable
fun AppSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val x by animateFloatAsState(if (checked) 21f else 0f, tween(160), label = "thumb")
    Box(
        Modifier.size(width = 52.dp, height = 31.dp).clip(CircleShape)
            .background(if (checked) Palette.Ac else Palette.Surf3)
            .clickable(role = Role.Switch) { onChange(!checked) }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.offset(x = x.dp).size(25.dp).clip(CircleShape).background(if (checked) Palette.OnAc else Palette.Ink3))
    }
}

/** Selector de tres (o más) opciones: píldora con la opción activa rellena de morado. */
@Composable
fun SelectorPildora(opciones: List<String>, seleccion: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(CircleShape).background(Palette.Surf2).border(1.dp, Palette.Line, CircleShape).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        opciones.forEachIndexed { i, texto ->
            val on = i == seleccion
            Box(
                Modifier.weight(1f).height(44.dp).clip(CircleShape)
                    .background(if (on) Palette.Ac else Color.Transparent)
                    .clickable(role = Role.RadioButton) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(texto, style = MaterialTheme.typography.labelLarge, fontSize = 14.sp, color = if (on) Palette.OnAc else Palette.Ink, maxLines = 1)
            }
        }
    }
}

// ───────────────────────── Vúmetro y lámpara ─────────────────────────

enum class VuEstado { REPOSO, HABLANDO, MUDO }

/** Alturas base (en % del alto) con forma de onda: no es una fila de puntos iguales. */
private val BASES = floatArrayOf(.20f, .34f, .26f, .46f, .30f, .42f, .24f, .36f, .22f, .32f)

@Composable
internal fun animacionesReducidas(): Boolean {
    val ctx = LocalContext.current
    return remember { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/**
 * La firma visual. En reposo respira (1.45×, ciclo 2.4 s, desfase 90 ms por barra);
 * hablando salta entre 0.7× su base y el 100 % (0.6 s en reversa); mudo se queda quieto al 60 %.
 */
@Composable
fun Vumetro(
    estado: VuEstado,
    modifier: Modifier = Modifier,
    barras: Int = 10,
    alto: Dp = 42.dp,
    ancho: Dp = 7.dp,
    espacio: Dp = 6.dp,
) {
    val reducido = animacionesReducidas()
    val periodo = if (estado == VuEstado.HABLANDO) 1200 else 2400
    val t = rememberInfiniteTransition(label = "vu")
    val fase by t.animateFloat(0f, 1f, infiniteRepeatable(tween(periodo, easing = LinearEasing), RepeatMode.Restart), label = "fase")
    Row(
        modifier.height(alto),
        horizontalArrangement = Arrangement.spacedBy(espacio),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(barras) { i ->
            val base = BASES[i % BASES.size]
            val p = ((fase - i * 0.09f / (periodo / 1000f)) % 1f + 1f) % 1f
            val onda = (0.5f - 0.5f * cos(2f * PI.toFloat() * p)) // 0..1..0
            val frac = when {
                estado == VuEstado.MUDO -> base * 0.6f
                reducido -> base
                estado == VuEstado.HABLANDO -> base * 0.7f + (1f - base * 0.7f) * onda
                else -> base * (1f + 0.45f * onda)
            }.coerceIn(0.04f, 1f)
            Box(
                Modifier.width(ancho).height(alto * frac)
                    .clip(CircleShape).background(if (estado == VuEstado.MUDO) Palette.Ink3 else Palette.Ac),
            )
        }
    }
}

enum class Lamp { OK, WARN, BAD, OFF }

/** El piloto del aparato: un punto de color y una palabra. Responde "¿está funcionando?". */
@Composable
fun Lampara(estado: Lamp, palabra: String, modifier: Modifier = Modifier) {
    val color = when (estado) { Lamp.OK -> Palette.Ok; Lamp.WARN -> Palette.Warn; Lamp.BAD -> Palette.Bad; Lamp.OFF -> Palette.Ink3 }
    val reducido = animacionesReducidas()
    val t = rememberInfiniteTransition(label = "lamp")
    val pulso by t.animateFloat(1f, 0.45f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "pulso")
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(contentAlignment = Alignment.Center) {
            if (estado != Lamp.OFF) Box(Modifier.size(17.dp).clip(CircleShape).background(color.copy(alpha = 0.16f)))
            Box(Modifier.size(9.dp).clip(CircleShape).background(color).alpha(if (estado == Lamp.OK && !reducido) pulso else 1f))
        }
        Text(
            palabra, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
            color = if (estado == Lamp.OK) Palette.Ok else Palette.Ink2,
        )
    }
}

// ───────────────────────── Héroe de estado ─────────────────────────

/**
 * Estado principal. En el estado normal (Tone.OK) el tono es el morado de la marca, no el verde:
 * el verde grande competiría con los montos, que son lo único verde de la app.
 * [medalla] reemplaza el ícono (la bocina pone ahí el vúmetro).
 */
@Composable
fun HeroEstado(
    title: String,
    body: String,
    tone: Tone,
    medalla: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit = {},
) {
    val (fondo, borde, icono, fg, vector) = when (tone) {
        Tone.OK, Tone.NEUTRAL -> Heroe(Palette.AcSoft, Palette.AcLine, Palette.AcLine, Palette.Ac2, Icons.Filled.Check)
        Tone.WARN -> Heroe(Palette.WarnSoft, Palette.Warn.copy(alpha = 0.24f), Palette.WarnSoft, Palette.Warn, Icons.Filled.Warning)
        Tone.BAD -> Heroe(Palette.BadSoft, Palette.Bad.copy(alpha = 0.26f), Palette.BadSoft, Palette.Bad, Icons.Filled.Info)
    }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
        border = BorderStroke(1.dp, borde),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.background(Brush.verticalGradient(listOf(fondo, Palette.Surf), endY = 700f)).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (medalla != null) medalla() else Box(
                Modifier.size(40.dp).clip(CircleShape).background(icono),
                contentAlignment = Alignment.Center,
            ) { Icon(vector, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp)) }
            Spacer(Modifier.height(4.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = Palette.Ink2, modifier = Modifier.padding(end = 24.dp))
            content()
        }
    }
}

private data class Heroe(val fondo: Color, val borde: Color, val icono: Color, val fg: Color, val vector: ImageVector)

/** Nombre anterior, conservado para no tocar cada pantalla. */
@Composable
fun StatusHero(title: String, body: String, tone: Tone, content: @Composable () -> Unit = {}) =
    HeroEstado(title, body, tone, null, content)

// ───────────────────────── Fechas ─────────────────────────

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

// ───────────────────────── Total del día ─────────────────────────

/** Monto grande con el "S/" al 44 % del tamaño y en gris. */
@Composable
fun MontoGrande(cents: Long, estilo: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.displayMedium, color: Color = Palette.Ink) {
    val numero = Speech.money(cents).removePrefix("S/").trim()
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(fontSize = estilo.fontSize * 0.44f, color = Palette.Ink2, fontWeight = FontWeight.Bold)) { append("S/ ") }
            append(numero)
        },
        style = estilo, color = color,
    )
}

/** Tarjeta del total de hoy, con una barra por hora de atención (8 a 19): la forma del día. */
@Composable
fun TotalDelDia(items: List<HistoryEntry>, startOfDay: Long) {
    val today = items.filter { it.ts >= startOfDay }
    val total = today.sumOf { it.amountCents }
    val cal = remember { Calendar.getInstance() }
    val porHora = LongArray(12)
    today.forEach {
        cal.timeInMillis = it.ts
        val h = cal.get(Calendar.HOUR_OF_DAY)
        if (h in 8..19) porHora[h - 8] += it.amountCents
    }
    val max = (porHora.maxOrNull() ?: 0L).coerceAtLeast(1L)
    Surface(
        shape = MaterialTheme.shapes.large, color = Palette.Surf,
        border = BorderStroke(1.dp, Palette.Line), modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("TOTAL DE HOY", style = MaterialTheme.typography.labelMedium, color = Palette.Ink3, modifier = Modifier.weight(1f))
                Text("${today.size} ${if (today.size == 1) "Yape" else "Yapes"}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = Palette.Ink2)
            }
            Spacer(Modifier.height(10.dp))
            MontoGrande(total)
            Row(Modifier.fillMaxWidth().height(28.dp).offset(y = 8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                porHora.forEach { c ->
                    val frac = if (c == 0L) 0f else (c.toFloat() / max).coerceIn(0.12f, 1f)
                    Box(
                        Modifier.weight(1f).height(if (c == 0L) 4.dp else 28.dp * frac)
                            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                            .background(if (c == 0L) Palette.Surf3 else Palette.Ac),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** Nombre anterior: ahora es la tarjeta completa. */
@Composable
fun TodayTotal(items: List<HistoryEntry>, startOfDay: Long) = TotalDelDia(items, startOfDay)

// ───────────────────────── Lista de Yapes ─────────────────────────

private const val NUEVO_MS = 40_000L

fun esNuevo(e: HistoryEntry, ahora: Long = System.currentTimeMillis()) = ahora - e.ts in 0..NUEVO_MS

@Composable
fun Avatar(texto: String, oculto: Boolean = false) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(Palette.Surf2), contentAlignment = Alignment.Center) {
        if (oculto) Icon(Icons.Filled.Info, contentDescription = null, tint = Palette.Ink2, modifier = Modifier.size(20.dp))
        else Text(
            texto.trim().take(1).uppercase().ifEmpty { "?" },
            style = MaterialTheme.typography.titleMedium, fontSize = 14.sp, color = Palette.Ink2,
        )
    }
}

/** Fila de un Yape: avatar con inicial, nombre, hora y monto en verde. Entra con un desliz de 10.dp. */
@Composable
fun FilaYape(e: HistoryEntry, meta: String, indice: Int = 0, trailing: @Composable () -> Unit = {}) {
    val nuevo = esNuevo(e)
    AnimatedVisibility(
        visible = true,
        enter = fadeIn(tween(400, delayMillis = indice.coerceAtMost(8) * 40)) +
            slideInVertically(tween(400, delayMillis = indice.coerceAtMost(8) * 40)) { 10 },
    ) {
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                .background(if (nuevo) Brush.horizontalGradient(listOf(Palette.AcSoft, Palette.Surf), endX = 700f) else Brush.horizontalGradient(listOf(Palette.Surf, Palette.Surf)))
                .border(if (nuevo) 1.5.dp else 1.dp, if (nuevo) Palette.AcLine else Palette.Line, MaterialTheme.shapes.small)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(e.sender, e.hidden)
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (e.hidden) "Yape con contenido oculto" else e.sender,
                    style = MaterialTheme.typography.titleMedium, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(if (nuevo) "recién llegado" else meta, style = MaterialTheme.typography.bodySmall, color = if (nuevo) Palette.Ac2 else Palette.Ink2)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                if (e.hidden) "S/ ?" else Speech.money(e.amountCents),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold,
                color = if (e.hidden) Palette.Ink3 else Palette.Ok,
            )
            trailing()
        }
    }
}

@Composable
fun HistoryRow(e: HistoryEntry, meta: String) = FilaYape(e, meta)

@Composable
fun EmptyNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = Palette.Ink3, modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp))
}

@Composable
fun GrupoEtiqueta(texto: String) {
    Text(texto.uppercase(), style = MaterialTheme.typography.labelMedium, color = Palette.Ink3, modifier = Modifier.padding(start = 4.dp))
}

// ───────────────────────── Barra inferior ─────────────────────────

/** Tres destinos y nada más: Hoy · Historial · Ajustes. El activo va en morado, sin indicador de fondo. */
@Composable
fun BarraInferior(actual: Route, onSelect: (Route) -> Unit) {
    val destinos = listOf(
        Triple(Route.HOME, "Hoy", Icons.Filled.Home),
        Triple(Route.HISTORY, "Historial", Icons.Filled.DateRange),
        Triple(Route.SETTINGS, "Ajustes", Icons.Filled.Settings),
    )
    Column(Modifier.fillMaxWidth().background(Palette.Bg)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Line2))
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
            destinos.forEach { (ruta, texto, icono) ->
                val on = ruta == actual
                Column(
                    Modifier.weight(1f).clip(MaterialTheme.shapes.small)
                        .clickable(role = Role.Tab) { onSelect(ruta) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(icono, contentDescription = null, tint = if (on) Palette.Ac2 else Palette.Ink3, modifier = Modifier.size(24.dp))
                    Text(texto, style = MaterialTheme.typography.labelSmall, letterSpacing = 0.sp, color = if (on) Palette.Ac2 else Palette.Ink3)
                }
            }
        }
    }
}
