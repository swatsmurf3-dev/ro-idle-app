package roidle.nucleo

import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** v1.185: el equipo de su clase que rinde igual o menos que lo puesto y la build no pide se vende (llenaba la mochila). */
class SobranteTest {
    private val d = DatosDelJuego.delRecurso()
    private val build = d.builds.first { it.id == "cavaleiro-tyr" }.copy(equipoCompleto = listOf(EquipoDeFase("Prueba", 1, 99,
        listOf(PiezaDeBuild(RanuraDeBuild.CALZADO, 2406, emptyList(), "prueba")), emptyList())))
    private val botas = EnMochila(1, 2405, 5, 1, 64L, 0)          // DEF 4, puestas
    private val zapatos = EnMochila(2, 2403, 5, 1, 0L, 0)          // DEF 2, en la mochila

    @Test fun `lo que rinde menos que lo puesto y no es de la build sobra`() {
        assertTrue(Sobrante.es(zapatos, listOf(botas, zapatos), d, build))
        // Otras Botas iguales (no de la build: la build pide las [1]): tampoco ganan nada.
        assertTrue(Sobrante.es(EnMochila(3, 2405, 5, 1, 0L, 0), listOf(botas, EnMochila(3, 2405, 5, 1, 0L, 0)), d, build))
    }

    @Test fun `se guarda lo que rinde mas, lo de la build, lo de una ranura vacia y las armas`() {
        // Con una runa de DEF +3 los Zapatos rinden 5 > 4: se guardan (se los pone la revisión del equipo).
        val conRuna = zapatos.copy(runas = listOf(Runa(20, 3, 2)))
        assertFalse(Sobrante.es(conRuna, listOf(botas, conRuna), d, build))
        // Las Botas [1] son de la build.
        val deLaBuild = EnMochila(4, 2406, 5, 1, 0L, 0)
        assertFalse(Sobrante.es(deLaBuild, listOf(botas, deLaBuild), d, build))
        // Sin nada puesto en el calzado: se pondría.
        assertFalse(Sobrante.es(zapatos, listOf(zapatos), d, build))
        // Un arma nunca (la elige el cálculo de EXP por hora).
        val faca = EnMochila(5, 1201, 5, 1, 0L, 0)
        assertFalse(Sobrante.es(faca, listOf(botas, faca, EnMochila(6, 1201, 5, 1, 2L, 4)), d, build))
        // Lo puesto no se toca.
        assertFalse(Sobrante.es(botas, listOf(botas), d, build))
    }

    @Test fun `le sirve solo lo que alguna de sus clases se puede poner (v1187)`() {
        val sacerdote = listOf("Acolyte", "Priest")
        // Una espada que el Caballero usa y el Sacerdote no: para un Sacerdote es peso muerto (aunque traiga runas buenas).
        val espada = d.objetos.first { it.equipo?.let { e -> e.grupo == "Weapon" && "Knight" in e.clases && "Priest" !in e.clases && "Acolyte" !in e.clases } == true }
        assertFalse(Sobrante.leSirve(espada.equipo, sacerdote))
        assertTrue(Sobrante.leSirve(espada.equipo, listOf("Swordman", "Knight")))
        // Una pieza del Sacerdote le sirve aunque hoy sea Acólito (la usará al cambiar de clase) y aunque pida más nivel.
        val dePriest = d.objetos.first { it.equipo?.let { e -> "Priest" in e.clases && "Acolyte" !in e.clases } == true }
        assertTrue(Sobrante.leSirve(dePriest.equipo, sacerdote))
        assertFalse(Sobrante.leSirve(dePriest.equipo, listOf("Swordman", "Knight")))
        // Sin saber sus clases (o un Aprendiz sin build: no se sabe a qué clase va), sin dato de quién la usa o si no es equipo: se
        // guarda como antes. Un Aprendiz con build sí sabe: la espada de Caballero le sirve si su build va a Caballero.
        assertTrue(Sobrante.leSirve(espada.equipo, emptyList()))
        assertTrue(Sobrante.leSirve(espada.equipo, listOf("Novice")))
        assertFalse(Sobrante.leSirve(espada.equipo, listOf("Novice", "Acolyte", "Priest")))
        assertTrue(Sobrante.leSirve(espada.equipo, listOf("Novice", "Swordman", "Knight")))
        assertTrue(Sobrante.leSirve(espada.equipo!!.copy(clases = emptyList()), sacerdote))
        assertTrue(Sobrante.leSirve(null, sacerdote))
    }

    @Test fun `lo puesto que la clase siguiente no puede usar cuenta como ranura vacia, y los cascos de varias ranuras`() {
        // Una armadura de Aprendiz puesta (la de Espadachín no la usa): la Cota de Malla de la mochila se guarda aunque hoy rinda menos.
        val aprendiz = d.objetos.first { it.equipo?.let { e -> e.donde == 16 && "Novice" in e.clases && "Swordman" !in e.clases } == true }
        val puesta = EnMochila(1, aprendiz.id, 5, 1, 16L, 0)
        val cota = EnMochila(2, 2314, 5, 1, 0L, 0)
        val conDuda = Sobrante.es(cota, listOf(puesta, cota), d, build, listOf("Novice", "Swordman", "Knight"))
        assertFalse(conDuda)
        // Sin build por fases, no se vende nada.
        assertFalse(Sobrante.es(zapatos, listOf(botas, zapatos), d, build.copy(equipoCompleto = emptyList())))
    }
}
