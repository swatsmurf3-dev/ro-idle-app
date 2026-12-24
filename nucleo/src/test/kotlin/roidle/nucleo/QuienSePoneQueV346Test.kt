package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.346 (Angel, con la captura de GrinSluner, Cazador de nivel 91: «Equipo: me pongo Malla Mejorada — … la tienes en la mochila y rinde
 * más que Uniforme del Edén IV; me la pongo (no es de la build)» y en rojo «El servidor no dejó ponerse el objeto 2390»; «Revisa a fondo
 * que no haya conflictos con los objetos que pueden ponerse las clases»; «no dice nombre, salen como números»).
 *
 * El juego deja 90 piezas solo a las clases trascendidas (la Malla Mejorada: Arquero T., Francotirador, Ministril y Gitana). La app no leía
 * esa marca: a 65 las daba por buenas para la clase normal (el Cazador con la malla del Francotirador) y a 25, agregadas con los nombres
 * de las trascendidas («Lord_Knight», «Sniper»), no se las ponía a nadie, porque trataba a la trascendida como su clase base.
 */
class QuienSePoneQueV346Test {
    private val d = DatosDelJuego.delRecurso()

    @After fun olvidar() = PesosDeRunas.olvidar()

    private fun e(id: Int) = d.objeto(id)!!.equipo!!
    private fun puede(id: Int, clase: String, nivel: Int = 99) = DirectorDeEquipo.claseValida(e(id), clase, nivel)

    private companion object {
        const val MALLA = 2390          // Malla Mejorada [1]: Arquero, Cazador, Bardo y Bailarina, solo trascendidas, nivel 75.
        const val UNIFORME_IV = 15031   // Uniforme del Edén IV: todos, nivel 60.
        const val IXION = 1737          // Ala de Ixion: el arco del Francotirador.
        const val BOTAS_NEGRAS = 2425   // Botas de Cuero Negro: de todos los trabajos, solo trascendidas.
        const val DIABOLUS = 5808       // Yelmo de Diabolus: venía con «Lord_Knight», «Sniper»… y en un solo lugar de la cabeza.
        const val MANTO = 2505          // Manto: Espadachín, Mercader, Ladrón, Taekwon y los suyos.
        const val HUNTER = 11
        const val SNIPER = 4012
    }

    @Test fun `la Malla Mejorada es solo para trascendidas, el Cazador no se la pone y el Francotirador si`() {
        assertTrue(e(MALLA).soloTrascendidas)
        assertEquals("Malla Mejorada", d.objeto(MALLA)!!.nombre)
        assertFalse(puede(MALLA, "Hunter", 91), "GrinSluner, Cazador de nivel 91")
        assertFalse(puede(MALLA, "Archer")); assertFalse(puede(MALLA, "Bard")); assertFalse(puede(MALLA, "Dancer"))
        // Las cuatro que dice el juego.
        for (c in listOf("Archer_High", "Sniper", "Clown", "Gypsy")) assertTrue(puede(MALLA, c), c)
        // Pide nivel 75, y no es de otro trabajo por más trascendido que sea.
        assertFalse(puede(MALLA, "Sniper", 74))
        assertFalse(puede(MALLA, "Lord_Knight")); assertFalse(puede(MALLA, "Knight"))
        // Lo de todos sigue siendo de todos.
        assertTrue(puede(UNIFORME_IV, "Hunter", 91)); assertTrue(puede(UNIFORME_IV, "Sniper", 91)); assertFalse(puede(UNIFORME_IV, "Hunter", 59))
    }

    @Test fun `la clase con que se decide el equipo es la que tiene de verdad`() {
        assertEquals("Hunter", DirectorDeEquipo.claseDe(HUNTER))
        assertEquals("Sniper", DirectorDeEquipo.claseDe(SNIPER))
        assertNull(DirectorDeEquipo.claseDe(null))
        // Para las que no renacieron, la misma de siempre: nada cambia para ellas.
        for ((job, nombre) in SeguirBuild.CLASES) if (job !in Trascendidas.CLASES) assertEquals(nombre, DirectorDeEquipo.claseDe(job), "clase $job")
        // Y lo que se guardaba por personaje (qué lleva puesto, para no repetir un plan) no cambia al renacer de nombre.
        val puesto = listOf(EnMochila(1, UNIFORME_IV, 5, 1, 16L, 0))
        val build = d.builds.first { it.id == "cacador-dex" }
        assertEquals(DirectorDeEquipo.firma("Grin", 91, "Hunter", build, "x", puesto), DirectorDeEquipo.firma("Grin", 91, "Sniper", build, "x", puesto))
    }

    @Test fun `ninguna pieza lista a las trascendidas por su nombre, y las que venian asi ya tienen quien se las ponga`() {
        val conNombre = d.objetos.filter { o -> o.equipo?.clases?.any { Trascendidas.es(it) } == true }.map { "${it.id} ${it.nombre}" }
        assertEquals(emptyList(), conNombre, "van los trabajos (la clase base) y la marca de solo trascendidas")
        assertTrue(e(DIABOLUS).soloTrascendidas)
        assertFalse(puede(DIABOLUS, "Knight")); assertTrue(puede(DIABOLUS, "Lord_Knight")); assertTrue(puede(DIABOLUS, "Sniper"))
        assertFalse(puede(DIABOLUS, "Swordman_High"), "es de las segundas clases")
        // El arco del Francotirador.
        assertFalse(puede(IXION, "Hunter")); assertTrue(puede(IXION, "Sniper", 70)); assertFalse(puede(IXION, "Sniper", 69))
        // Y el yelmo ocupa los tres lugares de la cabeza, como en el juego (venía solo arriba).
        assertEquals(769, e(DIABOLUS).donde)
        assertTrue(d.objetos.count { it.equipo?.soloTrascendidas == true } >= 60)
    }

    @Test fun `lo que el juego deja a cada clase es lo que la app deja, con el Bardo y la Bailarina cada uno con lo suyo`() {
        val instrumento = d.objetos.first { it.equipo?.armaTipo == "Musical" && it.equipo?.soloTrascendidas == false }.equipo!!
        val latigo = d.objetos.first { it.equipo?.armaTipo == "Whip" && it.equipo?.soloTrascendidas == false }.equipo!!
        assertEquals("M", instrumento.genero); assertEquals("F", latigo.genero)
        assertTrue(DirectorDeEquipo.claseValida(instrumento, "Bard", 99)); assertFalse(DirectorDeEquipo.claseValida(instrumento, "Dancer", 99))
        assertTrue(DirectorDeEquipo.claseValida(latigo, "Dancer", 99)); assertFalse(DirectorDeEquipo.claseValida(latigo, "Bard", 99))
        assertTrue(DirectorDeEquipo.claseValida(instrumento, "Clown", 99)); assertFalse(DirectorDeEquipo.claseValida(instrumento, "Gypsy", 99))
        assertTrue(DirectorDeEquipo.claseValida(latigo, "Gypsy", 99)); assertFalse(DirectorDeEquipo.claseValida(latigo, "Clown", 99))
        // El asesor de compras usaba otra regla (el nombre tal cual en la lista): al Bardo, a la Bailarina, al Superprincipiante, al
        // Maestro de Taekwon y al Vinculador de Almas no les encontraba nada.
        assertTrue(AsesorDeEquipo.puedeUsar(instrumento, "Bard", 99, null))
        assertFalse(AsesorDeEquipo.puedeUsar(instrumento, "Dancer", 99, null))
        for (c in listOf("Supernovice", "Star_Gladiator", "Soul_Linker", "Dancer"))
            assertTrue(d.objetos.any { o -> o.equipo?.let { it.atk + it.def > 0 && it.nivelMinimo > 0 && it.clases.size < 20 && AsesorDeEquipo.puedeUsar(it, c, 99, null) } == true }, c)
        // Y a nadie le ofrece lo de trascendidas sin serlo.
        assertFalse(AsesorDeEquipo.puedeUsar(e(MALLA), "Hunter", 91, null)); assertTrue(AsesorDeEquipo.puedeUsar(e(MALLA), "Sniper", 91, null))
    }

    @Test fun `lo de trascendidas se guarda para cuando renazca, y el que no renace no lo guarda`() {
        assertTrue(DirectorDeEquipo.algunaVez(e(MALLA), "Hunter"), "el Cazador será Francotirador")
        assertTrue(DirectorDeEquipo.algunaVez(e(MALLA), "Sniper"))
        assertFalse(DirectorDeEquipo.algunaVez(e(MALLA), "Knight"))
        // Las Botas de Cuero Negro listan todos los trabajos, pero el Ninja, el Pistolero, el Taekwon y el Superprincipiante no renacen.
        assertTrue(e(BOTAS_NEGRAS).soloTrascendidas)
        for (c in listOf("Ninja", "Gunslinger", "Taekwon", "Star_Gladiator", "Soul_Linker", "Supernovice")) {
            assertFalse(DirectorDeEquipo.algunaVez(e(BOTAS_NEGRAS), c), c); assertFalse(puede(BOTAS_NEGRAS, c), c)
        }
        assertTrue(DirectorDeEquipo.algunaVez(e(BOTAS_NEGRAS), "Knight")); assertFalse(puede(BOTAS_NEGRAS, "Knight")); assertTrue(puede(BOTAS_NEGRAS, "Lord_Knight"))
        // Al vender lo que sobra: la malla del Cazador no es «de otra clase».
        assertTrue(Sobrante.leSirve(e(MALLA), listOf("Archer", "Hunter")))
        assertFalse(Sobrante.leSirve(e(MALLA), listOf("Swordman", "Knight")))
        assertFalse(Sobrante.leSirve(e(BOTAS_NEGRAS), listOf("Ninja")))
        // El Sacerdote sigue siendo apoyo con su nombre de trascendido.
        assertTrue(PlanDeFarmeo.esSacerdote("High_Priest")); assertTrue(PlanDeFarmeo.esSacerdote("Priest")); assertFalse(PlanDeFarmeo.esSacerdote("Sniper"))
    }

    /**
     * Lo de la captura: Cazador de nivel 91 con el Uniforme del Edén IV puesto y, en la mochila, la Malla Mejorada [1] que cayó con las
     * runas «recuperación de SP +54 % (Legendaria) · ATQ +1 (Común)».
     */
    @Test fun `al Cazador ya no le propone ponerse la malla del Francotirador`() {
        val build = d.builds.first { it.id == "cacador-dex" }
        // Con lo que vale cada bono para él medido con el motor, como en la app: detrás del tanque la DEF le vale la cuarta parte, y la
        // recuperación de SP le sube la EXP por hora. Así la malla con esa runa le ganaba al Uniforme del Edén IV.
        PesosDeRunas.guardar(build.id, mapOf("def" to PesosDeRunas.SIN_GOLPES, "spreg%" to 0.3, "atk" to 0.2))
        val mochila = listOf(EnMochila(1, UNIFORME_IV, 5, 1, 16L, 0), EnMochila(2, MALLA, 5, 1, 0L, 0, runas = listOf(Runa(12, 54, 3), Runa(17, 1, 0))))
        fun ponerse(clase: String, nivel: Int) = DeLaMochila.siguiente(build, nivel, clase, mochila, d, 1_000_000, 250_000, false, null, "") { _, _ -> false }
        assertNull(ponerse("Hunter", 91))
        assertEquals(emptyList(), EquipoDeBuild.revisar(build, 91, "Hunter", mochila, d, 1_000_000, 250_000, false)?.lineas.orEmpty().filter { it.objeto == MALLA })
        // Renacido, sí (la build es la misma: su parte trascendida hereda el equipo).
        val francotirador = assertNotNull(ponerse(DirectorDeEquipo.claseDe(SNIPER)!!, 91))
        assertEquals(MALLA, francotirador.objeto)
        assertEquals(16, francotirador.donde)
        assertTrue("Malla Mejorada [1] (runas: recuperación de SP +54 % (Legendaria) · ATQ +1 (Común))" in francotirador.texto &&
            "rinde más que Uniforme del Edén IV" in francotirador.texto, francotirador.texto)
        // Y con la build de su parte trascendida, igual.
        assertEquals(MALLA, DeLaMochila.siguiente(build.paraClase(SNIPER), 91, "Sniper", mochila, d, 1_000_000, 250_000, false, null, "") { _, _ -> false }?.objeto)
        // Si el servidor la rechazó hace poco, no insiste.
        assertNull(DeLaMochila.siguiente(build, 91, "Sniper", mochila, d, 1_000_000, 250_000, false, null, "") { id, _ -> id == MALLA })
    }

    @Test fun `el aviso dice el nombre de la pieza y, si se sabe, por que`() {
        assertEquals("El servidor no dejó ponerse Malla Mejorada (es solo para clases trascendidas).", DirectorDeEquipo.avisoDeRechazo(MALLA, d, "Hunter", 91))
        assertEquals("El servidor no dejó ponerse Malla Mejorada.", DirectorDeEquipo.avisoDeRechazo(MALLA, d, "Sniper", 91))
        assertEquals("El servidor no dejó ponerse Malla Mejorada (pide nivel 75).", DirectorDeEquipo.avisoDeRechazo(MALLA, d, "Sniper", 70))
        assertEquals("El servidor no dejó ponerse Manto (no es para su clase).", DirectorDeEquipo.avisoDeRechazo(MANTO, d, "Wizard", 99))
        // Sin los datos del juego o con algo que no conoce, el número (como antes), y nunca «null».
        assertEquals("El servidor no dejó ponerse el objeto 2390.", DirectorDeEquipo.avisoDeRechazo(MALLA, null, "Hunter", 91))
        assertEquals("El servidor no dejó ponerse el objeto 999999.", DirectorDeEquipo.avisoDeRechazo(999999, d, "Hunter", 91))
        assertEquals("El servidor no dejó ponerse ese objeto.", DirectorDeEquipo.avisoDeRechazo(null, d, "Hunter", 91))
    }

    @Test fun `ninguna build pide una pieza que nadie de su camino podra ponerse nunca`() {
        val malas = d.builds.flatMap { b ->
            val ids = b.equipo.flatMap { it.objetos } + b.equipoCompleto.flatMap { f -> f.piezas.flatMap { it.todas } }
            ids.distinct().filter { id -> d.objeto(id)?.equipo?.let { e -> e.clases.isNotEmpty() && b.camino.none { DirectorDeEquipo.algunaVez(e, it) } } == true }
                .map { "${b.id}: ${d.objeto(it)?.nombre} ($it)" }
        }
        assertEquals(emptyList(), malas)
        // Las guías de la wiki traían el Manto y la Celada con gemas para el Hechicero, la Ropa de Ladrón para el Monje…
        fun deLaGuia(id: String) = d.builds.first { it.id == id }.let { b -> (b.equipo.flatMap { it.objetos } + b.equipoCompleto.flatMap { f -> f.piezas.flatMap { it.todas } }).toSet() }
        for (id in listOf("bruxo-aoe", "sabio-bolt", "sacerdote-suporte", "monge-combo", "cacador-armadilha")) assertFalse(MANTO in deLaGuia(id), id)
        assertFalse(2335 in deLaGuia("monge-combo")); assertFalse(2230 in deLaGuia("bruxo-aoe"))
        // Lo que sí pueden queda como estaba, y lo que es para cuando renazcan también.
        assertTrue(MANTO in deLaGuia("ferreiro-zeny"))
    }

    @Test fun `la limpieza de una guia deja lo de su camino, sube la alternativa que sirve y guarda lo de cuando renazca`() {
        fun objeto(id: Int) = d.objeto(id)
        val fase = EquipoDeFase("Final", 60, 99, listOf(
            PiezaDeBuild(RanuraDeBuild.CAPA, MANTO, listOf(2503, 2501), "la capa"),
            PiezaDeBuild(RanuraDeBuild.ARMADURA, 2335, emptyList(), "la armadura"),
            PiezaDeBuild(RanuraDeBuild.ARMA, IXION, emptyList(), "el arco")), emptyList())
        val b = Build("x", "x", listOf("Novice", "Archer", "Hunter"), "", emptyList(), emptyList(),
            equipo = listOf(Build.FaseDeEquipo("Final", listOf(MANTO, 1714, IXION), ""), Build.FaseDeEquipo("Solo ajeno", listOf(MANTO), "")), equipoCompleto = listOf(fase))
        val limpia = DirectorDeEquipo.sinLoAjeno(b, ::objeto)
        assertEquals(listOf(listOf(1714, IXION)), limpia.equipo.map { it.objetos }, "sin el Manto, y sin la fase que quedó vacía")
        val piezas = limpia.equipoCompleto.single().piezas
        assertEquals(listOf(RanuraDeBuild.CAPA, RanuraDeBuild.ARMA), piezas.map { it.ranura }, "la Ropa de Ladrón no tenía alternativa")
        assertEquals(2503, piezas[0].item); assertEquals(listOf(2501), piezas[0].alternativas); assertEquals("la capa", piezas[0].porque)
        assertEquals(IXION, piezas[1].item)
        // Una guía sin nada ajeno vuelve tal cual (la misma, no una copia).
        assertTrue(DirectorDeEquipo.sinLoAjeno(limpia, ::objeto) === limpia)
    }
}
