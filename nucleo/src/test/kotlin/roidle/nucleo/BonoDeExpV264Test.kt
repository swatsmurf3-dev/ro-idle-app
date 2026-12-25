package roidle.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Los objetos de EXP, usados donde más EXP dan (v1.264). */
class BonoDeExpV264Test {
    private fun item(indice: Int, id: Int, n: Int = 1) = EnMochila(indice, id, 2, n, 0L, 0)
    private val manual = item(3, BonoDeExp.MANUAL)
    private val dosManuales = item(3, BonoDeExp.MANUAL, 2)
    private val deClase = item(4, BonoDeExp.MANUAL_CLASE)
    private val hora = item(5, BonoDeExp.BONO_HORA)
    private val dano = item(6, BonoDeExp.BONO_DANO)
    private val torta = item(7, 12192)
    private val paqueteUp = item(8, 9000108)
    private val pocion = EnMochila(9, 501, 0, 30, 0L, 0)
    private val MAPA = BonoDeExp.Lugar.MAPA
    private val PLAZA = BonoDeExp.Lugar.PLAZA

    @Test fun soloDondeMasExpDaYSinElBonoPuesto() {
        assertEquals(manual, BonoDeExp.queUsar(listOf(pocion, manual), emptySet(), MAPA, baseSirve = true, claseSirve = true))
        assertNull("fuera del mejor mapa o de la plaza, nada", BonoDeExp.queUsar(listOf(manual), emptySet(), null, true, true))
        assertNull("con el bono de base puesto, otro manual no", BonoDeExp.queUsar(listOf(manual), setOf(923), MAPA, true, false))
        assertNull("en el nivel tope no suma nada", BonoDeExp.queUsar(listOf(manual), emptySet(), MAPA, baseSirve = false, claseSirve = false))
        // El evento de EXP del servidor (CASH_PLUSEXP) y el de votos se suman: no frenan el manual.
        assertEquals(manual, BonoDeExp.queUsar(listOf(manual), setOf(250, 1916, 1920), MAPA, true, true))
    }

    @Test fun laDeUnaHoraSeSumaConLosManuales() {
        // v1.353 (la ficha del juego): +10 % aparte, «cada una con su tiempo». Antes, con un manual puesto no se usaba nunca.
        val bolsa = listOf(manual, hora)
        for (lugar in listOf(PLAZA, MAPA)) {
            assertEquals(manual, BonoDeExp.queUsar(bolsa, emptySet(), lugar, true, true))
            assertEquals(hora, BonoDeExp.queUsar(bolsa, setOf(923), lugar, true, true))
            assertNull(BonoDeExp.queUsar(bolsa, setOf(923, BonoDeExp.ESTADO_HORA), lugar, true, true))
        }
        assertEquals("sirve también solo para la clase", hora, BonoDeExp.queUsar(listOf(hora), setOf(312), PLAZA, false, true))
        assertNull("en los dos topes no suma nada", BonoDeExp.queUsar(listOf(hora), emptySet(), PLAZA, false, false))
    }

    @Test fun elDeClaseSoloSiLaClaseTodaviaSube() {
        assertEquals(deClase, BonoDeExp.queUsar(listOf(deClase), setOf(923), MAPA, baseSirve = true, claseSirve = true))
        assertNull("en el nivel de clase máximo (esperando el cambio), no", BonoDeExp.queUsar(listOf(deClase), setOf(923), MAPA, true, claseSirve = false))
        assertNull("con el de clase puesto, no", BonoDeExp.queUsar(listOf(deClase), setOf(923, 312), MAPA, true, true))
        // Con la base en el tope, el de clase igual sirve.
        assertEquals(deClase, BonoDeExp.queUsar(listOf(manual, deClase), emptySet(), MAPA, baseSirve = false, claseSirve = true))
    }

    @Test fun laComidaYElDeDanoDespuesDeLosManuales() {
        val bolsa = listOf(torta, dano)
        assertEquals(torta, BonoDeExp.queUsar(bolsa, setOf(923), MAPA, true, false))
        assertEquals(dano, BonoDeExp.queUsar(bolsa, setOf(923, 1913), MAPA, true, false))
        assertNull(BonoDeExp.queUsar(bolsa, setOf(923, 1913, 1919), MAPA, true, false))
        assertNull("la comida solo da EXP de base", BonoDeExp.queUsar(listOf(torta), emptySet(), MAPA, baseSirve = false, claseSirve = true))
    }

    @Test fun abreUnPaqueteSoloSiNoHayManualSuelto() {
        assertEquals(paqueteUp, BonoDeExp.queUsar(listOf(paqueteUp), emptySet(), MAPA, true, true))
        assertEquals(manual, BonoDeExp.queUsar(listOf(paqueteUp, manual), emptySet(), MAPA, true, true))
        // Con los dos bonos puestos, el paquete se guarda.
        assertNull(BonoDeExp.queUsar(listOf(paqueteUp), setOf(923, 312), MAPA, true, true))
        // Para el de clase también.
        assertEquals(paqueteUp, BonoDeExp.queUsar(listOf(paqueteUp), setOf(923), MAPA, true, true))
    }

    @Test fun quiereMasExpConUnBonoPuestoOAlgoQueUsar() {
        assertTrue(BonoDeExp.quiereMasExp(listOf(manual), emptySet(), true, false))
        assertTrue("con el bono puesto, que rinda donde más EXP da", BonoDeExp.quiereMasExp(emptyList(), setOf(923), true, false))
        assertFalse("la Bonificación de Daño sola no", BonoDeExp.quiereMasExp(listOf(dano), emptySet(), true, true))
        assertFalse("la de EXP de 1 hora sola (+10 %), tampoco", BonoDeExp.quiereMasExp(listOf(hora), emptySet(), true, true))
        assertTrue("con una comida, sí", BonoDeExp.quiereMasExp(listOf(hora, torta), emptySet(), true, true))
        assertFalse("en el tope, no", BonoDeExp.quiereMasExp(listOf(manual), setOf(923), false, false))
        assertFalse(BonoDeExp.quiereMasExp(listOf(pocion), emptySet(), true, true))
    }

    @Test fun esperaSuBonoYNoGastaOtroSiNoLoVe() {
        val u = BonoDeExp.Uso()
        val lineas = ArrayList<String>()
        val usados = ArrayList<Int>()
        fun tic(t: Long, bolsa: List<EnMochila>, activos: Set<Int>, lugar: BonoDeExp.Lugar? = MAPA) =
            u.tic(t, lugar, "en Campos de Prontera, el que más EXP da", true, false, bolsa, activos, { usados += it.itemId; true }) { lineas += it }

        assertTrue(tic(0, listOf(dosManuales), emptySet()))
        assertTrue(lineas.last(), lineas.last().contains("lo uso en Campos de Prontera") && lineas.last().contains("me quedan 1"))
        // Mientras espera su bono, nada más.
        assertFalse(tic(5_000, listOf(manual), emptySet()))
        assertFalse(tic(6_000, listOf(manual), setOf(923)))
        assertEquals(1, u.usados)
        assertTrue(lineas.last(), lineas.last().contains("bono puesto"))
        // Se acabó el bono y está en otro mapa: no lo usa ahí.
        assertFalse(tic(30_000_000, listOf(manual), emptySet(), lugar = null))
        // De vuelta donde más EXP da: el otro.
        assertTrue(tic(30_001_000, listOf(manual), emptySet()))
        assertTrue(lineas.last(), lineas.last().contains("era el único"))
        // Se gastó y el bono no aparece: no usa otro en 30 min.
        assertFalse(tic(30_017_000, emptyList(), emptySet()))
        assertTrue(lineas.last(), lineas.last().contains("se gastó y no vi su bono"))
        assertFalse(tic(30_018_000, listOf(manual), emptySet()))
        assertEquals(listOf(BonoDeExp.MANUAL, BonoDeExp.MANUAL), usados)
        assertTrue(tic(30_017_000 + BonoDeExp.PAUSA_MS + 1, listOf(manual), emptySet()))
    }

    @Test fun laSegundaVezSinBonoLoDejaSeisHoras() {
        val u = BonoDeExp.Uso()
        val lineas = ArrayList<String>()
        fun tic(t: Long, bolsa: List<EnMochila>) = u.tic(t, MAPA, "aquí", true, false, bolsa, setOf(923), { true }) { lineas += it }
        // La comida de Halloween fuera del evento: se come y no aparece su bono.
        val dos = item(7, 12192, 2)
        assertTrue(tic(0, listOf(dos)))
        assertFalse(tic(16_000, listOf(torta)))
        assertTrue(lineas.last(), lineas.last().contains("en 30 min"))
        assertTrue(tic(16_000 + BonoDeExp.PAUSA_MS + 1, listOf(torta)))
        assertFalse(tic(16_000 + BonoDeExp.PAUSA_MS + 20_000, emptyList()))
        assertTrue(lineas.last(), lineas.last().contains("en 6 h"))
    }

    @Test fun elPaqueteCuentaAbiertoCuandoSaleDeLaMochila() {
        val u = BonoDeExp.Uso()
        val lineas = ArrayList<String>()
        fun tic(t: Long, bolsa: List<EnMochila>) = u.tic(t, MAPA, "aquí", true, true, bolsa, emptySet(), { true }) { lineas += it }
        assertTrue(tic(0, listOf(paqueteUp)))
        assertTrue(lineas.last(), lineas.last().contains("lo abro"))
        assertFalse(tic(2_000, listOf(manual, deClase)))
        assertTrue(lineas.last(), lineas.last().contains("abierto"))
        // Lo que trajo se usa enseguida.
        assertTrue(tic(3_000, listOf(manual, deClase)))
        assertTrue(lineas.last(), lineas.last().startsWith("Manual de experiencia:"))
    }

    @Test fun laBonificacionDeUnaHoraPoneElSuyo() {
        val u = BonoDeExp.Uso()
        val lineas = ArrayList<String>()
        // Los de los manuales no confirman nada; el de Twitch, sí.
        assertTrue(u.tic(0, PLAZA, "en la Plaza de EXP", true, true, listOf(hora), setOf(312), { true }) { lineas += it })
        assertFalse(u.tic(1_000, PLAZA, "en la Plaza de EXP", true, true, emptyList(), setOf(312), { true }) { lineas += it })
        assertEquals(0, u.usados)
        assertFalse(u.tic(2_000, PLAZA, "en la Plaza de EXP", true, true, emptyList(), setOf(312, 1920), { true }) { lineas += it })
        assertEquals(1, u.usados)
        assertTrue(lineas.last(), "+10 %" in lineas.last())
    }

    @Test fun siNoSePudoMandarNoCuenta() {
        val u = BonoDeExp.Uso()
        assertFalse(u.tic(0, MAPA, "aquí", true, false, listOf(manual), emptySet(), { false }) {})
        assertTrue(u.tic(1_000, MAPA, "aquí", true, false, listOf(manual), emptySet(), { true }) {})
    }

    @Test fun `con un bono de EXP el mapa se elige por la EXP`() {
        // Un mapa de zeny (60.000 z/h, 300.000 EXP/h) y uno de EXP (20.000 z/h, 500.000 EXP/h).
        fun zeny(porExp: Boolean) = BonoDeExp.valorDelMapa(60_000.0, 300_000.0, 0.0, 0.0, porExp)
        fun exp(porExp: Boolean) = BonoDeExp.valorDelMapa(20_000.0, 500_000.0, 0.0, 0.0, porExp)
        assertTrue(zeny(false) > exp(false))
        assertTrue(exp(true) > zeny(true))
        // La Jornada cuenta en los dos; el farmeo de la build, solo en lo de siempre.
        assertEquals(510_000.0 + 200.0, BonoDeExp.valorDelMapa(20_000.0, 500_000.0, 10_000.0, 80_000.0, true), 0.001)
        assertEquals(20_000.0 + 59_000.0, BonoDeExp.valorDelMapa(20_000.0, 500_000.0, 10_000.0, 80_000.0, false), 0.001)
    }

    @Test fun `la EXP sirve mientras no esta en el tope`() {
        assertTrue(BonoDeExp.baseSirve(1_000, 50))
        assertFalse(BonoDeExp.baseSirve(0, 99))
        // Sin el dato del servidor, por el nivel.
        assertTrue(BonoDeExp.baseSirve(null, 98))
        assertFalse(BonoDeExp.baseSirve(null, 99))
        assertFalse(BonoDeExp.baseSirve(null, null))
        assertTrue(BonoDeExp.claseSirve(5))
        assertFalse(BonoDeExp.claseSirve(0))
        assertFalse(BonoDeExp.claseSirve(null))
    }
}
