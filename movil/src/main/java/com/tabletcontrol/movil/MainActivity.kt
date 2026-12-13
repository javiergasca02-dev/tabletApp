package com.tabletcontrol.movil

import android.Manifest
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabletcontrol.comun.Alarmas
import com.tabletcontrol.comun.AlarmaDia
import com.tabletcontrol.comun.Aviso
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.DIAS_ORDEN
import com.tabletcontrol.comun.Destino
import com.tabletcontrol.comun.EstadoLlamada
import com.tabletcontrol.comun.Llamada
import com.tabletcontrol.comun.Lugar
import com.tabletcontrol.comun.Modo
import com.tabletcontrol.comun.NOMBRE_DIA
import com.tabletcontrol.comun.Nube
import com.tabletcontrol.comun.Recordatorio
import com.tabletcontrol.comun.horaTexto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

private val ES = Locale.forLanguageTag("es-ES")
private fun fecha(ms: Long, patron: String = "EEE d MMM, HH:mm") = SimpleDateFormat(patron, ES).format(Date(ms))

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Firebase (si se compiló con google-services.json) y el código secreto que une móvil y tablet
        Nube.iniciar(this, BuildConfig.FB_API_KEY, BuildConfig.FB_APP_ID, BuildConfig.FB_PROJECT_ID, BuildConfig.FB_DB_URL)
        val alm = AlmacenMovil(this)
        if (alm.config.codigoNube.isBlank()) alm.config = alm.config.copy(codigoNube = Nube.codigoNuevo())
        Respaldo.programar(this)
        Noche.programarBateria(this)
        setContent {
            val oscuro = isSystemInDarkTheme()
            MaterialTheme(colorScheme = if (oscuro) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) { Pantalla() }
            }
        }
    }
}

@Composable
private fun Pantalla() {
    val ctx = LocalContext.current
    val alm = remember { AlmacenMovil(ctx) }
    val ambito = rememberCoroutineScope()
    var cfg by remember { mutableStateOf(alm.config) }
    var tabletas by remember { mutableStateOf(alm.tabletas) }
    var estado by remember { mutableStateOf("") }
    var buscando by remember { mutableStateOf(false) }
    var cambios by remember { mutableStateOf(0) }

    fun guardar(nueva: ConfigPanel) {
        cfg = nueva.copy(version = System.currentTimeMillis())
        alm.config = cfg
        Respaldo.programar(ctx)
        // Por la nube llega a la tablet aunque no estés en casa
        Nube.escribir(cfg.codigoNube, "config", cfg.toJson())
        cambios++
    }

    // Lo que publica la tablet en la nube (para verla desde fuera de casa)
    var estadoNube by remember { mutableStateOf<JSONObject?>(null) }
    androidx.compose.runtime.DisposableEffect(cfg.codigoNube) {
        val parar = Nube.escuchar(cfg.codigoNube, "estado") { estadoNube = it }
        onDispose { parar() }
    }

    // Cada cambio se envía a la tablet (un segundo después del último toque)
    LaunchedEffect(cambios) {
        if (cambios == 0) return@LaunchedEffect
        delay(1_000L)
        estado = "Enviando…"
        val n = withContext(Dispatchers.IO) { Conexion.enviarConfig(ctx, cfg) }
        estado = if (n > 0) "✅ Enviado a $n ${if (n == 1) "tablet" else "tablets"} · ${fecha(System.currentTimeMillis(), "HH:mm:ss")}"
        else "⚠️ No se encontró la tablet. ¿Estáis en la misma wifi?"
    }
    // Al abrir: buscar la tablet
    LaunchedEffect(Unit) {
        buscando = true
        val t = withContext(Dispatchers.IO) { Conexion.alcanzables(ctx) }
        tabletas = alm.tabletas
        estado = if (t.isEmpty()) "No se encuentra la tablet en la wifi" else "Conectado con ${t.joinToString { it.nombre }}"
        buscando = false
        // Al abrir en casa, la tablet recibe la configuración (y el código de la nube) aunque no cambies nada
        if (t.isNotEmpty()) cambios++
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        Text("Panel móvil", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Ayuda("Lo que cambies aquí se envía solo a la tablet.")
        Spacer(Modifier.height(8.dp))

        // ------------------------------------------------ Guía rápida
        var guia by remember { mutableStateOf(!alm.guiaVista) }
        Seccion("Guía rápida", "📖") {
            if (guia) {
                listOf(
                    "1️⃣  El móvil y la tablet tienen que estar en la misma wifi. Arriba verás «Conectado».",
                    "2️⃣  En «Despertador» elige a qué hora te levantas cada día y activa el interruptor para que suene.",
                    "3️⃣  En «Casa y destinos» pon tu casa y los sitios a los que vas (trabajo, facultad…). Así la tablet te dice qué ponerte y a qué hora salir.",
                    "4️⃣  En «Recordatorios» apunta lo que no quieres olvidar: saldrá en la tablet.",
                    "5️⃣  Si no apagas la alarma de la tablet, a los 5 minutos sonará este móvil. Si estás fuera de casa, sonará el móvil a la hora.",
                    "6️⃣  Todo se guarda y se envía solo. No hay que pulsar «Guardar».",
                    "⚙️  En «Más opciones» (abajo del todo) están la ropa, las finanzas, las llamadas y las pruebas."
                ).forEach { Text(it, fontSize = 16.sp, modifier = Modifier.padding(vertical = 3.dp)) }
                FilaBotones { Button(onClick = { guia = false; alm.guiaVista = true }) { Text("Entendido", fontSize = 17.sp) } }
            } else {
                FilaBotones { OutlinedButton(onClick = { guia = true }) { Text("Ver la guía") } }
            }
        }

        // ------------------------------------------------ Tablet
        Seccion("Tablet", "📟") {
            Text(estado.ifBlank { "…" }, fontSize = 15.sp)
            if (Nube.activa) {
                val en = estadoNube
                val visto = en?.optLong("visto") ?: 0L
                val hace = (System.currentTimeMillis() - visto) / 60_000L
                Text(
                    if (en == null || visto == 0L) "☁️ Nube activada · esperando a la tablet"
                    else "☁️ Tablet vista hace ${if (hace < 1) "un momento" else "$hace min"} · batería ${en.optInt("bateria", -1)} %",
                    fontSize = 14.sp
                )
            } else {
                Ayuda("☁️ Nube sin activar (solo funciona en la wifi de casa). Ver PENDIENTE_PEDRO.md.")
            }
            if (Nube.error.isNotBlank() && Nube.activa) Ayuda(Nube.error)
            tabletas.forEach { Ayuda("• ${it.nombre} ${it.sabor} — ${it.host}:${it.puerto}") }
            var ip by remember { mutableStateOf("") }
            FilaBotones {
                Button(enabled = !buscando, onClick = {
                    buscando = true; estado = "Buscando…"
                    ambito.launch {
                        val t = withContext(Dispatchers.IO) { Conexion.buscar(ctx) }
                        tabletas = alm.tabletas
                        estado = if (t.isEmpty()) "No se encontró. Prueba a escribir la IP que sale en la tablet." else "Encontrada: ${t.joinToString { it.nombre }}"
                        buscando = false
                        if (t.isNotEmpty()) cambios++
                    }
                }) { Text(if (buscando) "Buscando…" else "Buscar tablet") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(ip, { ip = it }, label = { Text("IP a mano (192.168.1.50)") }, singleLine = true, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = {
                    ambito.launch {
                        val t = withContext(Dispatchers.IO) { Conexion.manual(ctx, ip) }
                        tabletas = alm.tabletas
                        estado = if (t == null) "No responde ${ip}" else "Añadida ${t.nombre}"
                        if (t != null) cambios++
                    }
                }) { Text("Añadir") }
            }
            val prox = Alarmas.proximaAlarma(cfg, System.currentTimeMillis())
            Spacer(Modifier.height(6.dp))
            Text(
                if (prox == null) "Ninguna alarma activa" else "⏰ Próxima alarma: ${fecha(prox)}" +
                    if (cfg.respaldoActivo) " · respaldo en el móvil ${fecha(prox + cfg.respaldoMin * 60_000L, "HH:mm")}" else "",
                fontSize = 15.sp, fontWeight = FontWeight.Medium
            )
        }

        // ------------------------------------------------ Alarmas
        Seccion("Despertador", "⏰") {
            Ayuda("Hora de cada día: a esa hora se enciende el panel. Activa el interruptor para que además suene la alarma en la tablet.")
            DIAS_ORDEN.forEach { d ->
                val a = cfg.alarmaDe(d)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(NOMBRE_DIA[d] ?: "", fontSize = 16.sp, modifier = Modifier.weight(1f))
                    BotonHora(a.minuto) { m -> guardar(cfg.copy(alarmas = cfg.alarmas.filter { it.dia != d } + a.copy(minuto = m))) }
                    Spacer(Modifier.width(8.dp))
                    Switch(a.suena, { s -> guardar(cfg.copy(alarmas = cfg.alarmas.filter { it.dia != d } + AlarmaDia(d, a.minuto, s))) })
                }
            }
            FilaBotones {
                OutlinedButton(onClick = {
                    val lv = cfg.alarmaDe(Calendar.MONDAY)
                    guardar(cfg.copy(alarmas = cfg.alarmas.map { if (it.dia in Calendar.MONDAY..Calendar.FRIDAY) it.copy(minuto = lv.minuto, suena = lv.suena) else it }))
                }) { Text("Copiar lunes a L–V") }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Alarma puntual", fontSize = 16.sp)
                    Ayuda(if (cfg.alarmaUnica > System.currentTimeMillis()) fecha(cfg.alarmaUnica) else "Ninguna")
                }
                OutlinedButton(onClick = { elegirFechaHora(ctx, cfg.alarmaUnica) { guardar(cfg.copy(alarmaUnica = it)) } }) { Text("Elegir") }
                if (cfg.alarmaUnica > 0) TextButton(onClick = { guardar(cfg.copy(alarmaUnica = 0L)) }) { Text("Quitar") }
            }
            val silencio = cfg.silencioHasta > System.currentTimeMillis()
            FilaInterruptor(
                "Mañana no me despiertes", silencio,
                if (silencio) "Sin alarma hasta ${fecha(cfg.silencioHasta)}" else "Salta la alarma de mañana (vacaciones, festivo…)"
            ) { on ->
                val hasta = if (on) Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, 1); set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59)
                }.timeInMillis else 0L
                guardar(cfg.copy(silencioHasta = hasta))
            }
            Paso("Posponer", cfg.posponerMin, 1..30, unidad = " min") { guardar(cfg.copy(posponerMin = it)) }
            Paso("Subida de volumen", cfg.rampaSeg, 0..180, 5, " s") { guardar(cfg.copy(rampaSeg = it)) }
            Paso("Pantalla encendida tras despertar", cfg.minutosDespierto, 5..240, 5, " min") { guardar(cfg.copy(minutosDespierto = it)) }
            FilaInterruptor("Respaldo en el móvil", cfg.respaldoActivo,
                "Si no apagas la de la tablet, suena el móvil. Si la tablet no está (fuera de casa), el móvil suena a la hora.") {
                guardar(cfg.copy(respaldoActivo = it))
            }
            if (cfg.respaldoActivo) Paso("Respaldo, minutos después", cfg.respaldoMin, 1..30, unidad = " min") { guardar(cfg.copy(respaldoMin = it)) }
        }

        // ------------------------------------------------ Lugares
        var editando by remember { mutableStateOf<Destino?>(null) }
        var buscandoCasa by remember { mutableStateOf(false) }
        Seccion("Casa y destinos", "🧭") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("🏠 Casa", fontSize = 16.sp)
                    Ayuda(cfg.casa.nombre)
                }
                OutlinedButton(onClick = { buscandoCasa = true }) { Text("Cambiar") }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            cfg.destinos.forEach { d ->
                Row(Modifier.fillMaxWidth().clickable { editando = d }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(d.modo.emoji, fontSize = 22.sp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(d.nombre, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Ayuda(DIAS_ORDEN.filter { it in d.dias }.joinToString(" ") { (NOMBRE_DIA[it] ?: "").take(2) } +
                            " · ${horaTexto(d.desdeMin)}–${horaTexto(d.hastaMin)}" +
                            (if (d.carreteras.isNotBlank()) " · ${d.carreteras}" else "") + (if (d.lineas.isNotBlank()) " · ${d.lineas}" else ""))
                    }
                    Text("›", fontSize = 22.sp)
                }
            }
            OutlinedButton(onClick = {
                editando = Destino(UUID.randomUUID().toString().take(8), "", cfg.casa.lat, cfg.casa.lon,
                    setOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY), 9 * 60, 14 * 60)
            }) { Text("+ Añadir destino") }
        }
        editando?.let { d ->
            EditorDestino(d, nuevo = cfg.destinos.none { it.id == d.id },
                onGuardar = { n -> guardar(cfg.copy(destinos = cfg.destinos.filter { it.id != n.id } + n)); editando = null },
                onBorrar = { guardar(cfg.copy(destinos = cfg.destinos.filter { it.id != d.id })); editando = null },
                onCerrar = { editando = null })
        }
        if (buscandoCasa) BuscarLugar("Tu casa", onElegido = { l -> guardar(cfg.copy(casa = l)); buscandoCasa = false }, onCerrar = { buscandoCasa = false })

        // ------------------------------------------------ Recordatorios
        Seccion("Recordatorios", "📌") {
            var texto by remember { mutableStateOf("") }
            var dia by remember { mutableStateOf("") }
            cfg.recordatorios.forEach { r ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("• ${r.texto}" + if (r.dia.isNotBlank()) "  (${r.dia})" else "", fontSize = 15.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { guardar(cfg.copy(recordatorios = cfg.recordatorios.filter { it.id != r.id })) }) { Text("Borrar") }
                }
            }
            OutlinedTextField(texto, { texto = it }, label = { Text("Nuevo recordatorio") }, modifier = Modifier.fillMaxWidth())
            FilaBotones {
                OutlinedButton(onClick = {
                    elegirFechaHora(ctx, 0L) { ms -> dia = SimpleDateFormat("yyyy-MM-dd", ES).format(Date(ms)) }
                }) { Text(if (dia.isBlank()) "Solo un día…" else dia) }
                Button(enabled = texto.isNotBlank(), onClick = {
                    guardar(cfg.copy(recordatorios = cfg.recordatorios + Recordatorio(UUID.randomUUID().toString().take(8), texto.trim(), dia)))
                    texto = ""; dia = ""
                }) { Text("Añadir") }
            }
        }

        // ------------------------------------------------ Más opciones
        var avanzado by remember { mutableStateOf(false) }
        Button(
            onClick = { avanzado = !avanzado },
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).height(56.dp)
        ) { Text(if (avanzado) "▲  Ocultar opciones" else "⚙️  Más opciones", fontSize = 18.sp) }
        if (avanzado) {

        // ------------------------------------------------ Pantalla
        Seccion("Pantalla de la tablet", "🖥️") {
            Paso("Encendida al despertar", cfg.minutosDespierto, 5..240, 5, " min") { guardar(cfg.copy(minutosDespierto = it)) }
            FilaInterruptor("Resumen antes de dormir", cfg.pantallaNoche,
                "Un rato por la noche la pantalla se enciende tenue con lo de mañana. Después se apaga hasta la hora de despertar.") {
                guardar(cfg.copy(pantallaNoche = it))
            }
            if (cfg.pantallaNoche) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Desde", fontSize = 16.sp, modifier = Modifier.weight(1f)); BotonHora(cfg.nocheDesdeMin) { guardar(cfg.copy(nocheDesdeMin = it)) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Hasta (hora de dormir)", fontSize = 16.sp, modifier = Modifier.weight(1f)); BotonHora(cfg.horaDormirMin) { guardar(cfg.copy(horaDormirMin = it)) }
                }
            }
        }

        // ------------------------------------------------ Ropa
        Seccion("Ropa", "🧣") {
            Ayuda("Igual que en RopaTiempo: según la sensación térmica más baja de las horas que pasas fuera. Por debajo de cada temperatura se añade una capa.")
            Paso("Jersey o sudadera fina", cfg.umbralSudadera, -10..30, unidad = "°") { guardar(cfg.copy(umbralSudadera = it)) }
            Paso("Jersey o sudadera gorda", cfg.umbralCapaGruesa, -10..30, unidad = "°") { guardar(cfg.copy(umbralCapaGruesa = it)) }
            Paso("Abrigo fino", cfg.umbralAbrigo, -10..30, unidad = "°") { guardar(cfg.copy(umbralAbrigo = it)) }
            Paso("Abrigo gordo", cfg.umbralAbrigoGrueso, -15..30, unidad = "°") { guardar(cfg.copy(umbralAbrigoGrueso = it)) }
            Paso("Todo gordo", cfg.umbralTodoGrueso, -20..30, unidad = "°") { guardar(cfg.copy(umbralTodoGrueso = it)) }
            Paso("Paraguas si la lluvia llega al", cfg.umbralLluvia, 5..100, 5, " %") { guardar(cfg.copy(umbralLluvia = it)) }
            FilaBotones {
                OutlinedButton(onClick = {
                    val d = ConfigPanel()
                    guardar(cfg.copy(umbralSudadera = d.umbralSudadera, umbralCapaGruesa = d.umbralCapaGruesa, umbralAbrigo = d.umbralAbrigo,
                        umbralAbrigoGrueso = d.umbralAbrigoGrueso, umbralTodoGrueso = d.umbralTodoGrueso, umbralLluvia = d.umbralLluvia))
                }) { Text("Volver a los valores normales") }
            }
        }

        // ------------------------------------------------ Personal
        Seccion("Personal", "🙂") {
            var nombre by remember(cfg.nombre) { mutableStateOf(cfg.nombre) }
            OutlinedTextField(nombre, { nombre = it; guardar(cfg.copy(nombre = it)) }, label = { Text("Tu nombre (para el saludo)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Paso("Presupuesto vivienda", cfg.presupuestoVivienda / 1000, 50..1000, 5, " mil €") { guardar(cfg.copy(presupuestoVivienda = it * 1000)) }
        }

        // ------------------------------------------------ Finanzas
        Seccion("Finanzas", "📈") {
            Ayuda("Para ver en la tablet tu resumen matinal y tus fondos de finanzas_app, pon la misma frase que en el secreto FINANZAS_KEY de GitHub. Se guarda solo en el móvil y en la tablet.")
            var clave by remember(cfg.claveFinanzas) { mutableStateOf(cfg.claveFinanzas) }
            OutlinedTextField(clave, { clave = it }, label = { Text("Clave de cifrado") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth())
            FilaBotones { Button(onClick = { guardar(cfg.copy(claveFinanzas = clave.trim())) }) { Text("Guardar clave") } }
        }

        // ------------------------------------------------ Llamadas
        Seccion("Llamadas", "📞") {
            val permisos = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
                estado = if (r.values.all { it }) "Permisos de llamadas concedidos" else "Faltan permisos de llamadas"
            }
            FilaInterruptor("Avisar en la tablet", cfg.avisarLlamadas, "La tablet se enciende y enseña quién llama (sin sonar). Si no lo coges, queda como perdida.") {
                guardar(cfg.copy(avisarLlamadas = it))
            }
            FilaBotones {
                OutlinedButton(onClick = {
                    permisos.launch(arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_CONTACTS))
                }) { Text("Dar permisos") }
            }
        }

        // ------------------------------------------------ Permisos de alarma
        Seccion("Permisos del móvil", "🔐") {
            val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
            Ayuda("Para que la alarma de respaldo pueda sonar y verse con el móvil bloqueado.")
            FilaBotones {
                if (Build.VERSION.SDK_INT >= 33) OutlinedButton(onClick = { notif.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Notificaciones") }
                if (Build.VERSION.SDK_INT >= 34) {
                    val nm = ctx.getSystemService(NotificationManager::class.java)
                    if (nm?.canUseFullScreenIntent() == false) OutlinedButton(onClick = {
                        ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${ctx.packageName}")))
                    }) { Text("Pantalla completa") }
                }
            }
        }

        // ------------------------------------------------ v2
        Seccion("Opciones de la versión 2", "✨") {
            Ayuda("Solo las usa el panel v2 (la v1 las ignora).")
            FilaInterruptor("Resumen hablado al apagar la alarma", cfg.vozResumen) { guardar(cfg.copy(vozResumen = it)) }
            Paso("Amanecer simulado antes de la alarma", cfg.amanecerMin, 0..30, unidad = " min") { guardar(cfg.copy(amanecerMin = it)) }
            var noche by remember { mutableStateOf(alm.resumenNoche) }
            FilaInterruptor("«Mientras dormías»", noche, "Cuenta las notificaciones de la noche por app (nunca su contenido) y las llamadas perdidas.") {
                noche = it; alm.resumenNoche = it
            }
            if (noche) FilaBotones {
                OutlinedButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) { Text("Dar acceso a notificaciones") }
            }
            var bat by remember { mutableStateOf(alm.enviarBateria) }
            FilaInterruptor("Batería del móvil en la tablet", bat, "Para saber desde la cama si lo dejaste cargando.") {
                bat = it; alm.enviarBateria = it; Noche.programarBateria(ctx)
            }
        }

        // ------------------------------------------------ Claude
        Seccion("Marcador de Claude", "🤖") {
            val t = tabletas.firstOrNull()
            val url = if (t != null) t.url else "http://IP-DE-LA-TABLET:8765"
            Ayuda("La tablet muestra en qué está trabajando Claude Code y si te necesita. En el ordenador, copia esto en ~/.claude/settings.json (está explicado en claude_hooks.md del proyecto):")
            val texto = hooksClaude(url)
            Text(texto, fontSize = 11.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
            FilaBotones {
                OutlinedButton(onClick = {
                    ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("hooks", texto))
                    estado = "Copiado al portapapeles"
                }) { Text("Copiar") }
            }
        }

        // ------------------------------------------------ Pruebas
        Seccion("Probar", "🧪") {
            fun enviarPrueba(ruta: String, cuerpo: JSONObject, ok: String) {
                ambito.launch {
                    val n = withContext(Dispatchers.IO) { Conexion.enviar(ctx, ruta, cuerpo, buscarSiNo = true) }
                    // Fuera de casa: por la nube (encender, aviso y actualizar)
                    val tipo = when (ruta) { "/despertar" -> "despertar"; "/aviso" -> "aviso"; "/actualizar" -> "actualizar"; else -> "" }
                    if (n == 0 && Nube.activa && tipo.isNotEmpty()) {
                        Nube.escribir(cfg.codigoNube, "orden", JSONObject(cuerpo.toString()).put("tipo", tipo).put("t", System.currentTimeMillis()))
                        estado = "$ok (por la nube)"
                    } else estado = if (n > 0) ok else "⚠️ No se encontró la tablet"
                }
            }
            FilaBotones {
                OutlinedButton(onClick = { enviarPrueba("/despertar", JSONObject().put("minutos", 5), "Panel encendido 5 min") }) { Text("Encender panel") }
                OutlinedButton(onClick = { enviarPrueba("/actualizar", JSONObject(), "Actualizando datos") }) { Text("Actualizar") }
            }
            FilaBotones {
                OutlinedButton(onClick = {
                    enviarPrueba("/llamada", Llamada(EstadoLlamada.SONANDO, "Llamada de prueba", "600 000 000", System.currentTimeMillis()).toJson(), "Llamada de prueba enviada")
                    ambito.launch { delay(8_000); withContext(Dispatchers.IO) { Conexion.enviar(ctx, "/llamada", Llamada(EstadoLlamada.COLGADA, "", "", System.currentTimeMillis()).toJson()) } }
                }) { Text("Llamada") }
                OutlinedButton(onClick = { enviarPrueba("/aviso", Aviso("Hola desde el móvil", "Esto es un aviso de prueba", "👋", 2).toJson(), "Aviso enviado") }) { Text("Aviso") }
            }
            FilaBotones {
                OutlinedButton(onClick = { Respaldo.probar(ctx, 10); estado = "La alarma del móvil sonará en 10 s" }) { Text("Alarma del móvil (10 s)") }
            }
        }
        }
        Spacer(Modifier.height(40.dp))
    }
}

/** Configuración de "hooks" de Claude Code que avisa a la tablet. */
fun hooksClaude(url: String): String {
    val q = "\\\""   // comilla escapada dentro del JSON: \"
    fun cmd(campos: String) = "curl -s -m 2 -X POST $url/claude -d '{$campos}' >/dev/null 2>&1 || true"
    fun par(k: String, v: String) = "$q$k$q:$q$v$q"
    val trabajando = cmd(par("estado", "trabajando") + "," + par("tarea", "Nueva petición"))
    val paso = cmd(par("estado", "trabajando"))
    val espera = cmd(par("estado", "esperando") + "," + par("tarea", "Claude necesita tu respuesta"))
    val fin = cmd(par("estado", "terminado") + "," + par("tarea", "Ha terminado"))
    fun h(evento: String, c: String) = "    \"$evento\": [{\"hooks\": [{\"type\": \"command\", \"command\": \"$c\"}]}]"
    return listOf(
        "{",
        "  \"hooks\": {",
        h("UserPromptSubmit", trabajando) + ",",
        h("PreToolUse", paso) + ",",
        h("Notification", espera) + ",",
        h("Stop", fin),
        "  }",
        "}"
    ).joinToString("\n")
}

@Composable
private fun EditorDestino(d: Destino, nuevo: Boolean, onGuardar: (Destino) -> Unit, onBorrar: () -> Unit, onCerrar: () -> Unit) {
    var x by remember { mutableStateOf(d) }
    var buscar by remember { mutableStateOf(nuevo) }
    AlertDialog(
        onDismissRequest = onCerrar,
        confirmButton = { Button(enabled = x.nombre.isNotBlank(), onClick = { onGuardar(x) }) { Text("Guardar") } },
        dismissButton = {
            Row {
                if (!nuevo) TextButton(onClick = onBorrar) { Text("Borrar") }
                TextButton(onClick = onCerrar) { Text("Cancelar") }
            }
        },
        title = { Text(if (nuevo) "Nuevo destino" else x.nombre) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(x.nombre.ifBlank { "Sin sitio" }, fontSize = 15.sp)
                        Ayuda("%.4f, %.4f".format(Locale.US, x.lat, x.lon))
                    }
                    OutlinedButton(onClick = { buscar = true }) { Text("Buscar sitio") }
                }
                OutlinedTextField(x.nombre, { x = x.copy(nombre = it) }, label = { Text("Nombre (Facultad, Trabajo…)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("Días", fontSize = 14.sp)
                Row {
                    DIAS_ORDEN.forEach { dia ->
                        FilterChip(
                            selected = dia in x.dias,
                            onClick = { x = x.copy(dias = if (dia in x.dias) x.dias - dia else x.dias + dia) },
                            label = { Text((NOMBRE_DIA[dia] ?: "").take(1)) },
                            modifier = Modifier.padding(end = 2.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Llegas a las", modifier = Modifier.weight(1f)); BotonHora(x.desdeMin) { x = x.copy(desdeMin = it) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Sales a las", modifier = Modifier.weight(1f)); BotonHora(x.hastaMin) { x = x.copy(hastaMin = it) }
                }
                Text("Cómo vas", fontSize = 14.sp)
                Column {
                    Modo.entries.chunked(3).forEach { fila ->
                        Row {
                            fila.forEach { m ->
                                FilterChip(selected = x.modo == m, onClick = { x = x.copy(modo = m) }, label = { Text("${m.emoji} ${m.etiqueta}") }, modifier = Modifier.padding(end = 4.dp))
                            }
                        }
                    }
                }
                if (x.modo == Modo.COCHE || x.modo == Modo.MOTO) {
                    OutlinedTextField(x.carreteras, { x = x.copy(carreteras = it) }, label = { Text("Carreteras (M-30, A-4)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Ayuda("Para las incidencias de la DGT en tu trayecto.")
                }
                if (x.modo == Modo.TRANSPORTE) {
                    OutlinedTextField(x.lineas, { x = x.copy(lineas = it) }, label = { Text("Líneas (C-4, L10, 441)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Ayuda("Cercanías C-x (con retrasos en directo), Metro L-x, Metro Ligero MLx o autobús.")
                }
                Paso("Margen al calcular la salida", x.margenMin, 0..60, 5, " min") { x = x.copy(margenMin = it) }
            }
        }
    )
    if (buscar) BuscarLugar("Destino", onElegido = { l -> x = x.copy(nombre = x.nombre.ifBlank { l.nombre.substringBefore(",") }, lat = l.lat, lon = l.lon); buscar = false },
        onCerrar = { buscar = false })
}

@Composable
private fun BuscarLugar(titulo: String, onElegido: (Lugar) -> Unit, onCerrar: () -> Unit) {
    var q by remember { mutableStateOf("") }
    var res by remember { mutableStateOf<List<Lugar>>(emptyList()) }
    var cargando by remember { mutableStateOf(false) }
    var nombre by remember { mutableStateOf("") }
    val ambito = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onCerrar,
        confirmButton = { TextButton(onClick = onCerrar) { Text("Cerrar") } },
        title = { Text(titulo) },
        text = {
            Column {
                OutlinedTextField(q, { q = it }, label = { Text("Calle, plaza, barrio o ciudad") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre corto (opcional): Facultad, Trabajo…") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(enabled = q.length >= 3 && !cargando, onClick = {
                    cargando = true
                    ambito.launch { res = withContext(Dispatchers.IO) { Lugares.buscar(q) }; cargando = false }
                }) { Text(if (cargando) "Buscando…" else "Buscar") }
                res.forEach { l ->
                    Text(l.nombre, fontSize = 15.sp, modifier = Modifier.fillMaxWidth().clickable {
                        onElegido(if (nombre.isNotBlank()) l.copy(nombre = nombre.trim()) else l)
                    }.padding(vertical = 8.dp))
                    HorizontalDivider()
                }
            }
        }
    )
}
