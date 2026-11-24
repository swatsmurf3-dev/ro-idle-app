package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.*

class ReglasHabilidadesTest {
    private val datos = DatosDelJuego.delRecurso()
    private fun luchador(arma: String = "Staff") = Luchador.armar(70, Atributos(1, 10, 30, 85, 60, 20), 2000, emptyMap(), emptyList(), datos).copy(armaTipo = arma)
    @Test fun exorcismoSoloObjetivosValidos() {
        val m = datos.monstruos.values.first { it.elemento == 9 && !it.jefe }
        assertTrue(ReglasHabilidades.objetivoValido(77, m))
        assertFalse(ReglasHabilidades.objetivoValido(77, m.copy(jefe = true)))
        assertFalse(ReglasHabilidades.objetivoValido(77, m.copy(elemento = 0)))
        assertFalse(ReglasHabilidades.objetivoValido(79, m.copy(elemento = 0, raza = "Plant")))
        assertTrue(ReglasHabilidades.objetivoValido(79, m.copy(elemento = 0, raza = "Demon")))
        val n = ReglasHabilidades.usosEsconjurar(luchador(), m, 10, datos.combate!!)
        assertTrue(n in 1.0..10.0)
        assertTrue(ReglasHabilidades.usosEsconjurar(luchador(), m.copy(jefe = true), 10, datos.combate!!).isInfinite())
        assertEquals(0.375, ReglasHabilidades.probabilidadEsconjurar(10, 70, 85, 20, 1.0), 1e-9)
    }
    @Test fun armasYControl() {
        assertTrue(ReglasHabilidades.compatibleArma(46, "Bow"))
        assertFalse(ReglasHabilidades.compatibleArma(46, "Musical"))
        assertTrue(ReglasHabilidades.compatibleArma(316, "Musical"))
        assertFalse(ReglasHabilidades.compatibleArma(316, "Bow"))
        assertTrue(ReglasHabilidades.compatibleArma(324, "Whip"))
        assertFalse(ReglasHabilidades.ataqueSimulable(328))
        assertFalse(ReglasHabilidades.ataqueSimulable(521))
        val h = HabilidadOfensiva(515, "Ráfaga", 10, 40, 10.0, false, null, 0.0, 0.2, recarga = 3.0)
        assertTrue(EstrategiaDeHabilidades.tiempoUso(luchador("Revolver"), h) >= 3.0)
    }
    @Test fun rolRespetaEspecializacionYApoyoExplicito() {
        val p = PerfilDeCombate("p", 8, 70, Atributos(1, 1, 40, 80, 60, 10), 2000, "Staff", mapOf(28 to 10, 77 to 10), buildId = "sacerdote-tu")
        val d = PerfilDeCombate("d", 24, 70, Atributos(1, 60, 20, 20, 80, 1), 1500, "Revolver", emptyMap())
        assertEquals(Rol.APOYO_ATAQUE, DecisorDeRoles.asignar(listOf(p, d)).getValue("p").rol)
        assertEquals(Rol.APOYO, DecisorDeRoles.asignar(listOf(p.copy(soloApoyo = true), d)).getValue("p").rol)
        val b = p.copy(claseId = 19, armaTipo = "Musical", habilidades = mapOf(321 to 10), buildId = "bardo-bragi")
        assertEquals(Rol.APOYO, DecisorDeRoles.asignar(listOf(b, d)).getValue("p").rol)
        assertEquals(Rol.APOYO_ATAQUE, DecisorDeRoles.asignar(listOf(b)).getValue("p").rol)
    }
    @Test fun cancionesSoloSiAnunciadasYQuitaConfiguracionObsoleta() {
        val p = PerfilDeCombate("b", 19, 70, null, 2000, "Musical", mapOf(321 to 10, 309 to 5), mapOf(321 to ("buff" to true), 309 to ("buff" to true)))
        assertEquals(listOf(321), ConfigDeRol.apoyos(p, Rol.APOYO, true, false).map { it.getInt("skillId") })
        assertTrue(ConfigDeRol.apoyos(p.copy(armaTipo = "Bow"), Rol.APOYO, true, false).isEmpty())
        assertTrue(ConfigDeRol.apoyos(p, Rol.APOYO_ATAQUE, false, false).isEmpty())
        val base = JSONObject("""{"suporte":{"lista":[{"skillId":321,"destino":"grupo"},{"skillId":999,"destino":"eu"}]},"skills":{"geral":[{"skillId":316}]}}""")
        val c = ConfigDeRol.aplicar(base, p.copy(armaTipo = "Bow"), Rol.APOYO_ATAQUE, true, false, HabilidadesPorMonstruo.Plan(mapOf(1002 to null), 0.0, ""), false)
        assertEquals(1, c.getJSONObject("suporte").getJSONArray("lista").length())
        assertEquals(999, c.getJSONObject("suporte").getJSONArray("lista").getJSONObject(0).getInt("skillId"))
        assertEquals(0, c.getJSONObject("skills").getJSONArray("geral").length())
        val sacerdote = p.copy(claseId = 8, armaTipo = "Staff", habilidades = mapOf(73 to 10), apoyosDelJuego = emptyMap())
        assertEquals("grupo", ConfigDeRol.apoyos(sacerdote, Rol.APOYO, true, false).single().getString("destino"))
    }
}
