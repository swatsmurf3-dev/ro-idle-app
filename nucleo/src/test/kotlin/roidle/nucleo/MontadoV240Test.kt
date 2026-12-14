package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.240, lo que el motor del juego hace con quien va montado en el Peco Peco (`pc_isriding`): la Maestría en Lanza da 5 por nivel en vez de
 * 4 (battle.cpp:2349-2352, `atkPorNivelMontado`), con lanza al mediano le pega como al grande (status.cpp:4238-4244, `medioComoGrande`) y
 * Blandir Lanza (Brandir Lança) solo sale así (`Requires.State: Riding`). La app lo sabe por el ícono de estado «Riding» (27) que manda
 * el juego. Además, la Velocidad del Taekwon (Corrida): +10 de ATK por nivel sin arma (battle.cpp:2373-2375).
 */
class MontadoV240Test {
    private val d = DatosDelJuego.delRecurso()
    private val t = d.combate!!

    private val lanza = d.objetos.first { it.equipo?.armaTipo == "2hSpear" }.id
    private val espada = d.objetos.first { it.equipo?.armaTipo == "2hSword" }.id

    private fun caballero(arma: Int?, montado: Boolean?): Luchador =
        Luchador.armar(80, Atributos(80, 50, 40, 10, 40, 10), 6000, emptyMap(), listOfNotNull(arma?.let { EnMochila(1, it, 5, 1, 0x02, 0) }), d,
            "Knight", sumarEquipo = true).copy(montado = montado)

    /** Un monstruo de [tamano] sin DEF ni nada raro, para comparar solo el golpe. */
    private fun monstruo(tamano: Int) = d.monstruos.values.first { it.tamano == tamano && !it.jefe && it.def < 10 }

    @Test fun `la Maestria en Lanza da 5 por nivel montado y 4 a pie`() {
        val niveles = mapOf(Maestrias.MAESTRIA_LANZA to 10)
        assertEquals(50, Maestrias.atkDeArma("2hSpear", niveles, "Knight", montado = true))
        assertEquals(40, Maestrias.atkDeArma("2hSpear", niveles, "Knight"))
        val montado = Maestrias.aplicar(caballero(lanza, true), niveles, emptySet())
        val aPie = Maestrias.aplicar(caballero(lanza, false), niveles, emptySet())
        val sinSaber = Maestrias.aplicar(caballero(lanza, null), niveles, emptySet())
        assertEquals(aPie.atkMaestria + 10, montado.atkMaestria)
        assertEquals(aPie.atkMaestria, sinSaber.atkMaestria)
        assertTrue("Maestría en Lanza (montado) +50 ATK" in montado.notasHabilidades, montado.notasHabilidades.toString())
        assertEquals(50, montado.atkMaestriaArma)
    }

    @Test fun `montado con lanza al mediano le pega como al grande`() {
        val mediano = monstruo(1)
        val grande = monstruo(2)
        assertEquals(75, t.tamano("2hSpear", 1))
        assertEquals(1.0, MotorDeCaza.castigoDeTamano(caballero(lanza, true), mediano, t), 1e-9)
        assertEquals(0.75, MotorDeCaza.castigoDeTamano(caballero(lanza, false), mediano, t), 1e-9)
        assertEquals(0.75, MotorDeCaza.castigoDeTamano(caballero(lanza, null), mediano, t), 1e-9)
        assertEquals(1.0, MotorDeCaza.castigoDeTamano(caballero(lanza, true), grande, t), 1e-9)
        // Con espada, montado no cambia nada.
        val conEspada = caballero(espada, true)
        assertFalse(conEspada.medioComoGrande)
        assertEquals(t.tamano("2hSword", 1) / 100.0, MotorDeCaza.castigoDeTamano(conEspada, mediano, t), 1e-9)
        // El golpe contra el mediano sube.
        assertTrue(MotorDeCaza.golpe(caballero(lanza, true), mediano, t) > MotorDeCaza.golpe(caballero(lanza, false), mediano, t))
        assertTrue("montado con lanza: al mediano como al grande" in Maestrias.aplicar(caballero(lanza, true), emptyMap(), emptySet()).notasHabilidades)
    }

    @Test fun `Blandir Lanza solo cuenta montado o sin saberlo`() {
        val brandir = d.habilidad(Maestrias.BRANDIR_LANZA, 10, "Blandir Lanza", "KN_BRANDISHSPEAR")!!
        assertTrue(EstrategiaDeHabilidades.compatible(caballero(lanza, true), brandir))
        assertTrue(EstrategiaDeHabilidades.compatible(caballero(lanza, null), brandir))
        assertFalse(EstrategiaDeHabilidades.compatible(caballero(lanza, false), brandir))
        assertFalse(EstrategiaDeHabilidades.utilizable(caballero(lanza, false), brandir, 500))
        // Las otras de lanza siguen igual a pie.
        val perforar = d.habilidad(56, 10, "Perfurar", "KN_PIERCE")!!
        assertTrue(EstrategiaDeHabilidades.compatible(caballero(lanza, false), perforar))
        // Y se avisa si el bot la tiene y no va montado.
        val notas = Maestrias.aplicar(caballero(lanza, false), mapOf(Maestrias.BRANDIR_LANZA to 10), setOf(Maestrias.BRANDIR_LANZA)).notasHabilidades
        assertTrue("Blandir Lanza: solo sale montado en el Peco Peco" in notas, notas.toString())
    }

    @Test fun `la Velocidad del Taekwon suma 10 por nivel sin arma`() {
        assertEquals(100, Maestrias.atkDeArma("Fist", mapOf(Maestrias.CORRER to 10)))
        assertEquals(0, Maestrias.atkDeArma("Knuckle", mapOf(Maestrias.CORRER to 10)))
        val taekwon = Luchador.armar(60, Atributos(60, 60, 30, 10, 30, 10), 3000, emptyMap(), emptyList(), d, "Taekwon", sumarEquipo = true)
        assertEquals("Fist", taekwon.armaTipo)
        val conCorrer = Maestrias.aplicar(taekwon, mapOf(Maestrias.CORRER to 10), emptySet())
        assertEquals(taekwon.atkMaestria + 100, conCorrer.atkMaestria)
        assertTrue("Velocidad +100 ATK" in conCorrer.notasHabilidades, conCorrer.notasHabilidades.toString())
        assertEquals(10, conCorrer.nivelesPasivos[Maestrias.CORRER])
    }
}
