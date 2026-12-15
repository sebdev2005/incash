package com.example.incash_proyecto

import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.RadioGroup
import android.widget.Spinner
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import com.example.incash_proyecto.movimientos.categoriasPara
import com.example.incash_proyecto.movimientos.METODOS_PAGO

class PreferenciasActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_preferencias)

        findViewById<View>(R.id.btnVolver).setOnClickListener { finish() }

        // Tipo por defecto
        val rgTipo = findViewById<RadioGroup>(R.id.rgTipoDefecto)
        rgTipo.check(if (Preferencias.tipoPorDefecto(this) == "ingreso") R.id.rbTipoIngreso else R.id.rbTipoGasto)
        // La categoría por defecto se elige entre las del tipo por defecto (gastos o ingresos).
        fun ponerCategorias() = configurarSpinner(
            R.id.spCategoriaDefecto, categoriasPara(Preferencias.tipoPorDefecto(this)), Preferencias.categoriaPorDefecto(this)
        ) { Preferencias.setCategoriaPorDefecto(this, it) }

        rgTipo.setOnCheckedChangeListener { _, id ->
            Preferencias.setTipoPorDefecto(this, if (id == R.id.rbTipoIngreso) "ingreso" else "gasto")
            ponerCategorias()
        }

        // Categoría y método de pago por defecto
        ponerCategorias()
        configurarSpinner(R.id.spMetodoDefecto, METODOS_PAGO, Preferencias.metodoPorDefecto(this)) {
            Preferencias.setMetodoPorDefecto(this, it)
        }

        // Filtro inicial de Movimientos
        val rgFiltro = findViewById<RadioGroup>(R.id.rgFiltroInicial)
        rgFiltro.check(
            when (Preferencias.filtroInicial(this)) {
                "ingreso" -> R.id.rbFiltroIngresos
                "gasto" -> R.id.rbFiltroGastos
                else -> R.id.rbFiltroTodos
            }
        )
        rgFiltro.setOnCheckedChangeListener { _, id ->
            Preferencias.setFiltroInicial(
                this,
                when (id) {
                    R.id.rbFiltroIngresos -> "ingreso"
                    R.id.rbFiltroGastos -> "gasto"
                    else -> "todos"
                }
            )
        }

        // Movimientos por página
        val rgPagina = findViewById<RadioGroup>(R.id.rgPagina)
        rgPagina.check(
            when (Preferencias.porPagina(this)) {
                20 -> R.id.rbPagina20
                50 -> R.id.rbPagina50
                else -> R.id.rbPagina10
            }
        )
        rgPagina.setOnCheckedChangeListener { _, id ->
            Preferencias.setPorPagina(
                this,
                when (id) {
                    R.id.rbPagina20 -> 20
                    R.id.rbPagina50 -> 50
                    else -> 10
                }
            )
        }

        // Privacidad (mostrar u ocultar se hace con el ojo del Inicio)
        findViewById<SwitchCompat>(R.id.swOcultarTodo).apply {
            isChecked = Preferencias.ocultarTodo(this@PreferenciasActivity)
            setOnCheckedChangeListener { _, marcado -> Preferencias.setOcultarTodo(this@PreferenciasActivity, marcado) }
        }
        findViewById<SwitchCompat>(R.id.swOcultarAlAbrir).apply {
            isChecked = Preferencias.ocultarAlAbrir(this@PreferenciasActivity)
            setOnCheckedChangeListener { _, marcado -> Preferencias.setOcultarAlAbrir(this@PreferenciasActivity, marcado) }
        }
    }

    private fun configurarSpinner(id: Int, opciones: Array<String>, actual: String?, alElegir: (String) -> Unit) {
        val sp = findViewById<Spinner>(id)
        sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, opciones)
        val inicial = opciones.indexOf(actual).coerceAtLeast(0)
        sp.setSelection(inicial, false)
        sp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            // Android llama a onItemSelected una vez al mostrar el Spinner, sin que el usuario
            // haya tocado nada. Esa primera llamada se ignora para no guardar una preferencia no elegida.
            private var primeraLlamada = true

            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, itemId: Long) {
                if (primeraLlamada) {
                    primeraLlamada = false
                    if (position == inicial) return
                }
                alElegir(opciones[position])
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }
}
