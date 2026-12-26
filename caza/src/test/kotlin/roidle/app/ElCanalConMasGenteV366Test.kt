package roidle.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import roidle.nucleo.Catalogo
import roidle.nucleo.MemoriaDeMapas

/**
 * v1.366: la app entra al canal con más gente (ahí el juego pone más monstruos), salvo en la Guarida de los Jefes, donde los monstruos
 * tardan en volver y se reparten. La gente con la que cuenta en un mapa al que aún no fue es la de ese canal, no la del más vacío.
 */
class ElCanalConMasGenteV366Test {
    private val memoriaDeAntes = Autopiloto.memoria
    private val catalogoDeAntes = Registro.catalogo

    @After fun dejarComoEstaba() { Autopiloto.memoria = memoriaDeAntes; Registro.catalogo = catalogoDeAntes }

    @Test fun `solo en la Guarida de los Jefes los monstruos tardan en volver`() {
        assertTrue(Registro.tardanEnVolver("pay_d03_i"))
        assertTrue(Registro.tardanEnVolver("gef_d01_i@c2"))
        assertTrue(Registro.tardanEnVolver("moc_fild22b.gat"))
        assertFalse(Registro.tardanEnVolver("gef_fild07"))
        assertFalse(Registro.tardanEnVolver("prontera"))
        assertFalse(Registro.tardanEnVolver(""))
    }

    @Test fun `en un mapa sin ver cuenta la gente del canal al que entra`() {
        Autopiloto.memoria = MemoriaDeMapas()
        // 44 jugadores en todo el mapa según el catálogo del servidor (visto en el juego: canales de 19, 9 y 16).
        Registro.catalogo = Catalogo(emptyList(), 0, emptyList(), mapOf("gef_fild07" to 44, "pay_d03_i" to 44), null, null)
        assertEquals("el canal con más gente", 22, Autopiloto.jugadores("gef_fild07"))
        assertEquals("en la Guarida, el más vacío", 9, Autopiloto.jugadores("pay_d03_i"))
        // Lo que ve al elegir canal lo aprende cada regla por su lado (los nombres de mapa, de mentira: lo visto se queda guardado).
        repeat(30) { Autopiloto.alCanal("mapa_de_prueba_366", 21, 60, masGente = true) }
        repeat(30) { Autopiloto.alCanal("guarida_de_prueba_366", 6, 60, masGente = false) }
        assertEquals(16, Autopiloto.jugadores("gef_fild07"))
        assertEquals(5, Autopiloto.jugadores("pay_d03_i"))
        // Y adonde ya fue, lo que vio en su canal.
        assertEquals(21, Autopiloto.jugadores("mapa_de_prueba_366"))
    }
}
