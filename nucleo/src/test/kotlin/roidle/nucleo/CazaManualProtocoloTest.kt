package roidle.nucleo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertContentEquals

class CazaManualProtocoloTest {
    @Test fun ataqueContinuo() {
        assertContentEquals(byteArrayOf(0x37,0x04,0x78,0x56,0x34,0x12,7),TiendaPaquetes.atacar(0x12345678L))
    }
    @Test fun habilidadDirigida() {
        assertContentEquals(byteArrayOf(0x38,0x04,2,0,0x3c,1,0x78,0x56,0x34,0x12),TiendaPaquetes.habilidad(0x12345678L,316,2))
    }
}