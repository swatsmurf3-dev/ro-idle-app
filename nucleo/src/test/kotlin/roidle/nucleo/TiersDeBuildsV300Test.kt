package roidle.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import kotlin.test.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import roidle.nucleo.BuildsQueVanJuntas.Supuestos
import kotlin.math.roundToInt

/**
 * v1.300 (Angel: «Haz todas las correcciones y entrégame las mejores combinaciones»): la munición de cada mapa, la mitad de los mapas donde
 * mejor le va, los tiers con otros supuestos (firmes o no) y las mejores combinaciones.
 */
class TiersDeBuildsV300Test {
    private val d = DatosDelJuego.delRecurso()
    private val t = TiersDeBuilds.tabla!!
    private fun b(id: String) = d.builds.first { it.id == id }

    private fun valor(r: CazaEnGrupo.Resultado?): Double {
        r ?: return 0.0
        val e = r.expHora.values.minOrNull() ?: 0.0
        return when { r.riesgo.orden <= Riesgo.POCIONES.orden -> e; r.riesgo == Riesgo.ARRIESGADO -> e / 2; else -> 0.0 }
    }

    private fun cazar(a: BuildsQueVanJuntas.Armado, mapa: String) = MotorDeCaza.aparte {
        CazaEnGrupo.rendimiento(mapa, listOf(CazaEnGrupo.Miembro("x", a.yo, false, true, a.habilidades, a.sp)), d, null, true)
    }

    /**
     * Con arco o armas de fuego lleva munición (antes iba sin: ATK 0 y neutra), de la tienda de munición de la app, y en cada mapa la que
     * mejor caza: nunca peor que la que más hiere en promedio (la que compra la app), y mejor donde a un monstruo esa no le hace nada.
     */
    @Test fun laMunicionDeCadaMapa() {
        assertNull("sin arco ni arma de fuego, sin munición", BuildsQueVanJuntas.municionPara(BuildsQueVanJuntas.armar(b("monge-combo"), 70, d), "gef_fild10", d))
        val tienda = assertNotNull(Municion.tienda("Bow", d))
        assertEquals("la de la plaza de Prontera", "prontera", tienda.mapa)
        var mejor = 0
        for (id in listOf("cacador-dex", "cacador-armadilha")) for (nivel in listOf(45, 76)) {
            val a = BuildsQueVanJuntas.armar(b(id), nivel, d)
            assertEquals("${a.yo.armaTipo}: sin munición, ATK de munición 0", 0, a.yo.atkMunicion)
            for (m in BuildsQueVanJuntas.mapasDelNivel(nivel, d)) {
                val mun = assertNotNull(BuildsQueVanJuntas.municionPara(a, m, d))
                assertTrue("$id en $m: $mun es una flecha que vende la tienda", mun in Municion.FLECHAS && (tienda.items[mun] ?: 0) in 1..8)
                val con = BuildsQueVanJuntas.armar(b(id), nivel, d, mun)
                assertTrue("$id en $m: con $mun lleva su ATK", con.yo.atkMunicion > 0)
                val porPromedio = Municion.elegir(tienda, "Bow", m, a.yo, d)?.tipo?.id ?: continue
                val vMun = valor(cazar(con, m))
                val vProm = valor(cazar(BuildsQueVanJuntas.armar(b(id), nivel, d, porPromedio), m))
                assertTrue("$id en $m: $mun ($vMun) no peor que $porPromedio ($vProm)", vMun >= vProm - 1e-6)
                if (vMun > vProm * 1.2 + 1) mejor++
            }
        }
        assertTrue("en algún mapa la que más hiere en promedio caza mucho peor", mejor > 0)
        // El Justiciero: balas de la tienda.
        val j = BuildsQueVanJuntas.armar(b("justiceiro-pistola"), 52, d)
        val bala = assertNotNull(BuildsQueVanJuntas.municionPara(j, BuildsQueVanJuntas.mapasDelNivel(52, d).first(), d))
        assertTrue("$bala es una bala", bala in Municion.BALAS)
    }

    /** Cuentan los mapas donde mejor le va (la mitad): contar más mapas, peores, nunca la deja más rápida. */
    @Test fun laMitadDeLosMapas() {
        assertEquals(0.5, Supuestos.BASE.parteDeMapas, 0.0)
        for (id in listOf("monge-combo", "sacerdote-batalha", "cacador-dex")) {
            val mitad = assertNotNull(BuildsQueVanJuntas.general(listOf(b(id)), d))
            assertEquals(mitad, BuildsQueVanJuntas.general(listOf(b(id)), d, s = Supuestos.BASE))
            val tres = BuildsQueVanJuntas.general(listOf(b(id)), d, s = Supuestos("3/4", parteDeMapas = 0.75))!!
            val todos = BuildsQueVanJuntas.general(listOf(b(id)), d, s = Supuestos("todos", parteDeMapas = 1.0))!!
            assertTrue("$id: la mitad $mitad, 3/4 $tres", mitad <= tres)
            assertTrue("$id: 3/4 $tres, todos $todos", tres <= todos)
            assertTrue(mitad.aguanta in 0.0..1.0)
        }
        // Las variantes, como dicen: el riesgo un paso menor no la hace más lenta; el equipo hasta +4, no más rápida.
        val monje = listOf(b("monge-combo"))
        val base = BuildsQueVanJuntas.general(monje, d)!!
        assertTrue(BuildsQueVanJuntas.general(monje, d, s = Supuestos.VARIANTES[0])!! <= base)
        assertTrue(BuildsQueVanJuntas.general(monje, d, s = Supuestos.VARIANTES[1])!! >= base)
        assertTrue(BuildsQueVanJuntas.general(monje, d, s = Supuestos.VARIANTES[2])!! >= base)
    }

    /** Cada build con sus tiers en cada variante: los de sola, el cálculo de ahora; firme si ninguno cambia más de un tier. */
    @Test fun lasVariantes() {
        assertEquals(Supuestos.VARIANTES.map { it.nombre }, t.variantes)
        val bs = TiersDeBuilds.medibles(d)
        for (x in t.builds.values) {
            assertEquals(x.id, Supuestos.VARIANTES.size, x.variantes.size)
            for (i in 0..2) {
                val base = x.columna(i).tier
                val otros = x.conVariantes(i).map { it.tier }
                assertEquals("${x.id} $i", otros.all { TiersDeBuilds.pasos(base, it) <= 1 }, x.firme(i))
                val (mejor, peor) = x.rango(i)
                val orden = TiersDeBuilds.ORDEN
                assertTrue("${x.id} $i: $mejor ≤ $base ≤ $peor", orden.indexOf(mejor) <= orden.indexOf(base) && orden.indexOf(base) <= orden.indexOf(peor))
                (otros + base).forEach { assertTrue(orden.indexOf(it) in orden.indexOf(mejor)..orden.indexOf(peor)) }
            }
        }
        // Sola con la primera variante: 100 × la más rápida entre las horas de cada una (el cálculo de ahora).
        val s = Supuestos.VARIANTES[0]
        val g = bs.associate { it.id to BuildsQueVanJuntas.general(listOf(it), d, s = s)!! }
        val mejor = g.values.minWith(compareBy({ it.sinMapa }, { it.horas }))
        for ((id, x) in g) {
            val p = if (x.sinMapa > mejor.sinMapa) 0.0 else 100 * mejor.horas / x.horas
            assertEquals(id, p.roundToInt(), t.builds.getValue(id).variantes[0].sola.puntos)
        }
        assertEquals(t.builds, TiersDeBuilds.leer(TiersDeBuilds.texto(t)).builds)
    }

    /** Las mejores combinaciones: de la mejor a la peor, la primera con 100, y sus horas las del cálculo. */
    @Test fun lasMejoresCombinaciones() {
        assertEquals(TiersDeBuilds.PAREJAS, t.parejas.size)
        assertEquals(TiersDeBuilds.TAMANOS.toSet(), t.grupos.keys)
        val porId = d.builds.associateBy { it.id }
        for ((n, cs) in listOf(2 to t.parejas) + t.grupos.toList()) {
            if (n > 2) assertEquals(TiersDeBuilds.GRUPOS, cs.size)
            assertEquals("de $n", 100, cs.first().grupo.puntos)
            cs.zipWithNext().forEach { (a, b) -> assertTrue("de $n: ${a.grupo} antes que ${b.grupo}", a.grupo.horas <= b.grupo.horas) }
            cs.forEach { c ->
                assertEquals(n, c.grupo.builds.size)
                assertTrue(c.grupo.builds.all { it in t.builds })
                assertEquals(Supuestos.VARIANTES.size, c.variantes.size)
                assertTrue(c.variantes.all { it in 0..100 })
                assertEquals(c.variantes.all { TiersDeBuilds.pasos(c.tier, TiersDeBuilds.tierDe(it.toDouble())) <= 1 }, c.firme)
            }
            val h = BuildsQueVanJuntas.general(cs.first().grupo.builds.map { porId.getValue(it) }, d)!!.horas
            assertEquals("de $n", h, cs.first().grupo.horas, 0.01)
        }
        // La mejor pareja de todas es la mejor pareja de las builds que tiene.
        val mejor = t.parejas.first().grupo
        mejor.builds.forEach { id -> assertEquals(mejor.horas, t.builds.getValue(id).mejorPareja.horas, 0.01) }
        // El mejor grupo de cada tamaño, el mejor de los de cada build.
        for ((n, cs) in t.grupos) assertEquals(cs.first().grupo.horas, t.builds.values.minOf { it.mejores.getValue(n).horas }, 0.01)
        val otra = TiersDeBuilds.leer(TiersDeBuilds.texto(t))
        assertEquals(t.parejas, otra.parejas)
        assertEquals(t.grupos, otra.grupos)
        assertEquals(t.variantes, otra.variantes)
        assertFalse(t.parejas.isEmpty())
    }
}
