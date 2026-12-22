package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** v1.188: canciones, danzas, dúos y espíritus del Espiritualista en el grupo, con los números de la wiki de este servidor. */
class ActuacionesTest {
    private val d = DatosDelJuego.delRecurso()

    private fun luchador(clase: String, arma: Int, atr: Atributos = Atributos(50, 50, 30, 10, 40, 10), nivel: Int = 80): Luchador =
        Luchador.armar(nivel, atr, 5000, emptyMap(), listOf(EnMochila(1, arma, 5, 1, 0x02, 0)), d, clase, sumarEquipo = true)

    private fun persona(nombre: String, yo: Luchador, da: Map<Int, Int> = emptyMap(), niveles: Map<Int, Int> = emptyMap(), tanque: Boolean = false) =
        Buffs.Persona(nombre, yo, da.mapValues { Buffs.Dado(it.value, true) }, emptyMap(), tanque, 300, niveles + da)

    // Una espada de una mano, un arco y un látigo/instrumento de la wiki.
    private val espada = 1101
    private val arco = d.objetos.first { it.equipo?.armaTipo == "Bow" }.id
    private val instrumento = d.objetos.first { it.equipo?.armaTipo == "Musical" }.id
    private val latigo = d.objetos.first { it.equipo?.armaTipo == "Whip" }.id

    @Test fun `el Crepusculo Sangrento acelera al grupo, a quien toca el 10 por ciento y a los de arco nada`() {
        // Bardo con AGI 50 y Lições de Música 10: +(5 + 10) % + 50/20 + 10/2 = +22 %.
        val bardo = persona("Bardo", luchador("Bard", instrumento), da = mapOf(Actuaciones.CREPUSCULO to 10), niveles = mapOf(Actuaciones.LECCIONES_MUSICA to 10))
        val caballero = persona("Caballero", luchador("Knight", espada))
        val cazador = persona("Cazador", luchador("Hunter", arco))
        val r = Buffs.deGrupo(listOf(bardo, caballero, cazador))
        assertEquals((caballero.yo.amotionMs * 0.78).toInt(), r.getValue("Caballero").amotionMs)
        assertEquals(cazador.yo.amotionMs, r.getValue("Cazador").amotionMs)
        // v1.238 (parche 1.1.13): a quien toca le llega el 10 % de la suya, sin decimales: +2 %.
        assertEquals((bardo.yo.amotionMs * 0.98).toInt(), r.getValue("Bardo").amotionMs)
        // Con Rapidez a Dos Manos (30 %, la mayor), no suma.
        val conRapidez = persona("Caballero", caballero.yo.copy(aceleraCon = setOf("1hSword")))
        assertEquals(conRapidez.yo.amotionMs, Buffs.deGrupo(listOf(bardo, conRapidez)).getValue("Caballero").amotionMs)
    }

    @Test fun `las danzas de la Odalisca y todas las canciones a la vez`() {
        // Sibilo 10 con DEX 40 y Lições de Dança 10: precisión +(1 + 20) + 4 + 10 = +35. Beijo da Sorte 10 con SUERTE 10: crítico +(20) + 1 + 5 = +26.
        val odalisca = persona("Odalisca", luchador("Dancer", latigo), da = mapOf(Actuaciones.SIBILO to 10, Actuaciones.BEIJO to 10, Actuaciones.DANCA_CIGANA to 10),
            niveles = mapOf(Actuaciones.LECCIONES_DANZA to 10))
        val mago = persona("Mago", luchador("Wizard", 1601, Atributos(1, 1, 30, 90, 60, 1)))
        val r = Buffs.deGrupo(listOf(odalisca, mago)).getValue("Mago")
        assertEquals(mago.yo.hit + 35, r.hit)
        assertEquals(mago.yo.criticoPct + 26, r.criticoPct, 1e-9)
        // Dança Cigana 10 con INT 10: SP +(25) + 1 + 5 = +31 %; costo de SP −(50) − 1 − 5 = −56 %.
        assertEquals(31, r.spMaxPct)
        assertEquals(-56, r.spUsoPct)
        val rayo = assertNotNull(d.habilidad(20, 10, "Relámpago"))
        assertEquals(rayo.sp * 0.44, EstrategiaDeHabilidades.spDe(r, rayo), 1e-9)
    }

    @Test fun `el Poema de Bragi y las Macas de Idun`() {
        // Bragi 10 con DEX 40, INT 10 y lecciones 10: lanzamiento −(30 + 4 + 10) = −44 %; espera −(50 + 2 + 20) = −72 %.
        val bardo = persona("Bardo", luchador("Bard", instrumento), da = mapOf(Actuaciones.BRAGI to 10, Actuaciones.IDUN to 10), niveles = mapOf(Actuaciones.LECCIONES_MUSICA to 10))
        val mago = persona("Mago", luchador("Wizard", 1601, Atributos(1, 1, 30, 90, 60, 1)))
        val r = Buffs.deGrupo(listOf(bardo, mago)).getValue("Mago")
        assertEquals(-44, r.lanzamientoPct)
        assertEquals(-72, r.esperaPct)
        // Idun 10 con VIT 30: HP +(25) + 3 + 5 = +33 %; cura (30 + 50 + 15 + 50) cada 6 s.
        assertEquals(mago.yo.hpMax * 133 / 100, r.hpMax)
        assertEquals(mago.yo.curaExtraSeg + 145 / 6.0, r.curaExtraSeg, 1e-6)
        // Con Bragi, el ciclo de una magia es más corto.
        val tormenta = assertNotNull(d.habilidad(89, 10, "Ventisca"))
        assertTrue(EstrategiaDeHabilidades.tiempoUso(r, tormenta) < EstrategiaDeHabilidades.tiempoUso(mago.yo, tormenta))
    }

    @Test fun `el duo necesita el par y quien lo empieza no lo recibe, salvo la EXP del Banquete`() {
        val bardo = persona("Bardo", luchador("Bard", instrumento), niveles = mapOf(Actuaciones.TAMBORES to 5, Actuaciones.NJORD to 5))
        val odalisca = persona("Odalisca", luchador("Dancer", latigo), niveles = mapOf(Actuaciones.TAMBORES to 5, Actuaciones.NJORD to 5))
        val caballero = persona("Caballero", luchador("Knight", espada))
        // Sin la Odalisca no hay dúo.
        assertEquals(null, Actuaciones.duoDelGrupo(listOf(bardo, caballero)))
        val duo = assertNotNull(Actuaciones.duoDelGrupo(listOf(bardo, odalisca, caballero)))
        assertEquals(Actuaciones.NJORD, duo.first)
        val r = Buffs.deGrupo(listOf(bardo, odalisca, caballero))
        // Banquete de Njord 5: EXP +50 % para todos (es de los monstruos).
        assertEquals(50, r.getValue("Caballero").expPct)
        assertEquals(50, r.getValue("Bardo").expPct)
        // Solo Rufar dos Tambores: ATK +150 y DEF +12 a todos menos a quien empieza.
        val b2 = persona("Bardo", bardo.yo, niveles = mapOf(Actuaciones.TAMBORES to 5))
        val o2 = persona("Odalisca", odalisca.yo, niveles = mapOf(Actuaciones.TAMBORES to 5))
        val r2 = Buffs.deGrupo(listOf(b2, o2, caballero))
        assertEquals(caballero.yo.atkArma + 150, r2.getValue("Caballero").atkArma)
        assertEquals(caballero.yo.defEquipo + 12, r2.getValue("Caballero").defEquipo)
        assertEquals(b2.yo.atkArma, r2.getValue("Bardo").atkArma)
        assertEquals(o2.yo.atkArma + 150, r2.getValue("Odalisca").atkArma)
    }

    @Test fun `los espiritus del Espiritualista`() {
        val sl = persona("Espiritualista", luchador("Soul_Linker", 1601), niveles = mapOf(Actuaciones.ESP_CAVALEIRO to 5, Actuaciones.ESP_SACERDOTE to 5,
            Actuaciones.ESP_ESPIRITUALISTA to 5, Actuaciones.KAAHI to 7))
        // Caballero con Rapidez con Dos Manos 10 y espada de una mano: Rapidez con Uma Mão (+30 %).
        val caballero = persona("Caballero", luchador("Knight", espada), niveles = mapOf(60 to 10), tanque = true)
        val sacerdote = persona("Sacerdote", luchador("Priest", 1501, Atributos(1, 1, 30, 80, 40, 1)))
        val r = Buffs.deGrupo(listOf(sl, caballero, sacerdote))
        assertEquals((caballero.yo.amotionMs * 0.7).toInt(), r.getValue("Caballero").amotionMs)
        // Luz Divina ×5 de daño y de SP.
        assertEquals(5.0, r.getValue("Sacerdote").habExtra[156])
        assertEquals(5.0, r.getValue("Sacerdote").habSp[156])
        // Kaahi al tanque: cura lo que paga su SP.
        assertTrue(r.getValue("Caballero").curaExtraSeg > caballero.yo.curaExtraSeg)
        // Sin Rapidez con Dos Manos 10 no hay Rapidez con Uma Mão.
        val sinRapidez = persona("Caballero", caballero.yo, niveles = mapOf(60 to 5))
        assertEquals(caballero.yo.amotionMs, Buffs.deGrupo(listOf(sl, sinRapidez)).getValue("Caballero").amotionMs)
    }

    /** v1.325: desde la 1.2.4 el Espíritu de Asesino le suma 75 % al daño de Impacto Sónico (antes 100 %; motor 287, `bonusDeDano`). */
    @Test fun `el Espiritu de Asesino suma 75 por ciento a Impacto Sonico`() {
        val sl = persona("Espiritualista", luchador("Soul_Linker", 1601), niveles = mapOf(Actuaciones.ESP_MERCENARIO to 5))
        val katar = d.objetos.first { it.equipo?.armaTipo == "Katar" }.id
        val asesino = persona("Asesino", luchador("Assassin", katar), niveles = mapOf(136 to 10))
        val r = Buffs.deGrupo(listOf(sl, asesino)).getValue("Asesino")
        assertEquals(1.75, r.habExtra[136]!!, 1e-9)
        assertEquals(0.5, r.habEspera[136])
        // El Espiritualista no se lo pone a sí mismo ni el Asesino lo tiene solo.
        assertEquals(null, Buffs.deGrupo(listOf(asesino)).getValue("Asesino").habExtra[136])
    }
}
