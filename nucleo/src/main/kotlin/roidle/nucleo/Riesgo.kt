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
        return simular(r, yo, datos, pocion, umbral, horas, semilla)
    }

    /**
     * Lo mismo con lo que da el mapa ya calculado ([r], con las habilidades y la calibración con que se eligió: las peleas no dependen
     * de la poción ni del umbral). v1.186: la elección de mapa simulaba cada mapa otra vez, sin tus habilidades ni tu calibración.
     */
    fun simular(r: Rendimiento, yo: Luchador, datos: DatosDelJuego, pocion: Pocion, umbral: Int, horas: Double = 30.0, semilla: Int = 7): Resultado? {
        val mapa = r.mapa
        val info = datos.mapas[mapa] ?: return null
        val cuantos = info.spawn.toMap()
        val peleas = r.peleas
        val pesos = DoubleArray(peleas.size) { (cuantos[peleas[it].monstruo.id] ?: 1).toDouble() }
        val total = pesos.sum().takeIf { it > 0 } ?: return null
        // Agresivos que no son el objetivo pero te atacan si pasan cerca: la probabilidad de que uno se sume a una pelea (la misma
        // cuenta que usa el motor para el riesgo de cada mapa).
        val ag = MotorDeCaza.agresivos(mapa, datos)
        val agresivos = ag.lista
        val pSuma = ag.pSuma
        val cuantosAg = ag.cuantos
        // Los que el bot ignora no se suman a una pelea y se van: se quedan encima todo el rato (v1.271, [Rendimiento.ignoradosEncima]; el
        // mismo modelo del motor). El que se suma es uno de los que mata.
        val atacados = peleas.mapTo(HashSet()) { it.monstruo.id }
        val pila = r.ignoradosEncima.dps
        // Lo que no es pelea en cada abate (las peleas de [r] son las de un monstruo normal; el ciclo trae el 2 % de los Elite).
        // El ciclo es el de una pelea: con una de área cada pelea da varios abates (v1.188).
        val busqueda = max(0.5, r.segPorAbate * r.abatesPorPelea - peleas.indices.sumOf { peleas[it].segundos * pesos[it] } / total * MotorDeCaza.ELITE_PROMEDIO)
        // Lo natural solo bajo el 70 % de peso (como en el motor) y lo que te curan.
        val regenSeg = MotorDeCaza.regenSeg(yo)
        val cura = pocion.curaProm * yo.multPocion
        val hpMax = yo.hpMax.toDouble()
        val rnd = Random(semilla)
        fun elegir(): Int { var x = rnd.nextDouble() * total; for (i in pesos.indices) { x -= pesos[i]; if (x <= 0) return i }; return pesos.size - 1 }
        // Lo de cada monstruo, calculado una vez (v1.186: antes en cada golpe y con listas nuevas en cada pelea).
        // Como el motor del juego (v1.217): su ATK al azar entre el mínimo y el máximo − 1, tu DEF en % (hasta 100), tu defensa por VIT con
        // su parte al azar, lo que quitan tus cartas, su corte (los de la «escada alta») y lo medido en el juego; antes aquí faltaban el
        // corte y lo medido, y el riesgo simulado no era el del cálculo.
        val defMult = (100 - yo.defEquipo.coerceIn(0, 100)) / 100.0
        val (vitFijo, vitAzar) = MotorDeCaza.defensaVitPartes(yo.defVit)
        val aciertoPelea = DoubleArray(peleas.size) { MotorDeCaza.teAcierta(yo, peleas[it].monstruo) }
        val aciertoAg = DoubleArray(agresivos.size) { MotorDeCaza.teAcierta(yo, agresivos[it].first) }
        fun golpeDe(m: MonstruoInfo): Double {
            val crudo = if (m.atkMax > m.atkMin) m.atkMin + rnd.nextInt(m.atkMax - m.atkMin) else m.atkMin
            val defVit = vitFijo + (if (vitAzar > 0) rnd.nextInt(vitAzar + 1) else 0)
            // Lo que quitan las cartas y el equipo del daño que recibes (por raza, tamaño, elemento y clase), como en el motor (v1.188).
            val tras = max(1.0, (crudo * defMult - defVit) * yo.efectos.reduccion(m))
            return max(1.0, tras * m.corte) * yo.recibidoMedido
        }
        // Hasta dos atacantes por pelea: el que matas (si ataca) y un agresivo que se suma.
        val atacante = arrayOfNulls<MonstruoInfo>(2)
        val acierto = DoubleArray(2)
        val intervalo = DoubleArray(2)
        val proximo = DoubleArray(2)
        val expuesto = if (yo.aDistancia) yo.intervaloSeg else 0.0

        var hp = hpMax
        var t = 0.0
        val fin = horas * 3600
        var muertes = 0
        var pociones = 0
        val limite = yo.hpMax * umbral / 100.0
        // Un trago cada 0,8 s como mucho (v1.313): el motor del juego espera eso entre una poción y otra (`RECARGA_ENTRE_POCOES_MS`), como
        // [Aguante]. Antes tomaba una en cada paso de 0,5 s: un 60 % más de cura que en el juego cuando la vida no se sostiene.
        val trago = Aguante.TRAGO_MS / 1000.0
        var proxTrago = 0.0
        // Siempre todas las horas: un corte temprano (probado en la v1.186: a las 2 h sin muertes) daba por seguras combinaciones que
        // mueren después, cuando aparece el agresivo fuerte que es raro, y la elección se quedaba con una poción mortal.
        while (t < fin) {
            val i = elegir()
            val p = peleas[i]
            val m = p.monstruo
            // Un Elite (1 de cada 100) tarda el triple en caer (v1.186), y en una pelea tres veces más larga es más fácil que se sume un
            // agresivo.
            val elite = rnd.nextDouble() < MotorDeCaza.PROB_ELITE
            val seg = p.segundos * (if (elite) MotorDeCaza.VIDA_ELITE else 1.0)
            val pJunta = if (elite) min(0.9, pSuma * MotorDeCaza.VIDA_ELITE) else pSuma
            // Duración con azar: los golpes que fallan alargan; un crítico o buen daño acortan.
            val dur = max(yo.intervaloSeg, seg * (0.7 + 0.6 * rnd.nextDouble()))
            var n = 0
            if (m.ataca) { atacante[0] = m; acierto[0] = aciertoPelea[i]; intervalo[0] = m.intervaloMs / 1000.0; n = 1 }
            // El que se suma, según cuántos hay de cada uno (como el motor): uno fuerte entre 50 débiles casi nunca es él.
            if (agresivos.isNotEmpty() && rnd.nextDouble() < pJunta) {
                var x = rnd.nextDouble() * cuantosAg
                var j = agresivos.indices.firstOrNull { x -= agresivos[it].second; x <= 0 } ?: agresivos.lastIndex
                if (j < 0) j = 0
                if (agresivos[j].first.id in atacados) {
                    atacante[n] = agresivos[j].first; acierto[n] = aciertoAg[j]; intervalo[n] = agresivos[j].first.intervaloMs / 1000.0; n++
                }
            }
            // Se pelea en pasos de 0,5 s: golpes recibidos, regeneración y poción.
            var s = 0.0
            for (k in 0 until n) proximo[k] = rnd.nextDouble() * intervalo[k]
            while (s < dur) {
                val paso = min(0.5, dur - s)
                s += paso
                for (k in 0 until n) {
                    while (proximo[k] <= s) {
                        // A distancia, lo que llega antes de que se acerque (su primer golpe) no pega: se mira la hora del golpe, no la del
                        // paso (v1.186).
                        if (proximo[k] > expuesto && rnd.nextDouble() < acierto[k]) hp -= golpeDe(atacante[k]!!)
                        proximo[k] += intervalo[k]
                    }
                }
                hp = min(hpMax, hp + (regenSeg - pila) * paso)
                if (hp <= 0) break
                if (hp < limite && t + s >= proxTrago) {
                    hp = min(hpMax, hp + cura * (0.8 + 0.4 * rnd.nextDouble())); pociones++
                    proxTrago = max(proxTrago, t + s - paso) + trago
                }
            }
            t += s
            if (hp <= 0) { muertes++; hp = hpMax; t += 60; continue }
            if (pila <= 0) {
                hp = min(hpMax, hp + regenSeg * busqueda)
                t += busqueda
                continue
            }
            // Con ignorados encima, también entre pelea y pelea: la vida baja y el ayudante toma pociones.
            var b = 0.0
            while (b < busqueda) {
                val paso = min(0.5, busqueda - b)
                b += paso
                hp = min(hpMax, hp + (regenSeg - pila) * paso)
                if (hp <= 0) break
                if (hp < limite && t + b >= proxTrago) {
                    hp = min(hpMax, hp + cura * (0.8 + 0.4 * rnd.nextDouble())); pociones++
                    proxTrago = max(proxTrago, t + b - paso) + trago
                }
            }
            t += b
            if (hp <= 0) { muertes++; hp = hpMax; t += 60 }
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
        // El mapa se calcula una vez: sus peleas no dependen de la poción ni del umbral (antes, una vez por combinación).
        val distintas = pociones.distinctBy { it.id }
        val r = distintas.firstOrNull()?.let { MotorDeCaza.rendimiento(mapa, yo, datos, catalogo, evitar, it, calibracion, null, habilidades, spMax) } ?: return null
        // Todos los umbrales de cada poción: el costo casi no cambia con el umbral (no sube parejo), así que cortar en el primero seguro
        // se quedaba con el de menos margen.
        val todas = distintas.flatMap { p -> umbrales.mapNotNull { u -> simular(r, yo, datos, p, u, horas, 7) } }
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
