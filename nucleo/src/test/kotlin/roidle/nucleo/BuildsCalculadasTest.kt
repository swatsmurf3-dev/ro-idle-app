package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Las builds calculadas con el motor del juego (juego.json › buildsCalculadas): que la app las pueda seguir tal cual. */
class BuildsCalculadasTest {
    private val datos = DatosDelJuego.delRecurso()
    private val calculadas = datos.builds.filter { it.calculada }
    /** Puntos de atributo totales al nivel [n] (la tabla trae los de cada nivel; el 1 son los iniciales). */
    private fun puntos(n: Int) = datos.puntosPorNivel.take(n + 1).sum()
    private fun gastado(a: Atributos) = a.lista().sumOf { v -> (1 until v).sumOf { SeguirBuild.costo(it) } }

    @Test fun `cada fase cabe en los puntos de su nivel, sin huecos y sin bajar nada`() {
        for (b in calculadas) {
            var hasta = 0
            var antes: Atributos? = null
            for (f in b.fases) {
                assertEquals(hasta + 1, f.desde, "${b.id}: fase ${f.desde}")
                assertTrue(gastado(f.objetivo) <= puntos(f.hasta), "${b.id}: la fase ${f.desde}–${f.hasta} cuesta ${gastado(f.objetivo)} y hay ${puntos(f.hasta)}")
                antes?.let { a -> a.lista().zip(f.objetivo.lista()).forEach { (x, y) -> assertTrue(y >= x, "${b.id}: un atributo baja en ${f.desde}–${f.hasta}") } }
                antes = f.objetivo; hasta = f.hasta
            }
            assertEquals(99, hasta, b.id)
        }
    }

    @Test fun `habilidades sin repetir, etapas de la lista y la app las aprende todas en su orden`() {
        for (b in calculadas) {
            assertEquals(b.habilidades.size, b.habilidades.map { it.id }.toSet().size, "${b.id}: habilidad repetida")
            assertTrue(b.etapas.all { (id, _) -> b.habilidades.any { it.id == id } }, "${b.id}: etapa fuera de la lista")
            val niveles = b.habilidades.associate { it.id to 0 }.toMutableMap()
            var pasos = 0
            while (true) {
                val h = SeguirBuild.siguienteHabilidad(b, niveles) ?: break
                niveles[h.id] = niveles.getValue(h.id) + 1
                if (++pasos > 300) break
            }
            assertTrue(b.habilidades.all { niveles[it.id] == it.nivel }, "${b.id}: no llega a todas sus habilidades")
            // Las etapas mandan primero: la primera habilidad que sube es la de la primera etapa (si la hay).
            b.etapas.firstOrNull { it.first != 1 }?.let { (id, _) ->
                val n = b.habilidades.associate { it.id to (if (it.id == 1) 9 else 0) }.toMutableMap()
                assertEquals(id, SeguirBuild.siguienteHabilidad(b, n)?.id, "${b.id}: no empieza por su primera etapa")
            }
        }
    }

    @Test fun `el equipo de cada fase existe, va en su ranura y lo puede usar la clase`() {
        for (b in calculadas) {
            assertTrue(b.equipoCompleto.isNotEmpty(), b.id)
            assertEquals(1, b.equipoCompleto.first().desde, b.id); assertEquals(99, b.equipoCompleto.last().hasta, b.id)
            // La munición la elige la app con su propia tabla (flechas, balas): no es equipo de la mochila.
            for (f in b.equipoCompleto) for (p in f.piezas.filter { it.ranura != RanuraDeBuild.MUNICION }) for (id in p.todas) {
                // Hasta el 10 todavía puede ser Aprendiz (el Pistolero pasa directo de Aprendiz: su Cuchillo del 1 al 9).
                val clases = if (f.hasta <= 10) b.camino else b.camino.drop(1)
                val e = datos.objeto(id)?.equipo
                assertTrue(e != null, "${b.id}: objeto $id no está en los datos")
                assertTrue(e!!.donde and p.ranura.mascara != 0, "${b.id}: $id no va en ${p.ranura}")
                assertTrue(clases.any { c -> DirectorDeEquipo.claseValida(e!!, c, 99) }, "${b.id}: ${datos.objeto(id)?.nombre} no lo usa ${clases.joinToString("/")}")
            }
            assertTrue(b.calculos.isNotEmpty() && b.porque.isNotEmpty(), "${b.id}: sin cálculos o sin por qué")
        }
    }

    @Test fun `las calculadas reemplazan a las de su mismo id y la de rifle se queda`() {
        val ids = datos.builds.map { it.id }
        assertEquals(ids.size, ids.toSet().size, "ids repetidos")
        val rifle = datos.builds.first { it.id == "justiceiro-rifle" }
        assertTrue(!rifle.calculada && "INT/DES" in rifle.nombre, rifle.nombre)
        // v1.385: la recomendada es la de AGI/DES, que es de las calculadas.
        assertEquals(listOf("justiceiro-rifle-crit"), datos.builds.filter { "Rifle" in it.nombre && "recomendado" in it.nombre }.map { it.id })
    }
}
