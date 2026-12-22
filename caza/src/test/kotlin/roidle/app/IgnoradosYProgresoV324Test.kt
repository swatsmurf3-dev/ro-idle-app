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
import roidle.nucleo.EditarConfig
import roidle.nucleo.Evento
import roidle.nucleo.Paso
import roidle.nucleo.PilotoDelPase
import roidle.nucleo.Red
import roidle.nucleo.Riesgo
import roidle.nucleo.Sesion
import roidle.nucleo.TablaDeTamanos

/**
 * v1.324: lo que ignoras no se pierde al pasar de una caza a otra (del pase a una carta, del equipo al pase, de las misiones al pase), y lo que
 * cazan las que juegan solas suma en su día aunque el grupo esté con una misión o el pase.
 */
class IgnoradosYProgresoV324Test {
    @get:Rule val tmp = TemporaryFolder()

    private class Lado : LadoDeLaCaza {
        override fun enCurso(texto: String) = true
        override fun avisar(id: Int, titulo: String, texto: String) { }
        override fun despierto(si: Boolean) { }
        override fun termino() { }
        override fun alReloj(tranquilo: Boolean) { }
        override fun alertaDeCuenta(e: Evento.AlertaDeCuenta, quien: String): Pair<String, String>? = null
    }

    private object RedMuda : Red {
        override fun abrir(url: String) = 1
        override fun enviar(conexion: Int, datos: ByteArray) { }
        override fun cerrar(conexion: Int) { }
    }

    private val tuyos = listOf(1002)
    private val filtro = listOf(1007, 1008, 1010, 1063)
    private lateinit var alm: AlmacenesEnArchivos
    private lateinit var caza: Caza
    private lateinit var sesion: Sesion

    @Before fun abrir() {
        alm = AlmacenesEnArchivos(tmp.root)
        caza = Caza(alm, Lado())
        sesion = Sesion(RedMuda, TablaDeTamanos.delRecurso()) { }
        poner(sesion, "paso", Paso.CAZANDO)
        poner(caza, "sesion", sesion); poner(caza, "nombrePrincipal", "Ana")
        Registro.paso = Paso.CAZANDO
        Registro.mapaActual = "prt_fild08"
        Registro.piloto.cola.clear()
        Registro.paseObjetivo = null
        // La caza de ahora ignora a todos menos al suyo; lo tuyo está guardado aparte.
        servidorTiene(filtro)
    }

    @After fun cerrar() {
        caza.alCerrar("Terminó la prueba.")
        Registro.paso = Paso.DETENIDO; Registro.mapaActual = ""; Registro.config = null; Registro.paseObjetivo = null; Registro.objetivoDeCarta = false; Registro.paseTexto = ""
        Registro.piloto.cola.clear(); Acompanantes.lista.clear()
    }

    private fun poner(o: Any, campo: String, v: Any?) = o.javaClass.getDeclaredField(campo).apply { isAccessible = true }.set(o, v)
    private fun llamar(n: String, vararg x: Any?): Any? = Caza::class.java.declaredMethods.first { it.name == n }.apply { isAccessible = true }.invoke(caza, *x)
    private fun servidorTiene(l: List<Int>) { Registro.config = EditarConfig.evitar(JSONObject("{\"caca\":{\"ignorar\":[]}}"), l) }
    private fun guardadoDelPase() = Preferencias.evitarAntesDelPase(alm, "Ana")
    private fun guardadoDelPiloto() = Preferencias.evitarAntesDelPiloto(alm, "Ana")
    private fun cazarLoSiguiente(mob: Int, etiqueta: String) = llamar("cazarObjetivo", sesion, emptyList<Any>(), mob,
        PilotoDelPase.Mapa("prt_fild08", 100.0, listOf(1113), Riesgo.entries.first()), etiqueta, "x", setOf("Ana"), "y")

    @Test fun `del pase a una carta en la misma vuelta - lo que ignorabas sigue guardado`() {
        Preferencias.guardarEvitarAntesDelPase(alm, "Ana", tuyos)
        poner(caza, "paseEnCurso", true)
        llamar("terminarPase", sesion, null, "Pase")
        // Se le pidió al servidor, que todavía no contestó: empieza la carta.
        cazarLoSiguiente(1002, "Cartas")
        assertEquals(tuyos, guardadoDelPase())
        // Y al terminar la carta también vuelve lo tuyo.
        llamar("terminarPase", sesion, null, "Cartas")
        assertEquals(tuyos, guardadoDelPase())
        servidorTiene(tuyos)
        llamar("devolverEvitadosDelPase", sesion)
        assertNull(guardadoDelPase())
        assertEquals(tuyos, EditarConfig.evitadosDe(Registro.config!!))
    }

    @Test fun `de una misión al pase - lo que ignorabas sigue guardado`() {
        Preferencias.guardarEvitarAntesDelPiloto(alm, "Ana", tuyos)
        llamar("devolverEvitadosDelPiloto", sesion)
        cazarLoSiguiente(1002, "Pase")
        assertEquals(tuyos, guardadoDelPase())
        // El pase se encarga de devolverlo.
        llamar("devolverEvitadosDelPiloto", sesion)
        assertNull(guardadoDelPiloto())
        assertEquals(tuyos, guardadoDelPase())
    }

    @Test fun `mientras el servidor contesta, terminar el pase no se repite en cada vuelta`() {
        Preferencias.guardarEvitarAntesDelPase(alm, "Ana", tuyos)
        assertEquals(true, llamar("faltaDevolverLoDelPase"))
        llamar("terminarPase", sesion, null, "Pase")
        assertEquals(false, llamar("faltaDevolverLoDelPase"))
        assertEquals(tuyos, guardadoDelPase())
    }

    private fun sola(nombre: String) = Acompanante(3).apply {
        this.nombre = nombre; paso = Paso.CAZANDO; botLigado = true; mapa = "gef_fild07"; independiente = true
        Acompanantes.lista += this
    }

    /** Dos fotos seguidas, con [exp] ganada en medio: si suma en su día. */
    private fun suma(a: Acompanante, exp: Double = 500.0): Boolean {
        val antes = Registro.progreso.delDia(a.nombre, Registro.hoy()).exp
        Registro.anotarProgreso(); Thread.sleep(5)
        a.expGanada += exp
        Registro.anotarProgreso()
        return Registro.progreso.delDia(a.nombre, Registro.hoy()).exp - antes == exp
    }

    @Test fun `el grupo con el pase o una misión - la que juega sola suma en su día`() {
        val dora = sola("Dora V324")
        Registro.paseObjetivo = 1002
        assertTrue(suma(dora))
        // Lo suyo sí cuenta como caza de un solo monstruo: su misión, su carta, su pase.
        dora.mapaDeSuObjetivo = "prt_fild08"
        assertFalse(suma(dora))
        dora.mapaDeSuObjetivo = null; dora.mapaDeSuMision = "prt_fild08"
        assertFalse(suma(dora))
        // Y con el grupo cazando el mapa, tampoco (antes sí: solo miraba al grupo).
        Registro.paseObjetivo = null
        assertFalse(suma(dora))
        dora.mapaDeSuMision = null
        assertTrue(suma(dora))
    }

    @Test fun `la que va con el grupo o sigue a otra cuenta - lo de su líder`() {
        val eva = sola("Eva V324").apply { independiente = false }
        Registro.paseObjetivo = 1002
        assertFalse(suma(eva))
        val fina = Acompanante(1).apply { nombre = "Fina V324"; independiente = true; lideraGrupo = true; Acompanantes.lista += this }
        eva.independiente = true; eva.sigueA = 1
        assertTrue(suma(eva))
        fina.mapaDeSuObjetivo = "prt_fild08"
        assertFalse(suma(eva))
        // Si a quien sigue la juegas a mano, nadie le puso un solo monstruo.
        eva.sigueA = null; eva.liderAMano = "Fina V324"
        assertTrue(suma(eva))
    }
}
