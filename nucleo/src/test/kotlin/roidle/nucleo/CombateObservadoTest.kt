package roidle.nucleo

import org.junit.Test
import kotlin.test.*

class CombateObservadoTest {
    private fun dano(src: Long, dst: Long, valor: Int): Fragmento.Paquete {
        val b = Escritor(33).u16(0x01de).u16(515).u32(src).u32(dst).u32(100).u32(0).u32(0).u32(valor.toLong()).u16(5).u16(3).u8(6).bytes()
        return Fragmento.Paquete(0x01de,b)
    }
    @Test fun soloAtribuyePropioORecibido() {
        val c = CombateObservado()
        c.observar(dano(1,2,1200),1,"mapa",1000)
        c.observar(dano(1,3,0),1,"mapa",2000)
        c.observar(dano(9,8,999),1,"mapa",3000)
        c.observar(dano(2,1,70),1,"mapa",4000)
        val t = c.publicar(16000,true)!!.getString("diagnostico")
        assertTrue("Skill #515 Nv 5 propio" in t)
        assertTrue("impactos 2 · positivos 1 · daño mostrado 1200" in t)
        assertTrue("Skill #515 Nv 5 recibido" in t)
        assertTrue("1 avisos sin atribución propia" in t)
        assertFalse("daño mostrado 999" in t)
        assertNull(c.publicar(17000,true))
    }
    @Test fun registraCuracionYEstadoSinInventarAtribucion() {
        val c=CombateObservado()
        val b=Escritor(15).u16(0x011a).u16(28).u16(400).u32(2).u32(1).u8(1).bytes()
        c.observar(Fragmento.Paquete(0x011a,b),1,"mapa",1000)
        c.estado(9,true,0,1000); c.estado(9,true,0,2000); c.cortarEstados(4000)
        val t=c.publicar(16000,true)!!.getString("diagnostico")
        assertTrue("curación mostrada 400" in t)
        assertTrue("#9: +1/ref 1/-0/corte 1, 3s vistos" in t)
        assertTrue("SP por skill no observado" in t)
    }
    @Test fun noInventaFormato() {
        val c=CombateObservado()
        c.observar(Fragmento.Paquete(0x01de,ByteArray(3)),1,"mapa",1000)
        val t=c.publicar(16000,true)!!.getString("resumen")
        assertTrue("pendientes: 01de=1" in t)
        assertTrue("Sin eventos de habilidad atribuibles" in t)
    }
}
