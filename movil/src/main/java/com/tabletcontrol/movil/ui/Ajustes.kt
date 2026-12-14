package com.tabletcontrol.movil.ui

import android.Manifest
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabletcontrol.comun.AlarmaDia
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.DIAS_ORDEN
import com.tabletcontrol.comun.Destino
import com.tabletcontrol.comun.NOMBRE_DIA
import com.tabletcontrol.comun.Nube
import com.tabletcontrol.comun.Recordatorio
import com.tabletcontrol.comun.horaTexto
import com.tabletcontrol.datos.ClaveFinanzas
import com.tabletcontrol.datos.comprobarClaveFinanzas
import kotlinx.coroutines.launch
import com.tabletcontrol.movil.AlmacenMovil
import com.tabletcontrol.movil.BuscarLugar
import com.tabletcontrol.movil.EditorDestino
import com.tabletcontrol.movil.Noche
import com.tabletcontrol.movil.Respaldo
import com.tabletcontrol.movil.Tableta
import com.tabletcontrol.movil.elegirFechaHora
import com.tabletcontrol.movil.hooksClaude
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

private val ES = Locale.forLanguageTag("es-ES")
private fun fechaMs(ms: Long, patron: String = "EEE d MMM, HH:mm") = SimpleDateFormat(patron, ES).format(Date(ms))

enum class Pantalla(val titulo: String, val padre: Pantalla?) {
    HOY("Hoy", null),
    AJUSTES("Configuración", HOY),
    DESPERTADOR("Despertador", HOY),
    DESTINOS("Casa y destinos", HOY),
    RECORDATORIOS("Recordatorios", HOY),
    GUIA("Guía rápida", HOY),
    CASA("Casa", HOY),
    MODULOS("Tarjetas del panel", AJUSTES),
    CONEXION("Conexión con la tablet", AJUSTES),
    ROPA("Ropa", AJUSTES),
    PANTALLA_TABLET("Pantalla de la tablet", AJUSTES),
    FINANZAS("Finanzas", AJUSTES),
    PERSONAL("Personal", AJUSTES),
    LLAMADAS("Llamadas y permisos", AJUSTES),
    V2("Opciones de la versión 2", AJUSTES),
    CLAUDE("Marcador de Claude", AJUSTES),
    PROBAR("Probar", AJUSTES)
}

private val PADDING = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)

/** Menú de configuración, igual que el de RopaTiempo. */
@Composable
fun PantallaAjustes(abrir: (Pantalla) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()).then(PADDING)) {
        MenuCard("📶", "Conexión con la tablet", "Buscarla en la wifi, IP a mano y nube") { abrir(Pantalla.CONEXION) }
        MenuCard("🧩", "Tarjetas del panel (v3)", "Qué se ve en la tablet y en qué orden") { abrir(Pantalla.MODULOS) }
        MenuCard("⏰", "Despertador", "Hora de cada día, respaldo en el móvil y posponer") { abrir(Pantalla.DESPERTADOR) }
        MenuCard("🧭", "Casa y destinos", "Dónde vives, a dónde vas y cómo") { abrir(Pantalla.DESTINOS) }
        MenuCard("🧣", "Ropa", "A qué temperatura recomienda cada capa (como RopaTiempo)") { abrir(Pantalla.ROPA) }
        MenuCard("📈", "Finanzas", "Tu clave de finanzas_app para ver fondos y acciones") { abrir(Pantalla.FINANZAS) }
        MenuCard("🖥️", "Pantalla de la tablet", "Cuánto rato encendida y resumen antes de dormir") { abrir(Pantalla.PANTALLA_TABLET) }
        MenuCard("🙂", "Personal", "Tu nombre y presupuesto de vivienda") { abrir(Pantalla.PERSONAL) }
        MenuCard("📞", "Llamadas y permisos", "Avisar en la tablet y permisos del móvil") { abrir(Pantalla.LLAMADAS) }
        MenuCard("✨", "Versión 2", "Resumen hablado, amanecer, «mientras dormías»") { abrir(Pantalla.V2) }
        MenuCard("🤖", "Marcador de Claude", "Ver en la tablet qué hace Claude Code") { abrir(Pantalla.CLAUDE) }
        MenuCard("🧪", "Probar", "Alarma, llamada y aviso de prueba") { abrir(Pantalla.PROBAR) }
    }
}

// ---------------------------------------------------------------- Despertador

@Composable
fun PantallaDespertador(cfg: ConfigPanel, guardar: (ConfigPanel) -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Column(modifier.verticalScroll(rememberScrollState()).then(PADDING)) {
        val prox = com.tabletcontrol.comun.Alarmas.proximaAlarma(cfg, System.currentTimeMillis())
        SectionCard {
            Text(if (prox == null) "Ninguna alarma activa" else "⏰ Próxima: ${fechaMs(prox)}", style = MaterialTheme.typography.titleMedium)
            if (prox != null && cfg.respaldoActivo) Hint("Si no la apagas en la tablet, suena este móvil a las ${fechaMs(prox + cfg.respaldoMin * 60_000L, "HH:mm")}")
        }
        SectionCard(title = "Cada día", subtitle = "A esa hora se enciende el panel. Con el interruptor, además suena la alarma.") {
            DIAS_ORDEN.forEach { d ->
                val a = cfg.alarmaDe(d)
                TimeField(NOMBRE_DIA[d] ?: "", a.minuto, trailing = {
                    Switch(a.suena, { s -> guardar(cfg.copy(alarmas = cfg.alarmas.filter { it.dia != d } + AlarmaDia(d, a.minuto, s))) })
                }) { m -> guardar(cfg.copy(alarmas = cfg.alarmas.filter { it.dia != d } + a.copy(minuto = m))) }
            }
            TextButton(onClick = {
                val lv = cfg.alarmaDe(Calendar.MONDAY)
                guardar(cfg.copy(alarmas = cfg.alarmas.map { if (it.dia in Calendar.MONDAY..Calendar.FRIDAY) it.copy(minuto = lv.minuto, suena = lv.suena) else it }))
            }) { Text("Copiar el lunes al resto de días laborables") }
        }
        SectionCard(title = "Excepciones") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Alarma puntual", style = MaterialTheme.typography.bodyLarge)
                    Hint(if (cfg.alarmaUnica > System.currentTimeMillis()) fechaMs(cfg.alarmaUnica) else "Ninguna")
                }
                FilledTonalButton(onClick = { elegirFechaHora(ctx, cfg.alarmaUnica) { guardar(cfg.copy(alarmaUnica = it)) } }) { Text("Elegir") }
                if (cfg.alarmaUnica > 0) TextButton(onClick = { guardar(cfg.copy(alarmaUnica = 0L)) }) { Text("Quitar") }
            }
            val silencio = cfg.silencioHasta > System.currentTimeMillis()
            SwitchRow("Mañana no me despiertes", silencio,
                if (silencio) "Sin alarma hasta ${fechaMs(cfg.silencioHasta)}" else "Salta la alarma de mañana (vacaciones, festivo…)") { on ->
                val hasta = if (on) Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1); set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59) }.timeInMillis else 0L
                guardar(cfg.copy(silencioHasta = hasta))
            }
        }
        SectionCard(title = "Cómo suena") {
            ValueStepper("Posponer", cfg.posponerMin, 1..30, format = { "$it min" }) { guardar(cfg.copy(posponerMin = it)) }
            ValueStepper("Subida de volumen", cfg.rampaSeg, 0..180, 5, format = { "$it s" }) { guardar(cfg.copy(rampaSeg = it)) }
            SwitchRow("Respaldo en el móvil", cfg.respaldoActivo,
                "Si no apagas la de la tablet, suena el móvil. Fuera de casa, el móvil suena a la hora.") { guardar(cfg.copy(respaldoActivo = it)) }
            if (cfg.respaldoActivo) ValueStepper("Minutos después", cfg.respaldoMin, 1..30, format = { "$it min" }) { guardar(cfg.copy(respaldoMin = it)) }
        }
    }
}

// ---------------------------------------------------------------- Casa y destinos

@Composable
fun PantallaDestinos(cfg: ConfigPanel, guardar: (ConfigPanel) -> Unit, nuevoPedido: Int, modifier: Modifier = Modifier) {
    var editando by remember { mutableStateOf<Destino?>(null) }
    var buscandoCasa by remember { mutableStateOf(false) }
    fun nuevo() = Destino(UUID.randomUUID().toString().take(8), "", cfg.casa.lat, cfg.casa.lon,
        setOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY), 9 * 60, 14 * 60)
    // "+ Añadir destino" de la cabecera
    androidx.compose.runtime.LaunchedEffect(nuevoPedido) { if (nuevoPedido > 0) editando = nuevo() }
    Column(modifier.verticalScroll(rememberScrollState()).then(PADDING)) {
        SectionCard(title = "Casa o residencia habitual", icon = "🏠", onClick = { buscandoCasa = true }) {
            Text(cfg.casa.nombre, style = MaterialTheme.typography.bodyLarge)
            Hint("Toca para cambiarla")
        }
        if (cfg.destinos.isEmpty()) SectionCard { Hint("Aún no hay destinos. Pulsa «+ Añadir destino» arriba.") }
        cfg.destinos.forEach { d ->
            SectionCard(onClick = { editando = d }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(d.modo.emoji, fontSize = 26.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(d.nombre, style = MaterialTheme.typography.titleMedium)
                        Hint(DIAS_ORDEN.filter { it in d.dias }.joinToString(" ") { (NOMBRE_DIA[it] ?: "").take(2) } +
                            " · ${horaTexto(d.desdeMin)}–${horaTexto(d.hastaMin)}" +
                            (if (d.carreteras.isNotBlank()) " · ${d.carreteras}" else "") + (if (d.lineas.isNotBlank()) " · ${d.lineas}" else ""))
                    }
                    Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }
    editando?.let { d ->
        EditorDestino(d, nuevo = cfg.destinos.none { it.id == d.id },
            onGuardar = { n -> guardar(cfg.copy(destinos = cfg.destinos.filter { it.id != n.id } + n)); editando = null },
            onBorrar = { guardar(cfg.copy(destinos = cfg.destinos.filter { it.id != d.id })); editando = null },
            onCerrar = { editando = null })
    }
    if (buscandoCasa) BuscarLugar("Tu casa", onElegido = { l -> guardar(cfg.copy(casa = l)); buscandoCasa = false }, onCerrar = { buscandoCasa = false })
}

// ---------------------------------------------------------------- Recordatorios

@Composable
fun PantallaRecordatorios(cfg: ConfigPanel, guardar: (ConfigPanel) -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    var texto by remember { mutableStateOf("") }
    var dia by remember { mutableStateOf("") }
    Column(modifier.verticalScroll(rememberScrollState()).then(PADDING)) {
        SectionCard(title = "Nuevo recordatorio", subtitle = "Sale en la tablet y en la pantalla Hoy") {
            OutlinedTextField(texto, { texto = it }, label = { Text("¿Qué no quieres olvidar?") }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                OutlinedButton(onClick = { elegirFechaHora(ctx, 0L) { ms -> dia = SimpleDateFormat("yyyy-MM-dd", ES).format(Date(ms)) } }) {
                    Text(if (dia.isBlank()) "Todos los días" else dia)
                }
                Button(enabled = texto.isNotBlank(), onClick = {
                    guardar(cfg.copy(recordatorios = cfg.recordatorios + Recordatorio(UUID.randomUUID().toString().take(8), texto.trim(), dia)))
                    texto = ""; dia = ""
                }) { Text("Añadir") }
            }
        }
        cfg.recordatorios.forEach { r ->
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.texto, style = MaterialTheme.typography.bodyLarge)
                        Hint(r.dia.ifBlank { "Todos los días" })
                    }
                    TextButton(onClick = { guardar(cfg.copy(recordatorios = cfg.recordatorios.filter { it.id != r.id })) }) { Text("Borrar") }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Conexión

@Composable
fun PantallaConexion(
    cfg: ConfigPanel,
    tabletas: List<Tableta>,
    estado: String,
    buscando: Boolean,
    onBuscar: () -> Unit,
    onManual: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var ip by remember { mutableStateOf("") }
    // Escanear el QR que enseña la tablet (menú del panel → «Conectar un móvil»)
    val escanear = rememberLauncherForActivityResult(com.journeyapps.barcodescanner.ScanContract()) { r ->
        r.contents?.takeIf { it.startsWith("http://") }?.let { onManual(it) }
    }
    Column(modifier.verticalScroll(rememberScrollState()).then(PADDING)) {
        SectionCard(title = "Lo más fácil: el código QR", icon = "📷") {
            Hint("En la tablet: mantén pulsado el reloj → «Conectar un móvil (código QR)». Si la tablet es nueva, el QR sale solo.")
            Button(onClick = {
                escanear.launch(com.journeyapps.barcodescanner.ScanOptions().setDesiredBarcodeFormats(com.journeyapps.barcodescanner.ScanOptions.QR_CODE)
                    .setPrompt("Apunta al código QR de la tablet").setBeepEnabled(false).setOrientationLocked(false))
            }, modifier = Modifier.padding(top = 8.dp)) { Text("Escanear QR") }
        }
        SectionCard(title = "En la wifi de casa", icon = "📶") {
            Text(estado.ifBlank { "…" }, style = MaterialTheme.typography.bodyLarge)
            tabletas.forEach { Hint("• ${it.nombre} ${it.sabor} — ${it.host}:${it.puerto}") }
            Button(enabled = !buscando, onClick = onBuscar, modifier = Modifier.padding(top = 8.dp)) { Text(if (buscando) "Buscando…" else "Buscar tablet") }
            HorizontalDivider(Modifier.padding(vertical = 10.dp))
            Hint("Si no la encuentra, escribe la IP que sale en la tablet (mantén pulsado el reloj).")
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(ip, { ip = it }, label = { Text("192.168.1.50") }, singleLine = true, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(onClick = { onManual(ip) }) { Text("Añadir") }
            }
        }
        SectionCard(title = "Por internet (nube)", icon = "☁️") {
            if (Nube.activa) {
                Text("Activada", style = MaterialTheme.typography.bodyLarge, color = Up)
                Hint("Con la nube controlas la tablet y ves su estado aunque no estés en casa. Abre esta app una vez en la wifi de casa para que la tablet reciba el código.")
                if (Nube.error.isNotBlank()) Hint(Nube.error, Warn)
                Hint("Código: ${cfg.codigoNube.take(6)}…")
            } else {
                Text("Sin activar", style = MaterialTheme.typography.bodyLarge, color = Warn)
                Hint("Falta google-services.json al compilar (ver PENDIENTE_PEDRO.md). Mientras, todo funciona en la wifi de casa.")
            }
        }
    }
}

// ---------------------------------------------------------------- Ropa

@Composable
fun PantallaRopa(cfg: ConfigPanel, guardar: (ConfigPanel) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()).then(PADDING)) {
        SectionCard(title = "Capas por temperatura", subtitle = "Igual que en RopaTiempo: según la sensación térmica más baja de las horas que pasas fuera. Por debajo de cada temperatura se añade una capa.") {
            val g: (Int) -> String = { "$it°" }
            ValueStepper("Jersey o sudadera fina", cfg.umbralSudadera, -10..30, format = g) { guardar(cfg.copy(umbralSudadera = it)) }
            ValueStepper("Jersey o sudadera gorda", cfg.umbralCapaGruesa, -10..30, format = g) { guardar(cfg.copy(umbralCapaGruesa = it)) }
            ValueStepper("Abrigo fino", cfg.umbralAbrigo, -10..30, format = g) { guardar(cfg.copy(umbralAbrigo = it)) }
            ValueStepper("Abrigo gordo", cfg.umbralAbrigoGrueso, -15..30, format = g) { guardar(cfg.copy(umbralAbrigoGrueso = it)) }
            ValueStepper("Todo gordo", cfg.umbralTodoGrueso, -20..30, format = g) { guardar(cfg.copy(umbralTodoGrueso = it)) }
        }
        SectionCard(title = "Lluvia") {
            ValueStepper("Paraguas desde", cfg.umbralLluvia, 5..100, 5, format = { "$it %" }) { guardar(cfg.copy(umbralLluvia = it)) }
        }
        TextButton(onClick = {
            val d = ConfigPanel()
            guardar(cfg.copy(umbralSudadera = d.umbralSudadera, umbralCapaGruesa = d.umbralCapaGruesa, umbralAbrigo = d.umbralAbrigo,
                umbralAbrigoGrueso = d.umbralAbrigoGrueso, umbralTodoGrueso = d.umbralTodoGrueso, umbralLluvia = d.umbralLluvia))
        }) { Text("Volver a los valores normales") }
    }
}

// ---------------------------------------------------------------- Pantalla de la tablet

@Composable
fun PantallaPantallaTablet(cfg: ConfigPanel, guardar: (ConfigPanel) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()).then(PADDING)) {
        SectionCard(title = "Por la mañana") {
            ValueStepper("Encendida tras despertar", cfg.minutosDespierto, 5..240, 5, format = { "$it min" }) { guardar(cfg.copy(minutosDespierto = it)) }
        }
        SectionCard(title = "Por la noche") {
            SwitchRow("Resumen antes de dormir", cfg.pantallaNoche,
                "Un rato por la noche se enciende tenue con lo de mañana. Después se apaga hasta la hora de despertar.") { guardar(cfg.copy(pantallaNoche = it)) }
            if (cfg.pantallaNoche) {
                TimeField("Desde", cfg.nocheDesdeMin) { guardar(cfg.copy(nocheDesdeMin = it)) }
                TimeField("Hasta (hora de dormir)", cfg.horaDormirMin) { guardar(cfg.copy(horaDormirMin = it)) }
            }
        }
    }
}

// ---------------------------------------------------------------- Finanzas

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun PantallaFinanzas(cfg: ConfigPanel, guardar: (ConfigPanel) -> Unit, modifier: Modifier = Modifier) {
    var clave by remember(cfg.claveFinanzas) { mutableStateOf(cfg.claveFinanzas) }
    var repo by remember(cfg.repoFinanzas) { mutableStateOf(cfg.repoFinanzas) }
    var comprobando by remember { mutableStateOf(false) }
    var resultado by remember { mutableStateOf<ClaveFinanzas?>(null) }
    val ambito = rememberCoroutineScope()
    Column(modifier.verticalScroll(rememberScrollState()).then(PADDING)) {
        SectionCard(title = "Tu resumen de finanzas_app", icon = "📈",
            subtitle = "Con la misma frase que el secreto FINANZAS_KEY de GitHub, el móvil y la tablet leen tu resumen cifrado: fondos (por qué suben o bajan, qué vigilar), tus acciones con pre y post-market y el avance de la mañana.") {
            // Visible a propósito: así ves lo que escribes
            OutlinedTextField(clave, { clave = it; resultado = null }, label = { Text("Clave FINANZAS_KEY") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth())
            OutlinedTextField(repo, { repo = it; resultado = null }, label = { Text("Repositorio") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            Button(enabled = !comprobando && clave.isNotBlank(), onClick = {
                comprobando = true; resultado = null
                ambito.launch {
                    val r = comprobarClaveFinanzas(repo.trim(), clave.trim())
                    resultado = r
                    comprobando = false
                    // Se guarda si es correcta o si no se pudo comprobar (sin conexión); si es incorrecta, no
                    if (r != ClaveFinanzas.INCORRECTA) guardar(cfg.copy(claveFinanzas = clave.trim(), repoFinanzas = repo.trim()))
                }
            }, modifier = Modifier.padding(top = 8.dp)) { Text(if (comprobando) "Comprobando…" else "Guardar y comprobar") }
            resultado?.let { r ->
                Text(r.texto + if (r == ClaveFinanzas.INCORRECTA) ". No se ha guardado." else if (r == ClaveFinanzas.CORRECTA) " Guardada." else " Guardada igualmente.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = when (r) { ClaveFinanzas.CORRECTA -> Up; ClaveFinanzas.INCORRECTA -> Down; else -> Warn },
                    modifier = Modifier.padding(top = 6.dp))
            }
            Hint("Se guarda solo en el móvil y en la tablet, nunca en internet.")
        }
        // ---- Tu cartera: para ver en la tablet cuánto ganas respecto a lo invertido
        val sugeridas = com.tabletcontrol.movil.DatosMovil.datos.value.mercados.valor?.finanzas?.valores.orEmpty()
        var sim by remember { mutableStateOf("") }
        var nom by remember { mutableStateOf("") }
        var cant by remember { mutableStateOf("") }
        var inv by remember { mutableStateOf("") }
        fun num(t: String) = t.replace(",", ".").trim().toDoubleOrNull()
        SectionCard(title = "Tu cartera (para la tablet)", icon = "💼",
            subtitle = "Pon cuántas acciones tienes y cuánto pagaste en total (€, con comisiones). La tablet calcula el valor, cuánto ganas o pierdes y lo del día. Solo se guarda en el móvil y la tablet: viaja por la wifi de casa, nunca a internet.") {
            cfg.cartera.forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("${p.nombre.ifBlank { p.simbolo }} (${p.simbolo})", style = MaterialTheme.typography.bodyLarge)
                        Hint(String.format(java.util.Locale.forLanguageTag("es"), "%s acciones · invertido %,.2f €", p.cantidad.toBigDecimal().stripTrailingZeros().toPlainString(), p.invertidoEur))
                    }
                    TextButton(onClick = { sim = p.simbolo; nom = p.nombre; cant = p.cantidad.toBigDecimal().stripTrailingZeros().toPlainString(); inv = p.invertidoEur.toString() }) { Text("Editar") }
                    TextButton(onClick = { guardar(cfg.copy(cartera = cfg.cartera.filter { it.simbolo != p.simbolo })) }) { Text("✕") }
                }
            }
            val sinPoner = sugeridas.filter { v -> cfg.cartera.none { it.simbolo == v.simbolo } }
            if (sinPoner.isNotEmpty()) {
                Hint("De tu finanzas_app:")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    sinPoner.forEach { v -> androidx.compose.material3.FilterChip(selected = sim == v.simbolo, onClick = { sim = v.simbolo; nom = v.nombre }, label = { Text(v.nombre.take(18)) }) }
                }
            }
            OutlinedTextField(sim, { sim = it.uppercase().trim() }, label = { Text("Símbolo (como en Yahoo: NVDA, SAN.MC…)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(Modifier.padding(top = 6.dp)) {
                OutlinedTextField(cant, { cant = it }, label = { Text("Acciones") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(inv, { inv = it }, label = { Text("Invertido total €") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
            }
            Button(enabled = sim.isNotBlank() && num(cant) != null && num(inv) != null, onClick = {
                val p = com.tabletcontrol.comun.Posicion(sim, nom.ifBlank { sim }, num(cant)!!, num(inv)!!)
                guardar(cfg.copy(cartera = cfg.cartera.filter { it.simbolo != sim } + p))
                sim = ""; nom = ""; cant = ""; inv = ""
            }, modifier = Modifier.padding(top = 8.dp)) { Text("Guardar acción") }
        }
        SectionCard(title = "Qué verás y cuándo") {
            FilaPunto(Info, "5:00–9:00 · Avance de la mañana", "Futuros, lo que ha pasado por la noche y tus acciones antes de abrir")
            FilaPunto(Up, "9:00–22:15 · Mercado en directo", "Europa por la mañana, S&P 500 desde las 15:30 y tus acciones con gráfico")
            FilaPunto(Violeta, "Noche y fin de semana · Resumen del día", "Cómo cerraron tus fondos y qué vigilar mañana")
        }
    }
}

// ---------------------------------------------------------------- Personal

@Composable
fun PantallaPersonal(cfg: ConfigPanel, guardar: (ConfigPanel) -> Unit, modifier: Modifier = Modifier) {
    var nombre by remember(cfg.nombre) { mutableStateOf(cfg.nombre) }
    val ctx = LocalContext.current
    val alm = remember { AlmacenMovil(ctx) }
    var yo by remember { mutableStateOf(alm.yo) }
    var nueva by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("🙂") }
    Column(modifier.verticalScroll(rememberScrollState()).then(PADDING)) {
        SectionCard(title = "Saludo") {
            OutlinedTextField(nombre, { nombre = it; guardar(cfg.copy(nombre = it)) }, label = { Text("Tu nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        SectionCard(title = "Personas de casa", icon = "👨‍👩‍👧",
            subtitle = "Cada una con su color: firman las notas y se les pueden dejar notas. Cada móvil de la familia puede controlar la misma tablet (se comparten los ajustes).") {
            cfg.personas.forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                    Text(p.emoji, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.width(10.dp))
                    androidx.compose.foundation.layout.Box(Modifier.width(14.dp).height(14.dp).background(androidx.compose.ui.graphics.Color(com.tabletcontrol.comun.Persona.COLORES[p.color % 6]), androidx.compose.foundation.shape.CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Text(p.nombre + if (p.id == yo) "  (este móvil)" else "", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = { yo = p.id; alm.yo = p.id }) { Text(if (p.id == yo) "✓ Soy yo" else "Soy yo") }
                    TextButton(onClick = { guardar(cfg.copy(personas = cfg.personas.filter { it.id != p.id })) }) { Text("✕") }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                OutlinedTextField(emoji, { if (it.length <= 4) emoji = it }, label = { Text("Icono") }, singleLine = true, modifier = Modifier.width(80.dp))
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(nueva, { nueva = it }, label = { Text("Nombre") }, singleLine = true, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(enabled = nueva.isNotBlank(), onClick = {
                    val p = com.tabletcontrol.comun.Persona(UUID.randomUUID().toString().take(6), nueva.trim(), emoji.ifBlank { "🙂" }, cfg.personas.size % 6)
                    guardar(cfg.copy(personas = cfg.personas + p))
                    if (cfg.personas.isEmpty()) { yo = p.id; alm.yo = p.id }
                    nueva = ""; emoji = "🙂"
                }) { Text("Añadir") }
            }
        }
        SectionCard(title = "Vivienda", subtitle = "Para marcar las VPO que entran en tu presupuesto") {
            ValueStepper("Presupuesto", cfg.presupuestoVivienda / 1000, 50..1000, 5, format = { "$it mil €" }) { guardar(cfg.copy(presupuestoVivienda = it * 1000)) }
        }
    }
}

// ---------------------------------------------------------------- Llamadas y permisos

@Composable
fun PantallaLlamadas(cfg: ConfigPanel, guardar: (ConfigPanel) -> Unit, aviso: (String) -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val permisos = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        aviso(if (r.values.all { it }) "Permisos concedidos" else "Faltan permisos")
    }
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    Column(modifier.verticalScroll(rememberScrollState()).then(PADDING)) {
        SectionCard(title = "Llamadas", icon = "📞") {
            SwitchRow("Avisar en la tablet", cfg.avisarLlamadas, "La tablet se enciende y enseña quién llama (sin sonar). Si no lo coges, queda como perdida.") {
                guardar(cfg.copy(avisarLlamadas = it))
            }
            FilledTonalButton(onClick = {
                permisos.launch(arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_CONTACTS))
            }) { Text("Dar permisos de llamadas") }
        }
        SectionCard(title = "Alarma del móvil", icon = "🔐", subtitle = "Para que la alarma de respaldo pueda sonar y verse con el móvil bloqueado.") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (Build.VERSION.SDK_INT >= 33) OutlinedButton(onClick = { notif.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Notificaciones") }
                if (Build.VERSION.SDK_INT >= 34) {
                    val nm = ctx.getSystemService(NotificationManager::class.java)
                    if (nm?.canUseFullScreenIntent() == false) OutlinedButton(onClick = {
                        ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${ctx.packageName}")))
                    }) { Text("Pantalla completa") }
                }
            }
        }
        SectionCard(title = "Agenda", icon = "📅", subtitle = "Para ver tu calendario en la pantalla Hoy") {
            FilledTonalButton(onClick = { permisos.launch(arrayOf(Manifest.permission.READ_CALENDAR)) }) { Text("Dar permiso del calendario") }
        }
    }
}

// ---------------------------------------------------------------- v2

@Composable
fun PantallaV2(cfg: ConfigPanel, guardar: (ConfigPanel) -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val alm = remember { AlmacenMovil(ctx) }
    Column(modifier.verticalScroll(rememberScrollState()).then(PADDING)) {
        SectionCard(subtitle = "Solo las usa el panel v2 (la v1 las ignora).") {
            SwitchRow("Resumen hablado al apagar la alarma", cfg.vozResumen, "Apagado por defecto. Si lo activas, usa la voz de Google más natural que haya en la tablet, despacio y a media voz. Pruébalo antes desde el menú del panel.") { guardar(cfg.copy(vozResumen = it)) }
            ValueStepper("Amanecer simulado antes", cfg.amanecerMin, 0..30, format = { "$it min" }) { guardar(cfg.copy(amanecerMin = it)) }
            var noche by remember { mutableStateOf(alm.resumenNoche) }
            SwitchRow("«Mientras dormías»", noche, "Cuenta las notificaciones de la noche por app (nunca su contenido) y las llamadas perdidas.") {
                noche = it; alm.resumenNoche = it
            }
            if (noche) TextButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) { Text("Dar acceso a notificaciones") }
            var bat by remember { mutableStateOf(alm.enviarBateria) }
            SwitchRow("Batería del móvil en la tablet", bat, "Para saber desde la cama si lo dejaste cargando.") {
                bat = it; alm.enviarBateria = it; Noche.programarBateria(ctx)
            }
        }
    }
}

// ---------------------------------------------------------------- Claude

@Composable
fun PantallaClaude(tabletas: List<Tableta>, aviso: (String) -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val t = tabletas.firstOrNull()
    val url = t?.url ?: "http://IP-DE-LA-TABLET:8765"
    Column(modifier.verticalScroll(rememberScrollState()).then(PADDING)) {
        SectionCard(title = "Instalación fácil", icon = "🤖") {
            Text("En el ordenador, abre la carpeta del proyecto → marcador_claude y haz doble clic en instalar.bat.", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(6.dp))
            Hint(if (t != null) "Te pedirá la IP de la tablet: ${t.host}" + (if (t.puerto != 8765) " (panel v2)" else "") else "Te pedirá la IP de la tablet (sale al mantener pulsado el reloj del panel).")
            Hint("Funciona con Claude Code (terminal o pestaña Code de la app de escritorio), no con el chat.")
        }
        SectionCard(title = "A mano (opcional)", subtitle = "Si prefieres pegarlo tú en ~/.claude/settings.json") {
            val texto = hooksClaude(url)
            Text(texto, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            TextButton(onClick = {
                ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("hooks", texto))
                aviso("Copiado al portapapeles")
            }) { Text("Copiar") }
        }
    }
}

// ---------------------------------------------------------------- Probar

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun PantallaProbar(prueba: (String) -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Column(modifier.verticalScroll(rememberScrollState()).then(PADDING)) {
        SectionCard(title = "En la tablet", subtitle = "Si no estás en casa, van por la nube (encender, aviso y actualizar).") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { prueba("despertar") }) { Text("Encender panel") }
                FilledTonalButton(onClick = { prueba("actualizar") }) { Text("Actualizar datos") }
                OutlinedButton(onClick = { prueba("llamada") }) { Text("Llamada") }
                OutlinedButton(onClick = { prueba("aviso") }) { Text("Aviso") }
            }
        }
        SectionCard(title = "En el móvil") {
            OutlinedButton(onClick = { Respaldo.probar(ctx, 10); prueba("_alarma_movil") }) { Text("Alarma del móvil en 10 s") }
        }
    }
}

// ---------------------------------------------------------------- Guía

@Composable
fun PantallaGuia(modifier: Modifier = Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()).then(PADDING)) {
        listOf(
            "📟" to "Arriba, en «Tablet», ves si está encendida, su batería, su alarma y si le falta algún dato. Con «Encender pantalla» la enciendes desde aquí.",
            "⏰" to "En «Alarma» elige a qué hora te levantas cada día y activa el interruptor para que suene en la tablet.",
            "🧭" to "En «Destinos» pon tu casa y los sitios a los que vas. Así te dice qué ponerte y a qué hora salir.",
            "📌" to "En «Notas» apunta lo que no quieres olvidar: sale en la tablet y aquí.",
            "📱" to "Si no apagas la alarma de la tablet, a los 5 minutos suena este móvil. Fuera de casa suena el móvil a la hora.",
            "💾" to "Todo se guarda y se envía solo. No hay que pulsar «Guardar».",
            "⚙" to "En «Ajustes» están la ropa, las finanzas, la pantalla de la tablet, las llamadas y las pruebas."
        ).forEach { (i, t) -> SectionCard { Row { Text(i, style = MaterialTheme.typography.titleLarge); Spacer(Modifier.width(12.dp)); Text(t, style = MaterialTheme.typography.bodyLarge) } } }
    }
}
