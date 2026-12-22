package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.217: la revisión del motor contra el del juego (contenido 271, 12-dic-2026). Cada número esperado de aquí lo dio ese motor para el
 * mismo personaje y el mismo monstruo (su calculadora, `simularBasico` y `simularSkill`), o sale de su código y su wiki.
 */
class MotorV217Test {
    private val datos = DatosDelJuego.delRecurso()
    private val t = datos.combate!!
    private fun mob(id: Int) = datos.monstruos.getValue(id)
    private fun pelea(yo: Luchador, m: MonstruoInfo) = MotorDeCaza.pelea(yo, m, t, 1.0, 100) { 0 }
    private fun cerca(esperado: Double, real: Double, margen: Double = 0.03, que: String = "") =
        assertTrue(kotlin.math.abs(real - esperado) <= esperado * margen, "$que: el juego da $esperado y la app $real")

    /** Un personaje como lo arma el motor del juego: lo que muestra la ventana de estado y sus pasivas aprendidas. */
    private fun pj(clase: String, nivel: Int, a: Atributos, hp: Int, atk: Int, refino: Int, hit: Int, flee: Int, crit: Int, armas: List<Pair<Int, Int>>,
                   pasivas: Map<Int, Int> = emptyMap(), matk: Pair<Int, Int>? = null): Luchador {
        val srv = mapOf("ATK" to atk.toLong(), "ATK arma" to refino.toLong(), "HIT" to hit.toLong(), "FLEE" to flee.toLong(), "Crítico" to crit.toLong()) +
            (matk?.let { mapOf("MATK mín" to it.first.toLong(), "MATK máx" to it.second.toLong()) } ?: emptyMap())
        val equipo = armas.mapIndexed { i, (id, r) -> EnMochila(i + 1, id, 4, 1, 0x02, r) }
        return Maestrias.aplicar(Luchador.armar(nivel, a, hp, srv, equipo, datos, clase), pasivas, emptySet())
    }

    private val brujo = pj("Wizard", 85, Atributos(2, 35, 40, 106, 74, 3), 3460, 16, 0, 188, 149, 2, emptyList(), matk = 331 to 547)

    @Test fun losMonstruosEsquivanAtacanYPeganComoEnElMotor() {
        // La Dríade esquiva el 80 % (fatorDeFlee): (nivel + AGI) × 0,8 sin decimales; ataca cada 2,52 s (su attackMotion manda).
        val driade = mob(1493)
        assertEquals(0.8, driade.factorEsquiva, 1e-9)
        assertEquals(Math.floor((driade.nivel + driade.agi) * 0.8).toInt(), driade.flee)
        assertEquals(driade.nivel + driade.dex, driade.hit)
        assertTrue(driade.intervaloMs >= 2520, "intervalo ${driade.intervaloMs}")
        // El Caballero 60 del motor (HIT 111) le acierta el 92 % (el motor midió 92,3; antes la app daba 66).
        val k = pj("Knight", 60, Atributos(70, 50, 41, 1, 30, 1), 4361, 185, 0, 111, 131, 1, listOf(1408 to 0), mapOf(5 to 10, 56 to 10, 55 to 10))
        assertEquals(91.0, pelea(k, driade).aciertoPct, 1.5)
        cerca(116.26, pelea(k, driade).danoPorGolpe, que = "golpe del caballero a la Dríade")
        // Las variantes por mapa: la Banshee de abbey03 tiene la mitad de HP y pega el 40 % (corteDeDano; el 15 % hasta la 1.2.4, v1.325).
        val banshee = assertNotNull(datos.monstruo(1867, "abbey03"))
        assertEquals(14044, banshee.hp); assertEquals(0.4, banshee.corte, 1e-9)
        assertEquals(28088, datos.monstruo(1867, "abbey01")!!.hp)
        assertEquals(1.0, datos.monstruo(1867, "abbey01")!!.corte, 1e-9)
        val yo = Luchador.armar(90, Atributos(80, 60, 30, 10, 50, 10), 8000, emptyMap(), emptyList(), datos, "Knight")
        val base = datos.monstruo(1867, null)!!
        assertEquals(0.4, MotorDeCaza.golpeSuyo(yo, banshee) / MotorDeCaza.golpeSuyo(yo, base.copy(hp = banshee.hp)), 0.01)
        // El recorte de la escalera alta: Kasa en thor_v03 pega el 2,3 % (la app le contaba todo y salía 44 veces más peligroso).
        val kasa = datos.monstruo(1833, "thor_v03")!!
        assertEquals(0.0227, kasa.corte, 0.0001)
        assertTrue(MotorDeCaza.golpeSuyo(yo, kasa) < MotorDeCaza.golpeSuyo(yo, datos.monstruo(1833, null)!!.copy(corte = 1.0)) * 0.03)
    }

    @Test fun laDefensaLaVidaYLaEsquivaDelJugador() {
        // Defensa por VIT al recibir (`hf`): 3·VIT/10 + VIT/2 fijo y al azar hasta VIT²/150 − 3·VIT/10 − 1. VIT 49: 38 + 0..1.
        assertEquals(38 to 1, MotorDeCaza.defensaVitPartes(49)); assertEquals(38.5, MotorDeCaza.defensaVit(49), 1e-9)
        assertEquals(0.0, MotorDeCaza.defensaVit(0), 1e-9)
        // Regeneración natural cada 6 s: VIT/5 + HP máx/200 (al menos 1). El Bruxo 85 del motor: 4,17 HP/s.
        assertEquals(25 / 6.0, MotorDeCaza.regenNatural(brujo), 1e-9)
        // Esquiva perfecta: (LUK + 10) por mil, antes del acierto.
        assertEquals(0.013, MotorDeCaza.esquivaPerfecta(brujo), 1e-9)
        // HIT y FLEE estimados: nivel × 1,35 sin decimales + DEX o AGI; el crítico, 1 + LUK/3 (en décimas), el doble con katar.
        assertEquals(133, Luchador.nivelPorEsquiva(99)); assertEquals(81, Luchador.nivelPorEsquiva(60))
        assertEquals(11.0, Luchador.criticoEstimado(30), 1e-9); assertEquals(1.0, Luchador.criticoEstimado(0), 1e-9)
        val est = Luchador.armar(85, Atributos(2, 35, 40, 106, 74, 3), 3460, emptyMap(), emptyList(), datos, "Wizard")
        assertEquals(188, est.hit); assertEquals(149, est.flee)
        // Las pociones curan + 2 % por VIT + 10 % por nivel de Recuperar HP + 5 % por nivel de Aprender Poções.
        assertEquals(1.8, Pociones.bono(40), 1e-9)
        // Con la VIT negativa (equipo o carta) la poción solo pierde el bono del atributo, como en el juego desde la 1.1.17.
        assertEquals(1.0, Pociones.bono(-5), 1e-9); assertEquals(1.5, Pociones.bono(-5, 50), 1e-9)
        val alq = Maestrias.aplicar(est.copy(clase = "Alchemist"), mapOf(Maestrias.APRENDER_POCIONES to 10, 4 to 5), emptySet())
        assertEquals(100, alq.curaPocionPct); assertEquals(2.8, alq.multPocion, 1e-9)
    }

    @Test fun flageloAtaqueDobleYCriticoComoElMotor() {
        // El Sacerdote 60 con Flagelo do Mal 10: + 10 × (60/20 + 3) = 60 contra el Zumbi (no muerto); nada contra el Guerrero Orc.
        val sac = pj("Priest", 60, Atributos(30, 20, 40, 70, 40, 2), 2399, 70, 0, 121, 101, 1, listOf(1501 to 0), mapOf(23 to 10, 65 to 10), 170 to 266)
        assertEquals(60, MotorDeCaza.contraRaza(sac, mob(1015))); assertEquals(0, MotorDeCaza.contraRaza(sac, mob(1023)))
        cerca(153.03, pelea(sac, mob(1015)).danoPorGolpe, que = "golpe del sacerdote al Zumbi")
        cerca(45.34, pelea(sac, mob(1023)).danoPorGolpe, que = "golpe del sacerdote al Guerrero Orc")
        // El Pícaro con daga: Ataque Doble al 7 % por nivel (70 %), más 25 de ATK; el motor da 176,2 por ataque al Guerrero Orc.
        val rogue = pj("Rogue", 60, Atributos(60, 61, 30, 1, 40, 30), 2458, 127, 14, 121, 142, 11, listOf(1201 to 7), mapOf(48 to 10))
        assertEquals(0.7, rogue.dobleGolpe, 1e-9)
        cerca(176.2, pelea(rogue, mob(1023)).danoPorGolpe, que = "golpe del pícaro al Guerrero Orc")
        assertEquals(0.5, Maestrias.dobleDeArma("Dagger", mapOf(48 to 10), "Assassin"), 1e-9)
        // El Asesino con katar: 288,45 al Poring y Lâminas Destruidoras 10 cada 1,5 s con un golpe normal en medio.
        val ase = pj("Assassin", 63, Atributos(74, 67, 12, 2, 34, 3), 2877, 254, 0, 119, 152, 4, listOf(1251 to 0), mapOf(134 to 10, 136 to 10, 48 to 10))
        cerca(288.45, pelea(ase, mob(1002)).danoPorGolpe, que = "golpe del asesino al Poring")
        val sonic = datos.habilidad(136, 10, "")!!
        // El motor daba 2.344,5 con 1.200 %; desde la 1.2.4 (v1.325) son 1.080 %: ×0,9.
        cerca(2344.5 * 0.9, EstrategiaDeHabilidades.danoPorUso(ase, pelea(ase, mob(1023)), sonic, t), que = "Lâminas Destruidoras 10")
        val r = EstrategiaDeHabilidades.ritmo(ase, sonic)
        assertEquals(1.5, r.ciclo, 0.01); assertEquals(1, r.basicos)
    }

    @Test fun elRitmoYLaMagiaDelBruxoComoElMotor() {
        val orc = mob(1023)
        val p = pelea(brujo, orc)
        val fb = datos.habilidad(19, 10, "")!!
        cerca(7889.0, EstrategiaDeHabilidades.danoPorUso(brujo, p, fb, t), que = "Lanzas de Fuego 10")
        val r = EstrategiaDeHabilidades.ritmo(brujo, fb)
        assertEquals(0.76, r.lanzamiento, 0.01); assertEquals(3.56, r.ciclo, 0.01); assertEquals(4, r.basicos)
        val napalm = EstrategiaDeHabilidades.ritmo(brujo, datos.habilidad(11, 10, "")!!)
        assertEquals(0.8, napalm.ciclo, 0.01); assertEquals(0, napalm.basicos)
        assertEquals(1.74, EstrategiaDeHabilidades.ritmo(brujo, datos.habilidad(15, 10, "")!!).ciclo, 0.01)  // Rajada Congelante
        assertEquals(2.86, EstrategiaDeHabilidades.ritmo(brujo, datos.habilidad(90, 5, "")!!).ciclo, 0.01)  // Columna de Piedra 5
    }

    @Test fun lasDeSueloPeganSusOleadas() {
        val orc = mob(1023); val zumbi = mob(1015)
        val p = pelea(brujo, orc)
        fun uso(id: Int, nv: Int, m: MonstruoInfo = orc) = EstrategiaDeHabilidades.danoPorUso(brujo, pelea(brujo, m), datos.habilidad(id, nv, "")!!, t)
        // Ventisca: 10 nevadas; al Guerrero Orc lo congela cada 3 y la siguiente pega el 25 % (7,75); al Zumbi (no muerto) no.
        cerca(22532.88, uso(89, 10), que = "Ventisca 10 al Guerrero Orc")
        cerca(28801.11, uso(89, 10, zumbi), que = "Ventisca 10 al Zumbi")
        cerca(27611.94, uso(83, 10), que = "Lluvia de Meteoros 10 (7 meteoros)")
        cerca(3168.38, uso(85, 10), que = "Ira de Thor 10 (4 truenos)")
        cerca(4779.04, uso(18, 10), que = "Barrera de Fuego 10 (14 golpes)")
        assertEquals(2.0, Oleadas.por(datos.habilidad(83, 1, "")!!, orc), 1e-9)
        assertEquals(5.0, Oleadas.por(datos.habilidad(18, 1, "")!!, orc), 1e-9)
        // Las que no son de suelo, una.
        assertEquals(1.0, Oleadas.por(datos.habilidad(19, 10, "")!!, orc), 1e-9)
        // El último uso espera a la oleada que termina al monstruo: a uno de 10.000 HP la Ventisca le pega 2.912 por nevada, hacen falta
        // 4, una cada 0,45 s después de lanzarla (3,19 s). Al Guerrero Orc (1.120 HP) lo termina la primera.
        val sg = datos.habilidad(89, 10, "")!!
        assertEquals(3.19 + 3 * 0.45, EstrategiaDeHabilidades.pelea(brujo, pelea(brujo, orc.copy(hp = 10000)), sg, t).first, 0.02)
        assertEquals(3.19, EstrategiaDeHabilidades.pelea(brujo, p, sg, t).first, 0.02)
    }

    @Test fun magnusLuzDivinaYTerrorAcidoComoElMotor() {
        val sac = pj("Priest", 60, Atributos(30, 20, 40, 70, 40, 2), 2399, 70, 0, 121, 101, 1, listOf(1501 to 0), mapOf(23 to 10, 65 to 10), 170 to 266)
        val magnus = datos.habilidad(79, 10, "")!!
        // Relanzándola en cuanto se puede (el motor con 30 s): 3 luces por uso; pega también al Guerrero Orc (con su % menor).
        cerca(23552.5, EstrategiaDeHabilidades.danoPorUso(sac, pelea(sac, mob(1015)), magnus, t), que = "Magnus 10 al Zumbi")
        cerca(3350.83, EstrategiaDeHabilidades.danoPorUso(sac, pelea(sac, mob(1023)), magnus, t), que = "Magnus 10 al Guerrero Orc")
        assertTrue(ReglasHabilidades.objetivoValido(79, mob(1023)))
        // Luz Divina: 1 s base (la wiki: «sai em 0,6 s com 0 de DES»), por el 70 % del Sacerdote: 0,31 s con DEX 40.
        val luz = datos.habilidad(156, 1, "")!!
        assertEquals(1.0, luz.lanzamiento, 1e-9)
        assertEquals(0.31, EstrategiaDeHabilidades.ritmo(sac, luz).lanzamiento, 0.01)
        cerca(372.47, EstrategiaDeHabilidades.danoPorUso(sac, pelea(sac, mob(1023)), luz, t), que = "Luz Divina")
        // Terror Ácido 5 del Alquimista 60 con Hacha: (ATQ − VIT) × 1.000 % × 1,15, sin DEF: 552 al Guerrero Orc (la app daba 986).
        val alq = pj("Alchemist", 60, Atributos(40, 30, 40, 31, 60, 1), 2777, 106, 0, 141, 111, 1, listOf(1301 to 0))
        cerca(552.0, EstrategiaDeHabilidades.danoPorUso(alq, pelea(alq, mob(1023)), datos.habilidad(230, 5, "")!!, t), que = "Terror Ácido 5")
        // Demostración 5: la bomba dura 60 s y quema 1 vez por segundo (391 al Guerrero Orc; 60 en un uso, 23.460 con el motor en 60 s);
        // no se vuelve a poner mientras arde y el arma pega mientras tanto. Al Guerrero Orc (1.120 HP) lo mata en 2,36 s, como el motor.
        val bomba = datos.habilidad(229, 5, "")!!
        val conOrc = pelea(alq, mob(1023))
        cerca(23460.0, EstrategiaDeHabilidades.danoPorUso(alq, conOrc, bomba, t), que = "Demostración 5 en un uso")
        val r = EstrategiaDeHabilidades.ritmo(alq, bomba)
        assertEquals(60.36, r.ciclo, 0.01)
        assertTrue(r.basicos in 59..60, "golpes del arma mientras arde: ${r.basicos}")
        assertEquals(2.36, EstrategiaDeHabilidades.pelea(alq, conOrc, bomba, t).first, 0.01)
        assertEquals(10.0, EstrategiaDeHabilidades.pelea(alq, conOrc, bomba, t).second, 1e-9)
        assertEquals(40.0, Oleadas.por(datos.habilidad(229, 1, "")!!, mob(1023)), 1e-9)
    }

    @Test fun granCruzHibridaConElSagradoDosVeces() {
        // Templario 65 con Sable +4 (ATQ 206 + 20, MATQ 84–108): el motor da 18.939 por uso al Zumbi (no muerto: el Sagrado ×1,5 dos
        // veces) y 6.353 al Guerrero Orc. La app daba 9.580 al Zumbi (la mitad: magia pura con el factor ×2,5 y el elemento una vez).
        val cr = pj("Crusader", 65, Atributos(57, 3, 55, 39, 41, 6), 4419, 206, 20, 128, 90, 3, listOf(1126 to 4), mapOf(2 to 10), 84 to 108)
        val gc = datos.habilidad(254, 10, "")!!
        cerca(18938.71, EstrategiaDeHabilidades.danoPorUso(cr, pelea(cr, mob(1015)), gc, t), 0.05, "Gran Cruz 10 al Zumbi")
        val orc = EstrategiaDeHabilidades.danoPorUso(cr, pelea(cr, mob(1023)), gc, t)
        assertTrue(orc in 6352.9 * 0.8..6352.9 * 1.0, "Gran Cruz 10 al Guerrero Orc: el juego da 6352,9 y la app $orc")
    }
}
