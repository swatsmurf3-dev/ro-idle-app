package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EquipoTest {
    private val datos = DatosDelJuego.delRecurso()

    companion object {
    fun equip2(vararg o: Triple<Int, Int, Pair<Long, Int>>): ByteArray {
        val e = Escritor(1 + 68 * o.size).u8(0)
        o.forEach { (indice, item, pr) ->
            e.u16(indice).u32(item.toLong()).u8(5).u32(pr.first).u32(pr.first)
            repeat(4) { e.u32(0) }
            e.u32(0).u16(0).u16(0).u8(0).crudo(ByteArray(25)).u8(pr.second).u8(0).u8(1)
        }
        return ServidorFalso.variable(Id.ZC_SPLIT_ITEMLIST_EQUIP2, e.bytes())
    }

    fun normal(indice: Int, item: Int, cant: Int): ByteArray {
        val e = Escritor(1 + 34).u8(0).u16(indice).u32(item.toLong()).u8(3).u16(cant).u32(0)
        repeat(4) { e.u32(0) }
        e.u32(0).u8(1)
        return ServidorFalso.variable(Id.ZC_SPLIT_ITEMLIST_NORMAL, e.bytes())
    }
    }

    private fun paquete(b: ByteArray) = Fragmentador(TablaDeTamanos.delRecurso()).alimentar(b).single() as Fragmento.Paquete

    @Test
    fun `lee lo que lleva puesto y cuánto material tiene`() {
        val equipo = Leer.mochila(paquete(equip2(Triple(2, 1201, 0x02L to 5), Triple(3, 2301, 0x10L to 0), Triple(4, 1202, 0L to 0))))
        assertEquals(listOf(1201 to 5, 2301 to 0, 1202 to 0), equipo.map { it.itemId to it.refino })
        val m = Mochila(); m.poner(equipo); m.poner(Leer.mochila(paquete(normal(9, 985, 3))))
        assertEquals(listOf("Arma", "Armadura"), m.equipado().map { Ranura.nombre(it.puesto) })
        assertEquals(3, m.cantidad(985))
        m.recogido(9, 985, 2, 3, 0); assertEquals(5, m.cantidad(985))
        m.quedan(9, 1); assertEquals(1, m.cantidad(985))
        m.puesto(4, 0x02); assertEquals(listOf(1202, 2301), m.equipado().map { it.itemId }) // cambió de arma
        m.refinado(4, 3); assertEquals(3, m.objeto(4)!!.refino)
    }

    @Test
    fun `la mochila del carrito o del almacén no se mezcla`() {
        val b = normal(1, 985, 9).also { it[4] = 1 }
        assertTrue(Leer.mochila(paquete(b)).isEmpty())
    }

    @Test
    fun `el siguiente refino sale de la tabla del servidor`() {
        val tabla = assertNotNull(datos.refino)
        val cuchillo = assertNotNull(datos.objeto(1201)!!.equipo)
        assertEquals("Weapon", cuchillo.grupo); assertEquals(1, cuchillo.nivel)
        // v1.186 (tabla oficial de la wiki, contenido 246): todo refina al 100 % solo hasta +4; luego 48 %, 32 %, 32 %, 16 %, 16 % y 8 %.
        val p = assertNotNull(tabla.siguiente(cuchillo, 3))
        assertEquals(4, p.a); assertEquals(1010, p.material) // Fracon
        assertEquals(4, p.seguroHasta); assertTrue(p.esSeguro); assertEquals(100.0, p.chancePct)
        assertEquals(1, p.porIntento); assertEquals(0.0, p.bajaPct)
        val quinto = assertNotNull(tabla.siguiente(cuchillo, 4))
        assertTrue(!quinto.esSeguro); assertEquals(48.0, quinto.chancePct); assertEquals(35.0, quinto.bajaPct)
        val arriesgado = assertNotNull(tabla.siguiente(cuchillo, 8))
        assertTrue(!arriesgado.esSeguro && arriesgado.chancePct < 100 && arriesgado.bajaPct > 0)
        assertNull(tabla.siguiente(cuchillo, 10)) // tope
        val armadura = datos.objetos.first { it.equipo?.grupo == "Armor" && it.equipo!!.refinable }.equipo!!
        assertEquals(985, tabla.siguiente(armadura, 0)!!.material) // Elunium
        assertEquals(2, tabla.siguiente(armadura, 0)!!.porIntento)
        assertEquals(2000, tabla.siguiente(armadura, 0)!!.zeny)
        assertEquals(757, tabla.brutos[985])
    }

    @Test
    fun `conseguir el material solo propone mapas que no te maten`() {
        val cat = ArmadorDeCatalogo.armar(listOf(org.json.JSONObject("""{"taxaDeExpPorDiferenca":[],"mapas":[
            {"mapa":"facil","rotulo":"Fácil","regiao":"X","nivelQueAbre":1,"nivelMedio":10,"nivelMinimo":8,"nivelMaximo":12,"monstros":[{"mobId":1,"nome":"A","drops":[757]},{"mobId":2,"nome":"B","drops":[]}],"expMedia":[1,1]},
            {"mapa":"duro","rotulo":"Duro","regiao":"X","nivelQueAbre":1,"nivelMedio":60,"nivelMinimo":55,"nivelMaximo":65,"monstros":[{"mobId":3,"nome":"C","drops":[985]}],"expMedia":[1,1]}]}""")))
        val d = DatosDelJuego(
            datos.mapas,
            listOf(
                DatosDelJuego.Objeto(985, "Elunium", "Elunium", "Material", listOf(DatosDelJuego.DondeCae("duro", 5.0, 1.0, false))),
                DatosDelJuego.Objeto(757, "Mineral de Elunium", "x", "Material", listOf(DatosDelJuego.DondeCae("facil", 2.0, 1.0, false))),
            ),
            refino = datos.refino,
        )
        val r = ConseguirMaterial.buscar(985, 12, cat, d)
        assertEquals(listOf("facil"), r.opciones.map { it.sugerencia.mapa })
        assertTrue(r.opciones[0].bruto); assertEquals(757, r.opciones[0].objetoId)
        val (atacar, ignorar) = Recomendador.quienLoSuelta(cat, "facil", 757)
        assertEquals(listOf("A"), atacar.map { it.nombre }); assertEquals(listOf("B"), ignorar.map { it.nombre })
        assertNull(r.aviso)
        assertTrue(ConseguirMaterial.buscar(985, 1, cat, d.let { DatosDelJuego(it.mapas, it.objetos.take(1), refino = it.refino) }).opciones.isEmpty())
    }

    @Test
    fun `el zeny de un mapa sale de vender sus drops y dice cuáles dejan más`() {
        val l = datos.ventaPorMapa("prt_fild08")
        assertTrue(l.isNotEmpty())
        assertTrue(l.zipWithNext().all { (a, b) -> a.second >= b.second })
        assertTrue(l.all { it.first.ventaNpc > 0 })
    }
}
