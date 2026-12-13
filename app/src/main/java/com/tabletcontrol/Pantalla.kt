package com.tabletcontrol

import android.content.Context
import android.content.Intent
import android.os.PowerManager

/** Encender la pantalla y traer el panel al frente (Android 7: sin restricciones de segundo plano). */
object Pantalla {

    /** Mantiene la pantalla encendida al menos [minutos] minutos a partir de ahora. */
    fun despertar(context: Context, minutos: Int) {
        val hasta = System.currentTimeMillis() + minutos * 60_000L
        val actual = Panel.actual.despiertoHasta
        if (hasta > actual) {
            Panel.cambiar { it.copy(despiertoHasta = hasta) }
            Almacen(context).despiertoHasta = hasta
        }
        encender(context)
    }

    /** Enciende la pantalla un momento y abre el panel (no cambia cuánto rato sigue encendida). */
    fun encender(context: Context) {
        val pm = context.getSystemService(PowerManager::class.java)
        if (pm != null) {
            @Suppress("DEPRECATION")
            val wl = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP or PowerManager.ON_AFTER_RELEASE,
                "tabletcontrol:pantalla"
            )
            wl.acquire(10_000L)
        }
        runCatching {
            context.startActivity(
                Intent(context, MainActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                )
            )
        }
    }

    /** Deja que la pantalla se apague sola (según el tiempo de espera de Android). */
    fun dejarApagar(context: Context) {
        Panel.cambiar { it.copy(despiertoHasta = 0L) }
        Almacen(context).despiertoHasta = 0L
    }

    /** Mantener la CPU despierta un rato para terminar un trabajo con la pantalla apagada. */
    fun cpu(context: Context, ms: Long, etiqueta: String = "tabletcontrol:trabajo"): PowerManager.WakeLock? {
        val pm = context.getSystemService(PowerManager::class.java) ?: return null
        return pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, etiqueta).apply { acquire(ms) }
    }
}
