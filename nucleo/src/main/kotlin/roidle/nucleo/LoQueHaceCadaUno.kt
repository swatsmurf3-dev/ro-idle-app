package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * Lo que hace solo cada personaje (v1.281). Angel: «Aunque la principal esté en la app, necesito poder seleccionar entre cada uno que haga
 * automáticamente». Cada interruptor de Ajustes › Lo que hace solo sigue siendo de todos (apagado ahí, nadie lo hace); en la ficha de cada
 * uno se apaga solo para él. Antes era todo o nada: con el pase encendido, lo pedían todos; con «Hacer las misiones solas», todos tomaban
 * las suyas, y así cada interruptor.
 *
 * Lo que se guarda es lo que apagaste a cada uno, por su nombre en el juego (sin mayúsculas ni espacios de más); lo que no está, lo hace.
 */
object LoQueHaceCadaUno {
    /** Un interruptor que se elige por personaje: su clave (la de Ajustes) y su nombre. */
    data class Parte(val clave: String, val texto: String)

    /**
     * Los que se eligen por personaje, en el orden de Ajustes › Lo que hace solo. La Torre sin Fin no: sube con los 4 o no sube.
     */
    val PARTES: List<Parte> = listOf(
        Parte("equipo", "Comprar y refinar equipo"),
        Parte("farmeo", "Farmear el equipo"),
        Parte("pase", "Misiones del Pase de Batalla"),
        Parte("cartas", "Farmear cartas: build y álbum"),
        Parte("misiones", "Hacer las misiones solas"),
        Parte("pracas", "Usar las plazas de EXP y Zeny"),
        Parte("monedas", "Usar las Monedas de MVP"),
        Parte("armazem", "Guardar en el almacén de la Kafra"),
        Parte("culinaria", "Comer y cocinar (la Cocina del juego)"),
        Parte("velocidad", "Pociones de velocidad de ataque"),
        Parte("montura", "Subirse al Peco Peco"),
        Parte("album", "Registrar cartas del álbum"),
        Parte("codex", "Gastar puntos del Codex"),
    )

    private val CLAVES = PARTES.map { it.clave }.toSet()

    /** El nombre del interruptor [clave], como en Ajustes. */
    fun texto(clave: String): String = PARTES.firstOrNull { it.clave == clave }?.texto ?: clave

    /** Si [clave] se elige por personaje. */
    fun esDeCadaUno(clave: String): Boolean = clave in CLAVES

    /** El nombre con que se guarda: el del juego, sin mayúsculas ni espacios de más. */
    fun clave(nombre: String): String = nombre.trim().lowercase()

    /** Si lo hace: el interruptor de Ajustes ([general]) encendido y él no lo tiene apagado ([apagadas], las suyas). */
    fun hace(general: Boolean, apagadas: Set<String>, parte: String): Boolean = general && parte !in apagadas

    /** Lo que apagaste a cada uno (nombre → claves), de lo guardado; lo que no se entiende, nada. */
    fun leer(texto: String?): Map<String, Set<String>> {
        if (texto.isNullOrBlank()) return emptyMap()
        return try {
            val o = JSONObject(texto)
            val r = LinkedHashMap<String, Set<String>>()
            for (k in o.keys()) {
                val l = o.optJSONArray(k) ?: continue
                val s = (0 until l.length()).map { l.optString(it) }.filter { it in CLAVES }.toSet()
                if (s.isNotEmpty() && clave(k).isNotEmpty()) r[clave(k)] = s
            }
            r
        } catch (e: Exception) { emptyMap() }
    }

    /** Para guardar ([leer] lo vuelve a leer). */
    fun escribir(m: Map<String, Set<String>>): String {
        val o = JSONObject()
        for ((k, s) in m) if (s.isNotEmpty()) o.put(k, JSONArray(s.sorted()))
        return o.toString()
    }

    /** [m] con [parte] de [nombre] encendida ([hacer]) o apagada. Un nombre vacío o una parte que no se elige por personaje, no cambia. */
    fun cambiar(m: Map<String, Set<String>>, nombre: String, parte: String, hacer: Boolean): Map<String, Set<String>> {
        val k = clave(nombre)
        if (k.isEmpty() || parte !in CLAVES) return m
        val suyas = m[k].orEmpty().let { if (hacer) it - parte else it + parte }
        return LinkedHashMap(m).apply { if (suyas.isEmpty()) remove(k) else put(k, suyas) }
    }

    /** A quiénes ([nombres], como se ven) les apagaste [parte], para decirlo debajo del interruptor de Ajustes. */
    fun sinEsto(m: Map<String, Set<String>>, parte: String, nombres: Collection<String>): List<String> =
        nombres.filter { it.isNotBlank() && parte in m[clave(it)].orEmpty() }.distinct()
}
