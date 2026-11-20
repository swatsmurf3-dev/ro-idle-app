package roidle.app

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import roidle.nucleo.Cuenta

/** Usuario, contraseña y personaje, cifrados en el teléfono. Solo viajan al servidor del juego. */
object Credenciales {
    private const val ARCHIVO = "cuenta"

    private fun prefs(contexto: Context): SharedPreferences = try {
        val llave = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
        EncryptedSharedPreferences.create(
            ARCHIVO,
            llave,
            contexto,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    } catch (e: Exception) {
        // Algunos equipos tienen el almacén de llaves roto. Mejor guardarla sin cifrar que no poder entrar.
        Registro.anotar("No se pudo cifrar la cuenta en este teléfono (${e.javaClass.simpleName}); se guarda sin cifrar.")
        contexto.getSharedPreferences(ARCHIVO + "_simple", Context.MODE_PRIVATE)
    }

    fun leer(contexto: Context): Cuenta {
        val p = prefs(contexto)
        return Cuenta(
            usuario = p.getString("usuario", "") ?: "",
            contrasena = p.getString("contrasena", "") ?: "",
            personaje = p.getString("personaje", "") ?: "",
        )
    }

    fun guardar(contexto: Context, cuenta: Cuenta) {
        prefs(contexto).edit()
            .putString("usuario", cuenta.usuario)
            .putString("contrasena", cuenta.contrasena)
            .putString("personaje", cuenta.personaje)
            .apply()
    }
}
