package com.tabletcontrol

import android.content.Context
import com.tabletcontrol.datos.Seccion
import com.tabletcontrol.datos.cargarAgenda
import com.tabletcontrol.datos.cargarAire
import com.tabletcontrol.datos.cargarCercanias
import com.tabletcontrol.datos.cargarConsorcio
import com.tabletcontrol.datos.cargarEfemerides
import com.tabletcontrol.datos.cargarLuz
import com.tabletcontrol.datos.cargarMercados
import com.tabletcontrol.datos.cargarRutas
import com.tabletcontrol.datos.cargarTiempo
import com.tabletcontrol.datos.cargarTrafico
import com.tabletcontrol.datos.cargarVpo
import com.tabletcontrol.datos.intentar
import com.tabletcontrol.datos.lineasDeUsuario
import com.tabletcontrol.datos.usaDgt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Calendar

/**
 * Decide qué datos toca actualizar y cuándo. Cada fuente tiene su ritmo; de madrugada
 * (con la pantalla apagada) solo se actualiza lo imprescindible para no gastar batería.
 */
class Actualizador(private val context: Context) {

    private val almacen = Almacen(context)
    private val cerrojo = Mutex()

    suspend fun ciclo(forzar: Boolean = false) { cerrojo.withLock {
        val ahora = System.currentTimeMillis()
        val e = Panel.actual
        val cfg = e.config
        val d = e.datos
        val hora = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val pantallaEncendida = ahora < e.despiertoHasta
        // Madrugada y pantalla apagada: modo ahorro
        val ahorro = !forzar && !pantallaEncendida && hora in 0..4

        fun toca(s: Seccion<*>, min: Int, tambienEnAhorro: Boolean = false): Boolean =
            (forzar && s.edadMin(ahora) >= 2) || ((!ahorro || tambienEnAhorro) && s.edadMin(ahora) >= min)

        coroutineScope {
            // Lo local primero: es instantáneo
            if (toca(d.agenda, 10, true)) {
                val r = intentar(d.agenda) { cargarAgenda(context) }
                Panel.datos { it.copy(agenda = r) }
            }
            launch {
                if (toca(d.tiempo, 30, true)) {
                    val r = intentar(d.tiempo) { cargarTiempo(cfg) }
                    Panel.datos { it.copy(tiempo = r) }
                }
                if (toca(d.aire, 60)) {
                    val r = intentar(d.aire) { cargarAire(cfg.casa) }
                    Panel.datos { it.copy(aire = r) }
                }
            }
            launch {
                if (toca(d.rutas, if (pantallaEncendida) 15 else 45)) {
                    val r = intentar(d.rutas) { cargarRutas(cfg) }
                    Panel.datos { it.copy(rutas = r) }
                }
                if (lineasDeUsuario(cfg).isNotEmpty()) {
                    if (toca(d.consorcio, if (pantallaEncendida) 5 else 20)) {
                        val r = intentar(d.consorcio) { cargarConsorcio(cfg) }
                        Panel.datos { it.copy(consorcio = r) }
                    }
                    if (toca(d.cercanias, if (pantallaEncendida) 3 else 20)) {
                        val r = intentar(d.cercanias) { cargarCercanias(cfg) }
                        Panel.datos { it.copy(cercanias = r) }
                    }
                }
            }
            launch {
                if (toca(d.mercados, if (pantallaEncendida) 15 else 60)) {
                    val r = intentar(d.mercados) { cargarMercados(cfg) }
                    Panel.datos { it.copy(mercados = r) }
                }
                if (toca(d.vpo, 180)) {
                    val r = intentar(d.vpo) { cargarVpo(cfg, almacen) }
                    Panel.datos { it.copy(vpo = r) }
                }
                if (BuildConfig.V2) {
                    if (toca(d.efemerides, 12 * 60)) {
                        val r = intentar(d.efemerides) { cargarEfemerides() }
                        Panel.datos { it.copy(efemerides = r) }
                    }
                    if (toca(d.luz, 120)) {
                        val r = intentar(d.luz) { cargarLuz() }
                        Panel.datos { it.copy(luz = r) }
                    }
                }
            }
        }
        // La DGT publica un XML grande: va sola y después del resto (memoria de la tablet)
        if (usaDgt(cfg) && toca(Panel.actual.datos.trafico, if (pantallaEncendida) 5 else 30)) {
            val r = intentar(Panel.actual.datos.trafico) { cargarTrafico(cfg) }
            Panel.datos { it.copy(trafico = r) }
        }
    } }

    /** Tras cambiar la configuración: todo lo que depende de ella se vuelve a pedir. */
    fun invalidar() {
        Panel.datos { it.copy(
            tiempo = it.tiempo.copy(hora = 0L), rutas = it.rutas.copy(hora = 0L),
            trafico = it.trafico.copy(hora = 0L), consorcio = it.consorcio.copy(hora = 0L),
            cercanias = it.cercanias.copy(hora = 0L), mercados = it.mercados.copy(hora = 0L),
            aire = it.aire.copy(hora = 0L), vpo = it.vpo.copy(hora = 0L)
        ) }
    }
}
