package roidle.nucleo

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.331 (juego 1.2.5): lo que el parche cambió en el código del motor y sus datos no traen: las esperas, el SP del Lord Caballero y el
 * Ataque Doble del Asesino Cruzado. Los números, los de la nota de parche.
 */
class ClasesDeLa125V331Test {
    private val d = DatosDelJuego.delRecurso()

    private fun yo(clase: String, arma: Int) =
        Luchador.armar(90, Atributos(80, 60, 40, 1, 40, 1), 9000, emptyMap(), listOf(EnMochila(1, arma, 5, 1, 0x02, 0)), d, clase, sumarEquipo = true)

    private fun de(tipo: String) = d.objetos.first { it.equipo?.armaTipo == tipo }.id
    private fun hab(id: Int, nv: Int) = d.habilidad(id, nv, "")!!

    @Test fun `el Asesino Cruzado con daga tiene 60 por ciento de golpe doble y 35 de ataque`() {
        val diez = mapOf(48 to 10)
        assertEquals(0.6, Maestrias.dobleDeArma("Dagger", diez, "Assassin_Cross"), 1e-9)
        assertEquals(35, Maestrias.atkDeArma("Dagger", diez, "Assassin_Cross"))
        // La nota solo cambia al Asesino Cruzado, y solo con daga.
        assertEquals(0.5, Maestrias.dobleDeArma("Dagger", diez, "Assassin"), 1e-9)
        assertEquals(25, Maestrias.atkDeArma("Dagger", diez, "Assassin"))
        assertEquals(0.7, Maestrias.dobleDeArma("Dagger", diez, "Stalker"), 1e-9)
        assertEquals(0, Maestrias.atkDeArma("Katar", diez, "Assassin_Cross"))
        // Y en la cuenta de la pelea: 10 de ATQ más que el Asesino con lo mismo.
        fun maestria(clase: String) = yo(clase, de("Dagger")).let { Maestrias.aplicar(it, diez, emptySet()).atkMaestria - it.atkMaestria }
        assertEquals(35, maestria("Assassin_Cross")); assertEquals(25, maestria("Assassin"))
        // El acierto del golpe doble no cambió: 1 por nivel.
        assertEquals(10, Maestrias.aciertoDelDoble(diez, "Assassin_Cross"))
    }

    @Test fun `el Lord Caballero gasta 30 por ciento menos de SP`() {
        val lord = yo("Lord_Knight", de("2hSword")); val caballero = yo("Knight", de("2hSword"))
        // Golpe Expansivo 10: era 22, quedó en 15.
        assertEquals(15.0, EstrategiaDeHabilidades.spDe(lord, hab(62, 10)), 1e-9)
        assertEquals(22.0, EstrategiaDeHabilidades.spDe(caballero, hab(62, 10)), 1e-9)
        val espiral = hab(397, 5)
        assertEquals(Math.round(espiral.sp * 0.7).toDouble(), EstrategiaDeHabilidades.spDe(lord, espiral), 1e-9)
    }

    @Test fun `las esperas nuevas`() {
        fun espera(id: Int, clase: String) = AjustesDelJuego.espera(id, clase, hab(id, 1).espera)
        assertEquals(0.2, espera(62, "Lord_Knight"), 1e-9)
        assertEquals(0.3, espera(62, "Knight"), 1e-9)
        assertEquals(0.3, espera(515, "Gunslinger"), 1e-9)
        assertEquals(0.0, espera(524, "Ninja"), 1e-9)
        assertEquals(0.0, espera(525, "Ninja"), 1e-9)
        assertEquals(0.3, espera(212, "Rogue"), 1e-9)
        // Otra cualquiera, la de sus datos.
        assertEquals(hab(136, 10).espera, espera(136, "Assassin"), 1e-9)
        // Y se nota en el ritmo: la Kunai sale en cada acción; la Huuma ya no espera 2 s después de lanzarla.
        val ninja = yo("Ninja", de("Dagger"))
        assertEquals(ninja.accionSeg, EstrategiaDeHabilidades.ritmo(ninja, hab(524, 5)).ciclo, 1e-6)
        val huuma = EstrategiaDeHabilidades.ritmo(yo("Ninja", de("Huuma")), hab(525, 5))
        assertTrue("$huuma", huuma.ciclo < huuma.lanzamiento + 1.0)
    }

    @Test fun `la Kunai y la Shuriken del Ninja pegan mas`() {
        val habs = JSONObject(DatosDelJuego::class.java.getResourceAsStream("/roidle/nucleo/juego.json")!!.readBytes().toString(Charsets.UTF_8)).getJSONObject("habilidades")
        fun balance(id: Int) = habs.getJSONArray(id.toString()).getJSONObject(7).getInt("Ninja")
        // Antes, 200 las dos: 60 % más y el doble.
        assertEquals(320, balance(524)); assertEquals(400, balance(523))
    }
}
