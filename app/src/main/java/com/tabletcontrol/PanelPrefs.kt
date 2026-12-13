package com.tabletcontrol

import android.content.Context
import java.util.Calendar

/**
 * Ajustes del panel guardados en la tablet.
 * En la fase 2 estos valores llegarán desde el móvil (Firebase); de momento hay valores por defecto.
 */
class PanelPrefs(context: Context) {

    private val p = context.getSharedPreferences("panel", Context.MODE_PRIVATE)

    /** Minuto del día (0-1439) al que se despierta el panel para ese día de la semana (Calendar.MONDAY...). */
    fun minutoDespertar(diaSemana: Int): Int {
        val finDeSemana = diaSemana == Calendar.SATURDAY || diaSemana == Calendar.SUNDAY
        val porDefecto = if (finDeSemana) 11 * 60 else 6 * 60
        return p.getInt("hora_$diaSemana", porDefecto)
    }

    fun guardarMinutoDespertar(diaSemana: Int, minuto: Int) {
        p.edit().putInt("hora_$diaSemana", minuto).apply()
    }

    /** Cuántos minutos se queda encendida la pantalla tras despertar. */
    var minutosDespierto: Int
        get() = p.getInt("despierto_min", 60)
        set(v) { p.edit().putInt("despierto_min", v).apply() }

    /** Hasta cuándo debe mantenerse encendida la pantalla (milisegundos). */
    var despiertoHasta: Long
        get() = p.getLong("despierto_hasta", 0L)
        set(v) { p.edit().putLong("despierto_hasta", v).apply() }

    /** Próximo despertar programado (para mostrarlo en el panel). */
    var siguienteProgramado: Long
        get() = p.getLong("siguiente", 0L)
        set(v) { p.edit().putLong("siguiente", v).apply() }

    /** Calcula el próximo despertar a partir de "ahora", según la hora de cada día. */
    fun siguienteDespertar(ahora: Long): Long {
        val cal = Calendar.getInstance()
        for (i in 0..7) {
            cal.timeInMillis = ahora
            cal.add(Calendar.DAY_OF_YEAR, i)
            val minuto = minutoDespertar(cal.get(Calendar.DAY_OF_WEEK))
            cal.set(Calendar.HOUR_OF_DAY, minuto / 60)
            cal.set(Calendar.MINUTE, minuto % 60)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            if (cal.timeInMillis > ahora + 5_000L) return cal.timeInMillis
        }
        return ahora + 24L * 60 * 60 * 1000
    }
}
