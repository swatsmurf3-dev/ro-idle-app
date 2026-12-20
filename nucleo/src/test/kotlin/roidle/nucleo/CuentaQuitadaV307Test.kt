package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * v1.307 (revisión de errores): al quitar una cuenta de la app, su lugar quedaba en su grupo y de líder elegido. La próxima cuenta que agregabas
 * caía en ese lugar libre y llevaba el grupo (y, si era el primero, la app con el autopiloto completo) sin que la eligieras. Ahora el lugar
 * queda fuera de los grupos y sin líder ([TusGrupos.Reparto.sinCuenta]); la app lo hace al quitarla y al agregar otra en su lugar
 * ([roidle.app.TusCuentas]).
 */
class CuentaQuitadaV307Test {
    private val S = TusGrupos.SOLA
    private val A = TusGrupos.APAGADA

    /** Lo que hace la app al agregar una cuenta en el lugar libre [l]: la pone en su primer grupo con cuentas. */
    private fun agregar(r: TusGrupos.Reparto, l: Int, antes: List<Int>): TusGrupos.Reparto {
        val n = (1..TusGrupos.GRUPOS).firstOrNull { r.miembros(it, antes).isNotEmpty() } ?: r.existentes(antes).firstOrNull() ?: 1
        return r.conLugar(l, n)
    }

    @Test fun `la cuenta que agregas en el lugar de la que quitaste no lleva el grupo`() {
        // Arkan, Bruma y Vesper en el Grupo 1, lo lleva Vesper (elegida). Quitas a Vesper y agregas a Lumen: cae en su lugar (el 2).
        val r = TusGrupos.Reparto(listOf(1, 1, 1, S, A, A)).conLider(2)
        val sin = r.sinCuenta(2)
        assertEquals(S, sin.lugar(2))
        assertEquals(-1, sin.grupo(1).lider)
        assertEquals(0, sin.lider(1, listOf(0, 1)))
        val conLumen = agregar(sin, 2, listOf(0, 1))
        assertEquals(listOf(0, 1, 2), conLumen.miembros(1, listOf(0, 1, 2)))
        assertEquals(0, conLumen.lider(1, listOf(0, 1, 2)), "Lumen entra al grupo, pero lo sigue llevando Arkan")
        assertEquals(0, TusGrupos.conductora(conLumen, listOf(0, 1, 2)))
        // Antes (sin quitarle lo suyo al lugar), Lumen quedaba de líder elegido.
        assertEquals(2, agregar(r, 2, listOf(0, 1)).lider(1, listOf(0, 1, 2)))
    }

    @Test fun `quitas la del primer lugar - la que lleva pasa ahí y la nueva no le quita el grupo`() {
        // Arkan (lugar 0) lleva el Grupo 1 con Bruma y Vesper. Lo quitas: lo lleva Bruma, que la app pone en el lugar 0 al conectar
        // (TusGrupos.intercambiar); la cuenta nueva cae en el lugar 1, el que quedó libre.
        val r = TusGrupos.Reparto(listOf(1, 1, 1, S, A, A)).conLider(0)
        val sin = r.sinCuenta(0)
        assertEquals(1, TusGrupos.conductora(sin, listOf(1, 2)))
        val movida = TusGrupos.intercambiar(sin, 0, 1)
        assertEquals(0, TusGrupos.conductora(movida, listOf(0, 2)))
        val conLumen = agregar(movida, 1, listOf(0, 2))
        assertEquals(0, conLumen.lider(1, listOf(0, 1, 2)), "la sigue llevando Bruma, ya en el lugar 0")
        // Antes, el líder elegido (el lugar 0) pasaba con el cambio al lugar libre y la nueva lo heredaba.
        val antes = agregar(TusGrupos.intercambiar(r, 0, 1), 1, listOf(0, 2))
        assertEquals(1, antes.lider(1, listOf(0, 1, 2)))
    }

    @Test fun `los otros grupos siguen igual - su líder, su nombre y sus reglas`() {
        // Arkan y Bruma en el Grupo 1 (lo lleva Bruma); Vesper y Lumen en «Los de Geffen» (lo lleva Lumen, sin bolsa común).
        val r = TusGrupos.Reparto(listOf(1, 1, 2, 2, A, A)).conLider(1)
            .conEdicion(2, "Los de Geffen", listOf(2, 3), 3, expRepartida = true, botinComun = false, cuentas = listOf(0, 1, 2, 3))
        val sin = r.sinCuenta(2)
        assertEquals(listOf(1, 1, S, 2, A, A), sin.completos())
        assertEquals(1, sin.grupo(1).lider)
        assertEquals(3, sin.grupo(2).lider)
        assertEquals("Los de Geffen", sin.grupo(2).nombre)
        assertEquals(false, sin.grupo(2).botinComun)
        assertEquals(listOf(1, 2), sin.existentes(listOf(0, 1, 3)))
    }

    @Test fun `el grupo que creaste sigue aunque quites su única cuenta`() {
        val r = TusGrupos.Reparto(listOf(1, 1, S, S, A, A))
            .conEdicion(2, "Los de Geffen", listOf(2), null, expRepartida = true, botinComun = true, cuentas = listOf(0, 1, 2))
        val sin = r.sinCuenta(2)
        assertTrue(sin.grupo(2).creado)
        assertEquals(listOf(1, 2), sin.existentes(listOf(0, 1)))
    }

    @Test fun `un grupo de antes de la v1301 que quedó sin cuentas no vuelve al agregar otra`() {
        // Arkan en el Grupo 1 y Bruma sola en el Grupo 2, guardados antes de que los grupos quedaran «creados». Quitas a Bruma: el Grupo 2
        // ya no está. La cuenta nueva cae en su lugar (el 1) y va con Arkan; antes, el Grupo 2 volvía a aparecer, vacío.
        val r = TusGrupos.Reparto(listOf(1, 2, S, S, A, A))
        val sin = r.sinCuenta(1)
        assertEquals(listOf(1), sin.existentes(listOf(0)))
        assertEquals(listOf(1), agregar(sin, 1, listOf(0)).existentes(listOf(0, 1)))
        assertEquals(listOf(1, 2), agregar(r, 1, listOf(0)).existentes(listOf(0, 1)))
    }

    @Test fun `un lugar que no existe no cambia nada`() {
        val r = TusGrupos.Reparto(listOf(1, 1, S, S, A, A)).conLider(1)
        assertSame(r, r.sinCuenta(-1))
        assertSame(r, r.sinCuenta(TusGrupos.CUENTAS))
    }
}
