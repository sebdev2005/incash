package com.example.incash_proyecto.dashboard

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.incash_proyecto.CambiarClaveActivity
import com.example.incash_proyecto.PreferenciasActivity
import com.example.incash_proyecto.R
import com.example.incash_proyecto.Sesion

class PerfilFragment : Fragment(R.layout.fragment_perfil) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val ctx = requireContext()
        view.findViewById<TextView>(R.id.tvNombre).text = Sesion.nombre(ctx)
        // Las sesiones abiertas antes de esta versión no guardaban el correo: en ese caso no se muestra.
        val email = Sesion.email(ctx)
        val visibilidadEmail = if (email.isEmpty()) View.GONE else View.VISIBLE
        view.findViewById<TextView>(R.id.tvEmail).apply {
            text = email
            visibility = visibilidadEmail
        }
        view.findViewById<View>(R.id.tvEtiquetaEmail).visibility = visibilidadEmail

        view.findViewById<View>(R.id.btnPreferencias).setOnClickListener {
            startActivity(Intent(ctx, PreferenciasActivity::class.java))
        }
        view.findViewById<View>(R.id.btnCambiarClave).setOnClickListener {
            startActivity(Intent(ctx, CambiarClaveActivity::class.java))
        }
        view.findViewById<View>(R.id.btnCerrarSesion).setOnClickListener { Sesion.confirmarCerrar(requireActivity()) }
        // Igual que el botón atrás del teléfono: el Dashboard vuelve a la pestaña Inicio.
        view.findViewById<View>(R.id.btnVolver).setOnClickListener { requireActivity().onBackPressedDispatcher.onBackPressed() }
    }
}
