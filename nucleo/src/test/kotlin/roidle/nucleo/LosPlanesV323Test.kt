package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.323, la revisión de errores de los planes y los bonos: morir en el nivel 50 ya no cuenta como subir de nivel (sumaba EXP que nunca se
 * ganó), y las runas van con los nombres del juego en español (la rareza «Poco común», la regeneración de SP, el lanzamiento) sin que el
 * SP máx. fijo y el SP máx. % se lean igual.
 */
class LosPlanesV323Test {
    private val d = DatosDelJuego.delRecurso()

    @Test
    fun `morir en el nivel 50 no suma EXP`() {
        for (trans in listOf(false, true)) {
            val c = d.curvaDe(trans)
            // En el 50 la curva más que se duplica: el 1 % de lo que pide el 50 pasa del 2 % de lo que pedía el 49.
            assertTrue(c[50] / 100 > c[49] / 50, "trans=$trans: ${c[49]} → ${c[50]}")
            // Murió en el 50: el juego quita el 1 % de lo que pide el nivel de ahora. Antes contaba como subir de nivel y sumaba
            // 112.949 de EXP (417.912 trascendido).
            val antes = c[50] / 2
            assertEquals(0.0, ExpGanada.entre(antes, antes - c[50] / 100, 50, c), "trans=$trans")
            assertEquals(0.0, ExpGanada.entre(150_000, 150_000 - c[50] / 100, 50, c), "trans=$trans")
            // Subir del 49 al 50 sigue siendo lo que faltaba del 49 más lo de ahora.
            assertEquals(600.0, ExpGanada.entre(c[49] - 100, 500, 50, c), "trans=$trans")
            // Y en otros niveles, igual que antes: la muerte no suma y la subida sí.
            for (n in listOf(30, 49, 51, 70, 98)) {
                val a = c[n] / 2
                assertEquals(0.0, ExpGanada.entre(a, a - c[n] / 100, n, c), "trans=$trans, nivel $n")
                assertEquals(1_000.0, ExpGanada.entre(c[n - 1] - 400, 600, n, c), "trans=$trans, nivel $n")
            }
        }
    }

    @Test
    fun `las runas con los nombres del juego en español`() {
        // El catálogo del juego: Comum, Incomum, Rara, Lendária → Común, Poco común, Rara, Legendaria. Antes, «Incomún».
        assertEquals(listOf("Común", "Poco común", "Rara", "Legendaria"), (0..3).map { Runas.rareza(it) })
        // «Regeneração de SP +%d%%» → «Regeneración de SP», «Conjuração -%d%%» → «Lanzamiento», «After cast delay -%d%%» → «Retraso tras el
        // lanzamiento». Antes, «recuperación de SP», «conjuración» y «espera tras lanzar».
        assertEquals("regeneración de SP +50 %", Runas.texto(Runa(12, 50, 3)))
        assertEquals("lanzamiento −9 %", Runas.texto(Runa(170, 9, 3)))
        assertEquals("retraso tras el lanzamiento −5 %", Runas.texto(Runa(171, 5, 1)))
        val viejos = listOf("recuperación", "conjuración", "espera tras lanzar")
        for (r in PesosDeRunas.PRUEBA) assertTrue(viejos.none { it in Runas.texto(r) }, Runas.texto(r))
        // En la pantalla de las runas, la rareza como en el juego.
        val reg = RegistroDeRunas()
        reg.anotar(RegistroDeRunas.pieza(2316, listOf(Runa(12, 50, 1)), d, "KnightSkuner", "Knight", "lhz_dun02", 1_000L)!!)
        val rareza = reg.resumen().lineas().first { it.startsWith("Rareza: ") }
        assertTrue("Poco común 100 %" in rareza, rareza)
    }

    @Test
    fun `el SP máx fijo y el SP máx en porcentaje no se leen igual`() {
        // Los dos salen en las runas (el motor del juego: maxSp y maxSp%). Antes, los dos «SP máx.».
        assertEquals("SP máx.", RegistroDeRunas.nombre(2))
        assertEquals("SP máx. %", RegistroDeRunas.nombre(10))
        // Las 13 que tira el motor, cada una con su nombre.
        val nombres = PesosDeRunas.PRUEBA.map { RegistroDeRunas.nombre(it.id) }
        assertEquals(nombres.size, nombres.toSet().size, nombres.toString())
        // En la pantalla de las runas, las Legendarias de cada una por separado.
        val reg = RegistroDeRunas()
        reg.anotar(RegistroDeRunas.pieza(2316, listOf(Runa(2, 80, 3), Runa(10, 11, 3)), d, "KnightSkuner", "Knight", "lhz_dun02", 1_000L)!!)
        val legendarias = reg.resumen().lineas().first { it.startsWith("Legendarias vistas: ") }
        assertTrue("SP máx. 80" in legendarias && "SP máx. % 11" in legendarias, legendarias)
    }
}
