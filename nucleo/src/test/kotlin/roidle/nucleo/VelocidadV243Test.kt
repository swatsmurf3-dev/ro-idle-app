package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.243, la velocidad de ataque como la suma el juego (motor del juego, `e3`): retraso = (la base de la clase con el arma − lo de AGI y
 * DES) × (1000 + tasas) / 1000. Las tasas se suman: la montura (+500 − 100 por nivel de Maestría de Caballería, `bc`), el equipo
 * (−10 por cada %) y el mayor de los buffs que no se suman (la Rapidez, −300). La app multiplicaba la Rapidez por 0,7: montado sin la
 * Maestría de Caballería acortaba el golpe un 30 % y en el juego es un 20 %, y si el servidor ya la traía se contaba dos veces.
 */
class VelocidadV243Test {
    private val d = DatosDelJuego.delRecurso()

    /** Un arma de [tipo] con ATK y sin bonos (para que al probarla solo cambie lo del arma). */
    private fun arma(tipo: String) =
        d.objetos.first { it.equipo?.armaTipo == tipo && (it.equipo?.atk ?: 0) > 0 && it.bonus.isEmpty() && (it.efectos?.aspdPct ?: 0) == 0 }.id
    private val dosManos = arma("2hSword")
    private val unaMano = arma("1hSword")

    /** El retraso sin tasas de un Caballero de AGI 50 y DES 40 con un arma de [tipo]. */
    private fun sinTasas(tipo: String) = Luchador.amotionBase("Knight", tipo).let { it - it * (4 * 50 + 40) / 1000 }

    /** Un Caballero con lo que manda el servidor: [retraso] es su ASPD de la ventana de estado. */
    private fun caballero(retraso: Int, armaId: Int = dosManos, montado: Boolean? = true): Luchador =
        Luchador.armar(80, Atributos(80, 50, 40, 10, 40, 10), 6000, mapOf("ATK" to 300L, "HIT" to 150L, "ASPD" to retraso.toLong()),
            listOf(EnMochila(1, armaId, 5, 1, 0x02, 0)), d, "Knight").copy(montado = montado)

    private val rapidez = mapOf(Maestrias.RAPIDEZ_DOS_MANOS to 10)
    private val usaRapidez = setOf(Maestrias.RAPIDEZ_DOS_MANOS)

    @Test fun `montado sin Maestria de Caballeria la Rapidez quita 300 de 1500`() {
        val s = sinTasas("2hSword")
        val servidor = s * 1500 / 1000
        val yo = Maestrias.aplicar(caballero(servidor), rapidez, usaRapidez)
        assertEquals(500, yo.tasaMontura)
        assertEquals(1200, yo.tasaDelRetraso)
        assertEquals(servidor * 1200 / 1500.0, yo.amotionMs.toDouble(), 1.0)
        // Antes, el 70 % de lo del servidor: el golpe salía un 12 % más rápido que en el juego.
        assertTrue(yo.amotionMs > (servidor * 0.7).toInt() + 10, "${yo.amotionMs} vs ${(servidor * 0.7).toInt()}")
        assertTrue("ataque 20% más rápido (buff)" in yo.notasHabilidades, yo.notasHabilidades.toString())
        assertTrue("montado: golpe un 50% más lento (Maestría de Caballería Nv 0)" in yo.notasHabilidades, yo.notasHabilidades.toString())
    }

    @Test fun `si el servidor ya trae la Rapidez no se cuenta dos veces`() {
        val s = sinTasas("2hSword")
        // Montado sin la Maestría y con la Rapidez puesta: 1500 − 300.
        val conRapidez = s * 1200 / 1000
        val yo = Maestrias.aplicar(caballero(conRapidez), rapidez, usaRapidez)
        assertEquals(conRapidez, yo.amotionMs)
        assertTrue(yo.notasHabilidades.none { it.startsWith("ataque") }, yo.notasHabilidades.toString())
        // Lo mismo con la Maestría a 3 (1200 − 300).
        val conTres = Maestrias.aplicar(caballero(s * 900 / 1000), rapidez + (Maestrias.MAESTRIA_CABALLERIA to 3), usaRapidez)
        assertEquals(200, conTres.tasaMontura)
        assertEquals(s * 900 / 1000, conTres.amotionMs)
    }

    @Test fun `con la Maestria de Caballeria a 5 o a pie es como antes`() {
        val s = sinTasas("2hSword")
        val cinco = Maestrias.aplicar(caballero(s), rapidez + (Maestrias.MAESTRIA_CABALLERIA to 5), usaRapidez)
        assertEquals(0, cinco.tasaMontura)
        assertEquals(s * 0.7, cinco.amotionMs.toDouble(), 1.0)
        assertTrue("ataque 30% más rápido (buff)" in cinco.notasHabilidades, cinco.notasHabilidades.toString())
        assertTrue(cinco.notasHabilidades.none { it.startsWith("montado: golpe") }, cinco.notasHabilidades.toString())
        val aPie = Maestrias.aplicar(caballero(s, montado = false), rapidez, usaRapidez)
        assertEquals(0, aPie.tasaMontura)
        assertEquals(s * 0.7, aPie.amotionMs.toDouble(), 1.0)
        // Con la Maestría a 3: +200, y la Rapidez lleva 1200 a 900.
        val servidor = s * 1200 / 1000
        val tres = Maestrias.aplicar(caballero(servidor), rapidez + (Maestrias.MAESTRIA_CABALLERIA to 3), usaRapidez)
        assertEquals(servidor * 900 / 1200.0, tres.amotionMs.toDouble(), 1.0)
        assertTrue("ataque 25% más rápido (buff)" in tres.notasHabilidades, tres.notasHabilidades.toString())
    }

    @Test fun `montado al probar la espada de dos manos la Rapidez entra en la suma`() {
        val s1 = sinTasas("1hSword")
        val servidor = s1 * 1500 / 1000
        val yo = Maestrias.aplicar(caballero(servidor, unaMano), rapidez, usaRapidez)
        // Con una mano la Rapidez no sale: el retraso es el del servidor.
        assertEquals(servidor, yo.amotionMs)
        assertEquals(1500, yo.tasaDelRetraso)
        val conDos = assertNotNull(Proyeccion.conPieza(yo, listOf(EnMochila(1, unaMano, 5, 1, 0x02, 0)), d.objeto(dosManos)!!, d))
        val escala = Luchador.amotionBase("Knight", "2hSword").toDouble() / Luchador.amotionBase("Knight", "1hSword")
        assertEquals(servidor * escala * 1200 / 1500, conDos.amotionMs.toDouble(), 1.0)
        assertEquals(1200, conDos.tasaDelRetraso)
        // Y de vuelta a una mano, el de antes.
        val deVuelta = assertNotNull(Proyeccion.conPieza(conDos, listOf(EnMochila(1, dosManos, 5, 1, 0x02, 0)), d.objeto(unaMano)!!, d))
        assertEquals(servidor.toDouble(), deVuelta.amotionMs.toDouble(), 2.0)
    }

    @Test fun `la velocidad del grupo tambien se suma con la montura`() {
        val s1 = sinTasas("1hSword")
        val servidor = s1 * 1500 / 1000
        val yo = Maestrias.aplicar(caballero(servidor, unaMano), emptyMap(), emptySet())
        val conGrupo = assertNotNull(Actuaciones.acelerar(yo, 30))
        assertEquals(servidor * 1200 / 1500.0, conGrupo.amotionMs.toDouble(), 1.0)
        // A pie, como antes: el 70 %.
        val aPie = Maestrias.aplicar(caballero(s1, unaMano, montado = false), emptyMap(), emptySet())
        assertEquals(s1 * 0.7, assertNotNull(Actuaciones.acelerar(aPie, 30)).amotionMs.toDouble(), 1.0)
    }

    @Test fun `el bono de cada golpe va en la misma suma`() {
        val s = sinTasas("2hSword")
        // A pie con la Rapidez: 700 − 100 (el bono del juego para el Caballero), no el 90 % de 700.
        val yo = Maestrias.aplicar(caballero(s, montado = false), rapidez, usaRapidez)
        assertEquals(700, yo.tasaDelRetraso)
        assertEquals(yo.amotionMs * 600 / 700, yo.amotionGolpeMs)
        // Sin tasas, como antes: el 90 %.
        val sinNada = Maestrias.aplicar(caballero(s, montado = false), emptyMap(), emptySet())
        assertEquals(sinNada.amotionMs * 900 / 1000, sinNada.amotionGolpeMs)
        // Montado sin la Maestría: 1500 − 100.
        val montado = Maestrias.aplicar(caballero(s * 1500 / 1000), emptyMap(), emptySet())
        assertEquals(montado.amotionMs * 1400 / 1500, montado.amotionGolpeMs)
    }

    @Test fun `la AGI acorta el golpe por la suma de las tasas`() {
        val s = sinTasas("2hSword")
        val base = Luchador.amotionBase("Knight", "2hSword")
        val yo = Maestrias.aplicar(caballero(s, montado = false), rapidez, usaRapidez)
        val conAgi = Buffs.atributos(yo, agi = 10)
        assertEquals(yo.amotionMs - base * 40 / 1000 * 700 / 1000, conAgi.amotionMs)
        // Sin tasas, lo de siempre.
        val sinNada = Maestrias.aplicar(caballero(s, montado = false), emptyMap(), emptySet())
        assertEquals(sinNada.amotionMs - base * 40 / 1000, Buffs.atributos(sinNada, agi = 10).amotionMs)
    }
}
