package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.280 (Angel: «no puedo seleccionar quiénes pueden hacer grupo y quiénes serían independientes, también quisiera poder seleccionar el
 * nombre del grupo»): Ajustes › Tu grupo. Quién va en el grupo y quién por su cuenta ([TuGrupo]) y el nombre del grupo ([NombreDelGrupo]):
 * el líder lo crea con ese nombre, los tuyos lo reconocen y, como el juego no deja cambiárselo a un grupo armado, el líder lo rehace.
 */
class TuGrupoV280Test {
    private fun m(n: String, lider: Boolean = false, yo: Boolean = false) = MiembroDeGrupo(n, "pay_fild04", true, true, lider, yo, 1, 30)
    private val sinGrupo = EstadoDeGrupo(false, false, emptyList(), null, null)
    private fun armado(nombre: String) = EstadoDeGrupo(true, true, listOf(m("Redingo", lider = true, yo = true), m("Stravline")), 1, 1, nombre = nombre)
    private fun cfg(nombre: String = "") = ConfigDeGrupo(true, "Redingo", setOf("Redingo", "Stravline", "Relekr"), nombre = nombre)

    // ── El nombre ────────────────────────────────────────────────────────────────────────────

    @Test fun `el nombre como lo deja escribir el juego, y vacío el del líder`() {
        assertEquals(23, NombreDelGrupo.MAX)
        assertEquals("Los de la Plaza", NombreDelGrupo.limpio("  Los   de la  Plaza "))
        assertEquals("Una banda con un nombre", NombreDelGrupo.limpio("Una banda con un nombre muy largo"))
        assertEquals(23, NombreDelGrupo.limpio("x".repeat(40)).length)
        assertEquals("Los Pibes", NombreDelGrupo.para("Los Pibes", "Redingo"))
        assertEquals("Redingo", NombreDelGrupo.para("   ", " Redingo "))
    }

    @Test fun `el estado del grupo trae su nombre`() {
        val t = """{"eu":{"souLider":true},"grupo":{"nome":"Los Pibes","membros":[{"nome":"Redingo","ehLider":true,"souEu":true}],"exp":1,"itens":1}}"""
        assertEquals("Los Pibes", EstadoDeGrupo.leer(t)!!.nombre)
        assertEquals("", EstadoDeGrupo.leer("""{"grupo":{"membros":[{"nome":"Redingo"}]}}""")!!.nombre)
        assertEquals("", EstadoDeGrupo.leer("""{"grupo":{"nome":null,"membros":[{"nome":"Redingo"}]}}""")!!.nombre)
    }

    @Test fun `el líder crea el grupo con el nombre que elegiste`() {
        val c = CoordinadorDeGrupo(cfg("Los Pibes"))
        val crear = c.tic(1_000_000, "Redingo", "pay_fild04", sinGrupo, false).filterIsInstance<CoordinadorDeGrupo.Accion.Crear>().single()
        assertEquals("Los Pibes", crear.nombre)
        assertEquals("Los Pibes", c.nombreDelGrupo("Redingo"))
        // Sin elegir, el de su personaje (lo de la v1.268).
        assertEquals("Redingo", CoordinadorDeGrupo(cfg()).nombreDelGrupo(" Redingo "))
    }

    @Test fun `los tuyos aceptan la invitación del grupo con el nombre elegido, y no la de otro nombre cualquiera`() {
        val c = CoordinadorDeGrupo(cfg("Los Pibes"))
        assertTrue(c.aceptarInvitacion("Los Pibes", "Stravline", 1_000_000))
        assertTrue(c.aceptarInvitacion("los pibes ", "Stravline", 1_000_000))
        // El de siempre (con el nombre del líder) sigue sirviendo mientras se rehace.
        assertTrue(c.aceptarInvitacion("Redingo", "Stravline", 1_000_000))
        assertFalse(c.aceptarInvitacion("Los Pibes 2", "Stravline", 1_000_000))
        assertFalse(c.aceptarInvitacion("Banana PT", "Stravline", 1_000_000))
        // Sin nombre elegido, un grupo cualquiera no entra por estar vacío el nombre.
        assertFalse(CoordinadorDeGrupo(cfg()).aceptarInvitacion("", "Stravline", 1_000_000))
    }

    @Test fun `el grupo armado con otro nombre se rehace, dos veces como mucho y cada 5 min`() {
        val c = CoordinadorDeGrupo(cfg("Los Pibes"))
        val a1 = c.tic(1_000_000, "Redingo", "pay_fild04", armado("Redingo"), false)
        val salir = a1.filterIsInstance<CoordinadorDeGrupo.Accion.SalirDelGrupo>().single()
        assertFalse(salir.alDelLider)
        assertTrue("«Redingo»" in salir.porque && "«Los Pibes»" in salir.porque, salir.porque)
        // Ni invita ni pide reglas en el mismo paso: el grupo se va a rehacer.
        assertTrue(a1.none { it is CoordinadorDeGrupo.Accion.Invitar || it is CoordinadorDeGrupo.Accion.ReglaExp }, a1.toString())
        // Ya fuera, lo crea enseguida (sin esperar los 30 s de entre intentos) con el nombre elegido.
        val crear = c.tic(1_001_000, "Redingo", "pay_fild04", sinGrupo, false).filterIsInstance<CoordinadorDeGrupo.Accion.Crear>().single()
        assertEquals("Los Pibes", crear.nombre)
        // Si el juego lo dejara con otro nombre, otra vez a los 5 min y después ya no: no queda saliendo y entrando.
        assertTrue(c.tic(1_100_000, "Redingo", "pay_fild04", armado("Los Pibe"), false).none { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
        assertTrue(c.tic(1_301_000, "Redingo", "pay_fild04", armado("Los Pibe"), false).any { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
        assertTrue(c.tic(1_700_000, "Redingo", "pay_fild04", armado("Los Pibe"), false).none { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
        // Otro nombre elegido vuelve a contar desde cero.
        c.config = cfg("Los Otros")
        assertTrue(c.tic(1_701_000, "Redingo", "pay_fild04", armado("Los Pibe"), false).any { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
    }

    @Test fun `no se rehace con el nombre ya puesto, sin nombre elegido, sin saber el nombre, en un mandado ni si no es el líder`() {
        fun saleCon(c: ConfigDeGrupo, e: EstadoDeGrupo, ocupado: Boolean = false, quien: String = "Redingo") =
            CoordinadorDeGrupo(c).tic(1_000_000, quien, "pay_fild04", e, ocupado).any { it is CoordinadorDeGrupo.Accion.SalirDelGrupo }
        assertFalse(saleCon(cfg("Los Pibes"), armado("Los Pibes")))
        assertFalse(saleCon(cfg(), armado("RO Idle Redingo")))
        assertFalse(saleCon(cfg("Los Pibes"), armado("")))
        assertFalse(saleCon(cfg("Los Pibes"), armado("Redingo"), ocupado = true))
        // En la Torre sin Fin el grupo está trabado: espera, sin gastar un intento.
        val t = CoordinadorDeGrupo(cfg("Los Pibes"))
        assertTrue(t.tic(1_000_000, "Redingo", "pay_fild04", armado("Redingo"), false, trabado = true).none { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
        assertTrue(t.tic(1_001_000, "Redingo", "pay_fild04", armado("Redingo"), false).any { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
        // Un miembro no rehace nada (está en el grupo de su líder).
        val miembro = EstadoDeGrupo(true, false, listOf(m("Redingo", lider = true), m("Stravline", yo = true)), 1, 1, nombre = "Redingo")
        assertFalse(saleCon(cfg("Los Pibes"), miembro, quien = "Stravline"))
    }

    @Test fun `el perfil de equipo guarda el nombre del grupo, y los de antes quedan sin nombre`() {
        val g = Perfiles.Grupo(true, "", "", true, true, null, nombre = "Los Pibes")
        val p = Perfiles.Perfil("Gremio", Cuenta("ana", "x", "Redingo"), emptyList(), emptyList(), g)
        assertEquals("Los Pibes", Perfiles.leer(Perfiles.aTexto(listOf(p))).single().grupo!!.nombre)
        val viejo = Perfiles.aTexto(listOf(p.copy(grupo = g.copy(nombre = ""))))
        assertFalse("nombre" in viejo, viejo)
        assertEquals("", Perfiles.leer(viejo).single().grupo!!.nombre)
    }

    // ── Quién va en el grupo ────────────────────────────────────────────────────────────────

    private val tres = listOf(TuGrupo.Acompanante("Stravline", 0, false), TuGrupo.Acompanante("Relekr", 1, true), TuGrupo.Acompanante("", 2, false))

    @Test fun `juntos, la principal lidera y cada acompañante va con el grupo o por su cuenta`() {
        val f = TuGrupo.filas(ModoDeJuego.JUNTOS, "Redingo", tres)
        assertEquals(listOf(TuGrupo.Lugar.LIDER, TuGrupo.Lugar.EN_EL_GRUPO, TuGrupo.Lugar.POR_SU_CUENTA, TuGrupo.Lugar.EN_EL_GRUPO), f.map { it.lugar })
        assertEquals(listOf(null, 0, 1, 2), f.map { it.ranura })
        // La principal no se cambia (es la que elige el mapa); los acompañantes, sí.
        assertEquals(listOf(false, true, true, true), f.map { it.sePuedeCambiar })
        assertEquals(3, TuGrupo.enElGrupo(f))
        assertEquals("3 en el grupo · 1 por su cuenta", TuGrupo.resumen(f))
        assertEquals("Líder", TuGrupo.Lugar.LIDER.texto)
    }

    @Test fun `cada uno por su cuenta y solo la principal`() {
        val cada = TuGrupo.filas(ModoDeJuego.CADA_UNO, "Redingo", tres)
        assertTrue(cada.all { it.lugar == TuGrupo.Lugar.POR_SU_CUENTA })
        assertEquals(listOf(false, true, true, true), cada.map { it.sePuedeCambiar })
        assertEquals("Cada uno por su cuenta", TuGrupo.resumen(cada))
        val sola = TuGrupo.filas(ModoDeJuego.SOLO_PRINCIPAL, "Redingo", tres)
        assertEquals(TuGrupo.Lugar.NO_SE_CONECTA, sola[1].lugar)
        assertTrue(sola.none { it.sePuedeCambiar })
        assertEquals("Solo tu principal", TuGrupo.resumen(sola))
    }

    @Test fun `el interruptor de cada uno`() {
        val todas = setOf(0, 1, 2)
        // Juntos: entra y sale del grupo él solo.
        assertEquals(TuGrupo.Cambio(ModoDeJuego.JUNTOS, setOf(1, 2)), TuGrupo.alCambiar(ModoDeJuego.JUNTOS, setOf(1), todas, 2, enGrupo = false))
        assertEquals(TuGrupo.Cambio(ModoDeJuego.JUNTOS, emptySet()), TuGrupo.alCambiar(ModoDeJuego.JUNTOS, setOf(1), todas, 1, enGrupo = true))
        // Cada uno por su cuenta: ponerlo en el grupo arma uno con la principal y los demás siguen solos.
        assertEquals(TuGrupo.Cambio(ModoDeJuego.JUNTOS, setOf(0, 2)), TuGrupo.alCambiar(ModoDeJuego.CADA_UNO, emptySet(), todas, 1, enGrupo = true))
        val nada = TuGrupo.alCambiar(ModoDeJuego.CADA_UNO, emptySet(), todas, 1, enGrupo = false)
        assertEquals(ModoDeJuego.CADA_UNO, nada.modo)
        // Solo la principal: no se conectan, no cambia nada.
        assertEquals(TuGrupo.Cambio(ModoDeJuego.SOLO_PRINCIPAL, setOf(1)), TuGrupo.alCambiar(ModoDeJuego.SOLO_PRINCIPAL, setOf(1), todas, 0, enGrupo = true))
        // Y lo que queda, en filas: con la principal y el 1.
        val f = TuGrupo.filas(ModoDeJuego.JUNTOS, "Redingo", tres.map { it.copy(marcado = it.ranura != 1) })
        assertEquals("2 en el grupo · 2 por su cuenta", TuGrupo.resumen(f))
        assertNull(f.firstOrNull { it.ranura == 1 && it.lugar != TuGrupo.Lugar.EN_EL_GRUPO })
    }
}
