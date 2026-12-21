package roidle.servidor

import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Lo que el programa toca de la máquina fuera de su carpeta (v1.313): para instalarse como servicio del sistema y para decir en `estado`
 * cómo va el servicio, lo que salió de la máquina y (v1.314) en qué nube está y cuánta memoria usa. En las pruebas es de mentira: corren
 * como root en las sesiones de Claude y no pueden instalar nada de verdad.
 */
interface Maquina {
    /** Desde dónde están los archivos del sistema (`/`; en las pruebas, una carpeta cualquiera). */
    val raiz: File

    /** Si el programa corre como root (con `sudo`), que es lo que hace falta para instalarlo. */
    val esRoot: Boolean

    /** Corre [orden] mostrando lo que dice; devuelve con qué terminó. */
    fun correr(orden: List<String>): Int

    /** Corre [orden] y devuelve lo que dijo, o null si no terminó bien (o no existe). */
    fun leer(orden: List<String>): String?

    /** Un archivo del sistema, como `/etc/systemd/system/roidle.service`, desde [raiz]. */
    fun archivo(camino: String): File = File(raiz, camino.removePrefix("/"))

    /** La zona horaria de la máquina, como «America/Mexico_City» (null si no se sabe). */
    fun zona(): String? = leer(listOf("timedatectl", "show", "--property=Timezone", "--value"))?.takeIf { it.isNotBlank() }

    /** Cómo está el servicio del programa: `active`, `activating`, `inactive`, `failed`… (null si no se sabe). */
    fun servicio(): String? = leer(listOf("systemctl", "show", Instalacion.USUARIO, "--property=ActiveState", "--value"))?.takeIf { it.isNotBlank() }

    /** El procesador (v1.314): `aarch64` (ARM, como las Ampere de Oracle) o `x86_64` (AMD o Intel); null si no se sabe. */
    fun arquitectura(): String? = leer(listOf("uname", "-m"))?.takeIf { it.isNotBlank() }

    /** La máquina de verdad. */
    object DeVerdad : Maquina {
        override val raiz = File("/")

        override val esRoot: Boolean
            get() = try {
                // La línea «Uid:» de /proc/self/status: el real y el efectivo; con sudo, los dos son 0.
                File("/proc/self/status").readLines().first { it.startsWith("Uid:") }.split(Regex("\\s+"))[2] == "0"
            } catch (e: Exception) { System.getProperty("user.name") == "root" }

        override fun correr(orden: List<String>): Int = try {
            val p = ProcessBuilder(orden).inheritIO().start()
            if (p.waitFor(2, TimeUnit.MINUTES)) p.exitValue() else { p.destroyForcibly(); 124 }
        } catch (e: Exception) { 127 }

        override fun leer(orden: List<String>): String? = try {
            val p = ProcessBuilder(orden).redirectErrorStream(true).start()
            val dijo = p.inputStream.readBytes().toString(Charsets.UTF_8)
            if (p.waitFor(30, TimeUnit.SECONDS) && p.exitValue() == 0) dijo.trim() else null
        } catch (e: Exception) { null }
    }
}
