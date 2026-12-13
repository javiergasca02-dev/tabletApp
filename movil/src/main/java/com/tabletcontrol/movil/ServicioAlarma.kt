package com.tabletcontrol.movil

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import org.json.JSONObject

/**
 * La alarma del móvil: servicio en primer plano con notificación a pantalla completa,
 * sonido de alarma con volumen creciente y vibración. Se calla sola a los 10 minutos.
 */
class ServicioAlarma : Service() {

    companion object {
        private const val CANAL = "alarma_respaldo"
        private const val ID = 7

        fun sonar(context: Context, instancia: Long) {
            val i = Intent(context, ServicioAlarma::class.java).setAction("SONAR").putExtra("t", instancia)
            try {
                context.startForegroundService(i)
            } catch (e: Exception) {
                // Android no dejó arrancar el servicio: plan B, notificación de alarma con sonido propio
                avisoDeEmergencia(context)
            }
        }

        private const val CANAL_B = "alarma_plan_b"

        private fun avisoDeEmergencia(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val sonido = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            nm.createNotificationChannel(NotificationChannel(CANAL_B, "Alarma (plan B)", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(sonido, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
                enableVibration(true)
                setBypassDnd(true)
            })
            val pantalla = PendingIntent.getActivity(
                context, 4, Intent(context, AlarmaActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val n = NotificationCompat.Builder(context, CANAL_B)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("⏰ Alarma")
                .setContentText("Despierta: la alarma de la tablet no se apagó")
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setFullScreenIntent(pantalla, true)
                .setAutoCancel(true)
                .build()
            n.flags = n.flags or Notification.FLAG_INSISTENT   // el sonido se repite hasta tocarla
            nm.notify(8, n)
        }

        fun accion(context: Context, accion: String) {
            context.startService(Intent(context, ServicioAlarma::class.java).setAction(accion))
        }

        @Volatile var sonando = false
            private set
    }

    private var mp: MediaPlayer? = null
    private val h = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            "SONAR" -> empezar()
            "APAGAR" -> { parar(); avisarTabletas(); stopSelf() }
            "POSPONER" -> {
                parar()
                Respaldo.posponer(this, AlmacenMovil(this).config.posponerMin)
                stopSelf()
            }
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun empezar() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CANAL, "Alarma de respaldo", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null)
            setBypassDnd(true)
        })
        val pantalla = PendingIntent.getActivity(
            this, 1, Intent(this, AlarmaActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        fun accionPi(a: String, rc: Int) = PendingIntent.getService(
            this, rc, Intent(this, ServicioAlarma::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE
        )
        val n: Notification = NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("⏰ Alarma")
            .setContentText("No se apagó la alarma de la tablet")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setFullScreenIntent(pantalla, true)
            .setContentIntent(pantalla)
            .setOngoing(true)
            .addAction(0, "Posponer", accionPi("POSPONER", 2))
            .addAction(0, "Apagar", accionPi("APAGAR", 3))
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(ID, n)
        }
        if (sonando) return
        sonando = true
        sonido()
        vibrar()
        runCatching { startActivity(Intent(this, AlarmaActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        h.postDelayed({ parar(); stopSelf() }, 10 * 60_000L)
    }

    private fun sonido() {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val p = MediaPlayer()
        runCatching {
            p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            p.setDataSource(this, uri)
            p.isLooping = true
            p.setVolume(0.1f, 0.1f)
            p.prepare()
            p.start()
            mp = p
            val rampa = AlmacenMovil(this).config.rampaSeg.coerceAtLeast(1) * 1000L
            for (i in 1..15) h.postDelayed({ val v = 0.1f + 0.9f * i / 15; runCatching { mp?.setVolume(v, v) } }, rampa * i / 15)
        }.onFailure { runCatching { p.release() } }
    }

    private fun vibrar() {
        val v = getSystemService(Vibrator::class.java) ?: return
        runCatching { v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 600), 0)) }
    }

    private fun parar() {
        sonando = false
        h.removeCallbacksAndMessages(null)
        mp?.let { runCatching { it.stop() }; runCatching { it.release() } }
        mp = null
        getSystemService(Vibrator::class.java)?.cancel()
        getSystemService(NotificationManager::class.java)?.cancel(8)
        AlarmaActivity.cerrar?.invoke()
    }

    /** Si la tablet sigue sonando, que se calle también. */
    private fun avisarTabletas() {
        Thread { runCatching { Conexion.enviar(this, "/alarma/apagar", JSONObject()) } }.start()
    }

    override fun onDestroy() {
        parar()
        super.onDestroy()
    }
}
