package com.tabletcontrol.comun

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/**
 * Configuración del panel. La edita la app del móvil y se envía a la tablet por la wifi de casa.
 * La tablet la guarda y funciona con ella aunque el móvil no esté.
 *
 * Días de la semana: los de java.util.Calendar (DOMINGO=1, LUNES=2 ... SÁBADO=7).
 */

data class Lugar(val nombre: String, val lat: Double, val lon: Double) {
    fun toJson(): JSONObject = JSONObject().put("nombre", nombre).put("lat", lat).put("lon", lon)

    companion object {
        fun fromJson(o: JSONObject?, def: Lugar): Lugar = if (o == null) def else Lugar(
            o.optString("nombre", def.nombre), o.optDouble("lat", def.lat), o.optDouble("lon", def.lon)
        )
    }
}

enum class Modo(val etiqueta: String, val emoji: String) {
    COCHE("Coche", "🚗"),
    MOTO("Moto", "🏍"),
    TRANSPORTE("Transporte público", "🚆"),
    BICI("Bici", "🚲"),
    PIE("A pie", "🚶");

    /** Modos al aire libre: la lluvia del trayecto importa. */
    val alAireLibre: Boolean get() = this == MOTO || this == BICI || this == PIE

    companion object {
        fun de(s: String?): Modo = entries.firstOrNull { it.name == s } ?: COCHE
    }
}

/** Un sitio al que vas ciertos días y horas (trabajo, facultad...). */
data class Destino(
    val id: String,
    val nombre: String,
    val lat: Double,
    val lon: Double,
    val dias: Set<Int>,
    val desdeMin: Int,
    val hastaMin: Int,
    val modo: Modo = Modo.COCHE,
    /** Carreteras para las incidencias de la DGT, separadas por comas: "M-30, A-4". */
    val carreteras: String = "",
    /** Líneas de transporte público: "C-4, L10, 441". */
    val lineas: String = "",
    /** Minutos de colchón al calcular la hora de salida. */
    val margenMin: Int = 10
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("nombre", nombre).put("lat", lat).put("lon", lon)
        .put("dias", JSONArray(dias.sorted()))
        .put("desde", desdeMin).put("hasta", hastaMin)
        .put("modo", modo.name).put("carreteras", carreteras).put("lineas", lineas)
        .put("margen", margenMin)

    val lugar: Lugar get() = Lugar(nombre, lat, lon)

    companion object {
        fun fromJson(o: JSONObject): Destino = Destino(
            id = o.optString("id", o.optString("nombre")),
            nombre = o.optString("nombre"),
            lat = o.optDouble("lat"),
            lon = o.optDouble("lon"),
            dias = o.optJSONArray("dias").enteros().toSet(),
            desdeMin = o.optInt("desde", 8 * 60),
            hastaMin = o.optInt("hasta", 15 * 60),
            modo = Modo.de(o.optString("modo")),
            carreteras = o.optString("carreteras"),
            lineas = o.optString("lineas"),
            margenMin = o.optInt("margen", 10)
        )
    }
}

/**
 * Hora de cada día. [minuto] es la hora a la que se enciende el panel ese día;
 * si [suena] es true, además suena la alarma en la tablet (y el respaldo en el móvil).
 */
data class AlarmaDia(val dia: Int, val minuto: Int, val suena: Boolean) {
    fun toJson(): JSONObject = JSONObject().put("dia", dia).put("minuto", minuto).put("suena", suena)

    companion object {
        fun fromJson(o: JSONObject): AlarmaDia =
            AlarmaDia(o.optInt("dia"), o.optInt("minuto", 7 * 60), o.optBoolean("suena", false))
    }
}

data class Recordatorio(val id: String, val texto: String, val dia: String = "") {
    /** [dia] en formato yyyy-MM-dd; vacío = se muestra siempre hasta que lo borres. */
    fun toJson(): JSONObject = JSONObject().put("id", id).put("texto", texto).put("dia", dia)

    companion object {
        fun fromJson(o: JSONObject) = Recordatorio(o.optString("id"), o.optString("texto"), o.optString("dia"))
    }
}

/**
 * Una acción de tu cartera, para ver en la tablet cuánto ganas respecto a lo invertido.
 * Solo viaja por la wifi de casa (nunca a la nube).
 */
data class Posicion(val simbolo: String, val nombre: String, val cantidad: Double, val invertidoEur: Double) {
    fun toJson(): JSONObject = JSONObject().put("simbolo", simbolo).put("nombre", nombre).put("cantidad", cantidad).put("invertidoEur", invertidoEur)

    companion object {
        fun fromJson(o: JSONObject) = Posicion(o.optString("simbolo"), o.optString("nombre"), o.optDouble("cantidad", 0.0), o.optDouble("invertidoEur", 0.0))
    }
}

/**
 * Una compra o venta. [importeEur]: en una compra, lo que pagaste en total (con comisiones);
 * en una venta, lo que recibiste en total (ya descontadas las comisiones). Solo por la wifi de casa.
 */
data class Operacion(
    val id: String, val fecha: String, val simbolo: String, val nombre: String,
    val compra: Boolean, val cantidad: Double, val importeEur: Double, val nota: String = ""
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("fecha", fecha).put("simbolo", simbolo).put("nombre", nombre)
        .put("compra", compra).put("cantidad", cantidad).put("importeEur", importeEur).put("nota", nota)

    companion object {
        fun fromJson(o: JSONObject) = Operacion(o.optString("id"), o.optString("fecha"), o.optString("simbolo"), o.optString("nombre"),
            o.optBoolean("compra", true), o.optDouble("cantidad", 0.0), o.optDouble("importeEur", 0.0), o.optString("nota"))
    }
}

/** v3 · Una persona de la casa: firma las notas, se le pueden dejar notas y tiene su color. */
data class Persona(val id: String, val nombre: String, val emoji: String = "🙂", val color: Int = 0) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("nombre", nombre).put("emoji", emoji).put("color", color)

    companion object {
        fun fromJson(o: JSONObject) = Persona(o.optString("id"), o.optString("nombre"), o.optString("emoji", "🙂"), o.optInt("color"))
        /** Colores de persona (índice en [color]). */
        val COLORES = listOf(0xFF29B6F6.toInt(), 0xFFFF7043.toInt(), 0xFF66BB6A.toInt(), 0xFFAB47BC.toInt(), 0xFFFFCA28.toInt(), 0xFFEC407A.toInt())
    }
}

/** v3 · Nota de casa ("de la nevera"): un mensaje que se queda en la tablet hasta que lo borras. */
data class Nota(val id: String, val texto: String, val de: String = "", val hora: Long = 0L, val color: Int = 0, val para: String = "") {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("texto", texto).put("de", de).put("hora", hora).put("color", color).put("para", para)

    companion object {
        fun fromJson(o: JSONObject) = Nota(o.optString("id"), o.optString("texto"), o.optString("de"), o.optLong("hora"), o.optInt("color"), o.optString("para"))
    }
}

/** v3 · Algo de la lista de la compra. */
data class ItemCompra(val id: String, val texto: String) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("texto", texto)

    companion object {
        fun fromJson(o: JSONObject) = ItemCompra(o.optString("id"), o.optString("texto"))
    }
}

/** v3 · Tarjetas que puede llevar el panel (el usuario elige cuáles y en qué orden). */
enum class Modulo(val id: String, val titulo: String, val emoji: String, val descripcion: String) {
    ROPA("ropa", "Qué ponerte", "👕", "Tiempo de las horas que pasas fuera y la ropa por capas"),
    SALIDA("salida", "Cuándo salir", "🧭", "Hora de salida e incidencias de tu camino"),
    AGENDA("agenda", "Agenda", "📅", "Tu calendario de hoy y mañana, exámenes"),
    COSAS("cosas", "No te olvides", "📌", "Recordatorios, llamadas perdidas y festivos"),
    NOTAS("notas", "Notas de casa", "📝", "Mensajes para la familia que se quedan en pantalla"),
    COMPRA("compra", "Lista de la compra", "🛒", "Se tacha en la tablet y se ve en el móvil"),
    TEMPORIZADOR("temporizador", "Temporizadores", "⏲️", "Cocina: 3, 5, 10, 15… minutos con un toque"),
    FINANZAS("finanzas", "Mercados", "📈", "Avance, directo y resumen del día; tus fondos"),
    ENTORNO("entorno", "Aire y polen", "🍃", "Calidad del aire, NO₂ y polen"),
    VIVIENDA("vivienda", "Vivienda protegida", "🏠", "VPO abiertas, en tu presupuesto y las más cercanas");

    companion object {
        /** Columnas: [ropa, salida] [mercados, vivienda] [notas, aire]. La agenda va en una barra fina arriba. */
        /** Tres grandes: qué ponerte, el mercado y la vivienda (con mapa). Arriba, la hora y las citas. */
        val POR_DEFECTO = listOf(ROPA, FINANZAS, VIVIENDA)
        private val ANTERIOR = listOf("ropa", "salida", "finanzas", "vivienda", "notas", "entorno")
        /** Lo que venía por defecto antes (para pasar a lo nuevo a quien no lo cambió). */
        val ANTIGUO = listOf("ropa", "salida", "agenda", "notas", "finanzas", "compra")
        fun de(id: String) = entries.firstOrNull { it.id == id }
        /** Listas que venían por defecto antes: quien no las cambió pasa a las de ahora. */
        fun esAntiguo(l: List<String>) = l == ANTIGUO || l == ANTERIOR
    }
}

data class ConfigPanel(
    /** Momento en que se guardó (ms). 0 = valores de fábrica, aún sin configurar desde el móvil. */
    val version: Long = 0L,
    val nombre: String = "",
    val alarmas: List<AlarmaDia> = alarmasPorDefecto(),
    /** Alarma puntual extra (ms) o 0. */
    val alarmaUnica: Long = 0L,
    /** No sonar antes de este momento (ms): "mañana no me despiertes". */
    val silencioHasta: Long = 0L,
    val posponerMin: Int = 5,
    val respaldoActivo: Boolean = true,
    val respaldoMin: Int = 5,
    /** Segundos que tarda el volumen en llegar al máximo. */
    val rampaSeg: Int = 45,
    val minutosDespierto: Int = 60,
    val casa: Lugar = CASA_POR_DEFECTO,
    val destinos: List<Destino> = listOf(GETAFE_POR_DEFECTO),
    // Escalera de capas de RopaTiempo (sensación térmica mínima de las horas que pasas fuera):
    // ≥ sudadera: nada encima · capa fina · capa gruesa · capa fina + abrigo fino ·
    // capa fina + abrigo grueso · todo grueso
    val umbralSudadera: Int = 16,
    val umbralCapaGruesa: Int = 12,
    val umbralAbrigo: Int = 8,
    val umbralAbrigoGrueso: Int = 4,
    val umbralTodoGrueso: Int = 0,
    val umbralLluvia: Int = 40,
    /** Frase de cifrado de finanzas_app (FINANZAS_KEY) para leer tu resumen matinal. */
    val claveFinanzas: String = "",
    val repoFinanzas: String = "javiergasca02-dev/finanzas_app",
    val recordatorios: List<Recordatorio> = emptyList(),
    /** Precio máximo de vivienda (€) para destacar promociones de VPO. */
    val presupuestoVivienda: Int = 250_000,
    val avisarLlamadas: Boolean = true,
    /** Pantalla encendida un rato antes de dormir (resumen del día y lo de mañana). */
    val pantallaNoche: Boolean = true,
    val nocheDesdeMin: Int = 22 * 60,
    /** Código secreto que une móvil y tablet en Firebase (lo crea el móvil). */
    val codigoNube: String = "",
    /** Ya se ha enseñado la guía en la tablet. */
    val guiaVista: Boolean = false,
    // ---- Opciones de la versión 2 (la v1 las ignora) ----
    /** Resumen hablado al apagar la alarma (v2/v3). Apagado salvo que lo actives. */
    val vozResumen: Boolean = false,
    val amanecerMin: Int = 10,
    val modoNoche: Boolean = false,
    val horaDormirMin: Int = 23 * 60 + 30,
    // ---- Versión 3 ("Panel de casa") ----
    /** Tarjetas del panel en orden (las 6 primeras se ven: 3 columnas × 2 filas). */
    val modulos: List<String> = Modulo.POR_DEFECTO.map { it.id },
    val notas: List<Nota> = emptyList(),
    val compra: List<ItemCompra> = emptyList(),
    /** Marco de fotos tras estos minutos sin tocar la pantalla (de día). 0 = nunca. */
    val marcoTrasMin: Int = 10,
    /** Segundos que se ve cada foto. */
    val marcoSeg: Int = 20,
    /** Qué fotos: "predefinidas" (paisajes que descarga la tablet), "mias" o "ambas". */
    val marcoFuente: String = "predefinidas",
    /** Tema de la tablet: "auto" (claro de 8 a 20 h), "claro" u "oscuro". */
    val tema: String = "auto",
    /** Colores del fondo: "hora" (cambia con el día), "mar", "bosque", "lavanda" o "fuego". */
    val paleta: String = "hora",
    /** Personas de la casa (v3). */
    val personas: List<Persona> = emptyList(),
    /** Tu cartera (cantidad e invertido). No se sube a la nube: ver [sinDatosPrivados]. */
    val cartera: List<Posicion> = emptyList(),
    /** Tus compras y ventas (seguimiento de la cartera). Tampoco sube a la nube. */
    val operaciones: List<Operacion> = emptyList()
) {
    /** Lo que se guarda en la nube: todo menos la cartera y las operaciones. */
    fun sinDatosPrivados(): ConfigPanel = copy(cartera = emptyList(), operaciones = emptyList())

    fun toJson(): JSONObject = JSONObject()
        .put("version", version)
        .put("nombre", nombre)
        .put("alarmas", JSONArray().apply { alarmas.forEach { put(it.toJson()) } })
        .put("alarmaUnica", alarmaUnica)
        .put("silencioHasta", silencioHasta)
        .put("posponerMin", posponerMin)
        .put("respaldoActivo", respaldoActivo)
        .put("respaldoMin", respaldoMin)
        .put("rampaSeg", rampaSeg)
        .put("minutosDespierto", minutosDespierto)
        .put("casa", casa.toJson())
        .put("destinos", JSONArray().apply { destinos.forEach { put(it.toJson()) } })
        .put("umbralAbrigo", umbralAbrigo)
        .put("umbralSudadera", umbralSudadera)
        .put("umbralCapaGruesa", umbralCapaGruesa)
        .put("umbralAbrigoGrueso", umbralAbrigoGrueso)
        .put("umbralTodoGrueso", umbralTodoGrueso)
        .put("umbralLluvia", umbralLluvia)
        .put("claveFinanzas", claveFinanzas)
        .put("repoFinanzas", repoFinanzas)
        .put("recordatorios", JSONArray().apply { recordatorios.forEach { put(it.toJson()) } })
        .put("presupuestoVivienda", presupuestoVivienda)
        .put("avisarLlamadas", avisarLlamadas)
        .put("pantallaNoche", pantallaNoche)
        .put("nocheDesdeMin", nocheDesdeMin)
        .put("codigoNube", codigoNube)
        .put("guiaVista", guiaVista)
        .put("vozManana", vozResumen)
        .put("amanecerMin", amanecerMin)
        .put("modoNoche", modoNoche)
        .put("horaDormirMin", horaDormirMin)
        .put("modulos", JSONArray().apply { modulos.forEach { put(it) } })
        .put("notas", JSONArray().apply { notas.forEach { put(it.toJson()) } })
        .put("compra", JSONArray().apply { compra.forEach { put(it.toJson()) } })
        .put("marcoTrasMin", marcoTrasMin)
        .put("marcoSeg", marcoSeg)
        .put("marcoFuente", marcoFuente)
        .put("tema", tema)
        .put("paleta", paleta)
        .put("personas", JSONArray().apply { personas.forEach { put(it.toJson()) } })
        .put("cartera", JSONArray().apply { cartera.forEach { put(it.toJson()) } })
        .put("operaciones", JSONArray().apply { operaciones.forEach { put(it.toJson()) } })

    fun alarmaDe(dia: Int): AlarmaDia = alarmas.firstOrNull { it.dia == dia } ?: AlarmaDia(dia, 7 * 60, false)

    fun destinosDe(dia: Int): List<Destino> = destinos.filter { dia in it.dias }.sortedBy { it.desdeMin }

    companion object {
        val CASA_POR_DEFECTO = Lugar("Pinar de Chamartín", 40.4730, -3.6650)
        val GETAFE_POR_DEFECTO = Destino(
            id = "getafe", nombre = "Getafe", lat = 40.3083, lon = -3.7329,
            dias = setOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY),
            desdeMin = 8 * 60, hastaMin = 15 * 60, modo = Modo.COCHE, carreteras = "M-30, A-4"
        )

        /** Entre semana a las 6:00 y el fin de semana a las 11:00. Sin sonido hasta configurarlo desde el móvil. */
        fun alarmasPorDefecto(): List<AlarmaDia> = (1..7).map { d ->
            val finde = d == Calendar.SATURDAY || d == Calendar.SUNDAY
            AlarmaDia(d, if (finde) 11 * 60 else 6 * 60, false)
        }

        fun fromJson(o: JSONObject): ConfigPanel {
            val d = ConfigPanel()
            val alarmas = o.optJSONArray("alarmas").objetos().map { AlarmaDia.fromJson(it) }
            return ConfigPanel(
                version = o.optLong("version", 0L),
                nombre = o.optString("nombre", ""),
                alarmas = if (alarmas.isEmpty()) d.alarmas else alarmas,
                alarmaUnica = o.optLong("alarmaUnica", 0L),
                silencioHasta = o.optLong("silencioHasta", 0L),
                posponerMin = o.optInt("posponerMin", d.posponerMin),
                respaldoActivo = o.optBoolean("respaldoActivo", d.respaldoActivo),
                respaldoMin = o.optInt("respaldoMin", d.respaldoMin),
                rampaSeg = o.optInt("rampaSeg", d.rampaSeg),
                minutosDespierto = o.optInt("minutosDespierto", d.minutosDespierto),
                casa = Lugar.fromJson(o.optJSONObject("casa"), d.casa),
                destinos = if (o.has("destinos")) o.optJSONArray("destinos").objetos().map { Destino.fromJson(it) } else d.destinos,
                umbralAbrigo = o.optInt("umbralAbrigo", d.umbralAbrigo),
                umbralSudadera = o.optInt("umbralSudadera", d.umbralSudadera),
                umbralCapaGruesa = o.optInt("umbralCapaGruesa", d.umbralCapaGruesa),
                umbralAbrigoGrueso = o.optInt("umbralAbrigoGrueso", d.umbralAbrigoGrueso),
                umbralTodoGrueso = o.optInt("umbralTodoGrueso", d.umbralTodoGrueso),
                umbralLluvia = o.optInt("umbralLluvia", d.umbralLluvia),
                claveFinanzas = o.optString("claveFinanzas", ""),
                repoFinanzas = o.optString("repoFinanzas", d.repoFinanzas),
                recordatorios = o.optJSONArray("recordatorios").objetos().map { Recordatorio.fromJson(it) },
                presupuestoVivienda = o.optInt("presupuestoVivienda", d.presupuestoVivienda),
                avisarLlamadas = o.optBoolean("avisarLlamadas", d.avisarLlamadas),
                pantallaNoche = o.optBoolean("pantallaNoche", d.pantallaNoche),
                nocheDesdeMin = o.optInt("nocheDesdeMin", d.nocheDesdeMin),
                codigoNube = o.optString("codigoNube", ""),
                guiaVista = o.optBoolean("guiaVista", false),
                vozResumen = o.optBoolean("vozManana", d.vozResumen),
                amanecerMin = o.optInt("amanecerMin", d.amanecerMin),
                modoNoche = o.optBoolean("modoNoche", d.modoNoche),
                horaDormirMin = o.optInt("horaDormirMin", d.horaDormirMin),
                modulos = o.optJSONArray("modulos")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { Modulo.de(it) != null } }
                    ?.takeIf { it.isNotEmpty() && !Modulo.esAntiguo(it) } ?: d.modulos,
                notas = o.optJSONArray("notas").objetos().map { Nota.fromJson(it) },
                compra = o.optJSONArray("compra").objetos().map { ItemCompra.fromJson(it) },
                marcoTrasMin = o.optInt("marcoTrasMin", d.marcoTrasMin),
                marcoSeg = o.optInt("marcoSeg", d.marcoSeg),
                marcoFuente = o.optString("marcoFuente", d.marcoFuente),
                tema = o.optString("tema", d.tema),
                paleta = o.optString("paleta", d.paleta),
                personas = o.optJSONArray("personas").objetos().map { Persona.fromJson(it) },
                cartera = o.optJSONArray("cartera").objetos().map { Posicion.fromJson(it) }.filter { it.simbolo.isNotBlank() },
                operaciones = o.optJSONArray("operaciones").objetos().map { Operacion.fromJson(it) }.filter { it.simbolo.isNotBlank() }
            )
        }

        fun fromString(s: String?): ConfigPanel =
            if (s.isNullOrBlank()) ConfigPanel() else runCatching { fromJson(JSONObject(s)) }.getOrElse { ConfigPanel() }
    }
}

internal fun JSONArray?.objetos(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

internal fun JSONArray?.enteros(): List<Int> =
    if (this == null) emptyList() else (0 until length()).map { optInt(it) }

/** "06:05" */
fun horaTexto(minutoDelDia: Int): String = "%02d:%02d".format(minutoDelDia / 60, minutoDelDia % 60)

val NOMBRE_DIA = mapOf(
    Calendar.MONDAY to "Lunes", Calendar.TUESDAY to "Martes", Calendar.WEDNESDAY to "Miércoles",
    Calendar.THURSDAY to "Jueves", Calendar.FRIDAY to "Viernes", Calendar.SATURDAY to "Sábado",
    Calendar.SUNDAY to "Domingo"
)

/** Lunes primero, como en España. */
val DIAS_ORDEN = listOf(
    Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY,
    Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY
)
