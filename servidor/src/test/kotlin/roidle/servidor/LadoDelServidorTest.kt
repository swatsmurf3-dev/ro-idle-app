package roidle.servidor

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.AlmacenesEnArchivos
import roidle.nucleo.AlertasDeCuenta
import roidle.nucleo.Evento
import roidle.nucleo.TipoDeAlerta
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.311 (fase 11.2 del plan): lo que en el celular hace el servicio de Android, en el servidor. El estado (la notificación fija) en su
 * archivo, los avisos en el registro, el final de la caza y las alertas de tus cuentas con las reglas del celular.
 */
class LadoDelServidorTest {
    @get:Rule val tmp = TemporaryFolder()

    private var ahora = Instant.parse("2026-12-21T13:00:00Z").toEpochMilli()
    private val eco = ByteArrayOutputStream()
    private val registro by lazy { RegistroDelServidor(File(tmp.root, "registro.log"), PrintStream(eco, true, "UTF-8"), reloj = { ahora }, zona = ZoneOffset.UTC) }
    private val estado get() = File(tmp.root, "estado.txt")
    private val lado by lazy { LadoDelServidor(AlmacenesEnArchivos(tmp.root), registro, estado, reloj = { ahora }, zona = ZoneOffset.UTC) }

    private fun alerta(tipo: TipoDeAlerta, quien: String) = lado.alertaDeCuenta(Evento.AlertaDeCuenta(tipo, 1), quien)

    @Test fun `el estado queda en su archivo con la hora - como la notificación fija del celular`() {
        assertTrue(lado.enCurso("2 cuentas en la app · Cazando…"))
        assertEquals("2026-12-21 13:00:00  2 cuentas en la app · Cazando…\n", estado.readText())
        assertFalse(File(tmp.root, "estado.txt.nuevo").exists())
        // Lo mismo otra vez no se vuelve a escribir.
        ahora += 60_000
        assertTrue(lado.enCurso("2 cuentas en la app · Cazando…"))
        assertEquals("2026-12-21 13:00:00  2 cuentas en la app · Cazando…\n", estado.readText())
        lado.enCurso("Reconectando…")
        assertEquals("2026-12-21 13:01:00  Reconectando…\n", estado.readText())
        assertEquals("Reconectando…", lado.estado)
    }

    @Test fun `los avisos van al registro - con su fecha en el archivo`() {
        lado.avisar(7, "Murió Wynlavain", "Wynlavain murió en prt_fild08.")
        registro.cerrar()
        assertEquals(listOf("2026-12-21 13:00:00    Wynlavain murió en prt_fild08."), File(tmp.root, "registro.log").readLines())
        assertEquals("  Wynlavain murió en prt_fild08.\n", eco.toString("UTF-8"))
    }

    @Test fun `cuando la caza termina, el programa deja de esperar - mantenerse despierto no hace nada`() {
        lado.despierto(true)
        lado.alReloj(tranquilo = true)
        assertFalse(lado.terminada)
        assertFalse(lado.esperarQueTermine(50))
        lado.termino()
        assertTrue(lado.terminada)
        assertTrue(lado.esperarQueTermine(0))
        assertTrue(lado.esperarQueTermine())
    }

    @Test fun `las alertas de una cuenta - lo mismo de la misma cuenta se avisa como mucho cada 6 h`() {
        assertEquals(AlertasDeCuenta.titulo(TipoDeAlerta.CONTRASENA, "Wynlavain") to AlertasDeCuenta.consejo(TipoDeAlerta.CONTRASENA),
            alerta(TipoDeAlerta.CONTRASENA, "Wynlavain"))
        ahora += 3 * 3_600_000L
        assertNull(alerta(TipoDeAlerta.CONTRASENA, " wynlavain "))
        assertNotNull(alerta(TipoDeAlerta.CONTRASENA, "Beatrix"))
        assertNotNull(alerta(TipoDeAlerta.OTRO_LUGAR, "Wynlavain"))
        ahora += 3 * 3_600_000L
        assertNotNull(alerta(TipoDeAlerta.CONTRASENA, "Wynlavain"))
        // Si el reloj de la máquina se atrasa, avisa (no espera 6 h desde una hora que todavía no llega).
        ahora -= 24 * 3_600_000L
        assertNotNull(alerta(TipoDeAlerta.CONTRASENA, "Wynlavain"))

        // Todas quedan anotadas, lo último primero, y siguen ahí al volver a abrir el programa.
        val anotadas = AlertasDelServidor.alertas(AlmacenesEnArchivos(tmp.root).guardado("seguridad"))
        assertEquals(6, anotadas.size)
        assertEquals(AlertasDelServidor.Alerta(ahora, TipoDeAlerta.CONTRASENA, "Wynlavain", 1), anotadas.first())
        assertEquals(" wynlavain ", anotadas[4].quien)
        assertEquals(Instant.parse("2026-12-21T13:00:00Z").toEpochMilli(), anotadas.last().cuando)
    }

    @Test fun `quedan las últimas 20 alertas`() {
        repeat(25) { ahora += 60_000; alerta(TipoDeAlerta.ADMINISTRADOR, "Pj$it") }
        val anotadas = AlertasDelServidor.alertas(AlmacenesEnArchivos(tmp.root).guardado("seguridad"))
        assertEquals(AlertasDelServidor.MAX, anotadas.size)
        assertEquals((24 downTo 5).map { "Pj$it" }, anotadas.map { it.quien })
    }
}
