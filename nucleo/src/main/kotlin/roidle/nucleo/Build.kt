package roidle.nucleo

import org.json.JSONObject

/**
 * Una build de la wiki (herramientas/armar-juego.py → juego.json `builds`): el objetivo de atributos
 * al FIN de cada rango de nivel y las habilidades en el orden en que se suben.
 */
data class Build(
    val id: String,
    val nombre: String,
    val camino: List<String>,
    val resumen: String,
    val fases: List<Fase>,
    val habilidades: List<HabilidadDeBuild>,
    /** Equipo recomendado por fase (inicio, provisorio, final de tienda, «sueño» de drop). */
    val equipo: List<FaseDeEquipo> = emptyList(),
    /** Cartas recomendadas: (carta, ranura, por qué). */
    val cartas: List<CartaDeBuild> = emptyList(),
    val cuidados: List<String> = emptyList(),
    val porque: List<String> = emptyList(),
    /**
     * El equipo completo por fase y ranura (arma, cascos, armadura, escudo, capa, calzado, accesorios y sus cartas), de la
     * build oficial del juego de su clase y estilo ([buildOficial]); el arma, la de esta build si es de otro tipo.
     */
    val equipoCompleto: List<EquipoDeFase> = emptyList(),
    val buildOficial: String? = null,
) {
    /** La fase del equipo completo para [nivel] (si se pasó de todas, la última). */
    fun equipoEn(nivel: Int): EquipoDeFase? = equipoCompleto.firstOrNull { nivel in it.desde..it.hasta }
        ?: equipoCompleto.lastOrNull { nivel > it.hasta } ?: equipoCompleto.firstOrNull()

    data class FaseDeEquipo(val nombre: String, val objetos: List<Int>, val porque: String)
    data class CartaDeBuild(val id: Int, val ranura: String, val porque: String)
    data class Fase(val desde: Int, val hasta: Int, val objetivo: Atributos)
    data class HabilidadDeBuild(val id: Int, val nivel: Int, val nombre: String, val codigo: String)

    /** La fase de [nivel]: la que lo contiene; si se pasó de todas, la última. */
    fun fase(nivel: Int): Fase? = fases.firstOrNull { nivel in it.desde..it.hasta } ?: fases.lastOrNull { nivel > it.hasta } ?: fases.firstOrNull()

    companion object {
        fun leer(o: JSONObject): Build {
            val fases = o.getJSONArray("fases").let { a ->
                (0 until a.length()).map { i ->
                    val f = a.getJSONArray(i)
                    Fase(f.getInt(0), f.getInt(1), Atributos(f.getInt(2), f.getInt(3), f.getInt(4), f.getInt(5), f.getInt(6), f.getInt(7)))
                }
            }
            val hab = o.getJSONArray("skills").let { a ->
                (0 until a.length()).map { i -> a.getJSONArray(i).let { HabilidadDeBuild(it.getInt(0), it.getInt(1), it.optString(2), it.optString(3)) } }
            }
            val camino = o.getJSONArray("caminho").let { a -> (0 until a.length()).map { a.getString(it) } }
            val equipo = o.optJSONArray("equip")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONArray(it) }.map { f ->
                FaseDeEquipo(f.optString(0), f.optJSONArray(1)?.let { x -> (0 until x.length()).map { x.getInt(it) } } ?: emptyList(), f.optString(2)) } } ?: emptyList()
            val cartas = o.optJSONArray("cartas")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONArray(it) }.map { CartaDeBuild(it.optInt(0), it.optString(1), it.optString(2)) } } ?: emptyList()
            fun textos(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
            return Build(o.getString("id"), o.optString("nome"), camino, o.optString("resumo"), fases, hab, equipo, cartas, textos("cuidados"), textos("porque"))
        }
    }
}

/**
 * Una ranura de equipo como la nombran las builds del juego, con su máscara (la del paquete para ponerse algo: 1 casco de
 * abajo, 2 arma, 4 capa, 8 y 128 accesorios, 16 armadura, 32 escudo, 64 calzado, 256 casco de arriba, 512 del medio).
 */
enum class RanuraDeBuild(val clave: String, val mascara: Int, val nombre: String) {
    ARMA("arma", 2, "Arma"), MUNICION("municao", 32768, "Munición"),
    ARRIBA("topo", 256, "Casco de arriba"), MEDIO("meio", 512, "Casco del medio"), ABAJO("baixo", 1, "Casco de abajo"),
    ARMADURA("armadura", 16, "Armadura"), ESCUDO("escudo", 32, "Escudo"), CAPA("capa", 4, "Capa"),
    CALZADO("calcado", 64, "Calzado"), ACCESORIO("acessorio", 136, "Accesorio");

    companion object {
        fun de(clave: String): RanuraDeBuild? = values().firstOrNull { it.clave == clave }
        /** Las dos ranuras de accesorio. */
        const val ACCESORIO_1 = 8
        const val ACCESORIO_2 = 128
    }
}

/** Una pieza de la build en una ranura: la principal y, si no se consigue, sus alternativas (en ese orden). */
data class PiezaDeBuild(val ranura: RanuraDeBuild, val item: Int, val alternativas: List<Int>, val porque: String) {
    val todas: List<Int> get() = listOf(item) + alternativas
}

data class CartaDeRanura(val ranura: RanuraDeBuild, val item: Int, val porque: String)

/** El equipo de una fase de la build (niveles [desde]..[hasta]). */
data class EquipoDeFase(val nombre: String, val desde: Int, val hasta: Int, val piezas: List<PiezaDeBuild>, val cartas: List<CartaDeRanura>)

/** STR, AGI, VIT, INT, DEX, LUK (en ese orden, como los ids 13 a 18 del juego). */
data class Atributos(val str: Int, val agi: Int, val vit: Int, val int: Int, val dex: Int, val luk: Int) {
    fun lista(): List<Int> = listOf(str, agi, vit, int, dex, luk)
    fun con(indice: Int, valor: Int): Atributos {
        val l = lista().toMutableList(); l[indice] = valor
        return Atributos(l[0], l[1], l[2], l[3], l[4], l[5])
    }

    companion object {
        val NOMBRES = listOf("STR", "AGI", "VIT", "INT", "DEX", "LUK")
    }
}

/**
 * Decide qué subir con los puntos libres para seguir una build. Lógica pura: la sesión le pasa lo que
 * el servidor dijo (atributos, puntos, habilidades) y manda lo que esto devuelve, de a uno.
 */
object SeguirBuild {
    /** Costo pre-renovación de subir un atributo de [actual] a actual+1. */
    fun costo(actual: Int): Int = (actual - 1) / 10 + 2

    /**
     * El índice del atributo a subir (0 = STR … 5 = LUK), o null si no hay nada que subir con [puntos].
     * Elige el que más le falta en proporción a su objetivo, entre los que alcanzan los puntos.
     */
    fun siguienteAtributo(build: Build, nivel: Int, actuales: Atributos, puntos: Int, saltar: Set<Int> = emptySet()): Int? {
        val objetivo = build.fase(nivel)?.objetivo ?: return null
        val obj = objetivo.lista()
        val act = actuales.lista()
        return (0 until 6)
            .filter { it !in saltar && act[it] < obj[it] && act[it] < 99 && costo(act[it]) <= puntos }
            .maxByOrNull { (obj[it] - act[it]).toDouble() / obj[it].coerceAtLeast(1) }
    }

    /**
     * La próxima habilidad de la build a subir: la primera, en el orden de la build, que esté en el
     * árbol del personaje ([niveles]: id → nivel actual, solo las que el servidor dice que existen) y
     * no haya llegado a su nivel. [saltar]: las que el servidor no dejó subir en esta sesión.
     */
    fun siguienteHabilidad(build: Build, niveles: Map<Int, Int>, saltar: Set<Int> = emptySet()): Build.HabilidadDeBuild? {
        // En pistola, desbloquear ataques útiles antes de maximizar todas las pasivas.
        // Son etapas, no puntos adicionales: el árbol y los rechazos del servidor siguen mandando.
        val etapas = BuildsPistolero.etapas(build.id).ifEmpty { BuildsClases.etapas(build.id) }
        val porId = build.habilidades.associateBy { it.id }
        val orden = etapas.mapNotNull { (id, meta) -> porId[id]?.let { it.copy(nivel = minOf(meta, it.nivel)) } } + build.habilidades
        return orden.firstOrNull { h -> h.id !in saltar && niveles.containsKey(h.id) && (niveles[h.id] ?: 0) < h.nivel }
    }

    /**
     * La build de su clase que más se parece a cómo tiene repartidos los atributos ahora (coseno entre
     * sus puntos invertidos y el objetivo de la build en su nivel). Null si ninguna build pasa por su clase.
     */
    fun mejorPara(builds: List<Build>, clase: String?, nivel: Int, atributos: Atributos?): Build? {
        clase ?: return null
        val suyas = builds.filter { clase in it.camino }.ifEmpty { return null }
        val a = atributos?.lista()?.map { (it - 1).coerceAtLeast(0).toDouble() } ?: return suyas.first()
        if (a.sum() <= 0) return suyas.first()
        fun coseno(x: List<Double>, y: List<Double>): Double {
            val p = x.zip(y).sumOf { it.first * it.second }
            val n = Math.sqrt(x.sumOf { it * it }) * Math.sqrt(y.sumOf { it * it })
            return if (n == 0.0) 0.0 else p / n
        }
        return suyas.maxBy { b -> b.fase(nivel)?.objetivo?.lista()?.map { (it - 1).coerceAtLeast(0).toDouble() }?.let { coseno(a, it) } ?: -1.0 }
    }

    /** Las builds que sirven para la clase actual (su camino pasa por ella). */
    fun buildsPara(builds: List<Build>, clase: String?): List<Build> =
        if (clase == null) builds else builds.filter { clase in it.camino }.ifEmpty { builds }

    /** Ids de clase del juego → nombre en inglés, como en las builds de la wiki. */
    val CLASES = mapOf(
        0 to "Novice", 1 to "Swordman", 2 to "Mage", 3 to "Archer", 4 to "Acolyte", 5 to "Merchant", 6 to "Thief",
        7 to "Knight", 8 to "Priest", 9 to "Wizard", 10 to "Blacksmith", 11 to "Hunter", 12 to "Assassin",
        14 to "Crusader", 15 to "Monk", 16 to "Sage", 17 to "Rogue", 18 to "Alchemist", 19 to "Bard", 20 to "Dancer",
        23 to "Supernovice", 24 to "Gunslinger", 25 to "Ninja", 4046 to "Taekwon", 4047 to "Star_Gladiator", 4049 to "Soul_Linker",
    )
}
