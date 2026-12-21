package roidle.servidor

import org.json.JSONArray
import org.json.JSONObject
import roidle.caza.Guardado
import roidle.nucleo.AlertasDeCuenta
import roidle.nucleo.Evento
import roidle.nucleo.TipoDeAlerta

/**
 * Lo que el juego dijo de una cuenta en el servidor (v1.311): alguien entró con ella desde otro lugar, la contraseña ya no sirve, la bloqueó…
 * Con las reglas del celular (Ajustes › Seguridad, v1.267): quedan las últimas [MAX] y se avisa lo mismo de la misma cuenta como mucho cada
 * 6 h. Se guarda como en el celular (`alertas` y `avisada:…`), para mostrarlo en el celular cuando llegue el puente (fase 11.3).
 */
object AlertasDelServidor {
    const val MAX = 20
    const val CADA = 6 * 60 * 60_000L

    data class Alerta(val cuando: Long, val tipo: TipoDeAlerta, val quien: String, val codigo: Int, val hasta: String = "")

    /**
     * Anota la alerta [e] de [quien] en [g]. Devuelve el título y el texto del aviso, o null si lo mismo de [quien] ya se avisó hace menos
     * de 6 h.
     */
    @Synchronized
    fun anotar(g: Guardado, e: Evento.AlertaDeCuenta, quien: String, ahora: Long = System.currentTimeMillis()): Pair<String, String>? {
        val lista = (listOf(Alerta(ahora, e.tipo, quien, e.codigo, e.hasta)) + alertas(g)).take(MAX)
        val clave = "avisada:${e.tipo.name}:${quien.trim().lowercase()}"
        val antes = g.getLong(clave, 0L)
        val avisar = ahora - antes >= CADA || ahora < antes
        val ed = g.edit().putString("alertas", escribir(lista))
        if (avisar) ed.putLong(clave, ahora)
        ed.apply()
        return if (avisar) AlertasDeCuenta.titulo(e.tipo, quien) to AlertasDeCuenta.consejo(e.tipo, e.hasta) else null
    }

    /** Lo que dijo el juego de las cuentas del servidor, lo último primero. */
    fun alertas(g: Guardado): List<Alerta> = try {
        val a = JSONArray(g.getString("alertas", null) ?: "[]")
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val tipo = TipoDeAlerta.entries.firstOrNull { it.name == o.optString("tipo") } ?: return@mapNotNull null
            Alerta(o.optLong("cuando"), tipo, o.optString("quien"), o.optInt("codigo"), o.optString("hasta"))
        }.take(MAX)
    } catch (x: Exception) { emptyList() }

    private fun escribir(lista: List<Alerta>): String = JSONArray().apply {
        for (a in lista) put(JSONObject().put("cuando", a.cuando).put("tipo", a.tipo.name).put("quien", a.quien).put("codigo", a.codigo).put("hasta", a.hasta))
    }.toString()
}
