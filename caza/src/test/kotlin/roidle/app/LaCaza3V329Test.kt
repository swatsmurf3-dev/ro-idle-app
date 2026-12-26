package roidle.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.LadoDeLaCaza
import roidle.caza.RedOkHttp
import roidle.nucleo.Cuenta
import roidle.nucleo.EstadoBot
import roidle.nucleo.Evento
import roidle.nucleo.Paso
import roidle.nucleo.Red
import roidle.nucleo.Sesion
import roidle.nucleo.TablaDeTamanos
import roidle.nucleo.Tienda
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * v1.329, la revisión de errores del área 14 (la caza, desde la línea 5200 de `Caza.kt`): las muertes del piloto de una acompañante por
 * mapa, las órdenes de la pantalla sin la principal en la app, el nombre del mapa en la notificación y en los avisos, y la compra sin
 * precio. Lo de adentro de la caza es privado: estas pruebas lo llaman por reflexión, sin conectar nada.
 */
class LaCaza3V329Test {
    @get:Rule val tmp = TemporaryFolder()

    private class Lado : LadoDeLaCaza {
        val avisos = mutableListOf<String>()
        override fun enCurso(texto: String): Boolean = true
        override fun avisar(id: Int, titulo: String, texto: String) { avisos += "$titulo $texto" }
        override fun despierto(si: Boolean) {}
        override fun termino() {}
        override fun alReloj(tranquilo: Boolean) {}
        override fun alertaDeCuenta(e: Evento.AlertaDeCuenta, quien: String): Pair<String, String>? = null
    }

    private fun sesionSinConectar() = Sesion(object : Red {
        override fun abrir(url: String) = 0
        override fun enviar(conexion: Int, datos: ByteArray) {}
        override fun cerrar(conexion: Int) {}
    }, TablaDeTamanos(emptyMap())) { }

    /** Una sesión sin conectar que la caza ve cazando, con la red estable (desde hace más de 1 min). */
    private fun cazando(): Sesion = sesionSinConectar().also { s ->
        val ahora = System.currentTimeMillis()
        poner(s, "paso", Paso.CAZANDO); poner(s, "conectada", true); poner(s, "ahora", ahora); poner(s, "redConfiableDesde", ahora - 120_000L)
        assertTrue(s.protocoloEstable)
    }

    private fun companero(a: Acompanante): Any {
        val k = Class.forName("roidle.app.Caza\$Companero")
        val ct = k.declaredConstructors.single().apply { isAccessible = true }
        val red = RedOkHttp(Executor { it.run() }, {}, { _, _ -> }, { _, _, _ -> })
        return ct.newInstance(a, sesionSinConectar(), red, Cuenta("cuenta${a.ranura}", "clave", a.nombre))
    }

    private fun campo(o: Any, nombre: String) = o.javaClass.getDeclaredField(nombre).apply { isAccessible = true }
    private fun poner(o: Any, nombre: String, v: Any?) = campo(o, nombre).set(o, v)
    private fun leer(o: Any, nombre: String): Any? = campo(o, nombre).get(o)
    private fun llamar(o: Any, nombre: String, vararg args: Any?): Any? =
        o.javaClass.declaredMethods.single { it.name == nombre && it.parameterCount == args.size }.apply { isAccessible = true }.invoke(o, *args)

    private fun estado(e: String) = EstadoBot(tipo = "estado", requestId = null, ok = true, error = null, problemas = emptyList(), ligado = true,
        situacion = null, estado = e, objetivo = null, mapa = "prt_fild08", mapaNombre = null, esCiudad = false, revision = null, config = null,
        skills = null, pociones = null, monstruos = null, abatesSesion = null)

    /** Bea juega por su cuenta, con una misión en su piloto. */
    private fun conSuPiloto(): Pair<Acompanante, Any> {
        val a = Acompanante(0).apply { nombre = "Bea"; independiente = true; paso = Paso.CAZANDO }
        a.piloto.agregar("m1")
        assertTrue(a.piloto.activo)
        return a to companero(a)
    }

    @After fun limpiar() {
        Registro.paso = Paso.DETENIDO
        // El mapa, el bot, los parámetros y lo demás de la sesión.
        Registro.nuevaSesion()
        // Y los viajes a vender que salieron de su peso (el aviso de la mochila pone «Peso máximo» 100): la caza que se mide después en la misma
        // JVM creía que había que vender cada pocos objetos (LosConjuntosDeCadaUnoV368Test medía los conjuntos con eso).
        roidle.nucleo.MotorDeCaza.viajes = null
    }

    @Test fun `las muertes del piloto de una acompañante cuentan en el mapa de su misión`() {
        val caza = Caza(AlmacenesEnArchivos(tmp.root), Lado())
        val (a, c) = conSuPiloto()
        // Una muerte en el mapa de la misión de antes.
        poner(c, "mapaDelPiloto", "prt_fild08")
        llamar(caza, "muertePorSuCuenta", c, "prt_fild08", null)
        // Su piloto pasa a otro mapa y muere dos veces ahí: antes eran «3 en una hora» y lo pausaba, con ese mapa 6 h fuera.
        poner(c, "mapaDelPiloto", "pay_fild04")
        llamar(caza, "muertePorSuCuenta", c, "pay_fild04", null)
        llamar(caza, "muertePorSuCuenta", c, "pay_fild04", null)
        assertFalse(a.piloto.pausado)
        assertFalse("pay_fild04" in (leer(c, "mapasVetados") as Map<*, *>))
        // La tercera en ese mapa, sí.
        llamar(caza, "muertePorSuCuenta", c, "pay_fild04", null)
        assertTrue(a.piloto.pausado)
        assertTrue("pay_fild04" in (leer(c, "mapasVetados") as Map<*, *>))
    }

    @Test fun `una muerte en lo de relleno no deja el mapa por la de una misión en otro`() {
        val caza = Caza(AlmacenesEnArchivos(tmp.root), Lado())
        val (a, c) = conSuPiloto()
        poner(c, "mapaDelPiloto", "prt_fild08")
        llamar(caza, "muertePorSuCuenta", c, "prt_fild08", null)
        // Ahora hace lo de relleno (su Jornada) en otro mapa y muere una vez: antes, con la de la misión, eran dos y dejaba ese mapa 6 h.
        poner(c, "mapaDelPiloto", "pay_fild04"); poner(a.piloto, "enRelleno", true)
        llamar(caza, "muertePorSuCuenta", c, "pay_fild04", null)
        assertFalse("pay_fild04" in (leer(c, "mapasVetados") as Map<*, *>))
        llamar(caza, "muertePorSuCuenta", c, "pay_fild04", null)
        assertTrue("pay_fild04" in (leer(c, "mapasVetados") as Map<*, *>))
        assertFalse(a.piloto.pausado)
    }

    @Test fun `las órdenes de la pantalla sin la principal en la app dicen que no`() {
        val caza = Caza(AlmacenesEnArchivos(tmp.root), Lado())
        val instancia = Caza::class.java.getDeclaredField("instancia").apply { isAccessible = true }
        val h = Executors.newSingleThreadScheduledExecutor()
        try {
            instancia.set(null, caza)
            // Sin el hilo (arrancando, o en los 4 s en que se reacomodan tus grupos): antes «Voy a la tienda…» y no pasaba nada.
            assertFalse(Caza.irDeCompras())
            assertFalse(Caza.pilotear())
            assertFalse(Caza.canjearCuponEnTodas("NAVIDAD"))
            // Con el hilo y sin la principal (la juegas a mano y las acompañantes siguen).
            poner(caza, "hilo", h)
            assertFalse(Caza.irDeCompras())
            assertFalse(Caza.orden { })
            // Con ella en la app, sí.
            poner(caza, "sesion", sesionSinConectar())
            assertTrue(Caza.orden { })
        } finally {
            instancia.set(null, null)
            h.shutdownNow()
        }
    }

    @Test fun `la notificación y los avisos dicen el mapa con su nombre`() {
        val lado = Lado()
        val caza = Caza(AlmacenesEnArchivos(tmp.root), lado)
        Registro.paso = Paso.CAZANDO; Registro.mapaActual = "prt_fild08"
        // Antes: «… · prt_fild08 · …».
        val texto = llamar(caza, "textoDeNotificacion") as String
        assertTrue(texto, "Campo de Prontera" in texto)
        assertFalse(texto, "prt_fild08" in texto)
        // Murió, 3 min sin objetivo y el HP en 0: «En prt_fild08.».
        llamar(caza, "vigilarBot", estado("morto"))
        poner(caza, "sinObjetivoDesde", System.currentTimeMillis() - 4 * 60_000L)
        llamar(caza, "vigilarBot", estado("sem-alvo-valido"))
        Registro.aplicar(Evento.Parametro("Peso", 10L)); Registro.aplicar(Evento.Parametro("Peso máximo", 100L))
        Registro.aplicar(Evento.Parametro("HP", 0L))
        llamar(caza, "vigilarParametros")
        assertEquals(lado.avisos.toString(), 3, lado.avisos.size)
        lado.avisos.forEach { assertTrue(it, "En Campo de Prontera." in it) }
    }

    @Test fun `la compra de una pieza sin precio dice eso y no culpa a la reserva`() {
        val caza = Caza(AlmacenesEnArchivos(tmp.root), Lado())
        poner(caza, "sesion", cazando())
        Registro.aplicar(Evento.Parametro("Zeny", 50_000L))
        val tienda = Tienda("armas", "Tienda de armas", "npc", "prontera", 0, 0, emptyMap())
        llamar(caza, "comprarPieza", null, 1201, 0, tienda, 0)
        val linea = Registro.lineasCon("Compra [", 1).single()
        // Antes: «tocaría su reserva de zeny», con 50.000 zeny.
        assertTrue(linea, "no sé cuánto cuesta en Tienda de armas" in linea)
    }
}
