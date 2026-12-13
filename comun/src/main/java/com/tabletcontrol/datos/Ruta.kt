package com.tabletcontrol.datos

import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.Destino
import com.tabletcontrol.comun.Http
import com.tabletcontrol.comun.Modo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

// "Sal a las...": cuánto se tarda de casa a cada destino.
// Coche/moto: OSRM (servidor público, sin tráfico; se suma un colchón).
// Transporte público: Transitous (horarios oficiales), como en RopaTiempo.

data class Trayecto(
    val destinoId: String,
    val minutos: Int,
    val km: Double,
    /** Carreteras o líneas: "M-30 · A-4" o "C-4 → L10". */
    val via: String,
    /** Hora de salida ya calculada (para el próximo día que vas). */
    val salida: LocalDateTime?,
    val llegada: LocalDateTime?,
    val fuente: String
)

private const val OSRM = "https://router.project-osrm.org/route/v1/driving"

private fun normalizarCarretera(ref: String) = ref.trim().uppercase().replace(" ", "-").replace("--", "-")

/** Próxima vez que vas a ese destino (hoy si aún no has llegado, si no el siguiente día que toque). */
fun proximaVisita(d: Destino, ahora: LocalDateTime): LocalDateTime? {
    for (i in 0..7) {
        val fecha = ahora.toLocalDate().plusDays(i.toLong())
        if (diaCalendar(fecha) !in d.dias) continue
        val llegada = fecha.atTime(d.desdeMin / 60, d.desdeMin % 60)
        if (llegada.isAfter(ahora)) return llegada
    }
    return null
}

private suspend fun coche(cfg: ConfigPanel, d: Destino): Triple<Int, Double, String> = withContext(Dispatchers.IO) {
    val url = String.format(
        Locale.US, "%s/%.6f,%.6f;%.6f,%.6f?overview=false&steps=true",
        OSRM, cfg.casa.lon, cfg.casa.lat, d.lon, d.lat
    )
    val ruta = JSONObject(Http.get(url, 20_000)).getJSONArray("routes").getJSONObject(0)
    val pasos = ruta.getJSONArray("legs").getJSONObject(0).getJSONArray("steps")
    val km = linkedMapOf<String, Double>()
    for (i in 0 until pasos.length()) {
        val p = pasos.getJSONObject(i)
        val ref = p.optString("ref", "")
        if (ref.isBlank()) continue
        ref.split(';').map { normalizarCarretera(it) }.filter { it.isNotEmpty() }.forEach {
            km[it] = (km[it] ?: 0.0) + p.optDouble("distance", 0.0) / 1000.0
        }
    }
    val via = km.filter { it.value >= 1.0 }.keys.take(4).joinToString(" · ")
    // OSRM no conoce el tráfico: +25 % en hora punta para no quedarse corto
    val min = Math.round(ruta.getDouble("duration") / 60.0 * 1.25).toInt()
    Triple(min, ruta.getDouble("distance") / 1000.0, via)
}

private val ISO_UTC = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")

/** Transporte público: la mejor conexión que llega antes de la hora de entrada. */
private suspend fun transporte(cfg: ConfigPanel, d: Destino, llegada: LocalDateTime): Pair<LocalDateTime, Pair<LocalDateTime, String>>? =
    withContext(Dispatchers.IO) {
        val cuando = llegada.minusMinutes(d.margenMin.toLong()).atZone(ZoneId.systemDefault())
            .withZoneSameInstant(ZoneOffset.UTC).format(ISO_UTC)
        for (v in listOf("v5", "v4")) {
            val url = String.format(
                Locale.US,
                "https://api.transitous.org/api/%s/plan?fromPlace=%.6f,%.6f&toPlace=%.6f,%.6f&time=%s&arriveBy=true&numItineraries=5",
                v, cfg.casa.lat, cfg.casa.lon, d.lat, d.lon, cuando
            )
            val txt = runCatching { Http.get(url, 30_000, mapOf("Accept" to "application/json")) }.getOrNull() ?: continue
            val arr = JSONObject(txt).optJSONArray("itineraries") ?: continue
            var mejor: Pair<LocalDateTime, Pair<LocalDateTime, String>>? = null
            for (i in 0 until arr.length()) {
                val itin = arr.getJSONObject(i)
                val ini = hora(itin.getString("startTime"))
                val fin = hora(itin.getString("endTime"))
                val legs = itin.getJSONArray("legs")
                val lineas = (0 until legs.length()).map { k -> legs.getJSONObject(k) }
                    .filter { l -> l.optString("mode") !in setOf("WALK", "BIKE", "CAR") }
                    .map { l -> listOf("displayName", "routeShortName", "tripShortName").map { k -> l.optString(k) }.firstOrNull { s -> s.isNotBlank() && s != "null" }.orEmpty() }
                if (lineas.isEmpty()) continue
                // La que sale más tarde llegando a tiempo
                if (mejor == null || ini.isAfter(mejor.first)) mejor = ini to (fin to lineas.joinToString(" → "))
            }
            if (mejor != null) return@withContext mejor
        }
        null
    }

private fun hora(s: String): LocalDateTime =
    OffsetDateTime.parse(s).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime()

suspend fun cargarRutas(cfg: ConfigPanel, ahora: LocalDateTime = LocalDateTime.now()): Map<String, Trayecto> {
    val res = linkedMapOf<String, Trayecto>()
    for (d in cfg.destinos) {
        val llegada = proximaVisita(d, ahora) ?: continue
        val km0 = distanciaKm(cfg.casa.lat, cfg.casa.lon, d.lat, d.lon)
        val t: Trayecto? = when (d.modo) {
            Modo.COCHE, Modo.MOTO -> runCatching { coche(cfg, d) }.getOrNull()?.let { (min, km, via) ->
                val m = if (d.modo == Modo.MOTO) (min * 0.85).toInt() else min
                Trayecto(d.id, m, km, via.ifBlank { d.carreteras }, llegada.minusMinutes((m + d.margenMin).toLong()), llegada, "OSRM")
            }
            Modo.TRANSPORTE -> runCatching { transporte(cfg, d, llegada) }.getOrNull()?.let { (salida, finYLineas) ->
                val (fin, lineas) = finYLineas
                val min = java.time.Duration.between(salida, fin).toMinutes().toInt()
                Trayecto(d.id, min, km0, lineas, salida, fin, "Transitous")
            }
            Modo.BICI, Modo.PIE -> {
                val vel = if (d.modo == Modo.BICI) 15.0 else 4.8
                val min = Math.round(km0 * 1.3 / vel * 60).toInt()
                Trayecto(d.id, min, km0 * 1.3, "", llegada.minusMinutes((min + d.margenMin).toLong()), llegada, "estimado")
            }
        }
        // Si falla el servicio, una estimación por distancia mejor que nada
        res[d.id] = t ?: run {
            val min = Math.round(km0 * 1.4 / 35.0 * 60).toInt() + 5
            Trayecto(d.id, min, km0, d.carreteras.ifBlank { d.lineas }, llegada.minusMinutes((min + d.margenMin).toLong()), llegada, "estimado")
        }
    }
    return res
}
