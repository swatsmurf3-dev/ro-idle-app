package roidle.nucleo

import org.junit.After
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * v1.370 (la revisión de errores): un conjunto entero va todo o nada (v1.368, [DeLaMochila.siguiente]: «a medias no da su bono y pierde lo que
 * llevaba»), pero eso solo miraba si cada pieza se podía poner, no si una ya se había pedido. La caza deja la pieza pedida como «reciente» 2 min (y,
 * si el servidor dice que no tres veces seguidas, cada vez más: horas) y pasa a la siguiente: con la primera del conjunto rechazada se ponía las
 * otras solas, y lo que llevaba en esos lugares no volvía en 24 h. Con el equipo de GrinSluner (el del informe de la v1.368).
 */
class LaPiezaQueNoEntraV370Test {
    private val d = DatosDelJuego.delRecurso()
    private val pocion = Pociones.de(listOf(504, 503, 505), d)
    private var n = 0
    private fun p(id: Int, donde: Long, refino: Int = 0) = EnMochila(++n, id, 5, 1, donde, refino)
    private fun pz(id: Int, refino: Int = 0) = p(id, d.objeto(id)!!.equipo!!.donde.toLong(), refino)
    private fun build() = d.builds.first { it.id == "cacador-dex" }

    /** Arco del Edén III, Uniforme del Edén IV, Manto de Vali +5, Botas de Vidar +5, Diadema de Fricca, Gafas de friki, dos accesorios y sus flechas. */
    private val deGrin = listOf(p(18106, 34), pz(EDEN_IV), pz(VALI, 5), pz(VIDAR, 5), pz(5124), pz(2243), pz(2262), p(2610, 8), p(2613, 128),
        EnMochila(++n, 1767, 5, 5000, 32768, 0))
    private fun grin(m: List<EnMochila>) = Luchador.armar(94, Atributos(1, 73, 30, 14, 93, 36), 7102, emptyMap(), m, d, "Hunter", sumarEquipo = true, nivelClase = 50)
    private val doble = listOf(d.habilidad(46, 10, "Disparo Doble")!!)

    private var soloAntes = false
    @Before fun conSoloLaBuild() {
        soloAntes = EquipoDeBuild.soloLaBuild; EquipoDeBuild.soloLaBuild = true; PesosDeRunas.olvidar(); ArmaQueCae.olvidar(); ConjuntosMedidos.olvidar()
        PesosDeRunas.guardar("cacador-dex", PesosDeRunas.medir(grin(deGrin), "abyss_03", d, null, emptySet(), pocion, 1.0, doble, 682, false, 1)!!)
        // El conjunto de su build, medido con el motor de caza: le sube lo que rinde un 10 % (a +0, como lo tiene).
        ConjuntosMedidos.guardar("cacador-dex", "GrinSluner", "Hunter", 94, mapOf(DE_FRICCO to
            ConjuntosMedidos.Medida(10.2, 10.2, 0.0, DE_FRICCO.associateWith { 4 }, DE_FRICCO.associateWith { 0 }, 9, true)))
    }
    @After fun comoEstaba() { EquipoDeBuild.soloLaBuild = soloAntes; PesosDeRunas.olvidar(); ArmaQueCae.olvidar(); ConjuntosMedidos.olvidar() }

    private fun siguiente(mochila: List<EnMochila>, recientes: (Int, Int) -> Boolean) =
        DeLaMochila.siguiente(build(), 94, "Hunter", mochila, d, 5_000_000, 0, true, null, "", 0, recientes = recientes)

    /** La mochila con [s] ya puesta (lo que había en su lugar, a la mochila). */
    private fun conPuesta(m: List<EnMochila>, s: DeLaMochila.Ponerse) =
        m.map { o -> if (o.indice == s.indice) o.copy(puesto = s.donde.toLong()) else if (o.equipado && o.puesto.toInt() and s.donde != 0) o.copy(puesto = 0L) else o }

    @Test fun `la pieza del conjunto que se pidio y sigue en la mochila frena las demas`() {
        val m = deGrin + listOf(p(BENDICION, 0), p(FRICCO, 0), p(HALCON, 0))
        val primera = siguiente(m) { _, _ -> false }!!
        assertTrue(primera.texto, "me la pongo: el conjunto" in primera.texto && primera.objeto in DE_FRICCO)
        // La pidió y el servidor todavía no contesta, o dijo que no: ninguna otra del conjunto se pone sola mientras tanto.
        val pedida: (Int, Int) -> Boolean = { id, _ -> id == primera.objeto }
        assertNull("no se pone otra pieza del conjunto mientras la primera sigue en la mochila", siguiente(m, pedida))
        // Cuando entra la primera, siguen las otras (aunque la primera siga contando como pedida hace poco).
        val segunda = siguiente(conPuesta(m, primera), pedida)!!
        assertTrue(segunda.texto, segunda.objeto in DE_FRICCO)
        assertNotEquals(primera.objeto, segunda.objeto)
        // Y la tercera, igual: con la segunda pedida y todavía en la mochila, espera.
        assertNull(siguiente(conPuesta(m, primera)) { id, _ -> id == segunda.objeto })
    }

    private companion object {
        const val BENDICION = 2353; const val FRICCO = 2417; const val HALCON = 2516
        const val EDEN_IV = 15031; const val VALI = 2517; const val VIDAR = 2418
        val DE_FRICCO = listOf(BENDICION, FRICCO, HALCON)
    }
}
