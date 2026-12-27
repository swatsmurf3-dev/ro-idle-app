package roidle.app

import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Rule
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
import roidle.nucleo.ListaDeMisiones
import roidle.nucleo.Luchador
import roidle.nucleo.MedidorDeCombate
import roidle.nucleo.MiembroDeGrupo
import roidle.nucleo.Mision
import roidle.nucleo.Objetivo
import roidle.nucleo.Paso
import roidle.nucleo.PesosDeRunas
import roidle.nucleo.PlanDeFarmeo
import roidle.nucleo.RecogidaDirigida
import roidle.nucleo.Red
import roidle.nucleo.Riesgo
import roidle.nucleo.Sesion
import roidle.nucleo.SkillDelBot
import roidle.nucleo.TablaDeTamanos
import roidle.nucleo.TusGrupos
import roidle.nucleo.TusGrupos.OtroTelefono

/**
 * El teléfono de las pruebas de un grupo en dos (v1.385): el grupo de los informes de Angel partido en dos. Aquí Draus (Monje, va delante) y SandSliner
 * (Bardo); en el otro teléfono, GrinSluner (Cazador) y MordeSlime (Sacerdote).
 */
abstract class DosTelefonos {
    @get:Rule val tmp = TemporaryFolder()

    private class LadoDeMentira : LadoDeLaCaza {
        override fun enCurso(texto: String): Boolean = true
        override fun avisar(id: Int, titulo: String, texto: String) {}
        override fun despierto(si: Boolean) {}
        override fun termino() {}
        override fun alReloj(tranquilo: Boolean) {}
        override fun alertaDeCuenta(e: Evento.AlertaDeCuenta, quien: String): Pair<String, String>? = null
    }
    protected val sinRed = object : Red {
        override fun abrir(url: String): Int = 1
        override fun enviar(conexion: Int, datos: ByteArray) {}
        override fun cerrar(conexion: Int) {}
    }

    protected val TORRE = "alde_dun02"
    protected val OTRO = "gef_dun01"
    protected val min = 60_000L
    protected val d get() = Registro.datos

    protected fun Any.campo(n: String) = generateSequence<Class<*>>(javaClass) { it.superclass }.mapNotNull { c -> c.declaredFields.firstOrNull { it.name == n } }.firstOrNull()?.apply { isAccessible = true }
        ?: error("${javaClass.simpleName} no tiene «$n»")
    protected fun Any.leer(n: String): Any? = campo(n).get(this)
    protected fun Any.poner(n: String, v: Any?) = campo(n).set(this, v)
    protected fun Any.llamar(n: String, vararg a: Any?): Any? = javaClass.declaredMethods.single { it.name == n && !it.isSynthetic }.apply { isAccessible = true }.invoke(this, *a)
    protected fun registro() = Registro.bitacora(80)

    protected val fuera = Autopiloto.fueraDeLaBuild; private val progresion = Autopiloto.progresionEquipo
    @Before fun antesDeDos() { deCero(); Autopiloto.fueraDeLaBuild = false; Autopiloto.progresionEquipo = false }
    @After fun despuesDeDos() { deCero(); Autopiloto.fueraDeLaBuild = fuera; Autopiloto.progresionEquipo = progresion }
    protected fun deCero() {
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

    protected var n = 0
    protected fun p(id: Int, donde: Long, refino: Int = 0, cantidad: Int = 1) = EnMochila(++n, id, 5, cantidad, donde, refino)
    protected fun pz(id: Int, refino: Int = 0) = p(id, d.objeto(id)!!.equipo!!.donde.toLong(), refino)
    protected val EDEN = Registro.datos.objetos.first { it.nombre == "Uniforme del Edén IV" }.id
    protected val POCIONES = """"sobrevivencia":{"pocoesHp":{"itens":[504,503,505],"abaixoDe":50,"auto":false}}"""
    protected fun numeros(nivel: Int, suyos: Atributos, hp: Int, sp: Int, zeny: Long, mochila: List<EnMochila>, clase: String): Map<String, Long> {
        val l = Luchador.armar(nivel, suyos, hp, emptyMap(), mochila, d, clase, sumarEquipo = true, nivelClase = 50)
        val mas = listOf(l.atributos.str - suyos.str, l.atributos.agi - suyos.agi, l.atributos.vit - suyos.vit, l.atributos.int - suyos.int, l.atributos.dex - suyos.dex, l.atributos.luk - suyos.luk)
        return Atributos.NOMBRES.zip(mas).associate { (n, v) -> "$n extra" to v.toLong() } + mapOf("Nivel base" to nivel.toLong(), "Nivel de clase" to 50L,
            "HP máximo" to l.hpMax.toLong(), "SP máximo" to sp.toLong(), "Zeny" to zeny, "ATK" to (l.atkStatus + l.atkArma).toLong(), "ATK arma" to l.atkRefino.toLong(),
            "HIT" to l.hit.toLong(), "FLEE" to l.flee.toLong(), "ASPD" to l.amotionMs.toLong(), "DEF" to l.defEquipo.toLong(), "DEF VIT" to l.defVit.toLong())
    }
    protected fun config(modo: String = EditarConfig.SEGUIR, ataque: Int? = null, copia: Boolean = false) = JSONObject("""{"cacar":true,"modoNoGrupo":"$modo","copiarCacaDoLider":$copia,
        "coleta":{"ligada":true,"raio":20,"ignorar":[]},"skills":{"geral":[${ataque?.let { """{"skillId":$it,"nivel":"aprendido"}""" }.orEmpty()}]},$POCIONES}""")
    protected fun build(id: String) = d.builds.first { it.id == id }

    /** Quien va delante aquí, en [mapa]. */
    protected fun draus(mapa: String = TORRE) {
        val puesto = listOf(p(1807, 2, 10), p(2103, 32, 5), pz(EDEN), pz(2571), p(2404, 64, 7), pz(5005), p(2618, 8), p(2618, 128))
        val suyos = Atributos(85, 70, 15, 15, 35, 1)
        Registro.nombrePersonaje = "Draus"; Registro.clase = 15; Registro.atributos = suyos; Registro.mochila = puesto; Registro.config = config()
        Autopiloto.build = build("monge-combo"); Registro.bot = EstadoBot.leer("""{"tipo":"resposta","ok":true,"ligado":true}""")!!
        for ((k, v) in numeros(86, suyos, 6000, 602, 1_200_000, puesto, "Monk")) Registro.aplicar(Evento.Parametro(k, v))
        Registro.paso = Paso.CAZANDO; Registro.mapaActual = mapa
    }
    protected fun sand(mapa: String = TORRE) = Acompanante(0).apply {
        val puesto = listOf(p(1918, 2, 7), p(2103, 32, 8), pz(EDEN), pz(2571), pz(2418, 1), pz(2224, 10), pz(2270), p(2618, 8), p(2608, 128), p(1772, 32768, cantidad = 3000))
        val suyos = Atributos(1, 68, 32, 45, 75, 1)
        nombre = "SandSliner"; claseId = 19; atributos = suyos; mochila = puesto; build = build("bardo-aspd"); skills = listOf(SkillDelBot(316, "", "Ataque Musical", 1, true))
        config = config(ataque = 316); farmarPorConta = true
        for ((k, v) in numeros(85, suyos, 5000, 1015, 300_000, puesto, "Bard")) aplicar(Evento.Parametro(k, v))
        paso = Paso.CAZANDO; botLigado = true; this.mapa = mapa
    }

    protected val niveles = mapOf("Draus" to 86, "SandSliner" to 85, "GrinSluner" to 95, "MordeSlime" to 94)
    protected val clases = mapOf("Draus" to 15, "SandSliner" to 19, "GrinSluner" to 11, "MordeSlime" to 8)
    protected val hps = mapOf("Draus" to 6000, "SandSliner" to 5000, "GrinSluner" to 7200, "MordeSlime" to 6400)
    /** El grupo como lo cuenta el juego, con la corona en [lider]; [fuera], desconectados; [muertos], tirados. */
    protected fun grupo(lider: String, mapa: String = TORRE, fuera: Set<String> = emptySet(), muertos: Set<String> = emptySet(), exp: Int = 1, itens: Int = 1,
                      quienes: Collection<String> = niveles.keys, dondeEsta: Map<String, String> = emptyMap()) = EstadoDeGrupo(true, lider == "Draus", quienes.mapIndexed { i, q ->
        MiembroDeGrupo(q, dondeEsta[q] ?: mapa, q !in fuera, q !in muertos, q == lider, q == "Draus", i + 1L, niveles.getValue(q), 1, i + 11L, clases.getValue(q), hps.getValue(q))
    }, exp, itens)

    /** El teléfono, con sus dos cuentas en el grupo 1 repartido en dos. */
    protected inner class Telefono(val otro: OtroTelefono, porSuCuenta: Boolean = false) {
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
    protected fun cazando() = Sesion(sinRed, TablaDeTamanos.delRecurso()) {}.apply { poner("paso", Paso.CAZANDO); poner("conectada", true); poner("conexion", 1) }
    protected fun companero(a: Acompanante): Any =
        Class.forName("roidle.app.Caza\$Companero").declaredConstructors.first { it.parameterCount == 4 }.apply { isAccessible = true }
            .newInstance(a, cazando(), RedOkHttp({ it.run() }, {}, { _, _ -> }, { _, _, _ -> }), Cuenta("u", "c", a.nombre))

    // ── Lo que caza ──

    /** Una salida a buscar piezas a [OTRO]. */
    protected fun salida() = PlanDeFarmeo.Salida(OTRO, PlanDeFarmeo.Modo.GRUPO, emptyList(), emptySet(), emptyMap(), emptyList(), 500.0, Riesgo.SEGURO, 1077)

    protected fun Telefono.falta(): Pair<*, *>? = caza.llamar("loSuyoAhora", s, System.currentTimeMillis()) as Pair<*, *>?

    protected fun cazar(id: String, mapa: String, mob: Int, van: Long = 3) = Mision(id, "Cazar en $mapa", "", "", "em-andamento", true, false, true, false, 0, "",
        null, listOf(Objetivo("matar-$mob", "Derrota 30", van, 30, mapa, d.mapas[mapa]?.nombre, null)), emptyList())
    protected fun entregar(id: String) = Mision(id, "Lista", "", "", "em-andamento", true, true, true, false, 0, "",
        null, listOf(Objetivo("matar-1002", "Derrota 10", 10, 10, "prt_fild08", null, null)), emptyList())
    protected fun lista(vararg m: Mision) = ListaDeMisiones(m.toList(), null, m.size)
}
