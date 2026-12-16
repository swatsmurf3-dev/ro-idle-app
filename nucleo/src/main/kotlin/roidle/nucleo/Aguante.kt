package roidle.nucleo

import kotlin.math.max

/**
 * Si una pelea te mata, como la juega el ayudante automático del juego (v1.247). El motor del juego (`wiki/motor.js`, la simulación
 * sostenida): «As poções saem do jeito do ajudante automático do jogo: um gole quando a barra fica abaixo do limite, com a espera entre
 * um gole e outro»; el límite, el 50 % por omisión, y la espera, 800 ms.
 *
 * Antes la app sumaba todo lo que te quitan en una pelea y, si pasaba del 90 % de tu vida, la daba por mortal: sin las pociones, la
 * regeneración ni las curas de mientras. Una pelea larga contra un monstruo que pega poco (un mini jefe, uno con mucha vida) salía
 * «te puede matar» aunque las pociones la aguantaran de sobra.
 *
 * Aquí la vida baja con lo que te quitan por segundo menos lo que recuperas; bajo el límite, el ayudante toma un trago cada 0,8 s. Cae
 * si las pociones no alcanzan y la pelea dura lo bastante para vaciarte, o si un golpe (o los que llegan juntos) se lleva la vida que
 * tienes en lo más bajo de la pelea.
 */
object Aguante {
    /** La espera del juego entre un trago y otro (ms; motor del juego). */
    const val TRAGO_MS = 800.0
    /** El % de vida bajo el que el ayudante toma poción: el del juego y el de la config del bot por omisión. */
    const val UMBRAL = 50
    /** Lo más bajo y lo más alto que pone el autopiloto (v1.256): los de su simulación de pociones (de 30 a 70 %). */
    const val UMBRAL_MIN = 30
    const val UMBRAL_MAX = 70

    enum class Nivel { AGUANTA, JUSTO, CAE }

    /** Por qué cae (o casi): un golpe que se lleva lo que queda, o el desgaste que las pociones no alcanzan a reponer. */
    enum class Motivo { GOLPE, DESGASTE }

    /**
     * Cómo termina la pelea: [nivel], [motivo] (null si aguanta de sobra) y la vida más baja a la que llega en promedio ([vidaMinima]),
     * con lo que te quitan por segundo ([dps]), el peor golpe ([golpe]) y lo que curan las pociones por segundo bajo el límite
     * ([curaPociones]).
     */
    data class Resultado(val nivel: Nivel, val motivo: Motivo?, val vidaMinima: Double, val dps: Double, val golpe: Double, val curaPociones: Double)

    /**
     * La pelea de [segundos] con [hpMax] de vida, recibiendo [dps] HP por segundo en promedio y [golpeMax] en el peor golpe (o los que
     * pueden llegar juntos), recuperando [regen] HP por segundo (solo y lo que te curan) y [curaTrago] por trago de poción bajo el
     * [umbral] % (0 = sin pociones). [empiezaLlena]: empieza con la vida llena (entre pelea y pelea la recupera); si no, en el límite (la
     * caza gasta pociones: la vida se queda ahí).
     *
     * Justo (arriesgado): un golpe se lleva la mitad de lo que queda en lo más bajo, las pociones apenas alcanzan (lo que te quitan pasa
     * del 75 % de lo que curan) o, sin alcanzar, una pelea del doble te mataría.
     */
    fun pelea(hpMax: Double, dps: Double, segundos: Double, golpeMax: Double, regen: Double, curaTrago: Double,
              umbral: Int = UMBRAL, empiezaLlena: Boolean = true): Resultado {
        val q = if (curaTrago > 0) curaTrago / (TRAGO_MS / 1000.0) else 0.0
        val limite = hpMax * umbral.coerceIn(1, 99) / 100.0
        val neto = dps - max(0.0, regen)
        val inicio = if (empiezaLlena) hpMax else limite
        fun conGolpe(vida: Double, desgaste: Nivel, motivoDesgaste: Motivo?): Resultado {
            val porGolpe = when {
                golpeMax >= vida -> Nivel.CAE
                golpeMax >= vida * 0.5 -> Nivel.JUSTO
                else -> Nivel.AGUANTA
            }
            val nivel = maxOf(porGolpe, desgaste)
            val motivo = when {
                nivel == Nivel.AGUANTA -> null
                porGolpe >= desgaste -> Motivo.GOLPE
                else -> motivoDesgaste
            }
            return Resultado(nivel, motivo, vida, dps, golpeMax, q)
        }
        // Sin tiempo para pegarte (a distancia, cae antes de llegar): nada.
        if (segundos <= 0) return Resultado(Nivel.AGUANTA, null, inicio, dps, golpeMax, q)
        // Recupera más de lo que le quitan: la vida no baja (solo un golpe muy grande desde la vida con que empieza).
        if (neto <= 0) return conGolpe(inicio, Nivel.AGUANTA, null)
        // Hasta el límite, sin pociones.
        val hastaElLimite = max(0.0, inicio - limite) / neto
        if (segundos <= hastaElLimite) return conGolpe(inicio - neto * segundos, Nivel.AGUANTA, null)
        // Bajo el límite, con un trago cada 0,8 s.
        val bajo = segundos - hastaElLimite
        val drena = neto - q
        if (drena <= 0) {
            // Las pociones alcanzan: la vida se queda en el límite (entre trago y trago, lo que entra en 0,8 s menos).
            val apenas = if (q > 0 && neto > q * 0.75) Nivel.JUSTO else Nivel.AGUANTA
            return conGolpe(max(1.0, limite - neto * TRAGO_MS / 1000.0), apenas, Motivo.DESGASTE.takeIf { apenas != Nivel.AGUANTA })
        }
        val hastaCaer = limite / drena
        if (bajo >= hastaCaer) return Resultado(Nivel.CAE, Motivo.DESGASTE, 0.0, dps, golpeMax, q)
        val vida = limite - drena * bajo
        return conGolpe(vida, if (bajo * 2 >= hastaCaer) Nivel.JUSTO else Nivel.AGUANTA, Motivo.DESGASTE)
    }

    /**
     * El % de vida al que se toma la poción en una pelea (v1.256): [umbral], el de la config del bot; si el autopiloto puede subirlo
     * ([subeHasta]) y con [umbral] la pelea queda peor que con [subeHasta], el más bajo de 10 en 10 con el que queda igual (lo que el
     * autopiloto pone en ese mapa). [evaluar] da la pelea con un %; [nivel], cómo termina. Devuelve el % y su pelea.
     */
    fun <T> elegirUmbral(umbral: Int, subeHasta: Int?, nivel: (T) -> Nivel, evaluar: (Int) -> T): Pair<Int, T> {
        val actual = evaluar(umbral)
        if (subeHasta == null || subeHasta <= umbral) return umbral to actual
        val tope = evaluar(subeHasta)
        if (nivel(actual) <= nivel(tope)) return umbral to actual
        var u = umbral
        while (true) {
            u = minOf(subeHasta, (u / 10 + 1) * 10)
            val e = if (u == subeHasta) tope else evaluar(u)
            if (nivel(e) <= nivel(tope)) return u to e
        }
    }

    /**
     * El golpe más fuerte de [m] que te entra: su ATK máximo (el juego lo saca entre el mínimo y el máximo − 1), menos tu DEF en % y lo
     * fijo de tu defensa por VIT (sin su parte al azar), por lo que te reducen tus cartas, su corte y lo medido. 0 si no ataca.
     */
    fun golpeMax(yo: Luchador, m: MonstruoInfo): Double {
        if (!m.ataca) return 0.0
        val atk = (if (m.atkMax > m.atkMin) m.atkMax - 1 else m.atkMin).toDouble()
        val (fijo, _) = MotorDeCaza.defensaVitPartes(yo.defVit)
        val tras = max(1.0, (atk * (100 - yo.defEquipo.coerceIn(0, 100)) / 100.0 - fijo) * yo.efectos.reduccion(m))
        return max(1.0, tras * m.corte) * yo.recibidoMedido
    }
}
