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

class ReglasAlTocarTest {
    @Test fun alCambiarLaReglaEnLaAppSePideYa() {
        val m = { n: String, l: Boolean, y: Boolean -> MiembroDeGrupo(n, "pay_dun00", true, true, l, y, 1, 40) }
        val c = CoordinadorDeGrupo(ConfigDeGrupo(true, "Jefe", setOf("Jefe", "Cura"), expRepartida = true, botinComun = true))
        val e = EstadoDeGrupo(true, true, listOf(m("Jefe", true, true), m("Cura", false, false)), 1, 1)
        c.tic(100_000, "Jefe", "pay_dun00", e, false)
        c.config = c.config.copy(expRepartida = false, botinComun = false)
        val a = c.tic(105_000, "Jefe", "pay_dun00", e, false)
        assertTrue(a.contains(CoordinadorDeGrupo.Accion.ReglaExp(false)))
        assertTrue(a.contains(CoordinadorDeGrupo.Accion.ReglaBotin(false)))
    }
}

class RecogidaTest {
    @Test fun sinBolsaComunElAcompananteNoRecoge() {
        val c = org.json.JSONObject("""{"coleta":{"ligada":true,"raio":15}}""")
        val r = ConfigDeRol.recogida(c, false)!!
        assertTrue(EditarConfig.recogerDe(r) == (false to 15))
        assertTrue(ConfigDeRol.recogida(r, false) == null)
        assertTrue(ConfigDeRol.distinta(c, r))
    }
}
