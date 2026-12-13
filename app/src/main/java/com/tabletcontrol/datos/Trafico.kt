package com.tabletcontrol.datos

import android.util.Xml
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.Http
import com.tabletcontrol.comun.Modo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.net.HttpURLConnection
import java.net.URL
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.Locale
import kotlin.math.cos
import kotlin.math.hypot

// Incidencias de carreteras de la DGT (DATEX II), adaptado de RopaTiempo (Roads.kt).
// Solo se muestran las de tus carreteras y cerca del trayecto casa -> destino.

private const val DGT_URL = "https://nap.dgt.es/datex2/v3/dgt/SituationPublication/datex2_v37.xml"
private const val CORREDOR_KM = 5.0

data class IncidenciaVia(
    val carretera: String,
    val destino: String,
    val tipo: String,
    val km: String?,
    val sentido: String?,
    val inicio: Instant?,
    val comentario: String,
    val prioridad: Int
) {
    val nueva: Boolean get() = inicio?.let { Duration.between(it, Instant.now()).toMinutes() in 0..119 } == true

    fun texto(): String = buildString {
        if (nueva) append("🆕 ")
        append("$carretera · $tipo")
        km?.let { append(" · $it") }
        sentido?.let { append(" · $it") }
        antiguedad()?.let { append(" · $it") }
    }

    private fun antiguedad(): String? {
        val ini = inicio ?: return null
        val min = Duration.between(ini, Instant.now()).toMinutes()
        if (min < 0) return null
        return when {
            min < 60 -> "hace $min min"
            min < 24 * 60 -> "hace ${min / 60} h"
            min < 14 * 24 * 60 -> "desde hace ${min / (24 * 60)} d"
            else -> null
        }
    }
}

private class Registro(
    val tipo: String,
    val todo: String,
    val comentario: String,
    val puntos: List<Pair<Double, Double>>,
    val campos: Map<String, List<String>>
)

private val ETIQUETAS_HORA = setOf("overallStartTime", "overallEndTime", "situationRecordCreationTime")

private fun guardar(nombre: String) = nombre in ETIQUETAS_HORA || nombre.endsWith("Type") ||
    nombre.contains("distanceAlong", true) || nombre.contains("ilomet", true) || nombre.contains("irection", true)

private fun leer(stream: java.io.InputStream): List<Registro> {
    val p = Xml.newPullParser()
    p.setInput(stream, null)
    val lista = ArrayList<Registro>()
    var dentro = false
    var tipo = ""
    var todo = StringBuilder()
    var comentario = StringBuilder()
    var profComentario = -1
    var prof = 0
    var etiqueta = ""
    var lat: Double? = null
    var puntos = ArrayList<Pair<Double, Double>>()
    var campos = HashMap<String, MutableList<String>>()
    var ev = p.eventType
    while (ev != XmlPullParser.END_DOCUMENT) {
        when (ev) {
            XmlPullParser.START_TAG -> {
                prof++
                val n = p.name.substringAfter(':')
                etiqueta = n
                if (n == "situationRecord") {
                    dentro = true; tipo = ""; todo = StringBuilder(); comentario = StringBuilder()
                    profComentario = -1; lat = null; puntos = ArrayList(); campos = HashMap()
                    for (i in 0 until p.attributeCount) {
                        if (p.getAttributeName(i).endsWith("type")) tipo = p.getAttributeValue(i).substringAfter(':')
                    }
                } else if (dentro && profComentario < 0 && n.contains("omment", true)) {
                    profComentario = prof
                }
            }
            XmlPullParser.TEXT -> if (dentro) {
                val t = p.text.trim()
                if (t.isNotEmpty()) {
                    if (todo.length < 1500) todo.append(t).append(" | ")
                    if (profComentario >= 0 && comentario.length < 300) comentario.append(t).append(' ')
                    if (guardar(etiqueta)) campos.getOrPut(etiqueta) { mutableListOf() }.add(t)
                    if (etiqueta == "latitude") lat = t.toDoubleOrNull()
                    if (etiqueta == "longitude") {
                        val lon = t.toDoubleOrNull(); val la = lat
                        if (la != null && lon != null && puntos.size < 40) puntos.add(la to lon)
                    }
                }
            }
            XmlPullParser.END_TAG -> {
                val n = p.name.substringAfter(':')
                if (dentro && prof == profComentario) profComentario = -1
                if (n == "situationRecord" && dentro) {
                    lista.add(Registro(tipo, todo.toString(), comentario.toString().trim(), puntos, campos))
                    dentro = false
                }
                prof--
            }
        }
        ev = p.next()
    }
    return lista
}

private fun instante(s: String): Instant? =
    runCatching { OffsetDateTime.parse(s).toInstant() }.getOrNull()
        ?: runCatching { LocalDateTime.parse(s).atZone(ZoneId.systemDefault()).toInstant() }.getOrNull()

private fun Registro.hora(tag: String): Instant? = campos[tag]?.firstNotNullOfOrNull { instante(it) }

private fun Registro.activa(ahora: Instant): Boolean {
    val fin = hora("overallEndTime")
    val ini = hora("overallStartTime") ?: hora("situationRecordCreationTime")
    return (fin == null || fin.isAfter(ahora)) && (ini == null || ini.isBefore(ahora.plus(Duration.ofHours(24))))
}

private fun Registro.etiqueta(): Pair<String, Int> {
    val a = todo
    return when {
        tipo.contains("Accident") || a.contains("accident", true) -> "Accidente" to 0
        a.contains("roadClosed", true) -> "Carretera cortada" to 1
        tipo.contains("AbnormalTraffic") -> when {
            a.contains("stationary", true) -> "Tráfico detenido"
            a.contains("queuing", true) -> "Cola"
            a.contains("slow", true) -> "Tráfico lento"
            else -> "Retenciones"
        } to 2
        a.contains("laneClosures", true) -> "Carriles cortados" to 2
        a.contains("roadworks", true) || tipo.contains("Works", true) -> "Obras" to 3
        tipo.contains("VehicleObstruction") -> "Vehículo detenido" to 2
        tipo.contains("Obstruction") -> "Obstáculo" to 2
        tipo.contains("PoorEnvironment") -> when {
            a.contains("fog", true) -> "Niebla"
            a.contains("snow", true) -> "Nieve"
            a.contains("ice", true) -> "Hielo"
            else -> "Mal tiempo"
        } to 1
        else -> "Incidencia" to 4
    }
}

private fun Registro.km(): String? {
    val v = campos.filterKeys { it.contains("distanceAlong", true) || it.contains("ilomet", true) }
        .flatMap { (k, l) -> l.mapNotNull { x -> x.replace(',', '.').toDoubleOrNull()?.let { if (k.contains("distanceAlong", true)) it / 1000 else it } } }
    if (v.isEmpty()) return null
    val a = v.minOrNull()!!; val b = v.maxOrNull()!!
    fun f(x: Double) = String.format(Locale.forLanguageTag("es"), "%.1f", x).removeSuffix(",0")
    return if (b - a < 0.15) "km ${f(a)}" else "km ${f(a)}–${f(b)}"
}

private fun Registro.sentido(): String? {
    val v = campos.filterKeys { it.contains("irection", true) }.values.flatten().map { it.lowercase() }
    return when {
        v.any { it.contains("both") || it.contains("alldirections") } -> "ambos sentidos"
        v.any { it.contains("north") } -> "sentido norte"
        v.any { it.contains("south") } -> "sentido sur"
        v.any { it.contains("east") } -> "sentido este"
        v.any { it.contains("west") } -> "sentido oeste"
        v.any { it == "aligned" } -> "sentido creciente"
        v.any { it == "opposite" } -> "sentido decreciente"
        else -> null
    }
}

/** "A-4" reconoce A-4, A4 y A 4, sin confundirse con A-42. */
fun regexCarretera(c: String): Regex? {
    val m = Regex("^([A-Za-z]{1,3})[\\s-]*(\\d{1,4})$").find(c.trim()) ?: return null
    val (l, d) = m.destructured
    return Regex("(?<![A-Za-z0-9])$l[\\s-]?$d(?![A-Za-z0-9])", RegexOption.IGNORE_CASE)
}

private fun distSegmentoKm(lat: Double, lon: Double, aLat: Double, aLon: Double, bLat: Double, bLon: Double): Double {
    val kx = 111.32 * cos(Math.toRadians((aLat + bLat) / 2)); val ky = 110.57
    val px = (lon - aLon) * kx; val py = (lat - aLat) * ky
    val bx = (bLon - aLon) * kx; val by = (bLat - aLat) * ky
    val l2 = bx * bx + by * by
    val t = if (l2 == 0.0) 0.0 else ((px * bx + py * by) / l2).coerceIn(0.0, 1.0)
    return hypot(px - t * bx, py - t * by)
}

/** ¿Hay algo que consultar en la DGT? (algún destino en coche o moto con carreteras) */
fun usaDgt(cfg: ConfigPanel): Boolean =
    cfg.destinos.any { (it.modo == Modo.COCHE || it.modo == Modo.MOTO) && it.carreteras.isNotBlank() }

suspend fun cargarTrafico(cfg: ConfigPanel): List<IncidenciaVia> = withContext(Dispatchers.IO) {
    if (!usaDgt(cfg)) return@withContext emptyList()
    val c = URL(DGT_URL).openConnection() as HttpURLConnection
    val registros = try {
        c.connectTimeout = 15_000; c.readTimeout = 60_000
        c.setRequestProperty("User-Agent", Http.AGENTE)
        if (c.responseCode != 200) error("DGT respondió ${c.responseCode}")
        c.inputStream.buffered().use { leer(it) }
    } finally { c.disconnect() }

    val ahora = Instant.now()
    val out = mutableListOf<IncidenciaVia>()
    for (d in cfg.destinos) {
        if (d.modo != Modo.COCHE && d.modo != Modo.MOTO) continue
        val vias = d.carreteras.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }
        for (via in vias) {
            val rx = regexCarretera(via) ?: continue
            for (r in registros) {
                if (!rx.containsMatchIn(r.todo) || !r.activa(ahora)) continue
                val cerca = r.puntos.isNotEmpty() && r.puntos.any { (la, lo) ->
                    distSegmentoKm(la, lo, cfg.casa.lat, cfg.casa.lon, d.lat, d.lon) <= CORREDOR_KM
                }
                if (!cerca) continue
                val (tipo, pri) = r.etiqueta()
                out += IncidenciaVia(
                    via.uppercase(), d.nombre, tipo, r.km(), r.sentido(),
                    r.hora("overallStartTime") ?: r.hora("situationRecordCreationTime"),
                    r.comentario, pri
                )
            }
        }
    }
    out.distinctBy { Triple(it.carretera, it.tipo, it.km) }
        .sortedWith(compareBy({ it.prioridad }, { -(it.inicio?.epochSecond ?: 0L) }))
        .take(8)
}
