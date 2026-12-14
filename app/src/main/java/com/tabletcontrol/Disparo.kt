package com.tabletcontrol

import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.Personal
import java.time.LocalDateTime
import java.time.OffsetDateTime

/**
 * Versión developer: GitHub casi nunca ejecuta el análisis de finanzas_app cada 15 min como pide su
 * horario (lo retrasa horas), así que la tablet lo lanza ella misma cada 30 min de 7 a 23 h
 * (cada 2 h el fin de semana), solo si el último resumen tiene más de 25 min.
 */
object Disparo {
    @Volatile var ultimo: Long = 0L
    @Volatile var resultado: String = ""

    fun quizas(cfg: ConfigPanel) {
        val token = Personal.tokenGithub
        if (token.isBlank()) { resultado = "Falta GITHUB_TOKEN en datos_personales.properties"; return }
        val ahora = LocalDateTime.now()
        val finde = ahora.dayOfWeek.value >= 6
        if (ahora.hour !in 7..22) return
        val cada = if (finde) 120 else 30
        val ms = System.currentTimeMillis()
        if (ms - ultimo < cada * 60_000L) return
        val generado = Panel.actual.datos.mercados.valor?.finanzas?.generado
        val edadMin = runCatching { (ms - OffsetDateTime.parse(generado).toInstant().toEpochMilli()) / 60_000L }.getOrNull()
        if (edadMin != null && edadMin < 25) return
        ultimo = ms
        val err = Personal.lanzarAnalisis(Personal.repo(cfg), token)
        resultado = if (err == null) "Análisis lanzado a las " + String.format("%02d:%02d", ahora.hour, ahora.minute) else err
    }
}
