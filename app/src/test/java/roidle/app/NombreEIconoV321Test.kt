package roidle.app

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.hypot

/**
 * v1.321: la app se llama Ubaldo (antes, RO Idle) y tiene su icono (antes, la brújula de Android). Por dentro es la misma: con otro paquete,
 * Android la instalaría aparte, sin tus cuentas, y la de antes no se actualizaría más.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "xxhdpi")
class NombreEIconoV321Test {
    private val contexto: Context = ApplicationProvider.getApplicationContext()
    private val pm = contexto.packageManager

    @Test fun `se llama Ubaldo y para Android sigue siendo la misma app`() {
        val abrir = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(contexto.packageName)
        val enElLanzador = pm.queryIntentActivities(abrir, 0).single()
        assertEquals("Ubaldo", enElLanzador.loadLabel(pm).toString())
        assertEquals("Ubaldo", contexto.applicationInfo.loadLabel(pm).toString())
        // El paquete (para actualizarse encima, con tus cuentas) y la pantalla que abre (para que no se pierda el acceso directo del inicio).
        assertEquals("roidle.app", contexto.packageName)
        assertEquals("roidle.app.MainActivity", enElLanzador.activityInfo.name)
    }

    @Test fun `el icono es el suyo y ningún teléfono le recorta el dibujo`() {
        assertEquals(R.mipmap.icono, contexto.applicationInfo.icon)
        val icono = contexto.getDrawable(R.mipmap.icono) as AdaptiveIconDrawable
        guardar(pintar(icono, 432), "30-icono")
        for ((capa, nombre) in listOf(icono.foreground to "el dibujo", icono.monochrome!! to "el de un color")) {
            val b = pintar(capa, 432) // 4 px por dp: el icono adaptable mide 108 dp y lo que siempre se ve es el círculo de 66 dp del centro
            var pintados = 0
            for (y in 0 until b.height) for (x in 0 until b.width) if (b.getPixel(x, y) ushr 24 > 0) {
                pintados++
                assertTrue("$nombre se sale en ($x, $y)", hypot(x + 0.5 - 216, y + 0.5 - 216) <= 33 * 4)
            }
            assertTrue("$nombre: $pintados px", pintados > 10_000)
        }
        // El fondo cubre todo: sin huecos en las esquinas, con la forma que sea.
        val fondo = pintar(icono.background, 108)
        assertTrue((0 until 108).all { x -> (0 until 108).all { y -> fondo.getPixel(x, y) ushr 24 == 255 } })
    }

    @Test fun `los avisos van con su nombre y el fijo con su icono`() {
        val servicio = Robolectric.buildService(ServicioCaza::class.java).create().get()
        servicio.enCurso("2 cuentas en la app · Cazando")
        val fijo = shadowOf(servicio).lastForegroundNotification
        assertEquals("Ubaldo", fijo.titulo())
        assertEquals(R.drawable.icono_aviso, fijo.smallIcon.resId)
        guardar(pintar(contexto.getDrawable(R.drawable.icono_aviso)!!, 96), "30b-icono-del-aviso")

        Actualizador.alActualizarse(contexto)
        val hecha = shadowOf(contexto.getSystemService(NotificationManager::class.java)).allNotifications.single { "se actualizó" in it.titulo() }
        assertTrue(hecha.titulo(), hecha.titulo().startsWith("Ubaldo se actualizó a la v"))
    }

    @Test fun `ningún texto de la app dice el nombre de antes`() {
        val fuentes = listOf("src/main", "../caza/src/main", "../nucleo/src/main").flatMap { File(it).walk() }.filter { it.extension in setOf("kt", "xml") }
        assertTrue("${fuentes.size} archivos", fuentes.size > 150)
        val textos = fuentes.flatMap { f -> f.readLines().filter { NOMBRE_DE_ANTES.containsMatchIn(it) }.map { f.name to it.trim() } }
        // Solo en Grupo.kt: los grupos que la app creó hasta la v1.267 se llaman «RO Idle Nombre» en el juego, y los tuyos los siguen aceptando.
        assertEquals(emptyList<Pair<String, String>>(), textos.filter { it.first != "Grupo.kt" })
    }

    private fun Notification.titulo() = extras.getCharSequence(Notification.EXTRA_TITLE).toString()

    private fun pintar(d: Drawable, lado: Int): Bitmap = Bitmap.createBitmap(lado, lado, Bitmap.Config.ARGB_8888).also {
        d.setBounds(0, 0, lado, lado)
        d.draw(Canvas(it))
    }

    /** Para mirarlo con las demás capturas (`app/build/capturas/`). */
    private fun guardar(b: Bitmap, nombre: String) =
        File("build/capturas/$nombre.png").apply { parentFile!!.mkdirs() }.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }

    private companion object {
        val NOMBRE_DE_ANTES = Regex("\"[^\"]*RO Idle")
    }
}
