package roidle.nucleo

import org.json.JSONArray

/**
 * El equipo completo de las builds oficiales del juego (builds.json de su wiki, por herramientas/equipo-de-builds.py): por
 * fase (Inicio, Medio y Final, con sus niveles) qué va en cada ranura, con alternativas, y qué carta en cada una. Las
 * builds de la app solo traían algunas piezas sueltas por fase (las del Pistolero, solo arma y balas): cada una se asocia
 * a la oficial de su clase y estilo y toma de ahí el resto. Si la build de la app usa otro tipo de arma (rifle en vez de
 * revólver, lanza en vez de espada), el arma sale de sus propias fases de equipo.
 */
object BuildsOficiales {
    data class Oficial(val id: String, val clase: String, val nombre: String, val fases: List<EquipoDeFase>)

    fun leer(a: JSONArray?): List<Oficial> {
        a ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { o ->
            val fases = o.optJSONArray("fases")?.let { fs ->
                (0 until fs.length()).mapNotNull { fs.optJSONObject(it) }.map { f ->
                    val piezas = f.optJSONArray("equipo")?.let { e ->
                        (0 until e.length()).mapNotNull { e.optJSONArray(it) }.mapNotNull { p ->
                            val r = RanuraDeBuild.de(p.optString(0)) ?: return@mapNotNull null
                            val alt = p.optJSONArray(2)?.let { x -> (0 until x.length()).map { x.getInt(it) } } ?: emptyList()
                            PiezaDeBuild(r, p.getInt(1), alt, p.optString(3))
                        }
                    } ?: emptyList()
                    val cartas = f.optJSONArray("cartas")?.let { c ->
                        (0 until c.length()).mapNotNull { c.optJSONArray(it) }.mapNotNull { x ->
                            RanuraDeBuild.de(x.optString(0))?.let { r -> CartaDeRanura(r, x.getInt(1), x.optString(2)) }
                        }
                    } ?: emptyList()
                    EquipoDeFase(f.optString("nome"), f.optInt("de", 1), f.optInt("ate", 99), piezas, cartas)
                }
            } ?: emptyList()
            Oficial(o.optString("id"), o.optString("classe"), o.optString("nome"), fases)
        }
    }

    /**
     * La oficial de cada build de la app, por estilo (las que no están: por prefijo y, si no, la primera de su clase). v1.219: la
     * wiki quitó `Rogue/adaga-critico` (el Arruaceiro va a `Rogue/ataque-duplo`) y sumó `Supernovice/magia` y `Ninja/arremesso`
     * (antes el Super Aprendiz mago caía en la de adaga y el Ninja de arremesso en la mágica, por el prefijo).
     */
    private val ASOCIACION = mapOf(
        "cavaleiro-tyr" to "Knight/duas-maos", "cavaleiro-agi" to "Knight/duas-maos", "cavaleiro-lanca" to "Knight/lanca",
        "templario-crux" to "Crusader/fe", "templario-gc" to "Crusader/crux-magnum", "templario-lanca" to "Crusader/fe",
        "bruxo-aoe" to "Wizard/area", "bruxo-jupitel" to "Wizard/area",
        "sabio-bolt" to "Sage/magia", "sabio-suporte" to "Sage/magia",
        "cacador-dex" to "Hunter/arco", "cacador-falcao" to "Hunter/falcao", "cacador-armadilha" to "Hunter/armadilha",
        "sacerdote-batalha" to "Priest/batalha", "sacerdote-critico" to "Priest/batalha",
        "monge-combo" to "Monk/combo",
        "assassino-katar" to "Assassin/laminas-destruidoras", "assassino-critico" to "Assassin/katar-critico",
        "arruaceiro-farm" to "Rogue/ataque-duplo", "arruaceiro-arco" to "Rogue/ataque-duplo",
        "superaprendiz-mago" to "Supernovice/magia", "ninja-arremesso" to "Ninja/arremesso",
        "justiceiro-escopeta" to "Gunslinger/espingarda",
        "taekwon-chutes" to "Star_Gladiator/chutes",
    )
    private val PREFIJOS = listOf(
        "bardo-" to "Bard/instrumento", "odalisca-" to "Dancer/chicote", "sacerdote-" to "Priest/exorcista",
        "justiceiro-" to "Gunslinger/revolver", "alquimista-" to "Alchemist/terror-acido", "ferreiro-" to "Blacksmith/machado",
        "ninja-" to "Ninja/magico", "superaprendiz" to "Supernovice/adaga",
    )

    fun oficialDe(b: Build, oficiales: List<Oficial>): Oficial? {
        val id = ASOCIACION[b.id] ?: PREFIJOS.firstOrNull { b.id.startsWith(it.first) }?.second
        return oficiales.firstOrNull { it.id == id }
            ?: b.camino.asReversed().firstNotNullOfOrNull { c -> oficiales.firstOrNull { it.clase.equals(c, ignoreCase = true) } }
    }

    /** Cada build con el equipo completo de su oficial (las que ya lo traen se quedan como están). */
    fun completar(builds: List<Build>, oficiales: List<Oficial>, objeto: (Int) -> DatosDelJuego.Objeto?): List<Build> {
        if (oficiales.isEmpty()) return builds
        return builds.map { b ->
            if (b.equipoCompleto.isNotEmpty()) return@map b
            val o = oficialDe(b, oficiales) ?: return@map b
            val tipos = tiposDeArma(b, objeto)
            b.copy(equipoCompleto = o.fases.mapIndexed { i, f -> adaptar(f, i, b, tipos, objeto) }, buildOficial = o.id)
        }
    }

    /** Los tipos de arma de la build de la app: los que pide (rifle, instrumento…) o, si no lo dice, los de sus fases de equipo. */
    fun tiposDeArma(b: Build, objeto: (Int) -> DatosDelJuego.Objeto?): Set<String> =
        LecturaCombate.armasPreferidas(b, false).ifEmpty {
            b.equipo.flatMap { it.objetos }.mapNotNull { objeto(it)?.equipo }
                .filter { it.donde and 2 != 0 && it.armaTipo.isNotBlank() }.map { it.armaTipo }.toSet()
        }

    private val RANGO = Regex("(\\d+)\\s*[–-]\\s*(\\d+)")

    /**
     * La fase oficial con el arma de la build de la app si es de otro tipo: la de su fase de equipo que más se cruza con
     * esos niveles (o la del mismo orden, si sus fases no dicen niveles). Sin la munición de la oficial (la elige la app
     * según el arma que lleve).
     */
    private fun adaptar(f: EquipoDeFase, orden: Int, b: Build, tipos: Set<String>, objeto: (Int) -> DatosDelJuego.Objeto?): EquipoDeFase {
        val arma = f.piezas.firstOrNull { it.ranura == RanuraDeBuild.ARMA } ?: return f
        val tipoOficial = objeto(arma.item)?.equipo?.armaTipo
        if (tipos.isEmpty() || tipoOficial in tipos) return f
        fun armas(fe: Build.FaseDeEquipo) = fe.objetos.filter { id -> objeto(id)?.equipo?.let { it.donde and 2 != 0 && it.armaTipo in tipos } == true }
        val conArmas = b.equipo.filter { armas(it).isNotEmpty() }
        val elegida = conArmas.maxByOrNull { fe ->
            RANGO.find(fe.nombre)?.let { m -> (minOf(f.hasta, m.groupValues[2].toInt()) - maxOf(f.desde, m.groupValues[1].toInt())).coerceAtLeast(-1) } ?: -1
        }?.takeIf { fe -> RANGO.find(fe.nombre) != null } ?: conArmas.getOrNull(minOf(orden, conArmas.size - 1))
        val piezas = f.piezas.filter { it.ranura != RanuraDeBuild.ARMA && it.ranura != RanuraDeBuild.MUNICION }.toMutableList()
        elegida?.let { fe ->
            val ids = armas(fe)
            piezas.add(0, PiezaDeBuild(RanuraDeBuild.ARMA, ids.first(), ids.drop(1), fe.porque.ifBlank { "El arma de esta build para estos niveles." }))
        }
        return f.copy(piezas = piezas)
    }
}
