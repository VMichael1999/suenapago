package pe.suenapago.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import pe.suenapago.R

/**
 * Carbón con tinte violeta y un solo color de marca (morado).
 * Regla: morado = la app está viva · verde = entró plata (solo montos) · ámbar/rojo = avisos y errores.
 */
object Palette {
    val Bg = Color(0xFF110F14)
    val Surf = Color(0xFF1A171F)
    val Surf2 = Color(0xFF231F2A)
    val Surf3 = Color(0xFF2E2936)
    val Line = Color(0xFF2B2633)
    val Line2 = Color(0xFF211C28)
    val Ink = Color(0xFFF2EFF6)
    val Ink2 = Color(0xFFA39CAF)
    val Ink3 = Color(0xFF6B6478)
    val Ac = Color(0xFFA24BE0)
    val Ac2 = Color(0xFFC78CF2)
    val AcSoft = Color(0xFF2A1038)
    val AcLine = Color(0xFF4E2070)
    val Ok = Color(0xFF5FCF86)
    val OkSoft = Color(0xFF13301F)
    val Warn = Color(0xFFF2B33D)
    val WarnSoft = Color(0xFF332508)
    val Bad = Color(0xFFF0624D)
    val BadSoft = Color(0xFF35150F)
    val OnAc = Color(0xFF190628)
}

// Siempre oscuro: ya no se consulta el tema del sistema.
private val Esquema = darkColorScheme(
    primary = Palette.Ac, onPrimary = Palette.OnAc,
    secondary = Palette.Ac2, onSecondary = Palette.OnAc,
    background = Palette.Bg, onBackground = Palette.Ink,
    surface = Palette.Surf, onSurface = Palette.Ink,
    surfaceVariant = Palette.Surf2, onSurfaceVariant = Palette.Ink2,
    outline = Palette.Line,
    primaryContainer = Palette.AcSoft, onPrimaryContainer = Palette.Ac2,
    secondaryContainer = Palette.Surf3, onSecondaryContainer = Palette.Ink,
    surfaceContainerHighest = Palette.Surf3,
    error = Palette.Bad,
)

@Composable fun okColor() = Palette.Ok
@Composable fun warnColor() = Palette.Warn
@Composable fun badColor() = Palette.Bad

// Fuentes incluidas en res/font: estos celulares viven con poca señal, no se descargan.
val Display = FontFamily(
    Font(R.font.bricolage_grotesque_bold, FontWeight.Bold),
    Font(R.font.bricolage_grotesque_extrabold, FontWeight.ExtraBold),
)
val Texto = FontFamily(
    Font(R.font.figtree_regular, FontWeight.Normal),
    Font(R.font.figtree_medium, FontWeight.Medium),
    Font(R.font.figtree_semibold, FontWeight.SemiBold),
)

/** Solo para texto técnico (Diagnóstico). Los montos y el resto de la app ya no usan monoespaciado. */
val Mono = FontFamily.Monospace

private const val TNUM = "tnum"

private val AppTypography = Typography(
    displayLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 96.sp, lineHeight = 96.sp, letterSpacing = (-0.045).em, fontFeatureSettings = TNUM),
    displayMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 64.sp, lineHeight = 66.sp, letterSpacing = (-0.045).em, fontFeatureSettings = TNUM),
    displaySmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 34.sp, letterSpacing = (-0.03).em),
    headlineSmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, lineHeight = 28.sp, letterSpacing = (-0.028).em),
    titleMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = (-0.01).em),
    bodyLarge = TextStyle(fontFamily = Texto, fontWeight = FontWeight.Normal, fontSize = 15.5.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = Texto, fontWeight = FontWeight.Normal, fontSize = 14.5.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = Texto, fontWeight = FontWeight.Normal, fontSize = 12.5.sp, lineHeight = 17.sp),
    labelMedium = TextStyle(fontFamily = Texto, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.14.em),
    labelLarge = TextStyle(fontFamily = Texto, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp),
    labelSmall = TextStyle(fontFamily = Texto, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.1.em),
)

/** Nada con esquina viva. */
val Formas = Shapes(
    extraSmall = RoundedCornerShape(14.dp),
    small = RoundedCornerShape(20.dp),
    medium = RoundedCornerShape(28.dp),
    large = RoundedCornerShape(36.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun SuenaPagoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Esquema,
        typography = AppTypography,
        shapes = Formas,
        content = content,
    )
}
