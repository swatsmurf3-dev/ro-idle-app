package roidle.nucleo

import org.json.JSONObject

/**
 * La traducción oficial del juego en el teléfono (v1.242): el catálogo que baja el cliente (`i18n/es/catalogo.json.gz` de la copia del
 * cliente; `herramientas/wiki-oficial.py` lo deja en `roidle/nucleo/catalogo-es.json`) y la manera en que el cliente lo usa
 * (`traduzir` y `buscar` de Online.js; la misma que `herramientas/catalogo_oficial.py`). Con él lo que manda el servidor en
 * portugués (misiones, la historia, lo que dicen los NPC, los avisos) sale como lo ve quien juega en español.
 *
 * El catálogo trae «exatos» (portugués → español, texto por texto) y «modelos» (frases con huecos: «"{0}" aceita ({1} de {2}).»).
 * Se busca así, como el cliente:
 *  1. el texto exacto (los espacios seguidos cuentan como uno);
 *  2. el primer modelo que calce (los de más letras fuera de los huecos primero; a igualdad, el más largo), con cada hueco traducido a
 *     su vez, salvo los «cru» (que van tal cual) y los números;
 *  3. por segmentos: partido por «·», «|», «:», paréntesis, corchetes, «/», «×» y los números, cada parte con letras tiene que estar en
 *     los exactos (o ser un nombre propio, que queda igual);
 *  4. por lista: partido por «, » o « + »/« - », con tres partes o más (o «5x …»).
 * Hasta 4 niveles de huecos dentro de huecos. Si nada calza, el juego muestra el texto en portugués tal cual: [traducir] da null.
 *
 * Los espacios son los de JavaScript (`\s` del cliente): el `\s` de Java solo conoce los ASCII.
 */
class CatalogoOficial private constructor(private val exatos: Map<String, String>, private val modelos: List<Modelo>) {

    val textos: Int get() = exatos.size
    val cuantosModelos: Int get() = modelos.size

    private class Modelo(val pt: String, val destino: String, val cru: Set<Int>, val grupos: List<List<Int>>, val regex: Regex, val ancla: String, val letras: Int)

    private val cache = HashMap<String, String?>()

    /** [texto] (en portugués) como lo muestra el juego en español; null si el juego lo deja tal cual. */
    fun traducir(texto: String?): String? {
        if (texto == null || texto.isBlank() || !LETRA.containsMatchIn(texto)) return null
        val t = normal(texto)
        synchronized(cache) { if (cache.containsKey(t)) return cache[t] }
        val r = buscar(t, 0)
        synchronized(cache) { if (cache.size >= 4000) cache.clear(); cache[t] = r }
        return r
    }

    private fun hueco(texto: String, prof: Int): String {
        val b = BORDES.matchEntire(texto) ?: return texto
        val medio = b.groupValues[2]
        if (medio.isEmpty() || NUMERO.matches(medio) || prof > PROFUNDIDAD || !LETRA.containsMatchIn(medio)) return texto
        val t = buscar(normal(medio), prof) ?: return texto
        return b.groupValues[1] + t + b.groupValues[3]
    }

    private fun rellenar(modelo: Modelo, m: MatchResult, prof: Int): String {
        val valores = HashMap<Int, String>()
        modelo.grupos.forEachIndexed { i, grupo -> grupo.forEachIndexed { j, n -> valores[n] = if (j == 0) m.groupValues[i + 1] else "" } }
        return HUECO.replace(modelo.destino) { x ->
            val n = x.groupValues[1].toInt()
            val v = valores[n] ?: return@replace ""
            if (n in modelo.cru) v else hueco(v, prof + 1)
        }
    }

    private fun porSegmentos(texto: String): String? {
        val partes = dividir(texto, SEGMENTOS)
        if (partes.size < 2) return null
        var alguna = false
        val out = StringBuilder()
        for (p in partes) {
            if (p.isEmpty()) continue
            val s = recortar(p)
            if (!LETRA.containsMatchIn(s)) { out.append(p); continue }
            val t = exatos[normal(s)]
            if (t == null) {
                if (NOMBRE_PROPIO.matches(s)) { out.append(p); continue }
                return null
            }
            alguna = true
            out.append(p.replaceFirst(s, t))
        }
        return if (alguna) out.toString() else null
    }

    private fun porLista(texto: String, prof: Int): String? {
        if (prof > PROFUNDIDAD) return null
        val partes = dividir(texto, LISTA)
        if (partes.size < 3 && !CANTIDAD_DELANTE.containsMatchIn(texto)) return null
        val out = StringBuilder()
        partes.forEachIndexed { k, p ->
            if (k % 2 == 1) { out.append(p); return@forEachIndexed }
            val c = recortar(p)
            if (c.isEmpty()) return null
            val pre = CANTIDAD_Y_RESTO.matchEntire(c)
            val prefijo = pre?.groupValues?.get(1) ?: ""
            val resto = pre?.groupValues?.get(2) ?: c
            if (!LETRA.containsMatchIn(resto)) { out.append(p); return@forEachIndexed }
            val t = buscar(normal(resto), prof + 1)
            if (t == null) {
                if (NOMBRE_PROPIO.matches(resto)) { out.append(p); return@forEachIndexed }
                return null
            }
            out.append(prefijo + t)
        }
        return out.toString()
    }

    private fun buscar(texto: String, prof: Int): String? {
        exatos[texto]?.let { return it }
        for (modelo in modelos) {
            if (modelo.ancla.isNotEmpty() && !texto.contains(modelo.ancla)) continue
            val m = modelo.regex.matchEntire(texto) ?: continue
            return rellenar(modelo, m, prof)
        }
        return porSegmentos(texto)?.takeIf { it.isNotEmpty() } ?: porLista(texto, prof)
    }

    companion object {
        private const val PROFUNDIDAD = 4
        /** Los espacios de JavaScript (`\s`): los del cliente. */
        private const val ESP = "[\\t\\n\\u000B\\f\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]"
        private const val NO_ESP = "[^\\t\\n\\u000B\\f\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]"
        private val LETRA = Regex("[A-Za-zÀ-ÖØ-öø-ÿ]")
        private val NOMBRE_PROPIO = Regex("[A-Z][A-Za-z'’.-]*(?: [A-Z][A-Za-z'’.-]*)*")
        private val BORDES = Regex("((?:$ESP|\\^[0-9a-fA-F]{6})*)([\\s\\S]*?)((?:$ESP|\\^[0-9a-fA-F]{6})*)")
        private val SEGMENTOS = Regex("($ESP*[·•|:()\\[\\]/×]$ESP*|$ESP*[-+]?[0-9][0-9.,]*%?$ESP*)")
        private val LISTA = Regex("(,$ESP+|$ESP+[+-]$ESP+)")
        private val NUMERO = Regex("[-+]?[0-9][0-9.,]*%?")
        private val HUECO = Regex("\\{([0-9]+)\\}")
        private val CANTIDAD_DELANTE = Regex("^[0-9][0-9.,]*x$ESP+")
        private val CANTIDAD_Y_RESTO = Regex("([0-9][0-9.,]*x$ESP+)([\\s\\S]+)")
        private val ESPACIOS = Regex("$ESP+")
        private val ACABA_SIN_ESPACIO = Regex("$NO_ESP$")
        private val EMPIEZA_SIN_ESPACIO = Regex("^$NO_ESP")

        /** Como el cliente (`normalizar`): los espacios seguidos cuentan como uno, sin los de los bordes. */
        fun normal(t: String): String = recortar(ESPACIOS.replace(t, " "))

        private fun esEspacio(c: Char) = c == '\t' || c == '\n' || c == '\u000B' || c == '\u000C' || c == '\r' || c == ' ' || c == ' ' ||
            c == ' ' || c in ' '..' ' || c == ' ' || c == ' ' || c == ' ' || c == ' ' || c == '　' || c == '﻿'

        private fun recortar(t: String): String = t.trim { esEspacio(it) }

        /** Como `re.split` de Python con un grupo: los trozos y, entre ellos, lo que los separa. */
        private fun dividir(texto: String, rx: Regex): List<String> {
            val out = ArrayList<String>()
            var pos = 0
            for (m in rx.findAll(texto)) {
                if (m.range.isEmpty()) continue
                out += texto.substring(pos, m.range.first)
                out += m.groupValues[1]
                pos = m.range.last + 1
            }
            out += texto.substring(pos)
            return out
        }

        private fun modelo(o: JSONObject, idioma: String): Modelo? {
            val pt = normal(o.optString("pt").takeIf { o.opt("pt") is String } ?: return null)
            val destino = o.opt(idioma) as? String ?: return null
            val cru = o.optJSONArray("cru")?.let { a -> (0 until a.length()).map { a.optInt(it) }.toSet() } ?: emptySet()
            // Los literales y los huecos alternados, como `re.split(r"\{(\d+)\}")`.
            val partes = ArrayList<String>()
            var pos = 0
            for (m in HUECO.findAll(pt)) { partes += pt.substring(pos, m.range.first); partes += m.groupValues[1]; pos = m.range.last + 1 }
            partes += pt.substring(pos)
            val literales = ArrayList<String>()
            val grupos = ArrayList<MutableList<Int>>()
            val rx = StringBuilder()
            for ((k, p) in partes.withIndex()) {
                if (k % 2 == 0) { literales += p; rx.append(Regex.escape(p).takeIf { p.isNotEmpty() } ?: ""); continue }
                val n = p.toInt()
                val antes = partes[k - 1]
                // Dos huecos juntos («{0}{1}»): el primero se lleva todo, el otro queda vacío.
                if (antes.isEmpty() && k > 1) { grupos.last() += n; continue }
                grupos += mutableListOf(n)
                val despues = partes.getOrElse(k + 1) { "" }
                rx.append(if (ACABA_SIN_ESPACIO.containsMatchIn(antes) || EMPIEZA_SIN_ESPACIO.containsMatchIn(despues)) "(.*?)" else "(.+?)")
            }
            if (grupos.isEmpty()) return null
            val letras = literales.joinToString("").count { LETRA.matches(it.toString()) }
            if (letras < 4) return null
            return Modelo(pt, destino, cru, grupos, Regex(rx.toString()), literales.maxByOrNull { it.length } ?: "", letras)
        }

        fun leer(o: JSONObject, idioma: String = "es"): CatalogoOficial? {
            if (o.optInt("v") != 1) return null
            val ex = o.optJSONObject("exatos") ?: return null
            val mo = o.optJSONArray("modelos") ?: return null
            val exatos = HashMap<String, String>(ex.length() * 2)
            for (k in ex.keys()) { val v = ex.opt(k) as? String ?: continue; if (v.isNotEmpty()) exatos[normal(k)] = v }
            val modelos = (0 until mo.length()).mapNotNull { i -> mo.optJSONObject(i)?.let { modelo(it, idioma) } }
                .sortedWith(compareBy({ -it.letras }, { -it.pt.length }))
            return CatalogoOficial(exatos, modelos)
        }

        fun desdeTexto(texto: String): CatalogoOficial? = try { leer(JSONObject(texto)) } catch (e: Exception) { null }

        /** El que viene con la app (roidle/nucleo/catalogo-es.json); null si no viene. */
        fun delRecurso(): CatalogoOficial? =
            CatalogoOficial::class.java.getResourceAsStream("/roidle/nucleo/catalogo-es.json")?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }?.let { desdeTexto(it) }

        private val carga = lazy { delRecurso() }
        private val empezada = java.util.concurrent.atomic.AtomicBoolean(false)

        /** El de la app, leído una sola vez (2,8 MB). Si todavía no está, lo lee ahora y espera: para lo que no corre en la pantalla. */
        val compartido: CatalogoOficial? get() = carga.value

        /** El de la app si ya está leído; si no, null y empieza a leerlo en segundo plano: para la pantalla, que no se trabe. */
        fun siEstaListo(): CatalogoOficial? = if (carga.isInitialized()) carga.value else { precargar(); null }

        /** Lo empieza a leer en segundo plano (al abrir la app y al arrancar la caza), para tenerlo antes de la primera misión. */
        fun precargar() {
            if (carga.isInitialized() || !empezada.compareAndSet(false, true)) return
            Thread { try { carga.value } catch (e: Throwable) { } }.apply { isDaemon = true; name = "catalogo-oficial" }.start()
        }
    }
}
