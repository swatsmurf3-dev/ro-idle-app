package roidle.servidor

import java.io.BufferedWriter
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.io.PrintStream
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermissions
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.LinkedBlockingQueue

/**
 * El registro del servidor en un archivo (v1.311, fase 11.2 del plan). Cada línea que anota la caza va con su fecha a `registro.log`, en la
 * carpeta del programa. Al llegar a [maximo] bytes, ese archivo pasa a `registro.1.log` (el anterior se borra). También sale por la salida
 * del programa, [eco], sin la fecha: como servicio del sistema la guarda su diario (`journalctl`), que pone la suya.
 *
 * Lo escribe un hilo aparte, así la caza no espera al disco. El archivo solo lo lee el usuario que corre el programa.
 */
class RegistroDelServidor(
    private val archivo: File,
    private val eco: PrintStream? = null,
    private val maximo: Long = 5_000_000L,
    private val reloj: () -> Long = System::currentTimeMillis,
    zona: ZoneId = ZoneId.systemDefault(),
) {
    private class Linea(val fecha: String, val texto: String)

    private val formato = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(zona)
    private val cola = LinkedBlockingQueue<Linea>()
    private val hilo = Thread(::escribir, "registro").apply { isDaemon = true; start() }

    /** Anota [texto] con la fecha de ahora. */
    fun linea(texto: String) {
        cola.put(Linea(formato.format(Instant.ofEpochMilli(reloj())), texto))
    }

    /** Escribe lo que falta y termina; espera hasta [esperaMs]. */
    fun cerrar(esperaMs: Long = 2_000L) {
        cola.put(FIN)
        hilo.join(esperaMs)
    }

    private fun escribir() {
        var salida: BufferedWriter? = null
        var fin = false
        while (!fin) {
            // Lo que llegó junto se escribe junto: el disco se toca una vez por tanda.
            val tanda = ArrayList<Linea>()
            var l: Linea? = try { cola.take() } catch (e: InterruptedException) { FIN }
            while (l != null) {
                if (l === FIN) { fin = true; break }
                tanda += l
                l = cola.poll()
            }
            if (tanda.isEmpty()) continue
            for (x in tanda) eco?.println(x.texto)
            try {
                var s = salida
                if (s == null) { s = abrir(); salida = s }
                for (x in tanda) { s.write(x.fecha + "  " + x.texto); s.newLine() }
                s.flush()
                if (archivo.length() >= maximo) {
                    salida = null
                    s.close()
                    Files.move(archivo.toPath(), anterior(archivo).toPath(), StandardCopyOption.REPLACE_EXISTING)
                }
            } catch (e: Exception) {
                // El disco lleno, la carpeta borrada: esta tanda se pierde y la próxima lo vuelve a intentar. El programa sigue (en el
                // celular, el registro tampoco detiene nada).
                try { salida?.close() } catch (x: Exception) { }
                salida = null
            }
        }
        try { salida?.close() } catch (e: Exception) { }
    }

    private fun abrir(): BufferedWriter {
        archivo.absoluteFile.parentFile?.mkdirs()
        if (!archivo.exists()) {
            try { Files.createFile(archivo.toPath(), PosixFilePermissions.asFileAttribute(SOLO_SUYO)) }
            catch (e: UnsupportedOperationException) { archivo.createNewFile() }
            catch (e: FileAlreadyExistsException) { }
        }
        return BufferedWriter(OutputStreamWriter(FileOutputStream(archivo, true), Charsets.UTF_8))
    }

    companion object {
        private val FIN = Linea("", "")
        private val SOLO_SUYO = PosixFilePermissions.fromString("rw-------")

        /** Adonde pasa el registro al llenarse: `registro.1.log`. */
        fun anterior(archivo: File): File = File(archivo.absoluteFile.parentFile, archivo.nameWithoutExtension + ".1." + archivo.extension)

        /** Las últimas [n] líneas de [archivo] (vacío si no hay). */
        fun ultimas(archivo: File, n: Int): List<String> = if (!archivo.isFile) emptyList() else archivo.useLines { it.toList().takeLast(n) }
    }
}
