package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BuildPropiaTest {
    private val datos = DatosDelJuego.delRecurso()

    @Test
    fun `ocho builds de pistolero con objetivos y equipo validos`() {
        val builds = datos.builds.filter { "Gunslinger" in it.camino }
        assertEquals(8, builds.size)
        assertEquals(8, builds.map { it.id }.toSet().size)
        for (b in builds) {
            kotlin.test.assertTrue(b.habilidades.filter { it.id != 1 }.sumOf { it.nivel } <= 69, b.id)
            for (f in b.fases) {
                val coste = f.objetivo.lista().sumOf { stat -> (1 until stat).sumOf { SeguirBuild.costo(it) } }
                kotlin.test.assertTrue(coste <= datos.puntosPorNivel.take(f.hasta + 1).sum(), "${b.id} nv ${f.hasta}")
            }
            b.equipo.flatMap { it.objetos }.forEach { id -> kotlin.test.assertNotNull(datos.objeto(id), "${b.id} equipo $id") }
            val habilidades = b.habilidades.associateBy { it.id }
            // Las calculadas traen sus etapas (las de BuildsPistolero eran de las listas anteriores).
            (if (b.calculada) b.etapas else BuildsPistolero.etapas(b.id)).forEach { (id, nv) ->
                kotlin.test.assertTrue(nv <= (habilidades[id]?.nivel ?: 0), "${b.id} habilidad $id")
            }
        }
    }

    @Test
    fun `las habilidades de fuego requieren el arma adecuada`() {
        val yo = Luchador.armar(55, Atributos(1, 45, 25, 20, 65, 1), 1200, emptyMap(), emptyList(), datos)
        fun compatible(id: Int, arma: String) = EstrategiaDeHabilidades.compatible(yo.copy(armaTipo = arma), datos.habilidad(id, 1, "")!!)
        kotlin.test.assertTrue(compatible(515, "Revolver"))
        kotlin.test.assertFalse(compatible(515, "Rifle"))
        kotlin.test.assertTrue(compatible(512, "Rifle"))
        kotlin.test.assertFalse(compatible(512, "Shotgun"))
        kotlin.test.assertTrue(compatible(519, "Shotgun"))
        kotlin.test.assertFalse(compatible(519, "Grenade"))
        kotlin.test.assertTrue(compatible(520, "Grenade"))
        kotlin.test.assertTrue(compatible(521, "Grenade"))
        kotlin.test.assertFalse(compatible(521, "Gatling"))
        assertEquals(0.5, Maestrias.aplicar(yo.copy(armaTipo = "Revolver"), mapOf(511 to 10), emptySet()).dobleGolpe, 0.001)
        // v1.385: también con ametralladora (nota 1.1.10: «ela também funciona com metralhadora»); con las demás, no.
        assertEquals(0.5, Maestrias.aplicar(yo.copy(armaTipo = "Gatling"), mapOf(511 to 10), emptySet()).dobleGolpe, 0.001)
        assertEquals(0.0, Maestrias.aplicar(yo.copy(armaTipo = "Rifle"), mapOf(511 to 10), emptySet()).dobleGolpe, 0.001)
    }

    @Test
    fun `pistolero desbloquea rafaga y desperado antes de maximizar pasivas`() {
        val b = BuildsDePrueba.delPistolero("justiceiro-pistola")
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
        // Caballero con algo de INT (el SP de Impacto de Tyr) → Tyr; de AGI → AGI y golpe normal; de mucha INT → Lanza y Perforar.
        assertEquals("cavaleiro-tyr", SeguirBuild.mejorPara(datos.builds, "Knight", 49, Atributos(55, 12, 20, 18, 33, 1))?.id)
        assertEquals("cavaleiro-agi", SeguirBuild.mejorPara(datos.builds, "Knight", 49, Atributos(45, 42, 10, 1, 26, 1))?.id)
        assertEquals("cavaleiro-lanca", SeguirBuild.mejorPara(datos.builds, "Knight", 49, Atributos(45, 1, 20, 38, 33, 1))?.id)
        // Herrero de AGI/STR → el de zeny.
        assertEquals("ferreiro-zeny", SeguirBuild.mejorPara(datos.builds, "Blacksmith", 45, Atributos(53, 30, 15, 1, 25, 1))?.id)
        assertNull(SeguirBuild.mejorPara(datos.builds, "ClaseQueNoExiste", 10, Atributos(1, 1, 1, 1, 1, 1)))
    }
}
