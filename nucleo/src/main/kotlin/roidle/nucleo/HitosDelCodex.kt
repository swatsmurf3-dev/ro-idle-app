package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * Los escalones del Codex de cada especie (v1.317): cada [porEscalon] puntos de talento al llegar a 300, 1.000, 5.000 y 20.000 derrotas
 * de un monstruo común (los mini chefes y los MVP tienen otra escalera). Lo trae el mismo retrato del Codex que lee [PuntosDelCodex]
 * (ZC 4067 `v: 2`): `especies` [{mobId, abates, degraus, garantidos}] y `ganhoDePontos` {porDegrau, degraus, degrausPorCategoria
 * {comum, miniChefe, mvp}}; un parcial (`v: 3`) trae solo las especies que cambiaron, como `trocarEspecies` del cliente.
 *
 * Para elegir el mapa: una especie que todavía no tiene sus primeros escalones da puntos pronto; una que ya pasó los 5.000, casi nada.
 * Los puntos se gastan en el atributo que más rinde ([PuntosDelCodex.rinde]: el % de daño, de aguante… por punto); [rindePunto] es el
 * del mejor ahora, y lo pone la sesión al guardar.
 */
data class HitosDelCodex(
    /** Lo de cada especie con derrotas: las derrotas y los escalones hechos (con los garantidos). */
    val especies: Map<Int, Especie>,
    /** Los escalones de cada categoría del servidor (`comum`, `miniChefe`, `mvp`) y los de todas si no la dice. */
    val porCategoria: Map<String, List<Int>>, val general: List<Int>,
    val porEscalon: Int,
    /** Lo que rinde un punto en el mejor atributo que se puede subir (0: todos en el tope o el Codex no se gasta solo). */
    val rindePunto: Double = 0.0,
) {
    data class Especie(val derrotas: Long, val escalones: Int)

    fun escalones(categoria: String): List<Int> = porCategoria[categoria]?.takeIf { it.isNotEmpty() } ?: general

    /** Los puntos que se ganan matando [porHora] de [mob] por hora durante [horas], con la escalera de [categoria]. */
    fun puntos(mob: Int, porHora: Double, horas: Double, categoria: String = COMUN): Int {
        val tabla = escalones(categoria)
        if (tabla.isEmpty() || porHora <= 0 || horas <= 0) return 0
        val e = especies[mob]
        val ya = e?.derrotas ?: 0L
        val hechos = e?.escalones ?: tabla.count { it <= ya }
        val hasta = ya + porHora * horas
        return tabla.drop(hechos.coerceAtLeast(0)).count { it <= hasta } * porEscalon
    }

    /** Para el diagnóstico. */
    fun resumen(): String {
        val hechos = especies.values.sumOf { it.escalones }
        return "${especies.size} especie${if (especies.size == 1) "" else "s"} con derrotas, $hechos ${if (hechos == 1) "escalón" else "escalones"} " +
            "($porEscalon punto${if (porEscalon == 1) "" else "s"} cada uno; comunes: ${escalones(COMUN).joinToString(" · ")})" +
            if (rindePunto > 0) " · un punto da ${"%.2f".format(java.util.Locale.ROOT, rindePunto).replace('.', ',')} en su mejor atributo" else " · sin atributo que subir"
    }

    companion object {
        const val COMUN = "comum"

        /** Los escalones se cuentan en lo que se caza en estas horas: más allá, el mapa ya habrá cambiado. */
        const val HORAS = 5.0
        /** Un punto del Codex es para siempre: vale lo que da en estas horas de caza (lo que se pierde por ir a buscarlo se recupera antes). */
        const val HORAS_DE_VALOR = 20.0
        /** Como mucho esta parte de la EXP del mapa: un desempate, no la razón para ir a un mapa que rinde mucho menos. */
        const val TOPE = 0.1

        private fun JSONObject.numero(k: String): Double? = (opt(k) as? Number)?.toDouble()?.takeIf { it.isFinite() }

        private fun tabla(a: JSONArray?): List<Int> =
            if (a == null) emptyList() else (0 until a.length()).mapNotNull { (a.opt(it) as? Number)?.toInt()?.takeIf { n -> n > 0 } }.sorted()

        private fun especies(a: JSONArray?): Map<Int, Especie> {
            if (a == null) return emptyMap()
            val m = LinkedHashMap<Int, Especie>()
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val mob = o.numero("mobId")?.toInt()?.takeIf { it > 0 } ?: continue
                m[mob] = Especie((o.numero("abates") ?: 0.0).toLong().coerceAtLeast(0), (o.numero("degraus") ?: 0.0).toInt().coerceAtLeast(0))
            }
            return m
        }

        private fun ganho(g: JSONObject?, antes: HitosDelCodex?): Triple<Map<String, List<Int>>, List<Int>, Int> {
            if (g == null) return Triple(antes?.porCategoria.orEmpty(), antes?.general.orEmpty(), antes?.porEscalon ?: 1)
            val pc = g.optJSONObject("degrausPorCategoria")
            val porCategoria = pc?.keys()?.asSequence()?.associateWith { tabla(pc.optJSONArray(it)) }?.filterValues { it.isNotEmpty() }
                ?: antes?.porCategoria.orEmpty()
            val general = tabla(g.optJSONArray("degraus")).ifEmpty { antes?.general.orEmpty() }
            val porEscalon = g.numero("porDegrau")?.toInt()?.takeIf { it > 0 } ?: antes?.porEscalon ?: 1
            return Triple(porCategoria, general, porEscalon)
        }

        /** Del retrato del Codex (`v: 2`); null si no lo es o no trae la escalera. */
        fun leer(j: JSONObject): HitosDelCodex? {
            if (!PuntosDelCodex.esRetrato(j)) return null
            val (porCategoria, general, porEscalon) = ganho(j.optJSONObject("ganhoDePontos"), null)
            if (porCategoria.isEmpty() && general.isEmpty()) return null
            return HitosDelCodex(especies(j.optJSONArray("especies")), porCategoria, general, porEscalon)
        }

        /** Un parcial (`v: 3`): las especies que trae reemplazan a las suyas y se suman las nuevas (como `trocarEspecies`). */
        fun aplicar(h: HitosDelCodex, j: JSONObject): HitosDelCodex {
            if (!PuntosDelCodex.esParcial(j)) return h
            val nuevas = especies(j.optJSONArray("especies"))
            val g = j.optJSONObject("ganhoDePontos") ?: j.optJSONObject("campos")?.optJSONObject("ganhoDePontos")
            val (porCategoria, general, porEscalon) = ganho(g, h)
            return h.copy(especies = if (nuevas.isEmpty()) h.especies else h.especies + nuevas, porCategoria = porCategoria, general = general,
                porEscalon = porEscalon)
        }

        /** El mejor [PuntosDelCodex.rinde] de los atributos que todavía se pueden subir (los trabados por otra cosa que los puntos, no). */
        fun mejorRinde(e: PuntosDelCodex.Estado?, pesos: Map<String, Double>): Double =
            e?.ejes?.filter { (e.tope <= 0 || it.nivel < e.tope) && (it.recusa == null || PuntosDelCodex.faltanPuntos(it.recusa)) }
                ?.maxOfOrNull { PuntosDelCodex.rinde(it, pesos) }?.coerceAtLeast(0.0) ?: 0.0

        /**
         * Lo que valen en EXP por hora los escalones del Codex de [mapa] matando [abatesHora] (sin [evitar] ni los jefes, por cuántos hay de
         * cada uno): los puntos de [HORAS] por hora, cada uno [rindePunto] % de la EXP del mapa durante [HORAS_DE_VALOR] horas; como mucho
         * [TOPE] de la EXP. 0 sin el retrato o sin nada que subir.
         */
        fun expHora(h: HitosDelCodex?, mapa: String, abatesHora: Double, expHora: Double, evitar: Set<Int>, datos: DatosDelJuego): Double {
            if (h == null || h.rindePunto <= 0 || abatesHora <= 0 || expHora <= 0) return 0.0
            val atacados = datos.mapas[mapa]?.spawn.orEmpty().filter { (id, n) -> n > 0 && id !in evitar && datos.monstruo(id, mapa)?.jefe == false }
            val total = atacados.sumOf { it.second }.toDouble()
            if (total <= 0) return 0.0
            val puntos = atacados.groupBy { it.first }.entries.sumOf { (mob, l) -> h.puntos(mob, abatesHora * l.sumOf { it.second } / total, HORAS) }
            if (puntos <= 0) return 0.0
            return minOf(puntos / HORAS * h.rindePunto / 100.0 * expHora * HORAS_DE_VALOR, TOPE * expHora)
        }

        /** Lo último de cada personaje (por su nombre), con lo que rinde su punto: lo guarda la sesión al leer el Codex. */
        private val deCadaUno = java.util.concurrent.ConcurrentHashMap<String, HitosDelCodex>()

        fun guardar(nombre: String, h: HitosDelCodex?) {
            if (nombre.isBlank()) return
            if (h == null) deCadaUno.remove(nombre) else deCadaUno[nombre] = h
        }

        fun de(nombre: String?): HitosDelCodex? = nombre?.let { deCadaUno[it] }

        /** Para las pruebas. */
        fun olvidarTodo() = deCadaUno.clear()
    }
}
