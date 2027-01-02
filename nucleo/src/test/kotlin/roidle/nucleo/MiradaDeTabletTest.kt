package roidle.nucleo

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class MiradaDeTabletTest {
    private val mirada = MiradaDeTablet(TablaDeTamanos.delRecurso())

    private fun evento(metodo: String, datos: ByteArray? = null) {
        val p = JSONObject().put("requestId", "1")
        if (datos != null) p.put("response", JSONObject().put("opcode", 2).put("payloadData", Base64.getEncoder().encodeToString(datos)))
        mirada.evento(JSONObject().put("method", metodo).put("params", p))
    }

    /** ZC_PAR_CHANGE: nivel base (11). */
    private fun nivel(n: Int) = byteArrayOf(0xb0.toByte(), 0, 11, 0, n.toByte(), 0, 0, 0)

    @Test fun `lee a Chrome aunque read() devuelva el byte con signo, como el de ADB`() {
        val json = """{"method":"x"}""".toByteArray()
        val trama = byteArrayOf(0x81.toByte(), json.size.toByte()) + json
        val comoAdb = object : java.io.FilterInputStream(trama.inputStream()) {
            override fun read(): Int = ByteArray(1).let { if (read(it, 0, 1) < 0) -1 else it[0].toInt() }
        }
        val canal = ChromeDeLaTablet.Canal(comoAdb, java.io.ByteArrayOutputStream())
        assertEquals("x", canal.leer()?.optString("method"))
    }

    @Test fun `dice por que se cerro`() {
        val cierre = byteArrayOf(0x88.toByte(), 4, 0x03, 0xE9.toByte(), 'y'.code.toByte(), 'a'.code.toByte())
        val canal = ChromeDeLaTablet.Canal(cierre.inputStream(), java.io.ByteArrayOutputStream())
        assertEquals(null, canal.leer())
        assertEquals("Chrome mandó cierre (código 1001 ya)", canal.motivo)
    }

    @Test fun `un paquete partido en dos mensajes se lee entero`() {
        evento("Network.webSocketCreated")
        val b = nivel(42)
        evento("Network.webSocketFrameReceived", b.copyOfRange(0, 3))
        assertEquals(0, mirada.nivelBase)
        evento("Network.webSocketFrameReceived", b.copyOfRange(3, b.size))
        assertEquals(42, mirada.nivelBase)
    }

    @Test fun `una conexion que ya estaba abierta no se lee y pide recargar`() {
        evento("Network.webSocketFrameReceived", nivel(42))
        assertEquals(0, mirada.nivelBase)
        assertTrue(mirada.hayQueRecargar)
    }

    @Test fun `sin personaje no recomienda`() {
        assertEquals(null, MiradaDeTablet(TablaDeTamanos.delRecurso(), DatosDelJuego.delRecurso()).recomendacion())
    }
}
