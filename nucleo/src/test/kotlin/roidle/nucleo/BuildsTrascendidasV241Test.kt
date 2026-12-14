package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * v1.241: la parte trascendida del Bardo de grupo (bardo-suporte → Ministril): las mismas canciones y la Flecha Melódica 1, con Poema de
 * Bragi 10; sin Volcán de Flechas (mientras canta, el juego no la deja usar), y Lluvia de Flechas y Tarot del Destino de relleno.
 */
class BuildsTrascendidasV241Test {
    private val datos = DatosDelJuego.delRecurso()
    private val bardo = datos.builds.first { it.id == "bardo-suporte" }
    private val ministril = bardo.trascendida
    private fun nivel(id: Int) = ministril!!.habilidades.firstOrNull { it.id == id }?.nivel ?: 0

    @Test fun `el Bardo de grupo trae su parte trascendida, el Ministril, con el camino y el equipo del Bardo`() {
        val t = assertNotNull(ministril)
        assertTrue(t.nombre.startsWith("Ministril"), t.nombre)
        assertEquals(bardo.camino, t.camino); assertEquals(bardo.equipoCompleto, t.equipoCompleto); assertEquals(bardo.cartas, t.cartas)
        assertTrue(t.calculada && t.calculos.size >= 8 && t.porque.isNotEmpty() && t.cuidados.isNotEmpty())
        assertEquals(listOf("Novice", "Archer", "Bard", "Novice_High", "Archer_High", "Clown"), Trascendidas.camino(t))
        // Bardo (19): la de antes; Aprendiz T, Arquero T y Ministril: la trascendida.
        assertSame(bardo, bardo.paraClase(19))
        for (job in listOf(4001, 4004, 4020)) assertSame(t, bardo.paraClase(job), "job $job")
    }

    @Test fun `las cuatro canciones a 10, la Flecha Melodica en 1 y nada que no salga cantando`() {
        assertEquals(1, nivel(316))
        for (c in listOf(319, 320, 321, 322)) assertEquals(10, nivel(c), "canción $c")
        // El Bardo llega a Poema de Bragi 4.
        assertEquals(4, bardo.habilidades.first { it.id == 321 }.nivel)
        // Volcán de Flechas, Anhelo de Libertad, Control de Marionetas, Báculo de Hermode y Dicha Protectora: no.
        for (id in listOf(394, 487, 396, 488, 395)) assertEquals(0, nivel(id), "habilidad $id")
        // El relleno: Lluvia de Flechas (solo con arco) y Tarot del Destino.
        assertEquals(10, nivel(47)); assertEquals(3, nivel(489))
        assertEquals(117, ministril!!.habilidades.sumOf { it.nivel })
    }

    @Test fun `con instrumento el bot no usa el relleno y el Ministril canta en grupo como el Bardo`() {
        assertFalse(ReglasHabilidades.compatibleArma(47, "Musical")); assertTrue(ReglasHabilidades.compatibleArma(316, "Musical"))
        val canciones = mapOf(319 to ("buff" to true), 320 to ("buff" to true), 321 to ("buff" to true), 322 to ("buff" to true))
        val p = PerfilDeCombate("Mini", 4020, 99, Atributos(1, 80, 30, 50, 97, 5), 7294, "Musical",
            ministril!!.habilidades.associate { it.id to it.nivel }, apoyosDelJuego = canciones)
        assertEquals("Bard", p.clase)
        assertEquals(Rol.APOYO_ATAQUE, DecisorDeRoles.rolNatural(p).first)
        val ids = ConfigDeRol.apoyos(p, Rol.APOYO_ATAQUE, true, true).map { it.getInt("skillId") }
        assertTrue(ids.containsAll(listOf(319, 320, 321, 322)), ids.toString())
        assertTrue(47 !in ids && 489 !in ids && 316 !in ids, ids.toString())
        // Sola, sin canciones (como el Bardo).
        assertTrue(ConfigDeRol.apoyos(p, Rol.APOYO_ATAQUE, false, false).none { it.getInt("skillId") in 319..322 })
        // En la config: la Flecha Melódica, si el plan la pone, y nunca Lluvia de Flechas.
        val base = JSONObject("""{"postura":{"tipo":"ranged-buff-ataque"},"modoDeAtaque":"apenas-basico","skills":{"geral":[],"porMonstro":{}},"suporte":{"lista":[]}}""")
        val c = ConfigDeRol.aplicar(base, p, Rol.APOYO_ATAQUE, true, true, null, false)
        val lista = c.getJSONObject("suporte").getJSONArray("lista")
        assertTrue((0 until lista.length()).none { lista.getJSONObject(it).getInt("skillId") in setOf(47, 489) }, lista.toString())
    }

    @Test fun `la sesion de un Ministril sigue la parte trascendida`() {
        val red = RedFalsa()
        val ev = ArrayList<Evento>()
        val s = Sesion(red, TablaDeTamanos.delRecurso()) { ev += it }
        fun llega(vararg b: ByteArray) = s.alRecibir(red.ultima, b.fold(ByteArray(0)) { a, x -> a + x })
        s.iniciar(Cuenta("a", "b", ""), ConfigServidor(), 1_000_000); s.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(2000001, 99, 1, "127.0.0.1", 6121)); s.alAbrir(red.ultima)
        llega(Escritor(4).u32(2000001).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001, 0, "Cancion", 99, 4020, "prontera")), ServidorFalso.estadoDelPin(0, 2000001))
        llega(ServidorFalso.mapaAsignado(150001, "prontera.gat", "127.0.0.1", 5121)); s.alAbrir(red.ultima)
        s.seguirBuild(bardo)
        assertSame(ministril, s.buildQueSigue)
        assertTrue(ev.filterIsInstance<Evento.Linea>().any { "Ministril" in it.texto && "renacimiento" in it.texto }, ev.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto })
    }
}
