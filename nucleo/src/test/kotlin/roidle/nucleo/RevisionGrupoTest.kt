package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RevisionGrupoTest {
    private fun m(n: String, lider: Boolean = false, yo: Boolean = false, online: Boolean = true) = MiembroDeGrupo(n, "pay_dun00", online, true, lider, yo, 1, 20)
    private val cfg = ConfigDeGrupo(true, "Redingo", setOf("Redingo", "SWATSKN", "Relekr"))

    @Test fun acompananteQueMandaUnGrupoViejoSale() {
        val c = CoordinadorDeGrupo(cfg)
        val e = EstadoDeGrupo(true, true, listOf(m("SWATSKN", lider = true, yo = true), m("Relekr")), 1, 1)
        assertTrue(c.tic(100_000, "SWATSKN", "pay_dun00", e, false).any { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
    }

    @Test fun aceptaLaInvitacionDeTuLiderAunqueElGrupoSeLlameDistinto() {
        val c = CoordinadorDeGrupo(cfg)
        assertFalse(c.aceptarInvitacion("Grupo de amigos", "Relekr", 1_000_000))
        CoordinadorDeGrupo.anotarInvitacion("Relekr", 1_000_000)
        assertTrue(c.aceptarInvitacion("Grupo de amigos", "Relekr", 1_030_000))
        assertFalse(c.aceptarInvitacion("Grupo de amigos", "Relekr", 1_200_000))
    }

    @Test fun elEspadachinEsElTanqueConSacerdote() {
        val esp = PerfilDeCombate("Redingo", 1, 28, Atributos(29, 1, 23, 10, 19, 1), 606, "Mace", emptyMap())
        val cura = PerfilDeCombate("SWATSKN", 8, 30, Atributos(5, 10, 10, 46, 25, 1), 700, "Mace", mapOf(28 to 10))
        val otro = PerfilDeCombate("Relekr", 6, 28, Atributos(30, 30, 10, 1, 20, 1), 600, "Dagger", emptyMap())
        val r = DecisorDeRoles.asignar(listOf(esp, cura, otro))
        assertEquals(Rol.TANQUE, r["Redingo"]!!.rol); assertEquals(Rol.APOYO, r["SWATSKN"]!!.rol); assertEquals(Rol.CUERPO, r["Relekr"]!!.rol)
    }
}
