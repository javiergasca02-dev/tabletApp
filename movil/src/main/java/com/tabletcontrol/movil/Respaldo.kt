package com.tabletcontrol.movil

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.tabletcontrol.comun.Alarmas
import com.tabletcontrol.comun.EstadoMovil
import org.json.JSONObject

/**
 * Alarma de respaldo del móvil. Para cada alarma de la tablet (hora T):
 *  - A la hora T: si la tablet NO responde (estás fuera de casa, sin wifi, tablet apagada...)
 *    el móvil suena enseguida: el móvil pasa a ser tu despertador.
 *  - A T + respaldo (5 min): si la tablet responde pero nadie ha apagado ni pospuesto su alarma,
 *    suena el móvil. Si la apagaste en la tablet, no suena.
 *  - Un par de minutos antes de T (v2): envía a la tablet el resumen de la noche y la batería.
 */
object Respaldo {
    const val ACCION = "com.tabletcontrol.movil.RESPALDO"
    private const val RC_COMPROBAR = 300
    private const val RC_RESPALDO = 301
    private const val RC_NOCHE = 302
    private const val RC_POSPUESTA = 303

    fun programar(context: Context) {
        val cfg = AlmacenMovil(context).config
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val r = cfg.respaldoMin * 60_000L
        val ahora = System.currentTimeMillis()
        // Puede que la alarma ya haya pasado hace menos de "respaldo" minutos: su respaldo aún está pendiente
        val t = Alarmas.proximaAlarma(cfg, ahora - r - 1_000L)
        if (t == null || !cfg.respaldoActivo) {
            listOf(RC_COMPROBAR, RC_RESPALDO, RC_NOCHE).forEach { am.cancel(pi(context, it, "", 0L)) }
            return
        }
        val mostrar = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        if (t > ahora) am.setAlarmClock(AlarmManager.AlarmClockInfo(t, mostrar), pi(context, RC_COMPROBAR, "COMPROBAR", t))
        am.setAlarmClock(AlarmManager.AlarmClockInfo(t + r, mostrar), pi(context, RC_RESPALDO, "RESPALDO", t))
        val noche = t - 2 * 60_000L
        if (noche > ahora) exacta(am, noche, pi(context, RC_NOCHE, "NOCHE", t))
    }

    /** Posponer desde el móvil. */
    fun posponer(context: Context, minutos: Int) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val t = System.currentTimeMillis() + minutos * 60_000L
        val mostrar = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        am.setAlarmClock(AlarmManager.AlarmClockInfo(t, mostrar), pi(context, RC_POSPUESTA, "SONAR", t))
    }

    /** Prueba: el respaldo suena dentro de [segundos] (si la tablet no tiene una alarma atendida). */
    fun probar(context: Context, segundos: Int = 10) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val t = System.currentTimeMillis() + segundos * 1000L
        exacta(am, t, pi(context, RC_POSPUESTA, "SONAR", t))
    }

    private fun exacta(am: AlarmManager, t: Long, p: PendingIntent) {
        if (android.os.Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, p)
        else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, p)
    }

    private fun pi(context: Context, codigo: Int, tipo: String, instancia: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context, codigo,
            Intent(context, ReceptorRespaldo::class.java).setAction(ACCION).putExtra("tipo", tipo).putExtra("t", instancia),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}

class ReceptorRespaldo : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Respaldo.ACCION) return
        val tipo = intent.getStringExtra("tipo") ?: return
        val t = intent.getLongExtra("t", 0L)
        val res = goAsync()
        Thread {
            try {
                val alm = AlmacenMovil(context)
                when (tipo) {
                    "SONAR" -> ServicioAlarma.sonar(context, t)
                    "COMPROBAR" -> {
                        // ¿Está la tablet? Si no responde, el móvil es el despertador
                        if (Conexion.estadosAlarma(context).isEmpty() && alm.sonadaPara != t) {
                            alm.sonadaPara = t
                            ServicioAlarma.sonar(context, t)
                        }
                    }
                    "RESPALDO" -> {
                        if (alm.sonadaPara != t) {
                            val estados = Conexion.estadosAlarma(context)
                            val atendida = estados.any { it.atendidaPara(t) }
                            if (!atendida) {
                                alm.sonadaPara = t
                                ServicioAlarma.sonar(context, t)
                            }
                        }
                        Respaldo.programar(context)
                    }
                    "NOCHE" -> Noche.enviar(context)
                }
            } finally {
                res.finish()
            }
        }.start()
    }
}

/** Reprogramar al reiniciar el móvil o actualizar la app. */
class ReceptorArranqueMovil : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Respaldo.programar(context)
        Noche.programarBateria(context)
    }
}

/** v2: batería del móvil y lo que pasó por la noche. */
object Noche {
    fun estadoMovil(context: Context): EstadoMovil {
        val i = context.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val nivel = i?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val escala = i?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100) ?: 100
        val st = i?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) ?: -1
        val cargando = st == android.os.BatteryManager.BATTERY_STATUS_CHARGING || st == android.os.BatteryManager.BATTERY_STATUS_FULL
        return EstadoMovil(if (nivel >= 0 && escala > 0) nivel * 100 / escala else -1, cargando, System.currentTimeMillis())
    }

    /** Envía resumen de la noche + batería a las tablets (bloqueante). */
    fun enviar(context: Context) {
        val alm = AlmacenMovil(context)
        if (alm.enviarBateria) Conexion.enviar(context, "/movil", estadoMovil(context).toJson(), buscarSiNo = true)
        if (alm.resumenNoche) {
            val n = alm.nocheJson()
            if (n.length() > 0) {
                Conexion.enviar(context, "/noche", n)
                alm.guardarNoche(JSONObject())
            }
        }
    }

    /** Cada media hora (inexacto, gasta poco) se manda la batería, solo de noche. */
    fun programarBateria(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val p = PendingIntent.getBroadcast(
            context, 310, Intent(context, ReceptorBateria::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(p)
        if (AlmacenMovil(context).enviarBateria) {
            am.setInexactRepeating(AlarmManager.RTC, System.currentTimeMillis() + 60_000L, AlarmManager.INTERVAL_HALF_HOUR, p)
        }
    }
}

class ReceptorBateria : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        if (h in 8..20) return
        val res = goAsync()
        Thread {
            try { Conexion.enviar(context, "/movil", Noche.estadoMovil(context).toJson()) } finally { res.finish() }
        }.start()
    }
}
