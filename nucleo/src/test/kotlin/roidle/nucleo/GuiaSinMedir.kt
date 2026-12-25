package roidle.nucleo

import org.json.JSONObject

/** Los datos con el equipo de las guías tal cual, sin lo medido delante ([EquipoMedido], v1.350): para probar las reglas con piezas que no cambian. */
object GuiaSinMedir {
    val datos: DatosDelJuego by lazy {
        val texto = DatosDelJuego::class.java.getResourceAsStream("/roidle/nucleo/juego.json")!!.bufferedReader().use { it.readText() }
        DatosDelJuego.desdeTexto(JSONObject(texto).apply { remove("equipoMedido") }.toString())
    }
}
