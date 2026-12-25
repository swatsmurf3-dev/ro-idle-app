package roidle.nucleo

import org.junit.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * «Ver en vivo» (v1.348): la pantalla del juego mira la conexión de la app por un espejo ([Espejo]); la conexión sigue siendo de la
 * app y de la pantalla al servidor no pasa nada. Para darle el flujo desde el principio, la sesión vuelve a entrar al mapa
 * ([Sesion.reentrar]) como el juego al recargar la página.
 */
class VerEnVivoV348Test {
    private val tabla = TablaDeTamanos.delRecurso()
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, tabla) { eventos += it }
    private var reloj = 1_000_000L

    private val aid = 2000001L
    private val gid = 150001L

    /** La pantalla del juego de mentira: anota lo que le llega por cada canal y cuándo le piden cargarse de nuevo. */
    private class PantallaFalsa : Espejo.Pantalla {
        val recibido = ArrayList<Pair<Int, ByteArray>>()
        val recargas = ArrayList<String>()
        override fun entregar(canal: Int, datos: ByteArray) { recibido += canal to datos }
        override fun recargar(motivo: String) { recargas += motivo }
    }

    /** Quien mira la conexión y anota lo que ve (con nombre: una clase anónima dentro de una prueba con acentos no compila en todos lados). */
    private class TestigoQueAnota(val visto: MutableList<String>) : TestigoDeRed {
        override fun abierta(conexion: Int, paso: Paso) { visto += "abre $conexion ${paso.name}" }
        override fun recibido(conexion: Int, datos: ByteArray) { visto += "llega $conexion ${datos.size}" }
        override fun cerrada(conexion: Int) { visto += "cierra $conexion" }
    }

    /** Quien mira y falla. */
    private class TestigoRoto : TestigoDeRed {
        override fun abierta(conexion: Int, paso: Paso) = Unit
        override fun recibido(conexion: Int, datos: ByteArray): Unit = error("espejo roto")
        override fun cerrada(conexion: Int) = Unit
    }

    private val pantalla = PantallaFalsa()
    private val espejo = Espejo(tabla, pantalla) { reloj }

    private fun pasar(ms: Long) {
        val fin = reloj + ms
        while (reloj < fin) {
            reloj += 1000
            sesion.tic(reloj)
            espejo.tic()
        }
    }

    /** Pasa el tiempo con el servidor mandando algo cada 10 s (si no, la sesión da la conexión por muerta). */
    private fun pasarCazando(ms: Long) {
        val fin = reloj + ms
        while (reloj < fin) { pasar(minOf(10_000, fin - reloj)); llega(ServidorFalso.pingLive()) }
    }

    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })

    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto }

    private val entradaDePersonajes get() = Escritor(4).u32(aid).bytes()
    private val lista get() = ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Angelito", 12, 4001, "prontera"))

    private fun cuenta() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
    }

    /** El servidor de personajes, desde que abre la conexión hasta que asigna el mapa. */
    private fun personajes(mapa: String = "prontera") {
        assertEquals("wss://ws.roclassicidle.com.br/127.0.0.1:6121", red.abiertas.last())
        sesion.alAbrir(red.ultima)
        llega(entradaDePersonajes, ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(lista, ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, mapa, "127.0.0.1", 5121))
        assertEquals(Paso.MAPA, sesion.paso)
    }

    /** El servidor de mapa acepta la entrada y manda [despues] en el mismo bloque. */
    private fun mapa(vararg despues: ByteArray) {
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3(), *despues)
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    private fun entrarHastaElMapa() { cuenta(); personajes(); mapa() }

    private fun paginaEntra(canal: Int = 1) = espejo.delCanal(canal, Armar.chEnter(aid, 1, 0, 22, 1))
    private fun paginaElige(canal: Int = 1) = espejo.delCanal(canal, Armar.chSelectChar(0))
    private fun paginaAlMapa(canal: Int = 2) = espejo.delCanal(canal, Armar.czEnter2(aid, gid, 1, 0, 1))
    private fun paginaCargo(canal: Int = 2) = espejo.delCanal(canal, Armar.czNotifyActorInit())

    /** La página entra de punta a punta con lo que el espejo ya tiene para darle. */
    private fun paginaHastaElMapa(personajes: Int = 1, mapa: Int = 2) {
        paginaEntra(personajes); paginaElige(personajes); paginaAlMapa(mapa); paginaCargo(mapa)
    }

    private fun mensajes(canal: Int) = pantalla.recibido.filter { it.first == canal }.map { it.second }

    /** Lo que el cliente leería de un canal: los ids de los paquetes en orden (-1 = los 4 bytes del AID). */
    private fun leidos(canal: Int, dePersonajes: Boolean = false): List<Int> {
        val f = Fragmentador(tabla).also { if (dePersonajes) it.esperarCrudo(4) }
        return mensajes(canal).flatMap { d ->
            f.alimentar(d).map {
                when (it) {
                    is Fragmento.Paquete -> it.id
                    is Fragmento.Crudo -> -1
                    is Fragmento.ExtensionJson -> it.id
                    is Fragmento.Desconocido -> it.id
                }
            }
        }
    }

    private val nivel get() = ServidorFalso.parametro(11, 50)
    private val zeny get() = ServidorFalso.parametro(20, 777)

    // ── La reentrada de la sesión ────────────────────────────────────────────────────────────────

    @Test
    fun `la reentrada suelta el mapa sin avisar y vuelve por el servidor de personajes con la misma sesión`() {
        entrarHastaElMapa()
        val delMapa = red.ultima
        val abiertasAntes = red.abiertas.size

        assertNull(sesion.reentrar())
        assertEquals(Paso.ESPERANDO, sesion.paso)
        assertTrue(delMapa in red.cerradas)
        // Sin avisar que sale (como al recargar la página del juego): así el servidor deja retomar la sesión de la cuenta.
        assertFalse(Id.CZ_REQ_DISCONNECT in red.idsEnviados(delMapa))
        assertEquals(abiertasAntes, red.abiertas.size)

        pasar(1000)
        assertEquals(abiertasAntes, red.abiertas.size, "espera 2 s a que el servidor registre la salida")
        pasar(2000)
        // Directo al servidor de personajes: ni la cuenta ni la fila.
        assertEquals("wss://ws.roclassicidle.com.br/127.0.0.1:6121", red.abiertas.last())
        assertEquals(Paso.PERSONAJES, sesion.paso)
        sesion.alAbrir(red.ultima)
        val entrada = Lector(red.ultimoEnviado())
        assertEquals(Id.CH_ENTER, entrada.u16())
        assertEquals(aid, entrada.u32())
        assertEquals(99L, entrada.u32(), "la misma sesión de la cuenta")

        llega(entradaDePersonajes, lista, ServidorFalso.estadoDelPin(0, aid))
        assertEquals(Id.CH_SELECT_CHAR, Lector(red.ultimoEnviado()).u16())
        llega(ServidorFalso.mapaAsignado(gid, "prontera", "127.0.0.1", 5121))
        mapa()
        assertTrue(lineas().contains("Ver en vivo: vuelvo a entrar al mapa"))
        assertFalse(lineas().contains("Reintento en"), "no es una caída")
    }

    @Test
    fun `la reentrada no cuenta como un intento fallido`() {
        entrarHastaElMapa()
        assertNull(sesion.reentrar())
        pasar(3000); personajes(); mapa()
        // Una caída de verdad después: la primera espera, no la segunda.
        sesion.alCerrar(red.ultima, 1006, "")
        assertTrue(lineas().contains("Reintento en 5 s (intento 1)."), lineas().lines().takeLast(3).joinToString("\n"))
    }

    @Test
    fun `si el servidor de personajes no acepta la sesión, entra con la cuenta como en cualquier reconexión`() {
        entrarHastaElMapa()
        assertNull(sesion.reentrar())
        pasar(3000)
        sesion.alAbrir(red.ultima)
        llega(entradaDePersonajes, ServidorFalso.fijo(Id.HC_REFUSE_ENTER, byteArrayOf(0)))
        assertEquals(Paso.ESPERANDO, sesion.paso)
        assertTrue(lineas().contains("El servidor de personajes rechazó la entrada"))
        pasar(6000)
        assertEquals("wss://ws.roclassicidle.com.br/127.0.0.1:6900", red.abiertas.last())
        assertEquals(Paso.CUENTA, sesion.paso)
        sesion.alAbrir(red.ultima)
        assertEquals(Id.CA_LOGIN, Lector(red.ultimoEnviado()).u16())
    }

    @Test
    fun `una reentrada que el servidor corta con un no de los que no se reintentan no deja la sesión detenida - entra con la cuenta`() {
        entrarHastaElMapa()
        assertNull(sesion.reentrar())
        pasar(3000)
        sesion.alAbrir(red.ultima)
        llega(entradaDePersonajes, lista, ServidorFalso.estadoDelPin(0, aid))
        // El servidor no deja entrar con el personaje (todavía lo tiene en el mapa, por ejemplo): en una entrada normal no se reintenta.
        llega(ServidorFalso.fijo(Id.HC_REFUSE_SELECTCHAR, byteArrayOf(0)))
        assertEquals(Paso.ESPERANDO, sesion.paso)
        assertTrue(eventos.none { it is Evento.Detenida })
        assertTrue(lineas().contains("Ver en vivo: la reentrada no resultó; entro con la cuenta, como en cualquier reconexión."))
        pasar(6000)
        assertEquals("wss://ws.roclassicidle.com.br/127.0.0.1:6900", red.abiertas.last())
        assertEquals(Paso.CUENTA, sesion.paso)
        sesion.alAbrir(red.ultima)
        assertEquals(Id.CA_LOGIN, Lector(red.ultimoEnviado()).u16())
        // Esa entrada, la de siempre, es la que dice si hay un problema de verdad: el mismo no ahí sí la detiene.
        llega(ServidorFalso.loginAceptado3(aid, 123, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(entradaDePersonajes, lista, ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.fijo(Id.HC_REFUSE_SELECTCHAR, byteArrayOf(0)))
        assertEquals(Paso.DETENIDO, sesion.paso)
    }

    @Test
    fun `si en plena reentrada el servidor dice que entraron desde otro lugar, no se da por jugada a mano - entra con la cuenta`() {
        entrarHastaElMapa()
        assertNull(sesion.reentrar())
        pasar(3000)
        sesion.alAbrir(red.ultima)
        llega(entradaDePersonajes, ServidorFalso.expulsion(2))
        assertEquals(Paso.ESPERANDO, sesion.paso)
        assertFalse(sesion.expulsadaDesdeOtroLugar)
        assertTrue(eventos.none { it is Evento.Detenida })
        // Ni el aviso de que alguien entró con la cuenta: puede ser por la conexión que la app acaba de soltar.
        assertTrue(eventos.none { it is Evento.AlertaDeCuenta })
        pasar(6000)
        assertEquals(Paso.CUENTA, sesion.paso)
        // Ya adentro otra vez, lo de siempre: si entran desde otro lugar, la app la deja para jugarla a mano y avisa.
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 123, 1, "127.0.0.1", 6121))
        personajes(); mapa()
        llega(ServidorFalso.expulsion(2))
        assertEquals(Paso.DETENIDO, sesion.paso)
        assertTrue(sesion.expulsadaDesdeOtroLugar)
        assertEquals(1, eventos.count { it is Evento.AlertaDeCuenta })
    }

    @Test
    fun `si en plena reentrada la desconecta un administrador, se queda detenida y avisa como siempre - no vuelve a entrar sola`() {
        entrarHastaElMapa()
        assertNull(sesion.reentrar())
        pasar(3000)
        sesion.alAbrir(red.ultima)
        val abiertas = red.abiertas.size
        llega(entradaDePersonajes, ServidorFalso.expulsion(15))
        assertEquals(Paso.DETENIDO, sesion.paso)
        assertEquals(1, eventos.count { it is Evento.AlertaDeCuenta })
        assertFalse(lineas().contains("la reentrada no resultó"))
        pasar(60_000)
        assertEquals(abiertas, red.abiertas.size)
    }

    @Test
    fun `una reentrada que resultó no cambia lo que pasa después - un no de los que no se reintentan detiene como siempre`() {
        entrarHastaElMapa()
        assertNull(sesion.reentrar())
        pasar(3000); personajes(); mapa()
        llega(ServidorFalso.expulsion(2))
        assertEquals(Paso.DETENIDO, sesion.paso)
        assertTrue(sesion.expulsadaDesdeOtroLugar)
        assertFalse(lineas().contains("la reentrada no resultó"))
    }

    @Test
    fun `no reentra con algo a medias ni fuera del mapa`() {
        assertEquals("todavía no está en el mapa", sesion.reentrar())
        cuenta()
        assertEquals("todavía no está en el mapa", sesion.reentrar())
        personajes(); mapa()
        val abiertas = red.abiertas.size
        val cerradas = red.cerradas.size
        sesion.viajarYCazar("pay_fild07", null)
        assertEquals("está viajando", sesion.reentrar())
        assertEquals(Paso.CAZANDO, sesion.paso)
        assertEquals(abiertas, red.abiertas.size)
        assertEquals(cerradas, red.cerradas.size)
    }

    @Test
    fun `detenida a mitad de una reentrada, la próxima entrada es con la cuenta`() {
        entrarHastaElMapa()
        assertNull(sesion.reentrar())
        sesion.detener("Detenida por ti.")
        assertEquals(Paso.DETENIDO, sesion.paso)
        val abiertas = red.abiertas.size
        pasar(5000)
        assertEquals(abiertas, red.abiertas.size, "detenida no vuelve sola")
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        assertEquals("wss://ws.roclassicidle.com.br/127.0.0.1:6900", red.abiertas.last())
    }

    @Test
    fun `quien mira ve cada conexión que abre la sesión, lo que le llega y cuándo la suelta`() {
        val visto = ArrayList<String>()
        sesion.testigo = TestigoQueAnota(visto)
        cuenta()
        sesion.alAbrir(red.ultima)
        llega(entradaDePersonajes, lista, ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "prontera", "127.0.0.1", 5121))
        mapa()
        val largoDeLaLista = 4 + lista.size + ServidorFalso.estadoDelPin(0, aid).size
        assertEquals(
            listOf(
                "abre 1 CUENTA", "llega 1 ${ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121).size}", "cierra 1",
                "abre 2 PERSONAJES", "llega 2 $largoDeLaLista", "llega 2 156",
                // La de personajes sigue abierta hasta que el mapa acepta, como en el cliente.
                "abre 3 MAPA", "llega 3 14", "cierra 2",
            ),
            visto,
        )
        sesion.alCerrar(red.ultima, 1006, "")
        assertEquals("cierra 3", visto.last())
    }

    @Test
    fun `un error de quien mira no toca la conexión - se lo suelta y la sesión sigue`() {
        cuenta(); personajes()
        sesion.testigo = TestigoRoto()
        mapa()
        assertEquals(Paso.CAZANDO, sesion.paso)
        assertNull(sesion.testigo)
        assertTrue(lineas().contains("Ver en vivo: falló el espejo de la conexión"))
    }

    // ── El espejo ────────────────────────────────────────────────────────────────────────────────

    @Test
    fun `la pantalla llega con la sesión ya cazando - pide la reentrada y recibe todo desde el principio, a su ritmo`() {
        entrarHastaElMapa()
        llega(nivel)
        sesion.testigo = espejo
        llega(zeny) // lo que llega con la época ya avanzada no le sirve a nadie: no se guarda
        assertEquals(Espejo.Fase.SIN_PAGINA, espejo.fase)
        assertFalse(espejo.necesitaReentrada)

        paginaEntra()
        assertTrue(espejo.necesitaReentrada)
        assertEquals(Espejo.Fase.ESPERANDO_LA_ENTRADA, espejo.fase)
        assertTrue(pantalla.recibido.isEmpty())

        assertNull(sesion.reentrar())
        assertTrue(pantalla.recargas.isEmpty(), "la página espera: nadie la estaba atendiendo todavía")
        pasar(3000)
        assertFalse(espejo.necesitaReentrada, "con la entrada en curso no se pide otra")
        personajes()
        // Hasta que el mapa acepte no se le da nada: una entrada rechazada no debe llegarle a la página.
        assertTrue(pantalla.recibido.isEmpty())
        mapa(nivel, zeny)

        // El servidor de personajes, menos el mapa asignado: eso espera a que la página elija al personaje.
        assertEquals(listOf(-1, Id.HC_ACCEPT_ENTER_NEO_UNION_HEADER, Id.HC_CHARLIST_NOTIFY, Id.HC_ACCEPT_ENTER_NEO_UNION_LIST, Id.HC_SECOND_PASSWD_LOGIN), leidos(1, dePersonajes = true))
        assertEquals(Espejo.Fase.ENTRANDO, espejo.fase)
        paginaElige()
        assertEquals(Id.HC_NOTIFY_ZONESVR2, leidos(1, dePersonajes = true).last())
        assertEquals(Espejo.Fase.CARGANDO_EL_MAPA, espejo.fase)

        // El mapa: primero solo la entrada aceptada; lo demás, cuando la página avisa que ya cargó.
        assertTrue(mensajes(2).isEmpty())
        paginaAlMapa()
        assertEquals(listOf(Id.ZC_ACCEPT_ENTER3), leidos(2))
        paginaCargo()
        assertEquals(listOf(Id.ZC_ACCEPT_ENTER3, Id.ZC_PAR_CHANGE, Id.ZC_PAR_CHANGE), leidos(2))
        assertEquals(Espejo.Fase.EN_VIVO, espejo.fase)

        // Ya en vivo: cada bloque del servidor, tal cual, en cuanto llega.
        val bloque = ServidorFalso.abate(gid, 1002) + nivel
        llega(bloque)
        assertContentEquals(bloque, mensajes(2).last())
        assertTrue(pantalla.recargas.isEmpty())
    }

    @Test
    fun `de la pantalla al servidor no pasa nada`() {
        sesion.testigo = espejo; cuenta(); personajes(); mapa()
        paginaHastaElMapa()
        assertEquals(Espejo.Fase.EN_VIVO, espejo.fase)
        val enviados = red.enviados.size
        // Lo que el cliente manda solo o al tocar algo: caminar, el latido, el bot del juego, salir.
        espejo.delCanal(2, Escritor(5).u16(0x035f).u8(1).u8(2).u8(3).bytes())
        espejo.delCanal(2, Armar.czRequestTime2(1500))
        espejo.delCanal(2, Armar.czBot("ligar", 7, null))
        espejo.delCanal(2, Armar.czSalir())
        espejo.delCanal(2, Armar.czPingLive())
        espejo.delCanal(1, Armar.czPing(aid))
        assertEquals(enviados, red.enviados.size)
        assertTrue(pantalla.recargas.isEmpty())
    }

    @Test
    fun `al cambiar de mapa espera a que la pantalla cargue antes de seguir`() {
        sesion.testigo = espejo; cuenta(); personajes(); mapa()
        paginaHastaElMapa()
        val antes = mensajes(2).size
        llega(nivel, ServidorFalso.cambioDeMapa("pay_fild07"), zeny, ServidorFalso.abate(gid, 1002))
        // Hasta el cambio de mapa, en un mensaje; lo del mapa nuevo espera.
        assertEquals(antes + 1, mensajes(2).size)
        assertContentEquals(nivel + ServidorFalso.cambioDeMapa("pay_fild07"), mensajes(2).last())
        llega(nivel)
        assertEquals(antes + 1, mensajes(2).size)
        // El «ya cargué» de antes no vale por adelantado: cuenta el que llega después del cambio.
        paginaCargo()
        assertEquals(antes + 3, mensajes(2).size)
        assertContentEquals(zeny + ServidorFalso.abate(gid, 1002), mensajes(2)[antes + 1])
        assertContentEquals(nivel, mensajes(2)[antes + 2])
        // Dos cambios seguidos: uno por vez.
        llega(ServidorFalso.cambioDeMapa("moc_fild01"), zeny, ServidorFalso.cambioDeMapa("prontera"), nivel)
        assertEquals(antes + 4, mensajes(2).size)
        paginaCargo()
        assertEquals(antes + 5, mensajes(2).size)
        assertContentEquals(zeny + ServidorFalso.cambioDeMapa("prontera"), mensajes(2).last())
        paginaCargo()
        assertContentEquals(nivel, mensajes(2).last())
    }

    @Test
    fun `al cambiar de servidor de mapa la pantalla sigue por su conexión nueva`() {
        sesion.testigo = espejo; cuenta(); personajes(); mapa()
        paginaHastaElMapa()
        val delMapa = red.ultima
        llega(nivel, ServidorFalso.cambioDeServidor("moc_fild01", "127.0.0.1", 5122), zeny)
        assertTrue(red.ultima != delMapa, "la sesión abre el servidor nuevo")
        assertEquals(Id.ZC_NPCACK_SERVERMOVE2, leidos(2).last(), "lo que seguía por la conexión vieja no cuenta")
        mapa(zeny)
        // La página todavía no abrió su conexión nueva: espera.
        assertTrue(mensajes(3).isEmpty())
        paginaAlMapa(3)
        assertEquals(listOf(Id.ZC_ACCEPT_ENTER3), leidos(3))
        // El cliente cierra la vieja al entrar a la nueva: no es un corte.
        espejo.canalCerrado(2)
        paginaCargo(3)
        assertEquals(listOf(Id.ZC_ACCEPT_ENTER3, Id.ZC_PAR_CHANGE), leidos(3))
        llega(nivel)
        assertContentEquals(nivel, mensajes(3).last())
        assertTrue(pantalla.recargas.isEmpty())
        assertEquals(Espejo.Fase.EN_VIVO, espejo.fase)
    }

    @Test
    fun `los paquetes llegan enteros a la pantalla aunque el servidor los mande partidos`() {
        sesion.testigo = espejo; cuenta(); personajes(); mapa()
        paginaHastaElMapa()
        val antes = mensajes(2).size
        val a = nivel; val b = zeny
        sesion.alRecibir(red.ultima, a + b.copyOfRange(0, 3))
        assertEquals(antes + 1, mensajes(2).size)
        assertContentEquals(a, mensajes(2).last(), "la mitad de un paquete espera a la otra")
        sesion.alRecibir(red.ultima, b.copyOfRange(3, b.size) + a)
        assertContentEquals(b + a, mensajes(2).last())
        // Un cambio de mapa partido en dos: la espera se arma cuando llega entero.
        val c = ServidorFalso.cambioDeMapa("pay_fild07")
        sesion.alRecibir(red.ultima, c.copyOfRange(0, 10))
        sesion.alRecibir(red.ultima, c.copyOfRange(10, c.size) + b)
        assertContentEquals(c, mensajes(2).last())
        paginaCargo()
        assertContentEquals(b, mensajes(2).last())
    }

    @Test
    fun `lo que la app no conoce pasa igual - un paquete propio del juego y uno desconocido`() {
        sesion.testigo = espejo; cuenta(); personajes(); mapa()
        paginaHastaElMapa()
        val propio = ServidorFalso.json(0x10f0, """{"tipo":"algo-nuevo","n":1}""")
        llega(nivel, propio, zeny)
        assertContentEquals(nivel + propio + zeny, mensajes(2).last())
        // Un id sin tamaño conocido: como el cliente, se lleva el resto del bloque. A la página le llega el bloque como vino.
        val raro = byteArrayOf(0xee.toByte(), 0x7e, 1, 2, 3, 4, 5)
        llega(nivel, raro)
        assertContentEquals(nivel + raro, mensajes(2).last())
        llega(zeny)
        assertContentEquals(zeny, mensajes(2).last())
    }

    @Test
    fun `el latido de la pantalla lo contesta el espejo con la hora del servidor`() {
        sesion.testigo = espejo; cuenta(); personajes(); mapa()
        paginaHastaElMapa()
        llega(ServidorFalso.fijo(Id.ZC_NOTIFY_TIME, Escritor(4).u32(500_000).bytes()))
        pasarCazando(20_000)
        val antes = mensajes(2).size
        espejo.delCanal(2, Armar.czRequestTime2(1500))
        assertEquals(antes + 1, mensajes(2).size)
        val r = Lector(mensajes(2).last())
        assertEquals(Id.ZC_NOTIFY_TIME, r.u16())
        assertEquals(520_000L, r.u32(), "la última hora que mandó el servidor más lo que pasó")
        // También mientras carga un mapa (si no, el cliente corta su conexión por silencio).
        llega(ServidorFalso.cambioDeMapa("pay_fild07"), nivel)
        val cargando = mensajes(2).size
        espejo.delCanal(2, Armar.czRequestTime2(2500))
        assertEquals(cargando + 1, mensajes(2).size)
        assertEquals(Id.ZC_NOTIFY_TIME, Lector(mensajes(2).last()).u16())
    }

    @Test
    fun `una entrada recién hecha se le da entera a la pantalla sin reentrar`() {
        sesion.testigo = espejo
        entrarHastaElMapa()
        llega(nivel)
        pasarCazando(10_000)
        llega(zeny)
        paginaEntra()
        assertFalse(espejo.necesitaReentrada)
        paginaElige(); paginaAlMapa(); paginaCargo()
        assertEquals(listOf(Id.ZC_ACCEPT_ENTER3, Id.ZC_PAR_CHANGE, Id.ZC_PING_LIVE, Id.ZC_PAR_CHANGE), leidos(2))
        assertEquals(Espejo.Fase.EN_VIVO, espejo.fase)
    }

    @Test
    fun `una entrada vieja ya no se guarda - la pantalla necesita la reentrada`() {
        sesion.testigo = espejo
        entrarHastaElMapa()
        pasarCazando(Espejo.VIGENCIA_MS + 10_000)
        paginaEntra()
        assertTrue(espejo.necesitaReentrada)
        assertTrue(pantalla.recibido.isEmpty())
    }

    @Test
    fun `la página tarda en cargarse más que la app en reconectarse - alcanza la entrada nueva sin otra reentrada`() {
        sesion.testigo = espejo
        entrarHastaElMapa()
        llega(nivel)
        // Un minuto después de que la app entró (una página lenta en un teléfono lento): todavía se le da entera.
        pasarCazando(60_000)
        llega(zeny)
        paginaEntra()
        assertFalse(espejo.necesitaReentrada)
        paginaElige(); paginaAlMapa(); paginaCargo()
        assertEquals(Id.ZC_ACCEPT_ENTER3, leidos(2).first())
        assertEquals(Id.ZC_PAR_CHANGE, leidos(2).last())
        assertEquals(Espejo.Fase.EN_VIVO, espejo.fase)
    }

    @Test
    fun `la pantalla se carga de nuevo - lo que ya leyó no se repite y hace falta otra entrada`() {
        sesion.testigo = espejo; cuenta(); personajes(); mapa()
        paginaHastaElMapa()
        espejo.paginaNueva()
        assertEquals(Espejo.Fase.SIN_PAGINA, espejo.fase)
        paginaEntra(5)
        assertTrue(espejo.necesitaReentrada)
        assertNull(sesion.reentrar())
        pasar(3000); personajes(); mapa(nivel)
        paginaElige(5); paginaAlMapa(6); paginaCargo(6)
        assertEquals(listOf(Id.ZC_ACCEPT_ENTER3, Id.ZC_PAR_CHANGE), leidos(6))
        assertTrue(pantalla.recargas.isEmpty())
    }

    @Test
    fun `la app pierde la conexión mirando - la pantalla se carga de nuevo y sigue con la entrada nueva de la app`() {
        sesion.testigo = espejo; cuenta(); personajes(); mapa()
        paginaHastaElMapa()
        sesion.alCerrar(red.ultima, 1006, "")
        assertEquals(1, pantalla.recargas.size)
        assertTrue(pantalla.recargas.single().contains("perdió la conexión"))
        // La página nueva llega antes de que la app vuelva: espera; no hay a quién pedirle una reentrada.
        espejo.paginaNueva()
        paginaEntra(5)
        assertEquals("todavía no está en el mapa", sesion.reentrar())
        pasar(6000)
        assertEquals(Paso.CUENTA, sesion.paso)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 123, 1, "127.0.0.1", 6121))
        personajes()
        assertFalse(espejo.necesitaReentrada)
        mapa(zeny)
        paginaElige(5); paginaAlMapa(6); paginaCargo(6)
        assertEquals(listOf(Id.ZC_ACCEPT_ENTER3, Id.ZC_PAR_CHANGE), leidos(6))
        assertEquals(1, pantalla.recargas.size)
        assertEquals(Espejo.Fase.EN_VIVO, espejo.fase)
    }

    @Test
    fun `una reentrada rechazada no le llega a la pantalla - recibe la entrada con la cuenta que sigue`() {
        entrarHastaElMapa()
        sesion.testigo = espejo
        paginaEntra()
        assertNull(sesion.reentrar())
        pasar(3000)
        sesion.alAbrir(red.ultima)
        llega(entradaDePersonajes, ServidorFalso.fijo(Id.HC_REFUSE_ENTER, byteArrayOf(0)))
        assertTrue(pantalla.recibido.isEmpty())
        assertTrue(pantalla.recargas.isEmpty())
        pasar(6000)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 123, 1, "127.0.0.1", 6121))
        personajes(); mapa()
        paginaElige(); paginaAlMapa(); paginaCargo()
        assertFalse(Id.HC_REFUSE_ENTER in leidos(1, dePersonajes = true))
        assertEquals(Id.HC_NOTIFY_ZONESVR2, leidos(1, dePersonajes = true).last())
        assertEquals(Espejo.Fase.EN_VIVO, espejo.fase)
    }

    @Test
    fun `la reconexión propia del cliente no tiene quién la reciba - la pantalla se carga de nuevo`() {
        sesion.testigo = espejo; cuenta(); personajes(); mapa()
        paginaHastaElMapa()
        // El cliente da su conexión por muerta y abre otra directo al mapa (su «volta»).
        paginaAlMapa(7)
        assertEquals(1, pantalla.recargas.size)
        assertEquals(Espejo.Fase.SIN_PAGINA, espejo.fase)
        // Y si pide la cuenta (quedó en la ventana de entrada), también.
        espejo.delCanal(8, Armar.caLogin("x", "y", 1, 22))
        assertEquals(2, pantalla.recargas.size)
    }

    @Test
    fun `la pantalla que cierra su conexión con el mapa se carga de nuevo`() {
        sesion.testigo = espejo; cuenta(); personajes(); mapa()
        paginaHastaElMapa()
        // La de personajes la cierra siempre al entrar al mapa: no pasa nada.
        espejo.canalCerrado(1)
        assertTrue(pantalla.recargas.isEmpty())
        espejo.canalCerrado(2)
        assertEquals(1, pantalla.recargas.size)
    }

    @Test
    fun `una pantalla que no termina de cargar el mapa no deja crecer la cola - se carga de nuevo`() {
        sesion.testigo = espejo; cuenta(); personajes(); mapa()
        paginaEntra(); paginaElige(); paginaAlMapa()
        // Nunca avisa que cargó.
        pasarCazando(Espejo.TRABADA_MAX_MS - 20_000)
        assertTrue(pantalla.recargas.isEmpty())
        pasarCazando(30_000)
        assertEquals(1, pantalla.recargas.size)
        assertTrue(pantalla.recargas.single().contains("no terminó de cargar el mapa"))
        assertEquals(Espejo.Fase.SIN_PAGINA, espejo.fase)
    }

    @Test
    fun `una pantalla que se queda atrás con mucho en cola se carga de nuevo`() {
        sesion.testigo = espejo; cuenta(); personajes(); mapa()
        paginaEntra(); paginaElige(); paginaAlMapa()
        val grande = ServidorFalso.json(0x10f0, "{\"t\":\"" + "x".repeat(60_000) + "\"}")
        var mandado = 0
        while (mandado <= Espejo.TOPE_MIRANDO && pantalla.recargas.isEmpty()) { llega(grande); mandado += grande.size }
        assertEquals(1, pantalla.recargas.size)
        assertTrue(pantalla.recargas.single().contains("se quedó atrás"))
    }

    @Test
    fun `sin pantalla, lo grabado de una entrada no crece sin fin`() {
        sesion.testigo = espejo
        entrarHastaElMapa()
        val grande = ServidorFalso.json(0x10f0, "{\"t\":\"" + "x".repeat(60_000) + "\"}")
        repeat(Espejo.TOPE_SIN_MIRAR / grande.size + 2) { llega(grande) }
        assertFalse(espejo.resumen().contains("KB en cola"), espejo.resumen())
        paginaEntra()
        assertTrue(espejo.necesitaReentrada)
    }

    @Test
    fun `dejar de mirar olvida lo grabado y la sesión sigue igual`() {
        sesion.testigo = espejo; cuenta(); personajes(); mapa()
        paginaHastaElMapa()
        sesion.testigo = null
        espejo.olvidar("se cerró la pantalla")
        val antes = pantalla.recibido.size
        llega(nivel)
        assertEquals(antes, pantalla.recibido.size)
        assertEquals(Paso.CAZANDO, sesion.paso)
        assertNotNull(sesion.retomada(reloj))
    }

    // ── Quién mira y el puente con la página ───────────────────────────────────────────────────────────

    /** La pantalla de la app de mentira: anota lo que el puente le pide. */
    private class VistaFalsa : PuenteEnVivo.Vista {
        val alMarco = ArrayList<Pair<Any, String>>()
        val guiones = ArrayList<String>()
        val recargas = ArrayList<String>()
        val estados = ArrayList<Pair<String, Boolean>>()
        val finales = ArrayList<String>()
        override fun alMarco(marco: Any, texto: String) { alMarco += marco to texto }
        override fun preparar(guion: String) { guiones += guion }
        override fun recargar(motivo: String) { recargas += motivo }
        override fun estado(texto: String, enVivo: Boolean) { estados += texto to enVivo }
        override fun terminar(motivo: String) { finales += motivo }
        fun para(marco: Any) = alMarco.filter { it.first === marco }.map { it.second }
    }

    private val vista = VistaFalsa()
    private var mirada: Mirada? = null
    private val bitacora = ArrayList<String>()
    private var soltado = false
    /** La sesión que hoy lleva al personaje (la caza la cambia al reacomodar las cuentas). */
    private var deAhora: Sesion? = sesion
    private val puente: PuenteEnVivo = PuenteEnVivo(vista) { p, f ->
        val m = mirada?.takeIf { it.pantalla === p } ?: return@PuenteEnVivo false
        f(m.espejo); atender(); true
    }
    private val marco = Any()

    private fun mirar() { mirada = Mirada(-1, puente, tabla) { reloj }; atender() }
    private fun atender(): Boolean = mirada?.atender(deAhora, "Angelito", soltado) { bitacora += it } ?: false

    /** Pasa el tiempo como en la caza: cada segundo el reloj de la sesión y el de quien mira. */
    private fun pasarMirando(ms: Long) {
        val fin = reloj + ms
        while (reloj < fin) { reloj += 1000; deAhora?.tic(reloj); atender() }
    }

    private fun b64(d: ByteArray) = java.util.Base64.getEncoder().encodeToString(d)
    private fun pagina(texto: String, de: Any = marco) = puente.deLaPagina(de, texto)
    private fun paginaManda(id: String, datos: ByteArray, de: Any = marco) = pagina("s|$id|${b64(datos)}", de)
    /** Los ids de los paquetes que la página recibió por su canal [id] (-1 = los 4 bytes del AID). */
    private fun recibidos(id: String, dePersonajes: Boolean = false): List<Int> {
        val f = Fragmentador(tabla).also { if (dePersonajes) it.esperarCrudo(4) }
        return vista.alMarco.map { it.second }.filter { it.startsWith("d|$id|") }.flatMap { t ->
            f.alimentar(java.util.Base64.getDecoder().decode(t.substringAfterLast('|'))).map {
                when (it) { is Fragmento.Paquete -> it.id; is Fragmento.Crudo -> -1; is Fragmento.ExtensionJson -> it.id; is Fragmento.Desconocido -> it.id }
            }
        }
    }

    private val URL_PERSONAJES = "wss://ws.roclassicidle.com.br/127.0.0.1:6121"
    private val URL_MAPA = "wss://ws.roclassicidle.com.br/127.0.0.1:5121"

    @Test
    fun `la página arranca con la cuenta y el personaje, sin la contraseña ni el código de la sesión`() {
        assertNull(EnVivo.paraLaPagina(sesion), "sin haber entrado no hay con qué")
        entrarHastaElMapa()
        val a = org.json.JSONObject(EnVivo.paraLaPagina(sesion)!!)
        assertEquals(aid, a.getLong("AID"))
        assertEquals(gid, a.getLong("gid"))
        assertEquals(6121, a.getJSONObject("servidorDeChar").getInt("port"))
        // El cliente pide un código que sea un número distinto de 0; el de verdad (99) no va, ni la ficha de la web.
        assertEquals(1, a.getInt("AuthCode"))
        assertEquals("", a.getString("WebToken"))
        assertFalse(a.has("guardadaEm"), "la hora la pone la página al cargar")
        val guion = PaginaEnVivo.guion(a.toString())
        assertTrue(guion.contains("\"AID\":$aid"))
        // Cambia el WebSocket de la ventana (y no deja volver a poner el de verdad) y habla con el objeto de la app.
        assertTrue(guion.contains("Object.defineProperty(win, 'WebSocket'"))
        assertTrue(guion.contains("configurable: false"))
        assertTrue(guion.contains("'${PaginaEnVivo.OBJETO}'"))
        assertFalse(guion.contains("/*RETOMADA*/null"))
        assertFalse(guion.contains("secreta"))
        assertFalse(guion.contains("angel_M"))
        // Lo que no sea un objeto JSON no entra al guion.
        assertTrue(runCatching { PaginaEnVivo.guion("alert(1)") }.isFailure)
        assertTrue(runCatching { PaginaEnVivo.guion("1});alert(1);({") }.isFailure)
    }

    @Test
    fun `la app vuelve a entrar con la cuenta - el arranque de la página es el mismo y no se prepara de nuevo`() {
        entrarHastaElMapa()
        mirar()
        assertEquals(1, vista.guiones.size)
        val antes = EnVivo.paraLaPagina(sesion)!!
        assertEquals(0, org.json.JSONObject(antes).getJSONObject("servidorDeChar").getInt("usercount"))
        // Se cae la conexión y la app entra otra vez con la cuenta: otro código de sesión y otra cantidad de gente en línea.
        sesion.alCerrar(red.ultima, 1006, "")
        pasarMirando(6000)
        assertEquals(Paso.CUENTA, sesion.paso)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 4321, 1, "127.0.0.1", 6121, enLinea = 987))
        personajes(); mapa()
        pasarMirando(2000)
        assertTrue(lineas().contains("(987 en línea)"), lineas().lines().takeLast(12).joinToString("\n"))
        assertEquals(antes, EnVivo.paraLaPagina(sesion))
        assertEquals(1, vista.guiones.size)
    }

    @Test
    fun `de punta a punta - la página abre sus canales, la app reentra y le llega el juego desde el principio`() {
        entrarHastaElMapa()
        mirar()
        // Antes que nada, la página se prepara con su arranque y se carga.
        assertEquals(1, vista.guiones.size)
        assertEquals("Cargando el juego…" to false, vista.estados.last())
        puente.cargaNueva()
        val enviadosAntes = red.enviados.size
        val abiertasAntes = red.abiertas.size

        // La página abre su conexión con el servidor de personajes: se la atiende la app, no internet.
        pagina("o|a-1|$URL_PERSONAJES")
        assertEquals(listOf("o|a-1"), vista.para(marco))
        assertEquals(abiertasAntes, red.abiertas.size)
        // Se presenta: hace falta que la sesión vuelva a entrar al mapa, y se pide en el momento.
        paginaManda("a-1", Armar.chEnter(aid, 1, 0, 22, 1))
        assertEquals(Paso.ESPERANDO, sesion.paso)
        assertTrue(vista.estados.last().first.startsWith("La app vuelve a entrar al mapa con Angelito"))
        pasarMirando(3000)
        assertEquals(Paso.PERSONAJES, sesion.paso)
        assertEquals("La app está entrando al mapa con Angelito…" to false, vista.estados.last())
        personajes(); mapa(nivel, zeny)
        assertEquals(listOf(-1, Id.HC_ACCEPT_ENTER_NEO_UNION_HEADER, Id.HC_CHARLIST_NOTIFY, Id.HC_ACCEPT_ENTER_NEO_UNION_LIST, Id.HC_SECOND_PASSWD_LOGIN), recibidos("a-1", dePersonajes = true))
        atender()
        assertEquals("Entrando con Angelito…" to false, vista.estados.last())

        paginaManda("a-1", Armar.chSelectChar(0))
        assertEquals(Id.HC_NOTIFY_ZONESVR2, recibidos("a-1", dePersonajes = true).last())
        assertEquals("Cargando el mapa…" to false, vista.estados.last())
        pagina("o|a-2|$URL_MAPA")
        paginaManda("a-2", Armar.czEnter2(aid, gid, 1, 0, 1))
        pagina("c|a-1") // el cliente suelta la de personajes al entrar al mapa
        assertEquals(listOf(Id.ZC_ACCEPT_ENTER3), recibidos("a-2"))
        paginaManda("a-2", Armar.czNotifyActorInit())
        assertEquals(listOf(Id.ZC_ACCEPT_ENTER3, Id.ZC_PAR_CHANGE, Id.ZC_PAR_CHANGE), recibidos("a-2"))
        assertEquals("" to true, vista.estados.last())

        // En vivo: lo que le llega a la app le llega a la página.
        llega(ServidorFalso.abate(gid, 1002))
        assertEquals(Id.ZC_RAGIDLE_ABATE, recibidos("a-2").last())
        // Y nada de lo que hace la página sale hacia el servidor: ni apagar el bot, ni salir, ni su latido.
        val enviados = red.enviados.size
        paginaManda("a-2", Armar.czBot("desligar", 3, null))
        paginaManda("a-2", Armar.czSalir())
        paginaManda("a-2", Armar.czRequestTime2(1500))
        assertEquals(enviados, red.enviados.size)
        assertTrue(enviados > enviadosAntes, "lo que sí mandó la app: su propia reentrada")
        assertFalse(red.enviados.drop(enviadosAntes).any { Lector(it.second).u16() == Id.CZ_REQ_DISCONNECT })
        // El latido de la página lo contestó la app.
        assertEquals(Id.ZC_NOTIFY_TIME, recibidos("a-2").last())
        assertTrue(vista.recargas.isEmpty())
        assertTrue(vista.finales.isEmpty())
        assertEquals(listOf("Ver en vivo: la pantalla del juego ya está en el mapa con Angelito."), bitacora)
        // Para el diagnóstico: en qué va y lo último que mandó la página (sin su latido).
        val resumen = mirada!!.espejo.resumen()
        assertTrue(resumen.startsWith("en vivo · 0 KB en cola"), resumen)
        assertTrue(resumen.endsWith("0x%04x 0x%04x".format(Id.CZ_RAGIDLE_BOT_ACAO, Id.CZ_REQ_DISCONNECT)), resumen)
    }

    @Test
    fun `si el juego no elige solo al personaje - a los 12 s la pantalla pide elegirlo en la lista`() {
        entrarHastaElMapa()
        mirar(); puente.cargaNueva()
        pagina("o|a-1|$URL_PERSONAJES"); paginaManda("a-1", Armar.chEnter(aid, 1, 0, 22, 1))
        pasarMirando(3000); personajes(); mapa()
        atender()
        assertEquals("Entrando con Angelito…" to false, vista.estados.last())
        assertTrue(mirada!!.espejo.resumen().contains("espera a que la pantalla elija al personaje"), mirada!!.espejo.resumen())
        pasarMirando(EnVivo.ELEGIR_MS + 2000)
        assertEquals("El juego espera en su lista de personajes: toca aquí y elige a Angelito." to false, vista.estados.last())
        // Lo elige: sigue como siempre.
        paginaManda("a-1", Armar.chSelectChar(0))
        assertEquals("Cargando el mapa…" to false, vista.estados.last())
    }

    @Test
    fun `con el personaje a medias de algo no se le corta - la pantalla espera y lo dice`() {
        entrarHastaElMapa()
        mirar(); puente.cargaNueva()
        sesion.viajarYCazar("pay_fild07", null)
        val cerradas = red.cerradas.size
        pagina("o|a-1|$URL_PERSONAJES")
        paginaManda("a-1", Armar.chEnter(aid, 1, 0, 22, 1))
        assertEquals(Paso.CAZANDO, sesion.paso)
        assertEquals(cerradas, red.cerradas.size)
        assertEquals("Angelito está viajando: el juego en vivo empieza apenas termine, sin cortarle nada." to false, vista.estados.last())
        // Llega a su mapa: ahora sí.
        llega(ServidorFalso.cambioDeMapa("pay_fild07"))
        pasarMirando(8000)
        assertTrue(red.cerradas.size > cerradas, lineas().lines().takeLast(4).joinToString("\n"))
        assertTrue(lineas().contains("Ver en vivo: vuelvo a entrar al mapa"))
    }

    @Test
    fun `si la pantalla no llega a engancharse no se insiste - cinco reentradas en diez minutos y se cierra`() {
        entrarHastaElMapa()
        mirar(); puente.cargaNueva()
        var reentradas = 0
        repeat(EnVivo.MAX_REENTRADAS + 2) { vuelta ->
            if (vista.finales.isNotEmpty()) return@repeat
            // La página se carga, se presenta y vuelve a quedar en nada (como si se colgara antes de leer la entrada).
            puente.cargaNueva()
            pagina("o|v$vuelta-1|$URL_PERSONAJES")
            paginaManda("v$vuelta-1", Armar.chEnter(aid, 1, 0, 22, 1))
            pasarMirando(EnVivo.ENTRE_REENTRADAS_MS + 2000)
            if (sesion.paso != Paso.CAZANDO) { reentradas++; personajes(); mapa() }
            paginaManda("v$vuelta-1", Armar.chSelectChar(0))
        }
        assertEquals(EnVivo.MAX_REENTRADAS, reentradas)
        assertEquals(1, vista.finales.size)
        assertTrue(vista.finales.single().startsWith("No pude mostrar el juego en vivo"), vista.finales.single())
        assertNull(sesion.testigo, "la sesión queda como estaba")
        assertEquals(Paso.CAZANDO, sesion.paso)
        assertTrue(bitacora.single().startsWith("Ver en vivo: No pude mostrar el juego en vivo"))
        assertFalse(atender())
    }

    @Test
    fun `entre dos reentradas se espera`() {
        entrarHastaElMapa()
        mirar(); puente.cargaNueva()
        pagina("o|a-1|$URL_PERSONAJES"); paginaManda("a-1", Armar.chEnter(aid, 1, 0, 22, 1))
        pasarMirando(3000); personajes(); mapa()
        // La página se carga de nuevo enseguida: su entrada ya la leyó la carga anterior.
        puente.cargaNueva()
        pagina("o|b-1|$URL_PERSONAJES"); paginaManda("b-1", Armar.chEnter(aid, 1, 0, 22, 1))
        assertEquals(Paso.CAZANDO, sesion.paso, "todavía no")
        assertEquals("Preparando el juego en vivo…" to false, vista.estados.last())
        val cerradas = red.cerradas.size
        pasarMirando(EnVivo.ENTRE_REENTRADAS_MS - 5000)
        assertEquals(cerradas, red.cerradas.size)
        pasarMirando(6000)
        assertEquals(cerradas + 1, red.cerradas.size, "pasados los 20 s, la segunda")
        assertTrue(sesion.paso != Paso.CAZANDO)
    }

    @Test
    fun `la app arma otra sesión para el personaje - el espejo pasa a la nueva y la página se carga de nuevo`() {
        entrarHastaElMapa()
        mirar(); puente.cargaNueva()
        pagina("o|a-1|$URL_PERSONAJES"); paginaManda("a-1", Armar.chEnter(aid, 1, 0, 22, 1))
        pasarMirando(3000); personajes(); mapa()
        paginaManda("a-1", Armar.chSelectChar(0)); pagina("o|a-2|$URL_MAPA")
        paginaManda("a-2", Armar.czEnter2(aid, gid, 1, 0, 1)); paginaManda("a-2", Armar.czNotifyActorInit())
        assertEquals("" to true, vista.estados.last())

        // La caza reacomoda: otra sesión (otra conexión) para el mismo personaje.
        val red2 = RedFalsa()
        val otra = Sesion(red2, tabla) { }
        otra.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        deAhora = otra
        atender()
        assertNull(sesion.testigo)
        assertTrue(otra.testigo === mirada!!.espejo)
        assertEquals(1, vista.recargas.size)
        assertTrue(vista.recargas.single().contains("armó de nuevo la conexión de Angelito"))
        assertEquals("Cargando el juego…" to false, vista.estados.last())
        // La página se carga y se presenta: espera a que la sesión nueva entre, sin pedirle nada.
        puente.cargaNueva()
        pagina("o|b-1|$URL_PERSONAJES"); paginaManda("b-1", Armar.chEnter(aid, 1, 0, 22, 1))
        assertEquals("La app está entrando al juego con Angelito…" to false, vista.estados.last())
        assertEquals(Paso.CUENTA, otra.paso)
        // El mismo personaje: la página no necesita otro arranque.
        assertEquals(1, vista.guiones.size)
    }

    @Test
    fun `sin sesión que mirar - si la app soltó al personaje se cierra ya, si no espera un minuto`() {
        entrarHastaElMapa()
        mirar()
        deAhora = null
        atender()
        assertEquals("La app todavía no está conectada con Angelito…" to false, vista.estados.last())
        assertNull(sesion.testigo)
        pasarMirando(EnVivo.SIN_SESION_MS - 2000)
        assertTrue(vista.finales.isEmpty())
        pasarMirando(4000)
        assertEquals(listOf("La app ya no lleva a Angelito: no hay conexión que mirar."), vista.finales)

        // Otra vez, pero soltado para jugarlo a mano: se cierra en el momento.
        vista.finales.clear()
        deAhora = sesion
        mirar()
        soltado = true; deAhora = null
        assertFalse(atender())
        assertEquals(listOf("La app soltó a Angelito para jugarlo a mano."), vista.finales)
    }

    @Test
    fun `la sesión detenida no se mira - y al dejar de mirar la sesión queda sin espejo`() {
        entrarHastaElMapa()
        mirar()
        assertTrue(sesion.testigo === mirada!!.espejo)
        mirada!!.soltar()
        assertNull(sesion.testigo)
        assertFalse(atender())
        assertTrue(vista.finales.isEmpty(), "quien cerró la pantalla no necesita que se lo digan")
        // Detenida por ti con la pantalla abierta: no hay conexión; pasado el minuto se cierra.
        mirar()
        sesion.detener("Detenida por ti.")
        pasarMirando(EnVivo.SIN_SESION_MS + 2000)
        assertEquals(1, vista.finales.size)
    }

    @Test
    fun `si el espejo falla la sesión lo suelta y la pantalla se cierra diciéndolo`() {
        entrarHastaElMapa()
        mirar()
        // La sesión lo suelta (como cuando quien mira lanza un error).
        sesion.testigo = null
        assertFalse(atender())
        assertEquals(1, vista.finales.size)
        assertTrue(vista.finales.single().startsWith("El espejo de la conexión falló"))
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    @Test
    fun `el puente solo atiende las conexiones del juego y nada raro de la página`() {
        entrarHastaElMapa()
        mirar(); puente.cargaNueva()
        // Otra cosa que no es la conexión con el servidor del juego: no se abre (ni aquí ni en internet).
        pagina("o|x-1|wss://otro.ejemplo.com/chat")
        assertEquals(listOf("c|x-1|1006"), vista.para(marco))
        pagina("o|x-2|https://ws.roclassicidle.com.br/127.0.0.1:6121")
        assertEquals("c|x-2|1006", vista.para(marco).last())
        assertEquals(0, puente.abiertos)
        // Un id raro, un canal que nadie abrió, base64 roto, mensajes vacíos o desconocidos: se ignoran.
        pagina("o|<script>|$URL_PERSONAJES")
        paginaManda("nadie", Armar.chEnter(aid, 1, 0, 22, 1))
        pagina("o|a-1|$URL_PERSONAJES")
        pagina("s|a-1|%%%no-es-base64%%%")
        pagina("s|a-1|")
        pagina("z|a-1|hola")
        pagina("")
        assertEquals(Espejo.Fase.SIN_PAGINA, mirada!!.espejo.fase)
        assertEquals(1, puente.abiertos)
        // El mismo id dos veces no abre dos canales (la página insiste si no le llegó la respuesta: se le contesta otra vez).
        pagina("o|a-1|$URL_PERSONAJES")
        assertEquals("o|a-1", vista.para(marco).last())
        assertEquals(1, puente.abiertos)
        // Con la forma del puente del juego (ip:puerto), aunque cambie de dominio.
        assertTrue(PuenteEnVivo.delJuego("wss://puente.otro-dominio.net/10.0.0.5:6121"))
        assertFalse(PuenteEnVivo.delJuego("wss://puente.otro-dominio.net/chat"))
        assertFalse(PuenteEnVivo.delJuego("javascript:alert(1)"))
        assertFalse(PuenteEnVivo.delJuego(""))
    }

    @Test
    fun `cada marco de la página recibe lo de sus canales - y una carga nueva olvida los de antes`() {
        entrarHastaElMapa()
        mirar(); puente.cargaNueva()
        val otroMarco = Any()
        pagina("o|a-1|$URL_PERSONAJES")
        paginaManda("a-1", Armar.chEnter(aid, 1, 0, 22, 1))
        pasarMirando(3000); personajes(); mapa()
        assertTrue(vista.para(marco).any { it.startsWith("d|a-1|") })
        assertTrue(vista.para(otroMarco).isEmpty())

        // La página se carga de nuevo: lo que quede llegando de la carga anterior no cuenta.
        puente.cargaNueva()
        assertEquals(Espejo.Fase.SIN_PAGINA, mirada!!.espejo.fase)
        val antes = vista.alMarco.size
        paginaManda("a-1", Armar.chSelectChar(0))
        pagina("c|a-1")
        assertEquals(antes, vista.alMarco.size)
        assertEquals(Espejo.Fase.SIN_PAGINA, mirada!!.espejo.fase)
        // El marco nuevo abre los suyos.
        pagina("o|b-1|$URL_PERSONAJES", otroMarco)
        assertEquals(listOf("o|b-1"), vista.para(otroMarco))
    }

    @Test
    fun `la página insiste con un canal por otro marco - la app le contesta por ese y lo demás le llega ahí`() {
        entrarHastaElMapa()
        mirar(); puente.cargaNueva()
        // El juego corre en un marco de la página; por el objeto de ese marco no le llegó la respuesta e insiste por el de arriba.
        val delMarco = Any()
        val deArriba = Any()
        pagina("o|a-1|$URL_PERSONAJES", delMarco)
        pagina("o|a-1|$URL_PERSONAJES", deArriba)
        assertEquals(listOf("o|a-1"), vista.para(delMarco))
        assertEquals(listOf("o|a-1"), vista.para(deArriba))
        assertEquals(1, puente.abiertos, "es el mismo canal")
        paginaManda("a-1", Armar.chEnter(aid, 1, 0, 22, 1), deArriba)
        pasarMirando(3000); personajes(); mapa()
        assertTrue(vista.para(deArriba).any { it.startsWith("d|a-1|") })
        assertEquals(1, vista.para(delMarco).size, "por el marco que no contestaba no va nada más")
    }

    @Test
    fun `con el cupo de canales lleno se olvida el más viejo - los de la página de ahora son los últimos`() {
        entrarHastaElMapa()
        mirar(); puente.cargaNueva()
        // Una página que se recarga sola deja sus canales sin cerrar.
        for (n in 1..PuenteEnVivo.MAX_CANALES) pagina("o|v-$n|$URL_PERSONAJES")
        assertEquals(PuenteEnVivo.MAX_CANALES, puente.abiertos)
        pagina("o|n-1|$URL_PERSONAJES")
        assertEquals("o|n-1", vista.para(marco).last())
        // El más viejo ya no existe: lo que mande por él no llega al espejo.
        paginaManda("v-1", Armar.chEnter(aid, 1, 0, 22, 1))
        assertEquals(Espejo.Fase.SIN_PAGINA, mirada!!.espejo.fase)
        assertEquals(Paso.CAZANDO, sesion.paso)
        // El nuevo sí: la página se presenta por él y la app vuelve a entrar al mapa.
        paginaManda("n-1", Armar.chEnter(aid, 1, 0, 22, 1))
        assertEquals(Paso.ESPERANDO, sesion.paso)
    }

    @Test
    fun `lo que la página dice de cómo quedó enganchada va al diagnóstico - poco, corto y sin nada raro`() {
        entrarHastaElMapa()
        mirar(); puente.cargaNueva()
        assertEquals("", puente.diagnostico())
        pagina("i|el juego en su marco")
        pagina("i|el juego en su marco")
        pagina("i|<script>alert('x')</script> · https://ejemplo.com/?a=1")
        pagina("i|")
        pagina("i|" + "a".repeat(500))
        assertEquals("el juego en su marco, scriptalertxscript  httpsejemplocoma1, " + "a".repeat(PuenteEnVivo.MAX_DICHO), puente.diagnostico())
        for (n in 1..20) pagina("i|cosa $n")
        assertEquals(PuenteEnVivo.MAX_DICHOS, puente.diagnostico().split(", ").size)
        // Nada de esto toca al espejo ni a la pantalla.
        assertEquals(Espejo.Fase.SIN_PAGINA, mirada!!.espejo.fase)
        assertTrue(vista.alMarco.isEmpty())
        assertTrue(vista.recargas.isEmpty())
        // Es de la carga de ahora: con otra carga empieza de cero.
        puente.cargaNueva()
        assertEquals("", puente.diagnostico())
    }

    @Test
    fun `el juego vuelve a su ventana de entrada - la página se carga de nuevo`() {
        entrarHastaElMapa()
        mirar(); puente.cargaNueva()
        pagina("v|login")
        assertEquals(listOf("el juego volvió a su ventana de entrada"), vista.recargas)
        pagina("v|otra-cosa")
        assertEquals(1, vista.recargas.size)
    }
}
