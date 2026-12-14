package com.tabletcontrol.datos

import com.tabletcontrol.comun.ConfigPanel
import com.tabletcontrol.comun.Operacion
import com.tabletcontrol.comun.Posicion

/**
 * Seguimiento de la cartera a partir de tus compras y ventas.
 * Las ventas se casan con las compras más antiguas primero (FIFO), igual que finanzas_app y que Hacienda.
 */
data class VentaRealizada(
    val fecha: String,
    val simbolo: String,
    val nombre: String,
    val cantidad: Double,
    /** Lo que te costaron esas acciones (con comisiones). */
    val costeEur: Double,
    /** Lo que recibiste al venderlas (neto de comisiones). */
    val ingresoEur: Double
) {
    val gananciaEur: Double get() = ingresoEur - costeEur
    val gananciaPct: Double? get() = if (costeEur > 0) gananciaEur / costeEur * 100 else null
}

data class EstadoCartera(
    val posiciones: List<Posicion>,
    val ventas: List<VentaRealizada>,
    /** Ventas con más acciones de las que había (para avisar en el móvil). */
    val avisos: List<String>
) {
    fun realizadoEn(anio: Int): Double = ventas.filter { it.fecha.take(4) == anio.toString() }.sumOf { it.gananciaEur }
    val realizadoTotal: Double get() = ventas.sumOf { it.gananciaEur }
    /** Ganancia realizada por año, del más reciente al más antiguo. */
    val porAnio: List<Pair<String, Double>> get() = ventas.groupBy { it.fecha.take(4).ifBlank { "—" } }
        .map { (a, l) -> a to l.sumOf { it.gananciaEur } }.sortedByDescending { it.first }
    /** Ganancia realizada acumulada, venta a venta (para el gráfico). */
    val acumulado: List<Double> get() {
        var s = 0.0
        return ventas.sortedBy { it.fecha }.map { s += it.gananciaEur; s }
    }
}

private data class Lote(var cantidad: Double, val costeUnit: Double)

fun calcularCartera(ops: List<Operacion>): EstadoCartera {
    val lotes = HashMap<String, ArrayDeque<Lote>>()
    val nombres = HashMap<String, String>()
    val ventas = mutableListOf<VentaRealizada>()
    val avisos = mutableListOf<String>()
    for (o in ops.sortedWith(compareBy({ it.fecha }, { it.id }))) {
        if (o.cantidad <= 0) continue
        nombres[o.simbolo] = o.nombre.ifBlank { nombres[o.simbolo] ?: o.simbolo }
        val cola = lotes.getOrPut(o.simbolo) { ArrayDeque() }
        if (o.compra) {
            cola.addLast(Lote(o.cantidad, o.importeEur / o.cantidad))
        } else {
            var falta = o.cantidad
            var coste = 0.0
            while (falta > 1e-9 && cola.isNotEmpty()) {
                val l = cola.first()
                val usa = minOf(l.cantidad, falta)
                coste += usa * l.costeUnit
                l.cantidad -= usa
                falta -= usa
                if (l.cantidad <= 1e-9) cola.removeFirst()
            }
            val vendidas = o.cantidad - falta
            if (falta > 1e-6) avisos += "${o.fecha}: vendes ${fmt(o.cantidad)} de ${nombres[o.simbolo]} pero solo tenías ${fmt(vendidas)}"
            if (vendidas > 1e-9) ventas += VentaRealizada(o.fecha, o.simbolo, nombres[o.simbolo] ?: o.simbolo, vendidas, coste, o.importeEur * vendidas / o.cantidad)
        }
    }
    val posiciones = lotes.mapNotNull { (s, cola) ->
        val q = cola.sumOf { it.cantidad }
        if (q <= 1e-9) null else Posicion(s, nombres[s] ?: s, q, cola.sumOf { it.cantidad * it.costeUnit })
    }.sortedBy { it.nombre }
    return EstadoCartera(posiciones, ventas.sortedByDescending { it.fecha }, avisos)
}

private fun fmt(v: Double) = java.math.BigDecimal(v).setScale(4, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

/** Posiciones actuales: las de tus operaciones; si aún no has apuntado ninguna, las de «Tu cartera» antigua. */
fun posicionesDe(cfg: ConfigPanel): List<Posicion> =
    if (cfg.operaciones.isNotEmpty()) calcularCartera(cfg.operaciones).posiciones else cfg.cartera
