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
import roidle.nucleo.ConfigDeRol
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
import roidle.nucleo.Paso
import roidle.nucleo.PesosDeRunas
import roidle.nucleo.PilotoDelPase
import roidle.nucleo.PlanDeFarmeo
import roidle.nucleo.RecogidaDirigida
import roidle.nucleo.Red
import roidle.nucleo.Riesgo
import roidle.nucleo.Sesion
import roidle.nucleo.SkillDelBot
import roidle.nucleo.TablaDeTamanos
import roidle.nucleo.TusGrupos

/**
 * v1.375 (Angel, 26-dic, con la v1.373 puesta: «Al parecer no funcionó… déjalo así normal, que farmeen por su cuenta y también en autopiloto normal
 * cuando van a cazar solo por experiencia o zeny o buscar objetos etc, un interruptor para todo que pueda elegir entre grupo o farmear por su
 * cuenta»; «me refiero a cuando automáticamente van cambiando de mapa que el bot calcula»).
 *
 * Con su grupo como iba en ese informe: Draus (Monje) lleva el grupo y es el tanque, SandSliner (Bardo) y GrinSluner (Cazador) pegan de lejos y
 * MordeSlime (Sacerdote) solo apoya.
 */
class ComoCazaElGrupoV375Test {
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

    private val TORRE = "alde_dun02"
    private val PELIGROSO = "abyss_03"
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
        // Lo que la app mandó a calcular aparte («aplicarComoCazan»), terminado: si no, corría ya con lo de la prueba siguiente.
        do (Autopiloto.leer("hilo") as java.util.concurrent.ExecutorService).submit {}.get() while (Autopiloto.calculando)
        Autopiloto.ultimoError = ""
        PesosDeRunas.olvidar(); ConjuntosMedidos.olvidar(); Autopiloto.memoria.olvidarMuertes()
        FarmeoDeEquipo.salida = null; FarmeoDeEquipo.enElMapa = false; FarmeoDeEquipo.zonasDelPase = null; FarmeoDeEquipo.paseEnElMapa = false
        FarmeoDeEquipo.junta = null; FarmeoDeEquipo.comoCazan = ""; FarmeoDeEquipo.recogida = ""; FarmeoDeEquipo.texto = ""; FarmeoDeEquipo.olvidarZonas()
        listOf("SandSliner", "GrinSluner", "MordeSlime").forEach { FarmeoDeEquipo.restaurado(it) }
        RecogidaDirigida.sabido = RecogidaDirigida.MEDIDO; PlanDeFarmeo.saltaElTurno = true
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

    // ── El grupo de su informe ──

    private var n = 0
    private fun p(id: Int, donde: Long, refino: Int = 0, cantidad: Int = 1) = EnMochila(++n, id, 5, cantidad, donde, refino)
    private fun pz(id: Int, refino: Int = 0) = p(id, d.objeto(id)!!.equipo!!.donde.toLong(), refino)
    private val EDEN = Registro.datos.objetos.first { it.nombre == "Uniforme del Edén IV" }.id
    private val MAGNI = Registro.datos.objetos.first { it.nombre.startsWith("Gorro de Magni") }.id
    private val POCIONES = """"sobrevivencia":{"pocoesHp":{"itens":[504,503,505],"abaixoDe":50,"auto":false}}"""
    private fun build(id: String) = d.builds.first { it.id == id }
    private fun numeros(nivel: Int, suyos: Atributos, hp: Int, sp: Int, zeny: Long, mochila: List<EnMochila>, clase: String): Map<String, Long> {
        val l = Luchador.armar(nivel, suyos, hp, emptyMap(), mochila, d, clase, sumarEquipo = true, nivelClase = 50)
        val mas = listOf(l.atributos.str - suyos.str, l.atributos.agi - suyos.agi, l.atributos.vit - suyos.vit, l.atributos.int - suyos.int, l.atributos.dex - suyos.dex, l.atributos.luk - suyos.luk)
        return Atributos.NOMBRES.zip(mas).associate { (n, v) -> "$n extra" to v.toLong() } + mapOf("Nivel base" to nivel.toLong(), "Nivel de clase" to 50L,
            "HP máximo" to l.hpMax.toLong(), "SP máximo" to sp.toLong(), "Zeny" to zeny, "ATK" to (l.atkStatus + l.atkArma).toLong(), "ATK arma" to l.atkRefino.toLong(),
            "HIT" to l.hit.toLong(), "FLEE" to l.flee.toLong(), "ASPD" to l.amotionMs.toLong(), "DEF" to l.defEquipo.toLong(), "DEF VIT" to l.defVit.toLong())
    }
    private fun config(modo: String = EditarConfig.SEGUIR, ataque: Int? = null, recoge: Boolean = true, vararg ignora: Int) = JSONObject("""{"cacar":true,"modoNoGrupo":"$modo",
        "coleta":{"ligada":$recoge,"raio":20,"ignorar":[${ignora.joinToString(",")}]},"skills":{"geral":[${ataque?.let { """{"skillId":$it,"nivel":"aprendido"}""" }.orEmpty()}]},$POCIONES}""")
    private fun acompanante(ranura: Int, quien: String, clase: Int, claseEq: String, nivel: Int, a: Atributos, hp: Int, sp: Int, zeny: Long, puesto: List<EnMochila>, suBuild: String,
                            ataque: SkillDelBot?) = Acompanante(ranura).apply {
        nombre = quien; claseId = clase; atributos = a; mochila = puesto; build = build(suBuild); skills = listOfNotNull(ataque); config = config(ataque = ataque?.id); farmarPorConta = true
        for ((k, v) in numeros(nivel, a, hp, sp, zeny, puesto, claseEq)) aplicar(Evento.Parametro(k, v))
        paso = Paso.CAZANDO; botLigado = true; mapa = TORRE
    }
    /** Los cuatro, en el mapa de su informe (el Sótano de la Torre del Reloj, F2): Draus lleva el grupo. */
    private fun elGrupo(): List<Acompanante> {
        val deDraus = listOf(p(1807, 2, 10), p(2103, 32, 5), pz(EDEN), pz(2571), p(2404, 64, 7), pz(MAGNI, 2), pz(5005), p(2618, 8), p(2618, 128))
        val suyos = Atributos(85, 70, 15, 15, 35, 1)
        Registro.nombrePersonaje = "Draus"; Registro.clase = 15; Registro.atributos = suyos; Registro.mochila = deDraus; Registro.config = config()
        Autopiloto.build = build("monge-combo"); Registro.bot = EstadoBot.leer("""{"tipo":"resposta","ok":true,"ligado":true}""")!!
        for ((k, v) in numeros(86, suyos, 6000, 602, 1_200_000, deDraus, "Monk")) Registro.aplicar(Evento.Parametro(k, v))
        Registro.paso = Paso.CAZANDO; Registro.mapaActual = TORRE
        val sand = acompanante(1, "SandSliner", 19, "Bard", 85, Atributos(1, 68, 32, 45, 75, 1), 5000, 1015, 300_000, listOf(p(1918, 2, 7), p(2103, 32, 8), pz(EDEN), pz(2571), pz(2418, 1),
            pz(2224, 10), pz(2270), p(2618, 8), p(2608, 128), p(1772, 32768, cantidad = 3000)), "bardo-aspd", SkillDelBot(316, "", "Ataque Musical", 1, true))
        val grin = acompanante(2, "GrinSluner", 11, "Hunter", 95, Atributos(1, 75, 30, 14, 94, 36), 7200, 682, 9_000_000, listOf(p(18106, 34), pz(EDEN), pz(2517, 5), pz(2418, 5), pz(5124),
            pz(2243), pz(2262), p(2610, 8), p(2613, 128), p(1767, 32768, cantidad = 5000)), "cacador-dex", SkillDelBot(46, "AC_DOUBLE", "Disparo Doble", 10, true))
        val da = mapOf(28 to 7, 33 to 2, 34 to 10, 29 to 10, 73 to 10, 74 to 5, 75 to 5, 66 to 5)
        val morde = acompanante(3, "MordeSlime", 8, "Priest", 94, Atributos(85, 72, 30, 1, 28, 42), 6400, 1259, 11_000_000, listOf(p(1658, 2), p(2114, 32, 8), pz(EDEN), pz(2517, 5), pz(2418, 4),
            pz(5124, 4), pz(2243), pz(5113), p(2618, 8), p(2613, 128)), "sacerdote-critico", null).apply {
            soloApoyo = true; skills = da.map { (id, nv) -> SkillDelBot(id, "", "", nv, false, "buff", alGrupo = true) }
            config = JSONObject("""{"cacar":false,"modoNoGrupo":"seguir","suporte":{"lista":[${da.keys.joinToString(",") { """{"skillId":$it,"destino":"grupo"}""" }}]},$POCIONES}""")
        }
        val todos = listOf(sand, grin, morde)
        Acompanantes.lista += todos
        Registro.grupo = EstadoDeGrupo(true, true, listOf(MiembroDeGrupo("Draus", TORRE, true, true, true, true, 1, 86)) +
            todos.mapIndexed { i, a -> MiembroDeGrupo(a.nombre, TORRE, true, true, false, false, i + 2L, a.parametro("Nivel base")!!.toInt()) }, 1, 1)
        return todos
    }

    /** La app con las cuatro cuentas guardadas en el grupo 1, que se arma. */
    private fun nueva() = Caza(AlmacenesEnArchivos(tmp.root), LadoDeMentira()).also { c ->
        listOf("Draus", "SandSliner", "GrinSluner", "MordeSlime").forEachIndexed { i, quien -> Credenciales.guardarCuenta(c, i, Cuenta("u$i", "c", quien)) }
        Preferencias.guardarReparto(c, TusGrupos.Reparto(listOf(1, 1, 1, 1, TusGrupos.APAGADA, TusGrupos.APAGADA)))
        assertTrue(Preferencias.grupo(c).activo)
    }
    private fun cazando() = Sesion(sinRed, TablaDeTamanos.delRecurso()) {}.apply { poner("paso", Paso.CAZANDO); poner("conectada", true); poner("conexion", 1) }
    private fun companero(a: Acompanante): Any =
        Class.forName("roidle.app.Caza\$Companero").declaredConstructors.first { it.parameterCount == 4 }.apply { isAccessible = true }
            .newInstance(a, cazando(), RedOkHttp({ it.run() }, {}, { _, _ -> }, { _, _, _ -> }), Cuenta("u", "c", a.nombre))
    @Suppress("UNCHECKED_CAST") private fun Caza.conEllos(l: List<Any>) { (leer("companeros") as MutableList<Any>).addAll(l) }
    /** La app con los cuatro cazando en [TORRE] y «Farmear por mi cuenta» elegido (o no). */
    private fun cazandoLosCuatro(porSuCuenta: Boolean = true): Pair<Caza, List<Any>> {
        val caza = nueva()
        val comps = elGrupo().map { companero(it) }
        caza.poner("sesion", cazando()); caza.conEllos(comps); caza.poner("nombrePrincipal", "Draus")
        Preferencias.guardarPorSuCuenta(caza, porSuCuenta)
        return caza to comps
    }
    private fun Caza.zonas() { poner("cazaZonasMiradas", 0L); llamar("zonasDeLaCaza") }

    // ── Lo que se guarda ──

    @Test fun `una opcion para todo, con lo que cada uno habia elegido`() {
        // Sin nada elegido, en grupo, como siempre.
        val caza = nueva()
        assertFalse(Preferencias.porSuCuenta(caza)); assertFalse(Preferencias.porSuCuentaCache)
        // Quien tenía alguna de las tres de antes en «Cada uno en su zona» sigue con «Farmear por mi cuenta».
        for (vieja in listOf("farmeo_solo", "pase_en_zonas", "misiones_en_zonas")) {
            caza.guardado("preferencias").edit().putBoolean(vieja, true).apply()
            assertTrue(vieja, Preferencias.porSuCuenta(caza)); assertTrue(Preferencias.porSuCuentaCache)
            caza.guardado("preferencias").edit().putBoolean(vieja, false).apply()
            assertFalse(vieja, Preferencias.porSuCuenta(caza))
        }
        // Lo que elijas desde aquí manda sobre lo de antes.
        caza.guardado("preferencias").edit().putBoolean("farmeo_solo", true).apply()
        Preferencias.guardarPorSuCuenta(caza, false)
        assertFalse(Preferencias.porSuCuenta(caza)); assertFalse(Preferencias.porSuCuentaCache)
        Preferencias.guardarPorSuCuenta(caza, true)
        assertTrue(Preferencias.porSuCuentaCache); assertTrue(Preferencias.porSuCuenta(caza))
    }

    // ── La recogida, normal ──

    @Test fun `la recogida que apago la app se devuelve, y nadie deja de recoger`() {
        val (caza, comps) = cazandoLosCuatro()
        val s = caza.leer("sesion") as Sesion
        val (_, grin, morde) = Acompanantes.lista.toList()
        val delMapa = ConfigDeRol.botinDelMapa(TORRE, d)
        // Como los dejó la v1.373 en plena búsqueda: Draus y MordeSlime sin recoger y con lo de los monstruos en sus «Objetos ignorados».
        Registro.config = config(recoge = false, ignora = (delMapa + 999_999).toIntArray())
        Preferencias.guardarRecogidaApagadaPorLaApp(caza, "Draus", true); Preferencias.guardarFiltroPuestoPorLaApp(caza, "Draus", delMapa)
        morde.config = morde.config!!.put("coleta", JSONObject("""{"ligada":false,"raio":20,"ignorar":[${delMapa.joinToString(",")}]}"""))
        // La búsqueda del Arco de Arquero orco sigue: con la Bolsa común, recogen todos.
        val salida = PlanDeFarmeo.enSuZona(TORRE, Autopiloto.grupoParaFarmear(Registro.luchador()!!)!!.second,
            mapOf("GrinSluner" to listOf(PlanDeFarmeo.Pieza("GrinSluner", 1734, "Arco de Arquero orco"))), Autopiloto.grupoParaFarmear(Registro.luchador()!!)!!.first, d, null, true, 1.0,
            enBolsaComun = true)!!
        assertTrue("${salida.recogen}", salida.recogen.isEmpty())
        FarmeoDeEquipo.salida = salida; FarmeoDeEquipo.enElMapa = true
        caza.llamar("recogidaPrincipal", s)
        for (c in comps) caza.llamar("recogidaAcompanante", c)
        val deDraus = s.leer("configEnviada") as JSONObject
        assertTrue(EditarConfig.recogerDe(deDraus).first)
        assertEquals("lo que Draus ignoraba por su cuenta se queda", setOf(999_999), ConfigDeRol.ignoradosDe(deDraus))
        val deMorde = (comps[2].leer("sesion") as Sesion).leer("configEnviada") as JSONObject
        assertTrue(EditarConfig.recogerDe(deMorde).first); assertTrue(ConfigDeRol.ignoradosDe(deMorde).isEmpty())
        assertTrue(registro(), "Equipo: vuelvo a encender la recogida de Draus." in registro())
        assertTrue(registro(), "[MordeSlime] Vuelvo a encender su recogida." in registro())
        // GrinSluner, que la busca, y SandSliner ya recogían: no se los toca. Y a nadie se le apaga.
        assertTrue(EditarConfig.recogerDe(grin.config!!).first)
        assertFalse(registro(), "apago" in registro() || "[GrinSluner]" in registro() || "[SandSliner]" in registro())
    }

    // ── El mapa que elige el autopiloto ──

    @Test fun `el autopiloto elige el mapa contando con que cada uno caza su zona`() {
        elGrupo()
        Registro.mapaActual = TORRE
        Autopiloto.llamar("calcularYa")
        assertEquals("", Autopiloto.ultimoError)
        val juntos = Autopiloto.decisionMapa!!
        // Los que más dan juntos.
        val formas = Autopiloto.formasDeCazar!!
        println(roidle.nucleo.ComoCazaElGrupo.texto(formas) { d.mapas[it]?.nombre ?: it })
        assertTrue("${juntos.razon}", Autopiloto.acciones.filterIsInstance<Autopiloto.Accion.Mapa>().none { "cada uno en su zona" in it.texto })
        assertTrue(formas.juntos.enSuZona.isEmpty())
        val separados = formas.separados!!
        assertTrue(separados.toString(), separados.enSuZona.isNotEmpty() && separados.abatesHora > formas.juntos.abatesHora && separados.expHora < formas.juntos.expHora)
        fun enZonas(mapa: String): PilotoDelPase.Zonas {
            val (grupo, integrantes) = Autopiloto.grupoParaFarmear(Registro.luchador()!!, presentes = false)!!
            val r = PilotoDelPase.juntos(null, mapa, emptyList(), grupo, d, null, true, Registro.calibracion)!!
            return PilotoDelPase.repartir(null, r, integrantes, grupo, d, null, true, Registro.calibracion).zonas!!
        }
        // En el que eligen juntos, solos les va mal a todos (también a Draus, sin los otros).
        assertEquals(setOf("SandSliner", "GrinSluner", "Draus"), enZonas(juntos.opciones.first().mapa).justos.map { it.quien }.toSet())
        // Con «Farmear por mi cuenta»: por lo que rinden así, cada uno contado según lo que aguanta ahí (v1.378); a ninguno lo pueden matar.
        Preferencias.porSuCuentaCache = true; Autopiloto.cambioComoCazan()
        Autopiloto.llamar("calcularYa")
        assertEquals("", Autopiloto.ultimoError)
        val porSuCuenta = Autopiloto.decisionMapa!!
        assertTrue(porSuCuenta.opciones.isNotEmpty())
        for (o in porSuCuenta.opciones) assertTrue(o.mapa, enZonas(o.mapa).let { it.riesgo != Riesgo.MORTAL && it.farmean == setOf("SandSliner", "GrinSluner") })
        assertTrue(enZonas(porSuCuenta.opciones.first().mapa).let { it.cuenta.expHora > enZonas(juntos.opciones.first().mapa).cuenta.expHora })
        assertEquals(separados.mapa, Autopiloto.formasDeCazar!!.separados!!.mapa)
        val dice = Autopiloto.acciones.filterIsInstance<Autopiloto.Accion.Mapa>().singleOrNull()?.texto ?: Autopiloto.estadoMapa!!
        println(dice)
        assertTrue(dice, " · cada uno en su zona: " in dice)
        // Quienes van a cazar su zona ahí se valoran ya como quien caza solo; Draus y MordeSlime, con su papel en el grupo.
        assertTrue(FarmeoDeEquipo.seValoraSolo("SandSliner") && FarmeoDeEquipo.seValoraSolo("GrinSluner"))
        assertFalse(FarmeoDeEquipo.seValoraSolo("Draus")); assertFalse(FarmeoDeEquipo.seValoraSolo("MordeSlime"))
        // El informe dice las dos cuentas.
        assertTrue(Registro.todo(), "Grupo · cómo caza: «Farmear por mi cuenta»" in Registro.todo())
        assertTrue(Registro.todo(), "Grupo · cada forma en su mejor mapa · En grupo: ≈ " in Registro.todo())
        assertTrue(Registro.todo(), "Recogida: recogen todos. Medido en el juego" in Registro.todo())
    }

    @Test fun `si nadie puede separarse, el autopiloto elige como siempre`() {
        elGrupo().forEach { it.farmarPorConta = false }
        Autopiloto.llamar("calcularYa")
        val siempre = Autopiloto.decisionMapa!!.opciones.map { it.mapa }
        Preferencias.porSuCuentaCache = true; Autopiloto.cambioComoCazan()
        Autopiloto.llamar("calcularYa")
        assertEquals(siempre, Autopiloto.decisionMapa!!.opciones.map { it.mapa })
        assertNull(Autopiloto.formasDeCazar!!.separados)
        assertFalse((Autopiloto.acciones.filterIsInstance<Autopiloto.Accion.Mapa>().singleOrNull()?.texto ?: Autopiloto.estadoMapa!!).contains("cada uno en su zona"))
    }

    // ── La caza de siempre, cada uno en su zona ──

    @Test fun `por la EXP y el zeny, cada uno en su zona - y juntos si lo cambias`() {
        val (caza, comps) = cazandoLosCuatro(porSuCuenta = false)
        caza.zonas()
        assertNull("en grupo, como siempre", FarmeoDeEquipo.zonasDelPase); assertEquals("", FarmeoDeEquipo.comoCazan)
        Preferencias.guardarPorSuCuenta(caza, true)
        caza.zonas()
        val z = FarmeoDeEquipo.zonasDelPase!!
        assertEquals(listOf(FarmeoDeEquipo.CAZA, TORRE, null, null), listOf(z.de, z.mapa, z.mob, z.ignorar))
        assertEquals(setOf("SandSliner", "GrinSluner"), z.zonas.farmean)
        assertTrue(FarmeoDeEquipo.paseEnElMapa)
        val torre = d.mapas[TORRE]!!.nombre
        assertTrue(registro(), Regex("Caza: cada uno en su zona — SandSliner, GrinSluner cazan su zona de ${Regex.escape(torre)} con «Farmear por mi cuenta» \\(≈ \\d+ monstruos " +
            "por hora entre todos; juntos, ≈ \\d+\\)\\. Los demás siguen con Draus\\.").containsMatchIn(registro()))
        assertTrue(FarmeoDeEquipo.comoCazan, FarmeoDeEquipo.comoCazan.startsWith("en $torre, cada uno en su zona: SandSliner, GrinSluner (≈ "))
        // Su Bot pasa a «Farmar»; el de quien apoya sigue a Draus. Cazan todo lo del mapa: sin filtro propio.
        for (quien in listOf("SandSliner", "GrinSluner")) {
            assertEquals(EditarConfig.FARMAR, FarmeoDeEquipo.modoDe(quien, true)); assertEquals("Caza", FarmeoDeEquipo.porQueFarmea(quien)); assertNull(FarmeoDeEquipo.filtroDe(quien))
        }
        assertEquals(EditarConfig.SEGUIR, FarmeoDeEquipo.modoDe("MordeSlime", true))
        assertTrue(comps.take(2).all { it.leer("configurarPronto") == true })
        // Lo mismo la vuelta siguiente: no se anota otra vez.
        val antes = registro()
        caza.zonas()
        assertEquals(antes, registro())
        // Lo cambias a «En grupo»: vuelven con Draus, y el mapa se calcula otra vez.
        Preferencias.guardarPorSuCuenta(caza, false)
        caza.llamar("aplicarComoCazan", null)
        assertNull(FarmeoDeEquipo.zonasDelPase)
        assertEquals(EditarConfig.SEGUIR, FarmeoDeEquipo.modoDe("GrinSluner", false))
        assertTrue(registro(), "Grupo: en grupo — todos cazan juntos, con quien lleva el grupo («Seguir al líder»)." in registro())
    }

    @Test fun `donde solos no aguantan tambien cazan su zona, y lo dice (v1_378)`() {
        val (caza, _) = cazandoLosCuatro()
        caza.zonas()
        assertEquals(TORRE, FarmeoDeEquipo.zonasDelPase!!.mapa)
        assertFalse(registro(), "Según el cálculo" in registro())
        // Draus cambia de mapa: ahí solos no aguantan. Hasta la v1.377 iban juntos; Angel, 26-dic: «Quita lo de si no aguantan sigan al líder».
        Registro.mapaActual = PELIGROSO; Acompanantes.lista.forEach { it.mapa = PELIGROSO }
        caza.zonas()
        val z = FarmeoDeEquipo.zonasDelPase!!
        assertEquals(PELIGROSO to setOf("SandSliner", "GrinSluner"), z.mapa to z.zonas.farmean)
        for (quien in z.zonas.farmean) assertEquals(EditarConfig.FARMAR, FarmeoDeEquipo.modoDe(quien, true))
        val lago = d.mapas[PELIGROSO]!!.nombre
        println(FarmeoDeEquipo.comoCazan)
        assertFalse(registro(), "van juntos" in registro())
        // A quién le cuesta (también a Draus, sin los otros), con el porqué: en el registro y en lo que se ve en Ajustes.
        assertEquals(setOf("SandSliner", "GrinSluner", "Draus"), z.zonas.justos.map { it.quien }.toSet())
        assertTrue(registro(), Regex("Caza: cada uno en su zona — SandSliner, GrinSluner cazan su zona de ${Regex.escape(lago)} con «Farmear por mi cuenta» .+ Según el cálculo, " +
            Regex.escape(z.zonas.justos.joinToString("; ") { it.texto() }) + "\\.").containsMatchIn(registro()))
        assertTrue(FarmeoDeEquipo.comoCazan, z.zonas.justos.all { " · " + it.texto() in FarmeoDeEquipo.comoCazan })
        // Y de vuelta: se mira de nuevo.
        Registro.mapaActual = TORRE; Acompanantes.lista.forEach { it.mapa = TORRE }
        caza.zonas()
        assertTrue(FarmeoDeEquipo.cazaSolo("GrinSluner"))
        assertEquals(3, Regex("Caza: cada uno en su zona").findAll(registro()).count())
    }

    @Test fun `mientras el grupo caza otra cosa, las zonas son las de esa cosa`() {
        val (caza, _) = cazandoLosCuatro()
        caza.zonas()
        assertTrue(FarmeoDeEquipo.cazaSolo("GrinSluner"))
        // El piloto de misiones caza algo: lo de siempre se suelta.
        Registro.piloto.cola += "grupo:1:curso-3"
        caza.zonas()
        assertNull(FarmeoDeEquipo.zonasDelPase); assertEquals("", FarmeoDeEquipo.comoCazan)
        Registro.piloto.cola.clear()
        caza.zonas()
        assertTrue(FarmeoDeEquipo.cazaSolo("GrinSluner"))
        // Una carta del Álbum, también cada uno en su zona (v1.375): solo a su monstruo.
        val mob = 1189 // Arquero orco.
        val yo = Registro.luchador()!!
        val (grupo, _) = Autopiloto.grupoParaFarmear(yo)!!
        val m = PilotoDelPase.juntos(mob, TORRE, d.mapas[TORRE]!!.spawn.map { it.first }.filter { it != mob }, grupo, d, null, true, Registro.calibracion)!!
        val comps = caza.leer("companeros") as List<*>
        caza.poner("paseEnCurso", true); Registro.paseObjetivo = mob; Registro.objetivoDeCarta = true; caza.poner("paseMapa", m)
        Preferencias.guardarFarmearCartas(caza, true)
        val z = caza.llamar("zonasDelPase", mob, m, comps, yo, "1,2,3", FarmeoDeEquipo.CARTAS) as PilotoDelPase.Zonas?
        assertNotNull(registro(), z)
        assertEquals(FarmeoDeEquipo.CARTAS, FarmeoDeEquipo.zonasDelPase!!.de)
        caza.llamar("marcarZonasDelPase")
        assertEquals(EditarConfig.FARMAR, FarmeoDeEquipo.modoDe(z!!.farmean.first(), true)); assertEquals("Cartas", FarmeoDeEquipo.porQueFarmea(z.farmean.first()))
        assertTrue(registro(), "Cartas: cada uno en su zona — " in registro() && "con más monstruos por hora caen más cartas." in registro())
        caza.zonas()
        assertEquals("la caza de siempre no la toca", FarmeoDeEquipo.CARTAS, FarmeoDeEquipo.zonasDelPase!!.de)
        // La carta termina: se suelta y vuelve la caza de siempre.
        caza.poner("paseEnCurso", false); Registro.paseObjetivo = null; Registro.objetivoDeCarta = false; caza.poner("paseMapa", null)
        caza.llamar("marcarZonasDelPase"); assertNull(FarmeoDeEquipo.zonasDelPase)
        caza.zonas()
        assertEquals(FarmeoDeEquipo.CAZA, FarmeoDeEquipo.zonasDelPase!!.de)
    }

    @Test fun `quien lleva el grupo sale mas de 3 minutos y todos lo siguen, y su equipo se sigue valorando igual`() {
        val (caza, _) = cazandoLosCuatro()
        caza.zonas()
        assertTrue(FarmeoDeEquipo.cazaSolo("GrinSluner")); assertTrue(FarmeoDeEquipo.seValoraSolo("GrinSluner"))
        Registro.mapaActual = "prontera"
        caza.llamar("marcarZonasDelPase"); assertTrue("un mandado corto no los junta", FarmeoDeEquipo.cazaSolo("GrinSluner"))
        caza.poner("paseZonasFueraDesde", System.currentTimeMillis() - 4 * min)
        caza.llamar("marcarZonasDelPase"); assertFalse(FarmeoDeEquipo.cazaSolo("GrinSluner"))
        // Mientras tanto no se le cambian las piezas: sigue contando como quien caza solo, hasta una hora después. En grupo, lo del momento.
        val ahora = System.currentTimeMillis()
        assertTrue(FarmeoDeEquipo.seValoraSolo("grinsluner ", ahora + 50 * min)); assertFalse(FarmeoDeEquipo.seValoraSolo("GrinSluner", ahora + 61 * min))
        assertFalse(FarmeoDeEquipo.seValoraSolo("MordeSlime", ahora))
        Preferencias.porSuCuentaCache = false
        assertFalse(FarmeoDeEquipo.seValoraSolo("GrinSluner", ahora))
        // Vuelve: cada uno a su zona.
        Preferencias.porSuCuentaCache = true; Registro.mapaActual = TORRE
        caza.llamar("marcarZonasDelPase"); assertTrue(FarmeoDeEquipo.cazaSolo("GrinSluner"))
    }

    @Test fun `quien muere cazando su zona sigue en su zona - lo que cambia es el mapa (v1_378)`() {
        val (caza, comps) = cazandoLosCuatro()
        caza.zonas()
        val grin = comps[1]
        // Hasta la v1.377, a la segunda muerte en una hora volvía con Draus por 6 h en ese mapa.
        assertFalse(Autopiloto.memoria.peligroso(TORRE, 0.0))
        repeat(3) {
            (grin.leer("a") as Acompanante).aplicar(Evento.Muerte(TORRE))
            caza.llamar("alMorirAcompanante", grin, TORRE)
            caza.poner("cazaZonasEn", 0L); caza.zonas()
            assertEquals(setOf("SandSliner", "GrinSluner"), FarmeoDeEquipo.zonasDelPase!!.zonas.farmean)
            assertEquals(EditarConfig.FARMAR, FarmeoDeEquipo.modoDe("GrinSluner", true))
        }
        assertFalse(registro(), "vuelve a cazar con el grupo" in registro() || "vuelven a cazar juntos" in registro())
        // Sus muertes cuentan como las del grupo: el autopiloto toma ese mapa por peligroso y elige otro.
        assertTrue(Autopiloto.memoria.peligroso(TORRE, 0.0))
    }

    // ── Lo medido y el equipo ──

    @Test fun `lo que se mide cazando cada uno en su zona va aparte`() {
        val (caza, _) = cazandoLosCuatro()
        val juntos = Registro.perfilGrupoHistorial()!!
        assertEquals(Registro.perfilDelGrupo(), juntos)
        caza.zonas()
        for (a in Acompanantes.lista) FarmeoDeEquipo.modoDe(a.nombre, true)?.let { a.config = EditarConfig.modoNoGrupo(a.config!!, it == EditarConfig.FARMAR) }
        val enZonas = Registro.perfilGrupoHistorial()!!
        assertTrue(enZonas, enZonas.startsWith(Registro.perfilDelGrupo()!!) && enZonas.endsWith("|zonas:grinsluner,sandsliner"))
        // Lo que suma cada uno en la cuenta del autopiloto donde están, así: matan más y les toca menos EXP que juntos.
        fun aqui(): roidle.nucleo.CazaEnGrupo.Resultado { Autopiloto.llamar("calcularYa"); assertEquals("", Autopiloto.ultimoError); return Autopiloto.grupoAqui!! }
        val separados = aqui()
        assertEquals(FarmeoDeEquipo.zonasDelPase!!.zonas.abatesHora, separados.abatesHora, 1e-6)
        FarmeoDeEquipo.zonasDelPase = null
        val g = aqui()
        assertTrue("${separados.abatesHora} / ${g.abatesHora}", separados.abatesHora > g.abatesHora && separados.expHora.values.sum() < g.expHora.values.sum())
    }

    @Test fun `los conjuntos de quien caza su zona se miden con el solo`() {
        val (caza, _) = cazandoLosCuatro()
        Autopiloto.progresionEquipo = true
        val DE_FRICCO = listOf(2353, 2417, 2516)
        fun medida() = ConjuntosMedidos.deNombre("cacador-dex", "GrinSluner")?.get(DE_FRICCO)
        Preferencias.porSuCuentaCache = false
        Autopiloto.llamar("calcularYa"); assertEquals("", Autopiloto.ultimoError)
        assertTrue("en grupo, con su grupo", medida()!!.grupo)
        // Con «Farmear por mi cuenta», solo: así caza. Hasta la v1.373 no se medía de nuevo y un conjunto recién completado no se lo ponía.
        ConjuntosMedidos.olvidar()
        Preferencias.porSuCuentaCache = true; caza.zonas()
        Autopiloto.llamar("calcularYa"); assertEquals("", Autopiloto.ultimoError)
        assertFalse(medida()!!.grupo)
    }
}
