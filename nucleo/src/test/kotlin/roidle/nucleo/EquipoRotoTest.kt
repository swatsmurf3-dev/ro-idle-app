package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.218 (juego 1.0.6, «equipamento que quebra»): los monstruos vuelven a romper arma, armadura, elmo y escudo como en el clásico. El
 * juego quita la pieza y no deja ponérsela hasta repararla; las listas del equipo la marcan (`IsDamaged`, el 2 de las marcas).
 */
class EquipoRotoTest {
    private val datos = DatosDelJuego.delRecurso()
    private fun paquete(b: ByteArray) = Fragmentador(TablaDeTamanos.delRecurso()).alimentar(b).single() as Fragmento.Paquete
    private fun sinRunas(e: Escritor) = repeat(5) { e.u16(0).u16(0).u8(0) }

    /** EQUIP2 (68 bytes): índice, objeto, tipo, ubicación, puesto, 4 cartas, vencimiento, ligado, aspecto, cuántas, 5 runas, refino, grado, marcas. */
    private fun equip2(vararg piezas: Triple<Int, Int, Int>): ByteArray {
        val e = Escritor(1 + 68 * piezas.size).u8(0)
        for ((indice, item, marcas) in piezas) {
            e.u16(indice).u32(item.toLong()).u8(5).u32(0x02).u32(0); repeat(4) { e.u32(0) }; e.u32(0).u16(0).u16(0).u8(0)
            sinRunas(e); e.u8(4).u8(0).u8(marcas)
        }
        return ServidorFalso.variable(Id.ZC_SPLIT_ITEMLIST_EQUIP2, e.bytes())
    }

    @Test fun `las listas del equipo dicen que pieza esta rota`() {
        val l = Leer.mochila(paquete(equip2(Triple(2, 1201, 3), Triple(3, 2401, 1))))
        assertTrue(l[0].danada); assertEquals(4, l[0].refino)
        assertFalse(l[1].danada)
        // EQUIP (67 bytes): el refino antes de las cartas y las marcas al final.
        val e = Escritor(1 + 67).u8(0)
        e.u16(5).u32(1201).u8(5).u32(0x02).u32(0).u8(6); repeat(4) { e.u32(0) }; e.u32(0).u16(0).u16(0).u8(0); sinRunas(e); e.u8(3)
        val o = Leer.mochila(paquete(ServidorFalso.variable(Id.ZC_SPLIT_ITEMLIST_EQUIP, e.bytes()))).single()
        assertTrue(o.danada); assertEquals(6, o.refino)
    }

    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    @After fun limpiar() { CoordinadorDeGrupo.entrada = null }
    private fun llega(vararg b: ByteArray) = sesion.alRecibir(red.ultima, b.fold(ByteArray(0)) { a, x -> a + x })
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().map { it.texto }
    private fun pedidosDePonerse() = red.enviados.map { it.second }.count { it.size >= 2 && Lector(it).u16() == TiendaPaquetes.CZ_REQ_WEAR_EQUIP }

    private fun cazando() {
        val aid = 2000217L; val gid = 150217L
        sesion.datosDelJuego = datos
        sesion.iniciar(Cuenta("cuenta", "secreta", ""), ConfigServidor(), 5_000_000L)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Rota", 10, 0, "izlude_in")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "izlude_in", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    @Test fun `la pieza rota no se pide ponerse y se avisa una vez`() {
        cazando()
        llega(equip2(Triple(2, 1201, 3), Triple(3, 1202, 1)))
        val nombre = datos.objeto(1201)?.nombre ?: "La pieza 1201"
        assertEquals(1, lineas().count { "está rota" in it && nombre in it && "Conserto" in it }, lineas().toString())
        val antes = pedidosDePonerse()
        sesion.ponerse(2, 0x02); sesion.ponerse(2, 0x02)
        assertEquals(antes, pedidosDePonerse(), "no pide ponerse la rota")
        assertEquals(1, lineas().count { "está rota" in it }, "el aviso sale una vez")
        // La sana sí.
        sesion.ponerse(3, 0x02)
        assertEquals(antes + 1, pedidosDePonerse())
        // Reparada: se la puede poner otra vez.
        llega(equip2(Triple(2, 1201, 1)))
        sesion.ponerse(2, 0x02)
        assertEquals(antes + 2, pedidosDePonerse())
    }
}
