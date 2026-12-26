package roidle.nucleo

/**
 * Una visita al refinador de la plaza de Prontera (el NPC «Refino»; hasta el 07-dic, «Hollgrehenn»). La pieza puesta no entra (el servidor responde
 * «esta-vestida»): se quita, se refina y se vuelve a poner antes de cazar. La que se prepara en la mochila (v1.184: se refina
 * antes de ponérsela, para que supere a la puesta) va directo y se queda en la mochila: ponérsela lo decide la revisión del equipo.
 *
 * En la misma visita sube todos los niveles seguros que alcancen ([siguiente] dice si el próximo paso sigue siendo de
 * 100 % y si quedan material y zeny). Cada gasto se hace solo con una ficha del servidor que coincide con el paso
 * planeado; nunca se repite un pedido sin respuesta. El NPC debe ser visible y coincidir por nombre ([NpcDeServicio.REFINO]).
 */
class MandadoDeRefino(plan: PlanDeRefino.Paso, private val original: EnMochila,
    private val reserva: Long, val regreso: String,
    /** El siguiente paso de la pieza quitada (pieza, mochila, zeny); null = parar. Sin él, un solo paso por visita. */
    private val siguiente: ((EnMochila, List<EnMochila>, Long) -> PlanDeRefino.Paso?)? = null,
    /** Dónde suele estar el refinador (para caminar hacia él si al llegar no se ve). */
    private val npcX: Int = 163, private val npcY: Int = 193,
    /** Otra parada del mismo viaje ([ViajeALaForja], v1.383): ya está en Prontera con el bot apagado y va directo al NPC. */
    private val seguido: Boolean = false) {
    enum class Fase { PAUSAR,VIAJAR,NPC,ABRIR,QUITAR,FICHA,RESULTADO,RESTAURAR,LISTO,BLOQUEADO }
    var fase = if (seguido) Fase.NPC else Fase.PAUSAR
        private set
    val terminado get() = fase == Fase.LISTO
    /** El paso que se está haciendo ahora. */
    var actual = plan
        private set
    /** Niveles subidos en esta visita. */
    var subidos = 0
        private set
    /** Los intentos de esta visita (logrados o no). */
    var intentos = 0
        private set
    /** La forja se abrió (v1.383: si no se abre, no es la pieza la que falla). */
    var abrio = false
        private set
    /** La forja dijo que la pieza estaba a otro refino y se corrigió en la mochila, sin gastar. */
    var corregida = false
        private set
    /** Terminó sin poder volver a ponerse la pieza (v1.383): el viaje no sigue con otra. */
    var sinPonerse = false
        private set
    private var desde = -1L
    private var ultimoPaso = -1L
    private var pidioQuitar = false
    private var gasto = false
    private var pedidosPoner = 0
    private var ultimoPoner = -1L
    private var ventana = false
    private var indice = original.indice
    private var npc = 0L
    private var pausaRecuperacionPedida = false
    private var ultimoViaje = -1L
    private fun pasar(m:ManosDelMandado,f:Fase){ fase=f; desde=m.ahora }
    /**
     * Puesta otra vez: en su lugar de antes, o puesta en otro (un arma de dos manos marca las dos; un accesorio que el juego pone en el
     * otro lado). v1.211: antes, puesta en otro lugar no contaba, no se volvía a pedir y la visita no terminaba nunca.
     */
    private fun puesta(o:EnMochila?) = o!=null && (original.puesto==0L || o.puesto==original.puesto || o.equipado)
    /** La pieza: por su índice si sigue ahí; si no (reconexión), la única igual en la mochila. */
    private fun pieza(m:ManosDelMandado):EnMochila? {
        // Por las cartas de verdad ([EnMochila.cartasPuestas]): al llegar a Prontera llega la lista de la mochila y una pieza recibida de
        // a uno pasa de [] a [0, 0, 0, 0]; con la lista exacta la pieza «desaparecía» y el viaje se perdía.
        fun igual(o:EnMochila) = o.itemId==original.itemId && o.cartasPuestas==original.cartasPuestas && o.cantidad==1
        m.mochila().objeto(indice)?.takeIf { igual(it) }?.let { return it }
        // v1.189: con otra copia en la mochila, la de sus mismas runas (el refino no las cambia); si ninguna coincide, la única igual.
        val todo = m.mochila().todo()
        return (todo.singleOrNull { igual(it) && it.runas==original.runas } ?: todo.singleOrNull { igual(it) })
            ?.also { indice = it.indice }
    }
    /**
     * Lo que cambió en la visita. v1.355: si un intento falló y bajó la pieza, de cuánto salió y lo que subió y bajó (antes, «+5 (2 niveles en
     * esta visita)» de una que salió con +5).
     */
    private fun enEstaVisita(queda:Int):String {
        fun niveles(n:Int)="$n nivel${if(n==1) "" else "es"}"
        val bajo=original.refino+subidos-queda
        return if(bajo<=0) { if(subidos>0) " (${niveles(subidos)} en esta visita)" else "" }
            else " (tenía +${original.refino}: " + (if(subidos>0) "subió ${niveles(subidos)} y bajó $bajo" else "bajó ${niveles(bajo)}") + ")"
    }
    private fun distancia(p:Pair<Int,Int>,x:Int,y:Int)=maxOf(kotlin.math.abs(p.first-x),kotlin.math.abs(p.second-y))
    private fun cerrar(m:ManosDelMandado){ if(ventana){m.enviar(Escritor(2).u16(2724).bytes());ventana=false} }
    private fun restaurar(m:ManosDelMandado,motivo:String){
        m.linea("Refino: $motivo. Vuelvo a ponerme la pieza.")
        cerrar(m); pasar(m,Fase.RESTAURAR)
    }
    /** Termina sin haber tocado la pieza: de vuelta a cazar (el bot se apagó para el viaje). */
    private fun cancelar(m:ManosDelMandado,motivo:String){
        m.linea("Refino: $motivo; no gasté nada.")
        cerrar(m); fase=Fase.LISTO; m.volverACazar(regreso,null)
    }
    fun interrumpir(){
        if(terminado)return
        // Puede cambiar el índice al reconectar: la pieza se busca de nuevo (única) y se vuelve a poner.
        ventana=false; fase=Fase.RESTAURAR; desde=-1; pedidosPoner=0; ultimoPoner=-1; pausaRecuperacionPedida=false
    }
    fun tic(m:ManosDelMandado,botLigado:Boolean?){
        if(terminado)return
        if(fase==Fase.BLOQUEADO){
            val o=pieza(m)
            // Si te la pones a mano (o el servidor la puso tarde), sigue solo.
            if(puesta(o)){fase=Fase.LISTO;m.linea("Refino: la pieza volvió a su lugar; sigo cazando.");m.volverACazar(regreso,null);return}
            // v1.211: no se queda parado para siempre (el bot apagado, sin EXP y sin otros mandados). Sin encontrar la pieza, a los 2 min;
            // si el servidor no la deja poner, a los 10. Vuelve a cazar sin ella: la revisión del equipo se la pone cuando pueda.
            if(m.ahora-desde >= (if(o==null) BLOQUEADO_SIN_PIEZA_MS else BLOQUEADO_MAX_MS)){
                fase=Fase.LISTO;sinPonerse=true
                m.linea("Refino: " + (if(o==null) "no encuentro la pieza en la mochila" else "el juego no me deja volver a ponerme la pieza") +
                    "; vuelvo a cazar sin ella (la revisión del equipo se la pone cuando pueda).")
                m.volverACazar(regreso,null);return
            }
            // Cada 30 s se vuelve a pedir ponérsela (el servidor pudo estar ocupado o la mochila llegar tarde).
            if(o!=null && !o.equipado && (ultimoPoner<0 || m.ahora-ultimoPoner>=30000)){ultimoPoner=m.ahora;m.enviar(TiendaPaquetes.ponerse(o.indice,original.puesto.toInt()))}
            return
        }
        if(desde<0){
            desde=m.ahora
            if(fase==Fase.PAUSAR){m.linea("Refino: pausa de combate antes de viajar a la forja.");m.apagarBot()}
        }
        val edad=m.ahora-desde
        when(fase){
            Fase.PAUSAR -> if(botLigado==false){
                pasar(m,Fase.VIAJAR)
                if(m.mapaActual!="prontera"){ultimoViaje=m.ahora;m.viajar("prontera")}
            } else if(edad>10000)cancelar(m,"no se confirmó la pausa del bot")
            Fase.VIAJAR -> if(m.mapaActual=="prontera")pasar(m,Fase.NPC)
                else if(edad>60000)cancelar(m,"no llegué a Prontera")
                // El pedido de viaje pudo perderse: se repite cada 20 s.
                else if(ultimoViaje<0 || m.ahora-ultimoViaje>=20000){ultimoViaje=m.ahora;m.viajar("prontera")}
            Fase.NPC -> {
                // Entre dos paradas del mismo viaje, un momento: el NPC de antes termina de cerrar su diálogo.
                if(seguido && edad<ENTRE_PARADAS_MS)return
                if(edad>45000){cancelar(m,"no pude llegar al NPC Refinado (o no lo veo cerca de $npcX,$npcY)");return}
                val pos=m.posicion ?: return
                // v1.218: por su nombre de ahora o el de antes, el más cercano a donde suele estar (antes, solo «Hollgrehenn»).
                val n=NpcDeServicio.buscar(m.entidades(),NpcDeServicio.REFINO,npcX,npcY)
                if(n!=null && distancia(pos,n.x,n.y)<=3){
                    npc=n.gid;pasar(m,Fase.ABRIR);m.enviar(TiendaPaquetes.hablar(n.gid));return
                }
                if(ultimoPaso>=0 && m.ahora-ultimoPaso<2500)return
                // Si aún no se ve, se camina hacia donde suele estar (la plaza).
                val (x,y)=if(n!=null) n.x to n.y else npcX to npcY
                val cas=m.casillas(m.mapaActual) ?: return
                val camino=Camino.buscar(cas,pos,x to y,cerca=3) ?: return
                val destino=camino.take(10).lastOrNull() ?: return
                ultimoPaso=m.ahora;m.enviar(TiendaPaquetes.mover(destino.first,destino.second))
            }
            Fase.ABRIR -> if(edad>10000){if(npc!=0L)m.enviar(TiendaPaquetes.cerrarDialogo(npc));cancelar(m,"la forja no se abrió")}
            Fase.QUITAR -> {
                val o=pieza(m)
                // Sin haber pedido quitarla, sigue puesta: se vuelve sin tocar nada (v1.211; antes esperaba ponérsela y quedaba bloqueado).
                if(o==null && !pidioQuitar){cancelar(m,"no encuentro la pieza en la mochila");return}
                if(o==null || o.refino!=original.refino){restaurar(m,"la pieza cambió antes de refinar");return}
                if(!o.equipado){pasar(m,Fase.FICHA);m.enviar(Escritor(4).u16(2721).u16(indice).bytes())}
                else if(!pidioQuitar){pidioQuitar=true;m.enviar(Escritor(4).u16(171).u16(indice).bytes())}
                // Por si se la quitó tarde: restaurar se la vuelve a poner (o termina enseguida si sigue puesta).
                else if(edad>10000)restaurar(m,"el servidor no confirmó quitar la pieza")
            }
            Fase.FICHA -> if(edad>10000)restaurar(m,"la forja no mandó la ficha de la pieza")
            Fase.RESULTADO -> if(edad>12000)restaurar(m,"sin resultado del refino; no lo repito")
            Fase.RESTAURAR -> {
                val o=pieza(m)
                if(o!=null && puesta(o)){
                    fase=Fase.LISTO
                    m.linea((if(original.puesto==0L) "Refino: la pieza queda en la mochila, +${o.refino}" else "Refino: pieza puesta, +${o.refino}") +
                        enEstaVisita(o.refino) + ".")
                    m.volverACazar(regreso,null);return
                }
                // Tras reconectar el bot pudo encenderse: se apaga mientras se vuelve a poner la pieza (sin ella no se caza).
                if(botLigado!=false && !pausaRecuperacionPedida){pausaRecuperacionPedida=true;m.apagarBot()}
                // Se pide ponérsela hasta 3 veces (una cada 4 s): ponerse algo ya puesto no hace nada.
                if(o!=null && !o.equipado && pedidosPoner<3 && (ultimoPoner<0 || m.ahora-ultimoPoner>=4000)){
                    pedidosPoner++;ultimoPoner=m.ahora;m.enviar(TiendaPaquetes.ponerse(o.indice,original.puesto.toInt()))
                }
                if(edad>20000){pasar(m,Fase.BLOQUEADO);m.linea("Refino: no pude volver a ponerme la pieza; el combate espera. Póntela en el juego y sigo solo (si no, en 10 min vuelvo a cazar sin ella).")}
            }
            else -> Unit
        }
    }
    private var siguientes = 0
    /** Si el refinador habla antes de abrir la forja, se le da «siguiente» (hasta 3 veces; no gasta nada). */
    fun siguiente(m:ManosDelMandado,gid:Long){
        if(fase!=Fase.ABRIR||gid!=npc||siguientes>=3)return
        siguientes++;m.enviar(Escritor(6).u16(185).u32(gid).bytes())
    }
    fun abierta(m:ManosDelMandado){
        if(fase!=Fase.ABRIR || m.mapaActual!="prontera")return
        ventana=true;abrio=true;pasar(m,Fase.QUITAR)
    }
    fun ficha(m:ManosDelMandado,f:RefinoServidor.Ficha){
        // La primera ficha de la visita con otro refino: lo que la app creía de la pieza estaba viejo (la forja manda). Se corrige la
        // mochila y se vuelve sin gastar; la próxima vez se planea desde el refino de verdad. Antes se esperaba 10 s y salía «la forja
        // no mandó la ficha».
        if(fase==Fase.FICHA && !gasto && intentos==0 && f.indice==indice && f.itemId==original.itemId && f.refino!=actual.paso.de){
            m.mochila().refinado(indice,f.refino);corregida=true
            restaurar(m,"la forja dice que la pieza está a +${f.refino} (la app creía +${actual.paso.de}); lo corrijo y lo recalculo")
            return
        }
        // Una ficha atrasada (de antes del último refino) no cuenta: se espera la del nivel que toca.
        if(fase!=Fase.FICHA||gasto||f.indice!=indice||f.refino!=actual.paso.de)return
        // La que se prepara en la mochila sube solo con pasos seguros (v1.184): si la ficha del servidor dice menos de 100 %, se vuelve sin
        // gastar (v1.200: antes refinaba igual con la tasa que creía la app). La tasa queda anotada y ese paso ya no se planea.
        if(original.puesto==0L && f.tasa<10000){restaurar(m,"la pieza que preparo en la mochila solo sube con pasos seguros y el servidor da ${"%.0f".format(f.tasa/100.0)} % para +${f.refino} → +${f.refino+1}");return}
        val error=RefinoServidor.impedimento(f,actual,pieza(m),m.mochila().todo(),m.zeny,reserva)
        if(error!=null){restaurar(m,if(subidos>0) "paro aquí ($error)" else error);return}
        gasto=true;intentos++;pasar(m,Fase.RESULTADO)
        if(f.tasa<10000)m.linea("Refino: +${f.refino} → +${f.refino+1} al ${"%.0f".format(f.tasa/100.0)} %" + (if((f.pierde ?: 0)>0 || (f.retroceso ?: 0)>0) " (si falla puede bajar un nivel; nunca se rompe)" else "") + ".")
        m.enviar(Escritor(9).u16(2723).u16(indice).u32(f.material.toLong()).u8(0).bytes())
    }
    fun resultado(m:ManosDelMandado,i:Int,res:Int,nivel:Int){
        if(fase!=Fase.RESULTADO||i!=indice)return
        if(res==0 && nivel==actual.paso.a){
            subidos++
            m.linea("Refino: +${actual.paso.de} → +$nivel logrado.")
        } else if(res!=0 && nivel in (actual.paso.de-1)..actual.paso.de){
            // Falló: en este juego no se rompe; queda igual o baja un nivel. Se sigue si alcanza.
            m.linea("Refino: +${actual.paso.de} → +${actual.paso.a} falló; la pieza quedó en +$nivel.")
        } else {restaurar(m,"respuesta $res, la pieza quedó en +$nivel");return}
        // ¿Otro intento con lo que queda? Se elige de nuevo la pieza y se espera su ficha nueva.
        val o=pieza(m)
        val otro=if(o!=null && subidos<MAX_NIVELES && intentos<MAX_INTENTOS) siguiente?.invoke(o,m.mochila().todo(),m.zeny) else null
        if(otro!=null && otro.indice==indice && otro.paso.de==nivel){
            actual=otro;gasto=false;pasar(m,Fase.FICHA)
            m.enviar(Escritor(4).u16(2721).u16(indice).bytes())
            return
        }
        restaurar(m,if(intentos>=MAX_INTENTOS) "listo por esta visita ($intentos intentos), +$nivel" else "listo, +$nivel")
    }
    companion object {
        /** Lo que se espera entre dos paradas del mismo viaje antes de hablarle al NPC (v1.383). */
        const val ENTRE_PARADAS_MS = 2_000L
        /** Tope de niveles por visita (el tope del juego es +10). */
        const val MAX_NIVELES = 10
        /** Tope de intentos seguidos de una pieza (logrados o no): lo demás, en otra parada del viaje o en el siguiente ([ViajeALaForja]). */
        const val MAX_INTENTOS = 12
        /** Sin poder volver a ponerse la pieza: cuánto espera antes de volver a cazar sin ella (v1.211), y si ni la encuentra. */
        const val BLOQUEADO_MAX_MS = 10 * 60_000L
        const val BLOQUEADO_SIN_PIEZA_MS = 2 * 60_000L
    }
}
