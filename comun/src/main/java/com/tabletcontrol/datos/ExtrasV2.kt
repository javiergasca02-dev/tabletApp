package com.tabletcontrol.datos

import com.tabletcontrol.comun.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId

// Fuentes que solo usa la versión 2.

// ---------- "Tal día como hoy" (Wikipedia en español) ----------

suspend fun cargarEfemerides(hoy: LocalDate = LocalDate.now()): List<String> = withContext(Dispatchers.IO) {
    val url = "https://api.wikimedia.org/feed/v1/wikipedia/es/onthisday/selected/%02d/%02d".format(hoy.monthValue, hoy.dayOfMonth)
    val o = JSONObject(Http.get(url, 20_000, mapOf("Accept" to "application/json")))
    val a = o.optJSONArray("selected") ?: return@withContext emptyList()
    (0 until a.length()).mapNotNull { i ->
        val e = a.optJSONObject(i) ?: return@mapNotNull null
        val txt = e.optString("text").trim()
        if (txt.isBlank()) null else "${e.optInt("year")}: $txt"
    }
        // Una al azar distinta cada día, y las más cortas primero para que quepan
        .sortedBy { it.length }
        .take(6)
        .shuffled(java.util.Random(hoy.toEpochDay()))
        .take(2)
}

// ---------- Precio de la luz (PVPC, Red Eléctrica) ----------

data class InfoLuz(
    /** €/kWh por hora del día. */
    val horas: Map<Int, Double>,
    val ahora: Double?,
    val minimo: Pair<Int, Double>?,
    val maximo: Pair<Int, Double>?,
    /** Mejor tramo de 3 horas seguidas (hora de inicio). */
    val mejorTramo3h: Int?
)

suspend fun cargarLuz(hoy: LocalDate = LocalDate.now()): InfoLuz = withContext(Dispatchers.IO) {
    val url = "https://apidatos.ree.es/es/datos/mercados/precios-mercados-tiempo-real" +
        "?start_date=${hoy}T00:00&end_date=${hoy}T23:59&time_trunc=hour"
    val o = JSONObject(Http.get(url, 20_000, mapOf("Accept" to "application/json")))
    val incl = o.getJSONArray("included")
    // "PVPC" es la tarifa regulada; si no aparece, se usa la primera serie
    val serie = (0 until incl.length()).map { incl.getJSONObject(it) }
        .firstOrNull { it.optJSONObject("attributes")?.optString("title")?.contains("PVPC", true) == true }
        ?: incl.getJSONObject(0)
    val vals = serie.getJSONObject("attributes").getJSONArray("values")
    val porHora = sortedMapOf<Int, MutableList<Double>>()
    for (i in 0 until vals.length()) {
        val v = vals.getJSONObject(i)
        val h = OffsetDateTime.parse(v.getString("datetime")).atZoneSameInstant(ZoneId.systemDefault()).hour
        porHora.getOrPut(h) { mutableListOf() }.add(v.getDouble("value") / 1000.0)
    }
    val horas = porHora.mapValues { it.value.average() }
    val h = LocalDateTime.now().hour
    val mejor = (0..21).filter { x -> (x..x + 2).all { it in horas } }
        .minByOrNull { x -> (x..x + 2).sumOf { horas.getValue(it) } }
    InfoLuz(
        horas, horas[h],
        horas.minByOrNull { it.value }?.toPair(),
        horas.maxByOrNull { it.value }?.toPair(),
        mejor
    )
}
