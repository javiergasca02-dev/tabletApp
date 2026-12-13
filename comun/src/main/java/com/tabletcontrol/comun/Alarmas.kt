package com.tabletcontrol.comun

import java.util.Calendar

/**
 * Cálculo de alarmas compartido: la tablet y el móvil usan exactamente las mismas reglas,
 * así el respaldo del móvil sabe a qué alarma de la tablet corresponde.
 */
object Alarmas {

    /** Momento (ms) en que ese día toca encender el panel, a partir de "desde". */
    private fun momentoDelDia(desde: Long, diasDespues: Int, minuto: Int): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = desde
        c.add(Calendar.DAY_OF_YEAR, diasDespues)
        c.set(Calendar.HOUR_OF_DAY, minuto / 60)
        c.set(Calendar.MINUTE, minuto % 60)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    private fun diaSemana(ms: Long): Int = Calendar.getInstance().apply { timeInMillis = ms }.get(Calendar.DAY_OF_WEEK)

    /** Próximo encendido del panel (suene o no), estrictamente después de [desde]. */
    fun proximoDespertar(cfg: ConfigPanel, desde: Long): Long {
        var mejor = Long.MAX_VALUE
        for (i in 0..7) {
            val dia = diaSemana(momentoDelDia(desde, i, 0))
            val t = momentoDelDia(desde, i, cfg.alarmaDe(dia).minuto)
            if (t > desde) { mejor = t; break }
        }
        proximaAlarma(cfg, desde)?.let { if (it < mejor) mejor = it }
        return if (mejor == Long.MAX_VALUE) desde + 24L * 3600_000 else mejor
    }

    /** Próxima alarma que SUENA (o null si no hay ninguna activa), estrictamente después de [desde]. */
    fun proximaAlarma(cfg: ConfigPanel, desde: Long): Long? {
        var mejor: Long? = null
        for (i in 0..8) {
            val dia = diaSemana(momentoDelDia(desde, i, 0))
            val a = cfg.alarmaDe(dia)
            if (!a.suena) continue
            val t = momentoDelDia(desde, i, a.minuto)
            if (t > desde && t >= cfg.silencioHasta) { mejor = t; break }
        }
        val unica = cfg.alarmaUnica
        if (unica > desde && (mejor == null || unica < mejor)) mejor = unica
        return mejor
    }

    /** Minutos que quedan hasta [momento], en texto: "7 h 25 min". */
    fun faltaTexto(ahora: Long, momento: Long): String {
        val min = ((momento - ahora) / 60_000L).coerceAtLeast(0)
        val h = min / 60
        val m = min % 60
        return when {
            h == 0L -> "$m min"
            m == 0L -> "$h h"
            else -> "$h h $m min"
        }
    }
}
