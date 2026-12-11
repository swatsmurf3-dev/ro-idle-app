package roidle.nucleo

import org.json.JSONArray

/**
 * La Culinária del juego (v1.209; wiki «Culinária»): comidas que suben un atributo por 20 minutos (y curan un poco). Se cocinan
 * usando un kit (se gasta al abrir la lista de recetas, aunque se cancele), con el libro de la receta (no se gasta) y todos sus
 * ingredientes (se gastan, salga o no) en la mochila. La quest del chef Charles Orleans (los primeros kits y los libros 1 a 5) no
 * la hace el bot.
 */
object Culinaria {
    /** La lista de lo que se puede hacer (ZC_MAKINGITEM_LIST, 0x025a): tipo (1 = cocina) y los ids de las comidas (u32). */
    const val ZC_LISTA = 0x025a
    /** Elegir de esa lista (CZ_REQ_MAKINGITEM, 0x025b): tipo e id (u32); el cliente manda −1 al cancelar. */
    const val CZ_ELEGIR = 0x025b
    const val COCINA = 1

    /** Los atributos en el orden de las comidas del juego: de 5 en 5 desde 12041 (libros 1 a 5) y desde 12071 (libros 6 a 10). */
    private val ORDEN = listOf("str", "int", "vit", "agi", "dex", "luk")
    /** El icono de estado (EFST) de la comida de cada atributo, de la tabla del cliente: FOOD_STR 241 … FOOD_LUK 246. */
    val EFST = mapOf("str" to 241, "agi" to 242, "vit" to 243, "dex" to 244, "int" to 245, "luk" to 246)
    private val NOMBRE = mapOf("str" to "FOR", "agi" to "AGI", "vit" to "VIT", "int" to "INT", "dex" to "DES", "luk" to "SOR")

    /** Una comida: suma [suma] (el nivel de su libro) a [atributo] por 20 minutos. */
    data class Comida(val id: Int, val atributo: String, val suma: Int) {
        val texto: String get() = "+$suma ${NOMBRE[atributo]}"
    }

    val COMIDAS: Map<Int, Comida> = buildMap {
        ORDEN.forEachIndexed { i, a ->
            for (n in 1..5) (12041 + i * 5 + n - 1).let { put(it, Comida(it, a, n)) }
            for (n in 6..10) (12071 + i * 5 + n - 6).let { put(it, Comida(it, a, n)) }
        }
    }
    /** El nivel de cada kit: Portátil 1, Caseiro 2, Profissional 3, Real 4 y Fantástico 5 (siempre sale). */
    val KITS = mapOf(12125 to 1, 12126 to 2, 12127 to 3, 12128 to 4, 12129 to 5)
    /** Los kits que la lista de objetos de la wiki no trae (los da la quest de Charles Orleans; el motor del juego sí los tiene). */
    val NOMBRES = mapOf(12125 to "Kit de Culinária Portátil", 12126 to "Kit de Culinária Caseiro")
    /** El nivel de cada Livro de Culinária (7472 = nivel 1 … 7481 = nivel 10). */
    val LIBROS: Map<Int, Int> = (1..10).associateBy { 7471 + it }

    /** El bot come las de los libros 1 a 6 (hasta 10.000 z al NPC); las de 20.000 z o más valen más vendidas. */
    const val COME_HASTA = 6
    /** Cocina hasta tener esto de cada comida. */
    const val TOPE = 2
    /** Y solo con un kit que dé esta chance o más: con menos, casi siempre se pierden los ingredientes. */
    const val CHANCE_MINIMA = 40
    /** De lo que usa su bot (las Poções Vermelhas que bebe también son ingrediente) se cocina solo si después le quedan esto o más. */
    const val RESERVA = 10

    data class Receta(val comida: Int, val libro: Int, val ingredientes: Map<Int, Int>)

    /** Lo que la app le dice a la sesión: qué atributos come y cocina ([usa]; null = todos), las recetas y lo que usa su bot. */
    data class Config(val usa: Set<String>?, val recetas: List<Receta>, val reservados: Set<Int> = emptySet(),
                      val nombreDe: (Int) -> String = { "objeto $it" })

    /** Las recetas de juego.json (herramientas/wiki-oficial.py): [comida, libro, [[ingrediente, cuántos], …]]. */
    fun leer(a: JSONArray?): List<Receta> {
        a ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val r = a.optJSONArray(i) ?: return@mapNotNull null
            val ing = r.optJSONArray(2) ?: return@mapNotNull null
            Receta(r.getInt(0), r.getInt(1), (0 until ing.length()).associate { j -> ing.getJSONArray(j).let { it.getInt(0) to it.getInt(1) } })
        }
    }

    /**
     * Los atributos que usa (los de su build): los que llegan a la mitad del más alto (un Bruxo de Júpiter: INT y DES; un Caballero de
     * AGI: FOR y AGI). null (todos) si no se sabe o todavía no subió nada (el más alto no pasa de 9).
     */
    fun queUsa(a: Atributos?): Set<String>? {
        a ?: return null
        val v = mapOf("str" to a.str, "agi" to a.agi, "vit" to a.vit, "int" to a.int, "dex" to a.dex, "luk" to a.luk)
        val max = v.values.max()
        if (max < 10) return null
        return v.filterValues { it * 2 >= max }.keys
    }

    /** ¿La come el bot? Una comida de los libros 1 a [COME_HASTA] de un atributo que usa ([usa]; null = todos). */
    fun laCome(id: Int, usa: Set<String>?): Boolean = COMIDAS[id]?.let { it.suma <= COME_HASTA && (usa == null || it.atributo in usa) } == true

    /**
     * Qué comer ahora: de lo que lleva, una comida que come cuyo efecto no tiene puesto ([activos]: sus iconos de estado), la que más
     * suma; null si nada. [noAhora]: las que hace poco no pusieron su efecto.
     */
    fun queComer(mochila: List<EnMochila>, activos: Set<Int>, usa: Set<String>?, noAhora: Set<Int> = emptySet()): EnMochila? =
        mochila.asSequence()
            .filter { !it.equipado && it.cantidad > 0 && it.itemId !in noAhora && laCome(it.itemId, usa) }
            .filter { EFST[COMIDAS.getValue(it.itemId).atributo] !in activos }
            .maxWithOrNull(compareBy<EnMochila> { COMIDAS.getValue(it.itemId).suma }.thenByDescending { it.indice })

    /**
     * La chance (%) de que salga, con la tabla de la wiki: −4,7 + 12 por nivel del kit + 0,2 por nivel de base + 0,2 por DES + 0,1 por
     * SOR − 4 por nivel del libro − 5 por ingrediente (cada tipo), y los dos sorteos en su punto medio sin práctica (+6 a +29 y −1 a
     * −4). Nunca llega a cero; con el Fantástico siempre sale.
     */
    fun chance(kit: Int, libro: Int, tipos: Int, nivelBase: Int, des: Int, sor: Int): Int {
        if (kit >= 5) return 100
        val c = -4.7 + 12 * kit + 0.2 * nivelBase + 0.2 * des + 0.1 * sor - 4 * libro - 5 * tipos + 17.5 - 2.5
        return c.toInt().coerceIn(1, 100)
    }

    private fun cuantos(mochila: List<EnMochila>): Map<Int, Int> {
        val hay = HashMap<Int, Int>()
        mochila.filter { !it.equipado && it.cantidad > 0 }.forEach { hay.merge(it.itemId, it.cantidad, Int::plus) }
        return hay
    }

    /**
     * Las recetas que tiene completas: de una comida que come y de la que lleva menos de [TOPE], con su libro, algún kit y todos sus
     * ingredientes (de lo que usa su bot, [reservados], con [RESERVA] de sobra).
     */
    fun completas(mochila: List<EnMochila>, recetas: List<Receta>, usa: Set<String>?, reservados: Set<Int> = emptySet()): List<Receta> {
        val hay = cuantos(mochila)
        if (KITS.keys.none { (hay[it] ?: 0) > 0 }) return emptyList()
        return recetas.filter { r ->
            laCome(r.comida, usa) && (hay[r.comida] ?: 0) < TOPE && (hay[7471 + r.libro] ?: 0) > 0 &&
                r.ingredientes.all { (id, n) -> (hay[id] ?: 0) >= n + (if (id in reservados) RESERVA else 0) }
        }
    }

    /** Quien cocina: su nivel de base, su DES y su SOR (para la chance). */
    data class Cocinero(val nivelBase: Int, val des: Int, val sor: Int)

    /**
     * Las recetas completas que sí cocinaría: con algún kit de la mochila que le dé [CHANCE_MINIMA] % o más (como [queCocinar], todas y no
     * solo la que elige ahora).
     */
    fun cocinables(mochila: List<EnMochila>, recetas: List<Receta>, usa: Set<String>?, cocinero: Cocinero, reservados: Set<Int> = emptySet()): List<Receta> {
        val kits = mochila.filter { !it.equipado && it.cantidad > 0 && it.itemId in KITS }.map { KITS.getValue(it.itemId) }.distinct()
        return completas(mochila, recetas, usa, reservados).filter { r ->
            kits.any { k -> chance(k, r.libro, r.ingredientes.size, cocinero.nivelBase, cocinero.des, cocinero.sor) >= CHANCE_MINIMA }
        }
    }

    /** Lo que va a cocinar: la receta, el kit que usa y la chance que le da. */
    data class Plan(val receta: Receta, val kit: EnMochila, val chance: Int)

    /**
     * Qué cocinar ahora: de las recetas completas, la que más suma (y, a la par, la de más chance), con el kit más barato que dé
     * [CHANCE_MINIMA] % o más (el Fantástico, el último); null si nada llega.
     */
    fun queCocinar(mochila: List<EnMochila>, recetas: List<Receta>, usa: Set<String>?, nivelBase: Int, des: Int, sor: Int,
                   reservados: Set<Int> = emptySet()): Plan? {
        val kits = mochila.filter { !it.equipado && it.cantidad > 0 && it.itemId in KITS }.sortedBy { KITS.getValue(it.itemId) }
        return completas(mochila, recetas, usa, reservados).mapNotNull { r ->
            kits.asSequence().map { k -> Plan(r, k, chance(KITS.getValue(k.itemId), r.libro, r.ingredientes.size, nivelBase, des, sor)) }
                .firstOrNull { it.chance >= CHANCE_MINIMA }
        }.maxWithOrNull(compareBy<Plan> { COMIDAS[it.receta.comida]?.suma ?: 0 }.thenBy { it.chance })
    }

    /**
     * Lo que la Culinária no deja vender (ni llevar al armazém): los kits y los libros, las comidas que come y los ingredientes de lo
     * que tiene completo para cocinar (como [completas], con la misma reserva de lo que usa su bot: [reservados]). Con [cocinero], solo
     * los de lo que sí cocinaría ([cocinables], v1.211): con kits que no dan la chance (el Portátil de la quest, casi siempre), antes se
     * guardaban para siempre sin cocinar nunca, ni venderse ni ir al armazém.
     */
    fun guarda(id: Int, mochila: List<EnMochila>, recetas: List<Receta>, usa: Set<String>?, reservados: Set<Int> = emptySet(),
               cocinero: Cocinero? = null): Boolean =
        id in KITS || id in LIBROS || laCome(id, usa) ||
            // La mochila se mira solo por un ingrediente (las reglas de venta preguntan por cada pila, a cada rato).
            (recetas.any { id in it.ingredientes } &&
                (if (cocinero != null) cocinables(mochila, recetas, usa, cocinero, reservados) else completas(mochila, recetas, usa, reservados))
                    .any { id in it.ingredientes })

    /** Elegir [id] de la lista de la cocina (−1 = cancelar, como el cliente). */
    fun elegir(id: Int): ByteArray = Escritor(8).u16(CZ_ELEGIR).u16(COCINA).u32(id.toLong() and 0xFFFFFFFFL).bytes()

    /** La lista de la cocina: (tipo, comidas). */
    fun leerLista(datos: ByteArray): Pair<Int, List<Int>>? = try {
        val r = Lector(datos, 4)
        val tipo = r.u16()
        val ids = ArrayList<Int>()
        while (r.restante >= 4) ids += r.u32().toInt()
        tipo to ids
    } catch (e: FaltanBytes) { null }
}

/** Lo que comió y cocinó un personaje (v1.209): lo lleva la sesión y lo muestra el panel. */
class EstadoDeCocina {
    /** Comiendo [Pair.first] desde [Pair.second]: se espera que aparezca su efecto. */
    @Volatile var comiendo: Pair<Int, Long>? = null
    /** Las comidas que no pusieron su efecto, hasta cuándo no se vuelven a probar. */
    val noAhora = java.util.concurrent.ConcurrentHashMap<Int, Long>()
    @Volatile var ultimoUso = 0L

    /** La cocina en curso: el plan, cuándo usó el kit, lo que había de cada ingrediente y, al elegir, cuántas había de la comida. */
    class Cocinando(val plan: Culinaria.Plan, val desde: Long, val ingredientes: Map<Int, Int>) {
        var elegidaEn = 0L
        var antes = 0
    }
    @Volatile var cocinando: Cocinando? = null
    @Volatile var ultimaCocina = 0L
    /** Sin cocinar hasta acá (3 quemadas seguidas, una lista que no traía la receta…). */
    @Volatile var pausaHasta = 0L
    @Volatile var seguidasMal = 0
    /** Intentos seguidos sin resultado (sin lista, sin la receta, el servidor no la hizo): el kit ya se gastó; cada uno espera el triple. */
    @Volatile var seguidasSinResultado = 0

    data class Intento(val comida: Int, val salio: Boolean?, val cuando: Long, val porque: String)
    @Volatile var ultimo: Intento? = null
    @Volatile var comidas = 0
    @Volatile var intentos = 0
    @Volatile var salieron = 0

    /** «comió 3 · cocinó 1 de 2 · la última: Pernas de Gafanhoto Fritas, salió»; null si todavía nada. */
    fun texto(ahora: Long, nombreDe: (Int) -> String): String? {
        if (comidas == 0 && intentos == 0 && cocinando == null) return null
        return listOfNotNull(
            "comió $comidas".takeIf { comidas > 0 },
            "cocinó $salieron de $intentos".takeIf { intentos > 0 },
            ultimo?.let { "la última: ${nombreDe(it.comida)}, ${it.porque}" },
            cocinando?.let { "cocinando ${nombreDe(it.plan.receta.comida)}" },
            ((pausaHasta - ahora) / 60_000).takeIf { it > 0 }?.let { "sin cocinar $it min más" },
        ).joinToString(" · ")
    }
}
