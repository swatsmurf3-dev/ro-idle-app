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
 * v1.248 (Angel: «volver al plan de los mini jefes para que también busquen su equipo, y que el motor calcule bien las zonas de riesgo»).
 *
 * - Los 44 mini jefes van marcados aparte ([MonstruoInfo.mini]) y [MonstruoInfo.jefe] es solo el MVP: el ArchAngeling y la Valkyrie, mini
 *   jefes de la Guarida, entraron como jefes en la v1.238.
 * - En el motor del juego los mini jefes son de la clase «Boss» ([MonstruoInfo.claseBoss]): las cartas contra jefes, la Tempestad de Nieve
 *   y Esconjurar los cuentan así.
 * - La compra de lo que vende una tienda es la de la wiki: la Poción Blanca a 200 z (el volcado traía el clásico, 1.200).
 * - «Farmear el equipo» sale también contra un mini jefe «arriesgado» solo por las pociones, si se reponen a tiempo, nadie murió ahí hace
 *   poco y el que más toma puede pagarlas ([PlanDeFarmeo.noSale]); sin salida, cada pieza dice por qué.
 *
 * v1.271: en el Santuario de Odín (3) viven 32 Skeggiold, agresivos. Ignorados se le juntan al grupo ([Ignorados.pila]: más de 3.000 Blancas
 * por hora y el tanque no aguanta cada pelea); el grupo los vence y los mata ([Ignorados.juzgar]), pero así la Diadema de Fricca sale cada
 * ~26 h y el grupo ya no va. Las reglas de la v1.248 (lo que se repone de pociones, el zeny, las muertes) se prueban con los Skeggiold
 * pasivos ([odinPasivo]): ahí ignorarlos no cuesta nada, como contaba la app antes con los agresivos.
 */
class MiniJefesV248Test {
    private val d = datos

    @Before fun pesos() { PesosDeRunas.olvidar(); grupo.pesos.forEach { (b, p) -> PesosDeRunas.guardar(b, p) } }
    @After fun limpiar() { PesosDeRunas.olvidar(); MotorDeCaza.correccion = null }

    // --- Los datos ---

    @Test fun `el jefe es solo el MVP y los mini jefes van aparte`() {
        val m = d.monstruos.values
        assertEquals(37, m.count { it.jefe })
        assertEquals(44, m.count { it.mini })
        assertTrue(m.none { it.jefe && it.mini })
        for (id in listOf(1388, 1765)) {
            val x = d.monstruos.getValue(id)
            assertTrue(x.nombre, x.mini && !x.jefe && x.claseBoss)
        }
        assertTrue(d.monstruos.getValue(1720).mini)
        assertTrue(d.monstruos.getValue(1039).let { it.jefe && !it.mini && it.claseBoss })
        assertFalse(d.monstruos.getValue(1002).claseBoss)
    }

    @Test fun `los mini jefes son de la clase Boss para las cartas la Tempestad de Nieve y Esconjurar`() {
        val libelula = d.monstruos.getValue(1091)
        val poring = d.monstruos.getValue(1002)
        // Una carta de +25 % contra jefes (como la del Caballero del Abismo) y una que quita el 40 % de lo que pegan los jefes.
        assertEquals(1.25, Efectos(cls = mapOf("Boss" to 25)).multFisico(libelula, false), 1e-9)
        assertEquals(1.0, Efectos(cls = mapOf("Boss" to 25)).multFisico(poring, false), 1e-9)
        assertEquals(0.6, Efectos(rcls = mapOf("Boss" to 40)).reduccion(libelula), 1e-9)
        assertEquals(1.0, Efectos(rcls = mapOf("Boss" to 40)).reduccion(poring), 1e-9)
        // La Tempestad de Nieve no congela a un mini jefe (en el juego, inmune a los estados): le llegan las 10 nevadas.
        val tempestad = d.habilidad(89, 10, "")!!
        assertEquals("WZ_STORMGUST", tempestad.clave)
        assertEquals(10.0, Oleadas.por(tempestad, libelula), 1e-9)
        assertEquals(7.75, Oleadas.por(tempestad, poring), 1e-9)
        // Esconjurar: contra el Zombi sí, contra el Necromante (mini jefe no muerto) no.
        assertTrue(ReglasHabilidades.objetivoValido(77, d.monstruos.getValue(1015)))
        assertFalse(ReglasHabilidades.objetivoValido(77, d.monstruos.getValue(1870)))
    }

    @Test fun `la compra de lo que vende una tienda es la de la wiki`() {
        assertEquals(200, d.objeto(504)!!.precioCompra)
        assertEquals(15, d.objeto(501)!!.precioCompra)
        assertEquals(50, d.objeto(505)!!.precioCompra)
        assertEquals(200, Pociones.de(listOf(504), d).precio)
        // Lo que cuesta cazar con pociones, con ese precio: antes, seis veces más con la Blanca.
        val r = MotorDeCaza.rendimiento("odin_tem03", grupo.yo("Redingo"), d, null, emptySet(), blanca, corregir = false)!!
        assertTrue(r.pocionesHora > 0)
        assertEquals(r.pocionesHora * 200, r.costoPocionesHora, 1e-6)
    }

    // --- Lo que aguanta ---

    @Test fun `la pelea que no termina lo dice sin segundos`() {
        assertEquals("casi no le haces daño y la pelea no termina, así que no alcanza.", MotorDeCaza.duracionQueNoAlcanza(8_742_000.0))
        assertEquals("casi no le haces daño y la pelea no termina, así que no alcanza.", MotorDeCaza.duracionQueNoAlcanza(Double.POSITIVE_INFINITY))
        assertEquals("en una pelea de ~5 min no alcanza.", MotorDeCaza.duracionQueNoAlcanza(300.0))
        assertEquals("en una pelea de ~69 s no alcanza.", MotorDeCaza.duracionQueNoAlcanza(69.0))
        // El Cruzado con lo de la plaza casi no le hace daño al Maero de Thanatos (fantasma): antes, «una pelea de ~8742000 s».
        val todos = d.mapas.getValue("gl_chyard_").spawn.map { it.first }.toSet()
        val r = MotorDeCaza.rendimiento("gl_chyard_", grupo.yo("Redingo"), d, null, todos - 1706, blanca, corregir = false)!!
        assertEquals(Riesgo.MORTAL, r.riesgo)
        assertTrue(r.notas.toString(), r.notas.any { it.startsWith("Te puede matar: contra Maero of Thanatos") && it.endsWith("la pelea no termina, así que no alcanza.") })
    }

    @Test fun `lo medido cuenta como que aguanta`() {
        val solo = d.mapas.getValue("gl_chyard_").spawn.map { it.first }.toSet() - 1706
        val calculado = MotorDeCaza.rendimiento("gl_chyard_", grupo.yo("Redingo"), d, null, solo, blanca, corregir = false)!!
        assertFalse(calculado.aguanta)
        assertFalse(calculado.arriesgadoPorPociones)
        // Hora y media cazando ahí sin morir: queda en «arriesgado» y, para el farmeo, aguanta.
        MotorDeCaza.correccion = MemoriaDeMapas().apply { horasCazando("gl_chyard_", 90.0) }
        val medido = MotorDeCaza.rendimiento("gl_chyard_", grupo.yo("Redingo"), d, null, solo, blanca, corregir = true)!!
        assertEquals(Riesgo.ARRIESGADO, medido.riesgo)
        assertTrue(medido.aguanta)
        val enGrupo = CazaEnGrupo.rendimiento("gl_chyard_", grupo.miembros, d, null, true, 1.0, solo)!!
        assertEquals(Riesgo.ARRIESGADO, enGrupo.riesgo)
        assertTrue(enGrupo.arriesgadoPorPociones)
    }

    @Test fun `las muertes de hace poco se olvidan como siempre`() {
        val m = MemoriaDeMapas()
        assertFalse(m.murioHacePoco("odin_tem03"))
        m.murio("odin_tem03")
        assertTrue(m.murioHacePoco("odin_tem03"))
        assertFalse(m.murioHacePoco("gl_chyard_"))
        // La mitad cada 6 h cazando: a las 6 h queda media (todavía cuenta); a las 12, un cuarto.
        m.horasCazando("pay_d03_i", 360.0)
        assertTrue(m.murioHacePoco("odin_tem03"))
        m.horasCazando("pay_d03_i", 360.0)
        assertFalse(m.murioHacePoco("odin_tem03"))
    }

    // --- La regla ---

    @Test fun `el tope de pociones sale de la compra y de cada cuanto vuelve a la tienda`() {
        assertEquals(300, CompraDePociones.TANDA_MAX)
        assertEquals(1440.0, PlanDeFarmeo.TOPE_POCIONES_HORA, 1e-9)
        assertEquals("1.440", PlanDeFarmeo.miles(PlanDeFarmeo.TOPE_POCIONES_HORA))
        assertEquals("arriesgado solo por las pociones: Redingo toma ~1.394 Poción Blanca por hora (≈ 279 k z)",
            PlanDeFarmeo.Gasto("Redingo", 1394.4, "Poción Blanca", 1394.4 * 200).texto())
    }

    @Test fun `noSale dice por que no y deja pasar lo que se repone a tiempo`() {
        val redingo = grupo.integrante("Redingo")
        fun no(riesgo: Riesgo, porPociones: Boolean = true, ph: Double = 1000.0, mini: Boolean = true, quien: PlanDeFarmeo.Integrante? = redingo, mapa: String = "odin_tem03") =
            PlanDeFarmeo.noSale(riesgo, porPociones, ph, mini, mapa, "el grupo", "Redingo", quien, blanca, d)
        assertNull(no(Riesgo.SEGURO, false, 0.0, false))
        assertNull(no(Riesgo.POCIONES, false, 300.0, false))
        assertEquals("el grupo no aguanta, te puede matar", no(Riesgo.MORTAL, false, 7000.0))
        assertEquals("el grupo aguanta apenas", no(Riesgo.ARRIESGADO, false))
        // Contra los comunes, como siempre: hasta «con pociones».
        assertEquals("Redingo tomaría ~1.000 Poción Blanca por hora, más de 400", no(Riesgo.ARRIESGADO, mini = false))
        // Contra un mini jefe, hasta las que se reponen a tiempo.
        assertNull(no(Riesgo.ARRIESGADO))
        assertNull(no(Riesgo.ARRIESGADO, ph = 1440.0))
        assertEquals("Redingo tomaría ~1.500 Poción Blanca por hora, más de las ~1.440 que se reponen a tiempo", no(Riesgo.ARRIESGADO, ph = 1500.0))
        // Con su zeny: 1.000 Blancas son 200 k; con las que ya lleva, menos.
        assertEquals("a Redingo no le alcanza el zeny para una hora de pociones (~200 k z; tiene 150 k)",
            no(Riesgo.ARRIESGADO, quien = redingo.copy(zeny = 150_000)))
        assertNull(no(Riesgo.ARRIESGADO, quien = redingo.copy(zeny = 200_000)))
        assertNull(no(Riesgo.ARRIESGADO, quien = redingo.copy(zeny = 0, mochila = redingo.mochila + EnMochila(900, 504, 0, 1000, 0, 0))))
        // Sin saber su zeny, no se mira.
        assertNull(no(Riesgo.ARRIESGADO, quien = redingo.copy(zeny = null)))
        // Con su peso: la Blanca pesa 10 (100 como lo cuenta el servidor); con 20.000 libres carga 200 por viaje, ~960 por hora.
        assertEquals(100, d.objeto(504)!!.peso)
        assertEquals(200, PlanDeFarmeo.porViaje(redingo.copy(pesoLibre = 20_000), blanca, d))
        assertEquals(300, PlanDeFarmeo.porViaje(redingo.copy(pesoLibre = 50_000), blanca, d))
        assertEquals(300, PlanDeFarmeo.porViaje(redingo.copy(pesoLibre = null), blanca, d))
        assertEquals(0, PlanDeFarmeo.porViaje(redingo.copy(pesoLibre = -500), blanca, d))
        assertEquals("Redingo tomaría ~1.000 Poción Blanca por hora y con su peso carga ~200 por viaje (se reponen ~960 por hora)",
            no(Riesgo.ARRIESGADO, quien = redingo.copy(pesoLibre = 20_000)))
        assertNull(no(Riesgo.ARRIESGADO, ph = 900.0, quien = redingo.copy(pesoLibre = 20_000)))
        assertNull(no(Riesgo.ARRIESGADO, quien = redingo.copy(pesoLibre = 30_000)))
        // Donde murió alguien hace poco, no.
        MotorDeCaza.correccion = MemoriaDeMapas().apply { murio("odin_tem03") }
        assertEquals("ahí murió alguien hace poco y es arriesgado", no(Riesgo.ARRIESGADO))
        assertNull(no(Riesgo.ARRIESGADO, mapa = "thor_v03"))
        assertNull(no(Riesgo.POCIONES, false, 300.0))
    }

    @Test fun `el grupo sale al Santuario de Odin por la Diadema de Fricca con lo que se repone de pociones`() {
        val e = evaluar(odinPasivo)
        val s = e.salida
        assertNotNull(PlanDeFarmeo.porQueNo(e, grupo.integrantes, odinPasivo), s)
        s!!
        assertEquals("odin_tem03", s.mapa)
        assertEquals(PlanDeFarmeo.Modo.GRUPO, s.modo)
        assertEquals(Riesgo.ARRIESGADO, s.riesgo)
        // Desde la v1.364 sus builds llevan delante un conjunto de la Bendición de Odín, que cae de los Skeggiold: van por ella y por la Diadema.
        assertEquals(1754, s.objetivo)
        assertEquals(setOf(5124, 2353), s.aportes.map { it.pieza.itemId }.toSet())
        assertEquals(setOf("Redingo", "SarenixX", "Cazador"), s.aportes.map { it.pieza.quien }.toSet())
        val g = s.gasto!!
        assertEquals("Redingo", g.quien)
        assertEquals("Poción Blanca", g.pocion)
        assertTrue("${g.porHora}", g.porHora > 400 && g.porHora <= PlanDeFarmeo.TOPE_POCIONES_HORA)
        assertEquals(g.porHora * 200, g.zenyHora, 1e-6)
        val t = s.texto(odinPasivo)
        println(t)
        assertTrue(t, t.startsWith("Santuario de Odín (3) · en grupo · ") && t.endsWith(" · ${g.texto()}"))
        assertTrue(PlanDeFarmeo.vistaPrevia(s, "", null, odinPasivo).contains("arriesgado solo por las pociones: Redingo toma ~"))
    }

    @Test fun `con los Skeggiold agresivos el grupo ya no va al Santuario de Odin por la Diadema de Fricca`() {
        val skeggiold = setOf(1754, 1755)
        val todos = d.mapas.getValue("odin_tem03").spawn.map { it.first }.toSet()
        // Ignorando a todos menos al Hydrolancer, los Skeggiold se le juntan: el tanque no aguanta cada pelea y gasta más de lo que se repone.
        val ignorandolos = CazaEnGrupo.rendimiento("odin_tem03", grupo.miembros, d, null, true, 1.0, todos - 1720)!!
        assertEquals(Riesgo.ARRIESGADO, ignorandolos.riesgo)
        assertFalse(ignorandolos.arriesgadoPorPociones)
        assertTrue("${ignorandolos.pocionesHora}", ignorandolos.pocionesHora > PlanDeFarmeo.TOPE_POCIONES_HORA)
        // El grupo los vence: se defiende de ellos (no se ignoran) y gasta lo de cazar a todos.
        val j = Ignorados.juzgar(todos - 1720, "odin_tem03", grupo.miembros, d)
        assertEquals(skeggiold, j.defender.map { it.id }.toSet())
        val defendiendose = CazaEnGrupo.rendimiento("odin_tem03", grupo.miembros, d, null, true, 1.0, j.ignorar.toSet())!!
        assertTrue(defendiendose.arriesgadoPorPociones)
        assertTrue("${defendiendose.pocionesHora}", defendiendose.pocionesHora < ignorandolos.pocionesHora / 2)
        // Así la Diadema tarda más de 5 h: hasta la v1.359 no salía ahí. Desde la v1.360 basta una al día entre todas las piezas (desde la v1.364,
        // con la Bendición de Odín de sus conjuntos): sale, y dice cada cuánto cae.
        val e = evaluar()
        val odin = e.opciones.first { it.mapa == "odin_tem03" }
        val diadema = odin.aportes.filter { it.pieza.itemId == 5124 }.sumOf { it.porHora }
        assertTrue("$diadema y ${odin.piezasHora}", diadema < 0.2 && odin.piezasHora >= PlanDeFarmeo.MINIMO_PIEZAS_HORA)
        assertEquals("odin_tem03", e.salida?.mapa)
        assertTrue(e.salida!!.texto(d), "Diadema de Fricca (una cada " in e.salida!!.texto(d))
    }

    @Test fun `sin el zeny para las pociones no sale y lo dice`() {
        val pobres = grupo.integrantes.map { if (it.nombre == "Redingo") it.copy(zeny = 10_000) else it }
        val e = PlanDeFarmeo.evaluar(pobres, grupo.miembros, PlanDeFarmeo.Modo.GRUPO, true, 90, odinPasivo, null, true)
        assertTrue(e.salida?.mapa != "odin_tem03")
        assertTrue(e.descartes.toString(), e.descartes["odin_tem03"]!!.startsWith("a Redingo no le alcanza el zeny para una hora de pociones (~"))
        val t = PlanDeFarmeo.porQueNo(e, pobres, odinPasivo)
        assertTrue(t, "Diadema de Fricca (en Santuario de Odín (3): a Redingo no le alcanza el zeny" in t)
        // Con el zeny que alcanza, sale.
        val ricos = grupo.integrantes.map { if (it.nombre == "Redingo") it.copy(zeny = 1_000_000) else it }
        assertEquals("odin_tem03", PlanDeFarmeo.evaluar(ricos, grupo.miembros, PlanDeFarmeo.Modo.GRUPO, true, 90, odinPasivo, null, true).salida?.mapa)
    }

    @Test fun `donde murio alguien hace poco no vuelve`() {
        MotorDeCaza.correccion = MemoriaDeMapas().apply { murio("odin_tem03") }
        val e = evaluar(odinPasivo)
        assertTrue(e.salida?.mapa != "odin_tem03")
        assertEquals("ahí murió alguien hace poco y es arriesgado", e.descartes["odin_tem03"])
    }

    @Test fun `sin salida cada pieza dice por que`(): Unit = sinDirigirLaRecogida {
        // Con el reparto de antes de la v1.371 (la bolsa común entre todos): con la recogida dirigida a quien busca le cae varias veces más.
        // Con alguien de nivel 88 el Santuario de Odín (3) no abre (abre en el 89); la Guarida III (Armadura de Goibne) sí, pero el
        // grupo no aguanta a los cuatro de Thanatos.
        val e = PlanDeFarmeo.evaluar(grupo.integrantes, grupo.miembros, PlanDeFarmeo.Modo.GRUPO, true, 88, d, null, true)
        assertNull(e.salida)
        assertEquals("abre en el nivel 89", e.descartes["odin_tem03"])
        assertEquals("el grupo no aguanta, te puede matar", e.descartes["gl_chyard_"])
        val t = PlanDeFarmeo.porQueNo(e, grupo.integrantes, d)
        println(t)
        assertTrue(t, "Diadema de Fricca (en Santuario de Odín (3): abre en el nivel 89)" in t)
        assertTrue(t, "Armadura de Goibne (en Guarida de los Jefes III: el grupo no aguanta, te puede matar)" in t)
        assertTrue(t, t.endsWith(". " + PlanDeFarmeo.PARA_SALIR))
        // Un mapa dejado (no se llegó o alguien murió ahí) también lo dice.
        val dejado = PlanDeFarmeo.evaluar(grupo.integrantes, grupo.miembros, PlanDeFarmeo.Modo.GRUPO, true, 90, d, null, true, descartados = setOf("odin_tem03"))
        assertEquals("se dejó 6 h: no se llegó o alguien murió ahí", dejado.descartes["odin_tem03"])
    }

    @Test fun `contra los comunes sigue hasta con pociones`() {
        // Los Principios de Magia [2] caen en el Sótano de la Torre del Reloj (3), de comunes: con más de 400 pociones por hora no se sale.
        val e = evaluar()
        assertTrue(e.opciones.none { it.mapa == "alde_dun03" })
        val r = e.descartes["alde_dun03"]!!
        assertTrue(r, r.startsWith("Redingo tomaría ~") && r.endsWith(" Poción Blanca por hora, más de 400"))
        // La Bufanda de halcón, en la Fábrica de Robots (2), entre 55 Aliot y Alicel agresivos (v1.271): ignorados se le juntan y matándolos
        // tampoco aguanta. Antes salía «solo» por las pociones.
        assertEquals("el grupo no aguanta, te puede matar", e.descartes["kh_dun02"])
    }

    private fun evaluar(datos: DatosDelJuego = d) = PlanDeFarmeo.evaluar(grupo.integrantes, grupo.miembros, PlanDeFarmeo.Modo.GRUPO, true, 90, datos, null, true)

    /** Los datos con los Skeggiold del Santuario de Odín (3) pasivos (v1.271): ignorarlos no cuesta nada. */
    private val odinPasivo: DatosDelJuego by lazy {
        DatosDelJuego(d.mapas, d.objetos, d.builds, d.refino, d.monstruos.mapValues { (id, m) -> if (id == 1754 || id == 1755) m.copy(agresivo = false) else m },
            d.combate, d.traductor, d.habilidadesWiki, d.tiendas, d.materialesMejora, d.paraMisiones, d.expBase, d.puntosPorNivel, d.pasivas, d.clases,
            d.expBaseTrans, d.recetas, d.conjuntos)
    }

    /** El grupo de Angel a nivel 90 con lo de la plaza +4 (armas +4, lo demás +5… como lo deja el bot): líder, tanque, Sacerdote y Cazador. */
    class Grupo(val miembros: List<CazaEnGrupo.Miembro>, val integrantes: List<PlanDeFarmeo.Integrante>, val pesos: Map<String, Map<String, Double>>) {
        fun yo(nombre: String) = miembros.first { it.nombre == nombre }.yo
        fun integrante(nombre: String) = integrantes.first { it.nombre == nombre }
    }

    companion object {
        private val datos: DatosDelJuego by lazy { DatosDelJuego.delRecurso() }
        private val blanca: Pocion by lazy { Pociones.de(listOf(504), datos) }
        private val grupo: Grupo by lazy { armar(90) }

        private fun equipoDe(b: Build, nivel: Int, clase: String): List<EnMochila> {
            val f = b.equipoEn(nivel) ?: return emptyList()
            val out = ArrayList<EnMochila>()
            var acc = 0
            var i = 1
            for (p in f.piezas) {
                val id = p.todas.firstOrNull {
                    EquipoDeBuild.tiendaEnProntera(it, datos) != null &&
                        datos.objeto(it)?.equipo?.let { e -> e.nivelMinimo <= nivel && DirectorDeEquipo.claseValida(e, clase, nivel) } == true
                } ?: continue
                val e = datos.objeto(id)?.equipo ?: continue
                val donde = when (p.ranura) {
                    RanuraDeBuild.ACCESORIO -> if (acc++ == 0) 8L else 128L
                    RanuraDeBuild.ARMA -> if (e.donde and 34 == 34) 34L else 2L
                    else -> p.ranura.mascara.toLong()
                }
                if (p.ranura == RanuraDeBuild.ESCUDO && out.any { it.puesto == 34L }) continue
                out += EnMochila(i++, id, if (p.ranura == RanuraDeBuild.ARMA) 4 else 5, 1, donde, 4)
            }
            return out
        }

        private fun armar(nivel: Int): Grupo {
            val d = datos
            PesosDeRunas.olvidar()
            val quienes = listOf(Triple("KnightSkuner", "cavaleiro-lanca", "Knight"), Triple("Redingo", "templario-crux", "Crusader"),
                Triple("SarenixX", "sacerdote-suporte", "Priest"), Triple("Cazador", "cacador-dex", "Hunter"))
            val miembros = ArrayList<CazaEnGrupo.Miembro>()
            val integrantes = ArrayList<PlanDeFarmeo.Integrante>()
            val pesos = LinkedHashMap<String, Map<String, Double>>()
            for ((nombre, bid, clase) in quienes) {
                val b = d.builds.first { it.id == bid }
                val atr = b.fase(nivel)!!.objetivo
                val eq = equipoDe(b, nivel, clase)
                val sac = clase == "Priest"
                val yo = Luchador.armar(nivel, atr, HpDeClase.estimar(clase, nivel, atr.vit).toInt(),
                    if (sac) mapOf("MATK mín" to 300L, "MATK máx" to 300L) else emptyMap(), eq, d, clase)
                val hab = b.habilidades.mapNotNull { h -> d.habilidad(h.id, h.nivel, "") }
                val sp = SpDeClase.estimar(clase, nivel, atr.int).toInt()
                val p = if (sac) PesosDeRunas.deApoyo(true, false)
                    else PesosDeRunas.medir(yo, "ein_dun02", d, null, emptySet(), blanca, 1.0, hab, sp, nombre == "Redingo", 3)
                if (p != null) { PesosDeRunas.guardar(b.id, p); pesos[b.id] = p }
                miembros += CazaEnGrupo.Miembro(nombre, yo, tanque = nombre == "Redingo", ataca = !sac, habilidades = if (sac) emptyList() else hab,
                    spMax = sp, pocion = blanca)
                integrantes += PlanDeFarmeo.Integrante(nombre, yo, clase, b, eq, lider = nombre == "KnightSkuner", apoyo = sac, tanque = nombre == "Redingo",
                    habilidades = hab, spMax = sp, pocion = blanca, farmarPorConta = true, fueraDeLaBuild = true)
            }
            return Grupo(miembros, integrantes, pesos)
        }
    }
}
