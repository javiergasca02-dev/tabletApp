package com.tabletcontrol

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Handler
import android.os.Looper

/**
 * Sonido de la alarma: el tono de alarma de Android, en bucle, subiendo el volumen poco a poco.
 * Sube el volumen de "alarma" del sistema mientras suena (y lo deja como estaba al apagar),
 * porque la tablet no se toca y podría tener el volumen bajado.
 */
object Sonido {
    private var mp: MediaPlayer? = null
    private val h = Handler(Looper.getMainLooper())
    private var volumenOriginal = -1
    private var onAutoApagado: (() -> Unit)? = null

    val sonando: Boolean get() = mp != null

    fun empezar(context: Context, rampaSeg: Int, maxMinutos: Int = 10, alAutoApagar: () -> Unit) {
        parar(context)
        onAutoApagado = alAutoApagar
        val am = context.getSystemService(AudioManager::class.java)
        if (am != null) {
            volumenOriginal = am.getStreamVolume(AudioManager.STREAM_ALARM)
            val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            am.setStreamVolume(AudioManager.STREAM_ALARM, (max * 0.85).toInt().coerceAtLeast(1), 0)
        }
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val p = MediaPlayer()
        try {
            p.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            p.setDataSource(context, uri)
            p.isLooping = true
            p.setVolume(0.05f, 0.05f)
            p.prepare()
            p.start()
        } catch (e: Exception) {
            runCatching { p.release() }
            // Último recurso: el tono de alarma con Ringtone
            runCatching { RingtoneManager.getRingtone(context, uri)?.play() }
            return
        }
        mp = p
        // Rampa de volumen
        val pasos = 20
        val cada = (rampaSeg.coerceAtLeast(1) * 1000L) / pasos
        for (i in 1..pasos) {
            h.postDelayed({
                val v = 0.05f + 0.95f * i / pasos
                runCatching { mp?.setVolume(v, v) }
            }, cada * i)
        }
        // Si nadie la apaga, se calla sola (el móvil hará sonar el respaldo)
        h.postDelayed({
            val cb = onAutoApagado
            parar(context)
            cb?.invoke()
        }, maxMinutos * 60_000L)
    }

    fun parar(context: Context) {
        h.removeCallbacksAndMessages(null)
        onAutoApagado = null
        mp?.let { runCatching { it.stop() }; runCatching { it.release() } }
        mp = null
        if (volumenOriginal >= 0) {
            runCatching {
                context.getSystemService(AudioManager::class.java)
                    ?.setStreamVolume(AudioManager.STREAM_ALARM, volumenOriginal, 0)
            }
            volumenOriginal = -1
        }
    }
}
