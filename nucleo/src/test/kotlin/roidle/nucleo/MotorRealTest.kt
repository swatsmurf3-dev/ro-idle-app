package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Espejo del motor de combate del propio juego (el de su calculadora oficial, contenido v236): cada número esperado
 * de aquí lo dio ese motor para el mismo personaje y el mismo monstruo. Si la app se aparta más del margen, falla.
 * v1.186: el balance del contenido 246 (wiki oficial del 28-nov-2026) cambió el golpe básico y la velocidad de algunas clases, el
 * ajuste de algunas habilidades y la espera de las lanzas; los números de esas clases son los de la calculadora por lo que dice la
 * wiki (Templario: golpe básico ×3,3 y 40 % más rápido; Crux Divinum ×2,5; Asesino: golpe básico ×2,05 y Lâminas ×3; lanzas 10:
 * 2,8 s de espera).
 * v1.206: el balance de las habilidades del contenido 265 (motor del juego del 9-dic-2026): Crux Divinum ×2, Lâminas ×1,5 con
 * Asesino, las magias del Bruxo ×1,4.
 * v1.217: el motor del contenido 271 (12-dic-2026), corrido con los mismos personajes: el golpe básico y la velocidad no llevan ajuste
 * por clase (lo de la wiki del 28-nov no lo aplica el motor; el mismo juego le mostraba al Cruzado un golpe cada 852 ms), la DEX que
 * anula el lanzamiento es 150 y el bot mete los golpes normales sin alargar el ciclo de la habilidad.
 */
class MotorRealTest {
    private val datos = DatosDelJuego.delRecurso()
    private val t = datos.combate!!
    private fun mob(id: Int) = datos.monstruos.getValue(id)
    private fun pelea(yo: Luchador, id: Int) = MotorDeCaza.pelea(yo, mob(id), t, 1.0, 100) { 0 }
    private fun cerca(esperado: Double, real: Double, margen: Double = 0.03, que: String = "") =
        assertTrue(kotlin.math.abs(real - esperado) <= esperado * margen, "$que: el juego da $esperado y la app $real")

    /**
     * Lo que manda el servidor: a la izquierda el ATK de los atributos MÁS el del arma y a la derecha solo el refino
     * (visto en vivo: el Cruzado 65 llega con 276 = 116 de atributos + 160 de su espada), además del HIT, el crítico y
     * el retraso de la ventana.
     */
    private fun srv(izquierda: Int, refino: Int, hit: Int, amotion: Int, crit: Int = 0, matk: Pair<Int, Int>? = null) =
        mapOf("ATK" to izquierda.toLong(), "ATK arma" to refino.toLong(), "HIT" to hit.toLong(), "FLEE" to 100L, "Crítico" to crit.toLong(), "ASPD" to amotion.toLong()) +
            (matk?.let { mapOf("MATK mín" to it.first.toLong(), "MATK máx" to it.second.toLong()) } ?: emptyMap())

    // Cruzado 65 con Sable +4: el juego muestra ATK 206 + 20, HIT 138, ASPD 152 y un golpe cada 852 ms.
    private val cruzado = Luchador.armar(65, Atributos(57, 3, 55, 39, 41, 6), 4419, srv(206, 20, 138, 474, 3), listOf(EnMochila(1, 1126, 4, 1, 0x02, 4)), datos, "Crusader")

    @Test fun elAtkDelServidorSeSeparaEnAtributosArmaYRefino() {
        assertEquals(91, cruzado.atkStatus); assertEquals(115, cruzado.atkArma); assertEquals(20, cruzado.atkRefino)
        // Si llegara al revés (izquierda solo atributos, derecha arma + refino), se nota porque al quitar el arma no
        // queda nada parecido al ATK de los atributos, y se separa igual.
        val alReves = Luchador.armar(65, Atributos(57, 3, 55, 39, 41, 6), 4419, srv(91, 135, 138, 474, 3), listOf(EnMochila(1, 1126, 4, 1, 0x02, 4)), datos, "Crusader")
        assertEquals(91, alReves.atkStatus); assertEquals(115, alReves.atkArma); assertEquals(20, alReves.atkRefino)
        // Sin lo del servidor se estima igual: arma del catálogo y refino por nivel de arma.
        val est = Luchador.armar(65, Atributos(57, 3, 55, 39, 41, 6), 4419, emptyMap(), listOf(EnMochila(1, 1126, 4, 1, 0x02, 4)), datos, "Crusader")
        assertEquals(91, est.atkStatus); assertEquals(115, est.atkArma); assertEquals(20, est.atkRefino)
    }

    @Test fun elGolpeBasicoSaleComoEnElJuego() {
        val p = pelea(cruzado, 1023) // Guerrero Orc: DEF 6, VIT 48
        // El motor del contenido 271 le da 176,59 con Maestría en Espada 10 (+40 por golpe); sin ella, 136,41 como en el 236.
        cerca(136.41, p.danoPorGolpe, que = "golpe del cruzado al Guerrero Orc")
        // Sin ajuste por clase (v1.217; la v1.186 le ponía ×3,3 al Templario): lo mismo que un Caballero con lo mismo.
        assertEquals(p.danoPorGolpe, pelea(cruzado.copy(clase = "Knight"), 1023).danoPorGolpe, 1e-9)
        assertEquals(100.0, p.aciertoPct, 1e-9) // el juego deja llegar al 100 %; antes la app cortaba en 95 %
        // La defensa por VIT de un monstruo es VIT + azar, no la de un jugador.
        assertEquals(49.5, MotorDeCaza.defensaVitMonstruo(48), 1e-9)
        assertEquals(88.0 + (16 - 1) / 2.0, MotorDeCaza.defensaVitMonstruo(88), 1e-9)
    }

    @Test fun laVelocidadDeAtaqueLlevaElBonoDelJuego() {
        // 2 × (474 × 0,9): el 10 % de casi todas, también el Templario (el juego le muestra un golpe cada 852 ms; v1.217, antes 568).
        assertEquals(0.852, cruzado.intervaloSeg, 1e-9)
        assertEquals(0.526, cruzado.accionSeg, 1e-9)                          // 426 + 100 ms: el Golpe Fulminante, uno cada 0,53 s
        assertEquals(0.852, cruzado.copy(clase = "Knight").intervaloSeg, 1e-9)
        assertEquals(0.852, cruzado.copy(clase = "Gunslinger").intervaloSeg, 1e-9) // el Pistolero también lleva el 10 %
        assertEquals(2 * (474 * 850 / 1000) / 1000.0, cruzado.copy(clase = "Star_Gladiator").intervaloSeg, 1e-9) // 15 %
        assertEquals(2 * 474 / 1000.0, cruzado.copy(clase = "Ninja").intervaloSeg, 1e-9)                         // nada
        assertEquals("Lord_Knight", AjustesDelJuego.clase(4008)); assertEquals("Crusader", AjustesDelJuego.clase(14)); assertEquals("", AjustesDelJuego.clase(null))
    }

    @Test fun lasHabilidadesPeganLoQueDiceElJuego() {
        val p = pelea(cruzado, 1023)
        val bash = datos.habilidad(5, 10, "")!!
        val cruz = datos.habilidad(253, 10, "")!!
        cerca(633.7, EstrategiaDeHabilidades.danoPorUso(cruzado, p, bash, t), que = "Golpe Fulminante 10")
        // Crux Divinum pega ×2 con Templario y Paladino (contenido 265; en el 246 era ×2,5 y ×2,2).
        cerca(1431.78, EstrategiaDeHabilidades.danoPorUso(cruzado, p, cruz, t), que = "Crux Divinum 10")
        assertEquals(2.0, cruz.ajuste("Crusader"), 1e-9); assertEquals(2.0, cruz.ajuste("Paladin"), 1e-9); assertEquals(1.0, cruz.ajuste("Knight"), 1e-9)
        // Sin esperas, se usa cada acción (0,53 s con su velocidad, como el motor; antes la app contaba un golpe entero).
        assertEquals(0.526, EstrategiaDeHabilidades.ritmo(cruzado, bash).ciclo, 1e-9)
        assertEquals(0, EstrategiaDeHabilidades.ritmo(cruzado, bash).basicos)
    }

    @Test fun elCaballeroPegaMasConSusHabilidades() {
        // Caballero con Pica +0 contra un Poring: ATK 171, golpe medio 147,86.
        val k = Luchador.armar(65, Atributos(64, 3, 33, 2, 42, 4), 3000, srv(171, 0, 250, 600), listOf(EnMochila(1, 1408, 4, 1, 0x02, 0)), datos, "Knight")
        val p = pelea(k, 1002)
        cerca(147.86, p.danoPorGolpe, que = "golpe del caballero al Poring")
        cerca(1037.5, EstrategiaDeHabilidades.danoPorUso(k, p, datos.habilidad(5, 10, "")!!, t), que = "Golpe Fulminante 10 de Caballero (×1,75)")
        cerca(1124.47, EstrategiaDeHabilidades.danoPorUso(k, p, datos.habilidad(56, 10, "")!!, t), que = "Perforar 10 a un mediano (2 golpes, ×1,9)")
        cerca(2594.47, EstrategiaDeHabilidades.danoPorUso(k, p, datos.habilidad(62, 10, "")!!, t), que = "Impacto de Tyr 10 (pega dos veces, ×1,75)")
    }

    @Test fun elAsesinoPegaMasConHojasDestructoras() {
        val a = Luchador.armar(63, Atributos(74, 66, 12, 2, 34, 3), 2500, srv(254, 0, 250, 500), listOf(EnMochila(1, 1251, 4, 1, 0x22, 0)), datos, "Assassin")
        val p = pelea(a, 1002)
        // Sin el ×2,05 de la wiki del 28-nov (v1.217): el motor del contenido 271 da 288,45 con Maestría en Katar 10 y Ataque Doble 10.
        cerca(210.13, p.danoPorGolpe, que = "golpe del asesino al Poring")
        // Lâminas Destruidoras: ×1,5 con Asesino en el contenido 265 (en el 246, ×3; la calculadora dio 3.360 con ×2).
        // v1.325: la 1.2.4 la baja de ×1,5 a ×1,35 (1.200 % → 1.080 % en el nivel 10).
        cerca(3360.0 * 1.35 / 2, EstrategiaDeHabilidades.danoPorUso(a, p, datos.habilidad(136, 10, "")!!, t), que = "Lâminas Destruidoras 10 (×1,35 con Asesino)")
    }

    @Test fun aDistanciaCuentaLaMunicionYElArmaVariaMas() {
        // Arquero 40 con Arco (ATK 15) y Flechas (25): el juego muestra ATK 96 y pega 100,44 de media a un Poring.
        val arco = listOf(EnMochila(1, 1701, 4, 1, 0x22, 0), EnMochila(2, 1750, 10, 500, Municion.RANURA.toLong(), 0))
        val a = Luchador.armar(40, Atributos(11, 44, 11, 2, 54, 2), 900, srv(96, 0, 250, 548), arco, datos, "Archer")
        assertEquals(25, a.atkMunicion); assertEquals(81, a.atkStatus)
        cerca(100.44, pelea(a, 1002).danoPorGolpe, que = "flechazo al Poring")
        cerca(45.67, pelea(a, 1023).danoPorGolpe, 0.04, "flechazo al Guerrero Orc")
        // Pistolero 55 con Six Shooter (ATK 30) y Balas (10): ATK 133, 123,95 de media; su golpe lleva el 10 % de velocidad como
        // todas las clases (v1.217; motor del juego, `vy`).
        val rev = datos.objetos.first { it.equipo?.armaTipo == "Revolver" && it.equipo?.atk == 30 }.id
        val g = Luchador.armar(55, Atributos(2, 55, 12, 2, 66, 6), 1500, srv(133, 0, 250, 514), listOf(EnMochila(1, rev, 4, 1, 0x22, 0), EnMochila(2, 13200, 10, 500, Municion.RANURA.toLong(), 0)), datos, "Gunslinger")
        assertEquals(10, g.atkMunicion); assertEquals(0.924, g.intervaloSeg, 1e-9)
        cerca(123.95, pelea(g, 1002).danoPorGolpe, que = "balazo al Poring")
    }

    @Test fun laMagiaYSuRitmoSalenComoEnElJuego() {
        // Brujo con MATK 405–654, DEX 74 y un golpe cada 884 ms, contra el Guerrero Orc (Tierra 1, MDEF 3, INT 25, VIT 48).
        val b = Luchador.armar(85, Atributos(2, 35, 40, 105, 74, 3), 3698, srv(41, 20, 201, 492, matk = 405 to 654), emptyList(), datos, "Wizard")
        val fb = datos.habilidad(19, 10, "")!!
        val p = pelea(b, 1023)
        // Con el Bruxo ×1,4 del contenido 265 (en el 246, ×1,25: 8.689).
        cerca(8689.09 * 1.4 / 1.25, EstrategiaDeHabilidades.danoPorUso(b, p, fb, t), que = "Lanzas de Fuego 10")
        val r = EstrategiaDeHabilidades.ritmo(b, fb)
        // Lanza en 0,76 s (con DEX 74, el 49 % que falta hasta 150, por el 60 %; v1.217: hasta 130 salía 0,65), espera 2,8 s (la del
        // Ragnarok original) y mientras mete 3 golpes normales, sin alargar el ciclo: un uso cada 3,56 s, como el motor del juego.
        assertEquals(0.76, r.lanzamiento, 0.01); assertEquals(3.56, r.ciclo, 0.01); assertEquals(3, r.basicos)
        val r1 = EstrategiaDeHabilidades.ritmo(b, datos.habilidad(19, 1, "")!!)
        // Nivel 1: 0,21 + 1 s de espera; el golpe normal (al cumplirse los 0,884 s, más la acción) ya no cabe antes de que vuelva a estar lista.
        assertEquals(0.21, r1.lanzamiento, 0.01); assertEquals(1.21, r1.ciclo, 0.01); assertEquals(0, r1.basicos)
        // Trueno de Júpiter no tiene espera: se encadena al terminar de lanzar (2,13 s, como el motor).
        val jt = EstrategiaDeHabilidades.ritmo(b, datos.habilidad(84, 10, "")!!)
        assertEquals(2.13, jt.ciclo, 0.01); assertEquals(0, jt.basicos)
    }

    @Test fun losDatosOficialesCorrigenMonstruosYMapas() {
        // El ATK con separador de miles se leía mal («1.145 ~ 1.585» quedaba 1–585).
        val m = mob(1086)
        assertTrue(m.atkMin >= 800 && m.atkMax > m.atkMin, "ATK ${m.atkMin}–${m.atkMax}")
        assertTrue(datos.monstruos.size >= 456, "${datos.monstruos.size} monstruos")
        listOf("ra_san01", "ice_dun01", "thor_v01", "mag_dun02", "gl_dun01", "kh_dun01", "man_fild01").forEach { assertNotNull(datos.mapas[it], it) }
        assertTrue(datos.habilidadesWiki.size >= 115, "${datos.habilidadesWiki.size} habilidades")
    }
}
