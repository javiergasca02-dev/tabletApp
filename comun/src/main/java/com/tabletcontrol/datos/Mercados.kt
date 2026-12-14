package com.tabletcontrol.datos

import android.util.Base64
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.time.DayOfWeek
import java.time.LocalDateTime
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

// Mercados, ampliando finanzas_app:
//  - Índices, futuros y tus valores con Yahoo Finance (público, sin clave).
//  - Con tu clave de finanzas_app (FINANZAS_KEY, se pone en el móvil): tu resumen matinal, la explicación
//    de cada fondo (por qué sube o baja, qué vigilar) y tus acciones con pre y post-market.
// El panel enseña una cosa distinta según la hora:
//  AVANCE  (5:00-9:00 entre semana)   lo que ha pasado por la noche y cómo viene el día
//  SESION  (9:00-22:15)               evolución en directo
//  CIERRE  (22:15-5:00 y fin de semana) resumen del día para antes de dormir

enum class Momento(val titulo: String) {
    AVANCE("Avance de la mañana"),
    SESION("Mercado en directo"),
    CIERRE("Resumen del día")
}

fun momentoMercado(t: LocalDateTime = LocalDateTime.now()): Momento {
    val finde = t.dayOfWeek == DayOfWeek.SATURDAY || t.dayOfWeek == DayOfWeek.SUNDAY
    val m = t.hour * 60 + t.minute
    return when {
        finde -> Momento.CIERRE
        m in 5 * 60 until 9 * 60 -> Momento.AVANCE
        m in 9 * 60 until 22 * 60 + 15 -> Momento.SESION
        else -> Momento.CIERRE
    }
}

data class Indice(
    val simbolo: String,
    val nombre: String,
    val precio: Double,
    val cambioPct: Double,
    /** Puntos del día (cada 5 min) para el gráfico. */
    val puntos: List<Double>,
    val cierreAnterior: Double,
    /** Divisa de la cotización (USD, EUR…). */
    val moneda: String = "",
    /** Hora (segundos desde 1970) de cada punto, si se conoce. */
    val tiempos: List<Long> = emptyList()
)

/** Una de tus acciones (de finanzas_app). */
data class Valor(
    val simbolo: String,
    val nombre: String,
    val hoyPct: Double?,
    val prePct: Double?,
    val postPct: Double?,
    val resultados: String?
)

data class FondoHoy(
    val nombre: String,
    val cambioPct: Double?,
    val suben: List<String>,
    val bajan: List<String>,
    val titular: String,
    val porque: String,
    val vigilar: List<String>
)

/** Noticia de tu resumen de finanzas_app. */
data class NoticiaMercado(
    val titulo: String, val valores: List<String>, val impacto: String, val sinConfirmar: Boolean, val publicada: String,
    val id: String = "", val porque: String = "", val fuente: String = "", val verificacion: String = "", val aviso: String = "",
    /** De −1 (muy malo) a 1 (muy bueno) para las acciones afectadas, según finanzas_app. */
    val sentimiento: Double? = null,
    /** Qué ha pasado en pocas palabras (si finanzas_app lo da: campo short_es). */
    val corto: String = ""
)

/** Algo de lo que estar pendiente: resultados, conferencias, datos macro… */
data class EventoMercado(val fecha: String, val texto: String, val icono: String)

data class NivelTecnico(val precio: Double, val soporte: Boolean, val distanciaPct: Double?, val toques: Int, val explicacion: String)
data class PatronTecnico(val nombre: String, val confianza: String?, val porque: String, val explicacion: String)

/** Lo que finanzas_app sabe de una acción: señal, análisis con IA, técnico y fundamentales (como su pestaña Análisis). */
data class AnalisisValor(
    val simbolo: String,
    val nombre: String,
    val accion: String?,
    val puntuacion: Double?,
    val confianza: String?,
    val razones: List<String>,
    val riesgos: List<String>,
    val deterioro: Boolean,
    /** Análisis explicado (IA): título del apartado → texto. */
    val ia: List<Pair<String, String>>,
    val sesgo: String?,
    val puntuacionTecnica: Double?,
    val indicadores: List<Pair<String, String>>,
    val niveles: List<NivelTecnico>,
    val patrones: List<PatronTecnico>,
    val senales: List<Pair<Double, String>>,
    val fundamentales: List<Pair<String, String>>,
    val proximosResultados: String?,
    val noticias: List<String>
)

data class ResumenFinanzas(
    val titular: String,
    val mercado: String,
    val cartera: List<String>,
    val agenda: List<String>,
    val atencion: List<String>,
    val fondos: List<FondoHoy>,
    val valores: List<Valor>,
    /** Fecha del resumen matinal (yyyy-MM-dd): solo vale si es de hoy. */
    val fecha: String,
    val generado: String,
    val noticias: List<NoticiaMercado> = emptyList(),
    val analisis: Map<String, AnalisisValor> = emptyMap(),
    /** Todas las noticias relacionadas (para el detalle de cada acción). */
    val todas: List<NoticiaMercado> = emptyList(),
    val eventos: List<EventoMercado> = emptyList()
)

data class InfoMercados(
    val indices: List<Indice>,
    val finanzas: ResumenFinanzas?,
    val errorFinanzas: String?,
    /** Tus valores en directo (Yahoo) durante la sesión, si hay clave de finanzas. */
    val directo: Map<String, Indice> = emptyMap(),
    /** NVIDIA en la última semana (cada 30 min). */
    val nvdaSemana: Indice? = null
)

private val INDICES = listOf(
    "^GSPC" to "S&P 500",
    "ES=F" to "Futuro S&P",
    "^IXIC" to "Nasdaq",
    "^STOXX50E" to "Euro Stoxx 50",
    "^IBEX" to "IBEX 35",
    "^N225" to "Nikkei",
    "EURUSD=X" to "Euro/dólar"
)

private const val UA_NAVEGADOR =
    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"

/** Histórico de una cotización (p. ej. 6 meses diario para el gráfico del detalle). */
suspend fun historico(sim: String, nombre: String, rango: String, intervalo: String): Indice? = withContext(Dispatchers.IO) {
    runCatching { indice(sim, nombre, rango, intervalo) }.getOrNull()
}

private fun indice(sim: String, nombre: String, rango: String = "1d", intervalo: String = "5m"): Indice? {
    val s = URLEncoder.encode(sim, "UTF-8")
    for (host in listOf("query1", "query2")) {
        val txt = runCatching {
            Http.get(
                "https://$host.finance.yahoo.com/v8/finance/chart/$s?range=$rango&interval=$intervalo",
                15_000, mapOf("User-Agent" to UA_NAVEGADOR, "Accept" to "application/json")
            )
        }.getOrNull() ?: continue
        val r = JSONObject(txt).optJSONObject("chart")?.optJSONArray("result")?.optJSONObject(0) ?: continue
        val meta = r.getJSONObject("meta")
        val precio = meta.optDouble("regularMarketPrice", Double.NaN)
        val previo = meta.optDouble("chartPreviousClose", meta.optDouble("previousClose", Double.NaN))
        if (precio.isNaN() || previo.isNaN() || previo == 0.0) continue
        val cierres = r.optJSONObject("indicators")?.optJSONArray("quote")?.optJSONObject(0)?.optJSONArray("close")
        val ts = r.optJSONArray("timestamp")
        val pares = if (cierres == null) emptyList() else
            (0 until cierres.length()).mapNotNull { i -> cierres.optDouble(i, Double.NaN).takeIf { !it.isNaN() }?.let { (ts?.optLong(i, 0L) ?: 0L) to it } }
        return Indice(sim, nombre, precio, (precio - previo) / previo * 100, pares.map { it.second }, previo, meta.optString("currency"),
            if (ts != null && pares.all { it.first > 0 }) pares.map { it.first } else emptyList())
    }
    return null
}

// ---- Resumen cifrado de finanzas_app (AES-256-GCM, clave PBKDF2-SHA256, mismo formato que su backend) ----

private val claves = HashMap<String, ByteArray>()

/**
 * PBKDF2-HMAC-SHA256 hecho a mano: Android 7 (la tablet) no trae "PBKDF2WithHmacSHA256"
 * (llegó en Android 8). Un solo bloque porque la clave AES-256 mide 32 bytes = 1 bloque SHA-256.
 */
fun pbkdf2Sha256(frase: String, sal: ByteArray, iter: Int): ByteArray {
    val mac = javax.crypto.Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(frase.toByteArray(Charsets.UTF_8), "HmacSHA256"))
    mac.update(sal)
    mac.update(byteArrayOf(0, 0, 0, 1))
    var u = mac.doFinal()
    val t = u.copyOf()
    for (i in 1 until iter) {
        u = mac.doFinal(u)
        for (j in t.indices) t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
    }
    return t
}

private fun descifrar(sobre: String, frase: String): String {
    val o = JSONObject(sobre)
    val sal = Base64.decode(o.getString("salt"), Base64.DEFAULT)
    val iv = Base64.decode(o.getString("iv"), Base64.DEFAULT)
    val ct = Base64.decode(o.getString("ct"), Base64.DEFAULT)
    val iter = o.optInt("iter", 200_000)
    val id = frase + "|" + o.getString("salt") + "|" + iter
    // 200.000 vueltas tardan unos segundos en la tablet: se recuerda la clave
    val clave = claves.getOrPut(id) { pbkdf2Sha256(frase, sal, iter) }
    val c = Cipher.getInstance("AES/GCM/NoPadding")
    c.init(Cipher.DECRYPT_MODE, SecretKeySpec(clave, "AES"), GCMParameterSpec(128, iv))
    return String(c.doFinal(ct), Charsets.UTF_8)
}

private fun textos(a: JSONArray?): List<String> {
    if (a == null) return emptyList()
    return (0 until a.length()).mapNotNull { i ->
        when (val x = a.opt(i)) {
            is JSONObject -> listOf(x.optString("accion"), x.optString("texto")).filter { it.isNotBlank() && it != "null" }.joinToString(": ")
            is String -> x
            else -> null
        }?.takeIf { it.isNotBlank() }
    }
}

private fun JSONObject.num(k: String): Double? = optDouble(k, Double.NaN).takeIf { !it.isNaN() }

private fun noticia(n: JSONObject): NoticiaMercado = NoticiaMercado(
    (n.optString("summary_es").takeIf { it.isNotBlank() && it != "null" } ?: n.optString("title")).take(220),
    n.optJSONArray("tickers")?.let { t -> (0 until t.length()).map { t.optString(it) } }.orEmpty(),
    n.optString("impact").takeIf { it != "null" }.orEmpty(),
    n.optString("warning_es").let { it.isNotBlank() && it != "null" },
    n.optString("published"),
    id = n.optString("id"),
    porque = n.optString("why_es").takeIf { it != "null" }.orEmpty(),
    fuente = n.optString("source").takeIf { it != "null" }.orEmpty(),
    verificacion = n.optString("verification_text").takeIf { it.isNotBlank() && it != "null" } ?: n.optString("verification").replace('_', ' '),
    aviso = n.optString("warning_es").takeIf { it != "null" }.orEmpty(),
    sentimiento = n.num("sentiment"),
    corto = (n.optString("short_es").takeIf { it.isNotBlank() && it != "null" } ?: n.optString("corto_es").takeIf { it.isNotBlank() && it != "null" }).orEmpty()
)

private fun f2(v: Double?, dec: Int = 2) = v?.let { String.format(java.util.Locale.forLanguageTag("es"), "%.${dec}f", it) } ?: "—"
private fun pct(v: Double?) = v?.let { (if (it >= 0) "+" else "") + String.format(java.util.Locale.forLanguageTag("es"), "%.1f\u00A0%%", it) } ?: "—"

private val TITULOS_IA = listOf(
    "titular" to "", "resumen_hoy" to "Hoy", "situacion" to "Situación", "grafico" to "Qué dice el gráfico", "fundamentales" to "Fundamentales",
    "noticias_entorno" to "Noticias y entorno", "riesgos" to "Riesgos", "vigilar" to "Qué vigilar", "consecuencias" to "Qué podría implicar",
    "conclusion" to "Conclusión"
)

private fun analisisDe(sym: String, x: JSONObject): AnalisisValor {
    val sg = x.optJSONObject("signal")
    val an = x.optJSONObject("analysis")
    val t = x.optJSONObject("technical")
    val ind = t?.optJSONObject("indicators")
    val fu = x.optJSONObject("fundamentals")
    fun lista(a: JSONArray?) = (0 until (a?.length() ?: 0)).map { a!!.optString(it) }.filter { it.isNotBlank() && it != "null" }
    val ia = TITULOS_IA.mapNotNull { (k, titulo) ->
        val v = an?.opt(k) ?: return@mapNotNull null
        val txt = when (v) { is JSONArray -> lista(v).joinToString(" · "); else -> v.toString() }
        if (txt.isBlank() || txt == "null") null else titulo to txt
    }
    val rsi = ind?.num("rsi")
    val indicadores = if (ind == null) emptyList() else listOfNotNull(
        "RSI 14" to (f2(rsi, 0) + when { rsi == null -> ""; rsi > 70 -> " · sobrecompra"; rsi < 30 -> " · sobreventa"; else -> " · neutral" }),
        "MACD / señal" to "${f2(ind.num("macd"))} / ${f2(ind.num("macd_signal"))}",
        "Medias 20 · 50 · 200" to "${f2(ind.num("sma20"))} · ${f2(ind.num("sma50"))} · ${f2(ind.num("sma200"))}",
        "Bollinger" to "${f2(ind.num("bb_lower"))} – ${f2(ind.num("bb_upper"))}",
        "Volumen vs media" to (ind.num("volume_ratio")?.let { f2(it) + "×" } ?: "—") + (ind.optString("obv_trend").takeIf { it.isNotBlank() && it != "null" }?.let { " · $it" } ?: ""),
        "Variación 1S · 1M · año" to "${pct(ind.num("change_1w"))} · ${pct(ind.num("change_1m"))} · ${pct(ind.num("change_ytd"))}"
    )
    val niveles = t?.optJSONArray("levels")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }.orEmpty().map {
        NivelTecnico(it.optDouble("price"), it.optString("kind") == "soporte", it.num("distance_pct"), it.optInt("touches"), it.optString("explanation"))
    }.sortedByDescending { it.precio }
    val patrones = t?.optJSONArray("patterns")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }.orEmpty()
        .filter { it.optString("status") == "identificado" }
        .map { PatronTecnico(it.optString("name"), it.optString("confidence").takeIf { c -> c.isNotBlank() && c != "null" }, it.optString("why"), it.optString("explanation")) }
    val senales = t?.optJSONArray("signals")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }.orEmpty()
        .map { it.optDouble("weight", 0.0) to it.optString("text") }.sortedByDescending { kotlin.math.abs(it.first) }
    val fundamentales = if (fu == null) emptyList() else listOfNotNull(
        fu.optString("sector").takeIf { it.isNotBlank() && it != "null" }?.let { "Sector" to it },
        "PER · PER futuro" to "${f2(fu.num("pe"), 1)} · ${f2(fu.num("forward_pe"), 1)}",
        fu.optString("pe_comment").takeIf { it.isNotBlank() && it != "null" }?.let { "Sobre el PER" to it },
        "Analistas" to (fu.optString("analyst_key").takeIf { it.isNotBlank() && it != "null" } ?: "—") + (fu.num("analyst_count")?.let { " (${it.toInt()})" } ?: ""),
        "Precio objetivo medio" to f2(fu.num("target_mean")) + (fu.num("target_low")?.let { " (${f2(it)} – ${f2(fu.num("target_high"))})" } ?: ""),
        "Máx. · mín. 52 semanas" to "${f2(fu.num("fifty_two_high"))} · ${f2(fu.num("fifty_two_low"))}",
        "Crecimiento ventas · beneficio" to "${fu.num("revenue_growth")?.let { pct(it * 100) } ?: "—"} · ${fu.num("earnings_growth")?.let { pct(it * 100) } ?: "—"}"
    )
    return AnalisisValor(
        sym, x.optString("name", sym).ifBlank { sym },
        sg?.optString("action")?.takeIf { it.isNotBlank() && it != "null" }, sg?.num("score"), sg?.optString("confidence"),
        lista(sg?.optJSONArray("reasons")), lista(sg?.optJSONArray("risks")), sg?.optBoolean("deteriorating") == true,
        ia, t?.optString("bias")?.takeIf { it.isNotBlank() && it != "null" }, t?.num("score"), indicadores, niveles, patrones, senales,
        fundamentales, fu?.optString("next_earnings")?.takeIf { it.isNotBlank() && it != "null" }?.take(10),
        lista(x.optJSONArray("news_ids"))
    )
}

/** Próximos resultados (30 días) de tus acciones y la agenda del resumen matinal. */
private fun eventos(o: JSONObject, m: JSONObject?): List<EventoMercado> {
    val hoy = java.time.LocalDate.now()
    val res = mutableListOf<EventoMercado>()
    o.optJSONObject("assets")?.let { a ->
        a.keys().forEach { k ->
            val x = a.getJSONObject(k)
            val ne = x.optJSONObject("fundamentals")?.optString("next_earnings")?.take(10) ?: return@forEach
            val d = runCatching { java.time.LocalDate.parse(ne) }.getOrNull() ?: return@forEach
            val dias = java.time.temporal.ChronoUnit.DAYS.between(hoy, d)
            if (dias in 0..30) res += EventoMercado(ne, "${x.optString("name", k).ifBlank { k }} presenta resultados", "📅")
        }
    }
    textos(m?.optJSONArray("agenda")).forEach { res += EventoMercado("", it, "🗓") }
    return res.sortedWith(compareBy({ it.fecha.isEmpty() }, { it.fecha }))
}

private fun finanzas(cfg: ConfigPanel): ResumenFinanzas {
    val sobre = Http.get("https://raw.githubusercontent.com/${com.tabletcontrol.comun.Personal.repo(cfg)}/data/latest.enc.json?t=${System.currentTimeMillis() / 300_000}", 20_000)
    val o = JSONObject(descifrar(sobre, com.tabletcontrol.comun.Personal.clave(cfg)))
    val m = o.optJSONObject("morning")
    val fondos = o.optJSONObject("funds")?.let { f ->
        f.keys().asSequence().mapNotNull { k ->
            val x = f.optJSONObject(k) ?: return@mapNotNull null
            fun nombres(c: String) = x.optJSONArray(c)?.let { a ->
                (0 until minOf(3, a.length())).mapNotNull { i -> a.optJSONObject(i)?.let { it.optString("name").ifBlank { it.optString("symbol") } } }
            } ?: emptyList()
            val brief = x.optJSONObject("brief")
            FondoHoy(
                nombre = x.optString("name", k),
                cambioPct = x.num("estimated_change_pct") ?: x.num("nav_change_pct"),
                suben = nombres("contributors_pos"), bajan = nombres("contributors_neg"),
                titular = brief?.optString("titular").orEmpty().takeIf { it != "null" }.orEmpty(),
                porque = (brief?.optString("porque") ?: x.optString("explanation_es")).orEmpty().takeIf { it != "null" }.orEmpty(),
                vigilar = textos(brief?.optJSONArray("vigilar"))
            )
        }.toList()
    } ?: emptyList()
    val valores = o.optJSONObject("assets")?.let { a ->
        a.keys().asSequence().mapNotNull { sym ->
            val x = a.optJSONObject(sym) ?: return@mapNotNull null
            val ov = x.optJSONObject("overnight")
            val res = x.optJSONObject("fundamentals")?.optString("next_earnings")?.takeIf { it.isNotBlank() && it != "null" }
            Valor(sym, x.optString("name", sym).ifBlank { sym }.take(28), ov?.num("regular_change_pct"), ov?.num("pre_change_pct"), ov?.num("post_change_pct"), res?.take(10))
        }.toList()
    } ?: emptyList()
    return ResumenFinanzas(
        titular = m?.optString("titular").orEmpty(),
        mercado = m?.optString("mercado").orEmpty(),
        cartera = textos(m?.optJSONArray("cartera")),
        agenda = textos(m?.optJSONArray("agenda")),
        atencion = textos(m?.optJSONArray("atencion")),
        fondos = fondos,
        valores = valores,
        fecha = m?.optString("date").orEmpty(),
        generado = o.optString("generated_at"),
        noticias = o.optJSONArray("news")?.let { a ->
            (0 until a.length()).mapNotNull { a.optJSONObject(it) }
                .filter { it.optString("impact") in setOf("alto", "medio") }
                .sortedWith(compareBy<JSONObject> { if (it.optString("impact") == "alto") 0 else 1 }.thenByDescending { it.optString("published") })
                .take(8)
                .map { noticia(it) }
        }.orEmpty(),
        analisis = o.optJSONObject("assets")?.let { a -> a.keys().asSequence().associateWith { k -> analisisDe(k, a.getJSONObject(k)) } }.orEmpty(),
        todas = o.optJSONArray("news")?.let { a -> (0 until minOf(a.length(), 120)).mapNotNull { a.optJSONObject(it) }.map { noticia(it) } }.orEmpty(),
        eventos = eventos(o, m)
    )
}

/** Resultado de comprobar la clave de finanzas_app. */
enum class ClaveFinanzas(val texto: String) {
    CORRECTA("✅ Clave correcta: tu resumen de finanzas se lee bien"),
    INCORRECTA("❌ La clave no es correcta: no abre tu resumen"),
    SIN_RESUMEN("⚠️ No se encontró tu resumen en GitHub (¿repositorio bien escrito?)"),
    SIN_CONEXION("⚠️ Sin conexión: no se pudo comprobar ahora")
}

/** Descarga el resumen cifrado y prueba a abrirlo con [clave], igual que al cargar los mercados. */
suspend fun comprobarClaveFinanzas(repo: String, clave: String): ClaveFinanzas = withContext(Dispatchers.IO) {
    val sobre = try {
        Http.get("https://raw.githubusercontent.com/$repo/data/latest.enc.json?t=${System.currentTimeMillis()}", 20_000)
    } catch (e: java.io.FileNotFoundException) {
        return@withContext ClaveFinanzas.SIN_RESUMEN
    } catch (e: Exception) {
        return@withContext if (e.message?.contains("404") == true) ClaveFinanzas.SIN_RESUMEN else ClaveFinanzas.SIN_CONEXION
    }
    try {
        JSONObject(descifrar(sobre, clave)); ClaveFinanzas.CORRECTA
    } catch (e: javax.crypto.AEADBadTagException) {
        ClaveFinanzas.INCORRECTA
    } catch (e: Exception) {
        if (runCatching { JSONObject(sobre).has("ct") }.getOrDefault(false)) ClaveFinanzas.INCORRECTA else ClaveFinanzas.SIN_RESUMEN
    }
}

suspend fun cargarMercados(cfg: ConfigPanel): InfoMercados = withContext(Dispatchers.IO) {
    val indices = INDICES.mapNotNull { (s, n) -> runCatching { indice(s, n) }.getOrNull() }
    var error: String? = null
    val fin = if (com.tabletcontrol.comun.Personal.clave(cfg).isBlank()) null else try {
        finanzas(cfg)
    } catch (e: javax.crypto.AEADBadTagException) {
        error = "La clave de finanzas no es correcta"; null
    } catch (e: Exception) {
        error = "Tu resumen de finanzas no está disponible ahora"; null
    }
    // Tus valores a lo largo del día (la sesión de hoy, o la última si está cerrado), máximo 10 para no tardar.
    // Si has puesto tu cartera en el móvil, son esas; si no, las de finanzas_app.
    val cartera = posicionesDe(cfg)
    val lista = if (cartera.isNotEmpty()) cartera.map { it.simbolo to it.nombre } else fin?.valores?.map { it.simbolo to it.nombre }.orEmpty()
    val directo = lista.take(10).mapNotNull { (s, n) -> runCatching { indice(s, n) }.getOrNull()?.let { s to it } }.toMap()
    val nvda = runCatching { indice("NVDA", "NVIDIA", "5d", "30m") }.getOrNull()
    if (indices.isEmpty() && fin == null) error("Sin datos de mercados")
    InfoMercados(indices, fin, error, directo, nvda)
}

// ---------------------------------------------------------------- Tu cartera (con lo que pusiste en el móvil)

/** Una fila de "tus acciones": precio, variación del día y, si conocemos tu posición, cuánto ganas. */
data class FilaCartera(
    val simbolo: String,
    val nombre: String,
    val precio: Double?,
    val moneda: String,
    val diaPct: Double?,
    val puntos: List<Double>,
    val cierreAnterior: Double?,
    val valorEur: Double?,
    val invertidoEur: Double?,
    val diaEur: Double?
) {
    val gananciaEur: Double? get() = if (valorEur != null && invertidoEur != null && invertidoEur > 0) valorEur - invertidoEur else null
    val gananciaPct: Double? get() = gananciaEur?.let { it / invertidoEur!! * 100 }
}

data class ResumenCartera(val filas: List<FilaCartera>, val valorEur: Double?, val invertidoEur: Double?, val diaEur: Double?) {
    val gananciaEur: Double? get() = if (valorEur != null && invertidoEur != null && invertidoEur > 0) valorEur - invertidoEur else null
    val gananciaPct: Double? get() = gananciaEur?.let { it / invertidoEur!! * 100 }
    val diaPct: Double? get() = if (diaEur != null && valorEur != null && valorEur - diaEur > 0) diaEur / (valorEur - diaEur) * 100 else null
}

/** Pasa un precio a euros (USD con el EUR/USD del momento; GBp en peniques). */
fun aEuros(precio: Double, moneda: String, eurUsd: Double?): Double? = when (moneda.uppercase()) {
    "EUR", "" -> precio
    "USD" -> eurUsd?.takeIf { it > 0 }?.let { precio / it }
    else -> null
}

fun resumenCartera(cfg: ConfigPanel, m: InfoMercados): ResumenCartera {
    val eurUsd = m.indices.firstOrNull { it.simbolo == "EURUSD=X" }?.precio
    val cartera = posicionesDe(cfg)
    val posiciones = cartera.associateBy { it.simbolo }
    val simbolos = if (cartera.isNotEmpty()) cartera.map { it.simbolo } else m.directo.keys.toList()
    val filas = simbolos.mapNotNull { s ->
        val i = m.directo[s]
        val p = posiciones[s]
        if (i == null && p == null) return@mapNotNull null
        val precioEur = i?.let { aEuros(it.precio, it.moneda, eurUsd) }
        val previoEur = i?.let { aEuros(it.cierreAnterior, it.moneda, eurUsd) }
        val valor = if (p != null && precioEur != null) p.cantidad * precioEur else null
        FilaCartera(
            s, p?.nombre?.ifBlank { null } ?: i?.nombre ?: s, i?.precio, i?.moneda.orEmpty(), i?.cambioPct, i?.puntos.orEmpty(), i?.cierreAnterior,
            valor, p?.invertidoEur?.takeIf { it > 0 },
            if (p != null && precioEur != null && previoEur != null) p.cantidad * (precioEur - previoEur) else null
        )
    }
    val conValor = filas.filter { it.valorEur != null }
    return ResumenCartera(
        filas,
        conValor.takeIf { it.isNotEmpty() }?.sumOf { it.valorEur!! },
        conValor.mapNotNull { it.invertidoEur }.takeIf { it.isNotEmpty() }?.sum(),
        conValor.mapNotNull { it.diaEur }.takeIf { it.isNotEmpty() }?.sum()
    )
}

// ---------------------------------------------------------------- Para leer de un vistazo (tablet y móvil)

private val VACIAS = setOf("de", "del", "la", "el", "los", "las", "en", "por", "con", "y", "a", "al", "que", "un", "una", "para", "tras", "su", "sus", "se", "e", "o", "u", "lo", "como", "sobre", "ante", "sin")

/**
 * Qué ha pasado, en 5 palabras como mucho. Si finanzas_app ya lo da (short_es) se usa tal cual; si no,
 * se saca de su resumen: la primera frase, sin el nombre de la empresa, cortada donde tiene sentido.
 */
fun queHaPasado(n: NoticiaMercado, nombres: List<String> = emptyList(), max: Int = 5): String {
    if (n.corto.isNotBlank()) return n.corto.trim().trimEnd('.')
    var t = n.titulo.trim()
    // Primera frase o primera parte
    // Fuera el nombre de la empresa y el ticker, que ya se ven al lado
    val quitar = (nombres + n.valores + n.valores.map { it.substringBefore('.') }).flatMap { listOf(it) + it.split(" ").filter { w -> w.length > 3 } }.filter { it.length >= 2 }
    fun limpia(frase: String) = frase.split(Regex("\\s+")).filter { it.isNotBlank() }
        .filterNot { w -> val l = w.trim(',', '\'', '"', '«', '»').lowercase(); quitar.any { it.lowercase() == l || it.lowercase().startsWith(l) && l.length > 3 } }
    // La primera parte con algo de contenido (si la primera es solo «Inditex:», la siguiente)
    val partes = t.split(Regex("[.;:(]|, | — | - ")).map { it.trim() }.filter { it.isNotBlank() }
    var palabras = partes.map { limpia(it) }.firstOrNull { it.size >= 2 } ?: limpia(t)
    val relleno = VACIAS + setOf("rumores", "según", "fuentes")
    while (palabras.size > 2 && palabras.first().lowercase() in relleno) palabras = palabras.drop(1)
    var r = palabras.take(max)
    while (r.size > 1 && r.last().lowercase().trim(',') in VACIAS) r = r.dropLast(1)
    return r.joinToString(" ").trim(',', ' ').replaceFirstChar { it.uppercase() }
}

/** Bueno, malo o neutro para la acción: el sentimiento de finanzas_app (o, si no lo hay, palabras del resumen). */
fun efectoNoticia(n: NoticiaMercado): Int {
    n.sentimiento?.let { return when { it >= 0.15 -> 1; it <= -0.15 -> -1; else -> 0 } }
    val t = n.titulo.lowercase()
    val bueno = listOf("sube", "dispara", "récord", "supera", "mejora", "eleva", "aprueba", "gana", "crece", "acuerdo", "compra", "alza", "rebota", "beneficio")
    val malo = listOf("cae", "baja", "desplom", "recorta", "rebaja", "pérdida", "demanda", "investiga", "multa", "retrasa", "hunde", "aranc", "restric", "dimite", "despid", "peor")
    val b = bueno.count { it in t }; val m = malo.count { it in t }
    return when { b > m -> 1; m > b -> -1; else -> 0 }
}

/** Algo de lo que estar pendiente, ya con la fecha dicha como se dice: hoy, mañana, el jueves, el 12 ene. */
data class Pendiente(val cuando: String, val texto: String, val icono: String, val dias: Long?)

fun pendientes(f: ResumenFinanzas?, hoy: java.time.LocalDate = java.time.LocalDate.now(), max: Int = 5): List<Pendiente> {
    if (f == null) return emptyList()
    val es = java.util.Locale.forLanguageTag("es-ES")
    val res = mutableListOf<Pendiente>()
    f.eventos.forEach { ev ->
        val d = runCatching { java.time.LocalDate.parse(ev.fecha.take(10)) }.getOrNull()
        val dias = d?.let { java.time.temporal.ChronoUnit.DAYS.between(hoy, it) }
        val cuando = when {
            dias == null -> ""
            dias < 0L -> return@forEach
            dias == 0L -> "Hoy"
            dias == 1L -> "Mañana"
            dias < 7L -> d.format(java.time.format.DateTimeFormatter.ofPattern("EEEE", es)).replaceFirstChar { it.uppercase() }
            else -> d.format(java.time.format.DateTimeFormatter.ofPattern("d MMM", es))
        }
        res += Pendiente(cuando, ev.texto, ev.icono, dias)
    }
    // Lo que el resumen de la mañana dice que hay que vigilar (solo si es de hoy)
    if (f.fecha == hoy.toString()) f.atencion.forEach { res += Pendiente("", it, "👀", null) }
    return res.distinctBy { it.texto.lowercase().take(40) }
        .sortedWith(compareBy<Pendiente> { it.dias ?: 3L })
        .take(max)
}

/**
 * Cómo ha ido tu cartera a lo largo del día, en euros respecto al cierre de ayer: una sola línea con
 * todas tus acciones juntas (cada una pesa lo que vale tu posición). Si no hay cantidades, el % medio.
 * Devuelve los puntos (cada 5 min) y si son euros (true) o % (false).
 */
fun serieCartera(cfg: ConfigPanel, m: InfoMercados): Pair<List<Double>, Boolean> {
    val eurUsd = m.indices.firstOrNull { it.simbolo == "EURUSD=X" }?.precio
    val pos = posicionesDe(cfg).associateBy { it.simbolo }
    val series = m.directo.values.filter { it.tiempos.size == it.puntos.size && it.puntos.size >= 2 }
    if (series.isEmpty()) return emptyList<Double>() to false
    val conCantidad = series.all { pos[it.simbolo] != null && aEuros(1.0, it.moneda, eurUsd) != null }
    // Solo la sesión más reciente de cada una (Yahoo puede traer el día anterior en algunas horas)
    val t0 = series.minOf { it.tiempos.first() }
    val t1 = series.maxOf { it.tiempos.last() }
    val paso = 300L
    val n = ((t1 - t0) / paso).toInt() + 1
    if (n < 2 || n > 400) return emptyList<Double>() to false
    val total = DoubleArray(n)
    series.forEach { s ->
        var j = 0
        for (k in 0 until n) {
            val t = t0 + k * paso
            while (j + 1 < s.tiempos.size && s.tiempos[j + 1] <= t) j++
            val precio = if (t < s.tiempos.first()) s.cierreAnterior else s.puntos[j]
            val v = if (conCantidad) {
                val q = pos[s.simbolo]!!.cantidad
                (aEuros(precio, s.moneda, eurUsd)!! - aEuros(s.cierreAnterior, s.moneda, eurUsd)!!) * q
            } else (precio - s.cierreAnterior) / s.cierreAnterior * 100 / series.size
            total[k] += v
        }
    }
    return total.toList() to conCantidad
}

// ---------------------------------------------------------------- Nombres cortos

/** Nombres por los que se conoce a las empresas más habituales (en vez del nombre legal largo). */
private val CONOCIDOS = mapOf(
    "industria de diseño textil" to "Inditex", "banco santander" to "Santander", "banco bilbao vizcaya argentaria" to "BBVA",
    "alphabet" to "Google", "meta platforms" to "Meta", "taiwan semiconductor manufacturing" to "TSMC",
    "international business machines" to "IBM", "advanced micro devices" to "AMD", "berkshire hathaway" to "Berkshire",
    "iberdrola" to "Iberdrola", "telefónica" to "Telefónica", "repsol" to "Repsol", "amadeus it" to "Amadeus"
)

fun nombreCorto(n: String): String {
    val base = nombreLimpio(n)
    return CONOCIDOS.entries.firstOrNull { base.lowercase().startsWith(it.key) }?.value ?: base
}

/** Nombre de un fondo sin la coletilla (Index Fund EUR Acc, AE-C…). */
fun nombreFondo(n: String): String = n
    .replace(Regex("(?i)\\b(index|fund|fondo|fi|eur|usd|acc|dist|inc|hedged|class|clase|ucits|etf)\\b\\.?"), "")
    .replace(Regex("\\b[A-Z]{1,2}-?[A-Z]?\\b$"), "")
    .replace(Regex("\\s+"), " ").trim().trimEnd('-', ',', '.').ifBlank { n }

fun nombreLimpio(n: String): String = n
    .replace(Regex("(?i)[,.]?\\s+(corporation|corp\\.?|incorporated|inc\\.?|holdings?|group|plc|s\\.?a\\.?|n\\.?v\\.?|ag|se|ltd\\.?|co\\.?|class [a-z]|company)\\b\\.?"), "")
    .replace(Regex("\\s+"), " ").trim().trimEnd(',', '.').ifBlank { n }


/** Nombre corto y reconocible de una acción a partir de su símbolo (lo que pusiste, finanzas_app o Yahoo). */
fun nombreAccion(sim: String, cfg: ConfigPanel, m: InfoMercados?): String {
    val n = posicionesDe(cfg).firstOrNull { it.simbolo == sim }?.nombre?.takeIf { it.isNotBlank() }
        ?: m?.finanzas?.analisis?.get(sim)?.nombre
        ?: m?.finanzas?.valores?.firstOrNull { it.simbolo == sim }?.nombre
        ?: m?.directo?.get(sim)?.nombre
        ?: sim
    return nombreCorto(n)
}

/** Un titular listo para leer medio dormido: de quién, qué ha pasado (≤5 palabras) y si es bueno o malo. */
data class TitularCorto(val quien: String, val que: String, val efecto: Int, val noticia: NoticiaMercado)

fun titularesCortos(cfg: ConfigPanel, m: InfoMercados?, max: Int = 5): List<TitularCorto> =
    m?.finanzas?.noticias.orEmpty().take(max).map { n ->
        val sim = n.valores.firstOrNull()
        val quien = sim?.let { nombreAccion(it, cfg, m) } ?: "Mercado"
        val largo = sim?.let { s -> posicionesDe(cfg).firstOrNull { it.simbolo == s }?.nombre }.orEmpty()
        TitularCorto(quien, queHaPasado(n, listOf(quien, largo, nombreLimpio(largo)).filter { it.isNotBlank() }), efectoNoticia(n), n)
    }
