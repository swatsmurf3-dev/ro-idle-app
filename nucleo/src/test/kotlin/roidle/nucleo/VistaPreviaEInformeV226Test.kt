package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.226: «Farmear el equipo» se ve antes de encenderlo (a dónde saldría, qué busca cada uno y cada cuánto le cae, y cuánta EXP cuesta) y
 * cada salida deja un informe (lo que cayó y a quién, lo que se puso, las cartas encajadas, la EXP y el zeny). El grupo, el del estudio
 * (FARMEO_DE_EQUIPO.md) y PlanDeFarmeoTest: KnightSkuner, Redingo (el tanque) y SarenixX (Sacerdote) a nivel 70.
 */
class VistaPreviaEInformeV226Test {
    private val d = DatosDelJuego.delRecurso()
    private val pocion = Pociones.de(listOf(504, 503, 505), d)

    private fun pieza(i: Int, id: Int, donde: Long, cartas: List<Int> = emptyList()) = EnMochila(i, id, if (donde == 2L) 4 else 5, 1, donde, 4, cartas)
    private fun build(id: String, clase: String, vararg piezas: Pair<RanuraDeBuild, Int>) = Build(id, id, listOf(clase), "", emptyList(), emptyList(),
        equipoCompleto = listOf(EquipoDeFase("prueba", 60, 80, piezas.map { (r, item) -> PiezaDeBuild(r, item, emptyList(), "") }, emptyList())))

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

    private fun integrantes() = listOf(
        PlanDeFarmeo.Integrante("KnightSkuner", knight, "Knight", bKnight, eqKnight, lider = true, habilidades = habKnight, spMax = spKnight, pocion = pocion, farmarPorConta = true),
        PlanDeFarmeo.Integrante("SarenixX", sac, "Priest", bSac, eqSac, apoyo = true, pocion = pocion, farmarPorConta = true),
        PlanDeFarmeo.Integrante("Redingo", cruzado, "Crusader", bCruzado, eqCruzado, tanque = true, habilidades = habCruzado, spMax = spCruzado, pocion = pocion, farmarPorConta = true),
    )
    private fun grupo(l: List<PlanDeFarmeo.Integrante>) = l.map { i ->
        CazaEnGrupo.Miembro(i.nombre, i.yo, tanque = i.tanque, ataca = !i.apoyo, habilidades = i.habilidades, spMax = i.spMax)
    }

    @Test fun `la salida dice cuanta EXP da a cada uno mientras dura`() {
        val l = integrantes()
        val g = grupo(l)
        // En grupo: la del grupo cazando solo a los monstruos de las piezas, la misma cuenta que el mapa del grupo con ese filtro.
        val s = assertNotNull(PlanDeFarmeo.elegir(l, g, PlanDeFarmeo.Modo.GRUPO, botinComun = true, nivelMin = 70, datos = d, catalogo = null, expRepartida = true))
        val r = assertNotNull(CazaEnGrupo.rendimiento(s.mapa, g, d, null, true, 1.0, s.ignorar.toSet()))
        assertEquals(r.expHora, s.expHora)
        assertEquals(setOf("KnightSkuner", "SarenixX", "Redingo"), s.expHora.keys)
        assertEquals(r.expHora.values.sum(), s.expHoraGrupo, 1e-6)
        assertTrue(s.expHoraGrupo > 0)
        // Cada uno en su zona (v1.228): Redingo caza solo a los monstruos de sus piezas, y la EXP es la del juego: lo de todos va a un
        // fondo (lo suyo y lo del grupo del líder sin su bono de 2) y cada uno se lleva la misma parte, con el bono de los 3.
        val z = assertNotNull(PlanDeFarmeo.enSuZona("mjolnir_01", l, l.associate { it.nombre to PlanDeFarmeo.piezas(it, d) }, g, d, null, true, 1.0))
        assertEquals(setOf("Redingo"), z.farmean)
        val solo = assertNotNull(MotorDeCaza.rendimiento("mjolnir_01", cruzado, d, null, z.ignorarDe.getValue("Redingo").toSet(), pocion, 1.0, null, habCruzado, spCruzado))
        val conElLider = assertNotNull(CazaEnGrupo.rendimiento("mjolnir_01", g.filter { it.nombre != "Redingo" }, d, null, true, 1.0, emptySet()))
        val fondo = solo.expHora + conElLider.expHora.values.sum() / (1 + CazaEnGrupo.bonoDe(2) / 100.0)
        for (n in listOf("KnightSkuner", "SarenixX", "Redingo")) assertEquals(fondo / 3 * (1 + CazaEnGrupo.bonoDe(3) / 100.0), z.expHora.getValue(n), 1e-6)
        assertEquals(setOf("KnightSkuner", "SarenixX", "Redingo"), z.expHora.keys)
    }

    @Test fun `la vista previa dice a donde saldria, cada cuanto cae cada pieza y cuanta EXP cuesta`() {
        val l = integrantes()
        val s = assertNotNull(PlanDeFarmeo.elegir(l, grupo(l), PlanDeFarmeo.Modo.GRUPO, true, 70, d, null, true))
        val ahora = s.expHoraGrupo * 2
        val t = PlanDeFarmeo.vistaPrevia(s, "", ahora, 60, d)
        println(t)
        assertTrue(t.startsWith("Si lo enciendes, saldría a ${d.mapas[s.mapa]?.nombre ?: s.mapa} · en grupo · "), t)
        // Qué busca cada uno y cada cuánto le cae.
        for (a in s.aportes) assertTrue("${a.pieza.nombre} (una cada ${PlanDeFarmeo.cada(a.porHora)})" in t, a.pieza.nombre)
        assertTrue("≈ ${"%.2f".format(s.piezasHora)} piezas por hora entre todos (≈ ${"%.1f".format(s.piezasHora)} por día con 1 h al día)" in t, t)
        // Lo que cuesta: la EXP del grupo mientras dura frente a la de ahora.
        assertTrue("la EXP del grupo, ≈ ${PlanDeFarmeo.compacto(s.expHoraGrupo)} por hora mientras dura (cazando como ahora, ≈ " +
            "${PlanDeFarmeo.compacto(ahora)}: 50 % menos)" in t, t)
        // Con 2 h al día, el doble por día; sin saber la de ahora, solo la de la salida.
        assertTrue("(≈ ${"%.1f".format(s.piezasHora * 2)} por día con 2 h al día)" in PlanDeFarmeo.vistaPrevia(s, "", null, 120, d))
        assertTrue(PlanDeFarmeo.vistaPrevia(s, "", null, 30, d).endsWith("por día con 30 min al día) · la EXP del grupo, ≈ ${PlanDeFarmeo.compacto(s.expHoraGrupo)} por hora mientras dura."))
        // Sin salida, por qué.
        val nada = l.map { it.copy(mochila = it.mochila + pieza(9, 2402, 0L) + pieza(10, 2217, 0L) + pieza(11, 2326, 0L)) }
        assertNull(PlanDeFarmeo.elegir(nada, grupo(nada), PlanDeFarmeo.Modo.GRUPO, true, 70, d, null, true))
        assertEquals("Si lo enciendes, no saldría: " + PlanDeFarmeo.sinSalida(nada, d), PlanDeFarmeo.vistaPrevia(null, PlanDeFarmeo.sinSalida(nada, d), null, 60, d))
        assertEquals("1,24 M", PlanDeFarmeo.compacto(1_240_000.0))
        assertEquals("980 k", PlanDeFarmeo.compacto(980_000.0))
        assertEquals("−12 k", PlanDeFarmeo.compacto(-12_000.0))
        assertEquals("1,5 k", PlanDeFarmeo.compacto(1_500.0))
    }

    @Test fun `el informe dice lo que cayo y a quien, lo que se puso, las cartas encajadas, la EXP y el zeny`() {
        val sandalias = PlanDeFarmeo.Pieza("KnightSkuner", 2402, "Sandálias [1]")
        val solideo = PlanDeFarmeo.Pieza("SarenixX", 2217, "Solidéu [1]")
        val manto = PlanDeFarmeo.Pieza("SarenixX", 2326, "Manto Sagrado [1]")
        val antes = listOf(
            PlanDeFarmeo.Foto("KnightSkuner", 1_000_000.0, 50_000, eqKnight),
            PlanDeFarmeo.Foto("SarenixX", 500_000.0, 20_000, eqSac),
            PlanDeFarmeo.Foto("Redingo", 800_000.0, 30_000, eqCruzado))
        // KnightSkuner se puso las Sandálias [1] que cayeron y les encajó la Carta Matyr; el Manto Sagrado [1] (en bolsa común) le tocó a
        // Redingo; el Solidéu [1] no cayó.
        val despues = listOf(
            PlanDeFarmeo.Foto("KnightSkuner", 1_900_000.0, 62_000, eqKnight + pieza(9, 2402, 0x40L, listOf(4097, 0))),
            PlanDeFarmeo.Foto("SarenixX", 800_000.0, 21_000, eqSac),
            PlanDeFarmeo.Foto("Redingo", 1_300_000.0, 25_000, eqCruzado + pieza(9, 2326, 0L)))
        val i = PlanDeFarmeo.informe("mjolnir_01", listOf(sandalias, solideo, manto, sandalias), antes, despues, 70, 60, 3_000_000.0)
        assertEquals(listOf(PlanDeFarmeo.Cayo(sandalias, "KnightSkuner", true), PlanDeFarmeo.Cayo(manto, "Redingo", false)), i.cayeron)
        assertEquals(listOf(solideo), i.faltaron)
        assertEquals(listOf(Triple("KnightSkuner", 4097, 2402)), i.encajadas)
        assertEquals(1_700_000.0, i.exp, 1e-6)
        assertEquals(8_000L, i.zeny)
        val t = i.texto(d)
        println(t)
        assertEquals("${d.mapas["mjolnir_01"]?.nombre} (60 min en el mapa, 70 min desde que salió): cayó Sandálias [1] para KnightSkuner (ya puesta), " +
            "Manto Sagrado [1] (la buscaba SarenixX y le tocó a Redingo) · siguen faltando Solidéu [1] (SarenixX) · encajó " +
            "${d.objeto(4097)?.nombre} en ${EquipoDeBuild.nombreConRanuras(d.objeto(2402), 2402)} (KnightSkuner) · EXP del grupo: +1,70 M " +
            "(cazando como antes de salir, ≈ +3,50 M: 1,80 M menos) · zeny: +8.000.", t)
        // Una carta que ya estaba encajada no cuenta; una pieza que ya tenía, tampoco.
        val igual = PlanDeFarmeo.informe("mjolnir_01", listOf(sandalias), despues, despues, 30, 30, null)
        assertTrue(igual.cayeron.isEmpty() && igual.encajadas.isEmpty())
        assertEquals(listOf(sandalias), igual.faltaron)
        assertTrue(igual.texto(d).contains(": no cayó ninguna de las piezas que buscaba · EXP del grupo: +0 · zeny: +0."), igual.texto(d))
        // Si le tocó a quien la buscaba, va primero: dos que buscan la misma y una cae a uno de ellos.
        val otra = PlanDeFarmeo.Pieza("Redingo", 2402, "Sandálias [1]")
        val una = PlanDeFarmeo.informe("mjolnir_01", listOf(sandalias, otra), antes,
            antes.map { if (it.quien == "Redingo") it.copy(mochila = it.mochila + pieza(9, 2402, 0L)) else it }, 30, 30, null)
        assertEquals(listOf(PlanDeFarmeo.Cayo(otra, "Redingo", false)), una.cayeron)
        assertEquals(listOf(sandalias), una.faltaron)
        // Sin zeny de alguno, se suma lo de los demás; sin ninguno, no se dice.
        assertNull(PlanDeFarmeo.informe("mjolnir_01", emptyList(), antes.map { it.copy(zeny = null) }, despues, 10, 10, null).zeny)
    }

    @Test fun `el informe no cuenta a quien entro a mitad ni una mochila sin leer, y lo puesto es lo que se puso de mas`() {
        val sandalias = PlanDeFarmeo.Pieza("KnightSkuner", 2402, "Sandálias [1]")
        val manto = PlanDeFarmeo.Pieza("SarenixX", 2326, "Manto Sagrado [1]")
        val antes = listOf(PlanDeFarmeo.Foto("KnightSkuner", 1_000.0, 50_000, eqKnight), PlanDeFarmeo.Foto("SarenixX", 500.0, 20_000, eqSac))
        // Redingo entró a mitad de la salida con un Manto Sagrado [1] que ya tenía: no cayó. SarenixX reconectó y su mochila todavía no
        // llegó (vacía): ni perdió lo que llevaba ni cuenta su EXP de antes de reconectar (el juego la pone en 0) como ganada.
        val despues = listOf(
            PlanDeFarmeo.Foto("KnightSkuner", 3_000.0, 51_000, eqKnight),
            PlanDeFarmeo.Foto("SarenixX", 100.0, null, emptyList()),
            PlanDeFarmeo.Foto("Redingo", 9_000.0, 30_000, eqCruzado + pieza(9, 2326, 0L, listOf(4097))))
        val i = PlanDeFarmeo.informe("mjolnir_01", listOf(sandalias, manto), antes, despues, 30, 30, null)
        assertTrue(i.cayeron.isEmpty() && i.encajadas.isEmpty(), i.toString())
        assertEquals(listOf(sandalias, manto), i.faltaron)
        assertEquals(2_000.0, i.exp, 1e-6)
        assertEquals(1_000L, i.zeny)
        // Un accesorio repetido: ya llevaba un Rosario y cae el segundo, que queda en la mochila: no está puesto.
        val rosario = PlanDeFarmeo.Pieza("SarenixX", 2626, "Rosário")
        val conUno = listOf(PlanDeFarmeo.Foto("SarenixX", 0.0, 0, eqSac + pieza(5, 2626, 0x08L)))
        val enLaMochila = PlanDeFarmeo.informe("mjolnir_01", listOf(rosario), conUno,
            listOf(conUno[0].copy(mochila = conUno[0].mochila + pieza(6, 2626, 0L))), 30, 30, null)
        assertEquals(listOf(PlanDeFarmeo.Cayo(rosario, "SarenixX", false)), enLaMochila.cayeron)
        val puesto = PlanDeFarmeo.informe("mjolnir_01", listOf(rosario), conUno,
            listOf(conUno[0].copy(mochila = conUno[0].mochila + pieza(6, 2626, 0x80L))), 30, 30, null)
        assertEquals(listOf(PlanDeFarmeo.Cayo(rosario, "SarenixX", true)), puesto.cayeron)
    }
}
