package roidle.nucleo
import org.junit.Test
import kotlin.test.*
import org.json.JSONObject
class VigilanciaAtaqueTest {
    @Test fun alertaConAtaquesYSpPeroSinSkill(){
        val v=VigilanciaAtaque()
        val c=JSONObject("""{"modoDeAtaque":"skills-e-basico","skills":{"geral":[{"skillId":316}]}}""")
        fun obs(seg:Int,n:Int)=JSONObject("""{"segundos":$seg,"filas":[{"mapa":"m","id":0,"sentido":"ataque básico propio","positivos":$n}]}""")
        assertTrue(v.observar(1000,"a",c,obs(0,0),"m",100,100,100,100).isEmpty())
        assertEquals(setOf(316),v.observar(121000,"a",c,obs(120,15),"m",100,100,100,100))
        assertTrue(v.observar(241000,"a",c,obs(240,30),"m",10,100,100,100).isEmpty())
        assertTrue(v.observar(361000,"b",c,obs(360,45),"m",100,100,100,100).isEmpty())
    }
}
