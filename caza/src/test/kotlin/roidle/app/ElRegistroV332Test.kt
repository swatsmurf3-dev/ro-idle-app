package roidle.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import roidle.nucleo.EstadoBot
import roidle.nucleo.EstadoDeGrupo
import roidle.nucleo.Evento
import roidle.nucleo.MemoriaDeMapas
import roidle.nucleo.MiembroDeGrupo
import roidle.nucleo.Paso
import roidle.nucleo.Personaje

/**
 * v1.332, la revisión de errores del área 16 (el registro y la pantalla): lo que el [Registro] guarda de cada personaje, las horas que
 * cuenta cazando en grupo y la venta con la Cocina.
 */
class ElRegistroV332Test {
    @Before fun antes() {
        Registro.nuevaSesion()
        Registro.config = null; Registro.misiones = null; Registro.grupo = null; Autopiloto.build = null
        Registro.reglasDeVenta = Registro.ReglasDeVenta()
        Autopiloto.memoria = MemoriaDeMapas()
    }

    @After fun limpiar() {
        Registro.nuevaSesion()
        Registro.config = null; Registro.nombrePersonaje = ""; Registro.clase = null; Registro.grupo = null; Registro.culinariaActiva = true
        Registro.paso = Paso.DETENIDO
        Autopiloto.memoria = MemoriaDeMapas()
        (Registro::class.java.getDeclaredField("configsOriginales").apply { isAccessible = true }.get(null) as MutableMap<*, *>).clear()
    }

    private fun ficha(nombre: String) = Evento.Ficha(Personaje(1, 0, nombre, 4, 50, 30, 0, "prontera", 1, 1, 1, 1, 1, 1), "prontera")
    private fun bot(json: String) = Evento.Bot(EstadoBot.leer(json)!!)
    private fun empezoAContarHace(ms: Long) =
        Registro::class.java.getDeclaredField("horasGrupoDesde").apply { isAccessible = true }.setLong(null, System.currentTimeMillis() - ms)

    @Test fun `la config de antes es la del personaje que juega ahora`() {
        Registro.aplicar(ficha("Ana"))
        Registro.aplicar(bot("""{"tipo":"config","revisao":1,"config":{"modoAtaque":"skills-e-basico","dona":"Ana"}}"""))
        assertEquals("Ana", Registro.configOriginal?.optString("dona"))
        // Otra principal sin cerrar la app (otro perfil, tus grupos): hasta que llega la suya, no hay una «de antes». Antes era la de Ana:
        // «Volver a la config de la primera conexión» se la mandaba a Beto.
        Registro.nuevaSesion()
        Registro.aplicar(ficha("Beto"))
        assertNull(Registro.configOriginal)
        Registro.aplicar(bot("""{"tipo":"config","revisao":7,"config":{"modoAtaque":"apenas-basico","dona":"Beto"}}"""))
        assertEquals("Beto", Registro.configOriginal?.optString("dona"))
        // La que llega después no la cambia (es la primera que vio la app), y con Ana otra vez, la suya.
        Registro.aplicar(bot("""{"tipo":"config","revisao":8,"config":{"dona":"Beto, más tarde"}}"""))
        assertEquals("Beto", Registro.configOriginal?.optString("dona"))
        Registro.nuevaSesion()
        Registro.aplicar(ficha("Ana"))
        assertEquals("Ana", Registro.configOriginal?.optString("dona"))
    }

    @Test fun `las horas cazando en grupo no cuentan el rato sin conexión`() {
        val m = { n: String, yo: Boolean -> MiembroDeGrupo(n, "pay_dun00", true, true, yo, yo) }
        Registro.grupo = EstadoDeGrupo(true, true, listOf(m("Ana", true), m("Beto", false)), null, null)
        Registro.aplicar(Evento.MapaActual("pay_dun00"))
        Registro.aplicar(Evento.CambioDePaso(Paso.CAZANDO))
        val encendido = """{"tipo":"status","ligado":true}"""
        Registro.aplicar(bot(encendido))
        // Empezó a contar hace 3 h y en ese rato se cortó la conexión: al volver a entrar (sin una sesión nueva) se contaban las 3 h como
        // cazando en la Cueva de Payon, y las muertes de todos los mapas se olvidaban como tras 3 h de caza.
        empezoAContarHace(3 * 3_600_000L)
        Registro.aplicar(Evento.CambioDePaso(Paso.ESPERANDO))
        Registro.aplicar(Evento.CambioDePaso(Paso.CAZANDO))
        Registro.aplicar(bot(encendido))
        assertEquals(0.0, Autopiloto.memoria.de("pay_dun00")?.horas ?: 0.0, 1e-6)
        // Cazando sin cortes, sí: 10 min.
        empezoAContarHace(10 * 60_000L)
        Registro.aplicar(bot(encendido))
        assertEquals(10 / 60.0, Autopiloto.memoria.de("pay_dun00")?.horas ?: 0.0, 0.001)
        // Lo mismo al cambiar de mapa o con una sesión nueva: vuelve a empezar.
        empezoAContarHace(2 * 3_600_000L)
        Registro.aplicar(Evento.MapaActual("prontera"))
        Registro.aplicar(Evento.MapaActual("pay_dun00"))
        Registro.aplicar(bot(encendido))
        assertEquals(10 / 60.0, Autopiloto.memoria.de("pay_dun00")?.horas ?: 0.0, 0.001)
    }

    @Test fun `la venta sigue a la Cocina al encenderla o apagarla`() {
        // Sin config, misiones ni build: el Kit de cocina profesional lo guarda la Cocina y, sin ella, se vende (1.000 z al NPC). Antes la
        // respuesta guardada seguía la de antes de tocar el interruptor.
        Registro.culinariaActiva = true
        assertFalse(Registro.seVendeId(12127))
        Registro.culinariaActiva = false
        assertTrue(Registro.seVendeId(12127))
        Registro.culinariaActiva = true
        assertFalse(Registro.seVendeId(12127))
    }
}
