package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.306 (Angel: «Si entro a una cuenta manualmente del grupo 2, se disuelve el grupo»): la que sigue a la líder de otro de tus grupos, cuando a
 * esa líder la juegas a mano, sigue en el grupo del juego y va con ella, como con la principal en el navegador
 * ([ConfigDeGrupo.conLiderAMano]). Antes jugaba sola y salía del grupo («juego por mi cuenta y estoy en un grupo con…»).
 */
class GrupoConLiderAManoV306Test {
    private val mios = setOf("Cardo", "Duna", "Alondra", "Brisa")
    // El grupo 2: Alondra (la líder, a mano) y Brisa, que la app lleva. El grupo 1: Cardo (la cuenta del lugar 0) y Duna.
    private val cfg = ConfigDeGrupo.conLiderAMano("Alondra", mios, expRepartida = true, botinComun = true, nombre = "Las del Norte",
        estos = setOf("Alondra", "Brisa"), aMano = setOf("Alondra"), delPrimero = setOf("Cardo", "Duna"), enOtros = setOf("Alondra", "Brisa"),
        porSuCuenta = emptySet())

    private fun m(n: String, mapa: String = "pay_fild04", lider: Boolean = false, yo: Boolean = false, online: Boolean = true, cuenta: Long = 1) =
        MiembroDeGrupo(n, mapa, online, true, lider, yo, cuenta, 30)

    @Test fun `su config sigue a la líder a mano en su grupo, con su nombre, y deja aparte a las del otro grupo`() {
        assertTrue(cfg.activo && cfg.liderExterno && !cfg.independiente)
        assertEquals("Alondra", cfg.lider)
        assertEquals("Las del Norte", cfg.nombre)
        assertFalse(cfg.esAparte("Brisa") || cfg.esAparte("Alondra"))
        assertTrue(cfg.esAparte("Cardo") && cfg.esAparte("Duna"))
        assertTrue(cfg.estaEnOtroGrupo("Cardo") && cfg.estaEnOtroGrupo("Duna"))
        assertFalse(cfg.estaEnOtroGrupo("Alondra") || cfg.estaEnOtroGrupo("Brisa"))
        // A su líder la sigue: para su grupo no es una de las que se dejan sin invitar.
        assertFalse(cfg.esAMano("Alondra"))
    }

    @Test fun `en el grupo del juego con su líder a mano no sale, ni crea otro, ni invita`() {
        val c = CoordinadorDeGrupo(cfg)
        val juntas = EstadoDeGrupo(true, false, listOf(m("Alondra", lider = true, cuenta = 7), m("Brisa", yo = true)), 1, 1)
        repeat(5) { i ->
            val a = c.tic(1_000_000L + i * 61_000L, "Brisa", "pay_fild04", juntas, ocupado = false)
            assertTrue(a.none { it is CoordinadorDeGrupo.Accion.SalirDelGrupo || it is CoordinadorDeGrupo.Accion.Crear || it is CoordinadorDeGrupo.Accion.Invitar },
                a.toString())
        }
        // Con la config de antes (jugaba sola hasta que la líder volviera a la app) salía del grupo, y el grupo se deshacía.
        val antes = CoordinadorDeGrupo(ConfigDeGrupo(false, "Cardo", mios, independiente = true, enOtroGrupo = setOf("Alondra", "Brisa")))
        val a = antes.tic(1_000_000L, "Brisa", "pay_fild04", juntas, ocupado = false)
        assertTrue(a.filterIsInstance<CoordinadorDeGrupo.Accion.SalirDelGrupo>().single().porque.startsWith("juego por mi cuenta"))
    }

    @Test fun `va con su líder a su mapa y, mientras entras con su cuenta, la espera en el grupo`() {
        val c = CoordinadorDeGrupo(cfg)
        // Se fue a otro mapa con la corona: el teletransporte del grupo la lleva con ella.
        val lejos = EstadoDeGrupo(true, false, listOf(m("Alondra", mapa = "moc_fild01", lider = true, cuenta = 7), m("Brisa", yo = true)), 1, 1)
        val a = c.tic(1_000_000L, "Brisa", "pay_fild04", lejos, ocupado = false)
        assertEquals(CoordinadorDeGrupo.Accion.IrAlLider("moc_fild01"), a.filterIsInstance<CoordinadorDeGrupo.Accion.IrAlLider>().single())
        // Desconectada un momento (la app la soltó y todavía no entras con ella): ni va a ninguna parte ni sale del grupo.
        val d = CoordinadorDeGrupo(cfg)
        val entrando = EstadoDeGrupo(true, false, listOf(m("Alondra", mapa = "moc_fild01", lider = true, online = false, cuenta = 7), m("Brisa", yo = true)), 1, 1)
        repeat(3) { i ->
            val b = d.tic(1_000_000L + i * 61_000L, "Brisa", "pay_fild04", entrando, ocupado = false)
            assertTrue(b.none { it is CoordinadorDeGrupo.Accion.SalirDelGrupo || it is CoordinadorDeGrupo.Accion.IrAlLider || it is CoordinadorDeGrupo.Accion.ViajarAlLider },
                b.toString())
        }
    }

    @Test fun `si la corona quedó en ella, se la devuelve a su líder`() {
        val c = CoordinadorDeGrupo(cfg)
        val conLaCorona = EstadoDeGrupo(true, true, listOf(m("Alondra", cuenta = 7), m("Brisa", lider = true, yo = true, cuenta = 8)), 1, 1)
        val a = c.tic(1_000_000L, "Brisa", "pay_fild04", conLaCorona, ocupado = false)
        assertEquals(7L, a.filterIsInstance<CoordinadorDeGrupo.Accion.PasarCorona>().single().cuenta)
        assertTrue(a.none { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
    }

    @Test fun `acepta la invitación de su grupo y no la del grupo de la cuenta del lugar 0`() {
        val c = CoordinadorDeGrupo(cfg)
        assertTrue(c.aceptarInvitacion("Las del Norte", "Brisa", 1_000_000L))
        assertTrue(c.aceptarInvitacion("Alondra", "Brisa", 1_000_000L))
        assertFalse(c.aceptarInvitacion("Cardo", "Brisa", 1_000_000L))
    }
}
