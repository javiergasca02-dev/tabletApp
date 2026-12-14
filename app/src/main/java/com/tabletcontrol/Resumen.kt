package com.tabletcontrol

import android.content.Context
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import com.tabletcontrol.datos.planRopa
import com.tabletcontrol.datos.textoTiempo
import java.time.LocalDateTime
import java.util.Locale

/** El resumen del día en frases (para la voz de la v2 y para la página web). */
object Resumen {

    fun frases(e: PanelEstado = Panel.actual, ahora: LocalDateTime = LocalDateTime.now()): List<String> {
        val out = mutableListOf<String>()
        val cfg = e.config
        val saludo = when (ahora.hour) { in 5..12 -> "Buenos días"; in 13..20 -> "Buenas tardes"; else -> "Buenas noches" }
        out += if (cfg.nombre.isNotBlank()) "$saludo, ${cfg.nombre}." else "$saludo."
        out += "Son las ${horaHablada(ahora.hour, ahora.minute)}."

        val t = e.datos.tiempo.valor
        if (t != null) {
            t.casa.ahora(ahora)?.let { h ->
                out += "Fuera hay ${Math.round(h.temp)} grados, ${textoTiempo(h.codigo).lowercase(Locale.forLanguageTag("es"))}."
            }
            planRopa(cfg, t, ahora)?.let { p ->
                val tr = p.tramos.firstOrNull()
                if (tr != null) {
                    out += "En ${tr.nombre}, la sensación irá de ${Math.round(p.minSens)} a ${Math.round(p.maxSens)} grados."
                }
                out += "Ponte: ${p.resumen.lowercase(Locale.forLanguageTag("es"))}."
                p.notas.firstOrNull()?.let { out += it.replace(Regex("[^\\p{L}\\p{N}\\s,.:%°-]"), "").trim() + "." }
            }
        }
        e.datos.rutas.valor?.values?.firstOrNull { val s = it.salida; s != null && s.toLocalDate() == ahora.toLocalDate() && s.isAfter(ahora) }?.salida?.let { s ->
            out += "Para llegar a tiempo, sal a las ${horaHablada(s.hour, s.minute)}."
        }
        val inc = e.datos.trafico.valor.orEmpty().filter { it.prioridad <= 2 }
        val tp = e.datos.consorcio.valor.orEmpty()
        val retrasos = e.datos.cercanias.valor.orEmpty().filter { it.medianaMin >= 3 }
        when {
            inc.isNotEmpty() -> out += "Atención: ${inc.first().tipo.lowercase()} en la ${inc.first().carretera}."
            tp.isNotEmpty() -> out += "Hay avisos en ${tp.first().linea}."
            retrasos.isNotEmpty() -> out += "La ${retrasos.first().linea} va con unos ${retrasos.first().medianaMin} minutos de retraso."
            e.datos.trafico.valor != null || e.datos.consorcio.valor != null -> out += "No hay incidencias en tu trayecto."
        }
        e.datos.agenda.valor?.let { a ->
            val hoy = a.hoy.filter { !it.todoElDia && it.inicio.isAfter(ahora) }
            if (hoy.isNotEmpty()) {
                val prim = hoy.first()
                out += "Primera cita: ${prim.titulo}, a las ${horaHablada(prim.inicio.hour, prim.inicio.minute)}."
            }
            a.diasHastaExamen()?.let { d ->
                val ex = a.proximoExamen!!.titulo
                out += when (d) { 0L -> "Hoy tienes $ex. ¡Mucho ánimo!"; 1L -> "Mañana tienes $ex."; in 2L..14L -> "Quedan $d días para $ex."; else -> "" }
            }
        }
        if (e.llamadasPerdidas.isNotEmpty()) {
            val n = e.llamadasPerdidas.size
            out += if (n == 1) "Tienes una llamada perdida de ${e.llamadasPerdidas.first().nombre}." else "Tienes $n llamadas perdidas."
        }
        return out.filter { it.isNotBlank() }
    }

    fun horaHablada(h: Int, m: Int): String = when (m) {
        0 -> "$h en punto"
        15 -> "$h y cuarto"
        30 -> "$h y media"
        else -> "$h y $m"
    }
}

/** Voz (v2): lee el resumen después de apagar la alarma. */
object Voz {
    private var tts: TextToSpeech? = null

    fun buenosDias(context: Context) = decir(context.applicationContext, Resumen.frases().joinToString(" "))

    fun decir(context: Context, texto: String) {
        val anterior = tts
        if (anterior != null) { hablar(anterior, texto); return }
        // Mejor el motor de Google (voces naturales) que el de Samsung, que suena robótico
        val google = "com.google.android.tts"
        val hayGoogle = runCatching { context.packageManager.getPackageInfo(google, 0) }.isSuccess
        var nuevo: TextToSpeech? = null
        val listo = TextToSpeech.OnInitListener { st ->
            val t = nuevo ?: return@OnInitListener
            if (st == TextToSpeech.SUCCESS) {
                val es = Locale.forLanguageTag("es-ES")
                t.language = es
                // La voz española de más calidad que no necesite internet
                runCatching {
                    t.voices?.filter { it.locale.language == "es" && (it.locale.country == "ES" || it.locale.country.isEmpty()) && !it.isNetworkConnectionRequired }
                        ?.filter { v -> TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in v.features }
                        ?.maxByOrNull { it.quality }
                        ?.let { t.voice = it }
                }
                // Más despacio y algo más grave: más tranquila para recién levantado
                t.setSpeechRate(0.88f)
                t.setPitch(0.92f)
                tts = t
                // Margen para que no se solape con el final de la alarma
                Handler(Looper.getMainLooper()).postDelayed({ hablar(t, texto) }, 1500)
            }
        }
        nuevo = if (hayGoogle) TextToSpeech(context, listo, google) else TextToSpeech(context, listo)
    }

    private fun hablar(t: TextToSpeech, texto: String) {
        // Por el volumen multimedia y a media voz (no por el de la alarma, que está al máximo)
        val p = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 0.5f)
        }
        t.speak(texto, TextToSpeech.QUEUE_FLUSH, p, "resumen")
    }

    fun callar() { tts?.stop() }
}

/** Amanecer simulado (v2): la pantalla se enciende y va subiendo de brillo antes de la alarma. */
object Amanecer {
    private val h = Handler(Looper.getMainLooper())

    fun empezar(context: Context, objetivo: Long) {
        val ahora = System.currentTimeMillis()
        if (objetivo <= ahora) return
        val total = (objetivo - ahora).toFloat()
        Pantalla.despertar(context, ((objetivo - ahora) / 60_000L).toInt() + 2)
        h.removeCallbacksAndMessages(null)
        fun paso() {
            val n = System.currentTimeMillis()
            val f = (1f - (objetivo - n) / total).coerceIn(0f, 1f)
            if (n >= objetivo || Panel.actual.alarma.sonando) {
                Panel.cambiar { it.copy(amanecer = -1f) }
                return
            }
            Panel.cambiar { it.copy(amanecer = f) }
            h.postDelayed({ paso() }, 10_000L)
        }
        paso()
    }
}
