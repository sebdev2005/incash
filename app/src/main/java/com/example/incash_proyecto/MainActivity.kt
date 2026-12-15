package com.example.incash_proyecto

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.incash_proyecto.db.UsuariosRepo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Con sesión guardada se entra directo al Dashboard.
        if (Sesion.usuarioId(this) != -1L) {
            startActivity(Intent(this, DashboardActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_main)

        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val tvRegister = findViewById<TextView>(R.id.tvRegister)

        fun error(mensaje: Int, campo: EditText) {
            Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show()
            campo.requestFocus()
        }

        btnLogin.setOnClickListener {
            val email = etEmail.text.toString().trim()
            // La contraseña no se recorta: los espacios también cuentan.
            val password = etPassword.text.toString()

            when {
                email.isEmpty() -> return@setOnClickListener error(R.string.falta_correo, etEmail)
                !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> return@setOnClickListener error(R.string.correo_invalido, etEmail)
                password.isEmpty() -> return@setOnClickListener error(R.string.falta_clave, etPassword)
            }

            Toast.makeText(this, R.string.verificando_credenciales, Toast.LENGTH_SHORT).show()
            btnLogin.isEnabled = false

            lifecycleScope.launch {
                realizarLogin(email, password)
                btnLogin.isEnabled = true
            }
        }

        findViewById<TextView>(R.id.tvOlvide).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(R.string.olvide_titulo)
                .setMessage(R.string.olvide_mensaje)
                .setPositiveButton(R.string.entendido, null)
                .show()
        }

        tvRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private suspend fun realizarLogin(email: String, pass: String) {
        val usuario = try {
            UsuariosRepo.login(this, email, pass)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Toast.makeText(this, R.string.login_error, Toast.LENGTH_LONG).show()
            return
        }

        if (usuario != null) {
            Sesion.iniciar(this, usuario)
            Toast.makeText(this, getString(R.string.bienvenido, usuario.nombre), Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, DashboardActivity::class.java))
            finish()
        } else {
            Toast.makeText(this, R.string.login_incorrecto, Toast.LENGTH_LONG).show()
        }
    }
}
