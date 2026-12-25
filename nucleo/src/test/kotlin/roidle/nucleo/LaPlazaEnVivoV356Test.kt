package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.356: «Ver en vivo» (v1.348) no vuelve a entrar al mapa con el personaje en la fila de la Plaza de EXP o con su turno. La reentrada
 * pasa por lo que hace la sesión al cortarse una conexión, que borra la fila y el turno, y su guarda solo miraba la visita a la plaza, que
 * en la fila ya cuenta como terminada. Con el turno, la app ya no iba a la plaza (se le pasaban los 60 s); con la fila, dejaba de
 * esperar su entrada y la daba por libre (para la Torre, para el grupo, para otra visita).
 */
class LaPlazaEnVivoV356Test {
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L

    @After fun limpiar() { CoordinadorDeGrupo.entrada = null }

    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto }

    private fun entrarHastaElMapa() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Angelito", 60, 7, "pay_fild07")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "pay_fild07", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    @Test fun `con su turno en la plaza no vuelve a entrar y el turno sigue`() {
        entrarHastaElMapa()
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_FILA_DA_PRACA, """{"v":1,"praca":"exp","vez":true,"prazoMs":60000,"faixa":1}"""))
        assertNotNull(sesion.turnoDePraca)
        val cerradas = red.cerradas.size
        assertEquals("tiene su turno en la Plaza de EXP", sesion.reentrar())
        assertEquals(Paso.CAZANDO, sesion.paso)
        assertEquals(cerradas, red.cerradas.size, "no suelta el mapa")
        assertEquals(1 to (reloj + 60_000), sesion.turnoDePraca)
        assertTrue("Ver en vivo: vuelvo a entrar" !in lineas(), lineas())
    }

    @Test fun `en la fila de la plaza no vuelve a entrar y sigue en la fila`() {
        entrarHastaElMapa()
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_FILA_DA_PRACA, """{"v":1,"praca":"exp","posicao":3,"faixa":1}"""))
        assertEquals(1 to 3, sesion.filaDePraca)
        val cerradas = red.cerradas.size
        assertEquals("está en la fila de la Plaza de EXP", sesion.reentrar())
        assertEquals(Paso.CAZANDO, sesion.paso)
        assertEquals(cerradas, red.cerradas.size, "no suelta el mapa")
        assertEquals(1 to 3, sesion.filaDePraca)
        // Fuera de la fila, ya puede.
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_FILA_DA_PRACA, """{"v":1,"fora":true}"""))
        assertNull(sesion.filaDePraca)
        assertNull(sesion.reentrar())
    }
}
