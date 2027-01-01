package roidle.nucleo

import org.junit.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Las cuentas hechas desde la app (v1.259): los datos inventados (el correo no: va el del jugador), la revisión de la página del juego y
 * lo guardado.
 */
class CuentaNuevaV259Test {
    private val buena = CuentaNueva("Mateo García", "+1 (212) 555-0147", "jugador.de.prueba@gmail.com", "mateo_gar4821", "Xk7pQ2mLr9Tz",
        personaje = "Kaelion", generada = 1L)

    @Test fun loInventadoPasaLaRevisionDeLaPagina() {
        for (semilla in 0 until 400) {
            val rnd = Random(semilla)
            val c = CuentasNuevas.generar(rnd, femenino = semilla % 2 == 0, ahora = 1_000L + semilla, correo = " jugador.de.prueba@gmail.com ")
            assertNull(CuentasNuevas.rechazo(c), "semilla $semilla: $c")
            assertTrue(Regex("""^\+1 \(\d{3}\) 555-01\d{2}$""").matches(c.telefono), c.telefono)
            assertEquals("jugador.de.prueba@gmail.com", c.correo)
            assertTrue(Regex("^[a-z0-9_]{4,23}$").matches(c.usuario), c.usuario)
            assertEquals(12, c.contrasena.length)
            assertTrue(c.contrasena.any { it.isLowerCase() } && c.contrasena.any { it.isUpperCase() } && c.contrasena.any { it.isDigit() }, c.contrasena)
            assertTrue(c.contrasena.none { it in "lIoO01" }, c.contrasena)
            assertTrue(c.personaje.length in 4..12 && c.personaje.all { it in 'a'..'z' || it in 'A'..'Z' }, c.personaje)
            assertNull(CrearPersonaje.rechazo(c.personaje))
            assertTrue(c.nombre.contains(' ') && c.nombre.length in 2..60, c.nombre)
            assertTrue(c.peinado in CrearPersonaje.PEINADOS && c.color in CrearPersonaje.COLORES)
            assertEquals(semilla % 2 == 0, c.femenino)
            assertEquals(1_000L + semilla, c.generada)
            assertEquals(0L, c.creada)
        }
    }

    @Test fun lasNuevasCuentasNoRepitenUsuarioNiPersonajeDeLasYaGeneradas() {
        val rnd = Random(9127)
        val generadas = ArrayList<CuentaNueva>()
        repeat(250) { i ->
            val nueva = CuentasNuevas.generar(
                rnd = rnd,
                femenino = i % 2 == 0,
                ahora = 10_000L + i,
                correo = "jugador@gmail.com",
                existentes = generadas,
            )
            assertTrue(generadas.none { it.usuario.equals(nueva.usuario, ignoreCase = true) }, "Usuario repetido: ${nueva.usuario}")
            assertTrue(generadas.none { it.personaje.equals(nueva.personaje, ignoreCase = true) }, "Personaje repetido: ${nueva.personaje}")
            generadas += nueva
        }
    }

    @Test fun alPedirOtroNombreDePersonajeNoReutilizaLosAnteriores() {
        val usados = listOf("Kaelion", "Aeryn", "Velthar", "Soryn")
        val rnd = Random(772)
        repeat(100) {
            val nuevo = CuentasNuevas.nombreDePersonaje(rnd, usados)
            assertTrue(usados.none { it.equals(nuevo, ignoreCase = true) }, "Nombre repetido: $nuevo")
            assertNull(CrearPersonaje.rechazo(nuevo))
        }
    }

    @Test fun sinElCorreoDelJugadorPideQueLoEscriba() {
        val c = CuentasNuevas.generar(Random(3), false, 1L)
        assertEquals("", c.correo)
        assertEquals(CuentasNuevas.CORREO_FALTA, CuentasNuevas.rechazo(c))
    }

    @Test fun conLaMismaSemillaSaleLoMismo() {
        // v1.267: lo mismo salvo la contraseña, que sale siempre del azar criptográfico (SeguridadV267Test).
        assertEquals(CuentasNuevas.generar(Random(7), false, 5L).copy(contrasena = ""), CuentasNuevas.generar(Random(7), false, 5L).copy(contrasena = ""))
        assertNotEquals(CuentasNuevas.generar(Random(7), false, 5L).usuario, CuentasNuevas.generar(Random(8), false, 5L).usuario)
    }

    @Test fun losNombresDePersonajeNoLlevanPalabrotasNiTerminosDelEquipo() {
        val rnd = Random(42)
        repeat(3000) {
            val n = CuentasNuevas.nombreDePersonaje(rnd).lowercase()
            for (malo in listOf("puta", "caca", "culo", "gm", "adm", "nazi")) assertTrue(malo !in n, n)
        }
    }

    @Test fun laRevisionDiceLoMismoQueLaPagina() {
        assertNull(CuentasNuevas.rechazo(buena))
        assertEquals(CuentasNuevas.NOMBRE, CuentasNuevas.rechazo(buena.copy(nombre = "A")))
        assertEquals(CuentasNuevas.NOMBRE, CuentasNuevas.rechazo(buena.copy(nombre = "x".repeat(61))))
        assertEquals(CuentasNuevas.CORREO_FALTA, CuentasNuevas.rechazo(buena.copy(correo = "  ")))
        assertEquals(CuentasNuevas.CORREO, CuentasNuevas.rechazo(buena.copy(correo = "mateo@gmail")))
        assertEquals(CuentasNuevas.CORREO, CuentasNuevas.rechazo(buena.copy(correo = "mateo garcia@gmail.com")))
        assertNull(CuentasNuevas.rechazo(buena.copy(correo = "mateo@correo.empresa.com.br")))
        // Los dominios reservados para ejemplos no reciben correo: el juego los rechaza con este texto.
        for (malo in listOf("mateo@example.com", "mateo@EXAMPLE.org", "mateo@correo.example.net", "mateo@algo.test", "mateo@x.invalid"))
            assertEquals(CuentasNuevas.CORREO_SIN_BUZON, CuentasNuevas.rechazo(buena.copy(correo = malo)), malo)
        assertTrue(CuentasNuevas.correoValido(" jugador.de.prueba@gmail.com "))
        assertTrue(!CuentasNuevas.correoValido("mateo@example.com") && !CuentasNuevas.correoValido("mateo@gmail") && !CuentasNuevas.correoValido(""))
        // La página en español pide el + y el código de país; con los ceros del principio quitados, de 8 a 15 cifras.
        assertEquals(CuentasNuevas.TELEFONO, CuentasNuevas.rechazo(buena.copy(telefono = "(11) 91234-5678")))
        assertEquals(CuentasNuevas.TELEFONO, CuentasNuevas.rechazo(buena.copy(telefono = "+1234567")))
        assertNull(CuentasNuevas.rechazo(buena.copy(telefono = "+55 11 91234-5678")))
        assertNull(CuentasNuevas.rechazo(buena.copy(telefono = "+00012345678")))
        assertEquals(CuentasNuevas.TELEFONO_LARGO, CuentasNuevas.rechazo(buena.copy(telefono = "+1 (212) 555-0147 ext. 12")))
        assertEquals(CuentasNuevas.USUARIO, CuentasNuevas.rechazo(buena.copy(usuario = "abc")))
        assertEquals(CuentasNuevas.USUARIO, CuentasNuevas.rechazo(buena.copy(usuario = "mateo garcia")))
        assertEquals(CuentasNuevas.USUARIO, CuentasNuevas.rechazo(buena.copy(usuario = "ñandu")))
        assertEquals(CuentasNuevas.CONTRASENA, CuentasNuevas.rechazo(buena.copy(contrasena = "abc")))
        assertEquals(CuentasNuevas.CONTRASENA, CuentasNuevas.rechazo(buena.copy(contrasena = "a".repeat(24))))
        // Y el personaje, con las reglas del juego.
        assertEquals(CrearPersonaje.ESPACIOS, CuentasNuevas.rechazo(buena.copy(personaje = "Nyx Arcana")))
        assertEquals(CrearPersonaje.LARGO, CuentasNuevas.rechazo(buena.copy(personaje = "")))
    }

    @Test fun seGuardaYSeLeeIgual() {
        val lista = listOf(
            buena,
            buena.copy(generada = 2L, creada = 50L, conPersonaje = true, destino = CuentaNueva.PRINCIPAL, femenino = true, peinado = 7, color = 3),
            buena.copy(generada = 3L, creada = 60L, destino = 2, aviso = "Usuario ya existe"),
        )
        assertEquals(lista, CuentasNuevas.leer(CuentasNuevas.escribir(lista)))
        assertEquals(emptyList(), CuentasNuevas.leer(null))
        assertEquals(emptyList(), CuentasNuevas.leer("no es json"))
        // Una entrada rota (sin cuándo se generó) no tira las demás.
        assertEquals(listOf(buena), CuentasNuevas.leer("""[{"nombre":"x"},${buena.aJson()}]"""))
    }

    @Test fun unBorradorNuevoReemplazaAlDeAntesYLasCreadasQuedan() {
        val creada = buena.copy(generada = 2L, creada = 50L)
        var lista = CuentasNuevas.con(emptyList(), buena)
        lista = CuentasNuevas.con(lista, creada)
        assertEquals(buena, CuentasNuevas.borrador(lista))
        val otro = buena.copy(generada = 9L, usuario = "otro_usuario")
        lista = CuentasNuevas.con(lista, otro)
        assertEquals(listOf(creada, otro), lista)
        assertEquals(otro, CuentasNuevas.borrador(lista))
        // El borrador que el juego acepta pasa a creada (la misma, por su «generada»).
        lista = CuentasNuevas.con(lista, otro.copy(creada = 70L))
        assertNull(CuentasNuevas.borrador(lista))
        assertEquals(listOf(9L, 2L), CuentasNuevas.creadas(lista).map { it.generada })
    }

    @Test fun elPersonajeSaleComoLoCreaElJuego() {
        val p = buena.copy(personaje = "  Kaelion ", femenino = true, peinado = 40, color = -2).personajeNuevo()
        assertEquals(NuevoPersonaje("Kaelion", CrearPersonaje.FEMENINO, 29, 0), p)
    }

    @Test fun simpleQuitaTildesYEnes() {
        assertEquals("sebastian", CuentasNuevas.simple("Sebastián"))
        assertEquals("nunez", CuentasNuevas.simple("Núñez"))
    }
}
