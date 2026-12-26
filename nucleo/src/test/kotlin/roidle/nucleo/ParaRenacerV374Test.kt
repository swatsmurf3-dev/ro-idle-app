package roidle.nucleo

import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.374 (Angel, por la Malla Mejorada de GrinSluner, Cazador que será Francotirador: «haz que guarde las piezas para cuando renazca»). Lo que
 * es solo para clases trascendidas y le rendirá más que lo que lleva no se vende ([Sobrante.paraRenacer]).
 */
class ParaRenacerV374Test {
    private val d = DatosDelJuego.delRecurso()
    private val cazador = d.builds.first { it.id == "cacador-dex" }
    private val hechicero = d.builds.first { it.id == "bruxo-aoe" }

    @Before @After fun olvidar() = PesosDeRunas.olvidar()

    private companion object {
        const val MALLA = 2390          // Malla Mejorada [1]: cuerpo, Arquero, Cazador, Bardo y Bailarina trascendidos, nivel 75.
        const val UNIFORME_IV = 15031   // Uniforme del Edén IV: cuerpo, todos.
        const val BOTAS_NEGRAS = 2425   // Botas de Cuero Negro: todos los trabajos, trascendidos, nivel 55.
        const val VARITA_LICH = 1624    // Varita de hueso de Lich: bastón, 20 % de MATQ, trascendidos, nivel 70.
        const val SOBREVIVIENTE = 1620  // Báculo de Sobreviviente: 15 % de MATQ, todos los de bastón.
        const val IXION = 1737          // Ala de Ixion: arco del Francotirador, 135 de ATQ.
        const val DAGA = 13038          // Daga de Cazador: del Acosador.
        const val CUERPO = 16L; const val PIES = 64L; const val ARMA = 2L; const val DOS_MANOS = 34L
    }

    private fun en(indice: Int, id: Int, puesto: Long = 0, refino: Int = 0, runas: List<Runa> = emptyList()) = EnMochila(indice, id, 5, 1, puesto, refino, runas = runas)
    private fun guarda(o: EnMochila, mochila: List<EnMochila>, build: Build? = cazador, clases: List<String> = listOf("Hunter")) =
        Sobrante.paraRenacer(o, mochila + o, d, build, clases)
    private val uniforme = en(1, UNIFORME_IV, CUERPO)
    private val conRunas = listOf(Runa(12, 54, 3), Runa(17, 1, 0))

    /** Lo medido para GrinSluner en su captura (como en `QuienSePoneQueV346Test`): detrás del tanque la DEF le vale poco y la recuperación de SP, mucho. */
    private fun medir() = PesosDeRunas.guardar(cazador.id, mapOf("def" to PesosDeRunas.SIN_GOLPES, "spreg%" to 0.3, "atk" to 0.2))

    @Test fun `la Malla Mejorada de GrinSluner se guarda para cuando sea Francotirador`() {
        medir()
        assertEquals("Sniper", guarda(en(2, MALLA, refino = 4, runas = conRunas), listOf(uniforme)))
        assertEquals("Sniper", guarda(en(2, MALLA), emptyList()), "sin nada en el cuerpo")
        // Todavía Arquero, con la misma build: también será Francotirador.
        assertEquals("Sniper", guarda(en(2, MALLA), emptyList(), clases = listOf("Archer", "Hunter")))
    }

    @Test fun `no guarda lo puesto, lo que cualquiera se pone ni lo que no es de su clase`() {
        assertNull(Sobrante.paraRenacer(uniforme, listOf(uniforme), d, cazador, listOf("Hunter")))
        assertNull(guarda(en(2, UNIFORME_IV), emptyList()), "la llevan todos: para eso están las demás reglas")
        assertNull(guarda(en(2, MALLA), emptyList(), hechicero, listOf("Wizard")), "un Hechicero no se la pone nunca")
        assertNull(guarda(en(2, MALLA), emptyList(), build = null), "sin build no sabe qué será")
        assertNull(guarda(en(2, MALLA), emptyList(), clases = emptyList()))
    }

    @Test fun `las clases que no renacen no guardan nada`() {
        val pistolero = d.builds.first { it.camino.lastOrNull() == "Gunslinger" }
        assertNull(guarda(en(2, BOTAS_NEGRAS), emptyList(), pistolero, listOf("Gunslinger")))
        assertEquals("Sniper", guarda(en(2, BOTAS_NEGRAS), emptyList()))
    }

    @Test fun `si lo puesto rinde lo mismo o mas, la vende`() {
        val puesta = en(1, MALLA, CUERPO, refino = 7, runas = conRunas)
        assertNull(guarda(en(2, MALLA, refino = 4), listOf(puesta)))
        assertNull(guarda(en(2, MALLA, refino = 7, runas = conRunas), listOf(puesta)), "otra igual a la puesta")
        assertEquals("Sniper", guarda(en(2, MALLA, refino = 9, runas = conRunas), listOf(puesta)))
    }

    @Test fun `de dos para el mismo lugar guarda solo la mejor`() {
        val buena = en(3, MALLA, refino = 5, runas = conRunas); val peor = en(2, MALLA)
        val mochila = listOf(uniforme, peor, buena)
        assertEquals("Sniper", Sobrante.paraRenacer(buena, mochila, d, cazador, listOf("Hunter")))
        assertNull(Sobrante.paraRenacer(peor, mochila, d, cazador, listOf("Hunter")))
        // Dos idénticas: una.
        val iguales = listOf(uniforme, en(2, MALLA), en(3, MALLA))
        assertEquals(1, iguales.count { Sobrante.paraRenacer(it, iguales, d, cazador, listOf("Hunter")) != null })
    }

    @Test fun `el arma, solo la de su estilo y si pega mas que la que lleva`() {
        // El Gran Hechicero: la Varita de hueso de Lich (20 % de MATQ) contra el Báculo de Sobreviviente (15 %).
        val baculo = en(1, SOBREVIVIENTE, ARMA)
        assertEquals("High_Wizard", guarda(en(2, VARITA_LICH), listOf(baculo), hechicero, listOf("Wizard")))
        assertNull(guarda(en(3, VARITA_LICH), listOf(en(1, VARITA_LICH, ARMA)), hechicero, listOf("Wizard")))
        // El Francotirador: el Ala de Ixion si pega más que su arco; una daga, nunca.
        val arco = d.objetos.first { it.equipo?.armaTipo == "Bow" && it.equipo!!.atk in 60..90 }.id
        assertEquals("Sniper", guarda(en(2, IXION), listOf(en(1, arco, DOS_MANOS))))
        assertNull(guarda(en(2, DAGA), listOf(en(1, arco, DOS_MANOS))))
        assertNull(guarda(en(2, DAGA), emptyList()))
    }

    @Test fun `ya renacido y con poco nivel la sigue guardando`() {
        // Después de renacer nada queda puesto y la malla pide nivel 75; la app sigue usando los nombres de la clase base para vender.
        val mochila = listOf(en(1, UNIFORME_IV), en(4, BOTAS_NEGRAS))
        assertEquals("Sniper", guarda(en(2, MALLA), mochila, clases = listOf("Archer", "Hunter")))
        assertEquals("Sniper", Sobrante.paraRenacer(mochila[1], mochila, d, cazador, listOf("Archer", "Hunter")))
    }

    @Test fun `decide con lo que vale cada bono para el, y sin medir todavia la guarda`() {
        // Sin sus runas rinde menos que el Uniforme del Edén IV (HP +500 y atributos): medido, se vende.
        assertEquals("Sniper", guarda(en(2, MALLA), listOf(uniforme)), "sin medir no se arriesga: vender no tiene vuelta")
        medir()
        assertNull(guarda(en(2, MALLA), listOf(uniforme)))
        assertTrue(guarda(en(2, MALLA, refino = 4, runas = conRunas), listOf(uniforme)) != null)
    }

    @Test fun `en que se convierte cada clase al renacer`() {
        assertEquals("Sniper", Trascendidas.de("Hunter")); assertEquals("High_Wizard", Trascendidas.de("Wizard"))
        assertEquals("Mage_High", Trascendidas.de("Mage")); assertEquals("Sniper", Trascendidas.de("Sniper"))
        assertNull(Trascendidas.de("Gunslinger")); assertNull(Trascendidas.de("Ninja"))
    }
}
