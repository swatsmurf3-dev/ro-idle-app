package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CuraTanqueTest {
    @Test fun conTanqueSeCuraAntes() {
        assertEquals(80, ConfigDeRol.limiarDeCura(Rol.APOYO, true)); assertEquals(70, ConfigDeRol.limiarDeCura(Rol.APOYO_ATAQUE, true))
        assertEquals(50, ConfigDeRol.limiarDeCura(Rol.APOYO_ATAQUE, false))
    }

    @Test fun elTanqueBebeAl50ConTodasLasDeSuMochila() {
        val c = org.json.JSONObject("""{"sobrevivencia":{"pocoesHp":{"auto":true,"itens":[501],"abaixoDe":30}}}""")
        val r = ConfigDeRol.pociones(c, Rol.TANQUE, true, listOf(502, 501, 909))!!
        assertEquals(listOf(501, 502) to 50, EditarConfig.pocionesDe(r, "pocoesHp"))
        assertNull(ConfigDeRol.pociones(r, Rol.TANQUE, true, listOf(502, 501)))
    }

    @Test fun sinPocionesNoToca() { assertNull(ConfigDeRol.pociones(org.json.JSONObject(), Rol.TANQUE, true, listOf(909))) }
}
