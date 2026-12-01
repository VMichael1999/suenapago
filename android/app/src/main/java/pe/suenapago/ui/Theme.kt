package pe.suenapago.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object Palette {
    val Teal = Color(0xFF0F5C57)
    val TealLight = Color(0xFF5FC0B6)
    val Amber = Color(0xFFE08A1E)
    val AmberLight = Color(0xFFF2A23C)
    val Ok = Color(0xFF1F8A4C)
    val OkDark = Color(0xFF4CC27E)
    val Warn = Color(0xFFB26A00)
    val WarnDark = Color(0xFFF0A43A)
    val Bad = Color(0xFFB3362C)
    val BadDark = Color(0xFFEF6B5F)
}

private val Light = lightColorScheme(
    primary = Palette.Teal, onPrimary = Color.White,
    secondary = Palette.Amber, onSecondary = Color(0xFF1D1100),
    background = Color(0xFFF3F5F4), onBackground = Color(0xFF132A2A),
    surface = Color.White, onSurface = Color(0xFF132A2A),
    surfaceVariant = Color(0xFFE4EBE9), onSurfaceVariant = Color(0xFF5B6F6D),
    outline = Color(0xFFD7DFDD),
    primaryContainer = Color(0xFFDCEBE8), onPrimaryContainer = Palette.Teal,
    secondaryContainer = Color(0xFFDCE5E3), onSecondaryContainer = Color(0xFF132A2A),
    surfaceContainerHighest = Color(0xFFDCE5E3),
    error = Palette.Bad,
)

private val Dark = darkColorScheme(
    primary = Palette.TealLight, onPrimary = Color(0xFF00201E),
    secondary = Palette.AmberLight, onSecondary = Color(0xFF2A1700),
    background = Color(0xFF0D1716), onBackground = Color(0xFFE4EEEC),
    surface = Color(0xFF142221), onSurface = Color(0xFFE4EEEC),
    surfaceVariant = Color(0xFF1C2F2E), onSurfaceVariant = Color(0xFF93A8A5),
    outline = Color(0xFF263937),
    primaryContainer = Color(0xFF183533), onPrimaryContainer = Palette.TealLight,
    secondaryContainer = Color(0xFF263937), onSecondaryContainer = Color(0xFFE4EEEC),
    surfaceContainerHighest = Color(0xFF263937),
    error = Palette.BadDark,
)

@Composable
fun okColor() = if (isSystemInDarkTheme()) Palette.OkDark else Palette.Ok
@Composable
fun warnColor() = if (isSystemInDarkTheme()) Palette.WarnDark else Palette.Warn
@Composable
fun badColor() = if (isSystemInDarkTheme()) Palette.BadDark else Palette.Bad

private val Display = FontFamily.SansSerif
val Mono = FontFamily.Monospace

private val AppTypography = Typography(
    displaySmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 40.sp, lineHeight = 44.sp, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, lineHeight = 30.sp),
    titleMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.6.sp),
)

@Composable
fun SuenaPagoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = AppTypography,
        content = content,
    )
}
