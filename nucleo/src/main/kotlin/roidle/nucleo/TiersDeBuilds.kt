package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Los tiers de las builds (v1.298; Angel: «Lleva los tiers a la pestaña de builds de la app»): los mismos de la guía «Qué build escoger»,
 * de SSS a F, en tres columnas.
 *
 * - **Sola:** las horas hasta el 99 cazando sola en todos los mapas de su nivel ([BuildsQueVanJuntas.general]); 100 puntos = la más rápida.
 *   También por etapas ([ETAPAS]).
 * - **En pareja:** la mejor pareja que la tiene, frente a la mejor pareja de todas.
 * - **En grupo:** cuánto suma al entrar en los 100 mejores grupos de 2, 3 y 4 que no tienen ninguna de su clase (para grupos de 3, 4 y 5),
 *   con 100 = la que más suma. Las que bajan al grupo (solo apoyan y no pegan, o pegan poco), F.
 *
 * Cortes: SSS desde 90 puntos, SS 75, S 60, A 45, B 30, C 15, D lo demás; F, en algún tramo de niveles no le queda ningún mapa (o, en grupo,
 * baja al grupo). Calcularlos tarda unos minutos (todas las parejas y los tríos), así que la app los lleva hechos en
 * `tiers-de-builds.json`: `gradle -p nucleo tiersDeBuilds` los rehace ([calcular]); [diferencias] dice si quedaron de otros datos.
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

    data class Tier(val tier: String, val puntos: Int)
    /** Un grupo (ids de sus builds, en orden), sus horas al 99 y sus puntos frente al mejor de su tamaño. */
    data class Grupo(val builds: List<String>, val horas: Double, val puntos: Int, val aguanta: Double)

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
    )

    class Tabla(val builds: Map<String, DeBuild>, val motor: String) {
        operator fun get(id: String?): DeBuild? = id?.let { builds[it] }
    }

    /** Los tiers que lleva la app (null si falta el recurso o no se entiende). */
    val tabla: Tabla? by lazy {
        val t = TiersDeBuilds::class.java.getResourceAsStream(RECURSO)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: return@lazy null
        runCatching { leer(t) }.getOrNull()
    }

    /** El tier de [p] puntos como en la guía: SSS desde 90… D por encima de 0; F con 0 o menos. */
    fun tierDe(p: Double): String = if (p <= 0.0) "F" else BuildsQueVanJuntas.TIERS.firstOrNull { p >= it.first }?.second ?: "D"

    /** Las builds que se miden: las que la app puede armar a cada nivel (con su camino y su equipo completo). */
    fun medibles(d: DatosDelJuego): List<Build> = d.builds.filter { it.camino.isNotEmpty() && it.equipoCompleto.isNotEmpty() }

    // ── Leer y escribir ───────────────────────────────────────────────────────────────────────────────────────────────────

    fun leer(texto: String): Tabla {
        val o = JSONObject(texto)
        val bs = o.getJSONObject("builds")
        fun tier(a: JSONArray) = Tier(a.getString(0), a.getInt(1))
        fun grupo(g: JSONObject) = Grupo(g.getJSONArray("builds").let { a -> List(a.length()) { a.getString(it) } }, g.getDouble("horas"),
            g.getInt("puntos"), g.optDouble("aguanta", 0.0))
        val r = LinkedHashMap<String, DeBuild>()
        for (id in bs.keys()) {
            val b = bs.getJSONObject(id)
            val et = b.getJSONArray("etapas")
            val ap = b.getJSONObject("aporte")
            val me = b.getJSONObject("mejores")
            r[id] = DeBuild(id, tier(b.getJSONArray("sola")), b.getDouble("horas"), b.getDouble("aguanta"), b.getInt("sinMapa"),
                List(et.length()) { tier(et.getJSONArray(it)) }, tier(b.getJSONArray("pareja")), grupo(b.getJSONObject("mejorPareja")),
                tier(b.getJSONArray("grupo")), ap.keys().asSequence().associate { it.toInt() to ap.getDouble(it) },
                me.keys().asSequence().associate { it.toInt() to grupo(me.getJSONObject(it)) })
        }
        return Tabla(r, o.optString("motor"))
    }

    private fun escribir(t: Tabla): String {
        fun tier(x: Tier) = JSONArray().put(x.tier).put(x.puntos)
        fun grupo(g: Grupo) = JSONObject().put("builds", JSONArray(g.builds)).put("horas", redondo(g.horas)).put("puntos", g.puntos)
            .put("aguanta", redondo(g.aguanta, 4))
        val bs = JSONObject()
        for (b in t.builds.values) bs.put(b.id, JSONObject()
            .put("sola", tier(b.sola)).put("horas", b.horas).put("aguanta", redondo(b.aguanta, 4)).put("sinMapa", b.sinMapa)
            .put("etapas", JSONArray(b.etapas.map { tier(it) }))
            .put("pareja", tier(b.pareja)).put("mejorPareja", grupo(b.mejorPareja))
            .put("grupo", tier(b.grupo)).put("aporte", JSONObject().also { o -> b.aporte.forEach { (n, v) -> o.put(n.toString(), redondo(v, 4)) } })
            .put("mejores", JSONObject().also { o -> b.mejores.forEach { (n, g) -> o.put(n.toString(), grupo(g)) } }))
        // org.json no guarda el orden: las builds van de la más rápida sola a la más lenta en el texto (una por línea, para ver los cambios).
        val orden = t.builds.values.map { it.id }
        val sb = StringBuilder("{\n\"motor\":").append(JSONObject.quote(t.motor)).append(",\n\"builds\":{\n")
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
        val calculadas = bs.parallelStream().map { b -> b.id to BuildsQueVanJuntas.general(listOf(b), d) }.collect(java.util.stream.Collectors.toList())
        for ((id, g) in calculadas) {
            val x = t.builds[id] ?: continue
            if (g == null || g.sinMapa != x.sinMapa || Math.abs(g.horas - x.horas) > 1e-6 * maxOf(1.0, x.horas))
                r += "$id: sola, ${"%.2f".format(x.horas)} h guardadas y ${g?.horas?.let { "%.2f".format(it) }} h con los datos de ahora"
        }
        return r
    }

    /**
     * Calcula los tiers con [d] como la guía: cada build sola (y por etapas), todas las parejas y los tríos, y los grupos de 4 y 5 que salen
     * de los mejores tríos y grupos de 4 con cada build. Unos minutos con 4 núcleos. [motor]: la versión del motor de los datos (la clave
     * `motor` de juego.json), para saber de cuándo son. [dice]: cómo va.
     */
    fun calcular(d: DatosDelJuego, motor: String = "", dice: (String) -> Unit = {}): Tabla {
        val bs = medibles(d)
        val porId = bs.associateBy { it.id }
        val clase = bs.associate { it.id to it.camino.last() }
        val ids = bs.map { it.id }
        fun medir(grupos: Collection<List<String>>, que: String): Map<List<String>, BuildsQueVanJuntas.General> {
            val t0 = System.nanoTime()
            val r = grupos.parallelStream().map { g -> g to BuildsQueVanJuntas.general(g.map { porId.getValue(it) }, d) }.collect(java.util.stream.Collectors.toList())
                .filter { it.second != null }.associate { it.first to it.second!! }
            dice("${r.size} $que en %.0f s".format((System.nanoTime() - t0) / 1e9))
            return r
        }
        fun ordenados(m: Map<List<String>, BuildsQueVanJuntas.General>) = m.entries.sortedWith(compareBy({ it.value.sinMapa }, { it.value.horas }))
        // Con repetición (dos de la misma build también), como un grupo de verdad.
        val n = ids.size
        val solas = medir(ids.map { listOf(it) }, "solas")
        val parejas = medir((0 until n).flatMap { i -> (i until n).map { j -> listOf(ids[i], ids[j]) } }, "parejas")
        val trios = medir((0 until n).flatMap { i -> (i until n).flatMap { j -> (j until n).map { k -> listOf(ids[i], ids[j], ids[k]) } } }, "tríos")
        fun mas(base: Map<List<String>, BuildsQueVanJuntas.General>, cuantos: Int) =
            ordenados(base).take(cuantos).flatMap { e -> ids.map { (e.key + it).sortedBy { x -> ids.indexOf(x) } } }.toSet()
        val cuatro = medir(mas(trios, TRIOS_A_CUATRO), "grupos de 4")
        val cinco = medir(mas(cuatro, CUATRO_A_CINCO), "grupos de 5")
        val por = mapOf(1 to ordenados(solas), 2 to ordenados(parejas), 3 to ordenados(trios), 4 to ordenados(cuatro), 5 to ordenados(cinco))
        val idx = mapOf(3 to trios, 4 to cuatro, 5 to cinco)
        val mejor = por.mapValues { it.value.first().value }
        fun pts(g: BuildsQueVanJuntas.General, tam: Int) = if (g.sinMapa > 0) 0.0 else 100 * mejor.getValue(tam).horas / g.horas
        fun clave(g: List<String>) = g.sortedBy { ids.indexOf(it) }
        // El aporte: cuánto más rápido suben los mejores grupos de un tamaño menos sin ninguna de su clase al sumarla.
        fun aporte(b: String, tam: Int): Double {
            val xs = ArrayList<Double>()
            for (e in por.getValue(tam - 1)) {
                if (xs.size >= MIRADOS) break
                if (e.key.any { clase[it] == clase[b] }) continue
                val v = idx.getValue(tam)[clave(e.key + b)] ?: continue
                xs += if (v.sinMapa > 0) 0.0 else e.value.horas / v.horas
            }
            return if (xs.isEmpty()) 0.0 else xs.average() - 1
        }
        val ganan = TAMANOS.associateWith { tam -> ids.associateWith { aporte(it, tam) } }
        val maxGana = TAMANOS.associateWith { tam -> ganan.getValue(tam).values.max() }
        val media = ids.associateWith { b -> TAMANOS.sumOf { tam -> 100 * ganan.getValue(tam).getValue(b) / maxGana.getValue(tam) } / TAMANOS.size }
        val maxMedia = media.values.max() / 100
        // Por etapas (sola): las horas de los tramos de cada etapa; sin mapa en alguno, F.
        val desdes = ETAPAS.map { it.first }
        val etapa = ids.associateWith { id ->
            val gs = (desdes + 100).map { if (it >= 100) BuildsQueVanJuntas.General(0.0, 0.0, 0) else BuildsQueVanJuntas.general(listOf(porId.getValue(id)), d, it)!! }
            ETAPAS.indices.map { k -> if (gs[k].sinMapa - gs[k + 1].sinMapa > 0) null else gs[k].horas - gs[k + 1].horas }
        }
        val mejorEtapa = ETAPAS.indices.map { k -> ids.mapNotNull { etapa.getValue(it)[k] }.min() }
        fun grupo(e: Map.Entry<List<String>, BuildsQueVanJuntas.General>, tam: Int) = Grupo(e.key, e.value.horas, pts(e.value, tam).roundToInt(), e.value.aguanta)
        val r = LinkedHashMap<String, DeBuild>()
        for (e in por.getValue(1)) {
            val id = e.key.single(); val g = e.value
            val p1 = pts(g, 1)
            val par = por.getValue(2).first { id in it.key }
            val pg = media.getValue(id) / maxMedia
            r[id] = DeBuild(id, Tier(if (g.sinMapa > 0) "F" else tierDe(p1), p1.roundToInt()), g.horas, g.aguanta, g.sinMapa,
                ETAPAS.indices.map { k ->
                    val h = etapa.getValue(id)[k]
                    val q = if (h == null || h <= 0) 0 else (100 * mejorEtapa[k] / h).roundToInt()
                    Tier(tierDe(q.toDouble()), q)
                },
                Tier(tierDe(pts(par.value, 2)), pts(par.value, 2).roundToInt()), grupo(par, 2),
                Tier(tierDe(pg), pg.roundToInt()), TAMANOS.associateWith { ganan.getValue(it).getValue(id) },
                TAMANOS.associateWith { tam -> grupo(por.getValue(tam).first { id in it.key }, tam) })
        }
        return Tabla(r, motor)
    }

    /** Escribe [t] como lo lee [leer]. */
    fun texto(t: Tabla): String = escribir(t)
}
