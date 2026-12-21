package roidle.servidor

import roidle.app.Caza
import roidle.app.Registro
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.BuildConfigLite
import roidle.nucleo.CatalogoOficial
import java.io.File
import java.io.InputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess

/**
 * El programa del servidor (v1.311, fase 11.2 del plan): la misma caza del celular, sin pantalla, en una máquina de Google Cloud. Sus órdenes
 * están en [AYUDA]. Tus cuentas, lo guardado, el estado y el registro quedan en su carpeta ([carpeta]), que solo lee su usuario.
 */
object Programa {
    /** Terminó bien (también cuando la caza se detuvo: el sistema no lo vuelve a arrancar). */
    const val LISTO = 0
    /**
     * Algo falló sin esperarlo: el programa se cierra y el sistema lo vuelve a arrancar, y la caza sigue donde iba. Como en el celular: una
     * falla cierra la app y Android vuelve a arrancar la caza.
     */
    const val FALLA = 1
    /** Falta algo para cazar (las cuentas, una orden que no existe): el sistema tampoco lo vuelve a arrancar. */
    const val FALTA_ALGO = 2

    const val REGISTRO = "registro.log"
    const val ESTADO = "estado.txt"

    /** Cuánto espera, al cerrarse, a que las cuentas se despidan del juego. */
    private const val ESPERA_AL_CERRAR = 5_000L

    /**
     * Las opciones de Java con que corre en la máquina (v1.312; las pone el servicio del sistema). El montón, hasta 256 MB: cazando con 4
     * cuentas usa unos 22 después de limpiarlo. El limpiador más simple, el de las máquinas chicas (1 GB, 2 procesadores compartidos). Si
     * el montón se llenara, el programa se cierra y el sistema lo vuelve a arrancar, en vez de seguir a medias. Y los textos en UTF-8 aunque
     * la máquina no tenga el idioma configurado. Con ellas mide `CuatroCuentasTest` lo que ocupa (y «Pruebas» lo muestra en su resumen).
     */
    val OPCIONES_DE_JAVA = listOf("-Xmx256m", "-XX:+UseSerialGC", "-XX:+ExitOnOutOfMemoryError", "-Dfile.encoding=UTF-8")

    /** Por qué se detiene la caza cuando el sistema cierra el programa. */
    const val CERRADO = "Se cerró el programa del servidor."

    val AYUDA = """
        RO Idle · el programa del servidor
          java -jar roidle-servidor.jar cuentas [ARCHIVO]
              Pone tus cuentas: lo que copias en el celular con Ajustes › Cuentas › «Guardar tus cuentas» (como lista o como tabla),
              solo las que van al servidor, hasta 4. Sin ARCHIVO, pégalo y termina con Ctrl+D. Reemplaza a las de antes.
          java -jar roidle-servidor.jar estado
              Las cuentas (sin las contraseñas), qué hace la caza y lo último del registro.
          java -jar roidle-servidor.jar
              Caza con ellas hasta que se detenga.
          --carpeta DIR
              Dónde guarda todo. Si no se dice: la del servicio del sistema o ~/roidle-servidor.
        El juego deja 4 cuentas por persona: las del servidor no las conectes también desde el celular.
    """.trimIndent()

    /** La versión del programa: la del archivo (la corrida que lo compiló) o «dev». */
    val version: String get() = Programa::class.java.`package`?.implementationVersion ?: "dev"

    /**
     * Corre la orden de [args] y devuelve con qué terminó ([LISTO] o [FALTA_ALGO]). [entorno]: las variables del sistema; [interactivo]: hay
     * alguien escribiendo (para explicar qué pegar).
     */
    fun correr(args: List<String>, entrada: InputStream, salida: PrintStream, entorno: Map<String, String>, interactivo: Boolean = false): Int {
        val resto = ArrayList<String>()
        var elegida: String? = null
        var i = 0
        while (i < args.size) {
            if (args[i] == "--carpeta") {
                elegida = args.getOrNull(i + 1) ?: run { salida.println("Falta la carpeta después de --carpeta."); return FALTA_ALGO }
                i += 2
            } else {
                resto += args[i]
                i++
            }
        }
        val carpeta = carpeta(elegida, entorno)
        return when (resto.firstOrNull() ?: "cazar") {
            "cazar" -> cazar(carpeta, salida)
            "cuentas" -> cuentas(carpeta, resto.getOrNull(1), entrada, salida, interactivo)
            "estado" -> estado(carpeta, salida)
            "ayuda", "--help", "-h" -> { salida.println(AYUDA); LISTO }
            "version", "--version" -> { salida.println(version); LISTO }
            else -> { salida.println("No conozco «${resto.first()}».\n\n$AYUDA"); FALTA_ALGO }
        }
    }

    /**
     * La carpeta del programa: la que se le dice ([elegida]), la de `ROIDLE_CARPETA`, la del servicio del sistema (`STATE_DIRECTORY`, que
     * pone systemd) o `~/roidle-servidor`.
     */
    fun carpeta(elegida: String?, entorno: Map<String, String>): File =
        File(elegida ?: entorno["ROIDLE_CARPETA"] ?: entorno["STATE_DIRECTORY"]?.substringBefore(':')
            ?: ((entorno["HOME"] ?: ".") + "/roidle-servidor")).absoluteFile

    /** Crea la carpeta, si falta, y la deja solo para su usuario (tiene tus contraseñas). */
    private fun prepararCarpeta(c: File) {
        c.mkdirs()
        try { Files.setPosixFilePermissions(c.toPath(), PosixFilePermissions.fromString("rwx------")) } catch (e: Exception) { }
    }

    private fun cuentas(carpeta: File, archivo: String?, entrada: InputStream, salida: PrintStream, interactivo: Boolean): Int {
        val texto = if (archivo != null) {
            val f = File(archivo)
            if (!f.isFile) { salida.println("No encuentro $archivo."); return FALTA_ALGO }
            f.readText()
        } else {
            if (interactivo) salida.println("Pega lo que copiaste en el celular con Ajustes › Cuentas › «Guardar tus cuentas» (solo las que van " +
                "al servidor, hasta ${CuentasDelServidor.MAXIMO}) y termina con Ctrl+D:")
            entrada.readBytes().toString(Charsets.UTF_8)
        }
        prepararCarpeta(carpeta)
        val almacenes = AlmacenesEnArchivos(carpeta)
        return when (val r = CuentasDelServidor.poner(almacenes, texto)) {
            is CuentasDelServidor.Resultado.NoSePuede -> { salida.println(r.motivo); FALTA_ALGO }
            is CuentasDelServidor.Resultado.Puestas -> {
                salida.println(CuentasDelServidor.resumen(almacenes))
                salida.println("No las conectes también desde el celular: entre los dos, el juego deja ${CuentasDelServidor.MAXIMO} cuentas por persona.")
                if (archivo != null) salida.println("Ya quedaron guardadas. Borra $archivo: tiene las contraseñas.")
                LISTO
            }
        }
    }

    private fun estado(carpeta: File, salida: PrintStream): Int {
        salida.println("RO Idle · servidor $version · $carpeta")
        if (!carpeta.isDirectory) {
            salida.println("Todavía no hay nada. Pon tus cuentas con: java -jar roidle-servidor.jar cuentas")
            return LISTO
        }
        salida.println(CuentasDelServidor.resumen(AlmacenesEnArchivos(carpeta)))
        File(carpeta, ESTADO).takeIf { it.isFile }?.let { salida.println("Ahora: " + it.readText().trim()) }
        val ultimas = RegistroDelServidor.ultimas(File(carpeta, REGISTRO), 15)
        if (ultimas.isNotEmpty()) {
            salida.println("Lo último del registro:")
            ultimas.forEach { salida.println("  $it") }
        }
        return LISTO
    }

    /** Caza con las cuentas guardadas hasta que la caza se detenga o el sistema cierre el programa. */
    private fun cazar(carpeta: File, salida: PrintStream): Int {
        prepararCarpeta(carpeta)
        val almacenes = AlmacenesEnArchivos(carpeta)
        CuentasDelServidor.problema(almacenes)?.let { salida.println(it); return FALTA_ALGO }
        BuildConfigLite.version = version
        BuildConfigLite.plataforma = "Servidor"
        val registro = RegistroDelServidor(File(carpeta, REGISTRO), salida)
        Registro.alAnotar = registro::linea
        val lado = LadoDelServidor(almacenes, registro, File(carpeta, ESTADO))
        val caza = Caza(almacenes, lado)
        val cerrando = AtomicBoolean(false)
        val porElSistema = AtomicBoolean(false)
        val manejadorDeAntes = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { hilo, e ->
            registro.linea(falla(hilo.name, e))
            e.printStackTrace()
            // Mientras se cierra ya no: el cierre termina solo (y salir desde ahí lo dejaría esperando para siempre).
            if (!cerrando.get()) exitProcess(FALLA)
        }
        // El sistema lo cierra (al apagar la máquina, al actualizarlo): las cuentas se despiden del juego y el registro queda escrito.
        val cierre = Thread({
            cerrando.set(true)
            if (!lado.terminada) {
                porElSistema.set(true)
                caza.alCerrar(CERRADO)
            }
            val listas = caza.esperarDespedidas(ESPERA_AL_CERRAR)
            if (porElSistema.get()) registro.linea(despedida(listas))
            registro.cerrar()
        }, "cierre")
        Runtime.getRuntime().addShutdownHook(cierre)
        registro.linea("RO Idle · servidor $version: arranca la caza (carpeta $carpeta).")
        // La traducción del propio juego, leída antes de que llegue la primera misión (como el celular al arrancar).
        CatalogoOficial.precargar()
        caza.arrancarSiNoAnda(null)
        lado.esperarQueTermine()
        // Lo cerró el sistema: el resto lo hace el cierre.
        if (porElSistema.get()) return LISTO
        // La caza se detuvo sola: las cuentas se despiden, el registro queda escrito y todo queda como estaba (así también corre dentro
        // de las pruebas, v1.312).
        caza.esperarDespedidas(ESPERA_AL_CERRAR)
        registro.linea("La caza se detuvo (${Registro.motivoDeParada.ifBlank { "sin motivo" }}). El programa termina.")
        try { Runtime.getRuntime().removeShutdownHook(cierre) } catch (e: IllegalStateException) { return LISTO } // ya se está cerrando
        registro.cerrar()
        Registro.alAnotar = null
        Thread.setDefaultUncaughtExceptionHandler(manejadorDeAntes)
        return LISTO
    }

    /** La línea del registro de una falla que nadie atrapó. */
    fun falla(hilo: String, e: Throwable): String =
        "Falla inesperada en «$hilo»: ${e.javaClass.simpleName}${e.message?.let { " · $it" } ?: ""}. El programa se cierra y el sistema lo vuelve a arrancar."

    /** La última línea del registro cuando el sistema cierra el programa: si las cuentas alcanzaron a despedirse del juego. */
    fun despedida(listas: Boolean): String =
        if (listas) "$CERRADO Las cuentas se despidieron del juego."
        else "$CERRADO Las cuentas no alcanzaron a despedirse del juego: las suelta solo en un rato."
}
