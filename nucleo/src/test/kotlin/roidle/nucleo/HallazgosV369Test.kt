package roidle.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.369 (Angel: «saber perfectamente si cayó un equipo o objeto raro o útil al personaje, ya que en la ventana de actividad son muchas
 * notificaciones y todo se va quedando abajo y abajo»). Lo que cae y vale la pena mirar va aparte del registro: cada pieza de equipo, cada
 * carta y cada objeto raro o que le sirve a quien lo recogió ([Hallazgos]), con qué pasa con él.
 */
class HallazgosV369Test {
    private val d = DatosDelJuego.delRecurso()
    private val jellopy = d.objeto(909)!!
    private val carta = d.objeto(4001)!!
    private val broquel = d.objeto(2103)!!
    private val flecha = d.objeto(1750)!!
    private val ahora = 1_800_000_000_000L
    private fun de(o: DatosDelJuego.Objeto, motivo: String?, chance: Double? = d.mejorProbabilidad(o.id), buscado: Boolean = false,
                   runas: List<Runa> = emptyList(), quien: String = "Arkan", cuando: Long = ahora, cantidad: Int = 1) =
        Hallazgos.de(o, cantidad, runas, chance, motivo, buscado, quien, "pay_fild01", cuando)

    @Test fun `una pieza de equipo y una carta siempre son un hallazgo, vayan a donde vayan`() {
        val pieza = de(broquel, null)!!
        assertEquals(Hallazgos.Tipo.EQUIPO, pieza.tipo)
        assertEquals(Hallazgos.Destino.VENDE, pieza.destino)
        assertFalse("La que va a la tienda no es de las que hay que mirar sí o sí", pieza.destacado)
        val c = de(carta, "falta en su álbum")!!
        assertEquals(Hallazgos.Tipo.CARTA, c.tipo)
        assertEquals(Hallazgos.Destino.LE_SIRVE, c.destino)
        assertTrue(c.destacado)
        // La que ya tiene su álbum y se guarda por las Reglas de venta: la guarda, pero no es para él.
        assertEquals(Hallazgos.Destino.GUARDA, de(carta, "Reglas de venta: cartas")!!.destino)
    }

    @Test fun `lo de todos los dias no es un hallazgo y la municion tampoco`() {
        assertTrue("El Jellopy cae de casi todo", (d.mejorProbabilidad(909) ?: 0.0) >= Hallazgos.RARO)
        assertNull(de(jellopy, null))
        // Aunque lo guarde para una misión o para su bot: no es raro ni es para él.
        assertNull(de(jellopy, "la pide una misión"))
        assertFalse(Hallazgos.esEquipo(flecha))
        assertNull(de(flecha, "es su munición", chance = 0.5))
        assertFalse(Hallazgos.candidato(jellopy, d.mejorProbabilidad(909), buscado = false, deBuild = false))
        assertFalse(Hallazgos.candidato(null, 0.001, buscado = true, deBuild = true))
    }

    @Test fun `un objeto raro, el que buscabas y el que le sirve si lo son`() {
        val raro = de(jellopy, "para refinar", chance = 0.004)!!
        assertEquals(Hallazgos.Tipo.OBJETO, raro.tipo)
        assertTrue(raro.raro)
        assertEquals(Hallazgos.Destino.GUARDA, raro.destino)
        assertEquals("1 de cada 250", Hallazgos.unoDeCada(raro.chance))
        // Lo que elegiste cazar en Mapas, aunque caiga seguido.
        val buscado = de(jellopy, null, buscado = true)!!
        assertTrue(buscado.destacado)
        assertFalse(buscado.raro)
        // Lo que guarda porque es de su build.
        assertEquals(Hallazgos.Destino.LE_SIRVE, de(jellopy, "es de su build")!!.destino)
        assertTrue(Hallazgos.candidato(jellopy, 0.004, buscado = false, deBuild = false))
        assertTrue(Hallazgos.candidato(jellopy, 0.5, buscado = true, deBuild = false))
        assertTrue(Hallazgos.candidato(broquel, null, buscado = false, deBuild = false))
        assertNull("Sin dato de dónde cae, no se sabe si es raro", Hallazgos.unoDeCada(0.0))
    }

    @Test fun `una pieza con runa Legendaria se mira aunque no se la pueda poner`() {
        val h = de(broquel, "la tienda no la compra (runa Legendaria o 4 runas)", runas = listOf(Runa(13, 6, 3), Runa(1, 20, 0)))!!
        assertTrue(h.legendaria)
        assertEquals(Hallazgos.Destino.GUARDA, h.destino)
        assertTrue(h.destacado)
        assertFalse(de(broquel, null, runas = listOf(Runa(1, 20, 0)))!!.destacado)
    }

    @Test fun `lo mismo del mismo en media hora va en una sola fila y lo de otro no`() {
        val h = Hallazgos()
        h.anotar(de(carta, "falta en su álbum")!!)
        h.anotar(de(carta, "falta en su álbum", cuando = ahora + 10 * 60_000L, cantidad = 2)!!)
        h.anotar(de(carta, "falta en su álbum", quien = "Bruma", cuando = ahora + 11 * 60_000L)!!)
        h.anotar(de(carta, "falta en su álbum", cuando = ahora + 3 * 3_600_000L)!!)
        val l = h.recientes()
        assertEquals(listOf("Arkan" to 1, "Bruma" to 1, "Arkan" to 3), l.map { it.quien to it.cantidad })
        assertEquals("La fila junta lleva la hora de la última", ahora + 10 * 60_000L, l[2].cuando)
        // Dos piezas con runas no se juntan: cada una trae las suyas.
        val p = Hallazgos()
        repeat(2) { p.anotar(de(broquel, null, runas = listOf(Runa(1, 20, 0)), cuando = ahora + it)!!) }
        assertEquals(2, p.cuantos)
    }

    @Test fun `lo que no viste queda marcado hasta que abras la lista`() {
        val h = Hallazgos()
        h.anotar(de(carta, "falta en su álbum")!!)
        h.anotar(de(broquel, null, cuando = ahora + 1000)!!)
        assertEquals(2, h.nuevos())
        assertEquals(1, h.nuevosDestacados())
        val v = h.version
        h.marcarVistos(ahora + 2000)
        assertEquals(0, h.nuevos())
        assertTrue("Marcarlos vistos también se guarda", h.version > v)
        h.anotar(de(broquel, "es de su build", cuando = ahora + 5000)!!)
        assertEquals(1, h.nuevos())
        // No vuelve atrás.
        h.marcarVistos(ahora)
        assertEquals(1, h.nuevos())
    }

    @Test fun `al pasar el tope se van primero los que iban a la tienda`() {
        val h = Hallazgos(tope = 5)
        h.anotar(de(carta, "falta en su álbum", cuando = ahora)!!)
        repeat(8) { h.anotar(de(broquel, null, runas = listOf(Runa(1, 10 + it, 0)), cuando = ahora + 1000L * (it + 1))!!) }
        val l = h.recientes()
        assertEquals(5, l.size)
        assertEquals("La carta que le faltaba sigue, aunque sea la más vieja", Hallazgos.Tipo.CARTA, l.last().tipo)
        assertEquals(ahora + 8000L, l.first().cuando)
        // Si todos son de los que hay que mirar, se va el más viejo.
        val t = Hallazgos(tope = 2)
        repeat(3) { t.anotar(de(broquel, "es de su build", runas = listOf(Runa(1, 10 + it, 0)), cuando = ahora + it)!!) }
        assertEquals(listOf(ahora + 2, ahora + 1), t.recientes().map { it.cuando })
    }

    @Test fun `se guarda y se vuelve a cargar igual`() {
        val h = Hallazgos()
        h.anotar(de(carta, "falta en su álbum")!!)
        h.anotar(de(broquel, null, runas = listOf(Runa(13, 6, 3), Runa(1, 20, 0)), quien = "Bruma", cuando = ahora + 1000)!!)
        h.anotar(de(jellopy, null, buscado = true, cuando = ahora + 2000, cantidad = 4)!!)
        h.marcarVistos(ahora + 500)
        val otra = Hallazgos()
        otra.cargar(h.aTexto())
        assertEquals(h.recientes(), otra.recientes())
        assertEquals(ahora + 500, otra.visto)
        assertEquals(2, otra.nuevos())
        // Un texto roto o vacío no borra lo que hay.
        otra.cargar("no es json"); otra.cargar(null); otra.cargar("")
        assertEquals(3, otra.cuantos)
        assertNotNull(otra.recientes().firstOrNull { it.buscado })
    }

    @Test fun `el aviso del telefono, solo de los que hay que mirar y uno cada diez minutos`() {
        val a = Hallazgos.Avisos()
        assertNull("La pieza que va a la tienda no suena", a.de(de(broquel, null)!!, broquel.nombre, "Bosque de Payon", ahora))
        val (titulo, texto) = a.de(de(carta, "falta en su álbum", quien = "Bruma")!!, carta.nombre, "Bosque de Payon", ahora)!!
        assertEquals("Bruma recogió ${carta.nombre}", titulo)
        assertEquals("Falta en su álbum. En Bosque de Payon.", texto)
        // Otros dos enseguida: callados, y el siguiente los cuenta.
        assertNull(a.de(de(broquel, "es de su build")!!, broquel.nombre, "Bosque de Payon", ahora + 60_000L))
        assertNull(a.de(de(carta, "es para su arma")!!, carta.nombre, "Bosque de Payon", ahora + 120_000L))
        val legendaria = de(broquel, "la tienda no la compra (runa Legendaria o 4 runas)", runas = listOf(Runa(13, 6, 3)), cantidad = 1)!!
        val (t2, x2) = a.de(legendaria, broquel.nombre, "", ahora + 11 * 60_000L)!!
        assertEquals("Arkan recogió ${broquel.nombre}", t2)
        assertEquals("Lo guarda: la tienda no la compra (runa Legendaria o 4 runas) · runa Legendaria: ATQ +6 %. Y 2 más: están en Actividad › Hallazgos.", x2)
        assertEquals("Es lo que buscabas", Hallazgos.nota(de(jellopy, null, buscado = true)!!))
        assertEquals("Va a la tienda", Hallazgos.nota(de(broquel, null)!!))
    }

    @Test fun `anotar dice si es una fila nueva`() {
        val h = Hallazgos()
        assertTrue(h.anotar(de(carta, "falta en su álbum")!!))
        assertFalse("La segunda igual se junta con la primera", h.anotar(de(carta, "falta en su álbum", cuando = ahora + 1000)!!))
        assertTrue(h.anotar(de(carta, "falta en su álbum", quien = "Bruma", cuando = ahora + 2000)!!))
    }

    @Test fun `sin nombre de quien lo recogio no se anota`() {
        val h = Hallazgos()
        assertFalse(h.anotar(de(carta, "falta en su álbum", quien = "")!!))
        assertEquals(0, h.cuantos)
    }
}
