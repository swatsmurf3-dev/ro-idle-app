package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.274: quien juega por su cuenta también hace su Pase de Batalla, busca las cartas del Álbum que le faltan y las piezas de su build, como
 * la principal con su grupo (Angel, 18-dic: «hay muchas opciones para el grupo y ahora ya no solo es grupo si no también individual»).
 */
class CazaPorSuCuentaV274Test {
    private val d = DatosDelJuego.delRecurso()
    private val pocion = Pociones.de(listOf(504, 503, 505), d)

    // El Knight de PlanDeFarmeoTest, nivel 70: sin calzado (las Sandálias[1] de su build caen de los Koko).
    private fun pieza(i: Int, id: Int, donde: Long) = EnMochila(i, id, if (donde == 2L) 4 else 5, 1, donde, 4)
    private val eqKnight = listOf(pieza(1, 1463, 0x02L), pieza(2, 2316, 0x10L), pieza(3, 2505, 0x04L))
    private val knight = Luchador.armar(70, Atributos(79, 9, 48, 1, 31, 1), HpDeClase.estimar("Knight", 70, 48).toInt(), emptyMap(), eqKnight, d, "Knight")
    private val habKnight = listOf(56 to 10, 57 to 10, 5 to 10).mapNotNull { (id, n) -> d.habilidad(id, n, "") }
    private val spKnight = SpDeClase.estimar("Knight", 70, 1).toInt()
    private val bKnight = Build("knight", "knight", listOf("Knight"), "", emptyList(), emptyList(),
        equipoCompleto = listOf(EquipoDeFase("prueba", 60, 80, listOf(PiezaDeBuild(RanuraDeBuild.CALZADO, 2402, emptyList(), "")), emptyList())))
    private val equipoKnight = CazaPorSuCuenta.Equipo(
        PlanDeFarmeo.Integrante("Redingo", knight, "Knight", bKnight, eqKnight, lider = true, habilidades = habKnight, spMax = spKnight, pocion = pocion),
        CazaEnGrupo.Miembro("Redingo", knight, ataca = true, habilidades = habKnight, spMax = spKnight), quedaMs = 3_600_000L)
    private fun simularKnight(mapa: String, ignorar: Set<Int>) =
        MotorDeCaza.rendimiento(mapa, knight, d, null, ignorar, pocion, habilidades = habKnight, spMax = spKnight)?.let { it.abatesHora to it.riesgo }

    // Uno de nivel 30 para las cartas (el de PilotoDeCartasTest) y el catálogo del Álbum con las cartas de los monstruos del juego.
    private val luchador30 = Luchador.armar(30, Atributos(40, 30, 20, 1, 30, 10), 1500, emptyMap(), emptyList(), d)
    private fun simular30(mapa: String, ignorar: Set<Int>) = MotorDeCaza.rendimiento(mapa, luchador30, d, null, ignorar)?.let { it.abatesHora to it.riesgo }
    private val catalogo: Map<Int, AlbumDeCartas.Carta> = d.monstruos.values.flatMap { m ->
        m.drops.map { it.first }.filter { d.objeto(it)?.tipo?.contains("Carta") == true || it in 4001..4999 }
            .map { AlbumDeCartas.Carta(it, "Carta $it", if (m.jefe) "mvp" else "comum", null) }
    }.associateBy { it.id }
    private val todasLasCartas = PilotoDeCartas.faltan(catalogo, emptySet(), emptyList())

    private fun estado(vararg m: MisionDelPase) = EstadoDelPase(1, 50, 0, 1000, m.toList(), 0, null, null)
    private fun mision(id: String, mob: Int, alvo: Int, prog: Int, semanal: Boolean = false, paga: Boolean = true) =
        MisionDelPase(id, "x", mob, alvo, prog, false, paga, semanal, true, "")
    /** A cuál de [mobs] se caza en [mapa] ignorando a [ignorar] (el que vive ahí y no se ignora). */
    private fun cazado(mapa: String, ignorar: Set<Int>, mobs: List<Int> = listOf(1002, 1007)): Int? =
        mobs.firstOrNull { m -> m !in ignorar && d.mapas[mapa]?.spawn.orEmpty().any { it.first == m } }
    /** Un mundo simple para el pase: tantos abates como monstruos de ese hay en el mapa; seguro, salvo donde se caza a uno de [peligrosos]. */
    private fun simple(peligrosos: Set<Int> = emptySet()): (String, Set<Int>) -> Pair<Double, Riesgo>? = { mapa, i ->
        cazado(mapa, i)?.let { mob ->
            val n = d.mapas[mapa]?.spawn.orEmpty().filter { it.first == mob }.sumOf { it.second }.toDouble()
            (n * 10) to (if (mob in peligrosos) Riesgo.MORTAL else Riesgo.SEGURO)
        }
    }

    @Test fun `con todo apagado no caza nada`() {
        val e = CazaPorSuCuenta.elegir("Redingo", 70, d, null, equipo = null, cartas = null, pase = null) { _, _ -> 100.0 to Riesgo.SEGURO }
        assertNull(e.objetivo)
        assertEquals("", e.motivo)
        assertTrue(e.descartes.isEmpty())
    }

    @Test fun `sus piezas van primero, solo y con lo que suelta su pieza`() {
        val pase = estado(mision("a", 1002, 50, 0))
        val e = CazaPorSuCuenta.elegir("Redingo", 70, d, null, equipoKnight, todasLasCartas, pase, simular = ::simularKnight)
        println("Equipo: ${e.objetivo?.texto ?: e.motivo}")
        val o = assertNotNull(e.objetivo, e.motivo)
        assertEquals(CazaPorSuCuenta.Tipo.EQUIPO, o.tipo)
        assertTrue(PlanDeFarmeo.chance(o.mob, 2402, d) > 0, "caza al que suelta las Sandálias")
        assertTrue(o.mapa.riesgo.orden <= Riesgo.POCIONES.orden)
        assertTrue(AccesoDelGrupo.entran(o.mapa.mapa, 70, d, null), "el mapa le abre")
        assertEquals(listOf(2402), o.piezas.map { it.pieza.itemId }.distinct())
        assertTrue(o.rinde >= PlanDeFarmeo.MINIMO_PIEZAS_HORA)
        assertTrue(o.texto.startsWith("Equipo: busca "), o.texto)
        assertTrue(o.mob !in o.mapa.ignorar, "no ignora al de su pieza")
        // Con su tope de hoy usado, sigue con su pase (v1.277: antes que las cartas) y, sin pase, con las cartas.
        val sinTope = CazaPorSuCuenta.elegir("Redingo", 70, d, null, equipoKnight.copy(quedaMs = 0L), todasLasCartas, pase, simular = ::simularKnight)
        assertEquals(CazaPorSuCuenta.Tipo.PASE, sinTope.objetivo?.tipo, sinTope.motivo)
        val sinTopeNiPase = CazaPorSuCuenta.elegir("Redingo", 70, d, null, equipoKnight.copy(quedaMs = 0L), todasLasCartas, null, simular = ::simularKnight)
        assertEquals(CazaPorSuCuenta.Tipo.CARTAS, sinTopeNiPase.objetivo?.tipo, sinTopeNiPase.motivo)
        // Con las Sandálias ya en la mochila no tiene piezas por farmear: tampoco.
        val conSandalias = equipoKnight.copy(integrante = equipoKnight.integrante.copy(mochila = eqKnight + pieza(9, 2402, 0L)))
        val sinPiezas = CazaPorSuCuenta.elegir("Redingo", 70, d, null, conSandalias, null, null, simular = ::simularKnight)
        assertNull(sinPiezas.objetivo)
        assertEquals("Equipo: no le falta ninguna pieza de su build que caiga de monstruos y rinda más que lo que lleva.", sinPiezas.motivo)
    }

    @Test fun `las cartas que le faltan, en un mapa de su nivel y seguro, y sigue con la misma mientras otra no rinda 1,5 veces mas`() {
        val e = CazaPorSuCuenta.elegir("Acolito", 30, d, null, null, todasLasCartas, null, simular = ::simular30)
        println("Cartas: ${e.objetivo?.texto ?: e.motivo}")
        val o = assertNotNull(e.objetivo, e.motivo)
        assertEquals(CazaPorSuCuenta.Tipo.CARTAS, o.tipo)
        val carta = assertNotNull(o.carta)
        assertTrue(carta in todasLasCartas)
        assertTrue(d.monstruos[o.mob]!!.drops.any { it.first == carta }, "su monstruo la suelta")
        assertTrue(d.mapas[o.mapa.mapa]!!.spawn.any { it.first == o.mob }, "el mapa tiene a su monstruo")
        assertTrue(AccesoDelGrupo.entran(o.mapa.mapa, 30, d, null), "el mapa abre al 30")
        assertTrue(o.mapa.riesgo.orden <= Riesgo.POCIONES.orden)
        assertTrue(o.texto.startsWith("Cartas: busca "), o.texto)

        // Lo que rinde cada carta, como lo mira la elección.
        val evaluadas = PilotoDeCartas.candidatos(mapOf("Acolito" to todasLasCartas), 30, d, null, emptySet()).mapNotNull { c ->
            PilotoDelPase.mapaPara(c.mobId, 30, d, null, null, ::simular30)?.let { m -> Triple(c, m, PilotoDeCartas.rinde(c, m.abatesHora, 1)) }
        }
        val mejor = evaluadas.maxOf { it.third }
        assertEquals(mejor, o.rinde, 1e-9)
        fun actual(t: Triple<PilotoDeCartas.Objetivo, PilotoDelPase.Mapa, Double>) =
            CazaPorSuCuenta.Objetivo(CazaPorSuCuenta.Tipo.CARTAS, t.first.mobId, t.second, "", carta = t.first.carta, rinde = t.third)
        // Una que rinde más de 1/1,5 de la mejor: sigue con ella.
        evaluadas.filter { it.third < mejor && it.third * CazaPorSuCuenta.CAMBIO_CARTA > mejor * 1.01 }.firstOrNull()?.let { t ->
            val sigue = CazaPorSuCuenta.elegir("Acolito", 30, d, null, null, todasLasCartas, null, actual = actual(t), simular = ::simular30)
            assertEquals(t.first.carta, sigue.objetivo?.carta, "no cambia por menos de 1,5 veces")
        }
        // Una que rinde menos de 1/1,5 de la mejor: cambia.
        evaluadas.filter { it.third * CazaPorSuCuenta.CAMBIO_CARTA < mejor * 0.99 }.firstOrNull()?.let { t ->
            val cambia = CazaPorSuCuenta.elegir("Acolito", 30, d, null, null, todasLasCartas, null, actual = actual(t), simular = ::simular30)
            assertEquals(mejor, cambia.objetivo!!.rinde, 1e-9)
        }
        // La que ya no le falta no se sigue: la mejor de las que le faltan.
        val sinEsa = todasLasCartas - carta
        val otra = CazaPorSuCuenta.elegir("Acolito", 30, d, null, null, sinEsa, null, actual = o, simular = ::simular30)
        assertTrue(otra.objetivo?.carta != carta)
        // Sin ninguna por buscar (o ninguna con mapa seguro), lo dice y no caza nada por las cartas.
        assertEquals("Cartas: ya no le falta ninguna carta común.", CazaPorSuCuenta.elegir("Acolito", 30, d, null, null, emptySet(), null) { _, _ -> null }.motivo)
        val nada = CazaPorSuCuenta.elegir("Acolito", 30, d, null, null, todasLasCartas, null) { _, _ -> 999.0 to Riesgo.MORTAL }
        assertNull(nada.objetivo)
        assertTrue(nada.motivo.startsWith("Cartas: ninguna"), nada.motivo)
    }

    @Test fun `su pase, el monstruo con mapa seguro que compensa, el que no se deja una hora y el que no tiene mapa seguro, seis`() {
        // Poring (1002): diaria y le falta poco, va primero. Fabre (1007), después.
        val pase = estado(mision("a", 1002, 20, 15), mision("b", 1007, 50, 0, semanal = true))
        val simple = simple()
        val e = CazaPorSuCuenta.elegir("Acolito", 10, d, null, null, null, pase, simular = simple)
        val o = assertNotNull(e.objetivo, e.motivo)
        assertEquals(CazaPorSuCuenta.Tipo.PASE, o.tipo)
        assertEquals(1002, o.mob)
        assertEquals(5, o.faltan)
        assertTrue(o.texto.startsWith("Pase: caza Poring en "), o.texto)
        assertTrue(o.texto.endsWith("· 15/20"), o.texto)
        assertTrue(1002 !in o.mapa.ignorar && o.mapa.ignorar.isNotEmpty())
        assertTrue(e.descartes.isEmpty())

        // Cazar Porings vale menos del 40 % de su mejor mapa: se deja una hora y sigue con el Fabre.
        val noCompensa = CazaPorSuCuenta.elegir("Acolito", 10, d, null, null, null, pase,
            valor = { mapa, i -> if (cazado(mapa, i) == 1002) 30.0 else 80.0 }, valorMejor = 100.0, simular = simple)
        assertEquals(1007, noCompensa.objetivo?.mob)
        val dejado = noCompensa.descartes.single()
        assertEquals(1002, dejado.mob)
        assertEquals(CazaPorSuCuenta.HORAS_NO_COMPENSA, dejado.horas)
        assertTrue(dejado.motivo.contains("menos del 40 %"), dejado.motivo)
        // Al 40 % justo o más, compensa.
        assertEquals(1002, CazaPorSuCuenta.elegir("Acolito", 10, d, null, null, null, pase,
            valor = { _, _ -> 40.0 }, valorMejor = 100.0, simular = simple).objetivo?.mob)
        // Sin lo que vale su mejor mapa no se compara.
        assertEquals(1002, CazaPorSuCuenta.elegir("Acolito", 10, d, null, null, null, pase,
            valor = { _, _ -> 1.0 }, valorMejor = null, simular = simple).objetivo?.mob)

        // Donde hay Porings es peligroso para él: seis horas y el Fabre (si tiene un mapa seguro).
        val sinMapa = CazaPorSuCuenta.elegir("Acolito", 10, d, null, null, null, pase, simular = simple(peligrosos = setOf(1002)))
        assertEquals(1007, sinMapa.objetivo?.mob)
        assertEquals(CazaPorSuCuenta.HORAS_SIN_MAPA, sinMapa.descartes.single { it.mob == 1002 }.horas)

        // Los dos dejados: nada que cazar, y por qué.
        val ninguno = CazaPorSuCuenta.elegir("Acolito", 10, d, null, null, null, pase) { _, _ -> 50.0 to Riesgo.MORTAL }
        assertNull(ninguno.objetivo)
        assertEquals(setOf(1002, 1007), ninguno.descartes.map { it.mob }.toSet())
        assertTrue(ninguno.motivo.startsWith("Pase: no le quedan misiones de cazar que le convengan ("), ninguno.motivo)
        // Lo ya descartado no se vuelve a mirar; los mapas descartados (murió o no llegó) tampoco.
        assertEquals(1007, CazaPorSuCuenta.elegir("Acolito", 10, d, null, null, null, pase, descartados = setOf(1002), simular = simple).objetivo?.mob)
        val mapaPoring = o.mapa.mapa
        val otroMapa = CazaPorSuCuenta.elegir("Acolito", 10, d, null, null, null, pase, mapasDescartados = setOf(mapaPoring), simular = simple).objetivo
        assertTrue(otroMapa?.mapa?.mapa != mapaPoring)
        // Sin misiones que sumen XP, lo dice.
        val hechas = estado(mision("a", 1002, 20, 20), mision("b", 1007, 50, 0, paga = false))
        assertEquals("Pase: no le quedan misiones de cazar que sumen XP.", CazaPorSuCuenta.elegir("Acolito", 10, d, null, null, null, hechas, simular = simple).motivo)
    }

    @Test fun `sigue con el mismo monstruo del pase mientras le falte`() {
        val pase = estado(mision("a", 1002, 20, 15), mision("b", 1007, 50, 0, semanal = true))
        val simple = simple()
        val fabre = CazaPorSuCuenta.elegir("Acolito", 10, d, null, null, null, estado(mision("b", 1007, 50, 0, semanal = true)), simular = simple).objetivo!!
        // Ya iba por el Fabre: sigue con él aunque el Poring vaya antes.
        assertEquals(1007, CazaPorSuCuenta.elegir("Acolito", 10, d, null, null, null, pase, actual = fabre, simular = simple).objetivo?.mob)
        assertTrue(CazaPorSuCuenta.sigue(fabre, pase, null, null))
        assertEquals(50, CazaPorSuCuenta.faltanDe(pase, 1007))
        // Ya no le falta: no sigue.
        val hecho = estado(mision("a", 1002, 20, 15), mision("b", 1007, 50, 50, semanal = true))
        assertEquals(0, CazaPorSuCuenta.faltanDe(hecho, 1007))
        assertFalse(CazaPorSuCuenta.sigue(fabre, hecho, null, null))
        // Sin el estado del pase no se sabe: sigue.
        assertTrue(CazaPorSuCuenta.sigue(fabre, null, null, null))
        // Las cartas: mientras le falte esa; el equipo: mientras le quede tope.
        val c = fabre.copy(tipo = CazaPorSuCuenta.Tipo.CARTAS, carta = 4001)
        assertTrue(CazaPorSuCuenta.sigue(c, null, setOf(4001, 4002), null))
        assertFalse(CazaPorSuCuenta.sigue(c, null, setOf(4002), null))
        val eq = fabre.copy(tipo = CazaPorSuCuenta.Tipo.EQUIPO)
        assertTrue(CazaPorSuCuenta.sigue(eq, null, null, 60_000L))
        assertFalse(CazaPorSuCuenta.sigue(eq, null, null, 0L))
    }

    @Test fun `el orden es su equipo, su pase y sus cartas, cada uno con su motivo cuando no hay`() {
        val pase = estado(mision("a", 1002, 20, 15))
        val todo = CazaPorSuCuenta.elegir("Redingo", 70, d, null, equipoKnight.copy(quedaMs = 0L), emptySet(), pase, simular = ::simularKnight)
        // Sin tope de equipo y sin cartas por buscar: el pase.
        assertEquals(CazaPorSuCuenta.Tipo.PASE, todo.objetivo?.tipo, todo.motivo)
        // v1.277: las cartas, al final (antes iban antes que el pase).
        val nada = CazaPorSuCuenta.elegir("Redingo", 70, d, null, equipoKnight.copy(quedaMs = 0L), emptySet(), estado()) { _, _ -> null }
        assertNull(nada.objetivo)
        assertEquals("Equipo: hoy ya usó su tope; mañana sigue. Pase: no le quedan misiones de cazar que sumen XP. " +
            "Cartas: ya no le falta ninguna carta común.", nada.motivo)
    }

    @Test fun `el pase sin avance en 20 minutos en su mapa se deja`() {
        val a = CazaPorSuCuenta.Avance()
        var t = 1_000_000L
        assertFalse(a.tic(1002, 5, true, t))
        // 19 min en su mapa sin avanzar: todavía no.
        repeat(19) { t += 60_000L; assertFalse(a.tic(1002, 5, true, t)) }
        // Fuera de su mapa (viajando, en la tienda) no cuenta.
        repeat(30) { t += 60_000L; assertFalse(a.tic(1002, 5, false, t)) }
        // Un salto (la app estuvo cerrada) cuenta como mucho 2 min.
        t += 60_000L; assertFalse(a.tic(1002, 5, true, t))
        t += 3_600_000L; assertTrue(a.tic(1002, 5, true, t), "19 + 2 min")
        // Avanzó: vuelve a empezar.
        t += 60_000L; assertFalse(a.tic(1002, 4, true, t))
        repeat(20) { t += 60_000L; a.tic(1002, 4, true, t) }
        t += 60_000L; assertTrue(a.tic(1002, 4, true, t))
        // Otro monstruo: vuelve a empezar.
        t += 60_000L; assertFalse(a.tic(1007, 50, true, t))
        a.reiniciar()
        t += 3_600_000L; assertFalse(a.tic(1007, 50, true, t))
    }

    /** El plan a largo plazo de cada uno (v1.272) en su ficha: lo que vale su zeny, lo que tarda al 99 y lo que espera zeny. */
    @Test fun `el plan de cada uno en su ficha`() {
        val ruta = (0 until 10).map { PlanALargoPlazo.Tramo(10.0, 10_000.0, 10 + it * 3, 12 + it * 3) }
        val arma = PlanALargoPlazo.Inversion("Arma", PlanALargoPlazo.Tipo.PIEZA, 500_000, 0.5, saldoMinimo = (500_000 / 0.6).toLong(), id = 1)
        val p = assertNotNull(PlanALargoPlazo.precio(ruta, 0, 0, listOf(arma), expRef = 100_000.0, zenyRef = 10_000.0))
        val f = PlanALargoPlazo.ficha(p, conCompras = true)
        assertTrue(f.vale.startsWith("1 zeny vale ≈ 5") && f.vale.endsWith(" EXP en su ruta (antes, 10 siempre)"), f.vale)
        // 94,4 h con el arma comprada por el camino; 100 h sin comprar nada.
        val al99 = assertNotNull(f.al99)
        assertTrue(al99.startsWith("Al 99: ~94 h (3") && al99.endsWith(" días de caza) con lo que la app compra y refina por el camino (6 h menos que sin comprar nada)"), al99)
        assertTrue(f.esperan?.startsWith("Esperan zeny: Arma (≈500") == true, f.esperan)
        // Sin «Comprar y refinar equipo», la ruta sin compras y nada espera zeny.
        val sin = PlanALargoPlazo.ficha(p, conCompras = false)
        assertTrue(sin.al99?.startsWith("Al 99: ~100 h (4") == true && sin.al99!!.endsWith(" días de caza) a su ritmo de ahora"), sin.al99)
        assertNull(sin.esperan)
        // Sin nada por pagar: manda la EXP.
        val nada = PlanALargoPlazo.ficha(assertNotNull(PlanALargoPlazo.precio(ruta, 0, 0, emptyList(), expRef = 100_000.0, zenyRef = 10_000.0)), conCompras = true)
        assertEquals("Su zeny casi no adelanta su ruta: manda la EXP", nada.vale)
        assertNull(nada.esperan)
        assertTrue(nada.al99?.endsWith("a su ritmo de ahora") == true, nada.al99)
    }
}
