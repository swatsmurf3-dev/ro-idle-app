package roidle.nucleo

/**
 * Un único pedido de purificación (5 minerales brutos → 1 puro) con el NPC «Purificar Minério» de Prontera (hasta el 07-dic,
 * «Dietrich»; [NpcDeServicio.PURIFICAR]), solo con su opción «Purificar tudo» y el inventario confirmados. Nunca se elige otra
 * opción ni se repite el pedido.
 */
class MandadoDePurificacion(val regreso:String,
    /** Dónde buscarlo si al llegar no se ve (la plaza, junto al refinador). */
    private val npcX:Int=163, private val npcY:Int=193,
    /** Otra parada del mismo viaje ([ViajeALaForja], v1.383): ya está en Prontera con el bot apagado y va directo al NPC. */
    private val seguido:Boolean=false){
    enum class Fase { PAUSAR,VIAJAR,NPC,MENU,RESULTADO,RECUPERAR,LISTO }
    var fase=if(seguido)Fase.NPC else Fase.PAUSAR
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
    private var ultimoViaje=-1L
    /** El NPC ya cerró su diálogo (y se le contestó): no hace falta volver a cerrarlo. */
    private var dialogoCerrado=false
    /** El purificador mostró un menú que la app no contestó (v1.211): se cancela con 255 (cerrarlo podía elegir su última opción). */
    private var menuPendiente=false
    private fun soltarDialogo(m:ManosDelMandado){
        if(npc!=0L && !dialogoCerrado)m.enviar(if(menuPendiente)TiendaPaquetes.cancelarMenu(npc) else TiendaPaquetes.cerrarDialogo(npc))
        menuPendiente=false;dialogoCerrado=true
    }
    /** Si purificó de verdad (los minerales quedaron como se esperaba), para contar los intentos fallidos (v1.200). */
    var purifico=false
        private set
    /** La app ya tomó el resultado (se toma una sola vez). */
    var resultadoTomado=false
    private fun pasar(m:ManosDelMandado,f:Fase){fase=f;desde=m.ahora}
    private fun cantidades(m:ManosDelMandado)=listOf(756,757,984,985).map{m.mochila().cantidad(it)}
    private fun finalizar(m:ManosDelMandado,motivo:String){
        m.linea("Purificación: $motivo.")
        fase=Fase.LISTO
        m.volverACazar(regreso,null)
    }
    /** Si los minerales ya quedaron como se esperaba (con el zeny igual o no). */
    private fun convertido(m:ManosDelMandado):Boolean = inicial?.let { cantidades(m)==esperado(it) } == true
    private fun confirmar(m:ManosDelMandado){
        purifico=true
        val cobro=zenyInicial-m.zeny
        soltarDialogo(m)
        finalizar(m,"minerales confirmados" + if(cobro>0) " (cobró $cobro z)" else ", sin cargo")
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
                if(m.mapaActual!="prontera"){ultimoViaje=m.ahora;m.viajar("prontera")}
            } else if(edad>10000)finalizar(m,"no se confirmó la pausa del bot; sigo cazando")
            Fase.VIAJAR -> if(m.mapaActual=="prontera")pasar(m,Fase.NPC)
                else if(edad>60000)finalizar(m,"no llegué a Prontera")
                // El pedido de viaje pudo perderse: se repite cada 20 s.
                else if(ultimoViaje<0 || m.ahora-ultimoViaje>=20000){ultimoViaje=m.ahora;m.viajar("prontera")}
            Fase.NPC -> {
                // Entre dos paradas del mismo viaje, un momento (como el refino).
                if(seguido && edad<MandadoDeRefino.ENTRE_PARADAS_MS)return
                if(edad>45000){finalizar(m,"el NPC Purificar Mineral no se ve cerca de $npcX,$npcY o no tiene camino");return}
                val p=m.posicion?:return
                // v1.218: por su nombre de ahora o el de antes, el más cercano a donde suele estar (antes, solo «Dietrich»).
                val n=NpcDeServicio.buscar(m.entidades(),NpcDeServicio.PURIFICAR,npcX,npcY)
                if(n!=null && maxOf(kotlin.math.abs(p.first-n.x),kotlin.math.abs(p.second-n.y))<=3){
                    npc=n.gid;pasar(m,Fase.MENU);m.enviar(TiendaPaquetes.hablar(npc));return
                }
                if(ultimoPaso>=0 && m.ahora-ultimoPaso<2500)return
                val (x,y)=if(n!=null) n.x to n.y else npcX to npcY
                val cas=m.casillas(m.mapaActual)?:return
                val camino=Camino.buscar(cas,p,x to y,cerca=3)?:return
                val fin=camino.take(10).lastOrNull()?:return
                ultimoPaso=m.ahora;m.enviar(TiendaPaquetes.mover(fin.first,fin.second))
            }
            Fase.MENU -> if(edad>15000){soltarDialogo(m);finalizar(m,"menú no reconocido")}
            Fase.RESULTADO -> {
                if(inicial==null)return
                if(convertido(m))confirmar(m)
                else if(edad>15000){
                    soltarDialogo(m);finalizar(m,"resultado no confirmado, no repito la operación")
                }
            }
            Fase.RECUPERAR -> {
                if(bot!=false){
                    if(!pausaPedida){pausaPedida=true;m.apagarBot()}
                    if(edad>20000)finalizar(m,"conexión recuperada, resultado incierto; no repito")
                    return
                }
                // Tras una desconexión no se vuelve a seleccionar ninguna opción.
                if(convertido(m)){purifico=true;finalizar(m,"conversión confirmada al reconectar")}
                else if(edad>10000)finalizar(m,"sin confirmación al reconectar, no repito")
            }
            else -> Unit
        }
    }
    /**
     * El NPC espera «siguiente»: antes del menú y, tras elegir, mientras explica (hasta 3 veces en cada tramo). También con los minerales ya
     * confirmados (v1.383): en el mismo viaje se va con el refinador, y con este diálogo a medias el juego no dejaría hablarle.
     */
    fun siguiente(m:ManosDelMandado,gid:Long){
        if(gid!=npc||siguiente>=6)return
        if(fase==Fase.MENU || ((fase==Fase.RESULTADO || terminado) && enviado)){siguiente++;menuPendiente=false;m.enviar(Escritor(6).u16(185).u32(gid).bytes())}
    }
    /** El NPC cerró su diálogo: se le contesta siempre, también si la visita ya terminó. */
    fun cerrado(m:ManosDelMandado,gid:Long){
        if(gid!=npc)return
        m.enviar(TiendaPaquetes.cerrarDialogo(gid));dialogoCerrado=true;menuPendiente=false
        when(fase){
            Fase.MENU -> finalizar(m,"diálogo cerrado sin elegir")
            // Tras elegir, el NPC cierra: se espera el inventario (RESULTADO lo confirma o se rinde a los 15 s).
            Fase.RESULTADO -> if(convertido(m))confirmar(m)
            else -> Unit
        }
    }
    fun menu(m:ManosDelMandado,gid:Long,texto:String){
        if(gid!=npc||terminado)return
        // Otro menú después de elegir (p. ej. «¿otra vez?»): no se contesta; al terminar se cancela (nunca se repite la operación).
        if(fase!=Fase.MENU||enviado){menuPendiente=true;return}
        menuPendiente=true
        // Sin «Purificar tudo» no se elige nada: se cancela ya (antes esperaba 15 s y lo cerraba, y cerrar podía elegir la última).
        val opcion=opcionPurificar(texto) ?: run{soltarDialogo(m);finalizar(m,"menú no reconocido (${texto.trimEnd('\u0000').replace(":", " | ").take(80)})");return}
        if(PlanDeRefino.purificar(m.mochila().todo())==null){soltarDialogo(m);finalizar(m,"sin mineral suficiente");return}
        menuPendiente=false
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
