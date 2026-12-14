package com.tabletcontrol.comun

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Cómo hablan el móvil y la tablet: HTTP sencillo por la wifi de casa.
 * La tablet anuncia su servicio con NSD (mDNS) y el móvil la encuentra sola.
 *
 * Rutas de la tablet:
 *  GET  /ping              -> {"nombre","sabor","version","ip"}
 *  GET  /config            -> ConfigPanel actual
 *  POST /config            <- ConfigPanel (la guarda y reprograma alarmas)
 *  GET  /alarma            -> EstadoAlarma
 *  POST /alarma/apagar     <- {} (apaga la alarma si está sonando)
 *  POST /llamada           <- Llamada
 *  POST /despertar         <- {"minutos": 10}
 *  POST /aviso             <- Aviso (texto libre en pantalla)
 *  POST /claude            <- EstadoClaude
 *  POST /noche             <- ResumenNoche (v2)
 *  POST /movil             <- EstadoMovil (batería del móvil, v2)
 *  v3: POST /foto {jpg: base64} · POST /sonido {tipo, minutos} · POST /temporizador {minutos, nombre}
 *  GET  /                  -> página web con el estado (para mirarlo desde el ordenador)
 */
object Protocolo {
    const val SERVICIO = "_tabletpanel._tcp."
    const val PUERTO_V1 = 8765
    const val PUERTO_V2 = 8766
    const val PUERTO_V3 = 8767
    const val PUERTO_DEV = 8768
}

/** Estado de la alarma de la tablet, para que el móvil decida si hace sonar el respaldo. */
data class EstadoAlarma(
    /** Próxima alarma programada (ms) o 0. */
    val proxima: Long = 0L,
    val sonando: Boolean = false,
    /** Alarma (ms programados) que está sonando o sonó la última vez. */
    val instancia: Long = 0L,
    /** Cuándo se apagó o pospuso por última vez (ms) y a qué alarma correspondía. */
    val atendida: Long = 0L,
    val atendidaInstancia: Long = 0L
) {
    /** ¿Se ha apagado o pospuesto en la tablet la alarma programada para [programada]? */
    fun atendidaPara(programada: Long): Boolean =
        (atendidaInstancia != 0L && kotlin.math.abs(atendidaInstancia - programada) < 90_000L) ||
            atendida >= programada - 60_000L

    fun toJson(): JSONObject = JSONObject()
        .put("proxima", proxima).put("sonando", sonando).put("instancia", instancia)
        .put("atendida", atendida).put("atendidaInstancia", atendidaInstancia)

    companion object {
        fun fromJson(o: JSONObject) = EstadoAlarma(
            o.optLong("proxima"), o.optBoolean("sonando"), o.optLong("instancia"),
            o.optLong("atendida"), o.optLong("atendidaInstancia")
        )
    }
}

enum class EstadoLlamada { SONANDO, EN_CURSO, COLGADA, PERDIDA }

data class Llamada(val estado: EstadoLlamada, val nombre: String, val numero: String, val hora: Long) {
    fun toJson(): JSONObject = JSONObject()
        .put("estado", estado.name).put("nombre", nombre).put("numero", numero).put("hora", hora)

    companion object {
        fun fromJson(o: JSONObject) = Llamada(
            runCatching { EstadoLlamada.valueOf(o.optString("estado")) }.getOrDefault(EstadoLlamada.SONANDO),
            o.optString("nombre"), o.optString("numero"), o.optLong("hora", System.currentTimeMillis())
        )
    }
}

/** Un aviso libre para mostrar en el panel (desde el móvil, un script, etc.). */
data class Aviso(val titulo: String, val texto: String, val icono: String = "🔔", val minutos: Int = 10) {
    fun toJson(): JSONObject = JSONObject()
        .put("titulo", titulo).put("texto", texto).put("icono", icono).put("minutos", minutos)

    companion object {
        fun fromJson(o: JSONObject) = Aviso(
            o.optString("titulo"), o.optString("texto"), o.optString("icono", "🔔"), o.optInt("minutos", 10)
        )
    }
}

/**
 * Estado de Claude (marcador). Lo envían los "hooks" de Claude Code o cualquier script:
 *  curl -X POST http://IP:8765/claude -d '{"estado":"trabajando","tarea":"..."}'
 * estado: "trabajando" | "esperando" (necesita tu acción) | "terminado" | "inactivo"
 */
data class EstadoClaude(
    val estado: String = "inactivo",
    val tarea: String = "",
    val detalle: String = "",
    val proyecto: String = "",
    val inicio: Long = 0L,
    val actualizado: Long = 0L,
    val pasos: Int = 0,
    val uso: String = ""
) {
    fun toJson(): JSONObject = JSONObject()
        .put("estado", estado).put("tarea", tarea).put("detalle", detalle).put("proyecto", proyecto)
        .put("inicio", inicio).put("actualizado", actualizado).put("pasos", pasos).put("uso", uso)

    companion object {
        fun fromJson(o: JSONObject) = EstadoClaude(
            o.optString("estado", "trabajando"), o.optString("tarea"), o.optString("detalle"),
            o.optString("proyecto"), o.optLong("inicio"), o.optLong("actualizado"),
            o.optInt("pasos"), o.optString("uso")
        )
    }
}

/** Lo que pasó en el móvil mientras dormías (v2). */
data class ResumenNoche(
    val llamadasPerdidas: List<String> = emptyList(),
    /** App -> número de notificaciones. */
    val mensajes: Map<String, Int> = emptyMap(),
    val desde: Long = 0L
) {
    fun toJson(): JSONObject = JSONObject()
        .put("llamadasPerdidas", org.json.JSONArray(llamadasPerdidas))
        .put("mensajes", JSONObject(mensajes as Map<*, *>))
        .put("desde", desde)

    companion object {
        fun fromJson(o: JSONObject): ResumenNoche {
            val ll = o.optJSONArray("llamadasPerdidas")
            val m = o.optJSONObject("mensajes")
            return ResumenNoche(
                if (ll == null) emptyList() else (0 until ll.length()).map { ll.optString(it) },
                if (m == null) emptyMap() else m.keys().asSequence().associateWith { m.optInt(it) },
                o.optLong("desde")
            )
        }
    }
}

/** Batería del móvil (v2): para saber desde la cama si lo dejaste cargando. */
data class EstadoMovil(val bateria: Int, val cargando: Boolean, val hora: Long) {
    fun toJson(): JSONObject = JSONObject().put("bateria", bateria).put("cargando", cargando).put("hora", hora)

    companion object {
        fun fromJson(o: JSONObject) = EstadoMovil(o.optInt("bateria", -1), o.optBoolean("cargando"), o.optLong("hora"))
    }
}

/** Peticiones HTTP mínimas (sin librerías). Siempre llamar fuera del hilo principal. */
object Http {
    fun get(url: String, timeoutMs: Int = 10_000, cabeceras: Map<String, String> = emptyMap()): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = timeoutMs
            c.readTimeout = timeoutMs
            c.setRequestProperty("User-Agent", AGENTE)
            cabeceras.forEach { (k, v) -> c.setRequestProperty(k, v) }
            val code = c.responseCode
            if (code !in 200..299) {
                val err = runCatching { c.errorStream?.bufferedReader()?.use { it.readText() } }.getOrNull().orEmpty()
                throw java.io.IOException("HTTP $code ${err.take(120)}")
            }
            return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    fun post(url: String, cuerpo: String, timeoutMs: Int = 5_000): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = timeoutMs
            c.readTimeout = timeoutMs
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            c.setRequestProperty("User-Agent", AGENTE)
            c.outputStream.use { it.write(cuerpo.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            if (code !in 200..299) throw java.io.IOException("HTTP $code")
            return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    const val AGENTE = "TabletControl/1.0 (panel personal; https://github.com/javiergasca02-dev/tabletapp)"
}
