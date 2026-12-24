package roidle.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.281: lo que hace solo, elegido para cada personaje (Angel: «Aunque la principal esté en la app, necesito poder seleccionar entre cada uno
 * que haga automáticamente»). El interruptor de Ajustes es de todos; en la ficha de cada uno se apaga solo para él.
 */
class LoQueHaceCadaUnoV281Test {
    @Test fun loHaceConElGeneralEncendidoYElSuyoTambien() {
        assertTrue(LoQueHaceCadaUno.hace(true, emptySet(), "pase"))
        assertFalse(LoQueHaceCadaUno.hace(true, setOf("pase"), "pase"))
        // Apagado en Ajustes, nadie: aunque en su ficha no lo hayas apagado.
        assertFalse(LoQueHaceCadaUno.hace(false, emptySet(), "pase"))
        // Lo que le apagaste a él no toca lo demás.
        assertTrue(LoQueHaceCadaUno.hace(true, setOf("pase"), "cartas"))
    }

    @Test fun seApagaYSeEnciendePorNombreSinMayusculasNiEspacios() {
        var m = LoQueHaceCadaUno.cambiar(emptyMap(), " SarenixX ", "pase", hacer = false)
        assertEquals(mapOf("sarenixx" to setOf("pase")), m)
        m = LoQueHaceCadaUno.cambiar(m, "sarenixx", "cartas", hacer = false)
        assertEquals(setOf("pase", "cartas"), m["sarenixx"])
        // Encender de nuevo lo último que tenía apagado lo saca de la lista.
        m = LoQueHaceCadaUno.cambiar(m, "SARENIXX", "pase", hacer = true)
        m = LoQueHaceCadaUno.cambiar(m, "SarenixX", "cartas", hacer = true)
        assertTrue(m.isEmpty())
    }

    @Test fun sinNombreOConUnaParteQueNoEsDeCadaUnoNoCambia() {
        val m = mapOf("redingo" to setOf("pase"))
        assertEquals(m, LoQueHaceCadaUno.cambiar(m, "  ", "pase", hacer = false))
        // La Torre sin Fin sube con los 4 o no sube: no se elige por personaje.
        assertEquals(m, LoQueHaceCadaUno.cambiar(m, "Redingo", "torre", hacer = false))
        assertFalse(LoQueHaceCadaUno.esDeCadaUno("torre"))
        assertTrue(LoQueHaceCadaUno.PARTES.all { LoQueHaceCadaUno.esDeCadaUno(it.clave) })
    }

    @Test fun seGuardaYSeLee() {
        val m = mapOf("redingo" to setOf("pase", "misiones"), "bruma" to setOf("armazem"))
        assertEquals(m, LoQueHaceCadaUno.leer(LoQueHaceCadaUno.escribir(m)))
        // Lo que no se entiende (de otra versión o roto), nada: lo hacen todos.
        assertTrue(LoQueHaceCadaUno.leer("{roto").isEmpty())
        assertTrue(LoQueHaceCadaUno.leer(null).isEmpty())
        assertEquals(mapOf("ana" to setOf("pase")), LoQueHaceCadaUno.leer("""{"Ana":["pase","torre","otra"],"Bruma":["torre"]}"""))
    }

    @Test fun losInterruptoresDeCadaUnoSonLosDeAjustesMenosLaTorre() {
        // En el orden de Ajustes › Lo que hace solo, con sus nombres (el aviso y el registro los citan).
        // v1.335: el de las Monedas de MVP, por personaje (cada uno usa las suyas).
        assertEquals(listOf("equipo", "farmeo", "pase", "cartas", "misiones", "pracas", "monedas", "armazem", "culinaria", "velocidad", "montura",
            "album", "codex"),
            LoQueHaceCadaUno.PARTES.map { it.clave })
        assertEquals("Usar las plazas de EXP y Zeny", LoQueHaceCadaUno.texto("pracas"))
        assertEquals("Subirse al Peco Peco", LoQueHaceCadaUno.texto("montura"))
        assertFalse(LoQueHaceCadaUno.esDeCadaUno("torre"))
        assertTrue(LoQueHaceCadaUno.esDeCadaUno("misiones"))
    }

    @Test fun aQuienesSeLesApagoParaDecirloEnAjustes() {
        val m = mapOf("redingo" to setOf("pase"), "bruma" to setOf("pase", "cartas"))
        assertEquals(listOf("Redingo", "Bruma"), LoQueHaceCadaUno.sinEsto(m, "pase", listOf("Redingo", "Bruma", "SarenixX", "")))
        assertEquals(listOf("Bruma"), LoQueHaceCadaUno.sinEsto(m, "cartas", listOf("Redingo", "Bruma")))
    }

    @Test fun conElFarmeoApagadoEnSuFichaSusPiezasNoCuentan() {
        // El Caballero de PlanDeFarmeoTest: nivel 70, sin calzado (las Sandálias[1] de su build caen de los Koko).
        val d = DatosDelJuego.delRecurso()
        fun pieza(i: Int, id: Int, donde: Long) = EnMochila(i, id, if (donde == 2L) 4 else 5, 1, donde, 4)
        val eq = listOf(pieza(1, 1463, 0x02L), pieza(2, 2316, 0x10L), pieza(3, 2505, 0x04L))
        val yo = Luchador.armar(70, Atributos(79, 9, 48, 1, 31, 1), HpDeClase.estimar("Knight", 70, 48).toInt(), emptyMap(), eq, d, "Knight")
        val build = Build("knight", "knight", listOf("Knight"), "", emptyList(), emptyList(),
            equipoCompleto = listOf(EquipoDeFase("prueba", 60, 80, listOf(PiezaDeBuild(RanuraDeBuild.CALZADO, 2402, emptyList(), "")), emptyList())))
        val busca = PlanDeFarmeo.Integrante("KnightSkuner", yo, "Knight", build, eq)
        assertEquals(listOf(2402), PlanDeFarmeo.piezas(busca, d).map { it.itemId })
        // Apagado en su ficha: caza con el grupo, pero lo suyo no cuenta para elegir la salida.
        assertTrue(PlanDeFarmeo.piezas(busca.copy(buscaPiezas = false), d).isEmpty())
    }
}
