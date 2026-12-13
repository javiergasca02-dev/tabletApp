package com.tabletcontrol.datos

import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.Http
import com.tabletcontrol.comun.Lugar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

// El tiempo con Open-Meteo (gratis, sin clave). Misma fuente que la app RopaTiempo.

data class HoraTiempo(
    val t: LocalDateTime,
    val temp: Double,
    val sensacion: Double,
    val lluvia: Int,
    val codigo: Int,
    val viento: Double
)

data class DiaTiempo(
    val fecha: LocalDate,
    val min: Double,
    val max: Double,
    val lluvia: Int,
    val codigo: Int,
    val amanecer: LocalDateTime?,
    val atardecer: LocalDateTime?,
    val uv: Double
)

data class PrevisionLugar(val nombre: String, val horas: List<HoraTiempo>, val dias: List<DiaTiempo>) {
    /** La hora en curso. */
    fun ahora(ahora: LocalDateTime = LocalDateTime.now()): HoraTiempo? =
        horas.lastOrNull { !it.t.isAfter(ahora) } ?: horas.firstOrNull()

    fun dia(fecha: LocalDate): DiaTiempo? = dias.firstOrNull { it.fecha == fecha }

    fun horasEntre(desde: LocalDateTime, hasta: LocalDateTime): List<HoraTiempo> =
        horas.filter { !it.t.isBefore(desde.withMinute(0)) && it.t.isBefore(hasta) }
}

data class InfoTiempo(val casa: PrevisionLugar, val destinos: Map<String, PrevisionLugar>)

private fun url(l: Lugar) = String.format(
    Locale.US,
    "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
        "&hourly=temperature_2m,apparent_temperature,precipitation_probability,weather_code,wind_speed_10m" +
        "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset,uv_index_max" +
        "&timezone=Europe%%2FMadrid&forecast_days=7",
    l.lat, l.lon
)

private fun parse(nombre: String, texto: String): PrevisionLugar {
    val o = JSONObject(texto)
    val h = o.getJSONObject("hourly")
    val t = h.getJSONArray("time")
    val temp = h.getJSONArray("temperature_2m")
    val sens = h.getJSONArray("apparent_temperature")
    val ll = h.getJSONArray("precipitation_probability")
    val cod = h.getJSONArray("weather_code")
    val vi = h.optJSONArray("wind_speed_10m")
    val horas = (0 until t.length()).map { i ->
        HoraTiempo(
            LocalDateTime.parse(t.getString(i)),
            temp.optDouble(i, 0.0), sens.optDouble(i, 0.0), ll.optInt(i, 0), cod.optInt(i, 0),
            vi?.optDouble(i, 0.0) ?: 0.0
        )
    }
    val d = o.getJSONObject("daily")
    val dt = d.getJSONArray("time")
    val dias = (0 until dt.length()).map { i ->
        DiaTiempo(
            LocalDate.parse(dt.getString(i)),
            d.getJSONArray("temperature_2m_min").optDouble(i, 0.0),
            d.getJSONArray("temperature_2m_max").optDouble(i, 0.0),
            d.getJSONArray("precipitation_probability_max").optInt(i, 0),
            d.getJSONArray("weather_code").optInt(i, 0),
            runCatching { LocalDateTime.parse(d.getJSONArray("sunrise").getString(i)) }.getOrNull(),
            runCatching { LocalDateTime.parse(d.getJSONArray("sunset").getString(i)) }.getOrNull(),
            d.optJSONArray("uv_index_max")?.optDouble(i, 0.0) ?: 0.0
        )
    }
    return PrevisionLugar(nombre, horas, dias)
}

suspend fun cargarTiempo(cfg: ConfigPanel): InfoTiempo = withContext(Dispatchers.IO) {
    val casa = parse(cfg.casa.nombre, Http.get(url(cfg.casa), 15_000))
    val destinos = cfg.destinos.associate { d ->
        // Si el destino está a menos de 3 km de casa, vale el mismo pronóstico
        d.id to if (distanciaKm(d.lat, d.lon, cfg.casa.lat, cfg.casa.lon) < 3.0) casa.copy(nombre = d.nombre)
        else runCatching { parse(d.nombre, Http.get(url(d.lugar), 15_000)) }.getOrElse { casa.copy(nombre = d.nombre) }
    }
    InfoTiempo(casa, destinos)
}

/** Icono según el código meteorológico estándar (OMM). */
fun emojiTiempo(codigo: Int, noche: Boolean = false): String = when (codigo) {
    0 -> if (noche) "🌙" else "☀️"
    1 -> if (noche) "🌙" else "🌤️"
    2 -> "⛅"
    3 -> "☁️"
    45, 48 -> "🌫️"
    51, 53, 55, 56, 57 -> "🌦️"
    61, 63, 65, 66, 67 -> "🌧️"
    71, 73, 75, 77, 85, 86 -> "🌨️"
    80, 81, 82 -> "🌦️"
    95, 96, 99 -> "⛈️"
    else -> "🌡️"
}

fun textoTiempo(codigo: Int): String = when (codigo) {
    0 -> "Despejado"
    1 -> "Casi despejado"
    2 -> "Nubes y claros"
    3 -> "Nublado"
    45, 48 -> "Niebla"
    51, 53, 55 -> "Llovizna"
    56, 57 -> "Llovizna helada"
    61 -> "Lluvia débil"
    63 -> "Lluvia"
    65 -> "Lluvia fuerte"
    66, 67 -> "Lluvia helada"
    71, 73, 75, 77 -> "Nieve"
    80, 81 -> "Chubascos"
    82 -> "Chubascos fuertes"
    85, 86 -> "Chubascos de nieve"
    95 -> "Tormenta"
    96, 99 -> "Tormenta con granizo"
    else -> ""
}

/** ¿Es de noche a esa hora según el amanecer y el atardecer del día? */
fun esDeNoche(p: PrevisionLugar, t: LocalDateTime): Boolean {
    val d = p.dia(t.toLocalDate()) ?: return t.hour < 8 || t.hour >= 19
    val am = d.amanecer ?: return t.hour < 8
    val at = d.atardecer ?: return t.hour >= 19
    return t.isBefore(am) || t.isAfter(at)
}

fun grados(x: Double): String = "${Math.round(x)}°"
