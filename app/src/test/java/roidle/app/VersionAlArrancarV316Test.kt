package roidle.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import roidle.caza.BuildConfigLite

/**
 * v1.316: la versión de la app la ponía la pantalla ([MainActivity]). Si Android volvía a arrancar el servicio sin ella (lo cerró por falta de
 * memoria y lo reinicia solo), el juego veía «RoIdleApp/? (Android)» y el informe decía «versión ?». Ahora la pone la app al arrancar
 * ([AppRoIdle]), antes que la pantalla y el servicio.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VersionAlArrancarV316Test {
    private val contexto: Context = ApplicationProvider.getApplicationContext()

    @Test fun `la app le dice al juego su versión aunque arranque sin la pantalla`() {
        val suVersion = contexto.packageManager.getPackageInfo(contexto.packageName, 0).versionName
        assertTrue(!suVersion.isNullOrBlank())
        // Como en un proceso nuevo que arranca el servicio: nadie abrió la pantalla.
        BuildConfigLite.version = "?"
        (contexto as AppRoIdle).onCreate()
        assertNotEquals("?", BuildConfigLite.version)
        assertEquals(suVersion, BuildConfigLite.version)
        assertTrue(BuildConfigLite.agente, BuildConfigLite.agente.startsWith("RoIdleApp/$suVersion ("))
    }
}
