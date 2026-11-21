package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MisionesTest {
    // Forma probable (campos que usa el cliente del juego); se ajusta cuando llegue la real.
    private val lista = """{"v":1,"fioNovo":1,"missoes":[
      {"id":"mission-primeiros-passos","nome":"Primeiros Passos","estado":"aceita","origem":"nucleo","dificuldade":"F",
       "objetivos":[{"tipo":"abate","monstro":"Poring","mapa":"prt_fild08","atual":12,"total":25},{"tipo":"abate","monstro":"Lunático","atual":25,"total":25}],
       "recompensas":[{"nome":"Poção Vermelha","quantidade":10}],"expBase":600},
      {"id":"mission-chapeu","titulo":"Chapéu de Palha","estado":"disponivel","objetivos":[{"item":"Palha","atual":"3","meta":"10"}]},
      {"id":"x","nome":"Velha","estado":"concluida","objetivos":[]}
    ],"execucao":{"maximo":3,"aceitas":["mission-primeiros-passos"]}}"""

    @Test
    fun `lee nombre, estado, objetivos con progreso y recompensas`() {
        val m = assertNotNull(LectorDeMisiones.leer(lista))
        assertEquals(3, m.size)
        with(m[0]) {
            assertEquals("Primeiros Passos", nombre)
            assertEquals("En curso", grupo)
            assertEquals("12/25", objetivos[0].progreso())
            assertEquals("Poring en prt_fild08", objetivos[0].texto)
            assertTrue(objetivos[1].completo)
            assertEquals(listOf("10× Poção Vermelha", "600 EXP base"), recompensas)
        }
        assertEquals("Chapéu de Palha", m[1].nombre)
        assertEquals("3/10", m[1].objetivos[0].progreso())
        assertEquals("Disponibles", m[1].grupo)
        assertEquals("Terminadas", m[2].grupo)
    }

    @Test
    fun `un aviso parcial no reemplaza la lista`() {
        assertNull(LectorDeMisiones.leer("""{"v":1,"progresso":{"mission-x":{"atual":3}}}"""))
        assertNull(LectorDeMisiones.leer("no es json"))
    }

    @Test
    fun `pedir misiones mide 2 bytes`() {
        val b = Armar.czPedirMisiones()
        assertEquals(2, b.size)
        assertEquals(4076, Lector(b).u16())
    }
}
