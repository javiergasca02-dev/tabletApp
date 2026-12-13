package com.tabletcontrol.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

/** Datos que la actividad pasa al panel. */
data class EstadoPanel(
    val bateria: Int = -1,
    val cargando: Boolean = false,
    val siguienteDespertar: Long = 0L,
    val despiertoHasta: Long = 0L
)

/** Acciones del menú de pruebas (pulsación larga sobre el reloj). */
data class AccionesPanel(
    val probarDespertar: () -> Unit,
    val mantenerEncendida: (Int) -> Unit,
    val apagarYa: () -> Unit,
    val abrirAjustes: () -> Unit,
    val elegirInicio: () -> Unit
)

private val ES = Locale.forLanguageTag("es-ES")
private val GrisTarjeta = Color(0xFF161616)
private val TextoSuave = Color(0xFF9E9E9E)
private val Acento = Color(0xFF64B5F6)
private val Aviso = Color(0xFFFFB74D)

@Composable
fun PanelScreen(estado: EstadoPanel, acciones: AccionesPanel) {
    // Reloj: se refresca al cambiar de minuto (no cada segundo, para ahorrar)
    var ahora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            ahora = System.currentTimeMillis()
            delay(60_000L - ahora % 60_000L + 200L)
        }
    }

    // Anti-marcas: todo el contenido se desplaza unos píxeles cada 3 minutos
    var desplazamiento by remember { mutableStateOf(0 to 0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(180_000L)
            desplazamiento = Random.nextInt(-8, 9) to Random.nextInt(-8, 9)
        }
    }

    var menuAbierto by remember { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .offset(desplazamiento.first.dp, desplazamiento.second.dp)
                .padding(28.dp)
        ) {
            Cabecera(ahora, estado, onPulsacionLarga = { menuAbierto = true })
            Spacer(Modifier.height(20.dp))

            FilaTarjetas(Modifier.weight(1f)) {
                Tarjeta("Tiempo y ropa", "Fase 3 · temperatura, lluvia y qué ponerte", Modifier.weight(1f))
                Tarjeta("Salida y tráfico", "Fase 3 · \"sal a las…\" e incidencias", Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            FilaTarjetas(Modifier.weight(1f)) {
                Tarjeta("Agenda", "Fase 4 · calendario y exámenes", Modifier.weight(1f))
                Tarjeta("Mercados", "Fase 4 · resumen de la noche", Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            FilaTarjetas(Modifier.weight(1f)) {
                Tarjeta("Aire y polen", "Fase 4 · contaminación y restricciones", Modifier.weight(1f))
                Tarjeta("Avisos", "Fase 4 · VPO, cumpleaños, recordatorios", Modifier.weight(1f))
            }
        }

        if (menuAbierto) {
            MenuPruebas(acciones, onCerrar = { menuAbierto = false })
        }
    }
}

@Composable
private fun Cabecera(ahora: Long, estado: EstadoPanel, onPulsacionLarga: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .pointerInput(Unit) { detectTapGestures(onLongPress = { onPulsacionLarga() }) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = formato("HH:mm", ahora),
                fontSize = 96.sp,
                fontWeight = FontWeight.Light,
                color = Color.White
            )
            Text(
                text = formato("EEEE d 'de' MMMM", ahora).replaceFirstChar { it.titlecase(ES) },
                fontSize = 26.sp,
                color = TextoSuave
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            TextoBateria(estado)
            if (estado.siguienteDespertar > 0) {
                Text(
                    text = "Próximo despertar: " + formato("EEE HH:mm", estado.siguienteDespertar),
                    fontSize = 18.sp,
                    color = TextoSuave
                )
            }
            if (estado.despiertoHasta > 0) {
                Text(
                    text = "Encendida hasta las " + formato("HH:mm", estado.despiertoHasta),
                    fontSize = 18.sp,
                    color = Acento
                )
            }
        }
    }
}

@Composable
private fun TextoBateria(estado: EstadoPanel) {
    if (estado.bateria < 0) return
    val baja = estado.bateria < 20 && !estado.cargando
    val texto = buildString {
        append("Batería ${estado.bateria} %")
        if (estado.cargando) append(" · cargando")
        if (baja) append(" · ¡conéctala!")
    }
    Text(texto, fontSize = 18.sp, color = if (baja) Aviso else TextoSuave)
}

@Composable
private fun FilaTarjetas(modifier: Modifier, contenido: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        content = contenido
    )
}

@Composable
private fun Tarjeta(titulo: String, detalle: String, modifier: Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .background(GrisTarjeta, RoundedCornerShape(18.dp))
            .padding(20.dp)
    ) {
        Text(titulo, fontSize = 24.sp, fontWeight = FontWeight.Medium, color = Color.White)
        Spacer(Modifier.height(8.dp))
        Text(detalle, fontSize = 16.sp, color = TextoSuave)
    }
}

@Composable
private fun MenuPruebas(acciones: AccionesPanel, onCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCerrar,
        confirmButton = { TextButton(onClick = onCerrar) { Text("Cerrar") } },
        title = { Text("Pruebas y ajustes") },
        text = {
            Column {
                Text(
                    "Para probar el encendido: pulsa el primer botón, apaga la pantalla " +
                        "con el botón de encendido y espera 1 minuto.",
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { acciones.probarDespertar(); onCerrar() }) {
                    Text("Probar encendido automático (1 min)")
                }
                TextButton(onClick = { acciones.mantenerEncendida(10); onCerrar() }) {
                    Text("Mantener encendida 10 minutos")
                }
                TextButton(onClick = { acciones.apagarYa(); onCerrar() }) {
                    Text("Dejar que se apague ya")
                }
                TextButton(onClick = { acciones.elegirInicio(); onCerrar() }) {
                    Text("Elegir pantalla de inicio")
                }
                TextButton(onClick = { acciones.abrirAjustes(); onCerrar() }) {
                    Text("Abrir ajustes de Android")
                }
                Spacer(Modifier.width(1.dp))
            }
        }
    )
}

private fun formato(patron: String, millis: Long): String =
    SimpleDateFormat(patron, ES).format(Date(millis))
