package com.tabletcontrol.movil

import android.content.Context
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.datos.Datos
import com.tabletcontrol.datos.Seccion
import com.tabletcontrol.datos.cargarAgenda
import com.tabletcontrol.datos.cargarAire
import com.tabletcontrol.datos.cargarCercanias
import com.tabletcontrol.datos.cargarConsorcio
import com.tabletcontrol.datos.cargarMercados
import com.tabletcontrol.datos.cargarRutas
import com.tabletcontrol.datos.cargarTiempo
import com.tabletcontrol.datos.cargarTrafico
import com.tabletcontrol.datos.cargarVpo
import com.tabletcontrol.datos.intentar
import com.tabletcontrol.datos.lineasDeUsuario
import com.tabletcontrol.datos.usaDgt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Los mismos datos que enseña la tablet, calculados en el móvil con las mismas funciones
 * (módulo :comun, paquete datos): tiempo y ropa, trayectos e incidencias, mercados con tu
 * resumen de finanzas_app, VPO, aire y agenda. Así el móvil no depende de que la tablet esté encendida.
 */
object DatosMovil {
    private val _datos = MutableStateFlow(Datos())
    val datos: StateFlow<Datos> = _datos
    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando
    private val cerrojo = Mutex()

    private fun cambiar(f: (Datos) -> Datos) = _datos.update(f)

    /** Pide lo que haya caducado (o todo si [forzar]). */
    suspend fun actualizar(context: Context, cfg: ConfigPanel, forzar: Boolean = false) = cerrojo.withLock {
        val c = context.applicationContext
        val alm = AlmacenMovil(c)
        val ahora = System.currentTimeMillis()
        fun toca(s: Seccion<*>, min: Int) = (forzar && s.edadMin(ahora) >= 1) || s.edadMin(ahora) >= min
        _cargando.value = true
        try {
            coroutineScope {
                val d = _datos.value
                if (toca(d.agenda, 10)) { val r = intentar(d.agenda) { cargarAgenda(c) }; cambiar { it.copy(agenda = r) } }
                launch {
                    if (toca(d.tiempo, 30)) { val r = intentar(d.tiempo) { cargarTiempo(cfg) }; cambiar { it.copy(tiempo = r) } }
                    if (toca(d.aire, 60)) { val r = intentar(d.aire) { cargarAire(cfg.casa) }; cambiar { it.copy(aire = r) } }
                }
                launch {
                    if (cfg.destinos.isNotEmpty() && toca(d.rutas, 15)) { val r = intentar(d.rutas) { cargarRutas(cfg) }; cambiar { it.copy(rutas = r) } }
                    if (lineasDeUsuario(cfg).isNotEmpty()) {
                        if (toca(d.consorcio, 5)) { val r = intentar(d.consorcio) { cargarConsorcio(cfg) }; cambiar { it.copy(consorcio = r) } }
                        if (toca(d.cercanias, 3)) { val r = intentar(d.cercanias) { cargarCercanias(cfg) }; cambiar { it.copy(cercanias = r) } }
                    }
                    if (usaDgt(cfg) && toca(d.trafico, 5)) { val r = intentar(d.trafico) { cargarTrafico(cfg) }; cambiar { it.copy(trafico = r) } }
                }
                launch {
                    if (toca(d.mercados, 10)) { val r = intentar(d.mercados) { cargarMercados(cfg) }; cambiar { it.copy(mercados = r) } }
                    if (toca(d.vpo, 180)) { val r = intentar(d.vpo) { cargarVpo(cfg, alm) }; cambiar { it.copy(vpo = r) } }
                }
            }
        } finally {
            _cargando.value = false
        }
    }

    /** Tras cambiar la configuración, lo que depende de ella se vuelve a pedir. */
    fun invalidar() = cambiar {
        it.copy(
            tiempo = it.tiempo.copy(hora = 0L), rutas = it.rutas.copy(hora = 0L), trafico = it.trafico.copy(hora = 0L),
            consorcio = it.consorcio.copy(hora = 0L), cercanias = it.cercanias.copy(hora = 0L),
            mercados = it.mercados.copy(hora = 0L), aire = it.aire.copy(hora = 0L), vpo = it.vpo.copy(hora = 0L)
        )
    }
}
