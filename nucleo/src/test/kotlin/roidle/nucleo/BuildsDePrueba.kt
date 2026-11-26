package roidle.nucleo

import org.json.JSONObject

/**
 * Builds fijas para las pruebas del reparto de puntos y del orden de habilidades: la guía de la comunidad tal como viene en
 * juego.json › builds y las del Pistolero tal como están en el código, sin la versión calculada que las reemplaza en la app
 * (esas cambian cuando se recalculan; lo que se prueba aquí es la mecánica).
 */
object BuildsDePrueba {
    private val crudo by lazy {
        JSONObject(DatosDelJuego::class.java.getResourceAsStream("/roidle/nucleo/juego.json")!!.bufferedReader().readText()).getJSONArray("builds")
    }
    fun deLaComunidad(id: String): Build = (0 until crudo.length()).map { crudo.getJSONObject(it) }.first { it.getString("id") == id }.let { Build.leer(it) }
    fun delPistolero(id: String): Build = BuildsPistolero.catalogo.first { it.id == id }
}
