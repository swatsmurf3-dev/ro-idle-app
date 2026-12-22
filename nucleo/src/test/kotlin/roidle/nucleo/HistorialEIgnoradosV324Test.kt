package roidle.nucleo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** v1.324: el grupo no olvida los mapas que midió por lo que cazan los personajes, y lo que ignoras se guarda hasta que el servidor lo tenga. */
class HistorialEIgnoradosV324Test {
    private val historial = HistorialRendimiento()
    private val abates = HashMap<String, Long>()
    private var reloj = 0L

    /** [minutos] de caza del grupo y sus [personajes] en [mapa]: cada minuto, una muestra de cada uno y una del grupo. */
    private fun cazar(mapa: String, minutos: Int, personajes: Int) {
        reloj += 200_000
        val quienes = (1..personajes).map { "P$it" } + HistorialRendimiento.GRUPO
        fun foto(q: String) = historial.capturar(q, "perfil-$q", q, mapa, reloj, HistorialRendimiento.Captura(0, 0, 0, 0, abates[q] ?: 0L, 0, 0, 0))
        quienes.forEach { foto(it) }
        repeat(minutos) {
            reloj += 60_000
            quienes.forEach { q -> abates[q] = (abates[q] ?: 0L) + 20; assertTrue(foto(q)) }
        }
    }

    private fun ventanas(h: HistorialRendimiento, mapa: String) =
        h.creencia("perfil-Grupo", mapa, 1200.0, corriente = HistorialRendimiento.GRUPO).muestras

    @Test
    fun `con 4 cuentas el grupo recuerda un día de mapas - antes, 5 horas`() {
        cazar("a", 60, 4)
        assertEquals(12, ventanas(historial, "a"))
        cazar("b", 20 * 60, 4)
        assertEquals(12, ventanas(historial, "a"))
        assertEquals(240, ventanas(historial, "b"))
        // Los personajes conservan lo de siempre: 1500 muestras entre todos.
        assertEquals(60 + 20 * 60 + HistorialRendimiento.MAXIMO, historial.cantidad())
        // Y así vuelve al abrir la app.
        val otra = HistorialRendimiento().apply { cargar(historial.aTexto()) }
        assertEquals(historial.cantidad(), otra.cantidad())
        assertEquals(12, ventanas(otra, "a"))
    }

    @Test
    fun `cada tope suelta lo más viejo de los suyos`() {
        cazar("a", 60, 1)
        cazar("b", HistorialRendimiento.MAXIMO, 1)
        assertEquals(2 * HistorialRendimiento.MAXIMO, historial.cantidad())
        assertEquals(0, ventanas(historial, "a"))
        assertEquals(HistorialRendimiento.MAXIMO / 5, ventanas(historial, "b"))
        assertEquals(1, historial.resumen("P1").size)
    }

    @Test
    fun `lo que ignoras se pide, se espera y se olvida cuando el servidor lo tiene`() {
        val d = DevolverIgnorados()
        val tuya = listOf(1002); val filtro = listOf(1007, 1008)
        assertEquals(DevolverIgnorados.Que.PEDIR, d.decidir(tuya, filtro, 0))
        assertTrue(d.esperando)
        assertEquals(DevolverIgnorados.Que.ESPERAR, d.decidir(tuya, filtro, 1_000))
        assertEquals(DevolverIgnorados.Que.LISTO, d.decidir(tuya, tuya, 2_000))
        assertFalse(d.esperando)
        // Si ya estaba puesta, no se pide.
        assertEquals(DevolverIgnorados.Que.LISTO, d.decidir(tuya, tuya, 3_000))
    }

    @Test
    fun `si el servidor no contesta se pide otra vez, hasta 3 - y si quedó otra lista vale esa`() {
        val d = DevolverIgnorados()
        val tuya = listOf(1002); val filtro = listOf(1007, 1008)
        assertEquals(DevolverIgnorados.Que.PEDIR, d.decidir(tuya, filtro, 0))
        assertEquals(DevolverIgnorados.Que.PEDIR, d.decidir(tuya, filtro, 15_000))
        assertEquals(DevolverIgnorados.Que.ESPERAR, d.decidir(tuya, filtro, 20_000))
        assertEquals(DevolverIgnorados.Que.PEDIR, d.decidir(tuya, filtro, 30_000))
        assertEquals(DevolverIgnorados.Que.NO_QUEDO, d.decidir(tuya, filtro, 45_000))
        assertFalse(d.esperando)
        assertEquals(DevolverIgnorados.Que.PEDIR, d.decidir(tuya, filtro, 50_000))
        // En la espera, la respuesta de lo que se pidió antes no la olvida; si al final quedó otra, es la que elegiste.
        assertEquals(DevolverIgnorados.Que.ESPERAR, d.decidir(tuya, listOf(1113), 51_000))
        assertEquals(DevolverIgnorados.Que.CAMBIARON, d.decidir(tuya, listOf(1113), 65_000))
        assertFalse(d.esperando)
    }
}
