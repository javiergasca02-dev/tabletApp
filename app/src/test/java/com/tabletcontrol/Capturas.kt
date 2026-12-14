package com.tabletcontrol

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.EstadoAlarma
import com.tabletcontrol.comun.Posicion
import com.tabletcontrol.datos.*
import com.tabletcontrol.ui.PantallaDia
import com.tabletcontrol.ui.PantallaNocheV3
import com.tabletcontrol.ui.Tema
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Capturas de la tablet con datos reales (tiempo, VPO, bolsa) y un resumen de finanzas de ejemplo.
 * Las genera GitHub Actions (flujo «Capturas») y las deja en la rama «capturas» para revisar el diseño.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1024dp-h740dp-land-mdpi")
class Capturas {
    @get:Rule val r = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun guardar(nombre: String) {
        // Se dibuja la vista directamente (captureToImage espera a que todo esté quieto y las animaciones no paran)
        var bmp: Bitmap? = null
        r.activity.runOnUiThread {
            val v = r.activity.window.decorView
            bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(android.graphics.Canvas(it)) }
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val b = bmp!!
        val dir = File(System.getProperty("capturas.dir") ?: "build/capturas").apply { mkdirs() }
        File(dir, "$nombre.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun esperar() {
        // Deja que el mapa (hilo aparte) se dibuje y las animaciones avancen
        repeat(25) { r.mainClock.advanceTimeBy(400); Thread.sleep(250) }
    }

    @Test fun tablet() {
        val e = Ejemplo.estado()
        r.mainClock.autoAdvance = false
        var cual by androidx.compose.runtime.mutableStateOf(0)
        r.setContent {
            Box(Modifier.fillMaxSize()) {
                val hoy = LocalDate.now()
                when (cual) {
                    0 -> { Tema.claro = false; PantallaDia(e, hoy.atTime(11, 5), System.currentTimeMillis(), {}, {}, {}, EstadoCasa()) }
                    1 -> { Tema.claro = true; PantallaDia(e, hoy.atTime(11, 5), System.currentTimeMillis(), {}, {}, {}, EstadoCasa()) }
                    else -> { Tema.claro = false; PantallaNocheV3(e, hoy.atTime(22, 30), System.currentTimeMillis(), {}, EstadoCasa(), {}) }
                }
            }
        }
        esperar(); guardar("tablet_dia_oscuro")
        cual = 1; esperar(); guardar("tablet_dia_claro")
        cual = 2; esperar(); guardar("tablet_noche")
    }
}

/** Datos de ejemplo: lo real (tiempo, VPO, cotizaciones) se descarga; tu cartera y el resumen de finanzas son inventados. */
object Ejemplo {
    fun estado(): PanelEstado = runBlocking {
        val cfg = ConfigPanel(nombre = "Pedro").let {
            it.copy(cartera = listOf(
                Posicion("NVDA", "NVIDIA Corporation", 25.0, 2400.0),
                Posicion("MSFT", "Microsoft Corporation", 6.0, 2100.0),
                Posicion("ASML", "ASML Holding N.V.", 2.0, 1350.0),
                Posicion("SAN.MC", "Banco Santander, S.A.", 400.0, 1500.0),
                Posicion("ITX.MC", "Industria de Diseño Textil, S.A.", 30.0, 1250.0),
                Posicion("GOOGL", "Alphabet Inc. Class A", 8.0, 1100.0)
            ), version = 5L)
        }
        val tiempo = intentar(Seccion<InfoTiempo>()) { cargarTiempo(cfg) }
        val vistas = object : VistasVpo {
            override fun vpoVistas() = emptyMap<String, Long>()
            override fun guardarVpoVistas(m: Map<String, Long>) {}
        }
        val vpo = intentar(Seccion<InfoVpo>()) { cargarVpo(cfg, vistas) }
        var merc = intentar(Seccion<InfoMercados>()) { cargarMercados(cfg).copy(finanzas = finanzas()) }
        // Desde GitHub Yahoo no siempre responde: si faltan cotizaciones, se inventan (mismo formato)
        val m0 = merc.valor
        if (m0 == null || m0.directo.isEmpty()) merc = Seccion(inventarMercados(cfg, m0).copy(finanzas = finanzas()), null, System.currentTimeMillis())
        PanelEstado(
            config = cfg,
            alarma = EstadoAlarma(proxima = LocalDate.now().plusDays(1).atTime(7, 15).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()),
            datos = Datos(tiempo = tiempo, vpo = vpo, mercados = merc),
            ip = "192.168.1.50"
        )
    }

    fun inventarMercados(cfg: ConfigPanel, m: InfoMercados?): InfoMercados {
        val rnd = java.util.Random(7)
        val inicio = LocalDate.now().atTime(9, 0).atZone(java.time.ZoneId.systemDefault()).toEpochSecond()
        fun serie(sim: String, nombre: String, previo: Double, deriva: Double, moneda: String): Indice {
            var p = previo
            val ts = (0 until 26).map { inicio + it * 300L }
            val pts = ts.map { p *= 1 + deriva / 26 + rnd.nextGaussian() * 0.002; p }
            return Indice(sim, nombre, pts.last(), (pts.last() - previo) / previo * 100, pts, previo, moneda, ts)
        }
        val directo = mapOf(
            "NVDA" to serie("NVDA", "NVIDIA", 176.0, 0.018, "USD"),
            "MSFT" to serie("MSFT", "Microsoft", 470.0, 0.004, "USD"),
            "ASML" to serie("ASML", "ASML", 690.0, -0.025, "USD"),
            "SAN.MC" to serie("SAN.MC", "Santander", 4.6, 0.011, "EUR"),
            "ITX.MC" to serie("ITX.MC", "Inditex", 49.0, -0.008, "EUR"),
            "GOOGL" to serie("GOOGL", "Alphabet", 168.0, 0.002, "USD")
        )
        val eurusd = Indice("EURUSD=X", "Euro/dólar", 1.08, 0.1, listOf(1.079, 1.08), 1.079, "USD")
        return InfoMercados((m?.indices.orEmpty().filter { it.simbolo != "EURUSD=X" }) + eurusd, null, null, directo, null)
    }

    fun finanzas(): ResumenFinanzas {
        val hoy = LocalDate.now()
        return ResumenFinanzas(
            titular = "Las tecnológicas tiran del mercado a la espera de la Fed",
            mercado = "", cartera = emptyList(), agenda = emptyList(),
            atencion = listOf("Si NVIDIA baja de 170 $, ojo: es su soporte"),
            fondos = listOf(
                FondoHoy("Vanguard Global Stock Index Fund EUR Acc", 0.42, emptyList(), emptyList(), "", "", emptyList()),
                FondoHoy("Fidelity MSCI Emerging Markets Index", -0.31, emptyList(), emptyList(), "", "", emptyList()),
                FondoHoy("Amundi Index MSCI Europe AE-C", 0.12, emptyList(), emptyList(), "", "", emptyList())
            ),
            valores = emptyList(),
            fecha = hoy.toString(),
            generado = java.time.OffsetDateTime.now().minusMinutes(40).toString(),
            noticias = listOf(
                NoticiaMercado("Nvidia firma un acuerdo de chips con Arabia Saudí por 5.000 millones de dólares", listOf("NVDA"), "alto", false, "", id = "1", sentimiento = 0.7),
                NoticiaMercado("ASML cae por las nuevas restricciones de exportación a China anunciadas por Países Bajos", listOf("ASML"), "alto", false, "", id = "2", sentimiento = -0.6),
                NoticiaMercado("Banco Santander eleva su dividendo un 10% y anuncia una recompra de acciones", listOf("SAN.MC"), "medio", false, "", id = "3", sentimiento = 0.5),
                NoticiaMercado("La Reserva Federal mantiene los tipos y avisa de una inflación persistente", emptyList(), "medio", false, "", id = "4", sentimiento = -0.2),
                NoticiaMercado("Inditex: rumores de que las ventas de Navidad van por debajo de lo esperado", listOf("ITX.MC"), "medio", true, "", id = "5", sentimiento = -0.4)
            ),
            eventos = listOf(
                EventoMercado(hoy.toString(), "La Fed decide los tipos de interés (20:00)", "🏦"),
                EventoMercado(hoy.plusDays(1).toString(), "Inditex presenta resultados", "📅"),
                EventoMercado(hoy.plusDays(4).toString(), "Micron presenta resultados (afecta a NVIDIA)", "📅"),
                EventoMercado(hoy.plusDays(12).toString(), "Vencimiento trimestral de opciones", "🗓")
            )
        )
    }
}
