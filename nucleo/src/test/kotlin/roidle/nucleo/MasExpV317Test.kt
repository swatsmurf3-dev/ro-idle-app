package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * v1.317, más EXP con lo que ya tienes: las pociones de velocidad (calculadas con el motor, compradas y en la lista de buffs del bot), el
 * evento de EXP y los bonos de EXP por sus íconos, el cambio de las misiones del Pase de Batalla que no se pueden hacer, la semanal por
 * derrotas y los escalones del Codex al elegir mapa.
 */
class MasExpV317Test {
    @After fun limpiar() { HitosDelCodex.olvidarTodo() }

    private val d = DatosDelJuego.delRecurso()
    private val espada = d.objetos.first { it.equipo?.armaTipo == "2hSword" }.id
    private fun caballero(nivel: Int = 90, servidor: Map<String, Long> = emptyMap()) = Luchador.armar(nivel, Atributos(80, 50, 40, 10, 40, 10), 6000,
        servidor, listOf(EnMochila(1, espada, 5, 1, 0x02, 0)), d, "Knight", sumarEquipo = true)
    private val berserk = assertNotNull(PocionesDeVelocidad.de(657))
    private val despertar = assertNotNull(PocionesDeVelocidad.de(656))
    private val concentracion = assertNotNull(PocionesDeVelocidad.de(645))

    // ── Las pociones de velocidad ───────────────────────────────────────────────────────────────────

    @Test fun `la pocion puesta se lee de sus iconos y vale la mas fuerte`() {
        assertEquals(0, PocionesDeVelocidad.activa(emptySet()))
        assertEquals(100, PocionesDeVelocidad.activa(setOf(37)))
        assertEquals(200, PocionesDeVelocidad.activa(setOf(37, 39, 1904)))
        assertEquals(setOf(645, 656, 657), PocionesDeVelocidad.IDS)
    }

    @Test fun `cada pocion con su nivel y sus clases como en el motor del juego`() {
        assertEquals("Knight", PocionesDeVelocidad.claseDelMotor("Lord_Knight"))
        assertEquals("BardDancer", PocionesDeVelocidad.claseDelMotor("Bard"))
        assertEquals("StarGladiator", PocionesDeVelocidad.claseDelMotor("Star_Gladiator"))
        assertTrue(PocionesDeVelocidad.puede(berserk, 85, "Knight"))
        assertFalse(PocionesDeVelocidad.puede(berserk, 84, "Knight"))
        assertTrue(PocionesDeVelocidad.puede(berserk, 99, "Lord_Knight"))
        assertFalse(PocionesDeVelocidad.puede(berserk, 99, "Priest"))
        assertFalse(PocionesDeVelocidad.puede(despertar, 99, "Priest"))
        assertTrue(PocionesDeVelocidad.puede(concentracion, 1, "Priest"))
        assertFalse(PocionesDeVelocidad.puede(despertar, 39, "Knight"))
        assertTrue(PocionesDeVelocidad.puede(despertar, 40, "Hunter"))
        assertFalse(PocionesDeVelocidad.puede(berserk, 99, "Hunter"))
    }

    private fun cerca(esperado: Int, real: Int) = assertTrue(kotlin.math.abs(esperado - real) <= 1, "$real en vez de $esperado")

    @Test fun `la pocion se suma con la Rapidez como en el motor del juego`() {
        val yo = caballero()
        val base = yo.amotionMs
        assertEquals(1000, yo.tasaDelRetraso)
        // La Poción Berserk resta 200 milésimas: el golpe tarda un 20 % menos.
        val con = PocionesDeVelocidad.con(yo, berserk)
        assertEquals(base * 800 / 1000, con.amotionMs)
        assertEquals(800, con.tasaDelRetraso)
        // Con la Rapidez (−300) encima, la suma es 500: la mitad del golpe, y no 0,8 × 0,7.
        val rapidez = mapOf(Maestrias.RAPIDEZ_DOS_MANOS to 10)
        val usa = setOf(Maestrias.RAPIDEZ_DOS_MANOS)
        cerca(base / 2, Maestrias.aplicar(con, rapidez, usa).amotionMs)
        // Una más débil encima no suma; sin la poción, el golpe de antes.
        assertSame(con, PocionesDeVelocidad.con(con, concentracion))
        cerca(base, PocionesDeVelocidad.sin(con).amotionMs)
        assertEquals(0, PocionesDeVelocidad.sin(con).pocionVelocidad)
    }

    @Test fun `con la velocidad del servidor la pocion ya viene en el golpe`() {
        // Estimado: la app le pone la poción.
        val estimado = PocionesDeVelocidad.aplicar(caballero(), setOf(39))
        assertEquals(caballero().amotionMs * 800 / 1000, estimado.amotionMs)
        assertEquals(200, estimado.pocionVelocidad)
        // Del servidor: el golpe tal cual, solo se anota la poción para sumar bien la Rapidez.
        val servidor = caballero(servidor = mapOf("ASPD" to 500L, "ATK" to 300L, "HIT" to 150L))
        val conPocion = PocionesDeVelocidad.aplicar(servidor, setOf(39))
        assertEquals(500, conPocion.amotionMs)
        assertEquals(200, conPocion.pocionVelocidad)
        assertSame(servidor, PocionesDeVelocidad.aplicar(servidor, emptySet()))
        // La poción no hace creer que ya trae la Rapidez: se suma encima (800 − 300 = 500 de 800).
        val rapidez = mapOf(Maestrias.RAPIDEZ_DOS_MANOS to 10)
        assertEquals(312, Maestrias.aplicar(conPocion, rapidez, setOf(Maestrias.RAPIDEZ_DOS_MANOS)).amotionMs)
    }

    /** Una caza donde la EXP va con los golpes por segundo (la de quien pega con armas). */
    private fun caza(yo: Luchador, base: Luchador = PocionesDeVelocidad.sin(yo), magia: Boolean = false): Rendimiento {
        val exp = if (magia) 100_000.0 else 100_000.0 * base.intervaloSeg / yo.intervaloSeg
        return Rendimiento("prt_fild08", abatesHora = exp / 100, segPorAbate = 36.0, expHora = exp, expClaseHora = exp / 2,
            zenyBrutoHora = 5_000.0, pocionesHora = 0.0, costoPocionesHora = 0.0, objetoHora = 0.0, riesgo = Riesgo.SEGURO,
            peleas = emptyList(), objetivos = 1, notas = emptyList())
    }

    private val precios = mapOf(645 to 800, 656 to 1_500, 657 to 3_000)

    @Test fun `se elige la que mas deja con el zeny a lo que vale en su plan`() {
        val yo = caballero()
        // Con su plan, 1 z vale 1 EXP: la Poción Berserk deja casi 29.000 EXP/h por 6.000 z/h. El golpe de un 20 % menos es un 29 % más
        // de golpes: el bono de velocidad del juego (100 milésimas) va en la misma suma (de 900 de 1.000 a 700 de 800).
        val e = assertNotNull(PocionesDeVelocidad.elegir(yo, 90, "Knight", { precios[it] }, 1.0) { caza(it) })
        assertEquals(657, e.pocion.id)
        assertEquals(100_000.0, e.expSin, 1.0)
        assertEquals(128_600.0, e.expCon, 300.0)
        assertEquals(6_000.0, e.zenyHora)
        assertEquals(28.6, e.rapidezPct, 0.5)
        // Con nivel 60 no puede la Berserk: la del Despertar.
        assertEquals(656, assertNotNull(PocionesDeVelocidad.elegir(yo, 60, "Knight", { precios[it] }, 1.0) { caza(it) }).pocion.id)
        // Ya con la Berserk puesta se compara sin ella: la misma.
        val puesta = PocionesDeVelocidad.con(yo, berserk)
        assertEquals(657, assertNotNull(PocionesDeVelocidad.elegir(puesta, 90, "Knight", { precios[it] }, 1.0) { caza(it) }).pocion.id)
    }

    @Test fun `no se compra si no vale la pena`() {
        val yo = caballero()
        // Sin plan, 1 z = 10 EXP: 28.600 EXP valen 2.860 z y la poción cuesta 6.000 z/h.
        assertNull(PocionesDeVelocidad.elegir(yo, 90, "Knight", { precios[it] }, null) { caza(it) })
        // Quien pega con magia no gana nada.
        assertNull(PocionesDeVelocidad.elegir(yo, 90, "Knight", { precios[it] }, 1.0) { caza(it, magia = true) })
        // Si la tienda no las vende, ninguna.
        assertNull(PocionesDeVelocidad.elegir(yo, 90, "Knight", { null }, 1.0) { caza(it) })
        // Sin la caza del mapa, ninguna.
        assertNull(PocionesDeVelocidad.elegir(yo, 90, "Knight", { precios[it] }, 1.0) { null })
    }

    private val eleccion = PocionesDeVelocidad.Eleccion(berserk, 100_000.0, 125_000.0, 6_000.0, 19_000.0, 25.0)
    private fun nombre(id: Int) = if (id == 657) "Poción Berserk" else "objeto $id"

    @Test fun `se compran para 4 horas con una parte del zeny que sobra`() {
        val c = assertNotNull(PocionesDeVelocidad.compra(eleccion, 3_000, 0, 1_000_000, 100_000, ::nombre))
        assertEquals(657, c.id)
        assertEquals(8, c.cantidad)
        assertEquals("Poción Berserk: ataca un 25% más rápido y gana 25.000 EXP/h (de 100.000 a 125.000) por 6.000 z/h", c.razon)
        assertEquals(8, assertNotNull(PocionesDeVelocidad.compra(eleccion, 3_000, 1, 1_000_000, 100_000, ::nombre)).cantidad)
        // Con 2 (1 hora) no se compra; con poco zeny libre, solo las que alcanzan con el 10 %, y menos de 2 no.
        assertNull(PocionesDeVelocidad.compra(eleccion, 3_000, 2, 1_000_000, 100_000, ::nombre))
        assertEquals(2, assertNotNull(PocionesDeVelocidad.compra(eleccion, 3_000, 0, 160_000, 100_000, ::nombre)).cantidad)
        assertNull(PocionesDeVelocidad.compra(eleccion, 3_000, 0, 150_000, 100_000, ::nombre))
        assertNull(PocionesDeVelocidad.compra(eleccion, 3_000, 0, 50_000, 100_000, ::nombre))
    }

    @Test fun `la pocion va a la lista de buffs de objeto del bot`() {
        val vacia = JSONObject().put("consumiveis", JSONObject())
        assertEquals(false to emptyList(), EditarConfig.buffsDeObjeto(vacia))
        val con = EditarConfig.conBuffDeObjeto(vacia, 657)
        assertEquals(true to listOf(657), EditarConfig.buffsDeObjeto(con))
        assertFalse(vacia.getJSONObject("consumiveis").has("buffs"))
        // Los demás quedan; si ya está y la lista encendida, nada cambia.
        val otra = JSONObject().put("consumiveis", JSONObject().put("buffs", JSONObject().put("ligado", false).put("itens", JSONArray(listOf(12000)))))
        assertEquals(true to listOf(12000, 657), EditarConfig.buffsDeObjeto(EditarConfig.conBuffDeObjeto(otra, 657)))
        assertSame(con, EditarConfig.conBuffDeObjeto(con, 657))
        // Con la lista llena (32), tal cual.
        val llena = JSONObject().put("consumiveis", JSONObject().put("buffs", JSONObject().put("ligado", true)
            .put("itens", JSONArray((1..EditarConfig.MAX_BUFFS_DE_OBJETO).map { 13000 + it }))))
        assertSame(llena, EditarConfig.conBuffDeObjeto(llena, 657))
    }

    // ── El evento de EXP ────────────────────────────────────────────────────────────────────────────

    @Test fun `el evento de EXP y los bonos por votos o de Twitch hacen cazar por EXP`() {
        for (icono in listOf(250, 1916, 1920)) assertTrue(BonosDelJuego.quiereExp(null, baseSirve = true, claseSirve = false, estados = setOf(icono)), "$icono")
        assertFalse(BonosDelJuego.quiereExp(null, baseSirve = true, claseSirve = true, estados = setOf(1904, 1905)))
        assertFalse(BonosDelJuego.quiereExp(emptyList(), baseSirve = false, claseSirve = false, estados = setOf(250)))
    }

    // ── El Pase de Batalla ──────────────────────────────────────────────────────────────────────────

    private fun mision(id: String, mob: Int, trocavel: Boolean = true, concluido: Boolean = false) =
        """{"id":"$id","texto":"Derrote 30 de $mob","mobId":$mob,"alvo":30,"progresso":0,"concluido":$concluido,"trocavel":$trocavel}"""

    private fun passe(diarias: String, semanais: String = "", troca: String = """{"precoZeny":50000,"pode":true}""") = JSONObject("""{"nivel":3,
        "niveis":50,"xpNoNivel":10,"xpPorNivel":100,"diarias":{"objetivos":[$diarias],"concluidas":0,"queContam":3},
        "semanais":{"objetivos":[$semanais],"meta":3000,"abates":1200,"abatesPorMarco":500,"marcos":6,"marcosFeitos":2,"xpPorObjetivo":100,
        "nivelMinimo":3,"niveisAbaixo":10},"trocaDeMissao":$troca}""")

    @Test fun `el pase trae que misiones se pueden cambiar, el precio y la semanal por derrotas`() {
        val e = EstadoDelPase.leer(passe(mision("d1", 1039) + "," + mision("d2", 1002, trocavel = false)))
        assertEquals(listOf(true, false), e.misiones.map { it.trocable })
        assertEquals(EstadoDelPase.CambioDeMision(50_000, true), e.cambio)
        val s = assertNotNull(e.semanalPorDerrotas)
        assertEquals(EstadoDelPase.SemanalPorDerrotas(3000, 1200, 500, 6, 2, 100, 3, 10), s)
        assertTrue(s.pendiente)
        assertEquals("semana: 1.200 de 3.000 derrotas (cuentan desde el nivel 3)", s.texto())
        // Sin `meta` no es de derrotas; sin `trocaDeMissao`, sin precio.
        val sin = JSONObject("""{"nivel":1,"semanais":{"objetivos":[]}}""")
        assertNull(EstadoDelPase.leer(sin).semanalPorDerrotas)
        assertNull(EstadoDelPase.leer(sin).cambio)
    }

    @Test fun `la semanal cuenta solo los monstruos de su nivel minimo para arriba`() {
        // Campo de Prontera (prt_fild08): 40 Lunáticos (Nv 3), 20 Pupas (Nv 2), 70 Porings (Nv 1) y 10 Drops (Nv 3).
        val s = assertNotNull(EstadoDelPase.leer(passe("")).semanalPorDerrotas)
        assertEquals(50.0 / 140, s.parteQueCuenta("prt_fild08", emptySet(), d), 1e-9)
        assertEquals(50.0 / 70, s.parteQueCuenta("prt_fild08", setOf(1002), d), 1e-9)
        assertEquals(0.5, s.copy(nivelMinimo = 2).parteQueCuenta("prt_fild08", emptySet(), d), 1e-9)
        assertEquals(1.0, s.copy(nivelMinimo = null).parteQueCuenta("prt_fild08", emptySet(), d))
        assertEquals(0.0, s.copy(nivelMinimo = 50).parteQueCuenta("prt_fild08", emptySet(), d))
        // Al elegir mapa: hasta un 2 % más donde todo cuenta, mientras falte.
        val e = EstadoDelPase.leer(passe(""))
        assertEquals(1.0 + 0.02 * 50 / 140, PilotoDelPase.factorSemanal(e, "prt_fild08", emptySet(), d), 1e-9)
        assertEquals(1.0, PilotoDelPase.factorSemanal(e.copy(semanalPorDerrotas = s.copy(derrotas = 3000)), "prt_fild08", emptySet(), d))
        assertEquals(1.0, PilotoDelPase.factorSemanal(null, "prt_fild08", emptySet(), d))
    }

    @Test fun `se cambia la mision que no se puede hacer si el precio es poco`() {
        val jefe = 1039
        val imposible = { m: MisionDelPase -> m.mobId == jefe }
        val e = EstadoDelPase.leer(passe(mision("d1", 1002) + "," + mision("d2", jefe), mision("s1", jefe)))
        // La diaria antes que la semanal.
        assertEquals("d2", PilotoDelPase.paraCambiar(e, 1_000_000, imposible)?.id)
        assertEquals("s1", PilotoDelPase.paraCambiar(EstadoDelPase.leer(passe(mision("d1", 1002), mision("s1", jefe))), 1_000_000, imposible)?.id)
        // Más del 10 % del zeny libre, el juego dice que no alcanza, no se puede cambiar o ya está hecha: no.
        assertNull(PilotoDelPase.paraCambiar(e, 400_000, imposible))
        assertNull(PilotoDelPase.paraCambiar(EstadoDelPase.leer(passe(mision("d2", jefe), troca = """{"precoZeny":50000,"pode":false}""")), 1_000_000, imposible))
        assertNull(PilotoDelPase.paraCambiar(EstadoDelPase.leer(passe(mision("d2", jefe, trocavel = false))), 1_000_000, imposible))
        assertNull(PilotoDelPase.paraCambiar(EstadoDelPase.leer(passe(mision("d2", jefe, concluido = true))), 1_000_000, imposible))
        assertNull(PilotoDelPase.paraCambiar(EstadoDelPase.leer(passe(mision("d1", 1002))), 1_000_000, imposible))
    }

    @Test fun `el pedido de cambio va como el Trocar missao del cliente`() {
        val t = TemporadaDelServidor()
        t.recibir("""{"v":2,"rev":7,"passe":{}}""")
        val b = t.trocarMision("d2")
        assertEquals(4026, Lector(b).u16())
        val j = JSONObject(String(b, 4, b.size - 4, Charsets.UTF_8))
        assertEquals("trocar-missao", j.getString("acao"))
        assertEquals("d2", j.getString("id"))
        assertEquals(7, j.getInt("base"))
    }

    // ── Los escalones del Codex ─────────────────────────────────────────────────────────────────────

    private val ganho = """"ganhoDePontos":{"porDegrau":1,"degraus":[300,1000,5000,20000],
        "degrausPorCategoria":{"comum":[300,1000,5000,20000],"miniChefe":[200,5000,10000],"mvp":[2,10,20]}}"""

    private fun retrato(especies: String = """[{"mobId":1002,"abates":900,"degraus":1,"garantidos":0},{"mobId":1113,"abates":4800,"degraus":2}]""") =
        JSONObject("""{"v":2,"rev":4,"pontos":{"disponiveis":0},"tetoDeNivel":20,"eixos":[],"especies":$especies,$ganho}""")

    @Test fun `el retrato del Codex trae los escalones de cada especie`() {
        val h = assertNotNull(HitosDelCodex.leer(retrato()))
        assertEquals(HitosDelCodex.Especie(900, 1), h.especies[1002])
        assertEquals(listOf(200, 5000, 10000), h.escalones("miniChefe"))
        assertEquals(listOf(300, 1000, 5000, 20000), h.escalones("otra"))
        // En 5 horas a 700 por hora el Poring llega a 4.400: un escalón más (el de 1.000). Uno nuevo a 400 por hora, dos.
        assertEquals(1, h.puntos(1002, 700.0, 5.0))
        assertEquals(2, h.puntos(1063, 400.0, 5.0))
        assertEquals(0, h.puntos(1063, 0.0, 5.0))
        // Un parcial trae solo las especies que cambiaron.
        val p = HitosDelCodex.aplicar(h, JSONObject("""{"v":3,"de":4,"rev":5,"especies":[{"mobId":1063,"abates":1000,"degraus":2}]}"""))
        assertEquals(HitosDelCodex.Especie(1000, 2), p.especies[1063])
        assertEquals(HitosDelCodex.Especie(900, 1), p.especies[1002])
        // Sin la escalera, nada.
        assertNull(HitosDelCodex.leer(JSONObject("""{"v":2,"especies":[]}""")))
        assertNull(HitosDelCodex.leer(retrato().put("v", 3)))
    }

    @Test fun `los escalones de un mapa valen EXP con un tope`() {
        val h = assertNotNull(HitosDelCodex.leer(retrato())).copy(rindePunto = 0.25)
        // 1.400 por hora en el Campo de Prontera: en 5 h, 2 del Lunático, 2 de la Pupa, 1 del Poring y 1 del Drops: 1,2 puntos por hora,
        // cada uno 0,25 % durante 20 h: un 6 % de la EXP.
        assertEquals(6_000.0, HitosDelCodex.expHora(h, "prt_fild08", 1_400.0, 100_000.0, emptySet(), d), 1e-3)
        // Sin los Porings: 800 Lunáticos, 400 Pupas y 200 Drops por hora; 5 puntos en 5 h.
        assertEquals(5_000.0, HitosDelCodex.expHora(h, "prt_fild08", 1_400.0, 100_000.0, setOf(1002), d), 1e-3)
        // Como mucho el 10 %; sin nada que subir o sin retrato, 0.
        assertEquals(10_000.0, HitosDelCodex.expHora(h.copy(rindePunto = 1.0), "prt_fild08", 1_400.0, 100_000.0, emptySet(), d), 1e-3)
        assertEquals(0.0, HitosDelCodex.expHora(h.copy(rindePunto = 0.0), "prt_fild08", 1_400.0, 100_000.0, emptySet(), d))
        assertEquals(0.0, HitosDelCodex.expHora(null, "prt_fild08", 1_400.0, 100_000.0, emptySet(), d))
    }

    @Test fun `un punto rinde lo del mejor atributo que todavia se puede subir`() {
        val e = PuntosDelCodex.Estado(4, 0, listOf(
            PuntosDelCodex.Eje("ataque", 3, 4, "sem-ponto", 100, null),
            PuntosDelCodex.Eje("aspd", 20, null, "eixo-no-teto", 100, null),
            PuntosDelCodex.Eje("defesa", 0, 1, "bloqueado", 100, null),
        ), 20)
        assertEquals(0.25, HitosDelCodex.mejorRinde(e, PuntosDelCodex.pesos(null, false)), 1e-9)
        assertEquals(0.0, HitosDelCodex.mejorRinde(null, PuntosDelCodex.pesos(null, false)))
        assertEquals("2 especies con derrotas, 3 escalones (1 punto cada uno; comunes: 300 · 1000 · 5000 · 20000) · un punto da 0,25 en su mejor atributo",
            assertNotNull(HitosDelCodex.leer(retrato())).copy(rindePunto = 0.25).resumen())
    }

    @Test fun `el retardo suma la pocion aparte`() {
        val yo = caballero()
        assertEquals(yo.tasaDelRetraso - 150, yo.copy(pocionVelocidad = 150).tasaDelRetraso)
    }
}
