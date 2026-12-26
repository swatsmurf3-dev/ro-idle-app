package roidle.nucleo

/**
 * La recogida dirigida (v1.371; Angel, 25-dic, con lo que le contestó el asistente del juego): con «Bolsa común» lo de cada baja va por turnos
 * a uno del grupo, y el turno salta al que está muerto, en otro mapa o canal, o con la recogida apagada. Buscando una pieza, recogen solo los
 * que la buscan ([PlanDeFarmeo.quienesRecogen]): lo que mata cualquiera del grupo les toca a ellos, y a los demás se les apaga la recogida.
 *
 * El asistente avisa que puede equivocarse, así que la app lo mide ([Vigia]): lo que le llega a cada uno, con la recogida apagada o encendida.
 * Lo medido no vuelve a encender la recogida de nadie (v1.372; Angel, 26-dic: «no desactivan la opción de recoger ítems a quien no le
 * corresponde»): solo dice entre cuántos se cuentan las piezas ([PlanDeFarmeo.saltaElTurno]) y sale en el registro y en el informe. En la
 * v1.371, con 10 objetos recibidos todos volvían a recoger y no se probaba más.
 *
 * Lo mismo con lo que pide juntar una misión (Angel, 26-dic: «Aplica la misma regla para misiones en grupo y para cuando uno tenga que hacer
 * sus misiones del eden»): mientras el grupo caza el objeto de la misión o del curso del Eden de uno, recogen solo los que lo juntan
 * ([paraJuntar]); cada uno en su zona, [PilotoDelPase.enZonas].
 *
 * Con la v1.372 en su grupo se midió que apagar la recogida no cambia nada: a los tres que la tenían apagada les siguió llegando lo de los
 * monstruos al ritmo de quien recogía (Angel, 26-dic: «A pesar de estar apagado recogen los ítems… trata de que también ignoren los ítems»,
 * «en el mismo bot hay un filtro para que ignore los ítems»). Desde la v1.373 se prueban, una tras otra, las [Forma]s de quitarle a uno lo que
 * sueltan los monstruos, y de cada una se mide además si lo suyo le pasa a quien recoge o no le llega a nadie ([Resultado], contra lo que le
 * llegaba antes a quien recoge: [Partida]). Lo que se pierde se deshace solo.
 *
 * Con la v1.373 quedaron medidas las tres ([MEDIDO]) y ninguna le pasa a uno lo que le toca a otro (Angel, 26-dic: «Al parecer no funcionó…
 * déjalo así normal»). Desde la v1.375 eso es lo que se da por sabido: la recogida no se dirige ([dirige]), recogen todos, a nadie se le apaga
 * ni se le pone nada en sus «Objetos ignorados» y las piezas se cuentan repartidas entre todos. Lo de medir queda para volver a probarlo si el
 * juego cambia (con [sabido] vacío).
 */
object RecogidaDirigida {
    /** Lo que se espera desde que la recogida quedó como está (o desde que llegó al mapa) antes de contar: lo que ya venía en camino no cuenta. */
    const val GRACIA_MS = 60_000L
    /** Lo que se mide antes de decir nada. */
    const val VENTANA_MS = 3 * 60_000L
    /** Con menos objetos que estos para el que más recibe de los que recogen, no cae lo bastante para decir nada. */
    const val UMBRAL = 10L
    /** Con menos objetos que estos para quien recoge, lo que le llega no sirve de punto de partida ni se compara con él (v1.373). */
    const val UMBRAL_DE_PARTIDA = 30L
    /** Con menos monstruos que estos no se saca lo que llega por cada 100 (v1.373). */
    const val MONSTRUOS_MIN = 30L
    /** Lo menos que tendría que subirle a quien recoge si lo de los demás le pasara, para que se note y valga probar otra forma (v1.373). */
    const val ESPERADO_MIN = 2.0
    /** Cada uno se mira cada 15 s: con uno sin mirar más que esto, la ronda no está entera y no se concluye (v1.373). */
    const val RONDA_MS = 45_000L
    /** Al que no se mira más que esto (se desconectó, salió del mapa) se lo deja de contar (v1.373). */
    const val SIN_MIRAR_MS = 2 * 60_000L

    /**
     * Las formas de quitarle a uno lo que sueltan los monstruos, en el orden en que se prueban (v1.373): la recogida de su Bot apagada (lo que
     * dijo el asistente del juego); apagada y con todo lo de los monstruos del mapa en sus «Objetos ignorados» (lo que pidió Angel); y encendida
     * con todo eso ignorado (como lo describe el juego: «Recoger los objetos del suelo dentro del radio, menos los ignorados»).
     */
    enum class Forma(val apaga: Boolean, val ignora: Boolean, val nombre: String) {
        APAGADA(true, false, "con la recogida apagada"),
        APAGADA_Y_FILTRO(true, true, "con la recogida apagada y lo que sueltan los monstruos en sus «Objetos ignorados»"),
        FILTRO(false, true, "con la recogida encendida y lo que sueltan los monstruos en sus «Objetos ignorados»");

        companion object {
            /** La forma de quien tiene la recogida [apagada] o lo de los monstruos ignorado ([ignora]); null = recoge como siempre. */
            fun de(apagada: Boolean, ignora: Boolean): Forma? = values().firstOrNull { it.apaga == apagada && it.ignora == ignora }
        }
    }

    /** Lo que se midió con una [Forma] (v1.373): lo de los demás le pasa a quien recoge, no le llega a nadie, o les sigue llegando igual. */
    enum class Resultado { PASA, SE_PIERDE, NO_CAMBIA }

    /**
     * Lo medido en el juego con la v1.373 (el grupo de Angel, 26-dic-2026, en el Sótano de la Torre del Reloj): con la recogida apagada les
     * sigue llegando igual (28 objetos por cada 100 monstruos a quien recogía; 30, 37 y 44 a los tres que la tenían apagada); y con lo que
     * sueltan los monstruos en sus «Objetos ignorados», apagada o encendida, a ellos no les llega nada pero a quien recoge tampoco le llega
     * más (34 y 40 por cada 100; antes, 31): lo que les tocaba no le llega a nadie. Ninguna opción del Bot le pasa a uno lo de otro.
     */
    val MEDIDO: Map<Forma, Resultado> = mapOf(Forma.APAGADA to Resultado.NO_CAMBIA, Forma.APAGADA_Y_FILTRO to Resultado.SE_PIERDE, Forma.FILTRO to Resultado.SE_PIERDE)

    /**
     * Lo que se sabe de cada forma. Desde la v1.375, lo medido en el juego ([MEDIDO]): no se vuelve a probar. Vacío = nada medido: se prueban
     * una tras otra, como en la v1.373.
     */
    @Volatile var sabido: Map<Forma, Resultado> = MEDIDO

    /**
     * La forma que se usa ahora con quien no recoge (v1.373): la primera que se vio pasar; si ninguna, la primera sin probar (las que siguen a
     * la primera, solo con un punto de partida con qué compararlas: [conPartida]; mientras se mide, la recogida apagada, que no cambia nada).
     * Null = ninguna: recogen todos. Desde la v1.375, también con todas probadas y ninguna que pase: hasta la v1.373 quedaba la recogida
     * apagada, que no cambiaba a quién le llegaba.
     */
    fun forma(conPartida: Boolean): Forma? {
        val s = sabido
        Forma.values().firstOrNull { s[it] == Resultado.PASA }?.let { return it }
        val falta = Forma.values().firstOrNull { it !in s } ?: return null
        if (falta == Forma.APAGADA || conPartida) return falta
        return Forma.APAGADA.takeIf { s[it] != Resultado.SE_PIERDE }
    }

    /**
     * Si la recogida se dirige (v1.375): hay una forma que se vio pasar o queda alguna por probar. Con [MEDIDO], no: recogen todos, como
     * siempre, y nadie queda como «el que recoge» ([PlanDeFarmeo.recogenDe]).
     */
    fun dirige(): Boolean = sabido.let { s -> s.values.any { it == Resultado.PASA } || Forma.values().any { it !in s } }

    /** ¿Lo del grupo va solo a quien recoge? Con una forma que se vio pasar; y antes de medir nada, como dijo el asistente del juego. */
    fun vaAQuienRecoge(): Boolean = sabido.let { s -> s.isEmpty() || s.values.any { it == Resultado.PASA } }

    /** Lo que queda por probar, para decirlo. */
    fun porProbar(): List<Forma> = sabido.let { s -> if (s.values.any { it == Resultado.PASA }) emptyList() else Forma.values().filter { it !in s } }

    fun aTexto(m: Map<Forma, Resultado>): String = m.entries.sortedBy { it.key.ordinal }.joinToString(",") { "${it.key.name}=${it.value.name}" }
    fun deTexto(t: String): Map<Forma, Resultado> = t.split(',').mapNotNull { p ->
        val partes = p.split('=').map { it.trim() }.takeIf { it.size == 2 } ?: return@mapNotNull null
        val f = Forma.values().firstOrNull { it.name == partes[0] } ?: return@mapNotNull null
        val r = Resultado.values().firstOrNull { it.name == partes[1] } ?: return@mapNotNull null
        f to r
    }.toMap()

    /**
     * Si [nombre] deja la recogida encendida. Siempre, menos en una salida a buscar piezas ([enLaSalida]: con su grupo, en el mapa de la
     * salida) con la bolsa común ([botinComun]) donde recogen solo otros ([recogen]; vacío = todos).
     */
    fun enciende(nombre: String, recogen: Set<String>?, enLaSalida: Boolean, botinComun: Boolean): Boolean =
        !enLaSalida || !botinComun || PlanDeFarmeo.recoge(nombre, recogen)

    /**
     * Lo que el grupo junta ahora para una misión (v1.371): el objeto [itemId], en [mapa], para «[mision]» de [de]; con la bolsa común lo
     * recogen solo [recogen] (vacío = todos, como siempre).
     */
    data class Junta(val mision: String, val de: String, val mapa: String, val itemId: Int, val recogen: Set<String>)

    /**
     * Los que juntan [itemId] para una misión (v1.371): la tienen aceptada, sin entregar, y le falta ese objeto. [misiones]: las de cada uno,
     * por su nombre (sus cursos del Eden van ahí, como misiones).
     */
    fun juntan(itemId: Int, misiones: Map<String, List<Mision>>): Set<String> =
        misiones.filter { (_, l) -> l.any { m -> m.aceptada && !m.lista && m.objetivos.any { it.itemId == itemId && !it.completo } } }.keys

    /**
     * Quiénes recogen mientras el grupo junta [itemId] para la misión de [dueno] con la «Bolsa común» (v1.371): él, los demás que también lo
     * juntan ([juntan]) y el que se quedó sin zeny ([PlanDeFarmeo.ZENY_PARA_CEDER]). [grupo]: el nombre y el zeny de cada uno de los
     * que cazan juntos. Vacío = nada que cambiar: recogen todos.
     */
    fun paraJuntar(itemId: Int, dueno: String, misiones: Map<String, List<Mision>>, grupo: List<Pair<String, Long?>>): Set<String> {
        // Solo cuentan los del grupo: una misión de quien caza aparte no cambia quién recoge aquí.
        val buscan = (juntan(itemId, misiones) + dueno).filter { b -> b.isNotBlank() && grupo.any { it.first.trim().equals(b.trim(), ignoreCase = true) } }
        return PlanDeFarmeo.recogenDe(grupo, buscan)
    }

    /**
     * Lo que le llegó a [quien] (v1.372): [objetos] de los monstruos del mapa en [ms], con la recogida [apagada] o encendida. Desde la v1.373,
     * también si tenía lo de los monstruos en sus «Objetos ignorados» ([ignora]) y los [monstruos] que cayeron mientras (los que le cuentan a
     * él: los de su grupo en el mapa), para decir lo que le llega por cada 100.
     */
    data class Medida(val quien: String, val apagada: Boolean, val objetos: Long, val ms: Long, val ignora: Boolean = false, val monstruos: Long? = null) {
        val minutos: Long get() = ms / 60_000L
        /** Objetos por minuto. */
        val ritmo: Double get() = if (ms <= 0) 0.0 else objetos * 60_000.0 / ms
        /** Objetos por cada 100 monstruos; null con pocos monstruos o sin la cuenta. */
        val porCien: Double? get() = monstruos?.takeIf { it >= MONSTRUOS_MIN }?.let { objetos * 100.0 / it }
        /** Se le quita lo de los monstruos, de una [Forma] u otra. */
        val retenido: Boolean get() = apagada || ignora
        val forma: Forma? get() = Forma.de(apagada, ignora)
        fun texto(): String = "$quien (${when (forma) { null -> "recoge"; Forma.APAGADA -> "apagada"; Forma.APAGADA_Y_FILTRO -> "apagada e ignora"; Forma.FILTRO -> "ignora" }}): " +
            "$objetos en $minutos min" + (porCien?.let { " (${"%.0f".format(java.util.Locale.US, it)} por cada 100 monstruos)" } ?: "")
    }

    /**
     * Lo que dicen las medidas del [Vigia]: a los que se les quita no les llega ([SALTA]) o les sigue llegando ([NO_SALTA]); y con un punto de
     * partida (v1.373), si no les llega, lo suyo le llega de más a quien recoge ([PASA]) o no ([SE_PIERDE]).
     */
    enum class Veredicto { SALTA, NO_SALTA, PASA, SE_PIERDE }

    /**
     * El punto de partida (v1.373): lo que le llegaba a quien recoge mientras a los demás les seguía llegando ([porCien] monstruos, si se
     * contaron, y [ritmo] por minuto), y cuánto le tendría que subir si lo de ellos le pasara ([esperado]: los que recibían entre los que recogen).
     */
    data class Partida(val porCien: Double?, val ritmo: Double, val esperado: Double)

    /**
     * Lo que se concluye (v1.372): con qué medidas ([apagada]: al que más le llega de los que no recogen; [recoge]: al que más de los que
     * recogen). [texto] es lo que va al registro. Desde la v1.373, con la [forma] en que se le quita, el punto de [partida] con que se comparó
     * y entre cuántos se repartía ([reciben]) lo que ahora sería de [recogen].
     */
    data class Conclusion(val veredicto: Veredicto, val apagada: Medida, val recoge: Medida, val partida: Partida? = null, val reciben: Int = 0, val recogen: Int = 0) {
        val forma: Forma get() = apagada.forma ?: Forma.APAGADA
        val resultado: Resultado get() = when (veredicto) {
            Veredicto.SALTA, Veredicto.PASA -> Resultado.PASA
            Veredicto.NO_SALTA -> Resultado.NO_CAMBIA
            Veredicto.SE_PIERDE -> Resultado.SE_PIERDE
        }
        /** Cuánto le subiría a quien recoge si lo de los demás le pasara. */
        val esperado: Double get() = if (recogen <= 0) 1.0 else reciben.toDouble() / recogen

        /** «le llegan 118 por cada 100 monstruos; antes, 30» (o por minuto, sin la cuenta de monstruos). */
        fun comparado(): String {
            val p = partida ?: return ""
            val a = recoge.porCien; val b = p.porCien
            fun n(x: Double) = "%.0f".format(java.util.Locale.US, x)
            return if (a != null && b != null) "${n(a)} por cada 100 monstruos; antes, ${n(b)}" else "${n(recoge.ritmo)} por minuto; antes, ${n(p.ritmo)}"
        }

        fun texto(): String {
            val a = apagada; val r = recoge
            val leLlegaron = "${a.objetos} en ${a.minutos} min"; val aQuienRecoge = "a ${r.quien}, que recoge, ${r.objetos} en ${r.minutos} min"
            return if (forma == Forma.APAGADA) when (veredicto) {
                Veredicto.SALTA -> "comprobado: con la recogida apagada a ${a.quien} le llegaron ${a.objetos} objetos de los monstruos en ${a.minutos} min, y a " +
                    "${r.quien}, que recoge, ${r.objetos} en ${r.minutos} min. El juego salta su turno de la Bolsa común: lo del grupo va a quien recoge."
                Veredicto.NO_SALTA -> "${a.quien} tiene la recogida apagada y le siguieron llegando objetos de los monstruos ($leLlegaron; a " +
                    "${r.quien}, que recoge, ${r.objetos} en ${r.minutos} min): el juego no salta su turno de la Bolsa común como dijo su asistente. " +
                    "Su recogida queda apagada igual (lo que le llega no depende de ella) y las piezas se cuentan repartidas entre todos, como antes."
                Veredicto.PASA -> "comprobado: con la recogida apagada a ${a.quien} no le llega lo de los monstruos ($leLlegaron) y a ${r.quien}, que recoge, le llega " +
                    "más que antes (${comparado()}). El juego salta su turno de la Bolsa común: lo del grupo va a quien recoge."
                Veredicto.SE_PIERDE -> "con la recogida apagada a ${a.quien} no le llega lo de los monstruos ($leLlegaron), pero a ${r.quien}, que recoge, le llega lo " +
                    "mismo que antes (${comparado()}): lo que le tocaba a ${a.quien} no le llega a nadie."
            } else when (veredicto) {
                Veredicto.NO_SALTA -> "${a.quien}, ${forma.nombre}, sigue recibiendo lo de los monstruos ($leLlegaron; $aQuienRecoge): así tampoco cambia a quién le toca."
                Veredicto.PASA -> "comprobado: ${forma.nombre}, a ${a.quien} no le llega lo de los monstruos ($leLlegaron) y a ${r.quien}, que recoge, le llega " +
                    "más que antes (${comparado()}): lo del grupo le pasa a quien recoge."
                Veredicto.SE_PIERDE -> "${forma.nombre}, a ${a.quien} no le llega lo de los monstruos ($leLlegaron), pero a ${r.quien}, que recoge, le llega lo mismo " +
                    "que antes (${comparado()}): lo que le tocaba a ${a.quien} no le llega a nadie."
                Veredicto.SALTA -> "${forma.nombre}, a ${a.quien} no le llega lo de los monstruos ($leLlegaron; $aQuienRecoge)."
            }
        }
    }

    /** «GrinSluner (recoge): 142 en 4 min · MordeSlime (apagada): 0 en 4 min» (v1.372), o vacío si todavía no hay nada medido. */
    fun textoDe(medidas: List<Medida>): String = medidas.sortedWith(compareBy({ it.retenido }, { it.quien })).joinToString(" · ") { it.texto() }

    /**
     * Mide lo que le llega a cada uno en una salida con la recogida dirigida (v1.372): a los que la tienen apagada y a los que recogen, cada
     * uno en su mapa y desde que su recogida quedó como está. En la v1.371 solo miraba a los de la recogida apagada, desde la primera vez que
     * la vio así: con 10 objetos daba el aviso, sin compararlo con nadie.
     */
    class Vigia {
        private class Uno(val quien: String, val mapa: String, val apagada: Boolean, val ignora: Boolean, val desde: Long) {
            var base: Long? = null; var baseEn = 0L; var ultimos = 0L; var vistoEn = 0L
            var baseDeMonstruos: Long? = null; var monstruos: Long? = null
            /** La última vez que se lo miró, también dentro de la gracia. */
            var miradoEn = desde
            fun medida() = base?.let { b -> Medida(quien, apagada, ultimos - b, vistoEn - baseEn, ignora, baseDeMonstruos?.let { m -> monstruos?.let { it - m } }) }
        }
        private val vistos = HashMap<String, Uno>()

        private fun clave(quien: String) = quien.trim().lowercase()

        /**
         * [quien] está en [mapa], en una salida donde no recogen todos, con la recogida [apagada] en su bot o encendida, y lleva [recogidos]
         * objetos de los monstruos de ese mapa en la sesión ([Botin.de]). Al cambiar de mapa o de recogida se mide de nuevo; pasada la
         * [GRACIA_MS], lo que lleva es el punto de partida. Desde la v1.373, también si tiene lo de los monstruos en sus «Objetos ignorados»
         * ([ignora]: otra forma, otra medida) y los [monstruos] que lleva contados en la sesión.
         */
        @Synchronized fun mirar(quien: String, mapa: String, apagada: Boolean, recogidos: Long, ahora: Long, ignora: Boolean = false, monstruos: Long? = null) {
            val k = clave(quien)
            val u = vistos[k]?.takeIf { it.mapa == mapa && it.apagada == apagada && it.ignora == ignora } ?: Uno(quien.trim(), mapa, apagada, ignora, ahora).also { vistos[k] = it }
            u.miradoEn = ahora
            if (ahora - u.desde < GRACIA_MS) return
            val base = u.base
            // El punto de partida; o la cuenta de la sesión volvió a empezar (otra conexión): se mide desde ahí.
            val deNuevo = base == null || recogidos < base || (monstruos != null && u.baseDeMonstruos?.let { monstruos < it } == true)
            if (deNuevo) { u.base = recogidos; u.baseEn = ahora; u.baseDeMonstruos = monstruos }
            u.ultimos = recogidos; u.vistoEn = ahora; u.monstruos = monstruos
        }

        /** [quien] ya no está en una salida así (terminó, cambió de mapa, recogen todos): lo suyo no se compara más. */
        @Synchronized fun dejar(quien: String) { vistos.remove(clave(quien)) }

        @Synchronized fun olvidar() = vistos.clear()

        /**
         * A uno le cambió la recogida (v1.373): lo de todos se mide de nuevo desde [ahora], con su gracia. Lo que le llega a quien recoge
         * depende de cómo están los demás; sin esto su medida mezclaba lo de antes del cambio con lo de después.
         */
        @Synchronized fun deNuevo(ahora: Long) {
            vistos.replaceAll { _, u -> Uno(u.quien, u.mapa, u.apagada, u.ignora, ahora).also { it.miradoEn = u.miradoEn } }
        }

        /** Lo medido hasta ahora a cada uno. */
        @Synchronized fun medidas(): List<Medida> = vistos.values.mapNotNull { it.medida() }

        /**
         * Lo que dicen las medidas, con todos mirados hace poco ([RONDA_MS]) y medidos al menos [VENTANA_MS] (v1.373: la ronda entera), o
         * null si todavía no se puede decir: al que más recibe de los que recogen le
         * llegaron [UMBRAL] objetos o más, y a uno de los que no recogen le llega a un ritmo parecido (un tercio o más: el juego no salta
         * su turno) o a ninguno le llega casi nada (menos de un décimo: sí lo salta). Entre medio no se dice nada.
         *
         * Con un punto de [partida] (v1.373), si no les llega se mira además lo que le llega ahora a quien recoge: si le subió hacia lo
         * [Partida.esperado] (a la mitad o más), lo de los demás le pasa; si sigue como antes (un quinto o menos), se pierde; entre medio se
         * sigue midiendo, y a las tres ventanas se dice lo que más se le parece. Mientras unos tienen una forma y otros otra (se está
         * cambiando), solo se dice si a los de la forma nueva les sigue llegando.
         */
        @Synchronized fun concluir(partida: Partida? = null): Conclusion? {
            // La ronda entera (v1.373): al que hace mucho que no se mira ya no se lo cuenta, y con uno a medio mirar se espera. Antes se
            // concluía con el primero que llegaba a la ventana, sin los demás.
            val ultimo = vistos.values.maxOfOrNull { it.miradoEn } ?: return null
            vistos.values.removeIf { ultimo - it.miradoEn > SIN_MIRAR_MS }
            if (vistos.values.any { ultimo - it.miradoEn > RONDA_MS }) return null
            // Con uno recién llegado (volvió de la tienda) o recién cambiado se espera a que su medida llegue a la ventana: entre cuántos se
            // reparte se sabe con todos.
            if (vistos.values.any { (it.medida()?.ms ?: 0L) < VENTANA_MS }) return null
            val medidas = medidas()
            // El que más recibe; con lo mismo, el primero por su nombre (que no dependa del orden en que se miraron).
            val elQueMas = compareBy<Medida> { it.ritmo }.thenByDescending { it.quien.lowercase() }
            val recoge = medidas.filter { !it.retenido }.maxWithOrNull(elQueMas)?.takeIf { it.objetos >= UMBRAL } ?: return null
            val formas = vistos.values.mapNotNull { Forma.de(it.apagada, it.ignora) }.toSet()
            val nueva = formas.maxByOrNull { it.ordinal } ?: return null
            val mas = medidas.filter { it.forma == nueva }.maxWithOrNull(elQueMas) ?: return null
            // Entre cuántos se reparte ahora (los que reciben a un ritmo parecido) y cuántos de ellos recogen.
            val recogen = medidas.count { !it.retenido && it.ritmo >= recoge.ritmo / 3 }
            val reciben = recogen + medidas.count { it.retenido && it.ritmo >= recoge.ritmo / 3 }
            fun con(v: Veredicto) = Conclusion(v, mas, recoge, partida, reciben, recogen)
            return when {
                mas.objetos >= UMBRAL && mas.ritmo >= recoge.ritmo / 3 -> con(Veredicto.NO_SALTA)
                formas.size > 1 -> null
                medidas.any { it.retenido && it.ritmo > recoge.ritmo / 10 } -> null
                partida == null -> con(Veredicto.SALTA)
                recoge.objetos < UMBRAL_DE_PARTIDA -> null
                else -> {
                    val a = recoge.porCien; val b = partida.porCien
                    val sube = if (a != null && b != null && b > 0) a / b else if (partida.ritmo > 0) recoge.ritmo / partida.ritmo else return null
                    val de = (partida.esperado - 1).coerceAtLeast(0.0)
                    when {
                        sube >= 1 + de * 0.5 -> con(Veredicto.PASA)
                        sube <= 1 + de * 0.2 -> con(Veredicto.SE_PIERDE)
                        recoge.ms >= 3 * VENTANA_MS -> con(if (sube >= 1 + de * 0.35) Veredicto.PASA else Veredicto.SE_PIERDE)
                        else -> null
                    }
                }
            }
        }
    }
}
