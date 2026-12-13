package com.tabletcontrol.ui

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabletcontrol.Casa
import com.tabletcontrol.EstadoCasa
import com.tabletcontrol.PanelEstado
import com.tabletcontrol.TipoSonido
import com.tabletcontrol.comun.Modulo
import com.tabletcontrol.datos.emojiTiempo
import com.tabletcontrol.datos.grados
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

// Versión 3 · "Panel de casa": tarjetas a elegir, notas, compra, temporizadores, marco de fotos y sonidos

private val HM = DateTimeFormatter.ofPattern("HH:mm")
private val COLORES_NOTA = listOf(Color(0xFFFFE082), Color(0xFFA5D6A7), Color(0xFF90CAF9), Color(0xFFF48FB1), Color(0xFFCE93D8))

/** Pantalla de día de la v3: 3 columnas × 2 filas con las tarjetas que elijas en el móvil. */
@Composable
fun RejillaModulos(e: PanelEstado, casa: EstadoCasa, ahora: LocalDateTime, modifier: Modifier = Modifier) {
    val ids = e.config.modulos.mapNotNull { Modulo.de(it) }.distinct().ifEmpty { Modulo.POR_DEFECTO }.take(6)
    val columnas = ids.chunked(2)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        columnas.forEach { col ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                col.forEachIndexed { i, m ->
                    // La primera de cada columna algo más alta
                    TarjetaModulo(m, e, casa, ahora, Modifier.weight(if (col.size == 1) 1f else if (i == 0) 1.15f else 0.85f))
                }
            }
        }
    }
}

@Composable
fun TarjetaModulo(m: Modulo, e: PanelEstado, casa: EstadoCasa, ahora: LocalDateTime, modifier: Modifier = Modifier) {
    when (m) {
        Modulo.ROPA -> TarjetaRopa(e, ahora, modifier)
        Modulo.SALIDA -> TarjetaSalida(e, ahora, modifier)
        Modulo.AGENDA -> TarjetaAgenda(e, ahora, modifier)
        Modulo.COSAS -> TarjetaCosas(e, ahora, modifier)
        Modulo.FINANZAS -> TarjetaFinanzas(e, ahora, modifier)
        Modulo.ENTORNO -> TarjetaEntorno(e, modifier)
        Modulo.NOTAS -> TarjetaNotas(e, casa, modifier)
        Modulo.COMPRA -> TarjetaCompra(e, casa, modifier)
        Modulo.TEMPORIZADOR -> TarjetaTemporizador(casa, modifier)
    }
}

// ---------------------------------------------------------------- Notas de casa

@Composable
fun TarjetaNotas(e: PanelEstado, casa: EstadoCasa, modifier: Modifier = Modifier) {
    val notas = e.config.notas.sortedByDescending { it.hora }
    val sinLeer = notas.count { it.id !in casa.notasVistas }
    Tarjeta("Notas de casa", "📝", C.cosas, modifier, derecha = if (sinLeer > 0) "$sinLeer sin leer" else "", colorDerecha = C.naranja) {
        if (notas.isEmpty()) {
            Linea("Escribe una nota desde el móvil y saldrá aquí", T.pequeno, C.tenue, maxLineas = 2)
            return@Tarjeta
        }
        notas.take(4).forEach { n ->
            val leida = n.id in casa.notasVistas
            val color = COLORES_NOTA[(n.color.takeIf { it in COLORES_NOTA.indices } ?: (n.id.hashCode() and 0x7fffffff) % COLORES_NOTA.size)]
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    .background(color.copy(alpha = if (leida) 0.10f else 0.22f), RoundedCornerShape(10.dp))
                    .clickable { Casa.marcarNota(n.id) }
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Linea(n.texto, T.normal, if (leida) C.suave else C.texto, if (leida) FontWeight.Normal else FontWeight.Medium, maxLineas = 3)
                    if (n.de.isNotBlank()) Linea("— ${n.de}", T.mini, C.tenue)
                }
                Text(if (leida) "✓" else "NUEVA", fontSize = if (leida) 14.sp else 10.sp, color = if (leida) C.verde else color, fontWeight = FontWeight.Bold)
            }
        }
        if (sinLeer > 0) Linea("Toca una nota para marcarla como leída", T.mini, C.tenue)
    }
}

// ---------------------------------------------------------------- Lista de la compra

@Composable
fun TarjetaCompra(e: PanelEstado, casa: EstadoCasa, modifier: Modifier = Modifier) {
    val items = e.config.compra
    val faltan = items.count { it.id !in casa.compraHechos }
    Tarjeta("Lista de la compra", "🛒", C.verde, modifier, derecha = if (items.isNotEmpty()) "faltan $faltan" else "") {
        if (items.isEmpty()) {
            Linea("La lista está vacía. Añade cosas desde el móvil.", T.pequeno, C.tenue, maxLineas = 2)
            return@Tarjeta
        }
        // Lo que falta primero; lo tachado al final
        val orden = items.sortedBy { it.id in casa.compraHechos }
        val mitad = (orden.size + 1) / 2
        Row(Modifier.fillMaxWidth()) {
            listOf(orden.take(mitad), orden.drop(mitad)).forEach { col ->
                Column(Modifier.weight(1f)) {
                    col.take(7).forEach { it ->
                        val hecho = it.id in casa.compraHechos
                        Row(Modifier.fillMaxWidth().clickable { Casa.tacharCompra(it.id) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (hecho) "☑" else "☐", fontSize = 15.sp, color = if (hecho) C.verde else C.suave)
                            Spacer(Modifier.width(6.dp))
                            Text(it.texto, fontSize = T.normal, color = if (hecho) C.tenue else C.texto, maxLines = 1,
                                textDecoration = if (hecho) TextDecoration.LineThrough else null)
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Temporizadores

@Composable
fun TarjetaTemporizador(casa: EstadoCasa, modifier: Modifier = Modifier) {
    // Cuenta atrás al segundo solo si hay alguno en marcha
    var ahora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(casa.temporizadores) {
        while (casa.temporizadores.isNotEmpty()) { ahora = System.currentTimeMillis(); delay(1_000L) }
    }
    Tarjeta("Temporizadores", "⏲", C.naranja, modifier) {
        casa.temporizadores.forEach { t ->
            val s = ((t.fin - ahora) / 1000L).coerceAtLeast(0)
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("%d:%02d".format(s / 60, s % 60), fontSize = 26.sp, color = C.naranja, fontWeight = FontWeight.Light, modifier = Modifier.width(96.dp))
                Linea(t.nombre, T.normal, C.suave, modifier = Modifier.weight(1f))
                Text("✕", fontSize = 18.sp, color = C.tenue, modifier = Modifier.clickable { Casa.quitarTemporizador(t.id) }.padding(6.dp))
            }
        }
        if (casa.temporizadores.isEmpty()) Linea("Toca un tiempo para empezar", T.pequeno, C.tenue)
        Spacer(Modifier.height(6.dp))
        listOf(listOf(1, 3, 5, 10), listOf(15, 20, 30, 45)).forEach { fila ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                fila.forEach { m ->
                    Box(
                        Modifier.weight(1f).height(34.dp)
                            .background(C.tarjeta2, RoundedCornerShape(10.dp))
                            .border(1.dp, C.borde, RoundedCornerShape(10.dp))
                            .clickable { Casa.temporizador(m) },
                        contentAlignment = Alignment.Center
                    ) { Text("$m′", fontSize = 15.sp, color = C.texto) }
                }
            }
        }
    }
}

/** Temporizador terminado: pantalla entera, toca para callar. */
@Composable
fun CapaTimbre(nombre: String) {
    Column(
        Modifier.fillMaxSize().background(Color(0xF0201205)).clickable { Casa.pararTimbre() },
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("⏲", fontSize = 90.sp)
        Text("¡Tiempo!", fontSize = 64.sp, color = C.naranja, fontWeight = FontWeight.Bold)
        Text(nombre, fontSize = 26.sp, color = C.texto)
        Spacer(Modifier.height(24.dp))
        Text("Toca para parar", fontSize = 20.sp, color = C.suave)
    }
}

// ---------------------------------------------------------------- Marco de fotos

/** ¿Toca enseñar el marco? De día, con fotos, sin tocar la pantalla un rato. */
fun tocaMarco(e: PanelEstado, casa: EstadoCasa, ahoraMs: Long, forzado: Boolean): Boolean =
    casa.fotos > 0 && (forzado || (e.config.marcoTrasMin > 0 && ahoraMs - casa.ultimoToque > e.config.marcoTrasMin * 60_000L))

@Composable
fun MarcoFotos(e: PanelEstado, ahora: LocalDateTime) {
    val archivos = remember(Casa.actual.fotos) { Casa.fotos().shuffled() }
    var i by remember { mutableIntStateOf(0) }
    var foto by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(archivos) {
        while (archivos.isNotEmpty()) {
            val f = archivos[i % archivos.size]
            foto = withContext(Dispatchers.IO) { Casa.cargar(f) }
            delay(e.config.marcoSeg.coerceIn(5, 300) * 1000L)
            i++
        }
    }
    // Movimiento lento (y evita marcas en la pantalla)
    val zoom by rememberInfiniteTransition(label = "marco").animateFloat(
        1.0f, 1.08f, infiniteRepeatable(tween(30_000, easing = LinearEasing), RepeatMode.Reverse), label = "zoom"
    )
    Box(Modifier.fillMaxSize().background(Color.Black).clipToBounds()) {
        Crossfade(foto, animationSpec = tween(1_500), label = "foto") { b ->
            if (b != null) Image(
                b.asImageBitmap(), null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = zoom; scaleY = zoom }
            )
        }
        // Hora, tiempo y lo próximo abajo a la izquierda
        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                .padding(horizontal = 28.dp, vertical = 20.dp)
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(ahora.format(HM), fontSize = 72.sp, color = Color.White, fontWeight = FontWeight.Light)
                Spacer(Modifier.width(20.dp))
                e.datos.tiempo.valor?.casa?.horas?.firstOrNull { !it.t.isBefore(ahora.withMinute(0)) }?.let { h ->
                    Text("${emojiTiempo(h.codigo)} ${grados(h.temp)}", fontSize = 34.sp, color = Color.White, modifier = Modifier.padding(bottom = 12.dp))
                }
            }
            val sinLeer = e.config.notas.count { it.id !in Casa.actual.notasVistas }
            val ev = e.datos.agenda.valor?.hoy?.firstOrNull { it.todoElDia || it.fin.isAfter(ahora) }
            val linea = listOfNotNull(
                ev?.let { "📅 " + (if (it.todoElDia) "" else it.inicio.format(HM) + " ") + it.titulo },
                if (sinLeer > 0) "📝 $sinLeer ${if (sinLeer == 1) "nota nueva" else "notas nuevas"}" else null
            ).joinToString("   ·   ")
            if (linea.isNotBlank()) Text(linea, fontSize = 18.sp, color = Color(0xFFE0E0E0), maxLines = 1)
            Text("Toca para volver al panel", fontSize = 12.sp, color = Color(0x99FFFFFF))
        }
    }
}

// ---------------------------------------------------------------- Sonidos para dormir

@Composable
fun BotonSonido(casa: EstadoCasa, onAbrir: () -> Unit, modifier: Modifier = Modifier) {
    val s = casa.sonido
    Row(
        modifier.background(Color(0xFF12161C), RoundedCornerShape(20.dp)).clickable { onAbrir() }.padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(if (s != null) s.tipo.emoji else "🌧", fontSize = 18.sp)
        Spacer(Modifier.width(8.dp))
        Text(
            if (s != null) "${s.tipo.titulo} hasta las " + java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date(s.hasta))
            else "Sonido para dormir",
            fontSize = 15.sp, color = C.suave
        )
    }
}

@Composable
fun SelectorSonido(casa: EstadoCasa, onCerrar: () -> Unit) {
    var tipo by remember { mutableStateOf(casa.sonido?.tipo ?: TipoSonido.LLUVIA) }
    Box(Modifier.fillMaxSize().background(Color(0xE6000000)).clickable { onCerrar() }, contentAlignment = Alignment.Center) {
        Column(
            Modifier.background(C.tarjeta, RoundedCornerShape(20.dp)).clickable(enabled = false) {}.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Sonido para dormir", fontSize = 24.sp, color = C.texto, fontWeight = FontWeight.SemiBold)
            Text("Se genera en la tablet, sin internet, y se apaga poco a poco", fontSize = 13.sp, color = C.tenue)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TipoSonido.entries.forEach { t ->
                    Column(
                        Modifier.size(110.dp, 90.dp)
                            .background(if (t == tipo) C.azul.copy(alpha = 0.25f) else C.tarjeta2, RoundedCornerShape(14.dp))
                            .border(1.dp, if (t == tipo) C.azul else C.borde, RoundedCornerShape(14.dp))
                            .clickable { tipo = t },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                    ) {
                        Text(t.emoji, fontSize = 28.sp)
                        Text(t.titulo, fontSize = 14.sp, color = C.texto)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(15, 30, 45, 60, 90).forEach { m ->
                    Box(
                        Modifier.size(78.dp, 50.dp).background(C.tarjeta2, RoundedCornerShape(12.dp))
                            .clickable { Casa.sonido(tipo, m); onCerrar() },
                        contentAlignment = Alignment.Center
                    ) { Text("$m min", fontSize = 16.sp, color = C.texto) }
                }
            }
            if (casa.sonido != null) {
                Spacer(Modifier.height(14.dp))
                Text("■ Parar", fontSize = 18.sp, color = C.rojo, modifier = Modifier.clickable { Casa.pararSonido(); onCerrar() }.padding(10.dp))
            }
        }
    }
}
