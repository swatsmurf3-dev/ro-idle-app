package roidle.servidor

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
 * sale con 2 (el sistema no lo vuelve a arrancar).
 */
class ProgramaTest {
    @get:Rule val tmp = TemporaryFolder()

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
        assertTrue(escrito.dijo.startsWith("Pega lo que copiaste en el celular con Ajustes › Cuentas › «Guardar tus cuentas»"), escrito.dijo)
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
}
