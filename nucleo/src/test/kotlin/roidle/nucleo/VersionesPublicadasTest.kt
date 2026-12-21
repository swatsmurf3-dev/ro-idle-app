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

    @Test
    fun `con el programa del servidor en la misma version, el celular baja el apk`() {
        // v1.311: cada versión trae también roidle-servidor-vNNN.jar, antes o después del APK.
        val jar = """{"id":71,"name":"roidle-servidor-v295.jar","size":8079100,"state":"uploaded"}"""
        val apk = """{"id":72,"name":"ro-idle-v295.apk","size":10058402,"state":"uploaded"}"""
        for (archivos in listOf("$jar,$apk", "$apk,$jar")) {
            val v = VersionesPublicadas.masNueva("""[{"tag_name":"v295","draft":false,"prerelease":false,"assets":[$archivos]}]""", 294)!!
            assertEquals(72L, v.apkId)
            assertEquals("ro-idle-v295.apk", v.archivo)
        }
        // Una versión que solo trajera el programa del servidor no es una versión para el celular.
        assertNull(VersionesPublicadas.masNueva("""[{"tag_name":"v296","draft":false,"prerelease":false,"assets":[$jar]}]""", 294))
    }
}
