package com.tabletcontrol

import android.Manifest
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.tabletcontrol.ui.AccionesPanel
import com.tabletcontrol.ui.PanelScreen
import com.tabletcontrol.ui.theme.TabletControlTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar

/** Batería de la tablet (la lee la actividad, la pinta la cabecera). */
object Bateria {
    var estado by mutableStateOf(-1 to false)
}

/**
 * Pantalla única del panel. Es la pantalla de inicio de la tablet: pantalla completa, sin barras,
 * "atrás" no hace nada y solo se mantiene encendida en los ratos de "despierta".
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
        )
        ocultarBarras()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })

        PanelServicio.iniciar(this)
        primerArranque()

        val acciones = AccionesPanel(
            apagarAlarma = { PanelServicio.iniciar(this, "APAGAR") },
            posponerAlarma = { PanelServicio.iniciar(this, "POSPONER") },
            probarAlarma = {
                val t = System.currentTimeMillis() + 60_000L
                val alm = Almacen(this)
                alm.pospuestaA = t
                alm.pospuestaInstancia = t
                AlarmaTablet.reprogramar(this)
            },
            probarEncendido = {
                Pantalla.dejarApagar(this)
                val t = System.currentTimeMillis() + 60_000L
                val am = getSystemService(android.app.AlarmManager::class.java)
                val pi = android.app.PendingIntent.getBroadcast(
                    this, 299,
                    Intent(this, ReceptorAlarma::class.java).setAction(AlarmaTablet.ACCION).putExtra(AlarmaTablet.EXTRA_TIPO, "DESPERTAR"),
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                )
                am?.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, t, pi)
            },
            mantenerEncendida = { m -> Pantalla.despertar(this, m) },
            apagarYa = { Pantalla.dejarApagar(this); aplicarPantalla() },
            actualizar = { PanelServicio.iniciar(this, "ACTUALIZAR") },
            permisos = { pedirPermisos() },
            bateria = { pedirSinOptimizar() },
            abrirAjustes = { abrir(Intent(Settings.ACTION_SETTINGS)) },
            elegirInicio = { if (!abrir(Intent(Settings.ACTION_HOME_SETTINGS))) abrir(Intent(Settings.ACTION_SETTINGS)) },
            cerrarAviso = { Panel.cambiar { it.copy(aviso = null) } },
            probarVoz = { Voz.buenosDias(this) },
            tocar = { Pantalla.despertar(this, 5); Casa.tocar() },
            guiaVista = { Almacen(this).guiaVista = true },
            mostrarGuiaAlEmpezar = !Almacen(this).guiaVista,
            usarTablet = { usarTabletNormal() },
            permisoPantalla = {
                abrir(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName")))
            }
        )

        setContent {
            TabletControlTheme(darkTheme = true, dynamicColor = false) {
                val e by Panel.estado.collectAsState()
                PanelScreen(e, acciones)
            }
        }

        // Cada pocos segundos: ¿pantalla encendida o no? brillo, batería
        lifecycleScope.launch {
            while (isActive) {
                aplicarPantalla()
                leerBateria()
                delay(10_000L)
            }
        }
        // Y en cuanto cambie algo importante (alarma, llamada, amanecer)
        lifecycleScope.launch {
            Panel.estado.collect { aplicarPantalla() }
        }
    }

    override fun onResume() {
        super.onResume()
        ocultarBarras()
        aplicarPantalla()
        restaurarTiempoPantalla()
    }

    // ---------- Usar la tablet como siempre ----------

    /**
     * Abre el escritorio habitual de la tablet (el de Samsung). El panel sigue siendo la pantalla de inicio:
     * con el botón Inicio se vuelve aquí, y la alarma y las llamadas siguen saliendo por encima.
     */
    private fun usarTabletNormal() {
        val inicio = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val otros = packageManager.queryIntentActivities(inicio, 0).map { it.activityInfo }.filter {
            !it.packageName.startsWith("com.tabletcontrol") &&
                it.packageName != "com.android.settings" && it.packageName != "com.android.provision"
        }
        val elegido = otros.firstOrNull { it.packageName.contains("launcher", true) } ?: otros.firstOrNull()
        alargarTiempoPantalla()
        val ok = elegido != null && abrir(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setClassName(elegido.packageName, elegido.name)
        )
        // Si no hay otro escritorio, al menos los ajustes de Android
        if (!ok) abrir(Intent(Settings.ACTION_SETTINGS))
    }

    /** Mientras usas la tablet normal, la pantalla aguanta 5 minutos (si se ha dado el permiso). */
    private fun alargarTiempoPantalla() {
        if (!Settings.System.canWrite(this)) return
        runCatching {
            val actual = Settings.System.getInt(contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 30_000)
            if (actual < 300_000) {
                Almacen(this).tiempoPantallaOriginal = actual
                Settings.System.putInt(contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 300_000)
            }
        }
    }

    /** Al volver al panel, la pantalla vuelve a apagarse rápido como antes. */
    private fun restaurarTiempoPantalla() {
        val alm = Almacen(this)
        val original = alm.tiempoPantallaOriginal
        if (original <= 0 || !Settings.System.canWrite(this)) return
        runCatching { Settings.System.putInt(contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, original) }
        alm.tiempoPantallaOriginal = 0
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) ocultarBarras()
    }

    private var ultimoBrillo = -2f
    private var ultimoEncendida: Boolean? = null

    /** Mantener encendida o dejar que se apague, y el brillo según la hora. */
    private fun aplicarPantalla() {
        val e = Panel.actual
        val ahora = System.currentTimeMillis()
        val encendida = ahora < e.despiertoHasta || e.alarma.sonando || e.llamada != null || (BuildConfig.V2 && e.amanecer >= 0f)
        if (encendida != ultimoEncendida) {
            if (encendida) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            ultimoEncendida = encendida
        }
        val hora = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        // De noche, salvo que te acabes de despertar (alarma atendida hace menos de 2 h)
        val noche = (hora >= 23 || hora < 7) && ahora - e.alarma.atendida > 2 * 3_600_000L
        val rato = com.tabletcontrol.ui.enRatoNoche(e, java.time.LocalDateTime.now())
        val brillo = when {
            BuildConfig.V2 && e.amanecer >= 0f -> 0.02f + 0.9f * e.amanecer
            e.alarma.sonando -> 1f
            // Antes de dormir: pantalla tenue
            rato -> 0.18f
            // De noche, una llamada o un aviso no deben deslumbrar
            noche -> 0.08f
            else -> -1f   // el automático de Android
        }
        if (brillo != ultimoBrillo) {
            window.attributes = window.attributes.apply { screenBrightness = brillo }
            ultimoBrillo = brillo
        }
    }

    private fun leerBateria() {
        val i = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return
        val nivel = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val escala = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val cargando = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
        val pct = if (nivel >= 0 && escala > 0) nivel * 100 / escala else -1
        if (Bateria.estado != (pct to cargando)) Bateria.estado = pct to cargando
    }

    /** La primera vez: pedir el calendario y que Android no duerma la app (hace falta tocar la tablet una vez). */
    private fun primerArranque() {
        val alm = Almacen(this)
        if (alm.primerArranqueHecho) return
        alm.primerArranqueHecho = true
        pedirPermisos()
        pedirSinOptimizar()
    }

    private fun pedirPermisos() {
        requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), 1)
    }

    @Deprecated("API de permisos clásica: suficiente para un único permiso")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        @Suppress("DEPRECATION")
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        PanelServicio.iniciar(this, "ACTUALIZAR")
    }

    private fun pedirSinOptimizar() {
        val pm = getSystemService(PowerManager::class.java) ?: return
        if (pm.isIgnoringBatteryOptimizations(packageName)) return
        abrir(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
    }

    private fun ocultarBarras() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.hide(WindowInsetsCompat.Type.systemBars())
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    private fun abrir(intent: Intent): Boolean = try {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (e: Exception) { false }
}
