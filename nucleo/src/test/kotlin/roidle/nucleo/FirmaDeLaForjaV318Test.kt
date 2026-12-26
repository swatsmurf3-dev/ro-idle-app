package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.318: las cuatro palabras de las cartas de una pieza forjada (la primera en 255), hecha por alguien (254) o de un huevo de mascota
 * (65280) son la firma, no cartas: el cliente del juego no muestra sus huecos y el motor lleva la forja aparte. Antes sumaban lo del objeto
 * con ese número: un arma forjada con dos estrellas (2560 en la segunda) traía lo del Manto del Grupo del Edén I, 10 % menos de daño neutro.
 */
class FirmaDeLaForjaV318Test {
    private val datos = DatosDelJuego.delRecurso()
    private fun paquete(b: ByteArray) = Fragmentador(TablaDeTamanos.delRecurso()).alimentar(b).single() as Fragmento.Paquete
    private fun sinRunas(e: Escritor) = repeat(5) { e.u16(0).u16(0).u8(0) }

    /** EQUIP2 (68 bytes por pieza) con un Cuchillo puesto en la mano derecha y esas cuatro palabras de cartas. */
    private fun cuchilloCon(vararg palabras: Long): EnMochila {
        val e = Escritor(1 + 68).u8(0)
        e.u16(2).u32(1201).u8(5).u32(0x02).u32(0x02); palabras.forEach { e.u32(it) }; e.u32(0).u16(0).u16(0).u8(0)
        sinRunas(e); e.u8(0).u8(0).u8(1)
        return Leer.mochila(paquete(ServidorFalso.variable(Id.ZC_SPLIT_ITEMLIST_EQUIP2, e.bytes()))).single()
    }

    @Test fun `el arma forjada no suma lo del objeto que coincide con su firma`() {
        // Dos estrellas sin elemento (2560) y el personaje que la hizo, 150217: 19145 y 2.
        val forjada = cuchilloCon(255, 2560, 19145, 2)
        assertEquals(listOf(255, 2560, 19145, 2), forjada.cartas, "la firma se guarda tal cual: distingue una pieza de otra")
        assertTrue(forjada.firmada)
        assertEquals(emptyList(), forjada.cartasConEfecto)
        assertEquals(10, datos.objeto(2560)?.efectos?.relem?.get(0), "el Manto del Grupo del Edén I da 10 % menos de daño neutro")
        assertEquals(0, Efectos.de(listOf(forjada), datos).relem[0], "la firma no es el Manto del Grupo del Edén I")
    }

    @Test fun `lo hecho por alguien y el huevo tampoco llevan cartas`() {
        for (primera in listOf(254L, 65280L)) {
            val o = cuchilloCon(primera, 2560, 19145, 2)
            assertTrue(o.firmada, "primera palabra $primera")
            assertEquals(emptyList(), o.cartasConEfecto)
            assertEquals(0, Efectos.de(listOf(o), datos).relem[0])
        }
    }

    @Test fun `la firma no cuenta como pieza de un conjunto`() {
        val forjada = cuchilloCon(255, 2560, 19145, 2)
        assertEquals(mapOf(1201 to 1), Conjuntos.puestos(listOf(forjada)))
        val conCarta = cuchilloCon(4003, 0, 0, 0)
        assertEquals(mapOf(1201 to 1, 4003 to 1), Conjuntos.puestos(listOf(conCarta)))
    }

    @Test fun `la pieza propia firmada se proyecta sin cartas`() {
        // Una Cota de Malla [1] hecha por el personaje 135075 (4003 y 2, como la Carta Pupa: HP +700): rinde lo mismo que la de tienda.
        val d = datos
        val equipo = listOf(EnMochila(700, 1119, 5, 1, 2L, 0), EnMochila(701, 2314, 5, 1, 16L, 0))
        val yo = Luchador.armar(40, Atributos(40, 20, 30, 10, 30, 5), 2600, emptyMap(), equipo, d, "Crusader")
        val firmada = EnMochila(702, 2315, 5, 1, 0L, 0, listOf(254, 0, 4003, 2))
        val deTienda = kotlin.test.assertNotNull(Proyeccion.conPieza(yo, equipo + firmada, d.objeto(2315)!!, d))
        val propia = kotlin.test.assertNotNull(Proyeccion.conPiezaPropia(yo, equipo + firmada, firmada, d))
        assertEquals(deTienda.hpMax, propia.hpMax, "la firma no es la Carta Pupa")
        // Con la Carta Pupa de verdad, los 700 de HP (como siempre).
        val conPupa = firmada.copy(cartas = listOf(4003, 0, 0, 0))
        assertEquals(deTienda.hpMax + 700, kotlin.test.assertNotNull(Proyeccion.conPiezaPropia(yo, equipo + conPupa, conPupa, d)).hpMax)
    }

    @Test fun `una pieza con cartas de verdad las sigue sumando`() {
        // Un Cuchillo con lo del Manto en el primer hueco (como si fuera una carta): suma, como siempre.
        val conCarta = cuchilloCon(2560, 0, 0, 0)
        assertFalse(conCarta.firmada)
        assertEquals(listOf(2560), conCarta.cartasConEfecto)
        assertEquals(10, Efectos.de(listOf(conCarta), datos).relem[0])
        val sinCartas = cuchilloCon(0, 0, 0, 0)
        assertFalse(sinCartas.firmada)
        assertEquals(emptyList(), sinCartas.cartasConEfecto)
        assertFalse(EnMochila(1, 1201, 5, 1, 2L, 0).firmada, "sin palabras (lo recibido de a uno sin cartas)")
    }
}
