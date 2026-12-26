package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** v1.223: «Farmear el equipo», en grupo o cada uno en su zona, con el Sacerdote siempre acompañando a alguien (FARMEO_DE_EQUIPO §5.2). */
class PlanDeFarmeoTest {
    private val d = DatosDelJuego.delRecurso()
    private val pocion = Pociones.de(listOf(504, 503, 505), d)

    private fun pieza(i: Int, id: Int, donde: Long) = EnMochila(i, id, if (donde == 2L) 4 else 5, 1, donde, 4)
    private fun build(id: String, clase: String, vararg piezas: Pair<RanuraDeBuild, Int>) = Build(id, id, listOf(clase), "", emptyList(), emptyList(),
        equipoCompleto = listOf(EquipoDeFase("prueba", 60, 80, piezas.map { (r, item) -> PiezaDeBuild(r, item, emptyList(), "") }, emptyList())))

    // Nivel 70, como en el estudio. Sin calzado (las Sandálias[1] de su build caen de los Koko), y el Sacerdote sin casco ni armadura
    // (su Solidéu[1] y su Manto Sagrado[1] caen en el Laboratorio).
    private val eqKnight = listOf(pieza(1, 1463, 0x02L), pieza(2, 2316, 0x10L), pieza(3, 2505, 0x04L))
    private val eqCruzado = listOf(pieza(1, 1119, 0x02L), pieza(2, 2105, 0x20L), pieza(3, 2316, 0x10L), pieza(4, 2505, 0x04L))
    private val eqSac = listOf(pieza(1, 1601, 0x02L))
    private val knight = Luchador.armar(70, Atributos(79, 9, 48, 1, 31, 1), HpDeClase.estimar("Knight", 70, 48).toInt(), emptyMap(), eqKnight, d, "Knight")
    private val cruzado = Luchador.armar(70, Atributos(58, 7, 71, 9, 29, 1), HpDeClase.estimar("Crusader", 70, 71).toInt(), emptyMap(), eqCruzado, d, "Crusader")
    private val sac = Luchador.armar(70, Atributos(1, 1, 30, 90, 60, 1), HpDeClase.estimar("Priest", 70, 30).toInt(), mapOf("MATK mín" to 300L, "MATK máx" to 300L), eqSac, d, "Priest")
    private val habKnight = listOf(56 to 10, 57 to 10, 5 to 10).mapNotNull { (id, n) -> d.habilidad(id, n, "") }
    private val habCruzado = listOf(253 to 10, 5 to 10).mapNotNull { (id, n) -> d.habilidad(id, n, "") }
    private val spKnight = SpDeClase.estimar("Knight", 70, 1).toInt()
    private val spCruzado = SpDeClase.estimar("Crusader", 70, 9).toInt()
    private val bKnight = build("knight", "Knight", RanuraDeBuild.CALZADO to 2402)
    private val bCruzado = build("cruzado", "Crusader", RanuraDeBuild.CALZADO to 2402)
    private val bSac = build("sacerdote", "Priest", RanuraDeBuild.ARRIBA to 2217, RanuraDeBuild.ARMADURA to 2326)

    private fun integrantes(liderSacerdote: Boolean = false) = listOf(
        PlanDeFarmeo.Integrante("SarenixX", sac, "Priest", bSac, eqSac, lider = liderSacerdote, apoyo = true, pocion = pocion, farmarPorConta = true),
        PlanDeFarmeo.Integrante("KnightSkuner", knight, "Knight", bKnight, eqKnight, lider = !liderSacerdote, habilidades = habKnight, spMax = spKnight, pocion = pocion, farmarPorConta = true),
        PlanDeFarmeo.Integrante("Redingo", cruzado, "Crusader", bCruzado, eqCruzado, tanque = true, habilidades = habCruzado, spMax = spCruzado, pocion = pocion, farmarPorConta = true),
    ).sortedByDescending { it.lider }
    private fun grupo(l: List<PlanDeFarmeo.Integrante>) = l.map { i ->
        CazaEnGrupo.Miembro(i.nombre, i.yo, tanque = i.tanque, ataca = !i.apoyo, habilidades = i.habilidades, spMax = i.spMax)
    }

    @Test
    fun `la lista de cada uno son las piezas de su build que no tiene y caen de monstruos`() {
        val l = integrantes()
        assertEquals(listOf(2402), PlanDeFarmeo.piezas(l.first { it.nombre == "KnightSkuner" }, d).map { it.itemId })
        assertEquals(setOf(2217, 2326), PlanDeFarmeo.piezas(l.first { it.nombre == "SarenixX" }, d).map { it.itemId }.toSet())
        // Con las Sandálias[1] ya en la mochila, no están en su lista.
        val conSandalias = l.first { it.nombre == "KnightSkuner" }.copy(mochila = eqKnight + pieza(9, 2402, 0L))
        assertTrue(PlanDeFarmeo.piezas(conSandalias, d).isEmpty())
        assertEquals("%.1f h".format(1.5), PlanDeFarmeo.cada(1 / 1.5))
        assertEquals("40 min", PlanDeFarmeo.cada(1.5))
    }

    @Test
    fun `en grupo van todos juntos y cazan solo a los monstruos de las piezas`() {
        val l = integrantes()
        val s = assertNotNull(PlanDeFarmeo.elegir(l, grupo(l), PlanDeFarmeo.Modo.GRUPO, botinComun = true, nivelMin = 70, datos = d, catalogo = null, expRepartida = true))
        println("En grupo: " + s.texto(d) + " · ${"%.2f".format(s.piezasHora)} por hora · ${s.riesgo}")
        assertEquals(PlanDeFarmeo.Modo.GRUPO, s.modo)
        assertTrue(s.farmean.isEmpty())
        assertTrue(s.riesgo.orden <= Riesgo.POCIONES.orden)
        assertTrue(s.piezasHora >= PlanDeFarmeo.MINIMO_PIEZAS_HORA)
        // No ignora a ninguno que suelte una pieza de la lista, y sí a los demás.
        val piezas = setOf(2402, 2217, 2326)
        val enMapa = PlanDeFarmeo.monstruos(s.mapa, d, null)
        assertTrue(s.ignorar.none { mob -> piezas.any { PlanDeFarmeo.chance(mob, it, d) > 0 } })
        assertTrue(enMapa.filter { it !in s.ignorar }.all { mob -> piezas.any { PlanDeFarmeo.chance(mob, it, d) > 0 } })
        assertTrue(PlanDeFarmeo.chance(s.objetivo, 2402, d) > 0 || PlanDeFarmeo.chance(s.objetivo, 2217, d) > 0 || PlanDeFarmeo.chance(s.objetivo, 2326, d) > 0)
        // En bolsa común cada pieza le toca a uno de los tres por turnos: 1/3 a cada uno, pegue lo que pegue (v1.375: recogen todos). Con «Quien
        // recoge, gana» es de quien más daño le hizo al monstruo (v1.371): entre los dos que pegan se la llevan toda, más el que más pega, y el
        // Sacerdote (no mata), nada.
        val q = PlanDeFarmeo.juntos(s.mapa, l, l.associate { it.nombre to PlanDeFarmeo.piezas(it, d) }, grupo(l), false, d, null, true, 1.0)!!
        assertTrue(q.aportes.none { it.pieza.quien == "SarenixX" })
        fun porHora(x: PlanDeFarmeo.Salida, quien: String) = x.aportes.filter { it.pieza.quien == quien }.sumOf { it.porHora }
        assertTrue(porHora(s, "KnightSkuner") > 0, "Los dos que pegan buscan algo en ${s.mapa}")
        assertEquals(porHora(s, "KnightSkuner"), porHora(s, "Redingo"), 1e-9)
        assertEquals((porHora(s, "KnightSkuner") + porHora(s, "Redingo")) * 3 / 2, porHora(q, "KnightSkuner") + porHora(q, "Redingo"), 1e-9)
        assertTrue(porHora(q, "KnightSkuner") > porHora(q, "Redingo"))
    }

    @Test
    fun `solo farmea el que aguanta, el lider nunca y el Sacerdote va con el lider`() {
        val l = integrantes()
        val s = assertNotNull(PlanDeFarmeo.enSuZona("mjolnir_01", l, l.associate { it.nombre to PlanDeFarmeo.piezas(it, d) }, grupo(l), d, null, true, 1.0))
        println("Cada uno en su zona: " + s.texto(d) + " · ${"%.2f".format(s.piezasHora)} por hora · ${s.riesgo}")
        assertEquals(PlanDeFarmeo.Modo.SOLO, s.modo)
        assertEquals(setOf("Redingo"), s.farmean)
        assertEquals(mapOf("SarenixX" to "KnightSkuner"), s.acompanan)
        assertTrue(s.aportes.any { it.pieza.quien == "Redingo" && it.pieza.itemId == 2402 })
        // El líder (con el Sacerdote) también saca las suyas en su parte del mapa.
        assertTrue(s.aportes.any { it.pieza.quien == "KnightSkuner" })
        assertTrue(s.aportes.none { it.pieza.quien == "SarenixX" })
        // Sin «Farmar» en su bot (el servidor no lo ofrece), nadie se separa.
        val sinFarmar = l.map { it.copy(farmarPorConta = false) }
        assertNull(PlanDeFarmeo.enSuZona("mjolnir_01", sinFarmar, sinFarmar.associate { it.nombre to PlanDeFarmeo.piezas(it, d) }, grupo(sinFarmar), d, null, true, 1.0))
        // Y con «solo» elegido, donde nadie puede farmear solo la salida es en grupo.
        val e = assertNotNull(PlanDeFarmeo.elegir(sinFarmar, grupo(sinFarmar), PlanDeFarmeo.Modo.SOLO, true, 70, d, null, true))
        assertEquals(PlanDeFarmeo.Modo.GRUPO, e.modo)
    }

    @Test
    fun `si el Sacerdote es el lider se queda con el el tanque`() {
        val l = integrantes(liderSacerdote = true)
        assertEquals("SarenixX", l.first().nombre)
        val s = assertNotNull(PlanDeFarmeo.enSuZona("mjolnir_01", l, l.associate { it.nombre to PlanDeFarmeo.piezas(it, d) }, grupo(l), d, null, true, 1.0))
        assertEquals(setOf("KnightSkuner"), s.farmean)
        assertEquals(mapOf("Redingo" to "SarenixX"), s.acompanan)
        assertFalse("SarenixX" in s.farmean || "Redingo" in s.farmean)
    }

    @Test
    fun `el modo de cada bot, el tope del dia y lo que manda el servidor`() {
        val s = PlanDeFarmeo.Salida("mjolnir_01", PlanDeFarmeo.Modo.SOLO, emptyList(), setOf("Redingo"), mapOf("SarenixX" to "KnightSkuner"), emptyList(), 100.0, Riesgo.SEGURO, 1)
        assertEquals("farmar", PlanDeFarmeo.modoDe("redingo ", s, liderEnElMapa = true))
        assertEquals("seguir", PlanDeFarmeo.modoDe("Redingo", s, liderEnElMapa = false)) // todavía viajando: con el líder
        assertEquals("seguir", PlanDeFarmeo.modoDe("SarenixX", s, liderEnElMapa = true))
        assertEquals("seguir", PlanDeFarmeo.modoDe("Redingo", s.copy(modo = PlanDeFarmeo.Modo.GRUPO), liderEnElMapa = true))
        assertEquals("seguir", PlanDeFarmeo.modoDe("Redingo", null, liderEnElMapa = true))

        val c = JSONObject("""{"cacar":true,"especiesVetadas":[1002]}""")
        assertEquals("seguir", EditarConfig.modoNoGrupoDe(c))
        val f = EditarConfig.modoNoGrupo(c, true)
        assertEquals("farmar", EditarConfig.modoNoGrupoDe(f))
        assertFalse(c.has("modoNoGrupo")) // la copia, no la original
        assertEquals(listOf("en el grupo: tiene seguir y se pidió farmar"), ConfigDeRol.diferencias(c, f))
        assertFalse(ConfigDeRol.distinta(c, EditarConfig.modoNoGrupo(c, false)))

        val conFarmar = assertNotNull(EstadoBot.leer("""{"v":1,"tipo":"status","ligado":true,"capacidades":{"farmarPorConta":true,"limites":{"pocoesPorLista":6}}}"""))
        assertEquals(true, conFarmar.farmarPorConta)
        assertEquals(6, conFarmar.limites!!["pocoesPorLista"])
        assertNull(assertNotNull(EstadoBot.leer("""{"v":1,"tipo":"status","ligado":true,"capacidades":{"limites":{}}}""")).farmarPorConta)
    }
}
