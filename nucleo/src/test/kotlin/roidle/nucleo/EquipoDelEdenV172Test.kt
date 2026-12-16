package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.172: las armas del Eden. De las 32 que trae el motor del juego, a la app le faltaban 17 (las de Iniciante e Intermedio de casi
 * todos los tipos y la Guitarra I): no sabía qué eran, no las comparaba y nunca se las ponía. Con una puesta, el tipo de arma salía
 * «Unknown» (sin habilidades de arma ni cálculo de armas). Además el de apoyo nunca cambiaba de arma, la elección del premio miraba
 * solo el arma principal de la fase y la regla de tipos no seguía a la build (ni el arco de un Arquero con build de bardo).
 */
class EquipoDelEdenV172Test {
    private val d = DatosDelJuego.delRecurso()
    private val nivel1 = listOf(13423 to "Sabre Valhalla Iniciante", 1192 to "Espada Valhalla Iniciante", 16004 to "Maça Valhalla Iniciante",
        1650 to "Cajado Valhalla Iniciante", 1747 to "Arco Valhalla Iniciante", 13050 to "Adaga Valhalla Iniciante", 13112 to "Revólver Valhalla Iniciante")

    @Test fun `las 33 armas del Eden vienen con los numeros del motor del juego`() {
        val eden = d.objetos.filter { it.equipo?.grupo == "Weapon" && DirectorDeEquipo.esDelEden(it) }
        // v1.219: 33 con la Lanza del Edén I (juego 1.0.9), de dos manos, para la línea del Espadachín desde el 60.
        assertEquals(33, eden.size, eden.joinToString { it.nombre })
        val lanza = d.objeto(9000001)!!.equipo!!
        assertTrue(lanza.armaTipo == "2hSpear" && lanza.atk == 165 && lanza.nivelMinimo == 60 && "Knight" in lanza.clases, lanza.toString())
        assertTrue(eden.none { d.armaEsReferencia(it.id) })
        // Ninguna se vende en tienda: no se pueden comprar.
        assertTrue(eden.none { AsesorDeEquipo.dondeComprar(it.id, d) != null })
        val maza = d.objeto(16004)!!.equipo!!
        assertTrue(maza.armaTipo == "Mace" && maza.atk == 142 && maza.nivelMinimo == 26 && maza.donde == 2 && "Acolyte" in maza.clases, maza.toString())
        val baston = d.objeto(1650)!!
        // v1.219: desde el juego 1.0.8 (y en el motor 271) los cajados del Éden dan ATK mágico +15 %, no el fijo (+125).
        assertEquals("Staff", baston.equipo?.armaTipo); assertEquals(15, baston.bonus["matk%"]); assertNull(baston.bonus["matk"])
        assertEquals(2, baston.bonus["int"])
        assertEquals("M", d.objeto(1931)!!.equipo?.genero); assertEquals("F", d.objeto(1986)!!.equipo?.genero)
        val revolver = d.objeto(13112)!!
        assertEquals(4, revolver.equipo?.atk); assertEquals(-5, revolver.bonus["hit"])
        // Nada del Eden se refina (en el juego no da la opción), tampoco los dos sombreros que el motor marca como refinables.
        val todoElEden = d.objetos.filter { DirectorDeEquipo.esDelEden(it) }
        assertEquals(45, todoElEden.size)
        assertTrue(todoElEden.none { it.equipo!!.refinable }, todoElEden.filter { it.equipo!!.refinable }.joinToString { it.nombre })
        // Las de Iniciante e Intermedio no dicen «Eden» en el nombre, pero son del Eden; la Flor de Valhalla no es equipo.
        assertTrue(DirectorDeEquipo.esDelEden(d.objeto(16005)))
        assertFalse(DirectorDeEquipo.esDelEden(d.objeto(7510)))
    }

    @Test fun `con el arma del Eden puesta ya se sabe su tipo y su ATK`() {
        val l = Luchador.armar(40, Atributos(50, 10, 20, 1, 30, 1), 1500, emptyMap(), listOf(EnMochila(1, 13423, 4, 1, 2, 0)), d, "Swordman")
        assertEquals("1hSword", l.armaTipo); assertEquals(147, l.atkArma)
    }

    // ── El arma del premio ──────────────────────────────────────────────────────────────────────────────────────────────────

    private fun clases(clase: String, build: Build?) = ArmaDeRecompensa.clases(clase, build)
    private fun build(id: String) = d.builds.first { it.id == id }

    @Test fun `el premio es del tipo de arma de la fase que le toca`() {
        val tyr = build("cavaleiro-tyr")
        assertEquals(13423, ArmaDeRecompensa.elegir(nivel1, tyr, 30, d, clases("Swordman", tyr)), "espadachín al 30: espada de una mano")
        assertEquals(1192, ArmaDeRecompensa.elegir(nivel1, tyr, 50, d, clases("Swordman", tyr)), "al 50 la build pide la de dos manos")
        val apoyo = build("sacerdote-suporte")
        assertEquals(1650, ArmaDeRecompensa.elegir(nivel1, apoyo, 30, d, clases("Acolyte", apoyo)), "sacerdote de apoyo: el bastón")
        val batalla = build("sacerdote-batalha")
        assertEquals(16004, ArmaDeRecompensa.elegir(nivel1, batalla, 30, d, clases("Acolyte", batalla)), "sacerdote de batalla: la maza")
    }

    @Test fun `sin el tipo de su fase en el premio, el de sus fases de antes y no el de mas ATK`() {
        // Bardo al 50: su fase pide instrumento y el premio no trae; antes que la daga (ATK 124), el arco de su fase de Arquero.
        val bardo = build("bardo-suporte")
        assertEquals(1747, ArmaDeRecompensa.elegir(nivel1, bardo, 50, d, clases("Bard", bardo)))
    }

    @Test fun `sin build, el tipo del arma que lleva puesta, y el genero cuenta`() {
        val conMaza = listOf(EnMochila(1, 1501, 4, 1, 2, 0))
        assertEquals(16004, ArmaDeRecompensa.elegir(nivel1, null, 30, d, listOf("Acolyte"), conMaza))
        val instrumentos = listOf(1931 to "Guitarra I do Grupo Éden", 1986 to "Chicote I do Grupo Éden")
        assertEquals(1986, ArmaDeRecompensa.elegir(instrumentos, null, 60, d, listOf("Dancer")), "la odalisca no puede con la guitarra")
        assertEquals(1931, ArmaDeRecompensa.elegir(instrumentos, null, 60, d, listOf("Bard")))
    }

    // ── Ponérsela ─────────────────────────────────────────────────────────────────────────────────────────────────────────

    private fun mapaPara(nivel: Int, yo: Luchador) = PlanificadorDeRuta.mapasPara(nivel, d, null).first { MotorDeCaza.rendimiento(it, yo, d, null) != null }

    @Test fun `el espadachin se pone el sable del Eden porque rinde mas que su Tsurugi`() {
        val tyr = build("cavaleiro-tyr")
        val mochila = listOf(EnMochila(1, 1119, 4, 1, 2, 0), EnMochila(2, 13423, 4, 1, 0, 0))
        val yo = Luchador.armar(30, Atributos(40, 10, 20, 1, 25, 1), 1200, emptyMap(), mochila, d, "Swordman")
        val inf = DirectorDeEquipo.evaluar("Espada", yo, "Swordman", tyr, false, mapaPara(30, yo), mochila, d, null, 100_000, 10_000, 24.0, 5,
            emptySet(), Pociones.de(emptyList(), d), 1.0, null, 100)
        val plan = assertNotNull(inf.plan, inf.notas.joinToString(" | "))
        assertEquals(13423, plan.objeto.id, inf.notas.joinToString(" || ")); assertEquals(2, plan.indice); assertEquals(0, plan.precio)
    }

    @Test fun `el Arquero con build de bardo mejora su arco hasta ser Bardo`() {
        val bardo = build("bardo-suporte")
        val mochila = listOf(EnMochila(1, 1704, 4, 1, 34, 0), EnMochila(2, 1747, 4, 1, 0, 0), EnMochila(3, 1750, 10, 1000, 32768, 0))
        val yo = Luchador.armar(30, Atributos(1, 18, 8, 10, 45, 1), 800, emptyMap(), mochila, d, "Archer")
        // Antes la build pedía instrumento (un Arquero no lo puede usar) y por eso tampoco se cambiaba de arco: el instrumento que fija
        // el papel no cuenta para un Arquero, y la fase de Arquero pide arco.
        assertTrue(DirectorDeEquipo.armasFijas(bardo, false, "Archer", d).isEmpty())
        assertEquals(setOf("Bow"), DirectorDeEquipo.armasDeLaBuild(bardo, false, 30, "Archer", d))
        assertEquals(setOf("Musical"), DirectorDeEquipo.armasDeLaBuild(bardo, false, 50, "Bard", d))
        val inf = DirectorDeEquipo.evaluar("Arquero", yo, "Archer", bardo, false, mapaPara(30, yo), mochila, d, null, 50_000, 10_000, 24.0, 5,
            emptySet(), Pociones.de(emptyList(), d), 1.0, null, 100)
        val plan = assertNotNull(inf.plan, inf.notas.joinToString(" | "))
        assertEquals(1747, plan.objeto.id, plan.razon)
    }

    @Test fun `la build de espada de dos manos lleva a la de dos manos cuando su fase la pide`() {
        val tyr = build("cavaleiro-tyr")
        assertEquals(setOf("1hSword"), DirectorDeEquipo.armasDeLaBuild(tyr, false, 30, "Swordman", d))
        assertEquals(setOf("2hSword"), DirectorDeEquipo.armasDeLaBuild(tyr, false, 50, "Swordman", d))
        // Caballero al 50 con la Tsurugi puesta y la espada de dos manos del Eden en la mochila, con sus maestrías y la Rapidez a
        // Dos Manos que usa su bot.
        val mochila = listOf(EnMochila(1, 1119, 4, 1, 2, 0), EnMochila(2, 1192, 4, 1, 0, 0))
        val yo = Maestrias.aplicar(Luchador.armar(50, Atributos(60, 10, 30, 1, 35, 1), 2500, emptyMap(), mochila, d, "Knight"),
            mapOf(Maestrias.MAESTRIA_ESPADA to 1, Maestrias.MAESTRIA_DOS_MANOS to 10, Maestrias.RAPIDEZ_DOS_MANOS to 10), setOf(Maestrias.RAPIDEZ_DOS_MANOS))
        // Probada con la Rapidez (antes se probaba sin ella y la de dos manos siempre salía peor).
        val conEspada = assertNotNull(Proyeccion.conPieza(yo, mochila, d.objeto(1192)!!, d))
        assertTrue(conEspada.amotionMs < yo.amotionMs, "${yo.amotionMs} → ${conEspada.amotionMs}")
        val inf = DirectorDeEquipo.evaluar("Espada", yo, "Knight", tyr, false, mapaPara(50, yo), mochila, d, null, 100_000, 10_000, 24.0, 5,
            emptySet(), Pociones.de(emptyList(), d), 1.0, null, 100)
        val plan = assertNotNull(inf.plan, inf.notas.joinToString(" | "))
        assertEquals(1192, plan.objeto.id, inf.notas.joinToString(" | ")); assertTrue(plan.cambioDeBuild)
    }

    @Test fun `el de apoyo se pone el baston del Eden si no pierde nada, y no si pierde`() {
        val apoyo = build("sacerdote-suporte")
        fun plan(puesta: Int): DirectorDeEquipo.Plan? {
            val mochila = listOf(EnMochila(1, puesta, 4, 1, 2, 0), EnMochila(2, 1650, 4, 1, 0, 0))
            val yo = Luchador.armar(30, Atributos(1, 1, 20, 50, 30, 1), 900, emptyMap(), mochila, d, "Acolyte")
            return DirectorDeEquipo.evaluar("Apoyo", yo, "Acolyte", apoyo, true, PlanificadorDeRuta.mapasPara(30, d, null).first(), mochila, d, null,
                50_000, 10_000, 24.0, 5, emptySet(), Pociones.de(emptyList(), d), 1.0, null, 200).plan
        }
        // Con el Bastón (ATK 15, ATK mágico +15 %): el del Eden da más ATK, el mismo +15 % e INT +2 (v1.219: antes, +125 fijo).
        val p = assertNotNull(plan(1601))
        assertEquals(1650, p.objeto.id, p.razon); assertEquals(2, p.indice); assertTrue("rinde igual o más en todo" in p.razon, p.razon)
        // Con el Bastón del Superviviente (DEX +2, HP +300): el del Eden no los tiene; se queda.
        assertTrue(plan(1617)?.objeto?.id != 1650)
    }

    @Test fun `el revolver del Eden de Iniciante se deja por uno de la tienda y el Intermedio no`() {
        val pistola = build("justiceiro-pistola")
        fun informe(nivel: Int, revolver: Int): DirectorDeEquipo.Informe {
            val mochila = listOf(EnMochila(1, revolver, 4, 1, 34, 0), EnMochila(2, 13200, 10, 2000, 32768, 0))
            val yo = Luchador.armar(nivel, Atributos(1, 30, 10, 1, 50, 20), 1500, emptyMap(), mochila, d, "Gunslinger")
            return DirectorDeEquipo.evaluar("Pistolero", yo, "Gunslinger", pistola, false, mapaPara(nivel, yo), mochila, d, null, 300_000, 20_000, 48.0, 5,
                emptySet(), Pociones.de(emptyList(), d), 1.0, null, 200)
        }
        // El de Iniciante tiene ATK 4 (así lo dice el motor del juego): la Pistola de Seis Tiros de la plaza rinde más.
        val i = informe(30, 13112)
        val plan = assertNotNull(i.plan, i.notas.joinToString(" | "))
        assertEquals("Revolver", plan.objeto.equipo?.armaTipo); assertTrue(plan.precio > 0, plan.razon)
        // El Intermedio (ATK 60) no se cambia por uno de la tienda que rinde menos.
        val ii = informe(45, 13113).plan
        assertTrue(ii == null || ii.objeto.equipo?.armaTipo != "Revolver" || (ii.objeto.equipo?.atk ?: 0) > 60, ii?.razon)
    }

    @Test fun `los bonos del arma cuentan al compararla`() {
        val seis = listOf(EnMochila(1, 13100, 4, 1, 34, 0))
        val yo = Luchador.armar(45, Atributos(1, 30, 10, 1, 50, 20), 1500, emptyMap(), seis, d, "Gunslinger")
        // La Pistola de Seis Tiros quita 10 de precisión y el revólver del Eden 5: cambiarla da 5 más.
        val l = assertNotNull(Proyeccion.conPieza(yo, seis, d.objeto(13113)!!, d))
        assertEquals(yo.hit + 5, l.hit)
    }

    @Test fun `la revision de la build muestra el arma del Eden contra la de la build`() {
        val tyr = build("cavaleiro-tyr")
        val r = assertNotNull(EquipoDeBuild.revisar(tyr, 30, "Swordman", listOf(EnMochila(1, 13423, 4, 1, 2, 0)), d))
        val arma = r.lineas.first { it.ranura == RanuraDeBuild.ARMA }
        assertTrue("del Eden, ATQ 147" in arma.texto, arma.texto)
    }

    // ── Lo que encontró la revisión de la v1.172 ─────────────────────────────────────────────────────────────────────────────

    private fun informe(nombre: String, b: Build, nivel: Int, clase: String, atr: Atributos, hp: Int, mochila: List<EnMochila>, mapa: String,
                        zeny: Long = 100_000, habilidades: List<HabilidadOfensiva>? = null, apoyo: Boolean = false): DirectorDeEquipo.Informe {
        val yo = Luchador.armar(nivel, atr, hp, emptyMap(), mochila, d, clase)
        return DirectorDeEquipo.evaluar(nombre, yo, clase, b, apoyo, mapa, mochila, d, null, zeny, 10_000, 24.0, 5,
            emptySet(), Pociones.de(emptyList(), d), 1.0, habilidades, 200)
    }

    @Test fun `el arma no se cambia de ida y vuelta entre la Tsurugi refinada y el sable del Eden`() {
        // La Tsurugi +3 (130 + 15) «pierde» con el sable del Eden (147) en la suma de ATK, pero su refino pega después de la DEF y del
        // tamaño: el cálculo de EXP la da mejor. Antes una vuelta se ponía el sable (por no perder nada) y la siguiente la Tsurugi.
        val tyr = build("cavaleiro-tyr")
        val atr = Atributos(40, 10, 20, 1, 25, 1)
        val conTsurugi = listOf(EnMochila(1, 1119, 4, 1, 2, 3), EnMochila(2, 13423, 4, 1, 0, 0))
        val conSable = listOf(EnMochila(1, 1119, 4, 1, 0, 3), EnMochila(2, 13423, 4, 1, 2, 0))
        val yo = Luchador.armar(30, atr, 1200, emptyMap(), conTsurugi, d, "Swordman")
        val mapas = PlanificadorDeRuta.mapasPara(30, d, null).filter { MotorDeCaza.rendimiento(it, yo, d, null) != null }.take(6)
        assertTrue(mapas.isNotEmpty())
        for (mapa in mapas) {
            val a = informe("Espada", tyr, 30, "Swordman", atr, 1200, conTsurugi, mapa).plan
            val b = informe("Espada", tyr, 30, "Swordman", atr, 1200, conSable, mapa).plan
            assertFalse(a?.objeto?.id == 13423 && b?.objeto?.id == 1119, "en $mapa: «${a?.razon}» y luego «${b?.razon}»")
        }
    }

    @Test fun `sin un arma del tipo de su fase que convenga, sigue mejorando la de su tipo`() {
        // Espadachín al 47 (la fase pide espada de dos manos) con la Cimitarra y escudo: antes no compraba ninguna espada de una mano.
        val tyr = build("cavaleiro-tyr")
        val mochila = listOf(EnMochila(1, 1113, 4, 1, 2, 0), EnMochila(2, 2101, 5, 1, 32, 0))
        val yo = Luchador.armar(47, Atributos(55, 10, 30, 1, 35, 1), 2400, emptyMap(), mochila, d, "Swordman")
        val inf = informe("Espada", tyr, 47, "Swordman", Atributos(55, 10, 30, 1, 35, 1), 2400, mochila, mapaPara(47, yo), zeny = 400_000)
        val plan = assertNotNull(inf.plan, inf.notas.joinToString(" | "))
        assertEquals("1hSword", plan.objeto.equipo?.armaTipo, plan.razon)
    }

    @Test fun `el Acolito de maza con Luz Divina se pone la maza del Eden`() {
        // Una habilidad de magia no lo vuelve «de magia»: su build es de maza. Antes la maza no entraba (tenía menos magia que el Bastón).
        val batalla = build("sacerdote-batalha")
        val luz = assertNotNull(d.habilidad(156, 1, "Luz Divina", "AL_HOLYLIGHT"))
        assertTrue(luz.magica)
        val mochila = listOf(EnMochila(1, 1601, 4, 1, 2, 0), EnMochila(2, 16004, 4, 1, 0, 0))
        val yo = Luchador.armar(30, Atributos(40, 10, 20, 20, 25, 1), 1300, emptyMap(), mochila, d, "Acolyte")
        val inf = informe("Batalla", batalla, 30, "Acolyte", Atributos(40, 10, 20, 20, 25, 1), 1300, mochila, mapaPara(30, yo), habilidades = listOf(luz))
        val plan = assertNotNull(inf.plan, inf.notas.joinToString(" | "))
        assertEquals(16004, plan.objeto.id, plan.razon)
    }

    @Test fun `el de apoyo no deja un arma con mas curacion por el baston del Eden`() {
        // Apertura de la Sabiduría (INT +3, ATK mágico +15 %, curación +5 %) contra el Bastón III del Eden (INT +4, ATK mágico +170):
        // la curación no estaba en la cuenta y se cambiaba; ahora un bono que la nueva no tiene la deja donde está.
        val yo = Luchador.armar(60, Atributos(1, 1, 30, 80, 40, 1), 3000, emptyMap(), listOf(EnMochila(1, 1630, 4, 1, 2, 0)), d, "Priest")
        val mochila = listOf(EnMochila(1, 1630, 4, 1, 2, 0), EnMochila(2, 1658, 4, 1, 0, 0))
        assertNull(DirectorDeEquipo.armaSinPerder("Apoyo", "f", yo, "Priest", mochila, d, setOf("Staff"), 0))
    }

    @Test fun `el arma del Eden puesta nunca va a la forja`() {
        // La Guitarra I puesta (viene a +5), con Oridecon y zeny de sobra: no se planea refinarla (en el juego no da la opción).
        val mochila = listOf(EnMochila(1, 1931, 4, 1, 2, 5), EnMochila(2, 984, 3, 20, 0, 0))
        assertTrue(PlanDeRefino.evaluar(mochila, d, 1_000_000, 0, false).none { it.itemId == 1931 })
    }

    @Test fun `el arma del Eden viene refinada de fabrica y se compara con ese refino`() {
        // La Guitarra I a +5: 125 + 5 × 5 = 150 de ATK, más que la Guitarra de la tienda (142) a +0.
        val yo = Luchador.armar(64, Atributos(1, 59, 9, 28, 60, 1), 2510, emptyMap(), listOf(EnMochila(1, 1907, 4, 1, 2, 0)), d, "Bard")
        val a5 = listOf(EnMochila(1, 1907, 4, 1, 2, 0), EnMochila(2, 1931, 4, 1, 0, 5))
        assertEquals(1931, DirectorDeEquipo.armaSinPerder("B", "f", yo, "Bard", a5, d, setOf("Musical"), 0)?.objeto?.id)
        // La misma a +0 rendiría menos (125): se queda la de la tienda.
        val a0 = listOf(EnMochila(1, 1907, 4, 1, 2, 0), EnMochila(2, 1931, 4, 1, 0, 0))
        assertNull(DirectorDeEquipo.armaSinPerder("B", "f", yo, "Bard", a0, d, setOf("Musical"), 0))
    }

    @Test fun `si la forja dice que una pieza no acepta refino, no se vuelve por ella`() {
        val antes = RefinoServidor.tasasTexto()
        try {
            // La Guitarra de la tienda puesta a +3, con Oridecon y zeny: el refino la planea.
            val mochila = listOf(EnMochila(1, 1907, 4, 1, 2, 3), EnMochila(2, 984, 3, 20, 0, 0))
            assertTrue(PlanDeRefino.evaluar(mochila, d, 1_000_000, 0, false).any { it.itemId == 1907 })
            // El servidor contesta «nao-refinavel»: queda como 0 % y ya no se planea (antes se reintentaba cada hora).
            RefinoServidor.anotarTasa(RefinoServidor.Ficha(1, 1907, 3, "nao-refinavel", 984, 1, 20, 5000, 10000, null, null, 1_000_000, false))
            assertEquals(0, RefinoServidor.tasaVista(1907, 3))
            assertTrue(PlanDeRefino.evaluar(mochila, d, 1_000_000, 0, false).none { it.itemId == 1907 })
            // «esta-vestida» es pasajero (la app se la quita antes): se guarda la tasa que dio.
            RefinoServidor.anotarTasa(RefinoServidor.Ficha(1, 1907, 4, "esta-vestida", 984, 1, 20, 5000, 10000, null, null, 1_000_000, false))
            assertEquals(10000, RefinoServidor.tasaVista(1907, 4))
        } finally { RefinoServidor.olvidarTasas(); RefinoServidor.cargarTasas(antes) }
    }

    @Test fun `armaSinPerder no cambia un arma que la app no conoce ni una con cartas`() {
        val yo = Luchador.armar(30, Atributos(1, 1, 20, 50, 30, 1), 900, emptyMap(), listOf(EnMochila(1, 1601, 4, 1, 2, 0)), d, "Acolyte")
        val conCartas = listOf(EnMochila(1, 1601, 4, 1, 2, 0, listOf(4001)), EnMochila(2, 1650, 4, 1, 0, 0))
        assertNull(DirectorDeEquipo.armaSinPerder("A", "f", yo, "Acolyte", conCartas, d, setOf("Staff"), 0))
        val desconocida = listOf(EnMochila(1, 99999999, 4, 1, 2, 0), EnMochila(2, 1650, 4, 1, 0, 0))
        assertNull(DirectorDeEquipo.armaSinPerder("A", "f", yo, "Acolyte", desconocida, d, setOf("Staff"), 0))
    }
}
