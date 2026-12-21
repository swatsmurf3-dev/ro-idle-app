package roidle.nucleo

import org.json.JSONObject

/**
 * El aviso de reinicio del servidor (ZC_RAGIDLE_REINICIO, 4008; v1.316). Antes de reiniciarse (el Server Save de cada día, una
 * actualización), el servidor dice cuándo vuelve y cada cuánto probar: `{v:1, voltarEmMs, tentarACadaMs, planoAteMs, validoPorMs}`. El
 * cliente del juego, si la conexión se cae mientras el aviso vale (`validoPorMs` desde que llegó), prueba a los `voltarEmMs` de la caída y
 * después cada `tentarACadaMs` (más hasta 1 s al azar, para que no entren todos juntos) hasta los `planoAteMs`; pasado eso, vuelve a su
 * espera de siempre (`lerAvisoDeReinicio`, `planoDaVolta`, `proximaTentativaDoPlano`).
 *
 * La app hacía solo su espera de siempre ([Sesion.ESPERAS]: 5 s, 15 s, 30 s, 1 min y después cada 2 min): tras un reinicio corto podía
 * quedarse hasta 2 min sin cazar con el servidor ya de vuelta. Ahora sigue el plan del servidor como el cliente.
 */
data class AvisoDeReinicio(val volverEnMs: Long, val probarCadaMs: Long, val planHastaMs: Long, val validoPorMs: Long) {

    /** El plan de la vuelta, desde [cortadaEn] (cuando se cayó la conexión). */
    fun plan(cortadaEn: Long): Plan = Plan(cortadaEn + volverEnMs, cortadaEn + planHastaMs, probarCadaMs)

    /** Si el aviso todavía vale en [ahora], llegado en [recibidoEn]. */
    fun vale(recibidoEn: Long, ahora: Long): Boolean = ahora - recibidoEn in 0..validoPorMs

    /**
     * La vuelta: el primer intento en [primero] y después cada [pasoMs] hasta [hasta]. [siguiente] da cuándo probar otra vez tras un
     * intento fallido en [ahora] (con [azar] ms de más), o null si ya pasó el plan.
     */
    data class Plan(val primero: Long, val hasta: Long, val pasoMs: Long) {
        fun siguiente(ahora: Long, azar: Long): Long? = (ahora + pasoMs + azar).takeIf { it <= hasta }
    }

    companion object {
        /** El paquete del servidor. */
        const val ZC = 4008

        /** Los límites del cliente (`boe`): cada valor se acota a su rango. */
        private val VOLVER = 0L..120_000L
        private val PROBAR = 1_000L..30_000L
        private val PLAN = 10_000L..300_000L
        private val VALIDO = 5_000L..600_000L

        /** Hasta cuánto al azar se suma a cada intento, como el cliente (`xoe`). */
        const val AZAR_MS = 1_000L

        /** Lee el aviso; null si no es la versión 1 o le falta un número (como el cliente, que lo descarta). */
        fun leer(texto: String): AvisoDeReinicio? {
            val j = try { JSONObject(texto) } catch (e: Exception) { return null }
            if (j.optInt("v") != 1) return null
            fun num(k: String, r: LongRange): Long? = j.optDouble(k, Double.NaN).takeIf { it.isFinite() }?.toLong()?.coerceIn(r)
            return AvisoDeReinicio(num("voltarEmMs", VOLVER) ?: return null, num("tentarACadaMs", PROBAR) ?: return null,
                num("planoAteMs", PLAN) ?: return null, num("validoPorMs", VALIDO) ?: return null)
        }
    }
}
