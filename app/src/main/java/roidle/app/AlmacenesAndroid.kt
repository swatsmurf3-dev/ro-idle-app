package roidle.app

import android.content.Context
import android.content.SharedPreferences
import roidle.caza.Almacenes
import roidle.caza.Guardado
import java.io.File

/**
 * Lo guardado de la app en el celular (v1.307, fase 11.1 del plan): las SharedPreferences y la carpeta de Android, detrás de
 * [Almacenes] y [Guardado] (la caza no usa Android; el servidor guarda en archivos). Se guarda lo mismo y en el mismo lugar que antes.
 * Tus cuentas (v1.308), en las preferencias cifradas de siempre ([CuentasCifradas]).
 */
class AlmacenesAndroid(contexto: Context) : Almacenes {
    // El de la app: uno de una pantalla no queda guardado en lo que dura más que ella.
    private val contexto: Context = contexto.applicationContext ?: contexto

    override fun guardado(nombre: String): Guardado = GuardadoAndroid(contexto.getSharedPreferences(nombre, Context.MODE_PRIVATE))
    override val carpeta: File get() = contexto.filesDir
    override fun secreto(): Guardado = GuardadoAndroid(CuentasCifradas.prefs(contexto))
    override val cifrado: Boolean get() = CuentasCifradas.cifradas(contexto)
}

/** Lo guardado de Android ([Context.getSharedPreferences]) para lo que no usa Android. */
val Context.almacenes: Almacenes get() = AlmacenesAndroid(this)

/** La cuenta del lugar 0 con el Context, como antes de la v1.308 ([PersonajePrincipal] guarda con [Almacenes]). */
fun PersonajePrincipal(c: Context): PersonajePrincipal = PersonajePrincipal(c.almacenes)

/** Unas [SharedPreferences] como [Guardado]: cada método llama al de Android. */
class GuardadoAndroid(private val p: SharedPreferences) : Guardado {
    override fun getString(clave: String, siNoHay: String?): String? = p.getString(clave, siNoHay)
    override fun getInt(clave: String, siNoHay: Int): Int = p.getInt(clave, siNoHay)
    override fun getLong(clave: String, siNoHay: Long): Long = p.getLong(clave, siNoHay)
    override fun getFloat(clave: String, siNoHay: Float): Float = p.getFloat(clave, siNoHay)
    override fun getBoolean(clave: String, siNoHay: Boolean): Boolean = p.getBoolean(clave, siNoHay)
    override fun contains(clave: String): Boolean = p.contains(clave)
    override val all: Map<String, *> get() = p.all
    override fun edit(): Guardado.Editor = EditorAndroid(p.edit())

    private class EditorAndroid(private val e: SharedPreferences.Editor) : Guardado.Editor {
        override fun putString(clave: String, valor: String?): Guardado.Editor { e.putString(clave, valor); return this }
        override fun putInt(clave: String, valor: Int): Guardado.Editor { e.putInt(clave, valor); return this }
        override fun putLong(clave: String, valor: Long): Guardado.Editor { e.putLong(clave, valor); return this }
        override fun putFloat(clave: String, valor: Float): Guardado.Editor { e.putFloat(clave, valor); return this }
        override fun putBoolean(clave: String, valor: Boolean): Guardado.Editor { e.putBoolean(clave, valor); return this }
        override fun remove(clave: String): Guardado.Editor { e.remove(clave); return this }
        override fun clear(): Guardado.Editor { e.clear(); return this }
        override fun apply() = e.apply()
        override fun commit(): Boolean = e.commit()
    }
}
