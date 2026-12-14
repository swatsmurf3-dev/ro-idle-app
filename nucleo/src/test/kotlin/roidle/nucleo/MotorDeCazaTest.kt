package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MotorDeCazaTest {
    private val datos = DatosDelJuego.delRecurso()
    private val espada = EnMochila(1, 1101, 4, 1, 0x02, 0) // Espada (1101): arma de una mano Nv 1
    private val camisa = EnMochila(2, 2301, 4, 1, 0x10, 0)

    private fun espadachin(str: Int = 31, agi: Int = 1, vit: Int = 1, dex: Int = 3, nivel: Int = 16, hp: Int = 239) =
        Luchador.armar(nivel, Atributos(str, agi, vit, 1, dex, 1), hp, emptyMap(), listOf(espada, camisa), datos)

    @Test
    fun `imprime lo que calcula para un espadachín nivel 16`() {
        val yo = espadachin()
        println("Yo: $yo  intervalo=${yo.intervaloSeg}s")
        for (mapa in listOf("prt_fild08", "prt_fild05", "pay_fild01", "moc_fild07", "prt_sewb1", "prt_sewb4", "gef_fild07", "mjolnir_08")) {
            val r = MotorDeCaza.rendimiento(mapa, yo, datos, null)
            if (r == null) { println("$mapa: sin datos"); continue }
            println("%-12s %5.0f abates/h  %4.1f s/abate  %7.0f EXP/h  %7.0f z/h  pociones %4.0f/h  %s".format(mapa, r.abatesHora, r.segPorAbate, r.expHora, r.zenyHora, r.pocionesHora, r.riesgo))
            r.peleas.take(4).forEach { p -> println("     %-22s Nv%2d HP%5d  acierto %3.0f%%  %5.1f por golpe  %4.1f golpes  %5.1f s  recibe %5.0f".format(p.monstruo.nombre, p.monstruo.nivel, p.monstruo.hp, p.aciertoPct, p.danoPorGolpe, p.golpes, p.segundos, p.danoRecibido)) }
            r.notas.forEach { println("     · $it") }
        }
    }

    @Test
    fun `los números del servidor mandan sobre la estimación`() {
        val srv = mapOf("ATK" to 40L, "ATK arma" to 25L, "DEF" to 3L, "DEF VIT" to 5L, "HIT" to 30L, "FLEE" to 20L, "Crítico" to 2L, "ASPD" to 600L)
        val yo = Luchador.armar(16, Atributos(31, 1, 1, 1, 3, 1), 239, srv, listOf(espada), datos)
        // Aquí la izquierda (40) es justo lo que dan los atributos: no trae el arma, así que la derecha es el arma. El golpe lleva el 10 % de velocidad del juego.
        assertEquals("servidor", yo.fuente); assertEquals(40, yo.atkStatus); assertEquals(25, yo.atkArma); assertEquals(0, yo.atkRefino); assertEquals(1.08, yo.intervaloSeg, 1e-9)
        assertEquals(30, yo.hit)
    }

    @Test
    fun `más fuerza mata más rápido y más EXP por hora`() {
        val debil = MotorDeCaza.rendimiento("prt_fild08", espadachin(str = 5), datos, null)!!
        val fuerte = MotorDeCaza.rendimiento("prt_fild08", espadachin(str = 50), datos, null)!!
        assertTrue(fuerte.segPorAbate < debil.segPorAbate)
        assertTrue(fuerte.expHora > debil.expHora)
    }

    @Test
    fun `un monstruo muy fuerte sale como peligroso`() {
        val r = MotorDeCaza.rendimiento("gl_chyard", espadachin(), datos, null)
        if (r != null) assertTrue(r.riesgo.orden >= Riesgo.ARRIESGADO.orden, "riesgo ${r.riesgo}")
    }

    @Test
    fun `evitar monstruos cambia a quién ataca y cuenta el objeto por hora`() {
        val yo = espadachin()
        val r = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", yo, datos, null, evitar = setOf(1002, 1113, 1008), objetoId = 705))
        assertEquals(listOf(1063), r.peleas.map { it.monstruo.id }) // solo Lunático
        assertTrue(r.objetoHora > 0)
    }

    @Test
    fun `el elemento fantasma resiste el ataque neutro`() {
        val t = datos.combate!!
        assertEquals(25, t.elemento(0, 8, 1)); assertEquals(100, t.elemento(0, 0, 1))
        assertEquals(50, t.tamano("Dagger", 2))
    }

    @Test
    fun `la calibración se mueve hacia lo medido sin saltar`() {
        val c = MotorDeCaza.calibrar(1.0, 10.0, 5.0)
        assertTrue(c > 1.0 && c < 2.0)
        assertEquals(1.0, MotorDeCaza.calibrar(1.0, 0.0, 5.0))
    }
}

class TraductorTest {
    private val datos = DatosDelJuego.delRecurso()
    private val t = TraducirServidor(datos)

    @Test
    fun `traduce las misiones del servidor al español`() {
        assertEquals("Cazar 25 Poring", t.texto("Caçar 25 Poring"))
        assertEquals("Habla con un Maestro de Profesión y elige tu clase", t.texto("Fale com um Mestre de Profissão e escolha sua classe"))
        // v1.242: como en el juego en español (su catálogo); antes, el traductor de la app («Júntalos y entrégalos», «240 de EXP base»).
        assertEquals("El Guía necesita Jellopy de Poring para la clase de alquimia. Júntalo y entrégalo.",
            t.texto("O Guia precisa de Jellopy de Poring para a aula de alquimia. Junte e entregue."))
        assertEquals("5x Poción Roja", t.recompensa("5x Poção Vermelha"))
        assertEquals("240 de EXP de base", t.texto("240 de EXP de base"))
    }

    @Test
    fun `los monstruos y mapas usan el nombre de la wiki`() {
        assertEquals(datos.monstruos.getValue(1063).nombre, t.monstruo(1063, "Lunático"))
        assertEquals("Savage Babe", t.monstruo(null, "Bebê Selvagem"))  // v1.240: el nombre oficial en español (el del juego)
        assertEquals(datos.mapas.getValue("prt_fild08").nombre, t.mapa("prt_fild08", "Campo de Prontera"))
    }
}

class EstrategiaTest {
    private val datos = DatosDelJuego.delRecurso()
    private val espada = EnMochila(1, 1101, 4, 1, 0x02, 0)
    private val bash = TablaHabilidades.de(5, 10, "Golpe", "SM_BASH")!!

    private fun yo(str: Int = 31, int: Int = 1) = Luchador.armar(16, Atributos(str, 7, 17, int, 17, 1), 463, emptyMap(), listOf(espada), datos)

    @Test
    fun `contra monstruos débiles basta el ataque básico`() {
        val r = MotorDeCaza.rendimiento("prt_fild08", yo(str = 60), datos, null, habilidades = listOf(bash), spMax = 60)!!
        val e = r.estrategia!!
        println("prt_fild08: ${e.razon}")
        assertTrue(!e.usarHabilidades)
    }

    @Test
    fun `contra monstruos con más HP usa Golpe si el SP alcanza`() {
        val r = MotorDeCaza.rendimiento("prt_sewb1", yo(), datos, null, habilidades = listOf(bash), spMax = 200)!!
        val e = r.estrategia!!
        println("prt_sewb1: ${e.razon} · básico ${"%.1f".format(e.segBasico)} s → ${"%.1f".format(e.segConEstrategia)} s")
        assertTrue(e.usarHabilidades, e.razon)
        assertEquals(5, e.habilidad!!.id)
        val sinSkills = MotorDeCaza.rendimiento("prt_sewb1", yo(), datos, null)!!
        assertTrue(r.segPorAbate < sinSkills.segPorAbate)
    }

    @Test
    fun `sin SP suficiente se queda en básico`() {
        val e = MotorDeCaza.rendimiento("prt_sewb1", yo(), datos, null, habilidades = listOf(bash), spMax = 16)!!.estrategia!!
        println("sin SP: ${e.razon}")
        assertTrue(!e.usarHabilidades || e.alcanzaSp < 1)
    }
}

class HabilidadesWikiTest {
    private val datos = DatosDelJuego.delRecurso()

    @Test
    fun `las habilidades salen de la wiki con los números del servidor`() {
        assertTrue(datos.habilidadesWiki.size >= 80, "solo ${datos.habilidadesWiki.size}")
        val bash = datos.habilidad(5, 10, "Golpe")!!
        assertEquals(4.0, bash.multiplicador, 1e-9); assertEquals(15, bash.sp); assertEquals(50, bash.hitExtra)
        val ds = datos.habilidad(46, 1, "")!!
        assertEquals(2.0, ds.multiplicador, 1e-9) // 100 % ×2 golpes
        // v1.206 (wiki verificada, contenido 265): el ×0,85 que el juego aplica a casi todas va en el factor de cada clase, con su
        // balance. v1.213 (contenido 271): a la línea del Arqueiro ya no se lo aplica: Arqueiro ×1; Caçador ×2 (antes 0,85 y 1,7).
        assertEquals(2.0, ds.ajuste("Hunter"), 1e-9); assertEquals(1.0, ds.ajuste("Archer"), 1e-9)
        val cb = datos.habilidad(14, 5, "")!!
        // La espera tras las lanzas es la del Ragnarok original: 0,8 + 0,2 s por nivel (v1.186; antes 1,5 s desde el nivel 4).
        assertTrue(cb.magica); assertEquals(5.0, cb.multiplicador, 1e-9); assertEquals(2.5, cb.lanzamiento, 1e-9); assertEquals(1.8, cb.espera, 1e-9)
        assertTrue(datos.habilidad(7, 10, "")!!.area) // Magnum Break
        assertEquals(12.0, datos.habilidad(84, 10, "")!!.multiplicador, 1e-9) // Júpiter: 12 choques
        listOf("KN_PIERCE", "AS_SONICBLOW", "WZ_STORMGUST", "NJ_KUNAI", "GS_DESPERADO", "TK_JUMPKICK", "PR_MAGNUS")
            .forEach { c -> assertTrue(datos.habilidadesWiki.values.any { it.clave == c }, c) }
    }
}

class CartasTest {
    private val datos = DatosDelJuego.delRecurso()

    @Test
    fun `las cartas se pueden farmear con la tasa estimada`() {
        val carta = datos.objeto(4006)!! // Carta Lunático
        assertTrue(carta.dondeCae.isNotEmpty() && carta.dondeCae.all { it.estimado && !it.legendario })
        val cat = ArmadorDeCatalogo.armar(listOf(org.json.JSONObject("""{"mapas":[{"mapa":"prt_fild01","rotulo":"Campo 01","nivelQueAbre":1,"nivelMedio":3,"monstros":[{"mobId":1063,"nome":"Lunático","drops":[4006]},{"mobId":1002,"nome":"Poring","drops":[]}]}]}""")))
        val yo = Luchador.armar(25, Atributos(29, 7, 17, 1, 17, 1), 463, emptyMap(), listOf(EnMochila(1, 1101, 4, 1, 0x02, 0)), datos)
        val r = ConseguirMaterial.buscar(4006, 25, cat, datos, 3, yo)
        val op = r.opciones.first()
        assertEquals("prt_fild01", op.sugerencia.mapa)
        val porHora = op.sugerencia.rendimiento!!.objetoHora
        println("Carta Lunático: ${"%.3f".format(porHora)} por hora (una cada ${"%.1f".format(1 / porHora)} h)")
        assertTrue(porHora > 0)
    }

    @Test
    fun `la carta de un monstruo común cae al 0,005 por ciento y no al doble (v1_223)`() {
        assertEquals(0.5, datos.chancePorAbate(4006, 1), 1e-9)
        assertEquals(1.0, datos.chancePorAbate(4006, 1, jefe = true), 1e-9) // la de un jefe no se toca
        assertEquals(1.0, datos.chancePorAbate(705, 1), 1e-9) // ni lo que no es carta
        assertEquals(25.0, datos.chancePorAbate(4006, 25), 1e-9) // ni una tasa publicada
        // «Dónde cae» (estimado): juego.json la guarda con 1 en 10 000 (0,0047 por cada 100 en el Campo 01).
        assertEquals(0.0047 * 0.5, datos.objeto(4006)!!.dondeCae.first { it.mapa == "prt_fild01" }.por100, 1e-9)
        // Los objetos por hora: en el Campo 01 la Carta Lunático y la Nariz de Payaso (8 en 10 000; 12 hasta la v1.237, sin los 2/3 del
        // equipo del parche 1.0.10) solo las suelta el Lunático.
        val yo = Luchador.armar(25, Atributos(29, 7, 17, 1, 17, 1), 463, emptyMap(), listOf(EnMochila(1, 1101, 4, 1, 0x02, 0)), datos)
        val carta = MotorDeCaza.rendimiento("prt_fild01", yo, datos, null, objetoId = 4006)!!.objetoHora
        val nariz = MotorDeCaza.rendimiento("prt_fild01", yo, datos, null, objetoId = 2262)!!.objetoHora
        assertEquals(0.5 / 8, carta / nariz, 1e-6)
    }
}

class BotinEspecialTest {
    private val datos = DatosDelJuego.delRecurso()

    @Test
    fun `sabe qué tan raro es un objeto y si sale en alguna build`() {
        assertEquals(0.65, datos.mejorProbabilidad(705)!!, 0.2) // Trébol: común
        assertTrue(datos.mejorProbabilidad(2262)!! < 0.01) // Nariz de Payaso: rara
        // Todo el equipo de una build calculada (piezas y alternativas) y sus cartas (Raydric).
        val crux = datos.builds.first { it.id == "templario-crux" }
        assertTrue(crux.equipoCompleto.flatMap { f -> f.piezas.flatMap { it.todas } + f.cartas.map { it.item } }.all { it in datos.objetosDeBuilds })
        assertTrue(4133 in datos.objetosDeBuilds)
        assertTrue(909 !in datos.objetosDeBuilds)
    }
}
