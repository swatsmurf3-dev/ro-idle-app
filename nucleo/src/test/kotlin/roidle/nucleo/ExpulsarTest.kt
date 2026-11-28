package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExpulsarTest {
    private fun m(n: String, online: Boolean = true, lider: Boolean = false, yo: Boolean = false, cuenta: Long = 0, nivel: Int = 0) =
        MiembroDeGrupo(n, "prt_fild08", online, true, lider, yo, cuenta, nivel)
    private val cfg = ConfigDeGrupo(true, "Jefe", setOf("Jefe", "Cura"), expRepartida = true)

    @Test fun sacaAlQueYaNoEsTuyoYDesconectado() {
        val c = CoordinadorDeGrupo(cfg)
        val e = EstadoDeGrupo(true, true, listOf(m("Jefe", lider = true, yo = true, cuenta = 1, nivel = 40), m("Cura", cuenta = 2, nivel = 38), m("Nuevo", online = false, cuenta = 3, nivel = 10)), 0, 1)
        val a = c.tic(100_000, "Jefe", "prt_fild08", e, false)
        val x = a.filterIsInstance<CoordinadorDeGrupo.Accion.Expulsar>()
        assertEquals(listOf(3L), x.map { it.cuenta })
        assertTrue(a.any { it is CoordinadorDeGrupo.Accion.ReglaExp })
    }

    @Test fun noSacaATusPersonajes() {
        val c = CoordinadorDeGrupo(cfg)
        val e = EstadoDeGrupo(true, true, listOf(m("Jefe", lider = true, yo = true, cuenta = 1, nivel = 40), m("Cura", online = false, cuenta = 2, nivel = 20)), 1, 1)
        val a = c.tic(100_000, "Jefe", "prt_fild08", e, false)
        assertTrue(a.none { it is CoordinadorDeGrupo.Accion.Expulsar })
        assertTrue(a.any { it is CoordinadorDeGrupo.Accion.AvisoNivel })
    }

    @Test fun noSacaAlQueJuegasAMano() {
        // v1.175: Redingo soltado para jugarlo en el navegador, desconectado unos segundos hasta que entras. Antes, si su ranura estaba
        // guardada con número (su nombre no figuraba entre los tuyos), el líder lo sacaba del grupo ahí mismo.
        val conAMano = ConfigDeGrupo(true, "Jefe", setOf("Jefe", "Cura"), expRepartida = true, aMano = setOf("Redingo"))
        val c = CoordinadorDeGrupo(conAMano)
        val e = EstadoDeGrupo(true, true, listOf(m("Jefe", lider = true, yo = true, cuenta = 1, nivel = 40), m("Cura", cuenta = 2, nivel = 38),
            m("Redingo", online = false, cuenta = 3, nivel = 41)), 0, 1)
        val a = c.tic(100_000, "Jefe", "prt_fild08", e, false)
        assertTrue(a.none { it is CoordinadorDeGrupo.Accion.Expulsar }, a.toString())
        // Y tampoco lo invita ni lo llama (lo mueves tú).
        assertTrue(a.none { it is CoordinadorDeGrupo.Accion.Invitar && it.nombre.equals("Redingo", true) }, a.toString())
    }

    @Test fun alSalirAlguienPideLaReglaOtraVezSinEsperar() {
        val c = CoordinadorDeGrupo(cfg)
        val tres = EstadoDeGrupo(true, true, listOf(m("Jefe", lider = true, yo = true, cuenta = 1), m("Cura", cuenta = 2), m("Cura", cuenta = 2)), 0, 1)
        c.tic(100_000, "Jefe", "prt_fild08", tres, false)
        val dos = EstadoDeGrupo(true, true, listOf(m("Jefe", lider = true, yo = true, cuenta = 1)), 0, 1)
        assertTrue(c.tic(105_000, "Jefe", "prt_fild08", dos, false).any { it is CoordinadorDeGrupo.Accion.ReglaExp })
    }

    @Test fun paqueteDeExpulsar() {
        val b = GrupoPaquetes.expulsar(0x01020304, "Nuevo")
        assertEquals(30, b.size); assertEquals(259, (b[0].toInt() and 0xff) or ((b[1].toInt() and 0xff) shl 8))
        assertEquals(4, b[2].toInt())
    }

    @Test fun leeElNivel() {
        val e = EstadoDeGrupo.leer("""{"eu":{"souLider":true},"grupo":{"membros":[{"nome":"A","nivel":50,"contaId":5},{"nome":"B","nivel":30}]}}""")!!
        assertEquals(50, e.miembros[0].nivel); assertEquals(20, e.diferenciaDeNivel)
    }
}

class CanalDeGrupoTest {
    private fun m(n: String, mapa: String, lider: Boolean = false, yo: Boolean = false, canal: Int = 0) =
        MiembroDeGrupo(n, mapa, true, true, lider, yo, 1, 40, canal)
    private val cfg = ConfigDeGrupo(true, "Jefe", setOf("Jefe", "Cura"))

    @Test fun lugarConCanal() {
        assertEquals("prt_fild08@c2", Lugar.de("prt_fild08@c2.gat"))
        assertEquals("prt_fild08@c1", Lugar.de("prt_fild08"))
        assertEquals("prt_fild08@c3", Lugar.de("prt_fild08", 3))
    }

    @Test fun mismoMapaOtroCanalVaConElLider() {
        val c = CoordinadorDeGrupo(cfg)
        val e = EstadoDeGrupo(true, false, listOf(m("Jefe", "prt_fild08@c2", lider = true), m("Cura", "prt_fild08@c1", yo = true)), 1, 1)
        val a = c.tic(100_000, "Cura", "prt_fild08@c1", e, false)
        assertTrue(a.any { it is CoordinadorDeGrupo.Accion.IrAlLider })
    }

    @Test fun mismoCanalNoSeMueve() {
        val c = CoordinadorDeGrupo(cfg)
        val e = EstadoDeGrupo(true, false, listOf(m("Jefe", "prt_fild08", lider = true, canal = 2), m("Cura", "prt_fild08@c2", yo = true)), 1, 1)
        assertTrue(c.tic(100_000, "Cura", "prt_fild08@c2", e, false).none { it is CoordinadorDeGrupo.Accion.IrAlLider })
    }

    @Test fun bonoNuevo() {
        assertEquals(26, CazaEnGrupo.bonoDe(2)); assertEquals(60, CazaEnGrupo.bonoDe(5)); assertEquals(100, CazaEnGrupo.bonoDe(14)); assertEquals(0, CazaEnGrupo.bonoDe(1))
    }
}

class SalirDelGrupoViejoTest {
    private fun m(n: String, lider: Boolean = false, yo: Boolean = false, online: Boolean = true) = MiembroDeGrupo(n, "pay_dun00", online, true, lider, yo, 1, 20)
    private val cfg = ConfigDeGrupo(true, "Redingo", setOf("Redingo", "SWATSKN", "Relekr"))

    @Test fun elAcompananteSaleDelGrupoSinSuLider() {
        val c = CoordinadorDeGrupo(cfg)
        val e = EstadoDeGrupo(true, false, listOf(m("Viejo", lider = true, online = false), m("SWATSKN", yo = true), m("Relekr")), 1, 1)
        assertTrue(c.tic(100_000, "SWATSKN", "pay_dun00", e, false).any { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
    }

    @Test fun noSaleSiSuLiderEstaDentro() {
        val c = CoordinadorDeGrupo(cfg)
        val e = EstadoDeGrupo(true, false, listOf(m("Redingo", lider = true), m("SWATSKN", yo = true)), 1, 1)
        assertTrue(c.tic(100_000, "SWATSKN", "pay_dun00", e, false).none { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
    }

    @Test fun elLiderSaleDeUnGrupoQueMandaUnoDesconectado() {
        val c = CoordinadorDeGrupo(cfg)
        val e = EstadoDeGrupo(true, false, listOf(m("Viejo", lider = true, online = false), m("Redingo", yo = true)), 1, 1)
        assertTrue(c.tic(100_000, "Redingo", "pay_dun00", e, false).any { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
    }
}
