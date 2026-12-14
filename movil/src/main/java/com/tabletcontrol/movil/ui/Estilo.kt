package com.tabletcontrol.movil.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

// Componentes copiados de RopaTiempo (tarjetas, menús, − / +, reloj) y de finanzas_app (píldoras, gráfico)

// ---------- Tarjetas y filas ----------

/** Tarjeta blanca redondeada con título opcional (RopaTiempo). */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    icon: String? = null,
    action: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    val body: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            if (title != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (icon != null) { Text(icon, style = MaterialTheme.typography.titleLarge); Spacer(Modifier.width(8.dp)) }
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    action?.invoke()
                }
                Spacer(Modifier.height(8.dp))
            } else if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
            }
            content()
        }
    }
    if (onClick != null) Card(onClick = onClick, modifier = modifier.fillMaxWidth().padding(vertical = 6.dp), colors = colors, elevation = CardDefaults.cardElevation(1.dp), content = body)
    else Card(modifier = modifier.fillMaxWidth().padding(vertical = 6.dp), colors = colors, elevation = CardDefaults.cardElevation(1.dp), content = body)
}

/** Fila de menú con icono grande, título y explicación (RopaTiempo). */
@Composable
fun MenuCard(icon: String, title: String, subtitle: String, onClick: () -> Unit) {
    SectionCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) { Text(icon, style = MaterialTheme.typography.titleLarge) }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, subtitle: String? = null, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun RoundStep(symbol: String, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(44.dp)) {
        Text(symbol, style = MaterialTheme.typography.titleLarge)
    }
}

/** Valor con botones − y + redondos (RopaTiempo). */
@Composable
fun ValueStepper(
    title: String,
    value: Int,
    range: IntRange,
    step: Int = 1,
    format: (Int) -> String = { it.toString() },
    subtitle: String? = null,
    onChange: (Int) -> Unit
) {
    fun go(d: Int) { if (!range.isEmpty()) onChange((value + d).coerceIn(range.first, range.last)) }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RoundStep("−", value > range.first) { go(-step) }
        Text(format(value), modifier = Modifier.width(72.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        RoundStep("+", value < range.last) { go(step) }
    }
}

fun fmtHora(minutos: Int): String = "%02d:%02d".format(minutos / 60 % 24, minutos % 60)

/** Hora con − / + y reloj al tocarla (RopaTiempo). */
@Composable
fun TimeField(title: String, minutes: Int, subtitle: String? = null, step: Int = 15, trailing: (@Composable () -> Unit)? = null, onChange: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    fun go(d: Int) { onChange(((minutes + d) % 1440 + 1440) % 1440) }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 6.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RoundStep("−", true) { go(-step) }
        Surface(onClick = { open = true }, shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(fmtHora(minutes), modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        RoundStep("+", true) { go(step) }
        trailing?.invoke()
    }
    if (open) ClockDialog(title, minutes, { open = false }) { onChange(it); open = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClockDialog(title: String, minutes: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val state = rememberTimePickerState((minutes / 60) % 24, minutes % 60, true)
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp))
                TimePicker(state = state)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancelar") }
                    TextButton(onClick = { onPick(state.hour * 60 + state.minute) }) { Text("Aceptar") }
                }
            }
        }
    }
}

/** Cabecera de una pantalla de ajustes con flecha atrás (RopaTiempo). */
@Composable
fun ScreenHeader(title: String, onBack: () -> Unit, actionText: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onClick = onBack, modifier = Modifier.padding(horizontal = 8.dp)) { Text("←", style = MaterialTheme.typography.titleMedium) }
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (actionText != null) FilledTonalButton(onClick = onAction) { Text(actionText) }
    }
}

@Composable
fun Hint(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = color)

/** Etiqueta de apartado dentro de una tarjeta (finanzas_app). */
@Composable
fun Etiqueta(t: String) = Text(t, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))

/** Píldora de color (finanzas_app). */
@Composable
fun Pill(text: String, color: Color, bold: Boolean = false) {
    Text(
        text,
        color = color,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.background(color.copy(alpha = 0.14f), RoundedCornerShape(50)).padding(horizontal = 9.dp, vertical = 3.dp)
    )
}

/** Fila con punto de color delante. */
@Composable
fun FilaPunto(color: Color, texto: String, sub: String? = null, maxLines: Int = Int.MAX_VALUE) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 7.dp).size(8.dp).background(color, CircleShape))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(texto, style = MaterialTheme.typography.bodyMedium, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
            if (!sub.isNullOrBlank()) Hint(sub)
        }
    }
}

/** Botón grande de color, como el inicio de la app de VPO. */
@Composable
fun BotonGrande(icono: String, texto: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, color = color.copy(alpha = 0.16f), modifier = modifier.heightIn(min = 74.dp)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(icono, style = MaterialTheme.typography.titleLarge)
            Text(texto, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@Composable
fun IconoPrenda(icono: Int, color: Color, tam: Dp = 40.dp) {
    Image(painter = painterResource(icono), contentDescription = null, colorFilter = ColorFilter.tint(color), modifier = Modifier.size(tam))
}

/** Gráfico de línea con relleno suave (índices y fondos). */
@Composable
fun MiniGrafico(puntos: List<Double>, color: Color, modifier: Modifier = Modifier, base: Double? = null, relleno: Boolean = true) {
    if (puntos.size < 2) return
    val linea = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        val todos = puntos + listOfNotNull(base)
        val min = todos.min()
        val max = todos.max()
        val rango = (max - min).takeIf { it > 0 } ?: 1.0
        fun x(i: Int) = size.width * i / (puntos.size - 1)
        fun y(v: Double) = (size.height * (1 - (v - min) / rango)).toFloat()
        base?.let { drawLine(linea, Offset(0f, y(it)), Offset(size.width, y(it)), strokeWidth = 2f) }
        val p = Path()
        puntos.forEachIndexed { i, v -> if (i == 0) p.moveTo(x(i), y(v)) else p.lineTo(x(i), y(v)) }
        if (relleno) {
            val r = Path().apply { addPath(p); lineTo(x(puntos.size - 1), size.height); lineTo(0f, size.height); close() }
            drawPath(r, Brush.verticalGradient(listOf(color.copy(alpha = 0.30f), Color.Transparent)))
        }
        drawPath(p, color, style = Stroke(width = 4f, cap = StrokeCap.Round))
    }
}

fun colorCambio(pct: Double?): Color = when {
    pct == null -> Muted
    pct > 0.05 -> Up
    pct < -0.05 -> Down
    else -> Muted
}

fun signo(pct: Double?): String = if (pct == null) "—" else
    (if (pct >= 0) "+" else "−") + String.format(java.util.Locale.forLanguageTag("es"), "%.2f", kotlin.math.abs(pct)) + "\u00A0%"

fun haceMin(ms: Long, ahora: Long = System.currentTimeMillis()): String {
    if (ms <= 0L) return "nunca"
    val m = (ahora - ms) / 60_000L
    return when {
        m < 1 -> "ahora mismo"
        m < 60 -> "hace $m min"
        m < 48 * 60 -> "hace ${m / 60} h"
        else -> "hace ${m / 1440} días"
    }
}
