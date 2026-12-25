package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.367: el aviso de los niveles del líder no cuenta al que la app deja apoyando desde muy arriba (v1.314). Angel: «cree un personaje nuevo y
 * de acompañante le puse al bardo nivel 60 … el objetivo es que lo apoye (sin experiencia compartida, que el más nuevo mate y gane exp) hasta
 * tener su nivel». La app deja al Bardo en el grupo a propósito, y el líder decía cada 5 min «Bardo (60) y Nuevo (5) se llevan 55 niveles: con
 * más de 15 el juego no reparte la EXP. Saca a uno del grupo o sube al bajo.»
 */
class ElQueApoyaDesdeArribaV367Test {
    private fun m(n: String, yo: Boolean = false, lider: Boolean = false, cuenta: Long, nivel: Int) =
        MiembroDeGrupo(n, "prt_fild08", true, true, lider, yo, cuenta, nivel)

    private fun config(apoyan: Set<String>) =
        ConfigDeGrupo(true, "Nuevo", setOf("Nuevo", "Bardo", "Cura"), expRepartida = true, apoyanDesdeArriba = apoyan)

    private fun avisos(a: List<CoordinadorDeGrupo.Accion>) = a.filterIsInstance<CoordinadorDeGrupo.Accion.AvisoNivel>().map { it.texto }

    @Test fun `sin aviso de niveles por el Bardo que apoya desde arriba`() {
        val e = EstadoDeGrupo(true, true, listOf(m("Nuevo", yo = true, lider = true, cuenta = 1, nivel = 5), m("Bardo", cuenta = 2, nivel = 60)), 0, 1)
        // Antes (nadie apoyando desde arriba): el aviso.
        val antes = CoordinadorDeGrupo(config(emptySet())).tic(100_000, "Nuevo", "prt_fild08", e, false)
        assertEquals(1, avisos(antes).size, "sin la marca se avisa como siempre")
        // Con la marca: nada que avisar.
        val a = CoordinadorDeGrupo(config(setOf("bardo"))).tic(100_000, "Nuevo", "prt_fild08", e, false)
        assertTrue(avisos(a).isEmpty(), "el Bardo se queda apoyando a propósito: ${avisos(a)}")
        // La EXP repartida sigue sin pedirse: con el Bardo adentro el juego no la da.
        assertTrue(a.none { it is CoordinadorDeGrupo.Accion.ReglaExp })
    }

    @Test fun `el aviso sigue entre los demas`() {
        // Nuevo 5 y Cura 25 no reparten entre ellos (20 niveles): eso sí se avisa, y sin nombrar al Bardo.
        val e = EstadoDeGrupo(true, true, listOf(m("Nuevo", yo = true, lider = true, cuenta = 1, nivel = 5), m("Bardo", cuenta = 2, nivel = 60),
            m("Cura", cuenta = 3, nivel = 25)), 0, 1)
        val a = avisos(CoordinadorDeGrupo(config(setOf("Bardo"))).tic(100_000, "Nuevo", "prt_fild08", e, false))
        assertEquals(1, a.size)
        assertTrue(a.single().startsWith("Cura (25) y Nuevo (5) se llevan 20 niveles"), a.single())
    }

    @Test fun `quien se queda arriba`() {
        assertTrue(ApoyoAtrasado.seQuedaArriba(ApoyoAtrasado.Arriba.APOYA, atrasado = false, porSuCuenta = false))
        assertTrue(ApoyoAtrasado.seQuedaArriba(ApoyoAtrasado.Arriba.ESPERA, atrasado = false, porSuCuenta = false))
        assertFalse(ApoyoAtrasado.seQuedaArriba(ApoyoAtrasado.Arriba.NO, atrasado = false, porSuCuenta = false))
        // El que mata sale del grupo y caza a su nivel (está aparte): no se queda.
        assertFalse(ApoyoAtrasado.seQuedaArriba(ApoyoAtrasado.Arriba.SALE, atrasado = true, porSuCuenta = false))
        assertFalse(ApoyoAtrasado.seQuedaArriba(ApoyoAtrasado.Arriba.APOYA, atrasado = false, porSuCuenta = true))
    }
}
