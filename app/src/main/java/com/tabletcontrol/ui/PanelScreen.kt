package com.tabletcontrol.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabletcontrol.Bateria
import com.tabletcontrol.BuildConfig
import com.tabletcontrol.PanelEstado
import com.tabletcontrol.comun.Alarmas
import com.tabletcontrol.comun.horaTexto
import com.tabletcontrol.datos.emojiTiempo
import com.tabletcontrol.datos.esDeNoche
import com.tabletcontrol.datos.grados
import com.tabletcontrol.datos.planRopa
import com.tabletcontrol.datos.textoTiempo
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.random.Random

private val ES = Locale.forLanguageTag("es-ES")
private val HM = DateTimeFormatter.ofPattern("HH:mm")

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
    val probarVoz: () -> Unit,
    /** Al tocar la pantalla: que no se apague en unos minutos. */
    val tocar: () -> Unit,
    val guiaVista: () -> Unit,
    val mostrarGuiaAlEmpezar: Boolean,
    /** Salir al escritorio normal de la tablet (internet, otras apps). Se vuelve con el botón Inicio. */
    val usarTablet: () -> Unit,
    /** Permiso para alargar el tiempo de pantalla mientras se usa la tablet normal. */
    val permisoPantalla: () -> Unit
)

/** ¿Estamos en el rato de "antes de dormir"? */
fun enRatoNoche(e: PanelEstado, ahora: LocalDateTime): Boolean {
    val c = e.config
    if (!c.pantallaNoche) return false
    val m = ahora.hour * 60 + ahora.minute
    return if (c.nocheDesdeMin <= c.horaDormirMin) m in c.nocheDesdeMin until c.horaDormirMin
    else m >= c.nocheDesdeMin || m < c.horaDormirMin
}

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
            desp = Random.nextInt(-4, 5) to Random.nextInt(-4, 5)
        }
    }
    var menu by remember { mutableStateOf(false) }
    var guia by remember { mutableStateOf(acciones.mostrarGuiaAlEmpezar) }
    // v3: estado de casa (notas, compra, temporizadores, sonido, fotos)
    val casa by com.tabletcontrol.Casa.estado.collectAsState()
    // v3: tema claro u oscuro (de noche, con la alarma o una llamada, siempre oscuro)
    val claro = BuildConfig.V3 && temaClaro(e.config.tema, LocalDateTime.now(), enRatoNoche(e, LocalDateTime.now()) || e.alarma.sonando || e.llamada != null)
    LaunchedEffect(claro) { Tema.claro = claro }
    var marcoForzado by remember { mutableStateOf(false) }
    var ampliada by remember { mutableStateOf<com.tabletcontrol.comun.Modulo?>(null) }
    var verQR by remember { mutableStateOf(false) }
    var qrVisto by remember { mutableStateOf(false) }
    var selectorSonido by remember { mutableStateOf(false) }
    LaunchedEffect(casa.ultimoToque) { if (System.currentTimeMillis() - casa.ultimoToque < 2_000L) marcoForzado = false }

    BoxWithConstraints(Modifier.fillMaxSize().background(fondoPantalla)) {
        // El diseño está pensado para 1024×740 dp (la tablet en horizontal) y se ajusta a la pantalla real,
        // con letra de tamaño fijo para que todo quepa siempre sin desplazarse.
        val escala = minOf(maxWidth.value / 1024f, maxHeight.value / 740f).coerceIn(0.55f, 1.8f)
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density * escala, 1f)) {
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onTap = { acciones.tocar() }) }
            ) {
                Box(Modifier.fillMaxSize().offset(desp.first.dp, desp.second.dp)) {
                    if (enRatoNoche(e, ahora) && !e.alarma.sonando) PantallaNoche(e, ahora, ahoraMs, onMenu = { menu = true }, casa = casa, onSonido = { selectorSonido = true })
                    else PantallaDia(e, ahora, ahoraMs, onMenu = { menu = true }, onGuia = { guia = true }, onUsarTablet = acciones.usarTablet, casa = casa,
                        onAmpliar = { ampliada = it })
                }

                // v3: marco de fotos cuando nadie toca la pantalla (de día)
                val noche = enRatoNoche(e, ahora)
                if (BuildConfig.V3 && !noche && e.aviso == null && e.llamada == null && !e.alarma.sonando && !menu && !guia && ampliada == null && Abierto.valor == null && Abierto.noticia == null && !Abierto.historial &&
                    tocaMarco(e, casa, ahoraMs, marcoForzado)) MarcoFotos(e, ahora)

                // Capas por encima, de menos a más importante
                ampliada?.let { m -> if (!noche) VistaAmpliada(m, e, casa, ahora) { ampliada = null } }
                // Desde la tarjeta del mercado: ficha de una acción o titulares
                Abierto.valor?.let { s -> DetalleValor(s, e) { Abierto.valor = null } }
                Abierto.noticia?.let { id -> VistaTitulares(id, e) { Abierto.noticia = null } }
                if (Abierto.historial) VistaHistorial(e) { Abierto.historial = false }
                e.aviso?.let { AvisoFlotante(it.icono, it.titulo, it.texto, acciones.cerrarAviso) }
                if (BuildConfig.V2 && e.amanecer >= 0f && !e.alarma.sonando) CapaAmanecer(e, ahora, e.amanecer)
                e.llamada?.let { CapaLlamada(it.nombre, it.numero) }
                // Sin configurar: el QR para conectar el móvil sale solo (después de la guía)
                if (verQR || (BuildConfig.V3 && e.config.version == 0L && !guia && !qrVisto)) CapaQR(e.ip, BuildConfig.PUERTO) { verQR = false; qrVisto = true }
                casa.timbre?.let { CapaTimbre(it.nombre) }
                if (e.alarma.sonando) CapaAlarma(e, ahora, acciones)
                if (selectorSonido) SelectorSonido(casa, onCerrar = { selectorSonido = false })
                if (guia) Guia(onCerrar = { guia = false; acciones.guiaVista() })
                if (menu) MenuPanel(e, acciones, onGuia = { guia = true }, onCerrar = { menu = false },
                    onFotos = { marcoForzado = true }, onSonido = { selectorSonido = true }, onQR = { verQR = true })
            }
        }
    }
}

// ---------------------------------------------------------------- Pantalla de día

@Composable
private fun PantallaDia(e: PanelEstado, ahora: LocalDateTime, ahoraMs: Long, onMenu: () -> Unit, onGuia: () -> Unit, onUsarTablet: () -> Unit, casa: com.tabletcontrol.EstadoCasa,
                        onAmpliar: (com.tabletcontrol.comun.Modulo) -> Unit = {}) {
    Column(Modifier.fillMaxSize().background(if (BuildConfig.V3) fondoPanel(ahora.hour, e.config.paleta, Tema.claro) else fondoDelDia(ahora.hour)).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Cabecera(e, ahora, ahoraMs, onMenu)
        Spacer(Modifier.height(8.dp))
        if (BuildConfig.V3) {
            BarraAgenda(e, ahora)
            Spacer(Modifier.height(8.dp))
            RejillaModulos(e, casa, ahora, Modifier.weight(1f).fillMaxWidth(), onAmpliar)
        }
        else Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1.15f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TarjetaRopa(e, ahora, Modifier.weight(1.35f))
                TarjetaSalida(e, ahora, Modifier.weight(0.85f))
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TarjetaAgenda(e, ahora, Modifier.weight(1.1f))
                TarjetaCosas(e, ahora, Modifier.weight(0.9f))
            }
            Column(Modifier.weight(1.05f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TarjetaFinanzas(e, ahora, Modifier.weight(1.3f))
                TarjetaEntorno(e, Modifier.weight(0.7f))
            }
        }
        Spacer(Modifier.height(6.dp))
        BarraInferior(e, ahoraMs, onGuia, onUsarTablet)
    }
}

/** Color del recuadro del tiempo según el cielo (WMO): sol naranja, nubes gris azulado, lluvia azul, tormenta violeta. */
private fun colorCielo(codigo: Int, noche: Boolean): Brush = Brush.linearGradient(
    when {
        noche && codigo <= 3 -> listOf(Color(0xFF283593), Color(0xFF1A237E))
        codigo <= 1 -> listOf(Color(0xFFFFA000), Color(0xFFF4511E))
        codigo <= 3 -> listOf(Color(0xFF5C7A99), Color(0xFF37506B))
        codigo in 45..48 -> listOf(Color(0xFF78909C), Color(0xFF455A64))
        codigo in 71..77 || codigo in 85..86 -> listOf(Color(0xFF81D4FA), Color(0xFF4FC3F7))
        codigo >= 95 -> listOf(Color(0xFF6A1B9A), Color(0xFF311B92))
        else -> listOf(Color(0xFF1E88E5), Color(0xFF1565C0))
    }
)

@Composable
private fun Cabecera(e: PanelEstado, ahora: LocalDateTime, ahoraMs: Long, onMenu: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(96.dp), verticalAlignment = Alignment.CenterVertically) {
        // Hora y fecha (mantener pulsado = menú)
        Row(
            Modifier.pointerInput(Unit) { detectTapGestures(onLongPress = { onMenu() }) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (BuildConfig.V3) RelojAnimado(ahora, 74.sp, C.texto)
            else Text(ahora.format(HM), fontSize = 74.sp, fontWeight = FontWeight.Light, color = C.texto)
            Spacer(Modifier.width(14.dp))
            Column {
                val cfg = e.config
                val saludo = when (ahora.hour) { in 5..12 -> "Buenos días"; in 13..20 -> "Buenas tardes"; else -> "Buenas noches" }
                Text(if (cfg.nombre.isNotBlank()) "$saludo, ${cfg.nombre}" else saludo, fontSize = 16.sp, color = C.suave)
                Text(fechaLarga(ahora.toLocalDate()), fontSize = 22.sp, color = C.texto, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.weight(1f))
        // El tiempo ahora
        val t = e.datos.tiempo.valor
        val h = t?.casa?.ahora(ahora)
        val dia = t?.casa?.dia(ahora.toLocalDate())
        if (t != null && h != null) {
            Row(
                Modifier.background(colorCielo(h.codigo, esDeNoche(t.casa, ahora)), RoundedCornerShape(20.dp)).border(1.dp, C.borde, RoundedCornerShape(20.dp)).padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EmojiFlotante(emojiTiempo(h.codigo, esDeNoche(t.casa, ahora)), 36.sp)
                Spacer(Modifier.width(8.dp))
                Text(grados(h.temp), fontSize = 40.sp, fontWeight = FontWeight.Light, color = Color.White)
                Spacer(Modifier.width(10.dp))
                Column {
                    Linea(textoTiempo(h.codigo), 14.sp, Color.White)
                    Linea("Sensación ${grados(h.sensacion)}", T.pequeno, Color(0xE6FFFFFF))
                    if (dia != null) Linea("Mín ${grados(dia.min)} · Máx ${grados(dia.max)}" + if (dia.lluvia >= 30) " · 🌧 ${dia.lluvia}%" else "", T.pequeno, Color(0xE6FFFFFF))
                }
                val amanecer = dia?.amanecer
                val atardecer = dia?.atardecer
                if (amanecer != null && atardecer != null) {
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Linea("🌅 " + amanecer.format(HM), T.pequeno, Color(0xCCFFFFFF))
                        Linea("🌇 " + atardecer.format(HM), T.pequeno, Color(0xCCFFFFFF))
                    }
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        // Alarma y batería
        Column(horizontalAlignment = Alignment.End) {
            val prox = e.alarma.proxima
            if (prox > 0) {
                Text("⏰ " + java.text.SimpleDateFormat("EEE HH:mm", ES).format(java.util.Date(prox)), fontSize = 20.sp, color = C.texto)
                Text("dentro de " + Alarmas.faltaTexto(ahoraMs, prox), fontSize = T.pequeno, color = C.suave)
            } else {
                Text("⏰ Sin alarma", fontSize = 16.sp, color = C.tenue)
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
        "🔋 ${b.first} %" + if (b.second) " · cargando" else if (baja) " · ¡enchúfala!" else "",
        fontSize = T.pequeno, color = if (baja) C.naranja else C.tenue
    )
}

@Composable
private fun BarraInferior(e: PanelEstado, ahoraMs: Long, onGuia: () -> Unit, onUsarTablet: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(26.dp), verticalAlignment = Alignment.CenterVertically) {
        when {
            e.config.version == 0L -> Linea(
                "👋 Configura el panel con la app «Panel móvil» (misma wifi). Dirección de la tablet: ${e.ip.ifBlank { "sin wifi" }}:${BuildConfig.PUERTO}",
                T.pequeno, C.azul, modifier = Modifier.weight(1f)
            )
            e.claude.estado != "inactivo" -> BarraClaude(e, ahoraMs, Modifier.weight(1f))
            else -> Linea("Toca la pantalla para que no se apague · Mantén pulsada la hora para el menú", T.mini, C.tenue, modifier = Modifier.weight(1f))
        }
        // Botoncito para usar la tablet como siempre (se vuelve al panel con el botón Inicio)
        Box(
            Modifier.size(26.dp).background(C.tarjeta2, CircleShape).clickable { onUsarTablet() },
            contentAlignment = Alignment.Center
        ) { Text("📱", fontSize = 12.sp) }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.size(26.dp).background(C.tarjeta2, CircleShape).clickable { onGuia() },
            contentAlignment = Alignment.Center
        ) { Text("?", fontSize = 15.sp, color = C.texto, fontWeight = FontWeight.Bold) }
    }
}

// ---------------------------------------------------------------- Pantalla de noche (antes de dormir)

@Composable
private fun PantallaNoche(e: PanelEstado, ahora: LocalDateTime, ahoraMs: Long, onMenu: () -> Unit, casa: com.tabletcontrol.EstadoCasa, onSonido: () -> Unit) {
    if (BuildConfig.V3) { PantallaNocheV3(e, ahora, ahoraMs, onMenu, casa, onSonido); return }
    Row(Modifier.fillMaxSize().background(Color(0xFF05070A)).padding(24.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        // Izquierda: hora y alarma de mañana
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
            Text("Buenas noches" + if (e.config.nombre.isNotBlank()) ", ${e.config.nombre}" else "", fontSize = 22.sp, color = C.tenue)
            Text(
                ahora.format(HM), fontSize = 130.sp, fontWeight = FontWeight.ExtraLight, color = Color(0xFFB0B8C0),
                modifier = Modifier.pointerInput(Unit) { detectTapGestures(onLongPress = { onMenu() }) }
            )
            val prox = e.alarma.proxima
            if (prox > 0) {
                Text("⏰ Te despierto a las " + java.text.SimpleDateFormat("HH:mm", ES).format(java.util.Date(prox)), fontSize = 26.sp, color = C.suave)
                Text("Dentro de " + Alarmas.faltaTexto(ahoraMs, prox) + " · duerme bien", fontSize = 17.sp, color = C.tenue)
            } else {
                Text("⏰ Mañana no suena la alarma", fontSize = 24.sp, color = C.suave)
            }
            Spacer(Modifier.height(16.dp))
            Text("La pantalla se apagará a las ${horaTexto(e.config.horaDormirMin)} y se encenderá sola por la mañana.", fontSize = 14.sp, color = C.tenue)
            if (BuildConfig.V3) { Spacer(Modifier.height(16.dp)); BotonSonido(casa, onSonido) }
        }
        // Derecha: lo de mañana y el resumen del día
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Tarjeta("Mañana", "🌙", C.agenda, Modifier.weight(1f)) {
                val t = e.datos.tiempo.valor
                val manana = ahora.toLocalDate().plusDays(1)
                val dia = t?.casa?.dia(manana)
                if (dia != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(emojiTiempo(dia.codigo), fontSize = 30.sp)
                        Spacer(Modifier.width(8.dp))
                        Linea("${grados(dia.min)} / ${grados(dia.max)}" + if (dia.lluvia >= 30) " · lluvia ${dia.lluvia} %" else "", 20.sp, C.texto)
                    }
                }
                // Ropa para mañana: a partir de las 21 h el plan ya es de mañana
                val plan = t?.let { planRopa(e.config, it, manana.atTime(6, 0)) }
                if (plan != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        (plan.prendas.take(3) + plan.extras).forEach { IconoPrenda(it.icono, Color(it.color), 30.dp) }
                        Spacer(Modifier.width(8.dp))
                        Linea(plan.resumen, T.normal, C.texto, maxLineas = 2)
                    }
                }
                e.datos.agenda.valor?.manana?.firstOrNull()?.let { ev ->
                    Linea("📅 " + (if (ev.todoElDia) "" else ev.inicio.format(HM) + " ") + ev.titulo, T.normal, C.suave)
                }
                e.datos.rutas.valor?.values?.firstOrNull { it.salida?.toLocalDate() == manana }?.let { r ->
                    Linea("🧭 Sal a las ${r.salida!!.format(HM)}", T.normal, C.suave)
                }
                val mananaStr = manana.toString()
                e.config.recordatorios.filter { it.dia == mananaStr }.take(2).forEach { Linea("📌 ${it.texto}", T.normal, C.amarillo) }
            }
            TarjetaFinanzas(e, ahora, Modifier.weight(1f))
        }
    }
}

/**
 * v3 · Antes de dormir: la hora y la alarma, qué ponerte mañana (en grande), el mercado y la vivienda.
 * Fondo casi negro para no deslumbrar.
 */
@Composable
private fun PantallaNocheV3(e: PanelEstado, ahora: LocalDateTime, ahoraMs: Long, onMenu: () -> Unit, casa: com.tabletcontrol.EstadoCasa, onSonido: () -> Unit) {
    Row(Modifier.fillMaxSize().background(Color(0xFF05070A)).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.pointerInput(Unit) { detectTapGestures(onLongPress = { onMenu() }) }) {
                RelojAnimado(ahora, 64.sp, Color(0xFFB0B8C0))
                Spacer(Modifier.width(12.dp))
                Column {
                    val prox = e.alarma.proxima
                    Text(if (prox > 0) "⏰ " + java.text.SimpleDateFormat("HH:mm", ES).format(java.util.Date(prox)) else "⏰ Sin alarma", fontSize = 20.sp, color = C.suave)
                    if (prox > 0) Text("en " + Alarmas.faltaTexto(ahoraMs, prox), fontSize = 13.sp, color = C.tenue)
                }
            }
            BotonSonido(casa, onSonido)
            TarjetaRopaManana(e, ahora, Modifier.weight(1f))
            Text("La pantalla se apaga a las ${horaTexto(e.config.horaDormirMin)}", fontSize = 12.sp, color = C.tenue)
        }
        Box(Modifier.weight(1.05f).fillMaxHeight()) { TarjetaMercadoGrande(e, ahora, Modifier.fillMaxSize()) }
        Box(Modifier.weight(1.05f).fillMaxHeight()) { TarjetaVpoMapa(e, Modifier.fillMaxSize()) }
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
        Text(ahora.format(HM), fontSize = 140.sp, fontWeight = FontWeight.Light, color = C.texto)
        val t = e.datos.tiempo.valor
        if (t != null) {
            val h = t.casa.ahora(ahora)
            val plan = planRopa(e.config, t, ahora)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (h != null) Text("${emojiTiempo(h.codigo)} ${grados(h.temp)}", fontSize = 34.sp, color = C.texto)
                if (plan != null) {
                    Spacer(Modifier.width(24.dp))
                    (plan.prendas.take(3) + plan.extras).forEach { IconoPrenda(it.icono, Color(it.color), 44.dp); Spacer(Modifier.width(4.dp)) }
                    Spacer(Modifier.width(8.dp))
                    Text(plan.resumen, fontSize = 22.sp, color = C.texto)
                }
            }
        }
        Spacer(Modifier.height(36.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Button(
                onClick = acciones.posponerAlarma,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF37474F)),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.size(width = 260.dp, height = 120.dp)
            ) { Text("Posponer\n${e.config.posponerMin} min", fontSize = 26.sp, textAlign = TextAlign.Center, color = Color.White) }
            Button(
                onClick = acciones.apagarAlarma,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.size(width = 340.dp, height = 120.dp)
            ) { Text("Apagar", fontSize = 38.sp, fontWeight = FontWeight.Bold, color = Color.White) }
        }
        if (e.config.respaldoActivo) {
            Spacer(Modifier.height(18.dp))
            Text("Si no la apagas, en ${e.config.respaldoMin} minutos sonará también el móvil", fontSize = 16.sp, color = C.tenue)
        }
    }
}

@Composable
private fun CapaLlamada(nombre: String, numero: String) {
    Column(
        Modifier.fillMaxSize().background(Color(0xF2000000)).padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("📞", fontSize = 90.sp)
        Text("Te están llamando", fontSize = 26.sp, color = C.suave)
        Spacer(Modifier.height(10.dp))
        Text(nombre.ifBlank { numero.ifBlank { "Número oculto" } }, fontSize = 64.sp, fontWeight = FontWeight.Medium, color = C.texto, textAlign = TextAlign.Center)
        if (nombre.isNotBlank() && numero.isNotBlank()) Text(numero, fontSize = 24.sp, color = C.suave)
        Spacer(Modifier.height(16.dp))
        Text("Coge el móvil para contestar", fontSize = 18.sp, color = C.tenue)
    }
}

@Composable
private fun AvisoFlotante(icono: String, titulo: String, texto: String, cerrar: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.BottomCenter) {
        Row(
            Modifier.fillMaxWidth(0.75f).background(Color(0xFF263238), RoundedCornerShape(22.dp)).border(1.dp, C.borde, RoundedCornerShape(22.dp)).padding(20.dp)
                .pointerInput(Unit) { detectTapGestures(onTap = { cerrar() }) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(icono, fontSize = 42.sp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(titulo, fontSize = 24.sp, color = C.texto, fontWeight = FontWeight.Medium)
                if (texto.isNotBlank()) Text(texto, fontSize = 17.sp, color = C.suave)
                Text("Toca para cerrar", fontSize = 12.sp, color = C.tenue)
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
        Text(ahora.format(HM), fontSize = 130.sp, fontWeight = FontWeight.Light, color = Color(0xCCFFFFFF))
        if (e.alarma.proxima > 0) Text("Amaneciendo… la alarma suena a las " + java.text.SimpleDateFormat("HH:mm", ES).format(java.util.Date(e.alarma.proxima)), fontSize = 20.sp, color = Color(0x99FFFFFF))
    }
}

private fun lerp(a: Color, b: Color, f: Float) = Color(
    red = a.red + (b.red - a.red) * f, green = a.green + (b.green - a.green) * f,
    blue = a.blue + (b.blue - a.blue) * f, alpha = 1f
)

// ---------------------------------------------------------------- Guía

private val PASOS_GUIA = listOf(
    "☀️" to "Por la mañana la pantalla se enciende sola a la hora de despertarte, con todo lo del día. Al rato se apaga sola.",
    "⏰" to "Cuando suene la alarma, pulsa el botón verde «Apagar». El gris «Posponer» la repite en unos minutos. Si no la apagas, sonará también el móvil.",
    "👆" to "Si tocas la pantalla en cualquier sitio, se queda encendida 5 minutos más.",
    "👕" to "«Qué ponerte» te dice la ropa según el frío que hará mientras estés fuera, y si llevar paraguas.",
    "📞" to "Si te llaman, aquí verás quién es. El que suena es el móvil.",
    "🌐" to "Para usar la tablet como siempre (internet, otras apps), pulsa el botoncito 📱 de abajo a la derecha. Para volver al panel, pulsa el botón Inicio de la tablet.",
    "🌙" to "Por la noche verás un resumen para mañana; después la pantalla se apaga hasta la hora de despertar.",
    "📱" to "Todo se cambia desde la app «Panel móvil» del teléfono: horas, sitios, recordatorios…",
    "⚙️" to "Para pruebas y ajustes, mantén pulsada la hora grande de arriba."
)

private val PASOS_V3 = listOf(
    "📝" to "Las notas de casa salen aquí. Toca una para marcarla como leída.",
    "🛒" to "En la lista de la compra, toca una cosa para tacharla.",
    "⏲️" to "Temporizadores: toca un tiempo y suena al acabar. Toca la pantalla para pararlo.",
    "🖼️" to "Si nadie toca la pantalla un rato, salen tus fotos. Toca para volver.",
    "🌧" to "Por la noche, «Sonido para dormir» pone lluvia o mar y se apaga solo."
)

@Composable
private fun Guia(onCerrar: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0xE6000000)).padding(40.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth(0.82f).background(C.tarjeta, RoundedCornerShape(24.dp)).border(1.dp, C.borde, RoundedCornerShape(24.dp)).padding(26.dp)
        ) {
            Text("Cómo funciona el panel", fontSize = 28.sp, color = C.texto, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(14.dp))
            (if (BuildConfig.V3) PASOS_GUIA.take(4) + PASOS_V3 else PASOS_GUIA).forEach { (ic, txt) ->
                Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(ic, fontSize = 24.sp, modifier = Modifier.width(40.dp))
                    Text(txt, fontSize = 17.sp, color = C.texto, lineHeight = 22.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onCerrar,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.align(Alignment.End).height(60.dp).width(220.dp)
            ) { Text("Entendido", fontSize = 22.sp, color = Color.White) }
        }
    }
}

// ---------------------------------------------------------------- Menú (mantener pulsada la hora)

@Composable
private fun MenuPanel(e: PanelEstado, a: AccionesPanel, onGuia: () -> Unit, onCerrar: () -> Unit, onFotos: () -> Unit = {}, onSonido: () -> Unit = {}, onQR: () -> Unit = {}) {
    fun boton(texto: String, f: () -> Unit): @Composable () -> Unit = {
        TextButton(onClick = { f(); onCerrar() }) { Text(texto, fontSize = 17.sp) }
    }
    AlertDialog(
        onDismissRequest = onCerrar,
        confirmButton = { TextButton(onClick = onCerrar) { Text("Cerrar", fontSize = 17.sp) } },
        title = { Text("Menú del panel") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Versión ${if (BuildConfig.V3) "3" else if (BuildConfig.V2) "2" else "1"} · dirección ${e.ip}:${BuildConfig.PUERTO}", fontSize = 13.sp, color = C.suave)
                Spacer(Modifier.height(6.dp))
                boton("❓ Ver la guía", onGuia)()
                if (BuildConfig.V3) {
                    boton("🖼️ Ver las fotos ahora (${com.tabletcontrol.Casa.actual.fotos})", onFotos)()
                    boton("🌧 Sonido para dormir", onSonido)()
                    boton("📱 Conectar un móvil (código QR)", onQR)()
                }
                boton("🌐 Usar la tablet normal (internet, apps)", a.usarTablet)()
                boton("🔆 Dejar encendida 30 minutos", { a.mantenerEncendida(30) })()
                boton("🌙 Apagar la pantalla ya", a.apagarYa)()
                boton("🔄 Actualizar los datos", a.actualizar)()
                if (BuildConfig.V2) boton("🗣️ Escuchar el resumen del día", a.probarVoz)()
                boton("⏰ Probar la alarma (suena en 1 minuto)", a.probarAlarma)()
                boton("💡 Probar el encendido automático (1 minuto)", a.probarEncendido)()
                boton("🔐 Dar permiso al calendario", a.permisos)()
                boton("🔋 Que Android no la duerma", a.bateria)()
                boton("⏱️ Permitir pantalla encendida al usar la tablet", a.permisoPantalla)()
                boton("🏠 Elegir pantalla de inicio", a.elegirInicio)()
                boton("⚙️ Ajustes de Android", a.abrirAjustes)()
            }
        }
    )
}
