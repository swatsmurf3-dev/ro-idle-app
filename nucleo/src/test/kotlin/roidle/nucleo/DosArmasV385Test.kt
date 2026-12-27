package roidle.nucleo

import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Una daga en cada mano (v1.385): la build oficial «Asesino Cruzado de Dos Dagas» la pide y la app solo sabía llevar un arma. Qué hace la guía con la mano
 * izquierda, qué cartas van en cada una, el refino de la izquierda y cuánto pega, igual que en el motor del juego.
 */
class DosArmasV385Test {
    private val d = DatosDelJuego.delRecurso()
    private val dagas = d.oficiales.first { it.id == "Assassin_Cross/duas-adagas" }.paraClase(4013)
    private val medio = dagas.equipoEn(60)!!
    private val clase = "Assassin_Cross"
    private var i = 10
    private fun lleva(id: Int, donde: Int, vararg cartas: Int, refino: Int = 0) = EnMochila(i++, id, 5, 1, donde.toLong(), refino, cartas.toList())
    private fun suelta(id: Int, cantidad: Int = 1, refino: Int = 0) = EnMochila(i++, id, if (d.objeto(id)?.tipo == "Carta") 6 else 5, cantidad, 0L, refino)
    private fun revisar(m: List<EnMochila>, nivel: Int = 60, clase: String = this.clase) = assertNotNull(EquipoDeBuild.revisar(dagas, nivel, clase, m, d, 5_000_000, 250_000))
    private fun izquierda(m: List<EnMochila>, nivel: Int = 60, clase: String = this.clase) = revisar(m, nivel, clase).lineas.single { it.ranura == RanuraDeBuild.SEGUNDA_ARMA }

    private val ESTILETE_2 = 1216; private val ESTILETE_3 = 1217; private val GLADIUS_2 = 1219; private val KATAR = 1252; private val ESCUDO = 2101
    private val HIDRA = 4035; private val DUENDE = 4060; private val TRABAJADOR = 4092; private val ANDRE = 4043; private val MINOROUS = 4126

    // ── La build ──

    @Test fun `solo esa build pide un arma en cada mano, con las cartas de cada una`() {
        val conDos = (d.builds + d.oficiales).filter { b -> listOfNotNull(b, b.trascendida).any { x -> x.equipoCompleto.any { f -> f.piezas.any { it.ranura == RanuraDeBuild.SEGUNDA_ARMA } } } }
        assertEquals(listOf("Assassin_Cross/duas-adagas"), conDos.map { it.id })
        assertTrue((d.builds + d.oficiales).flatMap { listOfNotNull(it, it.trascendida) }.flatMap { it.equipoCompleto }.all { f -> f.piezas.count { it.ranura == RanuraDeBuild.ARMA } <= 1 })
        fun cartas(f: EquipoDeFase, r: RanuraDeBuild) = f.cartas.filter { it.ranura == r }.map { it.item }
        fun piezas(f: EquipoDeFase, r: RanuraDeBuild) = f.piezas.filter { it.ranura == r }.flatMap { it.todas }
        val (inicio, _, final) = dagas.equipoCompleto
        assertTrue(piezas(inicio, RanuraDeBuild.SEGUNDA_ARMA).isEmpty() && piezas(inicio, RanuraDeBuild.ESCUDO).isNotEmpty())
        assertEquals(listOf(GLADIUS_2, ESTILETE_3, ESTILETE_2) to listOf(ESTILETE_3, GLADIUS_2, ESTILETE_2),
            piezas(medio, RanuraDeBuild.ARMA) to piezas(medio, RanuraDeBuild.SEGUNDA_ARMA))
        // La derecha tiene 2 encajes: las dos primeras son suyas y las otras tres, de la izquierda.
        assertEquals(listOf(HIDRA, DUENDE) to listOf(HIDRA, TRABAJADOR, ANDRE), cartas(medio, RanuraDeBuild.ARMA) to cartas(medio, RanuraDeBuild.SEGUNDA_ARMA))
        assertEquals(listOf(HIDRA, HIDRA, MINOROUS) to listOf(HIDRA, MINOROUS), cartas(final, RanuraDeBuild.ARMA) to cartas(final, RanuraDeBuild.SEGUNDA_ARMA))
        // Quién lleva dos: el Asesino y el Asesino Cruzado; y qué armas.
        assertEquals(listOf(true, true, false, false, false), listOf("Assassin", "Assassin_Cross", "Thief_High", "Rogue", null).map(DosArmas::puede))
        assertEquals(listOf(true, false, false), listOf(GLADIUS_2, KATAR, ESCUDO).map { DosArmas.cabe(d.objeto(it)?.equipo) })
    }

    // ── La guía ──

    @Test fun `con una daga en la derecha, compra la otra y se la pone en lugar del escudo`() {
        val m = listOf(lleva(GLADIUS_2, 2), lleva(ESCUDO, 32))
        val r = revisar(m)
        val l = r.lineas.single { it.ranura == RanuraDeBuild.SEGUNDA_ARMA }
        // El Estilete [3] no se vende: el Gladius, otro igual al de la derecha.
        assertEquals(Triple(EquipoDeBuild.Estado.COMPRAR, GLADIUS_2, 32), Triple(l.estado, l.objeto, l.ponerEn))
        assertEquals(EquipoDeBuild.tiendaEnProntera(GLADIUS_2, d)!!.let { it.first.nombre to it.second }, l.tienda?.nombre to l.precio)
        assertTrue(l.texto.contains("se compra otra en") && l.texto.contains("para la mano izquierda"), l.texto)
        assertTrue(r.lineas.none { it.ranura == RanuraDeBuild.ESCUDO }, "${r.lineas.map { it.texto }}")
        // Ya en la mochila: se la pone en la izquierda (el 32), no en la derecha.
        val con = m + suelta(GLADIUS_2)
        val puesta = izquierda(con)
        assertEquals(listOf(EquipoDeBuild.Estado.EN_MOCHILA, GLADIUS_2, 32, con.last().indice), listOf(puesta.estado, puesta.objeto, puesta.ponerEn, puesta.indice))
        val p = DeLaMochila.siguiente(dagas, 60, clase, con, d, 5_000_000, 250_000, true, null, "") { _, _ -> false }
        assertEquals(con.last().indice to 32, p?.let { it.indice to it.donde })
        // Con las dos puestas, nada más; con un Estilete [3], que la build pone antes ahí, se cambia por él (4 más de encaje que lo que pierde de ATQ).
        val dos = listOf(lleva(GLADIUS_2, 2), lleva(GLADIUS_2, 32))
        assertEquals(EquipoDeBuild.Estado.PUESTO to GLADIUS_2, izquierda(dos).let { it.estado to it.objeto })
        assertTrue(izquierda(dos).texto.contains("la build pone antes ${EquipoDeBuild.nombreConRanuras(d.objeto(ESTILETE_3), ESTILETE_3)}"), izquierda(dos).texto)
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA to ESTILETE_3, izquierda(dos + suelta(ESTILETE_3)).let { it.estado to it.objeto })
        // Pero no si perdería el refino o las cartas de la que lleva.
        for (mejor in listOf(lleva(GLADIUS_2, 32, refino = 6), lleva(GLADIUS_2, 32, HIDRA)))
            assertEquals(EquipoDeBuild.Estado.PUESTO, izquierda(listOf(dos[0], mejor, suelta(ESTILETE_3))).estado, "$mejor")
    }

    @Test fun `cuando no puede llevar dos, espera y sigue con el escudo`() {
        fun espera(m: List<EnMochila>, clase: String = this.clase, dice: String) {
            val r = revisar(m, clase = clase)
            val l = r.lineas.single { it.ranura == RanuraDeBuild.SEGUNDA_ARMA }
            assertEquals(EquipoDeBuild.Estado.SE_QUEDA, l.estado); assertTrue(l.indice == null && l.tienda == null && l.ponerEn == 0)
            assertTrue(dice in l.texto, l.texto)
        }
        // El Ladrón Trascendido, con un katar en la mano, o sin arma.
        espera(listOf(lleva(GLADIUS_2, 2), suelta(GLADIUS_2)), "Thief_High", "cuando seas Asesino Cruzado")
        espera(listOf(lleva(KATAR, 34), suelta(GLADIUS_2)), dice = "cuando lleves una daga en la derecha (ahora: ")
        espera(listOf(suelta(GLADIUS_2)), dice = "cuando lleves una daga en la derecha.")
        assertFalse(DosArmas.enLugarDelEscudo(medio, "Thief_High", listOf(lleva(GLADIUS_2, 2)), d))
        assertFalse(DosArmas.enLugarDelEscudo(medio, clase, listOf(lleva(KATAR, 34)), d))
        assertFalse(DosArmas.enLugarDelEscudo(dagas.equipoEn(30), clase, listOf(lleva(GLADIUS_2, 2)), d), "en la primera fase lleva escudo")
        assertTrue(DosArmas.enLugarDelEscudo(medio, clase, listOf(lleva(GLADIUS_2, 2)), d))
        // Los de otras builds, como siempre: la guía les pide el escudo.
        assertNull(EquipoDeBuild.revisar(d.build("assassino-katar"), 60, clase, listOf(lleva(GLADIUS_2, 2)), d)!!.lineas.firstOrNull { it.ranura == RanuraDeBuild.SEGUNDA_ARMA })
    }

    @Test fun `la que pega mas que la de la derecha se le deja a la derecha`() {
        // Un Estilete [2] en la derecha y un Gladius suelto: el cálculo de armas lo prueba primero ahí, y para la izquierda se compra otro.
        val m = listOf(lleva(ESTILETE_2, 2), suelta(GLADIUS_2))
        assertEquals(EquipoDeBuild.Estado.COMPRAR to GLADIUS_2, izquierda(m).let { it.estado to it.objeto })
        // Con el Gladius ya en la derecha, el Estilete va a la izquierda mientras tanto… y no se compra otro peor.
        val despues = listOf(lleva(GLADIUS_2, 2), suelta(ESTILETE_2))
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA to ESTILETE_2, izquierda(despues).let { it.estado to it.objeto })
    }

    @Test fun `farmea la que la build pone antes, si solo cae`() {
        val m = listOf(lleva(GLADIUS_2, 2), lleva(GLADIUS_2, 32))
        val objetivos = EquipoDeBuild.paraFarmear(dagas, 60, clase, m, d)
        assertEquals("la que su build pone antes en la mano izquierda", objetivos.single { it.ranura == RanuraDeBuild.SEGUNDA_ARMA && it.itemId == ESTILETE_3 }.razon)
        assertTrue(objetivos.none { it.ranura == RanuraDeBuild.ESCUDO }, "$objetivos")
        // Con el Estilete [3] en la derecha sigue haciendo falta el de la izquierda; con uno en la mochila, ya no.
        fun busca(m: List<EnMochila>) = EquipoDeBuild.paraFarmear(dagas, 60, clase, m, d).any { it.ranura == RanuraDeBuild.SEGUNDA_ARMA }
        assertTrue(busca(listOf(lleva(ESTILETE_3, 2), lleva(GLADIUS_2, 32))))
        assertFalse(busca(listOf(lleva(GLADIUS_2, 2), lleva(ESTILETE_3, 32))))
        assertFalse(busca(m + suelta(ESTILETE_3)))
        assertFalse(busca(listOf(lleva(KATAR, 34))))
    }

    // ── Las cartas ──

    @Test fun `las cartas iguales van una en cada daga`() {
        val derecha = lleva(GLADIUS_2, 2); val izq = lleva(ESTILETE_3, 32); val hidras = suelta(HIDRA, 2)
        // Primero la de la derecha, y con la suya puesta, la otra va a la izquierda.
        val primera = assertNotNull(Encaje.siguiente(dagas, 60, listOf(derecha, izq, hidras), d, clase = clase))
        assertEquals(HIDRA to derecha.indice, primera.carta to primera.pieza.indice)
        val segunda = assertNotNull(Encaje.siguiente(dagas, 60, listOf(derecha.copy(cartas = listOf(HIDRA)), izq, hidras.copy(cantidad = 1)), d, clase = clase))
        assertEquals(HIDRA to izq.indice, segunda.carta to segunda.pieza.indice)
        // Con una en cada una, ninguna más; y el Álbum no se queda con las que faltan.
        assertNull(Encaje.siguiente(dagas, 60, listOf(derecha.copy(cartas = listOf(HIDRA, DUENDE)), izq.copy(cartas = listOf(HIDRA, TRABAJADOR, ANDRE)), suelta(HIDRA)), d, clase = clase))
        fun guarda(vararg m: EnMochila) = Encaje.reservadas(dagas, 60, m.toList() + hidras, d)[HIDRA] ?: 0
        assertTrue(guarda(derecha, izq) > guarda(derecha.copy(cartas = listOf(HIDRA)), izq), "${guarda(derecha, izq)}")
        assertTrue(guarda(derecha.copy(cartas = listOf(HIDRA)), izq) > 0)
    }

    @Test fun `busca las cartas de la izquierda cuando ya lleva las dos dagas`() {
        fun busca(m: List<EnMochila>) = CartasDeBuild.elegir(dagas, 60, clase, m, d, true, false, 0L)
        val dos = busca(listOf(lleva(GLADIUS_2, 2, HIDRA, DUENDE), lleva(ESTILETE_3, 32)))
        assertEquals(CartasDeBuild.Etapa.YA, dos.buscar[TRABAJADOR]?.etapa, "${dos.buscar.keys} ${dos.no}")
        val una = busca(listOf(lleva(KATAR, 34)))
        assertEquals("hasta que lleve una daga en cada mano", una.no[TRABAJADOR])
    }

    // ── La forja ──

    @Test fun `la de la mano izquierda tambien se refina, y vuelve a su mano`() {
        val izq = lleva(GLADIUS_2, 32, refino = 2)
        val m = listOf(lleva(GLADIUS_2, 2, refino = 5), izq, EnMochila(90, d.objeto(GLADIUS_2)!!.equipo!!.let { d.refino!!.siguiente(it, 2)!!.material }, 3, 30, 0L, 0))
        val paso = PlanDeRefino.evaluar(m, d, 5_000_000, 0, false).first { it.indice == izq.indice }
        assertEquals(32L, paso.ranura)
        // Un arma que no va en esa mano, no.
        assertTrue(PlanDeRefino.evaluar(listOf(lleva(1601, 32), m[2]), d, 5_000_000, 0, false).isEmpty())
    }

    // ── Cuánto pega ──

    /** Uno con esos atributos sin contar el bono de su clase (como los pide el motor), armado desde cero. */
    private fun armado(clase: String, nivel: Int, a: Atributos, equipo: List<EnMochila>): Luchador {
        val b = ClasesDelMotor.bono(clase, 50)
        val l = Luchador.armar(nivel, Atributos(a.str + b.str, a.agi + b.agi, a.vit + b.vit, a.int + b.int, a.dex + b.dex, a.luk + b.luk), 6000, emptyMap(), equipo, d, clase, sumarEquipo = true)
        val pasivas = mapOf(48 to 10, 49 to 10, Maestrias.MANO_DERECHA to 5, Maestrias.MANO_IZQUIERDA to 4)
        return Maestrias.aplicar(l, pasivas, pasivas.keys, d)
    }

    @Test fun `pega como en el motor del juego`() {
        // Lo que da el motor del juego por golpe a un Poporing, un Strouf y un Baphomet Jr., y sus golpes por segundo.
        val cruzado = Atributos(80, 80, 20, 1, 30, 1); val asesino = Atributos(70, 80, 20, 1, 30, 30)
        val derecha = lleva(GLADIUS_2, 2, HIDRA, refino = 5)
        val casos = listOf(
            Triple(armado("Assassin_Cross", 71, cruzado, listOf(derecha)), listOf(419, 324, 329), 1.86),
            Triple(armado("Assassin_Cross", 71, cruzado, listOf(derecha, lleva(GLADIUS_2, 32, refino = 4))), listOf(652, 505, 509), 1.79),
            // La carta Esqueleto trabajador (+15 % a los medianos) va en la izquierda y sube solo el golpe de la derecha.
            Triple(armado("Assassin_Cross", 71, cruzado, listOf(derecha, lleva(ESTILETE_3, 32, HIDRA, TRABAJADOR))), listOf(698, 495, 495), 1.79),
            Triple(armado("Assassin", 80, asesino, listOf(derecha)), listOf(358, 267, 292), 1.85),
            Triple(armado("Assassin", 80, asesino, listOf(derecha, lleva(GLADIUS_2, 32, refino = 4))), listOf(520, 387, 423), 1.77))
        for ((l, motor, ritmo) in casos) {
            for ((mob, golpe) in listOf(1031, 1065, 1101).zip(motor)) {
                val mio = MotorDeCaza.pelea(l, d.monstruos[mob]!!, d.combate!!, 1.0, 100) { 0 }.danoPorGolpe
                assertTrue(abs(mio / golpe - 1) < 0.03, "${l.clase} contra $mob: $mio, el motor $golpe")
            }
            assertEquals(ritmo, 1 / l.intervaloSeg, 0.01)
        }
    }

    @Test fun `de los numeros del servidor se quita lo de la izquierda`() {
        val a = Atributos(80, 80, 20, 1, 30, 1)
        val derecha = lleva(GLADIUS_2, 2, refino = 5); val izq = lleva(ESTILETE_3, 32, refino = 3)
        val solo = armado(clase, 71, a, listOf(derecha))
        // El servidor suma el ATQ de las dos a la izquierda de su número, y el refino de las dos a la derecha (motor del juego).
        val atq = solo.atkStatus + d.objeto(GLADIUS_2)!!.equipo!!.atk + d.objeto(ESTILETE_3)!!.equipo!!.atk
        val refinos = 5 * Luchador.refinoArma(d.objeto(GLADIUS_2)!!.equipo!!.nivel) + 3 * Luchador.refinoArma(d.objeto(ESTILETE_3)!!.equipo!!.nivel)
        val l = Luchador.armar(71, solo.atributos, 6000, mapOf("ATK" to atq.toLong(), "ATK arma" to refinos.toLong()), listOf(derecha, izq), d, clase)
        assertEquals(listOf(solo.atkStatus, solo.atkArma, solo.atkRefino), listOf(l.atkStatus, l.atkArma, l.atkRefino))
        assertEquals(SegundaArma("Dagger", d.objeto(ESTILETE_3)!!.equipo!!.nivel, d.objeto(ESTILETE_3)!!.equipo!!.atk, 3), l.segundaArma)
        // Con un escudo, o con otra clase, no hay segunda.
        assertNull(Luchador.armar(71, a, 6000, emptyMap(), listOf(derecha, lleva(ESCUDO, 32)), d, clase).segundaArma)
        assertNull(Luchador.armar(71, a, 6000, emptyMap(), listOf(derecha, izq), d, "Rogue").segundaArma)
    }

    @Test fun `al probar otra pieza, la segunda sale o sigue como en el juego`() {
        val a = Atributos(80, 80, 20, 1, 30, 1)
        val m = listOf(lleva(GLADIUS_2, 2, refino = 5), lleva(GLADIUS_2, 32, refino = 4))
        val l = armado(clase, 71, a, m)
        fun en(id: Int, donde: Int) = d.objeto(id)!!.let { it.copy(equipo = it.equipo!!.copy(donde = donde)) }
        fun con(id: Int, donde: Int) = assertNotNull(Proyeccion.conPieza(l, m, en(id, donde), d))
        val poporing = d.monstruos[1031]!!
        fun pega(x: Luchador) = MotorDeCaza.pelea(x, poporing, d.combate!!, 1.0, 100) { 0 }.danoPorGolpe
        // Otra daga en la derecha: la izquierda sigue. Un katar o un escudo: se va, y el golpe vuelve a ser de una sola arma (a su velocidad).
        assertNotNull(con(ESTILETE_3, 2).segundaArma); assertEquals(l.amotionMs, con(ESTILETE_3, 2).amotionMs)
        assertNull(con(KATAR, 34).segundaArma)
        val conEscudo = con(ESCUDO, 32); val sola = armado(clase, 71, a, m.take(1))
        assertNull(conEscudo.segundaArma)
        assertEquals(pega(sola), pega(conEscudo), 0.5); assertTrue(abs(sola.amotionMs - conEscudo.amotionMs) <= 2, "${sola.amotionMs} ${conEscudo.amotionMs}")
        // Y ponerse la segunda le sube el golpe más de lo que la frena.
        val dos = assertNotNull(Proyeccion.conPieza(sola, m.take(1), en(GLADIUS_2, 32), d, refino = 4))
        assertTrue(abs(dos.amotionMs - l.amotionMs) <= 2, "${dos.amotionMs} ${l.amotionMs}")
        assertTrue(pega(dos) / dos.intervaloSeg > 1.3 * pega(sola) / sola.intervaloSeg)
    }
}
