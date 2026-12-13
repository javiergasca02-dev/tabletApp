package com.tabletcontrol

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.tabletcontrol.ui.AccionesPanel
import com.tabletcontrol.ui.EstadoPanel
import com.tabletcontrol.ui.PanelScreen
import com.tabletcontrol.ui.theme.TabletControlTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Pantalla única del panel. Es la pantalla de inicio de la tablet:
 * pantalla completa, sin barras, y solo se mantiene encendida en las ventanas de "despierto".
 */
class MainActivity : ComponentActivity() {

    private lateinit var prefs: PanelPrefs
    private var estado by mutableStateOf(EstadoPanel())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PanelPrefs(this)

        // Mostrarse encima del bloqueo y encender la pantalla al abrirse (API 25)
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
        )
        ocultarBarras()
        Despertador.programarSiguiente(this)

        // Siendo la pantalla de inicio, "atrás" no hace nada
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })

        val acciones = AccionesPanel(
            probarDespertar = { Despertador.programarPrueba(this, 60) },
            mantenerEncendida = { minutos ->
                prefs.despiertoHasta = System.currentTimeMillis() + minutos * 60_000L
                actualizar()
            },
            apagarYa = {
                prefs.despiertoHasta = 0L
                actualizar()
            },
            abrirAjustes = { abrir(Intent(Settings.ACTION_SETTINGS)) },
            elegirInicio = {
                if (!abrir(Intent(Settings.ACTION_HOME_SETTINGS))) abrir(Intent(Settings.ACTION_SETTINGS))
            }
        )

        setContent {
            TabletControlTheme(darkTheme = true, dynamicColor = false) {
                PanelScreen(estado = estado, acciones = acciones)
            }
        }

        // Comprueba cada 15 s si la pantalla debe seguir encendida y refresca batería
        lifecycleScope.launch {
            while (isActive) {
                actualizar()
                delay(15_000L)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        actualizar()
    }

    override fun onResume() {
        super.onResume()
        ocultarBarras()
        actualizar()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) ocultarBarras()
    }

    private fun actualizar() {
        val ahora = System.currentTimeMillis()
        val despierta = ahora < prefs.despiertoHasta
        if (despierta) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            // Sin esta marca, la pantalla se apaga sola según el tiempo de espera de Android
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        val (nivel, cargando) = leerBateria()
        estado = EstadoPanel(
            bateria = nivel,
            cargando = cargando,
            siguienteDespertar = prefs.siguienteProgramado,
            despiertoHasta = if (despierta) prefs.despiertoHasta else 0L
        )
    }

    private fun leerBateria(): Pair<Int, Boolean> {
        val i = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return -1 to false
        val nivel = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val escala = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val estadoCarga = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val cargando = estadoCarga == BatteryManager.BATTERY_STATUS_CHARGING ||
            estadoCarga == BatteryManager.BATTERY_STATUS_FULL
        val porcentaje = if (nivel >= 0 && escala > 0) nivel * 100 / escala else -1
        return porcentaje to cargando
    }

    private fun ocultarBarras() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.hide(WindowInsetsCompat.Type.systemBars())
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    private fun abrir(intent: Intent): Boolean = try {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: Exception) {
        false
    }
}
