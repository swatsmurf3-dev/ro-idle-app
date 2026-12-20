package roidle.nucleo

import org.junit.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** La seguridad de la app y de las cuentas (v1.267): el azar de las contraseñas, el puente del juego, las alertas, el registro y la llave. */
class SeguridadV267Test {

    // ── Las contraseñas de las cuentas nuevas ─────────────────────────────────────────────────────────

    @Test
    fun `la contraseña sale del azar criptográfico aunque lo demás salga de una semilla`() {
        val a = CuentasNuevas.generar(Random(7), false, 5L)
        val b = CuentasNuevas.generar(Random(7), false, 5L)
        // Lo público (el nombre del personaje, el usuario, el teléfono) puede repetirse con la misma semilla; la contraseña no.
        assertEquals(a.copy(contrasena = ""), b.copy(contrasena = ""))
        assertNotEquals(a.contrasena, b.contrasena)
        // Quien conoce la semilla de lo público no saca la contraseña: la que daría la semilla no es la que quedó.
        assertNotEquals(CuentasNuevas.contrasena(Random(7)), a.contrasena)
        for (x in listOf(a, b)) assertNull(CuentasNuevas.rechazo(x.copy(correo = "jugador.de.prueba@gmail.com")), "$x")
    }

    @Test
    fun `el azar de la contraseña se puede elegir y sigue las reglas`() {
        // Con un azar dado (solo en pruebas) sale siempre la misma: el parámetro se usa de verdad.
        assertEquals(CuentasNuevas.generar(Random(1), true, 1L, secreto = Random(9)).contrasena,
            CuentasNuevas.generar(Random(2), false, 2L, secreto = Random(9)).contrasena)
        val vistas = HashSet<String>()
        repeat(300) {
            val p = CuentasNuevas.contrasena()
            assertEquals(12, p.length)
            assertTrue(p.any { it.isLowerCase() } && p.any { it.isUpperCase() } && p.any { it.isDigit() }, p)
            assertTrue(p.none { it in "lIoO01" }, p)
            vistas += p
        }
        assertEquals(300, vistas.size)
    }

    // ── El puente del juego ───────────────────────────────────────────────────────────────────────────

    @Test
    fun `solo un puente cifrado del juego lleva la contraseña`() {
        for (bueno in listOf("wss://ws.roclassicidle.com.br", "wss://ws.roclassicidle.com.br/", "WSS://WS.roclassicidle.com.br",
                "wss://roclassicidle.com.br", "wss://ws2.roclassicidle.com.br:443/puente", "wss://ws.roclassicidle.com.br."))
            assertTrue(PuenteDelJuego.valido(bueno), bueno)
        for (malo in listOf("ws://ws.roclassicidle.com.br", "https://ws.roclassicidle.com.br", "wss://connect.robrowser.com",
                "wss://roclassicidle.com.br.otro.com", "wss://otroroclassicidle.com.br", "wss://usuario@ws.roclassicidle.com.br",
                "wss://ws.roclassicidle.com.br:8443", "wss://ws.roclassicidle.com.br/?x=1", "wss://ws.roclassicidle.com.br/#x",
                "wss://", "", "no es una dirección", "wss://[::1]"))
            assertFalse(PuenteDelJuego.valido(malo), malo)
    }

    @Test
    fun `Config local js con un puente ajeno deja el conocido y lo dice`() {
        val js = """window.ROConfigLocal = { servers: [{ address: '127.0.0.1', port: 6900, version: 55, langtype: 12,
            |packetver: 20211103, socketProxy: 'wss://puente.otro-sitio.com' }] };""".trimMargin()
        val r = ConfigDelJuego.leer(js)
        assertEquals("wss://ws.roclassicidle.com.br", r.config.proxy)
        assertEquals(listOf("Config.local.js trae un puente que no es una conexión cifrada del juego (wss://puente.otro-sitio.com): ahí no " +
            "mando tu contraseña; uso el conocido."), r.avisos)
        // Sin cifrar, tampoco.
        assertEquals("wss://ws.roclassicidle.com.br", ConfigDelJuego.leer(js.replace("wss://puente.otro-sitio.com", "ws://ws.roclassicidle.com.br")).config.proxy)
        // Otro puente del juego, sí.
        val otro = ConfigDelJuego.leer(js.replace("wss://puente.otro-sitio.com", "wss://ws2.roclassicidle.com.br"))
        assertEquals("wss://ws2.roclassicidle.com.br", otro.config.proxy)
        assertEquals(emptyList(), otro.avisos)
    }

    @Test
    fun `con un puente ajeno la sesión no manda la contraseña`() {
        val red = RedFalsa()
        val eventos = ArrayList<Evento>()
        val s = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
        s.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(proxy = "wss://puente.otro-sitio.com"), 1_000_000L)
        s.alAbrir(red.ultima)
        assertTrue(red.enviados.isEmpty())
        assertEquals(Paso.DETENIDO, s.paso)
        assertEquals("No mando tu contraseña: el puente wss://puente.otro-sitio.com no es una conexión cifrada del juego.",
            eventos.filterIsInstance<Evento.Detenida>().single().motivo)
    }

    // ── Lo que el juego dice de la cuenta ─────────────────────────────────────────────────────────────

    @Test
    fun `qué rechazos y expulsiones son alertas`() {
        assertEquals(TipoDeAlerta.CONTRASENA, AlertasDeCuenta.deRechazo(1))
        assertEquals(TipoDeAlerta.BLOQUEADA, AlertasDeCuenta.deRechazo(4))
        assertEquals(TipoDeAlerta.BLOQUEADA, AlertasDeCuenta.deRechazo(9))
        // El 6 tampoco (v1.307): en este juego es el mantenimiento, no una suspensión (MantenimientoV307Test).
        for (c in listOf(0, 2, 3, 5, 6, 7, 8, 99)) assertNull(AlertasDeCuenta.deRechazo(c), "rechazo $c")
        assertEquals(TipoDeAlerta.OTRO_LUGAR, AlertasDeCuenta.deExpulsion(2))
        assertEquals(TipoDeAlerta.ADMINISTRADOR, AlertasDeCuenta.deExpulsion(15))
        for (c in listOf(0, 1, 3, 4, 8)) assertNull(AlertasDeCuenta.deExpulsion(c), "expulsión $c")
    }

    @Test
    fun `los textos de las alertas dicen qué pasó y qué hacer`() {
        assertEquals("Alguien entró con Angelito desde otro lugar", AlertasDeCuenta.titulo(TipoDeAlerta.OTRO_LUGAR, "Angelito"))
        assertTrue(AlertasDeCuenta.consejo(TipoDeAlerta.OTRO_LUGAR).contains("Si no fuiste tú, cambia la contraseña"))
        assertEquals("La contraseña de Angelito ya no sirve", AlertasDeCuenta.titulo(TipoDeAlerta.CONTRASENA, "Angelito"))
        assertTrue(AlertasDeCuenta.consejo(TipoDeAlerta.CONTRASENA).contains("«Olvidé mi contraseña»"))
        assertTrue(AlertasDeCuenta.consejo(TipoDeAlerta.SUSPENDIDA, "2026-12-20 10:00:00").startsWith("Hasta el 2026-12-20 10:00:00. "))
        assertTrue(AlertasDeCuenta.consejo(TipoDeAlerta.SUSPENDIDA).startsWith("La app no vuelve a intentar"))
        assertEquals("Un administrador del juego desconectó a Angelito", AlertasDeCuenta.titulo(TipoDeAlerta.ADMINISTRADOR, "Angelito"))
    }

    @Test
    fun `la fecha de la suspensión sale del rechazo`() {
        val conFecha = ServidorFalso.fijo(Id.AC_REFUSE_LOGIN, Escritor(21).u8(6).cadena("2026-12-20 10:00:00", 20).bytes())
        val p = Fragmento.Paquete(Id.AC_REFUSE_LOGIN, conFecha)
        assertEquals(6, Leer.loginRechazado(p))
        assertEquals("2026-12-20 10:00:00", Leer.fechaDeBloqueo(p))
        assertEquals("", Leer.fechaDeBloqueo(Fragmento.Paquete(Id.AC_REFUSE_LOGIN, ServidorFalso.rechazo(6))))
        assertEquals("", Leer.fechaDeBloqueo(Fragmento.Paquete(Id.AC_REFUSE_LOGIN3, ServidorFalso.fijo(Id.AC_REFUSE_LOGIN3, Escritor(5).u8(6).u32(0).bytes()))))
    }

    // ── El registro y la llave de GitHub ──────────────────────────────────────────────────────────────

    @Test
    fun `el usuario va tapado en el registro`() {
        assertEquals("to•••13", Tapar.usuario("tomas_san4513"))
        assertEquals("an•••_M", Tapar.usuario(" angel_M "))
        assertEquals("a•••", Tapar.usuario("abcd"))
        assertEquals("la cuenta", Tapar.usuario(""))
    }

    @Test
    fun `la llave de GitHub dice su tipo, sus permisos de más y cuándo vence`() {
        assertEquals(LlaveDeGitHub.Tipo.FINA, LlaveDeGitHub.tipo("github_pat_11ABC"))
        assertEquals(LlaveDeGitHub.Tipo.CLASICA, LlaveDeGitHub.tipo(" ghp_abc "))
        assertEquals(LlaveDeGitHub.Tipo.OAUTH, LlaveDeGitHub.tipo("gho_abc"))
        assertEquals(LlaveDeGitHub.Tipo.DE_APP, LlaveDeGitHub.tipo("ghs_abc"))
        assertEquals(LlaveDeGitHub.Tipo.OTRA, LlaveDeGitHub.tipo("abc"))
        assertEquals(listOf("repo", "workflow"), LlaveDeGitHub.permisosDeMas("repo, read:org, workflow, user:email"))
        assertEquals(emptyList(), LlaveDeGitHub.permisosDeMas(null))

        val fina = LlaveDeGitHub.estado("github_pat_x", null, "2027-03-01 12:00:00 UTC", revisada = true)
        assertFalse(fina.conAviso)
        assertEquals("De un solo repositorio (fine-grained) · vence el 2027-03-01.", fina.texto())
        val sinVencer = LlaveDeGitHub.estado("github_pat_x", null, null, revisada = true)
        assertTrue(sinVencer.conAviso)
        assertTrue(sinVencer.texto().contains("no vence nunca"))
        val sinRevisar = LlaveDeGitHub.estado("github_pat_x", null, null, revisada = false)
        assertFalse(sinRevisar.conAviso)
        assertTrue(sinRevisar.texto().endsWith("se revisa la próxima vez que busque versiones."))
        val clasica = LlaveDeGitHub.estado("ghp_x", "repo, read:org", null, revisada = true)
        assertTrue(clasica.conAviso)
        assertTrue(clasica.texto().startsWith("Clásica con «repo»: deja leer y cambiar todos tus repositorios."), clasica.texto())
    }
}
