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
import roidle.nucleo.ConjuntosMedidos
import roidle.nucleo.Cuenta
import roidle.nucleo.EditarConfig
import roidle.nucleo.EnMochila
import roidle.nucleo.EstadoBot
import roidle.nucleo.EstadoDeGrupo
import roidle.nucleo.Evento
import roidle.nucleo.Luchador
import roidle.nucleo.MedidorDeCombate
import roidle.nucleo.MiembroDeGrupo
import roidle.nucleo.Objetivo
import roidle.nucleo.Paso
import roidle.nucleo.PasoPiloto
import roidle.nucleo.PesosDeRunas
import roidle.nucleo.PilotoDelPase
import roidle.nucleo.Red
import roidle.nucleo.Riesgo
import roidle.nucleo.Sesion
import roidle.nucleo.SkillDelBot
import roidle.nucleo.TablaDeTamanos
import roidle.nucleo.TusGrupos

/**
 * v1.378 (Angel, 26-dic: «Quita lo de si no aguantan sigan al líder»): con «Farmear por mi cuenta» cada uno caza su zona siempre, en todo lo que caza el
 * grupo. Con un grupo de niveles 33 a 38, como el que usa ahora: Escudo (Espadachín) lleva el grupo; Espada (Espadachín), Arco (Arquero) y Vara (Mago)
 * pegan, y nadie apoya. En el Desierto Sograt (03) se separaban solo Espada y Arco.
 */
class SiempreEnSuZonaV378Test {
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

    private val SOGRAT = "moc_fild03"
    private val LOS_TRES = setOf("Espada", "Arco", "Vara")
    private val min = 60_000L
    private val d get() = Registro.datos

    private fun Any.campo(n: String) = javaClass.getDeclaredField(n).apply { isAccessible = true }
    private fun Any.leer(n: String): Any? = campo(n).get(this)
    private fun Any.poner(n: String, v: Any?) = campo(n).set(this, v)
    private fun Any.llamar(n: String, vararg a: Any?): Any? = javaClass.declaredMethods.single { it.name == n }.apply { isAccessible = true }.invoke(this, *a)
    private fun registro() = Registro.bitacora(60)

    private val fuera = Autopiloto.fueraDeLaBuild; private val progresion = Autopiloto.progresionEquipo
    @Before fun antes() { deCero(); Autopiloto.fueraDeLaBuild = false; Autopiloto.progresionEquipo = false }
    @After fun despues() { deCero(); Autopiloto.fueraDeLaBuild = fuera; Autopiloto.progresionEquipo = progresion }
    private fun deCero() {
        do (Autopiloto.leer("hilo") as java.util.concurrent.ExecutorService).submit {}.get() while (Autopiloto.calculando)
        Autopiloto.ultimoError = ""
        PesosDeRunas.olvidar(); ConjuntosMedidos.olvidar(); Autopiloto.memoria.olvidarMuertes()
        FarmeoDeEquipo.salida = null; FarmeoDeEquipo.enElMapa = false; FarmeoDeEquipo.zonasDelPase = null; FarmeoDeEquipo.paseEnElMapa = false
        FarmeoDeEquipo.junta = null; FarmeoDeEquipo.comoCazan = ""; FarmeoDeEquipo.texto = ""; FarmeoDeEquipo.olvidarZonas()
        LOS_TRES.forEach { FarmeoDeEquipo.restaurado(it) }
        Preferencias.botinComunCache = true; Preferencias.expRepartidaCache = true; Preferencias.porSuCuentaCache = false
        Registro.nombrePersonaje = ""; Registro.config = null; Registro.mapaActual = ""; Registro.paso = Paso.DETENIDO; Registro.paseObjetivo = null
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

    private var n = 0
    private fun p(id: Int, donde: Long, refino: Int = 0, cantidad: Int = 1) = EnMochila(++n, id, 5, cantidad, donde, refino)
    private fun eden() = listOf(p(15010, 16, 5), p(2560, 4, 5), p(2457, 64, 5), p(5583, 256, 5))
    private val POCIONES = """"sobrevivencia":{"pocoesHp":{"itens":[501],"abaixoDe":50,"auto":false}}"""
    private fun numeros(nivel: Int, deClase: Int, suyos: Atributos, hp: Int, sp: Int, zeny: Long, mochila: List<EnMochila>, clase: String): Map<String, Long> {
        val l = Luchador.armar(nivel, suyos, hp, emptyMap(), mochila, d, clase, sumarEquipo = true, nivelClase = deClase)
        val mas = listOf(l.atributos.str - suyos.str, l.atributos.agi - suyos.agi, l.atributos.vit - suyos.vit, l.atributos.int - suyos.int, l.atributos.dex - suyos.dex, l.atributos.luk - suyos.luk)
        return Atributos.NOMBRES.zip(mas).associate { (n, v) -> "$n extra" to v.toLong() } + mapOf("Nivel base" to nivel.toLong(), "Nivel de clase" to deClase.toLong(),
            "HP máximo" to l.hpMax.toLong(), "SP máximo" to sp.toLong(), "Zeny" to zeny, "ATK" to (l.atkStatus + l.atkArma).toLong(), "ATK arma" to l.atkRefino.toLong(),
            "HIT" to l.hit.toLong(), "FLEE" to l.flee.toLong(), "ASPD" to l.amotionMs.toLong(), "DEF" to l.defEquipo.toLong(), "DEF VIT" to l.defVit.toLong())
    }
    private fun config(ataque: Int) = JSONObject("""{"cacar":true,"modoNoGrupo":"seguir","coleta":{"ligada":true,"raio":20,"ignorar":[]},
        "skills":{"geral":[{"skillId":$ataque,"nivel":"aprendido"}]},$POCIONES}""")
    /** Con lo que ataca, primero, y sus pasivas ([pasivas]: cuáles y su nivel). */
    private fun habilidades(id: Int, nivel: Int, nombre: String, vararg pasivas: Pair<Int, Int>) =
        listOf(SkillDelBot(id, "", nombre, nivel, true)) + pasivas.map { (p, nv) -> SkillDelBot(p, "", "", nv, false) }
    private fun acompanante(ranura: Int, quien: String, clase: Int, claseEq: String, nivel: Int, deClase: Int, a: Atributos, hp: Int, sp: Int, zeny: Long, arma: List<EnMochila>, suBuild: String,
                            suyas: List<SkillDelBot>) = Acompanante(ranura).apply {
        nombre = quien; claseId = clase; atributos = a; mochila = eden() + arma; build = d.builds.first { it.id == suBuild }; skills = suyas; config = config(suyas.first().id); farmarPorConta = true
        for ((k, v) in numeros(nivel, deClase, a, hp, sp, zeny, mochila, claseEq)) aplicar(Evento.Parametro(k, v))
        paso = Paso.CAZANDO; botLigado = true; mapa = SOGRAT
    }
    private fun elGrupo(): List<Acompanante> {
        val suyos = Atributos(34, 1, 15, 20, 33, 1)
        Registro.nombrePersonaje = "Escudo"; Registro.clase = 1; Registro.atributos = suyos; Registro.mochila = eden() + p(13423, 2, 5); Registro.config = config(5)
        Registro.skills = habilidades(5, 7, "Golpe Fulminante", 2 to 10, 4 to 10)
        Autopiloto.build = d.builds.first { it.id == "cavaleiro-lanca" }; Registro.bot = EstadoBot.leer("""{"tipo":"resposta","ok":true,"ligado":true}""")!!
        for ((k, v) in numeros(38, 28, suyos, 1081, 123, 5_500, Registro.mochila, "Swordman")) Registro.aplicar(Evento.Parametro(k, v))
        Registro.paso = Paso.CAZANDO; Registro.mapaActual = SOGRAT
        val todos = listOf(
            acompanante(1, "Espada", 1, "Swordman", 37, 27, Atributos(33, 1, 14, 19, 33, 1), 1032, 120, 5_500, listOf(p(13423, 2, 5), p(2101, 32)), "cavaleiro-lanca",
                habilidades(5, 6, "Golpe Fulminante", 2 to 10, 4 to 10)),
            acompanante(2, "Arco", 3, "Archer", 34, 25, Atributos(1, 18, 9, 4, 48, 1), 758, 102, 11_500, listOf(p(1747, 34, 5), p(1750, 32768, cantidad = 3417)), "cacador-dex",
                habilidades(46, 3, "Disparo Doble", 43 to 10, 44 to 1)),
            acompanante(3, "Vara", 2, "Mage", 33, 24, Atributos(1, 1, 10, 41, 28, 1), 610, 331, 5_000, listOf(p(1650, 2, 5), p(2101, 32)), "bruxo-aoe",
                habilidades(19, 10, "Lanzas de Fuego", 9 to 10)))
        Acompanantes.lista += todos
        enElJuego(SOGRAT)
        return todos
    }
    /** El grupo como lo dice el servidor, en [mapa]; [sin]: el que ahora no está al lado de Escudo (en la tienda). */
    private fun enElJuego(mapa: String, sin: String? = null) {
        Registro.grupo = EstadoDeGrupo(true, true, listOf(MiembroDeGrupo("Escudo", mapa, true, true, true, true, 1, 38)) + Acompanantes.lista.mapIndexed { i, a ->
            MiembroDeGrupo(a.nombre, if (a.nombre == sin) "prontera" else mapa, true, true, false, false, i + 2L, a.parametro("Nivel base")!!.toInt()) }, 1, 1)
    }

    private fun nueva() = Caza(AlmacenesEnArchivos(tmp.root), LadoDeMentira()).also { c ->
        listOf("Escudo", "Espada", "Arco", "Vara").forEachIndexed { i, quien -> Credenciales.guardarCuenta(c, i, Cuenta("u$i", "c", quien)) }
        Preferencias.guardarReparto(c, TusGrupos.Reparto(listOf(1, 1, 1, 1, TusGrupos.APAGADA, TusGrupos.APAGADA)))
    }
    private fun sesion() = Sesion(sinRed, TablaDeTamanos.delRecurso()) {}.apply { poner("paso", Paso.CAZANDO); poner("conectada", true); poner("conexion", 1) }
    private fun companero(a: Acompanante): Any =
        Class.forName("roidle.app.Caza\$Companero").declaredConstructors.first { it.parameterCount == 4 }.apply { isAccessible = true }
            .newInstance(a, sesion(), RedOkHttp({ it.run() }, {}, { _, _ -> }, { _, _, _ -> }), Cuenta("u", "c", a.nombre))
    @Suppress("UNCHECKED_CAST") private fun cazandoLosCuatro(): Pair<Caza, List<Any>> {
        val caza = nueva()
        val comps = elGrupo().map { companero(it) }
        caza.poner("sesion", sesion()); (caza.leer("companeros") as MutableList<Any>).addAll(comps); caza.poner("nombrePrincipal", "Escudo")
        Preferencias.guardarPorSuCuenta(caza, true)
        return caza to comps
    }
    private fun Caza.zonas() { poner("cazaZonasMiradas", 0L); llamar("zonasDeLaCaza") }
    /** El piloto de misiones caza [paso] con el grupo. */
    private fun Caza.pilotoCaza(paso: PasoPiloto.Cazar, titulo: String) {
        if (paso.mision !in Registro.piloto.cola) Registro.piloto.cola += paso.mision
        poner("mapaDelPiloto", paso.mapa); llamar("reglaDeLaMision", paso, titulo)
    }
    /** Pasaron [cuanto] desde la última cuenta de [campo]. */
    private fun Caza.pasan(campo: String, cuanto: Long) = poner(campo, (leer(campo) as Long) - cuanto)

    // ── Todos en su zona ──

    @Test fun `en el Desierto Sograt se separan los tres, y dice a quien le cuesta`() {
        val (caza, comps) = cazandoLosCuatro()
        caza.zonas()
        val z = FarmeoDeEquipo.zonasDelPase!!
        println(FarmeoDeEquipo.comoCazan)
        assertEquals(LOS_TRES, z.zonas.farmean)
        for (quien in LOS_TRES) assertEquals(EditarConfig.FARMAR, FarmeoDeEquipo.modoDe(quien, true))
        assertTrue(comps.all { it.leer("configurarPronto") == true })
        // A Vara solo le cuesta (más de 400 pociones por hora): por eso, hasta la v1.377, se quedaba con Escudo.
        assertEquals(listOf("Vara"), z.zonas.justos.map { it.quien })
        assertEquals(Riesgo.ARRIESGADO, z.zonas.riesgo)
        val donde = d.mapas[SOGRAT]!!.nombre
        assertTrue(registro(), Regex("Caza: cada uno en su zona — Espada, Arco, Vara cazan su zona de ${Regex.escape(donde)} con «Farmear por mi cuenta» \\(≈ \\d+ monstruos por hora entre " +
            "todos; juntos, ≈ \\d+\\)\\. Según el cálculo, Vara toma ahí ≈ [\\d.]+ pociones por hora\\.").containsMatchIn(registro()))
        assertFalse("nadie se queda con Escudo", "Los demás siguen con" in registro())
        assertTrue(FarmeoDeEquipo.comoCazan, Regex("^en ${Regex.escape(donde)}, cada uno en su zona: Espada, Arco, Vara \\(≈ [\\d.]+ monstruos por hora entre todos; juntos, ≈ [\\d.]+\\) · " +
            "Vara toma ahí ≈ [\\d.]+ pociones por hora").containsMatchIn(FarmeoDeEquipo.comoCazan))
    }

    @Test fun `el autopiloto los lleva a un mapa donde les va bien solos`() {
        val (caza, _) = cazandoLosCuatro()
        caza.zonas()
        Autopiloto.llamar("calcularYa")
        assertEquals("", Autopiloto.ultimoError)
        val destino = Autopiloto.decisionMapa!!.opciones.first().mapa
        val dice = Autopiloto.acciones.filterIsInstance<Autopiloto.Accion.Mapa>().singleOrNull()?.texto ?: Autopiloto.estadoMapa!!
        println(dice); println(roidle.nucleo.ComoCazaElGrupo.texto(Autopiloto.formasDeCazar!!) { d.mapas[it]?.nombre ?: it })
        assertTrue(dice, " · cada uno en su zona: Espada, Arco, Vara" in dice)
        fun zonasEn(mapa: String): PilotoDelPase.Zonas {
            val (grupo, integrantes) = Autopiloto.grupoParaFarmear(Registro.luchador()!!, presentes = false)!!
            return PilotoDelPase.repartir(null, PilotoDelPase.juntos(null, mapa, emptyList(), grupo, d, null, true, Registro.calibracion)!!, integrantes, grupo, d, null, true, Registro.calibracion).zonas!!
        }
        assertTrue("$destino: ${zonasEn(destino).justos}", zonasEn(destino).justos.isEmpty())
        assertTrue(zonasEn(destino).expHora.values.sum() > zonasEn(SOGRAT).expHora.values.sum())
        // Cada forma en su mejor mapa: con este grupo, separados matan más del doble y dan una EXP parecida.
        Autopiloto.formasDeCazar!!.let {
            assertEquals(LOS_TRES, it.separados!!.enSuZona); assertTrue("${it.juntos} · ${it.separados}", it.separados!!.abatesHora > it.juntos.abatesHora * 2)
        }
        // Todos se valoran como quien caza solo, también Vara.
        assertTrue(LOS_TRES.all { FarmeoDeEquipo.seValoraSolo(it) }); assertFalse(FarmeoDeEquipo.seValoraSolo("Escudo"))
    }

    // ── El pase, las cartas y las misiones ──

    @Test fun `el pase y las cartas eligen el mapa y se separan con todos, tambien el que volvio un momento a la tienda`() {
        val (caza, comps) = cazandoLosCuatro()
        val yo = Registro.luchador()!!
        val mob = d.mapas[SOGRAT]!!.spawn.maxBy { it.second }.first
        val (grupo, _) = Autopiloto.grupoParaFarmear(yo)!!
        val m = PilotoDelPase.juntos(mob, SOGRAT, d.mapas[SOGRAT]!!.spawn.map { it.first }.filter { it != mob }, grupo, d, null, true, Registro.calibracion)!!
        @Suppress("UNCHECKED_CAST") fun ahi() = (caza.llamar("enSusZonas", mob, yo) as ((PilotoDelPase.Mapa) -> PilotoDelPase.Zonas?)?)?.invoke(m)
        assertEquals("con esto se elige el mapa del monstruo", LOS_TRES, ahi()!!.farmean)
        // Vara está en la tienda: cuenta igual (hasta la v1.377 quedaba con Escudo hasta la cuenta siguiente, 15 min).
        enElJuego(SOGRAT, sin = "Vara")
        assertEquals(LOS_TRES, ahi()!!.farmean)
        val z = caza.llamar("zonasDelPase", mob, m, comps, yo, "1,2,3", FarmeoDeEquipo.PASE) as PilotoDelPase.Zonas?
        assertEquals(LOS_TRES, z?.farmean)
        assertTrue(registro(), "Pase: cada uno en su zona — Espada, Arco, Vara cazan su zona de " in registro() &&
            "las bajas le cuentan a todos los que están en el mismo mapa y canal." in registro())
        // «En grupo»: el mapa donde más matan juntos, como siempre. Y al cambiar de una forma a la otra, el mapa del pase y el de la carta se eligen otra vez.
        caza.poner("paseMapaDe", Triple(mob, 33, "1,2,3")); caza.poner("cartaEvaluadaEn", System.currentTimeMillis())
        Preferencias.guardarPorSuCuenta(caza, false)
        caza.llamar("aplicarComoCazan", null)
        assertNull(ahi()); assertNull(caza.leer("paseMapaDe")); assertEquals(0L, caza.leer("cartaEvaluadaEn"))
    }

    @Test fun `en una mision tambien, aunque el mapa no se pueda calcular`() {
        val (caza, _) = cazandoLosCuatro()
        val mob = d.mapas[SOGRAT]!!.spawn.maxBy { it.second }.first
        fun cazar(mapa: String) = PasoPiloto.Cazar("contrato-$mapa", Objetivo("matar-$mob", "Derrota 30", 3, 30, mapa, null, null), mapa, emptyList(), null)
        caza.pilotoCaza(cazar(SOGRAT), "La de Sograt")
        assertEquals(LOS_TRES, FarmeoDeEquipo.zonasDelPase!!.zonas.farmean)
        assertTrue(LOS_TRES.all { FarmeoDeEquipo.cazaSoloPorLaMision(it) })
        assertTrue(registro(), "lo que se mata en el mismo mapa cuenta para las misiones de todos. Según el cálculo, Vara toma ahí ≈ " in registro())
        // Un mapa del que no hay datos: cada uno en su zona igual, sin números.
        caza.pilotoCaza(cazar("mapa_sin_datos"), "La otra")
        assertEquals(LOS_TRES, FarmeoDeEquipo.zonasDelPase!!.zonas.farmean)
        assertTrue(registro(), "Misión «La otra»: cada uno en su zona — Espada, Arco, Vara cazan su zona de mapa_sin_datos con «Farmear por mi cuenta»: lo que se mata en el mismo " +
            "mapa cuenta para las misiones de todos." in registro())
    }

    @Test fun `si faltan los numeros de alguien, al minuto se mira otra vez`() {
        val (caza, _) = cazandoLosCuatro()
        val vara = Acompanantes.lista.last()
        val suyos = vara.atributos
        vara.atributos = null
        caza.zonas()
        assertEquals("de Vara todavía no se sabe nada", setOf("Espada", "Arco"), FarmeoDeEquipo.zonasDelPase!!.zonas.farmean)
        assertTrue(registro(), " Los demás siguen con Escudo." in registro())
        vara.atributos = suyos
        caza.zonas()
        assertEquals("todavía no pasó el minuto", setOf("Espada", "Arco"), FarmeoDeEquipo.zonasDelPase!!.zonas.farmean)
        caza.pasan("cazaZonasEn", min + 1_000)
        caza.zonas()
        assertEquals(LOS_TRES, FarmeoDeEquipo.zonasDelPase!!.zonas.farmean)
        // Ya con todos, cada 15 min.
        assertTrue(System.currentTimeMillis() - (caza.leer("cazaZonasEn") as Long) < min)
        assertNotNull(FarmeoDeEquipo.zonasDelPase)
    }
}
