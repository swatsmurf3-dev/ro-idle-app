package roidle.nucleo

import java.util.Base64
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * El arnés de «Ver en vivo» (v1.348): lo de la app (la sesión, quien mira, el espejo y el puente) contra un servidor de mentira, para
 * probarlo con la página REAL del juego en un navegador (`herramientas/en-vivo/probar.js`, que lo arranca y habla con él por líneas de
 * texto). Sirve para ver, cuando cambia el cliente del juego, que su página todavía entra por el espejo hasta el mapa.
 *
 * El servidor de mentira contesta lo justo, con el formato que lee el cliente: la cuenta, la lista de personajes, el servidor de mapa,
 * la entrada al mapa, y después un latido y un paso del personaje cada pocos segundos. La sesión de la app lo cree de verdad: entra,
 * caza y, cuando la página se presenta, vuelve a entrar al mapa.
 *
 * Líneas: navegador → arnés «P|marco|texto» (un mensaje de la página), «C» (la página se va a cargar), «Q» (terminar);
 *         arnés → navegador «G|base64» (el guion), «M|marco|texto», «R|motivo» (cargar de nuevo), «E|0 o 1|texto», «T|motivo»,
 *         y «# …» para leer.
 */
object ArnesEnVivo {
    // Números que no son de nadie: las cuentas del juego empiezan en 2000000 y los personajes en 150000.
    private const val AID = 1900001L
    private const val GID = 100001L
    /** Dónde está el personaje (cambia con el mapa). */
    private var X = 170
    private var Y = 370
    /** El personaje propio camina (el servidor de mapa lo manda con cada paso del bot). */
    private const val ZC_NOTIFY_PLAYERMOVE = 0x0087

    private val tabla = TablaDeTamanos.delRecurso()
    private val pendientes = ArrayDeque<() -> Unit>()
    private val salida = System.out

    private fun decir(linea: String) { synchronized(salida) { salida.println(linea); salida.flush() } }

    /** La red de mentira: cada conexión es del servidor de la cuenta, del de personajes o de uno de mapa, según a dónde apunte. */
    private class RedDeArnes(val contestar: (conexion: Int, url: String, datos: ByteArray) -> Unit, val abierta: (Int) -> Unit) : Red {
        val urls = HashMap<Int, String>()
        val cerradas = HashSet<Int>()
        private var siguiente = 1
        var deMapa = -1
        override fun abrir(url: String): Int {
            val id = siguiente++
            urls[id] = url
            if (url.endsWith(":5121")) deMapa = id
            abierta(id)
            return id
        }
        override fun enviar(conexion: Int, datos: ByteArray) { if (conexion !in cerradas) contestar(conexion, urls[conexion].orEmpty(), datos) }
        override fun cerrar(conexion: Int) { cerradas += conexion; if (deMapa == conexion) deMapa = -1 }
    }

    private fun posicion(x: Int, y: Int, dir: Int = 4) = byteArrayOf((x shr 2).toByte(), (((x and 3) shl 6) or (y shr 4)).toByte(), (((y and 0xF) shl 4) or dir).toByte())

    private fun paso(x0: Int, y0: Int, x1: Int, y1: Int) = byteArrayOf(
        (x0 shr 2).toByte(), (((x0 and 3) shl 6) or (y0 shr 4)).toByte(), (((y0 and 0xF) shl 4) or (x1 shr 6)).toByte(),
        (((x1 and 0x3F) shl 2) or (y1 shr 8)).toByte(), (y1 and 0xFF).toByte(), 0x88.toByte())

    /** Un personaje como lo manda el servidor de personajes (175 bytes): un Caballero de nivel 60. */
    private fun bloque(): ByteArray = Escritor(Leer.BLOQUE_PERSONAJE)
        .u32(GID).u32(123456).u32(0).u32(250000).u32(4321).u32(0).u32(40)
        .u32(0).u32(0).u32(0).u32(0).u32(0)
        .u16(3)
        .u32(4200).u32(0).u32(4800).u32(0).u32(180).u32(0).u32(220).u32(0)
        .u16(150).u16(7).u16(2).u16(0).u16(1)
        .u16(60)
        .u16(0).u16(0).u16(0).u16(0).u16(0).u16(1).u16(0)
        .cadena("Angelito", 24)
        .u8(60).u8(30).u8(40).u8(1).u8(30).u8(1)
        .u8(0).u8(1)
        .u16(0)
        .cadena("prt_fild08.gat", 16)
        .u32(0).u32(0).u32(0).u32(0)
        .u8(1)
        .bytes()

    /** La lista entera de una vez (0x006b), como la manda el servidor al aceptar la entrada: con ella el cliente elige solo. */
    private fun listaEntera(): ByteArray =
        ServidorFalso.variable(Id.HC_ACCEPT_ENTER_NEO_UNION, Escritor(23).u8(9).u8(9).u8(9).u8(0).u32(0).u32(0).u32(0).cadena("", 7).bytes() + bloque())

    /**
     * Lo que hace el servidor una vez que la página está en vivo, según el escenario ([args] 0): «basico» (nada más), «mapa» (a los 15 s
     * manda al personaje a otro mapa y a los 45 s a otro servidor de mapa) o «corte» (a los 15 s se cae la conexión de la app).
     *
     * «espera»: el personaje está ocupado (una Plaza, la Torre sin Fin) y la app no puede volver a entrar al mapa todavía. Desde que la
     * página se presenta, quien mira no hace nada durante [args] 1 segundos (150 si no se dice): la página espera sin respuesta.
     */
    @JvmStatic
    fun main(args: Array<String>) {
        val t0 = System.currentTimeMillis()
        val escenario = args.getOrNull(0) ?: "basico"
        val guion = ArrayDeque(when (escenario) {
            "mapa" -> listOf(15_000L to "otro mapa", 45_000L to "otro servidor")
            "corte" -> listOf(15_000L to "corte")
            else -> emptyList()
        })
        var vivoEn = 0L
        val esperaMs = if (escenario == "espera") (args.getOrNull(1)?.toLongOrNull() ?: 150L) * 1000 else 0L
        var esperaDesde = 0L
        lateinit var sesion: Sesion
        lateinit var red: RedDeArnes
        var entradas = 0
        var cargadoEn = 0L
        var idaYVuelta = false
        fun llega(conexion: Int, vararg paquetes: ByteArray) {
            val datos = paquetes.fold(ByteArray(0)) { a, b -> a + b }
            pendientes.addLast { if (conexion !in red.cerradas) sesion.alRecibir(conexion, datos) }
        }
        red = RedDeArnes(
            contestar = { conexion, url, datos ->
                val id = Lector(datos).u16()
                when {
                    url.endsWith(":6900") -> llega(conexion, ServidorFalso.loginAceptado3(AID, 99, 1, "127.0.0.1", 6121))
                    id == Id.CH_ENTER -> {
                        entradas++
                        decir("# servidor: entrada $entradas al servidor de personajes")
                        llega(conexion, Escritor(4).u32(AID).bytes(), ServidorFalso.cabeceraDePersonajes(), listaEntera(), ServidorFalso.paginas(1))
                    }
                    id == Id.CH_CHARLIST_REQ -> llega(conexion, ServidorFalso.listaDePersonajes(bloque()), ServidorFalso.estadoDelPin(0, AID))
                    id == Id.CH_SELECT_CHAR -> llega(conexion, ServidorFalso.mapaAsignado(GID, "prt_fild08.gat", "127.0.0.1", 5121))
                    id == Id.CZ_ENTER2 ->
                        llega(conexion, ServidorFalso.fijo(Id.ZC_ACCEPT_ENTER3, Escritor(12).u32(System.currentTimeMillis() and 0x7FFFFFFF).crudo(posicion(X, Y)).u8(5).u8(5).u16(0).u8(1).bytes()))
                    id == Id.CZ_NOTIFY_ACTORINIT -> {
                        cargadoEn = System.currentTimeMillis()
                        llega(conexion, ServidorFalso.parametro(5, 4200), ServidorFalso.parametro(6, 4800), ServidorFalso.parametro(7, 180), ServidorFalso.parametro(8, 220),
                            ServidorFalso.parametro(11, 60))
                    }
                    id == Id.CZ_REQUEST_TIME2 -> llega(conexion, Escritor(6).u16(Id.ZC_NOTIFY_TIME).u32(System.currentTimeMillis() and 0x7FFFFFFF).bytes())
                }
            },
            abierta = { id -> pendientes.addLast { if (id !in red.cerradas) sesion.alAbrir(id) } },
        )
        sesion = Sesion(red, tabla) { e -> if (e is Evento.Linea) decir("# sesión: ${e.texto}") }

        val marcos = HashMap<String, Any>()
        var mirada: Mirada? = null
        /** Quien mira atiende, salvo en la espera de «espera» (como con el personaje ocupado: todavía no se puede reentrar). */
        fun atender(m: Mirada): Boolean {
            val ahora = System.currentTimeMillis()
            if (esperaMs > 0 && m.espejo.fase == Espejo.Fase.ESPERANDO_LA_ENTRADA) {
                if (esperaDesde == 0L) { esperaDesde = ahora; decir("# el personaje está ocupado: la página espera ${esperaMs / 1000} s sin respuesta") }
                if (ahora - esperaDesde < esperaMs) return true
            }
            return m.atender(sesion, "Angelito", false) { decir("# $it") }
        }
        val puente = PuenteEnVivo(object : PuenteEnVivo.Vista {
            override fun alMarco(marco: Any, texto: String) = decir("M|$marco|$texto")
            override fun preparar(guion: String) = decir("G|" + Base64.getEncoder().encodeToString(guion.toByteArray(Charsets.UTF_8)))
            override fun recargar(motivo: String) = decir("R|$motivo")
            override fun estado(texto: String, enVivo: Boolean) = decir("E|${if (enVivo) 1 else 0}|$texto")
            override fun terminar(motivo: String) = decir("T|$motivo")
        }) { p, f ->
            val m = mirada?.takeIf { it.pantalla === p } ?: return@PuenteEnVivo false
            f(m.espejo); atender(m); true
        }

        val entrada = LinkedBlockingQueue<String>()
        Thread({ generateSequence { readLine() }.forEach { entrada.put(it) }; entrada.put("Q") }, "entrada").apply { isDaemon = true }.start()

        sesion.iniciar(Cuenta("arnes", "sin-clave", ""), ConfigServidor(), System.currentTimeMillis())
        var tic = 0L
        var latido = 0L
        while (true) {
            while (pendientes.isNotEmpty()) pendientes.removeFirst()()
            val ahora = System.currentTimeMillis()
            if (ahora - tic >= 1000) {
                tic = ahora
                sesion.tic(ahora)
                // Quien mira aparece cuando la sesión ya caza, como en la app (se abre «Ver en vivo» con el personaje en su mapa).
                if (mirada == null && sesion.paso == Paso.CAZANDO && ahora - t0 > 3000) {
                    decir("# la sesión ya caza: se abre «Ver en vivo»")
                    mirada = Mirada(-1, puente, tabla)
                }
                mirada?.let { m -> if (!atender(m)) { decir("# quien mira terminó"); mirada = null } }
                if (vivoEn == 0L && mirada?.espejo?.fase == Espejo.Fase.EN_VIVO) vivoEn = ahora
                val mapaDeAhora = red.deMapa
                if (vivoEn != 0L && guion.isNotEmpty() && ahora - vivoEn >= guion.first().first && mapaDeAhora > 0 && sesion.paso == Paso.CAZANDO) {
                    val que = guion.removeFirst().second
                    decir("# servidor: $que")
                    cargadoEn = 0L
                    when (que) {
                        "otro mapa" -> { X = 150; Y = 150; llega(mapaDeAhora, ServidorFalso.cambioDeMapa("prontera.gat", X, Y)) }
                        "otro servidor" -> { X = 170; Y = 370; llega(mapaDeAhora, ServidorFalso.cambioDeServidor("prt_fild08.gat", "127.0.0.1", 5121)) }
                        "corte" -> pendientes.addLast { red.cerradas += mapaDeAhora; red.deMapa = -1; sesion.alCerrar(mapaDeAhora, 1006, "corte de prueba") }
                    }
                }
            }
            // El servidor de mapa: un latido cada 5 s y, ya cargado el mapa, el personaje da unos pasos (lo que se ve «en vivo»).
            val mapa = red.deMapa
            if (mapa > 0 && sesion.paso == Paso.CAZANDO && ahora - latido >= 5000) {
                latido = ahora
                val bloque = ArrayList<ByteArray>()
                bloque += ServidorFalso.pingLive()
                if (cargadoEn != 0L && ahora - cargadoEn > 2000) {
                    idaYVuelta = !idaYVuelta
                    val (x0, y0, x1, y1) = if (idaYVuelta) listOf(X, Y, X + 6, Y - 5) else listOf(X + 6, Y - 5, X, Y)
                    bloque += ServidorFalso.fijo(ZC_NOTIFY_PLAYERMOVE, Escritor(10).u32(ahora and 0x7FFFFFFF).crudo(paso(x0, y0, x1, y1)).bytes())
                    bloque += ServidorFalso.parametro(5, 4200L - (ahora / 5000 % 7) * 150)
                }
                llega(mapa, *bloque.toTypedArray())
            }
            val linea = entrada.poll(50, TimeUnit.MILLISECONDS) ?: continue
            when {
                linea == "Q" -> {
                    mirada?.let { decir("# espejo: " + it.espejo.resumen()) }
                    decir("# la página dijo: " + puente.diagnostico().ifEmpty { "nada" })
                    decir("# fin")
                    return
                }
                linea == "C" -> puente.cargaNueva()
                linea.startsWith("P|") -> {
                    val resto = linea.substring(2)
                    val marco = marcos.getOrPut(resto.substringBefore('|')) { resto.substringBefore('|') }
                    try { puente.deLaPagina(marco, resto.substringAfter('|')) } catch (e: Exception) { decir("# ERROR del puente: $e") }
                }
            }
        }
    }
}
