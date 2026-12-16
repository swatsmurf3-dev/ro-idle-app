package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.253: el ataque como lo abrevia el juego en español: ATQ (no ATK), MATQ (no MATK, «ATK mágico» ni ATQM) y MDEF (no «DEF mágica»
 * ni DEFM). En las guías (se corrigen al cargarse, como los atributos de la v1.251) y en lo que escribe la app: los bonos de las
 * piezas, las runas, las maestrías, las actuaciones y los efectos del equipo. Las claves de los parámetros del servidor («ATK», «ATK
 * arma», «MATK mín», «MATK máx») no cambian.
 */
class AtaqueComoEnElJuegoV253Test {
    private val d = DatosDelJuego.delRecurso()

    /** Todo lo que se lee de una guía (y de su parte trascendida). */
    private fun textos(b: Build): List<String> = buildList {
        add(b.nombre); add(b.resumen); addAll(b.cuidados); addAll(b.porque); addAll(b.calculos)
        b.equipo.forEach { add(it.nombre); add(it.porque) }
        b.cartas.forEach { add(it.porque) }
        b.equipoCompleto.forEach { f -> add(f.nombre); f.piezas.forEach { add(it.porque) }; f.cartas.forEach { add(it.porque) } }
        b.trascendida?.let { addAll(textos(it)) }
    }

    @Test fun `el corrector de las guias pasa el ataque a ATQ y MATQ`() {
        val n = NombresDelJuego(emptyMap(), emptyMap())
        assertEquals("Carta Andre: +20 de ATQ; MATQ +15 %, MATQ +5 y FUE +2", n.corregir("Carta Andre: +20 de ATK; MATK +15 %, ATQM +5 y STR +2"))
        // Las palabras que solo empiezan igual y los códigos quedan.
        assertEquals("ATAQUE, ATKS y SM_ATK quedan", n.corregir("ATAQUE, ATKS y SM_ATK quedan"))
        assertEquals("ATQ", NombresDelJuego.ATAQUE.getValue("ATK"))
        assertEquals("MATQ", NombresDelJuego.ATAQUE.getValue("MATK"))
    }

    @Test fun `ninguna guia que se ve dice ATK ni MATK`() {
        val viejo = Regex("(?<![\\p{L}\\p{N}_])(ATK|MATK|ATQM)(?![\\p{L}\\p{N}_])")
        val quedan = d.builds.flatMap { b -> textos(b).mapNotNull { t -> viejo.find(t)?.let { "${b.id}: «${t.take(90)}»" } } }
        assertTrue(quedan.isEmpty(), quedan.take(10).joinToString("\n"))
        // Y la del Pistolero, que lo decía en sus cartas: «Andre: +20 de ATQ».
        assertTrue(d.builds.any { b -> b.cartas.any { "+20 de ATQ" in it.porque } })
    }

    @Test fun `lo que escribe la app con ATQ, MATQ y MDEF`() {
        assertEquals("ATQ", EquipoDeBuild.nombreDeBono("atk"))
        assertEquals("MATQ", EquipoDeBuild.nombreDeBono("matk"))
        assertEquals("MATQ %", EquipoDeBuild.nombreDeBono("matk%"))
        assertEquals("MDEF", EquipoDeBuild.nombreDeBono("mdef"))
        assertEquals("ATQ +3 %", Runas.texto(Runa(13, 3, 1)).substringBefore(" ("))
        assertEquals("MATQ +8 %", Runas.texto(Runa(14, 8, 1)).substringBefore(" ("))
        assertEquals("ATQ +5", Runas.texto(Runa(17, 5, 1)).substringBefore(" ("))
        assertEquals("MATQ +5", Runas.texto(Runa(19, 5, 1)).substringBefore(" ("))
        assertEquals("MDEF +2", Runas.texto(Runa(21, 2, 1)).substringBefore(" ("))
        // El Rosario: «SUE +2 · MDEF +5».
        assertTrue("MDEF +5" in EquipoDeBuild.bonosTexto(d.objeto(2608)), EquipoDeBuild.bonosTexto(d.objeto(2608)))
    }
}
