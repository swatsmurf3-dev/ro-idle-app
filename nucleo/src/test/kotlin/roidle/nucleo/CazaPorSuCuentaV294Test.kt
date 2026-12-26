package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.294: la líder de cada uno de tus grupos caza el Pase de Batalla, las cartas del Álbum y las piezas de la build de todas las de su grupo,
 * como el grupo del autopiloto ([CazaPorSuCuenta.elegirEnGrupo]). Angel, 19-dic: «Se supone que la app es para que todo se automatice».
 * Hasta la v1.292, lo de una cuenta que iba en un grupo que no era el del autopiloto esperaba.
 */
class CazaPorSuCuentaV294Test {
    private val d = DatosDelJuego.delRecurso()
    private val pocion = Pociones.de(listOf(504, 503, 505), d)

    private fun estado(vararg m: MisionDelPase) = EstadoDelPase(1, 50, 0, 1000, m.toList(), 0, null, null)
    private fun mision(id: String, mob: Int, alvo: Int, prog: Int, semanal: Boolean = false, paga: Boolean = true) =
        MisionDelPase(id, "x", mob, alvo, prog, false, paga, semanal, true, "")
    /** A cuál de [mobs] se caza en [mapa] ignorando a [ignorar] (el que vive ahí y no se ignora). */
    private fun cazado(mapa: String, ignorar: Set<Int>, mobs: List<Int> = listOf(1002, 1007)): Int? =
        mobs.firstOrNull { m -> m !in ignorar && d.mapas[mapa]?.spawn.orEmpty().any { it.first == m } }
    /** Un mundo simple para el pase: tantos abates como monstruos de ese hay en el mapa; seguro. */
    private val simple: (String, Set<Int>) -> Pair<Double, Riesgo>? = { mapa, i ->
        cazado(mapa, i)?.let { mob -> d.mapas[mapa]?.spawn.orEmpty().filter { it.first == mob }.sumOf { it.second }.toDouble() * 10 to Riesgo.SEGURO }
    }

    // Arkan: el Poring en una diaria. Bruma: el Fabre en una diaria y el Poring en una semanal.
    private val paseArkan = estado(mision("a1", 1002, 20, 15))
    private val paseBruma = estado(mision("b1", 1007, 5, 0), mision("b2", 1002, 20, 2, semanal = true))

    @Test fun `el pase del grupo es el monstruo que mas de ellas necesitan, con quien y cuanto le falta a cada una`() {
        // Bruma sola iría por el Fabre (las dos le faltan a una sola: primero la diaria).
        val sola = CazaPorSuCuenta.elegir("Bruma", 10, d, null, null, null, paseBruma, simular = simple)
        assertEquals(1007, sola.objetivo?.mob, sola.motivo)
        // Con Arkan en su grupo, el Poring: lo necesitan las dos.
        val e = CazaPorSuCuenta.elegirEnGrupo(10, d, null, null, null, mapOf("Arkan" to paseArkan, "Bruma" to paseBruma), simular = simple)
        val o = assertNotNull(e.objetivo, e.motivo)
        assertEquals(CazaPorSuCuenta.Tipo.PASE, o.tipo)
        assertEquals(1002, o.mob)
        assertEquals(5 + 18, o.faltan, "lo que les falta a las dos")
        assertTrue(o.texto.startsWith("Pase: caza Poring en "), o.texto)
        assertTrue(o.texto.endsWith(" · Arkan 15/20 · Bruma 2/20"), o.texto)
        assertTrue(1002 !in o.mapa.ignorar)
        // El mismo mapa que elegiría una sola con esa misión: solo cambia el texto (a quién le falta).
        val unaSola = CazaPorSuCuenta.elegir("Arkan", 10, d, null, null, null, paseArkan, simular = simple).objetivo!!
        assertEquals(unaSola.mapa, o.mapa)
        assertTrue(unaSola.texto.endsWith(" · 15/20"), unaSola.texto)
        // Mientras le falte a alguna, sigue con el mismo, aunque ya no sea el que más necesitan.
        val soloBruma = estado(mision("b1", 1007, 5, 0), mision("b2", 1002, 20, 2, semanal = true), mision("b3", 1007, 30, 0))
        val sigue = CazaPorSuCuenta.elegirEnGrupo(10, d, null, null, null, mapOf("Arkan" to estado(), "Bruma" to soloBruma), actual = o, simular = simple)
        assertEquals(1002, sigue.objetivo?.mob)
    }

    @Test fun `el pase del grupo, sin mapa seguro o sin misiones, lo dice de todas`() {
        val pases = mapOf("Arkan" to paseArkan, "Bruma" to paseBruma)
        val ninguno = CazaPorSuCuenta.elegirEnGrupo(10, d, null, null, null, pases) { _, _ -> 50.0 to Riesgo.MORTAL }
        assertNull(ninguno.objetivo)
        assertEquals(setOf(1002, 1007), ninguno.descartes.map { it.mob }.toSet())
        assertTrue(ninguno.descartes.all { it.motivo.endsWith(": ningún mapa abierto para el nivel 10 donde su grupo lo cace sin riesgo") },
            ninguno.descartes.joinToString { it.motivo })
        assertTrue(ninguno.motivo.startsWith("Pase: no les quedan misiones de cazar que les convengan ("), ninguno.motivo)
        // No compensa (menos del 40 % de su mejor mapa): se deja una hora, como el de una sola.
        val caro = CazaPorSuCuenta.elegirEnGrupo(10, d, null, null, null, pases, valor = { m, i -> if (cazado(m, i) == 1002) 30.0 else 80.0 },
            valorMejor = 100.0, simular = simple)
        assertEquals(1007, caro.objetivo?.mob)
        assertEquals(CazaPorSuCuenta.HORAS_NO_COMPENSA, caro.descartes.single { it.mob == 1002 }.horas)
        // Sin misiones de cazar que sumen XP en ninguna.
        val hechas = mapOf("Arkan" to estado(mision("a1", 1002, 20, 20)), "Bruma" to estado(mision("b1", 1007, 5, 0, paga = false)))
        assertEquals("Pase: a ninguna de su grupo le quedan misiones de cazar que sumen XP.",
            CazaPorSuCuenta.elegirEnGrupo(10, d, null, null, null, hechas, simular = simple).motivo)
        // Sin pases (todas lo tienen apagado o todavía sin su estado): nada del pase.
        assertEquals("", CazaPorSuCuenta.elegirEnGrupo(10, d, null, null, null, emptyMap(), simular = simple).motivo)
    }

    // Uno de nivel 30 para las cartas (el de PilotoDeCartasTest) y el catálogo del Álbum con las cartas de los monstruos del juego.
    private val luchador30 = Luchador.armar(30, Atributos(40, 30, 20, 1, 30, 10), 1500, emptyMap(), emptyList(), d)
    private fun simular30(mapa: String, ignorar: Set<Int>) = MotorDeCaza.rendimiento(mapa, luchador30, d, null, ignorar)?.let { it.abatesHora to it.riesgo }
    private val catalogo: Map<Int, AlbumDeCartas.Carta> = d.monstruos.values.flatMap { m ->
        m.drops.map { it.first }.filter { d.objeto(it)?.tipo?.contains("Carta") == true || it in 4001..4999 }
            .map { AlbumDeCartas.Carta(it, "Carta $it", if (m.jefe) "mvp" else "comum", null) }
    }.associateBy { it.id }
    private val todasLasCartas = PilotoDeCartas.faltan(catalogo, emptySet(), emptyList())

    @Test fun `las cartas del grupo, la que mas rinde contando la parte de las que la necesitan`() {
        val sola = CazaPorSuCuenta.elegir("Arkan", 30, d, null, null, todasLasCartas, null, simular = ::simular30).objetivo!!
        // Les faltan a las dos: lo que cae le sirve a una de las dos, como a una sola.
        val dos = CazaPorSuCuenta.elegirEnGrupo(30, d, null, null, mapOf("Arkan" to todasLasCartas, "Bruma" to todasLasCartas), null, simular = ::simular30)
        val o = assertNotNull(dos.objetivo, dos.motivo)
        assertEquals(CazaPorSuCuenta.Tipo.CARTAS, o.tipo)
        assertEquals(sola.carta, o.carta)
        assertEquals(sola.rinde, o.rinde, 1e-9)
        assertTrue(o.texto.startsWith("Cartas: busca "), o.texto)
        assertTrue(o.texto.endsWith(" · la necesitan para su Álbum: Arkan, Bruma"), o.texto)
        // A Bruma no le falta ninguna: de cada dos que caen, una le sirve a Arkan (rinde la mitad) y solo la necesita ella.
        val una = CazaPorSuCuenta.elegirEnGrupo(30, d, null, null, mapOf("Arkan" to todasLasCartas, "Bruma" to emptySet()), null, simular = ::simular30).objetivo!!
        assertEquals(sola.carta, una.carta)
        assertEquals(sola.rinde / 2, una.rinde, 1e-9)
        assertTrue(una.texto.endsWith(" · la necesitan para su Álbum: Arkan"), una.texto)
        // Sin ninguna por buscar, o sin un mapa seguro para el grupo, lo dice de todas.
        assertEquals("Cartas: a ninguna de su grupo le falta una carta común.",
            CazaPorSuCuenta.elegirEnGrupo(30, d, null, null, mapOf("Arkan" to emptySet(), "Bruma" to emptySet()), null) { _, _ -> null }.motivo)
        assertEquals("Cartas: ninguna de las que les faltan tiene un mapa abierto para el nivel 30 donde su grupo la cace sin riesgo.",
            CazaPorSuCuenta.elegirEnGrupo(30, d, null, null, mapOf("Arkan" to todasLasCartas), null) { _, _ -> 999.0 to Riesgo.MORTAL }.motivo)
    }

    // El Knight y el Cruzado de PlanDeFarmeoTest, nivel 70: al Knight le faltan las Sandálias[1] de su build (caen de los Koko); el Cruzado
    // ya las tiene.
    private fun pieza(i: Int, id: Int, donde: Long) = EnMochila(i, id, if (donde == 2L) 4 else 5, 1, donde, 4)
    private fun build(id: String, clase: String) = Build(id, id, listOf(clase), "", emptyList(), emptyList(),
        equipoCompleto = listOf(EquipoDeFase("prueba", 60, 80, listOf(PiezaDeBuild(RanuraDeBuild.CALZADO, 2402, emptyList(), "")), emptyList())))
    private val eqKnight = listOf(pieza(1, 1463, 0x02L), pieza(2, 2316, 0x10L), pieza(3, 2505, 0x04L))
    private val eqCruzado = listOf(pieza(1, 1119, 0x02L), pieza(2, 2105, 0x20L), pieza(3, 2316, 0x10L), pieza(4, 2505, 0x04L), pieza(5, 2402, 0x40L))
    private val knight = Luchador.armar(70, Atributos(79, 9, 48, 1, 31, 1), HpDeClase.estimar("Knight", 70, 48).toInt(), emptyMap(), eqKnight, d, "Knight")
    private val cruzado = Luchador.armar(70, Atributos(58, 7, 71, 9, 29, 1), HpDeClase.estimar("Crusader", 70, 71).toInt(), emptyMap(), eqCruzado, d, "Crusader")
    private val habKnight = listOf(56 to 10, 57 to 10, 5 to 10).mapNotNull { (id, n) -> d.habilidad(id, n, "") }
    private val habCruzado = listOf(253 to 10, 5 to 10).mapNotNull { (id, n) -> d.habilidad(id, n, "") }
    private val spKnight = SpDeClase.estimar("Knight", 70, 1).toInt()
    private val spCruzado = SpDeClase.estimar("Crusader", 70, 9).toInt()
    private fun equipo(cruzadoSinSandalias: Boolean = false, lumenConSandalias: Boolean = false): CazaPorSuCuenta.EquipoDelGrupo {
        val l = listOf(
            PlanDeFarmeo.Integrante("Lumen", knight, "Knight", build("knight", "Knight"),
                if (lumenConSandalias) eqKnight + pieza(9, 2402, 0L) else eqKnight, lider = true, habilidades = habKnight, spMax = spKnight, pocion = pocion),
            PlanDeFarmeo.Integrante("Vesper", cruzado, "Crusader", build("cruzado", "Crusader"), if (cruzadoSinSandalias) eqCruzado.dropLast(1) else eqCruzado,
                tanque = true, habilidades = habCruzado, spMax = spCruzado, pocion = pocion),
        )
        val m = l.map { CazaEnGrupo.Miembro(it.nombre, it.yo, tanque = it.tanque, ataca = !it.apoyo, habilidades = it.habilidades, spMax = it.spMax, pocion = it.pocion) }
        return CazaPorSuCuenta.EquipoDelGrupo(l, m, botinComun = true)
    }

    @Test fun `el equipo del grupo, las piezas de todas con el grupo junto y para quien es cada una`() {
        val e = CazaPorSuCuenta.elegirEnGrupo(70, d, null, equipo(), null, null) { _, _ -> null }
        println("Equipo del grupo: ${e.objetivo?.texto ?: e.motivo}")
        val o = assertNotNull(e.objetivo, e.motivo)
        assertEquals(CazaPorSuCuenta.Tipo.EQUIPO, o.tipo)
        assertTrue(PlanDeFarmeo.chance(o.mob, 2402, d) > 0, "caza al que suelta las Sandálias")
        assertEquals(setOf("Lumen"), o.piezas.map { it.pieza.quien }.toSet(), "solo a Lumen le faltan")
        assertTrue(o.texto.startsWith("Equipo: busca "), o.texto)
        assertTrue(o.texto.contains(" para Lumen (una cada "), o.texto)
        assertTrue(AccesoDelGrupo.entran(o.mapa.mapa, 70, d, null))
        assertTrue(o.mapa.riesgo.orden <= Riesgo.POCIONES.orden)
        // A las dos les faltan: las de las dos, cada una con su nombre.
        val dos = CazaPorSuCuenta.elegirEnGrupo(70, d, null, equipo(cruzadoSinSandalias = true), null, null) { _, _ -> null }.objetivo!!
        assertEquals(setOf("Lumen", "Vesper"), dos.piezas.map { it.pieza.quien }.toSet())
        assertTrue(dos.texto.contains(" para Vesper (una cada "), dos.texto)
        // Con la bolsa común recogen todos y lo de cada baja va por turnos (v1.375, medido en el juego): a la que las busca sola le toca 1 de cada
        // 2; buscándolas las dos, todo lo que cae le sirve a alguien.
        assertTrue(o.recogen.isEmpty() && dos.recogen.isEmpty())
        assertEquals(o.rinde * 2, dos.rinde, 1e-9)
        // Si el juego dejara dirigir la recogida (como contaba la v1.371), una sola recogería todo.
        val dirigida = dirigiendoLaRecogida { CazaPorSuCuenta.elegirEnGrupo(70, d, null, equipo(), null, null) { _, _ -> null }.objetivo!! }
        assertEquals(setOf("Lumen"), dirigida.recogen)
        assertEquals(dos.rinde, dirigida.rinde, 1e-9)
        // Cuando ya no les falta ninguna: el pase de todas (v1.352: sin tope por día).
        val completas = CazaPorSuCuenta.elegirEnGrupo(70, d, null, equipo(lumenConSandalias = true), null, mapOf("Lumen" to estado(mision("l1", 1002, 20, 0))), simular = simple)
        assertEquals(CazaPorSuCuenta.Tipo.PASE, completas.objetivo?.tipo, completas.motivo)
        // Sin piezas que buscar en ninguna, lo dice de todas.
        val sinPiezas = equipo(lumenConSandalias = true)
        assertEquals("Equipo: a ninguna de su grupo le falta una pieza de su build que caiga de monstruos y rinda más que lo que lleva.",
            CazaPorSuCuenta.elegirEnGrupo(70, d, null, sinPiezas, null, null) { _, _ -> null }.motivo)
        // Con «Farmear el equipo» apagado en la ficha de Lumen, sus piezas no se buscan (caza con su grupo igual).
        val apagadoLumen = equipo().let { q -> q.copy(integrantes = q.integrantes.map { if (it.nombre == "Lumen") it.copy(buscaPiezas = false) else it }) }
        assertNull(CazaPorSuCuenta.elegirEnGrupo(70, d, null, apagadoLumen, null, null) { _, _ -> null }.objetivo)
    }

    @Test fun `lo del grupo sigue mientras a alguna le sirva`() {
        val poring = CazaPorSuCuenta.elegirEnGrupo(10, d, null, null, null, mapOf("Arkan" to paseArkan, "Bruma" to paseBruma), simular = simple).objetivo!!
        // A Arkan le falta el Poring; a Bruma ya no: sigue.
        assertTrue(CazaPorSuCuenta.sigueEnGrupo(poring, listOf(paseArkan, estado(mision("b1", 1007, 5, 0))), emptyList()))
        // A ninguna: no sigue.
        val hecho = estado(mision("a1", 1002, 20, 20))
        assertFalse(CazaPorSuCuenta.sigueEnGrupo(poring, listOf(hecho, estado(mision("b1", 1007, 5, 0))), emptyList()))
        // Sin el estado del pase de una no se sabe: sigue.
        assertTrue(CazaPorSuCuenta.sigueEnGrupo(poring, listOf(hecho, null), emptyList()))
        // Nadie hace el pase: no sigue.
        assertFalse(CazaPorSuCuenta.sigueEnGrupo(poring, emptyList(), emptyList()))
        // Las cartas: mientras le falte esa a alguna (sin el estado de su Álbum, sigue); el equipo, siempre.
        val carta = poring.copy(tipo = CazaPorSuCuenta.Tipo.CARTAS, carta = 4001)
        assertTrue(CazaPorSuCuenta.sigueEnGrupo(carta, emptyList(), listOf(setOf(4002), setOf(4001))))
        assertFalse(CazaPorSuCuenta.sigueEnGrupo(carta, emptyList(), listOf(setOf(4002), emptySet())))
        assertTrue(CazaPorSuCuenta.sigueEnGrupo(carta, emptyList(), listOf(setOf(4002), null)))
        val eq = poring.copy(tipo = CazaPorSuCuenta.Tipo.EQUIPO)
        assertTrue(CazaPorSuCuenta.sigueEnGrupo(eq, emptyList(), emptyList()))
    }

    @Test fun `el orden del grupo es el de una sola, con los motivos de todas`() {
        val nada = CazaPorSuCuenta.elegirEnGrupo(70, d, null, equipo(lumenConSandalias = true), mapOf("Lumen" to emptySet(), "Vesper" to emptySet()),
            mapOf("Lumen" to estado(), "Vesper" to estado())) { _, _ -> null }
        assertNull(nada.objetivo)
        assertEquals("Equipo: a ninguna de su grupo le falta una pieza de su build que caiga de monstruos y rinda más que lo que lleva. Pase: a ninguna de su grupo le quedan misiones de cazar que sumen XP. " +
            "Cartas: a ninguna de su grupo le falta una carta común.", nada.motivo)
    }
}
