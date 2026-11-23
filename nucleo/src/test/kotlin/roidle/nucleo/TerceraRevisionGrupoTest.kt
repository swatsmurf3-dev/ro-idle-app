package roidle.nucleo

import org.junit.Test
import kotlin.test.assertTrue

class TerceraRevisionGrupoTest {
    private val cfg = ConfigDeGrupo(true, "Jefe", setOf("Jefe", "Cura", "Ausente"))
    private fun m(n: String, lider: Boolean = false, yo: Boolean = false, nivel: Int = 40) = MiembroDeGrupo(n, "pay_dun00", true, true, lider, yo, 1, nivel)

    @Test fun noPideExpRepartidaConMasDe15Niveles() {
        val c = CoordinadorDeGrupo(cfg)
        val e = EstadoDeGrupo(true, true, listOf(m("Jefe", lider = true, yo = true, nivel = 50), m("Cura", nivel = 20)), 0, 1)
        assertTrue(c.tic(100_000, "Jefe", "pay_dun00", e, false).none { it is CoordinadorDeGrupo.Accion.ReglaExp })
    }

    @Test fun noInvitaAlQueNoEstaEnLinea() {
        val c = CoordinadorDeGrupo(cfg)
        val e = EstadoDeGrupo(true, true, listOf(m("Jefe", lider = true, yo = true), m("Cura")), 1, 1)
        c.noEstaEnLinea("Ausente", 100_000)
        val a = c.tic(100_000, "Jefe", "pay_dun00", e, false)
        assertTrue(a.none { it == CoordinadorDeGrupo.Accion.Invitar("Ausente") })
        assertTrue(c.tic(800_000, "Jefe", "pay_dun00", e, false).any { it == CoordinadorDeGrupo.Accion.Invitar("Ausente") })
    }

    @Test fun vuelveAPedirLlamarAlViajarSiElJuegoDiceQueNo() {
        val c = CoordinadorDeGrupo(cfg)
        val e = EstadoDeGrupo(true, true, listOf(m("Jefe", lider = true, yo = true), m("Cura")), 1, 1, llamaAlViajar = false)
        assertTrue(c.tic(100_000, "Jefe", "pay_dun00", e, false).any { it == CoordinadorDeGrupo.Accion.LlamarAlViajar })
        assertTrue(c.tic(200_000, "Jefe", "pay_dun00", e, false).none { it == CoordinadorDeGrupo.Accion.LlamarAlViajar })
        assertTrue(c.tic(420_000, "Jefe", "pay_dun00", e, false).any { it == CoordinadorDeGrupo.Accion.LlamarAlViajar })
    }
}
