package com.tabletcontrol.movil.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabletcontrol.comun.Alarmas
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.datos.Datos
import com.tabletcontrol.datos.FondoHoy
import com.tabletcontrol.datos.Indice
import com.tabletcontrol.datos.Momento
import com.tabletcontrol.datos.Seccion
import com.tabletcontrol.datos.calidadTexto
import com.tabletcontrol.datos.colorCalidad
import com.tabletcontrol.datos.emojiTiempo
import com.tabletcontrol.datos.esDeNoche
import com.tabletcontrol.datos.grados
import com.tabletcontrol.datos.momentoMercado
import com.tabletcontrol.datos.planRopa
import com.tabletcontrol.datos.proximoFestivo
import com.tabletcontrol.datos.texto
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

private val ES = Locale.forLanguageTag("es-ES")
private val HM = DateTimeFormatter.ofPattern("HH:mm")
private fun fechaMs(ms: Long, patron: String = "EEE d MMM, HH:mm") = SimpleDateFormat(patron, ES).format(Date(ms))

/** Acciones de la pantalla Hoy (las resuelve MainActivity). */
class AccionesHoy(
    val abrir: (Pantalla) -> Unit,
    val refrescar: () -> Unit,
    /** Orden a la tablet: "despertar" o "actualizar". */
    val orden: (String) -> Unit,
    val pedirCalendario: () -> Unit
)

/** Pantalla principal: lo mismo que la tablet, ordenado para leerlo en el móvil. */
@Composable
fun PantallaHoy(
    cfg: ConfigPanel,
    datos: Datos,
    cargando: Boolean,
    tablet: JSONObject?,
    conexion: String,
    acciones: AccionesHoy,
    modifier: Modifier = Modifier
) {
    val ahora = LocalDateTime.now()
    Column(modifier) {
        // Cabecera con menú, como en RopaTiempo
        var menu by remember { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(saludo(cfg, ahora), style = MaterialTheme.typography.headlineMedium)
                Hint(ahora.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES)).replaceFirstChar { it.titlecase(ES) })
            }
            if (cargando) CircularProgressIndicator(Modifier.padding(end = 8.dp).width(22.dp).height(22.dp), strokeWidth = 2.dp)
            else FilledTonalIconButton(onClick = acciones.refrescar) { Text("⟳", style = MaterialTheme.typography.titleMedium) }
            Spacer(Modifier.width(6.dp))
            Box {
                FilledTonalIconButton(onClick = { menu = true }) { Text("☰", style = MaterialTheme.typography.titleMedium) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("⏰ Despertador") }, onClick = { menu = false; acciones.abrir(Pantalla.DESPERTADOR) })
                    DropdownMenuItem(text = { Text("🧭 Casa y destinos") }, onClick = { menu = false; acciones.abrir(Pantalla.DESTINOS) })
                    DropdownMenuItem(text = { Text("🏠 Casa: notas, compra, fotos") }, onClick = { menu = false; acciones.abrir(Pantalla.CASA) })
                    DropdownMenuItem(text = { Text("📌 Recordatorios") }, onClick = { menu = false; acciones.abrir(Pantalla.RECORDATORIOS) })
                    DropdownMenuItem(text = { Text("❓ Guía rápida") }, onClick = { menu = false; acciones.abrir(Pantalla.GUIA) })
                    DropdownMenuItem(text = { Text("⚙ Configuración") }, onClick = { menu = false; acciones.abrir(Pantalla.AJUSTES) })
                }
            }
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp)) {
            // Solo si algo falla, arriba del todo y con un botón para arreglarlo
            AvisoProblema(cfg, datos, tablet, acciones.abrir)
            // Lo esencial en 5 segundos; cada fila lleva a su sitio
            TarjetaVistazo(cfg, datos, tablet, ahora, acciones.abrir)
            // Lo que más se usa, a un toque (lo demás, en la barra de abajo)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                BotonGrande("💡", "Encender tablet", Info, Modifier.weight(1f)) { acciones.orden("despertar") }
                BotonGrande("🧭", "Destinos", Up, Modifier.weight(1f)) { acciones.abrir(Pantalla.DESTINOS) }
                BotonGrande("📌", "Recordar", Violeta, Modifier.weight(1f)) { acciones.abrir(Pantalla.RECORDATORIOS) }
            }
            TarjetaRopa(cfg, datos, ahora)
            TarjetaSalida(cfg, datos, ahora) { acciones.abrir(Pantalla.DESTINOS) }
            TarjetaMercadoMovil(cfg, datos, ahora, onCartera = { acciones.abrir(Pantalla.CARTERA) }) { acciones.abrir(Pantalla.FINANZAS) }
            TarjetaVivienda(cfg, datos)
            TarjetaAgenda(cfg, datos, ahora, acciones.pedirCalendario)
            // Aire y polen solo si lo tienes puesto en las tarjetas del panel
            if (cfg.modulos.any { com.tabletcontrol.comun.Modulo.de(it) == com.tabletcontrol.comun.Modulo.ENTORNO }) TarjetaEntorno(datos)
            // El estado de la tablet, al final (es lo técnico)
            TarjetaTablet(cfg, tablet, conexion, acciones)
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun saludo(cfg: ConfigPanel, t: LocalDateTime): String {
    val s = when (t.hour) { in 6..13 -> "Buenos días"; in 14..20 -> "Buenas tardes"; else -> "Buenas noches" }
    return if (cfg.nombre.isBlank()) s else "$s, ${cfg.nombre}"
}

/** Pie de una sección: cuándo se actualizó o el error. */
@Composable
private fun PieSeccion(s: Seccion<*>) {
    val txt = when {
        s.hora == 0L -> "cargando…"
        s.error != null && s.valor == null -> "⚠️ ${s.error}"
        s.error != null -> "⚠️ datos de ${haceMin(s.hora)} (falló la última vez)"
        else -> "actualizado ${haceMin(s.hora)}"
    }
    Hint(txt, if (s.error != null) Warn else MaterialTheme.colorScheme.onSurfaceVariant)
}

// ---------------------------------------------------------------- Tablet

private val NOMBRE_FUENTE = linkedMapOf(
    "tiempo" to "Tiempo y ropa", "rutas" to "Trayectos", "trafico" to "Tráfico (DGT)", "consorcio" to "Metro y bus",
    "cercanias" to "Cercanías", "mercados" to "Mercados", "vpo" to "VPO", "aire" to "Aire y polen", "agenda" to "Agenda",
    "efemerides" to "Efemérides", "luz" to "Precio de la luz"
)

@Composable
private fun TarjetaTablet(cfg: ConfigPanel, t: JSONObject?, conexion: String, acciones: AccionesHoy) {
    var detalle by rememberSaveable { mutableStateOf(false) }
    val visto = t?.optLong("visto") ?: 0L
    val viva = visto > 0 && System.currentTimeMillis() - visto < 3 * 60_000L
    val via = t?.optString("_via").orEmpty()
    SectionCard(
        title = "Tablet",
        subtitle = when {
            t == null -> conexion.ifBlank { "Buscando…" }
            viva -> "Conectada" + if (via == "wifi") " por la wifi" else " por internet"
            else -> "Sin noticias desde ${haceMin(visto)} · ¿apagada o sin wifi?"
        },
        icon = "📟",
        action = { Pill(if (viva) "● en línea" else "● sin conexión", if (viva) Up else Down) }
    ) {
        if (t == null) {
            Hint("Cuando la tablet esté encendida y en la misma wifi (o con la nube activada) verás aquí su estado completo.")
        } else {
            val bat = t.optInt("bateria", -1)
            val cargando = t.optBoolean("cargando")
            if (bat >= 0) FilaPunto(if (bat < 20 && !cargando) Down else Up, "Batería $bat %" + if (cargando) " · cargando" else "")
            val al = t.optJSONObject("alarma")
            val prox = al?.optLong("proxima") ?: 0L
            when {
                al?.optBoolean("sonando") == true -> FilaPunto(Down, "⏰ La alarma está sonando ahora")
                prox > 0 -> FilaPunto(Info, "⏰ Próxima alarma en la tablet: ${fechaMs(prox)}")
                else -> FilaPunto(Muted, "⏰ La tablet no tiene ninguna alarma activa")
            }
            val miProx = Alarmas.proximaAlarma(cfg, System.currentTimeMillis())
            if (miProx != null && prox > 0 && kotlin.math.abs(miProx - prox) > 60_000L)
                FilaPunto(Warn, "No coincide con la del móvil (${fechaMs(miProx)}). Abre la app en casa para enviarla.")
            val cv = t.optLong("configVersion")
            FilaPunto(if (cv == cfg.version) Up else Warn, if (cv == cfg.version) "Tiene tus últimos ajustes" else "Le faltan tus últimos cambios (se envían al estar en la misma wifi o por la nube)")
            val pantalla = t.optLong("pantallaHasta")
            FilaPunto(Muted, if (pantalla > System.currentTimeMillis()) "🖥️ Pantalla encendida hasta las ${fechaMs(pantalla, "HH:mm")}" else
                "🖥️ Pantalla apagada" + (t.optLong("proximoDespertar").takeIf { it > 0 }?.let { " · se enciende ${fechaMs(it)}" } ?: ""))
            t.optJSONObject("claude")?.let { c ->
                val est = c.optString("estado", "inactivo")
                if (est != "inactivo") {
                    val col = when (est) { "esperando" -> Warn; "terminado" -> Up; "error" -> Down; else -> Violeta }
                    val txt = when (est) { "esperando" -> "te necesita"; "terminado" -> "ha terminado"; "error" -> "error"; else -> "trabajando" }
                    FilaPunto(col, "🤖 Claude $txt", listOf(c.optString("proyecto"), c.optString("tarea")).filter { it.isNotBlank() }.joinToString(" · "))
                }
            }
            t.optString("aviso").takeIf { it.isNotBlank() }?.let { FilaPunto(Warn, "🔔 En pantalla: $it") }
            t.optInt("perdidas").takeIf { it > 0 }?.let { FilaPunto(Down, "📞 $it llamadas perdidas en la tablet") }

            // Qué tiene cargado y qué le falla
            val f = t.optJSONObject("fuentes")
            val fallos = NOMBRE_FUENTE.keys.mapNotNull { k ->
                val o = f?.optJSONObject(k) ?: return@mapNotNull null
                val err = o.optString("error")
                if (err.isNotBlank() || !o.optBoolean("ok")) k to o else null
            }
            t.optString("finanzasError").takeIf { it.isNotBlank() }?.let { FilaPunto(Warn, "📈 $it", "Revisa la clave en Configuración → Finanzas") }
            if (f != null) FilaPunto(if (fallos.isEmpty()) Up else Warn,
                if (fallos.isEmpty()) "Todos los datos del panel cargados" else "Le faltan datos: " + fallos.joinToString(", ") { NOMBRE_FUENTE[it.first] ?: it.first })

            TextButton(onClick = { detalle = !detalle }) { Text(if (detalle) "Ocultar detalle" else "Ver detalle de cada dato") }
            AnimatedVisibility(detalle) {
                Column {
                    NOMBRE_FUENTE.forEach { (k, nombre) ->
                        val o = f?.optJSONObject(k) ?: return@forEach
                        val err = o.optString("error")
                        val hora = o.optLong("hora")
                        FilaPunto(
                            when { err.isNotBlank() -> Warn; o.optBoolean("ok") -> Up; else -> Muted },
                            nombre + " · " + when { hora == 0L -> "aún no se ha pedido"; else -> haceMin(hora) },
                            err.ifBlank { null }
                        )
                    }
                    Hint("Panel ${t.optString("sabor")} ${t.optString("version")} · IP ${t.optString("ip").ifBlank { "—" }}")
                    t.optString("disparo").takeIf { it.isNotBlank() }?.let { Hint("Análisis de finanzas_app: $it") }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { acciones.orden("despertar") }) { Text("Encender pantalla") }
            OutlinedButton(onClick = { acciones.orden("actualizar") }) { Text("Actualizar datos") }
        }
    }
}

// ---------------------------------------------------------------- Ropa

@Composable
private fun TarjetaRopa(cfg: ConfigPanel, d: Datos, ahora: LocalDateTime) {
    val s = d.tiempo
    val t = s.valor
    val plan = t?.let { planRopa(cfg, it, ahora) }
    SectionCard(title = if (plan?.paraCuando == "Mañana") "Qué ponerte mañana" else "Qué ponerte hoy", icon = "👕", action = { PieSeccion(s) }) {
        if (t == null || plan == null) {
            Hint(if (s.error != null) "No se pudo cargar el tiempo. Toca ⟳ para reintentar." else "Cargando el tiempo…")
            return@SectionCard
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            (plan.prendas + plan.extras).forEach { p -> IconoPrenda(p.icono, Color(p.color), 38.dp); Spacer(Modifier.width(4.dp)) }
        }
        Spacer(Modifier.height(6.dp))
        Text(plan.resumen, style = MaterialTheme.typography.titleMedium)
        plan.consejo?.let { Text("💡 $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary) }
        plan.tramos.forEach { FilaPunto(Info, it.texto(cfg.umbralLluvia)) }
        plan.notas.forEach { FilaPunto(Warn, it) }
        // Próximas horas en casa
        val prox = t.casa.horas.filter { !it.t.isBefore(ahora.withMinute(0)) }.filterIndexed { i, _ -> i % 2 == 0 }.drop(1).take(7)
        if (prox.isNotEmpty()) {
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                prox.forEach { x ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Hint("${x.t.hour}h")
                        Text(emojiTiempo(x.codigo, esDeNoche(t.casa, x.t)), fontSize = 18.sp)
                        Text(grados(x.temp), style = MaterialTheme.typography.bodyMedium)
                        Text(if (x.lluvia >= 30) "${x.lluvia}%" else " ", style = MaterialTheme.typography.bodySmall, color = Info)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Salida

@Composable
private fun TarjetaSalida(cfg: ConfigPanel, d: Datos, ahora: LocalDateTime, onDestinos: () -> Unit) {
    val rutas = d.rutas.valor.orEmpty()
    val futuras = rutas.values.filter { it.llegada != null && it.llegada!!.isAfter(ahora) }.sortedBy { it.llegada }
    SectionCard(title = "Cuándo salir", icon = "🧭", action = { PieSeccion(d.rutas) }) {
        if (cfg.destinos.isEmpty()) {
            Hint("Añade tus destinos (trabajo, facultad…) para saber a qué hora salir.")
            TextButton(onClick = onDestinos) { Text("Añadir destino") }
        } else if (futuras.isEmpty()) {
            Hint(if (d.rutas.error != null) "No se pudo calcular el trayecto." else "Calculando el trayecto…")
        }
        futuras.take(3).forEachIndexed { i, p ->
            val destino = cfg.destinos.firstOrNull { it.id == p.destinoId } ?: return@forEachIndexed
            val llegada = p.llegada!!
            val dia = when (llegada.toLocalDate()) {
                ahora.toLocalDate() -> ""
                ahora.toLocalDate().plusDays(1) -> "Mañana "
                else -> llegada.format(DateTimeFormatter.ofPattern("EEEE ", ES))
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                Text(destino.modo.emoji, fontSize = 26.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    val salida = p.salida
                    if (salida != null) {
                        val falta = Duration.between(ahora, salida).toMinutes()
                        val urgente = falta in 0..15 && dia.isEmpty()
                        Text("${dia}sal a las ${salida.format(HM)}".replaceFirstChar { it.uppercase() },
                            style = if (i == 0) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                            color = if (urgente) Warn else MaterialTheme.colorScheme.onSurface)
                        if (falta in 0..120 && dia.isEmpty()) Hint("dentro de $falta min", if (urgente) Warn else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Hint("${destino.nombre} a las ${llegada.format(HM)} · ${p.minutos} min" + if (p.via.isNotBlank()) " por ${p.via}" else "")
                }
            }
        }
        val dgt = d.trafico.valor.orEmpty()
        val crtm = d.consorcio.valor.orEmpty()
        val renfe = d.cercanias.valor.orEmpty()
        val hay = dgt.isNotEmpty() || crtm.isNotEmpty() || renfe.any { it.medianaMin > 2 || it.cancelados > 0 }
        val comprobado = d.trafico.valor != null || d.consorcio.valor != null || d.cercanias.valor != null
        if (comprobado || hay) HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
        if (!hay && comprobado) FilaPunto(Up, "Sin problemas en tu camino")
        dgt.forEach { FilaPunto(if (it.prioridad <= 1) Down else Warn, it.texto()) }
        crtm.forEach { FilaPunto(Warn, it.mostrar()) }
        renfe.forEach { r ->
            val col = when { r.medianaMin <= 2 && r.cancelados == 0 -> Up; r.medianaMin <= 5 -> Warn; else -> Down }
            FilaPunto(col, r.texto().removePrefix("🚆 "))
        }
    }
}

// ---------------------------------------------------------------- Finanzas (lógica de la tablet y finanzas_app)

@Composable
private fun TarjetaFinanzas(cfg: ConfigPanel, d: Datos, ahora: LocalDateTime, onCartera: () -> Unit = {}, onAjustes: () -> Unit) {
    val s = d.mercados
    val m = s.valor
    val momento = momentoMercado(ahora)
    SectionCard(title = momento.titulo, icon = "📈", action = { PieSeccion(s) }) {
        if (m == null) { Hint(if (s.error != null) "Sin datos de mercados ahora" else "Cargando…"); return@SectionCard }
        val f = m.finanzas
        val hoy = ahora.toLocalDate()
        fun ind(sim: String) = m.indices.firstOrNull { it.simbolo == sim }

        // Titular del resumen matinal de finanzas_app (solo si es de hoy)
        if (f != null && f.fecha == hoy.toString() && f.titular.isNotBlank() && momento != Momento.CIERRE) {
            Text(f.titular, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (f.mercado.isNotBlank()) Hint(f.mercado)
        }

        // Gráfico principal: S&P 500 desde las 15:30, si no Europa (como en la tablet)
        val principal = when (momento) {
            Momento.AVANCE -> ind("ES=F")
            Momento.SESION -> if (ahora.hour * 60 + ahora.minute >= 15 * 60 + 30) ind("^GSPC") else ind("^STOXX50E") ?: ind("^IBEX")
            Momento.CIERRE -> ind("^GSPC")
        }
        principal?.let { p ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
                Column(Modifier.width(120.dp)) {
                    Hint(p.nombre)
                    Text(signo(p.cambioPct), fontSize = 22.sp, color = colorCambio(p.cambioPct), fontWeight = FontWeight.SemiBold)
                }
                MiniGrafico(p.puntos, colorCambio(p.cambioPct), Modifier.weight(1f).height(52.dp), base = p.cierreAnterior)
            }
        }

        // Tus fondos: tarjeta "qué ha pasado hoy" que se abre, como BriefCard de finanzas_app
        f?.fondos?.forEach { fo -> FondoBrief(fo) }

        // Tus acciones según el momento
        when (momento) {
            Momento.AVANCE -> {
                val pre = f?.valores?.filter { it.prePct != null }?.sortedByDescending { kotlin.math.abs(it.prePct!!) }.orEmpty()
                if (pre.isNotEmpty()) Etiqueta("Antes de abrir")
                pre.take(5).forEach { v -> FilaValor(v.nombre, v.prePct, null) }
            }
            Momento.SESION -> {
                val directo = m.directo.values.sortedByDescending { kotlin.math.abs(it.cambioPct) }
                if (directo.isNotEmpty()) Etiqueta("Tus acciones ahora")
                directo.forEach { v -> FilaValorGrafico(v) }
            }
            Momento.CIERRE -> {
                val hoyV = f?.valores?.filter { it.hoyPct != null }?.sortedByDescending { kotlin.math.abs(it.hoyPct!!) }.orEmpty()
                if (hoyV.isNotEmpty()) Etiqueta("Tus acciones hoy")
                hoyV.take(6).forEach { v -> FilaValor(v.nombre, v.hoyPct, v.postPct?.let { "después del cierre " + signo(it) }) }
                val manana = hoy.plusDays(1).toString()
                f?.valores?.filter { it.resultados == manana || it.resultados == hoy.toString() }?.forEach { v ->
                    FilaPunto(Warn, "📅 ${v.nombre} presenta resultados ${if (v.resultados == manana) "mañana" else "hoy"}")
                }
            }
        }

        // Mi cartera: sin vender y lo ganado vendiendo este año
        if (cfg.operaciones.isNotEmpty() || cfg.cartera.isNotEmpty()) {
            val r = com.tabletcontrol.datos.resumenCartera(cfg, m)
            val g = com.tabletcontrol.datos.calcularCartera(cfg.operaciones).realizadoEn(ahora.year)
            Etiqueta("Mi cartera")
            FilaValor("Valor " + (r.valorEur?.let { String.format(ES, "%,.0f\u00A0€", it) } ?: "—"), r.diaPct, "hoy")
            FilaValor("Sin vender", r.gananciaPct, r.gananciaEur?.let { String.format(ES, "%+,.0f\u00A0€", it) })
            if (g != 0.0) FilaPunto(colorCambio(g), String.format(ES, "Ganado vendiendo en %d: %+,.0f\u00A0€", ahora.year, g))
            TextButton(onClick = onCartera) { Text("Ver mi cartera e histórico") }
        }

        // Índices
        Etiqueta("Índices")
        m.indices.filter { it != principal }.forEach { FilaValor(it.nombre, it.cambioPct, null) }

        if (f != null) {
            if (f.cartera.isNotEmpty()) { Etiqueta("Tu cartera"); f.cartera.forEach { FilaPunto(Info, it) } }
            if (f.agenda.isNotEmpty()) { Etiqueta("Agenda"); f.agenda.forEach { FilaPunto(Muted, it) } }
            if (f.atencion.isNotEmpty()) { Etiqueta("Atención"); f.atencion.forEach { FilaPunto(Warn, it) } }
        } else {
            val aviso = m.errorFinanzas ?: if (cfg.claveFinanzas.isBlank()) "Pon tu clave de finanzas_app para ver tus fondos y tus acciones" else null
            if (aviso != null) {
                Spacer(Modifier.height(6.dp))
                Hint(aviso, Warn)
                TextButton(onClick = onAjustes) { Text("Poner la clave") }
            }
        }
    }
}

@Composable
private fun FondoBrief(fo: FondoHoy) {
    var abierto by rememberSaveable(fo.nombre) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clickable { abierto = !abierto }.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill((if ((fo.cambioPct ?: 0.0) >= 0) "▲ " else "▼ ") + signo(fo.cambioPct), colorCambio(fo.cambioPct), bold = true)
            Spacer(Modifier.width(8.dp))
            Text("🏦 " + fo.nombre, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        }
        if (fo.titular.isNotBlank()) Text(fo.titular, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
        if (!abierto) Hint("Toca para ver por qué")
        AnimatedVisibility(abierto) {
            Column {
                if (fo.porque.isNotBlank()) { Etiqueta("Por qué"); Text(fo.porque, style = MaterialTheme.typography.bodyMedium) }
                if (fo.suben.isNotEmpty()) { Etiqueta("Tiran hacia arriba"); Text(fo.suben.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = Up) }
                if (fo.bajan.isNotEmpty()) { Etiqueta("Lastran"); Text(fo.bajan.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = Down) }
                if (fo.vigilar.isNotEmpty()) { Etiqueta("Qué vigilar"); fo.vigilar.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) } }
            }
        }
    }
}

@Composable
private fun FilaValor(nombre: String, pct: Double?, nota: String?) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Column(Modifier.weight(1f)) {
            Text(nombre, style = MaterialTheme.typography.bodyMedium)
            if (!nota.isNullOrBlank()) Hint(nota)
        }
        Text(signo(pct), style = MaterialTheme.typography.bodyMedium, color = colorCambio(pct), fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun FilaValorGrafico(i: Indice) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(i.nombre, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        MiniGrafico(i.puntos, colorCambio(i.cambioPct), Modifier.width(70.dp).height(22.dp), base = i.cierreAnterior, relleno = false)
        Spacer(Modifier.width(8.dp))
        Text(signo(i.cambioPct), style = MaterialTheme.typography.bodyMedium, color = colorCambio(i.cambioPct), fontWeight = FontWeight.Medium, modifier = Modifier.width(72.dp))
    }
}

// ---------------------------------------------------------------- Vivienda

@Composable
private fun TarjetaVivienda(cfg: ConfigPanel, d: Datos) {
    val s = d.vpo
    val v = s.valor
    SectionCard(title = "Vivienda protegida", icon = "🏠", action = { PieSeccion(s) }) {
        if (v == null) { Hint(if (s.error != null) "No se pudieron cargar las promociones." else "Cargando…"); return@SectionCard }
        MapaVpoMovil(cfg, v)
        if (v.cercanas.isNotEmpty()) Etiqueta("Más cerca de casa")
        v.cercanas.take(4).forEach { p ->
            FilaPunto(if (p.solicitable) Up else Muted, p.nombre,
                listOfNotNull(p.zona.split(" · ").firstOrNull()?.ifBlank { null }, String.format(ES, "%.0f km", p.km),
                    p.desde?.let { String.format(ES, "desde %,.0f\u00A0€", it) }, p.prevista?.let { "prevista $it" } ?: estadoVpo(p.estado, p.solicitable)).joinToString(" · "))
        }
        if (v.noticias.isNotEmpty()) Etiqueta("Novedades")
        v.noticias.take(4).forEach { n -> FilaPunto(if (n.nueva) Warn else Muted, (if (n.nueva) "🆕 " else "") + n.titulo, listOf(fechaCortaVpo(n.fecha), n.zona.split(" · ").last()).filter { it.isNotBlank() }.joinToString(" · ")) }
        if (v.segundaMano > 0) Hint("${v.segundaMano} pisos de segunda mano aún protegidos")
        Hint("Datos de vpo-datos · ${v.actualizado}")
    }
}

private fun estadoVpo(e: String, solicitable: Boolean): String? = when {
    solicitable -> "se puede pedir"
    e == "EN_VENTA" -> "a la venta"
    e == "INSCRIPCION_ABIERTA" -> "inscripción abierta"
    e == "EN_CONSTRUCCION" -> "en obra"
    e == "PREVISTA" -> "prevista"
    e.isBlank() -> null
    else -> e.lowercase(ES).replace('_', ' ')
}

private fun fechaCortaVpo(f: String): String = runCatching {
    val d = java.time.LocalDate.parse(f.take(10))
    when (java.time.temporal.ChronoUnit.DAYS.between(d, java.time.LocalDate.now())) {
        0L -> "hoy"; 1L -> "ayer"
        else -> d.format(DateTimeFormatter.ofPattern("d MMM", ES))
    }
}.getOrDefault(f)

// ---------------------------------------------------------------- Aire y polen

@Composable
private fun TarjetaEntorno(d: Datos) {
    val s = d.aire
    val a = s.valor
    SectionCard(title = "Aire y polen", icon = "🍃", action = { PieSeccion(s) }) {
        if (a == null) { Hint("Cargando…"); return@SectionCard }
        FilaPunto(Color(colorCalidad(a.icaMaxHoy)), "Aire ${calidadTexto(a.icaMaxHoy).lowercase(ES)} hoy", "Ahora: índice ${a.ica} · NO₂ ${a.no2.toInt()} µg/m³ · PM2,5 ${a.pm25.toInt()}")
        a.avisoNo2?.let { FilaPunto(Warn, it) }
        if (a.polenes.isEmpty()) Hint("Sin datos de polen")
        val altos = a.polenAlto
        if (altos.isEmpty()) FilaPunto(Up, "Polen bajo")
        altos.forEach { p -> FilaPunto(Warn, "Polen de ${p.nombre.lowercase(ES)}: ${p.nivel}") }
    }
}

// ---------------------------------------------------------------- Agenda y recordatorios

@Composable
private fun TarjetaAgenda(cfg: ConfigPanel, d: Datos, ahora: LocalDateTime, pedirPermiso: () -> Unit) {
    val a = d.agenda.valor
    SectionCard(title = "Agenda y recordatorios", icon = "📅") {
        when {
            a == null -> Hint("Cargando…")
            a.sinPermiso -> {
                Hint("Para ver tu calendario aquí, da permiso.")
                TextButton(onClick = pedirPermiso) { Text("Dar permiso del calendario") }
            }
            else -> {
                a.proximoExamen?.let { ex ->
                    val dias = a.diasHastaExamen() ?: 0L
                    if (dias <= 45) FilaPunto(Violeta, if (dias == 0L) "HOY: ${ex.titulo} ¡Mucho ánimo!" else "Faltan $dias días: ${ex.titulo}",
                        ex.inicio.format(DateTimeFormatter.ofPattern("EEEE d MMM, HH:mm", ES)))
                }
                val hoy = a.hoy.filter { it.todoElDia || it.fin.isAfter(ahora) }
                if (hoy.isEmpty()) Hint("Nada más para hoy")
                hoy.forEach { ev -> FilaPunto(Color(ev.color or 0xFF000000.toInt()), "${if (ev.esCumple) "🎂 " else ""}${if (ev.todoElDia) "Todo el día" else ev.inicio.format(HM)}  ${ev.titulo}", ev.lugar.ifBlank { null }) }
                if (a.manana.isNotEmpty()) {
                    Etiqueta("Mañana")
                    a.manana.forEach { ev -> FilaPunto(Color(ev.color or 0xFF000000.toInt()), "${if (ev.todoElDia) "Todo el día" else ev.inicio.format(HM)}  ${ev.titulo}") }
                }
            }
        }
        val hoyStr = ahora.toLocalDate().toString()
        val rec = cfg.recordatorios.filter { it.dia.isBlank() || it.dia >= hoyStr }
        if (rec.isNotEmpty()) Etiqueta("Recordatorios")
        rec.forEach { r -> FilaPunto(Warn, r.texto, r.dia.ifBlank { null }) }
        proximoFestivo(ahora.toLocalDate())?.let { f ->
            val cuando = when (f.dias) { 0L -> "hoy"; 1L -> "mañana"; else -> "en ${f.dias} días" }
            Spacer(Modifier.height(4.dp))
            Hint("🎉 Festivo $cuando: ${f.festivo.nombre}" + (f.puente?.let { " · $it" } ?: ""))
        }
    }
}
