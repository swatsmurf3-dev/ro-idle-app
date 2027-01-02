package roidle.nucleo

/**
 * El mapa de caza para [Build] a un nivel, para «RO Control». Mide con el personaje **teórico** de la build (sus atributos, habilidades y
 * equipo de esa fase, [BuildsQueVanJuntas.armar]), no con lo que lleva puesto. Solo quedan los mapas donde caza seguro o con pociones.
 */
object MapaSegunNivel {
    data class Opcion(val mapa: String, val nombre: String, val expHora: Double)

    /** Cuánto más tiene que dar otro mapa para dejar el de ahora. */
    const val MEJORA_MINIMA = 1.10

    fun opciones(build: Build, nivel: Int, d: DatosDelJuego, real: BuildsQueVanJuntas.Real? = null): List<Opcion> = MotorDeCaza.aparte {
        val a = real?.let { BuildsQueVanJuntas.armarReal(build, nivel, d, it) } ?: BuildsQueVanJuntas.armar(build, nivel, d)
        BuildsQueVanJuntas.mapasDelNivel(nivel, d).mapNotNull { m ->
            val x = if (real != null) a else BuildsQueVanJuntas.municionPara(a, m, d)?.let { BuildsQueVanJuntas.armar(build, nivel, d, it) } ?: a
            val r = CazaEnGrupo.rendimiento(m, listOf(CazaEnGrupo.Miembro("x", x.yo, false, true, x.habilidades, x.sp)), d, null, true)
                ?: return@mapNotNull null
            val exp = r.expHora.values.minOrNull() ?: 0.0
            if (exp <= 0 || r.riesgo.orden > Riesgo.POCIONES.orden) null else Opcion(m, d.mapas[m]?.nombre ?: m, exp)
        }.sortedByDescending { it.expHora }
    }

    /** A cuál ir desde [actual]; null si no hay ninguno o el de ahora sigue valiendo la pena. */
    fun elegir(opciones: List<Opcion>, actual: String?): Opcion? {
        val mejor = opciones.firstOrNull() ?: return null
        val ahora = opciones.firstOrNull { it.mapa == actual }
        return if (ahora != null && mejor.expHora < ahora.expHora * MEJORA_MINIMA) null else mejor
    }
}
