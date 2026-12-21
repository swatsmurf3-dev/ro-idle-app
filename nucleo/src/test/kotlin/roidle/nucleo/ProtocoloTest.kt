package roidle.nucleo

import org.junit.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ProtocoloTest {
    private val tabla = TablaDeTamanos.delRecurso()
    @Test fun desconocidoConContextoSinLeerPayloadComoPaquete() {
        val f = Fragmentador(tabla)
        val a = ServidorFalso.json(Id.ZC_RAGIDLE_BOT, "{}")
        val out = f.alimentar(a + byteArrayOf(0x61,0x6e,0x22,0x3a))
        val mal = assertIs<Fragmento.Desconocido>(out.last())
        assertEquals(Id.ZC_RAGIDLE_BOT, mal.anterior)
        assertEquals(a.size, mal.largoAnterior)
        assertEquals(a.size, mal.offset)
        assertEquals(4, mal.largo)
    }

    @Test
    fun `la tabla trae los tamaños del cliente`() {
        assertEquals(1730, tabla.cantidad) // v1.308: los 9 del Taller de Sombreros (TamanosDelClienteV308Test)
        assertEquals(-1, tabla.de(4121)) // ZC_RAGIDLE_FAMILIA (cliente del 25-nov)
        // Cliente del 9-dic (v1.207): sin estos en la tabla, el Fragmentador los saltaba como «extensión» y nunca llegaban.
        assertEquals(-1, tabla.de(4133)) // ZC_RAGIDLE_ARMAZEM_LOTE
        assertEquals(-1, tabla.de(4157)) // ZC_RAGIDLE_DESPENSA
        assertEquals(-1, tabla.de(4159)) // ZC_RAGIDLE_MEDIDOR
        assertEquals(-1, tabla.de(4123)) // ZC_RAGIDLE_ALBUM (cliente del 25-nov)
        assertEquals(-1, tabla.de(4124)) // ZC_RAGIDLE_FILA_DA_PRACA
        assertEquals(-1, tabla.de(4125)) // CZ_RAGIDLE_FILA_DA_PRACA
        assertEquals(55, tabla.de(Id.CA_LOGIN))
        assertEquals(17, tabla.de(Id.CH_ENTER))
        assertEquals(156, tabla.de(Id.HC_NOTIFY_ZONESVR2))
        assertEquals(-1, tabla.de(Id.AC_ACCEPT_LOGIN3))
        assertEquals(12, tabla.de(Id.HC_SECOND_PASSWD_LOGIN))
        assertEquals(14, tabla.de(Id.ZC_ACCEPT_ENTER3))
        assertEquals(10, tabla.de(Id.ZC_RAGIDLE_ABATE))
        assertEquals(14, tabla.de(Id.AC_RAGIDLE_FILA_DE_ENTRADA))
        assertEquals(-1, tabla.de(Id.ZC_RAGIDLE_BOT))
        assertEquals(18, tabla.de(4082)) // CZ_RAGIDLE_VIAJAR
    }

    @Test
    fun `cada paquete que se arma mide lo mismo que en el cliente`() {
        assertEquals(55, Armar.caLogin("u", "p", 55, 12).size)
        assertEquals(26, Armar.caConnectInfoChanged("u").size)
        assertEquals(17, Armar.chEnter(1, 2, 3, 12, 1).size)
        assertEquals(3, Armar.chSelectChar(0).size)
        assertEquals(2, Armar.chCharlistReq().size)
        assertEquals(6, Armar.czPing(1).size)
        assertEquals(23, Armar.czEnter2(1, 2, 3, 4, 1).size)
        assertEquals(2, Armar.czNotifyActorInit().size)
        assertEquals(6, Armar.czRequestTime2(1).size)
        assertEquals(2, Armar.czPingLive().size)
        assertEquals(2, Armar.czPedirCatalogo().size)
    }

    @Test
    fun `el login va como en el cliente`() {
        val b = Armar.caLogin("angel_M", "secreta", 55, 12)
        val r = Lector(b)
        assertEquals(0x0064, r.u16())
        assertEquals(55L, r.u32())
        assertEquals("angel_M", r.cadena(24))
        assertEquals("secreta", r.cadena(24))
        assertEquals(12, r.u8())
        assertEquals(0, r.restante)
    }

    @Test
    fun `la entrada al mapa lleva los 4 bytes extra antes del sexo`() {
        val r = Lector(Armar.czEnter2(aid = 2000001, gid = 150001, authCode = 777, horaCliente = 0x1_0000_0005, sexo = 1))
        assertEquals(0x0436, r.u16())
        assertEquals(2000001L, r.u32())
        assertEquals(150001L, r.u32())
        assertEquals(777L, r.u32())
        assertEquals(5L, r.u32()) // como setUint32: se queda con los 32 bits de abajo
        assertEquals(0L, r.u32())
        assertEquals(1, r.u8())
    }

    @Test
    fun `el pedido del bot es JSON con su largo`() {
        val b = Armar.czBotPedir(7)
        val r = Lector(b)
        assertEquals(Id.CZ_RAGIDLE_BOT_ACAO, r.u16())
        assertEquals(b.size, r.u16())
        assertEquals("""{"v":1,"requestId":7,"verbo":"pedir"}""", r.resto())
    }

    @Test
    fun `una cadena larga se corta al tamaño del campo`() {
        val b = Armar.caLogin("x".repeat(40), "", 55, 12)
        assertEquals(55, b.size)
        assertEquals("x".repeat(24), Lector(b, 6).cadena(24))
    }

    @Test
    fun `el fragmentador separa varios paquetes de un mensaje`() {
        val f = Fragmentador(tabla)
        val salida = f.alimentar(ServidorFalso.pingLive() + ServidorFalso.abate(5, 1002) + ServidorFalso.json(Id.ZC_RAGIDLE_BOT, "{}"))
        assertEquals(listOf(Id.ZC_PING_LIVE, Id.ZC_RAGIDLE_ABATE, Id.ZC_RAGIDLE_BOT), salida.map { (it as Fragmento.Paquete).id })
    }

    @Test
    fun `el fragmentador junta un paquete partido en dos mensajes`() {
        val f = Fragmentador(tabla)
        val p = ServidorFalso.json(Id.ZC_RAGIDLE_CATALOGO, """{"mapas":["prt_fild08"]}""")
        assertTrue(f.alimentar(p.copyOfRange(0, 3)).isEmpty()) // ni siquiera llegó el largo completo
        assertTrue(f.alimentar(p.copyOfRange(3, 10)).isEmpty())
        val salida = f.alimentar(p.copyOfRange(10, p.size) + ServidorFalso.pingLive())
        assertEquals(2, salida.size)
        val json = salida[0] as Fragmento.Paquete
        assertContentEquals(p, json.datos)
        assertEquals("""{"mapas":["prt_fild08"]}""", Leer.json(json))
    }

    @Test
    fun `el AID sin cabecera del servidor de personajes sale aparte`() {
        val f = Fragmentador(tabla)
        f.esperarCrudo(4)
        val aid = Escritor(4).u32(2000001).bytes()
        val salida = f.alimentar(aid.copyOfRange(0, 2))
        assertTrue(salida.isEmpty())
        val resto = f.alimentar(aid.copyOfRange(2, 4) + ServidorFalso.cabeceraDePersonajes())
        assertIs<Fragmento.Crudo>(resto[0])
        assertEquals(2000001L, Lector((resto[0] as Fragmento.Crudo).datos).u32())
        assertEquals(Id.HC_ACCEPT_ENTER_NEO_UNION_HEADER, (resto[1] as Fragmento.Paquete).id)
    }

    @Test
    fun `un id desconocido se salta con el resto del bloque, como el cliente`() {
        val f = Fragmentador(tabla)
        val salida = f.alimentar(byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 1, 2, 3))
        val d = assertIs<Fragmento.Desconocido>(salida.single())
        assertEquals(0xFFFF, d.id)
        assertEquals(5, d.largo)
        // y el siguiente mensaje se lee bien
        assertEquals(Id.ZC_PING_LIVE, (f.alimentar(ServidorFalso.pingLive()).single() as Fragmento.Paquete).id)
    }

    @Test
    fun `la lista de personajes se lee con bloques de 175`() {
        val p = Fragmentador(tabla).alimentar(
            ServidorFalso.listaDePersonajes(
                ServidorFalso.bloquePersonaje(150001, 0, "Angelito", 12, 4001, "prontera"),
                ServidorFalso.bloquePersonaje(150002, 2, "Herrero", 55, 10, "pay_fild07"),
            )
        ).single() as Fragmento.Paquete
        val lista = Leer.personajesLista(p)
        assertEquals(2, lista.size)
        with(lista[0]) {
            assertEquals(150001L, gid); assertEquals(0, ranura); assertEquals("Angelito", nombre)
            assertEquals(12, nivelBase); assertEquals(7, nivelClase); assertEquals(5000, zeny)
            assertEquals(4001, clase); assertEquals("prontera", ultimoMapa)
            assertEquals(listOf(9, 8, 7, 6, 5, 4), listOf(str, agi, vit, int, dex, luk))
        }
        assertEquals("Herrero", lista[1].nombre)
        assertEquals(2, lista[1].ranura)
        assertEquals("pay_fild07", lista[1].ultimoMapa)
    }

    @Test
    fun `una lista de personajes con tamaño raro avisa en vez de leer basura`() {
        val p = Fragmentador(tabla).alimentar(ServidorFalso.variable(Id.HC_ACCEPT_ENTER_NEO_UNION_LIST, ByteArray(170))).single() as Fragmento.Paquete
        assertFailsWith<FaltanBytes> { Leer.personajesLista(p) }
    }

    @Test
    fun `el login aceptado da el servidor de personajes`() {
        val p = Fragmentador(tabla).alimentar(ServidorFalso.loginAceptado3(2000001, 99, 1, "127.0.0.1", 6121)).single() as Fragmento.Paquete
        val l = Leer.loginAceptado3(p)
        assertEquals(2000001L, l.aid)
        assertEquals(99L, l.authCode)
        assertEquals(1, l.sexo)
        // También el número de la dirección tal cual viene (lo que guarda el cliente del juego para retomar la sesión).
        assertEquals(ServidorDePersonajes("127.0.0.1", 6121, "Rag Idle", 321, ServidorFalso.ip("127.0.0.1"), 6121), l.servidores.single())
    }

    @Test
    fun `el mapa asignado da gid, mapa e ip`() {
        val p = Fragmentador(tabla).alimentar(ServidorFalso.mapaAsignado(150001, "prontera", "127.0.0.1", 5121)).single() as Fragmento.Paquete
        assertEquals(MapaAsignado(150001, "prontera", "127.0.0.1", 5121), Leer.mapaAsignado(p))
    }

    @Test
    fun `la ip se arma en el orden de los bytes, como utilsLongToIP`() {
        assertEquals("127.0.0.1", ipDesdeEntero(ServidorFalso.ip("127.0.0.1")))
        assertEquals("10.20.30.40", ipDesdeEntero(ServidorFalso.ip("10.20.30.40")))
    }

    @Test
    fun `Config local js del juego se lee`() {
        val js = javaClass.getResourceAsStream("/Config.local.js")!!.bufferedReader().readText()
        val r = ConfigDelJuego.leer(js)
        assertEquals(emptyList(), r.avisos)
        with(r.config) {
            assertEquals("wss://ws.roclassicidle.com.br", proxy)
            assertEquals("127.0.0.1", direccion)
            assertEquals(6900, puerto)
            assertEquals(55L, version)
            assertEquals(12, clientType)
            assertEquals(20211103, packetver)
            assertEquals("wss://ws.roclassicidle.com.br/127.0.0.1:6900", url(direccion, puerto))
        }
    }

    @Test
    fun `la versión del cliente sale de versao-do-cliente json`() {
        // Tal como lo publicaba el juego el 20-nov-2026.
        val json = """{"versao":"2.0.0-20261120030535","login":2611200305,"casca":"casca-5f5654f7ed4f335b"}"""
        assertEquals(2611200305L, VersionDelCliente.leer(json))
    }

    @Test
    fun `sin login, la versión se saca del sello como versaoDoCarimbo`() {
        assertEquals(2611200305L, VersionDelCliente.desdeSello("2.0.0-20261120030535"))
        assertEquals(2611200305L, VersionDelCliente.leer("""{"versao":"2.0.0-20261120030535"}"""))
        assertEquals(null, VersionDelCliente.leer("""{"casca":"x"}"""))
        assertEquals(null, VersionDelCliente.desdeSello("2.0.0"))
    }

    @Test
    fun `Config local js sin datos deja los conocidos y avisa`() {
        val r = ConfigDelJuego.leer("window.ROConfigLocal = {};")
        assertEquals(ConfigServidor(), r.config)
        assertTrue(r.avisos.isNotEmpty())
    }
}
