package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.188, lo que encontró la revisión del cálculo nuevo: con una habilidad de área la búsqueda no se encoge y la pelea dura lo que dura,
 * la compra de SP lee lo que alcanza el SP, lo que el servidor ya cuenta de una canción puesta no se suma otra vez, las velocidades no se
 * suman (vale la mayor), sin instrumento no hay canciones, el Crepúsculo sí acelera con látigo, el arco probado no hereda el elemento de la
 * espada y el riesgo cuenta las cartas que quitan daño.
 */
class RevisionV188Test {
    private val d = DatosDelJuego.delRecurso()

    private fun luchador(clase: String, arma: Int, atr: Atributos = Atributos(50, 50, 30, 10, 40, 10), nivel: Int = 80): Luchador =
        Luchador.armar(nivel, atr, 5000, emptyMap(), listOf(EnMochila(1, arma, 5, 1, 0x02, 0)), d, clase, sumarEquipo = true)

    private fun persona(nombre: String, yo: Luchador, da: Map<Int, Int> = emptyMap(), niveles: Map<Int, Int> = emptyMap(),
                        activos: Map<Int, Int> = emptyMap(), tanque: Boolean = false) =
        Buffs.Persona(nombre, yo, da.mapValues { Buffs.Dado(it.value, true) }, activos, tanque, 300, niveles + da)

    private val espada = 1101
    private val arco = d.objetos.first { it.equipo?.armaTipo == "Bow" }.id
    private val instrumento = d.objetos.first { it.equipo?.armaTipo == "Musical" }.id
    private val latigo = d.objetos.first { it.equipo?.armaTipo == "Whip" }.id
    private val magnus = d.habilidad(79, 10, "Magnus Exorcismus")!!
    private fun sacerdote() = Luchador.armar(92, Atributos(1, 1, 40, 99, 70, 1), 6000, emptyMap(),
        listOf(EnMochila(1, 1550, 5, 1, 0x02, 4)), d, "Priest", sumarEquipo = true)

    @Test fun `con una de area la busqueda del grupo no se encoge y la pelea dura lo que dijo la estrategia`() {
        MotorDeCaza.olvidarCalculos()
        val yo = sacerdote()
        // Con lo mismo que usa el cálculo del grupo para cada uno.
        val solo = assertNotNull(MotorDeCaza.rendimiento("abbey03", yo, d, null, emptySet(), Pociones.de(emptyList(), d), 1.0, habilidades = listOf(magnus), spMax = 1500))
        val e = assertNotNull(solo.estrategia)
        assertTrue(solo.abatesPorPelea > 1.0, e.razon)
        // Un grupo de uno es el mismo cálculo: antes la búsqueda del líder quedaba en 0,5 s y salían muchos más abates por hora.
        val grupo = assertNotNull(CazaEnGrupo.rendimiento("abbey03", listOf(CazaEnGrupo.Miembro("s", yo, habilidades = listOf(magnus), spMax = 1500)), d, null, true))
        assertEquals(1.0, grupo.abatesHora / solo.abatesHora, 0.05, "grupo ${grupo.abatesHora} contra solo ${solo.abatesHora}")
        // La pelea promedio es la que eligió la estrategia (la de área se usa aunque con uno tarde más que el golpe normal).
        val spawn = d.mapas.getValue("abbey03").spawn.toMap()
        val peso = { p: Pelea -> (spawn[p.monstruo.id] ?: 1).toDouble() }
        val prom = solo.peleas.sumOf { it.segundos * peso(it) } / solo.peleas.sumOf(peso)
        assertEquals(e.segConEstrategia, prom, e.segConEstrategia * 0.02)
        // Lo que alcanza el SP no es la parte de las peleas en que la usa (las de 2 o más juntos): con SP de sobra no compra pociones de SP.
        assertTrue(e.uso < 1.0 && e.alcanzaSp >= e.uso, "uso ${e.uso}, alcanza ${e.alcanzaSp}")
        val tienda = d.tiendas.firstOrNull { t -> t.items.keys.any { it in Pociones.SP.keys } }
        if (tienda != null && e.alcanzaSp >= 0.95) assertNull(CompraDePociones.sp(tienda, e, { "x" }, 1500))
    }

    @Test fun `lo que el servidor ya cuenta de una cancion puesta no se suma otra vez`() {
        val bardo = persona("Bardo", luchador("Bard", instrumento), da = mapOf(Actuaciones.ASSOVIO to 10, Actuaciones.BRAGI to 10),
            niveles = mapOf(Actuaciones.LECCIONES_MUSICA to 10))
        val mago = luchador("Wizard", 1601, Atributos(1, 1, 30, 90, 60, 1))
        val sinPoner = Buffs.deGrupo(listOf(bardo, persona("Mago", mago))).getValue("Mago")
        assertTrue(sinPoner.flee > mago.flee)
        // Con el Assovio y el Poema de Bragi puestos (sus iconos 70 y 72), la esquiva ya viene en sus números; el lanzamiento, no.
        val puestas = Buffs.deGrupo(listOf(bardo, persona("Mago", mago, activos = mapOf(70 to 10, 72 to 10)))).getValue("Mago")
        assertEquals(mago.flee, puestas.flee)
        assertEquals(sinPoner.lanzamientoPct, puestas.lanzamientoPct)
        assertTrue(puestas.lanzamientoPct < 0)
    }

    @Test fun `las velocidades de ataque no se suman, vale la mayor`() {
        val sl = persona("Espiritualista", luchador("Soul_Linker", 1601), niveles = mapOf(Actuaciones.ESP_CAVALEIRO to 5))
        val bardo = persona("Bardo", luchador("Bard", instrumento), da = mapOf(Actuaciones.CREPUSCULO to 10), niveles = mapOf(Actuaciones.LECCIONES_MUSICA to 10))
        val caballero = persona("Caballero", luchador("Knight", espada), niveles = mapOf(60 to 10))
        // Crepúsculo +22 % y Rapidez con Uma Mão +30 %: vale la de 30 (antes ×0,78 y además ×0,7).
        val r = Buffs.deGrupo(listOf(sl, bardo, caballero)).getValue("Caballero")
        assertEquals(caballero.yo.amotionMs * 0.7, r.amotionMs.toDouble(), 2.0)
        // La Adrenalina del grupo (20 %) con una maza y el Crepúsculo (22 %): vale el Crepúsculo.
        val herrero = persona("Herrero", luchador("Blacksmith", 1501), da = mapOf(Maestrias.ADRENALINA to 5))
        val acolito = persona("Acolito", luchador("Priest", 1501))
        val r2 = Buffs.deGrupo(listOf(herrero, bardo, acolito)).getValue("Acolito")
        assertEquals(acolito.yo.amotionMs * 0.78, r2.amotionMs.toDouble(), 2.0)
    }

    @Test fun `sin instrumento el bardo no toca y el Crepusculo acelera con latigo`() {
        val caballero = persona("Caballero", luchador("Knight", espada))
        val conArco = persona("Bardo", luchador("Bard", arco), da = mapOf(Actuaciones.ASSOVIO to 10))
        assertEquals(caballero.yo.flee, Buffs.deGrupo(listOf(conArco, caballero)).getValue("Caballero").flee)
        val conInstrumento = persona("Bardo", luchador("Bard", instrumento), da = mapOf(Actuaciones.ASSOVIO to 10))
        assertTrue(Buffs.deGrupo(listOf(conInstrumento, caballero)).getValue("Caballero").flee > caballero.yo.flee)
        // El dúo, igual: el Bardo con arco no hace par.
        val b = persona("Bardo", luchador("Bard", arco), niveles = mapOf(Actuaciones.NJORD to 5))
        val o = persona("Odalisca", luchador("Dancer", latigo), niveles = mapOf(Actuaciones.NJORD to 5))
        assertNull(Actuaciones.duoDelGrupo(listOf(b, o)))
        // El Crepúsculo no acelera con arco ni armas de fuego; con látigo, sí (antes «a distancia» dejaba fuera también el látigo).
        val crepusculo = persona("Bardo", luchador("Bard", instrumento), da = mapOf(Actuaciones.CREPUSCULO to 10), niveles = mapOf(Actuaciones.LECCIONES_MUSICA to 10))
        val odalisca = persona("Odalisca", luchador("Dancer", latigo))
        assertEquals((odalisca.yo.amotionMs * 0.78).toInt(), Buffs.deGrupo(listOf(crepusculo, odalisca)).getValue("Odalisca").amotionMs)
    }

    @Test fun `un nombre con por ciento no rompe las notas`() {
        val sl = persona("100%Alma", luchador("Soul_Linker", 1601), niveles = mapOf(Actuaciones.KAAHI to 7, Actuaciones.ESP_ESPIRITUALISTA to 5))
        val tanque = persona("T", luchador("Knight", espada), tanque = true)
        val r = Buffs.deGrupo(listOf(sl, tanque)).getValue("T")
        assertTrue(r.notasHabilidades.any { "Kaahi de 100%Alma" in it }, r.notasHabilidades.toString())
    }

    @Test fun `el arco probado no hereda el elemento de la espada`() {
        // La Lengua de Fuego (pega fuego, sus efectos) puesta; al probar un arco, pega neutro (no hay flechas de la vieja).
        val fuego = assertNotNull(d.objeto(1133))
        assertEquals(3, fuego.efectos?.elemAtk)
        val puesta = listOf(EnMochila(1, fuego.id, 5, 1, 0x02, 0))
        val yo = Luchador.armar(60, Atributos(50, 30, 30, 1, 40, 10), 3000, emptyMap(), puesta, d, "Rogue", sumarEquipo = true)
        assertEquals(3, yo.elementoAtaque)
        val conArco = assertNotNull(Proyeccion.conPieza(yo, puesta, assertNotNull(d.objeto(arco)), d))
        assertEquals(0, conArco.elementoAtaque)
    }

    @Test fun `el riesgo cuenta las cartas que quitan dano`() {
        // La Carta Sapo de Thara (−30 % del daño de humanoides) en la armadura: menos pociones contra los orcos.
        fun espadachin(cartas: List<Int>) = Luchador.armar(40, Atributos(40, 20, 20, 1, 30, 1), 1200, emptyMap(),
            listOf(EnMochila(1, 1101, 5, 1, 0x02, 4), EnMochila(2, 2314, 5, 1, 16L, 0, cartas)), d, "Swordman", sumarEquipo = true)
        val sin = espadachin(emptyList())
        val con = espadachin(listOf(4058))
        MotorDeCaza.olvidarCalculos()
        val rs = assertNotNull(MotorDeCaza.rendimiento("gef_fild10", sin, d, null, corregir = false))
        val rc = assertNotNull(MotorDeCaza.rendimiento("gef_fild10", con, d, null, corregir = false))
        // v1.313: con una poción cada 0,8 s como mucho (el motor del juego), las Rojas no le alcanzan sin la carta (muere) y con ella sí.
        val roja = Pociones.de(listOf(501), d)
        val a = assertNotNull(SimuladorDeRiesgo.simular(rs, sin, d, roja, 50, horas = 10.0))
        val b = assertNotNull(SimuladorDeRiesgo.simular(rc, con, d, roja, 50, horas = 10.0))
        assertTrue(b.muertesPorHora < a.muertesPorHora, "muertes con la carta ${b.muertesPorHora}, sin ella ${a.muertesPorHora}")
        // Con las Blancas no muere ninguno: con la carta, menos pociones.
        val blanca = Pociones.de(listOf(504), d)
        val c = assertNotNull(SimuladorDeRiesgo.simular(rs, sin, d, blanca, 50, horas = 10.0))
        val e = assertNotNull(SimuladorDeRiesgo.simular(rc, con, d, blanca, 50, horas = 10.0))
        assertTrue(e.pocionesHora < c.pocionesHora, "con la carta ${e.pocionesHora}, sin ella ${c.pocionesHora}")
    }
}
