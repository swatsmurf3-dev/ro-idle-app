package roidle.nucleo

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * v1.364 (Angel, antes de publicar la v1.363: «¿calculaste cómo rinden los conjuntos también ya refinados?»). El diseño de las builds sí: el
 * motor mide con la armadura a +4 y la medida de caza, con el refino de su nivel. Lo que no: la cuenta de la app para un personaje de verdad.
 * La pieza que todavía no tiene se valoraba con el refino de la que cambia, y frente al equipo del Edén, que no se refina, eso es +0: la
 * Bendición de Odín quedaba siempre debajo del Uniforme del Edén IV y su conjunto no se buscaba. Con el equipo del informe: a +0 los conjuntos
 * de Draus no le suben nada al grupo; a +4 (los pasos seguros), un 16 %.
 */
class ConjuntosRefinadosV364Test {
    private val d = DatosDelJuego.delRecurso()
    private val pocion = Pociones.de(listOf(504, 503, 505), d)
    private var n = 0
    private fun p(id: Int, donde: Long, refino: Int = 0, cantidad: Int = 1) = EnMochila(++n, id, 5, cantidad, donde, refino)
    /** Una pieza puesta en su lugar (el de sus datos). */
    private fun pz(id: Int, refino: Int = 0) = p(id, d.objeto(id)!!.equipo!!.donde.toLong(), refino)
    private fun build(id: String) = d.builds.first { it.id == id }

    /** Puño +10, Broquel +5, Uniforme del Edén IV, Manto del Edén II, Calzado [1] +7, Gorro de Magni +2, Máscara de gas y dos Correas de Matyr. */
    private val deDraus = listOf(p(1807, 2, 10), p(2103, 32, 5), pz(EDEN_IV), pz(MANTO_EDEN), p(2404, 64, 7), pz(MAGNI, 2), pz(5005), p(2618, 8), p(2618, 128))
    /** Laúd oriental +7, Broquel +8, Uniforme del Edén IV, Manto del Edén II, Botas de Vidar +1, Gafas de protección +10, Hoja romántica, Correa de Matyr y Rosario. */
    private val deSand = listOf(p(1918, 2, 7), p(2103, 32, 8), pz(EDEN_IV), pz(MANTO_EDEN), pz(2418, 1), pz(2224, 10), pz(2270), p(2618, 8), p(2608, 128), p(1772, 32768, cantidad = 3000))
    private val musical = listOf(d.habilidad(316, 1, "Ataque Musical")!!)
    private fun draus(m: List<EnMochila>) = Luchador.armar(79, Atributos(80, 64, 10, 15, 31, 1), 5567, emptyMap(), m, d, "Monk", sumarEquipo = true, nivelClase = 50)
    private fun sand(m: List<EnMochila>) = Luchador.armar(79, Atributos(1, 62, 30, 45, 69, 1), 4600, emptyMap(), m, d, "Bard", sumarEquipo = true, nivelClase = 50)

    private var soloAntes = false
    @Before fun conSoloLaBuild() {
        soloAntes = EquipoDeBuild.soloLaBuild; EquipoDeBuild.soloLaBuild = true; PesosDeRunas.olvidar(); ArmaQueCae.olvidar()
        // Lo que vale cada bono para cada uno, como lo mide la app: con su papel, donde cazaban.
        PesosDeRunas.guardar("monge-combo", PesosDeRunas.medir(draus(deDraus), "tur_dun03", d, null, emptySet(), pocion, 1.0, emptyList(), 602, true, 2)!!)
        PesosDeRunas.guardar("bardo-aspd", PesosDeRunas.medir(sand(deSand), "tur_dun03", d, null, emptySet(), pocion, 1.0, musical, 1015, false, 2)!!)
    }
    @After fun comoEstaba() { EquipoDeBuild.soloLaBuild = soloAntes; PesosDeRunas.olvidar(); ArmaQueCae.olvidar() }

    @Test fun `la pieza nueva cuenta con su refino seguro frente a la que no se refina, y con el de la puesta frente a la que si`() {
        assertTrue("el Uniforme del Edén IV no se refina", EquipoDeBuild.noSeRefina(EDEN_IV, d))
        assertTrue("la Bendición de Odín sí", !EquipoDeBuild.noSeRefina(ODIN, d))
        assertEquals("frente al Uniforme del Edén IV, a +4", 4, EquipoDeBuild.refinoDeLaNueva(ODIN, pz(EDEN_IV), d))
        assertEquals("frente al Manto del Edén II, a +4", 4, EquipoDeBuild.refinoDeLaNueva(HALCON, pz(MANTO_EDEN), d))
        assertEquals("frente a un Manto de Vali a +0, a +0: las dos se refinan igual", 0, EquipoDeBuild.refinoDeLaNueva(HALCON, pz(2517), d))
        assertEquals("frente a unas Botas de Vidar +2, a +2", 2, EquipoDeBuild.refinoDeLaNueva(FRICCO, pz(2418, 2), d))
        assertEquals("frente a un Calzado +7, hasta donde sube sin riesgo", 4, EquipoDeBuild.refinoDeLaNueva(FRICCO, p(2404, 64, 7), d))
        assertEquals("en un lugar vacío, a +0", 0, EquipoDeBuild.refinoDeLaNueva(ODIN, null, d))
    }

    @Test fun `Draus busca entero el conjunto del Broquel de piedra, la Bendicion de Odin y el Gorro de Magni`() {
        val busca = EquipoDeBuild.paraFarmear(build("monge-combo"), 79, "Monk", deDraus, d)
        // Antes: la Bendición a +0 frente al Uniforme del Edén IV dejaba al conjunto por debajo de lo que lleva (−6.99 con +6.88 del conjunto).
        for (id in listOf(ODIN, BROQUEL_DE_PIEDRA)) {
            val o = busca.firstOrNull { it.itemId == id }
            assertTrue("busca ${d.objeto(id)!!.nombre}: ${busca.map { d.objeto(it.itemId)?.nombre }}", o != null)
            assertTrue(o!!.razon, o.razon.startsWith("es del conjunto Broquel de piedra + Bendición de Odín + Gorro de Magni") && "ya tienes 1 de 3" in o.razon)
            assertTrue("rinde lo bastante para salir a buscarla: ${o.mejora}", (o.mejora ?: 0.0) >= PlanDeFarmeo.MEJORA_MINIMA)
        }
        // Y el panel lo dice en la armadura, en vez de «se queda».
        val armadura = EquipoDeBuild.revisar(build("monge-combo"), 79, "Monk", deDraus, d)!!.lineas.first { it.ranura == RanuraDeBuild.ARMADURA }
        assertEquals(armadura.texto, EquipoDeBuild.Estado.CAE, armadura.estado)
        assertTrue(armadura.texto, "objetivo: es del conjunto Broquel de piedra + Bendición de Odín + Gorro de Magni" in armadura.texto)
    }

    @Test fun `la que cae y a +4 le gana al equipo del Eden se busca, y el panel dice por que`() {
        val busca = EquipoDeBuild.paraFarmear(build("bardo-aspd"), 79, "Bard", deSand, d)
        val bufanda = busca.firstOrNull { it.itemId == HALCON }
        assertTrue("SandSliner busca la Bufanda de halcón: ${busca.map { d.objeto(it.itemId)?.nombre }}", bufanda != null)
        assertEquals("a +4 (pasos seguros) rinde más que Manto del Edén II (puesta), que no se refina", bufanda!!.razon)
        assertTrue("${bufanda.mejora}", (bufanda.mejora ?: 0.0) >= PlanDeFarmeo.MEJORA_MINIMA)
        val capa = EquipoDeBuild.revisar(build("bardo-aspd"), 79, "Bard", deSand, d)!!.lineas.first { it.ranura == RanuraDeBuild.CAPA }
        assertEquals(capa.texto, EquipoDeBuild.Estado.CAE, capa.estado)
        assertTrue(capa.texto, capa.texto.startsWith("Bufanda de halcón: cae en ") && capa.texto.endsWith("(objetivo: a +4, con pasos seguros, rinde más que Manto del Edén II, que no se refina)."))
    }

    @Test fun `cuando cae se refina en la mochila y entonces se la pone, y sin material la guia dice que espera`() {
        val bufanda = d.objeto(HALCON)!!.equipo!!
        val ELUNIO = d.refino!!.siguiente(bufanda, 0)!!.material
        val hacenFalta = (0 until 4).sumOf { d.refino!!.siguiente(bufanda, it)!!.porIntento }
        // Con la Bufanda en la mochila y sin material: el Manto del Edén II se queda, y dice qué pide.
        val sinMaterial = deSand + p(HALCON, 0)
        val espera = EquipoDeBuild.revisar(build("bardo-aspd"), 79, "Bard", sinMaterial, d, zeny = 132_290)!!.lineas.first { it.ranura == RanuraDeBuild.CAPA }
        assertEquals(espera.texto, EquipoDeBuild.Estado.SE_QUEDA, espera.estado)
        assertTrue(espera.texto, espera.texto.startsWith("Manto del Edén II: se queda hasta refinar Bufanda de halcón, que ya tienes en la mochila, a +4 con pasos seguros (pide $hacenFalta ${d.objeto(ELUNIO)!!.nombre} y "))
        // Con el material: la refina en la mochila hasta +4 (o hasta que le gane) y se la pone.
        val conMaterial = sinMaterial + p(ELUNIO, 0, cantidad = hacenFalta)
        val prepara = EquipoDeBuild.revisar(build("bardo-aspd"), 79, "Bard", conMaterial, d, zeny = 132_290)!!.lineas.first { it.ranura == RanuraDeBuild.CAPA }
        assertEquals(prepara.texto, EquipoDeBuild.Estado.PREPARAR, prepara.estado)
        assertEquals(HALCON, prepara.objeto)
        assertTrue("hasta +${prepara.refinarA}", prepara.refinarA in 1..4)
    }

    // ── Lo que mide el motor de caza con el equipo del informe: el refino es lo que hace rendir a los conjuntos ──

    /** [m] con [piezas] a +[r] en lugar de lo que lleva en esos lugares (la que ya tiene queda con su refino si es mayor). */
    private fun con(m: List<EnMochila>, piezas: List<Int>, r: Int): List<EnMochila> {
        var sale = m
        for (id in piezas) {
            val e = d.objeto(id)!!.equipo!!
            val ya = sale.firstOrNull { it.itemId == id }?.refino ?: 0
            sale = sale.filter { it.puesto.toInt() and e.donde == 0 } + pz(id, maxOf(r, ya))
        }
        return sale
    }
    private fun grupo(md: List<EnMochila>) = listOf(CazaEnGrupo.Miembro("Draus", draus(md), true, true, emptyList(), 602, pocion, md, 1_244_998),
        CazaEnGrupo.Miembro("SandSliner", sand(deSand), false, true, musical, 1015, pocion, deSand, 132_290))
    /** La medida con que se diseñaron las builds ([BuildsQueVanJuntas.tramos]): la mitad de los mapas de su nivel donde mejor le va; lo arriesgado, la mitad. */
    private fun medida(g: List<CazaEnGrupo.Miembro>): Double {
        val v = BuildsQueVanJuntas.mapasDelNivel(79, d).map { m ->
            val r = CazaEnGrupo.rendimiento(m, g, d, null, true, 1.0, emptySet())
            val e = r?.expHora?.values?.sum() ?: 0.0
            when { r == null -> 0.0; r.riesgo.orden <= Riesgo.POCIONES.orden -> e; r.riesgo == Riesgo.ARRIESGADO -> e / 2; else -> 0.0 }
        }.sortedDescending()
        return v.take((v.size + 1) / 2).average()
    }

    @Test fun `a +0 los conjuntos de Draus no le suben nada al grupo y refinados si`() {
        val conjuntos = listOf(BROQUEL_DE_PIEDRA, ODIN, MAGNI, FRICCO, HALCON)
        val (llevan, a0, a4, a7) = MotorDeCaza.aparte { listOf(medida(grupo(deDraus)), medida(grupo(con(deDraus, conjuntos, 0))), medida(grupo(con(deDraus, conjuntos, 4))),
            medida(grupo(con(deDraus, conjuntos, 7)))) }
        val texto = "lo que llevan %.0f k/h; con sus dos conjuntos a +0, %.0f; a +4, %.0f; a +7, %.0f".format(llevan / 1000, a0 / 1000, a4 / 1000, a7 / 1000)
        assertTrue("a +0, casi lo mismo que con el equipo del Edén: $texto", a0 < llevan * 1.05)
        assertTrue("a +4 (los pasos seguros), al menos un 8 % más: $texto", a4 > llevan * 1.08)
        assertTrue("y a +7, más todavía: $texto", a7 > a4 * 1.03)
    }

    private companion object {
        const val EDEN_IV = 15031; const val MANTO_EDEN = 2571
        const val ODIN = 2353; const val MAGNI = 5122; const val BROQUEL_DE_PIEDRA = 2114; const val FRICCO = 2417; const val HALCON = 2516
    }
}
