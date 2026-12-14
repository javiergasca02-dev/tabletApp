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
    val cierreAnterior: Double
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

/** Noticia importante de tu resumen de finanzas_app (impacto alto o medio). */
data class NoticiaMercado(val titulo: String, val valores: List<String>, val impacto: String, val sinConfirmar: Boolean, val publicada: String)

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
    val noticias: List<NoticiaMercado> = emptyList()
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
        val puntos = if (cierres == null) emptyList() else
            (0 until cierres.length()).mapNotNull { i -> cierres.optDouble(i, Double.NaN).takeIf { !it.isNaN() } }
        return Indice(sim, nombre, precio, (precio - previo) / previo * 100, puntos, previo)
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

private fun finanzas(cfg: ConfigPanel): ResumenFinanzas {
    val sobre = Http.get("https://raw.githubusercontent.com/${cfg.repoFinanzas}/data/latest.enc.json?t=${System.currentTimeMillis() / 600_000}", 20_000)
    val o = JSONObject(descifrar(sobre, cfg.claveFinanzas))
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
                .take(6)
                .map { n ->
                    NoticiaMercado(
                        (n.optString("summary_es").takeIf { it.isNotBlank() && it != "null" } ?: n.optString("title")).take(160),
                        n.optJSONArray("tickers")?.let { t -> (0 until t.length()).map { t.optString(it) } }.orEmpty(),
                        n.optString("impact"),
                        n.optString("warning_es").let { it.isNotBlank() && it != "null" },
                        n.optString("published")
                    )
                }
        }.orEmpty()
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
    val fin = if (cfg.claveFinanzas.isBlank()) null else try {
        finanzas(cfg)
    } catch (e: javax.crypto.AEADBadTagException) {
        error = "La clave de finanzas no es correcta"; null
    } catch (e: Exception) {
        error = "Tu resumen de finanzas no está disponible ahora"; null
    }
    // Tus valores a lo largo del día (la sesión de hoy, o la última si está cerrado), máximo 8 para no tardar
    val directo = fin?.valores?.take(8)?.mapNotNull { v -> runCatching { indice(v.simbolo, v.nombre) }.getOrNull()?.let { v.simbolo to it } }?.toMap()
        ?: emptyMap()
    val nvda = runCatching { indice("NVDA", "NVIDIA", "5d", "30m") }.getOrNull()
    if (indices.isEmpty() && fin == null) error("Sin datos de mercados")
    InfoMercados(indices, fin, error, directo, nvda)
}
