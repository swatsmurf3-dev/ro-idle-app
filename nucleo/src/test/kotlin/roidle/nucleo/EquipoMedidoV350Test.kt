package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.350 (Angel: «enfócate en los demás personajes, que las builds y el equipamiento sean los indicados, calcula todos los efectos, efectos de
 * conjuntos»): el equipo de cada build medido con el motor, delante de lo que decía la guía ([EquipoMedido]).
 */
class EquipoMedidoV350Test {
    private val d = DatosDelJuego.delRecurso()
    private fun build(id: String) = d.builds.first { it.id == id }
    private fun final(id: String) = build(id).equipoCompleto.last()
    private fun piezas(id: String, r: RanuraDeBuild) = final(id).piezas.filter { it.ranura == r }
    private fun medido(texto: String) = EquipoMedido.leer(JSONObject(texto))

    @Test fun `lo medido va delante y lo de la guia queda detras`() {
        val b = build("cavaleiro-lanca").copy(equipoCompleto = listOf(
            EquipoDeFase("Inicio", 1, 70, listOf(PiezaDeBuild(RanuraDeBuild.CAPA, 2505, emptyList(), "la de antes")), emptyList()),
            EquipoDeFase("Final", 71, 99, listOf(PiezaDeBuild(RanuraDeBuild.ARMA, 1410, listOf(1407), "guía"), PiezaDeBuild(RanuraDeBuild.CAPA, 2505, listOf(2516), "guía"),
                PiezaDeBuild(RanuraDeBuild.ACCESORIO, 2627, emptyList(), "guía"), PiezaDeBuild(RanuraDeBuild.ACCESORIO, 2627, emptyList(), "guía")), emptyList())))
        val r = EquipoMedido.aplicar(listOf(b), medido("""{"cavaleiro-lanca": [[95, "capa", [2517, 2516], "medido"], [95, "acessorio", [2604], "uno"],
            [95, "acessorio", [2605, 2604], "otro"], [95, "baixo", [2269], "vacía"]]}""")).single().equipoCompleto
        assertEquals(b.equipoCompleto[0], r[0])
        val f = r[1].piezas
        assertEquals(listOf(1410, 1407), f[0].todas)
        assertEquals(listOf(2517, 2516, 2505) to "medido", f[1].todas to f[1].porque)
        assertEquals(listOf(listOf(2604, 2627), listOf(2605, 2604, 2627)), f.filter { it.ranura == RanuraDeBuild.ACCESORIO }.map { it.todas })
        assertEquals(listOf(2269), f.last().todas)
        assertEquals(RanuraDeBuild.ABAJO, f.last().ranura)
        assertEquals(listOf(b), EquipoMedido.aplicar(listOf(b), emptyMap()))
    }

    @Test fun `cada pieza medida va en su ranura y la puede llevar su build`() {
        val o = JSONObject(DatosDelJuego::class.java.getResourceAsStream("/roidle/nucleo/juego.json")!!.bufferedReader().use { it.readText() })
        val m = EquipoMedido.leer(o.getJSONObject("equipoMedido"))
        assertTrue(m.size >= 45, "${m.size}")
        for ((id, ps) in m) for (p in ps) {
            val fase = build(id).equipoEn(p.nivel)!!
            val todas = fase.piezas.filter { it.ranura == p.ranura }.flatMap { it.todas }
            for (x in p.objetos) {
                val e = d.objeto(x)?.equipo
                assertTrue(e != null && e.donde and p.ranura.mascara != 0, "$id ${p.ranura} $x")
                assertTrue(e.nivelMinimo <= p.nivel, "$id $x pide nivel ${e.nivelMinimo}")
                assertTrue(x in todas, "$id ${p.ranura}: ${d.objeto(x)?.nombre} no la puede llevar")
                assertTrue(d.caeDeComunes(x) || EquipoDeBuild.tiendaEnProntera(x, d) != null || x == 2677, "$id: ${d.objeto(x)?.nombre} no se consigue")
            }
            assertTrue(p.porque.isNotBlank())
        }
    }

    /** El Rosario y el Anillo espiritual hacen conjunto (recuperación de SP +9 %, Magnus Exorcismus +30 %); la guía pedía dos anillos. */
    @Test fun `los Sacerdotes que curan piden el conjunto del Anillo espiritual`() {
        for (id in listOf("sacerdote-suporte", "sacerdote-tu", "sacerdote-fastcast", "sacerdote-magnus")) {
            val a = piezas(id, RanuraDeBuild.ACCESORIO).map { it.item }
            assertEquals(setOf(2677, 2608), a.toSet(), id)
            assertTrue(d.conjuntos.any { it.completo(a.groupingBy { x -> x }.eachCount()) }, id)
        }
    }

    @Test fun `las armas que mas pegan van primero`() {
        assertEquals("Ahlspiess", d.objeto(piezas("cavaleiro-lanca", RanuraDeBuild.ARMA).single().item)!!.nombre)
        assertEquals("Huuma de tranquilidad", d.objeto(piezas("ninja-arremesso", RanuraDeBuild.ARMA).single().item)!!.nombre)
        assertEquals("Guardiana-DD", d.objeto(piezas("justiceiro-escopeta", RanuraDeBuild.ARMA).single().item)!!.nombre)
    }
}
