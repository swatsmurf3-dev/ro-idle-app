package roidle.nucleo

import org.junit.Test
import kotlin.test.*

/**
 * v1.320: la ficha de la forja con un rechazo y sin el paso siguiente (`degrau`). El cliente del juego la toma igual (`onFichaDeRefino`)
 * y muestra el rechazo antes de mirar el paso (`recusaDoRefino`: «Esta peça chegou ao topo», «Esta peça não aceita refino»). La app la
 * descartaba entera: el rechazo no quedaba anotado como 0 % (v1.172) y la forja volvía a planear esa pieza cada hora, con un viaje a
 * Prontera cada vez; la que creía a otro refino tampoco se corregía.
 */
class RechazoDeLaForjaV320Test {
    private val d = DatosDelJuego.delRecurso()

    @Test fun `el rechazo sin paso siguiente se lee y queda anotado`() {
        val antes = RefinoServidor.tasasTexto()
        try {
            // La Guitarra de la tienda puesta a +3, con Oridecon y zeny: el refino la planea.
            val mochila = listOf(EnMochila(1, 1907, 4, 1, 2, 3), EnMochila(2, 984, 3, 20, 0, 0))
            for (degrau in listOf(""","degrau":null""", "")) {
                RefinoServidor.olvidarTasas()
                assertTrue(PlanDeRefino.evaluar(mochila, d, 1_000_000, 0, false).any { it.itemId == 1907 })
                val f = assertNotNull(RefinoServidor.leer("""{"v":1,"indice":1,"itemId":1907,"refino":3,"teto":10,"motivo":"nao-refinavel","zeny":1000000$degrau}"""),
                    "sin «degrau»$degrau")
                assertEquals("nao-refinavel", f.motivo)
                assertNotNull(RefinoServidor.impedimento(f, PlanDeRefino.evaluar(mochila, d, 1_000_000, 0, false).first { it.itemId == 1907 },
                    mochila[0].copy(puesto = 0), mochila, 1_000_000, 0), "un rechazo no autoriza nada")
                RefinoServidor.anotarTasa(f)
                assertEquals(0, RefinoServidor.tasaVista(1907, 3))
                assertTrue(PlanDeRefino.evaluar(mochila, d, 1_000_000, 0, false).none { it.itemId == 1907 }, "ya no se vuelve por ella")
            }
        } finally { RefinoServidor.olvidarTasas(); RefinoServidor.cargarTasas(antes) }
    }

    @Test fun `un rechazo pasajero sin paso no deja tasa, y sin rechazo no hay ficha`() {
        val antes = RefinoServidor.tasasTexto()
        try {
            RefinoServidor.olvidarTasas()
            val vestida = assertNotNull(RefinoServidor.leer("""{"v":1,"indice":1,"itemId":1907,"refino":4,"motivo":"esta-vestida","zeny":1000000}"""))
            RefinoServidor.anotarTasa(vestida)
            assertNull(RefinoServidor.tasaVista(1907, 4), "sin el paso no se sabe la tasa: no se anota 0 %")
            // «pode» sin el paso, o con un paso incompleto: no hay qué autorizar (como antes).
            assertNull(RefinoServidor.leer("""{"v":1,"indice":1,"itemId":1907,"refino":4,"motivo":"pode","zeny":1000000}"""))
            assertNull(RefinoServidor.leer("""{"v":1,"indice":1,"itemId":1907,"refino":4,"motivo":"pode","zeny":1000000,"degrau":{"materialId":0,"materialPrecisa":0,"materialTem":0,"preco":0,"taxa":0}}"""))
            // Con el paso, como siempre.
            val conPaso = assertNotNull(RefinoServidor.leer("""{"v":1,"indice":1,"itemId":1907,"refino":4,"motivo":"pode","zeny":1000000,"degrau":{"materialId":984,"materialPrecisa":1,"materialTem":20,"preco":5000,"taxa":6000}}"""))
            assertEquals(984, conPaso.material); assertEquals(6000, conPaso.tasa)
        } finally { RefinoServidor.olvidarTasas(); RefinoServidor.cargarTasas(antes) }
    }

    private val armadura = d.objetos.first { it.equipo?.grupo == "Armor" && it.equipo.refinable && it.equipo.donde == 16 }
    private val pieza = EnMochila(7, armadura.id, 4, 1, 16, 0)
    private val mineral = EnMochila(8, 985, 3, 2, 0, 0)
    private class Manos : ManosDelMandado {
        override var ahora = 1000L
        override var mapaActual = "pay_fild04"
        override val posicion = 150 to 150
        override val zeny = 10000L
        val bolsa = Mochila()
        val enviados = ArrayList<Int>()
        override fun entidades() = listOf(Entidad(123L, 6, "Hollgrehenn", 151, 150))
        override fun mochila() = bolsa
        override fun enviar(b: ByteArray) { enviados += Lector(b).u16() }
        override fun viajar(mapa: String) { mapaActual = mapa }
        override fun apagarBot() {}
        override fun volverACazar(mapa: String, config: org.json.JSONObject?) {}
        override fun linea(t: String) {}
    }
    private fun enLaFicha(): Pair<MandadoDeRefino, Manos> {
        val m = Manos(); m.bolsa.poner(listOf(pieza, mineral))
        val p = PlanDeRefino.evaluar(m.bolsa.todo(), d, 10000, 5000, false).single()
        val r = MandadoDeRefino(p, pieza, 5000, "pay_fild04")
        r.tic(m, true); r.tic(m, false); r.tic(m, false); r.tic(m, false)
        r.abierta(m); r.tic(m, false)
        m.bolsa.puesto(7, 0); r.tic(m, false)
        assertEquals(MandadoDeRefino.Fase.FICHA, r.fase)
        return r to m
    }

    @Test fun `en la forja, el rechazo sin paso termina enseguida y corrige el refino`() {
        val antes = RefinoServidor.tasasTexto()
        try {
            // «No acepta refino» al mismo refino: vuelve sin gastar, sin esperar los 10 s de la ficha.
            val (r, m) = enLaFicha()
            r.ficha(m, assertNotNull(RefinoServidor.leer("""{"v":1,"indice":7,"itemId":${armadura.id},"refino":0,"motivo":"nao-refinavel","zeny":10000}""")))
            assertNotEquals(MandadoDeRefino.Fase.FICHA, r.fase)
            assertEquals(0, m.enviados.count { it == 2723 }, "no refina")
            // «Ya está en el tope» a +1 (la app la creía a +0): la mochila se corrige.
            val (r2, m2) = enLaFicha()
            r2.ficha(m2, assertNotNull(RefinoServidor.leer("""{"v":1,"indice":7,"itemId":${armadura.id},"refino":1,"teto":1,"motivo":"no-teto","zeny":10000}""")))
            assertEquals(1, m2.bolsa.objeto(7)?.refino)
            assertNotEquals(MandadoDeRefino.Fase.FICHA, r2.fase)
            assertEquals(0, m2.enviados.count { it == 2723 })
        } finally { RefinoServidor.olvidarTasas(); RefinoServidor.cargarTasas(antes) }
    }
}
