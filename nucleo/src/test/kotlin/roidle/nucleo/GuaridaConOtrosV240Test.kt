package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.240: en la Guarida de los Jefes, los monstruos que vuelven son para todos los que cazan en el canal. El tope de abates por hora de
 * la v1.238 (los monstruos × 3600 / (15 min + segundos por abate)) suponía que cazabas solo; con otros jugadores se reparte: te toca uno
 * de cada 1 + los otros (a ti o a tu grupo).
 */
class GuaridaConOtrosV240Test {
    private val d = DatosDelJuego.delRecurso()

    @After fun sinJugadores() { MotorDeCaza.jugadoresDe = null }

    private fun pieza(i: Int, id: Int, donde: Long) = EnMochila(i, id, if (donde == 2L) 4 else 5, 1, donde, 4, emptyList())
    private val knight = Luchador.armar(94, Atributos(99, 30, 70, 1, 50, 1), HpDeClase.estimar("Knight", 94, 70).toInt(), emptyMap(),
        listOf(pieza(1, 1463, 0x02L), pieza(2, 2316, 0x10L), pieza(3, 2505, 0x04L)), d, "Knight")

    /** En la Guarida I, solo la Creamy, el Mastering, el Eclipse y la Libélula (2 de cada uno: 8). */
    private val guaridaI = "pay_d03_i"
    private val soloCuatro = d.mapas.getValue(guaridaI).spawn.map { it.first }.toSet() - setOf(1018, 1090, 1093, 1091)

    @Test fun `el tope se reparte con los del canal`() {
        val solo = MotorDeCaza.conReaparicion(360.0, 900, 28.0)
        assertEquals(28 * 3600.0 / 910, solo, 1e-9)
        // Con 3 más en el canal, una cuarta parte: unos 28 por hora en vez de 111.
        assertEquals(solo / 4, MotorDeCaza.conReaparicion(360.0, 900, 28.0, otros = 3), 1e-9)
        // Si de todos modos mata menos de lo que le toca, nada cambia.
        assertEquals(5.0, MotorDeCaza.conReaparicion(5.0, 900, 28.0, otros = 3), 1e-9)
        // Donde vuelven enseguida (el respawn de siempre), los demás solo alargan la búsqueda: no hay tope que repartir.
        assertEquals(360.0, MotorDeCaza.conReaparicion(360.0, 0, 28.0, otros = 3), 1e-9)
        assertEquals(solo, MotorDeCaza.conReaparicion(360.0, 900, 28.0, otros = -2), 1e-9)
    }

    @Test fun `el motor reparte con los del canal y lo dice`() {
        val solo = assertNotNull(MotorDeCaza.rendimiento(guaridaI, knight, d, null, soloCuatro, corregir = false))
        assertTrue(solo.notas.none { "en tu canal" in it }, solo.notas.toString())
        MotorDeCaza.jugadoresDe = { if (it == guaridaI) 3 else 0 }
        val conTres = assertNotNull(MotorDeCaza.rendimiento(guaridaI, knight, d, null, soloCuatro, corregir = false))
        println("Guarida I, Caballero 94: solo %.1f abates por hora; con 3 más en el canal, %.1f".format(solo.abatesHora, conTres.abatesHora))
        // Una cuarta parte (algo menos: con más gente también se tarda un poco más en encontrar al siguiente).
        assertTrue(conTres.abatesHora <= solo.abatesHora / 4 + 1e-9 && conTres.abatesHora > solo.abatesHora / 4 * 0.95,
            "${conTres.abatesHora} de ${solo.abatesHora}")
        assertTrue(conTres.segEspera > solo.segEspera)
        assertTrue(conTres.notas.any { "Con 3 jugadores más en tu canal, te toca uno de cada 4 de los que vuelven." in it }, conTres.notas.toString())
        // Con uno solo más, en singular.
        MotorDeCaza.jugadoresDe = { 1 }
        val conUno = assertNotNull(MotorDeCaza.rendimiento(guaridaI, knight, d, null, soloCuatro, corregir = false))
        assertTrue(conUno.notas.any { "Con 1 jugador más en tu canal, te toca uno de cada 2 de los que vuelven." in it }, conUno.notas.toString())
        // En el campo de siempre no hay tope: los demás solo alargan un poco la búsqueda.
        MotorDeCaza.jugadoresDe = null
        val campo = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", knight, d, null, corregir = false))
        MotorDeCaza.jugadoresDe = { 3 }
        val campoConTres = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", knight, d, null, corregir = false))
        assertTrue(campoConTres.abatesHora > campo.abatesHora * 0.95, "${campoConTres.abatesHora} de ${campo.abatesHora}")
    }

    @Test fun `al grupo le toca su parte`() {
        val dos = listOf(CazaEnGrupo.Miembro("A", knight, tanque = true), CazaEnGrupo.Miembro("B", knight))
        val solos = assertNotNull(CazaEnGrupo.rendimiento(guaridaI, dos, d, null, expRepartida = true, evitar = soloCuatro))
        MotorDeCaza.jugadoresDe = { 3 }
        val conTres = assertNotNull(CazaEnGrupo.rendimiento(guaridaI, dos, d, null, expRepartida = true, evitar = soloCuatro))
        // 8 monstruos que vuelven a los 15 min: el grupo, como mucho 32 por hora; con 3 más en el canal, 8.
        assertTrue(solos.abatesHora < 32.0 && conTres.abatesHora < 8.0, "${conTres.abatesHora} de ${solos.abatesHora}")
        assertTrue(conTres.abatesHora > solos.abatesHora / 4 * 0.95, "${conTres.abatesHora} de ${solos.abatesHora}")
    }
}
