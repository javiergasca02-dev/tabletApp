package com.tabletcontrol.datos

import android.util.Base64
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

// Mercados:
//  1) Índices y futuros con Yahoo Finance (público, sin clave), como finanzas_app.
//  2) Si pones tu clave de finanzas_app (FINANZAS_KEY) en el móvil, se lee tu resumen matinal
//     cifrado del repositorio (rama data, latest.enc.json) y la estimación de tus fondos.

data class Indice(
    val simbolo: String,
    val nombre: String,
    val precio: Double,
    val cambioPct: Double,
    /** Puntos del día para un minigráfico. */
    val puntos: List<Double>
)

data class FondoHoy(val nombre: String, val cambioPct: Double?, val suben: List<String>, val bajan: List<String>)

data class ResumenFinanzas(
    val titular: String,
    val mercado: String,
    val cartera: List<String>,
    val agenda: List<String>,
    val atencion: List<String>,
    val fondos: List<FondoHoy>,
    val fecha: String
)

data class InfoMercados(val indices: List<Indice>, val finanzas: ResumenFinanzas?, val errorFinanzas: String?)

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

private fun indice(sim: String, nombre: String): Indice? {
    val s = URLEncoder.encode(sim, "UTF-8")
    for (host in listOf("query1", "query2")) {
        val txt = runCatching {
            Http.get(
                "https://$host.finance.yahoo.com/v8/finance/chart/$s?range=1d&interval=15m",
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
        return Indice(sim, nombre, precio, (precio - previo) / previo * 100, puntos)
    }
    return null
}

// ---- Resumen cifrado de finanzas_app (AES-256-GCM, clave PBKDF2-SHA256, mismo formato que su backend) ----

private val claves = HashMap<String, ByteArray>()

/**
 * PBKDF2-HMAC-SHA256 hecho a mano: Android 7 (la tablet) no trae "PBKDF2WithHmacSHA256"
 * (llegó en Android 8). Una sola vuelta de bloque porque la clave AES-256 mide 32 bytes = 1 bloque SHA-256.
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
    // PBKDF2 con 200.000 vueltas tarda unos segundos en la tablet: se recuerda la clave
    val clave = claves.getOrPut(id) { pbkdf2Sha256(frase, sal, iter) }
    val c = Cipher.getInstance("AES/GCM/NoPadding")
    c.init(Cipher.DECRYPT_MODE, SecretKeySpec(clave, "AES"), GCMParameterSpec(128, iv))
    return String(c.doFinal(ct), Charsets.UTF_8)
}

private fun lista(o: JSONObject?, clave: String): List<String> {
    val a = o?.optJSONArray(clave) ?: return emptyList()
    return (0 until a.length()).mapNotNull { i ->
        val x = a.opt(i)
        when (x) {
            is JSONObject -> listOf(x.optString("accion"), x.optString("texto")).filter { it.isNotBlank() }.joinToString(": ")
            is String -> x
            else -> null
        }?.takeIf { it.isNotBlank() }
    }
}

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
            FondoHoy(
                x.optString("name", k),
                x.optDouble("estimated_change_pct", Double.NaN).takeIf { !it.isNaN() }
                    ?: x.optDouble("nav_change_pct", Double.NaN).takeIf { !it.isNaN() },
                nombres("contributors_pos"), nombres("contributors_neg")
            )
        }.toList()
    } ?: emptyList()
    return ResumenFinanzas(
        titular = m?.optString("titular").orEmpty(),
        mercado = m?.optString("mercado").orEmpty(),
        cartera = lista(m, "cartera"),
        agenda = lista(m, "agenda"),
        atencion = lista(m, "atencion"),
        fondos = fondos,
        fecha = m?.optString("date").orEmpty()
    )
}

suspend fun cargarMercados(cfg: ConfigPanel): InfoMercados = withContext(Dispatchers.IO) {
    val indices = INDICES.mapNotNull { (s, n) -> runCatching { indice(s, n) }.getOrNull() }
    var error: String? = null
    val fin = if (cfg.claveFinanzas.isBlank()) null else try {
        finanzas(cfg)
    } catch (e: javax.crypto.AEADBadTagException) {
        error = "La clave de finanzas no es correcta"; null
    } catch (e: Exception) {
        error = "Resumen de finanzas no disponible (${e.message?.take(60)})"; null
    }
    if (indices.isEmpty() && fin == null) error("Sin datos de mercados")
    InfoMercados(indices, fin, error)
}
