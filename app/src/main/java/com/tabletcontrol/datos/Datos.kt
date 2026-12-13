package com.tabletcontrol.datos

/** Resultado de una fuente de datos: valor, error (si falló) y cuándo se actualizó. */
data class Seccion<T>(
    val valor: T? = null,
    val error: String? = null,
    val hora: Long = 0L
) {
    fun edadMin(ahora: Long = System.currentTimeMillis()): Long =
        if (hora == 0L) Long.MAX_VALUE else (ahora - hora) / 60_000L
}

data class Datos(
    val tiempo: Seccion<InfoTiempo> = Seccion(),
    val aire: Seccion<InfoAire> = Seccion(),
    val rutas: Seccion<Map<String, Trayecto>> = Seccion(),
    val trafico: Seccion<List<IncidenciaVia>> = Seccion(),
    val consorcio: Seccion<List<AvisoTransporte>> = Seccion(),
    val cercanias: Seccion<List<RetrasoLinea>> = Seccion(),
    val mercados: Seccion<InfoMercados> = Seccion(),
    val vpo: Seccion<InfoVpo> = Seccion(),
    val agenda: Seccion<InfoAgenda> = Seccion(),
    val efemerides: Seccion<List<String>> = Seccion(),
    val luz: Seccion<InfoLuz> = Seccion()
)

/** Ejecuta [bloque] y guarda el resultado o el error en una Seccion, sin romper nada si falla. */
suspend fun <T> intentar(anterior: Seccion<T>, bloque: suspend () -> T): Seccion<T> = try {
    Seccion(bloque(), null, System.currentTimeMillis())
} catch (e: kotlinx.coroutines.CancellationException) {
    throw e
} catch (e: Throwable) {
    // Si falla, se conserva el último valor bueno y se apunta el error
    anterior.copy(error = (e.message ?: e.javaClass.simpleName).take(140), hora = System.currentTimeMillis())
}

/** Distancia en km entre dos puntos. */
fun distanciaKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
        Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2)
    return 2 * r * Math.asin(Math.sqrt(a))
}
