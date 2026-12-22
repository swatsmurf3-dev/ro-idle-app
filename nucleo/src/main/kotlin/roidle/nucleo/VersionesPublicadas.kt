package roidle.nucleo

import org.json.JSONArray

/**
 * Las versiones de la app publicadas en Releases del repositorio (v1.204), para que se actualice sola. Cada merge a main compila el APK
 * y lo publica con la etiqueta «vN» y el archivo «ubaldo-vN.apk» (hasta la v1.320, «ro-idle-vN.apk»; sirve cualquier .apk): N es el
 * número de la corrida, el mismo `versionCode` del APK (su nombre es «1.N»).
 */
object VersionesPublicadas {
    /** Una versión publicada: su número, el id de su APK en GitHub (para bajarlo), el nombre y el tamaño del archivo. */
    data class Version(val numero: Int, val apkId: Long, val archivo: String, val tamano: Long) {
        /** Como se ve en la app («1.205»). */
        val nombre: String get() = "1.$numero"
    }

    /** El número de una etiqueta: «v205» → 205; «v1.205» o «1.205» → 205 (lo que va después del último punto). null si no es una. */
    fun numero(etiqueta: String): Int? = etiqueta.trim().removePrefix("v").removePrefix("V")
        .substringAfterLast('.').toIntOrNull()?.takeIf { it > 0 }

    /**
     * La versión más nueva de [json] (la respuesta de `GET /repos/{dueño}/{repo}/releases`) que es mayor que [instalada], con su APK ya
     * subido. Sin borradores ni pre-versiones. null si no hay una más nueva.
     */
    fun masNueva(json: String, instalada: Long): Version? {
        val lista = JSONArray(json)
        var mejor: Version? = null
        for (i in 0 until lista.length()) {
            val r = lista.optJSONObject(i) ?: continue
            if (r.optBoolean("draft") || r.optBoolean("prerelease")) continue
            val n = numero(r.optString("tag_name")) ?: continue
            if (n <= instalada || (mejor != null && n <= mejor.numero)) continue
            val archivos = r.optJSONArray("assets") ?: continue
            val apk = (0 until archivos.length()).mapNotNull { archivos.optJSONObject(it) }.firstOrNull {
                it.optString("name").endsWith(".apk", ignoreCase = true) && it.optLong("id") > 0 && it.optString("state", "uploaded") == "uploaded"
            } ?: continue
            mejor = Version(n, apk.getLong("id"), apk.optString("name"), apk.optLong("size"))
        }
        return mejor
    }
}
