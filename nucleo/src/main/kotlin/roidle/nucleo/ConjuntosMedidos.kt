package roidle.nucleo

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.ceil

/**
 * Los conjuntos enteros de la build de cada personaje, medidos con el motor de caza (v1.368; Angel, a «falta medir los conjuntos enteros con el
 * motor de caza para cada personaje, como ya se hace con las armas»: «Si mide los conjuntos»).
 *
 * Hasta la v1.366 un conjunto se valoraba con lo que vale cada bono ([PesosDeRunas]): cada pieza frente a la que cambia más lo que suma el
 * conjunto. Esos pesos se miden de a un bono y en un solo mapa, y se quedan cortos con lo que un conjunto hace junto. A GrinSluner (Cazador 94,
 * con su Sacerdote) el conjunto que pide su build (Bendición de Odín + Calzado de Fricco + Bufanda de halcón) le sube lo que rinde la caza del
 * grupo un 10 % según el motor, y por los pesos salía peor que su Manto de Vali +5 y sus Botas de Vidar +5: no lo buscaba, y si lo hubiera
 * tenido, no se lo ponía.
 *
 * Qué se mide: el grupo cazando ([CazaEnGrupo.rendimiento]: con quién va, quién recibe los golpes, sus habilidades y la munición de cada mapa)
 * en los mapas de su nivel ([BuildsQueVanJuntas.mapasDelNivel]). Lo que vale cada mapa es la EXP por hora de todos, entera si el riesgo llega
 * a «con pociones», la mitad si es «arriesgado» y nada si mata; cuenta la mitad de los mapas donde mejor le va, como al diseñar las builds
 * ([BuildsQueVanJuntas.tramos]). Así un conjunto vale por lo que pega de más y por lo que aguanta de más: buena parte de lo que sube sale de
 * mapas que con él dejan de matar o de ser arriesgados, y por eso la medida se mueve en escalones (un punto de DEF puede abrir un mapa).
 *
 * Todo se compara con lo mismo ([Medida]): lo que llevaría sin ninguno de los conjuntos que se deciden juntos
 * ([EquipoDeBuild.gruposDeConjuntos]: los que comparten una pieza o un lugar), con lo de fuera de ellos que tiene en la mochila en el lugar de
 * las piezas suyas que ya lleva. Contra eso, lo que lleva ahora ([Medida.actual]), cada conjunto con sus piezas a su refino seguro
 * ([Medida.refinado]: lo que dará cuando lo tenga listo) y, si ya las tiene todas, con las suyas tal como están ([Medida.comoEsta]). Dos que
 * comparten una pieza y caben juntos (el del Broquel de piedra y el del Calzado de Fricco, con la misma Bendición de Odín) se miden también los
 * dos a la vez.
 *
 * Qué decide ([EquipoDeBuild.conjuntosEnteros], [EquipoDeBuild.revisar]): se sale a buscar el que sube [PARA_BUSCAR] o más frente a lo que
 * lleva (y el que ya se busca, o ya tiene una pieza, mientras suba [PARA_PONER]: la medida se mueve con el nivel y con lo que lleva, y no se
 * deja a medias por eso); el que ya tiene entero se lo pone de una vez desde [PARA_PONER] (si le falta refino para llegar, lo refina antes en la
 * mochila); y el que lleva entero no se desarma pieza por pieza mientras no rinda [PARA_DEJAR] menos que lo de su mochila. Un conjunto va
 * entero o no va.
 *
 * Lo medido se guarda por build y personaje ([guardar], [de]), como los pesos ([PesosDeRunas.de]): lo usan la guía, lo que se pone de la
 * mochila, el encaje y la lista de farmeo, que no saben con quién caza (dan con lo suyo por lo que lleva puesto: [loPuesto]). Lo mide el
 * [DirectorDeEquipo] al revisar el equipo de cada uno, cada media hora o cuando cambia lo que lleva. El que solo apoya no se mide (el motor no
 * cuenta sus curas ni sus buffs): sigue con sus pesos.
 */
object ConjuntosMedidos {
    /** Lo que tiene que subir (en %) para salir a buscar un conjunto: son varias piezas, y cada una tarda horas en caer. */
    const val PARA_BUSCAR = 5.0
    /** Lo que tiene que subir para ponerse entero el que ya tiene (y para refinarlo antes, si hace falta), o para terminar el que ya empezó. */
    const val PARA_PONER = 3.0
    /** El que lleva entero se queda mientras no rinda esto menos (en %) que lo de fuera del conjunto que tiene en la mochila. */
    const val PARA_DEJAR = -3.0
    /** La parte de los mapas de su nivel que cuenta: donde mejor le va (como [BuildsQueVanJuntas.Supuestos.parteDeMapas]). */
    const val PARTE_DE_MAPAS = 0.5
    /** Lo que cuenta un mapa «arriesgado». */
    const val PESO_ARRIESGADO = 0.5
    /** Con lo mismo puesto se vuelve a medir cada media hora (el motor aprende de lo medido cazando). */
    private const val VIGENCIA_MS = 30 * 60_000L
    /** De cuántos personajes se guarda lo medido por build. */
    private const val GUARDADAS = 6
    /** Hasta cuántos niveles de distancia sirve una medida de la misma build y clase (al subir de nivel, hasta que se mida de nuevo). */
    private const val NIVELES_CERCA = 3

    /**
     * Lo que rinde un conjunto entero (o dos que van juntos), en % frente a lo que llevaría sin ninguno de los de su grupo. [refinado]: con cada
     * pieza a [refinos] (la suya, si tiene más; si no, hasta donde sube sin riesgo: [ArmaQueCae.refinoSeguro]); [comoEsta]: con las suyas tal
     * como están (null si al medir le faltaba alguna); [actual]: lo que lleva ahora (el mismo para todos los de su grupo); [copias]: las copias
     * que tenía de sus piezas al medir, con su refino ([EquipoDeBuild.Candidato.copias]); [mapas]: cuántos mapas cuentan; [grupo]: se midió con
     * su grupo (no él solo); [buscado]: ya lo venía buscando (lo pone el [DirectorDeEquipo] con lo que eligió la vez anterior): lo que ya se busca
     * no se suelta ni se cambia por otro porque la medida se mueva un poco ([EquipoDeBuild.conjuntosEnteros]).
     */
    data class Medida(val refinado: Double, val comoEsta: Double?, val actual: Double, val refinos: Map<Int, Int>, val copias: Map<Int, Int>,
                      val mapas: Int, val grupo: Boolean, val buscado: Boolean = false)

    /** Lo medido para una build, del más nuevo al más viejo (cada registro, de un personaje), por conjunto ([EquipoDeBuild.Candidato.clave]). */
    class Medidos internal constructor(private val registros: List<Map<List<Int>, Medida>>) {
        /** Lo que se acaba de medir de un personaje. */
        constructor(medidas: Map<List<Int>, Medida>) : this(listOf(medidas))

        /**
         * Lo medido de ese conjunto con las mismas copias que tiene ahora ([copias]: pieza → refino); null si no se midió así (le cayó o refinó
         * una pieza después, o lo medido es de otro personaje con la misma build). Lo que se pone o se quita se decide solo con esta.
         */
        fun exacta(clave: List<Int>, copias: Map<Int, Int>): Medida? = registros.firstNotNullOfOrNull { it[clave]?.takeIf { m -> m.copias == copias } }

        /** [exacta] o, si no hay, lo último que se midió de ese conjunto: para seguir buscándolo mientras se mide de nuevo. */
        fun ultima(clave: List<Int>, copias: Map<Int, Int>? = null): Medida? =
            copias?.let { exacta(clave, it) } ?: registros.firstNotNullOfOrNull { it[clave] }
    }

    private class Guardado(val nombre: String, val clase: String?, val nivel: Int, val cuando: Long, val medidas: Map<List<Int>, Medida>,
                           /** Lo que llevaba puesto al guardarlo ([loPuesto]); null si no se dijo. */
                           val puesto: List<Triple<Int, Int, Long>>?)

    /**
     * Lo que lleva puesto, con su refino y su lugar (sin la munición, que cambia con el mapa). Con eso se reconoce lo medido de un personaje entre
     * los que usan su misma build ([de]), y cambia con qué se midió ([clave]).
     */
    internal fun loPuesto(mochila: List<EnMochila>): List<Triple<Int, Int, Long>> =
        mochila.filter { it.equipado && it.puesto and Municion.RANURA.toLong() == 0L }.map { Triple(it.itemId, it.refino, it.puesto) }
            .sortedWith(compareBy({ it.third }, { it.first }, { it.second }))

    private val porBuild = ConcurrentHashMap<String, List<Guardado>>()
    private val porNombre = ConcurrentHashMap<String, Triple<String, Long, Map<List<Int>, Medida>?>>()

    /**
     * Lo medido para [build] con esa [clase] y ese [nivel] (o cerca, hasta [NIVELES_CERCA]: al subir de nivel sirve lo anterior hasta que se mida
     * de nuevo), primero lo del nivel más cercano y más nuevo. null: todavía no se revisó a nadie así (los primeros minutos después de abrir la
     * app). Sin nada dentro: se revisó y no hay nada medido (el que solo apoya, o sin conjuntos que pueda llevar).
     *
     * [mochila]: la de quien pregunta. Si alguno se guardó llevando puesto exactamente eso ([loPuesto]), es él, y vale solo lo suyo: dos
     * personajes con la misma build no se leen lo del otro (uno que caza con su Sacerdote y otro solo, o uno que solo apoya, que no se mide).
     * Si ninguno (acaba de cambiarse algo y todavía no se midió de nuevo), lo de todos, como sin [mochila].
     */
    fun de(build: String?, clase: String?, nivel: Int, mochila: List<EnMochila>? = null): Medidos? {
        build ?: return null
        val suyos = porBuild[build]?.filter { it.clase == clase && abs(it.nivel - nivel) <= NIVELES_CERCA }?.takeIf { it.isNotEmpty() } ?: return null
        mochila?.let { loPuesto(it) }?.let { puesto -> suyos.filter { it.puesto == puesto }.maxByOrNull { it.cuando } }?.let { return Medidos(it.medidas) }
        return Medidos(suyos.sortedWith(compareBy<Guardado> { abs(it.nivel - nivel) }.thenByDescending { it.cuando }).map { it.medidas })
    }

    /** Lo último guardado de [nombre] con esa build (con lo que venía buscando: [Medida.buscado]); null si no hay. */
    fun deNombre(build: String?, nombre: String): Map<List<Int>, Medida>? = build?.let { b -> porBuild[b]?.firstOrNull { it.nombre == nombre }?.medidas }

    /** Guarda lo medido de [nombre] (en lugar de lo suyo de antes). [mochila]: la suya, para reconocerlo por lo que lleva puesto ([de]). */
    fun guardar(build: String?, nombre: String, clase: String?, nivel: Int, medidas: Map<List<Int>, Medida>, ahora: Long = System.currentTimeMillis(),
                mochila: List<EnMochila>? = null) {
        build ?: return
        val suyo = Guardado(nombre, clase, nivel, ahora, medidas, mochila?.let { loPuesto(it) })
        porBuild.compute(build) { _, l -> (listOf(suyo) + l.orEmpty().filter { it.nombre != nombre }).take(GUARDADAS) }
    }

    fun olvidar() { porBuild.clear(); porNombre.clear(); conQuienes.clear() }

    /** Con quiénes se midió a cada uno la última vez, y cuándo se lo vio por última vez con todos ellos. */
    private val conQuienes = ConcurrentHashMap<String, Pair<Set<String>, Long>>()

    /**
     * [medir] para [nombre], que caza con [companeros] (él incluido), guardado media hora mientras no cambie [clave] ([clave]).
     *
     * Si ahora caza con menos de los que se midió (uno fue a la tienda, reconecta, está en su prueba), vale lo medido con todos hasta media hora
     * después de la última vez que se los vio juntos. Con menos gente la medida es otra (a GrinSluner el conjunto le sube un 10 % con su
     * Sacerdote y un 2 % solo): medir en cada ausencia haría que dejara de buscar el conjunto y volviera a buscarlo al rato.
     */
    fun medirGuardado(nombre: String, clave: String, companeros: Set<String>, ahora: Long = System.currentTimeMillis(),
                      medir: () -> Map<List<Int>, Medida>?): Map<List<Int>, Medida>? {
        val guardado = porNombre[nombre]
        val antes = conQuienes[nombre]
        if (guardado != null && antes != null && companeros != antes.first && antes.first.containsAll(companeros) && ahora - antes.second < VIGENCIA_MS)
            return guardado.third
        if (guardado != null && guardado.first == clave && ahora - guardado.second < VIGENCIA_MS) {
            conQuienes[nombre] = companeros to ahora
            return guardado.third
        }
        return medir().also { porNombre[nombre] = Triple(clave, ahora, it); conQuienes[nombre] = companeros to ahora }
    }

    /**
     * Con qué se midió (para no medir de nuevo si nada cambió): su build, su nivel y su clase, lo que lleva puesto con su refino (sin la munición,
     * que cambia con el mapa), las piezas de conjuntos que tiene en la mochila con el suyo, con quiénes caza, sus ataques y lo que ignora su bot.
     * Su SP máximo no: sube y baja con los buffs (la Bendición le da INT), y medir de nuevo por eso mueve la medida sin que nada haya cambiado.
     */
    fun clave(quien: String, grupo: List<CazaEnGrupo.Miembro>, build: Build?, clase: String?, datos: DatosDelJuego, evitar: Set<Int>): String {
        val yo = grupo.firstOrNull { it.nombre == quien }
        val mochila = yo?.mochila.orEmpty()
        return listOf(build?.id, yo?.yo?.nivel, clase,
            loPuesto(mochila),
            mochila.filter { !it.equipado && it.cantidad > 0 && it.itemId in datos.piezasDeConjuntos }.map { it.itemId to it.refino }.sortedBy { it.first },
            grupo.map { Triple(it.nombre, it.yo.nivel, it.ataca) }, yo?.habilidades?.map { it.id }?.sorted(), evitar.sorted()).joinToString("|")
    }

    /**
     * Él y lo que lleva: lo puesto, en [mochila] (con cada pieza marcada donde va). [resto]: lo que la DEF de su equipo tiene de más o de menos
     * que el entero de [Luchador.defEquipo] (cada refino de armadura da 0,7, y el total se redondea).
     */
    internal class Puesto(val yo: Luchador, val mochila: List<EnMochila>, private val resto: Double) {
        /**
         * Con [pieza] puesta en su lugar (lo que había ahí queda en la mochila); null si no se la puede poner. La DEF, exacta: la proyección de
         * una pieza ([Proyeccion.conPiezaPropia]) trunca al quitar la que sale y al sumar el refino de la que entra, y con las tres piezas de un
         * conjunto seguidas quedaban hasta 3 puntos menos que con el conjunto puesto de verdad, que al que recibe los golpes le cambian en qué
         * mapas aguanta.
         */
        fun con(pieza: EnMochila, datos: DatosDelJuego, spMax: Int): Puesto? {
            val e = datos.objeto(pieza.itemId)?.equipo ?: return null
            val l = Proyeccion.conPiezaPropia(yo, mochila, pieza, datos, 0, spMax) ?: return null
            val sale = Proyeccion.quita(mochila, e.donde).sumOf { Proyeccion.defDe(it, datos) }
            val runas = Runas.bono(pieza.runas, "def")
            val refino = if (e.grupo == "Armor") pieza.refino * 0.7 else 0.0
            // Lo que la proyección contó de las piezas, y lo que es: el resto (sus cartas, lo del conjunto) lo deja como lo contó.
            val contado = (yo.defEquipo - sale + e.def + runas).toInt().coerceAtLeast(0) - yo.defEquipo + refino.toInt()
            val exacta = l.defEquipo - contado + resto + (e.def + runas + refino - sale)
            val def = Math.round(exacta).toInt().coerceAtLeast(0)
            val queda = mochila.filter { it.indice != pieza.indice || it.itemId != pieza.itemId }
                .map { if (it.equipado && it.puesto.toInt() and e.donde != 0) it.copy(puesto = 0L) else it }
            return Puesto(l.copy(defEquipo = def), queda + pieza.copy(puesto = e.donde.toLong()), exacta - def)
        }

        /** Lo que lleva, para no medir dos veces lo mismo. */
        fun firma(): List<Triple<Int, Int, Long>> = mochila.filter { it.equipado }.map { Triple(it.itemId, it.refino, it.puesto) }.sortedWith(compareBy({ it.third }, { it.first }))

        companion object {
            fun de(yo: Luchador, mochila: List<EnMochila>, datos: DatosDelJuego): Puesto {
                val suma = mochila.filter { it.equipado && it.puesto and 2L == 0L }.sumOf { Proyeccion.defDe(it, datos) }
                return Puesto(yo, mochila, suma - Math.round(suma))
            }
        }
    }

    /**
     * Lo que vale cazar con [grupo] en [mapas]: la EXP por hora de todos en cada uno según su riesgo, y el promedio de la parte donde mejor le va
     * ([PARTE_DE_MAPAS]). null si en ninguno se puede cazar.
     */
    internal fun valor(grupo: List<CazaEnGrupo.Miembro>, mapas: List<String>, datos: DatosDelJuego, evitar: Set<Int>): Double? {
        val valores = mapas.map { m ->
            val r = CazaEnGrupo.rendimiento(m, grupo, datos, null, true, 1.0, evitar) ?: return@map 0.0
            val exp = r.expHora.values.sum()
            when {
                r.riesgo.orden <= Riesgo.POCIONES.orden -> exp
                r.riesgo == Riesgo.ARRIESGADO -> exp * PESO_ARRIESGADO
                else -> 0.0
            }
        }
        if (valores.isEmpty()) return null
        val n = ceil(valores.size * PARTE_DE_MAPAS - 1e-9).toInt().coerceIn(1, valores.size)
        return valores.sortedDescending().take(n).average().takeIf { it > 0 }
    }

    /**
     * Mide los conjuntos enteros de la build de [quien], uno de [grupo] (con quiénes caza, él incluido, con su mochila: [CazaEnGrupo.Miembro];
     * uno solo si caza solo). Por conjunto ([EquipoDeBuild.Candidato.clave]); vacío si no tiene conjuntos que medir; null si no se puede medir (no
     * está en [grupo], no se sabe su mochila o solo apoya). [perfil]: lo que vale cada bono para él, para elegir lo de fuera del conjunto que
     * llevaría en el lugar de una pieza que ya lleva puesta.
     */
    fun medir(quien: String, grupo: List<CazaEnGrupo.Miembro>, build: Build?, clase: String?, datos: DatosDelJuego,
              evitar: Set<Int> = emptySet(), perfil: PerfilDeRunas? = null): Map<List<Int>, Medida>? {
        build ?: return null
        val yo = grupo.firstOrNull { it.nombre == quien }?.takeIf { it.ataca } ?: return null
        val mochila = yo.mochila ?: return null
        val porMedir = EquipoDeBuild.conjuntosPorMedir(build, yo.yo.nivel, clase, mochila, datos, perfil)
        if (porMedir.isEmpty()) return emptyMap()
        // Los mapas del que menos nivel tiene: el mapa tiene que abrirles a todos.
        val mapas = BuildsQueVanJuntas.mapasDelNivel(grupo.minOf { it.yo.nivel }, datos)
        if (mapas.isEmpty()) return emptyMap()
        return MotorDeCaza.aparte {
            val ahora = Puesto.de(yo.yo, mochila, datos)
            val valores = HashMap<List<Triple<Int, Int, Long>>, Double?>()
            fun valorDe(p: Puesto): Double? = valores.getOrPut(p.firma()) {
                valor(grupo.map { if (it.nombre == quien) it.copy(yo = p.yo, mochila = p.mochila) else it }, mapas, datos, evitar) }
            val n = ceil(mapas.size * PARTE_DE_MAPAS - 1e-9).toInt().coerceIn(1, mapas.size)
            val sale = HashMap<List<Int>, Medida>()
            for (g in porMedir) {
                // Sin ninguno de los del grupo: en el lugar de cada pieza suya que lleva puesta, lo que más le vale de fuera que tiene en la mochila.
                var sin: Puesto? = ahora
                for (otra in g.otras) sin = sin?.con(otra, datos, yo.spMax)
                val base = sin?.let { valorDe(it) } ?: continue
                val actual = ((valorDe(ahora) ?: 0.0) / base - 1) * 100
                for (c in g.candidatos) {
                    // Entero: cada pieza a su refino seguro (la suya, si tiene más) y, si las tiene todas, tal como están.
                    val refinos = c.piezas.associate { p ->
                        p.id to maxOf(p.suya?.refino ?: 0, datos.objeto(p.id)?.equipo?.let { ArmaQueCae.refinoSeguro(it, p.id, datos) } ?: 0) }
                    fun entero(refinoDe: (EquipoDeBuild.PiezaDeConjunto) -> Int): Double? {
                        var con: Puesto? = ahora
                        c.piezas.forEachIndexed { i, p ->
                            val refino = refinoDe(p)
                            // La que ya lleva así no se toca; la suya de la mochila (o puesta con menos refino), con ese refino; la que le falta, nueva.
                            if (p.suya?.equipado == true && p.suya.refino == refino) return@forEachIndexed
                            con = con?.con(p.suya?.copy(refino = refino) ?: EnMochila(-1 - i, p.id, 5, 1, 0L, refino), datos, yo.spMax)
                        }
                        return con?.let { ((valorDe(it) ?: 0.0) / base - 1) * 100 }
                    }
                    val refinado = entero { refinos.getValue(it.id) } ?: continue
                    val comoEsta = if (c.completo) entero { it.suya!!.refino } else null
                    sale[c.clave] = Medida(refinado, comoEsta, actual, refinos, c.copias(), n, grupo.size > 1)
                }
            }
            sale
        }
    }

    /**
     * «entero, con sus piezas a +4 (pasos seguros), sube lo que rinde la caza del grupo un 10 % frente a lo que llevas, medido con el motor de
     * caza en 9 mapas de su nivel», para la lista de farmeo. [sube]: en %, frente [frente] («a lo que llevas», «al que ya tienes entero»);
     * [varios]: son dos conjuntos que van juntos.
     */
    fun razon(m: Medida, sube: Double, varios: Boolean = false, frente: String = "a lo que llevas"): String {
        val refinos = m.refinos.values.filter { it > 0 }.distinct()
        val refinadas = when {
            refinos.isEmpty() -> ""
            refinos.size == 1 -> ", con sus piezas a +${refinos.single()} (pasos seguros),"
            else -> ", con sus piezas refinadas con pasos seguros,"
        }
        return (if (varios) "enteros" else "entero") + refinadas + " ${sube(sube, m.grupo, varios)} frente $frente, medido con el motor de caza en ${m.mapas} " +
            "mapas de su nivel"
    }

    /**
     * «sube lo que rinde la caza del grupo un 10 %»: la EXP por hora de todos en los mapas de su nivel, contando menos los arriesgados y nada los
     * que matan ([valor]); no es solo la EXP por hora del mapa donde está.
     */
    fun sube(pct: Double, grupo: Boolean, varios: Boolean = false): String =
        "${if (varios) "suben" else "sube"} lo que rinde la caza ${if (grupo) "del grupo " else ""}un ${"%.0f".format(pct)} %"
}
