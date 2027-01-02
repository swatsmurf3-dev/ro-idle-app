package roidle.nucleo

/**
 * Qué monstruos cazar y con cuánta vida beber, para «RO Control». Con el personaje **teórico** de la build ([MapaSegunNivel]).
 * Prueba a dejar de cazar cada combinación de monstruos del mapa y se queda con la de menor riesgo que más experiencia da.
 * El porcentaje de la poción no lo calcula el motor: es una regla fija según el riesgo.
 */
object SugerenciaDelBot {
    data class Propuesta(val cazar: Set<Int>, val evitar: Set<Int>, val riesgo: Riesgo, val expHora: Double, val hpPct: Int)

    /** El mapa en el que está, por los monstruos que muestra la ventana del Bot; [preferido] gana si cuadra. */
    fun mapaDe(especies: Set<Int>, nivel: Int, preferido: String?, d: DatosDelJuego): String? {
        if (especies.isEmpty()) return null
        fun cuadra(m: String) = d.mapas[m]?.spawn?.map { it.first }?.filter { d.monstruos[it]?.jefe == false }?.toSet() == especies
        if (preferido != null && cuadra(preferido)) return preferido
        // Varios mapas con los mismos monstruos: solo vale si el nivel deja uno.
        return BuildsQueVanJuntas.mapasDelNivel(nivel, d).filter(::cuadra).singleOrNull() ?: d.mapas.keys.filter(::cuadra).singleOrNull()
    }

    /** Las habilidades de ataque que la build usa a ese nivel y con su arma (ids del juego). */
    fun habilidadesDeAtaque(build: Build, nivel: Int, d: DatosDelJuego, real: BuildsQueVanJuntas.Real? = null): Set<Int> =
        (real?.let { BuildsQueVanJuntas.armarReal(build, nivel, d, it) } ?: BuildsQueVanJuntas.armar(build, nivel, d)).habilidades.map { it.id }.toSet()

    fun para(build: Build, nivel: Int, mapa: String, d: DatosDelJuego, real: BuildsQueVanJuntas.Real? = null): Propuesta? = MotorDeCaza.aparte {
        val a = real?.let { BuildsQueVanJuntas.armarReal(build, nivel, d, it) } ?: BuildsQueVanJuntas.armar(build, nivel, d)
        val x = if (real != null) a else BuildsQueVanJuntas.municionPara(a, mapa, d)?.let { BuildsQueVanJuntas.armar(build, nivel, d, it) } ?: a
        val especies = d.mapas[mapa]?.spawn?.map { it.first }?.filter { d.monstruos[it]?.jefe == false }?.distinct().orEmpty()
        if (especies.isEmpty() || especies.size > 10) return@aparte null
        (0 until (1 shl especies.size) - 1).mapNotNull { bits ->
            val evitar = especies.filterIndexed { i, _ -> bits and (1 shl i) != 0 }.toSet()
            val r = MotorDeCaza.rendimiento(mapa, x.yo, d, null, evitar, habilidades = x.habilidades, spMax = x.sp) ?: return@mapNotNull null
            if (r.expHora <= 0) null else Propuesta(especies.toSet() - evitar, evitar, r.riesgo, r.expHora,
                if (r.riesgo == Riesgo.SEGURO) 50 else 70)
        }.minWithOrNull(compareBy<Propuesta> { maxOf(it.riesgo.orden, Riesgo.POCIONES.orden) }.thenByDescending { it.expHora })
    }
}
