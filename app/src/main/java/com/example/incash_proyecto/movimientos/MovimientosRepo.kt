package com.example.incash_proyecto.movimientos

import android.content.ContentValues
import android.content.Context
import com.example.incash_proyecto.db.AppDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * Movimientos de un usuario en la base local. El usuario se pasa siempre como parámetro
 * (normalmente Sesion.usuarioId(context)), así el repositorio no depende de la sesión.
 */
object MovimientosRepo {

    /**
     * Movimientos más recientes primero.
     * tipo = null trae ambos tipos; limite = null trae todos.
     * [desde] incluye ese día y [hasta] lo excluye; null = sin límite por ese lado.
     */
    suspend fun listar(
        context: Context,
        usuarioId: Long,
        tipo: String? = null,
        limite: Int? = null,
        desde: LocalDate? = null,
        hasta: LocalDate? = null
    ): List<Movimiento> = withContext(Dispatchers.IO) {
        val (where, args) = filtro(usuarioId, desde, hasta)
        val condiciones = StringBuilder(where)
        if (tipo != null) {
            condiciones.append(" and tipo = ?")
            args += tipo
        }
        AppDb.get(context).readableDatabase.rawQuery(
            "select id, tipo, monto, categoria, metodo_pago, descripcion, fecha from movimientos " +
                "where $condiciones order by fecha desc, id desc limit ${limite ?: -1}",
            args.toTypedArray()
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(
                    Movimiento(
                        c.getLong(0), c.getString(1), c.getLong(2), c.getString(3),
                        c.getString(4), c.getString(5), LocalDate.parse(c.getString(6))
                    )
                )
            }
        }
    }

    /**
     * (ingresos, gastos) del usuario. [desde] incluye ese día y [hasta] lo excluye;
     * sin fechas suma toda la historia.
     */
    suspend fun totales(
        context: Context,
        usuarioId: Long,
        desde: LocalDate? = null,
        hasta: LocalDate? = null
    ): Pair<Long, Long> = withContext(Dispatchers.IO) {
        val (where, args) = filtro(usuarioId, desde, hasta)
        AppDb.get(context).readableDatabase.rawQuery(
            "select coalesce(sum(case when tipo = 'ingreso' then monto end), 0), " +
                "coalesce(sum(case when tipo = 'gasto' then monto end), 0) " +
                "from movimientos where $where",
            args.toTypedArray()
        ).use { c ->
            c.moveToFirst()
            c.getLong(0) to c.getLong(1)
        }
    }

    /** Inserta si id es null; si no, actualiza (solo si el movimiento es del usuario). */
    suspend fun guardar(context: Context, usuarioId: Long, m: Movimiento) = withContext(Dispatchers.IO) {
        val valores = ContentValues().apply {
            put("usuario_id", usuarioId)
            put("tipo", m.tipo)
            put("monto", m.monto)
            put("categoria", m.categoria)
            put("metodo_pago", m.metodoPago)
            put("descripcion", m.descripcion)
            put("fecha", m.fecha.toString())
        }
        val db = AppDb.get(context).writableDatabase
        if (m.id == null) db.insertOrThrow("movimientos", null, valores)
        else db.update("movimientos", valores, "id = ? and usuario_id = ?", arrayOf(m.id.toString(), usuarioId.toString()))
    }

    suspend fun eliminar(context: Context, usuarioId: Long, id: Long) = withContext(Dispatchers.IO) {
        AppDb.get(context).writableDatabase.delete(
            "movimientos", "id = ? and usuario_id = ?", arrayOf(id.toString(), usuarioId.toString())
        )
    }

    /** Condición SQL por usuario y rango de fechas, con sus argumentos. */
    private fun filtro(usuarioId: Long, desde: LocalDate?, hasta: LocalDate?): Pair<String, MutableList<String>> {
        val where = StringBuilder("usuario_id = ?")
        val args = mutableListOf(usuarioId.toString())
        if (desde != null) {
            where.append(" and fecha >= ?")
            args += desde.toString()
        }
        if (hasta != null) {
            where.append(" and fecha < ?")
            args += hasta.toString()
        }
        return where.toString() to args
    }
}
