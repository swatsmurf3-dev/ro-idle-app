package roidle.app

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.LadoDeLaCaza
import roidle.caza.RedOkHttp
import roidle.nucleo.AjusteMedido
import roidle.nucleo.Atributos
import roidle.nucleo.Cuenta
import roidle.nucleo.EditarConfig
import roidle.nucleo.EnMochila
import roidle.nucleo.EstadoBot
import roidle.nucleo.EstadoDeGrupo
import roidle.nucleo.Estrategia
import roidle.nucleo.Evento
import roidle.nucleo.MedidorDeCombate
import roidle.nucleo.MiembroDeGrupo
import roidle.nucleo.PatadasDeTaekwon
import roidle.nucleo.Paso
import roidle.nucleo.PocionesDeSp
import roidle.nucleo.Red
import roidle.nucleo.Rol
import roidle.nucleo.Sesion
import roidle.nucleo.SkillDelBot
import roidle.nucleo.TablaDeTamanos

/**
 * El Maestro de Taekwon en la caza (v1.388; Angel: «revisa solamente que la aplicación use muy bien las habilidades del maestro taekwondo de su build»): lo
 * que la app le escribe a su Bot para que le salgan las patadas, sus pociones de SP y con qué números lo calcula.
 */
class MaestroDeTaekwonEnLaCazaV388Test {
    @get:Rule val tmp = TemporaryFolder()

    private class LadoDeMentira : LadoDeLaCaza {
        override fun enCurso(texto: String): Boolean = true
        override fun avisar(id: Int, titulo: String, texto: String) {}
        override fun despierto(si: Boolean) {}
        override fun termino() {}
        override fun alReloj(tranquilo: Boolean) {}
        override fun alertaDeCuenta(e: Evento.AlertaDeCuenta, quien: String): Pair<String, String>? = null
    }
    private val sinRed = object : Red {
        override fun abrir(url: String): Int = 1
        override fun enviar(conexion: Int, datos: ByteArray) {}
        override fun cerrar(conexion: Int) {}
    }
    private fun Any.campo(n: String) = javaClass.getDeclaredField(n).apply { isAccessible = true }
    private fun Any.leer(n: String): Any? = campo(n).get(this)
    private fun Any.poner(n: String, v: Any?) = campo(n).set(this, v)
    private fun Any.llamar(n: String, vararg a: Any?): Any? = javaClass.declaredMethods.single { it.name == n }.apply { isAccessible = true }.invoke(this, *a)
    private val d get() = Registro.datos

    @Before @After fun deCero() {
        Registro.cuentasDeSp.clear(); Registro.sinCuentaDeSp.clear(); (Registro.leer("salioPorSp") as MutableMap<*, *>).clear()
        Registro.nombrePersonaje = ""; Registro.config = null; Registro.mapaActual = ""; Registro.paso = Paso.DETENIDO; Registro.mochila = emptyList(); Registro.skills = emptyList()
        Registro.atributos = null; Registro.clase = null; Registro.medidor = MedidorDeCombate(); Registro.grupo = null
        (Registro.leer("parametros") as MutableMap<*, *>).clear(); (Registro.leer("lineas") as MutableCollection<*>).clear()
        Acompanantes.lista.clear(); Autopiloto.roles = emptyMap()
    }

    private val claves = mapOf(411 to "TK_RUN", 412 to "TK_READYSTORM", 413 to "TK_STORMKICK", 414 to "TK_READYDOWN", 415 to "TK_DOWNKICK", 416 to "TK_READYTURN", 417 to "TK_TURNKICK",
        418 to "TK_READYCOUNTER", 419 to "TK_COUNTER", 424 to "TK_POWER", 422 to "TK_HPTIME", 427 to "SG_FEEL", 431 to "SG_SUN_COMFORT", 432 to "SG_MOON_COMFORT", 433 to "SG_STAR_COMFORT",
        434 to "SG_HATE", 435 to "SG_SUN_ANGER", 436 to "SG_MOON_ANGER", 437 to "SG_STAR_ANGER", 438 to "SG_SUN_BLESS", 439 to "SG_MOON_BLESS", 440 to "SG_STAR_BLESS", 441 to "SG_DEVIL")
    private val niveles = mapOf(411 to 10, 412 to 1, 413 to 7, 414 to 1, 415 to 7, 416 to 1, 417 to 7, 418 to 1, 419 to 7, 424 to 5, 422 to 2, 427 to 3, 431 to 4, 432 to 1, 433 to 4, 434 to 3,
        435 to 3, 436 to 3, 437 to 3, 438 to 5, 439 to 5, 440 to 5, 441 to 10)
    /** Lo que se sabe de sus habilidades: las Protecciones, de apoyo; las patadas, que el Bot no manda, las pone la sesión con su árbol y no son ataques de la lista (v1.391). */
    private fun skills(sin: Set<Int> = emptySet()) = niveles.filterKeys { it !in sin }.map { (id, nv) ->
        SkillDelBot(id, claves.getValue(id), PatadasDeTaekwon.NOMBRES[id] ?: claves.getValue(id), nv, sirveParaAtacar = false,
            suporte = if (id in PatadasDeTaekwon.PROTECCIONES) "buff" else "", sp = when (id) { 431, 433 -> 40; 432 -> 70; in PatadasDeTaekwon.PATADAS -> 2; else -> 0 }) }

    private var n = 0
    private fun suelto(id: Int, cantidad: Int) = EnMochila(++n, id, 0, cantidad, 0L, 0)
    private val numeros = mapOf("Nivel base" to 99L, "Nivel de clase" to 50L, "HP máximo" to 7100L, "SP máximo" to 505L, "SP" to 400L, "Zeny" to 900_000L, "Peso" to 5_000L, "Peso máximo" to 40_000L,
        "ATK" to 218L, "HIT" to 179L, "FLEE" to 194L, "ASPD" to 170L, "DEF" to 30L, "DEF VIT" to 40L)
    private val suyos = Atributos(107, 94, 40, 1, 46, 10)
    private fun config(taekwon: String = "") = JSONObject("""{"v":1,"cacar":true,"modoDeAtaque":"apenas-basico","skills":{"geral":[],"porMonstro":{}}$taekwon,
        "sobrevivencia":{"pocoesHp":{"itens":[504],"abaixoDe":50,"auto":false}}}""")

    private fun patadas(donde: String = "lhz_dun02", lleva: List<EnMochila> = listOf(suelto(504, 90)), taekwon: String = "", sin: Set<Int> = emptySet()): Acompanante =
        Acompanante(1).apply {
            nombre = "Patadas"; claseId = 4047; atributos = suyos; mochila = lleva; config = config(taekwon); skills = skills(sin)
            numeros.forEach { (k, v) -> aplicar(Evento.Parametro(k, v)) }
            paso = Paso.CAZANDO; botLigado = true; mapa = donde
            Acompanantes.lista += this
        }
    private fun principal(taekwon: String = "", sin: Set<Int> = emptySet()) {
        Registro.nombrePersonaje = "Patadas"; Registro.clase = 4047; Registro.atributos = suyos; Registro.config = config(taekwon); Registro.skills = skills(sin); Registro.mapaActual = "lhz_dun02"
        numeros.forEach { (k, v) -> Registro.aplicar(Evento.Parametro(k, v)) }
    }

    @Test fun `al Bot le va el modo que enciende las patadas, las Protecciones y sus pociones de SP`() {
        val a = patadas(lleva = listOf(suelto(504, 90), suelto(505, 60)))
        val p = Autopiloto.calcularAcompanante(a)!!
        val c = p.config!!
        assertEquals(a.rol.toString(), Rol.CUERPO, a.rol!!.rol)
        // Antes, «Solo ataque básico»: ahí el Bot no usa habilidades y ninguna postura quedaba encendida.
        assertEquals("skills-e-basico", EditarConfig.modo(c))
        assertEquals(0, c.getJSONObject("skills").getJSONArray("geral").length())
        val lista = c.getJSONObject("suporte").getJSONArray("lista")
        assertEquals(listOf(433, 431, 432), (0 until lista.length()).map { lista.getJSONObject(it).getInt("skillId") })
        // Las de su mochila, con tiempo para las Protecciones: antes no tomaba ninguna.
        assertEquals(listOf(505), EditarConfig.pocionesDe(c, "pocoesSp").first)
        assertTrue(EditarConfig.pocionesDe(c, "pocoesSp").second >= 30)
        assertTrue(p.texto, "Golpe normal: sus 4 patadas salen solas en el 51% de los golpes que entran" in p.texto)
        // Con eso guardado, no hay nada más que escribirle.
        a.config = c
        assertNull(Autopiloto.calcularAcompanante(a)!!.config)
        // Sin sus posturas sigue como siempre.
        val sinPosturas = Autopiloto.calcularAcompanante(patadas(lleva = listOf(suelto(505, 60)), sin = PatadasDeTaekwon.POSTURAS))!!
        assertEquals("apenas-basico", EditarConfig.modo(sinPosturas.config ?: config()))
    }

    /** v1.391, Belraric: con la lista que manda el Bot de verdad, sin las patadas, la app no le cambiaba nada. */
    @Test fun `con lo que manda el Bot, sin sus patadas, tambien`() {
        val a = patadas(lleva = listOf(suelto(504, 90), suelto(9000111, 479)), sin = PatadasDeTaekwon.PATADAS)
        val c = Autopiloto.calcularAcompanante(a)!!.config!!
        assertEquals("skills-e-basico", EditarConfig.modo(c))
        assertEquals("sus Pociones Azules de la Cuenta", listOf(9000111), EditarConfig.pocionesDe(c, "pocoesSp").first)
        principal(sin = PatadasDeTaekwon.PATADAS)
        assertEquals("skills-e-basico", EditarConfig.modo(Registro.configPara(Registro.config, null, Estrategia(false, null, "", 1.0, 1.0, 0.0, 1.0))!!))
        // Las que cuenta el juego quedan aunque el siguiente aviso del Bot no las traiga, y van en el informe.
        a.aplicar(Evento.Bot(EstadoBot.leer("""{"tipo":"status","ligado":true,"status":{"codigo":"atacando","taekwon":{"chutes":132,"porcento":48}}}""")!!))
        a.aplicar(Evento.Bot(EstadoBot.leer("""{"tipo":"status","ligado":true,"status":{"codigo":"andando"}}""")!!))
        assertEquals(132, a.bot!!.patadas!!.cuantas)
    }

    /** v1.391 (Angel, con la lista de su guía): las veintitrés, cada una con quien la usa y con lo que la app le escribe a su Bot. */
    @Test fun `las veintitres de su guia trabajan`() {
        val guia = d.oficiales.first { it.id == "Star_Gladiator/chutes" }.habilidades.associate { it.id to it.nivel } - 1 // sin la Habilidad Básica, que la trae todo el mundo
        assertEquals(niveles, guia); assertEquals(23, guia.size)
        val c = Autopiloto.calcularAcompanante(patadas(lleva = listOf(suelto(504, 90), suelto(9000111, 479))))!!.config!!
        val salen = PatadasDeTaekwon.salenCon(c, "Star_Gladiator", guia).map { it.patada }
        assertEquals("salen solas de los golpes", listOf(413, 415, 417, 419), salen)
        val apoyo = c.getJSONObject("suporte").getJSONArray("lista").let { l -> (0 until l.length()).map { l.getJSONObject(it) }.filter { it.optBoolean("ativa", true) }.map { it.getInt("skillId") } }
        assertTrue("las mantiene el Bot: $apoyo", apoyo.containsAll(PatadasDeTaekwon.PROTECCIONES))
        val solas = PatadasDeTaekwon.solas(c, "Star_Gladiator", guia)
        assertEquals("sin nadie que la use", emptySet<Int>(), guia.keys - salen.toSet() - apoyo.toSet() - solas - d.pasivas)
    }

    @Test fun `la config que arma el Registro tampoco apaga las posturas`() {
        fun modo() = EditarConfig.modo(Registro.configPara(Registro.config, null, Estrategia(false, null, "", 1.0, 1.0, 0.0, 1.0))!!)
        principal(); assertEquals("skills-e-basico", modo())
        principal(sin = PatadasDeTaekwon.POSTURAS); assertEquals("apenas-basico", modo())
        principal(); Registro.clase = 7; assertEquals("apenas-basico", modo())
    }

    @Test fun `se calcula con lo que su Bot tiene encendido`() {
        val a = patadas(taekwon = ""","taekwon":{"tempestade":true,"queda":true,"giro":false,"contraAtaque":true}""")
        assertEquals(listOf(413, 415, 419), a.luchador(d)!!.taekwon!!.patadas.map { it.second.id })
        principal(taekwon = ""","taekwon":{"queda":false}""")
        assertEquals(listOf(413, 417, 419), Registro.luchador()!!.taekwon!!.patadas.map { it.second.id })
        // Con las cuatro pega casi el doble que a puñetazos solos, ya con su SP.
        val con = patadas(); val sin = patadas(sin = PatadasDeTaekwon.POSTURAS)
        val (x, y) = listOf(con, sin).map { it.rendimientoCon(it.luchador(d)!!, d, 0.0)!!.expHora }
        assertTrue("$y → $x", x > y * 1.4)
        // La cuenta de lo que mide el juego lleva a los del grupo que están con él (Kihop).
        fun uno(nombre: String, yo: Boolean) = MiembroDeGrupo(nombre, "lhz_dun02", true, true, false, yo)
        con.grupo = EstadoDeGrupo(true, false, listOf(uno("Patadas", true), uno("A", false), uno("B", false)), null, null)
        assertEquals(2, con.luchadorComoEsta(d)!!.taekwon!!.companeros)
        assertEquals(1.87 * 1.2, PatadasDeTaekwon.fuerza(con.luchadorComoEsta(d)!!), 1e-9)
    }

    @Suppress("UNCHECKED_CAST") private fun cazaCon(a: Acompanante) = Caza(AlmacenesEnArchivos(tmp.root), LadoDeMentira()).also { c ->
        val sesion = Sesion(sinRed, TablaDeTamanos.delRecurso()) {}.apply { poner("paso", Paso.CAZANDO); poner("conectada", true); poner("conexion", 1) }
        (c.leer("companeros") as MutableList<Any>).add(Class.forName("roidle.app.Caza\$Companero").declaredConstructors.first { it.parameterCount == 4 }.apply { isAccessible = true }
            .newInstance(a, sesion, RedOkHttp({ it.run() }, {}, { _, _ -> }, { _, _, _ -> }), Cuenta("u", "c", a.nombre)))
    }

    @Test fun `lleva la cuenta del SP de sus patadas y compra si se pagan solas`() {
        val a = patadas()
        a.config = Autopiloto.calcularAcompanante(a)!!.config
        val caza = cazaCon(a)
        caza.llamar("revisarPocionesDeSp")
        val c = Registro.cuentaDeSp("Patadas")!!
        assertTrue("$c", c.patadas && c.pide > c.recupera && c.alcanza in 0.2..0.9)
        val dice = Registro.bitacora(40)
        assertTrue(dice, "[Patadas] SP en ${d.mapas["lhz_dun02"]!!.nombre}: con sus patadas gasta ≈ " in dice)
        // Lo que compraría, dicho por lo que es.
        Registro.cuentasDeSp["patadas"] = c.copy(compra = PocionesDeSp.Eleccion(505, "Poción Azul", 40, 51, 12.0, 40_000))
        val compra = Registro.compraDeSp(a, Registro.tiendaDelMandado()!!, null, null)!!
        assertTrue(compra.razon, "Poción Azul: para que le salgan todas las patadas de sus golpes (sin ellas, su SP le alcanza para el " in compra.razon)
    }

    @Test fun `lo que se midio de su golpe sin contar la Ira Estelar se vuelve a medir`() {
        val a = patadas()
        val antes = Autopiloto.alCargarMedidor
        try {
            Autopiloto.alCargarMedidor = { """{"-1":1.9,"-2":1.2,"_texto":"","_v":355}""" }
            Autopiloto.llamar("medirHabilidades", d, false)
            assertEquals(setOf(AjusteMedido.RECIBIDO), a.medidor.factores.keys)
        } finally { Autopiloto.alCargarMedidor = antes }
        assertFalse(a.medidor.factores.containsKey(AjusteMedido.BASICO))
    }
}
