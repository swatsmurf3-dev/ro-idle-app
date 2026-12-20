package roidle.nucleo

import org.json.JSONObject
import java.io.File

/**
 * `gradle -p nucleo tiersDeBuilds` (v1.298): calcula otra vez los tiers de las builds ([TiersDeBuilds.calcular], unos minutos) y los deja en
 * `src/main/resources/roidle/nucleo/tiers-de-builds.json`. Con `--args=--si-cambiaron`, solo si ya no están al día
 * ([TiersDeBuilds.diferencias]: cada build sola con los datos de ahora, unos segundos).
 */
fun main(args: Array<String>) {
    val archivo = File(args.firstOrNull { !it.startsWith("--") } ?: "src/main/resources/roidle/nucleo/tiers-de-builds.json")
    val d = DatosDelJuego.delRecurso()
    if ("--si-cambiaron" in args) {
        val antes = if (archivo.exists()) runCatching { TiersDeBuilds.leer(archivo.readText()) }.getOrNull() else null
        val dif = TiersDeBuilds.diferencias(antes, d)
        if (dif.isEmpty()) { println("Los tiers de las builds siguen al día."); return }
        println("Los tiers de las builds no están al día:")
        dif.take(10).forEach { println("- $it") }
    }
    val motor = DatosDelJuego::class.java.getResourceAsStream("/roidle/nucleo/juego.json")!!.bufferedReader().use { it.readText() }
        .let { JSONObject(it).optJSONObject("motor")?.toString().orEmpty() }
    val t0 = System.nanoTime()
    val t = TiersDeBuilds.calcular(d, motor) { println("Tiers: $it") }
    archivo.writeText(TiersDeBuilds.texto(t))
    println("Tiers de ${t.builds.size} builds en %.0f s → $archivo".format((System.nanoTime() - t0) / 1e9))
    t.builds.values.groupBy { it.sola.tier }.forEach { (k, v) -> println("Sola $k: ${v.size}") }
}
