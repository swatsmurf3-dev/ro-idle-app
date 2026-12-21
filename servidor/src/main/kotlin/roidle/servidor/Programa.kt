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
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess

/**
 * El programa del servidor (v1.311, fase 11.2 del plan): la misma caza del celular, sin pantalla, en una máquina siempre prendida (desde la
 * v1.314, una gratis de Oracle Cloud; los pasos, en SERVIDOR.md). Sus órdenes están en [AYUDA]. Tus cuentas, lo guardado, el estado y el
 * registro quedan en su carpeta ([carpeta]), que solo lee su usuario.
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
        Instalado como servicio del sistema (los pasos, en SERVIDOR.md):
          roidle cuentas [ARCHIVO]
              Pone tus cuentas: lo que copias en el celular con Ajustes › «Guardar tus cuentas» (como lista o como tabla), solo
              las que van al servidor, hasta 4. Sin ARCHIVO, pégalo y termina con Ctrl+D. Reemplaza a las de antes y arranca la caza
              con ellas.
          roidle
              Cómo va: el servicio, lo que salió de la máquina (en Oracle, también la memoria que usa), las cuentas (sin las
              contraseñas), qué hace la caza y lo último del registro.
          roidle registro
              El registro mientras se escribe (Ctrl+C para dejar de verlo).
          roidle parar · roidle arrancar · roidle reiniciar
              La caza del servicio. Arranca sola al prender la máquina y vuelve si algo falla.
          sudo java -jar roidle-servidor-vNNN.jar instalar [--zona ZONA]
              Lo instala o, con un archivo nuevo, lo actualiza (si cazaba, vuelve a arrancar con él). ZONA: la tuya, como
              America/Mexico_City (la lista: timedatectl list-timezones); con ella van los días de la caza y las horas del registro.
          sudo java -jar /opt/roidle/roidle-servidor.jar desinstalar
              Lo quita todo, también tus cuentas de la máquina.
        Sin instalarlo:
          java -jar roidle-servidor.jar cuentas [ARCHIVO]   ·   java -jar roidle-servidor.jar estado
          java -jar roidle-servidor.jar
              Caza con ellas hasta que se detenga.
          --carpeta DIR
              Dónde guarda todo. Si no se dice: la del servicio del sistema o ~/roidle-servidor.
        El juego deja 4 cuentas por persona: las del servidor no las conectes también desde el celular.
    """.trimIndent()

    /** La versión del programa: la del archivo (la corrida que lo compiló) o «dev». */
    val version: String get() = Programa::class.java.`package`?.implementationVersion ?: "dev"

    /** La máquina donde corre (v1.313; en las pruebas, una de mentira: no se instala nada de verdad). */
    @Volatile internal var maquina: Maquina = Maquina.DeVerdad

    /** El archivo del programa que corre (el `.jar`), el que instala `instalar`. */
    @Volatile internal var programaPropio: () -> File = { File(Programa::class.java.protectionDomain.codeSource.location.toURI()) }

    /**
     * Corre la orden de [args] y devuelve con qué terminó ([LISTO], [FALTA_ALGO] o, si falla un paso de `instalar`, [FALLA]). [entorno]: las
     * variables del sistema; [interactivo]: hay alguien escribiendo (para explicar qué pegar).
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
            "instalar" -> instalar(resto.drop(1), salida)
            "desinstalar" -> Instalacion(maquina, salida).desinstalar()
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

    /** Si el programa está instalado como servicio del sistema (v1.313). */
    private fun instalado(): Boolean = maquina.archivo(Instalacion.SERVICIO).isFile

    /** Si [carpeta] es la del servicio del sistema. */
    private fun delServicio(carpeta: File): Boolean = carpeta == maquina.archivo(Instalacion.CARPETA).absoluteFile

    /** Cómo se ponen las cuentas en [carpeta]: en la del servicio, con la orden `roidle`. */
    private fun ponerlas(carpeta: File): String = if (delServicio(carpeta)) "roidle cuentas" else CuentasDelServidor.PONERLAS

    private fun instalar(args: List<String>, salida: PrintStream): Int {
        var zona: String? = null
        var i = 0
        while (i < args.size) {
            if (args[i] == "--zona") {
                zona = args.getOrNull(i + 1) ?: run { salida.println("Falta la zona después de --zona: la tuya, como America/Mexico_City."); return FALTA_ALGO }
                i += 2
            } else {
                salida.println("No conozco «${args[i]}». Es: sudo java -jar roidle-servidor-vNNN.jar instalar --zona America/Mexico_City (con tu zona)")
                return FALTA_ALGO
            }
        }
        return Instalacion(maquina, salida).instalar(programaPropio(), zona)
    }

    private fun cuentas(carpeta: File, archivo: String?, entrada: InputStream, salida: PrintStream, interactivo: Boolean): Int {
        if (instalado() && !delServicio(carpeta)) {
            salida.println("El programa está instalado como servicio del sistema y caza con las cuentas de su carpeta. Ponlas con: roidle cuentas")
            return FALTA_ALGO
        }
        val texto = if (archivo != null) {
            val f = File(archivo)
            if (!f.isFile) { salida.println("No encuentro $archivo."); return FALTA_ALGO }
            f.readText()
        } else {
            if (interactivo) salida.println("Pega lo que copiaste en el celular con Ajustes › «Guardar tus cuentas» (solo las que van " +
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
        if (instalado()) laMaquina(salida)
        if (!carpeta.isDirectory) {
            salida.println("Todavía no hay nada. Pon tus cuentas con: ${ponerlas(carpeta)}")
            return LISTO
        }
        salida.println(CuentasDelServidor.resumen(AlmacenesEnArchivos(carpeta), ponerlas(carpeta)))
        File(carpeta, ESTADO).takeIf { it.isFile }?.let { salida.println("Ahora: " + it.readText().trim()) }
        val ultimas = RegistroDelServidor.ultimas(File(carpeta, REGISTRO), 15)
        if (ultimas.isNotEmpty()) {
            salida.println("Lo último del registro:")
            ultimas.forEach { salida.println("  $it") }
        }
        return LISTO
    }

    /**
     * Con el programa instalado (v1.313): cómo va el servicio, la hora de la máquina y lo que salió de ella. v1.314: con lo que da gratis
     * su nube ([Nube]) y, en Oracle, si la podría contar como inactiva ([enOracle]).
     */
    private fun laMaquina(salida: PrintStream) {
        salida.println("El servicio del sistema: ${comoVa(maquina.servicio())}.")
        maquina.zona()?.let { salida.println(if (Instalacion.esUtc(it)) Instalacion.SIN_ZONA else "La máquina va con la hora de $it.") }
        val nube = Nube.de(maquina)
        val red = maquina.archivo("/proc/net/dev")
        val encendida = maquina.archivo("/proc/uptime")
        if (red.canRead() && encendida.canRead()) salidaDeLaMaquina(red.readText(), encendida.readText(), nube)?.let(salida::println)
        if (nube == Nube.ORACLE) {
            val meminfo = maquina.archivo("/proc/meminfo").takeIf { it.canRead() }?.readText()
            enOracle(maquina.arquitectura(), meminfo)?.let(salida::println)
        }
    }

    /** Cómo va el servicio, por su estado en systemd ([Maquina.servicio]). */
    fun comoVa(servicio: String?): String = when (servicio) {
        "active", "reloading" -> "anda"
        "activating" -> "arrancando"
        "deactivating" -> "parando"
        "inactive" -> "parado; para que cace: roidle arrancar"
        "failed" -> "detenido: le faltó algo o algo falló (abajo, las cuentas y lo último del registro); para que vuelva: roidle arrancar"
        null -> "no sé cómo está (systemctl status roidle)"
        else -> servicio
    }

    /**
     * Lo que salió de la máquina por la red desde que arrancó y, a ese ritmo, cuánto sería al mes. [netDev]: `/proc/net/dev` (lo que
     * mandó cada interfaz, sin la de la propia máquina, `lo`); [uptime]: `/proc/uptime` (los segundos desde que arrancó); [nube]: la de la
     * máquina (v1.314), para decir lo que da gratis (null: nada). Cuenta todo lo que sale, también lo que la nube no cobra: si entra, entra.
     * Null si no se entiende.
     */
    fun salidaDeLaMaquina(netDev: String, uptime: String, nube: Nube?): String? {
        val porInterfaz = netDev.lines().mapNotNull { l ->
            val partes = l.split(':', limit = 2)
            if (partes.size != 2 || partes[0].trim() == "lo") null
            else partes[1].trim().split(Regex("\\s+")).getOrNull(8)?.toLongOrNull()
        }
        if (porInterfaz.isEmpty()) return null
        val bytes = porInterfaz.sum()
        val segundos = uptime.trim().split(Regex("\\s+")).firstOrNull()?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
        val gratis = nube?.let { " (${it.nombre} da ${tamano(it.gratisAlMes)} al mes gratis)" } ?: ""
        val salio = "Salieron de la máquina ${tamano(bytes)} en ${duracion(segundos)}"
        if (segundos < 6 * 3600.0) return "$salio; en unas horas se ve cuánto sería al mes$gratis."
        val alMes = (bytes / segundos * 30 * 86_400).toLong()
        val ritmo = "$salio; a ese ritmo, unos ${tamano(alMes)} al mes"
        return when {
            nube == null || alMes <= nube.gratisAlMes -> "$ritmo$gratis."
            else -> "$ritmo: pasa de ${tamano(nube.gratisAlMes)}, lo que ${nube.nombre} da gratis al mes; lo de más se cobra."
        }
    }

    private const val GB = 1L shl 30
    private const val TB = 1L shl 40

    /** [bytes] en KB, MB, GB o TB (de 1.024), con coma decimal. */
    fun tamano(bytes: Long): String {
        val mb = bytes / 1_048_576.0
        return when {
            bytes < 1_048_576L -> "${(bytes + 512) / 1024} KB"
            mb < 10.0 -> "${decimal(mb)} MB"
            bytes < GB -> "${Math.round(mb)} MB"
            bytes < TB -> "${decimal(bytes / GB.toDouble())} GB"
            else -> "${decimal(bytes / TB.toDouble())} TB"
        }
    }

    /** Debajo de este % de memoria en uso, `roidle` avisa en una ARM de Oracle (v1.314): Oracle mira el 20 %, y así queda margen. */
    const val MEMORIA_JUSTA = 25

    /**
     * En una máquina gratis de Oracle (v1.314): si la podría contar como inactiva. Oracle puede quitar las que pasan 7 días con el
     * procesador, la red y, en las ARM (Ampere A1), la memoria por debajo del 20 %, y la caza casi no usa procesador ni red: en una ARM,
     * lo que la salva es la memoria (con 1 GB, el sistema y el programa pasan del 20 %); en una AMD, nada. [arquitectura]: la de
     * [Maquina.arquitectura]; [meminfo]: `/proc/meminfo`. Null si no se sabe.
     */
    fun enOracle(arquitectura: String?, meminfo: String?): String? {
        if (arquitectura == "x86_64") return "Oracle te puede quitar esta máquina gratis por poco uso: en las AMD cuentan el procesador y " +
            "la red, y la caza casi no los usa. Si la detiene, préndela en su consola y la caza arranca sola. En una ARM de 1 GB no pasa " +
            "(SERVIDOR.md)."
        val uso = meminfo?.let(::usoDeMemoria) ?: return null
        return if (uso >= MEMORIA_JUSTA) "La máquina usa el $uso % de su memoria (con más del 20 %, Oracle no la cuenta como inactiva)."
        else "Ojo: la máquina usa solo el $uso % de su memoria, y la caza casi no usa el procesador ni la red. Oracle te puede quitar una " +
            "máquina gratis que pasa 7 días con los tres por debajo del 20 %: con 1 GB de memoria queda arriba (cómo cambiarla, en SERVIDOR.md)."
    }

    /** El % de la memoria en uso según `/proc/meminfo`: la que no está disponible (MemTotal menos MemAvailable). Null si no se entiende. */
    fun usoDeMemoria(meminfo: String): Int? {
        fun kb(clave: String) = meminfo.lines().firstOrNull { it.startsWith("$clave:") }
            ?.substringAfter(':')?.trim()?.substringBefore(' ')?.toLongOrNull()
        val total = kb("MemTotal")?.takeIf { it > 0 } ?: return null
        val disponible = kb("MemAvailable")?.takeIf { it in 0..total } ?: return null
        return ((total - disponible) * 100 / total).toInt()
    }

    private fun decimal(x: Double): String = String.format(Locale.ROOT, "%.1f", x).removeSuffix(".0").replace('.', ',')

    private fun duracion(segundos: Double): String = when {
        segundos < 3600.0 -> "${(segundos / 60).toInt()} min"
        segundos < 2 * 86_400.0 -> (segundos / 3600).toInt().let { if (it == 1) "1 hora" else "$it horas" }
        else -> "${(segundos / 86_400).toInt()} días"
    }

    /** Caza con las cuentas guardadas hasta que la caza se detenga o el sistema cierre el programa. */
    private fun cazar(carpeta: File, salida: PrintStream): Int {
        if (instalado() && !delServicio(carpeta)) {
            salida.println("El programa está instalado como servicio del sistema y la caza la lleva él: roidle arrancar (y roidle parar). " +
                "Dos cazas con las mismas cuentas harían que el juego las eche.")
            return FALTA_ALGO
        }
        prepararCarpeta(carpeta)
        val almacenes = AlmacenesEnArchivos(carpeta)
        CuentasDelServidor.problema(almacenes, ponerlas(carpeta))?.let { salida.println(it); return FALTA_ALGO }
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
