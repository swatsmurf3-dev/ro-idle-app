package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.185: las runas de cada pieza (las «opciones aleatorias» del juego) se leen de las listas de la mochila, de lo recogido y de
 * ZC_CHANGE_ITEM_OPTION, y cuentan en lo que vale la pieza: la que cayó con buenas runas le gana a la de tienda. Nunca se resortean.
 */
class RunasTest {
    private val d = DatosDelJuego.delRecurso()
    private fun paquete(b: ByteArray) = Fragmentador(TablaDeTamanos.delRecurso()).alimentar(b).single() as Fragmento.Paquete
    private fun runas(e: Escritor, vararg r: Runa) = repeat(5) { i -> val x = r.getOrNull(i); e.u16(x?.id ?: 0).u16(x?.valor ?: 0).u8(x?.rareza ?: 0) }

    @Test fun `la lista de la mochila trae las runas de cada pieza (EQUIP2, 68 bytes)`() {
        val e = Escritor(1 + 68 * 2).u8(0)
        // Índice, objeto, tipo, ubicación, puesto, 4 cartas, vencimiento, ligado, aspecto, cuántas, 5 runas, refino, grado, marcas.
        e.u16(2).u32(2301).u8(5).u32(0x10).u32(0x10); repeat(4) { e.u32(0) }; e.u32(0).u16(0).u16(0).u8(2)
        runas(e, Runa(1, 250, 3), Runa(20, 3, 2)); e.u8(4).u8(0).u8(1)
        e.u16(3).u32(2401).u8(5).u32(0x40).u32(0); repeat(4) { e.u32(0) }; e.u32(0).u16(0).u16(0).u8(0)
        runas(e); e.u8(0).u8(0).u8(1)
        val l = Leer.mochila(paquete(ServidorFalso.variable(Id.ZC_SPLIT_ITEMLIST_EQUIP2, e.bytes())))
        assertEquals(listOf(Runa(1, 250, 3), Runa(20, 3, 2)), l[0].runas)
        assertEquals(4, l[0].refino); assertEquals(0x10L, l[0].puesto)
        assertEquals(emptyList(), l[1].runas); assertEquals(3, l[1].indice)
        assertEquals("HP máx. +250 (Legendaria) · DEF +3 (Rara)", Runas.lista(l[0].runas))
        assertTrue(Runas.buenas(l[0].runas))
    }

    @Test fun `la lista EQUIP (67 bytes) también, con el refino antes de las cartas`() {
        val e = Escritor(1 + 67).u8(0)
        e.u16(5).u32(1201).u8(5).u32(0x02).u32(0x02).u8(6); repeat(4) { e.u32(0) }; e.u32(0).u16(0).u16(0).u8(1)
        runas(e, Runa(17, 2, 0)); e.u8(1)
        val o = Leer.mochila(paquete(ServidorFalso.variable(Id.ZC_SPLIT_ITEMLIST_EQUIP, e.bytes()))).single()
        assertEquals(6, o.refino); assertEquals(listOf(Runa(17, 2, 0)), o.runas)
        assertEquals("ATK +2 (Común)", Runas.lista(o.runas))
        assertTrue(!Runas.buenas(o.runas))
    }

    @Test fun `lo recogido (ACK8) trae sus runas y el refino del final`() {
        val e = Escritor(70).u16(Id.ZC_ITEM_PICKUP_ACK8).u16(12).u16(1).u32(2301).u8(1).u8(0)
            .u32(0).u32(0).u32(0).u32(0).u32(16).u8(5).u8(0) // cartas, ubicación, tipo, resultado
            .u32(0).u16(0)                                     // vencimiento, ligado
        runas(e, Runa(22, 12, 3), Runa(2, 7, 1))
        val b = e.u8(0).u16(0).u8(2).u8(0).bytes()             // favorito, aspecto, refino, grado
        val r = Leer.recogido(Fragmento.Paquete(Id.ZC_ITEM_PICKUP_ACK8, b))
        assertEquals(2, r.refino); assertEquals(listOf(Runa(22, 12, 3), Runa(2, 7, 1)), r.runas)
        val m = Mochila(); m.recogido(r.indice, r.itemId, r.cantidad, r.tipo, r.refino, r.cartas, r.runas)
        assertEquals(r.runas, m.objeto(12)!!.runas)
    }

    @Test fun `la ficha ZC_CHANGE_ITEM_OPTION se lee con su formato (no se aplica a la mochila)`() {
        val e = Escritor(48).u16(Id.ZC_CHANGE_ITEM_OPTION).u16(12).u8(0).u32(0).u32(0).u32(0).u32(0)
        runas(e, Runa(24, 9, 3))
        val c = Leer.cambioDeRunas(paquete(e.u8(3).u8(0).bytes()))
        assertEquals(12, c.indice); assertEquals(listOf(Runa(24, 9, 3)), c.runas); assertEquals(3, c.refino)
    }

    @Test fun `lo recogido con el 7 tambien trae sus runas`() {
        val e = Escritor(69).u16(Id.ZC_ITEM_PICKUP_ACK7).u16(12).u16(1).u32(2301).u8(1).u8(0).u8(4)
            .u32(0).u32(0).u32(0).u32(0).u32(16).u8(5).u8(0).u32(0).u16(0)
        runas(e, Runa(20, 5, 2))
        val r = Leer.recogido(Fragmento.Paquete(Id.ZC_ITEM_PICKUP_ACK7, e.u8(0).u16(0).bytes()))
        assertEquals(4, r.refino); assertEquals(listOf(Runa(20, 5, 2)), r.runas)
    }

    @Test fun `valen en las unidades de la pieza, según cómo pega`() {
        assertEquals(2.0, Runas.valor(listOf(Runa(20, 2, 0))), 1e-9)               // DEF +2 = DEF +2 de la pieza
        assertEquals(2.5, Runas.valor(listOf(Runa(1, 250, 3))), 1e-9)              // HP +250
        assertEquals(6.0, Runas.valor(listOf(Runa(14, 10, 3)), magia = true), 1e-9) // ATK mágico +10 % para el mago
        assertEquals(0.0, Runas.valor(listOf(Runa(14, 10, 3))), 1e-9)              // y nada para el que pega con el arma
        assertEquals(4.0, Runas.valor(listOf(Runa(170, 10, 3)), magia = true), 1e-9) // conjuración −10 %
        assertEquals(-10, Runas.bono(listOf(Runa(170, 10, 3)), "conjuracao%"))     // en negativo, como en los datos
        assertEquals(5.0, Runas.valor(listOf(Runa(166, 10, 3)), distancia = true), 1e-9)
        assertEquals(0.0, Runas.valor(emptyList()), 1e-9)
        assertEquals("efecto 999: 5", Runas.texto(Runa(999, 5, 0)))
    }

    // Espadachín 20 con la build de solo Botas en el calzado (como PrepararEnLaMochilaTest).
    private val build = d.builds.first { it.id == "cavaleiro-tyr" }
    private val conBotas = build.copy(equipoCompleto = listOf(EquipoDeFase("Prueba", 1, 99,
        listOf(PiezaDeBuild(RanuraDeBuild.CALZADO, 2405, emptyList(), "prueba")), emptyList())))
    private val elunium = EnMochila(3, 985, 3, 10, 0L, 0)
    private fun calzado(m: List<EnMochila>) = EquipoDeBuild.revisar(conBotas, 20, "Swordman", m, d)!!.lineas.first { it.ranura == RanuraDeBuild.CALZADO }

    @Test fun `una pieza fuera de la build con una runa Legendaria de DEF le gana a la de la build puesta`() {
        val botas = EnMochila(1, 2405, 5, 1, 64L, 0)
        val zapatos = EnMochila(2, 2403, 5, 1, 0L, 0, emptyList(), listOf(Runa(20, 12, 3)))
        val l = calzado(listOf(botas, zapatos, elunium))
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA, l.estado, l.texto)
        assertEquals(2, l.indice); assertTrue(l.fueraDeBuild); assertTrue("DEF +12 (Legendaria)" in l.texto, l.texto)
        // Sin la runa, las Botas de la build se quedan.
        assertEquals(EquipoDeBuild.Estado.PUESTO, calzado(listOf(botas, zapatos.copy(runas = emptyList()), elunium)).estado)
    }

    @Test fun `de dos copias iguales se pone la de mejores runas`() {
        val sinRunas = EnMochila(1, 2405, 5, 1, 0L, 0)
        val conRunas = EnMochila(2, 2405, 5, 1, 0L, 0, emptyList(), listOf(Runa(1, 120, 2)))
        val l = calzado(listOf(sinRunas, conRunas, elunium))
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA, l.estado, l.texto)
        assertEquals(2, l.indice)
    }

    @Test fun `la puesta cuenta con sus runas y la de la build se refina antes de cambiarla`() {
        // Zapatos (DEF 2) con DEF +3 Rara puestos = 5; las Botas de la build (DEF 4) a +0 rinden menos: se preparan en la mochila.
        val zapatos = EnMochila(1, 2403, 5, 1, 64L, 0, emptyList(), listOf(Runa(20, 3, 2)))
        val botas = EnMochila(2, 2405, 5, 1, 0L, 0)
        val l = calzado(listOf(zapatos, botas, elunium))
        assertEquals(EquipoDeBuild.Estado.PREPARAR, l.estado, l.texto)
        assertEquals(2, l.refinarA)
        // Sin la runa, las Botas ya rinden más: se ponen.
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA, calzado(listOf(zapatos.copy(runas = emptyList()), botas, elunium)).estado)
    }

    @Test fun `la proyección quita las runas de lo que sale y suma las de lo que entra`() {
        val katana = EnMochila(1, 1116, 5, 1, 34, 0)
        // Una armadura (2307 va en el cuerpo, 16) con precisión +10 Legendaria y DEF +2 Común.
        val capote = EnMochila(2, 2307, 4, 1, 16, 0, emptyList(), listOf(Runa(18, 10, 3), Runa(20, 2, 0)))
        val yo = Luchador.armar(40, Atributos(45, 10, 25, 1, 25, 1), 1100, emptyMap(), listOf(katana, capote), d)
        val capa = d.objeto(2307)!! // otra igual, sin runas
        val sinRunas = assertNotNull(Proyeccion.conPieza(yo, listOf(katana, capote), capa, d))
        assertEquals(yo.hit - 10, sinRunas.hit); assertEquals(yo.defEquipo - 2, sinRunas.defEquipo)
        val conRunas = assertNotNull(Proyeccion.conPieza(yo, listOf(katana, capote), capa, d, listOf(Runa(22, 7, 2), Runa(16, 5, 3))))
        assertEquals(yo.hit - 10, conRunas.hit); assertEquals(yo.flee + 7, conRunas.flee)
        assertTrue(conRunas.amotionMs < yo.amotionMs, "ASPD +5 %: el golpe tarda menos")
    }
}
