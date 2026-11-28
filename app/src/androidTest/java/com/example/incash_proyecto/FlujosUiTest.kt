package com.example.incash_proyecto

import android.content.Context
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBackUnconditionally
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.incash_proyecto.db.AppDb
import com.example.incash_proyecto.db.Usuario
import com.example.incash_proyecto.db.UsuariosRepo
import com.example.incash_proyecto.movimientos.MovimientoFormActivity
import com.example.incash_proyecto.movimientos.MovimientosActivity
import com.example.incash_proyecto.movimientos.MovimientosRepo
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Pruebas funcionales de interfaz: se maneja la app como lo haría un usuario. */
@RunWith(AndroidJUnit4::class)
class FlujosUiTest {

    private val ctx: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val sesion = ctx.getSharedPreferences("sesion", Context.MODE_PRIVATE)
    private val correo = "ui${System.nanoTime()}@test.com"
    private val clave = "clave1234"
    private lateinit var usuario: Usuario
    private var sesionPrevia: Map<String, *> = emptyMap<String, Any>()

    @Before
    fun preparar() {
        sesionPrevia = sesion.all
        sesion.edit().clear().commit()
        usuario = runBlocking { UsuariosRepo.registrar(ctx, "Prueba UI", correo, clave) }!!
    }

    @After
    fun limpiar() {
        // Borra el usuario de prueba (sus movimientos se van en cascada), sus preferencias y restaura la sesión.
        AppDb.get(ctx).writableDatabase.delete("usuarios", "email = ?", arrayOf(correo))
        val prefs = ctx.getSharedPreferences("preferencias", Context.MODE_PRIVATE)
        prefs.edit().apply { prefs.all.keys.filter { it.startsWith("${usuario.id}_") }.forEach { remove(it) } }.commit()
        sesion.edit().clear().apply {
            sesionPrevia["usuario_id"]?.let { putLong("usuario_id", it as Long) }
            sesionPrevia["nombre"]?.let { putString("nombre", it as String) }
        }.commit()
    }

    @Test
    fun loginConDatosCorrectosAbreElInicio() {
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.etEmail)).perform(replaceText(correo))
            onView(withId(R.id.etPassword)).perform(replaceText(clave))
            closeSoftKeyboard()
            onView(withId(R.id.btnLogin)).perform(scrollTo(), click())

            esperar { onView(withId(R.id.bottomNav)).check(matches(isDisplayed())) }
            assertEquals(usuario.id, Sesion.usuarioId(ctx))
            pressBackUnconditionally() // cierra el Dashboard
        }
    }

    @Test
    fun loginConContrasenaIncorrectaNoEntra() {
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.etEmail)).perform(replaceText(correo))
            onView(withId(R.id.etPassword)).perform(replaceText("otraclave"))
            closeSoftKeyboard()
            onView(withId(R.id.btnLogin)).perform(scrollTo(), click())

            SystemClock.sleep(1500) // da tiempo a que termine la consulta en segundo plano
            onView(withId(R.id.btnLogin)).check(matches(isDisplayed()))
            assertEquals(-1L, Sesion.usuarioId(ctx))
        }
    }

    @Test
    fun crearMovimientoLoMuestraEnElHistorial() {
        Sesion.iniciar(ctx, usuario)
        val descripcion = "Almuerzo prueba ${System.nanoTime() % 10000}"
        ActivityScenario.launch(MovimientosActivity::class.java).use {
            onView(withId(R.id.btnNuevo)).perform(scrollTo(), click())
            onView(withId(R.id.etMonto)).perform(scrollTo(), replaceText("15000"))
            onView(withId(R.id.etMonto)).check(matches(withText("15.000"))) // se formatea mientras se escribe
            onView(withId(R.id.etDescripcion)).perform(scrollTo(), replaceText(descripcion))
            closeSoftKeyboard()
            onView(withId(R.id.btnGuardar)).perform(scrollTo(), click())

            esperar { onView(withText(descripcion)).check(matches(isDisplayed())) }
            assertEquals(1, runBlocking { MovimientosRepo.listar(ctx, null, null) }.size)
        }
    }

    @Test
    fun montoVacioNoGuardaElMovimiento() {
        Sesion.iniciar(ctx, usuario)
        ActivityScenario.launch(MovimientoFormActivity::class.java).use {
            onView(withId(R.id.etDescripcion)).perform(scrollTo(), replaceText("Sin monto"))
            closeSoftKeyboard()
            onView(withId(R.id.btnGuardar)).perform(scrollTo(), click())

            SystemClock.sleep(500)
            onView(withId(R.id.btnGuardar)).check(matches(isDisplayed())) // el formulario sigue abierto
            assertEquals(0, runBlocking { MovimientosRepo.listar(ctx, null, null) }.size)
        }
    }

    @Test
    fun preferenciaOcultarSaldoSeRespetaEnElInicio() {
        Sesion.iniciar(ctx, usuario)
        Preferencias.setOcultarSaldo(ctx, true)
        ActivityScenario.launch(DashboardActivity::class.java).use {
            esperar { onView(withId(R.id.tvSaldo)).check(matches(withText("$ ••••••"))) }
        }
    }

    @Test
    fun botonOjoOcultaYMuestraElSaldo() {
        Sesion.iniciar(ctx, usuario)
        ActivityScenario.launch(DashboardActivity::class.java).use {
            esperar { onView(withId(R.id.tvSaldo)).check(matches(withText("$0"))) }
            onView(withId(R.id.btnOjo)).perform(click())
            onView(withId(R.id.tvSaldo)).check(matches(withText("$ ••••••")))
            onView(withId(R.id.tvIngresosCard)).check(matches(withText("$0"))) // sin la opción, solo se oculta el saldo
            assertEquals(true, Preferencias.ocultarSaldo(ctx))
            onView(withId(R.id.btnOjo)).perform(click())
            onView(withId(R.id.tvSaldo)).check(matches(withText("$0")))
        }
    }

    @Test
    fun opcionOcultarIngresosYGastosTapaLosDemasMontos() {
        Sesion.iniciar(ctx, usuario)
        Preferencias.setOcultarTodo(ctx, true)
        ActivityScenario.launch(DashboardActivity::class.java).use {
            esperar { onView(withId(R.id.tvIngresosCard)).check(matches(withText("$0"))) }
            onView(withId(R.id.btnOjo)).perform(click())
            onView(withId(R.id.tvIngresosCard)).check(matches(withText("$ ••••••")))
            onView(withId(R.id.tvGastosMes)).check(matches(withText("$ ••••••")))
            onView(withId(R.id.btnOjo)).perform(click())
            onView(withId(R.id.tvIngresosCard)).check(matches(withText("$0")))
        }
    }

    @Test
    fun opcionOcultarAlAbrirEmpiezaConElSaldoOculto() {
        Sesion.iniciar(ctx, usuario)
        Preferencias.setOcultarSaldo(ctx, false) // la última vez se dejó visible
        Preferencias.setOcultarAlAbrir(ctx, true)
        ActivityScenario.launch(DashboardActivity::class.java).use {
            esperar { onView(withId(R.id.tvSaldo)).check(matches(withText("$ ••••••"))) }
        }
    }

    @Test
    fun cerrarSesionPideConfirmacion() {
        Sesion.iniciar(ctx, usuario)
        ActivityScenario.launch(DashboardActivity::class.java).use {
            onView(withId(R.id.navPerfil)).perform(click())
            onView(withId(R.id.btnCerrarSesion)).perform(click())
            onView(withText(R.string.cerrar_sesion_pregunta)).check(matches(isDisplayed()))

            onView(withText(R.string.cancelar)).perform(click())
            assertEquals(usuario.id, Sesion.usuarioId(ctx)) // cancelar no cierra la sesión

            onView(withId(R.id.btnCerrarSesion)).perform(click())
            onView(withText(R.string.cerrar_sesion)).inRoot(isDialog()).perform(click())
            esperar { onView(withId(R.id.btnLogin)).check(matches(isDisplayed())) }
            assertEquals(-1L, Sesion.usuarioId(ctx))
        }
    }

    /** Reintenta la verificación hasta [ms]: la BD se consulta fuera del hilo principal y Espresso no la espera. */
    private fun esperar(ms: Long = 5000, verificacion: () -> Unit) {
        val limite = SystemClock.uptimeMillis() + ms
        while (true) {
            try {
                verificacion()
                return
            } catch (e: Throwable) {
                if (SystemClock.uptimeMillis() > limite) throw e
                SystemClock.sleep(100)
            }
        }
    }
}
