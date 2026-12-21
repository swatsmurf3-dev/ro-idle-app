package roidle.servidor

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.nucleo.ListaDeCuentas
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.jar.JarFile
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.311 (fase 11.2 del plan): el programa en su archivo, `roidle-servidor.jar`, corrido con `java -jar` en otro proceso, como en la
 * máquina. Trae todo lo que necesita (la caza, el núcleo con los datos del juego, OkHttp, org.json y Kotlin).
 */
class ElArchivoDelProgramaTest {
    @get:Rule val tmp = TemporaryFolder()

    private val jar = File(System.getProperty("roidle.jarDelServidor") ?: error("Falta el archivo: gradle -p servidor test lo compila antes"))
    private val java = File(System.getProperty("java.home"), "bin/java").path

    private class Corrida(val sale: Int, val dijo: String)

    private fun correr(vararg args: String, entrada: String = ""): Corrida {
        // Con el proxy que no existe, como las demás pruebas: nada llega al juego de verdad.
        val sinJuego = listOf("http", "https").flatMap { listOf("-D$it.proxyHost=127.0.0.1", "-D$it.proxyPort=9") }
        val p = ProcessBuilder(listOf(java) + sinJuego + listOf("-jar", jar.path) + args).redirectError(ProcessBuilder.Redirect.DISCARD).start()
        p.outputStream.use { it.write(entrada.toByteArray(Charsets.UTF_8)) }
        val dijo = p.inputStream.readBytes().toString(Charsets.UTF_8)
        assertTrue(p.waitFor(60, TimeUnit.SECONDS), "no terminó")
        return Corrida(p.exitValue(), dijo)
    }

    @Test fun `el archivo trae todo lo que necesita`() {
        JarFile(jar).use { j ->
            val atributos = j.manifest.mainAttributes
            assertEquals("roidle.servidor.Principal", atributos.getValue("Main-Class"))
            assertEquals("RO Idle · servidor", atributos.getValue("Implementation-Title"))
            val nombres = j.entries().asSequence().map { it.name }.toSet()
            for (n in listOf("roidle/servidor/Principal.class", "roidle/app/Caza.class", "roidle/caza/RedOkHttp.class", "roidle/nucleo/Sesion.class",
                "roidle/nucleo/juego.json", "roidle/nucleo/catalogo-es.json", "okhttp3/OkHttpClient.class", "okio/ByteString.class",
                "org/json/JSONObject.class", "kotlin/Unit.class")) assertTrue(n in nombres, "falta $n")
            // Las firmas de las bibliotecas no sirven con todo junto (Java no abriría el archivo).
            assertTrue(nombres.none { it.startsWith("META-INF/") && (it.endsWith(".SF") || it.endsWith(".RSA") || it.endsWith(".DSA")) })
        }
    }

    @Test fun `en la máquina - pone las cuentas, dice cómo va y sin cuentas no caza`() {
        val carpeta = File(tmp.root, "servidor").path
        val version = JarFile(jar).use { it.manifest.mainAttributes.getValue("Implementation-Version") }
        assertEquals("$version\n", correr("version").dijo)

        val sinCuentas = correr("--carpeta", carpeta)
        assertEquals(Programa.FALTA_ALGO, sinCuentas.sale)
        assertEquals("No hay cuentas en el servidor. Ponlas con: java -jar roidle-servidor.jar cuentas\n", sinCuentas.dijo)

        val ana = ListaDeCuentas.Fila("ana_lopez1234", "K7mPq2xRt9Lb", "Wynlavain")
        val puestas = correr("--carpeta", carpeta, "cuentas", entrada = ListaDeCuentas.lista(listOf(ana)))
        assertEquals(Programa.LISTO, puestas.sale)
        // Lo que escribe sale en UTF-8 (las comillas, los puntos del usuario tapado), sea cual sea el idioma de la máquina.
        assertTrue(puestas.dijo.startsWith("Cuentas en el servidor (1 de 4):\n  1. Wynlavain · usuario an•••34 · juega sola (única de Grupo 1)\n"), puestas.dijo)
        assertFalse(ana.contrasena in puestas.dijo)

        val estado = correr("--carpeta", carpeta, "estado")
        assertEquals(Programa.LISTO, estado.sale)
        assertTrue(estado.dijo.startsWith("RO Idle · servidor $version · $carpeta\nCuentas en el servidor (1 de 4):\n"), estado.dijo)

        assertEquals(Programa.FALTA_ALGO, correr("--carpeta", carpeta, "bailar").sale)
    }
}
