package roidle.nucleo

/**
 * Un intento garantizado. Nunca se repite el gasto ni se vuelve a cazar con la pieza pendiente.
 * El NPC debe ser visible y coincidir por nombre, no solo por coordenadas.
 */
class MandadoDeRefino(private val plan: PlanDeRefino.Paso, private val original: EnMochila,
    private val reserva: Long, private val regreso: String) {
    enum class Fase { PAUSAR,VIAJAR,NPC,ABRIR,QUITAR,FICHA,RESULTADO,RESTAURAR,LISTO,BLOQUEADO }
    var fase = Fase.PAUSAR
        private set
    val terminado get() = fase == Fase.LISTO
    private var desde = -1L
    private var ultimoPaso = -1L
    private var pidioQuitar = false
    private var gasto = false
    private var pidioPoner = false
    private var ventana = false
    private var indice = original.indice
    private var npc = 0L
    private var pausaRecuperacionPedida = false
    private fun pasar(m:ManosDelMandado,f:Fase){ fase=f; desde=m.ahora }
    private fun pieza(m:ManosDelMandado):EnMochila? =
        m.mochila().todo().singleOrNull { it.itemId==original.itemId && it.cartas==original.cartas && it.cantidad==1 }
    private fun distancia(p:Pair<Int,Int>,x:Int,y:Int)=maxOf(kotlin.math.abs(p.first-x),kotlin.math.abs(p.second-y))
    private fun cerrar(m:ManosDelMandado){ if(ventana){m.enviar(Escritor(2).u16(2724).bytes());ventana=false} }
    private fun restaurar(m:ManosDelMandado,motivo:String){
        m.linea("Refino: $motivo. Restauro la pieza; no repito el gasto.")
        cerrar(m); pasar(m,Fase.RESTAURAR)
    }
    fun interrumpir(){
        if(terminado)return
        // Puede cambiar el índice al reconectar. Solo se permite restaurar una instancia única.
        ventana=false; fase=Fase.RESTAURAR; desde=-1; pidioPoner=false; pausaRecuperacionPedida=false
    }
    fun tic(m:ManosDelMandado,botLigado:Boolean?){
        if(terminado)return
        if(fase==Fase.BLOQUEADO){
            // Una corrección manual de la mochila también permite salir del bloqueo.
            if(pieza(m)?.puesto==original.puesto){fase=Fase.LISTO;m.linea("Refino: restauración manual confirmada.")}
            return
        }
        if(desde<0){
            desde=m.ahora
            if(fase==Fase.PAUSAR){m.linea("Refino: pausa de combate antes de viajar.");m.apagarBot()}
        }
        val edad=m.ahora-desde
        when(fase){
            Fase.PAUSAR -> if(botLigado==false){
                pasar(m,Fase.VIAJAR)
                if(m.mapaActual!="prontera")m.viajar("prontera")
            } else if(edad>10000){m.linea("Refino: no se confirmó la pausa; cancelo sin gasto.");fase=Fase.LISTO}
            Fase.VIAJAR -> if(m.mapaActual=="prontera")pasar(m,Fase.NPC)
                else if(edad>60000)restaurar(m,"no llegué a Prontera")
            Fase.NPC -> {
                if(edad>45000){restaurar(m,"no pude localizar a Hollgrehenn");return}
                val n=m.entidades().singleOrNull { it.nombre.equals("Hollgrehenn",true) } ?: return
                val pos=m.posicion ?: return
                if(distancia(pos,n.x,n.y)<=3){
                    npc=n.gid;pasar(m,Fase.ABRIR);m.enviar(TiendaPaquetes.hablar(n.gid));return
                }
                if(m.ahora-ultimoPaso<2500)return
                val cas=m.casillas(m.mapaActual) ?: return
                val camino=Camino.buscar(cas,pos,n.x to n.y,cerca=3) ?: return
                val destino=camino.take(10).lastOrNull() ?: return
                ultimoPaso=m.ahora;m.enviar(TiendaPaquetes.mover(destino.first,destino.second))
            }
            Fase.ABRIR -> if(edad>10000){if(npc!=0L)m.enviar(TiendaPaquetes.cerrarDialogo(npc));restaurar(m,"no abrió la forja")}
            Fase.QUITAR -> {
                val o=pieza(m)
                if(o==null || o.refino!=original.refino || o.indice!=indice){restaurar(m,"la instancia cambió");return}
                if(!o.equipado){pasar(m,Fase.FICHA);m.enviar(Escritor(4).u16(2721).u16(indice).bytes())}
                else if(!pidioQuitar){pidioQuitar=true;m.enviar(Escritor(4).u16(171).u16(indice).bytes())}
                else if(edad>10000)restaurar(m,"no confirmó desequipar")
            }
            Fase.FICHA -> if(edad>10000)restaurar(m,"sin ficha válida")
            Fase.RESULTADO -> if(edad>12000)restaurar(m,"resultado incierto; intento no repetido")
            Fase.RESTAURAR -> {
                if(botLigado!=false){
                    if(!pausaRecuperacionPedida){pausaRecuperacionPedida=true;m.apagarBot()}
                    if(edad>20000){fase=Fase.BLOQUEADO;m.linea("Refino: pausa no confirmada; revisa la mochila.")}
                    return
                }
                val o=pieza(m)
                if(o!=null && o.puesto==original.puesto){
                    fase=Fase.LISTO;m.linea("Refino: equipo confirmado en su ranura, +${o.refino}.")
                    m.volverACazar(regreso,null);return
                }
                if(o!=null && !o.equipado && !pidioPoner){
                    pidioPoner=true;m.enviar(TiendaPaquetes.ponerse(o.indice,original.puesto.toInt()))
                }
                if(edad>20000){fase=Fase.BLOQUEADO;m.linea("Refino: restauración no confirmada; combate bloqueado. Revisa la mochila manualmente.")}
            }
            else -> Unit
        }
    }
    fun abierta(m:ManosDelMandado){
        if(fase!=Fase.ABRIR || m.mapaActual!="prontera")return
        ventana=true;pasar(m,Fase.QUITAR)
    }
    fun ficha(m:ManosDelMandado,f:RefinoServidor.Ficha){
        if(fase!=Fase.FICHA||gasto||f.indice!=indice)return
        val error=RefinoServidor.impedimento(f,plan,pieza(m),m.mochila().todo(),m.zeny,reserva)
        if(error!=null){restaurar(m,error);return}
        gasto=true;pasar(m,Fase.RESULTADO)
        m.enviar(Escritor(9).u16(2723).u16(indice).u32(f.material.toLong()).u8(0).bytes())
    }
    fun resultado(m:ManosDelMandado,i:Int,res:Int,nivel:Int){
        if(fase!=Fase.RESULTADO||i!=indice)return
        restaurar(m,if(res==0 && nivel==plan.paso.a)"éxito confirmado +$nivel" else "respuesta $res, nivel real +$nivel")
    }
}
