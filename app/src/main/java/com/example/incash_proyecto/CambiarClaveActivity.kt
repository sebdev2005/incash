package com.example.incash_proyecto

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.incash_proyecto.db.UsuariosRepo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Cambiar la contraseña desde Perfil, con la sesión iniciada y pidiendo la contraseña actual.
 * Reemplaza la antigua recuperación por correo + nombre, que dejaba entrar a cualquiera
 * que conociera esos dos datos.
 */
class CambiarClaveActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val usuarioId = Sesion.usuarioId(this)
        if (usuarioId == -1L) { // sin sesión no hay nada que cambiar
            finish()
            return
        }
        setContentView(R.layout.activity_cambiar_clave)
        findViewById<View>(R.id.btnVolver).setOnClickListener { finish() }

        val etActual = findViewById<EditText>(R.id.etActual)
        val etNueva = findViewById<EditText>(R.id.etNueva)
        val etConfirmar = findViewById<EditText>(R.id.etConfirmar)
        val btnCambiar = findViewById<Button>(R.id.btnCambiar)

        fun error(mensaje: Int, campo: EditText) {
            Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show()
            campo.requestFocus()
        }

        btnCambiar.setOnClickListener {
            val actual = etActual.text.toString()
            val nueva = etNueva.text.toString()
            val confirmar = etConfirmar.text.toString()

            when {
                actual.isEmpty() -> return@setOnClickListener error(R.string.falta_clave, etActual)
                nueva.length < 8 -> return@setOnClickListener error(R.string.clave_corta, etNueva)
                nueva == actual -> return@setOnClickListener error(R.string.clave_nueva_igual, etNueva)
                nueva != confirmar -> return@setOnClickListener error(R.string.claves_no_coinciden, etConfirmar)
            }

            btnCambiar.isEnabled = false // evita enviar dos veces
            lifecycleScope.launch {
                val cambiada = try {
                    UsuariosRepo.cambiarClave(this@CambiarClaveActivity, usuarioId, actual, nueva)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Toast.makeText(this@CambiarClaveActivity, R.string.clave_cambio_error, Toast.LENGTH_LONG).show()
                    btnCambiar.isEnabled = true
                    return@launch
                }
                if (cambiada) {
                    Toast.makeText(this@CambiarClaveActivity, R.string.clave_cambiada, Toast.LENGTH_LONG).show()
                    finish()
                } else {
                    error(R.string.clave_actual_incorrecta, etActual)
                    btnCambiar.isEnabled = true
                }
            }
        }
    }
}
