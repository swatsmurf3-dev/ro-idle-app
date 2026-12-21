package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.316, en la sesión: tras el aviso de reinicio del servidor (4008) se vuelve a entrar con su plan y no con la espera de siempre (hasta
 * 2 min); la ficha del personaje (4095/4079) se pide con la red estable y cada 30 min, y su velocidad de ataque llega como parámetro; y la
 * caza medida del catálogo de mapas queda guardada con el nombre del personaje.
 */
class ReinicioYFichaV316Test {
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L

    @After fun limpiar() { CazaMedida.olvidarTodo(); FichaDelJuego.olvidarTodo() }

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto }
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); pasar(10_000) } }
    private fun pedidosDeFicha() = red.enviados.count { Lector(it.second).u16() == FichaDelJuego.CZ }

    private fun entrar() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Angelito", 12, 0, "prontera")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "prontera", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    @Test fun `tras el aviso de reinicio vuelve a entrar con el plan del servidor`() {
        entrar()
        llega(ServidorFalso.json(AvisoDeReinicio.ZC, """{"v":1,"voltarEmMs":2000,"tentarACadaMs":3000,"planoAteMs":60000,"validoPorMs":120000}"""))
        assertTrue("El juego avisa que se va a reiniciar: al caerse la conexión vuelvo a probar a los 2 s y después cada 3 s, como el cliente del juego." in lineas(), lineas())
        pasar(5_000)
        sesion.alCerrar(red.ultima, 1006, "")
        assertEquals(Paso.ESPERANDO, sesion.paso)
        assertTrue("Reintento en 2 s (intento 1, el plan del reinicio del juego)." in lineas(), lineas())
        pasar(2_000)
        assertEquals(Paso.CUENTA, sesion.paso)
        // El servidor todavía no volvió: cada 3 s (más hasta 1 s al azar), no a los 15 s de la espera de siempre.
        sesion.alCerrar(red.ultima, 1006, "")
        assertEquals(Paso.ESPERANDO, sesion.paso)
        pasar(4_000)
        assertEquals(Paso.CUENTA, sesion.paso)
    }

    @Test fun `un aviso vencido no cambia la espera de siempre`() {
        entrar()
        llega(ServidorFalso.json(AvisoDeReinicio.ZC, """{"v":1,"voltarEmMs":2000,"tentarACadaMs":3000,"planoAteMs":60000,"validoPorMs":5000}"""))
        vivo(10_000)
        sesion.alCerrar(red.ultima, 1006, "")
        assertTrue("Reintento en ${Textos.duracion(Sesion.ESPERAS[0] / 1000)} (intento 1)." in lineas(), lineas())
        pasar(Sesion.ESPERAS[0] - 1_000)
        assertEquals(Paso.ESPERANDO, sesion.paso)
    }

    @Test fun `la ficha se pide con la red estable y cada media hora y su velocidad llega como parametro`() {
        entrar()
        vivo(60_000)
        assertEquals(0, pedidosDeFicha())
        vivo(30_000)
        assertEquals(1, pedidosDeFicha())
        vivo(20 * 60_000L)
        assertEquals(1, pedidosDeFicha())
        vivo(10 * 60_000L)
        assertEquals(2, pedidosDeFicha())
        val atributo = """{"base":1,"total":10}"""
        llega(ServidorFalso.json(FichaDelJuego.ZC, """{"v":2,"atributos":{"forca":$atributo,"agilidade":$atributo,"vitalidade":$atributo,
            "inteligencia":$atributo,"destreza":$atributo,"sorte":$atributo},"derivados":{"hit":30,"flee":25,"crit":1,"aspd":150},
            "gerais":[{"chave":"ataquesPorSegundo","valor":1.0}]}"""))
        assertEquals(150, assertNotNull(FichaDelJuego.de("Angelito")).aspd)
        assertEquals(500L, eventos.filterIsInstance<Evento.Parametro>().last { it.nombre == FichaDelJuego.PARAMETRO_ASPD }.valor)
    }

    @Test fun `la caza medida del catalogo queda con el nombre del personaje`() {
        entrar()
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_CATALOGO, """{"fixo":"a","parte":1,"partes":1,"mapas":[{"mapa":"prt_fild08","rotulo":"Campo 08"}],
            "cacaMedida":{"v":3,"medida":{"prt_fild08":[75,1,150000,60000,9000,20,0,0,120]},"risco":{"g":[9],"l":"s","n":1}}}"""))
        val m = assertNotNull(CazaMedida.de("Angelito"))
        assertEquals(150_000.0, assertNotNull(m.paraElegir("prt_fild08")).expBaseHora)
        assertEquals(CazaMedida.Tipo.SEGURO, m.sello("prt_fild08")?.tipo)
    }
}
