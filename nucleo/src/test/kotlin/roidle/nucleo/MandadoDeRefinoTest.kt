package roidle.nucleo

import org.junit.Test
import kotlin.test.*

class MandadoDeRefinoTest {
    private val datos = DatosDelJuego.delRecurso()
    private val armadura = datos.objetos.first { it.equipo?.grupo=="Armor" && it.equipo.refinable && it.equipo.donde==16 }
    private val pieza = EnMochila(7,armadura.id,4,1,16,0)
    private val mineral = EnMochila(8,985,3,2,0,0)
    private class Manos:ManosDelMandado{
        override var ahora=1000L
        override var mapaActual="pay_fild04"
        override val posicion=150 to 150
        override val zeny=10000L
        val bolsa=Mochila()
        val enviados=ArrayList<Int>()
        var regreso:String?=null
        override fun entidades()=listOf(Entidad(123L,6,"Hollgrehenn",151,150))
        override fun mochila()=bolsa
        override fun enviar(b:ByteArray){enviados+=Lector(b).u16()}
        override fun viajar(mapa:String){mapaActual=mapa}
        override fun apagarBot(){}
        override fun volverACazar(mapa:String,config:org.json.JSONObject?){regreso=mapa}
        override fun linea(t:String){}
    }
    private fun listo():Pair<MandadoDeRefino,Manos>{
        val m=Manos();m.bolsa.poner(listOf(pieza,mineral))
        val p=PlanDeRefino.evaluar(m.bolsa.todo(),datos,10000,5000,false).single()
        val r=MandadoDeRefino(p,pieza,5000,"pay_fild04")
        r.tic(m,true);r.tic(m,false);r.tic(m,false);r.tic(m,false)
        r.abierta(m);r.tic(m,false)
        assertEquals(1,m.enviados.count{it==171})
        m.bolsa.puesto(7,0);r.tic(m,false)
        assertEquals(MandadoDeRefino.Fase.FICHA,r.fase)
        return r to m
    }
    private fun ficha()=RefinoServidor.Ficha(7,armadura.id,0,"pode",985,2,2,2000,10000,0,0,10000,false)
    @Test fun unSoloGastoYRegresoSoloTrasConfirmarEquipo(){
        val (r,m)=listo()
        r.ficha(m,ficha());r.ficha(m,ficha())
        assertEquals(1,m.enviados.count{it==2723})
        m.bolsa.refinado(7,1);r.resultado(m,7,0,1);r.tic(m,false)
        assertNull(m.regreso)
        m.bolsa.puesto(7,16);r.tic(m,false)
        assertTrue(r.terminado);assertEquals("pay_fild04",m.regreso)
    }
    @Test fun laPiezaRecibidaSeReconoceCuandoLlegaLaListaDeLaMochila(){
        // Recibida de a uno: sin lista de cartas ([]). Al entrar a Prontera llega la lista con [0, 0, 0, 0]: es la misma pieza.
        // Antes la forja no la reconocía («la pieza cambió antes de refinar») y el viaje se perdía.
        val m=Manos();m.bolsa.poner(listOf(pieza,mineral))
        val p=PlanDeRefino.evaluar(m.bolsa.todo(),datos,10000,5000,false).single()
        val r=MandadoDeRefino(p,pieza,5000,"pay_fild04")
        r.tic(m,true);r.tic(m,false);r.tic(m,false);r.tic(m,false)
        m.bolsa.poner(listOf(pieza.copy(cartas=listOf(0,0,0,0))))
        r.abierta(m);r.tic(m,false)
        assertEquals(1,m.enviados.count{it==171}, "pidió quitarse la pieza")
        m.bolsa.puesto(7,0);r.tic(m,false)
        assertEquals(MandadoDeRefino.Fase.FICHA,r.fase)
    }
    @Test fun conOtraCopiaDeOtrasRunasSigueConLaSuya(){
        // v1.189: la puesta (DEF +6) y otra igual en la mochila (HP +20). Al llegar la lista con otros índices, la forja sigue con la suya
        // (por sus runas; antes, con dos iguales, no sabía cuál era y el viaje se perdía).
        val suya=pieza.copy(runas=listOf(Runa(20,6,2)))
        val otra=EnMochila(9,armadura.id,4,1,0,0,emptyList(),listOf(Runa(1,20,0)))
        val m=Manos();m.bolsa.poner(listOf(suya,otra,mineral))
        val p=assertNotNull(PlanDeRefino.evaluar(m.bolsa.todo(),datos,10000,5000,false).firstOrNull{it.indice==7})
        val r=MandadoDeRefino(p,suya,5000,"pay_fild04")
        r.tic(m,true);r.tic(m,false);r.tic(m,false);r.tic(m,false)
        // Reconexión: llega la lista entera de nuevo, con otros índices.
        m.bolsa.vaciar();m.bolsa.poner(listOf(otra.copy(indice=3),suya.copy(indice=4),mineral))
        r.abierta(m);r.tic(m,false)
        assertEquals(1,m.enviados.count{it==171}, "pidió quitarse la suya")
        m.bolsa.puesto(4,0);r.tic(m,false)
        assertEquals(MandadoDeRefino.Fase.FICHA,r.fase)
    }
    @Test fun siLaForjaDiceOtroRefinoSeCorrigeYNoSeGasta(){
        // La app creía +0 y la forja manda la ficha de +5: se corrige la mochila y se vuelve sin pedir el refino.
        val (r,m)=listo()
        r.ficha(m,ficha().copy(refino=5))
        assertEquals(0,m.enviados.count{it==2723})
        assertEquals(5,m.bolsa.objeto(7)?.refino)
        assertEquals(MandadoDeRefino.Fase.RESTAURAR,r.fase)
    }
    @Test fun sinPoderPonersePiezaNoSeQuedaParadoParaSiempre(){
        // v1.211: el servidor no deja volver a ponerla. Antes: BLOQUEADO sin fin (bot apagado, sin EXP). Ahora reintenta cada 30 s y a los
        // 10 min vuelve a cazar sin ella.
        val (r,m)=listo()
        r.ficha(m,ficha()); m.bolsa.refinado(7,1); r.resultado(m,7,0,1)
        assertEquals(MandadoDeRefino.Fase.RESTAURAR,r.fase)
        repeat(30){ m.ahora+=1000; r.tic(m,false) }
        assertEquals(MandadoDeRefino.Fase.BLOQUEADO,r.fase)
        m.ahora+=5*60_000; r.tic(m,false)
        assertFalse(r.terminado); assertNull(m.regreso)
        m.ahora+=5*60_000; r.tic(m,false)
        assertTrue(r.terminado); assertEquals("pay_fild04",m.regreso)
    }
    @Test fun sinEncontrarLaPiezaVuelveACazarALos2Min(){
        val (r,m)=listo()
        r.ficha(m,ficha()); m.bolsa.refinado(7,1); r.resultado(m,7,0,1)
        m.bolsa.vaciar(); m.bolsa.poner(listOf(mineral))
        repeat(30){ m.ahora+=1000; r.tic(m,false) }
        assertEquals(MandadoDeRefino.Fase.BLOQUEADO,r.fase)
        m.ahora+=2*60_000; r.tic(m,false)
        assertTrue(r.terminado); assertEquals("pay_fild04",m.regreso)
    }
    @Test fun puestaEnOtroLugarCuentaComoPuesta(){
        // Un accesorio que el juego pone del otro lado (o un arma en la otra mano): antes no contaba y la visita no terminaba.
        val (r,m)=listo()
        r.ficha(m,ficha()); m.bolsa.refinado(7,1); r.resultado(m,7,0,1)
        m.bolsa.puesto(7,32); r.tic(m,false)
        assertTrue(r.terminado); assertEquals("pay_fild04",m.regreso)
    }
    @Test fun sinLaPiezaYSinHaberPedidoQuitarlaVuelveSinTocarNada(){
        val m=Manos();m.bolsa.poner(listOf(pieza,mineral))
        val p=PlanDeRefino.evaluar(m.bolsa.todo(),datos,10000,5000,false).single()
        val r=MandadoDeRefino(p,pieza,5000,"pay_fild04")
        r.tic(m,true);r.tic(m,false);r.tic(m,false);r.tic(m,false)
        m.bolsa.vaciar(); m.bolsa.poner(listOf(mineral))
        r.abierta(m);r.tic(m,false)
        assertEquals(0,m.enviados.count{it==171})
        assertTrue(r.terminado); assertEquals("pay_fild04",m.regreso)
    }
    @Test fun respuestaPerdidaNoRepiteYRecuperaInstanciaUnica(){
        val (r,m)=listo()
        r.ficha(m,ficha());r.interrumpir();r.tic(m,true)
        assertEquals(1,m.enviados.count{it==2723})
        m.bolsa.vaciar();m.bolsa.poner(listOf(pieza.copy(indice=99,puesto=0),mineral))
        r.tic(m,false)
        r.ficha(m,ficha())
        assertEquals(1,m.enviados.count{it==2723})
        m.bolsa.puesto(99,16);r.tic(m,false)
        assertTrue(r.terminado)
    }
}
