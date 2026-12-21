package roidle.caza

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermissions
import java.util.concurrent.ConcurrentHashMap

/**
 * Lo guardado en archivos, para el servidor y las pruebas (v1.307): cada nombre es un archivo JSON en `carpeta/guardado/`, con el tipo de
 * cada valor para leerlo igual que se escribió. Se escribe entero en cada [Guardado.Editor.apply] o [Guardado.Editor.commit], primero en
 * un archivo aparte y después en su lugar: un corte a mitad de camino deja el de antes.
 *
 * Tus cuentas ([secreto], v1.308) van en `carpeta/secreto/cuentas.json`. Como en Android, todo lo de aquí lo lee solo el usuario que
 * corre el programa (las carpetas y los archivos se crean así donde el sistema lo permite).
 */
class AlmacenesEnArchivos(override val carpeta: File) : Almacenes {
    private val guardados = ConcurrentHashMap<String, GuardadoEnArchivo>()
    private val secreto by lazy { GuardadoEnArchivo(File(File(carpeta, "secreto"), "cuentas.json")) }

    override fun guardado(nombre: String): Guardado = guardados.computeIfAbsent(nombre) {
        GuardadoEnArchivo(File(File(carpeta, "guardado"), URLEncoder.encode(nombre, "UTF-8") + ".json"))
    }

    override fun secreto(): Guardado = secreto

    override val cifrado: Boolean get() = false
}

/** Un nombre de [AlmacenesEnArchivos]: lo guardado se lee del archivo la primera vez y queda en memoria. */
class GuardadoEnArchivo(private val archivo: File) : Guardado {
    private var valores: MutableMap<String, Any>? = null

    /** Lo de memoria (la primera vez, del archivo). Un archivo que no se puede leer se aparta como `.roto` y se empieza de cero. */
    private fun valores(): MutableMap<String, Any> = valores ?: leer().also { valores = it }

    private fun leer(): MutableMap<String, Any> {
        val m = LinkedHashMap<String, Any>()
        if (!archivo.exists()) return m
        try {
            val o = JSONObject(archivo.readText(Charsets.UTF_8))
            for (k in o.keys()) {
                val par = o.getJSONArray(k)
                m[k] = when (val tipo = par.getString(0)) {
                    "s" -> par.getString(1)
                    "i" -> par.getInt(1)
                    "l" -> par.getLong(1)
                    "f" -> par.getDouble(1).toFloat()
                    "b" -> par.getBoolean(1)
                    else -> error("tipo desconocido: $tipo")
                }
            }
        } catch (e: Exception) {
            m.clear()
            archivo.renameTo(File(archivo.path + ".roto"))
        }
        return m
    }

    private fun escribir(m: Map<String, Any>): Boolean = try {
        val o = JSONObject()
        for ((k, v) in m) {
            val tipo = when (v) {
                is String -> "s"
                is Int -> "i"
                is Long -> "l"
                is Float -> "f"
                is Boolean -> "b"
                else -> error("no se guarda un ${v.javaClass.simpleName}")
            }
            o.put(k, JSONArray().put(tipo).put(if (v is Float) v.toDouble() else v))
        }
        archivo.parentFile?.let { it.mkdirs(); soloSuyo(it, true) }
        val nuevo = File(archivo.path + ".nuevo")
        nuevo.writeText(o.toString(), Charsets.UTF_8)
        soloSuyo(nuevo, false)
        try {
            Files.move(nuevo.toPath(), archivo.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (e: AtomicMoveNotSupportedException) {
            Files.move(nuevo.toPath(), archivo.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
        true
    } catch (e: Exception) {
        false
    }

    /** Que lo lea y lo escriba solo el usuario que corre el programa (como lo privado de Android), donde el sistema tiene esos permisos. */
    private fun soloSuyo(f: File, carpeta: Boolean) {
        try {
            Files.setPosixFilePermissions(f.toPath(), PosixFilePermissions.fromString(if (carpeta) "rwx------" else "rw-------"))
        } catch (_: UnsupportedOperationException) {
        } catch (_: java.io.IOException) {
        }
    }

    /** El valor de [clave] si es un [T]; si es de otro tipo, el error de Android ([ClassCastException]). */
    private inline fun <reified T> valor(clave: String): T? = synchronized(this) {
        when (val v = valores()[clave]) {
            null -> null
            is T -> v
            else -> throw ClassCastException("«$clave» es ${v.javaClass.simpleName}, no ${T::class.java.simpleName}")
        }
    }

    override fun getString(clave: String, siNoHay: String?): String? = valor<String>(clave) ?: siNoHay
    override fun getInt(clave: String, siNoHay: Int): Int = valor<Int>(clave) ?: siNoHay
    override fun getLong(clave: String, siNoHay: Long): Long = valor<Long>(clave) ?: siNoHay
    override fun getFloat(clave: String, siNoHay: Float): Float = valor<Float>(clave) ?: siNoHay
    override fun getBoolean(clave: String, siNoHay: Boolean): Boolean = valor<Boolean>(clave) ?: siNoHay
    override fun contains(clave: String): Boolean = synchronized(this) { clave in valores() }
    override val all: Map<String, *> get() = synchronized(this) { HashMap(valores()) }

    override fun edit(): Guardado.Editor = Editor()

    /** Lo que se borra en un [Editor] (un put de null también). */
    private object Borrar

    private inner class Editor : Guardado.Editor {
        private val cambios = LinkedHashMap<String, Any>()
        private var limpiar = false

        private fun poner(clave: String, valor: Any?): Guardado.Editor {
            synchronized(this) { cambios[clave] = valor ?: Borrar }
            return this
        }

        override fun putString(clave: String, valor: String?) = poner(clave, valor)
        override fun putInt(clave: String, valor: Int) = poner(clave, valor)
        override fun putLong(clave: String, valor: Long) = poner(clave, valor)
        override fun putFloat(clave: String, valor: Float) = poner(clave, valor)
        override fun putBoolean(clave: String, valor: Boolean) = poner(clave, valor)
        override fun remove(clave: String) = poner(clave, null)

        override fun clear(): Guardado.Editor {
            synchronized(this) { limpiar = true }
            return this
        }

        override fun apply() {
            commit()
        }

        override fun commit(): Boolean {
            val (estos, todo) = synchronized(this) { LinkedHashMap(cambios) to limpiar }
            return synchronized(this@GuardadoEnArchivo) {
                val m = valores()
                if (todo) m.clear()
                for ((k, v) in estos) if (v === Borrar) m.remove(k) else m[k] = v
                escribir(m)
            }
        }
    }
}
