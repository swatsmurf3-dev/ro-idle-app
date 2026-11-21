package roidle.app

import android.content.Context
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
class CasillasDelJuego(context: Context, private val red: RedOkHttp) : FuenteDeCasillas {
    companion object { const val RAIZ = "https://assets.roclassicidle.com.br/data/" }

    private val carpeta = File(context.filesDir, "casillas").apply { mkdirs() }
    private val listos = ConcurrentHashMap<String, MapaDeCasillas>()
    private val fallidos = ConcurrentHashMap.newKeySet<String>()
    private val bajando = ConcurrentHashMap.newKeySet<String>()
    private val hilo = Executors.newSingleThreadExecutor()

    override fun casillas(mapa: String): MapaDeCasillas? {
        val n = limpio(mapa)
        listos[n]?.let { return it }
        if (n in fallidos || !bajando.add(n)) return null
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
            } catch (e: Exception) {
                fallidos += n
                Registro.anotar("No pude bajar el mapa de casillas de $n (${e.javaClass.simpleName} · ${e.message}); camino a ciegas.")
            } finally {
                bajando -= n
            }
        }
        return null
    }

    override fun fallo(mapa: String): Boolean = limpio(mapa) in fallidos

    fun cerrar() = hilo.shutdownNow()

    private fun limpio(mapa: String) = mapa.substringBefore('@').removeSuffix(".gat").lowercase().filter { it.isLetterOrDigit() || it == '_' }
}
