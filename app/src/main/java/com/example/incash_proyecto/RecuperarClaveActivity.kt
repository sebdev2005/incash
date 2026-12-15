package com.example.incash_proyecto

import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.incash_proyecto.db.UsuariosRepo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** "¿Olvidaste tu contraseña?": con el correo y el nombre completo del registro se pone una contraseña nueva. */
class RecuperarClaveActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_recuperar_clave)
        findViewById<View>(R.id.btnVolver).setOnClickListener { finish() }

        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etNombre = findViewById<EditText>(R.id.etNombre)
        val etNueva = findViewById<EditText>(R.id.etNueva)
        val etConfirmar = findViewById<EditText>(R.id.etConfirmar)
        val btnCambiar = findViewById<Button>(R.id.btnCambiar)

        fun error(mensaje: Int, campo: EditText) {
            Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show()
            campo.requestFocus()
        }

        btnCambiar.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val nombre = etNombre.text.toString().trim()
            // Las contraseñas no se recortan: los espacios también cuentan.
            val nueva = etNueva.text.toString()
            val confirmar = etConfirmar.text.toString()

            when {
                !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> return@setOnClickListener error(R.string.correo_invalido, etEmail)
                nombre.isEmpty() -> return@setOnClickListener error(R.string.falta_nombre, etNombre)
                nueva.length < 8 -> return@setOnClickListener error(R.string.clave_corta, etNueva)
                nueva != confirmar -> return@setOnClickListener error(R.string.claves_no_coinciden, etConfirmar)
            }

            btnCambiar.isEnabled = false // evita enviar dos veces
            lifecycleScope.launch {
                val cambiada = try {
                    UsuariosRepo.cambiarClave(this@RecuperarClaveActivity, email, nombre, nueva)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Toast.makeText(this@RecuperarClaveActivity, R.string.clave_cambio_error, Toast.LENGTH_LONG).show()
                    btnCambiar.isEnabled = true
                    return@launch
                }
                if (cambiada) {
                    Toast.makeText(this@RecuperarClaveActivity, R.string.clave_cambiada, Toast.LENGTH_LONG).show()
                    finish()
                } else {
                    // Mensaje genérico: no revela si el correo existe ni cuál de los dos datos falló.
                    Toast.makeText(this@RecuperarClaveActivity, R.string.recuperar_no_coincide, Toast.LENGTH_LONG).show()
                    btnCambiar.isEnabled = true
                }
            }
        }
    }
}
