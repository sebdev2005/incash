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

        fun error(mensaje: String, campo: EditText) {
            Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show()
            campo.requestFocus()
        }

        btnCambiar.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val nombre = etNombre.text.toString().trim()
            val nueva = etNueva.text.toString().trim()
            val confirmar = etConfirmar.text.toString().trim()

            when {
                !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> return@setOnClickListener error("Ingresa un correo electrónico válido", etEmail)
                nombre.isEmpty() -> return@setOnClickListener error("Ingresa tu nombre completo", etNombre)
                nueva.length < 8 -> return@setOnClickListener error("La contraseña debe tener al menos 8 caracteres", etNueva)
                nueva != confirmar -> return@setOnClickListener error("Las contraseñas no coinciden", etConfirmar)
            }

            btnCambiar.isEnabled = false // evita enviar dos veces
            lifecycleScope.launch {
                val cambiada = try {
                    UsuariosRepo.cambiarClave(this@RecuperarClaveActivity, email, nombre, nueva)
                } catch (e: Exception) {
                    Toast.makeText(this@RecuperarClaveActivity, "No se pudo cambiar la contraseña, intenta de nuevo", Toast.LENGTH_LONG).show()
                    btnCambiar.isEnabled = true
                    return@launch
                }
                if (cambiada) {
                    Toast.makeText(this@RecuperarClaveActivity, "Contraseña actualizada. Ya puedes iniciar sesión.", Toast.LENGTH_LONG).show()
                    finish()
                } else {
                    // Mensaje genérico: no revela si el correo existe ni cuál de los dos datos falló.
                    Toast.makeText(this@RecuperarClaveActivity, "El correo y el nombre no coinciden con ninguna cuenta", Toast.LENGTH_LONG).show()
                    btnCambiar.isEnabled = true
                }
            }
        }
    }
}
