package com.tabletcontrol.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import com.tabletcontrol.datos.Momento
import com.tabletcontrol.datos.calidadTexto
import com.tabletcontrol.datos.colorCalidad
import com.tabletcontrol.datos.emojiTiempo
import com.tabletcontrol.datos.esDeNoche
import com.tabletcontrol.datos.grados
import com.tabletcontrol.datos.momentoMercado
import com.tabletcontrol.datos.planRopa
import com.tabletcontrol.datos.proximoFestivo
import com.tabletcontrol.datos.texto
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ES = Locale.forLanguageTag("es-ES")
private val HM = DateTimeFormatter.ofPattern("HH:mm")

// ---------------------------------------------------------------- Qué ponerse

@Composable
fun TarjetaRopa(e: PanelEstado, ahora: LocalDateTime, modifier: Modifier = Modifier) {
    val s = e.datos.tiempo
    val t = s.valor
    val plan = t?.let { planRopa(e.config, it, ahora) }
    Tarjeta(if (plan?.paraCuando == "Mañana") "Qué ponerte mañana" else "Qué ponerte hoy", "👕", C.ropa, modifier, derecha = pie(s)) {
        if (t == null || plan == null) {
            Linea(if (s.error != null) "No se pudo cargar el tiempo. Se reintenta solo." else "Cargando el tiempo…", T.normal, C.suave, maxLineas = 2)
            return@Tarjeta
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            (plan.prendas + plan.extras).forEach { p ->
                IconoPrenda(p.icono, Color(p.color), 40.dp)
                Spacer(Modifier.width(2.dp))
            }
        }
        Separador(4.dp)
        Linea(plan.resumen, T.destacado, C.texto, FontWeight.SemiBold, maxLineas = 2)
        plan.consejo?.let { Linea("💡 $it", T.pequeno, C.amarillo, maxLineas = 2) }
        plan.tramos.take(2).forEach { Linea(it.texto(e.config.umbralLluvia), T.pequeno, C.suave) }
        plan.notas.take(2).forEach { Linea(it, T.pequeno, C.amarillo) }
        // Próximas horas
        val prox = t.casa.horas.filter { !it.t.isBefore(ahora.withMinute(0)) }.filterIndexed { i, _ -> i % 2 == 0 }.drop(1).take(7)
        if (prox.isNotEmpty()) {
            Separador(6.dp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                prox.forEach { x ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${x.t.hour}h", fontSize = T.mini, color = C.tenue)
                        Text(emojiTiempo(x.codigo, esDeNoche(t.casa, x.t)), fontSize = 16.sp)
                        Text(grados(x.temp), fontSize = T.pequeno, color = C.texto)
                        Text(if (x.lluvia >= 30) "${x.lluvia}%" else " ", fontSize = 10.sp, color = C.azul)
                    }
                }
            }
        }
        if (BuildConfig.V2) {
            val dias = t.casa.dias.filter { it.fecha.isAfter(ahora.toLocalDate()) }.take(5)
            if (dias.isNotEmpty()) {
                Separador(4.dp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    dias.forEach { d ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(d.fecha.format(DateTimeFormatter.ofPattern("EEE", ES)), fontSize = T.mini, color = C.tenue)
                            Text(emojiTiempo(d.codigo), fontSize = 14.sp)
                            Text("${grados(d.min)}/${grados(d.max)}", fontSize = 10.sp, color = C.suave)
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Salida e incidencias

@Composable
fun TarjetaSalida(e: PanelEstado, ahora: LocalDateTime, modifier: Modifier = Modifier) {
    val cfg = e.config
    val rutas = e.datos.rutas.valor.orEmpty()
    val proxima = rutas.values.filter { it.llegada?.isAfter(ahora) == true }.minByOrNull { it.llegada!! }
    val destino = proxima?.let { p -> cfg.destinos.firstOrNull { it.id == p.destinoId } }
    Tarjeta("Cuándo salir", "🧭", C.salida, modifier, derecha = pie(e.datos.rutas)) {
        if (proxima == null || destino == null) {
            Linea(if (cfg.destinos.isEmpty()) "Añade tus destinos desde el móvil" else "Calculando el trayecto…", T.normal, C.suave)
        } else {
            val salida = proxima.salida
            val llegada = proxima.llegada!!
            val diaTexto = when (llegada.toLocalDate()) {
                ahora.toLocalDate() -> ""
                ahora.toLocalDate().plusDays(1) -> "Mañana "
                else -> llegada.format(DateTimeFormatter.ofPattern("EEEE ", ES))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(destino.modo.emoji, fontSize = 26.sp)
                Spacer(Modifier.width(8.dp))
                Column {
                    if (salida != null) {
                        val falta = java.time.Duration.between(ahora, salida).toMinutes()
                        val urgente = falta in 0..15 && diaTexto.isEmpty()
                        Linea("${diaTexto}sal a las ${salida.format(HM)}".replaceFirstChar { it.uppercase() }, 20.sp, if (urgente) C.naranja else C.texto, FontWeight.SemiBold)
                        if (falta in 0..120 && diaTexto.isEmpty()) Linea("dentro de $falta min", T.pequeno, if (urgente) C.naranja else C.suave)
                    }
                    Linea("${destino.nombre} a las ${llegada.format(HM)} · ${proxima.minutos} min" +
                        (if (proxima.via.isNotBlank()) " por ${proxima.via}" else ""), T.pequeno, C.suave)
                }
            }
        }
        Separador()
        val dgt = e.datos.trafico.valor.orEmpty()
        val crtm = e.datos.consorcio.valor.orEmpty()
        val renfe = e.datos.cercanias.valor.orEmpty()
        val hay = dgt.isNotEmpty() || crtm.isNotEmpty() || renfe.any { it.medianaMin > 2 || it.cancelados > 0 }
        val comprobado = e.datos.trafico.valor != null || e.datos.consorcio.valor != null || e.datos.cercanias.valor != null
        if (!hay && comprobado) FilaPunto(C.verde, "Sin problemas en tu camino", T.normal)
        dgt.take(3).forEach { FilaPunto(if (it.prioridad <= 1) C.rojo else C.naranja, it.texto(), T.pequeno) }
        crtm.take(2).forEach { FilaPunto(C.naranja, it.mostrar(), T.pequeno) }
        renfe.forEach { r ->
            val col = when { r.medianaMin <= 2 && r.cancelados == 0 -> C.verde; r.medianaMin <= 5 -> C.amarillo; else -> C.rojo }
            FilaPunto(col, r.texto().removePrefix("🚆 "), T.pequeno)
        }
    }
}

// ---------------------------------------------------------------- Agenda

@Composable
fun TarjetaAgenda(e: PanelEstado, ahora: LocalDateTime, modifier: Modifier = Modifier) {
    val a = e.datos.agenda.valor
    Tarjeta("Agenda", "📅", C.agenda, modifier) {
        when {
            a == null -> Linea("Cargando…", T.normal, C.suave)
            a.sinPermiso -> Linea("Falta el permiso del calendario (mantén pulsado el reloj → Permisos)", T.pequeno, C.naranja, maxLineas = 3)
            a.sinCalendarios -> Linea("Para ver tu agenda, añade tu cuenta de Google en la tablet (Ajustes → Cuentas)", T.pequeno, C.suave, maxLineas = 3)
            else -> {
                a.proximoExamen?.let { ex ->
                    val d = a.diasHastaExamen() ?: 0L
                    if (d <= 45) {
                        Caja(color = Color(0xFF2A2140)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(if (d == 0L) "HOY" else "$d", fontSize = if (d == 0L) 20.sp else 30.sp, fontWeight = FontWeight.Bold, color = C.violeta)
                                Spacer(Modifier.width(9.dp))
                                Column(Modifier.weight(1f)) {
                                    Linea(ex.titulo, T.normal, C.texto, FontWeight.Medium)
                                    Linea(when (d) { 0L -> "¡Mucho ánimo!"; 1L -> "día · mañana a las " + ex.inicio.format(HM); else -> "días · " + ex.inicio.format(DateTimeFormatter.ofPattern("EEEE d MMM", ES)) }, T.pequeno, C.suave)
                                }
                            }
                        }
                        Separador()
                    }
                }
                val hoy = a.hoy.filter { it.todoElDia || it.fin.isAfter(ahora) }
                val tarde = ahora.hour >= 18
                if (hoy.isEmpty() && !tarde) Linea("Nada más para hoy", T.normal, C.suave)
                hoy.take(4).forEach { ev ->
                    val hora = if (ev.todoElDia) "Todo el día" else ev.inicio.format(HM)
                    FilaPunto(Color(ev.color or 0xFF000000.toInt()), "${if (ev.esCumple) "🎂 " else ""}$hora  ${ev.titulo}", T.normal)
                }
                if ((tarde || hoy.size < 2) && a.manana.isNotEmpty()) {
                    Separador(4.dp)
                    Linea("MAÑANA", T.mini, C.tenue, FontWeight.Bold)
                    a.manana.take(3).forEach { ev ->
                        val hora = if (ev.todoElDia) "Todo el día" else ev.inicio.format(HM)
                        FilaPunto(Color(ev.color or 0xFF000000.toInt()), "${if (ev.esCumple) "🎂 " else ""}$hora  ${ev.titulo}", T.pequeno, C.suave)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- No te olvides

@Composable
fun TarjetaCosas(e: PanelEstado, ahora: LocalDateTime, modifier: Modifier = Modifier) {
    val hoyStr = ahora.toLocalDate().toString()
    val mananaStr = ahora.toLocalDate().plusDays(1).toString()
    val recordatorios = e.config.recordatorios.filter { it.dia.isBlank() || it.dia == hoyStr || (ahora.hour >= 20 && it.dia == mananaStr) }
    val fest = proximoFestivo(ahora.toLocalDate())
    Tarjeta("No te olvides", "📌", C.cosas, modifier) {
        e.llamadasPerdidas.takeLast(2).forEach {
            FilaPunto(C.rojo, "📞 Perdida: ${it.nombre.ifBlank { it.numero.ifBlank { "número oculto" } }} · ${horaDe(it.hora)}", T.normal)
        }
        if (BuildConfig.V2) {
            e.noche?.let { n ->
                val msgs = n.mensajes.entries.sortedByDescending { it.value }.take(3).joinToString(" · ") { "${it.key} ${it.value}" }
                if (n.llamadasPerdidas.isNotEmpty()) FilaPunto(C.rojo, "📞 Esta noche: " + n.llamadasPerdidas.joinToString(", "), T.pequeno)
                if (msgs.isNotBlank()) FilaPunto(C.azul, "💬 Esta noche: $msgs", T.pequeno)
            }
            e.movil?.let { m ->
                if (System.currentTimeMillis() - m.hora < 3 * 3_600_000L && m.bateria >= 0 && (m.bateria < 30 || ahora.hour >= 21)) {
                    val col = if (m.bateria < 25 && !m.cargando) C.naranja else C.suave
                    FilaPunto(col, "📱 Móvil ${m.bateria} %" + if (m.cargando) " · cargando" else if (m.bateria < 25) " · ¡ponlo a cargar!" else "", T.pequeno)
                }
            }
        }
        recordatorios.take(4).forEach { r ->
            FilaPunto(C.amarillo, (if (r.dia == mananaStr) "Mañana: " else "") + r.texto, T.normal)
        }
        if (recordatorios.isEmpty() && e.llamadasPerdidas.isEmpty()) Linea("Nada pendiente", T.normal, C.tenue)
        fest?.let { f ->
            Separador(4.dp)
            val cuando = when (f.dias) { 0L -> "hoy"; 1L -> "mañana"; else -> "en ${f.dias} días" }
            Linea("🎉 Festivo $cuando: ${f.festivo.nombre}" + (f.puente?.let { " · $it" } ?: ""), T.pequeno, C.suave)
        }
        if (BuildConfig.V2) {
            e.datos.efemerides.valor?.firstOrNull()?.let {
                Separador(4.dp)
                Linea("📜 $it", T.pequeno, C.tenue, maxLineas = 2)
            }
        }
    }
}

private fun horaDe(ms: Long): String = java.text.SimpleDateFormat("HH:mm", ES).format(java.util.Date(ms))

// ---------------------------------------------------------------- Finanzas

@Composable
fun TarjetaFinanzas(e: PanelEstado, ahora: LocalDateTime, modifier: Modifier = Modifier) {
    val s = e.datos.mercados
    val m = s.valor
    val momento = momentoMercado(ahora)
    Tarjeta(momento.titulo, "📈", C.dinero, modifier, derecha = pie(s)) {
        if (m == null) { Linea(if (s.error != null) "Sin datos de mercados ahora" else "Cargando…", T.normal, C.suave); return@Tarjeta }
        val f = m.finanzas
        fun ind(sim: String) = m.indices.firstOrNull { it.simbolo == sim }
        val hoy = ahora.toLocalDate()
        when (momento) {
            Momento.AVANCE -> {
                if (f != null && f.fecha == hoy.toString() && f.titular.isNotBlank()) {
                    Linea(f.titular, T.normal, C.texto, FontWeight.SemiBold, maxLineas = 2)
                    if (f.mercado.isNotBlank()) Linea(f.mercado, T.pequeno, C.suave, maxLineas = 2)
                    Separador(4.dp)
                }
                FilaIndices(listOfNotNull(ind("ES=F"), ind("^N225"), ind("EURUSD=X")))
                f?.valores?.filter { it.prePct != null }?.sortedByDescending { kotlin.math.abs(it.prePct!!) }?.take(3)?.forEach { v ->
                    FilaValor(v.nombre, v.prePct, "antes de abrir")
                }
                f?.agenda?.firstOrNull()?.let { Linea("📅 $it", T.pequeno, C.suave) }
                f?.atencion?.firstOrNull()?.let { Linea("⚠️ $it", T.pequeno, C.amarillo, maxLineas = 2) }
            }
            Momento.SESION -> {
                // EE. UU. abre a las 15:30 (hora de Madrid): antes se sigue Europa
                val principal = if (ahora.hour * 60 + ahora.minute >= 15 * 60 + 30) ind("^GSPC") else ind("^STOXX50E") ?: ind("^IBEX")
                principal?.let { p ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.width(118.dp)) {
                            Linea(p.nombre, T.pequeno, C.suave)
                            Text(signo(p.cambioPct), fontSize = 22.sp, color = colorCambio(p.cambioPct), fontWeight = FontWeight.SemiBold)
                        }
                        MiniGrafico(p.puntos, colorCambio(p.cambioPct), Modifier.weight(1f).height(46.dp), base = p.cierreAnterior, relleno = true)
                    }
                    Separador(4.dp)
                }
                f?.fondos?.take(2)?.forEach { fo -> FilaValor("🏦 " + fo.nombre, fo.cambioPct, fo.titular.ifBlank { null }) }
                val directo = m.directo.values.sortedByDescending { kotlin.math.abs(it.cambioPct) }.take(3)
                directo.forEach { v -> FilaValor(v.nombre, v.cambioPct, null) }
                FilaIndices(listOfNotNull(ind("^IBEX"), ind("^IXIC"), ind("EURUSD=X")).filter { it != principal })
            }
            Momento.CIERRE -> {
                f?.fondos?.take(2)?.forEach { fo ->
                    FilaValor("🏦 " + fo.nombre, fo.cambioPct, null)
                    if (fo.titular.isNotBlank()) Linea(fo.titular, T.pequeno, C.suave, maxLineas = 2)
                    val porque = (if ((fo.cambioPct ?: 0.0) >= 0) fo.suben else fo.bajan).take(3)
                    if (porque.isNotEmpty()) Linea((if ((fo.cambioPct ?: 0.0) >= 0) "Tiran: " else "Lastran: ") + porque.joinToString(", "), T.mini, C.tenue)
                }
                FilaIndices(listOfNotNull(ind("^GSPC"), ind("^IBEX"), ind("^IXIC")))
                f?.valores?.filter { it.hoyPct != null }?.sortedByDescending { kotlin.math.abs(it.hoyPct!!) }?.take(3)?.forEach { v ->
                    FilaValor(v.nombre, v.hoyPct, v.postPct?.let { "después del cierre " + signo(it) })
                }
                val manana = hoy.plusDays(1).toString()
                f?.valores?.filter { it.resultados == manana || it.resultados == hoy.toString() }?.take(2)?.forEach { v ->
                    Linea("📅 ${v.nombre} presenta resultados ${if (v.resultados == manana) "mañana" else "hoy"}", T.pequeno, C.amarillo)
                }
                f?.fondos?.firstOrNull()?.vigilar?.firstOrNull()?.let { Linea("👀 Vigilar: $it", T.pequeno, C.suave, maxLineas = 2) }
            }
        }
        if (f == null) {
            val aviso = m.errorFinanzas ?: if (e.config.claveFinanzas.isBlank()) "Pon tu clave de finanzas en el móvil para ver tus fondos" else ""
            if (aviso.isNotBlank()) { Separador(4.dp); Linea(aviso, T.mini, C.tenue, maxLineas = 2) }
        }
    }
}

@Composable
private fun FilaValor(nombre: String, pct: Double?, nota: String?) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 1.dp)) {
        Column(Modifier.weight(1f)) {
            Linea(nombre, T.normal, C.texto)
            if (!nota.isNullOrBlank()) Linea(nota, T.mini, C.tenue)
        }
        Text(signo(pct), fontSize = T.normal, color = colorCambio(pct), fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun FilaIndices(l: List<com.tabletcontrol.datos.Indice>) {
    if (l.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        l.take(3).forEach { i ->
            Column(Modifier.weight(1f)) {
                Linea(i.nombre, T.mini, C.tenue)
                Text(signo(i.cambioPct), fontSize = T.pequeno, color = colorCambio(i.cambioPct), fontWeight = FontWeight.Medium)
            }
        }
    }
}

// ---------------------------------------------------------------- Aire, polen, vivienda (y luz en v2)

@Composable
fun TarjetaEntorno(e: PanelEstado, modifier: Modifier = Modifier) {
    val a = e.datos.aire.valor
    val v = e.datos.vpo.valor
    Tarjeta("Aire, polen y vivienda", "🍃", C.aire, modifier) {
        if (a != null) {
            FilaPunto(Color(colorCalidad(a.icaMaxHoy)), "Aire ${calidadTexto(a.icaMaxHoy).lowercase(ES)}" +
                (a.polenAlto.firstOrNull()?.let { " · polen de ${it.nombre.lowercase(ES)} ${it.nivel}" } ?: " · polen bajo"), T.normal)
            a.avisoNo2?.let { Linea(it, T.pequeno, C.naranja, maxLineas = 2) }
        } else Linea("Calidad del aire: cargando…", T.pequeno, C.tenue)
        if (v != null) {
            Separador(4.dp)
            FilaPunto(if (v.nuevas > 0) C.verde else C.tenue, "🏠 ${v.abiertas} VPO abiertas · ${v.enPresupuesto} en tu presupuesto" + if (v.nuevas > 0) " · ${v.nuevas} noticias nuevas" else "", T.pequeno)
            v.cercanas.firstOrNull()?.let { p ->
                Linea("${p.nombre} · ${String.format(ES, "%.0f", p.km)} km" + (p.desde?.let { " · desde ${String.format(ES, "%,.0f", it)}\u00A0€" } ?: ""), T.mini, C.suave)
            }
            v.noticias.firstOrNull { it.nueva }?.let { Linea("🆕 ${it.titulo}", T.mini, C.texto) }
        }
        if (BuildConfig.V2) {
            e.datos.luz.valor?.let { l ->
                Separador(4.dp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Linea("💡 Luz " + (l.ahora?.let { String.format(ES, "%.3f €/kWh", it) } ?: "") + (l.mejorTramo3h?.let { " · barata de $it a ${it + 3} h" } ?: ""), T.pequeno, C.suave, modifier = Modifier.weight(1f))
                    MiniGrafico(l.horas.values.toList(), C.amarillo, Modifier.width(60.dp).height(16.dp))
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Claude

@Composable
fun BarraClaude(e: PanelEstado, ahora: Long, modifier: Modifier = Modifier) {
    val c = e.claude
    val (color, estado) = when (c.estado) {
        "esperando" -> C.naranja to "te necesita"
        "terminado" -> C.verde to "ha terminado"
        "error" -> C.rojo to "error"
        else -> C.violeta to "trabajando"
    }
    val min = if (c.inicio > 0) (ahora - c.inicio) / 60_000L else 0L
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Punto(color, 9.dp)
        Spacer(Modifier.width(7.dp))
        Text("Claude $estado", fontSize = T.pequeno, color = color, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(8.dp))
        Linea(listOf(c.proyecto, c.tarea).filter { it.isNotBlank() }.joinToString(" · ") +
            (if (min > 0) " · ${if (min >= 60) "${min / 60} h ${min % 60} min" else "$min min"}" else "") +
            (if (c.pasos > 0) " · ${c.pasos} pasos" else ""), T.pequeno, C.suave, modifier = Modifier.weight(1f))
    }
}

fun fechaLarga(d: LocalDate): String =
    d.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES)).replaceFirstChar { it.titlecase(ES) }
