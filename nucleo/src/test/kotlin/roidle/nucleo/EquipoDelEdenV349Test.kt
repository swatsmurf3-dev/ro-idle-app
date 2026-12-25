package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.349 (Angel: «algunos tienen mayormente piezas del Edén y la app dice que ya tienen su equipo completo; calcula los mejores
 * equipamientos, hay sets con bonificaciones»). Lo que llevaban puesto sus cuatro personajes en el informe que pegó. La app decía «equipo
 * completo» con piezas del Edén puestas, no buscaba el arma que cae para el que pega y no veía el conjunto del arco con su flecha.
 */
class EquipoDelEdenV349Test {
    private val d = DatosDelJuego.delRecurso()
    private var n = 0
    private fun p(id: Int, donde: Int, refino: Int = 0, cantidad: Int = 1) = EnMochila(++n, id, 5, cantidad, donde.toLong(), refino)

    private val monje = listOf(p(1807, 2, 10), p(2103, 32, 5), p(15031, 16), p(2571, 4), p(2473, 64), p(5122, 256, 1), p(5005, 513), p(2608, 8), p(2608, 128))
    private val bardo = listOf(p(1918, 2, 6), p(2103, 32, 8), p(15031, 16), p(2571, 4), p(2418, 64), p(2224, 768, 10), p(2270, 1), p(2627, 8), p(2608, 128),
        p(1767, 32768, 0, 9142))
    private val cazador = listOf(p(18106, 34), p(15031, 16), p(2571, 4), p(2418, 64, 1), p(5124, 256), p(2262, 1), p(2610, 8), p(2613, 128),
        p(1752, 32768, 0, 8555))
    private val zenyCazador = 8_472_828L

    private val bCazador = d.builds.first { it.id == "cacador-dex" }
    private val habilidades = listOf(46 to 10, 47 to 9, 148 to 1).mapNotNull { (id, k) -> d.habilidad(id, k, "") }
    private val pocion = Pociones.de(listOf(504), d)
    private fun luchador(m: List<EnMochila>, clase: String = "Hunter") = Luchador.armar(92, Atributos(1, 73, 28, 14, 90, 36), 6760, emptyMap(), m, d, clase)
    private fun integrante(m: List<EnMochila> = cazador, apoyo: Boolean = false) = PlanDeFarmeo.Integrante("Cazador", luchador(m), "Hunter", bCazador, m,
        lider = true, apoyo = apoyo, habilidades = habilidades, spMax = 671, pocion = pocion, zeny = zenyCazador)
    private val orco get() = d.objeto(1734)!!
    private val conOrco = Proyeccion.conEsaArma(cazador, d.objeto(1734)!!)

    // --- «Equipo completo» ---

    @Test fun `con piezas del Eden puestas no dice equipo completo`() {
        val r = assertNotNull(EquipoDeBuild.revisar(d.builds.first { it.id == "bardo-aspd" }, 78, "Bard", bardo, d))
        assertEquals(0, r.faltan)
        assertEquals(listOf("Uniforme del Edén IV", "Manto del Edén II"), r.delEden)
        assertFalse("equipo completo" in r.titulo(), r.titulo())
        assertTrue("todavía lleva 2 piezas del Edén (Uniforme del Edén IV, Manto del Edén II)" in r.titulo(), r.titulo())
    }

    @Test fun `con lo que falta tambien nombra las del Eden`() {
        val r = assertNotNull(EquipoDeBuild.revisar(d.builds.first { it.id == "monge-combo" }, 78, "Monk", monje, d))
        assertTrue(r.faltan > 0)
        assertTrue("y lleva 3 del Edén (Uniforme del Edén IV, Manto del Edén II, Botas del Edén IV)" in r.titulo(), r.titulo())
    }

    @Test fun `sin piezas del Eden y sin nada que falte es equipo completo`() {
        val r = assertNotNull(EquipoDeBuild.revisar(d.builds.first { it.id == "bardo-aspd" }, 78, "Bard", bardo, d))
        assertTrue(r.copy(delEden = emptyList()).titulo().endsWith("equipo completo"))
    }

    // --- El arco y su flecha hacen conjunto ---

    @Test fun `la Flecha de acero con el Arco de Arquero orco pega la mitad mas`() {
        val l = Proyeccion.conPieza(luchador(cazador), cazador, orco, d)!!
        assertEquals(1.5, Municion.conjunto(1753, l, conOrco, d), 0.001)
        assertEquals(1.0, Municion.conjunto(1752, l, conOrco, d), 0.001)
        // Con el Arco del Edén III no hay conjunto, y sin lo que lleva puesto tampoco se cuenta.
        assertEquals(1.0, Municion.conjunto(1753, luchador(cazador), cazador, d), 0.001)
        assertEquals(1.0, Municion.conjunto(1753, l, null, d), 0.001)
        // Con las dos puestas, el % ya está en sus efectos: no se cuenta dos veces.
        val con = Proyeccion.conMunicion(l, conOrco, Municion.FLECHAS.getValue(1753), d)
        assertEquals(l.efectos.distPct + 50, con.efectos.distPct)
        assertEquals(40, con.atkMunicion)
        assertEquals(1.5, Municion.conjunto(1753, con, conOrco + Municion.deLaRanura(1753), d), 0.001)
    }

    @Test fun `al comprar flechas elige la que hace conjunto con su arco`() {
        val tienda = Municion.tienda("Bow", d)!!
        val l = Proyeccion.conPieza(luchador(cazador), cazador, orco, d)!!
        assertEquals(1753, Municion.elegir(tienda, "Bow", "kh_dun02", l, d, presupuesto = 1_000_000, objetivo = 3000, puesto = conOrco)!!.tipo.id)
        // La Flecha de Caza (20 z) solo con el Arco de cazador y si le sobra para pagarla.
        val conCaza = Proyeccion.conEsaArma(cazador, d.objeto(1718)!!)
        val c = Proyeccion.conPieza(luchador(cazador), cazador, d.objeto(1718)!!, d)!!
        fun elige(presupuesto: Long) = Municion.elegir(tienda, "Bow", "kh_dun02", c, d, presupuesto = presupuesto, objetivo = 3000, puesto = conCaza)!!
        assertEquals(1774, elige(1_000_000).tipo.id)
        assertTrue("conjunto" in elige(1_000_000).razon)
        assertTrue(elige(100_000).precio <= Municion.BARATA)
        assertTrue(Municion.elegir(tienda, "Bow", "kh_dun02", l, d, presupuesto = 1_000_000, objetivo = 3000, puesto = conOrco)!!.precio <= Municion.BARATA)
    }

    // --- El arma que cae ---

    /** El mismo, con el Arco del Edén II: contra el III, el de Arquero orco no llega al 5 % (v1.356). */
    private val conEden2 = cazador.map { if (it.itemId == 18106) it.copy(itemId = 1748) else it }

    @Test fun `el que pega busca el arma de su build que cae si el motor dice que rinde mas`() {
        val m = assertNotNull(ArmaQueCae.buscar(luchador(conEden2), "Hunter", bCazador, conEden2, d, habilidades, 671, pocion, zeny = zenyCazador))
        assertEquals(1734, m.itemId)
        assertEquals(1753, m.municion)
        assertEquals(4, m.refino)
        assertTrue(m.mejoraPct in ArmaQueCae.MEJORA_MINIMA..ArmaQueCae.TOPE_POR_MAPA, "$m")
        ArmaQueCae.olvidar()
        val pieza = PlanDeFarmeo.piezas(integrante(conEden2), d).single { it.itemId == 1734 }
        assertTrue("Flecha de acero" in pieza.razon && "Arco del Edén II (puesta)" in pieza.razon, pieza.razon)
        ArmaQueCae.olvidar()
        // Con el Arco del Edén III no lo busca (v1.356): lo que le ganaba salía de los mapas con un monstruo al que no hiere, donde la cuenta se paraba
        // con él ([MotorDeCaza.hiere]) y cualquier arco parecía mejor.
        assertNull(ArmaQueCae.buscar(luchador(cazador), "Hunter", bCazador, cazador, d, habilidades, 671, pocion, zeny = zenyCazador))
        ArmaQueCae.olvidar()
    }

    @Test fun `no busca el arma si ya la tiene o si solo apoya`() {
        assertNull(ArmaQueCae.buscar(luchador(conEden2), "Hunter", bCazador, conEden2 + p(1734, 0), d, habilidades, 671, pocion, zeny = zenyCazador))
        ArmaQueCae.olvidar()
        assertTrue(PlanDeFarmeo.piezas(integrante(conEden2, apoyo = true), d).none { it.itemId == 1734 })
        ArmaQueCae.olvidar()
    }

    private fun director(mochila: List<EnMochila>, mapa: String) = DirectorDeEquipo.evaluar("Cazador", luchador(mochila), "Hunter", bCazador, false, mapa,
        mochila, d, null, zenyCazador, 100_000, 10.0, 5, emptySet(), pocion, 1.0, habilidades, 671)

    @Test fun `el arco que cayo se lo pone donde rinde mas, medido con su flecha`() {
        val arco = p(1734, 0)
        val plan = assertNotNull(director(cazador + arco, "tha_t05").plan)
        assertEquals(1734, plan.objeto.id)
        assertEquals(arco.indice, plan.indice)
        assertTrue("con Flecha de acero" in plan.razon, plan.razon)
        // En su mapa de ahora (la Mavka es de Tierra y lleva la de fuego) el del Edén III rinde más: ahí no se cambia.
        assertTrue(director(cazador + arco, "alde_dun03").plan?.objeto?.id != 1734)
    }

    @Test fun `el arma de la mochila que le gana refinada se refina ahi`() {
        // El Arco de cazador a +0 no le gana al del Edén III en este mapa; con refino seguro, sí.
        val arco = p(1718, 0)
        val oridecon = p(984, 0, 0, 50)
        val mapa = BuildsQueVanJuntas.mapasDelNivel(92, d).firstOrNull { director(cazador + arco + oridecon, it).armaPorPreparar != null }
        assertNotNull(mapa, "en algún mapa de su nivel tiene que ganarle solo refinado")
        val i = director(cazador + arco + oridecon, mapa)
        val a = i.armaPorPreparar!!
        assertEquals(1718, a.itemId)
        assertTrue(a.hasta in 1..4 && a.mejoraPct >= 1.0)
        assertTrue(i.refinos.any { it.indice == arco.indice && it.ranura == 0L })
        // La forja lo ve mientras siga en la mochila y no llegue a su refino.
        val nada = EquipoDeBuild.Preparacion(emptyMap(), 0L)
        assertEquals(mapOf(arco.indice to a.hasta), ArmaQueCae.con(nada, a, cazador + arco + oridecon, d).piezas)
        assertEquals(2L, ArmaQueCae.con(nada, a, cazador + arco + oridecon, d).reemplazar)
        // Sin material, el arma puesta se sigue refinando; ya refinada o sin ella, nada.
        assertEquals(0L, ArmaQueCae.con(nada, a, cazador + arco, d).reemplazar)
        assertEquals(nada, ArmaQueCae.con(nada, a, cazador + arco.copy(refino = a.hasta), d))
        assertEquals(nada, ArmaQueCae.con(nada, a, cazador, d))
    }

    // --- Lo que valen las piezas ---

    @Test fun `el Manto de Vali vale lo que protege de los golpes neutros`() {
        val vali = d.objeto(2517)!!
        assertTrue(vali.bonus.isEmpty() && vali.efectos!!.relem[0] == 15)
        assertEquals(4 + 15 * 0.5, EquipoDeBuild.valor(vali), 0.001)
        assertTrue(EquipoDeBuild.paraFarmear(d.builds.first { it.id == "monge-combo" }, 78, "Monk", monje, d).any { it.itemId == 2517 })
    }

    @Test fun `el dano a distancia se mide con el motor`() {
        val l = luchador(cazador)
        val pesos = assertNotNull(PesosDeRunas.medir(l, "tha_t05", d, null, emptySet(), pocion, 1.0, habilidades, 671, recibeGolpes = false))
        assertTrue(pesos.getValue("distancia%") > 0.1, "$pesos")
        val perfil = PerfilDeRunas(false, true, pesos)
        assertTrue(EquipoDeBuild.valor(d.objeto(2619), 0, perfil) > 0.3)
        val puno = Luchador.armar(78, Atributos(79, 63, 10, 15, 31, 1), 5084, emptyMap(), monje, d, "Monk")
        assertFalse("distancia%" in PesosDeRunas.medir(puno, "yuno_fild11", d, null, emptySet(), pocion, 1.0, emptyList(), 594, true).orEmpty())
    }

    // --- Las guías ---

    @Test fun `las guias de los cuatro piden lo que mas rinde`() {
        // Las guías tal cual (v1.350: delante va lo medido con el motor, EquipoMedidoV350Test).
        val d = GuiaSinMedir.datos
        fun pieza(b: String, r: RanuraDeBuild) = d.builds.first { it.id == b }.equipoCompleto.last().piezas.first { it.ranura == r }
        for (b in listOf("cacador-dex", "cacador-falcao", "cacador-armadilha")) {
            assertEquals(1734, pieza(b, RanuraDeBuild.ARMA).item, b)
            assertEquals(1753, pieza(b, RanuraDeBuild.MUNICION).item, b)
        }
        assertEquals(2619, pieza("cacador-dex", RanuraDeBuild.ACCESORIO).item)
        assertEquals(2285, pieza("bardo-aspd", RanuraDeBuild.ARRIBA).item)
        assertTrue(2517 in pieza("monge-combo", RanuraDeBuild.CAPA).todas && 2605 in pieza("monge-combo", RanuraDeBuild.ACCESORIO).todas)
        assertTrue(2114 in pieza("sacerdote-critico", RanuraDeBuild.ESCUDO).todas)
    }
}
