package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SesionTest {
    private val tabla = TablaDeTamanos.delRecurso()
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, tabla) { eventos += it }
    private var reloj = 1_000_000L

    private val aid = 2000001L
    private val gid = 150001L

    private fun pasar(ms: Long) {
        val fin = reloj + ms
        while (reloj < fin) {
            reloj += 1000
            sesion.tic(reloj)
        }
    }

    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })

    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto }

    /** Lleva la sesión hasta el mapa, como lo haría el servidor. */
    private fun entrarHastaElMapa(personaje: String = "") {
        sesion.iniciar(Cuenta("angel_M", "secreta", personaje), ConfigServidor(), reloj)
        assertEquals("wss://ws.roclassicidle.com.br/127.0.0.1:6900", red.abiertas.last())
        sesion.alAbrir(red.ultima)
        assertEquals(listOf(Id.CA_LOGIN), red.idsEnviados())

        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        assertEquals("wss://ws.roclassicidle.com.br/127.0.0.1:6121", red.abiertas.last())
        assertEquals(Paso.PERSONAJES, sesion.paso)
        sesion.alAbrir(red.ultima)
        assertEquals(listOf(Id.CH_ENTER), red.idsEnviados())

        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        assertEquals(listOf(Id.CH_ENTER, Id.CH_CHARLIST_REQ), red.idsEnviados())
        llega(
            ServidorFalso.listaDePersonajes(
                ServidorFalso.bloquePersonaje(gid, 0, "Angelito", 12, 4001, "prontera"),
                ServidorFalso.bloquePersonaje(150002, 1, "Herrero", 55, 10, "pay_fild07"),
            ),
            ServidorFalso.estadoDelPin(0, aid),
        )
        val seleccion = red.ultimoEnviado()
        assertEquals(Id.CH_SELECT_CHAR, Lector(seleccion).u16())

        llega(ServidorFalso.mapaAsignado(gid, "prontera", "127.0.0.1", 5121))
        assertEquals(Paso.MAPA, sesion.paso)
        assertEquals("wss://ws.roclassicidle.com.br/127.0.0.1:5121", red.abiertas.last())
        sesion.alAbrir(red.ultima)
        val enter = Lector(red.ultimoEnviado())
        assertEquals(Id.CZ_ENTER2, enter.u16())
        assertEquals(aid, enter.u32())
        assertEquals(gid, enter.u32())
        assertEquals(99L, enter.u32())

        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    @Test
    fun `entra hasta el mapa, avisa que cargó y pide bot y catálogo`() {
        entrarHastaElMapa()
        assertEquals(listOf(Id.CZ_ENTER2, Id.CZ_NOTIFY_ACTORINIT, Id.CZ_RAGIDLE_BOT_ACAO, Id.CZ_RAGIDLE_PEDIR_CATALOGO, Id.CZ_RAGIDLE_PEDIR_MISSOES), red.idsEnviados())
        val ficha = eventos.filterIsInstance<Evento.Ficha>().single()
        assertEquals("Angelito", ficha.personaje.nombre)
        assertEquals("prontera", ficha.mapa)
        assertTrue(lineas().contains("Entrando con Angelito (ranura 0)."))
    }

    @Test
    fun `la conexión de personajes sigue abierta hasta que el mapa acepta`() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        val personajes = red.ultima
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Angelito", 12, 4001, "prontera")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "prontera", "127.0.0.1", 5121))
        assertTrue(personajes !in red.cerradas)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertTrue(personajes in red.cerradas)
    }

    @Test
    fun `la lista de personajes repetida no duplica`() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        val bloque = ServidorFalso.bloquePersonaje(gid, 0, "Spacing", 1, 0, "prontera")
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.listaDePersonajes(bloque), ServidorFalso.listaDePersonajes(bloque))
        assertEquals(1, eventos.filterIsInstance<Evento.Linea>().count { it.texto.startsWith("Personajes:") })
    }

    @Test
    fun `lo que llega del mapa queda en la bitácora`() {
        entrarHastaElMapa()
        assertTrue(lineas().contains("Del mapa llegaron 14 bytes: 0x0a18(14)"))
        assertTrue(lineas().contains("Abriendo wss://ws.roclassicidle.com.br/127.0.0.1:5121"))
    }

    @Test
    fun `elige el personaje por nombre o por ranura`() {
        entrarHastaElMapa(personaje = "herrero")
        assertTrue(lineas().contains("Entrando con Herrero (ranura 1)."))
    }

    @Test
    fun `un personaje que no existe detiene la sesión con la lista`() {
        sesion.iniciar(Cuenta("angel_M", "secreta", "Nadie"), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Angelito", 12, 4001, "prontera")), ServidorFalso.estadoDelPin(0, aid))
        assertEquals(Paso.DETENIDO, sesion.paso)
        val motivo = eventos.filterIsInstance<Evento.Detenida>().single().motivo
        assertEquals("No encontré el personaje «Nadie». Hay: Angelito (ranura 0).", motivo)
    }

    @Test
    fun `en el mapa manda el latido cada 10 s y contesta el ping del servidor`() {
        entrarHastaElMapa()
        val antes = red.idsEnviados().size
        pasar(1000)
        assertEquals(Id.CZ_REQUEST_TIME2, red.idsEnviados().last()) // el primero sale enseguida
        llega(ServidorFalso.pingLive())
        assertEquals(Id.CZ_PING_LIVE, red.idsEnviados().last())
        llega(ServidorFalso.abate(gid, 1002)) // el servidor sigue mandando
        pasar(30_000)
        val latidos = red.idsEnviados().drop(antes).count { it == Id.CZ_REQUEST_TIME2 }
        assertEquals(4, latidos) // 1 + uno cada 10 s
    }

    @Test
    fun `cuenta los abates propios y compartidos como el cliente y muestra los JSON`() {
        entrarHastaElMapa()
        llega(
            ServidorFalso.abate(999, 1002), // GID del monstruo, no del jugador
            ServidorFalso.abate(998, 0x80000000L or 1002L), // crédito grupal
            ServidorFalso.abate(997, 1063),
            ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"ligado":true}"""),
            ServidorFalso.parametro(11, 12),
        )
        assertEquals(listOf(1, 2, 3), eventos.filterIsInstance<Evento.Abate>().map { it.total })
        assertEquals(listOf(false, true, false), eventos.filterIsInstance<Evento.Abate>().map { it.compartido })
        assertEquals(listOf(1002L, 1002L, 1063L), eventos.filterIsInstance<Evento.Abate>().map { it.mobId })
        assertEquals(true, eventos.filterIsInstance<Evento.Bot>().single().estado.ligado)
        assertEquals(Evento.Parametro("Nivel base", 12), eventos.filterIsInstance<Evento.Parametro>().single())
    }

    @Test
    fun `sin noticias del servidor en 35 s se reconecta con espera`() {
        entrarHastaElMapa()
        pasar(36_000)
        assertEquals(Paso.ESPERANDO, sesion.paso)
        assertTrue(lineas().contains("El servidor de mapa lleva 35 s sin mandar nada."))
        assertTrue(lineas().contains("Reintento en 5 s (intento 1)."))
        val abiertasAntes = red.abiertas.size
        pasar(5_000)
        assertEquals(Paso.CUENTA, sesion.paso)
        assertEquals(abiertasAntes + 1, red.abiertas.size)
        assertEquals("wss://ws.roclassicidle.com.br/127.0.0.1:6900", red.abiertas.last())
    }

    @Test
    fun `las esperas crecen y nunca son cero`() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        val esperas = ArrayList<String>()
        repeat(6) {
            sesion.alCerrar(red.ultima, 1006, "")
            esperas += lineas().lines().last()
            // Justo hasta el reintento (si pasara más, el vigía de 45 s sin respuesta contaría otro intento).
            pasar(Sesion.ESPERAS[minOf(it, Sesion.ESPERAS.lastIndex)] + 1_000)
        }
        assertEquals(
            listOf("5 s", "15 s", "30 s", "1 min", "2 min", "2 min").mapIndexed { i, t -> "Reintento en $t (intento ${i + 1})." },
            esperas,
        )
        assertTrue(Sesion.ESPERAS.all { it > 0 })
    }

    @Test
    fun `contraseña incorrecta se detiene y no reintenta`() {
        sesion.iniciar(Cuenta("angel_M", "mala", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.rechazo(1))
        assertEquals(Paso.DETENIDO, sesion.paso)
        assertEquals(
            "El servidor rechazó la cuenta: contraseña incorrecta (código 1).",
            eventos.filterIsInstance<Evento.Detenida>().single().motivo,
        )
    }

    @Test
    fun `con versión vieja vuelve a leer la del juego y reintenta con la nueva`() {
        var lecturas = 0
        val s = Sesion(red, tabla, refrescarConfig = { lecturas++; ConfigServidor(version = 2611200305) }) { eventos += it }
        s.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(version = 55), reloj)
        s.alAbrir(red.ultima)
        assertEquals(55L, Lector(red.ultimoEnviado(), 2).u32())
        s.alRecibir(red.ultima, ServidorFalso.rechazo(5))
        assertEquals(Paso.ESPERANDO, s.paso)
        assertTrue(lineas().contains("la versión del cliente no coincide (código 5). Mandé la versión 55; vuelvo a leer la del juego."))
        repeat(5) { reloj += 1000; s.tic(reloj) }
        assertEquals(1, lecturas)
        assertTrue(lineas().contains("El juego cambió: versión 55 → 2611200305"))
        s.alAbrir(red.ultima)
        val login = Lector(red.ultimoEnviado())
        assertEquals(Id.CA_LOGIN, login.u16())
        assertEquals(2611200305L, login.u32())
    }

    @Test
    fun `la fila avisa el lugar y manda su latido`() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.fila(37, 120, 300))
        assertEquals(Paso.FILA, sesion.paso)
        assertTrue(lineas().contains("Fila de entrada: lugar 37 de 120, unos 5 min."))
        pasar(10_000)
        assertEquals(Id.CZ_REQUEST_TIME2, red.idsEnviados().last())
        // y cuando le toca, el servidor acepta la cuenta como siempre
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        assertEquals(Paso.PERSONAJES, sesion.paso)
    }

    @Test
    fun `si la cuenta pide PIN se detiene y lo dice`() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Angelito", 12, 4001, "prontera")), ServidorFalso.estadoDelPin(1, aid))
        assertEquals(Paso.DETENIDO, sesion.paso)
        assertTrue(eventos.filterIsInstance<Evento.Detenida>().single().motivo.startsWith("La cuenta pide el PIN de personaje (estado 1)."))
    }

    @Test
    fun `si entran a la cuenta desde otro lado, se detiene sin pelear la sesión`() {
        entrarHastaElMapa()
        llega(ServidorFalso.expulsion(2))
        assertEquals(Paso.DETENIDO, sesion.paso)
        assertEquals(
            "El servidor cerró la sesión: alguien entró con esta cuenta desde otro lugar (código 2).",
            eventos.filterIsInstance<Evento.Detenida>().single().motivo,
        )
    }

    @Test
    fun `entrar desde el navegador marca la sesión para dejarla a mano`() {
        entrarHastaElMapa()
        assertTrue(!sesion.expulsadaDesdeOtroLugar)
        llega(ServidorFalso.expulsion(2))
        assertTrue(sesion.expulsadaDesdeOtroLugar)
        // Y no vuelve a entrar sola (no pelea la cuenta con el navegador).
        pasar(120_000)
        assertEquals(Paso.DETENIDO, sesion.paso)
    }

    @Test
    fun `si la cuenta seguía conectada en otro lado, reintenta`() {
        entrarHastaElMapa()
        llega(ServidorFalso.expulsion(8))
        assertEquals(Paso.ESPERANDO, sesion.paso)
        assertTrue(!sesion.expulsadaDesdeOtroLugar)
        assertTrue(eventos.none { it is Evento.Detenida })
        // v1.267: lo pasajero no es una alerta de la cuenta.
        assertTrue(eventos.none { it is Evento.AlertaDeCuenta })
    }

    @Test
    fun `v1_267 si otro entra con la cuenta, avisa antes de detenerse`() {
        entrarHastaElMapa()
        llega(ServidorFalso.expulsion(2))
        assertEquals(Evento.AlertaDeCuenta(TipoDeAlerta.OTRO_LUGAR, 2), eventos.filterIsInstance<Evento.AlertaDeCuenta>().single())
        assertTrue(eventos.indexOfFirst { it is Evento.AlertaDeCuenta } < eventos.indexOfFirst { it is Evento.Detenida })
    }

    @Test
    fun `v1_267 si un administrador la desconecta, avisa y no reintenta`() {
        entrarHastaElMapa()
        llega(ServidorFalso.expulsion(15))
        assertEquals(Evento.AlertaDeCuenta(TipoDeAlerta.ADMINISTRADOR, 15), eventos.filterIsInstance<Evento.AlertaDeCuenta>().single())
        pasar(120_000)
        assertEquals(Paso.DETENIDO, sesion.paso)
    }

    @Test
    fun `v1_267 la contraseña que ya no sirve es una alerta, el servidor lleno no`() {
        sesion.iniciar(Cuenta("angel_M", "mala", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.rechazo(7))
        assertTrue(eventos.none { it is Evento.AlertaDeCuenta })
        assertEquals(Paso.ESPERANDO, sesion.paso)
        pasar(10_000)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.rechazo(1))
        assertEquals(listOf(Evento.AlertaDeCuenta(TipoDeAlerta.CONTRASENA, 1)), eventos.filterIsInstance<Evento.AlertaDeCuenta>())
        assertEquals(Paso.DETENIDO, sesion.paso)
    }

    @Test
    fun `soltar la cuenta avisa al servidor para que el navegador entre ya`() {
        entrarHastaElMapa()
        sesion.detener("A mano en el navegador: la app la soltó.")
        assertEquals(Id.CZ_REQ_DISCONNECT, red.idsEnviados().last())
        assertEquals(Paso.DETENIDO, sesion.paso)
    }

    @Test
    fun `la retomada lleva la sesión y el personaje como la guarda el cliente del juego`() {
        entrarHastaElMapa()
        val r = org.json.JSONObject(sesion.retomada(123L)!!)
        assertEquals(aid, r.getLong("AID"))
        assertEquals(99L, r.getLong("AuthCode"))
        assertEquals(1, r.getInt("Sex"))
        assertEquals(gid, r.getLong("gid"))
        assertEquals(123L, r.getLong("guardadaEm"))
        val s = r.getJSONObject("servidorDeChar")
        assertEquals(6121, s.getInt("port"))
        // El cliente arma la dirección con los 4 bytes del número en orden (utilsLongToIP): 127.0.0.1.
        val ip = s.getLong("ip")
        assertEquals("127.0.0.1", listOf(ip and 0xff, (ip shr 8) and 0xff, (ip shr 16) and 0xff, (ip shr 24) and 0xff).joinToString("."))
        assertEquals("Rag Idle", r.getString("ServerName"))
    }

    @Test
    fun `soltar para el juego no avisa que sale, así el juego retoma la sesión`() {
        entrarHastaElMapa()
        val c = red.ultima
        sesion.soltarParaRetomar("A mano en el juego.")
        assertTrue(c in red.cerradas)
        assertTrue(Id.CZ_REQ_DISCONNECT !in red.idsEnviados(c))
        assertEquals(Paso.DETENIDO, sesion.paso)
    }

    @Test
    fun `sin estado de PIN elige a los 3 s de tener la lista`() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Angelito", 12, 4001, "prontera")))
        pasar(2_000)
        assertTrue(Id.CH_SELECT_CHAR !in red.idsEnviados())
        pasar(2_000)
        assertEquals(1, red.idsEnviados().count { it == Id.CH_SELECT_CHAR })
    }

    @Test
    fun `lo que llega de una conexión vieja se ignora`() {
        entrarHastaElMapa()
        val vieja = red.ultima - 1
        sesion.alCerrar(vieja, 1000, "")
        sesion.alRecibir(vieja, ServidorFalso.expulsion(2))
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    @Test
    fun `detener cierra la conexión y avisa`() {
        entrarHastaElMapa()
        val c = red.ultima
        sesion.detener()
        assertTrue(c in red.cerradas)
        assertEquals(Paso.DETENIDO, sesion.paso)
        assertEquals("Detenida por ti.", eventos.filterIsInstance<Evento.Detenida>().single().motivo)
    }

    @Test
    fun `arma la mochila con lo que manda el mapa y la rehace al volver a entrar`() {
        entrarHastaElMapa()
        llega(EquipoTest.equip2(Triple(2, 1201, 0x02L to 5)), EquipoTest.normal(9, 985, 3))
        assertEquals(2, eventos.filterIsInstance<Evento.Mochila>().last().objetos.size)
        assertEquals(3, sesion.mochila.cantidad(985))
        assertEquals(5, sesion.mochila.equipado().single().refino)
        llega(ServidorFalso.fijo(Id.ZC_ACK_ITEMREFINING, Escritor(6).u16(0).u16(2).u16(6).bytes()))
        assertEquals(6, sesion.mochila.objeto(2)!!.refino)
        assertTrue("Refino logrado" in lineas())
    }

    private fun pedidosAlAlbum(): List<org.json.JSONObject> = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_ALBUM }
        .map { org.json.JSONObject(Lector(it, 4).resto()) }

    @Test
    fun `registra sola en el álbum las cartas comunes que le faltan`() {
        entrarHastaElMapa()
        llega(EquipoTest.normal(9, 4005, 2), EquipoTest.normal(10, 4147, 1))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_ALBUM, """{"v":1,"tipo":"oi","catalogo":"c7","registradas":[]}"""))
        assertEquals(listOf("catalogo", "abrir"), pedidosAlAlbum().map { it.getString("acao") })
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_ALBUM, """{"v":1,"tipo":"catalogo","versao":"c7","de":1,"parte":1,"cartas":[
            {"id":4005,"nome":"Carta Esqueleto Arqueiro","raridade":"comum","bonus":{"tipo":"danoDistancia","valor":2}},
            {"id":4147,"nome":"Carta Baphomet","raridade":"mvp","bonus":{"tipo":"atk","valor":10}}]}"""))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_ALBUM, """{"v":1,"tipo":"estado","catalogo":"c7","total":414,"registradas":{},"naMochila":{"4005":2,"4147":1},"bonus":[],"marcos":[]}"""))
        assertTrue(eventos.any { it is Evento.Album })
        pasar(16_000)
        val registro = pedidosAlAlbum().last()
        assertEquals("registrarVarias", registro.getString("acao"))
        assertEquals(listOf(4005), (0 until registro.getJSONArray("itemIds").length()).map { registro.getJSONArray("itemIds").getInt(it) })
        // Mientras espera la respuesta no repite el pedido.
        pasar(5_000)
        assertEquals(1, pedidosAlAlbum().count { it.getString("acao") == "registrarVarias" })
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_ALBUM, """{"v":1,"tipo":"resultado","acao":"registrarVarias","pedido":"${registro.getString("pedido")}","ok":true,"registradas":[4005],"recusas":[]}"""))
        // Con su nombre en español (v1.382): el servidor manda «Carta Esqueleto Arqueiro».
        assertTrue("registré Carta Esqueleto Arquero" in lineas(), lineas())
        // La de MVP no se gasta sola: avisa una vez y cierra el álbum.
        pasar(16_000)
        assertEquals(1, pedidosAlAlbum().count { it.getString("acao") == "registrarVarias" })
        assertTrue("Carta Baphomet (MVP, mini jefe o sin rareza conocida)" in lineas())
        assertEquals("fechar", pedidosAlAlbum().last().getString("acao"))
    }

    @Test
    fun `con el álbum desactivado no registra nada`() {
        entrarHastaElMapa()
        sesion.albumAutomatico = false
        llega(EquipoTest.normal(9, 4005, 1))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_ALBUM, """{"v":1,"tipo":"oi","catalogo":"c7","registradas":[]}"""))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_ALBUM, """{"v":1,"tipo":"catalogo","versao":"c7","de":1,"parte":1,"cartas":[{"id":4005,"nome":"Carta Esqueleto Arqueiro","raridade":"comum","bonus":{"tipo":"danoDistancia","valor":2}}]}"""))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_ALBUM, """{"v":1,"tipo":"estado","catalogo":"c7","total":414,"registradas":{},"naMochila":{"4005":1},"bonus":[],"marcos":[]}"""))
        pasar(40_000)
        assertTrue(pedidosAlAlbum().none { it.getString("acao") == "registrarVarias" })
    }

    private fun ultimaOrden(): org.json.JSONObject? = red.enviados.map { it.second }.lastOrNull { Lector(it).u16() == Id.CZ_RAGIDLE_BOT_ACAO }
        ?.let { org.json.JSONObject(Lector(it, 4).resto()) }

    @Test
    fun `viajar y cazar enciende el bot al llegar al mapa`() {
        entrarHastaElMapa()
        sesion.viajarYCazar("prt_fild01@c2")
        val viaje = red.enviados.last().second
        assertEquals(4082, Lector(viaje).u16())
        assertEquals("prt_fild01@c2", Lector(viaje, 2).cadena(16))
        llega(ServidorFalso.cambioDeMapa("pay_fild03.gat")) // otro mapa: todavía no
        assertTrue(ultimaOrden()!!.getString("verbo") != "ligar")
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        assertEquals("ligar", ultimaOrden()!!.getString("verbo"))
        assertTrue(lineas().contains("Llegué a prt_fild01. Enciendo el bot."))
        assertEquals(listOf("prontera", "pay_fild03", "prt_fild01"), eventos.filterIsInstance<Evento.MapaActual>().map { it.mapa })
    }

    @Test
    fun `guardar la config manda la revisión del servidor y sin almacén`() {
        entrarHastaElMapa()
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"tipo":"resposta","requestId":1,"ok":true,"erro":null,"problemas":[],"revisao":4,"ligado":false,"config":{"v":1,"cacar":true,"armazem":{"ligado":false}}}"""))
        val config = eventos.filterIsInstance<Evento.Bot>().last().estado.config!!
        sesion.guardarConfig(EditarConfig.modoDeAtaque(config, "apenas-basico"))
        val o = ultimaOrden()!!
        assertEquals("aplicar", o.getString("verbo"))
        assertEquals(4, o.getInt("baseRevision"))
        assertEquals("apenas-basico", o.getJSONObject("config").getString("modoDeAtaque"))
        assertTrue(!o.getJSONObject("config").has("armazem"))
        // y el servidor contesta con un problema: queda en la bitácora
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"tipo":"resposta","requestId":${o.getInt("requestId")},"ok":false,"erro":"conflito","problemas":[]}"""))
        assertTrue(lineas().contains("El bot no aceptó «aplicar»: la config cambió en otro lado mientras la editabas; vuelve a abrir su bot del juego (conflito)"))
    }

    @Test
    fun `los avisos de estado del bot no llenan la bitácora`() {
        entrarHastaElMapa()
        val delBot = { lineas().lines().count { !it.startsWith("Del mapa llegaron") } }
        val antes = delBot()
        repeat(20) { llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"tipo":"status","requestId":null,"ligado":true,"status":{"codigo":"atacando","alvo":{"nome":"Poring"}}}""")) }
        assertEquals(antes, delBot())
        assertEquals("Atacando Poring", eventos.filterIsInstance<Evento.Bot>().last().estado.frase())
    }

    @Test
    fun `cada minuto pide el estado completo para contar los abates`() {
        entrarHastaElMapa()
        val pedidosAntes = red.idsEnviados().count { it == Id.CZ_RAGIDLE_BOT_ACAO }
        repeat(7) { llega(ServidorFalso.pingLive()); pasar(10_000) }
        assertTrue(red.idsEnviados().count { it == Id.CZ_RAGIDLE_BOT_ACAO } > pedidosAntes)
    }

    @Test
    fun `viajar a un mapa de otro servidor entra ahí y enciende el bot`() {
        entrarHastaElMapa()
        val mapaViejo = red.ultima
        sesion.viajarYCazar("prt_sewb4")
        llega(ServidorFalso.cambioDeServidor("prt_sewb4.gat", "127.0.0.1", 5137))
        assertEquals("wss://ws.roclassicidle.com.br/127.0.0.1:5137", red.abiertas.last())
        assertTrue(mapaViejo !in red.cerradas) // queda abierta hasta que el nuevo acepte
        sesion.alAbrir(red.ultima)
        assertEquals(Id.CZ_ENTER2, Lector(red.ultimoEnviado()).u16())
        llega(ServidorFalso.entradaAceptada3())
        assertTrue(mapaViejo in red.cerradas)
        assertEquals("ligar", ultimaOrden()!!.getString("verbo"))
        assertEquals("prt_sewb4", eventos.filterIsInstance<Evento.MapaActual>().last().mapa)
    }

    @Test
    fun `antes de viajar elige el canal con más gente que no esté lleno`() {
        // v1.366: el juego pone más monstruos donde hay más jugadores (antes elegía el de menos gente: el 2).
        entrarHastaElMapa()
        sesion.viajarYCazar("prt_fild01")
        val pedido = red.ultimoEnviado()
        assertEquals(Id.CZ_RAGIDLE_PEDIR_MONSTROS, Lector(pedido).u16()); assertEquals("prt_fild01@c", Lector(pedido, 2).cadena(16))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_MONSTROS, """{"v":3,"canaisDe":"prt_fild01","canais":[{"n":1,"jogadores":40,"lotado":true},{"n":2,"jogadores":3},{"n":3,"jogadores":12}]}"""))
        val viaje = red.ultimoEnviado()
        assertEquals(Id.CZ_RAGIDLE_VIAJAR, Lector(viaje).u16()); assertEquals("prt_fild01@c3", Lector(viaje, 2).cadena(16))
        assertTrue(lineas().contains("Elijo el 3, el de más gente"))
    }

    @Test
    fun `si no dice los canales, viaja igual`() {
        entrarHastaElMapa()
        sesion.viajarYCazar("prt_fild01")
        pasar(5_000)
        val viaje = red.enviados.map { it.second }.last { Lector(it).u16() == Id.CZ_RAGIDLE_VIAJAR }
        assertEquals("prt_fild01", Lector(viaje, 2).cadena(16))
    }

    @Test
    fun `un error de la app con un mensaje no se lleva el catálogo que viene detrás`() {
        val red2 = RedFalsa(); val ev = ArrayList<Evento>()
        val s2 = Sesion(red2, tabla) { e -> if (e is Evento.Mochila) error("falla de prueba"); ev += e }
        s2.iniciar(Cuenta("a", "b", ""), ConfigServidor(), reloj); s2.alAbrir(red2.ultima)
        s2.alRecibir(red2.ultima, ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121)); s2.alAbrir(red2.ultima)
        s2.alRecibir(red2.ultima, Escritor(4).u32(aid).bytes() + ServidorFalso.cabeceraDePersonajes() + ServidorFalso.paginas(1))
        s2.alRecibir(red2.ultima, ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Angelito", 12, 4001, "prontera")) + ServidorFalso.estadoDelPin(0, aid))
        s2.alRecibir(red2.ultima, ServidorFalso.mapaAsignado(gid, "prontera.gat", "127.0.0.1", 5121)); s2.alAbrir(red2.ultima)
        s2.alRecibir(red2.ultima, ServidorFalso.entradaAceptada3())
        val cat = """{"parte":1,"partes":1,"fixo":"x","mapas":[{"mapa":"prt_fild08","rotulo":"Campo","monstros":[]}]}"""
        s2.alRecibir(red2.ultima, EquipoTest.equip2(Triple(2, 1201, 0x02L to 5)) + ServidorFalso.json(Id.ZC_RAGIDLE_CATALOGO, cat))
        assertTrue(ev.any { it is Evento.CatalogoListo })
        assertTrue(ev.filterIsInstance<Evento.Linea>().any { it.texto.startsWith("Error de la app con Mochila") })
    }

    @Test
    fun `desconectar avisa al servidor que sale`() {
        entrarHastaElMapa()
        val c = red.ultima
        sesion.detener()
        val salida = red.enviados.last { it.first == c }.second
        assertEquals(Id.CZ_REQ_DISCONNECT, Lector(salida).u16())
        assertEquals(4, salida.size)
    }

    @Test
    fun `encender en la ciudad explica que no hay bot`() {
        entrarHastaElMapa()
        sesion.encenderBot()
        val id = ultimaOrden()!!.getInt("requestId")
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"tipo":"resposta","requestId":$id,"ok":false,"erro":"mapa-sem-bot","problemas":[]}"""))
        assertTrue(lineas().contains("El bot no aceptó «ligar»: en este mapa no hay bot (las ciudades no tienen): viaja a un mapa de caza (mapa-sem-bot)"))
    }

    @Test
    fun `buscar un objeto guarda los monstruos a ignorar al llegar y luego enciende`() {
        entrarHastaElMapa()
        val config = org.json.JSONObject().put("v", 1).put("cacar", true)
        sesion.viajarYCazar("prt_fild01", EditarConfig.evitar(config, listOf(1002, 1008)))
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        val aplicar = ultimaOrden()!!
        assertEquals("aplicar", aplicar.getString("verbo"))
        assertEquals(listOf(1002, 1008), EditarConfig.evitadosDe(aplicar.getJSONObject("config")))
        // todavía no enciende: espera a que se guarde
        assertTrue(red.idsEnviados().count { it == Id.CZ_RAGIDLE_BOT_ACAO } >= 1)
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"tipo":"resposta","requestId":${aplicar.getInt("requestId")},"ok":true,"erro":null,"problemas":[],"revisao":2}"""))
        assertEquals("ligar", ultimaOrden()!!.getString("verbo"))
    }

    @Test
    fun `si la config no se guarda no enciende el bot`() {
        entrarHastaElMapa()
        sesion.viajarYCazar("prt_fild01", org.json.JSONObject().put("v", 1))
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        val aplicar = ultimaOrden()!!
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"tipo":"resposta","requestId":${aplicar.getInt("requestId")},"ok":false,"erro":"conflito","problemas":[]}"""))
        assertEquals("aplicar", ultimaOrden()!!.getString("verbo"))
        // No enciende; y la config que no se guardó se reintenta (v1.153: «la reintento en 1 min»).
        assertTrue("No encendí el bot: la config nueva no se guardó y cazaría con la anterior" in lineas(), lineas().takeLast(600))
        assertTrue(sesion.configSinGuardar != null, "configSinGuardar")
    }

    @Test
    fun `no enciende hasta confirmar la configuración más reciente`() {
        entrarHastaElMapa()
        sesion.guardarConfig(org.json.JSONObject().put("v", 1))
        val primera = ultimaOrden()!!.getInt("requestId")
        sesion.viajarYCazar("prontera", org.json.JSONObject().put("v", 1).put("cacar", true))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"tipo":"resposta","requestId":${primera},"ok":true,"revisao":2}"""))
        val segunda = ultimaOrden()!!
        assertEquals("aplicar", segunda.getString("verbo"))
        assertEquals(2, segunda.getInt("baseRevision"))
        assertTrue(segunda.getJSONObject("config").getBoolean("cacar"))
        assertTrue(red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_BOT_ACAO }.none {
            org.json.JSONObject(Lector(it, 4).resto()).getString("verbo") == "ligar"
        })
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"tipo":"resposta","requestId":${segunda.getInt("requestId")},"ok":true,"revisao":3}"""))
        assertEquals("ligar", ultimaOrden()!!.getString("verbo"))
    }

    @Test
    fun `un guardado vencido espera revisión nueva e ignora su respuesta tardía`() {
        entrarHastaElMapa()
        sesion.guardarConfig(org.json.JSONObject().put("v", 1))
        val primera = ultimaOrden()!!.getInt("requestId")
        sesion.guardarConfig(org.json.JSONObject().put("v", 1).put("cacar", true))
        pasar(11_000)
        val refresco = ultimaOrden()!!
        assertEquals("pedir", refresco.getString("verbo"))
        val eventosAntes = eventos.filterIsInstance<Evento.Bot>().size
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"tipo":"resposta","requestId":${primera},"ok":true,"revisao":99}"""))
        assertEquals(eventosAntes, eventos.filterIsInstance<Evento.Bot>().size)
        assertEquals("pedir", ultimaOrden()!!.getString("verbo"))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"tipo":"resposta","requestId":${refresco.getInt("requestId")},"ok":true,"revisao":5,"config":{"v":1}}"""))
        val siguiente = ultimaOrden()!!
        assertEquals("aplicar", siguiente.getString("verbo"))
        assertEquals(5, siguiente.getInt("baseRevision"))
        assertTrue(siguiente.getJSONObject("config").getBoolean("cacar"))
    }

    @Test
    fun `si ya está en el mapa no viaja, guarda y enciende`() {
        entrarHastaElMapa() // está en prontera
        val antes = red.idsEnviados().count { it == Id.CZ_RAGIDLE_VIAJAR }
        sesion.viajarYCazar("prontera", org.json.JSONObject().put("v", 1))
        assertEquals(antes, red.idsEnviados().count { it == Id.CZ_RAGIDLE_VIAJAR })
        assertEquals("aplicar", ultimaOrden()!!.getString("verbo"))
    }

    @Test
    fun `seguir una build sube atributos de a uno con confirmación y luego habilidades`() {
        entrarHastaElMapa()
        val tyr = BuildsDePrueba.deLaComunidad("cavaleiro-tyr")
        sesion.seguirBuild(tyr)
        llega(ServidorFalso.parametro(11, 5), ServidorFalso.estado(4, Atributos(1, 1, 1, 1, 1, 1)), ServidorFalso.habilidades(1 to 0))
        llega(ServidorFalso.parametro(12, 1))
        pasar(1_000)
        val subida = red.enviados.map { it.second }.last { Lector(it).u16() == Id.CZ_STATUS_CHANGE }
        val tipo = Lector(subida, 2).u16()
        assertTrue(tipo in 13..18)
        // sin confirmación no manda otra
        val antes = red.idsEnviados().count { it == Id.CZ_STATUS_CHANGE }
        pasar(2_000)
        assertEquals(antes, red.idsEnviados().count { it == Id.CZ_STATUS_CHANGE })
        llega(ServidorFalso.atributoSubido(tipo, 1, 2), ServidorFalso.parametro(9, 0))
        assertTrue(lineas().contains("Build: subí ${Atributos.NOMBRES_DEL_JUEGO[tipo - 13]} a 2."))
        pasar(2_000)
        assertEquals(Id.CZ_UPGRADE_SKILLLEVEL, red.idsEnviados().last()) // ya sin puntos de atributo: Habilidades Básicas
        llega(ServidorFalso.habilidadSubida(1, 1))
        assertTrue(lineas().lines().any { it.startsWith("Build: subí Habilidades Básicas a nivel 1") })
    }

    @Test
    fun `sin ZC_STATUS ni nivel del servidor, la build parte de la ficha del personaje`() {
        entrarHastaElMapa() // Angelito: nivel 12, atributos 9/8/7/6/5/4 en la lista de personajes
        val tyr = BuildsDePrueba.deLaComunidad("cavaleiro-tyr")
        sesion.seguirBuild(tyr)
        llega(ServidorFalso.parametro(9, 40)) // solo llegan los puntos libres
        pasar(1_000)
        assertTrue(Id.CZ_STATUS_CHANGE in red.idsEnviados())
    }

    @Test
    fun `antes de un cambio de clase que pide gastar los puntos gasta los que la build ya no pide`() {
        entrarHastaElMapa()
        sesion.seguirBuild(BuildsDePrueba.deLaComunidad("cavaleiro-tyr"))
        // Habilidades Básicas al máximo (ya no se puede subir) y otra que no es de la build: con 2 puntos libres.
        llega(ServidorFalso.habilidadesSubibles(Triple(1, 9, false), Triple(49, 0, true)), ServidorFalso.parametro(12, 2))
        pasar(1_000)
        assertTrue(Id.CZ_UPGRADE_SKILLLEVEL !in red.idsEnviados(), "sin cambio de clase que lo pida, los guarda")
        sesion.gastarPuntosParaCambio = true
        pasar(1_000)
        val ultimo = red.enviados.map { it.second }.last { Lector(it).u16() == Id.CZ_UPGRADE_SKILLLEVEL }
        assertEquals(49, Lector(ultimo, 2).u16())
        assertTrue(lineas().lines().any { "cambio de clase pide gastar" in it })
    }

    @Test
    fun `una habilidad que el servidor no sube se salta`() {
        entrarHastaElMapa()
        val tyr = BuildsDePrueba.deLaComunidad("cavaleiro-tyr")
        sesion.seguirBuild(tyr)
        llega(ServidorFalso.habilidades(1 to 9, 2 to 0, 3 to 0), ServidorFalso.parametro(12, 3))
        pasar(1_000)
        assertEquals(Id.CZ_UPGRADE_SKILLLEVEL, red.idsEnviados().last())
        pasar(5_000) // no llegó la confirmación
        assertTrue(lineas().lines().any { it.contains("no dejó subir") })
        val ultimo = red.enviados.map { it.second }.last { Lector(it).u16() == Id.CZ_UPGRADE_SKILLLEVEL }
        assertEquals(3, Lector(ultimo, 2).u16()) // pasó a la siguiente
    }

    @Test
    fun `lee las misiones del canal nuevo y manda ahí sus acciones`() {
        entrarHastaElMapa()
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_MISSOES, """{"v":1,"fioNovo":1,"missoes":[]}"""))
        assertEquals(Id.CZ_RAGIDLE_MISSOES_V2_PEDIR, red.idsEnviados().last())
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_MISSOES_V2, """{"v":1,"tipo":"estado","rev":1,"cartoes":[{"id":"caca","titulo":"Caça","estado":"pronta","objetivos":[]}]}"""))
        val l = LectorDeMisiones.leer(eventos.filterIsInstance<Evento.Misiones>().last { !it.nuevas }.texto)!!
        assertEquals("Listas para entregar", l.misiones.single().grupo)
        sesion.mision("finalizar", "caca")
        val acc = red.enviados.map { it.second }.last { Lector(it).u16() == Id.CZ_RAGIDLE_MISSOES_V2_ACAO }
        assertEquals("receber", org.json.JSONObject(Lector(acc, 4).resto()).getString("acao"))
    }

    @Test
    fun `una acción de misión se manda y vuelve a pedir la lista`() {
        entrarHastaElMapa()
        sesion.mision("finalizar", "geleia")
        val ids = red.idsEnviados()
        assertEquals(listOf(Id.CZ_RAGIDLE_MISSAO_ACAO, Id.CZ_RAGIDLE_PEDIR_MISSOES), ids.takeLast(2))
        assertTrue(lineas().contains("Misión: entrego «geleia»."))
    }

    // ── Revisión v139 ───────────────────────────────────────────────────────────────────────────

    /** Mantiene viva la conexión de mapa [ms] (un latido del servidor cada 10 s). */
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); pasar(10_000) } }

    /** Tras una caída: espera el reintento y vuelve a entrar hasta el mapa (prontera). */
    private fun reentrar() {
        pasar(Sesion.ESPERAS[0] + 1_000)
        assertEquals(Paso.CUENTA, sesion.paso)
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

    @Test
    fun `si el servidor de cuentas acepta y se calla, reintenta a los 45 s`() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        pasar(44_000)
        assertEquals(Paso.CUENTA, sesion.paso)
        pasar(3_000)
        assertEquals(Paso.ESPERANDO, sesion.paso)
        assertTrue("El servidor no contestó en 45 s (paso: " in lineas(), lineas())
    }

    @Test
    fun `si la conexión nunca llega a abrirse, también reintenta`() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        pasar(47_000)
        assertEquals(Paso.ESPERANDO, sesion.paso)
        assertTrue("la conexión no llegó a abrirse" in lineas(), lineas())
    }

    @Test
    fun `si la conexión se corta en la tienda, al volver retoma el viaje a cazar`() {
        entrarHastaElMapa()
        vivo(70_000)
        val t = Tienda("t", "Tienda", "Vendedor", "prontera", 150, 150, mapOf(501 to 50))
        sesion.irDeCompras(MandadoDeTienda(t, { false }, emptyList(), 0, "prt_fild01@c2", null))
        assertTrue(sesion.enMandado)
        sesion.alCerrar(red.ultima, 1006, "")
        reentrar()
        assertTrue(!sesion.enMandado) // la compra no sigue sobre otra conexión
        vivo(70_000)
        val viaje = red.enviados.map { it.second }.last { Lector(it).u16() == Id.CZ_RAGIDLE_VIAJAR }
        assertEquals("prt_fild01@c2", Lector(viaje, 2).cadena(16))
        assertTrue("Vuelvo a cazar a prt_fild01" in lineas(), lineas())
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        assertEquals("ligar", ultimaOrden()!!.getString("verbo"))
        // Llegó: no vuelve a viajar.
        val viajes = red.idsEnviados().count { it == Id.CZ_RAGIDLE_VIAJAR }
        vivo(70_000)
        assertEquals(viajes, red.idsEnviados().count { it == Id.CZ_RAGIDLE_VIAJAR })
    }

    @Test
    fun `un viaje nuevo manda sobre la vuelta pendiente`() {
        entrarHastaElMapa()
        vivo(70_000)
        val t = Tienda("t", "Tienda", "Vendedor", "prontera", 150, 150, mapOf(501 to 50))
        sesion.irDeCompras(MandadoDeTienda(t, { false }, emptyList(), 0, "prt_fild01@c2", null))
        sesion.alCerrar(red.ultima, 1006, "")
        reentrar()
        sesion.viajarYCazar("pay_fild03@c1") // p. ej. el autopiloto o el pase
        llega(ServidorFalso.cambioDeMapa("pay_fild03.gat"))
        vivo(70_000)
        assertTrue(red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_VIAJAR }.none { Lector(it, 2).cadena(16) == "prt_fild01@c2" })
    }

    @Test
    fun `con el bot apagado por ti, al llegar a un mapa no lo enciende`() {
        entrarHastaElMapa()
        sesion.pausadoPorTi = true
        sesion.viajarYCazar("prt_fild01@c2")
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        assertTrue(ultimaOrden()?.getString("verbo") != "ligar")
        assertTrue("lo apagaste tú" in lineas(), lineas())
        sesion.pausadoPorTi = false
        sesion.encenderBot()
        assertEquals("ligar", ultimaOrden()!!.getString("verbo"))
    }

    @Test
    fun `un atributo que el servidor rechaza no se pide cada segundo`() {
        entrarHastaElMapa()
        val tyr = BuildsDePrueba.deLaComunidad("cavaleiro-tyr")
        sesion.seguirBuild(tyr)
        llega(ServidorFalso.parametro(11, 5), ServidorFalso.estado(20, Atributos(1, 1, 1, 1, 1, 1)))
        pasar(1_000)
        val primera = red.enviados.map { it.second }.last { Lector(it).u16() == Id.CZ_STATUS_CHANGE }
        val tipo = Lector(primera, 2).u16()
        llega(ServidorFalso.atributoSubido(tipo, 0, 1))
        assertTrue("lo dejo 5 min" in lineas(), lineas())
        pasar(10_000)
        val pedidos = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_STATUS_CHANGE }.map { Lector(it, 2).u16() }
        assertEquals(1, pedidos.count { it == tipo }, "volvió a pedir el rechazado: $pedidos")
    }

    @Test
    fun `una habilidad solo cuenta como subida si su nivel sube`() {
        entrarHastaElMapa()
        val tyr = BuildsDePrueba.deLaComunidad("cavaleiro-tyr")
        sesion.seguirBuild(tyr)
        llega(ServidorFalso.habilidades(1 to 0), ServidorFalso.parametro(12, 1))
        pasar(1_000)
        assertEquals(Id.CZ_UPGRADE_SKILLLEVEL, red.idsEnviados().last())
        llega(ServidorFalso.habilidadSubida(1, 0)) // mismo nivel: no subió
        assertTrue(lineas().lines().none { it.startsWith("Build: subí Habilidades Básicas") })
        llega(ServidorFalso.habilidadSubida(1, 1))
        assertTrue(lineas().lines().any { it.startsWith("Build: subí Habilidades Básicas a nivel 1") })
    }

    // ── Praças ──────────────────────────────────────────────────────────────────────────────────

    private val pracasJson = """[{"id":"exp","nome":"Praça de EXP","nivelMinimo":10,"minutosFree":30,"restanteMs":1800000,"motivo":null,
        "faixas":[{"romano":"I","nivelMinimo":10,"aberta":true,"bonusPct":50},{"romano":"II","nivelMinimo":30,"aberta":false,"bonusPct":50}]},
        {"id":"zeny","nome":"Praça de Zeny","nivelMinimo":25,"motivo":"nivel"}]"""

    private fun cacaAcoes(): List<org.json.JSONObject> = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_CACA_ACAO }
        .map { org.json.JSONObject(Lector(it, 4).resto()) }
    private fun menuElegido(): Int? = red.enviados.map { it.second }.lastOrNull { Lector(it).u16() == 184 }?.let { Lector(it, 6).u8() }
    private fun conTexto(id: Int, gid: Long, texto: String): ByteArray {
        val b = texto.toByteArray(Charsets.UTF_8) + 0
        return ServidorFalso.variable(id, Escritor(4 + b.size).u32(gid).crudo(b).bytes())
    }
    private fun dialogo(gid: Long, texto: String) = conTexto(TiendaPaquetes.ZC_SAY_DIALOG, gid, texto)
    private fun menu(gid: Long, opciones: String) = conTexto(TiendaPaquetes.ZC_MENU_LIST, gid, opciones)

    /** Hasta cazando en prt_fild01@c2, con el catálogo (y sus praças) y la conexión estable. */
    private fun cazandoConPracas() {
        entrarHastaElMapa()
        sesion.viajarYCazar("prt_fild01@c2")
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_CATALOGO, """{"parte":1,"partes":1,"fixo":"x","mapas":[],"pracas":$pracasJson}"""))
        assertEquals("exp", sesion.pracas?.firstOrNull { it.libre }?.id)
        vivo(70_000)
    }

    @Test
    fun `va a la Praça de EXP, confirma con la Guardiã, caza adentro y al salir vuelve a su mapa`() {
        cazandoConPracas()
        val exp = sesion.pracas!!.first { it.id == "exp" }
        assertTrue(sesion.irAPraca(exp))
        assertTrue(sesion.enMandado)
        assertEquals("desligar", ultimaOrden()!!.getString("verbo")) // pausa el bot antes de ir
        pasar(9_000)
        assertEquals(org.json.JSONObject().put("acao", "praca").put("praca", "exp").put("passo", "ir").toString(), cacaAcoes().last().toString())
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        assertEquals("chegou", cacaAcoes().last().getString("passo"))
        llega(dialogo(9001, "[Guardiã da Praça]"), menu(9001, "Praça de EXP I:Praça de EXP II:Agora não"))
        assertEquals(1, menuElegido()) // el piso abierto para su nivel
        llega(ServidorFalso.cambioDeMapa("praca_exp01.gat", 50, 50))
        assertEquals(MandadoDePraca.Fase.DENTRO, sesion.pracaActiva!!.fase)
        assertEquals("ligar", ultimaOrden()!!.getString("verbo"))
        pasar(1_000)
        assertTrue(CoordinadorDeGrupo.estaEnPraca("Angelito")) // el grupo no la sigue mientras está adentro
        repeat(3) { llega(ServidorFalso.abate(500L + it, 1002)) }
        vivo(30_000)
        assertTrue(sesion.enMandado) // sigue adentro
        // Se acabó su tiempo: el servidor la saca a la ciudad y vuelve a cazar a su mapa (con su canal).
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        assertTrue(!sesion.enMandado)
        val viaje = red.enviados.map { it.second }.last { Lector(it).u16() == Id.CZ_RAGIDLE_VIAJAR }
        assertEquals("prt_fild01@c2", Lector(viaje, 2).cadena(16))
        assertTrue("3 monstruos" in lineas(), lineas())
        pasar(1_000)
        assertTrue(!CoordinadorDeGrupo.estaEnPraca("Angelito"))
    }

    @Test
    fun `si la Praça de EXP está llena queda en la fila, vuelve a cazar y entra cuando le toca`() {
        cazandoConPracas()
        assertTrue(sesion.irAPraca(sesion.pracas!!.first { it.id == "exp" }))
        pasar(9_000)
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        llega(menu(9001, "Praça de EXP I:Agora não"))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_FILA_DA_PRACA, """{"v":1,"praca":"exp","faixa":1,"posicao":3,"abrir":true}"""))
        assertEquals(1 to 3, sesion.filaDePraca)
        assertTrue(!sesion.enMandado) // en fila no frena nada: vuelve a cazar
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        vivo(70_000)
        val antes = cacaAcoes().size
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_FILA_DA_PRACA, """{"v":1,"praca":"exp","faixa":1,"vez":true,"prazoMs":60000}"""))
        // El turno no entra solo: la app revisa sus reglas (praças encendidas, bot no pausado…) y entra con la config de ahora.
        assertTrue(!sesion.enMandado)
        assertEquals(1, sesion.turnoDePraca?.first)
        assertTrue(sesion.irAPracaConTurno())
        assertTrue(sesion.enMandado)
        assertEquals("exp", sesion.pracaActiva!!.praca.id)
        assertEquals(null, sesion.turnoDePraca)
        pasar(9_000)
        assertEquals("ir", cacaAcoes().drop(antes).last().getString("passo"))
    }

    @Test
    fun `si la Guardiã no ofrece entrar sin ticket, no entra y vuelve a cazar`() {
        cazandoConPracas()
        assertTrue(sesion.irAPraca(sesion.pracas!!.first { it.id == "exp" }))
        pasar(9_000)
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        llega(menu(9001, "Usar um Ticket da Praça de EXP:Agora não"))
        assertEquals(2, menuElegido())
        assertTrue(!sesion.enMandado)
        assertTrue(sesion.pracaActiva!!.fallo!!.contains("sin boleto"), sesion.pracaActiva!!.fallo)
    }

    // ── Las builds de puntos: el espacio de pelea del apoyo puro (v1.244) ──────────────────────────────

    /** El retrato de las builds de puntos: el espacio 1 con los puntos de apoyo de Darilk y el 2 con [segunda] (null = vacío). */
    private fun retratoDeVagas(activa: Int, segunda: String = "null", resultado: String = "", espera: Long = 0): ByteArray {
        val lista = (1..5).joinToString(",") { n ->
            val atr = when (n) { 1 -> "[1,1,12,35,2,1]"; 2 -> segunda; else -> "null" }
            val tipo = when (n) { 1, 2 -> "gratis"; 3 -> "vip"; else -> "paga" }
            """{"vaga":$n,"nome":"Build $n","tipo":"$tipo","ativa":${n == activa},"liberada":${n <= 2},"atributos":$atr}"""
        }
        return ServidorFalso.json(VagasDeAtributos.ZC, """{"v":1,"ativa":$activa,"vip":false,"precoMinor":500,"saldoMinor":0,"esperaRestanteMs":$espera,"vagas":[$lista]""" +
            (if (resultado.isNotEmpty()) ""","resultado":$resultado""" else "") + "}")
    }
    private fun trocaOk(vaga: Int) = """{"acao":"trocar","ok":true,"texto":"Build $vaga aplicada.","vaga":$vaga}"""
    private fun pedidosDeVaga(): List<org.json.JSONObject> = red.enviados.map { it.second }.filter { Lector(it).u16() == VagasDeAtributos.CZ }
        .map { org.json.JSONObject(Lector(it, 4).resto()) }
    private fun subidasDeAtributo(): List<Int> = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_STATUS_CHANGE }.map { Lector(it, 2).u16() }

    /** Como la app con Darilk (Acólito de apoyo puro, v1.244): su build de siempre y el espacio que quiere. */
    private fun apoyoPuro(quiere: Int) {
        sesion.seguirBuild(BuildsDePrueba.deLaComunidad("sacerdote-suporte"))
        sesion.buildDePelea = VagaDePelea.build
        sesion.vagaQueQuiero = quiere
        sesion.porQueLaVaga = if (quiere == VagasDeAtributos.PELEA) "cazo sola para alcanzar al grupo" else "con el grupo"
    }

    @Test
    fun `el apoyo puro que caza sola pasa al espacio de pelea y ahi reparte FUE y DES`() {
        cazandoConPracas()
        apoyoPuro(VagasDeAtributos.PELEA)
        llega(ServidorFalso.parametro(11, 20), ServidorFalso.estado(9, Atributos(1, 1, 12, 35, 2, 1)))
        pasar(2_000)
        assertEquals(listOf("pedir"), pedidosDeVaga().map { it.getString("acao") })
        assertTrue(subidasDeAtributo().isEmpty(), "sin saber en qué espacio está, guarda los puntos")
        assertTrue("hasta saber en qué espacio de las builds de puntos estoy" in lineas(), lineas())
        // En el espacio 1 (el de apoyo): pausa el bot y, fuera de combate, pide el 2.
        llega(retratoDeVagas(1))
        pasar(1_000)
        assertTrue(sesion.enMandado)
        assertEquals("desligar", ultimaOrden()!!.getString("verbo"))
        assertTrue("Builds de puntos: paso al espacio 2 (cazo sola para alcanzar al grupo)" in lineas(), lineas())
        pasar(13_000)
        assertEquals(org.json.JSONObject().put("v", 1).put("acao", "trocar").put("vaga", 2).toString(), pedidosDeVaga().last().toString())
        llega(retratoDeVagas(2, resultado = trocaOk(2), espera = 60_000))
        assertTrue("Builds de puntos: ya estoy en el espacio 2" in lineas(), lineas())
        assertTrue(!sesion.enMandado)
        assertEquals("ligar", ultimaOrden()!!.getString("verbo")) // vuelve a cazar donde estaba
        assertTrue("Ya estoy en prt_fild01@c2" in lineas(), lineas())
        // El espacio 2 vacío deja todos los puntos libres: van a FUE y DES, nunca a INT.
        llega(ServidorFalso.estado(87, Atributos(1, 1, 1, 1, 1, 1)))
        val antes = subidasDeAtributo().size
        pasar(5_000)
        val nuevas = subidasDeAtributo().drop(antes)
        assertTrue(nuevas.isNotEmpty() && nuevas.all { it == 13 || it == 17 }, "subió $nuevas")
        // Si la app deja de manejar sus espacios (por ejemplo, su papel cambió), vuelve al de apoyo: no se queda en el 2 con INT encima.
        sesion.vagaQueQuiero = null; sesion.buildDePelea = null
        llega(ServidorFalso.atributoSubido(nuevas.last(), 1, 2))
        vivo(40_000)
        assertEquals(2, pedidosDeVaga().last().optInt("vaga"), "espera el minuto del juego entre cambios")
        vivo(40_000)
        assertEquals(1, pedidosDeVaga().last().optInt("vaga"))
        assertTrue("ya no cazo con el espacio de pelea: vuelvo a mis atributos de siempre" in lineas(), lineas())
    }

    @Test
    fun `cazando sola con el papel de apoyo y ataque sigue en el espacio de pelea`() {
        cazandoConPracas()
        apoyoPuro(VagasDeAtributos.PELEA)
        // Como la app cada segundo (v1.290): sola, su papel es «apoyo y ataque» y no tiene «Solo apoyo»; es el apoyo por su build. Antes con
        // eso no pedía espacio y al minuto la sesión la devolvía al de apoyo (con INT, cazando sola).
        fun comoLaApp() {
            sesion.vagaQueQuiero = VagaDePelea.quiere(4, VagaDePelea.esApoyo(4, "sacerdote-suporte", soloApoyo = false, rolApoyo = false), sola = true)
            sesion.porQueLaVaga = VagaDePelea.porQue(sesion.vagaQueQuiero, VagaDePelea.Sola.MAPA_CERRADO)
        }
        comoLaApp()
        llega(ServidorFalso.parametro(11, 20), ServidorFalso.estado(9, Atributos(1, 1, 12, 35, 2, 1)))
        pasar(2_000)
        val porque = "cazo sola mientras el mapa del grupo no me abre: con FUE y DES mato mucho más que con INT"
        llega(retratoDeVagas(1))
        assertEquals("Builds de puntos: espacio 1 en uso; paso al 2 ($porque)", sesion.textoDeEspacios)
        pasar(1_000)
        assertTrue("Builds de puntos: paso al espacio 2 ($porque)" in lineas(), lineas())
        pasar(13_000)
        llega(retratoDeVagas(2, resultado = trocaOk(2), espera = 60_000))
        assertTrue("Builds de puntos: ya estoy en el espacio 2" in lineas(), lineas())
        repeat(15) { comoLaApp(); vivo(10_000) }
        assertTrue(pedidosDeVaga().none { it.getString("acao") == "trocar" && it.optInt("vaga") == 1 }, pedidosDeVaga().toString())
        assertTrue("ya no cazo con el espacio de pelea" !in lineas(), lineas())
        // El diagnóstico dice en qué espacio está y por qué (v1.290).
        assertEquals("Builds de puntos: espacio 2 en uso ($porque)", sesion.textoDeEspacios)
        // Sin que la app pida espacio, en el de pelea que puso ella: vuelve al 1.
        sesion.vagaQueQuiero = null
        assertEquals("Builds de puntos: espacio 2 en uso; vuelvo al 1, el de mis atributos de siempre", sesion.textoDeEspacios)
    }

    @Test
    fun `con tus puntos guardados en el espacio 2 o con otro espacio en uso no toca nada`() {
        cazandoConPracas()
        apoyoPuro(VagasDeAtributos.PELEA)
        pasar(2_000)
        llega(retratoDeVagas(1, segunda = "[1,1,20,40,5,1]"))
        llega(ServidorFalso.parametro(11, 20), ServidorFalso.estado(9, Atributos(1, 1, 12, 35, 2, 1)))
        pasar(20_000)
        assertTrue(pedidosDeVaga().none { it.getString("acao") == "trocar" }, pedidosDeVaga().toString())
        assertTrue("el espacio 2 tiene tus puntos guardados (con INT o SUE); los dejo como están" in lineas(), lineas())
        // Los puntos siguen con su build de siempre en el espacio que usa.
        assertTrue(subidasDeAtributo().isNotEmpty())
        llega(retratoDeVagas(3))
        pasar(20_000)
        assertTrue(pedidosDeVaga().none { it.getString("acao") == "trocar" }, pedidosDeVaga().toString())
        assertTrue("no cambio de espacio porque usas el espacio 3" in lineas(), lineas())
    }

    @Test
    fun `a su praca entra con el espacio de pelea, adentro reparte FUE y DES y al salir vuelve al de apoyo`() {
        cazandoConPracas()
        apoyoPuro(VagasDeAtributos.APOYO) // con el grupo
        pasar(2_000)
        llega(retratoDeVagas(1))
        val exp = sesion.pracas!!.first { it.id == "exp" }
        assertTrue(sesion.irAPraca(exp, vagaAdentro = VagasDeAtributos.PELEA))
        assertTrue(sesion.enMandado)
        assertEquals(null, sesion.pracaActiva) // primero el espacio
        assertEquals("desligar", ultimaOrden()!!.getString("verbo"))
        pasar(13_000)
        assertEquals(2, pedidosDeVaga().last().getInt("vaga"))
        llega(retratoDeVagas(2, resultado = trocaOk(2), espera = 60_000))
        assertEquals("exp", sesion.pracaActiva!!.praca.id) // entra apenas el juego confirma
        pasar(9_000)
        assertEquals("ir", cacaAcoes().last().getString("passo"))
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        llega(dialogo(9001, "[Guardiã da Praça]"), menu(9001, "Praça de EXP I:Praça de EXP II:Agora não"))
        llega(ServidorFalso.cambioDeMapa("praca_exp01.gat", 50, 50))
        assertEquals(MandadoDePraca.Fase.DENTRO, sesion.pracaActiva!!.fase)
        // Adentro sube: los puntos van al espacio de pelea (antes esperaban hasta salir).
        llega(ServidorFalso.parametro(11, 21), ServidorFalso.estado(20, Atributos(1, 1, 1, 1, 1, 1)))
        val antes = subidasDeAtributo().size
        pasar(2_000)
        val nuevas = subidasDeAtributo().drop(antes)
        assertTrue(nuevas.isNotEmpty() && nuevas.all { it == 13 || it == 17 }, "subió $nuevas")
        vivo(60_000)
        assertTrue(pedidosDeVaga().none { it.optInt("vaga") == 1 }, "adentro no cambia de espacio")
        // Se acabó su tiempo: vuelve a su mapa y ahí, al espacio de apoyo.
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        vivo(20_000)
        assertEquals(1, pedidosDeVaga().last().optInt("vaga"))
        assertTrue("Builds de puntos: paso al espacio 1 (con el grupo)" in lineas(), lineas())
    }

    @Test
    fun `sin poder cambiar de espacio ahora, no entra a la praca`() {
        cazandoConPracas()
        apoyoPuro(VagasDeAtributos.APOYO)
        val exp = sesion.pracas!!.first { it.id == "exp" }
        assertTrue(!sesion.irAPraca(exp, vagaAdentro = VagasDeAtributos.PELEA), "sin el retrato todavía")
        pasar(2_000)
        llega(retratoDeVagas(1, espera = 30_000))
        assertTrue(!sesion.irAPraca(exp, vagaAdentro = VagasDeAtributos.PELEA), "con la espera del juego")
        llega(retratoDeVagas(1, segunda = "[1,1,20,40,5,1]"))
        assertTrue(!sesion.irAPraca(exp, vagaAdentro = VagasDeAtributos.PELEA), "con tus puntos en el 2")
        assertTrue(!sesion.enMandado)
        // Ya en el espacio de pelea, entra directo.
        llega(retratoDeVagas(2))
        assertTrue(sesion.irAPraca(exp, vagaAdentro = VagasDeAtributos.PELEA))
        assertEquals("exp", sesion.pracaActiva!!.praca.id)
    }

    // ── v1.246: el viaje durante el cambio de espacio y el espacio de pelea sin que la app lo pida ──────────────────

    private fun viajesA(mapa: String): Int = red.enviados.map { it.second }.count { Lector(it).u16() == Id.CZ_RAGIDLE_VIAJAR && Lector(it, 2).cadena(16) == mapa }

    @Test
    fun `un viaje pedido durante el cambio de espacio sale al terminar y no vuelve al mapa de antes`() {
        cazandoConPracas()
        apoyoPuro(VagasDeAtributos.PELEA)
        pasar(2_000)
        llega(retratoDeVagas(1))
        assertTrue(sesion.cambiandoDeEspacio, "lo va a hacer ahí mismo")
        pasar(1_000)
        assertTrue(sesion.enMandado && sesion.cambiandoDeEspacio)
        val pedidosAntes = red.idsEnviados().count { it == Id.CZ_RAGIDLE_PEDIR_MONSTROS }
        sesion.viajarYCazar("pay_fild01") // tu botón, el piloto, el líder
        sesion.viajarYCazar("pay_fild01")
        assertEquals(pedidosAntes, red.idsEnviados().count { it == Id.CZ_RAGIDLE_PEDIR_MONSTROS }, "no sale a mitad del cambio")
        assertEquals("desligar", ultimaOrden()!!.getString("verbo"), "el bot sigue apagado para cambiar")
        assertEquals(1, Regex("viajo a pay_fild01 apenas termine").findAll(lineas()).count(), lineas())
        pasar(13_000)
        llega(retratoDeVagas(2, resultado = trocaOk(2), espera = 60_000))
        assertTrue(!sesion.enMandado && !sesion.cambiandoDeEspacio)
        pasar(5_000)
        assertEquals(1, viajesA("pay_fild01"))
        assertTrue("Ya estoy en prt_fild01" !in lineas(), "no vuelve al mapa de antes")
        llega(ServidorFalso.cambioDeMapa("pay_fild01.gat"))
        assertEquals("ligar", ultimaOrden()!!.getString("verbo"))
    }

    @Test
    fun `con el cambio para entrar a la praca, un viaje no se toma y entra igual`() {
        cazandoConPracas()
        apoyoPuro(VagasDeAtributos.APOYO)
        pasar(2_000)
        llega(retratoDeVagas(1))
        assertTrue(!sesion.cambiandoDeEspacio, "ya está en el que quiere")
        assertTrue(sesion.irAPraca(sesion.pracas!!.first { it.id == "exp" }, vagaAdentro = VagasDeAtributos.PELEA))
        sesion.viajarYCazar("pay_fild01")
        assertTrue("No viajo a pay_fild01: estoy pasando al espacio de pelea para entrar a la plaza" in lineas(), lineas())
        pasar(13_000)
        llega(retratoDeVagas(2, resultado = trocaOk(2), espera = 60_000))
        assertEquals("exp", sesion.pracaActiva!!.praca.id)
        pasar(9_000)
        assertEquals(0, viajesA("pay_fild01"))
    }

    @Test
    fun `sin que la app pida un espacio, en el de pelea no reparte la build de apoyo y al minuto vuelve al de apoyo`() {
        cazandoConPracas()
        llega(ServidorFalso.fijo(0x01d7, Escritor(13).u32(gid).u8(0).u32(8).u32(0).bytes())) // ya es Sacerdote
        // Como recién abierta la app (o con su papel cambiado): su build de siempre, la de apoyo, y ningún espacio pedido.
        sesion.seguirBuild(BuildsDePrueba.deLaComunidad("sacerdote-suporte"))
        llega(ServidorFalso.parametro(11, 20), ServidorFalso.estado(9, Atributos(33, 1, 1, 1, 16, 1)))
        pasar(2_000)
        assertEquals(listOf("pedir"), pedidosDeVaga().map { it.getString("acao") }, "pide el retrato aunque la app no pida un espacio")
        assertTrue(subidasDeAtributo().isEmpty(), "sin saber en qué espacio está, guarda los puntos")
        llega(retratoDeVagas(2, segunda = "[33,1,1,1,16,1]"))
        pasar(20_000)
        assertTrue(subidasDeAtributo().isEmpty(), "en el espacio de pelea no reparte la de apoyo: le pondría INT y dejaría de servir")
        assertTrue(pedidosDeVaga().none { it.getString("acao") == "trocar" }, "el primer minuto espera a que la app diga qué quiere")
        vivo(70_000)
        assertEquals(1, pedidosDeVaga().last().optInt("vaga"), lineas())
        assertTrue("ya no cazo con el espacio de pelea: vuelvo a mis atributos de siempre" in lineas(), lineas())
        llega(retratoDeVagas(1, resultado = trocaOk(1)), ServidorFalso.estado(9, Atributos(1, 1, 12, 35, 2, 1)))
        pasar(5_000)
        assertTrue(subidasDeAtributo().isNotEmpty(), "en el de apoyo reparte la build de siempre")
    }

    @Test
    fun `la app que pide el espacio de pelea a tiempo no lo pierde`() {
        cazandoConPracas()
        llega(ServidorFalso.fijo(0x01d7, Escritor(13).u32(gid).u8(0).u32(8).u32(0).bytes()))
        sesion.seguirBuild(BuildsDePrueba.deLaComunidad("sacerdote-suporte"))
        pasar(2_000)
        llega(retratoDeVagas(2, segunda = "[33,1,1,1,16,1]"))
        pasar(10_000)
        apoyoPuro(VagasDeAtributos.PELEA) // la app ya dijo que caza sola
        vivo(70_000)
        assertTrue(pedidosDeVaga().none { it.getString("acao") == "trocar" }, pedidosDeVaga().toString())
        assertTrue(!sesion.cambiandoDeEspacio)
    }

    @Test
    fun `fuera de la linea del Acolito no pide el retrato ni guarda los puntos`() {
        cazandoConPracas() // Aprendiz T
        sesion.seguirBuild(BuildsDePrueba.deLaComunidad("sacerdote-suporte"))
        llega(ServidorFalso.parametro(11, 20), ServidorFalso.estado(9, Atributos(1, 1, 12, 35, 2, 1)))
        pasar(5_000)
        assertTrue(pedidosDeVaga().isEmpty(), pedidosDeVaga().toString())
        assertTrue(subidasDeAtributo().isNotEmpty())
    }
}
