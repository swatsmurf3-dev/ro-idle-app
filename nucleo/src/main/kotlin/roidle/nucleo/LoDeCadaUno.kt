package roidle.nucleo

/**
 * Lo de cada uno, para todos (v1.278). Angel: «si activo algunas opciones solo las está aplicando a la principal… y ahora también es
 * individual, no solo en grupo». Lo que la app hace sola con el equipo de cada personaje (comprar, ponerse, refinar) se frenaba entero por
 * lo que hacía la principal: si ella estaba de viaje, muerta, en la tienda, en el grupo de otro líder o jugándose a mano, nadie compraba
 * nada, aunque los acompañantes que juegan por su cuenta no tengan nada que ver con ella. Aquí, cada uno espera solo por lo suyo.
 */
object EquipoDeCadaUno {
    /** Dónde caza el dueño del plan: la principal, un acompañante que va con ella o uno que caza aparte (por su cuenta, su nivel, su mapa). */
    enum class Donde { PRINCIPAL, CON_EL_GRUPO, APARTE }

    /**
     * Cómo está una sesión para salir: [cazando] (en el mapa, con la conexión estable), [ocupado] (en un mandado, de viaje o muerto),
     * [configPendiente] (su config todavía no se confirma), [turnoDePraca] (su turno en la fila de la plaza dura 1 min) y [bot] encendido.
     */
    data class Estado(
        val cazando: Boolean,
        val ocupado: Boolean = false,
        val configPendiente: Boolean = false,
        val turnoDePraca: Boolean = false,
        val bot: Boolean = true,
    )

    /**
     * Por qué [nombre] no puede seguir ahora con su plan de equipo; null = puede. [yo]: él. [principal]: la principal, si está cazando en la
     * app (null: se juega a mano, en el navegador o no está conectada; entonces los que van con el grupo salen como los que cazan aparte).
     * [enOtroGrupo]: la principal está en el grupo de otro líder (eso la frena solo a ella). [grupoOcupado]: alguien que caza con el grupo
     * está en un mandado, de viaje, muerto o con la config pendiente (frena a la principal y a los que van con ella, no a los de aparte).
     * [conElLider]: el acompañante está en el mapa y canal de la principal (para volver con el grupo). [soloPonerse]: el plan es ponerse algo
     * de la mochila (no sale a ningún lado: no espera al grupo ni a su bot).
     */
    fun porQueNo(nombre: String, donde: Donde, yo: Estado, principal: Estado?, enOtroGrupo: Boolean, grupoOcupado: Boolean, conElLider: Boolean,
                 soloPonerse: Boolean): String? {
        if (!yo.cazando || yo.ocupado || yo.turnoDePraca) return "$nombre: ocupado, con turno de plaza o conexión aún no estable"
        if (yo.configPendiente) return "$nombre: su config aún no se confirma"
        if (donde == Donde.PRINCIPAL && enOtroGrupo) return "$nombre: está en el grupo de otro líder"
        if (soloPonerse) return null
        return when (donde) {
            Donde.APARTE -> if (!yo.bot) "$nombre: su bot está apagado" else null
            Donde.PRINCIPAL -> when {
                !yo.bot -> "$nombre: su bot está apagado"
                grupoOcupado -> "$nombre: espera a que el grupo esté libre (un acompañante está comprando, viajando, muerto o con la config pendiente)"
                else -> null
            }
            // Sin la principal en la app: como quien caza aparte (va solo y vuelve a su mapa).
            Donde.CON_EL_GRUPO -> when {
                principal == null -> if (!yo.bot) "$nombre: su bot está apagado" else null
                principal.ocupado || principal.configPendiente -> "$nombre: espera a que tu principal esté libre (en un mandado, de viaje, muerta o con la config pendiente)"
                !conElLider || !yo.bot -> "$nombre: no está en tu mapa y canal con el bot encendido"
                grupoOcupado -> "$nombre: espera a que el grupo esté libre (un acompañante está comprando, viajando, muerto o con la config pendiente)"
                else -> null
            }
        }
    }
}

/**
 * Las reglas de quién espera a quién (v1.278), sin el teléfono: antes cada una miraba solo a la principal y frenaba a todos.
 */
object LoDeCadaUno {
    /**
     * Si la principal ([principal], su nombre en el juego) está en el grupo de otro líder ([lider], el que escribiste; el grupo [activo]):
     * él decide el mapa y la principal no sale a la forja, al almacén ni de compras. Sin saber aún quién es la principal (no se conectó en
     * la app: a mano, el líder en el navegador) no lo está: antes cualquier líder escrito, aunque fuera ella misma, la dejaba así y frenaba
     * el almacén y la forja de todos los acompañantes.
     */
    fun enGrupoDeOtroLider(activo: Boolean, lider: String, principal: String): Boolean =
        activo && lider.isNotBlank() && principal.isNotBlank() && !lider.trim().equals(principal.trim(), ignoreCase = true)

    /**
     * Si un acompañante cuenta para «de a uno a la plaza» con el pase del grupo cazando: solo el que caza con el grupo. El que juega por su
     * cuenta ([independiente]), el que caza aparte por el nivel ([atrasado]) o porque el mapa del líder no le abre ([mapaCerrado]), o hace su
     * prueba de clase solo ([pruebaSolo]), no espera al pase del grupo ni hace esperar a nadie: antes frenaba la plaza de la principal y de
     * los del grupo, y lo frenaban a él.
     */
    fun cuentaParaLaPlazaDelPase(independiente: Boolean, atrasado: Boolean, mapaCerrado: Boolean, pruebaSolo: Boolean): Boolean =
        !independiente && !atrasado && !mapaCerrado && !pruebaSolo

    /**
     * Por qué el piloto de misiones no deja ir a la principal a su plaza (v1.280; null = va). Angel: «Sí, deja que la principal vaya a sus
     * plazas». Va como los acompañantes: el tiempo de la plaza es del día y se pierde; la misión sigue al volver (mientras está adentro, el
     * piloto espera). Antes, con el piloto [activo] no entraba nunca y, con «Hacer las misiones solas», casi siempre tenía algo.
     * Solo una prueba de cambio de clase va primero, como con los acompañantes: [prueba] es de quién es la que caza ahora el piloto ("" =
     * la suya; el nombre del acompañante, si el grupo caza la de él; null = ninguna).
     */
    fun pilotoYLaPlaza(activo: Boolean, prueba: String?): String? = when {
        !activo || prueba == null -> null
        prueba.isBlank() -> "el piloto de misiones caza tu prueba de cambio de clase (va primero)"
        else -> "el piloto de misiones caza con el grupo la prueba de cambio de clase de $prueba (va primero)"
    }
}
