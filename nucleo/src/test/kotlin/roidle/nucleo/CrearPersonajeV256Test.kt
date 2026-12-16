package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Crear un personaje desde la app (v1.256), como la pantalla «Crear personaje» del juego. */
class CrearPersonajeV256Test {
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

    private fun cabecera(total: Int, premium: Int = 0): ByteArray =
        ServidorFalso.variable(Id.HC_ACCEPT_ENTER_NEO_UNION_HEADER, Escritor(25).u8(total).u8(premium).u8(0).u8(0).u8(0).cadena("", 20).bytes())

    private fun creado(bloque: ByteArray) = ServidorFalso.fijo(Id.HC_ACCEPT_MAKECHAR, bloque)

    private fun rechazo(codigo: Int) = ServidorFalso.fijo(Id.HC_REFUSE_MAKECHAR, byteArrayOf(codigo.toByte()))

    private fun creacion() = eventos.filterIsInstance<Evento.Creacion>().single()

    /** Entra con [nuevo] hasta el servidor de personajes, con [bloques] en la cuenta y [espacios] espacios. */
    private fun entrarACrear(nuevo: NuevoPersonaje, vararg bloques: ByteArray, espacios: Int = 0) {
        sesion.iniciar(Cuenta("angel_M", "secreta", "", crear = nuevo), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), cabecera(espacios), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(*bloques), ServidorFalso.estadoDelPin(0, aid))
    }

    private fun pedidoDeCreacion(): Lector = Lector(red.enviados.last { Lector(it.second).u16() == Id.CH_MAKE_CHAR3 }.second)

    @Test
    fun `el pedido mide 36 bytes y va como el del juego`() {
        val b = Armar.chMakeChar3("Nyx_Arcana", 2, 3, 7, CrearPersonaje.HUMANO, CrearPersonaje.FEMENINO)
        assertEquals(36, b.size)
        val r = Lector(b)
        assertEquals(0x0a39, r.u16())
        assertEquals("Nyx_Arcana", r.cadena(24))
        assertEquals(2, r.u8()) // espacio
        assertEquals(3, r.u16()) // color de pelo
        assertEquals(7, r.u16()) // peinado
        assertEquals(0, r.u16()) // raza humana
        assertEquals(0, r.u8()); assertEquals(0, r.u8())
        assertEquals(0, r.u8()) // femenino
        assertEquals(36, tabla.de(Id.CH_MAKE_CHAR3))
        assertEquals(177, tabla.de(Id.HC_ACCEPT_MAKECHAR))
        assertEquals(3, tabla.de(Id.HC_REFUSE_MAKECHAR))
    }

    @Test
    fun `el nombre sigue las reglas del juego con sus textos en español`() {
        assertEquals("Nyx Arcana", CrearPersonaje.normalizar("  Nyx \t  Arcana\n"))
        assertEquals(CrearPersonaje.ESPACIOS, CrearPersonaje.rechazo("Nyx Arcana"))
        assertEquals(CrearPersonaje.LARGO, CrearPersonaje.rechazo("Nyx"))
        assertEquals(CrearPersonaje.LARGO, CrearPersonaje.rechazo("a".repeat(24)))
        assertNull(CrearPersonaje.rechazo("a".repeat(23)))
        // 12 letras con tilde son 24 bytes: no caben aunque sean menos de 23 letras.
        assertEquals(CrearPersonaje.BYTES, CrearPersonaje.rechazo("ñ".repeat(12)))
        assertNull(CrearPersonaje.rechazo("José.Luis"))
        assertNull(CrearPersonaje.rechazo("Nyx_Arcana"))
        assertNull(CrearPersonaje.rechazo("Arkan-2"))
        assertEquals(CrearPersonaje.NO_PERMITIDO, CrearPersonaje.rechazo("_Nyx"))
        assertEquals(CrearPersonaje.NO_PERMITIDO, CrearPersonaje.rechazo("Nyx."))
        assertEquals(CrearPersonaje.NO_PERMITIDO, CrearPersonaje.rechazo("Nyx[GM]"))
        assertEquals(CrearPersonaje.ESPACIOS, CrearPersonaje.rechazo("Nyx​Arc"))
        assertEquals("Este nombre ya está en uso.", CrearPersonaje.textoDelRechazo(0))
        assertEquals("No se pudo crear ahora. Inténtalo de nuevo en unos segundos.", CrearPersonaje.textoDelRechazo(255))
        assertEquals("El juego no dejó crear el personaje (código 9).", CrearPersonaje.textoDelRechazo(9))
    }

    @Test
    fun `los espacios de la cuenta como los cuenta el juego`() {
        assertEquals(15, CrearPersonaje.espacios(0, 0))
        assertEquals(9, CrearPersonaje.espacios(9, 0))
        assertEquals(11, CrearPersonaje.espacios(9, 2))
        assertEquals(15, CrearPersonaje.espacios(20, 0))
        assertEquals(1, CrearPersonaje.espacioLibre(15, listOf(0, 2)))
        assertNull(CrearPersonaje.espacioLibre(3, listOf(0, 1, 2)))
    }

    @Test
    fun `en una cuenta sin personajes lo crea en el primer espacio y suelta la cuenta`() {
        entrarACrear(NuevoPersonaje("  Nyx_Arcana ", CrearPersonaje.FEMENINO, peinado = 7, colorDePelo = 3))
        val r = pedidoDeCreacion()
        r.u16()
        assertEquals("Nyx_Arcana", r.cadena(24))
        assertEquals(0, r.u8())
        assertEquals(3, r.u16()); assertEquals(7, r.u16())
        assertTrue(Id.CH_SELECT_CHAR !in red.idsEnviados())

        llega(creado(ServidorFalso.bloquePersonaje(150009, 0, "Nyx_Arcana", 1, 0, "new_1-1")))
        val c = creacion()
        assertTrue(c.ok)
        assertEquals("Nyx_Arcana", c.nombre)
        assertEquals(0, c.ranura)
        assertEquals(Paso.DETENIDO, sesion.paso)
        assertEquals("Personaje creado: Nyx_Arcana (espacio 1).", eventos.filterIsInstance<Evento.Detenida>().single().motivo)
        assertTrue(Id.CH_SELECT_CHAR !in red.idsEnviados())
    }

    @Test
    fun `con personajes en la cuenta usa el primer espacio libre`() {
        entrarACrear(
            NuevoPersonaje("Bruma"),
            ServidorFalso.bloquePersonaje(150001, 0, "Arkan", 40, 7, "prontera"),
            ServidorFalso.bloquePersonaje(150002, 1, "Vesper", 33, 24, "payon"),
        )
        val r = pedidoDeCreacion()
        r.u16(); r.cadena(24)
        assertEquals(2, r.u8())
        assertEquals(0, r.u16()) // color 0
        assertEquals(1, r.u16()) // peinado 1
        r.u16(); r.u8(); r.u8()
        assertEquals(CrearPersonaje.MASCULINO, r.u8())
    }

    @Test
    fun `el rechazo del servidor se cuenta con el texto del juego`() {
        entrarACrear(NuevoPersonaje("Bruma"))
        llega(rechazo(0))
        val c = creacion()
        assertEquals(false, c.ok)
        assertEquals(CrearPersonaje.EN_USO, c.motivo)
        assertEquals(Paso.DETENIDO, sesion.paso)
    }

    @Test
    fun `un nombre que ya está en la cuenta no se manda`() {
        entrarACrear(NuevoPersonaje("arkan"), ServidorFalso.bloquePersonaje(150001, 0, "Arkan", 40, 7, "prontera"))
        assertTrue(Id.CH_MAKE_CHAR3 !in red.idsEnviados())
        // Desde la v1.260 es el suyo (antes decía que el nombre estaba en uso): ver CrearPersonajeV260Test.
        val c = creacion()
        assertTrue(c.ok && c.yaEstaba)
        assertEquals("Arkan", c.nombre)
    }

    @Test
    fun `un nombre que no sirve no se manda`() {
        entrarACrear(NuevoPersonaje("Nyx Arcana"))
        assertTrue(Id.CH_MAKE_CHAR3 !in red.idsEnviados())
        assertEquals(CrearPersonaje.ESPACIOS, creacion().motivo)
    }

    @Test
    fun `sin espacios libres lo dice`() {
        entrarACrear(
            NuevoPersonaje("Bruma"),
            ServidorFalso.bloquePersonaje(150001, 0, "Arkan", 40, 7, "prontera"),
            ServidorFalso.bloquePersonaje(150002, 1, "Vesper", 33, 24, "payon"),
            ServidorFalso.bloquePersonaje(150003, 2, "Lumen", 20, 4, "prontera"),
            espacios = 3,
        )
        assertTrue(Id.CH_MAKE_CHAR3 !in red.idsEnviados())
        assertEquals("La cuenta no tiene espacios libres: usa los 3 que tiene.", creacion().motivo)
    }

    @Test
    fun `si el servidor no contesta vuelve a pedir la lista como el juego`() {
        entrarACrear(NuevoPersonaje("Bruma"))
        pasar(19_000)
        assertTrue(eventos.none { it is Evento.Creacion })
        pasar(1_000)
        assertEquals(Id.CH_CHARLIST_REQ, Lector(red.ultimoEnviado()).u16())
        // En la lista está: se creó aunque la respuesta se perdiera.
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150009, 0, "Bruma", 1, 0, "new_1-1")))
        pasar(1_000)
        val c = creacion()
        assertTrue(c.ok)
        assertEquals(0, c.ranura)
    }

    @Test
    fun `si tampoco aparece en la lista dice que el servidor tardó`() {
        entrarACrear(NuevoPersonaje("Bruma"))
        pasar(20_000)
        llega(ServidorFalso.listaDePersonajes())
        pasar(5_000)
        assertEquals(CrearPersonaje.TARDO, creacion().motivo)
        assertEquals(Paso.DETENIDO, sesion.paso)
    }

    @Test
    fun `la contraseña mala termina la creación sin reintentar`() {
        sesion.iniciar(Cuenta("angel_M", "mala", "", crear = NuevoPersonaje("Bruma")), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.rechazo(1))
        val c = creacion()
        assertEquals(false, c.ok)
        assertTrue(c.motivo.startsWith("El servidor rechazó la cuenta"), c.motivo)
        assertEquals(Paso.DETENIDO, sesion.paso)
    }

    @Test
    fun `entrar a una cuenta sin personajes lo dice en vez de reintentar para siempre`() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(), ServidorFalso.estadoDelPin(0, aid))
        pasar(1_000)
        assertEquals(Paso.DETENIDO, sesion.paso)
        assertEquals(Sesion.SIN_PERSONAJES, eventos.filterIsInstance<Evento.Detenida>().single().motivo)
    }
}
