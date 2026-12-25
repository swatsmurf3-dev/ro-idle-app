package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * El progreso de cada día por personaje (v1.235; fase 8.6 «Medir que mejoran»). Por día, mapa, equipo puesto y si caza en grupo: el
 * tiempo cazando, la EXP, los abates propios, las muertes y las pociones de cura que bebe. Así se ve si un cambio de equipo subió lo
 * que rinde en el mismo mapa y en las mismas condiciones (solo o en grupo). Se guardan los últimos [DIAS] días.
 *
 * La app le pasa, cada 15 s, una [Foto] de cada personaje con los contadores de su sesión ([anotar]); lo que suma es la diferencia entre
 * dos fotos seguidas cazando en el mismo mapa, con el mismo equipo y en las mismas condiciones. Si un contador baja (otra sesión) o pasa
 * mucho entre dos fotos, se vuelve a contar desde ahí.
 *
 * Lo que caza por un objetivo (el pase, las cartas, «Farmear el equipo», una misión) va aparte ([Clave.dirigido], v1.355): cuenta en lo del
 * día, pero no para comparar equipos ni para saber en qué mapas caza más, porque ahí el bot busca solo algunos monstruos.
 */
class ProgresoDiario {
    /** Lo que se suma por separado. [equipo]: la firma de lo puesto ([firma]); [dirigido]: cazaba por un objetivo (v1.355). */
    data class Clave(val personaje: String, val dia: String, val mapa: String, val equipo: String, val grupo: Boolean, val dirigido: Boolean = false)

    /** Lo sumado: el tiempo cazando, la EXP, los abates propios, las muertes y las pociones; [hasta]: la última vez que se sumó. */
    data class Suma(val segundos: Double = 0.0, val exp: Double = 0.0, val abates: Long = 0, val muertes: Int = 0, val pociones: Int = 0,
                    val hasta: Long = 0) {
        operator fun plus(o: Suma) = Suma(segundos + o.segundos, exp + o.exp, abates + o.abates, muertes + o.muertes, pociones + o.pociones,
            maxOf(hasta, o.hasta))
        val horas: Double get() = segundos / 3600.0
        /** [x] por hora cazando (0 sin tiempo). */
        fun porHora(x: Double): Double = if (segundos > 0) x * 3600.0 / segundos else 0.0
    }

    /**
     * Lo que se ve de un personaje en un momento ([ahora], hora del reloj): si caza (con el bot, en un mapa de caza, sin tienda),
     * dónde, con qué equipo ([firma]), si en grupo, y los contadores de su sesión: la EXP ganada, los abates propios, las muertes (crecen) y las
     * pociones de cura en la mochila (las que bajan cazando, las bebió). [dirigido]: si caza por un objetivo (v1.355).
     */
    data class Foto(val ahora: Long, val cazando: Boolean, val mapa: String, val equipo: String, val grupo: Boolean,
                    val exp: Double, val abates: Int, val muertes: Int, val pociones: Int, val dirigido: Boolean = false)

    /** El equipo de ahora frente al de antes en el mismo mapa ([comparar]). */
    data class Comparacion(val mapa: String, val ahora: Suma, val antes: Suma, val equipoAntes: String, val equipoAhora: String)

    private val sumas = LinkedHashMap<Clave, Suma>()
    private val ultimas = HashMap<String, Foto>()
    /** Sube con cada cambio de lo sumado (para guardarlo solo si cambió). */
    @Volatile var version = 0
        private set

    /**
     * Suma lo de [personaje] desde su foto anterior hasta [f], en el día [dia] (de la fecha local, «2026-12-14»). Las muertes cuentan si la
     * anterior lo veía cazando (después de morir ya no caza: la foto siguiente lo ve en la ciudad); ese tramo no suma nada más. true si
     * sumó algo.
     */
    @Synchronized fun anotar(personaje: String, dia: String, f: Foto): Boolean {
        val quien = personaje.trim().lowercase()
        if (quien.isBlank()) return false
        val antes = ultimas[quien]
        ultimas[quien] = f
        if (antes == null || !antes.cazando || f.ahora <= antes.ahora || f.ahora - antes.ahora > HUECO_MAXIMO_MS) return false
        val clave = Clave(quien, dia, normalizarMapa(antes.mapa), antes.equipo, antes.grupo, antes.dirigido)
        val muertes = f.muertes - antes.muertes
        val mismo = f.cazando && f.mapa == antes.mapa && f.equipo == antes.equipo && f.grupo == antes.grupo && f.dirigido == antes.dirigido
        val exp = f.exp - antes.exp
        val abates = f.abates - antes.abates
        // Con una muerte en medio, solo la muerte: la EXP que quita el juego al morir parecería una subida de nivel.
        val suma = if (muertes > 0) Suma(muertes = muertes, hasta = f.ahora)
            else if (mismo && exp >= 0 && abates >= 0) Suma((f.ahora - antes.ahora) / 1000.0, exp, abates.toLong(), 0,
                maxOf(0, antes.pociones - f.pociones), f.ahora)
            else return false
        sumas[clave] = (sumas[clave] ?: Suma()) + suma
        olvidar(dia)
        version++
        return true
    }

    /** Lo de los últimos [DIAS] días (desde [hoy]); como mucho [MAXIMO] sumas, las más viejas fuera. */
    private fun olvidar(hoy: String) {
        val dias = (sumas.keys.map { it.dia } + hoy).distinct().sortedDescending()
        if (dias.size > DIAS) { val viejos = dias.drop(DIAS).toSet(); sumas.keys.removeAll { it.dia in viejos } }
        while (sumas.size > MAXIMO) sumas.remove(sumas.keys.first())
    }

    /** Lo de [personaje] en el día [dia], en todos sus mapas. */
    @Synchronized fun delDia(personaje: String, dia: String): Suma {
        val quien = personaje.trim().lowercase()
        return sumas.filterKeys { it.personaje == quien && it.dia == dia }.values.fold(Suma()) { a, b -> a + b }
    }

    /** Los días con algo de [personaje], del más nuevo al más viejo. */
    @Synchronized fun dias(personaje: String): List<String> {
        val quien = personaje.trim().lowercase()
        return sumas.keys.filter { it.personaje == quien }.map { it.dia }.distinct().sortedDescending()
    }

    /**
     * Los mapas donde más cazó [personaje] en los días que se guardan (v1.236; el equipo según el mapa), de más a menos horas: los que
     * tienen [minimoS] o más, hasta [cuantos]. Sin lo que cazó por un objetivo.
     */
    @Synchronized fun mapasFrecuentes(personaje: String, cuantos: Int = 3, minimoS: Double = 3600.0): List<String> {
        val quien = personaje.trim().lowercase()
        return sumas.entries.filter { it.key.personaje == quien && it.key.mapa.isNotBlank() && !it.key.dirigido }.groupBy { it.key.mapa }
            .mapValues { (_, l) -> l.sumOf { it.value.segundos } }.filterValues { it >= minimoS }
            .entries.sortedByDescending { it.value }.take(cuantos).map { it.key }
    }

    /**
     * Lo que rinde [personaje] en [mapa] (solo o en grupo, [grupo]) con el equipo [equipo] frente al equipo anterior en ese mapa y en
     * esas condiciones: el último otro equipo con [MINIMO_S] o más cazando ahí, en los días que se guardan. null si con alguno de los
     * dos hay menos de eso. Sin lo que cazó por un objetivo.
     */
    @Synchronized fun comparar(personaje: String, mapa: String, equipo: String, grupo: Boolean): Comparacion? {
        val quien = personaje.trim().lowercase()
        val m = normalizarMapa(mapa)
        val porEquipo = sumas.filterKeys { it.personaje == quien && it.mapa == m && it.grupo == grupo && !it.dirigido }.entries
            .groupBy({ it.key.equipo }, { it.value }).mapValues { (_, l) -> l.fold(Suma()) { a, b -> a + b } }
        val ahora = porEquipo[equipo]?.takeIf { it.segundos >= MINIMO_S } ?: return null
        val (otro, antes) = porEquipo.filter { it.key != equipo && it.value.segundos >= MINIMO_S }.maxByOrNull { it.value.hasta } ?: return null
        return Comparacion(m, ahora, antes, otro, equipo)
    }

    @Synchronized fun aTexto(): String = JSONArray().apply {
        for ((k, s) in sumas) put(JSONObject().put("p", k.personaje).put("d", k.dia).put("m", k.mapa).put("e", k.equipo).put("g", k.grupo)
            .put("s", s.segundos).put("x", s.exp).put("a", s.abates).put("mu", s.muertes).put("po", s.pociones).put("h", s.hasta)
            .apply { if (k.dirigido) put("o", true) })
    }.toString()

    @Synchronized fun cargar(texto: String?) {
        sumas.clear(); ultimas.clear()
        if (texto.isNullOrBlank()) return
        runCatching {
            val a = JSONArray(texto)
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val k = Clave(o.optString("p"), o.optString("d"), o.optString("m"), o.optString("e"), o.optBoolean("g"), o.optBoolean("o"))
                if (k.personaje.isBlank() || k.dia.isBlank() || k.mapa.isBlank()) continue
                val s = Suma(o.optDouble("s", 0.0).takeIf { it.isFinite() && it >= 0 } ?: continue, o.optDouble("x", 0.0).takeIf { it.isFinite() } ?: 0.0,
                    o.optLong("a"), o.optInt("mu"), o.optInt("po"), o.optLong("h"))
                sumas[k] = (sumas[k] ?: Suma()) + s
            }
            sumas.keys.maxOfOrNull { it.dia }?.let { olvidar(it) }
        }
    }

    companion object {
        /** Los días que se guardan. */
        const val DIAS = 14
        /** Las sumas que se guardan como mucho (día, mapa, equipo y grupo de cada personaje). */
        const val MAXIMO = 2000
        /** Más que esto entre dos fotos (la app las toma cada 15 s): se vuelve a contar desde la última. */
        const val HUECO_MAXIMO_MS = 95_000L
        /** Lo mínimo cazando con cada equipo para comparar (30 min). */
        const val MINIMO_S = 30 * 60.0
        /** Lo puesto que cuenta: armas, armaduras, cascos y accesorios (sin la munición ni los trajes, que no cambian lo que rinde). */
        private const val RANURAS = 0x3FF

        private fun normalizarMapa(mapa: String) = mapa.substringBefore('@').removeSuffix(".gat")

        /** La firma de lo puesto: «ranura:objeto:refino:cartas», en orden de ranura (sin la munición ni los trajes). */
        fun firma(mochila: List<EnMochila>): String = mochila.filter { it.equipado && it.cantidad > 0 && it.puesto.toInt() and RANURAS != 0 }
            .sortedWith(compareBy({ it.puesto }, { it.itemId }))
            .joinToString(",") { o -> "${o.puesto.toInt() and RANURAS}:${o.itemId}:${o.refino}:${o.cartas.filter { it > 0 }.joinToString(".")}" }

        private data class Pieza(val ranura: Int, val itemId: Int, val refino: Int, val cartas: List<Int>)

        private fun piezas(firma: String): List<Pieza> = firma.split(',').mapNotNull { p ->
            val c = p.split(':')
            if (c.size < 3) return@mapNotNull null
            Pieza(c[0].toIntOrNull() ?: return@mapNotNull null, c[1].toIntOrNull() ?: return@mapNotNull null, c[2].toIntOrNull() ?: 0,
                c.getOrNull(3).orEmpty().split('.').mapNotNull { it.toIntOrNull() })
        }

        /**
         * Lo que cambió de [antes] a [ahora] (dos [firma]), dicho: «Botas +4 → +5», «Escudo en lugar de Broquel», «Cota de Malla con la
         * Carta X», «Rosario (antes, nada)», «sin Cinturón».
         */
        fun cambios(antes: String, ahora: String, nombre: (Int) -> String): List<String> {
            val a = piezas(antes)
            val b = piezas(ahora)
            fun conRefino(p: Pieza) = nombre(p.itemId) + (if (p.refino > 0) " +${p.refino}" else "")
            val l = ArrayList<String>()
            val tocadas = HashSet<Pieza>()
            for (p in b) {
                val pisa = a.filter { it.ranura and p.ranura != 0 }
                tocadas += pisa
                val misma = pisa.firstOrNull { it.itemId == p.itemId }
                when {
                    misma != null && misma.refino == p.refino && misma.cartas == p.cartas -> {}
                    misma != null -> {
                        if (misma.refino != p.refino) l += "${nombre(p.itemId)} +${misma.refino} → +${p.refino}"
                        val nuevas = p.cartas - misma.cartas.toSet()
                        if (nuevas.isNotEmpty()) l += "${nombre(p.itemId)} con ${nuevas.joinToString(" y ") { "la ${nombre(it)}" }}"
                    }
                    pisa.isEmpty() -> l += "${conRefino(p)} (antes, nada)"
                    else -> l += "${conRefino(p)} en lugar de ${pisa.joinToString(" y ") { conRefino(it) }}"
                }
            }
            for (p in a) if (p !in tocadas) l += "sin ${conRefino(p)}"
            return l
        }

        /** «45 min» o «3,2 h». */
        fun tiempo(segundos: Double): String =
            if (segundos < 3600) "${Math.round(segundos / 60)} min" else "${Despensa.horasEnTexto(segundos / 3600)} h"

        /** «3,2 h cazando · 1,250,000 EXP (390,000/h) · 2,100 monstruos (650/h) · 1 muerte · 45 pociones». */
        fun texto(s: Suma): String = "${tiempo(s.segundos)} cazando · ${"%,d".format(s.exp.toLong())} EXP " +
            "(${"%,d".format(s.porHora(s.exp).toLong())}/h) · ${"%,d".format(s.abates)} monstruos (${"%,d".format(s.porHora(s.abates.toDouble()).toLong())}/h) · " +
            "${s.muertes} ${if (s.muertes == 1) "muerte" else "muertes"} · ${s.pociones} ${if (s.pociones == 1) "poción" else "pociones"}"

        /**
         * La comparación dicha: lo de ahora y lo de antes por hora (EXP, abates, muertes y pociones), cuánto cambió y qué cambió del
         * equipo ([cambios]).
         */
        fun texto(c: Comparacion, nombreMapa: String, nombre: (Int) -> String): String {
            fun pct(ahora: Double, antes: Double) = if (antes <= 0) "" else " (%+d %%)".format(Math.round((ahora / antes - 1) * 100))
            fun uno(x: Double) = Despensa.horasEnTexto(x)
            val n = c.ahora; val v = c.antes
            val cambio = cambios(c.equipoAntes, c.equipoAhora, nombre).ifEmpty { listOf("lo mismo, en otro orden") }
            return "en $nombreMapa, con lo de ahora ${"%,d".format(n.porHora(n.exp).toLong())} EXP/h${pct(n.porHora(n.exp), v.porHora(v.exp))} y " +
                "${"%,d".format(n.porHora(n.abates.toDouble()).toLong())} monstruos/h${pct(n.porHora(n.abates.toDouble()), v.porHora(v.abates.toDouble()))} " +
                "(${tiempo(n.segundos)}); antes ${"%,d".format(v.porHora(v.exp).toLong())} EXP/h y ${"%,d".format(v.porHora(v.abates.toDouble()).toLong())} monstruos/h " +
                "(${tiempo(v.segundos)}). Muertes por hora: ${uno(v.porHora(v.muertes.toDouble()))} → ${uno(n.porHora(n.muertes.toDouble()))}; pociones por " +
                "hora: ${uno(v.porHora(v.pociones.toDouble()))} → ${uno(n.porHora(n.pociones.toDouble()))}. Cambió: ${cambio.joinToString(", ")}."
        }
    }
}

/**
 * La EXP ganada entre dos lecturas de la EXP base (v1.235). Si subió, la diferencia. Si bajó, una de dos:
 * - murió: el juego quita el 1 % de la EXP que pide el nivel (su wiki: «perde 1% da EXP necessária para o próximo nível»). No es
 *   ganancia: 0. Antes contaba como subir de nivel y sumaba casi un nivel entero a la EXP ganada;
 * - subió de nivel: lo que faltaba del nivel anterior más lo de ahora.
 * Se distinguen por cuánto bajó: al morir, el 1 % de lo que pide el nivel (se acepta hasta el 2 %); al subir, casi todo.
 * [curva]: la de la wiki («baseExpParaNivel[n] = EXP para sair do nivel n para o n+1»): lo que pide el nivel de ahora es `curva[nivel]`
 * y lo que pedía el anterior, `curva[nivel - 1]`. v1.323: la muerte se medía con lo del nivel anterior, y en el 50, donde la curva más que
 * se duplica (102.468 → 230.508; trascendido, 174.196 → 852.880), el 1 % pasaba del 2 % del anterior: la muerte contaba como subir de
 * nivel y sumaba de 100.000 a 228.000 de EXP que nunca se ganó (trascendido, de 165.000 a 844.000): en la EXP por hora, en cuánto falta
 * para el nivel y en lo que recuerda de cada mapa.
 */
object ExpGanada {
    fun entre(antes: Long, ahora: Long, nivel: Int, curva: List<Long>): Double {
        if (ahora >= antes) return (ahora - antes).toDouble()
        val pide = curva.getOrNull(nivel - 1) ?: curva.getOrNull(nivel) ?: 0L
        val delNivel = maxOf(pide, curva.getOrNull(nivel) ?: 0L)
        if (delNivel > 0 && antes - ahora <= delNivel / 50) return 0.0
        return (maxOf(0L, pide - antes) + ahora).toDouble()
    }
}
