package roidle.nucleo

import org.junit.Test
import kotlin.test.*

/**
 * v1.218: desde el 07-dic (juego 1.1.7) el servidor llama a los NPC de servicio por lo que hacen: el refinador de Prontera es «Refino»
 * (antes «Hollgrehenn») y el purificador «Purificar Minério» (antes «Dietrich»). La app buscaba los nombres viejos, no los veía y a los
 * 45 s volvía a cazar sin refinar.
 */
class NpcDeServicioTest {
    private fun npc(nombre: String, x: Int = 0, y: Int = 0, gid: Long = 1L, tipo: Int = 6) = Entidad(gid, tipo, nombre, x, y)

    @Test fun aceptaElNombreDeAhoraYElDeAntesSinMirarMayusculasNiTildes() {
        assertTrue(NpcDeServicio.es(npc("Refino"), NpcDeServicio.REFINO))
        assertTrue(NpcDeServicio.es(npc("Hollgrehenn"), NpcDeServicio.REFINO))
        assertTrue(NpcDeServicio.es(npc("refino "), NpcDeServicio.REFINO))
        assertTrue(NpcDeServicio.es(npc("Purificar Minério"), NpcDeServicio.PURIFICAR))
        assertTrue(NpcDeServicio.es(npc("PURIFICAR MINERIO"), NpcDeServicio.PURIFICAR))
        assertTrue(NpcDeServicio.es(npc("Dietrich"), NpcDeServicio.PURIFICAR))
        // Otro servicio, un jugador que se llama igual o el refinador buscado como purificador: no.
        assertFalse(NpcDeServicio.es(npc("Adicionar Slot"), NpcDeServicio.REFINO))
        assertFalse(NpcDeServicio.es(npc("Refino", tipo = 1), NpcDeServicio.REFINO))
        assertFalse(NpcDeServicio.es(npc("Refino"), NpcDeServicio.PURIFICAR))
    }

    @Test fun conDosIgualesElMasCercanoADondeSueleEstar() {
        val lejos = npc("Refino", 120, 150, gid = 1L)
        val cerca = npc("Refino", 162, 190, gid = 2L)
        val otro = npc("Purificar Minério", 163, 193, gid = 3L)
        assertEquals(2L, NpcDeServicio.buscar(listOf(lejos, otro, cerca), NpcDeServicio.REFINO, 163, 193)?.gid)
        assertEquals(3L, NpcDeServicio.buscar(listOf(lejos, otro, cerca), NpcDeServicio.PURIFICAR, 163, 193)?.gid)
        assertNull(NpcDeServicio.buscar(listOf(otro), NpcDeServicio.REFINO, 163, 193))
    }

    private class Manos(val npcs: List<Entidad>, override val posicion: Pair<Int, Int>) : ManosDelMandado {
        override var ahora = 1000L
        override var mapaActual = "pay_fild04"
        override val zeny = 10000L
        val bolsa = Mochila()
        val enviados = ArrayList<ByteArray>()
        val lineas = ArrayList<String>()
        var regreso: String? = null
        override fun entidades() = npcs
        override fun mochila() = bolsa
        override fun enviar(b: ByteArray) { enviados += b }
        override fun viajar(mapa: String) { mapaActual = mapa }
        override fun apagarBot() {}
        override fun volverACazar(mapa: String, config: org.json.JSONObject?) { regreso = mapa }
        override fun linea(t: String) { lineas += t }
        fun ids() = enviados.map { Lector(it).u16() }
        /** El gid al que se le habló (CZ_CONTACTNPC: u16 id, u32 gid, u8). */
        fun hablados() = enviados.filter { Lector(it).u16() == TiendaPaquetes.CZ_CONTACTNPC }.map { val l = Lector(it); l.u16(); l.u32() }
    }

    @Test fun elRefinoLlegaAlNpcRefinoYAbreLaForja() {
        val datos = DatosDelJuego.delRecurso()
        val armadura = datos.objetos.first { it.equipo?.grupo == "Armor" && it.equipo.refinable && it.equipo.donde == 16 }
        val pieza = EnMochila(7, armadura.id, 4, 1, 16, 0)
        val m = Manos(listOf(npc("Refino", 164, 193, gid = 77L)), 163 to 192)
        m.bolsa.poner(listOf(pieza, EnMochila(8, 985, 3, 2, 0, 0)))
        val p = PlanDeRefino.evaluar(m.bolsa.todo(), datos, 10000, 5000, false).single()
        val r = MandadoDeRefino(p, pieza, 5000, "pay_fild04")
        r.tic(m, true); r.tic(m, false); r.tic(m, false); r.tic(m, false)
        assertEquals(MandadoDeRefino.Fase.ABRIR, r.fase)
        assertEquals(listOf(77L), m.hablados())
        // La forja abre: sigue como siempre (se quita la pieza para refinarla).
        r.abierta(m); r.tic(m, false)
        assertEquals(1, m.ids().count { it == 171 })
    }

    @Test fun sinVerloVuelveACazarSinGastarYDiceAQuienBuscaba() {
        val datos = DatosDelJuego.delRecurso()
        val armadura = datos.objetos.first { it.equipo?.grupo == "Armor" && it.equipo.refinable && it.equipo.donde == 16 }
        val pieza = EnMochila(7, armadura.id, 4, 1, 16, 0)
        // Solo otro NPC a la vista (como antes del arreglo, cuando «Refino» no contaba).
        val m = Manos(listOf(npc("Adicionar Slot", 164, 193)), 163 to 192)
        m.bolsa.poner(listOf(pieza, EnMochila(8, 985, 3, 2, 0, 0)))
        val p = PlanDeRefino.evaluar(m.bolsa.todo(), datos, 10000, 5000, false).single()
        val r = MandadoDeRefino(p, pieza, 5000, "pay_fild04")
        r.tic(m, true); r.tic(m, false); r.tic(m, false); r.tic(m, false)
        assertEquals(MandadoDeRefino.Fase.NPC, r.fase)
        m.ahora += 46_000; r.tic(m, false)
        assertTrue(r.terminado); assertEquals("pay_fild04", m.regreso)
        assertTrue(m.lineas.any { "NPC Refinado" in it }, m.lineas.toString())
        assertTrue(2723 !in m.ids())
    }

    @Test fun laPurificacionLlegaAlNpcPurificarMinerio() {
        val m = Manos(listOf(npc("Refino", 160, 193, gid = 77L), npc("Purificar Minério", 164, 193, gid = 88L)), 163 to 192)
        m.bolsa.poner(listOf(EnMochila(5, 756, 3, 10, 0, 0)))
        val p = MandadoDePurificacion("pay_fild04")
        p.tic(m, true); p.tic(m, false); p.tic(m, false); p.tic(m, false)
        assertEquals(MandadoDePurificacion.Fase.MENU, p.fase)
        assertEquals(listOf(88L), m.hablados())
    }
}
