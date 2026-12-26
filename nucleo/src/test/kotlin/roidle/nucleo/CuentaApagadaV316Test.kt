package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.316: la cuenta guardada que pusiste en «No se conecta» (Ajustes › Cuentas y grupos) no se conecta, pero el líder del grupo la seguía
 * invitando cada 45 s (cada 10 min tras «no está en línea»), a los 20 s le ponía contraseña al grupo para que entrara directo y la tarjeta del
 * grupo decía «Falta Zaida: …». Iba entre tus personajes (sus datos están guardados) y en ninguna de las listas que la dejan fuera (las que
 * cazan aparte, las de otro de tus grupos): esas solo tienen las cuentas que la app lleva, y la apagada no la lleva.
 */
class CuentaApagadaV316Test {
    private fun m(n: String, lider: Boolean = false, yo: Boolean = false, cuenta: Long) = MiembroDeGrupo(n, "pay_fild04", true, true, lider, yo, cuenta, 30)
    private val nidia = m("Nidia", lider = true, yo = true, cuenta = 1)
    private val olmo = m("Olmo", cuenta = 2)
    private val conOlmo = EstadoDeGrupo(true, true, listOf(nidia, olmo), 1, 1, nombre = "Nidia")
    private fun config(apagadas: Set<String>) = ConfigDeGrupo(true, "Nidia", setOf("Nidia", "Olmo", "Zaida"), true, true, apagadas = apagadas)

    /** Lo que pide la líder en 10 minutos con el grupo armado: un tic cada 5 s. */
    private fun diezMinutos(c: CoordinadorDeGrupo, estado: EstadoDeGrupo): List<CoordinadorDeGrupo.Accion> =
        (0 until 120).flatMap { i -> c.tic(1_000_000L + i * 5_000L, "Nidia", "pay_fild04", estado, false) }

    private fun entradaDirecta(a: CoordinadorDeGrupo.Accion) = a is CoordinadorDeGrupo.Accion.PonerContrasena || a == CoordinadorDeGrupo.Accion.PedirListaDeGrupos

    @Test
    fun `la líder no invita a la cuenta que no se conecta ni dice que falta`() {
        val c = CoordinadorDeGrupo(config(apagadas = setOf("zaida")))
        val pedido = diezMinutos(c, conOlmo)
        assertTrue(pedido.none { it is CoordinadorDeGrupo.Accion.Invitar }, "invitó: $pedido")
        assertTrue(pedido.none(::entradaDirecta), "le abrió la entrada directa: $pedido")
        assertEquals(emptyList(), c.quienFalta(1_600_000L, "Nidia", conOlmo))
    }

    @Test
    fun `la que sí se conecta y falta se sigue invitando y se dice que falta`() {
        val c = CoordinadorDeGrupo(config(apagadas = emptySet()))
        val pedido = diezMinutos(c, conOlmo)
        assertTrue(CoordinadorDeGrupo.Accion.Invitar("Zaida") in pedido)
        assertTrue(pedido.any(::entradaDirecta))
        assertTrue(c.quienFalta(1_600_000L, "Nidia", conOlmo).single().startsWith("Zaida: "))
    }

    @Test
    fun `si la juegas en el navegador y entra al grupo, sigue siendo tuya`() {
        val zaida = m("Zaida", cuenta = 3)
        val c = CoordinadorDeGrupo(config(apagadas = setOf("Zaida")))
        val pedido = diezMinutos(c, conOlmo.copy(miembros = listOf(nidia, olmo, zaida)))
        assertTrue(pedido.none { it is CoordinadorDeGrupo.Accion.Expulsar }, "la sacó del grupo: $pedido")
        assertTrue(pedido.none { it is CoordinadorDeGrupo.Accion.Invitar })
    }

    @Test
    fun `los nombres de las cuentas que no se conectan`() {
        val a = TusGrupos.APAGADA
        val r = TusGrupos.Reparto(listOf(1, 1, a, a, a, TusGrupos.SOLA))
        // Por lugar: 1 Olmo (en el grupo), 2 Zaida, 3 «4» (una ranura, no un nombre), 4 Paz (la juegas a mano), 5 Remo (sola).
        val escritos = mapOf(1 to "Olmo", 2 to " Zaida ", 3 to "4", 4 to "Paz", 5 to "Remo")
        assertEquals(setOf("Zaida", "Paz"), r.apagadas(escritos))
        assertEquals(setOf("Zaida"), r.apagadas(escritos, fuera = listOf(4)))
        // Una apagada que se llama como una que juega: manda la que juega (la app la lleva y se la sigue invitando).
        assertEquals(setOf("Paz"), r.apagadas(escritos, jugando = listOf("zaida")))
    }
}
