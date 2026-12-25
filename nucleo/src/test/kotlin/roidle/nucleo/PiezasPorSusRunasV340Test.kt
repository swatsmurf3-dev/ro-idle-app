package roidle.nucleo

import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.340: las piezas que valen por sus runas. Un Anillo de plata no da nada, pero cae con 1 a 4 runas: con los accesorios vacíos rinde
 * más que nada (y con buenas runas, más que lo que pone la build). La guía ya hacía esto con lo de la mochila en las demás ranuras; los
 * accesorios se quedaban vacíos, y ninguna pieza que cae se buscaba por sus runas (para la cuenta valía 0).
 */
class PiezasPorSusRunasV340Test {
    private val d = DatosDelJuego.delRecurso()
    private var i = 500
    private fun puesta(id: Int, donde: Long, runas: List<Runa> = emptyList(), cartas: List<Int> = emptyList()) =
        EnMochila(i++, id, 5, 1, donde, 0, cartas, runas = runas)
    private fun enMochila(id: Int, runas: List<Runa> = emptyList()) = puesta(id, 0, runas)

    private val ANILLO_PLATA = 2611; private val ANILLO_ORO = 2610; private val CINTURON = 2627; private val ROSARIO = 2608
    private val ALABARDA = 1413; private val YELMO = 2228; private val GAFAS_UV = 2242; private val ARMADURA_METALICA = 2316
    private val MANTEAU = 2505; private val BOTAS = 2405; private val CARTA_ZEROM = 4044

    private val buenas = listOf(Runa(12, 50, 3), Runa(17, 16, 3), Runa(18, 12, 3))
    private val flojas = listOf(Runa(17, 1, 0))
    /** Lo que vale cada cosa para él (como lo mide el motor; aquí, puesto a mano). */
    private val medidos = PerfilDeRunas(pesos = mapOf("def" to 0.25, "spreg%" to 0.1, "atk" to 0.15, "hit" to 0.14, "sp" to 0.04))
    private val caballero get() = d.builds.first { it.id == "cavaleiro-lanca" }
    private fun sinAccesorios() = listOf(puesta(ALABARDA, 34), puesta(YELMO, 256), puesta(GAFAS_UV, 512), puesta(ARMADURA_METALICA, 16),
        puesta(MANTEAU, 4), puesta(BOTAS, 64))
    private fun accesorios(r: EquipoDeBuild.Revision) = r.lineas.filter { it.ranura == RanuraDeBuild.ACCESORIO }

    @Before fun sinMedir() { PesosDeRunas.olvidar(); RunasQueCaen.registro = null }
    @After fun limpio() { PesosDeRunas.olvidar(); RunasQueCaen.registro = null }

    @Test fun `un anillo de la mochila con runas va a la ranura vacia en lugar de comprar`() {
        val anillo = enMochila(ANILLO_PLATA, buenas)
        val r = assertNotNull(EquipoDeBuild.revisar(caballero, 80, "Knight", sinAccesorios() + anillo, d, zeny = 5_000_000, perfil = medidos))
        val l = accesorios(r).single { it.estado == EquipoDeBuild.Estado.EN_MOCHILA }
        assertEquals(anillo.indice, l.indice)
        assertTrue(l.fueraDeBuild && l.vacia)
        assertTrue(l.ponerEn == 8 || l.ponerEn == 128, "va en una mano exacta: ${l.ponerEn}")
        assertTrue("Anillo de plata" in l.texto && "ATQ +16" in l.texto, l.texto)
        // El otro lugar sigue con lo de la build; no se compran dos para uno solo.
        assertEquals(1, accesorios(r).count { it.estado == EquipoDeBuild.Estado.COMPRAR })
        assertEquals(2, accesorios(r).map { it.ponerEn }.distinct().size)
    }

    @Test fun `puesto, la guia no lo cambia por lo que rinde menos y con las dos manos no vuelve a proponer otro peor`() {
        val puesto = puesta(ANILLO_PLATA, 128, buenas)
        val otro = puesta(ANILLO_ORO, 8, buenas)
        val r = assertNotNull(EquipoDeBuild.revisar(caballero, 80, "Knight", sinAccesorios() + puesto + otro + enMochila(ANILLO_PLATA, flojas), d,
            zeny = 5_000_000, perfil = medidos))
        assertTrue(accesorios(r).all { it.estado == EquipoDeBuild.Estado.SE_QUEDA }, accesorios(r).toString())
        // Uno mejor en la mochila: en lugar del que menos rinde.
        val flojo = puesta(ANILLO_ORO, 8, flojas)
        val mejor = enMochila(ANILLO_ORO, buenas)
        val r2 = assertNotNull(EquipoDeBuild.revisar(caballero, 80, "Knight", sinAccesorios() + puesto + flojo + mejor, d, zeny = 5_000_000, perfil = medidos))
        val l = accesorios(r2).single { it.estado == EquipoDeBuild.Estado.EN_MOCHILA }
        assertEquals(mejor.indice to 8, l.indice to l.ponerEn)
    }

    @Test fun `no saca un accesorio con carta ni uno de la build que rinde mas`() {
        val conCarta = puesta(CINTURON, 128, cartas = listOf(CARTA_ZEROM))
        val bueno = puesta(CINTURON, 8, buenas)
        val anillo = enMochila(ANILLO_PLATA, listOf(Runa(17, 14, 3)))
        val r = assertNotNull(EquipoDeBuild.revisar(caballero, 80, "Knight", sinAccesorios() + conCarta + bueno + anillo, d, zeny = 5_000_000, perfil = medidos))
        assertNull(r.lineas.firstOrNull { it.indice == anillo.indice }, r.lineas.toString())
    }

    @Test fun `una pieza sin runas que no da nada no se pone`() {
        val r = assertNotNull(EquipoDeBuild.revisar(caballero, 80, "Knight", sinAccesorios() + enMochila(ANILLO_PLATA), d, zeny = 5_000_000, perfil = medidos))
        assertTrue(r.lineas.none { it.objeto == ANILLO_PLATA }, r.lineas.toString())
    }

    /** Lo recogido: [n] piezas que no son armas, con las runas de [runas]. */
    private fun recogidas(n: Int, runas: List<Runa>) = RegistroDeRunas().also { r ->
        repeat(n) { r.anotar(RegistroDeRunas.Pieza(it.toLong(), "Uno", "Knight", "gl_dun02", ANILLO_PLATA, false, 136, runas)) }
        // Las armas no cuentan: traen otras.
        repeat(n) { r.anotar(RegistroDeRunas.Pieza(it.toLong(), "Uno", "Knight", "gl_dun02", ALABARDA, true, 34, listOf(Runa(17, 20, 3), Runa(17, 20, 3)))) }
    }

    @Test fun `lo que valen las runas de una pieza que cae sale de las que ya cayeron`() {
        // Sin piezas anotadas, lo menos que puede traer: dos comunes. Poco, pero algo.
        val sinDatos = RunasQueCaen.tipicas(medidos)
        assertTrue(sinDatos > 0 && sinDatos < 1.0, "$sinDatos")
        RunasQueCaen.registro = recogidas(RunasQueCaen.MINIMO_PIEZAS - 1, buenas)
        assertEquals(sinDatos, RunasQueCaen.tipicas(medidos), 1e-9)
        // Con bastantes, la de la mitad: aquí todas iguales.
        RunasQueCaen.registro = recogidas(RunasQueCaen.MINIMO_PIEZAS, listOf(Runa(17, 8, 1), Runa(12, 20, 1)))
        assertEquals(8 * 0.15 + 20 * 0.1, RunasQueCaen.tipicas(medidos), 1e-9)
    }

    @Test fun `las ranuras vacias se buscan con piezas que caen por sus runas`() {
        RunasQueCaen.registro = recogidas(60, listOf(Runa(17, 8, 1), Runa(12, 20, 1)))
        val equipo = sinAccesorios()
        val r = assertNotNull(EquipoDeBuild.revisar(caballero, 80, "Knight", equipo, d, perfil = medidos, calcularFuera = true))
        val a = r.fuera.single { it.ranura == RanuraDeBuild.ACCESORIO }
        // El Anillo de plata es el que más cae en un mapa que ya abre (Glast Heim, 3,2 por cada 100).
        assertEquals(ANILLO_PLATA, a.itemId)
        assertTrue(a.porRunas)
        assertTrue("por las runas" in EquipoDeBuild.textoFuera(a, d), EquipoDeBuild.textoFuera(a, d))
        // El casco de abajo, que su build no pide, también.
        assertEquals(true, r.fuera.firstOrNull { it.ranura == RanuraDeBuild.ABAJO }?.porRunas)
        // Donde la build pide una pieza (la armadura, las botas), esa: es la que recibe el refino y la carta.
        assertTrue(r.fuera.filter { it.porRunas }.all { a -> a.ranura == RanuraDeBuild.ACCESORIO || r.fase.piezas.none { it.ranura == a.ranura } }, r.fuera.toString())
        // Se farmea con «Lo que rinda más»; con «Solo la build», no.
        val lista = EquipoDeBuild.paraFarmear(caballero, 80, "Knight", equipo, d, perfil = medidos, fueraDeLaBuild = true)
        assertTrue("por las runas" in lista.single { it.itemId == ANILLO_PLATA }.razon, lista.toString())
        assertTrue(EquipoDeBuild.paraFarmear(caballero, 80, "Knight", equipo, d, perfil = medidos).none { it.itemId == ANILLO_PLATA })
    }

    @Test fun `con las manos llenas de anillos como los que caen ya no se buscan mas`() {
        val tipicas = listOf(Runa(17, 8, 1), Runa(12, 20, 1))
        RunasQueCaen.registro = recogidas(60, tipicas)
        val equipo = sinAccesorios() + puesta(ANILLO_PLATA, 128, tipicas) + puesta(ANILLO_ORO, 8, tipicas)
        val r = assertNotNull(EquipoDeBuild.revisar(caballero, 80, "Knight", equipo, d, perfil = medidos, calcularFuera = true))
        // Otro anillo liso ya no mejora; uno que además da algo por sí solo, sí podría.
        assertTrue(r.fuera.none { it.ranura == RanuraDeBuild.ACCESORIO && d.objeto(it.itemId)!!.bonus.isEmpty() }, r.fuera.toString())
        // Con uno sin runas útiles, sí: en lugar de ese.
        val conFlojo = sinAccesorios() + puesta(ANILLO_PLATA, 128, tipicas) + puesta(ANILLO_ORO, 8, flojas)
        val a = EquipoDeBuild.revisar(caballero, 80, "Knight", conFlojo, d, perfil = medidos, calcularFuera = true)!!.fuera.single { it.ranura == RanuraDeBuild.ACCESORIO }
        assertEquals(listOf(ANILLO_ORO), a.sale.map { it.itemId })
    }
}
