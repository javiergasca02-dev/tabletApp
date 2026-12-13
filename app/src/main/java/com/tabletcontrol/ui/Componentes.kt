package com.tabletcontrol.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.geometry.Offset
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

/** Colores del panel: fondo negro (LCD, de noche no deslumbra) y acentos suaves. */
object C {
    val fondo = Color(0xFF000000)
    val tarjeta = Color(0xFF141414)
    val tarjeta2 = Color(0xFF1E1E1E)
    val texto = Color(0xFFF2F2F2)
    val suave = Color(0xFF9E9E9E)
    val tenue = Color(0xFF616161)
    val azul = Color(0xFF64B5F6)
    val verde = Color(0xFF66BB6A)
    val rojo = Color(0xFFEF5350)
    val naranja = Color(0xFFFFA726)
    val amarillo = Color(0xFFFFEE58)
    val violeta = Color(0xFFB39DDB)
}

@Composable
fun Tarjeta(
    titulo: String,
    modifier: Modifier = Modifier,
    icono: String = "",
    derecha: String = "",
    colorDerecha: Color = C.tenue,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(C.tarjeta, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icono.isNotEmpty()) { Text(icono, fontSize = 17.sp); Spacer(Modifier.width(6.dp)) }
            Text(titulo.uppercase(), fontSize = 13.sp, color = C.suave, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
            if (derecha.isNotEmpty()) Text(derecha, fontSize = 12.sp, color = colorDerecha)
        }
        Spacer(Modifier.height(8.dp))
        contenido()
    }
}

@Composable
fun Linea(
    texto: String,
    tam: TextUnit = 16.sp,
    color: Color = C.texto,
    peso: FontWeight = FontWeight.Normal,
    maxLineas: Int = 2,
    modifier: Modifier = Modifier
) {
    Text(texto, fontSize = tam, color = color, fontWeight = peso, maxLines = maxLineas, overflow = TextOverflow.Ellipsis, modifier = modifier)
}

@Composable
fun Punto(color: Color, tam: Dp = 10.dp) {
    Box(Modifier.size(tam).background(color, CircleShape))
}

/** Fila con un punto de color y un texto. */
@Composable
fun FilaPunto(color: Color, texto: String, tam: TextUnit = 15.sp, textoColor: Color = C.texto, maxLineas: Int = 2) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
        Punto(color, 8.dp)
        Spacer(Modifier.width(8.dp))
        Linea(texto, tam, textoColor, maxLineas = maxLineas)
    }
}

/** Icono de prenda (los dibujos blancos de RopaTiempo, teñidos). */
@Composable
fun IconoPrenda(icono: Int, color: Color, tam: Dp = 52.dp) {
    Image(
        painter = painterResource(icono),
        contentDescription = null,
        colorFilter = ColorFilter.tint(color),
        modifier = Modifier.size(tam)
    )
}

/** Minigráfico de línea (índices de bolsa, precio de la luz...). */
@Composable
fun MiniGrafico(puntos: List<Double>, color: Color, modifier: Modifier = Modifier, base: Double? = null) {
    if (puntos.size < 2) return
    Canvas(modifier) {
        val min = (puntos + listOfNotNull(base)).minOrNull()!!
        val max = (puntos + listOfNotNull(base)).maxOrNull()!!
        val rango = (max - min).takeIf { it > 0 } ?: 1.0
        fun x(i: Int) = size.width * i / (puntos.size - 1)
        fun y(v: Double) = (size.height * (1 - (v - min) / rango)).toFloat()
        base?.let {
            drawLine(Color(0x33FFFFFF), Offset(0f, y(it)), Offset(size.width, y(it)), strokeWidth = 1f)
        }
        val p = Path()
        puntos.forEachIndexed { i, v -> if (i == 0) p.moveTo(x(i), y(v)) else p.lineTo(x(i), y(v)) }
        drawPath(p, color, style = Stroke(width = 2.5f, cap = StrokeCap.Round))
    }
}

/** Barra de progreso sencilla. */
@Composable
fun Barra(fraccion: Float, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.height(6.dp).background(C.tarjeta2, RoundedCornerShape(3.dp))) {
        Box(Modifier.fillMaxWidth(fraccion.coerceIn(0f, 1f)).height(6.dp).background(color, RoundedCornerShape(3.dp)))
    }
}

@Composable
fun Separador() = Spacer(Modifier.height(6.dp))

@Composable
fun Fila(modifier: Modifier = Modifier, contenido: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically, content = contenido)

/** "Actualizado hace 5 min" o el error. */
fun pie(s: com.tabletcontrol.datos.Seccion<*>, ahora: Long = System.currentTimeMillis()): String = when {
    s.hora == 0L -> "cargando…"
    s.error != null && s.valor == null -> "sin datos"
    s.error != null -> "datos de hace ${s.edadMin(ahora)} min"
    s.edadMin(ahora) < 1 -> "ahora"
    s.edadMin(ahora) < 60 -> "hace ${s.edadMin(ahora)} min"
    else -> "hace ${s.edadMin(ahora) / 60} h"
}

fun colorCambio(pct: Double): Color = when {
    pct > 0.05 -> C.verde
    pct < -0.05 -> C.rojo
    else -> C.suave
}

fun signo(pct: Double): String = (if (pct >= 0) "+" else "−") + String.format(java.util.Locale.forLanguageTag("es"), "%.2f", kotlin.math.abs(pct)) + " %"
