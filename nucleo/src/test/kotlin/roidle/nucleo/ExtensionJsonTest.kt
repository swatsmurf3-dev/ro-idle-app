package roidle.nucleo
import org.junit.Test
import kotlin.test.*
class ExtensionJsonTest {
    @Test fun extensionFragmentadaConPaquetePosterior(){
        val t=TablaDeTamanos(mapOf(4101 to -1,4003 to 2))
        val f=Fragmentador(t)
        val texto=("{\"payload\":\""+ "a".repeat(8200)+"\"}").toByteArray()
        val b=Escritor(texto.size+4).u16(4121).u16(texto.size+4).crudo(texto).bytes()
        val previo=Escritor(6).u16(4101).u16(6).crudo("{}".toByteArray()).bytes()
        val siguiente=Escritor(2).u16(4003).bytes()
        val inicial=f.alimentar(previo+b.copyOfRange(0,1368))
        assertEquals(1,inicial.size)
        var pos=1368
        while(pos+1368<b.size){assertTrue(f.alimentar(b.copyOfRange(pos,pos+1368)).isEmpty());pos+=1368}
        val final=f.alimentar(b.copyOfRange(pos,b.size)+siguiente)
        assertEquals(2,final.size)
        assertIs<Fragmento.ExtensionJson>(final[0])
        assertEquals(4003,assertIs<Fragmento.Paquete>(final[1]).id)
    }
    @Test fun extensionSinJsonNiPaqueteDespuesNoInterpretaSiguientesBytes(){
        val f=Fragmentador(TablaDeTamanos(mapOf(4003 to 2)))
        // El largo no cuadra con nada conocido después: el flujo se perdió, se descarta el resto del bloque.
        val b=Escritor(8).u16(4121).u16(6).crudo("xx".toByteArray()).u16(0x7a7a).bytes()
        assertIs<Fragmento.Desconocido>(f.alimentar(b).single())
    }
    @Test fun extensionSinJsonPeroElLargoCuadraConElSiguientePaquete(){
        val f=Fragmentador(TablaDeTamanos(mapOf(4003 to 2)))
        val b=Escritor(8).u16(4121).u16(6).crudo("xx".toByteArray()).u16(4003).bytes()
        val out=f.alimentar(b)
        assertEquals(2,out.size)
        assertIs<Fragmento.ExtensionJson>(out[0])
        assertEquals(4003,assertIs<Fragmento.Paquete>(out[1]).id)
    }
    @Test fun cualquierPaquetePropioNuevoSeSaltaPorSuLargo(){
        // 0x10f0 todavía no existe: el próximo que agregue el juego no debe tumbar la conexión.
        val f=Fragmentador(TablaDeTamanos(mapOf(4003 to 2)))
        val json="""{"nuevo":true}""".toByteArray()
        val b=Escritor(json.size+4).u16(0x10f0).u16(json.size+4).crudo(json).bytes()+Escritor(2).u16(4003).bytes()
        val out=f.alimentar(b)
        assertEquals(0x10f0,assertIs<Fragmento.ExtensionJson>(out[0]).id)
        assertEquals(4003,assertIs<Fragmento.Paquete>(out[1]).id)
        // Fuera del rango propio del juego, un id sin tamaño sigue siendo desconocido.
        assertIs<Fragmento.Desconocido>(Fragmentador(TablaDeTamanos(mapOf(4003 to 2))).alimentar(Escritor(6).u16(0x7a7a).u16(6).u16(1).bytes()).single())
    }
}
