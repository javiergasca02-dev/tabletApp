package com.tabletcontrol

import com.tabletcontrol.datos.Seccion
import org.json.JSONObject

/**
 * Ficha completa de la tablet para el móvil (por la wifi en GET /estado y por la nube en "estado"):
 * si está viva, batería, alarma, pantalla, Claude, avisos y cómo va cada fuente de datos
 * (cuándo se actualizó y si falló), para saber qué le falta al panel.
 */
object Informe {
    fun json(): JSONObject {
        val e = Panel.actual
        val d = e.datos
        val fuentes = JSONObject()
        fun f(nombre: String, s: Seccion<*>) {
            fuentes.put(nombre, JSONObject()
                .put("hora", s.hora)
                .put("ok", s.valor != null)
                .put("error", s.error ?: ""))
        }
        f("tiempo", d.tiempo); f("aire", d.aire); f("rutas", d.rutas); f("trafico", d.trafico)
        f("consorcio", d.consorcio); f("cercanias", d.cercanias); f("mercados", d.mercados)
        f("vpo", d.vpo); f("agenda", d.agenda)
        if (BuildConfig.V2) { f("efemerides", d.efemerides); f("luz", d.luz) }
        val fin = d.mercados.valor
        return JSONObject()
            .put("visto", System.currentTimeMillis())
            .put("sabor", if (BuildConfig.V3) "v3" else if (BuildConfig.V2) "v2" else "v1")
            .put("version", BuildConfig.VERSION_NAME)
            .put("ip", e.ip)
            .put("bateria", Bateria.estado.first)
            .put("cargando", Bateria.estado.second)
            .put("alarma", e.alarma.toJson())
            .put("configVersion", e.config.version)
            .put("proximoDespertar", e.proximoDespertar)
            .put("pantallaHasta", e.despiertoHasta)
            .put("claude", e.claude.toJson())
            .put("aviso", e.aviso?.titulo ?: "")
            .put("perdidas", e.llamadasPerdidas.size)
            .put("finanzasError", fin?.errorFinanzas ?: "")
            .put("finanzasResumen", fin?.finanzas != null)
            .put("fuentes", fuentes)
            .put("v3", BuildConfig.V3)
            .put("dev", BuildConfig.DEV)
            .put("disparo", Disparo.resultado)
            .put("casa", if (BuildConfig.V3) Casa.json() else JSONObject.NULL)
    }
}
