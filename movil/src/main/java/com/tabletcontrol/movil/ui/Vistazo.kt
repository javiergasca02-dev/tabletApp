package com.tabletcontrol.movil.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.tabletcontrol.comun.Alarmas
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.datos.Datos
import com.tabletcontrol.datos.InfoVpo
import com.tabletcontrol.datos.Momento
import com.tabletcontrol.datos.momentoMercado
import com.tabletcontrol.datos.nombreCorto
import com.tabletcontrol.datos.nombreFondo
import com.tabletcontrol.datos.pendientes
import com.tabletcontrol.datos.planRopa
import com.tabletcontrol.datos.resumenCartera
import com.tabletcontrol.datos.serieCartera
import com.tabletcontrol.datos.titularesCortos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// Lo de leer de un vistazo en el móvil: el resumen de arriba, el mercado ordenado como en la tablet y el mapa de VPO.

private val ES = Locale.forLanguageTag("es-ES")
private fun eur(v: Double) = String.format(ES, "%,.0f\u00A0€", v)
private fun eurSigno(v: Double?) = v?.let { (if (it >= 0) "+" else "−") + String.format(ES, "%,.0f\u00A0€", kotlin.math.abs(it)) } ?: "—"
private fun pct1(p: Double?) = p?.let { (if (it >= 0) "+" else "−") + String.format(ES, "%.1f\u00A0%%", kotlin.math.abs(it)) } ?: "—"

/** Una fila grande del resumen: icono, frase y (si se puede tocar) una flecha. */
@Composable
private fun FilaVistazo(icono: String, texto: String, sub: String? = null, color: Color = MaterialTheme.colorScheme.onSurface, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(vertical = 7.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icono.isNotEmpty()) Text(icono, fontSize = 24.sp, modifier = Modifier.width(38.dp))
        Column(Modifier.weight(1f)) {
            Text(texto, style = MaterialTheme.typography.titleMedium, color = color)
            if (!sub.isNullOrBlank()) Hint(sub)
        }
        if (onClick != null) Text("›", fontSize = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Lo primero que se ve al abrir: una frase por cosa, para hacerte a la idea en 5 segundos.
 * Cada fila lleva a su sitio.
 */
@Composable
fun TarjetaVistazo(cfg: ConfigPanel, d: Datos, tablet: JSONObject?, ahora: LocalDateTime, abrir: (Pantalla) -> Unit) {
    SectionCard(title = "De un vistazo", icon = "✨") {
        // Ropa
        d.tiempo.valor?.let { t ->
            planRopa(cfg, t, ahora)?.let { plan ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    (plan.prendas + plan.extras).take(6).forEach { IconoPrenda(it.icono, Color(it.color), 34.dp); Spacer(Modifier.width(2.dp)) }
                }
                FilaVistazo("", (if (plan.paraCuando == "Mañana") "Mañana: " else "") + plan.resumen,
                    t.casa.dia(ahora.toLocalDate().let { if (plan.paraCuando == "Mañana") it.plusDays(1) else it })?.let { "${it.min.toInt()}° / ${it.max.toInt()}°" + if (it.lluvia >= 30) " · lluvia ${it.lluvia} %" else "" })
            }
        }
        // Cuándo salir
        d.rutas.valor?.values?.filter { it.salida != null && it.salida!!.isAfter(ahora) && it.salida!!.toLocalDate() == ahora.toLocalDate() }?.minByOrNull { it.salida!! }?.let { r ->
            val destino = cfg.destinos.firstOrNull { it.id == r.destinoId }
            FilaVistazo("🧭", "Sal a las ${r.salida!!.format(DateTimeFormatter.ofPattern("HH:mm"))}", destino?.let { "${it.nombre} · ${r.minutos} min" }) { abrir(Pantalla.DESTINOS) }
        }
        // Mercado: lo que ganas o pierdes hoy y lo primero pendiente
        d.mercados.valor?.let { m ->
            val r = resumenCartera(cfg, m)
            val cerrado = momentoMercado(ahora) != Momento.SESION
            r.diaEur?.let { dia ->
                FilaVistazo("💼", (if (dia >= 0) (if (cerrado) "Hoy has ganado " else "Hoy ganas ") else (if (cerrado) "Hoy has perdido " else "Hoy pierdes ")) + eur(kotlin.math.abs(dia)),
                    "Tu cartera ${pct1(r.diaPct)} hoy · ${eurSigno(r.gananciaEur)} desde que compraste", colorCambio(r.diaPct)) { abrir(Pantalla.CARTERA) }
            }
            pendientes(m.finanzas, ahora.toLocalDate(), 1).firstOrNull()?.let { p ->
                FilaVistazo("📌", (if (p.cuando.isNotBlank()) p.cuando + ": " else "") + p.texto, "Lo más importante del mercado", if ((p.dias ?: 9L) <= 1L) Warn else MaterialTheme.colorScheme.onSurface)
            }
        }
        // VPO nuevas
        d.vpo.valor?.takeIf { it.nuevasPromos.isNotEmpty() }?.let { v ->
            FilaVistazo("🏠", "${v.nuevasPromos.size} " + (if (v.nuevasPromos.size == 1) "VPO nueva" else "VPO nuevas") + " esta semana", "Mira el mapa más abajo", Warn)
        }
        // Alarma
        val prox = Alarmas.proximaAlarma(cfg, System.currentTimeMillis())
        FilaVistazo("⏰", if (prox != null) "Alarma " + java.text.SimpleDateFormat("EEEE HH:mm", ES).format(java.util.Date(prox)) else "Sin alarma puesta",
            if (prox != null) "dentro de " + Alarmas.faltaTexto(System.currentTimeMillis(), prox) else "Toca para ponerla") { abrir(Pantalla.DESPERTADOR) }
    }
}

/** Aviso arriba del todo solo si algo no va bien (tablet sin conexión, clave de finanzas…). */
@Composable
fun AvisoProblema(cfg: ConfigPanel, d: Datos, tablet: JSONObject?, abrir: (Pantalla) -> Unit) {
    val visto = tablet?.optLong("visto") ?: 0L
    val problema = when {
        tablet != null && visto > 0 && System.currentTimeMillis() - visto > 10 * 60_000L ->
            Triple("📟", "La tablet no da señales desde ${haceMin(visto)}", Pantalla.CONEXION)
        d.mercados.valor?.errorFinanzas != null -> Triple("📈", d.mercados.valor!!.errorFinanzas!!, Pantalla.FINANZAS)
        else -> null
    } ?: return
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(Warn.copy(alpha = 0.16f)).clickable { abrir(problema.third) }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(problema.first, fontSize = 20.sp)
        Spacer(Modifier.width(10.dp))
        Text(problema.second, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text("Arreglar ›", style = MaterialTheme.typography.labelLarge, color = Warn)
    }
}

// ---------------------------------------------------------------- Mercado (igual que la tablet)

@Composable
fun TarjetaMercadoMovil(cfg: ConfigPanel, d: Datos, ahora: LocalDateTime, onCartera: () -> Unit, onAjustes: () -> Unit) {
    val s = d.mercados
    val m = s.valor
    val momento = momentoMercado(ahora)
    SectionCard(title = if (momento == Momento.SESION) "El mercado hoy" else momento.titulo, icon = "📈", action = {
        Hint(if (s.hora == 0L) "cargando…" else haceMin(s.hora))
    }) {
        if (m == null) { Hint(if (s.error != null) "Sin datos de mercados ahora" else "Cargando…"); return@SectionCard }
        val f = m.finanzas

        // 1. Pendiente (lo más importante)
        val pend = pendientes(f, ahora.toLocalDate(), 4)
        Etiqueta("⏰ Pendiente")
        if (pend.isEmpty()) Hint(if (f == null) "Sin tu resumen de finanzas no sé qué viene" else "Nada importante a la vista")
        pend.forEach { p ->
            val pronto = (p.dias ?: 9L) <= 1L
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                if (p.cuando.isNotBlank()) Pill(p.cuando, if (pronto) Warn else Muted, bold = pronto) else Text(p.icono)
                Spacer(Modifier.width(8.dp))
                Text(p.texto, style = MaterialTheme.typography.bodyMedium, fontWeight = if (pronto) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f))
            }
        }

        // 2. Titulares: de quién, qué ha pasado y si es bueno o malo (toca para el porqué)
        val tit = titularesCortos(cfg, m, 5)
        if (tit.isNotEmpty()) {
            Etiqueta("📰 Titulares")
            tit.forEach { tc ->
                var abierto by rememberSaveable(tc.noticia.id + tc.noticia.titulo) { mutableStateOf(false) }
                val color = when (tc.efecto) { 1 -> Up; -1 -> Down; else -> Muted }
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { abierto = !abierto }.padding(vertical = 5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(when (tc.efecto) { 1 -> "▲"; -1 -> "▼"; else -> "●" }, color = color, fontWeight = FontWeight.Bold, modifier = Modifier.width(20.dp))
                        Column(Modifier.weight(1f)) {
                            Text(tc.quien + if (tc.noticia.sinConfirmar) " ⚠️ sin confirmar" else "", color = color, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text(tc.que, style = MaterialTheme.typography.bodyLarge)
                        }
                        Pill(when (tc.efecto) { 1 -> "bueno"; -1 -> "malo"; else -> "neutro" }, color)
                    }
                    AnimatedVisibility(abierto) {
                        Column(Modifier.padding(start = 20.dp, top = 4.dp)) {
                            Text(tc.noticia.titulo, style = MaterialTheme.typography.bodyMedium)
                            if (tc.noticia.porque.isNotBlank()) Hint("Por qué importa: " + tc.noticia.porque)
                            if (tc.noticia.fuente.isNotBlank()) Hint("Fuente: " + tc.noticia.fuente + (if (tc.noticia.verificacion.isNotBlank()) " · " + tc.noticia.verificacion else ""))
                        }
                    }
                }
            }
        }

        // 3. Tu cartera: una frase, una gráfica de todo junto y cada acción sin gráficos
        val r = resumenCartera(cfg, m)
        Etiqueta("💼 Tu cartera")
        r.diaEur?.let { dia ->
            val cerrado = momento != Momento.SESION
            Text((if (dia >= 0) (if (cerrado) "Hoy has ganado " else "Hoy ganas ") else (if (cerrado) "Hoy has perdido " else "Hoy pierdes ")) + eur(kotlin.math.abs(dia)) + " (" + pct1(r.diaPct) + ")",
                style = MaterialTheme.typography.titleLarge, color = colorCambio(r.diaPct), fontWeight = FontWeight.SemiBold)
        }
        if (r.valorEur != null) Hint("Vale ${eur(r.valorEur!!)} · ${eurSigno(r.gananciaEur)} (${pct1(r.gananciaPct)}) desde que compraste")
        val (serie, enEuros) = serieCartera(cfg, m)
        if (serie.size >= 2) {
            Hint(if (enEuros) "A lo largo del día (€)" else "A lo largo del día (%)")
            MiniGrafico(serie, colorCambio(serie.last()), Modifier.fillMaxWidth().height(64.dp).padding(vertical = 4.dp), base = 0.0)
        }
        if (r.filas.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text("Acción", style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.weight(1f))
                Text("Hoy", style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.width(72.dp))
                Text("Total", style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.width(72.dp))
            }
            r.filas.sortedByDescending { it.valorEur ?: 0.0 }.forEach { fl ->
                Row(Modifier.fillMaxWidth().clickable(onClick = onCartera).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(nombreCorto(fl.nombre), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(pct1(fl.diaPct), color = colorCambio(fl.diaPct), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(72.dp))
                    Text(pct1(fl.gananciaPct), color = colorCambio(fl.gananciaPct), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(72.dp))
                }
            }
        }
        val fondos = f?.fondos.orEmpty()
        if (fondos.isNotEmpty()) {
            Hint("Fondos (hoy, estimado)")
            fondos.forEach { fo ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(nombreFondo(fo.nombre), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(pct1(fo.cambioPct), color = colorCambio(fo.cambioPct), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(72.dp))
                    Spacer(Modifier.width(72.dp))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onCartera) { Text(if (cfg.cartera.isEmpty() && cfg.operaciones.isEmpty()) "Poner mi cartera" else "Mi cartera e histórico ›") }
        }

        // 4. Índices (cerrados por defecto)
        var indices by rememberSaveable { mutableStateOf(false) }
        TextButton(onClick = { indices = !indices }) { Text(if (indices) "Ocultar índices" else "Ver índices (S&P, Ibex…)") }
        AnimatedVisibility(indices) {
            Column {
                m.indices.filter { it.simbolo != "EURUSD=X" }.forEach { i ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Text(i.nombre, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(signo(i.cambioPct), color = colorCambio(i.cambioPct), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        if (f == null) {
            val aviso = m.errorFinanzas ?: if (com.tabletcontrol.comun.Personal.clave(cfg).isBlank()) "Pon tu clave de finanzas_app para ver noticias, fondos y lo pendiente" else null
            if (aviso != null) { Hint(aviso, Warn); TextButton(onClick = onAjustes) { Text("Poner la clave") } }
        }
    }
}

// ---------------------------------------------------------------- Mapa de VPO (el mismo que la tablet)

@Composable
fun MapaVpoMovil(cfg: ConfigPanel, v: InfoVpo) {
    if (v.puntos.isEmpty()) return
    val prop = remember(v.puntos, v.nuevasPromos) { MapaVpo.proporcion(v.puntos, v.nuevasPromos) }
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f / prop).clip(RoundedCornerShape(14.dp))) {
        val ctx = LocalContext.current
        val dens = LocalDensity.current.density.toDouble()
        val wPx = (maxWidth.value * dens).toInt().coerceIn(200, 1400)
        val hPx = (maxHeight.value * dens).toInt().coerceIn(120, 1400)
        val mapa by produceState<Bitmap?>(null, v.puntos, v.nuevasPromos, wPx, hPx) {
            value = withContext(Dispatchers.IO) { runCatching { MapaVpo.dibujar(ctx, v.puntos, cfg.casa, v.nuevasPromos, wPx, hPx, dens) }.getOrNull() }
        }
        val b = mapa
        if (b != null) Image(b.asImageBitmap(), "Mapa de VPO", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) { Hint("Dibujando el mapa…") }
        Text("© OpenStreetMap", fontSize = 9.sp, color = Color(0xFF555555), modifier = Modifier.align(Alignment.BottomEnd).background(Color(0xB3FFFFFF)).padding(horizontal = 4.dp))
    }
    val venta = v.puntos.count { MapaVpo.marca(it, v.nuevasPromos) == MapaVpo.Marca.VENTA }
    val obra = v.puntos.count { MapaVpo.marca(it, v.nuevasPromos) == MapaVpo.Marca.OBRAS }
    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (v.nuevasPromos.isNotEmpty()) Pill("NEW ${v.nuevasPromos.size}", Down, bold = true)
        Pill("🔑 $venta a la venta", Up)
        Pill("🏗 $obra en obra", Warn)
    }
}
