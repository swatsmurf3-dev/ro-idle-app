package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.296: elegir la build de uno y ver las mejores de los demás para esa combinación (Angel: «si selecciono la build de uno, en el otro
 * personaje me aparezcan las mejores para hacer su combinación»). [BuildsQueVanJuntas.conLasDemas] ordena las builds de uno por cómo van con
 * las que siguen los demás; [BuildsQueVanJuntas.sugerir] deja fijas las que elegiste tú.
 */
class BuildsQueVanJuntasV296Test {
    private val d = DatosDelJuego.delRecurso()
    private fun b(id: String) = assertNotNull(d.builds.firstOrNull { it.id == id }, id)
    private fun de(clase: String) = SeguirBuild.buildsPara(d.builds, clase)
    private fun sabe(x: Build, duo: Int) = x.habilidades.any { it.id == duo && it.nivel > 0 }

    @Test fun `las tiers usan los cortes de la guia`() {
        val mejor = BuildsQueVanJuntas.General(100.0, 0.5, 0)
        fun t(h: Double, sin: Int = 0) = BuildsQueVanJuntas.tier(BuildsQueVanJuntas.General(h, 0.5, sin), mejor)
        assertEquals("SSS", t(100.0)); assertEquals("SSS", t(111.0))
        assertEquals("SS", t(112.0)); assertEquals("S", t(150.0)); assertEquals("A", t(200.0)); assertEquals("B", t(300.0))
        assertEquals("C", t(600.0)); assertEquals("D", t(800.0)); assertEquals("F", t(100.0, sin = 1))
        assertEquals(50, BuildsQueVanJuntas.puntos(BuildsQueVanJuntas.General(200.0, 0.5, 0), mejor))
    }

    @Test fun `con la Bailarina de Percepcion Mental, un mago y un Sacerdote, el Bardo mejor es el del duo`() {
        val grupo = listOf(
            BuildsQueVanJuntas.Miembro("Bardo", de("Bard"), null),
            BuildsQueVanJuntas.Miembro("Bailarina", emptyList(), b("odalisca-njord")),
            BuildsQueVanJuntas.Miembro("Mago", emptyList(), b("superaprendiz-mago")),
            BuildsQueVanJuntas.Miembro("Sacerdote", emptyList(), b("sacerdote-batalha")))
        val l = assertNotNull(BuildsQueVanJuntas.conLasDemas(grupo, 0, d))
        assertEquals(de("Bard").size, l.size)
        assertTrue(sabe(l.first().build, Actuaciones.NJORD), l.map { it.build.id }.toString())
        // En orden: cada una deja al grupo igual o peor que la anterior.
        l.zipWithNext().forEach { (a, z) -> assertTrue(a.general <= z.general, "${a.build.id} ${a.general} > ${z.build.id} ${z.general}") }
        assertEquals("SSS", BuildsQueVanJuntas.tier(l.first().general, l.first().general))
        // Cambiando la Bailarina a una sin el dúo, el Bardo del dúo ya no es el mejor.
        val sinDuo = assertNotNull(BuildsQueVanJuntas.conLasDemas(grupo.toMutableList().also { it[1] = it[1].copy(actual = b("odalisca-battle")) }, 0, d))
        assertTrue(!sabe(sinDuo.first().build, Actuaciones.NJORD), sinDuo.map { it.build.id }.toString())
        assertTrue(l.first().general.horas < sinDuo.first().general.horas * 0.8, "con el dúo ${l.first().general}, sin ${sinDuo.first().general}")
    }

    @Test fun `un Acolito con un Bardo que pega va de Monje y el Sacerdote de apoyo queda abajo`() {
        val grupo = listOf(BuildsQueVanJuntas.Miembro("Arkan", de("Acolyte"), null), BuildsQueVanJuntas.Miembro("Bruma", emptyList(), b("bardo-aspd")))
        val l = assertNotNull(BuildsQueVanJuntas.conLasDemas(grupo, 0, d))
        assertEquals("monge-combo", l.first().build.id)
        val apoyo = l.first { it.build.id == "sacerdote-suporte" }
        assertEquals("D", BuildsQueVanJuntas.tier(apoyo.general, l.first().general))
    }

    @Test fun `sin nadie mas con build no hay con que combinar`() {
        val grupo = listOf(BuildsQueVanJuntas.Miembro("Arkan", de("Monk"), null), BuildsQueVanJuntas.Miembro("Bruma", de("Bard"), null))
        assertNull(BuildsQueVanJuntas.conLasDemas(grupo, 0, d))
        assertNull(BuildsQueVanJuntas.conLasDemas(listOf(BuildsQueVanJuntas.Miembro("Arkan", emptyList(), null), grupo[1].copy(actual = b("bardo-aspd"))), 0, d))
    }

    @Test fun `la que elegiste queda fija y se dice lo que daria cambiarla`() {
        // Un Sacerdote de apoyo elegido a mano con un Bardo libre.
        val grupo = listOf(BuildsQueVanJuntas.Miembro("Lumen", de("Priest"), b("sacerdote-suporte"), fija = true),
            BuildsQueVanJuntas.Miembro("Bruma", de("Bard"), null))
        val s = assertNotNull(BuildsQueVanJuntas.sugerir(grupo, d))
        assertEquals("sacerdote-suporte", s.builds[0]?.id)
        assertTrue("Bard" in s.builds[1]!!.camino)
        val libre = assertNotNull(s.sinFijar)
        assertNotEquals("sacerdote-suporte", libre.builds[0]?.id)
        assertTrue(libre.general < s.general, "libre ${libre.general}, con la fija ${s.general}")
        assertNull(libre.sinFijar)
        // El Bardo sugerido es el que mejor va con ese Sacerdote: el primero de su lista con las demás.
        val l = assertNotNull(BuildsQueVanJuntas.conLasDemas(listOf(grupo[1], grupo[0]), 0, d))
        assertEquals(l.first().general, s.general)
        // Sin fijas, como en la v1.295.
        assertNull(assertNotNull(BuildsQueVanJuntas.sugerir(grupo.map { it.copy(fija = false) }, d)).sinFijar)
    }
}
