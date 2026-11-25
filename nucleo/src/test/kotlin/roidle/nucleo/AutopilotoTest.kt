package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class RiesgoTest {
    private val datos = DatosDelJuego.delRecurso()
    private fun espadachin(nivel: Int, str: Int, vit: Int, dex: Int, hp: Int, arma: Int = 1116) =
        Luchador.armar(nivel, Atributos(str, 10, vit, 1, dex, 1), hp, emptyMap(), listOf(EnMochila(1, arma, 5, 1, 34, 0), EnMochila(2, 2307, 4, 1, 16, 0)), datos)
    private val roja = Pociones.de(listOf(501), datos)
    private val naranja = Pociones.de(listOf(502), datos)

    @Test
    fun `mismo pedido da el mismo resultado y el más débil muere más`() {
        val fuerte = espadachin(49, 52, 30, 30, 1518)
        val debil = espadachin(20, 25, 5, 10, 400)
        val a = SimuladorDeRiesgo.simular("pay_dun00", fuerte, datos, null, emptySet(), roja, 50, horas = 5.0)!!
        val b = SimuladorDeRiesgo.simular("pay_dun00", fuerte, datos, null, emptySet(), roja, 50, horas = 5.0)!!
        assertEquals(a, b)
        val c = SimuladorDeRiesgo.simular("pay_dun00", debil, datos, null, emptySet(), roja, 50, horas = 5.0)!!
        assertTrue(c.muertesPorHora >= a.muertesPorHora, "débil ${c.muertesPorHora} fuerte ${a.muertesPorHora}")
        assertTrue(c.pocionesHora > a.pocionesHora)
    }

    @Test
    fun `tomar la poción antes protege más`() {
        val debil = espadachin(25, 30, 10, 15, 520)
        val bajo = SimuladorDeRiesgo.simular("pay_dun00", debil, datos, null, emptySet(), roja, 20, horas = 8.0)!!
        val alto = SimuladorDeRiesgo.simular("pay_dun00", debil, datos, null, emptySet(), roja, 70, horas = 8.0)!!
        assertTrue(alto.muertesPorHora <= bajo.muertesPorHora, "al 70%: ${alto.muertesPorHora}, al 20%: ${bajo.muertesPorHora}")
    }

    @Test
    fun `elige la combinación más barata que no pasa del tope de muertes`() {
        val yo = espadachin(49, 52, 30, 30, 1518)
        val e = assertNotNull(SimuladorDeRiesgo.elegir("pay_dun00", yo, datos, null, emptySet(), listOf(roja, naranja), horas = 6.0))
        val seguras = e.todas.filter { it.muertesPorHora <= 0.01 }
        if (seguras.isNotEmpty()) assertEquals(seguras.minOf { it.costoHora }, e.mejor.costoHora, 1e-9)
        assertTrue(e.razon.isNotBlank())
        assertEquals(10, e.todas.size) // 2 pociones × 5 umbrales
    }
}

class AprendizajeTest {
    @Test
    fun `EXP zeny y equilibrio eligen mapas distintos con el mismo límite de muertes`() {
        val medido = MemoriaDeMapas.Creencia(1.0, 0.0, 10)
        fun elegido(prioridad: EleccionDeMapa.Prioridad): String? {
            fun opcion(mapa: String, exp: Double, zeny: Double, muertes: Double = 0.0) =
                EleccionDeMapa.Opcion(mapa, prioridad.valor(exp, zeny), medido, 0, muertes)
            val opciones = listOf(
                opcion("experiencia", 1200.0, 0.0),
                opcion("botín", 1.0, 120.0),
                opcion("mixto", 800.0, 80.0),
                opcion("peligroso", 10000.0, 10000.0, 0.5),
            )
            return EleccionDeMapa.decidir(opciones, null, prioridad = prioridad)?.mapa
        }
        assertEquals("experiencia", elegido(EleccionDeMapa.Prioridad.EXP))
        assertEquals("botín", elegido(EleccionDeMapa.Prioridad.ZENY))
        assertEquals("mixto", elegido(EleccionDeMapa.Prioridad.EQUILIBRIO))
    }

    @Test
    fun `parte de la calibración y se acerca a lo medido con menos duda`() {
        val m = MemoriaDeMapas()
        val previa = m.creencia("pay_dun00", 0, 2.0)
        assertEquals(0.5, previa.ratio, 1e-6) // calibración 2 = mitad de abates
        repeat(6) { m.medir("pay_dun00", 800.0, 1000.0, 0, 5.0) }
        val c = m.creencia("pay_dun00", 0, 2.0)
        assertTrue(c.ratio in 0.7..0.82, "ratio ${c.ratio}")
        assertTrue(c.duda < previa.duda)
        assertEquals(6, c.muestras)
    }

    @Test
    fun `aprende cuánto baja con la gente y se guarda`() {
        val m = MemoriaDeMapas()
        for (p in listOf(0, 10, 20, 30, 40, 50)) {
            m.medir("a", 1000.0 * kotlin.math.exp(-0.01 * p), 1000.0, p, 5.0)
            m.medir("b", 700.0 * kotlin.math.exp(-0.01 * p), 1000.0, p, 5.0)
        }
        assertEquals(0.01, m.porJugador, 0.002)
        assertTrue(m.creencia("a", 0, 1.0).ratio > m.creencia("a", 40, 1.0).ratio)
        m.murio("a")
        val otra = MemoriaDeMapas.leer(m.aTexto())
        assertEquals(m.porJugador, otra.porJugador, 1e-9)
        assertEquals(1, otra.de("a")!!.muertes)
        assertEquals(6, otra.de("a")!!.muestras.size)
        assertEquals(m.creencia("b", 5, 1.0).ratio, otra.creencia("b", 5, 1.0).ratio, 1e-9)
    }

    @Test
    fun `explora un mapa prometedor sin medir y se queda si no hay margen`() {
        val m = MemoriaDeMapas()
        repeat(5) { m.medir("bueno", 1000.0, 1000.0, 0, 5.0) }
        val ops = listOf(
            EleccionDeMapa.Opcion("bueno", 100.0, m.creencia("bueno", 0, 1.0), 0, 0.0),
            EleccionDeMapa.Opcion("nuevo", 105.0, m.creencia("nuevo", 0, 1.0), 0, 0.0),
        )
        val d = assertNotNull(EleccionDeMapa.decidir(ops, "bueno"))
        assertEquals("nuevo", d.mapa); assertTrue(d.explorar)
        // Con el nuevo ya medido y casi igual, se queda donde está.
        repeat(5) { m.medir("nuevo", 1000.0, 1000.0, 0, 5.0) }
        val ops2 = listOf(
            EleccionDeMapa.Opcion("bueno", 100.0, m.creencia("bueno", 0, 1.0), 0, 0.0),
            EleccionDeMapa.Opcion("nuevo", 105.0, m.creencia("nuevo", 0, 1.0), 0, 0.0),
        )
        val d2 = assertNotNull(EleccionDeMapa.decidir(ops2, "bueno"))
        assertEquals("bueno", d2.mapa); assertTrue(!d2.explorar)
        // Un mapa que mata no se elige.
        val d3 = EleccionDeMapa.decidir(listOf(EleccionDeMapa.Opcion("mortal", 500.0, m.creencia("x", 0, 1.0), 0, 0.5)), null)
        assertEquals(null, d3)
    }
}

class AsesorTest {
    private val datos = DatosDelJuego.delRecurso()
    private val katana = EnMochila(1, 1116, 5, 1, 34, 0)
    private val capote = EnMochila(2, 2307, 4, 1, 4, 0)

    @Test
    fun `los datos de equipo traen clases, lugar y nivel`() {
        val e = datos.objeto(1157)!!.equipo!!
        assertEquals(34, e.donde); assertEquals(33, e.nivelMinimo); assertTrue("Swordman" in e.clases); assertEquals("2hSword", e.armaTipo)
        assertTrue(AsesorDeEquipo.puedeUsar(e, "Knight", 40, null))
        assertTrue(!AsesorDeEquipo.puedeUsar(e, "Mage", 40, null))
        assertTrue(!AsesorDeEquipo.puedeUsar(e, "Swordman", 20, null))
        assertEquals(16, datos.objeto(2314)!!.equipo!!.donde) // Cota de Malla: cuerpo
    }

    @Test
    fun `la pieza nueva cambia los números como debe`() {
        val yo = Luchador.armar(40, Atributos(45, 10, 25, 1, 25, 1), 1100, emptyMap(), listOf(katana, capote), datos)
        val conEspada = assertNotNull(Proyeccion.conPieza(yo, listOf(katana, capote), datos.objeto(1157)!!, datos))
        assertEquals(yo.atkArma - 60 + 160, conEspada.atkArma)
        val conCota = assertNotNull(Proyeccion.conPieza(yo, listOf(katana, capote), datos.objeto(2314)!!, datos))
        assertEquals(yo.defEquipo + 8, conCota.defEquipo) // el cuerpo estaba vacío
        // Escudo con espada de dos manos: no se puede.
        val escudo = datos.objetos.first { it.equipo?.donde == 32 && it.equipo.def > 0 }
        assertEquals(null, Proyeccion.conPieza(yo, listOf(katana, capote), escudo, datos))
    }

    @Test
    fun `recomienda equipo de su clase que se paga y nada de otras clases`() {
        val yo = Luchador.armar(40, Atributos(45, 10, 25, 1, 25, 1), 1100, emptyMap(), listOf(katana, capote), datos)
        val mapas = listOf("pay_dun00", "pay_fild04", "moc_fild13", "mjo_dun01")
        val recs = AsesorDeEquipo.recomendar(yo, listOf(katana, capote), datos, null, "Swordman", null, 500_000, 50_000, mapas)
        assertTrue(recs.isNotEmpty())
        recs.forEach { r -> assertTrue(AsesorDeEquipo.puedeUsar(r.objeto.equipo!!, "Swordman", 40, null), "${r.objeto.nombre} no es de espadachín") }
        val mejorArma = recs.firstOrNull { it.objeto.equipo!!.donde and 2 != 0 }
        assertNotNull(mejorArma)
        assertTrue(mejorArma.deltaZeny > 0 || mejorArma.deltaExpPct > 0)
        println(recs.take(6).joinToString("\n") { it.razon })
        // Las que no se pagan rápido o no alcanzan no son automáticas.
        recs.filter { it.automatica }.forEach { assertTrue((it.horasRetorno ?: 99.0) <= 10.0 && it.tienda != null) }
    }
}

class RutaTest {
    private val datos = DatosDelJuego.delRecurso()

    @Test
    fun `una ruta con un único objetivo usa su EXP y excluye mapas sin él`() {
        val poring = 1002
        val evitar = datos.monstruos.keys - poring
        val candidatos = PlanificadorDeRuta.mapasPara(16, datos, null, evitar)
        assertTrue("prt_fild08" in candidatos)
        assertTrue(candidatos.all { mapa -> datos.mapas.getValue(mapa).spawn.any { it.first == poring } })

        val yo = Luchador.armar(16, Atributos(31, 7, 17, 1, 17, 1), 463, emptyMap(), emptyList(), datos)
        val pocion = Pociones.de(listOf(501), datos)
        val ruta = PlanificadorDeRuta.planear(yo, null, null, emptyList(), 0, 0, datos, null, null, 1.0,
            pocion, hasta = 17, evaluarCompras = false, evitar = evitar)
        val tramo = ruta.tramos.single()
        val esperado = assertNotNull(MotorDeCaza.rendimiento(tramo.mapa, yo, datos, null, evitar, pocion))
        assertEquals(esperado.expHora, tramo.expHora, 1e-6)
    }

    @Test
    fun `la tabla de EXP y la proyección de HP salen de la wiki`() {
        assertEquals(9L, datos.expBase[1])
        assertTrue(datos.expBase.size >= 99)
        val hp = HpDeClase.estimar("Swordman", 49, 30)
        assertTrue(hp in 1350.0..1600.0, "HP estimado $hp") // el de Spacing: 1518
        assertTrue(HpDeClase.estimar("Knight", 70, 40) > HpDeClase.estimar("Swordman", 70, 40))
    }

    @Test
    fun `los atributos siguen la build o se reparten como hoy`() {
        val b = datos.builds.first { it.id == "cavaleiro-tyr" }
        val a = PlanificadorDeRuta.atributosEn(Atributos(42, 10, 25, 1, 25, 1), 40, 49, b, datos)
        assertEquals(52, a.str); assertEquals(30, a.vit)
        val sin = PlanificadorDeRuta.atributosEn(Atributos(40, 1, 20, 1, 20, 1), 40, 60, null, datos)
        assertTrue(sin.str > 40 && sin.vit > 20 && sin.dex > 20); assertEquals(1, sin.agi)
    }

    @Test
    fun `planea la ruta al 99 por tramos`() {
        val yo = Luchador.armar(40, Atributos(45, 10, 25, 1, 25, 1), 1100, emptyMap(), listOf(EnMochila(1, 1116, 5, 1, 34, 0)), datos)
        val r = PlanificadorDeRuta.planear(yo, "Swordman", null, listOf(EnMochila(1, 1116, 5, 1, 34, 0)), 200_000, 50_000, datos, null,
            datos.builds.first { it.id == "cavaleiro-tyr" }, 1.0, Pociones.de(listOf(501), datos), paso = 5)
        println("Ruta: ${"%.0f".format(r.horasTotal)} h · " + r.tramos.joinToString(" | ") { "${it.desde}-${it.hasta}: ${it.mapa} ${"%.1f".format(it.horas)}h ${it.compras}" })
        assertTrue(r.tramos.isNotEmpty())
        assertEquals(40, r.tramos.first().desde)
        r.tramos.zipWithNext().forEach { (a, b) -> assertEquals(a.hasta + 1, b.desde) }
        assertTrue(r.horasTotal > 0)
    }
}

class CorreccionTest {
    private val datos = DatosDelJuego.delRecurso()
    private val yo = Luchador.armar(49, Atributos(52, 10, 30, 1, 30, 1), 1518, emptyMap(), listOf(EnMochila(1, 1116, 5, 1, 34, 0), EnMochila(2, 2307, 4, 1, 16, 0)), datos)

    @Test
    fun `la EXP medida en unos mapas corrige también a los no medidos`() {
        val m = MemoriaDeMapas()
        for (mapa in listOf("a", "b", "c")) repeat(4) { m.medirExtra(mapa, MemoriaDeMapas.Medida.EXP, 20.0, 100.0) }
        val (fNuevo, n) = m.factor("nuevo", MemoriaDeMapas.Medida.EXP)
        assertEquals(12, n)
        assertTrue(fNuevo in 0.2..0.3, "factor de un mapa sin medir: $fNuevo")
        repeat(6) { m.medirExtra("d", MemoriaDeMapas.Medida.EXP, 50.0, 100.0) }
        val (fD, _) = m.factor("d", MemoriaDeMapas.Medida.EXP)
        assertTrue(fD > fNuevo && fD < 0.5, "el mapa medido sigue lo suyo: $fD")
        assertEquals(1.0, MemoriaDeMapas().factor("x", MemoriaDeMapas.Medida.BOTIN).first, 1e-9)
        val otra = MemoriaDeMapas.leer(m.aTexto())
        assertEquals(fD, otra.factor("d", MemoriaDeMapas.Medida.EXP).first, 1e-9)
    }

    @Test
    fun `el motor usa lo aprendido y descuenta los viajes a vender`() {
        val puro = MotorDeCaza.rendimiento("pay_dun00", yo, datos, null)!!
        val m = MemoriaDeMapas()
        repeat(5) { m.medirExtra("pay_dun00", MemoriaDeMapas.Medida.EXP, 50.0, 100.0) }
        repeat(5) { m.medir("pay_dun00", 800.0, 1000.0, 0, 5.0) }
        try {
            MotorDeCaza.correccion = m
            val c = MotorDeCaza.rendimiento("pay_dun00", yo, datos, null)!!
            assertTrue(c.abatesHora < puro.abatesHora * 0.9, "ritmo corregido ${c.abatesHora} vs ${puro.abatesHora}")
            assertTrue(c.expHora < puro.expHora * 0.5, "EXP corregida ${c.expHora} vs ${puro.expHora}")
            assertTrue(c.notas.any { "Corregido con lo medido" in it })
            val sinCorregir = MotorDeCaza.rendimiento("pay_dun00", yo, datos, null, corregir = false)!!
            assertEquals(puro.expHora, sinCorregir.expHora, 1e-6)
            MotorDeCaza.correccion = null
            MotorDeCaza.viajes = Viajes(pesoLibre = 200.0, segundosPorViaje = 300.0)
            val v = MotorDeCaza.rendimiento("pay_dun00", yo, datos, null)!!
            assertTrue(v.zenyBrutoHora < puro.zenyBrutoHora, "con viajes ${v.zenyBrutoHora} vs ${puro.zenyBrutoHora}")
            assertTrue(v.notas.any { "Va a vender cada" in it }, v.notas.toString())
            MotorDeCaza.viajes = Viajes(pesoLibre = 1e9)
            val holgado = MotorDeCaza.rendimiento("pay_dun00", yo, datos, null)!!
            assertEquals(puro.zenyBrutoHora, holgado.zenyBrutoHora, puro.zenyBrutoHora * 0.001)
        } finally { MotorDeCaza.correccion = null; MotorDeCaza.viajes = null }
    }
}

class MaestriasTest {
    private val datos = DatosDelJuego.delRecurso()
    private val yo = Luchador.armar(49, Atributos(52, 10, 30, 1, 30, 1), 1518, emptyMap(), listOf(EnMochila(1, 1116, 5, 1, 34, 0)), datos)

    @Test
    fun `las maestrías suman ATK que no reduce la DEF y los buffs solo si el bot los usa`() {
        val niveles = mapOf(Maestrias.MAESTRIA_DOS_MANOS to 10, Maestrias.RAPIDEZ_DOS_MANOS to 10, Maestrias.RECUPERAR_HP to 10, Maestrias.MAESTRIA_ESPADA to 10)
        val sinBuff = Maestrias.aplicar(yo, niveles, emptySet())
        assertEquals(40, sinBuff.atkMaestria) // solo la de dos manos: la de una mano no aplica a la katana
        assertEquals(yo.amotionMs, sinBuff.amotionMs)
        assertTrue(sinBuff.curaExtraSeg > 5)
        val conBuff = Maestrias.aplicar(yo, niveles, setOf(Maestrias.RAPIDEZ_DOS_MANOS))
        assertEquals((yo.amotionMs * 0.7).toInt(), conBuff.amotionMs)
        val antes = MotorDeCaza.rendimiento("pay_dun00", yo, datos, null)!!
        val despues = MotorDeCaza.rendimiento("pay_dun00", conBuff, datos, null)!!
        assertTrue(despues.abatesHora > antes.abatesHora * 1.15, "${despues.abatesHora} vs ${antes.abatesHora}")
        assertTrue(conBuff.notasHabilidades.any { "Maestría a Dos Manos" in it })
    }

    @Test
    fun `no cuenta dos veces un buff que ya venía en el ASPD del servidor`() {
        val rapido = Luchador.armar(49, Atributos(52, 10, 30, 1, 30, 1), 1518, mapOf("ATK" to 83L, "HIT" to 79L, "ASPD" to 470L), listOf(EnMochila(1, 1116, 5, 1, 34, 0)), datos)
        val r = Maestrias.aplicar(rapido, mapOf(Maestrias.RAPIDEZ_DOS_MANOS to 10), setOf(Maestrias.RAPIDEZ_DOS_MANOS))
        assertEquals(470, r.amotionMs)
    }

    @Test
    fun `lee qué usa el bot de su config`() {
        val c = org.json.JSONObject("""{"skills":{"geral":[{"skillId":5,"nivel":"aprendido"},{"skillId":60,"nivel":10}],"porSkill":{"113":{}}},"suporte":{"lista":[{"skillId":111}]}}""")
        assertEquals(setOf(5, 60, 113, 111), Maestrias.queUsaElBot(c))
    }
}
