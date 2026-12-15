package com.example.incash_proyecto.dashboard

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.incash_proyecto.DashboardActivity
import com.example.incash_proyecto.Preferencias
import com.example.incash_proyecto.R
import com.example.incash_proyecto.Sesion
import com.example.incash_proyecto.movimientos.Movimiento
import com.example.incash_proyecto.movimientos.MovimientoFormActivity
import com.example.incash_proyecto.movimientos.MovimientosRepo
import com.example.incash_proyecto.movimientos.emojiCategoria
import com.example.incash_proyecto.movimientos.formatoCop
import com.example.incash_proyecto.movimientos.resumenPorCategoria
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

class DashboardFragment : Fragment(R.layout.fragment_dashboard) {

    private data class Datos(
        val ingresosTotal: Long,
        val gastosTotal: Long,
        val ingresosMes: Long,
        val gastosMes: Long,
        val recientes: List<Movimiento>,
        val gastosDelMes: List<Movimiento>
    )

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.findViewById<TextView>(R.id.tvSaludo).text = getString(R.string.saludo, Sesion.nombre(requireContext()))
        savedInstanceState?.getString(KEY_MES)?.let { mes = YearMonth.parse(it) }
        pintarMes(view)
        // Flechas del resumen mensual: se puede ir hacia atrás, pero no más allá del mes actual.
        view.findViewById<View>(R.id.btnMesAnterior).setOnClickListener { cambiarMes(-1) }
        view.findViewById<View>(R.id.btnMesSiguiente).setOnClickListener { cambiarMes(1) }
        view.findViewById<View>(R.id.tvVerTodos).setOnClickListener {
            (activity as? DashboardActivity)?.irAMovimientos()
        }
        // El ojo guarda su estado; si en Preferencias se pidió, tapa también los demás montos.
        view.findViewById<View>(R.id.btnOjo).setOnClickListener {
            Preferencias.setOcultarSaldo(requireContext(), !Preferencias.ocultarSaldo(requireContext()))
            datos?.let { pintar(it) } ?: pintarSaldo(view)
        }
        pintarSaldo(view)
    }

    private var saldoTexto = "$0"
    private var datos: Datos? = null
    private var mes: YearMonth = YearMonth.now()

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_MES, mes.toString())
    }

    private fun cambiarMes(delta: Long) {
        val nuevo = mes.plusMonths(delta)
        if (nuevo.isAfter(YearMonth.now())) return
        mes = nuevo
        view?.let { pintarMes(it) }
        cargarDatos()
    }

    private fun pintarMes(v: View) {
        v.findViewById<TextView>(R.id.tvMes).text = mes
            .format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("es")))
            .replaceFirstChar { it.uppercase() }
        v.findViewById<View>(R.id.btnMesSiguiente).apply {
            val habilitado = mes.isBefore(YearMonth.now())
            isEnabled = habilitado
            alpha = if (habilitado) 1f else 0.3f
        }
    }

    /** Pone un monto, o "$ ••••••" si está oculto (con una descripción legible para TalkBack). */
    private fun TextView.monto(texto: String, ocultar: Boolean) {
        text = Preferencias.textoMonto(texto, ocultar)
        contentDescription = if (ocultar) getString(R.string.monto_oculto) else null
    }

    private fun pintarSaldo(v: View) {
        val ocultar = Preferencias.ocultarSaldo(requireContext())
        v.findViewById<TextView>(R.id.tvSaldo).apply {
            text = Preferencias.textoMonto(saldoTexto, ocultar)
            contentDescription = if (ocultar) getString(R.string.saldo_oculto) else null // TalkBack no lee los puntos
        }
        v.findViewById<ImageButton>(R.id.btnOjo).apply {
            setImageResource(if (ocultar) R.drawable.ic_ojo_tachado else R.drawable.ic_ojo)
            contentDescription = getString(if (ocultar) R.string.mostrar_saldo else R.string.ocultar_saldo)
        }
    }

    // Recarga al volver de crear/editar un movimiento.
    override fun onResume() {
        super.onResume()
        cargarDatos()
    }

    private var carga: Job? = null

    private fun cargarDatos() {
        val ctx = requireContext()
        val usuarioId = Sesion.usuarioId(ctx)
        val inicioMes = mes.atDay(1)
        val finMes = mes.plusMonths(1).atDay(1) // sin incluir
        carga?.cancel() // si se cambia de mes rápido, una carga vieja no pisa la nueva
        carga = viewLifecycleOwner.lifecycleScope.launch {
            try {
                val datos = coroutineScope {
                    // Saldo con toda la historia; el resto, solo del mes elegido (filtrado en SQL).
                    val total = async { MovimientosRepo.totales(ctx, usuarioId) }
                    val delMes = async { MovimientosRepo.totales(ctx, usuarioId, inicioMes, finMes) }
                    val recientes = async { MovimientosRepo.listar(ctx, usuarioId, limite = 4) }
                    val gastos = async { MovimientosRepo.listar(ctx, usuarioId, "gasto", desde = inicioMes, hasta = finMes) }
                    val t = total.await()
                    val m = delMes.await()
                    Datos(t.first, t.second, m.first, m.second, recientes.await(), gastos.await())
                }
                pintar(datos)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Log.e("DASHBOARD", "Error cargando datos", e)
                context?.let { Toast.makeText(it, R.string.datos_error, Toast.LENGTH_LONG).show() }
            }
        }
    }

    private fun pintar(d: Datos) {
        val v = view ?: return
        val ctx = requireContext()
        datos = d
        val ocultarResto = Preferencias.ocultarSaldo(ctx) && Preferencias.ocultarTodo(ctx)

        // Saldo y totales
        val saldo = d.ingresosTotal - d.gastosTotal
        saldoTexto = if (saldo < 0) "-" + formatoCop(-saldo) else formatoCop(saldo)
        pintarSaldo(v)
        v.findViewById<TextView>(R.id.tvIngresosCard).monto(formatoCop(d.ingresosTotal), ocultarResto)
        v.findViewById<TextView>(R.id.tvGastosCard).monto(formatoCop(d.gastosTotal), ocultarResto)

        // Resumen mensual
        v.findViewById<TextView>(R.id.tvIngresosMes).monto("+" + formatoCop(d.ingresosMes), ocultarResto)
        v.findViewById<TextView>(R.id.tvGastosMes).monto("-" + formatoCop(d.gastosMes), ocultarResto)

        // Gastos por categoría: hasta 4 porciones; las demás se suman en "Más categorías",
        // así el total del centro coincide con los gastos del mes.
        val top = resumenPorCategoria(d.gastosDelMes)
        v.findViewById<TextView>(R.id.tvTotalCategorias).monto(formatoCop(top.sumOf { it.second }), ocultarResto)

        val colores = listOf(R.color.inc_blue, R.color.inc_navy, R.color.inc_gray, R.color.inc_border)
            .map { ContextCompat.getColor(ctx, it) }
        v.findViewById<DonutView>(R.id.donut).setDatos(top.mapIndexed { i, par -> par.second to colores[i] })

        val llCategorias = v.findViewById<LinearLayout>(R.id.llCategorias)
        llCategorias.removeAllViews()
        if (top.isEmpty()) llCategorias.addView(textoVacio(getString(R.string.sin_gastos_mes)))
        top.forEachIndexed { i, (categoria, monto) ->
            val fila = LayoutInflater.from(ctx).inflate(R.layout.item_categoria, llCategorias, false)
            fila.findViewById<TextView>(R.id.tvIcono).text = emojiCategoria(categoria)
            fila.findViewById<TextView>(R.id.tvNombre).text = categoria
            fila.findViewById<TextView>(R.id.tvMonto).monto(formatoCop(monto), ocultarResto)
            separar(fila, i)
            llCategorias.addView(fila)
        }

        // Últimos movimientos
        val llUltimos = v.findViewById<LinearLayout>(R.id.llUltimos)
        llUltimos.removeAllViews()
        if (d.recientes.isEmpty()) llUltimos.addView(textoVacio(getString(R.string.aun_no_tienes_movimientos)))
        d.recientes.forEachIndexed { i, m ->
            val fila = LayoutInflater.from(ctx).inflate(R.layout.item_movimiento_reciente, llUltimos, false)
            fila.findViewById<TextView>(R.id.tvIcono).text = emojiCategoria(m.categoria)
            fila.findViewById<TextView>(R.id.tvNombre).text = m.descripcion.ifBlank { m.categoria }
            fila.findViewById<TextView>(R.id.tvTipo).text = getString(if (m.esIngreso) R.string.ingreso else R.string.gasto)
            fila.findViewById<TextView>(R.id.tvMonto).apply {
                monto((if (m.esIngreso) "+" else "-") + formatoCop(m.monto), ocultarResto)
                setTextColor(ContextCompat.getColor(ctx, if (m.esIngreso) R.color.inc_blue else R.color.inc_navy))
            }
            // Igual que en Movimientos: tocar la fila abre la edición.
            fila.setOnClickListener {
                startActivity(Intent(ctx, MovimientoFormActivity::class.java).putExtra(MovimientoFormActivity.EXTRA, m))
            }
            separar(fila, i)
            llUltimos.addView(fila)
        }
    }

    private companion object {
        const val KEY_MES = "mes"
    }

    private fun textoVacio(texto: String) = TextView(requireContext()).apply {
        setTextAppearance(R.style.Inc_Small)
        text = texto
    }

    private fun separar(fila: View, indice: Int) {
        if (indice == 0) return
        (fila.layoutParams as LinearLayout.LayoutParams).topMargin = (12 * resources.displayMetrics.density).toInt()
    }
}
