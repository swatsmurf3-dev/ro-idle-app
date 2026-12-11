package roidle.nucleo
import org.junit.Test
import kotlin.test.*
class MandadoDePurificacionTest {
    @Test fun menuExactoYConversion(){
        assertEquals(3,MandadoDePurificacion.opcionPurificar("Fazer Oridecon:Fazer Elunium:Purificar tudo:Cancelar"))
        assertNull(MandadoDePurificacion.opcionPurificar("Fazer Oridecon:Cancelar"))
        assertNull(MandadoDePurificacion.opcionPurificar("Purificar tudo:Purificar tudo"))
        assertEquals(listOf(3,4,12,22),MandadoDePurificacion.esperado(listOf(13,14,10,20)))
    }

    private class Manos:ManosDelMandado{
        override var ahora=1000L
        override var mapaActual="pay_fild04"
        override val posicion=163 to 192
        override val zeny=10000L
        val bolsa=Mochila()
        val enviados=ArrayList<ByteArray>()
        var regreso:String?=null
        override fun entidades()=listOf(Entidad(321L,6,"Dietrich",163,193))
        override fun mochila()=bolsa
        override fun enviar(b:ByteArray){enviados+=b}
        override fun viajar(mapa:String){mapaActual=mapa}
        override fun apagarBot(){}
        override fun volverACazar(mapa:String,config:org.json.JSONObject?){regreso=mapa}
        override fun linea(t:String){}
        fun ids()=enviados.map{Lector(it).u16()}
    }
    private fun enElMenu():Pair<MandadoDePurificacion,Manos>{
        val m=Manos();m.bolsa.poner(listOf(EnMochila(5,756,3,10,0,0)))
        val p=MandadoDePurificacion("pay_fild04")
        p.tic(m,true);p.tic(m,false);p.tic(m,false);p.tic(m,false)
        assertEquals(MandadoDePurificacion.Fase.MENU,p.fase)
        return p to m
    }
    @Test fun unMenuSinPurificarTudoSeCancelaYNoSeCierra(){
        // v1.211: antes quedaba sin contestar y a los 15 s se cerraba con CZ_CLOSE_DIALOG (con el menú abierto, el servidor podía tomar
        // su última opción). Ahora se cancela ya, como el cliente (CZ_CHOOSE_MENU 255), y vuelve a cazar.
        val (p,m)=enElMenu()
        p.menu(m,321L,"Fazer Oridecon:Fazer Elunium:Sair")
        assertTrue(p.terminado); assertEquals("pay_fild04",m.regreso)
        assertEquals(TiendaPaquetes.CZ_CHOOSE_MENU,m.ids().last())
        assertEquals(255,m.enviados.last()[6].toInt() and 0xff)
        assertTrue(TiendaPaquetes.CZ_CLOSE_DIALOG !in m.ids())
    }
    @Test fun otroMenuDespuesDeElegirNoSeContestaYSeCancelaAlTerminar(){
        val (p,m)=enElMenu()
        p.menu(m,321L,"Purificar tudo:Cancelar")
        assertEquals(1,m.enviados.count{Lector(it).u16()==TiendaPaquetes.CZ_CHOOSE_MENU})
        // «¿Otra vez?»: nunca se repite la operación; al rendirse (15 s sin confirmar) se cancela ese menú.
        p.menu(m,321L,"Sim:Não")
        m.ahora+=16_000;p.tic(m,false)
        assertTrue(p.terminado)
        val menus=m.enviados.filter{Lector(it).u16()==TiendaPaquetes.CZ_CHOOSE_MENU}
        assertEquals(listOf(1,255),menus.map{it[6].toInt() and 0xff})
        assertTrue(TiendaPaquetes.CZ_CLOSE_DIALOG !in m.ids())
    }
}
