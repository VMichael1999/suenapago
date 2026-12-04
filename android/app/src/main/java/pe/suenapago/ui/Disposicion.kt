package pe.suenapago.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Diseño adaptativo. La app se pensó para un celular en vertical; en horizontal (o en una tablet)
 * sobra ancho y falta alto, así que:
 *  - la barra de abajo pasa a ser un riel a la izquierda (no gasta alto),
 *  - las pantallas se parten en dos paneles que se desplazan por separado,
 *  - lo grande (montos, vúmetro) se achica un poco cuando el alto es poco.
 */

/** Hay ancho para dos paneles: celular en horizontal o tablet. */
@Composable
fun esAncha(): Boolean = LocalConfiguration.current.screenWidthDp >= 600

/** El alto es poco (celular en horizontal): se compacta lo vertical. */
@Composable
fun esBajita(): Boolean = LocalConfiguration.current.screenHeightDp < 480

/**
 * Dos paneles lado a lado, cada uno con su propio desplazamiento. El de la izquierda manda
 * (lo principal); el de la derecha acompaña (listas, detalles).
 */
@Composable
fun DosPaneles(
    izquierda: @Composable ColumnScope.() -> Unit,
    derecha: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    pesoIzquierda: Float = 1f,
    pesoDerecha: Float = 1f,
) {
    Row(modifier.fillMaxSize()) {
        Column(Modifier.weight(pesoIzquierda).fillMaxHeight().verticalScroll(rememberScrollState())) {
            izquierda()
            Spacer(Modifier.height(24.dp))
        }
        Column(Modifier.weight(pesoDerecha).fillMaxHeight().verticalScroll(rememberScrollState())) {
            derecha()
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Contenido de una sola columna centrado y con ancho máximo: los renglones no se estiran de lado a lado. */
@Composable
fun Centrado(maximo: Dp = 640.dp, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = maximo).fillMaxWidth()) { content() }
    }
}

/** Riel de navegación a la izquierda: los mismos tres destinos que la barra inferior. */
@Composable
fun RielLateral(actual: Route, onSelect: (Route) -> Unit) {
    val destinos = listOf(
        Triple(Route.HOME, "Hoy", Ico.PULSO),
        Triple(Route.HISTORY, "Historial", Ico.LISTA),
        Triple(Route.SETTINGS, "Ajustes", Ico.AJUSTES),
    )
    Column(
        Modifier.fillMaxHeight().width(84.dp).background(Palette.Bg).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        destinos.forEach { (ruta, texto, icono) ->
            val on = ruta == actual
            Column(
                Modifier.width(72.dp).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Tab) { onSelect(ruta) }.padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    Modifier.size(width = 52.dp, height = 32.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (on) Palette.AcSoft else Palette.Bg),
                    contentAlignment = Alignment.Center,
                ) { Icono(icono, tint = if (on) Palette.Ac else Palette.Ink3, tamano = 22.dp) }
                Text(texto, color = if (on) Palette.Ac else Palette.Ink3, style = TextStyle(fontFamily = Texto, fontWeight = FontWeight.SemiBold, fontSize = 11.sp))
            }
        }
    }
}
