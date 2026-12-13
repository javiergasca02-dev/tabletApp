package com.tabletcontrol.datos

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

// Festivos de la ciudad de Madrid (nacionales, autonómicos y locales).
// 2027: Decreto 82/2026 de la Comunidad de Madrid (BOCM 1-10-2026) y fiestas locales de Madrid capital.
// Hay que añadir los de 2028 cuando se publiquen (octubre de 2027).

data class Festivo(val fecha: LocalDate, val nombre: String)

val FESTIVOS_MADRID = listOf(
    Festivo(LocalDate.of(2026, 12, 25), "Navidad"),
    Festivo(LocalDate.of(2027, 1, 1), "Año Nuevo"),
    Festivo(LocalDate.of(2027, 1, 6), "Reyes"),
    Festivo(LocalDate.of(2027, 3, 19), "San José"),
    Festivo(LocalDate.of(2027, 3, 25), "Jueves Santo"),
    Festivo(LocalDate.of(2027, 3, 26), "Viernes Santo"),
    Festivo(LocalDate.of(2027, 5, 1), "Fiesta del Trabajo"),
    Festivo(LocalDate.of(2027, 5, 15), "San Isidro (local)"),
    Festivo(LocalDate.of(2027, 8, 16), "Asunción (trasladada)"),
    Festivo(LocalDate.of(2027, 10, 12), "Fiesta Nacional"),
    Festivo(LocalDate.of(2027, 11, 1), "Todos los Santos"),
    Festivo(LocalDate.of(2027, 11, 9), "La Almudena (local)"),
    Festivo(LocalDate.of(2027, 12, 6), "Constitución"),
    Festivo(LocalDate.of(2027, 12, 8), "Inmaculada"),
    Festivo(LocalDate.of(2027, 12, 25), "Navidad")
)

data class ProximoFestivo(val festivo: Festivo, val dias: Long, val puente: String?)

fun proximoFestivo(hoy: LocalDate = LocalDate.now()): ProximoFestivo? {
    val f = FESTIVOS_MADRID.firstOrNull { !it.fecha.isBefore(hoy) } ?: return null
    val dia = f.fecha.dayOfWeek
    val puente = when (dia) {
        DayOfWeek.MONDAY, DayOfWeek.FRIDAY -> "fin de semana largo"
        DayOfWeek.TUESDAY -> "puente si coges el lunes"
        DayOfWeek.THURSDAY -> "puente si coges el viernes"
        DayOfWeek.SATURDAY, DayOfWeek.SUNDAY -> "cae en fin de semana"
        else -> null
    }
    return ProximoFestivo(f, ChronoUnit.DAYS.between(hoy, f.fecha), puente)
}

fun esFestivo(fecha: LocalDate): Festivo? = FESTIVOS_MADRID.firstOrNull { it.fecha == fecha }
