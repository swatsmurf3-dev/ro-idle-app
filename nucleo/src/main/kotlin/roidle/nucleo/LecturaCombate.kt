package roidle.nucleo

import org.json.JSONObject

/** Separa evidencia de ejecución, avisos visuales y cifras teóricas. */
object LecturaCombate {
    data class Medida(val dano: Long = 0, val curacion: Long = 0, val inicios: Long = 0, val efectos: Long = 0,
        val impactos: Long = 0, val positivos: Long = 0, val golpes: Long = 0, val fallos: Long = 0, val segundos: Long = 0) {
        operator fun plus(o: Medida) = Medida(dano+o.dano,curacion+o.curacion,inicios+o.inicios,efectos+o.efectos,
            impactos+o.impactos,positivos+o.positivos,golpes+o.golpes,fallos+o.fallos,maxOf(segundos,o.segundos))
        fun texto(): String = "Daño mostrado %,d · %d impactos positivos/%d · %d golpes · %d inicios · %d efectos OK · curación mostrada %,d · %d fallos explícitos".format(
            dano,positivos,impactos,golpes,inicios,efectos,curacion,fallos)
    }
    private fun leer(o: JSONObject, mapa: String?, skill: Int?): Medida? {
        val a = o.optJSONArray("filas") ?: return null
        var m = Medida(segundos=o.optLong("segundos"))
        for (i in 0 until a.length()) {
            val x = a.optJSONObject(i) ?: continue
            if (x.optString("sentido") !in setOf("propio","ataque básico propio")) continue
            if (mapa != null && x.optString("mapa") != mapa.substringBefore('@').removeSuffix(".gat")) continue
            if (skill != null && x.optInt("id") != skill) continue
            m += Medida(x.optLong("dano"),x.optLong("curacion"),x.optLong("inicios"),x.optLong("efectos"),
                x.optLong("impactos"),x.optLong("positivos"),x.optLong("golpes"),x.optLong("fallos"))
        }
        return m
    }
    fun total(o: JSONObject?, mapa: String? = null): Medida? = o?.let { leer(it,mapa,null) }
    fun habilidad(o: JSONObject?, id: Int, mapa:String? = null): Medida? = o?.let { leer(it,mapa,id) }
    fun ataques(cfg: JSONObject?, incluirPausados: Boolean = false): Set<Int> {
        if (cfg == null || (!incluirPausados && cfg.optString("modoDeAtaque") == "apenas-basico")) return emptySet()
        val skills = cfg.optJSONObject("skills") ?: return emptySet()
        val out = HashSet<Int>()
        fun agregar(a: org.json.JSONArray?) { if(a != null) for(i in 0 until a.length()) {
            val x=a.optJSONObject(i)
            val id=x?.optInt("skillId",x.optInt("id")) ?: a.optInt(i)
            if(id>0)out.add(id)
        } }
        agregar(skills.optJSONArray("geral"))
        skills.optJSONObject("porMonstro")?.let { p -> p.keys().asSequence().forEach { k -> agregar(p.optJSONObject(k)?.optJSONArray("lista")) } }
        return out
    }
    fun recurso(actual: Long?, max: Long?): String = if (actual == null || max == null || max <= 0) "${actual ?: "—"}/${max ?: "—"}"
        else if(actual !in 0..max) "$actual/$max (lectura fuera de rango, pendiente de sincronizar)" else "$actual/$max"
    fun armasPreferidas(b: Build?, apoyo: Boolean): Set<String> = when {
        b == null -> emptySet()
        b.id in setOf("justiceiro-pistola","justiceiro-autoataque","justiceiro-desperado") -> setOf("Revolver")
        b.id in setOf("justiceiro-rifle","justiceiro-rifle-crit") -> setOf("Rifle")
        b.id == "justiceiro-gatling" -> setOf("Gatling")
        b.id == "justiceiro-escopeta" -> setOf("Shotgun")
        b.id == "justiceiro-granadas" -> setOf("Grenade")
        b.id.startsWith("bardo-") && (apoyo || b.id != "bardo-aspd") -> setOf("Musical")
        b.id.startsWith("odalisca-") && (apoyo || b.id != "odalisca-battle") -> setOf("Whip")
        // Las oficiales del juego que son de un arma (v1.385); la de granadas empieza con la escopeta.
        else -> ARMAS_DE_LAS_OFICIALES[b.id].orEmpty()
    }

    private val ARMAS_DE_LAS_OFICIALES = mapOf("Gunslinger/revolver" to setOf("Revolver"), "Gunslinger/espingarda" to setOf("Shotgun"),
        "Gunslinger/granadeiro" to setOf("Shotgun", "Grenade"), "Bard/instrumento" to setOf("Musical"), "Dancer/chicote" to setOf("Whip"))

    /**
     * Si los puntos que sobran en la última clase pueden ir a [id] (v1.385; Angel, de la build de rifle: «creo esa no debería usar desesperado»): en una
     * build de un arma fija, solo a lo que sale con esa arma y no gasta las monedas de sus otras habilidades. Antes iban a cualquiera que el servidor
     * dejara subir: al Pistolero de rifle, a Desperado y a la ametralladora.
     */
    fun sirveDeRelleno(b: Build?, id: Int): Boolean {
        val armas = armasPreferidas(b, false)
        return armas.isEmpty() || (id !in ReglasHabilidades.gastanMoneda && armas.any { ReglasHabilidades.compatibleArma(id, it) })
    }

    fun avisos(b: Build?, arma: String?, apoyo: Boolean, t: TelemetriaCombate.Resumen?, sp: Long?, max: Long?, clase: Int? = null): List<String> {
        val out=ArrayList<String>()
        val preferidas=armasPreferidas(b,apoyo)
        // De Arquero (clase 3) todavía no puede usar instrumento ni látigo: el arco es lo que toca hasta ser Bardo o Bailarina.
        val antesDeSuArma = (clase == 3 || clase == 4004) && arma == "Bow" && preferidas.any { it == "Musical" || it == "Whip" }
        if(arma != null && arma!="Unknown" && preferidas.isNotEmpty() && arma !in preferidas && !antesDeSuArma)
            out += "Build y arma no coinciden: $arma; objetivo ${preferidas.joinToString()}."
        if(arma=="Unknown")out += "Arma sin identificar; compatibilidad pendiente."
        if(sp!=null && max!=null && max>0 && sp !in 0..max)out += "SP fuera de rango: conservar dato bruto; no usar para estimar autonomía."
        if(t!=null && t.segundos>=120 && sp!=null && max!=null && max>0 && sp in 0..max){
            val consumo=(t.spBaja-t.spSube)/t.segundos
            if(consumo>0.1)out += "SP neto −%.1f/min; autonomía lineal ≈ %.1f min si sigue el mismo ritmo (no coste por habilidad).".format(consumo*60,sp/consumo/60)
        }
        return out
    }
}
