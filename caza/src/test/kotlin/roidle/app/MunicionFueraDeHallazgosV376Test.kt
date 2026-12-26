package roidle.app

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import roidle.nucleo.EnMochila
import roidle.nucleo.Evento
import roidle.nucleo.Hallazgos

/**
 * v1.376 (Angel, 26-dic: «muchas flechas se recogieron y me hace demasiado spam»): lo que recogen de munición no llega a Actividad › Hallazgos, ni al
 * registro ni al teléfono, y lo que había quedado anotado se saca al arrancar.
 */
class MunicionFueraDeHallazgosV376Test {
    private val cristal = Registro.datos.objetos.first { it.nombre == "Flecha de cristal" }.id
    private val broquel = 2103

    @Before @After fun deCero() {
        Registro.hallazgos.vaciar(); Registro.alHallazgo = null; Registro.mochila = emptyList(); Registro.nombrePersonaje = ""; Registro.objetoBuscado = null
        Acompanantes.lista.clear()
    }

    @Test fun `las flechas de su build ya no salen en hallazgos, en el registro ni en el telefono`() {
        val a = Acompanante(1).apply { nombre = "SandSliner"; claseId = 19; mapa = "alde_dun02"; build = Registro.datos.builds.first { it.id == "bardo-aspd" } }
        assertEquals("es de su build: por eso salían como «le sirve»", "es de su build", a.motivoParaGuardar(EnMochila(5, cristal, 10, 40, 0L, 0), conPrecio = false))
        val avisados = ArrayList<Hallazgos.Hallazgo>()
        Registro.alHallazgo = { avisados += it }
        val lineas = Registro.bitacora(400)
        repeat(3) { a.aplicar(Evento.Recogido(cristal, 40, emptyList())) }
        assertEquals(0, Registro.hallazgos.cuantos)
        assertTrue(avisados.isEmpty())
        assertEquals("nada en el registro", lineas, Registro.bitacora(400))
        // Tampoco si es lo que buscas en Mapas.
        Registro.objetoBuscado = cristal
        a.aplicar(Evento.Recogido(cristal, 40, emptyList()))
        assertEquals(0, Registro.hallazgos.cuantos)
        // Una pieza de equipo, como siempre.
        a.aplicar(Evento.Recogido(broquel, 1, emptyList()))
        assertEquals(listOf(broquel), Registro.hallazgos.recientes().map { it.itemId })
        assertEquals(1, avisados.size)
    }

    @Test fun `lo que quedo anotado de antes se saca al cargarlo`() {
        val viejo = Hallazgos().apply {
            anotar(Hallazgos.Hallazgo(1_800_000_000_000L, "GrinSluner", "alde_dun02", cristal, 120, Hallazgos.Tipo.OBJETO, Hallazgos.Destino.LE_SIRVE, "es de su build"))
            anotar(Hallazgos.Hallazgo(1_800_000_001_000L, "GrinSluner", "alde_dun02", broquel, 1, Hallazgos.Tipo.EQUIPO, Hallazgos.Destino.VENDE))
        }.aTexto()
        assertTrue(JSONObject(viejo).getJSONArray("h").length() == 2)
        Registro.hallazgos.cargar(viejo)
        val guardado = Registro.hallazgos.version
        assertEquals(1, Registro.sinMunicionEnHallazgos())
        assertEquals(listOf(broquel), Registro.hallazgos.recientes().map { it.itemId })
        assertTrue("cambió: la caza lo guarda sin ellas", Registro.hallazgos.version != guardado)
        assertFalse(cristal in Registro.hallazgos.recientes().map { it.itemId })
        // Lo hace la caza al arrancar, justo después de cargarlos.
        val fuente = java.io.File("src/main/kotlin/roidle/app/Caza.kt").takeIf { it.exists() }?.readText() ?: return
        val i = fuente.indexOf("Registro.hallazgos.cargar("); val j = fuente.indexOf("Registro.sinMunicionEnHallazgos()")
        assertTrue(i in 0 until j && j - i < 600)
    }
}
