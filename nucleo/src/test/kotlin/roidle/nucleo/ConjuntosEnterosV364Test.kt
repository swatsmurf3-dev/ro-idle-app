package roidle.nucleo

import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.364 (Angel: «Necesito que tú analices esas builds, sus equipamientos, hay equipos que dan stats específicos con sets completos, que tomes en
 * cuenta la clase del personaje y los stats que más les benefician y así diseñes las builds de las clases»).
 * - El equipo medido de cada build cuenta ahora lo de los mini jefes y la Guarida de los Jefes: ahí caen los conjuntos de Goibne y de la Bendición
 *   de Odín, que la medida dejaba fuera. Un conjunto va entero o no va: la build no pide una pieza de cada uno.
 * - La app busca un conjunto de la build entero aunque cada pieza sola rinda menos que lo puesto ([EquipoDeBuild.paraFarmear]), y el panel lo
 *   dice como objetivo y no como «se queda» ([EquipoDeBuild.revisar]).
 */
class ConjuntosEnterosV364Test {
    private val GOIBNE = listOf(2354, 2419, 2520, 5128)   // Armadura, Grebas, Hombreras y Yelmo.
    private val d = GuiaSinMedir.datos
    private val conLoMedido = DatosDelJuego.delRecurso()
    private var n = 0
    private fun p(id: Int, donde: Int, refino: Int = 0, cantidad: Int = 1, cartas: List<Int> = emptyList()) = EnMochila(++n, id, 5, cantidad, donde.toLong(), refino, cartas)
    private val EDEN_4 = d.objetos.first { it.nombre == "Uniforme del Edén IV" }.id

    private var soloAntes = false
    @Before fun conSoloLaBuild() { soloAntes = EquipoDeBuild.soloLaBuild; EquipoDeBuild.soloLaBuild = true; PesosDeRunas.olvidar(); ArmaQueCae.olvidar() }
    @After fun comoEstaba() { EquipoDeBuild.soloLaBuild = soloAntes; PesosDeRunas.olvidar(); ArmaQueCae.olvidar() }

    /** GrinSluner (Cazador 94), como en el informe: las Botas de Vidar +4, la Diadema de Fricca, el Uniforme del Edén IV y el Manto de Vali. */
    private fun deGrin(armadura: EnMochila = p(EDEN_4, 16)) = listOf(p(2418, 64, 4), p(5124, 256), p(2262, 1), p(2610, 8), p(2613, 128), p(18106, 34), armadura,
        p(2517, 4), p(1767, 32768, 0, 8000))
    /** La build del Cazador con el conjunto de Goibne delante en sus cuatro ranuras, como lo deja lo medido. */
    private fun conGoibne(): Build {
        val b = d.builds.first { it.id == "cacador-dex" }
        val filas = """{"cacador-dex": [[95,"topo",[5128],"x"],[95,"armadura",[2354],"x"],[95,"capa",[2520],"x"],[95,"calcado",[2419],"x"]]}"""
        return EquipoMedido.aplicar(listOf(b), EquipoMedido.leer(JSONObject(filas))).single()
    }
    private fun busca(b: Build, m: List<EnMochila>) = EquipoDeBuild.paraFarmear(b, 94, "Hunter", m, d)

    @Test fun `el conjunto entero se busca aunque cada pieza sola rinda menos que lo puesto`() {
        val m = deGrin()
        // Con una sola pieza del conjunto en la build (la guía pedía solo la armadura), como antes: ninguna de las cuatro le gana a lo que lleva.
        val antes = busca(d.builds.first { it.id == "cacador-dex" }, m).map { it.itemId }
        assertTrue(GOIBNE.none { it in antes }, "$antes")
        // Con las cuatro en la build, se buscan las cuatro: cada una con su parte de lo que mejora el conjunto entero.
        val objetivos = busca(conGoibne(), m).filter { it.itemId in GOIBNE }
        assertEquals(GOIBNE.toSet(), objetivos.map { it.itemId }.toSet())
        for (o in objetivos) {
            assertTrue(o.razon.startsWith("es del conjunto Armadura de Goibne + Grebas de Goibne + Hombreras de Goibne + Yelmo de Goibne (VIT +5"), o.razon)
            assertTrue(o.mejora!! >= PlanDeFarmeo.MEJORA_MINIMA, "${o.itemId}: ${o.mejora}")
        }
        assertEquals(1, objetivos.map { it.mejora }.distinct().size, "cada una vale su parte")
    }

    @Test fun `con tres de las cuatro, la que falta vale el conjunto entero`() {
        val con3 = deGrin() + listOf(p(5128, 0), p(2354, 0), p(2520, 0))
        val o = busca(conGoibne(), con3).single { it.itemId in GOIBNE }
        assertEquals(2419, o.itemId)
        assertTrue(o.razon.startsWith("completa el conjunto"), o.razon)
        val una = busca(conGoibne(), deGrin()).first { it.itemId == 2419 }.mejora!!
        assertTrue(o.mejora!! > una * 4, "${o.mejora} frente a $una")
    }

    @Test fun `lo puesto con cartas que no es de la build no se cambia por el conjunto`() {
        val m = deGrin(armadura = p(EDEN_4, 16, cartas = listOf(4105)))
        assertTrue(busca(conGoibne(), m).none { it.itemId in GOIBNE })
    }

    @Test fun `el panel dice la pieza del conjunto como objetivo y no que lo puesto se queda`() {
        val l = EquipoDeBuild.revisar(conGoibne(), 94, "Hunter", deGrin(), d)!!.lineas.first { it.ranura == RanuraDeBuild.ARMADURA }
        assertEquals(EquipoDeBuild.Estado.CAE to 2354, l.estado to l.objeto)
        assertTrue("Guarida de los Jefes III" in l.texto && "es del conjunto Armadura de Goibne" in l.texto && "tienes 0 de 4" in l.texto, l.texto)
        assertTrue(l.texto.endsWith("Sola rinde menos que Uniforme del Edén IV, que se queda hasta tenerlo entero."), l.texto)
        // Sin el conjunto en la build, como antes: lo puesto se queda.
        val antes = EquipoDeBuild.revisar(d.builds.first { it.id == "cacador-dex" }, 94, "Hunter", deGrin(), d)!!.lineas.first { it.ranura == RanuraDeBuild.ARMADURA }
        assertEquals(EquipoDeBuild.Estado.SE_QUEDA, antes.estado)
    }

    // ── El equipo medido, con los conjuntos enteros ──

    private fun primeras(b: Build) = b.equipoCompleto.last().piezas.map { it.item }

    /**
     * Una build no pide una pieza de cada conjunto: de los que lo medido le pone delante, tiene todas sus piezas delante, y el que lleva un
     * escudo no va con un arma de dos manos.
     */
    @Test fun `lo medido no deja un conjunto a medias`() {
        var deConjunto = 0
        for (b in conLoMedido.builds) {
            val f = b.equipoCompleto.lastOrNull() ?: continue
            val delante = primeras(b).groupingBy { it }.eachCount()
            val dosManos = f.piezas.firstOrNull { it.ranura == RanuraDeBuild.ARMA }?.let { conLoMedido.objeto(it.item)?.equipo?.donde?.let { m -> m and 34 == 34 } } == true
            for (p in f.piezas.filter { "la medida es con todas puestas" in it.porque }) {
                val suyos = conLoMedido.conjuntosDe(p.item).filter { it.completo(delante) }
                assertTrue(suyos.isNotEmpty(), "${b.id}: ${conLoMedido.objeto(p.item)?.nombre} sin el resto de su conjunto")
                assertFalse(dosManos && suyos.all { c -> c.piezas.any { conLoMedido.objeto(it)?.equipo?.donde == 32 } }, "${b.id}: un escudo con arma de dos manos")
                deConjunto++
            }
        }
        assertTrue(deConjunto >= 120, "$deConjunto piezas de conjunto")
    }

    /** Cuántas builds llevan delante un conjunto entero que se consigue (sin piezas de MVP): casi todas. */
    @Test fun `casi todas las builds llevan un conjunto entero`() {
        val con = conLoMedido.builds.filter { b -> b.equipoCompleto.lastOrNull()?.piezas?.any { "la medida es con todas puestas" in it.porque } == true }
        assertTrue(con.size >= 45, "${con.size}: ${con.map { it.id }}")
    }

    @Test fun `los conjuntos de cada clase, por lo que le sirve`() {
        fun completo(id: String, piezas: List<Int>) = primeras(conLoMedido.builds.first { it.id == id }).containsAll(piezas)
        val ODIN = 2353; val MAGNI = 5122; val BROQUEL_DE_PIEDRA = 2114; val VIDAR = 2418; val VALI = 2517; val FRICCO = 2417; val HALCON = 2516
        // El de Goibne (VIT +5, HP +15 %, SP +5 %, DEF +5, MDEF +15): los Caballeros que reciben los golpes.
        for (id in listOf("cavaleiro-lanca", "cavaleiro-tyr")) assertTrue(completo(id, GOIBNE), id)
        // La Bendición de Odín con el Calzado de Fricco y la Bufanda de halcón (AGI +3, HP y SP +5 %): los que viven de esquivar.
        for (id in listOf("assassino-katar", "cacador-dex", "justiceiro-pistola", "cavaleiro-agi")) assertTrue(completo(id, listOf(ODIN, FRICCO, HALCON)), id)
        // La Bendición con el Gorro de Magni y el Broquel de piedra (DEF y MDEF +5; a la línea del Espadachín, DEF +6 más) y con las Botas de
        // Vidar y el Manto de Vali (VIT +5): el Templario que tanquea y el Sacerdote que apoya.
        for (id in listOf("templario-gc", "sacerdote-suporte")) assertTrue(completo(id, listOf(ODIN, MAGNI, BROQUEL_DE_PIEDRA, VIDAR, VALI)), id)
        // Los dos de la Bendición, con el de esquivar: el Monje de combos.
        assertTrue(completo("monge-combo", listOf(ODIN, MAGNI, BROQUEL_DE_PIEDRA, FRICCO, HALCON)))
        // Los de magia, que no esquivan: el de la Bendición con el Gorro de Magni y el Broquel de piedra.
        assertTrue(completo("bruxo-jupitel", listOf(ODIN, MAGNI, BROQUEL_DE_PIEDRA)))
    }
}
