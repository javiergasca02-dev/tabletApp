package com.tabletcontrol

import android.content.Context
import android.text.TextUtils
import com.tabletcontrol.comun.Alarmas
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Página que sirve la tablet en http://IP:8765/ — para ver desde el ordenador si todo va bien
 * (y como chuleta de cómo enviarle cosas).
 */
object PaginaWeb {
    private val f = SimpleDateFormat("EEE d MMM HH:mm", Locale.forLanguageTag("es-ES"))

    private fun h(ms: Long) = if (ms <= 0L) "—" else f.format(Date(ms))
    private fun esc(s: String) = TextUtils.htmlEncode(s)

    fun html(context: Context): String {
        val e = Panel.actual
        val ahora = System.currentTimeMillis()
        val d = e.datos
        fun fila(n: String, s: com.tabletcontrol.datos.Seccion<*>) =
            "<tr><td>$n</td><td>${if (s.hora == 0L) "—" else "hace ${s.edadMin(ahora)} min"}</td><td>${esc(s.error ?: (if (s.valor != null) "ok" else ""))}</td></tr>"
        val ip = e.ip.ifBlank { "IP" }
        val puerto = BuildConfig.PUERTO
        return """
<!doctype html><html lang="es"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>${esc(context.getString(R.string.app_name))}</title>
<style>body{font-family:system-ui,sans-serif;background:#111;color:#eee;max-width:760px;margin:24px auto;padding:0 16px}
td,th{padding:4px 10px;border-bottom:1px solid #333;text-align:left}code,pre{background:#222;padding:2px 6px;border-radius:4px}pre{padding:10px;overflow:auto}
h1{font-weight:300}.k{color:#9e9e9e}</style></head><body>
<h1>${esc(context.getString(R.string.app_name))} · ${if (BuildConfig.V3) "v3" else if (BuildConfig.V2) "v2" else "v1"}</h1>
<p class="k">IP $ip · puerto $puerto · versión ${BuildConfig.VERSION_NAME}</p>
<h2>Alarma</h2>
<p>Próxima alarma: <b>${h(e.alarma.proxima)}</b>${if (e.alarma.proxima > 0) " (dentro de " + Alarmas.faltaTexto(ahora, e.alarma.proxima) + ")" else ""}<br>
Próximo encendido: ${h(e.proximoDespertar)}<br>
Sonando: ${if (e.alarma.sonando) "sí" else "no"} · última vez atendida: ${h(e.alarma.atendida)}<br>
Configuración recibida del móvil: ${if (e.config.version == 0L) "<b>todavía no</b>" else h(e.config.version)}</p>
<h2>Datos</h2><table><tr><th>Fuente</th><th>Actualizado</th><th>Estado</th></tr>
${fila("Tiempo", d.tiempo)}${fila("Aire y polen", d.aire)}${fila("Rutas", d.rutas)}${fila("DGT", d.trafico)}
${fila("Consorcio", d.consorcio)}${fila("Cercanías", d.cercanias)}${fila("Mercados", d.mercados)}${fila("VPO", d.vpo)}
${fila("Agenda", d.agenda)}${if (BuildConfig.V2) fila("Efemérides", d.efemerides) + fila("Luz", d.luz) else ""}</table>
<h2>Resumen</h2><p>${esc(Resumen.frases().joinToString(" "))}</p>
<h2>Claude</h2><p>${esc(e.claude.estado)} ${esc(e.claude.tarea)}</p>
<h2>Enviar cosas al panel</h2>
<pre>curl -X POST http://$ip:$puerto/aviso -d '{"titulo":"Hola","texto":"Prueba","icono":"👋","minutos":5}'
curl -X POST http://$ip:$puerto/despertar -d '{"minutos":10}'
curl -X POST http://$ip:$puerto/claude -d '{"estado":"trabajando","tarea":"Revisando el panel"}'
curl -X POST http://$ip:$puerto/actualizar</pre>
</body></html>
""".trimIndent()
    }
}
