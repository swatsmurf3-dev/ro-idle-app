package roidle.app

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
import roidle.nucleo.EnMochila
import roidle.nucleo.Evento
import roidle.nucleo.Luchador
import roidle.nucleo.PiezasBuscadas
import roidle.nucleo.PilotoDelPase
import roidle.nucleo.PlanDeFarmeo
import roidle.nucleo.Red
import roidle.nucleo.Riesgo
import roidle.nucleo.Sesion
import roidle.nucleo.TablaDeTamanos

/**
 * v1.356 (Angel, con la v307: «el manto de vali ya le cayó a GrinSluner desde hace rato y siguen cazando buscando ese item»): en cuanto le cae la
 * pieza a su dueño, se vuelve a elegir qué buscar; antes, solo cada 15 minutos. En la vuelta de la caza, para quien lleva lo suyo y para el grupo
 * del autopiloto.
 */
class LaPiezaQueCaeV356Test {
    @get:Rule val tmp = TemporaryFolder()

    private class LadoDeMentira : LadoDeLaCaza {
        override fun enCurso(texto: String): Boolean = true
        override fun avisar(id: Int, titulo: String, texto: String) {}
        override fun despierto(si: Boolean) {}
        override fun termino() {}
        override fun alReloj(tranquilo: Boolean) {}
        override fun alertaDeCuenta(e: Evento.AlertaDeCuenta, quien: String): Pair<String, String>? = null
    }

    private val MANTO = 2517
    private val sinRed = object : Red {
        override fun abrir(url: String): Int = 1
        override fun enviar(conexion: Int, datos: ByteArray) {}
        override fun cerrar(conexion: Int) {}
    }
    private fun lleva(indice: Int, id: Int, puesto: Long = 0L) = EnMochila(indice, id, 5, 1, puesto, 0)
    private fun integrante(n: String, m: List<EnMochila>) =
        PlanDeFarmeo.Integrante(n, Luchador.armar(93, Atributos(1, 73, 28, 14, 92, 36), 6882, emptyMap(), emptyList(), Registro.datos, "Hunter"), "Hunter", null, m)

    @Before @After fun deCero() {
        FarmeoDeEquipo.salida = null; FarmeoDeEquipo.seguimiento = null; FarmeoDeEquipo.texto = ""; FarmeoDeEquipo.enElMapa = false
        Registro.mochila = emptyList(); Registro.nombrePersonaje = ""; Registro.paseObjetivo = null; Acompanantes.lista.clear()
    }

    private fun Any.campo(n: String) = javaClass.getDeclaredField(n).apply { isAccessible = true }
    private fun Any.poner(n: String, v: Any?) = campo(n).set(this, v)
    private fun Any.leer(n: String): Any? = campo(n).get(this)
    private fun nueva() = Caza(AlmacenesEnArchivos(tmp.root), LadoDeMentira()).also { Preferencias.guardarFarmearEquipo(it, true) }

    @Test fun `quien lleva lo suyo elige otra vez en cuanto le cae`() {
        val caza = nueva()
        val a = Acompanante(1).apply { nombre = "GrinSluner"; independiente = true; nivel = 93; mochila = listOf(lleva(1, 2571, 4)) }
        val red = RedOkHttp({ it.run() }, {}, { _, _ -> }, { _, _, _ -> })
        val c = Class.forName("roidle.app.Caza\$Companero").declaredConstructors.first { it.parameterCount == 4 }.apply { isAccessible = true }
            .newInstance(a, Sesion(sinRed, TablaDeTamanos.delRecurso()) {}, red, Cuenta("u", "c", "GrinSluner"))
        val pieza = PlanDeFarmeo.Pieza("GrinSluner", MANTO, "Manto de Vali")
        c.poner("objetivo", CazaPorSuCuenta.Objetivo(CazaPorSuCuenta.Tipo.EQUIPO, 1735, PilotoDelPase.Mapa("kh_dun02", 100.0, emptyList(), Riesgo.SEGURO), "",
            piezas = listOf(PlanDeFarmeo.Aporte(pieza, 0.4))))
        c.poner("piezasBuscadas", PiezasBuscadas(listOf(pieza), listOf(integrante("GrinSluner", a.mochila))))
        val hace2min = System.currentTimeMillis() - 2 * 60_000L
        c.poner("objetivoEn", hace2min); c.poner("objetivoNivel", 93)
        val revisar = Caza::class.java.declaredMethods.single { it.name == "revisarSuObjetivo" }.apply { isAccessible = true }

        assertEquals(true, revisar.invoke(caza, c, System.currentTimeMillis()))
        assertEquals("no cayó nada: espera sus 15 minutos", hace2min, c.leer("objetivoEn"))

        a.mochila = a.mochila + lleva(9, MANTO)
        assertEquals(true, revisar.invoke(caza, c, System.currentTimeMillis()))
        assertFalse("se eligió otra vez", c.leer("objetivoEn") == hace2min)
        assertNull("una vez por pieza", c.leer("piezasBuscadas"))
        assertTrue("[GrinSluner] Equipo: Manto de Vali ya le cayó a GrinSluner: elijo qué buscar ahora." in Registro.bitacora(400))
    }

    @Test fun `el grupo del autopiloto, igual`() {
        val caza = nueva()
        val s = Sesion(sinRed, TablaDeTamanos.delRecurso()) {}
        Registro.nombrePersonaje = "Draus"; Registro.mochila = listOf(lleva(1, 2608, 8))
        val quien = Autopiloto.fotosDelGrupo().first().quien
        val pieza = PlanDeFarmeo.Pieza(quien, 2618, "Correa de Matyr")
        FarmeoDeEquipo.salida = PlanDeFarmeo.Salida("in_sphinx2", PlanDeFarmeo.Modo.GRUPO, emptyList(), emptySet(), emptyMap(),
            listOf(PlanDeFarmeo.Aporte(pieza, 1.1)), 100.0, Riesgo.SEGURO, 1146)
        val hace2min = System.currentTimeMillis() - 2 * 60_000L
        caza.poner("farmeoEvaluadoEn", hace2min)
        caza.poner("farmeoBuscadas", PiezasBuscadas(listOf(pieza), listOf(integrante(quien, Registro.mochila))))
        val farmear = Caza::class.java.declaredMethods.single { it.name == "farmearEquipo" }.apply { isAccessible = true }
        val yo = integrante(quien, emptyList()).yo

        assertEquals(true, farmear.invoke(caza, s, emptyList<Any>(), yo, 79))
        assertEquals("no cayó nada: espera sus 15 minutos", hace2min, caza.leer("farmeoEvaluadoEn"))
        assertNotNull(FarmeoDeEquipo.salida)

        // Con otro del grupo en la tienda, espera a que vuelva: elegir sin contarlo lo dejaba fuera.
        Registro.mochila = Registro.mochila + lleva(9, 2618)
        caza.poner("farmeoListos", setOf("sandsliner"))
        farmear.invoke(caza, s, emptyList<Any>(), yo, 79)
        assertEquals(hace2min, caza.leer("farmeoEvaluadoEn"))

        caza.poner("farmeoListos", emptySet<String>())
        farmear.invoke(caza, s, emptyList<Any>(), yo, 79)
        assertFalse("se eligió otra vez", caza.leer("farmeoEvaluadoEn") == hace2min)
        assertTrue("Equipo: Correa de Matyr ya le cayó a $quien: elijo qué buscar ahora." in Registro.bitacora(400))
    }
}
