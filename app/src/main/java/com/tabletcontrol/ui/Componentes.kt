package com.tabletcontrol.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Colores del panel: fondo casi negro (LCD, de noche no deslumbra), tarjetas algo más claras y
 * un color por sección para encontrar las cosas de un vistazo.
 */
object C {
    val fondo = Color(0xFF0B0D10)
    val tarjeta = Color(0xFF161A20)
    val tarjeta2 = Color(0xFF1F252D)
    val borde = Color(0x1FFFFFFF)
    val texto = Color(0xFFF3F4F6)
    val suave = Color(0xFFA7B0BA)
    val tenue = Color(0xFF6B7480)
    val azul = Color(0xFF64B5F6)
    val verde = Color(0xFF66BB6A)
    val rojo = Color(0xFFEF5350)
    val naranja = Color(0xFFFFA726)
    val amarillo = Color(0xFFFFE082)
    val violeta = Color(0xFFB39DDB)
    val turquesa = Color(0xFF4DD0E1)

    // Acento de cada sección
    val ropa = Color(0xFF4FC3F7)
    val salida = Color(0xFFFFB74D)
    val agenda = Color(0xFFB39DDB)
    val cosas = Color(0xFFFFE082)
    val dinero = Color(0xFF81C784)
    val aire = Color(0xFF80CBC4)
}

/** Tamaños de letra (pensados para leerse a un par de metros, sin desplazarse). */
object T {
    val titulo = 12.sp
    val normal = 14.sp
    val pequeno = 12.sp
    val mini = 11.sp
    val destacado = 17.sp
    val grande = 24.sp
}

/**
 * Tarjeta de una sección. Su contenido se recorta si no cabe (la pantalla nunca se desplaza),
 * así que cada tarjeta enseña solo lo más importante.
 */
@Composable
fun Tarjeta(
    titulo: String,
    icono: String,
    acento: Color,
    modifier: Modifier = Modifier,
    derecha: String = "",
    colorDerecha: Color = C.tenue,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(C.tarjeta, RoundedCornerShape(16.dp))
            .border(1.dp, C.borde, RoundedCornerShape(16.dp))
            .clipToBounds()
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(22.dp).background(acento.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
                Text(icono, fontSize = 12.sp)
            }
            Spacer(Modifier.width(7.dp))
            Text(titulo.uppercase(), fontSize = T.titulo, color = acento, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, modifier = Modifier.weight(1f), maxLines = 1)
            if (derecha.isNotEmpty()) Text(derecha, fontSize = T.mini, color = colorDerecha, maxLines = 1)
        }
        Spacer(Modifier.height(6.dp))
        contenido()
    }
}

@Composable
fun Linea(
    texto: String,
    tam: TextUnit = T.normal,
    color: Color = C.texto,
    peso: FontWeight = FontWeight.Normal,
    maxLineas: Int = 1,
    modifier: Modifier = Modifier
) {
    Text(texto, fontSize = tam, color = color, fontWeight = peso, maxLines = maxLineas, overflow = TextOverflow.Ellipsis, modifier = modifier, lineHeight = tam * 1.2f)
}

@Composable
fun Punto(color: Color, tam: Dp = 8.dp) {
    Box(Modifier.size(tam).background(color, CircleShape))
}

/** Fila con un punto de color y un texto. */
@Composable
fun FilaPunto(color: Color, texto: String, tam: TextUnit = T.normal, textoColor: Color = C.texto, maxLineas: Int = 1) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 1.5.dp)) {
        Punto(color, 7.dp)
        Spacer(Modifier.width(7.dp))
        Linea(texto, tam, textoColor, maxLineas = maxLineas)
    }
}

/** Icono de prenda (los dibujos de RopaTiempo, teñidos). */
@Composable
fun IconoPrenda(icono: Int, color: Color, tam: Dp = 44.dp) {
    Image(
        painter = painterResource(icono),
        contentDescription = null,
        colorFilter = ColorFilter.tint(color),
        modifier = Modifier.size(tam)
    )
}

/** Gráfico de línea con relleno suave (índices, fondos, precio de la luz). */
@Composable
fun MiniGrafico(puntos: List<Double>, color: Color, modifier: Modifier = Modifier, base: Double? = null, relleno: Boolean = false) {
    if (puntos.size < 2) return
    Canvas(modifier) {
        val todos = puntos + listOfNotNull(base)
        val min = todos.minOrNull()!!
        val max = todos.maxOrNull()!!
        val rango = (max - min).takeIf { it > 0 } ?: 1.0
        fun x(i: Int) = size.width * i / (puntos.size - 1)
        fun y(v: Double) = (size.height * (1 - (v - min) / rango)).toFloat()
        base?.let {
            drawLine(Color(0x40FFFFFF), Offset(0f, y(it)), Offset(size.width, y(it)), strokeWidth = 1f)
        }
        val p = Path()
        puntos.forEachIndexed { i, v -> if (i == 0) p.moveTo(x(i), y(v)) else p.lineTo(x(i), y(v)) }
        if (relleno) {
            val r = Path().apply {
                addPath(p)
                lineTo(x(puntos.size - 1), size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(r, Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), Color.Transparent)))
        }
        drawPath(p, color, style = Stroke(width = 2.5f, cap = StrokeCap.Round))
    }
}

@Composable
fun Separador(alto: Dp = 5.dp) = Spacer(Modifier.height(alto))

/** Cajita destacada dentro de una tarjeta. */
@Composable
fun Caja(modifier: Modifier = Modifier, color: Color = C.tarjeta2, contenido: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().background(color, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 7.dp), content = contenido)
}

/** "hace 5 min" o el error. */
fun pie(s: com.tabletcontrol.datos.Seccion<*>, ahora: Long = System.currentTimeMillis()): String = when {
    s.hora == 0L -> "cargando…"
    s.error != null && s.valor == null -> "sin datos"
    s.edadMin(ahora) < 1 -> "ahora"
    s.edadMin(ahora) < 60 -> "hace ${s.edadMin(ahora)} min"
    else -> "hace ${s.edadMin(ahora) / 60} h"
}

fun colorCambio(pct: Double?): Color = when {
    pct == null -> C.suave
    pct > 0.05 -> C.verde
    pct < -0.05 -> C.rojo
    else -> C.suave
}

fun signo(pct: Double?): String = if (pct == null) "—" else
    (if (pct >= 0) "+" else "−") + String.format(java.util.Locale.forLanguageTag("es"), "%.2f", kotlin.math.abs(pct)) + " %"

/** Fondo de toda la pantalla: degradado muy suave. */
val fondoPantalla = Brush.verticalGradient(listOf(Color(0xFF0E1218), Color(0xFF090B0E)))

@Composable
fun Relleno(modifier: Modifier = Modifier) = Box(modifier.fillMaxSize())
