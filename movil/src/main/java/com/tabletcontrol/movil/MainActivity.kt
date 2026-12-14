package com.tabletcontrol.movil

import android.Manifest
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.material3.NavigationBarItem
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tabletcontrol.comun.Aviso
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.EstadoLlamada
import com.tabletcontrol.comun.Llamada
import com.tabletcontrol.comun.Nube
import com.tabletcontrol.movil.ui.AccionesHoy
import com.tabletcontrol.movil.ui.Pantalla
import com.tabletcontrol.movil.ui.PantallaAjustes
import com.tabletcontrol.movil.ui.PantallaCasa
import com.tabletcontrol.movil.ui.PantallaModulos
import com.tabletcontrol.movil.ui.PantallaClaude
import com.tabletcontrol.movil.ui.PantallaConexion
import com.tabletcontrol.movil.ui.PantallaDespertador
import com.tabletcontrol.movil.ui.PantallaDestinos
import com.tabletcontrol.movil.ui.PantallaFinanzas
import com.tabletcontrol.movil.ui.PantallaGuia
import com.tabletcontrol.movil.ui.PantallaHoy
import com.tabletcontrol.movil.ui.PantallaLlamadas
import com.tabletcontrol.movil.ui.PantallaPantallaTablet
import com.tabletcontrol.movil.ui.PantallaPersonal
import com.tabletcontrol.movil.ui.PantallaProbar
import com.tabletcontrol.movil.ui.PantallaRecordatorios
import com.tabletcontrol.movil.ui.PantallaRopa
import com.tabletcontrol.movil.ui.PantallaV2
import com.tabletcontrol.movil.ui.ScreenHeader
import com.tabletcontrol.movil.ui.TemaPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Firebase (si se compiló con google-services.json) y el código secreto que une móvil y tablet
        Nube.iniciar(this, BuildConfig.FB_API_KEY, BuildConfig.FB_APP_ID, BuildConfig.FB_PROJECT_ID, BuildConfig.FB_DB_URL)
        if (BuildConfig.DEV) {
            com.tabletcontrol.comun.Personal.claveFinanzas = BuildConfig.DEV_FINANZAS_KEY
            com.tabletcontrol.comun.Personal.repoFinanzas = BuildConfig.DEV_FINANZAS_REPO
            com.tabletcontrol.comun.Personal.tokenGithub = BuildConfig.DEV_GITHUB_TOKEN
        }
        val alm = AlmacenMovil(this)
        if (alm.config.codigoNube.isBlank()) alm.config = alm.config.copy(codigoNube = Nube.codigoNuevo())
        Respaldo.programar(this)
        Noche.programarBateria(this)
        setContent { TemaPanel { App() } }
    }
}

@Composable
private fun App() {
    val ctx = LocalContext.current
    val alm = remember { AlmacenMovil(ctx) }
    val ambito = rememberCoroutineScope()
    val avisos = remember { SnackbarHostState() }
    fun aviso(t: String) { ambito.launch { avisos.currentSnackbarData?.dismiss(); avisos.showSnackbar(t) } }

    var cfg by remember { mutableStateOf(alm.config) }
    var tabletas by remember { mutableStateOf(alm.tabletas) }
    var conexion by remember { mutableStateOf("") }
    var buscando by remember { mutableStateOf(false) }
    var cambios by remember { mutableIntStateOf(0) }
    var pantalla by remember { mutableStateOf(Pantalla.HOY) }
    var nuevoDestino by remember { mutableIntStateOf(0) }

    val datos by DatosMovil.datos.collectAsState()
    val cargando by DatosMovil.cargando.collectAsState()

    // Estado de la tablet: por la wifi (al momento) o por la nube (desde fuera); vale el más reciente
    var tabletWifi by remember { mutableStateOf<JSONObject?>(null) }
    var tabletNube by remember { mutableStateOf<JSONObject?>(null) }
    DisposableEffect(cfg.codigoNube) {
        val parar = Nube.escuchar(cfg.codigoNube, "estado") { tabletNube = it.put("_via", "nube") }
        onDispose { parar() }
    }
    val tablet = listOfNotNull(tabletWifi, tabletNube).maxByOrNull { it.optLong("visto") }
    // Cambios hechos desde otro móvil de la casa (por la nube)
    DisposableEffect(cfg.codigoNube) {
        val parar = Nube.escuchar(cfg.codigoNube, "config") { o ->
            val remota = runCatching { ConfigPanel.fromJson(o) }.getOrNull() ?: return@escuchar
            if (remota.version > cfg.version) { val r = remota.copy(cartera = cfg.cartera, operaciones = cfg.operaciones); cfg = r; alm.config = r; Respaldo.programar(ctx) }
        }
        onDispose { parar() }
    }

    fun guardar(nueva: ConfigPanel) {
        val antes = cfg
        cfg = nueva.copy(version = System.currentTimeMillis())
        alm.config = cfg
        Respaldo.programar(ctx)
        // Por la nube llega a la tablet aunque no estés en casa
        // La cartera no sube a la nube: solo va a la tablet por la wifi
        Nube.escribir(cfg.codigoNube, "config", cfg.sinDatosPrivados().toJson())
        // Si cambia algo de lo que dependen los datos, se recalculan
        if (antes.casa != nueva.casa || antes.destinos != nueva.destinos || antes.claveFinanzas != nueva.claveFinanzas ||
            antes.repoFinanzas != nueva.repoFinanzas || antes.presupuestoVivienda != nueva.presupuestoVivienda) DatosMovil.invalidar()
        cambios++
    }

    fun refrescar(forzar: Boolean) {
        ambito.launch {
            launch { DatosMovil.actualizar(ctx, cfg, forzar) }
            tabletWifi = withContext(Dispatchers.IO) { Conexion.estadoTablet(ctx) }
        }
    }

    /** Orden a la tablet por la wifi y, si no está, por la nube. */
    fun orden(tipo: String) {
        val (ruta, cuerpo, ok) = when (tipo) {
            "despertar" -> Triple("/despertar", JSONObject().put("minutos", 5), "Pantalla de la tablet encendida 5 min")
            "actualizar" -> Triple("/actualizar", JSONObject(), "La tablet está actualizando sus datos")
            "aviso" -> Triple("/aviso", Aviso("Hola desde el móvil", "Esto es un aviso de prueba", "👋", 2).toJson(), "Aviso enviado")
            "llamada" -> Triple("/llamada", Llamada(EstadoLlamada.SONANDO, "Llamada de prueba", "600 000 000", System.currentTimeMillis()).toJson(), "Llamada de prueba enviada")
            "_alarma_movil" -> { aviso("La alarma del móvil sonará en 10 s"); return }
            else -> return
        }
        ambito.launch {
            val n = withContext(Dispatchers.IO) { Conexion.enviar(ctx, ruta, cuerpo, buscarSiNo = true) }
            if (n == 0 && Nube.activa && tipo in setOf("despertar", "aviso", "actualizar")) {
                Nube.escribir(cfg.codigoNube, "orden", JSONObject(cuerpo.toString()).put("tipo", tipo).put("t", System.currentTimeMillis()))
                aviso("$ok (por internet)")
            } else aviso(if (n > 0) ok else "⚠️ No se encontró la tablet")
            if (tipo == "llamada" && n > 0) {
                delay(8_000)
                withContext(Dispatchers.IO) { Conexion.enviar(ctx, "/llamada", Llamada(EstadoLlamada.COLGADA, "", "", System.currentTimeMillis()).toJson()) }
            }
            if (tipo == "actualizar") { delay(20_000); tabletWifi = withContext(Dispatchers.IO) { Conexion.estadoTablet(ctx) } }
        }
    }

    /** v3: orden a la tablet con cuerpo propio (temporizador, sonido, fotos); fuera de casa va por la nube. */
    fun ordenCasa(ruta: String, cuerpo: JSONObject) {
        ambito.launch {
            val n = withContext(Dispatchers.IO) { Conexion.enviar(ctx, ruta, cuerpo, buscarSiNo = true) }
            val tipo = when (ruta) {
                "/temporizador" -> "temporizador"
                "/sonido" -> if (cuerpo.optString("sonido") == "parar") "parar_sonido" else "sonido"
                else -> ""
            }
            val ok = when (tipo) { "temporizador" -> "⏲️ Temporizador en marcha"; "sonido" -> "🌙 Sonido en marcha"; "parar_sonido" -> "Sonido parado"; else -> "Hecho" }
            if (n == 0 && Nube.activa && tipo.isNotEmpty()) {
                Nube.escribir(cfg.codigoNube, "orden", JSONObject(cuerpo.toString()).put("tipo", tipo).put("t", System.currentTimeMillis()))
                aviso("$ok (por internet)")
            } else aviso(if (n > 0) ok else "⚠️ No se encontró la tablet")
            delay(1_500)
            tabletWifi = withContext(Dispatchers.IO) { Conexion.estadoTablet(ctx) }
        }
    }

    // Cada cambio se envía a la tablet (un segundo después del último toque)
    LaunchedEffect(cambios) {
        if (cambios == 0) return@LaunchedEffect
        delay(1_000L)
        val n = withContext(Dispatchers.IO) { Conexion.enviarConfig(ctx, cfg) }
        conexion = if (n > 0) "✅ Enviado a la tablet · ${SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())}"
        else if (Nube.activa) "☁️ Enviado por internet (la tablet no está en esta wifi)"
        else "⚠️ No se encontró la tablet. ¿Estáis en la misma wifi?"
        if (n > 0) tabletWifi = withContext(Dispatchers.IO) { Conexion.estadoTablet(ctx) }
    }

    // Al abrir: buscar la tablet y cargar los datos
    LaunchedEffect(Unit) {
        launch { DatosMovil.actualizar(ctx, cfg) }
        buscando = true
        val t = withContext(Dispatchers.IO) { Conexion.alcanzables(ctx) }
        tabletas = alm.tabletas
        conexion = if (t.isEmpty()) "No se encuentra la tablet en esta wifi" else "Conectado con ${t.joinToString { it.nombre }}"
        buscando = false
        // Varios móviles (familia): si la tablet tiene ajustes más nuevos que este móvil, se usan esos
        if (t.isNotEmpty()) {
            val remota = withContext(Dispatchers.IO) { Conexion.configTablet(ctx) }
            if (remota != null && remota.version > cfg.version) {
                cfg = remota; alm.config = remota; Respaldo.programar(ctx); DatosMovil.invalidar()
                conexion = "Conectado · ajustes al día con la tablet"
            } else cambios++ // En casa, la tablet recibe la configuración (y el código de la nube)
        }
        tabletWifi = withContext(Dispatchers.IO) { Conexion.estadoTablet(ctx) }
    }

    // Al volver a la app se refresca lo caducado; con la app abierta, la tablet cada minuto
    val ciclo = LocalLifecycleOwner.current
    DisposableEffect(ciclo) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) refrescar(false) }
        ciclo.lifecycle.addObserver(o)
        onDispose { ciclo.lifecycle.removeObserver(o) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            if (tabletas.isNotEmpty()) tabletWifi = withContext(Dispatchers.IO) { Conexion.estadoTablet(ctx) }
        }
    }

    val permisoCalendario = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) { DatosMovil.invalidar(); refrescar(true) }
    }

    BackHandler(enabled = pantalla.padre != null) { pantalla = pantalla.padre ?: Pantalla.HOY }

    // Barra de abajo con lo principal (como cualquier app): siempre se sabe dónde estás y se vuelve con un toque
    val pestanas = listOf(
        Triple(Pantalla.HOY, "☀️", "Hoy"), Triple(Pantalla.CARTERA, "💼", "Cartera"),
        Triple(Pantalla.CASA, "🏡", "Casa"), Triple(Pantalla.AJUSTES, "⚙️", "Ajustes")
    )
    val raiz = pestanas.firstOrNull { it.first == pantalla }?.first
        ?: generateSequence(pantalla) { it.padre }.firstOrNull { p -> pestanas.any { it.first == p } && p != Pantalla.HOY }
        ?: Pantalla.HOY
    Scaffold(Modifier.fillMaxSize(), snackbarHost = { SnackbarHost(avisos) }, bottomBar = {
        androidx.compose.material3.NavigationBar {
            pestanas.forEach { (p, icono, nombre) ->
                NavigationBarItem(
                    selected = raiz == p,
                    onClick = { pantalla = p },
                    icon = { androidx.compose.material3.Text(icono, fontSize = 20.sp) },
                    label = { androidx.compose.material3.Text(nombre) }
                )
            }
        }
    }) { pad ->
        Column(Modifier.padding(pad)) {
            val atras = { pantalla = pantalla.padre ?: Pantalla.HOY }
            if (pantalla != Pantalla.HOY) {
                if (pantalla == Pantalla.DESTINOS) ScreenHeader(pantalla.titulo, atras, "+ Añadir destino") { nuevoDestino++ }
                else ScreenHeader(pantalla.titulo, atras)
            }
            val m = Modifier.weight(1f)
            when (pantalla) {
                Pantalla.HOY -> PantallaHoy(cfg, datos, cargando, tablet, conexion,
                    AccionesHoy(
                        abrir = { pantalla = it },
                        refrescar = { refrescar(true) },
                        orden = { orden(it) },
                        pedirCalendario = { permisoCalendario.launch(Manifest.permission.READ_CALENDAR) }
                    ), m)
                Pantalla.AJUSTES -> PantallaAjustes({ pantalla = it }, m)
                Pantalla.DESPERTADOR -> PantallaDespertador(cfg, ::guardar, m)
                Pantalla.DESTINOS -> PantallaDestinos(cfg, ::guardar, nuevoDestino, m)
                Pantalla.RECORDATORIOS -> PantallaRecordatorios(cfg, ::guardar, m)
                Pantalla.GUIA -> PantallaGuia(m)
                Pantalla.CASA -> PantallaCasa(cfg, ::guardar, tablet, ::ordenCasa, ::aviso, m)
                Pantalla.MODULOS -> PantallaModulos(cfg, ::guardar, m)
                Pantalla.CONEXION -> PantallaConexion(cfg, tabletas, conexion, buscando,
                    onBuscar = {
                        buscando = true; conexion = "Buscando…"
                        ambito.launch {
                            val t = withContext(Dispatchers.IO) { Conexion.buscar(ctx) }
                            tabletas = alm.tabletas
                            conexion = if (t.isEmpty()) "No se encontró. Prueba a escribir la IP que sale en la tablet." else "Encontrada: ${t.joinToString { it.nombre }}"
                            buscando = false
                            if (t.isNotEmpty()) cambios++
                        }
                    },
                    onManual = { ip ->
                        ambito.launch {
                            val t = withContext(Dispatchers.IO) { Conexion.manual(ctx, ip) }
                            tabletas = alm.tabletas
                            conexion = if (t == null) "No responde $ip" else "Añadida ${t.nombre}"
                            if (t != null) cambios++
                        }
                    }, modifier = m)
                Pantalla.ROPA -> PantallaRopa(cfg, ::guardar, m)
                Pantalla.PANTALLA_TABLET -> PantallaPantallaTablet(cfg, ::guardar, m)
                Pantalla.FINANZAS -> PantallaFinanzas(cfg, ::guardar, m, onCartera = { pantalla = Pantalla.CARTERA })
                Pantalla.CARTERA -> com.tabletcontrol.movil.ui.PantallaCartera(cfg, ::guardar, datos, m)
                Pantalla.PERSONAL -> PantallaPersonal(cfg, ::guardar, m)
                Pantalla.LLAMADAS -> PantallaLlamadas(cfg, ::guardar, ::aviso, m)
                Pantalla.V2 -> PantallaV2(cfg, ::guardar, m)
                Pantalla.CLAUDE -> PantallaClaude(tabletas, ::aviso, m)
                Pantalla.PROBAR -> PantallaProbar(::orden, m)
            }
        }
    }
}
