package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * Los perfiles de equipo (v1.186): las cuentas de un equipo (con su contraseña, su personaje y «solo apoyo») y sus grupos (desde la v1.292,
 * dónde juega cada cuenta y el nombre, el líder y las reglas de cada grupo), con un nombre, para cambiar de equipo sin volver a escribir cada
 * cuenta. La app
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
     * Las cuentas de un equipo que van juntas (v1.377): [titulo], el nombre de su grupo («Solas» o «No se conectan» las que no van en uno), y
     * [lugares], los suyos, con la que lo lleva primero. [lider]: el lugar de esa; null si no es un grupo armado.
     */
    data class Seccion(val titulo: String, val lugares: List<Int>, val lider: Int? = null)

    /**
     * Un equipo guardado. [principal] es la cuenta del lugar 1 y [acompanantes] las de los lugares 2 a 6 (los nombres son los de antes de la
     * v1.292: desde entonces las cuentas son iguales). [soloApoyo] y [porSuCuenta] (v1.269: con el grupo, el que juega por su cuenta) van por
     * esos lugares 2 a 6 (el índice 0 es el lugar 2); una cuenta vacía es un lugar libre. [reparto] (v1.292): dónde juega cada cuenta y cada
     * grupo ([TusGrupos]); los perfiles de antes no lo traen y se arma con [grupo] y [porSuCuenta] ([repartoOAntes]).
     */
    data class Perfil(val nombre: String, val principal: Cuenta, val acompanantes: List<Cuenta>, val soloApoyo: List<Boolean>, val grupo: Grupo?,
                      val porSuCuenta: List<Boolean> = emptyList(), val reparto: TusGrupos.Reparto? = null) {
        /** Las acompañantes con usuario y contraseña (las que se conectan). */
        val conCuenta: List<Cuenta> get() = acompanantes.filter { it.usuario.isNotBlank() && it.contrasena.isNotBlank() }

        /** Las 6 cuentas por lugar (del 0 al 5). */
        val cuentas: List<Cuenta> get() = listOf(principal) + (0 until TusGrupos.CUENTAS - 1).map { acompanantes.getOrNull(it) ?: VACIA }

        /** Los lugares con usuario y contraseña. */
        val lugares: List<Int> get() = cuentas.withIndex().filter { it.value.usuario.isNotBlank() && it.value.contrasena.isNotBlank() }.map { it.index }

        /** Dónde juega cada cuenta: lo guardado o, en un perfil de antes de la v1.292, lo que salía de su grupo. */
        fun repartoOAntes(): TusGrupos.Reparto = reparto ?: grupo.let { g ->
            TusGrupos.desdeAntes(g?.activo ?: true, g?.independientes ?: false, g?.lider.orEmpty(), cuentas.map { it.personaje },
                listOf(false) + (0 until TusGrupos.CUENTAS - 1).map { porSuCuenta.getOrNull(it) == true }, g?.nombre.orEmpty(), g?.expRepartida ?: true,
                g?.botinComun ?: true)
        }

        /** Sus cuentas por dónde juegan (v1.377), en el orden de Cuentas y grupos: cada grupo con la que lo lleva primero, las solas y las apagadas. */
        fun secciones(): List<Seccion> {
            val r = repartoOAntes(); val l = lugares
            val grupos = (1..TusGrupos.GRUPOS).mapNotNull { n ->
                val lider = r.lider(n, l) ?: return@mapNotNull null
                Seccion(TusGrupos.nombre(r, n), listOf(lider) + r.miembros(n, l).filter { it != lider }, lider.takeIf { r.armado(n, l) })
            }
            fun sueltas(donde: Int, una: String, varias: String) =
                l.filter { r.lugar(it) == donde }.takeIf { it.isNotEmpty() }?.let { Seccion(if (it.size == 1) una else varias, it) }
            return grupos + listOfNotNull(sueltas(TusGrupos.SOLA, "Sola", "Solas"), sueltas(TusGrupos.APAGADA, "No se conecta", "No se conectan"))
        }

        /** Las secciones para mostrarlas: si hay una sola y no es un grupo con su nombre, sin título («1 grupo de 4» ya lo dice: [reparte]). */
        fun conTitulo(): List<Seccion> = secciones().let { l -> if (l.size == 1 && l[0].titulo in SIN_NOMBRE) listOf(l[0].copy(titulo = "")) else l }

        /** Cuántas van juntas, solas o apagadas: «1 grupo de 3 · 1 sola». */
        fun reparte(): String = if (lugares.isEmpty()) "Sin cuentas" else TusGrupos.resumen(repartoOAntes(), lugares)

        /** Cada cuenta en su renglón, por su grupo (v1.377): «Ana · Caballero · Nv 58 · lleva el grupo». Nunca lleva la contraseña. */
        fun renglones(quien: (Cuenta) -> QuienEs = SIN_VER): String = conTitulo().joinToString("\n") { s ->
            (if (s.titulo.isEmpty()) "" else s.titulo + "\n") + s.lugares.joinToString("\n") { l -> "•  " + quien(cuentas[l]).renglon + if (l == s.lider) " · lleva el grupo" else "" }
        }
    }

    /** Los títulos que no dicen nada si van solos. */
    private val SIN_NOMBRE = (1..TusGrupos.GRUPOS).map { "Grupo $it" }.toSet() + setOf("Sola", "Solas", "No se conecta", "No se conectan")

    /** Sin nada visto en el juego: el nombre escrito en la cuenta o su usuario. */
    private val SIN_VER: (Cuenta) -> QuienEs = { c -> QuienEs.de(c, PersonajesVistos()) { null } }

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
        if (a.principal != b.principal) return false
        // Desde la v1.292, dónde juega cada cuenta y los grupos (sin mirar los lugares libres); antes, el grupo de antes. Si un grupo está
        // en la lista de Cuentas y grupos sin cuentas (v1.301, `creado`) no cambia el equipo.
        if (a.reparto != null || b.reparto != null) {
            val ra = a.repartoOAntes(); val rb = b.repartoOAntes()
            val l = (a.lugares + b.lugares).toSet()
            fun grupos(r: TusGrupos.Reparto) = r.todos().map { it.copy(creado = false) }
            if (l.any { ra.lugar(it) != rb.lugar(it) } || grupos(ra) != grupos(rb)) return false
            if (a.grupo?.diferenciaEntrada != b.grupo?.diferenciaEntrada) return false
        } else if (a.grupo != b.grupo) return false
        val n = maxOf(a.acompanantes.size, b.acompanantes.size)
        for (i in 0 until n) {
            val ca = a.acompanantes.getOrNull(i) ?: VACIA
            val cb = b.acompanantes.getOrNull(i) ?: VACIA
            if (ca != cb) return false
            if (ca.usuario.isNotBlank() && (a.soloApoyo.getOrNull(i) == true) != (b.soloApoyo.getOrNull(i) == true)) return false
            if (a.reparto == null && b.reparto == null && ca.usuario.isNotBlank() && (a.porSuCuenta.getOrNull(i) == true) != (b.porSuCuenta.getOrNull(i) == true)) return false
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
                p.reparto?.let { put("r", TusGrupos.aJson(it)) }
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
            out += Perfil(nombre, cuenta(o.optJSONObject("p")), cuentas, apoyo, g, suya, TusGrupos.deJson(o.optJSONObject("r")))
            if (out.size >= MAX_PERFILES) break
        }
        return out
    }
}
