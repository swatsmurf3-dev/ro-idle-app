package roidle.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.Guardado
import java.io.File

/**
 * v1.307 (fase 11.1 del plan, la caza sin Android): lo guardado de la app pasa por [roidle.caza.Almacenes]. En el celular sigue en las
 * mismas SharedPreferences y la misma carpeta de antes, con las mismas claves; y el servidor ([AlmacenesEnArchivos]) guarda igual.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LoGuardadoV307Test {
    @get:Rule val tmp = TemporaryFolder()
    private val contexto: Context = ApplicationProvider.getApplicationContext()
    private fun deAndroid() = contexto.getSharedPreferences("preferencias", Context.MODE_PRIVATE)

    @Test fun `lo que guarda la app queda en las SharedPreferences de antes, con la misma clave`() {
        Preferencias.guardarPorSuCuenta(contexto, true)
        assertTrue(deAndroid().getBoolean("por_su_cuenta", false))
        // Y al revés: lo que ya estaba guardado de antes se lee igual, con el Context o con lo de la caza.
        deAndroid().edit().putBoolean("usar_torre", false).commit()
        assertFalse(Preferencias.usarTorre(contexto))
        assertFalse(Preferencias.usarTorre(contexto.almacenes))
        Preferencias.guardarUsarTorre(contexto.almacenes, true)
        assertTrue(deAndroid().getBoolean("usar_torre", false))
    }

    @Test fun `los archivos sueltos, en la carpeta de la app`() {
        assertEquals(contexto.filesDir, contexto.almacenes.carpeta)
        assertTrue(Preferencias.guardarCodex(contexto, "{}"))
        assertTrue(File(contexto.filesDir, "codex-botin.json").exists())
    }

    @Test fun `lo que sigue con tus cuentas también guarda igual - el reparto de tus grupos`() {
        val r = roidle.nucleo.TusGrupos.Reparto(listOf(1, 1, roidle.nucleo.TusGrupos.SOLA, roidle.nucleo.TusGrupos.SOLA, roidle.nucleo.TusGrupos.APAGADA, roidle.nucleo.TusGrupos.APAGADA))
        Preferencias.guardarReparto(contexto, r)
        assertEquals(roidle.nucleo.TusGrupos.aTexto(r), deAndroid().getString("tg_reparto", null))
    }

    /** Lo mismo en un guardado: varios cambios en un editor, remove, put de null, clear y otro tipo. */
    private fun hacer(g: Guardado) {
        g.edit().putString("a", "1").putInt("b", 2).putLong("c", 3L).putFloat("d", 4.5f).putBoolean("e", true).apply()
        g.edit().remove("a").putString("b2", null).putInt("b", 7).apply()
        g.edit().putString("f", "x").clear().putString("g", "y").commit()
        g.edit().putLong("h", Long.MAX_VALUE).apply()
    }

    @Test fun `el servidor guarda igual que el celular`() {
        val celular = contexto.almacenes.guardado("prueba-v307")
        val servidor = AlmacenesEnArchivos(tmp.root).guardado("prueba-v307")
        hacer(celular)
        hacer(servidor)
        assertEquals(celular.all, servidor.all)
        // Como en Android, clear() borra lo de antes, no lo que se puso en el mismo editor (ni antes ni después de llamarlo).
        assertEquals(mapOf("f" to "x", "g" to "y", "h" to Long.MAX_VALUE), servidor.all)
        // Y al volver a abrirlo, lo mismo.
        assertEquals(celular.all, AlmacenesEnArchivos(tmp.root).guardado("prueba-v307").all)
    }
}
