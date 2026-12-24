package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * Los hitos del Codex (v1.338; guía «Codex»: «Metas por monstro (degraus)»). El Codex cuenta cuántos monstruos de cada especie derrotó
 * la cuenta («os abates de todos os seus personagens somam») y cada hito cumplido da puntos: los comunes a los 300, 1.000, 5.000 y
 * 20.000; los mini jefes a los 200, 5.000 y 10.000; los MVP a los 2, 10 y 20. Los puntos compran los atributos de [PuntosDelCodex], que
 * valen para todos los personajes de la cuenta y no se pierden.
 *
 * Lo que manda el servidor en el retrato del Codex (ZC 4067, `v: 2`; el mismo que la app ya pide para gastar los puntos), como lo lee el
 * cliente 2.0.0-20261223 (`contadoresDasEspecies`, `degrausDaCategoria`, `tabelaDeDegraus`): `especies` (por `mobId`: `abates` y
 * `degraus`, los hitos ya cumplidos) y `ganhoDePontos` (`degraus`, `degrausPorCategoria.comum` y `porDegrau`, los puntos de cada hito).
 * En los parciales (`v: 3`), `especies` trae solo las que cambiaron y `campos` reemplaza campos enteros.
 *
 * Al elegir mapa, lo que falta para el siguiente hito de cada especie que el bot caza ahí suma, como la Jornada de Midgard ([Jornada]):
 * los puntos que da, a lo que valen para el personaje, repartidos en lo que tarda en llegar.
 */
object HitosDelCodex {
    /** Lo que el Codex dice de una especie: los monstruos derrotados por la cuenta y los hitos ya cumplidos. */
    data class Especie(val abates: Long, val hitos: Int)

    /** [comunes] y [minis]: los hitos de un monstruo común y de un mini jefe; [porHito]: los puntos que da cada uno. */
    data class Estado(val especies: Map<Int, Especie>, val comunes: List<Long> = HITOS_COMUNES, val minis: List<Long> = HITOS_MINIS, val porHito: Int = 1)

    /** Los hitos según la guía del juego, por si el servidor no los manda. */
    val HITOS_COMUNES = listOf(300L, 1_000L, 5_000L, 20_000L)
    val HITOS_MINIS = listOf(200L, 5_000L, 10_000L)

    private fun especies(a: JSONArray?): Map<Int, Especie>? = a?.let { l ->
        (0 until l.length()).mapNotNull { l.optJSONObject(it) }.mapNotNull { o ->
            val mob = (o.opt("mobId") as? Number)?.toInt()?.takeIf { it > 0 } ?: return@mapNotNull null
            mob to Especie(o.optLong("abates", 0).coerceAtLeast(0), o.optInt("degraus", 0).coerceAtLeast(0))
        }.toMap()
    }

    private fun hitos(a: JSONArray?): List<Long>? = a?.let { l -> (0 until l.length()).map { l.optLong(it, 0) }.filter { it > 0 }.sorted().takeIf { it.isNotEmpty() } }

    /**
     * Lee de un mensaje del Codex (retrato o parcial) lo de los hitos, sobre lo que ya se sabía ([antes]). El retrato reemplaza la lista
     * de especies; el parcial cambia solo las que trae. Null mientras el servidor no haya mandado ninguna especie: sin eso no se sabe
     * cuántos derrotó la cuenta, y la elección de mapa sigue como siempre.
     */
    fun leer(j: JSONObject, antes: Estado?): Estado? {
        val campos = j.optJSONObject("campos")
        val retrato = PuntosDelCodex.esRetrato(j)
        if (!retrato && !PuntosDelCodex.esParcial(j)) return antes
        // Como el cliente (`aplicarParcialDoCodex`): las que trae el parcial cambian las suyas sobre lo de antes; si no trae, vale el
        // campo entero de `campos`.
        val cambiadas = if (retrato) null else especies(j.optJSONArray("especies"))
        val lista = when {
            retrato -> especies(j.optJSONArray("especies"))
            cambiadas != null -> antes?.especies.orEmpty() + cambiadas
            else -> especies(campos?.optJSONArray("especies")) ?: antes?.especies
        } ?: return null
        val g = if (retrato) j.optJSONObject("ganhoDePontos") else campos?.optJSONObject("ganhoDePontos")
        // Los hitos de cada categoría: los del catálogo de especies o los de `ganhoDePontos` (`degrausDaCategoria` del cliente).
        val porCategoria = (if (retrato) j.optJSONObject("catalogoDeEspecies") else campos?.optJSONObject("catalogoDeEspecies"))?.optJSONObject("degrausPorCategoria")
            ?: g?.optJSONObject("degrausPorCategoria")
        return Estado(lista,
            hitos(porCategoria?.optJSONArray("comum")) ?: hitos(g?.optJSONArray("degraus")) ?: antes?.comunes ?: HITOS_COMUNES,
            hitos(porCategoria?.optJSONArray("miniChefe")) ?: antes?.minis ?: HITOS_MINIS,
            g?.optInt("porDegrau", 0)?.takeIf { it > 0 } ?: antes?.porHito ?: 1)
    }

    /** El siguiente hito de una especie: su monstruo, cuántos faltan, la meta y los puntos que da. */
    data class Hito(val mob: Int, val nombre: String, val faltan: Long, val meta: Long, val puntos: Int)

    /**
     * El siguiente hito de cada especie que el bot caza en un mapa ([spawn]: sus monstruos y cuántos hay; sin los de [evitar] ni los MVP,
     * que el bot no ataca; los mini jefes, con sus hitos). Una especie que el Codex todavía no cuenta va desde cero. Sin [e], ninguno.
     */
    fun pendientes(e: Estado?, spawn: List<Pair<MonstruoInfo, Int>>, evitar: Set<Int>): List<Hito> {
        e ?: return emptyList()
        return spawn.filter { (mo, n) -> !mo.jefe && mo.id !in evitar && n > 0 }.map { it.first }.distinctBy { it.id }.mapNotNull { mo ->
            val x = e.especies[mo.id] ?: Especie(0, 0)
            // El siguiente: el primero que todavía no cumplió (el cliente: el hito número `degraus`) y que sus derrotados no alcanzan.
            val meta = (if (mo.mini) e.minis else e.comunes).drop(x.hitos).firstOrNull { it > x.abates } ?: return@mapNotNull null
            Hito(mo.id, mo.nombre, meta - x.abates, meta, e.porHito)
        }
    }

    /** Las horas de caza que se le cuentan a lo que da un punto del Codex (da para siempre; se cuenta corto, para no perseguir puntos). */
    const val HORIZONTE_HORAS = 100.0

    /** Lo más que los hitos le suman a un mapa: la cuarta parte de su EXP (deciden entre mapas parejos; no llevan a uno malo). */
    const val TOPE = 0.25

    /**
     * Lo que rinde un punto del Codex para el personaje, como parte de lo que hace (0,005 = medio % más): el siguiente nivel del atributo
     * que más le da por punto con sus [pesos] ([PuntosDelCodex.rinde]). 0 sin el estado de sus puntos o con todo en el tope.
     */
    fun valorDelPunto(puntos: PuntosDelCodex.Estado?, pesos: Map<String, Double>): Double {
        puntos ?: return 0.0
        return (puntos.ejes.filter { puntos.tope <= 0 || it.nivel < puntos.tope }.maxOfOrNull { PuntosDelCodex.rinde(it, pesos) } ?: 0.0).coerceAtLeast(0.0) / 100.0
    }

    /**
     * La EXP por hora que suman los hitos de un mapa cazando a [abatesHora] y ganando [expHoraDelMapa]: cada hito, sus puntos por lo que
     * vale el punto ([valorDelPunto]: esa parte de su EXP durante [HORIZONTE_HORAS]), repartido en lo que tarda en juntar los que faltan
     * de SU monstruo ([parte]: qué parte de los abates es; como en la Jornada, no menos de [Jornada.HORAS_MINIMAS]). Hasta [TOPE].
     */
    fun expHora(hitos: List<Hito>, abatesHora: Double, expHoraDelMapa: Double, valorDelPunto: Double, parte: (Int?) -> Double): Double {
        if (hitos.isEmpty() || abatesHora <= 0 || expHoraDelMapa <= 0 || valorDelPunto <= 0) return 0.0
        val suma = hitos.sumOf { h ->
            val ritmo = abatesHora * parte(h.mob)
            if (ritmo <= 0 || h.faltan <= 0) 0.0 else h.puntos * valorDelPunto * HORIZONTE_HORAS / maxOf(h.faltan / ritmo, Jornada.HORAS_MINIMAS)
        }
        return expHoraDelMapa * suma.coerceAtMost(TOPE)
    }

    /** Lo mismo desde el estado: los hitos de lo que el bot caza en el mapa ([spawn] sin [evitar]). */
    fun expHora(e: Estado?, spawn: List<Pair<MonstruoInfo, Int>>, evitar: Set<Int>, abatesHora: Double, expHoraDelMapa: Double, valorDelPunto: Double): Double =
        if (e == null || valorDelPunto <= 0) 0.0 else expHora(pendientes(e, spawn, evitar), abatesHora, expHoraDelMapa, valorDelPunto, Jornada.partes(spawn, evitar))

    /** «Codex: faltan 40 Poring para los 300 (+1 punto) y 120 Lunático para los 1.000 (+1 punto)»; vacío sin hitos. Los más cercanos primero. */
    fun texto(hitos: List<Hito>, cuantos: Int = 3): String {
        if (hitos.isEmpty()) return ""
        fun n(x: Long) = String.format(java.util.Locale.US, "%,d", x).replace(',', '.')
        val cerca = hitos.sortedBy { it.faltan }.take(cuantos)
        return "Codex: faltan " + cerca.joinToString(", ") { "${n(it.faltan)} ${it.nombre} para los ${n(it.meta)} (+${it.puntos} punto${if (it.puntos == 1) "" else "s"})" } +
            (if (hitos.size > cerca.size) " y ${hitos.size - cerca.size} más" else "")
    }
}
