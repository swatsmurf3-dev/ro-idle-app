package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals

class BotinTest {
    private val datos = DatosDelJuego.delRecurso()

    @Test
    fun `suma lo recogido y lo valora con la venta al NPC`() {
        val b = Botin()
        b.agregar(909, 10) // Jellopy, 3 z
        b.agregar(705, 4)  // Trébol, 5 z
        b.agregar(909, 5)
        assertEquals(19, b.objetos)
        assertEquals(15 * 3 + 4 * 5L, b.zeny(datos))
        val l = b.lineas(datos)
        assertEquals(listOf("Jellopy", "Trébol"), l.map { it.nombre })
        assertEquals(15, l[0].cantidad)
        assertEquals(45, l[0].total)
    }

    @Test
    fun `un objeto que no está en la wiki se cuenta sin precio`() {
        val b = Botin()
        b.agregar(99999999, 2)
        assertEquals("Objeto 99999999", b.lineas(datos).single().nombre)
        assertEquals(0, b.zeny(datos))
    }

    @Test
    fun `el aviso de recogida se lee en sus dos formatos`() {
        fun ack(id: Int, refino: Boolean, item: Long, cant: Int, res: Int): Fragmento.Paquete {
            val e = Escritor(2 + 2 + 2 + 4 + 2 + (if (refino) 1 else 0) + 16 + 4 + 1 + 1)
                .u16(id).u16(3).u16(cant).u32(item).u8(1).u8(0)
            if (refino) e.u8(0)
            val b = e.u32(0).u32(0).u32(0).u32(0).u32(0).u8(3).u8(res).bytes()
            return Fragmento.Paquete(id, b)
        }
        assertEquals(Leer.Recogido(909, 7, 0, 3, 3, 0), Leer.recogido(ack(Id.ZC_ITEM_PICKUP_ACK7, true, 909, 7, 0)))
        assertEquals(Leer.Recogido(705, 2, 1, 3, 3, 0), Leer.recogido(ack(Id.ZC_ITEM_PICKUP_ACK8, false, 705, 2, 1)))
    }

    @Test
    fun `el aviso de recogida del 8 trae el refino al final, completo como lo manda el servidor`() {
        // ZC_ITEM_PICKUP_ACK8 entero (70 bytes): la Guitarra I del Eden, que llega a +5. Antes se leía +0.
        val e = Escritor(70).u16(Id.ZC_ITEM_PICKUP_ACK8).u16(12).u16(1).u32(1931).u8(1).u8(0)
            .u32(0).u32(0).u32(0).u32(0).u32(2).u8(5).u8(0) // cartas, ubicación, tipo, resultado
            .u32(0).u16(0)                                    // vencimiento, ligado
        repeat(5) { e.u16(0).u16(0).u8(0) }                  // opciones
        val b = e.u8(0).u16(0).u8(5).u8(0).bytes()            // favorito, aspecto, refino, grado
        assertEquals(70, b.size)
        assertEquals(Leer.Recogido(1931, 1, 0, 12, 5, 5), Leer.recogido(Fragmento.Paquete(Id.ZC_ITEM_PICKUP_ACK8, b)))
        // El 7 entero (69 bytes) con su refino antes de las cartas.
        val e7 = Escritor(69).u16(Id.ZC_ITEM_PICKUP_ACK7).u16(12).u16(1).u32(1931).u8(1).u8(0).u8(4)
            .u32(0).u32(0).u32(0).u32(0).u32(2).u8(5).u8(0).u32(0).u16(0)
        repeat(5) { e7.u16(0).u16(0).u8(0) }
        assertEquals(4, Leer.recogido(Fragmento.Paquete(Id.ZC_ITEM_PICKUP_ACK7, e7.u8(0).u16(0).bytes())).refino)
    }
}
