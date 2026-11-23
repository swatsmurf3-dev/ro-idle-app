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

class TeletransporteFallidoTest {
    @Test fun trasDosFallosViajaDirectoYLuegoEspera() {
        val c = CoordinadorDeGrupo(ConfigDeGrupo(true, "Jefe", setOf("Jefe", "Arq")))
        val e = EstadoDeGrupo(true, false, listOf(MiembroDeGrupo("Jefe", "xmas_dun02@c2", true, true, true, false, 1, 40), MiembroDeGrupo("Arq", "gef_fild10", true, true, false, true, 2, 30)), 1, 0)
        assertTrue(c.tic(100_000, "Arq", "gef_fild10", e, false).any { it is CoordinadorDeGrupo.Accion.IrAlLider })
        c.falloIrAlLider(101_000)
        assertTrue(c.tic(126_000, "Arq", "gef_fild10", e, false).any { it is CoordinadorDeGrupo.Accion.IrAlLider })
        c.falloIrAlLider(127_000)
        val a = c.tic(152_000, "Arq", "gef_fild10", e, false)
        assertTrue(a.any { it == CoordinadorDeGrupo.Accion.ViajarAlLider("xmas_dun02@c2") }, a.toString())
        c.tic(178_000, "Arq", "gef_fild10", e, false) // segundo viaje: ya espera 5 min
        val b = c.tic(204_000, "Arq", "gef_fild10", e, false)
        assertTrue(b.none { it is CoordinadorDeGrupo.Accion.IrAlLider || it is CoordinadorDeGrupo.Accion.ViajarAlLider }, b.toString())
        assertTrue(b.any { it is CoordinadorDeGrupo.Accion.Aviso })
    }
}

class IgnorarBotinTest {
    @Test fun ignoraLoQueSueltanLosMonstruosDelMapa() {
        val datos = DatosDelJuego.delRecurso()
        val ids = ConfigDeRol.botinDelMapa("gef_fild05", datos)
        assertTrue(ids.isNotEmpty())
        val c = org.json.JSONObject("""{"coleta":{"ligada":true,"raio":20,"ignorar":[]}}""")
        val r = ConfigDeRol.ignorarAlRecoger(c, ids)!!
        assertTrue(r.getJSONObject("coleta").getJSONArray("ignorar").length() == ids.size)
        assertTrue(ConfigDeRol.ignorarAlRecoger(r, ids) == null)
        assertTrue(ConfigDeRol.ignorarAlRecoger(r, emptySet())!!.getJSONObject("coleta").getJSONArray("ignorar").length() == 0)
    }
}
