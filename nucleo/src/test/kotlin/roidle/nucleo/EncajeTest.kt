package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.185: la carta que pide la fase de la build se encaja sola en la pieza puesta con encaje libre: se quita la pieza, se encaja y se vuelve
 * a poner. Las de la build no se registran en el álbum (registrar gasta la carta). v1.382: también en una pieza de paso, y ninguna que la build
 * pida desde su nivel se registra (antes, solo en la que llevan todas las fases, y se guardaban solo las de la última).
 */
class EncajeTest {
    private val d = DatosDelJuego.delRecurso()
    private val base = d.builds.first { it.id == "cavaleiro-tyr" }
    /** Calzado: Botas [1] (2406) en toda la build, con la Carta Chonchon (4009). */
    private fun build(vararg fases: EquipoDeFase) = base.copy(equipoCompleto = fases.toList())
    private fun fase(desde: Int, hasta: Int, botas: Int, vararg cartas: Int) = EquipoDeFase("F$desde", desde, hasta,
        listOf(PiezaDeBuild(RanuraDeBuild.CALZADO, botas, emptyList(), "prueba")), cartas.map { CartaDeRanura(RanuraDeBuild.CALZADO, it, "prueba") })
    private val botas = EnMochila(1, 2406, 5, 1, 64L, 0)
    private val chonchon = EnMochila(7, 4009, 6, 1, 0L, 0)

    @Test fun `la carta de la build va en la pieza definitiva puesta con encaje libre`() {
        val b = build(fase(1, 50, 2406, 4009), fase(51, 99, 2406, 4009))
        val p = assertNotNull(Encaje.siguiente(b, 20, listOf(botas, chonchon), d))
        assertEquals(4009, p.carta); assertEquals(7, p.cartaIndice); assertEquals(1, p.pieza.indice)
        assertEquals("Carta Chonchon en Botas [1]", p.texto)
        // Ya con la carta: no hay encaje libre.
        assertNull(Encaje.siguiente(b, 20, listOf(botas.copy(cartas = listOf(4009, 0, 0, 0)), chonchon), d))
        // Sin la carta en la mochila, nada.
        assertNull(Encaje.siguiente(b, 20, listOf(botas), d))
    }

    @Test fun `se encaja en una de paso, y no en una sin encaje ni en una que no es de la build`() {
        // En la fase siguiente la build pide otras botas (las de tienda, 2405), sin encaje: estas son de paso y es el único lugar para la carta
        // (v1.382; antes se guardaba y no se encajaba nunca).
        val b = build(fase(1, 50, 2406, 4009), fase(51, 99, 2405, 4009))
        assertEquals("Carta Chonchon en Botas [1]", Encaje.siguiente(b, 20, listOf(botas, chonchon), d)?.texto)
        // Ya en la última fase, con las 2405 puestas (sin encaje): no.
        assertNull(Encaje.siguiente(b, 60, listOf(EnMochila(1, 2405, 5, 1, 64L, 0), chonchon), d))
        // Una pieza que no es de la build (aunque tenga encaje) no recibe cartas.
        val otra = build(fase(1, 99, 2405, 4009))
        assertNull(Encaje.siguiente(otra, 20, listOf(botas, chonchon), d))
        // Y una que se intentó hace poco y falló, tampoco.
        val bien = build(fase(1, 99, 2406, 4009))
        assertNull(Encaje.siguiente(bien, 20, listOf(botas, chonchon), d) { c, i -> c == 4009 && i == 1 })
    }

    @Test fun `las que la build va a encajar no se registran en el álbum`() {
        val b = build(fase(1, 50, 2406, 4009), fase(51, 99, 2406, 4009, 4015))
        assertEquals(mapOf(4009 to 1, 4015 to 1), Encaje.reservadas(b, 20, listOf(botas, chonchon), d))
        // Ya encajada en lo puesto: la que sobra se puede registrar.
        assertEquals(mapOf(4015 to 1), Encaje.reservadas(b, 20, listOf(botas.copy(cartas = listOf(4009)), chonchon), d))
        val album = AlbumDeCartas()
        album.recibir("""{"v":1,"tipo":"oi","catalogo":"c7","registradas":[]}""")
        album.recibir("""{"v":1,"tipo":"catalogo","versao":"c7","de":1,"parte":1,"cartas":[
            {"id":4009,"nome":"Carta Chonchon","raridade":"comum","bonus":{"tipo":"flee","valor":1}},
            {"id":4015,"nome":"Carta Condor","raridade":"comum","bonus":{"tipo":"flee","valor":1}}]}""")
        album.recibir("""{"v":1,"tipo":"estado","catalogo":"c7","total":2,"registradas":{},"bonus":[],"marcos":[]}""")
        val mochila = listOf(botas, chonchon, EnMochila(8, 4015, 6, 2, 0L, 0))
        // Chonchon (1, reservada 1): no; Condor (2, reservada 1): sí, la que sobra.
        assertEquals(listOf(4015), album.paraRegistrar(mochila, Encaje.reservadas(b, 20, listOf(botas, chonchon), d)))
        assertEquals(listOf(4009, 4015), album.paraRegistrar(mochila))
    }

    private class Manos : ManosDelMandado {
        override var ahora = 1000L
        override var mapaActual = "pay_fild04"
        override val posicion get() = 10 to 10
        override fun casillas(mapa: String): MapaDeCasillas? = null
        override val zeny get() = 0L
        val bolsa = Mochila()
        val enviados = ArrayList<ByteArray>()
        val lineas = ArrayList<String>()
        override fun entidades() = emptyList<Entidad>()
        override fun mochila() = bolsa
        override fun enviar(b: ByteArray) { enviados += b }
        override fun viajar(mapa: String) {}
        override fun apagarBot() {}
        override fun volverACazar(mapa: String, config: org.json.JSONObject?) {}
        override fun linea(t: String) { lineas += t }
        fun ids() = enviados.map { Lector(it).u16() }
    }

    @Test fun `el mandado quita la pieza, encaja la carta y la vuelve a poner`() {
        val b = build(fase(1, 99, 2406, 4009))
        val m = Manos(); m.bolsa.poner(listOf(botas, chonchon))
        val plan = assertNotNull(Encaje.siguiente(b, 20, m.bolsa.todo(), d))
        val e = MandadoDeCarta(plan)
        e.tic(m)
        assertEquals(listOf(171), m.ids()) // quitar
        m.bolsa.puesto(1, 0); m.ahora += 500; e.tic(m)
        assertEquals(MandadoDeCarta.Fase.LISTA, e.fase)
        assertEquals(Encaje.CZ_LISTA, m.ids().last())
        assertEquals(7, Lector(m.enviados.last(), 2).u16()) // el índice de la carta
        e.lista(m, listOf(1, 3))
        assertEquals(MandadoDeCarta.Fase.ENCAJAR, e.fase)
        val pedido = Lector(m.enviados.last()); assertEquals(Encaje.CZ_ENCAJAR, pedido.u16()); assertEquals(7, pedido.u16()); assertEquals(1, pedido.u16())
        e.resultado(m, 1, 7, 0)
        assertTrue(e.encajada)
        assertNull(m.bolsa.objeto(7), "la carta sale de la mochila")
        assertEquals(listOf(4009), m.bolsa.objeto(1)!!.cartasPuestas)
        assertEquals(MandadoDeCarta.Fase.PONER, e.fase)
        e.tic(m)
        assertEquals(TiendaPaquetes.CZ_REQ_WEAR_EQUIP, m.ids().last())
        m.bolsa.puesto(1, 64); e.tic(m)
        assertTrue(e.terminado)
        assertTrue(m.lineas.any { "encajé Carta Chonchon en Botas [1]" in it }, m.lineas.joinToString(" | "))
    }

    @Test fun `si el servidor no ofrece la pieza no se encaja y se vuelve a poner`() {
        val b = build(fase(1, 99, 2406, 4009))
        val m = Manos(); m.bolsa.poner(listOf(botas.copy(puesto = 0L).copy(puesto = 64L), chonchon))
        val e = MandadoDeCarta(assertNotNull(Encaje.siguiente(b, 20, m.bolsa.todo(), d)))
        e.tic(m); m.bolsa.puesto(1, 0); e.tic(m)
        e.lista(m, listOf(3))
        assertFalse(e.encajada); assertNotNull(e.fallo)
        assertEquals(MandadoDeCarta.Fase.PONER, e.fase)
        assertEquals(1, m.bolsa.objeto(7)!!.cantidad, "la carta sigue en la mochila")
        e.tic(m); assertEquals(TiendaPaquetes.CZ_REQ_WEAR_EQUIP, m.ids().last())
        // Sin respuesta al quitarla: tras 10 s se rinde y no la deja quitada.
        val m2 = Manos(); m2.bolsa.poner(listOf(botas, chonchon))
        val e2 = MandadoDeCarta(assertNotNull(Encaje.siguiente(b, 20, m2.bolsa.todo(), d)))
        e2.tic(m2); m2.ahora += 11_000; e2.tic(m2)
        assertEquals(MandadoDeCarta.Fase.PONER, e2.fase); e2.tic(m2)
        assertTrue(e2.terminado, "seguía puesta: nada que volver a poner")
    }

    @Test fun `la carta encajada ocupa el primer encaje libre`() {
        val m = Mochila()
        m.poner(listOf(EnMochila(1, 1201, 5, 1, 2L, 0, listOf(4009, 0, 0, 0)), EnMochila(2, 2406, 5, 1, 64L, 0)))
        m.cartaEncajada(1, 4015); assertEquals(listOf(4009, 4015, 0, 0), m.objeto(1)!!.cartas)
        m.cartaEncajada(2, 4009); assertEquals(listOf(4009, 0, 0, 0), m.objeto(2)!!.cartas)
    }

    @Test fun `si una fase siguiente cambia la carta de esa ranura, se encaja la de ahora y las dos se guardan`() {
        // La Sobrepeliz de la odalisca: Condor del 25 al 45, Raydric desde el 46. Aquí: Chonchon hasta el 50 y Condor desde el 51.
        val b = build(fase(1, 50, 2406, 4009), fase(51, 99, 2406, 4015))
        // v1.382: la que pide ahora se usa (antes iba al álbum y el encaje quedaba vacío hasta la otra).
        assertEquals(4009, Encaje.siguiente(b, 20, listOf(botas, chonchon), d)?.carta)
        assertEquals(mapOf(4009 to 1, 4015 to 1), Encaje.reservadas(b, 20, listOf(botas, chonchon), d))
        // Con la de la fase final ya en la mochila, va esa (la pieza no cambia y encajada no sale).
        val condor = EnMochila(8, 4015, 6, 1, 0L, 0)
        assertEquals(4015, Encaje.siguiente(b, 20, listOf(botas, chonchon, condor), d)?.carta)
        // A 3 niveles de la fase final ya no se gasta la de ahora; en la final, la Condor sí y la Chonchon no se guarda más.
        assertNull(Encaje.siguiente(b, 47, listOf(botas, chonchon), d))
        assertEquals(4015, Encaje.siguiente(b, 60, listOf(botas, condor), d)?.carta)
        assertEquals(mapOf(4015 to 1), Encaje.reservadas(b, 60, listOf(botas, chonchon), d))
        // Una alternativa puesta no recibe cartas (solo la principal es definitiva).
        val conAlternativa = build(EquipoDeFase("F1", 1, 99, listOf(PiezaDeBuild(RanuraDeBuild.CALZADO, 2405, listOf(2406), "x")),
            listOf(CartaDeRanura(RanuraDeBuild.CALZADO, 4009, "x"))))
        assertNull(Encaje.siguiente(conAlternativa, 20, listOf(botas, chonchon), d))
    }

    @Test fun `una confirmacion tardia se toma y una reconexion vuelve a poner la pieza`() {
        val b = build(fase(1, 99, 2406, 4009))
        val m = Manos(); m.bolsa.poner(listOf(botas, chonchon))
        val e = MandadoDeCarta(assertNotNull(Encaje.siguiente(b, 20, m.bolsa.todo(), d)))
        e.tic(m); m.bolsa.puesto(1, 0); e.tic(m); e.lista(m, listOf(1))
        m.ahora += 11_000; e.tic(m)
        assertEquals(MandadoDeCarta.Fase.PONER, e.fase); assertNotNull(e.fallo)
        // Llega tarde la confirmación: el servidor ya gastó la carta.
        e.resultado(m, 1, 7, 0)
        assertTrue(e.encajada); assertNull(e.fallo); assertNull(m.bolsa.objeto(7))
        assertEquals(listOf(4009), m.bolsa.objeto(1)!!.cartasPuestas)
        // Otra: se corta la conexión con la pieza quitada; la mochila se vacía y vuelve después.
        val m2 = Manos(); m2.bolsa.poner(listOf(botas, chonchon))
        val e2 = MandadoDeCarta(assertNotNull(Encaje.siguiente(b, 20, m2.bolsa.todo(), d)))
        e2.tic(m2); m2.bolsa.puesto(1, 0); e2.tic(m2)
        e2.interrumpir(m2); m2.bolsa.vaciar()
        m2.ahora += 3_000; e2.tic(m2)
        assertFalse(e2.terminado, "sin la pieza a la vista espera")
        m2.bolsa.poner(listOf(botas.copy(puesto = 0L), chonchon)); m2.ahora += 1_000; e2.tic(m2)
        assertEquals(TiendaPaquetes.CZ_REQ_WEAR_EQUIP, m2.ids().last())
    }

    @Test fun `tras una reconexion larga y con los indices cambiados se pone la suya, no otra copia`() {
        // v1.200: las Botas con una runa puestas y otras iguales sin runa en la mochila.
        val b = build(fase(1, 99, 2406, 4009))
        val suyas = botas.copy(runas = listOf(Runa(20, 3, 2)))
        val m = Manos(); m.bolsa.poner(listOf(suyas, chonchon, EnMochila(9, 2406, 5, 1, 0L, 0)))
        val e = MandadoDeCarta(assertNotNull(Encaje.siguiente(b, 20, m.bolsa.todo(), d)))
        e.tic(m); m.bolsa.puesto(1, 0); e.tic(m)
        e.interrumpir(m); m.bolsa.vaciar()
        assertTrue(e.cortado, "un corte no es un rechazo: se reintenta pronto")
        // Reconecta 20 s después: con la mochila vacía espera (antes, pasados 15 s desde el corte, se rendía sin pedir ponérsela).
        m.ahora += 20_000; e.tic(m)
        assertFalse(e.terminado)
        // Llega la mochila con los índices cambiados: la otra copia quedó en el 1 y las suyas en el 5.
        m.bolsa.poner(listOf(EnMochila(1, 2406, 5, 1, 0L, 0), suyas.copy(indice = 5, puesto = 0L), chonchon))
        m.ahora += 1_000; e.tic(m)
        assertEquals(TiendaPaquetes.CZ_REQ_WEAR_EQUIP, m.ids().last())
        assertEquals(5, Lector(m.enviados.last(), 2).u16(), "las suyas, no la otra copia")
    }

    @Test fun `si el servidor encajo la carta sin que llegara la respuesta, se pone la que la tiene`() {
        // v1.200: dos Botas iguales; se corta tras pedir encajar y al volver una ya trae la carta.
        val b = build(fase(1, 99, 2406, 4009))
        val m = Manos(); m.bolsa.poner(listOf(botas, chonchon, EnMochila(9, 2406, 5, 1, 0L, 0)))
        val e = MandadoDeCarta(assertNotNull(Encaje.siguiente(b, 20, m.bolsa.todo(), d)))
        e.tic(m); m.bolsa.puesto(1, 0); e.tic(m); e.lista(m, listOf(1))
        e.interrumpir(m); m.bolsa.vaciar()
        m.bolsa.poner(listOf(EnMochila(2, 2406, 5, 1, 0L, 0), botas.copy(indice = 4, puesto = 0L, cartas = listOf(4009, 0, 0, 0))))
        m.ahora += 1_000; e.tic(m)
        assertEquals(4, Lector(m.enviados.last(), 2).u16())
    }
}
