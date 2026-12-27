package roidle.nucleo

import kotlin.math.max

/**
 * Lo que las habilidades suman a tus números y el servidor no muestra en ATK/ASPD (pre-renovación):
 * - Pasivas, siempre: maestrías de arma (ATK que no reduce la DEF; desde la v1.238 también las de hacha, libro, instrumento y látigo;
 *   desde la v1.240 la de lanza montado en el Peco Peco y la Velocidad del Taekwon sin arma), Pericia en Armamento (ATK y HIT), Puño Firme, Ataque Doble
 *   (daga) y Recuperación de HP.
 * - Buffs, solo si el bot los usa (están en su lista de habilidades o de apoyo): Rapidez con Dos Manos
 *   y Adrenalina Pura (−30 % de retraso con su arma), Fuerza Violenta (+5 % de daño por nivel), Manejo
 *   Perfecto (sin castigo de tamaño) y Grito de Guerra (+4 STR).
 */
object Maestrias {
    // Ids del juego (pre-renovación).
    const val MAESTRIA_ESPADA = 2        // +4 ATK por nivel con espada de una mano o daga
    const val MAESTRIA_DOS_MANOS = 3     // +4 por nivel con espada de dos manos
    const val RECUPERAR_HP = 4           // cada 10 s: 5·nv + 0,2 %·nv del HP máximo
    const val DRENAJE_DE_ALMAS = 364      // Gran Hechicero: SP al matar con magia de un solo objetivo (v1.374)
    const val RECUPERAR_SP = 9           // cada 10 s quieto: 6·nv + 0,4 %·nv del SP máximo
    const val ATAQUE_DOBLE = 48          // golpe doble con daga: 5 % por nivel (7 % Pícaro y Acosador)
    const val MAESTRIA_LANZA = 55        // +4 por nivel con lanza; +5 montado en el Peco Peco (v1.240)
    const val RAPIDEZ_DOS_MANOS = 60     // buff: −30 % de retraso con espada de dos manos
    const val MAESTRIA_MAZA = 65         // +3 por nivel con maza
    const val PUNO_FIRME = 105           // +4 ATK
    const val PERICIA_ARMAMENTO = 107    // +2 ATK y +2 HIT por nivel, con cualquier arma
    const val ADRENALINA = 111           // buff: −30 % de retraso con hacha o maza
    const val MANEJO_PERFECTO = 112      // buff: 100 % a todos los tamaños
    const val FUERZA_VIOLENTA = 113      // buff: +5 % de daño por nivel
    const val MAESTRIA_KATAR = 134       // +3 por nivel con katar
    const val MANO_DERECHA = 132         // con dos armas, la derecha pega el 50 % + 10 por nivel (v1.385; [SegundaArma])
    const val MANO_IZQUIERDA = 133       // y la izquierda, el 30 % (50 el Asesino Cruzado) + 10 por nivel
    const val GRITO_DE_GUERRA = 155      // buff: +4 STR
    const val PUNO_DE_HIERRO = 259       // +3 por nivel con nudillos o puños
    const val FLAGELO = 23               // Flagelo del Demonio (Flagelo do Mal): nivel × (nivel de base / 20 + 3) contra no muertos y demonios
    const val ODIO_FERAS = 126           // Azote Bestial (Ódio às Feras, del Cazador): +4 por nivel contra insectos y bestias
    const val APRENDER_POCIONES = 227    // Aprender Poções: +5 % por nivel a lo que curan las pociones
    // v1.238, de la tabla de maestrías del motor del juego (`Bs`): las que la app no contaba.
    const val MAESTRIA_HACHA = 226       // +3 por nivel con hacha (Alquimista)
    const val ESTUDIO_LIBROS = 274       // +5 por nivel con libro (Sabio; 3 en el juego original, 5 por la regla de este servidor)
    const val LECCIONES_MUSICA = Actuaciones.LECCIONES_MUSICA // +4 por nivel con instrumento (parche 1.1.13)
    const val LECCIONES_DANZA = Actuaciones.LECCIONES_DANZA   // +4 por nivel con látigo (parche 1.1.13)
    private const val LIBROS_POR_NIVEL = 5
    // v1.240, también de la tabla del motor (`Bs`, battle.cpp:2349-2352 y 2373-2375).
    const val BRANDIR_LANZA = 57         // Blandir Lanza (Brandir Lança): solo sale montado en el Peco Peco (`Requires.State: Riding`)
    const val MONTARIA = 63              // Montaria: la que deja subir al Peco Peco
    const val MAESTRIA_CABALLERIA = 64   // montado, el golpe tarda un 50 % más menos un 10 % por nivel (v1.243; motor del juego, `bc`)
    const val CORRER = 411               // Velocidad del Taekwon (Corrida): +10 ATK por nivel sin arma
    const val ACCION_EN_CADENA = 511      // del Pistolero: golpe doble con revólver o ametralladora, 5 % por nivel
    // Las que el servidor ya trae en sus números: solo se suman a quien se arma desde cero ([deCero], v1.385).
    const val OJO_DE_BUHO = 43           // +1 DES por nivel
    const val OJO_DE_BUITRE = 44         // +1 HIT por nivel
    const val EVASION_MEJORADA = 49      // +3 FLEE por nivel; 4 el Asesino, el Pícaro y sus trascendidas
    const val MAESTRIA_EN_ESQUIVAR = 265 // del Monje: +1,5 FLEE por nivel
    const val DRAGONOLOGIA = 284         // del Sabio: +2 INT cada dos niveles (2, 2, 4, 4, 6)
    const val ACCION_SIMPLE = 509        // del Pistolero: +2 HIT por nivel y un 1 % más de velocidad cada dos, con arma de fuego
    const val OJOS_DE_SERPIENTE = 510    // del Pistolero: +1 HIT por nivel con arma de fuego
    const val TRIPLE = 263               // Golpe Trifecta Furiosa (Combo Triplo): pasiva del Monje, en lugar del golpe normal (v1.303)

    /**
     * Cómo se llama en el juego en español cada habilidad de las notas (v1.242: antes «Maestría en Espada», «Grito de Guerra», «Puño
     * Firme»…). Una prueba los compara con `nombresHabilidades` de juego.json.
     */
    val NOMBRES: Map<Int, String> = mapOf(
        MAESTRIA_ESPADA to "Maestría de Espada", MAESTRIA_DOS_MANOS to "Maestría de Mandoble", RECUPERAR_HP to "Aumentar Recuperación de HP",
        DRENAJE_DE_ALMAS to "Drenaje de Almas", RECUPERAR_SP to "Aumentar Recuperación de SP", ATAQUE_DOBLE to "Doble Ataque", MAESTRIA_LANZA to "Maestría de Lanza",
        RAPIDEZ_DOS_MANOS to "Mandoble Acelerado", MAESTRIA_MAZA to "Maestría de Maza", PUNO_FIRME to "Vinculación de Empuñadura",
        PERICIA_ARMAMENTO to "Investigación de Armamento", ADRENALINA to "Ráfaga de Adrenalina", MANEJO_PERFECTO to "Perfección de Arma",
        FUERZA_VIOLENTA to "Propulsión Máxima", MAESTRIA_KATAR to "Maestría de Katar", GRITO_DE_GUERRA to "Rugido de Batalla",
        PUNO_DE_HIERRO to "Puños de Hierro", FLAGELO to "Flagelo del Demonio", ODIO_FERAS to "Azote Bestial", MAESTRIA_HACHA to "Maestría de Hacha",
        ESTUDIO_LIBROS to "Estudio", LECCIONES_MUSICA to "Lecciones de Música", LECCIONES_DANZA to "Lecciones de Baile",
        BRANDIR_LANZA to "Blandir Lanza", MONTARIA to "Montar Peco Peco", CORRER to "Velocidad", ACCION_EN_CADENA to "Acción en Cadena",
        MAESTRIA_CABALLERIA to "Maestría de Caballería", TRIPLE to "Golpe Trifecta Furiosa",
        MANO_DERECHA to "Maestría de Mano Derecha", MANO_IZQUIERDA to "Maestría de Mano Izquierda",
    )

    /** La probabilidad del Golpe Trifecta Furiosa en cada golpe normal (motor del juego: `qL` Monk 70 y Champion 80; `FL` 30 los demás). */
    fun probTriple(clase: String): Double = when (AjustesDelJuego.clave(clase)) { "monk" -> 0.70; "champion" -> 0.80; else -> 0.30 }
    fun nombre(id: Int): String = NOMBRES[id] ?: "habilidad $id"

    /** El ícono de estado «Riding» (EFST 27 de la tabla del cliente): montado en el Peco Peco. */
    const val EFST_MONTADO = 27

    /** Lo que da cada nivel de Maestría en Lanza: 5 montado en el Peco Peco, 4 a pie (motor del juego, `atkPorNivelMontado`). */
    fun lanzaPorNivel(montado: Boolean): Int = if (montado) 5 else 4

    /**
     * Lo que suma con daga cada nivel de Ataque Doble en la rama del Ladrón, en décimas de ATK (motor del juego, `b3`; v1.217). v1.331: el
     * Asesino Cruzado, 3,5 (juego 1.2.5; antes 2,5 como los demás).
     */
    private val DAGA_DEL_LADRON = mapOf("assassin" to 25, "assassincross" to 35, "rogue" to 25, "stalker" to 25)
    private fun dagaDelLadron(arma: String, nivel: Int, clase: String): Int =
        if (arma == "Dagger") nivel.coerceIn(0, 10) * (DAGA_DEL_LADRON[AjustesDelJuego.clave(clase)] ?: 0) / 10 else 0

    private val CON_HACHA_O_MAZA = setOf("1hAxe", "2hAxe", "Mace", "2hMace")

    /** Retraso estimado sin buffs, para no contar dos veces uno que ya estaba activo cuando el servidor dio el ASPD. */
    private fun amotionSinBuff(yo: Luchador): Int {
        val a = yo.atributos
        return Luchador.amotionBase(yo.clase, yo.armaTipo).let { b -> max(AjustesDelJuego.AMOTION_MINIMA_MS, b - b * (4 * a.agi + a.dex) / 1000) }
    }

    /** Las armas de fuego del Pistolero. */
    private val DE_FUEGO = setOf("Revolver", "Rifle", "Gatling", "Shotgun", "Grenade")

    /** Las armas con las que sale el golpe doble de Acción en Cadena (v1.385; motor del juego, `xL`; nota 1.1.10: «ela também funciona com metralhadora»). */
    val CON_CADENA = setOf("Revolver", "Gatling")
    /** Lo que multiplica ese golpe doble (el balance de Acción en Cadena para el Pistolero). */
    const val MULT_CADENA = 1.10

    /** Las clases cuya Evasión Mejorada suma 4 por nivel (motor del juego, `K1`); las demás, 3. */
    private val ESQUIVA_DE_CUATRO = setOf("assassin", "rogue", "assassincross", "stalker")

    /**
     * Lo que dan las pasivas que el servidor ya trae en sus números (v1.385; motor del juego, `jc`, `_S`, `AS`, `Bc` y `Bg`): [hit], [flee] y [tasa],
     * lo que cambia la suma de las tasas de su retraso en milésimas. Solo para quien se arma desde cero (los tiers y las combinaciones de la guía):
     * sin ellas el Pistolero salía con 30 de HIT de menos, el Cazador con 10 y el Pícaro con 40 de FLEE menos que en el juego.
     */
    data class DeCero(val hit: Int, val flee: Int, val tasa: Int)

    fun deCero(niveles: Map<Int, Int>, arma: String, clase: String): DeCero {
        fun nv(id: Int) = niveles[id] ?: 0
        val fuego = arma in DE_FUEGO
        return DeCero(
            hit = nv(OJO_DE_BUITRE) + if (fuego) 2 * nv(ACCION_SIMPLE) + nv(OJOS_DE_SERPIENTE) else 0,
            flee = nv(EVASION_MEJORADA) * (if (AjustesDelJuego.clave(clase) in ESQUIVA_DE_CUATRO) 4 else 3) + nv(MAESTRIA_EN_ESQUIVAR) * 3 / 2,
            tasa = (if (fuego) -10 * ((nv(ACCION_SIMPLE) + 1) / 2) else 0) - (if (arma == "Book") 5 * nv(ESTUDIO_LIBROS) else 0),
        )
    }

    /** Los atributos que dan las pasivas (v1.385; motor del juego, `qG`), para quien se arma desde cero: el servidor ya los trae. */
    fun atributosDeCero(niveles: Map<Int, Int>): Atributos {
        fun nv(id: Int) = niveles[id] ?: 0
        return Atributos(if (nv(PUNO_FIRME) > 0) 1 else 0, 0, 0, 2 * ((nv(DRAGONOLOGIA) + 1) / 2), nv(OJO_DE_BUHO), 0)
    }

    /** Las pasivas que dependen del tipo de arma (para volver a calcularlas si se prueba otra arma). */
    private val DE_ARMA = setOf(MAESTRIA_ESPADA, MAESTRIA_DOS_MANOS, MAESTRIA_LANZA, MAESTRIA_MAZA, MAESTRIA_KATAR, PUNO_DE_HIERRO, ATAQUE_DOBLE, 511,
        MAESTRIA_HACHA, ESTUDIO_LIBROS, LECCIONES_MUSICA, LECCIONES_DANZA, CORRER, MANO_DERECHA, MANO_IZQUIERDA)

    /**
     * El ATK de maestrías que da solo [arma] (Maestría en Espada con espada o daga, en Katar con katar…). Con daga, el Asesino, el Algoz,
     * el Desordeiro y el Perseguidor suman además 2,5 por nivel de Ataque Doble (3,5 el Asesino Cruzado desde la 1.2.5; sin decimales; motor del juego, v1.217) según su [clase].
     * v1.238: también la Maestría en Hacha, el Estudio de Libros y las Lecciones de Música y de Baile (desde el parche 1.1.13). v1.240:
     * la lanza da 5 por nivel [montado] en el Peco Peco, y sin arma la Velocidad del Taekwon suma 10 por nivel.
     */
    fun atkDeArma(arma: String, niveles: Map<Int, Int>, clase: String = "", montado: Boolean = false): Int {
        fun nv(id: Int) = niveles[id] ?: 0
        return dagaDelLadron(arma, nv(ATAQUE_DOBLE), clase) + (if (arma == "1hSword" || arma == "Dagger") 4 * nv(MAESTRIA_ESPADA) else 0) +
            (if (arma == "2hSword") 4 * nv(MAESTRIA_DOS_MANOS) else 0) +
            (if (arma == "1hSpear" || arma == "2hSpear") lanzaPorNivel(montado) * nv(MAESTRIA_LANZA) else 0) +
            (if (arma == "Mace" || arma == "2hMace") 3 * nv(MAESTRIA_MAZA) else 0) +
            (if (arma == "Katar") 3 * nv(MAESTRIA_KATAR) else 0) +
            (if (arma == "Knuckle" || arma == "Fist") 3 * nv(PUNO_DE_HIERRO) else 0) +
            (if (arma == "1hAxe" || arma == "2hAxe") 3 * nv(MAESTRIA_HACHA) else 0) +
            (if (arma == "Book") LIBROS_POR_NIVEL * nv(ESTUDIO_LIBROS) else 0) +
            (if (arma == "Musical") 4 * nv(LECCIONES_MUSICA) else 0) +
            (if (arma == "Whip") 4 * nv(LECCIONES_DANZA) else 0) +
            (if (arma == "Fist") 10 * nv(CORRER) else 0)
    }

    /** Las armas con las que sirve cada habilidad que depende del arma (maestrías, buffs de velocidad, Ataque Doble). */
    private val ARMAS_DE = mapOf(MAESTRIA_ESPADA to setOf("1hSword", "Dagger"), MAESTRIA_DOS_MANOS to setOf("2hSword"),
        MAESTRIA_LANZA to setOf("1hSpear", "2hSpear"), RAPIDEZ_DOS_MANOS to setOf("2hSword"), MAESTRIA_MAZA to setOf("Mace", "2hMace"),
        ADRENALINA to CON_HACHA_O_MAZA, MAESTRIA_KATAR to setOf("Katar"), PUNO_DE_HIERRO to setOf("Knuckle", "Fist"), ATAQUE_DOBLE to setOf("Dagger", "Katar"))

    /**
     * Las habilidades aprendidas ([niveles]: id → nivel; [nombre]: cómo se llama cada una) que no sirven con [arma] (v1.185): las
     * maestrías y los buffs de otra arma y los ataques que piden otra ([ReglasHabilidades.compatibleArma]). KnightSkuner tenía Rapidez
     * con Dos Manos Nv 6 y usaba lanza. Solo se avisa: un reset cuesta 1.000.000 de zeny (o un voto) y nunca se hace solo.
     */
    fun inutilesConArma(niveles: Map<Int, Int>, arma: String, nombre: (Int) -> String): List<String> {
        // Sin arma (o sin saberla) no se avisa: con el puño cualquier maestría «sobraría».
        if (arma.isBlank() || arma == "Unknown" || arma == "Fist") return emptyList()
        // Lo que pide otra aprendida no sobra (Golpe Fulminante en Remolino pide Maestría en Dos Manos 5 y Rapidez 10).
        fun requisito(id: Int) = REQUISITO_DE[id]?.keys?.any { (niveles[it] ?: 0) > 0 } == true
        return niveles.filter { (id, nv) -> nv > 0 && !requisito(id) && (ARMAS_DE[id]?.let { arma !in it } ?: !ReglasHabilidades.compatibleArma(id, arma)) }
            .map { (id, nv) -> "${nombre(id)} Nv $nv" }
    }

    /**
     * De qué habilidades es requisito cada una que depende del arma (id → (la que la pide → nivel que pide)), de la wiki del juego
     * (`skills.json`, preReq). Solo las que [inutilesConArma] podría marcar.
     */
    private val REQUISITO_DE: Map<Int, Map<Int, Int>> = mapOf(
        2 to mapOf(3 to 1), 3 to mapOf(60 to 1, 61 to 1, 62 to 5, 355 to 5, 356 to 10), 46 to mapOf(47 to 5, 124 to 5, 382 to 5),
        47 to mapOf(394 to 5), 48 to mapOf(376 to 5, 379 to 5), 55 to mapOf(56 to 1, 258 to 10, 357 to 5, 397 to 10, 398 to 9, 399 to 9),
        56 to mapOf(58 to 5, 59 to 3, 397 to 5), 58 to mapOf(57 to 3, 397 to 5), 60 to mapOf(62 to 10, 356 to 3), 65 to mapOf(481 to 10),
        111 to mapOf(112 to 2, 113 to 3), 134 to mapOf(136 to 4, 376 to 7, 406 to 5), 136 to mapOf(137 to 5, 406 to 5),
        259 to mapOf(261 to 2, 265 to 5, 370 to 7, 371 to 5, 372 to 5), 306 to mapOf(312 to 1), 309 to mapOf(310 to 3), 311 to mapOf(308 to 1),
        313 to mapOf(307 to 3), 316 to mapOf(394 to 1), 317 to mapOf(319 to 3, 320 to 3, 321 to 3, 322 to 3, 489 to 3), 319 to mapOf(306 to 10),
        320 to mapOf(311 to 10), 321 to mapOf(313 to 10), 322 to mapOf(309 to 10),
        323 to mapOf(324 to 3, 325 to 1, 395 to 7, 396 to 5, 487 to 10, 488 to 10), 324 to mapOf(394 to 1),
        325 to mapOf(327 to 3, 328 to 3, 329 to 3, 330 to 3, 489 to 3), 327 to mapOf(306 to 10), 328 to mapOf(311 to 10), 329 to mapOf(313 to 10),
        330 to mapOf(309 to 10), 500 to mapOf(501 to 1, 502 to 1, 503 to 5, 504 to 4, 505 to 4, 506 to 2, 507 to 1, 508 to 1),
        509 to mapOf(511 to 1, 512 to 5, 518 to 5), 510 to mapOf(506 to 10), 511 to mapOf(502 to 10, 515 to 3),
        512 to mapOf(503 to 10, 513 to 7, 514 to 5), 513 to mapOf(505 to 5), 515 to mapOf(516 to 5, 517 to 7), 516 to mapOf(517 to 5),
        517 to mapOf(504 to 10), 518 to mapOf(519 to 3), 519 to mapOf(520 to 5), 520 to mapOf(521 to 7), 525 to mapOf(526 to 5),
    )

    /**
     * Con katar, el golpe de la otra mano: 1 % + 2 % por nivel de Ataque Doble del daño de cada golpe básico (3 % a 21 %; wiki de Ataque
     * Doble). v1.186: antes no se contaba y los dos katar del Asesino pegaban un 21 % menos en el cálculo.
     */
    fun katarDeArma(arma: String, niveles: Map<Int, Int>): Double =
        if (arma == "Katar") (1 + 2 * (niveles[ATAQUE_DOBLE] ?: 0).coerceIn(0, 10)) / 100.0 else 0.0

    /** Las clases cuyo Ataque Doble con daga sale el 7 % por nivel (motor del juego, `md`); las demás, el 5 %. */
    private val DOBLE_DEL_PICARO = setOf("rogue", "stalker")

    /**
     * La probabilidad de golpe doble que da [arma] (Doble Ataque con daga; Acción en Cadena con revólver y, desde la v1.385, con ametralladora:
     * sin ella la build de ametralladora pegaba en la cuenta un 40 % menos que en el juego). v1.217: el Pícaro y el
     * Acosador con daga, 7 % por nivel (70 % en el 10; antes 50 % y su golpe salía un 10 % más bajo que en el juego). v1.331: el Asesino
     * Cruzado, 6 % por nivel (juego 1.2.5; antes 5 %).
     */
    fun dobleDeArma(arma: String, niveles: Map<Int, Int>, clase: String = ""): Double = when (arma) {
        "Dagger" -> (when (AjustesDelJuego.clave(clase)) { in DOBLE_DEL_PICARO -> 0.07; "assassincross" -> 0.06; else -> 0.05 }) * (niveles[ATAQUE_DOBLE] ?: 0).coerceIn(0, 10)
        in CON_CADENA -> 0.05 * (niveles[ACCION_EN_CADENA] ?: 0).coerceIn(0, 10)
        else -> 0.0
    }

    /**
     * Lo que suma el golpe del Doble Ataque con daga a la cuenta del acierto: 1 por nivel, 2 el Pícaro y el Perseguidor (v1.313; motor del
     * juego, `Fc` con la tabla de `uc`).
     */
    fun aciertoDelDoble(niveles: Map<Int, Int>, clase: String): Int =
        (niveles[ATAQUE_DOBLE] ?: 0).coerceIn(0, 10) * (if (AjustesDelJuego.clave(clase) in DOBLE_DEL_PICARO) 2 else 1)

    /**
     * [niveles]: id → nivel aprendido. [usaElBot]: ids que el bot lanza (los buffs solo cuentan si están). [datos]: para el Golpe
     * Trifecta Furiosa y las patadas del Taekwon, con los números de su nivel (v1.303; sin datos no se cuentan). [posturas]: las que su bot tiene
     * encendidas ([PatadasDeTaekwon.encendidas], v1.388; de fábrica, todas).
     */
    fun aplicar(yo: Luchador, niveles: Map<Int, Int>, usaElBot: Set<Int>, datos: DatosDelJuego? = null, posturas: Set<Int> = PatadasDeTaekwon.POSTURAS): Luchador {
        fun nv(id: Int) = niveles[id] ?: 0
        val arma = yo.armaTipo
        var atk = 0
        var hit = 0
        val notas = ArrayList<String>()
        fun suma(id: Int, porNivel: Int, aplica: Boolean, nombre: String) {
            val n = nv(id); if (n <= 0 || !aplica) return
            atk += n * porNivel; notas += "$nombre +${n * porNivel} ATQ"
        }
        suma(MAESTRIA_ESPADA, 4, arma == "1hSword" || arma == "Dagger", nombre(MAESTRIA_ESPADA))
        suma(MAESTRIA_DOS_MANOS, 4, arma == "2hSword", nombre(MAESTRIA_DOS_MANOS))
        suma(MAESTRIA_LANZA, lanzaPorNivel(yo.montado == true), arma == "1hSpear" || arma == "2hSpear",
            if (yo.montado == true) "${nombre(MAESTRIA_LANZA)} (montado)" else nombre(MAESTRIA_LANZA))
        suma(MAESTRIA_MAZA, 3, arma == "Mace" || arma == "2hMace", nombre(MAESTRIA_MAZA))
        suma(MAESTRIA_KATAR, 3, arma == "Katar", nombre(MAESTRIA_KATAR))
        suma(PUNO_DE_HIERRO, 3, arma == "Knuckle" || arma == "Fist", nombre(PUNO_DE_HIERRO))
        suma(MAESTRIA_HACHA, 3, arma == "1hAxe" || arma == "2hAxe", nombre(MAESTRIA_HACHA))
        suma(ESTUDIO_LIBROS, LIBROS_POR_NIVEL, arma == "Book", nombre(ESTUDIO_LIBROS))
        suma(LECCIONES_MUSICA, 4, arma == "Musical", nombre(LECCIONES_MUSICA))
        suma(LECCIONES_DANZA, 4, arma == "Whip", nombre(LECCIONES_DANZA))
        suma(CORRER, 10, arma == "Fist", nombre(CORRER))
        suma(PUNO_FIRME, 4, true, nombre(PUNO_FIRME))
        dagaDelLadron(arma, nv(ATAQUE_DOBLE), yo.clase).takeIf { it > 0 }?.let { d ->
            atk += d; notas += "${nombre(ATAQUE_DOBLE)} con daga +$d ATQ"
        }
        if (nv(FLAGELO) > 0) notas += "${nombre(FLAGELO)} Nv ${nv(FLAGELO)} (no muertos y demonios)"
        if (nv(ODIO_FERAS) > 0) notas += "${nombre(ODIO_FERAS)} Nv ${nv(ODIO_FERAS)} (insectos y bestias)"
        val pocion = 10 * nv(RECUPERAR_HP) + 5 * nv(APRENDER_POCIONES)
        if (pocion > 0) notas += "pociones +$pocion% de cura"
        if (nv(PERICIA_ARMAMENTO) > 0) {
            // Sus +2 de HIT por nivel ya vienen en el HIT del servidor (v1.313; motor del juego, `Pc`): solo se suman al estimado. Además
            // acierta un 2 % más por nivel ([Luchador.nivelInvestigacion]).
            val n = nv(PERICIA_ARMAMENTO)
            atk += 2 * n
            if (!yo.hitDelServidor) hit += 2 * n
            notas += "${nombre(PERICIA_ARMAMENTO)} +${2 * n} ATQ" + (if (yo.hitDelServidor) "" else " y HIT") + ", acierta un ${2 * n}% más"
        }
        val doble = dobleDeArma(arma, niveles, yo.clase)
        if (doble > 0) notas += nombre(if (arma in CON_CADENA) ACCION_EN_CADENA else ATAQUE_DOBLE) + " ${(doble * 100).toInt()}%"
        val katar = katarDeArma(arma, niveles)
        if (katar > 0 && nv(ATAQUE_DOBLE) > 0) notas += "${nombre(ATAQUE_DOBLE)} con katar: la otra mano +${Math.round(katar * 100)}%"
        yo.segundaArma?.let { otra ->
            val con = yo.copy(nivelesPasivos = yo.nivelesPasivos + niveles)
            notas += "una daga en cada mano: la derecha pega al ${Math.round(otra.parteDerecha(con) * 100)}% y la izquierda al ${Math.round(otra.parteIzquierda(con) * 100)}%"
        }
        if (nv(DRENAJE_DE_ALMAS) > 0) notas += "${nombre(DRENAJE_DE_ALMAS)} Nv ${nv(DRENAJE_DE_ALMAS)} (SP al matar de a uno con magia)"
        if (nv(RECUPERAR_SP) > 0) notas += "${nombre(RECUPERAR_SP)} Nv ${nv(RECUPERAR_SP)} (quieto)"
        val cura = if (nv(RECUPERAR_HP) > 0) nv(RECUPERAR_HP) * (5 + yo.hpMax * 0.002) / 10.0 else 0.0
        if (cura > 0) notas += "${nombre(RECUPERAR_HP)} +%.1f HP/s".format(cura)

        // Montado (v1.243; motor del juego, `bc`): +500 milésimas en la suma de las tasas del retraso, 100 menos por nivel de Maestría de
        // Caballería. El retraso del servidor ya lo trae; con esto la Rapidez y lo demás se suman a esa cuenta como en el juego.
        val montura = if (yo.montado == true) max(0, 500 - 100 * nv(MAESTRIA_CABALLERIA)) else 0
        if (montura > 0) notas += "montado: golpe un ${montura / 10}% más lento (${nombre(MAESTRIA_CABALLERIA)} Nv ${nv(MAESTRIA_CABALLERIA)})"
        // La Sombra del Maestro de Taekwon (v1.388), lo mismo: en la suma de las tasas, y el retraso del servidor ya la trae.
        val sombra = PatadasDeTaekwon.tasaDeLaSombra(niveles, yo.clase, yo.nivelClase)
        if (sombra > 0) notas += "${PatadasDeTaekwon.NOMBRES.getValue(PatadasDeTaekwon.SOMBRA)}: ataque ${sombra / 10}% más rápido"
        val conMontura = yo.copy(tasaMontura = montura, tasaSombra = if (yo.hitDelServidor) sombra else 0)
        // Lo que el servidor ya trae en su HIT, su FLEE y su velocidad (v1.385): solo si se arma desde cero.
        val cero = if (yo.hitDelServidor) DeCero(0, 0, 0) else deCero(niveles, arma, yo.clase).let { it.copy(tasa = it.tasa - sombra) }
        if (cero.hit > 0) notas += "pasivas +${cero.hit} HIT"
        if (cero.flee > 0) notas += "pasivas +${cero.flee} FLEE"
        if (cero.tasa < 0) notas += "pasivas: ataque ${-cero.tasa / 10}% más rápido"
        var amotion = if (cero.tasa == 0) yo.amotionMs else conMontura.retrasoConTasa(cero.tasa)
        val sinBuff = amotionSinBuff(yo)
        // «servidor · arma de referencia» también viene del servidor. Ya trae el buff si tarda 200 milésimas menos que sin él (la Rapidez
        // quita 300): con la montura y el equipo en la cuenta (v1.243; antes, el 80 % de lo de a pie, y montado sin la Maestría de
        // Caballería la Rapidez se contaba dos veces).
        val yaRapido = yo.fuente.startsWith("servidor") && amotion.toLong() * 1000 <= sinBuff.toLong() * (conMontura.tasaDelRetraso - 200)
        val acelera = (nv(RAPIDEZ_DOS_MANOS) > 0 && RAPIDEZ_DOS_MANOS in usaElBot && arma == "2hSword") ||
            (nv(ADRENALINA) > 0 && ADRENALINA in usaElBot && arma in CON_HACHA_O_MAZA)
        if (acelera && !yaRapido) {
            val antes = conMontura.tasaDelRetraso
            amotion = conMontura.retrasoConTasa(cero.tasa - 300)
            notas += "ataque ${300 * 100 / antes}% más rápido (buff)"
        }
        val mult = if (nv(FUERZA_VIOLENTA) > 0 && FUERZA_VIOLENTA in usaElBot) 1 + 0.05 * nv(FUERZA_VIOLENTA) else 1.0
        if (mult > 1) notas += "${nombre(FUERZA_VIOLENTA)} +${((mult - 1) * 100).toInt()}% daño"
        val perfecto = nv(MANEJO_PERFECTO) > 0 && MANEJO_PERFECTO in usaElBot
        if (perfecto) notas += nombre(MANEJO_PERFECTO)
        if (yo.medioComoGrande && !perfecto && !yo.sinCastigoDeTamano) notas += "montado con lanza: al mediano como al grande"
        if (yo.montado == false && nv(BRANDIR_LANZA) > 0 && BRANDIR_LANZA in usaElBot) notas += "${nombre(BRANDIR_LANZA)}: solo sale montado en el Peco Peco"
        val grito = if (nv(GRITO_DE_GUERRA) > 0 && GRITO_DE_GUERRA in usaElBot) 4 else 0
        if (grito > 0) notas += "${nombre(GRITO_DE_GUERRA)} +4 FUE"
        val triple = if (nv(TRIPLE) > 0) datos?.habilidad(TRIPLE, nv(TRIPLE), nombre(TRIPLE)) else null
        val pTriple = if (triple != null) probTriple(yo.clase) else yo.probTriple
        if (triple != null) notas += "${nombre(TRIPLE)} Nv ${nv(TRIPLE)} en el ${Math.round(pTriple * 100)}% de los golpes normales"
        // Lo del Taekwon que sale solo (v1.388): las patadas de sus posturas y la Ira Estelar.
        val taekwon = PatadasDeTaekwon.de(niveles, posturas, yo.clase, datos, usaElBot)
        if (taekwon != null) notas += PatadasDeTaekwon.notas(taekwon, yo)
        val bendicion = PatadasDeTaekwon.expPct(niveles, yo.clase)
        if (bendicion > 0) notas += "${PatadasDeTaekwon.NOMBRES.getValue(PatadasDeTaekwon.BENDICION_ESTELAR)}: EXP +$bendicion%"

        return yo.copy(
            atkStatus = yo.atkStatus + grito, hit = yo.hit + hit + cero.hit, flee = yo.flee + cero.flee, amotionMs = amotion,
            atkMaestria = yo.atkMaestria + atk, multDano = yo.multDano * mult,
            atkMaestriaArma = yo.atkMaestriaArma + atkDeArma(arma, niveles, yo.clase, yo.montado == true),
            nivelesPasivos = yo.nivelesPasivos + niveles.filterKeys { it in DE_ARMA },
            aceleraCon = yo.aceleraCon + (if (nv(RAPIDEZ_DOS_MANOS) > 0 && RAPIDEZ_DOS_MANOS in usaElBot) setOf("2hSword") else emptySet()) +
                (if (nv(ADRENALINA) > 0 && ADRENALINA in usaElBot) CON_HACHA_O_MAZA else emptySet()),
            sinCastigoDeTamano = yo.sinCastigoDeTamano || perfecto, dobleGolpe = max(yo.dobleGolpe, doble),
            curaExtraSeg = yo.curaExtraSeg + cura, notasHabilidades = yo.notasHabilidades + notas,
            katarExtra = max(yo.katarExtra, katar), nivelRecuperarSp = max(yo.nivelRecuperarSp, nv(RECUPERAR_SP)),
            nivelDrenaje = max(yo.nivelDrenaje, nv(DRENAJE_DE_ALMAS)),
            nivelFlagelo = max(yo.nivelFlagelo, nv(FLAGELO)), nivelOdioFeras = max(yo.nivelOdioFeras, nv(ODIO_FERAS)),
            nivelInvestigacion = max(yo.nivelInvestigacion, nv(PERICIA_ARMAMENTO)),
            curaPocionPct = max(yo.curaPocionPct, pocion), tasaMontura = montura, tasaSombra = sombra, taekwon = taekwon ?: yo.taekwon, expPct = yo.expPct + bendicion,
            spPocionPct = max(yo.spPocionPct, 10 * nv(RECUPERAR_SP) + 5 * nv(APRENDER_POCIONES)),
            tripleAtaque = triple ?: yo.tripleAtaque, probTriple = pTriple,
        )
    }

    /** Lo que el bot lanza según su config: su lista de habilidades y la de apoyo. */
    fun queUsaElBot(config: org.json.JSONObject?): Set<Int> {
        config ?: return emptySet()
        val out = HashSet<Int>(EditarConfig.skillsDe(config))
        config.optJSONObject("suporte")?.optJSONArray("lista")?.let { a ->
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { o -> o.optInt("skillId", o.optInt("id", 0)).takeIf { it > 0 }?.let { out += it } }
        }
        config.optJSONObject("skills")?.optJSONObject("porSkill")?.keys()?.forEach { k -> k.toIntOrNull()?.let { out += it } }
        return out
    }
}
