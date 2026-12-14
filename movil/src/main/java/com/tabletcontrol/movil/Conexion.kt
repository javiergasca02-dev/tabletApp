package com.tabletcontrol.movil

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.EstadoAlarma
import com.tabletcontrol.comun.Http
import com.tabletcontrol.comun.Protocolo
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Una tablet encontrada en la wifi (puede haber dos: v1 y v2). */
data class Tableta(val nombre: String, val host: String, val puerto: Int, val sabor: String = "") {
    val url: String get() = "http://$host:$puerto"
    fun toJson(): JSONObject = JSONObject().put("nombre", nombre).put("host", host).put("puerto", puerto).put("sabor", sabor)

    companion object {
        fun fromJson(o: JSONObject) = Tableta(o.optString("nombre"), o.optString("host"), o.optInt("puerto", Protocolo.PUERTO_V1), o.optString("sabor"))
    }
}

/** Lo que guarda el móvil: la configuración (el móvil manda) y las tablets conocidas. */
class AlmacenMovil(context: Context) : com.tabletcontrol.datos.VistasVpo {
    private val p = context.applicationContext.getSharedPreferences("movil", Context.MODE_PRIVATE)

    var config: ConfigPanel
        get() = ConfigPanel.fromString(p.getString("config", null))
        set(v) { p.edit().putString("config", v.toJson().toString()).apply() }

    var tabletas: List<Tableta>
        get() = runCatching {
            val a = JSONArray(p.getString("tabletas", "[]"))
            (0 until a.length()).map { Tableta.fromJson(a.getJSONObject(it)) }
        }.getOrDefault(emptyList())
        set(v) { p.edit().putString("tabletas", JSONArray().apply { v.forEach { put(it.toJson()) } }.toString()).apply() }

    var ultimoEnvio: Long
        get() = p.getLong("ultimo_envio", 0L)
        set(v) { p.edit().putLong("ultimo_envio", v).apply() }

    var ultimoError: String
        get() = p.getString("ultimo_error", "").orEmpty()
        set(v) { p.edit().putString("ultimo_error", v).apply() }

    /** Alarma (ms programados) para la que ya sonó el móvil, para no sonar dos veces. */
    var sonadaPara: Long
        get() = p.getLong("sonada_para", 0L)
        set(v) { p.edit().putLong("sonada_para", v).apply() }

    // Llamadas: estado anterior para distinguir perdidas de contestadas
    var estadoTelefono: String
        get() = p.getString("tel_estado", "IDLE").orEmpty()
        set(v) { p.edit().putString("tel_estado", v).apply() }

    var ultimoLlamante: String
        get() = p.getString("tel_quien", "").orEmpty()
        set(v) { p.edit().putString("tel_quien", v).apply() }

    var ultimoNumero: String
        get() = p.getString("tel_numero", "").orEmpty()
        set(v) { p.edit().putString("tel_numero", v).apply() }

    var guiaVista: Boolean
        get() = p.getBoolean("guia_vista", false)
        set(v) { p.edit().putBoolean("guia_vista", v).apply() }

    // v2: resumen de la noche
    /** v3: a qué persona de la casa pertenece este móvil (firma las notas). */
    var yo: String
        get() = p.getString("yo", "")!!
        set(v) { p.edit().putString("yo", v).apply() }

    var resumenNoche: Boolean
        get() = p.getBoolean("resumen_noche", true)
        set(v) { p.edit().putBoolean("resumen_noche", v).apply() }

    var enviarBateria: Boolean
        get() = p.getBoolean("enviar_bateria", true)
        set(v) { p.edit().putBoolean("enviar_bateria", v).apply() }

    // Noticias de VPO ya vistas (igual que en la tablet), para marcar las nuevas
    override fun vpoVistas(): Map<String, Long> = runCatching {
        val o = JSONObject(p.getString("vpo_vistas", "{}")!!)
        o.keys().asSequence().associateWith { o.getLong(it) }
    }.getOrDefault(emptyMap())

    override fun guardarVpoVistas(m: Map<String, Long>) {
        p.edit().putString("vpo_vistas", JSONObject(m as Map<*, *>).toString()).apply()
    }

    fun nocheJson(): JSONObject = runCatching { JSONObject(p.getString("noche", "{}")!!) }.getOrDefault(JSONObject())
    fun guardarNoche(o: JSONObject) { p.edit().putString("noche", o.toString()).apply() }
}

/** Buscar tablets por NSD y hablar con ellas. Todo bloqueante: llamar fuera del hilo principal. */
object Conexion {

    /** Busca tablets durante [ms] milisegundos. */
    fun buscar(context: Context, ms: Long = 4_000L): List<Tableta> {
        val nsd = context.getSystemService(NsdManager::class.java) ?: return emptyList()
        val encontradas = java.util.concurrent.CopyOnWriteArrayList<Tableta>()
        val pendientes = java.util.concurrent.CopyOnWriteArrayList<NsdServiceInfo>()
        val fin = CountDownLatch(1)
        val l = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(t: String) {}
            override fun onDiscoveryStopped(t: String) {}
            override fun onStartDiscoveryFailed(t: String, e: Int) { fin.countDown() }
            override fun onStopDiscoveryFailed(t: String, e: Int) {}
            override fun onServiceLost(s: NsdServiceInfo) {}
            override fun onServiceFound(s: NsdServiceInfo) { pendientes.add(s) }
        }
        runCatching { nsd.discoverServices(Protocolo.SERVICIO, NsdManager.PROTOCOL_DNS_SD, l) }
        fin.await(ms, TimeUnit.MILLISECONDS)
        runCatching { nsd.stopServiceDiscovery(l) }
        // Resolver una a una (NSD solo admite una resolución a la vez en Android antiguos)
        for (s in pendientes.distinctBy { it.serviceName }) {
            val hecho = CountDownLatch(1)
            @Suppress("DEPRECATION")
            runCatching {
                nsd.resolveService(s, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(si: NsdServiceInfo, e: Int) { hecho.countDown() }
                    override fun onServiceResolved(si: NsdServiceInfo) {
                        val host = si.host?.hostAddress
                        if (host != null && !host.contains(':')) encontradas.add(Tableta(si.serviceName, host, si.port))
                        hecho.countDown()
                    }
                })
            }
            hecho.await(3, TimeUnit.SECONDS)
        }
        // Confirmar con /ping y saber si es v1 o v2
        val ok = encontradas.distinctBy { it.url }.mapNotNull { t -> ping(t) }
        if (ok.isNotEmpty()) {
            val alm = AlmacenMovil(context)
            alm.tabletas = (ok + alm.tabletas.filter { v -> ok.none { it.puerto == v.puerto } }).distinctBy { it.puerto }
        }
        return ok
    }

    /** Configuración que tiene la tablet (para compartirla entre varios móviles de la familia). */
    fun configTablet(context: Context): com.tabletcontrol.comun.ConfigPanel? {
        for (t in AlmacenMovil(context).tabletas) {
            runCatching { com.tabletcontrol.comun.ConfigPanel.fromJson(JSONObject(Http.get("${t.url}/config", 3_000))) }.getOrNull()?.let { return it }
        }
        return null
    }

    /** Ficha completa de la primera tablet que responda en la wifi (GET /estado). */
    fun estadoTablet(context: Context, timeoutMs: Int = 3_000): JSONObject? {
        for (t in AlmacenMovil(context).tabletas) {
            runCatching { JSONObject(Http.get("${t.url}/estado", timeoutMs)) }.getOrNull()?.let { return it.put("_via", "wifi") }
        }
        return null
    }

    fun ping(t: Tableta): Tableta? = runCatching {
        val o = JSONObject(Http.get("${t.url}/ping", 3_000))
        t.copy(nombre = o.optString("nombre", t.nombre), sabor = o.optString("sabor"))
    }.getOrNull()

    /** Añadir a mano "192.168.1.50" o "192.168.1.50:8766". */
    fun manual(context: Context, texto: String): Tableta? {
        val limpio = texto.trim().removePrefix("http://").trimEnd('/')
        val host = limpio.substringBefore(':')
        val puertos = limpio.substringAfter(':', "").toIntOrNull()?.let { listOf(it) } ?: listOf(Protocolo.PUERTO_V1, Protocolo.PUERTO_V2, Protocolo.PUERTO_V3, Protocolo.PUERTO_DEV)
        val ok = puertos.mapNotNull { ping(Tableta("Panel", host, it)) }
        if (ok.isEmpty()) return null
        val alm = AlmacenMovil(context)
        alm.tabletas = (ok + alm.tabletas).distinctBy { it.puerto }
        return ok.first()
    }

    /** Tablets conocidas que responden; si ninguna responde, se vuelve a buscar. */
    fun alcanzables(context: Context, buscarSiNo: Boolean = true): List<Tableta> {
        val conocidas = AlmacenMovil(context).tabletas.mapNotNull { ping(it) }
        if (conocidas.isNotEmpty() || !buscarSiNo) return conocidas
        return buscar(context, 3_000L)
    }

    /** Envía la configuración a todas las tablets. Devuelve cuántas la recibieron. */
    fun enviarConfig(context: Context, cfg: ConfigPanel): Int {
        val alm = AlmacenMovil(context)
        var n = 0
        for (t in alcanzables(context)) {
            if (runCatching { Http.post("${t.url}/config", cfg.toJson().toString(), 5_000) }.isSuccess) n++
        }
        if (n > 0) { alm.ultimoEnvio = System.currentTimeMillis(); alm.ultimoError = "" }
        else alm.ultimoError = "No se encontró la tablet en la wifi"
        return n
    }

    fun enviar(context: Context, ruta: String, cuerpo: JSONObject, buscarSiNo: Boolean = false): Int =
        alcanzables(context, buscarSiNo).count { t -> runCatching { Http.post("${t.url}$ruta", cuerpo.toString(), 4_000) }.isSuccess }

    /**
     * Estados de alarma de las tablets conocidas (vacío = ninguna responde).
     * Rápido a propósito (sin buscar por la red): se usa justo cuando salta la alarma y
     * Android solo deja unos segundos para empezar a sonar.
     */
    fun estadosAlarma(context: Context, timeoutMs: Int = 2_500): List<EstadoAlarma> =
        AlmacenMovil(context).tabletas.mapNotNull { t ->
            runCatching { EstadoAlarma.fromJson(JSONObject(Http.get("${t.url}/alarma", timeoutMs))) }.getOrNull()
        }
}
