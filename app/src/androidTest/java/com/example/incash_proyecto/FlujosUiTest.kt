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
import androidx.test.espresso.matcher.ViewMatchers.isEnabled
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withSpinnerText
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.incash_proyecto.db.AppDb
import com.example.incash_proyecto.db.Usuario
import com.example.incash_proyecto.db.UsuariosRepo
import com.example.incash_proyecto.movimientos.Movimiento
import com.example.incash_proyecto.movimientos.MovimientoFormActivity
import com.example.incash_proyecto.movimientos.MovimientosActivity
import com.example.incash_proyecto.movimientos.MovimientosRepo
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.not
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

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
            sesionPrevia["email"]?.let { putString("email", it as String) }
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
            assertEquals(1, runBlocking { MovimientosRepo.listar(ctx, usuario.id) }.size)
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
            assertEquals(0, runBlocking { MovimientosRepo.listar(ctx, usuario.id) }.size)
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

    @Test
    fun olvideContrasenaExplicaQueNoSePuedeRecuperar() {
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.tvOlvide)).perform(scrollTo(), click())
            onView(withText(R.string.olvide_titulo)).check(matches(isDisplayed()))
            onView(withText(R.string.entendido)).perform(click())
            onView(withId(R.id.btnLogin)).check(matches(isDisplayed()))
            assertEquals(usuario.id, runBlocking { UsuariosRepo.login(ctx, correo, clave) }?.id) // nada cambió
        }
    }

    @Test
    fun perfilMuestraNombreYCorreo() {
        Sesion.iniciar(ctx, usuario)
        ActivityScenario.launch(DashboardActivity::class.java).use {
            onView(withId(R.id.navPerfil)).perform(click())
            onView(withId(R.id.tvNombre)).check(matches(withText("Prueba UI")))
            onView(withId(R.id.tvEmail)).check(matches(withText(correo)))
        }
    }

    @Test
    fun cambiarContrasenaDesdePerfilConLaActual() {
        Sesion.iniciar(ctx, usuario)
        ActivityScenario.launch(DashboardActivity::class.java).use {
            onView(withId(R.id.navPerfil)).perform(click())
            onView(withId(R.id.btnCambiarClave)).perform(click())
            llenarCambioClave(actual = clave)
            esperar { onView(withId(R.id.btnCambiarClave)).check(matches(isDisplayed())) } // volvió a Perfil

            assertEquals(usuario.id, runBlocking { UsuariosRepo.login(ctx, correo, "nuevaclave1") }?.id)
            assertEquals(null, runBlocking { UsuariosRepo.login(ctx, correo, clave) })
        }
    }

    @Test
    fun cambiarContrasenaConLaActualIncorrectaNoCambiaNada() {
        Sesion.iniciar(ctx, usuario)
        ActivityScenario.launch(CambiarClaveActivity::class.java).use {
            llenarCambioClave(actual = "noesmiclave")
            SystemClock.sleep(1500)
            onView(withId(R.id.btnCambiar)).check(matches(isDisplayed())) // sigue en la pantalla
            assertEquals(usuario.id, runBlocking { UsuariosRepo.login(ctx, correo, clave) }?.id)
        }
    }

    @Test
    fun verMasCargaLaSiguientePagina() {
        Sesion.iniciar(ctx, usuario)
        Preferencias.setPorPagina(ctx, 10)
        repeat(12) { guardarGasto("Gasto $it", 1_000, "Otros") }
        ActivityScenario.launch(MovimientosActivity::class.java).use {
            esperar { onView(withId(R.id.tvVerMas)).check(matches(isDisplayed())) } // 10 de 12: hay más
            onView(withId(R.id.tvVerMas)).perform(scrollTo(), click())
            esperar { onView(withId(R.id.tvVerMas)).check(matches(not(isDisplayed()))) } // ya se ven los 12
            onView(withText("Gasto 0")).perform(scrollTo()).check(matches(isDisplayed())) // el más viejo
        }
    }

    private fun guardarGasto(descripcion: String, monto: Long, categoria: String, fecha: LocalDate = LocalDate.now()) =
        runBlocking { MovimientosRepo.guardar(ctx, usuario.id, Movimiento(null, "gasto", monto, categoria, "Efectivo", descripcion, fecha)) }

    @Test
    fun inicioPermiteVerElMesAnterior() {
        Sesion.iniciar(ctx, usuario)
        guardarGasto("Arriendo", 50_000, "Otros", LocalDate.now().minusMonths(1).withDayOfMonth(15))
        ActivityScenario.launch(DashboardActivity::class.java).use {
            esperar { onView(withId(R.id.tvGastosMes)).check(matches(withText("-$0"))) } // este mes no hay gastos
            onView(withId(R.id.btnMesSiguiente)).check(matches(not(isEnabled()))) // no se puede ir al futuro
            onView(withId(R.id.btnMesAnterior)).perform(scrollTo(), click())
            esperar { onView(withId(R.id.tvGastosMes)).check(matches(withText("-$50.000"))) }
            onView(withId(R.id.btnMesSiguiente)).perform(click())
            esperar { onView(withId(R.id.tvGastosMes)).check(matches(withText("-$0"))) }
        }
    }

    @Test
    fun totalDeCategoriasCuadraConLosGastosDelMes() {
        Sesion.iniciar(ctx, usuario)
        listOf("Alimentación", "Transporte", "Compras", "Entretenimiento", "Otros")
            .forEachIndexed { i, c -> guardarGasto("g$i", 10_000, c) }
        ActivityScenario.launch(DashboardActivity::class.java).use {
            esperar { onView(withId(R.id.tvGastosMes)).check(matches(withText("-$50.000"))) }
            onView(withId(R.id.tvTotalCategorias)).check(matches(withText("$50.000")))
        }
    }

    @Test
    fun tocarUnMovimientoRecienteAbreLaEdicion() {
        Sesion.iniciar(ctx, usuario)
        guardarGasto("Almuerzo reciente", 20_000, "Alimentación")
        ActivityScenario.launch(DashboardActivity::class.java).use {
            esperar { onView(withText("Almuerzo reciente")).perform(scrollTo(), click()) } // la fila está más abajo: primero se baja hasta ella
            esperar { onView(withId(R.id.tvTituloForm)).check(matches(withText("Editar movimiento"))) }
            onView(withId(R.id.etMonto)).check(matches(withText("20.000")))
            pressBackUnconditionally()
        }
    }

    @Test
    fun categoriasCambianSegunElTipo() {
        Sesion.iniciar(ctx, usuario)
        ActivityScenario.launch(MovimientoFormActivity::class.java).use {
            onView(withId(R.id.rbIngreso)).perform(scrollTo(), click())
            onView(withId(R.id.spCategoria)).check(matches(withSpinnerText("Salario")))
            onView(withId(R.id.rbGasto)).perform(scrollTo(), click())
            onView(withId(R.id.spCategoria)).check(matches(withSpinnerText("Alimentación")))
        }
    }

    @Test
    fun registroMuestraLosTerminos() {
        ActivityScenario.launch(RegisterActivity::class.java).use {
            onView(withId(R.id.tvVerTerminos)).perform(scrollTo(), click())
            onView(withText(R.string.terminos_titulo)).check(matches(isDisplayed()))
            onView(withText(R.string.entendido)).perform(click())
        }
    }

    private fun llenarCambioClave(actual: String) {
        onView(withId(R.id.etActual)).perform(scrollTo(), replaceText(actual))
        onView(withId(R.id.etNueva)).perform(scrollTo(), replaceText("nuevaclave1"))
        onView(withId(R.id.etConfirmar)).perform(scrollTo(), replaceText("nuevaclave1"))
        closeSoftKeyboard()
        onView(withId(R.id.btnCambiar)).perform(scrollTo(), click())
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
