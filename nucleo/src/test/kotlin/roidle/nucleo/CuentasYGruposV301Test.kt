package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.301 (Angel: «Es muy confuso ahora el entrar a una cuenta o seleccionar la cuenta y grupo, si quiero más grupos ni siquiera puedo
 * cambiarles el nombre del grupo, el principal quedó con el mismo nombre»): los grupos se crean (con su nombre, aunque todavía no tengan
 * cuentas), se editan de una vez (nombre, cuentas, líder y reglas) y se quitan ([TusGrupos.Reparto]); y sin nombre elegido el grupo del juego
 * pasa a llamarse como su líder ([CoordinadorDeGrupo]).
 */
class CuentasYGruposV301Test {
    private val S = TusGrupos.SOLA
    private val A = TusGrupos.APAGADA
    /** Cuatro cuentas guardadas (lugares 0 a 3). */
    private val cuatro = listOf(0, 1, 2, 3)

    // ── Crear, editar y quitar grupos ───────────────────────────────────────────────────────────

    @Test fun `un grupo existe si lo creaste o si tiene cuentas - y el próximo que crees lleva el primer número libre`() {
        val r = TusGrupos.Reparto(listOf(1, 1, S, S, A, A))
        assertEquals(listOf(1), r.existentes(cuatro))
        assertEquals(2, r.paraCrear(cuatro))
        // Creado vacío y con nombre: está aunque no tenga cuentas.
        val conDos = r.conEdicion(2, "Los de Geffen", emptyList(), null, true, true, cuatro)
        assertEquals(listOf(1, 2), conDos.existentes(cuatro))
        assertEquals("Los de Geffen", TusGrupos.nombre(conDos, 2))
        assertTrue(conDos.miembros(2, cuatro).isEmpty())
        assertFalse(conDos.armado(2, cuatro))
        assertEquals(3, conDos.paraCrear(cuatro))
        // Con los tres, no se crea otro.
        val tres = conDos.conEdicion(3, "", emptyList(), null, true, true, cuatro)
        assertNull(tres.paraCrear(cuatro))
        assertEquals("Grupo 3", TusGrupos.nombre(tres, 3))
    }

    @Test fun `el grupo que se queda sin cuentas sigue ahí hasta que lo quites`() {
        // Bruma (lugar 1) sale del Grupo 2, que era solo suyo: el grupo sigue, vacío.
        val r = TusGrupos.Reparto(listOf(1, 2, 1, S, A, A)).conLugar(1, 1)
        assertEquals(listOf(1, 2), r.existentes(cuatro))
        assertTrue(r.grupo(2).creado)
        assertTrue(r.miembros(2, cuatro).isEmpty())
        // Lo quitas: queda libre para el próximo.
        val sin = r.sinGrupo(2)
        assertEquals(listOf(1), sin.existentes(cuatro))
        assertEquals(2, sin.paraCrear(cuatro))
    }

    @Test fun `editar un grupo de una vez - su nombre, sus cuentas, su líder y sus reglas`() {
        // Arkan, Bruma y Vesper en el Grupo 1 (lo lleva Bruma, elegida); Lumen sola.
        val antes = TusGrupos.Reparto(listOf(1, 1, 1, S, A, A)).conLider(1)
        // El Grupo 2 nuevo con Bruma y Lumen, lo lleva Lumen, sin bolsa común.
        val r = antes.conEdicion(2, "  Los   de Geffen ", listOf(1, 3), 3, expRepartida = true, botinComun = false, cuentas = cuatro)
        assertEquals(listOf(0, 2), r.miembros(1, cuatro))
        assertEquals(listOf(1, 3), r.miembros(2, cuatro))
        assertEquals("Los de Geffen", r.grupo(2).nombre)
        assertEquals(3, r.lider(2, cuatro))
        assertFalse(r.grupo(2).botinComun)
        assertTrue(r.grupo(2).creado)
        // Bruma era la líder elegida del Grupo 1 y se fue: lo lleva su primera cuenta.
        assertEquals(-1, r.grupo(1).lider)
        assertEquals(0, r.lider(1, cuatro))
        // Lumen sale del Grupo 2 en la hoja: juega sola. El líder que no está en el grupo no cuenta.
        val sinLumen = r.conEdicion(2, "Los de Geffen", listOf(1), 3, true, false, cuatro)
        assertEquals(S, sinLumen.lugar(3))
        assertEquals(-1, sinLumen.grupo(2).lider)
        assertEquals(TusGrupos.Papel.Sola, TusGrupos.papel(sinLumen, 1, cuatro))
        // Una cuenta que no está guardada no entra.
        assertEquals(listOf(1), r.conEdicion(2, "", listOf(1, 5), null, true, true, cuatro).miembros(2, (0..5).toList()).filter { it in cuatro })
    }

    @Test fun `quitar un grupo - sus cuentas juegan solas y el grupo vuelve a estar libre`() {
        val r = TusGrupos.Reparto(listOf(1, 1, 2, 2, A, A)).conEdicion(2, "Los de Geffen", listOf(2, 3), 3, false, false, cuatro)
        val sin = r.sinGrupo(2)
        assertEquals(listOf(1, 1, S, S, A, A), sin.completos())
        assertEquals(TusGrupos.Grupo(2), sin.grupo(2))
        // El Grupo 1 sigue con lo suyo.
        assertEquals(r.grupo(1), sin.grupo(1))
    }

    @Test fun `lo creado se guarda - y lo de antes de la v1299 se lee sin crear`() {
        val r = TusGrupos.Reparto(listOf(1, 1, S, S, A, A)).conEdicion(3, "Los de Geffen", emptyList(), null, true, true, cuatro)
        val leido = TusGrupos.leer(TusGrupos.aTexto(r))!!
        assertEquals(r, leido)
        assertTrue(leido.grupo(3).creado)
        assertEquals(listOf(1, 3), leido.existentes(cuatro))
        // Lo guardado por la v1.292 (sin «creado»): cada grupo existe mientras tenga cuentas, como antes.
        val viejo = """{"lugares":[1,1,2,-1,0,0],"grupos":[{"n":1,"nombre":"Los de Payon","lider":-1,"exp":true,"botin":true},""" +
            """{"n":2,"nombre":"","lider":-1,"exp":true,"botin":true},{"n":3,"nombre":"","lider":-1,"exp":true,"botin":true}]}"""
        val v = TusGrupos.leer(viejo)!!
        assertFalse(v.grupo(1).creado || v.grupo(2).creado || v.grupo(3).creado)
        assertEquals(listOf(1, 2), v.existentes(cuatro))
        assertEquals("Los de Payon", TusGrupos.nombre(v, 1))
        // Y en un perfil de equipo.
        val p = Perfiles.Perfil("Gremio", Cuenta("ana", "x", "Arkan"), emptyList(), emptyList(), null, reparto = r)
        assertEquals(r, Perfiles.leer(Perfiles.aTexto(listOf(p))).single().reparto)
    }

    // ── El nombre en el juego ───────────────────────────────────────────────────────────────────

    private fun m(n: String, lider: Boolean = false, yo: Boolean = false) = MiembroDeGrupo(n, "pay_fild04", true, true, lider, yo, 1, 30)
    private val sinGrupo = EstadoDeGrupo(false, false, emptyList(), null, null)
    private fun armado(nombre: String) = EstadoDeGrupo(true, true, listOf(m("Redingo", lider = true, yo = true), m("Stravline")), 1, 1, nombre = nombre)
    private fun cfg(nombre: String = "") = ConfigDeGrupo(true, "Redingo", setOf("Redingo", "Stravline", "Relekr"), nombre = nombre)
    private fun sale(c: ConfigDeGrupo, e: EstadoDeGrupo, ahora: Long = 1_000_000) =
        CoordinadorDeGrupo(c).tic(ahora, "Redingo", "pay_fild04", e, false).filterIsInstance<CoordinadorDeGrupo.Accion.SalirDelGrupo>().singleOrNull()

    @Test fun `sin nombre elegido el grupo que se llama de otra manera se rehace con el nombre del líder`() {
        // Borraste «Los Pibes» en la app (vacío = el del líder): hasta la v1.298 el grupo se quedaba con ese nombre.
        val c = CoordinadorDeGrupo(cfg())
        val salir = c.tic(1_000_000, "Redingo", "pay_fild04", armado("Los Pibes"), false).filterIsInstance<CoordinadorDeGrupo.Accion.SalirDelGrupo>().single()
        assertFalse(salir.alDelLider)
        assertTrue("«Los Pibes»" in salir.porque && "«Redingo»" in salir.porque && "sin nombre" in salir.porque, salir.porque)
        // Ya fuera, lo crea con el nombre del líder.
        val crear = c.tic(1_001_000, "Redingo", "pay_fild04", sinGrupo, false).filterIsInstance<CoordinadorDeGrupo.Accion.Crear>().single()
        assertEquals("Redingo", crear.nombre)
        // Dos veces como mucho, como con un nombre elegido.
        assertNull(c.tic(1_100_000, "Redingo", "pay_fild04", armado("Los Pibes"), false).filterIsInstance<CoordinadorDeGrupo.Accion.SalirDelGrupo>().singleOrNull())
        assertTrue(c.tic(1_301_000, "Redingo", "pay_fild04", armado("Los Pibes"), false).any { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
        assertTrue(c.tic(1_700_000, "Redingo", "pay_fild04", armado("Los Pibes"), false).none { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
    }

    @Test fun `sin nombre elegido sirve el de cualquiera de tus personajes, con 2 o 3, y el de antes de la v1268`() {
        // El del líder, como lo escriba el juego.
        assertNull(sale(cfg(), armado("Redingo")))
        assertNull(sale(cfg(), armado("redingo")))
        // El del líder de antes (al cambiar de líder, el grupo no se rehace solo por eso).
        assertNull(sale(cfg(), armado("Stravline")))
        // Los que usa la app cuando el nombre está en uso, y el de antes de la v1.268.
        assertNull(sale(cfg(), armado("Redingo 2")))
        assertNull(sale(cfg(), armado("Relekr 3")))
        assertNull(sale(cfg(), armado("RO Idle Redingo")))
        // Sin saber el nombre, en un mandado o si no es el líder: nada (como con un nombre elegido).
        assertNull(sale(cfg(), armado("")))
        assertTrue(CoordinadorDeGrupo(cfg()).tic(1_000_000, "Redingo", "pay_fild04", armado("Los Pibes"), ocupado = true)
            .none { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
        val miembro = EstadoDeGrupo(true, false, listOf(m("Redingo", lider = true), m("Stravline", yo = true)), 1, 1, nombre = "Los Pibes")
        assertTrue(CoordinadorDeGrupo(cfg()).tic(1_000_000, "Stravline", "pay_fild04", miembro, false).none { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
    }

    @Test fun `con un nombre elegido sigue como antes`() {
        assertNull(sale(cfg("Los Pibes"), armado("Los Pibes")))
        val s = sale(cfg("Los Pibes"), armado("Redingo"))!!
        assertTrue("elegiste «Los Pibes»" in s.porque, s.porque)
    }

    @Test fun `el nombre que ya sirve - el elegido tal cual o, sin elegir, el de uno de tus personajes`() {
        val mios = listOf("Redingo", "Stravline")
        assertTrue(NombreDelGrupo.sirve("Los Pibes", " Los  Pibes ", mios))
        assertFalse(NombreDelGrupo.sirve("Redingo", "Los Pibes", mios))
        assertTrue(NombreDelGrupo.sirve("stravline 2", "", mios))
        assertTrue(NombreDelGrupo.sirve("RO Idle Redingo", "", mios))
        assertFalse(NombreDelGrupo.sirve("Los Pibes", "", mios))
        // Sin saber cómo se llama, no se rehace nada.
        assertTrue(NombreDelGrupo.sirve("", "Los Pibes", mios))
    }

    @Test fun `qué pasa con el nombre del grupo armado - lo vuelve a crear, el juego no lo dejó o ya probó dos veces`() {
        val c = CoordinadorDeGrupo(cfg("Los Pibes"))
        // Bien llamado, sin grupo, o en el de otro: nada que decir.
        assertNull(c.nombrePendiente(1_000_000, "Redingo", armado("Los Pibes")))
        assertNull(c.nombrePendiente(1_000_000, "Redingo", sinGrupo))
        assertNull(c.nombrePendiente(1_000_000, "Stravline", armado("Redingo")))
        // Le pusiste «Los Pibes» y el grupo se llama «Redingo»: su líder lo vuelve a crear.
        val antes = c.nombrePendiente(1_000_000, "Redingo", armado("Redingo"))!!
        assertTrue("se llama «Redingo»" in antes && "le pusiste «Los Pibes»" in antes && "lo vuelve a crear" in antes, antes)
        // Sale, lo pide con «Los Pibes» y el juego no lo deja (ya hay otro grupo con ese nombre): lo crea con el del líder.
        assertTrue(c.tic(1_000_000, "Redingo", "pay_fild04", armado("Redingo"), false).any { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
        assertEquals("Los Pibes", c.tic(1_001_000, "Redingo", "pay_fild04", sinGrupo, false).filterIsInstance<CoordinadorDeGrupo.Accion.Crear>().single().nombre)
        val (_, linea) = c.alCrear(1_002_000, creado = false, porElNombre = true, yaEnGrupo = false, motivo = "Já existe um grupo com esse nome")
        assertTrue("«Los Pibes»" in linea && "Cuentas y grupos" !in linea, linea)
        assertEquals("Redingo", c.tic(1_010_000, "Redingo", "pay_fild04", sinGrupo, false).filterIsInstance<CoordinadorDeGrupo.Accion.Crear>().single().nombre)
        // Armado con «Redingo»: lo dice, con cuándo lo vuelve a probar, y mientras tanto no sale.
        val rechazado = c.nombrePendiente(1_100_000, "Redingo", armado("Redingo"))!!
        assertTrue("no dejó crearlo con ese nombre" in rechazado && "en 29 min" in rechazado, rechazado)
        assertTrue(c.tic(1_100_000, "Redingo", "pay_fild04", armado("Redingo"), false).none { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
        // A la media hora lo vuelve a probar (la segunda vez); después ya no, y lo dice.
        assertTrue(c.tic(1_002_000 + 30 * 60_000L, "Redingo", "pay_fild04", armado("Redingo"), false).any { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
        val dos = c.nombrePendiente(1_002_000 + 31 * 60_000L, "Redingo", armado("Redingo"))!!
        assertTrue("2 veces" in dos && "prueba con otro" in dos, dos)
        assertTrue(c.tic(1_002_000 + 40 * 60_000L, "Redingo", "pay_fild04", armado("Redingo"), false).none { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
    }

    @Test fun `los grupos 2 y 3 los lleva una acompañante con su nombre - y lo rehace igual`() {
        // Angel: «el grupo 2 y 3 no puede renombrarse». El Grupo 2 lo lleva Relekr (una acompañante) con el nombre que le pusiste.
        val c = CoordinadorDeGrupo(ConfigDeGrupo(true, "Relekr", setOf("Redingo", "Stravline", "Relekr", "Vesper"), nombre = "Los de Geffen",
            enOtroGrupo = setOf("Redingo", "Stravline")))
        val suyo = EstadoDeGrupo(true, true, listOf(m("Relekr", lider = true, yo = true), m("Vesper")), 1, 1, nombre = "Relekr")
        val salir = c.tic(1_000_000, "Relekr", "pay_fild04", suyo, false).filterIsInstance<CoordinadorDeGrupo.Accion.SalirDelGrupo>().single()
        assertTrue("elegiste «Los de Geffen»" in salir.porque, salir.porque)
        assertEquals("Los de Geffen", c.tic(1_001_000, "Relekr", "pay_fild04", sinGrupo, false).filterIsInstance<CoordinadorDeGrupo.Accion.Crear>().single().nombre)
    }
}
