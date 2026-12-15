package com.example.incash_proyecto.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Base de datos local (SQLite) de la app.
 *
 * Cada vez que cambie el esquema: subir [VERSION] y agregar un paso en [onUpgrade]
 * (y el mismo cambio en [onCreate] para instalaciones nuevas). Nunca borrar tablas con datos.
 */
class AppDb private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "incash.db", null, VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """create table usuarios (
                id          integer primary key autoincrement,
                nombre      text    not null,
                email       text    not null unique,
                pass_hash   text    not null,
                salt        text    not null,
                iteraciones integer not null default $ITERACIONES_V1
            )"""
        )
        // fecha en texto ISO (yyyy-MM-dd): así ordena y compara bien como texto.
        db.execSQL(
            """create table movimientos (
                id          integer primary key autoincrement,
                usuario_id  integer not null references usuarios(id) on delete cascade,
                tipo        text    not null check (tipo in ('ingreso','gasto')),
                monto       integer not null check (monto > 0),
                categoria   text    not null,
                metodo_pago text,
                descripcion text    not null,
                fecha       text    not null
            )"""
        )
        crearIndiceMovimientos(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Los pasos se aplican en orden, así un teléfono con la versión 1 llega a la última.
        if (oldVersion < 2) {
            // v2: iteraciones de PBKDF2 por usuario (las cuentas viejas quedan con 10.000
            // y se actualizan solas al iniciar sesión) e índice para consultar por usuario y fecha.
            db.execSQL("alter table usuarios add column iteraciones integer not null default $ITERACIONES_V1")
            crearIndiceMovimientos(db)
        }
    }

    private fun crearIndiceMovimientos(db: SQLiteDatabase) {
        db.execSQL("create index if not exists idx_movimientos_usuario_fecha on movimientos(usuario_id, fecha)")
    }

    companion object {
        const val VERSION = 2

        /** Iteraciones con las que se guardaron las contraseñas en la versión 1 de la base. */
        const val ITERACIONES_V1 = 10_000

        @Volatile
        private var instancia: AppDb? = null

        fun get(context: Context): AppDb =
            instancia ?: synchronized(this) { instancia ?: AppDb(context).also { instancia = it } }
    }
}
