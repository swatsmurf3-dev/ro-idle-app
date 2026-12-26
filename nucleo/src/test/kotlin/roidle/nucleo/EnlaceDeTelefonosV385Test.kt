package roidle.nucleo

import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.385 (Angel: «No sé puede agregar algo en la app como poner un código en las dos app para que se sincronicen entre ellas?»): el código del grupo, y el enlace
 * por wifi entre los dos teléfonos (aquí, dos enlaces en la misma máquina): se encuentran solos, prueban que tienen el mismo código, se hablan cifrado y, si se
 * corta, se vuelven a encontrar.
 */
class EnlaceDeTelefonosV385Test {
    // ── El código ────────────────────────────────────────────────────────────�

    @Test fun `el codigo junta el nombre y la contrasena, y se lee igual escrito o pegado de un chat`() {
        assertEquals("Los Pibes#482913", CodigoDelGrupo.de("  Los   Pibes ", "482913"))
        val pibes = CodigoDelGrupo.Leido("Los Pibes", "482913")
        for (t in listOf("Los Pibes#482913", "  Los  Pibes # 482913  ", "Pon esto en el otro:\nLos Pibes#482913\n"))
            assertEquals(pibes, CodigoDelGrupo.leer(t), t)
        // El nombre puede llevar «#»; la contraseña no, así siempre se sabe dónde se parte.
        assertEquals(CodigoDelGrupo.Leido("Team #1", "abc"), CodigoDelGrupo.leer("Team #1#abc"))
        assertEquals("12", ContrasenaDelGrupo.limpia("1#2"))
        assertNull(CodigoDelGrupo.de("", "482913")); assertNull(CodigoDelGrupo.de("Los Pibes", " # "))
        for (t in listOf("", "Los Pibes", "482913", "#482913", "Los Pibes#", "x".repeat(24) + "#1", "Los Pibes#" + "1".repeat(17))) assertNull(CodigoDelGrupo.leer(t), t)
        // La contraseña no sale en lo que se anota.
        assertFalse("482913" in "$pibes")
    }

    @Test fun `con el codigo las cuentas de aqui pasan al grupo del otro telefono`() {
        val A = TusGrupos.APAGADA; val S = TusGrupos.SOLA
        val c = CodigoDelGrupo.leer("Los Pibes#482913")!!
        val cuatro = listOf(0, 1, 2, 3)
        // El teléfono nuevo: dos cuentas en el grupo de siempre. Ese pasa a ser el del código.
        val nuevo = TusGrupos.Reparto(listOf(1, 1, S, S, S, S)).conCodigo(c, listOf(0, 1), listOf(0, 1))!!
        assertEquals("Los Pibes#482913", nuevo.grupo(1).codigo); assertTrue(nuevo.grupo(1).loLlevaElOtro)
        assertEquals(listOf(1, 1), nuevo.lugares.take(2))
        // Con las cuatro guardadas y dos que juegan aquí, las otras dos no se conectan en este (van en el otro).
        val dos = TusGrupos.Reparto(listOf(1, 1, 1, 1, S, S)).conCodigo(c, listOf(2, 3), cuatro)!!
        assertEquals(listOf(A, A, 1, 1), dos.lugares.take(4)); assertEquals(2, TusGrupos.conductora(dos, cuatro))
        // Las que jugaban solas: a un grupo libre, sin tocar el otro grupo de aquí.
        val solas = TusGrupos.Reparto(listOf(1, 1, S, S, S, S)).conCodigo(c, listOf(2, 3), cuatro)!!
        assertEquals(listOf(1, 1, 2, 2), solas.lugares.take(4)); assertEquals("Los Pibes#482913", solas.grupo(2).codigo); assertNull(solas.grupo(1).codigo)
        // Otro código: el mismo grupo de aquí, con lo nuevo.
        val otro = solas.conCodigo(CodigoDelGrupo.leer("Otros#1")!!, listOf(2, 3), cuatro)!!
        assertEquals("Otros#1", otro.grupo(2).codigo); assertEquals(listOf(1, 1, 2, 2), otro.lugares.take(4))
        // Los tres grupos ocupados con otras: no hay dónde.
        assertNull(TusGrupos.Reparto(listOf(1, 1, 2, 2, 3, S)).conCodigo(c, listOf(5), (0..5).toList()))
    }

    @Test fun `las que salen de un grupo en dos telefonos no se conectan aqui, y las de uno de siempre juegan solas`() {
        val cuatro = listOf(0, 1, 2, 3)
        val r = TusGrupos.Reparto(listOf(1, 1, 1, 1, TusGrupos.SOLA, TusGrupos.SOLA))
        val enDos = r.conEdicion(1, "Los Pibes", listOf(0, 1), 0, true, true, cuatro, TusGrupos.OtroTelefono.LLEVA, "482913")
        assertEquals(listOf(1, 1, TusGrupos.APAGADA, TusGrupos.APAGADA), enDos.lugares.take(4))
        assertEquals(listOf(1, 1, TusGrupos.SOLA, TusGrupos.SOLA), r.conEdicion(1, "Los Pibes", listOf(0, 1), 0, true, true, cuatro).lugares.take(4))
    }

    // ── Las claves y lo cifrado ─────────────────────────────────────────────────�

    @Test fun `las claves salen del codigo como dice la norma`() {
        fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
        // PBKDF2-HMAC-SHA256, vectores conocidos («password», «salt»).
        assertEquals("120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b", hex(ClavesDelEnlace.pbkdf2("password".toByteArray(), "salt".toByteArray(), 1)))
        assertEquals("c5e478d59288c841aa530db6845c4c8d962893a001ce4e11a4963873aa98134a", hex(ClavesDelEnlace.pbkdf2("password".toByteArray(), "salt".toByteArray(), 4096)))
        val a = ClavesDelEnlace.de(CodigoDelGrupo.Leido("Los Pibes", "ñandú1"))
        assertContentEquals(a.de("x"), ClavesDelEnlace.de(CodigoDelGrupo.Leido("los  pibes", "ñandú1")).de("x"))
        assertFalse(a.de("x").contentEquals(ClavesDelEnlace.de(CodigoDelGrupo.Leido("Los Pibes", "ñandú2")).de("x")))
    }

    @Test fun `el aviso solo lo entiende quien tiene el mismo codigo`() {
        val k = ClavesDelEnlace.de(CodigoDelGrupo.Leido("Los Pibes", "1")); val otra = ClavesDelEnlace.de(CodigoDelGrupo.Leido("Los Pibes", "2"))
        val b = Aviso(true, 54_321, -7L).aBytes(k)
        assertEquals(Aviso(true, 54_321, -7L), Aviso.leer(b, b.size, k))
        assertNull(Aviso.leer(b, b.size, otra)); assertNull(Aviso.leer(b, b.size - 1, k)); assertNull(Aviso.leer(ByteArray(128), 128, k))
        assertNull(Aviso.leer(b.copyOf().also { it[5] = 9 }, b.size, k))
    }

    @Test fun `lo cifrado no se abre cambiado, repetido ni con otra clave`() {
        val k1 = ByteArray(32) { 1 }; val k2 = ByteArray(32) { 2 }
        val sale = ByteArrayOutputStream()
        val a = CanalCifrado(ByteArrayInputStream(ByteArray(0)), sale, k1, k2)
        val largo = JSONObject().put("t", "x").put("m", "Poción Roja, ".repeat(20_000))
        a.mandar(largo); val uno = sale.toByteArray(); sale.reset()
        a.mandar(JSONObject().put("t", "y")); val dos = sale.toByteArray()
        assertTrue(uno.size < 5_000, "sin comprimir: ${uno.size}")
        assertFalse("Roja" in String(uno, Charsets.ISO_8859_1))
        fun lee(b: ByteArray, k: ByteArray = k1) = CanalCifrado(ByteArrayInputStream(b), ByteArrayOutputStream(), k2, k)
        val bien = lee(uno + dos)
        assertEquals(largo.toString(), bien.recibir().toString()); assertEquals("y", bien.recibir().getString("t"))
        assertFails { lee(uno + uno).run { recibir(); recibir() } }
        assertFails { lee(dos).recibir() }
        assertFails { lee(uno, k2).recibir() }
        assertFails { lee(uno.copyOf().also { it[40] = (it[40] + 1).toByte() }).recibir() }
        assertFails { lee(byteArrayOf(127, 0, 0, 0)).recibir() }
    }

    // ── Dos teléfonos ─────────────────────────────────────────────────────────�

    /** Un wifi de mentira: los dos teléfonos son esta máquina. [pasa]: si deja pasar los avisos. */
    private class Wifi : RedLocal {
        @Volatile var hay = true
        @Volatile var pasa = true
        val aqui: InetAddress = InetAddress.getByName("127.0.0.1")
        /** Sin pasar los avisos a todos (van a una dirección que no es de nadie), solo se llega preguntando a cada una. */
        override fun difusion() = if (!hay) emptyList() else if (pasa) listOf(aqui) else listOf(InetAddress.getByName("2001:db8::1"))
        override fun vecinas() = if (hay) listOf(aqui) else emptyList()
    }

    private val abiertos = CopyOnWriteArrayList<EnlaceDeTelefonos>()
    @AfterTest fun cerrar() = abiertos.forEach { it.close() }

    /** Dos puertos libres para esta prueba (los de siempre los puede estar usando otra a la vez). */
    private fun puertos(): List<Int> = List(2) { java.net.DatagramSocket(0) }.let { l -> l.map { it.localPort }.also { l.forEach { s -> s.close() } } }

    private class Telefono(val enlace: EnlaceDeTelefonos, val oyo: List<JSONObject>)

    private fun telefono(codigo: String, lleva: Boolean, puertos: List<Int>, wifi: Wifi = Wifi(), nombre: String = if (lleva) "A" else "B"): Telefono {
        val oyo = CopyOnWriteArrayList<JSONObject>()
        val e = EnlaceDeTelefonos(CodigoDelGrupo.leer(codigo)!!, lleva, { JSONObject().put("t", "hola").put("de", nombre) }, wifi, puertos, prisa = 10) { oyo += it }
        abiertos += e
        return Telefono(e.empezar(), oyo)
    }

    private fun espera(que: String, ms: Long = 15_000, listo: () -> Boolean) {
        val hasta = System.nanoTime() + ms * 1_000_000
        while (!listo()) { if (System.nanoTime() > hasta) throw AssertionError("no pasó: $que"); Thread.sleep(10) }
    }
    private val Telefono.enlazado get() = enlace.estado == EnlaceDeTelefonos.Estado.ENLAZADO

    @Test fun `con el mismo codigo se encuentran solos y se hablan en los dos sentidos`() {
        val p = puertos()
        val b = telefono("los pibes#482913", lleva = false, p)
        val a = telefono("Los Pibes#482913", lleva = true, p)
        espera("enlazados") { a.enlazado && b.enlazado }
        espera("se saludan") { a.oyo.any { it.optString("de") == "B" } && b.oyo.any { it.optString("de") == "A" } }
        repeat(50) { assertTrue(a.enlace.mandar(JSONObject().put("t", "n").put("n", it))); assertTrue(b.enlace.mandar(JSONObject().put("t", "n").put("n", it))) }
        espera("llega todo") { a.oyo.count { it.optString("t") == "n" } == 50 && b.oyo.count { it.optString("t") == "n" } == 50 }
        assertEquals((0 until 50).toList(), a.oyo.filter { it.optString("t") == "n" }.map { it.getInt("n") })
        // El latido no se ve.
        assertTrue((a.oyo + b.oyo).all { it.getString("t") in setOf("hola", "n") })
    }

    @Test fun `con otro codigo no se enlazan`() {
        val p = puertos()
        val a = telefono("Los Pibes#482913", lleva = true, p); val b = telefono("Los Pibes#111111", lleva = false, p)
        Thread.sleep(1_200)
        assertFalse(a.enlazado || b.enlazado); assertFalse(a.enlace.mismoPapel || b.enlace.mismoPapel)
        assertFalse(a.enlace.mandar(JSONObject().put("t", "n"))); assertTrue(a.oyo.isEmpty() && b.oyo.isEmpty())
    }

    @Test fun `los dos puestos igual no se enlazan y se sabe`() {
        val p = puertos()
        val a = telefono("Los Pibes#1", lleva = false, p, nombre = "A"); val b = telefono("Los Pibes#1", lleva = false, p)
        espera("se ven") { a.enlace.mismoPapel && b.enlace.mismoPapel }
        assertFalse(a.enlazado || b.enlazado)
        val q = puertos()
        val c = telefono("Los Pibes#1", lleva = true, q, nombre = "C"); val d = telefono("Los Pibes#1", lleva = true, q)
        espera("se ven") { c.enlace.mismoPapel && d.enlace.mismoPapel }
    }

    @Test fun `si se cierra uno el otro lo nota, y al volver se enlazan de nuevo`() {
        val p = puertos()
        val a = telefono("Los Pibes#1", lleva = true, p); var b = telefono("Los Pibes#1", lleva = false, p)
        espera("enlazados") { a.enlazado && b.enlazado }
        b.enlace.close()
        espera("se nota") { !a.enlazado }
        b = telefono("Los Pibes#1", lleva = false, p, nombre = "B2")
        espera("de nuevo") { a.enlazado && b.enlazado && a.oyo.any { it.optString("de") == "B2" } }
        // Ahora el que lo lleva: vuelve en otro puerto y lo encuentra igual.
        a.enlace.close()
        espera("se nota") { !b.enlazado }
        val a2 = telefono("Los Pibes#1", lleva = true, p, nombre = "A2")
        espera("de nuevo") { a2.enlazado && b.enlazado && b.oyo.any { it.optString("de") == "A2" } }
    }

    @Test fun `un tercero con el mismo codigo no saca al que ya esta`() {
        val p = puertos()
        val a = telefono("Los Pibes#1", lleva = true, p); val b = telefono("Los Pibes#1", lleva = false, p)
        espera("enlazados") { a.enlazado && b.enlazado }
        val c = telefono("Los Pibes#1", lleva = false, p, nombre = "C")
        Thread.sleep(1_500)
        assertTrue(a.enlazado && b.enlazado); assertFalse(c.enlazado); assertTrue(a.oyo.none { it.optString("de") == "C" })
        b.enlace.close()
        espera("entra el otro") { c.enlazado }
    }

    @Test fun `sin wifi lo dice y al volver el wifi se enlazan`() {
        val p = puertos(); val wifi = Wifi().apply { hay = false }
        val a = telefono("Los Pibes#1", lleva = true, p); val b = telefono("Los Pibes#1", lleva = false, p, wifi)
        espera("sin wifi") { b.enlace.estado == EnlaceDeTelefonos.Estado.SIN_RED }
        assertFalse(a.enlazado)
        wifi.hay = true
        espera("enlazados") { a.enlazado && b.enlazado }
    }

    @Test fun `si el wifi no pasa los avisos a todos, se encuentran preguntando a cada direccion`() {
        val p = puertos()
        val a = telefono("Los Pibes#1", lleva = true, p, Wifi().apply { pasa = false }); val b = telefono("Los Pibes#1", lleva = false, p, Wifi().apply { pasa = false })
        Thread.sleep(300); assertFalse(a.enlazado || b.enlazado)
        espera("enlazados") { a.enlazado && b.enlazado }
    }

    @Test fun `quien no sabe el codigo no pasa del saludo`() {
        val k = ClavesDelEnlace.de(CodigoDelGrupo.Leido("Los Pibes", "1")); val mala = ClavesDelEnlace.de(CodigoDelGrupo.Leido("Los Pibes", "2"))
        fun saludarse(delQueLleva: ClavesDelEnlace, delQueSeUne: ClavesDelEnlace, libre: Boolean = true): Pair<Any?, Any?> = ServerSocket(0).use { ss ->
            var alla: Any? = null
            val h = Thread { ss.accept().use { s -> alla = runCatching { Saludo.delQueLoLleva(s, delQueLleva, 1L) { libre } }.getOrNull() } }.apply { start() }
            val aqui = Socket("127.0.0.1", ss.localPort).use { s -> runCatching { Saludo.delQueSeUne(s, delQueSeUne, 2L) }.getOrNull() }
            h.join(10_000)
            alla to aqui
        }
        saludarse(k, k).let { (a, b) -> assertNotNull(a); assertNotNull(b) }
        saludarse(k, mala).let { (a, b) -> assertNull(a); assertNull(b) }
        saludarse(k, k, libre = false).let { (a, b) -> assertNull(a); assertNull(b) }
        // Uno que se conecta y no dice nada, o dice otra cosa: el que lo lleva sigue atendiendo.
        val p = puertos()
        val a = telefono("Los Pibes#1", lleva = true, p); espera("escucha") { a.enlace.puertoDeEspera > 0 }
        val colgado = Socket("127.0.0.1", a.enlace.puertoDeEspera); Socket("127.0.0.1", a.enlace.puertoDeEspera).use { it.getOutputStream().write("GET / HTTP/1.1\r\n\r\n".toByteArray()) }
        val b = telefono("Los Pibes#1", lleva = false, p)
        espera("enlazados") { a.enlazado && b.enlazado }
        colgado.close()
    }

    @Test fun `las direcciones vecinas son las de su casa`() {
        val v = RedDelEquipo.vecinasDe(InetAddress.getByName("192.168.1.37") as java.net.Inet4Address).map { it.hostAddress }
        assertEquals(253, v.size); assertTrue("192.168.1.1" in v && "192.168.1.254" in v && "192.168.1.37" !in v && "192.168.1.255" !in v)
        // En cualquier equipo contesta sin fallar.
        val listo = AtomicBoolean(); RedDelEquipo.difusion(); RedDelEquipo.vecinas(); listo.set(true); assertTrue(listo.get())
    }
}
