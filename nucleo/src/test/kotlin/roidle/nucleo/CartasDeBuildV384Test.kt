package roidle.nucleo

import org.junit.Test
import roidle.nucleo.CartasDeBuild.Etapa
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.384 (Angel: «primero se enfocará en las de las builds de los personajes para usarlas en equipamiento y después las del álbum»; «que busquen de
 * acuerdo a la build [que] se selecciono a cada personaje»). «Farmear cartas» busca primero las que alguien ya puede llevar, después las demás de su
 * build que acabarían puestas y al final las del Álbum. Hasta la v1.383, solo la del arma iba antes: las demás contaban como cualquiera del Álbum.
 */
class CartasDeBuildV384Test {
    private val d = DatosDelJuego.delRecurso()
    private fun build(id: String) = d.builds.first { it.id == id }
    private var i = 100
    private fun puesta(id: Int, donde: Int, vararg cartas: Int, refino: Int = 0) = EnMochila(i++, id, 5, 1, donde.toLong(), refino, cartas.toList())
    private fun suelta(id: Int, cantidad: Int = 1) = EnMochila(i++, id, if (d.objeto(id)?.tipo == "Carta") 6 else 5, cantidad, 0L, 0)
    private fun busca(b: String, nivel: Int, clase: String, m: List<EnMochila>, motor: Boolean = false, porCambiar: Boolean = false, ahora: Long = 0L) =
        CartasDeBuild.elegir(build(b), nivel, clase, m, d, motor, porCambiar, ahora)

    private val SANDALIAS_1 = 2402; private val CAPUCHA_1 = 2502; private val BUFANDA_1 = 2504; private val ALABARDA_1 = 1463
    private val MATYR = 4097; private val RAYDRIC = 4133; private val PECO = 4031; private val ZEROM = 4064; private val VERIT = 4107
    private val HIDRA = 4035; private val TRABAJADOR = 4092; private val PORING = 4001; private val CONDOR = 4015

    // ── Qué busca cada uno ──

    @Test fun `la que ya puede llevar va antes que la que guardaria`() {
        // El Cazador de DES al 50: su build pide, a su nivel, la Matyr en Sandalias [1] y la Raydric en Capucha [1].
        val descalzo = busca("cacador-dex", 50, "Hunter", emptyList())
        assertEquals(Etapa.DESPUES to SANDALIAS_1, descalzo.buscar[MATYR]!!.let { it.etapa to it.pieza })
        assertEquals("la guarda para Sandalias [1]", CartasDeBuild.donde(descalzo.buscar[MATYR]!!, d))
        // Con ellas puestas, ya la puede llevar; y también si las tiene en la mochila: al caer la carta, la guía se las pone.
        for (suyas in listOf(puesta(SANDALIAS_1, 64), suelta(SANDALIAS_1))) {
            val e = busca("cacador-dex", 50, "Hunter", listOf(suyas))
            assertEquals(Etapa.YA to SANDALIAS_1, e.buscar[MATYR]!!.let { it.etapa to it.pieza })
            assertEquals("sus Sandalias [1]", CartasDeBuild.donde(e.buscar[MATYR]!!, d))
            assertEquals(Etapa.DESPUES, e.buscar[RAYDRIC]!!.etapa, "la capa no la tiene")
        }
        // Encajada, o guardada en la mochila, ya no la busca; las demás siguen.
        for (m in listOf(listOf(puesta(SANDALIAS_1, 64, MATYR)), listOf(puesta(SANDALIAS_1, 64), suelta(MATYR)))) {
            val e = busca("cacador-dex", 50, "Hunter", m)
            assertTrue(MATYR !in e.buscar && MATYR !in e.no, "$e")
            assertTrue(RAYDRIC in e.buscar)
        }
        // La que cae después de calcularlo, tampoco, sin esperar a la cuenta siguiente.
        val puestas = listOf(puesta(SANDALIAS_1, 64))
        val antes = busca("cacador-dex", 50, "Hunter", puestas)
        assertTrue(MATYR in antes.faltan(puestas) && MATYR !in antes.faltan(puestas + suelta(MATYR)))
        assertTrue(RAYDRIC in antes.faltan(puestas + suelta(MATYR)))
    }

    @Test fun `no busca la que no acabaria puesta, y dice por que`() {
        val e = busca("cacador-dex", 50, "Hunter", emptyList())
        // Un lugar donde ninguna pieza de su build lleva cartas (la Verit, en su calzado desde el 71) y uno donde otra pieza le rinde más.
        assertEquals("ninguna pieza de su build para ese lugar (calzado) lleva cartas", e.no[VERIT])
        assertTrue(e.no[ZEROM]!!.startsWith("en ese lugar (accesorio) le rinde más "), "${e.no[ZEROM]}")
        // De una etapa que se termina: la Cóndor del Bardo es de la que va del 25 al 45. Al 30, en la Bufanda [1] que lleva, sí.
        assertEquals(Etapa.YA, busca("bardo-bragi", 30, "Archer", listOf(puesta(BUFANDA_1, 4))).buscar[CONDOR]!!.etapa)
        assertEquals("de una etapa de su build que termina al nivel 45", busca("bardo-bragi", 44, "Archer", listOf(puesta(BUFANDA_1, 4))).no[CONDOR])
        // La que es para más adelante, desde qué nivel.
        val peco = busca("bardo-bragi", 44, "Archer", listOf(puesta(BUFANDA_1, 4))).buscar[PECO]!!
        assertEquals(Etapa.DESPUES to 46, peco.etapa to peco.desde)
        assertTrue(CartasDeBuild.donde(peco, d).endsWith(", desde el nivel 46"), CartasDeBuild.donde(peco, d))
        assertEquals(Etapa.DESPUES.peso / 2, peco.peso, "cuenta la mitad que una para lo de ahora")
        // La que solo sueltan los jefes.
        val deJefe = d.builds.firstNotNullOf { b -> b.equipoCompleto.firstNotNullOfOrNull { f -> f.cartas.firstOrNull { !d.caeDeComunes(it.item) }?.let { Triple(b, f, it.item) } } }
        assertEquals("no cae de monstruos comunes, que son los que caza la app",
            CartasDeBuild.elegir(deJefe.first, deJefe.second.desde, null, emptyList(), d).no[deJefe.third])
        // Sin build, ninguna.
        assertEquals(CartasDeBuild.Eleccion(), CartasDeBuild.elegir(null, 50, "Hunter", emptyList(), d))
    }

    @Test fun `la del arma, solo en la que lleva y si no se la van a cambiar`() {
        // El Caballero de lanza al 50: su Alabarda [1] es de paso y va la que pide su build.
        val lleva = listOf(puesta(ALABARDA_1, 34, refino = 4))
        assertEquals(Etapa.YA to ALABARDA_1, busca("cavaleiro-lanca", 50, "Swordman", lleva).buscar[TRABAJADOR]!!.let { it.etapa to it.pieza })
        val porQue = "hasta que lleve un arma con ranura libre y que no vaya a cambiar"
        assertEquals(porQue, busca("cavaleiro-lanca", 50, "Swordman", lleva, porCambiar = true).no[TRABAJADOR])
        assertEquals(porQue, busca("cavaleiro-lanca", 50, "Swordman", emptyList()).no[TRABAJADOR])
        // En el arma que su build ya no cambia, con «Lo que rinda más», la elige el motor ([CartasDeArma]) y no la build.
        val b = d.builds.first { b -> Encaje.definitiva(b, 90, RanuraDeBuild.ARMA)?.let { (d.objeto(it)?.equipo?.huecos ?: 0) > 0 } == true &&
            b.equipoEn(90)!!.cartas.any { it.ranura == RanuraDeBuild.ARMA } }
        val arma = Encaje.definitiva(b, 90, RanuraDeBuild.ARMA)!!
        val suya = b.equipoEn(90)!!.cartas.first { it.ranura == RanuraDeBuild.ARMA }.item
        val m = listOf(puesta(arma, d.objeto(arma)!!.equipo!!.donde))
        val clase = BuildsQueVanJuntas.claseEn(b, 90).first
        assertEquals(Etapa.YA, CartasDeBuild.elegir(b, 90, clase, m, d).buscar[suya]?.etapa, b.id)
        val conMotor = CartasDeBuild.elegir(b, 90, clase, m, d, armaConMotor = true)
        assertTrue(suya !in conMotor.buscar && "la elige el motor de caza" in conMotor.no[suya]!!, "${b.id} $conMotor")
        // Lo que eligió el motor entra con lo de su build, como lo que ya puede llevar.
        val delMotor = CartasDeArma.Eleccion(arma, emptyList(), 1, listOf(CartasDeArma.Opcion(HIDRA, 9.0)), setOf(HIDRA))
        val todas = CartasDeBuild.paraSuEquipo(conMotor, delMotor, m)
        assertEquals(conMotor.buscar.keys + HIDRA, todas.keys)
        assertTrue(todas[HIDRA]!!.let { it.etapa == Etapa.YA && it.deArma && it.pieza == arma })
        assertTrue(CartasDeBuild.donde(todas[HIDRA]!!, d).startsWith("su arma, "))
    }

    @Test fun `en las 54 builds, toda carta que busca entra en la pieza que dice, y ninguna se pierde sin motivo`() {
        val eden = d.objetos.filter { DirectorDeEquipo.esDelEden(it) && it.equipo != null }
        var ya = 0; var despues = 0; var no = 0
        for (b in d.builds) for (nivel in listOf(35, 50, 70, 92)) {
            val a = BuildsQueVanJuntas.armar(b, nivel, d)
            val delEden = listOf(2, 32, 16, 4, 64, 256).mapNotNull { r -> eden.filter { val e = it.equipo!!; e.donde and r != 0 && DirectorDeEquipo.claseValida(e, a.clase, nivel) }
                .maxByOrNull { it.equipo!!.nivelMinimo * 1000 + it.id }?.let { puesta(it.id, it.equipo!!.donde, refino = 4) } }.distinctBy { it.itemId }
            // Con lo ideal de su nivel sin cartas, con lo del Edén (sin ranuras) y sin nada.
            for (m in listOf(a.equipo.map { it.copy(cartas = emptyList()) }, delEden, emptyList())) {
                val e = CartasDeBuild.elegir(b, nivel, a.clase, m, d)
                val pide = Encaje.reservadas(b, nivel, m, d).keys
                assertEquals(pide, e.buscar.keys + e.no.keys, "${b.id} al $nivel")
                assertEquals(emptySet(), e.buscar.keys intersect e.no.keys, "${b.id} al $nivel")
                assertTrue(e.no.values.none { it.isBlank() }, "${b.id} al $nivel: ${e.no}")
                no += e.no.size
                for (u in e.buscar.values) {
                    val o = d.objeto(u.pieza)!!
                    val suya = m.any { it.itemId == u.pieza }
                    if (u.etapa == Etapa.YA) { ya++; assertTrue(suya && u.desde == 0, "${b.id} al $nivel: $u") }
                    else { despues++; assertTrue(!suya || u.desde > nivel, "${b.id} al $nivel: $u") }
                    // Con esa pieza puesta a ese nivel, la carta se encaja en ella ([Encaje.siguiente] espera si la guía cambia otra pieza de ahí).
                    val n = maxOf(nivel, u.desde)
                    val clase = if (n == nivel) a.clase else BuildsQueVanJuntas.claseEn(b, n).first
                    val donde = o.equipo!!.donde.let { if (it == 136) 8 else it }
                    val con = m.filter { it.puesto and donde.toLong() == 0L } + puesta(u.pieza, donde) + suelta(u.carta)
                    val r = RanuraDeBuild.values().first { it.mascara and o.equipo!!.donde != 0 }
                    assertTrue(Encaje.siguiente(b, n, con, d, clase)?.carta == u.carta ||
                        u.carta in Encaje.EnRanura(b, n, r, con, d).recibe(u.pieza, emptyList(), listOf(u.carta), EquipoDeBuild.valorDeCartas(b, n, clase, d)),
                        "${b.id} al $nivel: ${d.objeto(u.carta)?.nombre} no entra en ${CartasDeBuild.donde(u, d)}")
                }
            }
        }
        assertTrue(ya > 200 && despues > 1000 && no > 500, "$ya $despues $no")
    }

    @Test fun `la que se esta cazando no se suelta porque en otro mapa los bonos valgan un poco distinto`() {
        val m = listOf(puesta(SANDALIAS_1, 64))
        val h = 3_600_000L
        val antes = busca("cacador-dex", 50, "Hunter", m, ahora = h)
        val matyr = antes.buscar[MATYR]!!
        // En el mapa de la carta, la cuenta sale distinta: ya no la buscaría, o la dejaría para después.
        val sinElla = CartasDeBuild.Eleccion(antes.buscar - MATYR, mapOf(MATYR to "en ese lugar (calzado) le rinde más otra"))
        val despues = antes.copy(buscar = antes.buscar + (MATYR to matyr.copy(etapa = Etapa.DESPUES, en = 2 * h)))
        val pide = setOf(MATYR, RAYDRIC)
        for (nueva in listOf(sinElla, despues)) {
            assertEquals(matyr, nueva.sinSoltar(antes, setOf(MATYR), pide, m, 2 * h).buscar[MATYR])
            assertTrue(MATYR !in nueva.sinSoltar(antes, setOf(MATYR), pide, m, 2 * h).no)
            // Si no se caza, si su build ya no la pide, si le cayó o a las dos horas de la última cuenta que la dio, vale la nueva.
            assertEquals(nueva, nueva.sinSoltar(antes, setOf(RAYDRIC), pide, m, 2 * h))
            assertEquals(nueva, nueva.sinSoltar(antes, setOf(MATYR), setOf(RAYDRIC), m, 2 * h))
            assertEquals(nueva, nueva.sinSoltar(antes, setOf(MATYR), pide, m + suelta(MATYR), 2 * h))
            assertEquals(nueva, nueva.sinSoltar(antes, setOf(MATYR), pide, m, h + CartasDeBuild.FIRME_MS))
            assertEquals(nueva, nueva.sinSoltar(null, setOf(MATYR), pide, m, 2 * h))
        }
        // Si la nueva la adelanta (ya tiene la pieza), vale la nueva.
        assertEquals(antes, antes.sinSoltar(despues, setOf(MATYR), pide, m, 2 * h))
    }

    // ── Cuál se caza ──

    private fun una(carta: Int, etapa: Etapa, pieza: Int = SANDALIAS_1, desde: Int = 0) = CartasDeBuild.Una(carta, etapa, pieza, desde)
    private fun mobDe(carta: Int) = PilotoDeCartas.candidatos(mapOf("" to setOf(carta)), 60, d, null, emptySet()).single().mobId
    /** Con [porHora] de cada monstruo (los demás, sin mapa seguro). */
    private fun elige(faltan: Map<String, Set<Int>>, usos: Map<String, Map<Int, CartasDeBuild.Una>>, porHora: Map<Int, Double>, actual: Int? = null, descartados: Set<Int> = emptySet()) =
        PilotoDeCartas.elegir((faltan.keys + usos.keys).associateWith { faltan[it].orEmpty() + usos[it].orEmpty().keys }, { usos[it].orEmpty() }, 60, d, null, descartados, actual) { mob ->
            porHora[mob]?.let { PilotoDelPase.Mapa("mapa$mob", it, emptyList(), Riesgo.SEGURO) }
        }

    @Test fun `primero las que alguien ya puede llevar, despues las demas de su build y al final las del Album`() {
        val rapidas = mapOf(mobDe(PORING) to 1500.0, mobDe(MATYR) to 400.0, mobDe(RAYDRIC) to 900.0)
        val album = mapOf("Ana" to setOf(PORING), "Eva" to setOf(PORING))
        // La de la build va antes aunque la del Álbum caiga casi cuatro veces más y la necesiten las dos.
        val conYa = elige(album, mapOf("Ana" to mapOf(MATYR to una(MATYR, Etapa.YA)), "Eva" to mapOf(RAYDRIC to una(RAYDRIC, Etapa.DESPUES, CAPUCHA_1))), rapidas)
        assertEquals(MATYR, conYa.elegida!!.objetivo.carta)
        assertEquals("la necesitan: Ana (sus Sandalias [1])", PilotoDeCartas.laNecesitan(conYa.elegida!!.objetivo, d))
        val sinYa = elige(album, mapOf("Ana" to mapOf(MATYR to una(MATYR, Etapa.DESPUES)), "Eva" to mapOf(RAYDRIC to una(RAYDRIC, Etapa.DESPUES, CAPUCHA_1))), rapidas)
        assertEquals(RAYDRIC, sinYa.elegida!!.objetivo.carta, "en la misma etapa, la que más cae por hora")
        assertEquals("la necesitan: Eva (la guarda para Capucha [1])", PilotoDeCartas.laNecesitan(sinYa.elegida!!.objetivo, d))
        val soloAlbum = elige(album, emptyMap(), rapidas)
        assertEquals(PORING, soloAlbum.elegida!!.objetivo.carta)
        assertEquals("la necesitan para su Álbum: Ana, Eva", PilotoDeCartas.laNecesitan(soloAlbum.elegida!!.objetivo, d))
        // La que le sirve a una para su equipo y a otra para su Álbum cuenta por las dos, y va con las de equipo.
        val aLasDos = elige(mapOf("Ana" to setOf(PORING), "Eva" to setOf(MATYR)), mapOf("Ana" to mapOf(MATYR to una(MATYR, Etapa.YA))), rapidas)
        assertEquals("la necesitan: Ana (sus Sandalias [1]), Eva (su Álbum)", PilotoDeCartas.laNecesitan(aLasDos.elegida!!.objetivo, d))
        assertEquals(PilotoDeCartas.rinde(aLasDos.elegida!!.objetivo, 400.0, 2) * (5 + 1) / 2, aLasDos.elegida!!.vale, 1e-12)
        assertNull(elige(emptyMap(), emptyMap(), rapidas).elegida)
    }

    @Test fun `sigue con la de ahora mientras sea de la primera etapa y otra no valga una vez y media mas`() {
        val usos = mapOf("Ana" to mapOf(MATYR to una(MATYR, Etapa.YA), RAYDRIC to una(RAYDRIC, Etapa.YA, CAPUCHA_1)))
        fun con(raydric: Double, actual: Int?, u: Map<String, Map<Int, CartasDeBuild.Una>> = usos) =
            elige(mapOf("Ana" to setOf(PORING)), u, mapOf(mobDe(PORING) to 1500.0, mobDe(MATYR) to 400.0, mobDe(RAYDRIC) to raydric), actual).elegida!!.objetivo.carta
        assertEquals(RAYDRIC, con(500.0, null))
        assertEquals(MATYR, con(500.0, MATYR), "1,25 veces más: insiste")
        assertEquals(RAYDRIC, con(700.0, MATYR), "1,75 veces más: cambia")
        // Cazando una del Álbum, la de la build entra en la siguiente vuelta.
        assertEquals(RAYDRIC, con(500.0, PORING))
        // Una para más adelante no le quita el lugar a una de ahora, aunque caiga bastante más.
        val despues = mapOf("Ana" to mapOf(MATYR to una(MATYR, Etapa.DESPUES), RAYDRIC to una(RAYDRIC, Etapa.DESPUES, CAPUCHA_1, desde = 71)))
        assertEquals(MATYR, con(700.0, null, despues))
        assertEquals(RAYDRIC, con(900.0, null, despues), "más del doble de rápido, sí")
    }

    @Test fun `la que casi no caeria o no tiene mapa seguro no frena a las demas, y dice por que`() {
        val usos = mapOf("Ana" to mapOf(MATYR to una(MATYR, Etapa.YA)), "Eva" to mapOf(RAYDRIC to una(RAYDRIC, Etapa.DESPUES, CAPUCHA_1)))
        val album = mapOf("Ana" to setOf(PORING))
        // Con 100 por hora, una Matyr cada 196 horas: el grupo se quedaría ahí. Sigue con la Raydric.
        val lenta = elige(album, usos, mapOf(mobDe(PORING) to 1500.0, mobDe(MATYR) to 100.0, mobDe(RAYDRIC) to 900.0))
        assertEquals(RAYDRIC, lenta.elegida!!.objetivo.carta)
        assertEquals(listOf(MATYR to listOf("Ana")), lenta.saltadas.map { it.carta to it.quienes })
        assertTrue(lenta.saltadas.single().porque.startsWith("caería una cada 196"), "${lenta.saltadas}")
        // Con lo mismo por hora que las del Álbum, la de la build sigue valiendo más: nunca se deja de buscar.
        val todasLentas = elige(album, usos, mapOf(mobDe(PORING) to 100.0, mobDe(MATYR) to 100.0))
        assertEquals(MATYR, todasLentas.elegida!!.objetivo.carta)
        // Sin mapa seguro, dejada o con los mapas cerrados a su nivel.
        val sinMapa = elige(album, usos, mapOf(mobDe(PORING) to 1500.0), descartados = setOf(mobDe(RAYDRIC)))
        assertEquals(PORING, sinMapa.elegida!!.objetivo.carta)
        assertEquals(mapOf(MATYR to "ningún mapa seguro para cazar a su monstruo", RAYDRIC to "su monstruo se dejó por ahora"), sinMapa.saltadas.associate { it.carta to it.porque })
        val nadie = PilotoDeCartas.elegir(mapOf("Ana" to setOf(MATYR)), { usos["Ana"]!! }, 1, d, null, emptySet()) { error("no hay mapa que mirar") }
        assertNull(nadie.elegida)
        assertEquals("los mapas de su monstruo no abren todavía al nivel 1", nadie.saltadas.single().porque)
        // Las que van después de la elegida no se miran: ni cuestan simulaciones ni salen como saltadas.
        val miradas = ArrayList<Int>()
        PilotoDeCartas.elegir(mapOf("Ana" to setOf(MATYR, PORING), "Eva" to setOf(RAYDRIC)), { usos[it].orEmpty() }, 60, d, null, emptySet()) { mob ->
            miradas += mob; PilotoDelPase.Mapa("mapa", 900.0, emptyList(), Riesgo.SEGURO) }.let { assertEquals(MATYR to 0, it.elegida!!.objetivo.carta to it.saltadas.size) }
        assertEquals(listOf(mobDe(MATYR)), miradas)
    }

    // ── Cada uno, la build que le elegiste ──

    @Test fun `cada personaje busca las de la build que se le eligio, y al cambiarla, las de la nueva`() {
        val m = listOf(puesta(SANDALIAS_1, 64), puesta(BUFANDA_1, 4), puesta(CAPUCHA_1, 4))
        val cazador = busca("cacador-dex", 50, "Hunter", listOf(puesta(SANDALIAS_1, 64), puesta(CAPUCHA_1, 4)))
        val bardo = busca("bardo-bragi", 50, "Bard", listOf(puesta(SANDALIAS_1, 64), puesta(BUFANDA_1, 4)))
        // Las mismas sandalias: al Cazador le toca la Matyr y al Bardo la Verit, cada uno por su build.
        assertEquals(setOf(MATYR, RAYDRIC), cazador.buscar.filterValues { it.etapa == Etapa.YA }.keys)
        assertEquals(setOf(VERIT, RAYDRIC), bardo.buscar.filterValues { it.etapa == Etapa.YA }.keys)
        // En grupo, la que les sirve a los dos; cada una dice para qué pieza de quién.
        val usos = mapOf("Arkan" to cazador.buscar, "Bruma" to bardo.buscar)
        val igual = d.monstruos.keys.associateWith { 800.0 }
        val o = elige(mapOf("Arkan" to emptySet(), "Bruma" to emptySet()), usos, igual).elegida!!.objetivo
        assertEquals(RAYDRIC, o.carta)
        assertEquals("la necesitan: Arkan (su Capucha [1]), Bruma (su Bufanda [1])", PilotoDeCartas.laNecesitan(o, d))
        // Por su cuenta, cada uno la suya, con para qué es.
        fun solo(quien: String, e: CartasDeBuild.Eleccion, menos: Int) = CazaPorSuCuenta.elegir(quien, 60, d, null, null, e.buscar.keys - menos + PORING, null,
            paraSuEquipo = { e.buscar - menos }) { _, _ -> 800.0 to Riesgo.SEGURO }.objetivo!!
        solo("Arkan", cazador, RAYDRIC).let { assertEquals(MATYR, it.carta); assertTrue("; es para sus Sandalias [1])" in it.texto, it.texto) }
        solo("Bruma", bardo, RAYDRIC).let { assertEquals(VERIT, it.carta); assertTrue("; es para sus Sandalias [1])" in it.texto, it.texto) }
        // Al elegirle otra build, las de la nueva: el mismo personaje con la de Bardo pide la Verit y ya no la Matyr.
        assertTrue(busca("cacador-dex", 50, "Hunter", m).buscar.let { MATYR in it && VERIT !in it })
        assertTrue(busca("bardo-bragi", 50, "Bard", m).buscar.let { VERIT in it && MATYR !in it })
    }

    @Test fun `por su cuenta, la guarda para la pieza que le falta y, sin ninguna de su build, sigue con el Album`() {
        val e = busca("cacador-dex", 50, "Hunter", emptyList())
        fun solo(usos: Map<Int, CartasDeBuild.Una>) = CazaPorSuCuenta.elegir("Arkan", 60, d, null, null, usos.keys + PORING, null, paraSuEquipo = { usos }) { _, _ -> 800.0 to Riesgo.SEGURO }.objetivo!!
        solo(mapOf(MATYR to e.buscar[MATYR]!!)).let { assertEquals(MATYR, it.carta); assertTrue("; la guarda para Sandalias [1])" in it.texto, it.texto) }
        solo(emptyMap()).let { assertEquals(PORING, it.carta); assertTrue("; es para su Álbum)" in it.texto, it.texto) }
        // Con el grupo que lleva una de tus cuentas, para quiénes.
        val g = CazaPorSuCuenta.elegirEnGrupo(60, d, null, null, mapOf("Arkan" to setOf(MATYR), "Bruma" to setOf(PORING)), null,
            paraSuEquipo = { if (it == "Arkan") mapOf(MATYR to e.buscar[MATYR]!!) else emptyMap() }) { _, _ -> 800.0 to Riesgo.SEGURO }.objetivo!!
        assertTrue(g.texto.endsWith(" · la necesitan: Arkan (la guarda para Sandalias [1])"), g.texto)
    }

    @Test fun `del Album, las que se registrarian al caer`() {
        // La que pide su build se guarda para su equipo (v1.382): para él no cuenta como del Álbum; para quien no la pide, sí.
        val faltan = setOf(MATYR, PORING, VERIT, ZEROM)
        val m = listOf(puesta(SANDALIAS_1, 64))
        assertEquals(setOf(PORING), CartasDeBuild.delAlbum(faltan, build("cacador-dex"), 50, m, d))
        assertEquals(setOf(PORING, MATYR), CartasDeBuild.delAlbum(faltan, build("bardo-bragi"), 50, m, d))
        assertEquals(faltan, CartasDeBuild.delAlbum(faltan, null, 50, m, d))
        // Con la suya encajada, otra copia ya va al Álbum.
        assertEquals(setOf(PORING, MATYR), CartasDeBuild.delAlbum(faltan, build("cacador-dex"), 50, listOf(puesta(SANDALIAS_1, 64, MATYR)), d))
    }

    @Test fun `lo que busca, en una linea para su ficha`() {
        val e = busca("cacador-dex", 50, "Hunter", listOf(puesta(SANDALIAS_1, 64)))
        val t = CartasDeBuild.texto(e.buscar.values, e.no, d)
        assertTrue(t.startsWith("ya puede llevar Carta Matyr (sus Sandalias [1]) · guardaría "), t)
        assertTrue("Carta Raydric (Capucha [1])" in t, t)
        assertTrue(" · no busca Carta Verit: ninguna pieza de su build para ese lugar (calzado) lleva cartas" in t, t)
        assertEquals("", CartasDeBuild.texto(emptyList(), emptyMap(), d))
        assertNotNull(e.buscar[MATYR])
    }
}
