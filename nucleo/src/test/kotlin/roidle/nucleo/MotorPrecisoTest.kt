package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Lo que la v1.186 corrigió del motor con la wiki oficial del juego (contenido 246). */
class MotorPrecisoTest {
    private val datos = DatosDelJuego.delRecurso()
    private val t = datos.combate!!
    private val espada = EnMochila(1, 1101, 4, 1, 0x02, 0)
    private val camisa = EnMochila(2, 2301, 4, 1, 0x10, 0)

    private fun espadachin(str: Int = 50, nivel: Int = 40, hp: Int = 1500, clase: String = "Swordman") =
        Luchador.armar(nivel, Atributos(str, 20, 20, 1, 30, 1), hp, emptyMap(), listOf(espada, camisa), datos, clase)

    @Test
    fun `las etapas de EXP del juego`() {
        assertEquals(300, t.etapaExp(1)); assertEquals(300, t.etapaExp(10))
        assertEquals(100, t.etapaExp(11)); assertEquals(100, t.etapaExp(30))
        assertEquals(80, t.etapaExp(31)); assertEquals(80, t.etapaExp(49))
        assertEquals(40, t.etapaExp(50)); assertEquals(40, t.etapaExp(99))
        // El mismo personaje (los mismos números) en el 45 y en el 55: la etapa baja de 80 % a 40 %, la EXP por hora a la mitad.
        MotorDeCaza.olvidarCalculos()
        val yo = espadachin()
        val r45 = assertNotNull(MotorDeCaza.rendimiento("ice_dun01", yo.copy(nivel = 45), datos, null, corregir = false))
        val r55 = assertNotNull(MotorDeCaza.rendimiento("ice_dun01", yo.copy(nivel = 55), datos, null, corregir = false))
        assertEquals(r45.abatesHora, r55.abatesHora, 1e-9)
        assertEquals(0.5, r55.expHora / r45.expHora, 0.001)
        assertEquals(0.5, r55.expClaseHora / r45.expClaseHora, 0.001)
        // v1.296: con los redondeos del juego (⌊EXP × etapa⌋, al menos 1), donde los monstruos dan 2 a 6 de EXP (el Campo de Prontera) no
        // es justo la mitad: 180 / 280 de base y 140 / 190 de clase, por cada 140 monstruos.
        val p45 = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", yo.copy(nivel = 45), datos, null, corregir = false))
        val p55 = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", yo.copy(nivel = 55), datos, null, corregir = false))
        assertEquals(180.0 / 280, p55.expHora / p45.expHora, 1e-9)
        assertEquals(140.0 / 190, p55.expClaseHora / p45.expClaseHora, 1e-9)
    }

    @Test
    fun `el golpe básico y la velocidad de cada clase`() {
        val yo = espadachin()
        val m = datos.monstruos.getValue(1023)
        fun golpe(clase: String) = MotorDeCaza.pelea(yo.copy(clase = clase), m, t, 1.0, 100) { 0 }.danoPorGolpe
        // v1.217 (contenido 271): el motor del juego no tiene ajuste del golpe básico por clase (lo del Templario ×3,3, el Sacerdote
        // ×10, el Lorde ×1,6 o el Noviço ×4,2 era de la wiki del 28-nov y de una guía del 18-nov; su calculadora no lo aplica).
        for (c in listOf("Acolyte", "Merchant", "Crusader", "Priest", "Lord_Knight", "Knight", "Monk", "Assassin", "Blacksmith", "High_Priest"))
            assertEquals(1.0, golpe(c) / golpe("Swordman"), 1e-9, c)
        // La velocidad: el 10 % de casi todas, 15 % Taekwon y Gladiador Estelar, nada Ninja y Espiritualista (motor del juego, `vy`).
        for (c in listOf("Paladin", "Monk", "Knight", "Priest", "Gunslinger", "Assassin_Cross")) assertEquals(100, AjustesDelJuego.bonoVelocidad(c), c)
        assertEquals(150, AjustesDelJuego.bonoVelocidad("Taekwon")); assertEquals(150, AjustesDelJuego.bonoVelocidad("Star_Gladiator"))
        assertEquals(0, AjustesDelJuego.bonoVelocidad("Ninja")); assertEquals(0, AjustesDelJuego.bonoVelocidad("Soul_Linker"))
        // El crítico del golpe básico: 115 % solo el Algoz; la rama del Ladrón ya no pega ×1,5.
        assertEquals(1.15, AjustesDelJuego.criticoBasicoMult("Assassin_Cross"), 1e-9)
        for (c in listOf("Assassin", "Thief", "Rogue", "Stalker", "Knight")) assertEquals(1.0, AjustesDelJuego.criticoBasicoMult(c), 1e-9, c)
        // Las habilidades no llevan el ajuste del golpe básico.
        val bash = datos.habilidad(5, 10, "")!!
        val p = MotorDeCaza.pelea(yo, m, t, 1.0, 100) { 0 }
        assertEquals(EstrategiaDeHabilidades.danoPorUso(yo, p, bash, t), EstrategiaDeHabilidades.danoPorUso(yo.copy(clase = "Crusader"), p, bash, t), 1e-9)
    }

    @Test
    fun `la Fuerza Violenta suma a la porcentaje de la habilidad`() {
        val yo = espadachin()
        val m = datos.monstruos.getValue(1023)
        val con = yo.copy(multDano = 1.25)
        // Golpe normal: lo mismo que multiplicar (100 % + 25 %).
        assertEquals(MotorDeCaza.golpe(yo, m, t, 1.25), MotorDeCaza.golpe(con, m, t), 1e-9)
        // Una habilidad de 1.000 %: 1.025 %, no 1.250 %.
        assertEquals(MotorDeCaza.golpe(yo, m, t, 10.25), MotorDeCaza.golpe(con, m, t, 10.0), 1e-9)
    }

    @Test
    fun `con katar la otra mano suma 1 por ciento más 2 por nivel de Ataque Doble`() {
        val katar = datos.objetos.first { it.equipo?.armaTipo == "Katar" }.id
        val base = Luchador.armar(60, Atributos(70, 60, 20, 1, 40, 10), 3000, emptyMap(), listOf(EnMochila(1, katar, 4, 1, 0x22, 0)), datos, "Assassin")
        val sin = Maestrias.aplicar(base, emptyMap(), emptySet())
        val con = Maestrias.aplicar(base, mapOf(Maestrias.ATAQUE_DOBLE to 10), emptySet())
        assertEquals(0.21, con.katarExtra, 1e-9)
        assertEquals(0.0, con.dobleGolpe, 1e-9) // con katar no es golpe doble: es la otra mano
        val m = datos.monstruos.getValue(1002)
        fun golpe(l: Luchador) = MotorDeCaza.pelea(l, m, t, 1.0, 100) { 0 }.danoPorGolpe
        assertEquals(1.21 / 1.01, golpe(con) / golpe(sin), 1e-9)
        // Ataque Doble ya no sale como «no sirve» con katar.
        assertTrue(Maestrias.inutilesConArma(mapOf(Maestrias.ATAQUE_DOBLE to 10), "Katar") { "Ataque Doble" }.isEmpty())
    }

    @Test
    fun `la magia aplica su porcentaje antes de la defensa mágica`() {
        val b = Luchador.armar(85, Atributos(2, 35, 40, 105, 74, 3), 3698, mapOf("MATK mín" to 200L, "MATK máx" to 236L, "ASPD" to 500L), emptyList(), datos, "Priest")
        val m = datos.monstruos.getValue(1023)
        val p = MotorDeCaza.pelea(b, m, t, 1.0, 100) { 0 }
        val luz = datos.habilidad(156, 1, "")!!
        val matk = (200 + 236) / 2.0
        val elem = t.elemento(6, m.elemento, m.elementoNivel) / 100.0
        // v1.206 (contenido 265): la Luz Divina ya no pega ×3 con el Sacerdote (el motor no le da balance).
        assertEquals(1.0, luz.ajuste("Priest"), 1e-9)
        val esperado = kotlin.math.max(1.0, matk * 2.0 * (100 - m.mdef) / 100.0 - (m.int + m.vit / 2)) * elem
        assertEquals(esperado, EstrategiaDeHabilidades.danoPorUso(b, p, luz, t), 1e-6)
        // Las lanzas (100 % por golpe) dan lo mismo que antes: cada golpe aparte.
        val lanza = datos.habilidad(19, 10, "")!!
        val porGolpe = kotlin.math.max(1.0, matk * (100 - m.mdef) / 100.0 - (m.int + m.vit / 2)) * t.elemento(3, m.elemento, m.elementoNivel) / 100.0
        assertEquals(10 * porGolpe * lanza.ajuste("Priest"), EstrategiaDeHabilidades.danoPorUso(b, p, lanza, t), 1e-6)
    }

    @Test
    fun `la Recuperación de SP alcanza para usar más la habilidad`() {
        assertEquals(10 * (6 + 700 * 0.004) / 10.0, EstrategiaDeHabilidades.regenSpHabilidad(10, 700), 1e-9)
        assertEquals(0.0, EstrategiaDeHabilidades.regenSpHabilidad(0, 700), 1e-9)
        val mago = Luchador.armar(40, Atributos(1, 1, 10, 60, 40, 1), 900, mapOf("MATK mín" to 110L, "MATK máx" to 150L, "ASPD" to 700L), emptyList(), datos, "Mage")
        val lanza = listOfNotNull(datos.habilidad(19, 10, ""))
        val m = datos.monstruos.getValue(1023)
        val peleas = listOf(MotorDeCaza.pelea(mago, m, t, 1.0, 100) { 0 } to 1.0)
        val sin = EstrategiaDeHabilidades.elegir(mago, peleas, lanza, t, 300, 3.0)
        val con = EstrategiaDeHabilidades.elegir(mago.copy(nivelRecuperarSp = 10), peleas, lanza, t, 300, 3.0)
        assertTrue(con.alcanzaSp > sin.alcanzaSp, "con ${con.alcanzaSp} sin ${sin.alcanzaSp}")
    }

    @Test
    fun `en grupo cada atacante de más suma 25 por ciento de EXP`() {
        MotorDeCaza.olvidarCalculos()
        val antes = MotorDeCaza.correccion
        try {
            MotorDeCaza.correccion = null
            val yo = espadachin(nivel = 20)
            val solo = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", yo, datos, null))
            val dos = assertNotNull(CazaEnGrupo.rendimiento("prt_fild08", listOf(CazaEnGrupo.Miembro("A", yo, tanque = true), CazaEnGrupo.Miembro("B", yo)), datos, null, false))
            // Reparto por daño entre dos iguales: cada uno la mitad, y el monstruo da ×1,25.
            val porAbateSolo = solo.expHora / solo.abatesHora
            val porAbateGrupo = dos.expHora.values.sum() / dos.abatesHora
            assertEquals(1.25, porAbateGrupo / porAbateSolo, 0.01)
        } finally { MotorDeCaza.correccion = antes; MotorDeCaza.olvidarCalculos() }
    }

    @Test
    fun `un Elite cuenta en el promedio y en la peor pelea`() {
        assertEquals(1.02, MotorDeCaza.ELITE_PROMEDIO, 1e-9)
        MotorDeCaza.olvidarCalculos()
        val yo = espadachin(nivel = 20, hp = 800)
        val r = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", yo, datos, null, corregir = false))
        // Cada pelea queda como la de un monstruo normal (la usan el plan de habilidades, la munición, el grupo y la simulación)…
        val m = datos.monstruos.getValue(r.peleas.first().monstruo.id)
        val p = MotorDeCaza.pelea(yo, m, t, t.etapaExp(20) / 100.0, 100) { 0 }
        val enR = r.peleas.first { it.monstruo.id == m.id }
        assertEquals(p.segundos, enR.segundos, 1e-9)
        assertEquals(p.exp, enR.exp, 1e-9)
        // …y los Elite van en los totales: un 2 % más de EXP por abate.
        val cuantos = datos.mapas.getValue("prt_fild08").spawn.toMap()
        val total = r.peleas.sumOf { (cuantos[it.monstruo.id] ?: 1).toDouble() }
        val expPorAbate = r.peleas.sumOf { it.exp * (cuantos[it.monstruo.id] ?: 1) } / total
        assertEquals(expPorAbate * 1.02, r.expHora / r.abatesHora, 1e-6)
    }

    @Test
    fun `el Elite no sale como agresivo y la regla del peso vale con lo que manda la app`() {
        MotorDeCaza.olvidarCalculos()
        val yo = espadachin(nivel = 20, hp = 800)
        val r = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", yo, datos, null, corregir = false))
        assertTrue(r.notas.none { "Agresivos" in it && "Elite" in it }, r.notas.toString())
        // La app manda al menos 1 de espacio libre: con eso (todo lo que lleva es lo que no vende, en el 70 %) ya no regenera.
        assertEquals(0.0, Viajes(1.0, 150.0, 10000.0).conRegen, 1e-9)
    }
}

class SobreRefinoTest {
    private val datos = DatosDelJuego.delRecurso()

    @Test
    fun `el sobre-refino suma a la base de cada golpe`() {
        val arma4 = datos.objetos.first { it.equipo?.grupo == "Weapon" && it.equipo?.nivel == 4 && it.equipo?.armaTipo == "2hSword" }.id
        fun con(refino: Int) = Luchador.armar(70, Atributos(80, 40, 30, 1, 40, 5), 5000, emptyMap(), listOf(EnMochila(1, arma4, 4, 1, 0x22, refino)), datos, "Knight")
        assertEquals(7, con(7).refinoDelArma)
        assertEquals(0.0, con(4).sobreRefinoProm, 1e-9)            // hasta el seguro (+4 en nivel 4): nada
        assertEquals(20.0, con(7).sobreRefinoProm, 1e-9)           // +7: entre 1 y 39
        assertEquals(39.5, con(10).sobreRefinoProm, 1e-9)          // +10: entre 1 y 78
        val m = datos.monstruos.getValue(1023)
        val t = datos.combate!!
        // El mismo con el ATK de refino de un +4 (sin sobre-refino): la diferencia es el sorteo × la % (antes de la DEF) más el ATK de
        // refino de más (después de la DEF).
        val l7 = con(7)
        val l4 = l7.copy(atkRefino = 4 * 7)
        assertEquals(0.0, l4.sobreRefinoProm, 1e-9)
        val elem = t.elemento(0, m.elemento, m.elementoNivel) / 100.0
        val esperado = (20.0 * 5.0 * (100 - m.def) / 100.0 + (l7.atkRefino - l4.atkRefino)) * elem
        assertEquals(esperado, MotorDeCaza.golpe(l7, m, t, 5.0) - MotorDeCaza.golpe(l4, m, t, 5.0), 1e-6)
    }
}
