package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.206: el balance de las habilidades del contenido 265 del motor del juego, con el formato «verificado» de su wiki (la % base de
 * cada nivel y aparte el factor de cada clase), lo que se suma a la % según el blanco o tu nivel, y los objetos que faltaban.
 */
class BalanceV206Test {
    private val datos = DatosDelJuego.delRecurso()
    private val t = datos.combate!!
    private fun mob(id: Int) = datos.monstruos.getValue(id)

    @Test fun losDatosSonDelMotorDelContenido289() {
        val j = org.json.JSONObject(DatosDelJuego::class.java.getResourceAsStream("/roidle/nucleo/juego.json")!!.readBytes().toString(Charsets.UTF_8))
        // v1.363: el contenido 289 (288 desde la v1.343; 287 desde la v1.325; 283 desde la v1.302; 281 desde la v1.288; 279 desde la v1.286; 278 desde la v1.273; 276 desde la v1.264; 274 desde la v1.249; 273 desde la v1.229; 271 desde la v1.213; 267 desde la
        // v1.210).
        assertEquals(289, j.getJSONObject("motor").getInt("contenido"))
    }

    @Test fun elContenido267SubeAtaqueTotalDelPistoleroYLasDelNinja() {
        // v1.210: Ataque Total del Pistolero, de 110 % a 200 %; del Ninja, Pétalos Llameantes de 200 % a 265 % y las de 100 %, a 150 %.
        assertEquals(2.0, datos.habilidad(519, 10, "")!!.ajuste("Gunslinger"), 1e-9)
        assertEquals(2.65, datos.habilidad(534, 10, "")!!.ajuste("Ninja"), 1e-9)
        listOf(535, 536, 539, 541).forEach { assertEquals(1.5, datos.habilidad(it, 5, "")!!.ajuste("Ninja"), 1e-9, "habilidad $it") }
    }

    @Test fun elFactorDeLaClaseNoSeCuentaDosVeces() {
        // Magnus: la wiki publica 200 % por golpe (100 % × 2 del Sacerdote); la app guarda la base y el ×2 aparte.
        val magnus = datos.habilidad(79, 10, "")!!
        assertEquals(10.0, magnus.multiplicador, 1e-9) // 10 golpes de 100 %
        assertEquals(2.0, magnus.ajuste("Priest"), 1e-9); assertEquals(2.0, magnus.ajuste("High_Priest"), 1e-9)
        // v1.213 (contenido 271): el juego le quitó el ×0,85 a la línea del Arqueiro; Chuva de Flechas del Caçador queda en ×1,85 (antes
        // 0,85 × 1,85 = 1,5725) y Flecha Melódica del Bardo en ×1,95 (antes 1,495).
        assertEquals(1.85, datos.habilidad(47, 10, "")!!.ajuste("Hunter"), 1e-9)
        assertEquals(1.0, datos.habilidad(47, 10, "")!!.ajuste("Archer"), 1e-9)
        assertEquals(1.95, datos.habilidad(316, 5, "")!!.ajuste("Bard"), 1e-9)
        // Golpe de Boliche da dos golpes (lo dice la wiki verificada: «vezesNoAlvo»).
        assertEquals(10.0, datos.habilidad(62, 10, "")!!.multiplicador, 1e-9)
        // Magnum Break: +10 % de acierto por nivel (antes la app no lo sabía).
        assertEquals(100, datos.habilidad(7, 10, "")!!.hitExtra)
    }

    @Test fun magnusPegaMasContraMuertosVivientesYDemoniosYMenosContraLosDemas() {
        val magnus = datos.habilidad(79, 10, "")!!
        val s = assertNotNull(magnus.sumas)
        assertEquals(30, s.impuro); assertEquals(-50, s.puro)
        assertEquals(1.3, magnus.factorContra(mob(1015), 70), 1e-9)  // Zombi: elemento Muerto viviente
        assertEquals(1.3, magnus.factorContra(mob(1109), 70), 1e-9)  // Deviruchi: raza Demonio
        assertEquals(0.5, magnus.factorContra(mob(1002), 70), 1e-9)  // Poring: los demás
        // En el daño: contra el Poring, la mitad por golpe que con 100 %.
        val sac = Luchador.armar(70, Atributos(1, 1, 30, 90, 60, 1), 4000, mapOf("MATK mín" to 300L, "MATK máx" to 300L, "ASPD" to 500L), emptyList(), datos, "Priest")
        val poring = mob(1002)
        val p = MotorDeCaza.pelea(sac, poring, t, 1.0, 100) { 0 }
        val elem = t.elemento(6, poring.elemento, poring.elementoNivel) / 100.0
        val porGolpe = kotlin.math.max(1.0, 300 * 0.5 * (100 - poring.mdef) / 100.0 - (poring.int + poring.vit / 2)) * elem
        // 10 golpes por luz y, relanzándola, 3 luces por uso en el nivel 10 (v1.217: motor del juego, `ondasPorUso`).
        assertEquals(3.0, Oleadas.por(magnus, poring), 1e-9)
        assertEquals(3 * 10 * porGolpe * 2.0, EstrategiaDeHabilidades.danoPorUso(sac, p, magnus, t), 1e-6)
    }

    @Test fun almaEspiritualSumaContraMuertosVivientesYEsoterismoPorNivelDeBase() {
        val alma = datos.habilidad(13, 10, "")!!
        assertEquals((100.0 + 50) / 100, alma.factorContra(mob(1076), 50), 1e-9) // Esqueleto: +5 % por nivel
        assertEquals(1.0, alma.factorContra(mob(1023), 50), 1e-9)
        val sma = datos.habilidad(469, 10, "")!!
        // 40 % + 1 % por nivel de base por golpe (antes del ×0,85 del Espiritualista): a nivel 60, 100 %.
        assertEquals(100.0 / 40, sma.factorContra(mob(1002), 60), 1e-9)
        // Estin: +70 % contra pequeños en el nivel 7; contra los demás, +35 % (hasta la 1.2.5, 1 %).
        val estin = datos.habilidad(467, 7, "")!!
        assertEquals(1.7, estin.factorContra(mob(1109), 60), 1e-9)
        assertEquals(1.35, estin.factorContra(mob(1002), 60), 1e-9)
        // Sin sumas, nada cambia.
        assertNull(datos.habilidad(19, 10, "")!!.sumas)
        assertEquals(1.0, datos.habilidad(19, 10, "")!!.factorContra(mob(1015), 99), 1e-9)
    }

    @Test fun losObjetosQueFaltabanYaEstan() {
        // Comidas y libros de la Culinária, balas y cartas nuevas: sin el objeto, la app no sabía su peso ni su precio.
        listOf(555, 7472, 12041, 12100, 13228, 4385, 1955).forEach { assertNotNull(datos.objeto(it), "objeto $it") }
        assertEquals(20, datos.objeto(555)!!.peso)
        assertTrue(datos.objeto(12100)!!.ventaNpc > 0)
    }
}
