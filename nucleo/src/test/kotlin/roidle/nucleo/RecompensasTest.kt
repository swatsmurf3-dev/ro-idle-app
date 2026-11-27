package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Los cursos del Eden que hace sola y el arma de recompensa que elige para la build (v1.160). */
class RecompensasTest {
    private val datos = DatosDelJuego.delRecurso()
    private fun build(id: String) = datos.builds.first { it.id == id }

    /** Las armas de un curso del Eden, con ids que el catálogo no trae (como las del servidor). */
    private val eden = listOf(900001 to "Arco Valhalla Iniciante", 900002 to "Guitarra I do Grupo Éden", 900003 to "Dicionário I do Grupo Éden",
        900004 to "Maça Valhalla Iniciante", 900005 to "Revólver Valhalla Iniciante", 900006 to "Sabre Valhalla Iniciante", 900007 to "Cajado Valhalla Iniciante")

    @Test fun `reconoce el tipo de arma por su nombre`() {
        assertEquals("Musical", ArmaDeRecompensa.tipoPorNombre("Guitarra I do Grupo Éden"))
        assertEquals("Book", ArmaDeRecompensa.tipoPorNombre("Dicionário I do Grupo Éden"))
        assertEquals("Revolver", ArmaDeRecompensa.tipoPorNombre("Revólver Valhalla Iniciante"))
        assertEquals("Grenade", ArmaDeRecompensa.tipoPorNombre("Lança-granadas II do Grupo Éden"))
        assertEquals("1hSpear", ArmaDeRecompensa.tipoPorNombre("Lança I do Grupo Éden"))
        assertEquals("2hSword", ArmaDeRecompensa.tipoPorNombre("Espada de Duas Mãos do Grupo Éden"))
        assertEquals("Mace", ArmaDeRecompensa.tipoPorNombre("Maza I del Grupo Edén"))
        assertNull(ArmaDeRecompensa.tipoPorNombre("Uniforme do Grupo Éden"))
        // Si el catálogo lo trae, manda el catálogo.
        assertEquals("Musical", ArmaDeRecompensa.tipo(1931, "x", datos))
    }

    @Test fun `elige el arma del tipo de su build en la fase que le toca`() {
        // Bardo al 55: instrumento; Arquero al 30 (su build todavía usa arco): arco.
        assertEquals(900002, ArmaDeRecompensa.elegir(eden, build("bardo-suporte"), 55, datos))
        assertEquals(900001, ArmaDeRecompensa.elegir(eden, build("bardo-suporte"), 30, datos))
        // Sacerdote de apoyo al 65: libro (antes del 65, bastón).
        assertEquals(900003, ArmaDeRecompensa.elegir(eden, build("sacerdote-suporte"), 65, datos))
        assertEquals(900007, ArmaDeRecompensa.elegir(eden, build("sacerdote-suporte"), 50, datos))
        // Caballero de dos manos al 60: no hay espada de dos manos, la de la misma familia (sabre).
        assertEquals(900006, ArmaDeRecompensa.elegir(eden, build("cavaleiro-tyr"), 60, datos))
        // Una sola arma: esa. Ninguna del tipo (ni de la familia) de la build: la elige el jugador.
        assertEquals(900004, ArmaDeRecompensa.elegir(listOf(900004 to "Maça Valhalla Iniciante"), build("bardo-suporte"), 55, datos))
        assertNull(ArmaDeRecompensa.elegir(listOf(900004 to "Maça Valhalla Iniciante", 900006 to "Sabre Valhalla Iniciante"), build("bardo-suporte"), 55, datos))
        assertNull(ArmaDeRecompensa.elegir(eden, null, 55, datos))
    }

    private fun curso(id: String, estado: String, aceptada: Boolean = false, lista: Boolean = false, sugerido: Boolean = false, mapa: String? = "pay_fild04") =
        Mision(id, "Curso $id", "", "eden", estado, aceptada, lista, true, false, 0, "", null,
            listOf(Objetivo("o-$id", "Caçar 20", 0, 20, mapa, null, null, mob = if (mapa != null) 1002 else null)), emptyList(), sugerido = sugerido)

    @Test fun `hace los cursos listos, los en curso y el sugerido si no hay otro`() {
        val l1 = ListaDeMisiones(listOf(curso("a", "disponivel"), curso("b", "disponivel", sugerido = true), curso("c", "disponivel", sugerido = true)), null, 0)
        assertEquals(listOf("b"), PlanDeEden.cola(l1))
        // Con uno en curso no acepta otro; el listo va primero.
        val l2 = ListaDeMisiones(listOf(curso("b", "em-andamento", aceptada = true), curso("d", "em-andamento", aceptada = true, lista = true), curso("c", "disponivel", sugerido = true)), null, 0)
        assertEquals(listOf("d", "b"), PlanDeEden.cola(l2))
        // Sin vaga, no acepta; uno que no se puede cazar (sin mapa ni monstruo ni objeto), no.
        assertEquals(emptyList(), PlanDeEden.cola(ListaDeMisiones(listOf(curso("b", "disponivel", sugerido = true)), 3, 3)))
        assertEquals(emptyList(), PlanDeEden.cola(ListaDeMisiones(listOf(curso("e", "disponivel", sugerido = true, mapa = null)), null, 0)))
        // Lo que no es del Eden no entra.
        assertEquals(emptyList(), PlanDeEden.cola(ListaDeMisiones(listOf(curso("b", "disponivel", sugerido = true).copy(tipo = "tablero")), null, 0)))
    }
}
