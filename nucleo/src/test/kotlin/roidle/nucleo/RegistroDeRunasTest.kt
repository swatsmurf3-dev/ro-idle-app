package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** v1.223: las runas de cada pieza que cae, para medir con qué probabilidad sale cada rareza y cada efecto. */
class RegistroDeRunasTest {
    private val d = DatosDelJuego.delRecurso()

    @Test
    fun `anota solo el equipo, lo guarda y lo resume`() {
        val r = RegistroDeRunas()
        assertNull(RegistroDeRunas.pieza(705, emptyList(), d, "KnightSkuner", "Knight", "lhz_dun02", 0L)) // un Trébol no es equipo
        val tunica = RegistroDeRunas.pieza(2316, listOf(Runa(12, 50, 3), Runa(1, 20, 0)), d, "KnightSkuner", "Knight", "lhz_dun02", 1_000L)
        assertNotNull(tunica)
        assertTrue(!tunica.arma)
        r.anotar(tunica)
        r.anotar(RegistroDeRunas.pieza(1463, listOf(Runa(17, 2, 0)), d, "Redingo", "Crusader", "lhz_dun02", 3_601_000L)!!)
        r.anotar(RegistroDeRunas.pieza(2405, listOf(Runa(12, 8, 0), Runa(12, 55, 3), Runa(20, 1, 0)), d, "Stravline", "Gunslinger", "gl_church", 7_201_000L)!!)
        val res = r.resumen()
        assertEquals(3, res.piezas)
        assertEquals(6, res.runas)
        assertEquals(mapOf(2 to 1, 1 to 1, 3 to 1), res.porCantidad)
        assertEquals(listOf(4, 0, 0, 2), res.porRareza)
        assertEquals(mapOf(17 to 1), res.porEfectoArma)
        assertEquals(3, res.porEfectoResto[12]) // la Lendária de la Túnica y, en las botas, una Común y una Lendária
        assertEquals(50..55, res.rangos[12 to 3])
        assertEquals(2.0, res.horas, 1e-9)
        val lineas = res.lineas()
        println(lineas.joinToString("\n"))
        assertTrue(lineas.any { it.startsWith("Rareza: Común 67 %") }, lineas.toString())
        assertTrue(lineas.any { "regeneración de SP % 50–55" in it }, lineas.toString())

        // Se guarda y se vuelve a cargar igual.
        val otra = RegistroDeRunas().apply { cargar(r.aTexto()) }
        assertEquals(r.todas(), otra.todas())
        // Con tope, se van las más viejas.
        val chico = RegistroDeRunas(tope = 2).apply { cargar(r.aTexto()) }
        assertEquals(listOf(1463, 2405), chico.todas().map { it.itemId })
    }

    @Test
    fun `sin piezas lo dice y el nombre de cada efecto va sin numero`() {
        assertEquals(listOf("Todavía no cayó ninguna pieza de equipo desde que la app las anota."), RegistroDeRunas().resumen().lineas())
        assertEquals("regeneración de SP %", RegistroDeRunas.nombre(12))
        assertEquals("costo de SP %", RegistroDeRunas.nombre(172))
        assertEquals("HP máx.", RegistroDeRunas.nombre(1))
        assertEquals("menos daño de jefes %", RegistroDeRunas.nombre(150))
        assertEquals("efecto 999:", RegistroDeRunas.nombre(999)) // uno que la app no conoce: el número del efecto se queda
    }
}
