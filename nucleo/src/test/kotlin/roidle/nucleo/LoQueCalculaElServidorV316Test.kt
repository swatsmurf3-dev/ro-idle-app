package roidle.nucleo

import org.json.JSONObject
import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * v1.316, lo que el servidor del juego ya calcula y la app no usaba: la caza que midió en cada mapa (`cacaMedida`, dentro del catálogo
 * de mapas), el aviso de reinicio (4008), los eventos de drop y de reaparición (íconos 1904 y 1905), los bonos de EXP por tiempo que dice
 * el bot (`bonusTemporariosAtivos`) y la ficha del personaje (4095/4079).
 */
class LoQueCalculaElServidorV316Test {
    @After fun limpiar() { CazaMedida.olvidarTodo(); FichaDelJuego.olvidarTodo() }

    // ── La caza medida ──────────────────────────────────────────────────────────────────────────────

    private fun medicion(minutos: Double, actual: Boolean = true, exp: Double = 150_000.0, clase: Double = 60_000.0, pociones: Double = 20.0) =
        CazaMedida.Medicion(minutos, actual, exp, clase, 9_000.0, pociones, 0.0, 0.0, 120.0)

    private val calculado = Rendimiento("prt_fild08", abatesHora = 100.0, segPorAbate = 36.0, expHora = 100_000.0, expClaseHora = 50_000.0,
        zenyBrutoHora = 1_000.0, pocionesHora = 10.0, costoPocionesHora = 500.0, objetoHora = 0.0, riesgo = Riesgo.SEGURO,
        peleas = emptyList(), objetivos = 1, notas = emptyList())

    @Test fun `lo medido por el juego se mezcla con el calculo segun los minutos`() {
        // Una hora o más con el equipo de ahora: pesa el 60 %.
        val r = CazaMedida.ajustar(calculado, medicion(60.0))
        assertEquals(130_000.0, r.expHora, 0.01)          // 100.000 × 0,4 + 150.000 × 0,6
        assertEquals(56_000.0, r.expClaseHora, 0.01)      // 50.000 × 0,4 + 60.000 × 0,6
        assertEquals(16.0, r.pocionesHora, 0.01)          // 10 × 0,4 + 20 × 0,6
        assertEquals(800.0, r.costoPocionesHora, 0.01)    // al mismo precio por poción (50)
        assertEquals(calculado.zenyBrutoHora, r.zenyBrutoHora) // el zeny no: el del servidor no dice qué cuenta
        assertEquals("Medido por el juego: 60 min con este equipo, 150.000 EXP/h (pesa 60%).", r.notas.last())
        // Media hora: la mitad.
        assertEquals(0.3, CazaMedida.peso(medicion(30.0)), 1e-9)
        assertEquals(115_000.0, CazaMedida.ajustar(calculado, medicion(30.0)).expHora, 0.01)
    }

    @Test fun `lo medido corrige el calculo como mucho al doble o a la mitad`() {
        assertEquals(160_000.0, CazaMedida.ajustar(calculado, medicion(90.0, exp = 1_000_000.0)).expHora, 0.01) // tope: 200.000
        assertEquals(70_000.0, CazaMedida.ajustar(calculado, medicion(90.0, exp = 1_000.0)).expHora, 0.01)      // tope: 50.000
    }

    @Test fun `poco tiempo medido o con otro equipo no cambia nada`() {
        assertSame(calculado, CazaMedida.ajustar(calculado, medicion(15.0)))
        assertSame(calculado, CazaMedida.ajustar(calculado, medicion(120.0, actual = false)))
        assertSame(calculado, CazaMedida.ajustar(calculado, medicion(120.0, exp = 0.0)))
        assertSame(calculado, CazaMedida.ajustar(calculado, null))
        assertEquals(0.0, CazaMedida.peso(medicion(15.0)))
    }

    private fun catalogo(medida: String) = ArmadorDeCatalogo.armar(listOf(JSONObject(
        """{"mapas":[{"mapa":"prt_fild08","rotulo":"Campo 08"},{"mapa":"pay_fild04","rotulo":"Bosque 04"}],"cacaMedida":$medida}""")))

    @Test fun `el catalogo de mapas trae la caza medida y el sello de cada mapa`() {
        val c = catalogo("""{"v":3,"medida":{"prt_fild08":[75,1,150000,60000,9000,20,1,0.8,120],"pay_fild04":[30,0,90000,40000,5000,5,0,0,80],
            "mal":[1,2,3]},"risco":{"g":[9,3],"l":"sa","n":2},"limites":{"seguro":7,"cuidado":4}}""")
        val m = assertNotNull(c.medida)
        assertEquals(medicion(75.0).copy(muertes = 1.0, muertesHora = 0.8), m.medicion("prt_fild08"))
        assertNotNull(m.paraElegir("prt_fild08"))
        assertNull(m.paraElegir("pay_fild04")) // medido con otro equipo
        assertNull(m.medicion("mal"))          // le faltan números: no vale, como en el cliente
        assertEquals(CazaMedida.Sello(9, CazaMedida.Tipo.SEGURO), m.sello("prt_fild08"))
        assertEquals(CazaMedida.Sello(3, CazaMedida.Tipo.ARRIESGADO), m.sello("pay_fild04"))
        assertEquals(7, m.seguroDesde)
        // El traductor rehace el catálogo: la caza medida sigue ahí.
        assertSame(m, TraducirServidor(d).catalogo(c).medida)
    }

    @Test fun `sin la version 3 o con el sello de otros mapas no se usa`() {
        assertNull(catalogo("""{"v":2,"medida":{"prt_fild08":[75,1,150000,60000,9000,20,0,0,120]}}""").medida)
        // El sello es de 3 mapas y el catálogo tiene 2: no se sabe de cuál es cada letra.
        val m = assertNotNull(catalogo("""{"v":3,"medida":{},"risco":{"g":[9,3,1],"l":"sac","n":3}}""").medida)
        assertTrue(m.riesgo.isEmpty())
        assertNull(ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[{"mapa":"prt_fild08"}]}"""))).medida)
    }

    @Test fun `la caza medida se guarda por personaje`() {
        val m = CazaMedida(mapOf("prt_fild08" to medicion(60.0)), emptyMap())
        CazaMedida.guardar("Angelito", m)
        assertSame(m, CazaMedida.de("Angelito"))
        assertNull(CazaMedida.de("Otro"))
        CazaMedida.guardar("Angelito", null) // un catálogo sin caza medida: se olvida la de antes
        assertNull(CazaMedida.de("Angelito"))
    }

    // ── El aviso de reinicio ────────────────────────────────────────────────────────────────────────

    @Test fun `el aviso de reinicio se lee como en el cliente`() {
        val a = assertNotNull(AvisoDeReinicio.leer("""{"v":1,"voltarEmMs":45000,"tentarACadaMs":5000,"planoAteMs":180000,"validoPorMs":300000}"""))
        assertEquals(AvisoDeReinicio(45_000, 5_000, 180_000, 300_000), a)
        // Cada número, en su rango (`boe` del cliente).
        assertEquals(AvisoDeReinicio(120_000, 1_000, 10_000, 600_000),
            AvisoDeReinicio.leer("""{"v":1,"voltarEmMs":999999,"tentarACadaMs":10,"planoAteMs":1,"validoPorMs":9999999}"""))
        assertNull(AvisoDeReinicio.leer("""{"v":2,"voltarEmMs":45000,"tentarACadaMs":5000,"planoAteMs":180000,"validoPorMs":300000}"""))
        assertNull(AvisoDeReinicio.leer("""{"v":1,"voltarEmMs":45000,"tentarACadaMs":5000,"planoAteMs":180000}"""))
        assertNull(AvisoDeReinicio.leer("no es json"))
    }

    @Test fun `el plan de la vuelta prueba a su hora y despues cada tanto hasta su fin`() {
        val a = AvisoDeReinicio(45_000, 5_000, 180_000, 300_000)
        assertTrue(a.vale(1_000, 301_000))
        assertFalse(a.vale(1_000, 301_001))
        val p = a.plan(10_000)
        assertEquals(55_000, p.primero)
        assertEquals(190_000, p.hasta)
        assertEquals(60_500, p.siguiente(55_000, 500))
        assertEquals(190_000, p.siguiente(185_000, 0))
        assertNull(p.siguiente(185_001, 0))
    }

    // ── Los eventos y los bonos de EXP por tiempo ───────────────────────────────────────────────────

    @Test fun `con un evento de drop o de reaparicion los mandados que pueden esperar esperan`() {
        val drop = BonosDelJuego.eventos(setOf(27, BonosDelJuego.EVENTO_DROP))
        assertEquals(setOf(BonosDelJuego.Evento.DROP), drop)
        assertEquals("el evento de drop del juego", BonosDelJuego.texto(drop))
        val ambos = BonosDelJuego.eventos(listOf(BonosDelJuego.EVENTO_DROP, BonosDelJuego.EVENTO_REAPARICION))
        assertEquals("los eventos de drop y de reaparición del juego", BonosDelJuego.texto(ambos))
        assertNull(BonosDelJuego.texto(BonosDelJuego.eventos(setOf(10, 12))))
        assertTrue(BonosDelJuego.aplazar(drop))
        assertTrue(BonosDelJuego.aplazar(drop, 60))
        assertFalse(BonosDelJuego.aplazar(drop, 85)) // con la mochila muy llena, el almacén no espera
        assertFalse(BonosDelJuego.aplazar(emptySet(), 10))
    }

    @Test fun `un bono de EXP por tiempo hace cazar por EXP mientras sirva`() {
        assertTrue(BonosDelJuego.quiereExp(listOf("Manual de Combate"), baseSirve = true, claseSirve = false))
        assertTrue(BonosDelJuego.quiereExp(listOf("Manual de Combate"), baseSirve = false, claseSirve = true))
        assertFalse(BonosDelJuego.quiereExp(listOf("Manual de Combate"), baseSirve = false, claseSirve = false))
        assertFalse(BonosDelJuego.quiereExp(emptyList(), baseSirve = true, claseSirve = true))
        assertFalse(BonosDelJuego.quiereExp(null, baseSirve = true, claseSirve = true))
    }

    @Test fun `el bot dice sus bonos de EXP por tiempo en el contexto`() {
        val con = assertNotNull(EstadoBot.leer("""{"v":1,"tipo":"status","ligado":true,"contexto":{"bonusTemporariosAtivos":["Manual de Combate",""]}}"""))
        assertEquals(listOf("Manual de Combate"), con.bonosTemporales)
        val sin = assertNotNull(EstadoBot.leer("""{"v":1,"tipo":"status","ligado":true,"contexto":{"bonusTemporariosAtivos":[]}}"""))
        assertEquals(emptyList(), sin.bonosTemporales)
        // Sin contexto no se sabe: null (quien lo guarda se queda con lo de antes).
        assertNull(assertNotNull(EstadoBot.leer("""{"v":1,"tipo":"status","ligado":true}""")).bonosTemporales)
    }

    // ── La ficha del juego ──────────────────────────────────────────────────────────────────────────

    private fun atributo(total: Int) = """{"base":${total - 5},"total":$total}"""
    private fun ficha(aspd: Int = 180, golpes: Double = 2.5, hit: Int = 150) = """{"v":2,
        "atributos":{"forca":${atributo(80)},"agilidade":${atributo(50)},"vitalidade":${atributo(40)},"inteligencia":${atributo(10)},
        "destreza":${atributo(40)},"sorte":${atributo(10)}},
        "derivados":{"atk":{"total":300},"hit":$hit,"crit":4,"flee":158,"fleePerfeita":1,"aspd":$aspd},
        "gerais":[{"chave":"ataquesPorSegundo","unidade":"/s","valor":$golpes},{"chave":"regenHp","unidade":"/s","valor":12.5},
        {"chave":"regenSp","unidade":"/s","valor":1.5},{"chave":"raro","valor":"texto"}]}"""

    @Test fun `la ficha del juego se lee como en el cliente`() {
        val f = assertNotNull(FichaDelJuego.leer(ficha()))
        assertEquals(listOf(80, 50, 40, 10, 40, 10), f.atributos)
        assertEquals(150, f.hit); assertEquals(158, f.flee); assertEquals(4, f.critico); assertEquals(180, f.aspd)
        assertEquals(2.5, f.golpesPorSegundo); assertEquals(12.5, f.regenHpSeg); assertEquals(1.5, f.regenSpSeg)
        assertEquals(200, f.amotionMs) // (200 − 180) × 10
        assertNull(FichaDelJuego.leer(ficha().replace("\"v\":2", "\"v\":1")))
        assertNull(FichaDelJuego.leer("""{"v":2,"atributos":{}}"""))
        // El pedido: solo el número del paquete.
        assertEquals(listOf<Byte>(0xFF.toByte(), 0x0F), FichaDelJuego.pedir().toList())
    }

    private val d = DatosDelJuego.delRecurso()
    private val espada = d.objetos.first { it.equipo?.armaTipo == "2hSword" }.id
    private fun caballero(servidor: Map<String, Long>) = Luchador.armar(80, Atributos(80, 50, 40, 10, 40, 10), 6000, servidor,
        listOf(EnMochila(1, espada, 5, 1, 0x02, 0)), d, "Knight", sumarEquipo = true)

    @Test fun `sin la velocidad del servidor se usa la de la ficha`() {
        val estimado = caballero(emptyMap())
        val conFicha = caballero(mapOf(FichaDelJuego.PARAMETRO_ASPD to 400L))
        assertEquals(400, conFicha.amotionMs)
        assertTrue(FichaDelJuego.FUENTE in conFicha.fuente, conFicha.fuente)
        assertFalse(FichaDelJuego.FUENTE in estimado.fuente)
        // La del servidor manda; la de la ficha, con el mismo tope que lo demás.
        assertEquals(500, caballero(mapOf("ASPD" to 500L, FichaDelJuego.PARAMETRO_ASPD to 400L)).amotionMs)
        assertFalse(FichaDelJuego.FUENTE in caballero(mapOf("ASPD" to 500L, FichaDelJuego.PARAMETRO_ASPD to 400L)).fuente)
        assertEquals(AjustesDelJuego.AMOTION_MINIMA_MS, caballero(mapOf(FichaDelJuego.PARAMETRO_ASPD to 60L)).amotionMs)
    }

    @Test fun `la Rapidez no se cuenta dos veces con la velocidad de la ficha`() {
        val niveles = mapOf(Maestrias.RAPIDEZ_DOS_MANOS to 10)
        val usa = setOf(Maestrias.RAPIDEZ_DOS_MANOS)
        val estimado = caballero(emptyMap())
        // La ficha llegó con la Rapidez puesta: el golpe, un 30 % más corto que sin ella.
        val rapido = estimado.amotionMs * 7 / 10
        val conFicha = Maestrias.aplicar(caballero(mapOf(FichaDelJuego.PARAMETRO_ASPD to rapido.toLong())), niveles, usa)
        assertEquals(rapido, conFicha.amotionMs)
        // Estimado (sin la ficha), la Rapidez sí se suma.
        assertTrue(Maestrias.aplicar(estimado, niveles, usa).amotionMs < estimado.amotionMs)
    }

    @Test fun `el diagnostico dice en que no coincide la ficha con el calculo de la app`() {
        val yo = caballero(mapOf("HIT" to 150L, "FLEE" to 158L, "Crítico" to 4L))
        val golpes = 1.0 / yo.intervaloSeg
        val igual = assertNotNull(FichaDelJuego.leer(ficha(golpes = golpes)))
        assertEquals(emptyList(), igual.diferencias(yo))
        val distinta = assertNotNull(FichaDelJuego.leer(ficha(golpes = golpes * 1.5, hit = 170)))
        assertEquals(listOf("golpes por segundo %.2f (la app %.2f)".format(golpes * 1.5, golpes), "HIT 170 (la app 150)"), distinta.diferencias(yo))
        // Un 5 % de diferencia en los golpes por segundo no se dice.
        assertEquals(emptyList(), assertNotNull(FichaDelJuego.leer(ficha(golpes = golpes * 1.04))).diferencias(yo))
        // Los atributos, como los abrevia el juego.
        val otraFue = assertNotNull(FichaDelJuego.leer(ficha(golpes = golpes).replace("\"forca\":${atributo(80)}", "\"forca\":${atributo(85)}")))
        assertEquals(listOf("FUE 85 (la app 80)"), otraFue.diferencias(yo))
    }
}
