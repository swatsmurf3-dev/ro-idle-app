package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class RutaDeGrupoTest {
    private val datos = DatosDelJuego.delRecurso()
    private val kn = Luchador.armar(49, Atributos(52, 10, 30, 1, 30, 1), 1518, emptyMap(), listOf(EnMochila(1, 1116, 5, 1, 34, 0), EnMochila(2, 2307, 4, 1, 16, 0)), datos)
    private val bs = Luchador.armar(45, Atributos(50, 30, 15, 1, 25, 1), 1100, emptyMap(), listOf(EnMochila(1, 1354, 5, 1, 34, 0), EnMochila(2, 2307, 4, 1, 16, 0)), datos)

    @Test
    fun `el grupo calcula la EXP con su filtro de objetivos`() {
        val evitar = datos.monstruos.keys - 1002
        val grupo = listOf(
            RutaDeGrupo.Integrante("Líder", bs, "Merchant", null, tanque = true),
            RutaDeGrupo.Integrante("Compañero", bs, "Merchant", null),
        )
        val ruta = RutaDeGrupo.planear(grupo, datos, null, true, 1.0, hasta = 46, evitar = evitar)
        val tramo = ruta.tramos.single()
        val equipo = grupo.map { CazaEnGrupo.Miembro(it.nombre, it.yo, it.tanque) }
        val esperado = assertNotNull(CazaEnGrupo.rendimiento(tramo.mapa, equipo, datos, null, true, evitar = evitar))
        assertEquals(esperado.expHora, tramo.expHora)
    }

    @Test
    fun `juntos matan más rápido y la EXP se reparte`() {
        val solo = MotorDeCaza.rendimiento("pay_dun00", kn, datos, null)!!
        val g = assertNotNull(CazaEnGrupo.rendimiento("pay_dun00", listOf(CazaEnGrupo.Miembro("Spacing", kn, tanque = true), CazaEnGrupo.Miembro("Herrero", bs)), datos, null, expRepartida = true))
        assertTrue(g.abatesHora > solo.abatesHora * 1.3, "grupo ${g.abatesHora} vs solo ${solo.abatesHora}")
        assertTrue(g.repartida)
        assertTrue(g.expHora["Herrero"]!! > 0 && g.expHora["Spacing"]!! > 0)
        val bajo = Luchador.armar(20, Atributos(25, 10, 10, 1, 15, 1), 450, emptyMap(), listOf(EnMochila(1, 1301, 5, 1, 2, 0)), datos)
        val g2 = assertNotNull(CazaEnGrupo.rendimiento("pay_dun00", listOf(CazaEnGrupo.Miembro("Spacing", kn, true), CazaEnGrupo.Miembro("Novato", bajo)), datos, null, expRepartida = true))
        assertTrue(!g2.repartida)
    }

    @Test
    fun `planea la ruta del grupo y dice cuándo llega cada uno`() {
        val t0 = System.currentTimeMillis()
        val r = RutaDeGrupo.planear(listOf(
            RutaDeGrupo.Integrante("Spacing", kn, "Swordman", datos.builds.first { it.id == "cavaleiro-tyr" }, tanque = true),
            RutaDeGrupo.Integrante("Herrero", bs, "Merchant", datos.builds.first { it.id == "ferreiro-zeny" }),
        ), datos, null, expRepartida = true, calibracion = 1.0)
        val ms = System.currentTimeMillis() - t0
        println("Ruta de grupo en $ms ms: ${"%.0f".format(r.horasTotal)} h · llegan: ${r.horasAl99} · " + r.tramos.take(6).joinToString(" | ") { "${it.niveles} ${it.mapa} ${"%.1f".format(it.horas)}h" } + " · ${r.notas}")
        assertTrue(r.tramos.isNotEmpty())
        assertTrue(r.horasTotal > 0)
        assertTrue(ms < 30_000, "tardó $ms ms")
    }
}
