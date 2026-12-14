package com.tabletcontrol.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.tabletcontrol.EstadoCasa
import com.tabletcontrol.PanelEstado
import com.tabletcontrol.comun.Modulo
import com.tabletcontrol.datos.Momento
import com.tabletcontrol.datos.emojiTiempo
import com.tabletcontrol.datos.esDeNoche
import com.tabletcontrol.datos.grados
import com.tabletcontrol.datos.momentoMercado
import com.tabletcontrol.datos.planRopa
import com.tabletcontrol.datos.textoTiempo
import com.tabletcontrol.datos.texto
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// v3 · Vistas "de app": tarde-noche, tarjetas que se abren a pantalla completa, animaciones, QR y temas

private val ES = Locale.forLanguageTag("es-ES")
private val HM = DateTimeFormatter.ofPattern("HH:mm")

// ---------------------------------------------------------------- Tema y fondo

/** ¿Tema claro ahora? "auto" = de 8 a 20 h. De noche y con la alarma siempre oscuro. */
fun temaClaro(tema: String, ahora: LocalDateTime, noche: Boolean): Boolean = !noche && when (tema) {
    "claro" -> true
    "oscuro" -> false
    else -> ahora.hour in 8..19
}

/** Fondo del panel según la paleta elegida en el móvil y el tema. */
fun fondoPanel(hora: Int, paleta: String, claro: Boolean): Brush {
    val oscuro = when (paleta) {
        "mar" -> listOf(Color(0xFF02223A), Color(0xFF05445E), Color(0xFF0B6E7F))
        "bosque" -> listOf(Color(0xFF0B1F14), Color(0xFF1B4332), Color(0xFF2D6A4F))
        "lavanda" -> listOf(Color(0xFF1E1436), Color(0xFF3C2A6B), Color(0xFF5B3F8C))
        "fuego" -> listOf(Color(0xFF2A0E10), Color(0xFF5C1A1B), Color(0xFF7A3B12))
        else -> null
    }
    val claroL = when (paleta) {
        "mar" -> listOf(Color(0xFFE0F7FA), Color(0xFFB2EBF2), Color(0xFFE3F2FD))
        "bosque" -> listOf(Color(0xFFE8F5E9), Color(0xFFC8E6C9), Color(0xFFF1F8E9))
        "lavanda" -> listOf(Color(0xFFF3E5F5), Color(0xFFE1D5F5), Color(0xFFEDE7F6))
        "fuego" -> listOf(Color(0xFFFFF3E0), Color(0xFFFFE0B2), Color(0xFFFCE4EC))
        else -> when (hora) {
            in 5..10 -> listOf(Color(0xFFFFF1E0), Color(0xFFFCE4EC), Color(0xFFE3F2FD))
            in 11..16 -> listOf(Color(0xFFE3F2FD), Color(0xFFE0F7FA), Color(0xFFF1F8E9))
            else -> listOf(Color(0xFFEDE7F6), Color(0xFFFCE4EC), Color(0xFFFFF3E0))
        }
    }
    return when {
        claro -> Brush.linearGradient(claroL)
        oscuro != null -> Brush.linearGradient(oscuro)
        else -> fondoDelDia(hora)
    }
}

// ---------------------------------------------------------------- Animaciones

/** Reloj con los números que se deslizan al cambiar. */
@Composable
fun RelojAnimado(ahora: LocalDateTime, tam: TextUnit, color: Color, peso: FontWeight = FontWeight.Light) {
    val texto = ahora.format(HM)
    Row {
        texto.forEachIndexed { i, ch ->
            AnimatedContent(
                targetState = ch,
                transitionSpec = {
                    (slideInVertically(tween(450)) { -it } + fadeIn(tween(450))) togetherWith (slideOutVertically(tween(450)) { it } + fadeOut(tween(300)))
                },
                label = "digito$i"
            ) { c -> Text(c.toString(), fontSize = tam, color = color, fontWeight = peso) }
        }
    }
}

/** Icono que flota suavemente (el sol, la nube…). */
@Composable
fun EmojiFlotante(emoji: String, tam: TextUnit) {
    val y by rememberInfiniteTransition(label = "flota").animateFloat(
        -3f, 3f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "y"
    )
    Text(emoji, fontSize = tam, modifier = Modifier.graphicsLayer { translationY = y })
}

/** Aparece con un fundido y un pequeño zoom, con retraso para que las tarjetas entren una tras otra. */
@Composable
fun Aparecer(retrasoMs: Int, modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    val p = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(retrasoMs.toLong())
        p.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
    }
    Box(modifier.graphicsLayer { alpha = p.value; scaleX = 0.96f + 0.04f * p.value; scaleY = 0.96f + 0.04f * p.value }) { contenido() }
}

// ---------------------------------------------------------------- Tarde-noche: "Mañana"

/** Desde las 19 h la tarjeta de salida se convierte en "Mañana": tiempo, ropa, salida y primer evento. */
@Composable
fun TarjetaManana(e: PanelEstado, ahora: LocalDateTime, modifier: Modifier = Modifier) {
    val manana = ahora.toLocalDate().plusDays(1)
    val t = e.datos.tiempo.valor
    Tarjeta("Mañana, " + manana.format(DateTimeFormatter.ofPattern("EEEE d", ES)), "🌙", C.agenda, modifier) {
        val dia = t?.casa?.dia(manana)
        if (dia != null) Row(verticalAlignment = Alignment.CenterVertically) {
            EmojiFlotante(emojiTiempo(dia.codigo), 34.sp)
            Spacer(Modifier.width(10.dp))
            Column {
                Linea("${grados(dia.min)} / ${grados(dia.max)}", 22.sp, C.texto, FontWeight.SemiBold)
                Linea(textoTiempo(dia.codigo) + if (dia.lluvia >= 30) " · lluvia ${dia.lluvia} %" else "", T.pequeno, C.suave)
            }
        }
        val plan = t?.let { planRopa(e.config, it, manana.atTime(6, 0)) }
        if (plan != null) {
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                (plan.prendas.take(4) + plan.extras).forEach { IconoPrenda(it.icono, Color(it.color), 30.dp) }
                Spacer(Modifier.width(6.dp))
                Linea(plan.resumen, T.pequeno, C.texto, maxLineas = 2)
            }
        }
        e.datos.rutas.valor?.values?.filter { it.salida?.toLocalDate() == manana }?.minByOrNull { it.salida!! }?.let { r ->
            val destino = e.config.destinos.firstOrNull { it.id == r.destinoId }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pastilla("Sal a las ${r.salida!!.format(HM)}", C.salida)
                Spacer(Modifier.width(6.dp))
                Linea((destino?.nombre ?: "") + " · ${r.minutos} min", T.pequeno, C.suave)
            }
        }
        e.datos.agenda.valor?.manana?.firstOrNull()?.let { ev ->
            Spacer(Modifier.height(4.dp))
            FilaPunto(Color(ev.color or 0xFF000000.toInt()), (if (ev.todoElDia) "" else ev.inicio.format(HM) + " ") + ev.titulo, T.pequeno)
        }
        val ms = manana.toString()
        e.config.recordatorios.filter { it.dia == ms }.take(2).forEach { Linea("📌 ${it.texto}", T.pequeno, C.amarillo) }
    }
}

// ---------------------------------------------------------------- Tarjeta a pantalla completa

@Composable
fun VistaAmpliada(m: Modulo, e: PanelEstado, casa: EstadoCasa, ahora: LocalDateTime, onCerrar: () -> Unit) {
    // Se cierra sola al minuto
    LaunchedEffect(m) { delay(60_000L); onCerrar() }
    Box(Modifier.fillMaxSize().background(Color(0xCC000000)).clickable { onCerrar() }.padding(28.dp)) {
        Aparecer(0, Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().background(C.fondo, RoundedCornerShape(26.dp)).clickable(enabled = false) {}
                    .padding(horizontal = 22.dp, vertical = 16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(m.emoji, fontSize = 30.sp)
                    Spacer(Modifier.width(12.dp))
                    Text(m.titulo, fontSize = 26.sp, color = C.texto, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Box(Modifier.size(44.dp).background(C.tarjeta2, CircleShape).clickable { onCerrar() }, contentAlignment = Alignment.Center) {
                        Text("✕", fontSize = 20.sp, color = C.texto)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    when (m) {
                        Modulo.ROPA -> AmpliadaTiempo(e, ahora)
                        Modulo.AGENDA -> AmpliadaAgenda(e, ahora)
                        Modulo.FINANZAS -> AmpliadaFinanzas(e, ahora)
                        Modulo.VIVIENDA -> AmpliadaVivienda(e)
                        Modulo.ENTORNO -> AmpliadaAire(e)
                        else -> TarjetaModulo(m, e, casa, ahora, Modifier.height(470.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun Seccion(t: String) = Text(t, fontSize = 15.sp, color = C.azul, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))

@Composable
private fun AmpliadaTiempo(e: PanelEstado, ahora: LocalDateTime) {
    val t = e.datos.tiempo.valor ?: run { Vacio("☁️", "Sin datos del tiempo ahora"); return }
    val plan = planRopa(e.config, t, ahora) ?: run { Vacio("☁️", "Sin plan de ropa ahora"); return }
    Row(verticalAlignment = Alignment.CenterVertically) {
        (plan.prendas + plan.extras).forEach { IconoPrenda(it.icono, Color(it.color), 56.dp) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Linea(plan.resumen, 20.sp, C.texto, FontWeight.SemiBold, maxLineas = 2)
            plan.consejo?.let { Linea("💡 $it", T.normal, C.amarillo, maxLineas = 2) }
            plan.tramos.forEach { Linea(it.texto(e.config.umbralLluvia), T.normal, C.suave, maxLineas = 2) }
        }
    }
    Seccion("Próximas 24 horas")
    val horas = t.casa.horas.filter { !it.t.isBefore(ahora.withMinute(0)) }.take(24)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        horas.forEach { h ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${h.t.hour}", fontSize = 11.sp, color = C.tenue)
                Text(emojiTiempo(h.codigo, esDeNoche(t.casa, h.t)), fontSize = 16.sp)
                Text("${h.temp.toInt()}°", fontSize = 12.sp, color = C.texto)
                Text(if (h.lluvia >= 20) "${h.lluvia}" else "", fontSize = 10.sp, color = C.azul)
            }
        }
    }
    // Curva de temperatura
    MiniGrafico(horas.map { it.temp }, C.naranja, Modifier.fillMaxWidth().height(70.dp).padding(vertical = 6.dp))
    Seccion("Próximos días")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        t.casa.dias.take(7).forEach { d ->
            Column(
                Modifier.width(118.dp).background(C.tarjeta2, RoundedCornerShape(16.dp)).padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(d.fecha.format(DateTimeFormatter.ofPattern("EEE d", ES)), fontSize = 14.sp, color = C.suave)
                Text(emojiTiempo(d.codigo), fontSize = 30.sp)
                Text("${grados(d.min)} / ${grados(d.max)}", fontSize = 15.sp, color = C.texto, fontWeight = FontWeight.Medium)
                Text(if (d.lluvia >= 20) "🌧 ${d.lluvia} %" else " ", fontSize = 12.sp, color = C.azul)
                d.amanecer?.let { Text("🌅 ${it.format(HM)}", fontSize = 11.sp, color = C.tenue) }
            }
        }
    }
}

@Composable
private fun DiaAgenda(t: String, l: List<com.tabletcontrol.datos.Evento>) {
    Seccion(t)
    if (l.isEmpty()) Linea("Nada", T.normal, C.tenue)
    l.forEach { ev ->
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(C.tarjeta2, RoundedCornerShape(12.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 5.dp, height = 30.dp).background(Color(ev.color or 0xFF000000.toInt()), RoundedCornerShape(3.dp)))
            Spacer(Modifier.width(10.dp))
            Text(
                when { ev.todoElDia -> "Todo el día"; t == "Esta semana" || t == "Exámenes" -> ev.inicio.format(DateTimeFormatter.ofPattern("EEE d · HH:mm", ES)); else -> ev.inicio.format(HM) + "–" + ev.fin.format(HM) },
                fontSize = 14.sp, color = C.suave, modifier = Modifier.width(150.dp)
            )
            Column(Modifier.weight(1f)) {
                Linea((if (ev.esImportante) "⭐ " else "") + ev.titulo, T.destacado, C.texto, FontWeight.Medium)
                if (ev.lugar.isNotBlank()) Linea("📍 ${ev.lugar}", T.pequeno, C.suave)
            }
        }
    }
}

@Composable
private fun AmpliadaAgenda(e: PanelEstado, ahora: LocalDateTime) {
    val a = e.datos.agenda.valor ?: run { Vacio("📅", "Cargando la agenda…"); return }
    DiaAgenda("Hoy", a.hoy.filter { it.todoElDia || it.fin.isAfter(ahora) })
    DiaAgenda("Mañana", a.manana)
    DiaAgenda("Esta semana", a.semana)
    if (a.examenes.isNotEmpty()) DiaAgenda("Exámenes", a.examenes)
}

@Composable
private fun AmpliadaFinanzas(e: PanelEstado, ahora: LocalDateTime) {
    val m = e.datos.mercados.valor ?: run { Vacio("📈", "Sin datos de mercados ahora"); return }
    val f = m.finanzas
    Linea(momentoMercado(ahora).titulo, 18.sp, C.texto, FontWeight.SemiBold)
    if (f != null && f.titular.isNotBlank()) Linea(f.titular, T.destacado, C.suave, maxLineas = 3)
    Seccion("Índices")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        m.indices.take(4).forEach { i ->
            Column(Modifier.weight(1f).background(C.tarjeta2, RoundedCornerShape(16.dp)).padding(12.dp)) {
                Linea(i.nombre, T.normal, C.suave)
                Text(signo(i.cambioPct), fontSize = 22.sp, color = colorCambio(i.cambioPct), fontWeight = FontWeight.SemiBold)
                MiniGrafico(i.puntos, colorCambio(i.cambioPct), Modifier.fillMaxWidth().height(60.dp), base = i.cierreAnterior)
            }
        }
    }
    f?.fondos?.forEach { fo ->
        Seccion("🏦 ${fo.nombre}  " + signo(fo.cambioPct))
        if (fo.titular.isNotBlank()) Linea(fo.titular, T.destacado, C.texto, maxLineas = 2)
        if (fo.porque.isNotBlank()) Linea(fo.porque, T.normal, C.suave, maxLineas = 5)
        if (fo.suben.isNotEmpty()) Linea("▲ " + fo.suben.joinToString(", "), T.normal, C.verde, maxLineas = 2)
        if (fo.bajan.isNotEmpty()) Linea("▼ " + fo.bajan.joinToString(", "), T.normal, C.rojo, maxLineas = 2)
        fo.vigilar.forEach { Linea("• $it", T.normal, C.suave, maxLineas = 2) }
    }
    val valores = if (momentoMercado(ahora) == Momento.SESION) m.directo.values.sortedByDescending { kotlin.math.abs(it.cambioPct ?: 0.0) }.map { it.nombre to it.cambioPct }
    else f?.valores?.map { it.nombre to (it.hoyPct ?: it.prePct) }.orEmpty()
    if (valores.isNotEmpty()) {
        Seccion("Tus acciones")
        valores.forEach { (n, p) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Linea(n, T.destacado, C.texto, modifier = Modifier.weight(1f))
                Text(signo(p), fontSize = T.destacado, color = colorCambio(p), fontWeight = FontWeight.SemiBold)
            }
        }
    }
    if (f != null && f.atencion.isNotEmpty()) { Seccion("Atención"); f.atencion.forEach { Linea("⚠️ $it", T.normal, C.naranja, maxLineas = 2) } }
}

@Composable
private fun AmpliadaVivienda(e: PanelEstado) {
    val v = e.datos.vpo.valor ?: run { Vacio("🏠", "Sin datos de VPO ahora"); return }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pastilla("${v.abiertas} abiertas", C.azul, T.normal)
        Pastilla("${v.enPresupuesto} en tu presupuesto", C.verde, T.normal)
        if (v.segundaMano > 0) Pastilla("${v.segundaMano} de segunda mano", C.violeta, T.normal)
    }
    Seccion("Más cerca de casa")
    v.cercanas.forEach { p ->
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(C.tarjeta2, RoundedCornerShape(12.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (p.solicitable) "🟢" else "⚪", fontSize = 14.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Linea(p.nombre, T.destacado, C.texto, FontWeight.Medium)
                Linea(listOfNotNull(p.zona.ifBlank { null }, String.format(ES, "%.1f km", p.km), p.prevista?.let { "prevista $it" } ?: p.estado.ifBlank { null }).joinToString(" · "), T.normal, C.suave)
            }
            p.desde?.let { Text(String.format(ES, "desde %,.0f €", it), fontSize = 16.sp, color = C.vivienda, fontWeight = FontWeight.SemiBold) }
        }
    }
    if (v.noticias.isNotEmpty()) Seccion("Novedades")
    v.noticias.forEach { n -> Linea((if (n.nueva) "🆕 " else "• ") + n.titulo + (if (n.fecha.isNotBlank()) " · ${n.fecha}" else ""), T.normal, if (n.nueva) C.amarillo else C.suave, maxLineas = 2) }
    Spacer(Modifier.height(6.dp))
    Linea("Datos actualizados: ${v.actualizado}", T.pequeno, C.tenue)
}

@Composable
private fun AmpliadaAire(e: PanelEstado) {
    val a = e.datos.aire.valor ?: run { Vacio("🍃", "Cargando la calidad del aire…"); return }
    Linea("Índice de calidad ahora: ${a.ica} · máximo hoy: ${a.icaMaxHoy} (" + com.tabletcontrol.datos.calidadTexto(a.icaMaxHoy).lowercase(ES) + ")", T.destacado, C.texto)
    Linea("NO₂ ${a.no2.toInt()} µg/m³ (máx. hoy ${a.no2MaxHoy.toInt()}) · PM2,5 ${a.pm25.toInt()} · ozono ${a.ozono.toInt()}", T.normal, C.suave)
    a.avisoNo2?.let { Linea(it, T.normal, C.naranja, maxLineas = 3) }
    Seccion("Polen hoy")
    a.polenes.sortedByDescending { it.maximo }.forEach { p ->
        val col = when (p.nivel) { "alto", "muy alto" -> C.rojo; "moderado" -> C.naranja; else -> C.verde }
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Linea("🌼 ${p.nombre}", T.destacado, C.texto, modifier = Modifier.width(220.dp))
            Box(Modifier.weight(1f).height(10.dp).background(C.tarjeta2, RoundedCornerShape(5.dp))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth((p.maximo / 200.0).coerceIn(0.03, 1.0).toFloat()).background(col, RoundedCornerShape(5.dp)))
            }
            Spacer(Modifier.width(10.dp))
            Text(p.nivel, fontSize = T.normal, color = col, modifier = Modifier.width(90.dp))
        }
    }
}

// ---------------------------------------------------------------- QR para emparejar

/** QR con la dirección de la tablet: el móvil lo escanea y queda conectado (o abre la página de la tablet). */
fun qr(texto: String, tam: Int = 512): Bitmap {
    val m = QRCodeWriter().encode(texto, BarcodeFormat.QR_CODE, tam, tam, mapOf(EncodeHintType.MARGIN to 1))
    val px = IntArray(tam * tam) { i -> if (m[i % tam, i / tam]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
    return Bitmap.createBitmap(px, tam, tam, Bitmap.Config.ARGB_8888)
}

@Composable
fun CapaQR(ip: String, puerto: Int, onCerrar: () -> Unit) {
    val url = "http://$ip:$puerto/"
    val img = remember(url) { runCatching { qr(url).asImageBitmap() }.getOrNull() }
    Box(Modifier.fillMaxSize().background(Color(0xE6000000)).clickable { onCerrar() }, contentAlignment = Alignment.Center) {
        Row(
            Modifier.background(Color.White, RoundedCornerShape(26.dp)).padding(28.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (img != null) Image(img, "QR", Modifier.size(300.dp))
            Spacer(Modifier.width(28.dp))
            Column(Modifier.width(360.dp)) {
                Text("Conecta tu móvil", fontSize = 28.sp, color = Color(0xFF14202E), fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Text("1. Abre «Panel móvil» en el móvil (misma wifi).", fontSize = 18.sp, color = Color(0xFF344054))
                Text("2. Configuración → Conexión → «Escanear QR».", fontSize = 18.sp, color = Color(0xFF344054))
                Text("3. Apunta a este código. ¡Listo!", fontSize = 18.sp, color = Color(0xFF344054))
                Spacer(Modifier.height(14.dp))
                Text(if (ip.isBlank()) "La tablet no tiene wifi" else "Dirección: $ip:$puerto", fontSize = 15.sp, color = Color(0xFF667085), textAlign = TextAlign.Start)
                Text("Con la cámara normal del móvil abre la página de la tablet.", fontSize = 13.sp, color = Color(0xFF98A2B3))
            }
        }
    }
}
