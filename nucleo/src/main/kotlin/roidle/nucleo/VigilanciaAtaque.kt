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
        // Solo las que el bot debería usar (v1.195): con lista por monstruo, las de esas listas; las de la lista general que no están en
        // ninguna son de reserva y no salen (Redingo: Golpe Fulminante en la general y Crux Divinum contra todos daba «sin actividad» cada 2 min).
        val ids=LecturaCombate.ataques(cfg).let { todas -> porMonstruo(cfg)?.let { pm -> todas.filter { it in pm }.toSet() } ?: todas }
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

    /** Las habilidades de las listas por monstruo (null si no hay ninguna con lista propia). */
    private fun porMonstruo(cfg:JSONObject):Set<Int>?{
        val pm=cfg.optJSONObject("skills")?.optJSONObject("porMonstro")?:return null
        val ids=HashSet<Int>()
        for(k in pm.keys()){
            val o=pm.optJSONObject(k)?:continue
            // El que hereda la lista general la usa: entonces la general cuenta toda.
            if(o.optBoolean("herdar",false))return null
            val l=o.optJSONArray("lista")?:continue
            for(i in 0 until l.length()) l.optJSONObject(i)?.optInt("skillId")?.takeIf{it>0}?.let{ids+=it}
        }
        return ids.takeIf{pm.length()>0}
    }
}
