@file:JvmName("Principal")

package roidle.servidor

import java.io.FileDescriptor
import java.io.FileOutputStream
import java.io.PrintStream
import kotlin.system.exitProcess

/** Donde arranca `java -jar roidle-servidor.jar` (v1.311): las órdenes están en [Programa.AYUDA]. */
fun main(args: Array<String>) {
    // En UTF-8 siempre: la máquina puede no tener el idioma configurado y los nombres del juego llevan tildes.
    val salida = PrintStream(FileOutputStream(FileDescriptor.out), true, "UTF-8")
    exitProcess(Programa.correr(args.toList(), System.`in`, salida, System.getenv(), interactivo = System.console() != null))
}
