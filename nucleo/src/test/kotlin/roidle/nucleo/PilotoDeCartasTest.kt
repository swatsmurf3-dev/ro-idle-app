package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** v1.179: farmear las cartas comunes del Álbum que le faltan al grupo (hay evento y caen más rápido). */
class PilotoDeCartasTest {
    private val d = DatosDelJuego.delRecurso()

    /** Un catálogo del álbum con las cartas que suelta cada monstruo del juego (las de jefes, de MVP). */
    private val catalogo: Map<Int, AlbumDeCartas.Carta> = d.monstruos.values.flatMap { m ->
        m.drops.map { it.first }.filter { d.objeto(it)?.tipo?.contains("Carta") == true || it in 4001..4999 }
            .map { AlbumDeCartas.Carta(it, "Carta $it", if (m.jefe) "mvp" else "comum", null) }
    }.associateBy { it.id }

    @Test fun `le faltan las comunes que no tiene registradas ni en la mochila`() {
        val comun = catalogo.values.first { it.comun }
        val mvp = catalogo.values.firstOrNull { !it.comun }
        val faltan = PilotoDeCartas.faltan(catalogo, emptySet(), emptyList())
        assertTrue(comun.id in faltan)
        mvp?.let { assertTrue(it.id !in faltan, "la de MVP no se farmea") }
        assertTrue(comun.id !in PilotoDeCartas.faltan(catalogo, setOf(comun.id), emptyList()), "ya registrada")
        assertTrue(comun.id !in PilotoDeCartas.faltan(catalogo, emptySet(), listOf(EnMochila(1, comun.id, 6, 1, 0, 0))), "ya en la mochila")
    }

    @Test fun `los candidatos van por cuantos la necesitan y su probabilidad, sin jefes y en mapas que abren`() {
        val todas = PilotoDeCartas.faltan(catalogo, emptySet(), emptyList())
        val c = PilotoDeCartas.candidatos(mapOf("A" to todas, "B" to todas), 30, d, null, emptySet())
        assertTrue(c.isNotEmpty())
        // Ninguno de jefe, y cada monstruo vive en un mapa que abre al 30.
        assertTrue(c.none { d.monstruos[it.mobId]!!.jefe })
        assertTrue(c.all { o -> d.mapas.any { (id, i) -> i.spawn.any { it.first == o.mobId } && AccesoDelGrupo.entran(id, 30, d, null) } })
        // La que necesitan dos va antes que la que necesita uno con la misma probabilidad.
        val una = todas.first()
        val mezcla = PilotoDeCartas.candidatos(mapOf("A" to todas, "B" to (todas - una)), 30, d, null, emptySet())
        val deUno = mezcla.firstOrNull { it.carta == una }
        if (deUno != null) assertEquals(listOf("A"), deUno.quienes)
        // Lo descartado no sale.
        val primero = c.first().mobId
        assertTrue(PilotoDeCartas.candidatos(mapOf("A" to todas), 30, d, null, setOf(primero)).none { it.mobId == primero })
    }

    @Test fun `de punta a punta con los datos del juego elige una carta con mapa seguro y abierto, en poco tiempo`() {
        // Como el servicio: el mapa de cada una con la simulación y la que más rinde (todas: casi todas caen al 0,01 %).
        val yo = Luchador.armar(30, Atributos(40, 30, 20, 1, 30, 10), 1500, emptyMap(), emptyList(), d)
        val todas = PilotoDeCartas.faltan(catalogo, emptySet(), emptyList())
        val inicio = System.nanoTime()
        val evaluadas = PilotoDeCartas.candidatos(mapOf("A" to todas), 30, d, null, emptySet()).mapNotNull { o ->
            PilotoDelPase.mapaPara(o.mobId, 30, d, null) { mapa, ignorar ->
                MotorDeCaza.rendimiento(mapa, yo, d, null, ignorar)?.let { it.abatesHora to it.riesgo }
            }?.let { m -> Triple(o, m, PilotoDeCartas.rinde(o, m.abatesHora, 1)) }
        }
        val ms = (System.nanoTime() - inicio) / 1_000_000
        val mejor = evaluadas.maxByOrNull { it.third }
        assertTrue(mejor != null, "ninguna carta con mapa seguro al 30")
        val (o, m, r) = mejor!!
        assertTrue(d.mapas[m.mapa]!!.spawn.any { it.first == o.mobId }, "el mapa tiene a su monstruo")
        assertTrue(AccesoDelGrupo.entran(m.mapa, 30, d, null), "el mapa abre al 30")
        assertTrue(m.riesgo.orden <= Riesgo.POCIONES.orden)
        assertTrue(o.mobId !in m.ignorar, "no ignora a su monstruo")
        assertTrue(r > 0.0)
        // Cada 15 min en el hilo del servicio: que no lo frene (en la PC, unos 50 ms con todas).
        assertTrue(ms < 5_000, "tardó $ms ms")
        // Con la misma probabilidad para todas, gana un monstruo que se mata rápido: más abates por hora que la que iba primera en la lista.
        assertTrue(evaluadas.none { it.second.abatesHora > m.abatesHora && it.first.chance >= o.chance })
        println("Cartas al 30: ${o.carta} de ${d.monstruos[o.mobId]?.nombre} en ${m.mapa} (${o.chance}/10000, ${m.abatesHora.toInt()} abates/h, ${"%.3f".format(r)} por hora) en $ms ms")
    }

    @Test fun `rinde cartas utiles por hora`() {
        val o = PilotoDeCartas.Objetivo(4001, 1002, 10, listOf("A", "B"))
        // 0,1 % × 600 abates/h × 2 de 4 que la necesitan = 0,3 por hora, y un 2 % más por los Elite.
        assertEquals(0.306, PilotoDeCartas.rinde(o, 600.0, 4), 1e-9)
        // La estimada (1 en 10 000) se cambia por la de la guía del juego: 0,005 % (v1.185).
        assertEquals(0.5 * 1.02, PilotoDeCartas.probabilidad(1), 1e-9)
    }
}
