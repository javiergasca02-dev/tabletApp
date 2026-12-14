package com.tabletcontrol.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabletcontrol.PanelEstado
import com.tabletcontrol.datos.AnalisisValor
import com.tabletcontrol.datos.Indice
import com.tabletcontrol.datos.NivelTecnico
import com.tabletcontrol.datos.NoticiaMercado
import com.tabletcontrol.datos.historico
import com.tabletcontrol.datos.resumenCartera
import kotlinx.coroutines.delay
import java.util.Locale

// v3 · Detalle de una acción (como la ficha de finanzas_app) y titulares ampliados

private val ES = Locale.forLanguageTag("es-ES")

private fun accionColor(a: String?) = when (a?.lowercase()) {
    "comprar" -> C.verde
    "vender" -> C.rojo
    "mantener" -> C.azul
    else -> C.suave
}

@Composable
private fun Marco(titulo: String, sub: String, onCerrar: () -> Unit, contenido: @Composable () -> Unit) {
    // Se cierra solo a los 2 minutos
    LaunchedEffect(titulo) { delay(120_000L); onCerrar() }
    Box(Modifier.fillMaxSize().background(Color(0xCC000000)).clickable { onCerrar() }.padding(24.dp)) {
        Column(Modifier.fillMaxSize().background(C.fondo, RoundedCornerShape(26.dp)).clickable(enabled = false) {}.padding(horizontal = 22.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(titulo, fontSize = 26.sp, color = C.texto, fontWeight = FontWeight.SemiBold, maxLines = 2)
                    if (sub.isNotBlank()) Text(sub, fontSize = 15.sp, color = C.suave, maxLines = 2)
                }
                Box(Modifier.size(46.dp).background(C.tarjeta2, CircleShape).clickable { onCerrar() }, contentAlignment = Alignment.Center) {
                    Text("✕", fontSize = 20.sp, color = C.texto)
                }
            }
            Spacer(Modifier.height(10.dp))
            contenido()
        }
    }
}

@Composable
private fun Pestanas(opciones: List<String>, elegida: Int, onElegir: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 10.dp)) {
        opciones.forEachIndexed { i, t ->
            Text(
                t, fontSize = 16.sp, color = if (i == elegida) Color.White else C.texto, fontWeight = FontWeight.Medium,
                modifier = Modifier.background(if (i == elegida) C.dinero else C.tarjeta2, RoundedCornerShape(50)).clickable { onElegir(i) }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun Apartado(t: String) = Text(t, fontSize = 16.sp, color = C.dinero, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))

@Composable
private fun Par(k: String, v: String, color: Color = C.texto) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(k, fontSize = 15.sp, color = C.suave, modifier = Modifier.width(240.dp))
        Text(v, fontSize = 15.sp, color = color, modifier = Modifier.weight(1f))
    }
}

/** Ficha de una acción: resumen con IA, gráfico y análisis técnico, recomendación y noticias. */
@Composable
fun DetalleValor(simbolo: String, e: PanelEstado, onCerrar: () -> Unit) {
    val m = e.datos.mercados.valor
    val f = m?.finanzas
    val an: AnalisisValor? = f?.analisis?.get(simbolo)
        ?: f?.analisis?.values?.firstOrNull { it.simbolo.substringBefore('.') == simbolo.substringBefore('.') }
    val fila = m?.let { resumenCartera(e.config, it) }?.filas?.firstOrNull { it.simbolo == simbolo }
    val nombre = fila?.nombre ?: an?.nombre ?: simbolo
    val sub = listOfNotNull(
        fila?.precio?.let { String.format(ES, "%,.2f %s", it, fila.moneda) },
        fila?.diaPct?.let { "hoy " + signo(it) },
        fila?.valorEur?.let { String.format(ES, "tienes %,.0f\u00A0€", it) },
        fila?.gananciaPct?.let { "total " + signo(it) + (fila.gananciaEur?.let { g -> String.format(ES, " (%+,.0f €)", g) } ?: "") }
    ).joinToString("  ·  ")
    var pestana by remember(simbolo) { mutableStateOf(0) }
    Marco(nombre, sub, onCerrar) {
        Pestanas(listOf("Resumen", "Gráfico", "Recomendación", "Noticias"), pestana) { pestana = it }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            if (an == null && pestana != 1) {
                Vacio("📊", "Sin análisis de $simbolo", "Añádela en finanzas_app para que el servidor la analice")
            } else when (pestana) {
                0 -> ResumenIA(an!!)
                1 -> GraficoTecnico(simbolo, nombre, an)
                2 -> Recomendacion(an!!)
                else -> NoticiasDe(an!!, f?.todas.orEmpty())
            }
        }
    }
}

@Composable
private fun ResumenIA(an: AnalisisValor) {
    if (an.ia.isEmpty()) { Linea("El servidor aún no ha escrito el análisis explicado de esta acción.", T.destacado, C.suave, maxLineas = 3); return }
    an.ia.forEach { (titulo, texto) ->
        if (titulo.isEmpty()) Text(texto, fontSize = 20.sp, color = C.texto, fontWeight = FontWeight.SemiBold)
        else { Apartado(titulo); Text(texto, fontSize = 16.sp, color = C.texto, lineHeight = 22.sp) }
    }
    an.proximosResultados?.let { Apartado("Próximos resultados"); Text(it, fontSize = 16.sp, color = C.amarillo) }
    Spacer(Modifier.height(8.dp))
    Text("Análisis de tu finanzas_app (IA con los datos del servidor). Verifica antes de decidir.", fontSize = 12.sp, color = C.tenue)
}

@Composable
private fun GraficoTecnico(simbolo: String, nombre: String, an: AnalisisValor?) {
    // 6 meses, diario, con soportes (verde) y resistencias (rojo)
    val serie by produceState<Indice?>(null, simbolo) { value = historico(simbolo, nombre, "6mo", "1d") }
    val s = serie
    if (s == null || s.puntos.size < 2) Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) { Text("Cargando el gráfico…", fontSize = 15.sp, color = C.suave) }
    else GraficoNiveles(s.puntos, an?.niveles.orEmpty(), Modifier.fillMaxWidth().height(260.dp))
    Text("Últimos 6 meses · líneas: soportes en verde, resistencias en rojo", fontSize = 12.sp, color = C.tenue)
    if (an == null) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
        an.sesgo?.let { Pastilla("Sesgo $it", when (it) { "alcista" -> C.verde; "bajista" -> C.rojo; else -> C.azul }, T.normal) }
        an.puntuacionTecnica?.let { Pastilla(String.format(ES, "Puntuación %+.1f", it), C.suave, T.normal) }
    }
    if (an.indicadores.isNotEmpty()) { Apartado("Indicadores"); an.indicadores.forEach { (k, v) -> Par(k, v) } }
    if (an.niveles.isNotEmpty()) {
        Apartado("Soportes y resistencias")
        an.niveles.forEach { n ->
            Text((if (n.soporte) "🟢 Soporte " else "🔴 Resistencia ") + String.format(ES, "%.2f", n.precio) +
                " · ${n.toques} toques" + (n.distanciaPct?.let { " · " + signo(it) } ?: ""), fontSize = 15.sp, color = C.texto, fontWeight = FontWeight.Medium)
            if (n.explicacion.isNotBlank()) Text(n.explicacion, fontSize = 13.sp, color = C.suave, modifier = Modifier.padding(bottom = 6.dp))
        }
    }
    Apartado("Patrones identificados")
    if (an.patrones.isEmpty()) Text("Ningún patrón cumple las reglas ahora mismo.", fontSize = 14.sp, color = C.suave)
    an.patrones.forEach { p ->
        Text(p.nombre + (p.confianza?.let { " · confianza $it" } ?: ""), fontSize = 15.sp, color = C.texto, fontWeight = FontWeight.SemiBold)
        if (p.explicacion.isNotBlank()) Text(p.explicacion, fontSize = 13.sp, color = C.suave)
        if (p.porque.isNotBlank()) Text("Por qué: ${p.porque}", fontSize = 13.sp, color = C.azul, modifier = Modifier.padding(bottom = 6.dp))
    }
    if (an.senales.isNotEmpty()) {
        Apartado("Señales técnicas")
        an.senales.take(10).forEach { (w, t) ->
            Row(Modifier.padding(vertical = 2.dp)) {
                Text(String.format(ES, "%+.1f", w), fontSize = 14.sp, color = if (w > 0) C.verde else C.rojo, modifier = Modifier.width(54.dp))
                Text(t, fontSize = 14.sp, color = C.texto)
            }
        }
    }
}

@Composable
private fun GraficoNiveles(puntos: List<Double>, niveles: List<NivelTecnico>, modifier: Modifier) {
    val linea = colorCambio(puntos.last() - puntos.first())
    val verde = C.verde; val rojo = C.rojo; val rejilla = C.borde
    Canvas(modifier.background(C.tarjeta2, RoundedCornerShape(16.dp)).padding(12.dp)) {
        val min = puntos.min(); val max = puntos.max()
        val margen = (max - min) * 0.08
        val lo = min - margen; val hi = max + margen
        fun x(i: Int) = size.width * i / (puntos.size - 1)
        fun y(v: Double) = (size.height * (1 - (v - lo) / (hi - lo))).toFloat()
        for (k in 1..3) drawLine(rejilla, Offset(0f, size.height * k / 4), Offset(size.width, size.height * k / 4), strokeWidth = 1f)
        niveles.filter { it.precio in lo..hi }.forEach { n ->
            drawLine(if (n.soporte) verde else rojo, Offset(0f, y(n.precio)), Offset(size.width, y(n.precio)), strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
        }
        val p = Path()
        puntos.forEachIndexed { i, v -> if (i == 0) p.moveTo(x(i), y(v)) else p.lineTo(x(i), y(v)) }
        val r = Path().apply { addPath(p); lineTo(x(puntos.size - 1), size.height); lineTo(0f, size.height); close() }
        drawPath(r, Brush.verticalGradient(listOf(linea.copy(alpha = 0.3f), Color.Transparent)))
        drawPath(p, linea, style = Stroke(width = 4f))
    }
}

@Composable
private fun Recomendacion(an: AnalisisValor) {
    val accion = an.accion
    if (accion != null) Row(verticalAlignment = Alignment.CenterVertically) {
        Text(accion.uppercase(), fontSize = 24.sp, color = Color.White, fontWeight = FontWeight.Bold,
            modifier = Modifier.background(accionColor(accion), RoundedCornerShape(14.dp)).padding(horizontal = 18.dp, vertical = 8.dp))
        Spacer(Modifier.width(14.dp))
        Text(listOfNotNull(an.puntuacion?.let { String.format(ES, "Puntuación %+.2f", it) }, an.confianza?.let { "confianza $it" }).joinToString(" · "),
            fontSize = 16.sp, color = C.suave)
    }
    if (an.deterioro) { Spacer(Modifier.height(8.dp)); Pastilla("Deterioro detectado: revisa tu tesis", C.rojo, T.normal) }
    if (an.razones.isNotEmpty()) { Apartado("A favor"); an.razones.forEach { Text("✅ $it", fontSize = 15.sp, color = C.texto, modifier = Modifier.padding(vertical = 2.dp)) } }
    if (an.riesgos.isNotEmpty()) { Apartado("En contra / riesgos"); an.riesgos.forEach { Text("⚠️ $it", fontSize = 15.sp, color = C.texto, modifier = Modifier.padding(vertical = 2.dp)) } }
    if (an.fundamentales.isNotEmpty()) { Apartado("Fundamentales"); an.fundamentales.forEach { (k, v) -> Par(k, v) } }
    Spacer(Modifier.height(8.dp))
    Text("No es un consejo de inversión: es la señal que calcula tu finanzas_app con técnico, fundamentales y noticias.", fontSize = 12.sp, color = C.tenue)
}

@Composable
private fun NoticiasDe(an: AnalisisValor, todas: List<NoticiaMercado>) {
    val porId = todas.associateBy { it.id }
    val lista = an.noticias.mapNotNull { porId[it] }.ifEmpty { todas.filter { an.simbolo in it.valores } }
    if (lista.isEmpty()) { Linea("Sin noticias recientes de esta acción.", T.destacado, C.suave); return }
    lista.take(15).forEach { NoticiaAmpliable(it, false) }
}

@Composable
private fun NoticiaAmpliable(n: NoticiaMercado, abiertaAlEmpezar: Boolean) {
    var abierta by remember(n.id) { mutableStateOf(abiertaAlEmpezar) }
    Column(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).background(C.tarjeta2, RoundedCornerShape(14.dp)).clickable { abierta = !abierta }.padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.padding(top = 6.dp).size(9.dp).background(when (n.impacto) { "alto" -> C.rojo; "medio" -> C.naranja; else -> C.suave }, CircleShape))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text((if (n.sinConfirmar) "⚠️ Sin confirmar · " else "") + n.titulo, fontSize = 16.sp, color = C.texto, fontWeight = FontWeight.Medium)
                Text(listOfNotNull(n.valores.takeIf { it.isNotEmpty() }?.joinToString(", "), n.fuente.ifBlank { null },
                    n.impacto.takeIf { it.isNotBlank() }?.let { "impacto $it" }, n.publicada.take(16).replace('T', ' ').ifBlank { null }).joinToString(" · "),
                    fontSize = 12.sp, color = C.suave)
            }
            Text(if (abierta) "▲" else "▼", fontSize = 14.sp, color = C.suave)
        }
        if (abierta) {
            if (n.porque.isNotBlank()) { Spacer(Modifier.height(6.dp)); Text("Por qué importa: ${n.porque}", fontSize = 15.sp, color = C.texto, lineHeight = 21.sp) }
            if (n.verificacion.isNotBlank()) Text("Verificación: ${n.verificacion}", fontSize = 13.sp, color = C.suave, modifier = Modifier.padding(top = 4.dp))
            if (n.aviso.isNotBlank()) Text("⚠️ ${n.aviso}", fontSize = 13.sp, color = C.naranja, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** Titulares importantes, con el elegido abierto. */
@Composable
fun VistaTitulares(idInicial: String, e: PanelEstado, onCerrar: () -> Unit) {
    val noticias = e.datos.mercados.valor?.finanzas?.noticias.orEmpty()
    Marco("Titulares importantes", "Toca uno para ver por qué importa y cómo de confirmado está", onCerrar) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            if (noticias.isEmpty()) Vacio("📰", "Sin titulares ahora")
            noticias.forEach { NoticiaAmpliable(it, it.id == idInicial || it.titulo == idInicial) }
        }
    }
}


// ---------------------------------------------------------------- Histórico de la cartera

/** Ventas con lo ganado, totales por año, posiciones y todas las operaciones. */
@Composable
fun VistaHistorial(e: PanelEstado, onCerrar: () -> Unit) {
    val est = com.tabletcontrol.datos.calcularCartera(e.config.operaciones)
    val r = e.datos.mercados.valor?.let { resumenCartera(e.config, it) }
    var pestana by remember { mutableStateOf(0) }
    fun eur(v: Double?) = v?.let { String.format(ES, "%,.2f\u00A0€", it) } ?: "—"
    fun eurS(v: Double?) = v?.let { (if (it >= 0) "+" else "−") + String.format(ES, "%,.2f\u00A0€", kotlin.math.abs(it)) } ?: "—"
    Marco("Mi cartera", "Sin vender ${eurS(r?.gananciaEur)} · ganado vendiendo ${eurS(est.realizadoTotal)}", onCerrar) {
        Pestanas(listOf("Ventas", "Posiciones", "Operaciones"), pestana) { pestana = it }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            when (pestana) {
                0 -> {
                    if (est.ventas.isEmpty()) Vacio("💰", "Aún no hay ventas", "Apúntalas en el móvil: Mi cartera → − Venta")
                    else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            est.porAnio.forEach { (a, g) ->
                                Column(Modifier.background(colorCambio(g).copy(alpha = 0.14f), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 8.dp)) {
                                    Text(a, fontSize = 13.sp, color = C.suave)
                                    Text(eurS(g), fontSize = 20.sp, color = colorCambio(g), fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        val acum = est.acumulado
                        if (acum.size >= 2) {
                            Apartado("Ganancia acumulada venta a venta")
                            MiniGrafico(listOf(0.0) + acum, colorCambio(acum.last()), Modifier.fillMaxWidth().height(120.dp), base = 0.0, relleno = true)
                        }
                        Apartado("Ventas")
                        est.ventas.forEach { v ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(C.tarjeta2, RoundedCornerShape(12.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(v.nombre, fontSize = 17.sp, color = C.texto, fontWeight = FontWeight.Medium)
                                    Text("${v.fecha} · ${String.format(ES, "%.4f", v.cantidad).trimEnd('0').trimEnd(',')} acciones · costaron ${eur(v.costeEur)} · recibiste ${eur(v.ingresoEur)}", fontSize = 13.sp, color = C.suave)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(eurS(v.gananciaEur), fontSize = 18.sp, color = colorCambio(v.gananciaEur), fontWeight = FontWeight.SemiBold)
                                    Text(signo(v.gananciaPct), fontSize = 13.sp, color = colorCambio(v.gananciaPct))
                                }
                            }
                        }
                    }
                }
                1 -> {
                    val filas = r?.filas.orEmpty()
                    if (filas.isEmpty()) Vacio("💼", "Sin posiciones")
                    filas.forEach { f ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(C.tarjeta2, RoundedCornerShape(12.dp)).clickable { Abierto.historial = false; Abierto.valor = f.simbolo }.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(f.nombre, fontSize = 17.sp, color = C.texto, fontWeight = FontWeight.Medium)
                                Text("invertido ${eur(f.invertidoEur)} · hoy ${signo(f.diaPct)}", fontSize = 13.sp, color = C.suave)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(eur(f.valorEur), fontSize = 18.sp, color = C.texto, fontWeight = FontWeight.SemiBold)
                                Text(eurS(f.gananciaEur) + "  " + signo(f.gananciaPct), fontSize = 13.sp, color = colorCambio(f.gananciaPct))
                            }
                        }
                    }
                }
                else -> {
                    if (e.config.operaciones.isEmpty()) Vacio("🧾", "Sin operaciones")
                    e.config.operaciones.sortedByDescending { it.fecha }.forEach { o ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Pastilla(if (o.compra) "COMPRA" else "VENTA", if (o.compra) C.azul else C.verde, T.pequeno)
                            Spacer(Modifier.width(10.dp))
                            Text("${o.fecha}  ${o.nombre.ifBlank { o.simbolo }}", fontSize = 16.sp, color = C.texto, modifier = Modifier.weight(1f))
                            Text("${String.format(ES, "%.4f", o.cantidad).trimEnd('0').trimEnd(',')} · ${eur(o.importeEur)}", fontSize = 15.sp, color = C.suave)
                        }
                    }
                }
            }
        }
    }
}
