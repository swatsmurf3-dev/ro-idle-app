package roidle.servidor

import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.app.Registro
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.RedOkHttp
import roidle.nucleo.ListaDeCuentas
import roidle.nucleo.TipoDeAlerta
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.312 (fase 11.2 del plan): el programa del servidor caza con las 4 cuentas contra el juego de mentira. Entran las 4, cazan juntas, cabe
 * de sobra en la máquina gratis de Oracle Cloud (v1.314; antes, en la chica de Google) y, cuando el sistema lo cierra o la caza se
 * detiene, se despiden del juego.
 */
class CuatroCuentasTest {
    @get:Rule val tmp = TemporaryFolder()

    private val filas = listOf(
        ListaDeCuentas.Fila("ana_lopez1234", "K7mPq2xRt9Lb", "Wynlavain"),
        ListaDeCuentas.Fila("bea.ruiz", "0042-clave", "Beatrix"),
        ListaDeCuentas.Fila("carlos_m", "Qw3rty-99", "Carlitos"),
        ListaDeCuentas.Fila("dani.p", "zX8!pass", "Danae"),
    )
    private val nombres = filas.map { it.personaje }

    private val carpeta get() = File(tmp.root, "servidor")

    /** Las 4 cuentas puestas en el programa, como con `cuentas`, y en el juego de mentira, cada una con su personaje. */
    private fun ponerCuentas(juego: JuegoDeMentira) {
        val salida = ByteArrayOutputStream()
        val sale = Programa.correr(listOf("--carpeta", carpeta.path, "cuentas"), ListaDeCuentas.lista(filas).byteInputStream(),
            PrintStream(salida, true, "UTF-8"), emptyMap())
        assertEquals(Programa.LISTO, sale, salida.toString("UTF-8"))
        // Caballero, Sacerdote, Cazador y Hechicero.
        listOf(7, 8, 11, 9).forEachIndexed { i, clase -> juego.cuenta(filas[i].usuario, nombres[i], clase) }
    }

    @After fun sinDesvio() {
        RedOkHttp.desvio = null
    }

    @Test fun `el archivo caza con las 4 cuentas, cabe en la máquina y al cerrarlo el sistema se despiden del juego`() {
        JuegoDeMentira().use { juego ->
            ponerCuentas(juego)
            val jar = File(System.getProperty("roidle.jarDelServidor") ?: error("Falta el archivo: gradle -p servidor test lo compila antes"))
            val clases = System.getProperty("roidle.clasesDePruebas") ?: error("Faltan las clases de las pruebas")
            val errores = File(tmp.root, "errores.txt")
            // Con el proxy que no existe, como las demás pruebas: nada llega al juego de verdad.
            val sinJuego = listOf("http", "https").flatMap { listOf("-D$it.proxyHost=127.0.0.1", "-D$it.proxyPort=9") } +
                "-Dhttp.nonProxyHosts=localhost|127.*|[::1]"
            val p = ProcessBuilder(listOf(File(System.getProperty("java.home"), "bin/java").path) + Programa.OPCIONES_DE_JAVA + LA_MAQUINA +
                sinJuego + listOf("-cp", jar.path + File.pathSeparator + clases, ContraElJuegoDeMentira::class.java.name, juego.puerto.toString(),
                "--carpeta", carpeta.path))
                .redirectError(errores).start()
            val dijo = CopyOnWriteArrayList<String>()
            Thread({ p.inputStream.bufferedReader(Charsets.UTF_8).forEachLine { dijo += it } }, "lo que dice").apply { isDaemon = true; start() }
            val pedir = p.outputStream.bufferedWriter()
            fun contar() = "Dijo:\n${dijo.joinToString("\n")}\nErrores:\n${errores.takeIf { it.isFile }?.readText().orEmpty()}\nEl juego: ${juego.sucesos}"
            fun medida(que: String): Map<String, Long> {
                val antes = dijo.size
                pedir.write(que + "\n")
                pedir.flush()
                assertTrue(juego.esperar(20_000) { dijo.drop(antes).any { it.startsWith("MEDIDA ") } }, "no contestó la medida. ${contar()}")
                return dijo.drop(antes).first { it.startsWith("MEDIDA ") }.removePrefix("MEDIDA ").split(' ')
                    .associate { it.substringBefore('=') to it.substringAfter('=').toLong() }
            }
            try {
                val arranca = System.nanoTime()
                assertTrue(juego.esperar(90_000) { juego.cazando() == 4 || !p.isAlive }, "no entraron las 4. ${contar()}")
                assertEquals(4, juego.cazando(), contar())
                val entraron = (System.nanoTime() - arranca) / 1_000_000

                // Cazan juntas un rato. Lo que ocupa en la máquina, sin tocarlo; al final, el montón después de limpiarlo.
                val desde = medida("cpu")
                val reloj = System.nanoTime()
                val porPaqueteAntes = juego.porPaquete.mapValues { it.value.get() }
                var ocupa = 0L
                var hilos = 0L
                repeat(CAZA_MS / 500) {
                    Thread.sleep(500)
                    ocupa = maxOf(ocupa, proceso(p.pid(), "VmRSS") ?: 0)
                    hilos = maxOf(hilos, proceso(p.pid(), "Threads") ?: 0)
                }
                // Lo más que ocupó desde que arrancó (Linux lo pone al día a ratos: el mayor de los dos).
                ocupa = maxOf(ocupa, proceso(p.pid(), "VmHWM") ?: 0)
                // Lo que le mandaron al juego mientras se medía (con el arranque, y lo que el de mentira no contesta y la caza vuelve a pedir).
                println("Los paquetes que mandaron mientras se medía: " + cuantosDeCada(porPaqueteAntes, juego))
                val hasta = medida("memoria")
                val cpu = 100.0 * (hasta.getValue("cpu") - desde.getValue("cpu")) / (System.nanoTime() - reloj)
                assertEquals(4, juego.cazando(), "dejaron de cazar. ${contar()}")
                for (n in nombres) assertEquals(listOf("caza"), juego.de(n), "$n entró una sola vez y sigue cazando. ${contar()}")
                // Los monstruos que el juego le cuenta a la principal llegan al estado del programa (el que verá el celular).
                val estado = File(carpeta, Programa.ESTADO).readText()
                assertTrue(Regex("""\d+ monstruos""").containsMatchIn(estado), "$estado\n${contar()}")

                val mb = { kb: Long -> kb / 1024 }
                val medidas = """
                    |## Lo que ocupa el programa del servidor con 4 cuentas
                    |
                    |Contra el juego de mentira (v1.312), con `java ${Programa.OPCIONES_DE_JAVA.joinToString(" ")}` (Java ${System.getProperty("java.version")}),
                    |como en la ARM gratis de Oracle Cloud (`${LA_MAQUINA.joinToString(" ")}`: Java se ajusta a 1 GB y 1 procesador).
                    |
                    || | |
                    ||---|---|
                    || Entraron las 4 en | ${"%.1f".format(entraron / 1000.0)} s |
                    || Memoria que ocupa (lo más, desde que arranca) | ${mb(ocupa)} MB |
                    || Montón, después de limpiarlo | ${hasta.getValue("monton") / 1_048_576} MB |
                    || Fuera del montón (las clases y el código compilado) | ${hasta.getValue("fuera") / 1_048_576} MB |
                    || Hilos | $hilos |
                    || Procesador, cazando ${CAZA_MS / 1000} s | ${"%.1f".format(cpu)} % de uno |
                    |""".trimMargin()
                System.getProperty("roidle.medidas")?.let { File(it).apply { parentFile.mkdirs() }.writeText(medidas) }
                println(medidas)
                assertTrue(ocupa < MAXIMO_KB, "ocupa ${mb(ocupa)} MB. ${contar()}")

                // El sistema lo cierra (al apagar la máquina, al actualizarlo): las 4 se despiden del juego antes de que termine.
                p.destroy()
                assertTrue(p.waitFor(20, TimeUnit.SECONDS), "no se cerró. ${contar()}")
                assertEquals(143, p.exitValue(), contar())
                for (n in nombres) assertEquals(listOf("caza", "se despide", "sale"), juego.de(n), "$n. ${contar()}")
                val registro = File(carpeta, Programa.REGISTRO).readText()
                assertTrue(registro.contains("arranca la caza"), registro)
                assertTrue(registro.trimEnd().endsWith(Programa.despedida(true)), registro)
                assertEquals(emptyList(), juego.desconocidos)
                println("El registro del programa:\n$registro")
            } finally {
                p.destroyForcibly()
            }
        }
    }

    @Test fun `si un administrador echa a la principal, la caza se detiene sola - el programa termina con 0 y las otras se despiden`() {
        JuegoDeMentira().use { juego ->
            ponerCuentas(juego)
            RedOkHttp.desvio = juego::desviar
            val salida = ByteArrayOutputStream()
            val hilo = Executors.newSingleThreadExecutor()
            val manejador = Thread.getDefaultUncaughtExceptionHandler()
            try {
                val corrida = hilo.submit<Int> {
                    Programa.correr(listOf("--carpeta", carpeta.path), "".byteInputStream(), PrintStream(salida, true, "UTF-8"), emptyMap())
                }
                fun contar() = "Dijo:\n${salida.toString("UTF-8")}\nEl juego: ${juego.sucesos}"
                assertTrue(juego.esperar(90_000) { juego.cazando() == 4 || corrida.isDone }, "no entraron las 4. ${contar()}")
                assertEquals(4, juego.cazando(), contar())

                juego.echar(nombres[0], 15)
                assertEquals(Programa.LISTO, corrida.get(30, TimeUnit.SECONDS), contar())
                for (n in nombres.drop(1)) assertEquals(listOf("caza", "se despide", "sale"), juego.de(n), "$n. ${contar()}")
                assertEquals(0, juego.cazando())
                // La alerta queda guardada, para verla desde el celular (fase 11.4).
                val alerta = AlertasDelServidor.alertas(AlmacenesEnArchivos(carpeta).guardado("seguridad")).single()
                assertEquals(TipoDeAlerta.ADMINISTRADOR, alerta.tipo)
                assertEquals(nombres[0], alerta.quien)
                val registro = File(carpeta, Programa.REGISTRO).readText()
                assertTrue(registro.contains("Un administrador del juego desconectó a ${nombres[0]}"), registro)
                assertTrue(registro.contains("La caza se detuvo ("), registro)
                // Todo quedó como estaba: lo que anota la caza ya no va al registro del programa y las fallas van al manejador de antes.
                assertEquals(null, Registro.alAnotar)
                assertTrue(Thread.getDefaultUncaughtExceptionHandler() === manejador)
                assertEquals(emptyList(), juego.desconocidos)
            } finally {
                // Si algo falló antes, que la caza no siga suelta en las demás pruebas.
                if (juego.cazando() > 0) runCatching { juego.echar(nombres[0], 15) }
                hilo.shutdown()
                hilo.awaitTermination(30, TimeUnit.SECONDS)
            }
        }
    }

    companion object {
        /**
         * Como en la ARM gratis de Oracle Cloud (v1.314; Ampere A1 con 1 OCPU, que es 1 procesador, y 1 GB): Java se ajusta a 1 GB de memoria y
         * 1 procesador (la máquina de las pruebas tiene más). Hasta la v1.313, la e2-micro de Google: 1 GB y 2 procesadores.
         */
        val LA_MAQUINA = listOf("-XX:MaxRAM=1g", "-XX:ActiveProcessorCount=1")

        /** Cuánto cazan juntas mientras se mide. */
        const val CAZA_MS = 15_000

        /**
         * Lo más que puede ocupar (en KB): la máquina tiene 1 GB y el sistema ocupa unos 300. Con el doble de lo que ocupaba en la v1.312
         * (160 MB) avisa si algo lo agranda mucho.
         */
        const val MAXIMO_KB = 320 * 1024L

        /** Cuántos de cada paquete le mandaron al [juego] desde [antes], de más a menos («0x0360×24, …»). */
        fun cuantosDeCada(antes: Map<Int, Long>, juego: JuegoDeMentira): String =
            juego.porPaquete.map { (id, n) -> id to n.get() - (antes[id] ?: 0) }.filter { it.second > 0 }.sortedByDescending { it.second }
                .joinToString { (id, n) -> "0x%04x×%d".format(id, n) }

        /** Un dato de `/proc/PID/status` (en KB, o la cantidad), o null fuera de Linux. */
        fun proceso(pid: Long, campo: String): Long? = try {
            File("/proc/$pid/status").readLines().firstOrNull { it.startsWith("$campo:") }?.substringAfter(':')?.trim()?.substringBefore(' ')?.toLongOrNull()
        } catch (e: Exception) { null }
    }
}
