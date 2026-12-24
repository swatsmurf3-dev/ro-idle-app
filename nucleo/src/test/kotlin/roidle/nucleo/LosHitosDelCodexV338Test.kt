package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.338: los hitos del Codex cuentan al elegir mapa. El Codex da un punto por cada hito de monstruos derrotados de una especie (los
 * comunes a los 300, 1.000, 5.000 y 20.000) y esos puntos compran atributos para toda la cuenta; la app los gastaba, pero al elegir
 * mapa no miraba cuánto faltaba para el siguiente.
 */
class LosHitosDelCodexV338Test {
    private val datos = DatosDelJuego.delRecurso()

    private fun especie(mob: Int, abates: Int, hitos: Int, garantidos: Int = 0) =
        JSONObject().put("mobId", mob).put("abates", abates).put("degraus", hitos).put("garantidos", garantidos)
    private fun ganho() = JSONObject().put("degraus", JSONArray(listOf(300, 1000, 5000, 20000))).put("porDegrau", 1)
        .put("degrausPorCategoria", JSONObject().put("comum", JSONArray(listOf(300, 1000, 5000, 20000)))
            .put("miniChefe", JSONArray(listOf(200, 5000, 10000))).put("mvp", JSONArray(listOf(2, 10, 20))))
    private fun eje(eje: String, nivel: Int, costo: Int?, porNivel: Int) = JSONObject().put("eixo", eje).put("nivel", nivel)
        .put("custoDoProximo", costo ?: JSONObject.NULL).put("recusa", JSONObject.NULL).put("porNivel", porNivel)
    /** El retrato del Codex como lo manda el servidor (los campos que lee el cliente 2.0.0-20261223). */
    private fun retrato(rev: Int, vararg especies: JSONObject) = JSONObject().put("v", 2).put("rev", rev).put("tetoDeNivel", 20)
        .put("pontos", JSONObject().put("disponiveis", 0)).put("eixos", JSONArray(listOf(eje("ataque", 2, 4, 50), eje("aspd", 0, 1, 25))))
        .put("especies", JSONArray(especies.toList())).put("ganhoDePontos", ganho())

    private fun spawn(mapa: String) = datos.mapas.getValue(mapa).spawn.mapNotNull { (id, n) -> datos.monstruo(id, mapa)?.let { it to n } }

    @Test fun `lee del retrato los monstruos derrotados y los hitos de cada especie`() {
        val e = assertNotNull(HitosDelCodex.leer(retrato(5, especie(1002, 260, 0), especie(1063, 1200, 2)), null))
        assertEquals(HitosDelCodex.Especie(260, 0), e.especies[1002])
        assertEquals(HitosDelCodex.Especie(1200, 2), e.especies[1063])
        assertEquals(listOf(300L, 1000L, 5000L, 20000L), e.comunes)
        assertEquals(listOf(200L, 5000L, 10000L), e.minis)
        assertEquals(1, e.porHito)
        // Sin la tabla del servidor valen los hitos de la guía del juego.
        val sinTabla = assertNotNull(HitosDelCodex.leer(retrato(5, especie(1002, 1, 0)).apply { remove("ganhoDePontos") }, null))
        assertEquals(HitosDelCodex.HITOS_COMUNES, sinTabla.comunes); assertEquals(1, sinTabla.porHito)
        // Un retrato sin especies (o lo que no es del Codex) no dice nada: la elección de mapa sigue como siempre.
        assertNull(HitosDelCodex.leer(retrato(5).apply { remove("especies") }, null))
        assertNull(HitosDelCodex.leer(JSONObject().put("v", 4).put("tipo", "especies"), null))
    }

    @Test fun `el parcial cambia solo las especies que trae, como el cliente`() {
        val e = assertNotNull(HitosDelCodex.leer(retrato(5, especie(1002, 260, 0), especie(1063, 1200, 2)), null))
        // Lo que cambió (el Poring llegó a 300 y cumplió su primer hito) y una especie nueva; la que no viene queda igual.
        val p = JSONObject().put("v", 3).put("de", 5).put("rev", 6).put("especies", JSONArray(listOf(especie(1002, 300, 1), especie(1113, 4, 0))))
        val e2 = assertNotNull(HitosDelCodex.leer(p, e))
        assertEquals(HitosDelCodex.Especie(300, 1), e2.especies[1002])
        assertEquals(HitosDelCodex.Especie(1200, 2), e2.especies[1063])
        assertEquals(HitosDelCodex.Especie(4, 0), e2.especies[1113])
        assertEquals(e.comunes, e2.comunes)
        // El campo entero en «campos» reemplaza la lista.
        val p2 = JSONObject().put("v", 3).put("de", 6).put("rev", 7).put("campos", JSONObject().put("especies", JSONArray(listOf(especie(1002, 310, 1)))))
        assertEquals(setOf(1002), assertNotNull(HitosDelCodex.leer(p2, e2)).especies.keys)
        // Un parcial de otra cosa (los puntos) no toca las especies.
        assertEquals(e2, HitosDelCodex.leer(JSONObject().put("v", 3).put("de", 7).put("rev", 8).put("campos", JSONObject().put("pontos", JSONObject())), e2))
    }

    @Test fun `el siguiente hito de cada monstruo que caza en el mapa`() {
        // Campo de Prontera: Lunático (1063), Pupa (1008), Poring (1002) y Drops (1113).
        val e = HitosDelCodex.Estado(mapOf(1002 to HitosDelCodex.Especie(260, 0), 1063 to HitosDelCodex.Especie(1200, 2), 1008 to HitosDelCodex.Especie(20_000, 4)))
        val h = HitosDelCodex.pendientes(e, spawn("prt_fild08"), emptySet()).associateBy { it.mob }
        // Al Poring le faltan 40 para los 300; al Lunático, 3.800 para los 5.000; la Pupa ya cumplió los cuatro; el Drops va desde cero.
        assertEquals(40L, h.getValue(1002).faltan); assertEquals(300L, h.getValue(1002).meta); assertEquals(1, h.getValue(1002).puntos)
        assertEquals(3800L, h.getValue(1063).faltan); assertEquals(5000L, h.getValue(1063).meta)
        assertTrue(1008 !in h)
        assertEquals(300L, h.getValue(1113).faltan)
        // Los que ignora no cuentan: no los va a matar.
        assertTrue(1002 !in HitosDelCodex.pendientes(e, spawn("prt_fild08"), setOf(1002)).map { it.mob })
        // Un hito que el servidor ya dio por cumplido sin los derrotados (`garantidos`) no se repite: el siguiente es el que le sigue.
        val dado = HitosDelCodex.Estado(mapOf(1002 to HitosDelCodex.Especie(100, 2)))
        assertEquals(4900L, HitosDelCodex.pendientes(dado, spawn("prt_fild08"), emptySet()).first { it.mob == 1002 }.faltan)
        // Sin haber leído el Codex, ninguno.
        assertTrue(HitosDelCodex.pendientes(null, spawn("prt_fild08"), emptySet()).isEmpty())
    }

    @Test fun `los MVP no cuentan y los mini jefes van con sus hitos`() {
        val e = HitosDelCodex.Estado(emptyMap())
        val conJefe = datos.mapas.keys.first { m -> spawn(m).any { it.first.jefe && it.second > 0 } }
        val jefes = spawn(conJefe).filter { it.first.jefe }.map { it.first.id }.toSet()
        assertTrue(HitosDelCodex.pendientes(e, spawn(conJefe), emptySet()).none { it.mob in jefes }, "en $conJefe")
        val conMini = datos.mapas.keys.first { m -> spawn(m).any { it.first.mini && !it.first.jefe && it.second > 0 } }
        val mini = spawn(conMini).first { it.first.mini && !it.first.jefe }.first.id
        assertEquals(200L, HitosDelCodex.pendientes(e, spawn(conMini), emptySet()).first { it.mob == mini }.meta, "en $conMini")
    }

    @Test fun `lo que vale un punto es lo que da el mejor atributo que le queda por subir`() {
        val puntos = assertNotNull(PuntosDelCodex.leer(retrato(1)))
        // Para el que pega: Ataque físico Nv 3 da 0,5 % por 4 puntos (0,125 % por punto); la Velocidad, 0,25 % × 0,8 por 1 punto (0,2 %).
        assertEquals(0.002, HitosDelCodex.valorDelPunto(puntos, PuntosDelCodex.pesos(Rol.CUERPO, false)), 1e-9)
        // Sin el estado de los puntos, o con todo lo suyo en el tope, un punto no vale nada (y los hitos no suman).
        assertEquals(0.0, HitosDelCodex.valorDelPunto(null, PuntosDelCodex.pesos(Rol.CUERPO, false)))
        val enElTope = PuntosDelCodex.Estado(1, 0, listOf(PuntosDelCodex.Eje("ataque", 20, null, "eixo-no-teto", 50, null)), 20)
        assertEquals(0.0, HitosDelCodex.valorDelPunto(enElTope, PuntosDelCodex.pesos(Rol.CUERPO, false)))
    }

    @Test fun `el hito que esta cerca suma mas y nunca mas de la cuarta parte de la EXP del mapa`() {
        val partes = Jornada.partes(spawn("prt_fild08"), emptySet())
        fun hora(faltan: Long, valor: Double = 0.002, abates: Double = 700.0) =
            HitosDelCodex.expHora(listOf(HitosDelCodex.Hito(1002, "Poring", faltan, 300, 1)), abates, 100_000.0, valor, partes)
        // El Poring es la mitad de los 140 monstruos del mapa: a 700 por hora caen 350 Poring. Faltando 700, tarda 2 h: 1 punto × 0,2 %
        // × 100 h ÷ 2 h = 10 % de la EXP del mapa.
        assertEquals(10_000.0, hora(700), 1.0)
        // Más lejos suma menos; más cerca, más.
        assertTrue(hora(3500) < hora(700)); assertTrue(hora(350) > hora(700))
        assertEquals(2_000.0, hora(3500), 1.0)
        // Casi cumplido: como la Jornada, no se cuenta en menos de 20 min, y el total nunca pasa de la cuarta parte de la EXP del mapa.
        assertEquals(25_000.0, hora(5), 1.0)
        assertEquals(25_000.0, hora(5, valor = 0.01), 1.0)
        // Con los atributos ya altos un punto vale poco: decide solo entre mapas parejos.
        assertEquals(1_200.0, hora(700, valor = 0.00024), 1.0)
        // Lo que no se caza (sin ritmo) o un punto que no vale no suman.
        assertEquals(0.0, hora(700, abates = 0.0)); assertEquals(0.0, hora(700, valor = 0.0))
        assertEquals(0.0, HitosDelCodex.expHora(listOf(HitosDelCodex.Hito(9999, "Otro", 10, 300, 1)), 700.0, 100_000.0, 0.002, partes))
    }

    @Test fun `con un hito cerca se queda a terminarlo, y un mapa mucho mejor no se deja por el Codex`() {
        val e = HitosDelCodex.Estado(mapOf(1002 to HitosDelCodex.Especie(260, 0), 1063 to HitosDelCodex.Especie(20_000, 4),
            1008 to HitosDelCodex.Especie(20_000, 4), 1113 to HitosDelCodex.Especie(20_000, 4)))
        // En el Campo de Prontera faltan 40 Poring para su primer hito; en el otro mapa, nada pendiente.
        val codex = HitosDelCodex.expHora(e, spawn("prt_fild08"), emptySet(), 700.0, 95_000.0, 0.002)
        assertEquals(23_750.0, codex, 1.0)
        fun valor(exp: Double, extra: Double) = BonoDeExp.valorDelMapa(1_000.0, exp, extra, 0.0, false)
        // El otro da 12 % más de EXP: con el hito a 40 monstruos, conviene terminarlo aquí.
        assertTrue(valor(95_000.0, codex) > valor(106_400.0, 0.0))
        // Uno que da el 40 % más no se deja por un punto del Codex.
        assertTrue(valor(95_000.0, codex) < valor(133_000.0, 0.0))
        // Cumplido el hito (el siguiente del Poring queda a 700, dos horas), pesa mucho menos y gana el que da 12 % más.
        val despues = e.copy(especies = e.especies + (1002 to HitosDelCodex.Especie(300, 1)))
        val codexDespues = HitosDelCodex.expHora(despues, spawn("prt_fild08"), emptySet(), 700.0, 95_000.0, 0.002)
        assertEquals(9_500.0, codexDespues, 1.0)
        assertTrue(valor(95_000.0, codexDespues) < valor(106_400.0, 0.0))
        // Sin haber leído el Codex no suma nada.
        assertEquals(0.0, HitosDelCodex.expHora(null, spawn("prt_fild08"), emptySet(), 700.0, 95_000.0, 0.002))
    }

    @Test fun `lo dice con los nombres y los numeros del juego`() {
        val e = HitosDelCodex.Estado(mapOf(1002 to HitosDelCodex.Especie(260, 0), 1063 to HitosDelCodex.Especie(1200, 2), 1008 to HitosDelCodex.Especie(20_000, 4)))
        val h = HitosDelCodex.pendientes(e, spawn("prt_fild08"), emptySet())
        val poring = datos.monstruo(1002, "prt_fild08")!!.nombre
        val t = HitosDelCodex.texto(h, 2)
        // Los que menos faltan primero; lo demás, contado.
        assertTrue(t.startsWith("Codex: faltan 40 $poring para los 300 (+1 punto), 300 "), t)
        assertTrue(t.endsWith(" y 1 más"), t)
        assertTrue("3.800" in HitosDelCodex.texto(h), HitosDelCodex.texto(h))
        assertEquals("", HitosDelCodex.texto(emptyList()))
    }

    // ── En la sesión ──────────────────────────────────────────────────────────────────────────────

    private class Armado(val red: RedFalsa, val s: Sesion, val lineas: List<String>) {
        fun llega(vararg b: ByteArray) = s.alRecibir(red.ultima, b.fold(ByteArray(0)) { a, x -> a + x })
        private var reloj = 1_000_000L
        fun tic(t: Long) {
            while (reloj + 20_000 < t) { reloj += 20_000; llega(ServidorFalso.variable(4067, """{"v":4,"tipo":"estado"}""".toByteArray())); s.tic(reloj) }
            reloj = t; llega(ServidorFalso.variable(4067, """{"v":4,"tipo":"estado"}""".toByteArray())); s.tic(t)
        }
        fun codex(j: JSONObject) = llega(ServidorFalso.variable(4067, j.toString().toByteArray()))
    }

    private fun armar(): Armado {
        val red = RedFalsa(); val lineas = ArrayList<String>()
        val s = Sesion(red, TablaDeTamanos.delRecurso()) { e -> if (e is Evento.Linea) lineas += e.texto }
        val a = Armado(red, s, lineas)
        s.iniciar(Cuenta("a", "b", ""), ConfigServidor(), 1_000_000); s.alAbrir(red.ultima)
        a.llega(ServidorFalso.loginAceptado3(2000001, 99, 1, "127.0.0.1", 6121)); s.alAbrir(red.ultima)
        a.llega(Escritor(4).u32(2000001).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        a.llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001, 0, "Spacing", 25, 1, "prontera")), ServidorFalso.estadoDelPin(0, 2000001))
        a.llega(ServidorFalso.mapaAsignado(150001, "prontera.gat", "127.0.0.1", 5121)); s.alAbrir(red.ultima)
        a.llega(ServidorFalso.entradaAceptada3())
        s.codexAutomatico = true
        s.pesosCodex = { PuntosDelCodex.pesos(Rol.CUERPO, false) }
        return a
    }

    @Test fun `la sesion guarda los hitos del mismo retrato con que gasta los puntos y los pone al dia con los parciales`() {
        val a = armar()
        assertNull(a.s.hitosDelCodex)
        assertEquals(0.0, a.s.valorDelPuntoDelCodex())
        a.tic(1_121_000)
        a.codex(retrato(7, especie(1002, 260, 0), especie(1063, 1200, 2)))
        val h = assertNotNull(a.s.hitosDelCodex)
        assertEquals(HitosDelCodex.Especie(260, 0), h.especies[1002])
        assertEquals(0.002, a.s.valorDelPuntoDelCodex(), 1e-9)
        assertEquals(1, a.lineas.count { "Codex: sé los monstruos derrotados de 2 especies" in it })
        // Un parcial en orden: el Poring cumplió su hito. La línea no se repite.
        a.codex(JSONObject().put("v", 3).put("de", 7).put("rev", 8).put("especies", JSONArray(listOf(especie(1002, 300, 1)))))
        assertEquals(HitosDelCodex.Especie(300, 1), a.s.hitosDelCodex?.especies?.get(1002))
        assertEquals(HitosDelCodex.Especie(1200, 2), a.s.hitosDelCodex?.especies?.get(1063))
        // Uno fuera de orden no se aplica (la sesión pide el retrato entero, como el cliente).
        a.codex(JSONObject().put("v", 3).put("de", 99).put("rev", 100).put("especies", JSONArray(listOf(especie(1002, 999, 2)))))
        assertEquals(HitosDelCodex.Especie(300, 1), a.s.hitosDelCodex?.especies?.get(1002))
        assertEquals(1, a.lineas.count { "Codex: sé los monstruos derrotados" in it })
    }

    @Test fun `un retrato sin especies deja lo que ya se sabia`() {
        val a = armar()
        a.tic(1_121_000)
        a.codex(retrato(7, especie(1002, 260, 0)))
        a.codex(retrato(8).apply { remove("especies") })
        assertEquals(HitosDelCodex.Especie(260, 0), a.s.hitosDelCodex?.especies?.get(1002))
    }
}
