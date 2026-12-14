package com.tabletcontrol

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Versión 3 · "Panel de casa": lo que hace la tablet además de informar.
 *  - Notas de casa y lista de la compra: llegan del móvil; en la tablet se marcan como vistas / se tachan
 *    y el móvil lo ve (en la ficha de la tablet).
 *  - Temporizadores de cocina (desde la tablet o el móvil) con aviso sonoro.
 *  - Sonidos para dormir (lluvia, mar, ruido marrón, ruido blanco) generados en la propia tablet, sin internet.
 *  - Marco de fotos: las fotos que mandas desde el móvil, cuando nadie toca la pantalla.
 */
data class Temporizador(val id: String, val nombre: String, val minutos: Int, val fin: Long)

data class SonidoActivo(val tipo: TipoSonido, val hasta: Long)

enum class TipoSonido(val id: String, val titulo: String, val emoji: String) {
    LLUVIA("lluvia", "Lluvia", "🌧"),
    MAR("mar", "Mar", "🌊"),
    MARRON("marron", "Ruido profundo", "🌑"),
    BLANCO("blanco", "Ruido blanco", "⚪");

    companion object { fun de(id: String) = entries.firstOrNull { it.id == id } ?: LLUVIA }
}

data class EstadoCasa(
    val notasVistas: Set<String> = emptySet(),
    val compraHechos: Set<String> = emptySet(),
    val temporizadores: List<Temporizador> = emptyList(),
    /** Temporizador que acaba de terminar y está sonando. */
    val timbre: Temporizador? = null,
    val sonido: SonidoActivo? = null,
    val fotos: Int = 0,
    /** Fotos predefinidas (paisajes) ya descargadas. */
    val fotosDef: Int = 0,
    val ultimoToque: Long = System.currentTimeMillis()
)

object Casa {
    private val _estado = MutableStateFlow(EstadoCasa())
    val estado: StateFlow<EstadoCasa> = _estado
    val actual: EstadoCasa get() = _estado.value

    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var iniciado = false
    private lateinit var app: Context

    private fun prefs() = app.getSharedPreferences("casa", Context.MODE_PRIVATE)

    fun iniciar(context: Context) {
        if (iniciado) return
        iniciado = true
        app = context.applicationContext
        val p = prefs()
        _estado.update {
            it.copy(
                notasVistas = p.getStringSet("notas_vistas", emptySet())!!.toSet(),
                compraHechos = p.getStringSet("compra_hechos", emptySet())!!.toSet(),
                temporizadores = leerTemporizadores(p.getString("temporizadores", "[]")!!),
                fotos = fotos().size,
                fotosDef = predefinidas().size
            )
        }
        // Fotos predefinidas: se descargan poco a poco y se renuevan unas pocas cada día
        ambito.launch(Dispatchers.IO) {
            while (isActive) {
                runCatching { descargarPredefinidas() }
                delay(6 * 60 * 60_000L)
            }
        }
        // Reloj de los temporizadores
        ambito.launch {
            while (isActive) {
                val ahora = System.currentTimeMillis()
                val vencido = actual.temporizadores.firstOrNull { it.fin <= ahora }
                if (vencido != null) {
                    _estado.update { e -> e.copy(temporizadores = e.temporizadores - vencido, timbre = vencido) }
                    guardarTemporizadores()
                    sonarTimbre()
                    Pantalla.despertar(app, 3)
                }
                delay(1_000L)
            }
        }
    }

    fun tocar() = _estado.update { it.copy(ultimoToque = System.currentTimeMillis()) }

    // ---------------------------------------------------------------- Notas y compra

    fun marcarNota(id: String) {
        _estado.update { it.copy(notasVistas = it.notasVistas + id) }
        prefs().edit().putStringSet("notas_vistas", actual.notasVistas).apply()
    }

    fun tacharCompra(id: String) {
        _estado.update { it.copy(compraHechos = if (id in it.compraHechos) it.compraHechos - id else it.compraHechos + id) }
        prefs().edit().putStringSet("compra_hechos", actual.compraHechos).apply()
    }

    /** Al llegar una configuración nueva se olvidan las marcas de notas y cosas que ya no existen. */
    fun limpiar(notas: Set<String>, compra: Set<String>) {
        _estado.update { it.copy(notasVistas = it.notasVistas intersect notas, compraHechos = it.compraHechos intersect compra) }
        prefs().edit().putStringSet("notas_vistas", actual.notasVistas).putStringSet("compra_hechos", actual.compraHechos).apply()
    }

    // ---------------------------------------------------------------- Temporizadores

    fun temporizador(minutos: Int, nombre: String = "") {
        val t = Temporizador(UUID.randomUUID().toString().take(6), nombre.ifBlank { "$minutos min" }, minutos,
            System.currentTimeMillis() + minutos * 60_000L)
        _estado.update { it.copy(temporizadores = (it.temporizadores + t).sortedBy { x -> x.fin }.takeLast(4)) }
        guardarTemporizadores()
    }

    fun quitarTemporizador(id: String) {
        _estado.update { it.copy(temporizadores = it.temporizadores.filter { t -> t.id != id }) }
        guardarTemporizadores()
    }

    private var tono: ToneGenerator? = null
    private var timbreJob: Job? = null

    private fun sonarTimbre() {
        timbreJob?.cancel()
        timbreJob = ambito.launch {
            val g = runCatching { ToneGenerator(AudioManager.STREAM_ALARM, 90) }.getOrNull()
            tono = g
            // Pitidos durante un minuto como mucho
            repeat(30) {
                if (actual.timbre == null) return@launch
                runCatching { g?.startTone(ToneGenerator.TONE_PROP_BEEP2, 600) }
                delay(2_000L)
            }
            pararTimbre()
        }
    }

    fun pararTimbre() {
        _estado.update { it.copy(timbre = null) }
        timbreJob?.cancel()
        runCatching { tono?.release() }
        tono = null
    }

    private fun guardarTemporizadores() {
        val a = JSONArray()
        actual.temporizadores.forEach { a.put(JSONObject().put("id", it.id).put("nombre", it.nombre).put("minutos", it.minutos).put("fin", it.fin)) }
        prefs().edit().putString("temporizadores", a.toString()).apply()
    }

    private fun leerTemporizadores(s: String): List<Temporizador> = runCatching {
        val a = JSONArray(s)
        (0 until a.length()).map { a.getJSONObject(it) }.map { Temporizador(it.getString("id"), it.getString("nombre"), it.getInt("minutos"), it.getLong("fin")) }
            .filter { it.fin > System.currentTimeMillis() }
    }.getOrDefault(emptyList())

    // ---------------------------------------------------------------- Sonidos para dormir

    private var ruidoJob: Job? = null

    fun sonido(tipo: TipoSonido, minutos: Int) {
        pararSonido()
        val hasta = System.currentTimeMillis() + minutos.coerceIn(5, 600) * 60_000L
        _estado.update { it.copy(sonido = SonidoActivo(tipo, hasta)) }
        ruidoJob = ambito.launch(Dispatchers.IO) { generar(tipo, hasta) }
    }

    fun pararSonido() {
        ruidoJob?.cancel()
        ruidoJob = null
        _estado.update { it.copy(sonido = null) }
    }

    /** Ruido generado al momento (no ocupa espacio ni necesita internet). */
    private suspend fun generar(tipo: TipoSonido, hasta: Long) {
        val tasa = 22_050
        val minBuf = AudioTrack.getMinBufferSize(tasa, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = AudioTrack(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(),
            AudioFormat.Builder().setSampleRate(tasa).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
            maxOf(minBuf, tasa), AudioTrack.MODE_STREAM, AudioManager.AUDIO_SESSION_ID_GENERATE
        )
        val buf = ShortArray(2048)
        // Filtros: rosa (Paul Kellet) y marrón (integrador con fuga)
        var b0 = 0.0; var b1 = 0.0; var b2 = 0.0; var b3 = 0.0; var b4 = 0.0; var b5 = 0.0; var b6 = 0.0
        var marron = 0.0
        var n = 0L
        val inicio = System.currentTimeMillis()
        try {
            track.play()
            while (currentCoroutineContext().isActive) {
                val ahora = System.currentTimeMillis()
                if (ahora >= hasta) break
                // Entra en 5 s y se va apagando el último minuto
                val vol = minOf(1.0, (ahora - inicio) / 5_000.0, (hasta - ahora) / 60_000.0).coerceIn(0.0, 1.0)
                for (i in buf.indices) {
                    val w = Random.nextDouble(-1.0, 1.0)
                    val x = when (tipo) {
                        TipoSonido.BLANCO -> w * 0.35
                        TipoSonido.LLUVIA -> {
                            b0 = 0.99886 * b0 + w * 0.0555179; b1 = 0.99332 * b1 + w * 0.0750759
                            b2 = 0.96900 * b2 + w * 0.1538520; b3 = 0.86650 * b3 + w * 0.3104856
                            b4 = 0.55000 * b4 + w * 0.5329522; b5 = -0.7616 * b5 - w * 0.0168980
                            val rosa = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + w * 0.5362) * 0.11
                            b6 = w * 0.115926
                            // Gotas sueltas
                            rosa + if (Random.nextInt(3000) == 0) Random.nextDouble(-0.6, 0.6) else 0.0
                        }
                        TipoSonido.MARRON, TipoSonido.MAR -> {
                            marron = (marron + w * 0.02) * 0.998
                            val base = marron * 3.2
                            if (tipo == TipoSonido.MAR) {
                                // Olas: sube y baja cada ~9 s
                                val o = 0.5 + 0.5 * sin(2 * PI * n / (tasa * 9.0))
                                base * (0.25 + 0.75 * o * o)
                            } else base
                        }
                    }
                    n++
                    buf[i] = (x.coerceIn(-1.0, 1.0) * vol * 26_000).toInt().toShort()
                }
                track.write(buf, 0, buf.size)
            }
        } catch (_: Exception) {
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
            if (System.currentTimeMillis() >= hasta) _estado.update { it.copy(sonido = null) }
        }
    }

    // ---------------------------------------------------------------- Marco de fotos

    private fun carpeta(): File = File(app.filesDir, "fotos").apply { mkdirs() }

    fun fotos(): List<File> = carpeta().listFiles { f -> f.name.endsWith(".jpg") }?.sortedBy { it.name } ?: emptyList()

    /** Guarda una foto (JPEG en base64) y deja como mucho 60. */
    fun guardarFoto(base64: String): Boolean {
        val bytes = runCatching { Base64.decode(base64, Base64.DEFAULT) }.getOrNull() ?: return false
        if (bytes.size < 1_000) return false
        File(carpeta(), "${System.currentTimeMillis()}.jpg").writeBytes(bytes)
        val todas = fotos()
        if (todas.size > 60) todas.take(todas.size - 60).forEach { it.delete() }
        _estado.update { it.copy(fotos = fotos().size) }
        return true
    }

    fun borrarFotos() {
        fotos().forEach { it.delete() }
        _estado.update { it.copy(fotos = 0) }
    }

    // ---- Fotos predefinidas: paisajes de Lorem Picsum (fotos libres de Unsplash), guardadas en la tablet

    private val IDS_PAISAJES = listOf(
        10, 11, 13, 14, 15, 16, 17, 18, 19, 28, 29, 37, 39, 43, 47, 49, 54, 57, 58, 59, 61, 65, 67, 71, 74, 76, 82, 84,
        87, 92, 95, 100, 101, 103, 104, 106, 110, 112, 116, 117, 118, 120, 122, 124, 127, 128, 129, 134, 135, 136, 137,
        141, 142, 143, 144, 147, 151, 152, 153, 155, 162, 164, 165, 167, 168, 170, 175, 177, 178, 184, 185, 188, 190, 191
    )
    private const val CUANTAS_PREDEFINIDAS = 24

    private fun carpetaDef(): File = File(app.filesDir, "fotos_def").apply { mkdirs() }

    fun predefinidas(): List<File> = carpetaDef().listFiles { f -> f.name.endsWith(".jpg") }?.sortedBy { it.lastModified() } ?: emptyList()

    /** Fotos para el marco según lo elegido en el móvil (si la opción elegida no tiene fotos, usa la otra). */
    fun fotosMarco(fuente: String): List<File> {
        val mias = fotos()
        val def = predefinidas()
        return when (fuente) {
            "mias" -> mias.ifEmpty { def }
            "ambas" -> mias + def
            else -> def.ifEmpty { mias }
        }
    }

    private fun descargarPredefinidas() {
        val dir = carpetaDef()
        var tengo = predefinidas()
        // Cada día se cambian 4 por otras nuevas (las más antiguas se van)
        val hoyMs = System.currentTimeMillis()
        val renovar = prefs().getLong("def_renovado", 0L)
        if (tengo.size >= CUANTAS_PREDEFINIDAS && hoyMs - renovar > 20 * 60 * 60_000L) {
            tengo.take(4).forEach { it.delete() }
            prefs().edit().putLong("def_renovado", hoyMs).apply()
            tengo = predefinidas()
        }
        val usados = tengo.map { it.nameWithoutExtension }.toSet()
        val faltan = IDS_PAISAJES.shuffled().filter { "p$it" !in usados }.take((CUANTAS_PREDEFINIDAS - tengo.size).coerceAtLeast(0))
        for (id in faltan) {
            val bytes = runCatching { bajar("https://picsum.photos/id/$id/1280/800.jpg") }.getOrNull() ?: continue
            if (bytes.size < 5_000) continue
            File(dir, "p$id.jpg").writeBytes(bytes)
            _estado.update { it.copy(fotosDef = predefinidas().size) }
        }
    }

    private fun bajar(url: String): ByteArray {
        var u = url
        repeat(4) {
            val c = java.net.URL(u).openConnection() as java.net.HttpURLConnection
            try {
                c.connectTimeout = 15_000; c.readTimeout = 30_000
                c.instanceFollowRedirects = false
                c.setRequestProperty("User-Agent", "PanelTablet/3")
                val code = c.responseCode
                if (code in 300..399) { u = java.net.URL(java.net.URL(u), c.getHeaderField("Location")).toString(); return@repeat }
                if (code !in 200..299) throw java.io.IOException("HTTP $code")
                return c.inputStream.use { it.readBytes() }
            } finally { c.disconnect() }
        }
        throw java.io.IOException("Demasiadas redirecciones")
    }

    /** Carga reducida para no llenar la memoria de la tablet (Android 7, 1,5 GB). */
    fun cargar(f: File, maxLado: Int = 1280): Bitmap? = runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        var s = 1
        while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= maxLado) s *= 2
        BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = s })
    }.getOrNull()

    /** Para la ficha que ve el móvil. */
    fun json(): JSONObject {
        val e = actual
        return JSONObject()
            .put("notasVistas", JSONArray(e.notasVistas.toList()))
            .put("compraHechos", JSONArray(e.compraHechos.toList()))
            .put("temporizadores", JSONArray().apply { e.temporizadores.forEach { put(JSONObject().put("nombre", it.nombre).put("fin", it.fin)) } })
            .put("sonido", e.sonido?.let { JSONObject().put("tipo", it.tipo.id).put("hasta", it.hasta) } ?: JSONObject.NULL)
            .put("fotos", e.fotos)
            .put("fotosDef", e.fotosDef)
    }
}
