package roidle.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.AlmacenesEnArchivos
import roidle.nucleo.Atributos

/**
 * Seguir una build oficial del juego (v1.385; Angel: «que también pueda seleccionar la de cada personaje ahí y actualices las builds oficiales ya que hay unas
 * trascendidas también oficiales»): la que eliges se guarda y sigue al volver a entrar, y al renacer pasa a su parte trascendida. Sola, la app solo elige
 * de las suyas, que son las medidas.
 */
class OficialesEnLaCazaV385Test {
    @get:Rule val tmp = TemporaryFolder()
    private val d = Registro.datos
    private val a by lazy { AlmacenesEnArchivos(tmp.root) }
    private fun oficial(id: String) = d.oficiales.first { it.id == id }

    @Before @After fun deCero() { Registro.nombrePersonaje = ""; Registro.clase = null; Autopiloto.build = null }

    @Test fun `la oficial que eliges se guarda y sigue al entrar`() {
        Preferencias.guardarBuild(a, "SirAngel", "Crusader/fe")
        repeat(2) {
            val (b, aviso) = Preferencias.resolverBuild(a, "SirAngel", "Crusader", 80, null)
            assertSame(oficial("Crusader/fe"), b); assertNull(aviso)
        }
        assertTrue(Preferencias.buildElegidaPorTi(a, "SirAngel"))
        // De Espadachín también: su camino pasa por ahí. Y renacido, la misma como Paladín, con más puntos.
        assertSame(oficial("Crusader/fe"), Preferencias.resolverBuild(a, "SirAngel", "Swordman", 30, null).first)
        assertSame(oficial("Crusader/fe"), oficial("Crusader/fe").paraClase(4015))
        // Tomó otra clase: la app elige la suya más parecida, no otra oficial.
        val (otra, aviso) = Preferencias.resolverBuild(a, "SirAngel", "Knight", 60, Atributos(70, 50, 40, 1, 30, 1))
        assertTrue("$aviso", otra != null && !otra.oficial && "Knight" in otra.camino)
    }

    @Test fun `al renacer sigue con la oficial trascendida`() {
        Registro.nombrePersonaje = "Draus"
        for ((id, antes, despues) in listOf(Triple("Sniper/arco", 11, 4012), Triple("Hunter/arco", 11, 4012), Triple("Assassin_Cross/duas-adagas", 12, 4013))) {
            Preferencias.guardarBuild(a, "Draus", id)
            val principal = PersonajePrincipal(a)
            Registro.clase = antes
            assertSame(id, oficial(id), principal.build)
            for (job in listOf(4001, despues)) {
                Registro.clase = job
                assertSame("$id, $job", oficial(id).trascendida, principal.build)
            }
        }
        assertEquals("Asesino Cruzado de Dos Dagas (Doble Ataque)", oficial("Assassin_Cross/duas-adagas").trascendida!!.nombre)
    }

    @Test fun `sin elegir ninguna, la app no toma una oficial`() {
        val (b, aviso) = Preferencias.resolverBuild(a, "Nueva", "Hunter", 70, Atributos(1, 60, 20, 1, 90, 1))
        assertTrue(b != null && !b.oficial && b.id in d.builds.map { it.id })
        assertTrue("$aviso", aviso!!.startsWith("Build: Nueva no tenía build; elegí «${b!!.nombre}»"))
        // El Maestro de Taekwon y el Vinculador de Almas no tienen una de la app: no se elige sola una oficial, pero se dice que las hay.
        val (nada, dice) = Preferencias.resolverBuild(a, "Patadas", "Star_Gladiator", 70, null)
        assertNull(nada)
        assertEquals("Build: no hice una de la clase de Patadas (Star_Gladiator). En la Guía de builds (Ajustes) puedes elegirle una oficial del juego: " +
            "«Maestro de Taekwon de Patadas».", dice)
        // Seguía la de Taekwon de la app, que termina ahí, y cambió de clase: lo mismo, y que ya no sigue ninguna.
        val deTaekwon = Preferencias.resolverBuild(a, "Espiritu", "Taekwon", 30, null).first!!
        assertTrue(!deTaekwon.oficial && deTaekwon.camino.last() == "Taekwon")
        val (ninguna, aviso2) = Preferencias.resolverBuild(a, "Espiritu", "Soul_Linker", 50, null)
        assertNull(ninguna)
        assertEquals("Build: «${deTaekwon.nombre}» no es del camino de Espiritu (Soul_Linker) y no hice una de su clase; no sigue ninguna. " +
            "En la Guía de builds (Ajustes) puedes elegirle una oficial del juego: «Vinculador de Almas de Esma».", aviso2)
        // Con la oficial elegida, la sigue.
        Preferencias.guardarBuild(a, "Patadas", "Star_Gladiator/chutes")
        assertSame(oficial("Star_Gladiator/chutes"), Preferencias.resolverBuild(a, "Patadas", "Taekwon", 30, null).first)
    }
}
