package roidle.app

import org.json.JSONArray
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
import roidle.nucleo.CazaPorSuCuenta
import roidle.nucleo.Cuenta
import roidle.nucleo.EleccionDeMapa
import roidle.nucleo.EnMochila
import roidle.nucleo.EstadoDelPase
import roidle.nucleo.Evento
import roidle.nucleo.Ignorados
import roidle.nucleo.MemoriaDeMapas
import roidle.nucleo.MisionDelPase
import roidle.nucleo.Paso
import roidle.nucleo.PilotoDelPase
import roidle.nucleo.Red
import roidle.nucleo.Sesion
import roidle.nucleo.SkillDelBot
import roidle.nucleo.TablaDeTamanos
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * v1.359 (Angel, 25-dic, con la captura de GrinSluner dejando cinco misiones de su pase en el mismo minuto: «Arregla este error, así entonces no
 * terminará de hacer las misiones del pase si ni siquiera las inicia»): ninguna misión de cazar del Pase de Batalla se deja porque en otro mapa
 * ganaría más. En la vuelta de la caza, para quien juega por su cuenta, para el grupo que lleva y para el grupo del autopiloto.
 */
class ElPaseSeHaceV359Test {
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
    private fun sesion() = Sesion(sinRed, TablaDeTamanos.delRecurso()) {}
    private val d get() = Registro.datos
    private val hilo = Executors.newSingleThreadScheduledExecutor()
    private val marca = "── prueba ${System.nanoTime()} ──"

    @Before fun empieza() { deCero(); Registro.anotar(marca) }
    @After fun termina() { hilo.shutdownNow(); deCero() }
    private fun deCero() {
        Registro.nuevaSesion(); Registro.nombrePersonaje = ""; Registro.clase = null; Registro.atributos = null; Registro.skills = emptyList(); Registro.config = null
        Registro.paso = Paso.DETENIDO; Registro.pase = null; Registro.paseObjetivo = null; Registro.paseTexto = ""
        Acompanantes.lista.clear(); Autopiloto.decisionMapa = null
        // Lo juzgado y lo anotado de los que ignora el bot se guardan entre una prueba y otra (los personajes se llaman igual).
        Ignorados.olvidar(); Autopiloto.ignoradosDecididos.clear(); (Autopiloto.leer("ignoradosAnotados") as MutableMap<*, *>).clear()
    }
    /** Lo que anotó esta prueba. */
    private fun lineas() = Registro.bitacora(400).substringAfterLast(marca).lines()

    private fun Any.campo(n: String) = javaClass.getDeclaredField(n).apply { isAccessible = true }
    private fun Any.poner(n: String, v: Any?) = campo(n).set(this, v)
    private fun Any.leer(n: String): Any? = campo(n).get(this)
    private fun metodo(n: String) = Caza::class.java.declaredMethods.single { it.name == n }.apply { isAccessible = true }
    private fun nueva() = Caza(AlmacenesEnArchivos(tmp.root), LadoDeMentira()).also { it.poner("hilo", hilo) }
    private fun nombre(mob: Int) = d.monstruos.getValue(mob).nombre

    private fun mision(mob: Int, van: Int = 0) = MisionDelPase("m$mob", "Cace 100", mob, 100, van, van >= 100, true, false, true, "")
    private fun pase(vararg m: MisionDelPase) = EstadoDelPase(1, 30, 0, 1000, m.toList(), 0, null, null)

    // GrinSluner (Cazador 93), con los números, lo que lleva puesto y las pociones de sus informes, y un Sacerdote de su nivel.
    private fun p(id: Int, puesto: Long, refino: Int = 0, cantidad: Int = 1) = EnMochila(id % 1000, id, 5, cantidad, puesto, refino)
    private val equipo = listOf(p(18106, 34), p(15031, 16), p(2517, 4), p(2418, 64, 4), p(5124, 256), p(2243, 512), p(2262, 1), p(2610, 8), p(2613, 128),
        p(1772, 0x8000, 0, 5000))
    private val atributos = Atributos(1, 73, 28, 14, 92, 36)
    private val habilidades = listOf(43 to "AC_OWL", 44 to "AC_VULTURE", 45 to "AC_CONCENTRATION", 126 to "HT_BEASTBANE").map { (id, k) -> SkillDelBot(id, k, k, 10, false) } +
        SkillDelBot(46, "AC_DOUBLE", "Disparo Doble", 10, true)
    private val config get() = JSONObject("""{"sobrevivencia":{"pocoesHp":{"itens":[504,503,505],"abaixoDe":50}},"suporte":{"lista":[{"skillId":45,"destino":"eu"}]}}""")
    /** Sus números en el juego, con los buffs del Sacerdote puestos ([puestos]): la caza se los quita para calcularlo solo. */
    private val numeros = mapOf("Nivel base" to 93L, "Nivel de clase" to 50L, "HP máximo" to 6882L, "SP máximo" to 676L, "STR extra" to 15L, "AGI extra" to 27L,
        "VIT extra" to 2L, "INT extra" to 17L, "DEX extra" to 44L, "LUK extra" to 34L, "ATK" to 487L, "ATK arma" to 0L, "HIT" to 271L, "ASPD" to 280L)
        .map { (n, v) -> Evento.Parametro(n, v) }
    private val puestos = Evento.Estados(listOf(3, 9, 10, 12, 15, 19, 20, 21).associateWith { 0 })

    private fun grin() = Acompanante(1).also { a ->
        a.nombre = "GrinSluner"; a.claseId = 11; a.atributos = atributos; a.mochila = equipo; a.skills = habilidades; a.config = config
        a.paso = Paso.CAZANDO; a.independiente = true
        (numeros + puestos).forEach { a.aplicar(it) }
    }
    private fun morde(ranura: Int = 2) = Acompanante(ranura).also { a ->
        a.nombre = "MordeSlime"; a.claseId = 8; a.atributos = Atributos(1, 20, 60, 99, 60, 1); a.soloApoyo = true
        a.skills = listOf(28, 29, 34, 66, 73, 75).map { SkillDelBot(it, "", "$it", if (it == 66 || it == 75) 5 else 10, false, alGrupo = true) }
        a.config = JSONObject().put("suporte", JSONObject().put("lista", JSONArray(listOf(28, 29, 34, 66, 73, 75).map { JSONObject().put("skillId", it).put("destino", "grupo") })))
        a.paso = Paso.CAZANDO; a.independiente = true; a.sigueA = 1
        mapOf("Nivel base" to 93L, "Nivel de clase" to 50L, "HP máximo" to 7000L, "SP máximo" to 1200L).forEach { (n, v) -> a.aplicar(Evento.Parametro(n, v)) }
    }
    /** GrinSluner como la principal (la que lleva el autopiloto), cazando en [mapa]. */
    private fun laPrincipal(mapa: String) {
        numeros.forEach { Registro.aplicar(it) }; Registro.aplicar(puestos)
        Registro.nombrePersonaje = "GrinSluner"; Registro.clase = 11; Registro.atributos = atributos; Registro.mochila = equipo
        Registro.skills = habilidades; Registro.config = config; Registro.mapaActual = mapa; Registro.paso = Paso.CAZANDO
    }

    private fun companero(a: Acompanante) = Class.forName("roidle.app.Caza\$Companero").declaredConstructors.first { it.parameterCount == 4 }.apply { isAccessible = true }
        .newInstance(a, sesion(), RedOkHttp({ it.run() }, {}, { _, _ -> }, { _, _, _ -> }), Cuenta("u${a.ranura}", "c", a.nombre))

    /** Una vuelta de la caza para [c], en su hilo, y, si pidió elegir, hasta que vuelve lo elegido (se elige en otro hilo y se aplica en este). */
    private fun vuelta(caza: Caza, c: Any) {
        hilo.submit { metodo("cazarPorSuCuenta").invoke(caza, c) }.get(60, TimeUnit.SECONDS)
        val hasta = System.currentTimeMillis() + 60_000
        while (c.leer("calculandoObjetivo") == true && System.currentTimeMillis() < hasta) Thread.sleep(5)
        hilo.submit { assertEquals(false, c.leer("calculandoObjetivo")) }.get(60, TimeUnit.SECONDS)
    }
    private fun objetivo(c: Any) = c.leer("objetivo") as CazaPorSuCuenta.Objetivo?

    /** Hace una por una las misiones de [quienes] como la caza: vuelta, 100 de ese monstruo para todos los que lo necesitan, y otra. En qué orden. */
    private fun hacerTodo(caza: Caza, lider: Any, quienes: List<Acompanante>): List<Int> {
        val hechas = ArrayList<Int>()
        while (true) {
            vuelta(caza, lider)
            val o = objetivo(lider) ?: return hechas
            assertEquals(CazaPorSuCuenta.Tipo.PASE, o.tipo)
            hechas += o.mob
            quienes.forEach { a -> a.pase = a.pase?.let { e -> e.copy(misiones = e.misiones.map { if (it.mobId == o.mob) mision(o.mob, 100) else it }) } }
        }
    }

    private val SUCCUBUS = 1370; private val ACIDUS = 1713; private val PINGUICULA = 1995; private val AQUA = 2016; private val DARK = 2015
    private val NEPENTHES = 1988; private val NIGHTMARE = 1379; private val DRACO = 2013; private val WANDERER = 1208

    @Suppress("UNCHECKED_CAST") private fun conectadas(caza: Caza) = caza.leer("companeros") as MutableList<Any>
    @Suppress("UNCHECKED_CAST") private fun dejados(c: Any) = c.leer("objetivosDejados") as MutableMap<Int, Long>

    @Test fun `quien juega por su cuenta hace todas las que puede, aunque en otro mapa gane mucho más`() {
        val caza = nueva()
        val a = grin().apply { pase = pase(mision(AQUA), mision(DARK), mision(DRACO), mision(NEPENTHES), mision(NIGHTMARE), mision(SUCCUBUS)) }
        val c = companero(a); conectadas(caza) += c

        // La v1.358 hacía dos (Dark Pinguicula y Aqua Elemental): Nepenthes y Nightmare Terror dan menos del 40 % de lo que da su mejor mapa, y al
        // Draco no le encontraba un mapa seguro con la flecha que suponía ([roidle.nucleo.Ignorados.juzgar]).
        val orden = hacerTodo(caza, c, listOf(a))
        assertEquals("todas las que tienen un mapa seguro, una vez cada una", listOf(NEPENTHES, NIGHTMARE, DRACO, AQUA, DARK).sorted(), orden.sorted())
        assertEquals("primero la que antes se termina: ${orden.joinToString { nombre(it) }}", listOf(NEPENTHES, AQUA), orden.take(2))
        // A la Succubus no la aguanta solo: al registro una vez, y al terminar dice que esa espera (no que no le quedan misiones).
        assertEquals(listOf("[GrinSluner] Pase: dejo Succubus: ningún mapa de su nivel donde lo cace solo sin riesgo (6 h); sigo con otra cosa."),
            lineas().filter { "ningún mapa" in it }.map { it.substringAfter("  ") })
        assertEquals("Pase: lo que le queda por cazar espera (sin un mapa seguro, o no avanzaba): Succubus.", a.objetivoMotivo)
    }

    @Test fun `con su Sacerdote junta las de los dos y vuelve a probar lo que no podía solo`() {
        val caza = nueva()
        val a = grin().apply { pase = pase(mision(SUCCUBUS), mision(ACIDUS), mision(PINGUICULA), mision(AQUA), mision(DARK), mision(WANDERER)) }
        val b = morde().apply { pase = pase(mision(NEPENTHES), mision(AQUA)) }
        val c = companero(a); conectadas(caza) += c
        vuelta(caza, c)
        assertTrue("solo no aguanta al Wanderer", WANDERER in dejados(c))

        // Llega MordeSlime: se elige otra vez, para las dos y con todas.
        a.lideraGrupo = true; conectadas(caza) += companero(b)
        val orden = hacerTodo(caza, c, listOf(a, b))
        assertEquals("la que termina la misión de las dos va antes que la más rápida de una sola", listOf(AQUA, PINGUICULA), orden.take(2))
        assertTrue("con ella sí: ${orden.joinToString { nombre(it) }}", WANDERER in orden)
        assertEquals("una vez cada una", orden.distinct(), orden)
        assertFalse("ninguna se deja por lo que rinde", lineas().any { "Pase: dejo" in it && "por hora" in it })
    }

    @Test fun `al subir de nivel vuelve a probar lo que dejó`() {
        val caza = nueva()
        val a = grin().apply { pase = pase(mision(SUCCUBUS)) }
        val c = companero(a); conectadas(caza) += c
        vuelta(caza, c)
        assertNull(objetivo(c))
        assertEquals(setOf(SUCCUBUS), dejados(c).keys)
        // Uno que dejó porque no avanzaba y ya no está en su pase: solo queda si nadie lo borra.
        dejados(c)[DRACO] = Long.MAX_VALUE
        vuelta(caza, c)
        assertTrue(DRACO in dejados(c))
        a.aplicar(Evento.Parametro("Nivel base", 94))
        vuelta(caza, c)
        assertEquals("los volvió a mirar", setOf(SUCCUBUS), dejados(c).keys)
        assertEquals("al registro, solo si cambian", 1, lineas().count { "ningún mapa" in it })
    }

    @Test fun `al cambiar quién va con ella también, aunque sea del mismo nivel`() {
        val caza = nueva()
        val a = grin().apply { pase = pase(mision(SUCCUBUS)); lideraGrupo = true }
        val c = companero(a); conectadas(caza).addAll(listOf(c, companero(morde(2))))
        vuelta(caza, c)
        dejados(c)[DRACO] = Long.MAX_VALUE
        vuelta(caza, c)
        assertTrue(DRACO in dejados(c))
        // MordeSlime se va y en su lugar entra otro Sacerdote de su nivel.
        conectadas(caza).removeAt(1); conectadas(caza) += companero(morde(3))
        vuelta(caza, c)
        assertEquals("los volvió a mirar", setOf(SUCCUBUS), dejados(c).keys)
        assertEquals("su grupo es otro: lo dice otra vez", 2, lineas().count { "donde su grupo lo cace sin riesgo (6 h)" in it })
    }

    @Test fun `si el mapa de la que hace deja de ser seguro, la deja y lo dice una vez`() {
        val caza = nueva()
        val a = grin().apply { pase = pase(mision(DRACO)) }
        val c = companero(a); conectadas(caza) += c
        vuelta(caza, c)
        assertEquals(DRACO, objetivo(c)?.mob)
        assertEquals("a quién más mata ahí", 1, lineas().count { "el bot también mata a Aqua Elemental y Dark Pinguicula (" in it })
        // Se quitó lo que le daba la vida: a los 15 min se vuelve a mirar.
        a.aplicar(Evento.Parametro("HP máximo", 900)); c.poner("objetivoEn", 0L)
        vuelta(caza, c)
        assertNull(objetivo(c))
        assertEquals(listOf("[GrinSluner] Pase: dejo Draco: ningún mapa de su nivel donde lo cace solo sin riesgo (6 h); sigo con otra cosa."),
            lineas().filter { "dejo" in it }.map { it.substringAfter("  ") })
    }

    @Test fun `el grupo del autopiloto tampoco las deja por lo que rinden`() {
        val caza = nueva(); val s = sesion()
        laPrincipal("gon_dun01")
        // El mapa del autopiloto da varias veces más que el de cualquiera de estas.
        Autopiloto.decisionMapa = EleccionDeMapa.Decision("gon_dun01", false, "",
            listOf(EleccionDeMapa.Opcion("gon_dun01", 1.0, MemoriaDeMapas.Creencia(1.0, 0.0, 9), 0, 0.0)))
        fun pasear() { metodo("pasear").invoke(caza, s) }
        fun hace(mob: Int) { Registro.pase = Registro.pase!!.let { e -> e.copy(misiones = e.misiones.map { if (it.mobId == mob) mision(mob, 100) else it }) } }
        @Suppress("UNCHECKED_CAST") fun esperan() = caza.leer("paseDescartados") as MutableMap<Int, Any>
        fun minutos(mob: Int) = ((esperan().getValue(mob).leer("hasta") as Long) - System.currentTimeMillis()) / 60_000.0

        Registro.pase = pase(mision(DARK), mision(NEPENTHES), mision(NIGHTMARE), mision(SUCCUBUS))
        val orden = ArrayList<Int>()
        repeat(2) {
            pasear()
            assertNotNull(Registro.paseTexto, Registro.paseObjetivo)
            val mob = Registro.paseObjetivo!!
            orden += mob
            pasear()
            assertEquals("sigue con ella hasta terminarla", mob, Registro.paseObjetivo)
            hace(mob)
        }
        assertEquals("primero la que antes se termina", listOf(NEPENTHES, NIGHTMARE), orden)
        assertFalse(lineas().any { "lo dejo 1 h" in it })

        // La Succubus, sin un mapa seguro, se vuelve a mirar en 15 min (puede que faltara el Sacerdote), y al registro va una vez.
        assertEquals(15.0, minutos(SUCCUBUS), 0.5)
        pasear()
        assertEquals(DARK, Registro.paseObjetivo)
        // Sin que avance en 20 min en su mapa, 6 h; hasta la v1.358, hasta subir de nivel.
        Registro.mapaActual = (caza.leer("paseMapa") as PilotoDelPase.Mapa).mapa
        caza.poner("paseSinAvanceMs", 21 * 60_000L)
        pasear()
        assertEquals(6 * 60.0, minutos(DARK), 0.5)
        pasear()
        assertNull("no le queda ninguna que pueda cazar ahora", Registro.paseObjetivo)
        assertTrue(Registro.paseTexto, Registro.paseTexto.startsWith("Las misiones de cazar del pase que quedan esperan ("))
        // Pasado ese tiempo se vuelven a probar.
        val espera = esperan().getValue(DARK).javaClass.declaredConstructors.first { it.parameterCount == 2 }.apply { isAccessible = true }
        listOf(DARK, SUCCUBUS).forEach { esperan()[it] = espera.newInstance("", System.currentTimeMillis() - 1) }
        pasear()
        assertEquals(DARK, Registro.paseObjetivo)
        assertEquals(1, lineas().count { "Pase: Succubus: ningún mapa abierto para nivel 93 donde lo caces sin riesgo; sigo con otra misión." in it })
        assertEquals("a quién más mata el bot donde la caza", 1, lineas().count { "Ignorados en Raíz de Yggdrasil (1): el bot también mata a Aqua Elemental (" in it })
    }
}
