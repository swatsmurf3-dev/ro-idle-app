package roidle.servidor

import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.util.concurrent.TimeUnit
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.313 (fase 11.2 del plan): el programa como servicio del sistema. `instalar` deja el usuario, el programa, su carpeta, el servicio y
 * la orden `roidle`; con un archivo nuevo lo actualiza y, si cazaba, vuelve a arrancar la caza; `desinstalar` lo quita todo. En una
 * máquina de mentira ([MaquinaDeMentira]): las órdenes se anotan y no se corren. El servicio lo revisa `systemd-analyze` (si está), y la
 * orden `roidle` corre de verdad con un `sudo` y un `systemctl` de mentira.
 */
class InstalacionTest {
    @get:Rule val tmp = TemporaryFolder()

    private lateinit var maquina: MaquinaDeMentira
    private lateinit var jar: File
    private val dicho = ByteArrayOutputStream()
    private val dijo get() = dicho.toString("UTF-8").also { dicho.reset() }

    /** El Java que pone en el servicio en una máquina sin `/usr/bin/java`: el que corre las pruebas. */
    private val java = File(System.getProperty("java.home"), "bin/java").path

    @Before fun preparar() {
        maquina = MaquinaDeMentira(tmp.newFolder("raiz"))
        jar = File(tmp.newFolder("bajado"), "roidle-servidor-v300.jar").apply { writeText("el programa v300") }
    }

    private fun instalacion() = Instalacion(maquina, PrintStream(dicho, true, "UTF-8"))
    private fun archivo(camino: String) = maquina.archivo(camino)
    private fun permisos(f: File) = PosixFilePermissions.toString(Files.getPosixFilePermissions(f.toPath()))
    private fun todo(): List<String> = maquina.raiz.walk().filter { it.isFile }.map { it.relativeTo(maquina.raiz).path }.sorted().toList()

    private val crearUsuario = "useradd --system --user-group --home-dir /var/lib/roidle --no-create-home --shell /usr/sbin/nologin roidle"
    private val prepararCarpeta = "install -d -o roidle -g roidle -m 700 /var/lib/roidle"

    @Test fun `instalarlo - el usuario, el programa, su carpeta, el servicio y la orden roidle`() {
        val enLaSesion = File(Instalacion.PROGRAMA).exists()
        assertEquals(Programa.LISTO, instalacion().instalar(jar, "America/Mexico_City"))
        assertEquals(listOf(MaquinaDeMentira.COMO_VA, "id -u roidle", crearUsuario, prepararCarpeta, "timedatectl set-timezone America/Mexico_City",
            "systemctl daemon-reload", "systemctl enable --quiet roidle"), maquina.ordenes)
        assertEquals("""
            Listo: el programa quedó instalado como servicio del sistema.
            Ahora pon tus cuentas: roidle cuentas (pegas lo que copiaste en el celular y terminas con Ctrl+D). Ahí arranca la caza.
            roidle-servidor-v300.jar ya no hace falta: el programa quedó en /opt/roidle/roidle-servidor.jar.
            """.trimIndent() + "\n", dijo)
        assertEquals(listOf("etc/systemd/system/roidle.service", "opt/roidle/roidle-servidor.jar", "usr/local/bin/roidle"), todo())
        assertEquals("el programa v300", archivo(Instalacion.PROGRAMA).readText())
        assertEquals("rw-r--r--", permisos(archivo(Instalacion.PROGRAMA)))
        assertEquals("rwxr-xr-x", permisos(archivo("/opt/roidle")))
        assertEquals(Instalacion.servicio(java), archivo(Instalacion.SERVICIO).readText())
        assertEquals("rw-r--r--", permisos(archivo(Instalacion.SERVICIO)))
        assertEquals(Instalacion.orden(java), archivo(Instalacion.ORDEN).readText())
        assertEquals("rwxr-xr-x", permisos(archivo(Instalacion.ORDEN)))
        // Fuera de su máquina no tocó nada.
        assertEquals(enLaSesion, File(Instalacion.PROGRAMA).exists())
    }

    @Test fun `con el Java del sistema - el servicio y la orden usan ese, que sigue a sus actualizaciones`() {
        archivo("/usr/bin/java").apply { parentFile.mkdirs(); writeText("") }
        assertEquals(Programa.LISTO, instalacion().instalar(jar, "America/Bogota"))
        assertEquals(Instalacion.servicio("/usr/bin/java"), archivo(Instalacion.SERVICIO).readText())
        assertTrue(archivo(Instalacion.ORDEN).readText().contains("sudo -u roidle /usr/bin/java "))
    }

    @Test fun `actualizarlo mientras caza - lo reemplaza y vuelve a arrancar la caza con el nuevo`() {
        instalacion().instalar(jar, "America/Mexico_City")
        dijo; maquina.ordenes.clear()
        maquina.dicen["id -u roidle"] = "998"
        maquina.dicen[MaquinaDeMentira.COMO_VA] = "active"
        maquina.dicen[MaquinaDeMentira.ZONA] = "America/Mexico_City"
        val nuevo = File(tmp.newFolder("otro"), "roidle-servidor-v301.jar").apply { writeText("el programa v301") }
        assertEquals(Programa.LISTO, instalacion().instalar(nuevo, null))
        assertEquals(listOf(MaquinaDeMentira.COMO_VA, "id -u roidle", prepararCarpeta, "systemctl daemon-reload", "systemctl enable --quiet roidle",
            "systemctl reset-failed roidle", "systemctl restart roidle", MaquinaDeMentira.ZONA), maquina.ordenes)
        assertEquals("""
            Listo: el programa quedó actualizado.
            La caza volvió a arrancar con el programa nuevo. Para ver cómo va: roidle
            roidle-servidor-v301.jar ya no hace falta: el programa quedó en /opt/roidle/roidle-servidor.jar.
            """.trimIndent() + "\n", dijo)
        assertEquals("el programa v301", archivo(Instalacion.PROGRAMA).readText())
        assertFalse(archivo(Instalacion.PROGRAMA + ".nuevo").exists())
    }

    @Test fun `actualizarlo parado - queda parado, y con el mismo archivo no dice que se puede borrar`() {
        instalacion().instalar(jar, "America/Mexico_City")
        archivo("/var/lib/roidle/secreto/cuentas.json").apply { parentFile.mkdirs(); writeText("{}") }
        dijo; maquina.ordenes.clear()
        maquina.dicen[MaquinaDeMentira.COMO_VA] = "failed"
        maquina.dicen[MaquinaDeMentira.ZONA] = "America/Mexico_City"
        assertEquals(Programa.LISTO, instalacion().instalar(archivo(Instalacion.PROGRAMA), null))
        assertEquals("Listo: el programa quedó actualizado.\nLa caza está parada; para que siga: roidle arrancar\n", dijo)
        assertFalse(maquina.ordenes.any { "restart" in it }, maquina.ordenes.toString())
        assertEquals("el programa v300", archivo(Instalacion.PROGRAMA).readText())
    }

    @Test fun `sin zona y la máquina en UTC - dice cómo poner la tuya`() {
        maquina.dicen[MaquinaDeMentira.ZONA] = "Etc/UTC"
        assertEquals(Programa.LISTO, instalacion().instalar(jar, null))
        assertTrue(dijo.endsWith(Instalacion.SIN_ZONA + "\n"))
        assertFalse(maquina.ordenes.any { it.startsWith("timedatectl set-timezone") })
        // Si no se sabe la zona, también.
        maquina.dicen.remove(MaquinaDeMentira.ZONA)
        instalacion().instalar(jar, null)
        assertTrue(dijo.endsWith(Instalacion.SIN_ZONA + "\n"))
        assertTrue(Instalacion.esUtc("UTC") && Instalacion.esUtc("Etc/UTC") && !Instalacion.esUtc("America/Mexico_City"))
    }

    @Test fun `sin sudo, desde otro archivo o con una zona que no existe - no toca nada`() {
        maquina.esRoot = false
        assertEquals(Programa.FALTA_ALGO, instalacion().instalar(jar, "America/Mexico_City"))
        assertEquals("Para instalarlo hace falta sudo: sudo java -jar roidle-servidor-v300.jar instalar --zona America/Mexico_City (con tu zona).\n", dijo)
        assertEquals(Programa.FALTA_ALGO, instalacion().desinstalar())
        assertEquals("Para quitarlo hace falta sudo: sudo java -jar /opt/roidle/roidle-servidor.jar desinstalar\n", dijo)
        maquina.esRoot = true
        for (otro in listOf(tmp.newFolder("clases"), tmp.newFile("roidle.txt"), File(tmp.root, "no-esta.jar"))) {
            assertEquals(Programa.FALTA_ALGO, instalacion().instalar(otro, null))
            assertEquals("Se instala desde el archivo del programa (roidle-servidor-vNNN.jar), no desde $otro.\n", dijo)
        }
        for (zona in listOf("-06:00", "Mexico", "America/Ciudad_Inventada", "UTC")) {
            assertEquals(Programa.FALTA_ALGO, instalacion().instalar(jar, zona))
            assertTrue(dijo.startsWith("No conozco la zona «$zona»."))
        }
        assertTrue(Instalacion.zonaValida("America/Mexico_City") && Instalacion.zonaValida("Etc/UTC"))
        assertEquals(emptyList(), maquina.ordenes)
        assertEquals(emptyList(), todo())
    }

    @Test fun `un paso que falla - dice cuál y sale con 1 (el sistema lo vuelve a intentar)`() {
        maquina.terminan["useradd"] = 9
        assertEquals(Programa.FALLA, instalacion().instalar(jar, "America/Mexico_City"))
        assertEquals("No pude crear el usuario roidle ($crearUsuario terminó con 9).\n", dijo)
        assertEquals(emptyList(), todo())
        maquina.terminan.clear()
        maquina.terminan["systemctl enable"] = 1
        assertEquals(Programa.FALLA, instalacion().instalar(jar, "America/Mexico_City"))
        assertEquals("No pude que arranque con la máquina (systemctl enable --quiet roidle terminó con 1).\n", dijo)
    }

    @Test fun `desinstalar - lo quita todo, también la carpeta con tus cuentas`() {
        assertEquals(Programa.LISTO, instalacion().instalar(jar, "America/Mexico_City"))
        archivo("/var/lib/roidle/secreto/cuentas.json").apply { parentFile.mkdirs(); writeText("{}") }
        dijo; maquina.ordenes.clear()
        assertEquals(Programa.LISTO, instalacion().desinstalar())
        assertEquals("Listo: se quitaron el servicio, el programa, la orden roidle y la carpeta con tus cuentas (/var/lib/roidle).\n", dijo)
        assertEquals(listOf("systemctl disable --now --quiet roidle", "systemctl daemon-reload", "systemctl reset-failed roidle", "userdel roidle"),
            maquina.ordenes)
        assertEquals(emptyList(), todo())
        assertFalse(archivo("/opt/roidle").exists() || archivo(Instalacion.CARPETA).exists())
        assertEquals(Programa.LISTO, instalacion().desinstalar())
        assertEquals("No estaba instalado.\n", dijo)
    }

    @Test fun `el servicio - lo que hace al terminar el programa y que systemd lo entiende`() {
        val texto = Instalacion.servicio(java)
        val lineas = texto.lines()
        assertTrue("ExecStart=$java -Xmx256m -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError -Dfile.encoding=UTF-8 -jar /opt/roidle/roidle-servidor.jar" in lineas)
        for (l in listOf("User=roidle", "StateDirectory=roidle", "StateDirectoryMode=0700", "Restart=on-failure", "RestartPreventExitStatus=2",
            "SuccessExitStatus=143", "WantedBy=multi-user.target")) assertTrue(l in lineas, l)
        // Sale con 1 si algo falla (vuelve), con 2 si falta algo (no vuelve) y con 0 si la caza se detuvo (no vuelve).
        assertEquals(listOf(0, 1, 2), listOf(Programa.LISTO, Programa.FALLA, Programa.FALTA_ALGO))
        val analizar = listOf("/usr/bin/systemd-analyze", "/bin/systemd-analyze").map(::File).firstOrNull { it.canExecute() }
        assumeTrue("Esta máquina no tiene systemd-analyze", analizar != null)
        val unidad = File(tmp.newFolder("unidad"), "roidle.service").apply { writeText(texto) }
        val p = ProcessBuilder(analizar!!.path, "verify", "--man=no", unidad.path).redirectErrorStream(true).start()
        val dijo = p.inputStream.readBytes().toString(Charsets.UTF_8)
        assertTrue(p.waitFor(60, TimeUnit.SECONDS))
        assertEquals(0, p.exitValue(), dijo)
        // Sin avisos sobre el servicio (una clave mal escrita solo avisa).
        assertEquals(emptyList(), dijo.lines().filter { "roidle.service" in it }, dijo)
    }

    /** Lo que hizo la orden `roidle`: con qué terminó, lo que dijo y lo que les pidió a `sudo`. */
    private class Hecho(val sale: Int, val dijo: String, val pedido: List<String>)

    @Test fun `la orden roidle - qué corre cada una`() {
        assumeTrue(File("/bin/sh").canExecute())
        val bin = tmp.newFolder("bin")
        val anotado = File(tmp.root, "anotado.txt")
        val alPrograma = File(tmp.root, "al-programa.txt")
        // Un sudo de mentira: anota lo que le piden y no corre nada. Al programa (`-jar`) le pasa lo que recibe y sale con SALE.
        File(bin, "sudo").apply {
            writeText("""
                |#!/bin/sh
                |echo "sudo ${'$'}*" >> "${anotado.path}"
                |case "${'$'}*" in *" -jar "*) cat > "${alPrograma.path}"; exit ${'$'}{SALE:-0} ;; esac
                |exit 0
                |""".trimMargin())
            setExecutable(true)
        }
        // Un systemctl de mentira (sin sudo solo se pregunta cómo está el servicio).
        File(bin, "systemctl").apply { writeText("#!/bin/sh\necho \"${'$'}{ESTADO:-inactive}\"\n"); setExecutable(true) }
        val orden = File(tmp.root, "roidle").apply { writeText(Instalacion.orden("/usr/bin/java")) }

        fun roidle(vararg args: String, sale: Int = 0, estado: String = "active", pegado: String = ""): Hecho {
            anotado.delete(); alPrograma.delete()
            val pb = ProcessBuilder(listOf("/bin/sh", orden.path) + args).redirectErrorStream(true).directory(tmp.root)
            pb.environment().putAll(mapOf("PATH" to "${bin.path}:/usr/bin:/bin", "SALE" to "$sale", "ESTADO" to estado))
            val p = pb.start()
            p.outputStream.use { it.write(pegado.toByteArray()) }
            val dijo = p.inputStream.readBytes().toString(Charsets.UTF_8)
            assertTrue(p.waitFor(30, TimeUnit.SECONDS))
            return Hecho(p.exitValue(), dijo, if (anotado.exists()) anotado.readLines() else emptyList())
        }

        val programa = "sudo -u roidle /usr/bin/java -Dfile.encoding=UTF-8 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -jar " +
            "/opt/roidle/roidle-servidor.jar --carpeta /var/lib/roidle"
        // Sin nada, cómo va; lo demás que no es suyo, al programa.
        assertEquals(listOf("$programa estado"), roidle().pedido)
        assertEquals(listOf("$programa estado"), roidle("estado").pedido)
        assertEquals(listOf("$programa ayuda"), roidle("ayuda").pedido)
        // Arrancar, parar y reiniciar van al servicio (arrancar también después de 5 fallas seguidas).
        roidle("arrancar").let {
            assertEquals(listOf("sudo systemctl reset-failed roidle", "sudo systemctl start roidle"), it.pedido)
            assertEquals("La caza arrancó. Para ver cómo va: roidle\n", it.dijo)
        }
        assertEquals(listOf("sudo systemctl stop roidle"), roidle("parar").pedido)
        assertEquals(listOf("sudo systemctl reset-failed roidle", "sudo systemctl restart roidle"), roidle("reiniciar").pedido)
        assertEquals(listOf("sudo -u roidle tail -n 40 -F /var/lib/roidle/registro.log"), roidle("registro").pedido)
        // Cazar, solo el servicio.
        roidle("cazar").let {
            assertEquals(2, it.sale)
            assertEquals(emptyList(), it.pedido)
        }

        // Las cuentas pegadas: para la caza antes (si no, al cerrarse guardaría las de antes encima), se las pasa al programa y la arranca.
        val lista = "Wynlavain\tana_lopez1234\tK7mPq2xRt9Lb\n"
        roidle("cuentas", pegado = lista).let {
            assertEquals(0, it.sale, it.dijo)
            assertEquals(listOf("sudo systemctl stop roidle", "$programa cuentas", "sudo systemctl reset-failed roidle", "sudo systemctl start roidle"), it.pedido)
            assertEquals(lista, alPrograma.readText())
            assertEquals("Paro la caza mientras pones las cuentas.\nLa caza arrancó con ellas. Para ver cómo va: roidle\n", it.dijo)
        }
        // Si el programa no las acepta, la caza sigue con las de antes (o sigue parada si lo estaba).
        roidle("cuentas", sale = 2, pegado = lista).let {
            assertEquals(2, it.sale)
            assertEquals(listOf("sudo systemctl stop roidle", "$programa cuentas", "sudo systemctl start roidle"), it.pedido)
            assertTrue(it.dijo.endsWith("La caza sigue con las cuentas de antes.\n"), it.dijo)
        }
        roidle("cuentas", sale = 2, estado = "inactive", pegado = lista).let {
            assertEquals(2, it.sale)
            assertEquals(listOf("sudo systemctl stop roidle", "$programa cuentas"), it.pedido)
            assertEquals("", it.dijo)
        }
        // Desde un archivo: lo lee la orden con tu usuario y se lo pasa al programa.
        val archivo = File(tmp.root, "cuentas.txt").apply { writeText(lista) }
        roidle("cuentas", "cuentas.txt", estado = "inactive").let {
            assertEquals(0, it.sale, it.dijo)
            assertEquals(listOf("sudo systemctl stop roidle", "$programa cuentas", "sudo systemctl reset-failed roidle", "sudo systemctl start roidle"), it.pedido)
            assertEquals(archivo.readText(), alPrograma.readText())
            assertEquals("Ya quedaron guardadas. Borra cuentas.txt: tiene las contraseñas.\nLa caza arrancó con ellas. Para ver cómo va: roidle\n", it.dijo)
        }
        roidle("cuentas", "no-esta.txt").let {
            assertEquals(2, it.sale)
            assertEquals("No puedo leer no-esta.txt.\n", it.dijo)
            assertEquals(emptyList(), it.pedido)
        }
    }
}
