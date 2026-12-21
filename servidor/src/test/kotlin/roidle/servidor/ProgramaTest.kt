package roidle.servidor

import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.app.Credenciales
import roidle.app.Preferencias
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.RedOkHttp
import roidle.nucleo.Cuenta
import roidle.nucleo.ListaDeCuentas
import roidle.nucleo.TusGrupos
import roidle.nucleo.VersionDelCliente
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.util.concurrent.Executors
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.311 (fase 11.2 del plan): el programa del servidor y sus órdenes. Pone tus cuentas, dice cómo va y, sin lo que hace falta, no caza y
 * sale con 2 (el sistema no lo vuelve a arrancar). v1.313: instalado como servicio del sistema, en una máquina de mentira.
 */
class ProgramaTest {
    @get:Rule val tmp = TemporaryFolder()

    private lateinit var maquina: MaquinaDeMentira
    private val programaDeAntes = Programa.programaPropio

    @Before fun enUnaMaquinaDeMentira() {
        maquina = MaquinaDeMentira(tmp.newFolder("raiz"), esRoot = false)
        Programa.maquina = maquina
    }

    @After fun laDeVerdad() {
        Programa.maquina = Maquina.DeVerdad
        Programa.programaPropio = programaDeAntes
    }

    private class Corrida(val sale: Int, val dijo: String)

    private fun correr(vararg args: String, entrada: String = "", entorno: Map<String, String> = emptyMap(), interactivo: Boolean = false): Corrida {
        val salida = ByteArrayOutputStream()
        val sale = Programa.correr(args.toList(), entrada.byteInputStream(), PrintStream(salida, true, "UTF-8"), entorno, interactivo)
        return Corrida(sale, salida.toString("UTF-8"))
    }

    private val carpeta get() = File(tmp.root, "servidor")

    private fun enSuCarpeta(vararg args: String, entrada: String = "", interactivo: Boolean = false) =
        correr("--carpeta", carpeta.path, *args, entrada = entrada, interactivo = interactivo)

    private fun permisos(f: File) = PosixFilePermissions.toString(Files.getPosixFilePermissions(f.toPath()))

    private val ana = ListaDeCuentas.Fila("ana_lopez1234", "K7mPq2xRt9Lb", "Wynlavain")
    private val bea = ListaDeCuentas.Fila("bea.ruiz", "0042-clave", "Beatrix")

    @Test fun `las pruebas no llegan al juego de verdad`() {
        // build.gradle.kts les pone un proxy que no existe: una caza que arrancara por error no conecta con nadie.
        val hilo = Executors.newSingleThreadExecutor()
        try {
            val r = RedOkHttp(hilo, alAbrir = {}, alRecibir = { _, _ -> }, alCerrar = { _, _, _ -> })
            assertFails { r.texto(VersionDelCliente.URL) }
        } finally {
            hilo.shutdownNow()
        }
    }

    @Test fun `la ayuda y la versión`() {
        for (orden in listOf("ayuda", "--help", "-h")) {
            val c = correr(orden)
            assertEquals(Programa.LISTO, c.sale)
            assertEquals(Programa.AYUDA + "\n", c.dijo)
        }
        assertTrue("cuentas [ARCHIVO]" in Programa.AYUDA && "4 cuentas por persona" in Programa.AYUDA)
        for (orden in listOf("roidle cuentas", "roidle registro", "roidle parar", "instalar [--zona ZONA]", "desinstalar", "SERVIDOR.md"))
            assertTrue(orden in Programa.AYUDA, orden)
        // Fuera del archivo (en las pruebas) no hay versión de la corrida.
        assertEquals("dev\n", correr("version").dijo)
    }

    @Test fun `lo que anota al fallar algo y cuando lo cierra el sistema`() {
        assertEquals("Falla inesperada en «pantalla»: IllegalStateException · se rompió. El programa se cierra y el sistema lo vuelve a arrancar.",
            Programa.falla("pantalla", IllegalStateException("se rompió")))
        assertEquals("Falla inesperada en «main»: NullPointerException. El programa se cierra y el sistema lo vuelve a arrancar.",
            Programa.falla("main", NullPointerException()))
        assertEquals("Se cerró el programa del servidor. Las cuentas se despidieron del juego.", Programa.despedida(true))
        assertEquals("Se cerró el programa del servidor. Las cuentas no alcanzaron a despedirse del juego: las suelta solo en un rato.",
            Programa.despedida(false))
    }

    @Test fun `una orden que no existe - dice cuáles hay y sale con 2`() {
        val c = correr("bailar")
        assertEquals(Programa.FALTA_ALGO, c.sale)
        assertTrue(c.dijo.startsWith("No conozco «bailar».") && Programa.AYUDA in c.dijo, c.dijo)
        assertEquals(Programa.FALTA_ALGO, correr("--carpeta").sale)
    }

    @Test fun `dónde guarda todo - la que se le dice, la del sistema o la de su usuario`() {
        val casa = mapOf("HOME" to "/home/roidle")
        assertEquals(File("/srv/ro"), Programa.carpeta("/srv/ro", casa + ("ROIDLE_CARPETA" to "/otra")))
        assertEquals(File("/otra"), Programa.carpeta(null, casa + ("ROIDLE_CARPETA" to "/otra") + ("STATE_DIRECTORY" to "/var/lib/roidle")))
        // systemd puede poner varias, separadas con «:»: la primera.
        assertEquals(File("/var/lib/roidle"), Programa.carpeta(null, casa + ("STATE_DIRECTORY" to "/var/lib/roidle:/var/lib/otra")))
        assertEquals(File("/home/roidle/roidle-servidor"), Programa.carpeta(null, casa))
        assertTrue(Programa.carpeta("relativa", casa).isAbsolute)
    }

    @Test fun `sin cuentas no caza - sale con 2 y deja la carpeta solo para su usuario`() {
        for (c in listOf(enSuCarpeta(), enSuCarpeta("cazar"))) {
            assertEquals(Programa.FALTA_ALGO, c.sale)
            assertEquals("No hay cuentas en el servidor. Ponlas con: java -jar roidle-servidor.jar cuentas\n", c.dijo)
        }
        assertEquals("rwx------", permisos(carpeta))
    }

    @Test fun `con más de 4 encendidas no caza - el juego deja 4 por persona`() {
        val s = AlmacenesEnArchivos(carpeta.apply { mkdirs() })
        (0 until 5).forEach { Credenciales.guardarCuenta(s, it, Cuenta("cuenta$it", "clave$it", "Pj$it")) }
        // Todas en el grupo 1 (sin esto, la caza toma el reparto de antes: «Solo la principal», y cazaría con una).
        Preferencias.guardarReparto(s, TusGrupos.Reparto())
        val c = enSuCarpeta("cazar")
        assertEquals(Programa.FALTA_ALGO, c.sale)
        assertTrue(c.dijo.startsWith("Hay 5 cuentas encendidas"), c.dijo)
    }

    @Test fun `cuentas pegadas - dice cuáles quedaron, sin las contraseñas, y que no van también en el celular`() {
        val c = enSuCarpeta("cuentas", entrada = ListaDeCuentas.lista(listOf(ana, bea)))
        assertEquals(Programa.LISTO, c.sale)
        assertEquals(
            """
            Cuentas en el servidor (2 de 4):
              1. Wynlavain · usuario an•••34 · Grupo 1, lo lleva
              2. Beatrix · usuario be•••iz · Grupo 1
            No las conectes también desde el celular: entre los dos, el juego deja 4 cuentas por persona.
            """.trimIndent() + "\n",
            c.dijo,
        )
        assertEquals(listOf(0, 1), Credenciales.lugaresGuardados(AlmacenesEnArchivos(carpeta)))
        assertEquals("rwx------", permisos(carpeta))
        // Con alguien escribiendo, primero explica qué pegar.
        val escrito = enSuCarpeta("cuentas", entrada = ListaDeCuentas.lista(listOf(bea)), interactivo = true)
        assertTrue(escrito.dijo.startsWith("Pega lo que copiaste en el celular con Ajustes › «Guardar tus cuentas»"), escrito.dijo)
        assertFalse(bea.contrasena in escrito.dijo)
    }

    @Test fun `cuentas desde un archivo - y recuerda borrarlo, que tiene las contraseñas`() {
        val archivo = tmp.newFile("cuentas.txt").apply { writeText(ListaDeCuentas.tabla(listOf(ana, bea))) }
        val c = enSuCarpeta("cuentas", archivo.path)
        assertEquals(Programa.LISTO, c.sale)
        assertTrue(c.dijo.endsWith("Ya quedaron guardadas. Borra ${archivo.path}: tiene las contraseñas.\n"), c.dijo)
        assertFalse(ana.contrasena in c.dijo || bea.contrasena in c.dijo)
        val noEsta = enSuCarpeta("cuentas", File(tmp.root, "no-esta.txt").path)
        assertEquals(Programa.FALTA_ALGO, noEsta.sale)
        assertTrue(noEsta.dijo.startsWith("No encuentro "), noEsta.dijo)
    }

    @Test fun `cuentas de más - no cambia nada y sale con 2`() {
        enSuCarpeta("cuentas", entrada = ListaDeCuentas.lista(listOf(ana, bea)))
        val cinco = (1..5).map { ListaDeCuentas.Fila("cuenta$it", "clave$it", "Pj$it") }
        val c = enSuCarpeta("cuentas", entrada = ListaDeCuentas.lista(cinco))
        assertEquals(Programa.FALTA_ALGO, c.sale)
        assertTrue("hay 5 cuentas" in c.dijo, c.dijo)
        assertEquals(listOf(Cuenta("ana_lopez1234", "K7mPq2xRt9Lb", "Wynlavain"), Cuenta("bea.ruiz", "0042-clave", "Beatrix")),
            Credenciales.lugaresGuardados(AlmacenesEnArchivos(carpeta)).map { Credenciales.cuenta(AlmacenesEnArchivos(carpeta), it) })
    }

    @Test fun `el estado - las cuentas, qué hace la caza y lo último del registro`() {
        val nada = enSuCarpeta("estado")
        assertEquals(Programa.LISTO, nada.sale)
        assertEquals("RO Idle · servidor dev · $carpeta\nTodavía no hay nada. Pon tus cuentas con: java -jar roidle-servidor.jar cuentas\n", nada.dijo)

        enSuCarpeta("cuentas", entrada = ListaDeCuentas.lista(listOf(ana, bea)))
        File(carpeta, Programa.ESTADO).writeText("2026-12-21 10:00:00  2 cuentas en la app · Cazando\n")
        File(carpeta, Programa.REGISTRO).writeText((1..20).joinToString("") { "2026-12-21 10:00:%02d  Línea $it\n".format(it) })
        val c = enSuCarpeta("estado")
        assertEquals(Programa.LISTO, c.sale)
        val lineas = c.dijo.lines()
        assertEquals("RO Idle · servidor dev · $carpeta", lineas[0])
        assertEquals("Cuentas en el servidor (2 de 4):", lineas[1])
        assertTrue("Ahora: 2026-12-21 10:00:00  2 cuentas en la app · Cazando" in lineas, c.dijo)
        val registro = lineas.dropWhile { it != "Lo último del registro:" }.drop(1).filter { it.isNotEmpty() }
        assertEquals((6..20).map { "  2026-12-21 10:00:%02d  Línea $it".format(it) }, registro)
        assertFalse(ana.contrasena in c.dijo || ana.usuario in c.dijo)
    }

    /** La carpeta del servicio en la máquina de mentira. */
    private val delServicio get() = maquina.archivo(Instalacion.CARPETA)

    private fun instalado() = maquina.archivo(Instalacion.SERVICIO).apply { parentFile.mkdirs(); writeText(Instalacion.servicio("/usr/bin/java")) }

    @Test fun `instalar y desinstalar - con sudo, desde el archivo del programa y con una zona que existe`() {
        correr("instalar", "--zona").let {
            assertEquals(Programa.FALTA_ALGO, it.sale)
            assertEquals("Falta la zona después de --zona: la tuya, como America/Mexico_City.\n", it.dijo)
        }
        correr("instalar", "--zonas", "America/Mexico_City").let {
            assertEquals(Programa.FALTA_ALGO, it.sale)
            assertTrue(it.dijo.startsWith("No conozco «--zonas»."), it.dijo)
        }
        assertTrue(correr("instalar").dijo.startsWith("Para instalarlo hace falta sudo: sudo java -jar "))
        maquina.esRoot = true
        // En las pruebas, el programa son sus clases, no su archivo.
        correr("instalar").let {
            assertEquals(Programa.FALTA_ALGO, it.sale)
            assertTrue(it.dijo.startsWith("Se instala desde el archivo del programa (roidle-servidor-vNNN.jar)"), it.dijo)
        }
        val jar = File(tmp.newFolder("bajado"), "roidle-servidor-v300.jar").apply { writeText("el programa v300") }
        Programa.programaPropio = { jar }
        correr("instalar", "--zona", "America/Mexico_City").let {
            assertEquals(Programa.LISTO, it.sale, it.dijo)
            assertTrue(it.dijo.startsWith("Listo: el programa quedó instalado como servicio del sistema."), it.dijo)
        }
        assertTrue("timedatectl set-timezone America/Mexico_City" in maquina.ordenes)
        assertEquals("el programa v300", maquina.archivo(Instalacion.PROGRAMA).readText())
        assertEquals(Programa.LISTO, correr("desinstalar").sale)
        assertFalse(maquina.archivo(Instalacion.PROGRAMA).exists())
    }

    @Test fun `instalado - las cuentas se ponen y se caza solo en la carpeta del servicio`() {
        instalado()
        // En otra carpeta, no: el servicio no las vería, o habría dos cazas con las mismas cuentas.
        enSuCarpeta("cuentas", entrada = ListaDeCuentas.lista(listOf(ana))).let {
            assertEquals(Programa.FALTA_ALGO, it.sale)
            assertEquals("El programa está instalado como servicio del sistema y caza con las cuentas de su carpeta. Ponlas con: roidle cuentas\n", it.dijo)
        }
        enSuCarpeta("cazar").let {
            assertEquals(Programa.FALTA_ALGO, it.sale)
            assertTrue(it.dijo.startsWith("El programa está instalado como servicio del sistema y la caza la lleva él: roidle arrancar"), it.dijo)
        }
        assertFalse(carpeta.exists())
        // En la suya, sí; y dice cómo ponerlas con la orden roidle.
        correr("--carpeta", delServicio.path, "cazar").let {
            assertEquals(Programa.FALTA_ALGO, it.sale)
            assertEquals("No hay cuentas en el servidor. Ponlas con: roidle cuentas\n", it.dijo)
        }
        assertEquals(Programa.LISTO, correr("--carpeta", delServicio.path, "cuentas", entrada = ListaDeCuentas.lista(listOf(ana))).sale)
        assertEquals(listOf(0), Credenciales.lugaresGuardados(AlmacenesEnArchivos(delServicio)))
    }

    private val netDev = """
        Inter-|   Receive                                                |  Transmit
         face |bytes    packets errs drop fifo frame compressed multicast|bytes    packets errs drop fifo colls carrier compressed
            lo: 9999999999   12345    0    0    0     0          0         0 9999999999   12345    0    0    0     0       0          0
          ens4: 734003200  500000    0    0    0     0          0         0 89128960  400000    0    0    0     0       0          0
    """.trimIndent() + "\n"

    /** Lo que dice la placa de la máquina ([dato], de `/sys/class/dmi/id`): por ella se sabe en qué nube está. */
    private fun placa(dato: String, dice: String) =
        maquina.archivo("/sys/class/dmi/id/$dato").apply { parentFile.mkdirs(); writeText("$dice\n") }

    /** Un `/proc/meminfo` con [totalKb] de memoria y [disponibleKb] disponibles. */
    private fun meminfo(totalKb: Long, disponibleKb: Long) = """
        MemTotal:       $totalKb kB
        MemFree:          182340 kB
        MemAvailable:   $disponibleKb kB
        Buffers:           21460 kB
        Cached:           301228 kB
    """.trimIndent() + "\n"

    /** La ARM gratis de Oracle (v1.314): 1 procesador y 1 GB, de los que el sistema y la caza usan casi la mitad. */
    private fun enLaArmDeOracle() {
        placa("chassis_asset_tag", "OracleCloud.com")
        placa("product_name", "KVM Virtual Machine")
        maquina.archivo("/proc/meminfo").apply { parentFile.mkdirs(); writeText(meminfo(980_000, 509_600)) }
        maquina.dicen[MaquinaDeMentira.ARQUITECTURA] = "aarch64"
    }

    @Test fun `el estado instalado - el servicio, la hora de la máquina y lo que salió de ella`() {
        instalado()
        enLaArmDeOracle()
        maquina.archivo("/proc/net/dev").apply { parentFile.mkdirs(); writeText(netDev) }
        maquina.archivo("/proc/uptime").writeText("518400.25 1000000.00\n")
        maquina.dicen[MaquinaDeMentira.COMO_VA] = "active"
        maquina.dicen[MaquinaDeMentira.ZONA] = "America/Mexico_City"
        correr("--carpeta", delServicio.path, "estado").let {
            assertEquals(Programa.LISTO, it.sale)
            assertEquals("""
                RO Idle · servidor dev · $delServicio
                El servicio del sistema: anda.
                La máquina va con la hora de America/Mexico_City.
                Salieron de la máquina 85 MB en 6 días; a ese ritmo, unos 425 MB al mes (Oracle da 10 TB al mes gratis).
                La máquina usa el 48 % de su memoria (con más del 20 %, Oracle no la cuenta como inactiva).
                Todavía no hay nada. Pon tus cuentas con: roidle cuentas
                """.trimIndent() + "\n", it.dijo)
        }
        // Detenido, en UTC y sin poder leer lo que salió ni la memoria.
        maquina.dicen[MaquinaDeMentira.COMO_VA] = "failed"
        maquina.dicen[MaquinaDeMentira.ZONA] = "Etc/UTC"
        maquina.archivo("/proc/net/dev").delete()
        maquina.archivo("/proc/meminfo").delete()
        correr("--carpeta", delServicio.path, "estado").dijo.lines().let {
            assertEquals("El servicio del sistema: ${Programa.comoVa("failed")}.", it[1])
            assertEquals(Instalacion.SIN_ZONA, it[2])
            assertEquals("Todavía no hay nada. Pon tus cuentas con: roidle cuentas", it[3])
        }
        assertEquals("parado; para que cace: roidle arrancar", Programa.comoVa("inactive"))
        assertEquals("no sé cómo está (systemctl status roidle)", Programa.comoVa(null))
        // Sin instalar, nada de esto.
        maquina.archivo(Instalacion.SERVICIO).delete()
        assertEquals(2, correr("--carpeta", delServicio.path, "estado").dijo.lines().filter { it.isNotEmpty() }.size)
    }

    @Test fun `el estado instalado - lo que dice según la nube de la máquina`() {
        instalado()
        maquina.archivo("/proc/net/dev").apply { parentFile.mkdirs(); writeText(netDev) }
        maquina.archivo("/proc/uptime").writeText("518400.25 1000000.00\n")
        val deLaMaquina = { correr("--carpeta", delServicio.path, "estado").dijo.lines().drop(2).takeWhile { !it.startsWith("Todavía") } }
        // En una computadora cualquiera (en casa, otra nube): lo que salió, sin lo gratis de nadie.
        placa("chassis_asset_tag", "No Asset Tag")
        placa("product_name", "OptiPlex 3050")
        assertEquals(null, Nube.de(maquina))
        assertEquals(listOf("Salieron de la máquina 85 MB en 6 días; a ese ritmo, unos 425 MB al mes."), deLaMaquina())
        // En Google Cloud: lo que da gratis su nivel gratuito (y la memoria no importa).
        placa("product_name", "Google Compute Engine")
        assertEquals(Nube.GOOGLE, Nube.de(maquina))
        assertEquals(listOf("Salieron de la máquina 85 MB en 6 días; a ese ritmo, unos 425 MB al mes (Google da 1 GB al mes gratis)."),
            deLaMaquina())
        // En la AMD gratis de Oracle: la memoria no la salva.
        placa("chassis_asset_tag", "OracleCloud.com")
        placa("product_name", "Standard PC (i440FX + PIIX, 1996)")
        maquina.dicen[MaquinaDeMentira.ARQUITECTURA] = "x86_64"
        assertEquals(Nube.ORACLE, Nube.de(maquina))
        assertEquals(listOf("Salieron de la máquina 85 MB en 6 días; a ese ritmo, unos 425 MB al mes (Oracle da 10 TB al mes gratis).",
            Programa.enOracle("x86_64", null)), deLaMaquina())
        // En la ARM de Oracle, con 6 GB (lo que propone su consola): casi toda la memoria libre, avisa.
        enLaArmDeOracle()
        maquina.archivo("/proc/meminfo").writeText(meminfo(6_000_000, 5_550_000))
        assertEquals(Programa.enOracle("aarch64", meminfo(6_000_000, 5_550_000)), deLaMaquina()[1])
    }

    @Test fun `en Oracle - la memoria que usa, para que no la cuente como inactiva`() {
        // La ARM de 1 GB: el sistema y la caza pasan del 20 %.
        assertEquals(48, Programa.usoDeMemoria(meminfo(980_000, 509_600)))
        assertEquals("La máquina usa el 48 % de su memoria (con más del 20 %, Oracle no la cuenta como inactiva).",
            Programa.enOracle("aarch64", meminfo(980_000, 509_600)))
        // Con 6 GB, casi toda libre: Oracle la podría contar como inactiva.
        assertEquals("Ojo: la máquina usa solo el 7 % de su memoria, y la caza casi no usa el procesador ni la red. Oracle te puede quitar " +
            "una máquina gratis que pasa 7 días con los tres por debajo del 20 %: con 1 GB de memoria queda arriba (cómo cambiarla, en " +
            "SERVIDOR.md).", Programa.enOracle("aarch64", meminfo(6_000_000, 5_550_000)))
        // Avisa desde un poco más arriba del 20 %, para que quede margen.
        assertTrue(Programa.enOracle("aarch64", meminfo(1_000_000, 770_000))!!.startsWith("Ojo: la máquina usa solo el 23 % de su memoria"))
        assertTrue(Programa.enOracle("aarch64", meminfo(1_000_000, 750_000))!!.startsWith("La máquina usa el 25 % de su memoria"))
        assertEquals(Programa.MEMORIA_JUSTA, 25)
        // En una AMD la memoria no cuenta: lo dice igual.
        assertEquals("Oracle te puede quitar esta máquina gratis por poco uso: en las AMD cuentan el procesador y la red, y la caza casi no " +
            "los usa. Si la detiene, préndela en su consola y la caza arranca sola. En una ARM de 1 GB no pasa (SERVIDOR.md).",
            Programa.enOracle("x86_64", meminfo(980_000, 509_600)))
        // Si no se sabe la memoria (ni el procesador, que entonces es el de la guía: ARM), nada.
        assertEquals(null, Programa.enOracle("aarch64", null))
        assertEquals(null, Programa.enOracle(null, "lo que sea"))
        assertEquals(48, Programa.usoDeMemoria(meminfo(980_000, 509_600).lines().reversed().joinToString("\n")))
        assertEquals(null, Programa.usoDeMemoria("MemTotal:       0 kB\nMemAvailable:   0 kB\n"))
        assertEquals(null, Programa.usoDeMemoria("MemTotal:       1000 kB\nMemAvailable:   2000 kB\n"))
        assertEquals(null, Programa.usoDeMemoria("MemTotal:       1000 kB\n"))
    }

    @Test fun `lo que salió de la máquina - en KB, MB, GB o TB y cuánto sería al mes`() {
        assertEquals(listOf("0 KB", "2 KB", "5,4 MB", "85 MB", "1 GB", "1,4 GB", "10 TB"),
            listOf(0L, 1536L, 5_662_310L, 89_128_960L, 1L shl 30, 1_503_238_553L, 10L shl 40).map(Programa::tamano))
        assertEquals("Salieron de la máquina 85 MB en 45 min; en unas horas se ve cuánto sería al mes (Oracle da 10 TB al mes gratis).",
            Programa.salidaDeLaMaquina(netDev, "2700.0 100.0", Nube.ORACLE))
        assertEquals("Salieron de la máquina 85 MB en 5 horas; en unas horas se ve cuánto sería al mes (Google da 1 GB al mes gratis).",
            Programa.salidaDeLaMaquina(netDev, "19800 100", Nube.GOOGLE))
        assertEquals("Salieron de la máquina 85 MB en 5 horas; en unas horas se ve cuánto sería al mes.",
            Programa.salidaDeLaMaquina(netDev, "19800 100", null))
        // 85 MB en 12 horas: a ese ritmo, 5 GB al mes. Pasa de lo que Google da gratis; de lo de Oracle, no.
        assertEquals("Salieron de la máquina 85 MB en 12 horas; a ese ritmo, unos 5 GB al mes: pasa de 1 GB, lo que Google da gratis al mes; " +
            "lo de más se cobra.", Programa.salidaDeLaMaquina(netDev, "43200 100", Nube.GOOGLE))
        assertEquals("Salieron de la máquina 85 MB en 12 horas; a ese ritmo, unos 5 GB al mes (Oracle da 10 TB al mes gratis).",
            Programa.salidaDeLaMaquina(netDev, "43200 100", Nube.ORACLE))
        assertEquals("Salieron de la máquina 85 MB en 12 horas; a ese ritmo, unos 5 GB al mes.",
            Programa.salidaDeLaMaquina(netDev, "43200 100", null))
        assertEquals(null, Programa.salidaDeLaMaquina("lo que sea", "518400 1", Nube.ORACLE))
        assertEquals(null, Programa.salidaDeLaMaquina(netDev.lines().filter { "ens4" !in it }.joinToString("\n"), "518400 1", null))
        assertEquals(null, Programa.salidaDeLaMaquina(netDev, "", Nube.GOOGLE))
    }
}
