package com.tabletcontrol

import android.content.Context
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.EstadoAlarma
import org.json.JSONObject

/** Lo que tiene que sobrevivir a un reinicio de la tablet. */
class Almacen(context: Context) : com.tabletcontrol.datos.VistasVpo {

    private val p = context.applicationContext.getSharedPreferences("panel", Context.MODE_PRIVATE)

    var config: ConfigPanel
        get() = ConfigPanel.fromString(p.getString("config", null))
        set(v) { p.edit().putString("config", v.toJson().toString()).apply() }

    var alarma: EstadoAlarma
        get() = runCatching { EstadoAlarma.fromJson(JSONObject(p.getString("alarma", "{}")!!)) }.getOrDefault(EstadoAlarma())
        set(v) { p.edit().putString("alarma", v.toJson().toString()).apply() }

    var despiertoHasta: Long
        get() = p.getLong("despierto_hasta", 0L)
        set(v) { p.edit().putLong("despierto_hasta", v).apply() }

    /** Alarma pospuesta pendiente (ms) y la alarma original a la que pertenece. */
    var pospuestaA: Long
        get() = p.getLong("pospuesta_a", 0L)
        set(v) { p.edit().putLong("pospuesta_a", v).apply() }

    var pospuestaInstancia: Long
        get() = p.getLong("pospuesta_inst", 0L)
        set(v) { p.edit().putLong("pospuesta_inst", v).apply() }

    /** Noticias de VPO ya vistas (para marcar las nuevas con 🆕). id -> primera vez vista (ms). */
    override fun vpoVistas(): Map<String, Long> = runCatching {
        val o = JSONObject(p.getString("vpo_vistas", "{}")!!)
        o.keys().asSequence().associateWith { o.optLong(it) }
    }.getOrDefault(emptyMap())

    override fun guardarVpoVistas(m: Map<String, Long>) {
        p.edit().putString("vpo_vistas", JSONObject(m as Map<*, *>).toString()).apply()
    }

    /** Tiempo de pantalla de Android antes de salir al escritorio normal (ms), 0 = nada que restaurar. */
    var tiempoPantallaOriginal: Int
        get() = p.getInt("tiempo_pantalla", 0)
        set(v) { p.edit().putInt("tiempo_pantalla", v).apply() }

    var guiaVista: Boolean
        get() = p.getBoolean("guia_vista", false)
        set(v) { p.edit().putBoolean("guia_vista", v).apply() }

    var primerArranqueHecho: Boolean
        get() = p.getBoolean("primer_arranque", false)
        set(v) { p.edit().putBoolean("primer_arranque", v).apply() }
}
