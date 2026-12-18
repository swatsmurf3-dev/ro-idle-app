package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** v1.268: el grupo que crea la app se llama como el personaje líder, no «RO Idle Nombre». */
class GrupoV268Test {
    private val cfg = ConfigDeGrupo(true, "LiderV268", setOf("LiderV268", "CuraV268"))

    @Test fun `el lider crea el grupo con el nombre de su personaje`() {
        val c = CoordinadorDeGrupo(cfg)
        val crear = c.tic(1_000_000, "LiderV268", "pay_dun00", EstadoDeGrupo(false, false, emptyList(), 0, 0), false)
            .filterIsInstance<CoordinadorDeGrupo.Accion.Crear>().single()
        assertEquals("LiderV268", crear.nombre)
        assertEquals("LiderV268", c.nombreDelGrupo(" LiderV268 "))
    }

    @Test fun `los miembros entran al grupo nuevo y al que ya estaba armado`() {
        val c = CoordinadorDeGrupo(cfg)
        assertTrue(c.aceptarInvitacion("LiderV268", "CuraV268", 1_000_000))
        // El que creó una versión anterior sigue sirviendo (no hay que deshacerlo).
        assertTrue(c.aceptarInvitacion("RO Idle LiderV268", "CuraV268", 1_000_000))
        // El de un nombre largo, que el juego cortó.
        val largo = "Caballerodelalba"
        val c2 = CoordinadorDeGrupo(ConfigDeGrupo(true, largo, setOf(largo, "CuraV268")))
        assertTrue(c2.aceptarInvitacion(largo, "CuraV268", 1_000_000))
        assertTrue(c2.aceptarInvitacion("RO Idle Caballerodelalb", "CuraV268", 1_000_000))
        // El de un desconocido, no.
        assertFalse(c.aceptarInvitacion("RO Idle Otro", "CuraV268", 1_000_000))
        assertFalse(c.aceptarInvitacion("LiderV268o", "CuraV268", 1_000_000))
    }
}
