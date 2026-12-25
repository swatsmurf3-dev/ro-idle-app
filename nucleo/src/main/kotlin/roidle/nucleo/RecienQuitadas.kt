package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * Lo que la app le quitó a cada personaje para ponerle otra pieza (v1.356): no se la vuelve a poner en [HORAS] horas. Lo que vale cada bono se mide en
 * el mapa donde caza y cambia un poco de uno a otro: dos piezas que rinden casi igual se quitaban el lugar una a la otra (SandSliner, la Correa de
 * Matyr y el Rosario: tres cambios en menos de una hora). Vuelve antes si su lugar queda vacío, si la pieza ya no es la misma (la refinaron, le
 * pusieron una carta) o si cambió su build o la fase de su build. El equipo según el mapa ([EquipoDelMapa]) no pasa por aquí: tiene su propia pausa,
 * y al salir de ese mapa lo de siempre vuelve enseguida.
 */
class RecienQuitadas {
    private data class Quitada(val personaje: String, val pieza: String, val para: String, val en: Long)

    private val quitadas = ArrayList<Quitada>()

    /** Sube con cada cambio (para saber cuándo guardar). */
    @Volatile var version = 0
        private set

    private fun quien(p: String) = p.trim().lowercase()

    /** La pieza con lo que la distingue de otra copia: refino, cartas y runas. */
    private fun firma(o: EnMochila) = "${o.itemId}+${o.refino}:${o.cartasPuestas.joinToString(",")}:${o.runas.map { "${it.id}=${it.valor}" }.sorted().joinToString(",")}"

    private fun para(build: Build?, nivel: Int) = "${build?.id.orEmpty()}|${build?.equipoEn(nivel)?.desde ?: 0}"

    /** Anota lo que [personaje] lleva puesto en las ranuras [donde] (máscara): sale para que entre otra pieza. */
    @Synchronized fun anotar(personaje: String, mochila: List<EnMochila>, donde: Int, build: Build?, nivel: Int, ahora: Long) {
        val p = quien(personaje)
        val salen = mochila.filter { it.equipado && it.puesto.toInt() and donde and RANURAS != 0 }
        quitadas.removeAll { ahora - it.en !in 0 until HORAS * 3_600_000L }
        for (o in salen) {
            val f = firma(o)
            quitadas.removeAll { it.personaje == p && it.pieza == f }
            quitadas += Quitada(p, f, para(build, nivel), ahora)
        }
        while (quitadas.size > MAXIMO) quitadas.removeAt(0)
        if (salen.isNotEmpty()) version++
    }

    /** Hasta cuándo no se le vuelve a poner [o] (de la mochila) a [personaje]; null = ya se puede. */
    @Synchronized fun hasta(personaje: String, o: EnMochila, mochila: List<EnMochila>, build: Build?, nivel: Int, datos: DatosDelJuego, ahora: Long): Long? {
        val p = quien(personaje)
        val q = quitadas.firstOrNull { it.personaje == p && it.pieza == firma(o) && it.para == para(build, nivel) } ?: return null
        val fin = q.en + HORAS * 3_600_000L
        if (ahora !in q.en until fin) return null
        val donde = datos.objeto(o.itemId)?.equipo?.donde ?: return null
        val puestos = mochila.filter { it.equipado }.fold(0) { m, x -> m or x.puesto.toInt() }
        // Un accesorio va en cualquiera de las dos ranuras: con una libre, vuelve.
        val vacio = if (donde == 136) puestos and 136 != 136 else puestos and donde == 0
        return if (vacio) null else fin
    }

    @Synchronized fun aTexto(): String = JSONArray().apply {
        for (q in quitadas) put(JSONObject().put("p", q.personaje).put("o", q.pieza).put("b", q.para).put("e", q.en))
    }.toString()

    @Synchronized fun cargar(t: String?) {
        if (t.isNullOrBlank()) return
        val a = try { JSONArray(t) } catch (_: Exception) { return }
        quitadas.clear()
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            if (o.optString("p").isBlank() || o.optString("o").isBlank()) continue
            quitadas += Quitada(o.optString("p"), o.optString("o"), o.optString("b"), o.optLong("e"))
        }
        version++
    }

    companion object {
        /** Lo que tarda en volver una pieza que la app quitó. */
        const val HORAS = 24
        private const val MAXIMO = 200
        /** Las ranuras de siempre (sin visuales ni munición). */
        private const val RANURAS = 0x3FF
    }
}
