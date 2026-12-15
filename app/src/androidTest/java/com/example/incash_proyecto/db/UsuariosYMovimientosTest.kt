package com.example.incash_proyecto.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.incash_proyecto.movimientos.Movimiento
import com.example.incash_proyecto.movimientos.MovimientosRepo
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.Base64

@RunWith(AndroidJUnit4::class)
class UsuariosYMovimientosTest {

    private val ctx: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val sufijo = System.nanoTime()
    private val correoA = "a$sufijo@test.com"
    private val correoB = "b$sufijo@test.com"

    @After
    fun limpiar() {
        // Borra los usuarios de prueba (sus movimientos se van en cascada).
        AppDb.get(ctx).writableDatabase.delete("usuarios", "email in (?, ?)", arrayOf(correoA, correoB))
    }

    private fun gasto(monto: Long, fecha: LocalDate = LocalDate.now()) =
        Movimiento(null, "gasto", monto, "Otros", "Efectivo", "prueba", fecha)

    @Test
    fun registroLoginYMovimientosPorUsuario() = runBlocking {
        val a = UsuariosRepo.registrar(ctx, "A", correoA, "clave1234")
        val b = UsuariosRepo.registrar(ctx, "B", correoB, "clave1234")
        assertNotNull(a)
        assertNotNull(b)
        assertEquals(correoA, a!!.email)

        // Correo repetido (sin importar mayúsculas) y contraseñas
        assertNull(UsuariosRepo.registrar(ctx, "Otro", correoA.uppercase(), "clave1234"))
        assertNull(UsuariosRepo.login(ctx, correoA, "otraclave"))
        assertNull(UsuariosRepo.login(ctx, correoA, "clave1234 ")) // los espacios cuentan
        assertEquals(a.id, UsuariosRepo.login(ctx, correoA, "clave1234")?.id)

        // A crea un gasto; B no debe verlo, ni editarlo, ni borrarlo
        MovimientosRepo.guardar(ctx, a.id, gasto(1000))
        assertEquals(1, MovimientosRepo.listar(ctx, a.id).size)
        assertEquals(0L to 1000L, MovimientosRepo.totales(ctx, a.id, LocalDate.now()))

        assertEquals(0, MovimientosRepo.listar(ctx, b!!.id).size)
        assertEquals(0L to 0L, MovimientosRepo.totales(ctx, b.id))
        val idDeA = MovimientosRepo.listar(ctx, a.id).first().id!!
        assertEquals(0, MovimientosRepo.eliminar(ctx, b.id, idDeA))
        assertEquals(1, MovimientosRepo.listar(ctx, a.id).size)
    }

    @Test
    fun totalesSinFechasIncluyenTodaLaHistoria() = runBlocking {
        val a = UsuariosRepo.registrar(ctx, "A", correoA, "clave1234")!!
        MovimientosRepo.guardar(ctx, a.id, gasto(500, LocalDate.of(1995, 6, 1))) // antes del 2000
        MovimientosRepo.guardar(ctx, a.id, gasto(300))
        assertEquals(0L to 800L, MovimientosRepo.totales(ctx, a.id))
    }

    @Test
    fun listarFiltraPorRangoDeFechas() = runBlocking {
        val a = UsuariosRepo.registrar(ctx, "A", correoA, "clave1234")!!
        val inicio = LocalDate.of(2026, 3, 1)
        MovimientosRepo.guardar(ctx, a.id, gasto(100, inicio.minusDays(1))) // febrero
        MovimientosRepo.guardar(ctx, a.id, gasto(200, inicio))              // 1 de marzo
        MovimientosRepo.guardar(ctx, a.id, gasto(300, inicio.plusMonths(1))) // 1 de abril (excluido)
        val marzo = MovimientosRepo.listar(ctx, a.id, "gasto", desde = inicio, hasta = inicio.plusMonths(1))
        assertEquals(listOf(200L), marzo.map { it.monto })
    }

    @Test
    fun recuperarClaveConCorreoYNombre() = runBlocking {
        val a = UsuariosRepo.registrar(ctx, "Ana Demo", correoA, "clave1234")!!
        assertFalse(UsuariosRepo.cambiarClave(ctx, correoA, "Otra Persona", "nuevaclave1"))
        assertEquals(a.id, UsuariosRepo.login(ctx, correoA, "clave1234")?.id) // no cambió

        assertTrue(UsuariosRepo.cambiarClave(ctx, correoA, "  ana   DEMO ", "nuevaclave1"))
        assertNull(UsuariosRepo.login(ctx, correoA, "clave1234"))
        assertEquals(a.id, UsuariosRepo.login(ctx, correoA, "nuevaclave1")?.id)
    }

    @Test
    fun cuentaConHashViejoSeActualizaAlIniciarSesion() = runBlocking {
        val a = UsuariosRepo.registrar(ctx, "A", correoA, "clave1234")!!
        // Simula una cuenta creada con la versión 1 de la app (10.000 iteraciones).
        val salt = ByteArray(16) { 7 }
        val db = AppDb.get(ctx).writableDatabase
        db.update("usuarios", ContentValues().apply {
            put("pass_hash", hashClave("clave1234", salt, AppDb.ITERACIONES_V1))
            put("salt", Base64.getEncoder().encodeToString(salt))
            put("iteraciones", AppDb.ITERACIONES_V1)
        }, "id = ?", arrayOf(a.id.toString()))

        assertEquals(a.id, UsuariosRepo.login(ctx, correoA, "clave1234")?.id) // la clave vieja sigue sirviendo
        val iteraciones = db.rawQuery("select iteraciones from usuarios where id = ?", arrayOf(a.id.toString()))
            .use { it.moveToFirst(); it.getInt(0) }
        assertEquals(ITERACIONES_CLAVE, iteraciones) // y quedó guardada con las nuevas
        assertEquals(a.id, UsuariosRepo.login(ctx, correoA, "clave1234")?.id)
    }

    @Test
    fun migracionDeV1AV2ConservaLosDatos() {
        // Base en memoria con el esquema de la versión 1 y un usuario con un movimiento.
        val db = SQLiteDatabase.create(null)
        try {
            db.execSQL("create table usuarios (id integer primary key autoincrement, nombre text not null, email text not null unique, pass_hash text not null, salt text not null)")
            db.execSQL("create table movimientos (id integer primary key autoincrement, usuario_id integer not null references usuarios(id) on delete cascade, tipo text not null check (tipo in ('ingreso','gasto')), monto integer not null check (monto > 0), categoria text not null, metodo_pago text, descripcion text not null, fecha text not null)")
            db.execSQL("insert into usuarios (nombre, email, pass_hash, salt) values ('Vieja', 'v@test.com', 'h', 's')")
            db.execSQL("insert into movimientos (usuario_id, tipo, monto, categoria, descripcion, fecha) values (1, 'gasto', 100, 'Otros', 'x', '2026-01-01')")

            AppDb.get(ctx).onUpgrade(db, 1, AppDb.VERSION)

            db.rawQuery("select iteraciones from usuarios where email = 'v@test.com'", null).use {
                assertTrue(it.moveToFirst())
                assertEquals(AppDb.ITERACIONES_V1, it.getInt(0))
            }
            db.rawQuery("select count(*) from movimientos", null).use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
            db.rawQuery("select name from sqlite_master where type = 'index' and name = 'idx_movimientos_usuario_fecha'", null)
                .use { assertTrue(it.moveToFirst()) }
        } finally {
            db.close()
        }
    }
}
