package roidle.nucleo

import org.junit.Test
import roidle.nucleo.ApoyoAtrasado.Arriba
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.314 (Angel: «cree un personaje nuevo y de acompañante le puse al bardo nivel 60, son 60 de diferencia de niveles Pero el objetivo es que
 * lo apoye (sin experiencia compartida, que el más nuevo mate y gane exp) hasta tener su nivel»). El Bardo salía del grupo y cazaba a su
 * nivel: desde la v1.200 todo acompañante a más de 30 niveles por encima de quien lleva el grupo sale (pensado para la principal renacida: los
 * altos matan todo en los mapas de nivel 1 y ella casi no sube). El que solo apoya no mata, y sin reparto la EXP entera es de quien da el
 * golpe final («Quem abate, leva», dice el juego): ahora se queda apoyando ([ApoyoAtrasado.arriba]). Sale igual si con él adentro los demás
 * dejan de repartir la EXP.
 */
class ApoyoDesdeArribaV314Test {
    @Test fun `el Bardo de 60 que solo apoya se queda con el personaje nuevo`() {
        // La EXP para quien mata, como lo quiere Angel.
        assertEquals(Arriba.APOYA, ApoyoAtrasado.arriba(Arriba.NO, soloApoya = true, expRepartida = false, nivel = 60, principal = 1, delGrupo = listOf(1)))
        // Con la EXP repartida (la de la app al crear el grupo) tampoco hay reparto que cortar: con 59 niveles el juego no la reparte.
        assertEquals(Arriba.APOYA, ApoyoAtrasado.arriba(Arriba.NO, true, true, 60, 1, listOf(1)))
        // El que ya había salido (antes de esta versión, o hasta que le marcas «Solo apoyo») vuelve con el grupo.
        assertEquals(Arriba.APOYA, ApoyoAtrasado.arriba(Arriba.SALE, true, false, 60, 1, listOf(1)))
        // Y sigue apoyando mientras sube el nuevo, hasta quedar a 14 o menos: ahí va con el grupo como cualquiera.
        assertEquals(Arriba.APOYA, ApoyoAtrasado.arriba(Arriba.APOYA, true, false, 60, 45, listOf(45)))
        assertEquals(Arriba.NO, ApoyoAtrasado.arriba(Arriba.APOYA, true, false, 60, 46, listOf(46)))
    }

    @Test fun `el que mata sale como antes`() {
        assertEquals(Arriba.SALE, ApoyoAtrasado.arriba(Arriba.NO, soloApoya = false, expRepartida = false, nivel = 60, principal = 1, delGrupo = listOf(1)))
        assertEquals(Arriba.SALE, ApoyoAtrasado.arriba(Arriba.SALE, false, true, 60, 45, listOf(45)))   // 15 por encima: sigue aparte
        assertEquals(Arriba.NO, ApoyoAtrasado.arriba(Arriba.SALE, false, true, 60, 46, listOf(46)))     // 14: vuelve
        assertEquals(Arriba.NO, ApoyoAtrasado.arriba(Arriba.NO, false, true, 60, 30, listOf(30)))       // 30: con el grupo
        // Si deja de solo apoyar (le quitaste «Solo apoyo» y ataca), sale.
        assertEquals(Arriba.SALE, ApoyoAtrasado.arriba(Arriba.APOYA, false, false, 60, 20, listOf(20)))
    }

    @Test fun `sale igual si con él adentro los demás dejan de repartir la EXP`() {
        // La principal en 1 y otro de los tuyos en 5, con la EXP repartida: se la reparten (4 ≤ 15); con el Bardo de 60 adentro, no.
        assertTrue(ApoyoAtrasado.cortaElReparto(expRepartida = true, delGrupo = listOf(1, 5)))
        assertEquals(Arriba.SALE, ApoyoAtrasado.arriba(Arriba.NO, true, true, 60, 1, listOf(1, 5)))
        assertEquals(Arriba.SALE, ApoyoAtrasado.arriba(Arriba.APOYA, true, true, 60, 1, listOf(1, 5)))
        // Sin la EXP repartida, con los demás a más de 15 entre ellos o con la principal sola, no hay reparto que cortar: se queda.
        assertFalse(ApoyoAtrasado.cortaElReparto(false, listOf(1, 5)))
        assertFalse(ApoyoAtrasado.cortaElReparto(true, listOf(1, 20)))
        assertFalse(ApoyoAtrasado.cortaElReparto(true, listOf(1)))
        assertEquals(Arriba.APOYA, ApoyoAtrasado.arriba(Arriba.NO, true, false, 60, 1, listOf(1, 5)))
        assertEquals(Arriba.APOYA, ApoyoAtrasado.arriba(Arriba.SALE, true, true, 60, 1, listOf(1, 20)))
    }

    @Test fun `sin saber todavía su papel sigue con el grupo, como estaba`() {
        // Al conectarse (sin papel todavía) o con quien lleva el grupo en su plaza (los papeles se reparten sin ella), no se sabe si mata.
        assertEquals(Arriba.ESPERA, ApoyoAtrasado.arriba(Arriba.NO, soloApoya = null, expRepartida = false, nivel = 60, principal = 1, delGrupo = listOf(1)))
        assertEquals(Arriba.ESPERA, ApoyoAtrasado.arriba(Arriba.ESPERA, null, false, 60, 1, listOf(1)))
        assertEquals(Arriba.APOYA, ApoyoAtrasado.arriba(Arriba.APOYA, null, false, 60, 1, listOf(1)))
        assertEquals(Arriba.SALE, ApoyoAtrasado.arriba(Arriba.SALE, null, false, 60, 1, listOf(1)))
        // Al saberse, se queda apoyando o sale.
        assertEquals(Arriba.APOYA, ApoyoAtrasado.arriba(Arriba.ESPERA, true, false, 60, 1, listOf(1)))
        assertEquals(Arriba.SALE, ApoyoAtrasado.arriba(Arriba.ESPERA, false, false, 60, 1, listOf(1)))
        // Con un reparto que cortar sale ya, mate o no.
        assertEquals(Arriba.SALE, ApoyoAtrasado.arriba(Arriba.NO, null, true, 60, 1, listOf(1, 5)))
    }

    @Test fun `el que apoya desde arriba no cuenta para el reparto de los demás`() {
        // Otro de los tuyos en 1, con la principal: sin el Bardo queda a 0 del más alto; con él contado quedaba a 59 y salía a cazar aparte.
        val delGrupo = ApoyoAtrasado.nivelesDelReparto(1, listOf(ApoyoAtrasado.Otro(60, muyArriba = true)))
        assertEquals(listOf(1), delGrupo)
        assertFalse(ApoyoAtrasado.atrasado(estaba = false, apoyoPuro = false, nivel = 1, delGrupo = delGrupo))
        assertTrue(ApoyoAtrasado.atrasado(false, false, 1, listOf(1, 60)))
    }

    @Test fun `su tarjeta ya no dice que quien lleva el grupo renació`() {
        // Va muy abajo porque renació o porque es nuevo, como el personaje de Angel.
        assertEquals("a su nivel: quien lleva el grupo va muy abajo", ApoyoAtrasado.Aparte.ADELANTADO.mapa)
        assertEquals("Caza a su nivel", ApoyoAtrasado.Aparte.ADELANTADO.estado)
    }
}
