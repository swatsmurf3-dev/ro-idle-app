package roidle.caza

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Lo guardado en archivos (v1.307): lo que el servidor guarda donde el celular usa las SharedPreferences de Android. */
class AlmacenesEnArchivosTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun `lee lo que se escribió, con su tipo, y sin nada da el valor por omisión`() {
        val g = AlmacenesEnArchivos(tmp.root).guardado("roidle")
        assertEquals("nada", g.getString("x", "nada"))
        assertNull(g.getString("x", null))
        assertEquals(7, g.getInt("x", 7))
        assertFalse(g.contains("x"))
        g.edit().putString("s", "hola").putInt("i", 3).putLong("l", 5_000_000_000L).putFloat("f", 1.5f).putBoolean("b", true).apply()
        assertEquals("hola", g.getString("s", null))
        assertEquals(3, g.getInt("i", 0))
        assertEquals(5_000_000_000L, g.getLong("l", 0))
        assertEquals(1.5f, g.getFloat("f", 0f))
        assertTrue(g.getBoolean("b", false))
        assertTrue(g.contains("s"))
        assertEquals(setOf("s", "i", "l", "f", "b"), g.all.keys)
    }

    @Test fun `queda guardado en el archivo - otra vez abierto lo lee igual`() {
        val a = AlmacenesEnArchivos(tmp.root)
        a.guardado("historial-combate").edit().putString("datos", "{\"a\":1}").putLong("en", Long.MIN_VALUE).putFloat("calibracion", 0.875f).commit()
        val otra = AlmacenesEnArchivos(tmp.root).guardado("historial-combate")
        assertEquals("{\"a\":1}", otra.getString("datos", null))
        assertEquals(Long.MIN_VALUE, otra.getLong("en", 0))
        assertEquals(0.875f, otra.getFloat("calibracion", 0f))
        // Cada nombre, su archivo: otro nombre no ve nada.
        assertFalse(AlmacenesEnArchivos(tmp.root).guardado("armazem").contains("datos"))
    }

    @Test fun `el mismo nombre da el mismo guardado`() {
        val a = AlmacenesEnArchivos(tmp.root)
        assertSame(a.guardado("armazem"), a.guardado("armazem"))
    }

    @Test fun `como en Android - remove, un put de null, clear antes que los put y el último cambio de cada clave`() {
        val g = AlmacenesEnArchivos(tmp.root).guardado("roidle")
        g.edit().putString("a", "1").putString("b", "2").putString("c", "3").apply()
        g.edit().remove("a").putString("b", null).apply()
        assertEquals(setOf("c"), g.all.keys)
        // clear() borra lo que ya estaba guardado, no lo que se puso en el mismo editor (aunque se pusiera antes de llamarlo).
        g.edit().putString("d", "4").clear().apply()
        assertEquals(setOf("d"), g.all.keys)
        g.edit().putInt("n", 1).putInt("n", 2).remove("n").putInt("n", 3).apply()
        assertEquals(3, g.getInt("n", 0))
        // Un editor que no se guardó no cambia nada.
        g.edit().putInt("n", 9)
        assertEquals(3, g.getInt("n", 0))
    }

    @Test fun `leer con otro tipo es un error, como en Android`() {
        val g = AlmacenesEnArchivos(tmp.root).guardado("roidle")
        g.edit().putLong("torre_semana", 12L).apply()
        assertFailsWith<ClassCastException> { g.getInt("torre_semana", 0) }
    }

    @Test fun `un archivo roto se aparta y se empieza de cero`() {
        val a = AlmacenesEnArchivos(tmp.root)
        a.guardado("roidle").edit().putString("x", "1").commit()
        val archivo = tmp.root.resolve("guardado/roidle.json")
        archivo.writeText("{esto no es JSON")
        val g = AlmacenesEnArchivos(tmp.root).guardado("roidle")
        assertNull(g.getString("x", null))
        assertTrue(tmp.root.resolve("guardado/roidle.json.roto").exists())
        g.edit().putString("x", "2").commit()
        assertEquals("2", AlmacenesEnArchivos(tmp.root).guardado("roidle").getString("x", null))
    }

    @Test fun `un nombre con barras no sale de su carpeta`() {
        val a = AlmacenesEnArchivos(tmp.root)
        a.guardado("../afuera").edit().putBoolean("x", true).commit()
        assertTrue(a.guardado("../afuera").getBoolean("x", false))
        assertEquals(listOf("guardado"), tmp.root.list()!!.toList())
    }

    @Test fun `tus cuentas van aparte, sin cifrar, y quedan al volver a abrir`() {
        val a = AlmacenesEnArchivos(tmp.root)
        assertFalse(a.cifrado)
        assertSame(a.secreto(), a.secreto())
        a.secreto().edit().putString("usuario", "jugadora").putString("contrasena", "secreta").apply()
        // No es ningún guardado con nombre, ni siquiera el del mismo archivo.
        assertNull(a.guardado("cuentas").getString("usuario", null))
        assertNull(a.guardado("secreto").getString("usuario", null))
        assertEquals("secreta", AlmacenesEnArchivos(tmp.root).secreto().getString("contrasena", null))
        assertTrue(tmp.root.resolve("secreto/cuentas.json").isFile)
    }

    @Test fun `lo lee solo su usuario, como lo privado de Android`() {
        val a = AlmacenesEnArchivos(tmp.root)
        a.secreto().edit().putString("usuario", "jugadora").commit()
        a.guardado("preferencias").edit().putBoolean("x", true).commit()
        val posix = try {
            java.nio.file.Files.getPosixFilePermissions(tmp.root.toPath())
            true
        } catch (_: UnsupportedOperationException) {
            false
        }
        if (!posix) return
        fun permisos(ruta: String) = java.nio.file.attribute.PosixFilePermissions.toString(
            java.nio.file.Files.getPosixFilePermissions(tmp.root.resolve(ruta).toPath()))
        assertEquals("rwx------", permisos("secreto"))
        assertEquals("rw-------", permisos("secreto/cuentas.json"))
        assertEquals("rwx------", permisos("guardado"))
        assertEquals("rw-------", permisos("guardado/preferencias.json"))
    }
}
