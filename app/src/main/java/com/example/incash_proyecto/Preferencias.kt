package com.example.incash_proyecto

import android.content.Context
import android.content.SharedPreferences

/** Preferencias del usuario. Se guardan por usuario (clave con el id de la sesión). */
object Preferencias {

    val PAGINAS = intArrayOf(10, 20, 50)
    const val PAGINA_POR_DEFECTO = 10
    val FILTROS = arrayOf("todos", "ingreso", "gasto")

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences("preferencias", Context.MODE_PRIVATE)

    private fun clave(context: Context, nombre: String) = "${Sesion.usuarioId(context)}_$nombre"

    /** Devuelve [valor] si es una opción permitida; si no, [defecto]. Lógica pura (probada con tests). */
    fun valorValido(valor: String?, permitidos: Array<String>, defecto: String): String =
        if (valor != null && valor in permitidos) valor else defecto

    fun paginaValida(valor: Int): Int = if (valor in PAGINAS) valor else PAGINA_POR_DEFECTO

    // Al crear un movimiento
    fun tipoPorDefecto(c: Context): String =
        valorValido(prefs(c).getString(clave(c, "tipo"), null), arrayOf("gasto", "ingreso"), "gasto")
    fun setTipoPorDefecto(c: Context, v: String) = prefs(c).edit().putString(clave(c, "tipo"), v).apply()

    fun categoriaPorDefecto(c: Context): String? = prefs(c).getString(clave(c, "categoria"), null)
    fun setCategoriaPorDefecto(c: Context, v: String) = prefs(c).edit().putString(clave(c, "categoria"), v).apply()

    fun metodoPorDefecto(c: Context): String? = prefs(c).getString(clave(c, "metodo"), null)
    fun setMetodoPorDefecto(c: Context, v: String) = prefs(c).edit().putString(clave(c, "metodo"), v).apply()

    // Lista de movimientos
    fun filtroInicial(c: Context): String =
        valorValido(prefs(c).getString(clave(c, "filtro"), null), FILTROS, "todos")
    fun setFiltroInicial(c: Context, v: String) = prefs(c).edit().putString(clave(c, "filtro"), v).apply()

    fun porPagina(c: Context): Int = paginaValida(prefs(c).getInt(clave(c, "pagina"), PAGINA_POR_DEFECTO))
    fun setPorPagina(c: Context, v: Int) = prefs(c).edit().putInt(clave(c, "pagina"), paginaValida(v)).apply()

    // Privacidad
    /** Estado del ojo del Inicio: si los montos están ocultos ahora mismo. */
    fun ocultarSaldo(c: Context): Boolean = prefs(c).getBoolean(clave(c, "ocultar_saldo"), false)
    fun setOcultarSaldo(c: Context, v: Boolean) = prefs(c).edit().putBoolean(clave(c, "ocultar_saldo"), v).apply()

    /** Al ocultar con el ojo, tapar también ingresos, gastos y demás montos del Inicio (no solo el saldo). */
    fun ocultarTodo(c: Context): Boolean = prefs(c).getBoolean(clave(c, "ocultar_todo"), false)
    fun setOcultarTodo(c: Context, v: Boolean) = prefs(c).edit().putBoolean(clave(c, "ocultar_todo"), v).apply()

    /** Empezar con el saldo oculto cada vez que se abre la app o se inicia sesión. */
    fun ocultarAlAbrir(c: Context): Boolean = prefs(c).getBoolean(clave(c, "ocultar_al_abrir"), false)
    fun setOcultarAlAbrir(c: Context, v: Boolean) = prefs(c).edit().putBoolean(clave(c, "ocultar_al_abrir"), v).apply()

    /** Texto a mostrar para un monto ya formateado, según la preferencia. */
    fun textoMonto(formateado: String, ocultar: Boolean): String = if (ocultar) "$ ••••••" else formateado
}
