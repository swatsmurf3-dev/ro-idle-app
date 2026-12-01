package roidle.nucleo

import org.json.JSONObject

/**
 * El daño de cada habilidad corregido con lo que se ve en el juego (v1.192). El motor calcula el daño con las fórmulas del juego, pero
 * hasta ahora solo corregía un factor general de ritmo por mapa: si una fórmula se equivocaba (un bono que no conoce, una regla del
 * servidor), elegía habilidad, mapa y equipo con un número malo. Aquí se compara, en el mapa de ahora y contra los monstruos que caza,
 * el daño medio que muestra cada uso (la observación de combate: daño mostrado entre impactos, fallos incluidos) con el que calcula el
 * motor para ese mismo uso, y el cociente entra en [Luchador.habExtra].
 *
 * Con cuidado: hacen falta [MIN_IMPACTOS] usos; el factor se acerca a 1 con pocas muestras ([PESO_PREVIO] usos «virtuales» en 1) y no
 * sale de [MINIMO]–[MAXIMO]. Esconjurar no se ajusta (mata o no; no muestra daño).
 */
object AjusteMedido {
    const val MIN_IMPACTOS = 30L
    const val PESO_PREVIO = 60.0
    const val MINIMO = 0.5
    const val MAXIMO = 2.0

    data class Factor(val skill: Int, val factor: Double, val impactos: Long, val medido: Double, val calculado: Double) {
        fun texto(nombre: String): String = "$nombre ×%.2f (medido %,.0f por uso contra %,.0f calculado, %d usos)".format(factor, medido, calculado, impactos)
    }

    /**
     * Los factores de [habilidades] de [yo] (sus números SIN ajuste previo) en [mapa], contra los monstruos que no ignora ([evitar]).
     * [observado]: el JSON de la observación de combate (filas por mapa, habilidad y sentido).
     */
    fun factores(yo: Luchador, habilidades: List<HabilidadOfensiva>, observado: JSONObject?, mapa: String, datos: DatosDelJuego,
                 evitar: Set<Int> = emptySet()): List<Factor> {
        val t = datos.combate ?: return emptyList()
        val filas = observado?.optJSONArray("filas") ?: return emptyList()
        val base = mapa.substringBefore('@').removeSuffix(".gat")
        val spawn = datos.mapas[base]?.spawn.orEmpty().mapNotNull { (id, n) -> datos.monstruos[id]?.takeIf { !it.jefe && it.id !in evitar }?.let { it to n } }
        if (spawn.isEmpty()) return emptyList()
        val total = spawn.sumOf { it.second }.toDouble()
        val peleas = spawn.map { (m, n) -> MotorDeCaza.pelea(yo, m, t, 1.0, 100) { 0 } to n / total }
        val porSkill = HashMap<Int, Pair<Long, Long>>()
        for (i in 0 until filas.length()) {
            val x = filas.optJSONObject(i) ?: continue
            if (x.optString("sentido") != "propio" || x.optString("mapa") != base) continue
            val id = x.optInt("id")
            if (id <= 0 || x.optLong("impactos") <= 0) continue
            val (d, n) = porSkill[id] ?: (0L to 0L)
            porSkill[id] = d + x.optLong("dano") to n + x.optLong("impactos")
        }
        return porSkill.mapNotNull { (id, dn) ->
            val (dano, impactos) = dn
            if (impactos < MIN_IMPACTOS || dano <= 0 || id == 77) return@mapNotNull null
            val h = habilidades.firstOrNull { it.id == id } ?: return@mapNotNull null
            val calculado = peleas.sumOf { (p, w) -> EstrategiaDeHabilidades.danoPorUso(yo, p, h, t) * w }
            if (calculado <= 0 || calculado.isNaN()) return@mapNotNull null
            val medido = dano.toDouble() / impactos
            val crudo = medido / calculado
            val f = (1 + (crudo - 1) * impactos / (impactos + PESO_PREVIO)).coerceIn(MINIMO, MAXIMO)
            Factor(id, f, impactos, medido, calculado)
        }.sortedBy { it.skill }
    }

    /** [yo] con los factores aplicados (multiplican lo que ya hubiera en [Luchador.habExtra]). */
    fun aplicar(yo: Luchador, factores: Map<Int, Double>): Luchador =
        if (factores.isEmpty()) yo else yo.copy(habExtra = yo.habExtra + factores.mapValues { (k, v) -> v * (yo.habExtra[k] ?: 1.0) })
}
