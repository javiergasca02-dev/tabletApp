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
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

@Composable
fun TarjetaMercadoGrande(e: PanelEstado, ahora: LocalDateTime, modifier: Modifier = Modifier) {
    val s = e.datos.mercados
    val m = s.valor
    val momento = momentoMercado(ahora)
    Tarjeta(if (momento == Momento.SESION) "El mercado hoy" else momento.titulo, "📈", C.dinero, modifier, derecha = pie(s)) {
        if (m == null) { Vacio("📈", if (s.error != null) "Sin datos de mercados ahora" else "Cargando mercados…"); return@Tarjeta }
        val f = m.finanzas
        // Resumen del día (de tu finanzas_app)
        if (f != null && f.fecha == ahora.toLocalDate().toString() && f.titular.isNotBlank()) {
            Linea(f.titular, T.destacado, C.texto, FontWeight.SemiBold, maxLineas = 3)
            Spacer(Modifier.height(4.dp))
        }
        // Índices en una fila
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf("^GSPC", "^IXIC", "^STOXX50E", "^IBEX").mapNotNull { sim -> m.indices.firstOrNull { it.simbolo == sim } }.forEach { i ->
                Column(Modifier.weight(1f).background(colorCambio(i.cambioPct).copy(alpha = 0.14f), RoundedCornerShape(10.dp)).padding(horizontal = 5.dp, vertical = 4.dp)) {
                    Text(i.nombre.replace("Euro Stoxx 50", "Stoxx 50"), fontSize = 10.sp, color = C.suave, maxLines = 1)
                    Text(signo(i.cambioPct), fontSize = 13.sp, color = colorCambio(i.cambioPct), fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
        // NVIDIA, la última semana
        m.nvdaSemana?.let { n ->
            Separador(8.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("NVIDIA · 5 días", fontSize = T.normal, color = C.texto, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(String.format(ES, "%.2f $", n.precio), fontSize = T.pequeno, color = C.suave)
                Spacer(Modifier.width(8.dp))
                Pastilla(signo(n.cambioPct), colorCambio(n.cambioPct))
            }
            MiniGrafico(n.puntos, colorCambio(n.cambioPct), Modifier.fillMaxWidth().height(78.dp).padding(top = 4.dp), base = n.cierreAnterior, relleno = true)
        }
        // Tus acciones a lo largo del día
        val acciones = m.directo.values.sortedByDescending { kotlin.math.abs(it.cambioPct) }
        if (acciones.isNotEmpty()) {
            Separador(6.dp)
            Linea("TUS ACCIONES HOY", T.mini, C.suave, FontWeight.Bold)
            acciones.take(5).forEach { i ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Linea(i.nombre, T.pequeno, C.texto, modifier = Modifier.weight(1f))
                    MiniGrafico(i.puntos, colorCambio(i.cambioPct), Modifier.width(64.dp).height(18.dp), base = i.cierreAnterior)
                    Spacer(Modifier.width(6.dp))
                    Text(signo(i.cambioPct), fontSize = T.pequeno, color = colorCambio(i.cambioPct), fontWeight = FontWeight.SemiBold, modifier = Modifier.width(62.dp), maxLines = 1)
                }
            }
        } else f?.valores?.filter { it.hoyPct != null || it.prePct != null }?.take(5)?.let { vs ->
            if (vs.isNotEmpty()) { Separador(6.dp); Linea("TUS ACCIONES", T.mini, C.suave, FontWeight.Bold) }
            vs.forEach { v -> val p = v.hoyPct ?: v.prePct
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Linea(v.nombre, T.pequeno, C.texto, modifier = Modifier.weight(1f))
                    Text(signo(p), fontSize = T.pequeno, color = colorCambio(p), fontWeight = FontWeight.SemiBold)
                }
            }
        }
        // Noticias importantes
        val noticias = f?.noticias.orEmpty()
        if (noticias.isNotEmpty()) {
            Separador(6.dp)
            Linea("NOTICIAS IMPORTANTES", T.mini, C.suave, FontWeight.Bold)
            noticias.take(3).forEach { n ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.padding(top = 5.dp).size(7.dp).background(if (n.impacto == "alto") C.rojo else C.naranja, CircleShape))
                    Spacer(Modifier.width(6.dp))
                    Linea((if (n.sinConfirmar) "⚠️ Sin confirmar · " else "") + (if (n.valores.isNotEmpty()) n.valores.take(2).joinToString(", ") + ": " else "") + n.titulo,
                        T.pequeno, C.texto, maxLineas = 2)
                }
            }
        }
        if (f == null) m.errorFinanzas?.let { Separador(4.dp); Linea("⚠️ $it", T.pequeno, C.naranja, maxLineas = 2) }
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
