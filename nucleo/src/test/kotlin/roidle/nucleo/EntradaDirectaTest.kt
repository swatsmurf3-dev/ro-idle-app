package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EntradaDirectaTest {
    private val cfg = ConfigDeGrupo(true, "JefeED", setOf("JefeED", "CuraED"))
    private fun m(n: String, lider: Boolean = false, yo: Boolean = false) = MiembroDeGrupo(n, "pay_dun00", true, true, lider, yo, 1, 40)

    @Test fun elLiderPublicaSuGrupoYElMiembroEntraDirecto() {
        CoordinadorDeGrupo.entrada = null
        val jefe = CoordinadorDeGrupo(cfg)
        val solo = EstadoDeGrupo(true, true, listOf(m("JefeED", lider = true, yo = true)), 1, 1)
        jefe.tic(100_000, "JefeED", "pay_dun00", solo, false)
        val a = jefe.tic(125_000, "JefeED", "pay_dun00", solo, false)
        val pon = a.filterIsInstance<CoordinadorDeGrupo.Accion.PonerContrasena>().single()
        jefe.contrasenaPuesta(pon.senha)
        jefe.alSaberMiGrupo(777, "JefeED", true, 126_000)
        assertEquals(777L, CoordinadorDeGrupo.entrada!!.grupoId)

        val cura = CoordinadorDeGrupo(cfg)
        val sinGrupo = EstadoDeGrupo(false, false, emptyList(), null, null)
        val e = cura.tic(130_000, "CuraED", "pay_dun00", sinGrupo, false).filterIsInstance<CoordinadorDeGrupo.Accion.EntrarAlGrupo>().single()
        assertEquals(777L, e.grupoId); assertEquals(pon.senha, e.senha)
        CoordinadorDeGrupo.entrada = null
    }

    @Test fun noInvitaAQuienCambiaDeServidor() {
        val jefe = CoordinadorDeGrupo(ConfigDeGrupo(true, "JefeE2", setOf("JefeE2", "Viajero")))
        CoordinadorDeGrupo.anotarListo("Viajero", -1)
        val solo = EstadoDeGrupo(true, true, listOf(m("JefeE2", lider = true, yo = true)), 1, 1)
        assertTrue(jefe.tic(100_000, "JefeE2", "pay_dun00", solo, false).none { it is CoordinadorDeGrupo.Accion.Invitar })
        CoordinadorDeGrupo.anotarListo("Viajero", 100_000)
        assertTrue(jefe.tic(104_000, "JefeE2", "pay_dun00", solo, false).any { it == CoordinadorDeGrupo.Accion.Invitar("Viajero") })
    }
}
