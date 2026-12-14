package com.tabletcontrol.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabletcontrol.MapaVpo
import com.tabletcontrol.PanelEstado
import com.tabletcontrol.datos.Momento
import com.tabletcontrol.datos.emojiTiempo
import com.tabletcontrol.datos.esDeNoche
import com.tabletcontrol.datos.grados
import com.tabletcontrol.datos.momentoMercado
import com.tabletcontrol.datos.planRopa
import com.tabletcontrol.datos.resumenCartera
import com.tabletcontrol.datos.texto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// v3 · Las tres tarjetas grandes del panel: qué ponerte, el mercado y la vivienda con mapa

private val ES = Locale.forLanguageTag("es-ES")

// ---------------------------------------------------------------- Qué ponerte (grande)

@Composable
fun TarjetaRopaGrande(e: PanelEstado, ahora: LocalDateTime, modifier: Modifier = Modifier) {
    val s = e.datos.tiempo
    val t = s.valor
    val plan = t?.let { planRopa(e.config, it, ahora) }
    Tarjeta(if (plan?.paraCuando == "Mañana") "Qué ponerte mañana" else "Qué ponerte hoy", "👕", C.ropa, modifier) {
        if (t == null || plan == null) { Vacio("☁️", if (s.error != null) "No se pudo cargar el tiempo" else "Cargando el tiempo…"); return@Tarjeta }
        // Las prendas, grandes
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            (plan.prendas + plan.extras).forEach { p -> IconoPrenda(p.icono, Color(p.color), 62.dp) }
        }
        Spacer(Modifier.height(8.dp))
        Linea(plan.resumen, 19.sp, C.texto, FontWeight.SemiBold, maxLineas = 3)
        plan.consejo?.let { Spacer(Modifier.height(4.dp)); Linea("💡 $it", T.normal, C.amarillo, maxLineas = 3) }
        Spacer(Modifier.height(6.dp))
        plan.tramos.forEach { FilaPunto(C.ropa, it.texto(e.config.umbralLluvia), T.normal, maxLineas = 2) }
        plan.notas.forEach { FilaPunto(C.amarillo, it, T.pequeno, maxLineas = 2) }
        Separador(8.dp)
        // Las próximas horas
        val prox = t.casa.horas.filter { !it.t.isBefore(ahora.withMinute(0)) }.filterIndexed { i, _ -> i % 2 == 0 }.drop(1).take(6)
        Row(Modifier.fillMaxWidth().background(C.ropa.copy(alpha = 0.12f), RoundedCornerShape(14.dp)).padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            prox.forEach { x ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${x.t.hour}h", fontSize = T.mini, color = C.suave)
                    Text(emojiTiempo(x.codigo, esDeNoche(t.casa, x.t)), fontSize = 18.sp)
                    Text(grados(x.temp), fontSize = T.pequeno, color = C.texto)
                    Text(if (x.lluvia >= 30) "${x.lluvia}%" else " ", fontSize = 10.sp, color = C.azul)
                }
            }
        }
        Separador(8.dp)
        // Los próximos días
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            t.casa.dias.filter { it.fecha.isAfter(ahora.toLocalDate()) }.take(4).forEach { d ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(d.fecha.format(DateTimeFormatter.ofPattern("EEE", ES)), fontSize = T.mini, color = C.suave)
                    Text(emojiTiempo(d.codigo), fontSize = 16.sp)
                    Text("${grados(d.min)}/${grados(d.max)}", fontSize = 11.sp, color = C.texto)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- El mercado (grande)

/** Lo que hay abierto a pantalla completa desde la tarjeta del mercado. */
object Abierto {
    var valor by mutableStateOf<String?>(null)
    var noticia by mutableStateOf<String?>(null)
    var historial by mutableStateOf(false)
}

private fun eur(v: Double?, dec: Int = 0): String = v?.let { String.format(ES, "%,.${dec}f €", it) } ?: "—"
private fun eurSigno(v: Double?): String = v?.let { (if (it >= 0) "+" else "−") + String.format(ES, "%,.0f €", kotlin.math.abs(it)) } ?: "—"
private fun precioTxt(p: Double?, moneda: String) = p?.let { String.format(ES, "%,.2f", it) + when (moneda) { "USD" -> " $"; "EUR" -> " €"; "" -> ""; else -> " $moneda" } } ?: "—"
private fun fechaCorta(iso: String): String = runCatching { java.time.LocalDate.parse(iso.take(10)).format(DateTimeFormatter.ofPattern("EEE d MMM", ES)) }.getOrDefault(iso)

@Composable
fun TarjetaMercadoGrande(e: PanelEstado, ahora: LocalDateTime, modifier: Modifier = Modifier) {
    val s = e.datos.mercados
    val m = s.valor
    val momento = momentoMercado(ahora)
    Tarjeta(if (momento == Momento.SESION) "El mercado hoy" else momento.titulo, "📈", C.dinero, modifier, derecha = pie(s)) {
        if (m == null) { Vacio("📈", if (s.error != null) "Sin datos de mercados ahora" else "Cargando mercados…"); return@Tarjeta }
        val f = m.finanzas
        if (f != null && f.fecha == ahora.toLocalDate().toString() && f.titular.isNotBlank()) Linea(f.titular, T.normal, C.texto, FontWeight.Medium, maxLineas = 2)

        // ---- Tu cartera: valor, hoy y total respecto a lo invertido
        val r = resumenCartera(e.config, m)
        if (r.valorEur != null) {
            Spacer(Modifier.height(5.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Cifra("Valor", eur(r.valorEur), C.texto, Modifier.weight(1f))
                Cifra("Hoy", eurSigno(r.diaEur) + "\n" + signo(r.diaPct), colorCambio(r.diaPct), Modifier.weight(1f))
                Cifra("Total", eurSigno(r.gananciaEur) + "\n" + signo(r.gananciaPct), colorCambio(r.gananciaPct), Modifier.weight(1f))
            }
        }
        // Lo ganado vendiendo este año (toca para ver el histórico)
        if (e.config.operaciones.isNotEmpty()) {
            val g = com.tabletcontrol.datos.calcularCartera(e.config.operaciones).realizadoEn(ahora.year)
            Row(Modifier.fillMaxWidth().clickable { Abierto.historial = true }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("💰 Ganado vendiendo en ${ahora.year}: ", fontSize = T.pequeno, color = C.suave)
                Text(eurSigno(g), fontSize = T.pequeno, color = colorCambio(g), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text("histórico ›", fontSize = T.mini, color = C.azul)
            }
        }
        // ---- Tus acciones: valor, día, respecto a lo invertido y total en €
        if (r.filas.isNotEmpty()) {
            Spacer(Modifier.height(5.dp))
            Row(Modifier.fillMaxWidth()) {
                listOf("ACCIÓN" to 1.25f, "PRECIO" to 0.95f, "DÍA" to 0.7f, "VS INV." to 0.7f, "TOTAL" to 0.85f).forEach { (t, w) ->
                    Text(t, fontSize = 9.sp, color = C.suave, fontWeight = FontWeight.Bold, modifier = Modifier.weight(w), maxLines = 1)
                }
            }
            r.filas.sortedByDescending { it.valorEur ?: 0.0 }.take(6).forEach { fl ->
                Row(
                    Modifier.fillMaxWidth().clickable { Abierto.valor = fl.simbolo }.padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(fl.nombre, fontSize = T.pequeno, color = C.texto, maxLines = 1, modifier = Modifier.weight(1.25f))
                    Text(precioTxt(fl.precio, fl.moneda), fontSize = 11.sp, color = C.suave, maxLines = 1, modifier = Modifier.weight(0.95f))
                    Text(signo(fl.diaPct), fontSize = 11.sp, color = colorCambio(fl.diaPct), fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(0.7f))
                    Text(signo(fl.gananciaPct), fontSize = 11.sp, color = colorCambio(fl.gananciaPct), maxLines = 1, modifier = Modifier.weight(0.7f))
                    Text(eur(fl.valorEur), fontSize = 11.sp, color = C.texto, maxLines = 1, modifier = Modifier.weight(0.85f))
                }
            }
            if (e.config.cartera.isEmpty()) Linea("Pon tu cartera en el móvil (Finanzas) para ver lo invertido y el total", T.mini, C.tenue, maxLineas = 2)
            else Linea("Toca una acción para ver su análisis", T.mini, C.tenue)
        }
        // ---- NVIDIA, la última semana
        m.nvdaSemana?.let { n ->
            Separador(6.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("NVIDIA · 5 días", fontSize = T.pequeno, color = C.texto, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(precioTxt(n.precio, n.moneda), fontSize = 11.sp, color = C.suave)
                Spacer(Modifier.width(6.dp))
                Pastilla(signo(n.cambioPct), colorCambio(n.cambioPct), T.mini)
            }
            MiniGrafico(n.puntos, colorCambio(n.cambioPct), Modifier.fillMaxWidth().height(52.dp).padding(top = 3.dp), base = n.cierreAnterior, relleno = true)
        }
        // ---- De qué estar pendiente
        val eventos = f?.eventos.orEmpty()
        if (eventos.isNotEmpty()) {
            Separador(6.dp)
            Linea("PENDIENTE", T.mini, C.suave, FontWeight.Bold)
            eventos.take(3).forEach { ev ->
                Linea("${ev.icono} " + (if (ev.fecha.isNotBlank()) fechaCorta(ev.fecha) + " · " else "") + ev.texto, T.pequeno, C.texto)
            }
        }
        // ---- Titulares (tocar para ampliar)
        val noticias = f?.noticias.orEmpty()
        if (noticias.isNotEmpty()) {
            Separador(6.dp)
            Linea("TITULARES", T.mini, C.suave, FontWeight.Bold)
            noticias.take(3).forEach { n ->
                Row(Modifier.fillMaxWidth().clickable { Abierto.noticia = n.id.ifBlank { n.titulo } }.padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.padding(top = 5.dp).size(7.dp).background(if (n.impacto == "alto") C.rojo else C.naranja, CircleShape))
                    Spacer(Modifier.width(6.dp))
                    Linea((if (n.sinConfirmar) "⚠️ " else "") + (if (n.valores.isNotEmpty()) n.valores.take(2).joinToString(", ") + ": " else "") + n.titulo,
                        T.pequeno, C.texto, maxLineas = 2)
                }
            }
        }
        if (f == null) m.errorFinanzas?.let { Separador(4.dp); Linea("⚠️ $it", T.pequeno, C.naranja, maxLineas = 2) }
        // Cuándo analizó finanzas_app por última vez (noticias, análisis y eventos salen de ahí)
        f?.generado?.let { g ->
            val min = runCatching { (System.currentTimeMillis() - java.time.OffsetDateTime.parse(g).toInstant().toEpochMilli()) / 60_000L }.getOrNull()
            if (min != null && min > 60) {
                Separador(4.dp)
                Linea("🕒 Análisis de finanzas_app de hace " + (if (min < 1440) "${min / 60} h" else "${min / 1440} días") + " (precios en directo)", T.mini, if (min > 360) C.naranja else C.tenue)
            }
        }
    }
}

@Composable
private fun Cifra(titulo: String, valor: String, color: Color, modifier: Modifier) {
    Column(modifier.background(color.copy(alpha = 0.12f), RoundedCornerShape(10.dp)).padding(horizontal = 7.dp, vertical = 4.dp)) {
        Text(titulo, fontSize = 9.sp, color = C.suave, fontWeight = FontWeight.Bold)
        Text(valor, fontSize = 12.sp, color = color, fontWeight = FontWeight.SemiBold, lineHeight = 14.sp, maxLines = 2)
    }
}

// ---------------------------------------------------------------- Vivienda con mapa (grande)

@Composable
fun TarjetaVpoMapa(e: PanelEstado, modifier: Modifier = Modifier) {
    val v = e.datos.vpo.valor
    Tarjeta("Vivienda protegida", "🏠", C.vivienda, modifier, derecha = if ((v?.nuevasPromos?.size ?: 0) > 0) "${v!!.nuevasPromos.size} nuevas" else "", colorDerecha = C.rojo) {
        if (v == null) { Vacio("🏠", if (e.datos.vpo.error != null) "Sin datos de VPO ahora" else "Cargando promociones…"); return@Tarjeta }
        val venta = v.puntos.count { MapaVpo.marca(it, v.nuevasPromos) == MapaVpo.Marca.VENTA }
        val obra = v.puntos.count { MapaVpo.marca(it, v.nuevasPromos) == MapaVpo.Marca.OBRAS }
        // El mapa
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(14.dp))) {
            val ctx = LocalContext.current
            val dens = LocalDensity.current.density.toDouble()
            val wPx = (maxWidth.value * dens).toInt().coerceIn(200, 1100)
            val hPx = (maxHeight.value * dens).toInt().coerceIn(150, 1100)
            val mapa by produceState<Bitmap?>(null, v.puntos, v.nuevasPromos, wPx, hPx, e.config.casa) {
                value = withContext(Dispatchers.IO) { runCatching { MapaVpo.dibujar(ctx, v.puntos, e.config.casa, v.nuevasPromos, wPx, hPx, dens) }.getOrNull() }
            }
            val b = mapa
            if (b != null) Image(b.asImageBitmap(), "Mapa de VPO", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Box(Modifier.fillMaxSize().background(C.tarjeta2), contentAlignment = Alignment.Center) { Text("Dibujando el mapa…", fontSize = T.pequeno, color = C.suave) }
            Text("© OpenStreetMap", fontSize = 9.sp, color = Color(0xFF555555), modifier = Modifier.align(Alignment.BottomEnd).background(Color(0xB3FFFFFF)).padding(horizontal = 4.dp))
        }
        Spacer(Modifier.height(6.dp))
        // Leyenda
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (v.nuevasPromos.isNotEmpty()) Pastilla("NEW ${v.nuevasPromos.size}", Color(0xFFE53935), T.mini)
            Pastilla("🔑 $venta a la venta", Color(0xFF43A047), T.mini)
            Pastilla("🏗 $obra en obra", Color(0xFFFB8C00), T.mini)
        }
        // Noticias de las nuevas
        val noticias = v.noticias.filter { it.nueva }.ifEmpty { v.noticias.take(1) }
        noticias.take(2).forEach { n ->
            Spacer(Modifier.height(4.dp))
            Linea((if (n.nueva) "🆕 " else "") + n.titulo, T.pequeno, C.texto, FontWeight.Medium, maxLineas = 2)
            if (n.resumen.isNotBlank()) Linea(n.resumen, T.mini, C.suave, maxLineas = 2)
        }
    }
}

// ---------------------------------------------------------------- Qué ponerte mañana (grande, para la noche)

@Composable
fun TarjetaRopaManana(e: PanelEstado, ahora: LocalDateTime, modifier: Modifier = Modifier) {
    val manana = ahora.toLocalDate().plusDays(1)
    val t = e.datos.tiempo.valor
    Tarjeta("Qué ponerte mañana", "👕", C.ropa, modifier) {
        if (t == null) { Vacio("☁️", "Cargando el tiempo de mañana…"); return@Tarjeta }
        val dia = t.casa.dia(manana)
        // El tiempo de mañana, grande
        if (dia != null) Row(
            Modifier.fillMaxWidth().background(C.ropa.copy(alpha = 0.14f), RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EmojiFlotante(emojiTiempo(dia.codigo), 44.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("${grados(dia.min)} / ${grados(dia.max)}", fontSize = 26.sp, color = C.texto, fontWeight = FontWeight.SemiBold)
                Linea(com.tabletcontrol.datos.textoTiempo(dia.codigo) + if (dia.lluvia >= 30) " · lluvia ${dia.lluvia} %" else "", T.normal, C.suave)
            }
        }
        val plan = planRopa(e.config, t, manana.atTime(6, 0))
        if (plan == null) return@Tarjeta
        Spacer(Modifier.height(10.dp))
        // Las prendas, muy grandes, sobre una peana suave
        Row(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, C.ropa.copy(alpha = 0.12f))), RoundedCornerShape(18.dp)).padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
        ) {
            (plan.prendas + plan.extras).forEach { p ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconoPrenda(p.icono, Color(p.color), 70.dp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Linea(plan.resumen, 20.sp, C.texto, FontWeight.SemiBold, maxLineas = 3)
        plan.consejo?.let { Spacer(Modifier.height(4.dp)); Linea("💡 $it", T.normal, C.amarillo, maxLineas = 3) }
        Spacer(Modifier.height(4.dp))
        plan.tramos.forEach { FilaPunto(C.ropa, it.texto(e.config.umbralLluvia), T.normal, maxLineas = 2) }
        plan.notas.forEach { FilaPunto(C.amarillo, it, T.pequeno, maxLineas = 2) }
    }
}
