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
 * v1.358 (Angel, con la v309: «revisa a fondo el porque la app menciona "a ninguna de su grupo le falta una pieza de su build"» y «Pero grin es
 * arquero, no tanke»): GrinSluner (Cazador) y MordeSlime (Sacerdote que solo apoya), con lo que llevaban puesto en su informe. Sus piezas se
 * valoraban como si cada uno cazara solo y recibiera los golpes: una runa de DEF +3 le pesaba más que la Dactilera, que le sube la EXP.
 */
class ElPapelDeCadaUnoV358Test {
    private val d = DatosDelJuego.delRecurso()
    private val DACTILERA = 2619; private val MORFEO = 2518
    private var n = 0
    private fun p(id: Int, donde: Long, refino: Int = 0, vararg runas: Runa, cantidad: Int = 1) = EnMochila(++n, id, 5, cantidad, donde, refino, runas = runas.toList())

    private val cazador = d.builds.first { it.id == "cacador-dex" }
    private val cura = d.builds.first { it.id == "sacerdote-critico" }
    /** Arco del Edén III, Uniforme del Edén IV, Manto de Vali +2, Botas de Vidar +4, Diadema de Fricca, gafas, nariz, Anillo de oro y Anillo de diamantes (DEF +3). */
    private val deGrin = listOf(p(18106, 34), p(15031, 16), p(2517, 4, 2, Runa(172, 6, 2)), p(2418, 64, 4, Runa(24, 3, 1)), p(5124, 256, 0, Runa(16, 1, 0), Runa(22, 3, 1)),
        p(2243, 512), p(2262, 1, 0, Runa(20, 3, 1), Runa(12, 8, 0)), p(2610, 8, 0, Runa(12, 31, 2), Runa(1, 169, 2)), p(2613, 128, 0, Runa(20, 3, 1)), p(1752, 32768, cantidad = 3000))
    /** Cetro del Edén III, Broquel de piedra +8, Uniforme del Edén IV, Manto de Vali +3, Botas de Vidar +2, Diadema de Fricca +3, Correa de Matyr y Anillo de diamantes. */
    private val deMorde = listOf(p(1658, 2), p(2114, 32, 8, Runa(12, 20, 1)), p(15031, 16), p(2517, 4, 3, Runa(10, 2, 0)), p(2418, 64, 2, Runa(16, 2, 1), Runa(20, 3, 1)),
        p(5124, 256, 3, Runa(2, 7, 0)), p(2243, 512), p(5113, 1, 0, Runa(12, 16, 1)), p(2618, 8, 0, Runa(170, 1, 0), Runa(20, 2, 0)),
        p(2613, 128, 0, Runa(172, 1, 0), Runa(18, 2, 0), Runa(170, 4, 1)))
    private val grin = Luchador.armar(94, Atributos(1, 73, 30, 14, 93, 36), 7102, emptyMap(), deGrin, d, "Hunter", sumarEquipo = true, nivelClase = 50)
    private val morde = Luchador.armar(92, Atributos(85, 70, 30, 1, 25, 42), 6160, emptyMap(), deMorde, d, "Priest", sumarEquipo = true, nivelClase = 50)
    private val doble = listOf(d.habilidad(46, 10, "Disparo Doble")!!)
    private val pocion = Pociones.de(listOf(504, 503, 505), d)

    private fun perfil(q: String, clase: Int, l: Luchador, arma: String, apoyo: Boolean = false, build: String? = null) =
        PerfilDeCombate(q, clase, l.nivel, l.atributos, l.hpMax, arma, emptyMap(), soloApoyo = apoyo, buildId = build)
    private val papeles = DecisorDeRoles.asignar(listOf(perfil("GrinSluner", 11, grin, "Bow", build = "cacador-dex"), perfil("MordeSlime", 8, morde, "Mace", apoyo = true, build = "sacerdote-critico")))
    private val papelDeGrin = PapelParaElEquipo.enGrupo("GrinSluner", papeles)
    private val papelDeMorde = PapelParaElEquipo.enGrupo("MordeSlime", papeles)

    /** Lo que valen las piezas de cada uno en el Sótano de la Torre del Reloj (3), donde cazaban, con el papel que se le da. */
    private fun medir(deGrin: PapelParaElEquipo, deMorde: PapelParaElEquipo) {
        PesosDeRunas.guardar("cacador-dex", PesosDeRunas.medir(grin, "alde_dun03", d, null, emptySet(), pocion, 1.0, doble, 682, deGrin.recibeGolpes, deGrin.atacantes)!!)
        val curar = PesosDeRunas.parteQueHaceFalta(Buffs.curas(morde, 7, 1259).porSeg, CazaEnGrupo.necesidadDeCura("alde_dun03", miembros, "MordeSlime", 7, d, null))
        PesosDeRunas.guardar("sacerdote-critico", PesosDeRunas.deApoyo(false, deMorde.recibeGolpes, morde, 7, 1259, curar))
    }
    /** Los dos con los buffs que da MordeSlime (Bendición, Aumentar AGI, Magníficat, Ángelus, Kyrie, Impositio y Gloria), como los cuenta la app. */
    private val miembros: List<CazaEnGrupo.Miembro> = run {
        val da = mapOf(28 to 7, 34 to 10, 29 to 10, 74 to 5, 33 to 2, 73 to 10, 66 to 5, 75 to 5).mapValues { Buffs.Dado(it.value, true) }
        val con = Buffs.deGrupo(listOf(Buffs.Persona("GrinSluner", grin, emptyMap(), emptyMap(), false, 682),
            Buffs.Persona("MordeSlime", Buffs.propios(morde, da, emptyMap()), da, emptyMap(), false, 1259)))
        listOf(CazaEnGrupo.Miembro("GrinSluner", con.getValue("GrinSluner"), habilidades = doble, spMax = 682, pocion = pocion, mochila = deGrin, zeny = 9_093_629),
            CazaEnGrupo.Miembro("MordeSlime", con.getValue("MordeSlime"), ataca = false, spMax = 1259, mochila = deMorde, zeny = 11_148_460))
    }
    private fun integrantes(botin: Double = 1.0) = listOf(
        PlanDeFarmeo.Integrante("GrinSluner", grin, "Hunter", cazador, deGrin, lider = true, habilidades = doble, spMax = 682, pocion = pocion, zeny = 9_093_629, botin = BonosDeBotin(botin)),
        PlanDeFarmeo.Integrante("MordeSlime", morde, "Priest", cura, deMorde, apoyo = true, spMax = 1259, zeny = 11_148_460))
    private fun faltan() = integrantes().associate { i -> i.nombre to PlanDeFarmeo.piezas(i, d).map { it.itemId } }
    /** Lo que ganan en su mejor mapa, para lo que cuesta salir (v1.357). */
    private val expMejor by lazy { PlanDeFarmeo.expDelMejorMapa(PlanificadorDeRuta.mapasPara(92, d, null).filter { AccesoDelGrupo.entran(it, 92, d, null) }, miembros, d, null, true)!! }
    private fun elegir(botin: Double, comun: Boolean, sinMedir: Boolean = false, expMejor: Double? = null) = CazaPorSuCuenta.elegirEnGrupo(92, d, null,
        CazaPorSuCuenta.EquipoDelGrupo(integrantes(botin), miembros, comun, sinMedir = sinMedir), null, null, true, expMejor = expMejor,
        proteger = { m, l -> Ignorados.proteger(l, m, miembros, d).ignorar.toSet() }) { m, ig -> CazaEnGrupo.rendimiento(m, miembros, d, null, true, 1.0, ig)?.let { it.abatesHora to it.riesgo } }

    private val comoVenia = EquipoDeBuild.soloLaBuild
    @Before fun soloLaBuild() { PesosDeRunas.olvidar(); EquipoDeBuild.soloLaBuild = true }
    @After fun comoEstaba() { PesosDeRunas.olvidar(); EquipoDeBuild.soloLaBuild = comoVenia }

    @Test fun `recibe los golpes el tanque o quien caza solo, y matan los que no son solo apoyo`() {
        assertEquals(PapelParaElEquipo(recibeGolpes = false, atacantes = 1), papelDeGrin)
        assertEquals(PapelParaElEquipo(recibeGolpes = false, atacantes = 1), papelDeMorde)
        assertEquals(PapelParaElEquipo(recibeGolpes = true, atacantes = 1), PapelParaElEquipo.SOLO)
        // Con un Caballero, él; y matan dos.
        val tres = DecisorDeRoles.asignar(listOf(perfil("GrinSluner", 11, grin, "Bow"), perfil("MordeSlime", 8, morde, "Mace", apoyo = true),
            PerfilDeCombate("Sir", 7, 90, Atributos(80, 40, 90, 1, 40, 1), 12_000, "TwoHandSword", emptyMap())))
        assertEquals(PapelParaElEquipo(true, 2), PapelParaElEquipo.enGrupo("Sir", tres))
        assertEquals(PapelParaElEquipo(false, 2), PapelParaElEquipo.enGrupo("GrinSluner", tres))
        // La líder que juegas a mano también mata, y el que no está en la cuenta no es el tanque.
        val conLiderAMano = DecisorDeRoles.asignar(listOf(perfil("GrinSluner", 11, grin, "Bow")), liderExterno = true)
        assertEquals(PapelParaElEquipo(false, 2), PapelParaElEquipo.enGrupo("GrinSluner", conLiderAMano, faltan = 1))
        assertEquals(PapelParaElEquipo(false, 1), PapelParaElEquipo.enGrupo("Nadie", emptyMap()))
    }

    @Test fun `con lo que llevan en el informe, al Cazador le falta la Dactilera`() {
        medir(papelDeGrin, papelDeMorde)
        // A MordeSlime, el Manto de Morfeo (y lo que su build pone delante desde la v1.364, que lo medido cuenta también lo de los mini jefes).
        assertEquals(listOf(DACTILERA), faltan()["GrinSluner"])
        assertTrue(MORFEO in faltan().getValue("MordeSlime"), "${faltan()}")
        // Y es verdad que rinde más: en lugar del Anillo de diamantes, más EXP por hora donde cazaban. La DEF +3 del anillo no le sube nada.
        fun exp(m: List<EnMochila>) = MotorDeCaza.rendimiento("alde_dun03", Luchador.armar(94, Atributos(1, 73, 30, 14, 93, 36), 7102, emptyMap(), m, d, "Hunter", sumarEquipo = true, nivelClase = 50),
            d, null, emptySet(), pocion, 1.0, null, doble, 682)!!.expHora
        fun anillo(x: EnMochila?) = deGrin.mapNotNull { if (it.itemId == 2613) x else it }
        assertTrue(exp(anillo(p(DACTILERA, 128))) > exp(deGrin) * 1.005)
        assertEquals(exp(deGrin), exp(anillo(p(2613, 128))), 0.001)
        // Lo demás que lleva está bien: nada de eso se cambia.
        assertNull(PlanDeFarmeo.piezas(integrantes().first(), d).firstOrNull { it.itemId != DACTILERA })
        // Como si recibiera los golpes (lo que hacía la app), nada: la runa de DEF +3 de su anillo pesaba más.
        medir(PapelParaElEquipo.SOLO, PapelParaElEquipo.SOLO)
        assertEquals(emptyList(), faltan()["GrinSluner"])
        assertFalse(MORFEO in faltan().getValue("MordeSlime"), "${faltan()}")
    }

    @Test fun `el grupo sale a buscarla, y dice cada cuanto cae`() {
        val NADIE = "a ninguna de su grupo le falta una pieza"
        medir(papelDeGrin, papelDeMorde)
        val sale = elegir(botin = 2.0, comun = false)
        val o = assertNotNull(sale.objetivo, sale.motivo)
        assertEquals(CazaPorSuCuenta.Tipo.EQUIPO, o.tipo)
        assertEquals(listOf(DACTILERA), o.piezas.map { it.pieza.itemId })
        assertTrue(o.texto.startsWith("Equipo: busca Dactilera para GrinSluner (una cada "), o.texto)
        // Sin el bono de botín y con la bolsa común no llega a una cada 5 horas: hasta la v1.359 no salía (y decía qué faltaba); desde la v1.360,
        // con «Farmear el equipo» encendido la busca igual, y dice cada cuánto cae.
        val lenta = assertNotNull(elegir(botin = 1.0, comun = true).objetivo)
        assertEquals(listOf(DACTILERA), lenta.piezas.map { it.pieza.itemId })
        // Con la bolsa común recoge solo GrinSluner (v1.371) y le toca todo lo que mata el grupo: una cada 5.9 h (antes, 1 de cada 2: 11.8 h).
        assertTrue(lenta.rinde < 0.2 && lenta.texto.startsWith("Equipo: busca Dactilera para GrinSluner (una cada 5.9 h)") &&
            lenta.texto.endsWith(" · recoge solo GrinSluner (Bolsa común: lo que mata cualquiera del grupo va a quien recoge)"), lenta.texto)
        assertEquals(setOf("GrinSluner"), lenta.recogen)
        val entreTodos = sinDirigirLaRecogida { assertNotNull(elegir(botin = 1.0, comun = true).objetivo) }
        assertTrue(entreTodos.texto.startsWith("Equipo: busca Dactilera para GrinSluner (una cada 1"), entreTodos.texto)
        // Lo de antes: al Cazador no le faltaba nada, y el grupo no salía (lo de MordeSlime no lo aguantan los dos).
        medir(PapelParaElEquipo.SOLO, PapelParaElEquipo.SOLO)
        val antes = elegir(botin = 2.0, comun = false)
        assertNull(antes.objetivo)
        assertTrue("GrinSluner: " !in antes.motivo && "Dactilera" !in antes.motivo, antes.motivo)
        assertTrue(NADIE in CazaPorSuCuenta.elegirEnGrupo(92, d, null, CazaPorSuCuenta.EquipoDelGrupo(integrantes().take(1), miembros.take(1), false), null, null, true) { _, _ -> null }.motivo)
    }

    @Test fun `lo que le mejora, como arquero, dice en cuanto se paga la EXP que cuesta`() {
        medir(papelDeGrin, papelDeMorde)
        assertTrue(PlanDeFarmeo.piezas(integrantes().first(), d).single().mejora!! > PlanDeFarmeo.SIN_MEDIR)
        // Para quien la recoge y con el bono, la devuelve a tiempo: sale.
        val sale = elegir(botin = 2.0, comun = false, expMejor = expMejor)
        assertEquals(listOf(DACTILERA), assertNotNull(sale.objetivo, sale.motivo).piezas.map { it.pieza.itemId })
        assertTrue("menos de EXP que en su mejor mapa; lo que mejora la devuelve en ≈ " in sale.objetivo!!.texto, sale.objetivo!!.texto)
        // En la bolsa común y sin el bono tarda más en pagarse: hasta la v1.359 no salía («no compensa»); desde la v1.360 sale y lo dice.
        val cara = assertNotNull(elegir(botin = 1.0, comun = true, expMejor = expMejor).objetivo)
        assertTrue("menos de EXP que en su mejor mapa; lo que mejora la devuelve en ≈ " in cara.texto, cara.texto)
    }

    @Test fun `sin medir lo que valen sus piezas no dice que no falta nada`() {
        // Recién conectada: con los pesos de siempre, la DEF pesa igual para todos y al Cazador no le sale ninguna.
        fun grupoDeUno(sinMedir: Boolean) = CazaPorSuCuenta.elegirEnGrupo(92, d, null,
            CazaPorSuCuenta.EquipoDelGrupo(integrantes().take(1), miembros.take(1), false, sinMedir = sinMedir), null, null, true) { _, _ -> null }.motivo
        assertEquals("Equipo: todavía mido lo que vale cada pieza para cada personaje (tarda unos minutos al conectar); después elijo qué buscar.", grupoDeUno(true))
        // Lo mismo quien caza sola.
        val sola = CazaPorSuCuenta.elegir("GrinSluner", 94, d, null, CazaPorSuCuenta.Equipo(integrantes().first(), miembros.first(), sinMedir = true), null, null) { _, _ -> null }
        assertTrue(sola.motivo.startsWith("Equipo: todavía mido lo que vale cada pieza"), sola.motivo)
        // Con MordeSlime, que con esos pesos puede tener ya alguna pieza por buscar (desde la v1.364 su build pone delante lo de los mini jefes): dice
        // que todavía mide o cuál es y por qué no sale, nunca que no falta nada.
        val deLosDos = elegir(2.0, comun = false, sinMedir = true).motivo
        assertTrue(deLosDos.startsWith("Equipo: todavía mido lo que vale cada pieza") || deLosDos.startsWith("Equipo: Por farmear: "), deLosDos)
        // Con todo medido y sin piezas, lo de siempre.
        medir(PapelParaElEquipo.SOLO, PapelParaElEquipo.SOLO)
        assertEquals("Equipo: a ninguna de su grupo le falta una pieza de su build que caiga de monstruos y rinda más que lo que lleva.", grupoDeUno(false))
    }
}
