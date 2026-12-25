package roidle.nucleo

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * v1.368 (Angel, a «GrinSluner sigue sin buscar su conjunto: hace falta medir los conjuntos enteros con el motor de caza para cada personaje, como
 * ya se hace con las armas»: «Si mide los conjuntos»). Hasta la v1.366 un conjunto se valoraba con lo que vale cada bono, medido de a uno y en un
 * mapa: a GrinSluner (Cazador 94, con su Sacerdote) el conjunto que pide su build (Bendición de Odín + Calzado de Fricco + Bufanda de halcón) le
 * sube lo que rinde la caza del grupo un 10 % según el motor, y por esos pesos salía peor que su Manto de Vali +5 y sus Botas de Vidar +5: no lo
 * buscaba y, de haberlo tenido, se ponía una pieza sola. Con el equipo del informe de los cuatro.
 */
class ConjuntosMedidosV368Test {
    private val d = DatosDelJuego.delRecurso()
    private val pocion = Pociones.de(listOf(504, 503, 505), d)
    private var n = 0
    private fun p(id: Int, donde: Long, refino: Int = 0, cantidad: Int = 1) = EnMochila(++n, id, 5, cantidad, donde, refino)
    /** Una pieza puesta en su lugar (el de sus datos). */
    private fun pz(id: Int, refino: Int = 0) = p(id, d.objeto(id)!!.equipo!!.donde.toLong(), refino)
    private fun build(id: String) = d.builds.first { it.id == id }
    private fun nombre(id: Int) = d.objeto(id)!!.nombre

    /** Puño +10, Broquel +5, Uniforme del Edén IV, Manto del Edén II, Calzado [1] +7, Gorro de Magni +2, Máscara de gas y dos Correas de Matyr. */
    private val deDraus = listOf(p(1807, 2, 10), p(2103, 32, 5), pz(EDEN_IV), pz(2571), p(2404, 64, 7), pz(MAGNI, 2), pz(5005), p(2618, 8), p(2618, 128))
    /** Laúd oriental +7, Broquel +8, Uniforme del Edén IV, Manto del Edén II, Botas de Vidar +1, Gafas de protección +10, Hoja romántica, Correa de Matyr y Rosario. */
    private val deSand = listOf(p(1918, 2, 7), p(2103, 32, 8), pz(EDEN_IV), pz(2571), pz(VIDAR, 1), pz(2224, 10), pz(2270), p(2618, 8), p(2608, 128), p(1772, 32768, cantidad = 3000))
    /** Arco del Edén III, Uniforme del Edén IV, Manto de Vali +5, Botas de Vidar +5, Diadema de Fricca, Gafas de friki, dos accesorios y sus flechas. */
    private val deGrin = listOf(p(18106, 34), pz(EDEN_IV), pz(VALI, 5), pz(VIDAR, 5), pz(5124), pz(2243), pz(2262), p(2610, 8), p(2613, 128), p(1767, 32768, cantidad = 5000))
    private val deMorde = listOf(p(1658, 2), p(2114, 32, 8), pz(EDEN_IV), pz(VALI, 5), pz(VIDAR, 4), pz(5124, 4), pz(2243), pz(5113), p(2618, 8), p(2613, 128))
    private val musical = listOf(d.habilidad(316, 1, "Ataque Musical")!!)
    private val doble = listOf(d.habilidad(46, 10, "Disparo Doble")!!)
    private fun draus(m: List<EnMochila>) = Luchador.armar(79, Atributos(80, 64, 10, 15, 31, 1), 5567, emptyMap(), m, d, "Monk", sumarEquipo = true, nivelClase = 50)
    private fun sand(m: List<EnMochila>) = Luchador.armar(79, Atributos(1, 62, 30, 45, 69, 1), 4600, emptyMap(), m, d, "Bard", sumarEquipo = true, nivelClase = 50)
    private fun grin(m: List<EnMochila>) = Luchador.armar(94, Atributos(1, 73, 30, 14, 93, 36), 7102, emptyMap(), m, d, "Hunter", sumarEquipo = true, nivelClase = 50)
    private val morde = Luchador.armar(92, Atributos(85, 70, 30, 1, 25, 42), 6190, emptyMap(), deMorde, d, "Priest", sumarEquipo = true, nivelClase = 50)

    /** El grupo 1: Draus, que recibe los golpes, y SandSliner. */
    private fun grupo1(md: List<EnMochila> = deDraus, ms: List<EnMochila> = deSand) = listOf(
        CazaEnGrupo.Miembro("Draus", draus(md), true, true, emptyList(), 602, pocion, md, 1_244_998),
        CazaEnGrupo.Miembro("SandSliner", sand(ms), false, true, musical, 1015, pocion, ms, 132_290))
    /** El grupo 2: GrinSluner y MordeSlime, que solo apoya, con los buffs que le da. */
    private fun grupo2(mg: List<EnMochila> = deGrin): List<CazaEnGrupo.Miembro> {
        val da = mapOf(28 to 7, 34 to 10, 29 to 10, 74 to 5, 33 to 2, 73 to 10, 66 to 5, 75 to 5).mapValues { Buffs.Dado(it.value, true) }
        val con = Buffs.deGrupo(listOf(Buffs.Persona("GrinSluner", grin(mg), emptyMap(), emptyMap(), false, 682),
            Buffs.Persona("MordeSlime", Buffs.propios(morde, da, emptyMap()), da, emptyMap(), false, 1259)))
        return listOf(CazaEnGrupo.Miembro("GrinSluner", con.getValue("GrinSluner"), habilidades = doble, spMax = 682, pocion = pocion, mochila = mg, zeny = 9_579_484),
            CazaEnGrupo.Miembro("MordeSlime", con.getValue("MordeSlime"), ataca = false, spMax = 1259, mochila = deMorde, zeny = 11_138_460))
    }

    private var soloAntes = false
    @Before fun conSoloLaBuild() {
        soloAntes = EquipoDeBuild.soloLaBuild; EquipoDeBuild.soloLaBuild = true; PesosDeRunas.olvidar(); ArmaQueCae.olvidar(); ConjuntosMedidos.olvidar()
        // Lo que vale cada bono para cada uno, como lo mide la app: con su papel, donde cazaban.
        PesosDeRunas.guardar("monge-combo", PesosDeRunas.medir(draus(deDraus), "tur_dun03", d, null, emptySet(), pocion, 1.0, emptyList(), 602, true, 2)!!)
        PesosDeRunas.guardar("bardo-aspd", PesosDeRunas.medir(sand(deSand), "tur_dun03", d, null, emptySet(), pocion, 1.0, musical, 1015, false, 2)!!)
        PesosDeRunas.guardar("cacador-dex", PesosDeRunas.medir(grin(deGrin), "abyss_03", d, null, emptySet(), pocion, 1.0, doble, 682, false, 1)!!)
    }
    @After fun comoEstaba() { EquipoDeBuild.soloLaBuild = soloAntes; PesosDeRunas.olvidar(); ArmaQueCae.olvidar(); ConjuntosMedidos.olvidar() }

    /** Sin nada medido (se revisó y no hay conjunto que medir): como hasta la v1.366, con lo que vale cada bono. */
    private val porPesos = ConjuntosMedidos.Medidos(emptyMap())
    private fun medida(refinado: Double, comoEsta: Double? = null, actual: Double = 0.0, copias: Map<Int, Int> = emptyMap(), piezas: List<Int> = DE_FRICCO, mapas: Int = 9) =
        ConjuntosMedidos.Medida(refinado, comoEsta, actual, piezas.associateWith { 4 }, copias, mapas, true)
    private fun medidos(vararg m: Pair<List<Int>, ConjuntosMedidos.Medida>) = ConjuntosMedidos.Medidos(mapOf(*m))
    private fun buscaGrin(m: List<EnMochila>, c: ConjuntosMedidos.Medidos?) = EquipoDeBuild.paraFarmear(build("cacador-dex"), 94, "Hunter", m, d, conjuntos = c)
    private fun buscaDraus(m: List<EnMochila>, c: ConjuntosMedidos.Medidos?) = EquipoDeBuild.paraFarmear(build("monge-combo"), 79, "Monk", m, d, conjuntos = c)
    private fun guiaGrin(m: List<EnMochila>, c: ConjuntosMedidos.Medidos?, zeny: Long = 5_000_000) =
        EquipoDeBuild.revisar(build("cacador-dex"), 94, "Hunter", m, d, zeny, 0, true, conjuntos = c)!!.lineas
    private fun List<EquipoDeBuild.Linea>.de(r: RanuraDeBuild) = single { it.ranura == r }
    private fun List<EquipoDeBuild.Objetivo>.ids() = map { it.itemId }.toSet()
    private val LUGARES = listOf(RanuraDeBuild.ARMADURA, RanuraDeBuild.CAPA, RanuraDeBuild.CALZADO)

    // ---- La medida con el motor de caza, con el equipo del informe ----

    @Test fun `a GrinSluner con su Sacerdote el conjunto le sube la caza y por los pesos no lo buscaba`() {
        // Hasta la v1.366: ninguna de las tres.
        assertTrue(buscaGrin(deGrin, porPesos).toString(), buscaGrin(deGrin, porPesos).ids().none { it in DE_FRICCO })
        val m = ConjuntosMedidos.medir("GrinSluner", grupo2(), build("cacador-dex"), "Hunter", d)!!.getValue(DE_FRICCO)
        assertTrue("entero y refinado sube lo bastante para buscarlo: ${m.refinado}", m.refinado >= ConjuntosMedidos.PARA_BUSCAR)
        assertEquals("no lleva ninguna de sus piezas: lo que lleva es con lo que se compara", 0.0, m.actual, 1e-9)
        assertNull("le falta: no hay con las suyas", m.comoEsta)
        assertEquals("cada pieza, hasta donde sube sin riesgo", DE_FRICCO.associateWith { ArmaQueCae.refinoSeguro(d.objeto(it)!!.equipo!!, it, d) }, m.refinos)
        assertEquals(emptyMap<Int, Int>(), m.copias)
        assertTrue("con su grupo", m.grupo)
        assertEquals("la mitad de los mapas del nivel del que menos tiene", (BuildsQueVanJuntas.mapasDelNivel(92, d).size + 1) / 2, m.mapas)
        // Con la medida: las tres, con lo que sube entero repartido entre ellas.
        val busca = buscaGrin(deGrin, medidos(DE_FRICCO to m))
        for (id in DE_FRICCO) {
            val o = busca.single { it.itemId == id }
            assertEquals("es del conjunto Bendición de Odín + Calzado de Fricco + Bufanda de halcón (AGI +3 · HP % +5 · SP % +5): entero, con sus piezas a +4 " +
                "(pasos seguros), sube lo que rinde la caza del grupo un ${"%.0f".format(m.refinado)} % frente a lo que llevas, medido con el motor de caza en " +
                "${m.mapas} mapas de su nivel", o.razon)
            assertEquals(m.refinado / 3, o.mejora!!, 1e-9)
            assertTrue("alcanza para salir a buscarla", o.mejora!! >= PlanDeFarmeo.MEJORA_MINIMA)
        }
        // Y el panel las da por objetivo, con lo que sube el conjunto entero (antes: «se queda»).
        val lineas = guiaGrin(deGrin, medidos(DE_FRICCO to m))
        val sube = "sube lo que rinde la caza del grupo un ${"%.0f".format(m.refinado)} % frente a lo que llevas"
        val armadura = lineas.de(RanuraDeBuild.ARMADURA)
        assertEquals(EquipoDeBuild.Estado.CAE, armadura.estado); assertEquals(BENDICION, armadura.objeto)
        assertTrue(armadura.texto, armadura.texto.endsWith("(objetivo: es del conjunto Bendición de Odín + Calzado de Fricco + Bufanda de halcón, AGI +3 · HP % +5 · SP % +5; " +
            "tienes 0 de 3; entero $sube, medido con el motor de caza). Sola rinde menos que Uniforme del Edén IV, que se queda hasta tenerlo entero."))
        // Donde lo puesto es de su build (el Manto de Vali y las Botas de Vidar), sigue puesto y dice qué se busca para ese lugar.
        assertEquals("Manto de Vali +5: puesta; se queda hasta tener entero el conjunto Bendición de Odín + Calzado de Fricco + Bufanda de halcón, que $sube (medido con el " +
            "motor de caza; para este lugar busca Bufanda de halcón).", lineas.de(RanuraDeBuild.CAPA).texto)
        assertEquals(EquipoDeBuild.Estado.PUESTO, lineas.de(RanuraDeBuild.CAPA).estado)
        assertTrue(lineas.de(RanuraDeBuild.CALZADO).texto, lineas.de(RanuraDeBuild.CALZADO).texto.endsWith("para este lugar busca Calzado de Fricco)."))
        // Sin la medida, lo de siempre.
        assertEquals("Manto de Vali +5: puesta.", guiaGrin(deGrin, porPesos).de(RanuraDeBuild.CAPA).texto)
    }

    @Test fun `solo, sin su Sacerdote, el conjunto no le sube lo bastante`() {
        val solo = listOf(CazaEnGrupo.Miembro("GrinSluner", grin(deGrin), habilidades = doble, spMax = 682, pocion = pocion, mochila = deGrin, zeny = 9_579_484))
        val m = ConjuntosMedidos.medir("GrinSluner", solo, build("cacador-dex"), "Hunter", d)!!.getValue(DE_FRICCO)
        assertTrue("${m.refinado}", m.refinado < ConjuntosMedidos.PARA_BUSCAR)
        assertFalse(m.grupo)
        assertTrue(buscaGrin(deGrin, medidos(DE_FRICCO to m)).ids().none { it in DE_FRICCO })
    }

    @Test fun `el que solo apoya no se mide, y el que no esta en el grupo tampoco`() {
        assertNull(ConjuntosMedidos.medir("MordeSlime", grupo2(), build("sacerdote-critico"), "Priest", d))
        assertNull(ConjuntosMedidos.medir("Otro", grupo2(), build("cacador-dex"), "Hunter", d))
        assertNull("sin su mochila", ConjuntosMedidos.medir("GrinSluner", grupo2().map { it.copy(mochila = null) }, build("cacador-dex"), "Hunter", d))
    }

    @Test fun `a Draus le suben los dos conjuntos y juntos mas, y a SandSliner ninguno`() {
        val deDraus = ConjuntosMedidos.medir("Draus", grupo1(), build("monge-combo"), "Monk", d)!!
        val broquel = deDraus.getValue(DE_BROQUEL); val fricco = deDraus.getValue(DE_FRICCO); val juntos = deDraus.getValue(LOS_DOS)
        assertTrue("${broquel.refinado}", broquel.refinado >= ConjuntosMedidos.PARA_BUSCAR)
        assertTrue("${fricco.refinado}", fricco.refinado >= ConjuntosMedidos.PARA_BUSCAR)
        assertTrue("${juntos.refinado}", juntos.refinado >= maxOf(broquel.refinado, fricco.refinado) + ConjuntosMedidos.PARA_PONER)
        assertEquals("el Gorro de Magni +2 que ya lleva", mapOf(MAGNI to 2), broquel.copias)
        assertEquals("el suyo, hasta donde sube sin riesgo", 4, broquel.refinos[MAGNI])
        // A +0 no le suben nada (v1.365): por eso se miden refinados.
        val conTodo = this.deDraus + listOf(p(BROQUEL, 0), p(BENDICION, 0), p(FRICCO, 0), p(HALCON, 0))
        val aCero = ConjuntosMedidos.medir("Draus", grupo1(conTodo), build("monge-combo"), "Monk", d)!!.getValue(LOS_DOS)
        assertTrue("${aCero.comoEsta}", aCero.comoEsta!! < ConjuntosMedidos.PARA_PONER)
        assertEquals(juntos.refinado, aCero.refinado, 1e-6)
        // SandSliner pierde con ellos (su Uniforme del Edén le da la DES que le falta para su ataque).
        val deSand = ConjuntosMedidos.medir("SandSliner", grupo1(), build("bardo-aspd"), "Bard", d)!!
        assertTrue(deSand.toString(), deSand.isNotEmpty() && deSand.values.all { it.refinado < ConjuntosMedidos.PARA_PONER })
        val busca = EquipoDeBuild.paraFarmear(build("bardo-aspd"), 79, "Bard", this.deSand, d, conjuntos = ConjuntosMedidos.Medidos(deSand))
        assertTrue(busca.toString(), busca.none { "conjunto" in it.razon })
    }

    @Test fun `la DEF de las piezas puestas una tras otra es la de armarlo de cero`() {
        fun armado(m: List<EnMochila>, piezas: List<Pair<Int, Int>>): List<EnMochila> {
            var eq = m
            for ((id, refino) in piezas) { val donde = d.objeto(id)!!.equipo!!.donde; eq = eq.filter { !(it.equipado && it.puesto.toInt() and donde != 0) } + pz(id, refino) }
            return eq
        }
        fun encadenado(yo: Luchador, m: List<EnMochila>, piezas: List<Pair<Int, Int>>, sp: Int): Int {
            var puesto = ConjuntosMedidos.Puesto.de(yo, m, d)
            piezas.forEachIndexed { i, (id, refino) -> puesto = puesto.con(EnMochila(-1 - i, id, 5, 1, 0L, refino), d, sp)!! }
            return puesto.yo.defEquipo
        }
        // La proyección de una pieza trunca dos veces: con las tres del conjunto seguidas a +4 quedaban 36 de DEF en lugar de 39.
        for (refino in listOf(0, 4, 7)) {
            for (piezas in listOf(listOf(BROQUEL, BENDICION, MAGNI), DE_FRICCO, LOS_DOS).map { l -> l.map { it to refino } })
                assertEquals("Draus con $piezas", draus(armado(deDraus, piezas)).defEquipo, encadenado(draus(deDraus), deDraus, piezas, 602))
            val piezas = DE_FRICCO.map { it to refino }
            assertEquals("GrinSluner con $piezas", grin(armado(deGrin, piezas)).defEquipo, encadenado(grin(deGrin), deGrin, piezas, 682))
        }
        // Y lo que rinde así es lo de armarlo de cero: la medida no depende del orden ni de los redondeos.
        val mapas = BuildsQueVanJuntas.mapasDelNivel(79, d)
        fun valor(md: List<EnMochila>) = MotorDeCaza.aparte { ConjuntosMedidos.valor(grupo1(md), mapas, d, emptySet())!! }
        val m = ConjuntosMedidos.medir("Draus", grupo1(), build("monge-combo"), "Monk", d)!!.getValue(DE_BROQUEL)
        val deCero = (valor(armado(deDraus, listOf(BROQUEL to 4, BENDICION to 4, MAGNI to 4))) / valor(deDraus) - 1) * 100
        assertEquals(deCero, m.refinado, 1.0)
    }

    // ---- La lista de farmeo ----

    @Test fun `se sale a buscar desde un 5 por ciento, y lo empezado se termina desde un 3`() {
        assertTrue(buscaGrin(deGrin, medidos(DE_FRICCO to medida(4.9))).ids().none { it in DE_FRICCO })
        assertEquals(DE_FRICCO.toSet(), buscaGrin(deGrin, medidos(DE_FRICCO to medida(5.0))).ids().filter { it in DE_FRICCO }.toSet())
        // Con la Bendición ya en la mochila: las otras dos, desde un 3 %.
        val conUna = deGrin + p(BENDICION, 0)
        val copias = mapOf(BENDICION to 0)
        assertTrue(buscaGrin(conUna, medidos(DE_FRICCO to medida(2.9, copias = copias))).ids().none { it in DE_FRICCO })
        val busca = buscaGrin(conUna, medidos(DE_FRICCO to medida(3.5, copias = copias)))
        assertEquals(setOf(FRICCO, HALCON), busca.ids().filter { it in DE_FRICCO }.toSet())
        val o = busca.single { it.itemId == FRICCO }
        assertTrue(o.razon, o.razon.endsWith("sube lo que rinde la caza del grupo un 4 % frente a lo que llevas, medido con el motor de caza en 9 mapas de su nivel (ya tienes 1 de 3)"))
        assertEquals(3.5 / 2, o.mejora!!, 1e-9)
        // Lo último que se midió sirve para seguir buscando aunque después haya cambiado lo que tiene (le cayó una): se mide de nuevo en la revisión siguiente.
        assertEquals(setOf(FRICCO, HALCON), buscaGrin(conUna, medidos(DE_FRICCO to medida(6.0))).ids().filter { it in DE_FRICCO }.toSet())
    }

    @Test fun `la medida tambien dice que no`() {
        // Por los pesos, Draus buscaba el conjunto del Broquel de piedra (v1.365).
        val antes = buscaDraus(deDraus, porPesos)
        assertTrue(antes.toString(), antes.any { it.itemId == BROQUEL && it.razon.startsWith("es del conjunto") })
        // Si el motor dice que entero no le sube, no se busca como conjunto.
        val copias = mapOf(MAGNI to 2)
        val no = buscaDraus(deDraus, medidos(DE_BROQUEL to medida(-1.0, copias = copias, piezas = DE_BROQUEL, mapas = 12),
            DE_FRICCO to medida(1.0, mapas = 12), LOS_DOS to medida(2.0, copias = copias, piezas = LOS_DOS, mapas = 12)))
        assertTrue(no.toString(), no.none { "conjunto" in it.razon } && BROQUEL !in no.ids())
    }

    @Test fun `de dos que comparten una pieza se buscan los dos solo si juntos suben bastante mas`() {
        val copias = mapOf(MAGNI to 2)
        fun con(juntos: Double) = buscaDraus(deDraus, medidos(DE_BROQUEL to medida(10.0, copias = copias, piezas = DE_BROQUEL, mapas = 12),
            DE_FRICCO to medida(12.6, mapas = 12), LOS_DOS to medida(juntos, copias = copias, piezas = LOS_DOS, mapas = 12)))
        // Juntos un 16 %: las cuatro que le faltan (el Gorro de Magni ya lo lleva).
        val dos = con(16.3)
        for (id in listOf(BROQUEL, BENDICION, FRICCO, HALCON)) {
            val o = dos.single { it.itemId == id }
            assertEquals("es de los conjuntos Broquel de piedra + Bendición de Odín + Gorro de Magni (FUE +2 · DEF +5 · MDEF +5) y Bendición de Odín + Calzado de Fricco + " +
                "Bufanda de halcón (AGI +3 · HP % +5 · SP % +5): enteros, con sus piezas a +4 (pasos seguros), suben lo que rinde la caza del grupo un 16 % frente a lo " +
                "que llevas, medido con el motor de caza en 12 mapas de su nivel (ya tienes 1 de 5)", o.razon)
            assertTrue("${o.mejora}", o.mejora!! >= 16.3 / 4 - 1e-9)
        }
        // Juntos solo un 14 % (menos de 3 más que el mejor de los dos): ese, que son menos piezas que buscar.
        val uno = con(14.0)
        assertEquals(DE_FRICCO.toSet(), uno.filter { "conjunto" in it.razon }.ids())
        assertTrue(uno.single { it.itemId == FRICCO }.razon, uno.single { it.itemId == FRICCO }.razon.startsWith("es del conjunto Bendición de Odín + Calzado de Fricco + Bufanda de halcón"))
        assertTrue(BROQUEL !in uno.ids())
    }

    @Test fun `lo que ya se busca no se suelta ni se cambia porque la medida se mueva un poco`() {
        // Sin buscarlo todavía, un 4 % no alcanza; ya buscándolo, sí (hasta un 3 %).
        assertTrue(buscaGrin(deGrin, medidos(DE_FRICCO to medida(4.0))).ids().none { it in DE_FRICCO })
        assertEquals(DE_FRICCO.toSet(), buscaGrin(deGrin, medidos(DE_FRICCO to medida(4.0).copy(buscado = true))).ids().filter { it in DE_FRICCO }.toSet())
        assertTrue(buscaGrin(deGrin, medidos(DE_FRICCO to medida(2.9).copy(buscado = true))).ids().none { it in DE_FRICCO })
        // Draus: de un nivel a otro los dos juntos pasan de subir un 4 % más que el mejor de los dos a subir lo mismo. Si ya buscaba los dos, sigue.
        val copias = mapOf(MAGNI to 2)
        fun con(juntos: Double, yaLosDos: Boolean = false, yaUno: Boolean = false) = buscaDraus(deDraus, medidos(
            DE_BROQUEL to medida(3.8, copias = copias, piezas = DE_BROQUEL, mapas = 13),
            DE_FRICCO to medida(9.6, mapas = 13).copy(buscado = yaUno),
            LOS_DOS to medida(juntos, copias = copias, piezas = LOS_DOS, mapas = 13).copy(buscado = yaLosDos))).filter { "conjunto" in it.razon }.ids()
        val lasCuatro = setOf(BROQUEL, BENDICION, FRICCO, HALCON)
        assertEquals("sin venir buscando ninguno: el de menos piezas", DE_FRICCO.toSet(), con(9.7))
        assertEquals("ya buscaba los dos: sigue con los dos", lasCuatro, con(9.7, yaLosDos = true))
        // Y al revés: si buscaba uno, pasa a los dos solo si suben un 3 % más.
        assertEquals(DE_FRICCO.toSet(), con(12.5, yaUno = true))
        assertEquals(lasCuatro, con(12.7, yaUno = true))
        // Si lo que buscaba deja de subir lo bastante, lo deja, y busca el otro si ese sí llega.
        assertEquals(DE_FRICCO.toSet(), con(2.0, yaLosDos = true))
    }

    @Test fun `con uno ya entero en la mochila, el otro se compara con ese`() {
        // Tiene el Broquel de piedra y la Bendición de Odín en la mochila (y el Gorro de Magni puesto): ese conjunto ya lo puede llevar.
        val m = deDraus + listOf(p(BROQUEL, 0), p(BENDICION, 0))
        val delBroquel = mapOf(MAGNI to 2, BROQUEL to 0, BENDICION to 0)
        fun con(juntos: Double) = buscaDraus(m, medidos(DE_BROQUEL to medida(10.0, 0.0, copias = delBroquel, piezas = DE_BROQUEL, mapas = 12),
            DE_FRICCO to medida(12.6, copias = mapOf(BENDICION to 0), mapas = 12), LOS_DOS to medida(juntos, copias = delBroquel, piezas = LOS_DOS, mapas = 12)))
        // Los dos juntos suben un 6 % más que el que ya tiene: se buscan las dos que faltan.
        val busca = con(16.3)
        assertEquals(setOf(FRICCO, HALCON), busca.filter { "conjunto" in it.razon }.ids())
        val o = busca.single { it.itemId == HALCON }
        assertTrue(o.razon, o.razon.endsWith("enteros, con sus piezas a +4 (pasos seguros), suben lo que rinde la caza del grupo un 6 % frente al que ya tienes entero, " +
            "medido con el motor de caza en 12 mapas de su nivel (ya tienes 3 de 5)"))
        assertEquals(6.3 / 2, o.mejora!!, 1e-9)
        // Si juntos apenas suben más que el que ya tiene, no.
        assertTrue(con(12.9).none { "conjunto" in it.razon })
    }

    // ---- La guía: lo que se pone ----

    @Test fun `con el conjunto entero en la mochila se lo pone de una vez`() {
        val m = deGrin + listOf(p(BENDICION, 0), p(FRICCO, 0), p(HALCON, 0))
        val copias = DE_FRICCO.associateWith { 0 }
        // Hasta la v1.366 (pieza por pieza): la Bendición sola; el Manto de Vali +5 y las Botas de Vidar +5 se quedaban, y el conjunto no se armaba.
        val antes = guiaGrin(m, porPesos)
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA, antes.de(RanuraDeBuild.ARMADURA).estado)
        assertEquals(listOf(VALI, VIDAR), listOf(antes.de(RanuraDeBuild.CAPA), antes.de(RanuraDeBuild.CALZADO)).map { it.objeto })
        assertTrue(antes.all { it.conConjunto == 0 })
        // Medido: entero, con las suyas como están, sube un 10 %.
        val lineas = guiaGrin(m, medidos(DE_FRICCO to medida(10.2, 10.2, 0.0, copias)))
        for ((r, id) in LUGARES.zip(listOf(BENDICION, HALCON, FRICCO))) {
            val l = lineas.de(r)
            assertEquals(EquipoDeBuild.Estado.EN_MOCHILA, l.estado); assertEquals(id, l.objeto)
            assertEquals("la de la mochila", m.single { it.itemId == id }.indice, l.indice)
            assertEquals("armadura, capa y calzado", 16 or 4 or 64, l.conConjunto)
            assertTrue(l.texto, l.texto.endsWith("la tienes en la mochila; me la pongo: el conjunto Bendición de Odín + Calzado de Fricco + Bufanda de halcón entero sube lo que " +
                "rinde la caza del grupo un 10 % frente a lo que llevas, medido con el motor de caza."))
        }
        // Y ya no se buscan ni ellas ni el Manto de Morfeo para el lugar de la capa.
        assertTrue(buscaGrin(m, medidos(DE_FRICCO to medida(10.2, 10.2, 0.0, copias))).ids().none { it in DE_FRICCO || it == 2518 })
        // Si con las suyas como están no llega a un 3 %, no se lo pone así.
        assertTrue(guiaGrin(m, medidos(DE_FRICCO to medida(2.9, 2.9, 0.0, copias))).none { it.conConjunto != 0 })
    }

    @Test fun `el que lleva entero no se desarma pieza por pieza`() {
        // Lleva el conjunto a +0, con el Uniforme del Edén, el Manto de Vali +5 y las Botas de Vidar +5 en la mochila.
        val m = deGrin.map { if (it.itemId in setOf(EDEN_IV, VALI, VIDAR)) it.copy(puesto = 0L) else it } + listOf(pz(BENDICION), pz(FRICCO), pz(HALCON))
        val copias = DE_FRICCO.associateWith { 0 }
        fun entero(l: List<EquipoDeBuild.Linea>) = LUGARES.all { r -> l.de(r).let { it.estado == EquipoDeBuild.Estado.PUESTO && it.objeto in DE_FRICCO && it.conConjunto == 84 } }
        fun desarmado(l: List<EquipoDeBuild.Linea>) = l.de(RanuraDeBuild.CAPA).let { it.estado == EquipoDeBuild.Estado.EN_MOCHILA && it.objeto == VALI } &&
            l.de(RanuraDeBuild.CALZADO).let { it.estado == EquipoDeBuild.Estado.EN_MOCHILA && it.objeto == VIDAR }
        // Hasta la v1.366 (pieza por pieza): volvía al Manto de Vali y a las Botas de Vidar.
        assertTrue(desarmado(guiaGrin(m, porPesos)))
        // Medido con lo que lleva: se queda.
        val medido = guiaGrin(m, medidos(DE_FRICCO to medida(12.0, 10.0, 10.0, copias)))
        assertTrue(medido.toString(), entero(medido))
        assertEquals("Bufanda de halcón: puesta (va con el conjunto Bendición de Odín + Calzado de Fricco + Bufanda de halcón entero, que es como más le rinde según el " +
            "motor de caza).", medido.de(RanuraDeBuild.CAPA).texto)
        // Aunque rinda un poco menos que lo de la mochila: lo que la app quita no vuelve en un día.
        assertTrue(entero(guiaGrin(m, medidos(DE_FRICCO to medida(0.0, -2.9, -2.9, copias)))))
        // Si rinde claramente menos (un 3 %), decide pieza por pieza como siempre.
        assertTrue(desarmado(guiaGrin(m, medidos(DE_FRICCO to medida(-1.0, -4.0, -4.0, copias)))))
        // Los primeros minutos después de abrir la app (todavía no se revisó a nadie con su build): se queda hasta que se mida.
        assertNull(ConjuntosMedidos.de("cacador-dex", "Hunter", 94))
        val alAbrir = guiaGrin(m, null)
        assertTrue(alAbrir.toString(), entero(alAbrir))
        assertEquals("Bufanda de halcón: puesta (va con el conjunto Bendición de Odín + Calzado de Fricco + Bufanda de halcón entero, que pide su build).",
            alAbrir.de(RanuraDeBuild.CAPA).texto)
        // Con una medida de antes de tenerlo (otras copias): también, hasta que se mida de nuevo.
        assertTrue(entero(guiaGrin(m, medidos(DE_FRICCO to medida(12.0)))))
        // Y con el conjunto puesto y medido no busca nada para esos lugares.
        assertTrue(buscaGrin(m, medidos(DE_FRICCO to medida(12.0, 10.0, 10.0, copias))).none { it.ranura in LUGARES })
    }

    @Test fun `si le falta refino lo refina antes en la mochila, y sin material dice lo que pide`() {
        val m = deGrin + listOf(p(BENDICION, 0), p(FRICCO, 0), p(HALCON, 0))
        val copias = DE_FRICCO.associateWith { 0 }
        // A +0 no le sube; a +4, un 10 %.
        val c = medidos(DE_FRICCO to medida(10.2, 1.0, 0.0, copias))
        // Sin Elunium ni zeny: lo puesto se queda y dice qué pide.
        val sin = guiaGrin(m, c, 0)
        for ((r, id) in LUGARES.zip(listOf(EDEN_IV, VALI, VIDAR))) {
            assertEquals(EquipoDeBuild.Estado.SE_QUEDA, sin.de(r).estado); assertEquals(id, sin.de(r).objeto)
        }
        assertEquals("Manto de Vali +5: se queda hasta refinar Bufanda de halcón, que ya tienes en la mochila, a +4 con pasos seguros (pide 8 Elunium y 8,000 z), para " +
            "ponerme el conjunto Bendición de Odín + Calzado de Fricco + Bufanda de halcón entero: con sus piezas a su refino seguro sube lo que rinde la caza del grupo " +
            "un 10 % (medido con el motor de caza).", sin.de(RanuraDeBuild.CAPA).texto)
        // Con el material: las refina en la mochila (la forja lo hace con [EquipoDeBuild.preparacion]).
        val conMaterial = m + p(ELUNIUM, 0, cantidad = 30)
        val con = EquipoDeBuild.revisar(build("cacador-dex"), 94, "Hunter", conMaterial, d, 5_000_000, 0, true, conjuntos = c)!!
        for ((r, id) in LUGARES.zip(listOf(BENDICION, HALCON, FRICCO))) {
            val l = con.lineas.de(r)
            assertEquals(EquipoDeBuild.Estado.PREPARAR, l.estado); assertEquals(id, l.objeto); assertEquals(4, l.refinarA)
        }
        assertEquals("Bufanda de halcón: la tienes en la mochila; la refino ahí a +4 (pasos seguros, con el material que ya tiene) para ponerme el conjunto Bendición de " +
            "Odín + Calzado de Fricco + Bufanda de halcón entero: con sus piezas a su refino seguro sube lo que rinde la caza del grupo un 10 % (medido con el motor de " +
            "caza).", con.lineas.de(RanuraDeBuild.CAPA).texto)
        val prep = EquipoDeBuild.preparacion(con, d)
        assertEquals(DE_FRICCO.map { id -> conMaterial.single { it.itemId == id }.indice }.toSet(), prep.piezas.keys)
        assertTrue(prep.piezas.values.all { it == 4 })
        assertEquals("lo puesto en esos lugares ya no se refina", (16 or 4 or 64).toLong(), prep.reemplazar)
        // Ya a +4 (medido de nuevo con esas copias): se lo pone entero.
        val refinadas = deGrin + listOf(p(BENDICION, 0, 4), p(FRICCO, 0, 4), p(HALCON, 0, 4))
        val listo = guiaGrin(refinadas, medidos(DE_FRICCO to medida(10.2, 10.2, 0.0, DE_FRICCO.associateWith { 4 })))
        assertTrue(listo.toString(), LUGARES.all { r -> listo.de(r).let { it.estado == EquipoDeBuild.Estado.EN_MOCHILA && it.conConjunto == 84 } })
        assertTrue(listo.de(RanuraDeBuild.CAPA).texto, listo.de(RanuraDeBuild.CAPA).texto.startsWith("Bufanda de halcón +4: la tienes en la mochila; me la pongo: el conjunto"))
    }

    @Test fun `el conjunto se pone entero o no se pone`() {
        val m = deGrin + listOf(p(BENDICION, 0), p(FRICCO, 0), p(HALCON, 0))
        ConjuntosMedidos.guardar("cacador-dex", "GrinSluner", "Hunter", 94, mapOf(DE_FRICCO to medida(10.2, 10.2, 0.0, DE_FRICCO.associateWith { 0 })))
        fun siguiente(mochila: List<EnMochila> = m, fijas: Int = 0, todaviaNo: (EnMochila) -> Boolean = { false }) =
            DeLaMochila.siguiente(build("cacador-dex"), 94, "Hunter", mochila, d, 5_000_000, 0, true, null, "", fijas, todaviaNo = todaviaNo) { _, _ -> false }
        // Una tras otra, las tres.
        var mochila = m
        val puestas = ArrayList<Int>()
        repeat(3) {
            val s = siguiente(mochila)!!
            assertTrue(s.texto, "me la pongo: el conjunto" in s.texto)
            puestas += s.objeto
            mochila = mochila.map { o -> if (o.indice == s.indice) o.copy(puesto = s.donde.toLong()) else if (o.equipado && o.puesto.toInt() and s.donde != 0) o.copy(puesto = 0L) else o }
        }
        assertEquals(DE_FRICCO.toSet(), puestas.toSet())
        assertNull("y con las tres puestas, nada más (no vuelve a lo de antes)", siguiente(mochila))
        // Si a una la app se la quitó hace poco, no se pone ninguna de las otras: a medias no da su bono y pierde lo que llevaba.
        assertNull(siguiente(todaviaNo = { it.itemId == HALCON }))
        // Si el mapa fija uno de sus lugares (el equipo según el mapa), tampoco.
        assertNull(siguiente(fijas = 4))
        // Un lugar fijo que no es del conjunto no estorba.
        assertNotNull(siguiente(fijas = 256))
    }

    // ---- Lo guardado ----

    @Test fun `lo medido se guarda por build y personaje`() {
        assertNull("nadie revisado todavía", ConjuntosMedidos.de("cacador-dex", "Hunter", 94))
        assertNull(ConjuntosMedidos.de(null, "Hunter", 94))
        // Revisado y sin nada que medir (el que solo apoya): no es lo mismo que sin revisar.
        ConjuntosMedidos.guardar("sacerdote-critico", "MordeSlime", "Priest", 92, emptyMap())
        assertNotNull(ConjuntosMedidos.de("sacerdote-critico", "Priest", 92))
        assertNull(ConjuntosMedidos.de("sacerdote-critico", "Priest", 92)!!.ultima(DE_FRICCO))
        // De la misma build, clase y nivel (o hasta 3 de distancia).
        ConjuntosMedidos.guardar("cacador-dex", "GrinSluner", "Hunter", 94, mapOf(DE_FRICCO to medida(10.0)), ahora = 1_000)
        assertEquals(10.0, ConjuntosMedidos.de("cacador-dex", "Hunter", 94)!!.ultima(DE_FRICCO)!!.refinado, 0.0)
        assertEquals(10.0, ConjuntosMedidos.de("cacador-dex", "Hunter", 97)!!.ultima(DE_FRICCO)!!.refinado, 0.0)
        assertNull(ConjuntosMedidos.de("cacador-dex", "Hunter", 98))
        assertNull(ConjuntosMedidos.de("cacador-dex", "Sniper", 94))
        assertNull(ConjuntosMedidos.de("cacador-crit", "Hunter", 94))
        // Otro con la misma build: cada uno con lo suyo. La guía decide con lo medido con las mismas copias que tiene; la lista, con lo más cercano.
        ConjuntosMedidos.guardar("cacador-dex", "Otro", "Hunter", 96, mapOf(DE_FRICCO to medida(2.0, 2.0, 0.0, DE_FRICCO.associateWith { 4 })), ahora = 2_000)
        val de94 = ConjuntosMedidos.de("cacador-dex", "Hunter", 94)!!
        assertEquals("el de su nivel primero", 10.0, de94.ultima(DE_FRICCO)!!.refinado, 0.0)
        assertEquals(2.0, de94.exacta(DE_FRICCO, DE_FRICCO.associateWith { 4 })!!.refinado, 0.0)
        assertEquals(10.0, de94.exacta(DE_FRICCO, emptyMap())!!.refinado, 0.0)
        assertNull("con otras copias no hay medida exacta", de94.exacta(DE_FRICCO, mapOf(BENDICION to 0)))
        assertEquals("pero sí la última", 10.0, de94.ultima(DE_FRICCO, mapOf(BENDICION to 0))!!.refinado, 0.0)
        assertEquals(2.0, ConjuntosMedidos.de("cacador-dex", "Hunter", 96)!!.ultima(DE_FRICCO)!!.refinado, 0.0)
        // Al medirlo de nuevo, lo suyo de antes se reemplaza.
        ConjuntosMedidos.guardar("cacador-dex", "GrinSluner", "Hunter", 94, mapOf(DE_FRICCO to medida(7.0)), ahora = 3_000)
        assertEquals(7.0, ConjuntosMedidos.de("cacador-dex", "Hunter", 94)!!.ultima(DE_FRICCO)!!.refinado, 0.0)
        assertNull(ConjuntosMedidos.de("cacador-dex", "Hunter", 94)!!.exacta(DE_FRICCO, emptyMap())?.takeIf { it.refinado == 10.0 })
    }

    @Test fun `dos con la misma build no se leen lo del otro`() {
        // Dos Cazadores con la misma build y el mismo nivel: a una, con su Sacerdote, el conjunto le sube un 10 %; a la otra, que caza sola, un 1 %.
        val deLaOtra = deGrin.map { if (it.itemId == VALI) it.copy(refino = 7) else it }
        fun guardar(nombre: String, sube: Double, m: List<EnMochila>, ahora: Long) =
            ConjuntosMedidos.guardar("cacador-dex", nombre, "Hunter", 94, mapOf(DE_FRICCO to medida(sube)), ahora, m)
        // Cualquiera que se haya revisado última, cada una lee lo suyo (antes mandaba la más nueva: la última de la vuelta).
        for (primero in listOf(true, false)) {
            ConjuntosMedidos.olvidar()
            if (primero) { guardar("GrinSluner", 10.0, deGrin, 1_000); guardar("Otra", 1.0, deLaOtra, 2_000) }
            else { guardar("Otra", 1.0, deLaOtra, 1_000); guardar("GrinSluner", 10.0, deGrin, 2_000) }
            assertTrue("GrinSluner busca su conjunto", buscaGrin(deGrin, null).ids().containsAll(DE_FRICCO))
            assertTrue("la otra no: a ella no le sube", buscaGrin(deLaOtra, null).none { "conjunto" in it.razon })
            assertEquals(1.0, ConjuntosMedidos.de("cacador-dex", "Hunter", 94, deLaOtra)!!.ultima(DE_FRICCO)!!.refinado, 0.0)
        }
        // El que solo apoya se guarda sin nada: sigue con lo que vale cada bono, no con lo que se midió de otro con su build.
        ConjuntosMedidos.guardar("cacador-dex", "Otra", "Hunter", 94, emptyMap(), 3_000, deLaOtra)
        assertNull(ConjuntosMedidos.de("cacador-dex", "Hunter", 94, deLaOtra)!!.ultima(DE_FRICCO))
        assertEquals(buscaGrin(deLaOtra, porPesos).ids(), buscaGrin(deLaOtra, null).ids())
        // Recién cambiada (todavía no se midió con lo que lleva ahora), lo último medido para su build, como antes.
        val cambiada = deLaOtra.map { if (it.itemId == VIDAR) it.copy(refino = 6) else it }
        assertEquals(10.0, ConjuntosMedidos.de("cacador-dex", "Hunter", 94, cambiada)!!.ultima(DE_FRICCO)!!.refinado, 0.0)
        // La munición no cuenta (cambia con el mapa).
        assertNull(ConjuntosMedidos.de("cacador-dex", "Hunter", 94, deLaOtra.map { if (it.itemId == 1767) it.copy(itemId = 1752) else it })!!.ultima(DE_FRICCO))
    }

    @Test fun `no se mide de nuevo cada vez, ni cuando uno del grupo sale un rato`() {
        var veces = 0
        fun mide(clave: String, con: Set<String>, ahora: Long) = ConjuntosMedidos.medirGuardado("GrinSluner", clave, con, ahora) { veces++; mapOf(DE_FRICCO to medida(veces.toDouble())) }
        val grupo = setOf("GrinSluner", "MordeSlime"); val solo = setOf("GrinSluner")
        val minuto = 60_000L
        assertEquals(1.0, mide("a", grupo, 0)!!.getValue(DE_FRICCO).refinado, 0.0)
        assertEquals("lo mismo puesto: no se mide de nuevo", 1.0, mide("a", grupo, 10 * minuto)!!.getValue(DE_FRICCO).refinado, 0.0)
        // El Sacerdote va a la tienda o se reconecta: vale lo medido con él (solo, el conjunto le sube mucho menos y dejaría de buscarlo).
        assertEquals(1.0, mide("b", solo, 12 * minuto)!!.getValue(DE_FRICCO).refinado, 0.0)
        assertEquals(1.0, mide("b", solo, 39 * minuto)!!.getValue(DE_FRICCO).refinado, 0.0)
        // Media hora después de la última vez que cazaron juntos, ya caza solo: se mide así.
        assertEquals(2.0, mide("b", solo, 41 * minuto)!!.getValue(DE_FRICCO).refinado, 0.0)
        // Vuelve el Sacerdote: otra vez con el grupo.
        assertEquals(3.0, mide("a", grupo, 42 * minuto)!!.getValue(DE_FRICCO).refinado, 0.0)
        // Cambia lo que lleva: se mide de nuevo. Y a la media hora, aunque nada cambie.
        assertEquals(4.0, mide("c", grupo, 43 * minuto)!!.getValue(DE_FRICCO).refinado, 0.0)
        assertEquals(4.0, mide("c", grupo, 72 * minuto)!!.getValue(DE_FRICCO).refinado, 0.0)
        assertEquals(5.0, mide("c", grupo, 74 * minuto)!!.getValue(DE_FRICCO).refinado, 0.0)
        assertEquals(5, veces)
    }

    @Test fun `con que se midio cambia con lo que lleva, las piezas del conjunto en la mochila y el grupo, y no con la municion`() {
        val b = build("cacador-dex")
        fun clave(m: List<EnMochila>, grupo: List<CazaEnGrupo.Miembro> = grupo2(m)) = ConjuntosMedidos.clave("GrinSluner", grupo, b, "Hunter", d, emptySet())
        val base = clave(deGrin)
        assertEquals(base, clave(deGrin.toList()))
        assertEquals("otras flechas (cambian con el mapa)", base, clave(deGrin.map { if (it.itemId == 1767) it.copy(itemId = 1752) else it }))
        assertEquals("algo que no es de un conjunto, en la mochila", base, clave(deGrin + p(ELUNIUM, 0, cantidad = 5)))
        assertTrue("le cae una del conjunto", base != clave(deGrin + p(BENDICION, 0)))
        assertTrue("la refina", clave(deGrin + p(BENDICION, 0)) != clave(deGrin + p(BENDICION, 0, 4)))
        assertTrue("refina algo puesto", base != clave(deGrin.map { if (it.itemId == VALI) it.copy(refino = 6) else it }))
        assertTrue("caza solo", base != clave(deGrin, grupo2().take(1)))
        // Su SP máximo sube y baja con los buffs: no es otra medida.
        assertEquals(base, clave(deGrin, grupo2().map { if (it.nombre == "GrinSluner") it.copy(spMax = it.spMax + 60) else it }))
    }

    // ---- El Director ----

    @Test fun `el Director mide con su grupo, lo guarda y lo dice, y la lista de farmeo lo usa`() {
        val b = build("cacador-dex")
        fun evaluar(grupo: List<CazaEnGrupo.Miembro>?, guardar: Boolean = true) = DirectorDeEquipo.evaluar("GrinSluner", grin(deGrin), "Hunter", b, false, "abyss_03", deGrin, d, null,
            9_579_484, 50_000, 50.0, 5, emptySet(), pocion, 1.0, doble, 682, recibeGolpes = false, atacantes = 1, guardarPesos = guardar, grupo = grupo)
        // Sin saber con quién caza (una prueba, o va con alguien que no lleva la app): no se mide.
        val sin = evaluar(null)
        assertNull(ConjuntosMedidos.de(b.id, "Hunter", 94))
        assertTrue(sin.notas.none { it.startsWith("Conjunto ") })
        // Sin guardar (lo que no es la revisión de la vuelta): se mide para esa revisión y nada más.
        evaluar(grupo2(), guardar = false)
        assertNull(ConjuntosMedidos.de(b.id, "Hunter", 94))
        ConjuntosMedidos.olvidar()
        val inf = evaluar(grupo2())
        val m = ConjuntosMedidos.de(b.id, "Hunter", 94)!!.exacta(DE_FRICCO, emptyMap())!!
        assertTrue("${m.refinado}", m.refinado >= ConjuntosMedidos.PARA_BUSCAR && m.grupo)
        assertTrue("queda dicho que lo busca, para la vez siguiente", m.buscado)
        assertEquals("Conjunto Bendición de Odín + Calzado de Fricco + Bufanda de halcón, medido con el motor de caza en ${m.mapas} mapas con su grupo: entero y refinado " +
            "${"%+.0f".format(m.refinado)} %; lo que llevas +0 %. Lo busca.", inf.notas.single { it.startsWith("Conjunto ") })
        assertTrue("y sigue dicho en la revisión siguiente", evaluar(grupo2()).let { ConjuntosMedidos.deNombre(b.id, "GrinSluner")!!.getValue(DE_FRICCO).buscado })
        // La lista de farmeo (que no sabe con quién caza) lo toma de lo guardado.
        val busca = PlanDeFarmeo.piezas(PlanDeFarmeo.Integrante("GrinSluner", grin(deGrin), "Hunter", b, deGrin, false), d)
        assertTrue(busca.toString(), DE_FRICCO.all { id -> busca.any { it.itemId == id } })
        // Su Sacerdote sale un rato (la tienda, una reconexión): vale lo medido con él, y lo sigue buscando.
        val elSolo = listOf(CazaEnGrupo.Miembro("GrinSluner", grin(deGrin), habilidades = doble, spMax = 682, pocion = pocion, mochila = deGrin, zeny = 9_579_484))
        evaluar(elSolo)
        assertTrue(ConjuntosMedidos.deNombre(b.id, "GrinSluner")!!.getValue(DE_FRICCO).let { it.buscado && it.grupo })
        // Si caza solo de verdad (sin nada medido con su grupo en la última media hora), el conjunto le sube mucho menos: deja de buscarlo aunque lo
        // viniera buscando.
        ConjuntosMedidos.olvidar()
        ConjuntosMedidos.guardar(b.id, "GrinSluner", "Hunter", 94, mapOf(DE_FRICCO to medida(10.0).copy(buscado = true)))
        val solo = evaluar(elSolo)
        assertFalse(ConjuntosMedidos.deNombre(b.id, "GrinSluner")!!.getValue(DE_FRICCO).let { it.buscado || it.grupo })
        assertTrue(solo.notas.single { it.startsWith("Conjunto ") }, solo.notas.single { it.startsWith("Conjunto ") }.endsWith("lo que llevas +0 %."))
        assertTrue(PlanDeFarmeo.piezas(PlanDeFarmeo.Integrante("GrinSluner", grin(deGrin), "Hunter", b, deGrin, false), d).none { it.itemId in DE_FRICCO })
        ConjuntosMedidos.olvidar(); evaluar(grupo2())
        // El que solo apoya: revisado, sin nada medido (sigue con lo que vale cada bono).
        DirectorDeEquipo.evaluar("MordeSlime", morde, "Priest", build("sacerdote-critico"), true, "abyss_03", deMorde, d, null, 11_138_460, 50_000, 50.0, 5, emptySet(),
            pocion, 1.0, null, 1259, recibeGolpes = false, guardarPesos = true, grupo = grupo2())
        assertNull(ConjuntosMedidos.de("sacerdote-critico", "Priest", 92)!!.ultima(DE_FRICCO))
    }

    @Test fun `queda dicho si una pieza cae en un mapa que todavia no le abre`() {
        // Draus (79) busca sus dos conjuntos; la Bendición de Odín solo cae en el Santuario de Odín (3), que abre en el 89: las demás se van juntando.
        val b = build("monge-combo")
        val inf = DirectorDeEquipo.evaluar("Draus", draus(deDraus), "Monk", b, false, BuildsQueVanJuntas.mapasDelNivel(79, d).first(), deDraus, d, null,
            1_244_998, 50_000, 50.0, 5, emptySet(), pocion, 1.0, emptyList(), 602, recibeGolpes = true, atacantes = 2, guardarPesos = true, grupo = grupo1())
        val notas = inf.notas.filter { it.startsWith("Conjunto ") }
        assertEquals(3, notas.size)
        val losDos = ConjuntosMedidos.deNombre(b.id, "Draus")!!.getValue(LOS_DOS)
        assertTrue(losDos.buscado)
        assertEquals("Conjunto Broquel de piedra + Bendición de Odín + Calzado de Fricco + Bufanda de halcón + Gorro de Magni, medido con el motor de caza en " +
            "${losDos.mapas} mapas con su grupo: entero y refinado ${"%+.0f".format(losDos.refinado)} %; lo que llevas +0 %. Lo busca. Bendición de Odín cae en " +
            "Santuario de Odín (3), que abre en el nivel 89: hasta entonces junta las demás.", notas.single { "Lo busca" in it })
        assertTrue(notas.toString(), notas.filter { "Lo busca" !in it }.all { it.endsWith("lo que llevas +0 %.") })
        // Con el mapa ya abierto no hay nada que decir (GrinSluner, 94: su nota termina en «Lo busca.»).
        val c = EquipoDeBuild.conjuntosPorMedir(b, 89, "Monk", deDraus, d).single().candidatos
        assertTrue(c.all { EquipoDeBuild.todaviaNoCae(it, 89, d) == null })
        assertEquals(Triple(BENDICION, "Santuario de Odín (3)", 89), EquipoDeBuild.todaviaNoCae(c.first(), 88, d))
    }

    private companion object {
        const val BENDICION = 2353; const val FRICCO = 2417; const val HALCON = 2516; const val BROQUEL = 2114; const val MAGNI = 5122
        const val EDEN_IV = 15031; const val VALI = 2517; const val VIDAR = 2418; const val ELUNIUM = 985
        /** Bendición de Odín + Calzado de Fricco + Bufanda de halcón (AGI +3, HP +5 %, SP +5 %), como se guarda: sus piezas en orden. */
        val DE_FRICCO = listOf(BENDICION, FRICCO, HALCON)
        /** Broquel de piedra + Bendición de Odín + Gorro de Magni (FUE +2, DEF +5, MDEF +5). */
        val DE_BROQUEL = listOf(BROQUEL, BENDICION, MAGNI)
        /** Los dos, que comparten la Bendición de Odín y caben juntos. */
        val LOS_DOS = listOf(BROQUEL, BENDICION, FRICCO, HALCON, MAGNI)
    }
}
