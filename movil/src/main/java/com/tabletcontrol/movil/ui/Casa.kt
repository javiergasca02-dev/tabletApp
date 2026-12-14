package com.tabletcontrol.movil.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.ItemCompra
import com.tabletcontrol.comun.Modulo
import com.tabletcontrol.comun.Nota
import com.tabletcontrol.movil.Fotos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private val PAD = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
private val SONIDOS = listOf("lluvia" to "🌧 Lluvia", "mar" to "🌊 Mar", "marron" to "🌑 Profundo", "blanco" to "⚪ Blanco")

private fun JSONObject?.conjunto(k: String): Set<String> = this?.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() } ?: emptySet()

/**
 * v3 · «Casa»: notas para la familia, lista de la compra, temporizadores, sonidos para dormir y fotos.
 * [tablet] es la ficha que publica la tablet (para ver qué notas se han leído y qué se ha comprado).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaCasa(
    cfg: ConfigPanel,
    guardar: (ConfigPanel) -> Unit,
    tablet: JSONObject?,
    orden: (ruta: String, cuerpo: JSONObject) -> Unit,
    aviso: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val ambito = rememberCoroutineScope()
    val casa = tablet?.optJSONObject("casa")
    val esV3 = tablet?.optBoolean("v3") == true
    val vistas = casa.conjunto("notasVistas")
    val compradas = casa.conjunto("compraHechos")

    Column(modifier.verticalScroll(rememberScrollState()).then(PAD)) {
        if (!esV3) SectionCard {
            Hint("Esto es para el «Panel de casa» (versión 3). Instala la variante v3 en la tablet para usarlo.", Warn)
        }

        // ---------------- Notas
        var nota by remember { mutableStateOf("") }
        var para by remember { mutableStateOf("") }
        val yo = remember { com.tabletcontrol.movil.AlmacenMovil(ctx).yo }
        val autor = cfg.personas.firstOrNull { it.id == yo }
        SectionCard(title = "Notas de casa", icon = "📝", subtitle = "Se quedan en la tablet hasta que las borres. Verás si alguien las ha leído.") {
            OutlinedTextField(nota, { nota = it }, label = { Text("Ej.: He dejado lentejas en la nevera") }, modifier = Modifier.fillMaxWidth())
            if (cfg.personas.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = para.isEmpty(), onClick = { para = "" }, label = { Text("Para todos") })
                cfg.personas.forEach { p -> FilterChip(selected = para == p.id, onClick = { para = p.id }, label = { Text("${p.emoji} ${p.nombre}") }) }
            }
            if (autor != null) Hint("Firmada por ${autor.emoji} ${autor.nombre}")
            Button(enabled = nota.isNotBlank(), onClick = {
                val n = Nota(UUID.randomUUID().toString().take(8), nota.trim(), autor?.nombre ?: cfg.nombre, System.currentTimeMillis(),
                    autor?.color ?: (cfg.notas.size % 5), para)
                guardar(cfg.copy(notas = (listOf(n) + cfg.notas).take(12)))
                nota = ""
            }, modifier = Modifier.padding(top = 6.dp)) { Text("Poner en la tablet") }
            cfg.notas.forEach { n ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(n.texto, style = MaterialTheme.typography.bodyLarge)
                        Hint((if (n.id in vistas) "✓ Leída" else "Sin leer") + " · " + SimpleDateFormat("EEE d, HH:mm", Locale.forLanguageTag("es")).format(Date(n.hora)),
                            if (n.id in vistas) Up else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { guardar(cfg.copy(notas = cfg.notas.filter { it.id != n.id })) }) { Text("Borrar") }
                }
            }
        }

        // ---------------- Compra
        var cosa by remember { mutableStateOf("") }
        SectionCard(title = "Lista de la compra", icon = "🛒", subtitle = "En la tablet se tacha con un toque; aquí ves lo que ya está.") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(cosa, { cosa = it }, label = { Text("Leche, pan…") }, singleLine = true, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(enabled = cosa.isNotBlank(), onClick = {
                    // Varias de golpe separadas por comas
                    val nuevas = cosa.split(',').map { it.trim() }.filter { it.isNotBlank() }.map { ItemCompra(UUID.randomUUID().toString().take(8), it.replaceFirstChar { c -> c.uppercase() }) }
                    guardar(cfg.copy(compra = cfg.compra + nuevas))
                    cosa = ""
                }) { Text("Añadir") }
            }
            cfg.compra.forEach { i ->
                val hecho = i.id in compradas
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text((if (hecho) "☑ " else "☐ ") + i.texto, style = MaterialTheme.typography.bodyLarge,
                        textDecoration = if (hecho) TextDecoration.LineThrough else null,
                        color = if (hecho) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f))
                    TextButton(onClick = { guardar(cfg.copy(compra = cfg.compra.filter { it.id != i.id })) }) { Text("✕") }
                }
            }
            if (cfg.compra.any { it.id in compradas }) TextButton(onClick = { guardar(cfg.copy(compra = cfg.compra.filter { it.id !in compradas })) }) {
                Text("Quitar lo ya comprado")
            }
        }

        // ---------------- Temporizador
        SectionCard(title = "Temporizador en la tablet", icon = "⏲️", subtitle = "Suena en la tablet; útil si estás cocinando y el móvil está lejos.") {
            casa?.optJSONArray("temporizadores")?.let { a ->
                (0 until a.length()).mapNotNull { a.optJSONObject(it) }.forEach { t ->
                    Hint("⏳ ${t.optString("nombre")} · acaba a las ${SimpleDateFormat("HH:mm", Locale.US).format(Date(t.optLong("fin")))}")
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(3, 5, 10, 15, 20, 30, 45, 60).forEach { m ->
                    OutlinedButton(onClick = { orden("/temporizador", JSONObject().put("minutos", m)) }) { Text("$m min") }
                }
            }
        }

        // ---------------- Sonido para dormir
        var tipo by remember { mutableStateOf("lluvia") }
        SectionCard(title = "Sonido para dormir", icon = "🌙", subtitle = "Lo genera la tablet, sin internet, y se apaga poco a poco al final.") {
            casa?.optJSONObject("sonido")?.let { s ->
                Text("Sonando: ${SONIDOS.firstOrNull { it.first == s.optString("tipo") }?.second ?: ""} hasta las ${SimpleDateFormat("HH:mm", Locale.US).format(Date(s.optLong("hasta")))}",
                    style = MaterialTheme.typography.bodyLarge, color = Up)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SONIDOS.forEach { (id, t) -> FilterChip(selected = tipo == id, onClick = { tipo = id }, label = { Text(t) }) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 45, 60, 90).forEach { m ->
                    FilledTonalButton(onClick = { orden("/sonido", JSONObject().put("sonido", tipo).put("minutos", m)) }) { Text("$m min") }
                }
                OutlinedButton(onClick = { orden("/sonido", JSONObject().put("sonido", "parar")) }) { Text("■ Parar") }
            }
        }

        // ---------------- Fotos
        var enviando by remember { mutableStateOf("") }
        val elegir = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris: List<Uri> ->
            if (uris.isEmpty()) return@rememberLauncherForActivityResult
            ambito.launch {
                var ok = 0
                uris.forEachIndexed { i, u ->
                    enviando = "Enviando ${i + 1} de ${uris.size}…"
                    val b64 = withContext(Dispatchers.Default) { Fotos.preparar(ctx, u) } ?: return@forEachIndexed
                    if (withContext(Dispatchers.IO) { Fotos.enviar(ctx, b64) } > 0) ok++
                }
                enviando = ""
                aviso(if (ok > 0) "📷 $ok ${if (ok == 1) "foto enviada" else "fotos enviadas"} a la tablet" else "⚠️ No se encontró la tablet en la wifi")
            }
        }
        SectionCard(title = "Marco de fotos", icon = "🖼️",
            subtitle = "Cuando nadie toca la tablet un rato, enseña tus fotos con la hora y el tiempo. Se envían por la wifi de casa.") {
            Text("Qué fotos enseña", style = MaterialTheme.typography.bodyLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("predefinidas" to "🏞️ Paisajes", "mias" to "📷 Mis fotos", "ambas" to "Las dos").forEach { (id, t) ->
                    FilterChip(selected = cfg.marcoFuente == id, onClick = { guardar(cfg.copy(marcoFuente = id)) }, label = { Text(t) })
                }
            }
            Hint("Paisajes: la tablet descarga sola unas 24 fotos y cambia algunas cada día. Si eliges «Mis fotos» y no hay ninguna, salen los paisajes.")
            casa?.let { Hint("En la tablet: ${it.optInt("fotosDef")} paisajes y ${it.optInt("fotos")} fotos tuyas (máximo 60).") }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                Button(enabled = enviando.isEmpty(), onClick = { elegir.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Text(enviando.ifEmpty { "Enviar mis fotos" })
                }
                OutlinedButton(onClick = { orden("/fotos/borrar", JSONObject()) }) { Text("Borrar todas") }
            }
            ValueStepper("Empieza tras", cfg.marcoTrasMin, 0..60, 5, format = { if (it == 0) "nunca" else "$it min" }) { guardar(cfg.copy(marcoTrasMin = it)) }
            ValueStepper("Cada foto", cfg.marcoSeg, 5..120, 5, format = { "$it s" }) { guardar(cfg.copy(marcoSeg = it)) }
        }
    }
}

/** v3 · Qué tarjetas lleva el panel y en qué orden (se ven las 6 primeras). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaModulos(cfg: ConfigPanel, guardar: (ConfigPanel) -> Unit, modifier: Modifier = Modifier) {
    val activos = cfg.modulos.mapNotNull { Modulo.de(it) }
    val resto = Modulo.entries.filter { it !in activos }
    fun poner(l: List<Modulo>) = guardar(cfg.copy(modulos = l.map { it.id }))
    Column(modifier.verticalScroll(rememberScrollState()).then(PAD)) {
        SectionCard(title = "Aspecto de la tablet", icon = "🎨") {
            Text("Tema", style = MaterialTheme.typography.bodyLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("auto" to "🌗 Automático", "claro" to "☀️ Claro", "oscuro" to "🌙 Oscuro").forEach { (id, t) ->
                    FilterChip(selected = cfg.tema == id, onClick = { guardar(cfg.copy(tema = id)) }, label = { Text(t) })
                }
            }
            Hint("Automático: claro de 8 a 20 h y oscuro el resto. De noche siempre oscuro.")
            Spacer(Modifier.width(1.dp))
            Text("Colores", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("hora" to "🕒 Según la hora", "mar" to "🌊 Mar", "bosque" to "🌲 Bosque", "lavanda" to "💜 Lavanda", "fuego" to "🔥 Fuego").forEach { (id, t) ->
                    FilterChip(selected = cfg.paleta == id, onClick = { guardar(cfg.copy(paleta = id)) }, label = { Text(t) })
                }
            }
        }
        SectionCard(subtitle = "Con 3 tarjetas o menos, cada una ocupa una columna entera y se ve en grande (lo normal: qué ponerte, mercado y vivienda con mapa). Con más, 3 columnas de 2. Ordénalas con las flechas.") {
            Hint("Solo para el «Panel de casa» (v3). La v1 y la v2 tienen su diseño fijo.")
        }
        activos.forEachIndexed { i, m ->
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(m.emoji, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text((if (i < 6) "${i + 1}. " else "") + m.titulo, style = MaterialTheme.typography.titleMedium,
                            color = if (i < 6) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                        Hint(when { activos.size <= 3 -> "Columna ${i + 1}, en grande"; i < 6 -> "Columna ${i / 2 + 1}, ${if (i % 2 == 0) "arriba" else "abajo"}"; else -> "No cabe: sube otra para verla" })
                    }
                    TextButton(enabled = i > 0, onClick = { poner(activos.toMutableList().apply { add(i - 1, removeAt(i)) }) }) { Text("▲") }
                    TextButton(enabled = i < activos.size - 1, onClick = { poner(activos.toMutableList().apply { add(i + 1, removeAt(i)) }) }) { Text("▼") }
                    TextButton(enabled = activos.size > 1, onClick = { poner(activos - m) }) { Text("✕") }
                }
            }
        }
        if (resto.isNotEmpty()) {
            Etiqueta("Añadir")
            resto.forEach { m ->
                MenuCard(m.emoji, m.titulo, m.descripcion) { poner(activos + m) }
            }
        }
        TextButton(onClick = { poner(Modulo.POR_DEFECTO) }) { Text("Volver a las de siempre") }
    }
}
