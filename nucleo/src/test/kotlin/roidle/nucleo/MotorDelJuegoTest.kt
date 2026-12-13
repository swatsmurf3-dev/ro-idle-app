package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.188: lo que trae el motor del propio juego (las tablas de cada clase y los efectos de cada pieza y carta) y cómo entra en el
 * cálculo. Las cuentas salen del ejemplo de la guía «Como funciona o dano»: un Espadachín de nivel de base 30 con STR 40, DEX 20 y
 * LUK 1, una Espada +5 con Carta Hidra, contra el Guerrero Orc (nivel 24, Médio, Humanoide, Terra 1, DEF 6, VIT 48).
 */
class MotorDelJuegoTest {
    private val d = DatosDelJuego.delRecurso()
    private val t = d.combate!!
    private val orco = d.monstruos.getValue(1023)

    private fun mas(a: Atributos, b: Atributos) = Atributos(a.str + b.str, a.agi + b.agi, a.vit + b.vit, a.int + b.int, a.dex + b.dex, a.luk + b.luk)

    private fun espadachin(nivelClase: Int, cartas: List<Int> = listOf(4035), armadura: EnMochila? = null): Luchador {
        val atr = mas(Atributos(40, 1, 1, 1, 20, 1), ClasesDelMotor.bono("Swordman", nivelClase))
        val equipo = listOfNotNull(EnMochila(1, 1101, 5, 1, 0x02, 5, cartas), armadura)
        return Luchador.armar(30, atr, 500, emptyMap(), equipo, d, "Swordman", sumarEquipo = true)
    }

    @Test fun `las tablas de cada clase del motor del juego`() {
        // Espadachín: STR +1 al nivel de clase 2, VIT +1 al 6 y DEX +1 al 10 (la tabla clásica, idéntica en las 46 clases).
        assertEquals(Atributos(0, 0, 0, 0, 0, 0), ClasesDelMotor.bono("Swordman", 1))
        assertEquals(Atributos(1, 0, 1, 0, 1, 0), ClasesDelMotor.bono("Swordman", 10))
        assertEquals(46, ClasesDelMotor.tabla.size)
        // HP: el base del nivel × (1 + VIT/100) y la transclase un 25 % más.
        val sac = assertNotNull(ClasesDelMotor.de("Priest")).hpBaseEn(99)!!
        assertEquals(sac * 101 / 100, ClasesDelMotor.hp("Priest", 99, 1))
        assertEquals(sac * 151 / 100, ClasesDelMotor.hp("Priest", 99, 51))
        assertEquals(sac * 101 / 100 * 125 / 100, ClasesDelMotor.hp("High_Priest", 99, 1))
        assertEquals(sac * 101 / 100 * 125 / 100, ClasesDelMotor.hp("Priest", 99, 1, trans = true))
        // El estimador de la ruta usa la tabla (antes una fórmula aproximada).
        assertEquals(ClasesDelMotor.hp("Knight", 70, 60)!!.toDouble(), HpDeClase.estimar("Knight", 70, 60))
        // La EXP de clase: el Aprendiz llega al 10 y la transclase de segunda al 70.
        assertEquals(10, ClasesDelMotor.de("Novice")!!.nivelMax)
        assertEquals(70, ClasesDelMotor.de("High_Priest")!!.nivelMax)
        assertTrue((ClasesDelMotor.de("Priest")!!.expParaSubir(40) ?: 0) > (ClasesDelMotor.de("Priest")!!.expParaSubir(10) ?: 0))
        assertEquals(null, ClasesDelMotor.de("Priest")!!.expParaSubir(50))
    }

    @Test fun `los renacidos siguen la curva de EXP de la transclase`() {
        // La tabla oficial: desde el 50 la transclase pide 4 veces la curva original (la normal, el doble).
        assertEquals(d.expBase, d.curvaDe(false))
        val t = d.curvaDe(true)
        assertEquals(100, t.size)
        assertTrue(t[60] > d.expBase[60] * 3, "trans ${t[60]} contra normal ${d.expBase[60]}")
        assertTrue(t[10] in d.expBase[10]..(d.expBase[10] * 2))
        // La ruta de un trascendido tarda más que la de uno normal con los mismos números.
        val yo = Luchador.armar(55, Atributos(60, 40, 40, 1, 40, 10), 4000, emptyMap(), listOf(EnMochila(1, 1116, 5, 1, 0x02, 4)), d, "Knight", sumarEquipo = true)
        val normal = PlanificadorDeRuta.planear(yo, "Knight", null, emptyList(), 0, 0, d, null, null, 1.0, Pociones.de(listOf(501), d), hasta = 62, evaluarCompras = false)
        val trans = PlanificadorDeRuta.planear(yo, "Knight", null, emptyList(), 0, 0, d, null, null, 1.0, Pociones.de(listOf(501), d), hasta = 62, evaluarCompras = false, trans = true)
        assertTrue(normal.horasTotal > 0 && trans.horasTotal > normal.horasTotal * 3, "trans ${trans.horasTotal} h contra ${normal.horasTotal} h")
    }

    @Test fun `el ejemplo de la guia del juego con la Carta Hidra y el nivel de clase`() {
        // La guía: «Sem a Carta Hidra, o golpe terminaria em 38. Com ela, em 45» (con el sorteo del arma en 22; aquí, el promedio).
        val sin = MotorDeCaza.golpe(espadachin(1, emptyList()), orco, t)
        val con = MotorDeCaza.golpe(espadachin(1), orco, t)
        assertEquals(38.0, sin, 1.0)
        assertEquals(45.0, con, 1.0)
        assertEquals(1.2, con / sin, 0.001)
        // «Com nível de classe 10, o mesmo Espadachim sai com um pouco mais: golpe perto de 46» (STR +1 y DEX +1).
        val job10 = espadachin(10)
        val subida = MotorDeCaza.golpe(job10, orco, t) - con
        assertTrue(subida in 1.0..2.5, "con el nivel de clase 10 sube $subida")
        val p1 = MotorDeCaza.pelea(espadachin(1), orco, t, 1.0, 100) { 0 }
        val p10 = MotorDeCaza.pelea(job10, orco, t, 1.0, 100) { 0 }
        // La guía (contenido 271): «HIT 40 (30 × 1,35 = 40,5, sem a parte quebrada) + 20 = 60. FLEE do Orc 24 + 24 = 48.
        // Chance: 80 + 60 − 48 = 92%» (antes el HIT era nivel + DEX y daba 82). Con el nivel de clase 10, DEX +1: 93.
        assertEquals(92.0, p1.aciertoPct, 0.01)
        assertEquals(93.0, p10.aciertoPct, 0.01)
        // La Hidra no hace nada contra un monstruo que no es humanoide (Lunático: bestia).
        val lunatico = d.monstruos.getValue(1063)
        assertEquals(1.0, espadachin(1).efectos.multFisico(lunatico, false), 1e-9)
    }

    @Test fun `cartas del mismo tipo se suman y de tipos distintos se multiplican`() {
        // Dos Hidras: +40 % (raza + raza). Hidra + Esqueleto Obrero (+15 % a medianos): 1,2 × 1,15 (raza × tamaño).
        assertEquals(1.4, espadachin(1, listOf(4035, 4035)).efectos.multFisico(orco, false), 1e-9)
        val mixta = espadachin(1, listOf(4035, 4092))
        assertEquals(1.2 * 1.15, mixta.efectos.multFisico(orco, false), 1e-9)
        // El Esqueleto Obrero suma además ATK +5, que entra en lo estimado (no en los números del servidor).
        assertEquals(espadachin(1, listOf(4035)).atkStatus + 5, mixta.atkStatus)
        val conServidor = Luchador.armar(30, Atributos(40, 1, 1, 1, 20, 1), 500, emptyMap(), listOf(EnMochila(1, 1101, 5, 1, 0x02, 5, listOf(4092))), d, "Swordman")
        assertEquals(espadachin(1, emptyList()).atkStatus, conServidor.atkStatus)
        assertEquals(1.15, conServidor.efectos.multFisico(orco, false), 1e-9)
    }

    @Test fun `la Carta Sapo de Thara quita el 30 por ciento de lo que pega un humanoide`() {
        val sinCarta = espadachin(1, emptyList(), EnMochila(2, 2314, 5, 1, 16L, 0))
        val conCarta = espadachin(1, emptyList(), EnMochila(2, 2314, 5, 1, 16L, 0, listOf(4058)))
        val a = MotorDeCaza.dpsContra(sinCarta, orco)
        val b = MotorDeCaza.dpsContra(conCarta, orco)
        assertEquals(0.7, b / a, 0.01)
    }

    @Test fun `la magia solo toma el porcentaje contra raza y el de la habilidad`() {
        // Un mago con la Carta Obispo Decadente (MATK +10 % y +50 % de magia a humanoides) en las botas.
        val atr = Atributos(1, 1, 1, 70, 40, 1)
        val sin = Luchador.armar(60, atr, 2000, emptyMap(), emptyList(), d, "Wizard", sumarEquipo = true)
        val con = Luchador.armar(60, atr, 2000, emptyMap(), listOf(EnMochila(3, 2403, 5, 1, 64L, 0, listOf(4441))), d, "Wizard", sumarEquipo = true)
        assertEquals(sin.matkMax * 110 / 100, con.matkMax)
        assertEquals(1.5, con.efectos.multMagico(orco), 1e-9)
        val rayo = assertNotNull(d.habilidad(20, 10, "Relámpago"))
        val p = MotorDeCaza.pelea(sin, orco, t, 1.0, 100) { 0 }
        val danoSin = EstrategiaDeHabilidades.danoPorUso(sin, p, rayo, t)
        val danoCon = EstrategiaDeHabilidades.danoPorUso(con, p, rayo, t)
        assertTrue(danoCon / danoSin in 1.55..1.75, "con la carta ${danoCon / danoSin}")
        // La Carta Salamandra: +40 % a la Chuva de Meteoros, nada a las demás.
        val sal = Efectos.leer(org.json.JSONObject("""{"hab":{"WZ_METEOR":40,"WZ_FIREPILLAR":40}}"""))!!
        assertEquals(1.4, sal.habMult("WZ_METEOR"), 1e-9)
        assertEquals(1.0, sal.habMult("MG_LIGHTNINGBOLT"), 1e-9)
    }

    @Test fun `al probar otra arma se van los efectos de la vieja y sus cartas`() {
        val yo = espadachin(1)
        assertEquals(1.2, yo.efectos.multFisico(orco, false), 1e-9)
        val equipado = listOf(EnMochila(1, 1101, 5, 1, 0x02, 5, listOf(4035)))
        val otra = assertNotNull(d.objeto(1104))
        val conOtra = assertNotNull(Proyeccion.conPieza(yo, equipado, otra, d))
        assertEquals(1.0, conOtra.efectos.multFisico(orco, false), 1e-9)
    }
}
