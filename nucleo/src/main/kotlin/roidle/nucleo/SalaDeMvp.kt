package roidle.nucleo

import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

/**
 * La Moneda de MVP y su Sala (v1.335; wiki del juego, «Sala de MVP», y sus notas de parche 1.0.8 y 1.1.1).
 *
 * En Prontera se usa la Moneda de MVP de la mochila y un menú ofrece los 5 MVP de la semana (los de la Plaza de MVP; cambian los lunes
 * a las 09:00 de Brasilia). Solo se puede llamar a los que viven en un mapa que el nivel del personaje ya abre. El elegido aparece en una
 * arena propia, con 30 minutos para vencerlo; la moneda se gasta recién cuando aparece (cancelar el menú no cuesta nada). Ahí el MVP
 * «luta sem a proteção do mundo aberto, com vida e força ajustadas para uma luta solo»: pega bastante menos y, en los más fuertes, tu
 * daño es mayor. El juego la pensó para un personaje del nivel 70 en adelante (o del nivel que abre el mapa del MVP, si es mayor). Quien
 * muere adentro puede revivir hasta 2 veces pagando 1.000.000 de zeny cada una: la app no lo paga, sale.
 *
 * Cuánto ajusta la Sala a cada MVP no está en los datos del juego (ni en la wiki ni en su motor). Por eso la app elige así:
 * - solo un MVP que el menú ofrece y que reconoce por su nombre;
 * - nunca uno al que sus ataques no hieren (los tres de elemento Fantasma contra un golpe neutro);
 * - con el nivel que indica el juego (70, o el que abre su mapa); con menos, solo si calcula que lo vence hasta con su fuerza del campo,
 *   que es bastante más que la de la Sala;
 * - nunca uno al que casi no le acierta (menos del 40 % de sus golpes: la esquiva del MVP no depende de la Sala);
 * - entre los que quedan, el más fácil para ese personaje según el motor de combate: el que menos tardaría en caer y menos le quita;
 * - y si pierde con uno (muere o se le acaban los 30 min), no gasta otra moneda con ese ni con los que le resultan más difíciles hasta
 *   subir 5 niveles ([Memoria]).
 */
object SalaDeMvp {
    /** «A Sala foi pensada para um personagem do nível 70 em diante». */
    const val NIVEL = 70
    /** El tiempo para vencer adentro. */
    const val LIMITE_MS = 30 * 60_000L
    /** El estado «Sala de MVP» (el tiempo que queda adentro; cliente del juego, 1912). */
    const val ESTADO = 1912
    /** Lo que cuesta revivir adentro (parche 1.1.1; hasta 2 veces). La app no lo paga. */
    const val REVIVIR_ZENY = 1_000_000L
    /** Donde se usa la moneda. */
    const val CIUDAD = "prontera"
    /** Con menos pociones que estas espera a tener más (el juego: «Leve poções»). */
    const val POCIONES = 20
    /** Con menos nivel que el indicado solo va si, con la fuerza del campo, lo vence en este tiempo y aguanta de sobra. */
    const val SEGUNDOS_SEGUROS = 18 * 60.0
    /** Con menos golpes que entran (en %) no va: a golpes o con una habilidad física, la pelea se le hace eterna. */
    const val ACIERTO_MINIMO = 40.0

    private val COLOR = Regex("\\^[0-9A-Fa-f]{6}")
    private val NO_LETRAS = Regex("[^a-z0-9]+")

    /** Un texto del juego para comparar: sin colores de NPC, sin acentos, en minúsculas y solo letras y números. */
    fun limpio(t: String): String = Praca.sinAcentos(t.replace(COLOR, " ")).lowercase().replace(NO_LETRAS, " ").trim()

    /** Lo que nunca es una oferta de MVP: uno cerrado para su nivel, ver los que faltan, salir o comprar. */
    private val NO_SE_ELIGE = Regex(" (abre no nivel|fechad[oa]|bloquead[oa]|indisponivel|ver quem|ainda vai sair|cancelar|fechar|sair|voltar|depois|nao|comprar|loja|cash|rops) ")

    private fun nombres(m: MonstruoInfo): List<String> = listOf(m.nombrePt, m.nombre).map { limpio(it) }.filter { it.length >= 3 }.distinct()

    /** El MVP que nombra [texto] (el de nombre más largo que aparece entero); null si ninguno o si dos empatan. */
    fun jefeDe(texto: String, datos: DatosDelJuego): MonstruoInfo? {
        val t = " ${limpio(texto)} "
        val con = datos.monstruos.values.filter { it.jefe }.mapNotNull { j -> nombres(j).filter { " $it " in t }.maxOfOrNull { it.length }?.let { j to it } }
        val largo = con.maxOfOrNull { it.second } ?: return null
        return con.filter { it.second == largo }.map { it.first }.singleOrNull()
    }

    /** Los MVP de la semana que la app conoce, de los nombres que manda el catálogo de las plazas ([Praca.jefes]). */
    fun deLaSemana(jefes: List<String>, datos: DatosDelJuego): List<MonstruoInfo> = jefes.mapNotNull { jefeDe(it, datos) }.distinctBy { it.id }

    /** El nivel que indica el juego para [m]: 70, o el que abre su mapa si es mayor (el más bajo de los suyos). */
    fun nivelIndicado(m: MonstruoInfo, datos: DatosDelJuego, catalogo: Catalogo?): Int =
        max(NIVEL, nivelQueLoAbre(m, datos, catalogo) ?: NIVEL)

    /** El nivel con que el menú de la moneda deja llamarlo: el que abre su mapa de caza (null = no se sabe dónde vive). */
    fun nivelQueLoAbre(m: MonstruoInfo, datos: DatosDelJuego, catalogo: Catalogo?): Int? =
        datos.mapas.filter { (_, i) -> !i.guarida && i.spawn.any { it.first == m.id } }.keys.minOfOrNull { AccesoDelGrupo.abre(it, datos, catalogo) }

    /** Una opción del menú de la moneda que llama a un MVP. [numero]: su lugar en el menú (desde 1), lo que se le contesta al servidor. */
    data class Oferta(val numero: Int, val texto: String, val jefe: MonstruoInfo)

    /**
     * Los MVP que ofrece el menú de la moneda: las opciones que nombran a un solo MVP conocido y no son otra cosa (uno cerrado, «Ver quem
     * ainda vai sair», cancelar). Si dos opciones nombran al mismo, ninguna: no se sabe cuál lo llama.
     */
    fun ofertas(opciones: List<String>, datos: DatosDelJuego): List<Oferta> =
        opciones.mapIndexedNotNull { i, o ->
            if (NO_SE_ELIGE.containsMatchIn(" ${limpio(o)} ")) null else jefeDe(o, datos)?.let { Oferta(i + 1, o.replace(COLOR, "").trim(), it) }
        }.groupBy { it.jefe.id }.values.filter { it.size == 1 }.map { it.single() }

    /**
     * Lo que calcula la app de la pelea de un personaje con [jefe], con los números del MVP en el campo (los de la Sala no se publican: ahí
     * tiene menos vida y pega menos). Sirve para comparar un MVP con otro, no para saber cuánto dura la pelea de verdad.
     */
    data class Juicio(
        val jefe: MonstruoInfo,
        /** El nivel que indica el juego para este MVP. */
        val nivelIndicado: Int,
        /** Lo que le quita por segundo con lo mejor que puede sostener (su habilidad con el SP que regenera, y golpes). */
        val dps: Double,
        /** Con qué (el nombre de la habilidad); null = a golpes. */
        val con: String?,
        /** Lo que tardaría en vencerlo con su vida del campo. */
        val segundosCampo: Double,
        /** Cómo aguanta lo que le pega en el campo durante esa pelea (hasta 30 min). */
        val aguante: Aguante.Resultado?,
        /** Qué tan difícil le resulta (menor = más fácil): para elegir entre los que puede. */
        val dificultad: Double,
        /** Por qué no va con este; null = puede. */
        val porque: String?,
        /** Puede porque tiene el nivel que indica el juego (si no, porque la app calcula que lo vence hasta con su fuerza del campo). */
        val porNivel: Boolean = true,
    ) {
        val puede: Boolean get() = porque == null
        val nombre: String get() = jefe.nombre

        /** «Osiris: no (el juego lo indica desde el nivel 70 y tiene 45)» o «Osiris: sí». */
        fun texto(): String = if (porque != null) "$nombre: no ($porque)" else "$nombre: sí" + (if (porNivel) "" else " (lo vence hasta con su fuerza del campo)")
    }

    /**
     * El [Juicio] de [yo] (nivel [nivel]) contra [jefe]. [habilidades]: sus ataques configurados; [spMax]; [pocion]: la que toma.
     * [apoyo]: es apoyo puro (no pelea sola).
     */
    fun juzgar(yo: Luchador, nivel: Int, jefe: MonstruoInfo, datos: DatosDelJuego, catalogo: Catalogo?,
               habilidades: List<HabilidadOfensiva>?, spMax: Int, pocion: Pocion, apoyo: Boolean = false): Juicio {
        val indicado = nivelIndicado(jefe, datos, catalogo)
        fun no(motivo: String) = Juicio(jefe, indicado, 0.0, null, Double.POSITIVE_INFINITY, null, Double.POSITIVE_INFINITY, motivo)
        if (apoyo) return no("es de apoyo: no pelea sola con un MVP")
        val t = datos.combate ?: return no("faltan las tablas de combate")
        val vida = jefe.hp.toDouble().coerceAtLeast(1.0)
        val limite = LIMITE_MS / 1000.0
        // En una pelea larga el SP del principio se acaba: la habilidad se sostiene con lo que regenera (y lo que traía, repartido en los
        // 30 min); el resto del tiempo, a golpes.
        val regenSp = EstrategiaDeHabilidades.regenSp(spMax, yo.atributos.int) + spMax / limite
        // Las patadas del Taekwon, igual (v1.388): de las que sueltan sus golpes, las que paga ese SP.
        fun aGolpesCon(l: Luchador) = MotorDeCaza.pelea(l, jefe, t, 1.0, 100) { 0 }
        val p = yo.taekwon?.takeIf { it.patadas.isNotEmpty() }?.let { suyas ->
            fun con(parte: Double) = aGolpesCon(yo.copy(taekwon = suyas.copy(parte = parte)))
            con(PatadasDeTaekwon.parteQuePaga { a -> con(a).let { it.spPatadas - regenSp * it.segundos } })
        } ?: aGolpesCon(yo)
        val aGolpes = if (p.segundos.isFinite() && p.segundos > 0) vida / p.segundos else 0.0
        var dps = aGolpes
        var con: String? = null
        var magia = false
        habilidades?.filter { EstrategiaDeHabilidades.utilizable(yo, it, spMax) }?.forEach { h ->
            val c = EstrategiaDeHabilidades.peleaCon(yo, p, h, t)
            if (!c.segundos.isFinite() || c.segundos <= 0 || !c.sp.isFinite()) return@forEach
            val spSeg = c.sp / c.segundos
            val parte = if (spSeg <= 0) 1.0 else min(1.0, regenSp / spSeg)
            val d = parte * (vida / c.segundos) + (1 - parte) * aGolpes
            if (d > dps) { dps = d; con = h.nombre; magia = h.magica }
        }
        // Lo que no le quita ni una milésima de la vida en los 30 min no lo hiere (un golpe neutro contra uno de elemento Fantasma).
        if (dps * limite < vida / 1000.0) {
            val elemento = TablasDeCombate.ELEMENTOS.getOrNull(jefe.elemento)
            return no(if (t.elemento(yo.elementoAtaque, jefe.elemento, jefe.elementoNivel) <= 0 && elemento != null) "es de elemento $elemento y sus ataques no lo hieren"
                else "sus ataques casi no lo hieren")
        }
        val segundos = vida / dps
        val teQuita = MotorDeCaza.dpsContra(yo, jefe)
        val golpe = Aguante.golpeMax(yo, jefe)
        val regen = MotorDeCaza.regenSeg(yo, null)
        val trago = pocion.curaProm * yo.multPocion
        val aguante = Aguante.pelea(yo.hpMax.toDouble(), teQuita, min(segundos, limite), golpe, regen, trago)
        val sosten = max(1.0, regen + trago / (Aguante.TRAGO_MS / 1000.0))
        val dificultad = segundos * (1 + teQuita / sosten) * (1 + golpe / max(1.0, yo.hpMax.toDouble()))
        val base = Juicio(jefe, indicado, dps, con, segundos, aguante, dificultad, null)
        // Con menos nivel que el que abre su mapa, el menú ni lo ofrece.
        val abre = nivelQueLoAbre(jefe, datos, catalogo) ?: 1
        if (nivel < abre) return base.copy(porque = "el menú de la moneda lo abre en el nivel $abre y tiene $nivel")
        // Los golpes que entran (los críticos no fallan): la esquiva del MVP no depende de la Sala.
        val critico = ((yo.criticoPct - jefe.luk * 0.2) / 100.0).coerceIn(0.0, 1.0)
        val entra = (critico + (1 - critico) * p.aciertoPct / 100.0) * 100
        if (!magia && entra < ACIERTO_MINIMO) return base.copy(porque = "casi no le acierta (${entra.toInt()} % de sus golpes)")
        if (nivel >= indicado) return base
        // Con menos nivel que el indicado, solo si lo vence hasta como está en el campo (con margen de tiempo y aguantando de sobra).
        return if (segundos <= SEGUNDOS_SEGUROS && aguante.nivel == Aguante.Nivel.AGUANTA) base.copy(porNivel = false)
            else base.copy(porque = "el juego lo indica desde el nivel $indicado y tiene $nivel")
    }

    /** El más fácil de los que puede; null si ninguno. */
    fun elegir(juicios: List<Juicio>): Juicio? = juicios.filter { it.puede }.minByOrNull { it.dificultad }

    private const val SEMANA_MS = 7 * 86_400_000L
    /** Lunes 09:00 de Brasilia = lunes 12:00 UTC; el 5-ene-1970 fue lunes. */
    private const val PRIMER_LUNES_MS = 4 * 86_400_000L + 12 * 3_600_000L

    /** Cuándo cambian los MVP de la semana después de [ahora] (los lunes a las 09:00 de Brasilia). */
    fun proximoCambio(ahora: Long): Long = PRIMER_LUNES_MS + (Math.floorDiv(ahora - PRIMER_LUNES_MS, SEMANA_MS) + 1) * SEMANA_MS

    /** La semana del rodízio en la que cae [ahora] (cambia con [proximoCambio]). */
    fun semana(ahora: Long): Long = Math.floorDiv(ahora - PRIMER_LUNES_MS, SEMANA_MS)

    /** «4 min 10 s», «35 s», «2 h 5 min». */
    fun duracion(segundos: Double): String {
        if (!segundos.isFinite()) return "nunca"
        val s = segundos.toLong().coerceAtLeast(0)
        return when {
            s < 60 -> "$s s"
            s < 3600 -> "${s / 60} min" + (if (s % 60 != 0L) " ${s % 60} s" else "")
            s < 86_400 -> "${s / 3600} h" + (if (s % 3600 >= 60) " ${s % 3600 / 60} min" else "")
            else -> "${s / 86_400} días"
        }
    }

    /**
     * Lo que ya le pasó a un personaje con cada MVP en la Sala (v1.335): con uno que lo mató o no alcanzó a vencer en los 30 min no vuelve a
     * gastar una moneda hasta subir [NIVELES_PARA_REINTENTAR] niveles. Se guarda por personaje ([texto] y [leer]).
     */
    class Memoria(private val porJefe: MutableMap<Int, Paso> = LinkedHashMap()) {
        /**
         * [resultado]: el nombre del [MandadoDeMoneda.Resultado]; [nivel]: el que tenía; [segundos]: lo que duró adentro; [dificultad]: la
         * que le calculaba la app ([Juicio.dificultad]; 0 = sin dato); [nombre]: el del MVP, para decirlo.
         */
        data class Paso(val resultado: String, val nivel: Int, val segundos: Int, val cuando: Long, val dificultad: Double = 0.0, val nombre: String = "") {
            val perdio: Boolean get() = resultado == MandadoDeMoneda.Resultado.MUERTE.name || resultado == MandadoDeMoneda.Resultado.TIEMPO.name
        }

        fun de(jefe: Int): Paso? = porJefe[jefe]
        fun anotar(jefe: Int, paso: Paso) { porJefe[jefe] = paso }
        val vacia: Boolean get() = porJefe.isEmpty()

        /**
         * Por qué no va con [jefe] teniendo [nivel]; null = puede. [dificultad]: la que le calcula ahora la app (0 = sin dato): si perdió con
         * uno que le resultaba igual o más fácil, con este tampoco.
         */
        fun motivo(jefe: Int, nivel: Int, dificultad: Double = 0.0): String? {
            fun vale(p: Paso) = p.perdio && nivel < p.nivel + NIVELES_PARA_REINTENTAR
            porJefe[jefe]?.takeIf { vale(it) }?.let { p ->
                return if (p.resultado == MandadoDeMoneda.Resultado.MUERTE.name) "ya la mató en la Sala con nivel ${p.nivel}; vuelve a intentarlo desde el ${p.nivel + NIVELES_PARA_REINTENTAR}"
                    else "con nivel ${p.nivel} no alcanzó a vencerlo en los 30 min; vuelve a intentarlo desde el ${p.nivel + NIVELES_PARA_REINTENTAR}"
            }
            if (dificultad <= 0.0) return null
            val otro = porJefe.values.filter { vale(it) && it.dificultad > 0.0 && dificultad >= it.dificultad }.minByOrNull { it.dificultad } ?: return null
            return "con nivel ${otro.nivel} perdió en la Sala con ${otro.nombre.ifBlank { "otro MVP" }}, que le resultaba más fácil; vuelve a intentarlo desde el ${otro.nivel + NIVELES_PARA_REINTENTAR}"
        }

        fun texto(): String = JSONObject().also { o ->
            porJefe.forEach { (id, p) ->
                o.put(id.toString(), JSONObject().put("r", p.resultado).put("n", p.nivel).put("s", p.segundos).put("t", p.cuando)
                    .put("d", if (p.dificultad.isFinite()) p.dificultad else 0.0).put("j", p.nombre))
            }
        }.toString()

        companion object {
            const val NIVELES_PARA_REINTENTAR = 5

            fun leer(texto: String?): Memoria {
                val m = Memoria()
                if (texto.isNullOrBlank()) return m
                try {
                    val o = JSONObject(texto)
                    o.keys().forEach { k ->
                        val id = k.toIntOrNull() ?: return@forEach
                        val p = o.optJSONObject(k) ?: return@forEach
                        m.porJefe[id] = Paso(p.optString("r"), p.optInt("n"), p.optInt("s"), p.optLong("t"), p.optDouble("d", 0.0), p.optString("j"))
                    }
                } catch (e: Exception) { /* lo que no se entiende, nada */ }
                return m
            }
        }
    }
}

/**
 * Usa una Moneda de MVP (v1.335): pausa el bot, va a Prontera, usa la moneda de la mochila, lee el menú del juego y elige el MVP que
 * [juzgar] da por más fácil entre los que ofrece; si ninguno sirve, cancela el menú (la moneda queda: «Desistiu no menu, nada se perde»).
 * Adentro enciende el bot con [configAdentro] y espera: al vencer el servidor lo devuelve solo; si muere no paga por revivir y sale; a
 * los 30 min el servidor lo saca. Al final vuelve a cazar a [regreso] con [configAlVolver].
 *
 * Todo lo que dice el juego en el camino (el diálogo y cada opción del menú) queda en el registro: el texto exacto del menú no está en el
 * cliente y la primera visita de verdad es la que lo muestra.
 */
class MandadoDeMoneda(
    /** A dónde vuelve a cazar al terminar (con su canal si se sabe). */
    val regreso: String,
    /** La cuenta (para usar el objeto, como el cliente). */
    private val aid: Long,
    private val datos: DatosDelJuego,
    /** Lo que calcula la app de este personaje contra cada MVP ([SalaDeMvp.juzgar], con lo que ya le pasó en la Sala). */
    private val juzgar: (MonstruoInfo) -> SalaDeMvp.Juicio,
    /** La config para adentro (cazar, sin monstruos ignorados); null = la que tenga. */
    private val configAdentro: JSONObject? = null,
    /** La config con la que vuelve a cazar (la de antes de salir); null = la que tenga. */
    val configAlVolver: JSONObject? = null,
) {
    enum class Fase { PAUSAR, IR, USAR, MENU, ENTRAR, DENTRO, LISTO }

    /**
     * [VENCIO]: cayó el MVP. [MUERTE]: murió adentro (no paga por revivir). [TIEMPO]: pasaron los 30 min. [SALIO]: el servidor lo sacó
     * antes sin que la app viera caer al MVP ni morir al personaje. [SIN_JEFE]: el menú no ofreció ninguno que sirva (la moneda queda).
     * [NO_ABRIO]: no llegó a Prontera o el menú no se abrió (la moneda queda). [NO_ENTRO]: eligió y no lo llevó a la arena.
     * [NO_CAZA]: adentro el bot no encendió. [CORTE]: se cortó la conexión.
     */
    enum class Resultado { VENCIO, MUERTE, TIEMPO, SALIO, SIN_JEFE, NO_ABRIO, NO_ENTRO, NO_CAZA, CORTE }

    var fase = Fase.PAUSAR
        private set
    val terminado: Boolean get() = fase == Fase.LISTO
    val adentro: Boolean get() = fase == Fase.DENTRO
    var resultado: Resultado? = null
        private set
    /** Por qué terminó así (para el registro y la pantalla). */
    var detalle: String? = null
        private set
    /** El MVP elegido (null hasta elegir). */
    var elegido: SalaDeMvp.Juicio? = null
        private set
    /** El mapa de la arena (se sabe al entrar). */
    var mapaSala: String? = null
        private set
    var adentroDesde = 0L
        private set
    /** Lo que duró adentro, en segundos (al terminar). */
    var segundosAdentro = 0
        private set
    /** Las monedas que tenía al salir hacia Prontera. */
    var monedasAntes = 0
        private set
    /** Los MVP que ofreció el menú con lo que calculó la app de cada uno (para el registro). */
    var juicios: List<SalaDeMvp.Juicio> = emptyList()
        private set

    private var desde = -1L
    private var npc = 0L
    private var siguientes = 0
    private var ultimoTexto = ""
    private val conversa = StringBuilder()
    private var cerradoEn = 0L
    private var usadaEn = 0L
    private var estadoVisto = false
    private var encendidos = 0
    private var ultimoEncender = 0L
    private var sinBot = false
    private var vencio = false
    private var vencioEn = 0L
    private var murio = false
    private var pausaAvisada = false

    private fun pasar(m: ManosDelMandado, f: Fase) { fase = f; desde = m.ahora }
    private val nombre: String get() = elegido?.nombre ?: "el MVP"
    private fun dijo(): String = if (ultimoTexto.isNotBlank()) " («${ultimoTexto.take(160)}»)" else ""

    private fun terminar(m: ManosDelMandado, r: Resultado, motivo: String, volver: Boolean = true) {
        if (fase == Fase.LISTO) return
        if (npc != 0L && (fase == Fase.MENU || fase == Fase.ENTRAR)) m.enviar(TiendaPaquetes.cerrarDialogo(npc))
        if (adentroDesde > 0) segundosAdentro = ((m.ahora - adentroDesde) / 1000).toInt()
        resultado = r; detalle = motivo
        fase = Fase.LISTO
        m.linea("Sala de MVP: $motivo. Vuelvo a cazar a ${Lugar.base(regreso)}.")
        if (volver) m.volverACazar(regreso, configAlVolver)
    }

    /** Se cortó la conexión: la sesión retoma la vuelta a cazar (con [configAlVolver]). Si el servidor se cae en la pelea, la moneda vuelve por el Correo. */
    fun interrumpir() {
        if (fase == Fase.LISTO) return
        resultado = Resultado.CORTE; detalle = "se cortó la conexión" + (if (fase == Fase.DENTRO) " en plena pelea con $nombre" else "")
        fase = Fase.LISTO
    }

    /** Murió adentro: no se paga por revivir; la sesión pide volver al punto de guardado y la visita termina al cambiar de mapa. */
    fun alMorir(m: ManosDelMandado) {
        if (fase != Fase.DENTRO || murio) return
        murio = true
        m.linea("Sala de MVP: caí contra $nombre a los ${SalaDeMvp.duracion((m.ahora - adentroDesde) / 1000.0)}. Revivir adentro cuesta 1.000.000 de zeny: no lo pago; salgo (la moneda ya se gastó).")
    }

    /**
     * Cayó un monstruo adentro. Cuenta el MVP elegido (o un jefe, o uno que la app no conoce: la copia de la Sala podría tener otro
     * número); los monstruos comunes que el MVP invoca, no: si contaran, la app daría la pelea por ganada y se iría a mitad.
     */
    fun alAbate(m: ManosDelMandado, mobId: Long) {
        if (fase != Fase.DENTRO || vencio) return
        val caido = datos.monstruos[mobId.toInt()]
        if (mobId != elegido?.jefe?.id?.toLong() && caido != null && !caido.jefe) return
        vencio = true; vencioEn = m.ahora
        m.linea("Sala de MVP: ¡derroté a $nombre en ${SalaDeMvp.duracion((m.ahora - adentroDesde) / 1000.0)}! Espero a que el juego me devuelva.")
    }

    /** El estado «Sala de MVP» ([SalaDeMvp.ESTADO]) se puso o se quitó: con él puesto ya está adentro. */
    fun estado(m: ManosDelMandado, puesto: Boolean) {
        if (!puesto || elegido == null || fase != Fase.ENTRAR) return
        estadoVisto = true
        if (Lugar.base(m.mapaActual) != SalaDeMvp.CIUDAD) entrar(m, m.mapaActual)
    }

    /** [pausado]: el bot lo apagaste tú. */
    fun tic(m: ManosDelMandado, botLigado: Boolean?, pausado: Boolean = false) {
        if (terminado) return
        if (desde < 0) {
            desde = m.ahora
            monedasAntes = m.mochila().cantidad(Praca.MONEDA_DE_MVP)
            m.linea("Sala de MVP: pauso el bot y voy a Prontera a usar una Moneda de MVP (tengo $monedasAntes).")
            m.apagarBot()
        }
        val edad = m.ahora - desde
        when (fase) {
            Fase.PAUSAR -> if (botLigado == false || edad > 8_000) {
                if (Lugar.base(m.mapaActual) == SalaDeMvp.CIUDAD) pasar(m, Fase.USAR)
                else { pasar(m, Fase.IR); m.viajar(SalaDeMvp.CIUDAD) }
            }
            Fase.IR -> if (edad > 45_000) terminar(m, Resultado.NO_ABRIO, "no llegué a Prontera (sin cambio de mapa en 45 s); la moneda queda en la mochila")
            // Recién llegada la mochila está vacía hasta que el servidor la manda: se espera a ver la moneda (y 3 s a que cargue el mapa).
            Fase.USAR -> if (edad > 3_000) {
                val moneda = m.mochila().todo().firstOrNull { it.itemId == Praca.MONEDA_DE_MVP && it.cantidad > 0 }
                if (moneda != null) {
                    m.linea("Sala de MVP: uso la Moneda de MVP en Prontera y leo su menú (elegir gasta la moneda; cancelar, no).")
                    usadaEn = m.ahora
                    pasar(m, Fase.MENU)
                    m.enviar(TiendaPaquetes.usarObjeto(moneda.indice, aid))
                } else if (edad > 20_000) terminar(m, Resultado.NO_ABRIO, "ya en Prontera no encuentro la Moneda de MVP en la mochila")
            }
            Fase.MENU -> {
                if (cerradoEn > 0 && m.ahora - cerradoEn > 3_000) {
                    terminar(m, Resultado.SIN_JEFE, "el juego cerró el menú de la moneda sin ofrecer un MVP${dijo()}; la moneda queda en la mochila")
                    return
                }
                if (edad > 25_000) terminar(m, Resultado.NO_ABRIO, "usé la moneda y no se abrió su menú${dijo()}; la moneda queda en la mochila")
            }
            Fase.ENTRAR -> if (edad > 30_000) {
                if (estadoVisto) entrar(m, m.mapaActual)
                else terminar(m, Resultado.NO_ENTRO, "elegí a $nombre y el juego no me llevó a la arena${dijo()}")
            }
            Fase.DENTRO -> {
                val lleva = m.ahora - adentroDesde
                if (vencio) {
                    // «Você volta sozinho alguns segundos depois»: si en 1 min no lo hizo, vuelve por su cuenta.
                    if (m.ahora - vencioEn > 60_000) terminar(m, Resultado.VENCIO, "vencí a $nombre y el juego no me devolvió en 1 min")
                    return
                }
                // Pasado el límite sin que el juego lo saque (caído y sin salir, o peleando): vuelve por su cuenta.
                if (lleva > SalaDeMvp.LIMITE_MS + 180_000) {
                    if (murio) terminar(m, Resultado.MUERTE, "$nombre me mató y el juego no me sacó de la arena en 30 min (no pagué por revivir)")
                    else terminar(m, Resultado.TIEMPO, "pasaron los 30 min contra $nombre y el juego no me sacó")
                    return
                }
                if (murio) return
                if (pausado) {
                    if (!pausaAvisada) { pausaAvisada = true; m.linea("Sala de MVP: apagaste el bot adentro; la pelea con $nombre sigue y el tiempo corre (30 min en total).") }
                    return
                }
                pausaAvisada = false
                if (botLigado == true && encendidos > 0 && m.ahora - ultimoEncender > 5_000) { encendidos = 0; sinBot = false }
                if (botLigado != true && m.ahora - ultimoEncender > 12_000) {
                    if (encendidos >= 3) {
                        if (!sinBot) { sinBot = true; m.linea("Sala de MVP: el bot no enciende adentro tras 3 intentos.") }
                        if (lleva > 180_000) terminar(m, Resultado.NO_CAZA, "el bot no enciende en la arena y sin él no peleo con $nombre; salgo (la moneda ya se gastó)")
                        return
                    }
                    encendidos++; ultimoEncender = m.ahora
                    m.encenderBot()
                }
            }
            Fase.LISTO -> Unit
        }
    }

    private fun entrar(m: ManosDelMandado, mapa: String) {
        mapaSala = mapa; adentroDesde = m.ahora
        pasar(m, Fase.DENTRO)
        m.linea("Sala de MVP: adentro con $nombre ($mapa). Enciendo el bot; tengo 30 min. Si muero no pago por revivir.")
        configAdentro?.let { m.guardarConfig(it) }
        encendidos = 1; ultimoEncender = m.ahora
        m.encenderBot()
    }

    /** Cambió el mapa. */
    fun mapaCambiado(m: ManosDelMandado, mapa: String) {
        val base = Lugar.base(mapa)
        when (fase) {
            Fase.IR -> if (base == SalaDeMvp.CIUDAD) pasar(m, Fase.USAR)
                else terminar(m, Resultado.NO_ABRIO, "el viaje me dejó en $mapa y no en Prontera; la moneda queda en la mochila")
            Fase.USAR, Fase.MENU -> if (base != SalaDeMvp.CIUDAD) terminar(m, Resultado.NO_ABRIO, "el juego me sacó de Prontera a $mapa antes de elegir; la moneda queda en la mochila")
            Fase.ENTRAR -> if (base != SalaDeMvp.CIUDAD) {
                // La arena no es una ciudad ni un mapa de caza ni su mapa de vuelta.
                // (Un mapa de caza es el que la app conoce con sus monstruos: a lo que no conoce no le dice «de caza», que la arena no lo es.)
                if (base in Praca.CIUDADES || base == Lugar.base(regreso) || datos.mapas.containsKey(base))
                    terminar(m, Resultado.NO_ENTRO, "elegí a $nombre y el juego me llevó a $mapa, que no es la arena${dijo()}")
                else entrar(m, mapa)
            }
            Fase.DENTRO -> if (mapa != mapaSala) {
                val seg = (m.ahora - adentroDesde) / 1000.0
                val t = SalaDeMvp.duracion(seg)
                when {
                    vencio -> terminar(m, Resultado.VENCIO, "vencí a $nombre en ${SalaDeMvp.duracion((vencioEn - adentroDesde) / 1000.0)} y el juego me devolvió a $mapa")
                    murio -> terminar(m, Resultado.MUERTE, "$nombre me mató a los $t (no pagué por revivir)")
                    seg * 1000 >= SalaDeMvp.LIMITE_MS - 60_000 -> terminar(m, Resultado.TIEMPO, "se acabaron los 30 min contra $nombre sin vencerlo")
                    else -> terminar(m, Resultado.SALIO, "el juego me sacó de la arena a $mapa a los $t (no vi caer a $nombre ni morí)")
                }
            }
            else -> Unit
        }
    }

    fun dialogo(m: ManosDelMandado, gid: Long, texto: String) {
        if (fase != Fase.MENU && fase != Fase.ENTRAR) return
        npc = gid
        cerradoEn = 0L
        val t = texto.replace(Regex("\\^[0-9A-Fa-f]{6}"), "").trim()
        if (t.isNotBlank()) {
            ultimoTexto = t
            conversa.append(' ').append(t)
            if (conversa.length > 4_000) conversa.delete(0, conversa.length - 4_000)
            m.linea("Sala de MVP — el juego: «${t.take(220)}»")
        }
    }

    /** «Siguiente» del diálogo: se avanza (hasta 8 veces; no gasta nada). */
    fun siguiente(m: ManosDelMandado, gid: Long) {
        if (fase != Fase.MENU && fase != Fase.ENTRAR) return
        npc = gid
        if (siguientes >= 8) return
        siguientes++
        m.enviar(Escritor(6).u16(185).u32(gid).bytes())
    }

    /** El juego cerró la conversación. */
    fun cerrado(m: ManosDelMandado, gid: Long) {
        if (fase != Fase.MENU && fase != Fase.ENTRAR) return
        if (fase == Fase.MENU) cerradoEn = m.ahora
        m.enviar(TiendaPaquetes.cerrarDialogo(gid))
        npc = 0L
    }

    fun menu(m: ManosDelMandado, gid: Long, texto: String) {
        if (fase != Fase.MENU && fase != Fase.ENTRAR) return
        npc = gid
        cerradoEn = 0L
        val opciones = texto.trimEnd('\u0000').split(':').map { it.trim() }.filter { it.isNotEmpty() }
        m.linea("Sala de MVP — menú del juego: ${opciones.joinToString(" / ") { "«${it.take(80)}»" }}")
        fun cancelar() = m.enviar(Escritor(7).u16(184).u32(gid).u8(Praca.opcionSalir(opciones) ?: 255).bytes())
        if (fase == Fase.ENTRAR) {
            // Ya eligió: si el juego pide confirmar la invocación, se confirma (nunca una compra).
            val i = confirmacion(opciones)
            if (i != null) {
                m.linea("Sala de MVP: confirmo la invocación de $nombre: elijo «${opciones[i - 1]}».")
                conversa.setLength(0)
                desde = m.ahora
                m.enviar(Escritor(7).u16(184).u32(gid).u8(i).bytes())
            } else {
                cancelar()
                terminar(m, Resultado.NO_ENTRO, "elegí a $nombre y el juego abrió otro menú que no entiendo (${opciones.joinToString(" / ")}); lo cancelo")
            }
            return
        }
        val ofertas = SalaDeMvp.ofertas(opciones, datos).filter { it.numero <= 254 }
        if (ofertas.isEmpty()) {
            cancelar()
            terminar(m, Resultado.SIN_JEFE, "el menú de la moneda no ofrece ningún MVP para mi nivel esta semana${dijo()}; la moneda queda en la mochila")
            return
        }
        val vistos = ofertas.map { it to juzgar(it.jefe) }
        juicios = vistos.map { it.second }
        m.linea("Sala de MVP: de los que ofrece el menú, ${juicios.joinToString("; ") { it.texto() }}.")
        val mejor = SalaDeMvp.elegir(juicios)
        val oferta = vistos.firstOrNull { it.second === mejor }?.first
        if (mejor == null || oferta == null) {
            cancelar()
            terminar(m, Resultado.SIN_JEFE, "esta semana no hay un MVP con el que convenga gastar la moneda; cancelo el menú y la moneda queda en la mochila")
            return
        }
        elegido = mejor
        m.linea("Sala de MVP: elijo a ${mejor.nombre} («${oferta.texto.take(80)}»): es el más fácil para mí de los ${juicios.count { it.puede }} que puedo" +
            " (le quito unos ${mejor.dps.toLong()} por segundo${mejor.con?.let { " con $it" } ?: " a golpes"}). La moneda se gasta cuando aparece.")
        conversa.setLength(0)
        pasar(m, Fase.ENTRAR)
        m.enviar(Escritor(7).u16(184).u32(gid).u8(oferta.numero).bytes())
    }

    /**
     * El juego pregunta con su ventana de confirmación (ZC_RAGIDLE_CONFIRMAR) después de elegir: sí solo si habla del MVP elegido, de la
     * moneda o de la Sala y no de comprar; null = no es de esta visita (no se contesta).
     */
    fun pregunta(m: ManosDelMandado, texto: String): Boolean? {
        if (fase != Fase.ENTRAR) return null
        val t = " ${SalaDeMvp.limpio(texto)} "
        if (COMPRA.containsMatchIn(t)) return null
        val jefe = elegido?.jefe ?: return null
        val suyo = SalaDeMvp.jefeDe(texto, datos)?.id == jefe.id || " moeda de mvp " in t || " sala de mvp " in t
        if (!suyo) return null
        m.linea("Sala de MVP: el juego pregunta «${texto.trim().take(160)}»; confirmo.")
        desde = m.ahora
        return true
    }

    /** La opción que confirma la invocación ya elegida; null si el menú no es una confirmación clara. */
    private fun confirmacion(opciones: List<String>): Int? {
        val dicho = " ${SalaDeMvp.limpio(conversa.toString())} "
        if (COMPRA.containsMatchIn(dicho) || opciones.any { COMPRA.containsMatchIn(" ${SalaDeMvp.limpio(it)} ") }) return null
        val si = opciones.withIndex().filter { (_, o) -> SalaDeMvp.limpio(o).let { it in SI || SI.any { s -> it.startsWith("$s ") } } }
        return si.singleOrNull()?.index?.plus(1)
    }

    private companion object {
        /** Lo que nunca se confirma: una compra, o algo que cuesta zeny (revivir adentro cuesta 1.000.000). */
        val COMPRA = Regex(" (comprar|compra|cash|loja|rops|pix|pagar|zeny|zenys|reviver|reviva|ressuscitar) ")
        val SI = setOf("sim", "confirmar", "invocar", "entrar", "lutar", "ok", "chamar", "usar")
    }
}
