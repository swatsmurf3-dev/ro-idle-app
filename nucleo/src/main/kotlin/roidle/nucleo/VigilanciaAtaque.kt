package roidle.nucleo

import org.json.JSONObject

/** Detecta ausencia de evidencia durante ventanas comparables, no la confunde con un fallo probado. */
class VigilanciaAtaque {
    private var firma=""
    private var desde=0L
    private var basicos=0L
    private var actividad=emptyMap<Int,Long>()
    private var seg=-1L
    fun reiniciar(){firma="";desde=0;basicos=0;actividad=emptyMap();seg=-1}
    fun observar(ahora:Long,contexto:String,cfg:JSONObject,obs:JSONObject?,mapa:String,sp:Long?,spMax:Int,hp:Long?,hpMax:Long?):Set<Int>{
        val ids=LecturaCombate.ataques(cfg)
        val total=LecturaCombate.total(obs,mapa)
        if(ids.isEmpty()||total==null||sp==null||spMax<=0||sp*100<spMax*50L||hp==null||hpMax==null||hpMax<=0||hp*100<hpMax*70){reiniciar();return emptySet()}
        val nueva="$contexto|${cfg.optJSONObject("skills")}"
        val actual=ids.associateWith { id -> LecturaCombate.habilidad(obs,id,mapa)?.let{it.inicios+it.impactos+it.fallos}?:0L }
        val propios=total.positivos
        if(nueva!=firma||total.segundos<seg||propios<basicos||actual.any{(id,v)->v<(actividad[id]?:0)}){
            firma=nueva;desde=ahora;basicos=propios;actividad=actual;seg=total.segundos;return emptySet()
        }
        if(ahora-desde<120_000 || total.segundos-seg<100)return emptySet()
        val sin=if(propios-basicos>=10)ids.filter{actual[it]==actividad[it]}.toSet()else emptySet()
        desde=ahora;basicos=propios;actividad=actual;seg=total.segundos
        return sin
    }
}
