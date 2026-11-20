package roidle.nucleo

/**
 * Lee `https://play.roclassicidle.com.br/Config.local.js`. Ahí el juego publica la dirección del
 * puente y la versión del protocolo; como corre por Cloudflare Tunnel, la dirección puede cambiar, así
 * que no se fija en el APK. Si algo no se encuentra, queda el valor conocido y se avisa.
 */
object ConfigDelJuego {
    const val URL = "https://play.roclassicidle.com.br/Config.local.js"

    data class Resultado(val config: ConfigServidor, val avisos: List<String>)

    fun leer(js: String): Resultado {
        val base = ConfigServidor()
        val avisos = ArrayList<String>()
        // Solo el bloque del servidor: desde `servers:` hasta el final del archivo.
        val servidor = js.substringAfter("servers", missingDelimiterValue = "")
        if (servidor.isEmpty()) avisos += "Config.local.js no trae la lista de servidores."

        fun cadena(clave: String): String? =
            Regex("""\b$clave\s*:\s*['"`]([^'"`]+)['"`]""").find(servidor)?.groupValues?.get(1)

        fun numero(clave: String): Long? =
            Regex("""\b$clave\s*:\s*(\d+)""").find(servidor)?.groupValues?.get(1)?.toLongOrNull()

        val proxy = cadena("socketProxy")
        val direccion = cadena("address")
        val puerto = numero("port")
        val version = numero("version")
        val clientType = numero("langtype")
        val packetver = numero("packetver")

        for ((nombre, valor) in listOf("socketProxy" to proxy, "address" to direccion, "port" to puerto, "packetver" to packetver)) {
            if (valor == null) avisos += "Config.local.js no trae $nombre; uso el conocido."
        }

        val config = ConfigServidor(
            proxy = proxy ?: base.proxy,
            direccion = direccion ?: base.direccion,
            puerto = puerto?.toInt() ?: base.puerto,
            version = version ?: base.version,
            clientType = clientType?.toInt() ?: base.clientType,
            packetver = packetver?.toInt() ?: base.packetver,
        )
        return Resultado(config, avisos)
    }
}
