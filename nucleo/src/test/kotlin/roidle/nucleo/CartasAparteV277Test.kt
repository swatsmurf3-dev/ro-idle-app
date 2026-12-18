package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.277: las cartas van aparte de las misiones (Angel: «Las cartas deben ser aparte, no en misiones»). Lo de relleno del piloto de misiones
 * (la Jornada, los contratos que se repiten) cede al farmeo del equipo y al pase, no a las cartas, y el pase va antes que las cartas: así es
 * para la principal con su grupo y para quien juega por su cuenta ([CazaPorSuCuenta]). Hasta la v1.276 las cartas iban antes que el pase y
 * que lo de relleno y, como casi siempre falta alguna carta, ni el pase ni la Jornada tenían turno.
 */
class CartasAparteV277Test {
    private val d = DatosDelJuego.delRecurso()

    // Uno de nivel 30 (el de CazaPorSuCuentaV274Test) y el catálogo del Álbum con las cartas de los monstruos del juego.
    private val luchador30 = Luchador.armar(30, Atributos(40, 30, 20, 1, 30, 10), 1500, emptyMap(), emptyList(), d)
    private fun simular30(mapa: String, ignorar: Set<Int>) = MotorDeCaza.rendimiento(mapa, luchador30, d, null, ignorar)?.let { it.abatesHora to it.riesgo }
    private val catalogo: Map<Int, AlbumDeCartas.Carta> = d.monstruos.values.flatMap { m ->
        m.drops.map { it.first }.filter { d.objeto(it)?.tipo?.contains("Carta") == true || it in 4001..4999 }
            .map { AlbumDeCartas.Carta(it, "Carta $it", if (m.jefe) "mvp" else "comum", null) }
    }.associateBy { it.id }
    private val todasLasCartas = PilotoDeCartas.faltan(catalogo, emptySet(), emptyList())
    private fun pase(vararg m: MisionDelPase) = EstadoDelPase(1, 50, 0, 1000, m.toList(), 0, null, null)
    private fun mision(id: String, mob: Int, alvo: Int, prog: Int) = MisionDelPase(id, "x", mob, alvo, prog, false, true, false, true, "")

    @Test fun `lo de relleno cede al equipo y al pase, no a las cartas`() {
        assertTrue(CazaPorSuCuenta.Tipo.EQUIPO.antesQueElRelleno)
        assertTrue(CazaPorSuCuenta.Tipo.PASE.antesQueElRelleno)
        assertFalse(CazaPorSuCuenta.Tipo.CARTAS.antesQueElRelleno)
    }

    @Test fun `por su cuenta, su pase va antes que sus cartas y las cartas cuando no queda pase`() {
        // Le faltan cartas y tiene una misión del pase (Poring): el pase primero.
        val conPase = CazaPorSuCuenta.elegir("Acolito", 30, d, null, null, todasLasCartas, pase(mision("a", 1002, 20, 5)), simular = ::simular30)
        val o = assertNotNull(conPase.objetivo, conPase.motivo)
        assertEquals(CazaPorSuCuenta.Tipo.PASE, o.tipo)
        assertEquals(1002, o.mob)
        // Lo de su pase sigue mientras le falte; con la misión completa, las cartas.
        val completo = pase(mision("a", 1002, 20, 20))
        assertFalse(CazaPorSuCuenta.sigue(o, completo, null, null))
        val sinPase = CazaPorSuCuenta.elegir("Acolito", 30, d, null, null, todasLasCartas, completo, actual = o, simular = ::simular30)
        assertEquals(CazaPorSuCuenta.Tipo.CARTAS, sinPase.objetivo?.tipo, sinPase.motivo)
        // Sin cartas ni pase por cazar, los dos motivos, en ese orden.
        val nada = CazaPorSuCuenta.elegir("Acolito", 30, d, null, null, emptySet(), completo) { _, _ -> null }
        assertEquals("Pase: no le quedan misiones de cazar que sumen XP. Cartas: ya no le falta ninguna carta común.", nada.motivo)
    }

    @Test fun `con su relleno cazando, las cartas esperan y el pase no`() {
        // Lo que hace el servicio con lo que caza ahora quien juega por su cuenta: su piloto cede a lo que va antes que lo de relleno.
        fun cede(t: CazaPorSuCuenta.Tipo?) = t?.takeIf { it.antesQueElRelleno }?.etiqueta
        assertEquals("Pase", cede(CazaPorSuCuenta.Tipo.PASE))
        assertEquals("Equipo", cede(CazaPorSuCuenta.Tipo.EQUIPO))
        assertEquals(null, cede(CazaPorSuCuenta.Tipo.CARTAS))
        // Con su piloto sin ceder (las cartas no lo frenan), lo de relleno caza: el piloto decide el mapa.
        val p = PilotoDeMisiones().also { it.cola += "j"; it.relleno += "j"; it.cedeA = null }
        assertTrue(p.activo)
        p.cedeA = "su Pase de Batalla"
        assertFalse(p.activo)
    }
}
