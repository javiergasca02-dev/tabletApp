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
import com.tabletcontrol.datos.InfoMercados
import com.tabletcontrol.datos.pendientes
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.remember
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
        FilaPrendas(plan.prendas + plan.extras, 78.dp)
        Spacer(Modifier.height(8.dp))
        Linea(plan.resumen, 21.sp, C.texto, FontWeight.SemiBold, maxLineas = 3)
        plan.consejo?.let { Spacer(Modifier.height(4.dp)); Linea("💡 $it", T.normal, C.amarillo, maxLineas = 3) }
        Spacer(Modifier.height(6.dp))
        plan.tramos.forEach { FilaPunto(C.ropa, it.texto(e.config.umbralLluvia), T.normal, maxLineas = 2) }
        plan.notas.forEach { FilaPunto(C.amarillo, it, T.pequeno, maxLineas = 2) }
        Spacer(Modifier.weight(1f))
        // Las próximas horas
        val prox = t.casa.horas.filter { !it.t.isBefore(ahora.withMinute(0)) }.filterIndexed { i, _ -> i % 2 == 0 }.drop(1).take(6)
        Row(Modifier.fillMaxWidth().background(C.ropa.copy(alpha = 0.12f), RoundedCornerShape(14.dp)).padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            prox.forEach { x ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${x.t.hour}h", fontSize = T.pequeno, color = C.suave)
                    Text(emojiTiempo(x.codigo, esDeNoche(t.casa, x.t)), fontSize = 22.sp)
                    Text(grados(x.temp), fontSize = 15.sp, color = C.texto, fontWeight = FontWeight.Medium)
                    Text(if (x.lluvia >= 30) "${x.lluvia}%" else " ", fontSize = 10.sp, color = C.azul)
                }
            }
        }
        Separador(8.dp)
        // Los próximos días
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            t.casa.dias.filter { it.fecha.isAfter(ahora.toLocalDate()) }.take(4).forEach { d ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(d.fecha.format(DateTimeFormatter.ofPattern("EEE", ES)), fontSize = T.pequeno, color = C.suave)
                    Text(emojiTiempo(d.codigo), fontSize = 20.sp)
                    Text("${grados(d.min)}/${grados(d.max)}", fontSize = 13.sp, color = C.texto)
                }
            }
        }
    }
}

/** Las prendas en fila, todo lo grandes que quepan (hasta [max]). */
@Composable
fun FilaPrendas(prendas: List<com.tabletcontrol.datos.Prenda>, max: androidx.compose.ui.unit.Dp) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val n = prendas.size.coerceAtLeast(1)
        val enUna = minOf(max, (maxWidth - 6.dp * (n - 1)) / n)
        // Si en una fila quedan pequeñas, en dos filas (arriba lo de abrigar, abajo lo demás)
        val filas = if (enUna < max * 0.7f && n > 3) prendas.chunked((n + 1) / 2) else listOf(prendas)
        val porFila = filas.maxOf { it.size }
        val tam = minOf(max, (maxWidth - 6.dp * (porFila - 1)) / porFila)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            filas.forEach { f ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    f.forEach { p -> IconoPrenda(p.icono, Color(p.color), tam) }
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

private fun signo1(p: Double?): String = p?.let { (if (it >= 0) "+" else "−") + String.format(ES, "%.1f %%", kotlin.math.abs(it)) } ?: "—"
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
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            // Ancha: dos columnas (lo que importa | tu dinero). Estrecha: todo seguido.
            if (maxWidth >= 400.dp) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight()) { BloquePendiente(e, m, ahora); BloqueTitulares(e, m) }
                Column(Modifier.weight(1f).fillMaxHeight()) { BloqueCartera(e, m, ahora) }
            } else Column(Modifier.fillMaxSize()) {
                BloquePendiente(e, m, ahora, max = 3); BloqueCartera(e, m, ahora, compacto = true); BloqueTitulares(e, m, max = 3)
            }
        }
        val f = m.finanzas
        if (f == null) m.errorFinanzas?.let { Linea("⚠️ $it", T.pequeno, C.naranja, maxLineas = 2) }
        // Cuándo analizó finanzas_app por última vez (noticias, análisis y eventos salen de ahí)
        f?.generado?.let { g ->
            val min = runCatching { (System.currentTimeMillis() - java.time.OffsetDateTime.parse(g).toInstant().toEpochMilli()) / 60_000L }.getOrNull()
            if (min != null && min > 90) Linea("🕒 Noticias de hace " + (if (min < 1440) "${min / 60} h" else "${min / 1440} días") + " · precios al momento", T.mini, if (min > 360) C.naranja else C.tenue, maxLineas = 2)
        }
    }
}

/** Título de un apartado dentro de una tarjeta. */
@Composable
fun Apartado(texto: String, color: Color = C.suave, arriba: androidx.compose.ui.unit.Dp = 8.dp) {
    Spacer(Modifier.height(arriba))
    Text(texto, fontSize = T.mini, color = color, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
    Spacer(Modifier.height(3.dp))
}

/** Nombre corto y reconocible de una acción a partir de su símbolo. */
fun nombreAccion(sim: String, e: PanelEstado, m: InfoMercados?): String {
    val n = com.tabletcontrol.datos.posicionesDe(e.config).firstOrNull { it.simbolo == sim }?.nombre?.takeIf { it.isNotBlank() }
        ?: m?.finanzas?.analisis?.get(sim)?.nombre
        ?: m?.finanzas?.valores?.firstOrNull { it.simbolo == sim }?.nombre
        ?: m?.directo?.get(sim)?.nombre
        ?: sim
    return nombreCorto(n)
}

/** Nombres por los que se conoce a las empresas más habituales (en vez del nombre legal largo). */
private val CONOCIDOS = mapOf(
    "industria de diseño textil" to "Inditex", "banco santander" to "Santander", "banco bilbao vizcaya argentaria" to "BBVA",
    "alphabet" to "Google", "meta platforms" to "Meta", "taiwan semiconductor manufacturing" to "TSMC",
    "international business machines" to "IBM", "advanced micro devices" to "AMD", "berkshire hathaway" to "Berkshire",
    "iberdrola" to "Iberdrola", "telefónica" to "Telefónica", "repsol" to "Repsol", "amadeus it" to "Amadeus"
)

fun nombreCorto(n: String): String {
    val base = nombreLimpio(n)
    return CONOCIDOS.entries.firstOrNull { base.lowercase().startsWith(it.key) }?.value ?: base
}

/** Nombre de un fondo sin la coletilla (Index Fund EUR Acc, AE-C…). */
fun nombreFondo(n: String): String = n
    .replace(Regex("(?i)\\b(index|fund|fondo|fi|eur|usd|acc|dist|inc|hedged|class|clase|ucits|etf)\\b\\.?"), "")
    .replace(Regex("\\b[A-Z]{1,2}-?[A-Z]?\\b$"), "")
    .replace(Regex("\\s+"), " ").trim().trimEnd('-', ',', '.').ifBlank { n }

private fun nombreLimpio(n: String): String = n
    .replace(Regex("(?i)[,.]?\\s+(corporation|corp\\.?|incorporated|inc\\.?|holdings?|group|plc|s\\.?a\\.?|n\\.?v\\.?|ag|se|ltd\\.?|co\\.?|class [a-z]|company)\\b\\.?"), "")
    .replace(Regex("\\s+"), " ").trim().trimEnd(',', '.').ifBlank { n }

@Composable
private fun BloquePendiente(e: PanelEstado, m: InfoMercados, ahora: LocalDateTime, max: Int = 4) {
    val lista = pendientes(m.finanzas, ahora.toLocalDate(), max)
    Apartado("⏰ PENDIENTE", C.amarillo, arriba = 0.dp)
    if (lista.isEmpty()) { Linea(if (m.finanzas == null) "Sin tu resumen de finanzas no sé qué viene" else "Nada importante a la vista", T.pequeno, C.tenue, maxLineas = 2); return }
    lista.forEach { p ->
        val pronto = (p.dias ?: 99L) <= 1L
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
            if (p.cuando.isNotBlank()) Text(
                p.cuando, fontSize = T.mini, color = if (pronto) (if (Tema.claro) Color.White else Color(0xFF1B1300)) else C.texto, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 1.dp).background(if (pronto) C.amarillo else C.tarjeta2, RoundedCornerShape(6.dp)).padding(horizontal = 5.dp, vertical = 1.dp)
            ) else Text(p.icono, fontSize = T.pequeno)
            Spacer(Modifier.width(6.dp))
            Linea(p.texto, T.pequeno, C.texto, if (pronto) FontWeight.SemiBold else FontWeight.Normal, maxLineas = 3, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun BloqueTitulares(e: PanelEstado, m: InfoMercados, max: Int = 5) {
    val noticias = m.finanzas?.noticias.orEmpty()
    if (noticias.isEmpty()) return
    Apartado("📰 TITULARES · toca para ampliar")
    noticias.take(max).forEach { n ->
        val efecto = com.tabletcontrol.datos.efectoNoticia(n)
        val quien = n.valores.firstOrNull()?.let { nombreAccion(it, e, m) } ?: "Mercado"
        val nombreLargo = n.valores.firstOrNull()?.let { sim -> com.tabletcontrol.datos.posicionesDe(e.config).firstOrNull { it.simbolo == sim }?.nombre }.orEmpty()
        val color = when (efecto) { 1 -> C.verde; -1 -> C.rojo; else -> C.suave }
        Row(
            Modifier.fillMaxWidth().clickable { Abierto.noticia = n.id.ifBlank { n.titulo } }.padding(vertical = 3.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(when (efecto) { 1 -> "▲"; -1 -> "▼"; else -> "●" }, fontSize = T.pequeno, color = color, fontWeight = FontWeight.Bold, modifier = Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(quien + (if (n.sinConfirmar) " ⚠️" else ""), fontSize = T.pequeno, color = color, fontWeight = FontWeight.Bold, lineHeight = 14.sp)
                Linea(com.tabletcontrol.datos.queHaPasado(n, listOf(quien, nombreLargo, nombreLimpio(nombreLargo)).filter { it.isNotBlank() }), T.pequeno, C.texto, maxLineas = 2)
            }
            Text(when (efecto) { 1 -> "bueno"; -1 -> "malo"; else -> "neutro" }, fontSize = T.mini, color = color, modifier = Modifier.padding(start = 4.dp, top = 1.dp))
        }
    }
}

@Composable
private fun BloqueCartera(e: PanelEstado, m: InfoMercados, ahora: LocalDateTime, compacto: Boolean = false) {
    val r = resumenCartera(e.config, m)
    Apartado("💼 TU CARTERA", C.dinero, arriba = if (compacto) 8.dp else 0.dp)
    // La frase que lo resume todo
    if (r.diaEur != null) {
        val sube = r.diaEur!! >= 0
        val cerrado = momentoMercado(ahora) != Momento.SESION
        Linea((if (sube) (if (cerrado) "Hoy has ganado " else "Hoy ganas ") else (if (cerrado) "Hoy has perdido " else "Hoy pierdes ")) + eur(kotlin.math.abs(r.diaEur!!)) + " (" + signo(r.diaPct) + ")",
            17.sp, colorCambio(r.diaPct), FontWeight.SemiBold, maxLineas = 2)
    } else if (r.filas.isNotEmpty()) {
        val media = r.filas.mapNotNull { it.diaPct }.takeIf { it.isNotEmpty() }?.average()
        Linea("Tus acciones hoy, de media: " + signo(media), 16.sp, colorCambio(media), FontWeight.SemiBold, maxLineas = 2)
    }
    if (r.valorEur != null) {
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Cifra("Vale", eur(r.valorEur), C.texto, Modifier.weight(1f))
            Cifra("Desde que compraste", eurSigno(r.gananciaEur) + " (" + signo1(r.gananciaPct) + ")", colorCambio(r.gananciaPct), Modifier.weight(1.6f))
        }
    }
    // Evolución del día de toda la cartera junta (una sola línea)
    val (serie, enEuros) = com.tabletcontrol.datos.serieCartera(e.config, m)
    if (serie.size >= 2 && !compacto) {
        Spacer(Modifier.height(5.dp))
        Text(if (enEuros) "A lo largo del día (€)" else "A lo largo del día (%)", fontSize = T.mini, color = C.suave)
        MiniGrafico(serie, colorCambio(serie.last()), Modifier.fillMaxWidth().height(46.dp).padding(top = 2.dp), base = 0.0, relleno = true)
    }
    // Cada acción: cómo va hoy y desde que la compraste (sin gráficos)
    if (r.filas.isNotEmpty()) {
        Spacer(Modifier.height(5.dp))
        Row(Modifier.fillMaxWidth()) {
            Text("ACCIÓN", fontSize = 9.sp, color = C.tenue, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("HOY", fontSize = 9.sp, color = C.tenue, fontWeight = FontWeight.Bold, modifier = Modifier.width(56.dp))
            Text("TOTAL", fontSize = 9.sp, color = C.tenue, fontWeight = FontWeight.Bold, modifier = Modifier.width(56.dp))
        }
        r.filas.sortedByDescending { it.valorEur ?: 0.0 }.take(if (compacto) 4 else 7).forEach { fl ->
            Row(Modifier.fillMaxWidth().clickable { Abierto.valor = fl.simbolo }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Linea(nombreCorto(fl.nombre), T.pequeno, C.texto, maxLineas = 2, modifier = Modifier.weight(1f))
                Text(signo(fl.diaPct).replace(" %", "%"), fontSize = T.pequeno, color = colorCambio(fl.diaPct), fontWeight = FontWeight.SemiBold, modifier = Modifier.width(56.dp))
                Text(fl.gananciaPct?.let { signo(it).replace(" %", "%") } ?: "—", fontSize = T.pequeno, color = colorCambio(fl.gananciaPct), modifier = Modifier.width(56.dp))
            }
        }
    }
    // Fondos (de finanzas_app): cómo van hoy, estimado
    val fondos = m.finanzas?.fondos.orEmpty()
    if (fondos.isNotEmpty()) {
        Spacer(Modifier.height(4.dp))
        Text("FONDOS (hoy, estimado)", fontSize = 9.sp, color = C.tenue, fontWeight = FontWeight.Bold)
        fondos.take(if (compacto) 2 else 4).forEach { fo ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Linea(nombreFondo(fo.nombre), T.pequeno, C.texto, maxLineas = 2, modifier = Modifier.weight(1f))
                Text(signo(fo.cambioPct).replace(" %", "%"), fontSize = T.pequeno, color = colorCambio(fo.cambioPct), fontWeight = FontWeight.SemiBold, modifier = Modifier.width(56.dp))
            }
        }
    }
    // Lo ganado vendiendo este año (toca para ver el histórico)
    if (e.config.operaciones.isNotEmpty()) {
        val g = com.tabletcontrol.datos.calcularCartera(e.config.operaciones).realizadoEn(ahora.year)
        Row(Modifier.fillMaxWidth().clickable { Abierto.historial = true }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("💰 Vendido en ${ahora.year}: ", fontSize = T.pequeno, color = C.suave)
            Text(eurSigno(g), fontSize = T.pequeno, color = colorCambio(g), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text("histórico ›", fontSize = T.mini, color = C.azul)
        }
    }
    if (r.filas.isEmpty() && fondos.isEmpty()) Linea("Pon tu cartera en el móvil (Mi cartera) para verla aquí", T.pequeno, C.tenue, maxLineas = 2)
}

@Composable
private fun Cifra(titulo: String, valor: String, color: Color, modifier: Modifier) {
    Column(modifier.background(color.copy(alpha = 0.12f), RoundedCornerShape(10.dp)).padding(horizontal = 7.dp, vertical = 4.dp)) {
        Text(titulo, fontSize = 9.sp, color = C.suave, fontWeight = FontWeight.Bold, lineHeight = 11.sp)
        Text(valor, fontSize = 13.sp, color = color, fontWeight = FontWeight.SemiBold, lineHeight = 15.sp)
    }
}

// ---------------------------------------------------------------- Vivienda con mapa (grande)

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun TarjetaVpoMapa(e: PanelEstado, modifier: Modifier = Modifier) {
    val v = e.datos.vpo.valor
    Tarjeta("Vivienda protegida", "🏠", C.vivienda, modifier, derecha = if ((v?.nuevasPromos?.size ?: 0) > 0) "${v!!.nuevasPromos.size} nuevas" else "", colorDerecha = C.rojo) {
        if (v == null) { Vacio("🏠", if (e.datos.vpo.error != null) "Sin datos de VPO ahora" else "Cargando promociones…"); return@Tarjeta }
        val venta = v.puntos.count { MapaVpo.marca(it, v.nuevasPromos) == MapaVpo.Marca.VENTA }
        val obra = v.puntos.count { MapaVpo.marca(it, v.nuevasPromos) == MapaVpo.Marca.OBRAS }
        // Resumen en una frase
        Linea(
            when {
                v.nuevasPromos.isNotEmpty() -> "🆕 ${v.nuevasPromos.size} " + (if (v.nuevasPromos.size == 1) "promoción nueva" else "promociones nuevas") + " esta semana"
                venta > 0 -> "Nada nuevo esta semana"
                else -> "Nada a la venta ahora en tu presupuesto"
            }, T.normal, if (v.nuevasPromos.isNotEmpty()) C.rojo else C.texto, FontWeight.SemiBold, maxLineas = 2
        )
        Spacer(Modifier.height(5.dp))
        // El mapa: justo la zona donde hay viviendas (lo demás se corta)
        val prop = remember(v.puntos, v.nuevasPromos) { MapaVpo.proporcion(v.puntos, v.nuevasPromos) }
        BoxWithConstraints(Modifier.fillMaxWidth().heightIn(max = 300.dp).aspectRatio(1f / prop, matchHeightConstraintsFirst = false).clip(RoundedCornerShape(14.dp))) {
            val ctx = LocalContext.current
            val dens = LocalDensity.current.density.toDouble()
            val wPx = (maxWidth.value * dens).toInt().coerceIn(200, 1100)
            val hPx = (maxHeight.value * dens).toInt().coerceIn(120, 1100)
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
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (v.nuevasPromos.isNotEmpty()) Pastilla("NEW ${v.nuevasPromos.size}", Color(0xFFE53935), T.mini)
            Pastilla("🔑 $venta a la venta", Color(0xFF43A047), T.mini)
            Pastilla("🏗 $obra en obra", Color(0xFFFB8C00), T.mini)
        }
        // Noticias de las nuevas
        val noticias = v.noticias.filter { it.nueva }.ifEmpty { v.noticias.take(1) }
        noticias.take(2).forEach { n ->
            Spacer(Modifier.height(5.dp))
            Linea((if (n.nueva) "🆕 " else "") + n.titulo, T.pequeno, C.texto, FontWeight.Medium, maxLineas = 3)
            if (n.resumen.isNotBlank()) Linea(n.resumen, T.mini, C.suave, maxLineas = 3)
        }
        // Las que se pueden pedir ya, más cerca de casa
        val abiertas = v.cercanas.filter { it.solicitable }.take(3)
        if (abiertas.isNotEmpty()) {
            Apartado("🔑 SE PUEDE PEDIR YA", Color(0xFF66BB6A))
            abiertas.forEach { p ->
                Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
                    Linea(p.nombre.substringBefore(" (").trim(), T.pequeno, C.texto, maxLineas = 2, modifier = Modifier.weight(1f))
                    p.desde?.let { Text("${(it / 1000).toInt()}k €", fontSize = T.pequeno, color = C.verde, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp)) }
                }
            }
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
            FilaPrendas(plan.prendas + plan.extras, 78.dp)
        }
        Spacer(Modifier.height(8.dp))
        Linea(plan.resumen, 20.sp, C.texto, FontWeight.SemiBold, maxLineas = 3)
        plan.consejo?.let { Spacer(Modifier.height(4.dp)); Linea("💡 $it", T.normal, C.amarillo, maxLineas = 3) }
        Spacer(Modifier.height(4.dp))
        plan.tramos.forEach { FilaPunto(C.ropa, it.texto(e.config.umbralLluvia), T.normal, maxLineas = 2) }
        plan.notas.forEach { FilaPunto(C.amarillo, it, T.pequeno, maxLineas = 2) }
        Spacer(Modifier.weight(1f))
        // Mañana por horas, de 8 a 20 h
        val horas = t.casa.horas.filter { it.t.toLocalDate() == manana && it.t.hour in 8..20 && it.t.hour % 2 == 0 }
        if (horas.isNotEmpty()) {
            Separador(6.dp)
            Row(Modifier.fillMaxWidth().background(C.ropa.copy(alpha = 0.12f), RoundedCornerShape(14.dp)).padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                horas.forEach { x ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${x.t.hour}h", fontSize = T.pequeno, color = C.suave)
                        Text(emojiTiempo(x.codigo, esDeNoche(t.casa, x.t)), fontSize = 20.sp)
                        Text(grados(x.temp), fontSize = 14.sp, color = C.texto, fontWeight = FontWeight.Medium)
                        Text(if (x.lluvia >= 30) "${x.lluvia}%" else " ", fontSize = 10.sp, color = C.azul)
                    }
                }
            }
        }
        // Lo primero que tienes mañana
        e.datos.agenda.valor?.manana?.firstOrNull()?.let { ev ->
            Separador(6.dp)
            Linea("📅 Mañana: " + (if (ev.todoElDia) "" else ev.inicio.format(DateTimeFormatter.ofPattern("HH:mm")) + " ") + ev.titulo, T.normal, C.texto, FontWeight.Medium, maxLineas = 2)
        }
    }
}
