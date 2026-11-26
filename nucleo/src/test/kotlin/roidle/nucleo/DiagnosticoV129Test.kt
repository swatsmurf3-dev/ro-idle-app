package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Lo que mostró el diagnóstico de la v1.129 cazando con el grupo (26-nov). */
class DiagnosticoV129Test {
    private val datos = DatosDelJuego.delRecurso()

    @Test fun elPistoleroSiempreMandaSusCuatroInterruptores() {
        // «config-invalida · justiceiro.panico · esperava verdadeiro ou falso»: el servidor rechazaba la config entera.
        val pistolero = PerfilDeCombate("Stravline", 24, 55, Atributos(1, 52, 1, 5, 61, 1), 1708, "Revolver", mapOf(500 to 2, 502 to 1, 505 to 1))
        for (base in listOf(JSONObject(), JSONObject().put("justiceiro", JSONObject().put("caraOuCoroa", true).put("panico", "si")))) {
            val j = ConfigDeRol.aplicar(base, pistolero, Rol.DISTANCIA, true, true, null, false).getJSONObject("justiceiro")
            listOf("caraOuCoroa", "aumentarPrecisao", "panico", "resistenciaFinal", "ataqueGatling").forEach { assertTrue(j.opt(it) is Boolean, "$it = ${j.opt(it)}") }
            assertTrue(j.opt("moedasMinimas") is Int)
        }
        // Lo que el jugador encendió a mano se respeta mientras no haya ataques de moneda que compitan.
        val mano = JSONObject().put("justiceiro", JSONObject().put("aumentarPrecisao", true))
        assertTrue(ConfigDeRol.aplicar(mano, pistolero, Rol.DISTANCIA, true, true, null, false).getJSONObject("justiceiro").getBoolean("aumentarPrecisao"))
    }

    @Test fun esconderseRevelarYSantuarioNoSeMantienenSolos() {
        // El asesino quedaba con «Furtividade → él mismo (mantener)» y el sacerdote con Revelação y Santuário.
        val asesino = PerfilDeCombate("Relekr", 12, 63, Atributos(51, 57, 18, 10, 32, 2), 3683, "Katar", mapOf(135 to 2, 51 to 6, 138 to 10),
            apoyosDelJuego = mapOf(135 to ("buff" to false), 51 to ("buff" to false), 138 to ("buff" to true)))
        assertEquals(listOf(138), ConfigDeRol.apoyos(asesino, Rol.CUERPO, true, true).map { it.getInt("skillId") })
        val sacerdote = PerfilDeCombate("SWATSKN", 8, 64, Atributos(1, 1, 42, 60, 51, 4), 3359, "Book", mapOf(28 to 10, 70 to 2, 24 to 1, 34 to 10),
            apoyosDelJuego = mapOf(28 to ("cura" to true), 70 to ("cura" to true), 24 to ("buff" to false), 34 to ("buff" to true)))
        assertEquals(listOf(28, 34), ConfigDeRol.apoyos(sacerdote, Rol.APOYO, true, true).map { it.getInt("skillId") })
        // Y si ya estaban en su lista (de una versión anterior), salen.
        val vieja = JSONObject().put("suporte", JSONObject().put("lista", JSONArray().put(JSONObject().put("skillId", 135).put("destino", "eu").put("gatilho", "manter"))))
        val lista = ConfigDeRol.aplicar(vieja, asesino, Rol.CUERPO, true, true, null, false).getJSONObject("suporte").getJSONArray("lista")
        assertEquals(listOf(138), (0 until lista.length()).map { lista.getJSONObject(it).getInt("skillId") })
    }

    @Test fun envenenarArmaSoloDondeAyuda() {
        // En la Prisión de Glast Heim (no-muertos) el veneno casi no hiere; contra Chonchon (viento) pega un 25 % más.
        assertTrue(Encantos.rinde(5, "gl_prison", datos)!! < 0.7, "gl_prison ${Encantos.rinde(5, "gl_prison", datos)}")
        assertTrue(138 in Encantos.queNoConvienen("gl_prison", datos))
        assertTrue(Encantos.rinde(5, "gef_fild04", datos)!! >= 1.05, "gef_fild04 ${Encantos.rinde(5, "gef_fild04", datos)}")
        assertFalse(138 in Encantos.queNoConvienen("gef_fild04", datos))
        // Sin saber qué hay en el mapa, no se encanta.
        assertTrue(138 in Encantos.queNoConvienen("mapa_que_no_existe", datos))
        val asesino = PerfilDeCombate("Relekr", 12, 63, Atributos(51, 57, 18, 10, 32, 2), 3683, "Katar", mapOf(138 to 10), apoyosDelJuego = mapOf(138 to ("buff" to true)))
        assertTrue(ConfigDeRol.apoyos(asesino.copy(sinEncantar = Encantos.queNoConvienen("gl_prison", datos)), Rol.CUERPO, true, true).isEmpty())
        assertEquals(1, ConfigDeRol.apoyos(asesino.copy(sinEncantar = Encantos.queNoConvienen("gef_fild04", datos)), Rol.CUERPO, true, true).size)
    }

    @Test fun tocaiaNoSeEligeSolaYElMomentoQuePoneElServidorNoEsDiferencia() {
        assertFalse(ReglasHabilidades.ataqueSimulable(137))
        assertTrue(ReglasHabilidades.ataqueSimulable(136)) // Hojas Destructoras sí
        // Se pidió Envenenar Arma en «mantener» y el servidor lo guardó como «entre-alvos»: no hay nada que reenviar.
        fun cfg(gatillo: String) = JSONObject().put("suporte", JSONObject().put("lista", JSONArray().put(JSONObject().put("skillId", 138).put("destino", "grupo").put("gatilho", gatillo))))
        assertFalse(ConfigDeRol.distinta(cfg("entre-alvos"), cfg("manter")))
        assertTrue(ConfigDeRol.distinta(cfg("hp"), cfg("manter")))
    }

    @Test fun diceQuePartesNoQuedaronComoSePidio() {
        val pedida = JSONObject().put("cacar", true).put("modoDeAtaque", "apenas-basico")
        val guardada = JSONObject().put("cacar", false).put("modoDeAtaque", "apenas-basico")
        val d = ConfigDeRol.diferencias(guardada, pedida)
        assertEquals(1, d.size); assertTrue("cazar" in d[0] && "false" in d[0] && "true" in d[0], d[0])
        assertTrue(ConfigDeRol.distinta(guardada, pedida)); assertFalse(ConfigDeRol.distinta(pedida, pedida))
    }
}
