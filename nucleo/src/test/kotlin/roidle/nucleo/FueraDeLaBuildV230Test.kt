package roidle.nucleo

import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.230: lo mejor que se puede conseguir fuera de la build. La guía calcula, ranura por ranura, la pieza de la plaza de Prontera o de un
 * monstruo común (en un mapa que ya abre, y que caiga al menos 0,05 de cada 100) que rinde claramente más que lo que la build le da ahí, con
 * lo que vale cada bono para él medido con el motor. Con «Lo que rinda más» la compra (si el motor no la ve peor en su mapa) y la farmea;
 * con «Solo la build», solo la muestra. La proyección cuenta ahora la VIT, el HP en % y las piezas que solo traen bonos.
 */
class FueraDeLaBuildV230Test {
    private val d = DatosDelJuego.delRecurso()
    private var i = 500
    private fun puesta(id: Int, donde: Long) = EnMochila(i++, id, 5, 1, donde, 0)

    private val YELMO = 2228; private val YELMO_GOIBNE = 5128; private val ROSARIO = 2608; private val CAMISA = 2301
    private val ARMADURA_METALICA = 2316; private val ALABARDA = 1413; private val GAFAS_UV = 2242; private val BOTAS = 2405
    private val MANTEAU = 2505; private val CINTURON = 2627; private val ZAPATOS_FRICCO = 2417; private val SAPATILHA = 2407
    private val ESPADA = 1101

    /** Lo que vale cada bono para él, medido (aquí, solo la DEF; lo demás con los pesos fijos en puntos de su DEF). */
    private val medidos = PerfilDeRunas(pesos = mapOf("def" to 1.0))
    private val caballero get() = d.builds.first { it.id == "cavaleiro-lanca" }
    private fun deCaballero() = listOf(puesta(ALABARDA, 34), puesta(YELMO, 256), puesta(GAFAS_UV, 512), puesta(ARMADURA_METALICA, 16),
        puesta(MANTEAU, 4), puesta(BOTAS, 64), puesta(CINTURON, 8), puesta(CINTURON, 128))
    /** Una build que solo pide la Camisa de Algodón: lo de la plaza que rinde más es de fuera de la build. */
    private val soloCamisa = Build("prueba-v230", "Prueba", listOf("Knight"), "", emptyList(), emptyList(),
        equipoCompleto = listOf(EquipoDeFase("Toda", 1, 99, listOf(PiezaDeBuild(RanuraDeBuild.ARMADURA, CAMISA, emptyList(), "barata")), emptyList())))

    @Before fun sinPesosMedidos() = PesosDeRunas.olvidar()

    @Test fun `la proyeccion cuenta la VIT y las piezas que solo traen bonos`() {
        val equipo = deCaballero()
        val yo = Luchador.armar(85, Atributos(80, 30, 40, 1, 40, 1), 6000, emptyMap(), equipo, d, "Knight")
        val goibne = assertNotNull(Proyeccion.conPieza(yo, equipo, d.objeto(YELMO_GOIBNE)!!, d))
        assertEquals(yo.atributos.vit + 3, goibne.atributos.vit)
        assertEquals(yo.defVit + 3, goibne.defVit)
        // +3 % de HP por los 3 de VIT (con 40 de VIT: 143/140).
        assertEquals((yo.hpMax * 143.0 / 140).toInt(), goibne.hpMax)
        // El Rosario (LUK +2, sin DEF): antes la proyección no sabía qué daba (null); ahora sube la LUK y con ella el crítico.
        val rosario = assertNotNull(Proyeccion.conPieza(yo, equipo, d.objeto(ROSARIO)!!, d))
        assertEquals(yo.atributos.luk + 2, rosario.atributos.luk)
        assertTrue(rosario.criticoPct > yo.criticoPct)
    }

    @Test fun `lo que cae fuera de la build y rinde claramente mas se farmea, con lo medido y en un mapa que ya abre`() {
        val equipo = deCaballero()
        val r = assertNotNull(EquipoDeBuild.revisar(caballero, 85, "Knight", equipo, d, perfil = medidos, calcularFuera = true))
        val goibne = r.fuera.single { it.itemId == YELMO_GOIBNE }
        assertEquals(EquipoDeBuild.Fuente.CAE, goibne.fuente)
        assertEquals(RanuraDeBuild.ARRIBA, goibne.ranura)
        assertEquals(listOf(YELMO), goibne.sale.map { it.itemId })
        // Lo que supera: el Yelmo de la build con su preferencia (un punto).
        assertEquals(6.0 + EquipoDeBuild.PREFERENCIA, goibne.frente, 0.01)
        assertTrue(goibne.por100 >= EquipoDeBuild.MINIMO_POR100_FUERA)
        assertTrue(EquipoDeBuild.textoFuera(goibne, d).startsWith("Casco de arriba: Yelmo de Goibne (VIT +3 · DEF mágica +3) · cae en "),
            EquipoDeBuild.textoFuera(goibne, d))
        // La lista de lo que se farmea, con «Lo que rinda más»; con «Solo la build», no.
        val lista = EquipoDeBuild.paraFarmear(caballero, 85, "Knight", equipo, d, perfil = medidos, fueraDeLaBuild = true)
        assertEquals("fuera de la build (VIT +3 · DEF mágica +3): rinde más que Yelmo (puesta)", lista.single { it.itemId == YELMO_GOIBNE }.razon)
        assertTrue(EquipoDeBuild.paraFarmear(caballero, 85, "Knight", equipo, d, perfil = medidos).none { it.itemId == YELMO_GOIBNE })
        // Y en el plan de farmeo del grupo, con lo medido para su build.
        PesosDeRunas.guardar(caballero.id, medidos.pesos!!)
        val yo = Luchador.armar(85, Atributos(80, 30, 40, 1, 40, 1), 6000, emptyMap(), equipo, d, "Knight")
        assertTrue(PlanDeFarmeo.piezas(PlanDeFarmeo.Integrante("Caballero", yo, "Knight", caballero, equipo, fueraDeLaBuild = true), d)
            .any { it.itemId == YELMO_GOIBNE })
    }

    @Test fun `sin lo medido, en un mapa que no abre, si cae muy poco o si rinde casi igual, no`() {
        val equipo = deCaballero()
        // Sin medir: con los pesos de siempre un punto de STR vale lo mismo para todos; no se busca nada de fuera.
        assertTrue(EquipoDeBuild.revisar(caballero, 85, "Knight", equipo, d, calcularFuera = true)!!.fuera.isEmpty())
        // Al 70 la Guarida de los Jefes III todavía no abre.
        val al70 = EquipoDeBuild.revisar(caballero, 70, "Knight", equipo, d, perfil = medidos, calcularFuera = true)!!.fuera
        assertTrue(al70.none { it.itemId == YELMO_GOIBNE }, al70.toString())
        // Los Zapatos de Fricco (DEF 3, AGI +2) rinden como las Botas de la build con su preferencia: la build desempata.
        assertTrue(al70.none { it.itemId == ZAPATOS_FRICCO })
        // La Sapatilha de Cristal cae 0,01 de cada 100: no se busca.
        assertTrue(EquipoDeBuild.revisar(caballero, 50, "Knight", equipo, d, perfil = medidos, calcularFuera = true)!!.fuera.none { it.itemId == SAPATILHA })
    }

    @Test fun `lo de la plaza que rinde claramente mas se compra con Lo que rinda mas y no con Solo la build`() {
        val equipo = listOf(puesta(ESPADA, 2), puesta(CAMISA, 16))
        fun armadura(r: EquipoDeBuild.Revision) = r.lineas.single { it.ranura == RanuraDeBuild.ARMADURA }
        val compra = assertNotNull(EquipoDeBuild.revisar(soloCamisa, 50, "Knight", equipo, d, zeny = 300_000, reserva = 10_000, perfil = medidos,
            fueraDeLaBuild = true))
        val l = armadura(compra)
        assertEquals(EquipoDeBuild.Estado.COMPRAR, l.estado)
        assertEquals(ARMADURA_METALICA, l.objeto)
        assertTrue(l.fueraDeBuild)
        assertEquals(160_000, l.precio)
        assertTrue(l.texto.contains("no es de la build, pero rinde claramente más que Camisa de Algodón"), l.texto)
        // Con «Solo la build» se queda la Camisa; lo de fuera se ve, pero no se compra.
        val solo = assertNotNull(EquipoDeBuild.revisar(soloCamisa, 50, "Knight", equipo, d, zeny = 300_000, reserva = 10_000, perfil = medidos,
            calcularFuera = true))
        assertEquals(EquipoDeBuild.Estado.PUESTO, armadura(solo).estado)
        assertEquals(ARMADURA_METALICA, solo.fuera.single { it.ranura == RanuraDeBuild.ARMADURA }.itemId)
        // Si la prueba con el motor no la ve mejor, tampoco: la guía sigue con lo de la build.
        val rechazada = assertNotNull(EquipoDeBuild.revisar(soloCamisa, 50, "Knight", equipo, d, zeny = 300_000, reserva = 10_000, perfil = medidos,
            fueraDeLaBuild = true, probarFuera = { false }))
        assertEquals(EquipoDeBuild.Estado.PUESTO, armadura(rechazada).estado)
        assertTrue(rechazada.lineas.none { it.fueraDeBuild && it.estado == EquipoDeBuild.Estado.COMPRAR })
        // El plan de compra lo dice. Las ranuras vacías primero (las Botas y el Manteau de la plaza, también de fuera de la build): la
        // Armadura Metálica (160.000 z) ya no entra en el 60 % del saldo de este viaje.
        val plan = assertNotNull(DirectorDeEquipo.planDeLaBuild("Caballero", "", compra, 300_000, 10_000, d, conMochila = false))
        assertEquals(listOf(BOTAS, MANTEAU), (listOf(plan.objeto) + plan.lote.map { it.objeto }).map { it.id })
        assertTrue(plan.razon.contains("Botas (36") && plan.razon.contains("fuera de la build: rinde más)"), plan.razon)
    }

    @Test fun `el director la compra si el motor no la ve peor en su mapa`() {
        val equipo = listOf(puesta(ESPADA, 2), puesta(CAMISA, 16))
        val yo = Luchador.armar(50, Atributos(60, 30, 30, 1, 30, 1), 3500, emptyMap(), equipo, d, "Knight")
        val mapa = PlanificadorDeRuta.mapasPara(50, d, null).first()
        fun informe(fuera: Boolean) = DirectorDeEquipo.evaluar("Caballero", yo, "Knight", soloCamisa, false, mapa, equipo, d, null,
            300_000, 10_000, 24.0, 5, emptySet(), Pociones.de(emptyList(), d), 1.0, null, 100, fueraDeLaBuild = fuera)
        val con = informe(true).build!!.lineas.single { it.ranura == RanuraDeBuild.ARMADURA }
        assertEquals(EquipoDeBuild.Estado.COMPRAR, con.estado)
        assertTrue(con.fueraDeBuild)
        assertEquals(EquipoDeBuild.Estado.PUESTO, informe(false).build!!.lineas.single { it.ranura == RanuraDeBuild.ARMADURA }.estado)
    }
}
