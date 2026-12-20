package roidle.nucleo

import org.json.JSONObject

/**
 * Las «Habilidades con costo» del bot del juego (v1.303; su menú, pestaña Apoyo: «Lee lo que hace cada opción antes de activarla. Las
 * de costo solo se usan activadas, con la habilidad en la lista»). Cada una tiene su opción en `config.transclasses`: sin ella encendida,
 * el bot no la usa aunque esté en su lista, y el menú no la ofrece para el apoyo. Las tablas son las del cliente 2.0.0-20261219115506
 * (`KH`, `JH` y `zPe` del menú del bot; `transclasseLiberada`, `avisoQueNaoSai`).
 */
object HabilidadesDeCosto {
    /** Habilidad (clave del juego) → su opción (`chaveDaTransclasse`). */
    val OPCION: Map<String, String> = mapOf(
        "LK_BERSERK" to "frenesi", "PA_SACRIFICE" to "martirio", "ST_PRESERVE" to "preservar", "ST_CHASEWALK" to "espreitar",
        "PA_GOSPEL" to "gospel", "HW_GRAVITATION" to "gravitacao", "RG_INTIMIDATE" to "rapto", "CG_TAROTCARD" to "taro",
        "ST_FULLSTRIP" to "desnudar", "SL_KAIZEL" to "kaizel", "SL_SKE" to "eske",
        "SG_SUN_WARM" to "calor", "SG_MOON_WARM" to "calor", "SG_STAR_WARM" to "calor",
    ) + listOf(
        "SL_ALCHEMIST", "SL_MONK", "SL_STAR", "SL_SAGE", "SL_CRUSADER", "SL_SUPERNOVICE", "SL_KNIGHT", "SL_WIZARD", "SL_PRIEST",
        "SL_BARDDANCER", "SL_ROGUE", "SL_ASSASIN", "SL_BLACKSMITH", "SL_HUNTER", "SL_SOULLINKER",
    ).associateWith { "espiritos" }

    /** Las mismas por id (las del juego: Berserk 359, Sacrificio del Mártir 368, Sigilo 389…), para cuando el servidor no manda la clave. */
    val CLAVES: Map<Int, String> = mapOf(
        359 to "LK_BERSERK", 368 to "PA_SACRIFICE", 475 to "ST_PRESERVE", 389 to "ST_CHASEWALK", 369 to "PA_GOSPEL", 484 to "HW_GRAVITATION",
        219 to "RG_INTIMIDATE", 489 to "CG_TAROTCARD", 476 to "ST_FULLSTRIP", 462 to "SL_KAIZEL", 471 to "SL_SKE",
        428 to "SG_SUN_WARM", 429 to "SG_MOON_WARM", 430 to "SG_STAR_WARM",
        445 to "SL_ALCHEMIST", 447 to "SL_MONK", 448 to "SL_STAR", 449 to "SL_SAGE", 450 to "SL_CRUSADER", 451 to "SL_SUPERNOVICE",
        452 to "SL_KNIGHT", 453 to "SL_WIZARD", 454 to "SL_PRIEST", 455 to "SL_BARDDANCER", 456 to "SL_ROGUE", 457 to "SL_ASSASIN",
        458 to "SL_BLACKSMITH", 460 to "SL_HUNTER", 461 to "SL_SOULLINKER",
    )

    /** Las que vienen encendidas de fábrica (`JH`): los espíritus del Espiritualista y Kaizel. Las demás, apagadas. */
    val DE_FABRICA: Set<String> = setOf("espiritos", "kaizel")

    /**
     * Las de golpe que el menú avisa que no salen sin su opción (`zPe`): Intimidación, Tarot del Destino, Despojo Total, Calor Solar,
     * Lunar y Estelar, Eske y Campo Gravitatorio.
     */
    val DE_GOLPE: Set<String> = setOf("rapto", "taro", "desnudar", "calor", "eske", "gravitacao")

    /**
     * Las opciones encendidas en [config] (`lerTransclasses`: lo de fábrica, y encima lo que traiga la config; vale encendida solo la que
     * está en `true`, como `transclasseLiberada`).
     */
    fun encendidas(config: JSONObject?): Set<String> {
        val t = config?.optJSONObject("transclasses") ?: return DE_FABRICA
        val out = DE_FABRICA.toMutableSet()
        for (k in t.keys()) if (t.opt(k) == true) out += k else out -= k
        return out
    }

    /** ¿Puede salir [clave] con las opciones [encendidas]? (`transclasseLiberada`: la que no es de costo, siempre). */
    fun liberada(clave: String, encendidas: Set<String>): Boolean = OPCION[clave]?.let { it in encendidas } ?: true

    /**
     * La opción de la habilidad [id] (null = no es de costo): por su clave (la del servidor o, sin ella, la del juego para ese id) y, si
     * la clave no está en la tabla, la que diga el servidor (`opcaoDasTransclasses`).
     */
    fun opcionDe(id: Int, sk: SkillDelBot?): String? {
        val clave = sk?.clave?.takeIf { it.isNotBlank() } ?: CLAVES[id]
        return clave?.let { OPCION[it] } ?: sk?.opcionDeCosto?.takeIf { it.isNotBlank() }
    }

    /** ¿La habilidad [id] es de costo y su opción está apagada? Entonces el bot del juego no la usa, ni de golpe ni de apoyo. */
    fun apagada(id: Int, sk: SkillDelBot?, encendidas: Set<String>): Boolean = opcionDe(id, sk)?.let { it !in encendidas } ?: false

    /**
     * ¿[sk], puesta en la lista de golpes, no sale por su opción apagada? (`avisoQueNaoSai`: la opción que dice el servidor es de las de
     * golpe, es la de su clave y no está encendida).
     */
    fun golpeSinOpcion(sk: SkillDelBot, encendidas: Set<String>): Boolean {
        val o = sk.opcionDeCosto
        return o in DE_GOLPE && OPCION[sk.clave] == o && o !in encendidas
    }

    /**
     * Lo que dice el menú del juego de una habilidad de golpe con su opción apagada, en su traducción al español («Activa la opción de
     * esta habilidad en la pestaña Apoyo»), y dónde está la opción.
     */
    const val AVISO = "activa la opción de esta habilidad en la pestaña Apoyo (Habilidades con costo)"
}
