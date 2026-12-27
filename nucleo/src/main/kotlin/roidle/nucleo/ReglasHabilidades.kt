package roidle.nucleo

/**
 * Semántica de habilidades especiales. Los números clásicos son estimaciones, no mediciones del servidor.
 * El servidor sigue decidiendo qué habilidades aprendidas acepta en su bot.
 */
object ReglasHabilidades {
    val canciones = (319..322).toSet() + setOf(327, 329, 330)
    val duos = (306..314).toSet()
    val control = setOf(317, 318, 325, 326, 328)
    /**
     * Gestión especial de monedas; no enviar como suporte.lista genérico (rechazo real v109). Son los interruptores del
     * bloque `justiceiro`: Cara o Cruz (500), Resistencia Final (504), Pánico (505), Aumentar Precisión (506) y Ataque
     * Gatling (517). Si el juego anunciara 505 o 517 como «buff», irían a la lista y el servidor la rechazaría entera.
     */
    val monedasNativas = setOf(500, 504, 505, 506, 517)
    private val fuego = setOf("Revolver", "Rifle", "Gatling", "Shotgun", "Grenade")

    fun compatibleArma(id: Int, arma: String): Boolean = if (arma.isBlank() || arma == "Unknown") true else when (id) {
        46, 47, 148, 382, 1009 -> arma == "Bow"
        // Perforar, Blandir Lanza, Estocada, Lanza Bumerangue y Perforar en Espiral: solo con lanza. Antes valían con cualquier arma:
        // un Caballero de espada «podía» usar Perforar, y al probar una lanza de su build no se veía lo que ganaba con ella.
        56, 57, 58, 59, 397 -> arma == "1hSpear" || arma == "2hSpear"
        136, 137 -> arma == "Katar"
        394 -> arma in setOf("Musical", "Whip")
        525 -> arma == "Huuma"
        316, 317, 319, 320, 321, 322 -> arma == "Musical"
        324, 325, 327, 328, 329, 330 -> arma == "Whip"
        in 306..314 -> arma in setOf("Musical", "Whip")
        515, 516 -> arma == "Revolver"
        Maestrias.ACCION_EN_CADENA -> arma in Maestrias.CON_CADENA // v1.385: antes «servía» con cualquier arma de fuego
        512, 513, 514 -> arma in setOf("Revolver", "Rifle")
        517 -> arma == "Gatling"
        518, 519 -> arma == "Shotgun"
        520 -> arma in setOf("Shotgun", "Grenade")
        521 -> arma == "Grenade"
        in 500..521 -> arma in fuego
        else -> true
    }

    /** Ataques del pistolero que gastan una moneda: sin «Cara o Cruz» encendido (nivel 4 o más) el bot no los puede usar. */
    val gastanMoneda = setOf(501, 502, 503, 507, 508)

    /**
     * Los ataques que en cada uso gastan algo más que SP (v1.380): zeny (Mammonita, 200 z al nivel 10; Embestida de Carreta Veloz, 100), el 20 % de
     * su HP (Gran Cruz) o un objeto (Pilar de Fuego, Trampa Congelante, Estallido Venenoso, Bomba, Terror Ácido, lo que arroja y las piedras del
     * Ninja y el Cuchillo Venenoso). Los que solo gastan SP van contra todos mientras tenga; estos, contra los que paga el SP que recupera solo,
     * como siempre ([HabilidadesPorMonstruo.elegir]).
     */
    val gastanAlgoMas = setOf(42, 485, 254, 80, 121, 141, 229, 230, 523, 524, 535, 536, 539, 541, 542, 1004)

    /**
     * Apoyos para uno mismo que casi no gastan SP (v1.380): Primeros Auxilios (3) y Desintoxicación (10). No hace falta frenar los ataques por ellos
     * ([ConfigDeRol.reservarSp]): con Primeros Auxilios, que lo trae cualquiera desde Principiante, el bot quedaba a golpes normales con el SP bajo
     * el 20 % y hasta recuperar el 45 %.
     */
    val apoyoPropioBarato = setOf(142, 53)

    /** Lo que el servidor dice que solo sirve contra cierta clase de monstruo (`soContra`). */
    fun sirveContra(soloContra: String, m: MonstruoInfo): Boolean = when (soloContra) {
        "morto-vivo" -> m.elemento == 9
        "impuro" -> m.elemento == 9 || m.raza.equals("Demon", true)
        else -> true
    }

    /**
     * Ataques que solo salen estando escondido (Colmillo Sombrío; Asalto desde la v1.303, que la medida usaba sin esconderse): el bot
     * se esconde para usarlos y un personaje escondido no camina ni sigue al grupo. En vivo el Asesino dio 40 Colmillos Sombríos de
     * nivel 2 (cien de daño) en vez de pegar o usar Hojas Destructoras, y pasó 185 s escondido. No se eligen solos; se pueden poner a
     * mano en el bot.
     */
    val pidenEsconderse = setOf(137, 214)

    /**
     * Lo que no se lanza como un golpe más (v1.303): el Golpe Trifecta Furiosa es pasivo (sale en lugar del golpe normal: [Luchador.tripleAtaque]);
     * Revelación solo hiere a los escondidos; el Puño Supremo de Asura gasta todo el SP y pide esferas y Furia; el Remate
     * Furioso, el Puño Glaciar y el Combo Demoledor solo salen detrás del eslabón anterior del combo (la app los pone detrás:
     * [ConfigDeRol.conCombos]). Antes la medida de las builds lanzaba el Golpe Trifecta Furiosa y Revelación como ataques. Desde la v1.388, tampoco
     * las cuatro patadas del Taekwon (salen solas de los golpes con su postura: [PatadasDeTaekwon]) ni la Patada Voladora («el Bot la usa después del
     * Desplante, y no en lugar del puñetazo»): la medida las lanzaba una tras otra, como si fueran habilidades del Bot.
     */
    val noSonGolpes = setOf(263, 24, 271, 273, 371, 372) + PatadasDeTaekwon.PATADAS + 421

    /** No inventar daño para habilidades de control, dúos, monedas o minas sin datos de ejecución. */
    fun ataqueSimulable(id: Int): Boolean =
        id !in control && id !in canciones && id !in duos && id !in pidenEsconderse && id !in noSonGolpes &&
            id !in setOf(502, 503, 504, 505, 506, 508, 513, 517, 521, 78)

    /**
     * Esconjurar solo sirve contra no muertos que no son jefes. Magnus pega a todos (v1.217: motor del juego, `magnusNaoFerePuro` en
     * falso, y la wiki: «neste servidor fere também os outros alvos»; a los que no son no muertos ni demonios, con su % menor).
     */
    fun objetivoValido(id: Int, m: MonstruoInfo): Boolean = when (id) {
        // Ni contra los mini jefes (v1.248): son de la clase «Boss» del juego ([MonstruoInfo.claseBoss]).
        77 -> m.elemento == 9 && !m.claseBoss
        else -> true
    }

    /** Turn Undead pre-renovación, fracción 0..0.7. El servidor puede tener ajustes propios. */
    fun probabilidadEsconjurar(nivelSkill: Int, base: Int, int: Int, luk: Int, fraccionHp: Double): Double =
        ((20 * nivelSkill.coerceIn(1, 10) + base + int + luk + (1 - fraccionHp.coerceIn(0.0, 1.0)) * 200) / 1000.0).coerceIn(0.0, 0.7)

    /**
     * Número esperado de intentos, partiendo del HP completo. La rama de fallo causa daño
     * y mejora la siguiente probabilidad; no se trata de un daño MATK constante.
     */
    fun usosEsconjurar(yo: Luchador, m: MonstruoInfo, nv: Int, tabla: TablasDeCombate): Double {
        if (!objetivoValido(77, m)) return Double.POSITIVE_INFINITY
        val elem = tabla.elemento(6, m.elemento, m.elementoNivel) / 100.0
        if (elem <= 0) return Double.POSITIVE_INFINITY
        val fallo = ((yo.nivel + yo.atributos.int + 10 * nv) * elem).coerceAtLeast(1.0)
        var hp = m.hp.toDouble()
        var sobrevive = 1.0
        var intentos = 0.0
        var n = 0
        while (hp > 0 && sobrevive > 0.000001 && n++ < 500) {
            intentos += sobrevive
            val prob = probabilidadEsconjurar(nv, yo.nivel, yo.atributos.int, yo.atributos.luk, hp / m.hp)
            sobrevive *= 1 - prob
            hp -= fallo
        }
        return intentos.coerceAtLeast(1.0)
    }

    /** Escenarios clásicos conservadores (solo diagnóstico; no se suman a estadísticas reales). */
    fun beneficioCancion(id: Int, nv: Int): String {
        val n = nv.coerceIn(1, 10)
        return when (id) {
            319 -> "esquiva y esquiva perfecta"
            320 -> "retraso de ataque -${10 + n}% (referencia clásica; restricciones de arma)"
            321 -> "lanzamiento variable -${3 * n}%, retraso tras habilidad -${if (n == 10) 50 else 3 * n}% (base clásica)"
            322 -> "HP máximo y recuperación periódica"
            327 -> "precisión"
            329 -> "probabilidad de crítico"
            330 -> "SP máximo y menor consumo"
            else -> "efecto especial sin fórmula verificada"
        }
    }

    /** No convertir canciones/controles/dúos desconocidos en ataques; el soporte del juego es la autoridad. */
    fun diagnostico(skills: List<SkillDelBot>, datos: DatosDelJuego, arma: String, config: org.json.JSONObject?, observado: org.json.JSONObject? = null): List<String> {
        val uso = Maestrias.queUsaElBot(config)
        val aprendidas = skills.filter { it.nivel > 0 }
        return aprendidas.map { h ->
            val estado = when {
                !compatibleArma(h.id, arma) -> "arma incompatible ($arma)"
                // v1.254: la app lo pone en el bot del Bardo o Ministril que lo empieza cuando su pareja está en el grupo.
                h.id in duos -> "dúo: " + if (h.id in uso) "configurado (lo toca con su pareja del grupo)" else "lo pone la app con la pareja en el grupo (lo empieza el Bardo)"
                h.id in canciones -> "canción: ${beneficioCancion(h.id, h.nivel)}; " + if (h.id in uso) "configurada, efecto no confirmado" else "no configurada"
                h.id in control -> "control: no modelado como daño directo"
                h.id == 500 -> "generación de monedas; gestión nativa pendiente de observar"
                h.id == 506 -> "precisión por monedas; gestión nativa pendiente de observar (fuera del soporte automático genérico)"
                h.id == 502 -> if (h.id in uso) "ataque por monedas configurado; ejecución por confirmar" else if (h.sirveParaAtacar) "ataque por monedas admitido, no configurado" else "ataque por monedas no anunciado como aceptado"
                h.id == 77 -> "muerte instantánea estimada solo contra no-muertos no jefes"
                h.id == 79 -> "daño de referencia solo contra demonios/no-muertos"
                h.sirveParaAtacar && ataqueSimulable(h.id) && datos.habilidad(h.id, h.nivel, h.nombre, h.clave) != null -> if (h.id in uso) "ataque simulable/configurado" else "ataque simulable, no configurado"
                h.suporte.isNotBlank() || CatalogoDeApoyo.TABLA.containsKey(h.id) -> if (h.id in uso) "apoyo configurado (no prueba de ejecución)" else "apoyo no configurado"
                h.sirveParaAtacar -> "ataque anunciado; mecánica especial sin simulación fiable"
                else -> "pasiva/utilidad; efecto específico no necesariamente modelado"
            }
            val wiki = ConocimientoHabilidades.local.skills[h.id]?.estado
            val evidencia = LecturaCombate.habilidad(observado,h.id)
            val texto = if (evidencia != null && evidencia.inicios + evidencia.impactos + evidencia.efectos > 0)
                estado.replace("efecto no confirmado","avisos de ejecución observados; magnitud sin validar").replace("no prueba de ejecución","avisos observados").replace("ejecución por confirmar","avisos de ejecución observados").replace("gestión nativa pendiente de observar","avisos de ejecución observados") + " · " + evidencia.texto()
                else estado
            "${h.nombre} Nv ${h.nivel}: $texto" + (wiki?.let { " · wiki: $it" } ?: "")
        }
    }
}
