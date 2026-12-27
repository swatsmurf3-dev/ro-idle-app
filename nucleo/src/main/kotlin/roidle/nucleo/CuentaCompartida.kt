package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * Una cuenta como se la cuenta su teléfono al otro (v1.385, [EnlaceDeTelefonos]; Angel: «A sincronizar me refiero a que el piloto se sincronicen»). Con
 * esto el que lleva el grupo decide con las cuentas de los dos teléfonos como si estuvieran en uno: sus números de verdad (para el mapa, los papeles y los
 * buffs) y lo que cada una quiere que el grupo cace: sus misiones, su Pase de Batalla, sus cartas y sus piezas.
 *
 * Cada una conecta, compra, acepta y entrega lo suyo desde su teléfono: de aquí no salen usuarios, contraseñas ni nada con que entrar a una cuenta.
 */
class CuentaCompartida(
    val nombre: String,
    val numeros: Numeros,
    val habilidades: List<SkillDelBot> = emptyList(),
    /** La config de su bot (pociones, lo que ignora, los buffs que da), como texto: no cambia mientras se manda. */
    val config: String = "",
    val mochila: List<EnMochila> = emptyList(),
    val album: List<AlbumDeCartas.Bono> = emptyList(),
    /** Lo de sus misiones que hay que cazar ahora, en su orden. */
    val cazas: List<CazaPedida> = emptyList(),
    /** Lo de su Pase de Batalla; null si en su teléfono no lo hace (o si todavía no llegó). */
    val pase: EstadoDelPase? = null,
    /** Las cartas que busca; null si no las farmea (o si todavía no se sabe). */
    val cartas: CartasPedidas? = null,
    /** Las piezas de su build que faltan por caer; null si no las farmea. */
    val piezas: List<PlanDeFarmeo.Pieza>? = null,
) {
    /** Lo que cambia seguido. [lugar]: el suyo en su teléfono (0, quien va delante allá). */
    data class Numeros(
        val lugar: Int, val clase: Int?, val nivel: Int, val hpMax: Int, val atributos: Atributos,
        val parametros: Map<String, Long> = emptyMap(), val estados: Map<Int, Int> = emptyMap(),
        /** Caza con el grupo: en el mapa, y no en su plaza, en su prueba de clase sola ni aparte por el nivel. */
        val conElGrupo: Boolean = true,
        val soloApoyo: Boolean = false, val build: String? = null,
        /** Su bot ofrece «Farmear por mi cuenta». */
        val farmarPorConta: Boolean = false,
        /** Lo medido en el juego de cada habilidad suya ([MedidorDeCombate.factores]). */
        val medidos: Map<Int, Double> = emptyMap(),
        /** Lo que solo sabe su teléfono: el peso que le queda para pociones y lo que sube su botín ([PlanDeFarmeo.Integrante]). */
        val pesoLibre: Long? = null, val botin: BonosDeBotin = BonosDeBotin(),
        val expGanada: Double = 0.0,
        /** Está en su plaza (o en la Sala de MVP): mientras el grupo caza algo del pase, una carta o piezas, van de a uno. */
        val enSuPlaza: Boolean = false,
        /** Su EXP base por hora, como la cuenta su teléfono; null si todavía no se sabe. */
        val expHora: Double? = null,
    )

    /** Algo de una misión de esta cuenta que hay que cazar: con el objetivo y el mapa que eligió el piloto de su teléfono. */
    data class CazaPedida(val mision: String, val que: Que, val nombre: String, val objetivo: Objetivo) {
        enum class Que { HISTORIA, MISION, PRUEBA }
    }

    /** Las cartas que busca: para su [equipo], en qué pieza iría cada una; para su [album], las que le faltan (null si su estado no llegó). */
    data class CartasPedidas(val equipo: Map<Int, CartasDeBuild.Una> = emptyMap(), val album: Set<Int>? = null)

    /** Quiere que el grupo cace algo suyo. */
    val pideAlgo: Boolean get() = cazas.isNotEmpty() || saleAlgo
    /** Lo mismo sin las misiones: su Pase de Batalla, sus cartas o su equipo. */
    val saleAlgo: Boolean get() = pase != null || cartas != null || piezas != null

    /** La ranura con que entra en los cálculos y en el piloto del otro teléfono: aparte de las de los acompañantes de ese. */
    val ranura: Int get() = RANURAS + numeros.lugar

    /** Una parte de la cuenta que viaja sola: [de], de dónde sale (si es el mismo objeto que la última vez, no cambió) y cómo se escribe. */
    internal class Parte(val clave: String, val de: Any?, val escribir: () -> Any)

    internal fun partes(): List<Parte> = listOf(
        Parte("n", numeros) { aJson(numeros) },
        Parte("h", habilidades) { lista(habilidades) { aJson(it) } },
        Parte("c", config) { config },
        Parte("m", mochila) { lista(mochila) { aJson(it) } },
        Parte("a", album) { lista(album) { JSONArray().put(it.tipo).put(it.valor).put(it.cartas) } },
        Parte("q", cazas) { lista(cazas) { aJson(it) } },
        Parte("p", pase) { pase?.let { aJson(it) } ?: JSONObject.NULL },
        Parte("t", cartas) { cartas?.let { aJson(it) } ?: JSONObject.NULL },
        Parte("e", piezas) { piezas?.let { l -> lista(l) { aJson(it) } } ?: JSONObject.NULL },
    )

    /** Esta misma con las partes que trae [o] en vez de las que tenía. */
    internal fun con(o: JSONObject): CuentaCompartida {
        fun trae(k: String) = o.has(k)
        fun arreglo(k: String) = o.optJSONArray(k) ?: JSONArray()
        return CuentaCompartida(nombre,
            if (trae("n")) numeros(o.optJSONObject("n") ?: JSONObject()) else numeros,
            if (trae("h")) objetos(arreglo("h")) { habilidad(it) } else habilidades,
            if (trae("c")) o.optString("c") else config,
            if (trae("m")) objetos(arreglo("m")) { enMochila(it) } else mochila,
            if (trae("a")) arreglo("a").let { a -> (0 until a.length()).mapNotNull { i ->
                a.optJSONArray(i)?.let { b -> AlbumDeCartas.Bono(b.optString(0), b.optDouble(1, 0.0), b.optInt(2, 1)) } } } else album,
            if (trae("q")) objetos(arreglo("q")) { caza(it) } else cazas,
            if (trae("p")) o.optJSONObject("p")?.let { pase(it) } else pase,
            if (trae("t")) o.optJSONObject("t")?.let { cartas(it) } else cartas,
            if (trae("e")) o.optJSONArray("e")?.let { a -> objetos(a) { pieza(it) } } else piezas)
    }

    companion object {
        /**
         * Lo que entiende esta versión. Cambia cuando un teléfono con la app de antes leería mal lo que le manda el de ahora: con números distintos no se
         * sincronizan (siguen por turnos) y cada uno pide actualizar la app.
         */
        const val CONTRATO = 1

        /** Desde aquí, las ranuras de las cuentas del otro teléfono ([ranura]). */
        const val RANURAS = 10

        /** Lo que no sirve para calcular y cambia a cada segundo: no se manda. */
        val NO_VIAJAN = setOf("HP", "SP", "EXP base", "EXP de clase")

        internal val VACIA = Numeros(0, null, 0, 0, Atributos(0, 0, 0, 0, 0, 0), conElGrupo = false)

        // ── Escribir ──
        private fun <T> lista(l: Collection<T>, uno: (T) -> Any): JSONArray = JSONArray().apply { l.forEach { put(uno(it)) } }
        private fun JSONObject.si(k: String, v: Boolean) = apply { if (v) put(k, true) }
        private fun JSONObject.texto(k: String, v: String?) = apply { if (!v.isNullOrEmpty()) put(k, v) }
        private fun JSONObject.numero(k: String, v: Double?) = apply { if (v != null && !v.isNaN() && !v.isInfinite()) put(k, v) }

        private fun aJson(n: Numeros) = JSONObject().put("l", n.lugar).put("nv", n.nivel).put("hp", n.hpMax).put("at", lista(n.atributos.lista()) { it })
            .apply { n.clase?.let { put("cl", it) } }
            .put("pa", JSONObject().apply { n.parametros.forEach { (k, v) -> put(k, v) } }).put("es", JSONObject().apply { n.estados.forEach { (k, v) -> put(k.toString(), v) } })
            .si("g", n.conElGrupo).si("ap", n.soloApoyo).texto("b", n.build).si("fz", n.farmarPorConta)
            .put("me", JSONObject().apply { n.medidos.forEach { (k, v) -> numero(k.toString(), v) } }).apply { n.pesoLibre?.let { put("pl", it) } }
            .put("bo", JSONArray().put(n.botin.propio).put(n.botin.evento).put(n.botin.detalle).put(n.botin.sinOir)).numero("ex", n.expGanada).si("pz", n.enSuPlaza).numero("eh", n.expHora)

        private fun aJson(h: SkillDelBot) = JSONObject().put("i", h.id).put("k", h.clave).put("n", h.nombre).put("v", h.nivel).si("a", h.sirveParaAtacar)
            .texto("s", h.suporte).si("g", h.alGrupo).si("sg", h.soloGrupo).apply { if (h.armas.isNotEmpty()) put("w", lista(h.armas) { it }) }
            .texto("sc", h.soloContra).texto("o", h.opcional).apply { if (h.comboPide.isNotEmpty()) put("c", lista(h.comboPide) { it }) }
            .texto("pe", h.pideEstado).si("ca", h.cancion).si("ed", h.eligeDestinatario).si("ns", h.armaNoSirve).texto("oc", h.opcionDeCosto)
            .texto("cs", h.campoDelSabio).si("si", h.sigilo).apply { if (h.sp != 0) put("sp", h.sp) }

        private fun aJson(o: EnMochila) = JSONObject().put("x", o.indice).put("i", o.itemId).put("t", o.tipo).put("n", o.cantidad)
            .apply { if (o.puesto != 0L) put("p", o.puesto); if (o.refino != 0) put("r", o.refino) }
            .apply { if (o.cartas.isNotEmpty()) put("c", lista(o.cartas) { it }) }
            .apply { if (o.runas.isNotEmpty()) put("u", lista(o.runas) { JSONArray().put(it.id).put(it.valor).put(it.rareza) }) }
            .si("d", o.danada).si("np", o.protegidaDelNpc)

        private fun aJson(o: Objetivo) = JSONObject().put("i", o.id).put("t", o.texto).apply { o.actual?.let { put("a", it) }; o.total?.let { put("d", it) } }
            .texto("m", o.mapa).texto("mn", o.mapaNombre).apply { o.itemId?.let { put("o", it) }; o.mob?.let { put("b", it) } }

        private fun aJson(c: CazaPedida) = JSONObject().put("i", c.mision).put("q", c.que.name).put("n", c.nombre).put("o", aJson(c.objetivo))

        private fun aJson(p: EstadoDelPase) = JSONObject().put("n", p.nivel).put("ns", p.niveles).put("x", p.xpNoNivel).put("xp", p.xpPorNivel)
            .put("l", p.premiosListos).apply { p.diarias?.let { put("d", par(it)) }; p.semanales?.let { put("s", par(it)) } }
            .put("m", lista(p.misiones) { m -> JSONObject().put("i", m.id).put("t", m.texto).apply { m.mobId?.let { put("b", it) } }.put("a", m.alvo).put("p", m.progreso)
                .si("c", m.concluida).si("g", m.paga).si("s", m.semanal).apply { m.cazarPuede?.let { put("cp", it) } }.texto("cm", m.cazarMotivo) })
        private fun par(p: Pair<Int, Int>) = JSONArray().put(p.first).put(p.second)

        private fun aJson(c: CartasPedidas) = JSONObject().apply { c.album?.let { a -> put("a", lista(a) { it }) } }
            .put("e", lista(c.equipo.values) { u -> JSONObject().put("c", u.carta).put("e", u.etapa.name).put("p", u.pieza).put("d", u.desde).put("t", u.tenia).si("w", u.deArma).put("h", u.en) })

        private fun aJson(p: PlanDeFarmeo.Pieza) = JSONObject().put("q", p.quien).put("i", p.itemId).put("n", p.nombre).texto("r", p.razon).numero("m", p.mejora)

        // ── Leer ──
        private fun <T : Any> objetos(a: JSONArray, uno: (JSONObject) -> T?): List<T> = (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let(uno) }
        private fun enteros(a: JSONArray?): List<Int> = if (a == null) emptyList() else (0 until a.length()).map { a.optInt(it) }
        private fun textos(a: JSONArray?): List<String> = if (a == null) emptyList() else (0 until a.length()).map { a.optString(it) }
        private fun JSONObject.entero(k: String): Int? = if (has(k)) optInt(k) else null
        private fun JSONObject.largo(k: String): Long? = if (has(k)) optLong(k) else null
        private fun JSONObject.oNada(k: String): String? = optString(k).ifEmpty { null }
        private fun par(a: JSONArray?): Pair<Int, Int>? = a?.takeIf { it.length() == 2 }?.let { it.optInt(0) to it.optInt(1) }
        private fun JSONObject?.claves(): List<String> = this?.keys()?.asSequence()?.toList().orEmpty()

        internal fun numeros(o: JSONObject): Numeros {
            val at = enteros(o.optJSONArray("at")).let { l -> if (l.size == 6) l else List(6) { 0 } }
            val pa = o.optJSONObject("pa"); val es = o.optJSONObject("es"); val me = o.optJSONObject("me"); val bo = o.optJSONArray("bo")
            return Numeros(o.optInt("l"), o.entero("cl"), o.optInt("nv"), o.optInt("hp"), Atributos(at[0], at[1], at[2], at[3], at[4], at[5]),
                pa.claves().associateWith { pa!!.optLong(it) }, es.claves().mapNotNull { k -> k.toIntOrNull()?.let { it to es!!.optInt(k) } }.toMap(),
                o.optBoolean("g"), o.optBoolean("ap"), o.oNada("b"), o.optBoolean("fz"),
                me.claves().mapNotNull { k -> k.toIntOrNull()?.let { it to me!!.optDouble(k, 1.0) } }.toMap(), o.largo("pl"),
                bo?.let { BonosDeBotin(it.optDouble(0, 1.0), it.optDouble(1, 1.0), it.optString(2), it.optBoolean(3)) } ?: BonosDeBotin(), o.optDouble("ex", 0.0),
                o.optBoolean("pz"), if (o.has("eh")) o.optDouble("eh") else null)
        }

        private fun habilidad(o: JSONObject) = SkillDelBot(o.optInt("i"), o.optString("k"), o.optString("n"), o.optInt("v"), o.optBoolean("a"),
            o.optString("s"), o.optBoolean("g"), o.optBoolean("sg"), textos(o.optJSONArray("w")), o.optString("sc"), o.optString("o"), textos(o.optJSONArray("c")),
            o.optString("pe"), o.optBoolean("ca"), o.optBoolean("ed"), o.optBoolean("ns"), o.optString("oc"), o.optString("cs"), o.optBoolean("si"), o.optInt("sp"))

        private fun enMochila(o: JSONObject) = EnMochila(o.optInt("x"), o.optInt("i"), o.optInt("t"), o.optInt("n"), o.optLong("p"), o.optInt("r"), enteros(o.optJSONArray("c")),
            o.optJSONArray("u")?.let { a -> (0 until a.length()).mapNotNull { i -> a.optJSONArray(i)?.let { Runa(it.optInt(0), it.optInt(1), it.optInt(2)) } } }.orEmpty(),
            o.optBoolean("d"), o.optBoolean("np"))

        private fun objetivo(o: JSONObject) = Objetivo(o.optString("i"), o.optString("t"), o.largo("a"), o.largo("d"), o.oNada("m"), o.oNada("mn"), o.entero("o"), o.entero("b"))

        private fun caza(o: JSONObject): CazaPedida? {
            val que = CazaPedida.Que.values().firstOrNull { it.name == o.optString("q") } ?: return null
            return CazaPedida(o.oNada("i") ?: return null, que, o.optString("n"), objetivo(o.optJSONObject("o") ?: return null))
        }

        private fun pase(o: JSONObject) = EstadoDelPase(o.optInt("n"), o.optInt("ns"), o.optInt("x"), o.optInt("xp"),
            objetos(o.optJSONArray("m") ?: JSONArray()) { m -> MisionDelPase(m.optString("i"), m.optString("t"), m.entero("b"), m.optInt("a"), m.optInt("p"), m.optBoolean("c"),
                m.optBoolean("g"), m.optBoolean("s"), if (m.has("cp")) m.optBoolean("cp") else null, m.optString("cm")) },
            o.optInt("l"), par(o.optJSONArray("d")), par(o.optJSONArray("s")))

        private fun cartas(o: JSONObject) = CartasPedidas(objetos(o.optJSONArray("e") ?: JSONArray()) { u ->
            CartasDeBuild.Etapa.values().firstOrNull { it.name == u.optString("e") }
                ?.let { CartasDeBuild.Una(u.optInt("c"), it, u.optInt("p"), u.optInt("d"), u.optInt("t"), u.optBoolean("w"), u.optLong("h")) }
        }.associateBy { it.carta }, o.optJSONArray("a")?.let { enteros(it).toSet() })

        private fun pieza(o: JSONObject) = PlanDeFarmeo.Pieza(o.optString("q"), o.optInt("i"), o.optString("n"), o.optString("r"), if (o.has("m")) o.optDouble("m") else null)
    }
}

/**
 * Lo que decidió el teléfono que lleva el grupo, para las cuentas del otro (v1.385): qué caza el grupo y para quién, quién caza su zona y a qué monstruos,
 * quién usa lo que sube el botín y el papel de cada uno. Con eso cada una hace lo mismo que si estuviera en ese teléfono.
 */
data class DecisionCompartida(
    /** Qué busca el grupo ahora, en palabras («Equipo: …», «Misión «…»: …»); vacío, el mapa de siempre. */
    val texto: String = "",
    /** Para quiénes es: mientras tanto no se van a su plaza. */
    val quienes: Set<String> = emptySet(),
    val mapa: String? = null,
    /** Los que cazan su zona de [mapa] y, si no es lo mismo que caza quien lleva el grupo, lo que ignora cada uno. */
    val enSuZona: Set<String> = emptySet(),
    val ignoran: Map<String, List<Int>> = emptyMap(),
    /** El mapa de la salida a farmear el equipo y quiénes contaron ([BonoDeDrop.Contados]); null si no hay ninguna. */
    val salida: String? = null,
    val contados: BonoDeDrop.Contados = BonoDeDrop.Contados(),
    val papeles: Map<String, DecisorDeRoles.Asignacion> = emptyMap(),
    /** «Cómo caza el grupo» en el teléfono que lo lleva: cada uno su zona («Farmear por mi cuenta») o todos juntos. */
    val porSuCuenta: Boolean = false,
    /** La misión que caza el grupo ahora, si es de una cuenta del otro teléfono: cuál ([CuentaCompartida.CazaPedida.mision]) y de quién; vacías si no. */
    val mision: String = "", val misionDe: String = "",
    /** El grupo va por algo del pase, una carta o piezas: los que no lo necesitan ([quienes]) van a su plaza de a uno. */
    val conObjetivo: Boolean = false,
) {
    fun aJson(): JSONObject = JSONObject().put("t", TIPO).put("x", texto).put("q", textos(quienes)).put("m", mapa ?: "")
        .put("z", textos(enSuZona)).put("i", JSONObject().apply { ignoran.forEach { (k, l) -> put(k, JSONArray().apply { l.forEach { put(it) } }) } })
        .put("s", salida ?: "").put("cp", textos(contados.pegan)).put("ca", textos(contados.apoyan)).put("pc", porSuCuenta).put("mi", mision).put("md", misionDe).put("ob", conObjetivo)
        .put("r", JSONObject().apply { papeles.forEach { (k, a) -> put(k, JSONArray().put(a.rol.name).put(a.razon).put(a.duo ?: 0)) } })

    companion object {
        const val TIPO = "decision"
        private fun textos(l: Collection<String>) = JSONArray().apply { l.forEach { put(it) } }
        private fun textos(a: JSONArray?): Set<String> = if (a == null) emptySet() else (0 until a.length()).map { a.optString(it) }.toSet()

        fun de(o: JSONObject): DecisionCompartida {
            val i = o.optJSONObject("i") ?: JSONObject()
            val r = o.optJSONObject("r") ?: JSONObject()
            return DecisionCompartida(o.optString("x"), textos(o.optJSONArray("q")), o.optString("m").ifEmpty { null }, textos(o.optJSONArray("z")),
                i.keys().asSequence().toList().associateWith { k -> i.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optInt(it) } }.orEmpty() },
                o.optString("s").ifEmpty { null }, BonoDeDrop.Contados(textos(o.optJSONArray("cp")), textos(o.optJSONArray("ca"))),
                r.keys().asSequence().toList().mapNotNull { k ->
                    val a = r.optJSONArray(k) ?: return@mapNotNull null
                    val rol = Rol.values().firstOrNull { it.name == a.optString(0) } ?: return@mapNotNull null
                    k to DecisorDeRoles.Asignacion(rol, a.optString(1), a.optInt(2).takeIf { it > 0 })
                }.toMap(), o.optBoolean("pc"), o.optString("mi"), o.optString("md"), o.optBoolean("ob"))
        }
    }
}

/**
 * Lo que se cuentan los dos teléfonos por el enlace, sin repetir lo que el otro ya sabe (v1.385). Al enlazarse, cada uno se presenta ([saludo]) y lo cuenta
 * todo; después, solo lo que cambia. La mochila o la config de un personaje cambian cada tanto; sus números, a cada rato.
 */
class Compartido {
    private class Dicho(val de: Any?, val texto: String)
    private val dicho = HashMap<String, HashMap<String, Dicho>>()
    private var quienes: List<String>? = null
    private var decision: DecisionCompartida? = null

    /** Lo que contó el otro teléfono, en su orden: quién va delante allá, primero. */
    var alla: List<CuentaCompartida> = emptyList()
        private set
    /** Lo que decidió el otro teléfono, si lo lleva él. */
    var suDecision: DecisionCompartida? = null
        private set
    /** El contrato que entiende el otro ([CuentaCompartida.CONTRATO]) y la versión de su app; null hasta que se presenta. */
    var suContrato: Int? = null
        private set
    var suVersion = ""
        private set
    /** Se entienden: el otro se presentó y habla lo mismo. */
    val seEntienden: Boolean get() = suContrato == CuentaCompartida.CONTRATO

    /** Ya se le contó cuáles son las cuentas de aquí y cómo están (al menos una). */
    val contado: Boolean get() = !quienes.isNullOrEmpty()

    /** Se enlazaron otra vez: el otro no sabe nada de lo de antes. Lo que él contó se queda hasta que lo cuente de nuevo. */
    fun deNuevo() { dicho.clear(); quienes = null; decision = null; suContrato = null }

    /** Algo de lo dicho no salió: la próxima vez se le cuenta todo otra vez. */
    fun repetir() { dicho.clear(); quienes = null; decision = null }

    /** Sin nada de lo que contó el otro. */
    fun olvidar() { deNuevo(); alla = emptyList(); suDecision = null; suVersion = "" }

    fun saludo(version: String): JSONObject = JSONObject().put("t", HOLA).put("c", CuentaCompartida.CONTRATO).put("v", version)

    /** Lo que hay que mandarle para que sepa cómo están las de aquí: quiénes son, y de cada una lo que cambió desde la última vez. */
    fun cambios(aqui: List<CuentaCompartida>): List<JSONObject> {
        val r = ArrayList<JSONObject>()
        val nombres = aqui.map { it.nombre }
        for (c in aqui) {
            val antes = dicho.getOrPut(clave(c.nombre)) { HashMap() }
            val nuevas = JSONObject()
            for (p in c.partes()) {
                val d = antes[p.clave]
                if (d != null && d.de === p.de) continue
                val valor = p.escribir()
                val texto = valor.toString()
                antes[p.clave] = Dicho(p.de, texto)
                if (d?.texto != texto) nuevas.put(p.clave, valor)
            }
            if (nuevas.length() > 0) r += JSONObject().put("t", CUENTA).put("q", c.nombre).put("s", nuevas)
        }
        if (nombres != quienes) {
            quienes = nombres
            dicho.keys.retainAll(nombres.map { clave(it) }.toSet())
            r += JSONObject().put("t", CUENTAS).put("q", JSONArray().apply { nombres.forEach { put(it) } })
        }
        return r
    }

    /** Lo que decidió este teléfono, si cambió desde la última vez que se lo dijo; null si ya lo sabe. */
    fun cambio(d: DecisionCompartida): JSONObject? { if (d == decision) return null; decision = d; return d.aJson() }

    /** Lo que mandó el otro. Devuelve si cambió algo de lo que se sabe de él; lo que no se entiende (una app más nueva) se deja pasar. */
    fun recibir(o: JSONObject): Boolean {
        when (o.optString("t")) {
            // Empieza una conexión: el otro puede haberse reiniciado, así que se le cuenta todo otra vez.
            HOLA -> { deNuevo(); suContrato = o.optInt("c"); suVersion = o.optString("v").take(20) }
            CUENTA -> {
                val quien = o.optString("q").trim().ifEmpty { return false }
                val s = o.optJSONObject("s") ?: return false
                val antes = alla.firstOrNull { clave(it.nombre) == clave(quien) }
                // De una nueva, primero sus números: sin ellos no hay cuenta.
                if (antes == null && !s.has("n")) return false
                val ahora = (antes ?: CuentaCompartida(quien, CuentaCompartida.VACIA)).con(s)
                alla = (alla.filter { it !== antes } + ahora).sortedBy { it.numeros.lugar }
            }
            CUENTAS -> {
                val a = o.optJSONArray("q") ?: return false
                val estan = (0 until a.length()).map { clave(a.optString(it)) }.toSet()
                val quedan = alla.filter { clave(it.nombre) in estan }
                if (quedan.size == alla.size) return false
                alla = quedan
            }
            DecisionCompartida.TIPO -> { val d = DecisionCompartida.de(o); if (d == suDecision) return false; suDecision = d }
            else -> return false
        }
        return true
    }

    private companion object {
        const val HOLA = "hola"
        const val CUENTA = "cuenta"
        const val CUENTAS = "cuentas"
        fun clave(nombre: String) = nombre.trim().lowercase()
    }
}
