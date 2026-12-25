package roidle.nucleo

import org.json.JSONArray
import kotlin.math.roundToInt

/**
 * Un conjunto del juego (v1.229; los «combos» del motor del juego, `herramientas/datos-del-motor.py` → juego.json `conjuntos`): las
 * piezas o cartas que, puestas juntas, suman algo más. La Bênção de Odin, las Botas de Vidar y el Manteau de Vali juntos dan VIT +5 y un
 * 10 % más de regeneración de HP y de SP; la Carta PecoPeco y la Carta Grand Peco, VIT +3 y DEF +3. Antes la app no los conocía: ni los
 * contaba al pegar ni al elegir el equipo.
 *
 * [piezas]: los ids de las piezas o cartas (una carta cuenta encajada en cualquier pieza puesta); [efectos]: lo que suma con todas puestas;
 * [porClase]: lo que suma además según la clase, como el script del juego: la 1ª clase («BaseClass»: el Broquel de Pedra con la Bênção de
 * Odin y el Chapéu de Magni da DEF +6 más a toda la línea del Espadachín) o la clase misma («BaseJob»).
 */
data class Conjunto(val piezas: List<Int>, val efectos: Efectos, val porClase: Map<String, Efectos> = emptyMap()) {
    /** Lo que suma para [clase] (la de la build o la del personaje; una trascendida cuenta como su clase base). */
    fun para(clase: String?): Efectos {
        if (porClase.isEmpty() || clase.isNullOrBlank()) return efectos
        val c = Trascendidas.base(clase)
        val primera = Conjuntos.primeraClase(c)
        return porClase.entries.fold(efectos) { t, (k, v) -> if (k == c || k == primera) t + v else t }
    }

    /** Si [puestos] (id → cuántos hay puestos, piezas y cartas) lo completan. */
    fun completo(puestos: Map<Int, Int>): Boolean = cuantas.all { (id, n) -> (puestos[id] ?: 0) >= n }

    /** Las piezas que le faltan a [puestos] (con repetición si pide dos iguales). */
    fun faltan(puestos: Map<Int, Int>): List<Int> = cuantas.flatMap { (id, n) -> List((n - (puestos[id] ?: 0)).coerceAtLeast(0)) { id } }

    private val cuantas: Map<Int, Int> = piezas.groupingBy { it }.eachCount()
}

object Conjuntos {
    /** La 1ª clase de cada clase («BaseClass» del juego): el Caballero y el Templario son de la línea del Espadachín. */
    private val PRIMERA = mapOf(
        "Knight" to "Swordman", "Crusader" to "Swordman", "Priest" to "Acolyte", "Monk" to "Acolyte", "Wizard" to "Mage", "Sage" to "Mage",
        "Blacksmith" to "Merchant", "Alchemist" to "Merchant", "Hunter" to "Archer", "Bard" to "Archer", "Dancer" to "Archer",
        "Assassin" to "Thief", "Rogue" to "Thief", "Swordman_High" to "Swordman", "Mage_High" to "Mage", "Archer_High" to "Archer",
        "Acolyte_High" to "Acolyte", "Merchant_High" to "Merchant", "Thief_High" to "Thief", "Novice_High" to "Novice",
        "Supernovice" to "Novice", "Super_Novice" to "Novice", "Star_Gladiator" to "Taekwon", "Soul_Linker" to "Taekwon",
    )

    fun primeraClase(clase: String): String = PRIMERA[clase] ?: clase

    /** Los de juego.json (`conjuntos`: [{"p": [ids], "e": {…}, "c": {clase: {…}}}]). */
    fun leer(a: JSONArray?): List<Conjunto> {
        a ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val p = o.optJSONArray("p") ?: return@mapNotNull null
            val piezas = (0 until p.length()).map { p.optInt(it) }.filter { it > 0 }
            if (piezas.size < 2) return@mapNotNull null
            val ef = Efectos.leer(o.optJSONObject("e")) ?: Efectos.NADA
            val c = o.optJSONObject("c")
            val porClase = c?.keys()?.asSequence()?.mapNotNull { k -> Efectos.leer(c.optJSONObject(k))?.let { k to it } }?.toMap().orEmpty()
            if (ef.vacio && porClase.isEmpty()) null else Conjunto(piezas, ef, porClase)
        }
    }

    /** Lo puesto, piezas y sus cartas, con cuántos de cada uno. */
    fun puestos(equipo: List<EnMochila>): Map<Int, Int> {
        val m = HashMap<Int, Int>()
        for (o in equipo) {
            if (!o.equipado) continue
            m[o.itemId] = (m[o.itemId] ?: 0) + 1
            // Las cartas de verdad: la firma de una pieza forjada o hecha por alguien no cuenta (v1.318; [EnMochila.cartasConEfecto]).
            for (c in o.cartasConEfecto) m[c] = (m[c] ?: 0) + 1
        }
        return m
    }

    /** Los conjuntos completos con [equipo] (lo puesto). */
    fun completos(equipo: List<EnMochila>, datos: DatosDelJuego): List<Conjunto> {
        if (datos.conjuntos.isEmpty()) return emptyList()
        val p = puestos(equipo)
        if (p.keys.none { it in datos.piezasDeConjuntos }) return emptyList()
        return datos.conjuntos.filter { it.completo(p) }
    }

    /** Lo que suman los conjuntos completos con [equipo] para [clase]. */
    fun efectos(equipo: List<EnMochila>, datos: DatosDelJuego, clase: String?): Efectos =
        completos(equipo, datos).fold(Efectos.NADA) { t, c -> t + c.para(clase) }

    /** Si [itemId] o alguna de [cartas] es parte de algún conjunto. */
    fun esParte(itemId: Int, cartas: List<Int>, datos: DatosDelJuego): Boolean =
        itemId in datos.piezasDeConjuntos || cartas.any { it in datos.piezasDeConjuntos }

    /**
     * Los conjuntos de [mochila] en palabras (v1.229), para el panel «Progresión»: los completos con lo puesto, los que se completan
     * poniéndose lo que ya tiene en la mochila y aquellos a los que les falta una sola pieza que se consigue (cae de un monstruo común o
     * se vende; las piezas de la mochila cuentan, las cartas sueltas no). Vacío si ninguno.
     * «completo: Rosario + Anillo Espiritual (regeneración de SP % +9 · Curar +50%) · le falta 1: Bendición de Odin (con Botas de Vidar +
     * Manteau de Vali: VIT +5 · …)».
     */
    fun resumen(mochila: List<EnMochila>, datos: DatosDelJuego, clase: String?, maximo: Int = 3): String {
        if (datos.conjuntos.isEmpty()) return ""
        val puestos = puestos(mochila)
        val tiene = HashMap(puestos)
        for (o in mochila) if (!o.equipado && o.cantidad > 0 && datos.objeto(o.itemId)?.equipo != null) tiene[o.itemId] = (tiene[o.itemId] ?: 0) + 1
        fun nombreDe(id: Int) = datos.objeto(id)?.nombre ?: "objeto $id"
        val completos = datos.conjuntos.filter { it.completo(puestos) }
        val alAlcance = datos.conjuntos.filter { !it.completo(puestos) && it.completo(tiene) }
        // La que falta, solo si se consigue: cae de un monstruo común o se vende (el Anillo Espiritual del Rosario solo cae de MVP).
        fun seConsigue(id: Int) = datos.objeto(id)?.let { o -> o.tipo != "Carta" && (datos.caeDeComunes(id) || o.tiendas.isNotEmpty()) } == true
        val casi = datos.conjuntos.filter { c -> !c.completo(tiene) && c.faltan(tiene).size == 1 && seConsigue(c.faltan(tiene).first()) }
        val partes = ArrayList<String>()
        completos.take(maximo).forEach { c -> partes += "completo: ${nombre(c, datos)} (${texto(c.para(clase), datos)})" }
        alAlcance.take(maximo).forEach { c -> partes += "se completa poniéndose ${c.faltan(puestos).distinct().joinToString(" y ") { nombreDe(it) }}: " +
            "${nombre(c, datos)} (${texto(c.para(clase), datos)})" }
        casi.sortedByDescending { it.piezas.size }.take(maximo).forEach { c ->
            val falta = c.faltan(tiene).first()
            partes += "le falta 1: ${nombreDe(falta)} (con ${c.piezas.filter { it != falta }.joinToString(" + ") { nombreDe(it) }}: ${texto(c.para(clase), datos)})"
        }
        return partes.joinToString(" · ")
    }

    /** «Bênção de Odin + Botas de Vidar + Manteau de Vali». */
    fun nombre(c: Conjunto, datos: DatosDelJuego): String = c.piezas.joinToString(" + ") { datos.objeto(it)?.nombre ?: "objeto $it" }

    /**
     * Lo que suma en palabras («VIT +5 · regeneración de HP % +10 · regeneración de SP % +10»), con lo que se aplica al pegar o al recibir
     * («+5% a Dragon», «Sanar +50%»; el nombre de la habilidad, de [datos] si se pasan).
     */
    fun texto(ef: Efectos, datos: DatosDelJuego? = null): String {
        val p = bonos(ef).map { (k, v) -> "${EquipoDeBuild.nombreDeBono(k)} ${if (v > 0) "+" else ""}$v" }.toMutableList()
        fun sinJugadores(m: Map<String, Int>) = m.filter { (k, v) -> v != 0 && !k.startsWith("Player") }
        sinJugadores(ef.raza).forEach { (k, v) -> p += "+$v% a $k" }
        ef.tam.forEachIndexed { i, v -> if (v != 0) p += "+$v% a ${listOf("pequeños", "medianos", "grandes")[i]}" }
        ef.elem.forEachIndexed { i, v -> if (v != 0) p += "+$v% a ${TablasDeCombate.ELEMENTOS[i]}" }
        ef.cls.forEach { (k, v) -> if (v != 0) p += "+$v% a ${if (k == "Boss") "jefes" else if (k == "All") "todos" else "normales"}" }
        sinJugadores(ef.mraza).forEach { (k, v) -> p += "magia +$v% a $k" }
        sinJugadores(ef.rraza).forEach { (k, v) -> p += "−$v% de daño de $k" }
        sinJugadores(ef.expRaza).forEach { (k, v) -> p += "EXP +$v% con $k" }
        ef.hab.forEach { (k, v) -> if (v != 0) p += "${datos?.habilidadesWiki?.values?.firstOrNull { it.clave == k }?.nombre ?: k} +$v%" }
        return p.joinToString(" · ")
    }

    /**
     * Lo que suma [ef] con las claves de los bonos de las piezas (for, agi, vit… def, hp%, spreg%, esquivaPerfeita…): así se valora con los
     * mismos pesos que los bonos de una pieza ([EquipoDeBuild.valorDeBonos], [PerfilDeRunas.peso]).
     */
    fun bonos(ef: Efectos): Map<String, Int> {
        val b = LinkedHashMap<String, Int>()
        fun p(k: String, v: Int) { if (v != 0) b[k] = (b[k] ?: 0) + v }
        val a = ef.atributos
        p("for", a.str); p("agi", a.agi); p("vit", a.vit); p("int", a.int); p("des", a.dex); p("sor", a.luk)
        p("atk", ef.atk); p("matk", ef.matk); p("atk%", ef.atkPct); p("matk%", ef.matkPct)
        p("hp", ef.hp); p("hp%", ef.hpPct); p("sp", ef.sp); p("sp%", ef.spPct); p("def", ef.def); p("mdef", ef.mdef)
        p("hit", ef.hit); p("flee", ef.flee); p("crit", ef.crit.roundToInt()); p("aspd%", ef.aspdPct); p("aspd", ef.aspd)
        // La esquiva perfecta (v1.362): antes faltaba, y en las piezas con guion no contaba al valorarlas ni salía en su texto.
        p("esquivaPerfeita", ef.fleeP)
        p("conjuracao%", ef.castPct); p("posConjuracao%", ef.delayPct); p("custoSp%", ef.spUsoPct); p("critDano%", ef.critDanoPct)
        p("distancia%", ef.distPct); p("regenHp%", ef.regenHpPct); p("regenSp%", ef.regenSpPct); p("cura%", ef.curaPct)
        return b
    }

    /**
     * Lo que vale [ef] para él, en puntos de su DEF como [EquipoDeBuild.valor]: sus bonos con sus pesos ([PerfilDeRunas.peso]; sin pesos,
     * los fijos) y, de lo que se aplica al pegar o al recibir, una parte: el % contra una raza, un tamaño o un elemento vale la cuarta parte
     * de un % de ATK (no todo monstruo es de esa raza), y el % menos de daño de una raza, como en las cartas ([EquipoDeBuild.valorDeCarta]).
     */
    fun valor(ef: Efectos, perfil: PerfilDeRunas?): Double {
        if (ef.vacio) return 0.0
        val b = bonos(ef)
        val fijos = if (perfil?.pesos == null) b.entries.sumOf { (k, v) -> v * Runas.pesoFijo(k, perfil?.magia ?: false, perfil?.distancia ?: false) }
            else b.entries.sumOf { (k, v) -> v * perfil.peso(k) }
        val u = perfil?.unidad ?: 1.0
        val atkPct = perfil?.peso("atk%") ?: Runas.pesoFijo("atk%", false, false)
        val ataca = (ef.raza.values.filter { it > 0 }.maxOrNull() ?: 0) + (ef.tam.maxOrNull() ?: 0) + (ef.elem.maxOrNull() ?: 0) +
            (ef.cls.values.maxOrNull() ?: 0)
        val protege = (ef.rraza.values.maxOrNull() ?: 0) * 0.5 * 0.25 + maxOf(ef.relem.getOrElse(0) { 0 }, ef.rtam.minOrNull() ?: 0, ef.rtodo) * 0.5
        return fijos + ataca * 0.25 * atkPct + protege * u
    }
}
