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
import roidle.nucleo.AlbumDeCartas
import roidle.nucleo.Atributos
import roidle.nucleo.CartasDeArma
import roidle.nucleo.CartasDeBuild
import roidle.nucleo.CazaPorSuCuenta
import roidle.nucleo.ConjuntosMedidos
import roidle.nucleo.Cuenta
import roidle.nucleo.EnMochila
import roidle.nucleo.EstadoBot
import roidle.nucleo.EstadoDeGrupo
import roidle.nucleo.Evento
import roidle.nucleo.Luchador
import roidle.nucleo.MedidorDeCombate
import roidle.nucleo.MiembroDeGrupo
import roidle.nucleo.Paso
import roidle.nucleo.PesosDeRunas
import roidle.nucleo.PilotoDeCartas
import roidle.nucleo.PilotoDelPase
import roidle.nucleo.Red
import roidle.nucleo.Sesion
import roidle.nucleo.SkillDelBot
import roidle.nucleo.TablaDeTamanos
import roidle.nucleo.TusGrupos
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService

/**
 * v1.384 (Angel, 26-dic: «Para que busquen de acuerdo a la build [que] se selecciono a cada personaje»): «Farmear cartas» busca primero las de la build
 * que se le eligió a cada uno, para su equipo, y después las del Álbum. Aquí, en la app: Escudo (Espadachín) lleva el grupo; Arco (Arquero) y Vara
 * (Mago), con él o por su cuenta.
 */
class CartasDeSuBuildV384Test {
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

    private val MAPA = "moc_fild03"
    private val d get() = Registro.datos

    private fun Any.campo(n: String) = javaClass.getDeclaredField(n).apply { isAccessible = true }
    private fun Any.leer(n: String): Any? = campo(n).get(this)
    private fun Any.poner(n: String, v: Any?) = campo(n).set(this, v)
    private fun Any.llamar(n: String, vararg a: Any?): Any? = javaClass.declaredMethods.single { it.name == n && it.parameterCount == a.size }.apply { isAccessible = true }.invoke(this, *a)
    private fun registro() = Registro.bitacora(80)

    private lateinit var hilo: ScheduledExecutorService
    private val fuera = Autopiloto.fueraDeLaBuild; private val progresion = Autopiloto.progresionEquipo
    @Before fun antes() { deCero(); Autopiloto.fueraDeLaBuild = false; Autopiloto.progresionEquipo = true; hilo = Executors.newSingleThreadScheduledExecutor() }
    @After fun despues() { hilo.shutdownNow(); deCero(); Autopiloto.fueraDeLaBuild = fuera; Autopiloto.progresionEquipo = progresion }
    private fun deCero() {
        do (Autopiloto.leer("hilo") as ExecutorService).submit {}.get() while (Autopiloto.calculando)
        Autopiloto.ultimoError = ""
        PesosDeRunas.olvidar(); ConjuntosMedidos.olvidar(); Autopiloto.memoria.olvidarMuertes()
        Preferencias.poner("apagadasCache", null); Registro.cartasDeBuild.clear(); Registro.cartasDeArma.clear(); Registro.cartasQueEsperan.clear(); Registro.albumPrincipal = null
        FarmeoDeEquipo.salida = null; FarmeoDeEquipo.enElMapa = false; FarmeoDeEquipo.zonasDelPase = null; FarmeoDeEquipo.paseEnElMapa = false
        FarmeoDeEquipo.junta = null; FarmeoDeEquipo.comoCazan = ""; FarmeoDeEquipo.texto = ""; FarmeoDeEquipo.olvidarZonas()
        listOf("Arco", "Vara").forEach { FarmeoDeEquipo.restaurado(it) }
        Preferencias.botinComunCache = true; Preferencias.expRepartidaCache = true; Preferencias.porSuCuentaCache = false
        Registro.nombrePersonaje = ""; Registro.config = null; Registro.mapaActual = ""; Registro.paso = Paso.DETENIDO; Registro.paseObjetivo = null; Registro.paseTexto = ""
        Registro.objetivoDeCarta = false; Registro.grupoMiembro = false; Registro.botin.vaciar(); Registro.piloto.cola.clear()
        Registro.misiones = null; Registro.grupo = null; Registro.mochila = emptyList(); Registro.skills = emptyList(); Registro.atributos = null; Registro.clase = null
        Registro.bot = null; Registro.medidor = MedidorDeCombate()
        (Registro.leer("parametros") as MutableMap<*, *>).clear(); (Registro.leer("lineas") as MutableCollection<*>).clear()
        Acompanantes.lista.clear(); Credenciales.poner("lugaresLeidos", null)
        with(Autopiloto) { modo = Autopiloto.Modo.AUTO; build = null; acciones = emptyList(); decisionMapa = null; estadoMapa = null; calculadoEn = 0L; roles = emptyMap()
            planesEquipo = emptyMap(); ultimoCambioDeMapa = 0L; cambioAMano = false; mapaFijado = null; formasDeCazar = null }
        Autopiloto.cambioComoCazan()
    }

    // ── El grupo ──

    private val PORING = 4001; private val MATYR = 4097; private val RAYDRIC = 4133; private val TRABAJADOR = 4092; private val PECO = 4031; private val SAUCE = 4052
    private val SANDALIAS_1 = 2402; private val CAPUCHA_1 = 2502; private val ALABARDA_1 = 1463

    private var n = 0
    private fun p(id: Int, donde: Long, refino: Int = 0, cantidad: Int = 1, vararg cartas: Int) = EnMochila(++n, id, 5, cantidad, donde, refino, cartas.toList())
    private fun carta(id: Int, cantidad: Int = 1) = EnMochila(++n, id, 6, cantidad, 0L, 0)
    private fun build(id: String) = d.builds.first { it.id == id }
    private fun numeros(nivel: Int, suyos: Atributos, hp: Int, sp: Int, mochila: List<EnMochila>, clase: String): Map<String, Long> {
        val l = Luchador.armar(nivel, suyos, hp, emptyMap(), mochila, d, clase, sumarEquipo = true, nivelClase = 50)
        val mas = listOf(l.atributos.str - suyos.str, l.atributos.agi - suyos.agi, l.atributos.vit - suyos.vit, l.atributos.int - suyos.int, l.atributos.dex - suyos.dex, l.atributos.luk - suyos.luk)
        return Atributos.NOMBRES.zip(mas).associate { (n, v) -> "$n extra" to v.toLong() } + mapOf("Nivel base" to nivel.toLong(), "Nivel de clase" to 50L,
            "HP máximo" to l.hpMax.toLong(), "SP máximo" to sp.toLong(), "Zeny" to 50_000L, "ATK" to (l.atkStatus + l.atkArma).toLong(), "ATK arma" to l.atkRefino.toLong(),
            "HIT" to l.hit.toLong(), "FLEE" to l.flee.toLong(), "ASPD" to l.amotionMs.toLong(), "DEF" to l.defEquipo.toLong(), "DEF VIT" to l.defVit.toLong())
    }
    private fun config(ataque: Int) = JSONObject("""{"cacar":true,"modoNoGrupo":"seguir","coleta":{"ligada":true,"raio":20,"ignorar":[]},
        "skills":{"geral":[{"skillId":$ataque,"nivel":"aprendido"}]},"sobrevivencia":{"pocoesHp":{"itens":[503],"abaixoDe":50,"auto":false}}}""")
    /** El Álbum de una cuenta: las [comunes] que existen, con [registradas] ya puestas. */
    private fun album(comunes: Collection<Int> = listOf(PORING), registradas: Collection<Int> = emptyList()) = AlbumDeCartas().apply {
        recibir(JSONObject().put("v", 1).put("tipo", "oi").put("catalogo", "1").put("registradas", JSONArray(registradas.toList())).toString())
        recibir(JSONObject().put("v", 1).put("tipo", "catalogo").put("versao", "1").put("de", 1).put("parte", 1).put("cartas", JSONArray(comunes.map {
            JSONObject().put("id", it).put("nome", "Carta $it").put("raridade", "comum") })).toString())
        recibir(JSONObject().put("v", 1).put("tipo", "estado").put("catalogo", "1").put("registradas", JSONArray(registradas.toList())).toString())
        check(conEstado && catalogo.size == comunes.size)
    }
    private fun acompanante(ranura: Int, quien: String, clase: Int, claseEq: String, a: Atributos, hp: Int, sp: Int, puesto: List<EnMochila>, suBuild: String, ataque: SkillDelBot) = Acompanante(ranura).apply {
        nombre = quien; claseId = clase; atributos = a; mochila = puesto; build = build(suBuild); skills = listOf(ataque); config = config(ataque.id)
        for ((k, v) in numeros(50, a, hp, sp, puesto, claseEq)) aplicar(Evento.Parametro(k, v))
        paso = Paso.CAZANDO; botLigado = true; mapa = MAPA; album = album(); conectadoDesde = System.currentTimeMillis()
    }
    /** Nivel 50: Escudo con su Alabarda [1]; Arco con sus Sandalias [1]; Vara, sin ninguna pieza con ranura. */
    private fun elGrupo(): List<Acompanante> {
        val suyos = Atributos(60, 1, 40, 1, 40, 1)
        Registro.nombrePersonaje = "Escudo"; Registro.clase = 1; Registro.atributos = suyos; Registro.config = config(5)
        Registro.mochila = listOf(p(ALABARDA_1, 34, 7), p(15010, 16, 5), p(2560, 4, 5), p(2457, 64, 5), p(5583, 256, 5))
        Registro.skills = listOf(SkillDelBot(5, "", "Golpe Fulminante", 10, true)); Registro.albumPrincipal = album(); Registro.conectadoDesde = System.currentTimeMillis()
        Autopiloto.build = build("cavaleiro-lanca"); Registro.bot = EstadoBot.leer("""{"tipo":"resposta","ok":true,"ligado":true}""")!!
        for ((k, v) in numeros(50, suyos, 2500, 150, Registro.mochila, "Swordman")) Registro.aplicar(Evento.Parametro(k, v))
        Registro.paso = Paso.CAZANDO; Registro.mapaActual = MAPA
        val todos = listOf(
            acompanante(1, "Arco", 3, "Archer", Atributos(1, 40, 9, 4, 70, 1), 1300, 160, listOf(p(1747, 34, 7), p(15010, 16, 5), p(2560, 4, 5), p(SANDALIAS_1, 64, 5), p(5583, 256, 5),
                p(1750, 32768, cantidad = 3000)), "cacador-dex", SkillDelBot(46, "AC_DOUBLE", "Disparo Doble", 10, true)),
            acompanante(2, "Vara", 2, "Mage", Atributos(1, 1, 10, 70, 40, 1), 1100, 600, listOf(p(1650, 2, 7), p(2101, 32), p(15010, 16, 5), p(2560, 4, 5), p(2457, 64, 5), p(5583, 256, 5)),
                "bruxo-aoe", SkillDelBot(19, "MG_FIREBOLT", "Lanzas de Fuego", 10, true)))
        Acompanantes.lista += todos
        Registro.grupo = EstadoDeGrupo(true, true, listOf(MiembroDeGrupo("Escudo", MAPA, true, true, true, true, 1, 50)) +
            todos.mapIndexed { i, a -> MiembroDeGrupo(a.nombre, MAPA, true, true, false, false, i + 2L, 50) }, 1, 1)
        return todos
    }

    private fun sesion() = Sesion(sinRed, TablaDeTamanos.delRecurso()) {}.apply { poner("paso", Paso.CAZANDO); poner("conectada", true); poner("conexion", 1) }
    private fun companero(a: Acompanante): Any =
        Class.forName("roidle.app.Caza\$Companero").declaredConstructors.first { it.parameterCount == 4 }.apply { isAccessible = true }
            .newInstance(a, sesion(), RedOkHttp({ it.run() }, {}, { _, _ -> }, { _, _, _ -> }), Cuenta("u", "c", a.nombre))
    /** La app con los tres cazando y «Farmear cartas» encendido (el pase y «Farmear el equipo», apagados). */
    @Suppress("UNCHECKED_CAST") private fun cazando(): Pair<Caza, List<Any>> {
        val caza = Caza(AlmacenesEnArchivos(tmp.root), LadoDeMentira())
        listOf("Escudo", "Arco", "Vara").forEachIndexed { i, quien -> Credenciales.guardarCuenta(caza, i, Cuenta("u$i", "c", quien)) }
        Preferencias.guardarReparto(caza, TusGrupos.Reparto(listOf(1, 1, 1, TusGrupos.APAGADA, TusGrupos.APAGADA, TusGrupos.APAGADA)))
        val comps = elGrupo().map { companero(it) }
        caza.poner("hilo", hilo); caza.poner("sesion", sesion()); (caza.leer("companeros") as MutableList<Any>).addAll(comps); caza.poner("nombrePrincipal", "Escudo")
        Preferencias.guardarPaseActivo(caza, false); Preferencias.guardarFarmearEquipo(caza, false); Preferencias.guardarFarmearCartas(caza, true)
        return caza to comps
    }
    /** Lo que corre aparte y vuelve al hilo de las sesiones, hasta que termina. */
    private fun Caza.esperar() { repeat(3) { (leer("calculoPropio") as ExecutorService).submit {}.get(); hilo.submit {}.get() } }
    private fun Caza.enSuHilo(f: () -> Unit) { hilo.submit(f).get(); esperar() }

    private fun Caza.mirar() = enSuHilo { llamar("revisarCartasDeBuild") }
    private fun Caza.elegir() = enSuHilo { llamar("pasear", leer("sesion")) }
    /** El grupo llega al mapa de la carta (mientras viaja, no se vuelve a elegir nada). */
    private fun Caza.llegan() { Registro.mapaActual = (leer("cartaActual") as Pair<*, *>).let { (it.second as PilotoDelPase.Mapa).mapa }; poner("sesion", sesion()) }
    private fun busca(quien: String) = Registro.cartasDeBuild[quien.lowercase()]?.buscar?.keys
    private fun de(quien: String) = Acompanantes.lista.first { it.nombre == quien }
    /** La carta que busca el grupo de Escudo. */
    private fun Caza.carta() = (leer("cartaActual") as Pair<*, *>?)?.let { (it.first as PilotoDeCartas.Objetivo).carta }
    private fun Any.suObjetivo() = leer("objetivo") as CazaPorSuCuenta.Objetivo?
    /** Todas las que nombra alguna build, menos la Poring. */
    private fun lasDeLasBuilds() = d.builds.flatMap { b -> b.equipoCompleto.flatMap { f -> f.cartas.map { it.item } } }.distinct().minus(PORING).map { carta(it, 4) }

    // ── Con el grupo ──

    @Test fun `el grupo espera a saber las de la build de cada uno y busca primero esas, no las del Album`() {
        val (caza, _) = cazando()
        // Recién conectados: todavía no se sabe qué busca cada uno. No se va por una del Álbum (la Poring, que les falta a los tres) para cambiar enseguida.
        caza.elegir()
        assertEquals("Mirando qué cartas de su build le faltan a cada uno…", Registro.paseTexto)
        assertNull(Registro.paseObjetivo); assertNull(caza.carta())
        // Al saberlo, se elige ya: la que más les sirve de las que piden sus builds.
        caza.mirar()
        assertEquals(PECO, caza.carta()); assertEquals(1019, Registro.paseObjetivo); assertTrue(Registro.objetivoDeCarta)
        assertEquals(setOf(PECO, RAYDRIC), busca("Escudo")); assertEquals(setOf(MATYR, PECO, RAYDRIC), busca("Arco"))
        assertTrue(Registro.paseTexto, Registro.paseTexto.startsWith("Carta Peco Peco de Peco Peco en ") &&
            Registro.paseTexto.endsWith(" · la necesitan: Escudo (la guarda para Cota de malla [1]), Arco (la guarda para Abrigo [1])"))
        // Las que irían antes y todavía no se pueden, con su motivo, una sola vez en el registro.
        val esperan = Registro.cartasQueEsperan[""]!!
        assertTrue(esperan, esperan.startsWith("De su build, todavía no: Carta Matyr (Arco, Vara): ") &&
            "Carta Raydric (Escudo, Arco, Vara): los mapas de su monstruo no abren todavía al nivel 50" in esperan)
        caza.llegan(); caza.poner("cartaEvaluadaEn", 0L); caza.elegir()
        assertEquals(1, Regex("Cartas: de su build, todavía no: ").findAll(registro()).count())
        assertEquals(1, Regex("Cartas: farmeo Carta Peco Peco de Peco Peco ").findAll(registro()).count())
    }

    @Test fun `si el calculo no llega, a los 2 minutos sigue sin el`() {
        val (caza, _) = cazando()
        caza.elegir(); assertNull(caza.carta())
        caza.poner("esperaCartasDesde", System.currentTimeMillis() - 121_000L)
        caza.elegir(); assertEquals(PORING, caza.carta())
    }

    @Test fun `con lo de sus builds, las del Album`() {
        val (caza, _) = cazando()
        // Los tres ya guardan las que pide su build: les falta la Poring del Álbum.
        val todas = lasDeLasBuilds()
        Registro.mochila += todas; Acompanantes.lista.forEach { it.mochila += todas }
        caza.mirar(); caza.elegir()
        for (quien in listOf("Escudo", "Arco", "Vara")) assertEquals(quien, emptySet<Int>(), busca(quien))
        assertEquals("ya tiene todas las que pide su build", Registro.textoDeSusCartas("Arco", de("Arco").mochila))
        assertEquals(PORING, caza.carta())
        assertTrue(Registro.paseTexto, Registro.paseTexto.endsWith(" · la necesitan para su Álbum: Escudo, Arco, Vara"))
        assertTrue(Registro.cartasQueEsperan.isEmpty())
    }

    @Test fun `a quien se le apagan no cuentan las suyas, y con todo apagado no queda nada`() {
        val (caza, _) = cazando()
        caza.mirar(); assertEquals(PECO, caza.carta()); caza.llegan()
        caza.enSuHilo { Preferencias.guardarDeCadaUno(caza, "Escudo", "cartas", false); caza.llamar("aplicarDeCadaUno", "Escudo", "cartas", false) }
        assertNull(busca("Escudo")); assertNull(Registro.textoDeSusCartas("Escudo", Registro.mochila))
        // Sin él, la que más les sirve a los otros dos.
        assertEquals(SAUCE, caza.carta())
        assertTrue(Registro.paseTexto, Registro.paseTexto.endsWith(" · la necesitan: Vara (la guarda para Lazo [1])"))
        assertTrue(registro(), "Escudo: «Farmear cartas: build y álbum» apagado en su ficha." in registro())
        // Apagadas en Ajustes: nada que buscar ni que esperar.
        assertFalse(Registro.cartasQueEsperan.isEmpty())
        caza.enSuHilo { Preferencias.guardarFarmearCartas(caza, false); caza.llamar("aplicarCartas", caza.leer("sesion")) }
        assertTrue(Registro.cartasDeBuild.isEmpty()); assertTrue(Registro.cartasQueEsperan.isEmpty()); assertNull(Registro.paseObjetivo)
    }

    // ── La build que se le eligió a cada uno ──

    @Test fun `con otra build, cada uno busca las de la nueva`() {
        val (caza, _) = cazando()
        caza.mirar(); caza.llegan()
        val antes = busca("Arco")!!
        de("Arco").build = build("bardo-bragi")
        caza.mirar()
        val ahora = busca("Arco")!!
        assertEquals("ninguna de las de antes, ni la que se estaba cazando", CartasDeBuild.elegir(build("bardo-bragi"), 50, "Archer", de("Arco").mochila, d, armaPorCambiar = true).buscar.keys, ahora)
        assertTrue("$antes → $ahora", ahora != antes && ahora.isNotEmpty())
        assertTrue(registro(), Regex("\\[Arco\\] Cartas: de su build, ").findAll(registro()).count() == 2)
        // El grupo la elige otra vez con lo que pide ahora.
        assertTrue(Registro.paseTexto, "Arco (la guarda para Abrigo [1])" !in Registro.paseTexto)
        // Sin build elegida, solo las del Álbum.
        de("Arco").build = null
        caza.mirar(); assertNull(busca("Arco"))
    }

    @Test fun `se calcula otra vez cuando cambia lo que lleva, no con cada flecha`() {
        val (caza, _) = cazando()
        caza.mirar()
        val arco = de("Arco")
        fun cuando() = (caza.leer("cartasDeBuildCon") as Map<*, *>)["arco"]
        val antes = cuando()
        arco.mochila = arco.mochila.map { if (it.puesto == 32768L) it.copy(cantidad = it.cantidad - 50) else it }
        caza.mirar(); assertTrue("la munición baja con cada tiro", antes === cuando())
        // Le cae la Matyr: deja de buscarla enseguida, y con la cuenta siguiente también.
        assertTrue(MATYR in Registro.cartasParaSuEquipo("Arco", arco.mochila))
        arco.mochila += carta(MATYR)
        assertFalse(MATYR in Registro.cartasParaSuEquipo("Arco", arco.mochila))
        caza.mirar(); assertFalse(antes === cuando()); assertFalse(MATYR in busca("Arco")!!)
    }

    @Test fun `la del arma, si se queda con la que lleva, y la que elige el motor`() {
        val (caza, _) = cazando()
        caza.mirar(); caza.llegan()
        // Escudo lleva una Alabarda [1]: mientras no se sabe si le van a cambiar el arma, su carta espera.
        assertFalse(TRABAJADOR in busca("Escudo")!!)
        assertTrue(Registro.textoDeSusCartas("Escudo", Registro.mochila)!!.contains("no busca Carta Hidra, Carta Esqueleto trabajador, Carta Minorous: hasta que lleve un arma con ranura libre y que no vaya a cambiar"))
        // Con «Comprar y refinar equipo» apagado para él, nadie se la cambia: va con las primeras.
        Preferencias.guardarDeCadaUno(caza, "Escudo", "equipo", false)
        caza.mirar()
        assertEquals(CartasDeBuild.Etapa.YA, Registro.cartasDeBuild["escudo"]!!.buscar[TRABAJADOR]?.etapa)
        // La que el motor elige para el arma de Vara va con las primeras, y al saberlo se elige otra vez sin esperar los 15 min.
        assertEquals(PECO, caza.carta())
        val delMotor = CartasDeArma.Eleccion(1650, emptyList(), 1, listOf(CartasDeArma.Opcion(PORING, 5.0)), setOf(PORING))
        caza.enSuHilo { caza.llamar("aplicarCartasDeArma", "vara", "Vara", sesion(), emptyList<Any?>(), delMotor) }
        assertEquals(PORING, caza.carta())
        assertTrue(Registro.paseTexto, " · la necesitan: Escudo (su Álbum), Arco (su Álbum), Vara (su arma, " in Registro.paseTexto)
    }

    // ── Por su cuenta ──

    @Test fun `quien caza por su cuenta busca las de su build, y al cambiarsela lo dice`() {
        val (caza, comps) = cazando()
        val vara = de("Vara").apply { independiente = true }
        val c = comps[1]
        fun mirarLoSuyo() = caza.enSuHilo { caza.llamar("cazarSuObjetivo", c, MAPA, System.currentTimeMillis()) }
        // Todavía sin saber qué busca: no sale por una del Álbum.
        mirarLoSuyo(); assertNull(c.suObjetivo())
        caza.mirar(); mirarLoSuyo()
        assertEquals(SAUCE, c.suObjetivo()!!.carta)
        assertTrue(registro(), Regex("\\[Vara\\] Cartas: busca Carta Sauce anciano de .* \\(una cada [\\d.]+ h; la guarda para Lazo \\[1\\]\\) \\(por su cuenta\\)\\.").containsMatchIn(registro()))
        assertTrue(Registro.cartasQueEsperan["Vara"]!!, "Carta Raydric: los mapas de su monstruo no abren todavía al nivel 50" in Registro.cartasQueEsperan["Vara"]!!)
        // Sin esa build, la deja diciendo por qué y sigue con la del Álbum.
        vara.build = null
        caza.mirar(); mirarLoSuyo()
        assertTrue(registro(), "[Vara] Cartas: dejo Elder Willow: ya no busca Carta Sauce anciano (cambió su build o su equipo)." in registro())
        assertEquals(PORING, c.suObjetivo()!!.carta)
        // Le cae: ya la tiene.
        vara.mochila += carta(PORING)
        mirarLoSuyo()
        assertTrue(registro(), "[Vara] Cartas: dejo Poring: ya tiene Carta Poring." in registro())
        assertNull(c.suObjetivo())
    }

    @Test fun `llevando otro grupo, las de las builds de los suyos`() {
        val (caza, comps) = cazando()
        de("Arco").apply { independiente = true; lideraGrupo = true; numeroDeGrupo = 2 }; de("Vara").apply { independiente = true; sigueA = 1; numeroDeGrupo = 2 }
        val c = comps[0]; c.poner("firmaDeSuObjetivo", "2")
        fun mirarLoSuyo() = caza.enSuHilo { caza.llamar("cazarSuObjetivo", c, MAPA, System.currentTimeMillis()) }
        mirarLoSuyo(); assertNull(c.suObjetivo())
        caza.mirar(); mirarLoSuyo()
        assertEquals(SAUCE, c.suObjetivo()!!.carta)
        assertTrue(registro(), Regex("\\[Arco\\] Cartas: busca Carta Sauce anciano de .* · la necesitan: Vara \\(la guarda para Lazo \\[1\\]\\) \\(con su grupo\\)\\.").containsMatchIn(registro()))
        assertTrue(Registro.cartasQueEsperan["Arco"]!!, "Carta Raydric (Arco, Vara): los mapas de su monstruo no abren todavía al nivel 50" in Registro.cartasQueEsperan["Arco"]!!)
        // El de Escudo, solo con él, no espera a las de los demás ni las busca.
        assertFalse(Registro.paseTexto, "Arco" in Registro.paseTexto || "Vara" in Registro.paseTexto)
        // A Vara le cambias la build: su grupo la deja.
        de("Vara").build = null
        caza.mirar(); mirarLoSuyo()
        assertTrue(registro(), "[Arco] Cartas: dejo Elder Willow: ya no la busca ninguna de su grupo: Carta Sauce anciano (cambió la build o el equipo de quien la quería)." in registro())
    }

    // ── Lo que se ve ──

    @Test fun `la ficha y el informe dicen cuales busca, para que pieza y cuales no`() {
        val (caza, _) = cazando()
        caza.mirar()
        val ficha = Registro.progresion(PersonajeAcompanante(de("Arco"))).toMap()["Cartas que busca"]!!
        assertTrue(ficha, ficha.startsWith("ya puede llevar Carta Matyr (sus Sandalias [1]) · guardaría Carta Peco Peco (Abrigo [1]), Carta Raydric (Capucha [1]) · no busca "))
        assertTrue(ficha, "no busca Carta Verit: ninguna pieza de su build para ese lugar (calzado) lleva cartas" in ficha)
        val informe = Registro.todo()
        assertTrue(informe, "Cartas para su equipo · Escudo: guardaría " in informe && "Cartas para su equipo · Arco: ya puede llevar Carta Matyr (sus Sandalias [1]) · " in informe &&
            "Cartas · De su build, todavía no: " in informe)
        // En Ajustes, lo último de «Farmear cartas» dice quién.
        assertEquals(Triple("cartas", "Arco", "De su build, ya puede llevar Carta Matyr (sus Sandalias [1])."),
            Registro.automatismoDe("[Arco] Cartas: de su build, ya puede llevar Carta Matyr (sus Sandalias [1])."))
        assertEquals(Triple("cartas", null, "De su build, todavía no: Carta Raydric (Arco): ningún mapa seguro."),
            Registro.automatismoDe("Cartas: de su build, todavía no: Carta Raydric (Arco): ningún mapa seguro."))
    }
}
