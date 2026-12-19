package roidle.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * La Galleta de jengibre de la Navidad (v1.293, Angel: «Sí, haz la Galleta»): +20 % de EXP de base por 30 min, una a la vez, que la app
 * come donde más EXP da (el bot del juego no la come y su tiempo corre igual), solo hasta el 10-ene.
 */
class GalletaDeJengibreV293Test {
    private fun item(indice: Int, id: Int, n: Int = 1) = EnMochila(indice, id, 2, n, 0L, 0)
    private val galletas = item(10, BonoDeExp.GALLETA, 3)
    private val manual = item(3, BonoDeExp.MANUAL)
    private val dano = item(6, BonoDeExp.BONO_DANO)
    private val pocion = EnMochila(9, 501, 0, 30, 0L, 0)
    private val MAPA = BonoDeExp.Lugar.MAPA
    private val PLAZA = BonoDeExp.Lugar.PLAZA
    /** El 19-dic-2026 a las 12:00 de Brasilia, y el 10-ene-2027 a las 17:00 de Brasilia (todavía se come). */
    private val diciembre = 1_797_692_400_000L
    private val ultimoDia = 1_799_611_200_000L

    @Test fun esLaDeNavidadConSuBono() {
        assertEquals(12232, BonoDeExp.GALLETA)
        assertEquals(setOf(1935), BonoDeExp.estadosDe(BonoDeExp.GALLETA))
        assertEquals("Galleta de jengibre", BonoDeExp.nombre(BonoDeExp.GALLETA))
        assertEquals("+20 % de EXP de base por 30 min", BonoDeExp.efecto(BonoDeExp.GALLETA))
        // Hasta el 10-ene a la medianoche de Brasilia (11-ene, 03:00 UTC), como el canje de la Navidad.
        assertEquals(NatalDeLutie.CANJE_HASTA_MS, BonoDeExp.GALLETA_HASTA_MS)
    }

    @Test fun seComeDondeMasExpDaYSinSuBonoPuesto() {
        assertEquals(galletas, BonoDeExp.queUsar(listOf(pocion, galletas), emptySet(), MAPA, true, false, ahora = diciembre))
        assertEquals(galletas, BonoDeExp.queUsar(listOf(galletas), emptySet(), PLAZA, true, true, ahora = diciembre))
        assertNull("fuera del mejor mapa o de la plaza, no: su tiempo corre igual", BonoDeExp.queUsar(listOf(galletas), emptySet(), null, true, true, ahora = diciembre))
        assertNull("una a la vez: con su bono puesto, otra no", BonoDeExp.queUsar(listOf(galletas), setOf(1935), MAPA, true, false, ahora = diciembre))
        assertNull("solo da EXP de base", BonoDeExp.queUsar(listOf(galletas), emptySet(), MAPA, baseSirve = false, claseSirve = true, ahora = diciembre))
        // La comida de Halloween es otro bono: no la frena.
        assertEquals(galletas, BonoDeExp.queUsar(listOf(galletas), setOf(923, 1913), MAPA, true, false, ahora = diciembre))
    }

    @Test fun despuesDelManualYAntesDeLaBonificacionDeDano() {
        val bolsa = listOf(dano, galletas, manual)
        assertEquals(manual, BonoDeExp.queUsar(bolsa, emptySet(), MAPA, true, false, ahora = diciembre))
        assertEquals(galletas, BonoDeExp.queUsar(bolsa, setOf(923), MAPA, true, false, ahora = diciembre))
        assertEquals(dano, BonoDeExp.queUsar(bolsa, setOf(923, 1935), MAPA, true, false, ahora = diciembre))
        assertNull(BonoDeExp.queUsar(bolsa, setOf(923, 1935, 1919), MAPA, true, false, ahora = diciembre))
    }

    @Test fun soloHastaElDiezDeEnero() {
        assertEquals(galletas, BonoDeExp.queUsar(listOf(galletas), emptySet(), MAPA, true, false, ahora = ultimoDia))
        assertEquals(galletas, BonoDeExp.queUsar(listOf(galletas), emptySet(), MAPA, true, false, ahora = BonoDeExp.GALLETA_HASTA_MS - 1))
        assertNull(BonoDeExp.queUsar(listOf(galletas), emptySet(), MAPA, true, false, ahora = BonoDeExp.GALLETA_HASTA_MS))
        // Pasado el 10-ene ya no lleva al mapa de más EXP; el manual, sí.
        assertTrue(BonoDeExp.quiereMasExp(listOf(galletas), emptySet(), true, false, ahora = ultimoDia))
        assertFalse(BonoDeExp.quiereMasExp(listOf(galletas), emptySet(), true, false, ahora = BonoDeExp.GALLETA_HASTA_MS))
        assertTrue(BonoDeExp.quiereMasExp(listOf(galletas, manual), emptySet(), true, false, ahora = BonoDeExp.GALLETA_HASTA_MS))
    }

    @Test fun conSuBonoPuestoQuiereElMapaDeMasExp() {
        assertTrue(BonoDeExp.quiereMasExp(emptyList(), setOf(1935), true, false, ahora = diciembre))
        assertFalse("en el tope de la EXP de base, no", BonoDeExp.quiereMasExp(emptyList(), setOf(1935), false, true, ahora = diciembre))
        assertFalse(BonoDeExp.quiereMasExp(listOf(galletas), emptySet(), false, false, ahora = diciembre))
    }

    @Test fun laComeYEsperaSuBono() {
        val u = BonoDeExp.Uso()
        val lineas = ArrayList<String>()
        val usados = ArrayList<Int>()
        fun tic(t: Long, bolsa: List<EnMochila>, activos: Set<Int>) =
            u.tic(t, MAPA, "en Campos de Prontera, el que más EXP da", true, false, bolsa, activos, { usados += it.itemId; true }) { lineas += it }
        assertTrue(tic(diciembre, listOf(galletas), setOf(923)))
        assertEquals("Galleta de jengibre: lo uso en Campos de Prontera, el que más EXP da (+20 % de EXP de base por 30 min; me quedan 2).", lineas.last())
        assertFalse(tic(diciembre + 2_000, listOf(item(10, BonoDeExp.GALLETA, 2)), setOf(923, 1935)))
        assertEquals("Galleta de jengibre: bono puesto (+20 % de EXP de base por 30 min).", lineas.last())
        assertEquals(1, u.usados)
        // Mientras dura su bono, no come otra; cuando se acaba, la siguiente.
        assertFalse(tic(diciembre + 600_000, listOf(item(10, BonoDeExp.GALLETA, 2)), setOf(923, 1935)))
        assertTrue(tic(diciembre + 1_800_000, listOf(item(10, BonoDeExp.GALLETA, 2)), setOf(923)))
        assertEquals(listOf(BonoDeExp.GALLETA, BonoDeExp.GALLETA), usados)
        // Pasado el 10-ene, la que quede no se come.
        val v = BonoDeExp.Uso()
        assertFalse(v.tic(BonoDeExp.GALLETA_HASTA_MS, MAPA, "aquí", true, false, listOf(galletas), emptySet(), { true }) { lineas += it })
    }
}
