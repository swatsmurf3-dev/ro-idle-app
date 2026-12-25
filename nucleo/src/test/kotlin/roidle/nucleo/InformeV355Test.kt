package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** v1.355: lo que salió mal en el informe de Angel con la v307. Los números del motor son de su versión de esa copia (`wiki/motor.js.gz`). */
class InformeV355Test {
    private val d = DatosDelJuego.delRecurso()

    // ── El progreso del día ──────────────────────────────────────────────────

    private fun ProgresoDiario.cazar(minutos: Int, desde: Long, dirigido: Boolean, mapa: String = "kh_dun02", equipo: String = "2:1807:10:", expMin: Double = 100.0) {
        for (i in 0..minutos) anotar("Draus", "2026-12-25",
            ProgresoDiario.Foto(desde + i * 60_000L, true, mapa, equipo, true, desde / 60_000.0 * expMin + i * expMin, (desde / 60_000).toInt() + i, 0, 0, dirigido))
    }

    @Test fun `lo que caza por un objetivo cuenta en el dia, pero no para comparar equipos ni mapas`() {
        val p = ProgresoDiario()
        p.cazar(120, 60_000L, dirigido = true)
        val s = p.delDia("Draus", "2026-12-25")
        assertEquals(7200.0, s.segundos); assertEquals(12_000.0, s.exp); assertEquals(120L, s.abates)
        assertEquals(emptyList(), p.mapasFrecuentes("Draus"))
        p.cazar(120, 60_000L * 1000, dirigido = true, equipo = "2:1807:9:")
        assertNull(p.comparar("Draus", "kh_dun02", "2:1807:10:", true))
        // Lo normal sigue contando como siempre, aparte de lo otro.
        p.cazar(60, 60_000L * 2000, dirigido = false)
        assertEquals(listOf("kh_dun02"), p.mapasFrecuentes("Draus"))
        assertEquals(300 * 60.0, p.delDia("Draus", "2026-12-25").segundos)
        // Se guarda y se lee; lo guardado antes (sin la marca) era todo caza normal.
        val q = ProgresoDiario().also { it.cargar(p.aTexto()) }
        assertEquals(p.aTexto(), q.aTexto())
        assertEquals(listOf(true, true, false), JSONArray(p.aTexto()).let { a -> (0 until a.length()).map { a.getJSONObject(it).optBoolean("o") } })
        assertEquals(listOf("kh_dun02"), q.mapasFrecuentes("Draus"))
    }

    @Test fun `al empezar o terminar el objetivo no se mezcla ese tramo`() {
        val p = ProgresoDiario()
        fun foto(t: Long, dirigido: Boolean) = ProgresoDiario.Foto(t, true, "kh_dun02", "e", false, t / 1000.0, 0, 0, 0, dirigido)
        p.anotar("Draus", "2026-12-25", foto(1_000, false))
        assertFalse(p.anotar("Draus", "2026-12-25", foto(16_000, true)))
        assertTrue(p.anotar("Draus", "2026-12-25", foto(31_000, true)))
        assertEquals(15.0, p.delDia("Draus", "2026-12-25").segundos)
    }

    // ── El daño medido, con los buffs que tiene puestos ──────────────────────

    private fun p(id: Int, puesto: Long, refino: Int = 0, cantidad: Int = 1) = EnMochila(id % 1000, id, 5, cantidad, puesto, refino)
    private val equipo = listOf(p(18106, 34), p(15031, 16), p(2571, 4), p(2418, 64, 4), p(5124, 256), p(2243, 512), p(2262, 1), p(2610, 8), p(2613, 128), p(1772, 0x8000, 0, 5000))
    private val habs = mapOf(43 to 10, 44 to 10, 45 to 10, 46 to 10, 126 to 10, 127 to 1)
    private val disparo = d.habilidad(46, 10, "Disparo Doble", "AC_DOUBLE")!!
    private val propio = mapOf(Buffs.CONCENTRACION to Buffs.Dado(10, false))

    /** GrinSluner (Cazador 93) con los números que manda el servidor: [atr] y [atk] a la izquierda. */
    private fun grin(atr: Atributos, atk: Long, hit: Long) = Maestrias.aplicar(
        Luchador.armar(93, atr, 6882, mapOf("ATK" to atk, "ATK arma" to 0L, "HIT" to hit, "ASPD" to 280L), equipo, d, "Hunter",
            base = Atributos(1, 73, 28, 14, 92, 36), nivelClase = 50), habs, setOf(Buffs.CONCENTRACION), d)

    /** Como estaba en el informe: con Bendición, Aumentar AGI, Ángelus, Impositio Manus, Kyrie, Magníficat y Gloria del Sacerdote y su Concentración. */
    private val conTodo = grin(Atributos(16, 100, 30, 31, 136, 70), 487, 271)
    private val puestos = listOf(3, 9, 10, 12, 15, 19, 20, 21).associateWith { 0 }

    private fun disparoDoble(yo: Luchador, mob: Int): Double {
        val m = d.monstruo(mob, "kh_dun02")!!
        return EstrategiaDeHabilidades.danoPorUso(yo, MotorDeCaza.pelea(yo, m, d.combate!!, 1.0, 100) { 0 }, disparo, d.combate!!)
    }
    /** El 5 % de más contra demonios de la Flecha sagrada, que la app no cuenta (lo recoge lo medido). */
    private val sagrada = 1.05

    @Test fun `el Impositio Manus es ATK del arma - el golpe con arco sale como en el motor`() {
        val yo = Buffs.comoEsta(conTodo, propio, puestos)
        assertEquals(165, yo.atkArma); assertEquals(322, yo.atkStatus)
        // Alicel y Aliot, en el motor: 3.776 y 3.447 con todo; antes la app daba 3.263 de media, como sin Impositio Manus.
        assertEquals(3776.0, disparoDoble(yo, 1735) * sagrada, 3776 * 0.01)
        assertEquals(3447.0, disparoDoble(yo, 1736) * sagrada, 3447 * 0.01)
        // Sin nadie que lo mantenga, el arma queda en lo suyo y no se pierde nada de los atributos.
        val solo = Buffs.propios(conTodo, propio, puestos)
        assertEquals(140, solo.atkArma)
        assertEquals(3007.0, disparoDoble(solo, 1735) * sagrada, 3007 * 0.02) // el motor, solo con Mejorar Concentración
    }

    @Test fun `con un arma de cerca cuenta igual, y nunca deja el ATQ de los atributos en negativo`() {
        val yo = conTodo.copy(atkStatus = 10, atkArma = 100, armaTipo = "Mace", aDistancia = false)
        val r = Buffs.comoEsta(yo, emptyMap(), mapOf(15 to 5))
        assertEquals(0, r.atkStatus); assertEquals(110, r.atkArma)
        assertEquals(yo.atkArma, Buffs.comoEsta(yo, emptyMap(), emptyMap()).atkArma)
    }

    @Test fun `el dano medido se compara con los buffs puestos y el grupo no los cuenta dos veces`() {
        val medido = mapOf(46 to AjusteMedido.Suma(3_623_872, 1002, 1002)) // el informe: 1.002 usos en la Fábrica de Robots (2)
        fun factor(yo: Luchador) = AjusteMedido.factores(yo, listOf(disparo), medido, "kh_dun02", d).single().factor
        val f = factor(Buffs.comoEsta(conTodo, propio, puestos))
        assertTrue(f in 0.98..1.08, "×$f")
        // Como antes, contra los suyos solos, salía casi la mitad más.
        assertTrue(factor(Buffs.propios(conTodo, propio, puestos)) > 1.25)
        // Con el Sacerdote en el grupo, lo que calcula es lo que se ve: 3.617 por uso.
        val yo = AjusteMedido.aplicar(Buffs.propios(conTodo, propio, puestos), mapOf(46 to f))
        val cura = Buffs.Persona("Cura", yo.copy(clase = "Priest"), listOf(29, 34, 66, 75).associateWith { Buffs.Dado(if (it == 66 || it == 75) 5 else 10, true) }, emptyMap(), false)
        val grupo = Buffs.deGrupo(listOf(Buffs.Persona("Grin", yo, propio, puestos, false), cura)).getValue("Grin")
        val spawn = d.mapas.getValue("kh_dun02").spawn.filter { d.monstruo(it.first, "kh_dun02")?.jefe == false }
        val media = spawn.sumOf { (id, n) -> disparoDoble(grupo, id) * n } / spawn.sumOf { it.second }
        assertEquals(3_623_872 / 1002.0, media, 3617 * 0.05)
    }

    @Test fun `lo que pega guardado antes se vuelve a medir y el dano recibido se queda`() {
        val m = MedidorDeCombate()
        m.desdeTexto("""{"-1":0.9,"-2":0.65,"46":1.44,"_v":305,"_texto":"Daño recibido ×0.65 (medido 40 contra 61 calculado, 900) · Disparo Doble ×1.44 (medido 3,617 contra 2,504 calculado, 1002)"}""")
        assertEquals(mapOf(AjusteMedido.RECIBIDO to 0.65), m.factores)
        assertEquals("Daño recibido ×0.65 (medido 40 contra 61 calculado, 900)", m.texto)
        val otra = MedidorDeCombate().also { it.desdeTexto(JSONObject(m.aTexto()).put("46", 1.03).toString()) }
        assertEquals(mapOf(AjusteMedido.RECIBIDO to 0.65, 46 to 1.03), otra.factores)
    }

    // ── El refino que quedó igual ────────────────────────────────────────────

    private class Manos : ManosDelMandado {
        override var ahora = 1000L
        override var mapaActual = "pay_fild04"
        override val posicion = 150 to 150
        override var zeny = 500_000L
        val bolsa = Mochila()
        val lineas = ArrayList<String>()
        override fun entidades() = listOf(Entidad(123L, 6, "Hollgrehenn", 151, 150))
        override fun mochila() = bolsa
        override fun enviar(b: ByteArray) {}
        override fun viajar(mapa: String) { mapaActual = mapa }
        override fun apagarBot() {}
        override fun volverACazar(mapa: String, config: JSONObject?) {}
        override fun linea(t: String) { lineas += t }
    }

    /** Refina una armadura desde +[de] y le salen, uno tras otro, estos niveles; devuelve lo que dice al ponérsela. */
    private fun refinar(de: Int, vararg quedan: Int): String {
        val armadura = d.objetos.first { it.equipo?.grupo == "Armor" && it.equipo.refinable && it.equipo.donde == 16 }
        val m = Manos()
        m.bolsa.poner(listOf(EnMochila(7, armadura.id, 4, 1, 16, de), EnMochila(8, 985, 3, 50, 0, 0)))
        val siguiente: (EnMochila, List<EnMochila>, Long) -> PlanDeRefino.Paso? = { p, mo, z -> PlanDeRefino.siguiente(p, 16, mo, d, z, 50_000, false) }
        val r = MandadoDeRefino(PlanDeRefino.evaluar(m.bolsa.todo(), d, m.zeny, 50_000, false).single(), m.bolsa.objeto(7)!!, 50_000, "pay_fild04", siguiente)
        r.tic(m, true); r.tic(m, false); r.tic(m, false); r.tic(m, false)
        r.abierta(m); r.tic(m, false); m.bolsa.puesto(7, 0); r.tic(m, false)
        var nivel = de; var elunium = 50
        for ((i, queda) in quedan.withIndex()) {
            r.ficha(m, RefinoServidor.Ficha(7, armadura.id, nivel, "pode", 985, 2, elunium, 2000, if (nivel < 4) 10000 else 6000, 0, 0, m.zeny, false))
            assertEquals(MandadoDeRefino.Fase.RESULTADO, r.fase, "${m.lineas}")
            // En el último, sin material para otro.
            elunium = if (i == quedan.lastIndex) 0 else elunium - 2
            m.bolsa.quitar(8, 50); if (elunium > 0) m.bolsa.poner(listOf(EnMochila(8, 985, 3, elunium, 0, 0)))
            m.bolsa.refinado(7, queda)
            r.resultado(m, 7, if (queda > nivel) 0 else 1, queda)
            nivel = queda
        }
        r.tic(m, false); m.bolsa.puesto(7, 16); r.tic(m, false)
        assertTrue(r.terminado, "${r.fase} ${m.lineas}")
        return m.lineas.last { "pieza puesta" in it }
    }

    @Test fun `el refino que sube y baja dice de cuanto salio`() {
        assertEquals("Refino: pieza puesta, +5 (tenía +5: subió 2 niveles y bajó 2).", refinar(5, 6, 5, 6, 5))
        assertEquals("Refino: pieza puesta, +4 (tenía +5: bajó 1 nivel).", refinar(5, 4))
        assertEquals("Refino: pieza puesta, +6 (2 niveles en esta visita).", refinar(4, 5, 6))
        assertEquals("Refino: pieza puesta, +5.", refinar(5, 5))
    }

    // ── Las flechas de quien no las usa ──────────────────────────────────────

    @Test fun `las flechas salen en el equipo puesto solo de quien las usa`() {
        val flechas = listOf(p(1750, 0x8000, 0, 29), p(1752, 0x8000, 0, 5))
        val monje = EquipoPuesto.texto(listOf(p(1807, 2, 10)) + flechas, d)
        assertTrue(monje.startsWith("Arma: ") && "Munición" !in monje, monje)
        assertTrue("Munición: Flecha ×29" in EquipoPuesto.texto(listOf(p(18106, 34)) + flechas.take(1), d))
        assertEquals("nada puesto", EquipoPuesto.texto(flechas, d))
    }
}
