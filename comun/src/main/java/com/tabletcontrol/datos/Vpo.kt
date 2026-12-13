package com.tabletcontrol.datos

import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

// Vivienda protegida: los mismos datos que tu app VPO Madrid (repositorio vpo-datos, se actualiza a diario).
// El panel solo enseña lo nuevo y lo que te encaja: cerca de casa y dentro del presupuesto.

private const val VPO = "https://raw.githubusercontent.com/javiergasca02-dev/vpo-datos/main"

data class NoticiaVpo(val id: String, val fecha: String, val titulo: String, val zona: String, val nueva: Boolean)

data class PromocionVpo(
    val nombre: String,
    val zona: String,
    val km: Double,
    val desde: Double?,
    val estado: String,
    val solicitable: Boolean,
    val prevista: String?
)

data class InfoVpo(
    val noticias: List<NoticiaVpo>,
    val nuevas: Int,
    val abiertas: Int,
    val enPresupuesto: Int,
    val cercanas: List<PromocionVpo>,
    val segundaMano: Int,
    val actualizado: String
)

/** [vistas]: noticias ya vistas (id → cuándo) para marcar las nuevas; cada app las guarda a su manera. */
interface VistasVpo {
    fun vpoVistas(): Map<String, Long>
    fun guardarVpoVistas(m: Map<String, Long>)
}

suspend fun cargarVpo(cfg: ConfigPanel, almacen: VistasVpo): InfoVpo = withContext(Dispatchers.IO) {
    val t = System.currentTimeMillis() / 3_600_000
    val noticiasJ = JSONObject(Http.get("$VPO/noticias.json?t=$t", 20_000))
    val promosJ = JSONObject(Http.get("$VPO/promociones.json?t=$t", 30_000))
    val segunda = runCatching { JSONObject(Http.get("$VPO/segundamano.json?t=$t", 20_000)) }.getOrNull()

    // Noticias: 🆕 durante 3 días desde que el panel las ve por primera vez
    val vistas = almacen.vpoVistas().toMutableMap()
    val ahora = System.currentTimeMillis()
    val primeraCarga = vistas.isEmpty()
    val arr = noticiasJ.optJSONArray("noticias")
    val noticias = (0 until (arr?.length() ?: 0)).mapNotNull { arr!!.optJSONObject(it) }.map { n ->
        val id = n.optString("id", n.optString("titulo"))
        val vista = vistas.getOrPut(id) { if (primeraCarga) 0L else ahora }
        NoticiaVpo(
            id, n.optString("fecha"), n.optString("titulo"),
            n.optString("zona").takeIf { it != "null" }.orEmpty(),
            vista != 0L && ahora - vista < 3 * 24 * 3_600_000L
        )
    }.sortedByDescending { it.fecha }
    almacen.guardarVpoVistas(vistas)

    val pa = promosJ.optJSONArray("promociones")
    val promos = (0 until (pa?.length() ?: 0)).mapNotNull { pa!!.optJSONObject(it) }.map { p ->
        val lat = p.optDouble("lat", Double.NaN)
        val lon = p.optDouble("lon", Double.NaN)
        val km = if (lat.isNaN() || lon.isNaN()) 999.0 else distanciaKm(cfg.casa.lat, cfg.casa.lon, lat, lon)
        val zona = listOf(p.optString("distrito"), p.optString("barrio"), p.optString("municipio"))
            .filter { it.isNotBlank() && it != "null" }.distinct().joinToString(" · ")
        PromocionVpo(
            nombre = p.optString("nombre").takeIf { it.isNotBlank() && it != "null" } ?: p.optString("promotora"),
            zona = zona,
            km = km,
            desde = p.optDouble("precioDesde", Double.NaN).takeIf { !it.isNaN() },
            estado = p.optString("estado"),
            solicitable = p.optBoolean("solicitable", false),
            prevista = p.optString("solicitudPrevista").takeIf { it.isNotBlank() && it != "null" }
        )
    }
    val abiertas = promos.filter { it.solicitable }
    val enPresupuesto = abiertas.filter { (it.desde ?: Double.MAX_VALUE) <= cfg.presupuestoVivienda }
    InfoVpo(
        noticias = noticias.take(4),
        nuevas = noticias.count { it.nueva },
        abiertas = abiertas.size,
        enPresupuesto = enPresupuesto.size,
        cercanas = enPresupuesto.sortedBy { it.km }.take(3),
        segundaMano = segunda?.optJSONArray("anuncios")?.length() ?: 0,
        actualizado = promosJ.optString("actualizado")
    )
}
