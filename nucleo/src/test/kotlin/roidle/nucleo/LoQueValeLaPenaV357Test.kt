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
 * v1.357 (Angel, con la v307: «Solo para que veas desde hace cuánto tiempo sigue farmeando el mismo equipo y cuánto tardó el otro grupo en cambiar de
 * mapa»), con lo que llevaban puesto sus personajes en ese informe, a las 2:27:
 * - Draus y SandSliner llevaban más de una hora y media en la Esfinge (F2) por una segunda Correa de Matyr que a Draus no le mejoraba nada, con la
 *   cuarta parte de la EXP de su mejor mapa. Solo se busca lo que mejora, y si lo que mejora devuelve la EXP que cuesta ([PlanDeFarmeo.Salida.compensa]).
 * - GrinSluner y MordeSlime pasaron media hora en la Mazmorra de gremio subterránea: el Monasterio maldito (3) les daba más del doble, pero los mapas se
 *   medían con la flecha que llevaba puesta y no con la que la app le pondría en cada uno ([CazaEnGrupo.Miembro.en]), y no se cambiaba antes de 30 min
 *   ([EleccionDeMapa.espera]).
 */
class LoQueValeLaPenaV357Test {
    private val d = DatosDelJuego.delRecurso()
    private val CORREA = 2618; private val ROSARIO = 2608; private val VALI = 2517; private val VIDAR = 2418; private val MANTO_EDEN = 2571
    private val EDEN_3 = d.objetos.first { it.nombre == "Uniforme del Edén III" }.id
    private val EDEN_4 = d.objetos.first { it.nombre == "Uniforme del Edén IV" }.id
    private val FLECHA_SOMBRIA = 1767; private val FLECHA_SAGRADA = 1772; private val FLECHA_DE_FUEGO = 1752
    private val pocion = Pociones.de(listOf(504, 503, 505), d)
    private var n = 0
    private fun p(id: Int, donde: Int, refino: Int = 0, runas: List<Runa> = emptyList(), cantidad: Int = 1) =
        EnMochila(++n, id, 5, cantidad, donde.toLong(), refino, runas = runas)
    private fun build(id: String) = d.builds.first { it.id == id }

    private var soloAntes = false
    @Before fun conSoloLaBuild() { soloAntes = EquipoDeBuild.soloLaBuild; EquipoDeBuild.soloLaBuild = true; PesosDeRunas.olvidar(); ArmaQueCae.olvidar() }
    @After fun comoEstaba() { EquipoDeBuild.soloLaBuild = soloAntes; PesosDeRunas.olvidar(); ArmaQueCae.olvidar() }

    // ── Los dos grupos, como estaban ──

    private fun deDraus(capa: Int = MANTO_EDEN) = listOf(p(1807, 2, 10), p(2103, 32, 5), p(EDEN_3, 16, 5), p(capa, 4), p(2404, 64, 7), p(2216, 256, 7), p(5005, 512),
        p(CORREA, 8, 0, listOf(Runa(20, 8, 2))), p(ROSARIO, 128))
    private fun deGrin(flecha: Int, capa: Int = VALI) = listOf(p(VIDAR, 64, 4, listOf(Runa(24, 3, 1))), p(5124, 256, 0, listOf(Runa(16, 1, 0), Runa(22, 3, 1))),
        p(2262, 1, 0, listOf(Runa(20, 3, 1), Runa(12, 8, 0))), p(2610, 8, 0, listOf(Runa(12, 31, 2), Runa(1, 169, 2))), p(2613, 128, 0, listOf(Runa(20, 3, 1))),
        p(18106, 34), p(EDEN_4, 16), p(capa, 4), p(flecha, 32768, 0, emptyList(), 8000))
    private fun deMorde(capa: Int = VALI) = listOf(p(1658, 2), p(2114, 32, 8), p(EDEN_4, 16), p(capa, 4), p(VIDAR, 64, 2), p(5124, 256, 3), p(CORREA, 8), p(2613, 128))

    private val Z_GRIN = 8_800_000L
    private val flechazos = listOfNotNull(d.habilidad(46, 10, "")).map { it.copy(multiplicador = it.multiplicador * 1.28) }
    private fun draus(m: List<EnMochila>) = Luchador.armar(79, Atributos(80, 64, 10, 15, 31, 1), 4322, emptyMap(), m, d, "Monk", sumarEquipo = true, nivelClase = 50)
    private fun grin(m: List<EnMochila>) = Luchador.armar(94, Atributos(1, 73, 30, 14, 93, 36), 7102, emptyMap(), m, d, "Hunter", sumarEquipo = true, nivelClase = 50)
    private fun morde(m: List<EnMochila>) = Luchador.armar(92, Atributos(85, 70, 30, 1, 25, 42), 6160, emptyMap(), m, d, "Priest", sumarEquipo = true, nivelClase = 50)

    /** GrinSluner y MordeSlime, que solo apoya: los que buscan piezas y los que cazan, con las bendiciones que da MordeSlime. */
    private fun grupoDeGrin(flecha: Int = FLECHA_SOMBRIA, capaG: Int = VALI, capaM: Int = VALI, conMochila: Boolean = true): Pair<List<PlanDeFarmeo.Integrante>, List<CazaEnGrupo.Miembro>> {
        val mg = deGrin(flecha, capaG); val mm = deMorde(capaM); val g = grin(mg); val s = morde(mm)
        val integrantes = listOf(
            PlanDeFarmeo.Integrante("GrinSluner", g, "Hunter", build("cacador-dex"), mg, lider = true, habilidades = flechazos, spMax = 581, pocion = pocion, zeny = Z_GRIN),
            PlanDeFarmeo.Integrante("MordeSlime", s, "Priest", build("sacerdote-critico"), mm, apoyo = true, spMax = 1259, pocion = pocion, zeny = 11_000_000))
        val b = Buffs.deGrupo(listOf(Buffs.Persona("GrinSluner", g, emptyMap(), emptyMap(), true, 581),
            Buffs.Persona("MordeSlime", s, listOf(28 to 7, 33 to 2, 34 to 10, 29 to 10, 73 to 10, 74 to 5, 75 to 5, 66 to 5).associate { it.first to Buffs.Dado(it.second, true) }, emptyMap(), false, 1259)))
        val miembros = listOf(
            CazaEnGrupo.Miembro("GrinSluner", b["GrinSluner"] ?: g, true, true, flechazos, 581, pocion, mg.takeIf { conMochila }, Z_GRIN.takeIf { conMochila }),
            CazaEnGrupo.Miembro("MordeSlime", b["MordeSlime"] ?: s, false, false, emptyList(), 1259, pocion, mm.takeIf { conMochila }, 11_000_000L.takeIf { conMochila }))
        return integrantes to miembros
    }
    private val mapas92 = PlanificadorDeRuta.mapasPara(92, d, null).filter { AccesoDelGrupo.entran(it, 92, d, null) }
    private fun nombre(m: String) = d.mapas[m]!!.nombre

    // ── Solo lo que mejora ──

    /** Lo que vale cada bono para Draus, como lo mide la app: en la Esfinge (F2), recibe los golpes y pegan dos. */
    private fun medir() = PesosDeRunas.guardar("monge-combo",
        assertNotNull(PesosDeRunas.medir(draus(deDraus()), "in_sphinx2", d, null, emptySet(), pocion, 1.0, emptyList(), 550, true, 2)))
    /** Lo que mejora cada pieza que mira la app para Draus con [m] puesto. */
    private fun mejoras(m: List<EnMochila>) = EquipoDeBuild.paraFarmear(build("monge-combo"), 79, "Monk", m, d).associate { it.itemId to it.mejora }
    private fun busca(m: List<EnMochila>) = PlanDeFarmeo.piezas(PlanDeFarmeo.Integrante("Draus", draus(m), "Monk", build("monge-combo"), m, lider = true, tanque = true, spMax = 550,
        pocion = pocion, zeny = 1_142_128), d, 2).map { it.itemId }

    @Test fun `la segunda Correa de Matyr no le mejora nada a Draus y ya no se busca`() {
        medir()
        val m = deDraus()
        // Su build la pone antes que el Rosario que lleva: por eso se buscaba.
        val correa = assertNotNull(mejoras(m)[CORREA], "sigue en la lista de lo que cae y le sirve a su build")
        assertTrue(correa < PlanDeFarmeo.MEJORA_MINIMA, "mejora $correa")
        assertFalse(CORREA in busca(m))
        // El Manto de Vali y las Botas de Vidar sí mejoran, y se buscan.
        assertTrue(setOf(VALI, VIDAR).all { mejoras(m).getValue(it)!! >= PlanDeFarmeo.MEJORA_MINIMA }, "${mejoras(m)}")
        assertTrue(busca(m).containsAll(listOf(VALI, VIDAR)))
        // Con el Manto puesto, de esas dos solo quedan las Botas (lo demás que busca es lo de los mini jefes que su build pone desde la v1.364).
        val conElManto = busca(deDraus(capa = VALI))
        assertTrue(VIDAR in conElManto && VALI !in conElManto && CORREA !in conElManto, "$conElManto")
    }

    @Test fun `las que completan un conjunto entre varias valen su parte`() {
        // Con la Bendición de Odín puesta le faltan las dos: cada una vale además la mitad de lo que suma el conjunto completo.
        val ODIN = d.objetos.first { it.nombre == "Bendición de Odín" }.id
        medir()
        val odin = deDraus().map { if (it.puesto == 16L) p(ODIN, 16, 5) else it }
        assertTrue(d.conjuntos.any { it.piezas.toSet() == setOf(ODIN, VIDAR, VALI) })
        val mitad = listOf(VALI, VIDAR).map { mejoras(odin).getValue(it)!! - mejoras(deDraus()).getValue(it)!! }
        assertTrue(mitad[0] > 0.5, "$mitad"); assertEquals(mitad[0], mitad[1], 1e-6)
        // Con una de las dos ya puesta, la otra lo completa: vale el conjunto entero.
        val conVali = odin.map { if (it.puesto == 4L) p(VALI, 4) else it }
        assertEquals(mejoras(odin).getValue(VIDAR)!! + mitad[0], mejoras(conVali).getValue(VIDAR)!!, 1e-6)
    }

    @Test fun `lo que no se puede medir cuenta como una mejora de 1`() {
        val a = PlanDeFarmeo.Pieza("Lanza", 1, "Arma"); val b = PlanDeFarmeo.Pieza("Lanza", 2, "Capa", mejora = 0.5)
        fun s(vararg p: Pair<PlanDeFarmeo.Pieza, Double>) = salida(p.map { PlanDeFarmeo.Aporte(it.first, it.second) }, 30.0)
        assertEquals(0.4, s(a to 0.4).mejoraHora, 1e-9)
        assertEquals(0.45, s(a to 0.4, b to 0.1).mejoraHora, 1e-9)
    }

    // ── Y que lo que mejora valga lo que cuesta ──

    private fun salida(aportes: List<PlanDeFarmeo.Aporte>, cuesta: Double?) =
        PlanDeFarmeo.Salida("kh_dun02", PlanDeFarmeo.Modo.GRUPO, emptyList(), emptySet(), emptyMap(), aportes, 100.0, Riesgo.SEGURO, 1735, cuesta = cuesta)
    private val manto = PlanDeFarmeo.Pieza("Lanza", VALI, "Manto de Vali", mejora = 2.0)

    @Test fun `en cuantas horas se paga`() {
        // Una cada 2 h, con un 2 % más de EXP: cada hora de búsqueda deja un 1 % más.
        fun s(cuesta: Double?) = salida(listOf(PlanDeFarmeo.Aporte(manto, 0.5)), cuesta)
        assertEquals(60.0, s(60.0).sePagaEn!!, 1e-9)
        assertEquals("un 60 % menos de EXP que en su mejor mapa; lo que mejora la devuelve en ≈ 60 h de caza", s(60.0).pago())
        assertTrue(s(60.0).compensa())
        assertTrue(salida(listOf(PlanDeFarmeo.Aporte(manto, 0.1)), 30.0).compensa(), "150 h justas")
        assertFalse(salida(listOf(PlanDeFarmeo.Aporte(manto, 0.1)), 31.0).compensa())
        assertEquals("un 80 % menos de EXP que en su mejor mapa; lo que mejoran la devuelve en más de 10.000 h de caza",
            salida(List(2) { PlanDeFarmeo.Aporte(manto.copy(mejora = 0.2), 0.01) }, 80.0).pago())
        // Sin costo (es su mejor mapa) o sin saberlo, nada que decir y sale.
        for (c in listOf(0.0, null)) { assertEquals("", s(c).pago()); assertTrue(s(c).compensa()) }
        // Se ve en el texto de la salida, después de lo que cae.
        assertTrue(s(60.0).texto(d).endsWith("Lanza: Manto de Vali (una cada 2.0 h) · " + s(60.0).pago()), s(60.0).texto(d))
    }

    /**
     * La salida del grupo de GrinSluner sin el Manto de Vali: en la Fábrica de Robots (2), uno cada 7 h para cada uno. [capaM]: la capa de MordeSlime;
     * con su Manto de Vali ya puesto, solo lo busca GrinSluner.
     */
    private fun porElManto(expMejor: Double?, actual: String? = null, empezadas: Set<PiezasEmpezadas.Una> = emptySet(),
                           capaM: Int = MANTO_EDEN): Pair<PlanDeFarmeo.Evaluacion, List<PlanDeFarmeo.Integrante>> {
        val (integrantes, grupo) = grupoDeGrin(capaG = MANTO_EDEN, capaM = capaM)
        return PlanDeFarmeo.evaluar(integrantes, grupo, PlanDeFarmeo.Modo.GRUPO, true, 92, d, null, true, actual = actual, empezadas = empezadas, expMejor = expMejor) to integrantes
    }

    @Test fun `la salida dice lo que cuesta, y desde la v1_360 se hace aunque no se pague a tiempo`(): Unit = sinDirigirLaRecogida {
        // Con el reparto de antes de la v1.371 (la bolsa común entre todos): con la recogida dirigida a quien busca le cae varias veces más.
        fun enLaFabrica(e: PlanDeFarmeo.Evaluacion) = e.opciones.first { it.mapa == "kh_dun02" }
        // Solo lo busca GrinSluner (MordeSlime ya lleva el suyo): desde la v1.365 el Manto cuenta a +4 frente al del Edén, que no se refina, y
        // buscándolo los dos se paga en menos de 150 h por más que cueste.
        val sin = enLaFabrica(porElManto(null, capaM = VALI).first)
        assertNull(sin.cuesta); assertNotNull(porElManto(null, capaM = VALI).first.salida, "sin saber lo que cuesta, sale")
        // Lo que daría su mejor mapa para que buscarlo se pague en [h] horas de caza.
        fun mejorPara(h: Double) = sin.expHoraGrupo / (1 - h * sin.mejoraHora / 100)
        val barata = enLaFabrica(porElManto(mejorPara(149.0), capaM = VALI).first)
        assertEquals(149.0, barata.sePagaEn!!, 0.01)
        assertTrue(barata.texto(d).endsWith(" · ${barata.pago()}") && "≈ 149 h de caza" in barata.pago(), barata.texto(d))
        // Hasta la v1.359, pasadas las 150 h no se salía («no compensa»): con «Farmear el equipo» encendido se busca, y la salida dice lo que cuesta.
        val (cara, integrantes) = porElManto(mejorPara(151.0), capaM = VALI)
        assertFalse(enLaFabrica(cara).compensa()); assertTrue("≈ 151 h de caza" in enLaFabrica(cara).texto(d), enLaFabrica(cara).texto(d))
        val sale = assertNotNull(cara.salida, PlanDeFarmeo.porQueNo(cara, integrantes, d))
        assertEquals(cara.opciones.maxOf { it.provecho }, sale.provecho, 1e-9)
        val carisima = assertNotNull(porElManto(sin.expHoraGrupo * 1000).first.salida)
        assertTrue("menos de EXP que en su mejor mapa" in carisima.texto(d), carisima.texto(d))
        // Sin salida ya no se habla de compensar.
        assertFalse("compensa" in PlanDeFarmeo.porQueNo(cara.copy(salida = null), integrantes, d))
        // Lo que ya le cayó a uno y al otro no se termina de buscar (v1.353).
        val falta = setOf(PiezasEmpezadas.Una(PiezasEmpezadas.clave("GrinSluner"), VALI))
        assertEquals(listOf("GrinSluner"), porElManto(sin.expHoraGrupo * 1000, empezadas = falta).first.salida?.terminando?.map { it.quien })
    }

    @Test fun `con la EXP de su mejor mapa, el Manto cuesta mas de la mitad y se dice`() {
        val (_, grupo) = grupoDeGrin(capaG = MANTO_EDEN, capaM = MANTO_EDEN)
        val mejor = assertNotNull(PlanDeFarmeo.expDelMejorMapa(mapas92, grupo, d, null, true))
        val (e, _) = porElManto(mejor)
        val s = e.opciones.first { it.mapa == "kh_dun02" }
        // Desde la v1.365 el Manto cuenta a +4 frente al del Edén, que no se refina: mejora más y se paga antes (a +0 eran más de 225 h).
        assertTrue(s.cuesta!! > 50 && s.sePagaEn!! > 24, "cuesta ${s.cuesta} %, se paga en ${s.sePagaEn} h")
        assertTrue("un ${"%.0f".format(s.cuesta)} % menos de EXP que en su mejor mapa" in s.texto(d), s.texto(d))
        // La mejor de las que se aguantan: sin las de más riesgo y sin las que no están en la lista.
        val todas = mapas92.mapNotNull { CazaEnGrupo.rendimiento(it, grupo, d, null, true) }
        assertEquals(todas.filter { it.riesgo.orden <= Riesgo.POCIONES.orden }.maxOf { it.expHora.values.sum() }, mejor, 1e-6)
        assertNull(PlanDeFarmeo.expDelMejorMapa(emptyList(), grupo, d, null, true))
    }

    @Test fun `el grupo que lleva otra de sus cuentas, igual`() {
        val (integrantes, miembros) = grupoDeGrin(capaG = MANTO_EDEN, capaM = MANTO_EDEN)
        fun elegir(expMejor: Double?) = CazaPorSuCuenta.elegirEnGrupo(92, d, null, CazaPorSuCuenta.EquipoDelGrupo(integrantes, miembros, botinComun = true), null, null, true,
            expMejor = expMejor) { m, i -> CazaEnGrupo.rendimiento(m, miembros, d, null, true, 1.0, i)?.let { it.abatesHora to it.riesgo } }
        assertNotNull(elegir(null).objetivo)
        // Con lo que cuesta a la vista, sale igual (v1.360) y lo dice.
        val o = assertNotNull(elegir(PlanDeFarmeo.expDelMejorMapa(mapas92, miembros, d, null, true)).objetivo)
        assertEquals(CazaPorSuCuenta.Tipo.EQUIPO, o.tipo)
        assertTrue("menos de EXP que en su mejor mapa" in o.texto, o.texto)
    }

    @Test fun `quien juega por su cuenta, igual`() {
        // El Knight de CazaPorSuCuentaV274Test: sin calzado, y las Sandalias de su build caen.
        fun pieza(i: Int, id: Int, donde: Long) = EnMochila(i, id, if (donde == 2L) 4 else 5, 1, donde, 4)
        val eq = listOf(pieza(1, 1463, 0x02L), pieza(2, 2316, 0x10L), pieza(3, 2505, 0x04L))
        val yo = Luchador.armar(70, Atributos(79, 9, 48, 1, 31, 1), HpDeClase.estimar("Knight", 70, 48).toInt(), emptyMap(), eq, d, "Knight")
        val hab = listOf(56 to 10, 57 to 10, 5 to 10).mapNotNull { (id, nv) -> d.habilidad(id, nv, "") }
        val sp = SpDeClase.estimar("Knight", 70, 1).toInt()
        val b = Build("knight", "knight", listOf("Knight"), "", emptyList(), emptyList(),
            equipoCompleto = listOf(EquipoDeFase("prueba", 60, 80, listOf(PiezaDeBuild(RanuraDeBuild.CALZADO, 2402, emptyList(), "")), emptyList())))
        val equipo = CazaPorSuCuenta.Equipo(PlanDeFarmeo.Integrante("Redingo", yo, "Knight", b, eq, lider = true, habilidades = hab, spMax = sp, pocion = pocion),
            CazaEnGrupo.Miembro("Redingo", yo, ataca = true, habilidades = hab, spMax = sp))
        fun elegir(expMejor: Double?) = CazaPorSuCuenta.elegir("Redingo", 70, d, null, equipo, null, null, expMejor = expMejor) { m, i ->
            MotorDeCaza.rendimiento(m, yo, d, null, i, pocion, habilidades = hab, spMax = sp)?.let { it.abatesHora to it.riesgo } }
        val sin = assertNotNull(elegir(null).objetivo)
        assertEquals(CazaPorSuCuenta.Tipo.EQUIPO, sin.tipo)
        assertTrue("menos de EXP" !in sin.texto && "menos de EXP" !in elegir(1.0).objetivo!!.texto, "sin saberlo, o ya en su mejor mapa")
        // Lo que cuesta se ve en su texto.
        val exp = CazaEnGrupo.rendimiento(sin.mapa.mapa, listOf(equipo.miembro), d, null, false, 1.0, sin.mapa.ignorar.toSet())!!.expHora.values.sum()
        val o = assertNotNull(elegir(exp / 0.9).objetivo)
        assertTrue(" · un 10 % menos de EXP que en su mejor mapa; lo que mejora la devuelve en ≈ " in o.texto, o.texto)
    }

    // ── Cada mapa, con la flecha que la app le pondría ahí ──

    @Test fun `el Monasterio maldito es el mejor lleve la flecha que lleve`() {
        fun exp(m: String, flecha: Int, conMochila: Boolean) = CazaEnGrupo.rendimiento(m, grupoDeGrin(flecha, conMochila = conMochila).second, d, null, true)!!.expHora.values.sum()
        // Con la Flecha Sombría que llevaba a la 1:24 no hiere a los muertos vivientes: el mapa parecía no dar nada.
        assertTrue(exp("abbey03", FLECHA_SOMBRIA, false) < exp("schg_dun01", FLECHA_SOMBRIA, false) / 100)
        assertTrue(exp("abbey03", FLECHA_SOMBRIA, true) > exp("schg_dun01", FLECHA_SOMBRIA, true) * 1.15)
        // Con cualquiera puesta, el mismo mapa y casi lo mismo en cada uno (la app no cambia la que lleva por menos del 20 %).
        fun todos(flecha: Int) = mapas92.mapNotNull { CazaEnGrupo.rendimiento(it, grupoDeGrin(flecha).second, d, null, true) }
            .filter { it.riesgo.orden <= Riesgo.POCIONES.orden }.associate { it.mapa to it.expHora.values.sum() }
        val sombria = todos(FLECHA_SOMBRIA)
        for (otra in listOf(FLECHA_SAGRADA, FLECHA_DE_FUEGO).map { todos(it) }) {
            assertEquals(sombria.maxBy { it.value }.key, otra.maxBy { it.value }.key)
            for ((m, e) in sombria.entries.sortedByDescending { it.value }.take(10)) assertTrue(otra.getValue(m) / e in 0.7..1.43, "$m: $e y ${otra[m]}")
        }
    }

    @Test fun `lo que ignora el bot se juzga con esa flecha`() {
        // Cazando solo a uno del Monasterio: los agresivos que vence no se ignoran. Con la Sombría puesta parecía que no vencía a ninguno.
        val spawn = d.mapas["abbey03"]!!.spawn.map { it.first }
        val objetivo = spawn.first { d.monstruos[it]?.jefe != true }
        fun ignora(flecha: Int, conMochila: Boolean) =
            Ignorados.juzgar(spawn - objetivo, "abbey03", grupoDeGrin(flecha, conMochila = conMochila).second, d, false).ignorar.sorted()
        assertEquals(ignora(FLECHA_SAGRADA, true), ignora(FLECHA_SOMBRIA, true))
        assertTrue(ignora(FLECHA_SOMBRIA, false) != ignora(FLECHA_SOMBRIA, true), "${ignora(FLECHA_SOMBRIA, false)}")
    }

    /** Un catálogo del servidor con [ids] (los datos de la wiki). */
    private fun catalogo(vararg ids: String) = Catalogo(ids.map { id ->
        val m = d.mapas[id]!!
        MapaDelCatalogo(id, m.nombre, "", m.abre ?: 1, 80, 90.0, 95, m.spawn.map { (mob, _) -> MonstruoDelMapa(mob, d.monstruos[mob]?.nombre ?: "", emptyList()) }, 0.0, 0.0, false)
    }, -100, List(200) { 100 }, emptyMap(), 94, null)

    @Test fun `la pantalla de Mapas y las rutas, tambien`() {
        fun yo(flecha: Int) = deGrin(flecha).let { grin(it) to it }
        val cat = catalogo("abbey03", "schg_dun01", "abyss_03")
        fun primero(flecha: Int, conMochila: Boolean) = yo(flecha).let { (l, m) -> Recomendador.sugerir(Recomendador.Meta.EXP, 94, cat, d, null, 10, l, pocion, 1.0, flechazos, 581,
            mochila = m.takeIf { conMochila }, zeny = Z_GRIN).first().mapa }
        assertEquals("abbey03", primero(FLECHA_SAGRADA, true)); assertEquals("abbey03", primero(FLECHA_SOMBRIA, true))
        assertTrue(primero(FLECHA_SOMBRIA, false) != "abbey03", "con la puesta no aparecía el primero")
        // Su ruta al 99, sola y la del grupo: el mismo mapa y lo mismo por hora con la flecha que sea.
        fun sola(flecha: Int) = yo(flecha).let { (l, m) -> PlanificadorDeRuta.planear(l, "Hunter", null, m, Z_GRIN, 0, d, null, build("cacador-dex"), 1.0, pocion,
            evaluarCompras = false, habilidades = flechazos, spMax = 581) }.tramos.first().let { it.mapa to it.expHora.toLong() }
        assertEquals(sola(FLECHA_SAGRADA), sola(FLECHA_SOMBRIA)); assertEquals(sola(FLECHA_SAGRADA), sola(FLECHA_DE_FUEGO))
        fun delGrupo(flecha: Int): List<String> { val (i, g) = grupoDeGrin(flecha)
            return RutaDeGrupo.planear(i.zip(g) { a, b -> RutaDeGrupo.Integrante(a.nombre, b.yo, a.clase, a.build, 0, b.tanque, b.ataca, a.habilidades, a.spMax, mochila = a.mochila, zeny = a.zeny) },
                d, null, true, 1.0).tramos.map { it.mapa } }
        assertTrue(delGrupo(FLECHA_SOMBRIA).isNotEmpty())
        assertEquals(delGrupo(FLECHA_SAGRADA), delGrupo(FLECHA_SOMBRIA))
    }

    // ── Lo que espera para cambiar de mapa ──

    private fun op(mapa: String, valor: Double, muertes: Double = 0.0) = EleccionDeMapa.Opcion(mapa, valor, MemoriaDeMapas.Creencia(1.0, 0.0, 2), 0, muertes)

    @Test fun `media hora en cada mapa, o 10 minutos si el otro rinde mucho mas`() {
        val min = 60_000L
        fun espera(aqui: Double, otro: Double) = EleccionDeMapa.espera(EleccionDeMapa.decidir(listOf(op("schg_dun01", aqui), op("abbey03", otro)), "schg_dun01")!!, "schg_dun01")
        assertEquals(30 * min, espera(100.0, 149.0))
        assertEquals(10 * min, espera(100.0, 150.0))
        // Donde ya no conviene cazar (no está entre las opciones: muere, no lo aguanta), 10.
        val sinEse = EleccionDeMapa.decidir(listOf(op("schg_dun01", 100.0, muertes = 1.0), op("abbey03", 90.0)), "schg_dun01")!!
        assertEquals("abbey03", sinEse.mapa); assertEquals(10 * min, EleccionDeMapa.espera(sinEse, "schg_dun01"))
        // Quedándose, la de siempre.
        assertEquals(30 * min, espera(100.0, 110.0))
    }

    @Test fun `el mapa de ahora se compara aunque no este entre los mejores`() {
        val l = (1..20).map { "m$it" }
        assertEquals(l.take(12), EleccionDeMapa.conLaDeAhora(l, "m3") { it })
        assertEquals(l.take(12) + "m17", EleccionDeMapa.conLaDeAhora(l, "m17") { it })
        assertEquals(l.take(12), EleccionDeMapa.conLaDeAhora(l, "prontera") { it }); assertEquals(l.take(12), EleccionDeMapa.conLaDeAhora(l, null) { it })
        // Trece mapas casi iguales: por menos del 15 % se queda en el suyo, que es el último.
        val casi = (1..13).map { op("m$it", 114.0 - it) }
        assertEquals("m13", EleccionDeMapa.decidir(EleccionDeMapa.conLaDeAhora(casi, "m13") { it.mapa }, "m13")!!.mapa)
        assertEquals("m1", EleccionDeMapa.decidir(casi.take(12), "m13")!!.mapa, "sin él, se iba por un 12 %")
    }
}
