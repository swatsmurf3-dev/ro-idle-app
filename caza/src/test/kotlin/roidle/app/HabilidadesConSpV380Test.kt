package roidle.app

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.LadoDeLaCaza
import roidle.caza.RedOkHttp
import roidle.nucleo.Atributos
import roidle.nucleo.Cuenta
import roidle.nucleo.DecisorDeRoles
import roidle.nucleo.EditarConfig
import roidle.nucleo.EnMochila
import roidle.nucleo.Evento
import roidle.nucleo.HabilidadOfensiva
import roidle.nucleo.Luchador
import roidle.nucleo.MedidorDeCombate
import roidle.nucleo.Paso
import roidle.nucleo.PerfilDeCombate
import roidle.nucleo.Pociones
import roidle.nucleo.PocionesDeSp
import roidle.nucleo.Red
import roidle.nucleo.ReglasHabilidades
import roidle.nucleo.Rol
import roidle.nucleo.Sesion
import roidle.nucleo.SkillDelBot
import roidle.nucleo.TablaDeTamanos

/**
 * v1.380 (Angel: «revisa porque la mayoría no está usando habilidades» y «revisa si se calcula el uso de pociones azules etc»): lo que la app le escribe
 * al Bot de cada uno, la cuenta de sus pociones de SP en su mapa, cuántas compra en su viaje a la tienda, cuándo va solo por ellas y lo que dice el
 * informe.
 */
class HabilidadesConSpV380Test {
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
        Registro.atributos = null; Registro.clase = null; Registro.medidor = MedidorDeCombate(); Registro.misiones = null
        (Registro.leer("parametros") as MutableMap<*, *>).clear(); (Registro.leer("lineas") as MutableCollection<*>).clear()
        Acompanantes.lista.clear(); Autopiloto.roles = emptyMap(); Autopiloto.reserva = 0
    }

    private var n = 0
    private fun p(id: Int, donde: Long, refino: Int = 0, cantidad: Int = 1) = EnMochila(++n, id, 5, cantidad, donde, refino)
    private fun config(ataque: Int) = JSONObject("""{"v":1,"cacar":true,"modoDeAtaque":"skills-e-basico","skills":{"geral":[{"skillId":$ataque,"nivel":"aprendido"}],"porMonstro":{}},
        "sobrevivencia":{"pocoesHp":{"itens":[504],"abaixoDe":50,"auto":false}}}""")
    private fun suelto(id: Int, cantidad: Int) = EnMochila(++n, id, 0, cantidad, 0L, 0)

    /** Un Espadachín de nivel 50, como los que no usaban su habilidad: la app lo tiene por acompañante en [donde]. */
    private fun espada(donde: String = "orcsdun02", lleva: List<EnMochila> = listOf(suelto(504, 90)), zeny: Long = 60_000, sp: Long = 40): Acompanante {
        val suyos = Atributos(43, 1, 20, 35, 35, 1)
        val puesto = listOf(p(15011, 16, 5), p(2560, 4, 5), p(2458, 64, 5), p(5583, 256, 5), p(13424, 2, 5))
        val l = Luchador.armar(50, suyos, 1767, emptyMap(), puesto, d, "Swordman", sumarEquipo = true, nivelClase = 38)
        return Acompanante(1).apply {
            nombre = "Espada"; claseId = 1; atributos = suyos; mochila = puesto + lleva; config = config(5)
            skills = listOf(SkillDelBot(5, "SM_BASH", "Golpe Fulminante", 10, true), SkillDelBot(2, "SM_SWORD", "", 10, false), SkillDelBot(4, "SM_RECOVERY", "", 10, false))
            mapOf("Nivel base" to 50L, "Nivel de clase" to 38L, "HP máximo" to 1767L, "SP máximo" to 181L, "SP" to sp, "Zeny" to zeny, "Peso" to 5_000L, "Peso máximo" to 40_000L,
                "ATK" to (l.atkStatus + l.atkArma).toLong(), "ATK arma" to l.atkRefino.toLong(), "HIT" to l.hit.toLong(), "FLEE" to l.flee.toLong(), "ASPD" to l.amotionMs.toLong(),
                "DEF" to l.defEquipo.toLong(), "DEF VIT" to l.defVit.toLong()).forEach { (k, v) -> aplicar(Evento.Parametro(k, v)) }
            paso = Paso.CAZANDO; botLigado = true; mapa = donde
            Acompanantes.lista += this
        }
    }
    private fun sesion() = Sesion(sinRed, TablaDeTamanos.delRecurso()) {}.apply { poner("paso", Paso.CAZANDO); poner("conectada", true); poner("conexion", 1) }
    @Suppress("UNCHECKED_CAST") private fun cazaCon(a: Acompanante) = Caza(AlmacenesEnArchivos(tmp.root), LadoDeMentira()).also { c ->
        (c.leer("companeros") as MutableList<Any>).add(Class.forName("roidle.app.Caza\$Companero").declaredConstructors.first { it.parameterCount == 4 }.apply { isAccessible = true }
            .newInstance(a, sesion(), RedOkHttp({ it.run() }, {}, { _, _ -> }, { _, _, _ -> }), Cuenta("u", "c", a.nombre)))
    }
    private fun Any.instancia(c: Caza?) = Class.forName("roidle.app.Caza").declaredFields.first { it.name == "instancia" }.apply { isAccessible = true }.set(null, c)
    private fun registro() = Registro.bitacora(40)

    // ── Lo que se le escribe al Bot ──

    private fun configDe(rol: Rol, vararg skills: SkillDelBot, ataque: HabilidadOfensiva, nivel: Int = 50, clase: Int, yo: Luchador, spMax: Int): JSONObject {
        val perfil = PerfilDeCombate("Uno", clase, nivel, yo.atributos, yo.hpMax, yo.armaTipo, skills.associate { it.id to it.nivel }, delJuego = skills.associateBy { it.id },
            apoyosDelJuego = skills.filter { it.suporte.isNotBlank() }.associate { it.id to (it.suporte to it.alGrupo) }, ataquesDelJuego = setOf(ataque.id))
        return Autopiloto.configDeRol(config(ataque.id), perfil, yo, listOf(ataque), spMax, "orcsdun02", rol, false, false, spActual = spMax).first
    }
    private fun JSONObject.listas() = getJSONObject("skills").getJSONObject("porMonstro").let { m -> m.keys().asSequence().associateWith { m.getJSONObject(it).getJSONArray("lista").length() } }

    @Test fun `al Bot le va su habilidad contra todos y la reserva para el buff que mantiene`() {
        val suyos = Atributos(1, 32, 15, 10, 54, 22)
        val yo = Luchador.armar(50, suyos, 1387, emptyMap(), listOf(p(1748, 34, 5), p(1755, 32768, cantidad = 581)), d, "Archer", sumarEquipo = true, nivelClase = 38)
        val doble = d.habilidad(46, 10, "Disparo Doble")!!
        val concentrar = SkillDelBot(45, "AC_CONCENTRATION", "Mejorar Concentración", 10, false, suporte = "buff", sp = 70)
        val pega = configDe(Rol.DISTANCIA, SkillDelBot(46, "AC_DOUBLE", "Disparo Doble", 10, true, sp = 12), concentrar, ataque = doble, clase = 3, yo = yo, spMax = 155)
        assertEquals("skills-e-basico", EditarConfig.modo(pega))
        assertEquals(3, pega.listas().size); assertTrue("${pega.listas()}", pega.listas().values.all { it > 0 })
        // Mejorar Concentración cuesta 70 de sus 155: por debajo de la mitad, el Bot pega normal y junta para el buff.
        assertEquals("$pega", 50, EditarConfig.guardarSpDe(pega))
        // Quien apoya y también pega: su SP es para curar, así que ataca solo donde lo paga lo que recupera, y la app no le toca la reserva.
        val apoya = configDe(Rol.APOYO_ATAQUE, SkillDelBot(46, "AC_DOUBLE", "Disparo Doble", 10, true, sp = 12), concentrar, ataque = doble, clase = 3, yo = yo, spMax = 155)
        assertTrue("${apoya.listas()}", apoya.listas().values.any { it == 0 }); assertEquals(0, EditarConfig.guardarSpDe(apoya))
    }

    @Test fun `todo ataque que gasta algo de la mochila sigue donde lo paga el SP que recupera`() {
        @Suppress("UNCHECKED_CAST") val gastan = Registro.leer("GASTAN") as Map<Int, Set<Int>>
        val ataques = gastan.keys.filter { d.habilidad(it, 5, "") != null }
        assertTrue(ataques.isNotEmpty())
        assertEquals(emptyList<Int>(), ataques.filter { it !in ReglasHabilidades.gastanAlgoMas })
    }

    // ── La cuenta, la tienda y los viajes ──

    @Test fun `hace la cuenta de cada uno en su mapa, la dice una vez y va en el informe`() {
        val a = espada(lleva = listOf(suelto(504, 90), suelto(9000111, 312)))
        val caza = cazaCon(a)
        caza.llamar("revisarPocionesDeSp")
        val c = Registro.cuentaDeSp("Espada")!!
        assertEquals("Golpe Fulminante", c.habilidad); assertTrue("$c", c.pide > 5 * c.recupera); assertEquals(505, c.compra!!.id)
        assertEquals(Pociones.spQueDa(505, a.luchador(d)!!), c.compra!!.spCada)
        assertTrue(registro(), "[Espada] SP en ${d.mapas["orcsdun02"]!!.nombre}: usar siempre Golpe Fulminante gasta ≈ " in registro())
        // Otra vuelta con lo mismo: ni se recalcula ni se repite en el registro.
        caza.llamar("revisarPocionesDeSp")
        assertEquals(1, Regex("SP en ").findAll(registro()).count())
        // En la ciudad sigue la de su mapa: con ella compra.
        a.mapa = "prontera"; caza.llamar("revisarPocionesDeSp"); assertEquals(c, Registro.cuentaDeSp("Espada"))
        // Quien apoya no lleva cuenta: compra para curar, como siempre.
        a.mapa = "orcsdun02"; a.rol = DecisorDeRoles.Asignacion(Rol.APOYO, "")
        caza.llamar("revisarPocionesDeSp"); assertNull(Registro.cuentaDeSp("Espada"))
        a.rol = null; caza.llamar("revisarPocionesDeSp")
        try {
            instancia(caza)
            val linea = Registro.todo().lineSequence().single { it.startsWith("SP · ") }
            assertTrue(linea, linea.startsWith("SP · ${a.quien()}: usar siempre Golpe Fulminante") && linea.endsWith("lleva 312 ${d.objeto(9000111)!!.nombre}"))
        } finally { instancia(null) }
    }

    @Test fun `compra las que se pagan solas y no otra vez en el viaje siguiente`() {
        val a = espada()
        cazaCon(a).llamar("revisarPocionesDeSp")
        val e = Registro.cuentaDeSp("Espada")!!.compra!!
        val tienda = Registro.tiendaDelMandado()!!
        val precio = tienda.items[505]!!
        val compra = Registro.compraDeSp(a, tienda, null, null)!!
        // Un cuarto de sus 60.000 z como mucho, el 30 % de su peso y la mitad de lo que le cabe.
        val cabe = Registro.libreParaPociones(5_000, 40_000, 505) / 2
        assertEquals(minOf(PocionesDeSp.TANDA_MAX, (e.porHora * 1.5 + 0.999).toInt(), 60_000 / 4 / precio, minOf(40_000L * 30 / 100, cabe).toInt() / d.objeto(505)!!.peso), compra.cantidad)
        assertTrue("$compra", compra.cantidad > 100)
        assertTrue(compra.razon, "para usar Golpe Fulminante con más monstruos (sin ellas, su SP le alcanza para el " in compra.razon)
        // En su plan de la tienda van primero, el Bot las toma y queda anotado que fue por ellas.
        val plan = Registro.planDeTiendaAcompanante(a, null)!!
        @Suppress("UNCHECKED_CAST") val lista = plan.leer("comprar") as List<Pair<Int, Int>>
        assertEquals(505, lista.first().first)
        assertTrue("dejando lugar para las de HP: $lista", lista.first().second in 100..compra.cantidad)
        assertTrue("también las de HP: $lista", lista.any { it.first in Pociones.CURA })
        assertTrue(505 in EditarConfig.pocionesDe(plan.leer("configAlVolver") as JSONObject, "pocoesSp").first)
        assertTrue(registro(), "[${a.quien()}] Tienda: comprará hasta ${lista.first().second} — Poción Azul: para usar Golpe Fulminante" in registro())
        // Sale otra vez enseguida (se llenó la mochila): no compra las de hora y media de nuevo, solo las del rato que pasó.
        assertNull(Registro.compraDeSp(a, tienda, null, null))
        Registro.anotarComproSp("Espada", System.currentTimeMillis() - 12 * 60_000L)
        assertEquals((e.porHora * 0.2 + 0.999).toInt().toDouble(), Registro.compraDeSp(a, tienda, null, null)!!.cantidad.toDouble(), 1.0)
        // Con las gratis de la cuenta en la mochila, ninguna.
        (Registro.leer("salioPorSp") as MutableMap<*, *>).clear()
        a.mochila = a.mochila + suelto(9000111, 312)
        assertNull(Registro.compraDeSp(a, tienda, null, null))
    }

    @Test fun `quien apoya compra las de siempre`() {
        val a = espada().apply { rol = DecisorDeRoles.Asignacion(Rol.APOYO, "") }
        val tienda = Registro.tiendaDelMandado()!!
        val compra = Registro.compraDeSp(a, tienda, null, null)!!
        assertTrue(compra.razon, compra.razon.endsWith("SP para curar y dar buffs al grupo"))
        assertTrue("sin ninguna, va por ellas aunque tenga el SP lleno", Registro.necesitaSp(a.apply { aplicar(Evento.Parametro("SP", 181)) }))
    }

    @Test fun `va solo por ellas cuando el viaje se paga`() {
        val a = espada()
        // Recién conectado, sin la cuenta hecha: no va por si acaso (antes iba con el SP al 30 %, que usando la habilidad con todos es lo normal).
        assertFalse(Registro.necesitaSp(a)); assertNull(a.necesitaTienda())
        cazaCon(a).llamar("revisarPocionesDeSp")
        assertTrue(Registro.necesitaSp(a)); assertEquals("necesita pociones de SP", a.necesitaTienda())
        assertTrue("aprovecha el viaje de otro", Registro.leVienenBienDeSp(a))
        // Con SP, con pociones o recién ido, sigue cazando.
        a.aplicar(Evento.Parametro("SP", 120)); assertFalse(Registro.necesitaSp(a)); a.aplicar(Evento.Parametro("SP", 40))
        val antes = a.mochila; a.mochila = antes + suelto(9000111, 100); assertFalse(Registro.necesitaSp(a)); assertFalse(Registro.leVienenBienDeSp(a)); a.mochila = antes
        Registro.anotarComproSp("Espada"); assertFalse(Registro.necesitaSp(a)); assertNull(a.necesitaTienda()); assertFalse(Registro.leVienenBienDeSp(a))
        (Registro.leer("salioPorSp") as MutableMap<*, *>).clear()
        // Con poco zeny, las que podría comprar no pagan el camino.
        a.aplicar(Evento.Parametro("Zeny", 1_500)); assertFalse(Registro.necesitaSp(a))
        // Quien usa una habilidad que el motor no sabe simular sigue con su reserva de siempre, pero no cada 10 min.
        Registro.cuentasDeSp.clear(); Registro.sinCuentaDeSp += "espada"; a.aplicar(Evento.Parametro("Zeny", 60_000))
        assertTrue(Registro.necesitaSp(a)); assertNotNull(Registro.compraDeSp(a, Registro.tiendaDelMandado()!!, null, null))
        Registro.anotarComproSp("Espada", System.currentTimeMillis() - 12 * 60_000L); assertFalse(Registro.necesitaSp(a))
    }
}
