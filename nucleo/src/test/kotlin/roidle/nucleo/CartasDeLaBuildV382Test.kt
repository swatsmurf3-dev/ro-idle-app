package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.382 (Angel: «si la carta que llega es de su build que no la registre, que la use en el equipamiento como debe ser»). La carta que pide la
 * build desde su nivel nunca va sola al Álbum y se encaja en la pieza que lleva, también en una de paso; la pieza de paso con su carta se cambia
 * después como cualquier otra. De las 871 cartas que piden las fases de las 54 builds, antes 215 se registraban aunque la fase las pedía.
 */
class CartasDeLaBuildV382Test {
    private val d = DatosDelJuego.delRecurso()
    private fun build(id: String) = d.builds.first { it.id == id }
    private var i = 100
    private fun puesta(id: Int, donde: Int, vararg cartas: Int, refino: Int = 0) = EnMochila(i++, id, 5, 1, donde.toLong(), refino, cartas.toList())
    private fun suelta(id: Int, cantidad: Int = 1) = EnMochila(i++, id, if (d.objeto(id)?.tipo == "Carta") 6 else 5, cantidad, 0L, 0)
    private fun huecos(id: Int) = d.objeto(id)?.equipo?.huecos ?: 0
    private fun encaje(b: String, nivel: Int, clase: String, m: List<EnMochila>, armaPorCambiar: Boolean = false) =
        Encaje.siguiente(build(b), nivel, m, d, clase, 1_000_000, 250_000, armaPorCambiar = armaPorCambiar)?.texto
    private fun espera(b: String, nivel: Int, clase: String, carta: Int, m: List<EnMochila>) =
        Encaje.porQueEspera(build(b), nivel, carta, m, d, EquipoDeBuild.valorDeCartas(build(b), nivel, clase, d))
    private fun guia(b: String, nivel: Int, clase: String, m: List<EnMochila>) =
        assertNotNull(EquipoDeBuild.revisar(build(b), nivel, clase, m, d, 1_000_000, 250_000))

    // Lo del Arlequín (Hidra en el instrumento), el Cazador de DES y el Caballero de lanza.
    private val BUFANDA_1 = 2504; private val CAPUCHA_1 = 2502; private val GOIBNE = 2520; private val SANDALIAS_1 = 2402
    private val ALABARDA_1 = 1463; private val MALLAS_1 = 2331; private val BENDICION_1 = 2353
    private val CONDOR = 4015; private val RAYDRIC = 4133; private val MATYR = 4097; private val TRABAJADOR = 4092; private val HIDRA = 4035
    private val PECO = 4031; private val PORING = 4001

    /** Un álbum sin nada registrado, con [cartas] en su catálogo, todas comunes. */
    private fun album(cartas: Collection<Int>) = AlbumDeCartas().also { a ->
        a.recibir("""{"v":1,"tipo":"oi","catalogo":"c7","registradas":[]}""")
        a.recibir("""{"v":1,"tipo":"catalogo","versao":"c7","de":1,"parte":1,"cartas":[${cartas.joinToString(",") { """{"id":$it,"nome":"Carta $it","raridade":"comum","bonus":{"tipo":"atk","valor":1}}""" }}]}""")
        a.recibir("""{"v":1,"tipo":"estado","catalogo":"c7","total":420,"registradas":{},"bonus":[],"marcos":[]}""")
    }

    @Test fun `ninguna carta que la build pida desde su nivel se registra`() {
        val todas = d.builds.flatMap { b -> b.equipoCompleto.flatMap { f -> f.cartas.map { it.item } } }.toSet()
        val a = album(todas + PORING)
        var miradas = 0
        for (b in d.builds) for (f in b.equipoCompleto) for (nivel in listOf(f.desde, (f.desde + f.hasta) / 2, f.hasta)) {
            // Con lo principal de la fase puesto y una suelta de cada una que pide desde ahí, más la de Poring, que no es de ninguna.
            val pide = b.equipoCompleto.filter { it.desde >= f.desde }.flatMap { it.cartas }.map { it.item }.distinct()
            val m = f.piezas.filter { it.ranura != RanuraDeBuild.MUNICION && it.ranura != RanuraDeBuild.ACCESORIO }.map { puesta(it.item, it.ranura.mascara) } + pide.map { suelta(it) }
            assertEquals(emptyList(), a.paraRegistrar(m, Encaje.reservadas(b, nivel, m, d)).filter { it != PORING }, "${b.id} al $nivel")
            // La que sobra (más copias de las que pide cualquier fase), sí.
            val deMas = m + pide.map { suelta(it, 3) } + suelta(PORING)
            assertEquals((pide + PORING).distinct().sorted(), a.paraRegistrar(deMas, Encaje.reservadas(b, nivel, deMas, d)), "${b.id} al $nivel, las que sobran")
            miradas += pide.size
        }
        assertTrue(miradas > 3000, "$miradas")
        // La que ya no pide ninguna fase, también: la Cóndor del Bardo es de la fase 25 a 45.
        val m = listOf(suelta(CONDOR))
        assertEquals(emptyList(), a.paraRegistrar(m, Encaje.reservadas(build("bardo-bragi"), 40, m, d)))
        assertEquals(listOf(CONDOR), a.paraRegistrar(m, Encaje.reservadas(build("bardo-bragi"), 46, m, d)))
        // Sin build, todas; y sin los datos del juego (la sesión recién hecha), las de la build se guardan igual.
        assertEquals(listOf(CONDOR), a.paraRegistrar(m, Encaje.reservadas(null, 40, m, d)))
        assertEquals(emptyList(), a.paraRegistrar(m, Encaje.reservadas(build("bardo-bragi"), 40, m, null)))
    }

    @Test fun `la de ahora se encaja en la pieza de paso y en la que lleva todas las fases`() {
        // El Cazador de DES del 46 al 70: Sandalias [1] con la Matyr y Capucha [1] con la Raydric.
        assertEquals("Carta Matyr en Sandalias [1]", encaje("cacador-dex", 50, "Hunter", listOf(puesta(SANDALIAS_1, 64), suelta(MATYR))))
        assertEquals("Carta Raydric en Capucha [1]", encaje("cacador-dex", 50, "Hunter", listOf(puesta(CAPUCHA_1, 4), suelta(RAYDRIC))))
        // El Bardo al 30: la Bufanda [1] con la Cóndor (desde el 46 pide la Raydric en la misma). Antes iba al álbum.
        val bufanda = listOf(puesta(BUFANDA_1, 4), suelta(CONDOR))
        assertEquals("Carta Cóndor en Bufanda [1]", encaje("bardo-bragi", 30, "Archer", bufanda))
        // Con la Raydric también, va la que se queda; y a 3 niveles del cambio, la de ahora ya no se gasta.
        assertEquals("Carta Raydric en Bufanda [1]", encaje("bardo-bragi", 30, "Archer", bufanda + suelta(RAYDRIC)))
        assertNull(encaje("bardo-bragi", 42, "Archer", bufanda))
        // En una que no es de su build (la capa del Edén, u otra con encaje), ninguna.
        assertTrue(huecos(2514) > 0)
        assertNull(encaje("cacador-dex", 50, "Hunter", listOf(puesta(2514, 4), suelta(RAYDRIC))))
    }

    @Test fun `en el arma de paso va la de la build, y no mientras le van a cambiar el arma`() {
        // El Caballero de lanza del 46 al 70: la Alabarda [1] con la del Esqueleto trabajador; desde el 71, otra lanza.
        val m = listOf(puesta(ALABARDA_1, 34, refino = 4), suelta(TRABAJADOR))
        assertNull(Encaje.definitiva(build("cavaleiro-lanca"), 50, RanuraDeBuild.ARMA))
        assertEquals("Carta Esqueleto trabajador en Alabarda [1] +4", encaje("cavaleiro-lanca", 50, "Swordman", m))
        assertNull(encaje("cavaleiro-lanca", 50, "Swordman", m, armaPorCambiar = true))
        // La Hidra, de la última fase, espera a su nivel aunque la Alabarda [1] siga en la lista: ahí la principal ya es otra.
        val conHidra = listOf(puesta(ALABARDA_1, 34, refino = 4), suelta(HIDRA))
        assertNull(encaje("cavaleiro-lanca", 50, "Swordman", conHidra))
        assertEquals("su build la pide desde el nivel 71", espera("cavaleiro-lanca", 50, "Swordman", HIDRA, conHidra))
        assertEquals("Carta Hidra en Alabarda [1] +4", encaje("cavaleiro-lanca", 71, "Swordman", conHidra))
        // El arma de paso con su carta no frena a la que rinde más; la que se queda, sí.
        val conCarta = puesta(ALABARDA_1, 34, TRABAJADOR, refino = 4)
        assertFalse(Encaje.fija(build("cavaleiro-lanca"), 50, conCarta, d))
        val guia = GuiaSinMedir.datos.builds.first { it.id == "cavaleiro-lanca" }
        assertEquals(ALABARDA_1, Encaje.definitiva(guia, 50, RanuraDeBuild.ARMA))
        assertTrue(Encaje.fija(guia, 50, conCarta, GuiaSinMedir.datos))
    }

    @Test fun `la pieza de paso con su carta se cambia por la que sigue, y queda en la mochila con ella`() {
        val b = build("cacador-dex")
        val capucha = puesta(CAPUCHA_1, 4, CONDOR)
        // La Cóndor es de otras builds: la app la conoce, y en la de Cazador es de paso. Sin build, o con una que ninguna pide ahí, no se toca.
        assertFalse(Encaje.fija(b, 72, capucha, d))
        assertTrue(Encaje.fija(null, 72, capucha, d))
        val nadieLaPide = d.objetos.first { o -> o.tipo == "Carta" && d.builds.none { x -> (x.equipoCompleto + x.trascendida?.equipoCompleto.orEmpty()).any { f -> f.cartas.any { it.item == o.id } } } }.id
        assertTrue(Encaje.fija(b, 72, puesta(CAPUCHA_1, 4, nadieLaPide), d))
        assertFalse(Encaje.fija(b, 72, puesta(CAPUCHA_1, 4), d), "sin cartas siempre se puede cambiar")
        // La guía se pone la que rinde más; con la carta que ninguna build pide, la deja.
        fun capa(m: List<EnMochila>) = guia("cacador-dex", 72, "Hunter", m).lineas.first { it.ranura == RanuraDeBuild.CAPA }
        val l = capa(listOf(capucha, suelta(GOIBNE)))
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA to GOIBNE, l.estado to l.objeto)
        assertTrue(capa(listOf(puesta(CAPUCHA_1, 4, nadieLaPide), suelta(GOIBNE))).estado != EquipoDeBuild.Estado.EN_MOCHILA)
        // Y con una mejor de verdad: la que lleva la Raydric de la última fase no se deja (como antes).
        assertTrue(Encaje.fija(b, 72, puesta(CAPUCHA_1, 4, RAYDRIC), d))
    }

    @Test fun `la carta que se queda y no cabe va en otra copia de la pieza, que no se vende`() {
        // El Bardo encajó la Cóndor en su Bufanda [1] al 30; al 50 le cae la Raydric, que pide su build desde el 46 en la misma pieza.
        val b = build("bardo-bragi")
        val con = puesta(BUFANDA_1, 4, CONDOR)
        val otra = suelta(BUFANDA_1)
        assertTrue(Sobrante.es(otra, listOf(con, otra), d, b, listOf("Bard")), "sin la Raydric es una copia que no rinde más")
        val m = listOf(con, otra, suelta(RAYDRIC))
        assertFalse(Sobrante.es(otra, m, d, b, listOf("Bard")))
        val l = guia("bardo-bragi", 50, "Bard", m).lineas.first { it.ranura == RanuraDeBuild.CAPA }
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA to otra.indice, l.estado to l.indice)
        assertNull(encaje("bardo-bragi", 50, "Bard", m), "espera a tener puesta la otra")
        val cambiadas = m.map { if (it.indice == con.indice) it.copy(puesto = 0) else if (it.indice == otra.indice) it.copy(puesto = 4) else it }
        assertEquals("Carta Raydric en Bufanda [1]", encaje("bardo-bragi", 50, "Bard", cambiadas))
        // Sin otra copia, se busca.
        val busca = EquipoDeBuild.paraFarmear(b, 50, "Bard", listOf(con, suelta(RAYDRIC)), d, false)
        val sinCarta = EquipoDeBuild.paraFarmear(b, 50, "Bard", listOf(con), d, false)
        assertTrue(sinCarta.none { it.itemId == BUFANDA_1 }, sinCarta.toString())
        assertTrue(busca.any { it.itemId == BUFANDA_1 } || EquipoDeBuild.tiendaEnProntera(BUFANDA_1, d) != null, busca.toString())
    }

    @Test fun `con una sola copia se guarda para la pieza que llega pronto`() {
        // El Bardo defensivo: la Carta Peco Peco en las Mallas [1] del 46 al 69 y en la Bendición de Odín [1] desde el 70.
        val m = listOf(puesta(MALLAS_1, 16), suelta(PECO))
        assertEquals("Carta Peco Peco en Mallas [1]", encaje("bardo-defensivo", 50, "Bard", m))
        assertNull(espera("bardo-defensivo", 50, "Bard", PECO, m))
        assertNull(encaje("bardo-defensivo", 62, "Bard", m))
        val porque = assertNotNull(espera("bardo-defensivo", 62, "Bard", PECO, m))
        assertTrue(porque.startsWith("la guarda para Bendición de Odín [1]") && porque.endsWith("de su build desde el nivel 70 (una carta encajada no sale sola)"), porque)
        // Con otra copia, una va ya; y si ya tiene la Bendición, espera desde antes.
        assertEquals("Carta Peco Peco en Mallas [1]", encaje("bardo-defensivo", 62, "Bard", m + suelta(PECO)))
        assertNull(encaje("bardo-defensivo", 50, "Bard", m + suelta(BENDICION_1)))
    }

    @Test fun `dice por que espera cada una`() {
        // Con el equipo del Edén, sin encajes, espera a la pieza de su build.
        val eden = listOf(puesta(2571, 4), suelta(RAYDRIC))
        assertEquals("espera a que lleve Capucha [1]", espera("cacador-dex", 50, "Hunter", RAYDRIC, eden))
        val texto = guia("cacador-dex", 50, "Hunter", eden).cartas.first { "Carta Raydric" in it }
        assertTrue("la tienes (1); espera a que lleve Capucha [1]." in texto, texto)
        // La que va a encajar, no espera.
        assertNull(espera("cacador-dex", 50, "Hunter", RAYDRIC, listOf(puesta(CAPUCHA_1, 4), suelta(RAYDRIC))))
        assertTrue("la tienes (1); la encajo sola en la pieza que llevas." in
            guia("cacador-dex", 50, "Hunter", listOf(puesta(CAPUCHA_1, 4), suelta(RAYDRIC))).cartas.first { "Carta Raydric" in it })
        // Llena, de una fase siguiente, de una ranura sin encajes y de ninguna fase.
        assertEquals("Capucha [1] ya lleva Carta Raydric", espera("cacador-dex", 50, "Hunter", RAYDRIC, listOf(puesta(CAPUCHA_1, 4, RAYDRIC), suelta(RAYDRIC))))
        assertEquals("su build la pide desde el nivel 46; espera a que lleve Capucha [1]", espera("cacador-dex", 40, "Archer", RAYDRIC, eden))
        val verit = 4107
        assertEquals("ninguna de las piezas de su build para ese lugar (calzado) lleva cartas: si quieres, regístrala tú en el Álbum de Cartas",
            espera("cacador-dex", 80, "Hunter", verit, listOf(suelta(verit))))
        // En el último hueco va otra; y a una etapa que termina enseguida ya no se le pone.
        val dosDelArma = listOf(puesta(ALABARDA_1, 34), suelta(HIDRA), suelta(TRABAJADOR))
        val sinMedir = GuiaSinMedir.datos.let { x -> Encaje.porQueEspera(x.builds.first { it.id == "cavaleiro-lanca" }, 60, TRABAJADOR, dosDelArma, x, { 0.0 }) }
        assertEquals("en Alabarda [1] va Carta Hidra", sinMedir)
        val bufanda = listOf(puesta(BUFANDA_1, 4), suelta(CONDOR))
        assertEquals("a esta etapa de su build le quedan pocos niveles (termina al 45) y en la siguiente no va en ninguna pieza", espera("bardo-bragi", 43, "Bard", CONDOR, bufanda))
        assertNull(espera("cacador-dex", 80, "Hunter", PORING, listOf(suelta(PORING))))
        assertNull(espera("cacador-dex", 80, "Hunter", MATYR, listOf(suelta(MATYR))), "la Matyr ya no la pide: va al álbum")
    }

    @Test fun `el arma de paso con su carta se cambia por otra que rinde mas`() {
        // Un Cazador al 40 con la Ballesta [2] y la Carta Drops de la fase anterior; en la mochila, el Arco de Gakkung [1] de su fase.
        val gakkung = 1714; val ballesta = 1710; val drops = 4004
        val pocion = Pociones.de(listOf(504, 503, 505), d)
        val doble = listOf(d.habilidad(46, 10, "Disparo Doble")!!)
        fun plan(ballestaPuesta: EnMochila): DirectorDeEquipo.Plan? {
            val m = listOf(ballestaPuesta, suelta(gakkung), EnMochila(i++, 1750, 10, 3000, 32768L, 0))
            val yo = Luchador.armar(40, Atributos(1, 50, 5, 9, 60, 1), 1800, emptyMap(), m, d, "Archer", sumarEquipo = true, nivelClase = 40)
            return DirectorDeEquipo.evaluar("Arco", yo, "Archer", build("cacador-dex"), false, "pay_fild04", m, d, null, 0, 0, 10.0, 5, emptySet(), pocion, 1.0, doble, 300).plan
        }
        val sinCarta = assertNotNull(plan(puesta(ballesta, 34)))
        assertEquals(gakkung, sinCarta.objeto.id)
        assertEquals(gakkung, plan(puesta(ballesta, 34, drops))?.objeto?.id, "antes, con una carta no se cambiaba nunca")
    }

    @Test fun `al probar otra pieza se va lo que daba la carta de la que sale`() {
        // La Carta Peco Peco, HP +10 %: en las Mallas [1] que salen, su HP también sale de la cuenta.
        val con = listOf(puesta(MALLAS_1, 16, PECO)); val sin = listOf(puesta(MALLAS_1, 16))
        fun yo(m: List<EnMochila>) = Luchador.armar(60, Atributos(1, 60, 20, 9, 80, 1), 4000, emptyMap(), m, d, "Hunter", sumarEquipo = true, nivelClase = 40)
        assertEquals(yo(sin).hpMax * 1.1, yo(con).hpMax.toDouble(), 2.0)
        val nueva = d.objeto(2330)!!
        val a = assertNotNull(Proyeccion.conPieza(yo(con), con, nueva, d)); val b = assertNotNull(Proyeccion.conPieza(yo(sin), sin, nueva, d))
        assertEquals(b.hpMax.toDouble(), a.hpMax.toDouble(), 2.0)
        assertEquals(b.efectos, a.efectos)
        // [Proyeccion.conPiezaPropia] lo quitaba ya: sigue quitándolo una sola vez.
        val propia = assertNotNull(Proyeccion.conPiezaPropia(yo(con), con, suelta(2330), d))
        assertEquals(b.hpMax.toDouble(), propia.hpMax.toDouble(), 2.0)
    }

    /**
     * El camino de cada build del nivel 10 al 99 con sus piezas en la mochila al empezar cada fase y sus cartas (una copia de cada una), que le caen
     * al empezar la fase o a la mitad: la guía y el encaje, por turnos, siempre se quedan quietos, y ninguna carta se gasta en una pieza que la guía
     * cambia enseguida.
     */
    @Test fun `el camino de cada build no da vueltas ni gasta una carta en una pieza que sale enseguida`() {
        val caminos = d.builds.filter { it.equipoCompleto.isNotEmpty() }.flatMap { listOf(it to false, it to true) }
        val fallos = caminos.parallelStream().map { (b, alMedio) -> camino(b, alMedio) }.toList()
        assertEquals(emptyList(), fallos.flatMap { it.second })
        assertTrue(fallos.sumOf { it.first } > 600, "encajadas: ${fallos.sumOf { it.first }}")
    }

    /** Cuántas cartas encajó [b] en su camino, y lo que salió mal. */
    private fun camino(b: Build, alMedio: Boolean): Pair<Int, List<String>> {
        var indice = 1000
        val m = ArrayList<EnMochila>()
        val fallos = ArrayList<String>()
        val dadas = HashSet<Int>(); val conCartas = HashSet<Int>()
        val encajadaEn = HashMap<Int, Int>()
        var encajadas = 0
        fun poner(o: EnMochila, donde: Int, nivel: Int) {
            val deLaFase = b.equipoEn(nivel)!!.piezas.flatMap { it.todas }
            for (j in m.indices) if (m[j].equipado && m[j].puesto.toInt() and donde != 0) {
                // Entre las armas de una misma fase elige el Director (aquí, la primera que ya puede usar: cambia al llegar a su nivel).
                val otraArma = donde and 2 != 0 && m[j].itemId in deLaFase
                encajadaEn[m[j].indice]?.let { if (nivel - it <= EquipoDeBuild.ADELANTO_NIVELES && !otraArma) fallos += "${b.id}: ${EquipoDeBuild.nombreConRanuras(d.objeto(m[j].itemId))} recibió su carta al $it y sale al $nivel" }
                m[j] = m[j].copy(puesto = 0)
            }
            m[m.indexOf(o)] = o.copy(puesto = donde.toLong())
        }
        for (nivel in maxOf(10, b.equipoCompleto.minOf { it.desde })..99) {
            val clase = BuildsQueVanJuntas.claseEn(b, nivel).first
            for (f in b.equipoCompleto) {
                if (nivel >= f.desde && dadas.add(f.desde)) for (p in f.piezas) if (p.ranura != RanuraDeBuild.MUNICION) for (id in p.todas) {
                    val pide = if (p.ranura == RanuraDeBuild.ACCESORIO) f.piezas.count { it.ranura == p.ranura && id in it.todas }.coerceAtMost(2) else 1
                    if (m.count { it.itemId == id } < pide) m += EnMochila(indice++, id, 5, 1, 0L, 0)
                }
                if (nivel >= (if (alMedio) (f.desde + f.hasta) / 2 else f.desde) && conCartas.add(f.desde)) for ((id, l) in f.cartas.groupBy { it.item }) {
                    val hay = m.filter { it.itemId == id }.sumOf { it.cantidad } + m.sumOf { o -> o.cartasPuestas.count { it == id } }
                    if (hay < l.size) m += EnMochila(indice++, id, 6, l.size - hay, 0L, 0)
                }
            }
            var pasos = 0
            while (true) {
                if (++pasos > 60) { fallos += "${b.id} al $nivel: no se queda quieta"; break }
                // El arma la elige el Director: aquí, la primera de su fase que ya puede usar, si la que lleva no se queda por sus cartas.
                val arma = b.equipoEn(nivel)!!.piezas.firstOrNull { it.ranura == RanuraDeBuild.ARMA }?.todas.orEmpty()
                    .firstOrNull { a -> m.any { it.itemId == a } && d.objeto(a)?.equipo?.let { DirectorDeEquipo.claseValida(it, clase, nivel) } == true }
                val lleva = m.firstOrNull { it.equipado && it.puesto and 2L != 0L }
                if (arma != null && lleva?.itemId != arma && (lleva == null || !Encaje.fija(b, nivel, lleva, d))) {
                    poner(m.first { it.itemId == arma }, d.objeto(arma)!!.equipo!!.donde, nivel); continue
                }
                val p = DeLaMochila.siguiente(b, nivel, clase, m, d, 0, 0, false, null, "") { _, _ -> false }
                if (p != null) { poner(m.first { it.indice == p.indice }, p.donde, nivel); continue }
                val e = Encaje.siguiente(b, nivel, m, d, clase, 0, 0, false) ?: break
                val j = m.indexOfFirst { it.indice == e.pieza.indice }
                m[j] = m[j].copy(cartas = m[j].cartasPuestas + e.carta)
                encajadaEn[e.pieza.indice] = nivel; encajadas++
                val c = m.indexOfFirst { it.indice == e.cartaIndice }
                if (m[c].cantidad > 1) m[c] = m[c].copy(cantidad = m[c].cantidad - 1) else m.removeAt(c)
            }
        }
        return encajadas to fallos
    }

    // ── La sesión ──

    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L

    @After fun limpiar() { CoordinadorDeGrupo.entrada = null }

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); pasar(10_000) } }
    private fun lineas(que: String) = eventos.filterIsInstance<Evento.Linea>().map { it.texto }.filter { it.startsWith(que) }
    private fun quitadas() = red.enviados.map { it.second }.filter { it.size >= 4 && Lector(it).u16() == 171 }.map { Lector(it, 2).u16() }
    private fun registradas(): Set<Int> = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_ALBUM }.map { org.json.JSONObject(Lector(it, 4).resto()) }
        .filter { it.getString("acao") == "registrarVarias" }.flatMap { r -> r.getJSONArray("itemIds").let { a -> (0 until a.length()).map { a.getInt(it) } } }.toSet()

    /** Un Espadachín de nivel 50, de build de Caballero de lanza, con [arma] y la capa del Edén; en la mochila, Raydric, Esqueleto trabajador y Poring. */
    private fun entrar(arma: Int) {
        sesion.iniciar(Cuenta("cuenta_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Lanza", 50, 1, "gef_fild10")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "gef_fild10", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        sesion.datosDelJuego = d
        sesion.seguirBuild(build("cavaleiro-lanca"))
        llega(ServidorFalso.entradaAceptada3())
        llega(ServidorFalso.estado(0, Atributos(60, 20, 30, 5, 35, 5)), ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"ligado":true}"""))
        llega(EquipoTest.equip2(Triple(2, arma, 0x22L to 4), Triple(3, 2571, 0x4L to 0)), EquipoTest.normal(9, TRABAJADOR, 1), EquipoTest.normal(10, RAYDRIC, 1),
            EquipoTest.normal(11, PORING, 1))
        fun carta(id: Int, nombre: String) = """{"id":$id,"nome":"$nombre","raridade":"comum","bonus":{"tipo":"atk","valor":1}}"""
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_ALBUM, """{"v":1,"tipo":"oi","catalogo":"c7","registradas":[]}"""),
            ServidorFalso.json(Id.ZC_RAGIDLE_ALBUM, """{"v":1,"tipo":"catalogo","versao":"c7","de":1,"parte":1,"cartas":[${carta(TRABAJADOR, "Carta Esqueleto Operário")},${carta(RAYDRIC, "Carta Raydric")},${carta(PORING, "Carta Poring")}]}"""),
            ServidorFalso.json(Id.ZC_RAGIDLE_ALBUM, """{"v":1,"tipo":"estado","catalogo":"c7","total":420,"registradas":{},"naMochila":{},"bonus":[],"marcos":[]}"""))
    }

    @Test fun `la sesion registra solo la que no es de su build, tambien con el equipo apagado`() {
        sesion.encajarCartas = { false }
        entrar(ALABARDA_1)
        vivo(60_000)
        assertEquals(setOf(PORING), registradas())
        assertEquals(emptyList(), quitadas(), "apagado, no encaja nada")
    }

    @Test fun `encaja la del arma de paso cuando ya no se la van a cambiar, y dice una vez por que espera la otra`() {
        var porCambiar = true
        sesion.armaConMotor = { true }; sesion.armaPorCambiar = { porCambiar }
        entrar(ALABARDA_1)
        vivo(60_000)
        assertEquals(emptyList(), quitadas())
        assertEquals(setOf(PORING), registradas())
        assertEquals(listOf("Cartas: Carta Raydric es de su build, no la registro en el Álbum de Cartas; espera a que lleve Manto [1]."), lineas("Cartas:"))
        porCambiar = false
        var espera = 0
        while (quitadas().isEmpty() && espera++ < 40) pasar(1_000)
        assertEquals(listOf(2), quitadas(), "se quita la Alabarda para encajar")
        assertTrue(lineas("Cartas:").last().startsWith("Cartas: encajo Carta Esqueleto trabajador en Alabarda [1] +4 (la build la pide"), lineas("Cartas:").toString())
    }

    @Test fun `el album dice los nombres como el juego en espanol`() {
        entrar(ALABARDA_1)
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_ALBUM, """{"v":1,"tipo":"resultado","acao":"registrarVarias","ok":true,"registradas":[$TRABAJADOR],"recusas":[]}"""))
        assertEquals("Álbum de Cartas: registré Carta Esqueleto trabajador (ATQ +1).", lineas("Álbum de Cartas: registré").single())
    }
}
