package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.346 (Angel, con la captura: «El servidor no dejó ponerse el objeto 2390»; «no dice nombre, salen como números»): cuando el
 * servidor contesta que no a ponerse algo, el aviso dice el nombre de la pieza y, si se sabe, por qué; y si sigue diciendo que no, la
 * app espera cada vez más (1 h, 2 h, 4 h… hasta un día) en lugar de pedirlo cada hora para siempre.
 */
class RechazoAlPonerseV346Test {
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    private val d = DatosDelJuego.delRecurso()
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L

    private companion object {
        const val MALLA = 2390
        const val UNIFORME_IV = 15031
        const val HUNTER = 11
        const val SNIPER = 4012
    }

    /** La ficha del refinado deja anotada la probabilidad que dio el servidor: que no quede para las otras pruebas. */
    @After fun limpiar() = RefinoServidor.olvidarTasas()

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun avisos() = eventos.filterIsInstance<Evento.Linea>().map { it.texto }.filter { "no dejó ponerse" in it }
    /** ZC_ACK_WEAR_EQUIP_V5: el índice, la ranura, el aspecto y el resultado (0 puesto, 1 no se puede, 2 le falta nivel). */
    private fun respuesta(indice: Int, ranura: Long, resultado: Int) = ServidorFalso.fijo(0x0999, Escritor(9).u16(indice).u32(ranura).u16(0).u8(resultado).bytes())
    /** La respuesta de antes (ZC_REQ_WEAR_EQUIP_ACK2), con la ranura en dos bytes. */
    private fun respuestaVieja(indice: Int, ranura: Int, resultado: Int) = ServidorFalso.fijo(Id.ZC_REQ_WEAR_EQUIP_ACK2, Escritor(7).u16(indice).u16(ranura).u16(0).u8(resultado).bytes())

    /** GrinSluner, de nivel 91, con el Uniforme del Edén IV puesto y la Malla Mejorada [1] en la mochila. */
    private fun entrar(clase: Int, conDatos: Boolean = true) {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "GrinSluner", 91, clase, "mag_dun01")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "mag_dun01", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        if (conDatos) sesion.datosDelJuego = d
        llega(ServidorFalso.entradaAceptada3())
        llega(EquipoTest.equip2(Triple(1, UNIFORME_IV, 16L to 0), Triple(2, MALLA, 0L to 0)))
        pasar(2_000)
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    @Test fun `el aviso dice Malla Mejorada y no el objeto 2390, y por que no puede`() {
        entrar(HUNTER)
        llega(respuesta(2, 16, 1))
        assertEquals(listOf("El servidor no dejó ponerse Malla Mejorada (es solo para clases trascendidas)."), avisos())
        // No quedó puesta: sigue con el uniforme.
        assertEquals(listOf(UNIFORME_IV), sesion.mochila.todo().filter { it.equipado }.map { it.itemId })
    }

    /** El servidor dice que no [veces] veces seguidas a la malla. */
    private fun rechaza(veces: Int) = repeat(veces) { llega(respuesta(2, 16, 1)) }

    @Test fun `un no puede ser pasajero, las dos primeras negativas no frenan el reintento de siempre`() {
        entrar(SNIPER)
        assertFalse(sesion.rechazadoAlPonerse(MALLA, reloj))
        rechaza(1)
        // Para el Francotirador los datos dicen que sí puede: el aviso va sin motivo, con su nombre.
        assertEquals(listOf("El servidor no dejó ponerse Malla Mejorada."), avisos())
        assertFalse(sesion.rechazadoAlPonerse(MALLA, reloj), "la caza reintenta a los 2 minutos, como antes")
        rechaza(1)
        assertFalse(sesion.rechazadoAlPonerse(MALLA, reloj))
    }

    @Test fun `si el servidor sigue diciendo que no, se espera cada vez mas, hasta un dia`() {
        entrar(SNIPER)
        val hora = 3_600_000L
        rechaza(3)
        assertTrue(sesion.rechazadoAlPonerse(MALLA, reloj))
        assertFalse(sesion.rechazadoAlPonerse(UNIFORME_IV, reloj), "solo esa pieza")
        assertTrue(sesion.rechazadoAlPonerse(MALLA, reloj + hora - 60_000))
        assertFalse(sesion.rechazadoAlPonerse(MALLA, reloj + hora + 60_000), "a la hora se prueba otra vez, como antes")
        // Cada negativa más, el doble: 2 h, 4 h, 8 h, 16 h… y como mucho un día.
        for ((veces, horas) in listOf(4 to 2, 5 to 4, 6 to 8, 7 to 16, 8 to 24, 9 to 24, 40 to 24)) {
            assertEquals(horas * hora, Sesion.esperaTrasRechazos(veces), "tras $veces negativas")
        }
        assertEquals(0L, Sesion.esperaTrasRechazos(2)); assertEquals(hora, Sesion.esperaTrasRechazos(3))
        rechaza(1)
        assertTrue(sesion.rechazadoAlPonerse(MALLA, reloj + 2 * hora - 60_000))
        assertFalse(sesion.rechazadoAlPonerse(MALLA, reloj + 2 * hora + 60_000))
        rechaza(4)
        assertTrue(sesion.rechazadoAlPonerse(MALLA, reloj + Sesion.RECHAZO_AL_PONERSE_MS - 60_000))
        assertFalse(sesion.rechazadoAlPonerse(MALLA, reloj + Sesion.RECHAZO_AL_PONERSE_MS + 60_000), "al día siguiente se prueba otra vez")
    }

    @Test fun `si despues el servidor la pone, se olvida el rechazo`() {
        entrar(SNIPER)
        rechaza(3)
        assertTrue(sesion.rechazadoAlPonerse(MALLA, reloj))
        llega(respuesta(2, 16, 0))
        assertFalse(sesion.rechazadoAlPonerse(MALLA, reloj))
        // Y quedó puesta en lugar del uniforme.
        assertEquals(listOf(MALLA), sesion.mochila.todo().filter { it.equipado }.map { it.itemId })
        assertEquals(3, avisos().size)
        // Las negativas se cuentan de nuevo desde cero.
        rechaza(2)
        assertFalse(sesion.rechazadoAlPonerse(MALLA, reloj))
    }

    @Test fun `al cambiar de clase se olvida lo rechazado`() {
        entrar(HUNTER)
        rechaza(3)
        assertTrue(sesion.rechazadoAlPonerse(MALLA, reloj))
        // Renace y llega a Francotirador: el servidor avisa el cambio de clase.
        llega(ServidorFalso.fijo(Id.ZC_SPRITE_CHANGE2, Escritor(13).u32(gid).u8(0).u32(SNIPER.toLong()).u32(0).bytes()))
        assertFalse(sesion.rechazadoAlPonerse(MALLA, reloj))
    }

    @Test fun `si el servidor dice que es por el nivel, se dice`() {
        entrar(SNIPER)
        llega(respuesta(2, 16, 2))
        assertEquals(listOf("El servidor no dejó ponerse Malla Mejorada (le falta nivel)."), avisos())
    }

    @Test fun `con la respuesta de antes y sin los datos del juego, tambien avisa y recuerda`() {
        entrar(HUNTER, conDatos = false)
        llega(respuestaVieja(2, 16, 1))
        // Sin los datos no hay nombre que decir: el número, como antes.
        assertEquals(listOf("El servidor no dejó ponerse el objeto 2390."), avisos())
        llega(respuestaVieja(2, 16, 1), respuestaVieja(2, 16, 1))
        assertTrue(sesion.rechazadoAlPonerse(MALLA, reloj), "a la tercera negativa seguida")
        // Algo que no está en la mochila: avisa sin romperse.
        llega(respuesta(77, 16, 1))
        assertEquals("El servidor no dejó ponerse ese objeto.", avisos().last())
        // Y puesta con la respuesta de antes, queda puesta.
        llega(respuestaVieja(2, 16, 0))
        assertFalse(sesion.rechazadoAlPonerse(MALLA, reloj))
        assertEquals(listOf(MALLA), sesion.mochila.todo().filter { it.equipado }.map { it.itemId })
    }

    /** Lo otro que salía con números (v1.346): lo que contesta el servidor al abrir el refinado, con la pieza y el material por su número. */
    @Test fun `los avisos del refinado dicen la pieza y el material por su nombre`() {
        entrar(HUNTER)
        // La lista de materiales de la pieza del índice 2 (la malla): Elunium, 2.000 z.
        llega(ServidorFalso.variable(RefinoServidor.LISTA, Escritor(12).u16(2).u8(0).u32(985L).u8(100).u32(2000L).bytes()))
        llega(ServidorFalso.json(RefinoServidor.FICHA, """{"v":1,"indice":2,"itemId":$MALLA,"refino":4,"motivo":"pode","zeny":10000,"degrau":{"materialId":985,"materialPrecisa":1,"materialTem":3,"preco":2000,"taxa":10000,"niveisPerdidosNaFalha":0,"chanceDeRegredir":0}}"""))
        val refino = eventos.filterIsInstance<Evento.Linea>().map { it.texto }.filter { it.startsWith("Refino") && "servidor" in it }
        assertEquals(listOf("Refino: materiales del servidor para Malla Mejorada: Elunium: 2000 z",
            "Refino servidor: Malla Mejorada índice 2 +4 · material Elunium 3/1 · 2000 z · tasa 100.0% · pode"), refino)
        // Sin los datos del juego (o con un objeto que no traen), el número, como antes.
        val ficha = RefinoServidor.Ficha(2, MALLA, 4, "pode", 985, 1, 3, 2000, 10000, 0, 0, 10000, false)
        assertEquals("Refino servidor: #2390 índice 2 +4 · material #985 3/1 · 2000 z · tasa 100.0% · pode", ficha.texto())
        assertEquals("Refino: materiales del servidor para índice 7: #985: 2000 z", RefinoServidor.Lista(7, listOf(RefinoServidor.Material(985L, 100, 2000L))).texto(null, null))
        assertEquals("Refino: materiales del servidor para Malla Mejorada: #99999999: 5 z",
            RefinoServidor.Lista(2, listOf(RefinoServidor.Material(99_999_999L, 100, 5L))).texto(MALLA, d))
    }
}
