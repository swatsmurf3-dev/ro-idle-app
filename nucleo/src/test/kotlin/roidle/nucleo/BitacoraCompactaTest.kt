package roidle.nucleo

import org.junit.Test
import org.json.JSONObject
import kotlin.test.*

class BitacoraCompactaTest {
    @Test fun ocultaRuidoPeroConservaErroresYPersonajes() {
        val l = listOf("00:00:00  Del mapa llegaron 20 bytes", "00:00:01  [A] Guardo la config del bot.", "00:00:02  [A] murió en mapa.", "00:00:03  Build: subí DEX a 2.", "00:00:04  Build: subí DEX a 2.", "00:00:05  [B] Build: subí DEX a 2.")
        val r=BitacoraCompacta.seleccionar(l)
        assertEquals(listOf(l[2],l[4],l[5]),r)
        assertEquals(1,BitacoraCompacta.seleccionar(l,1).size)
        assertEquals(l[2],BitacoraCompacta.seleccionar(l,1).single())
    }
    @Test fun configuracionUsaDatosConfirmados() {
        val c=JSONObject("""{"modoDeAtaque":"apenas-basico","skills":{"geral":[],"porMonstro":{"1":{"lista":[{"skillId":515}]}}},"suporte":{"lista":[{"skillId":28,"destino":"grupo","gatilho":"hp","limiar":70}]}}""")
        val t=BitacoraCompacta.configuracion(c,emptyList())
        assertTrue("#515" in t); assertTrue("#28 [grupo HP<70%]" in t)
        assertTrue("no recibida" in BitacoraCompacta.configuracion(null,emptyList()))
    }
}
