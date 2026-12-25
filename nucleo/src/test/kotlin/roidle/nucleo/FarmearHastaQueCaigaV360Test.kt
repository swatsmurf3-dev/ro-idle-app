package roidle.nucleo

import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.360 (Angel, con la v311: «al activar la opción de farmear equipo en los 2 grupos solo 1 grupo va a hacerlo. Pero dejan de conseguir el equipo tras
 * cierto tiempo y deberían dejar de hacerlo hasta conseguirlo en el personaje indicado» y «si los 2 grupos tienen esa opción activada es que vayan los
 * 2 grupos a conseguir sus cosas, no de uno en uno»). Sus cuatro personajes, con lo que llevaban puesto en ese informe:
 * - Draus (Monje 79) y SandSliner (Bardo 79), el grupo del autopiloto: salieron a la Fábrica de Robots (2) y a los 15 minutos la app los sacó porque
 *   la cuenta del riesgo pasó a «el grupo aguanta apenas», sin que nadie hubiera muerto; la Dactilera de SandSliner «no compensaba».
 * - GrinSluner (Cazador 94) y MordeSlime (Sacerdote 92), el grupo que lleva otra de sus cuentas: no salieron nunca; su Dactilera caía una cada 6 h y
 *   su arco, una cada 8, y hacía falta una cada 5.
 */
class FarmearHastaQueCaigaV360Test {
    private val d = DatosDelJuego.delRecurso()
    private val DACTILERA = 2619; private val ARCO_ORCO = 1734; private val VIDAR = 2418
    private val pocion = Pociones.de(listOf(504, 503, 505), d)
    private var n = 0
    private fun p(id: Int, donde: Long, refino: Int = 0, cantidad: Int = 1) = EnMochila(++n, id, 5, cantidad, donde, refino)
    /** Una pieza puesta en su lugar (el de sus datos). */
    private fun pz(id: Int, refino: Int = 0) = p(id, d.objeto(id)!!.equipo!!.donde.toLong(), refino)
    private fun build(id: String) = d.builds.first { it.id == id }

    private var soloAntes = false
    @Before fun conSoloLaBuild() { soloAntes = EquipoDeBuild.soloLaBuild; EquipoDeBuild.soloLaBuild = true; PesosDeRunas.olvidar(); ArmaQueCae.olvidar(); medir() }
    @After fun comoEstaba() { EquipoDeBuild.soloLaBuild = soloAntes; PesosDeRunas.olvidar(); ArmaQueCae.olvidar() }

    // ── El grupo del autopiloto: Draus y SandSliner ──

    /** Puño +10, Broquel +5, Uniforme del Edén IV, Manto del Edén II, Calzado [1] +7, Gorro de Magni +2, Máscara de gas y dos Correas de Matyr. */
    private val deDraus = listOf(p(1807, 2, 10), p(2103, 32, 5), pz(15031), pz(2571), p(2404, 64, 7), pz(5122, 2), pz(5005), p(2618, 8), p(2618, 128))
    /** Laúd oriental +7, Broquel +8, Uniforme del Edén IV, Manto del Edén II, Botas de Vidar +1, Gafas de protección +10, Hoja romántica, Correa de Matyr y Rosario. */
    private val deSand = listOf(p(1918, 2, 7), p(2103, 32, 8), pz(15031), pz(2571), pz(VIDAR, 1), pz(2224, 10), pz(2270), p(2618, 8), p(2608, 128), p(1772, 32768, cantidad = 3000))
    private val draus = Luchador.armar(79, Atributos(80, 64, 10, 15, 31, 1), 5567, emptyMap(), deDraus, d, "Monk", sumarEquipo = true, nivelClase = 50)
    private val sand = Luchador.armar(79, Atributos(1, 62, 30, 45, 69, 1), 4600, emptyMap(), deSand, d, "Bard", sumarEquipo = true, nivelClase = 50)
    private val musical = listOf(d.habilidad(316, 1, "Ataque Musical")!!)
    /** La Goma de mascar puesta (+100 %) y el Evento de Botín (+10 %), como en el informe. */
    private val conGoma = BonosDeBotin(2.0, 1.1, "bono de botín +100 %")
    private val grupo1 = listOf(CazaEnGrupo.Miembro("Draus", draus, true, true, emptyList(), 602, pocion, deDraus, 1_244_998),
        CazaEnGrupo.Miembro("SandSliner", sand, false, true, musical, 1015, pocion, deSand, 132_290))
    private val los1 = listOf(
        PlanDeFarmeo.Integrante("Draus", draus, "Monk", build("monge-combo"), deDraus, lider = true, tanque = true, spMax = 602, pocion = pocion, zeny = 1_244_998, botin = conGoma),
        PlanDeFarmeo.Integrante("SandSliner", sand, "Bard", build("bardo-aspd"), deSand, habilidades = musical, spMax = 1015, pocion = pocion, zeny = 132_290, botin = conGoma))

    // ── El que lleva otra de sus cuentas: GrinSluner y MordeSlime, que solo apoya ──

    private val deGrin = listOf(p(18106, 34), pz(15031), pz(2517, 5), pz(VIDAR, 5), pz(5124), pz(2243), pz(2262), p(2610, 8), p(2613, 128), p(1767, 32768, cantidad = 5000))
    private val deMorde = listOf(p(1658, 2), p(2114, 32, 8), pz(15031), pz(2517, 5), pz(VIDAR, 4), pz(5124, 4), pz(2243), pz(5113), p(2618, 8), p(2613, 128))
    private val grin = Luchador.armar(94, Atributos(1, 73, 30, 14, 93, 36), 7102, emptyMap(), deGrin, d, "Hunter", sumarEquipo = true, nivelClase = 50)
    private val morde = Luchador.armar(92, Atributos(85, 70, 30, 1, 25, 42), 6190, emptyMap(), deMorde, d, "Priest", sumarEquipo = true, nivelClase = 50)
    private val doble = listOf(d.habilidad(46, 10, "Disparo Doble")!!)
    private val grupo2: List<CazaEnGrupo.Miembro> = run {
        val da = mapOf(28 to 7, 34 to 10, 29 to 10, 74 to 5, 33 to 2, 73 to 10, 66 to 5, 75 to 5).mapValues { Buffs.Dado(it.value, true) }
        val con = Buffs.deGrupo(listOf(Buffs.Persona("GrinSluner", grin, emptyMap(), emptyMap(), false, 682),
            Buffs.Persona("MordeSlime", Buffs.propios(morde, da, emptyMap()), da, emptyMap(), false, 1259)))
        listOf(CazaEnGrupo.Miembro("GrinSluner", con.getValue("GrinSluner"), habilidades = doble, spMax = 682, pocion = pocion, mochila = deGrin, zeny = 9_579_484),
            CazaEnGrupo.Miembro("MordeSlime", con.getValue("MordeSlime"), ataca = false, spMax = 1259, mochila = deMorde, zeny = 11_138_460))
    }
    private val los2 = listOf(
        PlanDeFarmeo.Integrante("GrinSluner", grin, "Hunter", build("cacador-dex"), deGrin, lider = true, habilidades = doble, spMax = 682, pocion = pocion, zeny = 9_579_484, botin = BonosDeBotin(1.0, 1.1)),
        PlanDeFarmeo.Integrante("MordeSlime", morde, "Priest", build("sacerdote-critico"), deMorde, apoyo = true, spMax = 1259, zeny = 11_138_460))

    /** Lo que vale cada bono para cada uno, como lo mide la app: con su papel, donde cazaban. */
    private fun medir() {
        PesosDeRunas.guardar("monge-combo", PesosDeRunas.medir(draus, "tur_dun03", d, null, emptySet(), pocion, 1.0, emptyList(), 602, true, 2)!!)
        PesosDeRunas.guardar("bardo-aspd", PesosDeRunas.medir(sand, "tur_dun03", d, null, emptySet(), pocion, 1.0, musical, 1015, false, 2)!!)
        PesosDeRunas.guardar("cacador-dex", PesosDeRunas.medir(grin, "abyss_03", d, null, emptySet(), pocion, 1.0, doble, 682, false, 1)!!)
        val curar = PesosDeRunas.parteQueHaceFalta(Buffs.curas(morde, 7, 1259).porSeg, CazaEnGrupo.necesidadDeCura("abyss_03", grupo2, "MordeSlime", 7, d, null))
        PesosDeRunas.guardar("sacerdote-critico", PesosDeRunas.deApoyo(false, false, morde, 7, 1259, curar))
    }

    private fun mejor(grupo: List<CazaEnGrupo.Miembro>, nivel: Int) =
        PlanDeFarmeo.expDelMejorMapa(PlanificadorDeRuta.mapasPara(nivel, d, null).filter { AccesoDelGrupo.entran(it, nivel, d, null) }, grupo, d, null, true)
    private val mejor1 by lazy { mejor(grupo1, 79) }
    private val mejor2 by lazy { mejor(grupo2, 92) }
    private fun delPrimero(actual: String? = null, descartados: Set<String> = emptySet()) =
        PlanDeFarmeo.evaluar(los1, grupo1, PlanDeFarmeo.Modo.GRUPO, false, 79, d, null, true, actual = actual, descartados = descartados, expMejor = mejor1)
    private fun delSegundo(actual: String? = null, descartados: Set<String> = emptySet()) =
        PlanDeFarmeo.evaluar(los2, grupo2, PlanDeFarmeo.Modo.GRUPO, false, 92, d, null, true, actual = actual, descartados = descartados, expMejor = mejor2)

    @Test fun `con Farmear el equipo encendido en los dos grupos, salen los dos, cada uno por lo suyo`() {
        // Les faltan piezas a los dos (como decía el informe: «Por farmear: Draus: Manto de Vali · SandSliner: Dactilera»).
        assertTrue(delPrimero().listas.getValue("SandSliner").any { it.itemId == DACTILERA })
        assertTrue(delSegundo().listas.getValue("GrinSluner").map { it.itemId }.containsAll(listOf(DACTILERA, ARCO_ORCO)))
        // El del autopiloto: por la Dactilera de SandSliner, que cae una cada 7 u 8 h y antes «no compensaba».
        val uno = assertNotNull(delPrimero().salida, PlanDeFarmeo.porQueNo(delPrimero(), los1, d))
        assertEquals(listOf("SandSliner" to DACTILERA), uno.aportes.map { it.pieza.quien to it.pieza.itemId })
        assertTrue(uno.piezasHora < 0.2 && !uno.compensa(), "una cada ${PlanDeFarmeo.cada(uno.piezasHora)}, se paga en ${uno.sePagaEn} h")
        // El que lleva otra de sus cuentas: por el arco de GrinSluner (una cada 8 h), que nunca llegaba a «una cada 5 h».
        val dos = assertNotNull(delSegundo().salida, PlanDeFarmeo.porQueNo(delSegundo(), los2, d))
        assertEquals(listOf("GrinSluner" to ARCO_ORCO), dos.aportes.map { it.pieza.quien to it.pieza.itemId })
        assertTrue(dos.piezasHora < 0.2, "una cada ${PlanDeFarmeo.cada(dos.piezasHora)}")
        // Y lo dicen: cada cuánto cae y lo que cuesta.
        assertTrue("SandSliner: Dactilera (una cada " in uno.texto(d) && "menos de EXP que en su mejor mapa" in uno.texto(d), uno.texto(d))
        // Por donde lo elige la app para el grupo que lleva otra de tus cuentas.
        val o = assertNotNull(CazaPorSuCuenta.elegirEnGrupo(92, d, null, CazaPorSuCuenta.EquipoDelGrupo(los2, grupo2, botinComun = false), null, null, true, expMejor = mejor2) { m, i ->
            CazaEnGrupo.rendimiento(m, grupo2, d, null, true, 1.0, i)?.let { it.abatesHora to it.riesgo } }.objetivo)
        assertEquals(CazaPorSuCuenta.Tipo.EQUIPO, o.tipo)
        assertTrue(o.texto.startsWith("Equipo: busca Arco de Arquero orco para GrinSluner (una cada "), o.texto)
    }

    @Test fun `del mapa donde ya busca no sale porque la cuenta del riesgo pase a arriesgado`() {
        // La Torre de Thanatos (F3), donde caen las Botas de Vidar de Draus: la cuenta dice «el grupo aguanta apenas». Para salir hacia ahí, no.
        val desdeFuera = delPrimero()
        assertEquals("el grupo aguanta apenas", desdeFuera.descartes["tha_t03"])
        assertTrue(desdeFuera.salida?.mapa != "tha_t03")
        // Ya buscando ahí (salió cuando la cuenta daba «con pociones»), sigue: antes lo dejaba a los 15 minutos, sin que nadie hubiera muerto.
        val sigue = assertNotNull(delPrimero(actual = "tha_t03").salida)
        assertEquals("tha_t03", sigue.mapa); assertEquals(Riesgo.ARRIESGADO, sigue.riesgo)
        assertTrue(sigue.aportes.any { it.pieza.quien == "Draus" && it.pieza.itemId == VIDAR })
        // Queda marcada como arriesgada: con una muerte ahí, la app la deja (Caza.muerteEnLaSalida), y lo dice.
        val gasto = assertNotNull(sigue.gasto); assertFalse(gasto.porPociones)
        assertTrue("sigue porque ya busca ahí, y si mueren ahí lo deja" in sigue.texto(d), sigue.texto(d))
        // Si murieron ahí y se dejó el mapa, no vuelve.
        val dejado = delPrimero(actual = "tha_t03", descartados = setOf("tha_t03"))
        assertTrue(dejado.salida?.mapa != "tha_t03")
        assertEquals("se dejó 6 h: no se llegó o alguien murió ahí", dejado.descartes["tha_t03"])
        // Tampoco se queda si a quien toma las pociones no le alcanza el zeny para pagarlas.
        val pobres = los1.map { if (it.nombre == "Draus") it.copy(zeny = 10_000) else it }
        val sinZeny = PlanDeFarmeo.evaluar(pobres, grupo1, PlanDeFarmeo.Modo.GRUPO, false, 79, d, null, true, actual = "tha_t03", expMejor = mejor1)
        assertTrue(sinZeny.salida?.mapa != "tha_t03")
        assertTrue(sinZeny.descartes.getValue("tha_t03").startsWith("a Draus no le alcanza el zeny para una hora de pociones"), sinZeny.descartes["tha_t03"])
        // Donde la cuenta dice «te puede matar» no se queda ni estando ahí.
        val mortal = desdeFuera.descartes.entries.first { it.value == "el grupo no aguanta, te puede matar" }.key
        assertTrue(delPrimero(actual = mortal).salida?.mapa != mortal)
    }

    @Test fun `la cuenta del riesgo, ya en el mapa y para salir hacia el`() {
        val blanca = Pociones.de(listOf(504), d)
        fun porQue(riesgo: Riesgo, porPociones: Boolean, ph: Double, yaAhi: Boolean, zeny: Long = 5_000_000) =
            PlanDeFarmeo.noSale(riesgo, porPociones, ph, false, "tha_t03", "el grupo", "Draus", los1[0].copy(zeny = zeny), blanca, d, yaAhi)
        // Para salir, como siempre.
        assertEquals("el grupo aguanta apenas", porQue(Riesgo.ARRIESGADO, false, 300.0, false))
        assertEquals("Draus tomaría ~1.230 Poción Blanca por hora, más de 400", porQue(Riesgo.ARRIESGADO, true, 1230.0, false))
        assertNull(porQue(Riesgo.POCIONES, false, 300.0, false))
        // Ya ahí, el «arriesgado» no lo saca, del tipo que sea; el «te puede matar» y la falta de zeny, sí.
        assertNull(porQue(Riesgo.ARRIESGADO, false, 300.0, true))
        assertNull(porQue(Riesgo.ARRIESGADO, true, 1230.0, true))
        assertEquals("el grupo no aguanta, te puede matar", porQue(Riesgo.MORTAL, false, 300.0, true))
        assertTrue(porQue(Riesgo.ARRIESGADO, true, 1230.0, true, zeny = 1_000)!!.startsWith("a Draus no le alcanza el zeny"))
    }

    @Test fun `el mapa donde murieron vuelve a contar a las 6 horas`() {
        // Hasta la v1.359 quedaba fuera hasta cambiar el interruptor o reiniciar la app: la pieza que solo cae ahí ya no se buscaba más.
        val dejados = MapasDejados()
        val hora = 60 * 60_000L
        dejados.dejar("kh_dun02", 0L); dejados.dejar("tha_t03", 2 * hora)
        assertEquals(setOf("kh_dun02", "tha_t03"), dejados.vigentes(6 * hora - 1))
        assertEquals(setOf("tha_t03"), dejados.vigentes(6 * hora))
        assertEquals(emptySet(), dejados.vigentes(8 * hora))
        // Otra muerte ahí lo vuelve a dejar; al cambiar el interruptor se olvidan todos.
        dejados.dejar("kh_dun02", 9 * hora)
        assertEquals(setOf("kh_dun02"), dejados.vigentes(10 * hora))
        dejados.olvidar()
        assertEquals(emptySet(), dejados.vigentes(10 * hora))
    }

    @Test fun `ya buscando, no cambia de mapa por otro que rinde casi igual`() {
        // La Dactilera cae en Glast Heim (02) y, un poco menos, en Glast Heim (01): ya en el (01), se queda.
        val e = delPrimero(actual = "gl_in01")
        val aqui = e.opciones.first { it.mapa == "gl_in01" }; val otra = e.opciones.first { it.mapa == "gl_sew02" }
        assertTrue(otra.provecho > aqui.provecho && otra.mejoraHora < aqui.mejoraHora * PlanDeFarmeo.CAMBIO)
        assertEquals("gl_in01", e.salida?.mapa)
        assertEquals("gl_sew02", delPrimero().salida?.mapa)
        // Por una que vale claramente más, sí: de los Guantes de la pirámide a la Dactilera.
        val lejos = delPrimero(actual = "moc_pryd03")
        assertTrue(otra.mejoraHora >= lejos.opciones.first { it.mapa == "moc_pryd03" }.mejoraHora * PlanDeFarmeo.CAMBIO)
        assertEquals("gl_sew02", lejos.salida?.mapa)
    }

    @Test fun `la que no caeria ni en un dia no saca al grupo, pero donde ya se busca no se deja por eso`() {
        // Sin los demás mapas (se dejaron), a GrinSluner solo le queda la Guarida de los Jefes II: una Dactilera cada más de mil horas.
        val todos = delSegundo().opciones.map { it.mapa }.toSet()
        assertTrue("gef_d01_i" in todos)
        val solaLaGuarida = delSegundo(descartados = todos - "gef_d01_i")
        assertTrue(solaLaGuarida.opciones.single().piezasHora < PlanDeFarmeo.MINIMO_PIEZAS_HORA)
        assertNull(solaLaGuarida.salida)
        assertTrue(PlanDeFarmeo.porQueNo(solaLaGuarida, los2, d).endsWith("tiene que dar al menos una pieza al día entre todos."))
        assertEquals("gef_d01_i", delSegundo(actual = "gef_d01_i", descartados = todos - "gef_d01_i").salida?.mapa)
    }
}
