package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BuildPropiaTest {
    private val datos = DatosDelJuego.delRecurso()

    @Test
    fun `elige la build de su clase más parecida a sus atributos`() {
        // Caballero de STR/VIT/DEX (como Spacing) → Impacto de Tyr; de AGI → AGI auto-ataque.
        assertEquals("cavaleiro-tyr", SeguirBuild.mejorPara(datos.builds, "Knight", 49, Atributos(52, 10, 30, 1, 30, 1))?.id)
        assertEquals("cavaleiro-agi", SeguirBuild.mejorPara(datos.builds, "Knight", 49, Atributos(45, 42, 10, 1, 26, 1))?.id)
        // Herrero de AGI/STR → el de zeny.
        assertEquals("ferreiro-zeny", SeguirBuild.mejorPara(datos.builds, "Blacksmith", 45, Atributos(53, 30, 15, 1, 25, 1))?.id)
        assertNull(SeguirBuild.mejorPara(datos.builds, "ClaseQueNoExiste", 10, Atributos(1, 1, 1, 1, 1, 1)))
    }
}
