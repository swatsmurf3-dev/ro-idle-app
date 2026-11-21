package roidle.app

import android.content.Context

/** Lo que la app recuerda entre sesiones (no secreto): la build elegida. */
object Preferencias {
    private const val ARCHIVO = "preferencias"

    fun build(c: Context): String? = c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).getString("build", null)

    fun guardarBuild(c: Context, id: String?) {
        c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).edit().apply { if (id == null) remove("build") else putString("build", id) }.apply()
    }
}
