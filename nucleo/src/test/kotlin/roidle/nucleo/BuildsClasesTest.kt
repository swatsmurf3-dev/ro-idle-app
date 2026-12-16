package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertNotNull

class BuildsClasesTest {
    private val datos = DatosDelJuego.delRecurso()
    @Test
    fun `variantes independientes y preferencias antiguas conservadas`() {
        val b = datos.builds
        assertEquals(6, b.count { it.camino.lastOrNull() == "Priest" })
        // v1.254: + bardo-njord y odalisca-njord (la pareja de Percepción Mental); v1.262: + bardo-tambor y odalisca-tambor (la de daño);
        // v1.263: − bardo-ensemble y odalisca-ensemble (las reemplaza la de daño).
        assertEquals(6, b.count { it.camino.lastOrNull() == "Bard" })
        assertEquals(6, b.count { it.camino.lastOrNull() == "Dancer" })
        for (id in listOf("sacerdote-suporte", "sacerdote-tu", "sacerdote-batalha", "bardo-suporte", "odalisca-suporte")) assertEquals(1, b.count { it.id == id })
    }
    @Test
    fun `presupuestos separados objetivos posibles y equipo existente`() {
        for (b in BuildsClases.catalogo) {
            val (p1, p2) = assertNotNull(BuildsClases.puntos(b.id))
            fun suma(e: List<Pair<Int, Int>>) = e.groupBy { it.first }.values.sumOf { v -> v.maxOf { it.second } }
            val e1 = BuildsClases.etapasPrimera(b.id)
            val e2 = BuildsClases.etapasSegunda(b.id)
            assertEquals(p1, suma(e1)); assertEquals(p2, suma(e2))
            assertTrue(p1 <= 49 && p2 <= 49, b.id)
            assertTrue(e1.map { it.first }.toSet().intersect(e2.map { it.first }.toSet()).isEmpty(), b.id)
            val metas = b.habilidades.associateBy { it.id }
            for ((id, nv) in e1 + e2) assertTrue(nv <= (metas[id]?.nivel ?: 0), b.id)
            for (f in b.fases) {
                val coste = f.objetivo.lista().sumOf { stat -> (1 until stat).sumOf { SeguirBuild.costo(it) } }
                assertTrue(coste <= datos.puntosPorNivel.take(f.hasta + 1).sum(), "${b.id} nivel ${f.hasta}")
            }
            for (id in b.equipo.flatMap { it.objetos } + b.cartas.map { it.id }) assertNotNull(datos.objeto(id), "${b.id} objeto $id")
        }
    }
    @Test
    fun `desbloqueos de exorcismo y duos antes de aprender la habilidad`() {
        fun antes(id: String, objetivo: Int, requisitos: Map<Int, Int>) {
            val e = BuildsClases.etapas(id)
            val prev = e.takeWhile { it.first != objetivo }.groupBy { it.first }.mapValues { (_, v) -> v.maxOf { it.second } }
            assertTrue(e.any { it.first == objetivo })
            for ((r, n) in requisitos) assertTrue((prev[r] ?: 0) >= n, "$id: $r antes de $objetivo")
        }
        antes("sacerdote-magnus", 12, mapOf(68 to 4, 70 to 3))
        antes("sacerdote-magnus", 79, mapOf(12 to 1, 78 to 1, 77 to 3))
        antes("sacerdote-tu", 77, mapOf(54 to 1, 76 to 3))
        // Los dúos, en las builds de Tambor Ensordecedor (v1.263: las del Ensemble se quitaron): Manzanas de Idun 10 o Servicio para Ti 10 antes.
        fun antesEnCalculada(id: String, objetivo: Int, requisito: Int, nivel: Int) {
            val orden = SeguirBuild.ordenDeAprendizaje(datos.builds.first { it.id == id })
            val i = orden.indexOfFirst { it.first.id == objetivo }
            val r = orden.indexOfFirst { it.first.id == requisito && it.second >= nivel }
            assertTrue(i >= 0 && r in 0 until i, "$id: $requisito $nivel antes de $objetivo")
        }
        antesEnCalculada("bardo-tambor", 309, 322, 10)
        antesEnCalculada("odalisca-tambor", 309, 330, 10)
    }
}
