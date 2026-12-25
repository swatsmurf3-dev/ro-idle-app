package roidle.nucleo

import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Los efectos que dependen del refino, de los atributos, del nivel, de la clase o del arma (v1.354). Angel: «Si tomaste en cuenta todos los
 * beneficios de los atributos de los equipos?», con la Varita de hueso de Lich («Refinamiento +9 o más: SP máximo +300…»).
 */
class EfectosDelRefinoV354Test {
    private val d = DatosDelJuego.delRecurso()
    private fun atr(l: List<Int>) = Atributos(l[0], l[1], l[2], l[3], l[4], l[5])
    private fun objeto(id: Int) = assertNotNull(d.objeto(id))
    private fun puesta(id: Int, donde: Int, refino: Int = 0, vararg cartas: Int) = EnMochila(donde, id, 5, 1, donde.toLong(), refino, cartas.toList())

    /** Lo que da cada una en siete personajes, sacado del motor del propio juego. */
    @Test fun `da lo mismo que el motor del juego`() {
        val j = JSONObject(javaClass.getResource("/roidle/nucleo/efectos-variables.json")!!.readText())
        val casos = j.getJSONArray("casos"); val objetos = j.getJSONArray("objetos")
        assertEquals(118, objetos.length())
        var n = 0
        for (i in 0 until objetos.length()) {
            val o = objetos.getJSONObject(i)
            val guion = assertNotNull(GuionDeEfectos.leer(o.getString("s")), "no lee ${o.getInt("id")}: ${o.getString("s")}")
            for (k in 0 until casos.length()) {
                val c = casos.getJSONArray(k)
                val base = c.getJSONArray(3).let { a -> List(6) { a.getInt(it) } }
                val refino = c.getInt(4); val arma = c.getString(5)
                val da = guion.efectos(GuionDeEfectos.Contexto(refino, Quien(c.getString(0), c.getInt(1), c.getInt(2), atr(base)), arma,
                    mapOf(2 to refino, 32 to refino, 4 to refino, 256 to refino), setOf(o.getInt("id"))))
                val espera = Efectos.leer(o.getJSONArray("e").getJSONObject(k)) ?: Efectos.NADA
                assertEquals(espera, da, "${o.getInt("id")} ${d.objeto(o.getInt("id"))?.nombre} con $c")
                n++
            }
        }
        assertEquals(118 * 7, n)
    }

    /** Si el juego agrega una pieza con algo que la app no sabe leer, aquí se ve (mirar [GuionDeEfectos]). */
    @Test fun `la app sabe leer todas las del juego`() {
        val j = JSONObject(DatosDelJuego::class.java.getResource("/roidle/nucleo/juego.json")!!.readText()).getJSONArray("objetos")
        var n = 0
        for (i in 0 until j.length()) {
            val t = j.getJSONArray(i).optJSONObject(11)?.optString("s")?.ifBlank { null } ?: continue
            assertNotNull(GuionDeEfectos.leer(t), "${j.getJSONArray(i).getString(1)}: $t"); n++
        }
        assertTrue(n >= 100, "$n")
        assertNull(GuionDeEfectos.leer("bonus bStr,algo_nuevo(1; "))
    }

    @Test fun `la Varita de hueso de Lich a mas 9`() {
        val sumo = Atributos(1, 1, 30, 99, 60, 1)
        fun con(r: Int) = Luchador.armar(95, sumo, 6000, emptyMap(), listOf(puesta(1624, 2, r)), d, "High_Priest", sumarEquipo = true)
        // INT +1, DES +1 y MATQ +20 % siempre; a +9, MATQ +3 % más y SP máximo +300.
        assertEquals(20, con(8).efectos.matkPct); assertEquals(0, con(8).efectos.sp)
        assertEquals(23, con(9).efectos.matkPct); assertEquals(300, con(9).efectos.sp)
        assertEquals(mapOf("int" to 1, "des" to 1, "matk%" to 20), objeto(1624).bonus)
        assertEquals(300, objeto(1624).bonusDe(9, null)["sp"])
    }

    @Test fun `lo que depende de la clase, de los atributos y del nivel`() {
        val base = Atributos(95, 40, 60, 1, 40, 20)
        fun ef(id: Int, clase: String, refino: Int = 0, a: Atributos = base) = objeto(id).efectosDe(refino, Quien(clase, 91, 50, a))!!
        // Carta Aliot: FUE +2 y HP +5 % a la línea del Espadachín; INT +2 y SP +5 % a la del Acólito.
        assertEquals(2, ef(4402, "Knight").atributos.str); assertEquals(5, ef(4402, "Knight").hpPct)
        assertEquals(2, ef(4402, "Priest").atributos.int); assertEquals(5, ef(4402, "Priest").spPct)
        // Krasnaya: ATQ +20 con FUE base 95.
        assertEquals(20, ef(1189, "Knight").atk); assertEquals(0, ef(1189, "Knight", a = base.copy(str = 94)).atk)
        // Botas diabólicas: HP +10 por nivel (la ficha decía «HP +10»).
        assertEquals(910, ef(2433, "Knight").hp)
        // Carta Bebé orco: a +9 quita 15 % del daño neutro, y antes 10 %.
        assertEquals(10, ef(4375, "Priest", 8).relem[0]); assertEquals(15, ef(4375, "Priest", 9).relem[0])
    }

    /** Antes la carta no quitaba nada en el cálculo: la app veía el mismo golpe con ella que sin ella. */
    @Test fun `la Carta Bebe orco quita dano en el calculo`() {
        val poring = d.monstruos.values.first { it.ataca && !it.jefe && it.nivel in 60..80 }
        fun con(vararg c: Int) = Luchador.armar(80, Atributos(60, 40, 40, 1, 40, 10), 5000, emptyMap(), listOf(puesta(1116, 2, 4), puesta(2501, 4, 9, *c)), d, "Knight", sumarEquipo = true)
        assertEquals(0.85, con(4375).efectos.reduccion(poring), 1e-9)
        assertEquals(1.0, con().efectos.reduccion(poring), 1e-9)
    }

    /** Al decidir qué ponerse y qué guardar, cuenta lo que le da a él: la Carta Aliot no vale lo mismo a un Caballero que a un Cazador. */
    @Test fun `lo que vale una carta o una pieza depende de quien la lleva`() {
        val a = Atributos(95, 40, 60, 1, 40, 20)
        fun vale(id: Int, clase: String) = EquipoDeBuild.valorDeCarta(objeto(id), PerfilDeRunas(quien = Quien(clase, 91, 50, a)))
        assertTrue(vale(4402, "Knight") > vale(4402, "Hunter"))
        fun varita(r: Int) = EquipoDeBuild.valor(objeto(1624), r, PerfilDeRunas(magia = true, quien = Quien("High_Priest", 91, 50, a)))
        // El SP +300 del +9, además de lo del refino.
        assertTrue(varita(9) - varita(8) > varita(8) - varita(7) + 5, "${varita(7)} ${varita(8)} ${varita(9)}")
    }

    @Test fun `contra un grupo de monstruos, la DEF magica que ignora, el critico y la esquiva perfecta`() {
        val orco = d.monstruos.getValue(1023); val otro = d.monstruos.getValue(1002)
        val dama = objeto(4255).efectos!!
        assertEquals(1.3, dama.multFisico(orco, false), 1e-9); assertEquals(1.0, dama.multFisico(otro, false), 1e-9)
        // El Báculo perforante a +5 ignora el 15 % de la DEF mágica.
        val baculo = objeto(1626).efectosDe(5, null)!!
        val conMdef = d.monstruos.values.first { it.mdef in 20..60 }
        assertEquals(conMdef.mdef * 0.85, baculo.mdefDe(conMdef), 1e-9)
        assertEquals(conMdef.mdef.toDouble(), Efectos.NADA.mdefDe(conMdef), 1e-9)
        val critico = d.objetos.mapNotNull { it.efectos }.first { it.critRaza.isNotEmpty() }
        assertTrue(critico.critRaza.values.first() > 0)
        val yo = Luchador.armar(80, Atributos(60, 40, 40, 1, 40, 10), 5000, emptyMap(), listOf(puesta(1116, 2, 4)), d, "Knight")
        assertEquals(MotorDeCaza.esquivaPerfecta(yo) + 0.05, MotorDeCaza.esquivaPerfecta(yo.copy(efectos = Efectos(fleeP = 5))), 1e-9)
    }

    /** El conjunto del Rosario con el Anillo espiritual sube el daño de Curar (a los no muertos), no lo que cura. */
    @Test fun `el conjunto del Rosario no sube la curacion`() {
        fun con(vararg ids: Pair<Int, Int>) = Luchador.armar(91, Atributos(1, 1, 30, 80, 50, 1), 6000, emptyMap(),
            ids.map { (id, donde) -> puesta(id, donde) }, d, "Priest", sumarEquipo = true)
        val conjunto = con(2608 to 8, 2677 to 128); val anillos = con(2677 to 8, 2677 to 128)
        assertEquals(50, conjunto.efectos.hab["AL_HEAL"]); assertEquals(0, conjunto.efectos.curaPct)
        assertTrue(Buffs.curas(anillos, 10, 1200).porCura >= Buffs.curas(conjunto, 10, 1200).porCura)
    }
}
