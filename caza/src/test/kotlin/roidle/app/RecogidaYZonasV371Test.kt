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
import roidle.nucleo.Atributos
import roidle.nucleo.Cuenta
import roidle.nucleo.EditarConfig
import roidle.nucleo.EnMochila
import roidle.nucleo.EstadoDeGrupo
import roidle.nucleo.Evento
import roidle.nucleo.ListaDeMisiones
import roidle.nucleo.Luchador
import roidle.nucleo.MiembroDeGrupo
import roidle.nucleo.Mision
import roidle.nucleo.Objetivo
import roidle.nucleo.PasoPiloto
import roidle.nucleo.Paso
import roidle.nucleo.PilotoDelPase
import roidle.nucleo.PlanDeFarmeo
import roidle.nucleo.RecogidaDirigida
import roidle.nucleo.Red
import roidle.nucleo.Riesgo
import roidle.nucleo.Sesion
import roidle.nucleo.SkillDelBot
import roidle.nucleo.TablaDeTamanos

/**
 * v1.371 (Angel, 25-dic, con lo que le contestó el asistente del juego): en la búsqueda de una pieza con la Bolsa común, el servicio deja la
 * recogida encendida solo a los que la buscan (lo que mata cualquiera del grupo les toca a ellos), comprueba en vivo que a los demás no les
 * llegue nada y, al terminar, se la devuelve. Y las misiones del pase, si lo elegiste, con cada uno en su zona.
 *
 * Lo mismo con las misiones que caza el grupo (Angel, 26-dic: «Aplica la misma regla para misiones en grupo y para cuando uno tenga que hacer
 * sus misiones del eden»): lo que pide juntar la misión o el curso del Eden de uno lo recoge solo él, y la misión, con cada uno en su zona.
 */
class RecogidaYZonasV371Test {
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

    private val MAPA = "mjolnir_01"
    private val SANDALIAS = 2402
    private val COCO = 1104

    /** Al terminar, lo medido en el juego, como al arrancar la app (v1.375). */
    @After fun loMedido() { deCero(); RecogidaDirigida.sabido = RecogidaDirigida.MEDIDO }

    /** Lo de la recogida dirigida se prueba como si no se hubiera medido nada en el juego ([RecogidaDirigida.dirige], v1.375). */
    @Before fun deCero() {
        FarmeoDeEquipo.salida = null; FarmeoDeEquipo.enElMapa = false; FarmeoDeEquipo.zonasDelPase = null; FarmeoDeEquipo.paseEnElMapa = false
        listOf("Lanza", "Escudo").forEach { FarmeoDeEquipo.restaurado(it) }
        PlanDeFarmeo.saltaElTurno = true; Preferencias.botinComunCache = true; FarmeoDeEquipo.recogida = ""; FarmeoDeEquipo.recogidaMedida = ""
        Preferencias.porSuCuentaCache = false; FarmeoDeEquipo.olvidarZonas(); FarmeoDeEquipo.comoCazan = ""
        RecogidaDirigida.sabido = emptyMap(); FarmeoDeEquipo.recogidaMedidaCon = emptyMap()
        Registro.nombrePersonaje = ""; Registro.config = null; Registro.mapaActual = ""; Registro.paso = Paso.DETENIDO; Registro.paseObjetivo = null
        Registro.objetivoDeCarta = false; Registro.grupoMiembro = false; Registro.botin.vaciar()
        FarmeoDeEquipo.junta = null; Registro.piloto.cola.clear(); Registro.misiones = null; Registro.grupo = null
        Registro.mochila = emptyList(); Registro.skills = emptyList(); Registro.atributos = null; Registro.clase = null; Autopiloto.build = null
        (Registro.leer("parametros") as MutableMap<*, *>).clear()
        Acompanantes.lista.clear()
        // El registro, de cero: cada prueba mira solo lo que anota ella.
        (Registro.leer("lineas") as MutableCollection<*>).clear()
    }

    private fun Any.campo(n: String) = javaClass.getDeclaredField(n).apply { isAccessible = true }
    private fun Any.leer(n: String): Any? = campo(n).get(this)
    private fun Any.poner(n: String, v: Any?) = campo(n).set(this, v)
    private fun Caza.llamar(n: String, vararg a: Any?): Any? = Caza::class.java.declaredMethods.single { it.name == n }.apply { isAccessible = true }.invoke(this, *a)
    private fun nueva() = Caza(AlmacenesEnArchivos(tmp.root), LadoDeMentira()).also { Preferencias.guardarFarmearEquipo(it, true) }
    private fun cazando() = Sesion(sinRed, TablaDeTamanos.delRecurso()) {}.apply { poner("paso", Paso.CAZANDO); poner("conectada", true); poner("conexion", 1) }
    private fun companero(a: Acompanante): Any =
        Class.forName("roidle.app.Caza\$Companero").declaredConstructors.first { it.parameterCount == 4 }.apply { isAccessible = true }
            .newInstance(a, cazando(), RedOkHttp({ it.run() }, {}, { _, _ -> }, { _, _, _ -> }), Cuenta("u", "c", a.nombre))
    private fun config(recoge: Boolean) = JSONObject("""{"cacar":true,"coleta":{"ligada":$recoge,"raio":20,"ignorar":[]}}""")
    private fun registro() = Registro.bitacora(40)

    /** La salida a buscar las Sandalias: con la bolsa común recogen solo [recogen]. */
    private fun salida(vararg recogen: String) = PlanDeFarmeo.Salida(MAPA, PlanDeFarmeo.Modo.GRUPO, emptyList(), emptySet(), emptyMap(),
        recogen.map { PlanDeFarmeo.Aporte(PlanDeFarmeo.Pieza(it, SANDALIAS, "Sandalias [1]"), 1.0) }, 800.0, Riesgo.SEGURO, COCO, recogen = recogen.toSet())
    private fun enLaSalida(vararg recogen: String) { FarmeoDeEquipo.salida = salida(*recogen); FarmeoDeEquipo.enElMapa = true }

    // ── El acompañante ──

    @Test fun `al acompañante que no busca la pieza se le apaga la recogida, y vuelve al terminar`() {
        val caza = nueva()
        caza.poner("sesion", cazando())
        // Lanza, que busca la pieza, lleva el grupo y caza ahí.
        Registro.nombrePersonaje = "Lanza"; Registro.mapaActual = MAPA
        val a = Acompanante(1).apply { nombre = "Escudo"; mapa = MAPA; paso = Paso.CAZANDO; config = config(true) }
        val c = companero(a)
        fun vuelta() { c.poner("ultimaRecogida", 0L); caza.llamar("recogidaAcompanante", c) }
        // Sin salida: encendida, como siempre (no hay nada que cambiar).
        vuelta()
        assertFalse(registro(), "[Escudo]" in registro())
        // En la salida, con la bolsa común, recoge solo Lanza.
        enLaSalida("Lanza")
        vuelta()
        assertTrue(registro(), "[Escudo] Equipo: apago su recogida mientras dura la búsqueda: con la Bolsa común, lo que mate le toca a quien recoge (Lanza)." in registro())
        // Ya apagada (lo que contesta el servidor): no se toca más.
        a.config = config(false)
        val antes = registro()
        vuelta()
        assertEquals(antes, registro())
        // En otro mapa (su plaza, la tienda) o al terminar la salida, vuelve.
        FarmeoDeEquipo.salida = null; FarmeoDeEquipo.enElMapa = false
        vuelta()
        assertTrue(registro(), registro().trimEnd().endsWith("[Escudo] Vuelvo a encender su recogida."))
    }

    @Test fun `el que la busca, sin la bolsa comun o si recogen todos - encendida`() {
        val caza = nueva()
        caza.poner("sesion", cazando())
        Registro.nombrePersonaje = "Lanza"; Registro.mapaActual = MAPA
        val a = Acompanante(1).apply { nombre = "Escudo"; mapa = MAPA; paso = Paso.CAZANDO; config = config(true) }
        val c = companero(a)
        fun vuelta() { c.poner("ultimaRecogida", 0L); caza.llamar("recogidaAcompanante", c) }
        enLaSalida("Escudo"); vuelta()
        enLaSalida(); vuelta()
        enLaSalida("Lanza"); Preferencias.botinComunCache = false; vuelta()
        // Con el líder todavía de camino al mapa de la salida, tampoco.
        Preferencias.botinComunCache = true; FarmeoDeEquipo.enElMapa = false; vuelta()
        // Y el que está en otro mapa.
        FarmeoDeEquipo.enElMapa = true; a.mapa = "moc_fild01"; vuelta()
        assertFalse(registro(), "apago su recogida" in registro())
    }

    // ── Quien lleva el grupo ──

    @Test fun `a quien lleva el grupo se le apaga solo en la salida, y se le devuelve`() {
        val caza = nueva()
        val s = cazando()
        Registro.nombrePersonaje = "Lanza"; Registro.paso = Paso.CAZANDO; Registro.mapaActual = MAPA; Registro.config = config(true)
        // Escudo, que busca la pieza, caza ahí.
        caza.conEllos(companero(Acompanante(1).apply { nombre = "Escudo"; mapa = MAPA; paso = Paso.CAZANDO; config = config(true) }))
        fun vuelta() { caza.poner("ultimaRecogidaPrincipal", 0L); caza.llamar("recogidaPrincipal", s) }
        // Sin salida no se toca, tampoco si la apagaste tú.
        vuelta(); Registro.config = config(false); vuelta()
        assertFalse(registro(), "recogida de Lanza" in registro())
        assertFalse(Preferencias.recogidaApagadaPorLaApp(caza, "Lanza"))
        // La pieza es de Escudo: se le apaga a Lanza y queda anotado que fue la app.
        Registro.config = config(true)
        enLaSalida("Escudo")
        vuelta()
        assertTrue(registro(), "Equipo: apago la recogida de Lanza mientras dura la búsqueda: con la Bolsa común, lo que mate le toca a quien recoge (Escudo). " +
            "Al terminar se la vuelvo a encender." in registro())
        assertTrue(Preferencias.recogidaApagadaPorLaApp(caza, "lanza"))
        // Termina la salida (también tras reiniciar la app: quedó guardado): se le vuelve a encender, y se olvida.
        Registro.config = config(false)
        FarmeoDeEquipo.salida = null; FarmeoDeEquipo.enElMapa = false
        vuelta()
        assertTrue(registro(), registro().trimEnd().endsWith("Equipo: vuelvo a encender la recogida de Lanza."))
        Registro.config = config(true)
        vuelta()
        assertFalse(Preferencias.recogidaApagadaPorLaApp(caza, "Lanza"))
    }

    @Test fun `si quien lleva el grupo busca la pieza con la recogida apagada, se le enciende`() {
        val caza = nueva()
        val s = cazando()
        caza.poner("sesion", s)
        Registro.nombrePersonaje = "Lanza"; Registro.paso = Paso.CAZANDO; Registro.mapaActual = MAPA; Registro.config = config(false)
        enLaSalida("Lanza")
        caza.llamar("recogidaPrincipal", s)
        assertTrue(registro(), "Equipo: enciendo la recogida de Lanza: busca una pieza y, con la Bolsa común, a quien la tiene apagada no le toca nada." in registro())
        assertFalse(Preferencias.recogidaApagadaPorLaApp(caza, "Lanza"))
    }

    // ── La medida en vivo (v1.372: mide a los que recogen y a los de la recogida apagada; lo que concluye no vuelve a encender nada) ──

    /** Uno de los monstruos del mapa de la salida le deja [n] objetos a quien lleva este botín. */
    private fun roidle.nucleo.Botin.delMapa(n: Int) = agregar(SANDALIAS, n)

    @Test fun `mide lo que le llega a cada uno, lo anota y la recogida queda apagada`() {
        val caza = nueva()
        val deLanza = roidle.nucleo.Botin(); val deEscudo = roidle.nucleo.Botin()
        val min = 60_000L
        // Se mira a cada uno cada minuto (en el teléfono, cada 15 s), hasta el minuto [m] (v1.373: se concluye con la ronda entera).
        var reloj = 0
        fun hasta(m: Int, por: String = FarmeoDeEquipo.EQUIPO) {
            while (reloj <= m) {
                caza.llamar("vigilarLaRecogida", "Lanza", true, false, true, deLanza, MAPA, reloj * min, por, false, null, null)
                caza.llamar("vigilarLaRecogida", "Escudo", true, true, false, deEscudo, MAPA, reloj * min, por, false, RecogidaDirigida.Forma.APAGADA, null)
                reloj++
            }
        }
        hasta(1)
        assertEquals("recoge Lanza · apagada a Escudo · midiendo lo que les llega — Lanza (recoge): 0 en 0 min · Escudo (apagada): 0 en 0 min", FarmeoDeEquipo.recogida)
        // A Escudo, con la recogida apagada, le llega como a Lanza: el juego no salta su turno. Lo de otra parte (una poción comprada) no cuenta.
        deLanza.delMapa(30); deEscudo.delMapa(27); deEscudo.agregar(999_999, 50)
        hasta(3)
        assertTrue(PlanDeFarmeo.saltaElTurno)
        hasta(4)
        assertFalse(PlanDeFarmeo.saltaElTurno)
        assertEquals("APAGADA=NO_CAMBIA", Preferencias.formasDeRecogida(caza))
        assertTrue(registro(), "Equipo: Escudo tiene la recogida apagada y le siguieron llegando objetos de los monstruos (27 en 3 min; a Lanza, que recoge, 30 en 3 min): " +
            "el juego no salta su turno de la Bolsa común como dijo su asistente. Su recogida queda apagada igual (lo que le llega no depende de ella) y las piezas " +
            "se cuentan repartidas entre todos, como antes." in registro())
        assertTrue(FarmeoDeEquipo.recogidaMedida, FarmeoDeEquipo.recogidaMedida.startsWith("Lanza (recoge): 30 en 3 min · Escudo (apagada): 27 en 3 min → el juego no salta " +
            "el turno de quien la tiene apagada (medido a las "))
        assertEquals("recoge Lanza · apagada a Escudo", FarmeoDeEquipo.recogida)
        // Se sigue midiendo: después a Escudo no le llega nada y a Lanza le llega lo de los dos (v1.373: contra lo que le llegaba antes). El
        // juego salta su turno, y queda dicho una vez.
        hasta(6)
        deLanza.delMapa(90)
        hasta(9)
        assertTrue(PlanDeFarmeo.saltaElTurno)
        assertEquals("APAGADA=PASA", Preferencias.formasDeRecogida(caza))
        assertTrue(registro(), "Equipo: comprobado: con la recogida apagada a Escudo no le llega lo de los monstruos (0 en 3 min) y a Lanza, que recoge, le llega más que antes " +
            "(30 por minuto; antes, 10). El juego salta su turno de la Bolsa común: lo del grupo va a quien recoge." in registro())
        hasta(11); deLanza.delMapa(90); hasta(14)
        assertEquals(1, Regex("comprobado: con la recogida apagada").findAll(registro()).count())
        // Lo mismo juntando lo de una misión: lo dice así.
        hasta(16, FarmeoDeEquipo.MISION)
        deLanza.delMapa(30); deEscudo.delMapa(30)
        hasta(19, FarmeoDeEquipo.MISION)
        assertTrue(registro(), "Misión: Escudo tiene la recogida apagada y le siguieron llegando objetos de los monstruos (30 en 3 min; a Lanza, que recoge, 30 en 3 min)" in registro())
    }

    @Test fun `con lo medido en contra, la recogida se apaga igual y no se vuelve a encender`() {
        // En la v1.371, con la medida en contra todos volvían a recoger y quedaba guardado: la app no le apagaba la recogida a nadie más.
        PlanDeFarmeo.saltaElTurno = false
        val caza = nueva()
        val s = cazando()
        caza.poner("sesion", s)
        val a = Acompanante(1).apply { nombre = "Escudo"; mapa = MAPA; paso = Paso.CAZANDO; config = config(true) }
        val c = companero(a)
        Registro.nombrePersonaje = "Filo"; Registro.paso = Paso.CAZANDO; Registro.mapaActual = MAPA; Registro.config = config(true)
        // Lanza, que busca la pieza, caza ahí.
        caza.conEllos(companero(Acompanante(2).apply { nombre = "Lanza"; mapa = MAPA; paso = Paso.CAZANDO; config = config(true) }))
        enLaSalida("Lanza")
        fun vuelta() { c.poner("ultimaRecogida", 0L); caza.llamar("recogidaAcompanante", c); caza.poner("ultimaRecogidaPrincipal", 0L); caza.llamar("recogidaPrincipal", s) }
        vuelta()
        assertTrue(registro(), "[Escudo] Equipo: apago su recogida mientras dura la búsqueda: con la Bolsa común, lo que mate le toca a quien recoge (Lanza)." in registro())
        assertTrue(registro(), "Equipo: apago la recogida de Filo mientras dura la búsqueda" in registro())
        // Ya apagadas: quedan así, vuelta tras vuelta.
        a.config = config(false); Registro.config = config(false)
        repeat(5) { vuelta() }
        assertFalse(registro(), "Vuelvo a encender su recogida" in registro() || "vuelvo a encender la recogida de" in registro())
        assertEquals("apagada a Escudo, Filo", FarmeoDeEquipo.recogida)
        // Si algo se la vuelve a encender (tú en el juego, otro guardado de su config), se le apaga otra vez, las veces que haga falta: el tope de
        // 3 intentos es para lo que el servidor no conserva, no para lo que sí quedó y después cambió.
        repeat(5) { a.config = config(true); vuelta(); a.config = config(false); vuelta() }
        assertEquals(6, Regex("\\[Escudo] Equipo: apago su recogida").findAll(registro()).count())
        // Lo que el servidor no deja como se pidió, hasta 3 veces seguidas.
        a.config = config(true)
        repeat(6) { vuelta() }
        assertEquals(9, Regex("\\[Escudo] Equipo: apago su recogida").findAll(registro()).count())
        a.config = config(false); vuelta()
        // Y quien busca la pieza con la recogida apagada: se le enciende, como siempre.
        enLaSalida("Filo")
        vuelta()
        assertTrue(registro(), "Equipo: vuelvo a encender la recogida de Filo." in registro())
    }

    @Test fun `la config que arma el autopiloto para el acompañante deja su recogida como esta`() {
        // Hasta la v1.371 la encendía siempre: cada guardado de su config deshacía lo que apagaba la búsqueda de piezas y, a la tercera vez
        // seguida, la app dejaba de insistir y la recogida quedaba encendida (Angel, 26-dic: «coleta (6)» en los guardados de MordeSlime).
        val escudo = lanzaYEscudo()
        fun recogida(ligada: Boolean): Boolean {
            escudo.config = JSONObject("""{$POCIONES,"coleta":{"ligada":$ligada,"raio":20,"ignorar":[]}}""")
            val r = Autopiloto.calcularAcompanante(escudo)
            assertTrue(escudo.falta, r?.config != null)
            return EditarConfig.recogerDe(r!!.config!!).first
        }
        assertFalse("apagada por la búsqueda de piezas, sigue apagada", recogida(false))
        assertTrue(recogida(true))
    }

    @Test fun `lo que guardo la v1_371 no se lee`() {
        val caza = nueva()
        caza.guardado("preferencias").edit().putBoolean("recogida_no_dirige", true).apply()
        assertFalse(Preferencias.turnoNoSalta(caza))
        assertTrue(RecogidaDirigida.enciende("Lanza", setOf("Lanza"), enLaSalida = true, botinComun = true))
        assertFalse(RecogidaDirigida.enciende("Escudo", setOf("Lanza"), enLaSalida = true, botinComun = true))
    }

    @Test fun `el informe dice a quien no se le pudo apagar, y al terminar la salida no dice nada`() {
        val caza = nueva()
        val botin = roidle.nucleo.Botin()
        val apagada = RecogidaDirigida.Forma.APAGADA
        var t = System.currentTimeMillis()
        // [debe]: cómo tiene que quedar (null = recoge).
        fun mirar(quien: String, dirigida: Boolean, estaApagada: Boolean, debe: RecogidaDirigida.Forma?) =
            caza.llamar("vigilarLaRecogida", quien, dirigida, estaApagada, debe == null, botin, MAPA, t, FarmeoDeEquipo.EQUIPO, false, debe, null)
        fun todos() { mirar("Lanza", true, false, null); mirar("Escudo", true, true, apagada); mirar("Filo", true, false, apagada); mirar("Cura", true, true, null) }
        // Recién pedido (el guardado tarda unos segundos): se está cambiando, todavía no es un aviso (v1.373: antes salía «OJO» en el momento).
        todos()
        assertEquals("recoge Lanza · apagada a Escudo · cambiando la de Cura, Filo", FarmeoDeEquipo.recogida)
        // Casi un minuto después siguen igual: no quedó.
        t += 50_000L; todos()
        assertEquals("recoge Lanza · apagada a Escudo · OJO, sigue encendida y debía quedar apagada: Filo · OJO, sigue apagada y le toca recoger: Cura", FarmeoDeEquipo.recogida)
        assertTrue(Registro.todo(), "Recogida: recoge Lanza · apagada a Escudo · OJO, sigue encendida" in Registro.todo())
        // Fuera de la salida (terminó, otro mapa, recogen todos) cada uno sale de la cuenta.
        mirar("Filo", false, false, null); mirar("Cura", false, false, null); mirar("Escudo", false, true, null)
        assertEquals("recoge Lanza", FarmeoDeEquipo.recogida)
        mirar("Lanza", false, false, null)
        assertEquals("", FarmeoDeEquipo.recogida)
        assertFalse(Registro.todo(), "Recogida:" in Registro.todo())
    }

    // ── El pase, cada uno en su zona ──

    private fun zonas() = FarmeoDeEquipo.ZonasDelPase(COCO, MAPA, PilotoDelPase.Zonas(setOf("Escudo"), 1184.0, 813.0, Riesgo.SEGURO))

    @Test fun `en la mision del pase, el que caza su zona pasa a Farmar y despues vuelve a Seguir`() {
        FarmeoDeEquipo.zonasDelPase = zonas()
        // Hasta que el líder llega al mapa de la misión, todos lo siguen.
        assertFalse(FarmeoDeEquipo.cazaSolo("Escudo"))
        assertEquals(EditarConfig.SEGUIR, FarmeoDeEquipo.modoDe("Escudo", true))
        FarmeoDeEquipo.paseEnElMapa = true
        assertTrue(FarmeoDeEquipo.cazaSolo("escudo ")); assertTrue(FarmeoDeEquipo.cazaSoloPorElPase("Escudo"))
        assertEquals(EditarConfig.FARMAR, FarmeoDeEquipo.modoDe("Escudo", true))
        assertEquals("Pase", FarmeoDeEquipo.porQueFarmea("Escudo"))
        // El líder y los demás, a seguir; sin el modo encendido, lo que tengan puesto en el juego no se toca.
        assertFalse(FarmeoDeEquipo.cazaSolo("Lanza"))
        assertEquals(EditarConfig.SEGUIR, FarmeoDeEquipo.modoDe("Lanza", true))
        assertNull(FarmeoDeEquipo.modoDe("Lanza", false))
        // Su filtro es el del grupo (el del pase): el de la zona es solo para las salidas a buscar piezas.
        assertNull(FarmeoDeEquipo.filtroDe("Escudo"))
        // Una salida a buscar piezas va primero: las zonas del pase no valen mientras dura.
        FarmeoDeEquipo.salida = salida("Lanza")
        assertFalse(FarmeoDeEquipo.cazaSoloPorElPase("Escudo"))
        FarmeoDeEquipo.salida = null
        // Termina la misión: vuelve a «Seguir» aunque se apague el modo, hasta que queda así.
        FarmeoDeEquipo.zonasDelPase = null; FarmeoDeEquipo.paseEnElMapa = false
        assertEquals(EditarConfig.SEGUIR, FarmeoDeEquipo.modoDe("Escudo", false))
        FarmeoDeEquipo.restaurado("Escudo")
        assertNull(FarmeoDeEquipo.modoDe("Escudo", false))
        assertEquals("Equipo", FarmeoDeEquipo.porQueFarmea("Escudo"))
    }

    @Test fun `las zonas del pase valen con el lider en el mapa de la mision, y se sueltan si la mision cambia`() {
        val caza = nueva()
        // Por omisión, el pase va en grupo (v1.162). Se elige para todo a la vez (v1.375: «Farmear por mi cuenta»).
        assertFalse(Preferencias.porSuCuenta(caza))
        Preferencias.guardarPorSuCuenta(caza, true)
        caza.poner("paseEnCurso", true); caza.poner("paseMapa", PilotoDelPase.Mapa(MAPA, 813.0, emptyList(), Riesgo.SEGURO))
        Registro.paseObjetivo = COCO; Registro.mapaActual = "prontera"
        FarmeoDeEquipo.zonasDelPase = zonas()
        caza.llamar("marcarZonasDelPase")
        assertFalse("de camino", FarmeoDeEquipo.paseEnElMapa)
        Registro.mapaActual = MAPA
        caza.llamar("marcarZonasDelPase")
        assertTrue(FarmeoDeEquipo.paseEnElMapa)
        // Un mandado corto (la tienda) no los junta; más de 3 minutos fuera, sí.
        Registro.mapaActual = "prontera"
        caza.llamar("marcarZonasDelPase")
        assertTrue(FarmeoDeEquipo.paseEnElMapa)
        caza.poner("paseZonasFueraDesde", System.currentTimeMillis() - 4 * 60_000L)
        caza.llamar("marcarZonasDelPase")
        assertFalse(FarmeoDeEquipo.paseEnElMapa)
        // Otra misión, una carta o apagarlo: se sueltan.
        Registro.mapaActual = MAPA; caza.llamar("marcarZonasDelPase"); assertTrue(FarmeoDeEquipo.paseEnElMapa)
        Registro.paseObjetivo = 1002
        caza.llamar("marcarZonasDelPase")
        assertNull(FarmeoDeEquipo.zonasDelPase); assertFalse(FarmeoDeEquipo.paseEnElMapa)
        Registro.paseObjetivo = COCO; FarmeoDeEquipo.zonasDelPase = zonas(); caza.llamar("marcarZonasDelPase"); assertTrue(FarmeoDeEquipo.paseEnElMapa)
        Preferencias.guardarPorSuCuenta(caza, false)
        caza.llamar("marcarZonasDelPase")
        assertNull(FarmeoDeEquipo.zonasDelPase)
    }

    @Test fun `lo que se guarda`() {
        val caza = nueva()
        assertFalse(Preferencias.turnoNoSalta(caza))
        Preferencias.guardarTurnoNoSalta(caza, true)
        assertTrue(Preferencias.turnoNoSalta(caza))
        Preferencias.guardarTurnoNoSalta(caza, false)
        assertFalse(Preferencias.recogidaApagadaPorLaApp(caza, ""))
        Preferencias.guardarRecogidaApagadaPorLaApp(caza, "Lanza", true)
        assertTrue(Preferencias.recogidaApagadaPorLaApp(caza, "LANZA"))
        assertFalse(Preferencias.recogidaApagadaPorLaApp(caza, "Escudo"))
        Preferencias.guardarRecogidaApagadaPorLaApp(caza, "lanza", false)
        assertFalse(Preferencias.recogidaApagadaPorLaApp(caza, "Lanza"))
    }

    // ── Las misiones que caza el grupo y los cursos del Eden de cada uno ──

    private val JELLOPY = 909
    private val d get() = Registro.datos
    private fun juntar(id: String, item: Int, lleva: Long, total: Long, origen: String = "") = Mision(id, id, "", origen, "em-andamento", true, false, true, false, 0, "",
        null, listOf(Objetivo("juntar-$item", "Junta $total", lleva, total, MAPA, null, item)), emptyList())
    private fun lista(vararg m: Mision) = ListaDeMisiones(m.toList(), null, m.size)
    @Suppress("UNCHECKED_CAST")
    private fun Caza.conEllos(vararg c: Any) { (leer("companeros") as MutableList<Any>).addAll(c) }
    /** Uno del grupo de quien lleva el autopiloto, en el mapa de la misión, con su zeny. */
    private fun delGrupo(ranura: Int, quien: String, zeny: Long = 5_000_000) = Acompanante(ranura).apply {
        nombre = quien; mapa = MAPA; paso = Paso.CAZANDO; config = config(true); aplicar(Evento.Parametro("Zeny", zeny))
    }
    /** El piloto de quien lleva el grupo caza [paso] ahí (lo que hace `pilotear` cada 30 s). */
    private fun Caza.pilotoCaza(paso: PasoPiloto.Cazar?, titulo: String?) {
        if (paso != null) { if (paso.mision !in Registro.piloto.cola) Registro.piloto.cola += paso.mision } else Registro.piloto.cola.clear()
        poner("mapaDelPiloto", paso?.mapa)
        llamar("reglaDeLaMision", paso, titulo)
    }
    private fun cazarJellopy(mision: String) = PasoPiloto.Cazar(mision, Objetivo("juntar-$JELLOPY", "Junta 10 Jellopy", 4, 10, MAPA, null, JELLOPY), MAPA, null, JELLOPY)

    @Test fun `lo que pide juntar el curso del Eden de uno lo recoge solo el, y al terminar vuelve`() {
        val caza = nueva()
        val s = cazando(); caza.poner("sesion", s)
        Registro.nombrePersonaje = "Lanza"; Registro.paso = Paso.CAZANDO; Registro.mapaActual = MAPA; Registro.config = config(true)
        Registro.aplicar(Evento.Parametro("Zeny", 9_000_000))
        val escudo = delGrupo(1, "Escudo").apply { misiones = lista(juntar("curso-3", JELLOPY, 4, 10, "eden")) }
        val filo = delGrupo(2, "Filo")
        val (cEscudo, cFilo) = listOf(escudo, filo).map { companero(it) }
        caza.conEllos(cEscudo, cFilo)
        fun vuelta() {
            caza.poner("ultimaRecogidaPrincipal", 0L); caza.llamar("recogidaPrincipal", s)
            for (c in listOf(cEscudo, cFilo)) { c.poner("ultimaRecogida", 0L); caza.llamar("recogidaAcompanante", c) }
        }
        // El grupo caza el curso del Eden de Escudo («grupo:1:curso-3»): con la bolsa común recoge solo él.
        caza.pilotoCaza(cazarJellopy("grupo:1:curso-3"), "Curso 3 (de Escudo)")
        assertEquals(roidle.nucleo.RecogidaDirigida.Junta("Curso 3 (de Escudo)", "Escudo", MAPA, JELLOPY, setOf("Escudo")), FarmeoDeEquipo.junta)
        val objeto = d.objeto(JELLOPY)!!.nombre
        assertTrue(registro(), "Misión «Curso 3 (de Escudo)»: con la Bolsa común recoge solo Escudo mientras el grupo junta $objeto: lo que mata cualquiera del grupo " +
            "le toca a quien lo junta." in registro())
        vuelta()
        assertTrue(registro(), "Misión: apago la recogida de Lanza mientras el grupo junta $objeto para «Curso 3 (de Escudo)»: con la Bolsa común, lo que mate le toca a " +
            "quien lo junta (Escudo). Al terminar se la vuelvo a encender." in registro())
        assertTrue(registro(), "[Filo] Misión: apago su recogida mientras el grupo junta $objeto para «Curso 3 (de Escudo)»: con la Bolsa común, lo que mate le toca a " +
            "quien lo junta (Escudo)." in registro())
        assertFalse(registro(), "[Escudo]" in registro())
        assertTrue(Preferencias.recogidaApagadaPorLaApp(caza, "Lanza"))
        // Como contesta el servidor: apagadas. El piloto sigue en lo mismo: no se anota ni se pide nada más.
        Registro.config = config(false); filo.config = config(false)
        val antes = registro()
        caza.pilotoCaza(cazarJellopy("grupo:1:curso-3"), "Curso 3 (de Escudo)"); vuelta()
        assertEquals(antes, registro())
        // Terminó de juntar (el piloto pasa a entregar): a todos se les vuelve a encender.
        caza.pilotoCaza(null, null)
        assertNull(FarmeoDeEquipo.junta)
        vuelta()
        assertTrue(registro(), "Misión: vuelvo a encender la recogida de Lanza." in registro())
        assertTrue(registro(), registro().trimEnd().endsWith("[Filo] Vuelvo a encender su recogida."))
    }

    @Test fun `la mision es de quien lleva el grupo, la juntan dos, o no hay que dirigir nada`() {
        val caza = nueva()
        Registro.nombrePersonaje = "Lanza"; Registro.paso = Paso.CAZANDO; Registro.mapaActual = MAPA; Registro.config = config(true)
        val escudo = delGrupo(1, "Escudo"); val filo = delGrupo(2, "Filo")
        caza.conEllos(companero(escudo), companero(filo))
        // Una misión de quien lleva el grupo: recoge solo ella.
        caza.pilotoCaza(cazarJellopy("contrato-9"), "Contrato")
        assertEquals(setOf("Lanza"), FarmeoDeEquipo.junta?.recogen)
        assertEquals("Lanza", FarmeoDeEquipo.junta?.de)
        // Filo tiene a medias otra que pide lo mismo: recogen los dos.
        filo.misiones = lista(juntar("otra", JELLOPY, 0, 5))
        caza.pilotoCaza(cazarJellopy("contrato-9"), "Contrato")
        assertEquals(setOf("Lanza", "Filo"), FarmeoDeEquipo.junta?.recogen)
        assertTrue(registro(), "Misión «Contrato»: con la Bolsa común recogen solo Lanza y Filo mientras el grupo junta ${d.objeto(JELLOPY)!!.nombre}: lo que mata cualquiera " +
            "del grupo les toca a ellos." in registro())
        // El que se quedó sin zeny (menos de 20.000 z) sigue recogiendo: aquí ya recogen todos y no hay nada que cambiar.
        escudo.aplicar(Evento.Parametro("Zeny", 1_000))
        caza.pilotoCaza(cazarJellopy("contrato-9"), "Contrato")
        assertEquals(emptySet<String>(), FarmeoDeEquipo.junta?.recogen)
        // Una misión de matar no junta nada; sin la bolsa común el objeto es de quien más daño hace; y sola no hay a quién apagarle nada.
        filo.misiones = null; escudo.aplicar(Evento.Parametro("Zeny", 5_000_000))
        caza.pilotoCaza(PasoPiloto.Cazar("m", Objetivo("matar-$COCO", "Derrota 30", 3, 30, MAPA, null, null), MAPA, null, null), "Matar")
        assertNull(FarmeoDeEquipo.junta)
        Preferencias.botinComunCache = false
        caza.pilotoCaza(cazarJellopy("contrato-9"), "Contrato")
        assertNull(FarmeoDeEquipo.junta)
        Preferencias.botinComunCache = true
        (caza.leer("companeros") as MutableList<*>).clear()
        caza.pilotoCaza(cazarJellopy("contrato-9"), "Contrato")
        assertNull(FarmeoDeEquipo.junta)
    }

    @Test fun `lo que junta el grupo solo vale mientras su piloto sigue en eso`() {
        val caza = nueva()
        Registro.nombrePersonaje = "Lanza"; Registro.paso = Paso.CAZANDO; Registro.mapaActual = MAPA
        caza.conEllos(companero(delGrupo(1, "Escudo")))
        caza.pilotoCaza(cazarJellopy("grupo:1:curso-3"), "Curso 3")
        fun ahora() = caza.llamar("juntaDeAhora")
        assertEquals(FarmeoDeEquipo.junta, ahora())
        // El piloto ya no caza ahí, está en pausa, hace más de 5 min que no mira, o está en el grupo de otro líder: no vale.
        caza.poner("mapaDelPiloto", "prontera"); assertNull(ahora()); caza.poner("mapaDelPiloto", MAPA)
        Registro.piloto.cola.clear(); assertNull(ahora()); Registro.piloto.cola += "grupo:1:curso-3"
        caza.poner("loDeLaMisionEn", System.currentTimeMillis() - 6 * 60_000L); assertNull(ahora()); caza.poner("loDeLaMisionEn", System.currentTimeMillis())
        Registro.grupoMiembro = true; assertNull(ahora()); Registro.grupoMiembro = false
        assertEquals(FarmeoDeEquipo.junta, ahora())
    }

    @Test fun `en el grupo que lleva otra de tus cuentas, lo que junta su piloto tambien`() {
        val caza = nueva()
        val lider = delGrupo(1, "Grin").apply { independiente = true; lideraGrupo = true; misiones = lista(juntar("propia", JELLOPY, 0, 3)) }
        val sigue = delGrupo(2, "Morde").apply { independiente = true; sigueA = 1 }
        val (cL, cS) = listOf(lider, sigue).map { companero(it) }
        caza.conEllos(cL, cS)
        // Lo que arma su piloto al cazar el curso del Eden de Morde: lo juntan los dos (Grin tiene a medias una que pide lo mismo)…
        val paso = cazarJellopy("grupo:2:curso-3")
        val junta = caza.llamar("juntaDeLaMision", paso, "Curso 3 (de Morde)", cL, listOf(cS), true) as roidle.nucleo.RecogidaDirigida.Junta
        assertEquals(roidle.nucleo.RecogidaDirigida.Junta("Curso 3 (de Morde)", "Morde", MAPA, JELLOPY, emptySet()), junta)
        // …y sin la suya, solo Morde. Sin la bolsa común en ese grupo, nada.
        lider.misiones = null
        val solo = caza.llamar("juntaDeLaMision", paso, "Curso 3 (de Morde)", cL, listOf(cS), true) as roidle.nucleo.RecogidaDirigida.Junta
        assertEquals(setOf("Morde"), solo.recogen)
        assertNull(caza.llamar("juntaDeLaMision", paso, "Curso 3 (de Morde)", cL, listOf(cS), false))
        // Mientras su piloto caza eso, a la líder se le apaga la recogida y a Morde no.
        lider.piloto.cola += paso.mision; cL.poner("mapaDelPiloto", MAPA); cL.poner("junta", solo)
        fun vuelta() { for (c in listOf(cL, cS)) { c.poner("ultimaRecogida", 0L); caza.llamar("recogidaAcompanante", c) } }
        vuelta()
        assertTrue(registro(), "[Grin] Misión: apago su recogida mientras el grupo junta ${d.objeto(JELLOPY)!!.nombre} para «Curso 3 (de Morde)»: con la Bolsa común, lo que " +
            "mate le toca a quien lo junta (Morde)." in registro())
        assertFalse(registro(), "[Morde] Misión" in registro())
        // Su piloto termina: vuelve.
        lider.config = config(false)
        lider.piloto.cola.clear()
        vuelta()
        assertTrue(registro(), "[Grin] Vuelvo a encender su recogida." in registro())
    }

    // ── La misión, cada uno en su zona (con dos que pegan: un Caballero que lleva el grupo y un Cruzado) ──

    private var n = 0
    private fun pieza(id: Int, donde: Long) = EnMochila(++n, id, if (donde == 2L) 4 else 5, 1, donde, 4)
    private val POCIONES = """"sobrevivencia":{"pocoesHp":{"itens":[504,503,505],"abaixoDe":50,"auto":false}}"""
    private fun numeros(nivel: Int, suyos: Atributos, sp: Int, zeny: Long, mochila: List<EnMochila>, clase: String): Map<String, Long> {
        val l = Luchador.armar(nivel, suyos, roidle.nucleo.HpDeClase.estimar(clase, nivel, suyos.vit).toInt(), emptyMap(), mochila, d, clase, sumarEquipo = true, nivelClase = 50)
        val mas = listOf(l.atributos.str - suyos.str, l.atributos.agi - suyos.agi, l.atributos.vit - suyos.vit, l.atributos.int - suyos.int, l.atributos.dex - suyos.dex, l.atributos.luk - suyos.luk)
        return Atributos.NOMBRES.zip(mas).associate { (n, v) -> "$n extra" to v.toLong() } + mapOf("Nivel base" to nivel.toLong(), "Nivel de clase" to 50L,
            "HP máximo" to l.hpMax.toLong(), "SP máximo" to sp.toLong(), "Zeny" to zeny, "ATK" to (l.atkStatus + l.atkArma).toLong(), "ATK arma" to l.atkRefino.toLong(),
            "HIT" to l.hit.toLong(), "FLEE" to l.flee.toLong(), "ASPD" to l.amotionMs.toLong(), "DEF" to l.defEquipo.toLong(), "DEF VIT" to l.defVit.toLong())
    }
    private fun ataques(vararg ids: Int) = ids.map { SkillDelBot(it, "", "", 10, true) }
    /** Lanza (Caballero 70) lleva el grupo con Escudo (Cruzado 70), que tiene «Farmear por mi cuenta» en su bot. */
    private fun lanzaYEscudo(): Acompanante {
        val deLanza = Atributos(79, 9, 48, 1, 31, 1)
        Registro.nombrePersonaje = "Lanza"; Registro.clase = 7; Registro.atributos = deLanza; Registro.paso = Paso.CAZANDO
        Registro.mochila = listOf(pieza(1463, 0x02L), pieza(2316, 0x10L), pieza(2505, 0x04L)); Registro.skills = ataques(56, 57, 5)
        Registro.config = JSONObject("{$POCIONES}"); Autopiloto.build = d.builds.first { it.id == "cavaleiro-lanca" }
        for ((k, v) in numeros(70, deLanza, 300, 9_000_000, Registro.mochila, "Knight")) Registro.aplicar(Evento.Parametro(k, v))
        val escudo = Acompanante(1).apply {
            nombre = "Escudo"; claseId = 14; atributos = Atributos(58, 7, 71, 9, 29, 1); build = d.builds.first { it.id == "templario-crux" }; skills = ataques(253, 5)
            mochila = listOf(pieza(1119, 0x02L), pieza(2105, 0x20L), pieza(2316, 0x10L), pieza(2505, 0x04L)); config = JSONObject("{$POCIONES}"); farmarPorConta = true
            for ((k, v) in numeros(70, atributos!!, 300, 5_000_000, mochila, "Crusader")) aplicar(Evento.Parametro(k, v))
            mapa = MAPA; paso = Paso.CAZANDO
        }
        Acompanantes.lista += escudo
        Registro.grupo = EstadoDeGrupo(true, true, listOf(MiembroDeGrupo("Lanza", MAPA, true, true, true, true, 1, 70), MiembroDeGrupo("Escudo", MAPA, true, true, false, false, 2, 70)), 1, 1)
        return escudo
    }
    /** Como arma el piloto la caza de una misión de matar Coco: todo lo demás del mapa, ignorado. */
    private fun cazarCoco() = PasoPiloto.Cazar("contrato-coco", Objetivo("matar-$COCO", "Derrota 30 Coco", 3, 30, MAPA, null, null), MAPA,
        d.mapas[MAPA]!!.spawn.map { it.first }.filter { it != COCO }, null)

    @Test fun `la mision con cada uno en su zona, si lo elegiste`() {
        val caza = nueva()
        val escudo = lanzaYEscudo()
        caza.conEllos(companero(escudo))
        val paso = cazarCoco()
        // Por omisión van juntos, como siempre.
        assertFalse(Preferencias.porSuCuenta(caza))
        Registro.mapaActual = MAPA
        caza.pilotoCaza(paso, "Cazar 30 Coco")
        assertNull(FarmeoDeEquipo.zonasDelPase)
        assertFalse(FarmeoDeEquipo.cazaSolo("Escudo"))
        // Con «Farmear por mi cuenta» (v1.375): Escudo aguanta solo ahí y entre los dos matan más Coco que juntos.
        Preferencias.guardarPorSuCuenta(caza, true)
        Registro.mapaActual = "prontera"
        caza.pilotoCaza(paso, "Cazar 30 Coco")
        val z = FarmeoDeEquipo.zonasDelPase!!
        assertEquals(listOf(FarmeoDeEquipo.MISION, "contrato-coco", MAPA, COCO, paso.ignorar), listOf(z.de, z.mision, z.mapa, z.mob, z.ignorar))
        assertEquals(setOf("Escudo"), z.zonas.farmean)
        assertTrue("${z.zonas}", z.zonas.abatesHora >= z.zonas.juntos * PilotoDelPase.MEJORA_EN_ZONAS)
        assertTrue(registro(), Regex("Misión «Cazar 30 Coco»: cada uno en su zona — Escudo caza su zona de .+ con «Farmear por mi cuenta» \\(≈ \\d+ Coco por hora entre todos; " +
            "juntos, ≈ \\d+\\): lo que se mata en el mismo mapa cuenta para las misiones de todos\\.").containsMatchIn(registro()))
        // Hasta que el líder llega al mapa de la misión, todos lo siguen.
        assertFalse(FarmeoDeEquipo.paseEnElMapa); assertFalse(FarmeoDeEquipo.cazaSolo("Escudo"))
        Registro.mapaActual = MAPA
        caza.llamar("marcarZonasDelPase")
        assertTrue(FarmeoDeEquipo.cazaSoloPorLaMision("Escudo"))
        // En su zona caza solo lo de la misión (lo mismo que ignora el líder) y su bot pasa a «Farmar»; el líder no se separa.
        assertEquals(paso.ignorar, FarmeoDeEquipo.filtroDe("Escudo"))
        assertEquals(EditarConfig.FARMAR, FarmeoDeEquipo.modoDe("Escudo", true))
        assertEquals("Misión", FarmeoDeEquipo.porQueFarmea("Escudo"))
        assertEquals(EditarConfig.SEGUIR, FarmeoDeEquipo.modoDe("Lanza", true))
        assertNull(FarmeoDeEquipo.filtroDe("Lanza"))
        // Lo del pase no las toca (el pase espera mientras el piloto caza), y lo del pase tampoco vale con el piloto cazando.
        caza.llamar("soltarZonasDelPase", FarmeoDeEquipo.PASE)
        assertTrue(FarmeoDeEquipo.cazaSoloPorLaMision("Escudo"))
        // Termina la misión (o el piloto pasa a otra cosa): todos vuelven con el líder.
        caza.pilotoCaza(null, null)
        assertNull(FarmeoDeEquipo.zonasDelPase); assertFalse(FarmeoDeEquipo.paseEnElMapa)
        assertEquals(EditarConfig.SEGUIR, FarmeoDeEquipo.modoDe("Escudo", false))
    }

    @Test fun `las zonas de la mision se sueltan si el piloto deja esa caza o lo apagas`() {
        val caza = nueva()
        val escudo = lanzaYEscudo()
        caza.conEllos(companero(escudo))
        Preferencias.guardarPorSuCuenta(caza, true)
        Registro.mapaActual = MAPA
        fun deNuevo() { caza.pilotoCaza(cazarCoco(), "Cazar 30 Coco"); assertTrue(FarmeoDeEquipo.cazaSoloPorLaMision("Escudo")) }
        deNuevo()
        // El piloto ya no caza en ese mapa.
        caza.poner("mapaDelPiloto", "prontera"); caza.llamar("marcarZonasDelPase"); assertNull(FarmeoDeEquipo.zonasDelPase)
        deNuevo()
        // Una salida a buscar piezas va primero.
        FarmeoDeEquipo.salida = salida("Lanza"); assertFalse(FarmeoDeEquipo.cazaSoloPorLaMision("Escudo"))
        caza.llamar("marcarZonasDelPase"); assertNull(FarmeoDeEquipo.zonasDelPase)
        FarmeoDeEquipo.salida = null
        deNuevo()
        // La apagas: en la vuelta siguiente del piloto, juntos.
        Preferencias.guardarPorSuCuenta(caza, false)
        caza.pilotoCaza(cazarCoco(), "Cazar 30 Coco")
        assertNull(FarmeoDeEquipo.zonasDelPase)
        // Lo que pide juntar un objeto, solo con la bolsa común: sin ella es de quien más daño hace, y lo que mate otro en su zona no le llega.
        Preferencias.guardarPorSuCuenta(caza, true)
        val junta = cazarCoco().let { it.copy(mision = "contrato-j", itemId = JELLOPY) }
        Preferencias.botinComunCache = false
        caza.pilotoCaza(junta, "Juntar"); assertNull(FarmeoDeEquipo.zonasDelPase)
        Preferencias.botinComunCache = true
        caza.pilotoCaza(junta, "Juntar")
        assertTrue(FarmeoDeEquipo.cazaSoloPorLaMision("Escudo"))
        assertEquals(setOf("Lanza"), FarmeoDeEquipo.junta?.recogen)
    }
}
