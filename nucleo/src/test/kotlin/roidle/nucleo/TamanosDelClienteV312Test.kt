package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals

/**
 * v1.312: la tabla de tamaños con los paquetes nuevos del cliente (los del Taller de Sombreros, la «Oficina de Chapéus» de su código).
 * La herramienta que la rehace (`herramientas/generar-tamanos.py`) ya no encontraba la función del cliente y la tabla se quedó 9
 * paquetes atrás.
 */
class TamanosDelClienteV312Test {
    private val tabla = TablaDeTamanos.delRecurso()

    @Test fun `la tabla trae los paquetes nuevos del cliente`() {
        assertEquals(7, tabla.de(4136)) // ZC_RAGIDLE_OFICINA_RESULTADO: el código (1 byte) y lo que falta (4)
        assertEquals(-1, tabla.de(4135)) // ZC_RAGIDLE_OFICINA_ABRE
        assertEquals(-1, tabla.de(4139)) // ZC_RAGIDLE_FANTASIAS
        assertEquals(-1, tabla.de(4141)) // ZC_RAGIDLE_GUIA_CHAPEUS
        assertEquals(-1, tabla.de(4154)) // ZC_RAGIDLE_CHAPELEIROS
        assertEquals(12, tabla.de(4134)) // y los que manda el cliente, como en su tabla
        assertEquals(6, tabla.de(4155))
    }

    @Test fun `el resultado del Taller de Sombreros no se traga lo que viene detrás`() {
        val f = Fragmentador(tabla)
        // El resultado (código 2, faltan 300) y, en el mismo bloque, el latido del servidor. Antes la app lo tomaba por un paquete
        // propio de largo variable: leía el largo de sus datos (11.266 bytes) y se quedaba esperando, con el latido adentro.
        val oficina = ServidorFalso.fijo(4136, Escritor(5).u8(2).u32(300).bytes())
        val out = f.alimentar(oficina + ServidorFalso.pingLive())
        assertEquals(listOf(4136, Id.ZC_PING_LIVE), out.filterIsInstance<Fragmento.Paquete>().map { it.id })
        assertEquals(2, out.size)
    }
}
