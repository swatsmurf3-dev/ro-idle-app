package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VersionesPublicadasTest {
    private fun release(tag: String, apk: String? = "ro-idle-$tag.apk", id: Long = 900L, draft: Boolean = false, pre: Boolean = false,
        estado: String = "uploaded") =
        """{"tag_name":"$tag","draft":$draft,"prerelease":$pre,"assets":[""" +
            (if (apk == null) "" else """{"id":$id,"name":"$apk","size":10463663,"state":"$estado"}""") + "]}"

    @Test
    fun `lee el numero de la etiqueta como lo publica el workflow`() {
        assertEquals(205, VersionesPublicadas.numero("v205"))
        assertEquals(205, VersionesPublicadas.numero("v1.205"))
        assertEquals(205, VersionesPublicadas.numero("1.205"))
        assertNull(VersionesPublicadas.numero("cliente-del-juego"))
        assertNull(VersionesPublicadas.numero("v0"))
    }

    @Test
    fun `elige la mas nueva con apk y mayor que la instalada`() {
        val json = "[" + listOf(release("v203", id = 3), release("v205", id = 5), release("v204", id = 4)).joinToString(",") + "]"
        val v = VersionesPublicadas.masNueva(json, 203)!!
        assertEquals(205, v.numero)
        assertEquals(5L, v.apkId)
        assertEquals("ro-idle-v205.apk", v.archivo)
        assertEquals(10463663L, v.tamano)
        assertEquals("1.205", v.nombre)
        // Ya instalada la última: nada que hacer.
        assertNull(VersionesPublicadas.masNueva(json, 205))
        assertNull(VersionesPublicadas.masNueva("[]", 1))
    }

    @Test
    fun `no toma borradores, pre-versiones ni releases sin apk subido`() {
        val json = "[" + listOf(release("v209", draft = true), release("v208", pre = true), release("v207", apk = null),
            release("v206", apk = "notas.txt"), release("v210", estado = "starter"), release("v204", id = 44)).joinToString(",") + "]"
        assertEquals(204, VersionesPublicadas.masNueva(json, 203)?.numero)
        assertNull(VersionesPublicadas.masNueva(json, 204))
    }
}
