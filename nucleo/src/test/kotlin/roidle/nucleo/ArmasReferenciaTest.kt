package roidle.nucleo

import org.junit.Test
import kotlin.test.*

class ArmasReferenciaTest {
    private val d = DatosDelJuego.delRecurso()
    @Test fun ampliaSinInventarTiendasNiDrops() {
        assertTrue(d.armasDeReferencia >= 350)
        assertTrue(d.armasReconocidas >= 700)
        assertEquals(d.armasDeReferencia, ArmasReferencia.objetos.keys.count { d.armaEsReferencia(it) })
        for ((id,o) in ArmasReferencia.objetos) {
            if (!d.armaEsReferencia(id)) continue
            assertFalse(d.objetos.any { it.id == id })
            assertEquals(0, o.ventaNpc); assertEquals(0, o.precioCompra)
            assertTrue(o.tiendas.isEmpty()); assertTrue(o.dondeCaeWiki.isEmpty())
            assertFalse(o.equipo!!.refinable)
            assertEquals(o, d.objeto(id))
        }
        assertFalse(d.armaEsReferencia(1931))
        assertEquals("Musical", d.objeto(1931)?.equipo?.armaTipo)
        assertFalse(d.armaEsReferencia(1907))
        assertEquals(142, d.objeto(1907)?.equipo?.atk)
    }
    @Test fun identificaArmasEdenYClases() {
        for ((id,tipo) in mapOf(13066 to "Dagger",16014 to "Mace",13434 to "1hSword",1197 to "2hSword",
            1434 to "1hSpear",1391 to "2hAxe",1289 to "Katar",1658 to "Staff",1831 to "Knuckle",
            1583 to "Book",18106 to "Bow",1986 to "Whip",13310 to "Huuma",13112 to "Revolver")) {
            val o = d.objeto(id)!!
            assertEquals(tipo,o.equipo?.armaTipo,"id $id")
            val l = Luchador.armar(70,Atributos(1,30,30,60,70,1),2500,emptyMap(),
                listOf(EnMochila(1,id,4,1,2L,5)),d)
            assertEquals(tipo,l.armaTipo)
        }
        assertTrue(ReglasHabilidades.compatibleArma(330,d.objeto(1986)!!.equipo!!.armaTipo))
        assertTrue(ReglasHabilidades.compatibleArma(515,d.objeto(13112)!!.equipo!!.armaTipo))
    }
}
