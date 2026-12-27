package roidle.nucleo

/** Dónde está el juego. Se lee de `Config.local.js` al arrancar (ver [ConfigDelJuego]). */
data class ConfigServidor(
    val proxy: String = "wss://ws.roclassicidle.com.br",
    val direccion: String = "127.0.0.1",
    val puerto: Int = 6900,
    val version: Long = 55,
    val clientType: Int = 12,
    val packetver: Int = TablaDeTamanos.PACKETVER,
) {
    /** Como `Socket$1` del cliente: el puente recibe el destino en la ruta. */
    fun url(ip: String, puerto: Int): String = proxy.trimEnd('/') + "/" + ip + ":" + puerto
}

/** [crear] (v1.256): la cuenta entra solo a crear ese personaje y se desconecta (ver [Evento.Creacion]). */
data class Cuenta(val usuario: String, val contrasena: String, val personaje: String, val crear: NuevoPersonaje? = null)

enum class Paso(val texto: String) {
    DETENIDO("Detenido"),
    CUENTA("Entrando a la cuenta"),
    FILA("En la fila de entrada"),
    PERSONAJES("Eligiendo personaje"),
    MAPA("Entrando al mapa"),
    CAZANDO("Conectado en el mapa"),
    ESPERANDO("Esperando para reintentar"),
}

/** Lo que la sesión le cuenta a la app. */
sealed class Evento {
    data class Linea(val texto: String) : Evento()
    /** El líder sacó del grupo a [nombre], que ya no era de aquí (v1.385): el juego solo lo deja volver invitado ([ConfigDeGrupo.sacados]). */
    data class SacadoDelGrupo(val nombre: String) : Evento()
    data class CambioDePaso(val paso: Paso) : Evento()
    data class Ficha(val personaje: Personaje, val mapa: String) : Evento()
    /**
     * Los personajes de la cuenta, como los manda el juego al entrar (v1.377), para mostrarla por su personaje también sin conectar
     * ([PersonajesVistos]). [entera]: ya llegaron todos (el juego los manda por páginas).
     */
    data class Personajes(val lista: List<roidle.nucleo.Personaje>, val entera: Boolean) : Evento()
    data class Parametro(val nombre: String, val valor: Long) : Evento()
    data class Abate(val mobId: Long, val total: Int, val compartido: Boolean = false) : Evento()
    /** Un JSON del juego tal como llegó: config del bot, catálogo, reporte offline… */
    data class Json(val tipo: String, val texto: String) : Evento()
    /** Se detuvo y no va a reintentar sola. */
    data class Detenida(val motivo: String) : Evento()
    /**
     * v1.267: el juego dijo algo de la cuenta que el jugador tiene que saber ([AlertasDeCuenta]): otro entró con ella, la contraseña ya no
     * sirve, la bloqueó o la suspendió, o un administrador la desconectó. [codigo]: el del juego; [hasta]: la fecha que manda con la
     * suspensión ("" si no la manda). Llega justo antes de [Detenida].
     */
    data class AlertaDeCuenta(val tipo: TipoDeAlerta, val codigo: Int, val hasta: String = "") : Evento()
    /** El Álbum de Cartas de la cuenta, en una línea (registradas y bonos). */
    data class Album(val resumen: String) : Evento()
    /** El bot: estado en vivo y, en las respuestas, la config completa. */
    data class Bot(val estado: EstadoBot) : Evento()
    /** El catálogo de caza completo (cuando llegaron todas sus partes). */
    data class CatalogoListo(val catalogo: Catalogo) : Evento()
    /** Atributos base y puntos libres, cuando cambian. */
    data class Puntos(val atributos: Atributos?, val puntosAtributo: Int, val puntosHabilidad: Int) : Evento()
    /** El personaje recogió un objeto (el bot o a mano). */
    /** Lo recogido cazando; [runas]: las de la pieza de equipo (v1.223: para anotarlas, [RegistroDeRunas]). */
    data class Recogido(val itemId: Int, val cantidad: Int, val runas: List<Runa> = emptyList()) : Evento()
    /** La mochila cambió: [objetos] es una copia (lo puesto y lo que lleva). */
    data class Mochila(val objetos: List<EnMochila>) : Evento()
    /** La Historia del juego y la escena abierta (canal nuevo de misiones). */
    data class Historia(val historia: roidle.nucleo.Historia?, val escena: Escena?) : Evento()
    /** Lo que manda el servidor de las misiones (la lista completa o un aviso parcial). */
    data class Misiones(val texto: String, val nuevas: Boolean) : Evento()
    /** El servidor rechazó aceptar o entregar una misión (o un paso de la historia). */
    data class MisionRechazada(val id: String, val motivo: String) : Evento()
    /** El mapa en el que está el personaje cambió. */
    data class MapaActual(val mapa: String) : Evento()
    /**
     * Cuántos jugadores había en el canal elegido al viajar a [mapa] y en todos sus canales ([total]). [masGente] (v1.366): si se eligió
     * el de más gente (lo normal) o el más vacío (donde los monstruos se reparten o la población no crece).
     */
    data class Canal(val mapa: String, val jugadores: Int, val total: Int = 0, val masGente: Boolean = true) : Evento()
    /** El personaje murió en [mapa]. */
    data class Muerte(val mapa: String) : Evento()
    /** Lo que respondió el juego al canjear un cupón. */
    data class Cupon(val codigo: String, val ok: Boolean, val texto: String) : Evento()
    /** Los estados (buffs) que tienes puestos: icono del juego (EFST) → su primer valor (el nivel, si lo da). */
    data class Estados(val activos: Map<Int, Int>) : Evento()
    /** El pase de batalla de la temporada (sus misiones diarias y semanales), cada vez que cambia. */
    data class Pase(val estado: EstadoDelPase) : Evento()
    /** El botín de cada monstruo según el Codex del servidor (todas las páginas juntas). */
    data class Codex(val especies: org.json.JSONArray) : Evento()
    /** Cómo está el grupo (miembros, líder, en qué mapa anda cada uno). */
    data class Grupo(val estado: EstadoDeGrupo, val avisoEntrada: String = "") : Evento()
    /**
     * La cuenta entró solo a crear un personaje ([Cuenta.crear], v1.256) y terminó: [ok] con el [nombre] y la [ranura] (desde 0) del
     * creado; si no, [motivo] con el texto del juego. [yaEstaba] (v1.260): ese personaje ya estaba en la cuenta (por ejemplo, el juego lo
     * creó la vez anterior y la respuesta se perdió), así que no se volvió a pedir. Después la sesión se detiene.
     */
    data class Creacion(val ok: Boolean, val nombre: String, val ranura: Int = -1, val motivo: String = "", val yaEstaba: Boolean = false) : Evento()
    /** Entrando a crear un personaje (v1.260): en qué paso va, para mostrarlo mientras espera (la fila, el pedido, la revisión). */
    data class Creando(val paso: String) : Evento()
}

/** El WebSocket lo pone la plataforma. Cada conexión lleva un número para ignorar avisos viejos. */
interface Red {
    fun abrir(url: String): Int
    fun enviar(conexion: Int, datos: ByteArray)
    fun cerrar(conexion: Int)
}

/**
 * Quien mira la conexión de una sesión sin tocarla (v1.348, «Ver en vivo», [Espejo]): qué conexión abre y para qué, lo que le llega
 * por la vigente, tal cual, y cuándo la suelta. Se llama desde el hilo de la sesión.
 */
interface TestigoDeRed {
    /** La sesión abrió [conexion] (todavía sin contestar) para [paso]: la cuenta, los personajes o el mapa. */
    fun abierta(conexion: Int, paso: Paso)
    /** Llegó [datos] por [conexion], la vigente, antes de que la sesión lo lea. */
    fun recibido(conexion: Int, datos: ByteArray)
    /** La sesión soltó [conexion]: se cerró, falló o ya no hace falta. */
    fun cerrada(conexion: Int)
}

/**
 * Entra al juego y se queda en el mapa con el latido, como el cliente del navegador.
 *
 * No tiene hilos ni relojes propios: la plataforma le pasa lo que llega ([alAbrir], [alRecibir],
 * [alCerrar]) y la llama cada segundo con [tic]. Todo se llama desde un solo hilo.
 */
class Sesion(
    private val red: Red,
    private val tabla: TablaDeTamanos,
    /**
     * Vuelve a leer la dirección y la versión del juego antes de cada reintento: el juego se actualiza
     * y el servidor rechaza la versión vieja (código 5). Null = usar siempre la primera.
     */
    private val refrescarConfig: (() -> ConfigServidor)? = null,
    private val oyente: (Evento) -> Unit,
) {
    /** Un error de quien escucha (la app) no debe cortar lo que sigue del paquete: se anota y se sigue. */
    private val erroresAnotados = HashSet<String>()

    private fun alEvento(e: Evento) {
        try { oyente(e) } catch (t: Throwable) {
            val clave = "${e.javaClass.simpleName}:${t.javaClass.simpleName}"
            if (erroresAnotados.add(clave)) try { oyente(Evento.Linea("Error de la app con ${e.javaClass.simpleName}: ${describir(t)}")) } catch (_: Throwable) {}
        }
    }

    private fun describir(t: Throwable): String =
        "${t.javaClass.simpleName}: ${t.message ?: ""}" + (t.stackTrace.firstOrNull { it.className.startsWith("roidle") }?.let { " (${it.fileName}:${it.lineNumber})" } ?: "")

    /**
     * «Ver en vivo» (v1.348): quien mira esta conexión para mostrarla en la pantalla del juego ([Espejo]). No cambia nada de lo que hace
     * la sesión. Se pone y se quita desde el hilo de la sesión.
     */
    var testigo: TestigoDeRed? = null

    /** Un error de quien mira no debe tocar la conexión: se lo suelta, se anota y la sesión sigue. */
    private inline fun alTestigo(f: (TestigoDeRed) -> Unit) {
        val t = testigo ?: return
        try { f(t) } catch (e: Throwable) {
            testigo = null
            try { oyente(Evento.Linea("Ver en vivo: falló el espejo de la conexión (${describir(e)}); lo suelto y la caza sigue.")) } catch (_: Throwable) {}
        }
    }

    var paso: Paso = Paso.DETENIDO
        private set

    private var config = ConfigServidor()
    private var cuenta: Cuenta? = null

    private val fragmentador = Fragmentador(tabla)
    private var conexion = -1
    private var conectada = false
    private var anterior = -1 // servidor de personajes, abierto hasta que el mapa acepte
    private var paquetesAnotados = 0

    // Datos que pasan de un servidor al otro
    private var login: LoginAceptado? = null
    private var personajes: List<Personaje> = emptyList()
    private var elegido: Personaje? = null
    private var paginasPedidas = false
    /** Páginas de la lista de personajes que anunció el servidor (HC_CHARLIST_NOTIFY), cuántas llegaron y cuándo la última. */
    private var paginasEsperadas = 0
    private var paginasLlegadas = 0
    private var ultimaPaginaEn = 0L
    private var estadoPin: Int? = null
    private var listaDesde = 0L
    /** La lista llegó entera de una vez (HC_ACCEPT_ENTER_NEO_UNION, sin páginas). */
    private var listaEntera = false
    /** Los espacios de personaje de la cuenta (HC_ACCEPT_ENTER_NEO_UNION_HEADER; 0 = no llegó). */
    private var espacios = 0
    /**
     * La última noticia de la lista (v1.260): la entrada aceptada, la lista entera o una página, aunque lleguen vacías. Antes se contaba
     * desde el primer personaje y, en una cuenta nueva sin el estado del PIN, la lista nunca se daba por leída.
     */
    private var listaNoticiaEn = 0L
    // Crear un personaje (v1.256): cuándo se mandó el pedido en esta conexión, en qué espacio, cuándo se volvió a pedir la lista tras
    // la espera; si ya se mandó alguna vez (una reconexión lo encuentra en la lista: se creó) y si ya terminó.
    private var creacionEnviadaEn = 0L
    private var ranuraDeCreacion = -1
    private var listaPedidaTrasEspera = 0L
    private var creacionMandada = false
    private var creacionTerminada = false
    private var gid = 0L
    /** En qué mapa está, con el nombre del juego (con «.gat» y canal si así lo dijo el servidor). */
    private var mapa = ""
    /**
     * Como lo llamó el servidor al entrar («mag_dun02.gat»): el terreno que carga el cliente. Es el mismo mapa, salvo en los que el juego arma
     * con el terreno de otro (v1.344; [anotarMapa]).
     */
    private var terreno = ""
    /** Que esté en [mapa] sale del viaje que pedí: el servidor dijo solo el terreno y el catálogo todavía no lo confirmó (v1.344). */
    private var mapaSinConfirmar = false
    private var seleccionEnviada = false

    // Relojes
    private var ahora = 0L
    private var ultimoLatido = 0L
    private var ultimoRecibido = 0L
    /** Cuándo se abrió la conexión actual (para el vigía de los pasos antes del mapa). */
    private var abiertaEn = 0L
    private var entradaAlMapa = 0L
    private var reintentarEn = 0L
    private var intentos = 0
    /** «Ver en vivo» (v1.348): la espera de ahora es la de una reentrada ([reentrar]): al vencer va directo al servidor de personajes. */
    private var reentrando = false
    /**
     * La entrada en curso es la de una reentrada ([entrarAPersonajes]) y el mapa todavía no la aceptó. Si algo la corta, sea lo que sea,
     * la sesión no queda detenida por haber mirado: entra con la cuenta, como en cualquier reconexión ([falla]).
     */
    private var entradaDeReentrada = false
    private var cazandoDesde = 0L

    // Cuentas del mapa
    private var abates = 0
    private var abatesPropios = 0
    private var abatesCompartidos = 0
    val evidenciaAbates: String get() = "avisos propios $abatesPropios, compartidos $abatesCompartidos"
    private val combateObservado = CombateObservado()
    private fun publicarCombate(forzar: Boolean = false) {
        combateObservado.publicar(ahora, forzar)?.let { alEvento(Evento.Json(CombateObservado.TIPO, it.toString())) }
    }
    private var requestId = 1
    private val catalogo = ArmadorDeCatalogo()
    private var revisionConfig = 0
    private var botLigado: Boolean? = null
    /** A dónde se viaja para cazar al llegar (null = no se viaja). Se anota cuándo, para no esperar para siempre. */
    private var cazarAlLlegar: String? = null
        set(v) { field = v; if (v != null) cazarDesde = ahora }
    private var cazarDesde = 0L
    private var configAlLlegar: org.json.JSONObject? = null
    /**
     * A dónde volver a cazar si un mandado (tienda, refino, purificación) o un viaje quedó a medias por una reconexión o
     * porque el viaje de vuelta no llegó: sin esto se quedaba en la ciudad con el bot apagado. Se reintenta cada 30 s,
     * como mucho [REGRESOS_MAX] veces.
     */
    private var regresoPendiente: Pair<String, org.json.JSONObject?>? = null
    private var regresoIntentoEn = 0L
    private var regresoIntentos = 0
    /** Hay una vuelta a cazar pendiente ([regresoPendiente]): la sesión la reintenta sola (v1.305, para que el autopiloto no la pise). */
    val vueltaPendiente: Boolean get() = regresoPendiente != null

    /**
     * Los viajes que no llegaron en 60 s (v1.305), por mapa: cuántos seguidos y el último. Llegar al mapa lo borra. Antes nada lo contaba: el
     * piloto pedía cada 90 s el viaje a un mapa que no abría para su nivel y la principal se quedaba en la ciudad con el bot apagado.
     */
    private val viajesSinLlegar = java.util.concurrent.ConcurrentHashMap<String, Pair<Int, Long>>()

    /**
     * Los mapas a los que el viaje no llegó [VIAJES_SIN_LLEGAR_MAX] veces seguidas, la última hace menos de [SIN_VIAJE_MS] (v1.305): el
     * piloto de misiones no los pide mientras tanto ([PilotoDeMisiones.mapasSinViaje]). Pasado ese rato se vuelven a probar una vez.
     */
    fun mapasSinViaje(): Set<String> {
        val t = ahora
        return viajesSinLlegar.filterValues { (n, ultimo) -> n >= VIAJES_SIN_LLEGAR_MAX && t - ultimo < SIN_VIAJE_MS }.keys.toSet()
    }

    /**
     * Los que no llegan seguidos al mismo mapa (v1.305): al [VIAJES_SIN_LLEGAR_MAX] se deja de pedir un rato (true). Antes el piloto lo pedía
     * cada 90 s para siempre (un mapa que no abría para su nivel) y el bot quedaba apagado en la ciudad.
     */
    private fun contarViajeSinLlegar(d: String): Boolean {
        val n = (viajesSinLlegar[d]?.first ?: 0) + 1
        viajesSinLlegar[d] = n to ahora
        if (n == VIAJES_SIN_LLEGAR_MAX)
            linea("El viaje a $d no llegó $n veces seguidas: no lo pido más por ${SIN_VIAJE_MS / 60_000} min (el piloto sigue con otra cosa o el autopiloto elige el mapa).")
        return n >= VIAJES_SIN_LLEGAR_MAX
    }
    private var encenderTrasGuardar = false
    private var ultimoPedidoDeEstado = 0L
    private val pedidos = HashMap<Int, String>()
    private var mapasDelCatalogo = 0
    private var ultimoPedidoDeCatalogo = 0L
    private var ultimoPedidoDeMisiones = 0L

    // Seguir una build
    private var build: Build? = null

    // ── Las builds de puntos del juego (v1.244): el espacio de pelea del apoyo puro ──────────────────
    /** El último retrato de las builds de puntos (los 5 espacios y cuál está en uso); null hasta que llegue en esta conexión. */
    @Volatile var vagas: VagasDeAtributos.Retrato? = null
        private set
    private var vagasEn = 0L
    private var vagasPedidasEn = 0L
    /** Pedidos del retrato sin respuesta en esta conexión: con 3, el juego no lo manda y los puntos se reparten como siempre. */
    private var vagasSinRespuesta = 0
    /**
     * El espacio que la app quiere ahora ([VagasDeAtributos.APOYO] o [VagasDeAtributos.PELEA], de [VagaDePelea.quiere]; lo pone cada
     * segundo); null = la app no toca los espacios de este personaje.
     */
    @Volatile var vagaQueQuiero: Int? = null
    /** Por qué lo quiere (para la bitácora). */
    @Volatile var porQueLaVaga: String = ""
    /** La build de los puntos en el espacio de pelea (la pone la app junto con [vagaQueQuiero]). */
    @Volatile var buildDePelea: Build? = null
    private var vagaActiva: MandadoDeVaga? = null
    private var vagaAtendida: MandadoDeVaga? = null
    private var vagaFallidaHasta = 0L
    private var vagaFallos = 0
    private var avisoDeVaga = ""
    /**
     * La sesión la pasó al espacio de pelea: si después la app deja de manejar sus espacios ([vagaQueQuiero] null, por ejemplo porque su
     * papel cambió), vuelve al de apoyo, donde están sus puntos de siempre. Si no, se quedaba en el 2 y la build de siempre le ponía INT ahí.
     */
    private var vagaPuestaPorMi = false
    /** Desde cuándo está en el espacio de pelea sin que la app pida ninguno ([vagaQueQuiero] null y no lo puso esta sesión); -1 si no (v1.246). */
    private var sinEspacioPedidoDesde = -1L
    private var atributos: Atributos? = null
    /** Lo que lleva el personaje; se rehace al entrar a cada servidor de mapa. */
    val mochila = Mochila()
    /** Lo visible en el mapa (NPC sobre todo) y dónde está el personaje: para ir a una tienda. */
    private val entidades = HashMap<Long, Entidad>()
    private var posicion: Pair<Int, Int>? = null
    private var posicionPaseEn = -1L
    val posicionPase: Pair<Int, Int>? get() = posicion?.takeIf { posicionPaseEn >= 0 && ahora - posicionPaseEn in 0..15_000 }
    private var zeny = 0L
    /** El peso que lleva y el máximo, como los cuenta el servidor (v1.211: el correo no se retira con el 70 % o más). */
    private var pesoActual = 0L
    private var pesoMaximo = 0L
    private var mandado: MandadoDeTienda? = null
    private val rarosEnTienda = HashSet<Int>()
    private var redConfiableDesde = 0L
    private val desconocidosAnotados = HashSet<Int>()
    private val desconocidosRecientes = ArrayDeque<Long>()
    private var ultimaReconexionPorProtocolo = Long.MIN_VALUE / 2
    val protocoloEstable: Boolean get() = paso == Paso.CAZANDO && conectada && redConfiableDesde > 0 && ahora-redConfiableDesde >= 60_000
    private val extensionAnotada = HashSet<Int>()
    /** Paquetes que ya no se pudieron leer en esta conexión (faltaban bytes): se anotan y frenan la red confiable una sola vez. */
    private val faltanAnotados = HashSet<Int>()
    private var refinoActivo: MandadoDeRefino? = null
    private var purificacionActiva: MandadoDePurificacion? = null
    /** El viaje a la forja en curso (v1.383): encadena la Kafra, purificar y refinar pieza tras pieza sin volver al mapa entre una cosa y otra. */
    private var viajeALaForja: ViajeALaForja? = null
    /** Lo que hace ahora en ese viaje: el [MandadoDeRefino] de una pieza o la [MandadoDePurificacion]; null = va por la Kafra. */
    private var paradaDeForja: Any? = null
    /** El último que terminó, hasta que la app lo tome ([tomarViajeALaForja]). */
    private var viajeTerminado: ViajeALaForja? = null
    /** La visita al armazém de la Kafra (v1.207). */
    private var armazemActivo: MandadoDeArmazem? = null
    /** Lo que hay en el armazém de la cuenta, como se vio la última vez que se abrió en esta conexión (v1.207). */
    val armazem = Armazem()
    /** El medidor del grupo del juego (v1.208): daño, recibido, cura, abates y muertes de cada uno en la sesión de caza. */
    val medidor = EstadoDelMedidor()
    private var medidorPedidoEn = 0L
    /** El correo del juego (v1.211): cuándo retirar lo que espera ahí (cupones, kit, minerales de la Kafra, lo que no cupo). */
    private val buzon = Buzon()
    /** La Presença del mes, en los meses con evento (v1.211). */
    private val presencia = Presencia()
    /** Las misiones y baúles de los eventos con fecha (v1.211). */
    private val eventosDelJuego = RecogidaDeEventos()
    /** La Navidad Perdida de Lutie (v1.286): reclamar las Campanas y canjearlas por la Colección. */
    private val navidad = CampanasDeLutie()
    /** Lo último del correo, de la Presença y de los eventos, en palabras (para el diagnóstico). */
    val recogidas: List<String> get() = listOfNotNull(buzon.ultimo?.let { "Correo: $it" }, presencia.ultimo, eventosDelJuego.ultimo, navidad.ultimo)
    /** Cuándo se pidió por última vez recoger los premios del pase (v1.211), si ya contestó y cuánto esperar para el siguiente. */
    private var paseRecogidoEn = Long.MIN_VALUE / 2
    private var paseContestado = true
    private var paseEspera = 10 * 60_000L

    /** La Culinária de este personaje (v1.209; la pone la app): qué atributos come y cocina, y las recetas; null = apagada. */
    @Volatile var culinaria: Culinaria.Config? = null
    /**
     * La salida a farmear el equipo está en su mapa y este personaje pega (v1.232; lo pone el servicio): usa lo que tenga para subir el
     * botín, uno a la vez ([BonoDeDrop]).
     */
    @Volatile var quiereBonoDeDrop = false
    /** Por qué no lo usa ahora ([BonoDeDrop.freno]; lo pone el servicio, v1.353); null = lo usa. */
    @Volatile var frenoDelBono: String? = null
    /** Lo suyo se dejó o espera: no usa ninguno hasta que el servicio lo vuelva a decidir. */
    fun sinBonoDeDrop() { quiereBonoDeDrop = false; frenoDelBono = null }
    /** Cómo está su bono de botín, para el informe (v1.353; [BonoDeDrop.texto]). */
    @Volatile var textoDelBono = ""
        private set
    private var textoDelBonoEn = 0L
    private val bonoDeDrop = BonoDeDrop.Uso()
    /** El objeto que puso el bono de botín de ahora y los que el juego no dejó usar hace poco (v1.352, para planear la salida). */
    val bonoDeDropPuesto: Int? get() = bonoDeDrop.puesto
    fun bonosDeDropPausados(ahora: Long): Set<Int> = bonoDeDrop.pausados(ahora)
    /** Las pociones de velocidad de ataque que le convienen en su mapa (v1.341; las elige el servicio, [PocionesDeVelocidad]); null = ninguna. */
    @Volatile var velocidad: PocionesDeVelocidad.Eleccion? = null
    private val pocionVelocidad = PocionesDeVelocidad.Uso()
    /** Lo que el juego dice de las que lleva (v1.345): si a este personaje le sirven. */
    private val velocidadSegunElJuego = PocionesDeVelocidad.SegunElJuego()
    /** Las que el juego dijo que no le sirven (su clase no las usa o no le alcanza el nivel): no se compran ni se toman. */
    val velocidadQueNoSirve: Set<Int> get() = velocidadSegunElJuego.noSirven(claseActual, nivelBase)
    /** ¿El juego dijo que [id] le sirve? null = todavía no la vio en su mochila. */
    fun velocidadSirve(id: Int): Boolean? = velocidadSegunElJuego.sirve(id, claseActual)
    /** Los Fragmentos de Catalizador de Runa (v1.291): cada 20, 1 Catalizador. */
    private val fragmentos = FragmentosDeCatalizador.Cambio()
    /**
     * El nombre del mapa que más EXP le da, mientras caza ahí con el autopiloto (v1.264; lo pone el servicio); null = no está ahí. Ahí (y
     * adentro de la Plaza de EXP, que lo sabe la sesión) usa sus objetos de EXP ([BonoDeExp]).
     */
    @Volatile var mapaDeMasExp: String? = null
    private val bonoExp = BonoDeExp.Uso()
    /** «EXP base siguiente» y «EXP de clase siguiente» del servidor (0 = en el tope: el bono no sumaría nada); null = no llegó. */
    @Volatile var expBaseSiguiente: Long? = null
        private set
    @Volatile var expClaseSiguiente: Long? = null
        private set
    /** La EXP de base todavía sube (no está en el nivel tope). */
    val expBaseSirve: Boolean get() = BonoDeExp.baseSirve(expBaseSiguiente, nivelBase)
    /** La EXP de clase todavía sube (no está en el nivel de clase máximo, esperando el cambio de clase). Sin el dato, no. */
    val expClaseSirve: Boolean get() = BonoDeExp.claseSirve(expClaseSiguiente)
    /** Lo que comió y cocinó en esta sesión (v1.209, para el panel). */
    val cocina = EstadoDeCocina()

    /** Lo que el medidor del juego dice de este personaje (su línea, por su `personagemId` en el grupo o su id); null si no hay. */
    fun miMedida(): Medidor.Linea? {
        val id = estadoGrupo?.miembros?.firstOrNull { it.yo }?.personajeId?.takeIf { it > 0 } ?: gid
        return medidor.linea(id) ?: medidor.todas().singleOrNull()?.takeIf { estadoGrupo?.enGrupo != true }
    }
    /** Los últimos intentos de refino de este personaje (v1.185, para el diagnóstico). */
    val historialForja = HistorialDeForja()

    val enMandado: Boolean get() = mandado?.terminado == false || refinoActivo?.terminado == false || purificacionActiva?.terminado == false ||
        pracaActiva?.terminado == false || claseActiva?.terminado == false || encajeActivo?.terminado == false || armazemActivo?.terminado == false ||
        torreActiva?.terminado == false || vagaActiva?.terminado == false || monedaActiva?.terminado == false

    // ── Cartas de la build (v1.185) ─────────────────────────────────────────────────────────────
    /** Encajar solas las cartas de la build en la pieza que lleva (la app lo ata a la progresión de equipo, que se cambia en vivo). */
    @Volatile var encajarCartas: () -> Boolean = { true }
    /**
     * Si ahora puede encajar sola, aparte de [encajarCartas]. La app lo ataba al modo «Automático» (v1.200); desde la v1.204 no lo usa: encajar
     * va solo con el interruptor del equipo, con cualquier modo. Ninguno de los dos decide qué cartas se registran en el álbum (v1.382): las de la
     * build, nunca.
     */
    @Volatile var encajarSolo: () -> Boolean = { true }
    /** Los datos del juego (los encajes de cada pieza y los nombres); los pone la app. Sin ellos no se encaja. */
    @Volatile var datosDelJuego: DatosDelJuego? = null
    /** Las cartas que le convienen a su arma según el motor (v1.342; las calcula el servicio, [CartasDeArma]); null = todavía ninguna. */
    @Volatile var cartasDeArma: CartasDeArma.Eleccion? = null
    /** ¿La carta del arma la elige el motor? (v1.342: con «Lo que rinda más»). Si no, las que nombra la build. */
    @Volatile var armaConMotor: () -> Boolean = { false }
    /** ¿Le van a cambiar el arma? (v1.382: el plan del Director.) Entretanto no se encaja la de la build en la que lleva: encajada no sale sola. */
    @Volatile var armaPorCambiar: () -> Boolean = { false }

    /**
     * Lo elegido para el arma puesta y si todavía falta (recién conectado, o con esa arma guardada por ahora): entretanto no se encaja nada en ella ni
     * se registra una carta de arma en el álbum, que no se deshace. Sin ninguna que sirva, las de la build.
     */
    private fun elegidaParaElArma(bolsa: List<EnMochila>, datos: DatosDelJuego?): Pair<CartasDeArma.Eleccion?, Boolean> {
        if (datos == null || !armaConMotor()) return null to false
        val e = cartasDeArma
        if (CartasDeArma.vigente(e, bolsa) != null) return e?.takeIf { it.sirven.isNotEmpty() } to false
        return null to CartasDeArma.tiene(build, nivelBase, bolsa, datos)
    }

    /**
     * Las cartas que son para su equipo, y cuántas: ninguna se registra en el álbum, que las gasta (v1.382; Angel: «si la carta que llega es de
     * su build que no la registre, que la use en el equipamiento»). Las que pide su build desde su nivel ([Encaje.reservadas]), aunque todavía no
     * tenga dónde ponerlas y con el interruptor del equipo apagado; y, con él, las que el motor elige para su arma ([CartasDeArma.reservadas]:
     * todas las de arma, mientras no haya elegido).
     */
    private fun cartasParaSuEquipo(bolsa: List<EnMochila>): Map<Int, Int> {
        val datos = datosDelJuego
        val guarda = Encaje.reservadas(build, nivelBase, bolsa, datos).toMutableMap()
        if (!encajarCartas()) return guarda
        val (deArma, calculando) = elegidaParaElArma(bolsa, datos)
        CartasDeArma.reservadas(deArma, bolsa).forEach { (id, n) -> guarda[id] = maxOf(guarda[id] ?: 0, n) }
        if (calculando) datos?.cartasDeArma?.forEach { guarda[it] = Int.MAX_VALUE }
        return guarda
    }

    /** Lo ya dicho de cada carta de su build que espera («carta:motivo»): una vez por conexión. */
    private val cartasQueEsperan = HashSet<String>()

    /**
     * Dice por qué una carta de su build que tiene suelta todavía no va en una pieza ([Encaje.porQueEspera]; v1.382): no se registra en el
     * álbum y, sin esto, parece olvidada. [cambios]: las ranuras que la guía va a cambiar; [deArma]: lo que el motor eligió para su arma.
     */
    private fun avisarCartasQueEsperan(bolsa: List<EnMochila>, datos: DatosDelJuego, clase: String?, deArma: CartasDeArma.Eleccion?, cambios: () -> Long) {
        val b = build ?: return
        val suyas = Encaje.reservadas(b, nivelBase, bolsa, datos).keys
        val sueltas = bolsa.filter { !it.equipado && it.cantidad > 0 && it.itemId in suyas }.map { it.itemId }.distinct()
        if (sueltas.isEmpty()) return
        val vale = EquipoDeBuild.valorDeCartas(b, nivelBase, clase, datos)
        for (c in sueltas) {
            val porque = Encaje.porQueEspera(b, nivelBase, c, bolsa, datos, vale) { r -> cambios() and r.mascara.toLong() != 0L }
                // La del arma la elige el motor (v1.342): la que nombra la build puede no ser la suya.
                ?: deArma?.takeIf { c in datos.cartasDeArma && c !in it.cartas }?.let { "para su arma, el motor prefiere ${it.texto(datos)}" } ?: continue
            if (cartasQueEsperan.add("$c:$porque")) linea("Cartas: ${nombreDeCarta(c)} es de su build, no la registro en el Álbum de Cartas; $porque.")
        }
    }
    private var encajeActivo: MandadoDeCarta? = null
    /** El último encaje terminado: su confirmación puede llegar tarde y también se toma. */
    private var encajeAnterior: MandadoDeCarta? = null
    private var cartasRevisadasEn = 0L
    /** (carta:índice de la pieza) → hasta cuándo no se reintenta tras un fallo. */
    private val encajesFallidos = HashMap<String, Long>()

    /**
     * Cada 15 s cazando, sin otro mandado: la carta de la build que le toca a una pieza puesta con encaje libre ([Encaje.siguiente]). Tras un
     * fallo, esa carta en esa pieza espera 2 h.
     */
    private fun revisarCartas() {
        if (ahora - cartasRevisadasEn < 15_000) return
        cartasRevisadasEn = ahora
        encajeActivo?.takeIf { it.terminado }?.let { e ->
            // Un corte (conexión o muerte) no es un rechazo: se reintenta en 10 min, no en 2 h (v1.200).
            if (!e.encajada) encajesFallidos["${e.plan.carta}:${e.plan.pieza.indice}"] = ahora + (if (e.cortado) 10 * 60_000L else 2 * 3_600_000L)
            encajeAnterior = e; encajeActivo = null
        }
        val datos = datosDelJuego ?: return
        if (!encajarCartas() || !encajarSolo() || encajeActivo != null || enMandado || muerto || viajando || configuracionPendiente) return
        // Con el HP bajo no se quita una pieza (v1.200: un tanque sin escudo podía morir justo ahí).
        if (hpMax > 0 && hp >= 0 && hp * 100 < hpMax * 70) return
        // Con la guía de la build (v1.224): también en una alternativa que la guía deja puesta, con su clase, su zeny y la reserva más baja
        // que usa la app (así ve todo lo que la guía podría preparar para cambiarla: con la duda, no se encaja).
        val bolsa = mochila.todo()
        fun fallo(carta: Int, pieza: Int) = (encajesFallidos["$carta:$pieza"] ?: 0L) > ahora
        // La del arma la elige el motor (v1.342): la que nombra la build no se encaja en ella.
        val (deArma, calculando) = elegidaParaElArma(bolsa, datos)
        val armaPuesta = if (deArma != null || calculando) bolsa.firstOrNull { it.equipado && it.puesto.toInt() and 2 != 0 }?.indice else null
        // Con la clase que tiene de verdad (v1.346): la guía se revisa igual que al ponerse lo de la mochila (lo de trascendidas).
        val clase = DirectorDeEquipo.claseDe(claseActual)
        val reserva = DirectorDeEquipo.reservaReal(zeny, 0)
        val conMotor = CartasDeArma.siguiente(deArma, build, nivelBase, bolsa, datos, clase, zeny, reserva, DirectorDeEquipo.forjaAutomaticaValidada, ::fallo)
        val plan = conMotor ?: Encaje.siguiente(build, nivelBase, bolsa, datos, clase, zeny, reserva, DirectorDeEquipo.forjaAutomaticaValidada, armaPorCambiar()) { carta, pieza ->
            pieza == armaPuesta || fallo(carta, pieza) }
        if (plan == null) {
            val cambios by lazy { build?.let { Encaje.porCambiar(it, nivelBase, clase, bolsa, datos, zeny, reserva, DirectorDeEquipo.forjaAutomaticaValidada) } ?: 0L }
            avisarCartasQueEsperan(bolsa, datos, clase, deArma) { cambios }
            return
        }
        linea("Cartas: encajo ${plan.texto} (${if (conMotor != null) "el arma ya no cambia" else "la build la pide y la guía se queda con esa pieza"}; encajada no sale sola).")
        encajeActivo = MandadoDeCarta(plan).also { it.tic(manos) }
    }

    // ── Cambio de clase ──────────────────────────────────────────────────────────────────────────

    /** El número de clase del juego (job) ahora: el de la ficha al entrar y el que manda el servidor al cambiar. */
    @Volatile var claseActual = -1
        private set
    /** El nivel de clase ahora (PAR 55). */
    @Volatile var nivelClase = 0
        private set
    /** El último aviso «Você já pode evoluir de classe» (ZC 4078): a qué clases y con qué Mestre. */
    @Volatile var destinosDeClase: List<DestinoDeClase> = emptyList()
        private set
    /** La visita al Mestre en curso (o la última). */
    @Volatile var claseActiva: MandadoDeClase? = null
        private set
    /** Cuándo falló la última visita al Mestre y cuántas van seguidas (para no insistir). */
    @Volatile var claseFalloEn = 0L
        private set
    @Volatile var claseFallos = 0
        private set

    /**
     * El cambio de clase que espera (la app lo pone mientras hace la prueba o va con el Mestre): si el servidor abre solo el diálogo
     * de un NPC (al entregar la prueba lleva al Mestre), la visita lo toma y lo contesta. [claseOtras]: las otras clases posibles.
     */
    @Volatile var claseEsperada: PasoDeClase.IrAlMestre? = null
    @Volatile var claseOtras: List<String> = emptyList()

    /** La última visita al Mestre ya contada en [claseFallos]. */
    private var claseContada: MandadoDeClase? = null

    /**
     * Cuenta cómo terminó la visita al Mestre, termine donde termine: antes solo se contaba si terminaba dentro de su tic, y
     * la que terminaba al leer el menú o un diálogo (un paquete) no sumaba un fallo: sin espera, la app volvía a ir cada 30 s.
     */
    private fun contarVisitaDeClase() {
        val c = claseActiva?.takeIf { it.terminado && it !== claseContada } ?: return
        claseContada = c
        // La que cortó la conexión no cuenta como fallida (ver [MandadoDeClase.interrumpir]).
        if (c.exito) claseFallos = 0 else if (!c.interrumpida) { claseFalloEn = ahora; claseFallos++ }
    }

    /**
     * El último lugar de caza donde estuvo (con su canal). Tras entregar la prueba, el servidor la lleva con el Mestre (una ciudad
     * sin bot): la vuelta del cambio de clase va aquí, no a esa ciudad.
     */
    private var ultimoLugarDeCaza = ""

    /** Adónde vuelve tras el Mestre: aquí si es un mapa de caza; si no, el último donde cazó. */
    private fun regresoDeClase(): String =
        if (esMapaDeCaza?.invoke(mapaSinExtension()) == false) ultimoLugarDeCaza.ifBlank { mapaParaVolver } else mapaParaVolver

    /** Un diálogo de NPC llegó sin mandado propio y se espera un cambio de clase: la visita al Mestre lo toma. */
    private fun dialogoSinPedir(gid: Long) {
        if (claseActiva?.terminado == false) { claseActiva?.adoptar(manos, gid); return }
        contarVisitaDeClase()
        val ir = claseEsperada ?: return
        if (paso != Paso.CAZANDO || mandado?.terminado == false || refinoActivo?.terminado == false || purificacionActiva?.terminado == false ||
            pracaActiva?.terminado == false || armazemActivo?.terminado == false || monedaActiva?.terminado == false) return
        // Solo el Mestre: en su mapa, o un NPC con su nombre (otro diálogo que abra el servidor no se contesta).
        val aqui = mapaSinExtension()
        val nombres = listOfNotNull(ir.nombreMestre) + (ir.mestre?.nombres ?: emptyList())
        val npc = manos.entidades().firstOrNull { it.gid == gid }
        val esElMestre = PlanDeClase.igual(aqui, ir.mapa.substringBefore('@')) || PlanDeClase.igual(aqui, ir.mestre?.mapa) ||
            (npc != null && nombres.any { PlanDeClase.igual(it, npc.nombre) })
        if (!esElMestre) return
        claseActiva = MandadoDeClase(ir.destino, ir.nombre, ir.mestre, ir.nombreMestre, ir.mapa, ir.viagem, regresoDeClase(), claseOtras)
        claseActiva?.adoptar(manos, gid)
        contarVisitaDeClase()
    }

    /** El nivel base ahora (PAR 11 o la ficha). */
    val nivelBaseActual: Int get() = nivelBase
    /** El Marco de Classe del servidor (la troca y sus pruebas); null si no llegó. */
    fun marcoDeClase(): MarcoDeClase? = misionesV2.marco()

    /**
     * Se baja del Peco Peco (v1.200): el mismo pedido que el botón «Desmontar» del juego (CZ_REQ_CARTOFF, 0x012a). Con Peco ese pedido
     * solo desmonta (el carro se quita únicamente sin montura): lo usa el renacimiento cuando el servidor pide bajarse.
     */
    fun desmontar() { if (paso == Paso.CAZANDO) enviar(Escritor(2).u16(0x012a).bytes()) }

    // ── El Peco Peco (v1.279) ───────────────────────────────────────────────────────────────────

    /** Lo pone la app: las habilidades que lanza su bot (de su config). Blandir Lanza solo sale montado ([Montura.porQue]). */
    @Volatile var habilidadesDelBot: Set<Int> = emptySet()
    /** Lo pone la app: va a renacer (el juego pide bajarse del Peco Peco antes); mientras tanto no se sube. */
    @Volatile var noMontar = false
    /** Lo pone la app: el interruptor «Subirse al Peco Peco» de Ajustes › Lo que hace solo (encendido de entrada). */
    @Volatile var montarSolo = true
    /** Montado en el Peco Peco: el ícono de estado «Riding» (27) o el bit de la montura en el estado del personaje (ZC_STATE_CHANGE). */
    internal val montado: Boolean get() = Maestrias.EFST_MONTADO in estadosActivos
    private var montarPedidoEn = 0L
    private var montarIntentos = 0

    /**
     * Se sube al Peco Peco si sabe Montar Peco Peco y le conviene ([Montura.porQue]), con el mismo pedido que el botón «Montar» de la
     * mochila del juego (`CZ_RAGIDLE_MONTAR_PECO`, gratis). Como la Cocina: con el bot cazando y la conexión estable, fuera de mandados
     * (la praça, la Torre, el Maestro, la tienda…). Si no sube, lo pide otra vez a los 10, 20, 40 y luego cada 60 min.
     */
    private fun ticMontura() {
        if (!montarSolo || !protocoloEstable || botLigado != true || pausadoPorTi || enMandado || muerto || viajando || noMontar) return
        if (montado) { montarIntentos = 0; return }
        val porQue = Montura.porQue(nivelesHab, habilidadesDelBot) ?: return
        if (montarIntentos > 0 && ahora - montarPedidoEn < Montura.espera(montarIntentos)) return
        enviar(Montura.pedido())
        linea(if (montarIntentos == 0) "Peco Peco: me subo ($porQue)." else "Peco Peco: lo pido otra vez (la vez anterior no subí; quizá el juego no dejaba).")
        montarPedidoEn = ahora; montarIntentos++
    }

    // ── Praças (EXP y Zeny) ──────────────────────────────────────────────────────────────────────

    /** La visita a una praça en curso (o la última, para la pantalla). */
    var pracaActiva: MandadoDePraca? = null
        private set
    /** Las praças según el último catálogo (tiempo de hoy y si se puede entrar); null si el servidor no las mandó. */
    @Volatile var pracas: List<Praca>? = null
        private set
    /** Las últimas que llegaron (no se borran al terminar una visita): para el turno de la fila, que no espera al catálogo. */
    private var pracasConocidas: List<Praca>? = null
    /** Cuándo llegó [pracas] (el tiempo que queda es de ese momento). */
    var pracasEn = 0L
        private set
    /** En la fila de la Praça de EXP: el piso y el lugar (null = no está en fila). */
    @Volatile var filaDePraca: Pair<Int, Int>? = null
        private set
    private var pracaAtendida: MandadoDePraca? = null
    /**
     * Le tocó en la fila de la Praça de EXP: el piso y hasta cuándo le guardan el lugar. La app revisa si puede ir (sus
     * reglas, con la config de ahora) y entra con [irAPracaConTurno], reintentando cada segundo mientras esté ocupada.
     */
    @Volatile var turnoDePraca: Pair<Int, Long>? = null
        private set

    /**
     * Va a [p] (con el botón «Viajar» de la pestaña Praças, como el jugador) y caza adentro hasta que el servidor termine su
     * tiempo de hoy; después vuelve a cazar aquí. [mortosVivos]: la variante con mortos-vivos (línea del Acólito);
     * [configAdentro]: la config para adentro; [configAlVolver]: la de ahora, para volver con ella. Nunca con una vuelta a
     * cazar pendiente ni fuera de un mapa de caza (al salir volvería a la ciudad y se quedaría ahí). [conBoleto] (v1.334): se acabó el
     * tiempo de hoy y entra con un boleto que ya tiene ([Praca.conBoleto]); sin él, la Guardiana no la deja pasar y la visita no gasta nada.
     */
    fun irAPraca(p: Praca, mortosVivos: Boolean = false, configAdentro: org.json.JSONObject? = null, configAlVolver: org.json.JSONObject? = null,
                 aunqueNoEsteLibre: Boolean = false, romano: String? = null, conTurno: Boolean = false, vagaAdentro: Int? = null,
                 conBoleto: Boolean = false): Boolean {
        // Con turno de la fila (dura 1 min) basta estar conectada: la red «asentada» pide 60 s y el lugar se perdía.
        if (paso != Paso.CAZANDO || !(protocoloEstable || (conTurno && conectada)) || enMandado || muerto || viajando || configuracionPendiente || pruebaCanalPase) return false
        if (regresoPendiente != null || esMapaDeCaza?.invoke(mapaSinExtension()) == false || pausadoPorTi) return false
        if (conBoleto && !p.conBoleto) return false
        if (!p.libre && !aunqueNoEsteLibre && !conBoleto) return false
        val regreso = mapaParaVolver.ifBlank { return false }
        // Con otro espacio de las builds de puntos para adentro (v1.244: el de pelea del apoyo puro, que adentro caza sola): primero cambia,
        // con el bot ya apagado, y entra apenas el juego lo confirme. Si ahora no se puede cambiar, no entra (la app lo vuelve a intentar).
        if (vagaAdentro != null && vagas?.activa != vagaAdentro) {
            val r = vagas ?: return false
            if (!VagaDePelea.puedeManejar(r) || ahora < vagaFallidaHasta || esperaDeVaga() > 0) return false
            vagaActiva = MandadoDeVaga(vagaAdentro, regreso, "para entrar a la ${p.nombre} con los atributos de pelea") {
                irAPraca(p, mortosVivos, configAdentro, configAlVolver, aunqueNoEsteLibre, romano, conTurno, conBoleto = conBoleto)
            }.also { it.tic(manos, botLigado) }
            return true
        }
        pracaActiva = MandadoDePraca(p, regreso, mortosVivos, configAdentro, configAlVolver, romano, conBoleto)
        pracaActiva?.tic(manos, botLigado, pausadoPorTi)
        return true
    }

    /** La visita a la Sala de MVP con una Moneda de MVP (v1.335); la última, mientras no empiece otra. */
    var monedaActiva: MandadoDeMoneda? = null
        private set

    /**
     * A dónde vuelve si está en una visita a solas (su plaza o la Sala de MVP, v1.335): el grupo no entra y sigue cazando allí. null si no
     * está en una.
     */
    val regresoDeLaVisita: String? get() = pracaActiva?.takeIf { !it.terminado }?.regreso ?: monedaActiva?.takeIf { !it.terminado }?.regreso

    /** La config con la que vuelve de esa visita (adentro la suya no tiene tus ignorados); null si no está en una o no se la cambió. */
    val configAlVolverDeLaVisita: org.json.JSONObject? get() =
        pracaActiva?.takeIf { !it.terminado }?.configAlVolver ?: monedaActiva?.takeIf { !it.terminado }?.configAlVolver

    /**
     * Usa una Moneda de MVP (v1.335, [MandadoDeMoneda]): va a Prontera, la usa, elige en su menú el MVP que [juzgar] da por más fácil (si
     * ninguno sirve cancela y la moneda queda), pelea adentro con [configAdentro] y vuelve a cazar aquí con [configAlVolver]. Como la plaza:
     * nunca con una vuelta a cazar pendiente ni fuera de un mapa de caza. false si ahora no puede o no tiene moneda.
     */
    fun irALaSalaDeMvp(datos: DatosDelJuego, juzgar: (MonstruoInfo) -> SalaDeMvp.Juicio, configAdentro: org.json.JSONObject? = null,
                       configAlVolver: org.json.JSONObject? = null): Boolean {
        val aid = login?.aid ?: return false
        if (paso != Paso.CAZANDO || !protocoloEstable || enMandado || muerto || viajando || configuracionPendiente || pruebaCanalPase) return false
        if (regresoPendiente != null || esMapaDeCaza?.invoke(mapaSinExtension()) == false || pausadoPorTi || turnoDePraca != null) return false
        if (mochila.cantidad(Praca.MONEDA_DE_MVP) <= 0) return false
        val regreso = mapaParaVolver.ifBlank { return false }
        monedaActiva = MandadoDeMoneda(regreso, aid, datos, juzgar, configAdentro, configAlVolver)
        monedaActiva?.tic(manos, botLigado, pausadoPorTi)
        return true
    }

    /**
     * Entra con el turno de la fila (la app ya revisó que puede ir). La praça es la de EXP del último catálogo, con el piso
     * del turno; si ese catálogo dice que se acabó su tiempo, no va y suelta el lugar, salvo que tenga un boleto y la app deje usarlo
     * ([conBoleto], v1.334: la fila a la que entró con boleto).
     */
    fun irAPracaConTurno(mortosVivos: Boolean = false, configAdentro: org.json.JSONObject? = null, configAlVolver: org.json.JSONObject? = null,
                         vagaAdentro: Int? = null, conBoleto: Boolean = false): Boolean {
        val (faixa, hasta) = turnoDePraca ?: return false
        if (ahora > hasta) return false
        // Al terminar una visita se borra [pracas] hasta que llegue el catálogo nuevo; el turno no lo espera (dura 1 min).
        val p = (pracas ?: pracasConocidas)?.firstOrNull { it.id == "exp" } ?: return false
        val boleto = conBoleto && p.conBoleto
        if (p.motivo in SIN_TIEMPO_DE_PRACA && !boleto) {
            linea("Plaza de EXP: me tocó en la fila, pero ${Praca.motivoTexto(p.motivo)}: no entro y suelto el lugar.")
            salirDeLaFilaDePraca(); return false
        }
        if (!irAPraca(p, mortosVivos, configAdentro, configAlVolver, aunqueNoEsteLibre = true, romano = MandadoDePraca.romano(faixa), conTurno = true,
                vagaAdentro = vagaAdentro, conBoleto = boleto)) return false
        turnoDePraca = null
        return true
    }

    /**
     * Adentro de la Praça de EXP, en grupo, quedó [PracaDeExpEnGrupo.DIFERENCIA] o más arriba del de menor nivel (v1.244): sale y vuelve a
     * cazar con el grupo; lo que le queda de hoy lo usa cuando el de abajo lo alcance. true si salió.
     */
    fun salirDePracaPorElGrupo(motivo: String): Boolean {
        val v = pracaActiva?.takeIf { it.fase == MandadoDePraca.Fase.DENTRO && it.praca.id == "exp" } ?: return false
        v.porElGrupo(manos, motivo)
        return true
    }

    /** Adentro de una praça sin munición: sale a comprar (el tiempo de hoy solo corre adentro). true si estaba adentro. */
    fun salirDePracaSinMunicion(): Boolean {
        val v = pracaActiva?.takeIf { it.fase == MandadoDePraca.Fase.DENTRO } ?: return false
        v.sinMunicion(manos)
        return true
    }

    /**
     * En la fila de la Praça de EXP el servidor la puede meter solo cuando abre una vaga: un cambio a un mapa que no es de
     * caza sin que la app lo pidiera (ni muerta, ni viajando, ni en un mandado) es la praça; la visita de la fila sigue como
     * adentro. Va antes de [llegue] (que limpia el viaje pedido).
     */
    private fun entradaSolaDesdeLaFila() {
        val v = pracaActiva ?: return
        if (v.fase != MandadoDePraca.Fase.FILA || (filaDePraca == null && turnoDePraca == null)) return
        if (muerto || viajando || mandado?.terminado == false || refinoActivo?.terminado == false || purificacionActiva?.terminado == false ||
            armazemActivo?.terminado == false) return
        val m = mapaSinExtension()
        // Ni de caza ni una ciudad (si el servidor la manda a la ciudad estando en fila, no es la praça).
        if (esMapaDeCaza?.invoke(m) != false || Lugar.base(m) in Praca.CIUDADES) return
        filaDePraca = null; turnoDePraca = null
        // La misma visita vuelve a estar en curso: al salir hay que volver a pedir las praças. Antes ya contaba como atendida
        // (la fila cuenta como terminada) y no se pedían: quedaba la lista de antes de entrar, con el tiempo de hoy «libre».
        pracaAtendida = null
        v.entroDesdeLaFila(manos, m)
    }

    /** Cuándo llegó el último aviso de la fila (4124): si en 90 min no llega ninguno, la fila se da por terminada. */
    private var filaActualizadaEn = 0L

    /** Sale de la fila de la Praça de EXP (CZ 4125), p. ej. si apagaste las praças o el bot. */
    fun salirDeLaFilaDePraca() {
        if (filaDePraca == null && turnoDePraca == null) return
        if (conectada) enviar(Armar.czSalirDeLaFilaDePraca())
        linea("Plaza de EXP: salgo de la fila.")
        filaDePraca = null; turnoDePraca = null
    }

    /** Cómo están sus praças, en una línea (se arma en el hilo de la sesión; la pantalla lee [resumenDePracas]). */
    fun resumenPracas(): String = ResumenDePracas.texto(pracas, pracaActiva, filaDePraca, ahora, mochila.cantidad(Praca.MONEDA_DE_MVP))
    @Volatile var resumenDePracas: String = ""
        private set
    /** Lo de los MVP (v1.334: la Plaza de MVP con los jefes de la semana, sus boletos y sus Monedas de MVP), para el diagnóstico. */
    @Volatile var resumenDeMvp: String = ""
        private set

    /** ZC_RAGIDLE_FILA_DA_PRACA (4124): la fila de la Praça de EXP (lugar, tu turno o fuera). */
    private fun recibirFilaDePraca(t: String) {
        val o = try { org.json.JSONObject(t) } catch (e: Exception) { return }
        if (o.optInt("v") != 1) return
        if (o.optBoolean("fora")) { if (filaDePraca != null || turnoDePraca != null) linea("Plaza de EXP: salí de la fila."); filaDePraca = null; turnoDePraca = null; return }
        if (o.optString("praca") != "exp") return
        val faixa = o.optInt("faixa")
        if (o.optBoolean("vez")) {
            val prazo = o.optLong("prazoMs").takeIf { it > 0 } ?: 60_000L
            filaDePraca = null
            if (turnoDePraca == null) linea("Plaza de EXP: ¡me tocó en la fila! Tengo ${prazo / 1000} s para hablar con la Guardiana.")
            turnoDePraca = faixa to (ahora + prazo)
            return
        }
        val posicion = o.optInt("posicao", 0).takeIf { it >= 1 } ?: return
        filaDePraca = faixa to posicion
        filaActualizadaEn = ahora
        pracaActiva?.fila(manos, posicion)
    }

    /**
     * La visita al Mestre de [paso] para escoger su clase. [otras]: los nombres de las otras clases a las que se puede ir
     * desde la de ahora (un menú que nombre alguna de ellas nunca se confirma). Devuelve por qué no, o null si empezó.
     */
    fun iniciarCambioDeClase(ir: PasoDeClase.IrAlMestre, otras: List<String>): String? {
        contarVisitaDeClase()
        if (paso != Paso.CAZANDO || !conectada) return "no está conectado en el mapa"
        if (enMandado) return "está en otro mandado"
        if (muerto) return "está muerto"
        if (viajando) return "está viajando"
        if (turnoDePraca != null || pruebaCanalPase) return "tiene turno en su plaza"
        claseActiva = MandadoDeClase(ir.destino, ir.nombre, ir.mestre, ir.nombreMestre, ir.mapa, ir.viagem, regresoDeClase(), otras)
        linea("Cambio de clase: voy con ${(ir.nombreMestre ?: ir.mestre?.nombre)?.let { CatalogoOficial.compartido?.traducir(it) ?: it } ?: "el Maestro"} (${ir.mapa}) para ser ${ir.destino.nombreEs}.")
        claseActiva?.tic(manos, botLigado, claseActual)
        contarVisitaDeClase()
        return null
    }

    /** Las preguntas del juego ya anotadas (su id), para no repetir la línea. */
    private val preguntasVistas = LinkedHashSet<Long>()

    /**
     * La ventana de confirmación del juego (ZC_RAGIDLE_CONFIRMAR, v1.284). Hablando con el Mestre la contesta la visita (sí, si es la del cambio);
     * fuera de eso no es de nada que haga la app: se anota y no se contesta (como si quedara abierta en el juego).
     */
    private fun recibirPregunta(t: String) {
        val o = try { org.json.JSONObject(t) } catch (e: Exception) { return }
        if (o.has("removedor") || !o.has("id")) return
        val id = o.optLong("id")
        val texto = o.optString("texto").ifBlank { "Confirma?" }
        val m = claseActiva?.takeIf { it.hablando }
        if (m != null) { enviar(Armar.czConfirmar(id, m.pregunta(manos, texto))); return }
        // La confirmación de la invocación ya elegida con la Moneda de MVP (v1.335); cualquier otra pregunta sigue sin contestarse.
        monedaActiva?.takeIf { !it.terminado }?.pregunta(manos, texto)?.let { enviar(Armar.czConfirmar(id, it)); return }
        if (preguntasVistas.add(id)) {
            if (preguntasVistas.size > 50) preguntasVistas.remove(preguntasVistas.first())
            linea("El juego pregunta «${MandadoDeClase.limpiar(texto)}» (no es de nada que haga la app; no contesto).")
        }
    }

    /** Los puntos de habilidad sin gastar (v1.284: el cambio de clase espera a gastarlos si los pide). */
    val puntosDeHabilidad: Int get() = puntosHabilidad

    /** El servidor cambió la clase del personaje: nueva ficha (clase y nivel de clase 1) para que la app siga con su build. */
    private fun claseCambiada(job: Int) {
        val antes = claseActual
        claseActual = job; nivelClase = 1
        // Con otra clase, lo que el servidor no dejó ponerse puede servir (v1.346).
        rechazadasAlPonerse.clear()
        linea("Clase nueva: ${Trascendidas.nombre(job) ?: job} (antes ${Trascendidas.nombre(antes) ?: antes}).")
        elegido = elegido?.copy(clase = job, nivelClase = 1)
        elegido?.let { alEvento(Evento.Ficha(it, mapaSinExtension())) }
        habSaltadas.clear(); habSaltadasVeces.clear()
    }

    // ── El viaje a la forja (v1.383) ─────────────────────────────────────────────────────────────

    /** Empieza el viaje [v] a la forja; false si ahora no puede ([porQueNoVaALaForja]) o no hay nada que hacer allí. */
    fun irALaForja(v: ViajeALaForja): Boolean {
        if (porQueNoVaALaForja() != null) return false
        val que = v.siguiente(mochila.todo(), zeny, ahora)
        if (que is ViajeALaForja.Que.Volver) return false
        viajeALaForja = v; paradaDeForja = null
        return hacerEnLaForja(v, que, mapaParaVolver, seguido = false).also { if (!it) viajeALaForja = null }
    }

    /** Empieza lo que toca del viaje. [seguido]: ya está en la plaza de Prontera con el bot apagado. */
    private fun hacerEnLaForja(v: ViajeALaForja, que: ViajeALaForja.Que, regreso: String, seguido: Boolean): Boolean {
        val (x, y) = v.refinador
        when (que) {
            is ViajeALaForja.Que.Purificar -> {
                val p = MandadoDePurificacion(regreso, x, y, seguido)
                purificacionActiva = p; paradaDeForja = p
                p.tic(manos, botLigado)
            }
            is ViajeALaForja.Que.Refinar -> {
                val pieza = mochila.objeto(que.paso.indice)?.takeIf { noEsLaMisma(que.paso, it) == null } ?: return false
                val r = MandadoDeRefino(que.paso, pieza, v.reglas.reserva(zeny), regreso, { p, m, z -> v.siguienteDe(que.paso, p, m, z) }, x, y, seguido)
                refinoActivo = r; paradaDeForja = r
                r.tic(manos, botLigado)
            }
            is ViajeALaForja.Que.Volver -> return false
        }
        return true
    }

    /**
     * Terminó una parada del viaje a la forja: si queda algo que hacer ahí, sigue sin volver al mapa (true). Antes, después de cada una volvía a
     * [regreso] y a los 10 min salía otra vez.
     */
    private fun seguirEnLaForja(regreso: String): Boolean {
        val v = viajeALaForja ?: return false
        val almacen = if (paradaDeForja == null) armazem.todo() else emptyList()
        when (val p = paradaDeForja) {
            is MandadoDeRefino -> v.termino(p)
            is MandadoDePurificacion -> v.termino(p)
        }
        paradaDeForja = null
        val porQueNo = when {
            paso != Paso.CAZANDO || !conectada || muerto -> "no puede seguir"
            mapaSinExtension() != "prontera" -> { v.sinLlegar(mochila.todo(), zeny); "no llegó a Prontera" }
            pausadoPorTi -> "apagaste su bot"
            turnoDePraca != null -> "le llegó el turno de la plaza"
            else -> null
        }
        val que = porQueNo?.let { ViajeALaForja.Que.Volver(it) } ?: v.siguiente(mochila.todo(), zeny, ahora, almacen)
        if (hacerEnLaForja(v, que, regreso, seguido = botLigado == false)) return true
        terminarViaje(v, (que as? ViajeALaForja.Que.Volver)?.motivo ?: "la pieza cambió")
        return false
    }

    private fun terminarViaje(v: ViajeALaForja, motivo: String) {
        v.terminar(motivo); viajeALaForja = null; paradaDeForja = null; viajeTerminado = v
        v.resumen()?.let { linea("Forja: $it.") }
    }

    /** Va de camino a la forja o está en ella (o en la Kafra, si de ahí sigue). */
    val enViajeALaForja: Boolean get() = viajeALaForja != null

    /** El último viaje a la forja terminado, una sola vez (para anotar lo que la forja no dejó hacer); null si no hay uno nuevo. */
    fun tomarViajeALaForja(): ViajeALaForja? = viajeTerminado.also { viajeTerminado = null }

    /** Por qué no puede ir ahora a Prontera, a la forja o a purificar (null = puede). En palabras, para la pantalla. */
    fun porQueNoVaALaForja(): String? {
        if (!DirectorDeEquipo.forjaAutomaticaValidada) return "el refino automático está desactivado"
        if (paso != Paso.CAZANDO || !conectada) return "no está conectado en el mapa"
        if (!protocoloEstable) return "la conexión lleva menos de 60 s estable"
        if (pracaActiva?.terminado == false) return "está en su plaza"
        if (monedaActiva?.terminado == false) return "está en la Sala de MVP"
        if (regresoPendiente != null) return "vuelve a su mapa tras la reconexión"
        if (enMandado || viajando) return "está en otro mandado o viajando"
        if (muerto) return "está muerto"
        if (configuracionPendiente) return "su config aún no se confirma"
        if (pruebaCanalPase) return "está en una prueba del pase"
        if (turnoDePraca != null) return "tiene turno en la fila de la plaza"
        if (botLigado != true) return "su bot está apagado"
        return null
    }

    /**
     * El resultado de la última purificación terminada, una sola vez: true si purificó, false si no; null si no hay una nueva (v1.200). Antes
     * la app lo deducía de los minerales brutos y una purificación que sí purificó contaba como fallida (a la tercera, 24 h sin refino).
     */
    fun tomarResultadoDePurificacion(): Boolean? {
        val p = purificacionActiva?.takeIf { it.terminado && !it.resultadoTomado } ?: return null
        p.resultadoTomado = true
        return p.purifico
    }

    // ── Armazém de la Kafra (v1.207) ─────────────────────────────────────────────────────────────

    /** Por qué no puede ir ahora al armazém (null = puede). En palabras, para el registro. */
    fun porQueNoVaAlArmazem(): String? {
        if (paso != Paso.CAZANDO || !conectada) return "no está conectado en el mapa"
        if (!protocoloEstable) return "la conexión lleva menos de 60 s estable"
        if (pracaActiva?.terminado == false) return "está en su plaza"
        if (monedaActiva?.terminado == false) return "está en la Sala de MVP"
        if (regresoPendiente != null) return "vuelve a su mapa tras la reconexión"
        if (enMandado || viajando) return "está en otro mandado o viajando"
        if (muerto) return "está muerto"
        if (configuracionPendiente) return "su config aún no se confirma"
        if (pruebaCanalPase) return "está en una prueba del pase"
        if (turnoDePraca != null) return "tiene turno en la fila de la plaza"
        if (botLigado != true) return "su bot está apagado"
        return null
    }

    /**
     * Empieza la visita al armazém [m] (vuelve a [MandadoDeArmazem.regreso]); false si ahora no puede. Con [forja] (v1.383), al terminar sigue a la forja
     * en el mismo viaje si con lo que lleva entonces vale la pena ([ViajeALaForja.siguiente]).
     */
    fun iniciarArmazem(m: MandadoDeArmazem, forja: ViajeALaForja? = null): Boolean {
        if (porQueNoVaAlArmazem() != null) return false
        viajeALaForja = forja; paradaDeForja = null
        armazemActivo = m
        m.tic(manos, botLigado) { armazem.todo() }
        return true
    }

    /** La última visita al armazém terminada, una sola vez (para anotar qué guardó y qué hay adentro); null si no hay una nueva. */
    fun tomarResultadoDelArmazem(): MandadoDeArmazem? {
        val a = armazemActivo?.takeIf { it.terminado && !it.resultadoTomado } ?: return null
        a.resultadoTomado = true
        return a
    }

    /** Lo que hace la visita al armazém ahora (para la pantalla); null si no hay una en curso. */
    val armazemEnCurso: String? get() = armazemActivo?.takeIf { !it.terminado }?.let { "Almacén: ${it.fase.name.lowercase()}" }

    /** Por qué no se puede empezar la visita a la forja para [plan] ahora (null = se puede). En palabras, para la pantalla. */
    fun porQueNoRefina(plan: PlanDeRefino.Paso): String? {
        porQueNoVaALaForja()?.let { return it }
        val pieza = mochila.objeto(plan.indice) ?: return "la pieza ya no está donde estaba (se recalcula)"
        return noEsLaMisma(plan, pieza)
    }

    /** Por qué [plan] no se puede hacer con [pieza] tal como está ahora en la mochila (null = se puede). */
    private fun noEsLaMisma(plan: PlanDeRefino.Paso, pieza: EnMochila): String? {
        if (plan.estado != PlanDeRefino.Estado.LISTO) return "le faltan material o zeny"
        if (pieza.itemId != plan.itemId || pieza.refino != plan.paso.de || pieza.puesto != plan.ranura || pieza.cantidad != 1)
            return "la pieza cambió (se recalcula)"
        // Una sola pieza igual (mismo objeto, cartas y runas): si se reconecta a mitad, se reconoce sin dudar cuál era. v1.189: las
        // runas también la distinguen (antes otra copia que cayó, con otras runas, frenaba el refino de la puesta para siempre).
        if (PlanDeRefino.repetida(plan.indice, mochila.todo())) return REPETIDA
        return null
    }

    /**
     * Una visita a la forja para [plan] (y los niveles seguros siguientes que diga [siguiente]): la de «Intentar», a mano; la que decide la app es
     * [irALaForja]. [refinador]: dónde está el NPC Refino en la plaza de Prontera.
     */
    fun iniciarRefino(plan: PlanDeRefino.Paso, reserva: Long,
                      siguiente: ((EnMochila, List<EnMochila>, Long) -> PlanDeRefino.Paso?)? = null,
                      refinador: Pair<Int, Int>? = null): Boolean {
        if (porQueNoRefina(plan) != null) return false
        val pieza = mochila.objeto(plan.indice) ?: return false
        refinoActivo = MandadoDeRefino(plan, pieza, reserva, mapaParaVolver, siguiente, refinador?.first ?: 163, refinador?.second ?: 193)
        refinoActivo?.tic(manos,botLigado)
        return true
    }
    /** Lo que hace la forja ahora (para la pantalla); null si no hay visita en curso. */
    val refinoEnCurso: String? get() = refinoActivo?.takeIf { !it.terminado }?.let { "Refino: ${it.fase.name.lowercase()} (+${it.actual.paso.de} → +${it.actual.paso.a})" }
        ?: purificacionActiva?.takeIf { !it.terminado }?.let { "Purificación: ${it.fase.name.lowercase()}" }
    /** La tienda del mandado en curso (para que el grupo vaya a la misma). */
    val tiendaDelMandado: Tienda? get() = mandado?.takeIf { !it.terminado }?.tienda
    /**
     * Comprando en una tienda (v1.255): la compra en curso todavía no terminó de vender y comprar. Al terminar, en la fase de volver, ya no
     * (ahí espera a los demás del viaje del grupo: [TiendaEnGrupo]).
     */
    val comprandoEnTienda: Boolean get() = mandado?.let { !it.terminado && it.fase != MandadoDeTienda.Fase.VOLVER } == true

    // ── Álbum de Cartas ───────────────────────────────────────────────────────────────────────────

    /** El álbum de esta cuenta (lo lee la app para la pantalla y el diagnóstico). */
    val album = AlbumDeCartas()
    /** Lo pone la app: registrar solas las cartas comunes que le falten al álbum y reclamar los premios de los hitos. */
    var albumAutomatico = true
    private var albumAbiertoEn = Long.MIN_VALUE / 2
    private var albumCatalogoEn = Long.MIN_VALUE / 2
    private var albumRevisadoEn = Long.MIN_VALUE / 2
    private var albumPedido: String? = null
    private var albumPedidoEn = 0L
    private var albumPedidos = 0
    private var albumEsperaHasta = 0L
    private var albumAbierto = false
    private val albumRarasAvisadas = HashSet<Int>()

    private fun pedirAlAlbum(acao: String, extra: org.json.JSONObject.() -> Unit = {}) =
        enviar(Armar.json(Id.CZ_RAGIDLE_ALBUM, AlbumDeCartas.pedido(acao, extra)))

    /** Pide el estado de la cuenta (como abrir la ventana del álbum); cada 30 s como mucho salvo [ya]. */
    private fun abrirAlbum(ya: Boolean = false) {
        if (!ya && ahora - albumAbiertoEn < 30_000) return
        albumAbiertoEn = ahora; albumAbierto = true
        pedirAlAlbum("abrir")
    }

    /** El nombre de la carta [id] como en el juego en español (v1.382: el catálogo del álbum llega en portugués). */
    private fun nombreDeCarta(id: Int): String = datosDelJuego?.objeto(id)?.nombre
        ?: album.catalogo[id]?.nombre?.let { CatalogoOficial.compartido?.traducir(it) ?: it } ?: "carta $id"

    private fun recibirAlbum(texto: String) {
        when (album.recibir(texto)) {
            "oi" -> {
                if (album.faltaCatalogo && ahora - albumCatalogoEn > 15_000) { albumCatalogoEn = ahora; pedirAlAlbum("catalogo") }
                abrirAlbum()
            }
            "catalogo" -> linea("Álbum de Cartas: el servidor mandó el catálogo (${album.catalogo.size} cartas).")
            "estado" -> alEvento(Evento.Album(album.resumen()))
            "resultado" -> {
                val r = album.ultimo ?: return
                albumPedido = null
                if (r.ok || r.registradas.isNotEmpty()) albumEsperaHasta = 0
                val nombres = r.registradas.map(::nombreDeCarta)
                when {
                    r.acao == "resgatar" -> if (r.ok) linea("Álbum de Cartas: premio del hito reclamado.") else {
                        // Rechazado (p. ej. ya reclamado o el estado viejo): no se vuelve a pedir cada 15 s.
                        linea("Álbum de Cartas: no pude reclamar el premio (${r.texto ?: r.causa ?: "sin motivo"}); vuelvo a mirar en 10 min.")
                        albumEsperaHasta = ahora + 10 * 60_000
                    }
                    nombres.isNotEmpty() -> {
                        val bonos = r.registradas.mapNotNull { album.catalogo[it]?.bono?.texto() }
                        linea("Álbum de Cartas: registré ${nombres.joinToString(", ")}" + (if (bonos.isNotEmpty()) " (${bonos.joinToString(", ")})" else "") +
                            (if (r.recusas.isNotEmpty()) "; no entraron: ${r.recusas.joinToString("; ")}" else "") + ".")
                    }
                    // El servidor pidió esperar: se vuelve a intentar en un rato.
                    r.causa == "freio" -> albumEsperaHasta = ahora + 10_000
                    else -> { linea("Álbum de Cartas: no registré (${r.texto ?: r.causa ?: r.recusas.joinToString("; ").ifBlank { "sin motivo" }})."); albumEsperaHasta = ahora + 10 * 60_000 }
                }
                abrirAlbum(ya = true)
            }
        }
    }

    /**
     * Cada 15 s cazando: con el álbum anunciado y su estado leído, registra las cartas comunes que falten (hasta 30 por
     * pedido, una respuesta a la vez) y reclama los hitos. Nunca gasta las de MVP ni mini jefe: avisa una vez.
     */
    private fun revisarAlbum() {
        if (ahora - albumRevisadoEn < 15_000) return
        albumRevisadoEn = ahora
        if (!album.disponible) return
        if (album.faltaCatalogo) { if (ahora - albumCatalogoEn > 60_000) { albumCatalogoEn = ahora; pedirAlAlbum("catalogo") }; return }
        if (!album.conEstado) { abrirAlbum(); return }
        if (albumPedido != null) {
            if (ahora - albumPedidoEn < 10_000) return
            // Sin respuesta en 10 s: no se insiste enseguida (si llega tarde, se toma igual).
            linea("Álbum de Cartas: el servidor no contestó el pedido; vuelvo a mirar en 2 min.")
            albumPedido = null; albumEsperaHasta = ahora + 120_000
            return
        }
        if (!albumAutomatico || enMandado || muerto || viajando || configuracionPendiente || ahora < albumEsperaHasta) return
        val mo = mochila.todo()
        // Las de su equipo no se registran (v1.185: registrar gasta la carta).
        val cartas = album.paraRegistrar(mo, cartasParaSuEquipo(mo)).take(AlbumDeCartas.POR_PEDIDO)
        if (cartas.isNotEmpty()) {
            albumPedidos++
            val id = "rv-${(ahora / 1000).toString(36)}-$albumPedidos"
            albumPedido = id; albumPedidoEn = ahora
            if (!albumAbierto) abrirAlbum(ya = true)
            pedirAlAlbum("registrarVarias") { put("itemIds", org.json.JSONArray(cartas)); put("pedido", id) }
            return
        }
        album.hitosParaReclamar().firstOrNull()?.let { m ->
            albumPedidos++
            val id = "m-${(ahora / 1000).toString(36)}-$albumPedidos"
            albumPedido = id; albumPedidoEn = ahora
            if (!albumAbierto) abrirAlbum(ya = true)
            pedirAlAlbum("resgatar") { put("marco", m); put("pedido", id) }
            return
        }
        album.rarasEnMochila(mo).filter { albumRarasAvisadas.add(it.id) }.takeIf { it.isNotEmpty() }?.let { raras ->
            linea("Álbum de Cartas: tienes ${raras.joinToString(", ") { nombreDeCarta(it.id) + (if (it.rareza == "desconhecida") " (rareza sin dato)" else "") }} (MVP, mini jefe o sin rareza conocida). Esas no las registro sola: pueden ser raras y valiosas; si quieres, regístralas tú en el juego.")
        }
        // Nada que hacer: se cierra el álbum como quien cierra la ventana.
        if (albumAbierto) { albumAbierto = false; pedirAlAlbum("fechar") }
    }

    // ── La Torre sem Fim (v1.222) ───────────────────────────────────────────────────────────────────────

    /** Lo pone la app (el interruptor «Torre»): hacer sola la subida gratis de cada semana con tus 4 personajes. */
    @Volatile var torreAutomatica = false
    /** La subida en curso (o la última, para la pantalla). */
    @Volatile var torreActiva: MandadoDeTorre? = null
        private set
    /** La última ventana de la Torre que llegó (para el diagnóstico). */
    @Volatile var torre: Torre.Janela? = null
        private set
    private var torreAtendida: MandadoDeTorre? = null
    /** Cuándo el líder vuelve a revisar si toca la subida (cada hora; tras un intento fallido, más). */
    private var torreProxima = 0L
    private var torreFallos = 0
    /** Cuándo el líder pidió la ventana desde donde caza (0 = no espera una). */
    private var torrePedidaEn = 0L
    private var torrePlanAtendido = 0L
    /** La última vez que se fue a Alberta sin ver la ventana antes (el servidor no la mostró de lejos): una vez al día. */
    private var torreACiegasEn = Long.MIN_VALUE / 2
    private val torreAvisos = HashMap<String, Long>()
    private var torreCaidoAvisado = false
    /** La última config que mandó el bot: para entrar a la Torre sin especies vetadas y volver con ella. */
    @Volatile private var ultimaConfigDelBot: org.json.JSONObject? = null

    /** Un aviso de la Torre: el mismo, como mucho cada 6 h. */
    private fun avisarTorre(texto: String) {
        val antes = torreAvisos[texto]
        if (antes != null && ahora - antes < 6 * 3_600_000L) return
        torreAvisos[texto] = ahora
        linea("Torre sin Fin: $texto.")
    }

    /** Cazando, con la conexión estable y sin nada a medias: puede ir a la Torre. */
    private val libreParaLaTorre: Boolean get() = paso == Paso.CAZANDO && protocoloEstable && !enMandado && !muerto && !viajando &&
        !configuracionPendiente && !pausadoPorTi && regresoPendiente == null && turnoDePraca == null && filaDePraca == null

    /**
     * En cada tic cazando: anota si está libre para la Torre, va si el plan del líder la incluye y, si es el líder del grupo del juego,
     * revisa una vez por hora si toca la subida gratis de la semana: primero lo que sabe la app ([Torre.motivoLocal], la hora) y después
     * la ventana del juego, pedida desde donde caza ([decidirTorre]). Nunca con un líder fuera de la app.
     */
    private fun revisarTorre() {
        torreActiva?.takeIf { it.terminado && it !== torreAtendida }?.let { v -> torreAtendida = v; alTerminarTorre(v) }
        val libre = torreAutomatica && libreParaLaTorre
        if (libre) SubidaDeTorre.anotar(Torre.Personaje(miNombre, nivelBase, claseActual), ahora) else SubidaDeTorre.quitar(miNombre)
        if (!torreAutomatica) {
            // Apagada: quien va de camino vuelve a cazar (quien ya está adentro termina la subida); al encenderla, el líder revisa enseguida.
            torreActiva?.takeIf { !it.terminado && !it.adentro }?.apagar(manos)
            torrePedidaEn = 0L; torreProxima = 0L; torreFallos = 0
            return
        }
        // El plan del líder que me incluye (de los últimos 5 min): voy; si en 1 min no quedo libre, se lo digo para que no me espere.
        SubidaDeTorre.plan?.takeIf { it.id != torrePlanAtendido && it.incluye(miNombre) && !it.esLider(miNombre) && it.cancelado == null && ahora - it.desde in 0..300_000 }?.let { p ->
            when {
                libre -> { torrePlanAtendido = p.id; irALaTorre(false, p) }
                ahora - p.desde > 60_000 -> {
                    torrePlanAtendido = p.id
                    val porque = ocupacion() ?: "no estoy libre"
                    p.noVan[miNombre] = porque
                    linea("Torre sin Fin: no puedo ir con el grupo ahora ($porque).")
                }
            }
        }
        // La ventana pedida de lejos no llegó en 1 min: el servidor quizá solo la muestra junto al Guardião. Se va igual, una vez al día.
        if (torrePedidaEn != 0L && ahora - torrePedidaEn > 60_000) {
            torrePedidaEn = 0L
            if (libre && ahora - torreACiegasEn > 24 * 3_600_000L) {
                torreACiegasEn = ahora
                linea("Torre sin Fin: el juego no me mostró la ventana desde aquí; vamos los 4 a Alberta a verla con el Guardián.")
                subirALaTorre()
            }
            return
        }
        if (!libre || torrePedidaEn != 0L || ahora < torreProxima) return
        val g = estadoGrupo
        if (!configDeGrupo.activo || configDeGrupo.liderExterno || g?.enGrupo != true || g.lider?.yo != true) return
        torreProxima = ahora + 3_600_000L
        if (SubidaDeTorre.hecho(ahora)) return
        // Con el grupo en dos teléfonos (v1.385) no: la subida la llevan las cuatro a la vez, desde una app.
        if (losDelOtroTelefono().isNotEmpty()) { avisarTorre("no subo: el grupo va en dos teléfonos y las 4 tienen que ir en uno"); return }
        val motivo = Torre.motivoLocal(g, Torre.Personaje(miNombre, nivelBase, claseActual)) { SubidaDeTorre.libre(it, ahora) }
            ?: Torre.motivoDeHora(ahora, torre?.serverSave)
        if (motivo != null) { avisarTorre("no subo ahora: $motivo"); return }
        torrePedidaEn = ahora
        enviar(Torre.abrir())
    }

    /** RAGIDLE_TORRE (ZC 4131): a la subida en curso; si no hay, la ventana que pidió el líder decide si van. */
    private fun recibirTorre(t: String) {
        val msg = Torre.leer(t) ?: return
        // La ventana dice si la entrada gratis es por día o por semana (1.1.16): vale para todas las sesiones.
        if (msg is Torre.Janela) { torre = msg; msg.diaria?.let { SubidaDeTorre.diaria = it } }
        torreActiva?.takeIf { !it.terminado }?.let { it.recibir(manos, msg); return }
        if (msg is Torre.Janela && torrePedidaEn != 0L) { torrePedidaEn = 0L; decidirTorre(msg) }
    }

    /** Con la ventana vista de lejos (no cuenta que no estén en Alberta): van los 4, o se dice por qué no. */
    private fun decidirTorre(j: Torre.Janela) {
        val g = estadoGrupo ?: return
        if (!libreParaLaTorre) return
        val d = SubidaDeTorre.diaria
        // Hecho con el período que dijo esta ventana (v1.293): tras reiniciarse la app se cuenta por día hasta verla, y por semana la
        // segunda gratis queda para ti.
        if (SubidaDeTorre.hecho(ahora)) return
        val m = Torre.motivoParaNoSubir(j, miNombre, g.miembros.map { it.nombre }, ahora, lejos = true, diaria = d)
        when {
            m == null -> {
                linea("Torre sin Fin: los 4 tienen la entrada gratis ${Torre.delPeriodo(d)}; vamos a Alberta a subir (nivel de amenaza 0, sin pagar nada).")
                subirALaTorre()
            }
            m.periodoHecho -> { SubidaDeTorre.hacerElPeriodo(SubidaDeTorre.periodo(ahora)); avisarTorre("${m.texto}; hasta ${if (d) "mañana" else "el lunes"} no subo") }
            else -> avisarTorre("no subo ahora: ${m.texto}")
        }
    }

    /** El líder arma el plan (los 4 del grupo) y va; los demás lo toman en su tic. */
    private fun subirALaTorre() {
        val g = estadoGrupo ?: return
        irALaTorre(true, SubidaDeTorre.planear(miNombre, g.miembros.map { it.nombre }, ahora))
    }

    /**
     * Empieza su subida. Adentro, la config sin especies vetadas (un monstruo ignorado dejaría el piso sin terminar) y al volver la de
     * antes. [yaAdentro]: está en la Torre sin mandado (se reconectó o se reinició la app): vuelve a donde cazaba al terminar.
     */
    private fun irALaTorre(lider: Boolean, plan: SubidaDeTorre.Plan?, yaAdentro: Boolean = false) {
        val cfg = ultimaConfigDelBot
        val adentro = cfg?.takeIf { EditarConfig.evitadosDe(it).isNotEmpty() || !it.optBoolean("cacar", true) }
            ?.let { EditarConfig.evitar(it, emptyList()).put("cacar", true) }
        val regreso = if (yaAdentro) regresoPendiente?.first ?: ultimoLugarDeCaza else mapaParaVolver
        torreActiva = MandadoDeTorre(lider, miNombre, gid, plan, regreso, adentro, if (adentro != null) cfg else null, yaAdentro)
        torreActiva?.tic(manos, botLigado, muerto, pausadoPorTi)
    }

    /**
     * Terminó una subida: si entraron (o el juego dijo que no queda entrada gratis), el día (o la semana) está hecho; si no, el líder espera
     * más.
     */
    private fun alTerminarTorre(v: MandadoDeTorre) {
        when (v.resultado) {
            // El día de la entrada que se usó: el de cuando empezó la subida (si pasó la medianoche, el día nuevo tiene su entrada).
            MandadoDeTorre.Resultado.SUBIO, MandadoDeTorre.Resultado.SIN_ENTRADA -> {
                torreFallos = 0
                SubidaDeTorre.hacerElPeriodo(SubidaDeTorre.periodo(v.inicioDeLaSubida.takeIf { it > 0 } ?: ahora))
            }
            MandadoDeTorre.Resultado.CORTE -> if (v.lider) torreProxima = ahora + 10 * 60_000L
            else -> if (v.lider) {
                torreFallos++
                torreProxima = ahora + listOf(6, 12, 24)[minOf(torreFallos, 3) - 1] * 3_600_000L
            }
        }
    }

    /** Cambió el mapa: la subida en curso lo sabe; en la Torre sin mandado (se reconectó o se reinició la app), la sigue. */
    private fun torreMapaCambiado() {
        val crudo = mapa.removeSuffix(".gat")
        torreActiva?.takeIf { !it.terminado }?.let { it.mapaCambiado(manos, crudo); return }
        if (Torre.esMapaDeLaTorre(crudo)) irALaTorre(false, null, yaAdentro = true)
    }

    /** En una línea, cómo va la Torre (para el diagnóstico). */
    fun resumenTorre(): String {
        val v = torreActiva
        return when {
            v != null && v.adentro -> "subiendo: piso ${v.piso.takeIf { it > 0 } ?: "?"} (${(ahora - v.adentroDesde) / 60_000} min)"
            v != null && !v.terminado -> "yendo a la Torre (${v.fase.name.lowercase()})"
            SubidaDeTorre.hecho(ahora) -> "la subida ${Torre.delPeriodo(SubidaDeTorre.diaria)} ya está hecha" + (v?.pisoMaximo?.takeIf { it > 0 }?.let { " (piso $it)" } ?: "")
            !torreAutomatica -> "apagada"
            else -> "esperando la subida gratis ${if (SubidaDeTorre.diaria) "del día" else "de la semana"}" + (v?.fallo?.let { " · la última no subió: $it" } ?: "")
        }
    }

    // ── La Despensa del homúnculo (v1.221) ──────────────────────────────────────────────────────────────

    /** Lo pone la app: cuántos de un objeto piden las misiones aceptadas (eso no se guarda: en la Despensa la misión no lo cuenta). */
    @Volatile var paraMisiones: (Int) -> Long = { 0L }
    /** Lo último que mandó la Despensa (para el diagnóstico); null si no se abrió en esta conexión. */
    @Volatile var despensa: Despensa.Estado? = null
        private set
    private val anuncioDespensa = Despensa.Anuncio()
    /** Si el servidor la ofrece: null = no se sabe todavía en este servidor de mapa (se pide el estado de las habilidades). */
    private var despensaAnunciada: Boolean? = null
    private var despensaRevisadaEn = Long.MIN_VALUE / 2
    private var despensaAbierta = false
    /** Lo que se espera: «habilidades» (el anuncio), «abrir», «depositar» o «retirar». */
    private var despensaEsperando: String? = null
    private var despensaPedidoEn = 0L
    /** Lo pedido en esta vuelta (acción e id): no se repite aunque la mochila tarde en enterarse. */
    private val despensaHechos = HashSet<Pair<String, Int>>()
    /** Cuándo se escribió el panel del lazo (intimidad, horas hasta Leal y de comida): una vez cada 6 h como mucho. */
    private var despensaPanelEn = Long.MIN_VALUE / 2
    private var despensaAvisoComidaEn = Long.MIN_VALUE / 2

    /** Otra conexión al servidor de mapa: como `novaConexao` del cliente, el anuncio se vuelve a pedir y la ventana queda cerrada. */
    private fun despensaNuevaConexion() {
        anuncioDespensa.reiniciar(); despensaAnunciada = null
        despensaAbierta = false; despensaEsperando = null; despensaHechos.clear()
    }

    private fun esperarDespensa(que: String) { despensaEsperando = que; despensaPedidoEn = ahora }

    private fun cerrarDespensa() {
        despensaEsperando = null
        if (despensaAbierta) { despensaAbierta = false; Despensa.pedir("fechar")?.let { enviar(it) } }
    }

    /**
     * Cada 30 min cazando, con un Alquimista o un Creador (el homúnculo es suyo): si el servidor ofrece la Despensa, la abre, saca lo
     * que piden las misiones y guarda la comida del homúnculo que sobra en la mochila (deja 10 y lo de las misiones). Un pedido a la
     * vez, como la ventana del juego; al terminar, la cierra.
     */
    private fun revisarDespensa() {
        if (claseActual !in Despensa.CLASES || !protocoloEstable) return
        despensaEsperando?.let { que ->
            val espera = if (que == "habilidades") Despensa.ESPERA_HABILIDADES_MS else Despensa.ESPERA_MS
            if (ahora - despensaPedidoEn < espera) return
            if (que == "habilidades") { despensaEsperando = null; despensaRevisadaEn = ahora; return } // sin respuesta: en 30 min otra vez
            linea("Despensa del homúnculo: el servidor no contestó; vuelvo a mirar en 30 min.")
            cerrarDespensa()
            return
        }
        // Una vuelta que quedó abierta sin nada pendiente (no debería pasar): se cierra.
        if (despensaAbierta) { cerrarDespensa(); return }
        if (ahora - despensaRevisadaEn < Despensa.CADA_MS || enMandado || muerto || viajando || configuracionPendiente) return
        when (despensaAnunciada) {
            null -> { esperarDespensa("habilidades"); enviar(Despensa.pedirHabilidades()) }
            false -> despensaRevisadaEn = ahora
            true -> {
                despensaRevisadaEn = ahora; despensaHechos.clear()
                Despensa.pedir("abrir")?.let { despensaAbierta = true; esperarDespensa("abrir"); enviar(it) }
            }
        }
    }

    private fun recibirHabilidades(texto: String) {
        val anunciada = anuncioDespensa.recibir(texto) ?: return
        if (anunciada && despensaAnunciada != true && claseActual in Despensa.CLASES) {
            linea("Despensa del homúnculo: el juego la ofrece; guardo ahí la comida del homúnculo que sobra en la mochila (no pesa).")
            // Recién anunciada (aunque la respuesta llegue tarde o sin pedirla): se abre en el tic siguiente, no en 30 min.
            despensaRevisadaEn = Long.MIN_VALUE / 2
        }
        despensaAnunciada = anunciada
        if (despensaEsperando == "habilidades") {
            despensaEsperando = null
            if (!anunciada) despensaRevisadaEn = ahora
        }
    }

    private fun recibirDespensa(texto: String) {
        val e = Despensa.leer(texto) ?: return
        despensa = e
        val r = e.resultado
        when {
            // Al abrir llega el estado (si trae un resultado viejo, no importa).
            despensaEsperando == "abrir" -> {
                despensaEsperando = null
                if (ahora - despensaPanelEn >= 6 * 3_600_000L) {
                    despensaPanelEn = ahora
                    linea("Homúnculo: ${Despensa.panel(e)}. Despensa ${e.total}/${e.tope}.")
                }
            }
            // Como la ventana del juego: el estado con resultado es la respuesta al pedido en vuelo.
            r != null && (despensaEsperando == "depositar" || despensaEsperando == "retirar") -> {
                despensaEsperando = null
                val (cual, id, n) = despensaUltimo ?: Triple(r.acao, 0, 0)
                val nombre = datosDelJuego?.objeto(id)?.nombre ?: "objeto $id"
                if (!r.ok) {
                    linea("Despensa del homúnculo: no pude ${if (cual == "depositar") "guardar" else "sacar"} $nombre (${r.texto}); vuelvo a mirar en 30 min.")
                    cerrarDespensa()
                    return
                }
                linea(if (cual == "depositar") "Despensa del homúnculo: guardé $n $nombre; ahí no pesan (en la mochila dejo ${Despensa.DEJAR_EN_MOCHILA} y lo que piden las misiones). Ahora tiene ${e.total}/${e.tope}."
                      else "Despensa del homúnculo: saqué $n $nombre para una misión (guardada ahí, la misión no la cuenta).")
            }
            // Una novedad que manda sola (el homúnculo comió) o una respuesta tardía: nada que hacer.
            else -> return
        }
        if (!despensaAbierta) return
        siguienteEnDespensa(e)
    }

    private var despensaUltimo: Triple<String, Int, Int>? = null

    private fun pedirALaDespensa(acao: String, id: Int, n: Int): Boolean {
        val b = Despensa.pedir(acao, id, n) ?: return false
        despensaHechos += acao to id
        despensaUltimo = Triple(acao, id, n)
        esperarDespensa(acao)
        enviar(b)
        return true
    }

    /** Lo siguiente de la vuelta: sacar lo de las misiones, guardar lo que sobra y, si no queda nada, avisar si falta comida y cerrar. */
    private fun siguienteEnDespensa(e: Despensa.Estado) {
        if (!enMandado && !muerto && !viajando && despensaHechos.size < Despensa.PEDIDOS_POR_VUELTA) {
            val misiones = paraMisiones
            Despensa.aRetirar(e, { mochila.cantidad(it) }, misiones).firstOrNull { ("retirar" to it.first) !in despensaHechos }?.let { (id, n) ->
                if (pedirALaDespensa("retirar", id, n)) return
            }
            val comida = e.comida
            if (comida != null && ("depositar" to comida) !in despensaHechos) {
                val n = Despensa.aGuardar(e, minOf(mochila.cantidad(comida), e.enMochila ?: Int.MAX_VALUE), misiones(comida))
                if (n > 0 && pedirALaDespensa("depositar", comida, n)) return
            }
        }
        val horas = e.horasDeComida
        if (e.tem && horas != null && horas < Despensa.POCAS_HORAS && ahora - despensaAvisoComidaEn > 6 * 3_600_000L) {
            despensaAvisoComidaEn = ahora
            val nombre = e.comida?.let { datosDelJuego?.objeto(it)?.nombre ?: "objeto $it" } ?: "su comida"
            linea("Homúnculo: le queda comida para ~${Despensa.horasEnTexto(horas)} h ($nombre: ${e.comida?.let { e.guardado[it] } ?: 0} en la Despensa, " +
                "${e.comida?.let { mochila.cantidad(it) } ?: 0} en la mochila). Sin comida y con mucha hambre, el bot del juego lo manda a descansar.")
        }
        cerrarDespensa()
    }

    private val manos = object : ManosDelMandado {
        override val ahora: Long get() = this@Sesion.ahora
        override val mapaActual: String get() = mapaSinExtension()
        override val posicion: Pair<Int, Int>? get() = this@Sesion.posicion
        override val zeny: Long get() = this@Sesion.zeny
        override fun entidades(): Collection<Entidad> = entidades.values
        override fun mochila(): Mochila = mochila
        override fun enviar(b: ByteArray) = this@Sesion.enviar(b)
        override fun viajar(mapa: String) { linea("Viajo a $mapa."); this@Sesion.enviar(Armar.czViajar(mapa)) }
        override fun apagarBot() = this@Sesion.apagarBot()
        override fun volverACazar(mapa: String, config: org.json.JSONObject?) { if (!seguirEnLaForja(mapa)) viajarYCazar(mapa, config) }
        override fun linea(t: String) = this@Sesion.linea(t)
        override fun casillas(mapa: String): MapaDeCasillas? = fuenteDeCasillas?.casillas(mapa)
        override fun sinCasillas(mapa: String): Boolean = fuenteDeCasillas?.fallo(mapa) ?: true
        override fun guardarConfig(config: org.json.JSONObject) = this@Sesion.guardarConfig(config)
        override fun encenderBot() { if (paso == Paso.CAZANDO && !pausadoPorTi) { linea("Pido encender el bot."); pedirBot("ligar") } }
        override fun esMapaDeCaza(mapa: String): Boolean? = this@Sesion.esMapaDeCaza?.invoke(mapa)
    }

    // ── Grupo entre tus cuentas ───────────────────────────────────────────────────────────────────
    /** Lo pone la app. Un líder vacío = este personaje es el líder. */
    var configDeGrupo = ConfigDeGrupo()
    /**
     * Lo pone la app mientras un acompañante hace solo su prueba de clase: no se va con el líder (ni el seguimiento del grupo,
     * ni su llamada, ni al revivir) y vuelve solo a lo que tenía pendiente. Antes su propio coordinador lo teletransportaba con el
     * líder a los 25 s de llegar al mapa de la prueba (con el líder en el navegador, a los 15 s, 30 s y luego cada 2 min) y la
     * prueba no terminaba nunca.
     */
    @Volatile var noSeguirAlLider: Boolean = false
    /** Por qué no sigue al líder ([noSeguirAlLider]), para el aviso al no ir a su llamada. Lo pone la app junto con la marca (v1.200). */
    @Volatile var porQueNoSigo: String = ""
    /** Lo pone la app: ¿se puede cazar en este mapa (no es ciudad)? null = no se sabe (se supone que sí). */
    var esMapaDeCaza: ((String) -> Boolean)? = null
    /** El servidor rechazó la versión del cliente (código 5): la app vuelve a leerla del juego antes de reconectar. */
    var alRechazarVersion: (() -> Unit)? = null
    private val grupo = CoordinadorDeGrupo()
    var estadoGrupo: EstadoDeGrupo? = null
        private set
    /** Sector distinto por acompañante; null para quien no usa formación de apoyo. */
    var puestoDeApoyo: Int? = null
    private var celdaLider: Pair<Int, Int>? = null
    private var idLiderVisible = 0L
    private var liderQuietoDesde = 0L
    private var liderVistoEn = 0L
    private var proximoAjuste = 0L
    /**
     * A quién sigue ahora quien solo apoya, si no es al líder (v1.392; lo pone la app, [RondaDeBuffs]): con él guarda la distancia ([guardarDistancia]). Con el
     * líder, lo apartaba de aquel a quien le está dando los buffs. Null = al líder.
     */
    var sigueA: String? = null
        set(v) { if (!v.equals(field, true)) { field = v; celdaLider = null; idLiderVisible = 0L } }
    private val aQuienSigo: String get() = sigueA ?: liderAhora
    /** Dónde está cada uno del grupo (su cuenta), lo último que dijo el juego: solo manda la posición de los de su mapa. */
    private val dondeEstan = HashMap<Long, Pair<String, Pair<Int, Int>>>()

    /** A cuántas celdas está [nombre], del grupo (v1.392); null si no está en este mapa y canal o el juego no dijo dónde. */
    fun aCuantasCeldas(nombre: String): Int? {
        val m = estadoGrupo?.miembros?.firstOrNull { it.nombre.trim().equals(nombre.trim(), true) && it.lugar == mapaConCanal } ?: return null
        val (lugar, suya) = dondeEstan[m.cuenta] ?: return null
        val mia = posicion ?: return null
        return if (lugar != mapaConCanal) null else maxOf(kotlin.math.abs(suya.first - mia.first), kotlin.math.abs(suya.second - mia.second))
    }

    private fun recordarPosicion(id: Long, xy: Pair<Int, Int>) {
        if (id == login?.aid) { posicion = xy; posicionPaseEn = ahora; return }
        if (id <= 0) return
        if (estadoGrupo?.miembros?.any { it.cuenta == id && !it.yo && it.lugar == mapaConCanal } == true) dondeEstan[id] = mapaConCanal to xy
        if (puestoDeApoyo == null) return
        val jefe = estadoGrupo?.miembros?.firstOrNull { it.cuenta == id && it.nombre.equals(aQuienSigo, true) && it.online && !it.yo } ?: return
        if (jefe.lugar != mapaConCanal) return
        if (idLiderVisible != id || xy != celdaLider) liderQuietoDesde = ahora
        idLiderVisible = id
        celdaLider = xy
        liderVistoEn = ahora
    }

    private fun guardarDistancia() {
        val puesto = puestoDeApoyo ?: return
        if (enMandado || muerto || viajando || ahora < proximoAjuste || ahora - liderQuietoDesde < 2000 || ahora - liderVistoEn > 30_000) return
        val jefe = estadoGrupo?.miembros?.firstOrNull { it.cuenta == idLiderVisible && it.nombre.equals(aQuienSigo, true) } ?: return
        if (!jefe.online || !jefe.vivo || jefe.lugar != mapaConCanal) return
        val centro = celdaLider ?: return
        val yo = posicion ?: return
        if (maxOf(kotlin.math.abs(centro.first - yo.first), kotlin.math.abs(centro.second - yo.second)) > 1) return
        val mapa = casillasDeAqui() ?: return
        // Cada apoyo prueba primero un lado distinto; solo se camina por un tramo despejado.
        val lados = listOf(-1 to 0, 1 to 0, 0 to 1, 0 to -1, -1 to 1, 1 to -1, 1 to 1, -1 to -1)
        proximoAjuste = ahora + 5000
        for (i in lados.indices) {
            val (dx, dy) = lados[(puesto + i) % lados.size]
            val x = centro.first + dx * 3
            val y = centro.second + dy * 3
            if (!mapa.sePisa(x, y)) continue
            val camino = Camino.buscar(mapa, yo, x to y, maxNodos = 32) ?: continue
            if (camino.size !in 1..5) continue
            enviar(TiendaPaquetes.mover(x, y))
            return
        }
    }

    val miNombre: String get() = elegido?.nombre ?: ""

    private var avisoEntradaGrupo = ""
    /**
     * Con tu líder en el navegador, una invitación de un grupo cuyo nombre no lleva el de tu líder no se contesta
     * enseguida: se pide la lista de grupos del juego y se acepta si es el suyo (hasta 5 s; si no, se rechaza).
     */
    private data class InvitacionPendiente(val grid: Long, val nombre: String, val desde: Long)
    private var invitacionPendiente: InvitacionPendiente? = null

    private fun contestarInvitacion(inv: InvitacionPendiente, si: Boolean, porque: String) {
        invitacionPendiente = null
        linea("Grupo: me invitan a «${inv.nombre}»; $porque")
        enviar(GrupoPaquetes.aceptar(inv.grid, si))
        if (si) enviar(GrupoPaquetes.pedirEstado())
    }

    /** Lo último que se dijo de la respuesta a cada invitado (el líder invita cada 45 s: se dice una vez por cambio). */
    private val avisosDeRespuesta = HashMap<String, Pair<Int, Long>>()

    /**
     * Quien invitó (el líder) recibe la respuesta del juego (v1.210): se anota para el invitado (que vive en esta misma app y así sabe
     * qué le pasa) y se dice en palabras. Antes no se leía y, si rebotaba, nadie se enteraba de por qué ese personaje no entraba.
     */
    private fun alResponderInvitacion(nombre: String, codigo: Int) {
        if (nombre.isBlank()) return
        CoordinadorDeGrupo.anotarRespuesta(nombre, codigo, ahora)
        if (codigo == RespuestaAInvitacion.NO_ESTA_EN_LINEA) grupo.noEstaEnLinea(nombre, ahora)
        val k = nombre.trim().lowercase()
        val antes = avisosDeRespuesta[k]
        if (codigo == RespuestaAInvitacion.ENTRO || antes == null || antes.first != codigo || ahora - antes.second >= 300_000) {
            avisosDeRespuesta[k] = codigo to ahora
            val mio = configDeGrupo.esMio(nombre)
            val queHago = when (codigo) {
                RespuestaAInvitacion.INVITACIONES_APAGADAS -> if (mio) " Su sesión las enciende y la vuelvo a invitar." else ""
                RespuestaAInvitacion.EN_OTRO_GRUPO -> if (mio) " Si no está en un grupo, su sesión contesta la invitación que quedó colgada." else ""
                RespuestaAInvitacion.NO_ESTA_EN_LINEA -> " Lo vuelvo a intentar en ${if (configDeGrupo.compartido && configDeGrupo.sacados.any { it.trim().equals(nombre.trim(), true) }) 2 else 10} min."
                else -> ""
            }
            linea("Grupo: el juego contesta a la invitación: ${RespuestaAInvitacion.texto(codigo, nombre)}.$queHago")
        }
        if (codigo == RespuestaAInvitacion.ENTRO) enviar(GrupoPaquetes.pedirEstado())
    }

    /**
     * Para el diagnóstico: si este personaje es el líder elegido, los tuyos que faltan en su grupo y por qué
     * ([CoordinadorDeGrupo.quienFalta]); null si no es el líder.
     */
    fun quienFaltaEnElGrupo(): List<String>? {
        if (!configDeGrupo.activo) return null
        val c = configEfectiva()
        if (!c.soyLider(miNombre)) return null
        grupo.config = c
        return grupo.quienFalta(ahora, miNombre, estadoGrupo)
    }

    /**
     * Para el diagnóstico y Cuentas y grupos (v1.285): si este personaje es el líder elegido y todavía no tiene grupo, por qué (con qué nombre lo
     * pide y qué contestó el juego, [CoordinadorDeGrupo.sinGrupo]); con grupo, si no se llama como lo pediste, qué pasa con el nombre (v1.301,
     * [CoordinadorDeGrupo.nombrePendiente]) y quiénes no son tuyos o si está en «Público» (v1.379, [CoordinadorDeGrupo.ajenos]); vacío si está
     * todo bien; null si no es el líder.
     */
    fun porQueNoHayGrupo(): String? {
        if (!configDeGrupo.activo) return null
        val c = configEfectiva()
        if (!c.soyLider(miNombre)) return null
        grupo.config = c
        return listOfNotNull(grupo.sinGrupo(ahora, miNombre, estadoGrupo) ?: grupo.nombrePendiente(ahora, miNombre, estadoGrupo),
            grupo.ajenos(miNombre, estadoGrupo)).joinToString("; ")
    }

    /**
     * Lo que contestó el juego al pedido de crear el grupo (v1.285), con el paquete clásico o como la ventana de grupos: lo anota el coordinador
     * (si fue por el nombre, el siguiente pedido va con otro) y se dice en el registro.
     */
    private fun alCrearElGrupo(creado: Boolean, porElNombre: Boolean, yaEnGrupo: Boolean, motivo: String) {
        grupo.config = configEfectiva()
        val (acciones, texto) = grupo.alCrear(ahora, creado, porElNombre, yaEnGrupo, motivo)
        if (texto.isNotEmpty()) linea(texto)
        if (acciones.any { it == CoordinadorDeGrupo.Accion.PedirEstado }) enviar(GrupoPaquetes.pedirEstado())
    }

    /**
     * Mientras el grupo farmea el equipo cada uno en su zona sin la bolsa común (v1.223, [PlanDeFarmeo.Modo.SOLO]): el botín va con «Quien
     * recoge, gana» («Quem pega, fica»: de quien más daño le hizo al monstruo), para que la pieza que cae en la zona de cada uno sea suya.
     * Al terminar, la regla que tengas elegida. Con la bolsa común (v1.371, [PlanDeFarmeo.Salida.enBolsaComun]) la regla no se cambia.
     */
    @Volatile var botinParaQuienLoRecoge = false

    private fun configEfectiva(): ConfigDeGrupo {
        val c = configDeGrupo
        val yo = miNombre
        val delante = c.lider.ifBlank { yo }
        val botin = c.botinComun && !botinParaQuienLoRecoge
        if (!c.compartido) return c.copy(lider = delante, misPersonajes = ConfigDeGrupo.unirNombres(listOf(yo), c.misPersonajes), botinComun = botin)
        // En dos teléfonos (v1.385): mientras lo lleva el otro, se sigue a su líder; y los de allá que están en el grupo son tuyos también.
        return c.copy(lider = grupo.enOtro.sigueA(c, estadoGrupo, ahora) ?: delante, cabeza = c.cabeza.ifBlank { delante }, botinComun = botin,
            misPersonajes = ConfigDeGrupo.unirNombres(listOf(yo), c.misPersonajes, grupo.enOtro.deAlla(c, estadoGrupo).map { it.nombre }),
            deAqui = ConfigDeGrupo.unirNombres(listOf(yo), c.deAqui))
    }

    /** A quién sigue ahora ([ConfigDeGrupo.lider]; en dos teléfonos, v1.385, puede ser el líder del otro). */
    private val liderAhora: String get() = (if (configDeGrupo.compartido) grupo.enOtro.sigueA(configDeGrupo, estadoGrupo, ahora) else null) ?: configDeGrupo.lider

    // ── El grupo en dos teléfonos (v1.385, [EntreTelefonos]) ─────────────────────────────────────
    /**
     * Quién lleva el grupo en el otro teléfono y, por eso, elige el mapa: su nombre; vacío mientras este todavía lo busca (nadie de aquí lo elige aún).
     * Null si lo lleva este teléfono o si el grupo no va en dos.
     */
    fun liderDelOtroTelefono(): String? {
        val c = configDeGrupo
        if (!c.compartido) return null
        return grupo.enOtro.sigueA(c, estadoGrupo, ahora) ?: "".takeIf { grupo.enOtro.loBusca(c, estadoGrupo, ahora) }
    }

    /** Qué le toca a este teléfono: seguir al otro, llevar el grupo (a lo suyo o del todo) o devolverlo ([QueLeToca]); null si el grupo no va en dos. */
    fun queLeToca(): QueLeToca? = grupo.enOtro.queLeToca(configDeGrupo, estadoGrupo, ahora)

    /** Los pilotos de los dos teléfonos van sincronizados por el wifi: [quien] va delante en el otro. Null, por turnos ([EntreTelefonos.sincronizar]). */
    fun sincronizadaCon(quien: String?) { if (configDeGrupo.compartido) grupo.enOtro.sincronizar(quien, ahora) }

    /** Lo que les falta a las cuentas de este teléfono de lo que va por turnos (la caza lo mira con la corona aquí); [hace], en qué anda. */
    fun loSuyoEntreTelefonos(que: LoSuyo, hace: String = "") { if (configDeGrupo.compartido) grupo.enOtro.alSaberLoSuyo(que, hace, ahora) }

    /** El grupo de los dos teléfonos no la deja entrar por su nivel: caza por su cuenta hasta que la deje. */
    fun fueraDelGrupoPorNivel(): Boolean = grupo.enOtro.fueraPorNivel(configDeGrupo, estadoGrupo, ahora)

    /** Los del grupo que van en el otro teléfono. */
    fun losDelOtroTelefono(): List<MiembroDeGrupo> = if (configDeGrupo.compartido) grupo.enOtro.deAlla(configDeGrupo, estadoGrupo) else emptyList()

    /**
     * «EXP en partes iguales» y «Bolsa común» como las tiene el juego, si las pone el otro teléfono (el que lleva el grupo siempre, o el que lo creó); null si
     * las pone este. Cada una, null si el juego todavía no la dijo.
     */
    fun reglasDelOtroTelefono(): Pair<Boolean?, Boolean?>? {
        val c = configDeGrupo; val e = estadoGrupo
        if (!c.compartido || !c.loLlevaElOtro || grupo.enOtro.creadoAqui || e?.enGrupo != true) return null
        return e.exp?.let { it == 1 } to e.itens?.let { it == 1 }
    }

    /** Cómo va, en palabras, para Cuentas y grupos y el diagnóstico; null si el grupo no va en dos teléfonos. */
    fun notaDelOtroTelefono(): EntreTelefonos.Nota? = if (configDeGrupo.compartido && miNombre.isNotBlank()) grupo.enOtro.nota(configEfectiva(), miNombre, estadoGrupo, ahora) else null

    /** Entró con el nombre y la contraseña: el juego la lleva hasta el líder; al llegar a su mapa, a cazar. */
    private fun alEntrarAlDeLosDos() {
        val m = Lugar.base(grupo.enOtro.mapaAlEntrar)
        if (m.isBlank() || m == mapaSinExtension() || noSeguirAlLider || enMandado || viajando || muerteMapa != null || esMapaDeCaza?.invoke(m) != true) return
        cazarAlLlegar = m; configAlLlegar = null
        CoordinadorDeGrupo.anotarListo(miNombre, -1)
    }

    /** Muerto o volviendo de morir (el grupo no lo sigue mientras tanto). */
    val muerto: Boolean get() = muerteMapa != null
    /** Viajando a un mapa para cazar (aún no llega). */
    val viajando: Boolean get() = cazarAlLlegar != null || canalPedido != null
    /** Viajando con una config que se guarda al llegar (la vuelta de la tienda o de la praça, una caza con lo que ignora…). */
    private val viajeConConfig: Boolean get() = cazarAlLlegar != null && configAlLlegar != null

    /** Qué la tiene ocupada, en palabras («en la tienda», «en la Praça de EXP»…); null = nada. */
    fun ocupacion(): String? = when {
        torreActiva?.terminado == false -> if (torreActiva?.adentro == true) "en la Torre sin Fin" else "yendo a la Torre sin Fin"
        pracaActiva?.terminado == false -> "en la ${pracaActiva?.praca?.nombre ?: "plaza"}"
        monedaActiva?.terminado == false -> if (monedaActiva?.adentro == true) "en la Sala de MVP" else "yendo a la Sala de MVP"
        refinoActivo?.terminado == false -> "en el refinador"
        purificacionActiva?.terminado == false -> "purificando minerales"
        armazemActivo?.terminado == false -> "en el almacén de la Kafra"
        mandado?.terminado == false -> "en la tienda"
        muerto -> "muerta"
        viajando -> "viajando"
        else -> null
    }

    /** El teletransporte al líder deja en su canal: anotarlo (el juego no lo pone en el nombre del mapa). */
    private fun anotarCanalDelLider() {
        val l = estadoGrupo?.lider ?: return
        if (l.online && !l.yo && (l.canal > 0 || "@c" in l.mapa)) canalDeViaje = Lugar.base(l.mapa) to Lugar.canal(l.mapa, l.canal)
    }

    /** Ir hasta el líder del grupo del juego (cae en su mapa y canal) y encender el bot al llegar a [mapa]. */
    fun irAlLiderYa(mapa: String) {
        if (paso != Paso.CAZANDO) return
        linea("Grupo: voy con el líder a $mapa.")
        anotarCanalDelLider()
        cazarAlLlegar = mapa.substringBefore('@'); configAlLlegar = null
        CoordinadorDeGrupo.anotarListo(miNombre, -1); enviar(GrupoPaquetes.irAlLider())
    }

    // ── Cupones ──────────────────────────────────────────────────────────────────────────────────
    private val cuponesPedidos = HashMap<String, String>()
    private var contadorCupon = 0

    /**
     * Canjea [codigo] como la ventana de cupones del juego (CZ 4100 {v:1, acao:resgatar, codigo, pedido});
     * la respuesta (ZC 4101) llega como [Evento.Cupon]. Devuelve el motivo si el código no es válido.
     */
    fun canjearCupon(codigo: String): String? {
        val limpio = codigo.filter { !it.isWhitespace() && it != '-' }.uppercase()
        if (limpio.length !in 4..32 || !limpio.all { it in 'A'..'Z' || it in '0'..'9' }) return "el código debe tener de 4 a 32 letras o números"
        if (paso != Paso.CAZANDO) return "no está conectado en un mapa"
        val pedido = "c${(ahora % 1_000_000)}-${ahora}-${++contadorCupon}".take(64)
        cuponesPedidos[pedido] = limpio
        linea("Cupón: canjeo «$limpio».")
        val b = org.json.JSONObject().put("v", 1).put("acao", "resgatar").put("codigo", limpio).put("pedido", pedido).toString().toByteArray(Charsets.UTF_8)
        val e = Escritor(4 + b.size).u16(4100).u16(4 + b.size)
        b.forEach { e.u8(it.toInt() and 0xff) }
        enviar(e.bytes())
        return null
    }

    private fun recibirCupon(t: String) {
        val o = try { org.json.JSONObject(t) } catch (e: Exception) { return }
        val v = o.optJSONObject("veredito") ?: return
        val codigo = cuponesPedidos.remove(v.optString("pedido")) ?: return
        val ok = v.optBoolean("ok")
        val premio = v.opt("premio")?.takeIf { it != org.json.JSONObject.NULL }?.let { p -> (p as? org.json.JSONObject)?.optString("rotulo")?.takeIf { it.isNotBlank() } ?: p.toString().take(120) }
        val texto = (v.optString("texto").takeIf { it.isNotBlank() && it != "null" } ?: if (ok) "canjeado" else (v.optString("motivo").ifBlank { "rechazado" })) + (premio?.let { " · premio: $it" } ?: "")
        linea("Cupón «$codigo»: " + (if (ok) "✓ " else "✕ ") + texto)
        alEvento(Evento.Cupon(codigo, ok, texto))
    }

    /** Movimiento local ya soportado por el cliente, nunca cambia mapa ni canal. Solo tramos cortos transitables. */
    fun puedeMoverPase(lugar: String, destino: Pair<Int, Int>): Boolean {
        if (paso != Paso.CAZANDO || enMandado || muerto || viajando || mapaConCanal != lugar) return false
        val desde = posicionPase ?: return false
        val cas = casillasDeAqui() ?: return false
        if (!cas.sePisa(destino.first, destino.second)) return false
        val camino = Camino.buscar(cas, desde, destino, maxNodos = 128) ?: return false
        return camino.size in 1..6
    }
    fun moverPase(lugar: String, destino: Pair<Int, Int>): Boolean {
        if (!puedeMoverPase(lugar,destino)) return false
        enviar(TiendaPaquetes.mover(destino.first,destino.second))
        return true
    }

    private var manualUltimoEnvio = 0L
    private var manualObjetivo = 0L
    private var manualOrigen: Pair<Int,Int>? = null
    private var manualDestino: Pair<Int,Int>? = null
    private var manualDesde: Pair<Int,Int>? = null
    private var manualMovimientos = 0
    private var manualConfirmados = 0
    private var manualAtaques = 0
    private val manualVisitados = linkedSetOf<Pair<Int,Int>>()
    private val manualBloqueados = linkedSetOf<Pair<Int,Int>>()
    fun evidenciaManual(): String = "movimientos pedidos $manualMovimientos, cambios de posición anunciados $manualConfirmados, ataques pedidos $manualAtaques"
    private fun moverManual(destino: Pair<Int,Int>, desde: Pair<Int,Int>) {
        enviar(TiendaPaquetes.mover(destino.first,destino.second))
        manualDestino=destino; manualDesde=desde; manualMovimientos++; manualUltimoEnvio=ahora
    }
    /** Piloto de combate básico: no selecciona jugadores ni otras especies. No envía nada sin pausa confirmada. */
    fun cazarManualPase(lugar: String, mob: Int): String {
        if (paso != Paso.CAZANDO || !conectada || enMandado || muerto || viajando || mapaConCanal != lugar || botLigado != false)
            return "sin condiciones de combate manual"
        val desde = posicion ?: return "sin coordenadas"
        val cas = casillasDeAqui() ?: return "esperando mapa transitable"
        if (ahora - manualUltimoEnvio < 1800) return "esperando respuesta"
        manualDestino?.let { destino ->
            if (desde != manualDesde && posicionPaseEn >= manualUltimoEnvio) {
                manualConfirmados++; manualVisitados += desde; manualDestino = null
            } else if (ahora - manualUltimoEnvio < 4_000) return "esperando posición tras mover a $destino"
            else { manualBloqueados += destino; manualDestino = null }
        }
        val origen = manualOrigen ?: desde.also { manualOrigen=it; manualVisitados += it }
        val visibles = entidades.values.filter { it.tipo == 5 && it.especie == mob && it.gid > 0 &&
            maxOf(kotlin.math.abs(it.x-desde.first),kotlin.math.abs(it.y-desde.second)) <= 12 }
            .sortedWith(compareBy<Entidad> { if (it.gid == manualObjetivo) 0 else 1 }
                .thenBy { maxOf(kotlin.math.abs(it.x-desde.first),kotlin.math.abs(it.y-desde.second)) })
        for (e in visibles) {
            val distancia = maxOf(kotlin.math.abs(e.x-desde.first),kotlin.math.abs(e.y-desde.second))
            val camino = Camino.buscar(cas, desde, e.x to e.y, cerca=1, maxNodos=512) ?: continue
            if (distancia <= 1 && camino.isEmpty()) {
                enviar(TiendaPaquetes.atacar(e.gid)); manualObjetivo=e.gid; manualUltimoEnvio=ahora; manualAtaques++
                return "ataque básico a #${e.especie} (entidad ${e.gid})"
            }
            val destino = camino.take(4).lastOrNull() ?: continue
            if (destino == desde || destino in manualBloqueados) continue
            moverManual(destino,desde)
            manualObjetivo=e.gid
            return "acercándose a #${e.especie}"
        }
        manualObjetivo=0
        // Explorar localmente, sin teletransportar ni salir del radio del ensayo.
        for ((dx,dy) in listOf(4 to 0,0 to 4,-4 to 0,0 to -4,3 to 3,-3 to 3,-3 to -3,3 to -3)) {
            val destino = (desde.first+dx) to (desde.second+dy)
            if (destino in manualVisitados || destino in manualBloqueados || !cas.sePisa(destino.first,destino.second) ||
                maxOf(kotlin.math.abs(destino.first-origen.first),kotlin.math.abs(destino.second-origen.second)) > 12) continue
            val camino = Camino.buscar(cas,desde,destino,maxNodos=128) ?: continue
            if (camino.size !in 1..6) continue
            moverManual(destino,desde)
            return "exploración local a $destino, sin objetivo visible"
        }
        return "sin objetivo visible alcanzable ni ruta de exploración nueva (${entidades.size} entidades)"
    }
    fun reiniciarCazaManual() {
        manualUltimoEnvio=0; manualObjetivo=0; manualOrigen=null; manualDestino=null; manualDesde=null
        manualMovimientos=0; manualConfirmados=0; manualAtaques=0; manualVisitados.clear(); manualBloqueados.clear()
    }

    /** En grupo: adelantarse (tanque, cuerpo a cuerpo) o mantener distancia (a distancia, apoyo). */
    fun preferenciaDeGrupo(avanzar: Boolean) {
        if (paso != Paso.CAZANDO) return
        enviar(GrupoPaquetes.accion(org.json.JSONObject().put("acao", "preferencias").put("aproximacao", if (avanzar) "avancar" else "segurar")))
    }

    /** Solo durante la prueba voluntaria de canal. No altera pertenencia ni reglas del grupo. */
    var pruebaCanalPase = false
    var canalesPase: Pair<String,List<Canales.Canal>>? = null
        private set
    fun pedirCanalesPase() {
        if (paso != Paso.CAZANDO || viajando || enMandado) return
        canalesPase = null
        enviar(Armar.czPedirCanales(mapaSinExtension()))
    }

    private fun ticGrupo() {
        grupo.config = configEfectiva()
        // Cazando y sin viaje pendiente: lista para que el líder la invite, aunque el último viaje no haya llegado a ningún mapa (v1.210).
        if (!viajando && muerteMapa == null && !configDeGrupo.independiente) CoordinadorDeGrupo.anotarQuieto(miNombre, ahora)
        // Un viaje que lleva su config (la vuelta de la tienda o de la praça) también ocupa: seguir al líder lo cambiaba de destino
        // y tiraba esa config (las pociones compradas nunca llegaban a las listas del bot). Primero llega y la guarda; después el
        // grupo lo lleva con el líder.
        val ocupado = enMandado || canalPedido != null || muerteMapa != null || turnoDePraca != null || viajeConConfig
        for (a in grupo.tic(ahora, miNombre, mapaConCanal, estadoGrupo, ocupado, seguirAlLider = !noSeguirAlLider, trabado = torreActiva?.terminado == false)) {
            // Yendo a la Torre o adentro (v1.222) los 4 van juntos y el grupo queda trabado: nada de seguir, llamar, invitar, sacar, salir
            // ni pasar la corona (un grupo que cambia no puede entrar); solo pedir el estado.
            if (torreActiva?.terminado == false && a != CoordinadorDeGrupo.Accion.PedirEstado) continue
            if (pruebaCanalPase && (a is CoordinadorDeGrupo.Accion.IrAlLider || a is CoordinadorDeGrupo.Accion.ViajarAlLider || a == CoordinadorDeGrupo.Accion.Llamar)) continue
            // El líder está en su praça (solo suya): no se le sigue; se sigue cazando aquí hasta que salga.
            if ((a is CoordinadorDeGrupo.Accion.IrAlLider || a is CoordinadorDeGrupo.Accion.ViajarAlLider) && CoordinadorDeGrupo.estaEnPraca(liderAhora)) continue
            val enDos = grupo.config.compartido
            when (a) {
            CoordinadorDeGrupo.Accion.PedirEstado -> enviar(GrupoPaquetes.pedirEstado())
            is CoordinadorDeGrupo.Accion.Crear -> {
                // Como la ventana de grupo del juego (privado con contraseña); con cada nombre, el segundo pedido con el paquete clásico. Lo que
                // conteste el juego llega en ZC_RAGIDLE_LFG_RESULTADO o en ZC_ACK_MAKE_GROUP ([alCrearElGrupo]; v1.285).
                if (a.comoElJuego) {
                    // v1.267: con el azar criptográfico; en dos teléfonos (v1.385), la que elegiste: con ella entra el otro.
                    val senha = if (enDos) grupo.config.contrasena else (100000..999999).random(AzarSeguro.random).toString()
                    linea("Grupo: creo el grupo privado «${a.nombre}» " + if (enDos) "con la contraseña que elegiste; el otro teléfono entra con ella." else "(como la ventana del juego).")
                    grupo.creadoConContrasena(senha)
                    enviar(GrupoPaquetes.crearComoElJuego(a.nombre, senha, if (enDos) grupo.config.rangoEntreDos else grupo.config.diferenciaEntrada ?: CoordinadorDeGrupo.DIFERENCIA_MAX))
                } else { linea("Grupo: el juego no creó el grupo «${a.nombre}»; pruebo con el paquete clásico."); enviar(GrupoPaquetes.crear(a.nombre)) }
            }
            is CoordinadorDeGrupo.Accion.ReglaBotin -> { linea("Grupo: botín " + (if (a.comun) "en Bolsa común." else "con «Quien recoge, gana» (de quien más daño le hace al monstruo).")); enviar(GrupoPaquetes.reglaBotin(a.comun)) }
            CoordinadorDeGrupo.Accion.LlamarAlViajar -> { linea("Grupo: activo «llamar al grupo al viajar» del juego."); enviar(GrupoPaquetes.reglaLlamarAlViajar(true)) }
            is CoordinadorDeGrupo.Accion.Invitar -> { if (!a.otraVez) linea("Grupo: invito a ${a.nombre}."); CoordinadorDeGrupo.anotarInvitacion(a.nombre, System.currentTimeMillis()); enviar(GrupoPaquetes.invitar(a.nombre)) }
            is CoordinadorDeGrupo.Accion.ReglaDiferencia -> { linea("Grupo: solicito diferencia de entrada de ${a.niveles} niveles; pendiente de confirmación del juego."); enviar(GrupoPaquetes.reglaDiferencia(a.niveles)); enviar(GrupoPaquetes.pedirEstado()) }
            is CoordinadorDeGrupo.Accion.ReglaExp -> { linea("Grupo: EXP " + (if (a.repartir) "en partes iguales." else "para quien mata.")); enviar(GrupoPaquetes.reglaExp(a.repartir)) }
            is CoordinadorDeGrupo.Accion.Expulsar -> {
                linea("Grupo: saco a ${a.nombre} del grupo (${a.porque}); ${a.paraQue}."); enviar(GrupoPaquetes.expulsar(a.cuenta, a.nombre)); enviar(GrupoPaquetes.pedirEstado())
                if (!a.entroSolo) alEvento(Evento.SacadoDelGrupo(a.nombre))
            }
            is CoordinadorDeGrupo.Accion.AvisoNivel -> linea("Grupo: ${a.texto}")
            is CoordinadorDeGrupo.Accion.SalirDelGrupo -> {
                linea("Grupo: salgo del grupo (${a.porque})" + (if (a.alDelLider) " para entrar al de tu líder." else "."))
                enviar(GrupoPaquetes.salir()); enviar(GrupoPaquetes.pedirEstado())
            }
            is CoordinadorDeGrupo.Accion.PonerContrasena -> {
                linea(if (a.porPublico) "Grupo: está en «Público» y así entra cualquiera por el Buscador de Grupos: lo paso a «Privado», con contraseña. Tus personajes entran igual."
                    else if (enDos) "Grupo: le pongo la contraseña que elegiste: con ella entran las cuentas del otro teléfono."
                    else "Grupo: le pongo contraseña al grupo para que tus personajes entren directo (sin depender de la invitación).")
                grupo.contrasenaPuesta(a.senha)
                enviar(GrupoPaquetes.contrasena(a.senha)); enviar(GrupoPaquetes.listarGrupos())
                if (a.porPublico) enviar(GrupoPaquetes.pedirEstado())
            }
            // El juego lo sigue mostrando en «Público» (v1.379): fuera del Buscador de Grupos, solo entra quien invita el líder.
            CoordinadorDeGrupo.Accion.CerrarGrupo -> {
                linea("Grupo: el juego lo sigue mostrando en «Público»; lo paso a «Cerrado»: solo entra quien invita su líder.")
                enviar(GrupoPaquetes.cerrar()); enviar(GrupoPaquetes.pedirEstado())
            }
            CoordinadorDeGrupo.Accion.PedirListaDeGrupos -> enviar(GrupoPaquetes.listarGrupos())
            is CoordinadorDeGrupo.Accion.BuscarElGrupo -> enviar(GrupoPaquetes.listarGrupos(a.filtros))
            is CoordinadorDeGrupo.Accion.PedirCorona -> {
                linea("Grupo: ${a.de}, que lleva el grupo en el otro teléfono, lleva 15 minutos fuera del juego: pido la corona hasta que vuelva.")
                enviar(GrupoPaquetes.pedirCorona()); enviar(GrupoPaquetes.pedirEstado())
            }
            is CoordinadorDeGrupo.Accion.EntrarAlGrupo -> {
                linea(if (enDos) "Grupo: entro al grupo «${grupo.config.nombre}» con su contraseña."
                    else "Grupo: entro directo al grupo de ${a.lider} (" + (if (a.senha.isEmpty()) "es público" else "con su contraseña") + ").")
                CoordinadorDeGrupo.anotarEntradaDirecta(miNombre, System.currentTimeMillis())
                enviar(GrupoPaquetes.entrar(a.grupoId, a.senha)); enviar(GrupoPaquetes.pedirEstado())
            }
            CoordinadorDeGrupo.Accion.RecibirInvitaciones -> {
                linea("Grupo: tengo apagadas las invitaciones de grupo del juego («No recibir» en Grupo › Ajustes): así ${configDeGrupo.lider} no me puede invitar. " +
                    "Las enciendo (solo acepto las de tu líder; las de los demás las rechazo).")
                enviar(GrupoPaquetes.recibirInvitaciones(true)); enviar(GrupoPaquetes.pedirEstado())
            }
            is CoordinadorDeGrupo.Accion.SoltarInvitacion -> {
                linea("Grupo: el juego dice que tengo una invitación sin contestar (se perdió en un cambio de mapa) y por eso rebota las de ${configDeGrupo.lider}; " +
                    (if (a.aceptar) "acepto la de su grupo." else "la contesto para soltarla."))
                enviar(GrupoPaquetes.aceptar(a.grid, a.aceptar)); enviar(GrupoPaquetes.pedirEstado())
            }
            is CoordinadorDeGrupo.Accion.PasarCorona -> { linea("Grupo: le paso la corona a ${a.nombre} " + (if (!enDos) "(es el líder elegido)." else if (grupo.config.esDeAqui(a.nombre)) "(va delante en este teléfono)." else "(le toca al otro teléfono).")); enviar(GrupoPaquetes.pasarCorona(a.cuenta)); enviar(GrupoPaquetes.pedirEstado()) }
            CoordinadorDeGrupo.Accion.Llamar -> { linea("Grupo: llamo al grupo a ${mapaSinExtension()}."); enviar(GrupoPaquetes.llamar()) }
            is CoordinadorDeGrupo.Accion.ViajarAlLider -> if (configDeGrupo.liderExterno) {
                linea("Grupo: sigo a ${configDeGrupo.lider} hasta ${a.lugar}.")
                viajarYCazar(a.lugar, null)
            } else if (esMapaDeCaza?.invoke(a.lugar) == false) Unit else {
                linea(if (enDos) "Grupo: viajo a ${a.lugar} con los de este teléfono." else "Grupo: el teletransporte al líder no funciona; viajo a ${a.lugar} directamente.")
                viajarYCazar(a.lugar, null)
            }
            is CoordinadorDeGrupo.Accion.Aviso -> linea("Grupo: ${a.texto}")
            is CoordinadorDeGrupo.Accion.IrAlLider -> if (!configDeGrupo.liderExterno && esMapaDeCaza?.invoke(a.mapa) == false) Unit else {
                linea("Grupo: el líder caza en ${a.mapa}; voy con él.")
                anotarCanalDelLider()
                cazarAlLlegar = a.mapa; configAlLlegar = null
                CoordinadorDeGrupo.anotarListo(miNombre, -1); enviar(GrupoPaquetes.irAlLider())
            }
            }
        }
    }

    // ── Muerte: volver al punto de guardado y a cazar ─────────────────────────────────────────────
    /** Tras morir: vuelve a la ciudad (si el servidor no lo hizo) y luego a cazar. */
    var volverTrasMorir = true
    /** La app puede cambiar a dónde volver (un mapa más seguro); null = al mismo. */
    var destinoTrasMorir: ((String) -> String?)? = null
    /**
     * Y con qué config cazar en ese otro mapa (null = con la de ahora): p. ej. sin los monstruos que se ignoraban para buscar un
     * objeto en el mapa que deja, que eran los de ese mapa (v1.212). Solo se pide si [destinoTrasMorir] dio otro mapa.
     */
    var configTrasMorir: ((String) -> org.json.JSONObject?)? = null
    private var hp: Long = -1
    /** El HP máximo (PAR 6), para no quitarse una pieza a encajar con el HP bajo (v1.200). */
    private var hpMax: Long = -1
    private var muerteMapa: String? = null
    private var muerteEn = 0L
    private var reinicioEnviado = false
    private var reinicioEn = 0L
    private var reinicios = 0
    private var volverEn = 0L

    private fun revisarMuerte() {
        val m = muerteMapa ?: return
        if (hp <= 0) {
            // En la Torre no se vuelve al punto de guardado (v1.222): quien cae espera a que lo levanten o termine el piso (el servidor lo
            // levanta con HP y SP llenos). Pedirlo la sacaría de la subida.
            if (torreActiva?.adentro == true || Torre.esMapaDeLaTorre(mapa.removeSuffix(".gat"))) {
                if (!torreCaidoAvisado) { torreCaidoAvisado = true; linea("Caí en la Torre: espero a que me levanten o termine el piso (ahí no se vuelve al punto de guardado).") }
                return
            }
            // En grupo con alguien vivo cerca, se espera más: el sacerdote puede resucitarte (no pierdes el viaje).
            val conQuienMeReviva = estadoGrupo?.let { g -> g.enGrupo && g.miembros.any { !it.yo && it.online && it.vivo && it.lugar == mapaConCanal } } == true
            // El pedido se repite cada 30 s: si se perdió (la conexión callada), quedaba caído para siempre.
            if ((!reinicioEnviado && ahora - muerteEn > (if (conQuienMeReviva) 25_000 else 8_000)) || (reinicioEnviado && ahora - reinicioEn > 30_000)) {
                reinicioEnviado = true; reinicioEn = ahora
                reinicios++
                // En la Sala de MVP (v1.335) la ventana del juego ofrece revivir pagando o «Sair da sala» (CZ_RAGIDLE_RENASCER): se pide salir
                // con ese botón y, si sigue adentro, se alterna con el pedido de siempre. Nunca se contesta la confirmación de pagar.
                if (monedaActiva?.adentro == true && reinicios % 2 == 1) {
                    linea("Sala de MVP: sigo caído; pido salir de la sala (no pago por revivir).")
                    enviar(Armar.czRenascer())
                } else {
                    linea("Sigo caído: pido volver al punto de guardado.")
                    enviar(Escritor(3).u16(0x00b2).u8(0).bytes())
                }
            }
            return
        }
        torreCaidoAvisado = false
        // Murió a mitad de un encaje: primero se vuelve a poner la pieza y después vuelve a cazar (v1.200: antes, con el encaje como
        // mandado, se olvidaba la vuelta y se quedaba en el punto de guardado).
        if (encajeActivo?.terminado == false) return
        if (!volverTrasMorir || enMandado) { muerteMapa = null; return }
        // Murió adentro de su praça: la visita ya la manda de vuelta a su mapa de caza (no a la praça).
        if (pracaActiva?.mapaPraca?.let { Lugar.base(it) == Lugar.base(m) } == true) { muerteMapa = null; volverEn = 0; return }
        if (volverEn == 0L) { volverEn = ahora + 5_000; return }
        if (ahora < volverEn) return
        muerteMapa = null; volverEn = 0
        // En grupo (no siendo el líder): con el líder, a su mapa y su canal, no por mi cuenta.
        val cg = configEfectiva()
        val jefe = estadoGrupo?.takeIf { it.enGrupo }?.lider
        // (No si el líder está en su praça: ahí no se entra en grupo; se vuelve a cazar donde estaba.)
        // (Ni si el líder está en una ciudad: ahí su bot no se enciende y se quedaba parado hasta que el líder volviera.)
        // (Ni en su prueba de clase sola ([noSeguirAlLider]): vuelve adonde murió, no con el líder.)
        if (cg.activo && !cg.soyLider(miNombre) && !noSeguirAlLider && jefe != null && !jefe.yo && jefe.online && jefe.vivo && jefe.nombre.equals(cg.lider, ignoreCase = true) &&
            jefe.lugar != mapaConCanal && !CoordinadorDeGrupo.estaEnPraca(jefe.nombre) && esMapaDeCaza?.invoke(Lugar.base(jefe.mapa)) != false) {
            linea("Reviví: vuelvo con el líder (${jefe.nombre}) a ${Lugar.base(jefe.mapa)}.")
            anotarCanalDelLider(); cazarAlLlegar = Lugar.base(jefe.mapa); configAlLlegar = null
            grupo.acabaDeLlegar(ahora)
            CoordinadorDeGrupo.anotarListo(miNombre, -1); enviar(GrupoPaquetes.irAlLider())
            return
        }
        val destino = destinoTrasMorir?.invoke(m) ?: m
        linea("Reviví: vuelvo a cazar en $destino" + (if (destino != m) " (en $m morí: elijo uno más seguro)" else "") + ".")
        viajarYCazar(destino, if (destino != m) configTrasMorir?.invoke(destino) else null)
    }

    /** La pone la app: baja y guarda los mapas de casillas para caminar hasta un NPC. */
    var fuenteDeCasillas: FuenteDeCasillas? = null
    /** Por dónde se camina aquí: las casillas del terreno que carga el cliente (v1.344: «mag_dun02_p» no tiene las suyas). */
    private fun casillasDeAqui(): MapaDeCasillas? = fuenteDeCasillas?.casillas(Lugar.base(terreno))

    /** Ponerse el objeto de la mochila [indice] en [donde] (p. ej. la munición en [Municion.RANURA]). */
    fun ponerse(indice: Int, donde: Int) {
        // Una pieza rota no entra hasta repararla (v1.218): el pedido se perdería y la revisión del equipo lo repetiría.
        mochila.objeto(indice)?.takeIf { it.danada }?.let { avisarRota(it); return }
        if (paso == Paso.CAZANDO && refinoActivo?.terminado != false && encajeActivo?.terminado != false) enviar(TiendaPaquetes.ponerse(indice, donde))
    }

    /**
     * Lo que el servidor no dejó ponerse (objeto → cuántas veces seguidas y cuándo la última; v1.346). La app solo pide ponerse lo que los
     * datos del juego dicen que su clase y su nivel pueden usar; si aun así el servidor dice que no, puede ser algo pasajero (un estado que
     * no deja cambiarse de equipo) o algo que los datos no saben. Por lo primero, las primeras negativas no frenan nada: la caza reintenta
     * como siempre. Por lo segundo, desde la tercera seguida se espera cada vez más ([esperaTrasRechazos]) en lugar de pedirlo cada hora
     * para siempre. Se olvida al ponérselo y al cambiar de clase.
     */
    private val rechazadasAlPonerse = java.util.concurrent.ConcurrentHashMap<Int, Pair<Int, Long>>()

    /** ¿Hay que esperar para volver a pedir ponerse [itemId], por las negativas seguidas del servidor ([esperaTrasRechazos])? */
    fun rechazadoAlPonerse(itemId: Int, ahoraMs: Long): Boolean =
        rechazadasAlPonerse[itemId]?.let { (veces, cuando) -> ahoraMs - cuando < esperaTrasRechazos(veces) } == true

    /** El servidor puso lo del [indice] de la mochila en [ranura]. */
    private fun sePuso(indice: Int, ranura: Long) {
        mochila.objeto(indice)?.let { rechazadasAlPonerse.remove(it.itemId) }
        mochila.puesto(indice, ranura); avisarMochila()
    }

    /**
     * El servidor contestó que no a ponerse lo del [indice] de la mochila: se dice con su nombre (antes, su número) y se recuerda.
     * [resultado], el del paquete: 1, no se puede; 2, le falta nivel.
     */
    private fun noSePudoPoner(indice: Int, resultado: Int) {
        val id = mochila.objeto(indice)?.itemId
        if (id != null) rechazadasAlPonerse.merge(id, 1 to ahora) { antes, _ -> (antes.first + 1) to ahora }
        linea(DirectorDeEquipo.avisoDeRechazo(id, datosDelJuego, DirectorDeEquipo.claseDe(claseActual), nivelBase, porNivel = resultado == 2))
    }

    /** Las piezas rotas ya avisadas (por índice; v1.218): se dice una vez, y otra si se repara y se vuelve a romper. */
    private val rotasAvisadas: MutableSet<Int> = java.util.concurrent.ConcurrentHashMap.newKeySet()
    private fun avisarRota(o: EnMochila) {
        if (!rotasAvisadas.add(o.indice)) return
        val nombre = datosDelJuego?.objeto(o.itemId)?.nombre ?: "La pieza ${o.itemId}"
        linea("$nombre está rota (el juego la quitó y no deja ponérsela): repárala con el NPC Conserto o con el Consertar Arma de un Ferreiro.")
    }

    /**
     * La Culinária (v1.209), en cada tic de caza: come la comida que le falta y cocina con lo que lleva, una cosa a la vez (tras usar
     * algo espera 3 s; tras usar un kit, su lista y el resultado). Solo con el bot cazando y la conexión estable, fuera de mandados.
     */
    private fun ticCocina() {
        val k = cocina
        k.cocinando?.let { seguirCocinando(it); return }
        val c = culinaria ?: return
        if (!protocoloEstable || botLigado != true || pausadoPorTi || enMandado || muerto || viajando || ahora - k.ultimoUso < 3_000) return
        // ¿Puso su efecto lo que comió? Si en 15 s no, esa comida no se vuelve a probar en 30 min (no se come todas por nada).
        k.comiendo?.let { (id, desde) ->
            val efst = Culinaria.COMIDAS[id]?.let { Culinaria.EFST[it.atributo] }
            when {
                efst != null && estadosActivos.containsKey(efst) -> { k.comiendo = null; k.comidas++ }
                ahora - desde > 15_000 -> {
                    k.comiendo = null; k.noAhora[id] = ahora + 30 * 60_000L
                    linea("Cocina: ${c.nombreDe(id)} no puso su efecto; no la vuelvo a comer en 30 min.")
                }
                else -> return
            }
        }
        val bolsa = mochila.todo()
        Culinaria.queComer(bolsa, estadosActivos.keys, c.usa, k.noAhora.filterValues { it > ahora }.keys)?.let { o ->
            if (usarObjeto(o.indice)) {
                k.comiendo = o.itemId to ahora; k.ultimoUso = ahora
                linea("Cocina: como ${c.nombreDe(o.itemId)} (${Culinaria.COMIDAS[o.itemId]?.texto}, 20 min).")
            }
            return
        }
        if (ahora - k.ultimaCocina < 30_000 || ahora < k.pausaHasta) return
        val a = atributos ?: return
        val plan = Culinaria.queCocinar(bolsa, c.recetas, c.usa, nivelBase, a.dex, a.luk, c.reservados) ?: return
        val antes = plan.receta.ingredientes.keys.associateWith { mochila.cantidad(it) }
        if (usarObjeto(plan.kit.indice)) {
            k.cocinando = EstadoDeCocina.Cocinando(plan, ahora, antes); k.ultimaCocina = ahora; k.ultimoUso = ahora
            linea("Cocina: voy a cocinar ${c.nombreDe(plan.receta.comida)} con ${c.nombreDe(plan.kit.itemId)} (chance ~${plan.chance} %).")
        }
    }

    /**
     * Los Fragmentos de Catalizador de Runa (v1.291): con 20 o más, usa uno (el doble clic del juego) y el servidor los cambia por un
     * Catalizador. Con la conexión estable, fuera de mandados y viajes, y 3 s después de usar otra cosa (comparte la espera con la Cocina).
     */
    private fun ticFragmentos() {
        if (!protocoloEstable || enMandado || muerto || viajando || ahora - cocina.ultimoUso < 3_000) return
        if (fragmentos.tic(ahora, mochila.todo(), { usarObjeto(it.indice) }) { linea(it) }) cocina.ultimoUso = ahora
    }

    /**
     * Lo que sube el botín (v1.232, [BonoDeDrop]), en cada tic de caza: con la salida a farmear en su mapa, si no hay ya un bono puesto. Como la
     * Culinária: con el bot cazando y la conexión estable, fuera de mandados, y 3 s después de usar otra cosa (comparten la espera).
     */
    private fun ticBonoDeDrop() {
        if (ahora - textoDelBonoEn >= 5_000) {
            textoDelBonoEn = ahora
            textoDelBono = BonoDeDrop.texto(mochila.todo(), estadosActivos.keys, bonoDeDrop.puesto, bonoDeDrop.pausados(ahora), when {
                !quiereBonoDeDrop -> frenoDelBono ?: "no está cazando por el equipo"
                botLigado != true || pausadoPorTi || enMandado || muerto || viajando -> "ahora no está cazando"
                !protocoloEstable -> "espera a que la conexión lleve un minuto estable"
                else -> null
            })
        }
        if (!protocoloEstable || botLigado != true || pausadoPorTi || enMandado || muerto || viajando || ahora - cocina.ultimoUso < 3_000) return
        if (bonoDeDrop.tic(ahora, quiereBonoDeDrop, mochila.todo(), estadosActivos.keys, { usarObjeto(it.indice) }) { linea(it) }) cocina.ultimoUso = ahora
    }

    /**
     * Los objetos de EXP (v1.264), en cada tic de caza: adentro de la Plaza de EXP o cazando en el mapa que más EXP le da ([mapaDeMasExp]),
     * con el bot cazando y fuera de otros mandados. Comparte con la Cocina y la Goma los 3 s de espera entre un uso y otro. Fuera de esos
     * lugares no usa nada, pero sigue mirando si el último quedó puesto.
     */
    private fun ticBonoDeExp() {
        if (!protocoloEstable || ahora - cocina.ultimoUso < 3_000) return
        val enPlaza = pracaActiva?.let { !it.terminado && it.fase == MandadoDePraca.Fase.DENTRO && it.praca.id == "exp" } == true
        val puede = botLigado == true && !pausadoPorTi && !muerto && !viajando && (!enMandado || enPlaza)
        val mapa = mapaDeMasExp
        val lugar = when {
            !puede -> null
            enPlaza -> BonoDeExp.Lugar.PLAZA
            mapa != null -> BonoDeExp.Lugar.MAPA
            else -> null
        }
        val donde = if (lugar == BonoDeExp.Lugar.PLAZA) "en la Plaza de EXP" else "en ${mapa ?: "este mapa"}, el que más EXP da"
        if (bonoExp.tic(ahora, lugar, donde, expBaseSirve, expClaseSirve, mochila.todo(), estadosActivos.keys, { usarObjeto(it.indice) }) { linea(it) })
            cocina.ultimoUso = ahora
    }

    /**
     * Las pociones de velocidad (v1.341), en cada tic de caza: con el bot cazando, en su mapa o adentro de la Plaza de EXP. Comparte los 3 s de
     * espera entre un uso y otro con la Cocina, la Goma y los objetos de EXP.
     */
    private fun ticVelocidad() {
        if (!protocoloEstable || ahora - cocina.ultimoUso < 3_000) return
        val enPlaza = pracaActiva?.let { !it.terminado && it.fase == MandadoDePraca.Fase.DENTRO } == true
        val puede = botLigado == true && !pausadoPorTi && !muerto && !viajando && (!enMandado || enPlaza)
        // Adentro de la plaza la visita cuenta como mandado y [usarObjeto] no manda nada: lo que hace falta ya lo miró [puede].
        fun tomar(o: EnMochila): Boolean {
            val aid = login?.aid ?: return false
            if (paso != Paso.CAZANDO || !conectada) return false
            enviar(TiendaPaquetes.usarObjeto(o.indice, aid))
            return true
        }
        if (pocionVelocidad.tic(ahora, velocidad?.sin(velocidadQueNoSirve), puede, mochila.todo(), estadosActivos.keys, ::tomar) { linea(it) }) cocina.ultimoUso = ahora
    }

    /** Llegó la lista de la cocina: se elige la receta del plan; si no está, se cancela (el kit ya se gastó) y no cocina en 1 h. */
    private fun listaDeCocina(ids: List<Int>) {
        val p = cocina.cocinando?.takeIf { it.elegidaEn == 0L } ?: return
        val comida = p.plan.receta.comida
        if (comida in ids) {
            p.antes = mochila.cantidad(comida); p.elegidaEn = ahora
            enviar(Culinaria.elegir(comida))
        } else {
            enviar(Culinaria.elegir(-1))
            terminarCocina(p, null, "no estaba en la lista de recetas (traía ${ids.size})")
            pausarCocina(3_600_000L)
        }
    }

    /**
     * Un intento sin resultado (el kit ya se gastó): sin cocinar [base] y, si se repite seguido, el triple cada vez, hasta 24 h (v1.211: antes
     * 10 min o 1 h siempre, y un servidor que no contestaba se llevaba un kit cada vez).
     */
    private fun pausarCocina(base: Long) {
        val k = cocina
        val n = ++k.seguidasSinResultado
        var espera = base
        repeat(n - 1) { espera = (espera * 3).coerceAtMost(24 * 3_600_000L) }
        k.pausaHasta = ahora + espera
        if (n >= 2) linea("Cocina: $n intentos seguidos sin resultado; no cocino en ${espera / 60_000} min.")
    }

    /** La cocina en curso: sale si aparece la comida; si en 5 s no, se quemó (se fueron los ingredientes) o no la hizo. */
    private fun seguirCocinando(p: EstadoDeCocina.Cocinando) {
        if (p.elegidaEn == 0L) {
            if (ahora - p.desde > 10_000) { terminarCocina(p, null, "no llegó la lista de recetas"); pausarCocina(10 * 60_000L) }
            return
        }
        if (mochila.cantidad(p.plan.receta.comida) > p.antes) { terminarCocina(p, true, "salió"); return }
        if (ahora - p.elegidaEn < 5_000) return
        val gastados = p.ingredientes.any { (id, n) -> mochila.cantidad(id) < n }
        if (gastados) terminarCocina(p, false, "se quemó")
        else { terminarCocina(p, null, "el servidor no la hizo"); pausarCocina(10 * 60_000L) }
    }

    private fun terminarCocina(p: EstadoDeCocina.Cocinando, salio: Boolean?, porque: String) {
        val k = cocina
        k.cocinando = null
        k.ultimo = EstadoDeCocina.Intento(p.plan.receta.comida, salio, ahora, porque)
        if (salio != null) { k.intentos++; if (salio) k.salieron++; k.seguidasSinResultado = 0 }
        val n = culinaria?.nombreDe ?: { id: Int -> "objeto $id" }
        linea("Cocina: ${n(p.plan.receta.comida)}: $porque.")
        when (salio) {
            true -> k.seguidasMal = 0
            false -> if (++k.seguidasMal >= 3) {
                k.seguidasMal = 0; k.pausaHasta = ahora + 3_600_000L
                linea("Cocina: 3 quemadas seguidas; no cocino en 1 h.")
            }
            null -> {}
        }
    }

    /** Usa el objeto de la mochila [indice] (CZ_USE_ITEM2, como el cliente: índice y el id del personaje), p. ej. abrir un baú. */
    fun usarObjeto(indice: Int): Boolean {
        val aid = login?.aid ?: return false
        if (paso != Paso.CAZANDO || !conectada || enMandado || muerto || viajando) return false
        enviar(TiendaPaquetes.usarObjeto(indice, aid))
        return true
    }

    /** Empieza un mandado de tienda (vender y comprar). Si ya hay uno en curso, no hace nada. */
    /** Empieza la compra; false si no podía (no está cazando, ya tiene un mandado, muerta o viajando). */
    fun irDeCompras(m: MandadoDeTienda): Boolean {
        if (paso != Paso.CAZANDO || enMandado || muerto || viajando) return false
        mandado = m
        m.tic(manos)
        return true
    }
    /** Cada cuánto pide las misiones (más seguido mientras el piloto hace una). */
    var intervaloMisiones = 120_000L
    /** El canal nuevo de misiones (4111). */
    private val misionesV2 = EstadoMisionesV2()
    private var v2Pedido = false
    private var v2Probado = false
    private var v2Anotado = false
    /** Cuándo se pidió el canal nuevo por última vez (para no esperarlo para siempre si el servidor no contesta). */
    private var v2PedidoEn = 0L
    private var puntosAtributo = 0
    private var puntosHabilidad = 0
    private var nivelBase = 0
    private val nivelesHab = LinkedHashMap<Int, Int>()
    /** Las habilidades que el servidor dice que ahora se pueden subir (el árbol y los requisitos los sabe él). */
    private val habSubibles = LinkedHashSet<Int>()
    /** El SP que cuesta cada una a su nivel de ahora (v1.380), para la reserva de sus buffs ([ConfigDeRol.guardarSp]). */
    private val spHab = HashMap<Int, Int>()
    /**
     * Lo pone la app: el siguiente cambio de clase pide gastar todos los puntos de habilidad y ya tiene el nivel de clase. Si la
     * build ya no pide más habilidades de esta clase, los que sobran van a otras que se puedan subir (si no, el Mestre no la
     * cambia y la app esperaba para siempre).
     */
    @Volatile var gastarPuntosParaCambio = false
    /**
     * Lo pone la app (v1.200): la build es la que elegiste y esta es la última clase de su camino. Con todas las habilidades de la build en
     * su nivel, los puntos que sobran van a las útiles que se puedan subir (en la última clase ya no sirven para otra; antes se guardaban
     * para siempre).
     */
    @Volatile var gastarPuntosSobrantes = false
    private val habSaltadas = HashSet<Int>()
    /** Cuántas veces seguidas no subió cada habilidad pedida (una respuesta lenta también la saltaba). */
    private val habSaltadasVeces = HashMap<Int, Int>()
    private var esperarBuildHasta = 0L
    private var habPedida: Build.HabilidadDeBuild? = null
    /** El nivel que tenía la habilidad pedida: solo cuenta como subida si el servidor la manda con más. */
    private var habPedidaNivel = 0
    /** Atributo pedido sin respuesta todavía (índice 0–5) y los que el servidor rechazó: no se piden hasta esa hora. */
    private var atrPedido: Int? = null
    private val atrSaltados = HashMap<Int, Long>()

    fun iniciar(cuenta: Cuenta, config: ConfigServidor, ahoraMs: Long) {
        ahora = ahoraMs
        this.cuenta = cuenta
        this.config = config
        intentos = 0
        reentrando = false; entradaDeReentrada = false
        viajeALaForja = null; paradaDeForja = null; viajeTerminado = null
        creacionMandada = false; creacionTerminada = false
        abates = 0; abatesPropios = 0; abatesCompartidos = 0
        combateObservado.limpiar()
        if (config.packetver != TablaDeTamanos.PACKETVER) {
            linea("Ojo: el juego usa packetver ${config.packetver} y la app trae la tabla de ${TablaDeTamanos.PACKETVER}. Puede fallar al leer.")
        }
        entrarALaCuenta()
    }

    /**
     * Lo que el cliente del juego guarda para volver a entrar tras recargar la página (`ragidle:retomada`, vale 5 min):
     * la sesión de la cuenta, su servidor de personajes y el personaje. Con esto la pantalla del juego dentro de la app
     * entra directo a este mismo personaje, sin pedir cuenta ni elegir. null si todavía no entró al juego.
     */
    fun retomada(ahoraMs: Long): String? {
        val l = login ?: return null
        val s = l.servidores.firstOrNull() ?: return null
        val g = (elegido?.gid ?: gid).takeIf { it > 0 } ?: return null
        return org.json.JSONObject().put("AID", l.aid).put("AuthCode", l.authCode).put("UserLevel", l.userLevel).put("Sex", l.sexo)
            .put("WebToken", l.webToken).put("ServerName", s.nombre)
            .put("servidorDeChar", org.json.JSONObject().put("ip", s.ipEntero).put("port", s.puertoLista).put("name", s.nombre)
                .put("usercount", s.usuarios).put("state", 0).put("property", 0))
            .put("gid", g).put("guardadaEm", ahoraMs).toString()
    }

    /**
     * Suelta la conexión SIN avisar que sale, como cuando se cierra la pestaña del juego: así el servidor deja que la
     * pantalla del juego retome esta misma sesión (ver [retomada]) en vez de pedir cuenta y contraseña.
     */
    fun soltarParaRetomar(motivo: String) {
        viajeALaForja = null; paradaDeForja = null
        CoordinadorDeGrupo.anotarEnPraca(miNombre, false)
        cerrarConexion()
        cambiarPaso(Paso.DETENIDO)
        alEvento(Evento.Detenida(motivo))
    }

    /**
     * «Ver en vivo» (v1.348): vuelve a entrar al mapa con la misma sesión de la cuenta, como el juego al recargar la página (su
     * «retomada»): suelta el mapa sin avisar que sale y, a los 2 s, entra por el servidor de personajes, sin pasar por la cuenta ni por
     * la fila. Así el servidor manda otra vez todo desde el principio (la lista de personajes, el mapa, la mochila, lo que hay
     * alrededor), que es lo que la pantalla del juego necesita para mostrarse. Mientras tanto el bot del juego sigue cazando en el
     * servidor, como en cualquier reconexión.
     *
     * Solo cazando y sin nada a medias (un mandado, un viaje, un guardado, una comida): devuelve por qué no se puede ahora, o null si ya
     * va. Si el servidor no acepta la sesión, o algo corta la reentrada antes de que el mapa la acepte (un rechazo de los que no se
     * reintentan también), la entrada sigue con la cuenta y la contraseña, como en cualquier reconexión: mirar nunca deja la sesión detenida.
     */
    fun reentrar(): String? {
        if (paso != Paso.CAZANDO || !conectada) return "todavía no está en el mapa"
        if (login?.servidores?.firstOrNull() == null) return "no tiene la sesión de la cuenta"
        noReentrarPor()?.let { return it }
        reentrando = true
        falla("Ver en vivo: vuelvo a entrar al mapa para que el juego mande todo desde el principio (unos segundos; el bot sigue cazando).", reintentar = true)
        return null
    }

    /** Lo que la sesión tiene a medias y una reentrada cortaría (v1.348); null si se puede reentrar ya. */
    private fun noReentrarPor(): String? = when {
        pracaActiva?.terminado == false -> "está en una Plaza"
        torreActiva?.terminado == false -> "está en la Torre sin Fin"
        monedaActiva?.terminado == false -> "está en la Sala de MVP"
        claseActiva?.terminado == false -> "está con el Maestro de la clase"
        armazemActivo?.terminado == false -> "está en el almacén"
        refinoActivo?.terminado == false || purificacionActiva?.terminado == false -> "está en la forja"
        enMandado -> "está en un mandado"
        viajando -> "está viajando"
        regresoPendiente != null -> "está volviendo a su mapa"
        configuracionPendiente -> "está guardando la configuración del bot"
        cocina.cocinando != null -> "está cocinando"
        else -> null
    }

    /** El servidor la sacó porque alguien entró con esta cuenta desde otro lugar (código 2): la juegas tú en el navegador. */
    var expulsadaDesdeOtroLugar = false
        private set

    fun detener(motivo: String = "Detenida por ti.") {
        viajeALaForja = null; paradaDeForja = null
        // Ya no está en su praça para el grupo (si no, sus acompañantes no la seguirían hasta que la app la retome).
        CoordinadorDeGrupo.anotarEnPraca(miNombre, false)
        if (paso == Paso.CAZANDO && conectada) {
            enviar(Armar.czSalir()) // el servidor suelta al personaje ya, sin esperar a que caduque
            linea("Aviso al servidor que salgo del juego.")
        }
        cerrarConexion()
        cambiarPaso(Paso.DETENIDO)
        alEvento(Evento.Detenida(motivo))
    }

    // ── Avisos de la red ─────────────────────────────────────────────────────────────────────────

    fun alAbrir(id: Int) {
        if (id != conexion) return
        conectada = true
        ultimoRecibido = ahora
        ultimoLatido = ahora
        val l = login
        val c = cuenta ?: return
        when (paso) {
            Paso.CUENTA -> {
                // v1.267: la contraseña solo va por un puente cifrado del juego (ConfigDelJuego ya descarta los otros; esto es por si acaso).
                if (!PuenteDelJuego.valido(config.proxy))
                    return falla("No mando tu contraseña: el puente ${config.proxy} no es una conexión cifrada del juego.", reintentar = false)
                linea("Conectado al servidor de cuentas. Mandando usuario y contraseña.")
                enviar(Armar.caLogin(c.usuario, c.contrasena, config.version, config.clientType))
            }
            Paso.PERSONAJES -> {
                if (l == null) return falla("Llegué al servidor de personajes sin datos de la cuenta.", reintentar = true)
                linea("Conectado al servidor de personajes.")
                fragmentador.esperarCrudo(4) // el servidor manda primero el AID, sin cabecera
                enviar(Armar.chEnter(l.aid, l.authCode, l.userLevel, config.clientType, l.sexo))
            }
            Paso.MAPA -> {
                if (l == null) return falla("Llegué al servidor de mapa sin datos de la cuenta.", reintentar = true)
                entradaAlMapa = ahora
                linea("Conectado al servidor de mapa. Mando la entrada (AID ${l.aid} · personaje ${gid} · sexo ${l.sexo}).")
                enviar(Armar.czEnter2(l.aid, gid, l.authCode, ahora, l.sexo))
            }
            else -> Unit
        }
    }

    fun alRecibir(id: Int, datos: ByteArray) {
        if (id != conexion) return
        ultimoRecibido = ahora
        alTestigo { it.recibido(id, datos) }
        val fragmentos = fragmentador.alimentar(datos)
        // Diagnóstico: los primeros paquetes de cada servidor de mapa quedan en la bitácora.
        if ((paso == Paso.MAPA || paso == Paso.CAZANDO) && paquetesAnotados < MAX_ANOTADOS) {
            val ids = fragmentos.filterIsInstance<Fragmento.Paquete>().map { "${hex(it.id)}(${it.datos.size})" }
            if (ids.isNotEmpty() || datos.isNotEmpty()) {
                val lote = ids.take(MAX_ANOTADOS - paquetesAnotados)
                paquetesAnotados += maxOf(1, lote.size)
                linea("Del mapa llegaron ${datos.size} bytes: " + (lote.joinToString(" ").ifEmpty { "un paquete a medias" }) +
                    if (ids.size > lote.size) " …" else "")
            }
        }
        for (f in fragmentos) {
            try {
                when (f) {
                    is Fragmento.Crudo -> linea("El servidor de personajes confirmó la cuenta (AID ${Lector(f.datos).u32()}).")
                    is Fragmento.ExtensionJson -> if(extensionAnotada.add(f.id)) linea("Extensión ${hex(f.id)}: JSON completo de ${f.largo} bytes, omitido sin perder el encuadre.")
                    is Fragmento.Desconocido -> {
                        // Como el cliente del juego (`processarPacotes`): un paquete sin tamaño conocido se lleva el resto
                        // del bloque y se sigue. Antes se reconectaba en cada uno: si el servidor manda uno nuevo al
                        // entrar al mapa (0x101b el 25-nov), la app reconectaba para siempre. Lo económico espera 60 s
                        // de flujo confiable; solo si se repite mucho (10 en 1 min) se reconecta, como mucho cada 10 min.
                        // Solo la primera vez de cada uno vuelve a contar el minuto de red estable (v1.200: uno que llega cada menos de
                        // 60 s dejaba la red sin «asentar» para siempre y se frenaba todo lo que la espera, sin decir por qué).
                        if (desconocidosAnotados.add(f.id)) {
                            linea("Paquete desconocido ${hex(f.id)}, ${f.largo} bytes; anterior ${f.anterior?.let(::hex) ?: "ninguno"} (${f.largoAnterior} bytes), offset ${f.offset}; descarto el resto del bloque y sigo, como el cliente.")
                            redConfiableDesde = ahora
                        }
                        desconocidosRecientes.addLast(ahora)
                        while (desconocidosRecientes.isNotEmpty() && ahora - desconocidosRecientes.first() > 60_000) desconocidosRecientes.removeFirst()
                        if ((paso == Paso.CAZANDO || paso == Paso.MAPA) && desconocidosRecientes.size >= 10 && ahora - ultimaReconexionPorProtocolo > 600_000) {
                            ultimaReconexionPorProtocolo = ahora
                            desconocidosRecientes.clear()
                            falla("Protocolo: 10 paquetes desconocidos en 1 min; reconecto para recuperar el encuadre.", reintentar = true)
                            return
                        }
                    }
                    is Fragmento.Paquete -> {
                        if (paso == Paso.CAZANDO || paso == Paso.MAPA) {
                            combateObservado.observar(f, login?.aid ?: 0L, mapa, ahora)
                        }
                        procesar(f)
                        // La visita al Mestre puede terminar al leer un paquete (su menú, un diálogo): se cuenta ya, antes de que
                        // la app decida si vuelve a ir.
                        contarVisitaDeClase()
                    }
                }
            } catch (e: FaltanBytes) {
                // Una vez por paquete y conexión: el encuadre va por la tabla de tamaños, así que uno corto que se repite (cada
                // pocos segundos) no lo rompe. Antes cada uno se anotaba y volvía a contar los 60 s de red confiable: con uno así,
                // la red nunca quedaba «asentada» y se frenaba todo lo que la espera (forja, praças, reintentos, vueltas a cazar).
                val pid = (f as? Fragmento.Paquete)?.id ?: -1
                if (faltanAnotados.add(pid)) {
                    redConfiableDesde=ahora
                    linea("No pude leer el paquete ${if (pid >= 0) hex(pid) else "?"}: ${e.message}")
                }
            } catch (e: Exception) {
                val pid = (f as? Fragmento.Paquete)?.id?.let(::hex) ?: "?"
                if (erroresAnotados.add("p:$pid:${e.javaClass.simpleName}")) linea("Error al procesar el paquete $pid: ${describir(e)}. Sigo con lo demás.")
            }
            if (id != conexion) return // el paquete cambió de servidor: lo que sigue era del anterior
        }
    }

    fun alCerrar(id: Int, codigo: Int, razon: String) {
        if (id != conexion) return
        conectada = false
        val detalle = "código $codigo" + if (razon.isNotBlank()) " · $razon" else ""
        when (paso) {
            Paso.DETENIDO, Paso.ESPERANDO -> Unit
            else -> falla("Se cerró la conexión (paso: ${paso.texto.lowercase()} · $detalle).", reintentar = true)
        }
    }

    /** La plataforma la llama cada segundo. */
    fun tic(ahoraMs: Long) {
        ahora = ahoraMs
        // Un paso antes del mapa sin respuesta (el puente aceptó y se calló, o el saludo de la conexión no termina): sin
        // este vigía la cuenta se quedaría «entrando» para siempre. La fila ya conectada no: ahí el servidor puede tardar
        // en avisar, y salir le haría perder el lugar.
        if (paso == Paso.CUENTA || paso == Paso.PERSONAJES || paso == Paso.MAPA || (paso == Paso.FILA && !conectada)) {
            if (abiertaEn == 0L) abiertaEn = ahora
            if (ahora - maxOf(abiertaEn, ultimoRecibido) > 45_000) {
                falla("El servidor no contestó en 45 s (paso: ${paso.texto.lowercase()}" +
                    (if (conectada) "" else " · la conexión no llegó a abrirse") + ").", reintentar = true)
                return
            }
        }
        when (paso) {
            Paso.ESPERANDO -> if (ahora >= reintentarEn) { if (reentrando) entrarAPersonajes() else entrarALaCuenta() }
            Paso.CUENTA, Paso.FILA -> latido(10_000) {
                if (paso == Paso.FILA) Armar.czRequestTime2(ahora) else Armar.caConnectInfoChanged(cuenta?.usuario ?: "")
            }
            Paso.PERSONAJES -> {
                latido(10_000) { Armar.czPing(login?.aid ?: 0) }
                if (cuenta?.crear != null) revisarCreacion() else {
                    // Si el servidor no manda el estado del PIN, se elige igual a los 3 s de tener la lista.
                    if (!seleccionEnviada && personajes.isNotEmpty() && estadoPin == null && ahora - listaDesde > 3_000) elegirPersonaje()
                    // El pedido no estaba en las páginas que llegaron y faltaban otras: a los 3 s sin otra página se decide.
                    if (!seleccionEnviada && personajes.isNotEmpty() && (estadoPin == 0 || estadoPin == 7) && ahora - ultimaPaginaEn >= 3_000) elegirPersonaje()
                    // La cuenta no tiene ningún personaje (v1.256): antes esperaba 45 s y reintentaba para siempre.
                    if (!seleccionEnviada && personajes.isEmpty() && listaEnteraLlegada() && pinResuelto()) falla(SIN_PERSONAJES, reintentar = false)
                }
            }
            Paso.MAPA -> if (conectada && ahora - entradaAlMapa > 30_000) {
                falla("El servidor de mapa no contestó la entrada en 30 s. Suele pasar si una sesión anterior quedó abierta (por ejemplo, al actualizar la app): el servidor la suelta en unos minutos.", reintentar = true)
            }
            Paso.CAZANDO -> {
                publicarCombate()
                if (!viajando && esMapaDeCaza?.invoke(mapaSinExtension()) == true) ultimoLugarDeCaza = mapaParaVolver
                if (ahora - ultimoRecibido > 35_000) {
                    // Como la «vigia de silêncio» del cliente: conexión callada = muerta.
                    falla("El servidor de mapa lleva 35 s sin mandar nada.", reintentar = true)
                    return
                }
                latido(10_000) { Armar.czRequestTime2(ahora - entradaAlMapa) }
                // El estado completo (con los abates de la sesión) cada minuto.
                if (ahora - ultimoPedidoDeEstado > 60_000) pedirBot("pedir")
                if (ahora - ultimoPedidoDeMisiones > intervaloMisiones) pedirMisiones()
                // Adentro de una praça también (v1.244): antes los niveles que se suben ahí esperaban sus puntos hasta salir (30–60 min).
                if (!enMandado || pracaActiva?.fase == MandadoDePraca.Fase.DENTRO) avanzarBuild()
                revisarVagas()
                revisarAlbum()
                revisarDespensa()
                revisarTorre()
                // Muerto no se cuenta el tiempo del encaje: el servidor no atiende quitar ni poner hasta revivir (v1.200).
                if (hp != 0L) encajeActivo?.takeIf { !it.terminado }?.tic(manos)
                revisarCartas()
                revisarPuntosDelCodex()
                refinoActivo?.takeIf { !it.terminado }?.tic(manos,botLigado)
                purificacionActiva?.takeIf { !it.terminado }?.tic(manos,botLigado)
                armazemActivo?.takeIf { !it.terminado }?.tic(manos, botLigado) { armazem.todo() }
                // El medidor del grupo (v1.208): se pide con la conexión ya estable y otra vez si lleva 10 min sin llegar nada.
                if (protocoloEstable && (medidorPedidoEn == 0L || ahora - maxOf(medidorPedidoEn, medidor.recibidoEn) > 10 * 60_000)) {
                    medidorPedidoEn = ahora; enviar(Medidor.pedir("abrir"))
                }
                ticBonoDeDrop()
                ticBonoDeExp()
                ticVelocidad()
                ticFragmentos()
                ticCocina()
                ticMontura()
                mandado?.takeIf { !it.terminado }?.tic(manos)
                pracaActiva?.takeIf { !it.terminado }?.tic(manos, botLigado, pausadoPorTi)
                monedaActiva?.takeIf { !it.terminado }?.tic(manos, botLigado, pausadoPorTi)
                torreActiva?.takeIf { !it.terminado }?.tic(manos, botLigado, muerto, pausadoPorTi)
                claseActiva?.takeIf { !it.terminado }?.tic(manos, botLigado, claseActual)
                contarVisitaDeClase()
                // Desde que sale hacia la Guardiã (no solo adentro): si no, el grupo podía seguirla a la ciudad de la Guardiã.
                // Igual con la Moneda de MVP (v1.335): la Sala es de uno solo; el grupo no lo sigue a Prontera ni lo llama.
                CoordinadorDeGrupo.anotarEnPraca(miNombre, pracaActiva?.let { !it.terminado && it.fase != MandadoDePraca.Fase.PAUSAR } == true ||
                    monedaActiva?.let { !it.terminado && it.fase != MandadoDeMoneda.Fase.PAUSAR } == true)
                turnoDePraca?.let { (_, hasta) -> if (ahora > hasta) { turnoDePraca = null; linea("Plaza de EXP: se me pasó el turno de la fila (no pude ir a tiempo); el lugar pasó al siguiente.") } }
                resumenDePracas = resumenPracas()
                resumenDeMvp = ResumenDePracas.mvp(pracas ?: pracasConocidas, mochila.cantidad(Praca.MONEDA_DE_MVP))
                // Terminó una visita: lo que se sabía de las praças quedó viejo (el tiempo de hoy cambió); se pide de nuevo
                // y, mientras no llegue, no se intenta otra (si no, volvía a ir con el tiempo ya gastado).
                pracaActiva?.takeIf { it.terminado && it !== pracaAtendida }?.let { pracaAtendida = it; pracas = null; ultimoPedidoDeCatalogo = ahora; enviar(Armar.czPedirCatalogo()) }
                // Las praças (y su tiempo de hoy) cambian: el catálogo se vuelve a pedir cada 30 min.
                if (!enMandado && ahora - ultimoPedidoDeCatalogo > 30 * 60_000) { ultimoPedidoDeCatalogo = ahora; enviar(Armar.czPedirCatalogo()) }
                revisarMuerte()
                // Adentro de una praça (solo suya) no hay grupo: ni seguir, ni llamar, ni invitar.
                if (configDeGrupo.activo && pracaActiva?.terminado != false && monedaActiva?.terminado != false) { ticGrupo(); guardarDistancia() }
                // Por su cuenta (v1.269): solo mira si quedó en un grupo con otro de tus personajes, para salir.
                else if (configDeGrupo.independiente && pracaActiva?.terminado != false && monedaActiva?.terminado != false) ticGrupo()
                invitacionPendiente?.takeIf { ahora - it.desde > 5_000 }?.let {
                    contestarInvitacion(it, false, "no acepto: no es el grupo de ${configDeGrupo.lider} (en la lista de grupos del juego no aparece con ese nombre).")
                }
                diagnosticoBotin()
                // El estado del pase: cada minuto si la app sigue sus misiones; si no, cada 30 min desde los 3 min en el mapa, para
                // recoger sus premios (v1.211).
                if (ahora - cazandoDesde > (if (quierePase) 5_000 else 180_000) && ahora - ultimoPedidoPase > (if (quierePase) 60_000 else 30 * 60_000)) pedirPase()
                // Lo que espera en el correo, la Presença del día y los eventos (v1.211), con la conexión ya estable, escalonados (60, 90 y
                // 120 s) para no pedir todo junto al entrar; el correo, sin un mandado a medias y con lugar en la mochila.
                val estableHace = if (protocoloEstable) ahora - redConfiableDesde else -1L
                // Con el 70 % de peso o más el juego ya no regenera: lo del correo espera a que baje (lo que no cabe, el servidor lo deja).
                val conLugar = pesoMaximo <= 0 || pesoActual * 100 / pesoMaximo < 70
                if (estableHace >= 60_000 && !enMandado && conLugar && buzon.toca(ahora)) { buzon.pedido(ahora); enviar(Recogidas.retirarElCorreo()) }
                if (estableHace >= 90_000 && presencia.tocaPedir(ahora)) { presencia.pedida(ahora); enviar(Recogidas.pedirPresenca()) }
                if (estableHace >= 120_000 && eventosDelJuego.tocaPedir(ahora)) { eventosDelJuego.pedido(ahora); enviar(EventoDelJuego.pedirEstado()) }
                if (estableHace >= 150_000 && navidad.tocaPedir(ahora)) { navidad.pedido(ahora); enviar(NatalDeLutie.pedirEstado()) }
                if (quiereCodex && !codexRecibido && codexIntentos < 3 && ahora - cazandoDesde > 15_000 && ahora - codexPedidoEn > 60_000) pedirCodex()
                // El catálogo de mapas: si no llegó, se vuelve a pedir (cada 30 s, desde los 10 s en el mapa).
                if (mapasDelCatalogo == 0 && ahora - cazandoDesde > 10_000 && ahora - ultimoPedidoDeCatalogo > 30_000) {
                    ultimoPedidoDeCatalogo = ahora
                    linea("El catálogo de mapas no ha llegado; lo vuelvo a pedir.")
                    enviar(Armar.czPedirCatalogo())
                }
                canalPedido?.let { if (ahora - canalPedidoEn > 4_000) { linea("El servidor no dijo cuánta gente hay por canal."); viajarYa(it) } }
                // Nunca enviar con una revisión potencialmente obsoleta tras perder la confirmación.
                if (aplicarEnCurso != 0L && ahora - aplicarEnCurso > 10_000) {
                    aplicarId?.let { pedidos.remove(it) }
                    // La config mandada y la orden de encender al guardarla se quedan hasta saber qué tiene el servidor (antes se
                    // soltaban aquí y, si la revisión tampoco llegaba, el vigía de la app podía encender el bot con la vieja).
                    configSinConfirmar = configEnviada
                    aplicarEnCurso = 0L; aplicarId = null; configEnviada = null
                    linea("Config: guardado sin confirmación; solicito revisión actual antes de continuar.")
                    refrescarRevisionConfig()
                }
                if (refrescoConfigId != null && ahora - refrescoConfigDesde > 10_000) {
                    refrescoConfigId?.let { pedidos.remove(it) }
                    recordarConfigSinGuardar(configEnCola ?: configSinConfirmar)
                    refrescoConfigId = null; configEnCola = null; configSinConfirmar = null; encenderTrasGuardar = false
                    linea("Config: no llegó la revisión actual; cancelo el guardado pendiente" + (if (configSinGuardar != null) " (la reintento en 1 min)." else "."))
                }
                // Un viaje que no llegó en 60 s (mapa lleno, nivel, teletransporte rechazado): se deja de esperar; si no,
                // quedaría «viajando» para siempre y el grupo no se volvería a mover.
                cazarAlLlegar?.let { d -> if (canalPedido == null && ahora - cazarDesde > 60_000) {
                    linea("No llegué a $d en 60 s; dejo de esperar ese viaje.")
                    val sinViaje = contarViajeSinLlegar(d)
                    // Si era volver a cazar tras un mandado, se reintenta más tarde (si no, se quedaba en la ciudad).
                    if (!sinViaje && regresoPendiente == null && esMapaDeCaza?.invoke(d) != false && d != mapaSinExtension()) {
                        regresoPendiente = d to configAlLlegar; regresoIntentoEn = ahora; regresoIntentos = 0
                    }
                    cazarAlLlegar = null; configAlLlegar = null
                } }
                devolverConfigPendiente()
                revisarRegreso()
                reintentarConfigSinGuardar()
                revisarCanal()
                // Una fila sin avisos en 90 min se da por terminada: si el servidor la metió sola mientras compraba (la app no
                // podía tomarla) o la sacó sin avisar, quedaba «en fila» para siempre y no volvía a ninguna praça ese día.
                // (90 y no 30: con la praça llena el lugar puede quedarse quieto más de media hora; las visitas duran 30–60 min.)
                if (filaDePraca != null && filaActualizadaEn > 0 && ahora - filaActualizadaEn > 90 * 60_000L) {
                    linea("Plaza de EXP: la fila no dio señales en 90 min; la doy por terminada (si sigo en ella, el servidor lo dirá).")
                    filaDePraca = null
                }
                if (intentos > 0 && ahora - cazandoDesde > 120_000) intentos = 0
            }
            Paso.DETENIDO -> Unit
        }
    }

    // ── Paquetes ─────────────────────────────────────────────────────────────────────────────────

    private fun procesar(p: Fragmento.Paquete) {
        when (p.id) {
            // Cuenta
            Id.AC_ACCEPT_LOGIN3, Id.AC_ACCEPT_LOGIN -> {
                val l = if (p.id == Id.AC_ACCEPT_LOGIN3) Leer.loginAceptado3(p) else Leer.loginAceptado(p)
                login = l
                val s = l.servidores.firstOrNull()
                    ?: return falla("La cuenta entró pero el servidor no mandó ningún servidor de personajes.", reintentar = true)
                linea("Cuenta aceptada (AID ${l.aid}). Servidor de personajes: ${s.nombre} (${s.usuarios} en línea).")
                cambiarPaso(Paso.PERSONAJES)
                abrir(s.ip, s.puerto)
            }
            Id.AC_REFUSE_LOGIN, Id.AC_REFUSE_LOGIN3 -> {
                val codigo = Leer.loginRechazado(p)
                val extra = if (codigo == 5) " Mandé la versión ${config.version}; vuelvo a leer la del juego." else ""
                if (codigo == 5) alRechazarVersion?.invoke()
                AlertasDeCuenta.deRechazo(codigo)?.let { alEvento(Evento.AlertaDeCuenta(it, codigo, Leer.fechaDeBloqueo(p))) }
                // El 6 es el mantenimiento del juego (v1.311, como su cliente desde la 1.1.14: «O servidor está em manutenção… Tente entrar de
                // novo em alguns minutos»): se vuelve a intentar, como con el servidor lleno. Antes la app lo tomaba por una suspensión: lo
                // avisaba como tal y se detenía con todas tus cuentas hasta que tocaras «Conectar».
                falla(
                    "El servidor rechazó la cuenta: ${Textos.loginRechazado(codigo)} (código $codigo).$extra",
                    reintentar = codigo == 3 || codigo == 5 || codigo == 6 || codigo == 7,
                )
            }
            Id.AC_RAGIDLE_FILA_DE_ENTRADA -> {
                val f = Leer.fila(p)
                // El lugar 0 es que venció el lugar en la fila (v1.312, como el cliente: «Tu lugar en la fila venció. Entra de nuevo para
                // volver a la fila»): se vuelve a entrar. Antes se quedaba en «lugar 0» con la conexión abierta, y en la fila ya conectada
                // no hay vigía que la saque.
                if (f.posicion == 0L) falla("Tu lugar en la fila de entrada venció; vuelvo a entrar para volver a la fila.", reintentar = true)
                else {
                    if (paso != Paso.FILA) cambiarPaso(Paso.FILA)
                    linea("Fila de entrada: lugar ${f.posicion} de ${f.total}, unos ${Textos.duracion(f.estimadoSeg)}.")
                    if (cuenta?.crear != null) alEvento(Evento.Creando("En la fila de entrada: lugar ${f.posicion} de ${f.total}, unos ${Textos.duracion(f.estimadoSeg)}"))
                }
            }
            Id.AC_RAGIDLE_FICHA_DA_FILA -> linea("La fila dio una ficha para no perder el lugar.")

            // Personajes
            Id.HC_ACCEPT_ENTER_NEO_UNION_HEADER -> {
                listaNoticiaEn = ahora
                espacios = Leer.espaciosDeLaCuenta(p)
                linea("El servidor de personajes aceptó la entrada.")
            }
            Id.HC_ACCEPT_ENTER_NEO_UNION -> { listaEntera = true; listaNoticiaEn = ahora; recibirPersonajes(Leer.personajesNeoUnion(p)); revisarCreacion() }
            Id.HC_CHARLIST_NOTIFY -> {
                val paginas = Leer.paginasDePersonajes(p)
                if (!paginasPedidas) {
                    paginasPedidas = true
                    paginasEsperadas = maxOf(paginas, 1)
                    repeat(maxOf(paginas, 1)) { enviar(Armar.chCharlistReq()) }
                }
            }
            Id.HC_ACCEPT_ENTER_NEO_UNION_LIST, Id.HC_ACCEPT_ENTER_NEO_UNION_LIST2 -> {
                paginasLlegadas++; ultimaPaginaEn = ahora; listaNoticiaEn = ahora
                recibirPersonajes(Leer.personajesLista(p)); revisarCreacion()
            }
            Id.HC_SECOND_PASSWD_LOGIN -> {
                val estado = Leer.estadoDelPin(p)
                estadoPin = estado
                if (estado == 0 || estado == 7) {
                    if (personajes.isNotEmpty()) elegirPersonaje()
                    revisarCreacion()
                } else {
                    falla("La cuenta pide el PIN de personaje (estado $estado). La versión 1 todavía no sabe escribirlo: quita el PIN en el juego o avísame.", reintentar = false)
                }
            }
            Id.HC_REFUSE_ENTER -> {
                val c = Leer.codigo(p)
                falla("El servidor de personajes rechazó la entrada (código $c).", reintentar = true)
            }
            Id.HC_REFUSE_SELECTCHAR -> {
                val c = Leer.codigo(p)
                falla("El servidor no dejó entrar con ese personaje (código $c).", reintentar = false)
            }
            Id.HC_ACCEPT_MAKECHAR, Id.HC_ACCEPT_MAKECHAR_NEO_UNION -> creado(Leer.personajeCreado(p))
            Id.HC_REFUSE_MAKECHAR -> rechazoDeCreacion(Leer.codigo(p))
            Id.HC_NOTIFY_ZONESVR2 -> {
                val m = Leer.mapaAsignado(p)
                if (gid != m.gid) terreno = "" // otro personaje: no sigue donde estaba el de antes
                gid = m.gid
                anotarMapa(m.mapa)
                linea("Personaje listo. Va al mapa ${m.mapa}${conTerrenoDeOtro()}.")
                elegido?.let {
                    claseActual = it.clase; nivelClase = it.nivelClase
                    alEvento(Evento.Ficha(it, mapa))
                    // El servidor no siempre manda ZC_STATUS ni el nivel (PAR 11) al entrar: parte de la ficha.
                    if (nivelBase == 0) nivelBase = it.nivelBase
                    if (atributos == null) { atributos = Atributos(it.str, it.agi, it.vit, it.int, it.dex, it.luk); avisarPuntos() }
                }
                cambiarPaso(Paso.MAPA)
                abrir(m.ip, m.puerto, conservarAnterior = true)
            }

            // Mapa
            Id.ZC_ACCEPT_ENTER, Id.ZC_ACCEPT_ENTER2, Id.ZC_ACCEPT_ENTER3 -> {
                entradaDeReentrada = false // la reentrada, si era una, ya resultó
                linea("Entré al mapa $mapa. Aviso al servidor que ya cargué.")
                mochila.vaciar() // el servidor manda la mochila completa tras entrar
                // Y los estados que siguen puestos: los de antes se sueltan. Antes quedaban como activos los que vencieron
                // mientras estaba desconectada (el servidor no avisa que se quitó uno que la app ya no ve).
                if (estadosActivos.isNotEmpty()) { estadosActivos.clear(); alEvento(Evento.Estados(emptyMap())) }
                entidades.clear(); dondeEstan.clear(); celdaLider = null; posicion = null; posicionPaseEn = -1L
                try { val r = p.lector(variable = false); r.saltar(4); posicion = TiendaPaquetes.leerPos(r) } catch (e: FaltanBytes) {}
                misionesV2.nuevoServidor(); v2Pedido = false; v2Probado = false // cada servidor de mapa se declara de nuevo
                medidorPedidoEn = 0L // y al medidor se lo pide de nuevo en este servidor, con la conexión ya estable (v1.208)
                despensaNuevaConexion() // la Despensa: el anuncio se vuelve a pedir en este servidor (v1.221)
                cerrarAnterior() // ya no hace falta el servidor de personajes
                enviar(Armar.czNotifyActorInit())
                cambiarPaso(Paso.CAZANDO)
                cazandoDesde = ahora
                redConfiableDesde = ahora
                CoordinadorDeGrupo.anotarListo(miNombre, ahora)
                ultimoLatido = 0 // el primer latido sale en el siguiente tic, como el del cliente (1,5 s)
                alEvento(Evento.MapaActual(mapaSinExtension()))
                pedirBot("pedir")
                enviar(Armar.czPedirCatalogo()); ultimoPedidoDeCatalogo = ahora
                pedirMisiones()
                pracaActiva?.takeIf { !it.terminado }?.mapaCambiado(manos, mapaSinExtension())
                monedaActiva?.takeIf { !it.terminado }?.mapaCambiado(manos, mapaSinExtension())
                torreMapaCambiado()
                entradaSolaDesdeLaFila()
                llegue()
            }
            Id.ZC_REFUSE_ENTER -> {
                val c = Leer.codigo(p)
                falla("El servidor de mapa rechazó la entrada (código $c).", reintentar = true)
            }
            Id.SC_NOTIFY_BAN -> {
                val c = Leer.codigo(p)
                // 2 = entraste con esta cuenta desde otro lugar (el navegador): no se insiste, la app la deja «a mano».
                // 8 = la cuenta seguía conectada en otro lado: el juego la suelta al intentar, así que se reintenta.
                // En plena reentrada ([reentrar], v1.348) un «entraron desde otro lugar» puede ser por la conexión que la app acaba de soltar:
                // ni se da por jugada a mano ni se avisa; se entra con la cuenta ([falla]) y, si de verdad hay otro, esa entrada lo dice.
                val porLaReentrada = entradaDeReentrada && c == 2
                // Si la desconectó un administrador (15), en cambio, se queda detenida como siempre: no se vuelve a entrar sola.
                if (c == 15) entradaDeReentrada = false
                expulsadaDesdeOtroLugar = c == 2 && !porLaReentrada
                // v1.267: otro entró con la cuenta (2) o la desconectó un administrador (15): se avisa (puede no haber sido el jugador).
                if (!porLaReentrada) AlertasDeCuenta.deExpulsion(c)?.let { alEvento(Evento.AlertaDeCuenta(it, c)) }
                // 0 (sin motivo) y 3 (problema de tiempo o mucho retraso) también son pasajeros: se reintenta con las esperas normales
                // (v1.200: antes la principal quedaba detenida y apagaba a todo el equipo hasta que lo vieras).
                // 106 (v1.312) es el límite de 4 cuentas por persona, contando las que duermen: como el cliente, no se reintenta.
                falla("El servidor cerró la sesión: ${Textos.expulsion(c)} (código $c).", reintentar = c == 0 || c == 1 || c == 3 || c == 4 || c == 8)
            }
            Id.ZC_NPCACK_MAPMOVE -> {
                val m = Leer.cambioDeMapa(p)
                val dudoso = anotarMapa(m.mapa)
                entidades.clear(); dondeEstan.clear(); celdaLider = null; posicion = m.x to m.y; posicionPaseEn = ahora
                linea("Cambio de mapa: ${m.mapa}${conTerrenoDeOtro()}. Aviso que ya cargué.")
                CoordinadorDeGrupo.anotarListo(miNombre, ahora)
                enviar(Armar.czNotifyActorInit())
                // Como la ventana del medidor del cliente al cargar el mapa: si ya se lo había pedido, otra vez (v1.208).
                if (medidorPedidoEn != 0L) { medidorPedidoEn = ahora; enviar(Medidor.pedir("abrir")) }
                alEvento(Evento.MapaActual(mapaSinExtension()))
                pracaActiva?.takeIf { !it.terminado }?.mapaCambiado(manos, mapaSinExtension())
                monedaActiva?.takeIf { !it.terminado }?.mapaCambiado(manos, mapaSinExtension())
                torreMapaCambiado()
                entradaSolaDesdeLaFila()
                llegue()
                // El nombre no alcanza para saber en cuál está: lo dice el catálogo (al cambiar de servidor se pide siempre).
                if (dudoso) { ultimoPedidoDeCatalogo = ahora; enviar(Armar.czPedirCatalogo()) }
            }
            Id.ZC_NPCACK_SERVERMOVE, Id.ZC_NPCACK_SERVERMOVE2 -> {
                // El mapa vive en otro servidor: como el cliente, se entra ahí con los mismos datos y
                // la conexión vieja se cierra cuando el nuevo acepta.
                val m = Leer.cambioDeMapa(p)
                anotarMapa(m.mapa)
                CoordinadorDeGrupo.anotarListo(miNombre, -1)
                linea("Cambio de mapa a otro servidor: ${m.mapa}${conTerrenoDeOtro()}.")
                cambiarPaso(Paso.MAPA)
                abrir(m.ip ?: config.direccion, m.puerto ?: config.puerto, conservarAnterior = true)
            }
            Id.ZC_PING_LIVE -> enviar(Armar.czPingLive())
            Id.ZC_PAR_CHANGE, Id.ZC_LONGPAR_CHANGE, Id.ZC_LONGLONGPAR_CHANGE -> {
                val par = Leer.parametro(p)
                Textos.parametro(par.id)?.let { alEvento(Evento.Parametro(it, par.valor)) }
                when (par.id) {
                    9 -> { puntosAtributo = par.valor.toInt(); avisarPuntos() }
                    12 -> {
                        // Más puntos de habilidad (subió de nivel de clase): lo que no se pudo puede abrirse ahora.
                        if (par.valor.toInt() > puntosHabilidad) { habSaltadas.clear(); habSaltadasVeces.clear() }
                        puntosHabilidad = par.valor.toInt(); avisarPuntos()
                    }
                    11 -> nivelBase = par.valor.toInt()
                    55 -> {
                        val antes = nivelClase
                        nivelClase = par.valor.toInt()
                        // v1.284: hablando con el Mestre, el nivel de clase que vuelve a 1 es la clase nueva (aunque el aspecto no llegue).
                        claseActiva?.takeIf { it.hablando && claseActual != it.destino.job && MandadoDeClase.cambioPorNivel(antes, nivelClase) }?.let {
                            linea("Cambio de clase: mi nivel de clase volvió a 1 (era $antes): el Maestro ya me cambió de clase.")
                            claseCambiada(it.destino.job)
                        }
                    }
                    22 -> expBaseSiguiente = par.valor
                    23 -> expClaseSiguiente = par.valor
                    20 -> zeny = par.valor
                    24 -> pesoActual = par.valor
                    25 -> pesoMaximo = par.valor
                    6 -> hpMax = par.valor
                    5 -> {
                        val antes = hp; hp = par.valor
                        if (hp <= 0 && antes != 0L && paso == Paso.CAZANDO && muerteMapa == null) {
                            muerteMapa = mapaSinExtension(); muerteEn = ahora; reinicioEnviado = false; reinicios = 0; volverEn = 0
                            pracaActiva?.takeIf { !it.terminado }?.alMorir()
                            monedaActiva?.takeIf { !it.terminado }?.alMorir(manos)
                            // A mitad de un encaje (la pieza quitada): al revivir lo que queda es volver a ponérsela (v1.200; muerto, el
                            // servidor no atiende quitar ni poner).
                            encajeActivo?.takeIf { !it.terminado }?.interrumpir(manos)
                            linea("Moriste en ${mapaSinExtension()}.")
                            alEvento(Evento.Muerte(mapaSinExtension()))
                        }
                    }
                }
            }
            Id.ZC_STATUS -> {
                val (pts, atr) = Leer.estado(p)
                puntosAtributo = pts; atributos = atr; avisarPuntos()
                // Lo de combate que trae el mismo paquete (ATK, DEF, HIT, FLEE, crítico, ASPD).
                Leer.combate(p).forEach { (id, v) -> Textos.parametro(id)?.let { alEvento(Evento.Parametro(it, v.toLong())) } }
            }
            Id.ZC_COUPLESTATUS -> {
                val (tipo, valor) = Leer.atributo(p)
                if (tipo in 13..18) {
                    atributos?.let { atributos = it.con(tipo - 13, valor); avisarPuntos() }
                    alEvento(Evento.Parametro("${Atributos.NOMBRES[tipo - 13]} extra", Leer.atributoExtra(p).toLong()))
                }
            }
            Id.ZC_STATUS_CHANGE_ACK -> {
                val (tipo, ok, valor) = Leer.atributoSubido(p)
                if (tipo in 13..18) {
                    atrPedido = null
                    if (ok == 1) {
                        atributos?.let { atributos = it.con(tipo - 13, valor) }
                        linea("Build: subí ${Atributos.NOMBRES_DEL_JUEGO[tipo - 13]} a $valor.")
                    } else {
                        // Rechazado (tope o costo distinto del que calcula la app): no se vuelve a pedir en 5 min (antes se
                        // pedía cada medio segundo para siempre).
                        atrSaltados[tipo - 13] = ahora + 300_000
                        linea("Build: el servidor no dejó subir ${Atributos.NOMBRES_DEL_JUEGO[tipo - 13]}; lo dejo 5 min y sigo con otro.")
                    }
                    esperarBuildHasta = ahora + 500
                    avisarPuntos()
                }
            }
            Id.ZC_SKILLINFO_LIST -> {
                val l = Leer.habilidadesConSubible(p)
                nivelesHab.clear(); nivelesHab.putAll(l.mapValues { it.value.first })
                habSubibles.clear(); habSubibles.addAll(l.filterValues { it.second }.keys)
                spHab.clear(); spHab.putAll(Leer.spDeHabilidades(p))
            }
            Id.ZC_SKILLINFO_UPDATE, Id.ZC_ADD_SKILL -> {
                val (id, nivel) = Leer.habilidad(p)
                Leer.habilidadSubible(p)?.let { if (it) habSubibles += id else habSubibles -= id }
                Leer.habilidadSp(p)?.let { (h, sp) -> spHab[h] = sp }
                val antes = nivelesHab[id] ?: 0
                nivelesHab[id] = nivel
                // Subió tarde (después de darla por no permitida): vuelve a contar.
                if (nivel > antes) { habSaltadas -= id; habSaltadasVeces -= id }
                habPedida?.takeIf { it.id == id && nivel > habPedidaNivel }?.let {
                    linea("Build: subí ${it.nombre} a nivel $nivel.")
                    habPedida = null
                    esperarBuildHasta = ahora + 500
                }
            }
            Id.ZC_RAGIDLE_ABATE -> {
                val a = Leer.abate(p)
                // Online.js onAbateProprio: GID es la entidad abatida; el bit alto de mobId marca crédito grupal.
                if (a.mobId > 0) {
                    entidades.remove(a.gid)
                    if (a.compartido) abatesCompartidos++ else { abatesPropios++; pracaActiva?.alAbate() }
                    // En la arena de la Sala de MVP (v1.335): cuenta el MVP, no los monstruos que invoca.
                    monedaActiva?.takeIf { !it.terminado }?.alAbate(manos, a.mobId)
                    torreActiva?.alAbate(ahora)
                    abates++
                    alEvento(Evento.Abate(a.mobId, abates, a.compartido))
                }
            }
            Id.ZC_RAGIDLE_BOT -> recibirBot(Leer.json(p))
            4101 -> recibirCupon(Leer.json(p)) // ZC_RAGIDLE_CUPOM
            // Los avisos del servidor (v1.352): solo interesa de cuánto es el Evento de Botín.
            in EventoDeBotin.PAQUETES -> if (EventoDeBotin.recibir(p.datos)) linea("Evento de Botín del servidor: +${EventoDeBotin.porcentaje} %.")
            // Estados (buffs) puestos: ZC_MSG_STATE_CHANGE (406), 2 (1087), 3 (2303), 4 (2435), 5 (2436).
            406, 1087, 2435 -> p.lector(variable = false).let { r ->
                val idx = r.u16(); val aid = r.u32(); val on = r.u8() == 1
                val v = if (p.id == 406) 0 else { r.u32(); if (p.id == 2435) r.u32(); r.i32() }
                estado(aid, idx, on, v)
            }
            2303, 2436 -> p.lector(variable = false).let { r ->
                val aid = r.u32(); val idx = r.u16(); r.u32(); if (p.id == 2436) r.u32()
                estado(aid, idx, true, r.i32())
            }
            // El estado del personaje (ZC_STATE_CHANGE, 553: AID, bodyState, healthState, effectState, PK): el bit de la montura (v1.279),
            // el que mira el botón «Montar/Desmontar» del juego. Va como el ícono «Riding» (27), por si ese no llega.
            553 -> p.lector(variable = false).let { r ->
                val aid = r.u32(); r.u16(); r.u16()
                val montadoAhora = (r.i32() and Montura.OPCION_MONTADO) != 0
                if (aid == login?.aid && montadoAhora != montado) estado(aid, Maestrias.EFST_MONTADO, montadoAhora, 0)
            }
            GrupoPaquetes.ZC_RAGIDLE_GRUPO -> EstadoDeGrupo.leer(Leer.json(p))?.let { e ->
                val antes = estadoGrupo; estadoGrupo = e
                if (configDeGrupo.compartido) grupo.enOtro.alVer(configDeGrupo, e, ahora)
                // Lo que el juego dice de las reglas y de lo que se pidió.
                if (e.recado.isNotBlank() && e.recado != antes?.recado) linea("Grupo (juego): ${e.recado}")
                // Lo que mande el servidor manda, sin perder el resto de la tabla (puede mandar solo algunas filas).
                if (e.bonoPorElegibles.isNotEmpty()) CazaEnGrupo.bono = CazaEnGrupo.TABLA + e.bonoPorElegibles
                val online = e.miembros.count { it.online }
                if (e.elegibles != null && e.elegibles != antes?.elegibles && e.enGrupo)
                    linea("Grupo: cuentan para el reparto de EXP ${e.elegibles} de ${e.miembros.size}" +
                        (if (e.elegibles < online) " — quien no cuenta suele estar en otro mapa u otro canal, caído o con más diferencia de nivel de la permitida." else " (bono +${e.bonoPorElegibles[e.elegibles] ?: CazaEnGrupo.bonoDe(e.elegibles)}%)."))
                // Mismo mapa, otro canal: ahora la EXP no se reparte; decir quién está dónde.
                e.lider?.takeIf { it.online }?.let { l ->
                    val aparte = e.miembros.filter { it.online && !it.lider && Lugar.base(it.mapa) == Lugar.base(l.mapa) && it.lugar != l.lugar }
                    val firma = aparte.joinToString { it.nombre + it.lugar }
                    if (aparte.isNotEmpty() && firma != canalAparteAvisado) linea("Grupo: " + aparte.joinToString { "${it.nombre} está en el canal ${Lugar.canal(it.mapa, it.canal)}" } +
                        " y el líder en el ${Lugar.canal(l.mapa, l.canal)}: la EXP solo se reparte en el mismo canal; lo llevo con el líder.")
                    canalAparteAvisado = firma
                }
                e.problemas.filter { it !in (antes?.problemas ?: emptyList()) }.forEach { linea("Grupo (juego, problema): $it") }
                // «não há ninguém online com o nome exato "X"»: no invitarlo por un rato.
                e.problemas.filter { it !in antes?.problemas.orEmpty() }.forEach { pr -> if ("online" in pr) Regex("\"([^\"]+)\"").find(pr)?.groupValues?.get(1)?.let { grupo.noEstaEnLinea(it, ahora) } }
                if (e.enGrupo && (e.exp != antes?.exp || e.itens != antes?.itens || e.llamaAlViajar != antes?.llamaAlViajar))
                    linea("Grupo: el juego confirma — EXP " + (when (e.exp) { 1 -> "en partes iguales"; 0 -> "para quien mata"; else -> "sin dato" }) +
                        " · botín " + (when (e.itens) { 1 -> "en Bolsa común"; 0 -> "con «Quien recoge, gana»"; else -> "sin dato" }) +
                        (e.llamaAlViajar?.let { " · llamar al viajar " + if (it) "activado" else "apagado" } ?: "") + ".")
                if (antes?.miembros?.map { it.nombre }?.toSet() != e.miembros.map { it.nombre }.toSet())
                    linea(if (e.enGrupo) "Grupo: " + e.miembros.joinToString(", ") { it.nombre + (if (it.lider) " (líder)" else "") + (if (!it.online) " (desconectado)" else "") } + "." else "Grupo: no estoy en un grupo.")
                if (e.diferenciaEntrada != null && e.diferenciaEntrada != antes?.diferenciaEntrada) linea("Grupo: el juego confirma diferencia de entrada de ${e.diferenciaEntrada} niveles.")
                // Quién puede entrar solo (v1.379): lo cambia el líder; lo dice su sesión.
                if (e.enGrupo && e.soyLider && e.visibilidad.isNotEmpty() && e.visibilidad != antes?.visibilidad)
                    linea("Grupo: el juego confirma que está en «${VisibilidadDelGrupo.texto(e.visibilidad)}»: ${VisibilidadDelGrupo.quienEntra(e.visibilidad)}.")
                if (e.enGrupo) avisoEntradaGrupo = ""
                alEvento(Evento.Grupo(e, avisoEntradaGrupo))
            }
            4027 -> recibirTemporada(Leer.json(p)) // ZC_RAGIDLE_TEMPORADA: la temporada (pase de batalla y sus misiones)
            // El correo y la Presença (v1.211): el sobre de la barra, lo que se retiró y el estado del mes.
            Recogidas.ZC_SOBRE_DEL_CORREO -> buzon.alSobre(p.lector(variable = false).u8() != 0, ahora)
            Recogidas.ZC_CORREIO -> Recogidas.leerRetiro(Leer.json(p))?.let { r ->
                buzon.alRetirar(r, ahora)
                if (r.cartas > 0 || r.zeny > 0 || r.quedaron.isNotEmpty()) linea("Correo: ${r.texto()}")
            }
            EventoDelJuego.ZC -> {
                val t = Leer.json(p)
                val natal = try { org.json.JSONObject(t).let { if (NatalDeLutie.esDelNatal(it)) it else null } } catch (e: Exception) { null }
                if (natal != null) {
                    // La Navidad de Lutie (v1.286): lo listo se reclama y, con Campanas, se compra el mineral de la Tienda de Campanas,
                    // las Galletas que se van a comer y la Colección (v1.293).
                    val paso = when (val m = NatalDeLutie.leer(natal)) {
                        is NatalDeLutie.Estado -> navidad.alEstado(m, ahora)
                        is NatalDeLutie.Coleccion -> navidad.alColeccion(m, ahora, mochila.cantidad(BonoDeExp.GALLETA), expBaseSirve)
                        // La Fábrica de Regalos (v1.326): todos los que alcancen con los materiales del evento.
                        is NatalDeLutie.Fabrica -> navidad.alFabrica(m, ahora)
                        null -> null
                    }
                    paso?.let { it.lineas.forEach { l -> linea(l) }; it.pedidos.forEach { b -> enviar(b) } }
                } else EventoDelJuego.leer(t)?.let { e ->
                    val recoger = eventosDelJuego.alEstado(e, ahora)
                    if (recoger.isNotEmpty()) { eventosDelJuego.ultimo?.let { linea(it) }; recoger.forEach { enviar(it.pedido) } }
                }
            }
            Recogidas.ZC_PRESENCA -> Recogidas.leerPresenca(Leer.json(p))?.let { pr ->
                val antes = presencia.ultimo
                if (presencia.alEstado(pr, ahora)) {
                    presencia.recogida(ahora)
                    linea("Asistencia: recojo el premio del día ${pr.dia}.")
                    enviar(Recogidas.recogerPresenca())
                }
                presencia.ultimo?.takeIf { it != antes }?.let { linea(it) }
            }
            4067 -> Leer.json(p).let { t -> // ZC_RAGIDLE_CODEX: las páginas del catálogo de especies (botín de cada monstruo) y el retrato
                val o = try { org.json.JSONObject(t) } catch (e: Exception) { null }
                // El retrato (v: 2) y sus parciales (v: 3): los puntos y los atributos del Codex (v1.182).
                if (o != null && (PuntosDelCodex.esRetrato(o) || PuntosDelCodex.esParcial(o))) recibirPuntosDelCodex(o)
                else o?.let { paginasCodex.agregar(it) }?.let { todas -> codexRecibido = true; alEvento(Evento.Codex(todas)) }
            }
            4073 -> if (configDeGrupo.activo) Leer.json(p).let { t -> // ZC_RAGIDLE_LFG_LISTA: «meu.grupoId» es el número de mi grupo
                val id = try { org.json.JSONObject(t).optJSONObject("meu")?.optLong("grupoId", 0) ?: 0 } catch (e: Exception) { 0L }
                if (id > 0) {
                    grupo.config = configEfectiva()
                    grupo.alSaberMiGrupo(id, miNombre, estadoGrupo?.soyLider == true, ahora)
                }
                // En dos teléfonos (v1.385): si está el grupo que se llama como elegiste, para entrar con la contraseña.
                if (configDeGrupo.compartido) ListaDeGrupos.leer(t).let { l ->
                    grupo.config = configEfectiva()
                    grupo.enOtro.alVerLista(grupo.config, l, id, l.grupos.firstOrNull { it.grupoId == id }?.nombre?.ifBlank { null } ?: estadoGrupo?.nombre.orEmpty(), ahora)
                }
                // Con tu líder en el navegador: dónde está su grupo (para entrar o reconocer su invitación).
                if (configDeGrupo.liderExterno) {
                    grupo.config = configEfectiva()
                    grupo.alVerGrupos(GrupoDeLaLista.leer(t), ahora)
                    invitacionPendiente?.let { inv ->
                        when {
                            grupo.aceptarInvitacion(inv.nombre, miNombre, System.currentTimeMillis()) -> contestarInvitacion(inv, true, "acepto (es el grupo de ${configDeGrupo.lider}).")
                            // Su grupo no sale en la lista (o sale sin nombre): se acepta y, si no era el suyo, sale enseguida (v1.285).
                            grupo.aceptarSinReconocer(miNombre) -> contestarInvitacion(inv, true, "acepto: el grupo de ${configDeGrupo.lider} no sale con su nombre en la " +
                                "lista de grupos del juego, así que puede ser este; si no lo es, salgo enseguida.")
                            else -> contestarInvitacion(inv, false, "no acepto: el grupo de ${configDeGrupo.lider} se llama «${grupo.grupoDelLider?.nombre.orEmpty()}».")
                        }
                    }
                }
            }
            4072 -> if (configDeGrupo.activo) Leer.json(p).let resultado@{ t -> // ZC_RAGIDLE_LFG_RESULTADO
                val o = try { org.json.JSONObject(t) } catch (e: Exception) { null }
                val texto = o?.optString("texto")?.takeIf { it.isNotBlank() && it != "null" } ?: o?.optString("motivo")?.takeIf { it.isNotBlank() && it != "null" }
                // Lo que contestó al crear el grupo (v1.285): si fue por el nombre, el líder prueba con otro.
                RespuestaAlCrear.deLaVentana(t)?.let { r ->
                    alCrearElGrupo(r.ok, !r.ok && RespuestaAlCrear.porElNombre(r.motivo), !r.ok && RespuestaAlCrear.porEstarEnGrupo(r.motivo),
                        r.motivo.ifBlank { if (r.ok) "grupo creado" else "el juego no lo creó" })
                    return@resultado
                }
                // El teletransporte al líder no se pudo: contarlo (tras dos, se viaja directo).
                if (o?.optString("acao") == "teleportar" && o?.optBoolean("ok", true) == false || (texto?.contains("teleportar para o líder") == true && texto.startsWith("não"))) {
                    grupo.falloIrAlLider(ahora); cazarAlLlegar = null
                }
                // La entrada directa al grupo de tu líder: si no se pudo, la siguiente espera más (como hace el juego, «ok» false es que no).
                if (configDeGrupo.compartido) RespuestaAlEntrar.leer(t)?.let { r -> grupo.config = configEfectiva(); grupo.alEntrar(r, ahora); if (r.ok) alEntrarAlDeLosDos() }
                else if (o?.optString("acao") == "entrar") { if (o.optBoolean("ok", true)) grupo.entradaLograda() else grupo.entradaFallida(ahora) }
                Regex("""n[ií]vel\s+(\d+)\s+passa do teto do grupo:\s*aceita n[ií]vel\s+(\d+)\s+a\s+(\d+)""", RegexOption.IGNORE_CASE)
                    .find(texto.orEmpty())?.let { limite ->
                        val (nivel, minimo, maximo) = limite.destructured
                        avisoEntradaGrupo = "Fuera del grupo: nivel $nivel. La entrada directa admite niveles $minimo a $maximo."
                        grupo.entradaRechazadaPorNivel(ahora)
                        linea(avisoEntradaGrupo)
                        estadoGrupo?.takeUnless { it.enGrupo }?.let { alEvento(Evento.Grupo(it, avisoEntradaGrupo)) }
                    }
                // Quién puede entrar al grupo (v1.379): si lo aceptó, lo dice el estado que se pide aquí abajo; si no, por qué.
                val aceptoLaVisibilidad = o?.optString("acao").let { it == "privacidade" || it == "fechar-anuncio" } && o?.optBoolean("ok", true) == true && texto == null
                if (!aceptoLaVisibilidad) linea("Grupo (juego): " + (texto ?: t.take(160)))
                enviar(GrupoPaquetes.pedirEstado())
            }
            GrupoPaquetes.ZC_RAGIDLE_CHAMADA -> {
                val t = Leer.json(p)
                grupo.config = configEfectiva()
                grupo.contestarLlamada(t, miNombre)?.let { r ->
                    val pedido = r.pedido
                    val conCanal = try { org.json.JSONObject(t).optString("mapa") } catch (e: Exception) { "" }
                    val destino = conCanal.substringBefore('@')
                    // No voy si no es la de tu líder ni durante la prueba de canal ni si estoy comprando, muerto o en ciudad. Siempre se
                    // contesta: callar es ir (v1.200).
                    val motivoNo = r.noVoy ?: when {
                        pruebaCanalPase -> "prueba de canal del pase"
                        // (No solo en la prueba de clase: también caza aparte por el nivel o el mapa del líder no le abre; v1.200.)
                        noSeguirAlLider -> porQueNoSigo.ifBlank { "estoy cazando por mi cuenta" }
                        enMandado -> "estoy ${ocupacion() ?: "en un mandado"}"
                        // Ir con él cambiaba el destino del viaje y tiraba la config que lleva (ver [viajeConConfig]).
                        viajeConConfig -> "voy a $cazarAlLlegar a guardar mi config; después voy con él"
                        turnoDePraca != null -> "tengo turno en la fila de mi plaza (dura 1 min)"
                        CoordinadorDeGrupo.estaEnPraca(liderAhora) -> "el líder está en su plaza (solo suya)"
                        muerteMapa != null -> "estoy volviendo de morir"
                        !configDeGrupo.liderExterno && destino.isNotBlank() && esMapaDeCaza?.invoke(destino) == false -> "$destino es ciudad (ahí no hay bot)"
                        else -> null
                    }
                    if (motivoNo != null) {
                        val llama = if (r.noVoy != null && r.quien.isNotBlank()) r.quien else "el líder"
                        linea("Grupo: $llama me llama" + (if (destino.isNotBlank()) " a $destino" else "") + "; no voy ($motivoNo).")
                        enviar(GrupoPaquetes.responderLlamada(pedido, false))
                    } else {
                        if ("@c" in conCanal) canalDeViaje = Lugar.base(conCanal) to Lugar.canal(conCanal) else anotarCanalDelLider()
                        linea("Grupo: el líder me llama" + (if (destino.isNotBlank()) " a $destino" else "") + "; voy.")
                        if (destino.isNotBlank()) { cazarAlLlegar = destino; configAlLlegar = null }
                        enviar(GrupoPaquetes.responderLlamada(pedido, true))
                    }
                }
            }
            // Lo que contestó el juego al crear el grupo con el paquete clásico (v1.285; antes no se leía).
            GrupoPaquetes.ZC_ACK_MAKE_GROUP -> if (configDeGrupo.activo) RespuestaAlCrear.leer(p)?.let { r ->
                alCrearElGrupo(r == RespuestaAlCrear.CREADO, r == RespuestaAlCrear.NOMBRE_EN_USO, r == RespuestaAlCrear.YA_EN_UN_GRUPO, RespuestaAlCrear.texto(r))
            }
            // La respuesta del juego a una invitación (la recibe quien invitó) y si este personaje rechaza las invitaciones (v1.210).
            GrupoPaquetes.ZC_RESPUESTA_INVITACION, GrupoPaquetes.ZC_RESPUESTA_INVITACION_CLASICA ->
                RespuestaAInvitacion.leer(p)?.let { (nombre, codigo) -> alResponderInvitacion(nombre, codigo) }
            GrupoPaquetes.ZC_CONFIG_INVITACIONES -> p.lector(variable = false).u8().let { v ->
                val rechaza = v != 0
                if (configDeGrupo.activo && (rechaza || grupo.rechazaInvitaciones == true) && grupo.rechazaInvitaciones != rechaza)
                    linea(if (rechaza) "Grupo: el juego dice que tengo apagadas las invitaciones de grupo («No recibir»)." else "Grupo: el juego dice que ya recibo invitaciones de grupo.")
                grupo.rechazaInvitaciones = rechaza
            }
            GrupoPaquetes.ZC_PARTY_JOIN_REQ -> if (configDeGrupo.activo) p.lector(variable = false).let { r ->
                val grid = r.u32(); val nombre = r.cadena(24)
                grupo.config = configEfectiva()
                val si = grupo.aceptarInvitacion(nombre, miNombre, System.currentTimeMillis())
                if (!si && configDeGrupo.liderExterno && estadoGrupo?.enGrupo != true) {
                    // El grupo de tu líder en el navegador puede llamarse como sea: se mira en la lista de grupos antes de contestar.
                    invitacionPendiente?.let { contestarInvitacion(it, false, "no acepto: llegó otra invitación.") }
                    invitacionPendiente = InvitacionPendiente(grid, nombre, ahora)
                    linea("Grupo: me invitan a «$nombre»; busco en la lista de grupos del juego si es el de ${configDeGrupo.lider}.")
                    enviar(GrupoPaquetes.listarGrupos())
                } else {
                    linea("Grupo: me invitan a «$nombre»; " + if (si) "acepto (es tu grupo)." else "no acepto (no es de tus personajes).")
                    if (si && CoordinadorDeGrupo.meInvitoTuLider(miNombre, System.currentTimeMillis())) CoordinadorDeGrupo.anotarGrupoDelLider(configDeGrupo.lider, grid)
                    enviar(GrupoPaquetes.aceptar(grid, si))
                    if (si) enviar(GrupoPaquetes.pedirEstado())
                }
            }
            Id.ZC_RAGIDLE_MONSTROS -> recibirCanales(Leer.json(p))
            TiendaPaquetes.ZC_NOTIFY_STANDENTRY11, TiendaPaquetes.ZC_NOTIFY_NEWENTRY11 -> TiendaPaquetes.entidad(p).let { entidades[it.gid] = it; recordarPosicion(it.gid, it.x to it.y) }
            TiendaPaquetes.ZC_NOTIFY_MOVEENTRY11 -> TiendaPaquetes.entidad(p).let {
                entidades[it.gid] = it; recordarPosicion(it.gid, it.x to it.y)
            }
            TiendaPaquetes.ZC_NOTIFY_VANISH -> p.lector(variable = false).u32().let { entidades.remove(it); if (it == idLiderVisible) celdaLider = null }
            TiendaPaquetes.ZC_NOTIFY_PLAYERMOVE -> {
                val d = TiendaPaquetes.destino(p)
                val dist = posicion?.let { maxOf(kotlin.math.abs(it.first - d.first), kotlin.math.abs(it.second - d.second)) } ?: 10
                posicion = d; posicionPaseEn = ahora
                mandado?.alCaminar(manos, dist)
            }
            TiendaPaquetes.ZC_STOPMOVE, 0x0107 -> p.lector(variable = false).let { r ->
                // STOPMOVE y la actualización de posición del grupo llevan cuenta, x e y.
                val id = r.u32(); val x = r.u16(); val y = r.u16()
                if (x in 0..1023 && y in 0..1023) {
                    entidades[id]?.let { entidades[id] = it.copy(x=x,y=y) }
                    recordarPosicion(id, x to y)
                }
            }
            TiendaPaquetes.ZC_SELECT_DEALTYPE -> mandado?.alElegirTrato(manos, p.lector(variable = false).u32())
            TiendaPaquetes.ZC_PC_SELL_ITEMLIST -> mandado?.alListaDeVenta(manos, TiendaPaquetes.listaDeVenta(p))
            TiendaPaquetes.ZC_PC_PURCHASE_ITEMLIST -> mandado?.alListaDeCompra(manos, TiendaPaquetes.listaDeCompra(p))
            TiendaPaquetes.ZC_PC_PURCHASE_ITEMLIST2 -> mandado?.alListaDeCompra(manos, TiendaPaquetes.listaDeCompra2(p))
            TiendaPaquetes.ZC_PC_SELL_RESULT -> mandado?.alVender(manos, p.lector(variable = false).u8())
            TiendaPaquetes.ZC_PC_PURCHASE_RESULT -> mandado?.alComprar(manos, p.lector(variable = false).u8())
            TiendaPaquetes.ZC_SAY_DIALOG -> {
                mandado?.alDialogo(manos)
                pracaActiva?.takeIf { !it.terminado }?.let { pr -> try { val r = p.lector(true); val gid = r.u32(); pr.dialogo(manos, gid, r.restoNombre()) } catch (e: FaltanBytes) {} }
                monedaActiva?.takeIf { !it.terminado }?.let { mo -> try { val r = p.lector(true); val gid = r.u32(); mo.dialogo(manos, gid, r.restoNombre()) } catch (e: FaltanBytes) {} }
                try { val r = p.lector(true); val gid = r.u32(); val texto = r.restoNombre()
                    dialogoSinPedir(gid); claseActiva?.takeIf { !it.terminado }?.dialogoTexto(gid, texto) } catch (e: FaltanBytes) {}
            }
            TiendaPaquetes.ZC_MENU_LIST -> {
                mandado?.alDialogo(manos)
                val r = p.lector(true)
                val gid = r.u32()
                val texto = r.restoNombre()
                purificacionActiva?.menu(manos,gid,texto)
                armazemActivo?.takeIf { !it.terminado }?.menu(manos, gid, texto)
                pracaActiva?.takeIf { !it.terminado }?.menu(manos, gid, texto)
                monedaActiva?.takeIf { !it.terminado }?.menu(manos, gid, texto)
                dialogoSinPedir(gid)
                claseActiva?.takeIf { !it.terminado }?.menu(manos, gid, texto)
            }
            0x00b5 -> p.lector(false).u32().let { gid -> purificacionActiva?.siguiente(manos,gid); refinoActivo?.siguiente(manos,gid); pracaActiva?.takeIf { !it.terminado }?.siguiente(manos, gid)
                monedaActiva?.takeIf { !it.terminado }?.siguiente(manos, gid)
                armazemActivo?.takeIf { !it.terminado }?.siguiente(manos, gid)
                dialogoSinPedir(gid); claseActiva?.takeIf { !it.terminado }?.siguiente(manos, gid) }
            0x00b6 -> p.lector(false).u32().let { gid -> purificacionActiva?.cerrado(manos,gid); pracaActiva?.takeIf { !it.terminado }?.cerrado(manos, gid)
                monedaActiva?.takeIf { !it.terminado }?.cerrado(manos, gid)
                armazemActivo?.cerrado(manos, gid)
                claseActiva?.takeIf { !it.terminado }?.cerrado(manos, gid) }
            // ZC_SPRITE_CHANGE2 (y ZC_SPRITE_CHANGE, con el valor en un byte; v1.284): el tipo 0 es la clase. La propia (cuenta o personaje) = el
            // cambio de clase se hizo.
            Id.ZC_SPRITE_CHANGE2, Id.ZC_SPRITE_CHANGE -> try {
                val r = p.lector(false); val quien = r.u32(); val tipo = r.u8()
                val valor = if (p.id == Id.ZC_SPRITE_CHANGE) r.u8() else if (p.datos.size >= 15) r.u32().toInt() else r.u16()
                // Solo una clase de verdad y otra que la de ahora (v1.211): montado en el Peco el aspecto es otro número de la misma clase
                // (13 = Cavaleiro, 21 = Templário, 4014, 4022) y los trajes del juego (boda, Navidad…) no son clases; antes cualquiera
                // ponía el nivel de clase en 1.
                val nueva = Trascendidas.nombre(valor)
                if (tipo == 0 && valor >= 0 && valor != claseActual && nueva != null && nueva != Trascendidas.nombre(claseActual) &&
                    (quien == gid || quien == (login?.aid ?: -1L) || quien == elegido?.gid)) claseCambiada(valor)
            } catch (e: FaltanBytes) {}
            Id.ZC_RAGIDLE_CONFIRMAR -> recibirPregunta(Leer.json(p))
            Id.ZC_RAGIDLE_MUDANCA_DE_CLASSE -> DestinoDeClase.leer(Leer.json(p))?.let { d ->
                destinosDeClase = d
                if (d.isNotEmpty()) linea("El juego avisa que ya puede evolucionar de clase: " + d.joinToString(" · ") { "${CatalogoOficial.compartido?.traducir(it.nombre) ?: it.nombre} (${it.mestre?.let { m -> CatalogoOficial.compartido?.traducir(m) ?: m } ?: "Maestro"} en ${it.mapa})" } + ".")
            }
            Id.ZC_RAGIDLE_FILA_DA_PRACA -> recibirFilaDePraca(Leer.json(p))
            Id.ZC_RAGIDLE_ALBUM -> recibirAlbum(Leer.json(p))
            Id.ZC_RAGIDLE_TRAVAS -> Runas.proteccionesDe(Leer.json(p))?.let { if (mochila.reglasDeRuna(it)) avisarMochila() }
            VagasDeAtributos.ZC -> recibirVagas(Leer.json(p))
            Despensa.ZC -> recibirDespensa(Leer.json(p))
            Torre.ZC -> recibirTorre(Leer.json(p))
            Despensa.ZC_HABILIDADES -> recibirHabilidades(Leer.json(p))
            Id.ZC_RAGIDLE_CATALOGO -> catalogo.agregar(Leer.json(p))?.let {
                it.pracas?.let { l -> pracas = l; pracasConocidas = l; pracasEn = ahora }
                if (it.mapas.size != mapasDelCatalogo) linea("Catálogo de mapas: ${it.mapas.size} mapas.")
                mapasDelCatalogo = it.mapas.size
                alEvento(Evento.CatalogoListo(it))
                if (it.mapas.isNotEmpty()) terrenosDeVarios = terrenosDeVariosEn(it.mapas.map { m -> m.id })
                confirmarMapa(it.mapaActual)
            }
            Id.ZC_ITEM_PICKUP_ACK7, Id.ZC_ITEM_PICKUP_ACK8 -> {
                val r = Leer.recogido(p)
                // En la tienda, lo que entra es lo comprado (el juego lo avisa igual que lo recogido): no es botín; tampoco lo que
                // dan la forja, la purificación o el Mestre. Lo recogido adentro de una praça sí (antes no contaba: también es un mandado).
                val noEsBotin = mandado?.terminado == false || refinoActivo?.terminado == false || purificacionActiva?.terminado == false ||
                    claseActiva?.terminado == false || armazemActivo?.terminado == false || cocina.cocinando != null
                if (r.resultado == 0 && r.cantidad > 0) {
                    if (!noEsBotin) { alEvento(Evento.Recogido(r.itemId, r.cantidad, r.runas)); meLlegaron++ }
                    mochila.recogido(r.indice, r.itemId, r.cantidad, r.tipo, r.refino, r.cartas, r.runas); avisarMochila()
                }
            }
            Encaje.ZC_LISTA -> try { encajeActivo?.lista(manos, Encaje.leerLista(p)) } catch (e: FaltanBytes) {}
            Encaje.ZC_ENCAJADA -> try {
                val (pieza, carta, r) = Encaje.leerResultado(p)
                (encajeActivo ?: encajeAnterior)?.resultado(manos, pieza, carta, r); avisarMochila()
            } catch (e: FaltanBytes) {}
            // ZC_CHANGE_ITEM_OPTION (0x0b43) no se aplica a la mochila: el cliente solo lo usa para mostrar la ficha de un objeto (una
            // vista previa); las runas de verdad llegan con las listas y lo recogido.
            Id.ZC_SPLIT_ITEMLIST_NORMAL, Id.ZC_SPLIT_ITEMLIST_EQUIP, Id.ZC_SPLIT_ITEMLIST_EQUIP2 -> {
                // invType 0 es la mochila; 2, el armazém al abrirlo (v1.207); el carrito (1) no se usa.
                val (tipo, objetos) = Leer.lista(p)
                if (tipo == 0) {
                    mochila.poner(objetos); avisarMochila()
                    // El equipo que se rompió (v1.218; juego 1.0.6): se avisa una vez; reparado, se olvida el aviso.
                    objetos.forEach { if (it.danada) avisarRota(it) else rotasAvisadas.remove(it.indice) }
                } else if (tipo == 2) armazem.agregarLista(objetos)
            }
            Id.ZC_SPLIT_ITEMLIST_SET -> try { if (p.lector(variable = true).u8() == 2) armazem.empezarLista() } catch (e: FaltanBytes) {}
            Id.ZC_NOTIFY_STOREITEM_COUNTINFO -> p.lector(variable = false).let { r ->
                val ocupados = r.u16(); val capacidad = r.u16()
                armazem.abrir(ocupados, capacidad, ahora)
                armazemActivo?.takeIf { !it.terminado }?.abierto(manos, ocupados, capacidad)
            }
            Id.ZC_ADD_ITEM_TO_STORE4 -> try { armazem.entro(Leer.alArmazem(p), ahora) } catch (e: FaltanBytes) {}
            Id.ZC_DELETE_ITEM_FROM_STORE -> p.lector(variable = false).let { r -> val i = r.u16(); armazem.salio(i, r.i32(), ahora) }
            Id.ZC_CLOSE_STORE -> { armazem.cerrar(); armazemActivo?.takeIf { !it.terminado }?.cerradoElArmazem(manos) }
            Id.ZC_RAGIDLE_ARMAZEM_LOTE -> LoteDelArmazem.leer(Leer.json(p))?.let { r -> armazemActivo?.takeIf { !it.terminado }?.respuesta(manos, r) }
            Id.ZC_RAGIDLE_MEDIDOR -> Medidor.leer(p.datos.copyOfRange(4, p.datos.size))?.let { medidor.aplicar(it, ahora) }
            Id.ZC_MAKINGITEM_LIST -> Culinaria.leerLista(p.datos)?.let { (tipo, ids) -> if (tipo == Culinaria.COCINA) listaDeCocina(ids) }
            Id.ZC_USE_ITEM_ACK2 -> p.lector(variable = false).let { r ->
                // Índice, objeto (u32), cuenta de quien lo usó, cuántos quedan y resultado (`PACKET_ZC_USE_ITEM_ACK2` del cliente).
                // El servidor lo manda a todos los de alrededor: antes se saltaba la cuenta y la poción que tomaba otro jugador
                // borraba o cambiaba lo que tuviéramos en ese mismo índice. Ahora solo cuenta el nuestro, como `onItemUseAnswer`.
                val i = r.u16(); r.saltar(4); val quien = r.u32(); val quedan = r.u16()
                if (r.u8() == 1 && quien == login?.aid) { mochila.quedan(i, quedan); avisarMochila() }
            }
            Id.ZC_DELETE_ITEM_FROM_BODY -> p.lector(variable = false).let { r -> r.saltar(2); mochila.quitar(r.u16(), r.u16()); avisarMochila() }
            Id.ZC_ITEM_THROW_ACK -> p.lector(variable = false).let { r -> mochila.quitar(r.u16(), r.u16()); avisarMochila() }
            Id.ZC_REQ_WEAR_EQUIP_ACK2 -> p.lector(variable = false).let { r ->
                val i = r.u16(); val ranura = r.u16().toLong(); r.saltar(2)
                when (val resultado = r.u8()) { 0 -> sePuso(i, ranura); else -> noSePudoPoner(i, resultado) }
            }
            // Algo cayó al suelo a la vista (ZC_ITEM_FALL_ENTRY, 2 y 3): para saber si el botín cae o le llega directo al que mata.
            158, 2123, 2781 -> caidosAlSuelo++
            316 -> p.lector(variable = false).let { r -> // ZC_EQUIP_ARROW: la munición que quedó puesta
                mochila.puesto(r.u16(), Municion.RANURA.toLong()); avisarMochila()
            }
            0x0999 -> p.lector(variable = false).let { r -> // ZC_ACK_WEAR_EQUIP_V5
                val i = r.u16(); val ranura = r.u32(); r.saltar(2)
                when (val resultado = r.u8()) { 0 -> sePuso(i, ranura); else -> noSePudoPoner(i, resultado) }
            }
            0x099a -> p.lector(variable = false).let { r -> // ZC_ACK_TAKEOFF_EQUIP_V5
                val i = r.u16(); r.saltar(4)
                if (r.u8() == 0) { mochila.puesto(i, 0); avisarMochila() }
            }
            Id.ZC_REQ_TAKEOFF_EQUIP_ACK2 -> p.lector(variable = false).let { r ->
                val i = r.u16(); r.saltar(2)
                if (r.u8() == 0) { mochila.puesto(i, 0); avisarMochila() }
            }
            RefinoServidor.ABRIR -> {
                linea("Refino: ventana abierta por el servidor.")
                refinoActivo?.abierta(manos)
            }
            RefinoServidor.LISTA -> RefinoServidor.lista(p)?.let { l ->
                linea(l.texto(mochila.objeto(l.indice)?.itemId, datosDelJuego))
            }
            RefinoServidor.FICHA -> {
                val f = RefinoServidor.leer(Leer.json(p))
                if (f != null) { RefinoServidor.anotarTasa(f); linea(f.texto(datosDelJuego)); refinoActivo?.ficha(manos,f) }
                else linea("Refino: ficha no completa o incompatible; no autoriza una operación.")
            }
            Id.ZC_ACK_ITEMREFINING -> p.lector(variable = false).let { r ->
                val res = r.u16(); val i = r.u16(); val nivel = r.u16()
                val nombre = mochila.objeto(i)?.itemId?.toString() ?: "?"
                linea(if (res == 0) "Refino logrado: objeto $nombre quedó en +$nivel." else "El refino falló (objeto $nombre, ahora +$nivel).")
                // El historial de la forja (v1.185): logrado, fallido y cuántos niveles bajó.
                mochila.objeto(i)?.let { o -> historialForja.anotar(ahora, o.itemId, o.refino, nivel, res == 0) }
                mochila.refinado(i, nivel)
                avisarMochila()
                refinoActivo?.resultado(manos,i,res,nivel)
            }
            Id.ZC_RAGIDLE_MISSOES -> {
                val t = Leer.json(p)
                // El servidor anuncia el canal nuevo (fioNovo) en el viejo; ahí vienen todas las misiones.
                val anunciaV2 = t.contains("\"fioNovo\":1")
                if (!v2Pedido && (anunciaV2 || !v2Probado)) { v2Probado = true; v2Pedido = anunciaV2; v2PedidoEn = ahora; enviar(Armar.czPedirMisionesV2()) }
                // Con el canal nuevo anunciado, la lista vieja no trae el Eden, el tablero ni las pruebas: no reemplaza a la del canal
                // nuevo mientras éste llega (al cambiar de servidor de mapa, la vieja llegaba primero y el piloto quitaba de su cola
                // todo lo que no venía). Solo si el canal nuevo no contesta en 1 min se usa la vieja.
                if (!misionesV2.listo && (!anunciaV2 || ahora - v2PedidoEn > 60_000)) alEvento(Evento.Misiones(t, nuevas = false))
            }
            Id.ZC_RAGIDLE_MISSOES_V2 -> {
                val t = Leer.json(p)
                val r = misionesV2.aplicar(t)
                if (r.pedirDeNuevo) enviar(Armar.czPedirMisionesV2())
                misionesV2.rechazos.forEach { (id, motivo) ->
                    linea("El servidor rechazó la acción sobre «$id»: ${Textos.rechazo(motivo)}.")
                    alEvento(Evento.MisionRechazada(id, Textos.rechazo(motivo)))
                }
                misionesV2.rechazos.clear()
                if (r.cambio) {
                    if (!v2Anotado) { v2Anotado = true; linea("Misiones: el servidor usa el canal nuevo; las leo de ahí.") }
                    alEvento(Evento.Misiones(misionesV2.comoLista(), nuevas = false))
                    alEvento(Evento.Historia(misionesV2.historia(), misionesV2.escena()))
                }
                alEvento(Evento.Misiones(t, nuevas = true))
            }
            Id.ZC_RAGIDLE_CONFIG -> json("Config del juego", p)
            Id.ZC_RAGIDLE_RELATORIO_OFFLINE -> json("Reporte offline", p)
            Id.ZC_RAGIDLE_REINICIO -> json("Aviso de reinicio", p)
            else -> if (mandado?.enTienda == true && rarosEnTienda.add(p.id)) linea("Tienda: el servidor mandó 0x%04x (%d bytes), que la app no maneja.".format(p.id, p.datos.size)) // los demás no hacen falta para cazar
        }
    }

    private fun json(tipo: String, p: Fragmento.Paquete) {
        val texto = Leer.json(p)
        linea("Llegó: $tipo (${texto.length} caracteres).")
        alEvento(Evento.Json(tipo, texto))
    }

    private fun recibirPersonajes(lista: List<Personaje>) {
        if (lista.isEmpty()) return
        // El servidor puede mandar la misma lista dos veces (0x006b y 0x099d): una vez cada personaje.
        val nuevos = lista.filter { n -> personajes.none { it.gid == n.gid } }
        if (nuevos.isEmpty()) return
        personajes = personajes + nuevos
        if (listaDesde == 0L) listaDesde = ahora
        linea("Personajes: " + personajes.joinToString(" · ") { "${it.nombre} (ranura ${it.ranura}, nivel ${it.nivelBase})" })
        alEvento(Evento.Personajes(personajes, listaEnteraLlegada()))
        if (estadoPin == 0 || estadoPin == 7) elegirPersonaje()
    }

    private fun elegirPersonaje() {
        if (cuenta?.crear != null) return revisarCreacion()
        if (seleccionEnviada) return
        val pedido = cuenta?.personaje?.trim().orEmpty()
        val p = PersonajesVistos.elPedido(personajes, pedido, { it.ranura }, { it.nombre })
        // Puede estar en una página que todavía no llega (el estado del PIN llega antes que las páginas): se espera a que lleguen
        // todas las pedidas o a 3 s sin ninguna nueva (lo revisa el tic). Antes se detenía para siempre con la primera página.
        if (p == null && paginasLlegadas < paginasEsperadas && ahora - ultimaPaginaEn < 3_000) return
        p ?: return falla(
            "No encontré el personaje «$pedido». Hay: " + personajes.joinToString(", ") { "${it.nombre} (ranura ${it.ranura})" } + ".",
            reintentar = false,
        )
        elegido = p
        CoordinadorDeGrupo.anotarListo(p.nombre, -1)
        seleccionEnviada = true
        linea("Entrando con ${p.nombre} (ranura ${p.ranura}).")
        enviar(Armar.chSelectChar(p.ranura))
    }

    // ── Crear un personaje (v1.256) ─────────────────────────────────────────────────────────────

    /** Todas las páginas pedidas de la lista llegaron (o la lista entera de una vez). */
    private fun listaEnteraLlegada(): Boolean = listaEntera || (paginasEsperadas > 0 && paginasLlegadas >= paginasEsperadas)

    /**
     * El PIN no hace falta (estado 0 o 7), o el servidor no lo mandó y la lista lleva 3 s sin novedades. Desde la v1.260 cuenta también
     * la lista vacía de una cuenta nueva (antes esperaba al primer personaje, que no llega, y no creaba nunca).
     */
    private fun pinResuelto(): Boolean {
        if (estadoPin == 0 || estadoPin == 7) return true
        val lista = maxOf(listaDesde, ultimaPaginaEn, listaNoticiaEn)
        return estadoPin == null && lista > 0 && ahora - lista > 3_000
    }

    /** La lista ya no cambia: llegó entera, llegaron todas las páginas pedidas o lleva 5 s sin novedades (aunque no haya llegado nada). */
    private fun listaQuieta(): Boolean = listaEnteraLlegada() || (listaNoticiaEn > 0 && ahora - listaNoticiaEn >= 5_000)

    /**
     * Con la lista completa crea el personaje pedido en el primer espacio libre, como el juego. Sin respuesta en 20 s vuelve a pedir la
     * lista, como el juego: si el personaje aparece, se creó; si no, a los 5 s se da por fallida.
     */
    private fun revisarCreacion() {
        val nuevo = cuenta?.crear ?: return
        if (creacionTerminada || paso != Paso.PERSONAJES) return
        if (creacionEnviadaEn == 0L) {
            if (listaQuieta() && pinResuelto()) crear(nuevo)
            return
        }
        if (listaPedidaTrasEspera == 0L) {
            if (ahora - creacionEnviadaEn >= CrearPersonaje.ESPERA_MS) {
                listaPedidaTrasEspera = ahora
                linea("El servidor no contestó en ${CrearPersonaje.ESPERA_MS / 1000} s; vuelvo a pedir la lista para ver si lo creó.")
                alEvento(Evento.Creando("El juego no contestó en ${CrearPersonaje.ESPERA_MS / 1000} s: miro si ya está en la lista"))
                enviar(Armar.chCharlistReq())
            }
            return
        }
        val nombre = CrearPersonaje.normalizar(nuevo.nombre)
        personajes.firstOrNull { it.nombre.equals(nombre, ignoreCase = true) }?.let { return terminarCreacion(true, it.nombre, it.ranura, "") }
        if (ahora - listaPedidaTrasEspera >= 5_000) terminarCreacion(false, nombre, -1, CrearPersonaje.TARDO)
    }

    private fun crear(nuevo: NuevoPersonaje) {
        val nombre = CrearPersonaje.normalizar(nuevo.nombre)
        CrearPersonaje.rechazo(nombre)?.let { return terminarCreacion(false, nombre, -1, it) }
        // Ya está en la cuenta: es el pedido. O la app lo pidió antes de una caída y la respuesta se perdió, o ya estaba (otra vez que la
        // respuesta no llegó a la app, o lo creaste tú en el juego): se usa ese (v1.260; antes decía que el nombre estaba en uso).
        personajes.firstOrNull { it.nombre.equals(nombre, ignoreCase = true) }?.let {
            return terminarCreacion(true, it.nombre, it.ranura, "", yaEstaba = !creacionMandada)
        }
        val total = if (espacios > 0) espacios else CrearPersonaje.espacios(0, 0)
        val ranura = CrearPersonaje.espacioLibre(total, personajes.map { it.ranura })
            ?: return terminarCreacion(false, nombre, -1, "La cuenta no tiene espacios libres: usa los $total que tiene.")
        ranuraDeCreacion = ranura
        creacionEnviadaEn = ahora
        creacionMandada = true
        val sexo = if (nuevo.sexo == CrearPersonaje.FEMENINO) CrearPersonaje.FEMENINO else CrearPersonaje.MASCULINO
        linea("Creando a $nombre en el espacio ${ranura + 1} de $total (${if (sexo == CrearPersonaje.FEMENINO) "femenino" else "masculino"}, " +
            "peinado ${nuevo.peinado}, color ${nuevo.colorDePelo}).")
        alEvento(Evento.Creando("Pidiendo al juego que cree a $nombre (espacio ${ranura + 1} de $total)"))
        enviar(Armar.chMakeChar3(nombre, ranura, nuevo.colorDePelo.coerceIn(CrearPersonaje.COLORES), nuevo.peinado.coerceIn(CrearPersonaje.PEINADOS),
            CrearPersonaje.HUMANO, sexo))
    }

    private fun creado(p: Personaje?) {
        val nuevo = cuenta?.crear ?: return
        if (creacionTerminada) return
        val nombre = p?.nombre?.takeIf { it.isNotBlank() } ?: CrearPersonaje.normalizar(nuevo.nombre)
        val ranura = p?.ranura ?: ranuraDeCreacion
        if (p != null && personajes.none { it.gid == p.gid }) personajes = personajes + p
        terminarCreacion(true, nombre, ranura, "")
    }

    private fun rechazoDeCreacion(codigo: Int) {
        val nuevo = cuenta?.crear ?: return
        if (creacionTerminada) return
        val texto = CrearPersonaje.textoDelRechazo(codigo)
        linea("El juego no creó el personaje (código $codigo).")
        terminarCreacion(false, CrearPersonaje.normalizar(nuevo.nombre), -1, texto)
    }

    /** Avisa cómo terminó y suelta la cuenta: la sesión solo había entrado a crear. */
    private fun terminarCreacion(ok: Boolean, nombre: String, ranura: Int, motivo: String, yaEstaba: Boolean = false) {
        creacionTerminada = true
        alEvento(Evento.Creacion(ok, nombre, ranura, motivo, yaEstaba))
        detener(when {
            !ok -> motivo
            yaEstaba -> "$nombre ya estaba en la cuenta (espacio ${ranura + 1})."
            else -> "Personaje creado: $nombre (espacio ${ranura + 1})."
        })
    }

    // ── Bot ──────────────────────────────────────────────────────────────────────────────────────

    /**
     * Lo apagaste tú desde la pantalla («Apagar bot»): la app no lo vuelve a encender sola (ni al llegar a un mapa, ni
     * al volver de la tienda) hasta que toques «Encender».
     */
    @Volatile var pausadoPorTi = false

    /**
     * Enciende el bot del juego (como el interruptor «Auto Caça»). Lo apagaste tú ([pausadoPorTi]): nada de la app lo enciende
     * (el botón «Encender» quita la pausa antes de llamar).
     */
    fun encenderBot() { if (paso == Paso.CAZANDO && !pausadoPorTi && refinoActivo?.terminado != false && purificacionActiva?.terminado != false) { linea("Pido encender el bot."); pedirBot("ligar") } }

    /**
     * Apagarlo manda sobre lo que lo iba a encender: el viaje que esperaba llegar para cazar, el que aún pregunta los canales
     * y la orden de encender al guardar la config. Antes esas dos seguían: el viaje salía igual a los 4 s y, si la respuesta del
     * guardado llegaba ya en un mandado (la tienda, el Mestre), encendía el bot en la ciudad.
     */
    fun apagarBot() {
        encenderTrasGuardar = false; encenderAlGuardarla = false
        if (paso == Paso.CAZANDO) { cazarAlLlegar = null; canalPedido = null; linea("Pido apagar el bot."); pedirBot("desligar") }
    }

    /** Un guardado a la vez: dos con la misma revisión chocan («conflito-de-revisao») y uno se pierde. */
    private var aplicarEnCurso = 0L
    private var configEnCola: org.json.JSONObject? = null
    private val rechazosConfig = RechazosConfig()
    private var configEnviada: org.json.JSONObject? = null
    /**
     * La config de un guardado que no tuvo respuesta en 10 s, mientras se pide la revisión actual: si el servidor ya la tiene,
     * se guardó; si no (o si la revisión tampoco llega), se reintenta en 1 min. Antes se soltaba al vencer el guardado y, si la
     * revisión no llegaba, no quedaba nada que reintentar aunque la bitácora dijera «la reintento en 1 min».
     */
    private var configSinConfirmar: org.json.JSONObject? = null
    private var aplicarId: Int? = null
    private var refrescoConfigId: Int? = null
    private var refrescoConfigDesde = 0L
    /** Guardados que chocaron seguidos por revisión (se reintenta hasta 2; la cuenta vuelve a cero a los 10 min). */
    private var conflictosSeguidos = 0
    private var ultimoConflictoEn = 0L

    /**
     * La config que no se pudo guardar (al llegar a un mapa, al salir de la praça…): se reintenta cada minuto, hasta 3 veces,
     * y mientras tanto nada enciende el bot (cazaría con la config vieja: la de adentro de la praça no trae tus ignorados).
     */
    @Volatile var configSinGuardar: org.json.JSONObject? = null
        private set
    private var configSinGuardarIntentos = 0
    private var configSinGuardarEn = 0L
    private var encenderAlGuardarla = false
    /** Lo que se está mandando es el reintento de [configSinGuardar]: si falla, cuenta como otro intento de la misma. */
    private var reintentandoSinGuardar = false

    private fun recordarConfigSinGuardar(c: org.json.JSONObject?) {
        c ?: return
        // Lo que falla es el reintento (una copia: [RechazosConfig.limpiar] siempre arma otra): sigue la misma cuenta. Antes, por
        // ser otro objeto, la cuenta volvía a cero y se reintentaba cada minuto para siempre con el bot apagado.
        if (reintentandoSinGuardar && configSinGuardar != null) reintentandoSinGuardar = false
        else if (configSinGuardar !== c) { configSinGuardar = c; configSinGuardarIntentos = 0 }
        configSinGuardarEn = ahora
        encenderAlGuardarla = encenderAlGuardarla || encenderTrasGuardar
    }

    /**
     * El servidor tiene la config que se mandó: ya no queda nada que reintentar. También se suelta la orden de encender de la
     * que no se guardaba (antes quedaba puesta y el reintento de otra config, más tarde, encendía el bot sin que nadie lo pidiera).
     */
    private fun configConfirmada() {
        rechazosConfig.aceptada(); conflictosSeguidos = 0
        configSinGuardar = null; configSinGuardarIntentos = 0; encenderAlGuardarla = false; reintentandoSinGuardar = false
    }

    /** La config que esperaba ya está guardada: enciende el bot, como se pidió al guardarla (salvo que lo apagaras tú). */
    private fun encenderTrasGuardarla(revision: Int?) {
        encenderTrasGuardar = false
        if (pausadoPorTi) linea("Config del bot guardada (revisión $revision). El bot sigue apagado: lo apagaste tú.")
        else {
            linea("Config del bot guardada (revisión $revision). Enciendo el bot.")
            if (botLigado != true) pedirBot("ligar")
        }
    }

    /**
     * ¿El servidor tiene la config que se mandó? Mismos campos y valores aunque cambie su orden, sin el almacén (no se manda).
     * Cualquier otra diferencia cuenta: guardarla de nuevo no cuesta nada; darla por guardada sin estarlo, sí.
     */
    private fun mismaConfig(delServidor: org.json.JSONObject, enviada: org.json.JSONObject): Boolean =
        canonica(delServidor, raiz = true) == canonica(enviada, raiz = true)

    // ── Cuántas veces se guarda la config y qué cambia (v1.185) ────────────────────────────────────────────────
    /** Los guardados de la última hora: cuándo y qué campos cambiaron contra el anterior. */
    private val guardadosDeConfig = ArrayDeque<Pair<Long, Set<String>>>()
    private var ultimaConfigGuardada: org.json.JSONObject? = null
    private var avisoDeGuardadosEn = Long.MIN_VALUE / 2

    /**
     * Para el diagnóstico: cuántas veces se guardó la config en la última hora y qué campos cambiaron más. Una config que se guarda en
     * cada vuelta (dos lógicas que se la pelean) dejaba sin turno al equipo y al mapa (la noche sin refino de KnightSkuner).
     */
    val resumenGuardadosDeConfig: String get() {
        // Solo los de la última hora (v1.312): la cola se recorta al guardar otra, así que horas después del último guardado el
        // diagnóstico seguía contando aquellos como de «la última hora».
        val t = ahora
        val l = synchronized(guardadosDeConfig) { guardadosDeConfig.filter { t - it.first <= 3_600_000L } }
        if (l.isEmpty()) return "sin guardados en la última hora"
        val campos = l.flatMap { it.second }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(4)
        return "${l.size} guardado${if (l.size == 1) "" else "s"} en la última hora" +
            (if (campos.isNotEmpty()) " · cambió: " + campos.joinToString(", ") { "${it.key} (${it.value})" } else "")
    }

    private fun anotarGuardadoDeConfig(c: org.json.JSONObject) {
        val antes = ultimaConfigGuardada
        val cambios = if (antes == null) emptySet() else (antes.keys().asSequence() + c.keys().asSequence()).toSet()
            .filter { k -> k != "armazem" && canonica(antes.opt(k)) != canonica(c.opt(k)) }.toSet()
        ultimaConfigGuardada = org.json.JSONObject(c.toString())
        val n = synchronized(guardadosDeConfig) {
            guardadosDeConfig.addLast(ahora to cambios)
            while (guardadosDeConfig.isNotEmpty() && ahora - guardadosDeConfig.first().first > 3_600_000L) guardadosDeConfig.removeFirst()
            guardadosDeConfig.size
        }
        // Muchos en una hora: se dice una vez por hora qué campo oscila, para encontrar quién se la pelea.
        if (n >= GUARDADOS_PARA_AVISAR && ahora - avisoDeGuardadosEn > 3_600_000L) {
            avisoDeGuardadosEn = ahora
            linea("Config: se guardó $n veces en la última hora; ${resumenGuardadosDeConfig.substringAfter(" · ", "sin campos distintos")}.")
        }
    }

    /** El texto de [v] con los campos en orden fijo (los números como decimales: 1 y 1.0 son lo mismo). */
    private fun canonica(v: Any?, raiz: Boolean = false): String = when (v) {
        is org.json.JSONObject -> v.keys().asSequence().filter { !(raiz && it == "armazem") }.sorted()
            .joinToString(",", "{", "}") { org.json.JSONObject.quote(it) + ":" + canonica(v.opt(it)) }
        is org.json.JSONArray -> (0 until v.length()).joinToString(",", "[", "]") { canonica(v.opt(it)) }
        is Number -> v.toDouble().toString()
        is String -> org.json.JSONObject.quote(v)
        else -> v.toString()
    }

    private fun reintentarConfigSinGuardar() {
        val c = configSinGuardar ?: return
        if (configuracionPendiente || enMandado || viajando || muerto || !protocoloEstable || ahora - configSinGuardarEn < 60_000) return
        if (configSinGuardarIntentos >= 3) {
            // Tres reintentos sin guardarla: se deja (sigue con la config que tiene el servidor). Si no, el bot se quedaba
            // apagado para siempre: mientras haya una config sin guardar, nada lo enciende.
            linea("Config: no se guardó en 3 reintentos; sigo con la que tiene el servidor.")
            configSinGuardar = null; configSinGuardarIntentos = 0; encenderAlGuardarla = false; reintentandoSinGuardar = false
            return
        }
        configSinGuardarIntentos++; configSinGuardarEn = ahora
        linea("Config: reintento guardar la que no se guardó ($configSinGuardarIntentos de 3).")
        encenderTrasGuardar = encenderAlGuardarla && !pausadoPorTi
        reintentandoSinGuardar = true
        guardarConfig(c)
    }
    val configuracionPendiente: Boolean get() = aplicarEnCurso != 0L || refrescoConfigId != null || configEnCola != null

    private fun refrescarRevisionConfig() {
        if (refrescoConfigId != null) return
        refrescoConfigId = requestId
        refrescoConfigDesde = ahora
        pedirBot("pedir")
    }

    /** Guarda una config armada con [EditarConfig] (el botón «Salvar» del menú del juego). */
    fun guardarConfig(config: org.json.JSONObject) = guardarConfig(config, false)

    /** El guardado en curso es el de [seguirA]: no se anota ni cuenta entre los que oscilan. */
    private var guardadoCallado = false

    /**
     * Le dice al Bot de quien solo apoya a quién seguir (v1.392, [EditarConfig.aQuienSigue]): el personaje [id] o, con null, el líder. En la ronda cambia cada
     * rato: sin una línea en la bitácora por cada vez. False si ahora no se puede (otro guardado en curso, todavía sin su config).
     */
    fun seguirA(config: org.json.JSONObject, id: Long?): Boolean {
        if (paso != Paso.CAZANDO || configuracionPendiente) return false
        guardarConfig(EditarConfig.aQuienSigue(config, id), true)
        return aplicarEnCurso != 0L
    }

    private fun guardarConfig(config: org.json.JSONObject, callado: Boolean) {
        if (paso != Paso.CAZANDO) return
        // Una config nueva (no el reintento de la que no se guardó) manda sobre aquella.
        if (configSinGuardar != null && config !== configSinGuardar) { configSinGuardar = null; configSinGuardarIntentos = 0; encenderAlGuardarla = false; reintentandoSinGuardar = false }
        if (aplicarEnCurso != 0L || refrescoConfigId != null) {
            // Espera la respuesta del anterior y sale con la revisión nueva (si llegan varios, va el último).
            configEnCola = config
            return
        }
        val c = rechazosConfig.limpiar(config)
        c.remove("armazem") // el juego tampoco la manda: el almacén se cambia aparte
        if (rechazosConfig.bloqueada(c)) {
            if (encenderTrasGuardar) { encenderTrasGuardar = false; linea("No enciendo: configuración rechazada sin cambios.") }
            return
        }
        guardadoCallado = callado
        if (callado) ultimaConfigGuardada = org.json.JSONObject(c.toString())
        else { linea("Guardo la config del bot."); anotarGuardadoDeConfig(c) }
        aplicarEnCurso = ahora
        aplicarId = requestId
        configEnviada = c
        pedirBot("aplicar", org.json.JSONObject().put("baseRevision", revisionConfig).put("config", c))
    }

    /**
     * Viaja a [mapa] (id del juego, con o sin «@cN») y, al llegar, guarda [config] si viene (por
     * ejemplo, qué monstruos ignorar para buscar un objeto) y enciende el bot. Si la config no se
     * guarda, no lo enciende: cazaría con la config vieja.
     */
    fun viajarYCazar(mapa: String, config: org.json.JSONObject? = null) {
        // Tampoco a mitad de encajar una carta (v1.185: la pieza está quitada unos segundos; el viaje se pide de nuevo en la vuelta siguiente).
        if (paso != Paso.CAZANDO || refinoActivo?.terminado == false || purificacionActiva?.terminado == false || pracaActiva?.terminado == false ||
            encajeActivo?.terminado == false || monedaActiva?.terminado == false) return
        // Tampoco en una visita a la Kafra o al Mestre (v1.211): la visita volvía a su ciudad a los 20 s con el bot encendido por la
        // llegada y, al terminar, volvía al mapa de antes (deshacía tu viaje); la del Mestre además contaba como fallida.
        (armazemActivo?.takeIf { !it.terminado }?.let { "guardando en el almacén de la Kafra" }
            ?: claseActiva?.takeIf { !it.terminado }?.let { "en la visita al Maestro para el cambio de clase" }
            ?: torreActiva?.takeIf { !it.terminado }?.let { "en la Torre sin Fin (la subida no se deja a medias)" })?.let { ocupado ->
            linea("No viajo a ${Lugar.base(mapa)}: estoy $ocupado; al terminar vuelvo a cazar solo (después elige el mapa otra vez).")
            return
        }
        // A mitad de un cambio de espacio de las builds de puntos (v1.246; dura unos segundos): el viaje se hace al terminar. Antes salía
        // ya, la llegada encendía el bot, el juego no dejaba cambiar («en combate») y al terminar volvía al mapa de antes (deshacía tu
        // viaje). Si el cambio es para entrar a la praça, como en la praça: no se viaja.
        vagaActiva?.takeIf { !it.terminado }?.let { v ->
            if (v.conDespues) avisarVaga("No viajo a ${Lugar.base(mapa)}: estoy pasando al espacio de pelea para entrar a la plaza; al salir vuelvo a cazar solo.")
            else if (v.viajarAlTerminar(mapa, config)) linea("Builds de puntos: estoy cambiando de espacio; viajo a ${Lugar.base(mapa)} apenas termine (unos segundos).")
            return
        }
        // Un viaje nuevo (tu botón, el piloto) manda sobre una compra a medias: si no, la compra seguía yendo a la tienda y al
        // terminar volvía al mapa viejo, deshaciendo tu viaje.
        mandado?.takeIf { !it.terminado }?.let { it.abandonar(manos, "viajo a ${Lugar.base(mapa)}"); mandado = null }
        // Un viaje nuevo (el autopiloto, el pase, al revivir…) manda sobre el destino de la vuelta pendiente; su config (la de antes de una
        // praça), si el viaje nuevo no trae otra, se lleva igual (v1.200: antes se perdía con tus ignorados).
        val configDeLaVuelta = regresoPendiente?.second
        regresoPendiente = null; regresoIntentos = 0
        cazarAlLlegar = mapa.substringBefore('@')
        configAlLlegar = config ?: configDeLaVuelta
        // Mismo mapa pero otro canal pedido («@c2»): sí hay que viajar (la EXP del grupo es por canal).
        if (mapaSinExtension() == cazarAlLlegar && ('@' !in mapa || Lugar.de(mapa) == mapaConCanal)) {
            linea("Ya estoy en $mapa: " + (if (config != null) "guardo la config y " else "") + "enciendo el bot.")
            llegue(); return
        }
        if ('@' in mapa) { viajarYa(mapa); return }
        // Primero pregunta cuánta gente hay en cada canal; si no contesta en 4 s, viaja sin elegir.
        canalPedido = mapa; canalPedidoEn = ahora
        enviar(Armar.czPedirCanales(mapa))
    }

    private var canalPedido: String? = null
    private var canalPedidoEn = 0L

    /**
     * Que revise sola, cazando, si en otro canal de su mapa hay bastante más gente (v1.366: ahí el juego pone más monstruos; donde no,
     * bastante menos: [conMasGente]), cada [REVISAR_CANAL_MS], también con el piloto de misiones o el pase. Lo pone la app. Igual solo lo
     * hace quien elige su canal: la principal (o el líder) y el acompañante que caza por su cuenta (su prueba de clase sola, o sin
     * grupo); el que sigue al líder va al canal del líder.
     */
    @Volatile var revisarCanales = false
    /**
     * ¿En este mapa los monstruos tardan en volver (la Guarida de los Jefes: de 10 a 20 min)? Lo pone la app. Ahí los que vuelven se
     * reparten entre los del canal, así que se sigue entrando al más vacío (v1.366).
     */
    @Volatile var tardanEnVolver: ((String) -> Boolean)? = null
    /** Lo último que dijo el servidor de la población de cada mapa donde cazó (v1.366; [recibirPoblacion]). */
    private val poblaciones = java.util.concurrent.ConcurrentHashMap<String, Canales.Poblacion>()
    /** La población de [mapa] según la última ficha que mandó el servidor, o null si aún no mandó ninguna. */
    fun poblacionDe(mapa: String): Canales.Poblacion? = poblaciones[Lugar.base(mapa)]
    /**
     * ¿En [mapa] conviene el canal con más gente (v1.366)? Es la regla del juego: donde hay más jugadores nacen más monstruos. No donde
     * tardan en volver ([tardanEnVolver]) ni donde el servidor dijo que la población de ese mapa no crece ([Canales.Poblacion.crece]):
     * ahí, el más vacío, como antes.
     */
    fun conMasGente(mapa: String): Boolean {
        val base = Lugar.base(mapa)
        return tardanEnVolver?.invoke(base) != true && poblaciones[base]?.crece != false
    }
    /** Por qué ese canal, para el registro. */
    private fun motivoDelCanal(base: String, masGente: Boolean): String = when {
        masGente -> "el de más gente: donde hay más jugadores el juego pone más monstruos"
        tardanEnVolver?.invoke(base) == true -> "el más vacío: aquí los monstruos tardan en volver y se reparten"
        else -> "el más vacío: en este mapa la población no crece con la gente"
    }
    /** El mapa de la última revisión de canal y cuándo (al entrar a un mapa ya se eligió su canal: la primera, 15 min después). */
    private var canalRevisadoMapa = ""
    private var canalRevisadoEn = 0L
    /** La lista de canales que se pidió para revisar (el mapa base) y cuándo; no la de un viaje ([canalPedido]). */
    private var canalRevision: String? = null
    private var canalRevisionEn = 0L

    /** Cazando: cada [REVISAR_CANAL_MS] pregunta cuánta gente hay en cada canal de su mapa (ver [revisarCanales]). */
    private fun revisarCanal() {
        canalRevision?.let { if (ahora - canalRevisionEn > 10_000) canalRevision = null }
        if (!revisarCanales || paso != Paso.CAZANDO || !protocoloEstable || enMandado || viajando || muerto || configuracionPendiente ||
            pruebaCanalPase || pausadoPorTi || turnoDePraca != null || pracaActiva?.terminado == false || canalRevision != null) return
        val base = mapaSinExtension()
        if (base.isBlank() || esMapaDeCaza?.invoke(base) == false || base in Praca.CIUDADES) return
        // El que sigue al líder va al canal del líder (salvo en su prueba de clase sola, donde no lo sigue). También al del otro teléfono (v1.385).
        val cg = configEfectiva()
        if (cg.activo && !cg.soyLider(miNombre) && !noSeguirAlLider) return
        if (base != canalRevisadoMapa) {
            canalRevisadoMapa = base; canalRevisadoEn = ahora
            // Recién llegada (v1.366): la población de su canal, para saber si en este mapa crece con la gente ([conMasGente]).
            enviar(Armar.czPedirPoblacion(base))
            return
        }
        if (ahora - canalRevisadoEn < REVISAR_CANAL_MS) return
        canalRevisadoEn = ahora
        canalRevision = base; canalRevisionEn = ahora
        enviar(Armar.czPedirCanales(base))
        // Y la población de ahora (v1.366): con la de cada revisión se ve cuántos monstruos pone el juego por jugador en este mapa.
        enviar(Armar.czPedirPoblacion(base))
    }

    /**
     * Con la lista de canales de [base] que pidió [revisarCanal]: se cambia si en otro hay bastante más gente que en el suyo (v1.366:
     * ahí el juego pone más monstruos; donde no conviene, [conMasGente], bastante menos), sin contar a los del grupo que están con ella
     * (también cuentan en su canal). Bastante = 2 o más de diferencia y el doble ([Canales.convieneCambiar]: cambiar cuesta unos
     * segundos de caza). El grupo la sigue: el canal es parte del lugar del líder.
     */
    private fun decidirCambioDeCanal(base: String, lista: List<Canales.Canal>) {
        if (paso != Paso.CAZANDO || enMandado || viajando || muerto || pausadoPorTi || mapaSinExtension() != base || lista.size < 2) return
        val mio = Lugar.canal(mapaConCanal)
        val actual = lista.firstOrNull { it.n == mio } ?: return
        val nuestros = 1 + (estadoGrupo?.miembros?.count { !it.yo && it.online && it.lugar == mapaConCanal } ?: 0)
        val otrosAqui = (actual.jugadores - nuestros).coerceAtLeast(0)
        val masGente = conMasGente(base)
        val mejor = Canales.elegir(lista.filter { it.n != mio }, masGente)
        if (mejor == null || !Canales.convieneCambiar(otrosAqui, mejor, masGente)) {
            // Se queda: lo que se ve en su canal es con cuántos compite (el autopiloto lo usa al comparar mapas).
            alEvento(Evento.Canal(base, otrosAqui, 0, masGente))
            return
        }
        val lider = configEfectiva().let { it.activo && it.soyLider(miNombre) }
        linea("Canal: en el $mio hay $otrosAqui jugador(es) más y en el ${mejor.n}, ${mejor.jugadores}; me cambio al ${mejor.n}, " +
            motivoDelCanal(base, masGente) + (if (lider) " (el grupo viene conmigo)." else "."))
        alEvento(Evento.Canal(base, mejor.jugadores, lista.sumOf { it.jugadores }, masGente))
        viajarYCazar("$base@c${mejor.n}")
    }

    /**
     * La población de un canal que mandó el servidor (v1.366; la pide [revisarCanal] al llegar a un mapa y en cada revisión): se guarda
     * para saber si en ese mapa crece con la gente ([conMasGente]) y se anota, que con los números de cada revisión se ve cuántos
     * monstruos pone el juego por jugador.
     */
    private fun recibirPoblacion(p: Canales.Poblacion) {
        poblaciones[p.mapa] = p
        linea(p.texto())
    }

    private fun viajarYa(destino: String) {
        canalPedido = null
        canalDeViaje = if ("@c" in destino) Lugar.base(destino) to Lugar.canal(destino) else null
        CoordinadorDeGrupo.anotarListo(miNombre, -1)
        linea("Viajo a $destino y al llegar " + (if (configAlLlegar != null) "guardo la config y " else "") + "enciendo el bot.")
        enviar(Armar.czViajar(destino))
    }

    private fun recibirCanales(texto: String) {
        // El mismo paquete trae la ficha del mapa (con `mapa` en vez de `canaisDe`): de ella, la población del canal (v1.366).
        Canales.leerPoblacion(texto)?.let { recibirPoblacion(it); return }
        val (de, lista) = Canales.leer(texto) ?: return
        canalesPase = Lugar.base(de) to lista
        // La revisión de cada 15 min (no un viaje): ¿otro canal de su mapa con bastante más gente (o, donde no conviene, menos)?
        canalRevision?.takeIf { canalPedido == null && de.substringBefore('@') == it }?.let { base ->
            canalRevision = null; decidirCambioDeCanal(base, lista); return
        }
        val pedido = canalPedido ?: return
        if (de.substringBefore('@') != pedido) return
        val masGente = conMasGente(pedido)
        val c = Canales.elegir(lista, masGente)
        if (c == null || lista.size < 2) {
            if (lista.isNotEmpty() && c == null) linea("Todos los canales de $pedido están llenos; voy sin elegir.")
            // Un solo canal: su gente es la de verdad (sin el total, para no torcer la parte que suele tocar en los mapas con varios).
            if (lista.size == 1 && c != null) alEvento(Evento.Canal(pedido, c.jugadores, 0, masGente))
            viajarYa(pedido); return
        }
        linea("Canales de $pedido: " + lista.joinToString(" · ") { "${it.n}: ${it.jugadores}${if (it.lleno) " (lleno)" else ""}" } +
            ". Elijo el ${c.n}, ${motivoDelCanal(Lugar.base(pedido), masGente)}.")
        alEvento(Evento.Canal(pedido, c.jugadores, lista.sumOf { it.jugadores }, masGente))
        viajarYa("$pedido@c${c.n}")
    }

    /** Una acción de misión (iniciar, finalizar, abandonar) y luego vuelve a pedir la lista. */
    fun mision(acao: String, id: String) {
        if (paso != Paso.CAZANDO) return
        linea("Misión: ${Textos.accionDeMision(acao)} «$id».")
        if (misionesV2.listo && misionesV2.tiene(id) || misionesV2.esPrueba(id)) {
            val nueva = when (acao) { "iniciar" -> "aceitar"; "finalizar" -> "receber"; else -> acao }
            enviar(Armar.czMisionV2(nueva, id))
        } else enviar(Armar.czMision(acao, id))
        pedirMisiones()
    }

    /** Una acción del canal nuevo (aceitar, receber, abandonar, ir) sobre una misión o un paso de la historia. */
    fun misionV2(acao: String, id: String, arma: Int? = null) {
        if (paso != Paso.CAZANDO) return
        linea("Misión (canal nuevo): $acao «$id»" + (arma?.let { " con el arma $it" } ?: "") + ".")
        enviar(Armar.czMisionV2(acao, id, arma))
        enviar(Armar.czPedirMisionesV2())
    }

    /**
     * El estilo de las misiones (v1.215): «aventura» (Aventura completa: la Historia anda) o «itens» (Só itens: la Historia queda parada),
     * como el selector de arriba de la ventana Misiones (`{v:1, acao:"estilo", estilo}` por el canal nuevo). El progreso queda guardado.
     */
    fun estiloMisiones(estilo: String) {
        if (paso != Paso.CAZANDO || estilo !in setOf("aventura", "itens")) return
        linea("Misiones: paso al estilo «${if (estilo == "aventura") "Aventura completa" else "Solo objetos"}».")
        enviar(Armar.json(Id.CZ_RAGIDLE_MISSOES_V2_ACAO, org.json.JSONObject().put("v", 1).put("acao", "estilo").put("estilo", estilo).toString()))
        enviar(Armar.czPedirMisionesV2())
    }

    /** Pide los diálogos de una escena de la historia. */
    fun pedirEscena(cena: String) {
        if (paso != Paso.CAZANDO) return
        linea("Historia: abro la escena «$cena».")
        enviar(Armar.json(Id.CZ_RAGIDLE_MISSOES_V2_ACAO, org.json.JSONObject().put("v", 1).put("acao", "historia-cena").put("cena", cena).toString()))
    }

    /** Da por vista una escena (con la opción elegida, si la pedía). */
    fun verEscena(cena: String, opcion: String?) {
        if (paso != Paso.CAZANDO) return
        linea("Historia: termino la escena «$cena»" + (opcion?.let { " eligiendo «$it»" } ?: "") + ".")
        val j = org.json.JSONObject().put("v", 1).put("acao", "historia-cena-vista").put("cena", cena)
        opcion?.let { j.put("opcao", it) }
        enviar(Armar.json(Id.CZ_RAGIDLE_MISSOES_V2_ACAO, j.toString()))
        misionesV2.olvidarEscena()
        enviar(Armar.czPedirMisionesV2())
    }

    /**
     * Sigue [b] con los puntos libres (null = dejar de seguir). Si el personaje ya renació y la build trae su parte trascendida
     * (v1.239), sigue esa: sus atributos cuentan los 52 puntos de más y sus habilidades, las del camino trascendido.
     */
    fun seguirBuild(b: Build?) {
        val sigue = b?.paraClase(claseActual)
        build = sigue
        habSaltadas.clear(); habSaltadasVeces.clear(); habPedida = null; atrPedido = null; atrSaltados.clear()
        // Si gastar los puntos para el cambio sigue valiendo con la build nueva lo vuelve a decir la app (cada 30 s); mientras, no.
        gastarPuntosParaCambio = false
        gastarPuntosSobrantes = false
        linea(when {
            b == null || sigue == null -> "Build: ya no reparto puntos."
            sigue !== b -> "Build: sigo «${sigue.nombre}», lo que sigue a «${b.nombre}» después del renacimiento, con los puntos libres."
            else -> "Build: sigo «${sigue.nombre}» con los puntos libres."
        })
    }

    /** La build que sigue ahora (la parte trascendida, si ya renació y la build la trae). */
    val buildQueSigue: Build? get() = build

    private fun avisarMochila() = alEvento(Evento.Mochila(mochila.todo()))

    private fun avisarPuntos() = alEvento(Evento.Puntos(atributos, puntosAtributo, puntosHabilidad))

    /** Un paso de la build por vez: espera la confirmación del servidor antes del siguiente. */
    private var ultimoAvisoBuild = ""

    /** Una sola vez por motivo, para no llenar la bitácora. */
    private fun avisoBuild(t: String) { if (t != ultimoAvisoBuild) { ultimoAvisoBuild = t; linea(t) } }

    /** ZC_RAGIDLE_BUILDS (4009): el retrato de las builds de puntos (al pedirlo y tras cada cambio). */
    private fun recibirVagas(texto: String) {
        val r = VagasDeAtributos.leer(texto) ?: return
        vagas = r; vagasEn = ahora; vagasSinRespuesta = 0
        // Un cambio hecho llega solo como respuesta a lo que pidió esta sesión (también si llegó tarde, tras darlo por perdido).
        r.resultado?.takeIf { it.acao == "trocar" && it.ok }?.let { vagaPuestaPorMi = r.activa == VagasDeAtributos.PELEA }
        vagaActiva?.takeIf { !it.terminado }?.respuesta(manos, r)
        vagaActiva?.takeIf { it.terminado && it !== vagaAtendida }?.let { vagaAtendida = it; alTerminarVaga(it) }
    }

    /** Lo que falta de la espera del juego entre cambios de espacio (ms). */
    private fun esperaDeVaga(): Long = vagas?.let { maxOf(0L, it.esperaRestanteMs - (ahora - vagasEn)) } ?: 0L

    private fun alTerminarVaga(v: MandadoDeVaga) {
        if (v.ok) {
            vagaFallos = 0; vagaFallidaHasta = 0L
            // Los puntos de la otra distribución: lo que no se dejó subir antes no vale para esta.
            atrSaltados.clear(); atrPedido = null
            return
        }
        if (v.cortado) return
        vagaFallos++
        // La espera que pidió el juego; si no la dijo, 2 min (30 min tras 3 seguidas: algo no lo deja).
        vagaFallidaHasta = ahora + (v.restanteMs?.plus(2_000) ?: if (vagaFallos >= 3) 30 * 60_000L else 2 * 60_000L)
    }

    private fun avisarVaga(t: String) { if (t != avisoDeVaga) { avisoDeVaga = t; linea(t) } }

    /**
     * Las builds de puntos (v1.244), cada segundo cazando, mientras la app maneje los espacios de este personaje ([vagaQueQuiero]): pide
     * el retrato (al conectar y cada 10 min) y, sin otro mandado, pasa al espacio que quiere: pausa el bot, cambia y vuelve a cazar.
     */
    private fun revisarVagas() {
        vagaActiva?.let { v ->
            if (!v.terminado) { v.tic(manos, botLigado); if (!v.terminado) return }
            if (v !== vagaAtendida) { vagaAtendida = v; alTerminarVaga(v) }
        }
        val pedida = vagaQueQuiero ?: (if (vagaPuestaPorMi) VagasDeAtributos.APOYO else null)
        // Sin que la app pida un espacio, la línea del Acólito con una build que pide INT o SUE igual pide el retrato (v1.246): si quedó en el
        // espacio de pelea, la build de siempre no se reparte ahí ([buildDeAtributos]) y vuelve al de apoyo.
        if (pedida == null && !vigilaElEspacioDePelea()) { sinEspacioPedidoDesde = -1L; return }
        if (!protocoloEstable || vagasSinRespuesta >= 3) return
        if (ahora - vagasPedidasEn > (if (vagas == null) 60_000L else 10 * 60_000L)) {
            if (vagas == null && vagasPedidasEn > 0 && ++vagasSinRespuesta >= 3) {
                linea("Builds de puntos: el juego no manda los espacios de atributos; reparto los puntos como siempre.")
                return
            }
            vagasPedidasEn = ahora; enviar(VagasDeAtributos.pedir())
        }
        val r = vagas ?: return
        // En el espacio de pelea sin que la app lo pida (tras reiniciarla se pierde quién lo puso; o su papel cambió): al minuto, al de
        // apoyo, donde están sus puntos de siempre. El minuto, porque al conectar la app tarda un momento en decir qué espacio quiere.
        val enElDePeleaSinPedirlo = pedida == null && r.activa == VagasDeAtributos.PELEA && VagaDePelea.puedeManejar(r)
        if (!enElDePeleaSinPedirlo) sinEspacioPedidoDesde = -1L else if (sinEspacioPedidoDesde < 0) sinEspacioPedidoDesde = ahora
        val quiero = pedida ?: VagasDeAtributos.APOYO.takeIf { enElDePeleaSinPedirlo && ahora - sinEspacioPedidoDesde >= 60_000L } ?: return
        if (r.activa == quiero || ahora < vagaFallidaHasta) return
        if (!VagaDePelea.puedeManejar(r)) {
            avisarVaga("Builds de puntos: no cambio de espacio porque " + (if (r.activa !in setOf(VagasDeAtributos.APOYO, VagasDeAtributos.PELEA)) "usas el espacio ${r.activa}"
                else "el espacio 2 tiene tus puntos guardados (con INT o SUE)") + "; los dejo como están.")
            return
        }
        if (!puedeCambiarDeEspacioAqui() || esperaDeVaga() > 0) return
        val regreso = mapaParaVolver.ifBlank { return }
        val porque = if (vagaQueQuiero == null) "ya no cazo con el espacio de pelea: vuelvo a mis atributos de siempre"
            else porQueLaVaga.ifBlank { if (quiero == VagasDeAtributos.PELEA) "para cazar sola" else "de vuelta con el grupo" }
        vagaActiva = MandadoDeVaga(quiero, regreso, porque).also { it.tic(manos, botLigado) }
    }

    /**
     * La build de los puntos de atributo (v1.244): en el espacio de pelea, [buildDePelea] (cazando sola o adentro de su praça, adonde entró
     * con él); con la app volviendo al de apoyo, ninguna (los puntos se reparten allá); sin el retrato de los espacios todavía (y la app
     * manejándolos), ninguna. Nunca la de siempre en el espacio de pelea: le pondría INT y dejaría de servir. Las habilidades siguen la
     * build de siempre: los espacios solo guardan atributos.
     */
    private fun buildDeAtributos(): Build? {
        val b = build ?: return null
        val quiero = vagaQueQuiero ?: (if (vagaPuestaPorMi) VagasDeAtributos.APOYO else null)
        if (quiero == null) {
            // Sin que la app pida un espacio (v1.246): la línea del Acólito con una build que pide INT o SUE no la reparte en el espacio de
            // pelea (le ponía INT y dejaba de servir; [revisarVagas] la vuelve al de apoyo) ni antes de saber en cuál está.
            if (!vigilaElEspacioDePelea()) return b
            val r = vagas ?: return if (vagasSinRespuesta >= 3) b else null
            return if (r.activa == VagasDeAtributos.PELEA && VagaDePelea.puedeManejar(r)) null else b
        }
        val r = vagas ?: return if (vagasSinRespuesta >= 3) b else null
        if (!VagaDePelea.puedeManejar(r) || r.activa != VagasDeAtributos.PELEA) return b
        val enPraca = pracaActiva?.terminado == false
        return if (quiero == VagasDeAtributos.PELEA || enPraca) buildDePelea?.paraClase(claseActual) else null
    }

    /** Si nada impide cambiar de espacio aquí: sin otro mandado, viva, quieta, sin pausa tuya y en un mapa de caza. */
    private fun puedeCambiarDeEspacioAqui(): Boolean =
        !(enMandado || muerto || viajando || configuracionPendiente || pausadoPorTi || pruebaCanalPase || regresoPendiente != null) &&
            esMapaDeCaza?.invoke(mapaSinExtension()) != false

    /**
     * Si la sesión está cambiando de espacio de las builds de puntos, o lo hará aquí en cuanto el juego la deje (1 min entre cambios), al
     * que pide la app (v1.246: el mapa para subir se elige con los atributos de ese espacio, no con los de antes del cambio).
     */
    val cambiandoDeEspacio: Boolean get() {
        if (vagaActiva?.terminado == false) return true
        val q = vagaQueQuiero ?: return false
        val r = vagas ?: return false
        return r.activa != q && VagaDePelea.puedeManejar(r) && ahora >= vagaFallidaHasta && puedeCambiarDeEspacioAqui()
    }

    /**
     * Las builds de puntos para el diagnóstico (v1.290): el espacio en uso, el que pide la app y por qué. null si la app no maneja los
     * espacios de este personaje y el juego no los mandó.
     */
    val textoDeEspacios: String? get() {
        val r = vagas
        val q = vagaQueQuiero
        if (r == null && q == null) return null
        val porque = porQueLaVaga.takeIf { it.isNotBlank() && q != null }?.let { " ($it)" } ?: ""
        return "Builds de puntos: " + when {
            r == null -> "quiero el espacio $q$porque; " + (if (vagasSinRespuesta >= 3) "el juego no manda los espacios" else "el juego todavía no los mandó")
            !VagaDePelea.puedeManejar(r) -> "espacio ${r.activa} en uso; no los cambio porque " +
                if (r.activa !in setOf(VagasDeAtributos.APOYO, VagasDeAtributos.PELEA)) "usas el espacio ${r.activa}" else "el espacio 2 tiene tus puntos guardados (con INT o SUE)"
            q == null -> "espacio ${r.activa} en uso; " +
                if (r.activa == VagasDeAtributos.PELEA && (vagaPuestaPorMi || vigilaElEspacioDePelea())) "vuelvo al 1, el de mis atributos de siempre"
                else "la app no los cambia (no soy el apoyo de la línea del Acólito)"
            r.activa == q -> "espacio ${r.activa} en uso$porque"
            else -> "espacio ${r.activa} en uso; paso al $q$porque"
        }
    }

    /**
     * Si la sesión vigila el espacio de pelea aunque la app no pida ninguno (v1.246): la línea del Acólito ([VagaDePelea.CLASES]) con una
     * build de siempre que pide INT o SUE en este nivel. Esa build nunca va en el espacio de pelea (INT y SUE en 1): si está ahí, lo puso
     * la app (tras reiniciarla no se sabe) o es de otro reparto, y repartirla le quitaba lo que lo hace servir.
     */
    private fun vigilaElEspacioDePelea(): Boolean {
        if (claseActual !in VagaDePelea.CLASES) return false
        val o = build?.paraClase(claseActual)?.fase(nivelBase.coerceAtLeast(1))?.objetivo ?: return false
        return o.int > 1 || o.luk > 1
    }

    private fun avanzarBuild() {
        val b = build ?: return
        if (ahora < esperarBuildHasta) return
        habPedida?.let {
            // Pasaron 4 s sin que el servidor la subiera: no se puede (falta requisito o nivel de clase).
            habSaltadas += it.id
            habSaltadasVeces[it.id] = (habSaltadasVeces[it.id] ?: 0) + 1
            linea("Build: el servidor no dejó subir ${it.nombre}; sigo con la siguiente.")
            habPedida = null
        }
        atrPedido?.let {
            // Pasaron 4 s sin respuesta del servidor: ese atributo se deja 5 min (si no, se pedía para siempre).
            atrSaltados[it] = ahora + 300_000
            linea("Build: el servidor no contestó al subir ${Atributos.NOMBRES_DEL_JUEGO[it]}; lo dejo 5 min.")
            atrPedido = null
        }
        val atr = atributos
        // Los atributos, con la build de su espacio de las builds de puntos (v1.244: la de pelea en el espacio 2 del apoyo puro).
        val ba = buildDeAtributos()
        if (puntosAtributo > 0 && ba == null) {
            avisoBuild("Build: guardo $puntosAtributo puntos de atributo hasta saber en qué espacio de las builds de puntos estoy (o hasta volver al de apoyo).")
        } else if (puntosAtributo > 0 && ba != null) {
            if (atr == null) {
                avisoBuild("Build: tengo $puntosAtributo puntos de atributo pero el servidor no mandó tus atributos; espero.")
            } else {
                val saltar = atrSaltados.filterValues { it > ahora }.keys
                val i = SeguirBuild.siguienteAtributo(ba, nivelBase.coerceAtLeast(1), atr, puntosAtributo, saltar)
                if (i != null) {
                    if (SeguirBuild.buildCumplida(ba, nivelBase.coerceAtLeast(1), atr))
                        avisoBuild("Build: ya tengo todo lo que pide la build; los puntos que sobran van a sus atributos, en proporción a lo que pide cada uno.")
                    enviar(Armar.czSubirAtributo(i))
                    atrPedido = i
                    esperarBuildHasta = ahora + 4_000
                    return
                }
                val fase = ba.fase(nivelBase.coerceAtLeast(1))
                avisoBuild(if (SeguirBuild.buildCumplida(ba, nivelBase.coerceAtLeast(1), atr))
                    "Build: guardo $puntosAtributo puntos de atributo: la build ya está completa y el siguiente punto de sus atributos cuesta más de lo que tengo (o ya están en 99)."
                else "Build: guardo $puntosAtributo puntos de atributo para lo que falta de la build (la fase Nv ${fase?.desde}–${fase?.hasta} y las siguientes): el siguiente punto cuesta más de lo que tengo${if (saltar.isNotEmpty()) " o espero a que el servidor deje subirlo" else ""}.")
            }
        }
        if (puntosHabilidad > 0) {
            val h = SeguirBuild.siguienteHabilidad(b, nivelesHab, habSaltadas) ?: rellenoParaElCambio() ?: return
            habPedida = h
            habPedidaNivel = nivelesHab[h.id] ?: 0
            enviar(Armar.czSubirHabilidad(h.id))
            esperarBuildHasta = ahora + 4_000
        }
    }

    /**
     * Con la build ya completa en esta clase y un cambio de clase que pide gastar todos los puntos: una habilidad que el servidor
     * deja subir, primero las pasivas útiles (maestrías, recuperación, esquiva, Doble Ataque…). Null si no toca o no hay ninguna.
     */
    private fun rellenoParaElCambio(): Build.HabilidadDeBuild? {
        // En la última clase (v1.200), solo con TODAS las habilidades de la build en su nivel (no basta con que no quede ninguna por
        // pedir: una que todavía no está en el árbol, por nivel de clase o requisito, se quedaría sin sus puntos).
        val sobrantes = !gastarPuntosParaCambio && gastarPuntosSobrantes &&
            build?.habilidades?.let { hs -> hs.isNotEmpty() && hs.all { (nivelesHab[it.id] ?: 0) >= it.nivel } } == true
        if (sobrantes) {
            val id = habilidadDeRelleno(paraLaBuild = true)
            if (id == null) {
                if (habilidadDeRelleno() != null) avisoBuild("Build: ya tengo todas las habilidades de la build y las demás son para otra arma: guardo los $puntosHabilidad puntos que sobran.")
                return null
            }
            avisoBuild("Build: ya tengo todas las habilidades de la build en su nivel y es la última clase: los $puntosHabilidad puntos que sobran van a las útiles que se pueden subir.")
            return Build.HabilidadDeBuild(id, (nivelesHab[id] ?: 0) + 1, "la habilidad $id", "")
        }
        if (!gastarPuntosParaCambio) return null
        // Una de la build que quedó saltada pero el servidor dice que se puede subir (su respuesta tardó más de 4 s): se reintenta
        // ella, hasta 3 veces, antes de gastar en otra (los puntos no vuelven: un relleno de más le quitaba uno a la build).
        build?.let { b -> SeguirBuild.siguienteHabilidad(b, nivelesHab) }
            ?.takeIf { it.id in habSaltadas && it.id in habSubibles && (habSaltadasVeces[it.id] ?: 0) < 3 }
            ?.let { h -> habSaltadas -= h.id; return h }
        val id = habilidadDeRelleno()
        if (id == null) { avisoBuild("Build: el cambio de clase pide gastar los $puntosHabilidad puntos de habilidad y el servidor no deja subir ninguna."); return null }
        avisoBuild("Build: la build ya no pide más habilidades de esta clase y el cambio de clase pide gastar los $puntosHabilidad puntos: los pongo en las que se pueden subir.")
        return Build.HabilidadDeBuild(id, (nivelesHab[id] ?: 0) + 1, "la habilidad $id", "")
    }

    /**
     * La que se sube de relleno: primero las útiles, después cualquiera que el servidor deje (nunca Berserk ni el Sacrificio). [paraLaBuild] (v1.385):
     * los puntos que sobran en la última clase no hay que gastarlos, así que van solo a lo que sirve con el arma de la build
     * ([LecturaCombate.sirveDeRelleno]); los que pide un cambio de clase, a cualquiera, como siempre.
     */
    private fun habilidadDeRelleno(paraLaBuild: Boolean = false): Int? =
        (UTILES_PARA_RELLENO.filter { it in habSubibles } + habSubibles)
            .firstOrNull { it !in habSaltadas && it !in NUNCA_DE_RELLENO && (!paraLaBuild || LecturaCombate.sirveDeRelleno(build, it)) }

    fun pedirMisiones() {
        if (paso != Paso.CAZANDO) return
        ultimoPedidoDeMisiones = ahora
        enviar(Armar.czPedirMisiones())
        if (misionesV2.listo) enviar(Armar.czPedirMisionesV2())
    }

    fun pedirEstadoDelBot() { if (paso == Paso.CAZANDO) pedirBot("pedir") }

    private fun pedirBot(verbo: String, extra: org.json.JSONObject? = null) {
        val id = requestId++
        pedidos[id] = verbo
        if (verbo == "pedir") ultimoPedidoDeEstado = ahora
        enviar(Armar.czBot(verbo, id, extra))
    }

    private var canalAparteAvisado = ""
    private val paginasCodex = PaginasDelCodex()
    // ── Pase de batalla (temporada) ──────────────────────────────────────────────────────────────
    private val temporada = TemporadaDelServidor()
    private var ultimoPedidoPase = Long.MIN_VALUE / 2
    private var ultimoPedidoEntero = Long.MIN_VALUE / 2
    /** Si esta sesión sigue su pase de batalla (lo pide cada minuto). */
    @Volatile var quierePase = false
    val pase: EstadoDelPase? get() = temporada.pase()

    /** Pide la temporada (CZ_RAGIDLE_TEMPORADA_ACAO 4026 {acao: pedir, base: rev}): llega completa o lo que cambió. */
    fun pedirPase(entero: Boolean = false) {
        if (paso != Paso.CAZANDO) return
        ultimoPedidoPase = ahora
        val o = org.json.JSONObject().put("acao", "pedir")
        if (!entero) temporada.rev?.let { o.put("base", it) } else ultimoPedidoEntero = ahora
        enviar(Armar.json(4026, o.toString()))
    }

    private fun recibirTemporada(t: String) {
        when (temporada.recibir(t)) {
            TemporadaDelServidor.Resultado.ACTUALIZADO -> temporada.pase()?.let {
                alEvento(Evento.Pase(it))
                // Lo que contestó al «Coletar todos» (v1.211), una vez por pedido. Si no se pudo, se espera 1 h para volver a probar.
                val r = temporada.resultado()
                if (!paseContestado && r?.optString("acao") == "resgatar-todos") {
                    paseContestado = true
                    val ok = r.optBoolean("ok", true)
                    paseEspera = if (ok) 10 * 60_000L else 60 * 60_000L
                    val texto = r.optString("texto").trim()
                    linea("Pase de Batalla: " + (if (ok) "recogí los premios liberados" else "no pude recoger los premios") + if (texto.isNotEmpty()) " ($texto)." else ".")
                }
                // Premios del pase liberados y sin recoger (v1.211): «Coletar todos», no más de una vez cada 10 min.
                if (it.premiosListos > 0 && ahora - paseRecogidoEn > paseEspera && paso == Paso.CAZANDO) {
                    paseRecogidoEn = ahora
                    paseContestado = false
                    linea("Pase de Batalla: ${it.premiosListos} premio${if (it.premiosListos == 1) "" else "s"} liberado${if (it.premiosListos == 1) "" else "s"}; los recojo («Recoger todos»).")
                    enviar(temporada.resgatarTodos())
                }
            }
            // Un cambio sobre un estado que no tengo: se pide entero (como el cliente), sin insistir más de cada 10 s.
            TemporadaDelServidor.Resultado.PEDIR_ENTERO -> if (ahora - ultimoPedidoEntero > 10_000) pedirPase(entero = true)
            TemporadaDelServidor.Resultado.NADA -> Unit
        }
    }

    private var codexRecibido = false
    private var codexPedidoEn = 0L
    private var codexIntentos = 0
    /** Si esta sesión pide al Codex el botín de cada monstruo (solo la principal, y solo si no lo tiene ya). */
    @Volatile var quiereCodex = false

    /**
     * Pide al Codex el botín de todos los monstruos (CZ_RAGIDLE_CODEX_ACAO 4068 {acao: especies}, como el cliente al
     * abrir el Codex). Si a la primera no contesta, a la segunda abre el Codex, pide y lo cierra. Hasta 3 veces.
     */
    private fun pedirCodex() {
        codexPedidoEn = ahora
        codexIntentos++
        val codex = { o: org.json.JSONObject -> enviar(Armar.json(4068, o.toString())) }
        if (codexIntentos == 1) {
            linea("Pido al Codex del servidor el botín de cada monstruo.")
            codex(org.json.JSONObject().put("acao", "especies"))
        } else {
            linea("El Codex no contestó; lo abro y vuelvo a pedir el botín (intento $codexIntentos).")
            codex(org.json.JSONObject().put("acao", "pedir").put("aberta", true).put("porCampo", true).put("base", org.json.JSONObject.NULL))
            codex(org.json.JSONObject().put("acao", "especies"))
            codex(org.json.JSONObject().put("acao", "fechar"))
        }
    }
    // ── Puntos del Codex (v1.182) ──────────────────────────────────────────────────────────────────

    /** Lo pone la app: gastar solo los puntos del Codex en sus atributos. */
    @Volatile var codexAutomatico = false
    /** Lo pone la app: cuánto vale cada atributo para este personaje (según su papel; ver [PuntosDelCodex.pesos]). */
    @Volatile var pesosCodex: () -> Map<String, Double> = { PuntosDelCodex.pesos(null, false) }
    /** Lo último que dijo el Codex de sus puntos y atributos (para la pantalla y el diagnóstico). */
    @Volatile var puntosDelCodex: PuntosDelCodex.Estado? = null
        private set
    private var codexAbiertoEn = 0L
    private var codexRetratoEnLaVuelta = false
    private var codexRevisadoEn = Long.MIN_VALUE / 2
    private var codexGasto: Pair<String, Int>? = null
    private var codexGastoEn = 0L
    private var codexGastosEnLaVuelta = 0
    private var codexRetratoPedidoEn = 0L
    private var codexGuardaAnotado = ""

    private fun accionDelCodex(o: org.json.JSONObject) = enviar(Armar.json(4068, o.toString()))
    private fun pedirRetratoDelCodex() = accionDelCodex(org.json.JSONObject().put("acao", "pedir").put("aberta", true).put("porCampo", true)
        .put("base", org.json.JSONObject.NULL))

    /**
     * Cazando, cada 20 min (la primera, a los 2 min de entrar): abre el Codex como el cliente, lee los puntos y los gasta de a un nivel,
     * esperando la confirmación de cada uno; al terminar lo cierra. Sin retrato en 15 s o sin confirmación en 10 s, lo cierra y vuelve a
     * mirar en 20 min.
     */
    private fun revisarPuntosDelCodex() {
        if (!codexAutomatico) { if (codexAbiertoEn != 0L) cerrarCodex(null); return }
        if (codexAbiertoEn != 0L) {
            val g = codexGasto
            if (!codexRetratoEnLaVuelta && ahora - codexAbiertoEn > 15_000) cerrarCodex("el Codex no mandó sus puntos")
            else if (g != null && ahora - codexGastoEn > 10_000) cerrarCodex("el servidor no confirmó el punto en ${PuntosDelCodex.nombre(g.first)}")
            return
        }
        // El botín del Codex (la principal, una vez por conexión) va antes: su respaldo también abre y cierra el Codex.
        if (quiereCodex && !codexRecibido && codexIntentos < 3) return
        if (ahora - cazandoDesde < 120_000 || ahora - codexRevisadoEn < 20 * 60_000) return
        codexAbiertoEn = ahora; codexRetratoEnLaVuelta = false; codexGasto = null; codexGastosEnLaVuelta = 0
        pedirRetratoDelCodex()
    }

    private fun recibirPuntosDelCodex(j: org.json.JSONObject) {
        val retrato = PuntosDelCodex.esRetrato(j)
        val nuevo = if (retrato) PuntosDelCodex.leer(j) else puntosDelCodex?.let { PuntosDelCodex.aplicar(it, j) }
        if (nuevo == null) {
            // Un parcial fuera de orden (o antes del retrato): se pide el retrato entero, como el cliente.
            if (!retrato && codexAbiertoEn != 0L && ahora - codexRetratoPedidoEn > 5_000) { codexRetratoPedidoEn = ahora; pedirRetratoDelCodex() }
            return
        }
        puntosDelCodex = nuevo
        if (codexAbiertoEn == 0L) return
        if (retrato) codexRetratoEnLaVuelta = true
        if (!codexRetratoEnLaVuelta) return
        codexGasto?.let { (eje, antes) ->
            val nivel = nuevo.ejes.firstOrNull { it.eje == eje }?.nivel ?: 0
            val rechazo = PuntosDelCodex.rechazo(j)
            when {
                nivel > antes -> {
                    linea("Codex: subo ${PuntosDelCodex.nombre(eje)} a Nv $nivel (quedan ${nuevo.disponibles} puntos).")
                    codexGasto = null; codexGastosEnLaVuelta++
                }
                rechazo != null || retrato -> { cerrarCodex("el servidor no aceptó el punto en ${PuntosDelCodex.nombre(eje)} (${rechazo ?: "sin motivo"})"); return }
                // Un parcial que no es la respuesta (otro cambio del Codex): se sigue esperando.
                else -> return
            }
        }
        gastarSiguienteDelCodex()
    }

    private fun gastarSiguienteDelCodex() {
        val e = puntosDelCodex ?: return
        if (codexGastosEnLaVuelta >= 60) { cerrarCodex(null); return }
        val eje = PuntosDelCodex.siguiente(e, pesosCodex())
        if (eje == null) {
            // Quedan puntos pero el que más conviene cuesta más: se guardan (se dice una vez por cada situación nueva).
            val pesos = pesosCodex()
            val mejor = e.ejes.filter { PuntosDelCodex.rinde(it, pesos) > 0 }.maxByOrNull { PuntosDelCodex.rinde(it, pesos) }
            if (e.disponibles > 0 && mejor != null) {
                val guarda = "${e.disponibles}:${mejor.eje}:${mejor.nivel}"
                if (guarda != codexGuardaAnotado) {
                    codexGuardaAnotado = guarda
                    linea("Codex: ${e.disponibles} punto${if (e.disponibles == 1) "" else "s"} libre${if (e.disponibles == 1) "" else "s"}; el siguiente que más conviene, " +
                        "${PuntosDelCodex.nombre(mejor.eje)} Nv ${mejor.nivel + 1}, cuesta ${mejor.costo}: los guardo.")
                }
            }
            cerrarCodex(null); return
        }
        codexGasto = eje.eje to eje.nivel; codexGastoEn = ahora
        accionDelCodex(org.json.JSONObject().put("acao", "gastar").put("eixo", eje.eje))
    }

    private fun cerrarCodex(motivo: String?) {
        if (codexAbiertoEn != 0L) accionDelCodex(org.json.JSONObject().put("acao", "fechar"))
        codexAbiertoEn = 0L; codexGasto = null; codexRevisadoEn = ahora
        motivo?.let { linea("Codex: $it; vuelvo a mirar en 20 min.") }
    }

    /** Diagnóstico del botín en grupo: objetos que cayeron al suelo a la vista y los que me llegaron, cada 5 min. */
    private var caidosAlSuelo = 0
    private var meLlegaron = 0
    private var ultimoDiagnosticoBotin = 0L
    private fun diagnosticoBotin() {
        if (ultimoDiagnosticoBotin == 0L) { ultimoDiagnosticoBotin = ahora; caidosAlSuelo = 0; meLlegaron = 0; return }
        if (ahora - ultimoDiagnosticoBotin < 300_000) return
        if (configDeGrupo.activo && (caidosAlSuelo > 0 || meLlegaron > 0))
            linea("Botín (5 min): cayeron al suelo $caidosAlSuelo objetos a la vista y me llegaron $meLlegaron.")
        ultimoDiagnosticoBotin = ahora; caidosAlSuelo = 0; meLlegaron = 0
    }
    private val estadosActivos = HashMap<Int, Int>()
    private fun estado(aid: Long, idx: Int, on: Boolean, v: Int) {
        // Registrar también estados desconocidos, sin asignarles fórmulas ni nombres inventados.
        if (aid != login?.aid || idx !in 0..4095) return
        combateObservado.estado(idx, on, v, ahora)
        val antes = HashMap(estadosActivos)
        if (on) estadosActivos[idx] = v else estadosActivos.remove(idx)
        if (antes != estadosActivos) alEvento(Evento.Estados(HashMap(estadosActivos)))
        if (idx == SalaDeMvp.ESTADO) monedaActiva?.takeIf { !it.terminado }?.estado(manos, on)
    }
    private fun mapaSinExtension(): String = mapa.removeSuffix(".gat").substringBefore('@')

    /**
     * El servidor dice que está en [dicho] (v1.344). Hay mapas aparte armados con el terreno de otro: «Carretera Nogg (2, Profundidades)»
     * (mag_dun02_p) es el de Carretera Nogg (2) (mag_dun02) con sus propios monstruos. Como con los canales, el nombre que manda es el del
     * terreno, el que el cliente tiene que cargar: al entrar a mag_dun02_p dice «mag_dun02.gat». Antes la app lo tomaba tal cual: el viaje no
     * llegaba nunca (60 s «viajando» con el bot apagado y otra vez a viajar), el grupo no se juntaba y de la tienda volvía al otro mapa.
     *
     * Es el del viaje que pedí si usa ese terreno; con el mismo nombre que antes sigue donde estaba (un teletransporte adentro del mapa, una
     * reconexión). Lo asegura el catálogo ([confirmarMapa]): true si hay que pedirlo porque el nombre no alcanza.
     */
    private fun anotarMapa(dicho: String): Boolean {
        val base = Lugar.base(dicho)
        // (Mientras espera los canales, el viaje todavía no se pidió: un teletransporte adentro del mapa no es la llegada.)
        val pedido = cazarAlLlegar?.takeIf { canalPedido == null }?.let { Lugar.base(it) }
        val elDeAntes = dicho.equals(terreno, ignoreCase = true)
        terreno = dicho
        when {
            pedido == base -> { mapa = dicho; mapaSinConfirmar = false }
            pedido != null && usaElTerrenoDe(pedido, base) -> { mapa = pedido; mapaSinConfirmar = true }
            elDeAntes -> return false
            else -> { mapa = dicho; mapaSinConfirmar = false }
        }
        return mapaSinConfirmar || base in terrenosDeVarios
    }

    /**
     * ¿[id] es un mapa aparte con el terreno de [otro] («mag_dun02_p» y «mag_dun02»)? Los dos son de caza: «yuno_fild06» no usa el de «yuno», ni
     * «gl_chyard_» (Guarida de los Jefes III, con su propio terreno) el de «gl_chyard».
     */
    private fun usaElTerrenoDe(id: String, otro: String): Boolean =
        id.length > otro.length + 1 && id.startsWith(otro + "_") && otro !in Praca.CIUDADES && esMapaDeCaza?.invoke(otro) != false && esMapaDeCaza?.invoke(id) != false

    /** Los terrenos que usa más de un mapa, según el catálogo («mag_dun02»): ahí el nombre del cambio de mapa no dice en cuál está (v1.344). */
    private var terrenosDeVarios: Set<String> = emptySet()

    private fun terrenosDeVariosEn(ids: List<String>): Set<String> {
        val todos = ids.toHashSet()
        // Cada prefijo hasta un «_» que también es un mapa del catálogo («mag_dun02» de «mag_dun02_p»).
        return ids.flatMap { id -> id.indices.filter { id[it] == '_' }.map { id.substring(0, it) }.filter { it in todos && usaElTerrenoDe(id, it) } }.toSet()
    }

    /** Para el registro: en cuál está, si el servidor lo llamó por su terreno. */
    private fun conTerrenoDeOtro(): String =
        if (mapaSinExtension() == Lugar.base(terreno)) "" else " (es ${mapaSinExtension()}, que usa ese terreno)"

    /**
     * En qué mapa está según el catálogo del servidor (`mapaAtual`, «prt_fild08@c2»; v1.344): con su nombre de verdad, también si usa el
     * terreno de otro. Llega al entrar a cada servidor de mapa y cuando se pide. Si no es el que se creía, se corrige y se sigue desde ahí.
     * (Solo entre los mapas de este terreno: las plazas, la Torre y las ciudades se reconocen por el nombre del cambio de mapa.)
     */
    private fun confirmarMapa(dicho: String?) {
        val real = Lugar.base(dicho.orEmpty())
        val suTerreno = Lugar.base(terreno)
        if (real.isBlank() || suTerreno.isBlank() || real != suTerreno && !usaElTerrenoDe(real, suTerreno)) return
        val creia = mapaSinExtension()
        val supuesto = mapaSinConfirmar
        mapaSinConfirmar = false
        if (real == creia) { if (supuesto) viajesSinLlegar.remove(creia); return }
        mapa = if (real == suTerreno) terreno else real
        linea("El juego dice que estoy en $real, no en $creia.")
        if (supuesto) contarViajeSinLlegar(creia)
        alEvento(Evento.MapaActual(mapaSinExtension()))
        llegue()
    }
    /**
     * Mapa con su canal («prt_fild08@c2»), para saber si estás en el mismo lugar que el grupo. El juego no pone el
     * canal en el nombre de tu mapa: manda lo que dice el grupo de ti; si no, el canal al que viajaste; si no, el 1.
     */
    val mapaConCanal: String get() = lugarConocido() ?: Lugar.de(mapa)
    /**
     * Adónde volver tras un mandado (tienda, refinador, praça): con su canal si se sabe; si no, el mapa solo, y al volver
     * se elige canal como en cualquier viaje (antes iba siempre al 1 aunque cazaras en otro).
     */
    val mapaParaVolver: String get() = lugarConocido() ?: Lugar.base(mapa)
    private fun lugarConocido(): String? {
        val base = Lugar.base(mapa)
        if (base.isBlank()) return ""
        if ("@c" in mapa) return Lugar.de(mapa)
        estadoGrupo?.miembros?.firstOrNull { it.yo && it.online && Lugar.base(it.mapa) == base && (it.canal > 0 || "@c" in it.mapa) }?.let { return it.lugar }
        canalDeViaje?.takeIf { it.first == base }?.let { return "$base@c${it.second}" }
        return null
    }
    /** El canal al que se viajó (mapa base → canal), para cuando el juego no lo dice. */
    private var canalDeViaje: Pair<String, Int>? = null

    /**
     * La app se reinició (o la retomaste de jugar a mano) con una visita a una praça a medias: vuelve a [destino] con la
     * config de antes ([config]) cuando pueda, como tras una caída. No pisa una vuelta que ya esté pendiente.
     */
    fun retomarVuelta(destino: String, config: org.json.JSONObject?) {
        if (regresoPendiente != null || destino.isBlank()) return
        regresoPendiente = destino to config; regresoIntentos = 0; regresoIntentoEn = 0L
    }

    /** La config que lleva la vuelta pendiente (la de antes de una praça cortada por una caída); null si no hay. */
    fun configDeLaVueltaPendiente(): org.json.JSONObject? = regresoPendiente?.second

    /**
     * La config de una vuelta pendiente (la de antes de una praça que cortó una caída, con tus ignorados) se devuelve apenas está cazando,
     * sin esperar el minuto de red estable ni el viaje (v1.200). Antes cualquier viaje en ese minuto (el pase, el autopiloto, al revivir)
     * soltaba la vuelta con su config y seguía con la de adentro de la praça, sin tus ignorados, también para los acompañantes, que toman
     * los de la principal. La vuelta sigue pendiente solo con su destino.
     */
    private fun devolverConfigPendiente() {
        val (destino, cfg) = regresoPendiente ?: return
        if (cfg == null || paso != Paso.CAZANDO || !conectada || configuracionPendiente || ahora - cazandoDesde < 5_000) return
        linea("Devuelvo la config de antes del mandado que cortó la caída (con tus ignorados); la vuelta a $destino sigue pendiente.")
        regresoPendiente = destino to null
        guardarConfig(cfg)
    }

    /** Retoma la vuelta a cazar que quedó pendiente (ver [regresoPendiente]). */
    private fun revisarRegreso() {
        val (destino, cfg) = regresoPendiente ?: return
        val base = destino.substringBefore('@')
        if (enMandado || viajando || muerto || !protocoloEstable || ahora - cazandoDesde < 10_000 || ahora - regresoIntentoEn < 30_000) return
        // En el grupo de otro líder, el grupo lo lleva con él (si no, iría a su mapa viejo y el grupo lo traería de vuelta).
        val cg = configEfectiva()
        // Solo si hay un líder que lo vaya a mover (conectado, vivo y cazando): con tu principal en el navegador cerrado,
        // desconectada o muerta, nadie lo traía y se quedaba en la ciudad con el bot apagado. Si no, vuelve sola.
        val lider = estadoGrupo?.takeIf { it.enGrupo }?.miembros?.firstOrNull { it.lider && !it.yo }
        // (En su prueba de clase sola el grupo no lo mueve: vuelve sola.)
        val loMueveElGrupo = !noSeguirAlLider && lider != null && lider.online && lider.vivo && lider.nombre.equals(cg.lider, ignoreCase = true) &&
            esMapaDeCaza?.invoke(Lugar.base(lider.mapa)) != false
        if (cg.activo && !cg.soyLider(miNombre) && loMueveElGrupo) {
            // La config que llevaba (p. ej. la de antes de una praça) sí se devuelve; el viaje lo decide el grupo.
            regresoPendiente = null; regresoIntentos = 0
            if (cfg != null) { linea("Devuelvo la config de antes del mandado (el grupo decide el mapa)."); guardarConfig(cfg) }
            return
        }
        if (mapaSinExtension() == base) {
            // La reconexión lo dejó ya en su mapa: falta que cace (si el bot quedó apagado por el viaje) y, si traía una
            // config (la de antes de una praça), ponerla aunque el bot ya esté encendido.
            regresoPendiente = null; regresoIntentos = 0
            if (cfg != null || botLigado != true && !pausadoPorTi) {
                linea("Ya estoy en $base tras la reconexión: " + listOfNotNull(if (cfg != null) "devuelvo la config de antes" else null,
                    if (pausadoPorTi) null else "enciendo el bot").joinToString(" y ") + ".")
                viajarYCazar(destino, cfg)
            }
            return
        }
        if (regresoIntentos >= REGRESOS_MAX) {
            linea("No pude volver a $base tras $REGRESOS_MAX intentos; me quedo aquí (el autopiloto o tú eligen el mapa).")
            regresoPendiente = null; regresoIntentos = 0; return
        }
        // Un mapa al que el viaje ya no llegó varias veces seguidas (v1.305): no se insiste (lo dijo la línea de ese viaje).
        if (base in mapasSinViaje()) {
            linea("No vuelvo a $base: el viaje no llegó las últimas ${VIAJES_SIN_LLEGAR_MAX} veces; me quedo aquí (el autopiloto o tú eligen el mapa).")
            regresoPendiente = null; regresoIntentos = 0; return
        }
        regresoIntentos++; regresoIntentoEn = ahora
        linea("Vuelvo a cazar a $base: el mandado o el viaje quedó a medias (intento $regresoIntentos).")
        // viajarYCazar suelta la vuelta pendiente (un viaje nuevo manda); esta ES la vuelta: se conserva con su cuenta.
        val pendiente = regresoPendiente
        val n = regresoIntentos
        // Desde el tercer intento, sin el canal: si ese canal se llenó, insistir en él dejaba al personaje en la ciudad.
        viajarYCazar(if (n >= 3) base else destino, cfg)
        regresoPendiente = pendiente; regresoIntentos = n
    }

    /** Al entrar o cambiar de mapa: si veníamos a cazar aquí, enciende el bot. */
    private fun llegue() {
        // Aquí sí se llega (v1.305): los viajes que no llegaron a este mapa se olvidan. (Si falta que el catálogo lo confirme, al confirmarlo.)
        if (!mapaSinConfirmar) viajesSinLlegar.remove(mapaSinExtension())
        val destino = cazarAlLlegar ?: return
        if (mapaSinExtension() != destino) return
        cazarAlLlegar = null
        // La vuelta pendiente a este mapa se cumplió; su config, si el viaje no traía otra, se pone igual (v1.200).
        var configDeLaVuelta: org.json.JSONObject? = null
        if (regresoPendiente?.first?.substringBefore('@') == destino) { configDeLaVuelta = regresoPendiente?.second; regresoPendiente = null; regresoIntentos = 0 }
        // Líder de grupo: llama a los suyos apenas llega (sin esperar al siguiente estado del grupo).
        if (configDeGrupo.activo) { grupo.forzarLlamada(); grupo.acabaDeLlegar(ahora); enviar(GrupoPaquetes.pedirEstado()) }
        val c = configAlLlegar ?: configDeLaVuelta
        configAlLlegar = null
        if (configDeGrupo.liderExterno && esMapaDeCaza?.invoke(destino) == false) {
            linea("Llegué a $destino con el grupo.")
            return
        }
        if (pausadoPorTi) {
            linea("Llegué a $destino. El bot sigue apagado: lo apagaste tú (tócale «Encender» para que cace).")
            if (c != null) guardarConfig(c)
            return
        }
        if (c != null) {
            linea("Llegué a $destino. Guardo la config y luego enciendo el bot.")
            encenderTrasGuardar = true
            guardarConfig(c)
        } else {
            linea("Llegué a $destino. Enciendo el bot.")
            if (botLigado != true) pedirBot("ligar")
        }
    }

    private fun recibirBot(texto: String) {
        val e = EstadoBot.leer(texto)?.conPatadas(nivelesHab)?.conSp(spHab) ?: return linea("No pude leer el estado del bot (${texto.length} caracteres).")
        val verbo = if (e.tipo == "resposta") e.requestId?.let { pedidos.remove(it) } else null
        // Una respuesta vencida no debe modificar ni la revisión ni la configuración publicada.
        if (e.tipo == "resposta" && e.requestId != null && verbo == null) return
        if (verbo == "aplicar" && e.requestId != aplicarId) return
        e.ligado?.let { botLigado = it }
        e.buffs?.let { b -> velocidadSegunElJuego.alEstado(b, claseActual, nivelBase) { linea(it) } }
        e.config?.let { ultimaConfigDelBot = it }
        e.revision?.let { if (e.config != null || e.tipo == "resposta") revisionConfig = it }
        if (e.tipo == "resposta") {
            if (refrescoConfigId != null && e.requestId == refrescoConfigId) {
                refrescoConfigId = null
                val sinConfirmar = configSinConfirmar; configSinConfirmar = null
                if (!e.ok || e.error != null || e.problemas.isNotEmpty() || e.revision == null) {
                    recordarConfigSinGuardar(configEnCola ?: sinConfirmar)
                    configEnCola = null; encenderTrasGuardar = false
                    linea("Config: no pude recuperar una revisión válida; cancelo el guardado pendiente" + (if (configSinGuardar != null) " (la reintento en 1 min)." else "."))
                } else if (sinConfirmar != null && configEnCola == null) {
                    // El guardado que no tuvo respuesta: si el servidor ya tiene esa config, se guardó (y se enciende si tocaba); si
                    // no, se reintenta en 1 min con la orden de encender. Antes se soltaba sin más. (Con otra en cola, va la nueva.)
                    if (e.config?.let { mismaConfig(it, sinConfirmar) } == true) {
                        configConfirmada()
                        if (encenderTrasGuardar) encenderTrasGuardarla(e.revision) else linea("Config del bot guardada (revisión ${e.revision}).")
                    } else {
                        recordarConfigSinGuardar(sinConfirmar); encenderTrasGuardar = false
                        linea("Config: el servidor no tiene la config que mandé; la reintento en 1 min.")
                    }
                }
            }
            val enviada = configEnviada
            var reintento = false
            when {
                !e.ok || e.error != null || e.problemas.isNotEmpty() -> {
                    linea("El bot no aceptó «${verbo ?: "el pedido"}»: " + (listOfNotNull(e.error?.let { Textos.errorDelBot(it) }) + e.problemas).joinToString(" · ").ifBlank { "sin detalle" })
                    if (verbo == "aplicar" && e.error == "config-invalida" && enviada != null) {
                        rechazosConfig.rechazada(enviada)
                        val nuevos = rechazosConfig.aprender(enviada, e.problemas)
                        if (rechazosConfig.aprenderReserva(e.problemas)) {
                            linea("Config: el juego no aceptó «Guardar SP para los buffs»; sigo sin eso.")
                            configEnCola = rechazosConfig.limpiar(configEnCola ?: enviada)
                            reintento = true
                        }
                        if (nuevos.isNotEmpty()) {
                            linea("Config: excluyo apoyos rechazados por el servidor ${nuevos.joinToString()}; reintento los cambios restantes.")
                            configEnCola = rechazosConfig.limpiar(configEnCola ?: enviada)
                            reintento = true
                        }
                    }
                    // Chocó con otra revisión: se vuelve a mandar con la nueva (como mucho 2 veces seguidas). Antes se perdía:
                    // la principal quedaba con la config de adentro de la praça (sin tus ignorados) y con el bot apagado.
                    if (verbo == "aplicar" && e.error == "conflito-de-revisao" && ahora - ultimoConflictoEn > 600_000) conflictosSeguidos = 0
                    if (verbo == "aplicar" && e.error == "conflito-de-revisao") ultimoConflictoEn = ahora
                    if (verbo == "aplicar" && e.error == "conflito-de-revisao" && enviada != null && configEnCola == null && conflictosSeguidos < 2) {
                        conflictosSeguidos++
                        configEnCola = enviada; reintento = true
                        linea("Config: chocó con otra revisión; la vuelvo a mandar con la nueva.")
                    }
                    if (verbo == "aplicar" && encenderTrasGuardar && !reintento && configEnCola == null) {
                        if (e.error != "config-invalida") recordarConfigSinGuardar(enviada)
                        encenderTrasGuardar = false
                        linea("No encendí el bot: la config nueva no se guardó y cazaría con la anterior" +
                            (if (configSinGuardar != null) " (la reintento en 1 min)." else "."))
                    }
                }
                verbo == "aplicar" && encenderTrasGuardar && configEnCola == null -> encenderTrasGuardarla(e.revision)
                verbo == "ligar" -> linea("Bot encendido.")
                verbo == "desligar" -> linea("Bot apagado.")
                verbo == "aplicar" -> if (!guardadoCallado) linea("Config del bot guardada (revisión ${e.revision}).")
            }
            if (verbo == "aplicar") {
                aplicarEnCurso = 0L; aplicarId = null; configEnviada = null
                if (e.ok && e.error == null && e.problemas.isEmpty()) configConfirmada()
                if (e.error == "conflito-de-revisao") refrescarRevisionConfig()
            }
        }
        alEvento(Evento.Bot(e))
        // El guardado que esperaba: con la revisión que acaba de llegar.
        if (aplicarEnCurso == 0L && refrescoConfigId == null) configEnCola?.let { c -> configEnCola = null; guardarConfig(c) }
    }

    // ── Conexión y estados ───────────────────────────────────────────────────────────────────────

    private fun entrarALaCuenta() {
        reentrando = false; entradaDeReentrada = false
        login = null
        olvidarLaLista()
        if (intentos > 0) refrescarConfig?.let { refrescar ->
            val nueva = refrescar()
            if (nueva != config) linea("El juego cambió: versión ${config.version} → ${nueva.version}, puente ${nueva.proxy}.")
            config = nueva
        }
        cambiarPaso(Paso.CUENTA)
        abrir(config.direccion, config.puerto)
    }

    /** Lo que se sabía de la lista de personajes: cada entrada al servidor de personajes la lee de nuevo. */
    private fun olvidarLaLista() {
        personajes = emptyList()
        elegido = null
        paginasPedidas = false
        paginasEsperadas = 0; paginasLlegadas = 0; ultimaPaginaEn = 0L
        estadoPin = null
        listaDesde = 0
        seleccionEnviada = false
        listaEntera = false; espacios = 0; listaNoticiaEn = 0L
        creacionEnviadaEn = 0L; ranuraDeCreacion = -1; listaPedidaTrasEspera = 0L
    }

    /**
     * La reentrada ([reentrar], v1.348): directo al servidor de personajes con la sesión de la cuenta que ya tenía, como la «retomada» del
     * cliente. Desde aquí es una entrada como cualquiera: si el servidor la rechaza o no contesta, se reintenta con la cuenta.
     */
    private fun entrarAPersonajes() {
        reentrando = false
        val s = login?.servidores?.firstOrNull() ?: return entrarALaCuenta()
        entradaDeReentrada = true
        olvidarLaLista()
        linea("Ver en vivo: entro de nuevo por el servidor de personajes (${s.nombre}) con la misma sesión de la cuenta.")
        cambiarPaso(Paso.PERSONAJES)
        abrir(s.ip, s.puerto)
    }

    /**
     * [conservarAnterior]: como el cliente del juego, la conexión al servidor de personajes queda abierta
     * hasta que el mapa acepta la entrada (el cliente la cierra en `setPing`, después de entrar).
     */
    private fun abrir(ip: String, puerto: Int, conservarAnterior: Boolean = false) {
        if (conservarAnterior && conexion >= 0) {
            cerrarAnterior()
            anterior = conexion
            conexion = -1
            conectada = false
        } else {
            cerrarConexion()
        }
        fragmentador.reiniciar()
        redConfiableDesde=0; extensionAnotada.clear(); faltanAnotados.clear()
        botLigado = null
        // Un guardado en vuelo o en cola se reintenta (con su orden de encender) al estar de nuevo en el mapa. Antes se borraba
        // aquí: una caída o un cambio de servidor justo al llegar a un mapa (el viaje ya se había dado por llegado) perdía la config
        // y el bot podía volver a cazar con la vieja.
        if (configuracionPendiente) (configEnCola ?: configEnviada ?: configSinConfirmar)?.let {
            recordarConfigSinGuardar(it)
            linea("Config: la conexión cambió con un guardado pendiente; lo reintento al volver al mapa.")
        }
        aplicarEnCurso = 0L; aplicarId = null; configEnviada = null; configEnCola = null; configSinConfirmar = null; pedidos.clear()
        refrescoConfigId = null; refrescoConfigDesde = 0L; encenderTrasGuardar = false
        paquetesAnotados = 0
        val url = config.url(ip, puerto)
        linea("Abriendo $url")
        abiertaEn = ahora
        conexion = red.abrir(url)
        alTestigo { it.abierta(conexion, paso) }
    }

    private fun cerrarAnterior() {
        if (anterior >= 0) {
            val c = anterior
            anterior = -1
            red.cerrar(c)
            alTestigo { it.cerrada(c) }
        }
    }

    private fun cerrarConexion() {
        cerrarAnterior()
        if (conexion >= 0) {
            val c = conexion
            conexion = -1
            conectada = false
            red.cerrar(c)
            alTestigo { it.cerrada(c) }
        }
    }

    private fun enviar(datos: ByteArray) {
        if (conexion >= 0 && conectada) red.enviar(conexion, datos)
    }

    private inline fun latido(cadaMs: Long, armar: () -> ByteArray) {
        if (!conectada || ahora - ultimoLatido < cadaMs) return
        ultimoLatido = ahora
        enviar(armar())
    }

    private fun falla(motivo: String, reintentar: Boolean) {
        // Una reentrada ([reentrar], v1.348) que algo corta no deja la sesión detenida por haber mirado: se entra con la cuenta, como en
        // cualquier reconexión, y es esa entrada la que dice si hay un problema de verdad. (Salvo que la desconecte un administrador.)
        val deReentrada = entradaDeReentrada && !reintentar
        entradaDeReentrada = false
        // Entrando a crear un personaje (v1.256): dos reintentos como mucho; después se avisa que no se pudo.
        val creando = cuenta?.crear?.takeIf { !creacionTerminada }
        val vuelve = (reintentar || deReentrada) && (creando == null || intentos < 2)
        if (creando != null && !vuelve) {
            creacionTerminada = true
            alEvento(Evento.Creacion(false, CrearPersonaje.normalizar(creando.nombre), motivo = motivo))
        }
        // Lo que iba a hacer al terminar el mandado o el viaje: se retoma al reconectar.
        val regreso = mandado?.takeIf { !it.terminado }?.regreso
            ?: pracaActiva?.takeIf { !it.terminado }?.let { it.regreso to it.configAlVolver }
            ?: monedaActiva?.takeIf { !it.terminado }?.let { it.regreso to it.configAlVolver }
            // De la Torre, solo antes de entrar o reclamando: adentro, al volver aparece en el piso del grupo (la subida sigue).
            ?: torreActiva?.takeIf { !it.terminado && !it.adentro && it.regreso.isNotBlank() }?.let { it.regreso to it.configAlVolver }
            ?: refinoActivo?.takeIf { !it.terminado }?.let { it.regreso to null }
            ?: purificacionActiva?.takeIf { !it.terminado }?.let { it.regreso to null }
            ?: armazemActivo?.takeIf { !it.terminado }?.let { it.regreso to null }
            ?: vagaActiva?.takeIf { !it.terminado }?.let { it.regreso to it.configAlVolver }
            // Si renació justo antes de caerse (ya es Aprendiz T), al Campo de Prontera y no al mapa de antes (v1.185).
            ?: claseActiva?.takeIf { !it.terminado }?.let { (if (it.renacer && claseActual == 4001) MandadoDeClase.MAPA_TRAS_RENACER else it.regreso) to null }
            ?: cazarAlLlegar?.let { it to configAlLlegar }
        // También entrando a un mapa de otro servidor (MAPA): un viaje o mandado que se cae justo ahí se retoma igual.
        if (regreso != null && (paso == Paso.CAZANDO || paso == Paso.MAPA)) { regresoPendiente = regreso; regresoIntentos = 0; regresoIntentoEn = 0L }
        // Desconectada no está «viajando»: si no, un acompañante caído frenaba para siempre al autopiloto de la principal
        // (esperaba a que terminara un viaje que ya no iba a terminar). Lo pendiente quedó en [regresoPendiente].
        cazarAlLlegar = null; configAlLlegar = null; canalPedido = null
        // El viaje a la forja no sigue en otra conexión (v1.383): se termina lo que estaba a medias (ponerse la pieza) y se vuelve a cazar.
        viajeALaForja?.let { v ->
            (paradaDeForja as? MandadoDeRefino)?.takeIf { it.intentos > 0 }?.let { v.termino(it) }
            terminarViaje(v, "se cortó la conexión")
        }
        refinoActivo?.interrumpir()
        encajeActivo?.interrumpir(manos)
        purificacionActiva?.interrumpir()
        // El armazém: nunca se sigue sobre otra conexión (la mochila llega de nuevo al entrar); queda terminado.
        armazemActivo?.cortar(); armazem.cerrar()
        // El medidor se pide otra vez en la conexión nueva (manda todo de nuevo).
        medidor.olvidar(); medidorPedidoEn = 0L
        // El botín del Codex también (v1.312): la principal lo pide una vez por conexión, como dice [quiereCodex]. La sesión sigue de una
        // conexión a otra, y antes lo pedía una sola vez en toda su vida: tras una reconexión (el Server Save de cada día, por ejemplo) se
        // quedaba con las probabilidades de antes aunque cambiaran los eventos, y tres pedidos sin respuesta la dejaban sin pedirlo más.
        codexRecibido = false; codexIntentos = 0; codexPedidoEn = 0L
        // El sobre del correo vuelve a llegar al entrar (v1.211).
        buzon.alReconectar()
        // La cocina en curso no sigue en otra conexión (su resultado se pierde; la mochila llega de nuevo al entrar).
        cocina.cocinando?.let { terminarCocina(it, null, "se cortó la conexión") }; cocina.comiendo = null
        // La visita al Mestre se corta sin contar como fallida: antes seguía y, al reconectar, vencía y sumaba un fallo.
        claseActiva?.interrumpir()
        pracaActiva?.interrumpir(); CoordinadorDeGrupo.anotarEnPraca(miNombre, false); filaDePraca = null; turnoDePraca = null
        monedaActiva?.interrumpir()
        torreActiva?.interrumpir(); torrePedidaEn = 0L; SubidaDeTorre.quitar(miNombre)
        // El cambio de espacio de las builds de puntos no sigue en otra conexión; el retrato se pide de nuevo (v1.244).
        vagaActiva?.interrumpir("se cortó la conexión"); vagas = null; vagasPedidasEn = 0L; vagasSinRespuesta = 0
        // Nunca continuar una compra/venta sobre otra conexión tras un resultado incierto. Queda como fallida (v1.200: antes se quedaba a
        // medias para siempre y la app no sabía que no compró).
        mandado?.cortar()
        mandado = null
        cerrarConexion()
        CoordinadorDeGrupo.anotarListo(miNombre, -1)
        linea(motivo)
        if (deReentrada) linea("Ver en vivo: la reentrada no resultó; entro con la cuenta, como en cualquier reconexión.")
        if (!vuelve) {
            cambiarPaso(Paso.DETENIDO)
            alEvento(Evento.Detenida(motivo))
            return
        }
        if (reentrando) {
            // Una reentrada pedida ([reentrar], v1.348): no es una caída, no cuenta como intento y vuelve enseguida.
            reintentarEn = ahora + ESPERA_DE_REENTRADA_MS
            cambiarPaso(Paso.ESPERANDO)
            return
        }
        val espera = ESPERAS[minOf(intentos, ESPERAS.lastIndex)]
        intentos++
        reintentarEn = ahora + espera
        linea("Reintento en ${Textos.duracion(espera / 1000)} (intento $intentos).")
        cambiarPaso(Paso.ESPERANDO)
        // Creando (v1.260): por qué se cortó y cuándo vuelve, para que no parezca trabada.
        if (creando != null) alEvento(Evento.Creando("Reintento en ${Textos.duracion(espera / 1000)} (${intentos + 1}.º intento de 3): " +
            motivo.trimEnd('.').replaceFirstChar { it.lowercase() }))
    }

    private fun cambiarPaso(nuevo: Paso) {
        if (paso == nuevo) return
        if (paso == Paso.CAZANDO && nuevo != Paso.CAZANDO) {
            combateObservado.cortarEstados(ahora)
            publicarCombate(true)
        }
        paso = nuevo
        if (nuevo == Paso.DETENIDO) { reentrando = false; entradaDeReentrada = false } // detenida a mitad de una reentrada: la próxima entrada es con la cuenta
        alEvento(Evento.CambioDePaso(nuevo))
    }

    private fun linea(texto: String) = alEvento(Evento.Linea(texto))

    companion object {
        /** Con dos piezas iguales la forja no sabría cuál es la suya si se reconecta a mitad. */
        const val REPETIDA = "lleva otra pieza igual en la mochila, con las mismas runas (véndela o guárdala para que sepa cuál refinar)"
        /** Lo que dice al entrar a una cuenta sin personajes (v1.256). */
        const val SIN_PERSONAJES = "La cuenta no tiene personajes todavía. Créalo en la pantalla de inicio con «Crear personaje»."

        /** Espera entre reintentos: crece y se queda en 2 min. Nunca cero. */
        val ESPERAS = longArrayOf(5_000, 15_000, 30_000, 60_000, 120_000)
        /**
         * Lo que espera una reentrada ([reentrar], v1.348) entre soltar el mapa y volver al servidor de personajes: que el servidor
         * registre que salió (si no, la cuenta «sigue conectada»). El cliente tarda más: recarga la página entera.
         */
        const val ESPERA_DE_REENTRADA_MS = 2_000L
        /** Cada cuánto revisa, cazando, si otro canal de su mapa tiene bastante más gente (ver [revisarCanales]). */
        const val REVISAR_CANAL_MS = 15 * 60_000L
        /** Lo más que se espera para volver a pedir ponerse una pieza que el servidor no deja (v1.346): un día. */
        const val RECHAZO_AL_PONERSE_MS = 24 * 3_600_000L
        /** Desde cuántas negativas seguidas del servidor a ponerse la misma pieza se empieza a esperar (v1.346). */
        const val RECHAZOS_PARA_ESPERAR = 3
        /**
         * Cuánto se espera tras [veces] negativas seguidas del servidor a ponerse la misma pieza (v1.346): nada con menos de
         * [RECHAZOS_PARA_ESPERAR] (la caza reintenta a los 2 minutos, como siempre: un «no» puede ser pasajero); con la tercera, 1 h, y el
         * doble con cada una más (2 h, 4 h, 8 h, 16 h) hasta [RECHAZO_AL_PONERSE_MS]. Antes se pedía cada hora para siempre.
         */
        fun esperaTrasRechazos(veces: Int): Long =
            if (veces < RECHAZOS_PARA_ESPERAR) 0L
            else (3_600_000L shl (veces - RECHAZOS_PARA_ESPERAR).coerceAtMost(5)).coerceAtMost(RECHAZO_AL_PONERSE_MS)
        /** Desde cuántos guardados de config en una hora se avisa qué campo cambia (v1.185). */
        const val GUARDADOS_PARA_AVISAR = 12

        /**
         * Para gastar los puntos que sobran antes de un cambio de clase: maestrías de arma (2, 3, 55, 65), recuperación de HP y SP
         * (4, 9), Doble Ataque (48), Esquiva (49), Ojo de Búho y Ojo de Águila (43, 44), Protección Divina y Azote Divino (22, 23),
         * Aumentar Capacidad (36) y Habilidad Básica (1).
         */
        val UTILES_PARA_RELLENO = listOf(1, 2, 3, 55, 65, 4, 9, 48, 49, 43, 44, 23, 22, 36)

        /**
         * Lo que nunca se sube de relleno (v1.239), aunque el servidor lo deje: Berserk (359: no deja beber pociones y al terminar
         * deja el HP al mínimo) y Sacrificio del Mártir (368: cada golpe cuesta HP). El bot del juego las trae apagadas.
         */
        val NUNCA_DE_RELLENO = setOf(359, 368)

        /** Cuántos paquetes del servidor de mapa se anotan en la bitácora por conexión. */
        const val MAX_ANOTADOS = 12

        /** Intentos de volver a cazar tras un mandado o viaje que quedó a medias. */
        const val REGRESOS_MAX = 5

        /**
         * Viajes seguidos al mismo mapa que no llegan (v1.305) antes de dejar de pedirlo [SIN_VIAJE_MS]: el piloto de misiones espera lo
         * de ese mapa ([mapasSinViaje]) y la vuelta pendiente no lo reintenta. Llegar ahí lo borra.
         */
        const val VIAJES_SIN_LLEGAR_MAX = 3
        const val SIN_VIAJE_MS = 30 * 60_000L

        /** Lo que el catálogo dice cuando no se puede entrar gratis (con el turno de la fila tampoco, salvo con un boleto: [irAPracaConTurno]). */
        val SIN_TIEMPO_DE_PRACA = setOf("sem-saldo", "pedir-bilhete", "nivel", "ja-dentro-com-outro", "teto")
    }
}

/** Textos para el gestor de lo que manda el servidor. */
object Textos {
    fun loginRechazado(c: Int): String = when (c) {
        0 -> "ese usuario no existe"
        1 -> "contraseña incorrecta"
        2 -> "la cuenta venció"
        3 -> "el servidor no aceptó la conexión"
        4 -> "la cuenta está bloqueada"
        5 -> "la versión del cliente no coincide"
        6 -> "el servidor está en mantenimiento"
        7 -> "el servidor está lleno"
        8 -> "la cuenta llegó a su límite de conexiones"
        9 -> "la cuenta fue bloqueada por la administración"
        else -> "motivo sin descripción"
    }

    fun expulsion(c: Int): String = when (c) {
        1 -> "el servidor se apagó"
        2 -> "alguien entró con esta cuenta desde otro lugar"
        3 -> "el servidor detectó un problema de tiempo"
        4 -> "el servidor está saturado"
        8 -> "la cuenta ya estaba conectada"
        15 -> "un administrador te desconectó"
        // v1.312, como el cliente del juego («Se alcanzó el límite de 4 cuentas por persona…»): antes, «motivo sin descripción».
        106 -> "se alcanzó el límite de 4 cuentas por persona, en la misma red o el mismo dispositivo y contando las que duermen"
        else -> "motivo sin descripción"
    }

    /** Los parámetros de personaje que se muestran (ids de rAthena). */
    fun parametro(id: Int): String? = when (id) {
        1 -> "EXP base"
        2 -> "EXP de clase"
        5 -> "HP"
        6 -> "HP máximo"
        7 -> "SP"
        8 -> "SP máximo"
        11 -> "Nivel base"
        20 -> "Zeny"
        22 -> "EXP base siguiente"
        23 -> "EXP de clase siguiente"
        24 -> "Peso"
        25 -> "Peso máximo"
        55 -> "Nivel de clase"
        9 -> "Puntos de atributo"
        12 -> "Puntos de habilidad"
        41 -> "ATK"
        42 -> "ATK arma"
        43 -> "MATK máx"
        44 -> "MATK mín"
        45 -> "DEF"
        46 -> "DEF VIT"
        47 -> "MDEF"
        48 -> "MDEF INT"
        49 -> "HIT"
        50 -> "FLEE"
        51 -> "FLEE perfecto"
        52 -> "Crítico"
        53 -> "ASPD"
        else -> null
    }

    /** Motivos de rechazo de las misiones (los textos del juego). */
    fun rechazo(motivo: String): String = when (motivo) {
        "nivel" -> "todavía no tienes el nivel (nivel)"
        "vaga", "limiteAceitas" -> "no hay espacio libre en esa sección; entrega o abandona otra (vaga)"
        "anterior" -> "primero termina el paso anterior (anterior)"
        "pausada" -> "la Historia está en pausa porque tus misiones están en estilo «Solo objetos» (pausada)"
        "recarga" -> "aún no se puede repetir (recarga)"
        // Los del Tablón (v1.214, `recusaEmTexto` del juego; v1.275, con su nombre en español: antes «tablero» y «faixa»).
        "vagas" -> "ya tienes el máximo de contratos del Tablón en curso; recibe o abandona uno (vagas)"
        "ja-aceita" -> "ya está en curso (ja-aceita)"
        "uma-por-vez" -> "este rango del Tablón acepta un contrato a la vez; termina el que está en curso (uma-por-vez)"
        else -> LectorDeMisiones.recargaSeg(motivo)?.let { "aún no se puede repetir: vuelve en ${(it + 59) / 60} min (recarga)" } ?: motivo.ifBlank { "sin motivo" }
    }

    fun accionDeMision(acao: String): String = when (acao) {
        "iniciar" -> "acepto"
        "finalizar" -> "entrego"
        "abandonar" -> "abandono"
        else -> acao
    }

    /** Los códigos de error del bot que se han visto, en palabras; los demás quedan tal cual. */
    fun errorDelBot(codigo: String): String = when (codigo) {
        "mapa-sem-bot" -> "en este mapa no hay bot (las ciudades no tienen): viaja a un mapa de caza (mapa-sem-bot)"
        "conflito" -> "la config cambió en otro lado mientras la editabas; vuelve a abrir su bot del juego (conflito)"
        "revisao-desatualizada" -> "la config cambió en otro lado; vuelve a abrir la pestaña Bot (revisao-desatualizada)"
        else -> codigo
    }

    fun duracion(segundos: Long): String = when {
        segundos < 60 -> "$segundos s"
        segundos < 3600 -> "${segundos / 60} min"
        else -> "${segundos / 3600} h ${(segundos % 3600) / 60} min"
    }
}
