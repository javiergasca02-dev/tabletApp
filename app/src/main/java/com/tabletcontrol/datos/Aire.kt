package com.tabletcontrol.datos

import com.tabletcontrol.comun.Http
import com.tabletcontrol.comun.Lugar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

// Calidad del aire y polen con Open-Meteo (modelo europeo CAMS), gratis y sin clave.
// El protocolo de NO2 de Madrid no tiene API pública: se avisa cuando la previsión de NO2
// supera los niveles del protocolo (preaviso 180 µg/m³, aviso 200, alerta 400).

data class Polen(val nombre: String, val maximo: Double) {
    val nivel: String get() = when {
        maximo < 1 -> "nada"
        maximo < 15 -> "bajo"
        maximo < 50 -> "moderado"
        maximo < 150 -> "alto"
        else -> "muy alto"
    }
}

data class InfoAire(
    val ica: Int,
    val icaMaxHoy: Int,
    val no2: Double,
    val no2MaxHoy: Double,
    val pm25: Double,
    val ozono: Double,
    val polenes: List<Polen>
) {
    val calidad: String get() = calidadTexto(icaMaxHoy)

    val avisoNo2: String? get() = when {
        no2MaxHoy >= 400 -> "⚠️ NO₂ en nivel de ALERTA: restricciones de tráfico muy probables"
        no2MaxHoy >= 200 -> "⚠️ NO₂ en nivel de aviso: puede activarse el protocolo de tráfico"
        no2MaxHoy >= 180 -> "⚠️ NO₂ cerca del preaviso del protocolo de contaminación"
        else -> null
    }

    /** Polen relevante (moderado o más), de mayor a menor. */
    val polenAlto: List<Polen> get() = polenes.filter { it.maximo >= 15 }.sortedByDescending { it.maximo }
}

fun calidadTexto(ica: Int): String = when {
    ica <= 20 -> "Buena"
    ica <= 40 -> "Razonable"
    ica <= 60 -> "Regular"
    ica <= 80 -> "Mala"
    ica <= 100 -> "Muy mala"
    else -> "Pésima"
}

/** Color del nivel de calidad del aire (ARGB). */
fun colorCalidad(ica: Int): Long = when {
    ica <= 40 -> 0xFF66BB6A
    ica <= 60 -> 0xFFFFEE58
    ica <= 80 -> 0xFFFFA726
    else -> 0xFFEF5350
}

private val POLENES = listOf(
    "grass_pollen" to "Gramíneas",
    "olive_pollen" to "Olivo",
    "birch_pollen" to "Abedul",
    "alder_pollen" to "Aliso",
    "mugwort_pollen" to "Artemisa",
    "ragweed_pollen" to "Ambrosía"
)

suspend fun cargarAire(l: Lugar): InfoAire = withContext(Dispatchers.IO) {
    val url = String.format(
        Locale.US,
        "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=%.4f&longitude=%.4f" +
            "&current=european_aqi,nitrogen_dioxide,pm2_5,ozone" +
            "&hourly=european_aqi,nitrogen_dioxide,%s&timezone=Europe%%2FMadrid&forecast_days=2",
        l.lat, l.lon, POLENES.joinToString(",") { it.first }
    )
    val o = JSONObject(Http.get(url, 15_000))
    val cur = o.optJSONObject("current") ?: JSONObject()
    val h = o.getJSONObject("hourly")
    val horas = h.getJSONArray("time")
    val hoy = LocalDate.now()
    val ahora = LocalDateTime.now().withMinute(0)
    // De ahora a las 23 h de hoy (o de mañana si es muy tarde)
    val idx = (0 until horas.length()).filter {
        val t = LocalDateTime.parse(horas.getString(it))
        !t.isBefore(ahora) && (t.toLocalDate() == hoy || ahora.hour >= 21)
    }.take(24)
    fun max(clave: String): Double = h.optJSONArray(clave)?.let { a -> idx.maxOfOrNull { a.optDouble(it, 0.0).let { v -> if (v.isNaN()) 0.0 else v } } } ?: 0.0
    InfoAire(
        ica = cur.optInt("european_aqi", max("european_aqi").toInt()),
        icaMaxHoy = max("european_aqi").toInt(),
        no2 = cur.optDouble("nitrogen_dioxide", 0.0),
        no2MaxHoy = max("nitrogen_dioxide"),
        pm25 = cur.optDouble("pm2_5", 0.0),
        ozono = cur.optDouble("ozone", 0.0),
        polenes = POLENES.map { (k, n) -> Polen(n, max(k)) }
    )
}
