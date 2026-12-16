package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.238, el parche 1.1.13 (12-dic) para Bardo, Menestrel, Odalisca y Cigana: «Canção solo: quem toca ou dança também recebe 10% do efeito
 * da própria canção ou dança. Com Espírito dos Artistas, recebe o efeito completo» y «Lições de Música e Lições de Dança: +4 de ATQ por
 * nível para quem usa instrumento ou chicote». Con ellas, las otras dos maestrías de la tabla del motor del juego que la app no contaba:
 * Maestría en Hacha (+3 por nivel) y Estudio de Libros (+5 por nivel, la regla de este servidor).
 */
class BardosV238Test {
    private val d = DatosDelJuego.delRecurso()

    private fun luchador(clase: String, arma: Int, atr: Atributos = Atributos(50, 50, 30, 10, 40, 10)): Luchador =
        Luchador.armar(80, atr, 5000, emptyMap(), listOf(EnMochila(1, arma, 5, 1, 0x02, 0)), d, clase, sumarEquipo = true)

    private fun persona(nombre: String, yo: Luchador, da: Map<Int, Int> = emptyMap(), niveles: Map<Int, Int> = emptyMap()) =
        Buffs.Persona(nombre, yo, da.mapValues { Buffs.Dado(it.value, true) }, emptyMap(), false, 300, niveles + da)

    private val instrumento = d.objetos.first { it.equipo?.armaTipo == "Musical" }.id
    private val latigo = d.objetos.first { it.equipo?.armaTipo == "Whip" }.id
    private val arco = d.objetos.first { it.equipo?.armaTipo == "Bow" }.id

    @Test fun `las lecciones suman 4 de ATK por nivel con instrumento o latigo`() {
        assertEquals(40, Maestrias.atkDeArma("Musical", mapOf(Maestrias.LECCIONES_MUSICA to 10)))
        assertEquals(40, Maestrias.atkDeArma("Whip", mapOf(Maestrias.LECCIONES_DANZA to 10)))
        assertEquals(0, Maestrias.atkDeArma("Bow", mapOf(Maestrias.LECCIONES_MUSICA to 10)))
        assertEquals(0, Maestrias.atkDeArma("Whip", mapOf(Maestrias.LECCIONES_MUSICA to 10)))
        val bardo = luchador("Bard", instrumento)
        val conLecciones = Maestrias.aplicar(bardo, mapOf(Maestrias.LECCIONES_MUSICA to 10), emptySet())
        assertEquals(bardo.atkMaestria + 40, conLecciones.atkMaestria)
        assertTrue(conLecciones.notasHabilidades.any { it == "Lecciones de Música +40 ATQ" }, conLecciones.notasHabilidades.toString())
        // Con arco, nada (y al probar otra arma se vuelve a contar: es de las que dependen del arma).
        val conArco = Maestrias.aplicar(luchador("Bard", arco), mapOf(Maestrias.LECCIONES_MUSICA to 10), emptySet())
        assertEquals(luchador("Bard", arco).atkMaestria, conArco.atkMaestria)
        assertEquals(10, conArco.nivelesPasivos[Maestrias.LECCIONES_MUSICA])
    }

    @Test fun `la Maestria en Hacha y el Estudio de Libros del motor`() {
        assertEquals(30, Maestrias.atkDeArma("2hAxe", mapOf(Maestrias.MAESTRIA_HACHA to 10)))
        assertEquals(0, Maestrias.atkDeArma("Mace", mapOf(Maestrias.MAESTRIA_HACHA to 10)))
        assertEquals(50, Maestrias.atkDeArma("Book", mapOf(Maestrias.ESTUDIO_LIBROS to 10)))
        assertEquals(0, Maestrias.atkDeArma("Staff", mapOf(Maestrias.ESTUDIO_LIBROS to 10)))
    }

    @Test fun `a quien toca le llega el 10 por ciento de lo suyo y entero con el espiritu`() {
        // Odalisca con DEX 40, SUERTE 10, INT 10 y Lições de Dança 10: Sibilo +35, Beijo +26, Dança Cigana SP +31 % y costo −56 %.
        val odalisca = persona("Odalisca", luchador("Dancer", latigo), da = mapOf(Actuaciones.SIBILO to 10, Actuaciones.BEIJO to 10, Actuaciones.DANCA_CIGANA to 10),
            niveles = mapOf(Actuaciones.LECCIONES_DANZA to 10))
        val mago = persona("Mago", luchador("Wizard", 1601, Atributos(1, 1, 30, 90, 60, 1)))
        val r = Buffs.deGrupo(listOf(odalisca, mago))
        assertEquals(mago.yo.hit + 35, r.getValue("Mago").hit)
        // Ella: cada número ×0,1, sin decimales (motor del juego): +3, +2, SP +3 % y costo −5 %.
        val ella = r.getValue("Odalisca")
        assertEquals(odalisca.yo.hit + 3, ella.hit)
        assertEquals(odalisca.yo.criticoPct + 2, ella.criticoPct, 1e-9)
        assertEquals(3, ella.spMaxPct)
        assertEquals(-5, ella.spUsoPct)
        assertTrue(ella.notasHabilidades.any { it.startsWith("Ballet en Foco: precisión +3") && "la suya, al 10 %" in it }, ella.notasHabilidades.toString())
        // Con el Espíritu de los Artistas de un Espiritualista del grupo, entero.
        val sl = persona("Espiritualista", luchador("Soul_Linker", 1601), niveles = mapOf(Actuaciones.ESP_ARTISTAS to 5))
        val conEspiritu = Buffs.deGrupo(listOf(odalisca, mago, sl)).getValue("Odalisca")
        assertEquals(odalisca.yo.hit + 35, conEspiritu.hit)
        assertEquals(31, conEspiritu.spMaxPct)
        // Sola, el bot no toca (solo con alguien del grupo cerca): ni lo suyo.
        assertEquals(odalisca.yo.hit, Buffs.deGrupo(listOf(odalisca)).getValue("Odalisca").hit)
    }

    @Test fun `el Bardo con su Bragi y su Idun`() {
        // Bragi 10 con DEX 40, INT 10 y lecciones 10: −44 % y −72 % al grupo; a él, −4 % y −7 %. Idun 10 con VIT 30: HP +33 % (a él +3 %) y
        // cura 145 cada 6 s (a él 14).
        val bardo = persona("Bardo", luchador("Bard", instrumento), da = mapOf(Actuaciones.BRAGI to 10, Actuaciones.IDUN to 10), niveles = mapOf(Actuaciones.LECCIONES_MUSICA to 10))
        val mago = persona("Mago", luchador("Wizard", 1601, Atributos(1, 1, 30, 90, 60, 1)))
        val el = Buffs.deGrupo(listOf(bardo, mago)).getValue("Bardo")
        assertEquals(-4, el.lanzamientoPct)
        assertEquals(-7, el.esperaPct)
        assertEquals(bardo.yo.hpMax * 103 / 100, el.hpMax)
        assertEquals(bardo.yo.curaExtraSeg + 14 / 6.0, el.curaExtraSeg, 1e-6)
    }

    @Test fun `el aviso del bot dice lo que le llega a quien toca`() {
        val sk = SkillDelBot(Actuaciones.SIBILO, "DC_HUMMING", "Sibilo", 10, false, cancion = true)
        val config = org.json.JSONObject().put("postura", org.json.JSONObject().put("tipo", "ranged-buff-ataque"))
        assertEquals("solo suena con alguien del grupo cerca (quien toca recibe solo el 10 % del efecto; entero con el Espíritu de los Artistas)",
            AvisosDelBot.noSale(sk, config, listOf(sk), "Whip", 0))
    }
}
