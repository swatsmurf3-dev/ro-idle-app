package roidle.app

import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import roidle.app.ui.Seccion
import roidle.app.ui.UsoHabilidad
import roidle.nucleo.CatalogoOficial
import roidle.nucleo.EstadoBot
import roidle.nucleo.Evento
import roidle.nucleo.Paso

/**
 * Las patadas del Maestro de Taekwon en su ficha (v1.391; Angel, 27-dic, con las capturas de Belraric): decía «solo básico», «Ninguna habilidad en la
 * rotación: el bot usa solo el ataque básico» y las posturas y Velocidad «Sin uso», aunque salen solas de los golpes. Ahora se ven, con las que contó el juego.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w396dp-h2600dp-xhdpi")
class PatadasEnLaFichaV391Test : DosTelefonosEnLaApp() {
    override fun deCero() { super.deCero(); Registro.config = null; Registro.bot = null; Registro.skills = emptyList() }

    private fun llega(modo: String, taekwon: String = "") = Registro.aplicar(Evento.Bot(EstadoBot.leer("""{"v":1,"tipo":"estado","ok":true,"revisao":3,"ligado":true,
        "status":{"codigo":"atacando","taekwon":{"chutes":132,"porcento":48}},"config":{"v":1,"modoDeAtaque":"$modo","skills":{"geral":[],"porMonstro":{}}$taekwon,
        "suporte":{"lista":[{"skillId":142,"ativa":true,"gatilho":"hp"}]}},"skills":[{"skillId":142,"chave":"NV_FIRSTAID","nome":"Primeiros Socorros","aprendido":1,"aceita":false,"suporte":"cura"},
        {"skillId":422,"chave":"TK_HPTIME","nome":"Descanso Tranquilo","aprendido":2,"aceita":false},{"skillId":411,"chave":"TK_RUN","nome":"Corrida","aprendido":10,"aceita":false},
        {"skillId":412,"chave":"TK_READYSTORM","nome":"Postura do Tornado","aprendido":1,"aceita":false},{"skillId":414,"chave":"TK_READYDOWN","nome":"Postura da Patada Voadora","aprendido":1,"aceita":false},
        {"skillId":416,"chave":"TK_READYTURN","nome":"Postura da Rasteira","aprendido":1,"aceita":false},{"skillId":418,"chave":"TK_READYCOUNTER","nome":"Postura do Contrachute","aprendido":1,"aceita":false}]}""")!!
        .conPatadas(mapOf(413 to 7, 415 to 7, 417 to 7, 419 to 7))))

    @Test fun `la ficha dice que las patadas salen solas`() {
        assertNotNull(CatalogoOficial.compartido)
        Registro.activo = true; Registro.nombrePersonaje = "Patadas"; Registro.clase = 4047; Registro.paso = Paso.CAZANDO; Registro.mapaActual = "gl_church"
        llega("skills-e-basico")
        val (act, nav) = abrir()
        val ctl = act.controlador
        fun ficha() = ctl.refrescarYa().let { ctl.vista.personajes.first() }
        val p = ficha()
        val uso = p.habilidades.associate { it.nombre to it.uso }
        assertEquals(setOf("Patada Torbellino", "Patada de Talón", "Patada Remolino", "Contrapatada"), uso.filterValues { it == UsoHabilidad.ATAQUE }.keys)
        assertEquals(setOf("Primeros Auxilios"), uso.filterValues { it == UsoHabilidad.APOYO }.keys)
        assertEquals("$uso", 0, uso.values.count { it == UsoHabilidad.SIN_USO })
        assertEquals(4, p.botJuego!!.salenSolas)
        assertTrue("no se ofrecen para la rotación", p.botJuego!!.disponibles.isEmpty())
        nav.verPersonaje(p.clave, Seccion.BOT); esperar(800)
        val dice = textos(act).joinToString("\n")
        assertTrue(dice, "Sus 4 patadas salen solas de los golpes, con su postura encendida: no van en la rotación. Las que contó el juego: 132 en esta sesión, en el 48 % de los golpes." in dice)
        assertFalse(dice, "Ninguna habilidad en la rotación" in dice || "No sabe más habilidades" in dice || "solo básico" in dice)
        act.window.decorView.captureRoboImage("build/capturas/v391-patadas-bot.png")
        nav.verPersonaje(p.clave, Seccion.HABILIDADES); esperar(800)
        assertTrue(textos(act).joinToString("\n"), textos(act).any { "11 · 4 de ataque · 1 de apoyo" in it })
        act.window.decorView.captureRoboImage("build/capturas/v391-patadas-habilidades.png")
        // Una postura apagada no suelta la suya; en «Solo ataque básico», ninguna, y la ficha lo dice como siempre.
        llega("skills-e-basico", ""","taekwon":{"giro":false}""")
        assertEquals(3, ficha().botJuego!!.salenSolas)
        assertEquals(setOf("Patada Remolino", "Postura de Patada Remolino"), ficha().habilidades.filter { it.uso == UsoHabilidad.SIN_USO }.map { it.nombre }.toSet())
        llega("apenas-basico")
        assertEquals(0, ficha().botJuego!!.salenSolas)
        nav.verPersonaje(p.clave, Seccion.BOT); esperar(800)
        assertTrue("Ninguna habilidad en la rotación" in textos(act).joinToString("\n"))
    }
}
