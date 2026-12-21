package roidle.caza

/** La versión que se muestra, sin depender de BuildConfig (que AGP 8 ya no genera solo). En la caza desde la v1.307. */
object BuildConfigLite {
    var version: String = "?"

    /** Dónde corre la app, para el User-Agent: «Android» en el celular (como siempre); el servidor dirá el suyo. */
    var plataforma: String = "Android"

    /** Cómo se presenta la app al juego: «RoIdleApp/1.306 (Android)». */
    val agente: String get() = "RoIdleApp/$version ($plataforma)"
}
