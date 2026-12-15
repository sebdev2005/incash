package com.example.incash_proyecto

import android.os.Bundle
import android.text.Html
import android.util.Patterns
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.incash_proyecto.db.UsuariosRepo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class RegisterActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)
        findViewById<View>(R.id.btnVolver).setOnClickListener { finish() }

        val etFullName = findViewById<EditText>(R.id.etFullName)
        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val etConfirmPassword = findViewById<EditText>(R.id.etConfirmPassword)
        val cbTerms = findViewById<CheckBox>(R.id.cbTerms)
        val tvTerms = findViewById<TextView>(R.id.tvTerms)
        val btnRegister = findViewById<Button>(R.id.btnRegister)
        val tvLogin = findViewById<TextView>(R.id.tvLogin)

        // Términos con negrita
        tvTerms.text = Html.fromHtml(getString(R.string.terminos_aceptar_html), Html.FROM_HTML_MODE_LEGACY)

        // Tocar sobre el texto de los términos también marca/desmarca el checkbox
        tvTerms.setOnClickListener {
            cbTerms.isChecked = !cbTerms.isChecked
        }

        fun error(mensaje: Int, campo: View?) {
            Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show()
            campo?.requestFocus()
        }

        btnRegister.setOnClickListener {
            val fullName = etFullName.text.toString().trim()
            val email = etEmail.text.toString().trim()
            // Las contraseñas no se recortan: los espacios también cuentan.
            val password = etPassword.text.toString()
            val confirmPassword = etConfirmPassword.text.toString()

            when {
                fullName.isEmpty() -> return@setOnClickListener error(R.string.falta_nombre, etFullName)
                email.isEmpty() -> return@setOnClickListener error(R.string.falta_correo, etEmail)
                !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> return@setOnClickListener error(R.string.correo_invalido, etEmail)
                password.isEmpty() -> return@setOnClickListener error(R.string.falta_clave, etPassword)
                password.length < 8 -> return@setOnClickListener error(R.string.clave_corta, etPassword)
                confirmPassword.isEmpty() -> return@setOnClickListener error(R.string.falta_confirmar, etConfirmPassword)
                password != confirmPassword -> return@setOnClickListener error(R.string.claves_no_coinciden, etConfirmPassword)
                !cbTerms.isChecked -> return@setOnClickListener error(R.string.falta_aceptar_terminos, null)
            }

            Toast.makeText(this, R.string.creando_cuenta, Toast.LENGTH_SHORT).show()
            btnRegister.isEnabled = false

            lifecycleScope.launch {
                val usuario = try {
                    UsuariosRepo.registrar(this@RegisterActivity, fullName, email, password)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Toast.makeText(this@RegisterActivity, R.string.registro_error, Toast.LENGTH_LONG).show()
                    btnRegister.isEnabled = true
                    return@launch
                }
                btnRegister.isEnabled = true

                if (usuario != null) {
                    Toast.makeText(this@RegisterActivity, R.string.cuenta_creada, Toast.LENGTH_SHORT).show()
                    finish()
                } else {
                    error(R.string.correo_repetido, etEmail)
                }
            }
        }

        findViewById<TextView>(R.id.tvVerTerminos).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(R.string.terminos_titulo)
                .setMessage(R.string.terminos_texto)
                .setPositiveButton(R.string.entendido, null)
                .show()
        }

        tvLogin.setOnClickListener { finish() }
    }
}
