package com.tabletcontrol

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.PowerManager

/**
 * Programa el encendido diario de la pantalla y la enciende cuando toca.
 * Fase 1: hora fija por día de la semana. Fase 2: la hora vendrá del móvil y aquí sonará la alarma.
 */
object Despertador {

    const val ACCION_DESPERTAR = "com.tabletcontrol.DESPERTAR"
    const val EXTRA_PRUEBA = "prueba"

    private const val RC_DIARIO = 100
    private const val RC_PRUEBA = 101

    /** Programa el siguiente despertar diario (se llama al abrir, al despertar y al reiniciar). */
    fun programarSiguiente(context: Context) {
        val prefs = PanelPrefs(context)
        val siguiente = prefs.siguienteDespertar(System.currentTimeMillis())
        programar(context, siguiente, RC_DIARIO, prueba = false)
        prefs.siguienteProgramado = siguiente
    }

    /** Prueba: enciende la pantalla dentro de [segundos] segundos. */
    fun programarPrueba(context: Context, segundos: Int = 60) {
        programar(context, System.currentTimeMillis() + segundos * 1000L, RC_PRUEBA, prueba = true)
    }

    private fun programar(context: Context, cuando: Long, codigo: Int, prueba: Boolean) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, DespertarReceiver::class.java)
            .setAction(ACCION_DESPERTAR)
            .putExtra(EXTRA_PRUEBA, prueba)
        val pi = PendingIntent.getBroadcast(
            context, codigo, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val mostrar = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        // setAlarmClock es exacto y funciona aunque la tablet esté en reposo profundo
        am.setAlarmClock(AlarmManager.AlarmClockInfo(cuando, mostrar), pi)
    }

    /** Enciende la pantalla, trae el panel al frente y lo mantiene encendido [minutos] minutos. */
    fun despertarPantalla(context: Context, minutos: Int) {
        PanelPrefs(context).despiertoHasta = System.currentTimeMillis() + minutos * 60_000L

        val pm = context.getSystemService(PowerManager::class.java)
        if (pm != null) {
            @Suppress("DEPRECATION")
            val wl = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                    PowerManager.ACQUIRE_CAUSES_WAKEUP or
                    PowerManager.ON_AFTER_RELEASE,
                "tabletcontrol:despertar"
            )
            // Solo unos segundos: después la mantiene encendida la propia pantalla del panel
            wl.acquire(15_000L)
        }

        val abrir = Intent(context, MainActivity::class.java)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
        context.startActivity(abrir)
    }
}
