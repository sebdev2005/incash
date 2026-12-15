package com.example.incash_proyecto.db

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClaveTest {

    @Test
    fun mismaClaveYSaltDanElMismoHash() {
        val salt = ByteArray(16) { it.toByte() }
        assertTrue(clavesIguales(hashClave("12345678", salt), hashClave("12345678", salt)))
    }

    @Test
    fun mismoNombreIgnoraMayusculasYEspacios() {
        assertTrue(mismoNombre("Ana Demo", "  ana   DEMO "))
        assertTrue(mismoNombre("Ángela Ruiz", "ángela ruiz"))
        assertFalse(mismoNombre("Ana Demo", "Ana"))
        assertFalse(mismoNombre("Ana Demo", ""))
    }

    @Test
    fun claveDistintaNoCoincide() {
        val salt = ByteArray(16) { it.toByte() }
        assertFalse(clavesIguales(hashClave("12345678", salt), hashClave("12345679", salt)))
    }

    @Test
    fun saltDistintoCambiaElHash() {
        assertNotEquals(hashClave("12345678", ByteArray(16)), hashClave("12345678", ByteArray(16) { 1 }))
    }

    @Test
    fun iteracionesDistintasCambianElHash() {
        // Las cuentas viejas (10.000 iteraciones) no deben validar con el hash nuevo ni al revés.
        val salt = ByteArray(16) { it.toByte() }
        assertNotEquals(hashClave("12345678", salt, AppDb.ITERACIONES_V1), hashClave("12345678", salt))
        assertTrue(ITERACIONES_CLAVE > AppDb.ITERACIONES_V1)
    }

    @Test
    fun espaciosEnLaClaveCuentan() {
        val salt = ByteArray(16) { it.toByte() }
        assertNotEquals(hashClave("12345678", salt), hashClave("12345678 ", salt))
    }
}
