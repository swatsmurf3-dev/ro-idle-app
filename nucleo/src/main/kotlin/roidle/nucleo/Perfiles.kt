package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * Los perfiles de equipo (v1.186): las cuentas de un equipo (la principal y las acompañantes, con su contraseña, su personaje y «solo
 * apoyo») y su grupo (líder, otros personajes, reparto), con un nombre, para cambiar de equipo sin volver a escribir cada cuenta. La app
 * los guarda cifrados en el teléfono, junto con las cuentas; aquí solo se arman, se comparan y se pasan a texto.
 */
object Perfiles {
    /** Cuántos perfiles se guardan como mucho. */
    const val MAX_PERFILES = 20
    /** Largo máximo del nombre de un perfil. */
    const val MAX_NOMBRE = 30

    /**
     * El grupo de un equipo, como lo guarda la app (Preferencias.Grupo). [independientes] (v1.269): con el grupo apagado, los acompañantes igual
     * se conectan y cada uno juega por su cuenta ([ModoDeJuego.CADA_UNO]). [nombre] (v1.282): el nombre del grupo que elegiste (vacío = el del
     * líder; [NombreDelGrupo]).
     */
    data class Grupo(val activo: Boolean, val lider: String, val otros: String, val expRepartida: Boolean, val botinComun: Boolean,
                     val diferenciaEntrada: Int?, val independientes: Boolean = false, val nombre: String = "")

    /**
     * Un equipo guardado. [acompanantes], [soloApoyo] y [porSuCuenta] (v1.269: con el grupo, el que juega por su cuenta) van por ranura (la 1
     * es el índice 0); una ranura vacía es una cuenta en blanco.
     */
    data class Perfil(val nombre: String, val principal: Cuenta, val acompanantes: List<Cuenta>, val soloApoyo: List<Boolean>, val grupo: Grupo?,
                      val porSuCuenta: List<Boolean> = emptyList()) {
        /** Las acompañantes con usuario y contraseña (las que se conectan). */
        val conCuenta: List<Cuenta> get() = acompanantes.filter { it.usuario.isNotBlank() && it.contrasena.isNotBlank() }

        /** «Principal: Ana (usuario ana123) · 2 acompañantes: Beto, Cuenta 3». Nunca lleva la contraseña. */
        fun resumen(): String {
            fun quien(c: Cuenta, siNo: String) = c.personaje.trim().ifBlank { siNo }
            val p = if (principal.usuario.isBlank()) "Principal: sin cuenta" else "Principal: ${quien(principal, "el primer personaje")} (usuario ${principal.usuario})"
            val a = acompanantes.withIndex().filter { it.value.usuario.isNotBlank() && it.value.contrasena.isNotBlank() }
            return p + if (a.isEmpty()) " · sin acompañantes"
                else " · ${a.size} acompañante${if (a.size == 1) "" else "s"}: " + a.joinToString(", ") { quien(it.value, "Cuenta ${it.index + 1}") }
        }
    }

    /** El nombre limpio (sin espacios de más, hasta [MAX_NOMBRE] letras); null si queda vacío. */
    fun nombreValido(n: String): String? = n.trim().replace(Regex("\\s+"), " ").take(MAX_NOMBRE).trim().ifBlank { null }

    /** ¿Es el mismo nombre? (sin importar mayúsculas ni espacios de los lados). */
    fun mismo(a: String, b: String): Boolean = a.trim().equals(b.trim(), ignoreCase = true)

    /**
     * La lista con [p] guardado: reemplaza al de su mismo nombre (en su lugar) o lo agrega al final. Null si es nuevo y ya hay
     * [MAX_PERFILES].
     */
    fun conGuardado(lista: List<Perfil>, p: Perfil): List<Perfil>? {
        val i = lista.indexOfFirst { mismo(it.nombre, p.nombre) }
        if (i >= 0) return lista.toMutableList().also { it[i] = p }
        if (lista.size >= MAX_PERFILES) return null
        return lista + p
    }

    /** La lista sin el perfil [nombre]. */
    fun sin(lista: List<Perfil>, nombre: String): List<Perfil> = lista.filterNot { mismo(it.nombre, nombre) }

    /**
     * ¿Es el mismo equipo? (sin mirar el nombre): las mismas cuentas en las mismas ranuras, el mismo «solo apoyo» en las que tienen cuenta
     * y el mismo grupo. Para marcar el perfil cargado y avisar si el equipo de ahora no está guardado.
     */
    fun igual(a: Perfil, b: Perfil): Boolean {
        if (a.principal != b.principal || a.grupo != b.grupo) return false
        val n = maxOf(a.acompanantes.size, b.acompanantes.size)
        for (i in 0 until n) {
            val ca = a.acompanantes.getOrNull(i) ?: VACIA
            val cb = b.acompanantes.getOrNull(i) ?: VACIA
            if (ca != cb) return false
            if (ca.usuario.isNotBlank() && (a.soloApoyo.getOrNull(i) == true) != (b.soloApoyo.getOrNull(i) == true)) return false
            if (ca.usuario.isNotBlank() && (a.porSuCuenta.getOrNull(i) == true) != (b.porSuCuenta.getOrNull(i) == true)) return false
        }
        return true
    }

    private val VACIA = Cuenta("", "", "")

    private fun cuenta(c: Cuenta) = JSONObject().put("u", c.usuario).put("c", c.contrasena).put("pj", c.personaje)
    private fun cuenta(o: JSONObject?) = Cuenta(o?.optString("u").orEmpty(), o?.optString("c").orEmpty(), o?.optString("pj").orEmpty())

    /** Los perfiles en texto (JSON), para guardarlos cifrados. */
    fun aTexto(lista: List<Perfil>): String = JSONArray().apply {
        for (p in lista) put(JSONObject().put("n", p.nombre).put("p", cuenta(p.principal))
            .put("a", JSONArray().apply { p.acompanantes.forEachIndexed { i, c -> put(cuenta(c).put("apoyo", p.soloApoyo.getOrNull(i) == true)
                .apply { if (p.porSuCuenta.getOrNull(i) == true) put("suya", true) }) } })
            .apply {
                p.grupo?.let { g ->
                    put("g", JSONObject().put("activo", g.activo).put("lider", g.lider).put("otros", g.otros).put("exp", g.expRepartida)
                        .put("botin", g.botinComun).put("dif", g.diferenciaEntrada ?: 0).apply { if (g.independientes) put("cada", true) }
                        .apply { if (g.nombre.isNotBlank()) put("nombre", g.nombre) })
                }
            })
    }.toString()

    /** Los perfiles guardados ([t]: lo de [aTexto]); lo que no se entiende se salta (nunca falla). */
    fun leer(t: String?): List<Perfil> {
        if (t.isNullOrBlank()) return emptyList()
        val a = try { JSONArray(t) } catch (e: Exception) { return emptyList() }
        val out = ArrayList<Perfil>()
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            val nombre = nombreValido(o.optString("n")) ?: continue
            if (out.any { mismo(it.nombre, nombre) }) continue
            val acs = o.optJSONArray("a") ?: JSONArray()
            val cuentas = (0 until acs.length()).map { cuenta(acs.optJSONObject(it)) }
            val apoyo = (0 until acs.length()).map { acs.optJSONObject(it)?.optBoolean("apoyo", false) == true }
            // Los guardados antes de la v1.269 no lo traen: con el grupo, como siempre. Sin ninguno marcado, vacía (como se arma un perfil).
            val suya = (0 until acs.length()).map { acs.optJSONObject(it)?.optBoolean("suya", false) == true }.takeIf { l -> l.any { it } } ?: emptyList()
            val g = o.optJSONObject("g")?.let { x ->
                Grupo(x.optBoolean("activo", false), x.optString("lider"), x.optString("otros"), x.optBoolean("exp", true), x.optBoolean("botin", true),
                    x.optInt("dif", 0).takeIf { it > 0 }, x.optBoolean("cada", false), NombreDelGrupo.limpio(x.optString("nombre")))
            }
            out += Perfil(nombre, cuenta(o.optJSONObject("p")), cuentas, apoyo, g, suya)
            if (out.size >= MAX_PERFILES) break
        }
        return out
    }
}
