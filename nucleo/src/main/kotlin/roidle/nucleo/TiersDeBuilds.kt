package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import roidle.nucleo.BuildsQueVanJuntas.General
import roidle.nucleo.BuildsQueVanJuntas.Supuestos
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Los tiers de las builds (v1.298; Angel: «Lleva los tiers a la pestaña de builds de la app»): los mismos de la guía «Qué build escoger»,
 * de SSS a F, en tres columnas.
 *
 * - **Sola:** las horas hasta el 99 cazando sola en los mapas de su nivel ([BuildsQueVanJuntas.general]); 100 puntos = la más rápida.
 *   También por etapas ([ETAPAS]).
 * - **En pareja:** la mejor pareja que la tiene, frente a la mejor pareja de todas.
 * - **En grupo:** cuánto suma al entrar en los 100 mejores grupos de 2, 3 y 4 que no tienen ninguna de su clase (para grupos de 3, 4 y 5),
 *   con 100 = la que más suma. Las que bajan al grupo (solo apoyan y no pegan, o pegan poco), F.
 *
 * Cortes: SSS desde 90 puntos, SS 75, S 60, A 45, B 30, C 15, D lo demás; F, en algún tramo de niveles no le queda ningún mapa (o, en grupo,
 * baja al grupo). Calcularlos tarda unos minutos (todas las parejas y los tríos), así que la app los lleva hechos en
 * `tiers-de-builds.json`: `gradle -p nucleo tiersDeBuilds` los rehace ([calcular]); [diferencias] dice si quedaron de otros datos.
 *
 * v1.300 (Angel: «Haz todas las correcciones y entrégame las mejores combinaciones»): la medida cuenta la mitad de los mapas donde mejor le
 * va y la munición de cada mapa ([BuildsQueVanJuntas.Supuestos]); cada tier se calcula también con las [Supuestos.VARIANTES] (el riesgo un
 * paso menor, lo arriesgado a la cuarta parte, el equipo hasta +4): es **firme** si con ninguna cambia más de un tier ([DeBuild.firme]). Y
 * se guardan las mejores combinaciones: las [PAREJAS] mejores parejas y los [GRUPOS] mejores grupos de 3, 4 y 5, con sus puntos en cada
 * variante ([Combinacion]).
 */
object TiersDeBuilds {
    const val RECURSO = "/roidle/nucleo/tiers-de-builds.json"
    /** Las etapas del tier sola: del 10 al 48, del 49 al 79 y del 80 al 99 (empiezan en tramos de [BuildsQueVanJuntas.NIVELES]). */
    val ETAPAS = listOf(10 to 48, 49 to 79, 80 to 99)
    /** Los tamaños de grupo del tier en grupo. */
    val TAMANOS = listOf(3, 4, 5)
    /** Cuántos grupos de un tamaño menos se miran para el aporte. */
    const val MIRADOS = 100
    /** Los mejores tríos que pasan a grupos de 4 (con cada build), y los mejores de 4 a grupos de 5. */
    const val TRIOS_A_CUATRO = 600
    const val CUATRO_A_CINCO = 400
    /** Las mejores combinaciones que se guardan (v1.300): parejas, y grupos de cada tamaño de [TAMANOS]. */
    const val PAREJAS = 15
    const val GRUPOS = 10
    /** Los tiers, de mejor a peor. */
    val ORDEN = listOf("SSS", "SS", "S", "A", "B", "C", "D", "F")

    data class Tier(val tier: String, val puntos: Int)
    /** Un grupo (ids de sus builds, en orden), sus horas al 99 y sus puntos frente al mejor de su tamaño. */
    data class Grupo(val builds: List<String>, val horas: Double, val puntos: Int, val aguanta: Double)
    /** Los tiers de una build con una de las [Supuestos.VARIANTES] (v1.300). */
    data class Variante(val sola: Tier, val pareja: Tier, val grupo: Tier)

    /** Una de las mejores combinaciones (v1.300): el grupo y sus puntos con cada variante, frente al mejor de su tamaño con ella. */
    data class Combinacion(val grupo: Grupo, val variantes: List<Int>) {
        val tier: String get() = tierDe(grupo.puntos.toDouble())
        /** Con ninguna variante cambia más de un tier. */
        val firme: Boolean get() = variantes.all { pasos(tier, tierDe(it.toDouble())) <= 1 }

        /** El mejor y el peor tier, con la medida de la app y con sus variantes. */
        fun rango(): Pair<String, String> {
            val ts = listOf(tier) + variantes.map { tierDe(it.toDouble()) }
            return ts.minBy { ORDEN.indexOf(it) } to ts.maxBy { ORDEN.indexOf(it) }
        }
    }

    data class DeBuild(
        val id: String,
        val sola: Tier,
        val horas: Double,
        val aguanta: Double,
        val sinMapa: Int,
        /** Un tier por [ETAPAS] (sola). */
        val etapas: List<Tier>,
        val pareja: Tier,
        /** La mejor pareja que la tiene. */
        val mejorPareja: Grupo,
        val grupo: Tier,
        /** Cuánto más rápido suben los mejores grupos de cada tamaño al sumarla (0,4 = un 40 %; negativo, más lento). */
        val aporte: Map<Int, Double>,
        /** El mejor grupo de cada tamaño de [TAMANOS] que la tiene. */
        val mejores: Map<Int, Grupo>,
        /** Sus tiers con cada una de las [Supuestos.VARIANTES] (v1.300), en su orden. */
        val variantes: List<Variante> = emptyList(),
    ) {
        /** El tier de la columna [i]: 0 sola, 1 en pareja, 2 en grupo. */
        fun columna(i: Int): Tier = when (i) { 0 -> sola; 1 -> pareja; else -> grupo }

        private fun columna(v: Variante, i: Int): Tier = when (i) { 0 -> v.sola; 1 -> v.pareja; else -> v.grupo }

        /** Los tiers de la columna [i] con cada variante. */
        fun conVariantes(i: Int): List<Tier> = variantes.map { columna(it, i) }

        /** Firme en la columna [i] (v1.300): con ninguna variante cambia más de un tier. */
        fun firme(i: Int): Boolean = conVariantes(i).all { pasos(columna(i).tier, it.tier) <= 1 }

        /** El mejor y el peor tier de la columna [i], con la medida de la app y con sus variantes. */
        fun rango(i: Int): Pair<String, String> {
            val ts = listOf(columna(i).tier) + conVariantes(i).map { it.tier }
            return ts.minBy { ORDEN.indexOf(it) } to ts.maxBy { ORDEN.indexOf(it) }
        }
    }

    /**
     * Los tiers de todas las builds. [variantes]: los nombres de las [Supuestos.VARIANTES] con que se calcularon (v1.300); [parejas] y
     * [grupos] (por tamaño): las mejores combinaciones, de la mejor a la peor.
     */
    class Tabla(val builds: Map<String, DeBuild>, val motor: String, val variantes: List<String> = emptyList(),
                val parejas: List<Combinacion> = emptyList(), val grupos: Map<Int, List<Combinacion>> = emptyMap()) {
        operator fun get(id: String?): DeBuild? = id?.let { builds[it] }
    }

    /** Los tiers que lleva la app (null si falta el recurso o no se entiende). */
    val tabla: Tabla? by lazy {
        val t = TiersDeBuilds::class.java.getResourceAsStream(RECURSO)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: return@lazy null
        runCatching { leer(t) }.getOrNull()
    }

    /** El tier de [p] puntos como en la guía: SSS desde 90… D por encima de 0; F con 0 o menos. */
    fun tierDe(p: Double): String = if (p <= 0.0) "F" else BuildsQueVanJuntas.TIERS.firstOrNull { p >= it.first }?.second ?: "D"

    /** Cuántos tiers hay de [a] a [b] (de SSS a F, 7). */
    fun pasos(a: String, b: String): Int = abs(ORDEN.indexOf(a) - ORDEN.indexOf(b))

    /** Las builds que se miden: las que la app puede armar a cada nivel (con su camino y su equipo completo). */
    fun medibles(d: DatosDelJuego): List<Build> = d.builds.filter { it.camino.isNotEmpty() && it.equipoCompleto.isNotEmpty() }

    // ── Leer y escribir ───────────────────────────────────────────────────────────────────────────────────────────────────

    fun leer(texto: String): Tabla {
        val o = JSONObject(texto)
        val bs = o.getJSONObject("builds")
        fun tier(a: JSONArray) = Tier(a.getString(0), a.getInt(1))
        fun grupo(g: JSONObject) = Grupo(g.getJSONArray("builds").let { a -> List(a.length()) { a.getString(it) } }, g.getDouble("horas"),
            g.getInt("puntos"), g.optDouble("aguanta", 0.0))
        fun combinacion(g: JSONObject) = Combinacion(grupo(g), g.optJSONArray("variantes")?.let { a -> List(a.length()) { a.getInt(it) } }.orEmpty())
        val r = LinkedHashMap<String, DeBuild>()
        for (id in bs.keys()) {
            val b = bs.getJSONObject(id)
            val et = b.getJSONArray("etapas")
            val ap = b.getJSONObject("aporte")
            val me = b.getJSONObject("mejores")
            val va = b.optJSONArray("variantes")
            r[id] = DeBuild(id, tier(b.getJSONArray("sola")), b.getDouble("horas"), b.getDouble("aguanta"), b.getInt("sinMapa"),
                List(et.length()) { tier(et.getJSONArray(it)) }, tier(b.getJSONArray("pareja")), grupo(b.getJSONObject("mejorPareja")),
                tier(b.getJSONArray("grupo")), ap.keys().asSequence().associate { it.toInt() to ap.getDouble(it) },
                me.keys().asSequence().associate { it.toInt() to grupo(me.getJSONObject(it)) },
                if (va == null) emptyList() else List(va.length()) { k -> va.getJSONArray(k).let { x -> Variante(tier(x.getJSONArray(0)), tier(x.getJSONArray(1)), tier(x.getJSONArray(2))) } })
        }
        val pa = o.optJSONArray("parejas")
        val gr = o.optJSONObject("grupos")
        val vs = o.optJSONArray("variantes")
        return Tabla(r, o.optString("motor"), if (vs == null) emptyList() else List(vs.length()) { vs.getString(it) },
            if (pa == null) emptyList() else List(pa.length()) { combinacion(pa.getJSONObject(it)) },
            gr?.keys()?.asSequence()?.associate { k -> k.toInt() to gr.getJSONArray(k).let { a -> List(a.length()) { combinacion(a.getJSONObject(it)) } } }.orEmpty())
    }

    private fun escribir(t: Tabla): String {
        fun tier(x: Tier) = JSONArray().put(x.tier).put(x.puntos)
        fun grupo(g: Grupo) = JSONObject().put("builds", JSONArray(g.builds)).put("horas", redondo(g.horas)).put("puntos", g.puntos)
            .put("aguanta", redondo(g.aguanta, 4))
        fun combinacion(c: Combinacion) = grupo(c.grupo).put("variantes", JSONArray(c.variantes))
        val bs = JSONObject()
        for (b in t.builds.values) bs.put(b.id, JSONObject()
            .put("sola", tier(b.sola)).put("horas", b.horas).put("aguanta", redondo(b.aguanta, 4)).put("sinMapa", b.sinMapa)
            .put("etapas", JSONArray(b.etapas.map { tier(it) }))
            .put("pareja", tier(b.pareja)).put("mejorPareja", grupo(b.mejorPareja))
            .put("grupo", tier(b.grupo)).put("aporte", JSONObject().also { o -> b.aporte.forEach { (n, v) -> o.put(n.toString(), redondo(v, 4)) } })
            .put("mejores", JSONObject().also { o -> b.mejores.forEach { (n, g) -> o.put(n.toString(), grupo(g)) } })
            .put("variantes", JSONArray(b.variantes.map { v -> JSONArray().put(tier(v.sola)).put(tier(v.pareja)).put(tier(v.grupo)) })))
        // org.json no guarda el orden: las builds van de la más rápida sola a la más lenta en el texto (una por línea, para ver los cambios).
        val orden = t.builds.values.map { it.id }
        val sb = StringBuilder("{\n\"motor\":").append(JSONObject.quote(t.motor))
        sb.append(",\n\"variantes\":").append(JSONArray(t.variantes).toString())
        sb.append(",\n\"parejas\":[\n").append(t.parejas.joinToString(",\n") { combinacion(it).toString() }).append("\n]")
        sb.append(",\n\"grupos\":{\n").append(t.grupos.toSortedMap().entries.joinToString(",\n") { (n, cs) ->
            JSONObject.quote(n.toString()) + ":[\n" + cs.joinToString(",\n") { combinacion(it).toString() } + "\n]" }).append("\n}")
        sb.append(",\n\"builds\":{\n")
        orden.forEachIndexed { i, id -> sb.append(JSONObject.quote(id)).append(':').append(bs.getJSONObject(id).toString()).append(if (i < orden.lastIndex) ",\n" else "\n") }
        return sb.append("}}\n").toString()
    }

    private fun redondo(x: Double, decimales: Int = 2): Double {
        val f = Math.pow(10.0, decimales.toDouble())
        return Math.round(x * f) / f
    }

    // ── Calcular ──────────────────────────────────────────────────────────────────────────────────────────────────────────

    /** Las diferencias entre [t] y lo que da cazar sola cada build con [d] ahora (vacía si siguen al día): rápido, sin las parejas. */
    fun diferencias(t: Tabla?, d: DatosDelJuego): List<String> {
        if (t == null) return listOf("No hay tiers.")
        val bs = medibles(d)
        val r = ArrayList<String>()
        val ids = bs.map { it.id }.toSet()
        (ids - t.builds.keys).takeIf { it.isNotEmpty() }?.let { r += "Builds sin tier: ${it.sorted().joinToString()}" }
        (t.builds.keys - ids).takeIf { it.isNotEmpty() }?.let { r += "Tiers de builds que ya no están: ${it.sorted().joinToString()}" }
        if (t.variantes != Supuestos.VARIANTES.map { it.nombre }) r += "Las variantes son otras: ${t.variantes} y ahora ${Supuestos.VARIANTES.map { it.nombre }}"
        val calculadas = bs.parallelStream().map { b -> b.id to BuildsQueVanJuntas.general(listOf(b), d) }.collect(java.util.stream.Collectors.toList())
        for ((id, g) in calculadas) {
            val x = t.builds[id] ?: continue
            if (g == null || g.sinMapa != x.sinMapa || Math.abs(g.horas - x.horas) > 1e-6 * maxOf(1.0, x.horas))
                r += "$id: sola, ${"%.2f".format(x.horas)} h guardadas y ${g?.horas?.let { "%.2f".format(it) }} h con los datos de ahora"
        }
        return r
    }

    /** Los puntos de [g] frente a [mejor] (100 = igual de rápido; 0 si en más tramos no le queda ningún mapa). */
    private fun puntos(g: General, mejor: General): Double = if (g.sinMapa > mejor.sinMapa) 0.0 else 100 * mejor.horas / g.horas

    /** Cuánto más rápido sube un grupo con una build más ([con]) que sin ella ([antes]): 1 = igual; 0 si con ella le faltan mapas. */
    private fun ganancia(antes: General, con: General): Double = when {
        con.sinMapa > antes.sinMapa -> 0.0
        con.sinMapa < antes.sinMapa -> 2.0
        else -> antes.horas / con.horas
    }

    /**
     * Calcula los tiers con [d] como la guía: cada build sola (y por etapas), todas las parejas y los tríos, y los grupos de 4 y 5 que salen
     * de los mejores tríos y grupos de 4 con cada build; después lo mismo con cada una de las [Supuestos.VARIANTES] (las parejas todas; para
     * el aporte, los grupos que mira la medida de la app) y las mejores combinaciones. Unos minutos con 4 núcleos. [motor]: la versión del
     * motor de los datos (la clave `motor` de juego.json), para saber de cuándo son. [dice]: cómo va.
     */
    fun calcular(d: DatosDelJuego, motor: String = "", dice: (String) -> Unit = {}): Tabla {
        val bs = medibles(d)
        val porId = bs.associateBy { it.id }
        val clase = bs.associate { it.id to it.camino.last() }
        val ids = bs.map { it.id }
        val pos = ids.withIndex().associate { it.value to it.index }
        fun clave(g: List<String>) = g.sortedBy { pos.getValue(it) }
        fun medir(grupos: Collection<List<String>>, que: String, s: Supuestos = Supuestos.BASE): Map<List<String>, General> {
            if (grupos.isEmpty()) return emptyMap()
            val t0 = System.nanoTime()
            val r = grupos.parallelStream().map { g -> g to BuildsQueVanJuntas.general(g.map { porId.getValue(it) }, d, s = s) }
                .collect(java.util.stream.Collectors.toList()).filter { it.second != null }.associate { it.first to it.second!! }
            dice("${r.size} $que en %.0f s".format((System.nanoTime() - t0) / 1e9))
            return r
        }
        fun ordenados(m: Map<List<String>, General>) = m.entries.sortedWith(compareBy({ it.value.sinMapa }, { it.value.horas }))
        // Con repetición (dos de la misma build también), como un grupo de verdad.
        val n = ids.size
        val todasLasParejas = (0 until n).flatMap { i -> (i until n).map { j -> listOf(ids[i], ids[j]) } }
        val solas = medir(ids.map { listOf(it) }, "solas")
        val parejas = medir(todasLasParejas, "parejas")
        val trios = HashMap(medir((0 until n).flatMap { i -> (i until n).flatMap { j -> (j until n).map { k -> listOf(ids[i], ids[j], ids[k]) } } }, "tríos"))
        fun mas(base: Map<List<String>, General>, cuantos: Int) = ordenados(base).take(cuantos).flatMap { e -> ids.map { clave(e.key + it) } }.toSet()
        val cuatro = HashMap(medir(mas(trios, TRIOS_A_CUATRO), "grupos de 4"))
        val cinco = HashMap(medir(mas(cuatro, CUATRO_A_CINCO), "grupos de 5"))
        val medidos = mapOf(1 to HashMap(solas), 2 to HashMap(parejas), 3 to trios, 4 to cuatro, 5 to cinco)

        /**
         * El aporte de cada build a los grupos de cada tamaño con [s]: en los [MIRADOS] primeros de [orden] (de un tamaño menos) sin ninguna
         * de su clase, cuánto más rápido suben con ella. Mide lo que falte en [m].
         */
        fun aportes(s: Supuestos, orden: Map<Int, List<List<String>>>, m: Map<Int, MutableMap<List<String>, General>>, que: String): Map<Int, Map<String, Double>> =
            TAMANOS.associateWith { tam ->
                val mirados = ids.associateWith { b -> orden.getValue(tam - 1).asSequence().filter { g -> g.none { clase[it] == clase[b] } }.take(MIRADOS).toList() }
                val menos = m.getValue(tam - 1)
                val delTam = m.getValue(tam)
                menos.putAll(medir(mirados.values.flatten().toSet().filter { it !in menos }, "grupos de ${tam - 1} $que", s))
                delTam.putAll(medir(mirados.flatMap { (b, gs) -> gs.map { clave(it + b) } }.toSet().filter { it !in delTam }, "grupos de $tam $que", s))
                ids.associateWith { b ->
                    val xs = mirados.getValue(b).mapNotNull { g -> val a = menos[g] ?: return@mapNotNull null; val c = delTam[clave(g + b)] ?: return@mapNotNull null; ganancia(a, c) }
                    if (xs.isEmpty()) 0.0 else xs.average() - 1
                }
            }
        /** Los puntos en grupo de cada build: el aporte de cada tamaño frente al mayor, en promedio, y 100 = la que más suma. */
        fun enGrupo(ganan: Map<Int, Map<String, Double>>): Map<String, Double> {
            val maxGana = TAMANOS.associateWith { tam -> ganan.getValue(tam).values.max().takeIf { it > 0 } ?: 1.0 }
            val media = ids.associateWith { b -> TAMANOS.sumOf { tam -> 100 * ganan.getValue(tam).getValue(b) / maxGana.getValue(tam) } / TAMANOS.size }
            val maxMedia = (media.values.max() / 100).takeIf { it > 0 } ?: 1.0
            return media.mapValues { it.value / maxMedia }
        }

        val ordenBase = (1..4).associateWith { k -> ordenados(medidos.getValue(k)).map { it.key } }
        val ganan = aportes(Supuestos.BASE, ordenBase, medidos, "para el aporte")
        val pg = enGrupo(ganan)
        val por = (1..5).associateWith { k -> ordenados(medidos.getValue(k)) }
        val mejor = por.mapValues { it.value.first().value }
        fun grupo(e: Map.Entry<List<String>, General>, tam: Int) = Grupo(e.key, e.value.horas, puntos(e.value, mejor.getValue(tam)).roundToInt(), e.value.aguanta)
        // Por etapas (sola): las horas de los tramos de cada etapa; sin mapa en alguno, F.
        val desdes = ETAPAS.map { it.first }
        val etapa = ids.associateWith { id ->
            val gs = (desdes + 100).map { if (it >= 100) General(0.0, 0.0, 0) else BuildsQueVanJuntas.general(listOf(porId.getValue(id)), d, it)!! }
            ETAPAS.indices.map { k -> if (gs[k].sinMapa - gs[k + 1].sinMapa > 0) null else gs[k].horas - gs[k + 1].horas }
        }
        val mejorEtapa = ETAPAS.indices.map { k -> ids.mapNotNull { etapa.getValue(it)[k] }.min() }
        // Las mejores combinaciones de la medida de la app: se miden también con cada variante.
        val parejasTop = por.getValue(2).take(PAREJAS)
        val gruposTop = TAMANOS.associateWith { por.getValue(it).take(GRUPOS) }

        // Las variantes (v1.300): sola y en pareja, todas; en grupo, el aporte a los mejores grupos (los de dos, los de la variante; los de 3 y
        // 4, los de la medida de la app).
        val conVariantes = Supuestos.VARIANTES.map { s ->
            val m = (1..5).associateWith { HashMap<List<String>, General>() }
            m.getValue(1).putAll(medir(ids.map { listOf(it) }, "solas · ${s.nombre}", s))
            m.getValue(2).putAll(medir(todasLasParejas, "parejas · ${s.nombre}", s))
            val orden = mapOf(1 to ordenados(m.getValue(1)).map { it.key }, 2 to ordenados(m.getValue(2)).map { it.key },
                3 to ordenBase.getValue(3), 4 to ordenBase.getValue(4))
            val gananV = aportes(s, orden, m, "· ${s.nombre}")
            TAMANOS.forEach { tam -> m.getValue(tam).putAll(medir(gruposTop.getValue(tam).map { it.key }.filter { it !in m.getValue(tam) }, "mejores grupos de $tam · ${s.nombre}", s)) }
            Triple(s, m, enGrupo(gananV))
        }
        fun mejorDe(m: Map<List<String>, General>) = m.values.minWith(compareBy({ it.sinMapa }, { it.horas }))
        fun combinacion(e: Map.Entry<List<String>, General>, tam: Int) = Combinacion(grupo(e, tam),
            conVariantes.map { (_, m, _) -> m.getValue(tam)[e.key]?.let { puntos(it, mejorDe(m.getValue(tam))).roundToInt() } ?: 0 })

        val r = LinkedHashMap<String, DeBuild>()
        for (e in por.getValue(1)) {
            val id = e.key.single(); val g = e.value
            val p1 = puntos(g, mejor.getValue(1))
            val par = por.getValue(2).first { id in it.key }
            val variantes = conVariantes.map { (_, m, pgV) ->
                val solaV = m.getValue(1).getValue(listOf(id))
                val ps = puntos(solaV, mejorDe(m.getValue(1)))
                val parV = m.getValue(2).entries.filter { id in it.key }.minWith(compareBy({ it.value.sinMapa }, { it.value.horas })).value
                val pp = puntos(parV, mejorDe(m.getValue(2)))
                val pgv = pgV.getValue(id)
                Variante(Tier(tierDe(ps), ps.roundToInt()), Tier(tierDe(pp), pp.roundToInt()), Tier(tierDe(pgv), pgv.roundToInt()))
            }
            r[id] = DeBuild(id, Tier(tierDe(p1), p1.roundToInt()), g.horas, g.aguanta, g.sinMapa,
                ETAPAS.indices.map { k ->
                    val h = etapa.getValue(id)[k]
                    val q = if (h == null || h <= 0) 0 else (100 * mejorEtapa[k] / h).roundToInt()
                    Tier(tierDe(q.toDouble()), q)
                },
                Tier(tierDe(puntos(par.value, mejor.getValue(2))), puntos(par.value, mejor.getValue(2)).roundToInt()), grupo(par, 2),
                Tier(tierDe(pg.getValue(id)), pg.getValue(id).roundToInt()), TAMANOS.associateWith { ganan.getValue(it).getValue(id) },
                TAMANOS.associateWith { tam -> grupo(por.getValue(tam).first { id in it.key }, tam) }, variantes)
        }
        return Tabla(r, motor, Supuestos.VARIANTES.map { it.nombre }, parejasTop.map { combinacion(it, 2) },
            gruposTop.mapValues { (tam, es) -> es.map { combinacion(it, tam) } })
    }

    /** Escribe [t] como lo lee [leer]. */
    fun texto(t: Tabla): String = escribir(t)
}
