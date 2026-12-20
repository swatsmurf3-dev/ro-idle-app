package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.295: las builds que van juntas en todo ([BuildsQueVanJuntas]). Angel, 20-dic: «no quiero un dúo para una mazmorra, es en general en
 * todo, que se complementen para todo». Un grupo se mide en todos los mapas de su nivel, no en el mejor de cada uno.
 */
class BuildsQueVanJuntasV295Test {
    private val d = DatosDelJuego.delRecurso()
    private fun b(id: String) = assertNotNull(d.builds.firstOrNull { it.id == id }, id)
    private fun de(clase: String) = SeguirBuild.buildsPara(d.builds, clase)

    @Test fun `los mapas de cada nivel son varios, abiertos y de monstruos de su nivel`() {
        for (nivel in BuildsQueVanJuntas.NIVELES) {
            val mapas = BuildsQueVanJuntas.mapasDelNivel(nivel, d)
            assertTrue(mapas.size >= 5, "nivel $nivel: ${mapas.size} mapas")
            for (m in mapas) {
                val info = assertNotNull(d.mapas[m], m)
                assertTrue((info.abre ?: 1) <= nivel, "$m abre al ${info.abre}, el nivel es $nivel")
                val medio = info.spawn.mapNotNull { d.monstruos[it.first]?.takeIf { x -> !x.jefe }?.nivel }.average()
                assertTrue(medio >= nivel - BuildsQueVanJuntas.ABAJO && medio <= nivel + BuildsQueVanJuntas.ARRIBA, "$m: monstruos de nivel $medio")
            }
        }
    }

    @Test fun `un Bardo que pega le sube el ritmo al Monje, mas que un Sacerdote que solo cura`() {
        val solo = assertNotNull(BuildsQueVanJuntas.general(listOf(b("monge-combo")), d))
        val conBardo = assertNotNull(BuildsQueVanJuntas.general(listOf(b("monge-combo"), b("bardo-aspd")), d))
        val conApoyo = assertNotNull(BuildsQueVanJuntas.general(listOf(b("monge-combo"), b("sacerdote-suporte")), d))
        assertTrue(conBardo < solo, "Monje solo $solo, con el Bardo $conBardo")
        assertTrue(conBardo < conApoyo, "con el Bardo $conBardo, con el Sacerdote de apoyo $conApoyo")
        assertTrue(conBardo.horas < solo.horas * 0.75, "con el Bardo ${conBardo.horas} h, solo ${solo.horas} h")
        assertNull(BuildsQueVanJuntas.general(emptyList(), d))
    }

    @Test fun `el Bardo y la Bailarina se eligen juntos para la Percepcion Mental`() {
        val grupo = listOf("Bard", "Dancer", "Priest", "Supernovice", "Crusader").map { BuildsQueVanJuntas.Miembro(it, de(it), null) }
        val s = assertNotNull(BuildsQueVanJuntas.sugerir(grupo, d))
        assertEquals(5, s.builds.size)
        val (bardo, bailarina) = s.builds[0]!! to s.builds[1]!!
        assertTrue("Bard" in bardo.camino && "Dancer" in bailarina.camino, s.builds.map { it?.id }.toString())
        val njord = Actuaciones.DUOS.first()
        assertTrue(bardo.habilidades.any { it.id == njord && it.nivel > 0 } && bailarina.habilidades.any { it.id == njord && it.nivel > 0 },
            "${bardo.id} y ${bailarina.id} sin la Percepción Mental")
        // Ninguna build sola de cada uno rinde mejor en grupo con las demás fijas.
        for (i in grupo.indices) for (o in grupo[i].opciones) {
            val prueba = s.builds.toMutableList().also { it[i] = o }.filterNotNull()
            val g = assertNotNull(BuildsQueVanJuntas.general(prueba, d))
            assertTrue(g >= s.general, "${o.id} en el lugar ${i + 1}: $g, lo sugerido ${s.general}")
        }
        assertNull(s.ahora)
    }

    @Test fun `respeta el orden, deja sin build al que no tiene y compara con las de ahora`() {
        val monje = BuildsQueVanJuntas.Miembro("Arkan", de("Monk"), null)
        val nadie = BuildsQueVanJuntas.Miembro("Bruma", emptyList(), null)
        val bardo = BuildsQueVanJuntas.Miembro("Lumen", de("Bard"), b("bardo-suporte"))
        val s = assertNotNull(BuildsQueVanJuntas.sugerir(listOf(monje, nadie, bardo), d))
        assertEquals(3, s.builds.size)
        assertTrue("Monk" in s.builds[0]!!.camino)
        assertNull(s.builds[1])
        assertTrue("Bard" in s.builds[2]!!.camino)
        // El Monje no sigue ninguna: no hay «de ahora» con que comparar.
        assertNull(s.ahora)

        val conAhora = assertNotNull(BuildsQueVanJuntas.sugerir(listOf(monje.copy(actual = b("monge-combo")), nadie, bardo), d))
        val ahora = assertNotNull(conAhora.ahora)
        assertEquals(BuildsQueVanJuntas.general(listOf(b("monge-combo"), b("bardo-suporte")), d), ahora)
        assertTrue(conAhora.general <= ahora, "sugerido ${conAhora.general}, ahora $ahora")
        assertNull(BuildsQueVanJuntas.sugerir(listOf(nadie), d))
        var vueltas = 0
        assertNull(BuildsQueVanJuntas.sugerir(listOf(monje, bardo), d) { ++vueltas > 2 })
    }
}
