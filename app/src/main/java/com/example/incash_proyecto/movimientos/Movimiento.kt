package com.example.incash_proyecto.movimientos

import java.io.Serializable
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class Movimiento(
    val id: Long?,
    val tipo: String, // "ingreso" o "gasto"
    val monto: Long,
    val categoria: String,
    val metodoPago: String?,
    val descripcion: String,
    val fecha: LocalDate
) : Serializable {
    val esIngreso get() = tipo == "ingreso"
}

val CATEGORIAS_GASTO = arrayOf("Alimentación", "Transporte", "Entretenimiento", "Compras", "Otros")
val CATEGORIAS_INGRESO = arrayOf("Salario", "Ventas", "Regalos", "Otros")

/** Categorías que tienen sentido para el tipo ("ingreso" o "gasto"). */
fun categoriasPara(tipo: String): Array<String> = if (tipo == "ingreso") CATEGORIAS_INGRESO else CATEGORIAS_GASTO

const val MAS_CATEGORIAS = "Más categorías"

/**
 * Gastos sumados por categoría, de mayor a menor. Si hay más de [max], las menores se juntan
 * en "Más categorías" para que la suma siga siendo el total del mes.
 */
fun resumenPorCategoria(movimientos: List<Movimiento>, max: Int = 4): List<Pair<String, Long>> {
    val orden = movimientos.groupBy { it.categoria }
        .map { (categoria, lista) -> categoria to lista.sumOf { it.monto } }
        .sortedByDescending { it.second }
    if (orden.size <= max) return orden
    return orden.take(max - 1) + (MAS_CATEGORIAS to orden.drop(max - 1).sumOf { it.second })
}
val METODOS_PAGO = arrayOf("Efectivo", "Tarjeta", "Transferencia")

// Locale.GERMANY agrupa miles con punto, como el COP: 1500000 -> $1.500.000
fun formatoCop(monto: Long): String = "$" + formatoMiles(monto)

fun formatoMiles(monto: Long): String = String.format(Locale.GERMANY, "%,d", monto)

/** Lee un monto escrito con puntos de miles ("1.500.000" -> 1500000); null si no hay dígitos. */
fun montoDesdeTexto(texto: CharSequence): Long? = texto.filter(Char::isDigit).toString().toLongOrNull()

/**
 * Posición del cursor en [texto] para que queden [digitosALaDerecha] dígitos después de él.
 * Sirve para no mandar el cursor al final al reformatear "1500" como "1.500".
 */
fun posicionCursor(texto: String, digitosALaDerecha: Int): Int {
    var restantes = digitosALaDerecha
    var i = texto.length
    while (i > 0 && restantes > 0) {
        i--
        if (texto[i].isDigit()) restantes--
    }
    return i
}

fun emojiCategoria(categoria: String) = when (categoria) {
    "Alimentación" -> "🍔"
    "Transporte" -> "🚌"
    "Entretenimiento" -> "🎮"
    "Compras" -> "🛒"
    "Salario" -> "💰"
    "Ventas" -> "🏷️"
    "Regalos" -> "🎁"
    MAS_CATEGORIAS -> "🗂️"
    else -> "📦"
}

private val formatoFecha = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es"))

fun etiquetaFecha(fecha: LocalDate, hoy: LocalDate = LocalDate.now()): String = when (fecha) {
    hoy -> "Hoy"
    hoy.minusDays(1) -> "Ayer"
    else -> fecha.format(formatoFecha)
}
