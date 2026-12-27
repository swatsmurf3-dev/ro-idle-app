package roidle.nucleo

import org.json.JSONObject

/**
 * A quién sigue quien solo apoya (v1.392; Angel: «si tengo un sanador o otro tipo de soporte seleccionar específicamente a quién siga, o … que él se dedique
 * a recorrer el mapa dando buff»; «Agrega las 2»). Se elige para cada personaje en su ficha.
 */
sealed class AQuienSigue(val clave: String) {
    /** Sin elegir: al líder y, mientras alguien del grupo caza su propia zona («Farmear por mi cuenta»), los ronda. */
    object LoMejor : AQuienSigue("")
    object AlLider : AQuienSigue("lider")
    /** Va de uno en uno por el grupo dando los buffs ([RondaDeBuffs]). */
    object Rondar : AQuienSigue("ronda")
    /** Siempre a uno del grupo, por su nombre. */
    class A(val nombre: String) : AQuienSigue("=" + nombre)

    override fun equals(other: Any?) = other is AQuienSigue && other.clave.equals(clave, ignoreCase = true)
    override fun hashCode() = clave.lowercase().hashCode()
    override fun toString() = clave

    companion object {
        /** La elección guardada ([clave]); lo que no se entienda, sin elegir. */
        fun de(clave: String?): AQuienSigue = when {
            clave == null -> LoMejor
            clave == AlLider.clave -> AlLider
            clave == Rondar.clave -> Rondar
            clave.startsWith("=") && clave.length > 1 -> A(clave.substring(1).trim())
            else -> LoMejor
        }
    }
}

/**
 * Los buffs que el grupo le mantiene a cada uno (v1.392): cuáles da quien apoya según su lista del Bot, a quién, y cuáles tiene puestos o le faltan a cada
 * personaje según los iconos de estado que manda el servidor. Lo usan la ronda ([RondaDeBuffs]) y la ficha de cada personaje.
 */
object BuffsDelGrupo {
    /** El icono de estado (EFST, la tabla del cliente del juego) de cada buff que se reconoce puesto. */
    val ICONOS: Map<Int, Int> = Buffs.EFST + Actuaciones.EFST_CANCION + Actuaciones.EFST_DUO + mapOf(
        67 to 16, 68 to 17, CatalogoDeApoyo.ASSUMPTIO to 110, 255 to 60, 256 to 61, 462 to 156, 463 to 157, 464 to 158, 465 to 153)

    /** Los nombres (los del juego en español) de los que no están en [CatalogoDeApoyo.TABLA] ni en [Actuaciones.NOMBRES]. */
    val NOMBRES: Map<Int, String> = mapOf(68 to "Aspersio", 256 to "Providencia", 462 to "Kaizel", 463 to "Kaahi", 464 to "Kaupe", 465 to "Kaite")

    fun nombre(id: Int): String = NOMBRES[id] ?: Actuaciones.NOMBRES[id] ?: CatalogoDeApoyo.TABLA[id]?.nombre ?: Buffs.nombre(id)

    /**
     * Los que se quedan puestos unos minutos: de estos se puede decir que a alguien le faltan. No cuentan los que se gastan (Kyrie con los golpes,
     * Suffragium con el conjuro), las canciones (solo cerca de quien toca) ni la Devoción.
     */
    val DURAN: Set<Int> = setOf(Buffs.BENDICION, Buffs.AUMENTAR_AGI, Buffs.ANGELUS, Buffs.MAGNIFICAT, Buffs.GLORIA, Buffs.IMPOSITIO, CatalogoDeApoyo.ASSUMPTIO,
        Maestrias.ADRENALINA, Maestrias.MANEJO_PERFECTO, Maestrias.FUERZA_VIOLENTA)

    /** Uno del grupo, para saber si un buff es para él: su id en el juego, si es el líder y su tipo de arma (vacío: no se sabe). */
    data class Uno(val personajeId: Long, val lider: Boolean, val arma: String = "")

    /** Un buff que alguien le mantiene al grupo y a quién: a todos, al líder o a los [elegidos] (como lo dice su lista del Bot). */
    data class DeApoyo(val id: Int, val modo: String = "todos", val elegidos: Set<Long> = emptySet()) {
        /** Si es para [x]; [propio]: es quien lo da. */
        fun para(x: Uno, propio: Boolean = false): Boolean = when (modo) {
            "lider" -> x.lider
            "ambos" -> x.lider || propio
            "nominal" -> x.personajeId in elegidos
            else -> true
        } && (id != Maestrias.ADRENALINA || x.arma in CON_HACHA_O_MAZA)
    }

    private val CON_HACHA_O_MAZA = setOf("1hAxe", "2hAxe", "Mace", "2hMace")

    /** Los de los que se puede decir que faltan ([DURAN]) entre lo que da al grupo la lista de apoyo de [config]; [niveles]: lo que tiene aprendido. */
    fun queDa(config: JSONObject?, niveles: Map<Int, Int>): List<DeApoyo> {
        val lista = config?.optJSONObject("suporte")?.optJSONArray("lista") ?: return emptyList()
        return (0 until lista.length()).mapNotNull { lista.optJSONObject(it) }.mapNotNull { o ->
            val id = o.optInt("skillId", o.optInt("id", 0))
            if (id !in DURAN || (niveles[id] ?: 0) <= 0 || o.optString("destino") != "grupo" || o.opt("ativa") == false) return@mapNotNull null
            val d = o.optJSONObject("destinatarios")
            val membros = d?.optJSONArray("membros")?.let { a -> (0 until a.length()).map { a.optLong(it) }.toSet() }.orEmpty()
            DeApoyo(id, d?.optString("modo")?.ifBlank { null } ?: "todos", membros)
        }.distinctBy { it.id }
    }

    /** Si esa lista le da algo al grupo (también curar o una canción): a quien no le da nada a nadie, rondar no le sirve. */
    fun apoyaAlGrupo(config: JSONObject?): Boolean {
        val lista = config?.optJSONObject("suporte")?.optJSONArray("lista") ?: return false
        return (0 until lista.length()).any { i -> lista.optJSONObject(i)?.let { it.optString("destino") == "grupo" && it.opt("ativa") != false } == true }
    }

    /** Los que son para [x] y no tiene puestos ([activos]: sus iconos de estado). */
    fun faltan(da: List<DeApoyo>, x: Uno, activos: Set<Int>, propio: Boolean = false): List<Int> =
        da.filter { it.para(x, propio) && ICONOS.getValue(it.id) !in activos }.map { it.id }

    /** Los que tiene puestos, en el orden de [ICONOS]. */
    fun puestos(activos: Set<Int>): List<Int> = ICONOS.filterValues { it in activos }.keys.toList()

    /** Varios nombres seguidos: «Bendición, Gloria y Aumentar AGI». */
    fun nombres(ids: List<Int>): String = ids.map { nombre(it) }.let { l -> if (l.size < 2) l.joinToString() else l.dropLast(1).joinToString(", ") + " y " + l.last() }
}

/**
 * La ronda de quien solo apoya (v1.392; Angel: «no importa que no llegue a tiempo a darle los buffs … Pero sí que dé buffs a quien ya se les acabaron»): a quién
 * seguir ahora. Va primero con quien lleva más tiempo sin alguno de los buffs que él le da; con él se queda hasta que se los pone (el Bot del juego los da solo al
 * tenerlo cerca) y pasa al siguiente. Si a nadie le falta nada, da una vuelta por el grupo, un rato con cada uno, empezando por el que hace más que no visita.
 *
 * Solo decide: quién está en su mapa y qué le falta a cada uno se lo dice la app, y ella le escribe la elección al Bot ([EditarConfig.aQuienSigue]). Un objeto por
 * cada personaje que apoya.
 */
class RondaDeBuffs {
    /**
     * Uno del grupo que está en su mapa. [faltan]: los buffs que le tocan y no tiene puestos; null si no se sabe (no es de tus cuentas), y entonces se le visita
     * por turno. [lejos]: a cuántas celdas está; null si el juego no lo dijo.
     */
    data class Compa(val id: Long, val nombre: String, val lider: Boolean, val faltan: List<Int>?, val lejos: Int? = null)

    /** Con quién va ahora y los buffs que va a ponerle (vacío: de paso, no le falta nada que se sepa). */
    data class Destino(val id: Long, val nombre: String, val lider: Boolean, val faltan: List<Int>) {
        /** «va con Tadeo: le falta Bendición». */
        fun texto(): String = "va con $nombre" + when (faltan.size) { 0 -> ""; 1 -> ": le falta ${BuffsDelGrupo.nombre(faltan[0])}"; else -> ": le faltan ${BuffsDelGrupo.nombres(faltan)}" }
    }

    private var actual = 0L
    private var desde = 0L
    /** Cuándo llegó a su lado; null, todavía va. */
    private var llego: Long? = null
    /** Desde cuándo le falta cada buff a cada uno. */
    private val sinEl = HashMap<Long, HashMap<Int, Long>>()
    private val vistoPorPrimeraVez = HashMap<Long, Long>()
    private val visitado = HashMap<Long, Long>()
    private class NoEntra(val hasta: Long, val veces: Int)
    /** Los que no le entraron estando a su lado: ese buff, para él, se deja un rato. */
    private val noEntran = HashMap<Pair<Long, Int>, NoEntra>()
    /** Con quien no se pudo llegar: se le salta hasta entonces. */
    private val saltados = HashMap<Long, Long>()

    @Synchronized fun olvidar() { actual = 0L; sinEl.clear(); vistoPorPrimeraVez.clear(); visitado.clear(); noEntran.clear(); saltados.clear() }

    /** El juego dice que a ese no lo puede seguir ahora ([EstadoBot.elegidoFuera]): se le salta un rato. */
    @Synchronized fun noPuede(id: Long, ahora: Long) { saltados[id] = ahora + SALTAR_MS }

    /**
     * Con quién ir [ahora] entre [gente] (los de su mapa que no apoyan como él); null si no hay nadie. [conSp]: le alcanza el SP para dar buffs; sin él, lo que no
     * entre no cuenta como que no se puede.
     */
    @Synchronized fun siguiente(gente: List<Compa>, ahora: Long, conSp: Boolean = true): Destino? {
        gente.forEach { anotar(it, ahora) }
        val hay = gente.filter { (saltados[it.id] ?: 0L) <= ahora }
        val con = hay.firstOrNull { it.id == actual }
        if (con != null && seQueda(con, hay, ahora, conSp)) return destino(con, ahora)
        if (actual != 0L) { visitado[actual] = ahora; actual = 0L }
        // El que acaba de quedar sin poder alcanzarse ya no cuenta en esta vuelta.
        val quedan = hay.filter { (saltados[it.id] ?: 0L) <= ahora }
        val necesitan = quedan.mapNotNull { c -> desdeCuando(c, ahora)?.let { c to it } }
        val a = necesitan.sortedWith(compareBy({ it.second }, { -pendientes(it.first, ahora).size }, { it.first.lejos ?: Int.MAX_VALUE }, { it.first.id })).firstOrNull()?.first
            ?: quedan.filter { it.id != con?.id }.ifEmpty { quedan }.minWithOrNull(compareBy({ visitado[it.id] ?: 0L }, { it.lejos ?: Int.MAX_VALUE }, { it.id }))
            ?: return null
        actual = a.id; desde = ahora; llego = ahora.takeIf { a.lejos != null && a.lejos <= AL_LADO }
        return destino(a, ahora)
    }

    private fun destino(c: Compa, ahora: Long) = Destino(c.id, c.nombre, c.lider, pendientes(c, ahora))

    private fun anotar(c: Compa, ahora: Long) {
        vistoPorPrimeraVez.getOrPut(c.id) { ahora }
        val faltan = c.faltan ?: return
        val suyos = sinEl.getOrPut(c.id) { HashMap() }
        suyos.keys.retainAll(faltan.toSet())
        // El que ya tiene puesto vuelve a contar como los demás.
        noEntran.keys.removeAll { it.first == c.id && it.second !in faltan }
        for (b in faltan) if ((noEntran[c.id to b]?.hasta ?: 0L) > ahora) suyos.remove(b) else suyos.getOrPut(b) { ahora }
    }

    /** Lo que le falta y se le puede poner. */
    private fun pendientes(c: Compa, ahora: Long): List<Int> = c.faltan.orEmpty().filter { (noEntran[c.id to it]?.hasta ?: 0L) <= ahora }

    /** Desde cuándo necesita que vaya; null si no lo necesita. De quien no se sabe, cada [SIN_SABER_MS] (lo que duran los buffs). */
    private fun desdeCuando(c: Compa, ahora: Long): Long? =
        if (c.faltan == null) (visitado[c.id]?.plus(SIN_SABER_MS) ?: vistoPorPrimeraVez[c.id] ?: ahora).takeIf { it <= ahora }
        else pendientes(c, ahora).mapNotNull { sinEl[c.id]?.get(it) }.minOrNull()

    private fun seQueda(c: Compa, hay: List<Compa>, ahora: Long, conSp: Boolean): Boolean {
        val lleva = ahora - desde
        val alLado = llego ?: ahora.takeIf { if (c.lejos != null) c.lejos <= AL_LADO else lleva >= SIN_VERLO_MS }
        llego = alLado
        val pone = pendientes(c, ahora)
        if (pone.isNotEmpty() || c.faltan == null) {
            if (alLado == null) {
                if (lleva < LLEGAR_MS) return true
                saltados[c.id] = ahora + SALTAR_MS
                return false
            }
            if (ahora - alLado < (if (c.faltan == null) UN_RATO_MS else PONER_MS)) return true
            if (conSp) for (b in pone) {
                val veces = (noEntran[c.id to b]?.veces ?: 0) + 1
                noEntran[c.id to b] = NoEntra(ahora + if (veces == 1) NO_ENTRA_MS else NO_ENTRA_MAS_MS, veces)
                sinEl[c.id]?.remove(b)
            }
        }
        if (lleva < CAMBIO_MS || hay.size == 1) return true
        if (hay.any { it.id != c.id && desdeCuando(it, ahora) != null }) return false
        return if (alLado == null) lleva < LLEGAR_MS else ahora - alLado < PASEO_MS
    }

    companion object {
        /** A cuántas celdas ya está con él: en este servidor los buffs del grupo llegan a 14 (wiki del juego), y el Bot anda un poco detrás. */
        const val AL_LADO = 10
        /** Como mucho para llegar a uno; después se le salta [SALTAR_MS]. */
        const val LLEGAR_MS = 75_000L
        const val SALTAR_MS = 60_000L
        /** Sin saber dónde está, se cuenta como que llegó a esto. */
        const val SIN_VERLO_MS = 25_000L
        /** A su lado, para poner lo que le falta; lo que no entró en ese rato no se le puede poner, y se deja. */
        const val PONER_MS = 25_000L
        const val NO_ENTRA_MS = 180_000L
        const val NO_ENTRA_MAS_MS = 600_000L
        /** Con uno que no es de tus cuentas (no se sabe qué le falta), y cada cuánto se vuelve: lo que duran los buffs. */
        const val UN_RATO_MS = 15_000L
        const val SIN_SABER_MS = 240_000L
        /** De paso, cuando a nadie le falta nada. */
        const val PASEO_MS = 30_000L
        /** Entre un cambio y otro, por lo menos: cada uno es una config del Bot que se guarda en el servidor. */
        const val CAMBIO_MS = 8_000L
    }
}
