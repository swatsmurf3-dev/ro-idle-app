package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Las builds oficiales del juego, enteras y para seguirlas (v1.385; Angel: «actualices las builds oficiales ya que hay unas trascendidas también
 * oficiales etc, no ocupas medirlas, son las oficiales»): los atributos de cada nivel, las habilidades en el orden en que las aprende la app, el equipo
 * de cada fase y, en las que empiezan al renacer, lo que se hace hasta entonces.
 */
class BuildsOficialesV385Test {
    private val d = DatosDelJuego.delRecurso()
    private val crudo = JSONObject(javaClass.getResourceAsStream("/roidle/nucleo/juego.json")!!.readBytes().toString(Charsets.UTF_8))
    private fun oficial(id: String) = d.oficiales.first { it.id == id }
    /** Cada oficial y su parte trascendida, si la trae. */
    private val todas = d.oficiales.flatMap { listOfNotNull(it, it.trascendida) }

    /** Puntos de atributo al nivel [n] (la tabla trae los de cada nivel; el 1 son los iniciales). */
    private fun puntos(n: Int) = d.puntosPorNivel.take(n + 1).sum()
    private fun gastado(a: Atributos) = a.lista().sumOf { v -> (1 until v).sumOf { SeguirBuild.costo(it) } }
    private fun trasRenacer(b: Build) = Trascendidas.es(b.guiaOficial!!.clase)

    /** Las habilidades de cada primera clase en el servidor (las de misión, 142 a 157, no gastan puntos). */
    private val primeras = mapOf("Swordman" to 2..8, "Mage" to 9..21, "Acolyte" to 22..35, "Merchant" to 36..42, "Archer" to 43..47, "Thief" to 48..53, "Taekwon" to 411..426)
    /** Los puntos de habilidad de la última clase: 49 en las segundas, 69 en las trascendidas y en las que no tienen segunda; 98 el Superprincipiante. */
    private fun ultima(b: Build) = when { trasRenacer(b) || b.camino.last() in setOf("Gunslinger", "Ninja") -> 69; b.camino.last() == "Supernovice" -> 98; else -> 49 }

    @Test fun `las 33 de la wiki, aparte de las de la app`() {
        assertEquals(33, d.oficiales.size)
        assertEquals(BuildsOficiales.leer(crudo.optJSONArray("buildsOficiales")).map { it.id }, d.oficiales.map { it.id })
        assertTrue(d.oficiales.all { it.oficial && !it.calculada } && d.builds.none { it.oficial })
        assertEquals(d.builds.size + 33, d.todasLasBuilds.map { it.id }.toSet().size)
        for (b in d.todasLasBuilds) assertSame(b, d.build(b.id))
        assertNull(d.build(null)); assertNull(d.build("no-existe"))
        // El camino de cada una, el de las de la app de su misma clase. De Maestro de Taekwon y de Vinculador de Almas la app no tiene ninguna.
        for (b in d.oficiales) assertTrue(d.builds.any { it.camino == b.camino } || b.camino in listOf(listOf("Novice", "Taekwon", "Star_Gladiator"),
            listOf("Novice", "Taekwon", "Soul_Linker")), "${b.id}: ${b.camino}")
        // La que el juego recomienda de cada clase, y su guía entera.
        assertEquals(setOf("Knight/lanca", "Crusader/fe", "Sage/magia", "Hunter/arco", "Priest/exorcista", "Assassin/katar-critico", "Rogue/ataque-duplo"),
            d.oficiales.filter { it.guiaOficial!!.id == it.id && it.guiaOficial!!.recomendada }.map { it.id }.toSet())
        for (b in todas) {
            val g = b.guiaOficial!!
            assertTrue(g.dificultad in setOf("Fácil", "Media", "Difícil") && g.costo in setOf("Barato", "Medio", "Alto"), "${b.id}: ${g.dificultad}, ${g.costo}")
            assertTrue(g.papel.isNotEmpty() && g.aFavor.isNotEmpty() && g.enContra.isNotEmpty() && g.atributos.isNotBlank() && b.resumen.isNotBlank(), b.id)
            assertTrue(g.fases.size >= 3 && g.fases.first().desde == 1 && g.fases.last().hasta == 99 && g.fases.all { it.objetivo.isNotBlank() } && g.fases.first().habilidades.isNotEmpty(), b.id)
        }
    }

    @Test fun `los atributos de cada nivel alcanzan y no bajan`() {
        for (b in todas) {
            var hasta = 0
            var antes = Atributos(1, 1, 1, 1, 1, 1)
            for (f in b.fases) {
                assertEquals(hasta + 1, f.desde, "${b.id}: ${b.nombre}")
                val hay = puntos(f.hasta) + if (trasRenacer(b)) 52 else 0
                assertTrue(gastado(f.objetivo) <= hay, "${b.nombre}: hasta el ${f.hasta} cuesta ${gastado(f.objetivo)} y hay $hay")
                // El Vinculador de Almas rehace sus atributos al cambiar de clase, como dice su guía.
                if (b.id == "Soul_Linker/esma" && f.desde == 41) assertTrue("rehaz todo en INT" in b.guiaOficial!!.atributos)
                else antes.lista().zip(f.objetivo.lista()).forEach { (x, y) -> assertTrue(y >= x, "${b.nombre}: un atributo baja en ${f.desde}–${f.hasta}") }
                antes = f.objetivo; hasta = f.hasta
            }
            assertEquals(99, hasta, b.id)
        }
        assertEquals(Atributos(83, 90, 33, 1, 56, 1), oficial("Assassin_Cross/duas-adagas").trascendida!!.fase(99)!!.objetivo)
    }

    @Test fun `la app aprende las habilidades de cada clase con sus puntos`() {
        for (b in todas) {
            assertTrue(b.habilidades.all { it.nombre.isNotBlank() && it.codigo.isNotBlank() }, "${b.nombre}: ${b.habilidades}")
            val mision = b.habilidades.filter { b.guiaOficial!!.mision(it.id) != null || it.id in 142..157 }.map { it.id }.toSet()
            val porSuClase = primeras[b.camino.getOrNull(1)] ?: IntRange.EMPTY
            val niveles = HashMap<Int, Int>()
            /** Sube hasta [puntos] con lo que el servidor lista en esa clase, como la sesión: uno por vez, en el orden de la build. Lo que sobró. */
            fun subir(puntos: Int, lista: Set<Int>): Int {
                lista.forEach { niveles.putIfAbsent(it, 0) }
                for (i in 0 until puntos) {
                    val h = SeguirBuild.siguienteHabilidad(b, niveles.filterKeys { it in lista }, mision) ?: return puntos - i
                    niveles[h.id] = niveles.getValue(h.id) + 1
                }
                return 0
            }
            val suyas = b.habilidades.map { it.id }.toSet() - mision
            if (b.camino.size > 2 || b.camino.last() in setOf("Gunslinger", "Ninja")) assertEquals(0, subir(9, setOf(1)), b.nombre)
            // En la primera clase, los 39 puntos (se cambia en el nivel de clase 40; la del Maestro de Taekwon, en el 50: v1.388): ninguno queda para una
            // habilidad que no sea de su build.
            val enLaPrimera = (b.guiaOficial!!.cambiaEn ?: 40) - 1
            if (b.camino.size > 2) assertEquals(0, subir(enLaPrimera, suyas.filter { it in porSuClase }.toSet()), "${b.nombre}: le sobran puntos en ${b.camino[1]}")
            // En la última, cada paso. Lo que la wiki da para quien cambia en el nivel de clase 50 queda para el final, por si sobran: unos 10 puntos.
            subir(ultima(b), suyas)
            val pasos = SeguirBuild.ordenDeAprendizaje(b)
            val siSobran = BuildsOficiales.siSobran(b)
            assertEquals(emptyMap(), pasos.dropLast(siSobran).filter { (h, nv) -> h.id !in mision && niveles.getValue(h.id) < nv }.associate { (h, nv) -> h.nombre to (niveles[h.id] to nv) },
                "${b.nombre}: no llega")
            assertEquals(siSobran > 0, b.habilidades.any { it.id !in mision && niveles[it.id] != it.nivel }, b.nombre)
            assertTrue(b.habilidades.filter { it.id !in mision }.sumOf { it.nivel - niveles.getValue(it.id) } <= 10, b.nombre)
            // Al renacer sin una oficial propia (el Paladín, con las del Cruzado) sigue la misma, con más puntos: ahí llega a todo.
            if (!trasRenacer(b) && b.trascendida == null && Trascendidas.renace(b.camino.last())) {
                niveles.clear(); subir(9, setOf(1)); subir(39, suyas.filter { it in porSuClase }.toSet()); subir(69, suyas)
                assertEquals(emptyMap(), b.habilidades.filter { it.id !in mision && niveles[it.id] != it.nivel }.associate { it.nombre to (niveles[it.id] to it.nivel) }, "${b.nombre}, al renacer")
                assertNull(SeguirBuild.siguienteHabilidad(b, niveles, mision), b.nombre)
            }
            // Cada paso sube de verdad, y termina en lo que pide la build.
            assertEquals(b.habilidades.associate { it.id to it.nivel }, pasos.groupBy({ it.first.id }, { it.second }).mapValues { it.value.last() }, b.nombre)
            assertTrue(pasos.all { (h, nv) -> b.guiaOficial!!.let { g -> g.mision(h.id) != null || g.porque(h.id, nv).isNotBlank() || g.fases.none { f -> f.habilidades.any { it.id == h.id } } } }, b.nombre)
        }
    }

    @Test fun `las que empiezan al renacer siguen hasta entonces una de su clase`() {
        val sniper = 4012; val asesinoCruzado = 4013
        assertEquals(setOf("Sniper/arco", "Assassin_Cross/duas-adagas"), d.oficiales.filter { it.empiezaAlRenacer }.map { it.id }.toSet())
        assertEquals(setOf("Hunter/arco", "Sniper/arco", "Assassin_Cross/duas-adagas"), d.oficiales.filter { it.trascendida != null }.map { it.id }.toSet())
        // La del Francotirador: hasta renacer, la del Cazador de su mismo estilo; y la del Cazador sigue con ella.
        val arco = oficial("Hunter/arco"); val francotirador = oficial("Sniper/arco")
        assertEquals("Francotirador de Arco (DES y AGI)", francotirador.nombre)
        assertEquals("Hunter/arco", francotirador.guiaOficial!!.id)
        assertEquals(arco.fases to arco.equipoCompleto, francotirador.fases to francotirador.equipoCompleto)
        assertTrue(francotirador.resumen.startsWith("Empieza al renacer: hasta entonces sigue la oficial «Cazador de Arco (DES y AGI)»."), francotirador.resumen)
        for (b in listOf(arco, francotirador)) {
            assertSame(b, b.paraClase(11)); assertSame(b, b.paraClase(null))
            val t = b.paraClase(sniper)
            assertEquals(listOf(b.id, "Francotirador de Arco (DES y AGI)", "Sniper/arco"), listOf(t.id, t.nombre, t.guiaOficial!!.id))
            assertEquals(Atributos(1, 89, 38, 1, 99, 1), t.fase(99)!!.objetivo)
            assertEquals(listOf("Novice", "Archer", "Hunter", "Novice_High", "Archer_High", "Sniper"), Trascendidas.camino(t))
        }
        // La del Asesino Cruzado de dos dagas no tiene una igual de Asesino: hasta renacer, la que el juego recomienda (y esa no la hereda).
        val dagas = oficial("Assassin_Cross/duas-adagas"); val katar = oficial("Assassin/katar-critico")
        assertEquals("Assassin/katar-critico", dagas.guiaOficial!!.id)
        assertEquals(katar.equipoCompleto, dagas.equipoCompleto); assertNull(katar.trascendida)
        assertEquals("Assassin_Cross/duas-adagas", dagas.paraClase(asesinoCruzado).guiaOficial!!.id)
        // Dos dagas en su fase del medio y en la del final, una en cada mano ([DosArmasV385Test]).
        val t = dagas.paraClase(asesinoCruzado)
        assertEquals(listOf(1 to 0, 1 to 1, 1 to 1), t.equipoCompleto.map { f -> f.piezas.count { it.ranura == RanuraDeBuild.ARMA } to f.piezas.count { it.ranura == RanuraDeBuild.SEGUNDA_ARMA } })
        assertNull(t.trascendida)
    }

    @Test fun `las demas valen tambien al renacer, como dice la wiki`() {
        // «Paladín usa las builds de Cruzado: el mismo árbol de habilidades y las mismas armas, con más puntos» (la página de la clase en la wiki del juego).
        val paladin = 4015; val lord = 4008
        for (id in listOf("Crusader/fe", "Crusader/crux-magnum")) assertSame(oficial(id), oficial(id).paraClase(paladin))
        for (id in listOf("Knight/lanca", "Knight/duas-maos")) assertSame(oficial(id), oficial(id).paraClase(lord))
        // Los 52 puntos de atributo de más van a lo que pide la última fase.
        val b = oficial("Crusader/fe"); val final = b.fase(99)!!.objetivo
        val i = SeguirBuild.siguienteAtributo(b, 99, final, 52)
        assertTrue(i != null && final.lista()[i] > 1, "$i de $final")
        assertEquals(listOf("Novice", "Swordman", "Crusader", "Novice_High", "Swordman_High", "Paladin"), Trascendidas.camino(b))
        // Los pasos que quedan para el final, por si sobran puntos: ninguno en las de la app ni en las de una sola clase.
        assertEquals(listOf("Aguante", "Impacto Explosivo"), SeguirBuild.ordenDeAprendizaje(b).takeLast(BuildsOficiales.siSobran(b)).map { it.first.nombre })
        assertTrue(d.builds.all { BuildsOficiales.siSobran(it) == 0 } && BuildsOficiales.siSobran(oficial("Gunslinger/revolver")) == 0)
    }

    @Test fun `el arma que fija cada una es la de su equipo`() {
        for (b in d.oficiales) {
            val fijas = LecturaCombate.armasPreferidas(b, false)
            if (fijas.isEmpty()) continue
            // Las de sus fases desde que tiene su clase (el Bardo y la Bailarina empiezan con el arco del Arquero).
            val suyas = b.equipoCompleto.filter { f -> f.desde > 45 || b.camino.size == 2 }.flatMap { f -> f.piezas.filter { it.ranura == RanuraDeBuild.ARMA } }
            assertEquals(fijas, suyas.mapNotNull { d.objeto(it.item)?.equipo?.armaTipo }.toSet(), b.id)
        }
        assertEquals(setOf("Gunslinger/revolver", "Gunslinger/espingarda", "Gunslinger/granadeiro", "Bard/instrumento", "Dancer/chicote"),
            d.oficiales.filter { LecturaCombate.armasPreferidas(it, false).isNotEmpty() }.map { it.id }.toSet())
        // Sus puntos sobrantes tampoco van a habilidades de otra arma.
        assertFalse(LecturaCombate.sirveDeRelleno(oficial("Gunslinger/espingarda"), 516)); assertTrue(LecturaCombate.sirveDeRelleno(oficial("Gunslinger/revolver"), 516))
    }

    @Test fun `el equipo de cada una es de su clase, y la app sabe revisarlo a cualquier nivel`() {
        for (b in d.oficiales) for ((x, clase) in listOfNotNull(b to b.camino.last(), b.trascendida?.let { it to Trascendidas.camino(it).last() })) {
            // Nada que nadie de su camino se pueda poner.
            assertEquals(x.equipoCompleto, DirectorDeEquipo.sinLoAjeno(x, d::objeto).equipoCompleto, x.nombre)
            assertTrue(x.equipoCompleto.flatMap { it.piezas }.flatMap { p -> p.todas.map { p.ranura to it } }
                .all { (r, id) -> d.objeto(id)?.let { r == RanuraDeBuild.MUNICION || it.equipo != null } == true }, x.nombre)
            for (n in listOf(50, 72, 99)) {
                val r = assertNotNull(EquipoDeBuild.revisar(x, n, clase, emptyList(), d, 1_000_000, 250_000), "${x.nombre} $n")
                assertTrue(r.lineas.isNotEmpty(), "${x.nombre} $n")
            }
        }
    }

    @Test fun `sus textos van en espanol y con los nombres del juego`() {
        val oficial = crudo.getJSONObject("nombresHabilidades").let { m -> m.keys().asSequence().associate { it.toInt() to m.getString(it) } }
        val nombres = NombresDelJuego(oficial, d.clases.values.associate { it.job to it.nombreEs }) { d.monstruos[it]?.nombre }
        val portugues = Regex("(?U)\\b(você|não|até|dano|também|então|com|uma|pela|pelo|são|Início|Médio|nível|classe|arma de fogo|golpes seguidos de)\\b", RegexOption.IGNORE_CASE)
        val malos = ArrayList<String>()
        for (b in todas) {
            val g = b.guiaOficial!!
            val ids = b.habilidades.map { it.id }.toSet()
            val textos = listOf(b.nombre, b.resumen, g.nombre, g.atributos) + g.papel + g.aFavor + g.enContra +
                g.fases.flatMap { f -> listOf(f.nombre, f.objetivo) + f.habilidades.map { it.porque } } +
                b.equipoCompleto.flatMap { f -> listOf(f.nombre) + f.piezas.map { it.porque } + f.cartas.map { it.porque } }
            for (t in textos) {
                if (nombres.corregir(t, ids) != t) malos += "${b.id}: «$t» → «${nombres.corregir(t, ids)}»"
                portugues.find(t)?.let { malos += "${b.id}: «${it.value}» en «$t»" }
            }
        }
        assertEquals(emptyList(), malos.distinct().take(15), "${malos.size}")
    }

    @Test fun `la app no elige sola una oficial`() {
        // Las que elige sola son las de la app, que están medidas ([Preferencias.resolverBuild] pasa solo esas).
        for (b in d.oficiales) {
            val suya = SeguirBuild.mejorPara(d.builds, b.camino.last(), 90, b.fase(90)!!.objetivo)
            assertTrue(suya == null && b.camino[1] == "Taekwon" || suya!!.id in d.builds.map { it.id }, b.id)
        }
        assertTrue(d.oficiales.none { TiersDeBuilds.tabla?.get(it.id) != null })
    }
}
