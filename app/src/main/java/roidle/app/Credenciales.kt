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

    /** Prefijo de cada cuenta acompañante: la primera conserva el de antes («a_»). */
    private fun pre(ranura: Int) = if (ranura == 0) "a_" else "a${ranura}_"

    /** Una cuenta acompañante del grupo (ranura 0…4), con las mismas reglas que la principal. */
    fun leerAcompanante(contexto: Context, ranura: Int = 0): Cuenta {
        val p = prefs(contexto); val x = pre(ranura)
        return Cuenta(p.getString(x + "usuario", "") ?: "", p.getString(x + "contrasena", "") ?: "", p.getString(x + "personaje", "") ?: "")
    }

    fun guardarAcompanante(contexto: Context, ranura: Int, cuenta: Cuenta) {
        val x = pre(ranura)
        val p = prefs(contexto)
        val cambio = cuenta.usuario != p.getString(x + "usuario", "") || cuenta.personaje != p.getString(x + "personaje", "")
        p.edit().apply { if (cambio) remove(x + "soloApoyo") }.putString(x + "usuario", cuenta.usuario).putString(x + "contrasena", cuenta.contrasena).putString(x + "personaje", cuenta.personaje).apply()
    }

    fun soloApoyo(contexto: Context, ranura: Int) = prefs(contexto).getBoolean(pre(ranura) + "soloApoyo", false)

    fun guardarSoloApoyo(contexto: Context, ranura: Int, valor: Boolean) {
        prefs(contexto).edit().putBoolean(pre(ranura) + "soloApoyo", valor).apply()
    }

    /** Las ranuras con usuario y contraseña guardados. */
    fun acompanantes(contexto: Context): List<Pair<Int, Cuenta>> =
        (0 until Acompanantes.MAX).map { it to leerAcompanante(contexto, it) }.filter { it.second.usuario.isNotBlank() && it.second.contrasena.isNotBlank() }
}
