package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * v1.239: la parte trascendida de las builds (juego.json › buildsTrascendidas): lo que sigue después del renacimiento, con los 52
 * puntos de atributo de más y las habilidades del Aprendiz T (9), la 1ª clase T hasta el job 40 (39) y la 2ª trascendida (69).
 * Hoy las de KnightSkuner, Redingo y SarenixX y una de arquero.
 */
class BuildsTrascendidasV239Test {
    private val datos = DatosDelJuego.delRecurso()
    private fun build(id: String) = datos.builds.first { it.id == id }
    private val conTrans = datos.builds.filter { it.trascendida != null }
    /** Puntos de atributo al nivel [n] (la tabla trae los de cada nivel; el 1 son los iniciales). */
    private fun puntos(n: Int) = datos.puntosPorNivel.take(n + 1).sum()
    private fun gastado(a: Atributos) = a.lista().sumOf { v -> (1 until v).sumOf { SeguirBuild.costo(it) } }
    /** Las habilidades de la 1ª clase de cada camino (Espadachín, Arquero, Acólito): las que el servidor lista en la 1ª clase T. */
    private val PRIMERA = mapOf("Swordman" to 2..8, "Archer" to 43..47, "Acolyte" to 22..35, "Mage" to 9..21)

    @Test fun `las cuatro builds de hoy traen su parte trascendida, con el camino y el equipo de la base`() {
        // Desde la v1.241 también el Bardo de grupo (BuildsTrascendidasV241Test), desde la v1.245 la Bailarina (BuildsTrascendidasV245Test) y
        // desde la v1.254 la pareja de Percepción Mental (PercepcionMentalV254Test) y desde la v1.262 la de Tambor Ensordecedor
        // (TamborEnsordecedorV262Test). Desde la v1.374, las dos de Hechicero (GranHechiceroV374Test).
        assertTrue(conTrans.map { it.id }.containsAll(setOf("cavaleiro-lanca", "templario-crux", "sacerdote-suporte", "cacador-dex")))
        val nombres = mapOf("cavaleiro-lanca" to "Lord Caballero", "templario-crux" to "Paladín", "sacerdote-suporte" to "Sumo Sacerdote", "cacador-dex" to "Francotirador",
            "bardo-suporte" to "Ministril", "odalisca-suporte" to "Gitana", "bardo-njord" to "Ministril", "odalisca-njord" to "Gitana",
            "bardo-tambor" to "Ministril", "odalisca-tambor" to "Gitana",
            "bruxo-aoe" to "Gran Hechicero", "bruxo-jupitel" to "Gran Hechicero")
        for (b in conTrans) {
            val t = b.trascendida!!
            assertTrue(t.nombre.startsWith(nombres.getValue(b.id)), t.nombre)
            assertEquals(b.camino, t.camino, b.id)
            assertEquals(b.equipoCompleto, t.equipoCompleto, b.id); assertEquals(b.cartas, t.cartas, b.id)
            assertTrue(t.calculada && t.calculos.size >= 4 && t.porque.isNotEmpty() && t.cuidados.isNotEmpty(), b.id)
            assertNull(t.trascendida, b.id)
        }
        assertEquals(listOf("Novice", "Swordman", "Knight", "Novice_High", "Swordman_High", "Lord_Knight"), Trascendidas.camino(build("cavaleiro-lanca").trascendida!!))
    }

    @Test fun `la build que vale segun la clase del personaje`() {
        val b = build("cavaleiro-lanca")
        assertSame(b, b.paraClase(7)); assertSame(b, b.paraClase(null)); assertSame(b, b.paraClase(-1))
        for (job in listOf(4001, 4002, 4008)) assertSame(b.trascendida, b.paraClase(job), "job $job")
        // Sin parte trascendida, un trascendido sigue la de su clase base, como antes.
        val sin = datos.builds.first { it.trascendida == null && it.camino.lastOrNull() == "Knight" }
        assertSame(sin, sin.paraClase(4008))
    }

    @Test fun `las fases caben con los 52 puntos de mas, sin huecos y sin bajar nada`() {
        for (b in conTrans) {
            var hasta = 0
            var antes: Atributos? = null
            for (f in b.trascendida!!.fases) {
                assertEquals(hasta + 1, f.desde, "${b.id}: fase ${f.desde}")
                assertTrue(gastado(f.objetivo) <= puntos(f.hasta) + 52, "${b.id}: la fase ${f.desde}–${f.hasta} cuesta ${gastado(f.objetivo)} y hay ${puntos(f.hasta) + 52}")
                antes?.let { a -> a.lista().zip(f.objetivo.lista()).forEach { (x, y) -> assertTrue(y >= x, "${b.id}: un atributo baja en ${f.desde}–${f.hasta}") } }
                antes = f.objetivo; hasta = f.hasta
            }
            assertEquals(99, hasta, b.id)
        }
    }

    @Test fun `la app aprende 9, 39 y 69 puntos en cada clase del camino trascendido y llega a todas`() {
        for (b in conTrans) {
            val t = b.trascendida!!
            val primera = PRIMERA.getValue(b.camino[1])
            val niveles = HashMap<Int, Int>()
            /** Sube [puntos] con lo que el servidor lista en esa clase ([lista]), como la sesión: uno por vez, en el orden de la build. */
            fun subir(puntos: Int, lista: Set<Int>) {
                lista.forEach { niveles.putIfAbsent(it, 0) }
                repeat(puntos) {
                    val h = SeguirBuild.siguienteHabilidad(t, niveles.filterKeys { it in lista })
                    assertTrue(h != null, "${b.id}: le sobran puntos en ${lista.size} habilidades")
                    niveles[h!!.id] = niveles.getValue(h.id) + 1
                }
            }
            subir(9, setOf(1))
            assertEquals(9, niveles[1], b.id)
            subir(39, t.habilidades.map { it.id }.filter { it == 1 || it in primera }.toSet())
            // Los 39 de la 1ª clase T van a la 1ª clase y ninguno pasa de lo que pide la build.
            assertEquals(39, niveles.filterKeys { it in primera }.values.sum(), b.id)
            subir(69, t.habilidades.map { it.id }.toSet())
            assertTrue(t.habilidades.all { niveles[it.id] == it.nivel }, "${b.id}: no llega a todas sus habilidades: $niveles")
            assertEquals(117, t.habilidades.sumOf { it.nivel }, b.id)
            assertNull(SeguirBuild.siguienteHabilidad(t, niveles), b.id)
        }
        // El Lord Caballero empieza la 2ª trascendida con Pericia con Lanza 1 y Perforar: su ataque, antes que lo demás.
        val lk = build("cavaleiro-lanca").trascendida!!
        val antes = lk.habilidades.associate { it.id to (if (it.id in 1..8) it.nivel else 0) }.toMutableMap()
        antes[2] = 10; antes[5] = 10; antes[4] = 10; antes[7] = 5; antes[3] = 4
        assertEquals(55, SeguirBuild.siguienteHabilidad(lk, antes)?.id)
        antes[55] = 1
        assertEquals(56, SeguirBuild.siguienteHabilidad(lk, antes)?.id)
    }

    /** Una sesión que entró al mapa con un personaje de la clase [clase] (la ficha de la lista de personajes). */
    private fun sesionDe(clase: Int, ev: MutableList<Evento>): Sesion {
        val red = RedFalsa()
        val s = Sesion(red, TablaDeTamanos.delRecurso()) { ev += it }
        fun llega(vararg b: ByteArray) = s.alRecibir(red.ultima, b.fold(ByteArray(0)) { a, x -> a + x })
        s.iniciar(Cuenta("a", "b", ""), ConfigServidor(), 1_000_000); s.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(2000001, 99, 1, "127.0.0.1", 6121)); s.alAbrir(red.ultima)
        llega(Escritor(4).u32(2000001).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001, 0, "Redingo", 99, clase, "prontera")), ServidorFalso.estadoDelPin(0, 2000001))
        llega(ServidorFalso.mapaAsignado(150001, "prontera.gat", "127.0.0.1", 5121)); s.alAbrir(red.ultima)
        assertEquals(clase, s.claseActual)
        return s
    }

    @Test fun `la sesion sigue la parte trascendida si el personaje ya renacio`() {
        val b = build("templario-crux")
        val cruzado = sesionDe(14, ArrayList())
        cruzado.seguirBuild(b)
        assertSame(b, cruzado.buildQueSigue)
        val ev = ArrayList<Evento>()
        val paladin = sesionDe(4015, ev)
        paladin.seguirBuild(b)
        assertSame(b.trascendida, paladin.buildQueSigue)
        assertTrue(ev.filterIsInstance<Evento.Linea>().any { "Paladín" in it.texto && "renacimiento" in it.texto }, ev.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto })
        // Ya resuelta (la app se la pasa así a veces), la sigue igual; y el Espadachín T también la sigue.
        paladin.seguirBuild(b.trascendida); assertSame(b.trascendida, paladin.buildQueSigue)
        paladin.seguirBuild(null); assertNull(paladin.buildQueSigue)
        val espadachinT = sesionDe(4002, ArrayList())
        espadachinT.seguirBuild(b); assertSame(b.trascendida, espadachinT.buildQueSigue)
    }

    @Test fun `el asesor compara a un renacido con la parte trascendida`() {
        val t = build("cavaleiro-lanca").trascendida!!
        val atr = t.fase(70)!!.objetivo
        val r = AsesorDeBuild.ordenar(datos.builds, 4008, 70, atr, t.habilidades.associate { it.id to it.nivel })
        assertEquals("cavaleiro-lanca", r.first().build.id)
        assertSame(t, r.first().build)
    }

    @Test fun `Assumptio deja fuera a Kyrie, y Berserk y el Sacrificio nunca van al bot`() {
        val sumo = PerfilDeCombate("Sumo", 4009, 80, Atributos(1, 1, 60, 99, 30, 1), 5000, "Mace", mapOf(28 to 10, 34 to 10, 73 to 4, 361 to 5, 74 to 5))
        val ids = ConfigDeRol.apoyos(sumo, Rol.APOYO_ATAQUE, false, false).map { it.getInt("skillId") }
        assertTrue(361 in ids && 73 !in ids, ids.toString())
        // Kyrie que quedó en la config de antes también sale.
        val base = JSONObject("""{"postura":{"tipo":"ranged-buff"},"modoDeAtaque":"apenas-basico","skills":{"geral":[],"porMonstro":{}},"suporte":{"lista":[{"skillId":73,"nivel":"aprendido","destino":"eu","gatilho":"manter","limiar":0}]}}""")
        val c = ConfigDeRol.aplicar(base, sumo, Rol.APOYO_ATAQUE, false, false, null, false)
        val lista = c.getJSONObject("suporte").getJSONArray("lista")
        assertTrue((0 until lista.length()).none { lista.getJSONObject(it).getInt("skillId") == 73 }, lista.toString())
        // Sin Assumptio, Kyrie va como siempre.
        val sacerdote = sumo.copy(claseId = 8, habilidades = sumo.habilidades - 361)
        assertTrue(73 in ConfigDeRol.apoyos(sacerdote, Rol.APOYO_ATAQUE, false, false).map { it.getInt("skillId") })
        // Aunque el juego las anuncie como apoyo: Berserk y el Sacrificio del Mártir no; Aura de Espada sí.
        val lorde = PerfilDeCombate("Lorde", 4008, 80, Atributos(70, 20, 30, 80, 35, 1), 9000, "2hSpear", mapOf(359 to 1, 355 to 5),
            apoyosDelJuego = mapOf(359 to ("buff" to false), 355 to ("buff" to false)))
        val l = ConfigDeRol.apoyos(lorde, Rol.CUERPO, false, false).map { it.getInt("skillId") }
        assertTrue(355 in l && 359 !in l, l.toString())
        val paladin = PerfilDeCombate("Pala", 4015, 80, Atributos(86, 1, 40, 55, 47, 1), 11000, "1hSword", mapOf(252 to 10, 368 to 5),
            apoyosDelJuego = mapOf(368 to ("buff" to false)))
        val p = ConfigDeRol.apoyos(paladin, Rol.CUERPO, false, false).map { it.getInt("skillId") }
        assertTrue(252 in p && 368 !in p, p.toString())
        // Visión Total (sin que el juego la anuncie): la tabla propia la mantiene.
        val franco = PerfilDeCombate("Franco", 4012, 80, Atributos(1, 72, 25, 14, 78, 45), 6000, "Bow", mapOf(380 to 10, 45 to 10))
        assertTrue(380 in ConfigDeRol.apoyos(franco, Rol.DISTANCIA, false, false).map { it.getInt("skillId") })
        assertTrue(Sesion.NUNCA_DE_RELLENO.containsAll(setOf(359, 368)))
        assertTrue(CatalogoDeApoyo.porQueNoVa(359) != null && CatalogoDeApoyo.porQueNoVa(368) != null)
    }
}
