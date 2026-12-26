package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.353 (Angel: «si el bot está buscando por ejemplo el manto de vali para GrinSluner y su grupo, si solo le cae a 1 deja de buscarlo para el otro y
 * pasa a buscar otro item»): la pieza que buscaban varios se sigue buscando hasta que la tengan todos.
 */
class PiezasEmpezadasV353Test {
    private val d = DatosDelJuego.delRecurso()
    private val pocion = Pociones.de(listOf(504, 503, 505), d)
    private fun pieza(i: Int, id: Int, donde: Long) = EnMochila(i, id, if (donde == 2L) 4 else 5, 1, donde, 4)
    private fun build(id: String, clase: String, vararg piezas: Pair<RanuraDeBuild, Int>) = Build(id, id, listOf(clase), "", emptyList(), emptyList(),
        equipoCompleto = listOf(EquipoDeFase("prueba", 60, 80, piezas.map { (r, item) -> PiezaDeBuild(r, item, emptyList(), "") }, emptyList())))
    private val eqCaballero = listOf(pieza(1, 1463, 0x02L), pieza(2, 2316, 0x10L))
    private val eqCruzado = listOf(pieza(1, 1119, 0x02L), pieza(2, 2105, 0x20L), pieza(3, 2316, 0x10L))
    private val caballero = Luchador.armar(70, Atributos(79, 9, 48, 1, 31, 1), HpDeClase.estimar("Knight", 70, 48).toInt(), emptyMap(), eqCaballero, d, "Knight")
    private val cruzado = Luchador.armar(70, Atributos(58, 7, 71, 9, 29, 1), HpDeClase.estimar("Crusader", 70, 71).toInt(), emptyMap(), eqCruzado, d, "Crusader")
    private val habCaballero = listOf(56 to 10, 57 to 10, 5 to 10).mapNotNull { (id, n) -> d.habilidad(id, n, "") }
    private val habCruzado = listOf(253 to 10, 5 to 10).mapNotNull { (id, n) -> d.habilidad(id, n, "") }

    // Lanza y Muro buscan el Calzado [1] (donde más, pay_dun02) y, con Filo, la Bufanda [1] (pay_dun03).
    private val CALZADO = 2404
    private val BUFANDA = 2504
    private val las2 = arrayOf(RanuraDeBuild.CALZADO to CALZADO, RanuraDeBuild.CAPA to BUFANDA)
    private val soloBufanda = arrayOf(RanuraDeBuild.CAPA to BUFANDA)
    private fun suelta(id: Int) = EnMochila(30 + id % 10, id, 5, 1, 0L, 0)
    /** Los tres: Filo solo busca la Bufanda. */
    private fun losTres(lanza: List<Int> = emptyList(), muro: List<Int> = emptyList()) = integrantes(las2, lanza, muro) +
        PlanDeFarmeo.Integrante("Filo", caballero, "Knight", build("k2", "Knight", *soloBufanda), eqCaballero, habilidades = habCaballero, spMax = 300, pocion = pocion)
    private fun integrantes(buscan: Array<Pair<RanuraDeBuild, Int>>, lanza: List<Int> = emptyList(), muro: List<Int> = emptyList()) = listOf(
        PlanDeFarmeo.Integrante("Lanza", caballero, "Knight", build("k", "Knight", *buscan), eqCaballero + lanza.map { suelta(it) }, lider = true, habilidades = habCaballero, spMax = 300, pocion = pocion),
        PlanDeFarmeo.Integrante("Muro", cruzado, "Crusader", build("c", "Crusader", *buscan), eqCruzado + muro.map { suelta(it) }, tanque = true, habilidades = habCruzado, spMax = 300, pocion = pocion))
    private fun miembros(l: List<PlanDeFarmeo.Integrante>) = l.map { CazaEnGrupo.Miembro(it.nombre, it.yo, tanque = it.tanque, ataca = true, habilidades = it.habilidades, spMax = it.spMax, pocion = pocion) }

    private fun evaluar(l: List<PlanDeFarmeo.Integrante>, actual: String? = null, empezadas: Set<PiezasEmpezadas.Una> = emptySet(), descartados: Set<String> = emptySet()) =
        PlanDeFarmeo.evaluar(l, miembros(l), PlanDeFarmeo.Modo.GRUPO, true, 70, d, null, true, actual = actual, empezadas = empezadas, descartados = descartados)

    @Test fun `le cae a uno y sigue hasta que le caiga al otro`(): Unit = sinDirigirLaRecogida {
        // Con el reparto de antes de la v1.371 (la bolsa común entre todos): con la recogida dirigida a quien busca le cae varias veces más.
        val p = PiezasEmpezadas()
        val antes = losTres()
        assertTrue(p.revisar(antes).isEmpty())
        val salida = assertNotNull(evaluar(antes).salida)
        assertEquals("pay_dun02", salida.mapa)
        assertEquals("", salida.terminar())
        p.elegida(antes.map { it.nombre }, salida.aportes.map { it.pieza })

        // A Lanza le cae el Calzado. Sin lo empezado (hasta la v1.352) se iban por la Bufanda y Muro se quedaba sin el suyo.
        val despues = losTres(lanza = listOf(CALZADO))
        assertEquals("pay_dun03", evaluar(despues, "pay_dun02").salida?.mapa)
        val avisos = ArrayList<String>()
        val empezadas = p.revisar(despues) { item, tienen, faltan -> avisos += "$item $tienen $faltan" }
        assertEquals(listOf("$CALZADO [Lanza] [Muro]"), avisos)
        val sigue = assertNotNull(evaluar(despues, "pay_dun02", empezadas).salida)
        assertEquals("pay_dun02", sigue.mapa)
        assertEquals("sigue hasta que también le caiga ${sigue.terminando.first().nombre} a Muro", sigue.terminar())
        assertTrue(sigue.terminar() in sigue.texto(d), sigue.texto(d))
        // También si en medio dejó la salida (la Torre, una plaza, reiniciar la app): vuelve a la misma.
        assertEquals("pay_dun02", evaluar(despues, null, empezadas).salida?.mapa)
        p.elegida(despues.map { it.nombre }, sigue.aportes.map { it.pieza })

        // En la elección siguiente (15 min después) sigue igual, y no lo vuelve a anotar.
        val otraVez = p.revisar(despues) { item, _, _ -> avisos += "otra vez $item" }
        assertEquals(1, avisos.size)
        assertEquals("pay_dun02", evaluar(despues, "pay_dun02", otraVez).salida?.mapa)

        // Le cae a Muro: ahora sí, lo siguiente.
        val losDos = losTres(lanza = listOf(CALZADO), muro = listOf(CALZADO))
        val nada = p.revisar(losDos)
        assertTrue(nada.isEmpty())
        assertEquals("pay_dun03", evaluar(losDos, "pay_dun02", nada).salida?.mapa)
    }

    @Test fun `la parte de uno solo alcanza para terminar`(): Unit = sinDirigirLaRecogida {
        // Con el reparto de antes de la v1.371 (la bolsa común entre todos): con la recogida dirigida a quien busca le cae varias veces más.
        // La Bufanda, entre los dos, cae cada 3 h; para uno solo, cada 6 y media: hasta la v1.359, por debajo de una cada 5 h la salida terminaba
        // y solo lo empezado la sostenía. Desde la v1.360 del mapa donde ya se busca no se sale por eso.
        val l = integrantes(soloBufanda, muro = listOf(BUFANDA))
        assertEquals("pay_dun03", evaluar(l, "pay_dun03").salida?.mapa)
        val s = assertNotNull(evaluar(l, "pay_dun03", setOf(PiezasEmpezadas.Una("lanza", BUFANDA))).salida)
        assertEquals(listOf("Lanza"), s.aportes.map { it.pieza.quien })
        assertEquals(listOf("Lanza"), s.terminando.map { it.quien })
        assertTrue(s.piezasHora < 0.2)
        // Si ese mapa se dejó (murió ahí, no llegó), no insiste.
        assertNull(evaluar(l, "pay_dun03", setOf(PiezasEmpezadas.Una("lanza", BUFANDA)), descartados = setOf("pay_dun03")).salida)
    }

    @Test fun `en el grupo que lleva otra de tus cuentas, igual`(): Unit = sinDirigirLaRecogida {
        // Con el reparto de antes de la v1.371 (la bolsa común entre todos): con la recogida dirigida a quien busca le cae varias veces más.
        val l = losTres(lanza = listOf(CALZADO))
        fun elige(empezadas: Set<PiezasEmpezadas.Una>) = CazaPorSuCuenta.elegirEnGrupo(70, d, null,
            CazaPorSuCuenta.EquipoDelGrupo(l, miembros(l), true, empezadas), null, null,
            actual = CazaPorSuCuenta.Objetivo(CazaPorSuCuenta.Tipo.EQUIPO, 0, PilotoDelPase.Mapa("pay_dun02", 1.0, emptyList(), Riesgo.SEGURO), "")) { _, _ -> null }.objetivo
        assertEquals("pay_dun03", elige(emptySet())?.mapa?.mapa)
        val o = assertNotNull(elige(setOf(PiezasEmpezadas.Una("muro", CALZADO))))
        assertEquals("pay_dun02", o.mapa.mapa)
        assertTrue(o.texto.contains("sigue hasta que también le caiga") && o.texto.endsWith(" a Muro"), o.texto)
    }

    @Test fun `solo queda empezada la que buscaban los dos`() {
        val p = PiezasEmpezadas()
        // Muro ya tenía el Calzado de antes: Lanza lo buscaba solo, así que manda lo de siempre (lo que más rinda).
        val l = integrantes(las2, muro = listOf(CALZADO))
        p.elegida(l.map { it.nombre }, evaluar(l).salida!!.aportes.map { it.pieza })
        assertTrue(p.revisar(l).isEmpty())
        // A Lanza le cae y no le falta a nadie más.
        assertTrue(p.revisar(integrantes(las2, lanza = listOf(CALZADO), muro = listOf(CALZADO))).isEmpty())
    }

    @Test fun `sigue al reiniciar la app y con quien salio un rato`() {
        val p = PiezasEmpezadas()
        val l = integrantes(las2)
        p.elegida(l.map { it.nombre }, listOf(PlanDeFarmeo.Pieza("Lanza", CALZADO, "Calzado"), PlanDeFarmeo.Pieza("Muro", CALZADO, "Calzado")))
        // La app se actualiza justo antes de que caiga: al volver sabe quiénes la buscaban.
        val q = PiezasEmpezadas().also { it.cargar(p.guardar()) }
        val esperado = setOf(PiezasEmpezadas.Una("muro", CALZADO))
        assertEquals(esperado, q.revisar(integrantes(las2, lanza = listOf(CALZADO))))
        val r = PiezasEmpezadas().also { it.cargar(q.guardar()) }
        // Muro en la tienda: no cuenta en esta elección, pero lo suyo no se olvida.
        assertTrue(r.revisar(integrantes(las2, lanza = listOf(CALZADO)).take(1)).isEmpty())
        assertEquals(esperado, r.revisar(integrantes(las2, lanza = listOf(CALZADO))))
        // Otro grupo que elige lo suyo no lo toca.
        r.elegida(listOf("Arco"), listOf(PlanDeFarmeo.Pieza("Arco", BUFANDA, "Bufanda")))
        assertEquals(esperado, r.revisar(integrantes(las2, lanza = listOf(CALZADO))))
        // Lo guardado que no se entiende se ignora.
        for (t in listOf(null, "", "x\ny", ":\n:", "2404:")) assertTrue(PiezasEmpezadas().also { it.cargar(t) }.revisar(l).isEmpty())
    }
}
