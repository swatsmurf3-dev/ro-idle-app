package roidle.nucleo

import org.junit.Test
import kotlin.test.*
import org.json.JSONObject

class MotorIntegralTest {
    @Test fun confirmacionModernaDeCura(){
        val c=CombateObservado()
        val b=Escritor(17).u16(0x09cb).u16(28).u32(70000).u32(2).u32(1).u8(1).bytes()
        c.observar(Fragmento.Paquete(0x09cb,b),1,"gef_fild02.gat",1000)
        val j=c.publicar(16000,true)!!
        assertEquals(70000L,LecturaCombate.total(j,"gef_fild02")!!.curacion)
        assertEquals(1L,LecturaCombate.habilidad(j,28)!!.efectos)
        assertFalse(j.getString("resumen").contains("pendientes: 09cb"))
    }
    @Test fun historialSinDuplicarYContextoSeparado(){
        val h=HistorialRendimiento()
        fun c(i:Long)=HistorialRendimiento.Captura(i*1000,0,0,0,i*20,100L+i,0,100)
        assertFalse(h.capturar("g","p","Grupo","mapa",0,c(0)))
        assertFalse(h.capturar("g","p","Grupo","mapa",15000,c(0)))
        for(i in 1L..5L)assertTrue(h.capturar("g","p","Grupo","mapa",i*60000,c(i)))
        assertEquals(5,h.cantidad())
        assertTrue(h.factor("p","mapa",600.0)>1)
        assertEquals(1.0,h.factor("otro","mapa",600.0))
        assertFalse(h.capturar("g","nuevo","Grupo","mapa",360000,c(6)))
        val r=HistorialRendimiento();r.cargar(h.aTexto());assertEquals(5,r.cantidad())
        assertEquals(h.factor("p","mapa",600.0),r.factor("p","mapa",600.0))
    }
    @Test fun historialDeGrupoNoUsaOtraConfiguracionYAprendeCeroBajas(){
        val h = HistorialRendimiento()
        val a = org.json.JSONObject("""{"modoDeAtaque":"skills-e-basico","skills":{"geral":[{"skillId":502}]}}""")
        val b = org.json.JSONObject("""{"modoDeAtaque":"skills-e-basico","skills":{"geral":[{"skillId":503}]}}""")
        fun perfil(c:org.json.JSONObject) = HistorialRendimiento.perfil("a",1L,null,null,c,emptyList(),emptyList())
        assertTrue(perfil(a) != perfil(b))
        // Lo que cambia por mapa (monstruos ignorados) o por momentos (la pausa de la reserva de SP) no cambia el perfil.
        assertEquals(perfil(a), perfil(org.json.JSONObject(a.toString()).put("especiesVetadas", org.json.JSONArray().put(1002))))
        assertEquals(perfil(a), perfil(org.json.JSONObject(a.toString()).put("modoDeAtaque", "apenas-basico")))
        val c = HistorialRendimiento.Captura(0,0,0,0,0,100,0,100)
        h.capturar("g",perfil(a),"Grupo","mapa.gat@c2",0,c)
        for(i in 1L..5L) assertTrue(h.capturar("g",perfil(a),"Grupo","mapa.gat@c2",i*60000,c))
        assertTrue(h.factor(perfil(a),"mapa",600.0) < 1.0)
        assertEquals(1.0,h.factor(perfil(b),"mapa",600.0))
        assertEquals(1,h.creencia(perfil(a),"mapa",600.0).muestras)
        assertEquals(0,h.creencia(perfil(b),"mapa",600.0).muestras)
    }
    @Test fun basicoNoSimulaSkillsNoConfiguradas(){
        val c=JSONObject("""{"modoDeAtaque":"apenas-basico","skills":{"geral":[{"skillId":515}]}}""")
        assertTrue(LecturaCombate.ataques(c).isEmpty())
        assertEquals(setOf(515),LecturaCombate.ataques(c.put("modoDeAtaque","habilidades")))
        assertTrue("fuera de rango" in LecturaCombate.recurso(954,901))
    }
}
