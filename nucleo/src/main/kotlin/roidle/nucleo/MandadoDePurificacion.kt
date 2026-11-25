package roidle.nucleo

/** Un único pedido de purificación gratis, solo con el menú de Dietrich y el inventario confirmados. */
class MandadoDePurificacion(private val regreso:String){
    enum class Fase { PAUSAR,VIAJAR,NPC,MENU,RESULTADO,RECUPERAR,LISTO }
    var fase=Fase.PAUSAR
        private set
    val terminado get()=fase==Fase.LISTO
    private var desde=-1L
    private var ultimoPaso=-1L
    private var npc=0L
    private var siguiente=0
    private var enviado=false
    private var inicial:List<Int>?=null
    private var zenyInicial=0L
    private var pausaPedida=false
    private fun pasar(m:ManosDelMandado,f:Fase){fase=f;desde=m.ahora}
    private fun cantidades(m:ManosDelMandado)=listOf(756,757,984,985).map{m.mochila().cantidad(it)}
    private fun finalizar(m:ManosDelMandado,motivo:String){
        m.linea("Purificación: $motivo.")
        fase=Fase.LISTO
        m.volverACazar(regreso,null)
    }
    fun interrumpir(){
        if(terminado)return
        fase=Fase.RECUPERAR;desde=-1;pausaPedida=false
    }
    fun tic(m:ManosDelMandado,bot:Boolean?){
        if(terminado)return
        if(desde<0){desde=m.ahora;if(fase==Fase.PAUSAR)m.apagarBot()}
        val edad=m.ahora-desde
        when(fase){
            Fase.PAUSAR -> if(bot==false){
                pasar(m,Fase.VIAJAR)
                if(m.mapaActual!="prontera")m.viajar("prontera")
            } else if(edad>10000){fase=Fase.LISTO;m.linea("Purificación: pausa no confirmada; cancelada.")}
            Fase.VIAJAR -> if(m.mapaActual=="prontera")pasar(m,Fase.NPC)
                else if(edad>60000)finalizar(m,"no llegué a Prontera")
            Fase.NPC -> {
                if(edad>45000){finalizar(m,"Dietrich no visible o sin camino");return}
                val n=m.entidades().singleOrNull{it.nombre.equals("Dietrich",true)}?:return
                val p=m.posicion?:return
                val d=maxOf(kotlin.math.abs(p.first-n.x),kotlin.math.abs(p.second-n.y))
                if(d<=3){npc=n.gid;pasar(m,Fase.MENU);m.enviar(TiendaPaquetes.hablar(npc));return}
                if(m.ahora-ultimoPaso<2500)return
                val cas=m.casillas(m.mapaActual)?:return
                val camino=Camino.buscar(cas,p,n.x to n.y,cerca=3)?:return
                val fin=camino.take(10).lastOrNull()?:return
                ultimoPaso=m.ahora;m.enviar(TiendaPaquetes.mover(fin.first,fin.second))
            }
            Fase.MENU -> if(edad>15000){m.enviar(TiendaPaquetes.cerrarDialogo(npc));finalizar(m,"menú no reconocido")}
            Fase.RESULTADO -> {
                val a=inicial?:return
                val b=cantidades(m)
                if(b==esperado(a) && m.zeny==zenyInicial){
                    m.enviar(TiendaPaquetes.cerrarDialogo(npc));finalizar(m,"minerales confirmados, sin cargo")
                } else if(edad>15000){
                    m.enviar(TiendaPaquetes.cerrarDialogo(npc));finalizar(m,"resultado no confirmado, no repito la operación")
                }
            }
            Fase.RECUPERAR -> {
                if(bot!=false){
                    if(!pausaPedida){pausaPedida=true;m.apagarBot()}
                    if(edad>20000){fase=Fase.LISTO;m.linea("Purificación: conexión recuperada, resultado incierto; no repito.")}
                    return
                }
                // Tras una desconexión no se vuelve a seleccionar ninguna opción.
                val a=inicial
                if(a!=null && cantidades(m)==esperado(a) && m.zeny==zenyInicial)finalizar(m,"conversión confirmada al reconectar")
                else if(edad>10000)finalizar(m,"sin confirmación al reconectar, no repito")
            }
            else -> Unit
        }
    }
    fun siguiente(m:ManosDelMandado,gid:Long){
        if(fase!=Fase.MENU||gid!=npc||siguiente>=3)return
        siguiente++;m.enviar(Escritor(6).u16(185).u32(gid).bytes())
    }
    fun cerrado(m:ManosDelMandado,gid:Long){
        if(gid!=npc||terminado)return
        if(fase==Fase.MENU){m.enviar(TiendaPaquetes.cerrarDialogo(gid));finalizar(m,"diálogo cerrado sin elegir")}
    }
    fun menu(m:ManosDelMandado,gid:Long,texto:String){
        if(fase!=Fase.MENU||gid!=npc||enviado)return
        val opcion=opcionPurificar(texto)?:return
        if(PlanDeRefino.purificar(m.mochila().todo())==null){m.enviar(TiendaPaquetes.cerrarDialogo(npc));finalizar(m,"sin mineral suficiente");return}
        inicial=cantidades(m);zenyInicial=m.zeny;enviado=true
        pasar(m,Fase.RESULTADO)
        m.enviar(Escritor(7).u16(184).u32(npc).u8(opcion).bytes())
    }
    companion object {
        fun opcionPurificar(texto:String):Int?{
            val opciones=texto.trimEnd('\u0000').split(':')
            val indices=opciones.mapIndexedNotNull{i,s->if(s.trim().equals("Purificar tudo",true)||s.trim().equals("Purificar todo",true))i+1 else null}
            return indices.singleOrNull()?.takeIf{it in 1..254}
        }
        fun esperado(a:List<Int>):List<Int> = listOf(a[0]%5,a[1]%5,a[2]+a[0]/5,a[3]+a[1]/5)
    }
}
