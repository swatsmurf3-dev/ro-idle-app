package roidle.nucleo

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * El riesgo como probabilidad de morir, no como promedio: simula muchas horas de caza abate por
 * abate, con azar (golpes que fallan o entran, daño variable, a veces un monstruo agresivo más que se
 * suma), regeneración y pociones tomadas al bajar de un % de HP. Así se puede elegir la poción y el
 * umbral que menos cuestan sin pasar de un tope de muertes por hora.
 */
object SimuladorDeRiesgo {
    data class Resultado(
        val pocion: Pocion,
        /** % de HP al que toma poción. */
        val umbral: Int,
        val muertesPorHora: Double,
        val pocionesHora: Double,
        val costoHora: Double,
    ) {
        val pctMorirHora: Double get() = min(100.0, muertesPorHora * 100)
    }

    data class Eleccion(val mejor: Resultado, val todas: List<Resultado>, val razon: String)

    /**
     * Simula [horas] de caza en [mapa] con [pocion] tomada al [umbral] % de HP. [semilla] fija el azar
     * (mismo resultado cada vez que se pide lo mismo).
     */
    fun simular(
        mapa: String, yo: Luchador, datos: DatosDelJuego, catalogo: Catalogo?, evitar: Set<Int>,
        pocion: Pocion, umbral: Int, horas: Double = 30.0, semilla: Int = 7, calibracion: Double = 1.0,
        habilidades: List<HabilidadOfensiva>? = null, spMax: Int = 0,
    ): Resultado? {
        val r = MotorDeCaza.rendimiento(mapa, yo, datos, catalogo, evitar, pocion, calibracion, null, habilidades, spMax) ?: return null
        val info = datos.mapas[mapa] ?: return null
        val cuantos = info.spawn.toMap()
        val peleas = r.peleas
        val pesos = peleas.map { (cuantos[it.monstruo.id] ?: 1).toDouble() }
        val total = pesos.sum().takeIf { it > 0 } ?: return null
        // Agresivos que no son el objetivo pero te atacan si pasan cerca: la probabilidad de que uno se sume a una pelea (la misma
        // cuenta que usa el motor para el riesgo de cada mapa).
        val ag = MotorDeCaza.agresivos(mapa, datos)
        val agresivos = ag.lista
        val pSuma = ag.pSuma
        val busqueda = max(0.5, r.segPorAbate - peleas.indices.sumOf { peleas[it].segundos * pesos[it] } / total)
        // Lo natural solo bajo el 50 % de peso (como en el motor) y lo que te curan.
        val regenSeg = MotorDeCaza.regenSeg(yo)
        val cura = pocion.curaProm * (1 + yo.atributos.vit * 0.02)
        val rnd = Random(semilla)
        fun elegir(): Int { var x = rnd.nextDouble() * total; for (i in pesos.indices) { x -= pesos[i]; if (x <= 0) return i }; return pesos.size - 1 }
        fun golpeDe(m: MonstruoInfo): Double {
            val crudo = m.atkMin + rnd.nextDouble() * max(0, m.atkMax - m.atkMin)
            return max(1.0, crudo * (100 - yo.defEquipo.coerceIn(0, 99)) / 100.0 - MotorDeCaza.defensaVit(yo.defVit) * (0.7 + 0.6 * rnd.nextDouble()))
        }
        fun teAcierta(m: MonstruoInfo) = ((80.0 + m.nivel + m.dex - yo.flee).coerceIn(5.0, 100.0)) / 100.0 * (1 - yo.bloqueo)

        var hp = yo.hpMax.toDouble()
        var t = 0.0
        val fin = horas * 3600
        var muertes = 0
        var pociones = 0
        val limite = yo.hpMax * umbral / 100.0
        while (t < fin) {
            val p = peleas[elegir()]
            val m = p.monstruo
            // Duración con azar: los golpes que fallan alargan; un crítico o buen daño acortan.
            val dur = max(yo.intervaloSeg, p.segundos * (0.7 + 0.6 * rnd.nextDouble()))
            val atacantes = ArrayList<MonstruoInfo>()
            if (m.ataca) atacantes += m
            // El que se suma, según cuántos hay de cada uno (como el motor): uno fuerte entre 50 débiles casi nunca es él.
            if (agresivos.isNotEmpty() && rnd.nextDouble() < pSuma) {
                var x = rnd.nextDouble() * ag.cuantos
                atacantes += (agresivos.firstOrNull { (_, n) -> x -= n; x <= 0 } ?: agresivos.last()).first
            }
            // Se pelea en pasos de 0,5 s: golpes recibidos, regeneración y poción.
            var s = 0.0
            val proximos = atacantes.map { a -> rnd.nextDouble() * a.intervaloMs / 1000.0 }.toDoubleArray()
            val expuesto = if (yo.aDistancia) yo.intervaloSeg else 0.0
            while (s < dur) {
                val paso = min(0.5, dur - s)
                s += paso
                for (i in atacantes.indices) {
                    val a = atacantes[i]
                    while (proximos[i] <= s) {
                        if (s > expuesto && rnd.nextDouble() < teAcierta(a)) hp -= golpeDe(a)
                        proximos[i] += a.intervaloMs / 1000.0
                    }
                }
                hp = min(yo.hpMax.toDouble(), hp + regenSeg * paso)
                if (hp <= 0) break
                if (hp < limite) { hp = min(yo.hpMax.toDouble(), hp + cura * (0.8 + 0.4 * rnd.nextDouble())); pociones++ }
            }
            t += s
            if (hp <= 0) { muertes++; hp = yo.hpMax.toDouble(); t += 60; continue }
            hp = min(yo.hpMax.toDouble(), hp + regenSeg * busqueda)
            t += busqueda
        }
        val h = t / 3600
        return Resultado(pocion, umbral, muertes / h, pociones / h, pociones / h * pocion.precio)
    }

    /**
     * La poción y el umbral más baratos con menos de [topeMuertesHora] muertes por hora; si ninguno lo
     * logra, el que menos muere. [pociones]: las que se pueden comprar o se tienen.
     */
    fun elegir(
        mapa: String, yo: Luchador, datos: DatosDelJuego, catalogo: Catalogo?, evitar: Set<Int>,
        pociones: List<Pocion>, umbrales: List<Int> = listOf(30, 40, 50, 60, 70), topeMuertesHora: Double = 0.01,
        horas: Double = 20.0, calibracion: Double = 1.0, habilidades: List<HabilidadOfensiva>? = null, spMax: Int = 0,
    ): Eleccion? {
        val todas = pociones.distinctBy { it.id }.flatMap { p ->
            umbrales.mapNotNull { u -> simular(mapa, yo, datos, catalogo, evitar, p, u, horas, 7, calibracion, habilidades, spMax) }
        }
        if (todas.isEmpty()) return null
        val seguras = todas.filter { it.muertesPorHora <= topeMuertesHora }
        val mejor = seguras.minWithOrNull(compareBy<Resultado>({ it.costoHora }, { it.muertesPorHora }, { it.umbral }))
            ?: todas.minWith(compareBy({ it.muertesPorHora }, { it.costoHora }))
        val razon = if (mejor in seguras)
            "${mejor.pocion.nombre} al ${mejor.umbral}% de HP: ${"%.1f".format(mejor.pocionesHora)} pociones/h (${"%,.0f".format(mejor.costoHora)} z/h) y ${"%.2f".format(mejor.pctMorirHora)}% de morir por hora"
        else "ninguna combinación baja de ${"%.0f".format(topeMuertesHora * 100)}% de morir por hora; la más segura: ${mejor.pocion.nombre} al ${mejor.umbral}% (${"%.1f".format(mejor.pctMorirHora)}%/h)"
        return Eleccion(mejor, todas, razon)
    }
}
