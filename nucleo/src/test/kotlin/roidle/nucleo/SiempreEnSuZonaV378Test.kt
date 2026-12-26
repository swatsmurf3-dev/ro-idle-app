package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.378 (Angel, 26-dic: «Quita lo de si no aguantan sigan al líder»): con «Farmear por mi cuenta», cada uno caza su zona siempre. Lo que el cálculo
 * dice de cada uno ya no manda a nadie con quien lleva el grupo: sirve para elegir el mapa y para decir a quién le cuesta.
 *
 * Con un grupo de niveles 33 a 38, como el que usa ahora: Escudo (Espadachín) lleva el grupo y es el tanque; Espada (Espadachín), Arco (Arquero) y Vara
 * (Mago) pegan, y nadie apoya. Hasta la v1.377, en el Desierto Sograt (03) Vara se quedaba con Escudo: solo tomaría más de 400 pociones por hora.
 */
class SiempreEnSuZonaV378Test {
    private val d = DatosDelJuego.delRecurso()
    private val ROJA = Pociones.de(listOf(501), d)
    private val NARANJA = Pociones.de(listOf(502), d)
    private val SOGRAT = "moc_fild03"
    private val PAYON = "pay_fild02"
    private val ESFINGE = "in_sphinx2"
    private var n = 0
    private fun p(id: Int, donde: Long, refino: Int = 0, cantidad: Int = 1) = EnMochila(++n, id, 5, cantidad, donde, refino)
    private fun eden() = listOf(p(15010, 16, 5), p(2560, 4, 5), p(2457, 64, 5), p(5583, 256, 5))

    /** [busca]: la pieza de su build que le falta (las Sandalias con ranura, de los Coco de Monte Mjolnir). */
    private fun uno(nombre: String, clase: String, nivel: Int, deClase: Int, a: Atributos, hp: Int, sp: Int, arma: List<EnMochila>, pasivas: Map<Int, Int>, ataca: HabilidadOfensiva,
                    lleva: Boolean = false, pocion: Pocion = ROJA, busca: Boolean = false): PlanDeFarmeo.Integrante {
        val puesto = eden().filter { !busca || it.itemId != 2457 } + arma
        val yo = Maestrias.aplicar(Luchador.armar(nivel, a, hp, emptyMap(), puesto, d, clase, sumarEquipo = true, nivelClase = deClase), pasivas, emptySet(), d)
        val build = Build("b-$nombre", "b-$nombre", listOf(clase), "", emptyList(), emptyList(), equipoCompleto = listOf(
            EquipoDeFase("prueba", 30, 60, if (busca) listOf(PiezaDeBuild(RanuraDeBuild.CALZADO, SANDALIAS, emptyList(), "")) else emptyList(), emptyList())))
        return PlanDeFarmeo.Integrante(nombre, yo, clase, build, puesto, lider = lleva, tanque = lleva, habilidades = listOf(ataca), spMax = sp, pocion = pocion, farmarPorConta = true, zeny = 6_000)
    }
    private val SANDALIAS = 2402
    private fun equipo(pocion: Pocion = ROJA, busca: String = "") = listOf(
        uno("Escudo", "Swordman", 38, 28, Atributos(34, 1, 15, 20, 33, 1), 1081, 123, listOf(p(13423, 2, 5)), mapOf(2 to 10, 4 to 10), d.habilidad(5, 7, "Golpe Fulminante")!!, lleva = true, pocion = pocion, busca = busca == "Escudo"),
        uno("Espada", "Swordman", 37, 27, Atributos(33, 1, 14, 19, 33, 1), 1032, 120, listOf(p(13423, 2, 5), p(2101, 32)), mapOf(2 to 10, 4 to 10), d.habilidad(5, 6, "Golpe Fulminante")!!, pocion = pocion, busca = busca == "Espada"),
        uno("Arco", "Archer", 34, 25, Atributos(1, 18, 9, 4, 48, 1), 758, 102, listOf(p(1747, 34, 5), p(1750, 32768, cantidad = 3417)), mapOf(43 to 10, 44 to 1), d.habilidad(46, 3, "Disparo Doble")!!, pocion = pocion, busca = busca == "Arco"),
        uno("Vara", "Mage", 33, 24, Atributos(1, 1, 10, 41, 28, 1), 610, 331, listOf(p(1650, 2, 5), p(2101, 32)), mapOf(9 to 10), d.habilidad(19, 10, "Lanzas de Fuego")!!, pocion = pocion, busca = busca == "Vara"))
    private fun grupo(l: List<PlanDeFarmeo.Integrante>) = l.map {
        CazaEnGrupo.Miembro(it.nombre, it.yo, tanque = it.tanque, ataca = !it.apoyo, habilidades = it.habilidades, spMax = it.spMax, pocion = it.pocion, mochila = it.mochila, zeny = it.zeny)
    }
    private fun juntos(mapa: String, l: List<PlanDeFarmeo.Integrante>) = CazaEnGrupo.rendimiento(mapa, grupo(l), d, null, true)!!
    private fun zonas(mapa: String, l: List<PlanDeFarmeo.Integrante>) =
        juntos(mapa, l).let { r -> PilotoDelPase.repartir(null, PilotoDelPase.Mapa(mapa, r.abatesHora, emptyList(), r.riesgo), l, grupo(l), d, null, true).zonas!! }
    /** Los mapas de su nivel que abren para todos y donde el grupo junto aguanta: entre esos elige el autopiloto. */
    private fun mapas(l: List<PlanDeFarmeo.Integrante>) = (33..38).flatMap { PlanificadorDeRuta.mapasPara(it, d, null) }.distinct().filter { AccesoDelGrupo.entran(it, 33, d, null) }
        .mapNotNull { CazaEnGrupo.rendimiento(it, grupo(l), d, null, true) }.filter { it.riesgo.orden <= Riesgo.POCIONES.orden }
    private val LOS_TRES = setOf("Espada", "Arco", "Vara")

    @Test fun `en el Desierto Sograt cazan su zona los tres, tambien el Mago`() {
        val l = equipo()
        val z = zonas(SOGRAT, l)
        println(z)
        assertEquals(LOS_TRES, z.farmean)
        // A Vara le cuesta (por las pociones: cada pelea la aguanta) y se dice; caza su zona igual.
        val vara = z.justos.single()
        assertEquals(listOf("Vara", Riesgo.ARRIESGADO, true), listOf(vara.quien, vara.riesgo, vara.porPociones))
        assertTrue(vara.pocionesHora > 400, "$vara")
        assertEquals("Vara toma ahí ≈ ${PlanDeFarmeo.miles(vara.pocionesHora)} pociones por hora", vara.texto())
        // Matan más que juntos, y a cada uno le toca la misma EXP (están en el mismo mapa y canal).
        assertTrue(z.abatesHora > z.juntos * 1.5, "$z")
        assertEquals(l.map { it.nombre }.toSet(), z.expHora.keys)
        // Con la Poción Naranja toma menos y ya no le cuesta: nadie más cambia.
        zonas(SOGRAT, equipo(NARANJA)).let { assertEquals(LOS_TRES, it.farmean); assertTrue(it.justos.isEmpty(), "${it.justos}") }
    }

    @Test fun `ningun mapa los junta, y a quien le cuesta lo dice`() {
        val l = equipo()
        val todos = mapas(l)
        assertTrue(todos.size > 60, "${todos.size}")
        for (r in todos) {
            val z = zonas(r.mapa, l)
            assertEquals(LOS_TRES, z.farmean, r.mapa)
            assertEquals(z.riesgo.orden > Riesgo.POCIONES.orden, z.justos.isNotEmpty(), "${r.mapa}: $z")
            // Lo que cuenta para elegirlo nunca es más que lo que da, y es lo mismo donde a nadie le cuesta.
            val exp = z.expHora.values.sum()
            assertTrue(z.cuenta.expHora <= exp + 1e-6 && z.cuenta.zenyHora <= z.zenyHora + 1e-6 && z.cuenta.abatesHora <= z.abatesHora + 1e-6, "${r.mapa}: $z")
            if (z.justos.isEmpty()) { assertEquals(exp, z.cuenta.expHora, 1e-6); assertEquals(z.abatesHora, z.cuenta.abatesHora, 1e-6) }
        }
        assertEquals(listOf(1.0, 1.0, 0.5, 0.0), listOf(Riesgo.SEGURO, Riesgo.POCIONES, Riesgo.ARRIESGADO, Riesgo.MORTAL).map { PilotoDelPase.peso(it) })
    }

    @Test fun `el mapa se elige por como le va a cada uno solo`() {
        val l = equipo()
        val opciones = mapas(l).map { it.mapa to zonas(it.mapa, l) }
        val elegido = PilotoDelPase.mejorEnZonas(opciones) { it.second.cuenta.expHora }!!
        val z = opciones.toMap().getValue(elegido)
        val g = juntos(elegido, l)
        println("$elegido: ${z.expHora.values.sum()} de EXP y ${z.abatesHora} (juntos, ${g.expHora.values.sum()} y ${g.abatesHora})")
        assertEquals(PAYON, elegido)
        // Ahí aguantan todos, y dan más EXP y más monstruos que juntos ahí mismo.
        assertTrue(z.justos.isEmpty() && z.riesgo.orden <= Riesgo.POCIONES.orden, "$z")
        assertTrue(z.expHora.values.sum() > g.expHora.values.sum() && z.abatesHora > g.abatesHora * 2)
        // Ni el que más da juntos ni el que más daría sin mirar cómo les va: en esos, solos no aguanta ninguno.
        val masJuntos = mapas(l).maxBy { it.expHora.values.sum() }.mapa
        val sinMirar = opciones.maxBy { it.second.expHora.values.sum() }.first
        for (otro in listOf(masJuntos, sinMirar)) {
            assertTrue(otro != elegido)
            assertTrue(opciones.toMap().getValue(otro).justos.map { it.quien }.containsAll(LOS_TRES), "$otro: ${opciones.toMap().getValue(otro).justos}")
        }
    }

    @Test fun `donde a alguien lo pueden matar, solo si no hay otro`() {
        val l = equipo(NARANJA)
        // La Esfinge (B2): juntos la aguantan; solos, a Arco y a Vara los pueden matar.
        assertTrue(juntos(ESFINGE, l).riesgo.orden <= Riesgo.POCIONES.orden)
        val esfinge = zonas(ESFINGE, l)
        assertEquals(LOS_TRES, esfinge.farmean)
        assertEquals(Riesgo.MORTAL, esfinge.riesgo)
        assertEquals(setOf("Arco", "Vara"), esfinge.justos.filter { it.riesgo == Riesgo.MORTAL }.map { it.quien }.toSet())
        assertEquals("Arco puede morir ahí", esfinge.justos.first { it.quien == "Arco" }.texto())
        // Aunque fuera el que más da: con otro donde nadie puede morir, ese; sin ninguno, se va igual.
        val sograt = zonas(SOGRAT, l)
        val mucho = esfinge.copy(cuenta = PilotoDelPase.Cuenta(1e12, 1e12, 1e12))
        assertEquals("sograt", PilotoDelPase.mejorEnZonas(listOf("esfinge" to mucho, "sograt" to sograt)) { it.second.cuenta.expHora })
        assertEquals("esfinge", PilotoDelPase.mejorEnZonas(listOf("esfinge" to mucho)) { it.second.cuenta.expHora })
        assertNull(PilotoDelPase.mejorEnZonas(emptyList<Pair<String, PilotoDelPase.Zonas>>()) { it.second.cuenta.expHora })
    }

    @Test fun `el monstruo del pase o de una carta, en el mapa donde mejor les va por separado`() {
        val mob = 1104 // Coco
        val suyos = d.mapas.filter { (_, i) -> i.spawn.any { it.first == mob } }.keys.sorted()
        assertTrue(suyos.size >= 3, "$suyos")
        // Juntos matan más en el primero; separados, en el segundo (contando lo de cada uno según su riesgo); en el tercero pueden morir.
        val juntosAhi = suyos.withIndex().associate { (i, m) -> m to 1_000.0 - i }
        fun z(cuenta: Double, riesgo: Riesgo = Riesgo.SEGURO) = PilotoDelPase.Zonas(LOS_TRES, 2_000.0, 1_000.0, riesgo, cuenta = PilotoDelPase.Cuenta(0.0, 0.0, cuenta))
        fun elige(enZonas: ((PilotoDelPase.Mapa) -> PilotoDelPase.Zonas?)?) =
            PilotoDelPase.mapaPara(mob, 99, d, null, enZonas = enZonas) { mapa, _ -> juntosAhi.getValue(mapa) to Riesgo.SEGURO }!!.mapa
        val porParte = suyos.associateWith { m -> juntosAhi.getValue(m) * PilotoDelPase.parteDe(mob, m, d.mapas.getValue(m).spawn.map { it.first }.toSet() - mob, d) }
        assertEquals(porParte.maxBy { it.value }.key, elige(null), "en grupo, como siempre")
        assertEquals(suyos[1], elige { m -> when (m.mapa) { suyos[1] -> z(1_500.0); suyos[2] -> z(9_000.0, Riesgo.MORTAL); else -> z(900.0) } })
        assertEquals(suyos[2], elige { m -> z(if (m.mapa == suyos[2]) 9_000.0 else 1.0, Riesgo.MORTAL) }, "en todos puede morir alguien: el que más da")
        assertEquals(elige(null), elige { null }, "sin nadie que se separe, como siempre")
    }

    @Test fun `quienes pueden separarse, por su papel`() {
        val l = equipo()
        fun nombres(x: List<PlanDeFarmeo.Integrante>) = PilotoDelPase.papeles(x).pueden.map { it.nombre }
        assertEquals(listOf("Espada", "Arco", "Vara"), nombres(l))
        // El que solo apoya va con quien lleva el grupo; el Bot que no ofrece el modo, también.
        assertEquals(listOf("Espada", "Arco"), nombres(l.map { if (it.nombre == "Vara") it.copy(apoyo = true) else it }))
        assertEquals(listOf("Arco", "Vara"), nombres(l.map { if (it.nombre == "Espada") it.copy(farmarPorConta = false) else it }))
        // Si lo lleva el que apoya, uno que pega se queda con él: el tanque o, sin tanque, el de más HP.
        val conSacerdote = l.map { if (it.lider) it.copy(apoyo = true, tanque = false) else it }
        PilotoDelPase.papeles(conSacerdote).let { assertEquals("Espada", it.conElSacerdote?.nombre); assertEquals(listOf("Arco", "Vara"), it.pueden.map { p -> p.nombre }) }
        assertEquals("Arco", PilotoDelPase.papeles(conSacerdote.map { if (it.nombre == "Arco") it.copy(tanque = true) else it }).conElSacerdote?.nombre)
    }

    // ── Buscando piezas del equipo ──

    @Test fun `buscando una pieza, todos en su zona y nunca en grupo`() {
        val l = equipo(busca = "Espada")
        val listas = l.associate { it.nombre to PlanDeFarmeo.piezas(it, d) }
        assertEquals(listOf(SANDALIAS), listas.getValue("Espada").map { it.itemId })
        for (comun in listOf(true, false)) {
            val e = PlanDeFarmeo.evaluar(l, grupo(l), PlanDeFarmeo.Modo.SOLO, comun, 33, d, null, true)
            assertTrue(e.opciones.isNotEmpty(), PlanDeFarmeo.porQueNo(e, l, d))
            assertTrue(e.opciones.all { it.modo == PlanDeFarmeo.Modo.SOLO && it.farmean == LOS_TRES }, "$comun: ${e.opciones.map { it.mapa to it.farmean }}")
            val s = assertNotNull(e.salida)
            println(s.texto(d))
            assertEquals(comun, s.enBolsaComun)
            for (quien in LOS_TRES) assertEquals(EditarConfig.FARMAR, PlanDeFarmeo.modoDe(quien, s, liderEnElMapa = true))
            // Con la bolsa común cazan todos lo de la pieza; con «Quien recoge, gana», quien no busca nada ahí caza todo el mapa.
            assertEquals(if (comun) LOS_TRES else setOf("Espada"), s.objetivosDe.keys)
            // Lo que cuesta a alguien se dice; no es el gasto de una salida contra un mini jefe (que se deja a la primera muerte).
            assertNull(s.gasto)
            for (j in s.justos) assertTrue(j.texto() in s.texto(d), s.texto(d))
        }
        // «En grupo» sigue igual.
        assertTrue(PlanDeFarmeo.evaluar(l, grupo(l), PlanDeFarmeo.Modo.GRUPO, true, 33, d, null, true).opciones.all { it.modo == PlanDeFarmeo.Modo.GRUPO && it.justos.isEmpty() })
    }

    @Test fun `una salida donde a alguien le cuesta cuenta menos, y donde lo pueden matar va la ultima`() {
        val pieza = PlanDeFarmeo.Pieza("Espada", SANDALIAS, "Sandalias [1]")
        val a = PlanDeFarmeo.Aporte(pieza, 1.0)
        assertEquals(1.0, a.cuenta)
        val buena = PlanDeFarmeo.Salida("a", PlanDeFarmeo.Modo.SOLO, emptyList(), LOS_TRES, emptyMap(), listOf(a), 100.0, Riesgo.SEGURO, 1)
        val leCuesta = buena.copy(mapa = "b", aportes = listOf(PlanDeFarmeo.Aporte(pieza, 1.4, 0.7)), riesgo = Riesgo.ARRIESGADO)
        assertTrue(leCuesta.piezasHora > buena.piezasHora && leCuesta.provecho < buena.provecho && leCuesta.valeHora < buena.valeHora)
    }
}
