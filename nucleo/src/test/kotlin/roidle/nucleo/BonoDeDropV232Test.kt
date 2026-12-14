package roidle.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** La Goma de Mascar en las salidas a farmear (v1.232). */
class BonoDeDropV232Test {
    private val goma = EnMochila(7, BonoDeDrop.GOMA, 2, 1, 0L, 0)
    private val dos = EnMochila(7, BonoDeDrop.GOMA, 2, 2, 0L, 0)
    private val bencao = EnMochila(8, BonoDeDrop.BENCAO, 2, 1, 0L, 0)
    private val pocion = EnMochila(9, 501, 0, 30, 0L, 0)

    @Test fun usaLaGomaSoloConLaSalidaEnSuMapaYSinBonoPuesto() {
        assertEquals(goma, BonoDeDrop.queUsar(listOf(pocion, goma), emptySet(), quiere = true))
        assertNull("sin salida, no", BonoDeDrop.queUsar(listOf(goma), emptySet(), quiere = false))
        assertNull("con el bono puesto (Goma o Bênção), no", BonoDeDrop.queUsar(listOf(goma), setOf(BonoDeDrop.ESTADO), quiere = true))
        assertNull("la Bênção da Fortuna (cash) no se usa sola", BonoDeDrop.queUsar(listOf(bencao), emptySet(), quiere = true))
        assertNull("sin Goma, nada", BonoDeDrop.queUsar(listOf(pocion), emptySet(), quiere = true))
    }

    @Test fun laUsanLosQuePeganNoElQueSoloApoya() {
        val yo = Luchador.armar(70, Atributos(60, 40, 40, 1, 40, 10), 4000, emptyMap(), emptyList(), DatosDelJuego.delRecurso(), "Knight")
        val q = BonoDeDrop.quienes(listOf(
            PlanDeFarmeo.Integrante("KnightSkuner", yo, "Knight", null, emptyList(), lider = true),
            PlanDeFarmeo.Integrante("SarenixX", yo, "Priest", null, emptyList(), apoyo = true),
            PlanDeFarmeo.Integrante(" Redingo ", yo, "Crusader", null, emptyList(), tanque = true),
        ))
        assertEquals(setOf("knightskuner", "redingo"), q)
    }

    @Test fun esperaElEstadoYNoGastaOtraSiNoLoVe() {
        val u = BonoDeDrop.Uso()
        val lineas = ArrayList<String>()
        val usadas = ArrayList<Int>()
        fun tic(t: Long, bolsa: List<EnMochila>, activos: Set<Int>, quiere: Boolean = true, ok: Boolean = true) =
            u.tic(t, quiere, bolsa, activos, { usadas += it.indice; ok }) { lineas += it }

        // La usa al llegar y espera el estado: mientras tanto no usa otra.
        assertTrue(tic(0, listOf(dos), emptySet()))
        assertTrue(lineas.last(), lineas.last().contains("me quedan 1"))
        assertFalse(tic(5_000, listOf(goma), emptySet()))
        // Aparece el estado: puesto.
        assertFalse(tic(6_000, listOf(goma), setOf(BonoDeDrop.ESTADO)))
        assertEquals(1, u.usadas)
        assertTrue(lineas.last(), lineas.last().contains("bono de drop puesto"))
        // Con el bono puesto, nada; cuando se acaba y la salida sigue, usa la otra.
        assertFalse(tic(60_000, listOf(goma), setOf(BonoDeDrop.ESTADO)))
        assertTrue(tic(1_900_000, listOf(goma), emptySet()))
        assertTrue(lineas.last(), lineas.last().contains("era la única"))
        // Se gastó y el estado no aparece en 15 s: no usa otra en 30 min.
        assertFalse(tic(1_916_000, emptyList(), emptySet()))
        assertTrue(lineas.last(), lineas.last().contains("se gastó y no vi el bono"))
        assertFalse(tic(1_917_000, listOf(goma), emptySet()))
        assertEquals(listOf(7, 7), usadas)
        assertTrue(tic(1_916_000 + BonoDeDrop.PAUSA_MS + 1, listOf(goma), emptySet()))
    }

    @Test fun siElJuegoNoLaUsaLoDiceYEspera() {
        val u = BonoDeDrop.Uso()
        val lineas = ArrayList<String>()
        assertTrue(u.tic(0, true, listOf(dos), emptySet(), { true }) { lineas += it })
        // La Goma sigue en la mochila: el juego no la usó.
        assertFalse(u.tic(16_000, true, listOf(dos), emptySet(), { true }) { lineas += it })
        assertTrue(lineas.last(), lineas.last().contains("el juego no la usó"))
        assertFalse(u.tic(20_000, true, listOf(dos), emptySet(), { true }) { lineas += it })
        // Si no se pudo mandar (no está cazando), no cuenta como usada.
        val v = BonoDeDrop.Uso()
        assertFalse(v.tic(0, true, listOf(dos), emptySet(), { false }) { lineas += it })
        assertTrue(v.tic(1_000, true, listOf(dos), emptySet(), { true }) { lineas += it })
    }
}
