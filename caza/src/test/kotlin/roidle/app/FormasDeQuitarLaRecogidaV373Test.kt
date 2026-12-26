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
import roidle.nucleo.ConfigDeRol
import roidle.nucleo.Cuenta
import roidle.nucleo.EditarConfig
import roidle.nucleo.Evento
import roidle.nucleo.Paso
import roidle.nucleo.PlanDeFarmeo
import roidle.nucleo.RecogidaDirigida
import roidle.nucleo.Red
import roidle.nucleo.Riesgo
import roidle.nucleo.Sesion
import roidle.nucleo.TablaDeTamanos

/**
 * v1.373 (Angel, 26-dic, con la v1.372 puesta: «A pesar de estar apagado recogen los ítems creo que no funcionó, solamente para probar trata
 * de que también ignoren los ítems», «En el mismo bot hay un filtro para que ignore los ítems cada uno», «un soporte salió a refinar y al
 * regresar al mapa no desactivó la recogida y le empezaron a llegar items»).
 *
 * La v1.372 midió en su grupo que apagar la recogida no cambia a quién le llega lo de los monstruos. Aquí la app prueba además las otras
 * formas que tiene el Bot (lo que sueltan los monstruos del mapa en sus «Objetos ignorados», con la recogida apagada y encendida), mide de
 * cada una si lo de los demás le pasa a quien recoge o se pierde, y deja de devolverles la recogida cuando quien lleva el grupo no está
 * (Angel llevaba a Draus a mano en el juego cuando el soporte volvió del refino).
 */
class FormasDeQuitarLaRecogidaV373Test {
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
    private val A = RecogidaDirigida.Forma.APAGADA
    private val AF = RecogidaDirigida.Forma.APAGADA_Y_FILTRO
    private val F = RecogidaDirigida.Forma.FILTRO
    private val NO_CAMBIA = RecogidaDirigida.Resultado.NO_CAMBIA
    private val CON_FILTRO = "con la recogida apagada y lo que sueltan los monstruos en sus «Objetos ignorados»"
    private val ENCENDIDA_CON_FILTRO = "con la recogida encendida y lo que sueltan los monstruos en sus «Objetos ignorados»"
    private val min = 60_000L

    /** Al terminar, lo medido en el juego, como al arrancar la app (v1.375). */
    @After fun loMedido() { deCero(); RecogidaDirigida.sabido = RecogidaDirigida.MEDIDO }

    /** Como si no se hubiera medido nada en el juego: desde la v1.375 vale lo medido y la recogida no se dirige. */
    @Before fun deCero() {
        FarmeoDeEquipo.salida = null; FarmeoDeEquipo.enElMapa = false; FarmeoDeEquipo.junta = null
        PlanDeFarmeo.saltaElTurno = true; Preferencias.botinComunCache = true; FarmeoDeEquipo.recogida = ""; FarmeoDeEquipo.recogidaMedida = ""
        RecogidaDirigida.sabido = emptyMap(); FarmeoDeEquipo.recogidaMedidaCon = emptyMap()
        Registro.nombrePersonaje = ""; Registro.config = null; Registro.mapaActual = ""; Registro.paso = Paso.DETENIDO
        Registro.grupoMiembro = false; Registro.botin.vaciar(); Registro.piloto.cola.clear()
        Acompanantes.lista.clear()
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
    @Suppress("UNCHECKED_CAST")
    private fun Caza.conEllos(vararg c: Any) { (leer("companeros") as MutableList<Any>).addAll(c) }
    private fun config(recoge: Boolean, vararg ignora: Int) = JSONObject("""{"cacar":true,"coleta":{"ligada":$recoge,"raio":20,"ignorar":[${ignora.joinToString(",")}]}}""")
    private fun registro() = Registro.bitacora(60)
    private fun delGrupo(ranura: Int, quien: String, recoge: Boolean = true) = Acompanante(ranura).apply { nombre = quien; mapa = MAPA; paso = Paso.CAZANDO; config = config(recoge) }
    /** La última config que se le mandó guardar a esta sesión. */
    private fun Any.mandada(): JSONObject = (leer("sesion") as Sesion).enviada()
    private fun Sesion.enviada(): JSONObject = leer("configEnviada") as JSONObject

    private fun salida(vararg recogen: String) = PlanDeFarmeo.Salida(MAPA, PlanDeFarmeo.Modo.GRUPO, emptyList(), emptySet(), emptyMap(),
        recogen.map { PlanDeFarmeo.Aporte(PlanDeFarmeo.Pieza(it, SANDALIAS, "Sandalias [1]"), 1.0) }, 800.0, Riesgo.SEGURO, COCO, recogen = recogen.toSet())
    private fun enLaSalida(vararg recogen: String) { FarmeoDeEquipo.salida = salida(*recogen); FarmeoDeEquipo.enElMapa = true }

    /** Lo que sueltan los monstruos del mapa de la salida, como queda en los «Objetos ignorados». */
    private val delMapa get() = ConfigDeRol.botinDelMapa(MAPA, Registro.datos)
    private val partida = RecogidaDirigida.Partida(36.0, 14.0, 4.0)

    // ── El acompañante ──

    @Test fun `apagada no basto - al que no recoge se le pone ademas lo de los monstruos en sus objetos ignorados, y al terminar se le quita`() {
        val caza = nueva()
        caza.poner("sesion", cazando())
        Registro.nombrePersonaje = "Lanza"; Registro.mapaActual = MAPA
        val a = delGrupo(1, "Escudo")
        val c = companero(a)
        fun vuelta() { c.poner("ultimaRecogida", 0L); caza.llamar("recogidaAcompanante", c) }
        enLaSalida("Lanza")
        // Lo que dejó medido la v1.372: apagada, les sigue llegando. Sin con qué comparar todavía, solo se le apaga.
        RecogidaDirigida.sabido = mapOf(A to NO_CAMBIA)
        vuelta()
        assertTrue(registro(), "[Escudo] Equipo: apago su recogida mientras dura la búsqueda" in registro())
        assertFalse(registro(), "Objetos ignorados" in registro())
        assertTrue(ConfigDeRol.ignoradosDe(c.mandada()).isEmpty())
        a.config = c.mandada()
        // Ya se midió lo que le llega a quien recoge con todos recibiendo: se prueba con el filtro.
        caza.poner("partidaDeLaRecogida", MAPA to partida)
        vuelta()
        assertTrue(delMapa.toString(), SANDALIAS in delMapa && delMapa.size > 3)
        assertTrue(registro(), "[Escudo] Equipo: pongo en sus «Objetos ignorados» lo que sueltan los monstruos de $MAPA (${delMapa.size} objetos): " +
            "prueba para que lo que mate le toque a quien recoge (Lanza). Al terminar se los quito." in registro())
        assertFalse(EditarConfig.recogerDe(c.mandada()).first)
        assertEquals(delMapa, ConfigDeRol.ignoradosDe(c.mandada()))
        // Quedó así: no se toca más, y el informe lo dice.
        a.config = c.mandada()
        val antes = registro()
        repeat(3) { vuelta() }
        assertEquals(antes, registro())
        assertEquals("apagada y con lo de los monstruos en sus «Objetos ignorados» a Escudo", FarmeoDeEquipo.recogida)
        // Termina la salida: recoge otra vez y sin nada ignorado.
        FarmeoDeEquipo.salida = null; FarmeoDeEquipo.enElMapa = false
        vuelta()
        assertTrue(registro(), "[Escudo] Vuelvo a encender su recogida." in registro())
        assertTrue(registro(), "[Escudo] Con bolsa común: no ignora ningún objeto al recoger." in registro())
        assertTrue(EditarConfig.recogerDe(c.mandada()).first)
        assertTrue(ConfigDeRol.ignoradosDe(c.mandada()).isEmpty())
    }

    @Test fun `con las dos apagadas sin cambiar nada se prueba con la recogida encendida y lo de los monstruos ignorado`() {
        val caza = nueva()
        caza.poner("sesion", cazando())
        Registro.nombrePersonaje = "Lanza"; Registro.mapaActual = MAPA
        val a = delGrupo(1, "Escudo").apply { config = config(false, *delMapa.toIntArray()) }
        val c = companero(a)
        fun vuelta() { c.poner("ultimaRecogida", 0L); caza.llamar("recogidaAcompanante", c) }
        enLaSalida("Lanza")
        RecogidaDirigida.sabido = mapOf(A to NO_CAMBIA, AF to NO_CAMBIA)
        caza.poner("partidaDeLaRecogida", MAPA to partida)
        vuelta()
        assertTrue(registro(), "[Escudo] Equipo: vuelvo a encender su recogida: ahora pruebo con ella encendida y lo que sueltan los monstruos en sus «Objetos ignorados»." in registro())
        assertTrue(EditarConfig.recogerDe(c.mandada()).first)
        assertEquals(delMapa, ConfigDeRol.ignoradosDe(c.mandada()))
        a.config = c.mandada(); vuelta()
        assertEquals("encendida y con lo de los monstruos en sus «Objetos ignorados» a Escudo", FarmeoDeEquipo.recogida)
        // Y si ninguna cambió nada (v1.375; en la v1.373 quedaba apagada): recoge como siempre y sin nada ignorado, aunque siga la salida.
        RecogidaDirigida.sabido = mapOf(A to NO_CAMBIA, AF to NO_CAMBIA, F to NO_CAMBIA)
        vuelta()
        assertTrue(EditarConfig.recogerDe(c.mandada()).first)
        assertTrue(ConfigDeRol.ignoradosDe(c.mandada()).isEmpty())
    }

    // ── Quien lleva el grupo: sus propios ignorados se quedan ──

    @Test fun `a quien lleva el grupo se le pone lo de los monstruos ademas de lo que ya ignoraba, y al terminar se le quita eso y nada mas`() {
        val caza = nueva()
        val s = cazando()
        caza.poner("sesion", s)
        // Filo ignora por su cuenta las Sandalias (son del mapa) y un objeto de otra parte.
        val OTRO = 999_999
        Registro.nombrePersonaje = "Filo"; Registro.paso = Paso.CAZANDO; Registro.mapaActual = MAPA; Registro.config = config(true, SANDALIAS, OTRO)
        caza.conEllos(companero(delGrupo(2, "Lanza")))
        fun vuelta() { caza.poner("ultimaRecogidaPrincipal", 0L); caza.llamar("recogidaPrincipal", s) }
        enLaSalida("Lanza")
        RecogidaDirigida.sabido = mapOf(A to NO_CAMBIA)
        caza.poner("partidaDeLaRecogida", MAPA to partida)
        vuelta()
        val puestos = delMapa - SANDALIAS
        assertTrue(registro(), "Equipo: apago la recogida de Filo mientras dura la búsqueda" in registro())
        assertTrue(registro(), "Equipo: pongo en los «Objetos ignorados» de Filo lo que sueltan los monstruos de $MAPA (${puestos.size} objetos): " +
            "prueba para que lo que mate le toque a quien recoge (Lanza). Al terminar se los quito." in registro())
        assertFalse(EditarConfig.recogerDe(s.enviada()).first)
        assertEquals(delMapa + OTRO, ConfigDeRol.ignoradosDe(s.enviada()))
        assertEquals(puestos, Preferencias.filtroPuestoPorLaApp(caza, "filo"))
        assertTrue(Preferencias.recogidaApagadaPorLaApp(caza, "Filo"))
        // Quedó así.
        Registro.config = s.enviada()
        val antes = registro()
        vuelta()
        assertEquals(antes, registro())
        assertEquals("apagada y con lo de los monstruos en sus «Objetos ignorados» a Filo", FarmeoDeEquipo.recogida)
        // Termina la salida (también tras reiniciar la app: quedó guardado): se le enciende y se le quita lo que puso la app; lo suyo se queda.
        FarmeoDeEquipo.salida = null; FarmeoDeEquipo.enElMapa = false
        vuelta()
        assertTrue(registro(), "Equipo: vuelvo a encender la recogida de Filo." in registro())
        assertTrue(registro(), "Equipo: quito de los «Objetos ignorados» de Filo lo que le puso la app (${puestos.size} objetos)." in registro())
        assertTrue(EditarConfig.recogerDe(s.enviada()).first)
        assertEquals(setOf(SANDALIAS, OTRO), ConfigDeRol.ignoradosDe(s.enviada()))
        Registro.config = s.enviada()
        vuelta()
        assertTrue(Preferencias.filtroPuestoPorLaApp(caza, "Filo").isEmpty())
        assertFalse(Preferencias.recogidaApagadaPorLaApp(caza, "Filo"))
        // Sin salida no se le toca nada, ignore lo que ignore.
        val despues = registro()
        vuelta()
        assertEquals(despues, registro())
        // Lo suyo se queda todo aunque no quepa lo del mapa: con 298 objetos ignorados por su cuenta entran solo 2 de la app (el tope del juego es 300).
        val muchos = (800_001..800_298).toSet()
        assertEquals(delMapa.sorted().take(2).toSet(), ConfigDeRol.losQueCaben(delMapa, muchos))
        assertEquals(delMapa - SANDALIAS, ConfigDeRol.losQueCaben(delMapa, setOf(SANDALIAS, OTRO)))
        assertTrue(ConfigDeRol.losQueCaben(delMapa, (800_001..800_300).toSet()).isEmpty())
    }

    // ── Lo que viste al volver del refino: quien lleva el grupo, a mano en el juego ──

    @Test fun `con quien lleva el grupo a mano en el juego la recogida sigue apagada mientras cace ahi quien recoge`() {
        val caza = nueva()
        // Draus a mano en el juego: la app lo soltó y los demás lo siguen como líder externo.
        caza.poner("sesion", null); caza.poner("ranurasExternas", setOf(1, 2)); caza.poner("liderExterno", "Draus")
        Registro.nombrePersonaje = "Draus"; Registro.mapaActual = MAPA
        val morde = delGrupo(1, "MordeSlime"); val grin = delGrupo(2, "GrinSluner")
        val c = companero(morde)
        caza.conEllos(c, companero(grin))
        fun vuelta() { c.poner("ultimaRecogida", 0L); caza.llamar("recogidaAcompanante", c) }
        enLaSalida("GrinSluner")
        // MordeSlime vuelve del refino con la recogida encendida: se le apaga, aunque Draus no esté con la app (hasta la v1.372 se le dejaba
        // encendida, y a los que la tenían apagada se les volvía a encender).
        vuelta()
        assertTrue(registro(), "[MordeSlime] Equipo: apago su recogida mientras dura la búsqueda: con la Bolsa común, lo que mate le toca a quien recoge (GrinSluner)." in registro())
        morde.config = config(false)
        repeat(3) { vuelta() }
        assertFalse(registro(), "Vuelvo a encender su recogida" in registro())
        // GrinSluner sale un momento (la tienda, el refino): tampoco se toca.
        grin.mapa = "prontera"
        repeat(3) { vuelta() }
        assertFalse(registro(), "Vuelvo a encender su recogida" in registro())
        // Pero si lleva más de 3 min sin cazar ahí nadie que recoja, vuelven a recoger todos: lo de los monstruos no se queda sin dueño.
        @Suppress("UNCHECKED_CAST")
        (caza.leer("seRecogeEn") as MutableMap<String, Long>)[MAPA] = System.currentTimeMillis() - 4 * min
        vuelta()
        assertTrue(registro(), registro().trimEnd().endsWith("[MordeSlime] Vuelvo a encender su recogida."))
        // Y cuando GrinSluner vuelve, se le apaga otra vez.
        morde.config = config(true); grin.mapa = MAPA
        vuelta()
        assertEquals(2, Regex("\\[MordeSlime] Equipo: apago su recogida").findAll(registro()).count())
    }

    // ── La medida, de punta a punta ──

    /**
     * El grupo de Angel en el mapa, mirado cada minuto (en el teléfono, cada 15 s): GrinSluner recoge y a los otros tres se les quita lo de
     * los monstruos. El grupo mata 39 monstruos por minuto (lo de su informe).
     */
    private inner class Grupo(val caza: Caza, vararg otros: String = arrayOf("Draus", "MordeSlime", "SandSliner")) {
        val deGrin = roidle.nucleo.Botin()
        val deLosOtros = otros.associateWith { roidle.nucleo.Botin() }
        private var minuto = 0
        private var monstruos = 1_000L

        /**
         * Pasan [minutos]: cada minuto le llegan [aGrin] objetos a GrinSluner y [aCadaUno] a cada uno de los otros, que están de la [forma]
         * (la que tienen y la que deben tener), menos [cambiando], que sigue con la recogida apagada sola.
         */
        fun pasan(minutos: Int, forma: RecogidaDirigida.Forma, aGrin: Int, aCadaUno: Int, cambiando: String? = null) = repeat(minutos) {
            val t = minuto * min
            caza.llamar("vigilarLaRecogida", "GrinSluner", true, false, true, deGrin, MAPA, t, FarmeoDeEquipo.EQUIPO, false, null, monstruos)
            for ((quien, botin) in deLosOtros) {
                val tiene = if (quien == cambiando) A else forma
                caza.llamar("vigilarLaRecogida", quien, true, tiene.apaga, false, botin, MAPA, t, FarmeoDeEquipo.EQUIPO, tiene.ignora, forma, monstruos)
            }
            minuto++; monstruos += 39
            if (aGrin > 0) deGrin.agregar(SANDALIAS, aGrin)
            if (aCadaUno > 0) deLosOtros.values.forEach { it.agregar(SANDALIAS, aCadaUno) }
        }
        /** La forma que la app usa ahora para los que no recogen. */
        fun forma() = RecogidaDirigida.forma((caza.leer("partidaDeLaRecogida") as Pair<*, *>?)?.first == MAPA)
    }

    @Test fun `mide con la recogida apagada, prueba el filtro y, si lo de los demas le llega a quien recoge, queda asi`() {
        val caza = nueva()
        val g = Grupo(caza)
        // Como en el informe de Angel: con la recogida apagada a los tres les llega como a GrinSluner (14 por minuto a él, 12 a cada uno).
        g.pasan(4, A, 14, 12)
        assertTrue(PlanDeFarmeo.saltaElTurno); assertEquals(A, g.forma())
        g.pasan(1, A, 14, 12)
        assertFalse(PlanDeFarmeo.saltaElTurno)
        assertEquals("APAGADA=NO_CAMBIA", Preferencias.formasDeRecogida(caza))
        assertTrue(registro(), "Equipo: Draus tiene la recogida apagada y le siguieron llegando objetos de los monstruos (36 en 3 min; a GrinSluner, que recoge, 42 en 3 min): " +
            "el juego no salta su turno de la Bolsa común como dijo su asistente. Su recogida queda apagada igual (lo que le llega no depende de ella) y las piezas " +
            "se cuentan repartidas entre todos, como antes. Ahora pruebo $CON_FILTRO: en unos minutos se sabe si así lo suyo le llega a quien recoge." in registro())
        // Lo que le llegaba a quien recoge queda de punto de partida (36 por cada 100 monstruos), y la forma que sigue es con el filtro.
        assertEquals(AF, g.forma())
        // Mientras a uno todavía no le quedó el filtro no se concluye nada: lo medido mezclaría una forma con otra.
        g.pasan(6, AF, 50, 0, cambiando = "SandSliner")
        assertEquals("APAGADA=NO_CAMBIA", Preferencias.formasDeRecogida(caza))
        assertTrue(FarmeoDeEquipo.recogida, FarmeoDeEquipo.recogida.startsWith("recoge GrinSluner · apagada y con lo de los monstruos en sus «Objetos ignorados» a Draus, MordeSlime · " +
            "OJO, sus «Objetos ignorados» no quedaron como debían: SandSliner · midiendo lo que les llega — "))
        // Ya con los tres: se mide de nuevo desde ahí. No les llega nada y a GrinSluner le llega lo de los cuatro.
        g.pasan(4, AF, 50, 0)
        assertEquals("APAGADA=NO_CAMBIA", Preferencias.formasDeRecogida(caza))
        g.pasan(1, AF, 50, 0)
        assertTrue(PlanDeFarmeo.saltaElTurno)
        assertEquals("APAGADA=NO_CAMBIA,APAGADA_Y_FILTRO=PASA", Preferencias.formasDeRecogida(caza))
        assertTrue(registro(), "Equipo: comprobado: $CON_FILTRO, a Draus no le llega lo de los monstruos (0 en 3 min) y a GrinSluner, que recoge, le llega más que antes " +
            "(128 por cada 100 monstruos; antes, 36): lo del grupo le pasa a quien recoge. Queda así." in registro())
        assertEquals(AF, g.forma())
        // El informe: lo medido con cada forma y lo que ya se sabe.
        val informe = Registro.todo()
        assertTrue(informe, "Recogida · lo medido: GrinSluner (recoge): 42 en 3 min (36 por cada 100 monstruos) · Draus (apagada): 36 en 3 min" in informe)
        assertTrue(informe, "Recogida · lo medido $CON_FILTRO: GrinSluner (recoge): 150 en 3 min (128 por cada 100 monstruos) · Draus (apagada e ignora): 0 en 3 min " +
            "(0 por cada 100 monstruos)" in informe)
        assertTrue(informe, "→ no les llega lo de los monstruos y a quien recoge le llega más (128 por cada 100 monstruos; antes, 36): lo suyo le pasa a quien recoge (medido a las " in informe)
        assertTrue(informe, "Recogida · probado: con la recogida apagada: les sigue llegando igual · $CON_FILTRO: lo suyo le llega a quien recoge (se usa) · " +
            "$ENCENDIDA_CON_FILTRO: no hizo falta" in informe)
        // Se sigue midiendo y se dice una sola vez.
        g.pasan(10, AF, 50, 0)
        assertEquals(1, Regex("lo del grupo le pasa a quien recoge").findAll(registro()).count())
        assertEquals("APAGADA=NO_CAMBIA,APAGADA_Y_FILTRO=PASA", Preferencias.formasDeRecogida(caza))
    }

    @Test fun `si con el filtro lo de los demas no le llega a nadie se deshace, y se prueba la forma que sigue`() {
        val caza = nueva()
        val g = Grupo(caza)
        g.pasan(5, A, 14, 12)
        assertEquals(AF, g.forma())
        // Con el filtro y la recogida apagada no les llega, pero a GrinSluner le llega lo mismo que antes: lo suyo se pierde.
        g.pasan(5, AF, 14, 0)
        assertEquals("APAGADA=NO_CAMBIA,APAGADA_Y_FILTRO=SE_PIERDE", Preferencias.formasDeRecogida(caza))
        assertFalse(PlanDeFarmeo.saltaElTurno)
        assertTrue(registro(), "Equipo: $CON_FILTRO, a Draus no le llega lo de los monstruos (0 en 3 min), pero a GrinSluner, que recoge, le llega lo mismo que antes " +
            "(36 por cada 100 monstruos; antes, 36): lo que le tocaba a Draus no le llega a nadie. Ahora pruebo $ENCENDIDA_CON_FILTRO: en unos minutos se sabe si así " +
            "lo suyo le llega a quien recoge." in registro())
        assertEquals(F, g.forma())
        // Con la recogida encendida y todo ignorado les sigue llegando: ninguna forma cambia nada. Recogen todos (v1.375).
        g.pasan(5, F, 14, 12)
        assertEquals("APAGADA=NO_CAMBIA,APAGADA_Y_FILTRO=SE_PIERDE,FILTRO=NO_CAMBIA", Preferencias.formasDeRecogida(caza))
        assertTrue(registro(), "Equipo: Draus, $ENCENDIDA_CON_FILTRO, sigue recibiendo lo de los monstruos (36 en 3 min; a GrinSluner, que recoge, 42 en 3 min): " +
            "así tampoco cambia a quién le toca. Vuelven a recoger todos." in registro())
        assertNull(g.forma())
        assertFalse(PlanDeFarmeo.saltaElTurno)
        assertTrue(Registro.todo(), "Recogida: recogen todos. Medido en el juego: con la recogida apagada les sigue llegando igual, y lo que va a sus «Objetos " +
            "ignorados» no le llega a nadie. Con la Bolsa común, lo de cada baja va por turnos entre los del grupo." in Registro.todo())
    }

    @Test fun `con poco caido para quien recoge se sigue midiendo antes de probar otra forma`() {
        val caza = nueva()
        val g = Grupo(caza, "Draus")
        // En 3 min a quien recoge le llegaron 15 (menos de 30): se sabe que al otro le sigue llegando, pero no alcanza de punto de partida.
        g.pasan(5, A, 5, 4)
        assertEquals("APAGADA=NO_CAMBIA", Preferencias.formasDeRecogida(caza))
        assertEquals(A, g.forma())
        assertFalse(registro(), "Ahora pruebo" in registro())
        // La misma medida sigue creciendo: a los 6 min ya son 30, y se pasa a probar el filtro.
        g.pasan(2, A, 5, 4)
        assertEquals(A, g.forma())
        g.pasan(1, A, 5, 4)
        assertEquals(AF, g.forma())
        assertTrue(registro(), "Ahora pruebo $CON_FILTRO" in registro())
        assertTrue(FarmeoDeEquipo.recogidaMedida, FarmeoDeEquipo.recogidaMedida.startsWith("GrinSluner (recoge): 30 en 6 min (13 por cada 100 monstruos) · Draus (apagada): 24 en 6 min"))
    }

    // ── Lo que se guarda ──

    @Test fun `lo que midio la v1_372 vale para la primera forma`() {
        val caza = nueva()
        assertEquals("", Preferencias.formasDeRecogida(caza))
        caza.guardado("preferencias").edit().putBoolean("turno_no_salta", true).apply()
        assertEquals("APAGADA=NO_CAMBIA", Preferencias.formasDeRecogida(caza))
        assertEquals(mapOf(A to NO_CAMBIA), RecogidaDirigida.deTexto(Preferencias.formasDeRecogida(caza)))
        Preferencias.guardarFormasDeRecogida(caza, "APAGADA=NO_CAMBIA,FILTRO=PASA")
        assertEquals(mapOf(A to NO_CAMBIA, F to RecogidaDirigida.Resultado.PASA), RecogidaDirigida.deTexto(Preferencias.formasDeRecogida(caza)))
        assertTrue(Preferencias.filtroPuestoPorLaApp(caza, "Filo").isEmpty())
        Preferencias.guardarFiltroPuestoPorLaApp(caza, "Filo", setOf(909, 501))
        assertEquals(setOf(501, 909), Preferencias.filtroPuestoPorLaApp(caza, "filo"))
        Preferencias.guardarFiltroPuestoPorLaApp(caza, "FILO", emptySet())
        assertTrue(Preferencias.filtroPuestoPorLaApp(caza, "Filo").isEmpty())
    }
}
