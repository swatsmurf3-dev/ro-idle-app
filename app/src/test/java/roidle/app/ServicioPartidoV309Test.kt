package roidle.app

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowPowerManager
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.LadoDeLaCaza
import roidle.nucleo.Evento

/**
 * v1.309 (fase 11.1 del plan, la caza sin Android): el servicio partido en dos. La caza ([Caza]) no usa Android: lo guardado va por sus
 * almacenes y lo de afuera por su lado ([LadoDeLaCaza]). El servicio de Android ([ServicioCaza]) es ese lado en el celular: la notificación
 * fija, los avisos, el wake lock y cerrarse, como antes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ServicioPartidoV309Test {
    @get:Rule val tmp = TemporaryFolder()
    private val contexto: Context = ApplicationProvider.getApplicationContext()

    /** Un lado que solo anota lo que la caza le pide (como el del servidor, sin Android). */
    private class LadoDeMentira : LadoDeLaCaza {
        val pedido = ArrayList<String>()
        override fun enCurso(texto: String): Boolean { pedido += "aviso fijo: $texto"; return true }
        override fun avisar(id: Int, titulo: String, texto: String) { pedido += "aviso $id: $titulo" }
        override fun despierto(si: Boolean) { pedido += if (si) "despierto" else "dormir" }
        override fun termino() { pedido += "terminó" }
        override fun alReloj(tranquilo: Boolean) { pedido += "reloj" }
        override fun alertaDeCuenta(e: Evento.AlertaDeCuenta, quien: String): Pair<String, String>? { pedido += "alerta de $quien"; return null }
    }

    @Test fun `la caza se detiene sin Android - lo guarda donde corre y le avisa a su lado`() {
        val servidor = AlmacenesEnArchivos(tmp.root)
        Preferencias.guardarReanudar(servidor, 309)
        val lado = LadoDeMentira()
        val caza = Caza(servidor, lado)
        assertFalse(caza.andando)
        caza.detenerPorTi()
        // Una versión nueva que se instale después no vuelve a conectar sola (v1.211), también en el servidor.
        assertEquals(0, Preferencias.reanudar(servidor).first)
        assertEquals(listOf("dormir", "terminó"), lado.pedido)
        assertEquals("Detenida por ti.", Registro.motivoDeParada)
        assertFalse(Registro.activo)
        assertFalse(Caza.hayCaza)
        // Cerrar el lado con la caza parada no hace nada más.
        caza.alCerrar("Se cerró el programa.")
        assertEquals(listOf("dormir", "terminó"), lado.pedido)
    }

    @Test fun `«Detener» de la notificación detiene la caza y cierra el servicio, como antes`() {
        val servicio = Robolectric.buildService(ServicioCaza::class.java).create().get()
        Preferencias.guardarReanudar(contexto, 309)
        val r = servicio.onStartCommand(Intent(contexto, ServicioCaza::class.java).setAction(ServicioCaza.ACCION_DETENER), 0, 1)
        assertEquals(Service.START_NOT_STICKY, r)
        assertTrue(shadowOf(servicio).isStoppedBySelf)
        assertEquals(0, Preferencias.reanudar(contexto).first)
        assertEquals("Detenida por ti.", Registro.motivoDeParada)
    }

    @Test fun `lo que la caza le pide a Android - el aviso fijo, los avisos y mantenerse despierto`() {
        val servicio = Robolectric.buildService(ServicioCaza::class.java).create().get()
        assertTrue(servicio.enCurso("2 cuentas en la app · Cazando"))
        val fija = shadowOf(servicio).lastForegroundNotification
        assertEquals("2 cuentas en la app · Cazando", fija.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        assertEquals(listOf("Detener"), fija.actions.map { it.title.toString() })
        servicio.avisar(14, "Misión lista", "Entrégala en Prontera.")
        val aviso = shadowOf(contexto.getSystemService(NotificationManager::class.java)).getNotification(14)
        assertEquals("Misión lista", aviso.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        servicio.despierto(true)
        val candado = ShadowPowerManager.getLatestWakeLock()
        assertTrue(candado.isHeld)
        servicio.despierto(false)
        assertFalse(candado.isHeld)
        servicio.termino()
        assertTrue(shadowOf(servicio).isStoppedBySelf)
    }

    @Test fun `sin caza andando, cambiar tus grupos no despierta al servicio`() {
        assertFalse(Caza.hayCaza)
        assertFalse(ServicioCaza.reacomodar(contexto))
        assertEquals(null, shadowOf(contexto as android.app.Application).nextStartedService)
    }
}
