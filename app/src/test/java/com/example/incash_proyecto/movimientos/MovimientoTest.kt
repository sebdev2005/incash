package com.example.incash_proyecto.movimientos

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class MovimientoTest {

    @Test
    fun formatoCopAgrupaConPuntos() {
        assertEquals("$1.500.000", formatoCop(1_500_000))
        assertEquals("$650.000", formatoCop(650_000))
        assertEquals("$0", formatoCop(0))
    }

    @Test
    fun montoSeEscribeConPuntosYSeLeeSinEllos() {
        assertEquals("100.000", formatoMiles(100_000))
        assertEquals("999", formatoMiles(999))
        assertEquals(1_500_000L, montoDesdeTexto("1.500.000"))
        assertEquals(5L, montoDesdeTexto("0005"))
        assertEquals(null, montoDesdeTexto(""))
    }

    @Test
    fun categoriasDependenDelTipo() {
        assertEquals(true, "Salario" in categoriasPara("ingreso"))
        assertEquals(false, "Salario" in categoriasPara("gasto"))
        assertEquals(false, "Alimentación" in categoriasPara("ingreso"))
    }

    private fun gasto(categoria: String, monto: Long) =
        Movimiento(null, "gasto", monto, categoria, "Efectivo", "x", LocalDate.of(2026, 11, 3))

    @Test
    fun resumenPorCategoriaSumaTodoAunqueHayaMuchasCategorias() {
        val gastos = listOf(
            gasto("Alimentación", 500), gasto("Transporte", 400), gasto("Compras", 300),
            gasto("Entretenimiento", 200), gasto("Otros", 100), gasto("Alimentación", 50)
        )
        val resumen = resumenPorCategoria(gastos)
        assertEquals(4, resumen.size)
        assertEquals("Alimentación" to 550L, resumen[0])
        assertEquals(MAS_CATEGORIAS to 300L, resumen[3]) // Entretenimiento + Otros
        assertEquals(gastos.sumOf { it.monto }, resumen.sumOf { it.second }) // el total cuadra
    }

    @Test
    fun resumenPorCategoriaConPocasNoAgrupa() {
        val resumen = resumenPorCategoria(listOf(gasto("Compras", 10), gasto("Otros", 20)))
        assertEquals(listOf("Otros" to 20L, "Compras" to 10L), resumen)
    }

    @Test
    fun etiquetaFechaHoyAyerYOtra() {
        val hoy = LocalDate.of(2026, 11, 3)
        assertEquals("Hoy", etiquetaFecha(hoy, hoy))
        assertEquals("Ayer", etiquetaFecha(hoy.minusDays(1), hoy))
        assertEquals("1 de noviembre de 2026", etiquetaFecha(hoy.minusDays(2), hoy))
    }

    @Test
    fun cursorConservaSuLugarAlReformatear() {
        // "1500|0" -> "15.000" con 1 dígito a la derecha: cursor antes del último 0.
        assertEquals(5, posicionCursor("15.000", 1))
        // Sin dígitos a la derecha: al final.
        assertEquals(6, posicionCursor("15.000", 0))
        // "|15000": todos los dígitos a la derecha, cursor al inicio.
        assertEquals(0, posicionCursor("15.000", 5))
        // Tres dígitos a la derecha en "1.500": justo después del punto.
        assertEquals(2, posicionCursor("1.500", 3))
    }
}
