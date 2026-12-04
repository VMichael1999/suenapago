package pe.suenapago.ui

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.widthIn
import android.provider.Settings
import android.view.Gravity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import pe.suenapago.core.Speech
import pe.suenapago.data.HistoryEntry
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// ───────────────────────── Utilidades de dibujo ─────────────────────────

/** Degradado lineal con el mismo ángulo que CSS (0° = hacia arriba, sentido horario). */
fun Modifier.degradadoCss(grados: Float, vararg paradas: Pair<Float, Color>): Modifier = drawBehind {
    val a = Math.toRadians(grados.toDouble())
    val dx = sin(a).toFloat(); val dy = -cos(a).toFloat()
    val largo = abs(size.width * dx) + abs(size.height * dy)
    val c = Offset(size.width / 2f, size.height / 2f)
    drawRect(
        Brush.linearGradient(
            colorStops = paradas, start = Offset(c.x - dx * largo / 2f, c.y - dy * largo / 2f),
            end = Offset(c.x + dx * largo / 2f, c.y + dy * largo / 2f),
        ),
    )
}

/** Caja con borde (profundidad con línea, sin sombras). */
fun Modifier.tarjeta(forma: Shape, fondo: Color = Palette.Surf, borde: Color = Palette.Line, ancho: Dp = 1.dp): Modifier =
    this.clip(forma).background(fondo).border(ancho, borde, forma)

@Composable
internal fun animacionesReducidas(): Boolean {
    val ctx = LocalContext.current
    return remember { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

private val EaseOutCubic = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f)
internal val EaseSube = CubicBezierEasing(0.22f, 1f, 0.3f, 1f)

/** Entrada escalonada: 14.dp hacia arriba + opacidad, 500 ms. Corre una sola vez. */
@Composable
fun Sube(retardo: Int = 0, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val reducido = animacionesReducidas()
    val p = remember { Animatable(if (reducido) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reducido) p.animateTo(1f, tween(500, retardo, EaseSube)) }
    Box(modifier.graphicsLayer { alpha = p.value; translationY = (1f - p.value) * 14.dp.toPx() }) { content() }
}

/** Cuenta de 0 al total en 900 ms (easeOutCubic) al entrar; después sigue al dato sin volver a animar. */
@Composable
fun rememberConteo(hasta: Long, ms: Int = 900): Long {
    val reducido = animacionesReducidas()
    val a = remember { Animatable(if (reducido) hasta.toFloat() else 0f) }
    var listo by remember { mutableStateOf(reducido) }
    LaunchedEffect(Unit) {
        if (!reducido) { a.animateTo(hasta.toFloat(), tween(ms, easing = EaseOutCubic)); listo = true }
    }
    return if (listo) hasta else a.value.toLong()
}

// ───────────────────────── Tipografía puntual ─────────────────────────

/** Encabezado de grupo y etiquetas pequeñas en versalitas. */
@Composable
fun Ceja(texto: String, color: Color = Palette.Ink2, modifier: Modifier = Modifier, size: Float = 11f) {
    Text(texto.uppercase(), modifier, color = color, style = TextStyle(fontFamily = Texto, fontWeight = FontWeight.SemiBold, fontSize = size.sp, letterSpacing = 0.14.em))
}

/** Monto grande con el "S/" al 44 % del tamaño y en gris. Cifras tabulares. */
@Composable
fun MontoGrande(cents: Long, estilo: TextStyle = MaterialTheme.typography.displayMedium, color: Color = Palette.Ink) =
    MontoTexto(Speech.money(cents).removePrefix("S/").trim(), estilo, color)

@Composable
fun MontoTexto(numero: String, estilo: TextStyle = MaterialTheme.typography.displayMedium, color: Color = Palette.Ink, modifier: Modifier = Modifier) {
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(fontSize = estilo.fontSize * 0.44f, color = Palette.Ink2, fontWeight = FontWeight.Bold, letterSpacing = (-0.01).em)) { append("S/") }
            append(" ")
            append(numero)
        },
        modifier, style = estilo, color = color, maxLines = 1,
    )
}

// ───────────────────────── Botones ─────────────────────────

enum class EstiloBoton { PRIMARIO, SOFT, LINEA, MAL, CLARO }

/** Botón en píldora de 60.dp (48.dp si es chico). Texto Figtree 16.5sp. */
@Composable
fun Boton(
    texto: String, onClick: () -> Unit, modifier: Modifier = Modifier, estilo: EstiloBoton = EstiloBoton.PRIMARIO,
    icono: Ico? = null, chico: Boolean = false, completo: Boolean = !chico, enabled: Boolean = true, alto: Dp? = null,
) {
    val (fondo, tinta, borde) = when (estilo) {
        EstiloBoton.PRIMARIO -> Triple(Palette.Ac, Palette.OnAc, null)
        EstiloBoton.SOFT -> Triple(Palette.Surf2, Palette.Ink, Palette.Line to 1.dp)
        EstiloBoton.LINEA -> Triple(Color.Transparent, Palette.Ink, Palette.Line to 1.5.dp)
        EstiloBoton.MAL -> Triple(Palette.BadSoft, Palette.Bad, Palette.Bad.copy(alpha = 0.3f) to 1.dp)
        EstiloBoton.CLARO -> Triple(Palette.Ink, Color(0xFF17150F), null)
    }
    var m = modifier
    if (completo) m = m.fillMaxWidth()
    m = m.height(alto ?: if (chico) 48.dp else 60.dp).alpha(if (enabled) 1f else 0.35f).clip(CircleShape).background(fondo)
    if (borde != null) m = m.border(borde.second, borde.first, CircleShape)
    Row(
        m.clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = if (chico) 24.dp else 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icono != null) Icono(icono, tint = tinta, tamano = if (chico) 19.dp else 21.dp, trazo = 2f)
        Text(
            texto, color = tinta, maxLines = 1,
            style = TextStyle(fontFamily = Texto, fontWeight = FontWeight.Bold, fontSize = if (chico) 14.5.sp else 16.5.sp),
        )
    }
}

/** Texto-botón en lila (“Ver los 11 de hoy”). */
@Composable
fun Txt(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier, centrado: Boolean = false, color: Color = Palette.Ac2) {
    Text(
        texto, color = color, textAlign = if (centrado) TextAlign.Center else TextAlign.Start,
        style = TextStyle(fontFamily = Texto, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp),
        modifier = modifier.then(if (centrado) Modifier.fillMaxWidth() else Modifier)
            .clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 4.dp, vertical = 12.dp),
    )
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
        CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides (if (activo) Palette.Ac2 else Palette.Ink)) {
            Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) { content() }
        }
    }
}

@Composable
fun BotonIcono(i: Ico, descripcion: String, onClick: () -> Unit, activo: Boolean = false) =
    BotonRedondo(onClick, descripcion, activo) { Icono(i) }

// ───────────────────────── Estructura ─────────────────────────

/** Cabecera de las pantallas interiores: atrás, título y un botón opcional a la derecha. */
@Composable
fun Nav(titulo: String, onBack: (() -> Unit)? = null, centrado: Boolean = false, derecha: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (onBack != null) BotonIcono(Ico.ATRAS, "Volver", onBack)
        if (centrado) {
            Text(
                titulo.uppercase(), Modifier.weight(1f), textAlign = TextAlign.Center, color = Palette.Ink2,
                style = TextStyle(fontFamily = Texto, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 0.1.em),
            )
            Spacer(Modifier.width(42.dp))
        } else {
            Text(
                titulo, Modifier.weight(1f).padding(start = if (onBack == null) 4.dp else 0.dp), color = Palette.Ink,
                style = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 19.sp, letterSpacing = (-0.02).em),
            )
            if (derecha != null) derecha() else Spacer(Modifier.width(42.dp))
        }
    }
}

/** Nombre anterior, usado por Diagnóstico. */
@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null, onSettings: (() -> Unit)? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    Nav(title, onBack, derecha = if (onSettings != null) ({ BotonIcono(Ico.AJUSTES, "Ajustes", onSettings) }) else null)
}

/** Cabecera del inicio: marca, lámpara de estado y ajustes. */
@Composable
fun Marca(lamp: Lamp, palabra: String) {
    Row(
        Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            buildAnnotatedString { append("Suena"); withStyle(SpanStyle(color = Palette.Ac)) { append("Pago") } },
            Modifier.weight(1f), color = Palette.Ink,
            style = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 23.sp, letterSpacing = (-0.03).em),
        )
        Lampara(lamp, palabra)
    }
}

/** Caja con borde de 1.dp y esquina de 28.dp que agrupa filas. */
@Composable
fun Caja(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().tarjeta(MaterialTheme.shapes.medium), content = content)
}

/** Grupo con su rótulo en versalitas, a 18.dp de los bordes. */
@Composable
fun Grupo(titulo: String? = null, arriba: Dp = 22.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(top = arriba)) {
        if (titulo != null) Ceja(titulo, Palette.Ink3, Modifier.padding(start = 4.dp, bottom = 10.dp))
        content()
    }
}

/** Fila de lista: ícono en cuadro, título con detalle, etiqueta y chevrón. */
@Composable
fun FilaAjuste(
    icono: Ico, titulo: String, detalle: String? = null, etiqueta: String? = null, chevron: Boolean = false,
    divisor: Boolean = false, onClick: (() -> Unit)? = null, derecha: (@Composable () -> Unit)? = null,
) {
    if (divisor) Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Line2))
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 17.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        Box(Modifier.size(42.dp).clip(MaterialTheme.shapes.extraSmall).background(Palette.Surf2), contentAlignment = Alignment.Center) {
            Icono(icono, tint = Palette.Ink2)
        }
        Column(Modifier.weight(1f)) {
            Text(titulo, color = Palette.Ink, style = TextStyle(fontFamily = Texto, fontSize = 15.5.sp, lineHeight = 21.sp))
            if (detalle != null) Text(detalle, color = Palette.Ink2, style = TextStyle(fontFamily = Texto, fontSize = 13.sp, lineHeight = 19.sp), modifier = Modifier.padding(top = 2.dp))
        }
        if (etiqueta != null) Text(etiqueta, color = Palette.Ink2, style = TextStyle(fontFamily = Texto, fontSize = 13.5.sp))
        derecha?.invoke()
        if (chevron) Icono(Ico.CHEV, tint = Palette.Ink3, tamano = 19.dp)
    }
}

/** Caja con borde de 1.dp y relleno, para formularios largos. */
@Composable
fun Section(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().tarjeta(MaterialTheme.shapes.medium).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), content = content,
    )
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
            Text(title, color = Palette.Ink, style = TextStyle(fontFamily = Texto, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp))
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Palette.Ink2)
        }
        if (action != null) Txt(action, onAction)
    }
}

@Composable
fun ToggleRow(title: String, detail: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = Palette.Ink)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = Palette.Ink2)
        }
        Spacer(Modifier.width(12.dp))
        AppSwitch(checked, onChange)
    }
}

/** Switch de 52 × 31.dp: pista gris apagado y morada encendido; pulgar de 25.dp. */
@Composable
fun AppSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val x by animateFloatAsState(if (checked) 21f else 0f, tween(200), label = "thumb")
    Box(
        Modifier.size(width = 52.dp, height = 31.dp).clip(CircleShape)
            .background(if (checked) Palette.Ac else Palette.Surf3)
            .then(if (checked) Modifier else Modifier.border(1.dp, Palette.Line, CircleShape))
            .clickable(role = Role.Switch) { onChange(!checked) }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.offset(x = x.dp).size(25.dp).clip(CircleShape).background(if (checked) Palette.OnAc else Palette.Ink3))
    }
}

/** Selector de tres opciones: píldora con la activa rellena de morado. */
@Composable
fun SelectorPildora(opciones: List<String>, seleccion: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(CircleShape).background(Palette.Surf2).border(1.dp, Palette.Line, CircleShape).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        opciones.forEachIndexed { i, texto ->
            val on = i == seleccion
            Box(
                Modifier.weight(1f).height(42.dp).clip(CircleShape)
                    .background(if (on) Palette.Ac else Color.Transparent)
                    .clickable(role = Role.RadioButton) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    texto, maxLines = 1, color = if (on) Palette.OnAc else Palette.Ink2,
                    style = TextStyle(fontFamily = Texto, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                )
            }
        }
    }
}

/** Rótulo pequeño sobre un control (“¿Qué nombre decir?”). */
@Composable
fun Lbl(texto: String, modifier: Modifier = Modifier) {
    Text(texto, modifier, color = Palette.Ink2, style = TextStyle(fontFamily = Texto, fontSize = 12.5.sp))
}

// ───────────────────────── Hoja inferior ─────────────────────────

/** Hoja desde abajo: panel Surf con esquinas de 36.dp, agarradera y fondo atenuado al 74 %. */
@Composable
fun Hoja(titulo: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val ventana = (LocalView.current.parent as? DialogWindowProvider)?.window
        LaunchedEffect(ventana) {
            ventana?.setGravity(Gravity.BOTTOM)
            ventana?.setDimAmount(0.74f)
            ventana?.setBackgroundDrawableResource(android.R.color.transparent)
        }
        val estado = remember { MutableTransitionState(false).apply { targetState = true } }
        AnimatedVisibility(estado, enter = slideInVertically(tween(340, easing = EaseSube)) { it } + fadeIn(tween(200))) {
            // En horizontal la hoja no se estira de lado a lado y, si no cabe, se desplaza.
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) { Column(
                Modifier.widthIn(max = 560.dp).fillMaxWidth().clip(RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)).background(Palette.Surf)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 30.dp),
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).width(40.dp).height(4.dp).clip(CircleShape).background(Palette.Line))
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        titulo, Modifier.weight(1f), color = Palette.Ink,
                        style = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 21.sp, letterSpacing = (-0.022).em),
                    )
                    BotonIcono(Ico.CERRAR, "Cerrar", onDismiss)
                }
                Spacer(Modifier.height(12.dp))
                content()
            } }
        }
    }
}

@Composable
fun HojaTexto(texto: String) {
    Text(texto, color = Palette.Ink2, style = TextStyle(fontFamily = Texto, fontSize = 14.5.sp, lineHeight = 23.sp), modifier = Modifier.padding(bottom = 18.dp))
}

// ───────────────────────── Vúmetro y lámpara ─────────────────────────

enum class VuEstado { REPOSO, HABLANDO, MUDO }

/** Alturas base (en % del alto) con forma de onda: no es una fila de puntos iguales. */
private val BASES = floatArrayOf(.20f, .34f, .26f, .46f, .30f, .42f, .24f, .36f, .22f, .32f)

/**
 * La firma visual. En reposo respira (hasta 1.45× su base, ciclo 2.4 s, desfase 90 ms por barra);
 * hablando salta entre 0.6× su base y la base + 54 % (0.6 s en reversa); mudo se queda quieto.
 */
@Composable
fun Vumetro(
    estado: VuEstado,
    modifier: Modifier = Modifier,
    barras: Int = 9,
    alto: Dp = 42.dp,
    ancho: Dp = 7.dp,
    espacio: Dp = 6.dp,
    alInicio: Boolean = false,
    colorMudo: Color = Palette.Ink3,
    factorMudo: Float = 0.6f,
) {
    val reducido = animacionesReducidas()
    val periodo = if (estado == VuEstado.HABLANDO) 1200 else 2400
    val t = rememberInfiniteTransition(label = "vu")
    val fase by t.animateFloat(0f, 1f, infiniteRepeatable(tween(periodo, easing = LinearEasing), RepeatMode.Restart), label = "fase")
    Row(
        modifier.fillMaxWidth().height(alto),
        horizontalArrangement = Arrangement.spacedBy(espacio, if (alInicio) Alignment.Start else Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(barras) { i ->
            val base = BASES[i % BASES.size]
            val p = ((fase - i * 0.09f / (periodo / 1000f)) % 1f + 1f) % 1f
            val onda = 0.5f - 0.5f * cos(2f * PI.toFloat() * p) // 0 → 1 → 0, suave
            val frac = when {
                estado == VuEstado.MUDO -> base * factorMudo
                reducido -> base
                estado == VuEstado.HABLANDO -> base * 0.6f + (base + 0.54f - base * 0.6f) * onda
                else -> base * (1f + 0.45f * onda)
            }.coerceIn(0.04f, 1f)
            Box(
                Modifier.width(ancho).height(alto * frac).clip(CircleShape)
                    .background(if (estado == VuEstado.MUDO) colorMudo else Palette.Ac),
            )
        }
    }
}

enum class Lamp { OK, WARN, BAD, OFF }

/** El piloto del aparato: un punto de color con halo y una palabra. Responde "¿está funcionando?". */
@Composable
fun Lampara(estado: Lamp, palabra: String, modifier: Modifier = Modifier, grande: Boolean = false) {
    val color = when (estado) { Lamp.OK -> Palette.Ok; Lamp.WARN -> Palette.Warn; Lamp.BAD -> Palette.Bad; Lamp.OFF -> Palette.Ink3 }
    val reducido = animacionesReducidas()
    val t = rememberInfiniteTransition(label = "lamp")
    val pulso by t.animateFloat(1f, 0.45f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "pulso")
    val late = if (estado == Lamp.OK && !reducido) pulso else 1f
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(17.dp).alpha(late), contentAlignment = Alignment.Center) {
            if (estado != Lamp.OFF) Box(Modifier.size(17.dp).clip(CircleShape).background(color.copy(alpha = 0.16f)))
            Box(Modifier.size(9.dp).clip(CircleShape).background(color))
        }
        Text(
            palabra, color = if (estado == Lamp.OK) Palette.Ok else Palette.Ink2,
            style = TextStyle(fontFamily = Texto, fontWeight = FontWeight.SemiBold, fontSize = if (grande) 14.sp else 12.5.sp),
        )
    }
}

// ───────────────────────── Héroe de estado ─────────────────────────

private data class Quad(val a: Color, val b: Color, val c: Color, val d: Color)

/**
 * Solo aparece cuando hay algo que atender. Degradado a 170° del tono al Surf (se apaga al 78 %),
 * medalla de 40.dp con el ícono, título, cuerpo (máx. 34 caracteres de ancho) y botones.
 */
@Composable
fun HeroEstado(
    title: String,
    body: String,
    tone: Tone,
    icono: Ico = when (tone) { Tone.OK, Tone.NEUTRAL -> Ico.PULSO; Tone.WARN -> Ico.ALERTA; Tone.BAD -> Ico.MUDO },
    conMargen: Boolean = true,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val (fondo, borde, medalla, fg) = when (tone) {
        Tone.OK, Tone.NEUTRAL -> Quad(Palette.AcSoft, Palette.AcLine, Palette.AcLine, Palette.Ac2)
        Tone.WARN -> Quad(Palette.WarnSoft, Palette.Warn.copy(alpha = 0.24f), Palette.WarnSoft, Palette.Warn)
        Tone.BAD -> Quad(Palette.BadSoft, Palette.Bad.copy(alpha = 0.26f), Palette.BadSoft, Palette.Bad)
    }
    val forma = MaterialTheme.shapes.large
    Sube(modifier = Modifier.fillMaxWidth().then(if (conMargen) Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp) else Modifier)) {
        Column(
            Modifier.fillMaxWidth().clip(forma).degradadoCss(170f, 0f to fondo, 0.78f to Palette.Surf).border(1.dp, borde, forma).padding(22.dp),
        ) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(medalla), contentAlignment = Alignment.Center) {
                Icono(icono, tint = fg, tamano = 22.dp)
            }
            Text(
                title, Modifier.padding(top = 14.dp, bottom = 7.dp), color = Palette.Ink,
                style = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 23.sp, lineHeight = 26.sp, letterSpacing = (-0.025).em),
            )
            Text(body, Modifier.padding(end = 28.dp), color = Palette.Ink2, style = TextStyle(fontFamily = Texto, fontSize = 14.sp, lineHeight = 21.7.sp))
            Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
        }
    }
}

/** Nombre anterior, conservado para no tocar cada pantalla. */
@Composable
fun StatusHero(title: String, body: String, tone: Tone, content: @Composable ColumnScope.() -> Unit = {}) =
    HeroEstado(title, body, tone, content = content)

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

// ───────────────────────── Panel del día ─────────────────────────

private fun porHora(items: List<HistoryEntry>): LongArray {
    val cal = Calendar.getInstance()
    val v = LongArray(12)
    items.forEach {
        cal.timeInMillis = it.ts
        val h = cal.get(Calendar.HOUR_OF_DAY)
        if (h in 8..19) v[h - 8] += it.amountCents
    }
    return v
}

/** Una barra por hora de atención (8 a 19): la forma del día. Crecen escalonadas al entrar. */
@Composable
private fun BarraPorHora(valores: LongArray, alto: Dp, radio: Dp, animar: Boolean) {
    val max = (valores.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val reducido = animacionesReducidas()
    Row(Modifier.fillMaxWidth().height(alto), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
        valores.forEachIndexed { k, c ->
            val s = remember { Animatable(if (!animar || reducido) 1f else 0.04f) }
            LaunchedEffect(Unit) { if (animar && !reducido) s.animateTo(1f, tween(700, k * 45, EaseSube)) }
            val frac = if (c == 0L) 0.08f else (c.toFloat() / max).coerceAtLeast(0.14f)
            Box(
                Modifier.weight(1f).height((alto * frac).coerceAtLeast(4.dp))
                    .graphicsLayer { scaleY = s.value; alpha = 0.2f + 0.8f * s.value; transformOrigin = TransformOrigin(0.5f, 1f) }
                    .clip(RoundedCornerShape(topStart = radio, topEnd = radio))
                    .background(if (c == 0L) Palette.Surf3 else Palette.Ac),
            )
        }
    }
}

/**
 * La cara del inicio (y del mostrador): lo primero y lo más grande es la plata de hoy.
 * Vúmetro, total contando hacia arriba, línea de estado, barra por hora y el último Yape.
 */
@Composable
fun PanelDelDia(items: List<HistoryEntry>, startOfDay: Long, vu: VuEstado, sub: String, compacto: Boolean = esBajita()) {
    val hoy = items.filter { it.ts >= startOfDay }
    val total = rememberConteo(hoy.sumOf { it.amountCents })
    val ultimo = hoy.maxByOrNull { it.ts }
    val forma = MaterialTheme.shapes.large
    Sube(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp)) {
        Column(
            Modifier.fillMaxWidth().clip(forma).degradadoCss(168f, 0f to Palette.AcSoft, 0.68f to Palette.Surf)
                .border(1.dp, Palette.AcLine, forma).padding(start = 22.dp, end = 22.dp, top = if (compacto) 14.dp else 26.dp, bottom = if (compacto) 16.dp else 22.dp),
        ) {
            Vumetro(vu, barras = 9, alto = if (compacto) 30.dp else 52.dp, ancho = 9.dp, espacio = 8.dp)
            Spacer(Modifier.height(if (compacto) 12.dp else 22.dp))
            Ceja("Total de hoy · ${hoy.size} ${if (hoy.size == 1) "Yape" else "Yapes"}", Palette.Ink2, size = 12f)
            MontoTexto(
                Speech.money(total).removePrefix("S/").trim(),
                MaterialTheme.typography.displayMedium.copy(fontSize = if (compacto) 56.sp else 72.sp, lineHeight = if (compacto) 56.sp else 72.sp),
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(sub, Modifier.padding(top = 10.dp), color = Palette.Ink2, style = TextStyle(fontFamily = Texto, fontSize = 14.5.sp))
            Spacer(Modifier.height(if (compacto) 14.dp else 20.dp))
            BarraPorHora(porHora(hoy), if (compacto) 22.dp else 34.dp, 4.dp, animar = true)
            // En horizontal el último Yape ya se ve en la lista de al lado: se omite para que las acciones queden a la vista.
            if (ultimo != null && !compacto) {
                Spacer(Modifier.height(22.dp))
                UltimoYape(
                    ultimo,
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(Color.White.copy(alpha = 0.05f))
                        .border(1.dp, Palette.Line, MaterialTheme.shapes.small).padding(horizontal = 16.dp, vertical = 14.dp),
                )
            }
        }
    }
}

/** “El último, 17:24 · Julia Cco · + 18.00”. */
@Composable
fun UltimoYape(e: HistoryEntry, modifier: Modifier = Modifier, avatar: Dp = 42.dp, montoSize: Float = 20f) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        Avatar(e.sender, e.hidden, avatar)
        Column(Modifier.weight(1f)) {
            Text("El último, ${hhmm(e.ts)}", color = Palette.Ink3, style = TextStyle(fontFamily = Texto, fontSize = 12.sp))
            Text(
                if (e.hidden) "Contenido oculto" else e.sender, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Palette.Ink,
                style = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 16.5.sp, letterSpacing = (-0.01).em),
            )
        }
        Text(
            if (e.hidden) "S/ ?" else "+ ${Speech.money(e.amountCents).removePrefix("S/").trim()}",
            color = Palette.Ok, style = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = montoSize.sp, fontFeatureSettings = "tnum"),
        )
    }
}

/** Las dos acciones grandes del inicio: Modo mostrador y Probar/Repetir. */
@Composable
fun Acciones(otro: String, iconoOtro: Ico, onMostrador: () -> Unit, onOtro: () -> Unit, otroActivo: Boolean = true) {
    val alto = if (esBajita()) 52.dp else 62.dp
    Sube(60, Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = if (esBajita()) 12.dp else 14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Boton("Modo mostrador", onMostrador, Modifier.weight(1f), icono = Ico.PANTALLA, completo = false, alto = alto)
            Boton(otro, onOtro, estilo = EstiloBoton.SOFT, icono = iconoOtro, chico = true, enabled = otroActivo, alto = alto)
        }
    }
}

// ───────────────────────── Total del día (historial) ─────────────────────────

/** Tarjeta del total de hoy, con una barra por hora de atención. */
@Composable
fun TotalDelDia(items: List<HistoryEntry>, startOfDay: Long) {
    val today = items.filter { it.ts >= startOfDay }
    val total = today.sumOf { it.amountCents }
    Column(
        Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 18.dp).tarjeta(MaterialTheme.shapes.large)
            .padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ceja("Total de hoy", Palette.Ink3, Modifier.weight(1f))
            Text("${today.size} ${if (today.size == 1) "Yape" else "Yapes"}", color = Palette.Ink2, style = TextStyle(fontFamily = Texto, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp))
        }
        Spacer(Modifier.height(10.dp))
        MontoGrande(total)
        Spacer(Modifier.height(16.dp))
        BarraPorHora(porHora(today), 28.dp, 3.dp, animar = false)
    }
}

// ───────────────────────── Lista de Yapes ─────────────────────────

private const val NUEVO_MS = 40_000L

fun esNuevo(e: HistoryEntry, ahora: Long = System.currentTimeMillis()) = ahora - e.ts in -60_000L..NUEVO_MS

@Composable
fun Avatar(texto: String, oculto: Boolean = false, tamano: Dp = 40.dp) {
    Box(Modifier.size(tamano).clip(CircleShape).background(Palette.Surf2), contentAlignment = Alignment.Center) {
        if (oculto) Icono(Ico.ESCUDO, tint = Palette.Ink2, tamano = 20.dp)
        else Text(
            texto.trim().take(1).uppercase().ifEmpty { "?" }, color = Palette.Ink2,
            style = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = if (tamano >= 42.dp) 16.sp else 14.sp),
        )
    }
}

/** Fila de un Yape: avatar con inicial, nombre, hora y monto en verde. Entra con un desliz de 10.dp. */
@Composable
fun FilaYape(e: HistoryEntry, meta: String, indice: Int = 0, trailing: @Composable () -> Unit = {}) {
    val nuevo = esNuevo(e)
    val forma = MaterialTheme.shapes.small
    val reducido = animacionesReducidas()
    val p = remember { Animatable(if (reducido) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reducido) p.animateTo(1f, tween(400, indice.coerceAtMost(8) * 40, EaseSube)) }
    Row(
        Modifier.fillMaxWidth().graphicsLayer { alpha = p.value; translationY = (1f - p.value) * 10.dp.toPx() }
            .clip(forma).background(Palette.Surf).then(if (nuevo) Modifier.degradadoCss(100f, 0f to Palette.AcSoft, 0.7f to Palette.Surf) else Modifier)
            .border(if (nuevo) 1.5.dp else 1.dp, if (nuevo) Palette.AcLine else Palette.Line, forma)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        Avatar(e.sender, e.hidden)
        Column(Modifier.weight(1f)) {
            Text(
                if (e.hidden) "Yape con contenido oculto" else e.sender, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Palette.Ink,
                style = TextStyle(fontFamily = Texto, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
            )
            Text(
                if (nuevo) "${hhmm(e.ts)} · recién llegado" else meta, color = if (nuevo) Palette.Ac2 else Palette.Ink2,
                style = TextStyle(fontFamily = Texto, fontSize = 12.5.sp),
            )
        }
        Text(
            if (e.hidden) "S/ ?" else "+ ${Speech.money(e.amountCents).removePrefix("S/").trim()}",
            color = if (e.hidden) Palette.Ink3 else Palette.Ok,
            style = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, letterSpacing = (-0.02).em, fontFeatureSettings = "tnum"),
        )
        trailing()
    }
}

@Composable
fun HistoryRow(e: HistoryEntry, meta: String) = FilaYape(e, meta)

@Composable
fun EmptyNote(text: String) {
    Text(text, color = Palette.Ink3, textAlign = TextAlign.Center, style = TextStyle(fontFamily = Texto, fontSize = 13.5.sp, lineHeight = 21.sp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 26.dp, horizontal = 20.dp))
}

// ───────────────────────── Barra inferior ─────────────────────────

/** Tres destinos y nada más: Hoy · Historial · Ajustes. El activo va en morado, sin indicador de fondo. */
@Composable
fun BarraInferior(actual: Route, onSelect: (Route) -> Unit) {
    val destinos = listOf(
        Triple(Route.HOME, "Hoy", Ico.PULSO),
        Triple(Route.HISTORY, "Historial", Ico.LISTA),
        Triple(Route.SETTINGS, "Ajustes", Ico.AJUSTES),
    )
    Row(
        Modifier.fillMaxWidth().background(Palette.Bg).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        destinos.forEach { (ruta, texto, icono) ->
            val on = ruta == actual
            Column(
                Modifier.weight(1f).height(58.dp).clickable(role = Role.Tab) { onSelect(ruta) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
            ) {
                Icono(icono, tint = if (on) Palette.Ac else Palette.Ink3, tamano = 23.dp)
                Text(texto, color = if (on) Palette.Ac else Palette.Ink3, style = TextStyle(fontFamily = Texto, fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp))
            }
        }
    }
}
