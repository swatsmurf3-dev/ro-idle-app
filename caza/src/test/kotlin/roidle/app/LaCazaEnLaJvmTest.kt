package roidle.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.LadoDeLaCaza
import roidle.caza.Plataforma
import roidle.caza.SinPantalla
import roidle.nucleo.Cuenta
import roidle.nucleo.Evento
import roidle.nucleo.TusGrupos
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * v1.310 (fase 11.1 del plan): la caza en su módulo, `caza/`, corre en la JVM sin Android, como correrá en el servidor. Lo mismo que las
 * pruebas de la app miran con Robolectric (v1.308 y v1.309), aquí sin Android: detenerla, el registro que le avisa a quien lo mira, tus
 * cuentas y tus grupos en archivos.
 */
class LaCazaEnLaJvmTest {
    @get:Rule val tmp = TemporaryFolder()

    /** Un lado que solo anota lo que la caza le pide (como el del servidor). */
    private class LadoDeMentira : LadoDeLaCaza {
        val pedido = ArrayList<String>()
        override fun enCurso(texto: String): Boolean { pedido += "aviso fijo: $texto"; return true }
        override fun avisar(id: Int, titulo: String, texto: String) { pedido += "aviso $id: $titulo" }
        override fun despierto(si: Boolean) { pedido += if (si) "despierto" else "dormir" }
        override fun termino() { pedido += "terminó" }
        override fun alReloj(tranquilo: Boolean) { pedido += "reloj" }
        override fun alertaDeCuenta(e: Evento.AlertaDeCuenta, quien: String): Pair<String, String>? { pedido += "alerta de $quien"; return null }
    }

    /** Espera a que la pantalla haga lo que tenía pendiente (lo de otra prueba), para empezar de cero. */
    private fun pantallaAlDia() {
        val listo = CountDownLatch(1)
        Plataforma.pantalla.despues(450) { listo.countDown() }
        assertTrue(listo.await(5, TimeUnit.SECONDS))
    }

    @Test fun `aquí no hay Android - la caza usa sus piezas de la JVM`() {
        assertNull(runCatching { Class.forName("android.content.Context") }.getOrNull())
        assertTrue(Plataforma.pantalla === SinPantalla)
        assertFalse(Plataforma.pantalla.enSuHilo())
    }

    @Test fun `la caza se detiene en la JVM - lo guarda en sus archivos y le avisa a su lado`() {
        val servidor = AlmacenesEnArchivos(tmp.root)
        Preferencias.guardarReanudar(servidor, 310)
        val lado = LadoDeMentira()
        val caza = Caza(servidor, lado)
        assertFalse(caza.andando)
        caza.detenerPorTi()
        // Una versión nueva que se instale después no vuelve a conectar sola (v1.211), y queda en su archivo.
        assertEquals(0, Preferencias.reanudar(AlmacenesEnArchivos(tmp.root)).first)
        assertEquals(listOf("dormir", "terminó"), lado.pedido)
        assertEquals("Detenida por ti.", Registro.motivoDeParada)
        assertFalse(Registro.activo)
        assertFalse(Caza.hayCaza)
        caza.alCerrar("Se cerró el programa.")
        assertEquals(listOf("dormir", "terminó"), lado.pedido)
        // Sin cuentas conectadas no hay despedidas que esperar (v1.311: el servidor las espera antes de salir).
        assertTrue(caza.esperarDespedidas(0))
    }

    @Test fun `cada línea del registro le llega también a quien la guarda aparte - y si falla, el registro sigue`() {
        // v1.311: el programa del servidor la escribe en su archivo, con la fecha.
        val guardadas = ArrayList<String>()
        try {
            Registro.alAnotar = { guardadas += it }
            Registro.anotar("Prueba: al archivo")
            assertEquals(listOf("Prueba: al archivo"), guardadas)
            Registro.alAnotar = { error("el disco está lleno") }
            Registro.anotar("Prueba: sigue")
            assertEquals(1, Registro.lineasCon("Prueba: sigue", 5).size)
        } finally {
            Registro.alAnotar = null
        }
    }

    @Test fun `el registro le avisa a quien lo mira en el hilo de la pantalla - una vez, a los 400 ms`() {
        pantallaAlDia()
        val avisos = AtomicInteger()
        val primero = CountDownLatch(1)
        var hilo = ""
        Registro.escuchar { hilo = Thread.currentThread().name; avisos.incrementAndGet(); primero.countDown() }
        try {
            val antes = System.nanoTime()
            Registro.anotar("Prueba: uno")
            Registro.anotar("Prueba: dos")
            assertTrue(primero.await(5, TimeUnit.SECONDS))
            assertTrue(System.nanoTime() - antes >= 400_000_000L)
            assertEquals("pantalla", hilo)
            pantallaAlDia()
            assertEquals(1, avisos.get())
        } finally {
            Registro.escuchar(null)
        }
    }

    @Test fun `tus cuentas y tus grupos en archivos - quedan al volver a abrir el programa`() {
        val servidor = AlmacenesEnArchivos(tmp.root)
        Credenciales.guardarCuenta(servidor, 0, Cuenta("ana", "clave1", "Ana"))
        Credenciales.guardarCuenta(servidor, 1, Cuenta("bea", "clave2", "Bea"))
        Credenciales.guardarCuenta(servidor, 3, Cuenta("eva", "clave3", "Eva"))
        Credenciales.guardarMapaFijadoDelLugar(servidor, 3, "prt_fild08")
        // La que lleva el autopiloto pasa al lugar 0 con lo suyo (como al conectar).
        Credenciales.intercambiar(servidor, 0, 3)
        val r = TusGrupos.Reparto(listOf(1, 1, TusGrupos.APAGADA, TusGrupos.APAGADA, TusGrupos.APAGADA, TusGrupos.APAGADA))
        Preferencias.guardarReparto(servidor, r)
        Preferencias.guardarUsarTorre(servidor, false)

        // El programa se cierra y vuelve a abrir: lo lee de sus archivos.
        val otraVez = AlmacenesEnArchivos(tmp.root)
        assertEquals(Cuenta("eva", "clave3", "Eva"), Credenciales.leer(otraVez))
        assertEquals(Cuenta("ana", "clave1", "Ana"), Credenciales.cuenta(otraVez, 3))
        assertEquals("prt_fild08", Credenciales.mapaFijadoDelLugar(otraVez, 0))
        assertEquals(listOf(0, 1, 3), Credenciales.lugaresGuardados(otraVez))
        assertFalse(Credenciales.cifradas(otraVez))
        assertEquals(r, Preferencias.reparto(otraVez))
        assertTrue(Preferencias.grupo(otraVez).activo)
        assertFalse(LoQueHaceLaApp.encendida(otraVez, "torre"))
        assertFalse(Preferencias.haceSolo(otraVez, "torre", "Eva"))
    }
}
