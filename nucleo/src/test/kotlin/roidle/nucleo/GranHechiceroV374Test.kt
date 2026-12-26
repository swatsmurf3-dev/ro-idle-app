package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.374: la parte trascendida de las dos builds de Hechicero (Gran Hechicero) y lo que la app hace con la
 * Amplificación Mística (la mantiene puesta y la cuenta) y con el Drenaje de Almas (el SP que devuelve).
 */
class GranHechiceroV374Test {
    private val datos = DatosDelJuego.delRecurso()
    private val ids = listOf("bruxo-aoe", "bruxo-jupitel")
    private fun build(id: String) = datos.builds.first { it.id == id }
    private fun mago(min: Int = 400, max: Int = 600) = Luchador(nivel = 85, atributos = Atributos(1, 1, 57, 97, 48, 1), hpMax = 5000, atkStatus = 10, atkArma = 10, atkRefino = 0,
        armaTipo = "Staff", armaNivel = 3, defEquipo = 20, defVit = 57, hit = 130, flee = 90, criticoPct = 1.0, amotionMs = 800, aDistancia = false, fuente = "servidor",
        matkMin = min, matkMax = max)

    @Test fun `las dos siguen al renacer como Gran Hechicero, con lo suyo`() {
        for (id in ids) {
            val b = build(id); val t = b.trascendida!!
            assertTrue(t.nombre.startsWith("Gran Hechicero"), t.nombre)
            assertEquals(t, b.paraClase(4010)); assertEquals(t, b.paraClase(4003)); assertEquals(b, b.paraClase(9))
            val hab = t.habilidades.associate { it.id to it.nivel }
            assertEquals(10, hab[Buffs.AMPLIFICACION_MISTICA], id); assertEquals(10, hab[89], id); assertEquals(10, hab[84], id); assertEquals(10, hab[9], id)
            assertFalse(157 in hab, "la Protección Arcana es de misión: no gasta puntos")
            // Más INT que el Hechicero en cada fase y nada por debajo.
            for ((x, y) in b.fases.zip(t.fases)) {
                assertTrue(y.objetivo.int >= x.objetivo.int, "$id ${x.desde}")
                x.objetivo.lista().zip(y.objetivo.lista()).forEach { (p, q) -> assertTrue(q >= p, "$id ${x.desde}: ${y.objetivo}") }
            }
        }
        assertEquals(10, build("bruxo-aoe").trascendida!!.habilidades.first { it.id == 85 }.nivel, "Ira de Thor en la de área")
        assertEquals(10, build("bruxo-jupitel").trascendida!!.habilidades.first { it.id == Maestrias.DRENAJE_DE_ALMAS }.nivel, "Drenaje de Almas en la de uno a uno")
    }

    @Test fun `los 52 puntos de mas van a INT y despues a DES`() {
        val area = build("bruxo-aoe"); val uno = build("bruxo-jupitel")
        fun de(o: Atributos) = listOf(o.vit, o.int, o.dex)
        assertEquals(listOf(25, 85, 53), de(area.trascendida!!.fase(70)!!.objetivo)); assertEquals(listOf(30, 99, 67), de(area.trascendida!!.fase(85)!!.objetivo))
        assertEquals(listOf(18, 87, 54), de(uno.trascendida!!.fase(70)!!.objetivo)); assertEquals(listOf(22, 99, 71), de(uno.trascendida!!.fase(85)!!.objetivo))
        // Los de antes de renacer, como estaban: con más VIT solo ganan yendo solos o con el Sacerdote de apoyo nada más.
        assertEquals(listOf(29, 96, 65), de(area.fase(85)!!.objetivo)); assertEquals(listOf(21, 98, 66), de(uno.fase(85)!!.objetivo))
    }

    @Test fun `la Amplificacion Mistica la mantiene el bot como apoyo propio`() {
        val gran = PerfilDeCombate("Gran", 4010, 85, Atributos(1, 1, 57, 97, 48, 1), 5000, "Staff", mapOf(366 to 10, 89 to 10, 364 to 2))
        val ids = ConfigDeRol.apoyos(gran, Rol.DISTANCIA, false, false).map { it.getInt("skillId") }
        assertTrue(366 in ids, ids.toString()); assertFalse(364 in ids, "el Drenaje es pasivo")
        assertTrue(CatalogoDeApoyo.porQueNoVa(366) == null)
    }

    @Test fun `la Amplificacion suma 20 por ciento de MATQ una sola vez`() {
        val sin = Buffs.propios(mago(), mapOf(366 to Buffs.Dado(10, false)), emptyMap())
        assertEquals(480, sin.matkMin); assertEquals(720, sin.matkMax)
        // Ya puesta (el número del servidor la trae): no se cuenta de nuevo.
        val puesta = Buffs.propios(mago(480, 720), mapOf(366 to Buffs.Dado(10, false)), mapOf(113 to 10))
        assertEquals(480, puesta.matkMin); assertEquals(720, puesta.matkMax)
        // Puesta pero nadie la mantiene: se quita.
        val seVa = Buffs.propios(mago(480, 720), emptyMap(), mapOf(113 to 10))
        assertEquals(400, seVa.matkMin); assertEquals(600, seVa.matkMax)
    }

    @Test fun `el Drenaje de Almas devuelve SP al matar de uno en uno y no con las de suelo`() {
        val yo = Maestrias.aplicar(mago(), mapOf(364 to 10, 19 to 10), emptySet())
        assertEquals(10, yo.nivelDrenaje)
        val m = datos.monstruos.values.first { it.nivel == 80 }
        val lanzas = datos.habilidad(19, 10, "")!!; val ventisca = datos.habilidad(89, 10, "")!!
        assertEquals(80 * 2.45, EstrategiaDeHabilidades.spDeDrenaje(yo, lanzas, m), 0.01)
        assertEquals(0.0, EstrategiaDeHabilidades.spDeDrenaje(yo, ventisca, m), 0.0)
        assertEquals(0.0, EstrategiaDeHabilidades.spDeDrenaje(mago(), lanzas, m), 0.0)
    }
}
