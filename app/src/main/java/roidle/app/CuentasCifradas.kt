package roidle.app

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys

/**
 * Tus cuentas, cifradas por Android: lo que [Credenciales] guarda en el celular ([AlmacenesAndroid.secreto]). Hasta la v1.307 estaba
 * dentro de [Credenciales]; desde la v1.308 esa parte no usa Android, para que el servidor guarde las cuentas con las mismas reglas.
 */
object CuentasCifradas {
    private const val ARCHIVO = "cuenta"

    /**
     * Las preferencias cifradas, abiertas una sola vez por proceso (v1.200). Abrirlas pasa por el almacén de llaves del teléfono y el
     * grupo las abría varias veces seguidas (una por acompañante); además, si el almacén fallaba una vez y la siguiente no, se leía y
     * escribía en archivos distintos.
     */
    @Volatile private var abiertas: SharedPreferences? = null
    /**
     * Las sin cifrar, mientras el almacén de llaves falla, y cuándo falló. v1.211: antes un fallo pasajero quedaba para todo el proceso
     * (días, con el servicio andando): se leían las sin cifrar, vacías, y la app decía que faltaba la cuenta. Ahora se vuelve a probar al
     * minuto.
     */
    @Volatile private var simples: SharedPreferences? = null
    @Volatile private var fallaEn = 0L

    fun prefs(contexto: Context): SharedPreferences = abiertas ?: synchronized(this) {
        abiertas ?: run {
            val ctx = contexto.applicationContext ?: contexto
            simples?.takeIf { System.currentTimeMillis() - fallaEn < 60_000L }
                ?: abrir(ctx)?.also { abiertas = it; simples = null }
                ?: ctx.getSharedPreferences(ARCHIVO + "_simple", Context.MODE_PRIVATE).also { simples = it; fallaEn = System.currentTimeMillis() }
        }
    }

    private fun abrir(contexto: Context): SharedPreferences? = try {
        val llave = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
        EncryptedSharedPreferences.create(
            ARCHIVO,
            llave,
            contexto,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        ).also { pasarLoSinCifrar(contexto, it) }
    } catch (e: Exception) {
        // Algunos equipos tienen el almacén de llaves roto. Mejor guardarla sin cifrar que no poder entrar.
        if (simples == null) Registro.anotar("No se pudo cifrar la cuenta en este teléfono (${e.javaClass.simpleName}); se guarda sin cifrar.")
        null
    }

    /**
     * Lo que se guardó sin cifrar mientras el almacén de llaves fallaba pasa a lo cifrado, si allí no hay cuenta (v1.211: si no, al volver a
     * andar el almacén la cuenta guardada «desaparecía»).
     */
    private fun pasarLoSinCifrar(contexto: Context, cifradas: SharedPreferences) {
        val simple = contexto.getSharedPreferences(ARCHIVO + "_simple", Context.MODE_PRIVATE)
        val todo = simple.all
        if (todo.isEmpty() || !cifradas.getString("usuario", "").isNullOrBlank()) return
        val e = cifradas.edit()
        for ((k, v) in todo) when (v) {
            is String -> e.putString(k, v)
            is Boolean -> e.putBoolean(k, v)
            is Int -> e.putInt(k, v)
            is Long -> e.putLong(k, v)
            is Float -> e.putFloat(k, v)
            is Set<*> -> e.putStringSet(k, v.filterIsInstance<String>().toSet())
        }
        if (e.commit()) simple.edit().clear().apply()
    }

    /** Si van cifradas: false mientras el almacén de llaves del teléfono falla ([Credenciales.cifradas]). */
    fun cifradas(contexto: Context): Boolean { prefs(contexto); return abiertas != null }
}
