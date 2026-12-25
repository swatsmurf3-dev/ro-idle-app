package roidle.nucleo

/**
 * «Ver en vivo» (v1.348): el espejo de la conexión de una sesión para la pantalla del juego.
 *
 * El juego deja una sola conexión por cuenta, así que la pantalla del juego (su cliente oficial, dentro de la app) no se conecta al
 * servidor: su WebSocket lo atiende este espejo con lo que el servidor le manda a la sesión de la app, tal cual y en el mismo orden.
 * La conexión sigue siendo de la app (el autopiloto no cambia nada) y de la pantalla al servidor no pasa nada: solo se mira. El espejo
 * no tiene cómo mandar: no conoce la red.
 *
 * Para dibujarse, el cliente necesita el flujo desde el principio de una entrada (la lista de personajes, la entrada al mapa, la
 * mochila, lo que hay alrededor). Por eso el espejo graba cada «época» de la sesión —su paso por el servidor de personajes y los
 * servidores de mapa que siguen— desde el primer byte, y si la pantalla llega con la época ya avanzada pide una reentrada
 * ([necesitaReentrada], [Sesion.reentrar]): con ella el servidor manda todo de nuevo.
 *
 * El cliente va a su ritmo, como con el servidor de verdad: el espejo espera a que elija al personaje antes de darle el servidor de
 * mapa, y a que termine de cargar cada mapa (su «ya cargué») antes de seguir. Lo que llega mientras tanto queda en cola.
 *
 * Lo llama un solo hilo (el de la sesión): la sesión por [TestigoDeRed] y la pantalla por [delCanal], [canalCerrado] y [paginaNueva].
 */
class Espejo(
    private val tabla: TablaDeTamanos,
    private val pantalla: Pantalla,
    private val reloj: () -> Long = System::currentTimeMillis,
) : TestigoDeRed {

    /** La pantalla del juego vista desde el espejo. */
    interface Pantalla {
        /** Un mensaje del servidor para el WebSocket [canal] de la página, como le llegó a la app. */
        fun entregar(canal: Int, datos: ByteArray)
        /** La página ya no puede seguir con lo que tiene y hay que cargarla de nuevo. [motivo], para la bitácora. */
        fun recargar(motivo: String)
    }

    /** En qué va la pantalla, para decirlo mientras carga. */
    enum class Fase { SIN_PAGINA, ESPERANDO_LA_ENTRADA, ENTRANDO, CARGANDO_EL_MAPA, EN_VIVO }

    /** Un mensaje para la página (paquetes enteros) y lo que hay que esperar antes o después de dárselo. */
    private class Trozo(val datos: ByteArray, val pideSeleccion: Boolean, val esperaCarga: Boolean, val relevo: Boolean)

    /** Lo que mandó un servidor (el de personajes o uno de mapa) por una conexión de la sesión, partido en mensajes. */
    private class Tramo(val conexion: Int, val deMapa: Boolean, tabla: TablaDeTamanos) {
        val fragmentador = Fragmentador(tabla).also { if (!deMapa) it.esperarCrudo(4) } // el AID llega primero, sin cabecera
        /** El principio de un paquete que todavía no llegó entero. */
        var resto = ByteArray(0)
        val trozos = ArrayDeque<Trozo>()
        /** Terminó con el relevo (el servidor de mapa asignado o el cambio de servidor): lo que siga por esta conexión no cuenta. */
        var relevado = false
    }

    /** Una entrada de la sesión al juego, grabada desde el servidor de personajes. */
    private class Epoca {
        val tramos = ArrayList<Tramo>()
        /** Cuándo el servidor de mapa aceptó la entrada (0 = todavía no: no se le da a la página una entrada que puede fallar). */
        var aceptadaEn = 0L
        /** Lo grabado que todavía no se entregó. */
        var bytes = 0
        /** Una página ya empezó a leerla: lo entregado no se guarda, así que otra carga de la página necesita una época nueva. */
        var servida = false
    }

    private var epoca: Epoca? = null
    private var sirviendo: Epoca? = null
    /** El tramo de [sirviendo] que la página está leyendo. */
    private var indice = 0
    private var canalDePersonajes = -1
    private var canalDeMapa = -1
    /** La página ya se presentó al servidor de personajes y espera una época que se le pueda dar. */
    private var esperandoEpoca = false
    private var seleccion = false
    /** La página está cargando un mapa: nada más hasta su «ya cargué». */
    private var esperandoCarga = false
    /** Mapas que la página terminó de cargar desde que arrancó. */
    private var cargas = 0
    /** Desde cuándo hay algo para la página que no se le puede dar (0 = no hay nada trabado). */
    private var trabadaDesde = 0L
    /** La última hora del servidor que se vio pasar y cuándo. */
    private var horaVista = 0L
    private var horaVistaEn = 0L
    /** Los últimos paquetes que mandó la página (sus números), para el diagnóstico: dicen en qué paso se quedó. */
    private val deLaPagina = ArrayDeque<Int>()

    val fase: Fase get() = when {
        sirviendo != null && cargas > 0 -> Fase.EN_VIVO
        sirviendo != null && indice > 0 -> Fase.CARGANDO_EL_MAPA
        sirviendo != null -> Fase.ENTRANDO
        esperandoEpoca -> Fase.ESPERANDO_LA_ENTRADA
        else -> Fase.SIN_PAGINA
    }

    /**
     * La página espera y lo grabado no le sirve (la época ya iba avanzada, otra carga ya la leyó o no hay ninguna): hace falta que la
     * sesión vuelva a entrar al mapa. Con una entrada en curso no: se le da esa en cuanto el mapa la acepte.
     */
    val necesitaReentrada: Boolean get() = esperandoEpoca && epoca.let { it == null || it.servida || (it.aceptadaEn != 0L && !vigente(it)) }

    /** Para el diagnóstico: en qué va y cuánto tiene en cola. */
    fun resumen(): String {
        val e = sirviendo ?: epoca
        return "${fase.name.lowercase().replace('_', ' ')}" + (e?.let { " · ${it.bytes / 1024} KB en cola" } ?: "") +
            (if (esperandoCarga) " · espera a que la pantalla cargue el mapa" else "") +
            (if (sirviendo != null && indice > 0 && canalDeMapa < 0) " · espera a que la pantalla abra el mapa" else "") +
            (if (sirviendo != null && indice == 0 && !seleccion) " · espera a que la pantalla elija al personaje" else "") +
            (if (deLaPagina.isEmpty()) "" else " · lo último de la pantalla: " + deLaPagina.joinToString(" ") { "0x%04x".format(it) })
    }

    private fun vigente(e: Epoca) = reloj() - e.aceptadaEn <= VIGENCIA_MS

    // ── La sesión ────────────────────────────────────────────────────────────────────────────────

    override fun abierta(conexion: Int, paso: Paso) {
        when (paso) {
            Paso.PERSONAJES -> {
                // Una entrada nueva (la reentrada pedida o una reconexión de la app): empieza otra época.
                cortar("la app volvió a entrar al juego")
                epoca = Epoca().also { it.tramos += Tramo(conexion, deMapa = false, tabla) }
            }
            Paso.MAPA -> {
                // El servidor de mapa que le asignaron o al que lo mandaron: sigue la época si se vio el aviso.
                val e = epoca
                if (e != null && e.tramos.last().relevado) e.tramos += Tramo(conexion, deMapa = true, tabla)
                else cortar("la app cambió de servidor de mapa por su cuenta")
            }
            else -> cortar("la app volvió a entrar con la cuenta")
        }
    }

    override fun recibido(conexion: Int, datos: ByteArray) {
        val e = epoca ?: return
        val t = e.tramos.last()
        if (t.conexion != conexion || t.relevado) return
        val aceptada = e.aceptadaEn != 0L
        grabar(e, t, datos)
        if (!aceptada && e.aceptadaEn != 0L && esperandoEpoca && !e.servida) servir(e) else if (sirviendo === e) bombear()
        vigilar()
    }

    override fun cerrada(conexion: Int) {
        val e = epoca ?: return
        val t = e.tramos.last()
        // La de un tramo que ya pasó el relevo es la conexión anterior, que la sesión suelta al entrar a la siguiente.
        if (t.conexion == conexion && !t.relevado) cortar("la app perdió la conexión con el juego y vuelve a entrar")
    }

    /** La sesión ya no es la misma (la app la armó de nuevo) o se dejó de mirar: lo grabado no vale. */
    fun olvidar(motivo: String) = cortar(motivo)

    /** Parte lo que llegó en mensajes de paquetes enteros, con sus esperas, y los deja en la cola del tramo. */
    private fun grabar(e: Epoca, t: Tramo, datos: ByteArray) {
        val todo = if (t.resto.isEmpty()) datos else t.resto + datos
        val fragmentos = t.fragmentador.alimentar(datos)
        var pos = 0
        var inicio = 0
        fun emitir(hasta: Int, pideSeleccion: Boolean = false, esperaCarga: Boolean = false, relevo: Boolean = false) {
            if (hasta > inicio) {
                t.trozos.addLast(Trozo(todo.copyOfRange(inicio, hasta), pideSeleccion, esperaCarga, relevo))
                e.bytes += hasta - inicio
            }
            inicio = hasta
        }
        for (f in fragmentos) {
            val largo = when (f) {
                is Fragmento.Paquete -> f.datos.size
                is Fragmento.Crudo -> f.datos.size
                is Fragmento.ExtensionJson -> f.largo
                is Fragmento.Desconocido -> f.largo
            }
            val id = (f as? Fragmento.Paquete)?.id ?: -1
            if (!t.deMapa) {
                if (id == Id.HC_NOTIFY_ZONESVR2) {
                    // El servidor de mapa asignado: va en su propio mensaje, cuando la página haya elegido al personaje. Con él termina
                    // el servidor de personajes.
                    emitir(pos)
                    pos += largo
                    emitir(pos, pideSeleccion = true, relevo = true)
                    t.relevado = true
                    break
                }
                pos += largo
                continue
            }
            pos += largo
            when (id) {
                Id.ZC_ACCEPT_ENTER, Id.ZC_ACCEPT_ENTER2, Id.ZC_ACCEPT_ENTER3 -> {
                    if (e.aceptadaEn == 0L) e.aceptadaEn = reloj()
                    emitir(pos, esperaCarga = true) // el cliente carga el mapa y avisa; el servidor sigue después de eso
                }
                Id.ZC_NPCACK_MAPMOVE -> emitir(pos, esperaCarga = true)
                Id.ZC_NOTIFY_TIME -> (f as Fragmento.Paquete).let { p ->
                    if (p.datos.size >= 6) { horaVista = Lector(p.datos, 2).u32(); horaVistaEn = reloj() }
                }
            }
            if (id == Id.ZC_NPCACK_SERVERMOVE || id == Id.ZC_NPCACK_SERVERMOVE2) {
                // El mapa vive en otro servidor: el cliente abre otra conexión, que sigue con el tramo siguiente.
                emitir(pos, relevo = true)
                t.relevado = true
                break
            }
        }
        if (t.relevado) { t.resto = ByteArray(0); return }
        emitir(pos)
        t.resto = if (pos < todo.size) todo.copyOfRange(pos, todo.size) else ByteArray(0)
    }

    private fun cortar(motivo: String) {
        val e = epoca ?: return
        epoca = null
        if (sirviendo === e) dejarDeServir(motivo)
    }

    // ── La página ────────────────────────────────────────────────────────────────────────────────

    /** La página se cargó de nuevo: sus canales de antes ya no existen. */
    fun paginaNueva() {
        sirviendo = null
        soltarLaPagina()
    }

    /** Lo que la página manda por su WebSocket [canal]. Nada de esto llega al servidor: solo dice en qué va la página. */
    fun delCanal(canal: Int, datos: ByteArray) {
        if (datos.size < 2) return
        val id = (datos[0].toInt() and 0xFF) or ((datos[1].toInt() and 0xFF) shl 8)
        if (id != Id.CZ_REQUEST_TIME2) { if (deLaPagina.size >= RECUERDA) deLaPagina.removeFirst(); deLaPagina.addLast(id) }
        when (id) {
            Id.CH_ENTER -> {
                // La página arrancó y se presenta al servidor de personajes (su «retomada»): empieza de cero.
                paginaNueva()
                canalDePersonajes = canal
                esperandoEpoca = true
                val e = epoca
                if (e != null && !e.servida && e.aceptadaEn != 0L && vigente(e)) servir(e)
            }
            Id.CH_SELECT_CHAR -> if (canal == canalDePersonajes) { seleccion = true; bombear() }
            Id.CZ_ENTER2 -> {
                if (sirviendo != null && indice > 0 && canalDeMapa < 0) { canalDeMapa = canal; bombear() }
                // La reconexión propia del cliente (o una entrada que nadie le dio): aquí no hay un servidor que la reciba.
                else if (canal != canalDeMapa) fuera("la pantalla del juego quiso reconectarse por su cuenta")
            }
            Id.CZ_NOTIFY_ACTORINIT -> if (canal == canalDeMapa && esperandoCarga) { esperandoCarga = false; cargas++; bombear() }
            // El latido del cliente: sin respuesta, a los 2 min corta su conexión. Se le contesta como el servidor, con su hora.
            Id.CZ_REQUEST_TIME2 -> if (canal == canalDeMapa) pantalla.entregar(canal, horaDelServidor())
            Id.CA_LOGIN -> fuera("la pantalla del juego pidió la cuenta")
        }
    }

    /** La página cerró su WebSocket [canal]. */
    fun canalCerrado(canal: Int) {
        if (canal == canalDeMapa) {
            canalDeMapa = -1
            if (sirviendo != null) dejarDeServir("la pantalla del juego cerró su conexión con el mapa")
        } else if (canal == canalDePersonajes) {
            // Después de entrar al mapa el cliente la cierra siempre. Antes, dejó la entrada a medias.
            canalDePersonajes = -1
            if (esperandoEpoca) esperandoEpoca = false
            else if (sirviendo != null && indice == 0) dejarDeServir("la pantalla del juego dejó la entrada a medias")
        }
    }

    /** Cada segundo: que lo grabado no crezca sin fin ni se quede esperando a una página que no avanza. */
    fun tic() = vigilar()

    private fun servir(e: Epoca) {
        esperandoEpoca = false
        e.servida = true
        sirviendo = e
        indice = 0; seleccion = false; esperandoCarga = false; cargas = 0; canalDeMapa = -1; trabadaDesde = 0L
        bombear()
    }

    /** Le da a la página lo que ya se le puede dar, en orden. */
    private fun bombear() {
        val e = sirviendo ?: return
        while (true) {
            val t = e.tramos.getOrNull(indice) ?: break // la sesión todavía no abrió ese servidor
            val canal = if (t.deMapa) canalDeMapa else canalDePersonajes
            val z = t.trozos.firstOrNull() ?: break
            if (canal < 0 || esperandoCarga || (z.pideSeleccion && !seleccion)) {
                if (trabadaDesde == 0L) trabadaDesde = reloj()
                return
            }
            t.trozos.removeFirst()
            e.bytes -= z.datos.size
            trabadaDesde = 0L
            if (z.esperaCarga) esperandoCarga = true
            if (z.relevo) { indice++; canalDeMapa = -1 }
            pantalla.entregar(canal, z.datos)
        }
        // Sin nada pendiente; esperar una carga o un canal también es estar trabada si dura.
        if (esperandoCarga || (indice > 0 && canalDeMapa < 0)) { if (trabadaDesde == 0L) trabadaDesde = reloj() } else trabadaDesde = 0L
    }

    private fun vigilar() {
        val e = epoca
        // Nadie la lee: una grabación que ya no se podría dar entera a una página nueva no se guarda.
        if (e != null && sirviendo !== e && (e.servida || (e.aceptadaEn != 0L && !vigente(e)) || e.bytes > TOPE_SIN_MIRAR)) epoca = null
        val s = sirviendo ?: return
        if (s.bytes > TOPE_MIRANDO) return dejarDeServir("la pantalla del juego se quedó atrás de lo que pasa en el servidor")
        if (trabadaDesde != 0L && reloj() - trabadaDesde > TRABADA_MAX_MS)
            dejarDeServir(if (esperandoCarga) "la pantalla del juego no terminó de cargar el mapa" else "la pantalla del juego no siguió con la entrada")
    }

    /** La página dejó de poder seguir con lo que se le estaba dando: se suelta y se carga de nuevo. */
    private fun dejarDeServir(motivo: String) {
        val s = sirviendo
        sirviendo = null
        if (s != null && epoca === s) epoca = null
        soltarLaPagina()
        pantalla.recargar(motivo)
    }

    /** La página pidió algo que aquí no existe. */
    private fun fuera(motivo: String) {
        if (sirviendo != null) dejarDeServir(motivo) else { soltarLaPagina(); pantalla.recargar(motivo) }
    }

    private fun soltarLaPagina() {
        canalDePersonajes = -1; canalDeMapa = -1
        esperandoEpoca = false; seleccion = false; esperandoCarga = false
        cargas = 0; indice = 0; trabadaDesde = 0L
    }

    /** `ZC_NOTIFY_TIME`: la hora del servidor, la última que se vio más lo que pasó desde entonces. */
    private fun horaDelServidor(): ByteArray {
        val ahora = reloj()
        val hora = if (horaVistaEn != 0L) horaVista + (ahora - horaVistaEn) else ahora
        return Escritor(6).u16(Id.ZC_NOTIFY_TIME).u32(hora and 0xFFFFFFFFL).bytes()
    }

    companion object {
        /**
         * Cuánto después de entrar al mapa una época que nadie leyó todavía se le puede dar entera a la página (sin reentrar). Alcanza para
         * que la página, que tarda en cargarse más que la app en reconectarse, llegue a la entrada nueva de la app; pasado de eso (o de
         * [TOPE_SIN_MIRAR]) le tocaría leer demasiado de golpe, y se pide una reentrada.
         */
        const val VIGENCIA_MS = 90_000L
        /** Lo más que se guarda de una época que nadie lee. */
        const val TOPE_SIN_MIRAR = 1 shl 20
        /** Lo más que se le guarda en cola a una página que lee: pasado de eso, se quedó atrás y se carga de nuevo. */
        const val TOPE_MIRANDO = 4 shl 20
        /** Lo más que se espera a que la página cargue un mapa, elija al personaje o abra su conexión con el mapa. */
        const val TRABADA_MAX_MS = 120_000L
        /** Cuántos de los últimos paquetes de la página se recuerdan para el diagnóstico. */
        private const val RECUERDA = 8
    }
}
