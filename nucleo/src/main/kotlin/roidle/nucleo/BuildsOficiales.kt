package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * Las builds oficiales del juego (builds.json de su wiki, por herramientas/equipo-de-builds.py). Dos usos:
 * - Las de la app toman de ellas el equipo que no traen ([completar]). Por fase (Inicio, Medio y Final, con sus niveles) qué va en cada ranura, con
 *   alternativas, y qué carta en cada una. Las builds de la app solo traían algunas piezas sueltas por fase (las del Pistolero, solo arma y balas):
 *   cada una se asocia a la oficial de su clase y estilo y toma de ahí el resto. Si la build de la app usa otro tipo de arma (rifle en vez de
 *   revólver, lanza en vez de espada), el arma sale de sus propias fases de equipo.
 * - Enteras, para seguirlas ([builds], v1.385).
 */
object BuildsOficiales {
    data class Oficial(val id: String, val clase: String, val nombre: String, val fases: List<EquipoDeFase>)

    fun leer(a: JSONArray?): List<Oficial> {
        a ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { o ->
            Oficial(o.optString("id"), o.optString("classe"), o.optString("nome"), equipoDe(o))
        }
    }

    /** El equipo por fase de una entrada de `buildsOficiales`. */
    private fun equipoDe(o: JSONObject): List<EquipoDeFase> =
            o.optJSONArray("fases")?.let { fs ->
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

    /** [b] con la segunda arma de sus fases en su lugar ([DosArmas.separar]). */
    fun conDosArmas(b: Build, objeto: (Int) -> DatosDelJuego.Objeto?): Build =
        b.copy(equipoCompleto = b.equipoCompleto.map { DosArmas.separar(it, objeto) }, trascendida = b.trascendida?.let { conDosArmas(it, objeto) })

    /**
     * Las builds oficiales enteras, para seguirlas como las de la app (v1.385; Angel: «actualices las builds oficiales ya que hay unas trascendidas también
     * oficiales etc, no ocupas medirlas, son las oficiales»): los atributos de cada nivel, las habilidades en el orden en que la app las aprende y el
     * equipo de cada fase, como los da la wiki. [habilidades]: el nombre de cada una en el juego en español (juego.json › nombresHabilidades).
     *
     * Las que empiezan en el renacimiento («Sniper/arco», «Assassin_Cross/duas-adagas») necesitan otra hasta el primer 99: su parte de antes es la oficial
     * de su clase del mismo estilo («Hunter/arco») o, si no hay, la que el juego recomienda («Assassin/katar-critico»). Y la del mismo estilo sigue con
     * ella al renacer. Las demás valen también después, sin cambiar nada: la wiki dice en la página de cada trascendida sin builds propias que usa las de
     * su clase de antes («Paladín usa las builds de Cruzado: el mismo árbol de habilidades y las mismas armas, con más puntos»), y así las sigue la app
     * (Angel: «después de la transición hay una más para el caballero que es paladín»).
     */
    fun builds(a: JSONArray?, habilidades: Map<Int, String> = emptyMap()): List<Build> {
        a ?: return emptyList()
        val todas = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { try { entera(it, habilidades) } catch (e: Exception) { null } }
        fun trascendida(b: Build) = b.camino.any { Trascendidas.es(it) }
        fun clase(b: Build) = Trascendidas.base(b.guiaOficial!!.clase)
        fun estilo(b: Build) = b.id.substringAfter('/')
        val normales = todas.filterNot(::trascendida)
        /** La parte que sigue [base] al renacer: lo de [t], con el camino de siempre (el renacimiento lo suma [Trascendidas.camino]). */
        fun parte(t: Build, base: Build) = t.copy(id = base.id, camino = base.camino, trascendida = null)
        return todas.mapNotNull { b ->
            if (!trascendida(b)) todas.firstOrNull { trascendida(it) && clase(it) == clase(b) && estilo(it) == estilo(b) }?.let { b.copy(trascendida = parte(it, b)) } ?: b
            else {
                val deSuClase = normales.filter { clase(it) == clase(b) }
                val antes = deSuClase.firstOrNull { estilo(it) == estilo(b) } ?: deSuClase.firstOrNull { it.guiaOficial!!.recomendada } ?: deSuClase.firstOrNull()
                antes?.copy(id = b.id, nombre = b.nombre, resumen = "Empieza al renacer: hasta entonces sigue la oficial «${antes.nombre}». ${b.resumen}")
                    ?.let { it.copy(trascendida = parte(b, it)) }
            }
        }
    }

    /** Los puntos de habilidad de cada clase al cambiar en el nivel 40, como hace la app, y en la última con su nivel al máximo. */
    private const val PUNTOS_DE_LA_PRIMERA = 39
    private const val PUNTOS_DE_LA_SEGUNDA = 49
    private const val PUNTOS_DE_LA_TRASCENDIDA = 69
    private const val PUNTOS_DEL_SUPERPRINCIPIANTE = 98

    /**
     * De [SeguirBuild.ordenDeAprendizaje], cuántos pasos del final no caben enteros en sus puntos de habilidad (v1.385). La wiki da la primera clase con
     * los 49 puntos del nivel de clase 50 y dice hasta dónde llega quien cambia en el 40, como hace la app: lo demás queda para el final, por si sobran
     * (al renacer sobran). 0 en las de la app, que ya van con los puntos justos, y en la que espera al 50 ([GuiaOficial.cambiaEn]).
     */
    fun siSobran(b: Build): Int {
        val guia = b.guiaOficial ?: return 0
        val hay = when {
            b.camino.size > 2 -> (guia.cambiaEn?.minus(1) ?: PUNTOS_DE_LA_PRIMERA) + if (Trascendidas.es(guia.clase)) PUNTOS_DE_LA_TRASCENDIDA else PUNTOS_DE_LA_SEGUNDA
            b.camino.last() == "Supernovice" -> PUNTOS_DEL_SUPERPRINCIPIANTE
            else -> PUNTOS_DE_LA_TRASCENDIDA
        }
        val pasos = SeguirBuild.ordenDeAprendizaje(b)
        val niveles = HashMap<Int, Int>()
        var usados = 0
        for ((i, paso) in pasos.withIndex()) {
            val (h, nivel) = paso
            // La básica del Principiante se sube con los puntos de Principiante, y las de misión no gastan.
            if (h.id != BASICA && guia.mision(h.id) == null) usados += nivel - (niveles[h.id] ?: 0)
            niveles[h.id] = nivel
            if (usados > hay) return pasos.size - i
        }
        return 0
    }

    private const val BASICA = 1

    /** Una entrada de `buildsOficiales` como build: `marcos`, los atributos al llegar a cada nivel; `orden`, cada paso de habilidad. */
    private fun entera(o: JSONObject, habilidades: Map<Int, String>): Build {
        fun <T> lista(x: JSONArray?, de: (JSONArray, Int) -> T): List<T> = x?.let { a -> (0 until a.length()).map { de(a, it) } } ?: emptyList()
        fun textos(k: String) = lista(o.optJSONArray(k)) { a, i -> a.optString(i) }
        val marcos = lista(o.getJSONArray("marcos")) { a, i -> a.getJSONArray(i) }
        val fases = marcos.mapIndexed { i, m ->
            Build.Fase(if (i == 0) 1 else marcos[i - 1].getInt(0) + 1, m.getInt(0),
                Atributos(m.getInt(1), m.getInt(2), m.getInt(3), m.getInt(4), m.getInt(5), m.getInt(6)))
        }
        val codigos = HashMap<Int, String>()
        val tramos = lista(o.optJSONArray("fases")) { a, i -> a.getJSONObject(i) }.map { f ->
            GuiaOficial.FaseOficial(f.optString("nome"), f.optInt("de", 1), f.optInt("ate", 99), f.optString("clase"), f.optString("objetivo"),
                lista(f.optJSONArray("habilidades")) { a, i -> a.getJSONArray(i) }.map { h ->
                    codigos[h.getInt(0)] = h.optString(2)
                    GuiaOficial.PasoOficial(h.getInt(0), h.getInt(1), h.optString(3), h.optJSONArray(4)?.let { it.getInt(0) to it.getInt(1) })
                })
        }
        val orden = lista(o.getJSONArray("orden")) { a, i -> a.getJSONArray(i).let { it.getInt(0) to it.getInt(1) } }
        val hasta = orden.groupBy({ it.first }, { it.second }).mapValues { (_, l) -> l.max() }
        val equipo = equipoDe(o)
        val guia = GuiaOficial(o.getString("id"), o.optString("nome"), o.optString("classe"), o.optBoolean("recomendada"), o.optString("dificultad"),
            o.optString("costo"), textos("papel"), textos("aFavor"), textos("enContra"), o.optString("atributos"), tramos, o.optInt("cambiaEn").takeIf { it > 0 })
        return Build(guia.id, guia.nombre, lista(o.getJSONArray("camino")) { a, i -> a.getString(i) }, o.optString("resumen"), fases,
            orden.map { it.first }.distinct().map { id -> Build.HabilidadDeBuild(id, hasta.getValue(id), habilidades[id].orEmpty(), codigos[id].orEmpty()) },
            Build.porFase(equipo), Build.cartasDe(equipo), guia.enContra, guia.aFavor, equipo, guia.id, etapas = orden, guiaOficial = guia)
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
