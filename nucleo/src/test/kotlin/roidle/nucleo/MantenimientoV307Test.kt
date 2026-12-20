package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.307 (revisión de errores): con el servidor en mantenimiento (el Server Save de cada día y las actualizaciones), el juego rechaza la entrada
 * con el código 6. Su cliente lo dice así desde la 1.1.14 («O servidor está em manutenção. Sua conta, seus personagens e o seu progresso estão
 * salvos. Tente entrar de novo em alguns minutos»: `textoNossoDaRecusa`). La app lo tomaba por el 6 del RO de siempre, una suspensión: avisaba
 * «El juego suspendió la cuenta» y se detenía con todas tus cuentas hasta que tocaras «Conectar». Ahora espera y vuelve a entrar, como con el
 * servidor lleno.
 */
class MantenimientoV307Test {
    private val tabla = TablaDeTamanos.delRecurso()
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, tabla) { eventos += it }
    private var reloj = 1_000_000L

    private fun pasar(ms: Long) {
        val fin = reloj + ms
        while (reloj < fin) {
            reloj += 1000
            sesion.tic(reloj)
        }
    }

    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })

    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto }

    @Test fun `con el servidor en mantenimiento espera y vuelve a entrar, sin avisar una suspensión`() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        assertEquals(listOf(Id.CA_LOGIN), red.idsEnviados())
        llega(ServidorFalso.rechazo(6))
        assertEquals(Paso.ESPERANDO, sesion.paso)
        assertTrue(lineas().contains("El servidor rechazó la cuenta: el servidor está en mantenimiento (código 6)."), lineas())
        assertTrue(lineas().contains("Reintento en 5 s (intento 1)."), lineas())

        // Sigue en mantenimiento: vuelve a probar, cada vez más espaciado.
        pasar(5_000)
        assertEquals(2, red.abiertas.size)
        sesion.alAbrir(red.ultima)
        assertEquals(listOf(Id.CA_LOGIN), red.idsEnviados())
        llega(ServidorFalso.rechazo(6))
        assertEquals(Paso.ESPERANDO, sesion.paso)
        assertTrue(lineas().contains("Reintento en 15 s (intento 2)."), lineas())

        // Terminó el mantenimiento: entra.
        pasar(15_000)
        assertEquals(3, red.abiertas.size)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(2000001L, 99, 1, "127.0.0.1", 6121))
        assertEquals(Paso.PERSONAJES, sesion.paso)

        // Nada de «El juego suspendió la cuenta», ni detenerse.
        assertTrue(eventos.none { it is Evento.AlertaDeCuenta }, eventos.filterIsInstance<Evento.AlertaDeCuenta>().toString())
        assertTrue(eventos.none { it is Evento.Detenida }, eventos.filterIsInstance<Evento.Detenida>().toString())
    }

    @Test fun `el código 6 con fecha también es el mantenimiento, como en el cliente del juego`() {
        // El cliente no mira la fecha: con el 6 siempre dice que es mantenimiento.
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.fijo(Id.AC_REFUSE_LOGIN, Escritor(21).u8(6).cadena("2026-12-21 12:00:00", 20).bytes()))
        assertEquals(Paso.ESPERANDO, sesion.paso)
        assertTrue(eventos.none { it is Evento.AlertaDeCuenta || it is Evento.Detenida })
    }

    @Test fun `la contraseña que ya no sirve sigue siendo una alerta y no se reintenta`() {
        sesion.iniciar(Cuenta("angel_M", "mala", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.rechazo(1))
        assertEquals(listOf(Evento.AlertaDeCuenta(TipoDeAlerta.CONTRASENA, 1)), eventos.filterIsInstance<Evento.AlertaDeCuenta>())
        assertEquals(Paso.DETENIDO, sesion.paso)
    }
}
