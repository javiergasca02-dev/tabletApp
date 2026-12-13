package com.tabletcontrol.datos

import com.tabletcontrol.comun.R
import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.Destino
import com.tabletcontrol.comun.horaTexto
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Calendar

// Qué ponerse: mismas reglas que RopaTiempo (umbrales de abrigo, sudadera y lluvia
// sobre la sensación térmica mínima de las horas que pasas fuera).

enum class Prenda(val icono: Int, val nombre: String, val color: Long) {
    CAMISETA(R.drawable.g_camiseta, "Camiseta", 0xFF81C784),
    CAPA_FINA(R.drawable.g_jersey_fino, "Jersey o sudadera fina", 0xFF64B5F6),
    CAPA_GRUESA(R.drawable.g_jersey_grueso, "Jersey o sudadera gorda", 0xFF42A5F5),
    ABRIGO_FINO(R.drawable.g_abrigo_fino, "Abrigo fino", 0xFFFFB74D),
    ABRIGO_GRUESO(R.drawable.g_abrigo_grueso, "Abrigo gordo", 0xFFFF8A65),
    PANTALON(R.drawable.g_pantalon, "Pantalón largo", 0xFF90A4AE),
    CORTO(R.drawable.g_corto, "Pantalón corto", 0xFFA1887F),
    ZAPATILLAS(R.drawable.g_calzado, "Zapatillas", 0xFFB0BEC5),
    BOTAS(R.drawable.g_botas, "Botas", 0xFF8D6E63),
    SANDALIAS(R.drawable.g_sandalias, "Sandalias", 0xFFFFCC80),
    GORRO(R.drawable.g_gorro, "Gorro y guantes", 0xFFCE93D8),
    PARAGUAS(R.drawable.g_paraguas, "Paraguas", 0xFF4FC3F7)
}

/**
 * Escalera de capas de RopaTiempo según la sensación térmica mínima (umbrales ajustables desde el móvil):
 *  0 nada encima · 1 capa fina · 2 capa gruesa · 3 capa fina + abrigo fino ·
 *  4 capa fina + abrigo grueso · 5 todo grueso
 */
fun nivelCapas(sens: Double, c: ConfigPanel): Int = when {
    sens >= c.umbralSudadera -> 0
    sens >= c.umbralCapaGruesa -> 1
    sens >= c.umbralAbrigo -> 2
    sens >= c.umbralAbrigoGrueso -> 3
    sens >= c.umbralTodoGrueso -> 4
    else -> 5
}

fun prendasDeNivel(n: Int): List<Prenda> = when (n) {
    0 -> listOf(Prenda.CAMISETA)
    1 -> listOf(Prenda.CAMISETA, Prenda.CAPA_FINA)
    2 -> listOf(Prenda.CAMISETA, Prenda.CAPA_GRUESA)
    3 -> listOf(Prenda.CAMISETA, Prenda.CAPA_FINA, Prenda.ABRIGO_FINO)
    4 -> listOf(Prenda.CAMISETA, Prenda.CAPA_FINA, Prenda.ABRIGO_GRUESO)
    else -> listOf(Prenda.CAMISETA, Prenda.CAPA_GRUESA, Prenda.ABRIGO_GRUESO)
}

fun textoNivel(n: Int): String = when (n) {
    0 -> "Manga corta, sin nada encima"
    1 -> "Jersey o sudadera fina"
    2 -> "Jersey o sudadera gorda"
    3 -> "Jersey fino + abrigo fino"
    4 -> "Jersey fino + abrigo gordo"
    else -> "Jersey gordo + abrigo gordo"
}

data class TramoRopa(
    val nombre: String,
    val desdeMin: Int,
    val hastaMin: Int,
    val minSens: Double,
    val maxSens: Double,
    val lluviaMax: Int,
    val horaLluvia: String?,
    val destino: Destino?
)

data class PlanRopa(
    /** "Hoy" o "Mañana". */
    val paraCuando: String,
    val fecha: LocalDate,
    val tramos: List<TramoRopa>,
    /** Lo que te pones, de dentro afuera, más pantalón y calzado. */
    val prendas: List<Prenda>,
    /** Extras: gorro, paraguas. */
    val extras: List<Prenda>,
    val nivel: Int,
    val resumen: String,
    /** "Si vas a estar parado o a la sombra, mejor..." cuando estás justo en el límite. */
    val consejo: String?,
    val notas: List<String>,
    val minSens: Double,
    val maxSens: Double
)

fun diaCalendar(fecha: LocalDate): Int = when (fecha.dayOfWeek) {
    DayOfWeek.MONDAY -> Calendar.MONDAY
    DayOfWeek.TUESDAY -> Calendar.TUESDAY
    DayOfWeek.WEDNESDAY -> Calendar.WEDNESDAY
    DayOfWeek.THURSDAY -> Calendar.THURSDAY
    DayOfWeek.FRIDAY -> Calendar.FRIDAY
    DayOfWeek.SATURDAY -> Calendar.SATURDAY
    else -> Calendar.SUNDAY
}

/** A partir de las 21 h el panel ya piensa en mañana. */
fun fechaDelPlan(ahora: LocalDateTime): LocalDate =
    if (ahora.hour >= 21) ahora.toLocalDate().plusDays(1) else ahora.toLocalDate()

fun planRopa(cfg: ConfigPanel, tiempo: InfoTiempo, ahora: LocalDateTime = LocalDateTime.now()): PlanRopa? {
    val fecha = fechaDelPlan(ahora)
    val hoy = fecha == ahora.toLocalDate()
    val destinos = cfg.destinosDe(diaCalendar(fecha))
        .filter { !hoy || it.hastaMin > ahora.hour * 60 + ahora.minute }

    val tramos = mutableListOf<TramoRopa>()
    val notas = mutableListOf<String>()

    if (destinos.isEmpty()) {
        // Día sin salidas fijas: lo que queda de día en casa (hasta las 21 h)
        val desde = if (hoy) ahora.withMinute(0) else fecha.atTime(9, 0)
        val hasta = fecha.atTime(21, 0)
        val horas = tiempo.casa.horasEntre(desde, hasta)
        if (horas.isEmpty()) return null
        tramos += tramoDe(tiempo.casa.nombre, horas, desde.hour * 60, 21 * 60, cfg, null)
    } else {
        for (d in destinos) {
            val prev = tiempo.destinos[d.id] ?: tiempo.casa
            // Desde 1 h antes de llegar (el trayecto) hasta 1 h después de salir
            val desde = fecha.atTime(LocalTime.of((d.desdeMin / 60 - 1).coerceAtLeast(0), 0))
            val hasta = fecha.atTime(LocalTime.of(((d.hastaMin + 59) / 60 + 1).coerceAtMost(23), 0))
            val horas = prev.horasEntre(if (hoy && desde.isBefore(ahora)) ahora.withMinute(0) else desde, hasta)
            if (horas.isEmpty()) continue
            tramos += tramoDe(d.nombre, horas, d.desdeMin, d.hastaMin, cfg, d)

            // Lluvia en el trayecto si vas en moto, bici o andando
            if (d.modo.alAireLibre) {
                val ida = prev.horasEntre(fecha.atTime(LocalTime.of((d.desdeMin / 60 - 1).coerceAtLeast(0), 0)), fecha.atTime(LocalTime.of((d.desdeMin / 60 + 1).coerceAtMost(23), 0)))
                val vuelta = prev.horasEntre(fecha.atTime(LocalTime.of(d.hastaMin / 60, 0)), fecha.atTime(LocalTime.of((d.hastaMin / 60 + 2).coerceAtMost(23), 0)))
                if (ida.any { it.lluvia >= cfg.umbralLluvia }) notas += "${d.modo.emoji} Puede llover en la ida a ${d.nombre}"
                if (vuelta.any { it.lluvia >= cfg.umbralLluvia }) notas += "${d.modo.emoji} Puede llover en la vuelta de ${d.nombre}"
            }
        }
    }
    if (tramos.isEmpty()) return null

    val min = tramos.minOf { it.minSens }
    val max = tramos.maxOf { it.maxSens }
    val lluvia = tramos.any { it.lluviaMax >= cfg.umbralLluvia }

    val nivel = nivelCapas(min, cfg)
    val prendas = prendasDeNivel(nivel).toMutableList()
    // Pantalón y calzado (como RopaTiempo: corto a partir de 24° de máxima sin lluvia)
    prendas += if (max >= 24 && !lluvia) Prenda.CORTO else Prenda.PANTALON
    prendas += when {
        lluvia && tramos.any { it.lluviaMax >= 70 } -> Prenda.BOTAS
        max >= 26 && !lluvia -> Prenda.SANDALIAS
        else -> Prenda.ZAPATILLAS
    }
    val extras = mutableListOf<Prenda>()
    if (min <= 2) extras += Prenda.GORRO
    if (lluvia) extras += Prenda.PARAGUAS

    // Justo en el límite (a menos de 1,5°): parado o a la sombra se nota el escalón siguiente
    val siguienteUmbral = listOf(cfg.umbralSudadera, cfg.umbralCapaGruesa, cfg.umbralAbrigo, cfg.umbralAbrigoGrueso, cfg.umbralTodoGrueso)
        .getOrNull(nivel)
    val consejo = if (nivel < 5 && siguienteUmbral != null && min - siguienteUmbral < 1.5)
        "Si vas a estar parado o a la sombra: ${textoNivel(nivel + 1).lowercase()}" else null

    if (max - min >= 8) notas += "De ${grados(min)} a ${grados(max)}: mejor capas que puedas quitarte"
    val viento = tramos.mapNotNull { t ->
        (tiempo.destinos[t.destino?.id] ?: tiempo.casa).horasEntre(fecha.atTime(t.desdeMin / 60, 0), fecha.atTime((t.hastaMin / 60).coerceAtMost(23), 0)).maxOfOrNull { it.viento }
    }.maxOrNull() ?: 0.0
    if (viento >= 30) notas += "💨 Viento de hasta ${Math.round(viento)} km/h"
    tiempo.casa.dia(fecha)?.let { if (it.uv >= 6) notas += "😎 Índice UV ${Math.round(it.uv)}: gafas y crema" }

    val resumen = textoNivel(nivel) + (if (lluvia) " · paraguas" else "")
    return PlanRopa(if (hoy) "Hoy" else "Mañana", fecha, tramos, prendas, extras, nivel, resumen, consejo, notas, min, max)
}

private fun tramoDe(nombre: String, horas: List<HoraTiempo>, desde: Int, hasta: Int, cfg: ConfigPanel, d: Destino?): TramoRopa {
    val lluviosas = horas.filter { it.lluvia >= cfg.umbralLluvia }
    return TramoRopa(
        nombre, desde, hasta,
        horas.minOf { it.sensacion }, horas.maxOf { it.sensacion },
        horas.maxOf { it.lluvia },
        lluviosas.firstOrNull()?.let { horaTexto(it.t.hour * 60) },
        d
    )
}

fun TramoRopa.texto(umbralLluvia: Int): String = buildString {
    append("$nombre ${horaTexto(desdeMin).removeSuffix(":00")}–${horaTexto(hastaMin).removeSuffix(":00")} h: ")
    append("${grados(minSens)} a ${grados(maxSens)}")
    if (lluviaMax >= umbralLluvia) append(" · 🌧 $lluviaMax %" + (horaLluvia?.let { " desde las $it" } ?: ""))
}
