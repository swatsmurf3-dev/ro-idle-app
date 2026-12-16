package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * v1.254: la pareja de Percepción Mental (bardo-njord y odalisca-njord, con su Ministril y su Gitana) y el dúo en el bot. Con la pareja en
 * el grupo, la app pone el dúo en la rotación del bot del Bardo (o del Ministril), como el perfil «Percepción Mental» del bot del juego: la
 * Bailarina solo le sirve de pareja. En el motor del juego el dúo sale con el nivel de quien lo empieza y a la pareja le basta saberlo.
 */
class PercepcionMentalV254Test {
    private val datos = DatosDelJuego.delRecurso()
    private val bardo = datos.builds.first { it.id == "bardo-njord" }
    private val bailarina = datos.builds.first { it.id == "odalisca-njord" }
    private fun nivel(b: Build, id: Int) = b.habilidades.firstOrNull { it.id == id }?.nivel ?: 0
    private fun niveles(b: Build) = b.habilidades.filter { it.nivel > 0 }.associate { it.id to it.nivel }

    // Lo que dice el servidor del dúo: como ataque (lo usa en la rotación), como apoyo o nada.
    private fun duoComoAtaque(id: Int = Actuaciones.NJORD, nv: Int = 5) = SkillDelBot(id, "BD_RICHMANKIM", "Percepción Mental", nv, true, cancion = true)
    private val ataqueMusical = SkillDelBot(316, "BA_MUSICALSTRIKE", "Ataque Musical", 1, true)

    private fun perfilBardo(nombre: String = "Bardo", clase: Int = 19, duos: Map<Int, Int> = mapOf(Actuaciones.NJORD to 5),
                            delDuo: List<SkillDelBot> = duos.map { (id, nv) -> duoComoAtaque(id, nv) }, buildId: String? = "bardo-njord",
                            soloApoyo: Boolean = false, arma: String = "Musical") =
        PerfilDeCombate(nombre, clase, 85, Atributos(1, 40, 30, 50, 93, 1), 5000, arma, mapOf(316 to 1) + duos, soloApoyo = soloApoyo, buildId = buildId,
            delJuego = (delDuo + ataqueMusical).associateBy { it.id })

    private fun perfilBailarina(nombre: String = "Bailarina", clase: Int = 20, duos: Map<Int, Int> = mapOf(Actuaciones.NJORD to 1),
                                buildId: String? = "odalisca-njord", arma: String = "Whip") =
        PerfilDeCombate(nombre, clase, 85, Atributos(1, 52, 30, 50, 86, 1), 5000, arma, mapOf(324 to 1) + duos, buildId = buildId,
            delJuego = duos.mapValues { (id, nv) -> SkillDelBot(id, "BD_RICHMANKIM", "Percepción Mental", nv, false) })

    private val caballero = PerfilDeCombate("Caballero", 7, 85, Atributos(80, 40, 40, 1, 40, 1), 9000, "2hSpear", mapOf(57 to 10))

    private fun ataque(id: Int) = JSONObject().put("skillId", id).put("nivel", "aprendido")
    private fun lista(vararg ids: Int) = JSONArray().apply { ids.forEach { put(ataque(it)) } }
    private fun ids(a: JSONArray?) = (0 until (a?.length() ?: 0)).map { a!!.getJSONObject(it).getInt("skillId") }
    /** La config que trae el bot del Bardo: Ataque Musical en la general y contra el Kavach Icarus (lista propia); el Orc Zombie hereda. */
    private fun base(modo: String = "skills-e-basico", general: JSONArray = lista(316)) = JSONObject().put("modoDeAtaque", modo).put("preferirMaisDano", true)
        .put("skills", JSONObject().put("geral", general).put("porMonstro", JSONObject()
            .put("1653", JSONObject().put("herdar", false).put("lista", lista(316)))
            .put("1153", JSONObject().put("herdar", true).put("lista", JSONArray()))))

    @Test fun `la pareja de Percepcion Mental, el duo a 5 en el Bardo y a 1 en la Bailarina`() {
        assertTrue(bardo.calculada && bailarina.calculada)
        assertEquals(listOf("Novice", "Archer", "Bard"), bardo.camino)
        assertEquals(listOf("Novice", "Archer", "Dancer"), bailarina.camino)
        assertEquals("Bardo — Percepción Mental (Poema de Bragi 10 y Ataque Musical 1)", bardo.nombre)
        assertEquals("Bailarina — Percepción Mental (Servicio para Ti 10 y Flecha Honda 1)", bailarina.nombre)
        assertEquals("Percepción Mental", bardo.habilidades.first { it.id == Actuaciones.NJORD }.nombre)
        // El Bardo: Full Bragi con el dúo a 5 y Ritmo Acústico 3 (lo pide), Una más 1, Asesino del Desierto 5 y sin Tablatura Perfecta.
        val bragi = niveles(datos.builds.first { it.id == "bardo-bragi" })
        assertEquals(mapOf(Actuaciones.NJORD to (0 to 5), 313 to (0 to 3), 305 to (0 to 1), 320 to (10 to 5), 319 to (4 to 0)),
            (bragi.keys + niveles(bardo).keys).associateWith { (bragi[it] ?: 0) to nivel(bardo, it) }.filterValues { (a, b) -> a != b })
        // La Bailarina: Full SP con el dúo a 1 (sale con el nivel del Bardo) y Ritmo Acústico 3; sin Nomeolvides y con Ballet en Foco 9.
        val sp = niveles(datos.builds.first { it.id == "odalisca-sp" })
        assertEquals(mapOf(Actuaciones.NJORD to (0 to 1), 313 to (0 to 3), 328 to (3 to 0), 327 to (10 to 9)),
            (sp.keys + niveles(bailarina).keys).associateWith { (sp[it] ?: 0) to nivel(bailarina, it) }.filterValues { (a, b) -> a != b })
        assertEquals(10, nivel(bailarina, 329)); assertEquals(10, nivel(bailarina, 330)); assertEquals(1, nivel(bailarina, 305))
        for (b in listOf(bardo, bailarina)) assertEquals(107, b.habilidades.sumOf { it.nivel }, b.id)
    }

    @Test fun `los dos aprenden el duo en el nivel de clase 23`() {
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
        assertEquals(22, puntosHasta(bardo, Actuaciones.NJORD, 1))
        assertEquals(26, puntosHasta(bardo, Actuaciones.NJORD, 5))
        assertEquals(22, puntosHasta(bailarina, Actuaciones.NJORD, 1))
        // Antes, lo que piden: Poema de Bragi 10 y Beso de Diosa 10 (para Ritmo Acústico) y Ritmo Acústico 3.
        assertEquals(21, puntosHasta(bardo, 313, 3)); assertEquals(21, puntosHasta(bailarina, 313, 3))
        assertTrue(puntosHasta(bardo, 321, 10) < puntosHasta(bardo, 313, 1) && puntosHasta(bailarina, 329, 10) < puntosHasta(bailarina, 313, 1))
    }

    @Test fun `su parte trascendida, el Ministril y la Gitana`() {
        val ministril = assertNotNull(bardo.trascendida)
        val gitana = assertNotNull(bailarina.trascendida)
        assertTrue(ministril.nombre.startsWith("Ministril — Percepción Mental"), ministril.nombre)
        assertTrue(gitana.nombre.startsWith("Gitana — Percepción Mental"), gitana.nombre)
        assertEquals(listOf("Novice", "Archer", "Bard", "Novice_High", "Archer_High", "Clown"), Trascendidas.camino(ministril))
        assertEquals(listOf("Novice", "Archer", "Dancer", "Novice_High", "Archer_High", "Gypsy"), Trascendidas.camino(gitana))
        assertSame(bardo, bardo.paraClase(19)); assertSame(ministril, bardo.paraClase(4020))
        assertSame(bailarina, bailarina.paraClase(20)); assertSame(gitana, bailarina.paraClase(4021))
        // El Ministril sube Asesino del Desierto a 10 y aprende Tablatura Perfecta 10; la Gitana, Ballet en Foco 10 y Nomeolvides de relleno.
        assertEquals(10, nivel(ministril, 320)); assertEquals(10, nivel(ministril, 319)); assertEquals(5, nivel(ministril, Actuaciones.NJORD))
        assertEquals(10, nivel(gitana, 327)); assertEquals(10, nivel(gitana, 328)); assertEquals(1, nivel(gitana, Actuaciones.NJORD))
        for (t in listOf(ministril, gitana)) {
            assertEquals(117, t.habilidades.sumOf { it.nivel }, t.nombre)
            assertTrue(t.calculada && t.calculos.size >= 4 && t.cuidados.isNotEmpty(), t.nombre)
        }
    }

    @Test fun `en grupo los dos apoyan y atacan`() {
        assertEquals(Rol.APOYO_ATAQUE, DecisorDeRoles.rolNatural(perfilBardo()).first)
        assertEquals(Rol.APOYO_ATAQUE, DecisorDeRoles.rolNatural(perfilBailarina()).first)
    }

    @Test fun `el duo sale con el nivel del Bardo, a la Bailarina le basta saberlo`() {
        val d = DatosDelJuego.delRecurso()
        fun luchador(clase: String, arma: String) = Luchador.armar(80, Atributos(50, 50, 30, 10, 40, 10), 5000, emptyMap(),
            listOf(EnMochila(1, d.objetos.first { it.equipo?.armaTipo == arma }.id, 5, 1, 0x02, 0)), d, clase, sumarEquipo = true)
        fun persona(nombre: String, yo: Luchador, niveles: Map<Int, Int> = emptyMap()) = Buffs.Persona(nombre, yo, emptyMap(), emptyMap(), false, 300, niveles)
        val caballero = persona("Caballero", Luchador.armar(80, Atributos(80, 40, 40, 1, 40, 1), 5000, emptyMap(), listOf(EnMochila(1, 1101, 5, 1, 0x02, 0)), d, "Knight", sumarEquipo = true))
        val b5 = persona("Bardo", luchador("Bard", "Musical"), mapOf(Actuaciones.NJORD to 5))
        val o1 = persona("Bailarina", luchador("Dancer", "Whip"), mapOf(Actuaciones.NJORD to 1))
        assertEquals(Triple(Actuaciones.NJORD, 5, "Bardo"), Actuaciones.duoDelGrupo(listOf(b5, o1, caballero)))
        // +50 % de EXP a todos (antes, el menor de los dos: +22 %).
        assertEquals(50, Buffs.deGrupo(listOf(b5, o1, caballero)).getValue("Caballero").expPct)
        // Al revés, el del Bardo: 1 (+22 %).
        val b1 = persona("Bardo", b5.yo, mapOf(Actuaciones.NJORD to 1))
        val o5 = persona("Bailarina", o1.yo, mapOf(Actuaciones.NJORD to 5))
        assertEquals(22, Buffs.deGrupo(listOf(b1, o5, caballero)).getValue("Caballero").expPct)
        // Si ella no lo sabe, no hay dúo.
        assertNull(Actuaciones.duoDelGrupo(listOf(b5, persona("Bailarina", o1.yo), caballero)))
    }

    @Test fun `el duo del bot lo toca el Bardo, con la pareja del grupo y si su servidor dice que lo usa`() {
        val d = assertNotNull(Actuaciones.duoDelBot(listOf(perfilBardo(), perfilBailarina(), caballero)))
        assertEquals(Actuaciones.DuoDelBot(Actuaciones.NJORD, 5, "Bardo", "Bailarina", true), d)
        // También el Ministril con la Gitana.
        assertEquals(Actuaciones.DuoDelBot(Actuaciones.NJORD, 5, "Mini", "Gita", true),
            Actuaciones.duoDelBot(listOf(perfilBardo("Mini", 4020), perfilBailarina("Gita", 4021))))
        // Sin pareja, con la pareja de arco o sin el dúo: nada.
        assertNull(Actuaciones.duoDelBot(listOf(perfilBardo(), caballero)))
        assertNull(Actuaciones.duoDelBot(listOf(perfilBardo(), perfilBailarina(arma = "Bow"))))
        assertNull(Actuaciones.duoDelBot(listOf(perfilBardo(), perfilBailarina(duos = emptyMap()))))
        // Si su bot no lo usa, o lo marcaste «solo apoyo» (el dúo va en el ataque), tampoco.
        assertNull(Actuaciones.duoDelBot(listOf(perfilBardo(delDuo = listOf(SkillDelBot(Actuaciones.NJORD, "BD_RICHMANKIM", "Percepción Mental", 5, false))), perfilBailarina())))
        assertNull(Actuaciones.duoDelBot(listOf(perfilBardo(soloApoyo = true), perfilBailarina())))
        // Si lo anuncia como apoyo, va en su apoyo.
        val comoApoyo = SkillDelBot(Actuaciones.NJORD, "BD_RICHMANKIM", "Percepción Mental", 5, false, suporte = "buff", alGrupo = true)
        assertEquals(false, Actuaciones.duoDelBot(listOf(perfilBardo(delDuo = listOf(comoApoyo)), perfilBailarina()))?.enAtaque)
        // De dos Bardos, el que lo sabe a más nivel.
        val otro = perfilBardo("Otro", duos = mapOf(Actuaciones.NJORD to 3))
        assertEquals("Bardo", Actuaciones.duoDelBot(listOf(otro, perfilBardo(), perfilBailarina()))?.bardo)
        // Con Tambor Ensordecedor y Fraseo Armónico (lo que sabía la pareja del Ensemble, que se quitó en la v1.263): Tambor
        // Ensordecedor; Fraseo Armónico no (solo suma con armas de nivel 4).
        val ensemble = mapOf(Actuaciones.TAMBORES to 5, Actuaciones.NIBELUNGOS to 5)
        assertEquals(Actuaciones.TAMBORES, Actuaciones.duoDelBot(listOf(perfilBardo(duos = ensemble, buildId = null),
            perfilBailarina(duos = ensemble, buildId = null)))?.id)
        val nibelungos = mapOf(Actuaciones.NIBELUNGOS to 5)
        assertNull(Actuaciones.duoDelBot(listOf(perfilBardo(duos = nibelungos), perfilBailarina(duos = nibelungos))))
    }

    @Test fun `el reparto de papeles le da el duo al Bardo`() {
        val r = DecisorDeRoles.asignar(listOf(perfilBardo(), perfilBailarina(), caballero))
        val b = r.getValue("Bardo")
        assertEquals(Rol.APOYO_ATAQUE, b.rol)
        assertEquals(Actuaciones.NJORD, b.duo)
        assertTrue(b.razon.endsWith("; toca Percepción Mental 5 con Bailarina"), b.razon)
        assertNull(r.getValue("Bailarina").duo)
        assertNull(r.getValue("Caballero").duo)
        // Un Bardo de apoyo puro que sabe el dúo (antes, el del Ensemble, que se quitó en la v1.263) también ataca: el dúo va en la
        // rotación y en «solo apoyo» el bot no la usa.
        val ensemble = mapOf(Actuaciones.TAMBORES to 5, Actuaciones.NIBELUNGOS to 5)
        val e = DecisorDeRoles.asignar(listOf(perfilBardo(duos = ensemble, buildId = "bardo-defensivo"), perfilBailarina(duos = ensemble, buildId = "odalisca-control"), caballero))
        assertEquals(DecisorDeRoles.Asignacion(Rol.APOYO_ATAQUE, "toca Tambor Ensordecedor 5 con Bailarina: el dúo nace junto al monstruo, así que también ataca",
            Actuaciones.TAMBORES), e.getValue("Bardo"))
        assertEquals(Rol.APOYO, e.getValue("Bailarina").rol)
        // Marcado «solo apoyo»: sin dúo y sin atacar.
        val s = DecisorDeRoles.asignar(listOf(perfilBardo(soloApoyo = true), perfilBailarina(), caballero)).getValue("Bardo")
        assertEquals(Rol.APOYO, s.rol); assertNull(s.duo)
        // Sin la pareja, nada.
        assertNull(DecisorDeRoles.asignar(listOf(perfilBardo(), caballero)).getValue("Bardo").duo)
    }

    @Test fun `el duo va primero en la rotacion del Bardo y en cada lista propia`() {
        val p = perfilBardo()
        val c = ConfigDeRol.aplicar(base(), p, Rol.APOYO_ATAQUE, true, false, null, false, duo = Actuaciones.NJORD)
        val sk = c.getJSONObject("skills")
        assertEquals(listOf(Actuaciones.NJORD, 316), ids(sk.getJSONArray("geral")))
        assertEquals(listOf(Actuaciones.NJORD, 316), ids(sk.getJSONObject("porMonstro").getJSONObject("1653").getJSONArray("lista")))
        // El que hereda la general, tal cual.
        assertEquals(emptyList(), ids(sk.getJSONObject("porMonstro").getJSONObject("1153").getJSONArray("lista")))
        assertEquals("ranged-buff-ataque", c.getJSONObject("postura").getString("tipo"))
        assertEquals("skills-e-basico", c.getString("modoDeAtaque"))
        // «Preferir la que más daña» apagado: el dúo no hiere y el bot no lo tocaría nunca.
        assertFalse(c.getBoolean("preferirMaisDano"))
        // El bot lo toca: el aviso de lo que no sale no dice nada del dúo.
        val delBot = listOf(duoComoAtaque(), ataqueMusical)
        assertTrue(AvisosDelBot.deLaConfig(c, delBot, "Musical", 2).isEmpty(), AvisosDelBot.deLaConfig(c, delBot, "Musical", 2).toString())
        // Sin dúo, sin grupo, con el dúo apagado en el bot o en «solo apoyo», no está.
        fun conDuo(c: JSONObject) = c.optJSONObject("skills")?.let { s -> Actuaciones.NJORD in ids(s.optJSONArray("geral")) ||
            s.optJSONObject("porMonstro")?.let { pm -> pm.keys().asSequence().any { k -> Actuaciones.NJORD in ids(pm.getJSONObject(k).optJSONArray("lista")) } } == true } == true
        assertFalse(conDuo(ConfigDeRol.aplicar(base(), p, Rol.APOYO_ATAQUE, true, false, null, false)))
        assertFalse(conDuo(ConfigDeRol.aplicar(base(), p, Rol.APOYO_ATAQUE, false, false, null, false, duo = Actuaciones.NJORD)))
        val apagado = base().also { it.getJSONObject("skills").put("porSkill", JSONObject().put("${Actuaciones.NJORD}", JSONObject().put("ativa", false))) }
        assertFalse(conDuo(ConfigDeRol.aplicar(apagado, p, Rol.APOYO_ATAQUE, true, false, null, false, duo = Actuaciones.NJORD)))
        assertFalse(conDuo(ConfigDeRol.aplicar(base(), p, Rol.APOYO, true, false, null, false, duo = Actuaciones.NJORD)))
    }

    @Test fun `con el tope de la lista, en solo golpe basico y con una regla vieja de monstruos`() {
        val p = perfilBardo()
        // Tope 2: el dúo y el primer ataque.
        val c = ConfigDeRol.aplicar(base(general = lista(316, 46)), p, Rol.APOYO_ATAQUE, true, false, null, false, topeGeneral = 2, duo = Actuaciones.NJORD)
        assertEquals(listOf(Actuaciones.NJORD, 316), ids(c.getJSONObject("skills").getJSONArray("geral")))
        // Sin ataques y en «solo golpe básico»: el dúo y el golpe básico.
        val b = ConfigDeRol.aplicar(base("apenas-basico", JSONArray()), p, Rol.APOYO_ATAQUE, true, false, null, false, duo = Actuaciones.NJORD)
        assertEquals(listOf(Actuaciones.NJORD), ids(b.getJSONObject("skills").getJSONArray("geral")))
        assertEquals("skills-e-basico", b.getString("modoDeAtaque"))
        // «Solo contra estos monstruos» del dúo: fuera (lo dejaría sin tocar contra los demás).
        val vieja = base().also { it.getJSONObject("skills").put("porSkill", JSONObject().put("${Actuaciones.NJORD}", JSONObject().put("especies", JSONArray().put(1653)))) }
        val v = ConfigDeRol.aplicar(vieja, p, Rol.APOYO_ATAQUE, true, false, null, false, duo = Actuaciones.NJORD)
        assertTrue(v.getJSONObject("skills").getJSONObject("porSkill").getJSONObject("${Actuaciones.NJORD}").isNull("especies"))
    }

    @Test fun `si su servidor lo anuncia como apoyo, va en el apoyo`() {
        val comoApoyo = SkillDelBot(Actuaciones.NJORD, "BD_RICHMANKIM", "Percepción Mental", 5, false, suporte = "buff", alGrupo = true)
        val p = perfilBardo(delDuo = listOf(comoApoyo))
        val o = ConfigDeRol.apoyos(p, Rol.APOYO_ATAQUE, true, false, duo = Actuaciones.NJORD).single { it.getInt("skillId") == Actuaciones.NJORD }
        assertEquals("manter", o.getString("gatilho")); assertEquals("grupo", o.getString("destino"))
        assertTrue(ConfigDeRol.apoyos(p, Rol.APOYO_ATAQUE, true, false).none { it.getInt("skillId") == Actuaciones.NJORD })
        val c = ConfigDeRol.aplicar(base(), p, Rol.APOYO_ATAQUE, true, false, null, false, duo = Actuaciones.NJORD)
        assertTrue(Actuaciones.NJORD in ids(c.getJSONObject("suporte").getJSONArray("lista")))
        assertFalse(Actuaciones.NJORD in ids(c.getJSONObject("skills").getJSONArray("geral")))
    }

    @Test fun `el diagnostico de las habilidades dice quien pone el duo`() {
        val sk = duoComoAtaque()
        val sin = ReglasHabilidades.diagnostico(listOf(sk), datos, "Musical", JSONObject())
        assertTrue(sin.single().contains("dúo: lo pone la app con la pareja en el grupo (lo empieza el Bardo)"), sin.toString())
        val con = ReglasHabilidades.diagnostico(listOf(sk), datos, "Musical", JSONObject().put("skills", JSONObject().put("geral", lista(Actuaciones.NJORD))))
        assertTrue(con.single().contains("dúo: configurado (lo toca con su pareja del grupo)"), con.toString())
    }
}
