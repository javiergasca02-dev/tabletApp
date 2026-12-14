package com.tabletcontrol.datos

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

// Agenda: los calendarios de la cuenta de Google que tengas en la tablet (Ajustes > Cuentas).
// Se leen directamente del sistema, sin internet ni claves. Exámenes: eventos cuyo título
// contiene "examen", "parcial", "final" o "exam".

data class Evento(
    val titulo: String,
    val inicio: LocalDateTime,
    val fin: LocalDateTime,
    val todoElDia: Boolean,
    val calendario: String,
    val color: Int,
    val lugar: String
) {
    val esCumple: Boolean get() = calendario.contains("cumple", true) || calendario.contains("birthday", true) ||
        titulo.contains("cumpleaños", true)
    val esExamen: Boolean get() = REGEX_EXAMEN.containsMatchIn(titulo)
    /** Eventos que merecen aviso con días de antelación (v3). */
    val esImportante: Boolean get() = esExamen || esCumple || REGEX_IMPORTANTE.containsMatchIn(titulo)
}

private val REGEX_IMPORTANTE = Regex(
    "(?i)\\b(m[eé]dico|dentista|cita|consulta|hospital|viaje|vuelo|avi[oó]n|tren|boda|entrega|entrevista|" +
        "reuni[oó]n|operaci[oó]n|itv|notar[ií]a|firma|concierto|partido|aniversario|vacaciones|defensa|tfg|tfm|pr[aá]cticas)\\b"
)

private val REGEX_EXAMEN = Regex("(?i)\\b(examen|exámenes|parcial|final|exam|recuperaci[oó]n)\\b")

data class InfoAgenda(
    val hoy: List<Evento>,
    val manana: List<Evento>,
    val proximoExamen: Evento?,
    val examenes: List<Evento>,
    val sinPermiso: Boolean,
    val sinCalendarios: Boolean,
    /** Del día +2 al +7: lo que viene esta semana (v3 avisa de lo importante con tiempo). */
    val semana: List<Evento> = emptyList()
) {
    /** Lo importante de los próximos 7 días (hoy incluido), lo más cercano primero. */
    val importantes: List<Evento> get() = (hoy + manana + semana).filter { it.esImportante }.distinctBy { it.titulo to it.inicio }

    fun diasHastaExamen(hoyFecha: LocalDate = LocalDate.now()): Long? =
        proximoExamen?.let { ChronoUnit.DAYS.between(hoyFecha, it.inicio.toLocalDate()) }
}

fun tienePermisoCalendario(c: Context) =
    c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

suspend fun cargarAgenda(c: Context): InfoAgenda = withContext(Dispatchers.IO) {
    if (!tienePermisoCalendario(c)) return@withContext InfoAgenda(emptyList(), emptyList(), null, emptyList(), true, false)
    val zona = ZoneId.systemDefault()
    val hoy = LocalDate.now()
    val ini = hoy.atStartOfDay(zona).toInstant().toEpochMilli()
    val fin = hoy.plusDays(90).atStartOfDay(zona).toInstant().toEpochMilli()

    val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
        ContentUris.appendId(it, ini)
        ContentUris.appendId(it, fin)
    }.build()
    val cols = arrayOf(
        CalendarContract.Instances.TITLE,
        CalendarContract.Instances.BEGIN,
        CalendarContract.Instances.END,
        CalendarContract.Instances.ALL_DAY,
        CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
        CalendarContract.Instances.DISPLAY_COLOR,
        CalendarContract.Instances.EVENT_LOCATION,
        CalendarContract.Instances.VISIBLE
    )
    val eventos = mutableListOf<Evento>()
    c.contentResolver.query(uri, cols, null, null, CalendarContract.Instances.BEGIN + " ASC")?.use { cur ->
        while (cur.moveToNext()) {
            if (cur.getInt(7) == 0) continue
            val todoDia = cur.getInt(3) == 1
            // Los eventos de todo el día se guardan en UTC
            val z = if (todoDia) ZoneId.of("UTC") else zona
            eventos += Evento(
                titulo = cur.getString(0).orEmpty().ifBlank { "(sin título)" },
                inicio = LocalDateTime.ofInstant(Instant.ofEpochMilli(cur.getLong(1)), z),
                fin = LocalDateTime.ofInstant(Instant.ofEpochMilli(cur.getLong(2)), z),
                todoElDia = todoDia,
                calendario = cur.getString(4).orEmpty(),
                color = cur.getInt(5),
                lugar = cur.getString(6).orEmpty()
            )
        }
    }
    val manana = hoy.plusDays(1)
    fun delDia(d: LocalDate) = eventos.filter { e ->
        val f = e.inicio.toLocalDate()
        f == d || (f.isBefore(d) && e.fin.toLocalDate().isAfter(d))
    }.sortedWith(compareBy({ !it.todoElDia }, { it.inicio }))
    val examenes = eventos.filter { it.esExamen && !it.inicio.toLocalDate().isBefore(hoy) }.distinctBy { it.titulo to it.inicio }
    InfoAgenda(
        hoy = delDia(hoy),
        manana = delDia(manana),
        proximoExamen = examenes.firstOrNull(),
        examenes = examenes.take(5),
        sinPermiso = false,
        sinCalendarios = eventos.isEmpty(),
        semana = eventos.filter { val f = it.inicio.toLocalDate(); f.isAfter(manana) && !f.isAfter(hoy.plusDays(7)) }
    )
}
