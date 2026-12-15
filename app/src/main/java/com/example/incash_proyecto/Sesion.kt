package com.example.incash_proyecto

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.appcompat.app.AlertDialog
import com.example.incash_proyecto.db.Usuario

/**
 * Sesión del usuario guardada en SharedPreferences ("sesion.xml"): se recuerda al cerrar la app.
 * Este archivo está excluido de los respaldos (ver res/xml), así una copia restaurada
 * en otro teléfono no queda con la sesión abierta.
 */
object Sesion {
    private fun prefs(context: Context) = context.getSharedPreferences("sesion", Context.MODE_PRIVATE)

    fun iniciar(context: Context, usuario: Usuario) {
        prefs(context).edit()
            .putLong("usuario_id", usuario.id)
            .putString("nombre", usuario.nombre)
            .putString("email", usuario.email)
            .apply()
    }

    /** -1 si no hay sesión. */
    fun usuarioId(context: Context): Long = prefs(context).getLong("usuario_id", -1)

    fun nombre(context: Context): String = prefs(context).getString("nombre", "") ?: ""

    fun email(context: Context): String = prefs(context).getString("email", "") ?: ""

    /** Pregunta antes de cerrar sesión; usarlo desde los botones de "Cerrar sesión". */
    fun confirmarCerrar(activity: Activity) {
        AlertDialog.Builder(activity)
            .setTitle(R.string.cerrar_sesion_pregunta)
            .setMessage(R.string.cerrar_sesion_mensaje)
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton(R.string.cerrar_sesion) { _, _ -> cerrar(activity) }
            .show()
    }

    /** Borra la sesión y vuelve al login sin dejar pantallas atrás. */
    fun cerrar(activity: Activity) {
        prefs(activity).edit().clear().apply()
        activity.startActivity(
            Intent(activity, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
    }
}
