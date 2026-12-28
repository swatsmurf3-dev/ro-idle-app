package roidle.nucleo

import org.json.JSONObject
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.394 (Angel: «Puedes agregarle un tipo vpn», «Para los dos teléfonos»): los dos teléfonos de un grupo se encuentran también por una red privada como Tailscale,
 * sin estar en el mismo wifi. Aquí la red privada es esta máquina y las direcciones de Tailscale, de mentira.
 */
class RedPrivadaV394Test {
    private fun ip(t: String): InetAddress = InetAddress.getByName(t)

    // ── La dirección ──

    @Test fun `solo vale una direccion de red privada`() {
        for (t in listOf("100.64.0.1", "100.101.102.103", "100.127.255.254", "10.0.0.2", "192.168.191.7", " 172.16.4.4 ")) assertEquals(t.trim(), RedPrivada.direccion(t)?.hostAddress, t)
        // Una de internet no: el aviso con que se buscan saldría a la calle.
        for (t in listOf("", "100.128.0.1", "100.63.255.255", "8.8.8.8", "100.101.102", "100.101.102.300", "mi-celular", "100.101.102.103:80", "127.0.0.1", "0.0.0.0", "255.255.255.255"))
            assertNull(RedPrivada.direccion(t), t)
    }

    @Test fun `la direccion va con el codigo copiado, y una app de antes lee igual el codigo`() {
        val copiado = CodigoDelGrupo.paraCopiar("Los Pibes#482913", "100.101.102.103")
        assertEquals("100.101.102.103", RedPrivada.enTexto(copiado)); assertEquals("100.101.102.103", RedPrivada.enTexto("Pon esto:\n$copiado\ngracias"))
        assertEquals(CodigoDelGrupo.Leido("Los Pibes", "482913"), CodigoDelGrupo.leer(copiado))
        // Sin red privada, el código de siempre.
        assertEquals("Los Pibes#482913", CodigoDelGrupo.paraCopiar("Los Pibes#482913", null))
        assertNull(RedPrivada.enTexto("Los Pibes#482913"))
        // Lo del renglón del código es del código, y una de internet no se toma.
        assertNull(RedPrivada.enTexto("100.101.102.103#482913\nmi servidor: 8.8.8.8 y 1100.101.102.103"))
    }

    /** Un teléfono en la VPN con las direcciones [vpn], que sabe la [guardada] del otro. */
    private class Red(vararg vpn: String, @Volatile var guardada: String = "") {
        @Volatile var vpn = vpn.toList()
        val red = RedPrivada({ this.vpn.map { InetAddress.getByName(it) } }, { guardada }, { guardada = it })
    }

    @Test fun `una vpn de las que cambian de pais no es la red de los dos`() {
        // NordVPN y las demás dan 10.x: a nadie le sirve, así que ni se dice ni se busca por ahí.
        Red("10.5.0.2").run { assertNull(red.mia); assertFalse(red.hay) }
        Red("10.5.0.2", guardada = "10.5.0.9").run { assertNull(red.mia); assertTrue(red.hay, "una red propia (WireGuard), con la dirección escrita") }
        Red("100.101.102.103").run { assertEquals("100.101.102.103", red.mia); assertTrue(red.hay); assertTrue(red.difusion().isEmpty()) }
        Red(guardada = "100.101.102.104").run { assertNull(red.mia); assertFalse(red.hay, "la VPN está apagada") }
    }

    @Test fun `aprende la direccion del otro solo si es de esas`() {
        val r = Red("100.101.102.103")
        assertFalse(r.red.aprender("10.5.0.2")); assertFalse(r.red.aprender("8.8.8.8")); assertFalse(r.red.aprender("")); assertEquals("", r.guardada)
        assertTrue(r.red.aprender("100.101.102.104")); assertFalse(r.red.aprender("100.101.102.104")); assertEquals("100.101.102.104", r.guardada)
        assertEquals(listOf(ip("100.101.102.104")), r.red.difusion())
        assertTrue(r.red.esSuya(ip("100.101.102.104"))); assertTrue(r.red.esSuya(ip("100.70.1.1"))); assertFalse(r.red.esSuya(ip("192.168.1.7")))
    }

    // ── Dos teléfonos ──

    /** El wifi de cada uno: en estas pruebas, cada quien en otra casa (o sin wifi), así que por ahí no se ven. */
    private class Wifi(@Volatile var hay_: Boolean = false, @Volatile var es: InetAddress = InetAddress.getByName("2001:db8::1")) : RedLocal {
        override fun difusion() = if (hay_) listOf(es) else emptyList()
        override fun vecinas() = emptyList<InetAddress>()
    }
    private val abiertos = CopyOnWriteArrayList<EnlaceDeTelefonos>()
    @AfterTest fun cerrar() = abiertos.forEach { it.close() }
    private fun puertos(): List<Int> = List(2) { DatagramSocket(0) }.let { l -> l.map { it.localPort }.also { l.forEach { s -> s.close() } } }

    /** La red privada de esta máquina: Tailscale puesto y, si [sabe], la dirección del otro (que es esta). */
    private class Privada(val sabe: Boolean, @Volatile var puesta: Boolean = true) {
        val red = RedPrivada({ if (puesta) listOf(InetAddress.getByName("100.101.102.103")) else emptyList() }, { if (sabe) "127.0.0.1" else "" }, {}, { t -> t.ifEmpty { null }?.let { InetAddress.getByName(it) } })
    }

    private fun telefono(lleva: Boolean, puertos: List<Int>, wifi: RedLocal, privada: RedPrivada?, oyo: MutableList<JSONObject> = CopyOnWriteArrayList()) =
        EnlaceDeTelefonos(CodigoDelGrupo.leer("Los Pibes#1")!!, lleva, { JSONObject().put("t", "hola").put("de", if (lleva) "A" else "B") }, wifi, puertos, prisa = 10, privada = privada) { oyo += it }
            .also { abiertos += it }.empezar()
    private fun espera(que: String, ms: Long = 15_000, listo: () -> Boolean) {
        val hasta = System.nanoTime() + ms * 1_000_000
        while (!listo()) { if (System.nanoTime() > hasta) throw AssertionError("no pasó: $que"); Thread.sleep(10) }
    }
    private val EnlaceDeTelefonos.enlazado get() = estado == EnlaceDeTelefonos.Estado.ENLAZADO

    @Test fun `sin el mismo wifi se encuentran por la red privada, sepa la direccion el que se une o el que lo lleva`() {
        for (sabeElQueLleva in listOf(false, true)) {
            val p = puertos(); val oyoA = CopyOnWriteArrayList<JSONObject>()
            val a = telefono(true, p, Wifi(), Privada(sabeElQueLleva).red, oyoA); val b = telefono(false, p, Wifi(hay_ = true), Privada(!sabeElQueLleva).red)
            espera("enlazados, la sabe ${if (sabeElQueLleva) "el que lo lleva" else "el que se une"}") { a.enlazado && b.enlazado }
            espera("se hablan") { oyoA.any { it.optString("de") == "B" } }
            // Lo dice el que sabe que esa dirección es de la red privada (en esta máquina, las dos son la misma).
            assertTrue(if (sabeElQueLleva) a.porPrivada else b.porPrivada)
            a.close(); b.close()
        }
    }

    @Test fun `con la red privada apagada no hay por donde, y al encenderla se encuentran`() {
        val p = puertos(); val suya = Privada(true, puesta = false)
        val a = telefono(true, p, Wifi(), Privada(false).red); val b = telefono(false, p, Wifi(), suya.red)
        espera("sin red") { b.estado == EnlaceDeTelefonos.Estado.SIN_RED }
        assertFalse(a.enlazado); assertEquals(EnlaceDeTelefonos.Estado.BUSCA, a.estado, "sin wifi, pero en la red privada")
        suya.puesta = true
        espera("enlazados") { a.enlazado && b.enlazado }
    }

    @Test fun `en el mismo wifi sigue yendo por el wifi`() {
        val p = puertos(); val casa = InetAddress.getByName("127.0.0.1")
        val a = telefono(true, p, Wifi(true, casa), Red("100.101.102.103").red); val b = telefono(false, p, Wifi(true, casa), Red("100.101.102.104").red)
        espera("enlazados") { a.enlazado && b.enlazado }
        assertFalse(a.porPrivada || b.porPrivada)
    }

    @Test fun `al salir de casa no se queda esperando la direccion de antes`() {
        // Estaban enlazados y el que lo lleva se va: insistir con su dirección de antes taparía a la nueva.
        val p = puertos(); val casa = Wifi(true, InetAddress.getByName("127.0.0.1"))
        val a = telefono(true, p, casa, null); val b = telefono(false, p, casa, null)
        espera("enlazados") { a.enlazado && b.enlazado }
        a.close(); espera("se nota") { !b.enlazado }
        val puerto = b.javaClass.getDeclaredField("ultimoPuerto").apply { isAccessible = true }
        espera("deja la de antes") { puerto.getInt(b) == 0 }
    }

    @Test fun `quien no tiene el codigo tampoco entra por la red privada`() {
        val p = puertos()
        val a = telefono(true, p, Wifi(), Privada(false).red)
        espera("escucha") { a.puertoDeEspera > 0 }
        val ajeno = EnlaceDeTelefonos(CodigoDelGrupo.leer("Los Pibes#2")!!, false, { JSONObject() }, Wifi(), p, prisa = 10, privada = Privada(true).red) {}.also { abiertos += it }.empezar()
        Socket("127.0.0.1", a.puertoDeEspera).use { it.getOutputStream().write(ByteArray(64)) }
        Thread.sleep(1_200)
        assertFalse(a.enlazado || ajeno.enlazado)
    }
}
