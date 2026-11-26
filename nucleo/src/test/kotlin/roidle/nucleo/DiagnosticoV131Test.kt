package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Lo que mostró el diagnóstico de la v1.131: el líder solo en un mapa donde los demás no entran, y sin SP. */
class DiagnosticoV131Test {
    private val datos = DatosDelJuego.delRecurso()
    private fun m(nombre: String, nivel: Int, mapa: String, online: Boolean = true, yo: Boolean = false) =
        MiembroDeGrupo(nombre, mapa, online, true, yo, yo, nivel = nivel)

    @Test fun elNivelDeAccesoEsElDelMenorAunqueEsteEnOtroMapa() {
        // Redingo 65 en ra_san03; el Sacerdote 64 quedó en gl_step y el Pistolero 55 reconectando.
        val grupo = EstadoDeGrupo(true, true, listOf(m("Redingo", 65, "ra_san03", yo = true), m("SWATSKN", 64, "gl_step"), m("Relekr", 63, "gl_step"), m("Stravline", 55, "prontera")), null, null)
        assertEquals(55, AccesoDelGrupo.nivel(65, emptyList(), grupo))
        assertEquals(55, AccesoDelGrupo.nivel(65, listOf(64, 63, 55), null))   // por tus acompañantes, aunque el juego aún no diga el grupo
        assertEquals(65, AccesoDelGrupo.nivel(65, emptyList(), null))          // solo
        // Uno del grupo desconectado no limita; sin nivel conocido, tampoco.
        val conAusente = EstadoDeGrupo(true, true, listOf(m("Redingo", 65, "x", yo = true), m("Viejo", 20, "", online = false), m("Nuevo", 0, "x")), null, null)
        assertEquals(65, AccesoDelGrupo.nivel(65, emptyList(), conAusente))
    }

    @Test fun losMapasQueAbrenMasArribaNoEntran() {
        assertEquals(65, AccesoDelGrupo.abre("ra_san03", datos, null))
        assertEquals(56, AccesoDelGrupo.abre("gl_sew02", datos, null))
        assertFalse(AccesoDelGrupo.entran("ra_san03", 64, datos, null)); assertTrue(AccesoDelGrupo.entran("ra_san03", 65, datos, null))
        assertFalse(AccesoDelGrupo.entran("gl_sew02", 55, datos, null))
        assertTrue(AccesoDelGrupo.entran("gl_step", 55, datos, null)); assertTrue(AccesoDelGrupo.entran("moc_pryd05", 55, datos, null))
    }

    @Test fun laListaGeneralNoSeLlenaDeHabilidadesQueSoloGastanSp() {
        // Cruzado con Crux Divinum, Golpe Fulminante, Escudo Bumerán, Castigo Divino e Impacto Explosivo: ninguna tiene
        // recarga propia, así que la mejor está siempre lista. La lista general lleva esa y, como mucho, una de otro elemento.
        val yo = Luchador.armar(65, Atributos(57, 3, 55, 39, 41, 6), 6613, emptyMap(), listOf(EnMochila(1, 1126, 4, 1, 0x02, 4), EnMochila(2, 2104, 4, 1, 0x20, 4)), datos, "Crusader")
        val hab = listOf(253 to 10, 5 to 10, 251 to 2, 250 to 5, 7 to 7).mapNotNull { (id, nv) -> datos.habilidad(id, nv, "") }
        val plan = HabilidadesPorMonstruo.elegir("moc_pryd05", yo, datos, null, emptySet(), hab, 441, 1.0)
        assertNotNull(plan)
        assertTrue(plan.general.size <= 2, "general: ${plan.general.map { it.id }}")
        assertTrue(plan.general.none { it.recarga > 0 } && plan.general.map { it.elemento }.distinct().size == plan.general.size)
    }

    @Test fun enPantallaCadaHabilidadFueraDelBotDicePorQue() {
        // Pasivas del Pistolero y del Asesino (antes «sin uso en el bot»).
        listOf(509, 510, 511, 48, 134, 2).forEach { assertTrue(it in datos.pasivas, "pasiva $it") }
        assertFalse(253 in datos.pasivas)
        listOf(24, 70, 67, 135, 137, 500, 138).forEach { assertNotNull(CatalogoDeApoyo.porQueNoVa(it), "razón de $it") }
        assertNull(CatalogoDeApoyo.porQueNoVa(28)); assertNull(CatalogoDeApoyo.porQueNoVa(253))
    }
}
