package com.tabletcontrol.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabletcontrol.Bateria
import com.tabletcontrol.BuildConfig
import com.tabletcontrol.PanelEstado
import com.tabletcontrol.comun.Alarmas
import com.tabletcontrol.datos.emojiTiempo
import com.tabletcontrol.datos.grados
import com.tabletcontrol.datos.planRopa
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.random.Random

private val ES = Locale.forLanguageTag("es-ES")

/** Acciones que la pantalla pide a la actividad. */
class AccionesPanel(
    val apagarAlarma: () -> Unit,
    val posponerAlarma: () -> Unit,
    val probarAlarma: () -> Unit,
    val probarEncendido: () -> Unit,
    val mantenerEncendida: (Int) -> Unit,
    val apagarYa: () -> Unit,
    val actualizar: () -> Unit,
    val permisos: () -> Unit,
    val bateria: () -> Unit,
    val abrirAjustes: () -> Unit,
    val elegirInicio: () -> Unit,
    val cerrarAviso: () -> Unit,
    val probarVoz: () -> Unit
)

@Composable
fun PanelScreen(e: PanelEstado, acciones: AccionesPanel) {
    // Reloj: se refresca al cambiar de minuto
    var ahoraMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            ahoraMs = System.currentTimeMillis()
            delay(60_000L - ahoraMs % 60_000L + 300L)
        }
    }
    val ahora = remember(ahoraMs) { LocalDateTime.now() }

    // Anti-marcas: todo se desplaza unos píxeles cada 3 minutos
    var desp by remember { mutableStateOf(0 to 0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(180_000L)
            desp = Random.nextInt(-6, 7) to Random.nextInt(-6, 7)
        }
    }
    var menu by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(C.fondo)) {
        Column(
            Modifier.fillMaxSize().offset(desp.first.dp, desp.second.dp).padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Cabecera(e, ahora, ahoraMs, onPulsacionLarga = { menu = true })
            Spacer(Modifier.height(12.dp))
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                if (maxWidth > maxHeight) Horizontal(e, ahora) else Vertical(e, ahora)
            }
            if (e.claude.estado != "inactivo") {
                Spacer(Modifier.height(10.dp))
                BarraClaude(e, ahoraMs)
            }
        }

        // Capas por encima del panel, de menos a más importante
        e.aviso?.let { AvisoFlotante(it.icono, it.titulo, it.texto, acciones.cerrarAviso) }
        if (BuildConfig.V2 && e.amanecer >= 0f && !e.alarma.sonando) CapaAmanecer(e, ahora, e.amanecer)
        e.llamada?.let { CapaLlamada(it.nombre, it.numero) }
        if (e.alarma.sonando) CapaAlarma(e, ahora, acciones)

        if (menu) MenuPanel(e, acciones, onCerrar = { menu = false })
    }
}

@Composable
private fun Cabecera(e: PanelEstado, ahora: LocalDateTime, ahoraMs: Long, onPulsacionLarga: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pointerInput(Unit) { detectTapGestures(onLongPress = { onPulsacionLarga() }) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(ahora.format(DateTimeFormatter.ofPattern("HH:mm")), fontSize = 92.sp, fontWeight = FontWeight.Light, color = C.texto)
        Spacer(Modifier.width(20.dp))
        Column(Modifier.weight(1f)) {
            val cfg = e.config
            val saludo = when (ahora.hour) { in 5..12 -> "Buenos días"; in 13..20 -> "Buenas tardes"; else -> "Buenas noches" }
            Text(if (cfg.nombre.isNotBlank()) "$saludo, ${cfg.nombre}" else saludo, fontSize = 20.sp, color = C.suave)
            Text(fechaLarga(ahora.toLocalDate()), fontSize = 28.sp, color = C.texto)
            val t = e.datos.tiempo.valor?.casa?.dia(ahora.toLocalDate())
            if (t?.amanecer != null && t.atardecer != null) {
                Text("🌅 ${t.amanecer.format(DateTimeFormatter.ofPattern("HH:mm"))}   🌇 ${t.atardecer.format(DateTimeFormatter.ofPattern("HH:mm"))}", fontSize = 15.sp, color = C.tenue)
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            val prox = e.alarma.proxima
            if (prox > 0) {
                Text("⏰ " + java.text.SimpleDateFormat("EEE HH:mm", ES).format(java.util.Date(prox)), fontSize = 22.sp, color = C.texto)
                Text("dentro de " + Alarmas.faltaTexto(ahoraMs, prox), fontSize = 14.sp, color = C.suave)
            } else {
                Text("⏰ sin alarma", fontSize = 18.sp, color = C.tenue)
            }
            if (e.despiertoHasta > ahoraMs) {
                Text("pantalla hasta las " + java.text.SimpleDateFormat("HH:mm", ES).format(java.util.Date(e.despiertoHasta)), fontSize = 12.sp, color = C.tenue)
            }
            TextoBateria()
        }
    }
}

@Composable
private fun TextoBateria() {
    val b = Bateria.estado
    if (b.first < 0) return
    val baja = b.first < 20 && !b.second
    Text(
        "🔋 ${b.first} %" + if (b.second) " · cargando" else if (baja) " · ¡conéctala!" else "",
        fontSize = 13.sp, color = if (baja) C.naranja else C.tenue
    )
}

/** Tablet en horizontal (1024×768): tres columnas. */
@Composable
private fun Horizontal(e: PanelEstado, ahora: LocalDateTime) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1.25f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (e.config.version == 0L) TarjetaBienvenida(e)
            TarjetaHoy(e, ahora)
            TarjetaSalida(e, ahora)
        }
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TarjetaAgenda(e, ahora)
            TarjetaCosas(e, ahora)
        }
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TarjetaMercados(e)
            TarjetaAire(e)
            TarjetaVpo(e)
            if (BuildConfig.V2) TarjetaLuz(e, ahora)
        }
    }
}

/** Tablet en vertical (768×1024): dos columnas. */
@Composable
private fun Vertical(e: PanelEstado, ahora: LocalDateTime) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (e.config.version == 0L) TarjetaBienvenida(e)
        TarjetaHoy(e, ahora)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TarjetaSalida(e, ahora)
                TarjetaAgenda(e, ahora)
                TarjetaCosas(e, ahora)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TarjetaMercados(e)
                TarjetaAire(e)
                TarjetaVpo(e)
                if (BuildConfig.V2) TarjetaLuz(e, ahora)
            }
        }
    }
}

// ---------------------------------------------------------------- Capas

@Composable
private fun CapaAlarma(e: PanelEstado, ahora: LocalDateTime, acciones: AccionesPanel) {
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0D1B2A), Color(0xFF1B263B), Color(0xFF3A2E1F)))).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val saludo = if (e.config.nombre.isNotBlank()) "¡Buenos días, ${e.config.nombre}!" else "¡Buenos días!"
        Text(saludo, fontSize = 30.sp, color = C.suave)
        Text(ahora.format(DateTimeFormatter.ofPattern("HH:mm")), fontSize = 150.sp, fontWeight = FontWeight.Light, color = C.texto)
        val t = e.datos.tiempo.valor
        if (t != null) {
            val h = t.casa.ahora(ahora)
            val plan = planRopa(e.config, t, ahora)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (h != null) Text("${emojiTiempo(h.codigo)} ${grados(h.temp)}", fontSize = 36.sp, color = C.texto)
                if (plan != null) {
                    Spacer(Modifier.width(24.dp))
                    plan.prendas.forEach { IconoPrenda(it.icono, Color(it.color), 48.dp); Spacer(Modifier.width(6.dp)) }
                    Text(plan.resumen, fontSize = 24.sp, color = C.texto)
                }
            }
        }
        Spacer(Modifier.height(36.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Button(
                onClick = acciones.posponerAlarma,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF37474F)),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.size(width = 260.dp, height = 110.dp)
            ) { Text("Posponer\n${e.config.posponerMin} min", fontSize = 26.sp, textAlign = TextAlign.Center, color = Color.White) }
            Button(
                onClick = acciones.apagarAlarma,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.size(width = 320.dp, height = 110.dp)
            ) { Text("Apagar", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Color.White) }
        }
        if (e.config.respaldoActivo) {
            Spacer(Modifier.height(18.dp))
            Text("Si no la apagas, el móvil sonará en ${e.config.respaldoMin} min", fontSize = 15.sp, color = C.tenue)
        }
    }
}

@Composable
private fun CapaLlamada(nombre: String, numero: String) {
    Column(
        Modifier.fillMaxSize().background(Color(0xF0000000)).padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("📞", fontSize = 90.sp)
        Text("Te están llamando", fontSize = 26.sp, color = C.suave)
        Spacer(Modifier.height(10.dp))
        Text(nombre.ifBlank { numero.ifBlank { "Número oculto" } }, fontSize = 64.sp, fontWeight = FontWeight.Medium, color = C.texto, textAlign = TextAlign.Center)
        if (nombre.isNotBlank() && numero.isNotBlank()) Text(numero, fontSize = 24.sp, color = C.suave)
        Spacer(Modifier.height(16.dp))
        Text("Suena en el móvil", fontSize = 18.sp, color = C.tenue)
    }
}

@Composable
private fun AvisoFlotante(icono: String, titulo: String, texto: String, cerrar: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.BottomCenter) {
        Row(
            Modifier.fillMaxWidth(0.8f).background(Color(0xFF263238), RoundedCornerShape(20.dp)).padding(20.dp)
                .pointerInput(Unit) { detectTapGestures(onTap = { cerrar() }) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(icono, fontSize = 42.sp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(titulo, fontSize = 24.sp, color = C.texto, fontWeight = FontWeight.Medium)
                if (texto.isNotBlank()) Text(texto, fontSize = 17.sp, color = C.suave)
            }
        }
    }
}

/** v2: amanecer simulado: un degradado cálido que se va aclarando antes de la alarma. */
@Composable
private fun CapaAmanecer(e: PanelEstado, ahora: LocalDateTime, f: Float) {
    val arriba = lerp(Color(0xFF05070F), Color(0xFF7FB3D5), f)
    val medio = lerp(Color(0xFF0B0B1A), Color(0xFFF5B041), f)
    val abajo = lerp(Color(0xFF120A0A), Color(0xFFE67E22), f)
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(arriba, medio, abajo))),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(ahora.format(DateTimeFormatter.ofPattern("HH:mm")), fontSize = 130.sp, fontWeight = FontWeight.Light, color = Color(0xCCFFFFFF))
        if (e.alarma.proxima > 0) Text("Amaneciendo… alarma a las " + java.text.SimpleDateFormat("HH:mm", ES).format(java.util.Date(e.alarma.proxima)), fontSize = 20.sp, color = Color(0x99FFFFFF))
    }
}

private fun lerp(a: Color, b: Color, f: Float) = Color(
    red = a.red + (b.red - a.red) * f, green = a.green + (b.green - a.green) * f,
    blue = a.blue + (b.blue - a.blue) * f, alpha = 1f
)

// ---------------------------------------------------------------- Menú (pulsación larga en el reloj)

@Composable
private fun MenuPanel(e: PanelEstado, a: AccionesPanel, onCerrar: () -> Unit) {
    fun boton(texto: String, f: () -> Unit): @Composable () -> Unit = {
        TextButton(onClick = { f(); onCerrar() }) { Text(texto, fontSize = 16.sp) }
    }
    AlertDialog(
        onDismissRequest = onCerrar,
        confirmButton = { TextButton(onClick = onCerrar) { Text("Cerrar") } },
        title = { Text("Panel · ${if (BuildConfig.V2) "v2" else "v1"} · ${e.ip}:${BuildConfig.PUERTO}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("La configuración se hace desde la app del móvil. Esto es para pruebas.", fontSize = 13.sp, color = C.suave)
                Spacer(Modifier.height(6.dp))
                boton("⏰ Probar la alarma (suena en 1 min)", a.probarAlarma)()
                boton("💡 Probar encendido automático (1 min)", a.probarEncendido)()
                boton("🔆 Mantener encendida 10 min", { a.mantenerEncendida(10) })()
                boton("🌙 Dejar que se apague ya", a.apagarYa)()
                boton("🔄 Actualizar datos ahora", a.actualizar)()
                if (BuildConfig.V2) boton("🗣️ Escuchar el resumen del día", a.probarVoz)()
                boton("🔐 Permisos (calendario)", a.permisos)()
                boton("🔋 Que Android no la duerma (batería)", a.bateria)()
                boton("🏠 Elegir pantalla de inicio", a.elegirInicio)()
                boton("⚙️ Abrir ajustes de Android", a.abrirAjustes)()
            }
        }
    )
}
