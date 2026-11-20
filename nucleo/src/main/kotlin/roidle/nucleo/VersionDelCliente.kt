package roidle.nucleo

/**
 * El servidor de cuentas solo acepta la versión de la compilación actual del cliente (código 5 si no
 * coincide), y cambia con cada actualización del juego. El juego la publica en
 * `https://play.roclassicidle.com.br/versao-do-cliente.json`:
 *
 *     {"versao":"2.0.0-20261120030535","login":2611200305,"casca":"…"}
 *
 * `login` es el número que va en CA_LOGIN. Si falta, se saca de `versao` como lo hace el cliente
 * (`versaoDoCarimbo`: los 14 dígitos finales, del 3º al 12º).
 */
object VersionDelCliente {
    const val URL = "https://play.roclassicidle.com.br/versao-do-cliente.json"

    fun leer(json: String): Long? {
        Regex(""""login"\s*:\s*(\d+)""").find(json)?.groupValues?.get(1)?.toLongOrNull()?.let { if (it > 0) return it }
        val sello = Regex(""""versao"\s*:\s*"([^"]+)"""").find(json)?.groupValues?.get(1) ?: return null
        return desdeSello(sello)
    }

    /** Como `versaoDoCarimbo` del cliente. */
    fun desdeSello(sello: String): Long? {
        val digitos = Regex("""(\d{14})$""").find(sello)?.groupValues?.get(1) ?: return null
        return digitos.substring(2, 12).toLong().takeIf { it > 0 }
    }
}
