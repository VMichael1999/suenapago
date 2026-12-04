package pe.suenapago.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Íconos de trazo del diseño (los mismos símbolos SVG del prototipo, viewBox 24, sin relleno,
 * puntas redondas). Se dibujan con el color de texto actual o el que se pida.
 */
enum class Ico(vararg val trazos: String) {
    ATRAS("M15 19l-7-7 7-7"),
    CHEV("M9 18l6-6-6-6"),
    LINTERNA("M8 2.5h8l-1.5 5h-5L8 2.5z", "M9.5 7.5h5v11.5a2.5 2.5 0 0 1-5 0V7.5z", "M12 11.5v2.5"),
    TECLADO("M4 6h16a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1z", "M7 10h.01M11 10h.01M15 10h.01M7 14h10"),
    CERRAR("M18 6L6 18M6 6l12 12"),
    CHECK("M20 6L9 17l-5-5"),
    BOCINA("M4 9v6h4l5 4V5L8 9H4z", "M16.5 8.5a5 5 0 0 1 0 7", "M19.5 5.5a9 9 0 0 1 0 13"),
    MUDO("M4 9v6h4l5 4V5L8 9H4z", "M17 10l4 4M21 10l-4 4"),
    CELULAR("M9 2h6a3 3 0 0 1 3 3v14a3 3 0 0 1-3 3H9a3 3 0 0 1-3-3V5a3 3 0 0 1 3-3z", "M11 18.5h2"),
    CAMPANA("M18 8a6 6 0 1 0-12 0c0 5-2 6-2 6h16s-2-1-2-6", "M13.7 19a2 2 0 0 1-3.4 0"),
    CAMARA(
        "M3 8a2 2 0 0 1 2-2h2l1.4-2h7.2L17 6h2a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8z",
        "M12 9.1a3.4 3.4 0 1 0 0 6.8 3.4 3.4 0 1 0 0-6.8z",
    ),
    AJUSTES(
        "M12 9a3 3 0 1 0 0 6 3 3 0 1 0 0-6z",
        "M19.4 14a1.6 1.6 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.6 1.6 0 0 0-2.7 1.1v.3a2 2 0 1 1-4 0v-.2a1.6 1.6 0 0 0-2.8-1.1l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.6 1.6 0 0 0-1.1-2.7H3.3a2 2 0 1 1 0-4h.2a1.6 1.6 0 0 0 1.1-2.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.6 1.6 0 0 0 2.7-1.1V3.3a2 2 0 1 1 4 0v.2a1.6 1.6 0 0 0 2.8 1.1l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.6 1.6 0 0 0 1.1 2.7h.3a2 2 0 1 1 0 4h-.2a1.6 1.6 0 0 0-1.5 1z",
    ),
    LISTA("M8 6h13M8 12h13M8 18h13M3.5 6h.01M3.5 12h.01M3.5 18h.01"),
    PULSO("M2 12h3.5l2.5-7 4 14 2.5-7H22"),
    WIFI("M2.5 8.5a15 15 0 0 1 19 0M5.5 12a10.5 10.5 0 0 1 13 0M8.5 15.5a6 6 0 0 1 7 0", "M12 19h.01"),
    SINWIFI("M5.5 12a10.5 10.5 0 0 1 8.5-3M8.5 15.5a6 6 0 0 1 4-1.4", "M12 19h.01", "M3 3l18 18"),
    BATERIA(
        "M4.6 7h11.8A2.6 2.6 0 0 1 19 9.6v4.8a2.6 2.6 0 0 1-2.6 2.6H4.6A2.6 2.6 0 0 1 2 14.4V9.6A2.6 2.6 0 0 1 4.6 7z",
        "M22 10.5v3", "M11.5 9.5L9 12.8h3l-2 2.7",
    ),
    ESCUDO("M12 2.8l7 2.8v5.6c0 4.4-2.9 8.2-7 9.4-4.1-1.2-7-5-7-9.4V5.6l7-2.8z"),
    COPIAR(
        "M11.5 9h7a2.5 2.5 0 0 1 2.5 2.5v7a2.5 2.5 0 0 1-2.5 2.5h-7A2.5 2.5 0 0 1 9 18.5v-7A2.5 2.5 0 0 1 11.5 9z",
        "M5.5 15H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h8a2 2 0 0 1 2 2v.5",
    ),
    BASURA(
        "M3.5 6h17M8.5 6V4.5a1.5 1.5 0 0 1 1.5-1.5h4a1.5 1.5 0 0 1 1.5 1.5V6M18.5 6l-.8 13a2 2 0 0 1-2 1.9H8.3a2 2 0 0 1-2-1.9L5.5 6",
    ),
    PLAY("M7 4.5l12 7.5-12 7.5V4.5z"),
    REPETIR(
        "M3.5 12a8.5 8.5 0 0 1 14.6-5.9L21 9", "M21 4v5h-5",
        "M20.5 12a8.5 8.5 0 0 1-14.6 5.9L3 15", "M3 20v-5h5",
    ),
    ALERTA("M12 3.5L22 20H2L12 3.5z", "M12 10v4M12 17h.01"),
    AYUDA("M12 3a9 9 0 1 0 0 18 9 9 0 1 0 0-18z", "M9.6 9.3a2.5 2.5 0 1 1 3.3 2.4c-.6.2-.9.8-.9 1.4v.4", "M12 17h.01"),
    SOL("M15.5 6.5a5 5 0 0 0-7 1.2c-1.4 2 .2 3.6 2.4 4.3 2.2.7 3.8 2.3 2.4 4.3a5 5 0 0 1-7 1.2", "M12 3v3M12 18v3"),
    RELOJ("M12 3a9 9 0 1 0 0 18 9 9 0 1 0 0-18z", "M12 7v5.3l3.4 2"),
    USUARIO("M12 4.7a3.8 3.8 0 1 0 0 7.6 3.8 3.8 0 1 0 0-7.6z", "M4.5 20.5a7.5 7.5 0 0 1 15 0"),
    VOZ(
        "M12 2.5a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0v-5a3 3 0 0 1 3-3z",
        "M5.5 11.5a6.5 6.5 0 0 0 13 0", "M12 18v3.5",
    ),
    PANTALLA(
        "M5 4h14a2.5 2.5 0 0 1 2.5 2.5v8A2.5 2.5 0 0 1 19 17H5a2.5 2.5 0 0 1-2.5-2.5v-8A2.5 2.5 0 0 1 5 4z",
        "M8 21h8",
    ),
    ENLACE(
        "M10.5 13.5a4 4 0 0 0 5.7 0l2.8-2.8a4 4 0 0 0-5.7-5.7l-1.6 1.6",
        "M13.5 10.5a4 4 0 0 0-5.7 0L5 13.3a4 4 0 0 0 5.7 5.7l1.6-1.6",
    ),
}

/** Dibuja un [Ico]. [trazo] es el grosor en unidades del viewBox (1.7 en el diseño; 2 dentro de botones). */
@Composable
fun Icono(i: Ico, modifier: Modifier = Modifier, tint: Color = androidx.compose.material3.LocalContentColor.current, tamano: Dp = 22.dp, trazo: Float = 1.7f) {
    val vector = remember(i, trazo) {
        ImageVector.Builder(i.name, 24.dp, 24.dp, 24f, 24f).apply {
            i.trazos.forEach { d ->
                addPath(
                    pathData = PathParser().parsePathString(d).toNodes(),
                    stroke = SolidColor(Color.Black), strokeLineWidth = trazo,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()
    }
    Icon(vector, contentDescription = null, tint = tint, modifier = modifier.size(tamano))
}
