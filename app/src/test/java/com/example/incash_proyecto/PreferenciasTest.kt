package com.example.incash_proyecto

import org.junit.Assert.assertEquals
import org.junit.Test

class PreferenciasTest {

    @Test
    fun valorValidoAceptaOpcionPermitida() {
        assertEquals("gasto", Preferencias.valorValido("gasto", Preferencias.FILTROS, "todos"))
    }

    @Test
    fun valorValidoUsaDefectoSiEsNuloOInvalido() {
        assertEquals("todos", Preferencias.valorValido(null, Preferencias.FILTROS, "todos"))
        assertEquals("todos", Preferencias.valorValido("otro", Preferencias.FILTROS, "todos"))
    }

    @Test
    fun paginaValidaSoloPermite10_20_50() {
        assertEquals(20, Preferencias.paginaValida(20))
        assertEquals(50, Preferencias.paginaValida(50))
        assertEquals(10, Preferencias.paginaValida(7))
        assertEquals(10, Preferencias.paginaValida(0))
    }

    @Test
    fun textoMontoOcultaSoloSiSeIndica() {
        assertEquals("$1.500.000", Preferencias.textoMonto("$1.500.000", false))
        assertEquals("$ ••••••", Preferencias.textoMonto("$1.500.000", true))
    }
}
