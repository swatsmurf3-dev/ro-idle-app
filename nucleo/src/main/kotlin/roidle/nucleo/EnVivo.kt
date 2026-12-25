package roidle.nucleo

/**
 * «Ver en vivo» (v1.348): mirar a un personaje en la pantalla del juego mientras la app lo sigue llevando.
 *
 * El juego deja una sola conexión por cuenta. Por eso la pantalla del juego no se conecta: mira la conexión de la app por un espejo
 * ([Espejo]). La caza no cambia: el autopiloto, las misiones, las compras y todo lo demás siguen igual, y de la pantalla al servidor no
 * pasa nada (solo se mira). Lo único que hace la app por la pantalla es volver a entrar al mapa una vez ([Sesion.reentrar], unos
 * segundos, como una reconexión corta) para que el servidor mande todo desde el principio; el bot del juego sigue cazando mientras tanto.
 */
object EnVivo {
    /** La pantalla del juego que mira (la pone la app). Todo le llega en el hilo de las sesiones: no debe quedarse ahí. */
    interface Pantalla : Espejo.Pantalla {
        /**
         * Con qué arranca la página del juego ([arranque]: lo que su cliente guarda para volver a entrar tras recargarse, ver
         * [paraLaPagina]). Llega antes que nada, y otra vez si cambia (otro personaje en esa cuenta): la página se carga con eso.
         */
        fun preparar(arranque: String)
        /** En qué va, para decirlo mientras carga. [enVivo]: la página ya está en el mapa mostrando lo que pasa. */
        fun estado(texto: String, enVivo: Boolean)
        /** No hay más qué mirar (la app soltó al personaje, se detuvo o no se pudo): se cierra diciendo [motivo]. */
        fun terminar(motivo: String)
        /** Para el diagnóstico: cómo quedó enganchada la página del juego (vacío si no hay nada que decir). De cualquier hilo. */
        fun diagnostico(): String = ""
    }

    /** Lo menos que pasa entre dos reentradas pedidas para la misma pantalla. */
    const val ENTRE_REENTRADAS_MS = 20_000L
    /** Las reentradas que se piden como mucho en [VENTANA_MS] para una pantalla: si no alcanzan, algo no anda y no se insiste. */
    const val MAX_REENTRADAS = 5
    const val VENTANA_MS = 10 * 60_000L
    /** Cuánto se espera a que la app vuelva a llevar al personaje (al reacomodar las cuentas, por ejemplo) antes de cerrar. */
    const val SIN_SESION_MS = 60_000L
    /** Cuánto se espera a que el juego elija solo al personaje antes de decirle al jugador que lo elija él en la lista. */
    const val ELEGIR_MS = 12_000L

    /**
     * Lo que la página del juego necesita para entrar directo al personaje de [s], sin pedir cuenta: lo que su cliente guarda al
     * recargarse (`ragidle:retomada`: la cuenta, su servidor de personajes y el personaje). El código de la sesión y la ficha de la web NO
     * van (un 1 y vacío): la página no se conecta a nada, así que no los necesita, y así no tiene con qué entrar por su cuenta.
     * Tampoco lo que cambia con cada entrada de la app (la gente en línea, la hora): mientras sea el mismo personaje en el mismo servidor
     * el arranque es el mismo, y la página no se carga de nuevo porque la app se reconectó.
     * null si la sesión todavía no eligió a su personaje.
     */
    fun paraLaPagina(s: Sesion): String? = try {
        s.retomada(0)?.let {
            org.json.JSONObject(it).put("AuthCode", 1).put("WebToken", "").apply {
                remove("guardadaEm")
                optJSONObject("servidorDeChar")?.put("usercount", 0)
            }.toString()
        }
    } catch (e: Exception) { null }
}

/**
 * Una pantalla mirando al personaje de [ranura] (-1 = el del lugar 0; si no, la del acompañante). La atiende el reloj de la caza, en el
 * hilo de las sesiones: engancha el espejo a la sesión que hoy lleva a ese personaje, pide la reentrada cuando la pantalla la necesita
 * (sin cortar lo que el personaje tenga a medias) y dice en qué va.
 */
class Mirada(val ranura: Int, val pantalla: EnVivo.Pantalla, tabla: TablaDeTamanos, private val reloj: () -> Long = System::currentTimeMillis) {
    val espejo = Espejo(tabla, pantalla, reloj)
    private var sesion: Sesion? = null
    private var arranque: String? = null
    private var paradaDesde = 0L
    private val reentradas = ArrayDeque<Long>()
    private var dicho: Pair<String, Boolean>? = null
    private var faseVista = Espejo.Fase.SIN_PAGINA
    private var faseDesde = 0L
    @Volatile private var terminada = false

    /**
     * Cada segundo y con cada aviso de la página. [actual]: la sesión que hoy lleva a ese personaje (null = ninguna); [soltado]: la app lo
     * soltó para jugarlo a mano. Devuelve false cuando ya no hay más qué mirar (y la pantalla ya lo sabe).
     */
    fun atender(actual: Sesion?, nombre: String, soltado: Boolean, anotar: (String) -> Unit): Boolean {
        if (terminada) return false
        val ahora = reloj()
        val quien = nombre.ifBlank { "tu personaje" }
        if (actual !== sesion) {
            // La app armó otra sesión para este personaje (reacomodó las cuentas, lo reconectó desde cero): lo grabado de la otra no vale.
            val antes = sesion
            if (antes != null) { if (antes.testigo === espejo) antes.testigo = null; espejo.olvidar("la app armó de nuevo la conexión de $quien") }
            sesion = actual
            actual?.testigo = espejo
        }
        if (actual == null || actual.paso == Paso.DETENIDO) {
            if (soltado) return fin("La app soltó a $quien para jugarlo a mano.", anotar)
            if (paradaDesde == 0L) paradaDesde = ahora
            if (ahora - paradaDesde > EnVivo.SIN_SESION_MS) return fin("La app ya no lleva a $quien: no hay conexión que mirar.", anotar)
            decir("La app todavía no está conectada con $quien…", false)
            return true
        }
        paradaDesde = 0L
        // La sesión suelta a quien la mira si le falla, para que nada toque la caza.
        if (actual.testigo !== espejo) return fin("El espejo de la conexión falló y la app lo soltó para no tocar la caza. El detalle queda en la bitácora.", anotar)
        // Con qué arranca la página: se sabe desde que la sesión eligió a su personaje (y no cambia al reconectar).
        EnVivo.paraLaPagina(actual)?.let { a -> if (a != arranque) { arranque = a; pantalla.preparar(a) } }
        if (arranque == null) { decir("La app está entrando al juego con $quien…", false); return true }
        espejo.tic()
        val fase = espejo.fase
        if (fase != faseVista) {
            faseVista = fase; faseDesde = ahora
            if (fase == Espejo.Fase.EN_VIVO) anotar("Ver en vivo: la pantalla del juego ya está en el mapa con $quien.")
        }
        if (!espejo.necesitaReentrada) {
            decir(when (fase) {
                Espejo.Fase.SIN_PAGINA -> "Cargando el juego…"
                Espejo.Fase.ESPERANDO_LA_ENTRADA -> "La app está entrando al mapa con $quien…"
                // El juego elige solo al personaje; si no lo hizo, espera en su lista a que lo elija el jugador.
                Espejo.Fase.ENTRANDO -> if (ahora - faseDesde > EnVivo.ELEGIR_MS) "El juego espera en su lista de personajes: toca aquí y elige a $quien." else "Entrando con $quien…"
                Espejo.Fase.CARGANDO_EL_MAPA -> "Cargando el mapa…"
                Espejo.Fase.EN_VIVO -> ""
            }, fase == Espejo.Fase.EN_VIVO)
            return true
        }
        // La pantalla espera el flujo desde el principio: la sesión vuelve a entrar al mapa, si está en el mapa y sin nada a medias.
        if (actual.paso != Paso.CAZANDO) { decir("La app está entrando al juego con $quien…", false); return true }
        while (reentradas.isNotEmpty() && ahora - reentradas.first() > EnVivo.VENTANA_MS) reentradas.removeFirst()
        if (reentradas.size >= EnVivo.MAX_REENTRADAS)
            return fin("No pude mostrar el juego en vivo: la app volvió a entrar al mapa ${EnVivo.MAX_REENTRADAS} veces en 10 min y la pantalla no llegó a engancharse. La caza sigue igual.", anotar)
        if (reentradas.isNotEmpty() && ahora - reentradas.last() < EnVivo.ENTRE_REENTRADAS_MS) {
            decir("Preparando el juego en vivo…", false)
            return true
        }
        val porQue = actual.reentrar()
        if (porQue == null) {
            reentradas.addLast(ahora)
            decir("La app vuelve a entrar al mapa con $quien para mostrarte el juego desde el principio (unos segundos)…", false)
        } else decir("${quien.replaceFirstChar { it.uppercase() }} $porQue: el juego en vivo empieza apenas termine, sin cortarle nada.", false)
        return true
    }

    /** Se dejó de mirar (se cerró la pantalla, la caza se detuvo): la sesión queda como estaba. */
    fun soltar() {
        terminada = true
        sesion?.let { if (it.testigo === espejo) it.testigo = null }
        sesion = null
    }

    /** La caza se detiene o reacomoda todo: la pantalla se cierra diciendo [motivo]. */
    fun terminar(motivo: String) {
        if (terminada) return
        soltar()
        try { pantalla.terminar(motivo) } catch (_: Throwable) {}
    }

    private fun decir(texto: String, enVivo: Boolean) {
        val d = texto to enVivo
        if (d == dicho) return
        dicho = d
        pantalla.estado(texto, enVivo)
    }

    private fun fin(motivo: String, anotar: (String) -> Unit): Boolean {
        anotar("Ver en vivo: $motivo")
        terminar(motivo)
        return false
    }
}
