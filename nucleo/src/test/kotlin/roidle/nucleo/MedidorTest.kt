package roidle.nucleo

import org.json.JSONObject
import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** El medidor del grupo del juego (v1.208): el retrato binario, la sesión de caza y lo que la sesión pide y guarda. */
class MedidorTest {
    private fun linea(id: Long, desde: Long, vararg v: Long) = Medidor.Linea(id, desde, v[0], v[1], v[2], v[3], v[4], v[5])

    @Test fun elRetratoBinarioComoElCliente() {
        // Versión 1, entero, sin terminar; sesión 7, 95.000 ms, 2 líneas. 150001 y 300 necesitan varios bytes (7 bits por byte).
        val b = byteArrayOf(1, 0, 0, 7) + byteArrayOf(0x98.toByte(), 0xE6.toByte(), 0x05) + byteArrayOf(2) +
            byteArrayOf(0xF1.toByte(), 0x93.toByte(), 0x09) + byteArrayOf(0) + byteArrayOf(0xAC.toByte(), 0x02, 0, 5, 0, 3, 0) +
            byteArrayOf(9) + byteArrayOf(0xE8.toByte(), 0x07) + byteArrayOf(10, 0, 0, 0x90.toByte(), 0x03, 0, 0)
        val r = assertNotNull(Medidor.leer(b))
        assertTrue(r.entero); assertEquals(7, r.sesion); assertEquals(95_000, r.duracionMs); assertFalse(r.terminada)
        assertEquals(linea(150001, 0, 300, 0, 5, 0, 3, 0), r.lineas[0])
        assertEquals(linea(9, 1000, 10, 0, 0, 400, 0, 0), r.lineas[1])
        // El que arma la app (para las pruebas) da lo mismo.
        assertEquals(r, Medidor.leer(Medidor.armar(r).copyOfRange(4, Medidor.armar(r).size)))
        // Lo que no se entiende: otra versión, otro tipo, cortado.
        assertNull(Medidor.leer(byteArrayOf(2, 0, 0, 7, 0, 0)))
        assertNull(Medidor.leer(byteArrayOf(1, 5, 0, 7, 0, 0)))
        assertNull(Medidor.leer(b.copyOfRange(0, b.size - 2)))
    }

    @Test fun elPedidoComoLaVentanaDelJuego() {
        val b = Medidor.pedir("abrir")
        val r = Lector(b)
        assertEquals(4158, r.u16()); assertEquals(b.size, r.u16())
        val j = JSONObject(String(b, 4, b.size - 4, Charsets.UTF_8))
        assertEquals(1, j.getInt("v")); assertEquals("abrir", j.getString("acao"))
    }

    @Test fun laSesionDeCazaComoLaCuentaElCliente() {
        val e = EstadoDelMedidor()
        e.aplicar(Medidor.Retrato(true, 7, 60_000, false, listOf(linea(1, 0, 6000, 0, 300, 0, 4, 0), linea(2, 20_000, 0, 0, 0, 900, 0, 0))), 1_000_000)
        // El parcial cambia los valores y conserva desde cuándo cuenta cada uno.
        e.aplicar(Medidor.Retrato(false, 7, 120_000, false, listOf(linea(1, 0, 12_000, 3_000, 600, 0, 9, 1), linea(2, 0, 0, 0, 0, 1_500, 0, 0))), 1_060_000)
        assertEquals(20_000, e.linea(2)!!.desdeMs)
        assertEquals(12_000, e.linea(1)!!.dano)
        // Uno de otra sesión no toca nada.
        e.aplicar(Medidor.Retrato(false, 8, 5_000, false, listOf(linea(1, 0, 1, 1, 1, 1, 1, 1))), 1_061_000)
        assertEquals(12_000, e.linea(1)!!.dano)
        // La duración sigue corriendo hasta 5 min sin noticias; terminada, se queda.
        assertEquals(150_000, e.duracionAhora(1_090_000))
        assertEquals(120_000, e.duracionAhora(1_060_000 + Medidor.PARADA_MS + 1))
        assertTrue(e.parada(1_060_000 + Medidor.PARADA_MS + 1))
        // En palabras: el daño por segundo cuenta desde que empezó a contar.
        assertEquals("12.000 de daño (100/s, 25 % mágico) · recibió 600 · 9 derrotas (270/h) · 1 muerte · 2 min", e.texto(e.linea(1)!!, 1_060_000))
        assertEquals("0 de daño (0/s) · curó 1.500 · 1 min", e.texto(e.linea(2)!!, 1_060_000))
        // Una sesión nueva: la anterior queda guardada.
        e.aplicar(Medidor.Retrato(true, 9, 1_000, false, listOf(linea(1, 0, 50, 0, 0, 0, 0, 0))), 1_070_000)
        assertEquals(7, e.anterior?.sesion); assertEquals(12_000, e.anterior?.lineas?.get(1)?.dano)
        assertEquals(50, e.linea(1)!!.dano); assertNull(e.linea(2))
    }

    // ── La sesión ────────────────────────────────────────────────────────────────────────────────

    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L

    @After fun limpiar() { CoordinadorDeGrupo.entrada = null }

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); pasar(10_000) } }
    private fun pedidos(): List<String> = red.enviados.map { it.second }.filter { Lector(it).u16() == Medidor.CZ }
        .map { String(it, 4, it.size - 4, Charsets.UTF_8) }

    @Test fun laSesionLoPideConLaConexionEstableYReconoceSuLinea() {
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
        // Antes del minuto de red estable no lo pide; después, una sola vez.
        vivo(30_000)
        assertTrue(pedidos().isEmpty())
        vivo(40_000)
        assertEquals(listOf("""{"v":1,"acao":"abrir"}"""), pedidos())
        // Llega el retrato: solo, su línea es la suya.
        llega(Medidor.armar(Medidor.Retrato(true, 3, 30_000, false, listOf(linea(gid, 0, 4500, 0, 120, 0, 3, 0)))))
        assertEquals(4500, sesion.miMedida()?.dano)
        // En grupo, por su personagemId (el del grupo manda).
        llega(ServidorFalso.json(GrupoPaquetes.ZC_RAGIDLE_GRUPO, """{"eu":{"souLider":true},"grupo":{"membros":[
            {"nome":"Angelito","personagemId":$gid,"souEu":true,"ehLider":true,"mapa":"prontera"},
            {"nome":"Stravline","personagemId":150002,"mapa":"prontera"}]}}"""))
        llega(Medidor.armar(Medidor.Retrato(true, 3, 40_000, false, listOf(linea(150002, 0, 9000, 0, 0, 0, 5, 0), linea(gid, 0, 5000, 0, 130, 0, 3, 0)))))
        assertEquals(5000, sesion.miMedida()?.dano)
        // Sin noticias en 10 min, lo vuelve a pedir.
        vivo(610_000)
        assertEquals(2, pedidos().size)
        // Al cambiar de mapa, enseguida (como la ventana del cliente al cargar el mapa).
        llega(ServidorFalso.cambioDeMapa("prt_fild08.gat"))
        assertEquals(3, pedidos().size)
        // En otro servidor de mapa, de nuevo con la conexión ya estable.
        llega(ServidorFalso.cambioDeServidor("pay_fild01.gat", "127.0.0.1", 5122))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        vivo(30_000)
        assertEquals(3, pedidos().size)
        vivo(40_000)
        assertEquals(4, pedidos().size)
    }
}
