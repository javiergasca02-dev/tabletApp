package com.tabletcontrol.datos

import android.text.Html
import android.text.style.URLSpan
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.Http
import com.tabletcontrol.comun.Modo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

// Transporte público de Madrid:
//  - Avisos del Consorcio (crtm.es/informacion-actualizada), adaptado de RopaTiempo (Incidents.kt)
//  - Retrasos de Cercanías en tiempo real (datos abiertos de Renfe, CC BY 4.0)

enum class Red(val titulo: String, val nombre: String, val emoji: String) {
    METRO("Metro: Estado en tiempo real", "Metro", "🚇"),
    METRO_LIGERO("Metro Ligero/Tranvía: Estado en tiempo real", "Metro Ligero", "🚊"),
    EMT("Autobuses EMT: Estado en tiempo real", "EMT", "🚌"),
    INTERURBANOS("Autobuses Interurbanos: Estado en tiempo real", "Interurbanos", "🚌"),
    CERCANIAS("Cercanías: Estado en tiempo real", "Cercanías", "🚆")
}

data class AvisoTransporte(val red: Red, val linea: String, val texto: String) {
    fun mostrar(): String = "${red.emoji} $linea: $texto"
}

data class RetrasoLinea(val linea: String, val trenes: Int, val medianaMin: Int, val maxMin: Int, val cancelados: Int) {
    fun texto(): String {
        val estado = when {
            trenes == 0 -> "sin trenes circulando ahora"
            medianaMin <= 2 -> "✅ puntual ($trenes trenes)"
            medianaMin <= 5 -> "+$medianaMin min (máx. $maxMin), leve"
            else -> "⚠️ +$medianaMin min (máx. $maxMin)"
        }
        val canc = when (cancelados) { 0 -> ""; 1 -> " · 1 cancelado"; else -> " · $cancelados cancelados" }
        return "🚆 $linea: $estado$canc"
    }
}

/** Línea escrita por el usuario -> a qué red pertenece. "C-4" Cercanías, "L10"/"10" Metro, "ML1" Metro Ligero, "441" bus. */
data class LineaUsuario(val red: Red, val texto: String, val numero: String)

fun lineasDeUsuario(cfg: ConfigPanel): List<LineaUsuario> = cfg.destinos
    .filter { it.modo == Modo.TRANSPORTE }
    .flatMap { it.lineas.split(',', ';').map { s -> s.trim() } }
    .filter { it.isNotEmpty() }
    .distinct()
    .mapNotNull { s ->
        val n = s.uppercase().replace(Regex("[\\s-]+"), "")
        when {
            Regex("^C\\d{1,2}[AB]?$").matches(n) -> LineaUsuario(Red.CERCANIAS, "C-" + n.drop(1), n.drop(1))
            Regex("^ML\\d$").matches(n) -> LineaUsuario(Red.METRO_LIGERO, "ML" + n.drop(2), n.drop(2))
            Regex("^L\\d{1,2}$").matches(n) -> LineaUsuario(Red.METRO, "L" + n.drop(1), n.drop(1))
            n == "R" || n == "RAMAL" -> LineaUsuario(Red.METRO, "Ramal", "R")
            Regex("^\\d{1,2}$").matches(n) && n.toInt() in 1..12 -> LineaUsuario(Red.METRO, "L$n", n)
            Regex("^[A-Z]?\\d{3}[A-Z]?$").matches(n) || Regex("^N\\d{1,3}$").matches(n) ->
                LineaUsuario(Red.INTERURBANOS, n, n)
            else -> LineaUsuario(Red.EMT, n, n)
        }
    }

// ---------- Consorcio ----------

private const val CRTM = "https://www.crtm.es/informacion-actualizada"

private class Apartado(val avisos: List<String>, val lineas: List<String>)

private fun parsearCrtm(html: String): Map<Red, Apartado> {
    val limpio = html
        .replace(Regex("(?is)<script.*?</script>"), " ")
        .replace(Regex("(?is)<style.*?</style>"), " ")
        .replace(Regex("(?is)<head.*?</head>"), " ")
    val sp = Html.fromHtml(limpio, Html.FROM_HTML_MODE_LEGACY)
    val plano = sp.toString()
    val enlaces = sp.getSpans(0, sp.length, URLSpan::class.java).map { sp.getSpanStart(it) to sp.getSpanEnd(it) }
    val encontrados = Red.entries.mapNotNull { r -> plano.indexOf(r.titulo).takeIf { it >= 0 }?.let { r to it } }.sortedBy { it.second }
    if (encontrados.isEmpty()) return emptyMap()
    val finPagina = listOf("Vover a Avisos", "Volver a Avisos").map { plano.indexOf(it, encontrados.last().second) }
        .filter { it >= 0 }.minOrNull() ?: plano.length
    val res = mutableMapOf<Red, Apartado>()
    encontrados.forEachIndexed { k, (red, ini) ->
        val cuerpo = ini + red.titulo.length
        val fin = if (k + 1 < encontrados.size) encontrados[k + 1].second else finPagina
        if (fin <= cuerpo) return@forEachIndexed
        val avisos = enlaces.filter { (s, e) -> s >= cuerpo && e <= fin }
            .map { (s, e) -> plano.substring(s, e).trim() }
            .filter { it.isNotBlank() && !it.lowercase().startsWith("más información") }
            .distinct()
        val lineas = plano.substring(cuerpo, fin).lines().map { it.trim() }.filter { it.length > 3 }
        res[red] = Apartado(avisos, lineas)
    }
    return res
}

private fun limpiarParaBuscar(t: String) = t.lowercase()
    .replace(Regex("\\d{1,2}\\s+de\\s+\\p{L}+"), " ")
    .replace(Regex("\\d{1,2}/\\d{1,2}(?:/\\d{2,4})?"), " ")
    .replace(Regex("\\d{1,2}[:.]\\d{2}\\s*h?"), " ")

private fun regexLinea(l: LineaUsuario): Regex {
    val n = Regex.escape(l.numero.lowercase())
    val frag = when (l.red) {
        Red.METRO -> "(?:l|l[ií]neas?)[\\s-]*$n"
        Red.CERCANIAS -> "c[\\s-]*$n"
        Red.METRO_LIGERO -> "(?:ml|l[ií]nea)[\\s-]*$n"
        else -> n
    }
    return Regex("(?<![a-z0-9:/.])$frag(?![0-9:/])")
}

suspend fun cargarConsorcio(cfg: ConfigPanel): List<AvisoTransporte> = withContext(Dispatchers.IO) {
    val lineas = lineasDeUsuario(cfg)
    if (lineas.isEmpty()) return@withContext emptyList()
    val apartados = parsearCrtm(Http.get(CRTM, 20_000))
    if (apartados.isEmpty()) error("No se reconoce la página del Consorcio")
    val out = mutableListOf<AvisoTransporte>()
    for (l in lineas) {
        val redes = if (l.red == Red.INTERURBANOS || l.red == Red.EMT) listOf(Red.EMT, Red.INTERURBANOS) else listOf(l.red)
        val rx = regexLinea(l)
        for (r in redes) {
            val ap = apartados[r] ?: continue
            val textos = (ap.avisos + ap.lineas).filter { rx.containsMatchIn(limpiarParaBuscar(it)) }.distinct()
            textos.take(3).forEach { out += AvisoTransporte(r, l.texto, it.take(160)) }
        }
    }
    out.distinctBy { it.texto }
}

// ---------- Cercanías en tiempo real ----------

private const val RENFE_RT = "https://gtfsrt.renfe.com/trip_updates.json"
private val LINEA_TREN = Regex("[A-Z]{1,2}\\d{1,2}[a-z]?$")

suspend fun cargarCercanias(cfg: ConfigPanel): List<RetrasoLinea> = withContext(Dispatchers.IO) {
    val mias = lineasDeUsuario(cfg).filter { it.red == Red.CERCANIAS }.map { "C" + it.numero.uppercase() }.distinct()
    if (mias.isEmpty()) return@withContext emptyList()
    val arr = JSONObject(Http.get(RENFE_RT, 30_000)).optJSONArray("entity") ?: return@withContext emptyList()
    class Tren(val linea: String, val retraso: Int?, val cancelado: Boolean)
    val trenes = ArrayList<Tren>()
    for (i in 0 until arr.length()) {
        val tu = arr.optJSONObject(i)?.optJSONObject("tripUpdate") ?: continue
        val trip = tu.optJSONObject("trip") ?: continue
        val id = trip.optString("tripId")
        if (!id.startsWith("10")) continue  // los trenes de Madrid
        val linea = LINEA_TREN.find(id)?.value?.trimEnd { it.isLowerCase() } ?: continue
        val st = tu.optJSONArray("stopTimeUpdate")?.optJSONObject(0)
        val ll = st?.optJSONObject("arrival")
        val r = when {
            ll != null && ll.has("delay") -> ll.optInt("delay")
            tu.has("delay") -> tu.optInt("delay")
            else -> null
        }
        trenes += Tren(linea, r, trip.optString("scheduleRelationship") == "CANCELED")
    }
    mias.map { base ->
        val l = trenes.filter { it.linea == base }
        val circulando = l.filter { !it.cancelado }
        val d = circulando.mapNotNull { it.retraso }.sorted()
        val mediana = if (d.isEmpty()) 0 else d[d.size / 2]
        RetrasoLinea("C-" + base.drop(1), circulando.size, (mediana / 60).coerceAtLeast(0), ((d.maxOrNull() ?: 0) / 60).coerceAtLeast(0), l.size - circulando.size)
    }
}
