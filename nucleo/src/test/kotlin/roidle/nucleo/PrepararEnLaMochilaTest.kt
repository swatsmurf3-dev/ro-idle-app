package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.184: la pieza de la build que rinde menos que la puesta, pero la supera refinada con pasos seguros, se refina en la mochila y
 * se pone al superarla. Antes se ponía a +0 (un rato con una pieza peor) y la puesta seguía recibiendo refinos aunque se iba a
 * cambiar (KnightSkuner: las Gafas de Protección +4 cambiadas por un Yelmo que se refinó desde +0).
 */
class PrepararEnLaMochilaTest {
    private val d = DatosDelJuego.delRecurso()
    private val build = d.builds.first { it.id == "cavaleiro-tyr" }
    /** La misma build con solo el calzado en su equipo: Botas, sin alternativas (las reales aceptan Zapatos como alternativa). */
    private val conBotas = build.copy(equipoCompleto = listOf(EquipoDeFase("Prueba", 1, 99,
        listOf(PiezaDeBuild(RanuraDeBuild.CALZADO, 2405, emptyList(), "prueba")), emptyList())))
    // Espadachín 20 con Zapatos +4 puestos (DEF 2 + refino; no son de la build); la build pide Botas (DEF 4), que están en la mochila a
    // +0; 10 Elunium. Como las Gafas de Protección +4 de KnightSkuner frente al Yelmo.
    private val puestos = EnMochila(1, 2403, 5, 1, 64L, 4)
    private val botas = EnMochila(2, 2405, 5, 1, 0L, 0)
    private val elunium = EnMochila(3, 985, 3, 10, 0L, 0)
    private val sandalias = EnMochila(9, 2401, 5, 1, 0L, 0)

    private fun calzado(m: List<EnMochila>, b: Build = conBotas) = EquipoDeBuild.revisar(b, 20, "Swordman", m, d)!!.lineas.first { it.ranura == RanuraDeBuild.CALZADO }

    @Test fun `la de la build que supera a la puesta refinada se prepara en la mochila y al superarla se pone`() {
        val l = calzado(listOf(puestos, botas, elunium))
        assertEquals(EquipoDeBuild.Estado.PREPARAR, l.estado, l.texto)
        assertEquals(2405, l.objeto); assertEquals(2, l.indice)
        val a = l.refinarA
        assertTrue(a in 1..4, "con pasos seguros: $a")
        assertTrue(EquipoDeBuild.valor(d.objeto(2405), a) > EquipoDeBuild.valor(d.objeto(2403), 4))
        assertTrue(EquipoDeBuild.valor(d.objeto(2405), a - 1) <= EquipoDeBuild.valor(d.objeto(2403), 4) + 0.01, "el primero que la supera")
        // Ponérsela todavía no: DeLaMochila solo pone las EN_MOCHILA.
        assertNull(DeLaMochila.siguiente(conBotas, 20, "Swordman", listOf(puestos, botas, elunium), d, 100_000, 0, true, null, "") { _, _ -> false })
        // Ya refinada a ese nivel, rinde más: se la pone.
        val lista = listOf(puestos, botas.copy(refino = a), elunium.copy(cantidad = 10 - 2 * a))
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA, calzado(lista).estado)
        assertEquals(2, DeLaMochila.siguiente(conBotas, 20, "Swordman", lista, d, 100_000, 0, true, null, "") { _, _ -> false }?.indice)
    }

    @Test fun `el plan de refino sube la de la mochila con pasos seguros y no refina la que se va a cambiar`() {
        val m = listOf(puestos, botas, elunium)
        // Sin preparar: el refino seguiría con los Zapatos (+4 → +5, arriesgado).
        assertEquals(listOf(1), PlanDeRefino.evaluar(m, d, 100_000, 0, false).map { it.indice })
        val prep = EquipoDeBuild.preparacion(EquipoDeBuild.revisar(conBotas, 20, "Swordman", m, d), d)
        val a = prep.piezas.getValue(2)
        assertEquals(64L, prep.reemplazar)
        val pasos = PlanDeRefino.evaluar(m, d, 100_000, 0, false, prep.piezas, prep.reemplazar)
        val paso = pasos.single()
        assertEquals(2, paso.indice); assertEquals(0L, paso.ranura); assertEquals(0, paso.paso.de)
        assertTrue("en la mochila" in paso.texto(d))
        // En la forja sigue hasta el nivel que la hace superar a la puesta, y ahí para (después, puesta, sigue el refino de siempre).
        assertNotNull(PlanDeRefino.siguiente(botas.copy(refino = a - 1), 0L, m, d, 100_000, 0, false, prep.piezas, prep.reemplazar))
        assertNull(PlanDeRefino.siguiente(botas.copy(refino = a), 0L, m, d, 100_000, 0, false, prep.piezas, prep.reemplazar))
        // Una que no se prepara no entra aunque esté en la mochila.
        assertNull(PlanDeRefino.siguiente(botas, 0L, m, d, 100_000, 0, false))
    }

    @Test fun `lo que se compra para prepararlo no se pone al salir de la tienda`() {
        // Las Botas Valhalla de Iniciante (no se refinan) puestas: las Sandalias se compran y se refinan a +3 antes de ponérselas.
        val m = listOf(EnMochila(1, 2456, 5, 1, 64L, 0), elunium)
        val r = EquipoDeBuild.revisar(build, 20, "Swordman", m, d)!!
        val l = r.lineas.first { it.ranura == RanuraDeBuild.CALZADO }
        assertEquals(EquipoDeBuild.Estado.COMPRAR, l.estado, l.texto); assertEquals(3, l.refinarA)
        val plan = assertNotNull(DirectorDeEquipo.planDeLaBuild("Prueba", "f", r, 1_000_000, 0, d, conMochila = false))
        val piezas = listOf(DirectorDeEquipo.Compra(plan.objeto, plan.precio, plan.ponerEn, plan.ponerse)) + plan.lote
        assertFalse(piezas.first { it.objeto.id == 2401 }.ponerse, "las Sandalias se refinan antes de ponérselas")
        // Compradas, quedan en la mochila: se preparan ahí.
        assertEquals(EquipoDeBuild.Estado.PREPARAR, calzado(m + sandalias, build).estado)
    }

    private class Manos : ManosDelMandado {
        override var ahora = 1000L
        override var mapaActual = "pay_fild04"
        override val posicion get() = 162 to 192
        override fun casillas(mapa: String): MapaDeCasillas? = null
        override val zeny get() = 100_000L
        val bolsa = Mochila()
        val enviados = ArrayList<Int>()
        var regreso: String? = null
        val lineas = ArrayList<String>()
        override fun entidades() = listOf(Entidad(123L, 6, "Hollgrehenn", 163, 193))
        override fun mochila() = bolsa
        override fun enviar(b: ByteArray) { enviados += Lector(b).u16() }
        override fun viajar(mapa: String) { mapaActual = mapa }
        override fun apagarBot() {}
        override fun volverACazar(mapa: String, config: org.json.JSONObject?) { regreso = mapa }
        override fun linea(t: String) { lineas += t }
    }

    @Test fun `en la forja la de la mochila no se quita ni se vuelve a poner y queda en la mochila`() {
        val m = Manos()
        m.bolsa.poner(listOf(puestos, botas, elunium))
        val prep = EquipoDeBuild.preparacion(EquipoDeBuild.revisar(conBotas, 20, "Swordman", m.bolsa.todo(), d), d)
        val a = prep.piezas.getValue(2)
        val plan = PlanDeRefino.evaluar(m.bolsa.todo(), d, m.zeny, 0, false, prep.piezas, prep.reemplazar).single()
        val siguiente: (EnMochila, List<EnMochila>, Long) -> PlanDeRefino.Paso? = { p, mo, z -> PlanDeRefino.siguiente(p, 0L, mo, d, z, 0, false, prep.piezas, prep.reemplazar) }
        val r = MandadoDeRefino(plan, m.bolsa.objeto(2)!!, 0, "pay_fild04", siguiente)
        r.tic(m, true); r.tic(m, false); r.tic(m, false); r.tic(m, false)
        assertEquals(MandadoDeRefino.Fase.ABRIR, r.fase)
        r.abierta(m); r.tic(m, false)
        // No está puesta: va directo a pedir su ficha, sin quitarse nada.
        assertEquals(MandadoDeRefino.Fase.FICHA, r.fase)
        assertEquals(0, m.enviados.count { it == 171 })
        for (nivel in 0 until a) {
            r.ficha(m, RefinoServidor.Ficha(2, 2405, nivel, "pode", 985, 2, 10 - 2 * nivel, 1000, 10000, 0, 0, m.zeny, false))
            assertEquals(MandadoDeRefino.Fase.RESULTADO, r.fase, "nivel +$nivel")
            m.bolsa.quitar(3, 2); m.bolsa.refinado(2, nivel + 1)
            r.resultado(m, 2, 0, nivel + 1)
        }
        // Llegó al nivel que la hace superar a los Zapatos: para, y queda en la mochila (ponérsela lo decide la revisión del equipo).
        assertEquals(a, r.subidos)
        assertEquals(MandadoDeRefino.Fase.RESTAURAR, r.fase)
        r.tic(m, false)
        assertTrue(r.terminado); assertEquals("pay_fild04", m.regreso)
        assertEquals(0, m.enviados.count { it == TiendaPaquetes.CZ_REQ_WEAR_EQUIP })
        assertTrue(m.lineas.any { "queda en la mochila" in it }, m.lineas.joinToString(" | "))
        assertEquals(64L, m.bolsa.objeto(1)!!.puesto, "los Zapatos siguen puestos mientras tanto")
    }
}
