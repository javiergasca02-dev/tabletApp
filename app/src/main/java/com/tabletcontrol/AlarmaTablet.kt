package com.tabletcontrol

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.tabletcontrol.comun.Alarmas

/**
 * Alarmas de la tablet:
 *  SONAR      la alarma con sonido (setAlarmClock: exacta aunque la tablet duerma)
 *  DESPERTAR  encender el panel a la hora del día (aunque no suene)
 *  PREPARAR   15 min antes: actualizar el tiempo, el tráfico, etc. para que esté todo listo
 *  AMANECER   (v2) encender la pantalla poco a poco antes de la alarma
 */
object AlarmaTablet {
    const val ACCION = "com.tabletcontrol.ALARMA"
    const val EXTRA_TIPO = "tipo"
    const val EXTRA_INSTANCIA = "instancia"

    private const val RC_SONAR = 200
    private const val RC_DESPERTAR = 201
    private const val RC_PREPARAR = 202
    private const val RC_AMANECER = 203
    private const val RC_POSPUESTA = 204
    private const val RC_NOCHE = 205

    fun reprogramar(context: Context) {
        val alm = Almacen(context)
        val cfg = Panel.actual.config
        val ahora = System.currentTimeMillis()
        val proxAlarma = Alarmas.proximaAlarma(cfg, ahora)
        val proxDespertar = Alarmas.proximoDespertar(cfg, ahora)

        if (proxAlarma != null) programar(context, RC_SONAR, proxAlarma, "SONAR", proxAlarma, exacta = true)
        else cancelar(context, RC_SONAR)

        if (alm.pospuestaA > ahora) programar(context, RC_POSPUESTA, alm.pospuestaA, "SONAR", alm.pospuestaInstancia, exacta = true)
        else cancelar(context, RC_POSPUESTA)

        programar(context, RC_DESPERTAR, proxDespertar, "DESPERTAR", 0L, exacta = true)
        val prep = proxDespertar - 15 * 60_000L
        if (prep > ahora) programar(context, RC_PREPARAR, prep, "PREPARAR", 0L, exacta = false) else cancelar(context, RC_PREPARAR)

        val amanecer = proxDespertar - cfg.amanecerMin * 60_000L
        if (BuildConfig.V2 && cfg.amanecerMin > 0 && amanecer > ahora) programar(context, RC_AMANECER, amanecer, "AMANECER", proxDespertar, exacta = false)
        else cancelar(context, RC_AMANECER)

        // Rato de "antes de dormir": la pantalla se enciende (tenue) con el resumen para mañana
        if (cfg.pantallaNoche) programar(context, RC_NOCHE, proximoMinuto(ahora, cfg.nocheDesdeMin), "NOCHE", 0L, exacta = false)
        else cancelar(context, RC_NOCHE)

        Panel.cambiar { it.copy(alarma = it.alarma.copy(proxima = proxAlarma ?: 0L), proximoDespertar = proxDespertar) }
        alm.alarma = Panel.actual.alarma
    }

    /** Próxima vez (ms) que el reloj marca ese minuto del día. */
    fun proximoMinuto(desde: Long, minuto: Int): Long {
        val c = java.util.Calendar.getInstance().apply {
            timeInMillis = desde
            set(java.util.Calendar.HOUR_OF_DAY, minuto / 60); set(java.util.Calendar.MINUTE, minuto % 60)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }
        if (c.timeInMillis <= desde) c.add(java.util.Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    /** Minutos desde ahora hasta la hora de dormir. */
    fun minutosHastaDormir(cfg: com.tabletcontrol.comun.ConfigPanel): Int =
        ((proximoMinuto(System.currentTimeMillis(), cfg.horaDormirMin) - System.currentTimeMillis()) / 60_000L).toInt().coerceIn(1, 6 * 60)

    private fun pi(context: Context, codigo: Int, tipo: String, instancia: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context, codigo,
            Intent(context, ReceptorAlarma::class.java).setAction(ACCION)
                .putExtra(EXTRA_TIPO, tipo).putExtra(EXTRA_INSTANCIA, instancia),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun programar(context: Context, codigo: Int, cuando: Long, tipo: String, instancia: Long, exacta: Boolean) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val p = pi(context, codigo, tipo, instancia)
        if (exacta) {
            val mostrar = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
            )
            am.setAlarmClock(AlarmManager.AlarmClockInfo(cuando, mostrar), p)
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cuando, p)
        }
    }

    private fun cancelar(context: Context, codigo: Int) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        am.cancel(pi(context, codigo, "", 0L))
    }

    // ---------- Acciones (las ejecuta el servicio) ----------

    fun sonar(context: Context, instancia: Long) {
        if (Sonido.sonando) return
        val cfg = Panel.actual.config
        Almacen(context).pospuestaA = 0L
        Panel.cambiar { it.copy(alarma = it.alarma.copy(sonando = true, instancia = instancia), amanecer = -1f) }
        Almacen(context).alarma = Panel.actual.alarma
        Pantalla.despertar(context, cfg.minutosDespierto)
        Sonido.empezar(context, cfg.rampaSeg) {
            // Nadie la apagó en 10 minutos: queda como "no atendida" (el respaldo del móvil sonará)
            Panel.cambiar { it.copy(alarma = it.alarma.copy(sonando = false)) }
            Almacen(context).alarma = Panel.actual.alarma
        }
        reprogramar(context)
    }

    fun apagar(context: Context) {
        val estaba = Panel.actual.alarma.sonando || Sonido.sonando
        Sonido.parar(context)
        val inst = Panel.actual.alarma.instancia
        Almacen(context).pospuestaA = 0L
        Panel.cambiar {
            it.copy(alarma = it.alarma.copy(sonando = false, atendida = System.currentTimeMillis(), atendidaInstancia = inst))
        }
        Almacen(context).alarma = Panel.actual.alarma
        reprogramar(context)
        if (estaba && BuildConfig.V2 && Panel.actual.config.vozResumen) Voz.buenosDias(context)
    }

    fun posponer(context: Context) {
        Sonido.parar(context)
        val cfg = Panel.actual.config
        val inst = Panel.actual.alarma.instancia
        val alm = Almacen(context)
        alm.pospuestaA = System.currentTimeMillis() + cfg.posponerMin * 60_000L
        alm.pospuestaInstancia = inst
        Panel.cambiar {
            it.copy(alarma = it.alarma.copy(sonando = false, atendida = System.currentTimeMillis(), atendidaInstancia = inst))
        }
        alm.alarma = Panel.actual.alarma
        reprogramar(context)
    }
}

/** Recibe las alarmas programadas y se las pasa al servicio. */
class ReceptorAlarma : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AlarmaTablet.ACCION) return
        val tipo = intent.getStringExtra(AlarmaTablet.EXTRA_TIPO) ?: return
        // Que la CPU no se duerma mientras arranca el servicio
        Pantalla.cpu(context, 20_000L, "tabletcontrol:alarma")
        PanelServicio.iniciar(context, tipo, intent.getLongExtra(AlarmaTablet.EXTRA_INSTANCIA, 0L))
    }
}

/** Al encender la tablet, actualizar la app o cambiar la hora: arrancar el servicio y reprogramar. */
class ReceptorArranque : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        PanelServicio.iniciar(context, "REPROGRAMAR", 0L)
    }
}
