package com.tabletcontrol

import com.tabletcontrol.comun.Aviso
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.EstadoAlarma
import com.tabletcontrol.comun.EstadoClaude
import com.tabletcontrol.comun.EstadoMovil
import com.tabletcontrol.comun.Llamada
import com.tabletcontrol.comun.ResumenNoche
import com.tabletcontrol.datos.Datos
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** Todo lo que se ve en el panel. Una sola fuente de verdad que comparten el servicio y la pantalla. */
data class PanelEstado(
    val config: ConfigPanel = ConfigPanel(),
    val alarma: EstadoAlarma = EstadoAlarma(),
    /** Próximo encendido del panel (suene o no). */
    val proximoDespertar: Long = 0L,
    /** Mantener la pantalla encendida hasta (ms). */
    val despiertoHasta: Long = 0L,
    val llamada: Llamada? = null,
    val llamadasPerdidas: List<Llamada> = emptyList(),
    val aviso: Aviso? = null,
    val avisoHasta: Long = 0L,
    val claude: EstadoClaude = EstadoClaude(),
    val noche: ResumenNoche? = null,
    val movil: EstadoMovil? = null,
    val ip: String = "",
    val ultimoContactoMovil: Long = 0L,
    val datos: Datos = Datos(),
    /** Amanecer simulado en curso (v2): de 0 a 1. */
    val amanecer: Float = -1f
)

object Panel {
    private val _estado = MutableStateFlow(PanelEstado())
    val estado: StateFlow<PanelEstado> = _estado

    val actual: PanelEstado get() = _estado.value

    fun cambiar(f: (PanelEstado) -> PanelEstado) = _estado.update(f)

    fun datos(f: (Datos) -> Datos) = _estado.update { it.copy(datos = f(it.datos)) }
}
