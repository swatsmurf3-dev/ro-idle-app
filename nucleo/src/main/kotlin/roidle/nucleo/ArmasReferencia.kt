package roidle.nucleo

import org.json.JSONObject

/**
 * Identificación de armas que no están en la wiki del servidor.
 * Datos de referencia externos, no una lista de drops ni tiendas de RO Classic Idle.
 * No se ejecutan scripts de objetos ni se habilitan ventas, compras o refinado por esta fuente.
 */
object ArmasReferencia {
    val objetos: Map<Int, DatosDelJuego.Objeto> by lazy {
        val texto = ArmasReferencia::class.java.getResourceAsStream("/roidle/nucleo/armas-referencia.json")
            ?.bufferedReader()?.use { it.readText() } ?: return@lazy emptyMap()
        val filas = JSONObject(texto).getJSONArray("armas")
        (0 until filas.length()).associate { i ->
            val a = filas.getJSONArray(i)
            val id = a.getInt(0)
            val clases = a.getJSONArray(8)
            val nombre = a.getString(1)
            id to DatosDelJuego.Objeto(id, nombre, nombre, "Arma", emptyList(),
                equipo = DatosDelJuego.Equipo("Weapon", a.getInt(3), false,
                    atk = a.getInt(4), armaTipo = a.getString(2), donde = a.getInt(6),
                    clases = List(clases.length()) { clases.getString(it) }, huecos = a.getInt(7),
                    nivelMinimo = a.getInt(5), genero = a.getString(9)))
        }
    }
}
