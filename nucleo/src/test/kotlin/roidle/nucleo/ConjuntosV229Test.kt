package roidle.nucleo

import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.229: los conjuntos del juego (los «combos» de su motor). Con todas sus piezas o cartas puestas suman algo más: la Bênção de Odin, las
 * Botas de Vidar y el Manteau de Vali, VIT +5 y un 10 % más de regeneración; la Carta PecoPeco y la Carta Grand Peco, VIT +3 y DEF +3. La
 * app ahora los suma al pegar y al proyectar, los cuenta al elegir el equipo y farmea la pieza que falta.
 */
class ConjuntosV229Test {
    private val d = DatosDelJuego.delRecurso()
    private var i = 300
    private fun puesta(id: Int, donde: Long, cartas: List<Int> = emptyList()) = EnMochila(i++, id, 5, 1, donde, 0, cartas)
    private fun suelta(id: Int) = EnMochila(i++, id, if (d.objeto(id)?.tipo == "Carta") 6 else 5, 1, 0L, 0)
    private fun conjunto(vararg ids: Int) = d.conjuntos.first { it.piezas.toSet() == ids.toSet() }

    private val ODIN = 2353; private val VIDAR = 2418; private val VALI = 2517; private val BROQUEL_DE_PIEDRA = 2114; private val MAGNI = 5122
    private val MANTO = 2325; private val ZAPATOS = 2403; private val SOBREPELIZ = 2503; private val ROSARIO = 2608; private val ANILLO = 2677
    private val SOLIDEO = 2216; private val BASTON = 1619; private val BROQUEL = 2103; private val METALICA = 2316; private val COTA = 2314
    private val PECOPECO = 4031; private val GRAND_PECO = 4161

    private val sacerdote get() = d.builds.first { it.id == "sacerdote-suporte" }
    private fun base() = listOf(puesta(BASTON, 2), puesta(SOLIDEO, 256), puesta(MANTO, 16), puesta(BROQUEL, 32), puesta(ROSARIO, 8),
        puesta(ROSARIO, 128))

    @Before fun sinPesosMedidos() = PesosDeRunas.olvidar()

    @Test fun `los conjuntos del motor llegan con lo que suman`() {
        assertTrue(d.conjuntos.size >= 70, "${d.conjuntos.size}")
        val odin = conjunto(ODIN, VIDAR, VALI)
        assertEquals(5, odin.efectos.atributos.vit)
        assertEquals(10, odin.efectos.regenHpPct)
        assertEquals(10, odin.efectos.regenSpPct)
        assertEquals("VIT +5 · regeneración de HP % +10 · regeneración de SP % +10", Conjuntos.texto(odin.efectos, d))
        // Lo que depende de la clase: DEF +6 más para la línea del Espadachín (BaseClass == Job_Swordman); la trascendida, como su clase base.
        val magni = conjunto(BROQUEL_DE_PIEDRA, ODIN, MAGNI)
        assertEquals(5, magni.para("Priest").def)
        assertEquals(11, magni.para("Knight").def)
        assertEquals(11, magni.para("Crusader").def)
        assertEquals(11, magni.para("Paladin").def)
        assertEquals(2, magni.para("Knight").atributos.str)
        // El del Sacerdote de apoyo: Rosario y Anillo Espiritual, más SP y más Curar.
        val rosario = conjunto(ROSARIO, ANILLO)
        assertEquals(9, rosario.efectos.regenSpPct)
        assertEquals(50, rosario.efectos.hab["AL_HEAL"])
        // De cartas: PecoPeco y Grand Peco.
        val peco = conjunto(PECOPECO, GRAND_PECO)
        assertEquals(3, peco.efectos.atributos.vit)
        assertEquals(3, peco.efectos.def)
    }

    @Test fun `con todas sus piezas puestas suma y con una menos no`() {
        val tres = listOf(puesta(ODIN, 16), puesta(VIDAR, 64), puesta(VALI, 4))
        val ef = Efectos.de(tres, d)
        assertEquals(5, ef.atributos.vit)
        assertEquals(10, ef.regenHpPct)
        val dos = Efectos.de(tres.take(2), d)
        assertEquals(0, dos.atributos.vit)
        assertEquals(0, dos.regenHpPct)
        // Las cartas cuentan encajadas en cualquier pieza puesta (PecoPeco en la armadura, Grand Peco en el escudo); sueltas, no.
        val cartas = Efectos.de(listOf(puesta(METALICA, 16, listOf(PECOPECO)), puesta(BROQUEL, 32, listOf(GRAND_PECO))), d)
        assertEquals(3, cartas.atributos.vit)
        assertEquals(3, cartas.def)
        assertEquals(0, Efectos.de(listOf(puesta(METALICA, 16, listOf(PECOPECO)), suelta(GRAND_PECO)), d).atributos.vit)
        // Lo de la clase entra con la clase.
        val magni = listOf(puesta(BROQUEL_DE_PIEDRA, 32), puesta(ODIN, 16), puesta(MAGNI, 256))
        assertEquals(11, Efectos.de(magni, d, "Knight").def)
        assertEquals(5, Efectos.de(magni, d, "Priest").def)
    }

    @Test fun `la proyeccion de la pieza que completa el conjunto suma su VIT y su regeneracion, y la que lo rompe los quita`() {
        val equipo = listOf(puesta(BASTON, 2), puesta(MANTO, 16), puesta(VIDAR, 64), puesta(VALI, 4))
        val yo = Luchador.armar(70, Atributos(1, 1, 30, 80, 40, 1), 5000, emptyMap(), equipo, d, "Priest")
        val conOdin = assertNotNull(Proyeccion.conPieza(yo, equipo, d.objeto(ODIN)!!, d))
        assertEquals(yo.atributos.vit + 5, conOdin.atributos.vit)
        assertEquals(yo.defVit + 5, conOdin.defVit)
        assertTrue(conOdin.hpMax > yo.hpMax, "${conOdin.hpMax} > ${yo.hpMax}")
        assertEquals(10, conOdin.efectos.regenHpPct)
        assertEquals(10, conOdin.efectos.regenSpPct)
        // Otra armadura no completa nada.
        val conCota = assertNotNull(Proyeccion.conPieza(yo, equipo, d.objeto(COTA)!!, d))
        assertEquals(yo.atributos.vit, conCota.atributos.vit)
        assertEquals(0, conCota.efectos.regenHpPct)
        // Con el conjunto completo (sus números del servidor ya lo traen), cambiar la Bênção lo rompe: se pierde lo que suma.
        val completo = listOf(puesta(BASTON, 2), puesta(ODIN, 16), puesta(VIDAR, 64), puesta(VALI, 4))
        val yo2 = Luchador.armar(70, Atributos(1, 1, 35, 80, 40, 1), 5300, emptyMap(), completo, d, "Priest")
        assertEquals(10, yo2.efectos.regenHpPct)
        val sinOdin = assertNotNull(Proyeccion.conPieza(yo2, completo, d.objeto(MANTO)!!, d))
        assertEquals(yo2.atributos.vit - 5, sinOdin.atributos.vit)
        assertEquals(yo2.defVit - 5, sinOdin.defVit)
        assertTrue(sinOdin.hpMax < yo2.hpMax)
        assertEquals(0, sinOdin.efectos.regenHpPct)
    }

    @Test fun `la guia se pone la pieza que completa el conjunto y deja puesta la que lo espera`() {
        val conLasOtras = base().filter { it.itemId != BASTON } + puesta(BASTON, 2) + puesta(VIDAR, 64) + puesta(VALI, 4) + suelta(ODIN)
        val r = assertNotNull(EquipoDeBuild.revisar(sacerdote, 70, "Priest", conLasOtras, d, 1_000_000, 250_000))
        val texto = r.lineas.joinToString("\n") { "${it.ranura} ${it.estado} ${it.objeto}: ${it.texto}" }
        val armadura = r.lineas.first { it.ranura == RanuraDeBuild.ARMADURA }
        // Sola, la Bênção (DEF 6) rinde menos que el Manto Sagrado (DEF 6 y DEF mágica +5); con el conjunto, más.
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA, armadura.estado, texto)
        assertEquals(ODIN, armadura.objeto, texto)
        // El Manteau de Vali se queda: es del conjunto (no se compra la capa de la build para cambiarlo).
        assertTrue(r.lineas.none { it.ranura == RanuraDeBuild.CAPA && it.estado in setOf(EquipoDeBuild.Estado.COMPRAR, EquipoDeBuild.Estado.EN_MOCHILA) }, texto)
        // Sin las Botas de Vidar (con los Zapatos), la Bênção sola no supera al Manto Sagrado: se queda en la mochila.
        val sinVidar = base() + puesta(ZAPATOS, 64) + puesta(VALI, 4) + suelta(ODIN)
        val r2 = assertNotNull(EquipoDeBuild.revisar(sacerdote, 70, "Priest", sinVidar, d, 1_000_000, 250_000))
        assertTrue(r2.lineas.none { it.objeto == ODIN && it.estado == EquipoDeBuild.Estado.EN_MOCHILA },
            r2.lineas.joinToString("\n") { "${it.ranura} ${it.estado} ${it.objeto}: ${it.texto}" })
    }

    @Test fun `la que falta de un conjunto se farmea aunque no sea de la build`() {
        assertTrue(d.caeDeComunes(ODIN), "la Bênção de Odin cae de un monstruo común")
        val l = EquipoDeBuild.paraFarmear(sacerdote, 70, "Priest", base() + puesta(VIDAR, 64) + puesta(VALI, 4), d, apoyo = true)
        val odin = assertNotNull(l.firstOrNull { it.itemId == ODIN }, l.toString())
        assertEquals(RanuraDeBuild.ARMADURA, odin.ranura)
        assertTrue(odin.razon.startsWith("completa el conjunto Bendición de Odin + Botas de Vidar + Manteau de Vali (VIT +5"), odin.razon)
        assertTrue("rinde más que Manto Sagrado (puesta)" in odin.razon, odin.razon)
        // Con una sola de las otras dos, no: el conjunto queda lejos.
        val conUna = EquipoDeBuild.paraFarmear(sacerdote, 70, "Priest", base() + puesta(VIDAR, 64) + puesta(SOBREPELIZ, 4), d, apoyo = true)
        assertTrue(conUna.none { it.itemId == ODIN }, conUna.toString())
        // Antes de poder ponérsela (nivel 65), tampoco.
        assertTrue(EquipoDeBuild.paraFarmear(sacerdote, 60, "Priest", base() + puesta(VIDAR, 64) + puesta(VALI, 4), d, apoyo = true)
            .none { it.itemId == ODIN })
    }

    @Test fun `el panel dice los completos, los que se completan con la mochila y a los que les falta una pieza`() {
        val completo = Conjuntos.resumen(listOf(puesta(ROSARIO, 8), puesta(ANILLO, 128)), d, "Priest")
        assertTrue(completo.startsWith("completo: Rosario + Anillo Espiritual (regeneración de SP % +9"), completo)
        val conLaMochila = Conjuntos.resumen(listOf(puesta(VIDAR, 64), puesta(VALI, 4), suelta(ODIN)), d, "Priest")
        assertTrue(conLaMochila.startsWith("se completa poniéndose Bendición de Odin: Bendición de Odin + Botas de Vidar + Manteau de Vali"), conLaMochila)
        val falta = Conjuntos.resumen(listOf(puesta(VIDAR, 64), puesta(VALI, 4)), d, "Priest")
        assertTrue("le falta 1: Bendición de Odin (con Botas de Vidar + Manteau de Vali: VIT +5" in falta, falta)
        assertEquals("", Conjuntos.resumen(listOf(puesta(MANTO, 16)), d, "Priest"))
        // Al Rosario solo le falta el Anillo Espiritual, pero solo cae de MVP: no se nombra.
        assertEquals("", Conjuntos.resumen(listOf(puesta(ROSARIO, 8)), d, "Priest"))
    }
}
