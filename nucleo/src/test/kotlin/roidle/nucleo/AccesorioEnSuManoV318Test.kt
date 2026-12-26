package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.318: con los dos accesorios puestos, la línea del accesorio de la build que no se compra (cae, sale de otra fuente, pide nivel o
 * se queda) dice en qué mano va ([EquipoDeBuild.Linea.ponerEn]: 8 o 128), como ya decían las de comprar y las de la mochila. Sin eso,
 * «Próximas mejoras» la comparaba con los dos accesorios puestos a la vez («Clip en lugar de Anillo de oro y Anillo de plata», y lo que
 * gana, contra los dos) y la pantalla Equipo ponía «cae en…» en la fila del primer accesorio aunque saliera el otro.
 */
class AccesorioEnSuManoV318Test {
    private val d = DatosDelJuego.delRecurso()
    private val crux = d.builds.first { it.id == "templario-crux" }

    /** Aprendiz de nivel 10 con el Anillo de oro en una mano y el de plata en la otra; el accesorio de su build no se vende en la plaza. */
    private val dosAnillos = listOf(EnMochila(1, 2610, 5, 1, 8L, 0), EnMochila(2, 2611, 5, 1, 128L, 0))

    @Test
    fun `el accesorio que no se compra dice en que mano va`() {
        val r = assertNotNull(EquipoDeBuild.revisar(crux, 10, "Novice", dosAnillos, d))
        val l = r.lineas.first { it.ranura == RanuraDeBuild.ACCESORIO }
        assertTrue(l.estado != EquipoDeBuild.Estado.COMPRAR && l.estado != EquipoDeBuild.Estado.EN_MOCHILA, "$l")
        assertTrue(l.ponerEn == 8 || l.ponerEn == 128, "sin la mano: $l")
    }

    @Test
    fun `la mejora se compara solo con el accesorio que sale`() {
        val r = assertNotNull(EquipoDeBuild.revisar(crux, 10, "Novice", dosAnillos, d))
        val l = r.lineas.first { it.ranura == RanuraDeBuild.ACCESORIO }
        val mejoras = EquipoDeBuild.proximasMejoras(r, 10, "Novice", dosAnillos, d, 0L, 0L, emptyList())
        val delAccesorio = mejoras.filter { it.texto.startsWith(EquipoDeBuild.nombreConRanuras(d.objeto(l.objeto), l.objeto)) }
        for (m in delAccesorio) assertFalse(" y " in m.texto.substringAfter(" en lugar de ", ""), m.texto)
        // La que se cambia es la de la mano que dice la línea.
        val sale = dosAnillos.first { it.puesto.toInt() == l.ponerEn }
        for (m in delAccesorio) assertEquals(EquipoDeBuild.nombreConRanuras(d.objeto(sale.itemId), sale.itemId), m.texto.substringAfter(" en lugar de "), m.texto)
    }
}
