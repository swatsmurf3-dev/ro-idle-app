package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/** Historial de ventanas no solapadas. Contexto exacto; sin IDs de cuenta ni credenciales. */
class HistorialRendimiento {
    data class Captura(val dano: Long,val cura: Long,val inicios: Long,val efectos: Long,val abates: Long?,val zeny: Long?,val botin: Long,val sp: Long?) {
        operator fun plus(o: Captura) = Captura(dano+o.dano,cura+o.cura,inicios+o.inicios,efectos+o.efectos,
            if(abates!=null&&o.abates!=null)abates+o.abates else null,if(zeny!=null&&o.zeny!=null)zeny+o.zeny else null,botin+o.botin,
            if(sp!=null&&o.sp!=null)sp+o.sp else null)
    }
    private data class Punto(val perfil:String,val nombre:String,val mapa:String,val tiempo:Long,val c:Captura)
    data class Muestra(val perfil:String,val nombre:String,val mapa:String,val s:Double,val dano:Long,val cura:Long,val inicios:Long,
        val efectos:Long,val abates:Long?,val zeny:Long?,val botin:Long,val sp:Long?)
    private val pendientes=HashMap<String,Punto>()
    private val muestras=ArrayList<Muestra>()
    @Synchronized fun interrumpir(id:String){pendientes.remove(id)}
    @Synchronized fun interrumpirTodo(){pendientes.clear()}
    @Synchronized fun cantidad()=muestras.size
    @Synchronized fun capturar(id:String,perfil:String,nombre:String,mapa:String,ahora:Long,c:Captura):Boolean {
        val m=normalizarMapa(mapa)
        val previo=pendientes[id]
        val p=Punto(perfil,nombre,m,ahora,c)
        if(previo==null||previo.perfil!=perfil||previo.mapa!=m||ahora<previo.tiempo||ahora-previo.tiempo>95_000){
            pendientes[id]=p;return false
        }
        if(ahora-previo.tiempo<60_000)return false
        pendientes[id]=p
        val a=previo.c
        if(c.dano<a.dano||c.cura<a.cura||c.inicios<a.inicios||c.efectos<a.efectos||c.botin<a.botin||
            (c.abates!=null&&a.abates!=null&&c.abates<a.abates))return false
        fun delta(n:Long?,v:Long?)=if(n!=null&&v!=null)n-v else null
        muestras+=Muestra(perfil,nombre,m,(ahora-previo.tiempo)/1000.0,c.dano-a.dano,c.cura-a.cura,c.inicios-a.inicios,c.efectos-a.efectos,
            delta(c.abates,a.abates),delta(c.zeny,a.zeny),c.botin-a.botin,delta(c.sp,a.sp))
        recortar()
        return true
    }
    /**
     * Las [MAXIMO] últimas del grupo y las [MAXIMO] últimas de los personajes, cada tope aparte (v1.324). Antes era uno para todas: con 4
     * cuentas, de cada 5 muestras una es del grupo, y los mapas que el grupo ya había medido se olvidaban a las 5 h de caza (y se volvían a probar).
     */
    private fun recortar() {
        for(delGrupo in listOf(true,false)) {
            var sobran=muestras.count { (it.nombre==GRUPO)==delGrupo }-MAXIMO
            if(sobran>0)muestras.removeAll { (it.nombre==GRUPO)==delGrupo && sobran-- > 0 }
        }
    }
    /** Ajuste prudente solo con muestras del mismo equipo/grupo y mapa; no extrapola entre builds. */
    @Synchronized fun factor(perfil:String,mapa:String,calculado:Double):Double {
        if(calculado<=0||!calculado.isFinite())return 1.0
        val l=muestras.filter { it.perfil==perfil&&it.mapa==normalizarMapa(mapa)&&it.abates!=null }
        val s=l.sumOf { it.s };val n=l.sumOf { it.abates ?: 0L }
        if(s<300)return 1.0
        // Cero bajas durante cinco minutos también es evidencia, si el contexto y los contadores son válidos.
        val ratio=(n*3600.0/s/calculado).coerceIn(0.5,2.0)
        val peso=(s/(s+600)).coerceAtMost(0.8)
        return 1+(ratio-1)*peso
    }
    /**
     * Confianza de este perfil, no de otro personaje o de una sesión en solitario. Con [corriente] (el nombre de las muestras, p. ej.
     * [GRUPO]), las ventanas medidas —lo que decide si el mapa ya se probó— son las de esa corriente en el mapa con cualquier perfil,
     * entre las que quedan en el historial (las últimas [MAXIMO] del grupo); el ajuste ([factor]) sigue siendo solo del perfil exacto. Antes
     * contaban solo las del perfil exacto, que cambia al subir de nivel o al pasar a un mapa con otros ataques por monstruo: los
     * demás mapas quedaban «sin medir», parecían rendir un 42 % más (contra un margen de 10 %) y el grupo exploraba otro mapa cada
     * 30 min (A y B se exploraban uno al otro).
     */
    @Synchronized fun creencia(perfil:String?,mapa:String,calculado:Double,corriente:String?=null):MemoriaDeMapas.Creencia {
        val segundos = if (perfil == null) 0.0 else muestras.filter {
            (if (corriente != null) it.nombre == corriente else it.perfil == perfil) && it.mapa == normalizarMapa(mapa) && it.abates != null
        }.sumOf { it.s }
        val ventanas = (segundos / 300.0).toInt()
        val duda = kotlin.math.sqrt(1.0 / (1.0 / (MemoriaDeMapas.SIGMA_PREVIA * MemoriaDeMapas.SIGMA_PREVIA) +
            ventanas / (MemoriaDeMapas.SIGMA_MEDIDA * MemoriaDeMapas.SIGMA_MEDIDA)))
        return MemoriaDeMapas.Creencia(if (perfil == null) 1.0 else factor(perfil,mapa,calculado),duda,ventanas)
    }
    @Synchronized fun resumen(nombre:String):List<String> = muestras.filter { it.nombre==nombre }.groupBy { it.mapa }.entries
        .sortedByDescending { it.value.sumOf { m->m.s } }.map { (mapa,l) ->
            val s=l.sumOf { it.s }.coerceAtLeast(1.0);val n=l.sumOf { it.abates ?: 0L }
            val ab=if(l.all{it.abates!=null})" · %.0f monstruos/h".format(n*3600/s) else ""
            "$mapa · %.1f min · %.1f daño mostrado/s".format(s/60,l.sumOf{it.dano}/s)+ab+
                " · botín NPC %,d z".format(l.sumOf{it.botin})
        }
    @Synchronized fun aTexto():String=JSONArray().apply { muestras.forEach { m -> put(JSONObject()
        .put("p",m.perfil).put("n",m.nombre).put("m",m.mapa).put("s",m.s).put("d",m.dano).put("c",m.cura)
        .put("i",m.inicios).put("e",m.efectos).put("a",m.abates ?: JSONObject.NULL).put("z",m.zeny ?: JSONObject.NULL)
        .put("b",m.botin).put("sp",m.sp ?: JSONObject.NULL)) } }.toString()
    @Synchronized fun cargar(texto:String?) {
        pendientes.clear();muestras.clear()
        if(texto.isNullOrBlank())return
        runCatching {
            val a=JSONArray(texto)
            for(i in 0 until a.length()) {
                val o=a.optJSONObject(i) ?: continue
                fun n(k:String)=if(o.isNull(k)||!o.has(k))null else o.optLong(k)
                val s=o.optDouble("s",0.0)
                if(s !in 60.0..95.0)continue
                muestras+=Muestra(o.getString("p"),o.getString("n"),o.getString("m"),s,o.optLong("d"),o.optLong("c"),o.optLong("i"),o.optLong("e"),n("a"),n("z"),o.optLong("b"),n("sp"))
            }
        }
        recortar()
    }
    companion object {
        /** El nombre de las muestras del grupo cazando junto (la suma de todos). */
        const val GRUPO = "Grupo"
        /** Cuántas muestras (de un minuto) se guardan del grupo y cuántas de los personajes ([recortar]). */
        const val MAXIMO = 1500
        private fun normalizarMapa(mapa:String) = mapa.substringBefore('@').removeSuffix(".gat")
        fun perfil(nombre:String,nivel:Long?,build:String?,atr:Atributos?,cfg:JSONObject?,skills:List<SkillDelBot>,eq:List<EnMochila>):String {
            val h=skills.filter{it.nivel>0}.sortedBy{it.id}.joinToString(","){"${it.id}:${it.nivel}"}
            val e=eq.filter{it.equipado && it.cantidad > 0}.map{"${it.itemId}:${it.puesto}:${it.refino}:${it.cartas}"}.sorted().joinToString(",")
            // Lo estable de cómo pelea: su papel (postura) y qué ataques usa (aunque la reserva de SP los pause un rato). Lo que
            // la app cambia por mapa (monstruos ignorados, encantos y apoyo del mapa, curar como ataque) o por momentos (el modo
            // pausado) dejaba cada mapa con otro perfil: el historial de los demás mapas nunca coincidía y el autopiloto
            // «exploraba» sin parar.
            val config=cfg?.opt("postura")?.toString().orEmpty() + "|" + LecturaCombate.ataques(cfg, incluirPausados = true).sorted().joinToString(",")
            // V3: perfil sin lo que depende del mapa (V2 invalidó la calibración que mezclaba abates propios y compartidos).
            val raw="v3-propios|$nombre|$nivel|$build|$atr|$h|$e|$config"
            return java.security.MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it.toInt() and 255)}
        }
    }
}
