package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.292 (Angel: «No trates a la primer cuenta como cuenta principal. Se deberá poder hacer más de un grupo, por si decido ir en 2 grupos
 * diferentes y poder seleccionar a qué grupo pertenece cada uno»): cada cuenta juega en un grupo, sola o no se conecta; cada grupo con su
 * líder, su nombre y sus reglas ([TusGrupos]).
 */
class TusGruposV292Test {
    private val todas = (0 until 6).toList()
    private fun r(vararg lugares: Int) = TusGrupos.Reparto(lugares.toList() + List(6 - lugares.size) { TusGrupos.APAGADA })
    private val nombres = listOf("Arkan", "Bruma", "Vesper", "Lumen", "Sora", "Kiri")

    @Test fun `de entrada todas van juntas en el grupo 1 y lo lleva la primera`() {
        val r = TusGrupos.Reparto()
        assertEquals(List(6) { 1 }, r.completos())
        assertEquals(todas, r.miembros(1, todas))
        assertEquals(0, r.lider(1, todas))
        assertTrue(r.armado(1, todas))
        assertEquals(listOf(1), r.armados(todas))
        assertEquals(TusGrupos.Papel.Lider(1), TusGrupos.papel(r, 0, todas))
        assertEquals(TusGrupos.Papel.Sigue(1, 0), TusGrupos.papel(r, 3, todas))
    }

    @Test fun `ninguna cuenta es especial - el líder elegido lleva el grupo y la app lo conduce`() {
        // Vesper (lugar 2) lleva el grupo 1.
        val r = r(1, 1, 1, 1).conLider(2)
        assertEquals(2, r.lider(1, todas))
        assertEquals(TusGrupos.Papel.Lider(1), TusGrupos.papel(r, 2, todas))
        assertEquals(TusGrupos.Papel.Sigue(1, 2), TusGrupos.papel(r, 0, todas))
        assertEquals(2, TusGrupos.conductora(r, todas))
    }

    @Test fun `dos grupos a la vez, cada uno con su líder`() {
        // Arkan y Bruma en el grupo 1; Vesper, Lumen y Sora en el grupo 2 (lo lleva Lumen); Kiri sola.
        val r = TusGrupos.Reparto(listOf(1, 1, 2, 2, 2, TusGrupos.SOLA)).conLider(3)
        assertEquals(listOf(0, 1), r.miembros(1, todas))
        assertEquals(listOf(2, 3, 4), r.miembros(2, todas))
        assertEquals(listOf(1, 2), r.armados(todas))
        assertEquals(TusGrupos.Papel.Lider(1), TusGrupos.papel(r, 0, todas))
        assertEquals(TusGrupos.Papel.Sigue(1, 0), TusGrupos.papel(r, 1, todas))
        assertEquals(TusGrupos.Papel.Lider(2), TusGrupos.papel(r, 3, todas))
        assertEquals(TusGrupos.Papel.Sigue(2, 3), TusGrupos.papel(r, 2, todas))
        assertEquals(TusGrupos.Papel.Sigue(2, 3), TusGrupos.papel(r, 4, todas))
        assertEquals(TusGrupos.Papel.Sola, TusGrupos.papel(r, 5, todas))
        // La app conduce el primer grupo; el segundo lo lleva su líder.
        assertEquals(0, TusGrupos.conductora(r, todas))
        assertEquals(1, TusGrupos.grupoDeLaConductora(r, todas))
        assertEquals("2 grupos · 1 sola", TusGrupos.resumen(r, todas))
    }

    @Test fun `un grupo con una sola cuenta no se arma - esa cuenta juega sola`() {
        val r = TusGrupos.Reparto(listOf(1, 1, 2, TusGrupos.SOLA, TusGrupos.APAGADA, TusGrupos.APAGADA))
        assertFalse(r.armado(2, todas))
        assertEquals(TusGrupos.Papel.Sola, TusGrupos.papel(r, 2, todas))
        assertEquals("En Grupo 2, sola: agrega otra cuenta para armarlo", TusGrupos.queHace(r, 2, todas) { nombres[it] })
        assertEquals("1 grupo de 2 · 2 solas · 2 apagadas", TusGrupos.resumen(r, todas))
    }

    @Test fun `sin grupos conduce la primera que se conecta - y ninguna si están todas apagadas`() {
        val solas = TusGrupos.Reparto(listOf(TusGrupos.APAGADA, TusGrupos.SOLA, TusGrupos.SOLA, TusGrupos.APAGADA, TusGrupos.APAGADA, TusGrupos.APAGADA))
        assertEquals(1, TusGrupos.conductora(solas, todas))
        assertNull(TusGrupos.grupoDeLaConductora(solas, todas))
        assertEquals("Cada una sola · 4 apagadas", TusGrupos.resumen(solas, todas))
        val apagadas = TusGrupos.Reparto(List(6) { TusGrupos.APAGADA })
        assertNull(TusGrupos.conductora(apagadas, todas))
        assertEquals("Ninguna se conecta", TusGrupos.resumen(apagadas, todas))
        // El grupo 2 armado con el 1 vacío: conduce el líder del 2.
        val soloEl2 = TusGrupos.Reparto(listOf(TusGrupos.SOLA, 2, 2, TusGrupos.APAGADA, TusGrupos.APAGADA, TusGrupos.APAGADA))
        assertEquals(1, TusGrupos.conductora(soloEl2, todas))
        assertEquals(2, TusGrupos.grupoDeLaConductora(soloEl2, todas))
    }

    @Test fun `solo cuentan las cuentas guardadas`() {
        // Tres cuentas guardadas (lugares 0, 1 y 4), todas en el grupo 1.
        val guardadas = listOf(0, 1, 4)
        val r = TusGrupos.Reparto()
        assertEquals(guardadas, r.miembros(1, guardadas))
        assertEquals(TusGrupos.Papel.Apagada, TusGrupos.papel(r, 2, guardadas))
        assertEquals("1 grupo de 3", TusGrupos.resumen(r, guardadas))
        // El líder elegido que ya no está guardado: lo lleva la primera.
        assertEquals(0, r.conLider(3).lider(1, guardadas))
    }

    @Test fun `si el líder se va de su grupo lo lleva la primera que queda`() {
        val r = r(1, 1, 1).conLider(1).conLugar(1, 2)
        assertEquals(-1, r.grupo(1).lider)
        assertEquals(0, r.lider(1, todas))
        // Cambiar de lugar a otra no toca al líder.
        val s = r(1, 1, 1).conLider(1).conLugar(2, TusGrupos.SOLA)
        assertEquals(1, s.lider(1, todas))
    }

    @Test fun `el nombre y las reglas de cada grupo`() {
        val r = TusGrupos.Reparto().conGrupo(TusGrupos.Grupo(2, "  Los   de  Payon  ", expRepartida = false, botinComun = false))
        assertEquals("Los de Payon", r.grupo(2).nombre)
        assertFalse(r.grupo(2).expRepartida)
        assertFalse(r.grupo(2).botinComun)
        assertTrue(r.grupo(1).expRepartida)
        assertEquals("Grupo 1", TusGrupos.nombre(r, 1))
        assertEquals("Los de Payon", TusGrupos.nombre(r, 2))
        assertEquals("Sola", TusGrupos.textoDeLugar(r, TusGrupos.SOLA))
        assertEquals("Apagada", TusGrupos.textoDeLugar(r, TusGrupos.APAGADA))
        assertEquals("Los de Payon", TusGrupos.textoDeLugar(r, 2))
    }

    @Test fun `lo que hace cada una en palabras`() {
        val r = TusGrupos.Reparto(listOf(1, 1, TusGrupos.SOLA, TusGrupos.APAGADA, TusGrupos.APAGADA, TusGrupos.APAGADA)).conLider(1)
        assertEquals("Lidera Grupo 1 · elige el mapa", TusGrupos.queHace(r, 1, todas) { nombres[it] })
        assertEquals("Grupo 1 · sigue a Bruma", TusGrupos.queHace(r, 0, todas) { nombres[it] })
        assertEquals("Juega sola: su mapa, sus misiones", TusGrupos.queHace(r, 2, todas) { nombres[it] })
        assertEquals("No se conecta", TusGrupos.queHace(r, 3, todas) { nombres[it] })
    }

    @Test fun `intercambiar dos lugares deja a cada una donde juega, con su liderazgo`() {
        // Lumen (lugar 3) lidera el grupo 1; Arkan (lugar 0) va sola. La app pone a Lumen en el lugar 0.
        val r = TusGrupos.Reparto(listOf(TusGrupos.SOLA, 1, 2, 1, 2, TusGrupos.APAGADA)).conLider(3).conLider(4)
        val s = TusGrupos.intercambiar(r, 0, 3)
        assertEquals(listOf(1, 1, 2, TusGrupos.SOLA, 2, TusGrupos.APAGADA), s.completos())
        assertEquals(0, s.grupo(1).lider)
        assertEquals(4, s.grupo(2).lider)
        assertEquals(0, TusGrupos.conductora(s, todas))
        // Intercambiar dos veces deja todo como estaba.
        assertEquals(r.completos(), TusGrupos.intercambiar(s, 0, 3).completos())
        assertEquals(r.todos(), TusGrupos.intercambiar(s, 0, 3).todos())
    }

    @Test fun `se guarda y se lee igual, y lo que no se entiende no rompe`() {
        val r = TusGrupos.Reparto(listOf(1, 2, 2, TusGrupos.SOLA, TusGrupos.APAGADA, 1))
            .conLider(5).conLider(2).conGrupo(TusGrupos.Grupo(2, "Los Pibes", 2, expRepartida = false))
        assertEquals(r, TusGrupos.leer(TusGrupos.aTexto(r)))
        assertNull(TusGrupos.leer(null))
        assertNull(TusGrupos.leer(""))
        assertNull(TusGrupos.leer("no es json"))
        assertNull(TusGrupos.leer("{}"))
        // Un número de grupo que no existe cuenta como sola; los lugares que faltan, también.
        val raro = TusGrupos.leer("""{"lugares":[1,7,-3]}""")!!
        assertEquals(listOf(1, TusGrupos.SOLA, TusGrupos.SOLA, TusGrupos.SOLA, TusGrupos.SOLA, TusGrupos.SOLA), raro.completos())
        assertEquals(TusGrupos.Grupo(2), raro.grupo(2))
    }

    // ── Dos líderes a la vez en el juego ─────────────────────────────────────────────────────

    @After fun limpiar() { CoordinadorDeGrupo.entrada = null }

    private fun mg(n: String, lider: Boolean = false, yo: Boolean = false) = MiembroDeGrupo(n, "pay_fild04", true, true, lider, yo, 1, 40)

    /** El líder [lider] arma su grupo [grupoId] con contraseña y la deja publicada. */
    private fun publica(lider: String, suyos: Set<String>, grupoId: Long, t: Long): String {
        val c = CoordinadorDeGrupo(ConfigDeGrupo(true, lider, suyos))
        val solo = EstadoDeGrupo(true, true, listOf(mg(lider, lider = true, yo = true)), 1, 1)
        c.tic(t, lider, "pay_fild04", solo, false)
        val pon = c.tic(t + 25_000, lider, "pay_fild04", solo, false).filterIsInstance<CoordinadorDeGrupo.Accion.PonerContrasena>().single()
        c.contrasenaPuesta(pon.senha)
        c.alSaberMiGrupo(grupoId, lider, true, t + 26_000)
        return pon.senha
    }

    @Test fun `cada líder deja su entrada y cada cuenta entra a la de su líder`() {
        CoordinadorDeGrupo.entrada = null
        val clave1 = publica("ArkanV292", setOf("ArkanV292", "BrumaV292"), 501, 100_000)
        val clave2 = publica("LumenV292", setOf("LumenV292", "VesperV292"), 502, 200_000)
        assertEquals(501L, CoordinadorDeGrupo.entradaDe("arkanv291")!!.grupoId)
        assertEquals(502L, CoordinadorDeGrupo.entradaDe("LumenV292")!!.grupoId)
        val sinGrupo = EstadoDeGrupo(false, false, emptyList(), null, null)
        // Bruma (grupo de Arkan) entra al de Arkan aunque Lumen publicó después; Vesper, al de Lumen.
        val bruma = CoordinadorDeGrupo(ConfigDeGrupo(true, "ArkanV292", setOf("ArkanV292", "BrumaV292")))
            .tic(300_000, "BrumaV292", "pay_fild04", sinGrupo, false).filterIsInstance<CoordinadorDeGrupo.Accion.EntrarAlGrupo>().single()
        assertEquals(CoordinadorDeGrupo.Accion.EntrarAlGrupo(501, clave1, "ArkanV292"), bruma)
        val vesper = CoordinadorDeGrupo(ConfigDeGrupo(true, "LumenV292", setOf("LumenV292", "VesperV292")))
            .tic(300_000, "VesperV292", "pay_fild04", sinGrupo, false).filterIsInstance<CoordinadorDeGrupo.Accion.EntrarAlGrupo>().single()
        assertEquals(CoordinadorDeGrupo.Accion.EntrarAlGrupo(502, clave2, "LumenV292"), vesper)
        // El líder que se queda sin grupo quita la suya y la del otro sigue.
        val arkan = CoordinadorDeGrupo(ConfigDeGrupo(true, "ArkanV292", setOf("ArkanV292", "BrumaV292")))
        arkan.tic(400_000, "ArkanV292", "pay_fild04", sinGrupo, false)
        assertNull(CoordinadorDeGrupo.entradaDe("ArkanV292"))
        assertEquals(502L, CoordinadorDeGrupo.entradaDe("LumenV292")!!.grupoId)
    }

    @Test fun `cada cuenta acepta solo a su líder y no cuenta como falta a las de otro grupo`() {
        // Grupo 1: Arkan (líder) y Bruma. Grupo 2: Lumen (líder) y Vesper.
        val mios = setOf("Arkan", "Bruma", "Lumen", "Vesper")
        val deBruma = ConfigDeGrupo(true, "Arkan", mios, aparte = setOf("Lumen", "Vesper"), enOtroGrupo = setOf("Lumen", "Vesper"))
        val c = CoordinadorDeGrupo(deBruma)
        assertTrue(c.aceptarInvitacion("Arkan", "Bruma", 1_000_000))
        // El grupo de Lumen (se llama como su líder) no: Bruma va con Arkan.
        assertFalse(c.aceptarInvitacion("Lumen", "Bruma", 1_000_000))
        // Antes de la v1.292 el de cualquiera de tus personajes servía.
        assertTrue(CoordinadorDeGrupo(deBruma.copy(enOtroGrupo = emptySet())).aceptarInvitacion("Lumen", "Bruma", 1_000_000))
        // La llamada del líder del otro grupo tampoco.
        val llamada = """{"fase":"aberto","pedido":7,"lider":"Lumen"}"""
        assertEquals("Lumen no es tu líder (Arkan)", c.contestarLlamada(llamada, "Bruma")!!.noVoy)
        // El líder del grupo 1 no cuenta como faltas a las del grupo 2.
        val arkan = CoordinadorDeGrupo(ConfigDeGrupo(true, "Arkan", mios, aparte = setOf("Lumen", "Vesper"), enOtroGrupo = setOf("Lumen", "Vesper")))
        val armado = EstadoDeGrupo(true, true, listOf(mg("Arkan", lider = true, yo = true)), 1, 1)
        assertEquals(listOf("Bruma"), arkan.quienFalta(1_000_000, "Arkan", armado).map { it.substringBefore(":") })
        // Ni las invita.
        assertTrue(arkan.tic(1_000_000, "Arkan", "pay_fild04", armado, false).filterIsInstance<CoordinadorDeGrupo.Accion.Invitar>().none { it.nombre in setOf("Lumen", "Vesper") })
    }

    @Test fun `el líder del grupo 2 sale del grupo del juego que manda el líder del grupo 1 y crea el suyo`() {
        val mios = setOf("Arkan", "Bruma", "Lumen", "Vesper")
        // Lumen quedó dentro del grupo de Arkan (de cuando iban todos juntos).
        val enElDeArkan = EstadoDeGrupo(true, false, listOf(mg("Arkan", lider = true), mg("Lumen", yo = true)), 1, 1)
        val lumen = CoordinadorDeGrupo(ConfigDeGrupo(true, "Lumen", mios, enOtroGrupo = setOf("Arkan", "Bruma")))
        val sale = lumen.tic(1_000_000, "Lumen", "pay_fild04", enElDeArkan, false).filterIsInstance<CoordinadorDeGrupo.Accion.SalirDelGrupo>().single()
        assertTrue(sale.porque.contains("que lleva otro de tus grupos"), sale.porque)
        assertFalse(sale.alDelLider)
        // Una vez por minuto como mucho.
        assertTrue(lumen.tic(1_030_000, "Lumen", "pay_fild04", enElDeArkan, false).none { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
        // Con un solo grupo (Arkan es de los suyos y no lleva otro) se espera a que Arkan le pase la corona, como antes.
        val antes = CoordinadorDeGrupo(ConfigDeGrupo(true, "Lumen", mios))
        assertTrue(antes.tic(1_000_000, "Lumen", "pay_fild04", enElDeArkan, false).none { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
    }

    // ── Desde lo de antes (una principal y sus acompañantes) ──────────────────────────────────

    @Test fun `juntos en grupo pasa a todas en el grupo 1, y las por su cuenta solas`() {
        val r = TusGrupos.desdeAntes(activo = true, independientes = false, lider = "", nombres = nombres,
            porSuCuenta = listOf(false, false, true, false, false, false), nombre = "Los de Payon", expRepartida = true, botinComun = false)
        assertEquals(listOf(1, 1, TusGrupos.SOLA, 1, 1, 1), r.completos())
        assertEquals(0, r.lider(1, todas))
        assertEquals("Los de Payon", r.grupo(1).nombre)
        assertFalse(r.grupo(1).botinComun)
    }

    @Test fun `el líder escrito de antes lleva el grupo si es una de tus cuentas`() {
        val r = TusGrupos.desdeAntes(true, false, " vesper ", nombres, List(6) { false }, "", true, true)
        assertEquals(2, r.lider(1, todas))
        assertEquals(2, TusGrupos.conductora(r, todas))
        // Un líder de fuera de la app (o uno que juega por su cuenta): lo lleva la primera.
        assertEquals(0, TusGrupos.desdeAntes(true, false, "Otro", nombres, List(6) { false }, "", true, true).lider(1, todas))
        assertEquals(0, TusGrupos.desdeAntes(true, false, "Vesper", nombres, listOf(false, false, true), "", true, true).lider(1, todas))
    }

    @Test fun `cada uno por su cuenta y solo la principal`() {
        val cada = TusGrupos.desdeAntes(false, true, "", nombres, List(6) { false }, "", true, true)
        assertEquals(List(6) { TusGrupos.SOLA }, cada.completos())
        val sola = TusGrupos.desdeAntes(false, false, "", nombres, List(6) { false }, "", true, true)
        assertEquals(listOf(TusGrupos.SOLA) + List(5) { TusGrupos.APAGADA }, sola.completos())
        assertEquals(0, TusGrupos.conductora(sola, todas))
    }
}
