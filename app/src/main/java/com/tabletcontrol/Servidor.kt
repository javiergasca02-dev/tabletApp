package com.tabletcontrol

import android.content.Context
import com.tabletcontrol.comun.Aviso
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.EstadoClaude
import com.tabletcontrol.comun.EstadoLlamada
import com.tabletcontrol.comun.EstadoMovil
import com.tabletcontrol.comun.Llamada
import com.tabletcontrol.comun.ResumenNoche
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors

/**
 * Servidor HTTP mínimo de la tablet (solo para la wifi de casa).
 * Lo usan la app del móvil, los "hooks" de Claude y cualquier script (curl).
 */
class Servidor(private val context: Context, private val puerto: Int, private val acciones: Acciones) {

    interface Acciones {
        fun configRecibida(cfg: ConfigPanel)
        fun apagarAlarma()
        fun despertar(minutos: Int)
        fun actualizarYa()
    }

    @Volatile private var activo = false
    private var socket: ServerSocket? = null
    private val hilos = Executors.newFixedThreadPool(4)

    fun arrancar() {
        if (activo) return
        activo = true
        Thread({
            while (activo) {
                try {
                    val ss = ServerSocket()
                    ss.reuseAddress = true
                    ss.bind(InetSocketAddress(puerto))
                    socket = ss
                    while (activo) {
                        val s = ss.accept()
                        hilos.execute { atender(s) }
                    }
                } catch (e: Exception) {
                    if (!activo) break
                    Thread.sleep(3_000)  // puerto ocupado o red caída: reintentar
                } finally {
                    runCatching { socket?.close() }
                }
            }
        }, "servidor-panel").start()
    }

    fun parar() {
        activo = false
        runCatching { socket?.close() }
        hilos.shutdownNow()
    }

    private class Peticion(val metodo: String, val ruta: String, val cuerpo: String)

    private fun leer(s: Socket): Peticion? {
        s.soTimeout = 8_000
        val inp = BufferedInputStream(s.getInputStream())
        fun linea(): String? {
            val b = ByteArrayOutputStream()
            while (true) {
                val c = inp.read()
                if (c == -1) return if (b.size() == 0) null else b.toString("UTF-8")
                if (c == '\n'.code) return b.toString("UTF-8").trimEnd('\r')
                b.write(c)
                if (b.size() > 8192) return null
            }
        }
        val primera = linea() ?: return null
        val partes = primera.split(' ')
        if (partes.size < 2) return null
        var largo = 0
        while (true) {
            val l = linea() ?: break
            if (l.isEmpty()) break
            val i = l.indexOf(':')
            if (i > 0 && l.substring(0, i).trim().equals("Content-Length", true)) {
                largo = l.substring(i + 1).trim().toIntOrNull() ?: 0
            }
        }
        // Las fotos del marco (v3) llegan en base64: hasta 6 MB
        val cuerpo = ByteArray(largo.coerceIn(0, 6 * 1024 * 1024))
        var leido = 0
        while (leido < cuerpo.size) {
            val n = inp.read(cuerpo, leido, cuerpo.size - leido)
            if (n < 0) break
            leido += n
        }
        return Peticion(partes[0].uppercase(), partes[1].substringBefore('?'), String(cuerpo, 0, leido, Charsets.UTF_8))
    }

    private fun responder(s: Socket, codigo: Int, tipo: String, cuerpo: String) {
        val bytes = cuerpo.toByteArray(Charsets.UTF_8)
        val estado = when (codigo) { 200 -> "OK"; 404 -> "Not Found"; 400 -> "Bad Request"; else -> "Error" }
        val cab = "HTTP/1.1 $codigo $estado\r\n" +
            "Content-Type: $tipo; charset=utf-8\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Access-Control-Allow-Origin: *\r\n" +
            "Connection: close\r\n\r\n"
        val out = s.getOutputStream()
        out.write(cab.toByteArray(Charsets.US_ASCII))
        out.write(bytes)
        out.flush()
    }

    private fun ok(extra: JSONObject = JSONObject()) = extra.put("ok", true).toString()

    private fun atender(s: Socket) {
        // Que la tablet no se duerma a mitad de la respuesta
        val wl = Pantalla.cpu(context, 10_000L, "tabletcontrol:servidor")
        try {
            s.use {
                val p = leer(it) ?: return
                if (p.metodo == "OPTIONS") { responder(it, 200, "text/plain", ""); return }
                val cuerpo = runCatching { if (p.cuerpo.isBlank()) JSONObject() else JSONObject(p.cuerpo) }.getOrNull()
                if (cuerpo == null) { responder(it, 400, "application/json", "{\"ok\":false,\"error\":\"JSON no válido\"}"); return }
                if (p.ruta != "/" && p.ruta != "/ping") Panel.cambiar { e -> e.copy(ultimoContactoMovil = System.currentTimeMillis()) }
                val (codigo, tipo, texto) = rutas(p.metodo, p.ruta, cuerpo)
                responder(it, codigo, tipo, texto)
            }
        } catch (_: Exception) {
        } finally {
            runCatching { wl?.release() }
        }
    }

    private fun rutas(metodo: String, ruta: String, b: JSONObject): Triple<Int, String, String> {
        val json = "application/json"
        val e = Panel.actual
        return when ("$metodo $ruta") {
            "GET /ping" -> Triple(200, json, JSONObject()
                .put("nombre", context.getString(R.string.app_name))
                .put("sabor", if (BuildConfig.V3) "v3" else if (BuildConfig.V2) "v2" else "v1")
                .put("version", BuildConfig.VERSION_NAME)
                .put("ip", e.ip)
                .put("config", e.config.version).toString())

            "GET /estado" -> Triple(200, json, Informe.json().toString())

            // ---- v3 · Panel de casa ----
            "POST /foto" -> if (BuildConfig.V3 && Casa.guardarFoto(b.optString("jpg"))) Triple(200, json, ok(JSONObject().put("fotos", Casa.actual.fotos)))
                else Triple(400, json, "{\"ok\":false}")
            "POST /fotos/borrar" -> { Casa.borrarFotos(); Triple(200, json, ok()) }
            "POST /temporizador" -> {
                if (BuildConfig.V3) { Casa.temporizador(b.optInt("minutos", 5).coerceIn(1, 600), b.optString("nombre")); Pantalla.despertar(context, 2) }
                Triple(200, json, ok())
            }
            "POST /sonido" -> {
                if (b.optString("sonido") == "parar" || b.optInt("minutos", 45) <= 0) Casa.pararSonido()
                else if (BuildConfig.V3) Casa.sonido(TipoSonido.de(b.optString("sonido")), b.optInt("minutos", 45))
                Triple(200, json, ok())
            }

            "GET /config" -> Triple(200, json, e.config.toJson().toString())

            "POST /config" -> {
                val cfg = ConfigPanel.fromJson(b)
                acciones.configRecibida(cfg)
                Triple(200, json, ok(JSONObject().put("proxima", Panel.actual.alarma.proxima)))
            }

            "GET /alarma" -> Triple(200, json, e.alarma.toJson().toString())

            "POST /alarma/apagar" -> { acciones.apagarAlarma(); Triple(200, json, ok()) }

            "POST /llamada" -> {
                val ll = Llamada.fromJson(b)
                if (e.config.avisarLlamadas) recibirLlamada(ll)
                Triple(200, json, ok())
            }

            "POST /despertar" -> { acciones.despertar(b.optInt("minutos", 10).coerceIn(1, 240)); Triple(200, json, ok()) }

            "POST /actualizar" -> { acciones.actualizarYa(); Triple(200, json, ok()) }

            "POST /aviso" -> {
                val a = Aviso.fromJson(b)
                Panel.cambiar { it.copy(aviso = a, avisoHasta = System.currentTimeMillis() + a.minutos * 60_000L) }
                if (horaDeDia()) acciones.despertar(a.minutos.coerceAtMost(5))
                Triple(200, json, ok())
            }

            "POST /claude" -> {
                val c = EstadoClaude.fromJson(b)
                val ahora = System.currentTimeMillis()
                val previo = e.claude
                val nuevo = c.copy(
                    actualizado = ahora,
                    inicio = when {
                        c.inicio > 0 -> c.inicio
                        previo.estado == "trabajando" || previo.estado == "esperando" -> if (previo.inicio > 0) previo.inicio else ahora
                        else -> ahora
                    },
                    pasos = if (c.pasos > 0) c.pasos else if (c.estado == "trabajando") previo.pasos + 1 else previo.pasos
                )
                Panel.cambiar { it.copy(claude = nuevo) }
                // Si Claude te necesita, enciende la pantalla (solo de día)
                if (nuevo.estado == "esperando" && horaDeDia()) acciones.despertar(3)
                Triple(200, json, ok())
            }

            "POST /noche" -> { Panel.cambiar { it.copy(noche = ResumenNoche.fromJson(b)) }; Triple(200, json, ok()) }

            "POST /movil" -> { Panel.cambiar { it.copy(movil = EstadoMovil.fromJson(b)) }; Triple(200, json, ok()) }

            "GET /" -> Triple(200, "text/html", PaginaWeb.html(context))

            else -> Triple(404, json, "{\"ok\":false,\"error\":\"ruta desconocida\"}")
        }
    }

    private fun horaDeDia(): Boolean = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) in 8..22

    private fun recibirLlamada(ll: Llamada) {
        when (ll.estado) {
            EstadoLlamada.SONANDO -> {
                Panel.cambiar { it.copy(llamada = ll) }
                acciones.despertar(2)
            }
            EstadoLlamada.PERDIDA -> Panel.cambiar {
                it.copy(llamada = null, llamadasPerdidas = (it.llamadasPerdidas + ll).takeLast(10))
            }
            EstadoLlamada.EN_CURSO, EstadoLlamada.COLGADA -> Panel.cambiar { it.copy(llamada = null) }
        }
    }
}
