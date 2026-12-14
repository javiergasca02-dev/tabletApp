package com.tabletcontrol.movil

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.Posicion
import com.tabletcontrol.datos.*
import com.tabletcontrol.movil.ui.AccionesHoy
import com.tabletcontrol.movil.ui.PantallaHoy
import com.tabletcontrol.movil.ui.TemaPanel
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/** Capturas del móvil (pantalla Hoy entera, muy alta para que se vea todo) con datos reales y de ejemplo. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h3400dp-hdpi")
class Capturas {
    @get:Rule val r = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun guardar(nombre: String) {
        var bmp: Bitmap? = null
        r.activity.runOnUiThread {
            val v = r.activity.window.decorView
            bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(android.graphics.Canvas(it)) }
        }
        val dir = File(System.getProperty("capturas.dir") ?: "build/capturas").apply { mkdirs() }
        File(dir, "$nombre.png").outputStream().use { bmp!!.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun esperar() { repeat(25) { r.mainClock.advanceTimeBy(400); Thread.sleep(250) } }

    private fun hoy(nombre: String, oscuro: Boolean) {
        val (cfg, datos) = ejemplo
        r.mainClock.autoAdvance = false
        val tablet = JSONObject().put("visto", System.currentTimeMillis() - 30_000).put("bateria", 80).put("configVersion", cfg.version)
        r.setContent { TemaPanel(oscuro) { androidx.compose.material3.Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.background) { PantallaHoy(cfg, datos, false, tablet, "", AccionesHoy({}, {}, {}, {})) } } }
        esperar(); guardar(nombre)
    }

    @Test fun hoyClaro() = hoy("movil_hoy_claro", false)
    @Test fun hoyOscuro() = hoy("movil_hoy_oscuro", true)

    @Test fun cartera() {
        val (cfg, datos) = ejemplo
        val conOps = cfg.copy(operaciones = listOf(
            com.tabletcontrol.comun.Operacion("1", "2025-03-10", "NVDA", "NVIDIA", true, 30.0, 2900.0, ""),
            com.tabletcontrol.comun.Operacion("2", "2026-06-02", "NVDA", "NVIDIA", false, 5.0, 820.0, ""),
            com.tabletcontrol.comun.Operacion("3", "2025-09-15", "SAN.MC", "Banco Santander", true, 400.0, 1500.0, "")
        ))
        r.mainClock.autoAdvance = false
        r.setContent { TemaPanel(false) { androidx.compose.material3.Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.background) {
            com.tabletcontrol.movil.ui.PantallaCartera(conOps, {}, datos, androidx.compose.ui.Modifier)
        } } }
        esperar(); guardar("movil_cartera")
    }

    private val ejemplo by lazy { datos() }

    private fun datos(): Pair<ConfigPanel, Datos> = runBlocking {
        val cfg = ConfigPanel(nombre = "Pedro", version = 5L, cartera = listOf(
            Posicion("NVDA", "NVIDIA Corporation", 25.0, 2400.0),
            Posicion("MSFT", "Microsoft Corporation", 6.0, 2100.0),
            Posicion("ASML", "ASML Holding N.V.", 2.0, 1350.0),
            Posicion("SAN.MC", "Banco Santander, S.A.", 400.0, 1500.0),
            Posicion("ITX.MC", "Industria de Diseño Textil, S.A.", 30.0, 1250.0)
        ))
        val tiempo = intentar(Seccion<InfoTiempo>()) { cargarTiempo(cfg) }
        val vistas = object : VistasVpo {
            override fun vpoVistas() = emptyMap<String, Long>()
            override fun guardarVpoVistas(m: Map<String, Long>) {}
        }
        val vpo = intentar(Seccion<InfoVpo>()) { cargarVpo(cfg, vistas) }
        val rnd = java.util.Random(7)
        val inicio = LocalDate.now().atTime(9, 0).atZone(java.time.ZoneId.systemDefault()).toEpochSecond()
        fun serie(sim: String, previo: Double, deriva: Double, moneda: String): Indice {
            var p = previo
            val ts = (0 until 26).map { inicio + it * 300L }
            val pts = ts.map { p *= 1 + deriva / 26 + rnd.nextGaussian() * 0.002; p }
            return Indice(sim, sim, pts.last(), (pts.last() - previo) / previo * 100, pts, previo, moneda, ts)
        }
        val directo = mapOf("NVDA" to serie("NVDA", 176.0, 0.018, "USD"), "MSFT" to serie("MSFT", 470.0, 0.004, "USD"),
            "ASML" to serie("ASML", 690.0, -0.025, "USD"), "SAN.MC" to serie("SAN.MC", 4.6, 0.011, "EUR"), "ITX.MC" to serie("ITX.MC", 49.0, -0.008, "EUR"))
        val ind = listOf(Indice("EURUSD=X", "Euro/dólar", 1.08, 0.1, listOf(1.079, 1.08), 1.079, "USD"),
            Indice("^GSPC", "S&P 500", 6100.0, 0.4, emptyList(), 6075.0, "USD"), Indice("^IBEX", "IBEX 35", 12100.0, -0.2, emptyList(), 12124.0, "EUR"))
        val hoy = LocalDate.now()
        val fin = ResumenFinanzas("Las tecnológicas tiran del mercado", "", emptyList(), emptyList(),
            listOf("Si NVIDIA baja de 170 $, ojo: es su soporte"),
            listOf(FondoHoy("Vanguard Global Stock Index Fund EUR Acc", 0.42, emptyList(), emptyList(), "", "", emptyList()),
                FondoHoy("Fidelity MSCI Emerging Markets Index", -0.31, emptyList(), emptyList(), "", "", emptyList())),
            emptyList(), hoy.toString(), java.time.OffsetDateTime.now().minusMinutes(40).toString(),
            noticias = listOf(
                NoticiaMercado("Nvidia firma un acuerdo de chips con Arabia Saudí por 5.000 millones de dólares", listOf("NVDA"), "alto", false, "", id = "1", sentimiento = 0.7, porque = "Más ventas de chips para centros de datos"),
                NoticiaMercado("ASML cae por las nuevas restricciones de exportación a China", listOf("ASML"), "alto", false, "", id = "2", sentimiento = -0.6),
                NoticiaMercado("La Reserva Federal mantiene los tipos y avisa de una inflación persistente", emptyList(), "medio", false, "", id = "4", sentimiento = -0.2)
            ),
            eventos = listOf(EventoMercado(hoy.toString(), "La Fed decide los tipos de interés (20:00)", "🏦"),
                EventoMercado(hoy.plusDays(1).toString(), "Inditex presenta resultados", "📅")))
        val merc = Seccion(InfoMercados(ind, fin, null, directo, null), null, System.currentTimeMillis())
        cfg to Datos(tiempo = tiempo, vpo = vpo, mercados = merc)
    }
}
