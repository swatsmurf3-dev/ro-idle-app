package roidle.caza

import java.io.File

/**
 * Lo que la app guarda con un nombre (v1.307, fase 11.1 del plan): en el celular son las SharedPreferences de Android
 * (`AlmacenesAndroid`, en la app) y en el servidor, un archivo por nombre ([AlmacenesEnArchivos]).
 *
 * Los métodos se llaman como los de Android y hacen lo mismo, para que lo que guarda no cambie al dejar de usar Android: leer con un
 * valor por omisión, y escribir con [edit] y después [Editor.apply] o [Editor.commit].
 */
interface Guardado {
    fun getString(clave: String, siNoHay: String?): String?
    fun getInt(clave: String, siNoHay: Int): Int
    fun getLong(clave: String, siNoHay: Long): Long
    fun getFloat(clave: String, siNoHay: Float): Float
    fun getBoolean(clave: String, siNoHay: Boolean): Boolean
    fun contains(clave: String): Boolean

    /** Todo lo guardado, clave por clave. */
    val all: Map<String, *>

    fun edit(): Editor

    /**
     * Los cambios se juntan y se guardan todos de una vez. Como en Android: [clear] borra lo que ya estaba guardado, pero no lo que se pone
     * en el mismo editor (ni antes ni después de llamarlo); un put de null es como [remove], y el último cambio de una clave es el que queda.
     */
    interface Editor {
        fun putString(clave: String, valor: String?): Editor
        fun putInt(clave: String, valor: Int): Editor
        fun putLong(clave: String, valor: Long): Editor
        fun putFloat(clave: String, valor: Float): Editor
        fun putBoolean(clave: String, valor: Boolean): Editor
        fun remove(clave: String): Editor
        fun clear(): Editor

        /** Guarda (en el celular, sin esperar a que llegue al disco). */
        fun apply()

        /** Guarda ya y dice si se pudo. */
        fun commit(): Boolean
    }
}

/** Dónde guarda la app: lo que va con nombre ([guardado]), tus cuentas ([secreto]) y los archivos sueltos ([carpeta]). */
interface Almacenes {
    /** Lo guardado con [nombre]: lo que se escribe en uno se lee en todos los de ese nombre. */
    fun guardado(nombre: String): Guardado

    /** La carpeta de los archivos de la app (en el celular, la de la app; en el servidor, la que se le diga). */
    val carpeta: File

    /**
     * Tus cuentas del juego (usuario, contraseña y personaje) y lo demás que no se muestra, aparte de lo otro (v1.308): en el celular,
     * cifradas por Android; en el servidor, en un archivo que solo lee su usuario.
     */
    fun secreto(): Guardado

    /**
     * Si [secreto] va cifrado. En el celular, no cuando el almacén de llaves del teléfono falla (Ajustes › Seguridad lo dice); en el
     * servidor, nunca: lo cuida el permiso del archivo.
     */
    val cifrado: Boolean
}
