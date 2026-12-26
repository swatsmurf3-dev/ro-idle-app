package roidle.nucleo

import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Con el reparto de antes de la v1.371: lo medido dice que el juego no salta el turno de quien tiene la recogida apagada
 * ([PlanDeFarmeo.saltaElTurno]) y las piezas se cuentan entre todos. Desde la v1.372 la recogida se apaga igual a quien no busca nada ahí.
 */
internal fun <T> sinQueSalteElTurno(f: () -> T): T {
    val antes = PlanDeFarmeo.saltaElTurno
    PlanDeFarmeo.saltaElTurno = false
    try { return f() } finally { PlanDeFarmeo.saltaElTurno = antes }
}

/**
 * Con la recogida dirigida, como de la v1.371 a la v1.373 (nada medido todavía). Desde la v1.375 vale lo medido en el juego
 * ([RecogidaDirigida.MEDIDO]) y recogen todos; lo de dirigirla queda por si el juego cambia.
 */
internal fun <T> dirigiendoLaRecogida(f: () -> T): T {
    val antes = RecogidaDirigida.sabido
    RecogidaDirigida.sabido = emptyMap()
    try { return f() } finally { RecogidaDirigida.sabido = antes }
}

/**
 * v1.371 (Angel, 25-dic, con lo que le contestó el asistente del juego: «Está información nos ayuda mucho para mejorar los grupos»): el botín
 * como lo reparte el juego. Con «Bolsa común» lo de cada baja va por turnos a uno del grupo y el turno salta al que tiene la recogida
 * apagada: buscando una pieza, recogen solo los que la buscan. Con «Quien recoge, gana» es de quien más daño le hizo al monstruo. Y en el
 * Pase de Batalla la baja de uno le cuenta a todos los que están en el mismo mapa y canal, también con «Farmar por conta própria».
 */
class RecogidaDirigidaV371Test {
    private val d = DatosDelJuego.delRecurso()
    /** Lo de estas pruebas es dirigir la recogida: sin lo medido en el juego, que la deja sin dirigir (v1.375). */
    @Before fun sinMedir() { RecogidaDirigida.sabido = emptyMap() }
    @After fun salta() { PlanDeFarmeo.saltaElTurno = true; RecogidaDirigida.sabido = RecogidaDirigida.MEDIDO }

    // Nivel 70 (como en BotinEnElPlanV352Test): al Caballero le faltan las Sandalias con ranura de su build (caen de los Coco de Monte Mjolnir).
    private val SANDALIAS = 2402
    private val COCO = 1104
    private val pocion = Pociones.de(listOf(504, 503, 505), d)
    private fun pieza(i: Int, id: Int, donde: Long) = EnMochila(i, id, if (donde == 2L) 4 else 5, 1, donde, 4)
    private fun build(id: String, clase: String) = Build(id, id, listOf(clase), "", emptyList(), emptyList(), equipoCompleto = listOf(
        EquipoDeFase("prueba", 60, 80, listOf(PiezaDeBuild(RanuraDeBuild.CALZADO, SANDALIAS, emptyList(), "")), emptyList())))
    private val eqK = listOf(pieza(1, 1463, 0x02L), pieza(2, 2316, 0x10L), pieza(3, 2505, 0x04L))
    private val eqC = listOf(pieza(1, 1119, 0x02L), pieza(2, 2105, 0x20L), pieza(3, 2316, 0x10L), pieza(4, 2505, 0x04L))
    private val caballero = Luchador.armar(70, Atributos(79, 9, 48, 1, 31, 1), HpDeClase.estimar("Knight", 70, 48).toInt(), emptyMap(), eqK, d, "Knight")
    private val cruzado = Luchador.armar(70, Atributos(58, 7, 71, 9, 29, 1), HpDeClase.estimar("Crusader", 70, 71).toInt(), emptyMap(), eqC, d, "Crusader")
    private val habK = listOf(56 to 10, 57 to 10, 5 to 10).mapNotNull { (id, n) -> d.habilidad(id, n, "") }
    private val habC = listOf(253 to 10, 5 to 10).mapNotNull { (id, n) -> d.habilidad(id, n, "") }

    /** Lanza lleva el grupo y busca las Sandalias; Escudo, el tanque, las busca o ya las lleva ([escudoBusca]). */
    private fun integrantes(escudoBusca: Boolean = false, zeny: Long? = null, farmar: Boolean = true) = listOf(
        PlanDeFarmeo.Integrante("Lanza", caballero, "Knight", build("k", "Knight"), eqK, lider = true, habilidades = habK,
            spMax = SpDeClase.estimar("Knight", 70, 1).toInt(), pocion = pocion, farmarPorConta = farmar),
        PlanDeFarmeo.Integrante("Escudo", cruzado, "Crusader", build("c", "Crusader"), if (escudoBusca) eqC else eqC + pieza(5, SANDALIAS, 0x40L), tanque = true,
            habilidades = habC, spMax = SpDeClase.estimar("Crusader", 70, 9).toInt(), pocion = pocion, farmarPorConta = farmar, zeny = zeny),
    )
    private fun grupo(l: List<PlanDeFarmeo.Integrante>) = l.map { i ->
        CazaEnGrupo.Miembro(i.nombre, i.yo, tanque = i.tanque, ataca = !i.apoyo, habilidades = i.habilidades, spMax = i.spMax)
    }
    private fun listas(l: List<PlanDeFarmeo.Integrante>) = l.associate { it.nombre to PlanDeFarmeo.piezas(it, d) }
    private fun de(s: PlanDeFarmeo.Salida, q: String) = s.aportes.filter { it.pieza.quien == q }.sumOf { it.porHora }
    private fun juntos(l: List<PlanDeFarmeo.Integrante>, comun: Boolean) =
        assertNotNull(PlanDeFarmeo.juntos("mjolnir_01", l, listas(l), grupo(l), comun, d, null, true, 1.0))

    @Test fun `con la bolsa comun recoge solo quien busca la pieza, y le toca todo lo que mata el grupo`() {
        val l = integrantes()
        assertEquals(listOf(SANDALIAS), listas(l).getValue("Lanza").map { it.itemId })
        assertTrue(listas(l).getValue("Escudo").isEmpty())
        val s = juntos(l, comun = true)
        assertEquals(setOf("Lanza"), s.recogen)
        assertFalse(s.enBolsaComun)
        // Antes le tocaba 1 de cada 2 (la bolsa común entre los dos): ahora, todas.
        val antes = sinQueSalteElTurno { juntos(l, comun = true) }
        assertEquals(setOf("Lanza"), antes.recogen, "la recogida se apaga igual (v1.372)")
        assertEquals(de(antes, "Lanza") * 2, de(s, "Lanza"), 1e-9)
        val t = s.texto(d)
        println(t)
        assertTrue(t.startsWith("Monte Mjolnir (01) · en grupo · Lanza: Sandalias [1] (una cada "), t)
        assertTrue(t.endsWith(" · recoge solo Lanza (Bolsa común: lo que mata cualquiera del grupo va a quien recoge)"), t)
        // Si lo medido dice que el juego no salta el turno, la salida no lo promete (v1.372).
        sinQueSalteElTurno {
            assertTrue(antes.texto(d).endsWith(" · recoge solo Lanza (a los demás se les apaga la recogida; lo medido hasta ahora: el juego les sigue dando su " +
                "turno de la Bolsa común)"), antes.texto(d))
        }
    }

    @Test fun `si la buscan todos recogen todos, y entre los dos cae lo mismo`() {
        val uno = juntos(integrantes(), comun = true)
        val dos = juntos(integrantes(escudoBusca = true), comun = true)
        assertTrue(dos.recogen.isEmpty(), "vacío = recogen todos, como siempre")
        assertEquals("", dos.recogida())
        assertEquals(de(dos, "Lanza"), de(dos, "Escudo"), 1e-9)
        assertEquals(de(uno, "Lanza"), dos.piezasHora, 1e-9)
    }

    @Test fun `el que se quedo sin zeny sigue recogiendo`() {
        // Con menos de 20.000 z no cede su parte (con ella paga sus pociones): recogen los dos y a Lanza le toca la mitad.
        assertEquals(20_000L, PlanDeFarmeo.ZENY_PARA_CEDER)
        val corto = juntos(integrantes(zeny = PlanDeFarmeo.ZENY_PARA_CEDER - 1), comun = true)
        assertTrue(corto.recogen.isEmpty())
        assertEquals(de(juntos(integrantes(), comun = true), "Lanza") / 2, de(corto, "Lanza"), 1e-9)
        // Con el zeny justo, o sin saberlo todavía, cede.
        assertEquals(setOf("Lanza"), juntos(integrantes(zeny = PlanDeFarmeo.ZENY_PARA_CEDER), comun = true).recogen)
        assertEquals(setOf("Lanza"), juntos(integrantes(zeny = null), comun = true).recogen)
        // Entre tres: recogen el que busca y el corto de zeny; el otro cede.
        val l = integrantes(zeny = 10_000) + PlanDeFarmeo.Integrante("Filo", caballero, "Knight", build("k2", "Knight"), eqK + pieza(6, SANDALIAS, 0x40L),
            habilidades = habK, spMax = 300, pocion = pocion, zeny = 5_000_000)
        assertEquals(setOf("Lanza", "Escudo"), PlanDeFarmeo.quienesRecogen(l, listOf("lanza")))
        assertEquals(emptySet(), PlanDeFarmeo.quienesRecogen(l, emptyList()))
    }

    @Test fun `quien recoge, gana - es de quien mas dano le hizo al monstruo`() {
        val l = integrantes(escudoBusca = true)
        val s = juntos(l, comun = false)
        // Lo que mide el motor cazando como en la salida (solo a los monstruos de la pieza): la parte del daño de cada uno en cada monstruo suma 1.
        val r = assertNotNull(CazaEnGrupo.rendimiento("mjolnir_01", grupo(l), d, null, true, 1.0, s.ignorar.toSet()))
        for (mob in r.abatesPorMonstruo.keys) assertEquals(1.0, r.parteDelDano.values.sumOf { it[mob] ?: 0.0 }, 1e-9)
        val parteDeLanza = r.parteDelDano.getValue("Lanza").getValue(COCO)
        assertTrue(parteDeLanza > 0.5, "el Caballero le hace más daño al Coco que el Cruzado: $parteDeLanza")
        assertTrue(s.recogen.isEmpty(), "sin la bolsa común la recogida no cambia a quién le llega")
        // A cada uno, por su parte del daño (antes, la mitad para cada uno de los que pegan).
        val total = de(s, "Lanza") + de(s, "Escudo")
        assertEquals(parteDeLanza, de(s, "Lanza") / total, 1e-9)
        assertEquals(juntos(l, comun = true).piezasHora, total, 1e-9)
        // El que solo apoya no hace daño: con «Quien recoge, gana» no se queda con nada; con la bolsa común, su turno.
        val conApoyo = l + PlanDeFarmeo.Integrante("Cura", cruzado, "Crusader", build("c2", "Crusader"), eqC, apoyo = true, habilidades = habC, spMax = 300, pocion = pocion)
        assertEquals(listOf(SANDALIAS), listas(conApoyo).getValue("Cura").map { it.itemId })
        assertEquals(0.0, de(juntos(conApoyo, comun = false), "Cura"))
        val comun = juntos(conApoyo, comun = true)
        assertEquals(de(comun, "Lanza"), de(comun, "Cura"), 1e-9)
        assertTrue(de(comun, "Cura") > 0)
    }

    @Test fun `cada uno en su zona con la bolsa comun - todos cazan lo de la pieza y cae para quien recoge`() {
        val l = integrantes()
        // Sin la bolsa común («Quien recoge, gana») Escudo no busca nada: caza su zona igual (v1.378; antes, con el líder), todo el mapa, y lo que cae
        // para Lanza es lo que mata él.
        val sinBolsa = assertNotNull(PlanDeFarmeo.enSuZona("mjolnir_01", l, listas(l), grupo(l), d, null, true, 1.0))
        assertEquals(setOf("Escudo"), sinBolsa.farmean)
        assertTrue(sinBolsa.objetivosDe.isEmpty() && sinBolsa.ignorarDe.isEmpty() && PlanDeFarmeo.ignorarDe("Escudo", sinBolsa) == null)
        assertEquals(EditarConfig.FARMAR, PlanDeFarmeo.modoDe("Escudo", sinBolsa, true))
        assertEquals(listOf("Lanza"), sinBolsa.aportes.map { it.pieza.quien })
        val s = assertNotNull(PlanDeFarmeo.enSuZona("mjolnir_01", l, listas(l), grupo(l), d, null, true, 1.0, enBolsaComun = true))
        println(s.texto(d))
        assertTrue(s.enBolsaComun)
        assertEquals(PlanDeFarmeo.Modo.SOLO, s.modo)
        // Escudo no busca nada, pero farmea su zona cazando lo que suelta la pieza de Lanza; el líder no se separa.
        assertEquals(setOf("Escudo"), s.farmean)
        assertEquals(listOf(COCO), s.objetivosDe.getValue("Escudo"))
        assertFalse(COCO in s.ignorarDe.getValue("Escudo"))
        // El líder (y los que sigan con él) cazan también solo a los monstruos de la pieza.
        assertFalse(COCO in s.ignorar)
        assertTrue(s.ignorar.isNotEmpty())
        // Recoge solo Lanza: le toca lo que mata él y lo que mata Escudo en su zona. Más que yendo juntos.
        assertEquals(setOf("Lanza"), s.recogen)
        assertEquals(listOf("Lanza"), s.aportes.map { it.pieza.quien })
        val enGrupo = juntos(l, comun = true)
        assertTrue(s.piezasHora > enGrupo.piezasHora * 1.2, "${s.piezasHora} contra ${enGrupo.piezasHora}")
        assertTrue(s.piezasHora > sinBolsa.piezasHora, "${s.piezasHora} contra ${sinBolsa.piezasHora}")
        assertTrue(s.abatesHora > enGrupo.abatesHora)
        val t = s.texto(d)
        assertTrue("cada uno en su zona: Escudo (solo Coco)" in t && "recoge solo Lanza" in t, t)
        // Lo que va en el bot de cada uno.
        assertEquals(EditarConfig.FARMAR, PlanDeFarmeo.modoDe("Escudo", s, true))
        assertEquals(EditarConfig.SEGUIR, PlanDeFarmeo.modoDe("Lanza", s, true))
        assertEquals(s.ignorarDe.getValue("Escudo"), PlanDeFarmeo.ignorarDe("escudo", s))
    }

    @Test fun `al elegir, con la bolsa comun va cada uno en su zona sin cambiar la regla`() {
        val l = integrantes()
        fun elegir(modo: PlanDeFarmeo.Modo, comun: Boolean) = PlanDeFarmeo.evaluar(l, grupo(l), modo, comun, 70, d, null, true).salida
        val zona = assertNotNull(elegir(PlanDeFarmeo.Modo.SOLO, comun = true))
        assertTrue(zona.enBolsaComun && zona.modo == PlanDeFarmeo.Modo.SOLO && zona.recogen == setOf("Lanza"), zona.texto(d))
        // Sin la bolsa común, igual: cada uno en su zona, aunque solo busque el líder (v1.378; antes, en grupo). Recogen todos.
        val sinBolsa = assertNotNull(elegir(PlanDeFarmeo.Modo.SOLO, comun = false))
        assertTrue(!sinBolsa.enBolsaComun && sinBolsa.modo == PlanDeFarmeo.Modo.SOLO && sinBolsa.farmean == setOf("Escudo") && sinBolsa.recogen.isEmpty(), sinBolsa.texto(d))
        // «En grupo» sigue en grupo, con la recogida dirigida.
        val grupo = assertNotNull(elegir(PlanDeFarmeo.Modo.GRUPO, comun = true))
        assertTrue(grupo.modo == PlanDeFarmeo.Modo.GRUPO && grupo.recogen == setOf("Lanza"))
        // Si el juego no salta el turno de quien tiene la recogida apagada, el reparto de antes: entre todos.
        val antes = sinQueSalteElTurno { assertNotNull(elegir(PlanDeFarmeo.Modo.GRUPO, comun = true)) }
        assertEquals(setOf("Lanza"), antes.recogen, "la recogida se apaga igual (v1.372)")
        assertEquals(antes.piezasHora * 2, grupo.piezasHora, 1e-9)
    }

    @Test fun `quien deja la recogida encendida`() {
        val recogen = setOf("Lanza")
        // En la salida con la bolsa común: solo los que recogen.
        assertTrue(RecogidaDirigida.enciende("lanza ", recogen, enLaSalida = true, botinComun = true))
        assertFalse(RecogidaDirigida.enciende("Escudo", recogen, enLaSalida = true, botinComun = true))
        // Fuera de la salida (otro mapa, en su plaza, sin salida), sin la bolsa común o si recogen todos: encendida, como siempre.
        assertTrue(RecogidaDirigida.enciende("Escudo", recogen, enLaSalida = false, botinComun = true))
        assertTrue(RecogidaDirigida.enciende("Escudo", recogen, enLaSalida = true, botinComun = false))
        assertTrue(RecogidaDirigida.enciende("Escudo", emptySet(), enLaSalida = true, botinComun = true))
        assertTrue(RecogidaDirigida.enciende("Escudo", null, enLaSalida = true, botinComun = true))
        // Y si lo medido dice que el juego no salta el turno, igual (v1.372: en la v1.371 todos volvían a recoger).
        sinQueSalteElTurno { assertFalse(RecogidaDirigida.enciende("Escudo", recogen, enLaSalida = true, botinComun = true)) }
    }

    @Test fun `el vigia - mide lo que le llega a cada uno desde que su recogida quedo como esta`() {
        val v = RecogidaDirigida.Vigia()
        val min = 60_000L
        // Recién apagada: lo que ya venía en camino no cuenta. Pasado el minuto se empieza a contar desde lo que lleva.
        v.mirar("Escudo", "mjolnir_01", true, 100, 0)
        v.mirar("Escudo", "mjolnir_01", true, 130, 30_000)
        assertTrue(v.medidas().isEmpty())
        v.mirar("Escudo", "mjolnir_01", true, 140, 1 * min)
        v.mirar("escudo ", "mjolnir_01", true, 143, 5 * min)
        assertEquals(listOf(RecogidaDirigida.Medida("Escudo", true, 3, 4 * min)), v.medidas())
        assertEquals("Escudo (apagada): 3 en 4 min", RecogidaDirigida.textoDe(v.medidas()))
        // Encendida otra vez, o en otro mapa, se mide de nuevo; y si la cuenta de la sesión vuelve a empezar (otra conexión), desde ahí.
        v.mirar("Escudo", "mjolnir_01", false, 500, 6 * min)
        assertTrue(v.medidas().isEmpty())
        v.mirar("Escudo", "mjolnir_01", false, 520, 7 * min); v.mirar("Escudo", "mjolnir_01", false, 560, 9 * min)
        assertEquals(listOf(RecogidaDirigida.Medida("Escudo", false, 40, 2 * min)), v.medidas())
        v.mirar("Escudo", "moc_fild01", false, 560, 10 * min)
        assertTrue(v.medidas().isEmpty(), "en otro mapa lo que cae es otra cosa")
        v.mirar("Escudo", "moc_fild01", false, 3, 11 * min); v.mirar("Escudo", "moc_fild01", false, 9, 12 * min)
        assertEquals(listOf(RecogidaDirigida.Medida("Escudo", false, 6, 1 * min)), v.medidas())
        v.mirar("Escudo", "moc_fild01", false, 2, 13 * min)
        assertEquals(listOf(RecogidaDirigida.Medida("Escudo", false, 0, 0)), v.medidas())
        // Cada uno con su cuenta; el que sale de la salida, fuera.
        v.mirar("Filo", "moc_fild01", true, 9_000, 13 * min)
        v.dejar("ESCUDO")
        assertTrue(v.medidas().isEmpty())
        v.olvidar()
    }

    @Test fun `lo recogido de los monstruos del mapa`() {
        val b = Botin()
        val delMapa = ConfigDeRol.botinDelMapa("mjolnir_01@c2", d)
        assertTrue(SANDALIAS in delMapa)
        b.agregar(SANDALIAS, 1); b.agregar(delMapa.first { it != SANDALIAS }, 4); b.agregar(501, 30)
        assertEquals(if (501 in delMapa) 35L else 5L, b.de(delMapa))
        assertEquals(0L, Botin().de(delMapa))
    }

    @Test fun `en el grupo que lleva otra de tus cuentas, igual`() {
        val l = integrantes()
        val o = assertNotNull(CazaPorSuCuenta.elegirEnGrupo(70, d, null, CazaPorSuCuenta.EquipoDelGrupo(l, grupo(l), botinComun = true), null, null) { _, _ -> null }.objetivo)
        assertEquals(CazaPorSuCuenta.Tipo.EQUIPO, o.tipo)
        assertEquals(setOf("Lanza"), o.recogen)
        assertTrue(" · recoge solo Lanza (Bolsa común: lo que mata cualquiera del grupo va a quien recoge)" in o.texto, o.texto)
        // Sin la bolsa común, o quien juega sola (un grupo de una): recogen todos.
        val sin = assertNotNull(CazaPorSuCuenta.elegirEnGrupo(70, d, null, CazaPorSuCuenta.EquipoDelGrupo(l, grupo(l), botinComun = false), null, null) { _, _ -> null }.objetivo)
        assertTrue(sin.recogen.isEmpty() && "recoge" !in sin.texto, sin.texto)
    }

    // ── El Pase de Batalla, cada uno en su zona ──

    private fun delPase(l: List<PlanDeFarmeo.Integrante>, mob: Int = COCO): PilotoDelPase.Mapa {
        val g = grupo(l)
        return assertNotNull(PilotoDelPase.mapaPara(mob, 70, d, null) { mapa, ignorar ->
            CazaEnGrupo.rendimiento(mapa, g, d, null, true, 1.0, ignorar)?.let { it.abatesHora to it.riesgo } })
    }

    @Test fun `el pase con cada uno en su zona - entre todos matan mas`() {
        val l = integrantes()
        val m = delPase(l)
        assertEquals("mjolnir_01", m.mapa)
        val z = assertNotNull(PilotoDelPase.enZonas(COCO, m, l, grupo(l), d, null, true))
        println(z)
        // El líder no se separa; Escudo caza su zona, con el mismo filtro del grupo.
        assertEquals(setOf("Escudo"), z.farmean)
        assertEquals(m.abatesHora, z.juntos)
        assertTrue(z.abatesHora >= z.juntos * 1.1, "$z")
        assertTrue(z.riesgo.orden <= Riesgo.POCIONES.orden)
        // Lo que matan: él solo en su zona más el líder solo, los dos solo al Coco.
        val ignora = m.ignorar.toSet()
        val suma = l.sumOf { c -> MotorDeCaza.rendimiento("mjolnir_01", c.yo, d, null, ignora, pocion, 1.0, null, c.habilidades, c.spMax)!!.abatesHora } *
            PilotoDelPase.parteDe(COCO, "mjolnir_01", ignora, d)
        assertEquals(suma, z.abatesHora, suma * 0.02)
    }

    @Test fun `el pase va en grupo solo si nadie puede separarse`() {
        val l = integrantes()
        val m = delPase(l)
        // Sin «Farmar por conta própria» en su bot.
        val sinFarmar = integrantes(farmar = false)
        assertNull(PilotoDelPase.enZonas(COCO, m, sinFarmar, grupo(sinFarmar), d, null, true))
        // El que solo apoya no se separa (ni el líder): con el líder y un apoyo, nadie.
        val conApoyo = l.map { if (it.lider) it else it.copy(apoyo = true) }
        assertNull(PilotoDelPase.enZonas(COCO, m, conApoyo, grupo(conApoyo), d, null, true))
        // Uno solo no es un grupo.
        assertNull(PilotoDelPase.enZonas(COCO, m, l.take(1), grupo(l.take(1)), d, null, true))
        // Aunque la cuenta diga que separados matan menos, cada uno en su zona: es lo elegido (v1.378; antes, juntos).
        assertEquals(setOf("Escudo"), PilotoDelPase.enZonas(COCO, m.copy(abatesHora = m.abatesHora * 10), l, grupo(l), d, null, true)?.farmean)
        // Donde solo no aguanta (un mapa de mucho más nivel), también, y se dice (v1.378; antes, con el líder).
        val duro = d.mapas.keys.firstOrNull { mapa ->
            val mob = d.mapas[mapa]!!.spawn.firstOrNull()?.first ?: return@firstOrNull false
            l.drop(1).all { c -> MotorDeCaza.rendimiento(mapa, c.yo, d, null, emptySet(), pocion, 1.0, null, c.habilidades, c.spMax)?.riesgo?.let { it.orden > Riesgo.POCIONES.orden } == true } &&
                d.monstruos[mob] != null
        }
        if (duro != null) {
            val mob = d.mapas[duro]!!.spawn.first().first
            val todos = d.mapas[duro]!!.spawn.map { it.first }.toSet() - mob
            // Con todo el mapa por cazar (nada ignorado).
            val z = assertNotNull(PilotoDelPase.enZonas(mob, PilotoDelPase.Mapa(duro, 1.0, emptyList(), Riesgo.POCIONES), l, grupo(l), d, null, true), "$duro ${todos.size}")
            assertEquals(setOf("Escudo"), z.farmean)
            assertTrue(z.justos.any { it.quien == "Escudo" } && z.riesgo.orden > Riesgo.POCIONES.orden, "$duro: $z")
        }
    }

    // ── Las misiones que caza el grupo y los cursos del Eden de cada uno ──

    private val JELLOPY = 909
    private fun objetivo(item: Int?, lleva: Long, total: Long, mob: Int? = null) =
        Objetivo(if (item != null) "juntar-$item" else "matar-$mob", "", lleva, total, "mjolnir_01", null, item)
    private fun mision(id: String, vararg objetivos: Objetivo, aceptada: Boolean = true, lista: Boolean = false, origen: String = "") =
        Mision(id, id, "", origen, if (lista) "pronta" else "em-andamento", aceptada, lista, true, false, 0, "", null, objetivos.toList(), emptyList())

    @Test fun `lo que pide juntar una mision lo recogen solo los que lo juntan`() {
        val grupo = listOf("Lanza" to 5_000_000L, "Escudo" to 5_000_000L, "Filo" to null, "Cura" to 3_000_000L)
        val curso = mision("curso-3", objetivo(JELLOPY, 4, 10), origen = "eden")
        // El curso del Eden de Escudo: recoge solo él, lo mate quien lo mate. El líder también cede.
        assertEquals(setOf("Escudo"), RecogidaDirigida.paraJuntar(JELLOPY, "Escudo", mapOf("Escudo" to listOf(curso)), grupo))
        // Aunque su lista todavía no haya llegado: es el dueño de la misión que caza el piloto.
        assertEquals(setOf("Escudo"), RecogidaDirigida.paraJuntar(JELLOPY, "escudo ", emptyMap(), grupo))
        // Filo tiene a medias otra que pide lo mismo: recogen los dos (por turnos entre ellos).
        val otra = mision("contrato", objetivo(null, 3, 30, mob = COCO), objetivo(JELLOPY, 0, 5))
        assertEquals(setOf("Escudo", "Filo"), RecogidaDirigida.paraJuntar(JELLOPY, "Escudo", mapOf("Escudo" to listOf(curso), "Filo" to listOf(otra)), grupo))
        // No cuenta la que ya juntó lo suyo, la que está lista para entregar, la que no aceptó ni la que pide otro objeto o solo matar.
        val yaEsta = listOf(mision("a", objetivo(JELLOPY, 5, 5)), mision("b", objetivo(JELLOPY, 1, 5), lista = true), mision("c", objetivo(JELLOPY, 0, 5), aceptada = false),
            mision("d", objetivo(SANDALIAS, 0, 1)), mision("e", objetivo(null, 0, 30, mob = COCO)))
        assertTrue(RecogidaDirigida.juntan(JELLOPY, mapOf("Filo" to yaEsta)).isEmpty())
        assertEquals(setOf("Escudo"), RecogidaDirigida.paraJuntar(JELLOPY, "Escudo", mapOf("Filo" to yaEsta), grupo))
        // El que se quedó sin zeny sigue recogiendo (con su parte paga sus pociones).
        assertEquals(setOf("Escudo", "Cura"), RecogidaDirigida.paraJuntar(JELLOPY, "Escudo", emptyMap(), grupo.map { if (it.first == "Cura") "Cura" to 1_000L else it }))
        // Lo que junta quien no caza con el grupo no cambia quién recoge aquí; sin dueño conocido y sin nadie más que lo junte, recogen todos.
        assertEquals(setOf("Escudo"), RecogidaDirigida.paraJuntar(JELLOPY, "Escudo", mapOf("OtraCuenta" to listOf(otra)), grupo))
        assertTrue(RecogidaDirigida.paraJuntar(JELLOPY, "", mapOf("OtraCuenta" to listOf(otra)), grupo).isEmpty())
        // Si lo juntan todos: todos, como siempre. Y si lo medido dice que el juego no salta el turno, sigue recogiendo solo él (v1.372).
        assertTrue(RecogidaDirigida.paraJuntar(JELLOPY, "Lanza", grupo.associate { it.first to listOf(otra) }, grupo).isEmpty())
        sinQueSalteElTurno { assertEquals(setOf("Escudo"), RecogidaDirigida.paraJuntar(JELLOPY, "Escudo", mapOf("Escudo" to listOf(curso)), grupo)) }
    }

    @Test fun `la mision con cada uno en su zona - en su mapa, con lo que ignora el lider`() {
        val l = integrantes()
        val m = delPase(l)
        // El mapa lo eligió el piloto de misiones: la cuenta del grupo junto ahí, con su filtro, es la del pase para ese mapa.
        val juntos = assertNotNull(PilotoDelPase.juntos(COCO, "mjolnir_01", m.ignorar, grupo(l), d, null, true))
        assertEquals(m.abatesHora, juntos.abatesHora, 1e-6)
        assertEquals(m.riesgo, juntos.riesgo)
        assertEquals(PilotoDelPase.enZonas(COCO, m, l, grupo(l), d, null, true), PilotoDelPase.enZonas(COCO, juntos, l, grupo(l), d, null, true))
        // Lo que pide juntar un objeto que cae de varios no tiene un solo monstruo: cuenta todo lo que no se ignora.
        assertEquals(1.0, PilotoDelPase.parteDe(null, "mjolnir_01", m.ignorar.toSet(), d))
        val todo = assertNotNull(PilotoDelPase.juntos(null, "mjolnir_01", m.ignorar, grupo(l), d, null, true))
        assertTrue(todo.abatesHora >= juntos.abatesHora)
        val z = assertNotNull(PilotoDelPase.enZonas(null, todo, l, grupo(l), d, null, true))
        assertEquals(setOf("Escudo"), z.farmean)
        assertTrue(z.abatesHora >= todo.abatesHora * 1.1, "$z")
        // Un mapa que el motor no conoce: sin cuenta, van juntos.
        assertNull(PilotoDelPase.juntos(COCO, "no_existe", emptyList(), grupo(l), d, null, true))
    }
}
