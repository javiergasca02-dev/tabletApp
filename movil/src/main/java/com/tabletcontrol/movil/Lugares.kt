package com.tabletcontrol.movil

import com.tabletcontrol.comun.Http
import com.tabletcontrol.comun.Lugar
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Buscador de sitios: calles y plazas con OpenStreetMap (Nominatim) y, si no encuentra nada,
 * barrios y ciudades con Open-Meteo. Bloqueante: llamar fuera del hilo principal.
 */
object Lugares {
    fun buscar(texto: String): List<Lugar> {
        val q = URLEncoder.encode(texto.trim(), "UTF-8")
        val osm = runCatching {
            val a = JSONArray(Http.get(
                "https://nominatim.openstreetmap.org/search?q=$q&format=jsonv2&limit=6&countrycodes=es&accept-language=es",
                10_000, mapOf("Accept" to "application/json")
            ))
            (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
                Lugar(o.optString("display_name").split(", ").take(3).joinToString(", "), o.optString("lat").toDouble(), o.optString("lon").toDouble())
            }
        }.getOrDefault(emptyList())
        if (osm.isNotEmpty()) return osm
        return runCatching {
            val r = JSONObject(Http.get("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=6&language=es", 10_000))
            val a = r.optJSONArray("results") ?: JSONArray()
            (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
                Lugar(listOf(o.optString("name"), o.optString("admin2"), o.optString("admin1")).filter { it.isNotBlank() }.distinct().joinToString(", "),
                    o.getDouble("latitude"), o.getDouble("longitude"))
            }
        }.getOrDefault(emptyList())
    }
}
