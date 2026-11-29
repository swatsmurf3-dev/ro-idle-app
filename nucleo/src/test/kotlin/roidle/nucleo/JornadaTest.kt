package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** v1.185: lo pendiente de la Jornada de Midgard suma a lo que rinde cada mapa. */
class JornadaTest {
    private fun lista(vararg cartas: String): ListaDeMisiones {
        val m = EstadoMisionesV2()
        m.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[]}""")
        m.aplicar("""{"v":1,"tipo":"especiais","parte":1,"partes":1,"completo":true,"jornada":{"cartoes":[${cartas.joinToString(",")}],"concluidas":3,"total":200,"desbloqueada":true},"armas":[]}""")
        return assertNotNull(LectorDeMisiones.leer(m.comoLista()))
    }
    private fun carta(id: String, mapa: String, progreso: Int, alvo: Int, estado: String = "em-andamento", mob: Int = 1002) =
        """{"id":"$id","origem":"jornada","estado":"$estado","titulo":"$id","mapa":"$mapa","mapaRotulo":"$mapa","objetivos":[{"id":"matar-$mob","progresso":$progreso,"alvo":$alvo}]}"""

    @Test fun `lo pendiente de cada mapa con el premio por su nivel`() {
        val l = lista(carta("j1", "prt_fild08", 10, 70, mob = 1002), carta("j2", "prt_fild08", 0, 30, mob = 1063), carta("j3", "pay_fild04", 40, 40),
            carta("j4", "gl_cas01", 0, 20), carta("j5", "moc_fild13", 5, 50, "pronta"))
        val niveles = mapOf("prt_fild08" to 5, "gl_cas01" to 75, "moc_fild13" to 45)
        val p = Jornada.pendientes(l) { niveles[it] }
        // prt_fild08: dos misiones (60 + 30 abates), 600 cada una; pay_fild04 completa; la lista para recibir no cuenta.
        val prt = p.getValue("prt_fild08")
        assertEquals(2, prt.misiones); assertEquals(90, prt.faltan); assertEquals(1200, prt.expBase); assertEquals(800, prt.expClase)
        assertEquals(listOf(1002, 1063), prt.lista.map { it.mob })
        assertNull(p["pay_fild04"]); assertNull(p["moc_fild13"])
        assertEquals(9000, p.getValue("gl_cas01").expBase)
        assertEquals(listOf("j5"), Jornada.listas(l).map { it.id })
        assertTrue("2 misiones de la Jornada" in Jornada.texto(prt))
    }

    @Test fun `cada mision suma lo suyo, repartido en lo que tarda su monstruo, y nada si no lo caza`() {
        val p = Jornada.Pendiente(listOf(Jornada.Mision(1002, 60, 600, 400), Jornada.Mision(1063, 30, 600, 400)))
        // Mitad y mitad de los abates: 180/h → 90/h de cada uno. El Poring tarda 60/90 h, el Lunático 30/90 h (= 20 min, el mínimo).
        val mitad: (Int?) -> Double = { if (it == 1002 || it == 1063) 0.5 else 0.0 }
        assertEquals(600 / (60 / 90.0) + 600 / (1.0 / 3), Jornada.expHora(p, 180.0, mitad), 1e-6)
        // El Lunático ignorado: su misión no suma (antes quedaba sumando para siempre).
        val soloPoring: (Int?) -> Double = { if (it == 1002) 1.0 else 0.0 }
        assertEquals(600 / (60 / 180.0), Jornada.expHora(p, 180.0, soloPoring), 1e-6)
        assertEquals(0.0, Jornada.expHora(null, 180.0, mitad), 1e-9)
        assertEquals(0.0, Jornada.expHora(p, 0.0, mitad), 1e-9)
        assertEquals(600L to 400L, Jornada.premio(39)); assertEquals(3_000L to 2_000L, Jornada.premio(40)); assertEquals(9_000L to 6_000L, Jornada.premio(70))
        // Las partes: sin jefes ni ignorados, por cuántos hay.
        val d = DatosDelJuego.delRecurso()
        val poring = d.monstruos.getValue(1002); val lunatico = d.monstruos.getValue(1063)
        val partes = Jornada.partes(listOf(poring to 30, lunatico to 10, poring.copy(id = 9999, jefe = true) to 1), setOf())
        assertEquals(0.75, partes(1002), 1e-9); assertEquals(0.25, partes(1063), 1e-9); assertEquals(0.0, partes(9999), 1e-9); assertEquals(0.0, partes(null), 1e-9)
        assertEquals(1.0, Jornada.partes(listOf(poring to 30, lunatico to 10), setOf(1063))(1002), 1e-9)
    }
}
