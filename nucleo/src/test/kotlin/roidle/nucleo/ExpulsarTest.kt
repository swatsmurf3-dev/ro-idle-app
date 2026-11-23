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
