package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** v1.188: el daño en área cuenta a los que alcanza cada uso (los agresivos que se suman y los vecinos por la densidad del mapa). */
class DanoEnAreaTest {
    private val d = DatosDelJuego.delRecurso()

    private fun sacerdote(nivel: Int = 92) = Luchador.armar(nivel, Atributos(1, 1, 40, 99, 70, 1), 6000, emptyMap(),
        listOf(EnMochila(1, 1550, 5, 1, 0x02, 4)), d, "Priest", sumarEquipo = true)

    @Test fun `el tamano de cada area sale de la tabla del motor del juego o de la wiki`() {
        val magnus = assertNotNull(d.habilidad(79, 10, "Magnus Exorcismus"))
        assertEquals(81, DanoEnArea.casillas(magnus))
        assertEquals(169, DanoEnArea.casillas(assertNotNull(d.habilidad(83, 10, "Chuva de Meteoros"))))
        // Impacto Explosivo: radio 2 en la wiki (5×5).
        assertEquals(25, DanoEnArea.casillas(assertNotNull(d.habilidad(7, 10, "Impacto Explosivo"))))
        // El Ataque Espiritual reparte el daño entre los que alcanza: no cuenta como área.
        assertFalse(DanoEnArea.deArea(sacerdote(), assertNotNull(d.habilidad(11, 10, "Ataque Espiritual"))))
        assertTrue(DanoEnArea.deArea(sacerdote(), magnus))
    }

    @Test fun `los vecinos salen de la densidad del mapa y los agresivos se suman`() {
        val magnus = assertNotNull(d.habilidad(79, 10, "Magnus Exorcismus"))
        val info = assertNotNull(d.mapas["abbey03"])
        assertTrue(info.pisables > 0)
        val total = info.spawn.sumOf { it.second }
        val vecinos = (total - 1) * 81.0 / info.pisables
        assertEquals(vecinos, DanoEnArea.otros(magnus, "abbey03", d, 0.0), 1e-9)
        assertEquals((vecinos + 0.4).coerceAtMost(3.0), DanoEnArea.otros(magnus, "abbey03", d, 0.4), 1e-9)
        // Sin el dato de casillas: solo los agresivos.
        val sinDato = Recomendacion.mapaSinCasillas(d, "abbey03")
        assertEquals(0.4, DanoEnArea.otros(magnus, "abbey03", sinDato, 0.4), 1e-9)
    }

    @Test fun `un sacerdote con Magnus mata a varios por pelea en la Abadia`() {
        MotorDeCaza.olvidarCalculos()
        val magnus = assertNotNull(d.habilidad(79, 10, "Magnus Exorcismus"))
        val yo = sacerdote()
        val r = assertNotNull(MotorDeCaza.rendimiento("abbey03", yo, d, null, habilidades = listOf(magnus), spMax = 1500, corregir = false))
        val e = assertNotNull(r.estrategia)
        assertTrue(e.usarHabilidades, e.razon)
        assertTrue(r.abatesPorPelea > 1.0, "abates por pelea ${r.abatesPorPelea}")
        assertTrue("de área" in e.razon, e.razon)
        // En un grupo, lo que pega con área también se nota.
        val tanque = Luchador.armar(92, Atributos(60, 30, 90, 20, 40, 10), 14000, emptyMap(), listOf(EnMochila(1, 1101, 5, 1, 0x02, 4)), d, "Crusader", sumarEquipo = true)
        val conArea = CazaEnGrupo.rendimiento("abbey03", listOf(CazaEnGrupo.Miembro("t", tanque, tanque = true), CazaEnGrupo.Miembro("s", yo, habilidades = listOf(magnus), spMax = 1500)), d, null, true)
        val sinArea = CazaEnGrupo.rendimiento("abbey03", listOf(CazaEnGrupo.Miembro("t", tanque, tanque = true), CazaEnGrupo.Miembro("s", yo, habilidades = emptyList(), spMax = 1500)), d, null, true)
        assertTrue(assertNotNull(conArea).abatesHora > assertNotNull(sinArea).abatesHora)
    }
}

/** Ayuda de las pruebas: los mismos datos sin las casillas de un mapa. */
object Recomendacion {
    fun mapaSinCasillas(d: DatosDelJuego, mapa: String): DatosDelJuego {
        val m = d.mapas.toMutableMap()
        m[mapa] = m.getValue(mapa).copy(pisables = 0)
        return DatosDelJuego(m, d.objetos, d.builds, d.refino, d.monstruos, d.combate, d.traductor, d.habilidadesWiki, d.tiendas, d.materialesMejora,
            d.paraMisiones, d.expBase, d.puntosPorNivel, d.pasivas, d.clases)
    }
}
