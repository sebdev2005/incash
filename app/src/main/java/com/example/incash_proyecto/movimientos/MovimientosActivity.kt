package com.example.incash_proyecto.movimientos

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.incash_proyecto.Preferencias
import com.example.incash_proyecto.R
import com.example.incash_proyecto.Sesion
import android.widget.RadioGroup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate

class MovimientosActivity : AppCompatActivity() {

    private var porPagina = Preferencias.PAGINA_POR_DEFECTO
    /** Cuántos movimientos se muestran: crece de a [porPagina] con "Ver más". */
    private var limite = porPagina
    private var carga: Job? = null

    private lateinit var lista: LinearLayout
    private lateinit var filtro: RadioGroup

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_movimientos)

        lista = findViewById(R.id.listaMovimientos)
        filtro = findViewById(R.id.rgFiltro)

        // Preferencias del usuario: tamaño de página y filtro inicial
        porPagina = Preferencias.porPagina(this)
        limite = porPagina
        filtro.check(
            when (Preferencias.filtroInicial(this)) {
                "ingreso" -> R.id.rbIngresos
                "gasto" -> R.id.rbGastos
                else -> R.id.rbTodos
            }
        )

        savedInstanceState?.let { limite = it.getInt(KEY_LIMITE, porPagina).coerceAtLeast(porPagina) }

        // Al cambiar el filtro se vuelve a la primera página.
        filtro.setOnCheckedChangeListener { _, _ ->
            limite = porPagina
            cargar()
        }
        findViewById<TextView>(R.id.tvVerMas).setOnClickListener {
            limite += porPagina
            cargar()
        }
        findViewById<View>(R.id.btnVolver).setOnClickListener { finish() }
        findViewById<View>(R.id.btnNuevo).setOnClickListener {
            startActivity(Intent(this, MovimientoFormActivity::class.java))
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_LIMITE, limite)
    }

    // Se recarga al volver del formulario.
    override fun onResume() {
        super.onResume()
        cargar()
    }

    private fun cargar() {
        val tipo = when (filtro.checkedRadioButtonId) {
            R.id.rbIngresos -> "ingreso"
            R.id.rbGastos -> "gasto"
            else -> null
        }
        carga?.cancel() // evita que una respuesta vieja pise el filtro nuevo
        carga = lifecycleScope.launch {
            try {
                val ctx = this@MovimientosActivity
                val usuarioId = Sesion.usuarioId(ctx)
                val hoy = LocalDate.now()
                val inicioMes = hoy.withDayOfMonth(1)
                val (ingresos, gastos) = MovimientosRepo.totales(ctx, usuarioId, inicioMes, inicioMes.plusMonths(1))
                val movimientos = MovimientosRepo.listar(ctx, usuarioId, tipo, limite)
                findViewById<TextView>(R.id.tvIngresosMes).text = "+" + formatoCop(ingresos)
                findViewById<TextView>(R.id.tvGastosMes).text = "-" + formatoCop(gastos)
                pintar(movimientos, hoy)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("MOVIMIENTOS", "Error cargando movimientos", e)
                Toast.makeText(this@MovimientosActivity, R.string.movimientos_error, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun pintar(movimientos: List<Movimiento>, hoy: LocalDate) {
        lista.removeAllViews()
        var fechaActual: LocalDate? = null
        for (m in movimientos) {
            if (m.fecha != fechaActual) {
                fechaActual = m.fecha
                lista.addView(TextView(this).apply {
                    setTextAppearance(R.style.Inc_Tiny)
                    text = etiquetaFecha(m.fecha, hoy).uppercase()
                    letterSpacing = 0.08f
                    setPadding(0, (16 * resources.displayMetrics.density).toInt(), 0, (4 * resources.displayMetrics.density).toInt())
                })
            }
            val fila = layoutInflater.inflate(R.layout.item_movimiento, lista, false)
            fila.findViewById<TextView>(R.id.tvIcono).text = emojiCategoria(m.categoria)
            fila.findViewById<TextView>(R.id.tvDescripcion).text = m.descripcion
            fila.findViewById<TextView>(R.id.tvDetalle).text =
                listOfNotNull(m.categoria, m.metodoPago).joinToString(" · ")
            fila.findViewById<TextView>(R.id.tvMonto).apply {
                text = (if (m.esIngreso) "+" else "-") + formatoCop(m.monto)
                setTextColor(getColor(if (m.esIngreso) R.color.inc_blue else R.color.inc_navy))
            }
            fila.setOnClickListener {
                startActivity(Intent(this, MovimientoFormActivity::class.java).putExtra(MovimientoFormActivity.EXTRA, m))
            }
            lista.addView(fila)
        }
        findViewById<View>(R.id.tvVacio).visibility = if (movimientos.isEmpty()) View.VISIBLE else View.GONE
        findViewById<View>(R.id.tvVerMas).visibility =
            if (movimientos.size == limite) View.VISIBLE else View.GONE // si llegó una página llena, puede haber más
    }

    private companion object {
        const val KEY_LIMITE = "limite"
    }
}
