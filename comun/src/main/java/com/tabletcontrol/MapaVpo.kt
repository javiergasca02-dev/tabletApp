package com.tabletcontrol

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.tabletcontrol.comun.Lugar
import com.tabletcontrol.datos.PuntoVpo
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.tan

/**
 * Mapa de las VPO, igual que el widget de la app VPO Madrid: teselas de OpenStreetMap (guardadas 30 días)
 * y una marca por promoción: NEW (rojo), 🔑 a la venta (verde), 🏗 en obra (naranja), prevista (azul).
 */
object MapaVpo {
    private const val TESELA = 256

    enum class Marca { NUEVA, VENTA, OBRAS, PREVISTA, OTRA }

    fun marca(p: PuntoVpo, nuevas: Set<String>): Marca = when {
        p.id in nuevas -> Marca.NUEVA
        p.solicitable || p.estado == "EN_VENTA" || p.estado == "INSCRIPCION_ABIERTA" -> Marca.VENTA
        p.estado == "EN_CONSTRUCCION" -> Marca.OBRAS
        p.estado == "PREVISTA" -> Marca.PREVISTA
        else -> Marca.OTRA
    }

    private fun pxX(lon: Double, z: Int) = (lon + 180.0) / 360.0 * TESELA * (1 shl z)
    private fun pxY(lat: Double, z: Int): Double {
        val r = Math.toRadians(lat)
        return (1.0 - ln(tan(r) + 1.0 / cos(r)) / PI) / 2.0 * TESELA * (1 shl z)
    }

    /**
     * Los puntos que marcan el encuadre: las que se pueden comprar (nuevas, a la venta y en obra),
     * sin las que quedan muy lejos del resto (así el mapa no se hace enorme por una sola promoción).
     */
    fun encuadre(proms: List<PuntoVpo>, nuevas: Set<String>): List<PuntoVpo> {
        val utiles = proms.filter { marca(it, nuevas) in setOf(Marca.NUEVA, Marca.VENTA, Marca.OBRAS) }.ifEmpty { proms }
        if (utiles.size < 4) return utiles
        val mLat = utiles.map { it.lat }.sorted()[utiles.size / 2]
        val mLon = utiles.map { it.lon }.sorted()[utiles.size / 2]
        fun d(p: PuntoVpo) = Math.hypot(p.lat - mLat, (p.lon - mLon) * 0.77)
        val mediana = utiles.map { d(it) }.sorted()[utiles.size / 2].coerceAtLeast(0.01)
        return utiles.filter { d(it) <= mediana * 3.2 || marca(it, nuevas) == Marca.NUEVA }.ifEmpty { utiles }
    }

    /** Alto/ancho que le va al mapa para que enseñe justo la zona con viviendas (entre 0,45 y 1,2). */
    fun proporcion(proms: List<PuntoVpo>, nuevas: Set<String>): Float {
        val e = encuadre(proms, nuevas)
        if (e.size < 2) return 0.7f
        val dx = pxX(e.maxOf { it.lon }, 10) - pxX(e.minOf { it.lon }, 10)
        val dy = pxY(e.minOf { it.lat }, 10) - pxY(e.maxOf { it.lat }, 10)
        if (dx <= 0) return 1.2f
        // Con margen para las etiquetas
        return ((dy + 0.12 * dx + 30) / (dx * 1.12 + 30)).toFloat().coerceIn(0.45f, 1.2f)
    }

    /** Dibuja el mapa en un bitmap de [ancho]×[alto] px ([k] = px por dp). Se llama fuera del hilo principal. */
    fun dibujar(context: Context, proms: List<PuntoVpo>, casa: Lugar, nuevas: Set<String>, ancho: Int, alto: Int, k: Double): Bitmap {
        fun dp(v: Double) = (v * k).toFloat()
        val margen = dp(26.0)
        val utilAncho = ancho - 2 * margen
        val utilAlto = alto - 2 * margen
        val marco = encuadre(proms, nuevas)
        val lats = marco.map { it.lat }.ifEmpty { listOf(casa.lat) }
        val lons = marco.map { it.lon }.ifEmpty { listOf(casa.lon) }
        val minLat = lats.min(); val maxLat = lats.max(); val minLon = lons.min(); val maxLon = lons.max()
        val dx0 = pxX(maxLon, 0) - pxX(minLon, 0)
        val dy0 = pxY(minLat, 0) - pxY(maxLat, 0)
        val zx = if (dx0 > 0) ln(utilAncho / dx0) / ln(2.0) else 13.0
        val zy = if (dy0 > 0) ln(utilAlto / dy0) / ln(2.0) else 13.0
        val zf = minOf(zx, zy, 14.0).coerceAtLeast(8.0)
        val z = kotlin.math.ceil(zf).toInt()
        val escala = Math.pow(2.0, zf - z)
        val cx = (pxX(minLon, z) + pxX(maxLon, z)) / 2
        val cy = (pxY(minLat, z) + pxY(maxLat, z)) / 2
        fun bx(px: Double) = ((px - cx) * escala + ancho / 2.0).toFloat()
        fun by(py: Double) = ((py - cy) * escala + alto / 2.0).toFloat()

        val bmp = Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(232, 232, 228))
        val gx0 = cx - (ancho / 2.0) / escala; val gx1 = cx + (ancho / 2.0) / escala
        val gy0 = cy - (alto / 2.0) / escala; val gy1 = cy + (alto / 2.0) / escala
        val pTesela = Paint(Paint.FILTER_BITMAP_FLAG)
        for (tx in floor(gx0 / TESELA).toInt()..floor(gx1 / TESELA).toInt()) {
            for (ty in floor(gy0 / TESELA).toInt()..floor(gy1 / TESELA).toInt()) {
                val t = tesela(context, z, tx, ty) ?: continue
                val l = bx(tx * TESELA.toDouble()); val tp = by(ty * TESELA.toDouble())
                val r = bx((tx + 1) * TESELA.toDouble()); val b = by((ty + 1) * TESELA.toDouble())
                canvas.drawBitmap(t, null, RectF(l, tp, r + 0.5f, b + 0.5f), pTesela)
            }
        }

        val pFondo = Paint(Paint.ANTI_ALIAS_FLAG)
        val pBorde = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = dp(1.3); color = Color.WHITE }
        val pTexto = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = dp(12.0); typeface = Typeface.DEFAULT_BOLD }
        val medio = dp(9.0)
        // Las que caen casi en el mismo sitio se juntan en una sola marca con el número (si no, no se lee nada)
        data class Grupo(var x: Float, var y: Float, val puntos: MutableList<PuntoVpo>)
        val grupos = mutableListOf<Grupo>()
        val junta = dp(26.0)
        proms.sortedWith(compareBy<PuntoVpo> { marca(it, nuevas).ordinal }).forEach { p ->
            val x = bx(pxX(p.lon, z)); val y = by(pxY(p.lat, z))
            val g = grupos.firstOrNull { Math.hypot((it.x - x).toDouble(), (it.y - y).toDouble()) < junta }
            if (g == null) grupos += Grupo(x, y, mutableListOf(p))
            else { g.puntos += p; g.x = (g.x * (g.puntos.size - 1) + x) / g.puntos.size; g.y = (g.y * (g.puntos.size - 1) + y) / g.puntos.size }
        }
        fun colorDe(m: Marca) = when (m) {
            Marca.NUEVA -> Color.rgb(211, 47, 47)
            Marca.VENTA -> Color.rgb(46, 125, 50)
            Marca.OBRAS -> Color.rgb(239, 108, 0)
            Marca.PREVISTA -> Color.rgb(21, 101, 192)
            Marca.OTRA -> Color.rgb(117, 117, 117)
        }
        grupos.sortedByDescending { g -> g.puntos.minOf { marca(it, nuevas).ordinal } }.forEach { g ->
            val x = g.x; val y = g.y
            val m = g.puntos.minOf { marca(it, nuevas).ordinal }.let { Marca.values()[it] }
            pFondo.color = colorDe(m)
            if (g.puntos.size > 1) {
                // Grupo: círculo con cuántas hay (y NEW si alguna es nueva)
                val txt = (if (m == Marca.NUEVA) "NEW " else when (m) { Marca.VENTA -> "🔑"; Marca.OBRAS -> "🏗"; else -> "" }) + g.puntos.size
                val w = maxOf(dp(24.0), pTexto.measureText(txt) + dp(12.0))
                val r = RectF(x - w / 2, y - dp(11.0), x + w / 2, y + dp(11.0))
                canvas.drawRoundRect(r, dp(11.0), dp(11.0), pFondo)
                canvas.drawRoundRect(r, dp(11.0), dp(11.0), pBorde)
                canvas.drawText(txt, x - pTexto.measureText(txt) / 2, y + dp(4.3), pTexto)
                return@forEach
            }
            val p = g.puntos.first()
            val precio = p.precio?.let { "${(it / 1000).roundToInt()}k" }
            val etiqueta = when (m) {
                Marca.NUEVA -> "NEW" + (precio?.let { " $it" } ?: "")
                Marca.VENTA -> "🔑 " + (precio ?: "")
                Marca.OBRAS -> "🏗 " + (precio ?: "")
                else -> precio ?: ""
            }.trim()
            if (etiqueta.isEmpty()) {
                canvas.drawCircle(x, y, dp(6.0), pFondo)
                canvas.drawCircle(x, y, dp(6.0), pBorde)
            } else {
                val w = pTexto.measureText(etiqueta) + dp(9.0)
                val r = RectF(x - w / 2, y - medio, x + w / 2, y + medio)
                canvas.drawRoundRect(r, dp(6.0), dp(6.0), pFondo)
                canvas.drawRoundRect(r, dp(6.0), dp(6.0), pBorde)
                canvas.drawText(etiqueta, r.left + dp(4.5), y + dp(4.3), pTexto)
            }
        }
        // Casa
        val hx = bx(pxX(casa.lon, z)); val hy = by(pxY(casa.lat, z))
        if (hx in 0f..ancho.toFloat() && hy in 0f..alto.toFloat()) {
            pFondo.color = Color.rgb(255, 193, 7)
            canvas.drawCircle(hx, hy, dp(10.0), pFondo)
            canvas.drawCircle(hx, hy, dp(10.0), pBorde)
            canvas.drawText("🏠", hx - dp(7.5), hy + dp(5.0), Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = dp(14.0) })
        }
        return bmp
    }

    /** Tesela de OpenStreetMap: de la tablet si tiene menos de 30 días; si no, de internet. */
    private fun tesela(context: Context, z: Int, x: Int, y: Int): Bitmap? {
        val n = 1 shl z
        if (y < 0 || y >= n) return null
        val xx = ((x % n) + n) % n
        val dir = File(context.cacheDir, "teselas").apply { mkdirs() }
        val f = File(dir, "${z}_${xx}_$y.png")
        if (!f.exists() || System.currentTimeMillis() - f.lastModified() > 30L * 24 * 3600 * 1000) {
            try {
                val con = URL("https://tile.openstreetmap.org/$z/$xx/$y.png").openConnection() as HttpURLConnection
                con.connectTimeout = 8000; con.readTimeout = 15000
                con.setRequestProperty("User-Agent", "${context.packageName} (panel personal VPO Madrid)")
                if (con.responseCode == 200) con.inputStream.use { inp -> f.outputStream().use { inp.copyTo(it) } }
                con.disconnect()
            } catch (_: Exception) {
            }
        }
        return if (f.exists()) BitmapFactory.decodeFile(f.path) else null
    }
}
