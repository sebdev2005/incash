package com.example.incash_proyecto.movimientos

import android.app.DatePickerDialog
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.IntentCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.incash_proyecto.Preferencias
import com.example.incash_proyecto.R
import com.example.incash_proyecto.Sesion
import android.widget.RadioGroup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate

class MovimientoFormActivity : AppCompatActivity() {

    companion object {
        const val EXTRA = "movimiento"
        private const val KEY_FECHA = "fecha"
    }

    private var fecha: LocalDate = LocalDate.now()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_movimiento_form)
        findViewById<View>(R.id.btnVolver).setOnClickListener { finish() }

        val usuarioId = Sesion.usuarioId(this)
        val existente = IntentCompat.getSerializableExtra(intent, EXTRA, Movimiento::class.java)

        val rgTipo = findViewById<RadioGroup>(R.id.rgTipo)
        val etMonto = findViewById<EditText>(R.id.etMonto)
        val etDescripcion = findViewById<EditText>(R.id.etDescripcion)
        val spCategoria = findViewById<Spinner>(R.id.spCategoria)
        val spMetodo = findViewById<Spinner>(R.id.spMetodo)
        val tvFecha = findViewById<TextView>(R.id.tvFecha)
        val btnGuardar = findViewById<Button>(R.id.btnGuardar)
        val btnEliminar = findViewById<Button>(R.id.btnEliminar)

        // Pone los puntos de miles mientras se escribe: 100000 -> 100.000.
        // El cursor queda delante de los mismos dígitos, así se puede corregir en medio del número.
        etMonto.doAfterTextChanged { texto ->
            val actual = texto?.toString() ?: ""
            val formateado = montoDesdeTexto(actual)?.let(::formatoMiles) ?: ""
            if (formateado != actual) {
                val digitosALaDerecha = actual.substring(etMonto.selectionEnd.coerceIn(0, actual.length)).count(Char::isDigit)
                etMonto.setText(formateado)
                etMonto.setSelection(posicionCursor(formateado, digitosALaDerecha))
            }
        }

        spMetodo.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, METODOS_PAGO)

        // La lista de categorías depende del tipo. Una categoría vieja que ya no corresponde
        // se conserva al editar, para no cambiarla sin que el usuario lo pida.
        fun ponerCategorias(tipo: String, preferida: String?) {
            var opciones = categoriasPara(tipo)
            if (existente != null && existente.tipo == tipo && existente.categoria !in opciones) {
                opciones += existente.categoria
            }
            spCategoria.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, opciones)
            spCategoria.setSelection(opciones.indexOf(preferida).coerceAtLeast(0))
        }
        fun tipoMarcado() = if (rgTipo.checkedRadioButtonId == R.id.rbIngreso) "ingreso" else "gasto"

        if (existente != null) {
            findViewById<TextView>(R.id.tvTituloForm).setText(R.string.editar_movimiento)
            rgTipo.check(if (existente.esIngreso) R.id.rbIngreso else R.id.rbGasto)
            etMonto.setText(formatoMiles(existente.monto))
            etDescripcion.setText(existente.descripcion)
            ponerCategorias(existente.tipo, existente.categoria)
            spMetodo.setSelection(METODOS_PAGO.indexOf(existente.metodoPago).coerceAtLeast(0))
            fecha = existente.fecha
            btnEliminar.visibility = View.VISIBLE
        } else {
            // Valores por defecto elegidos en Preferencias
            rgTipo.check(if (Preferencias.tipoPorDefecto(this) == "ingreso") R.id.rbIngreso else R.id.rbGasto)
            ponerCategorias(tipoMarcado(), Preferencias.categoriaPorDefecto(this))
            spMetodo.setSelection(METODOS_PAGO.indexOf(Preferencias.metodoPorDefecto(this)).coerceAtLeast(0))
        }

        // Al cambiar el tipo se mantiene la categoría si existe en la nueva lista (p. ej. "Otros").
        rgTipo.setOnCheckedChangeListener { _, _ ->
            val actual = spCategoria.selectedItem as? String
            val tipo = tipoMarcado()
            ponerCategorias(tipo, if (actual in categoriasPara(tipo)) actual else Preferencias.categoriaPorDefecto(this))
        }

        // La fecha elegida se conserva al rotar la pantalla.
        savedInstanceState?.getString(KEY_FECHA)?.let { fecha = LocalDate.parse(it) }
        tvFecha.text = etiquetaFecha(fecha)
        tvFecha.setOnClickListener {
            DatePickerDialog(this, { _, y, m, d ->
                fecha = LocalDate.of(y, m + 1, d)
                // La fecha elegida se conserva al rotar la pantalla.
        savedInstanceState?.getString(KEY_FECHA)?.let { fecha = LocalDate.parse(it) }
        tvFecha.text = etiquetaFecha(fecha)
            }, fecha.year, fecha.monthValue - 1, fecha.dayOfMonth).apply {
                datePicker.maxDate = System.currentTimeMillis() // no se registran movimientos en el futuro
            }.show()
        }

        btnGuardar.setOnClickListener {
            val monto = montoDesdeTexto(etMonto.text)
            val descripcion = etDescripcion.text.toString().trim()
            if (monto == null || monto <= 0) {
                Toast.makeText(this, R.string.monto_invalido, Toast.LENGTH_SHORT).show()
                etMonto.requestFocus()
                return@setOnClickListener
            }
            if (descripcion.isEmpty()) {
                Toast.makeText(this, R.string.falta_descripcion, Toast.LENGTH_SHORT).show()
                etDescripcion.requestFocus()
                return@setOnClickListener
            }
            val mov = Movimiento(
                id = existente?.id,
                tipo = tipoMarcado(),
                monto = monto,
                categoria = spCategoria.selectedItem as String,
                metodoPago = spMetodo.selectedItem as String,
                descripcion = descripcion,
                fecha = fecha
            )
            ejecutar(btnGuardar, if (existente == null) R.string.movimiento_creado else R.string.movimiento_actualizado) {
                MovimientosRepo.guardar(this, usuarioId, mov)
            }
        }

        btnEliminar.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(R.string.eliminar_movimiento)
                .setMessage(R.string.eliminar_movimiento_pregunta)
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.eliminar) { _, _ ->
                    val id = existente?.id ?: return@setPositiveButton
                    ejecutar(btnEliminar, R.string.movimiento_eliminado) { MovimientosRepo.eliminar(this, usuarioId, id) }
                }
                .show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_FECHA, fecha.toString())
    }

    private fun ejecutar(boton: Button, exito: Int, accion: suspend () -> Unit) {
        boton.isEnabled = false // evita guardar dos veces
        lifecycleScope.launch {
            try {
                accion()
                Toast.makeText(this@MovimientoFormActivity, exito, Toast.LENGTH_SHORT).show()
                finish()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("MOVIMIENTOS", "Error guardando", e)
                Toast.makeText(this@MovimientoFormActivity, R.string.accion_error, Toast.LENGTH_LONG).show()
                boton.isEnabled = true
            }
        }
    }
}
