package roidle.nucleo

import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Lo que un teléfono le cuenta al otro de sus cuentas (v1.385): que llegue igual, que no se repita lo que ya sabe y que no salga nada de más. */
class CuentaCompartidaV385Test {
    private val numeros = CuentaCompartida.Numeros(lugar = 1, clase = 4011, nivel = 92, hpMax = 8123, atributos = Atributos(1, 90, 30, 9, 99, 20),
        parametros = mapOf("Nivel de clase" to 55L, "SP máximo" to 640L, "STR extra" to 12L, "Zeny" to 1_234_567_890_123L), estados = mapOf(622 to 1, 13 to 2),
        conElGrupo = true, soloApoyo = true, build = "arquero-1", farmarPorConta = true, medidos = mapOf(46 to 0.87, 0 to 1.12),
        pesoLibre = 12_345L, botin = BonosDeBotin(1.35, 1.5, "Goma de Mascar +100 %", true), expGanada = 123_456_789.5, enSuPlaza = true, expHora = 9_876_543.0)
    private val flechas = SkillDelBot(46, "AC_DOUBLE", "Doble Strafe", 10, true, suporte = "manter", alGrupo = true, soloGrupo = true, armas = listOf("Bow", "Knife"),
        soloContra = "morto-vivo", opcional = "x", comboPide = listOf("A", "B"), pideEstado = "sigilo", cancion = true, eligeDestinatario = true, armaNoSirve = true,
        opcionDeCosto = "o", campoDelSabio = "agua", sigilo = true, sp = 12)
    private val arco = EnMochila(7, 1718, 5, 1, 34L, 9, listOf(4035, 4035), listOf(Runa(3, 12, 2), Runa(5, -4, 4)), danada = true, protegidaDelNpc = true)
    private val pase = EstadoDelPase(12, 50, 340, 1000, listOf(
        MisionDelPase("d1", "Derrota 200 Marina", 1141, 200, 35, concluida = false, paga = false, semanal = false, cazarPuede = true, cazarMotivo = ""),
        MisionDelPase("s1", "Junta 5 cartas", null, 5, 5, concluida = true, paga = true, semanal = true, cazarPuede = null, cazarMotivo = "")),
        premiosListos = 2, diarias = 1 to 4, semanales = null)
    private val cartas = CuentaCompartida.CartasPedidas(mapOf(4035 to CartasDeBuild.Una(4035, CartasDeBuild.Etapa.DESPUES, 1718, 2, 1, deArma = true, en = 99L)), setOf(4001, 4035))
    private val toda = CuentaCompartida("Lola Flechas", numeros, listOf(flechas), """{"potions":{"hp":[501]},"evitar":[1002]}""", listOf(arco, EnMochila(8, 501, 0, 40, 0, 0)),
        listOf(AlbumDeCartas.Bono("danoRaca:Brute", 2.5, 3), AlbumDeCartas.Bono("hp", 100.0)),
        listOf(CuentaCompartida.CazaPedida("hist-12", CuentaCompartida.CazaPedida.Que.HISTORIA, "La última vela", Objetivo("o1", "Derrota Zombi", 3, 40, "pay_dun00", "Cueva de Payon", null, 1015)),
            CuentaCompartida.CazaPedida("jr-1", CuentaCompartida.CazaPedida.Que.PRUEBA, "Prueba", Objetivo("", "", null, null, null, null, 909, null))),
        pase, cartas, listOf(PlanDeFarmeo.Pieza("Lola Flechas", 2701, "Orleans's Glove", "para tu build", 4.25), PlanDeFarmeo.Pieza("Lola Flechas", 1, "x")))

    /** Como viaja: escrito como texto y leído otra vez. */
    private fun viaja(o: JSONObject) = JSONObject(o.toString())
    private fun Compartido.cuenta(l: List<CuentaCompartida>, a: Compartido) = l.let { cambios(it) }.map { viaja(it) }.also { ms -> ms.forEach { a.recibir(it) } }

    @Test fun `una cuenta llega entera al otro telefono`() {
        val aqui = Compartido(); val alla = Compartido()
        aqui.cuenta(listOf(toda), alla)
        val c = alla.alla.single()
        assertEquals("Lola Flechas", c.nombre)
        assertEquals(numeros, c.numeros)
        assertEquals(listOf(flechas), c.habilidades)
        assertEquals(toda.config, c.config)
        assertEquals(toda.mochila, c.mochila)
        assertEquals(toda.album, c.album)
        assertEquals(toda.cazas, c.cazas)
        assertEquals(pase, c.pase)
        assertEquals(cartas, c.cartas)
        assertEquals(toda.piezas, c.piezas)
        assertTrue(c.pideAlgo)
    }

    @Test fun `lo que no se sabe o no se hace llega como eso`() {
        val aqui = Compartido(); val alla = Compartido()
        val poca = CuentaCompartida("Nuevo", CuentaCompartida.Numeros(0, null, 1, 0, Atributos(1, 1, 1, 1, 1, 1), conElGrupo = false))
        aqui.cuenta(listOf(poca), alla)
        val c = alla.alla.single()
        assertEquals(poca.numeros, c.numeros)
        assertNull(c.pase); assertNull(c.cartas); assertNull(c.piezas)
        assertFalse(c.pideAlgo)
        // Lo farmea pero no le falta nada: no es lo mismo que no farmearlo.
        aqui.cuenta(listOf(CuentaCompartida("Nuevo", poca.numeros, piezas = emptyList(), cartas = CuentaCompartida.CartasPedidas())), alla)
        assertEquals(emptyList(), alla.alla.single().piezas)
        assertNull(assertNotNull(alla.alla.single().cartas).album)
        // Y al apagarlo, se quita.
        aqui.cuenta(listOf(poca), alla)
        assertNull(alla.alla.single().piezas); assertNull(alla.alla.single().cartas)
    }

    @Test fun `solo viaja lo que cambio`() {
        val aqui = Compartido(); val alla = Compartido()
        assertEquals(2, aqui.cuenta(listOf(toda), alla).size)
        assertEquals(emptyList(), aqui.cambios(listOf(toda)))
        // Los mismos datos en objetos nuevos tampoco viajan.
        val igual = CuentaCompartida(toda.nombre, numeros.copy(), toda.habilidades.toList(), String(toda.config.toCharArray()), toda.mochila.map { it.copy() }, toda.album.toList(),
            toda.cazas.toList(), pase.copy(), CuentaCompartida.CartasPedidas(cartas.equipo.toMap(), cartas.album?.toSet()), toda.piezas?.toList())
        assertEquals(emptyList(), aqui.cambios(listOf(igual)))
        val m = aqui.cuenta(listOf(CuentaCompartida(toda.nombre, numeros.copy(nivel = 93), toda.habilidades, toda.config, toda.mochila, toda.album, toda.cazas, pase, cartas, toda.piezas)), alla).single()
        assertEquals(setOf("n"), m.getJSONObject("s").keys().asSequence().toSet())
        val c = alla.alla.single()
        assertEquals(93, c.numeros.nivel)
        assertEquals(toda.mochila, c.mochila)
        assertEquals(pase, c.pase)
    }

    @Test fun `al enlazarse otra vez se cuenta todo de nuevo`() {
        val aqui = Compartido()
        aqui.cambios(listOf(toda)); aqui.cambio(DecisionCompartida("x"))
        aqui.deNuevo()
        val alla = Compartido()
        aqui.cuenta(listOf(toda), alla)
        assertEquals(toda.mochila, alla.alla.single().mochila)
        assertNotNull(aqui.cambio(DecisionCompartida("x")))
        assertNull(aqui.cambio(DecisionCompartida("x")))
        // El otro se reinició y se presenta de nuevo sin que aquí se notara el corte: también se le cuenta todo.
        assertEquals(emptyList(), aqui.cambios(listOf(toda)))
        aqui.recibir(viaja(Compartido().saludo("1.385")))
        assertTrue(aqui.seEntienden)
        assertEquals(2, aqui.cambios(listOf(toda)).size)
    }

    @Test fun `la que se quita de un telefono se quita en el otro, y van en su orden`() {
        val aqui = Compartido(); val alla = Compartido()
        fun de(n: String, lugar: Int) = CuentaCompartida(n, numeros.copy(lugar = lugar))
        aqui.cuenta(listOf(de("Segunda", 1), de("Primera", 0)), alla)
        assertEquals(listOf("Primera", "Segunda"), alla.alla.map { it.nombre })
        aqui.cuenta(listOf(de("Segunda", 0)), alla)
        assertEquals(listOf("Segunda"), alla.alla.map { it.nombre })
        // Si vuelve, se cuenta entera (no solo lo que cambió desde antes de irse).
        aqui.cuenta(listOf(de("Segunda", 0), de("Primera", 1)), alla)
        assertEquals(listOf("Segunda", "Primera"), alla.alla.map { it.nombre })
        aqui.cuenta(emptyList(), alla)
        assertEquals(emptyList(), alla.alla)
    }

    @Test fun `lo que decidio el que lleva el grupo llega igual`() {
        val d = DecisionCompartida("Equipo: Guante de Orleans", setOf("Lola", "Beto"), "pay_dun03", setOf("Lola"), mapOf("Lola" to listOf(1002, 1015), "Beto" to emptyList()),
            "pay_dun03", BonoDeDrop.Contados(setOf("lola"), setOf("beto")),
            mapOf("lola" to DecisorDeRoles.Asignacion(Rol.TANQUE, "aguanta más", null), "beto" to DecisorDeRoles.Asignacion(Rol.APOYO, "cura", 1234)), porSuCuenta = true,
            mision = "caca-esqueletos", misionDe = "Lola", conObjetivo = true)
        assertEquals(d, DecisionCompartida.de(viaja(d.aJson())))
        assertEquals(DecisionCompartida(), DecisionCompartida.de(viaja(DecisionCompartida().aJson())))
        val aqui = Compartido()
        assertTrue(aqui.recibir(viaja(d.aJson())))
        assertEquals(d, aqui.suDecision)
        assertFalse(aqui.recibir(viaja(d.aJson())), "la misma no cambia nada")
    }

    @Test fun `con otra version del contrato no se entienden`() {
        val aqui = Compartido()
        assertFalse(aqui.seEntienden)
        aqui.recibir(viaja(Compartido().saludo("1.385")))
        assertTrue(aqui.seEntienden); assertEquals("1.385", aqui.suVersion)
        aqui.deNuevo()
        assertFalse(aqui.seEntienden)
        aqui.recibir(JSONObject("""{"t":"hola","c":${CuentaCompartida.CONTRATO + 1},"v":"9.9"}"""))
        assertFalse(aqui.seEntienden)
    }

    @Test fun `lo que no se entiende se deja pasar`() {
        val aqui = Compartido()
        for (t in listOf("""{}""", """{"t":"cuenta"}""", """{"t":"cuenta","q":"X"}""", """{"t":"cuenta","q":"X","s":{"m":[]}}""", """{"t":"cuentas"}""", """{"t":"algo nuevo","z":1}"""))
            assertFalse(aqui.recibir(JSONObject(t)), t)
        assertEquals(emptyList(), aqui.alla)
        // Una parte escrita de otra forma no tira a las demás.
        assertTrue(aqui.recibir(JSONObject("""{"t":"cuenta","q":"X","s":{"n":{"l":1,"nv":50},"m":"?","p":5,"q":[{"i":"a","q":"NUEVA"},7],"zz":1}}""")))
        val c = aqui.alla.single()
        assertEquals(50, c.numeros.nivel); assertEquals(emptyList(), c.mochila); assertNull(c.pase); assertEquals(emptyList(), c.cazas)
    }

    @Test fun `pocos datos cada vez`() {
        val aqui = Compartido()
        val grande = CuentaCompartida("Lola", numeros, List(60) { flechas.copy(id = it) }, toda.config, List(200) { arco.copy(indice = it) }, toda.album, toda.cazas, pase, cartas, toda.piezas)
        val primera = aqui.cambios(listOf(grande)).sumOf { it.toString().length }
        assertTrue(primera < 60_000, "todo: $primera")
        val despues = aqui.cambios(listOf(CuentaCompartida("Lola", numeros.copy(expGanada = 2.0), grande.habilidades, grande.config, grande.mochila, grande.album, grande.cazas, pase, cartas, grande.piezas)))
            .sumOf { it.toString().length }
        assertTrue(despues < 1_500, "sus números: $despues")
    }
}
