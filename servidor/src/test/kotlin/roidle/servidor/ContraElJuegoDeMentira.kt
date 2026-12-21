package roidle.servidor

import roidle.caza.RedOkHttp
import java.io.FileDescriptor
import java.io.FileOutputStream
import java.io.PrintStream
import java.lang.management.ManagementFactory
import kotlin.system.exitProcess

/** Lleva las direcciones del juego de verdad al juego de mentira de esta máquina (v1.312; solo en las pruebas). */
object DesvioAlJuegoDeMentira {
    private val DEL_JUEGO = Regex("""^(https?|wss?)://(?:play|assets|ws)\.roclassicidle\.com\.br(/.*)?$""", RegexOption.IGNORE_CASE)

    /** [url] del juego de verdad, en el juego de mentira del [puerto]; las demás quedan igual (y el desvío no las deja salir). */
    fun desviar(url: String, puerto: Int): String {
        val m = DEL_JUEGO.matchEntire(url) ?: return url
        val esquema = if (m.groupValues[1].startsWith("ws", ignoreCase = true)) "ws" else "http"
        return "$esquema://127.0.0.1:$puerto${m.groupValues[2]}"
    }
}

/**
 * El programa del servidor como corre en la máquina, con el archivo que se publica, pero contra el juego de mentira (v1.312; solo lo corren
 * las pruebas, en otro proceso, para medir cuánto ocupa):
 * ```
 * java -cp roidle-servidor.jar:<clases de las pruebas> roidle.servidor.ContraElJuegoDeMentira PUERTO [la orden del programa]
 * ```
 * Por la entrada se le pide la medida: «cpu» (cuánto procesador lleva usado) o «memoria» (lo mismo, y después de limpiar el montón, lo que
 * queda en él y fuera de él). Contesta en una línea que empieza con «MEDIDA».
 */
object ContraElJuegoDeMentira {
    @JvmStatic fun main(args: Array<String>) {
        val puerto = args.first().toInt()
        RedOkHttp.desvio = { DesvioAlJuegoDeMentira.desviar(it, puerto) }
        val salida = PrintStream(FileOutputStream(FileDescriptor.out), true, "UTF-8")
        Thread({
            val so = ManagementFactory.getOperatingSystemMXBean() as com.sun.management.OperatingSystemMXBean
            System.`in`.bufferedReader().forEachLine { pedido ->
                val cpu = so.processCpuTime
                if (pedido == "memoria") {
                    System.gc()
                    val m = ManagementFactory.getMemoryMXBean()
                    salida.println("MEDIDA cpu=$cpu monton=${m.heapMemoryUsage.used} fuera=${m.nonHeapMemoryUsage.used} " +
                        "hilos=${ManagementFactory.getThreadMXBean().threadCount}")
                } else salida.println("MEDIDA cpu=$cpu")
            }
        }, "medida").apply { isDaemon = true; start() }
        exitProcess(Programa.correr(args.drop(1), "".byteInputStream(), salida, System.getenv()))
    }
}
