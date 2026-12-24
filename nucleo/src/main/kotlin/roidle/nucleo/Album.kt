package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * El Álbum de Cartas (llegó el 25-nov-2026): cada carta registrada da su bono a todos los personajes de la cuenta, para
 * siempre, sin encajarla en nada. Registrar gasta 1 unidad de la mochila y no se deshace.
 *
 * Protocolo del cliente 2.0.0-20261125 (Online.js): se pide con CZ 4122 y llega por ZC 4123, ambos `[id][largo][JSON]`
 * con `v:1`. Lo que manda el servidor (`tipo`): `oi` (el álbum está; trae las registradas), `catalogo` (las 414 cartas
 * en partes: id, nombre, rareza «comum»/mini jefe/«mvp» y su bono `{tipo, valor}`), `estado` (lo de la cuenta tras
 * «abrir»: registradas, en la mochila, bloqueadas, bonos sumados e hitos) y `resultado` (de «registrarVarias» o
 * «resgatar», con el `pedido` que se mandó).
 *
 * Como el propio juego, al registrar todas solo marca las comunes: las de MVP y mini jefe son raras y valiosas y esas
 * las decide el jugador.
 */
class AlbumDeCartas {
    data class Bono(val tipo: String, val valor: Double, val cartas: Int = 1) {
        fun texto(): String = "${nombreDelBono(tipo)} +${numero(valor)}" + (if (cartas > 1) " ($cartas cartas)" else "")
    }
    data class Carta(val id: Int, val nombre: String, val rareza: String, val bono: Bono?) {
        val comun: Boolean get() = rareza == "comum"
    }
    data class Hito(val cartas: Int, val estado: String, val premio: String)
    data class Resultado(val acao: String, val ok: Boolean, val registradas: List<Int>, val recusas: List<String>, val causa: String?, val texto: String?)

    /** El servidor dijo que el álbum está disponible para esta cuenta. */
    var disponible = false
        private set
    private var versionDelServidor = ""
    var catalogo: Map<Int, Carta> = emptyMap()
        private set
    private var versionDelCatalogo = ""
    private val partes = HashMap<Int, JSONArray>()
    private var partesDe = 0
    private var partesVersion = ""
    /** Ya llegó el estado de la cuenta (tras «abrir»). */
    var conEstado = false
        private set
    var registradas: Set<Int> = emptySet()
        private set
    var total = 0
        private set
    var bloqueadas: Map<Int, String> = emptyMap()
        private set
    var bonos: List<Bono> = emptyList()
        private set
    var hitos: List<Hito> = emptyList()
        private set
    var ultimo: Resultado? = null
        private set

    val faltaCatalogo: Boolean get() = disponible && (catalogo.isEmpty() || (versionDelServidor.isNotEmpty() && versionDelCatalogo != versionDelServidor))

    /** Lee un paquete ZC 4123; devuelve su tipo («oi», «catalogo», «estado», «resultado») o null si no se entiende. */
    fun recibir(texto: String): String? {
        val o = runCatching { JSONObject(texto) }.getOrNull() ?: return null
        if (o.optInt("v") != 1) return null
        val tipo = o.optString("tipo").ifBlank { return null }
        when (tipo) {
            "oi" -> {
                disponible = true
                versionDelServidor = o.optString("catalogo", versionDelServidor)
                o.optJSONArray("registradas")?.let { registradas = enteros(it).toSet() }
            }
            "catalogo" -> {
                disponible = true
                val de = o.optInt("de", 1).coerceAtLeast(1)
                val parte = o.optInt("parte", 1).coerceAtLeast(1)
                val version = o.optString("versao")
                if (version != partesVersion || de != partesDe) { partes.clear(); partesVersion = version; partesDe = de }
                partes[parte] = o.optJSONArray("cartas") ?: JSONArray()
                if (partes.size < de) return "catalogo-parcial"
                val cartas = LinkedHashMap<Int, Carta>()
                for (n in partes.keys.sorted()) {
                    val a = partes.getValue(n)
                    for (i in 0 until a.length()) {
                        val c = a.optJSONObject(i) ?: continue
                        val id = c.optInt("id")
                        if (id <= 0 || id in cartas) continue
                        // Sin rareza no se da por común: una de MVP o mini jefe se gastaría sola. Así queda para que la decidas tú.
                        cartas[id] = Carta(id, c.optString("nome").ifBlank { "Carta $id" }, c.optString("raridade").ifBlank { "desconhecida" }, bono(c.optJSONObject("bonus")))
                    }
                }
                catalogo = cartas
                versionDelCatalogo = version
                partes.clear()
            }
            "estado" -> {
                disponible = true
                conEstado = true
                versionDelServidor = o.optString("catalogo", versionDelServidor)
                total = o.optInt("total", total)
                o.optJSONObject("registradas")?.let { r -> registradas = r.keys().asSequence().mapNotNull { it.toIntOrNull() }.filter { it > 0 }.toSet() }
                bloqueadas = o.optJSONObject("bloqueadasNaMochila")?.let { b -> b.keys().asSequence().mapNotNull { k -> k.toIntOrNull()?.let { it to b.optString(k) } }.toMap() } ?: emptyMap()
                bonos = o.optJSONArray("bonus")?.let { a -> (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { b -> bono(b)?.copy(cartas = b.optInt("cartas", 1).coerceAtLeast(0)) } } } ?: emptyList()
                hitos = o.optJSONArray("marcos")?.let { a -> (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { m ->
                    Hito(m.optInt("cartas"), m.optString("estado"), m.optJSONObject("premio")?.optString("nome").orEmpty()) }?.takeIf { it.cartas > 0 } } } ?: emptyList()
            }
            "resultado" -> {
                val r = Resultado(o.optString("acao"), o.optBoolean("ok", false),
                    o.optJSONArray("registradas")?.let { enteros(it) } ?: emptyList(),
                    o.optJSONArray("recusas")?.let { a -> (0 until a.length()).map { i -> a.optJSONObject(i)?.let { x -> x.optString("texto").ifBlank { x.optString("causa") } } ?: a.optString(i) }.filter { it.isNotBlank() } } ?: emptyList(),
                    o.optString("causa").ifBlank { null }, o.optString("texto").ifBlank { null })
                ultimo = r
                registradas = registradas + r.registradas
                if (r.acao == "resgatar" && r.ok) o.optInt("marco").takeIf { it > 0 }?.let { m -> hitos = hitos.map { if (it.cartas == m) it.copy(estado = "resgatado") else it } }
            }
            else -> return null
        }
        return tipo
    }

    /**
     * Las cartas que se registran solas: comunes, sueltas en la mochila (no encajadas), que el álbum aún no tiene y que el
     * servidor no marcó como bloqueadas (trabadas, del personaje o premio único).
     */
    fun paraRegistrar(mochila: List<EnMochila>, guardar: Map<Int, Int> = emptyMap()): List<Int> {
        if (!disponible || !conEstado || catalogo.isEmpty()) return emptyList()
        val sueltas = mochila.filter { !it.equipado && it.cantidad > 0 }.groupBy { it.itemId }.mapValues { (_, l) -> l.sumOf { it.cantidad } }
        // [guardar] (v1.185): las que la build va a encajar ([Encaje.reservadas]) no se gastan; si sobran, sí.
        return sueltas.filter { (id, n) -> n > (guardar[id] ?: 0) }.keys
            .filter { id -> catalogo[id]?.comun == true && id !in registradas && id !in bloqueadas }.sorted()
    }

    /** Las de MVP o mini jefe (o sin rareza conocida) que tienes y el álbum no: esas no se gastan solas (lo decides tú). */
    fun rarasEnMochila(mochila: List<EnMochila>): List<Carta> {
        if (!disponible || catalogo.isEmpty()) return emptyList()
        return mochila.asSequence().filter { !it.equipado && it.cantidad > 0 }.map { it.itemId }.distinct()
            .mapNotNull { catalogo[it] }.filter { !it.comun && it.id !in registradas }.toList()
    }

    /**
     * Lo que el álbum suma al pegar y al recibir golpes (v1.190; punto 1.11 del plan): el % contra raza, tamaño y elemento, el daño
     * crítico y a distancia, y las reducciones. Los fijos (ATK, HIT, HP…) ya vienen en los números del servidor y no se suman otra vez.
     */
    fun efectos(): Efectos = efectosDe(bonos)

    /** Los hitos alcanzados con premio por reclamar (cuántas cartas pide cada uno). */
    fun hitosParaReclamar(): List<Int> = hitos.filter { it.estado == "disponivel" }.map { it.cartas }

    /** En una línea, para la pantalla y el diagnóstico. */
    fun resumen(): String {
        if (!disponible) return "Álbum de Cartas: el servidor aún no lo anunció."
        val cuantas = registradas.size
        val de = total.takeIf { it > 0 } ?: catalogo.size
        val b = bonos.take(6).joinToString(", ") { it.texto() } + if (bonos.size > 6) " y ${bonos.size - 6} más" else ""
        return "Álbum de Cartas: $cuantas/${if (de > 0) de else "?"} registradas" + (if (b.isNotEmpty()) " · bonos: $b" else "")
    }

    companion object {
        /** Un pedido al álbum (CZ 4122): «abrir», «catalogo», «registrarVarias» (hasta 30 ids) o «resgatar». */
        fun pedido(acao: String, extra: JSONObject.() -> Unit = {}): String = JSONObject().put("v", 1).put("acao", acao).apply(extra).toString()
        /** Como el cliente: hasta 30 cartas por pedido. */
        const val POR_PEDIDO = 30

        /** Las razas del álbum con el nombre que usan los datos del juego (el álbum dice «DemiHuman», el motor «Demihuman»). */
        private fun raza(r: String) = if (r == "DemiHuman") "Demihuman" else r
        private val TAMANOS = listOf("Small", "Medium", "Large")
        private val ELEMENTOS = listOf("Neutral", "Water", "Earth", "Fire", "Wind", "Poison", "Holy", "Dark", "Ghost", "Undead")

        fun efectosDe(bonos: List<Bono>): Efectos {
            val razas = HashMap<String, Int>(); val rrazas = HashMap<String, Int>()
            val tam = IntArray(3); val rtam = IntArray(3); val elem = IntArray(10); val relem = IntArray(10)
            var critico = 0; var distancia = 0; var resistDist = 0
            for (b in bonos) {
                val v = Math.round(b.valor).toInt()
                if (v == 0) continue
                val base = b.tipo.substringBefore(':')
                val det = b.tipo.substringAfter(':', "")
                when (base) {
                    "danoRaca" -> if (det.isNotEmpty()) razas.merge(raza(det), v, Int::plus)
                    "recebidoRaca" -> if (det.isNotEmpty()) rrazas.merge(raza(det), v, Int::plus)
                    "danoTamanho" -> TAMANOS.indexOf(det).takeIf { it >= 0 }?.let { tam[it] += v }
                    "recebidoTamanho" -> TAMANOS.indexOf(det).takeIf { it >= 0 }?.let { rtam[it] += v }
                    "danoElemento" -> ELEMENTOS.indexOf(det).takeIf { it >= 0 }?.let { elem[it] += v }
                    "recebidoElemento", "resistElemento" -> ELEMENTOS.indexOf(det).takeIf { it >= 0 }?.let { relem[it] += v }
                    "danoCritico" -> critico += v
                    "danoDistancia" -> distancia += v
                    "resistDistancia" -> resistDist += v
                }
            }
            return Efectos(raza = razas, rraza = rrazas, tam = tam.toList(), rtam = rtam.toList(), elem = elem.toList(), relem = relem.toList(),
                critDanoPct = critico, distPct = distancia, rdist = resistDist)
        }

        private fun enteros(a: JSONArray): List<Int> = (0 until a.length()).map { a.optInt(it) }.filter { it > 0 }.distinct()
        private fun bono(o: JSONObject?): Bono? {
            o ?: return null
            val tipo = o.optString("tipo").ifBlank { return null }
            val valor = o.optDouble("valor", Double.NaN).takeIf { !it.isNaN() } ?: return null
            return Bono(tipo, valor)
        }
        private fun numero(v: Double): String = if (v == Math.floor(v)) v.toLong().toString() else "%.2f".format(v).trimEnd('0').trimEnd(',', '.')

        private val NOMBRES = mapOf(
            "atk" to "ATQ", "matk" to "MATQ", "crit" to "Crítico", "danoCritico" to "Daño crítico %", "danoDistancia" to "Daño a distancia %",
            "hp" to "HP máx.", "sp" to "SP máx.", "hit" to "Precisión", "flee" to "Esquiva", "esquivaPerfeita" to "Esquiva perfecta",
            "def" to "DEF", "mdef" to "MDEF", "resistDistancia" to "Resistencia a distancia %", "regenHp" to "Recuperación de HP",
            "regenSp" to "Recuperación de SP", "roubaHp" to "Robo de HP %",
            "danoRaca" to "Daño contra", "criticoRaca" to "Crítico contra", "danoTamanho" to "Daño contra tamaño", "danoElemento" to "Daño contra elemento",
            "resistElemento" to "Resistencia a", "recebidoRaca" to "Menos daño de", "recebidoElemento" to "Menos daño de", "recebidoTamanho" to "Menos daño de tamaño",
            "resistStatus" to "Resistencia a",
        )
        /** El bono en palabras («danoRaca:demi-humano» → «Daño contra demi-humano»). */
        fun nombreDelBono(tipo: String): String {
            val base = tipo.substringBefore(':')
            val detalle = tipo.substringAfter(':', "")
            val n = NOMBRES[base] ?: base
            return if (detalle.isNotEmpty()) "$n $detalle" else n
        }
    }
}

/** [this] con los bonos del álbum de su cuenta ([AlbumDeCartas.efectos]); sin álbum o sin su estado, igual. */
fun Luchador.conAlbum(album: AlbumDeCartas?): Luchador {
    val a = album?.takeIf { it.conEstado }?.efectos() ?: return this
    return if (a.vacio) this else copy(efectos = efectos + a, album = a)
}

/**
 * Farmear cartas para el Álbum (v1.179, Angel: «añade una opción para que farmen automáticamente las cartas, así como las misiones de
 * pase, ya que ahorita hay evento y dropean más rápido»). Como el pase: un monstruo a la vez con todo el grupo, en el mapa donde más
 * rápido lo matan sin riesgo y cazando solo a ese. Las cartas son las comunes del Álbum que a alguno del grupo le faltan: ni registradas
 * en su cuenta ni en su mochila (las comunes se registran solas al caer). Las de MVP y mini jefe no: son de jefes (el bot no los caza) y
 * no se registran solas.
 */
object PilotoDeCartas {
    /** Una carta que farmear: el monstruo que más la suelta, su probabilidad (por 10 000) y quiénes del grupo la necesitan. */
    data class Objetivo(val carta: Int, val mobId: Int, val chance: Int, val quienes: List<String>,
                        /** Cuántos de [quienes] la quieren para su arma (v1.342; [CartasDeArma]). */
                        val paraArma: Int = 0)

    /** Las comunes del [catalogo] del álbum que a uno le faltan: ni en sus [registradas] ni en su [mochila]. */
    fun faltan(catalogo: Map<Int, AlbumDeCartas.Carta>, registradas: Set<Int>, mochila: List<EnMochila>): Set<Int> {
        val tiene = mochila.filter { it.cantidad > 0 }.map { it.itemId }.toSet()
        return catalogo.values.filter { it.comun && it.id !in registradas && it.id !in tiene }.map { it.id }.toSet()
    }

    /**
     * Las cartas que se pueden farmear ahora: por cada una que le falta a alguien de [porPersonaje] (quien → las que le faltan), el monstruo
     * que más la suelta, sin jefes ni [descartados], que viva en algún mapa que ya abre para [nivelMin]. Ordenadas por cuántos la necesitan
     * por su probabilidad (casi todas caen al 0,01 %: lo que decide es cuántos de su monstruo se matan por hora, y eso lo simula quien
     * la elige para cada una; este orden solo desempata). [deArma]: las que cada uno quiere para su arma (v1.342).
     */
    fun candidatos(porPersonaje: Map<String, Set<Int>>, nivelMin: Int, datos: DatosDelJuego, catalogo: Catalogo?, descartados: Set<Int>,
                   deArma: (String) -> Set<Int> = { emptySet() }): List<Objetivo> {
        val quienesPorCarta = HashMap<Int, MutableList<String>>()
        porPersonaje.forEach { (q, cs) -> cs.forEach { quienesPorCarta.getOrPut(it) { ArrayList() } += q } }
        if (quienesPorCarta.isEmpty()) return emptyList()
        val deCadaArma = porPersonaje.keys.associateWith(deArma)
        val abiertos = HashMap<Int, Boolean>()
        fun vive(mob: Int): Boolean = abiertos.getOrPut(mob) {
            datos.mapas.any { (id, i) -> i.spawn.any { it.first == mob } && AccesoDelGrupo.entran(id, nivelMin, datos, catalogo) } ||
                catalogo?.mapas?.any { mp -> mp.nivelQueAbre <= nivelMin && mp.monstruos.any { it.id == mob } } == true
        }
        val porCarta = HashMap<Int, Objetivo>()
        for ((mid, m) in datos.monstruos) {
            if (m.jefe || mid in descartados) continue
            for ((item, ch) in m.drops) {
                val quienes = quienesPorCarta[item] ?: continue
                if (ch <= 0 || (porCarta[item]?.chance ?: 0) >= ch || !vive(mid)) continue
                porCarta[item] = quienes.distinct().let { q -> Objetivo(item, mid, ch, q, q.count { item in deCadaArma[it].orEmpty() }) }
            }
        }
        return porCarta.values.sortedWith(compareByDescending<Objetivo> { it.quienes.size.toDouble() * it.chance }.thenBy { it.carta })
    }

    /**
     * Cartas útiles por hora: probabilidad × abates por hora de su monstruo × la parte del grupo ([enGrupo] personajes) que la necesita (la que
     * cae le toca a uno: si ya la tiene, no sirve; no se puede pasar a otro).
     */
    fun rinde(o: Objetivo, abatesHora: Double, enGrupo: Int): Double = probabilidad(o.chance) / 10000.0 * abatesHora * o.quienes.size / enGrupo.coerceAtLeast(1)

    /**
     * Lo que vale para elegirla (v1.342): como [rinde], con la que alguien quiere para su arma contada por [CartasDeArma.PESO] del álbum. Una
     * del álbum suma un poco a la cuenta; la del arma, de un 5 a un 12 % de EXP por hora mientras lleve esa arma.
     */
    fun vale(o: Objetivo, abatesHora: Double, enGrupo: Int): Double =
        rinde(o, abatesHora, enGrupo) * (o.quienes.size + (CartasDeArma.PESO - 1) * o.paraArma) / o.quienes.size.coerceAtLeast(1)

    /**
     * La carta de monstro común cae al 0,005 % por abate (guía del juego: 1 de cada 20.000; v1.185). El servidor no la publica (en
     * el Codex sale «rara») y los datos guardan 1 en 10.000: esa estimación se cambia por la de la guía. Los Elite (1 de cada 100
     * monstruos, con el triple de drop) suben el promedio un 2 %.
     */
    const val TASA_CARTA_COMUN = 0.5
    const val FACTOR_ELITE = 1.02
    /** La probabilidad por abate en diezmilésimas: la del servidor si la publica; si no (1 = la estimada), la de la guía. */
    fun probabilidad(chance: Int): Double = (if (chance <= 1) TASA_CARTA_COMUN else chance.toDouble()) * FACTOR_ELITE
}
