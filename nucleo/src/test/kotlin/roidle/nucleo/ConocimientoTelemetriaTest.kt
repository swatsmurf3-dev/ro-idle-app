package roidle.nucleo

import org.junit.Test
import org.json.JSONObject
import kotlin.test.*

class ConocimientoTelemetriaTest {
    @Test fun requisitosYEstadoSinConfundirConEjecucion() {
        val c = ConocimientoHabilidades.leer("""{"fuente":"prueba","skills":{"77":{"codigo":"PR_TURNUNDEAD","nombre":"Esconjurar","max":10,"estado":"combate"}},"clases":{"8":{"77":{"requisitos":[[54,1],[76,3]]}}}}""")
        assertEquals("combate", c.skills[77]?.estado)
        assertEquals(listOf(ConocimientoHabilidades.Requisito(76,3)), c.faltantes(8,77,mapOf(54 to 1)))
        assertTrue(ConocimientoHabilidades.leer("malformado").skills.isEmpty())
    }
    @Test fun separaAbatesCompartidos() {
        val t = TelemetriaCombate()
        t.observar("a",0,100,40,emptySet(),Evento.Parametro("HP",100))
        t.observar("a",10000,100,40,emptySet(),Evento.Abate(1008,1,false))
        t.observar("a",20000,100,40,emptySet(),Evento.Abate(1008,2,true))
        assertEquals(2,t.ultimo()!!.abates)
        assertEquals(1,t.ultimo()!!.compartidos)
    }
    @Test fun conservaVentanaAlConsumirMunicionYCuentaPrimerAbate() {
        val bala = EnMochila(1, 13200, 10, 300, Municion.RANURA.toLong(), 0)
        fun clave(e: EnMochila) = TelemetriaCombate.clave("a","mapa",1L,null,null,emptyList(),listOf(e))
        assertEquals(clave(bala), clave(bala.copy(cantidad = 299, indice = 2)))
        assertNotEquals(clave(bala), clave(bala.copy(itemId = 13201)))
        val t = TelemetriaCombate()
        t.observar(clave(bala),0,100,40,emptySet(),Evento.Abate(1008,1,true))
        t.observar(clave(bala.copy(cantidad=299)),10000,100,40,emptySet(),Evento.Abate(1008,2,false))
        assertEquals(2,t.ultimo()!!.abates)
        assertEquals(1,t.ultimo()!!.compartidos)
    }
    @Test fun ventanasNoMezclanMapasYConfiguraciones() {
        val t=TelemetriaCombate()
        t.observar("a",0,100,40,emptySet(),Evento.Parametro("HP",100))
        t.observar("a",10000,80,40,emptySet(),Evento.Parametro("HP",80))
        t.observar("a",20000,80,30,emptySet(),Evento.Parametro("SP",30))
        t.observar("a",30000,80,30,setOf(10),Evento.Estados(mapOf(10 to 10)))
        t.observar("a",40000,80,30,setOf(10),Evento.Abate(1002L,1))
        val r=assertNotNull(t.ultimo())
        assertEquals(20L,r.hpBaja); assertEquals(10L,r.spBaja); assertEquals(1,r.abates); assertEquals(0.25,r.estados.getValue(10),1e-9)
        t.observar("b",50000,80,30,setOf(10),Evento.MapaActual("otro"))
        assertNull(t.ultimo())
    }
    @Test fun asesorNoReiniciaPuntos() {
        val d=DatosDelJuego.delRecurso()
        val b=BuildsDePrueba.delPistolero("justiceiro-pistola")
        val e=AsesorDeBuild.evaluar(b,42,Atributos(40,31,18,13,43,10),mapOf(1 to 9,999 to 4))
        assertTrue(e.puntosFuera>0); assertEquals(4,e.puntosSkillFuera)
        assertTrue(AsesorDeBuild.ordenar(d.builds,24,42,Atributos(1,31,18,13,43,10),emptyMap()).all { "Gunslinger" in it.build.camino })
    }
}
