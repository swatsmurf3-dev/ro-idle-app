package roidle.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import roidle.nucleo.BuildsQueVanJuntas.Supuestos
import kotlin.math.roundToInt

/** v1.298: los tiers de las builds que lleva la app ([TiersDeBuilds], los de la guía «Qué build escoger»). */
class TiersDeBuildsV298Test {
    private val d = DatosDelJuego.delRecurso()
    private val t = TiersDeBuilds.tabla
    private val validos = setOf("SSS", "SS", "S", "A", "B", "C", "D", "F")

    /** Si cambian los datos del juego o cómo caza la app, los tiers quedan de otros datos: hay que calcularlos otra vez. */
    @Test fun estanAlDia() {
        val dif = TiersDeBuilds.diferencias(t, d)
        assertTrue("Los tiers de las builds no son de los datos de ahora: gradle -p nucleo tiersDeBuilds (unos minutos). " +
            dif.take(5).joinToString("; "), dif.isEmpty())
    }

    @Test fun todasLasQueLaAppArma() {
        assertNotNull("Falta tiers-de-builds.json", t)
        assertEquals(TiersDeBuilds.medibles(d).map { it.id }.toSet(), t!!.builds.keys)
        assertTrue(t.builds.size >= 50)
        assertTrue("La versión del motor de los datos", t.motor.contains("contenido"))
    }

    @Test fun comoEnLaGuia() {
        val bs = t!!.builds.values
        // En cada columna, la mejor tiene 100 puntos y es SSS.
        for ((que, col) in listOf<Pair<String, (TiersDeBuilds.DeBuild) -> TiersDeBuilds.Tier>>("sola" to { it.sola }, "pareja" to { it.pareja },
                "grupo" to { it.grupo })) {
            val mejor = bs.maxBy { col(it).puntos }
            assertEquals(que, 100, col(mejor).puntos)
            assertEquals(que, "SSS", col(mejor).tier)
        }
        val masRapida = bs.filter { it.sinMapa == 0 }.minOf { it.horas }
        for (b in bs) {
            for (x in listOf(b.sola, b.pareja, b.grupo) + b.etapas) assertTrue("${b.id}: ${x.tier}", x.tier in validos)
            assertEquals(TiersDeBuilds.ETAPAS.size, b.etapas.size)
            // Sola: 100 × las horas de la más rápida entre las suyas; sin mapa en algún tramo, F.
            if (b.sinMapa > 0) assertEquals(b.id, "F", b.sola.tier)
            else {
                assertEquals(b.id, (100 * masRapida / b.horas).roundToInt(), b.sola.puntos)
                assertEquals(b.id, TiersDeBuilds.tierDe(100 * masRapida / b.horas), b.sola.tier)
            }
            // Su mejor pareja y sus mejores grupos la tienen, del tamaño que dicen.
            assertTrue(b.id, b.id in b.mejorPareja.builds && b.mejorPareja.builds.size == 2)
            assertEquals(TiersDeBuilds.TAMANOS.toSet(), b.mejores.keys)
            b.mejores.forEach { (n, g) -> assertTrue("${b.id} en $n", b.id in g.builds && g.builds.size == n) }
            assertEquals(TiersDeBuilds.TAMANOS.toSet(), b.aporte.keys)
        }
        // Más puntos, mejor tier (en las tres columnas).
        val orden = listOf("SSS", "SS", "S", "A", "B", "C", "D", "F")
        for (col in listOf<(TiersDeBuilds.DeBuild) -> TiersDeBuilds.Tier>({ it.sola }, { it.pareja }, { it.grupo })) {
            val l = bs.map(col).sortedByDescending { it.puntos }
            l.zipWithNext().forEach { (a, b) -> assertTrue("$a antes que $b", orden.indexOf(a.tier) <= orden.indexOf(b.tier) || a.puntos == b.puntos) }
        }
    }

    /** Las horas guardadas de una pareja son las del cálculo de ahora, y el texto se lee igual que se escribe. */
    @Test fun lasCifrasSonLasDelCalculo() {
        val porId = d.builds.associateBy { it.id }
        val b = t!!.builds.values.first()
        val par = b.mejorPareja
        assertEquals(BuildsQueVanJuntas.general(par.builds.map { porId.getValue(it) }, d)!!.horas, par.horas, 0.01)
        val g5 = b.mejores.getValue(5)
        assertEquals(BuildsQueVanJuntas.general(g5.builds.map { porId.getValue(it) }, d)!!.horas, g5.horas, 0.01)
        assertEquals(t.builds, TiersDeBuilds.leer(TiersDeBuilds.texto(t)).builds)
    }

    /**
     * Las que apoyan casi no suben solas y valen mucho más en pareja y en grupo; el Monje — Combo es la más rápida sola (lo que dice la guía).
     * v1.300: con la mitad de los mapas donde mejor le va, el Sacerdote que solo apoya ya no le gana al grupo lo que le quita de EXP (en
     * grupo, F); sí si lo arriesgado cuenta menos (cazando con más cuidado), y en pareja siempre. v1.354: eso, por los puntos (15 frente a 3): con
     * los bonos completos los dos quedan en la misma letra (D), el de 15 al borde de la C.
     */
    @Test fun loQueDiceLaGuia() {
        val x = t!!.builds
        val orden = listOf("SSS", "SS", "S", "A", "B", "C", "D", "F")
        fun mejor(a: String, b: String) = orden.indexOf(a) < orden.indexOf(b)
        for (id in listOf("bardo-njord", "bardo-aspd", "sacerdote-suporte")) {
            val b = x.getValue(id)
            assertTrue("$id: mejor en pareja que sola", mejor(b.pareja.tier, b.sola.tier))
            if (id != "sacerdote-suporte") assertTrue("$id: mejor en grupo que sola", mejor(b.grupo.tier, b.sola.tier))
        }
        val apoyo = x.getValue("sacerdote-suporte")
        val cuidado = Supuestos.VARIANTES.indexOfFirst { it.pesoArriesgado < Supuestos.BASE.pesoArriesgado }
        assertTrue("con más cuidado, mejor en grupo", apoyo.conVariantes(2)[cuidado].puntos >= apoyo.grupo.puntos + 5)
        assertEquals("SSS", x.getValue("monge-combo").sola.tier)
        assertEquals("SSS", x.getValue("bardo-njord").grupo.tier)
    }
}
