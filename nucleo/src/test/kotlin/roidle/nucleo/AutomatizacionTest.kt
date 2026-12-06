package roidle.nucleo

import org.junit.Test
import kotlin.test.*

/** La automatización completa (26-nov-2026): velocidad por clase, el arma que pide la build y la forja sola. */
class AutomatizacionTest {
    private val d = DatosDelJuego.delRecurso()

    // ── Velocidad de ataque: la tabla de cada clase del juego ───────────────────────────────────

    @Test fun elRetrasoBaseEsElDeCadaClase() {
        assertEquals(500, Luchador.amotionBase("Crusader", "1hSword"))
        assertEquals(500, Luchador.amotionBase("Paladin", "1hSword"))
        assertEquals(600, Luchador.amotionBase("Lord_Knight", "2hSpear"))
        assertEquals(600, Luchador.amotionBase("Priest", "Mace"))
        assertEquals(500, Luchador.amotionBase("Assassin", "Katar"))
        assertEquals(700, Luchador.amotionBase("Gunslinger", "Revolver"))
        assertEquals(750, Luchador.amotionBase("Gunslinger", "Rifle"))
        assertEquals(1500, Luchador.amotionBase("Gunslinger", "Shotgun"))
        assertEquals(475, Luchador.amotionBase("Champion", "Knuckle"))
        // Sin clase conocida (o un arma que su tabla no tiene), la genérica; las armas de fuego ya están en ella.
        assertEquals(700, Luchador.amotionBase("", "1hSword"))
        assertEquals(750, Luchador.amotionBase("", "Rifle"))
        assertEquals(700, Luchador.amotionBase("Priest", "Bow"))
        assertEquals(700, Luchador.amotionBase("Crusader", "Unknown"))
    }

    @Test fun sinAspdDelServidorSeEstimaConLaTablaDeLaClase() {
        val atr = Atributos(1, 52, 1, 5, 61, 1)
        val revolver = listOf(EnMochila(1, 13113, 4, 1, 34, 0))
        val pistolero = Luchador.armar(55, atr, 2000, emptyMap(), revolver, d, "Gunslinger")
        assertEquals(700 - 700 * (4 * 52 + 61) / 1000, pistolero.amotionMs)
        val cruzado = Luchador.armar(65, Atributos(70, 30, 50, 1, 40, 1), 5000, emptyMap(), listOf(EnMochila(1, 1101, 4, 1, 2, 0)), d, "Crusader")
        assertEquals("1hSword", cruzado.armaTipo)
        assertEquals(500 - 500 * (4 * 30 + 40) / 1000, cruzado.amotionMs)
    }

    @Test fun cambiarDeArmaUsaLaVelocidadYElAtkDeLaClase() {
        val atr = Atributos(1, 52, 1, 5, 61, 1)
        val revolver = EnMochila(1, 13113, 4, 1, 34, 0)
        val balas = EnMochila(2, 13200, 10, 500, 32768, 0)
        val yo = Luchador.armar(55, atr, 2000, emptyMap(), listOf(revolver, balas), d, "Gunslinger")
        assertEquals(10, yo.atkMunicion)
        val conRifle = assertNotNull(Proyeccion.conPieza(yo, listOf(revolver, balas), d.objeto(13151)!!, d))
        assertEquals("Rifle", conRifle.armaTipo)
        assertEquals((yo.amotionMs * 750.0 / 700).toInt(), conRifle.amotionMs)
        assertEquals(yo.atkMunicion, conRifle.atkMunicion, "la bala sirve igual en el rifle")
        assertEquals(yo.atkStatus, conRifle.atkStatus, "sigue siendo a distancia: mismo ATK de atributos")
        // De daga (cuerpo a cuerpo) a arco: el ATK de atributos pasa a salir de la DEX.
        val daga = EnMochila(1, 1201, 4, 1, 2, 0)
        val ladron = Luchador.armar(30, Atributos(20, 30, 1, 1, 40, 1), 1500, emptyMap(), listOf(daga), d, "Thief")
        val arco = assertNotNull(Proyeccion.conPieza(ladron, listOf(daga), d.objeto(1701)!!, d))
        assertTrue(arco.aDistancia)
        assertEquals(ladron.atkStatus + (40 + 16 + 4 + 0) - (20 + 4 + 8 + 0), arco.atkStatus)
        assertEquals(0, arco.atkMunicion, "sin flecha puesta no se cuenta munición")
    }

    // ── Compras: el arma del tipo que pide la build ─────────────────────────────────────────────

    @Test fun elDirectorPasaDelRevolverDelEdenAlRifleDeLaBuild() {
        val build = d.builds.first { it.id == "justiceiro-rifle" }
        val revolver = EnMochila(1, 13113, 4, 1, 34, 0)
        val balas = EnMochila(2, 13200, 10, 2000, 32768, 0)
        val mochila = listOf(revolver, balas)
        val yo = Luchador.armar(55, Atributos(1, 52, 1, 5, 61, 1), 2400, emptyMap(), mochila, d, "Gunslinger")
        val rastrear = assertNotNull(d.habilidad(512, 10, "Rastrear el Objetivo", "GS_TRACKING"))
        val lluvia = assertNotNull(d.habilidad(515, 7, "Lluvia de Balas", "GS_RAPIDSHOWER"))
        val mapa = PlanificadorDeRuta.mapasPara(55, d, null).first { MotorDeCaza.rendimiento(it, yo, d, null, habilidades = listOf(lluvia), spMax = 300) != null }
        // Sin la build de rifle, el arma de otro tipo ni se mira.
        val sinBuild = DirectorDeEquipo.evaluar("Stravline", yo, "Gunslinger", null, false, mapa, mochila, d, null, 600_000, 50_000, 50.0, 5,
            emptySet(), Pociones.de(emptyList(), d), 1.0, listOf(lluvia), 300, aprendidas = listOf(lluvia, rastrear))
        assertTrue(sinBuild.plan?.objeto?.equipo?.armaTipo != "Rifle")
        val informe = DirectorDeEquipo.evaluar("Stravline", yo, "Gunslinger", build, false, mapa, mochila, d, null, 600_000, 50_000, 50.0, 5,
            emptySet(), Pociones.de(emptyList(), d), 1.0, listOf(lluvia), 300, aprendidas = listOf(lluvia, rastrear))
        val plan = assertNotNull(informe.plan, informe.notas.joinToString(" | "))
        assertEquals("Rifle", plan.objeto.equipo?.armaTipo)
        assertTrue(plan.cambioDeBuild)
        assertTrue("como pide la build" in plan.razon, plan.razon)
        assertNotNull(plan.tienda)
        // v1.172: el revólver del Edén ya no es una referencia sin datos fiables (viene del motor del juego: ATK 60, precisión −5).
        // Que solo se deje por el tipo de la build lo decide la regla de tipos del director (sin la build, arriba, no hay rifle),
        // no la seguridad del cambio.
        assertFalse(d.armaEsReferencia(13113))
        assertTrue(DirectorDeEquipo.reemplazoSeguro(plan.objeto, mochila, d, null, cambioDeBuild = true))
    }

    @Test fun nimbeCompraElCiclonAunqueSuBranchEsteRefinadoYCueste33PorCientoDelZeny() {
        // Lo que mostró el diagnóstico: Nimbe nivel 27 con un Branch +4, 104 763 z; el asesor decía Ciclón (35 000 z,
        // +22 % EXP/h, se paga en 7,8 h) y el director no lo compraba (tope de 1/4 del saldo y no tocar piezas refinadas).
        val build = d.builds.first { it.id == "justiceiro-rifle" }
        val branch = EnMochila(1, 13150, 4, 1, 34, 4)
        val balas = EnMochila(2, 13200, 10, 1500, 32768, 0)
        val mochila = listOf(branch, balas)
        val yo = Luchador.armar(27, Atributos(1, 1, 4, 13, 43, 1), 457, emptyMap(), mochila, d, "Gunslinger")
        val rastrear = assertNotNull(d.habilidad(512, 7, "Rastrear el Objetivo", "GS_TRACKING"))
        val informe = DirectorDeEquipo.evaluar("Nimbe", yo, "Gunslinger", build, false, "prt_fild09", mochila, d, null, 104_763,
            DirectorDeEquipo.reservaReal(104_763, 0), 24.0, 5, emptySet(), Pociones.de(emptyList(), d), 1.0, listOf(rastrear), 114,
            aprendidas = listOf(rastrear))
        val plan = assertNotNull(informe.plan, informe.notas.joinToString(" | "))
        assertEquals("Rifle", plan.objeto.equipo?.armaTipo)
        assertTrue(plan.precio in 1..62_857, "precio ${plan.precio}")
        assertTrue(104_763 - plan.precio >= DirectorDeEquipo.reservaReal(104_763, 0))
        assertTrue("conserva lo reemplazado" in plan.razon)
    }

    // ── Refino: material de la cuenta y varios niveles por visita ───────────────────────────────

    private val armadura = d.objetos.first { it.equipo?.grupo == "Armor" && it.equipo.refinable && it.equipo.donde == 16 }

    @Test fun elEluniumDeLaCuentaValeEnElPlanYEnLaFicha() {
        val puesta = EnMochila(7, armadura.id, 4, 1, 16, 0)
        val cuenta = EnMochila(8, 9000125, 3, 2, 0, 0)
        val p = PlanDeRefino.evaluar(listOf(puesta, cuenta), d, 100_000, 50_000, false).single()
        assertEquals(PlanDeRefino.Estado.LISTO, p.estado)
        val ficha = RefinoServidor.Ficha(7, armadura.id, 0, "pode", 9000125, 2, 2, 2000, 10000, 0, 0, 100_000, false)
        val quitada = puesta.copy(puesto = 0)
        assertNull(RefinoServidor.impedimento(ficha, p, quitada, listOf(quitada, cuenta), 100_000, 50_000))
        assertNotNull(RefinoServidor.impedimento(ficha.copy(material = 999), p, quitada, listOf(quitada, cuenta), 100_000, 50_000))
    }

    private class Manos(var dinero: Long = 100_000L, val donde: Pair<Int, Int> = 162 to 192, val plano: MapaDeCasillas? = null) : ManosDelMandado {
        override var ahora = 1000L
        override var mapaActual = "pay_fild04"
        override val posicion get() = donde
        override fun casillas(mapa: String) = plano
        override val zeny get() = dinero
        val bolsa = Mochila()
        val enviados = ArrayList<Int>()
        var regreso: String? = null
        var apagados = 0
        val gente = arrayListOf(Entidad(123L, 6, "Hollgrehenn", 163, 193), Entidad(124L, 6, "Dietrich", 164, 194))
        override fun entidades() = gente
        override fun mochila() = bolsa
        override fun enviar(b: ByteArray) { enviados += Lector(b).u16() }
        override fun viajar(mapa: String) { mapaActual = mapa }
        override fun apagarBot() { apagados++ }
        override fun volverACazar(mapa: String, config: org.json.JSONObject?) { regreso = mapa }
        override fun linea(t: String) {}
    }

    private fun ficha(nivel: Int, quedan: Int, zeny: Long) = RefinoServidor.Ficha(7, armadura.id, nivel, "pode", 985, 2, quedan, 2000, 10000, 0, 0, zeny, false)

    /** Hasta la forja abierta y la pieza quitada (fase FICHA). */
    private fun enLaForja(m: Manos, r: MandadoDeRefino) {
        r.tic(m, true); r.tic(m, false); r.tic(m, false); r.tic(m, false)
        assertEquals(MandadoDeRefino.Fase.ABRIR, r.fase)
        r.abierta(m); r.tic(m, false)
        m.bolsa.puesto(7, 0); r.tic(m, false)
        assertEquals(MandadoDeRefino.Fase.FICHA, r.fase)
    }

    @Test fun unaVisitaSubeTodosLosNivelesSegurosYVuelveAPonerseLaPieza() {
        val m = Manos()
        m.bolsa.poner(listOf(EnMochila(7, armadura.id, 4, 1, 16, 0), EnMochila(8, 985, 3, 8, 0, 0)))
        val plan = PlanDeRefino.evaluar(m.bolsa.todo(), d, m.zeny, 50_000, false).single()
        val siguiente: (EnMochila, List<EnMochila>, Long) -> PlanDeRefino.Paso? = { p, mo, z -> PlanDeRefino.siguiente(p, 16, mo, d, z, 50_000, false) }
        val r = MandadoDeRefino(plan, m.bolsa.objeto(7)!!, 50_000, "pay_fild04", siguiente)
        enLaForja(m, r)
        for (nivel in 0 until 4) {
            r.ficha(m, ficha(nivel, 8 - 2 * nivel, m.zeny))
            assertEquals(MandadoDeRefino.Fase.RESULTADO, r.fase, "nivel +$nivel")
            m.bolsa.quitar(8, 2); m.dinero -= 2000; m.bolsa.refinado(7, nivel + 1)
            r.resultado(m, 7, 0, nivel + 1)
        }
        // Sin Elunium para el +5 (arriba del nivel seguro también se intentaría): ahí para, cierra la forja y se la pone.
        assertEquals(4, m.enviados.count { it == 2723 })
        assertEquals(4, r.subidos)
        assertEquals(1, m.enviados.count { it == 2724 })
        assertEquals(MandadoDeRefino.Fase.RESTAURAR, r.fase)
        r.tic(m, false)
        assertEquals(1, m.enviados.count { it == TiendaPaquetes.CZ_REQ_WEAR_EQUIP })
        assertNull(m.regreso)
        m.bolsa.puesto(7, 16); r.tic(m, false)
        assertTrue(r.terminado); assertEquals("pay_fild04", m.regreso)
        assertEquals(4, m.bolsa.objeto(7)!!.refino)
    }

    @Test fun arribaDelNivelSeguroSiFallaSigueIntentandoMientrasAlcance() {
        val m = Manos()
        m.bolsa.poner(listOf(EnMochila(7, armadura.id, 4, 1, 16, 4), EnMochila(8, 985, 3, 4, 0, 0)))
        val plan = PlanDeRefino.evaluar(m.bolsa.todo(), d, m.zeny, 50_000, false).single()
        assertEquals(4, plan.paso.de)
        val siguiente: (EnMochila, List<EnMochila>, Long) -> PlanDeRefino.Paso? = { p, mo, z -> PlanDeRefino.siguiente(p, 16, mo, d, z, 50_000, false) }
        val r = MandadoDeRefino(plan, m.bolsa.objeto(7)!!, 50_000, "pay_fild04", siguiente)
        enLaForja(m, r)
        r.ficha(m, ficha(4, 4, m.zeny).copy(tasa = 6000))
        assertEquals(MandadoDeRefino.Fase.RESULTADO, r.fase)
        m.bolsa.quitar(8, 2); m.dinero -= 2000
        r.resultado(m, 7, 1, 4) // falló: no se rompe, quedó en +4
        assertEquals(MandadoDeRefino.Fase.FICHA, r.fase, "con material, lo intenta otra vez")
        r.ficha(m, ficha(4, 2, m.zeny).copy(tasa = 6000))
        m.bolsa.quitar(8, 2); m.dinero -= 2000; m.bolsa.refinado(7, 5)
        r.resultado(m, 7, 0, 5)
        assertEquals(1, r.subidos)
        assertEquals(2, m.enviados.count { it == 2723 })
        assertEquals(MandadoDeRefino.Fase.RESTAURAR, r.fase, "sin material para el +6: se pone la pieza")
    }

    @Test fun unaFichaAtrasadaNoGastaYSinMaterialSePara() {
        val m = Manos()
        m.bolsa.poner(listOf(EnMochila(7, armadura.id, 4, 1, 16, 0), EnMochila(8, 985, 3, 2, 0, 0)))
        val plan = PlanDeRefino.evaluar(m.bolsa.todo(), d, m.zeny, 50_000, false).single()
        val siguiente: (EnMochila, List<EnMochila>, Long) -> PlanDeRefino.Paso? = { p, mo, z -> PlanDeRefino.siguiente(p, 16, mo, d, z, 50_000, false) }
        val r = MandadoDeRefino(plan, m.bolsa.objeto(7)!!, 50_000, "pay_fild04", siguiente)
        enLaForja(m, r)
        r.ficha(m, ficha(1, 2, m.zeny))
        assertEquals(0, m.enviados.count { it == 2723 }, "una ficha de otro nivel no vale")
        r.ficha(m, ficha(0, 2, m.zeny))
        m.bolsa.quitar(8, 2); m.dinero -= 2000; m.bolsa.refinado(7, 1)
        r.resultado(m, 7, 0, 1)
        // Sin Elunium para el +2: no pide otra ficha, se pone la pieza.
        assertEquals(1, m.enviados.count { it == 2721 })
        assertEquals(MandadoDeRefino.Fase.RESTAURAR, r.fase)
    }

    @Test fun siElBotNoConfirmaLaPausaVuelveACazarSinGastar() {
        val m = Manos()
        m.bolsa.poner(listOf(EnMochila(7, armadura.id, 4, 1, 16, 0), EnMochila(8, 985, 3, 2, 0, 0)))
        val plan = PlanDeRefino.evaluar(m.bolsa.todo(), d, m.zeny, 50_000, false).single()
        val r = MandadoDeRefino(plan, m.bolsa.objeto(7)!!, 50_000, "pay_fild04")
        r.tic(m, true)
        m.ahora += 11_000; r.tic(m, true)
        assertTrue(r.terminado)
        assertEquals("pay_fild04", m.regreso, "vuelve a encender el bot")
        assertTrue(m.enviados.none { it == 2723 || it == 171 })
    }

    @Test fun siNoVeAlRefinadorCaminaHaciaLaPlaza() {
        val m = Manos(donde = 140 to 180, plano = MapaDeCasillas(300, 300, BooleanArray(300 * 300) { true }))
        m.gente.clear()
        m.bolsa.poner(listOf(EnMochila(7, armadura.id, 4, 1, 16, 0), EnMochila(8, 985, 3, 2, 0, 0)))
        val plan = PlanDeRefino.evaluar(m.bolsa.todo(), d, m.zeny, 50_000, false).single()
        val pos = assertNotNull(d.refino?.refinadorPos)
        val r = MandadoDeRefino(plan, m.bolsa.objeto(7)!!, 50_000, "pay_fild04", npcX = pos.first, npcY = pos.second)
        r.tic(m, true); r.tic(m, false); r.tic(m, false); r.tic(m, false)
        assertEquals(MandadoDeRefino.Fase.NPC, r.fase)
        assertEquals(1, m.enviados.count { it == TiendaPaquetes.CZ_REQUEST_MOVE2 }, "camina hacia la plaza (163,193)")
    }

    @Test fun sinVerAlRefinadorNiPlanoSeRindeSinTocarLaPieza() {
        assertEquals(163 to 193, d.refino?.refinadorPos)
        val m = Manos()
        m.gente.clear()
        m.bolsa.poner(listOf(EnMochila(7, armadura.id, 4, 1, 16, 0), EnMochila(8, 985, 3, 2, 0, 0)))
        val plan = PlanDeRefino.evaluar(m.bolsa.todo(), d, m.zeny, 50_000, false).single()
        val r = MandadoDeRefino(plan, m.bolsa.objeto(7)!!, 50_000, "pay_fild04")
        r.tic(m, true); r.tic(m, false); r.tic(m, false)
        assertEquals(MandadoDeRefino.Fase.NPC, r.fase)
        // Sin mapa de casillas no camina a ciegas: espera y a los 45 s se rinde sin tocar la pieza.
        m.ahora += 46_000; r.tic(m, false)
        assertTrue(r.terminado); assertEquals("pay_fild04", m.regreso)
        assertTrue(m.enviados.none { it == 171 })
    }

    // ── Purificación ────────────────────────────────────────────────────────────────────────────

    @Test fun purificaSiguiendoElDialogoDespuesDeElegir() {
        val m = Manos()
        m.bolsa.poner(listOf(EnMochila(3, 757, 3, 13, 0, 0), EnMochila(4, 985, 3, 1, 0, 0)))
        val p = MandadoDePurificacion("pay_fild04")
        p.tic(m, true); p.tic(m, false); p.tic(m, false); p.tic(m, false)
        assertEquals(MandadoDePurificacion.Fase.MENU, p.fase)
        p.siguiente(m, 124L)
        p.menu(m, 124L, "Purificar tudo:Cancelar")
        assertEquals(1, m.enviados.count { it == 184 })
        assertEquals(MandadoDePurificacion.Fase.RESULTADO, p.fase)
        // Tras elegir, el NPC sigue hablando: se le da «siguiente» (sin volver a elegir nada).
        p.siguiente(m, 124L)
        assertEquals(2, m.enviados.count { it == 185 })
        p.menu(m, 124L, "Purificar tudo:Cancelar")
        assertEquals(1, m.enviados.count { it == 184 })
        m.bolsa.quitar(3, 10); m.bolsa.poner(listOf(EnMochila(4, 985, 3, 3, 0, 0)))
        p.tic(m, false)
        assertTrue(p.terminado); assertEquals("pay_fild04", m.regreso)
        // v1.190: la app toma este resultado (purificó) en vez de deducirlo de los brutos que quedan (aquí quedan 3).
        assertTrue(p.purifico)
    }

    @Test fun purificacionSinPausaConfirmadaSigueCazando() {
        val m = Manos()
        m.bolsa.poner(listOf(EnMochila(3, 757, 3, 13, 0, 0)))
        val p = MandadoDePurificacion("pay_fild04")
        p.tic(m, true)
        m.ahora += 11_000; p.tic(m, true)
        assertTrue(p.terminado); assertEquals("pay_fild04", m.regreso)
        assertFalse(p.purifico)
    }
}
