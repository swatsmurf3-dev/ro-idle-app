package roidle.app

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
import roidle.nucleo.Cuenta
import roidle.nucleo.EnMochila
import roidle.nucleo.Evento
import roidle.nucleo.Paso
import roidle.nucleo.PlanDeRefino
import roidle.nucleo.Red
import roidle.nucleo.ReglasDeForja
import roidle.nucleo.Sesion
import roidle.nucleo.TablaDeTamanos
import roidle.nucleo.ViajeALaForja

/**
 * v1.383 (Angel: «que no vaya cuando tenga exactamente las cantidades para hacerlo 1 vez… Agrega una opción para yo poner cuántos minerales mínimo se
 * ocupan para ir»): el reloj de la forja de la caza, con la opción guardada, y el del almacén. El viaje en sí se prueba en el núcleo (ForjaV383Test).
 */
class MinimoDeMineralesV383Test {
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

    private val d = Registro.datos
    private val ELUNIUM = 985; private val BRUTO = 757; private val min = 60_000L
    /** Una armadura y unas botas que se refinan, sin build: todo lo puesto se refina por igual. */
    private val armadura = d.objetos.first { it.equipo?.grupo == "Armor" && it.equipo!!.refinable && it.equipo!!.donde == 16 }
    private val botas = d.objetos.first { it.equipo?.grupo == "Armor" && it.equipo!!.refinable && it.equipo!!.donde == 64 }
    private fun nombre(id: Int) = d.objeto(id)!!.nombre
    private fun pila(indice: Int, id: Int, n: Int) = EnMochila(indice, id, 3, n, 0L, 0)
    private val puestas = listOf(EnMochila(1, armadura.id, 5, 1, 16L, 4), EnMochila(2, botas.id, 5, 1, 64L, 4))

    private val progresion = Autopiloto.progresionEquipo; private val reserva = Autopiloto.reserva; private val minimo = Autopiloto.minMinerales
    @Before fun antes() { deCero(); Autopiloto.progresionEquipo = true; Autopiloto.reserva = 50_000; Autopiloto.minMinerales = 10 }
    @After fun despues() { deCero(); Autopiloto.progresionEquipo = progresion; Autopiloto.reserva = reserva; Autopiloto.minMinerales = minimo }
    private fun deCero() {
        Registro.nombrePersonaje = ""; Registro.paso = Paso.DETENIDO; Registro.mochila = emptyList(); Registro.grupo = null; Registro.grupoMiembro = false
        (Registro.leer("lineas") as MutableCollection<*>).clear(); Acompanantes.lista.clear(); Autopiloto.estadoForja = ""; Autopiloto.planesEquipo = emptyMap()
    }

    private val almacenes by lazy { AlmacenesEnArchivos(tmp.root) }
    private val caza by lazy { Caza(almacenes, LadoDeMentira()) }
    private lateinit var a: Acompanante
    private lateinit var sesion: Sesion

    /** Bruma cazando con lo puesto a +4 y [suelto] en la mochila: con el bot encendido, el HP lleno y conectada hace más de un minuto. */
    @Suppress("UNCHECKED_CAST") private fun bruma(vararg suelto: EnMochila, zeny: Long = 200_000, peso: Long = 4_000) {
        a = Acompanante(1).apply { nombre = "Bruma"; paso = Paso.CAZANDO; mapa = "pay_fild04"; botLigado = true; mochila = puestas + suelto }
        for ((n, v) in listOf("Nivel base" to 60L, "Zeny" to zeny, "HP" to 900L, "HP máximo" to 1_000L, "Peso" to peso, "Peso máximo" to 24_000L)) a.aplicar(Evento.Parametro(n, v))
        sesion = Sesion(sinRed, TablaDeTamanos.delRecurso()) {}
        sesion.apply { poner("paso", Paso.CAZANDO); poner("conectada", true); poner("conexion", 1); poner("botLigado", true); poner("mapa", "pay_fild04")
            poner("ahora", 200_000L); poner("redConfiableDesde", 1L); poner("zeny", zeny); mochila.poner(a.mochila); datosDelJuego = d }
        val c = Class.forName("roidle.app.Caza\$Companero").declaredConstructors.first { it.parameterCount == 4 }.apply { isAccessible = true }
            .newInstance(a, sesion, RedOkHttp({ it.run() }, {}, { _, _ -> }, { _, _, _ -> }), Cuenta("u", "c", "Bruma"))
        (caza.leer("companeros") as MutableList<Any>).apply { clear(); add(c) }
        Acompanantes.lista.clear(); Acompanantes.lista += a
    }
    /** Una vuelta del reloj de la forja: lo que dice «Forja:». */
    private fun forja(): String { caza.llamar("revisarForja", null); return Autopiloto.estadoForja }
    private fun registro() = Registro.bitacora(20)
    private val progreso get() = caza.guardado("progresion-equipo")
    private val almacen get() = caza.guardado("armazem")
    /** Lo que vio en su almacén la última vez, y hace cuánto fue. */
    private fun enLaKafra(contenido: String, hace: Long = 60 * min) =
        almacen.edit().putString("contenido:Bruma", contenido).putLong("contenidoEn:Bruma", 1).putLong("visita:Bruma", System.currentTimeMillis() - hace).apply()

    @Test fun `con minerales para una vez no va, y dice cuantos le faltan`() {
        bruma(pila(5, ELUNIUM, 2))
        assertEquals("Bruma: espera a juntar 10 minerales para ir a la forja: lleva 2 (2 ${nombre(ELUNIUM)}).", forja())
        assertFalse(sesion.enViajeALaForja)
        // Ni a purificar con 5 brutos.
        bruma(pila(5, BRUTO, 5))
        assertEquals("Bruma: espera a juntar 10 minerales para ir a la forja: lleva 1 (5 ${nombre(BRUTO)}).", forja())
        assertNull(sesion.ocupacion())
        // Sin ninguno, no la nombra por cada uno: lo dice una vez.
        bruma()
        assertEquals("Nada que refinar ni purificar. Sin minerales de los que usan sus piezas (va con 10 o más): Bruma.", forja())
        // Con todo lo puesto del Edén, tampoco.
        bruma(pila(5, ELUNIUM, 40)); a.mochila = a.mochila.filter { !it.equipado }
        assertEquals("Nada que refinar ni purificar. Sin nada que se refine: Bruma.", forja())
        assertFalse(registro(), "voy" in registro())
    }

    @Test fun `con el minimo sale en un solo viaje y no manda otro mientras tanto`() {
        bruma(pila(5, ELUNIUM, 4), pila(6, BRUTO, 30))
        assertEquals("Última acción: Bruma va a la forja con 10 minerales (4 ${nombre(ELUNIUM)}, 30 ${nombre(BRUTO)}).", forja())
        assertTrue(sesion.enViajeALaForja); assertEquals("purificando minerales", sesion.ocupacion())
        assertTrue(registro(), "con 10 minerales (4 ${nombre(ELUNIUM)}, 30 ${nombre(BRUTO)}). En un solo viaje purifico y refino lo que alcance, primero ${nombre(armadura.id)} +4 → +5." in registro())
        // A mitad del viaje no se recalcula nada (la pieza está fuera y los minerales, a medio gastar).
        a.mochila = puestas; assertTrue(forja().startsWith("Última acción: Bruma va a la forja"))
        assertEquals(1, registro().lines().count { "Forja [" in it })
        // Y al volver, 10 min entre viajes.
        bruma(pila(5, ELUNIUM, 12))
        assertEquals("Bruma: tiene para la forja 12 minerales (12 ${nombre(ELUNIUM)}), pero espera 11 min entre viajes a la forja.", forja().replace("espera 10 min", "espera 11 min"))
    }

    @Test fun `tu minimo manda, y se guarda`() {
        assertEquals("sin haber elegido", 10, AlmacenesEnArchivos(tmp.newFolder()).let { Autopiloto.minMinerales = 77; Preferencias.cargarAutopiloto(it); Autopiloto.minMinerales })
        Autopiloto.minMinerales = 2; bruma(pila(5, ELUNIUM, 2)); forja()
        assertEquals("con 2, como antes", "en el refinador", sesion.ocupacion())
        progreso.edit().clear().apply()
        Autopiloto.minMinerales = 30; bruma(pila(5, ELUNIUM, 28))
        assertEquals("Bruma: espera a juntar 30 minerales para ir a la forja: lleva 28 (28 ${nombre(ELUNIUM)}).", forja())
        Preferencias.guardarAutopiloto(almacenes); Autopiloto.minMinerales = 10
        Preferencias.cargarAutopiloto(AlmacenesEnArchivos(tmp.root))
        assertEquals(30, Autopiloto.minMinerales); assertEquals(30, PlanDeRefino.minimoParaIr)
        // Nunca menos que un intento ni más de lo que se junta.
        Autopiloto.minMinerales = 0; assertEquals(2, Autopiloto.minMinerales)
        Autopiloto.minMinerales = 5_000; assertEquals(100, Autopiloto.minMinerales)
    }

    @Test fun `si con lo del almacen llega al minimo pasa antes por la Kafra`() {
        enLaKafra("""{"$ELUNIUM":30,"$BRUTO":8}""")
        bruma(pila(5, ELUNIUM, 2))
        assertEquals("Última acción: Bruma va a la forja con 32 minerales (32 ${nombre(ELUNIUM)}).", forja())
        assertEquals("en el almacén de la Kafra", sesion.ocupacion()); assertTrue(sesion.enViajeALaForja)
        assertTrue(registro(), "voy por la Kafra y llego a la forja con 32 minerales (32 ${nombre(ELUNIUM)}). En un solo viaje refino lo que alcance" in registro())
        assertTrue("cuenta como visita a la Kafra", System.currentTimeMillis() - almacen.getLong("visita:Bruma", 0) < min)
    }

    @Test fun `si ahora no puede ir a la Kafra lo dice, y va directo solo si le alcanza`() {
        enLaKafra("""{"$ELUNIUM":30}""", hace = 5 * min + 1_000)
        bruma(pila(5, ELUNIUM, 2))
        val espera = "Bruma: espera a juntar 10 minerales para ir a la forja: lleva 2 (2 ${nombre(ELUNIUM)}); en el almacén hay 30 ${nombre(ELUNIUM)}, pero "
        assertEquals(espera + "a la Kafra puede volver en 25 min.", forja())
        enLaKafra("""{"$ELUNIUM":30}"""); Preferencias.guardarArmazemAutomatico(caza, false)
        assertEquals(espera + "«Guardar en el almacén de la Kafra» está apagado.", forja())
        Preferencias.guardarArmazemAutomatico(caza, true)
        // Con la mochila llena de lo que no guarda, no caben.
        a.aplicar(Evento.Parametro("Peso", 16_700)); assertEquals(espera + "no le caben con lo que lleva.", forja())
        // Con lo de la mochila le alcanza: directo.
        enLaKafra("""{"$ELUNIUM":30}""", hace = 5 * min)
        bruma(pila(5, ELUNIUM, 14)); forja()
        assertEquals("en el refinador", sesion.ocupacion())
    }

    @Test fun `con el zeny para poco tampoco va, y con el bot apagado lo dice`() {
        bruma(pila(5, ELUNIUM, 40), zeny = 55_000)
        assertEquals("Bruma: lleva 40 ${nombre(ELUNIUM)}, pero el zeny sin tocar su reserva le alcanza para 2 intentos y espera a 5.", forja())
        bruma(pila(5, ELUNIUM, 40)); a.botLigado = false
        assertEquals("Bruma: tiene para la forja 40 minerales (40 ${nombre(ELUNIUM)}), pero su bot está apagado.", forja())
        assertNull(sesion.ocupacion())
    }

    @Test fun `lo que la forja no dejo intentar espera una hora y la purificacion que no salio, tambien`() {
        bruma(pila(5, ELUNIUM, 40))
        // El viaje de antes: la forja no se abrió.
        fun termino(motivo: String, conPiezas: Boolean) = ViajeALaForja(ReglasDeForja(d, a.mochila), 10).also { v ->
            if (conPiezas) v.sinLlegar(a.mochila, 200_000); v.terminar(motivo); sesion.poner("viajeTerminado", v) }
        termino("la forja no se abrió", true)
        assertEquals("Bruma: ${nombre(armadura.id)} +4 → +5 listo, pero ya se intentó hace poco; vuelve a intentarlo en 60 min (mira «Forja» en el registro).",
            forja().replace("en 61 min", "en 60 min"))
        assertNull("se toma una sola vez", sesion.tomarViajeALaForja())
        // Pasada la hora, va.
        for (o in puestas) progreso.edit().putLong("refino:Bruma:${o.itemId}:4", System.currentTimeMillis() - 61 * min).apply()
        forja(); assertEquals("en el refinador", sesion.ocupacion())
        // Los brutos no cuentan mientras espera por la purificación que no salió.
        progreso.edit().clear().putInt("purificarSeguidos:Bruma", 1).putLong("purificar:Bruma", System.currentTimeMillis() - 10 * min).apply()
        bruma(pila(5, ELUNIUM, 4), pila(6, BRUTO, 40))
        assertEquals("Bruma: espera a juntar 10 minerales para ir a la forja: lleva 4 (4 ${nombre(ELUNIUM)}); 40 ${nombre(BRUTO)} sin contar (la última purificación no salió).", forja())
        progreso.edit().putLong("purificar:Bruma", System.currentTimeMillis() - 61 * min).apply()
        forja(); assertEquals("purificando minerales", sesion.ocupacion())
    }

    @Test fun `la visita a la Kafra por el peso sigue a la forja, y por minerales sueltos ya no va`() {
        // Antes iba por los 2 que le faltaban a la forja.
        enLaKafra("""{"$ELUNIUM":2}"""); bruma(); forja(); caza.llamar("revisarArmazem", null)
        assertNull(sesion.ocupacion())
        // Con la mochila pesada de minerales que sobran, va; lo que usa la forja lo decide allí, con el almacén abierto.
        almacen.edit().clear().apply(); bruma(pila(5, ELUNIUM, 8), pila(7, 984, 60), peso = 15_600); forja()
        assertNull("con 8 espera", sesion.ocupacion())
        caza.llamar("revisarArmazem", null)
        assertEquals("en el almacén de la Kafra", sesion.ocupacion()); assertTrue(sesion.enViajeALaForja)
        assertTrue(registro(), "voy a la Kafra de Prontera (mochila al 65%, " in registro())
        // Con «Comprar y refinar equipo» apagado para él, solo guarda.
        almacen.edit().clear().apply(); bruma(pila(5, ELUNIUM, 8), pila(7, 984, 60), peso = 15_600)
        Preferencias.guardarDeCadaUno(caza, "Bruma", "equipo", false); forja(); caza.llamar("revisarArmazem", null)
        assertEquals("en el almacén de la Kafra", sesion.ocupacion()); assertFalse(sesion.enViajeALaForja)
        Preferencias.guardarDeCadaUno(caza, "Bruma", "equipo", true)
    }
}
