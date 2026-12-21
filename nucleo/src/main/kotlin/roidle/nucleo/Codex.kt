package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * El botín de cada monstruo según el Codex del servidor (ZC_RAGIDLE_CODEX 4067, «especies», pedido con
 * CZ_RAGIDLE_CODEX_ACAO 4068 {acao: especies}). Manda sobre la wiki en todos los cálculos; lo «raro» (sin
 * probabilidad publicada, como las cartas) se queda con la estimación de la wiki.
 */
object DropsDelServidor {
    /** Un objeto que suelta un monstruo según el servidor: probabilidad en diezmilésimas, o raro (sin número). */
    data class Drop(val item: Int, val chance: Int, val raro: Boolean)

    @Volatile private var porMonstruo: Map<Int, List<Drop>> = emptyMap()
    /** El botín de cada monstruo ya junto con la wiki (lo raro con su estimación), listo para los cálculos. */
    @Volatile private var fusion: Map<Int, List<Pair<Int, Int>>> = emptyMap()
    /** Dónde cae cada objeto, rehecho con el botín del servidor (null = no llegó: se usa el de la wiki). */
    @Volatile private var dondeCae: Map<Int, List<DatosDelJuego.DondeCae>>? = null
    /** Sube cada vez que cambian (para rehacer lo calculado). */
    @Volatile var version = 0
        private set
    val cuantos: Int get() = porMonstruo.size

    /** Usa [m] (lo del Codex) en vez de la wiki en todos los cálculos con [datos]. */
    fun poner(m: Map<Int, List<Drop>>, datos: DatosDelJuego) {
        porMonstruo = aLaMitadSiVienenEnteras(m, datos)
        fusion = porMonstruo.mapValues { (id, l) -> fusionar(l, datos.monstruos[id]?.dropsWiki.orEmpty()) }
        dondeCae = if (m.isEmpty()) null else calcularDondeCae(datos)
        version++
    }

    /**
     * Los que solo viven en la Guarida de los Jefes (v1.238; [DatosDelJuego.soloEnLaGuarida]): la wiki da su botín ya a la mitad, lo que cae
     * ahí, y las fichas de ítem del servidor, entero (el Yelmo de Goibne del Pesar de Thanatos: 10 % en la wiki, 20 % en la ficha). Si el
     * Codex también los da enteros (en la mayoría de sus objetos, al menos 1,5 veces la chance de la wiki), quedan a la mitad, como en la
     * wiki: la Guarida es el único lugar donde caen. Lo guardado en el teléfono ya viene a la mitad y no se vuelve a tocar.
     */
    internal fun aLaMitadSiVienenEnteras(m: Map<Int, List<Drop>>, datos: DatosDelJuego): Map<Int, List<Drop>> {
        val solo = datos.soloEnLaGuarida
        val veces = ArrayList<Double>()
        for (id in solo) {
            val wiki = datos.monstruos[id]?.dropsWiki ?: continue
            for (d in m[id].orEmpty()) {
                if (d.raro || d.chance <= 1) continue
                val w = wiki.firstOrNull { it.first == d.item }?.second ?: continue
                if (w > 1) veces += d.chance.toDouble() / w
            }
        }
        if (veces.size < 5 || veces.sorted()[veces.size / 2] < 1.5) return m
        return m.mapValues { (id, l) ->
            if (id !in solo) l
            else l.map { d -> if (d.raro || d.chance <= 1) d else d.copy(chance = maxOf(1, Math.round(d.chance * DatosDelJuego.FACTOR_GUARIDA).toInt())) }
        }
    }

    /** Vuelve a la wiki (para las pruebas). */
    fun limpiar() { porMonstruo = emptyMap(); fusion = emptyMap(); dondeCae = null; version++ }

    /** El botín de [id] para los cálculos: el del servidor si lo hay; si no, [wiki]. */
    fun de(id: Int, wiki: List<Pair<Int, Int>>): List<Pair<Int, Int>> = fusion[id] ?: wiki

    /** Dónde cae [id]: rehecho con el botín del servidor si llegó; si no, [wiki]. */
    fun dondeCaeDe(id: Int, wiki: List<DatosDelJuego.DondeCae>): List<DatosDelJuego.DondeCae> = dondeCae?.let { it[id] ?: emptyList() } ?: wiki

    /** Lo raro (sin probabilidad publicada, como las cartas) se queda con la estimación de la wiki (o 1 en 10 000). */
    private fun fusionar(l: List<Drop>, wiki: List<Pair<Int, Int>>): List<Pair<Int, Int>> =
        l.map { d -> d.item to (if (d.raro || d.chance <= 0) (wiki.firstOrNull { it.first == d.item }?.second ?: 1) else d.chance) }

    /**
     * Por cada objeto, en qué mapas cae y cuántos por cada 100 monstruos del mapa (como herramientas/armar-juego.py:
     * la población del mapa según la wiki por la probabilidad de cada monstruo, ahora la del servidor). Lo que el
     * servidor da como raro se queda como lo tenía la wiki (carta estimada o legendario).
     */
    private fun calcularDondeCae(datos: DatosDelJuego): Map<Int, List<DatosDelJuego.DondeCae>> {
        val wikiPorObjeto = datos.objetos.associate { it.id to it.dondeCaeWiki }
        val out = HashMap<Int, ArrayList<DatosDelJuego.DondeCae>>()
        for ((mapa, info) in datos.mapas) {
            if (info.spawn.isEmpty()) continue
            val tot = info.spawn.sumOf { it.second }.coerceAtLeast(1).toDouble()
            val porObjeto = LinkedHashMap<Int, DoubleArray>() // [por cada 100, % del mapa que lo suelta, raro]
            for ((mob, n) in info.spawn) {
                val l = porMonstruo[mob]?.map { Triple(it.item, it.chance, it.raro || it.chance <= 0) }
                    ?: datos.monstruos[mob]?.dropsWiki?.map { Triple(it.first, it.second, false) } ?: continue
                // En la Guarida de los Jefes, a la mitad lo de los que también viven fuera (v1.238; [DatosDelJuego.factorBotin]).
                val f = datos.factorBotin(mapa, mob)
                for ((item, ch, raro) in l) {
                    val r = porObjeto.getOrPut(item) { DoubleArray(3) }
                    r[1] += 100.0 * n / tot
                    if (raro) r[2] = 1.0
                    else r[0] += 100.0 * (n / tot) * (datos.chancePorAbate(item, ch, datos.monstruos[mob]?.jefe == true) / 10000.0) * (if (ch > 1) f else 1.0)
                }
            }
            for ((item, r) in porObjeto) {
                val dc = if (r[0] > 0) DatosDelJuego.DondeCae(mapa, Math.round(r[0] * 10000) / 10000.0, Math.round(r[1] * 10) / 10.0, false)
                    else wikiPorObjeto[item]?.firstOrNull { it.mapa == mapa } ?: DatosDelJuego.DondeCae(mapa, 0.0, Math.round(r[1] * 10) / 10.0, true)
                out.getOrPut(item) { ArrayList() } += dc
            }
        }
        return out.mapValues { (_, l) -> l.sortedWith(compareBy({ it.legendario }, { -it.por100 })) }
    }

    /** Cuántos objetos cambian más de [veces] contra la wiki: (monstruo, objeto, wiki, servidor), de más a menos. */
    fun diferencias(datos: DatosDelJuego, veces: Double = 1.5): List<Diferencia> {
        val out = ArrayList<Diferencia>()
        for ((id, l) in porMonstruo) {
            val wiki = datos.monstruos[id]?.dropsWiki ?: continue
            for (d in l) {
                if (d.raro || d.chance <= 0) continue
                val w = wiki.firstOrNull { it.first == d.item }?.second ?: 0
                if (w <= 0 || d.chance >= w * veces || w >= d.chance * veces) out += Diferencia(id, d.item, w, d.chance)
            }
        }
        return out.sortedByDescending { kotlin.math.abs(it.servidor - it.wiki) }
    }

    data class Diferencia(val monstruo: Int, val item: Int, val wiki: Int, val servidor: Int)

    /** Las especies de las páginas del Codex: mobId → su botín. */
    fun leerEspecies(especies: JSONArray): Map<Int, List<Drop>> {
        val out = HashMap<Int, List<Drop>>()
        for (i in 0 until especies.length()) {
            val e = especies.optJSONObject(i) ?: continue
            val id = e.optInt("mobId", 0).takeIf { it > 0 } ?: continue
            val ds = e.optJSONArray("drops") ?: continue
            val l = (0 until ds.length()).mapNotNull { ds.optJSONObject(it) }.mapNotNull { d ->
                val item = d.optInt("itemId", 0).takeIf { it > 0 } ?: return@mapNotNull null
                Drop(item, if (d.isNull("chance")) 0 else d.optInt("chance", 0), d.optBoolean("raro", false))
            }
            if (l.isNotEmpty()) out[id] = l
        }
        return out
    }

    /** Para guardarlo en el teléfono. */
    fun aTexto(): String = JSONObject().apply {
        porMonstruo.forEach { (id, l) -> put(id.toString(), JSONArray().apply { l.forEach { put(JSONArray().put(it.item).put(it.chance).put(if (it.raro) 1 else 0)) } }) }
    }.toString()

    fun desdeTexto(t: String?): Map<Int, List<Drop>> {
        if (t.isNullOrBlank()) return emptyMap()
        return try {
            val o = JSONObject(t)
            o.keys().asSequence().associate { k ->
                val a = o.getJSONArray(k)
                k.toInt() to (0 until a.length()).map { i -> a.getJSONArray(i).let { Drop(it.getInt(0), it.getInt(1), it.optInt(2) == 1) } }
            }
        } catch (e: Exception) { emptyMap() }
    }
}

/** Junta las páginas del catálogo de especies del Codex (llegan en varias partes con la misma versión). */
class PaginasDelCodex {
    private var versao: String? = null
    private var partes = 0
    private val paginas = HashMap<Int, JSONArray>()

    /** Agrega una página; devuelve todas las especies juntas cuando ya llegaron todas (si no, null). */
    fun agregar(o: JSONObject): JSONArray? {
        if (o.optInt("v") != 4 || o.optString("tipo") != "especies") return null
        val v = o.optString("versao")
        val total = maxOf(1, o.optInt("partes", 1))
        if (v != versao || total != partes) { versao = v; partes = total; paginas.clear() }
        val parte = o.optInt("parte", 1).coerceIn(1, total)
        paginas[parte] = o.optJSONArray("especies") ?: JSONArray()
        if (paginas.size < total) return null
        val todas = JSONArray()
        (1..total).forEach { p -> paginas[p]?.let { a -> for (i in 0 until a.length()) todas.put(a.get(i)) } }
        // Entregadas, la respuesta siguiente (la de otra conexión) se junta de cero (v1.312): si no, su primera página se completaba con
        // las de la anterior y el botín llegaba dos veces.
        paginas.clear()
        return todas
    }
}
