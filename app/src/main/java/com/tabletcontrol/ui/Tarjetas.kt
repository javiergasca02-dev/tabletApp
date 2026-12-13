package com.tabletcontrol.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabletcontrol.BuildConfig
import com.tabletcontrol.PanelEstado
import com.tabletcontrol.comun.horaTexto
import com.tabletcontrol.datos.Prenda
import com.tabletcontrol.datos.calidadTexto
import com.tabletcontrol.datos.colorCalidad
import com.tabletcontrol.datos.emojiTiempo
import com.tabletcontrol.datos.esDeNoche
import com.tabletcontrol.datos.grados
import com.tabletcontrol.datos.planRopa
import com.tabletcontrol.datos.proximoFestivo
import com.tabletcontrol.datos.textoTiempo
import com.tabletcontrol.datos.texto
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ES = Locale.forLanguageTag("es-ES")
private val HM = DateTimeFormatter.ofPattern("HH:mm")

// ---------------------------------------------------------------- Tiempo y ropa

@Composable
fun TarjetaHoy(e: PanelEstado, ahora: LocalDateTime, modifier: Modifier = Modifier) {
    val s = e.datos.tiempo
    val t = s.valor
    Tarjeta("Tiempo y ropa", modifier, "🌡️", derecha = pie(s)) {
        if (t == null) {
            Linea(if (s.error != null) "No se pudo cargar el tiempo (${s.error})" else "Cargando el tiempo…", 15.sp, C.suave, maxLineas = 3)
            return@Tarjeta
        }
        val h = t.casa.ahora(ahora)
        val dia = t.casa.dia(ahora.toLocalDate())
        if (h != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(emojiTiempo(h.codigo, esDeNoche(t.casa, ahora)), fontSize = 46.sp)
                Spacer(Modifier.width(10.dp))
                Text(grados(h.temp), fontSize = 54.sp, fontWeight = FontWeight.Light, color = C.texto)
                Spacer(Modifier.width(14.dp))
                Column {
                    Linea(textoTiempo(h.codigo), 17.sp)
                    Linea("Sensación ${grados(h.sensacion)}" + (dia?.let { " · ${grados(it.min)} / ${grados(it.max)}" } ?: ""), 14.sp, C.suave)
                    if ((dia?.lluvia ?: 0) >= 20) Linea("Lluvia ${dia!!.lluvia} %", 14.sp, C.azul)
                }
            }
        }
        // Próximas horas
        val prox = t.casa.horas.filter { !it.t.isBefore(ahora.withMinute(0)) }.filterIndexed { i, _ -> i % 2 == 0 }.drop(1).take(7)
        if (prox.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                prox.forEach { x ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${x.t.hour}h", fontSize = 12.sp, color = C.tenue)
                        Text(emojiTiempo(x.codigo, esDeNoche(t.casa, x.t)), fontSize = 18.sp)
                        Text(grados(x.temp), fontSize = 13.sp, color = C.texto)
                        if (x.lluvia >= 30) Text("${x.lluvia}%", fontSize = 11.sp, color = C.azul)
                    }
                }
            }
        }
        // v2: los próximos 5 días
        if (BuildConfig.V2) {
            val dias = t.casa.dias.filter { it.fecha.isAfter(ahora.toLocalDate()) }.take(5)
            if (dias.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    dias.forEach { d ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(d.fecha.format(DateTimeFormatter.ofPattern("EEE", ES)), fontSize = 12.sp, color = C.tenue)
                            Text(emojiTiempo(d.codigo), fontSize = 18.sp)
                            Text("${grados(d.min)} / ${grados(d.max)}", fontSize = 12.sp, color = C.suave)
                        }
                    }
                }
            }
        }
        // Qué ponerse
        val plan = planRopa(e.config, t, ahora) ?: return@Tarjeta
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().background(C.tarjeta2, RoundedCornerShape(12.dp)).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            plan.prendas.forEach { p ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(end = 8.dp)) {
                    IconoPrenda(p.icono, Color(p.color), if (p == Prenda.PARAGUAS || p == Prenda.GORRO) 40.dp else 52.dp)
                    Text(p.nombre, fontSize = 11.sp, color = C.suave)
                }
            }
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                Linea("${plan.paraCuando}: ${plan.resumen}", 19.sp, C.texto, FontWeight.Medium)
                plan.tramos.take(3).forEach { Linea(it.texto(e.config.umbralLluvia), 13.sp, C.suave) }
            }
        }
        plan.notas.take(3).forEach { Linea(it, 13.sp, C.amarillo) }
    }
}

// ---------------------------------------------------------------- Salida e incidencias

@Composable
fun TarjetaSalida(e: PanelEstado, ahora: LocalDateTime, modifier: Modifier = Modifier) {
    val cfg = e.config
    val rutas = e.datos.rutas.valor.orEmpty()
    val proxima = rutas.values.filter { it.llegada != null && it.llegada.isAfter(ahora) }.minByOrNull { it.llegada!! }
    val destino = proxima?.let { p -> cfg.destinos.firstOrNull { it.id == p.destinoId } }
    Tarjeta("Salida y trayecto", modifier, "🧭", derecha = pie(e.datos.rutas)) {
        if (proxima == null || destino == null) {
            Linea(if (cfg.destinos.isEmpty()) "Añade tus destinos desde la app del móvil" else "Calculando el trayecto…", 15.sp, C.suave)
        } else {
            val salida = proxima.salida
            val diaTexto = when (proxima.llegada!!.toLocalDate()) {
                ahora.toLocalDate() -> ""
                ahora.toLocalDate().plusDays(1) -> "Mañana · "
                else -> proxima.llegada.format(DateTimeFormatter.ofPattern("EEEE · ", ES))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(destino.modo.emoji, fontSize = 34.sp)
                Spacer(Modifier.width(10.dp))
                Column {
                    if (salida != null) {
                        val falta = java.time.Duration.between(ahora, salida).toMinutes()
                        Linea("${diaTexto}Sal a las ${salida.format(HM)}", 26.sp, if (falta in 0..15) C.naranja else C.texto, FontWeight.Medium)
                        if (falta in 0..120 && diaTexto.isEmpty()) Linea("dentro de $falta min", 14.sp, if (falta <= 15) C.naranja else C.suave)
                    }
                    Linea("${destino.nombre} a las ${proxima.llegada.format(HM)} · ${proxima.minutos} min" +
                        (if (proxima.via.isNotBlank()) " por ${proxima.via}" else ""), 14.sp, C.suave)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val dgt = e.datos.trafico.valor.orEmpty()
        val crtm = e.datos.consorcio.valor.orEmpty()
        val renfe = e.datos.cercanias.valor.orEmpty()
        val hay = dgt.isNotEmpty() || crtm.isNotEmpty() || renfe.any { it.medianaMin > 2 || it.cancelados > 0 }
        val comprobado = e.datos.trafico.valor != null || e.datos.consorcio.valor != null || e.datos.cercanias.valor != null
        if (!hay && comprobado) FilaPunto(C.verde, "Sin incidencias en tu trayecto", 15.sp)
        dgt.take(3).forEach { FilaPunto(if (it.prioridad <= 1) C.rojo else C.naranja, it.texto(), 14.sp) }
        crtm.take(2).forEach { FilaPunto(C.naranja, it.mostrar(), 14.sp) }
        renfe.forEach { r ->
            val col = when { r.medianaMin <= 2 && r.cancelados == 0 -> C.verde; r.medianaMin <= 5 -> C.amarillo; else -> C.rojo }
            FilaPunto(col, r.texto().removePrefix("🚆 "), 14.sp)
        }
        if (renfe.isNotEmpty()) Linea("Datos: Renfe (CC BY 4.0)", 10.sp, C.tenue)
        listOf(e.datos.trafico, e.datos.consorcio).firstOrNull { it.error != null && it.valor == null }?.let {
            Linea("Incidencias no disponibles: ${it.error}", 12.sp, C.tenue)
        }
    }
}

// ---------------------------------------------------------------- Agenda

@Composable
fun TarjetaAgenda(e: PanelEstado, ahora: LocalDateTime, modifier: Modifier = Modifier) {
    val a = e.datos.agenda.valor
    Tarjeta("Agenda", modifier, "📅") {
        when {
            a == null -> Linea("Cargando…", 15.sp, C.suave)
            a.sinPermiso -> Linea("Falta el permiso de calendario: mantén pulsado el reloj → Permisos", 14.sp, C.naranja, maxLineas = 3)
            a.sinCalendarios -> Linea("Añade tu cuenta de Google en la tablet (Ajustes → Cuentas) para ver tu agenda", 14.sp, C.suave, maxLineas = 3)
            else -> {
                a.proximoExamen?.let { ex ->
                    val d = a.diasHastaExamen() ?: 0L
                    if (d <= 45) {
                        Row(
                            Modifier.fillMaxWidth().background(Color(0xFF2A1F3D), RoundedCornerShape(12.dp)).padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (d == 0L) "HOY" else "$d", fontSize = if (d == 0L) 26.sp else 38.sp, fontWeight = FontWeight.Bold, color = C.violeta)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Linea(ex.titulo, 16.sp, C.texto, FontWeight.Medium)
                                Linea(if (d == 0L) "¡Mucho ánimo!" else if (d == 1L) "mañana · " + ex.inicio.format(HM) else "días · " + ex.inicio.format(DateTimeFormatter.ofPattern("EEEE d MMM", ES)), 13.sp, C.suave)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
                val hoy = a.hoy.filter { it.todoElDia || it.fin.isAfter(ahora) }
                val tarde = ahora.hour >= 18
                if (hoy.isEmpty() && !tarde) Linea("Nada más hoy", 15.sp, C.suave)
                hoy.take(5).forEach { ev ->
                    val hora = if (ev.todoElDia) "Todo el día" else ev.inicio.format(HM)
                    FilaPunto(Color(ev.color or 0xFF000000.toInt()), "${if (ev.esCumple) "🎂 " else ""}$hora  ${ev.titulo}", 15.sp, maxLineas = 1)
                }
                if (tarde || hoy.size < 2) {
                    if (a.manana.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Linea("MAÑANA", 12.sp, C.tenue, FontWeight.SemiBold)
                        a.manana.take(4).forEach { ev ->
                            val hora = if (ev.todoElDia) "Todo el día" else ev.inicio.format(HM)
                            FilaPunto(Color(ev.color or 0xFF000000.toInt()), "${if (ev.esCumple) "🎂 " else ""}$hora  ${ev.titulo}", 14.sp, C.suave, maxLineas = 1)
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Cosas pequeñas

@Composable
fun TarjetaCosas(e: PanelEstado, ahora: LocalDateTime, modifier: Modifier = Modifier) {
    val hoyStr = ahora.toLocalDate().toString()
    val recordatorios = e.config.recordatorios.filter { it.dia.isBlank() || it.dia == hoyStr }
    val fest = proximoFestivo(ahora.toLocalDate())
    Tarjeta("No te olvides", modifier, "📌") {
        if (e.llamadasPerdidas.isNotEmpty()) {
            e.llamadasPerdidas.takeLast(3).forEach {
                FilaPunto(C.rojo, "📞 Llamada perdida de ${it.nombre.ifBlank { it.numero }} · ${horaDe(it.hora)}", 15.sp)
            }
        }
        if (BuildConfig.V2) {
            e.noche?.let { n ->
                val msgs = n.mensajes.entries.sortedByDescending { it.value }.take(3).joinToString(" · ") { "${it.key} ${it.value}" }
                if (n.llamadasPerdidas.isNotEmpty() || msgs.isNotBlank()) {
                    Linea("Mientras dormías", 12.sp, C.tenue, FontWeight.SemiBold)
                    if (n.llamadasPerdidas.isNotEmpty()) FilaPunto(C.rojo, "📞 " + n.llamadasPerdidas.joinToString(", "), 14.sp)
                    if (msgs.isNotBlank()) FilaPunto(C.azul, "💬 $msgs", 14.sp)
                }
            }
            e.movil?.let { m ->
                if (System.currentTimeMillis() - m.hora < 3 * 3_600_000L && m.bateria >= 0) {
                    val col = if (m.bateria < 25 && !m.cargando) C.naranja else C.suave
                    FilaPunto(col, "📱 Móvil ${m.bateria} %" + if (m.cargando) " · cargando" else if (m.bateria < 25) " · ¡ponlo a cargar!" else "", 14.sp)
                }
            }
        }
        recordatorios.take(5).forEach { FilaPunto(C.amarillo, it.texto, 15.sp) }
        if (recordatorios.isEmpty() && e.llamadasPerdidas.isEmpty()) Linea("Nada pendiente (añade recordatorios desde el móvil)", 14.sp, C.tenue)
        fest?.let { f ->
            Spacer(Modifier.height(6.dp))
            val cuando = when (f.dias) { 0L -> "Hoy es festivo"; 1L -> "Mañana es festivo"; else -> "Faltan ${f.dias} días" }
            Linea("🎉 ${f.festivo.nombre} · ${f.festivo.fecha.format(DateTimeFormatter.ofPattern("EEE d MMM", ES))}", 14.sp, C.suave)
            Linea(cuando + (f.puente?.let { " · $it" } ?: ""), 13.sp, C.tenue)
        }
        if (BuildConfig.V2) {
            e.datos.efemerides.valor?.firstOrNull()?.let {
                Spacer(Modifier.height(6.dp))
                Linea("TAL DÍA COMO HOY", 12.sp, C.tenue, FontWeight.SemiBold)
                Linea(it, 13.sp, C.suave, maxLineas = 3)
            }
        }
    }
}

private fun horaDe(ms: Long): String =
    java.text.SimpleDateFormat("HH:mm", ES).format(java.util.Date(ms))

// ---------------------------------------------------------------- Mercados

@Composable
fun TarjetaMercados(e: PanelEstado, modifier: Modifier = Modifier) {
    val s = e.datos.mercados
    val m = s.valor
    Tarjeta("Mercados", modifier, "📈", derecha = pie(s)) {
        if (m == null) { Linea(if (s.error != null) "Sin datos de mercados" else "Cargando…", 14.sp, C.suave); return@Tarjeta }
        m.finanzas?.let { f ->
            if (f.titular.isNotBlank()) Linea(f.titular, 15.sp, C.texto, FontWeight.Medium, maxLineas = 2)
            f.fondos.take(2).forEach { fo ->
                fo.cambioPct?.let { pct ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Linea(fo.nombre, 13.sp, C.suave, maxLineas = 1, modifier = Modifier.weight(1f))
                        Text(signo(pct), fontSize = 14.sp, color = colorCambio(pct), fontWeight = FontWeight.Medium)
                    }
                    val porque = (if (pct >= 0) fo.suben else fo.bajan).take(2)
                    if (porque.isNotEmpty()) Linea((if (pct >= 0) "Tiran: " else "Lastran: ") + porque.joinToString(", "), 12.sp, C.tenue, maxLineas = 1)
                }
            }
            f.atencion.firstOrNull()?.let { Linea("⚠️ $it", 12.sp, C.amarillo, maxLineas = 2) }
            Spacer(Modifier.height(6.dp))
        }
        m.errorFinanzas?.let { Linea(it, 12.sp, C.tenue) }
        m.indices.take(if (m.finanzas != null) 4 else 6).forEach { i ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 1.dp)) {
                Linea(i.nombre, 14.sp, C.texto, maxLineas = 1, modifier = Modifier.weight(1f))
                MiniGrafico(i.puntos, colorCambio(i.cambioPct), Modifier.width(54.dp).height(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(signo(i.cambioPct), fontSize = 14.sp, color = colorCambio(i.cambioPct), modifier = Modifier.width(72.dp))
            }
        }
    }
}

// ---------------------------------------------------------------- Aire y polen

@Composable
fun TarjetaAire(e: PanelEstado, modifier: Modifier = Modifier) {
    val s = e.datos.aire
    val a = s.valor
    Tarjeta("Aire y polen", modifier, "🍃", derecha = pie(s)) {
        if (a == null) { Linea(if (s.error != null) "Sin datos de calidad del aire" else "Cargando…", 14.sp, C.suave); return@Tarjeta }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Punto(Color(colorCalidad(a.icaMaxHoy)), 14.dp)
            Spacer(Modifier.width(8.dp))
            Linea("Calidad del aire: ${calidadTexto(a.icaMaxHoy).lowercase(ES)}", 16.sp)
        }
        Linea("NO₂ ${Math.round(a.no2)} µg/m³ (máx. hoy ${Math.round(a.no2MaxHoy)}) · PM2,5 ${Math.round(a.pm25)}", 12.sp, C.tenue)
        a.avisoNo2?.let { Linea(it, 13.sp, C.naranja, maxLineas = 2) }
        val polen = a.polenAlto
        if (polen.isEmpty()) Linea("Polen: bajo", 14.sp, C.suave)
        else polen.take(3).forEach {
            FilaPunto(if (it.maximo >= 50) C.naranja else C.amarillo, "Polen de ${it.nombre.lowercase(ES)}: ${it.nivel}", 14.sp)
        }
    }
}

// ---------------------------------------------------------------- Vivienda

@Composable
fun TarjetaVpo(e: PanelEstado, modifier: Modifier = Modifier) {
    val s = e.datos.vpo
    val v = s.valor
    Tarjeta("Vivienda protegida", modifier, "🏠", derecha = if (v != null && v.nuevas > 0) "${v.nuevas} nuevas" else pie(s),
        colorDerecha = if (v != null && v.nuevas > 0) C.verde else C.tenue) {
        if (v == null) { Linea(if (s.error != null) "Sin datos de VPO" else "Cargando…", 14.sp, C.suave); return@Tarjeta }
        Linea("${v.abiertas} promociones abiertas · ${v.enPresupuesto} en tu presupuesto", 14.sp, C.suave)
        v.cercanas.take(2).forEach { p ->
            FilaPunto(C.verde, "${p.nombre} · ${p.zona.substringBefore(" · ")} · ${String.format(ES, "%.0f", p.km)} km" +
                (p.desde?.let { " · desde ${String.format(ES, "%,.0f", it)} €" } ?: ""), 13.sp, maxLineas = 1)
        }
        v.noticias.filter { it.nueva }.ifEmpty { v.noticias }.take(2).forEach { n ->
            FilaPunto(if (n.nueva) C.azul else C.tenue, (if (n.nueva) "🆕 " else "") + n.titulo, 13.sp, if (n.nueva) C.texto else C.suave)
        }
    }
}

// ---------------------------------------------------------------- Luz (v2)

@Composable
fun TarjetaLuz(e: PanelEstado, ahora: LocalDateTime, modifier: Modifier = Modifier) {
    val s = e.datos.luz
    val l = s.valor ?: return
    Tarjeta("Precio de la luz", modifier, "💡", derecha = pie(s)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            l.ahora?.let { Text(String.format(ES, "%.3f €/kWh", it), fontSize = 18.sp, color = C.texto) }
            Spacer(Modifier.width(10.dp))
            MiniGrafico(l.horas.values.toList(), C.amarillo, Modifier.weight(1f).height(26.dp))
        }
        l.mejorTramo3h?.let { Linea("Más barata: de ${it} a ${it + 3} h (lavadora, lavavajillas…)", 13.sp, C.verde) }
        l.maximo?.let { Linea("Más cara: ${it.first} h", 12.sp, C.tenue) }
    }
}

// ---------------------------------------------------------------- Claude

@Composable
fun BarraClaude(e: PanelEstado, ahora: Long) {
    val c = e.claude
    if (c.estado == "inactivo") return
    val (color, estado) = when (c.estado) {
        "esperando" -> C.naranja to "NECESITA TU ACCIÓN"
        "terminado" -> C.verde to "terminado"
        "error" -> C.rojo to "error"
        else -> C.violeta to "trabajando"
    }
    val min = if (c.inicio > 0) (ahora - c.inicio) / 60_000L else 0L
    Row(
        Modifier.fillMaxWidth().background(C.tarjeta, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Punto(color, 12.dp)
        Spacer(Modifier.width(10.dp))
        Text("Claude · $estado", fontSize = 16.sp, color = color, fontWeight = FontWeight.SemiBold)
        if (c.proyecto.isNotBlank()) Text("  ${c.proyecto}", fontSize = 14.sp, color = C.suave)
        Spacer(Modifier.width(12.dp))
        Linea(listOf(c.tarea, c.detalle).filter { it.isNotBlank() }.joinToString(" — "), 14.sp, C.texto, maxLineas = 1, modifier = Modifier.weight(1f))
        Text(buildString {
            if (min > 0) append("${min / 60}h ${min % 60}min".removePrefix("0h "))
            if (c.pasos > 0) append(" · ${c.pasos} pasos")
            if (c.uso.isNotBlank()) append(" · ${c.uso}")
        }, fontSize = 13.sp, color = C.suave)
    }
}

/** Primera configuración: cómo conectar el móvil. */
@Composable
fun TarjetaBienvenida(e: PanelEstado, modifier: Modifier = Modifier) {
    Tarjeta("Primeros pasos", modifier, "👋") {
        Linea("Instala la app «Panel móvil» en tu móvil (módulo movil del proyecto) y abre la app con la misma wifi.", 15.sp, maxLineas = 3)
        Linea("La tablet se anuncia sola. Si no la encuentra, escribe esta dirección en el móvil: ${e.ip.ifBlank { "(sin wifi)" }}:${BuildConfig.PUERTO}", 14.sp, C.azul, maxLineas = 3)
        Linea("Mientras tanto, el panel usa valores por defecto (Pinar de Chamartín → Getafe) y la alarma no suena.", 13.sp, C.suave, maxLineas = 3)
    }
}

fun fechaLarga(d: LocalDate): String =
    d.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES)).replaceFirstChar { it.titlecase(ES) }

fun horaCorta(min: Int) = horaTexto(min)
