package roidle.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import roidle.nucleo.CartasDeArma
import roidle.nucleo.Evento
import roidle.nucleo.Hallazgos
import roidle.nucleo.Runa

/**
 * v1.369 (Angel: «saber perfectamente si cayó un equipo o objeto raro o útil al personaje, ya que en la ventana de actividad son muchas
 * notificaciones y todo se va quedando abajo y abajo»): lo que recoge cada personaje y vale la pena mirar queda aparte ([Registro.hallazgos]),
 * con por qué lo guarda quien lo recogió (lo que dice su mochila).
 */
class HallazgosV369Test {
    /** Una carta que no sale en ninguna build (sin build elegida, la de una build se guarda por eso antes que por su arma). */
    private val trabajador = (4001..4400).first { Registro.datos.objeto(it) != null && it !in Registro.datos.objetosDeBuilds }
    private val broquel = 2103
    private val jellopy = 909

    @Before @After fun deCero() {
        Registro.hallazgos.vaciar(); Registro.alHallazgo = null; Registro.cartasDeArma.clear(); Registro.mochila = emptyList()
        Registro.nombrePersonaje = ""; Registro.objetoBuscado = null; Acompanantes.lista.clear()
    }

    @Test fun `la carta para su arma que recoge un acompañante queda como hallazgo que le sirve, con su linea en el registro`() {
        val a = Acompanante(0).apply { nombre = "Eva"; mapa = "pay_fild01" }
        Registro.cartasDeArma["eva"] = CartasDeArma.Eleccion(1463, emptyList(), 1, listOf(CartasDeArma.Opcion(trabajador, 11.0)), setOf(trabajador))
        val avisados = ArrayList<Hallazgos.Hallazgo>()
        Registro.alHallazgo = { avisados += it }
        a.aplicar(Evento.Recogido(trabajador, 1, emptyList()))
        val h = Registro.hallazgos.recientes().single()
        assertEquals("Eva", h.quien)
        assertEquals("pay_fild01", h.mapa)
        assertEquals(Hallazgos.Tipo.CARTA, h.tipo)
        assertEquals("es para su arma", h.motivo)
        assertEquals(Hallazgos.Destino.LE_SIRVE, h.destino)
        assertEquals(listOf(h), avisados)
        val nombre = Registro.datos.objeto(trabajador)!!.nombre
        assertTrue(Registro.bitacora(5), Registro.bitacora(5).contains("[Eva] Recogió $nombre: es para su arma."))
        // La segunda igual va en la misma fila y no repite la línea.
        a.aplicar(Evento.Recogido(trabajador, 1, emptyList()))
        assertEquals(2, Registro.hallazgos.recientes().single().cantidad)
        assertEquals(1, Registro.bitacora(20).lines().count { "Recogió $nombre" in it })
    }

    @Test fun `lo de todos los dias no es un hallazgo y una pieza con sus runas si`() {
        val a = Acompanante(1).apply { nombre = "Ana"; mapa = "prt_fild08" }
        a.aplicar(Evento.Recogido(jellopy, 3, emptyList()))
        assertEquals(0, Registro.hallazgos.cuantos)
        val runas = listOf(Runa(1, 20, 0), Runa(13, 6, 3))
        a.aplicar(Evento.Recogido(broquel, 1, runas))
        val h = Registro.hallazgos.recientes().single()
        assertEquals(Hallazgos.Tipo.EQUIPO, h.tipo)
        assertEquals(runas, h.runas)
        assertTrue("Con runa Legendaria, es de las que hay que mirar", h.destacado)
        // El botín se sigue sumando como antes.
        assertNotNull(a.botin)
    }

    @Test fun `lo que recoge la principal tambien, y lo que buscabas aunque caiga seguido`() {
        Registro.nombrePersonaje = "Arkan"; Registro.mapaActual = "pay_fild01"
        Registro.aplicar(Evento.Recogido(jellopy, 1, emptyList()))
        assertEquals(0, Registro.hallazgos.cuantos)
        Registro.objetoBuscado = jellopy
        Registro.aplicar(Evento.Recogido(jellopy, 2, emptyList()))
        val h = Registro.hallazgos.recientes().single()
        assertEquals("Arkan", h.quien)
        assertTrue(h.buscado)
        assertEquals(Hallazgos.Tipo.OBJETO, h.tipo)
        assertEquals(2, h.cantidad)
    }

    @Test fun `sin su nombre todavia no se anota y un fallo al mirarlo no corta la caza`() {
        val a = Acompanante(2).apply { mapa = "pay_fild01" }
        a.aplicar(Evento.Recogido(broquel, 1, emptyList()))
        assertEquals(0, Registro.hallazgos.cuantos)
        Registro.anotarHallazgo(broquel, 1, emptyList(), "Eva", "pay_fild01") { _, _ -> error("no se pudo mirar su mochila") }
        assertEquals(0, Registro.hallazgos.cuantos)
        assertFalse(Registro.hallazgos.recientes().any { it.quien == "Eva" })
    }

    @Test fun `lo que la tienda no compra pero le sirve sale como que le sirve`() {
        // En la venta, «la tienda no lo compra» va antes que «es para su arma»: el hallazgo mira primero si le sirve.
        val sinPrecio = trabajador
        assertTrue("Las cartas no tienen precio en la tienda", Registro.datos.objeto(sinPrecio)!!.ventaNpc <= 0)
        val a = Acompanante(0).apply { nombre = "Eva"; mapa = "pay_fild01" }
        assertEquals("la tienda no lo compra", a.motivoParaGuardar(roidle.nucleo.EnMochila(5, sinPrecio, 6, 1, 0L, 0)))
        Registro.cartasDeArma["eva"] = CartasDeArma.Eleccion(1463, emptyList(), 1, listOf(CartasDeArma.Opcion(sinPrecio, 11.0)), setOf(sinPrecio))
        a.aplicar(Evento.Recogido(sinPrecio, 1, emptyList()))
        val h = Registro.hallazgos.recientes().single()
        assertEquals("es para su arma", h.motivo)
        assertEquals(Hallazgos.Destino.LE_SIRVE, h.destino)
    }

    @Test fun `los motivos que cuentan como que le sirve son los que escribe la venta`() {
        // Si alguien cambia el texto de un motivo en la venta, el hallazgo dejaría de salir como «le sirve» sin que nada avise.
        val fuente = java.io.File("src/main/kotlin/roidle/app/Registro.kt").takeIf { it.exists() }?.readText() ?: return
        Hallazgos.LE_SIRVE.forEach { m -> assertTrue("La venta ya no dice «$m»", "\"$m\"" in fuente) }
    }
}
