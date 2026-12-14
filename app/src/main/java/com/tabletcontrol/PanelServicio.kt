package com.tabletcontrol

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.tabletcontrol.comun.Aviso
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.Nube
import com.tabletcontrol.comun.Protocolo
import org.json.JSONObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * El corazón del panel: siempre en marcha (servicio en primer plano).
 *  - Servidor HTTP para el móvil y NSD para que el móvil lo encuentre solo.
 *  - Alarmas, sonido y encendido de pantalla.
 *  - Actualización periódica de los datos.
 */
class PanelServicio : Service() {

    companion object {
        private const val CANAL = "panel"
        private const val ID_NOTIF = 1

        fun iniciar(context: Context, accion: String? = null, instancia: Long = 0L) {
            val i = Intent(context, PanelServicio::class.java).setAction(accion).putExtra("instancia", instancia)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i) else context.startService(i)
        }
    }

    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var almacen: Almacen
    private lateinit var actualizador: Actualizador
    private var servidor: Servidor? = null
    private var nsd: NsdManager? = null
    private var registro: NsdManager.RegistrationListener? = null
    private var dejarDeEscuchar: List<() -> Unit> = emptyList()
    private var codigoEscuchado = ""
    private var ultimaOrden = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        almacen = Almacen(this)
        actualizador = Actualizador(this)
        Casa.iniciar(this)
        // Versión developer: tus datos (clave de finanzas, repositorio y token de GitHub)
        if (BuildConfig.DEV) {
            com.tabletcontrol.comun.Personal.claveFinanzas = BuildConfig.DEV_FINANZAS_KEY
            com.tabletcontrol.comun.Personal.repoFinanzas = BuildConfig.DEV_FINANZAS_REPO
            com.tabletcontrol.comun.Personal.tokenGithub = BuildConfig.DEV_GITHUB_TOKEN
        }
        primerPlano()

        // Recuperar lo guardado
        Panel.cambiar {
            it.copy(
                config = almacen.config,
                alarma = almacen.alarma.copy(sonando = false),
                despiertoHasta = almacen.despiertoHasta,
                ip = ipLocal()
            )
        }
        AlarmaTablet.reprogramar(this)

        servidor = Servidor(this, BuildConfig.PUERTO, object : Servidor.Acciones {
            override fun configRecibida(cfg: ConfigPanel) = aplicarConfig(cfg)
            override fun apagarAlarma() = AlarmaTablet.apagar(this@PanelServicio)
            override fun despertar(minutos: Int) = Pantalla.despertar(this@PanelServicio, minutos)
            override fun actualizarYa() { ambito.launch { actualizador.ciclo(forzar = true) } }
        }).also { it.arrancar() }
        anunciar()

        // Firebase (si la app se compiló con google-services.json)
        Nube.iniciar(this, BuildConfig.FB_API_KEY, BuildConfig.FB_APP_ID, BuildConfig.FB_PROJECT_ID, BuildConfig.FB_DB_URL)
        escucharNube()

        // Bucle de actualización: cada minuto mira qué toca (no gasta si no toca nada)
        ambito.launch {
            var vuelta = 0
            while (isActive) {
                runCatching { actualizador.ciclo() }
                limpiarCaducados()
                if (vuelta++ % 5 == 0) publicarEstado()
                if (BuildConfig.DEV) runCatching { Disparo.quizas(Panel.actual.config) }
                delay(60_000L)
            }
        }
        // La IP puede cambiar (router): se revisa cada 10 minutos
        ambito.launch {
            while (isActive) {
                delay(600_000L)
                val ip = ipLocal()
                if (ip != Panel.actual.ip) {
                    Panel.cambiar { it.copy(ip = ip) }
                    retirarAnuncio(); anunciar()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val inst = intent?.getLongExtra("instancia", 0L) ?: 0L
        when (intent?.action) {
            "SONAR" -> AlarmaTablet.sonar(this, inst)
            "APAGAR" -> AlarmaTablet.apagar(this)
            "POSPONER" -> AlarmaTablet.posponer(this)
            "DESPERTAR" -> {
                Pantalla.despertar(this, Panel.actual.config.minutosDespierto)
                AlarmaTablet.reprogramar(this)
                ambito.launch { actualizador.ciclo(forzar = true) }
            }
            "PREPARAR" -> {
                val wl = Pantalla.cpu(this, 120_000L, "tabletcontrol:preparar")
                ambito.launch {
                    runCatching { actualizador.ciclo(forzar = true) }
                    runCatching { wl?.release() }
                }
            }
            "AMANECER" -> Amanecer.empezar(this, inst)
            "NOCHE" -> {
                // Rato antes de dormir: encendida (tenue) hasta la hora de dormir
                Pantalla.despertar(this, AlarmaTablet.minutosHastaDormir(Panel.actual.config))
                AlarmaTablet.reprogramar(this)
                ambito.launch { actualizador.ciclo(forzar = true) }
            }
            "ACTUALIZAR" -> ambito.launch { actualizador.ciclo(forzar = true) }
            "REPROGRAMAR" -> AlarmaTablet.reprogramar(this)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        dejarDeEscuchar.forEach { runCatching { it() } }
        servidor?.parar()
        retirarAnuncio()
        ambito.cancel()
        Sonido.parar(this)
        super.onDestroy()
    }

    private fun aplicarConfig(cfg: ConfigPanel) {
        val nueva = if (cfg.version == 0L) cfg.copy(version = System.currentTimeMillis()) else cfg
        if (BuildConfig.V3) {
            // v3: notas nuevas encienden la pantalla un momento; se olvidan las marcas de lo que ya no existe
            val antes = Panel.actual.config.notas.map { it.id }.toSet()
            if (nueva.notas.any { it.id !in antes } && Panel.actual.config.version > 0L) Pantalla.despertar(this, 3)
            Casa.limpiar(nueva.notas.map { it.id }.toSet(), nueva.compra.map { it.id }.toSet())
        }
        almacen.config = nueva
        Panel.cambiar { it.copy(config = nueva) }
        AlarmaTablet.reprogramar(this)
        actualizador.invalidar()
        ambito.launch { actualizador.ciclo() }
        if (nueva.codigoNube != codigoEscuchado) escucharNube()
        publicarEstado()
    }

    // ---------- Firebase ----------

    private fun escucharNube() {
        val codigo = Panel.actual.config.codigoNube
        dejarDeEscuchar.forEach { runCatching { it() } }
        dejarDeEscuchar = emptyList()
        codigoEscuchado = codigo
        if (!Nube.activa || codigo.isBlank()) return
        dejarDeEscuchar = listOf(
            // Configuración nueva desde el móvil (aunque no esté en casa)
            Nube.escuchar(codigo, "config") { o ->
                // Lo de la nube no trae la cartera (solo llega por la wifi): se conserva la que hay
                val cfg = ConfigPanel.fromJson(o).copy(cartera = Panel.actual.config.cartera, operaciones = Panel.actual.config.operaciones)
                if (cfg.version > Panel.actual.config.version) aplicarConfig(cfg)
            },
            // Órdenes puntuales: encender, aviso, actualizar
            Nube.escuchar(codigo, "orden") { o ->
                val t = o.optLong("t")
                if (t <= ultimaOrden || System.currentTimeMillis() - t > 10 * 60_000L) return@escuchar
                ultimaOrden = t
                when (o.optString("tipo")) {
                    "despertar" -> Pantalla.despertar(this, o.optInt("minutos", 5).coerceIn(1, 240))
                    "aviso" -> {
                        val a = Aviso.fromJson(o)
                        Panel.cambiar { it.copy(aviso = a, avisoHasta = System.currentTimeMillis() + a.minutos * 60_000L) }
                        Pantalla.despertar(this, a.minutos.coerceAtMost(5))
                    }
                    "actualizar" -> ambito.launch { actualizador.ciclo(forzar = true) }
                    // v3
                    "temporizador" -> if (BuildConfig.V3) Casa.temporizador(o.optInt("minutos", 5).coerceIn(1, 600), o.optString("nombre"))
                    "sonido" -> if (BuildConfig.V3) Casa.sonido(TipoSonido.de(o.optString("sonido")), o.optInt("minutos", 45))
                    "parar_sonido" -> Casa.pararSonido()
                }
            }
        )
    }

    /** Lo que ve el móvil desde fuera: si la tablet está viva, su alarma y su batería. */
    private fun publicarEstado() {
        val e = Panel.actual
        if (!Nube.activa || e.config.codigoNube.isBlank()) return
        Nube.escribir(e.config.codigoNube, "estado", Informe.json())
    }

    private fun limpiarCaducados() {
        val ahora = System.currentTimeMillis()
        val e = Panel.actual
        if (e.aviso != null && ahora > e.avisoHasta) Panel.cambiar { it.copy(aviso = null) }
        // Una llamada "sonando" de hace más de 2 minutos ya no suena
        if (e.llamada != null && ahora - e.llamada.hora > 120_000L) Panel.cambiar { it.copy(llamada = null) }
        // Claude sin noticias en 30 min: se da por terminado
        if (e.claude.estado != "inactivo" && ahora - e.claude.actualizado > 30 * 60_000L) {
            Panel.cambiar { it.copy(claude = it.claude.copy(estado = "inactivo")) }
        }
        // Las llamadas perdidas y el resumen de la noche se borran a mediodía
        val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        if (h >= 13 && (e.llamadasPerdidas.isNotEmpty() || e.noche != null)) {
            val viejas = e.llamadasPerdidas.all { ahora - it.hora > 6 * 3_600_000L }
            if (viejas) Panel.cambiar { it.copy(llamadasPerdidas = emptyList(), noche = null) }
        }
    }

    private fun primerPlano() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm?.createNotificationChannel(NotificationChannel(CANAL, "Panel", NotificationManager.IMPORTANCE_MIN))
        }
        val abrir = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Panel en marcha")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setContentIntent(abrir)
            .build()
        startForeground(ID_NOTIF, n)
    }

    // ---------- NSD: que el móvil encuentre la tablet sin escribir la IP ----------

    private fun anunciar() {
        val m = getSystemService(NsdManager::class.java) ?: return
        nsd = m
        val info = NsdServiceInfo().apply {
            serviceName = getString(R.string.app_name)
            serviceType = Protocolo.SERVICIO
            port = BuildConfig.PUERTO
        }
        val l = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(s: NsdServiceInfo) {}
            override fun onRegistrationFailed(s: NsdServiceInfo, e: Int) {}
            override fun onServiceUnregistered(s: NsdServiceInfo) {}
            override fun onUnregistrationFailed(s: NsdServiceInfo, e: Int) {}
        }
        registro = l
        runCatching { m.registerService(info, NsdManager.PROTOCOL_DNS_SD, l) }
    }

    private fun retirarAnuncio() {
        val l = registro ?: return
        runCatching { nsd?.unregisterService(l) }
        registro = null
    }

    private fun ipLocal(): String = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { it.isSiteLocalAddress }?.hostAddress
    }.getOrNull().orEmpty()
}
