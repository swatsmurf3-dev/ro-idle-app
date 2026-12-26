package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.356 (Angel: «También se siguen poniendo y cambiando equipamiento a pesar de tener seleccionado solo build» y «Se acaba de equipar esto», con el
 * Arco +5 de GrinSluner en el lugar de su Arco del Edén III). Con lo que llevaban puesto sus personajes en los informes de esa noche.
 */
class SoloLaBuildV356Test {
    private val d = DatosDelJuego.delRecurso()
    private var n = 0
    private fun p(id: Int, donde: Int, refino: Int = 0, runas: List<Runa> = emptyList(), cantidad: Int = 1) =
        EnMochila(++n, id, 5, cantidad, donde.toLong(), refino, runas = runas)

    /** Se pone lo que pida [siguiente] (índice y ranura) hasta que no pida nada: los objetos, en orden. */
    private fun ponerse(inicio: List<EnMochila>, siguiente: (List<EnMochila>) -> Pair<Int, Int>?): Pair<List<EnMochila>, List<Int>> {
        var m = inicio; val puestas = ArrayList<Int>()
        repeat(12) {
            val (i, donde) = siguiente(m) ?: return m to puestas
            puestas += m.first { it.indice == i }.itemId
            m = m.map { o -> if (o.indice == i) o.copy(puesto = donde.toLong()) else if (o.equipado && o.puesto.toInt() and donde != 0) o.copy(puesto = 0) else o }
        }
        return m to puestas
    }

    // ── Lo que se pone de la mochila ──

    private val bardo = d.builds.first { it.id == "bardo-aspd" }
    private val ROSARIO = 2608; private val CORREA = 2618; private val VALI = 2517; private val BUFANDA = 2503
    private val EDEN_1 = 15009; private val EDEN_4 = 15031; private val MALLAS = 2330; private val MANTO_EDEN = 2571
    /** SandSliner (Bardo 79) sin armadura, capa ni accesorios: van en cada caso. */
    private fun sand(vararg lo: EnMochila, armadura: Int = EDEN_4, capa: Int = MANTO_EDEN) =
        listOf(p(1918, 2, 5), p(2103, 32, 8), p(2418, 64), p(2224, 768, 10), p(2270, 1), p(armadura, 16), p(capa, 4)).filter { it.itemId != 0 } + lo
    private val correa1 get() = p(CORREA, 128, 0, listOf(Runa(16, 1, 0), Runa(172, 6, 2)))
    private val correa2 get() = p(CORREA, 0, 0, listOf(Runa(17, 2, 0), Runa(20, 4, 1)))
    /** Lo que vale cada bono en dos mapas: en uno la LUK vale lo suyo; en el otro, nada, y la AGI más. */
    private val unMapa = PerfilDeRunas(pesos = mapOf("def" to 0.25))
    private val otroMapa = PerfilDeRunas(pesos = mapOf("def" to 0.25, "luk" to 0.0, "agi" to 0.8))
    private fun revisar(m: List<EnMochila>, solo: Boolean, perfil: PerfilDeRunas? = null) =
        EquipoDeBuild.revisar(bardo, 79, "Bard", m, d, 75_000, 50_000, true, perfil, soloLaBuild = solo)!!
    private fun EquipoDeBuild.Revision.deLaMochila() = lineas.firstOrNull { it.estado == EquipoDeBuild.Estado.EN_MOCHILA && it.indice != null }
    private fun lineaDe(m: List<EnMochila>, solo: Boolean, perfil: PerfilDeRunas? = null) =
        revisar(m, solo, perfil).deLaMochila()?.let { it.indice!! to (it.ponerEn.takeIf { r -> r != 0 } ?: d.objeto(it.objeto)!!.equipo!!.donde) }

    /** Cambia de mapa ocho veces y se pone lo que pida la revisión en cada uno: los objetos que se puso. */
    private fun cambiandoDeMapa(inicio: List<EnMochila>, solo: Boolean): List<Int> {
        var m = inicio; val todo = ArrayList<Int>()
        repeat(4) { for (pf in listOf(otroMapa, unMapa)) ponerse(m) { lineaDe(it, solo, pf) }.let { (q, l) -> m = q; todo += l } }
        return todo
    }

    @Test fun `el Rosario de su build no vuelve a la mochila por la Correa que no es de ella`() {
        val fase = EquipoDeBuild.deAhoraEnAdelante(bardo, 79)
        assertTrue(ROSARIO in fase && CORREA !in fase)
        // Con «Lo que rinda más», cada mapa manda una de las dos (la app espera 24 h entre una y otra: RecienQuitadas).
        assertTrue(cambiandoDeMapa(sand(p(ROSARIO, 8), correa1, correa2), solo = false).count { it == ROSARIO } >= 3)
        // Con «Solo la build», el Rosario puesto se queda; en la mochila, entra una vez por una de las Correas y ya.
        assertEquals(emptyList(), cambiandoDeMapa(sand(p(ROSARIO, 8), correa1, correa2), solo = true))
        assertEquals(listOf(ROSARIO), cambiandoDeMapa(sand(p(ROSARIO, 0), correa1, correa2.copy(puesto = 8)), solo = true))
    }

    @Test fun `con Solo la build un lugar vacio se llena, primero con la de la build`() {
        fun con(vararg lo: EnMochila) = ponerse(sand(*lo, capa = 0)) { lineaDe(it, solo = true, perfil = otroMapa) }.second
        // Dos accesorios vacíos: el Rosario de la build aunque la Correa rinda más, y la Correa en el otro.
        assertEquals(listOf(ROSARIO, CORREA), con(p(ROSARIO, 0), correa1.copy(puesto = 0), correa2).filter { it == ROSARIO || it == CORREA })
        // La capa, igual: con la Bufanda de la build en la mochila, la Bufanda; sin ella, el Manto de Vali.
        assertEquals(listOf(BUFANDA), con(p(ROSARIO, 8), correa1, p(VALI, 0), p(BUFANDA, 0)))
        assertEquals(listOf(VALI), con(p(ROSARIO, 8), correa1, p(VALI, 0)))
        // Con «Lo que rinda más», la que más rinde.
        assertEquals(VALI, revisar(sand(p(ROSARIO, 8), correa1, p(VALI, 0), p(BUFANDA, 0), capa = 0), solo = false).deLaMochila()?.objeto)
    }

    @Test fun `la del Eden entra por otra de fuera y nunca por una de la build`() {
        fun objeto(solo: Boolean, vararg lo: EnMochila, armadura: Int = EDEN_4, capa: Int = MANTO_EDEN) =
            revisar(sand(p(ROSARIO, 8), correa1, *lo, armadura = armadura, capa = capa), solo).deLaMochila()?.objeto
        // El curso siguiente del Edén.
        assertEquals(EDEN_4, objeto(true, p(EDEN_4, 0), armadura = EDEN_1))
        // Las Mallas son de la build: con «Lo que rinda más» las cambiaba por el uniforme del Edén.
        assertEquals(EDEN_4, objeto(false, p(EDEN_4, 0), armadura = MALLAS))
        assertNull(objeto(true, p(EDEN_4, 0), armadura = MALLAS))
        // Una de fuera que no es del Edén, por otra de fuera: tampoco.
        assertEquals(VALI, objeto(false, p(VALI, 0)))
        assertNull(objeto(true, p(VALI, 0)))
    }

    @Test fun `lo de fuera que guarda en la mochila no cuenta al buscar la de la build`() {
        fun busca(solo: Boolean) = EquipoDeBuild.paraFarmear(bardo, 79, "Bard", sand(p(ROSARIO, 8), correa1, p(VALI, 0), capa = BUFANDA), d, soloLaBuild = solo).map { it.itemId }
        // Con «Lo que rinda más» se pondría el Manto de Vali: la Bufanda de halcón no le ganaba y no se buscaba.
        assertTrue(2516 !in busca(false) && 2516 in busca(true))
    }

    @Test fun `el equipo segun el mapa, solo entre las piezas de su build`() {
        val m = sand(p(ROSARIO, 8), correa1, correa2, p(BUFANDA, 0), p(2627, 0))
        assertEquals(setOf(CORREA, BUFANDA, 2627), EquipoDelMapa.candidatas(m, d, "Bard", 79).map { it.itemId }.toSet())
        assertEquals(setOf(BUFANDA, 2627), EquipoDelMapa.candidatas(m, d, "Bard", 79, EquipoDeBuild.deAhoraEnAdelante(bardo, 79)).map { it.itemId }.toSet())
    }

    // ── Las armas ──

    private val cazador = d.builds.first { it.id == "cacador-dex" }
    private val ARCO = 1702; private val EDEN_ARCO = 18106; private val ARCO_TIERRA = 1732; private val ORCO = 1734
    private val pocion = Pociones.de(listOf(504, 503, 505), d)
    private val doble = listOf(d.habilidad(46, 10, "Disparo Doble")!!)
    /** GrinSluner (Cazador 93) con [armas] y su Flecha sagrada puesta. */
    private fun grin(vararg armas: EnMochila) = armas.toList() + listOf(p(EDEN_4, 16), p(VALI, 4), p(2418, 64, 4), p(5124, 256), p(2243, 512), p(2262, 1),
        p(2610, 8), p(2613, 128), p(1772, 32768, cantidad = 3300))
    /** El Arco +5 que se puso: ATQ 15, con 2 % de velocidad de ataque en una runa. */
    private fun arco(puesto: Int) = p(ARCO, puesto, 5, listOf(Runa(16, 2, 1)))
    private fun cazadorCon(m: List<EnMochila>) = Luchador.armar(93, Atributos(1, 73, 28, 14, 92, 36), 6882, emptyMap(), m, d, "Hunter", sumarEquipo = true, nivelClase = 50)
    private fun plan(m: List<EnMochila>, mapa: String, solo: Boolean = false, quitada: (EnMochila) -> Boolean = { false }) =
        DirectorDeEquipo.evaluar("GrinSluner", cazadorCon(m), "Hunter", cazador, false, mapa, m, d, null, 330_000, 100_000, 10.0, 5, emptySet(), pocion, 1.0,
            doble, 676, soloLaBuild = solo, recienQuitada = quitada).plan
    private val suNivel = BuildsQueVanJuntas.mapasDelNivel(93, d)

    @Test fun `el Arco del Eden III no sale por un Arco que casi no pega, y si salio vuelve`() {
        // Sin el piso 3 del laboratorio: ahí cuenta como mortal con cualquier arma que mate a más de unos pocos por hora.
        for (solo in listOf(false, true)) for (mapa in suNivel - "lhz_dun03" + "lhz_dun02") {
            assertTrue(plan(grin(p(EDEN_ARCO, 34), arco(0)), mapa, solo)?.objeto?.id != ARCO, "$mapa, solo la build: $solo")
            val vuelve = assertNotNull(plan(grin(p(EDEN_ARCO, 0), arco(34)), mapa, solo), mapa)
            assertEquals(EDEN_ARCO, vuelve.objeto.id, mapa)
            assertTrue(vuelve.mejora > ArmaQueCae.MUCHO_AQUI && vuelve.soloEn.isBlank(), "$mapa: ${vuelve.razon}")
        }
    }

    @Test fun `un arma que solo conviene en un mapa se pone solo ahi`() {
        // El Arco de la Tierra rinde más en Nidhoggur y menos en los demás de su nivel.
        val m = grin(p(EDEN_ARCO, 34), p(ARCO_TIERRA, 0))
        val aqui = assertNotNull(plan(m, "nyd_dun01"))
        assertEquals(ARCO_TIERRA, aqui.objeto.id)
        assertEquals("nyd_dun01", aqui.soloEn)
        assertTrue(aqui.razon.endsWith("solo en este mapa: en los demás de su nivel rinde menos"), aqui.razon)
        assertTrue(plan(m, "spl_fild02")?.objeto?.id != ARCO_TIERRA)
        // El plan no vale en otro mapa (la vuelta del equipo es cada 8 s y la del cálculo, cada 3 min).
        fun ponerse(mapa: String) = DeLaMochila.siguiente(null, 93, "Hunter", m, d, 0, 0, true, aqui.copy(firmaSinMapa = "f"), "f", 0, mapa) { _, _ -> false }
        assertEquals(ARCO_TIERRA to true, ponerse("nyd_dun01")?.let { it.objeto to it.soloAqui })
        assertNull(ponerse("spl_fild02"))
        // Con «Solo la build», las de su build o las del Edén.
        assertTrue(plan(m, "nyd_dun01", solo = true)?.objeto?.id != ARCO_TIERRA)
        // Sin arma puesta, cualquiera.
        val sin = grin(p(ARCO_TIERRA, 0))
        assertEquals(ARCO_TIERRA, plan(sin, "nyd_dun01", solo = true)?.objeto?.id ?: ARCO_TIERRA)
    }

    @Test fun `un arma con su carta no deja el lugar por un solo mapa`() {
        // v1.382: al salir del mapa no volvería a ella, porque de la mochila solo se eligen armas sin cartas.
        val sin = p(1718, 34); val con = sin.copy(cartas = listOf(4035))
        assertEquals(ARCO_TIERRA to "nyd_dun01", plan(grin(sin, p(ARCO_TIERRA, 0)), "nyd_dun01")?.let { it.objeto.id to it.soloEn })
        assertTrue(plan(grin(con, p(ARCO_TIERRA, 0)), "nyd_dun01")?.objeto?.id != ARCO_TIERRA)
        // No es que esa carta la deje fija: por una que rinde más en todos sus mapas sí se cambia.
        assertTrue(!Encaje.fija(cazador, 93, con, d))
        assertEquals(1722 to "", plan(grin(con, p(ARCO_TIERRA, 0), p(1722, 0)), "nyd_dun01")?.let { it.objeto.id to it.soloEn })
    }

    @Test fun `dos armas no se quitan el lugar una a la otra`() {
        fun rinde(id: Int): Map<String, Rendimiento> = grin(p(id, 34)).let { m -> ArmaQueCae.enSusMapas(cazadorCon(m), m, m, d, doble, 676, pocion, emptySet(), 330_000) }
        val eden = rinde(EDEN_ARCO)
        assertTrue(eden.size > 10)
        for (id in listOf(1718, 1714, ORCO, ARCO_TIERRA, 1722, ARCO)) {
            val otra = rinde(id)
            val ida = assertNotNull(ArmaQueCae.deMedia(eden, otra)); val vuelta = assertNotNull(ArmaQueCae.deMedia(otra, eden))
            assertEquals(1.0, (1 + ida / 100) * (1 + vuelta / 100), 1e-9, "${d.objeto(id)?.nombre}: $ida y $vuelta")
            assertTrue(ida in -34.0..50.0 + 1e-9 && vuelta in -34.0..50.0 + 1e-9)
        }
        assertTrue(ArmaQueCae.deMedia(eden, rinde(ARCO))!! < -20)
        assertEquals(0.0, ArmaQueCae.deMedia(eden, eden)!!, 1e-9)
        assertNull(ArmaQueCae.deMedia(emptyMap(), emptyMap()))
    }

    @Test fun `el arma recien quitada solo vuelve si aqui rinde mucho mas`() {
        val m = grin(p(EDEN_ARCO, 34), p(ORCO, 0))
        val poco = suNivel.first { x -> plan(m, x)?.let { it.objeto.id == ORCO && it.soloEn.isBlank() && it.mejora < ArmaQueCae.MUCHO_AQUI } == true }
        val mucho = suNivel.first { x -> plan(m, x)?.let { it.objeto.id == ORCO && it.mejora >= ArmaQueCae.MUCHO_AQUI } == true }
        assertTrue(plan(m, poco, quitada = { it.itemId == ORCO })?.objeto?.id != ORCO)
        assertEquals(ORCO, plan(m, mucho, quitada = { it.itemId == ORCO })?.objeto?.id)
    }

    @Test fun `las armas de su build, si ya puede llevar alguna`() {
        val suyas = assertNotNull(DirectorDeEquipo.armasDeSuBuild(cazador, 93, "Hunter", emptyList(), d))
        assertTrue(ORCO in suyas && 1718 in suyas && EDEN_ARCO !in suyas && ARCO !in suyas)
        // Sin build, cualquiera.
        assertNull(DirectorDeEquipo.armasDeSuBuild(null, 93, "Hunter", emptyList(), d))
    }

    // ── Lo que la app quitó hace poco ──

    @Test fun `la pieza que la app quito no vuelve en 24 horas`() {
        val hora = 3_600_000L; val t0 = 1_766_600_000_000L
        val rosario = p(ROSARIO, 8); val c1 = correa1; val c2 = correa2
        val antes = sand(rosario, c1, c2)
        val r = RecienQuitadas()
        r.anotar("SandSliner", antes, 8, bardo, 79, t0)
        // Ya con la Correa en su lugar y el Rosario en la mochila.
        val m = antes.map { if (it.indice == rosario.indice) it.copy(puesto = 0) else if (it.indice == c2.indice) it.copy(puesto = 8) else it }
        val enMochila = m.first { it.itemId == ROSARIO }
        fun hasta(o: EnMochila = enMochila, mo: List<EnMochila> = m, quien: String = "SandSliner", b: Build? = bardo, nivel: Int = 79, t: Long = t0 + hora) =
            r.hasta(quien, o, mo, b, nivel, d, t)
        assertEquals(t0 + 24 * hora, hasta())
        assertEquals(t0 + 24 * hora, hasta(quien = "sandsliner "))
        assertNull(hasta(t = t0 + 24 * hora))
        assertNull(hasta(quien = "Draus"))
        // Con otro refino, otra carta u otras runas ya no es la misma pieza; con un lugar libre, vuelve.
        assertNull(hasta(enMochila.copy(refino = 4)))
        assertNull(hasta(enMochila.copy(cartas = listOf(4040))))
        assertNull(hasta(enMochila.copy(runas = listOf(Runa(20, 1, 0)))))
        assertNotNull(hasta(enMochila.copy(cartas = listOf(0, 0, 0, 0))))
        assertNull(hasta(mo = m.filter { it.indice != c1.indice }))
        // Otra build u otra fase de la suya: se mira de nuevo.
        assertNull(hasta(b = null))
        assertNull(hasta(nivel = 60))
        // Lo que sigue puesto no está anotado, y se guarda y se carga.
        assertNull(hasta(m.first { it.indice == c1.indice }.copy(puesto = 0)))
        val v = r.version
        val copia = RecienQuitadas().apply { cargar(r.aTexto()) }
        assertEquals(t0 + 24 * hora, copia.hasta("SandSliner", enMochila, m, bardo, 79, d, t0 + hora))
        copia.cargar("no es una lista"); copia.cargar(null)
        assertEquals(r.aTexto(), copia.aTexto())
        // En un lugar vacío no sale nada: no hay nada que anotar.
        r.anotar("SandSliner", m.filter { it.puesto != 4L }, 4, bardo, 79, t0)
        assertEquals(v, r.version)
    }

    @Test fun `mientras una espera se pone la siguiente`() {
        val m = sand(p(ROSARIO, 0), correa1, correa2.copy(puesto = 8), p(BUFANDA, 0), capa = 0)
        fun sigue(todaviaNo: (EnMochila) -> Boolean) = DeLaMochila.siguiente(bardo, 79, "Bard", m, d, 0, 0, true, null, "", 0, "gef_fild06", todaviaNo) { _, _ -> false }?.objeto
        assertEquals(setOf(ROSARIO, BUFANDA), setOf(sigue { it.itemId == BUFANDA }, sigue { it.itemId == ROSARIO }))
        assertNull(sigue { true })
    }
}
