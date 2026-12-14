package com.tabletcontrol.movil.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.Operacion
import com.tabletcontrol.datos.Datos
import com.tabletcontrol.datos.calcularCartera
import com.tabletcontrol.datos.resumenCartera
import com.tabletcontrol.movil.elegirFechaHora
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import java.util.UUID

private val ES = Locale.forLanguageTag("es-ES")
private fun eur(v: Double?) = v?.let { String.format(ES, "%,.2f\u00A0€", it) } ?: "—"
private fun eurS(v: Double?) = v?.let { (if (it >= 0) "+" else "−") + String.format(ES, "%,.2f\u00A0€", kotlin.math.abs(it)) } ?: "—"
private fun num(t: String) = t.replace(",", ".").trim().toDoubleOrNull()
private fun cant(v: Double) = java.math.BigDecimal(v).setScale(4, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
private fun fechaBonita(iso: String) = runCatching { LocalDate.parse(iso).format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", ES)) }.getOrDefault(iso.ifBlank { "sin fecha" })

/**
 * Mi cartera: apuntas compras y ventas; calcula posiciones (FIFO), lo ganado al vender y el histórico.
 * Todo se queda en el móvil y la tablet (por la wifi), nunca en internet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaCartera(cfg: ConfigPanel, guardar: (ConfigPanel) -> Unit, datos: Datos, modifier: Modifier = Modifier) {
    val est = calcularCartera(cfg.operaciones)
    val m = datos.mercados.valor
    val r = m?.let { resumenCartera(cfg, it) }
    val anio = LocalDate.now().year
    var formulario by remember { mutableStateOf<Boolean?>(null) } // true = compra, false = venta
    var editar by remember { mutableStateOf<Operacion?>(null) }
    var pestana by remember { mutableStateOf(0) }

    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
        // ---- Resumen
        SectionCard(title = "Resumen", icon = "💼") {
            // Lo de hoy, en una frase y con la gráfica de toda la cartera junta
            r?.diaEur?.let { dia ->
                Text((if (dia >= 0) "Hoy +" else "Hoy −") + eur(kotlin.math.abs(dia)) + " (" + signo(r.diaPct) + ")",
                    style = MaterialTheme.typography.headlineSmall, color = colorCambio(r.diaPct))
                val serie = m?.let { com.tabletcontrol.datos.serieCartera(cfg, it).first }.orEmpty()
                if (serie.size >= 2) MiniGrafico(serie, colorCambio(serie.last()), Modifier.fillMaxWidth().height(56.dp).padding(vertical = 4.dp), base = 0.0)
                Spacer(Modifier.height(6.dp))
            }
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Hint("Invertido ahora")
                    Text(eur(r?.invertidoEur ?: est.posiciones.sumOf { it.invertidoEur }), style = MaterialTheme.typography.titleMedium)
                }
                Column(Modifier.weight(1f)) {
                    Hint("Vale ahora")
                    Text(eur(r?.valorEur), style = MaterialTheme.typography.titleMedium)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Hint("Si vendieras hoy")
                    Text(eurS(r?.gananciaEur) + (r?.gananciaPct?.let { "  " + signo(it) } ?: ""), style = MaterialTheme.typography.titleMedium, color = colorCambio(r?.gananciaPct))
                }
                Column(Modifier.weight(1f)) {
                    Hint("Ganado vendiendo en $anio")
                    val g = est.realizadoEn(anio)
                    Text(eurS(g), style = MaterialTheme.typography.titleMedium, color = colorCambio(g))
                }
            }
            if (est.ventas.isNotEmpty()) Hint("Ganado vendiendo desde el principio: ${eurS(est.realizadoTotal)}")
            est.avisos.forEach { Hint("⚠️ $it", Warn) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                Button(onClick = { formulario = true }) { Text("＋ Compra") }
                FilledTonalButton(onClick = { formulario = false }, enabled = est.posiciones.isNotEmpty()) { Text("－ Venta") }
            }
        }
        // ---- Pasar la cartera antigua a operaciones
        if (cfg.operaciones.isEmpty() && cfg.cartera.isNotEmpty()) SectionCard {
            Text("Tenías tu cartera apuntada como totales. Pásala a operaciones para poder registrar ventas.", style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = {
                val hoy = LocalDate.now().toString()
                guardar(cfg.copy(operaciones = cfg.cartera.map { Operacion(UUID.randomUUID().toString().take(8), hoy, it.simbolo, it.nombre, true, it.cantidad, it.invertidoEur, "Cartera inicial") }))
            }) { Text("Pasar a operaciones (con fecha de hoy)") }
        }
        // ---- Pestañas
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
            listOf("Posiciones", "Ventas e histórico", "Operaciones").forEachIndexed { i, t ->
                FilterChip(selected = pestana == i, onClick = { pestana = i }, label = { Text(t) })
            }
        }
        when (pestana) {
            0 -> {
                if (est.posiciones.isEmpty() && cfg.cartera.isEmpty()) SectionCard { Hint("Apunta tu primera compra con «＋ Compra».") }
                (r?.filas ?: emptyList()).filter { f -> est.posiciones.any { it.simbolo == f.simbolo } || cfg.operaciones.isEmpty() }.forEach { f ->
                    val p = est.posiciones.firstOrNull { it.simbolo == f.simbolo } ?: cfg.cartera.firstOrNull { it.simbolo == f.simbolo }
                    SectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(f.nombre, style = MaterialTheme.typography.titleMedium)
                                Hint("${p?.let { cant(it.cantidad) } ?: "?"} acciones · coste ${eur(p?.invertidoEur)} · hoy ${signo(f.diaPct)}")
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(eur(f.valorEur), style = MaterialTheme.typography.titleMedium)
                                Text(eurS(f.gananciaEur) + "  " + signo(f.gananciaPct), color = colorCambio(f.gananciaPct), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                if (r == null && est.posiciones.isNotEmpty()) est.posiciones.forEach { p ->
                    SectionCard { Text(p.nombre, style = MaterialTheme.typography.titleMedium); Hint("${cant(p.cantidad)} acciones · coste ${eur(p.invertidoEur)} (sin precios ahora)") }
                }
            }
            1 -> {
                if (est.ventas.isEmpty()) SectionCard { Hint("Cuando registres una venta, aquí verás lo que ganaste o perdiste con ella.") }
                else {
                    SectionCard(title = "Ganado vendiendo") {
                        est.porAnio.forEach { (a, g) ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                Text(a, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                Text(eurS(g), style = MaterialTheme.typography.bodyLarge, color = colorCambio(g), fontWeight = FontWeight.SemiBold)
                            }
                        }
                        val acum = est.acumulado
                        if (acum.size >= 2) {
                            Spacer(Modifier.height(6.dp))
                            MiniGrafico(listOf(0.0) + acum, colorCambio(acum.last()), Modifier.fillMaxWidth().height(80.dp), base = 0.0)
                            Hint("Ganancia acumulada venta a venta")
                        }
                    }
                    est.ventas.forEach { v ->
                        SectionCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(v.nombre, style = MaterialTheme.typography.titleMedium)
                                    Hint("${fechaBonita(v.fecha)} · vendes ${cant(v.cantidad)} · costaron ${eur(v.costeEur)} · recibes ${eur(v.ingresoEur)}")
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(eurS(v.gananciaEur), color = colorCambio(v.gananciaEur), style = MaterialTheme.typography.titleMedium)
                                    Text(signo(v.gananciaPct), color = colorCambio(v.gananciaPct), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                if (cfg.operaciones.isEmpty()) SectionCard { Hint("Aún no hay operaciones.") }
                cfg.operaciones.sortedByDescending { it.fecha }.forEach { o ->
                    SectionCard(onClick = { editar = o }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Pill(if (o.compra) "COMPRA" else "VENTA", if (o.compra) Info else Up, bold = true)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(o.nombre.ifBlank { o.simbolo }, style = MaterialTheme.typography.bodyLarge)
                                Hint("${fechaBonita(o.fecha)} · ${cant(o.cantidad)} acciones · ${eur(o.importeEur)}" + (if (o.nota.isNotBlank()) " · ${o.nota}" else ""))
                            }
                            Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Hint("Las ventas se restan de las compras más antiguas primero (FIFO), como hace Hacienda. Todo se queda en el móvil y la tablet (por la wifi de casa).")
    }

    // ---- Formulario de compra / venta (o edición)
    val modo = formulario ?: editar?.compra
    if (modo != null) {
        FormularioOperacion(
            cfg = cfg, datos = datos, compra = modo, inicial = editar,
            onGuardar = { op -> guardar(cfg.copy(operaciones = cfg.operaciones.filter { it.id != op.id } + op)); formulario = null; editar = null },
            onBorrar = editar?.let { e -> { guardar(cfg.copy(operaciones = cfg.operaciones.filter { it.id != e.id })); editar = null } },
            onCerrar = { formulario = null; editar = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormularioOperacion(
    cfg: ConfigPanel, datos: Datos, compra: Boolean, inicial: Operacion?,
    onGuardar: (Operacion) -> Unit, onBorrar: (() -> Unit)?, onCerrar: () -> Unit
) {
    val ctx = LocalContext.current
    val est = calcularCartera(cfg.operaciones.filter { it.id != inicial?.id })
    var sim by remember { mutableStateOf(inicial?.simbolo ?: "") }
    var nom by remember { mutableStateOf(inicial?.nombre ?: "") }
    var fecha by remember { mutableStateOf(inicial?.fecha ?: LocalDate.now().toString()) }
    var cantidad by remember { mutableStateOf(inicial?.cantidad?.let { cant(it) } ?: "") }
    var importe by remember { mutableStateOf(inicial?.importeEur?.toString() ?: "") }
    var nota by remember { mutableStateOf(inicial?.nota ?: "") }
    val tengo = est.posiciones.firstOrNull { it.simbolo == sim }
    // Sugerencias: en venta, lo que tienes; en compra, también tus acciones de finanzas_app
    val sugeridas = if (compra) (est.posiciones.map { it.simbolo to it.nombre } +
        datos.mercados.valor?.finanzas?.valores.orEmpty().map { it.simbolo to it.nombre }).distinctBy { it.first }
    else est.posiciones.map { it.simbolo to it.nombre }
    // Vista previa de la ganancia de la venta
    val previa = if (!compra && num(cantidad) != null && num(importe) != null && sim.isNotBlank()) {
        val op = Operacion("previa", fecha, sim, nom, false, num(cantidad)!!, num(importe)!!)
        calcularCartera(cfg.operaciones.filter { it.id != inicial?.id } + op).ventas.firstOrNull { it.fecha == fecha && it.simbolo == sim && it.cantidad > 0 }
    } else null

    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(if (compra) "Compra" else "Venta") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (sugeridas.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    sugeridas.forEach { (s, n) -> FilterChip(selected = sim == s, onClick = { sim = s; nom = n }, label = { Text(n.take(18)) }) }
                }
                if (compra) {
                    OutlinedTextField(sim, { sim = it.uppercase().trim() }, label = { Text("Símbolo (NVDA, SAN.MC…)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(nom, { nom = it }, label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                }
                if (!compra && tengo != null) Hint("Tienes ${cant(tengo.cantidad)} acciones (te costaron ${eur(tengo.invertidoEur)})")
                OutlinedButton(onClick = {
                    elegirFechaHora(ctx, runCatching { SimpleDateFormat("yyyy-MM-dd", ES).parse(fecha)?.time }.getOrNull() ?: 0L) { ms ->
                        fecha = SimpleDateFormat("yyyy-MM-dd", ES).format(Date(ms))
                    }
                }, modifier = Modifier.padding(top = 6.dp)) { Text("📅 " + fechaBonita(fecha)) }
                Row(Modifier.padding(top = 4.dp)) {
                    OutlinedTextField(cantidad, { cantidad = it }, label = { Text("Acciones") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(importe, { importe = it }, label = { Text(if (compra) "Pagado total\u00A0€" else "Recibido total\u00A0€") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                Hint(if (compra) "Con comisiones incluidas (lo que salió de tu cuenta)." else "Ya descontadas las comisiones (lo que entró en tu cuenta).")
                OutlinedTextField(nota, { nota = it }, label = { Text("Nota (opcional)") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                previa?.let { v ->
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text("Con esta venta " + (if (v.gananciaEur >= 0) "ganas " else "pierdes ") + eur(kotlin.math.abs(v.gananciaEur)) + " (" + signo(v.gananciaPct) + ")",
                        style = MaterialTheme.typography.titleMedium, color = colorCambio(v.gananciaEur))
                    Hint("Esas acciones te costaron ${eur(v.costeEur)}")
                }
                if (!compra && tengo != null && (num(cantidad) ?: 0.0) > tengo.cantidad + 1e-9) Hint("⚠️ Vendes más acciones de las que tienes", Warn)
            }
        },
        confirmButton = {
            TextButton(enabled = sim.isNotBlank() && (num(cantidad) ?: 0.0) > 0 && (num(importe) ?: -1.0) >= 0, onClick = {
                onGuardar(Operacion(inicial?.id ?: UUID.randomUUID().toString().take(8), fecha, sim, nom.ifBlank { sim }, compra, num(cantidad)!!, num(importe)!!, nota.trim()))
            }) { Text("Guardar") }
        },
        dismissButton = {
            Row {
                if (onBorrar != null) TextButton(onClick = onBorrar) { Text("Borrar", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onCerrar) { Text("Cancelar") }
            }
        }
    )
}
