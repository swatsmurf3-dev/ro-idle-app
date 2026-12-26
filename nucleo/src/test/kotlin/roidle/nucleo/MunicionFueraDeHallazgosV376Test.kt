package roidle.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.376 (Angel, 26-dic: «en la ventana de actividad en hallazgos solo quiero que las municiones no las detecte ahí porque ahorita muchas flechas se
 * recogieron y me hace demasiado spam»). Las flechas de su build contaban como «le sirve»: cada tipo, con su fila, su línea en el registro y su
 * aviso en el teléfono.
 */
class MunicionFueraDeHallazgosV376Test {
    private val d = DatosDelJuego.delRecurso()
    private val ahora = 1_800_000_000_000L
    private val cristal = d.objetos.first { it.nombre == "Flecha de cristal" }
    private val broquel = d.objeto(2103)!!
    private val carta = d.objeto(4001)!!

    private fun de(o: DatosDelJuego.Objeto, motivo: String? = null, chance: Double? = d.mejorProbabilidad(o.id), buscado: Boolean = false, cuando: Long = ahora) =
        Hallazgos.de(o, 1, emptyList(), chance, motivo, buscado, "SandSliner", "alde_dun02", cuando)

    @Test fun `ninguna municion es un hallazgo, tampoco la de su build, la rara ni la que buscas`() {
        val municion = d.objetos.filter { it.tipo == "Munición" }
        assertTrue("Flechas, balas, esferas, shurikens y kunais: ${municion.size}", municion.size >= 48)
        for (o in municion) {
            assertTrue(o.nombre, Hallazgos.esMunicion(o))
            assertFalse(o.nombre, Hallazgos.candidato(o, 0.0001, buscado = true, deBuild = true))
            assertNull(o.nombre, de(o, "es de su build", chance = 0.0001, buscado = true))
            assertNull(o.nombre, de(o))
        }
        // Las que la app usa y compra están todas.
        for (id in Municion.FLECHAS.keys + Municion.BALAS.keys + Municion.ESFERAS.keys) d.objeto(id)?.let { assertTrue(it.nombre, Hallazgos.esMunicion(it)) }
    }

    @Test fun `el equipo, las cartas y los materiales siguen como antes`() {
        assertTrue(d.objetos.filter { Hallazgos.esEquipo(it) || Hallazgos.esCarta(it) }.none { Hallazgos.esMunicion(it) })
        assertEquals(Hallazgos.Tipo.EQUIPO, de(broquel)!!.tipo)
        assertEquals(Hallazgos.Tipo.CARTA, de(carta, "falta en su álbum")!!.tipo)
        // El Shuriken Huuma es un arma y el Shuriken roto, un material: no son munición.
        for (n in listOf("Shuriken Huuma Alado", "Shuriken roto")) assertFalse(n, Hallazgos.esMunicion(d.objetos.first { it.nombre == n }))
        assertNotNull(de(d.objetos.first { it.nombre == "Shuriken roto" }, chance = 0.004))
    }

    @Test fun `las flechas que quedaron anotadas de antes se sacan y lo demas queda igual`() {
        fun flecha(cuando: Long) = Hallazgos.Hallazgo(cuando, "SandSliner", "alde_dun02", cristal.id, 40, Hallazgos.Tipo.OBJETO, Hallazgos.Destino.LE_SIRVE, "es de su build")
        val h = Hallazgos()
        h.anotar(de(carta, "falta en su álbum")!!); h.anotar(flecha(ahora + 1000)); h.anotar(de(broquel, cuando = ahora + 2000)!!); h.anotar(flecha(ahora + 3_600_000L))
        h.marcarVistos(ahora + 500)
        assertEquals(4, h.cuantos); assertEquals(3, h.nuevos())
        val antes = h.version
        assertEquals(2, h.quitar { d.objeto(it.itemId)?.let(Hallazgos::esMunicion) == true })
        assertEquals(listOf(broquel.id, carta.id), h.recientes().map { it.itemId })
        assertEquals("lo que ya viste sigue visto", ahora + 500, h.visto)
        assertEquals(1, h.nuevos())
        assertTrue("se guarda sin ellas", h.version > antes)
        // Sin ninguna, no hay nada nuevo que guardar.
        val despues = h.version
        assertEquals(0, h.quitar { d.objeto(it.itemId)?.let(Hallazgos::esMunicion) == true })
        assertEquals(despues, h.version)
    }
}
