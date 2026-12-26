package roidle.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import roidle.app.ui.HallazgoVista
import java.util.Calendar

/**
 * v1.370 (la revisión de errores), dos cosas de la pantalla de la v1.369:
 * - el día de los hallazgos («Hoy», «Ayer», «23 dic») restaba año × 1000 + día del año: el 1 de enero, lo del 31 de diciembre salía «31 dic»;
 * - lo que hace cada personaje («Ahora») y la hoja «Elegir build» leían dos veces un campo que el hilo de la caza puede dejar en null, la segunda
 *   con «!!»: la vista de ese personaje se caía a medias y la hoja, que lo pide sin try, cerraba la app.
 */
class LaPantallaV370Test {
    /** Ese momento, con la hora de este teléfono (la que usa la pantalla). */
    private fun en(anio: Int, mes: Int, dia: Int, hora: Int) = Calendar.getInstance().apply { clear(); set(anio, mes, dia, hora, 0) }.timeInMillis
    private val fecha: (Long) -> String = { "fecha" }
    private fun dia(cuando: Long, ahora: Long) = HallazgoVista.dia(cuando, ahora, fecha)

    @Test fun `el 1 de enero, lo del 31 de diciembre es de ayer`() {
        val ahora = en(2027, Calendar.JANUARY, 1, 10)
        assertEquals("Ayer", dia(en(2026, Calendar.DECEMBER, 31, 22), ahora))
        assertEquals(HallazgoVista.HOY, dia(en(2027, Calendar.JANUARY, 1, 0), ahora))
        assertEquals("fecha", dia(en(2026, Calendar.DECEMBER, 30, 22), ahora))
        // El resto del año, como antes; también tras un 29 de febrero y el 1 de enero que sigue a un año bisiesto.
        assertEquals("Ayer", dia(en(2026, Calendar.DECEMBER, 25, 23), en(2026, Calendar.DECEMBER, 26, 1)))
        assertEquals(HallazgoVista.HOY, dia(en(2026, Calendar.DECEMBER, 26, 0), en(2026, Calendar.DECEMBER, 26, 23)))
        assertEquals("Ayer", dia(en(2028, Calendar.FEBRUARY, 29, 12), en(2028, Calendar.MARCH, 1, 12)))
        assertEquals("Ayer", dia(en(2028, Calendar.DECEMBER, 31, 12), en(2029, Calendar.JANUARY, 1, 12)))
        // Lo del mismo día de hace un año no es de hoy.
        assertEquals("fecha", dia(en(2025, Calendar.DECEMBER, 26, 12), en(2026, Calendar.DECEMBER, 26, 12)))
    }

    @Test fun `la pantalla no lee con !! lo que el hilo de la caza puede dejar en null`() {
        // Los campos de un acompañante que cambia la caza mientras la pantalla arma su vista: @Volatile y que pueden ser null.
        val acompanante = java.io.File("../caza/src/main/kotlin/roidle/app/Acompanante.kt").readText()
        val campos = Regex("""@Volatile\s+(?:internal\s+|private\s+)?var\s+(\w+)\s*:\s*[\w.<>, ]+\?""").findAll(acompanante).map { it.groupValues[1] }.toSet()
        assertTrue(campos.toString(), "mapaDeSuObjetivo" in campos && "build" in campos)
        // Leído con «!!» después de mirar que no es null, el hilo de la caza puede borrarlo en medio: hay que leerlo una vez en una variable.
        val conDosLecturas = java.io.File("src/main/java").walk().filter { it.extension == "kt" }.flatMap { f ->
            f.readLines().mapIndexedNotNull { i, linea -> campos.firstOrNull { ".$it!!" in linea }?.let { "${f.name}:${i + 1} ($it!!)" } }
        }.toList()
        assertEquals(emptyList<String>(), conDosLecturas)
    }
}
