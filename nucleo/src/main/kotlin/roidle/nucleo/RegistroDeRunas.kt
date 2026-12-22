package roidle.nucleo

import org.json.JSONArray

/**
 * Las runas de cada pieza de equipo que cae (v1.223; FARMEO_DE_EQUIPO, secciones 9.2 y 9.7). El juego no publica con qué probabilidad
 * sale cada rareza ni cada efecto (la wiki solo da los rangos de valores): la app anota cada pieza que recoge cualquiera de los
 * personajes, con sus runas, el mapa y la clase de quien la recogió, para medirlo. En el Laboratorio Biológico (2) caen unas 16 piezas
 * por hora entre los cuatro: con unas 500 (unas 30 horas) ya se ve cuántas runas trae una pieza, qué tan seguido sale cada rareza y
 * cada efecto. No cambia cómo cazan.
 */
class RegistroDeRunas(private val tope: Int = TOPE) {
    /** Una pieza recogida: [arma] si va en la mano (las armas pueden traer ATK mágico %, la armadura no), [donde] su ranura. */
    data class Pieza(val cuando: Long, val quien: String, val clase: String, val mapa: String, val itemId: Int, val arma: Boolean,
                     val donde: Int, val runas: List<Runa>)

    private val piezas = ArrayDeque<Pieza>()
    /** Cambia con cada pieza nueva (para guardar solo cuando hay algo nuevo). */
    @Volatile var version = 0; private set

    @Synchronized fun anotar(p: Pieza) {
        piezas.addLast(p)
        while (piezas.size > tope) piezas.removeFirst()
        version++
    }

    @Synchronized fun todas(): List<Pieza> = piezas.toList()
    val cuantas: Int @Synchronized get() = piezas.size

    @Synchronized fun aTexto(): String = JSONArray().apply {
        piezas.forEach { p ->
            put(JSONArray().put(p.cuando).put(p.quien).put(p.clase).put(p.mapa).put(p.itemId).put(if (p.arma) 1 else 0).put(p.donde)
                .put(JSONArray().apply { p.runas.forEach { r -> put(JSONArray().put(r.id).put(r.valor).put(r.rareza)) } }))
        }
    }.toString()

    @Synchronized fun cargar(texto: String?) {
        if (texto.isNullOrBlank()) return
        val a = try { JSONArray(texto) } catch (e: Exception) { return }
        piezas.clear()
        for (i in 0 until a.length()) {
            val o = a.optJSONArray(i) ?: continue
            val rs = o.optJSONArray(7) ?: JSONArray()
            piezas.addLast(Pieza(o.optLong(0), o.optString(1), o.optString(2), o.optString(3), o.optInt(4), o.optInt(5) == 1, o.optInt(6),
                (0 until rs.length()).mapNotNull { j -> rs.optJSONArray(j)?.let { r -> Runa(r.optInt(0), r.optInt(1), r.optInt(2)) } }))
        }
        while (piezas.size > tope) piezas.removeFirst()
        version++
    }

    /**
     * Lo medido: [porCantidad] cuántas piezas trajeron 0, 1, 2, 3 o 4 runas; [porRareza] cuántas runas de cada rareza (Común … Lendária);
     * [porEfecto] cuántas de cada efecto, aparte en armas y en lo demás; [rangos] los valores vistos de cada efecto en cada rareza.
     */
    data class Resumen(val piezas: Int, val runas: Int, val desde: Long, val hasta: Long, val porCantidad: Map<Int, Int>, val porRareza: List<Int>,
                       val porEfectoArma: Map<Int, Int>, val porEfectoResto: Map<Int, Int>, val rangos: Map<Pair<Int, Int>, IntRange>,
                       val porMapa: Map<String, Int>, val porQuien: Map<String, Int>) {
        val horas: Double get() = (hasta - desde) / 3_600_000.0
        private fun pct(n: Int, de: Int) = if (de <= 0) "0 %" else "%.0f %%".format(100.0 * n / de)

        /**
         * Para la pantalla: en pocas líneas, lo medido. Con pocas piezas, los % se mueven mucho: con 100 runas, ±10 puntos; con 1000, ±3
         * (aproximado, el 95 % de las veces).
         */
        fun lineas(): List<String> {
            if (piezas == 0) return listOf("Todavía no cayó ninguna pieza de equipo desde que la app las anota.")
            val l = ArrayList<String>()
            val margen = 100 * 1.96 * Math.sqrt(0.25 / runas.coerceAtLeast(1))
            l += "$piezas piezas" + (if (horas >= 0.1) " en %.1f h".format(horas) else "") + ", con $runas runas" +
                (if (margen >= 5) " (todavía pocas: cada %% puede estar hasta %.0f puntos lejos del real)".format(margen) else "") + "."
            l += "Runas por pieza: " + (0..4).filter { (porCantidad[it] ?: 0) > 0 }.joinToString(" · ") { "$it → ${pct(porCantidad[it] ?: 0, piezas)}" }
            l += "Rareza: " + porRareza.indices.joinToString(" · ") { "${Runas.rareza(it)} ${pct(porRareza[it], runas)}" }
            fun efectos(m: Map<Int, Int>) = m.entries.sortedByDescending { it.value }.joinToString(" · ") { (id, n) -> "${nombre(id)} ${pct(n, m.values.sum())}" }
            if (porEfectoResto.isNotEmpty()) l += "Efectos en armaduras y demás: " + efectos(porEfectoResto)
            if (porEfectoArma.isNotEmpty()) l += "Efectos en armas: " + efectos(porEfectoArma)
            val legendarias = rangos.keys.filter { it.second == 3 }.map { it.first }.distinct()
            if (legendarias.isNotEmpty()) l += "Legendarias vistas: " + legendarias.joinToString(" · ") { id -> "${nombre(id)} ${rangos[id to 3]!!.let { r -> if (r.first == r.last) "${r.first}" else "${r.first}–${r.last}" }}" }
            if (porMapa.size > 1) l += "Por mapa: " + porMapa.entries.sortedByDescending { it.value }.take(4).joinToString(" · ") { "${it.key} ${it.value}" }
            return l
        }
    }

    @Synchronized fun resumen(): Resumen {
        val porCantidad = HashMap<Int, Int>()
        val porRareza = IntArray(4)
        val arma = HashMap<Int, Int>(); val resto = HashMap<Int, Int>()
        val rangos = HashMap<Pair<Int, Int>, IntRange>()
        val porMapa = HashMap<String, Int>(); val porQuien = HashMap<String, Int>()
        var runas = 0
        for (p in piezas) {
            porCantidad.merge(p.runas.size.coerceIn(0, 4), 1, Int::plus)
            porMapa.merge(p.mapa, 1, Int::plus); porQuien.merge(p.quien, 1, Int::plus)
            for (r in p.runas) {
                runas++
                porRareza[r.rareza.coerceIn(0, 3)]++
                (if (p.arma) arma else resto).merge(r.id, 1, Int::plus)
                val k = r.id to r.rareza.coerceIn(0, 3)
                val v = kotlin.math.abs(r.valor)
                rangos[k] = rangos[k]?.let { minOf(it.first, v)..maxOf(it.last, v) } ?: v..v
            }
        }
        return Resumen(piezas.size, runas, piezas.firstOrNull()?.cuando ?: 0, piezas.lastOrNull()?.cuando ?: 0, porCantidad, porRareza.toList(),
            arma, resto, rangos, porMapa, porQuien)
    }

    companion object {
        /** Unas 500 horas en el Laboratorio: el tope de lo que se guarda (las más viejas se van). */
        const val TOPE = 8000

        /**
         * El nombre corto de un efecto («regeneración de SP %»), sin el valor y con el % si va en porcentaje, como [EquipoDeBuild.nombreDeBono].
         * v1.323: antes se iba también el %, y el SP máx. fijo (2) y el SP máx. % (10), que salen los dos en las runas, se leían igual.
         */
        fun nombre(id: Int): String = Runas.texto(Runa(id, 0, 0)).replace(Regex("""\s*[+−-]?0(?=\s*%?$)"""), "").trim()

        /** La pieza [itemId] recogida por [quien], si es equipo (con o sin runas): null si no lo es. */
        fun pieza(itemId: Int, runas: List<Runa>, datos: DatosDelJuego, quien: String, clase: String, mapa: String, cuando: Long): Pieza? {
            val e = datos.objeto(itemId)?.equipo
            if (e == null && runas.isEmpty()) return null
            val donde = e?.donde ?: 0
            // Las del aspecto (de 1024 en adelante) y la munición no traen runas.
            if (e != null && (donde == 0 || donde and 0x3FF == 0)) return null
            return Pieza(cuando, quien, clase, mapa, itemId, donde and 2 != 0, donde, runas)
        }
    }
}
