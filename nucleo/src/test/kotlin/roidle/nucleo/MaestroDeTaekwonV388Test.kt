package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import java.util.Random
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Las habilidades del Maestro de Taekwon con su build oficial (v1.388; Angel: «revisa solamente que la aplicación use muy bien las habilidades del maestro
 * taekwondo de su build»). Sus cuatro patadas salen solas de los golpes si el Bot les enciende sus posturas y tiene SP: la app le ponía «Solo ataque
 * básico», donde el Bot no enciende nada, no le llevaba pociones de SP, lo calculaba solo con el puñetazo y lo cambiaba de clase antes de tener la
 * Contrapatada con su postura.
 *
 * Los números de [medido] salen de correr el motor de combate del juego (`wiki/motor.js` de la copia del cliente) con el Maestro de Taekwon 99/50 que la
 * wiki arma con esa build (`wiki/montagens.json`), con cada postura sola y con las cuatro.
 */
class MaestroDeTaekwonV388Test {
    private val d = DatosDelJuego.delRecurso()
    private val t = d.combate!!
    private val build = d.oficiales.first { it.id == "Star_Gladiator/chutes" }

    /** Las de la build, todas. */
    private val sabe = mapOf(411 to 10, 412 to 1, 413 to 7, 414 to 1, 415 to 7, 416 to 1, 417 to 7, 418 to 1, 419 to 7, 424 to 5, 422 to 2,
        427 to 3, 431 to 4, 432 to 1, 433 to 4, 434 to 3, 435 to 3, 436 to 3, 437 to 3, 438 to 5, 439 to 5, 440 to 5, 441 to 10)
    private val sinPosturas = sabe - PatadasDeTaekwon.POSTURAS

    /** El de la wiki, con los números que da el motor del juego. */
    private fun maestro(niveles: Map<Int, Int> = sabe, posturas: Set<Int> = PatadasDeTaekwon.POSTURAS, clase: String = "Star_Gladiator", deClase: Int = 50, usaElBot: Set<Int> = emptySet()) =
        Maestrias.aplicar(Luchador.armar(99, Atributos(107, 94, 40, 1, 46, 10), 7100, mapOf("ATK" to 218L, "HIT" to 179L, "ASPD" to 170L, "Crítico" to 4L), emptyList(), d, clase,
            nivelClase = deClase).copy(hitDelServidor = true), niveles, usaElBot, d, posturas)
    private fun en(id: Int) = d.monstruo(id, "lhz_dun02")!!
    private fun pelea(yo: Luchador, m: MonstruoInfo) = MotorDeCaza.pelea(yo, m, t, 1.0, 100) { 0 }
    private fun rinde(yo: Luchador, mapa: String = "lhz_dun02", sp: Double = 0.0) =
        MotorDeCaza.rendimiento(mapa, yo, d, null, emptySet(), Pociones.de(emptyList(), d), 1.0, null, emptyList(), 505, corregir = false, spExtraHora = sp)!!
    private fun cerca(esperado: Double, sale: Double, pct: Double, que: String) =
        assertTrue(abs(sale / esperado - 1) <= pct / 100, "$que: se esperaba $esperado y sale $sale")

    // ——— Lo que hacen ———

    /** Lo del motor del juego contra cada uno: lo que quita un puñetazo y lo que suman por puñetazo la Torbellino sola, la Contrapatada sola y las cuatro. */
    private val medido = mapOf(1652 to listOf(364.2, 337.5, 573.9, 1265.2), 1655 to listOf(427.5, 389.6, 664.1, 1462.3), 1656 to listOf(468.0, 407.4, 690.3, 1524.2))

    @Test fun `las patadas pegan lo que en el motor del juego`() {
        val yo = maestro()
        val suyas = yo.taekwon!!
        assertEquals(listOf(413, 415, 417, 419), suyas.patadas.map { it.second.id })
        // El orden en que el juego tira por ellas: la que sale les quita el turno a las de después.
        assertEquals(listOf(0.15, 0.1275, 0.108375, 0.122825), suyas.probabilidades.map { Math.round(it * 1e6) / 1e6 })
        assertEquals(0.5087, suyas.probabilidad, 1e-4)
        for ((id, tabla) in medido) {
            val m = en(id)
            val (golpe, torbellino, contra, todas) = tabla
            fun quita(patada: Int) = PatadasDeTaekwon.dano(yo, suyas.patadas.first { it.second.id == patada }.second, m, t)
            cerca(golpe, MotorDeCaza.golpe(yo, m, t), 1.0, "${m.nombre}, el golpe")
            cerca(torbellino, 0.15 * quita(413), 3.0, "${m.nombre}, la Patada Torbellino")
            cerca(contra, 0.20 * quita(419), 3.0, "${m.nombre}, la Contrapatada")
            cerca(todas, suyas.patadas.indices.sumOf { i -> suyas.probabilidades[i] * quita(suyas.patadas[i].second.id) }, 1.5, "${m.nombre}, las cuatro")
        }
    }

    @Test fun `con las patadas caen con muchos menos golpes`() {
        for ((id, antes) in listOf(1652 to 7.0, 1656 to 7.0)) {
            val sin = pelea(maestro(sinPosturas), en(id)); val con = pelea(maestro(), en(id))
            assertTrue(sin.golpes >= antes * 0.9 && con.golpes < sin.golpes * 0.4, "$id: ${sin.golpes} → ${con.golpes}")
            assertTrue(con.segundos < sin.segundos * 0.4 && con.danoRecibido < sin.danoRecibido, "$id: ${sin.segundos} → ${con.segundos}")
            // 2 de SP cada una al nivel 7, y solo las sueltan los golpes que lo dejan vivo.
            assertEquals(0.0, sin.spPatadas)
            assertTrue(con.spPatadas > 0 && con.spPatadas < con.golpes * 0.51 * 2, "$id: ${con.spPatadas} de SP")
        }
    }

    @Test fun `la cuenta de los golpes sale como la exacta`() {
        val p = doubleArrayOf(0.15, 0.1275, 0.108375, 0.122825)
        /** Golpe a golpe, sin repartir nada: con vidas de a décimos salen pocos casos distintos. */
        fun exacta(vida: Int, r: IntArray): Pair<Double, Double> {
            val golpes = DoubleArray(vida + 1); val vivos = DoubleArray(vida + 1)
            for (v in 1..vida) {
                if (v <= 10) { golpes[v] = 1.0; continue }
                golpes[v] = 1 + (1 - p.sum()) * golpes[v - 10]; vivos[v] = 1 + (1 - p.sum()) * vivos[v - 10]
                for (i in p.indices) maxOf(0, v - 10 - r[i]).let { q -> golpes[v] += p[i] * golpes[q]; vivos[v] += p[i] * vivos[q] }
            }
            return golpes[vida] to vivos[vida]
        }
        val azar = Random(388)
        val lejos = ArrayList<Double>()
        repeat(400) { i ->
            val a = 15 + azar.nextInt(75); val r = intArrayOf(a, a, a * 5 / 4, a * 5 / 4)
            val vida = if (i % 20 == 0) 1200 + azar.nextInt(3000) else 11 + azar.nextInt(400)
            val (g, v) = PatadasDeTaekwon.punetazos(vida / 10.0, p, DoubleArray(4) { r[it] / 10.0 }); val (ge, ve) = exacta(vida, r)
            cerca(ge, g, 5.0, "golpes con ${vida / 10.0} de vida y ${r.toList()}")
            cerca(ve, v, 6.5, "los que lo dejan vivo con ${vida / 10.0} y ${r.toList()}")
            lejos += abs(g / ge - 1)
        }
        assertTrue(lejos.average() < 0.01, "${lejos.average()}")
        // Sin patadas, lo de siempre: el último golpe sobra.
        for (vida in listOf(0.3, 1.0, 1.2, 7.0, 7.01, 250.5)) assertEquals(maxOf(1.0, ceil(vida)), PatadasDeTaekwon.punetazos(vida, doubleArrayOf(), doubleArrayOf()).first, "$vida")
    }

    @Test fun `solo salen las que aprendio, con su postura encendida y en su clase`() {
        fun salen(yo: Luchador) = yo.taekwon?.patadas.orEmpty().map { it.second.id }
        assertEquals(listOf(413, 415, 417, 419), salen(maestro()))
        // Sin su postura no hay quien la suelte: así quedaba la Contrapatada al cambiar de clase en el 40.
        assertEquals(listOf(413, 415, 417), salen(maestro(sabe - 418)))
        assertEquals(emptyList(), salen(maestro(sinPosturas)))
        // Las que su Bot tiene apagadas.
        assertEquals(listOf(413, 419), salen(maestro(posturas = setOf(412, 418))))
        // El Taekwon también; el Vinculador de Almas las conserva y no le salen («En esta clase… las posturas, las patadas y la Misión no funcionan aquí»).
        assertEquals(listOf(413, 415, 417, 419), salen(maestro(clase = "Taekwon")))
        assertNull(maestro(clase = "Soul_Linker").taekwon)
        assertNull(Maestrias.aplicar(maestro().copy(clase = "Knight", taekwon = null), sabe, emptySet(), d).taekwon)
        assertTrue(maestro().notasHabilidades.any { "salen solas en el 51% de los golpes que entran" in it }, "${maestro().notasHabilidades}")
        // No se lanzan a voluntad: no van en la lista de ataques. La Patada Voladora solo sale tras el Desplante.
        assertTrue(ReglasHabilidades.noSonGolpes.containsAll(PatadasDeTaekwon.PATADAS + 421))
    }

    @Test fun `la Ira Estelar, Kihop y Velocidad suben lo que pega`() {
        // (99 + 107 + 46 + 10) ÷ 3 = 87 %: con el Milagro vale contra todos. Solo el Maestro de Taekwon.
        assertEquals(1.87, PatadasDeTaekwon.fuerza(maestro()), 1e-9)
        assertEquals(1.29, PatadasDeTaekwon.fuerza(maestro(sabe + (437 to 1))), 1e-9)
        assertEquals(1.0, PatadasDeTaekwon.fuerza(maestro(clase = "Taekwon")), 1e-9)
        // Kihop: 2 % por nivel y por compañero en su mapa, hasta el 20 %.
        assertEquals(listOf(0, 10, 20, 20), listOf(0, 1, 2, 4).map { PatadasDeTaekwon.kihopPct(5, it) })
        assertEquals(1.87 * 1.10, PatadasDeTaekwon.fuerza(PatadasDeTaekwon.conCompaneros(maestro(), 1)), 1e-9)
        maestro(sabe - 424).let { assertSame(it, PatadasDeTaekwon.conCompaneros(it, 3), "sin Kihop, igual") }
        // Velocidad: 10 por nivel en el puñetazo, como maestría, y otro tanto en cada patada, por el balance de la clase (×2).
        val m = en(1652)
        fun torbellino(yo: Luchador) = PatadasDeTaekwon.dano(yo, yo.taekwon!!.patadas.first().second, m, t)
        val sin = maestro().let { it.copy(taekwon = it.taekwon!!.copy(velocidad = 0)) }
        assertEquals(200.0, torbellino(maestro()) - torbellino(sin), 1e-6)
        assertEquals(torbellino(sin), torbellino(maestro().copy(armaTipo = "Book")), 1e-6, "con un libro, ni eso")
        // Y en el grupo la cuenta la hace la caza en grupo.
        val otro = Buffs.Persona("Otro", maestro(), emptyMap(), emptyMap(), false)
        val grupo = Buffs.deGrupo(listOf(Buffs.Persona("Patadas", maestro(), emptyMap(), emptyMap(), false, niveles = sabe), otro)).getValue("Patadas")
        assertEquals(1, grupo.taekwon!!.companeros)
        assertTrue("Kihop: +10% de daño por ir en grupo" in grupo.notasHabilidades, "${grupo.notasHabilidades}")
    }

    @Test fun `la Sombra acelera el golpe en el nivel de clase 50`() {
        assertEquals(300, maestro().tasaSombra)
        assertEquals(0, maestro(deClase = 49).tasaSombra)
        assertEquals(0, maestro(clase = "Taekwon").tasaSombra)
        // El retraso que da el servidor ya la trae; armado desde cero hay que sumarla.
        fun deCero(deClase: Int) = Maestrias.aplicar(Luchador.armar(99, build.fase(99)!!.objetivo, 7100, emptyMap(), emptyList(), d, "Star_Gladiator", sumarEquipo = true, nivelClase = deClase), sabe, emptySet(), d)
        assertEquals(maestro(sabe - 441).amotionMs, maestro().amotionMs)
        // El 15 % de su clase va en la misma suma de tasas: 150 de 700 milésimas y no de 1000.
        assertEquals(2 * (170 * 550 / 700) / 1000.0, maestro().intervaloSeg, 1e-9)
        val con = deCero(50).intervaloSeg; val sin = deCero(49).intervaloSeg
        assertTrue(con < sin * 0.75, "$sin s por golpe → $con s")
    }

    /** Con el Milagro, la Estelar vale con todo monstruo y todos los días. La Solar y la Lunar no se le suman. */
    @Test fun `las Bendiciones dan mas EXP con todos los monstruos`() {
        val con = maestro(); val sin = maestro(sabe - setOf(438, 439, 440))
        assertEquals(listOf(5, 0, 3, 0), listOf(con, sin, maestro(sabe + (440 to 3)), maestro(clase = "Taekwon")).map { it.expPct })
        assertTrue(con.notasHabilidades.any { it == "Bendiciones Estelares: EXP +5%" } && sin.notasHabilidades.none { "Bendici" in it }, "${con.notasHabilidades}")
        for (id in medido.keys) {
            val a = pelea(sin, en(id)); val b = pelea(con, en(id))
            assertEquals(a.exp * 1.05, b.exp, 1e-6 * a.exp); assertEquals(a.expClase * 1.05, b.expClase, 1e-6 * a.expClase)
            assertEquals(a.golpes, b.golpes)
        }
        assertEquals(1.05, rinde(con).expHora / rinde(sin).expHora, 1e-6)
    }

    @Test fun `sin SP solo salen las que paga lo que recupera`() {
        val nada = rinde(maestro(sinPosturas)); val solo = rinde(maestro()); val sobra = rinde(maestro(), sp = 1e9)
        assertNull(nada.patadas)
        val gasto = solo.patadas!!
        assertTrue(gasto.alcanza in 0.3..0.7, "${gasto.alcanza}")
        // Gasta lo que entra, ni más ni menos.
        cerca(EstrategiaDeHabilidades.regenSp(505, 1) * 3600, gasto.spPorHora, 1.0, "el SP por hora")
        assertEquals(1.0, sobra.patadas!!.alcanza)
        assertTrue(sobra.patadas!!.spPorHora > gasto.spPorHora * 1.2)
        // Ya con su SP, bastante más EXP que a puñetazos; con pociones, más.
        assertTrue(solo.expHora > nada.expHora * 1.4 && sobra.expHora > solo.expHora * 1.1, "${nada.expHora} → ${solo.expHora} → ${sobra.expHora}")
        // Y lo dice así, en el plan de sus ataques también.
        val plan = HabilidadesPorMonstruo.elegir("lhz_dun02", maestro(), d, null, emptySet(), emptyList(), 505)!!
        assertEquals("Golpe normal: sus 4 patadas salen solas en el 51% de los golpes que entran; su SP paga el ${Math.round(gasto.alcanza * 100)}% de ellas.", plan.razon)
        assertEquals(plan.razon, solo.estrategia!!.razon)
        assertTrue(plan.porMonstruo.values.all { it == null })
        // La parte que paga, con cualquier cuenta que crezca.
        assertEquals(0.25, PatadasDeTaekwon.parteQuePaga { x -> x * x - 0.0625 }, 1e-3)
        assertEquals(1.0, PatadasDeTaekwon.parteQuePaga { x -> x - 2 }); assertEquals(0.0, PatadasDeTaekwon.parteQuePaga { x -> x + 1 })
    }

    @Test fun `en la Sala de MVP tambien cuentan, hasta donde da el SP`() {
        val eddga = d.monstruos.values.first { it.jefe && it.nombrePt == "Eddga" }
        val pocion = Pocion(504, "Poción Blanca", 400, 1200)
        fun dps(yo: Luchador, sp: Int) = SalaDeMvp.juzgar(yo, 99, eddga, d, null, null, sp, pocion).dps
        val punos = dps(maestro(sinPosturas), 505); val con = dps(maestro(), 505); val sobra = dps(maestro(), 500_000)
        assertTrue(con > punos * 1.2 && con < sobra * 0.8, "$punos → $con (con SP de sobra $sobra)")
        // Con las cuatro, cada golpe vale más de cuatro.
        assertTrue(sobra > punos * 3.5, "$punos → $sobra")
    }

    @Test fun `los nombres son los del juego`() {
        val nombres = JSONObject(javaClass.getResourceAsStream("/roidle/nucleo/juego.json")!!.readBytes().toString(Charsets.UTF_8)).getJSONObject("nombresHabilidades")
        assertEquals(PatadasDeTaekwon.NOMBRES.mapValues { nombres.getString(it.key.toString()) }, PatadasDeTaekwon.NOMBRES)
    }

    // ——— Su Bot ———

    private fun perfil(niveles: Map<Int, Int> = sabe, sigue: String? = build.id, clase: Int = 4047, delJuego: Map<Int, SkillDelBot> = emptyMap()) =
        PerfilDeCombate("Patadas", clase, 99, Atributos(107, 94, 40, 1, 46, 10), 7100, "Fist", niveles, buildId = sigue, delJuego = delJuego,
            apoyosDelJuego = PatadasDeTaekwon.PROTECCIONES.sorted().associateWith { "buff" to false })
    private fun aplicar(base: String, p: PerfilDeCombate = perfil(), plan: HabilidadesPorMonstruo.Plan? = HabilidadesPorMonstruo.elegir("lhz_dun02", maestro(), d, null, emptySet(), emptyList(), 505)) =
        ConfigDeRol.aplicar(JSONObject(base), p, Rol.CUERPO, false, false, plan, false)

    @Test fun `el Bot queda en el modo que enciende las posturas`() {
        // «En "Solo ataque básico" el Bot no usa habilidades»: es el que le ponía la app, porque no tiene ataques que lanzar.
        val c = aplicar("""{"v":1,"modoDeAtaque":"apenas-basico"}""")
        assertEquals("skills-e-basico", EditarConfig.modo(c))
        assertEquals(0, c.getJSONObject("skills").getJSONArray("geral").length())
        // También sin plan (un mapa sin datos) y aunque no siga una build.
        assertEquals("skills-e-basico", EditarConfig.modo(aplicar("""{"v":1,"modoDeAtaque":"apenas-basico"}""", plan = null)))
        assertEquals("skills-e-basico", EditarConfig.modo(aplicar("""{"v":1,"modoDeAtaque":"apenas-basico"}""", perfil(sigue = null))))
        // A quien no le sale ninguna, como siempre: el que no aprendió las posturas y el Vinculador de Almas.
        for (p in listOf(perfil(sinPosturas), perfil(clase = 4049))) assertEquals("apenas-basico", EditarConfig.modo(aplicar("""{"v":1,"modoDeAtaque":"skills-e-basico"}""", p)))
    }

    @Test fun `enciende lo que la build necesita y no toca lo demas`() {
        // De fábrica todo viene encendido: no hace falta escribir nada.
        assertFalse(aplicar("""{"v":1}""").has("taekwon"))
        assertEquals(PatadasDeTaekwon.POSTURAS, PatadasDeTaekwon.encendidas(JSONObject("""{"v":1}""")))
        assertEquals(PatadasDeTaekwon.POSTURAS, PatadasDeTaekwon.encendidas(null))
        val intacto = """{"v":1,"taekwon":{"tempestade":true,"queda":true,"giro":true,"contraAtaque":true,"vento":"fixo","corridaDaColera":true}}"""
        assertEquals(JSONObject(intacto).getJSONObject("taekwon").toMap(), aplicar(intacto).getJSONObject("taekwon").toMap())
        // Apagadas a mano: vuelven, con el bloque entero y lo que el jugador eligió de lo demás.
        val apagado = """{"v":1,"taekwon":{"tempestade":false,"queda":true,"giro":false,"contraAtaque":true,"vento":"fixo","ventoFixo":3,"missaoAutomatica":true,"corridaDaColera":false},
            "transclasses":{"percepcaoSol":false,"oposicaoEstrela":false,"calor":false}}"""
        assertEquals(setOf(414, 418), PatadasDeTaekwon.encendidas(JSONObject(apagado)))
        val c = aplicar(apagado)
        assertEquals(mapOf("tempestade" to true, "queda" to true, "giro" to true, "contraAtaque" to true, "vento" to "fixo", "ventoFixo" to 3, "ventoPor" to "mapa", "missaoAutomatica" to true,
            "preferirAlvoDaMissao" to true, "voadoraNaCambalhota" to true, "voadoraSoPerto" to false, "corridaDaColera" to true), c.getJSONObject("taekwon").toMap())
        assertEquals(mapOf("percepcaoSol" to true, "oposicaoEstrela" to true, "calor" to false), c.getJSONObject("transclasses").toMap())
        // El campo viejo (`posturas`) manda sobre los interruptores, como en el cliente, y no queda en el bloque nuevo.
        val viejo = """{"v":1,"taekwon":{"posturas":"bando","tempestade":false}}"""
        assertEquals(setOf(412, 414, 418), PatadasDeTaekwon.encendidas(JSONObject(viejo)))
        assertFalse(aplicar(viejo).getJSONObject("taekwon").has("posturas"))
        assertEquals(PatadasDeTaekwon.POSTURAS, PatadasDeTaekwon.encendidas(aplicar(viejo)))
        // Solo lo que ya aprendió, y solo si sigue una build.
        assertEquals(false, aplicar(apagado, perfil(sabe - 416)).getJSONObject("taekwon").getBoolean("giro"))
        assertEquals(setOf(414, 418), PatadasDeTaekwon.encendidas(aplicar(apagado, perfil(sigue = null))))
        // Y la app se da cuenta de que hay que guardarla: el bloque que solo repite lo de fábrica no cuenta como cambio.
        assertTrue(ConfigDeRol.diferencias(JSONObject(apagado), c).any { it.startsWith("patadas del Taekwon: ") })
        assertTrue(ConfigDeRol.diferencias(JSONObject("""{"v":1}"""), JSONObject("""{"v":1,"taekwon":{"tempestade":true},"transclasses":{"percepcaoSol":true}}""")).isEmpty())
    }

    @Test fun `mantiene las tres Protecciones, primero la que da velocidad de ataque`() {
        val c = aplicar("""{"v":1}""")
        val lista = c.getJSONObject("suporte").getJSONArray("lista")
        assertEquals(listOf(433, 431, 432), (0 until lista.length()).map { lista.getJSONObject(it).getInt("skillId") })
        assertTrue((0 until lista.length()).all { lista.getJSONObject(it).let { o -> o.getString("gatilho") == "manter" && o.getString("destino") == "eu" } })
    }

    @Test fun `el Bot toma pociones de SP para que sigan saliendo`() {
        val c = aplicar("""{"v":1,"sobrevivencia":{"pocoesSp":{"itens":[],"abaixoDe":20}}}""")
        // Al 30 %, o a lo que cueste la Protección más cara de las que mantiene (la Lunar 1: 70) si su SP es poco.
        assertEquals(30, PatadasDeTaekwon.tomaPociones(c, perfil(), 505))
        assertEquals(35, PatadasDeTaekwon.tomaPociones(c, perfil(), 200))
        assertEquals(30, PatadasDeTaekwon.tomaPociones(JSONObject("""{"v":1}"""), perfil(), 200))
        assertEquals(0, PatadasDeTaekwon.tomaPociones(c, perfil(sinPosturas), 505))
        // Las de su mochila; antes, sin ataques en la lista, ninguna.
        assertNull(ConfigDeRol.pocionesSp(c, Rol.CUERPO, listOf(505, 501), 505))
        val con = ConfigDeRol.pocionesSp(c, Rol.CUERPO, listOf(505, 501), 505, patadas = 30)!!
        assertEquals(listOf(505) to 30, EditarConfig.pocionesDe(con, "pocoesSp"))
        assertNull(ConfigDeRol.pocionesSp(con, Rol.CUERPO, listOf(505, 501), 505, patadas = 30))
        assertNull(ConfigDeRol.pocionesSp(c, Rol.CUERPO, listOf(501), 505, patadas = 30))
    }

    @Test fun `compra pociones de SP si las patadas que dan se pagan solas`() {
        val yo = maestro(usaElBot = PatadasDeTaekwon.PROTECCIONES.toSet())
        fun cuenta(l: Luchador, mapa: String, precio: Int?) = PocionesDeSp.cuenta(l, emptyList(), 505, 505, precio, null, { d.objeto(it)?.nombre ?: "#$it" }) { rinde(l, mapa, it) }
        val torre = cuenta(yo, "tha_t02", 1000)!!
        assertTrue(torre.patadas && torre.alcanza in 0.2..0.6, "$torre")
        assertEquals("para que le salgan todas las patadas de sus golpes", torre.para)
        // Las Protecciones que mantiene su Bot también gastan: la Estelar y la Solar 4 (40 cada 320 s) y la Lunar 1 (70 cada 80 s).
        assertEquals(1.125, yo.taekwon!!.protecciones, 1e-9)
        cerca(rinde(yo, "tha_t02", 1e9).patadas!!.spPorHora + 1.125 * 3600, torre.pide, 0.1, "lo que pide por hora")
        val compra = assertNotNull(torre.compra)
        assertTrue(compra.porHora > 0 && compra.expPct > 10, "$compra")
        assertTrue("con sus patadas gasta ≈ " in PocionesDeSp.resumen(torre, emptyList()) { "Poción Azul" } && "sin pociones le salen el " in PocionesDeSp.resumen(torre, emptyList()) { "Poción Azul" })
        // A precio de tienda no se pagan solas (la misma cuenta que con las habilidades: v1.380), y donde le alcanza el SP no hacen falta.
        assertNull(cuenta(yo, "tha_t02", 5000)!!.compra)
        val mina = cuenta(maestro(), "ein_dun01", 100)!!
        assertEquals(1.0, mina.alcanza); assertNull(mina.compra)
        // Sin patadas ni ataques no hay cuenta, como antes.
        assertNull(cuenta(maestro(sinPosturas), "tha_t02", 1000))
    }

    @Test fun `lo medido antes sin contarlas no se usa`() {
        val viejo = """{"-1":1.9,"-2":1.2,"_texto":"Golpe básico ×1,9 · Daño recibido ×1,2","_v":355}"""
        fun carga(clase: String) = MedidorDeCombate().apply { desdeTexto(viejo, MedidorDeCombate.valeDesde(clase)) }.factores
        assertEquals(setOf(AjusteMedido.RECIBIDO), carga("Star_Gladiator").keys)
        assertEquals(carga("Star_Gladiator"), carga("Taekwon"))
        assertEquals(setOf(AjusteMedido.BASICO, AjusteMedido.RECIBIDO), carga("Knight").keys)
    }

    @Test fun `Kihop cuenta a los que estan con el`() {
        fun uno(nombre: String, mapa: String, yo: Boolean = false, online: Boolean = true, vivo: Boolean = true) = MiembroDeGrupo(nombre, mapa, online, vivo, false, yo)
        fun junto(vararg l: MiembroDeGrupo, enGrupo: Boolean = true) = EstadoDeGrupo(enGrupo, false, l.toList(), null, null).juntoAMi
        val yo = uno("Patadas", "lhz_dun02@c2", yo = true)
        assertEquals(2, junto(yo, uno("A", "lhz_dun02@c2"), uno("B", "lhz_dun02@c2"), uno("Otro canal", "lhz_dun02"), uno("Otro mapa", "prontera@c2"),
            uno("Caído", "lhz_dun02@c2", vivo = false), uno("Desconectado", "lhz_dun02@c2", online = false)))
        assertEquals(0, junto(yo)); assertEquals(0, junto(yo, uno("A", "lhz_dun02@c2"), enGrupo = false)); assertEquals(0, junto(uno("A", "lhz_dun02@c2")))
    }

    // ——— Cuándo cambia de clase y qué aprende ———

    private val marco = MarcoDeClase(TrocaDeClase("segunda-profissao", "disponivel", null, emptyList(), false,
        listOf(OfertaDeClase("Star_Gladiator", "Mestre Taekwon", "Mestre Andarilho", "Comodo", "comodo", "mestre-taekwon", null))),
        listOf(PruebaDeClase("prova-mestre-taekwon", "Prova de Especialização: Mestre Taekwon", "especializacao", "concluida", null, null, true)))

    @Test fun `espera al nivel de clase 50 para ser Maestro de Taekwon`() {
        // Lo pide su guía: «Cambia de clase en el nivel de clase 50 para tener todas las patadas». La app cambiaba en el 40, como con las demás.
        fun paso(nivel: Int, b: Build = build, clase: String = "Taekwon") = PlanDeClase.decidir(b, true, clase, nivel, 70, marco, d.clases)
        assertEquals("Le faltan 10 niveles de clase para Maestro de Taekwon.", (paso(40) as PasoDeClase.Nada).texto)
        assertTrue(paso(49) is PasoDeClase.Nada)
        assertEquals("Star_Gladiator", (paso(50) as PasoDeClase.IrAlMestre).destino.id)
        // Ni gasta antes de tiempo los puntos en lo que la build no pide.
        assertFalse(PlanDeClase.pideGastarPuntos(build, "Taekwon", 40, d.clases)); assertTrue(PlanDeClase.pideGastarPuntos(build, "Taekwon", 50, d.clases))
        // De Principiante a Taekwon, en el 10 como siempre; y las demás builds, en el 40.
        assertEquals("Le faltan 1 niveles de clase para Taekwon.", (paso(9, clase = "Novice") as PasoDeClase.Nada).texto)
        assertFalse(paso(10, clase = "Novice") is PasoDeClase.Nada)
        assertEquals(listOf(build.id), d.oficiales.filter { it.guiaOficial!!.cambiaEn != null }.map { it.id })
        assertTrue(PlanDeClase.pideGastarPuntos(d.oficiales.first { it.id == "Soul_Linker/esma" }, "Taekwon", 40, d.clases))
    }

    @Test fun `aprende las cuatro patadas con sus posturas antes de cambiar`() {
        val niveles = HashMap<Int, Int>()
        fun subir(puntos: Int, lista: IntRange): Int {
            lista.forEach { niveles.putIfAbsent(it, 0) }
            for (i in 0 until puntos) { val h = SeguirBuild.siguienteHabilidad(build, niveles.filterKeys { it in lista }) ?: return puntos - i; niveles[h.id] = niveles.getValue(h.id) + 1 }
            return 0
        }
        // Los 49 puntos de Taekwon, justos: no puede sobrar ninguno para cambiar.
        assertEquals(0, subir(49, 411..426))
        assertEquals(mapOf(411 to 10, 412 to 1, 413 to 7, 414 to 1, 415 to 7, 416 to 1, 417 to 7, 418 to 1, 419 to 7, 422 to 2, 424 to 5), niveles.filterValues { it > 0 }.toSortedMap().toMap())
        // Y los 49 de Maestro de Taekwon.
        assertEquals(0, subir(49, 411..444))
        assertEquals(sabe, niveles.filterValues { it > 0 }.toMap())
        assertEquals(0, BuildsOficiales.siSobran(build))
        // Quien ya cambió en el 40 con la app (39 puntos) sigue primero con la Contrapatada y su postura.
        niveles.clear()
        (411..444).forEach { niveles[it] = 0 }
        niveles += mapOf(411 to 10, 412 to 1, 413 to 7, 414 to 1, 415 to 7, 416 to 1, 417 to 7, 419 to 5)
        subir(3, 411..444)
        assertEquals(listOf(7, 1), listOf(niveles[419], niveles[418]))
        assertEquals(4, PatadasDeTaekwon.leSalen("Star_Gladiator", niveles).size)
    }
}
