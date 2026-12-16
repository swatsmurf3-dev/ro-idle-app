package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * v1.262: la pareja de daño (bardo-tambor y odalisca-tambor, con su Ministril y su Gitana), aparte de la de EXP (Percepción Mental, v1.254).
 * El dúo es Tambor Ensordecedor: ATQ de arma +150 y DEF +12 a los del grupo en su área, menos a quien lo empieza. Lo toca el Bardo con su
 * nivel (el 5, en el nivel de clase 24) y a la Bailarina le basta el 1 (en el 20), después de Servicio para Ti 10, que lo pide.
 */
class TamborEnsordecedorV262Test {
    private val datos = DatosDelJuego.delRecurso()
    private val bardo = datos.builds.first { it.id == "bardo-tambor" }
    private val bailarina = datos.builds.first { it.id == "odalisca-tambor" }
    private fun nivel(b: Build, id: Int) = b.habilidades.firstOrNull { it.id == id }?.nivel ?: 0
    private fun niveles(b: Build) = b.habilidades.filter { it.nivel > 0 }.associate { it.id to it.nivel }
    private fun diferencias(antes: Build, ahora: Build): Map<Int, Pair<Int, Int>> {
        val a = niveles(antes)
        return (a.keys + niveles(ahora).keys).associateWith { (a[it] ?: 0) to nivel(ahora, it) }.filterValues { (x, y) -> x != y }
    }

    private fun duoComoAtaque(id: Int, nv: Int) = SkillDelBot(id, "BD_DRUMBATTLEFIELD", "Tambor Ensordecedor", nv, true, cancion = true)
    private val ataqueMusical = SkillDelBot(316, "BA_MUSICALSTRIKE", "Ataque Musical", 1, true)

    private fun perfilBardo(nombre: String = "Bardo", clase: Int = 19, duos: Map<Int, Int> = mapOf(Actuaciones.TAMBORES to 5),
                            buildId: String? = "bardo-tambor") =
        PerfilDeCombate(nombre, clase, 85, Atributos(1, 40, 30, 50, 93, 1), 5000, "Musical", mapOf(316 to 1) + duos, buildId = buildId,
            delJuego = (duos.map { (id, nv) -> duoComoAtaque(id, nv) } + ataqueMusical).associateBy { it.id })

    private fun perfilBailarina(nombre: String = "Bailarina", clase: Int = 20, duos: Map<Int, Int> = mapOf(Actuaciones.TAMBORES to 1),
                                buildId: String? = "odalisca-tambor") =
        PerfilDeCombate(nombre, clase, 85, Atributos(1, 52, 30, 50, 86, 1), 5000, "Whip", mapOf(324 to 1) + duos, buildId = buildId,
            delJuego = duos.mapValues { (id, nv) -> SkillDelBot(id, "BD_DRUMBATTLEFIELD", "Tambor Ensordecedor", nv, false) })

    private val cazador = PerfilDeCombate("Cazador", 11, 85, Atributos(1, 72, 25, 14, 77, 36), 6000, "Bow", mapOf(46 to 10, 45 to 10))

    @Test fun `la pareja de dano, el duo a 5 en el Bardo y a 1 en la Bailarina`() {
        assertTrue(bardo.calculada && bailarina.calculada)
        assertEquals(listOf("Novice", "Archer", "Bard"), bardo.camino)
        assertEquals(listOf("Novice", "Archer", "Dancer"), bailarina.camino)
        assertEquals("Bardo — Tambor Ensordecedor (Poema de Bragi 10 y Ataque Musical 1)", bardo.nombre)
        assertEquals("Bailarina — Tambor Ensordecedor (Servicio para Ti 10 y Beso de Diosa 10)", bailarina.nombre)
        assertEquals("Tambor Ensordecedor", bardo.habilidades.first { it.id == Actuaciones.TAMBORES }.nombre)
        // El Bardo: Full Bragi con el dúo a 5 y Una más 1, con Asesino del Desierto 8 y sin Tablatura Perfecta. Manzanas de Idun 10 (lo pide)
        // y Poema de Bragi 10 quedan.
        assertEquals(mapOf(Actuaciones.TAMBORES to (0 to 5), 305 to (0 to 1), 320 to (10 to 8), 319 to (4 to 0)),
            diferencias(datos.builds.first { it.id == "bardo-bragi" }, bardo))
        assertEquals(10, nivel(bardo, 322)); assertEquals(10, nivel(bardo, 321)); assertEquals(10, nivel(bardo, 315))
        // La Bailarina: Full SP con el dúo a 1 (sale con el nivel del Bardo) y Nomeolvides 2 en vez de 3. Servicio para Ti 10 (lo pide), Beso
        // de Diosa 10 y Ballet en Foco 10 quedan.
        assertEquals(mapOf(Actuaciones.TAMBORES to (0 to 1), 328 to (3 to 2)), diferencias(datos.builds.first { it.id == "odalisca-sp" }, bailarina))
        assertEquals(10, nivel(bailarina, 330)); assertEquals(10, nivel(bailarina, 329)); assertEquals(10, nivel(bailarina, 327))
        // Ninguna de las dos sabe Percepción Mental: la pareja de EXP es otra.
        assertEquals(0, nivel(bardo, Actuaciones.NJORD)); assertEquals(0, nivel(bailarina, Actuaciones.NJORD))
        for (b in listOf(bardo, bailarina)) assertEquals(107, b.habilidades.sumOf { it.nivel }, b.id)
    }

    @Test fun `el duo llega en el nivel de clase 20 y a 5 en el 24`() {
        /** Los puntos de la 2ª clase que gasta la app (en el orden de la build) hasta tener [id] a [meta]; en el nivel de clase J hay J − 1. */
        fun puntosHasta(b: Build, id: Int, meta: Int): Int {
            val n = b.habilidades.associate { h -> h.id to (if (h.id == 1 || h.id in 43..47) h.nivel else 0) }.toMutableMap()
            var puntos = 0
            while ((n[id] ?: 0) < meta) {
                val h = assertNotNull(SeguirBuild.siguienteHabilidad(b, n), b.id)
                n[h.id] = n.getValue(h.id) + 1
                puntos++
            }
            return puntos
        }
        assertEquals(19, puntosHasta(bardo, Actuaciones.TAMBORES, 1))
        assertEquals(23, puntosHasta(bardo, Actuaciones.TAMBORES, 5))
        assertEquals(19, puntosHasta(bailarina, Actuaciones.TAMBORES, 1))
        // Antes, lo que piden: Manzanas de Idun 10 al Bardo y Servicio para Ti 10 a la Bailarina; con el Ataque Musical y la Flecha Honda 1.
        assertEquals(18, puntosHasta(bardo, 322, 10)); assertEquals(18, puntosHasta(bailarina, 330, 10))
        assertTrue(puntosHasta(bardo, 316, 1) < puntosHasta(bardo, 322, 1) && puntosHasta(bailarina, 324, 1) < puntosHasta(bailarina, 330, 1))
        // Después, Poema de Bragi 10 (nivel de clase 34) y, en la Bailarina, Lecciones de Baile 10 (27) antes que Beso de Diosa 10 (37).
        assertEquals(33, puntosHasta(bardo, 321, 10))
        assertEquals(26, puntosHasta(bailarina, 323, 10)); assertEquals(36, puntosHasta(bailarina, 329, 10))
    }

    @Test fun `su parte trascendida, el Ministril y la Gitana`() {
        val ministril = assertNotNull(bardo.trascendida)
        val gitana = assertNotNull(bailarina.trascendida)
        assertEquals("Ministril — Tambor Ensordecedor (Poema de Bragi 10 y Ataque Musical 1)", ministril.nombre)
        assertEquals("Gitana — Tambor Ensordecedor (Servicio para Ti 10 y Beso de Diosa 10)", gitana.nombre)
        assertEquals(listOf("Novice", "Archer", "Bard", "Novice_High", "Archer_High", "Clown"), Trascendidas.camino(ministril))
        assertEquals(listOf("Novice", "Archer", "Dancer", "Novice_High", "Archer_High", "Gypsy"), Trascendidas.camino(gitana))
        assertSame(bardo, bardo.paraClase(19)); assertSame(ministril, bardo.paraClase(4020))
        assertSame(bailarina, bailarina.paraClase(20)); assertSame(gitana, bailarina.paraClase(4021))
        // El Ministril sube Asesino del Desierto a 10 y aprende Tablatura Perfecta 10; el dúo sigue a 5. La Gitana deja las danzas igual.
        assertEquals(10, nivel(ministril, 320)); assertEquals(10, nivel(ministril, 319)); assertEquals(5, nivel(ministril, Actuaciones.TAMBORES))
        for (id in listOf(330, 329, 327)) assertEquals(10, nivel(gitana, id))
        assertTrue(nivel(gitana, Actuaciones.TAMBORES) >= 1)
        for (t in listOf(ministril, gitana)) {
            assertEquals(117, t.habilidades.sumOf { it.nivel }, t.nombre)
            assertEquals(0, nivel(t, Actuaciones.NJORD), t.nombre)
            assertTrue(t.calculada && t.calculos.size >= 4 && t.cuidados.isNotEmpty(), t.nombre)
        }
    }

    @Test fun `en grupo los dos apoyan y atacan`() {
        assertEquals(Rol.APOYO_ATAQUE, DecisorDeRoles.rolNatural(perfilBardo()).first)
        assertEquals(Rol.APOYO_ATAQUE, DecisorDeRoles.rolNatural(perfilBailarina()).first)
    }

    @Test fun `el Tambor sale con el nivel del Bardo y le llega a todos menos a el`() {
        val d = DatosDelJuego.delRecurso()
        fun luchador(clase: String, arma: String) = Luchador.armar(80, Atributos(50, 50, 30, 10, 40, 10), 5000, emptyMap(),
            listOf(EnMochila(1, d.objetos.first { it.equipo?.armaTipo == arma }.id, 5, 1, 0x02, 0)), d, clase, sumarEquipo = true)
        fun persona(nombre: String, yo: Luchador, niveles: Map<Int, Int> = emptyMap()) = Buffs.Persona(nombre, yo, emptyMap(), emptyMap(), false, 300, niveles)
        val arquero = persona("Cazador", luchador("Hunter", "Bow"))
        val b5 = persona("Bardo", luchador("Bard", "Musical"), mapOf(Actuaciones.TAMBORES to 5))
        val o1 = persona("Bailarina", luchador("Dancer", "Whip"), mapOf(Actuaciones.TAMBORES to 1))
        assertEquals(Triple(Actuaciones.TAMBORES, 5, "Bardo"), Actuaciones.duoDelGrupo(listOf(b5, o1, arquero)))
        val g = Buffs.deGrupo(listOf(b5, o1, arquero))
        // ATQ de arma +150 y DEF +12 al Cazador y a la Bailarina; al Bardo, que lo empieza, no.
        assertEquals(arquero.yo.atkArma + 150, g.getValue("Cazador").atkArma)
        assertEquals(arquero.yo.defEquipo + 12, g.getValue("Cazador").defEquipo)
        assertEquals(o1.yo.atkArma + 150, g.getValue("Bailarina").atkArma)
        assertEquals(b5.yo.atkArma, g.getValue("Bardo").atkArma)
        // Con la pareja de EXP cruzada (Bardo de Percepción Mental y Bailarina de Tambor) no hay dúo: cada pareja va con la suya.
        assertNull(Actuaciones.duoDelGrupo(listOf(persona("Bardo", b5.yo, mapOf(Actuaciones.NJORD to 5)), o1, arquero)))
    }

    @Test fun `el duo del bot es Tambor Ensordecedor y lo toca el Bardo`() {
        assertEquals(Actuaciones.DuoDelBot(Actuaciones.TAMBORES, 5, "Bardo", "Bailarina", true),
            Actuaciones.duoDelBot(listOf(perfilBardo(), perfilBailarina(), cazador)))
        // También el Ministril con la Gitana, y el Bardo de daño con una Bailarina que sepa Tambor Ensordecedor 5 y Fraseo Armónico
        // (lo que sabía la del Ensemble, que se quitó en la v1.263).
        assertEquals(Actuaciones.DuoDelBot(Actuaciones.TAMBORES, 5, "Mini", "Gita", true),
            Actuaciones.duoDelBot(listOf(perfilBardo("Mini", 4020), perfilBailarina("Gita", 4021), cazador)))
        val ensemble = mapOf(Actuaciones.TAMBORES to 5, Actuaciones.NIBELUNGOS to 5)
        assertEquals(Actuaciones.TAMBORES, Actuaciones.duoDelBot(listOf(perfilBardo(), perfilBailarina(duos = ensemble, buildId = null)))?.id)
        // Las parejas cruzadas (de daño con la de EXP) no tienen dúo en común.
        val pm = mapOf(Actuaciones.NJORD to 5)
        assertNull(Actuaciones.duoDelBot(listOf(perfilBardo(duos = pm, buildId = "bardo-njord"), perfilBailarina(), cazador)))
        assertNull(Actuaciones.duoDelBot(listOf(perfilBardo(), perfilBailarina(duos = mapOf(Actuaciones.NJORD to 1), buildId = "odalisca-njord"), cazador)))
    }

    @Test fun `el reparto de papeles le da el Tambor al Bardo y va primero en su rotacion`() {
        val r = DecisorDeRoles.asignar(listOf(perfilBardo(), perfilBailarina(), cazador))
        val b = r.getValue("Bardo")
        assertEquals(Rol.APOYO_ATAQUE, b.rol)
        assertEquals(Actuaciones.TAMBORES, b.duo)
        assertTrue(b.razon.endsWith("; toca Tambor Ensordecedor 5 con Bailarina"), b.razon)
        assertEquals(Rol.APOYO_ATAQUE, r.getValue("Bailarina").rol)
        assertNull(r.getValue("Bailarina").duo)
        assertEquals(Rol.DISTANCIA, r.getValue("Cazador").rol)
        val base = JSONObject().put("modoDeAtaque", "skills-e-basico").put("preferirMaisDano", true)
            .put("skills", JSONObject().put("geral", JSONArray().put(JSONObject().put("skillId", 316).put("nivel", "aprendido"))))
        val c = ConfigDeRol.aplicar(base, perfilBardo(), Rol.APOYO_ATAQUE, true, false, null, false, duo = Actuaciones.TAMBORES)
        val geral = c.getJSONObject("skills").getJSONArray("geral")
        assertEquals(listOf(Actuaciones.TAMBORES, 316), (0 until geral.length()).map { geral.getJSONObject(it).getInt("skillId") })
    }
}
