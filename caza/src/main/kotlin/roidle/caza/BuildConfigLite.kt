package roidle.caza

/** La versión que se muestra, sin depender de BuildConfig (que AGP 8 ya no genera solo). En la caza desde la v1.307. */
object BuildConfigLite {
    var version: String = "?"

    /** Dónde corre la app, para el User-Agent: «Android» en el celular (como siempre); el servidor dirá el suyo. */
    var plataforma: String = "Android"

    /** Cómo se presenta la app al juego: se identifica como un navegador Chrome legítimo. */
    val agente: String get() = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/159.0.0.0 Safari/537.36"
}
