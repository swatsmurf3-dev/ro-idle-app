package roidle.servidor

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.app.Registro
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.311 (fase 11.2 del plan): el registro del servidor en su archivo. Cada línea con su fecha; por la salida, sin ella (el diario del
 * sistema pone la suya). Al llenarse pasa a `registro.1.log`; si el disco falla, el programa sigue.
 */
class RegistroDelServidorTest {
    @get:Rule val tmp = TemporaryFolder()

    private val ahora = Instant.parse("2026-12-21T13:00:00Z").toEpochMilli()
    private val archivo get() = File(tmp.root, "registro.log")
    private val eco = ByteArrayOutputStream()

    private fun registro(maximo: Long = 5_000_000L) =
        RegistroDelServidor(archivo, PrintStream(eco, true, "UTF-8"), maximo, reloj = { ahora }, zona = ZoneOffset.UTC)

    private fun permisos(f: File) = PosixFilePermissions.toString(Files.getPosixFilePermissions(f.toPath()))

    @Test fun `cada línea va al archivo con su fecha, y por la salida sin ella`() {
        val r = registro()
        r.linea("Conectando con Wynlavain…")
        r.linea("Wynlavain: cazando en prt_fild08.")
        r.cerrar()
        assertEquals(listOf("2026-12-21 13:00:00  Conectando con Wynlavain…", "2026-12-21 13:00:00  Wynlavain: cazando en prt_fild08."), archivo.readLines())
        assertEquals("Conectando con Wynlavain…\nWynlavain: cazando en prt_fild08.\n", eco.toString("UTF-8"))
        assertEquals("rw-------", permisos(archivo))
        // Lo que se anota después de cerrarlo ya no se escribe (el programa terminó).
        r.linea("tarde")
        Thread.sleep(100)
        assertEquals(2, archivo.readLines().size)
    }

    @Test fun `al llenarse pasa a registro-1 y sigue en uno nuevo`() {
        val anterior = RegistroDelServidor.anterior(archivo)
        assertEquals(File(tmp.root, "registro.1.log"), anterior)
        registro(maximo = 100).apply { linea("a".repeat(40)); linea("b".repeat(40)); cerrar() }
        assertFalse(archivo.exists())
        assertEquals(listOf("a".repeat(40), "b".repeat(40)), anterior.readLines().map { it.substringAfter("  ") })
        registro(maximo = 100).apply { linea("c".repeat(40)); cerrar() }
        assertEquals(listOf("c".repeat(40)), archivo.readLines().map { it.substringAfter("  ") })
        assertEquals("rw-------", permisos(archivo))
        // El que pasa ahora reemplaza al anterior: quedan dos archivos como mucho.
        registro(maximo = 100).apply { linea("d".repeat(60)); cerrar() }
        assertFalse(archivo.exists())
        assertEquals(listOf("c".repeat(40), "d".repeat(60)), anterior.readLines().map { it.substringAfter("  ") })
    }

    @Test fun `las últimas líneas del archivo`() {
        registro().apply { (1..20).forEach { linea("Línea $it") }; cerrar() }
        assertEquals((6..20).map { "2026-12-21 13:00:00  Línea $it" }, RegistroDelServidor.ultimas(archivo, 15))
        assertEquals(emptyList(), RegistroDelServidor.ultimas(File(tmp.root, "no-esta.log"), 15))
    }

    @Test fun `si no puede escribir, esa tanda se pierde y el programa sigue - por la salida sale igual`() {
        // En el lugar del archivo, una carpeta: no se puede escribir (tampoco siendo root).
        archivo.mkdirs()
        val r = registro()
        r.linea("se pierde")
        val hasta = System.currentTimeMillis() + 5_000
        while ("se pierde" !in eco.toString("UTF-8") && System.currentTimeMillis() < hasta) Thread.sleep(10)
        Thread.sleep(100)
        assertTrue(archivo.delete())
        r.linea("sigue")
        r.cerrar()
        assertEquals(listOf("2026-12-21 13:00:00  sigue"), archivo.readLines())
        assertEquals("se pierde\nsigue\n", eco.toString("UTF-8"))
    }

    @Test fun `lo que anota la caza llega al archivo`() {
        val r = registro()
        try {
            Registro.alAnotar = r::linea
            Registro.anotar("Wynlavain: subió al nivel 99.")
        } finally {
            Registro.alAnotar = null
        }
        r.cerrar()
        assertEquals(listOf("2026-12-21 13:00:00  Wynlavain: subió al nivel 99."), archivo.readLines())
    }
}
