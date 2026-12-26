package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * Los personajes de tus cuentas como los mostró el juego la última vez que entró cada una (v1.377): su nombre, su clase y su nivel. Angel, 26-dic:
 * «que al guardar los grupos o cuentas etc aparezcan mejor por qué personaje es su nivel y clase, se me hace más sencillo». Antes solo se sabía con
 * la cuenta conectada: guardada en la app o en un perfil, era su nombre a secas, su usuario o «Cuenta 3».
 *
 * Al entrar, el juego manda todos los personajes de la cuenta ([Evento.Personajes]); después se siguen la clase y el nivel del que juega. Se guarda
 * cifrado con las cuentas (lleva sus usuarios; nunca la contraseña). No cambia por dentro: cada función devuelve otro, o el mismo si no hay nada nuevo.
 */
data class PersonajesVistos(private val porUsuario: Map<String, List<Visto>> = emptyMap()) {
    /** Un personaje: su espacio en la cuenta (desde 0), su nombre, su clase (el número del juego) y su nivel de base. */
    data class Visto(val ranura: Int, val nombre: String, val clase: Int, val nivel: Int)

    val vacio: Boolean get() = porUsuario.isEmpty()

    /** El personaje con el que entra [usuario] si la cuenta está guardada con [campo] en «Personaje» ([elPedido]). Null si el juego todavía no lo mostró. */
    fun de(usuario: String, campo: String): Visto? = porUsuario[clave(usuario)]?.let { l -> elPedido(l, campo, { it.ranura }, { it.nombre }) }

    /** Con los personajes que mandó el juego al entrar. [entera]: son todos; si no (le falta una página), los que ya se sabían quedan. */
    fun conLista(usuario: String, lista: List<Personaje>, entera: Boolean): PersonajesVistos {
        val nuevos = lista.map { Visto(it.ranura, it.nombre.trim(), it.clase, it.nivelBase) }.filter { it.nombre.isNotEmpty() }
        if (nuevos.isEmpty()) return this
        val quedan = if (entera) emptyList() else suyos(usuario).filter { v -> nuevos.none { it.ranura == v.ranura || it.nombre.equals(v.nombre, ignoreCase = true) } }
        return con(usuario, quedan + nuevos)
    }

    /**
     * Con la ficha del que juega: cambia su clase (cambió de clase o renació). Su nivel no: la ficha trae el de cuando entró, no el de ahora
     * ([conNivel]). Si no se sabía nada de él, entra con lo que dice la ficha.
     */
    fun conFicha(usuario: String, p: Personaje): PersonajesVistos {
        if (suyos(usuario).none { it.nombre.equals(p.nombre.trim(), ignoreCase = true) }) return conLista(usuario, listOf(p), entera = false)
        return cambiando(usuario, p.nombre) { it.copy(clase = p.clase) }
    }

    /** [nombre] llegó al nivel [nivel] (o volvió al 1, al renacer). */
    fun conNivel(usuario: String, nombre: String, nivel: Int): PersonajesVistos =
        if (nivel <= 0) this else cambiando(usuario, nombre) { it.copy(nivel = nivel) }

    /** Uno recién creado con la app: Principiante, nivel 1 (si ya se sabía de él, queda como estaba). */
    fun conCreado(usuario: String, nombre: String, ranura: Int): PersonajesVistos = if (suyos(usuario).any { it.nombre.equals(nombre.trim(), ignoreCase = true) }) this
        else conLista(usuario, listOf(Personaje(0L, ranura.coerceAtLeast(0), nombre, 0, 1, 1, 0, "", 1, 1, 1, 1, 1, 1)), entera = false)

    /** Solo los de [usuarios]: lo de una cuenta que ya no está guardada se olvida. */
    fun solo(usuarios: Collection<String>): PersonajesVistos {
        val quedan = usuarios.map { clave(it) }.toSet()
        return if (porUsuario.keys.all { it in quedan }) this else PersonajesVistos(porUsuario.filterKeys { it in quedan })
    }

    private fun suyos(usuario: String): List<Visto> = porUsuario[clave(usuario)].orEmpty()

    private fun cambiando(usuario: String, nombre: String, cambio: (Visto) -> Visto): PersonajesVistos =
        con(usuario, suyos(usuario).map { if (it.nombre.equals(nombre.trim(), ignoreCase = true)) cambio(it) else it })

    private fun con(usuario: String, lista: List<Visto>): PersonajesVistos {
        val k = clave(usuario)
        val l = lista.sortedBy { it.ranura }
        return if (k.isEmpty() || l == suyos(usuario)) this else PersonajesVistos(porUsuario + (k to l))
    }

    fun aTexto(): String = JSONObject().apply {
        porUsuario.forEach { (u, l) -> put(u, JSONArray().apply { l.forEach { put(JSONObject().put("r", it.ranura).put("n", it.nombre).put("c", it.clase).put("b", it.nivel)) } }) }
    }.toString()

    companion object {
        /** Lo de [aTexto]; lo que no se entiende se salta (nunca falla). */
        fun leer(t: String?): PersonajesVistos {
            val o = if (t.isNullOrBlank()) return PersonajesVistos() else try { JSONObject(t) } catch (e: Exception) { return PersonajesVistos() }
            val m = LinkedHashMap<String, List<Visto>>()
            for (u in o.keys()) {
                val a = o.optJSONArray(u) ?: continue
                val l = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.filter { it.optString("n").isNotBlank() }
                    .map { Visto(it.optInt("r"), it.optString("n"), it.optInt("c"), it.optInt("b")) }
                if (l.isNotEmpty()) m[clave(u)] = l
            }
            return PersonajesVistos(m)
        }

        /** El juego no distingue mayúsculas en el usuario. */
        private fun clave(usuario: String) = usuario.trim().lowercase()

        /** El que pide el campo «Personaje» de una cuenta: vacío, el primero; un número, el de ese espacio (desde 0); si no, el de ese nombre. */
        fun <T> elPedido(lista: List<T>, campo: String, ranura: (T) -> Int, nombre: (T) -> String): T? {
            val pedido = campo.trim()
            val numero = pedido.toIntOrNull()
            return when {
                pedido.isEmpty() -> lista.minByOrNull(ranura)
                numero != null -> lista.firstOrNull { ranura(it) == numero }
                else -> lista.firstOrNull { nombre(it).equals(pedido, ignoreCase = true) }
            }
        }
    }
}

/**
 * Quién es una cuenta guardada, para mostrarla por su personaje (v1.377). [nombre]: el del juego; si todavía no se sabe, el escrito en la cuenta y, sin
 * ninguno, su usuario ([porUsuario]). [clase], [claseNombre] y [nivel]: los de la última vez que entró ([PersonajesVistos]); vacíos si todavía no entró.
 */
data class QuienEs(val nombre: String, val clase: Int? = null, val claseNombre: String = "", val nivel: Int? = null, val porUsuario: Boolean = false) {
    /** «Caballero · Nv 58»; vacío si todavía no se sabe. */
    val detalle: String get() = listOfNotNull(claseNombre.ifBlank { null }, nivel?.let { "Nv $it" }).joinToString(" · ")

    /** En su renglón: «Arkan · Caballero · Nv 58». */
    val renglon: String get() = listOf(nombre, detalle).filter { it.isNotBlank() }.joinToString(" · ")

    /** En una frase: «Arkan (Caballero Nv 58)». */
    val enFrase: String get() = nombre + if (detalle.isBlank()) "" else " (" + listOfNotNull(claseNombre.ifBlank { null }, nivel?.let { "Nv $it" }).joinToString(" ") + ")"

    companion object {
        /** [cuenta] con lo que se sabe de sus personajes; [claseNombre]: el nombre de cada clase, como lo dice el juego. */
        fun de(cuenta: Cuenta, vistos: PersonajesVistos, claseNombre: (Int) -> String?): QuienEs {
            vistos.de(cuenta.usuario, cuenta.personaje)?.let { v -> return QuienEs(v.nombre, v.clase, claseNombre(v.clase).orEmpty(), v.nivel.takeIf { it > 0 }) }
            val escrito = cuenta.personaje.trim().takeIf { it.isNotEmpty() && it.toIntOrNull() == null }
            return QuienEs(escrito ?: cuenta.usuario.trim(), porUsuario = escrito == null)
        }
    }
}
