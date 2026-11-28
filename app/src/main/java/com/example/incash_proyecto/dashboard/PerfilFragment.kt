package com.example.incash_proyecto.dashboard

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.incash_proyecto.PreferenciasActivity
import com.example.incash_proyecto.R
import com.example.incash_proyecto.Sesion

class PerfilFragment : Fragment(R.layout.fragment_perfil) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.findViewById<TextView>(R.id.tvEmail).text = Sesion.nombre(requireContext())
        view.findViewById<View>(R.id.btnPreferencias).setOnClickListener {
            startActivity(Intent(requireContext(), PreferenciasActivity::class.java))
        }
        view.findViewById<View>(R.id.btnCerrarSesion).setOnClickListener { Sesion.confirmarCerrar(requireActivity()) }
        // Igual que el botón atrás del teléfono: el Dashboard vuelve a la pestaña Inicio.
        view.findViewById<View>(R.id.btnVolver).setOnClickListener { requireActivity().onBackPressedDispatcher.onBackPressed() }
    }
}
