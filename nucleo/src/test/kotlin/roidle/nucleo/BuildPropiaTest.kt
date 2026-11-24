package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BuildPropiaTest {
    private val datos = DatosDelJuego.delRecurso()

    @Test
    fun `pistolero desbloquea rafaga y desperado antes de maximizar pasivas`() {
        val b = datos.builds.first { it.id == "justiceiro-pistola" }
        val niveles = b.habilidades.associate { it.id to 0 }.toMutableMap()
        niveles[1] = 9
        assertEquals(509, SeguirBuild.siguienteHabilidad(b, niveles)?.id)
        niveles[509] = 1
        assertEquals(511, SeguirBuild.siguienteHabilidad(b, niveles)?.id)
        niveles[511] = 3
        assertEquals(515, SeguirBuild.siguienteHabilidad(b, niveles)?.id)
        niveles[515] = 5
        assertEquals(516, SeguirBuild.siguienteHabilidad(b, niveles)?.id)
        niveles[516] = 1
        assertEquals(515, SeguirBuild.siguienteHabilidad(b, niveles)?.id)
    }

    @Test
    fun `no confunde mil por ciento con uno por ciento`() {
        assertEquals(10.0, datos.habilidad(515, 10, "Rafaga")!!.multiplicador, 0.001)
        assertEquals(12.0, datos.habilidad(512, 10, "Rastrear")!!.multiplicador, 0.001)
        assertEquals(13.0, datos.habilidad(519, 10, "Ataque total")!!.multiplicador, 0.001)
    }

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
