package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.375 (Angel, 26-dic, con la v1.373 puesta y su informe: «Al parecer no funcionó… pero así se consiguen ítems más rápido, déjalo así normal, que
 * farmeen por su cuenta y también en autopiloto normal… un interruptor para todo que pueda elegir entre grupo o farmear por su cuenta»; «me refiero
 * a cuando automáticamente van cambiando de mapa que el bot calcula»).
 *
 * Con su grupo, como iba en ese informe: Draus (Monje) lleva el grupo y es el tanque; SandSliner (Bardo) y GrinSluner (Cazador) pegan de lejos;
 * MordeSlime (Sacerdote) solo apoya.
 */
class ComoCazaElGrupoV375Test {
    private val d = DatosDelJuego.delRecurso()
    private val pocion = Pociones.de(listOf(504, 503, 505), d)
    private var n = 0
    private fun p(id: Int, donde: Long, refino: Int = 0, cantidad: Int = 1) = EnMochila(++n, id, 5, cantidad, donde, refino)
    private fun pz(id: Int, refino: Int = 0) = p(id, d.objeto(id)!!.equipo!!.donde.toLong(), refino)
    private fun build(id: String) = d.builds.first { it.id == id }
    private val EDEN = d.objetos.first { it.nombre == "Uniforme del Edén IV" }.id
    private val MAGNI = d.objetos.first { it.nombre.startsWith("Gorro de Magni") }.id
    private val deDraus = listOf(p(1807, 2, 10), p(2103, 32, 5), pz(EDEN), pz(2571), p(2404, 64, 7), pz(MAGNI, 2), pz(5005), p(2618, 8), p(2618, 128))
    private val deSand = listOf(p(1918, 2, 7), p(2103, 32, 8), pz(EDEN), pz(2571), pz(2418, 1), pz(2224, 10), pz(2270), p(2618, 8), p(2608, 128), p(1772, 32768, cantidad = 3000))
    private val deGrin = listOf(p(18106, 34), pz(EDEN), pz(2517, 5), pz(2418, 5), pz(5124), pz(2243), pz(2262), p(2610, 8), p(2613, 128), p(1767, 32768, cantidad = 5000))
    private val deMorde = listOf(p(1658, 2), p(2114, 32, 8), pz(EDEN), pz(2517, 5), pz(2418, 4), pz(5124, 4), pz(2243), pz(5113), p(2618, 8), p(2613, 128))
    private val musical = listOf(d.habilidad(316, 1, "Ataque Musical")!!)
    private val doble = listOf(d.habilidad(46, 10, "Disparo Doble")!!)
    private val draus = Luchador.armar(86, Atributos(85, 70, 15, 15, 35, 1), 6000, emptyMap(), deDraus, d, "Monk", sumarEquipo = true, nivelClase = 50)
    private val sand = Luchador.armar(85, Atributos(1, 68, 32, 45, 75, 1), 5000, emptyMap(), deSand, d, "Bard", sumarEquipo = true, nivelClase = 50)
    private val grin = Luchador.armar(95, Atributos(1, 75, 30, 14, 94, 36), 7200, emptyMap(), deGrin, d, "Hunter", sumarEquipo = true, nivelClase = 50)
    private val morde = Luchador.armar(94, Atributos(85, 72, 30, 1, 28, 42), 6400, emptyMap(), deMorde, d, "Priest", sumarEquipo = true, nivelClase = 50)
    private val da = mapOf(28 to 7, 34 to 10, 29 to 10, 74 to 5, 33 to 2, 73 to 10, 66 to 5, 75 to 5).mapValues { Buffs.Dado(it.value, true) }
    private val con = Buffs.deGrupo(listOf(Buffs.Persona("Draus", draus, emptyMap(), emptyMap(), true, 602), Buffs.Persona("SandSliner", sand, emptyMap(), emptyMap(), false, 1015),
        Buffs.Persona("GrinSluner", grin, emptyMap(), emptyMap(), false, 682), Buffs.Persona("MordeSlime", Buffs.propios(morde, da, emptyMap()), da, emptyMap(), false, 1259)))
    private fun m(nombre: String, tanque: Boolean, ataca: Boolean, h: List<HabilidadOfensiva>, sp: Int, moch: List<EnMochila>, zeny: Long) =
        CazaEnGrupo.Miembro(nombre, con.getValue(nombre), tanque = tanque, ataca = ataca, habilidades = h, spMax = sp, pocion = pocion, mochila = moch, zeny = zeny)
    private val grupo = listOf(m("Draus", true, true, emptyList(), 602, deDraus, 1_200_000), m("SandSliner", false, true, musical, 1015, deSand, 300_000),
        m("GrinSluner", false, true, doble, 682, deGrin, 9_000_000), m("MordeSlime", false, false, emptyList(), 1259, deMorde, 11_000_000))
    private val integrantes = listOf(
        PlanDeFarmeo.Integrante("Draus", draus, "Monk", build("monge-combo"), deDraus, lider = true, tanque = true, spMax = 602, pocion = pocion, zeny = 1_200_000),
        PlanDeFarmeo.Integrante("SandSliner", sand, "Bard", build("bardo-aspd"), deSand, habilidades = musical, spMax = 1015, pocion = pocion, farmarPorConta = true, zeny = 300_000),
        PlanDeFarmeo.Integrante("GrinSluner", grin, "Hunter", build("cacador-dex"), deGrin, habilidades = doble, spMax = 682, pocion = pocion, farmarPorConta = true, zeny = 9_000_000),
        PlanDeFarmeo.Integrante("MordeSlime", morde, "Priest", build("sacerdote-critico"), deMorde, apoyo = true, spMax = 1259, pocion = pocion, farmarPorConta = true, zeny = 11_000_000))

    private val EN_LA_TORRE = "alde_dun02"

    /** El grupo junto en [mapa], por la EXP y el zeny (todo lo que hay en el mapa). */
    private fun juntos(mapa: String) = CazaEnGrupo.rendimiento(mapa, grupo, d, null, true)!!
    private fun enMapa(r: CazaEnGrupo.Resultado) = PilotoDelPase.Mapa(r.mapa, r.abatesHora, emptyList(), r.riesgo)
    private fun repartir(mapa: String, quienes: List<PlanDeFarmeo.Integrante> = integrantes, miembros: List<CazaEnGrupo.Miembro> = grupo,
                         juntos: PilotoDelPase.Mapa = enMapa(juntos(mapa)), ya: Boolean = false, sinZona: Set<String> = emptySet()) =
        PilotoDelPase.repartir(null, juntos, quienes, miembros, d, null, true, yaSeparados = ya, sinZona = sinZona)

    // ── La recogida, normal ──

    @Test fun `lo medido en el juego - la recogida no se dirige y recogen todos`() {
        assertEquals(RecogidaDirigida.MEDIDO, RecogidaDirigida.sabido)
        assertFalse(RecogidaDirigida.dirige()); assertFalse(RecogidaDirigida.vaAQuienRecoge())
        assertNull(RecogidaDirigida.forma(conPartida = true)); assertNull(RecogidaDirigida.forma(conPartida = false))
        assertTrue(RecogidaDirigida.porProbar().isEmpty())
        // Nadie queda como «el que recoge»: ni buscando una pieza ni juntando lo de una misión. A nadie se le apaga la recogida.
        val conZeny = integrantes.map { it.nombre to it.zeny }
        assertTrue(PlanDeFarmeo.recogenDe(conZeny, listOf("GrinSluner")).isEmpty())
        assertTrue(RecogidaDirigida.paraJuntar(909, "GrinSluner", emptyMap(), conZeny).isEmpty())
        for ((nombre, _) in conZeny) assertTrue(RecogidaDirigida.enciende(nombre, emptySet(), enLaSalida = true, botinComun = true))
        // Con algo por probar (otra versión del juego, lo sabido vacío) o con una forma que sí pase, se vuelve a dirigir.
        dirigiendoLaRecogida { assertTrue(RecogidaDirigida.dirige()); assertEquals(setOf("GrinSluner"), PlanDeFarmeo.recogenDe(conZeny, listOf("GrinSluner"))) }
    }

    @Test fun `buscando el Arco de Arquero orco recogen todos, y le toca una de cada cuatro`() {
        val listas = integrantes.associate { it.nombre to PlanDeFarmeo.piezas(it, d, 3) }
        assertEquals(listOf(1734), listas.getValue("GrinSluner").map { it.itemId })
        fun salida() = assertNotNull(PlanDeFarmeo.enSuZona(EN_LA_TORRE, integrantes, listas, grupo, d, null, true, 1.0, enBolsaComun = true))
        val s = salida()
        assertEquals(setOf("SandSliner", "GrinSluner"), s.farmean)
        assertTrue(s.recogen.isEmpty()); assertEquals("", s.recogida())
        assertFalse("recoge" in s.texto(d), s.texto(d))
        val dirigida = dirigiendoLaRecogida { salida() }
        assertEquals(setOf("GrinSluner"), dirigida.recogen)
        assertEquals(dirigida.piezasHora, s.piezasHora * 4, 1e-9)
    }

    // ── Cada uno en su zona, también por la EXP y el zeny ──

    @Test fun `por la EXP y el zeny, los que aguantan solos cazan su zona`() {
        val g = juntos(EN_LA_TORRE)
        val r = repartir(EN_LA_TORRE)
        val z = assertNotNull(r.zonas, r.porQueJuntos)
        println("Juntos: ${g.abatesHora} monstruos, ${g.expHora.values.sum()} de EXP, ${g.zenyHoraGrupo} z · separados: $z")
        // Draus lleva el grupo y MordeSlime solo apoya: no se separan.
        assertEquals(setOf("SandSliner", "GrinSluner"), z.farmean)
        assertEquals("", r.porQueJuntos)
        assertEquals(g.abatesHora, z.juntos)
        assertTrue(z.abatesHora > g.abatesHora, "separados matan más: $z")
        assertTrue(z.riesgo.orden <= Riesgo.POCIONES.orden)
        // La EXP de todos los del grupo, repartida (están en el mismo mapa y canal): la misma para cada uno. Y el zeny de lo que cae.
        assertEquals(integrantes.map { it.nombre }.toSet(), z.expHora.keys)
        assertEquals(1, z.expHora.values.map { Math.round(it) }.distinct().size, "${z.expHora}")
        assertTrue(z.expHora.values.all { it > 0 } && z.zenyHora > 0)
        // Es lo que rinde cada uno solo en su zona más los que se quedan con Draus, y la EXP como la reparte el juego.
        val solos = integrantes.filter { it.nombre in z.farmean }.associate { c ->
            c.nombre to MotorDeCaza.rendimiento(EN_LA_TORRE, CazaEnGrupo.Miembro(c.nombre, c.yo, habilidades = c.habilidades, spMax = c.spMax, pocion = c.pocion, mochila = c.mochila,
                zeny = c.zeny).en(EN_LA_TORRE, d, emptySet()).yo, d, null, emptySet(), pocion, 1.0, null, c.habilidades, c.spMax)!! }
        val quedan = grupo.filter { it.nombre !in z.farmean }
        val conDraus = CazaEnGrupo.rendimiento(EN_LA_TORRE, quedan, d, null, true)!!
        val sinTope = solos.values.sumOf { it.abatesHora } + conDraus.abatesHora
        assertTrue(z.abatesHora <= sinTope + 1e-6)
        val queda = z.abatesHora / sinTope
        assertEquals(CazaEnGrupo.expEnZonas(solos.mapValues { it.value.expHora }, conDraus, quedan.map { it.nombre }).values.sum() * queda, z.expHora.values.sum(), 1.0)
        assertEquals((solos.values.sumOf { it.zenyHora } + conDraus.zenyHoraGrupo) * queda, z.zenyHora, 1e-6)
    }

    @Test fun `la EXP con algunos en su zona, como la reparte el juego`() {
        val rq = juntos(EN_LA_TORRE).copy(expHora = mapOf("Draus" to 300.0, "MordeSlime" to 300.0), repartida = true)
        // El fondo: lo de los dos de su zona (1000 + 500) y lo del grupo de Draus sin su bono de dos; entre los cuatro, con el bono de cuatro.
        val fondo = 1_500.0 + 600.0 / (1 + CazaEnGrupo.bonoDe(2) / 100.0)
        val e = CazaEnGrupo.expEnZonas(mapOf("SandSliner" to 1_000.0, "GrinSluner" to 500.0), rq, listOf("Draus", "MordeSlime"))
        assertEquals(setOf("SandSliner", "GrinSluner", "Draus", "MordeSlime"), e.keys)
        for (v in e.values) assertEquals(fondo / 4 * (1 + CazaEnGrupo.bonoDe(4) / 100.0), v, 1e-9)
        // Sin repartir (más de 15 niveles entre ellos, o la regla «cada quien la suya»): a cada uno, la suya.
        val suya = CazaEnGrupo.expEnZonas(mapOf("SandSliner" to 1_000.0), rq.copy(repartida = false), listOf("Draus", "MordeSlime"))
        assertEquals(mapOf("SandSliner" to 1_000.0, "Draus" to 300.0, "MordeSlime" to 300.0), suya)
    }

    /** Los mapas que abren para el de menor nivel, de su nivel y del más alto, como los del autopiloto. */
    private val mapas = (PlanificadorDeRuta.mapasPara(85, d, null) + PlanificadorDeRuta.mapasPara(95, d, null)).distinct().filter { AccesoDelGrupo.entran(it, 85, d, null) }

    @Test fun `separados matan mucho mas y dan menos EXP - cada forma en su mejor mapa`() {
        val g = mapas.mapNotNull { CazaEnGrupo.rendimiento(it, grupo, d, null, true) }.filter { it.riesgo.orden <= Riesgo.POCIONES.orden }
        val z = g.mapNotNull { r -> repartir(r.mapa, juntos = enMapa(r)).zonas?.let { r.mapa to it } }.toMap()
        val mejorJuntos = g.maxBy { it.expHora.values.sum() }
        val (mapa, mejor) = z.entries.maxBy { it.value.expHora.values.sum() }
        println("Juntos: ${mejorJuntos.mapa} ${mejorJuntos.expHora.values.sum()} de EXP y ${mejorJuntos.abatesHora} · separados: $mapa ${mejor.expHora.values.sum()} y ${mejor.abatesHora}")
        // En los mapas que más dan juntos nadie aguanta solo: con «Farmear por mi cuenta» el mapa se elige entre los que sí.
        assertNull(z[mejorJuntos.mapa])
        assertTrue(mejor.abatesHora > mejorJuntos.abatesHora * 2, "matan más del doble")
        assertTrue(mejor.expHora.values.sum() < mejorJuntos.expHora.values.sum() * 0.7, "y dan bastante menos EXP")
        // En ninguno mueren más de los que vuelven (cada uno se mide como si el mapa fuera suyo): los comunes, cada 50 s; los lentos, con su tiempo.
        for ((m, x) in z) {
            val info = d.mapas.getValue(m)
            val hay = info.spawn.sumOf { (id, n) -> if (d.monstruos[id]?.jefe == true) 0 else n }
            val cada = if (info.reaparicionSeg > 0) info.reaparicionSeg else 50
            assertTrue(x.abatesHora <= hay * 3600.0 / cada + 1e-6, "$m: ${x.abatesHora} de $hay monstruos cada $cada s")
            assertTrue(x.abatesHora >= x.juntos, "$m: con lo elegido, solo si no matan menos que juntos")
        }
    }

    @Test fun `van juntos, y se dice por que`() {
        fun porQue(r: PilotoDelPase.Reparto): String { assertNull(r.zonas); return r.porQueJuntos }
        val g = enMapa(juntos(EN_LA_TORRE))
        assertEquals("no hay nadie más cazando con quien lleva el grupo", porQue(repartir(EN_LA_TORRE, integrantes.take(1), grupo.take(1), g)))
        assertEquals("los demás apoyan a quien lleva el grupo", porQue(repartir(EN_LA_TORRE, integrantes.filter { it.lider || it.apoyo }, grupo.filter { it.nombre in setOf("Draus", "MordeSlime") }, g)))
        assertEquals("el Bot de SandSliner, GrinSluner no ofrece «Farmear por mi cuenta»", porQue(repartir(EN_LA_TORRE, integrantes.map { it.copy(farmarPorConta = false) }, juntos = g)))
        val lago = CazaEnGrupo.rendimiento("abyss_03", grupo, d, null, true)!!
        assertEquals("SandSliner, GrinSluner no aguantan ahí sin el grupo", porQue(repartir("abyss_03", juntos = enMapa(lago))))
        val menos = porQue(repartir(EN_LA_TORRE, juntos = g.copy(abatesHora = g.abatesHora * 10)))
        assertTrue(menos.startsWith("separados matarían menos (≈ ") && menos.endsWith(" por hora; juntos, ≈ ${(g.abatesHora * 10).toInt()})"), menos)
        // Draus y MordeSlime también tienen que aguantar sin los otros: con Draus casi sin HP, no.
        val flojo = grupo.map { if (it.nombre == "Draus") it.copy(yo = it.yo.copy(hpMax = 300)) else it }
        assertEquals("los que se quedan con quien lleva el grupo no aguantan sin SandSliner, GrinSluner", porQue(repartir(EN_LA_TORRE, miembros = flojo, juntos = g)))
    }

    @Test fun `ya separados siguen asi aunque la cuenta baje un poco`() {
        val z = repartir(EN_LA_TORRE).zonas!!
        // Juntos, un 5 % más que separados: no se separan, pero si ya cazan así no se juntan y se separan a cada rato.
        val justo = enMapa(juntos(EN_LA_TORRE)).copy(abatesHora = z.abatesHora * 1.05)
        assertNull(repartir(EN_LA_TORRE, juntos = justo).zonas)
        assertEquals(z.farmean, repartir(EN_LA_TORRE, juntos = justo, ya = true).zonas?.farmean)
        // Un 20 % más: juntos.
        assertNull(repartir(EN_LA_TORRE, juntos = justo.copy(abatesHora = z.abatesHora * 1.2), ya = true).zonas)
    }

    @Test fun `quien murio dos veces cazando su zona va con el grupo en ese mapa`() {
        assertEquals(setOf("GrinSluner"), repartir(EN_LA_TORRE, sinZona = setOf("sandsliner")).zonas?.farmean)
        val nadie = repartir(EN_LA_TORRE, sinZona = setOf("sandsliner", "grinsluner"))
        assertNull(nadie.zonas)
        assertEquals("SandSliner, GrinSluner no aguantan ahí sin el grupo", nadie.porQueJuntos)
    }

    // ── Lo medido, y lo que se muestra ──

    @Test fun `lo medido con cada uno en su zona no corrige el calculo de ir juntos`() {
        val h = HistorialRendimiento()
        val perfil = "a|b|exp:1"
        assertEquals(perfil, HistorialRendimiento.conZonas(perfil, emptyList()))
        val zonas = HistorialRendimiento.conZonas(perfil, listOf("SandSliner", " GrinSluner ", "sandsliner"))
        assertEquals("a|b|exp:1|zonas:grinsluner,sandsliner", zonas)
        // Veinte minutos en zonas, matando el doble de lo que calcula el motor juntos.
        for (k in 0..20L) h.capturar("grupo", zonas, HistorialRendimiento.GRUPO, "$EN_LA_TORRE@c2", k * 60_000, HistorialRendimiento.Captura(0, 0, 0, 0, k * 33, 0, 0, null))
        val juntos = h.creencia(perfil, EN_LA_TORRE, 1_000.0, corriente = HistorialRendimiento.GRUPO)
        assertEquals(1.0, juntos.ratio, 1e-9)
        assertTrue(juntos.muestras >= 2, "el mapa ya se probó: no es uno por explorar")
        assertTrue(h.creencia(zonas, EN_LA_TORRE, 1_000.0, corriente = HistorialRendimiento.GRUPO).ratio > 1.2)
    }

    @Test fun `las dos cuentas, para elegir`() {
        val c = ComoCazaElGrupo.Comparacion(ComoCazaElGrupo.Forma("thor_v01", 8_290_000.0, 223.4), ComoCazaElGrupo.Forma("lhz_dun02", 4_020_000.0, 1_357.0, setOf("SandSliner")))
        fun nombre(m: String) = d.mapas[m]?.nombre ?: m
        assertEquals("En grupo: ≈ 8,29 M de EXP y 223 monstruos por hora entre todos (Volcán Thor (F1)). Por su cuenta: ≈ 4,02 M de EXP y 1.357 monstruos por hora " +
            "entre todos (${nombre("lhz_dun02")}).", ComoCazaElGrupo.texto(c, ::nombre))
        assertTrue(ComoCazaElGrupo.texto(c.copy(separados = null), ::nombre).endsWith(" Por su cuenta: en los mapas de su nivel nadie aguanta sin el grupo; irían juntos igual."))
        assertEquals(listOf("En grupo", "Farmear por mi cuenta"), ComoCazaElGrupo.NOMBRES)
    }
}
