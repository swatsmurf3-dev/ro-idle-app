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
import roidle.nucleo.EntreTelefonos
import roidle.nucleo.EnMochila
import roidle.nucleo.EstadoBot
import roidle.nucleo.EstadoDeGrupo
import roidle.nucleo.Evento
import roidle.nucleo.GrupoDeLaLista
import roidle.nucleo.ListaDeGrupos
import roidle.nucleo.ListaDeMisiones
import roidle.nucleo.LoSuyo
import roidle.nucleo.Luchador
import roidle.nucleo.MedidorDeCombate
import roidle.nucleo.MiembroDeGrupo
import roidle.nucleo.Mision
import roidle.nucleo.Objetivo
import roidle.nucleo.Paso
import roidle.nucleo.PesosDeRunas
import roidle.nucleo.PlanDeFarmeo
import roidle.nucleo.QueLeToca
import roidle.nucleo.RecogidaDirigida
import roidle.nucleo.Red
import roidle.nucleo.Riesgo
import roidle.nucleo.Rol
import roidle.nucleo.Sesion
import roidle.nucleo.SkillDelBot
import roidle.nucleo.TablaDeTamanos
import roidle.nucleo.TusGrupos
import roidle.nucleo.TusGrupos.OtroTelefono

/**
 * v1.385 (Angel: «si pongo a 2 cuentas en un celular y otras 2 cuentas en el otro pero las 4 en un solo grupo y activo el farmear equipo, hacer misiones,
 * farmear cartas etc … cómo si fueran las 4 cuentas en un teléfono»; «el mapa del equipo igual con que 1 teléfono lo calculé estaría bien … talvez los
 * turnos serían en las misiones, el pase, farmeo de equipo y cartas etc»): la caza de uno de los dos teléfonos.
 *
 * El grupo de sus informes partido en dos: aquí Draus (Monje, va delante) y SandSliner (Bardo); en el otro teléfono, GrinSluner (Cazador) y MordeSlime
 * (Sacerdote). De esos dos la app de aquí solo sabe lo que le dice el juego: el nombre, la clase, el nivel, el HP y dónde están.
 */
class DosTelefonosEnLaCazaV385Test {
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
    private val OTRO = "gef_dun01"
    private val min = 60_000L
    private val d get() = Registro.datos

    private fun Any.campo(n: String) = generateSequence<Class<*>>(javaClass) { it.superclass }.mapNotNull { c -> c.declaredFields.firstOrNull { it.name == n } }.firstOrNull()?.apply { isAccessible = true }
        ?: error("${javaClass.simpleName} no tiene «$n»")
    private fun Any.leer(n: String): Any? = campo(n).get(this)
    private fun Any.poner(n: String, v: Any?) = campo(n).set(this, v)
    private fun Any.llamar(n: String, vararg a: Any?): Any? = javaClass.declaredMethods.single { it.name == n && !it.isSynthetic }.apply { isAccessible = true }.invoke(this, *a)
    private fun registro() = Registro.bitacora(80)

    private val fuera = Autopiloto.fueraDeLaBuild; private val progresion = Autopiloto.progresionEquipo
    @Before fun antes() { deCero(); Autopiloto.fueraDeLaBuild = false; Autopiloto.progresionEquipo = false }
    @After fun despues() { deCero(); Autopiloto.fueraDeLaBuild = fuera; Autopiloto.progresionEquipo = progresion }
    private fun deCero() {
        do (Autopiloto.leer("hilo") as java.util.concurrent.ExecutorService).submit {}.get() while (Autopiloto.calculando)
        Autopiloto.ultimoError = ""
        ConOtroTelefono.olvidar()
        PesosDeRunas.olvidar(); ConjuntosMedidos.olvidar(); Autopiloto.memoria.olvidarMuertes()
        FarmeoDeEquipo.salida = null; FarmeoDeEquipo.enElMapa = false; FarmeoDeEquipo.zonasDelPase = null; FarmeoDeEquipo.paseEnElMapa = false; FarmeoDeEquipo.alSeguir = null
        FarmeoDeEquipo.junta = null; FarmeoDeEquipo.comoCazan = ""; FarmeoDeEquipo.recogida = ""; FarmeoDeEquipo.texto = ""; FarmeoDeEquipo.olvidarZonas()
        listOf("Draus", "SandSliner", "GrinSluner", "MordeSlime").forEach { FarmeoDeEquipo.restaurado(it) }
        RecogidaDirigida.sabido = RecogidaDirigida.MEDIDO; PlanDeFarmeo.saltaElTurno = true
        Preferencias.botinComunCache = true; Preferencias.expRepartidaCache = true; Preferencias.porSuCuentaCache = false
        Registro.nombrePersonaje = ""; Registro.config = null; Registro.mapaActual = ""; Registro.paso = Paso.DETENIDO; Registro.paseObjetivo = null; Registro.paseTexto = ""
        Registro.objetivoDeCarta = false; Registro.grupoMiembro = false; Registro.botin.vaciar(); Registro.piloto.cola.clear(); Registro.piloto.solas.clear(); Registro.pilotoTexto = ""
        Registro.misiones = null; Registro.grupo = null; Registro.mochila = emptyList(); Registro.skills = emptyList(); Registro.atributos = null; Registro.clase = null
        Registro.objetoBuscado = null; Registro.bot = null; Registro.medidor = MedidorDeCombate(); Registro.estados = emptyMap()
        (Registro.leer("parametros") as MutableMap<*, *>).clear(); (Registro.leer("lineas") as MutableCollection<*>).clear()
        Acompanantes.lista.clear(); Credenciales.poner("lugaresLeidos", null)
        with(Autopiloto) { modo = Autopiloto.Modo.AUTO; build = null; acciones = emptyList(); decisionMapa = null; estadoMapa = null; calculadoEn = 0L; roles = emptyMap()
            planesEquipo = emptyMap(); ultimoCambioDeMapa = 0L; cambioAMano = false; mapaFijado = null; formasDeCazar = null; mapaMasExp = null }
        Autopiloto.cambioComoCazan()
    }

    // ── El grupo ──

    private var n = 0
    private fun p(id: Int, donde: Long, refino: Int = 0, cantidad: Int = 1) = EnMochila(++n, id, 5, cantidad, donde, refino)
    private fun pz(id: Int, refino: Int = 0) = p(id, d.objeto(id)!!.equipo!!.donde.toLong(), refino)
    private val EDEN = Registro.datos.objetos.first { it.nombre == "Uniforme del Edén IV" }.id
    private val POCIONES = """"sobrevivencia":{"pocoesHp":{"itens":[504,503,505],"abaixoDe":50,"auto":false}}"""
    private fun numeros(nivel: Int, suyos: Atributos, hp: Int, sp: Int, zeny: Long, mochila: List<EnMochila>, clase: String): Map<String, Long> {
        val l = Luchador.armar(nivel, suyos, hp, emptyMap(), mochila, d, clase, sumarEquipo = true, nivelClase = 50)
        val mas = listOf(l.atributos.str - suyos.str, l.atributos.agi - suyos.agi, l.atributos.vit - suyos.vit, l.atributos.int - suyos.int, l.atributos.dex - suyos.dex, l.atributos.luk - suyos.luk)
        return Atributos.NOMBRES.zip(mas).associate { (n, v) -> "$n extra" to v.toLong() } + mapOf("Nivel base" to nivel.toLong(), "Nivel de clase" to 50L,
            "HP máximo" to l.hpMax.toLong(), "SP máximo" to sp.toLong(), "Zeny" to zeny, "ATK" to (l.atkStatus + l.atkArma).toLong(), "ATK arma" to l.atkRefino.toLong(),
            "HIT" to l.hit.toLong(), "FLEE" to l.flee.toLong(), "ASPD" to l.amotionMs.toLong(), "DEF" to l.defEquipo.toLong(), "DEF VIT" to l.defVit.toLong())
    }
    private fun config(modo: String = EditarConfig.SEGUIR, ataque: Int? = null, copia: Boolean = false) = JSONObject("""{"cacar":true,"modoNoGrupo":"$modo","copiarCacaDoLider":$copia,
        "coleta":{"ligada":true,"raio":20,"ignorar":[]},"skills":{"geral":[${ataque?.let { """{"skillId":$it,"nivel":"aprendido"}""" }.orEmpty()}]},$POCIONES}""")
    private fun build(id: String) = d.builds.first { it.id == id }

    /** Quien va delante aquí, en [mapa]. */
    private fun draus(mapa: String = TORRE) {
        val puesto = listOf(p(1807, 2, 10), p(2103, 32, 5), pz(EDEN), pz(2571), p(2404, 64, 7), pz(5005), p(2618, 8), p(2618, 128))
        val suyos = Atributos(85, 70, 15, 15, 35, 1)
        Registro.nombrePersonaje = "Draus"; Registro.clase = 15; Registro.atributos = suyos; Registro.mochila = puesto; Registro.config = config()
        Autopiloto.build = build("monge-combo"); Registro.bot = EstadoBot.leer("""{"tipo":"resposta","ok":true,"ligado":true}""")!!
        for ((k, v) in numeros(86, suyos, 6000, 602, 1_200_000, puesto, "Monk")) Registro.aplicar(Evento.Parametro(k, v))
        Registro.paso = Paso.CAZANDO; Registro.mapaActual = mapa
    }
    private fun sand(mapa: String = TORRE) = Acompanante(0).apply {
        val puesto = listOf(p(1918, 2, 7), p(2103, 32, 8), pz(EDEN), pz(2571), pz(2418, 1), pz(2224, 10), pz(2270), p(2618, 8), p(2608, 128), p(1772, 32768, cantidad = 3000))
        val suyos = Atributos(1, 68, 32, 45, 75, 1)
        nombre = "SandSliner"; claseId = 19; atributos = suyos; mochila = puesto; build = build("bardo-aspd"); skills = listOf(SkillDelBot(316, "", "Ataque Musical", 1, true))
        config = config(ataque = 316); farmarPorConta = true
        for ((k, v) in numeros(85, suyos, 5000, 1015, 300_000, puesto, "Bard")) aplicar(Evento.Parametro(k, v))
        paso = Paso.CAZANDO; botLigado = true; this.mapa = mapa
    }

    private val niveles = mapOf("Draus" to 86, "SandSliner" to 85, "GrinSluner" to 95, "MordeSlime" to 94)
    private val clases = mapOf("Draus" to 15, "SandSliner" to 19, "GrinSluner" to 11, "MordeSlime" to 8)
    private val hps = mapOf("Draus" to 6000, "SandSliner" to 5000, "GrinSluner" to 7200, "MordeSlime" to 6400)
    /** El grupo como lo cuenta el juego, con la corona en [lider]; [fuera], desconectados; [muertos], tirados. */
    private fun grupo(lider: String, mapa: String = TORRE, fuera: Set<String> = emptySet(), muertos: Set<String> = emptySet(), exp: Int = 1, itens: Int = 1,
                      quienes: Collection<String> = niveles.keys, dondeEsta: Map<String, String> = emptyMap()) = EstadoDeGrupo(true, lider == "Draus", quienes.mapIndexed { i, q ->
        MiembroDeGrupo(q, dondeEsta[q] ?: mapa, q !in fuera, q !in muertos, q == lider, q == "Draus", i + 1L, niveles.getValue(q), 1, i + 11L, clases.getValue(q), hps.getValue(q))
    }, exp, itens)

    /** El teléfono, con sus dos cuentas en el grupo 1 repartido en dos. */
    private inner class Telefono(val otro: OtroTelefono, porSuCuenta: Boolean = false) {
        val caza = Caza(AlmacenesEnArchivos(tmp.root), LadoDeMentira())
        val s = cazando()
        val sand = sand()
        val c: Any = companero(sand)
        val suSesion get() = c.leer("sesion") as Sesion
        var reloj = 5_000_000L
        init {
            listOf("Draus", "SandSliner").forEachIndexed { i, quien -> Credenciales.guardarCuenta(caza, i, Cuenta("u$i", "c", quien)) }
            repartir(otro)
            Preferencias.guardarPorSuCuenta(caza, porSuCuenta)
            draus(); Acompanantes.lista += sand
            caza.poner("sesion", s)
            @Suppress("UNCHECKED_CAST") (caza.leer("companeros") as MutableList<Any>).add(c)
            caza.poner("nombrePrincipal", "Draus")
            listOf(s to "Draus", suSesion to "SandSliner").forEach { (x, quien) ->
                x.poner("elegido", roidle.nucleo.Personaje(11, 0, quien, clases.getValue(quien), niveles.getValue(quien), 50, 0, "$TORRE.gat", 1, 1, 1, 1, 1, 1)) }
            caza.llamar("aplicarGrupo")
        }
        fun repartir(otro: OtroTelefono) = Preferencias.guardarReparto(caza, TusGrupos.Reparto(listOf(1, 1, TusGrupos.APAGADA, TusGrupos.APAGADA, TusGrupos.APAGADA, TusGrupos.APAGADA),
            (1..TusGrupos.GRUPOS).map { if (it == 1) TusGrupos.Grupo(1, "Los Pibes", otroTelefono = otro, contrasena = "445566") else TusGrupos.Grupo(it) }))
        /** El juego manda [g] y pasa un segundo de la caza. */
        fun ve(g: EstadoDeGrupo?, pasan: Long = 1000) {
            reloj += pasan
            Registro.grupo = g; s.poner("estadoGrupo", g); s.poner("ahora", reloj)
            enOtro(s).alVer(s.configDeGrupo, g, reloj)
            caza.llamar("revisarOtroTelefono", s)
        }
        /** Lo que su sesión sabe del grupo de los dos teléfonos. */
        fun enOtro(x: Sesion) = x.leer("grupo")!!.leer("enOtro") as EntreTelefonos
        fun misiones() = Registro.pilotoTexto
        /** Lo que se le mandó guardar al bot de Draus o de SandSliner; null si nada. */
        fun guardo(x: Sesion) = (x.leer("configEnviada") as JSONObject?).also { x.poner("configEnviada", null); x.poner("aplicarEnCurso", 0L); x.poner("configEnCola", null) }
        /** La config que se mandó queda guardada en el juego. */
        fun quedaGuardado() {
            guardo(s)?.let { Registro.config = JSONObject(it.toString()) }; guardo(suSesion)?.let { sand.config = JSONObject(it.toString()) }
        }
        fun haceRato(ms: Long) = ConOtroTelefono.poner("desde", System.currentTimeMillis() - ms)
    }
    private fun cazando() = Sesion(sinRed, TablaDeTamanos.delRecurso()) {}.apply { poner("paso", Paso.CAZANDO); poner("conectada", true); poner("conexion", 1) }
    private fun companero(a: Acompanante): Any =
        Class.forName("roidle.app.Caza\$Companero").declaredConstructors.first { it.parameterCount == 4 }.apply { isAccessible = true }
            .newInstance(a, cazando(), RedOkHttp({ it.run() }, {}, { _, _ -> }, { _, _, _ -> }), Cuenta("u", "c", a.nombre))

    // ── El grupo de las cuentas de aquí ──

    @Test fun `cada cuenta de aqui busca el grupo con su nombre y su contrasena, y sabe quienes son de este telefono`() {
        val t = Telefono(OtroTelefono.SE_UNE)
        for (x in listOf(t.s, t.suSesion)) {
            val c = x.configDeGrupo
            assertTrue(c.compartido); assertTrue(c.loLlevaElOtro)
            assertEquals(listOf("Los Pibes", "445566", "Draus"), listOf(c.nombre, c.contrasena, c.cabeza))
            assertEquals(setOf("Draus", "SandSliner"), c.deAqui)
        }
        // Sin el otro teléfono, como siempre.
        t.repartir(OtroTelefono.NO); t.caza.llamar("aplicarGrupo")
        assertFalse(t.s.configDeGrupo.compartido); assertFalse(t.suSesion.configDeGrupo.compartido)
        // Con quien va delante jugada a mano en el navegador el mapa lo eliges tú: tampoco.
        t.repartir(OtroTelefono.LLEVA); t.caza.llamar("aplicarGrupo"); assertTrue(t.s.configDeGrupo.compartido)
        t.caza.poner("ranurasExternas", setOf(0)); t.caza.llamar("aplicarGrupo")
        assertFalse(t.s.configDeGrupo.compartido)
    }

    @Test fun `la contrasena no sale en el registro ni en el diagnostico`() {
        val t = Telefono(OtroTelefono.SE_UNE)
        t.ve(grupo("GrinSluner")); t.haceRato(10 * min); t.ve(grupo("GrinSluner")); t.ve(grupo("Draus"))
        assertTrue(Registro.todo(), "Grupo en dos teléfonos · " in Registro.todo())
        assertFalse(Registro.todo(), "445566" in Registro.todo()); assertFalse(registro(), "445566" in registro())
    }

    @Test fun `a las que la app saco del grupo las invita el que lo lleva, hasta que vuelven`() {
        // Con las cuatro en este teléfono y sin el otro, quitaste a GrinSluner y a MordeSlime de la app: el líder los saca por desconectados.
        val t = Telefono(OtroTelefono.NO)
        t.caza.llamar("alEvento", Evento.SacadoDelGrupo("GrinSluner")); t.caza.llamar("alEvento", Evento.SacadoDelGrupo("MordeSlime"))
        assertEquals(setOf("GrinSluner", "MordeSlime"), Preferencias.sacadosDelGrupo(t.caza))
        t.caza.llamar("aplicarGrupo"); assertTrue(t.s.configDeGrupo.sacados.isEmpty())
        t.repartir(OtroTelefono.LLEVA); t.caza.llamar("aplicarGrupo")
        assertEquals(setOf("GrinSluner", "MordeSlime"), t.s.configDeGrupo.sacados)
        // Volvió una: a esa ya no se la invita más.
        t.ve(grupo("Draus", quienes = listOf("Draus", "SandSliner", "GrinSluner")))
        assertEquals(setOf("MordeSlime"), t.s.configDeGrupo.sacados); assertEquals(setOf("MordeSlime"), Preferencias.sacadosDelGrupo(t.caza))
        // Pasado un mes no se insiste.
        assertTrue(Preferencias.sacadosDelGrupo(t.caza, System.currentTimeMillis() + 31 * 86_400_000L).isEmpty())
    }

    // ── De quién es el mapa ──

    @Test fun `mientras lo lleva el otro telefono aqui no se elige mapa`() {
        val t = Telefono(OtroTelefono.SE_UNE)
        t.ve(grupo("GrinSluner"))
        assertEquals(QueLeToca.SEGUIR, ConOtroTelefono.leToca); assertEquals("GrinSluner", ConOtroTelefono.lider)
        assertTrue(Registro.grupoMiembro); assertFalse(Registro.eligeElMapa)
        assertFalse("sus compras, su forja y su almacén siguen", Registro.enGrupoAjeno)
        assertTrue(registro(), "Grupo en dos teléfonos: lo lleva GrinSluner, en el otro teléfono; las cuentas de aquí siguen a su grupo." in registro())
        Autopiloto.llamar("calcularYa")
        assertEquals("", Autopiloto.ultimoError)
        assertNull("no compara mapas", Autopiloto.decisionMapa); assertTrue(Autopiloto.acciones.none { it is Autopiloto.Accion.Mapa })
        assertEquals("Mapa: lo elige GrinSluner, en el otro teléfono.", Autopiloto.estadoMapa)
        // Lo mismo la vuelta siguiente: no se anota otra vez.
        val antes = registro(); t.ve(grupo("GrinSluner")); assertEquals(antes, registro())
        // Le toca el turno, y solo para lo suyo: el mapa de siempre lo sigue calculando el otro.
        t.ve(grupo("Draus"))
        assertEquals(QueLeToca.LO_SUYO, ConOtroTelefono.leToca); assertFalse(Registro.grupoMiembro); assertFalse(Registro.eligeElMapa)
        Autopiloto.llamar("calcularYa")
        assertTrue(Autopiloto.estadoMapa!!, Autopiloto.estadoMapa!!.startsWith("Mapa: el de siempre lo calcula el otro teléfono"))
        assertTrue(Autopiloto.acciones.none { it is Autopiloto.Accion.Mapa })
        // El otro teléfono se apaga: todo se decide aquí.
        t.ve(grupo("Draus", fuera = setOf("GrinSluner", "MordeSlime")))
        assertEquals(QueLeToca.TODO, ConOtroTelefono.leToca); assertTrue(Registro.eligeElMapa)
        Autopiloto.llamar("calcularYa"); assertNotNull(Autopiloto.decisionMapa)
    }

    @Test fun `el que lo lleva elige el mapa contando con las cuatro`() {
        val t = Telefono(OtroTelefono.LLEVA)
        t.ve(grupo("Draus"))
        assertEquals(QueLeToca.TODO, ConOtroTelefono.leToca); assertTrue(Registro.eligeElMapa)
        Autopiloto.llamar("calcularYa"); assertEquals("", Autopiloto.ultimoError)
        assertEquals(setOf("Draus", "SandSliner", "GrinSluner", "MordeSlime"), Autopiloto.roles.keys)
        assertEquals(Rol.APOYO, Autopiloto.roles.getValue("MordeSlime").rol)
        assertEquals(Rol.DISTANCIA, Autopiloto.roles.getValue("GrinSluner").rol)
        val (con, integrantes) = Autopiloto.grupoParaFarmear(Registro.luchador()!!)!!
        assertEquals(setOf("Draus", "SandSliner", "GrinSluner", "MordeSlime"), con.map { it.nombre }.toSet())
        assertFalse("sus piezas las busca su teléfono", integrantes.first { it.nombre == "GrinSluner" }.buscaPiezas)
        // El mapa rinde más con las cuatro que con las dos de aquí.
        val deLasCuatro = Autopiloto.decisionMapa!!.opciones.first()
        ConOtroTelefono.olvidar(); Registro.grupo = grupo("Draus", quienes = listOf("Draus", "SandSliner"))
        Autopiloto.llamar("calcularYa")
        val deLasDos = Autopiloto.decisionMapa!!.opciones.first()
        assertTrue("${deLasCuatro.esperado} > ${deLasDos.esperado}", deLasCuatro.esperado > deLasDos.esperado * 1.2)
    }

    @Test fun `las reglas son las del que lleva el grupo`() {
        val t = Telefono(OtroTelefono.SE_UNE)
        assertTrue(Preferencias.expRepartidaCache && Preferencias.botinComunCache)
        // Allá se eligió «Quien recoge, gana» y sin repartir la EXP: los cálculos de aquí van con eso.
        t.ve(grupo("GrinSluner", exp = 0, itens = 0))
        assertFalse(Preferencias.expRepartidaCache); assertFalse(Preferencias.botinComunCache)
        assertEquals(false, t.caza.llamar("enBolsaComun"))
        t.repartir(OtroTelefono.NO); t.caza.llamar("aplicarGrupo")
        assertTrue(Preferencias.expRepartidaCache && Preferencias.botinComunCache)
        // El que lo lleva usa las suyas.
        val otro = Telefono(OtroTelefono.LLEVA)
        otro.ve(grupo("Draus", exp = 0, itens = 0))
        assertTrue(Preferencias.expRepartidaCache && Preferencias.botinComunCache)
    }

    // ── Qué le falta a las de aquí ──

    /** Una salida a buscar piezas a [OTRO]. */
    private fun salida() = PlanDeFarmeo.Salida(OTRO, PlanDeFarmeo.Modo.GRUPO, emptyList(), emptySet(), emptyMap(), emptyList(), 500.0, Riesgo.SEGURO, 1077)

    private fun Telefono.falta(): Pair<*, *>? = caza.llamar("loSuyoAhora", s, System.currentTimeMillis()) as Pair<*, *>?

    @Test fun `dice si a las de aqui les falta algo, y en un mandado no cambia de idea`() {
        val t = Telefono(OtroTelefono.SE_UNE)
        Preferencias.guardarPaseActivo(t.caza, false)
        t.ve(grupo("Draus"))
        // Con las misiones encendidas espera a mirarlas; sin nada pendiente, a los 90 segundos lo dice.
        assertNull(t.falta())
        t.haceRato(100_000)
        assertEquals(LoSuyo.NADA to "", t.falta())
        assertFalse(t.caza.leer("conAlgoSuyo") as Boolean)
        // Una salida a buscar piezas.
        FarmeoDeEquipo.salida = salida()
        assertEquals(LoSuyo.ALGO to "busca equipo en ${d.mapas[OTRO]!!.nombre}", t.falta())
        t.ve(grupo("Draus")); assertTrue(t.caza.leer("conAlgoSuyo") as Boolean)
        // Compra pociones o viaja: vale lo último que se dijo (si no, el turno se acabaría en cada compra).
        t.s.poner("cazarAlLlegar", OTRO); assertNull(t.falta())
        t.ve(grupo("Draus")); assertTrue(t.caza.leer("conAlgoSuyo") as Boolean)
        t.s.poner("cazarAlLlegar", null); FarmeoDeEquipo.salida = null
        // El pase, una carta y las misiones.
        t.caza.poner("paseEnCurso", true); Registro.paseObjetivo = 1002
        assertEquals("hace el Pase de Batalla", t.falta()!!.second)
        Registro.objetivoDeCarta = true; assertEquals(LoSuyo.ALGO to "farmea cartas", t.falta())
        t.caza.poner("paseEnCurso", false); Registro.paseObjetivo = null; Registro.objetivoDeCarta = false
        // «Farmear el equipo» todavía mide lo que valen sus piezas: no se sabe.
        Preferencias.guardarFarmearEquipo(t.caza, true)
        FarmeoDeEquipo.texto = PlanDeFarmeo.TODAVIA_MIDO; assertNull(t.falta())
        t.haceRato(5 * min); assertEquals("no lo espera más de 4 minutos", LoSuyo.NADA to "", t.falta()); t.haceRato(100_000)
        FarmeoDeEquipo.texto = "Por farmear: nada que valga la pena."; assertEquals(LoSuyo.NADA to "", t.falta())
    }

    // ── La lista del líder ──

    @Test fun `siguiendo al otro telefono cazan lo mismo que su lider, y despues vuelve cada uno a lo suyo`() {
        val t = Telefono(OtroTelefono.SE_UNE)
        fun copian() = listOf(Registro.config!!, t.sand.config!!).map { EditarConfig.copiaLaCazaDelLider(it) }
        t.ve(grupo("GrinSluner")); t.caza.llamar("ponerLaCopia", t.c)
        assertNull("recién empieza: puede ser un turno que se devuelve enseguida", t.guardo(t.s)); assertNull(t.guardo(t.suSesion))
        t.haceRato(3 * min)
        t.ve(grupo("GrinSluner")); assertEquals(true, t.caza.llamar("ponerLaCopia", t.c)); t.quedaGuardado()
        assertEquals(listOf(true, true), copian())
        assertTrue(registro(), "[SandSliner] Grupo en dos teléfonos: caza lo mismo que GrinSluner («Copiar la caza del líder»)." in registro())
        // Ya está: no se manda otra vez.
        t.ve(grupo("GrinSluner")); assertEquals(false, t.caza.llamar("ponerLaCopia", t.c)); assertNull(t.guardo(t.s))
        // El turno de este, mientras mira si les falta algo: como está.
        t.ve(grupo("Draus")); assertEquals(false, t.caza.llamar("ponerLaCopia", t.c)); assertNull(t.guardo(t.s))
        // Les falta algo y van a eso: cada uno con su lista.
        FarmeoDeEquipo.salida = salida()
        t.ve(grupo("Draus")); assertEquals(true, t.caza.llamar("ponerLaCopia", t.c)); t.quedaGuardado()
        assertEquals(listOf(false, false), copian())
        assertTrue(registro(), "[Draus] Grupo en dos teléfonos: vuelve a su propia lista de monstruos («Copiar la caza del líder», apagada)." in registro())
    }

    @Test fun `si la encendiste tu en el juego no se toca, y al dejar los dos telefonos vuelve lo que puso la app`() {
        val t = Telefono(OtroTelefono.SE_UNE)
        t.sand.config = config(ataque = 316, copia = true)
        t.ve(grupo("GrinSluner")); t.haceRato(3 * min)
        t.ve(grupo("GrinSluner")); assertEquals(false, t.caza.llamar("ponerLaCopia", t.c)); t.quedaGuardado()
        assertTrue(EditarConfig.copiaLaCazaDelLider(Registro.config!!))
        // Quitas el otro teléfono: a Draus se la apaga (la puso la app) y a SandSliner no (la encendiste tú).
        t.repartir(OtroTelefono.NO); t.caza.llamar("aplicarGrupo")
        assertFalse(ConOtroTelefono.enDos)
        t.ve(grupo("Draus")); assertEquals(false, t.caza.llamar("ponerLaCopia", t.c)); t.quedaGuardado()
        assertFalse(EditarConfig.copiaLaCazaDelLider(Registro.config!!)); assertTrue(EditarConfig.copiaLaCazaDelLider(t.sand.config!!))
    }

    // ── «Farmear por mi cuenta» ──

    @Test fun `con Farmear por mi cuenta cazan su zona del mapa que eligio el otro`() {
        val t = Telefono(OtroTelefono.SE_UNE, porSuCuenta = true)
        Registro.bot = EstadoBot.leer("""{"tipo":"resposta","ok":true,"ligado":true,"capacidades":{"farmarPorConta":true}}""")!!
        Registro.bot!!.farmarPorConta.let { assertEquals("el Bot lo ofrece", true, it) }
        t.ve(grupo("GrinSluner"))
        val z = FarmeoDeEquipo.alSeguir!!
        assertEquals(TORRE, z.mapa); assertTrue(z.farmean.toString(), "SandSliner" in z.farmean && z.farmean.none { it in setOf("GrinSluner", "MordeSlime") })
        assertEquals(EditarConfig.FARMAR, FarmeoDeEquipo.modoDe("SandSliner", true)); assertEquals("cualquier monstruo del mapa", null, FarmeoDeEquipo.filtroDe("SandSliner"))
        // Su líder sale un momento a la tienda: siguen en su zona; si tarda, vuelven con él.
        t.ve(grupo("GrinSluner", dondeEsta = mapOf("GrinSluner" to "prontera"))); assertEquals(TORRE, FarmeoDeEquipo.alSeguir?.mapa)
        t.caza.poner("suLiderCazandoEn", System.currentTimeMillis() - 4 * min)
        t.ve(grupo("GrinSluner", dondeEsta = mapOf("GrinSluner" to "prontera"))); assertNull(FarmeoDeEquipo.alSeguir)
        assertEquals(EditarConfig.SEGUIR, FarmeoDeEquipo.modoDe("SandSliner", false))
        // Cambia de mapa: su zona es la del nuevo.
        t.ve(grupo("GrinSluner", mapa = OTRO)); assertEquals(OTRO, FarmeoDeEquipo.alSeguir!!.mapa)
        // El turno de este: mientras mira, siguen en su zona (nadie se mueve); si les falta algo, van con el grupo.
        t.ve(grupo("Draus", mapa = OTRO)); assertNotNull(FarmeoDeEquipo.alSeguir)
        t.caza.poner("conAlgoSuyo", true); t.caza.llamar("suZonaAlSeguir", System.currentTimeMillis()); assertNull(FarmeoDeEquipo.alSeguir)
        // Con «En grupo», nadie se separa.
        Preferencias.guardarPorSuCuenta(t.caza, false)
        t.ve(grupo("GrinSluner")); assertNull(FarmeoDeEquipo.alSeguir)
    }

    // ── Las misiones ──

    private fun cazar(id: String, mapa: String, mob: Int, van: Long = 3) = Mision(id, "Cazar en $mapa", "", "", "em-andamento", true, false, true, false, 0, "",
        null, listOf(Objetivo("matar-$mob", "Derrota 30", van, 30, mapa, d.mapas[mapa]?.nombre, null)), emptyList())
    private fun entregar(id: String) = Mision(id, "Lista", "", "", "em-andamento", true, true, true, false, 0, "",
        null, listOf(Objetivo("matar-1002", "Derrota 10", 10, 10, "prt_fild08", null, null)), emptyList())
    private fun lista(vararg m: Mision) = ListaDeMisiones(m.toList(), null, m.size)

    @Test fun `las misiones de cazar esperan su turno y lo demas sigue`() {
        val t = Telefono(OtroTelefono.SE_UNE)
        Registro.misiones = lista(cazar("m1", OTRO, 1077), cazar("m2", "pay_dun01", 1015))
        Registro.piloto.cola += listOf("m1", "m2")
        t.ve(grupo("GrinSluner"))
        t.caza.llamar("pilotear", t.s)
        // No viaja, no cambia la cola y dice por qué.
        assertNull(t.s.leer("cazarAlLlegar")); assertEquals(listOf("m1", "m2"), Registro.piloto.cola.toList())
        assertTrue(t.misiones(), t.misiones().endsWith("lo caza el grupo en ${d.mapas[OTRO]!!.nombre} cuando sea el turno de este teléfono (ahora el grupo lo lleva GrinSluner)"))
        assertNull(t.caza.leer("mapaDelPiloto")); assertNull(Registro.objetoBuscado); assertFalse(Registro.cazaPorObjetivo())
        // Con una lista para entregar, la entrega aunque no le toque: eso no mueve al grupo.
        Registro.misiones = lista(cazar("m1", OTRO, 1077), entregar("m2"))
        t.caza.llamar("pilotear", t.s)
        assertEquals("Entregando «Lista».", t.misiones()); assertEquals(listOf("m1", "m2"), Registro.piloto.cola.toList())
        // Donde ya cazan con el grupo, avanza con él.
        Registro.misiones = lista(cazar("m1", TORRE, 1269))
        t.caza.llamar("pilotear", t.s)
        assertTrue(t.misiones(), t.misiones().endsWith("lo caza con el grupo en ${d.mapas[TORRE]!!.nombre}")); assertNull(t.s.leer("cazarAlLlegar"))
        // Le toca el turno: sale enseguida.
        Registro.misiones = lista(cazar("m1", OTRO, 1077))
        t.ve(grupo("Draus"))
        assertEquals(OTRO, roidle.nucleo.Lugar.base(t.s.leer("cazarAlLlegar") as String)); assertEquals(OTRO, t.caza.leer("mapaDelPiloto"))
        t.s.poner("cazarAlLlegar", null); t.s.poner("canalPedido", null)
        assertEquals(LoSuyo.ALGO to "hace misiones en ${d.mapas[OTRO]!!.nombre}", t.falta())
        assertTrue(Registro.cazaPorObjetivo())
    }

    @Test fun `el pase, el equipo y las cartas esperan su turno y lo dicen`() {
        val t = Telefono(OtroTelefono.SE_UNE)
        Preferencias.guardarPaseActivo(t.caza, true); Preferencias.guardarFarmearEquipo(t.caza, true)
        FarmeoDeEquipo.salida = salida()
        t.ve(grupo("GrinSluner"))
        t.caza.llamar("pasear", t.s)
        val espera = "Ahora el grupo lo lleva GrinSluner, en el otro teléfono: sigo cuando sea el turno de este."
        assertNull(FarmeoDeEquipo.salida); assertEquals(espera, Registro.paseTexto)
        t.caza.llamar("pasear", t.s)
        assertEquals(espera, FarmeoDeEquipo.texto)
    }

    // ── Las cuentas del otro teléfono, sin nadie más aquí ──

    @Test fun `con una sola cuenta aqui el farmeo del equipo sale igual, con las del otro telefono`() {
        val t = Telefono(OtroTelefono.LLEVA)
        Acompanantes.lista.clear(); (t.caza.leer("companeros") as MutableList<*>).clear()
        Preferencias.guardarFarmearEquipo(t.caza, true)
        val yo = Registro.luchador()!!
        fun sale() { t.caza.poner("farmeoEvaluadoEn", 0L); t.caza.llamar("farmearEquipo", t.s, emptyList<Any>(), yo, 85) }
        // Sola del todo, no: es con el grupo.
        Registro.grupo = null; sale()
        assertTrue(FarmeoDeEquipo.texto, FarmeoDeEquipo.texto.startsWith("Es con el grupo: no hay otras cuentas cazando con Draus"))
        t.ve(grupo("Draus", quienes = listOf("Draus", "GrinSluner", "MordeSlime"))); sale()
        assertFalse(FarmeoDeEquipo.texto, "Es con el grupo" in FarmeoDeEquipo.texto || "Esperando" in FarmeoDeEquipo.texto)
        // El mapa de la carta, del pase y de las misiones de relleno cuenta con ellas.
        val conEllas = t.caza.llamar("grupoPara", yo, emptyList<Any>()) as List<*>
        assertEquals(3, conEllas.size)
        ConOtroTelefono.olvidar(); assertNull(t.caza.llamar("grupoPara", yo, emptyList<Any>()))
    }

    // ── Al morir ──

    @Test fun `siguiendo al otro telefono, al revivir vuelve con el grupo, y sus muertes no cuentan para lo de aqui`() {
        val t = Telefono(OtroTelefono.SE_UNE)
        t.ve(grupo("GrinSluner"))
        assertNull(t.caza.llamar("destinoTrasMorirPrincipal", TORRE, t.s))
        Registro.piloto.cola += "m1"; Registro.misiones = lista(cazar("m1", TORRE, 1269))
        t.caza.llamar("alMorir", t.s, TORRE); t.caza.llamar("alMorir", t.s, TORRE); t.caza.llamar("alMorir", t.s, TORRE)
        assertEquals(listOf("m1"), Registro.piloto.cola.toList()); assertTrue((t.caza.leer("muertesDirigidas") as Map<*, *>).isEmpty())
    }

    @Test fun `en el mapa del pase cuenta tambien la muerte de una del otro telefono`() {
        val t = Telefono(OtroTelefono.LLEVA)
        t.ve(grupo("Draus"))
        val yo = Registro.luchador()!!
        val g = Autopiloto.grupoParaFarmear(yo)!!.first
        val m = roidle.nucleo.PilotoDelPase.juntos(1189, TORRE, emptyList(), g, d, null, true, Registro.calibracion)!!
        t.caza.poner("paseEnCurso", true); t.caza.poner("paseMapa", m); t.caza.poner("paseMob", 1189); Registro.paseObjetivo = 1189
        t.s.poner("mapa", "$TORRE.gat")
        fun anotadas() = (t.caza.leer("muertesDirigidas") as Map<*, *>).values.sumOf { (it as Collection<*>).size }
        t.ve(grupo("Draus", muertos = setOf("GrinSluner"))); assertEquals(registro(), 1, anotadas())
        // Sigue en el suelo: es la misma.
        t.ve(grupo("Draus", muertos = setOf("GrinSluner"))); assertEquals(1, anotadas())
        // Una que no estaba en el mapa del grupo (volvía de la tienda) no cuenta.
        t.ve(grupo("Draus")); t.ve(grupo("Draus", muertos = setOf("MordeSlime"), dondeEsta = mapOf("MordeSlime" to OTRO))); assertEquals(1, anotadas())
        // La segunda en una hora cazando lo mismo: se deja, como si fuera una de aquí.
        t.ve(grupo("Draus")); t.ve(grupo("Draus", muertos = setOf("GrinSluner")))
        assertTrue(registro(), "Pase: el grupo murió (la última, GrinSluner) 2 veces en ${d.mapas[TORRE]!!.nombre}" in registro())
    }

    // ── El nivel ──

    @Test fun `la que no entra por su nivel caza aparte y lo sigue probando`() {
        val t = Telefono(OtroTelefono.SE_UNE)
        t.ve(grupo("GrinSluner"))
        // Lo que hace el reloj cada segundo con SandSliner.
        fun aparte(g: EstadoDeGrupo?): Boolean {
            t.sand.grupo = g; t.suSesion.poner("estadoGrupo", g); t.suSesion.poner("ahora", t.reloj)
            t.c.poner("atrasado", t.caza.llamar("atrasadoParaElReparto", t.c, null)); return t.c.leer("atrasado") as Boolean
        }
        val sinGrupo = EstadoDeGrupo(false, false, emptyList(), null, null)
        fun enLaLista(vararg l: GrupoDeLaLista) = t.enOtro(t.suSesion).alVerLista(t.suSesion.configDeGrupo, ListaDeGrupos(l.toList()), 0, "SandSliner", t.reloj)
        val losPibes = GrupoDeLaLista(701, "Los Pibes", "GrinSluner", true, false, listOf("GrinSluner"), puede = false, recusa = "fora-da-faixa", nivelMin = 90, nivelMax = 99)
        assertFalse(aparte(grupo("GrinSluner")))
        assertFalse("todavía lo busca", aparte(sinGrupo))
        enLaLista(losPibes)
        assertTrue(aparte(sinGrupo))
        assertTrue(registro(), "[SandSliner] El grupo de los dos teléfonos no acepta su nivel: caza por su cuenta y lo sigue probando." in registro())
        // No queda «aparte» del grupo (dejaría de probar) ni quien va delante la cuenta con las que cazan con el grupo.
        t.caza.llamar("aplicarGrupo")
        assertTrue(t.s.configDeGrupo.aparte.isEmpty()); assertTrue(t.suSesion.configDeGrupo.compartido)
        // Entre un intento y el siguiente no vuelve con el grupo un segundo.
        enLaLista()
        assertTrue(aparte(sinGrupo))
        // Subió de nivel y entró: con el grupo.
        assertFalse(aparte(grupo("GrinSluner")))
        assertTrue(registro(), "[SandSliner] Ya entró al grupo de los dos teléfonos: caza con él." in registro())
    }

    // ── Los objetos de EXP ──

    @Test fun `los objetos de EXP se usan tambien en el mapa que eligio el otro, si da casi tanta como el mejor`() {
        // El mejor por la EXP, como lo elige el que lo lleva con un Manual de experiencia en la mochila de Draus.
        fun conManual() { Registro.mochila = Registro.mochila + p(roidle.nucleo.BonoDeExp.MANUAL, 0); Registro.aplicar(Evento.Parametro("EXP base siguiente", 9_000_000)) }
        val lleva = Telefono(OtroTelefono.LLEVA); conManual()
        lleva.ve(grupo("Draus")); Autopiloto.llamar("calcularYa"); assertEquals("", Autopiloto.ultimoError)
        val mejor = Autopiloto.decisionMapa!!.opciones.first().mapa
        deCero()
        val t = Telefono(OtroTelefono.SE_UNE); conManual()
        fun enElDeAlla(mapa: String): Any? {
            Registro.mapaActual = mapa; t.sand.mapa = mapa; t.s.poner("mapa", "$mapa.gat"); t.ve(grupo("GrinSluner", mapa = mapa))
            Autopiloto.llamar("calcularYa"); assertEquals("", Autopiloto.ultimoError)
            return t.caza.llamar("mapaParaLaExp", null)
        }
        Autopiloto.calculadoEn = System.currentTimeMillis()
        assertEquals(d.mapas[mejor]!!.nombre, enElDeAlla(mejor))
        assertNull("casi sin EXP para su nivel", enElDeAlla("prt_fild08"))
        // Sin nada de EXP que gastar no se compara.
        Registro.mochila = Registro.mochila.dropLast(1)
        assertNull(enElDeAlla(mejor))
    }
}
