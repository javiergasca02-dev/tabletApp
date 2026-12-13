package com.tabletcontrol.movil

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabletcontrol.comun.horaTexto
import java.util.Calendar

@Composable
fun Seccion(titulo: String, icono: String, contenido: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("$icono  $titulo", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            contenido()
        }
    }
}

@Composable
fun Ayuda(texto: String) = Text(texto, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun FilaInterruptor(texto: String, valor: Boolean, ayuda: String = "", onCambio: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onCambio(!valor) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(texto, fontSize = 16.sp)
            if (ayuda.isNotBlank()) Ayuda(ayuda)
        }
        Switch(checked = valor, onCheckedChange = onCambio)
    }
}

/** Número con botones −/+ (saltos de [paso]; con paso grande también saltos de 10). */
@Composable
fun Paso(texto: String, valor: Int, rango: IntRange, paso: Int = 1, unidad: String = "", onCambio: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(texto, fontSize = 15.sp, modifier = Modifier.weight(1f))
        if (rango.last - rango.first > 30) OutlinedButton(onClick = { onCambio((valor - 10).coerceIn(rango)) }) { Text("−10") }
        OutlinedButton(onClick = { onCambio((valor - paso).coerceIn(rango)) }) { Text("−") }
        Text("$valor$unidad", fontSize = 17.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 8.dp))
        OutlinedButton(onClick = { onCambio((valor + paso).coerceIn(rango)) }) { Text("+") }
        if (rango.last - rango.first > 30) OutlinedButton(onClick = { onCambio((valor + 10).coerceIn(rango)) }) { Text("+10") }
    }
}

/** Botón con la hora "06:30" que abre el reloj de Android. */
@Composable
fun BotonHora(minuto: Int, onCambio: (Int) -> Unit) {
    val ctx = LocalContext.current
    FilledTonalButton(onClick = {
        TimePickerDialog(ctx, { _, h, m -> onCambio(h * 60 + m) }, minuto / 60, minuto % 60, true).show()
    }) { Text(horaTexto(minuto), fontSize = 17.sp) }
}

/** Elegir fecha y hora (ms). */
fun elegirFechaHora(ctx: android.content.Context, inicial: Long, onElegido: (Long) -> Unit) {
    val c = Calendar.getInstance().apply { timeInMillis = if (inicial > 0) inicial else System.currentTimeMillis() + 86_400_000L }
    DatePickerDialog(ctx, { _, y, mo, d ->
        TimePickerDialog(ctx, { _, h, mi ->
            val r = Calendar.getInstance().apply { set(y, mo, d, h, mi, 0); set(Calendar.MILLISECOND, 0) }
            onElegido(r.timeInMillis)
        }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show()
    }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
}

@Composable
fun FilaBotones(contenido: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), content = contenido)

@Composable
fun Hueco() = Spacer(Modifier.width(8.dp).height(8.dp))
