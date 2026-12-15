package com.example.incash_proyecto.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class Usuario(val id: Long, val nombre: String, val email: String)

/** Iteraciones de PBKDF2 para contraseñas nuevas o actualizadas. */
const val ITERACIONES_CLAVE = 120_000

object UsuariosRepo {

    /** Crea el usuario. Devuelve null si el correo ya está registrado. */
    suspend fun registrar(context: Context, nombre: String, email: String, clave: String): Usuario? =
        withContext(Dispatchers.IO) {
            val correo = email.lowercase()
            val valores = ContentValues().apply {
                put("nombre", nombre)
                put("email", correo)
                putAll(valoresClave(clave))
            }
            try {
                Usuario(AppDb.get(context).writableDatabase.insertOrThrow("usuarios", null, valores), nombre, correo)
            } catch (e: SQLiteConstraintException) {
                null // el correo ya existe (unique)
            }
        }

    /**
     * Devuelve el usuario si el correo y la contraseña coinciden; si no, null.
     * Si la contraseña estaba guardada con menos iteraciones, la vuelve a guardar con las actuales.
     */
    suspend fun login(context: Context, email: String, clave: String): Usuario? =
        withContext(Dispatchers.IO) {
            val db = AppDb.get(context).writableDatabase
            val correo = email.lowercase()
            val encontrado = db.rawQuery(
                "select id, nombre, pass_hash, salt, iteraciones from usuarios where email = ?", arrayOf(correo)
            ).use { c ->
                if (!c.moveToFirst()) return@use null
                val salt = Base64.getDecoder().decode(c.getString(3))
                val iteraciones = c.getInt(4)
                if (clavesIguales(hashClave(clave, salt, iteraciones), c.getString(2))) {
                    Usuario(c.getLong(0), c.getString(1), correo) to iteraciones
                } else null
            } ?: return@withContext null

            val (usuario, iteraciones) = encontrado
            if (iteraciones < ITERACIONES_CLAVE) guardarClave(db, usuario.id, clave)
            usuario
        }

    /**
     * "Olvidé mi contraseña": si el correo y el nombre completo coinciden con una cuenta,
     * le pone la contraseña nueva (con salt nuevo). Devuelve false si no coinciden.
     */
    suspend fun cambiarClave(context: Context, email: String, nombre: String, nueva: String): Boolean =
        withContext(Dispatchers.IO) {
            val db = AppDb.get(context).writableDatabase
            val id = db.rawQuery("select id, nombre from usuarios where email = ?", arrayOf(email.lowercase())).use { c ->
                if (c.moveToFirst() && mismoNombre(c.getString(1), nombre)) c.getLong(0) else null
            } ?: return@withContext false
            guardarClave(db, id, nueva)
        }

    private fun guardarClave(db: SQLiteDatabase, usuarioId: Long, clave: String): Boolean =
        db.update("usuarios", valoresClave(clave), "id = ?", arrayOf(usuarioId.toString())) == 1

    /** Hash, salt nuevo e iteraciones actuales, listos para guardar. */
    private fun valoresClave(clave: String) = ContentValues().apply {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        put("pass_hash", hashClave(clave, salt))
        put("salt", Base64.getEncoder().encodeToString(salt))
        put("iteraciones", ITERACIONES_CLAVE)
    }
}

/** Compara nombres sin importar mayúsculas ni espacios de más ("ana  demo " = "Ana Demo"). */
fun mismoNombre(a: String, b: String): Boolean {
    fun normalizar(s: String) = s.trim().split(Regex("\\s+")).joinToString(" ")
    return normalizar(a).equals(normalizar(b), ignoreCase = true)
}

/** PBKDF2: la contraseña nunca se guarda en texto plano. */
fun hashClave(clave: String, salt: ByteArray, iteraciones: Int = ITERACIONES_CLAVE): String {
    val spec = PBEKeySpec(clave.toCharArray(), salt, iteraciones, 256)
    try {
        val hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return Base64.getEncoder().encodeToString(hash)
    } finally {
        spec.clearPassword()
    }
}

fun clavesIguales(a: String, b: String) = MessageDigest.isEqual(a.toByteArray(), b.toByteArray())
