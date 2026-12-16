package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * La creación del personaje en una cuenta recién hecha (v1.260). En el teléfono se quedaba en «Creando personaje» y nunca lo pedía:
 * la lista llega vacía y, sin el estado del PIN, la app no daba la lista por leída (contaba desde el primer personaje, y no hay).
 */
class CrearPersonajeV260Test {
    private val tabla = TablaDeTamanos.delRecurso()
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, tabla) { eventos += it }
    private var reloj = 1_000_000L

    private val aid = 2000001L

    private fun pasar(ms: Long) {
        val fin = reloj + ms
        while (reloj < fin) {
            reloj += 1000
            sesion.tic(reloj)
        }
    }

    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })

    private fun cabecera(total: Int = 9): ByteArray =
        ServidorFalso.variable(Id.HC_ACCEPT_ENTER_NEO_UNION_HEADER, Escritor(25).u8(total).u8(0).u8(0).u8(0).u8(0).cadena("", 20).bytes())

    /** La lista entera de una vez (HC_ACCEPT_ENTER_NEO_UNION, 0x006b), como la manda el juego al entrar. */
    private fun listaEntera(vararg bloques: ByteArray, total: Int = 9): ByteArray =
        ServidorFalso.variable(Id.HC_ACCEPT_ENTER_NEO_UNION,
            Escritor(23).u8(total).u8(0).u8(0).u8(0).u32(0).u32(0).u32(0).cadena("", 7).bytes() + bloques.fold(ByteArray(0)) { a, b -> a + b })

    /** Una página con el número nuevo (HC_ACCEPT_ENTER_NEO_UNION_LIST2, 0x0b72): el cliente la lee igual que la de antes. */
    private fun paginaNueva(vararg bloques: ByteArray): ByteArray =
        ServidorFalso.variable(Id.HC_ACCEPT_ENTER_NEO_UNION_LIST2, bloques.fold(ByteArray(0)) { a, b -> a + b })

    private fun creado(bloque: ByteArray) = ServidorFalso.fijo(Id.HC_ACCEPT_MAKECHAR, bloque)

    private fun creaciones() = eventos.filterIsInstance<Evento.Creacion>()

    private fun pasos() = eventos.filterIsInstance<Evento.Creando>().map { it.paso }

    /** Hasta el servidor de personajes con [cuenta]; lo que manda ese servidor, lo pone cada prueba. */
    private fun entrar(cuenta: Cuenta) {
        sesion.iniciar(cuenta, ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes())
    }

    private fun pedidos(): List<Lector> =
        red.enviados.filter { Lector(it.second).u16() == Id.CH_MAKE_CHAR3 }.map { Lector(it.second).also { r -> r.u16() } }

    @Test
    fun `en una cuenta nueva sin el estado del PIN lo crea igual`() {
        entrar(Cuenta("tomas_san4513", "secreta", "", crear = NuevoPersonaje("Wynlavain")))
        // Como el juego: la cabecera, la lista entera (vacía: la cuenta es nueva) y el aviso de páginas. El PIN no llega.
        llega(cabecera(), listaEntera(), ServidorFalso.paginas(1))
        llega(paginaNueva())
        pasar(2_000)
        assertTrue(pedidos().isEmpty(), "espera un poco por si llega el PIN")
        pasar(2_000)
        val p = pedidos().single()
        assertEquals("Wynlavain", p.cadena(24))
        assertEquals(0, p.u8(), "en el primer espacio")
        llega(creado(ServidorFalso.bloquePersonaje(150101, 0, "Wynlavain", 1, 0, "new_1-1")))
        val c = creaciones().single()
        assertTrue(c.ok)
        assertEquals("Wynlavain", c.nombre)
        assertEquals(0, c.ranura)
        assertFalse(c.yaEstaba)
        assertEquals(Paso.DETENIDO, sesion.paso)
    }

    @Test
    fun `con el estado del PIN lo crea enseguida`() {
        entrar(Cuenta("tomas_san4513", "secreta", "", crear = NuevoPersonaje("Wynlavain")))
        llega(cabecera(), listaEntera(), ServidorFalso.paginas(1), ServidorFalso.estadoDelPin(0, aid))
        assertEquals(1, pedidos().size)
    }

    @Test
    fun `solo con la entrada aceptada, a los 5 s de silencio lo crea`() {
        entrar(Cuenta("tomas_san4513", "secreta", "", crear = NuevoPersonaje("Wynlavain")))
        llega(cabecera())
        pasar(4_000)
        assertTrue(pedidos().isEmpty())
        pasar(2_000)
        assertEquals(0, pedidos().single().let { it.cadena(24); it.u8() })
    }

    @Test
    fun `las páginas con el número nuevo cuentan como las de antes`() {
        entrar(Cuenta("angel_M", "secreta", "", crear = NuevoPersonaje("Bruma")))
        llega(cabecera(), ServidorFalso.paginas(1))
        llega(paginaNueva(ServidorFalso.bloquePersonaje(150001, 0, "Arkan", 40, 7, "prontera")), ServidorFalso.estadoDelPin(0, aid))
        val p = pedidos().single()
        assertEquals("Bruma", p.cadena(24))
        assertEquals(1, p.u8(), "Arkan está en el primero")
    }

    @Test
    fun `al conectar, la principal elige su personaje de las páginas nuevas`() {
        entrar(Cuenta("angel_M", "secreta", "Arkan"))
        llega(cabecera(), ServidorFalso.paginas(1))
        llega(paginaNueva(ServidorFalso.bloquePersonaje(150001, 0, "Arkan", 40, 7, "prontera")), ServidorFalso.estadoDelPin(0, aid))
        assertEquals(Id.CH_SELECT_CHAR, Lector(red.ultimoEnviado()).u16())
    }

    @Test
    fun `si el personaje ya está en la cuenta es el suyo y no lo vuelve a pedir`() {
        // La vez anterior el juego lo creó y la respuesta no llegó: al volver a probar, ya está.
        entrar(Cuenta("tomas_san4513", "secreta", "", crear = NuevoPersonaje("wynlavain")))
        llega(cabecera(), listaEntera(ServidorFalso.bloquePersonaje(150101, 0, "Wynlavain", 1, 0, "new_1-1")), ServidorFalso.estadoDelPin(0, aid))
        assertTrue(pedidos().isEmpty())
        val c = creaciones().single()
        assertTrue(c.ok)
        assertTrue(c.yaEstaba)
        assertEquals("Wynlavain", c.nombre)
        assertEquals(0, c.ranura)
    }

    @Test
    fun `dice en qué paso va`() {
        entrar(Cuenta("tomas_san4513", "secreta", "", crear = NuevoPersonaje("Wynlavain")))
        llega(cabecera(), listaEntera(), ServidorFalso.paginas(1), ServidorFalso.estadoDelPin(0, aid))
        assertEquals("Pidiendo al juego que cree a Wynlavain (espacio 1 de 9)", pasos().last())
        pasar(20_000)
        assertEquals("El juego no contestó en 20 s: miro si ya está en la lista", pasos().last())
    }

    @Test
    fun `la fila de entrada dice el lugar mientras espera`() {
        sesion.iniciar(Cuenta("tomas_san4513", "secreta", "", crear = NuevoPersonaje("Wynlavain")), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.fila(3, 12, 90))
        assertTrue(pasos().last().startsWith("En la fila de entrada: lugar 3 de 12"), pasos().toString())
    }

    @Test
    fun `al conectar una cuenta sin personajes lo dice en segundos aunque no llegue el PIN`() {
        entrar(Cuenta("tomas_san4513", "secreta", ""))
        llega(cabecera(), listaEntera(), ServidorFalso.paginas(1))
        pasar(4_000)
        assertEquals(Paso.DETENIDO, sesion.paso)
        assertEquals(Sesion.SIN_PERSONAJES, eventos.filterIsInstance<Evento.Detenida>().single().motivo)
    }
}
