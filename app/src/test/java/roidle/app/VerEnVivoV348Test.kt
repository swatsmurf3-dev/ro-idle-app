package roidle.app

import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

/**
 * «Ver en vivo» (v1.348), la pantalla: corre en el proceso de la caza, así que lo que no pueda hacer lo dice y se cierra, sin caerse.
 * Lo que hace con la página del juego (el guion, el espejo, el puente) se prueba en el núcleo (`VerEnVivoV348Test`) y, con la página
 * real, con `herramientas/en-vivo/probar.js`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VerEnVivoV348Test {
    private val contexto: Context = ApplicationProvider.getApplicationContext()

    @After fun despues() {
        EnVivoActivity.soporteDePrueba = null
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun pedido() = Intent(contexto, EnVivoActivity::class.java).putExtra("nombre", "Prueba").putExtra("ranura", -1)

    /** La WebView que la pantalla tiene puesta, o null si ya la quitó. */
    private fun paginaDe(v: View?): WebView? = when (v) {
        is WebView -> v
        is ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { paginaDe(v.getChildAt(it)) }
        else -> null
    }

    private fun paginaDe(a: android.app.Activity): WebView? = paginaDe(a.findViewById<View>(android.R.id.content))

    @Test fun `sin lo que hace falta de la WebView lo dice y se cierra sola`() {
        EnVivoActivity.soporteDePrueba = false
        val ctl = Robolectric.buildActivity(EnVivoActivity::class.java, pedido()).create()
        assertTrue(ctl.get().isFinishing)
        assertEquals(EnVivoActivity.FALTA_WEBVIEW, ShadowToast.getTextOfLatestToast())
        assertFalse(EnVivoActivity.hayAbierta())
        ctl.destroy()
    }

    @Test fun `la WebView de las pruebas no trae lo que hace falta - no se ofrece`() {
        assertFalse(EnVivoActivity.soportado())
    }

    @Test fun `si la WebView no deja preparar la página se cierra diciéndolo y no se cae`() {
        // Se da por buena sin preguntarle, y al preparar la página resulta que no (la de las pruebas no deja poner el objeto de la app):
        // nada de eso puede tumbar el proceso, que es el de la caza.
        EnVivoActivity.soporteDePrueba = true
        val ctl = Robolectric.buildActivity(EnVivoActivity::class.java, pedido()).create()
        val act = ctl.get()
        assertTrue(act.isFinishing)
        assertEquals("No pude abrir el juego en vivo en este teléfono (UnsupportedOperationException). La caza sigue igual.", ShadowToast.getTextOfLatestToast())
        assertTrue(Registro.bitacora(50).contains("Ver en vivo: no pude preparar la pantalla del juego (UnsupportedOperationException"))
        assertFalse(EnVivoActivity.hayAbierta())
        // Cerrarla después no hace nada raro (ni con lo que quedó a medias).
        ctl.start().resume().pause().stop().destroy()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(EnVivoActivity.hayAbierta())
    }

    @Test fun `si el motor de la página se cae o Android lo cierra por memoria, la pantalla lo atiende - la app no se cierra`() {
        // Sin atenderlo (devolver true), Android cierra la app entera: con «Ver en vivo» abierto se llevaría a la caza.
        for (seCayo in listOf(false, true)) {
            EnVivoActivity.soporteDePrueba = true
            val ctl = Robolectric.buildActivity(EnVivoActivity::class.java, pedido()).create()
            val act = ctl.get()
            val pagina = paginaDe(act)!!
            val cliente = shadowOf(pagina).webViewClient
            assertTrue(cliente.onRenderProcessGone(pagina, MotorCerrado(seCayo)))
            // Esa página ya no sirve: fuera de la pantalla y destruida.
            assertEquals(null, paginaDe(act))
            assertTrue(shadowOf(pagina).wasDestroyCalled())
            assertTrue(Registro.bitacora(50).contains(if (seCayo) "Ver en vivo: el motor de la página del juego se cayó; cierro la pantalla. La caza sigue igual."
                else "Ver en vivo: Android cerró el motor de la página del juego (le faltaba memoria al teléfono); cierro la pantalla. La caza sigue igual."))
            // Y si avisa otra vez (el motor es uno para todas las páginas de la app), tampoco pasa nada.
            assertTrue(cliente.onRenderProcessGone(pagina, MotorCerrado(seCayo)))
            assertTrue(act.isFinishing)
            ctl.start().resume().pause().stop().destroy()
            shadowOf(Looper.getMainLooper()).idle()
            assertFalse(EnVivoActivity.hayAbierta())
        }
    }

    @Test fun `jugando a mano, si el motor de la página se cierra la app no se cae - esa pantalla se cierra y el personaje sigue a mano`() {
        // El motor es el mismo para «Jugar a mano» y «Ver en vivo»: si una de las dos no lo atiende, Android cierra la app igual.
        val ctl = Robolectric.buildActivity(JuegoActivity::class.java,
            Intent(contexto, JuegoActivity::class.java).putExtra("nombre", "Prueba").putExtra("ranura", -1)).create().start().resume()
        val act = ctl.get()
        assertFalse(act.isFinishing)
        assertTrue(JuegoActivity.hayAbiertas())
        val pagina = paginaDe(act)!!
        assertTrue(shadowOf(pagina).webViewClient.onRenderProcessGone(pagina, MotorCerrado(false)))
        assertTrue(act.isFinishing)
        assertEquals(JuegoActivity.MOTOR_CAIDO, ShadowToast.getTextOfLatestToast())
        assertEquals(null, paginaDe(act))
        assertTrue(shadowOf(pagina).wasDestroyCalled())
        assertFalse(JuegoActivity.hayAbiertas())
        assertTrue(Registro.bitacora(50).contains("Jugar a mano (Prueba sigue a mano): el motor de la página se cerró (falta de memoria o una falla); cierro esa pantalla."))
        // No vuelve al automático por su cuenta: eso lo decide quien juega.
        assertEquals(null, shadowOf(act).nextStartedService)
        ctl.pause().stop().destroy()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test fun `las otras pantallas con una página también lo atienden - el motor es uno solo para toda la app`() {
        // Crear la cuenta y el motor de la wiki: si una sola pantalla no atiende el aviso, Android cierra la app entera.
        val crear = Robolectric.buildActivity(CrearCuentaActivity::class.java, Intent(contexto, CrearCuentaActivity::class.java)).setup()
        val wiki = Robolectric.buildActivity(MotorWikiActivity::class.java, Intent(contexto, MotorWikiActivity::class.java)).setup()
        for ((ctl, aviso, cual) in listOf(Triple(crear, CrearCuentaActivity.MOTOR_CAIDO, "Crear cuenta"), Triple(wiki, MotorWikiActivity.MOTOR_CAIDO, "Motor de la wiki"))) {
            val act = ctl.get()
            assertFalse(act.isFinishing)
            val pagina = paginaDe(act)!!
            val cliente = shadowOf(pagina).webViewClient
            assertTrue(cliente.onRenderProcessGone(pagina, MotorCerrado(false)))
            assertTrue(act.isFinishing)
            assertEquals(aviso, ShadowToast.getTextOfLatestToast())
            assertEquals(null, paginaDe(act))
            assertTrue(shadowOf(pagina).wasDestroyCalled())
            assertTrue(Registro.bitacora(50).contains("$cual: el motor de la página se cerró (falta de memoria o una falla); cierro esa pantalla."))
            // Otra vez (o ya cerrándose): atendido igual, sin nada más.
            assertTrue(cliente.onRenderProcessGone(pagina, MotorCerrado(true)))
            ctl.pause().stop().destroy()
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    @Test fun `lo que la caza le pida a una pantalla ya cerrada no hace nada`() {
        EnVivoActivity.soporteDePrueba = false
        val ctl = Robolectric.buildActivity(EnVivoActivity::class.java, pedido()).create()
        val act = ctl.get()
        // Llega tarde, desde el hilo de las sesiones: se ignora.
        act.estado("Cargando el mapa…", false)
        act.estado("", true)
        act.recargar("la app perdió la conexión con el juego y vuelve a entrar")
        act.preparar("(function(){})();")
        act.alMarco(Any(), "o|a-1")
        act.terminar("La app soltó a Prueba para jugarlo a mano.")
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(EnVivoActivity.FALTA_WEBVIEW, ShadowToast.getTextOfLatestToast())
        ctl.destroy()
    }
}

/** Lo que Android le dice a la pantalla cuando el motor de la página dejó de existir. */
private class MotorCerrado(private val seCayo: Boolean) : RenderProcessGoneDetail() {
    override fun didCrash(): Boolean = seCayo
    override fun rendererPriorityAtExit(): Int = 0
}
