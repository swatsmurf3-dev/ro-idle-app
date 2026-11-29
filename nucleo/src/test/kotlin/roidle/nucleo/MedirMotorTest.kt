package roidle.nucleo

import org.junit.Test

/**
 * Cuánto tarda el motor de cálculos en una vuelta como la del autopiloto (no es una prueba: mide y escribe). Solo corre con la variable
 * de entorno MEDIR_MOTOR=1, para no alargar las pruebas de siempre: `MEDIR_MOTOR=1 gradle -p nucleo test --tests '*MedirMotorTest'`.
 * Cada vuelta empieza sin nada guardado (en la app las vueltas van cada 3 min y lo guardado vale 1 min) y con un catálogo del tamaño
 * del real (un mapa del catálogo por cada mapa de la wiki y gente en todos).
 */
class MedirMotorTest {
    private val d = DatosDelJuego.delRecurso()

    private fun luchador(nivel: Int, atr: Atributos, arma: Int, clase: String) =
        Luchador.armar(nivel, atr, 60 * nivel, emptyMap(), listOf(EnMochila(1, arma, 5, 1, 0x02, 4), EnMochila(2, 2314, 5, 1, 0x10, 4)), d, clase)

    // Con el recolector al día antes de cada parte: si no, la basura de una parte (las rutas) se cobraba en la siguiente.
    private inline fun ms(f: () -> Unit): Double { System.gc(); Thread.sleep(20); val t = System.nanoTime(); f(); return (System.nanoTime() - t) / 1e6 }

    private fun catalogo(): Catalogo = Catalogo(
        d.mapas.map { (id, m) ->
            val niveles = m.spawn.mapNotNull { d.monstruos[it.first]?.nivel }
            MapaDelCatalogo(id, m.nombre, "", m.abre ?: 1, niveles.minOrNull() ?: 1, niveles.average().takeIf { !it.isNaN() } ?: 1.0,
                niveles.maxOrNull() ?: 1, emptyList(), 0.0, 0.0, false)
        }, -10, (0..20).map { 100 }, d.mapas.keys.associateWith { 12 }, null, null)

    @Test fun medir() {
        if (System.getenv("MEDIR_MOTOR") != "1") return
        val cat = catalogo()
        val yo = luchador(60, Atributos(70, 30, 40, 1, 40, 5), 1116, "Knight")
        val habilidades = listOfNotNull(d.habilidad(5, 10, "Golpe Fulminante"), d.habilidad(7, 10, "Impacto Explosivo"))
        val pociones = listOf(501, 502, 503).map { Pociones.de(listOf(it), d) }
        val equipado = listOf(EnMochila(1, 1116, 5, 1, 0x02, 4), EnMochila(2, 2314, 5, 1, 0x10, 4))
        val build = d.builds.first { it.id == "cavaleiro-tyr" }
        val mapa = "gl_cas01".takeIf { it in d.mapas } ?: PlanificadorDeRuta.mapasPara(60, d, cat).first()
        val mejores = LinkedHashMap<String, Double>()
        repeat(7) { vuelta ->
            MotorDeCaza.olvidarCalculos()
            val antes = MotorDeCaza.calculados to MotorDeCaza.aciertosGuardados
            val partes = LinkedHashMap<String, Double>()
            partes["riesgo (pociones × umbrales)"] = ms { SimuladorDeRiesgo.elegir(mapa, yo, d, cat, emptySet(), pociones, horas = 12.0, habilidades = habilidades, spMax = 300) }
            var rends: List<Rendimiento> = emptyList()
            partes["mapas (rendimiento de todos)"] = ms {
                rends = PlanificadorDeRuta.mapasPara(60, d, cat).mapNotNull { MotorDeCaza.rendimiento(it, yo, d, cat, emptySet(), pociones[0], 1.0, null, habilidades, 300) }
            }
            partes["mapas (riesgo de los 12 mejores)"] = ms {
                rends.sortedByDescending { it.zenyHora + it.expHora * 0.1 }.take(12).forEach { r -> SimuladorDeRiesgo.simular(r, yo, d, pociones[0], 50, horas = 6.0) }
            }
            partes["equipo (director)"] = ms {
                DirectorDeEquipo.evaluar("Prueba", yo, "Knight", build, false, mapa, equipado, d, cat, 500_000, 50_000, 10.0, 5, emptySet(), pociones[0], 1.0, habilidades, 300)
            }
            partes["equipo (asesor)"] = ms {
                AsesorDeEquipo.recomendar(yo, equipado, d, cat, "Knight", null, 500_000, 50_000, rends.take(6).map { it.mapa }, habilidades = habilidades, spMax = 300)
            }
            partes["ruta al 99"] = ms { PlanificadorDeRuta.planear(yo, "Knight", null, equipado, 500_000, 50_000, d, cat, build, 1.0, pociones[0]) }
            partes["ruta del grupo (3)"] = ms {
                val g = listOf(RutaDeGrupo.Integrante("a", yo, "Knight", build), RutaDeGrupo.Integrante("b", luchador(58, Atributos(60, 40, 30, 1, 50, 5), 1116, "Knight"), "Knight", build),
                    RutaDeGrupo.Integrante("c", luchador(55, Atributos(50, 30, 50, 1, 40, 5), 1116, "Knight"), "Knight", build))
                RutaDeGrupo.planear(g, d, cat, true, 1.0)
            }
            // La menor de las vueltas 2 a 7 de cada parte (las primeras calientan el JIT; el mínimo quita el ruido del recolector).
            if (vuelta >= 1) partes.forEach { (k, v) -> mejores[k] = minOf(mejores[k] ?: Double.MAX_VALUE, v) }
            if (vuelta == 6) {
                println("MEDIR_MOTOR · " + mejores.entries.joinToString(" · ") { "${it.key}: %.1f ms".format(it.value) } + " · total: %.0f ms".format(mejores.values.sum()) +
                    " · calculados ${MotorDeCaza.calculados - antes.first}, reutilizados ${MotorDeCaza.aciertosGuardados - antes.second}")
            }
        }
    }
}
