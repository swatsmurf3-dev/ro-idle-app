package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** El 25-nov el juego empezó a mandar 0x101b (RAGIDLE_ALBUM) al entrar al mapa y la app reconectaba en ciclo. */
class PaquetesNuevosTest {
    private fun enElMapa(red: RedFalsa, ev: ArrayList<Evento>): Pair<Sesion, (ByteArray) -> Unit> {
        val s = Sesion(red, TablaDeTamanos.delRecurso()) { ev += it }
        val llega = { b: ByteArray -> s.alRecibir(red.ultima, b) }
        s.iniciar(Cuenta("a", "b", ""), ConfigServidor(), 1_000_000); s.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(2000001, 99, 1, "127.0.0.1", 6121)); s.alAbrir(red.ultima)
        llega(Escritor(4).u32(2000001).bytes() + ServidorFalso.cabeceraDePersonajes() + ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001, 0, "Redingo", 65, 14, "gef_fild01")) + ServidorFalso.estadoDelPin(0, 2000001))
        llega(ServidorFalso.mapaAsignado(150001, "gef_fild01.gat", "127.0.0.1", 5142)); s.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        return s to llega
    }

    @Test fun conElAlbumYLaFamiliaSeSigueConectado() {
        val red = RedFalsa(); val ev = ArrayList<Evento>()
        val (s, llega) = enElMapa(red, ev)
        val album = ServidorFalso.variable(4123, ("""{"v":1,"album":[""" + (1..300).joinToString(",") { """{"id":$it}""" } + "]}").toByteArray())
        val familia = ServidorFalso.variable(4121, """{"v":1}""".toByteArray())
        // Llega partido en varios mensajes, como en el registro (bloques de 1 368 bytes), con un ping detrás.
        val todo = familia + album + ServidorFalso.pingLive()
        var pos = 0
        while (pos < todo.size) { val fin = minOf(todo.size, pos + 1368); llega(todo.copyOfRange(pos, fin)); pos = fin }
        assertEquals(Paso.CAZANDO, s.paso)
        assertTrue(ev.filterIsInstance<Evento.Linea>().none { "reconecto" in it.texto || "Reintento" in it.texto })
    }

    @Test fun unDesconocidoSueltoNoTumbaLaConexionPeroMuchosSi() {
        val red = RedFalsa(); val ev = ArrayList<Evento>()
        val (s, llega) = enElMapa(red, ev)
        llega(byteArrayOf(0x7a, 0x7a, 1, 2, 3))
        assertEquals(Paso.CAZANDO, s.paso)
        assertTrue(ev.filterIsInstance<Evento.Linea>().any { "descarto el resto del bloque y sigo" in it.texto })
        // Lo que sigue se lee bien.
        llega(ServidorFalso.pingLive())
        assertEquals(Paso.CAZANDO, s.paso)
        // Diez en un minuto: el flujo está perdido de verdad; se reconecta una vez.
        repeat(9) { llega(byteArrayOf(0x7a, 0x7a, 9)) }
        assertTrue(s.paso != Paso.CAZANDO)
        assertTrue(ev.filterIsInstance<Evento.Linea>().any { "10 paquetes desconocidos en 1 min" in it.texto })
    }
}
