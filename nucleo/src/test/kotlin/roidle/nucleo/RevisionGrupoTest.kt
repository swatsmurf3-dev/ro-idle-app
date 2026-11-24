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

    @Test fun liderEnNavegadorViajaAunqueLaListaDelGrupoAunDeMiMapaAnterior() {
        val c = CoordinadorDeGrupo(cfg.copy(liderExterno = true))
        val e = EstadoDeGrupo(true, false, listOf(m("Redingo", lider = true), m("Relekr", yo = true)), 1, 1)
        assertTrue(c.tic(100_000, "Relekr", "prontera", e, false).any { it is CoordinadorDeGrupo.Accion.IrAlLider })
        assertFalse(c.tic(101_000, "Relekr", "prontera", e, false).any { it is CoordinadorDeGrupo.Accion.ViajarAlLider })
        assertTrue(c.tic(116_000, "Relekr", "prontera", e, false).any { it is CoordinadorDeGrupo.Accion.ViajarAlLider })
        assertFalse(c.tic(135_000, "Relekr", "pay_dun00", e, false).any { it is CoordinadorDeGrupo.Accion.ViajarAlLider })
    }

    @Test fun sigueAlPersonajeDelNavegadorAunqueOtroTengaLaCorona() {
        val c = CoordinadorDeGrupo(cfg.copy(liderExterno = true))
        val e = EstadoDeGrupo(true, false, listOf(m("SWATSKN", lider = true), m("Redingo").copy(canal = 2), m("Relekr", yo = true)), 1, 1)
        val orden = CoordinadorDeGrupo.Accion.ViajarAlLider("pay_dun00@c2")
        assertFalse(orden in c.tic(100_000, "Relekr", "pay_dun00@c1", e, true))
        assertTrue(orden in c.tic(101_000, "Relekr", "pay_dun00@c1", e, false))
    }

    @Test fun esperaLaLlegadaRealDelAcompananteAntesDeInvitar() {
        val nombre = "SacerdoteLlegando"
        val c = CoordinadorDeGrupo(cfg.copy(misPersonajes = setOf("Redingo", nombre)))
        val e = EstadoDeGrupo(true, true, listOf(m("Redingo", lider = true, yo = true)), 1, 1)
        val invitar = CoordinadorDeGrupo.Accion.Invitar(nombre)
        c.noEstaEnLinea(nombre, 100_000)
        CoordinadorDeGrupo.anotarListo(nombre, -1)
        assertFalse(invitar in c.tic(101_000, "Redingo", "pay_dun00", e, false))
        CoordinadorDeGrupo.anotarListo(nombre, 102_000)
        assertFalse(invitar in c.tic(104_000, "Redingo", "pay_dun00", e, false))
        assertTrue(invitar in c.tic(105_000, "Redingo", "pay_dun00", e, false))
    }

    @Test fun apoyoSoloEnGrupoConfirmadoMismoCanal() {
        val yo = m("Redingo", lider = true, yo = true).copy(nivel = 42)
        val cura = m("SWATSKN").copy(nivel = 63)
        val e = EstadoDeGrupo(true, true, listOf(yo, cura), 0, 0)
        assertTrue(e.apoyoDisponible("SWATSKN"))
        assertFalse(e.copy(miembros = listOf(yo)).apoyoDisponible("SWATSKN"))
        assertFalse(e.copy(miembros = listOf(yo, cura.copy(canal = 2))).apoyoDisponible("SWATSKN"))
        assertFalse(e.copy(miembros = listOf(yo, cura.copy(online = false))).apoyoDisponible("SWATSKN"))
    }

    @Test fun rangoDeEntradaIndependienteDeExp() {
        val c = CoordinadorDeGrupo(cfg.copy(expRepartida = false, diferenciaEntrada = 25))
        val e = EstadoDeGrupo(true, true, listOf(m("Redingo", lider = true, yo = true)), 0, 1, diferenciaEntrada = 15)
        val acciones = c.tic(100_000, "Redingo", "pay_dun00", e, false)
        assertTrue(acciones.contains(CoordinadorDeGrupo.Accion.ReglaDiferencia(25)))
        assertFalse(acciones.any { it is CoordinadorDeGrupo.Accion.ReglaExp })
        assertFalse(c.tic(160_000, "Redingo", "pay_dun00", e, false).any { it is CoordinadorDeGrupo.Accion.ReglaDiferencia })
    }

    @Test fun daTiempoALaInvitacionAntesDeEntrarPorContrasena() {
        val anterior = CoordinadorDeGrupo.entrada
        try {
            val nombre = "CuraInvitacionReciente"
            val c = CoordinadorDeGrupo(cfg.copy(misPersonajes = setOf("Redingo", nombre)))
            val e = EstadoDeGrupo(false, false, emptyList(), null, null)
            CoordinadorDeGrupo.entrada = CoordinadorDeGrupo.Companion.Entrada("Redingo", 72L, "prueba", 99_000)
            CoordinadorDeGrupo.anotarInvitacion(nombre, 100_000)
            fun intenta(t: Long) = c.tic(t, nombre, "pay_dun00", e, false).any { it is CoordinadorDeGrupo.Accion.EntrarAlGrupo }
            assertFalse(intenta(103_000))
            assertTrue(intenta(116_000))
        } finally { CoordinadorDeGrupo.entrada = anterior }
    }

    @Test fun alRechazarPorNivelNoRepiteLaEntradaCadaTreintaSegundos() {
        val anterior = CoordinadorDeGrupo.entrada
        try {
            val c = CoordinadorDeGrupo(cfg)
            val e = EstadoDeGrupo(false, false, emptyList(), null, null)
            CoordinadorDeGrupo.entrada = CoordinadorDeGrupo.Companion.Entrada("Redingo", 71L, "prueba", 99_000)
            fun intenta(t: Long) = c.tic(t, "Relekr", "pay_dun00", e, false).any { it is CoordinadorDeGrupo.Accion.EntrarAlGrupo }
            assertTrue(intenta(100_000))
            c.entradaRechazadaPorNivel(101_000)
            assertFalse(intenta(131_000))
            assertTrue(intenta(402_000))
        } finally { CoordinadorDeGrupo.entrada = anterior }
    }
}
