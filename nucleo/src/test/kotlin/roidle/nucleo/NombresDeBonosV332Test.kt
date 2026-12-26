package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals

/**
 * v1.332 (la revisión de errores, el registro y la pantalla): cada bono de los objetos del juego tiene su nombre en español
 * ([EquipoDeBuild.nombreDeBono], el que usan el equipo, las builds y los cambios de pieza). El daño crítico de la Carta Atacante y el daño a
 * distancia de la Carta Esqueleto Arquero salían como la clave de los datos («danoCritico% +10», «distancia% +5»).
 */
class NombresDeBonosV332Test {
    private val d = DatosDelJuego.delRecurso()

    @Test fun `todos los bonos de los objetos tienen su nombre en español`() {
        val claves = d.objetos.flatMap { it.bonus.keys }.toSortedSet()
        assertEquals(emptyList(), claves.filter { EquipoDeBuild.nombreDeBono(it) == it })
        assertEquals("daño crítico %", EquipoDeBuild.nombreDeBono("danoCritico%"))
        assertEquals("daño físico a distancia %", EquipoDeBuild.nombreDeBono("distancia%"))
    }
}
