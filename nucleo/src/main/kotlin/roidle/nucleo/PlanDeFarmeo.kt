package roidle.nucleo

/**
 * «Farmear el equipo» (v1.223, apagado de fábrica; FARMEO_DE_EQUIPO.md §5.2). Salidas, sin límite de tiempo (hasta la v1.351, con un
 * tope por día; Angel: «hay que quitarle el límite de tiempo»), a un mapa donde
 * caen las piezas de la build que le faltan a cada uno ([EquipoDeBuild.paraFarmear], v1.224: las que solo caen y la guía se pondría si
 * cayeran, también las alternativas para las cartas que ya tiene y las de la fase siguiente que ya se puede poner; antes solo las que la guía
 * marcaba «cae», que casi nunca salían). Las cartas no: caen 1 de cada 20.000 y se dejan al azar, a la Torre y al piloto del Álbum.
 *
 * Dos maneras, a elegir:
 * - [Modo.GRUPO]: van todos juntos («Seguir o líder») y cazan solo a los monstruos que sueltan esas piezas, como el farmeo de cartas.
 *   Siguen las curas y el tanque. El botín, con la regla que tengas: en bolsa común, cada pieza le toca por turnos a uno de los que recogen.
 * - [Modo.SOLO]: cada uno caza su zona con «Farmar por conta própria», siempre (v1.378; Angel, 26-dic: «Quita lo de si no aguantan sigan al
 *   líder»; hasta la v1.377, solo el que aguantaba solo en ese mapa, y donde nadie aguantaba la salida era en grupo). Con la bolsa común del grupo
 *   cazan todos a los monstruos de las piezas y lo que cae es de quien recoge (v1.371, [enSuZona]); con «Quien recoge, gana», cada uno a los de las
 *   suyas, y lo que cae en su zona es suyo. El líder nunca se separa (lleva al grupo) y el Sacerdote (o el que solo apoya) siempre acompaña a
 *   alguien: sigue al líder; si el Sacerdote es el líder, se queda con él el tanque (o el de más HP).
 *
 * El botín, como lo reparte el juego (v1.371; el asistente del juego, 25-dic, a tres preguntas de Angel):
 * - «Bolsa común»: lo de cada baja va por turnos a uno del grupo, también cuando cada uno farmea su zona, y el turno salta al muerto, al que
 *   está en otro mapa o canal y al que tiene la recogida apagada. Por eso en una salida solo recogen los que buscan una pieza ahí
 *   ([quienesRecogen], [Salida.recogen]): lo que mate cualquiera del grupo les toca a ellos. Antes una pieza le tocaba a su dueño 1 vez de
 *   cada tantas como fueran en el grupo. A los demás se les apaga la recogida mientras dura, siempre (v1.372); lo que se mide en vivo
 *   ([RecogidaDirigida.Vigia], [saltaElTurno]) solo cambia entre cuántos se cuentan las piezas. Medido en el juego con la v1.373
 *   ([RecogidaDirigida.MEDIDO]), el turno no salta a quien la tiene apagada y lo que se ignora no le llega a nadie: desde la v1.375 recogen
 *   todos ([recogenDe] no deja a nadie como «el que recoge») y cada pieza le toca a su dueño 1 vez de cada tantas como sean en el grupo.
 * - «Quien recoge, gana» («Quem pega, fica»): no reparte; lo que suelta un monstruo es de quien más daño le hizo. Cazando juntos, a cada
 *   uno por su parte del daño ([CazaEnGrupo.Resultado.parteDelDano]; antes, igual para todos los que pegan).
 *
 * Los que farmean cazan en su zona solo a los monstruos que sueltan sus piezas (v1.228, [Salida.ignorarDe]; los jefes nunca). Antes cazaban
 * su zona entera con lo que ignoran siempre, por miedo a quedarse sin nada que matar en una zona chica: pero con la zona que sea, el
 * camino hasta el siguiente monstruo de su pieza es el mismo, y cazando todo además pelea con los que no la sueltan (la cuenta del 14-dic,
 * NOVEDADES_WIKI §14: en las Pirámides (F3), una pieza cada 10,8 h contra 22,6 h). Los agresivos que ignora igual le pegan: están en su
 * riesgo, como siempre.
 *
 * La EXP, como la reparte el juego (v1.228): los que farmean siguen en el mapa y el canal del líder, así que con la EXP repartida todo lo
 * que mata cada uno va al mismo fondo y se divide entre todos, con el bono de todos. Antes al que farmea le quedaba la suya entera, sin
 * dividir ni bono, y el resto se dividía entre los del líder: la vista previa quedaba de 11 a 24 % abajo.
 *
 * Los mini jefes (v1.248, Angel: «que también busquen su equipo»): lo que sueltan (la Diadema de Fricca del Hydrolancer, la Armadura de
 * Goibne del Maero de Thanatos, el Clip de la Libélula) no cae de otros, y como pegan fuerte y tienen mucha vida, el mapa casi nunca quedaba
 * en «con pociones»: nunca se salía a buscarlo. Contra un mini jefe la salida también puede ser «arriesgada» solo por las pociones (cada
 * pelea se aguanta, pero se toman más de 400 por hora) si se reponen a tiempo ([TOPE_POCIONES_HORA]), nadie murió ahí hace poco y el que
 * más toma puede pagarlas ([noSale]). Sin salida, cada pieza dice por qué no ([porQueNo]: el mapa no abre, el grupo no aguanta…).
 *
 * Solo lo que vale lo que cuesta (v1.357; Angel, con la v307: «para que veas desde hace cuánto tiempo sigue farmeando el mismo equipo»). Hasta la
 * v1.356 todas las piezas valían lo mismo: Draus pasó más de una hora y media buscando una segunda Correa de Matyr que no le mejoraba nada (su
 * build la pone antes que el Rosario que llevaba), con el grupo ganando la cuarta parte de la EXP de su mejor mapa. Ahora cada una dice cuánto
 * mejora ([Pieza.mejora]): por la que casi no mejora ([MEJORA_MINIMA]) no se sale, y a un mapa se va si lo que mejoran las que caen ahí devuelve,
 * en [HORAS_DE_USO] horas de caza con ellas, la EXP que se deja de ganar buscándolas ([Salida.compensa]). No es un límite de tiempo: la que compensa se
 * busca hasta que cae.
 *
 * Encendido, se busca (v1.360; Angel, con la v311: «al activar la opción de farmear equipo en los 2 grupos solo 1 grupo va a hacerlo. Pero dejan de
 * conseguir el equipo tras cierto tiempo y deberían dejar de hacerlo hasta conseguirlo en el personaje indicado»). Lo de la v1.357 quedó en el orden:
 * se va primero a donde más provecho deja ([Salida.provecho]), pero ya no hace falta que la salida «compense» ni que dé una pieza cada 5 h (basta una
 * al día, [MINIMO_PIEZAS_HORA]); y del mapa donde ya se busca no se sale porque la cuenta cambie ([evaluar], [juntos]): se sale cuando cae la pieza,
 * cuando otro mapa rinde claramente más o cuando alguien muere ahí. Lo que cuesta se sigue diciendo ([Salida.pago]).
 */
object PlanDeFarmeo {
    enum class Modo { GRUPO, SOLO }

    /**
     * Uno del grupo (el líder, la principal, primero). [apoyo]: solo apoya o es Sacerdote, nunca farmea solo; [evitar]: lo que ignora su
     * bot; [farmarPorConta]: el servidor le ofrece «Farmar por conta própria» ([EstadoBot.farmarPorConta]).
     */
    data class Integrante(
        val nombre: String, val yo: Luchador, val clase: String?, val build: Build?, val mochila: List<EnMochila>,
        val lider: Boolean = false, val apoyo: Boolean = false, val tanque: Boolean = false,
        val habilidades: List<HabilidadOfensiva> = emptyList(), val spMax: Int = 0, val pocion: Pocion? = null,
        val evitar: Set<Int> = emptySet(), val farmarPorConta: Boolean = false,
        /** «Lo que rinda más» (v1.230): también lo de fuera de la build que cae y rinde claramente más ([EquipoDeBuild.paraFarmear]). */
        val fueraDeLaBuild: Boolean = false,
        /** Su zeny (v1.248; null = no se sabe): contra un mini jefe, el que más pociones toma tiene que poder pagarlas ([noSale]). */
        val zeny: Long? = null,
        /**
         * El peso que le queda para pociones al salir de la tienda (v1.248; ×10, como lo cuenta el servidor; null = no se sabe): hasta el 68 % de
         * su máximo, como compra la tienda, menos lo que no vende, sin contar las pociones de HP que lleva. Contra un mini jefe, el que más
         * pociones toma tiene que cargar las de cada viaje ([porViaje]).
         */
        val pesoLibre: Long? = null,
        /**
         * Si se buscan sus piezas (v1.281): con «Farmear el equipo» apagado en su ficha, caza con el grupo pero lo suyo no cuenta para elegir la
         * salida ([piezas] vacío).
         */
        val buscaPiezas: Boolean = true,
        /** Lo que sube su botín (v1.352; [BonoDeDrop.cuenta]): el VIP, el objeto que usaría en la salida y el Evento de Botín. */
        val botin: BonosDeBotin = BonosDeBotin(),
        /** Las que le faltan, ya miradas por su teléfono (v1.385, [CuentaCompartida.piezas]): lo que vale cada una se mide allá. Null: se miran aquí. */
        val yaMiradas: List<Pieza>? = null,
    )

    /**
     * Una pieza de la build de [quien] que no tiene y cae de monstruos; [razon]: por qué la quiere y [mejora]: cuánto le mejora, en % de la EXP por
     * hora del grupo (v1.357; [EquipoDeBuild.Objetivo]; null = no se sabe, cuenta como [SIN_MEDIR]).
     */
    data class Pieza(val quien: String, val itemId: Int, val nombre: String, val razon: String = "", val mejora: Double? = null)

    /**
     * Cuántas de [pieza] le llegan a su dueño por hora (ya contando la regla del botín). [cuenta] (v1.378): lo que cuenta al elegir el mapa, con lo que
     * mata cada uno en su zona según su riesgo ahí ([PilotoDelPase.peso]); en grupo, lo mismo.
     */
    data class Aporte(val pieza: Pieza, val porHora: Double, val cuenta: Double = porHora)

    /**
     * Lo que se toma de pociones en una salida «arriesgada» solo por las pociones contra un mini jefe (v1.248): quién toma más ([quien]: el
     * tanque del grupo, o el que farmea su zona), cuántas por hora ([porHora]), de cuál ([pocion]) y lo que cuestan por hora ([zenyHora]).
     */
    data class Gasto(val quien: String, val porHora: Double, val pocion: String, val zenyHora: Double,
                     /** Si es «arriesgada» solo por las pociones; si no (v1.360), es el mapa donde ya se buscaba y la cuenta pasó a «aguanta apenas» ([juntos]). */
                     val porPociones: Boolean = true) {
        fun texto(): String = if (porPociones) "arriesgado solo por las pociones: $quien toma ~${miles(porHora)} $pocion por hora (≈ ${compacto(zenyHora)} z)"
            else "ahora la cuenta dice que el grupo aguanta apenas: sigue porque ya busca ahí, y si mueren ahí lo deja"
    }

    data class Salida(
        val mapa: String, val modo: Modo,
        /** Lo que ignora el grupo del líder: en grupo, todo menos los monstruos de las piezas; solo, lo de siempre del líder. */
        val ignorar: List<Int>,
        /** Los que cazan su zona con «Farmar por conta própria» ([Modo.SOLO]). */
        val farmean: Set<String>,
        /** Quién acompaña a quién: el Sacerdote al líder, o el que se queda con el Sacerdote cuando él es el líder. */
        val acompanan: Map<String, String>,
        val aportes: List<Aporte>,
        val abatesHora: Double,
        val riesgo: Riesgo,
        /** El monstruo que más piezas da (el que se muestra y el objetivo del grupo). */
        val objetivo: Int,
        /**
         * La EXP base por hora de cada uno mientras dura (v1.226; por nombre): en grupo, la del grupo cazando solo a los monstruos de las
         * piezas; cada uno en su zona, lo de todos en un fondo y la misma parte para cada uno, como en el juego (v1.228). Para la vista
         * previa: cuánto cuesta.
         */
        val expHora: Map<String, Double> = emptyMap(),
        /**
         * Cada uno en su zona (v1.228): lo que ignora el bot de cada uno que farmea (por nombre), todo el mapa menos los monstruos que
         * sueltan sus piezas ([objetivosDe]). Quien no busca nada ahí no está (v1.378): caza todo el mapa, con lo que ignora siempre.
         */
        val ignorarDe: Map<String, List<Int>> = emptyMap(),
        /** Los monstruos que caza cada uno que farmea (v1.228; por nombre): los que sueltan sus piezas. */
        val objetivosDe: Map<String, List<Int>> = emptyMap(),
        /** Contra un mini jefe, «arriesgada» solo por las pociones (v1.248): lo que se toma ([Gasto]); null si el riesgo llega a «con pociones». */
        val gasto: Gasto? = null,
        /** Los bonos de botín que se contaron (v1.352; [BonosDeBotin.texto]), vacío sin ninguno. */
        val contando: String = "",
        /** Las que se están terminando (v1.353; [PiezasEmpezadas]): ya le cayeron a otro que las buscaba y a estos todavía no. */
        val terminando: List<Pieza> = emptyList(),
        /**
         * La EXP que deja de ganar el grupo mientras dura, en % de la de su mejor mapa (v1.357; [expDelMejorMapa]); null = no se sabe, y no se compara.
         */
        val cuesta: Double? = null,
        /**
         * Quiénes dejan la recogida encendida mientras dura (v1.371; vacío = todos, como siempre): con «Bolsa común» el turno del botín salta
         * al que la tiene apagada, y lo que mata cualquiera del grupo les toca a estos ([quienesRecogen]).
         */
        val recogen: Set<String> = emptySet(),
        /**
         * Cada uno en su zona con la bolsa común del grupo (v1.371, [enSuZona]): la regla no pasa a «Quien recoge, gana» mientras dura, y
         * los que siguen con el líder cazan también solo a los monstruos de las piezas ([ignorar]).
         */
        val enBolsaComun: Boolean = false,
        /** De los que recogen, los que no buscan nada ahí (v1.372, [PlanDeFarmeo.sinZeny]): siguen recogiendo por haberse quedado sin zeny. */
        val sinZeny: Set<String> = emptySet(),
        /** Cada uno en su zona: a quién le cuesta ese mapa, según el cálculo (v1.378); caza su zona igual. */
        val justos: List<PilotoDelPase.Justo> = emptyList(),
    ) {
        val piezasHora: Double get() = aportes.sumOf { it.porHora }
        /** La EXP base por hora de todo el grupo mientras dura (v1.226). */
        val expHoraGrupo: Double get() = expHora.values.sum()
        /** Lo que suben la EXP por hora (en %) las piezas que caen en una hora de búsqueda (v1.357). */
        val mejoraHora: Double get() = aportes.sumOf { it.porHora * (it.pieza.mejora ?: SIN_MEDIR) }
        /** Lo mismo, con lo que cuenta para elegir el mapa (v1.378; [Aporte.cuenta]). */
        val valeHora: Double get() = aportes.sumOf { it.cuenta * (it.pieza.mejora ?: SIN_MEDIR) }
        /** Las horas de caza con las piezas que devuelven la EXP que cuesta buscarlas (v1.357); null si no se sabe lo que cuesta. */
        val sePagaEn: Double? get() = cuesta?.let { c -> if (c <= 0) 0.0 else if (mejoraHora <= 0) Double.POSITIVE_INFINITY else c / mejoraHora }
        /** Si vale lo que cuesta (v1.357): se paga en [horas] de caza, o no se sabe lo que cuesta. */
        fun compensa(horas: Double = HORAS_DE_USO): Boolean = (sePagaEn ?: 0.0) <= horas
        /** Lo que queda de una hora de búsqueda (v1.357), en % de una hora de EXP: lo que dan sus piezas en [HORAS_DE_USO] horas menos lo que cuesta. */
        val provecho: Double get() = valeHora * HORAS_DE_USO - (cuesta ?: 0.0)

        fun texto(datos: DatosDelJuego): String {
            // Cada uno que farmea, con lo que caza en su zona (v1.228): «Redingo (solo Momia)».
            val como = if (modo == Modo.SOLO) "cada uno en su zona: " + farmean.joinToString(", ") { f ->
                f + (objetivosDe[f].orEmpty().mapNotNull { datos.monstruos[it]?.nombre }.distinct().takeIf { it.isNotEmpty() }
                    ?.let { " (solo ${it.joinToString(", ")})" } ?: "")
            } + (if (acompanan.isNotEmpty()) " · " + acompanan.entries.joinToString(", ") { (a, b) -> "$a va con $b" } else "")
                else "en grupo"
            val porQuien = aportes.groupBy { it.pieza.quien }.entries.joinToString(" · ") { (q, l) ->
                "$q: " + l.sortedByDescending { it.porHora }.joinToString(", ") { "${it.pieza.nombre} (una cada ${cada(it.porHora)})" }
            }
            return "${datos.mapas[mapa]?.nombre ?: mapa} · $como · $porQuien" + recogida().let { if (it.isEmpty()) "" else " · $it" } +
                (gasto?.let { " · ${it.texto()}" } ?: "") + justos.joinToString("") { " · ${it.texto()}" } +
                (if (contando.isNotEmpty()) " · contando $contando" else "") + listOf(terminar(), pago()).filter { it.isNotEmpty() }.joinToString("") { " · $it" }
        }

        /**
         * «recoge solo Lanza (Bolsa común: lo que mata cualquiera del grupo va a quien recoge)» (v1.371), o vacío si recogen todos. Con quien sigue
         * recogiendo por haberse quedado sin zeny y, si lo medido dice que el juego no salta el turno ([saltaElTurno]), sin prometerlo (v1.372).
         */
        fun recogida(): String {
            if (recogen.isEmpty()) return ""
            val quienes = (if (recogen.size == 1) "recoge solo " else "recogen solo ") + recogen.joinToString(" y ")
            val porQue = when {
                // Lo que falta probar o lo que ya se probó de las otras formas de quitarles la recogida (v1.373).
                !saltaElTurno -> "a los demás se les apaga la recogida; lo medido hasta ahora: el juego les sigue dando su turno de la Bolsa común" + when {
                    RecogidaDirigida.sabido.isEmpty() -> ""
                    RecogidaDirigida.porProbar().isNotEmpty() -> ", y se prueba además con lo que sueltan los monstruos en sus «Objetos ignorados»"
                    else -> ", y con lo que sueltan los monstruos en sus «Objetos ignorados» tampoco le pasa a quien recoge"
                }
                recogen.size == 1 -> "Bolsa común: lo que mata cualquiera del grupo va a quien recoge"
                else -> "Bolsa común: lo que mata cualquiera del grupo va por turnos a quienes recogen"
            }
            val cortos = sinZeny.filter { c -> recogen.any { it.equals(c, ignoreCase = true) } }
            return "$quienes ($porQue" + (if (cortos.isEmpty()) "" else "; ${cortos.joinToString(" y ")} no busca${if (cortos.size > 1) "n" else ""} nada aquí, pero " +
                "tiene${if (cortos.size > 1) "n" else ""} menos de ${miles(ZENY_PARA_CEDER.toDouble())} z") + ")"
        }

        /** «sigue hasta que también le caiga Manto de Vali a Lanza» (v1.353), o vacío. */
        fun terminar(): String = if (terminando.isEmpty()) "" else "sigue hasta que también " + terminando.groupBy { it.nombre }.entries
            .joinToString(" y ") { (n, l) -> "le caiga $n a ${l.map { it.quien }.distinct().joinToString(" y ")}" }

        /** «un 42 % menos de EXP que en su mejor mapa; lo que mejora la devuelve en ≈ 15 h de caza» (v1.357); vacío si no se sabe o no cuesta. */
        fun pago(): String {
            val c = cuesta?.takeIf { it >= 0.5 } ?: return ""
            val h = sePagaEn ?: return ""
            return "un ${"%.0f".format(c)} % menos de EXP que en su mejor mapa; lo que ${if (aportes.size == 1) "mejora" else "mejoran"} la devuelve en " +
                (if (h > 9999) "más de 10.000 h" else "≈ ${miles(maxOf(h, 1.0))} h") + " de caza"
        }
    }

    /**
     * Menos que esto (piezas por hora entre todos: una al día), no se sale a un mapa nuevo. Hasta la v1.359 eran 0,2 (una cada 5 h) y además la
     * salida tenía que «compensar» ([Salida.compensa]): con «Farmear el equipo» encendido en sus dos grupos, a Angel (v311) uno no salía nunca (su
     * Dactilera caía una cada 6 h y su arco, una cada 8) y el otro dejaba la búsqueda a los 15 minutos. Encenderlo es decidir que se busquen: ahora se
     * sale por lo que haya, a donde más rinde ([Salida.provecho]), y la salida dice cada cuánto cae y lo que cuesta. Del mapa donde ya se busca no se
     * sale por esto ([evaluar]).
     */
    const val MINIMO_PIEZAS_HORA = 1.0 / 24

    /** Se cambia de mapa a mitad de una salida solo si otro deja esto más veces provecho ([Salida.provecho]; como el farmeo de cartas). */
    const val CAMBIO = 1.5

    /**
     * Lo menos que tiene que mejorar una pieza para salir por ella (v1.357), en % de la EXP por hora del grupo (o puntos de DEF de quien recibe los
     * golpes): por menos, ni se nota. La segunda Correa de Matyr de Draus frente a su Rosario daba −0,2.
     */
    const val MEJORA_MINIMA = 0.2
    /** Lo que cuenta la pieza que no se sabe cuánto mejora (v1.357: el arma de apoyo o de magia, la que pega más con una habilidad). */
    const val SIN_MEDIR = 1.0
    /**
     * Las horas de caza que se le da a lo que mejora para devolver la EXP que cuesta buscarlo (v1.357): más o menos lo que le falta a uno de nivel 80
     * hasta el 99. De las salidas de cada build, la mayoría se paga antes; las que no, casi todas no se pagan nunca.
     */
    const val HORAS_DE_USO = 150.0

    /**
     * Con menos zeny que esto, uno sigue recogiendo aunque no busque nada ahí: ya no puede pagar sus pociones ni su munición, y la salida no tiene
     * límite de tiempo. Al pasar de nuevo, vuelve a ceder (la salida se elige cada 15 min). En la v1.371 eran 200.000 z y seguía recogiendo quien
     * no le correspondía (Angel, 26-dic: uno con 79.568 z); desde la v1.372, solo quien de verdad se quedó sin nada, y la salida lo dice.
     */
    const val ZENY_PARA_CEDER = 20_000L

    /**
     * Si el juego salta el turno de la «Bolsa común» de quien tiene la recogida apagada. Lo dijo el asistente del juego, que avisa que puede
     * equivocarse: la caza lo mide en vivo ([RecogidaDirigida.Vigia]). Mientras lo medido diga que no, las piezas se cuentan repartidas entre
     * todos, como antes. La recogida se apaga igual a quien no busca nada ahí (v1.372): en la v1.371, con la primera medida en contra todos
     * volvían a recoger y no se volvía a probar.
     */
    @Volatile var saltaElTurno = true

    /**
     * Quiénes recogen en una salida con «Bolsa común» (v1.371): los que buscan ahí una pieza ([buscan]) y el que se quedó sin zeny
     * ([ZENY_PARA_CEDER]). Vacío si no hay nada que cambiar: recogen todos. Desde la v1.375, siempre vacío mientras la recogida no se dirija
     * ([RecogidaDirigida.dirige]): lo de cada baja va por turnos entre todos.
     */
    fun quienesRecogen(integrantes: List<Integrante>, buscan: Collection<String>): Set<String> =
        recogenDe(integrantes.map { it.nombre to it.zeny }, buscan)

    /** Lo mismo, con el nombre y el zeny de cada uno del grupo (null = no se sabe): también para lo que pide juntar una misión (v1.371). */
    fun recogenDe(grupo: List<Pair<String, Long?>>, buscan: Collection<String>): Set<String> {
        // Lo medido en el juego (v1.375, [RecogidaDirigida.MEDIDO]): ninguna opción del Bot le pasa a uno lo de otro. Recogen todos.
        if (buscan.isEmpty() || !RecogidaDirigida.dirige()) return emptySet()
        val r = grupo.filter { (nombre, zeny) -> busca(nombre, buscan) || (zeny != null && zeny < ZENY_PARA_CEDER) }.map { it.first }.toSet()
        return if (r.size >= grupo.size) emptySet() else r
    }

    /** De los que recogen ([recogenDe]), los que no buscan nada ahí: siguen recogiendo por haberse quedado sin zeny (v1.372, para decirlo). */
    fun sinZeny(grupo: List<Pair<String, Long?>>, buscan: Collection<String>): Set<String> =
        recogenDe(grupo, buscan).filter { !busca(it, buscan) }.toSet()

    private fun busca(nombre: String, buscan: Collection<String>) = buscan.any { it.trim().equals(nombre.trim(), ignoreCase = true) }

    /** Entre cuántos se reparte lo de cada baja con la «Bolsa común» (v1.372): los que recogen, si el juego salta el turno de los demás ([saltaElTurno]). */
    fun turnos(integrantes: Int, recogen: Set<String>): Int = if (recogen.isEmpty() || !saltaElTurno) integrantes else recogen.size

    /** Si [nombre] deja la recogida encendida cuando recogen [recogen] (vacío o null: todos). */
    fun recoge(nombre: String, recogen: Set<String>?): Boolean = recogen.isNullOrEmpty() || recogen.any { it.equals(nombre.trim(), ignoreCase = true) }

    /** Lo que mata por hora de cada monstruo el grupo, lo que es de [quien] con «Quien recoge, gana» (v1.371): su parte del daño. */
    private fun susBajas(r: CazaEnGrupo.Resultado, quien: String): Map<Int, Double> {
        val suya = r.parteDelDano.entries.firstOrNull { it.key.equals(quien, ignoreCase = true) }?.value ?: return emptyMap()
        return r.abatesPorMonstruo.mapValues { (mob, n) -> n * (suya[mob] ?: 0.0) }
    }

    /** Lo que tarda como mínimo en volver a la tienda por pociones (cada 10 min como mucho) y lo que tarda el viaje, en minutos (v1.248). */
    const val MIN_ENTRE_TIENDAS = 10.0
    const val MIN_VIAJE = 2.5

    /**
     * Las pociones por hora que se reponen a tiempo (v1.248), para una salida a un mini jefe «arriesgada» solo por las pociones: la app compra
     * hasta [CompraDePociones.TANDA_MAX] (300) en cada viaje a la tienda y va como mucho cada [MIN_ENTRE_TIENDAS] min, y la tanda tiene que
     * alcanzar para ese rato y el viaje: 300 en 12,5 min, ~1.440 por hora. Con eso sobra: en los 7,5 min que caza entre viaje y viaje toma 180.
     */
    const val TOPE_POCIONES_HORA = CompraDePociones.TANDA_MAX * 60.0 / (MIN_ENTRE_TIENDAS + MIN_VIAJE)

    /** Las pociones por hora que se reponen a tiempo trayendo [carga] de cada viaje (v1.248; con 300, [TOPE_POCIONES_HORA]). */
    fun topePorHora(carga: Int): Double = carga * 60.0 / (MIN_ENTRE_TIENDAS + MIN_VIAJE)

    /**
     * Cuántas de [pocion] trae [quien] de cada viaje a la tienda (v1.248): hasta [CompraDePociones.TANDA_MAX], o las que le entren en su
     * [Integrante.pesoLibre] (las Compactas pesan menos, pero cuestan 8 veces más: no se cuentan).
     */
    fun porViaje(quien: Integrante?, pocion: Pocion, datos: DatosDelJuego): Int {
        val libre = quien?.pesoLibre ?: return CompraDePociones.TANDA_MAX
        val peso = (datos.objeto(pocion.id)?.peso ?: 0).toLong()
        if (peso <= 0) return CompraDePociones.TANDA_MAX
        return (libre / peso).coerceIn(0L, CompraDePociones.TANDA_MAX.toLong()).toInt()
    }

    /** Las horas de pociones que tiene que poder pagar el que más toma, con las que ya lleva (v1.248; la salida se vuelve a mirar cada 15 min). */
    const val HORAS_DE_POCIONES = 1.0

    /** Lo que hace falta para salir (v1.248: contra un mini jefe, también «arriesgado» solo por las pociones). */
    const val PARA_SALIR = "Para salir, un mapa con riesgo hasta «con pociones» (contra un mini jefe, también «arriesgado» solo por las pociones, " +
        "si se reponen a tiempo) tiene que dar al menos una pieza al día entre todos."

    /** «1.390» (v1.248): miles con punto, como en el juego. */
    fun miles(v: Double): String = String.format(java.util.Locale.US, "%,.0f", v).replace(',', '.')

    /**
     * Por qué la salida a [mapa] no puede ser con este riesgo (v1.248), o null si puede: hasta «con pociones», siempre; «arriesgado» solo
     * por las pociones ([porPociones]: cada pelea se aguanta, según el cálculo o lo medido), solo contra un mini jefe ([contraMini]) y si
     * [bebe] (el que más toma: el tanque, o el que caza solo) las repone a tiempo ([TOPE_POCIONES_HORA], o menos si no carga 300 por viaje:
     * [porViaje]), nadie murió ahí hace poco ([MemoriaDeMapas.murioHacePoco]) y puede pagar las de [HORAS_DE_POCIONES] con las que ya lleva
     * (si se sabe su zeny: [Integrante.zeny] de [quien]). El «arriesgado» porque una pelea queda justa y «te puede matar», nunca. [grupo]:
     * «el grupo», o el que caza solo.
     *
     * [yaAhi] (v1.360): ya se busca en ese mapa. La cuenta del riesgo cambia con cada medida (a Draus y SandSliner los sacó de la Fábrica de
     * Robots (2) a los 15 minutos, de «con pociones» a «el grupo aguanta apenas», sin que nadie hubiera muerto): de ahí no se sale por un
     * «arriesgado», del tipo que sea. Si de verdad no se aguanta lo dice la muerte, que deja ese mapa ([Gasto]). Sí se sale con el «te puede
     * matar» y si no alcanza el zeny para las pociones.
     *
     * [enDosTelefonos] (v1.385): el grupo no puede ir junto a la tienda y volver junto ([TiendaEnGrupo]), que es lo que hace segura esa salida.
     */
    fun noSale(riesgo: Riesgo, porPociones: Boolean, pocionesHora: Double, contraMini: Boolean, mapa: String, grupo: String, bebe: String,
               quien: Integrante?, pocion: Pocion, datos: DatosDelJuego, yaAhi: Boolean = false, enDosTelefonos: Boolean = false): String? {
        if (riesgo.orden <= Riesgo.POCIONES.orden) return null
        if (riesgo == Riesgo.MORTAL) return "$grupo no aguanta, te puede matar"
        val toma = "$bebe tomaría ~${miles(pocionesHora)} ${pocion.nombre} por hora"
        if (!yaAhi) {
            if (!porPociones) return "$grupo aguanta apenas"
            if (!contraMini) return "$toma, más de 400"
            if (enDosTelefonos) return "$toma y, en dos teléfonos, el grupo no va junto a la tienda"
            if (pocionesHora > TOPE_POCIONES_HORA) return "$toma, más de las ~${miles(TOPE_POCIONES_HORA)} que se reponen a tiempo"
            val carga = porViaje(quien, pocion, datos)
            if (pocionesHora > topePorHora(carga))
                return "$toma y con su peso carga ~${miles(carga.toDouble())} por viaje (se reponen ~${miles(topePorHora(carga))} por hora)"
            if (MotorDeCaza.correccion?.murioHacePoco(mapa) == true) return "ahí murió alguien hace poco y es arriesgado"
        }
        val zeny = quien?.zeny
        if (zeny != null) {
            val lleva = quien.mochila.filter { it.itemId == pocion.id && !it.equipado }.sumOf { it.cantidad }
            val cuesta = (pocionesHora * HORAS_DE_POCIONES - lleva).coerceAtLeast(0.0) * pocion.precio
            if (zeny < cuesta) return "a $bebe no le alcanza el zeny para una hora de pociones (~${compacto(cuesta)} z; tiene ${compacto(zeny.toDouble())})"
        }
        return null
    }

    /** Las clases del Sacerdote: siempre acompaña a alguien, aunque también ataque. */
    val SACERDOTES = setOf("Acolyte", "Priest", "High Priest")

    fun esSacerdote(clase: String?): Boolean = clase != null && Trascendidas.base(clase) in SACERDOTES

    /** «Una cada 3,5 h» o «una cada 40 min». */
    fun cada(porHora: Double): String {
        if (porHora <= 0) return "—"
        val h = 1 / porHora
        return if (h >= 1) "%.1f h".format(h) else "%.0f min".format(h * 60)
    }

    /**
     * Las piezas de la build de [i] que no tiene, caen de monstruos y se pondría si cayeran ([EquipoDeBuild.paraFarmear]; el arma, si es de
     * los que no simulan su arma: [Integrante.apoyo] o una build de magia; desde la v1.349, también la del que pega, si el motor dice que le sube
     * la EXP por hora: [ArmaQueCae]). Las que casi no mejoran lo que tiene, no (v1.357; [MEJORA_MINIMA]). [pegan]: cuántos del grupo pegan.
     */
    fun piezas(i: Integrante, datos: DatosDelJuego, pegan: Int = 1): List<Pieza> = if (!i.buscaPiezas) emptyList() else i.yaMiradas ?:
        (EquipoDeBuild.paraFarmear(i.build, i.yo.nivel, i.clase, i.mochila, datos, i.apoyo, fueraDeLaBuild = i.fueraDeLaBuild) +
            listOfNotNull(armaQueCae(i, datos, pegan)))
            .filter { datos.objeto(it.itemId)?.tipo != "Carta" && (it.mejora ?: SIN_MEDIR) >= MEJORA_MINIMA }
            .map { Pieza(i.nombre, it.itemId, EquipoDeBuild.nombreConRanuras(datos.objeto(it.itemId), it.itemId), it.razon, it.mejora) }
            .distinctBy { it.itemId }

    /**
     * El arma de su build que cae y que más le sube la EXP por hora (v1.349; [ArmaQueCae.buscar]); null si apoya, pega con magia o ninguna rinde. Lo que
     * le sube a él es su parte de lo que mata el grupo: entre los que [pegan] (v1.357).
     */
    private fun armaQueCae(i: Integrante, datos: DatosDelJuego, pegan: Int): EquipoDeBuild.Objetivo? {
        if (i.apoyo || i.build == null || Runas.perfil(i.build, datos).first) return null
        val puesta = i.mochila.firstOrNull { it.equipado && it.puesto and 2L != 0L } ?: return null
        val suyas = i.build.equipoCompleto.flatMap { f -> f.piezas.filter { it.ranura == RanuraDeBuild.ARMA }.flatMap { it.todas } }.toSet()
        val clave = listOf(i.build.id, i.yo.nivel, i.clase, i.mochila.filter { it.equipado }.map { it.itemId to it.refino },
            i.mochila.filter { it.itemId in suyas }.map { it.itemId }.distinct().sorted(), i.habilidades?.map { it.id }?.sorted(), i.spMax,
            i.evitar.sorted(), i.pocion?.id).joinToString("|")
        val m = ArmaQueCae.buscarGuardado(i.nombre, clave) {
            ArmaQueCae.buscar(i.yo, i.clase, i.build, i.mochila, datos, i.habilidades, i.spMax, i.pocion, i.evitar, i.zeny)
        } ?: return null
        return EquipoDeBuild.Objetivo(m.itemId, RanuraDeBuild.ARMA, ArmaQueCae.razon(m, puesta, datos), m.mejoraPct / pegan.coerceAtLeast(1))
    }

    /**
     * Por qué no hay salida, para la pantalla (v1.224): a nadie le falta una pieza que caiga y rinda más que lo que tiene, o lo que falta no cae
     * donde el grupo aguanta (o cae menos de [MINIMO_PIEZAS_HORA] por hora).
     */
    fun sinSalida(integrantes: List<Integrante>, datos: DatosDelJuego): String {
        val pegan = integrantes.count { !it.apoyo }
        val listas = integrantes.associate { it.nombre to piezas(it, datos, pegan) }.filterValues { it.isNotEmpty() }
        if (listas.isEmpty()) return "Nadie tiene piezas de la build por farmear: lo que le falta a cada uno se compra en la plaza de Prontera, ya lo tiene " +
            "o no rinde más que lo que lleva, o casi nada (las alternativas con encaje cuentan cuando ya tiene la carta)."
        return "Por farmear: " + listas.entries.joinToString(" · ") { (q, l) -> "$q: " + l.joinToString(", ") { it.nombre } } +
            ". Pero ningún mapa donde caen deja al grupo a salvo (riesgo hasta «con pociones»; contra un mini jefe, también «arriesgado» solo " +
            "por las pociones) o da al menos una pieza al día."
    }

    /**
     * Sin piezas por farmear, pero sin haber medido todavía lo que vale cada bono para alguno ([PesosDeRunas]; v1.358): no se puede decir que a
     * nadie le falta nada. Pasa los primeros minutos después de conectar; al medirse se vuelve a elegir.
     */
    const val TODAVIA_MIDO = "Todavía mido lo que vale cada pieza para cada personaje (tarda unos minutos al conectar); después elijo qué buscar."

    /** Lo que busca cada uno y por qué, para el registro (v1.224). */
    fun porQue(aportes: List<Aporte>): String = aportes.map { it.pieza }.distinctBy { it.quien to it.itemId }.groupBy { it.quien }.entries
        .joinToString(" · ") { (q, l) -> "$q: " + l.joinToString("; ") { p -> p.nombre + (if (p.razon.isNotBlank()) " (${p.razon})" else "") } }

    /** Los monstruos de [mapa] (la wiki y el catálogo del servidor). */
    fun monstruos(mapa: String, datos: DatosDelJuego, catalogo: Catalogo?): Set<Int> =
        (datos.mapas[mapa]?.spawn.orEmpty().map { it.first } + catalogo?.mapa(mapa)?.monstruos.orEmpty().map { it.id }).toSet()

    /**
     * La chance por abate (en diezmilésimas, la de las cartas ya en 0,5) de que [mob] suelte [item] en [mapa] (v1.238: en la Guarida de los
     * Jefes, a la mitad para los que también viven fuera; [DatosDelJuego.monstruo]); 0 si no lo suelta.
     */
    fun chance(mob: Int, item: Int, datos: DatosDelJuego, mapa: String? = null): Double {
        val m = datos.monstruo(mob, mapa) ?: return 0.0
        val c = m.drops.firstOrNull { it.first == item }?.second ?: return 0.0
        return datos.chancePorAbate(item, c, m.jefe)
    }

    /** Cuántas de [item] caen por hora en [mapa] con [abates] de cada monstruo (como [Rendimiento.objetoHora]) y el [botin] de quien los mata. */
    fun porHora(item: Int, abates: Map<Int, Double>, datos: DatosDelJuego, mapa: String? = null, botin: BonosDeBotin = BonosDeBotin()): Double =
        abates.entries.sumOf { (mob, n) ->
            n * minOf(10000.0, chance(mob, item, datos, mapa) * botin.para(datos.monstruos[mob]?.jefe == true)) / 10000.0
        } * MotorDeCaza.ELITE_PROMEDIO

    /** Los bonos de botín de los que pegan (v1.352), para decirlos. */
    private fun contando(integrantes: List<Integrante>, matan: Set<String>): String =
        BonosDeBotin.texto(integrantes.filter { it.nombre.lowercase() in matan }.map { it.nombre to it.botin })

    /**
     * La EXP base por hora de todo [grupo] en el de [mapas] que más le da (v1.357), sin más riesgo que «con pociones» y con lo que ignora siempre
     * ([evitar]): lo que deja de ganar mientras busca una pieza en otro ([Salida.cuesta]). Null si no aguanta ninguno.
     */
    fun expDelMejorMapa(mapas: Collection<String>, grupo: List<CazaEnGrupo.Miembro>, datos: DatosDelJuego, catalogo: Catalogo?, expRepartida: Boolean,
                        calibracion: Double = 1.0, evitar: Set<Int> = emptySet()): Double? =
        mapas.mapNotNull { CazaEnGrupo.rendimiento(it, grupo, datos, catalogo, expRepartida, calibracion, evitar) }
            .filter { it.riesgo.orden <= Riesgo.POCIONES.orden }.maxOfOrNull { it.expHora.values.sum() }?.takeIf { it > 0 }

    /**
     * La salida: de los mapas donde cae alguna pieza de la lista de alguien, abiertos para todos ([nivelMin]) y no [descartados] (la app deja
     * los mapas a los que no llega y, v1.248, donde se murió en la salida), el que más les mejora el equipo por hora a los que las necesitan,
     * descontada la EXP que cuesta ([Salida.provecho], v1.357; antes, el que más piezas daba, valieran lo que valieran). Con [actual] se sigue en él
     * mientras otro no dé [CAMBIO] veces más. Null si ninguno llega a [MINIMO_PIEZAS_HORA]. [grupo]: el mismo
     * grupo con que el autopiloto elige el mapa (el líder primero), con los mismos nombres que [integrantes]; [botinComun]: la regla del
     * botín que tienes elegida (vale para las salidas en grupo).
     */
    fun elegir(
        integrantes: List<Integrante>, grupo: List<CazaEnGrupo.Miembro>, modo: Modo, botinComun: Boolean,
        nivelMin: Int, datos: DatosDelJuego, catalogo: Catalogo?, expRepartida: Boolean, calibracion: Double = 1.0,
        actual: String? = null, descartados: Set<String> = emptySet(),
    ): Salida? = evaluar(integrantes, grupo, modo, botinComun, nivelMin, datos, catalogo, expRepartida, calibracion, actual, descartados).salida

    /**
     * Lo que se miró para elegir la salida (v1.227): la elegida ([salida], null si ninguna llega), cada mapa que se probó ([opciones]: los
     * seguros, también los que dan menos de [MINIMO_PIEZAS_HORA]) y la lista de cada uno. Para decir, sin salida, cuánto le caería a cada
     * uno ([porQueNo]).
     */
    data class Evaluacion(
        val salida: Salida?, val opciones: List<Salida>, val listas: Map<String, List<Pieza>>,
        /** Los mapas donde cae algo y no se probaron o no sirven, con por qué (v1.248; mapa → razón): para [porQueNo]. */
        val descartes: Map<String, String> = emptyMap(),
    )

    /**
     * Como [elegir], con lo que se miró ([Evaluacion]). [empezadas] (v1.353): las que ya le cayeron a uno de los que las buscaban y a otro no
     * ([PiezasEmpezadas]); van antes que lo demás ([terminar]). [expMejor] (v1.357; [expDelMejorMapa]): la EXP por hora del grupo en su mejor mapa,
     * para lo que cuesta cada salida; null, no se compara.
     */
    fun evaluar(
        integrantes: List<Integrante>, grupo: List<CazaEnGrupo.Miembro>, modo: Modo, botinComun: Boolean,
        nivelMin: Int, datos: DatosDelJuego, catalogo: Catalogo?, expRepartida: Boolean, calibracion: Double = 1.0,
        actual: String? = null, descartados: Set<String> = emptySet(), empezadas: Set<PiezasEmpezadas.Una> = emptySet(),
        expMejor: Double? = null, enDosTelefonos: Boolean = false,
    ): Evaluacion {
        if (integrantes.isEmpty() || grupo.isEmpty()) return Evaluacion(null, emptyList(), emptyMap())
        val pegan = grupo.count { it.ataca }
        val listas = integrantes.associate { it.nombre to piezas(it, datos, pegan) }
        val todas = listas.values.flatten()
        if (todas.isEmpty()) return Evaluacion(null, emptyList(), listas)
        // Por qué no sirve cada mapa donde cae algo (v1.248): para decirlo pieza por pieza sin salida.
        val porQue = LinkedHashMap<String, String>()
        val mapas = todas.flatMap { p -> datos.objeto(p.itemId)?.dondeCae.orEmpty().filter { !it.legendario && it.por100 > 0 }.map { it.mapa } }
            .distinct().filter { m -> datos.mapas[m]?.spawn?.isNotEmpty() == true }.filter { m ->
                when {
                    m in descartados -> { porQue[m] = "se dejó ${MapasDejados.HORAS} h: no se llegó o alguien murió ahí"; false }
                    !AccesoDelGrupo.entran(m, nivelMin, datos, catalogo) -> { porQue[m] = "abre en el nivel ${AccesoDelGrupo.abre(m, datos, catalogo)}"; false }
                    else -> true
                }
            }
        fun conLoQueCuesta(s: Salida) = if (expMejor == null || expMejor <= 0) s else s.copy(cuesta = ((1 - s.expHoraGrupo / expMejor) * 100).coerceAtLeast(0.0))
        // Cada uno en su zona, siempre (v1.378), si alguien puede separarse; si no, en grupo.
        val separados = modo == Modo.SOLO && PilotoDelPase.papeles(integrantes).pueden.isNotEmpty()
        val opciones = mapas.mapNotNull { m ->
            val enGrupo = juntos(m, integrantes, listas, grupo, botinComun, datos, catalogo, expRepartida, calibracion, porQue, yaAhi = m == actual, enDosTelefonos)
            if (!separados) return@mapNotNull enGrupo?.let(::conLoQueCuesta)
            // El mapa sirve si ahí aguanta el grupo junto, como en todo lo que caza, o cada uno en su zona. Con la bolsa común del grupo cazan todos a
            // los monstruos de las piezas y recoge quien las busca (v1.371); con «Quien recoge, gana», cada uno a los de las suyas. Con la bolsa común
            // elegida va la primera, que no cambia la regla del grupo, salvo que la otra deje claramente más (varios buscando piezas distintas: [CAMBIO]).
            fun enZonas(enBolsaComun: Boolean) = enSuZona(m, integrantes, listas, grupo, datos, catalogo, expRepartida, calibracion, enBolsaComun, enDosTelefonos)
                ?.takeIf { enGrupo != null || it.justos.isEmpty() }?.let(::conLoQueCuesta)
            val dos = sinMuertes(listOfNotNull(if (botinComun) enZonas(true) else null, enZonas(false)))
            if (dos.size == 2 && mejorQue(dos[1], dos[0])) dos[1] else dos.firstOrNull()
        }
        opciones.forEach { porQue.remove(it.mapa) }
        terminar(opciones, empezadas, actual, integrantes.size)?.let { return Evaluacion(it, opciones, listas, porQue) }
        // Las que dan alguna pieza (v1.360: una al día entre todos; ya no se les pide una cada 5 h ni que «compensen»). La de ahora, la dé cada
        // cuanto la dé: la búsqueda se deja cuando cae la pieza, no porque la cuenta cambie un poco de una vez a otra.
        val salen = sinMuertes(opciones.filter { it.mapa == actual && it.piezasHora > 0 || it.piezasHora >= MINIMO_PIEZAS_HORA })
        val mejor = salen.maxByOrNull { it.provecho } ?: return Evaluacion(null, opciones, listas, porQue)
        val sigue = salen.firstOrNull { it.mapa == actual }
        return Evaluacion(if (sigue != null && !mejorQue(mejor, sigue)) sigue else mejor, opciones, listas, porQue)
    }

    /**
     * Si [otra] vale el cambio desde [sigue], donde ya se busca (v1.360): deja más provecho y sus piezas valen [CAMBIO] veces más por hora. Antes
     * se comparaba solo el provecho, que ahora puede ser negativo (la salida que no «compensa» también se hace): con dos casi iguales se iba y venía.
     */
    private fun mejorQue(otra: Salida, sigue: Salida): Boolean = otra.provecho > sigue.provecho && otra.valeHora >= sigue.valeHora * CAMBIO

    /**
     * Las [salidas] donde a nadie lo pueden matar en su zona o, si en todas puede morir alguien, todas (v1.378, como [PilotoDelPase.sinMuertes]): si la
     * pieza solo cae ahí se va igual, y con dos muertes en una hora la app deja ese mapa.
     */
    private fun sinMuertes(salidas: List<Salida>): List<Salida> = salidas.filter { it.riesgo != Riesgo.MORTAL }.ifEmpty { salidas }

    /**
     * La salida que termina lo empezado (v1.353, Angel: «si solo le cae a 1 deja de buscarlo para el otro»): donde más caen esas piezas a los que les
     * faltan; la de [actual] mientras otra no dé [CAMBIO] veces más de ellas. No se les pide el mínimo de siempre sino la parte de uno solo:
     * con [MINIMO_PIEZAS_HORA] entre todos se salió a buscarla, y al que falta le toca lo mismo que entonces. Null si no hay nada empezado o ya no
     * cae donde el grupo aguanta.
     */
    private fun terminar(opciones: List<Salida>, empezadas: Set<PiezasEmpezadas.Una>, actual: String?, cuantos: Int): Salida? {
        if (empezadas.isEmpty()) return null
        fun suyas(s: Salida) = s.aportes.filter { PiezasEmpezadas.Una(PiezasEmpezadas.clave(it.pieza.quien), it.pieza.itemId) in empezadas }
        fun rinde(s: Salida) = suyas(s).sumOf { it.porHora }
        val sirven = sinMuertes(opciones.filter { it.mapa == actual && rinde(it) > 0 || rinde(it) >= MINIMO_PIEZAS_HORA / cuantos.coerceAtLeast(1) })
        val mejor = sirven.maxWithOrNull(compareBy({ rinde(it) }, { it.piezasHora })) ?: return null
        val sigue = sirven.firstOrNull { it.mapa == actual }
        val elegida = if (sigue != null && rinde(mejor) < rinde(sigue) * CAMBIO) sigue else mejor
        return elegida.copy(terminando = suyas(elegida).map { it.pieza })
    }

    /**
     * Por qué no hay salida, pieza por pieza (v1.227): lo más que le cae a cada uno en los mapas que se probaron (cada cuánto, dónde y cómo:
     * en grupo, con la regla del botín, o en su zona) o, si no le cae en ninguno, por qué no sirven los mapas donde más cae (v1.248,
     * [Evaluacion.descartes]: «abre en el nivel 89», «el grupo no aguanta, te puede matar»…; antes, para todas «donde cae, el grupo no aguanta
     * o no le abre a todos»). Antes de la v1.227 decía solo «ningún mapa… o da al menos una pieza cada 5 h». Sin piezas por farmear,
     * [sinSalida].
     */
    fun porQueNo(e: Evaluacion, integrantes: List<Integrante>, datos: DatosDelJuego): String {
        val listas = e.listas.filterValues { it.isNotEmpty() }
        if (listas.isEmpty()) return sinSalida(integrantes, datos)
        val piezas = listas.entries.joinToString(" · ") { (q, l) -> "$q: " + l.joinToString(", ") { p ->
            val mejor = e.opciones.mapNotNull { s -> s.aportes.filter { it.pieza.quien == p.quien && it.pieza.itemId == p.itemId }.sumOf { it.porHora }
                .takeIf { it > 0 }?.let { s to it } }.maxByOrNull { it.second }
            p.nombre + (mejor?.let { (s, ph) -> " (lo más, una cada ${cada(ph)}: ${datos.mapas[s.mapa]?.nombre ?: s.mapa}, " +
                (if (s.modo == Modo.SOLO && s.farmean.any { it.equals(q, ignoreCase = true) }) "en su zona" else "en grupo") + ")" }
                ?: " (${dondeNo(p, e, datos) ?: "donde cae, el grupo no aguanta o no le abre a todos"})")
        } }
        val bonos = BonosDeBotin.texto(integrantes.filter { !it.apoyo }.map { it.nombre to it.botin })
        return "Por farmear: $piezas" + (if (bonos.isEmpty()) "" else " · contando $bonos") + ". $PARA_SALIR"
    }

    /**
     * Por qué no sirven los mapas donde más cae [p] (v1.248): los dos donde más cae de los que tienen razón en [Evaluacion.descartes], juntos
     * si es la misma («en Torre de Thanatos (F3) y Torre de Thanatos (F5): el grupo aguanta apenas»). Null si no hay ninguno.
     */
    private fun dondeNo(p: Pieza, e: Evaluacion, datos: DatosDelJuego): String? =
        datos.objeto(p.itemId)?.dondeCae.orEmpty().filter { !it.legendario && it.por100 > 0 }.sortedByDescending { it.por100 }.map { it.mapa }
            .distinct().mapNotNull { m -> e.descartes[m]?.let { m to it } }.take(2).takeIf { it.isNotEmpty() }
            ?.groupBy({ it.second }, { datos.mapas[it.first]?.nombre ?: it.first })?.entries
            ?.joinToString("; ") { (razon, mapas) -> "en ${mapas.joinToString(" y ")}: $razon" }

    /**
     * Todos juntos en [mapa], cazando solo a los monstruos que sueltan alguna pieza de la lista. Con riesgo hasta «con pociones» o, si entre
     * ellos hay un mini jefe, también «arriesgado» solo por las pociones ([noSale], v1.248). Si el riesgo no deja, por qué queda en [porQue].
     */
    fun juntos(
        mapa: String, integrantes: List<Integrante>, listas: Map<String, List<Pieza>>, grupo: List<CazaEnGrupo.Miembro>, botinComun: Boolean,
        datos: DatosDelJuego, catalogo: Catalogo?, expRepartida: Boolean, calibracion: Double,
        porQue: MutableMap<String, String>? = null,
        /** Ya se busca en este mapa (v1.360): no se deja porque la cuenta del riesgo pase a «arriesgado» ([noSale]). */
        yaAhi: Boolean = false, enDosTelefonos: Boolean = false,
    ): Salida? {
        val todas = listas.values.flatten()
        val enMapa = monstruos(mapa, datos, catalogo)
        val objetivos = enMapa.filter { mob -> todas.any { chance(mob, it.itemId, datos) > 0 } }.toSet()
        if (objetivos.isEmpty()) return null
        // Los agresivos que hacen daño y el grupo vence no se ignoran (v1.271, [Ignorados]): también los mata, para que no se junten.
        val ignorar = Ignorados.juzgar(enMapa - objetivos, mapa, grupo, datos, grupo.any { Ignorados.enCautela(it.nombre, mapa) }).ignorar.sorted()
        val r = CazaEnGrupo.rendimiento(mapa, grupo, datos, catalogo, expRepartida, calibracion, ignorar.toSet()) ?: return null
        if (r.abatesHora <= 0) return null
        // Las pociones las toma el tanque: la de su bot o, sin ella, la Roja (como en [CazaEnGrupo.rendimiento]).
        val tanque = r.tanque ?: "el tanque"
        val pocion = grupo.firstOrNull { it.nombre == r.tanque }?.pocion ?: Pociones.de(emptyList(), datos)
        noSale(r.riesgo, r.arriesgadoPorPociones, r.pocionesHora, objetivos.any { datos.monstruos[it]?.mini == true }, mapa, "el grupo", tanque,
            integrantes.firstOrNull { it.nombre.equals(r.tanque, ignoreCase = true) }, pocion, datos, yaAhi, enDosTelefonos)?.let { porQue?.put(mapa, it); return null }
        val gasto = if (r.riesgo == Riesgo.ARRIESGADO) Gasto(tanque, r.pocionesHora, pocion.nombre, r.pocionesHora * pocion.precio, r.arriesgadoPorPociones) else null
        // A quién le llega, como lo reparte el juego (v1.371). En bolsa común, lo de cada baja va por turnos a uno del grupo y salta al que
        // tiene la recogida apagada: recogen solo los que buscan una pieza ahí ([quienesRecogen]) y les toca todo (antes, 1 de cada tantas
        // como fueran en el grupo). Con «Quien recoge, gana» es de quien más daño le hizo al monstruo: a cada uno, por su parte del daño
        // (antes, igual para todos los que pegan; el que solo apoya no hace daño y no se queda con nada).
        val atacan = grupo.filter { it.ataca }.map { it.nombre.lowercase() }.toSet()
        // Lo que sube el botín es de quien mata (v1.352): lo suyo, con «Quien recoge, gana»; en bolsa común, el promedio de los que pegan.
        val suBotin = integrantes.associate { it.nombre.lowercase() to it.botin }
        val delGrupo = BonosDeBotin.promedio(integrantes.filter { it.nombre.lowercase() in atacan }.map { it.botin })
        val buscanAhi = if (!botinComun) emptyList() else todas.filter { p -> objetivos.any { chance(it, p.itemId, datos) > 0 } }.map { it.quien }
        val recogen = quienesRecogen(integrantes, buscanAhi)
        val turnos = turnos(integrantes.size, recogen)
        val aportes = todas.mapNotNull { p ->
            val porHora = if (botinComun) (if (recoge(p.quien, recogen)) porHora(p.itemId, r.abatesPorMonstruo, datos, mapa, delGrupo) / turnos else 0.0)
                else porHora(p.itemId, susBajas(r, p.quien), datos, mapa, suBotin[p.quien.lowercase()] ?: BonosDeBotin())
            Aporte(p, porHora).takeIf { it.porHora > 0 }
        }
        val objetivo = objetivos.maxByOrNull { mob -> todas.sumOf { (r.abatesPorMonstruo[mob] ?: 0.0) * chance(mob, it.itemId, datos, mapa) } } ?: objetivos.first()
        return Salida(mapa, Modo.GRUPO, ignorar, emptySet(), emptyMap(), aportes, r.abatesHora, r.riesgo, objetivo, r.expHora, gasto = gasto,
            contando = contando(integrantes, atacan), recogen = recogen, sinZeny = sinZeny(integrantes.map { it.nombre to it.zeny }, buscanAhi))
    }

    /**
     * Cada uno en su zona de [mapa]: farmean todos los que pueden separarse ([PilotoDelPase.papeles]: ni el líder, ni el Sacerdote o el que solo apoya,
     * ni el que se queda con el Sacerdote líder), siempre (v1.378; Angel, 26-dic: «Quita lo de si no aguantan sigan al líder»). Hasta la v1.377, quien no
     * aguantaba solo según el cálculo, o no buscaba nada ahí con «Quien recoge, gana», iba con el líder. A quién le cuesta ese mapa lo dice
     * [Salida.justos], y cuenta menos al elegirlo ([Aporte.cuenta]); contra un mini jefe, «arriesgado» solo por las pociones que se reponen a tiempo
     * ([noSale], v1.248) va en [Salida.gasto], como siempre.
     *
     * Quien busca una pieza que suelta un monstruo común de ahí caza nada más que a esos (v1.228); quien no busca nada, todo el mapa con lo de siempre,
     * como los que siguen con el líder. La EXP, la del juego: con la EXP repartida, un fondo para todos (v1.228). Null si nadie puede separarse o ahí no
     * le cae nada a nadie.
     *
     * [enBolsaComun] (v1.371; Angel, 25-dic: «si en un grupo de cuatro se está activa con todos farmear por su cuenta… y se está farmeando
     * un equipamiento en específico de un personaje, si los demás personajes apagan la recogida… le caerá solamente al que tiene la recogida
     * activada»): con la bolsa común del grupo. Todos cazan los monstruos que sueltan las piezas de cualquiera, también los que siguen con el líder.
     * Lo de cada baja va por turnos a los que recogen ([quienesRecogen]: los que buscan una pieza ahí), mate quien mate. Sin [enBolsaComun] la regla
     * pasa a «Quien recoge, gana» mientras dura, como hasta la v1.369: lo que cae en su zona es suyo y, con el líder, de quien más daño hace.
     */
    fun enSuZona(
        mapa: String, integrantes: List<Integrante>, listas: Map<String, List<Pieza>>, grupo: List<CazaEnGrupo.Miembro>,
        datos: DatosDelJuego, catalogo: Catalogo?, expRepartida: Boolean, calibracion: Double,
        enBolsaComun: Boolean = false, enDosTelefonos: Boolean = false,
    ): Salida? {
        val lider = integrantes.firstOrNull { it.lider } ?: integrantes.first()
        val papeles = PilotoDelPase.papeles(integrantes)
        if (papeles.pueden.isEmpty()) return null
        val enMapa = monstruos(mapa, datos, catalogo)
        // Los jefes (los MVP) nunca son objetivo de quien farmea solo (su pieza, si también la suelta un común, la busca en el común). Los
        // mini jefes sí (v1.248).
        fun comun(mob: Int) = datos.monstruos[mob]?.jefe != true
        fun conMini(mobs: Collection<Int>) = mobs.any { datos.monstruos[it]?.mini == true }
        // Con la bolsa común (v1.371): las piezas de cualquiera que suelta un común de aquí, y esos monstruos, para todos.
        val buscadas = listas.values.flatten().filter { p -> enMapa.any { comun(it) && chance(it, p.itemId, datos) > 0 } }
        val deTodos = enMapa.filter { mob -> comun(mob) && buscadas.any { chance(mob, it.itemId, datos) > 0 } }.toSet()
        if (enBolsaComun && deTodos.isEmpty()) return null
        val aportes = ArrayList<Aporte>()
        // Con la bolsa común: lo que cae por hora de cada pieza entre todos los que farmean, con el bono de quien mata; y lo que cuenta (v1.378).
        val caen = LinkedHashMap<Pieza, Double>()
        val cuentan = LinkedHashMap<Pieza, Double>()
        val propia = LinkedHashMap<String, Double>()
        val ignorarDe = LinkedHashMap<String, List<Int>>()
        val objetivosDe = LinkedHashMap<String, List<Int>>()
        val justos = ArrayList<PilotoDelPase.Justo>()
        var ignoranTodos = enMapa
        var abates = 0.0
        var riesgo = Riesgo.SEGURO
        // El que más pociones toma, si la salida queda «arriesgada» solo por ellas contra un mini jefe (v1.248).
        var gasto: Gasto? = null
        fun suma(quien: String, r: Riesgo, porPociones: Boolean, porHora: Double, pocion: Pocion, contraMini: Boolean, mata: Double) {
            abates += mata
            if (r.orden > riesgo.orden) riesgo = r
            if (r.orden <= Riesgo.POCIONES.orden) return
            if (noSale(r, porPociones, porHora, contraMini, mapa, quien, quien, integrantes.firstOrNull { it.nombre.equals(quien, ignoreCase = true) }, pocion, datos,
                    enDosTelefonos = enDosTelefonos) != null)
                justos += PilotoDelPase.Justo(quien, r, porHora, porPociones)
            else if (gasto == null || porHora > gasto!!.porHora) gasto = Gasto(quien, porHora, pocion.nombre, porHora * pocion.precio)
        }
        for (c in papeles.pueden) {
            propia[c.nombre] = 0.0
            val suyas = if (enBolsaComun) buscadas else listas[c.nombre].orEmpty().filter { p -> enMapa.any { comun(it) && chance(it, p.itemId, datos) > 0 } }
            // Solo los monstruos que sueltan sus piezas (v1.228; con la bolsa común, las de cualquiera): el resto del mapa, ignorado.
            val objetivos = if (enBolsaComun) deTodos else enMapa.filter { mob -> comun(mob) && suyas.any { chance(mob, it.itemId, datos) > 0 } }.toSet()
            // Él, con la munición que la app le pondría ahí (v1.357).
            val solo = CazaEnGrupo.Miembro(c.nombre, c.yo, habilidades = c.habilidades, spMax = c.spMax, pocion = c.pocion, mochila = c.mochila, zeny = c.zeny)
                .en(mapa, datos, if (suyas.isEmpty()) lider.evitar else enMapa - objetivos)
            // Sin los agresivos que le hacen daño y vence (v1.271, [Ignorados]): solo en su zona, nadie más los mata.
            val ignora = if (suyas.isEmpty()) lider.evitar
                else Ignorados.juzgar(enMapa - objetivos, mapa, listOf(solo), datos, Ignorados.enCautela(c.nombre, mapa)).ignorar.toSet()
            if (suyas.isNotEmpty()) { ignorarDe[c.nombre] = ignora.sorted(); objetivosDe[c.nombre] = objetivos.sorted() }
            val pocion = c.pocion ?: Pociones.de(emptyList(), datos)
            val r = MotorDeCaza.rendimiento(mapa, solo.yo, datos, catalogo, ignora, pocion, calibracion, null, c.habilidades, c.spMax) ?: continue
            if (r.abatesHora <= 0) continue
            suma(c.nombre, r.riesgo, r.arriesgadoPorPociones, r.pocionesHora, pocion, conMini(if (suyas.isEmpty()) enMapa - ignora else objetivos), r.abatesHora)
            propia[c.nombre] = r.expHora; ignoranTodos = ignoranTodos intersect ignora
            for (p in suyas) {
                val ph = MotorDeCaza.rendimiento(mapa, solo.yo, datos, catalogo, ignora, pocion, calibracion, p.itemId, c.habilidades, c.spMax)?.objetoHora ?: 0.0
                if (ph <= 0) continue
                // Lo que mata en su zona, con sus bonos (v1.352); nunca un MVP. Es suyo, o de quien recoge con la bolsa común.
                val porHora = ph * c.botin.para(false); val cuenta = porHora * PilotoDelPase.peso(r.riesgo)
                if (enBolsaComun) { caen[p] = (caen[p] ?: 0.0) + porHora; cuentan[p] = (cuentan[p] ?: 0.0) + cuenta } else aportes += Aporte(p, porHora, cuenta)
            }
        }
        val nombres = propia.keys.map { it.lowercase() }.toSet()
        val quedan = grupo.filter { it.nombre.lowercase() !in nombres }
        // La regla de los 15 niveles es de todo el grupo (los que farmean también cuentan): pasada, nadie divide.
        val niveles = integrantes.map { it.yo.nivel }
        val repartida = expRepartida && niveles.max() - niveles.min() <= 15
        // Los del líder cazan el mapa entero con lo que ignora siempre; con la bolsa común (v1.371), solo a los monstruos de las piezas, como
        // en grupo (sin los agresivos que les hacen daño y vencen, [Ignorados]): lo que matan también es de quien recoge.
        val ignoranQ = if (!enBolsaComun) lider.evitar
            else Ignorados.juzgar(enMapa - deTodos, mapa, quedan, datos, quedan.any { Ignorados.enCautela(it.nombre, mapa) }).ignorar.toSet()
        val rq = CazaEnGrupo.rendimiento(mapa, quedan, datos, catalogo, repartida, calibracion, ignoranQ)?.takeIf { it.abatesHora > 0 }
        if (rq != null) {
            suma(rq.tanque ?: lider.nombre, rq.riesgo, rq.arriesgadoPorPociones, rq.pocionesHora, quedan.firstOrNull { it.nombre == rq.tanque }?.pocion ?: Pociones.de(emptyList(), datos),
                conMini(enMapa - ignoranQ), rq.abatesHora)
            ignoranTodos = ignoranTodos intersect ignoranQ
        }
        if (abates <= 0) return null
        val pesoQ = PilotoDelPase.peso(rq?.riesgo ?: Riesgo.SEGURO)
        val atacan = quedan.filter { it.ataca }.map { it.nombre.lowercase() }.toSet()
        var recogen = emptySet<String>()
        var cortos = emptySet<String>()
        if (enBolsaComun) {
            // Con la bolsa común (v1.371): lo de cada baja, la de quien sea, va por turnos a los que recogen: los que buscan una pieza ahí.
            // Lo que matan los del líder cae con el promedio de sus bonos (v1.352).
            recogen = quienesRecogen(integrantes, buscadas.map { it.quien })
            cortos = sinZeny(integrantes.map { it.nombre to it.zeny }, buscadas.map { it.quien })
            val turnos = turnos(integrantes.size, recogen)
            val delLider = BonosDeBotin.promedio(integrantes.filter { it.nombre.lowercase() in atacan }.map { it.botin })
            for (p in buscadas) {
                val suyo = rq?.let { porHora(p.itemId, it.abatesPorMonstruo, datos, mapa, delLider) } ?: 0.0
                val total = (caen[p] ?: 0.0) + suyo
                if (total > 0 && recoge(p.quien, recogen)) aportes += Aporte(p, total / turnos, ((cuentan[p] ?: 0.0) + suyo * pesoQ) / turnos)
            }
        } else if (rq != null) {
            // Con el líder, «Quien recoge, gana»: de quien más daño le hizo al monstruo; a cada uno, por su parte del daño (v1.371).
            for (q in integrantes) if (q.nombre.lowercase() in atacan)
                listas[q.nombre].orEmpty().forEach { p ->
                    val ph = porHora(p.itemId, susBajas(rq, q.nombre), datos, mapa, q.botin)
                    if (ph > 0) aportes += Aporte(p, ph, ph * pesoQ)
                }
        }
        if (aportes.isEmpty()) return null
        // Entre todos no matan más de los que vuelven (v1.378, como en lo demás que se caza así: [PilotoDelPase.tope]): cada uno se mide como si el mapa
        // fuera suyo, y ahora se separan todos.
        val queda = PilotoDelPase.tope(mapa, abates, ignoranTodos, datos, catalogo) / abates
        // La EXP como la reparte el juego (v1.228).
        val exp = CazaEnGrupo.expEnZonas(propia, rq, quedan.map { it.nombre }, repartida).mapValues { it.value * queda }
        val acompanan = papeles.conElSacerdote?.let { mapOf(it.nombre to lider.nombre) }
            ?: integrantes.filter { it.apoyo && it !== lider }.associate { it.nombre to lider.nombre }
        val spawn = datos.mapas[mapa]?.spawn.orEmpty().toMap()
        val objetivo = enMapa.maxByOrNull { mob -> aportes.sumOf { (spawn[mob] ?: 1) * chance(mob, it.pieza.itemId, datos, mapa) } } ?: enMapa.first()
        return Salida(mapa, Modo.SOLO, ignoranQ.sorted(), propia.keys.toSet(), acompanan, aportes.map { it.copy(porHora = it.porHora * queda, cuenta = it.cuenta * queda) },
            abates * queda, riesgo, objetivo, exp, ignorarDe, objetivosDe, gasto, contando(integrantes, nombres + atacan), recogen = recogen, enBolsaComun = enBolsaComun,
            sinZeny = cortos, justos = justos)
    }

    /**
     * Lo que va en la lista de ignorados del bot de [nombre] (v1.228): si farmea su zona en [salida], todo el mapa menos los monstruos de
     * sus piezas ([Salida.ignorarDe]); si no, o si no busca nada ahí, null (lo de siempre).
     */
    fun ignorarDe(nombre: String, salida: Salida?): List<Int>? =
        salida?.takeIf { it.modo == Modo.SOLO }?.ignorarDe?.entries?.firstOrNull { it.key.equals(nombre.trim(), ignoreCase = true) }?.value

    /**
     * Lo que va en «No grupo» del bot de [nombre]: «farmar» si farmea en [salida] y el líder ya llegó al mapa; si no, «seguir». El líder no
     * se toca (lleva al grupo).
     */
    fun modoDe(nombre: String, salida: Salida?, liderEnElMapa: Boolean): String =
        if (salida != null && salida.modo == Modo.SOLO && liderEnElMapa && salida.farmean.any { it.equals(nombre.trim(), ignoreCase = true) })
            EditarConfig.FARMAR else EditarConfig.SEGUIR

    /**
     * El aviso de la Asa de Mosca automática del líder (v1.228; guía «Asa de Mosca» del 5-dic y notas 1.0.1 y 1.1.6), cuando la salida es de
     * cada uno en su zona y el bot de [lider] la tiene encendida ([EditarConfig.asaAutomatica]). La Asa del líder se lleva a todos los del
     * grupo que están vivos en su mapa y su canal, también a los que farmean por su cuenta: la de «sin monstruos» espera hasta 30 s si alguno
     * pelea o va hacia un monstruo y después se los lleva igual, a media pelea; las de escape (vida baja, rodeado, al ver un MVP) salen
     * enseguida. La guía lo dice: «quem prefere caçar sozinho no mesmo mapa sai do grupo, ou o líder desliga a Asa automática». La app no la
     * cambia (Angel decide): solo avisa. Null si no hace falta: en grupo, apagada o la cuenta sin VIP (el bot solo la usa con VIP; [vip]
     * null = no se sabe, y el aviso lo dice).
     */
    fun avisoAsa(salida: Salida?, lider: String, asa: EditarConfig.AsaAutomatica, vip: Boolean?): String? =
        if (salida == null || salida.modo != Modo.SOLO) null else avisoAsaEnZonas(salida.farmean, lider, asa, vip, "mientras dura la salida")

    /**
     * Lo mismo con cualquier caza de cada uno en su zona (v1.375: la de siempre, las cartas, el pase, una misión): [farmean], los que cazan la
     * suya; [cuanto], mientras qué.
     */
    fun avisoAsaEnZonas(farmean: Collection<String>, lider: String, asa: EditarConfig.AsaAutomatica, vip: Boolean?, cuanto: String = "mientras cazan su zona"): String? {
        if (farmean.isEmpty() || !asa.encendida || vip == false) return null
        val siVip = if (vip == null) ", si su cuenta tiene VIP (sin VIP el bot no la usa)" else ""
        val espera = if (asa.sinMonstruoSeg > 0) ": la de «sin monstruos» espera hasta 30 s si están peleando y después se los lleva igual, a media pelea" else ""
        return "Ojo: el Bot de $lider tiene encendida la Asa de Mosca automática (${asa.texto()})$siVip, y en el juego la Asa del líder se lleva " +
            "a todos los del grupo que están en su mapa, también a los que farmean su zona (${farmean.joinToString(", ")})$espera. " +
            "La guía del juego dice que el líder la apague. Para que farmeen sin cortes, apágala en el Bot de $lider $cuanto " +
            "(la app no la toca)."
    }

    /**
     * El aviso de «Copiar caçada do líder» (v1.228; pestaña Caçada del bot, nota 1.1.3): con el líder en el mapa, el bot de quien la tiene
     * encendida ataca los monstruos que marcó el líder, «ignorando a sua lista», y en su zona cazaría lo del líder y no solo los monstruos de
     * sus piezas. [copian]: los del grupo que la tienen encendida. La app no la cambia: solo avisa. Null si ninguno de los que farmean la tiene.
     */
    fun avisoCopiar(salida: Salida?, copian: Collection<String>): String? {
        if (salida == null || salida.modo != Modo.SOLO) return null
        val quienes = salida.farmean.filter { f -> copian.any { it.trim().equals(f, ignoreCase = true) } }
        if (quienes.isEmpty()) return null
        val uno = quienes.size == 1
        return "Ojo: ${quienes.joinToString(" y ")} ${if (uno) "tiene" else "tienen"} encendida «Copiar la caza del líder»: con el líder en el " +
            "mapa, su Bot ataca los monstruos que marcó el líder y no su lista, así que en su zona cazaría todo y no solo los de sus piezas. " +
            "Para que cace${if (uno) "" else "n"} solo esos, apágala en su Bot (pestaña Caza) mientras dura la salida (la app no la toca)."
    }

    /** «1,24 M», «980 k», «640» (v1.226). */
    fun compacto(v: Double): String {
        val a = kotlin.math.abs(v)
        val t = when {
            a >= 10_000_000 -> String.format(java.util.Locale.US, "%.1f M", a / 1e6)
            a >= 1_000_000 -> String.format(java.util.Locale.US, "%.2f M", a / 1e6)
            a >= 10_000 -> String.format(java.util.Locale.US, "%.0f k", a / 1e3)
            a >= 1_000 -> String.format(java.util.Locale.US, "%.1f k", a / 1e3)
            else -> String.format(java.util.Locale.US, "%.0f", a)
        }.replace('.', ',')
        return (if (v < 0) "−" else "") + t
    }

    /**
     * Lo que haría «Farmear el equipo» si lo enciendes (v1.226), para verlo antes: a dónde saldría y cómo, qué busca cada uno y cada cuánto
     * le cae, cuántas piezas por hora entre todos y lo que cuesta en EXP: la del grupo mientras dura ([Salida.expHora])
     * frente a la de ahora ([expHoraAhora], del mismo modelo, en el mapa donde caza). Sin salida, por qué ([motivo]: [sinSalida]). Al final,
     * los [avisos] (v1.228: [avisoAsa], [avisoCopiar]).
     */
    fun vistaPrevia(salida: Salida?, motivo: String, expHoraAhora: Double?, datos: DatosDelJuego,
                    avisos: List<String> = emptyList()): String {
        if (salida == null) return "Si lo enciendes, no saldría: $motivo"
        val exp = salida.expHoraGrupo
        val costo = when {
            exp <= 0 -> ""
            expHoraAhora == null || expHoraAhora <= 0 -> " · la EXP del grupo, ≈ ${compacto(exp)} por hora mientras dura"
            else -> {
                val cambio = (exp / expHoraAhora - 1) * 100
                " · la EXP del grupo, ≈ ${compacto(exp)} por hora mientras dura (cazando como ahora, ≈ ${compacto(expHoraAhora)}: " +
                    (if (cambio <= -0.5) "%.0f %% menos)".format(-cambio) else if (cambio >= 0.5) "%.0f %% más)".format(cambio) else "lo mismo)")
            }
        }
        return "Si lo enciendes, saldría a ${salida.texto(datos)} · ≈ ${"%.2f".format(salida.piezasHora)} piezas por hora entre todos$costo." + avisos.joinToString("") { " $it" }
    }

    /** Uno del grupo al empezar o al terminar una salida (v1.226): su EXP base ganada desde que conectó, su zeny y su mochila, con lo puesto. */
    data class Foto(val quien: String, val expGanada: Double, val zeny: Long?, val mochila: List<EnMochila>)

    /** Una pieza buscada que cayó (v1.226): para quién era ([pieza]), a quién le tocó y si ya la lleva puesta su dueño. */
    data class Cayo(val pieza: Pieza, val aQuien: String, val puesta: Boolean)

    /** Lo que dejó una salida (v1.226; [informe]). */
    data class Informe(
        val mapa: String,
        /** Desde que salió y en el mapa de la salida. */
        val minutos: Long, val enElMapaMin: Long,
        val cayeron: List<Cayo>,
        /** Las que se buscaban y no cayeron. */
        val faltaron: List<Pieza>,
        /** Las cartas encajadas mientras duró: quién, la carta y la pieza donde quedó. */
        val encajadas: List<Triple<String, Int, Int>>,
        /** La EXP base que ganó el grupo mientras duró, y la que ganaba por hora antes de salir (null = no se sabía). */
        val exp: Double, val expHoraAntes: Double?,
        /** Cuánto cambió el zeny de todos (null = no se sabe). */
        val zeny: Long?,
    ) {
        fun texto(datos: DatosDelJuego): String {
            val lugar = datos.mapas[mapa]?.nombre ?: mapa
            val tiempo = "$enElMapaMin min en el mapa" + (if (minutos > enElMapaMin) ", $minutos min desde que salió" else "")
            val cayo = if (cayeron.isEmpty()) "no cayó ninguna de las piezas que buscaba" else "cayó " + cayeron.joinToString(", ") { c ->
                c.pieza.nombre + if (c.aQuien.equals(c.pieza.quien, ignoreCase = true)) " para ${c.pieza.quien}" + (if (c.puesta) " (ya puesta)" else " (en su mochila)")
                    else " (la buscaba ${c.pieza.quien} y le tocó a ${c.aQuien})"
            }
            val falta = if (faltaron.isEmpty() || cayeron.isEmpty()) "" else " · siguen faltando " + faltaron.joinToString(", ") { "${it.nombre} (${it.quien})" }
            val cartas = if (encajadas.isEmpty()) "" else " · encajó " + encajadas.joinToString(", ") { (q, c, o) ->
                "${datos.objeto(c)?.nombre ?: "la carta $c"} en ${EquipoDeBuild.nombreConRanuras(datos.objeto(o), o)} ($q)"
            }
            val normal = expHoraAntes?.takeIf { it > 0 && minutos > 0 }?.let { it * minutos / 60.0 }
            val expTxt = " · EXP del grupo: +${compacto(exp)}" + (normal?.let { n ->
                " (cazando como antes de salir, ≈ +${compacto(n)}: " + (if (exp < n) "${compacto(n - exp)} menos)" else "nada menos)")
            } ?: "")
            val zenyTxt = zeny?.let { " · zeny: ${if (it >= 0) "+" else "−"}${String.format(java.util.Locale.US, "%,d", kotlin.math.abs(it)).replace(',', '.')}" } ?: ""
            return "$lugar ($tiempo): $cayo$falta$cartas$expTxt$zenyTxt."
        }
    }

    /**
     * Lo que dejó la salida a [mapa] (v1.226): de las piezas [buscadas] (las de todas sus elecciones), las que cayeron (lo que tiene cada uno
     * de más, en la mochila o puesto, entre [antes] y [despues]), a quién le tocaron y si su dueño se la puso; las que siguen faltando;
     * las cartas que se encajaron en lo puesto; la EXP base y el zeny que ganó el grupo. Una pieza que le tocó a otro (en bolsa común) cuenta
     * para quien la buscaba. Solo cuentan los que estaban al salir y siguen; lo que tienen, solo con la mochila leída las dos veces (vacía
     * al reconectar: si no, parecía que había perdido o ganado todo).
     */
    fun informe(mapa: String, buscadas: List<Pieza>, antes: List<Foto>, despues: List<Foto>, minutos: Long, enElMapaMin: Long,
                expHoraAntes: Double?): Informe {
        val pares = despues.mapNotNull { f -> antes.firstOrNull { it.quien.equals(f.quien, ignoreCase = true) }?.let { it to f } }
        val conMochila = pares.filter { (a, f) -> a.mochila.isNotEmpty() && f.mochila.isNotEmpty() }
        fun cuantas(l: List<EnMochila>, id: Int, puestas: Boolean = false) = l.filter { it.itemId == id && (!puestas || it.equipado) }.sumOf { it.cantidad }
        val cayeron = ArrayList<Cayo>()
        val faltaron = ArrayList<Pieza>()
        for ((id, piezas) in buscadas.distinctBy { it.quien.lowercase() to it.itemId }.groupBy { it.itemId }) {
            val pendientes = piezas.toMutableList()
            // Primero, a quien la buscaba y le tocó; después, las que le tocaron a otro, para los que la siguen buscando.
            val ganadas = conMochila.map { (a, f) -> f.quien to (cuantas(f.mochila, id) - cuantas(a.mochila, id)) }.filter { it.second > 0 }
                .sortedByDescending { (q, _) -> pendientes.any { it.quien.equals(q, ignoreCase = true) } }
            // Las que su dueño se puso: las que lleva puestas de más (con un accesorio repetido, la que ya llevaba no cuenta).
            val puestas = conMochila.associate { (a, f) -> f.quien.lowercase() to cuantas(f.mochila, id, true) - cuantas(a.mochila, id, true) }.toMutableMap()
            for ((q, n) in ganadas) repeat(n) {
                val p = pendientes.firstOrNull { it.quien.equals(q, ignoreCase = true) } ?: pendientes.firstOrNull() ?: return@repeat
                pendientes.remove(p)
                val k = p.quien.lowercase()
                val puesta = (puestas[k] ?: 0) > 0
                if (puesta) puestas[k] = puestas.getValue(k) - 1
                cayeron += Cayo(p, q, puesta)
            }
            faltaron += pendientes
        }
        val encajadas = conMochila.flatMap { (a, f) ->
            val previas = a.mochila.filter { it.equipado }.flatMap { it.cartasPuestas }.groupingBy { it }.eachCount().toMutableMap()
            f.mochila.filter { it.equipado }.flatMap { o -> o.cartasPuestas.map { o.itemId to it } }.mapNotNull { (o, c) ->
                val n = previas[c] ?: 0
                if (n > 0) { previas[c] = n - 1; null } else Triple(f.quien, c, o)
            }
        }
        val exp = pares.sumOf { (a, f) -> (f.expGanada - a.expGanada).coerceAtLeast(0.0) }
        val zenys = pares.mapNotNull { (a, f) -> val za = a.zeny; val zf = f.zeny; if (za != null && zf != null) zf - za else null }
        return Informe(mapa, minutos, enElMapaMin, cayeron, faltaron, encajadas, exp, expHoraAntes, zenys.takeIf { it.isNotEmpty() }?.sum())
    }
}
