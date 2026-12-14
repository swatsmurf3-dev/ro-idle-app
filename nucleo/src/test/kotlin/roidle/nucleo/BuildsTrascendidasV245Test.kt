package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * v1.245: la parte trascendida de la Bailarina de grupo (odalisca-suporte → Gitana), la artista del grupo cuando el personaje es mujer:
 * las mismas danzas a 10 y la Flecha Honda 1; sin Volcán Flecha (mientras baila, el juego no la deja usar), y Nomeolvides, Lluvia de
 * Flechas y Tarot del Destino de relleno. Las danzas no suben (la Bailarina ya las tiene a 10): gana en lo suyo.
 */
class BuildsTrascendidasV245Test {
    private val datos = DatosDelJuego.delRecurso()
    private val bailarina = datos.builds.first { it.id == "odalisca-suporte" }
    private val gitana = bailarina.trascendida
    private fun nivel(id: Int) = gitana!!.habilidades.firstOrNull { it.id == id }?.nivel ?: 0

    @Test fun `la Bailarina de grupo trae su parte trascendida, la Gitana, con el camino y el equipo de la Bailarina`() {
        val t = assertNotNull(gitana)
        assertEquals("Gitana — Híbrida (látigo, Flecha Honda 1 y danzas)", t.nombre)
        assertEquals(bailarina.camino, t.camino); assertEquals(bailarina.equipoCompleto, t.equipoCompleto); assertEquals(bailarina.cartas, t.cartas)
        assertTrue(t.calculada && t.calculos.size >= 8 && t.porque.isNotEmpty() && t.cuidados.isNotEmpty())
        assertEquals(listOf("Novice", "Archer", "Dancer", "Novice_High", "Archer_High", "Gypsy"), Trascendidas.camino(t))
        // Bailarina (20): la de antes; Aprendiz T, Arquero T y Gitana: la trascendida.
        assertSame(bailarina, bailarina.paraClase(20))
        for (job in listOf(4001, 4004, 4021)) assertSame(t, bailarina.paraClase(job), "job $job")
    }

    @Test fun `las tres danzas a 10, la Flecha Honda en 1 y nada que no salga bailando`() {
        assertEquals(1, nivel(324))
        for (d in listOf(327, 329, 330)) {
            assertEquals(10, nivel(d), "danza $d")
            assertEquals(10, bailarina.habilidades.first { it.id == d }.nivel, "la Bailarina ya la tiene a 10: $d")
        }
        // Volcán Flecha, Anhelo de Libertad, Control de Marionetas, Báculo de Hermode y Dicha Protectora: no.
        for (id in listOf(394, 487, 396, 488, 395)) assertEquals(0, nivel(id), "habilidad $id")
        // El relleno: Nomeolvides (de control), Lluvia de Flechas (solo con arco) y Tarot del Destino; Ojo de Buitre a 10.
        assertEquals(10, nivel(328)); assertEquals(10, nivel(47)); assertEquals(3, nivel(489)); assertEquals(10, nivel(44))
        assertEquals(117, gitana!!.habilidades.sumOf { it.nivel })
        // Con los nombres del juego.
        assertEquals("Servicio para Ti", gitana.habilidades.first { it.id == 330 }.nombre)
        assertEquals("Flecha Honda", gitana.habilidades.first { it.id == 324 }.nombre)
    }

    @Test fun `los puntos de mas van a DEX hasta el 58 y a AGI despues, con LUK para que Beso de Diosa de lo mismo`() {
        val f = gitana!!.fases
        val b = bailarina.fases
        fun en(fs: List<Build.Fase>, n: Int) = fs.first { n in it.desde..it.hasta }.objetivo
        // Al 55 (fase 46–58) más DEX que la Bailarina; al 70 (fase 59–72) la misma DEX y más AGI.
        assertTrue(en(f, 55).dex > en(b, 55).dex && en(f, 55).agi == en(b, 55).agi + 2, "${en(f, 55)} / ${en(b, 55)}")
        assertTrue(en(f, 70).dex == en(b, 70).dex && en(f, 70).agi > en(b, 70).agi, "${en(f, 70)} / ${en(b, 70)}")
        // Al 99: DEX 99, INT 50 y VIT 30 como la Bailarina; LUK 8 o más (con el +2 de su clase, 10: Beso de Diosa +1, como la Bailarina con su +8).
        val a = en(f, 99)
        assertEquals(99, a.dex); assertEquals(50, a.int); assertEquals(30, a.vit)
        assertTrue(a.luk >= 8 && a.agi > en(b, 99).agi, a.toString())
        // Las danzas de la Gitana al 99 con la ficha del motor (DEX 147, INT 55, LUK 13; Lecciones de Baile 10) contra la Bailarina (135, 55, 12).
        val l = Luchador(99, Atributos(1, 76, 30, 50, 99, 11), 7294, 0, 0, 0, "Whip", 1, 0, 0, 100, 100, 1.0, 500, false, "prueba")
        val g = Atributos(1, 100, 32, 55, 147, 13); val bb = Atributos(1, 88, 33, 55, 135, 12)
        assertEquals(Actuaciones.cancion(l, Actuaciones.BEIJO, 10, bb, 10)!!.first.criticoPct, Actuaciones.cancion(l, Actuaciones.BEIJO, 10, g, 10)!!.first.criticoPct)
        assertEquals(Actuaciones.cancion(l, Actuaciones.DANCA_CIGANA, 10, bb, 10)!!.second, Actuaciones.cancion(l, Actuaciones.DANCA_CIGANA, 10, g, 10)!!.second)
        assertEquals(Actuaciones.cancion(l, Actuaciones.SIBILO, 10, bb, 10)!!.first.hit + 1, Actuaciones.cancion(l, Actuaciones.SIBILO, 10, g, 10)!!.first.hit)
    }

    @Test fun `con latigo el bot no usa el relleno y la Gitana baila en grupo como la Bailarina`() {
        assertFalse(ReglasHabilidades.compatibleArma(47, "Whip")); assertTrue(ReglasHabilidades.compatibleArma(324, "Whip"))
        assertTrue(328 in ReglasHabilidades.control)
        val danzas = mapOf(327 to ("buff" to true), 329 to ("buff" to true), 330 to ("buff" to true))
        val p = PerfilDeCombate("Gita", 4021, 99, Atributos(1, 76, 30, 50, 99, 11), 7294, "Whip",
            gitana!!.habilidades.associate { it.id to it.nivel }, apoyosDelJuego = danzas)
        assertEquals("Dancer", p.clase)
        assertEquals(Rol.APOYO_ATAQUE, DecisorDeRoles.rolNatural(p).first)
        val ids = ConfigDeRol.apoyos(p, Rol.APOYO_ATAQUE, true, true).map { it.getInt("skillId") }
        assertTrue(ids.containsAll(listOf(327, 329, 330)), ids.toString())
        assertTrue(47 !in ids && 489 !in ids && 328 !in ids && 324 !in ids, ids.toString())
        // Sola, sin danzas (como la Bailarina).
        assertTrue(ConfigDeRol.apoyos(p, Rol.APOYO_ATAQUE, false, false).none { it.getInt("skillId") in setOf(327, 329, 330) })
        // En la config: nunca Lluvia de Flechas, Nomeolvides ni Tarot del Destino.
        val base = JSONObject("""{"postura":{"tipo":"ranged-buff-ataque"},"modoDeAtaque":"apenas-basico","skills":{"geral":[],"porMonstro":{}},"suporte":{"lista":[]}}""")
        val c = ConfigDeRol.aplicar(base, p, Rol.APOYO_ATAQUE, true, true, null, false)
        val lista = c.getJSONObject("suporte").getJSONArray("lista")
        assertTrue((0 until lista.length()).none { lista.getJSONObject(it).getInt("skillId") in setOf(47, 328, 489) }, lista.toString())
    }

    @Test fun `la sesion de una Gitana sigue la parte trascendida`() {
        val red = RedFalsa()
        val ev = ArrayList<Evento>()
        val s = Sesion(red, TablaDeTamanos.delRecurso()) { ev += it }
        fun llega(vararg b: ByteArray) = s.alRecibir(red.ultima, b.fold(ByteArray(0)) { a, x -> a + x })
        s.iniciar(Cuenta("a", "b", ""), ConfigServidor(), 1_000_000); s.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(2000001, 99, 1, "127.0.0.1", 6121)); s.alAbrir(red.ultima)
        llega(Escritor(4).u32(2000001).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001, 0, "Danza", 99, 4021, "prontera")), ServidorFalso.estadoDelPin(0, 2000001))
        llega(ServidorFalso.mapaAsignado(150001, "prontera.gat", "127.0.0.1", 5121)); s.alAbrir(red.ultima)
        s.seguirBuild(bailarina)
        assertSame(gitana, s.buildQueSigue)
        assertTrue(ev.filterIsInstance<Evento.Linea>().any { "Gitana" in it.texto && "renacimiento" in it.texto }, ev.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto })
    }
}
