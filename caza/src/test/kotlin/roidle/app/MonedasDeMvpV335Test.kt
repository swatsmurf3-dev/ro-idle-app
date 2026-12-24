package roidle.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.AlmacenesEnArchivos
import roidle.nucleo.SalaDeMvp

/**
 * v1.335 (Angel: «que usen las monedas y seleccionen el mvp»): el interruptor «Usar las Monedas de MVP», lo que cada personaje recuerda de
 * la Sala de MVP y el registro, en lo guardado de la caza.
 */
class MonedasDeMvpV335Test {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun `usar las monedas viene encendido, se apaga para todos o para un personaje y queda guardado`() {
        val c = AlmacenesEnArchivos(tmp.root)
        assertTrue("monedas" in LoQueHaceLaApp.CLAVES)
        // Va justo después de las plazas, como en la pantalla.
        assertEquals(LoQueHaceLaApp.CLAVES.indexOf("pracas") + 1, LoQueHaceLaApp.CLAVES.indexOf("monedas"))
        assertTrue(LoQueHaceLaApp.encendida(c, "monedas"))
        assertTrue(Preferencias.haceSolo(c, "monedas", "Eva"))
        LoQueHaceLaApp.cambiar(c, "monedas", false)
        val otraVez = AlmacenesEnArchivos(tmp.root)
        assertFalse(Preferencias.usarMonedas(otraVez))
        assertFalse(Preferencias.haceSolo(otraVez, "monedas", "Eva"))
        // Lo demás no se tocó.
        assertTrue(LoQueHaceLaApp.encendida(otraVez, "pracas"))
    }

    @Test fun `lo que le paso con cada MVP es de cada personaje y queda guardado`() {
        val c = AlmacenesEnArchivos(tmp.root)
        assertTrue(Preferencias.salaDeMvp(c, "Eva").vacia)
        val m = SalaDeMvp.Memoria()
        m.anotar(1115, SalaDeMvp.Memoria.Paso("MUERTE", 72, 240, 5L, 90_000.0, "Eddga"))
        Preferencias.guardarSalaDeMvp(c, "Eva", m)
        val otraVez = AlmacenesEnArchivos(tmp.root)
        assertEquals("ya la mató en la Sala con nivel 72; vuelve a intentarlo desde el 77", Preferencias.salaDeMvp(otraVez, "eva").motivo(1115, 73))
        assertNull(Preferencias.salaDeMvp(otraVez, "eva").motivo(1115, 77))
        // Otro personaje no hereda eso.
        assertTrue(Preferencias.salaDeMvp(otraVez, "Ana").vacia)
    }

    @Test fun `las lineas de la Sala de MVP son de las monedas y las de la plaza siguen siendo de las plazas`() {
        assertEquals(Triple("monedas", "Eva", "Elijo a Eddga («Eddga»): es el más fácil para mí."),
            Registro.automatismoDe("[Eva] Sala de MVP: elijo a Eddga («Eddga»): es el más fácil para mí."))
        assertEquals("monedas", Registro.automatismoDe("Sala de MVP: vencí a Eddga en 6 min 20 s. Vuelvo a cazar a pay_fild04.")?.first)
        assertEquals("pracas", Registro.automatismoDe("Plaza de MVP: adentro (praca_mvp).")?.first)
    }

    @Test fun `la explicacion dice lo que nunca hace`() {
        val t = LoQueHaceLaApp.EXPLICA_MONEDAS
        assertTrue(t, "Moneda de MVP" in t && "su nivel (70," in t)
        assertTrue(t, "si el menú no lo ofrece, cancela y la moneda queda" in t)
        assertTrue(t, "nunca paga el millón de zeny por revivir" in t)
        assertTrue(t, "nunca compra monedas" in t)
    }
}
