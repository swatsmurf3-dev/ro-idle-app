package roidle.nucleo

import org.json.JSONObject

/**
 * Portugués → español (de México) para lo que manda el servidor: misiones, nombres de monstruos y
 * mapas, el estado del bot. Es el mismo traductor que armó la wiki en español
 * (herramientas/traductor.py, tablas en juego.json `traduccion`): frases fijas primero, luego
 * palabra por palabra con glosario y reglas de terminación; los nombres propios quedan igual.
 * Los nombres de monstruos y mapas conocidos se toman de la wiki ya traducida.
 */
class Traductor(
    private val frases: List<Pair<String, String>>,
    private val palabras: Map<String, String>,
    private val glosario: Map<String, String>,
    private val finales: List<Pair<String, String>>,
) {
    private val letra = "A-Za-zÀ-ÿ"
    private val patronFrases: Regex? = frases.takeIf { it.isNotEmpty() }?.joinToString("|") { (k, _) ->
        (if (k.first().isLetter()) "(?<![$letra])" else "") + Regex.escape(k) + (if (k.last().isLetter()) "(?![$letra])" else "")
    }?.let { Regex(it) }
    private val mapaFrases = frases.toMap()
    private val patronPalabra = Regex("[$letra]+(?:-[$letra]+)*")
    private val portugues = Regex("[ãõçêôâ]|ção|ões|dade|ável|ível|agem|nh|ss|eiro|eira|[a-z]{3}am$|[a-z]{3}ais$")
    private val cache = HashMap<String, String>()

    // Límites de palabra con letras acentuadas. Sin (?U) ni UNICODE_CHARACTER_CLASS: Android no los soporta.
    private val I = "(?<![A-Za-zÀ-ÿ])"
    private val D = "(?![A-Za-zÀ-ÿ])"

    private fun caso(original: String, t: String): String = when {
        t.isEmpty() -> t
        original.length > 1 && original == original.uppercase() && original != original.lowercase() -> t.uppercase()
        original.first().isUpperCase() -> t.first().uppercase() + t.substring(1)
        else -> t
    }

    private fun reglas(w: String): String {
        var low = w.lowercase()
        for ((pt, es) in finales) {
            if (low.endsWith(pt) && low.length > pt.length + 1) { low = low.dropLast(pt.length) + es; break }
        }
        if ("nh" in low) low = low.replace("nh", "ñ")
        if (low.endsWith("am") && low.length > 4) low = low.dropLast(2) + "an"
        return low.replace("ç", "z").replace("ss", "s").replace("õ", "o").replace("ã", "a").replace("ê", "e").replace("ô", "o").replace("â", "a")
    }

    fun palabra(w: String): String {
        val low = w.lowercase()
        glosario[low]?.let { return caso(w, it) }
        palabras[low]?.let { return caso(w, it) }
        for (corte in 1..2) {
            val base = low.dropLast(corte)
            if (low.endsWith(if (corte == 1) "s" else "es") && base.length > 2) {
                val sing = glosario[base] ?: continue
                if (' ' in sing) break
                val plural = (sing + if (sing.last() in "aeiouáéó") "s" else "es").replace("zes", "ces").replace("ións", "iones").replace("iónes", "iones")
                return caso(w, plural)
            }
        }
        if ('-' in w) return w.split('-').joinToString("-") { palabra(it) }
        if (!portugues.containsMatchIn(low)) return w
        return caso(w, reglas(w))
    }

    fun texto(t: String?): String {
        if (t.isNullOrEmpty()) return t ?: ""
        cache[t]?.let { return it }
        val sb = StringBuilder()
        var pos = 0
        fun palabras(trozo: String) = patronPalabra.replace(trozo) { palabra(it.value) }
        patronFrases?.findAll(t)?.forEach { m ->
            if (m.range.first < pos) return@forEach
            sb.append(palabras(t.substring(pos, m.range.first)))
            sb.append(mapaFrases[m.value] ?: m.value)
            pos = m.range.last + 1
        }
        sb.append(palabras(t.substring(pos)))
        var r = sb.toString()
        // Los mismos ajustes de gramática que el traductor de la wiki.
        r = Regex(I + "([Aa]) (?!cada" + D + "|partir" + D + "|ela" + D + "|ele" + D + "|uma?" + D + "|[A-Z][a-z]*[^a\\s]" + D + ")([A-Za-záéíóúñÁÉÍÓÚ][a-záéíóúñ]*(?:a|ad|ión|ción|aje|ana))" + D)
            .replace(r) { (if (it.groupValues[1] == "A") "La " else "la ") + it.groupValues[2] }
        r = Regex(I + "(?:el|la) (su|sus)" + D).replace(r) { it.groupValues[1] }
        r = Regex(I + "(?:El|La) (su|sus)" + D).replace(r) { it.groupValues[1].replaceFirstChar { c -> c.uppercase() } }
        r = Regex(I + "(?:los|las) sus" + D).replace(r, "sus")
        r = Regex(I + "de el" + D).replace(r, "del")
        r = Regex(I + "a el" + D).replace(r, "al")
        r = Regex(I + "De el" + D).replace(r, "Del")
        if (cache.size < 5000) cache[t] = r
        return r
    }

    companion object {
        fun leer(o: JSONObject?): Traductor? {
            o ?: return null
            fun mapa(k: String) = o.optJSONObject(k)?.let { m -> m.keys().asSequence().associateWith { m.getString(it) } } ?: emptyMap()
            val frases = mapa("frases").entries.map { it.key to it.value }.sortedByDescending { it.first.length }
            val finales = o.optJSONArray("finales")?.let { a -> (0 until a.length()).map { a.getJSONArray(it).let { p -> p.getString(0) to p.getString(1) } } } ?: emptyList()
            return Traductor(frases, mapa("palabras"), mapa("glosario"), finales)
        }
    }
}

/**
 * Traduce lo que manda el servidor usando también los nombres ya traducidos de la wiki. Desde la v1.242, primero como el propio juego
 * en español ([oficial]: su catálogo, con el algoritmo del cliente): «Cazar 20 Lunatic», «Prueba de Vocación: Espadachín». Lo que el
 * juego deja en portugués lo sigue traduciendo el traductor de la app, como antes.
 */
class TraducirServidor(private val datos: DatosDelJuego, private val oficial: () -> CatalogoOficial? = { CatalogoOficial.compartido }) {
    private val tr = datos.traductor
    private val monstruoPorNombre: Map<String, String> by lazy {
        datos.monstruos.values.associate { sinAcentos(it.nombrePt) to it.nombre }
    }
    private val objetoPorNombre: Map<String, String> by lazy {
        datos.objetos.associate { sinAcentos(it.nombrePt) to it.nombre }
    }

    /**
     * Nombre del objeto en portugués → su id (v1.216), para los objetivos que no traen el id: tal cual (en minúsculas) y sin acentos. Con
     * dos del mismo nombre, el que vende una tienda; si no, el que no es equipo (una misión pide la «Maçã», no la «Maça»); si no, el de
     * menor id.
     */
    private val idPorNombre: Pair<Map<String, Int>, Map<String, Int>> by lazy {
        val enTienda = datos.tiendas.flatMap { it.items.keys }.toSet()
        val equipo = setOf("Arma", "Equipo", "Armadura", "Carta", "Munición", "Equipo de mascota", "Accesorio de mascote")
        val exacto = HashMap<String, Int>(); val llano = HashMap<String, Int>()
        datos.objetos.filter { it.nombrePt.isNotBlank() }.sortedWith(compareBy({ it.id !in enTienda }, { it.tipo in equipo }, { it.id })).forEach { o ->
            exacto.putIfAbsent(o.nombrePt.trim().lowercase(), o.id); llano.putIfAbsent(sinAcentos(o.nombrePt.trim()), o.id)
        }
        exacto to llano
    }

    /**
     * El objeto que pide entregar un objetivo que no trae su id (v1.216): los cursos del Eden mandan solo el texto, «Entregar 1 Molho Doce
     * (compre na loja Ingredientes, em Comodo)». Sin el id el piloto no lo compraba ni lo cazaba, no se contaba en la mochila y la tienda
     * vendía lo ya juntado. Se busca el nombre más largo que sea de un objeto («Cubo de Gelo para o Mestre» → «Cubo de Gelo»). null si
     * el texto no es de entregar o juntar, o si no se reconoce el objeto.
     */
    fun objetoDelTexto(t: String): Int? {
        val m = VERBO_DE_ENTREGA.find(t.substringBefore('(').trim().trimEnd('.', '!', ';', ':', ',').trim()) ?: return null
        val palabras = m.groupValues[1].trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val (exacto, llano) = idPorNombre
        for (n in palabras.size downTo 1) {
            val nombre = palabras.take(n).joinToString(" ")
            (exacto[nombre.lowercase()] ?: llano[sinAcentos(nombre)])?.let { return it }
        }
        return null
    }

    fun texto(t: String?): String = t?.let { oficial()?.traducir(it) } ?: tr?.texto(t) ?: (t ?: "")

    fun monstruo(id: Int?, nombre: String?): String =
        id?.let { datos.monstruos[it]?.nombre } ?: nombre?.let { monstruoPorNombre[sinAcentos(it)] } ?: texto(nombre)

    fun mapa(id: String?, nombre: String?): String =
        id?.let { datos.mapas[it.substringBefore('@').removeSuffix(".gat")]?.nombre } ?: texto(nombre)

    /** «5x Poção Vermelha» → «5x Poción Roja»; si no es un objeto conocido, se traduce como texto. */
    fun recompensa(r: String): String {
        val m = Regex("^(\\d+x?\\s+)(.+)$").find(r) ?: return texto(r)
        val nombre = m.groupValues[2]
        return m.groupValues[1] + (objetoPorNombre[sinAcentos(nombre)] ?: texto(nombre))
    }

    fun misiones(l: ListaDeMisiones): ListaDeMisiones = l.copy(misiones = l.misiones.map { mi ->
        mi.copy(
            nombre = texto(mi.nombre), descripcion = texto(mi.descripcion), npc = mi.npc?.let { texto(it) }, rechazo = mi.rechazo?.let { texto(it) },
            recompensas = mi.recompensas.map { recompensa(it) },
            // El objeto de un «Entregar N …» sin id (los cursos del Eden), del texto en portugués antes de traducirlo (v1.216).
            objetivos = mi.objetivos.map { o -> o.copy(texto = texto(o.texto), mapaNombre = mapa(o.mapa, o.mapaNombre), itemId = o.itemId ?: objetoDelTexto(o.texto)) },
        )
    })

    fun catalogo(c: Catalogo): Catalogo = Catalogo(
        c.mapas.map { m -> m.copy(nombre = mapa(m.id, m.nombre), monstruos = m.monstruos.map { it.copy(nombre = monstruo(it.id, it.nombre)) }) },
        c.expDesde, c.expTasas, c.jugadores, c.nivel, c.mapaActual, c.pracas, c.medida,
    )

    fun bot(b: EstadoBot): EstadoBot = b.copy(
        objetivo = b.objetivo?.let { monstruo(null, it) },
        mapaNombre = b.mapaNombre?.let { mapa(b.mapa, it) },
        monstruos = b.monstruos?.map { it.copy(nombre = monstruo(it.especie, it.nombre)) },
        pociones = b.pociones?.map { it.copy(nombre = objetoPorNombre[sinAcentos(it.nombre)] ?: datos.objeto(it.id)?.nombre ?: texto(it.nombre)) },
        skills = b.skills?.map { it.copy(nombre = texto(it.nombre)) },
    )

    private companion object {
        /** «Entregar 1 Molho Doce», «Junte e entregue 10 Jellopy», «Traga 5× Pena»: el verbo, la cantidad y (lo que queda) el objeto. */
        val VERBO_DE_ENTREGA = Regex("""(?i)^(?:junte e entregue|entregar|entregue|traga|trazer|junte|juntar|colete|coletar|consiga|conseguir|obtenha|obter|leve|levar|re[uú]na|reunir|recolha|recolher)\s+\d+\s*[x×]?\s+(.+)$""")
    }
}
