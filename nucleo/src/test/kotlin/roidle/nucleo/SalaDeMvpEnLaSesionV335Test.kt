package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.335: la visita a la Sala de MVP con una Moneda de MVP, por la sesión (lo que le llega del servidor y lo que le manda): el viaje a
 * Prontera, el uso de la moneda, el menú, la arena, la vuelta a cazar; y lo que no hace nunca: pagar por revivir, salir de la arena
 * porque el autopiloto pide otro mapa, contestar una pregunta que no es de la visita.
 */
class SalaDeMvpEnLaSesionV335Test {
    private val d = DatosDelJuego.delRecurso()
    private val tabla = TablaDeTamanos.delRecurso()
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, tabla) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L
    private val npc = 110_000_555L
    private val eddga = d.monstruos.values.first { it.jefe && it.nombrePt == "Eddga" }

    @After fun limpiar() { CoordinadorDeGrupo.anotarEnPraca("Angelito", false) }

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto }
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); pasar(10_000) } }
    private fun enviados(id: Int) = red.enviados.map { it.second }.filter { Lector(it).u16() == id }
    private fun menusElegidos(): List<Int> = enviados(184).map { Lector(it, 6).u8() }
    private fun viajes(): List<String> = enviados(Id.CZ_RAGIDLE_VIAJAR).map { Lector(it, 2).cadena(16) }
    private fun conTexto(id: Int, gid: Long, texto: String): ByteArray {
        val b = texto.toByteArray(Charsets.UTF_8) + 0
        return ServidorFalso.variable(id, Escritor(4 + b.size).u32(gid).crudo(b).bytes())
    }
    private fun dialogo(texto: String) = conTexto(TiendaPaquetes.ZC_SAY_DIALOG, npc, texto)
    private fun menu(opciones: String) = conTexto(TiendaPaquetes.ZC_MENU_LIST, npc, opciones)
    private fun recogido(indice: Int, id: Int, n: Int): ByteArray {
        val e = Escritor(70).u16(Id.ZC_ITEM_PICKUP_ACK8).u16(indice).u16(n).u32(id.toLong()).u8(1).u8(0)
            .u32(0).u32(0).u32(0).u32(0).u32(0).u8(3).u8(0).u32(0).u16(0)
        repeat(5) { e.u16(0).u16(0).u8(0) }
        return e.u8(0).u16(0).u8(0).u8(0).bytes()
    }

    private fun login() {
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Angelito", 12, 4001, "prontera")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "prontera", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    private fun cazandoConMoneda(monedas: Int = 1) {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        login()
        sesion.viajarYCazar("prt_fild01@c2")
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        vivo(70_000)
        if (monedas > 0) llega(recogido(7, Praca.MONEDA_DE_MVP, monedas))
    }

    /** Lo que «calcula» la app: con Eddga puede; con los demás, no. */
    private val juzgar: (MonstruoInfo) -> SalaDeMvp.Juicio = { m ->
        SalaDeMvp.Juicio(m, 70, 500.0, null, 9_000.0, null, if (m.id == eddga.id) 1.0 else 5.0, if (m.id == eddga.id) null else "el juego lo indica desde el nivel 70 y tiene 60")
    }
    private val adentro = JSONObject().put("cacar", true).put("especiesVetadas", JSONArray())
    private val alVolver = JSONObject().put("cacar", true).put("especiesVetadas", JSONArray().put(1002))

    private fun hastaLaArena() {
        assertTrue(sesion.irALaSalaDeMvp(d, juzgar, adentro, alVolver))
        assertTrue(sesion.enMandado)
        assertEquals("yendo a la Sala de MVP", sesion.ocupacion())
        pasar(9_000)
        assertEquals("prontera", viajes().last())
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        pasar(4_000)
        // Usa la moneda de su mochila (el índice 7 y la cuenta, como el cliente del juego).
        val uso = enviados(0x0439).single()
        assertEquals(7, Lector(uso, 2).u16())
        llega(dialogo("MVPs desta semana"), menu("Osíris:Eddga:Ver quem ainda vai sair:Cancelar"))
        assertEquals(listOf(2), menusElegidos())
        llega(ServidorFalso.cambioDeMapa("sala_mvp.gat", 50, 50))
        assertEquals("en la Sala de MVP", sesion.ocupacion())
        assertTrue(sesion.monedaActiva?.adentro == true)
        // Para el grupo es una visita a solas, como la plaza: los demás siguen cazando en el mapa al que vuelve, con la config de afuera.
        assertEquals("prt_fild01", sesion.regresoDeLaVisita?.substringBefore('@'))
        assertEquals(alVolver, sesion.configAlVolverDeLaVisita)
    }

    @Test fun `con una moneda va a Prontera, la usa, elige en el menu, vence y vuelve a su mapa`() {
        cazandoConMoneda()
        assertNull(sesion.regresoDeLaVisita)
        hastaLaArena()
        // Adentro nadie la saca: ni el autopiloto pidiendo otro mapa.
        val antes = viajes().size
        sesion.viajarYCazar("pay_fild04")
        pasar(20_000)
        assertEquals(antes, viajes().size)
        // Un monstruo común que cae ahí (los que el MVP invoca) no es la victoria.
        llega(ServidorFalso.abate(900_002L, 1002L))
        assertTrue("¡derroté a" !in lineas(), lineas())
        // Cae el MVP (el aviso de derrota del juego) y el servidor la devuelve a Prontera: vuelve a su mapa de caza.
        llega(ServidorFalso.abate(900_001L, eddga.id.toLong()))
        assertTrue("Sala de MVP: ¡derroté a Eddga" in lineas(), lineas())
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        val v = sesion.monedaActiva!!
        assertTrue(v.terminado)
        assertEquals(MandadoDeMoneda.Resultado.VENCIO, v.resultado)
        assertEquals("prt_fild01", viajes().last().substringBefore('@'))
        assertNull(sesion.regresoDeLaVisita)
        assertNull(sesion.configAlVolverDeLaVisita)
        assertTrue("Sala de MVP: elijo a Eddga" in lineas(), lineas())
        assertTrue("Sala de MVP: vencí a Eddga" in lineas(), lineas())
        assertFalse(sesion.enMandado && sesion.monedaActiva?.terminado == false)
        // Nunca contestó una confirmación (no pagó nada).
        assertTrue(enviados(Id.CZ_RAGIDLE_CONFIRMAR).isEmpty())
    }

    @Test fun `si muere adentro pide volver al punto de guardado y no paga por revivir`() {
        cazandoConMoneda()
        hastaLaArena()
        llega(ServidorFalso.parametro(6, 5000), ServidorFalso.parametro(5, 5000))
        vivo(30_000)
        llega(ServidorFalso.parametro(5, 0))
        assertTrue("Revivir adentro cuesta 1.000.000 de zeny: no lo pago" in lineas(), lineas())
        // El juego ofrece revivir pagando: no se contesta.
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_CONFIRMAR, """{"id":31,"texto":"Reviver por 1.000.000 zeny (resta 2 de 2)?"}"""))
        pasar(10_000)
        assertTrue(enviados(Id.CZ_RAGIDLE_CONFIRMAR).isEmpty())
        // Pide salir con el botón del juego para la Sala («Sair da sala», CZ_RAGIDLE_RENASCER, 2 bytes), no revivir.
        assertEquals(1, enviados(Id.CZ_RAGIDLE_RENASCER).size)
        assertEquals(2, enviados(Id.CZ_RAGIDLE_RENASCER).single().size)
        assertTrue(enviados(0x00b2).isEmpty())
        assertTrue("Sala de MVP: sigo caído; pido salir de la sala (no pago por revivir)." in lineas(), lineas())
        // Si a los 30 s sigue adentro, el pedido de siempre (volver al punto de guardado).
        vivo(40_000)
        assertEquals(1, enviados(0x00b2).size)
        assertEquals(1, enviados(Id.CZ_RAGIDLE_RENASCER).size)
        assertTrue(enviados(Id.CZ_RAGIDLE_CONFIRMAR).isEmpty())
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179), ServidorFalso.parametro(5, 2500))
        val v = sesion.monedaActiva!!
        assertEquals(MandadoDeMoneda.Resultado.MUERTE, v.resultado)
        assertEquals("prt_fild01", viajes().last().substringBefore('@'))
    }

    @Test fun `la confirmacion de la invocacion se contesta que si y cualquier otra pregunta no`() {
        cazandoConMoneda()
        assertTrue(sesion.irALaSalaDeMvp(d, juzgar, adentro, alVolver))
        pasar(9_000)
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        pasar(4_000)
        // Antes de elegir, una pregunta del juego no es de la visita.
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_CONFIRMAR, """{"id":40,"texto":"Invocar Eddga na Sala de MVP?"}"""))
        assertTrue(enviados(Id.CZ_RAGIDLE_CONFIRMAR).isEmpty())
        llega(menu("Eddga:Cancelar"))
        assertEquals(listOf(1), menusElegidos())
        // Una compra, nunca.
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_CONFIRMAR, """{"id":41,"texto":"Comprar 1 Moeda de MVP por 50 Cash?"}"""))
        assertTrue(enviados(Id.CZ_RAGIDLE_CONFIRMAR).isEmpty())
        // La de la invocación ya elegida: sí.
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_CONFIRMAR, """{"id":42,"texto":"Invocar Eddga? A Moeda de MVP será gasta."}"""))
        val c = enviados(Id.CZ_RAGIDLE_CONFIRMAR).single()
        assertEquals(42L, Lector(c, 2).u32()); assertEquals(1, Lector(c, 6).u8())
    }

    @Test fun `sin moneda, o sin un MVP que sirva, no gasta nada`() {
        // Sin moneda no sale.
        cazandoConMoneda(monedas = 0)
        assertFalse(sesion.irALaSalaDeMvp(d, juzgar, adentro, alVolver))
        assertNull(sesion.monedaActiva)
        // Con moneda y un menú sin Eddga: cancela (la opción «Cancelar») y vuelve a cazar.
        llega(recogido(7, Praca.MONEDA_DE_MVP, 2))
        assertTrue(sesion.irALaSalaDeMvp(d, juzgar, adentro, alVolver))
        pasar(9_000)
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        pasar(4_000)
        llega(menu("Osíris:Bafomé:Ver quem ainda vai sair:Cancelar"))
        assertEquals(listOf(4), menusElegidos())
        assertEquals(MandadoDeMoneda.Resultado.SIN_JEFE, sesion.monedaActiva?.resultado)
        assertEquals("prt_fild01", viajes().last().substringBefore('@'))
        assertTrue("la moneda queda en la mochila" in lineas(), lineas())
    }
}
