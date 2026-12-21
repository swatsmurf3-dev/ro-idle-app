package roidle.app

import roidle.caza.Almacenes
import roidle.caza.RedOkHttp
import roidle.nucleo.FuenteDeCasillas
import roidle.nucleo.MapaDeCasillas
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Los mapas de casillas (por dónde se camina) para ir hasta un NPC: se bajan una vez del mismo
 * lugar que el cliente del navegador (assets.roclassicidle.com.br/data/<mapa>.gat, unos 2 MB) y se
 * guardan compactos en el teléfono (unos 15 KB). La descarga va en su propio hilo.
 */
class CasillasDelJuego(almacenes: Almacenes, private val red: RedOkHttp) : FuenteDeCasillas {
    companion object { const val RAIZ = "https://assets.roclassicidle.com.br/data/" }

    private val carpeta = File(almacenes.carpeta, "casillas").apply { mkdirs() }
    private val listos = ConcurrentHashMap<String, MapaDeCasillas>()
    /**
     * Los que no se pudieron bajar: cuándo y cuántas veces seguidas. Se vuelve a probar a los 10 min, 20, 40… (hasta 2 h); el que no existe
     * (404), nunca. v1.211: antes un corte de red dejaba ese mapa a ciegas hasta reiniciar la app.
     */
    private val fallidos = ConcurrentHashMap<String, Pair<Long, Int>>()
    private val bajando = ConcurrentHashMap.newKeySet<String>()
    private val hilo = Executors.newSingleThreadExecutor()

    override fun casillas(mapa: String): MapaDeCasillas? {
        val n = limpio(mapa)
        listos[n]?.let { return it }
        if (fallo(n) || !bajando.add(n)) return null
        hilo.execute {
            try {
                val f = File(carpeta, "$n.cas")
                val m = (if (f.exists()) MapaDeCasillas.deBytes(f.readBytes()) else null) ?: run {
                    Registro.anotar("Bajo el mapa de casillas de $n para caminar hasta el NPC…")
                    val gat = MapaDeCasillas.deGat(red.bytes("$RAIZ$n.gat"))
                    f.writeBytes(gat.aBytes())
                    Registro.anotar("Mapa de casillas de $n listo (${gat.ancho}×${gat.alto}).")
                    gat
                }
                listos[n] = m
                fallidos.remove(n)
            } catch (e: Exception) {
                val noExiste = e.message == "HTTP 404"
                val veces = (fallidos[n]?.second ?: 0) + 1
                fallidos[n] = (if (noExiste) Long.MAX_VALUE else System.currentTimeMillis()) to veces
                Registro.anotar("No pude bajar el mapa de casillas de $n (${e.javaClass.simpleName} · ${e.message}); camino a ciegas" +
                    (if (noExiste) "." else " y vuelvo a probar en ${espera(veces) / 60_000} min."))
            } finally {
                bajando -= n
            }
        }
        return null
    }

    override fun fallo(mapa: String): Boolean = fallidos[limpio(mapa)]?.let { (en, veces) ->
        en == Long.MAX_VALUE || System.currentTimeMillis() - en < espera(veces)
    } == true

    private fun espera(veces: Int): Long = (10 * 60_000L shl (veces - 1).coerceIn(0, 4)).coerceAtMost(2 * 60 * 60_000L)

    fun cerrar() = hilo.shutdownNow()

    private fun limpio(mapa: String) = mapa.substringBefore('@').removeSuffix(".gat").lowercase().filter { it.isLetterOrDigit() || it == '_' }
}
