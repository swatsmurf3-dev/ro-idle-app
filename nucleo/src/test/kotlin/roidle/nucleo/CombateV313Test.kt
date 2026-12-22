package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.313: la revisión de errores del combate contra el motor del juego (contenido de la copia del 20-dic). Cada caso falla con el código de
 * antes.
 */
class CombateV313Test {
    private val datos = DatosDelJuego.delRecurso()
    private val t = datos.combate!!
    private fun mob(id: Int) = datos.monstruos.getValue(id)
    private fun pelea(yo: Luchador, m: MonstruoInfo) = MotorDeCaza.pelea(yo, m, t, 1.0, 100) { 0 }

    /** Como en MotorV217Test: lo que muestra la ventana de estado y sus pasivas aprendidas (con el ASPD, como llega conectado). */
    private fun pj(clase: String, nivel: Int, a: Atributos, hp: Int, atk: Int, refino: Int, hit: Int, flee: Int, crit: Int, armas: List<Pair<Int, Int>>,
                   pasivas: Map<Int, Int> = emptyMap(), matk: Pair<Int, Int>? = null): Luchador {
        val srv = mapOf("ATK" to atk.toLong(), "ATK arma" to refino.toLong(), "HIT" to hit.toLong(), "FLEE" to flee.toLong(), "Crítico" to crit.toLong(),
            "ASPD" to 600L) + (matk?.let { mapOf("MATK mín" to it.first.toLong(), "MATK máx" to it.second.toLong()) } ?: emptyMap())
        val equipo = armas.mapIndexed { i, (id, r) -> EnMochila(i + 1, id, 4, 1, 0x02, r) }
        return Maestrias.aplicar(Luchador.armar(nivel, a, hp, srv, equipo, datos, clase), pasivas, emptySet())
    }

    /** Las 5 balas de elemento del motor (ATK 20) están en la lista: la app las compra, las elige y, puestas, cuentan su ATK y su elemento. */
    @Test fun lasBalasDeElemento() {
        val esperadas = mapOf(13228 to 3, 13229 to 4, 13230 to 1, 13231 to 5, 13232 to 7)
        for ((id, elemento) in esperadas) {
            val b = assertNotNull(Municion.BALAS[id], "bala $id")
            assertEquals(elemento, b.elemento, "elemento de $id"); assertEquals(20, b.atk, "ATK de $id")
        }
        val tienda = assertNotNull(Municion.tienda("Revolver", datos))
        // v1.319: desde la wiki del 21-dic (juego 1.2.3) la tienda de Flechas y Balas de Prontera ya no vende las de elemento: la app
        // elige solo entre lo que vende la tienda, así que el Pistolero vuelve a comprar las de siempre.
        assertTrue(esperadas.keys.none { it in tienda.items.keys }, "la tienda de balas (${tienda.nombre}) ya no las vende")
        // El Pistolero con la Bala de Fuego puesta: ATK 20 y fuego (antes, neutro y sin el ATK de la bala).
        val yo = Luchador.armar(50, Atributos(20, 30, 20, 1, 60, 10), 1500, emptyMap(),
            listOf(EnMochila(1, 13102, 4, 1, 0x02, 0), EnMochila(2, 13228, 10, 500, Municion.RANURA.toLong(), 0)), datos, "Gunslinger")
        assertEquals(20, yo.atkMunicion)
        assertEquals(3, yo.elementoAtaque)
    }

    /** La Gran Cruz contra un sagrado 2 a 4: el Sagrado le resta (−25 % a −100 %) y el motor la deja en 0, no en daño positivo. */
    @Test fun laGranCruzNoHiereAUnSagrado() {
        val cr = pj("Crusader", 65, Atributos(57, 3, 55, 39, 41, 6), 4419, 206, 20, 128, 90, 3, listOf(1126 to 4), mapOf(2 to 10), 84 to 108)
        val gc = assertNotNull(datos.habilidad(254, 10, ""))
        val sagrados = datos.monstruos.values.filter { it.elemento == 6 && it.elementoNivel >= 2 }
        assertTrue(sagrados.isNotEmpty())
        for (m in sagrados) {
            assertEquals(0.0, MotorDeCaza.granCruz(cr, m, t, 5.0, 6), "Gran Cruz a ${m.nombre} (sagrado ${m.elementoNivel})")
            assertEquals(0.0, EstrategiaDeHabilidades.danoPorUso(cr, pelea(cr, m), gc, t), "por uso a ${m.nombre}")
        }
        // A un no muerto sigue pegando (el Sagrado ×1,5 dos veces).
        assertTrue(MotorDeCaza.granCruz(cr, mob(1015), t, 5.0, 6) > 0)
    }

    /**
     * El Terror Ácido ignora el % de las cartas de quien lo lanza (`IgnoreAtkCard`) y lleva el sobre-refino en la base, como el golpe normal
     * (motor del juego, `lO` y `Q1`).
     */
    @Test fun elTerrorAcidoSinCartasYConSobreRefino() {
        val alq = pj("Alchemist", 60, Atributos(40, 30, 40, 31, 60, 1), 2777, 106, 0, 141, 111, 1, listOf(1301 to 0))
        val orc = mob(1023)
        // La Carta Hidra (+20 % contra humanoides) no cambia el Terror Ácido al Guerrero Orc.
        val hidra = alq.copy(efectos = Efectos.de(listOf(EnMochila(1, 1301, 4, 1, 0x02, 0, listOf(4035))), datos, "Alchemist"))
        assertEquals(1.2, hidra.efectos.multFisico(orc, true), 1e-9)
        assertEquals(MotorDeCaza.terrorAcido(alq, orc, t, 10.0), MotorDeCaza.terrorAcido(hidra, orc, t, 10.0), 1e-9)
        // El Hacha +10 (nivel 1: +3 de tope por cada nivel pasado el +7): 5 de sobre-refino en promedio, por la % de la habilidad.
        val refinada = alq.copy(atkRefino = 20)
        assertEquals(5.0, refinada.sobreRefinoProm, 1e-9)
        val elem = t.elemento(0, orc.elemento, orc.elementoNivel) / 100.0
        assertEquals(5.0 * 10.0 * elem, MotorDeCaza.terrorAcido(refinada, orc, t, 10.0) - MotorDeCaza.terrorAcido(alq, orc, t, 10.0), 1e-6)
    }

    /**
     * El Doble Ataque se tira antes que el crítico (motor del juego, `Bc` y `OI`): si sale, son dos golpes que no pueden ser críticos y que
     * aciertan más (+2 por nivel el Pícaro; `Fc`). Antes la app tiraba primero el crítico y el doble solo en los golpes que no lo eran.
     */
    @Test fun elDobleAtaqueVaAntesQueElCritico() {
        val rogue = pj("Rogue", 60, Atributos(60, 61, 30, 1, 40, 30), 2458, 127, 14, 121, 142, 40, listOf(1201 to 7), mapOf(48 to 10))
        assertEquals(0.7, rogue.dobleGolpe, 1e-9)
        assertEquals(20, Maestrias.aciertoDelDoble(rogue.nivelesPasivos, rogue.clase))
        assertEquals(10, Maestrias.aciertoDelDoble(rogue.nivelesPasivos, "Assassin"))
        // Un monstruo que esquiva: el golpe normal acierta el 50 % y el del Doble Ataque, el 70 %.
        val m = mob(1023).copy(nivel = 50, agi = 101, factorEsquiva = 1.0)
        assertEquals(151, m.flee)
        val con = pelea(rogue, m).danoPorGolpe
        val sin = pelea(rogue.copy(dobleGolpe = 0.0), m).danoPorGolpe
        val normal = MotorDeCaza.golpe(rogue, m, t)
        assertEquals(0.3 * sin + 0.7 * 0.7 * 2 * normal, con, 1e-6)
        assertEquals(50.0, pelea(rogue, m).aciertoPct, 1e-9)
    }

    /**
     * La Investigación de Armamento: sus +2 de HIT por nivel ya vienen en el HIT del servidor (`Pc`), y la probabilidad de acertar sale
     * ×(1 + 2 % por nivel) antes del tope (`Ga` con `qt`).
     */
    @Test fun laInvestigacionDeArmamento() {
        val bs = pj("Blacksmith", 60, Atributos(60, 30, 30, 1, 40, 5), 3000, 150, 0, 100, 80, 5, listOf(1301 to 0), mapOf(107 to 10))
        assertEquals(100, bs.hit)
        assertEquals(10, bs.nivelInvestigacion)
        // 80 + 100 − 130 = 50, ×1,2 = 60 % (antes, 70 %: sumaba otra vez 20 de HIT y no multiplicaba).
        val m = mob(1023).copy(nivel = 30, agi = 100, factorEsquiva = 1.0)
        assertEquals(130, m.flee)
        assertEquals(60.0, pelea(bs, m).aciertoPct, 1e-9)
        // Sin lo del servidor (proyectado), el HIT estimado sí suma los +20.
        val proyectado = Maestrias.aplicar(Luchador.armar(60, Atributos(60, 30, 30, 1, 40, 5), 3000, emptyMap(), listOf(EnMochila(1, 1301, 4, 1, 0x02, 0)),
            datos, "Blacksmith"), mapOf(107 to 10), emptySet())
        val sinPasiva = Luchador.armar(60, Atributos(60, 30, 30, 1, 40, 5), 3000, emptyMap(), listOf(EnMochila(1, 1301, 4, 1, 0x02, 0)), datos, "Blacksmith")
        assertEquals(sinPasiva.hit + 20, proyectado.hit)
    }

    /** Lo que curan las hierbas y las frutas: el medio entre lo mínimo y lo máximo del motor (`consumiveis`). */
    @Test fun lasHierbasYLasFrutasCuranComoElMotor() {
        assertEquals(95, Pociones.CURA[509]) // Hierba Blanca 75–115 (la app decía 145)
        assertEquals(48, Pociones.CURA[508]) // Hierba Amarilla 38–58
        for (id in listOf(512, 513, 515, 516)) assertEquals(19, Pociones.CURA[id], "fruta $id") // Manzana, Banana, Zanahoria y Papa
        assertEquals(55, Pociones.CURA[501]); assertEquals(365, Pociones.CURA[504]) // Roja y Blanca, como antes
    }

    /** La EXP de clase del mapa (la del catálogo) lleva lo mismo de más que la de base: la Percepción Mental, las cartas de EXP por raza. */
    @Test fun laExpDeClaseLlevaLoQueSumaLaDeBase() {
        MotorDeCaza.olvidarCalculos()
        val yo = Luchador.armar(40, Atributos(50, 20, 20, 1, 30, 1), 1500, emptyMap(), listOf(EnMochila(1, 1101, 4, 1, 0x02, 0)), datos, "Swordman")
        val cat = Catalogo(listOf(MapaDelCatalogo("prt_fild08", "prt_fild08", "", 1, 1, 10.0, 20, emptyList(), 100.0, 300.0, false)), 0,
            emptyList(), emptyMap(), null, null)
        val sin = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", yo, datos, cat, corregir = false))
        val con = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", yo.copy(expPct = 50), datos, cat, corregir = false))
        assertEquals(1.5, con.expHora / sin.expHora, 1e-9)
        assertEquals(1.5, con.expClaseHora / sin.expClaseHora, 1e-9)
    }

    /**
     * El riesgo simulado toma una poción cada 0,8 s como mucho, como el motor (`RECARGA_ENTRE_POCOES_MS`) y [Aguante]; antes, una en cada
     * paso de 0,5 s.
     */
    @Test fun elRiesgoTomaUnaPocionCada800ms() {
        MotorDeCaza.olvidarCalculos()
        val yo = Luchador.armar(40, Atributos(50, 20, 20, 1, 30, 1), 1500, emptyMap(), listOf(EnMochila(1, 1101, 4, 1, 0x02, 0)), datos, "Swordman")
        val r0 = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", yo, datos, null, corregir = false))
        // Peleas de una hora contra uno que no pega y el límite por encima de la vida: toma poción cada vez que puede.
        val r = r0.copy(peleas = r0.peleas.map { it.copy(segundos = 3600.0, monstruo = it.monstruo.copy(ataca = false)) })
        val res = assertNotNull(SimuladorDeRiesgo.simular(r, yo, datos, Pociones.de(listOf(501), datos), 200, horas = 10.0))
        assertTrue(res.pocionesHora in 4400.0..4501.0, "pociones por hora: ${res.pocionesHora} (como mucho 3.600 / 0,8 = 4.500)")
    }

    /**
     * La observación del combate dura toda la sesión (las reconexiones no la borran): llena (256 filas), deja lugar el mapa más viejo en vez
     * de dejar de medir los mapas nuevos.
     */
    @Test fun laObservacionSigueMidiendoEnUnMapaNuevo() {
        fun dano(skill: Int, valor: Int) = Fragmento.Paquete(0x01de,
            Escritor(33).u16(0x01de).u16(skill).u32(1).u32(2).u32(100).u32(0).u32(0).u32(valor.toLong()).u16(5).u16(1).u8(6).bytes())
        val c = CombateObservado()
        var ahora = 1_000L
        for (s in 1..256) c.observar(dano(s, 100), 1, "prt_fild08", ahora++)
        c.observar(dano(5, 300), 1, "pay_fild01", ahora++)
        val o = assertNotNull(c.publicar(ahora + 20_000, true))
        val nuevo = assertNotNull(LecturaCombate.total(o, "pay_fild01"))
        assertEquals(1L, nuevo.impactos); assertEquals(300L, nuevo.dano)
        // Del mapa de antes no queda nada a medias.
        assertEquals(0L, assertNotNull(LecturaCombate.total(o, "prt_fild08")).impactos)
    }
}
