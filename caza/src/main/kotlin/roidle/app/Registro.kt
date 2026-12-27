package roidle.app

import roidle.caza.BuildConfigLite
import org.json.JSONObject
import roidle.nucleo.Catalogo
import roidle.nucleo.DatosDelJuego
import roidle.nucleo.EstadoBot
import roidle.nucleo.Evento
import roidle.nucleo.conAlbum
import roidle.nucleo.MonstruoDelBot
import roidle.nucleo.Paso
import roidle.nucleo.PocionDelBot
import roidle.nucleo.SkillDelBot
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

/**
 * Lo que la pantalla muestra. El servicio lo escribe desde su hilo; la pantalla lo lee en el hilo
 * principal cuando se le avisa. Vive mientras viva el proceso.
 */
object Registro {
    private const val MAX_LINEAS = 400

    @Volatile var combateObservado: JSONObject? = null
        private set
    val historial = roidle.nucleo.HistorialRendimiento()
    /** Las runas de cada pieza de equipo que cae, de todos (v1.223; se guarda con el historial). */
    val runasCaidas = roidle.nucleo.RegistroDeRunas().also { roidle.nucleo.RunasQueCaen.registro = it }

    /** Anota la pieza de equipo que recogió [quien] cazando (con sus runas, aunque no traiga). */
    fun anotarPieza(itemId: Int, runas: List<roidle.nucleo.Runa>, quien: String, claseId: Int?, mapa: String) {
        if (quien.isBlank()) return
        roidle.nucleo.RegistroDeRunas.pieza(itemId, runas, datos, quien, claseId?.let { roidle.nucleo.SeguirBuild.CLASES[it] }.orEmpty(), mapa,
            System.currentTimeMillis())?.let { runasCaidas.anotar(it) }
    }

    /**
     * Los hallazgos de todos (v1.369; Angel: «saber perfectamente si cayó un equipo o objeto raro o útil al personaje»): cada pieza de equipo,
     * cada carta y cada objeto raro o que le sirve a quien lo recogió, aparte del registro (se guarda con el historial).
     */
    val hallazgos = roidle.nucleo.Hallazgos()
    /**
     * Lo último que recogieron los del otro teléfono, si este lleva un grupo en dos (v1.387, [Sincronia]; con la bolsa común, lo que cae le puede tocar a cualquiera
     * de los cuatro): del más nuevo al más viejo, y solo para verlo aquí. Lo guarda y lo avisa su teléfono.
     */
    @Volatile var hallazgosDeAlla: List<roidle.nucleo.Hallazgos.Hallazgo> = emptyList()
    /** Cuánto recogió cada uno en la última hora, valga la pena o no (v1.387). */
    val recogidos = roidle.nucleo.Hallazgos.Recogidos()
    /** Al anotar un hallazgo (la caza avisa de los que hay que mirar sí o sí). */
    @Volatile var alHallazgo: ((roidle.nucleo.Hallazgos.Hallazgo) -> Unit)? = null
    /** Cuántas veces no se pudo mirar lo que cayó, y por qué la última (se dice una vez; en el informe, siempre). */
    @Volatile private var hallazgosRotos = 0
    @Volatile private var porQueRoto = ""

    /**
     * Anota lo que recogió [quien] en [mapa] si es un hallazgo (v1.369). [motivo]: por qué lo guarda quien lo recogió (lo que dice su mochila;
     * null = lo vende; con false, sin mirar si la tienda lo compra); se le pregunta solo si vale la pena ([roidle.nucleo.Hallazgos.candidato]: el
     * equipo, las cartas, lo raro, lo de una build y lo que buscas), no con cada Jellopy. Primero, si le sirve a él aunque la tienda no lo compre
     * («la tienda no lo compra» va antes que «es de su build» en la venta); si no, lo que dice su mochila. Si algo falla al mirarlo, la caza
     * sigue igual: el hallazgo no se anota y se dice una vez.
     */
    fun anotarHallazgo(itemId: Int, cantidad: Int, runas: List<roidle.nucleo.Runa>, quien: String, mapa: String,
                       motivo: (roidle.nucleo.EnMochila, Boolean) -> String?) {
        if (quien.isBlank()) return
        val ahora = System.currentTimeMillis()
        recogidos.anotar(quien, cantidad, ahora)
        try {
            val o = datos.objeto(itemId) ?: return
            val chance = datos.mejorProbabilidad(itemId)
            val buscado = objetoBuscado == itemId
            if (!roidle.nucleo.Hallazgos.candidato(o, chance, buscado, itemId in datos.objetosDeBuilds)) return
            val suelto = roidle.nucleo.EnMochila(-1, itemId, 0, cantidad, 0L, 0, emptyList(), runas, protegidaDelNpc = roidle.nucleo.Runas.protegida(runas))
            val porQue = motivo(suelto, false)?.takeIf { it in roidle.nucleo.Hallazgos.LE_SIRVE } ?: motivo(suelto, true)
            val h = roidle.nucleo.Hallazgos.de(o, cantidad, runas, chance, porQue, buscado, quien, mapa, ahora) ?: return
            recogidos.anotarHallazgo(quien, cantidad, ahora)
            // Los que hay que mirar sí o sí también quedan en el registro, una vez (los repetidos van en la misma fila de Hallazgos).
            if (hallazgos.anotar(h) && h.destacado) anotar("[$quien] Recogió ${roidle.nucleo.EquipoDeBuild.nombreConRanuras(o, itemId)}: ${roidle.nucleo.Hallazgos.nota(h).replaceFirstChar { it.lowercase() }}.")
            alHallazgo?.invoke(h)
        } catch (e: Exception) {
            porQueRoto = "${e.javaClass.simpleName}: ${e.message}"
            if (hallazgosRotos++ == 0) anotar("Hallazgos: no pude anotar lo que recogió $quien (${e.javaClass.simpleName}).")
        }
    }

    /** Los hallazgos en el informe (v1.387): cuántos hay, hace cuánto cayó el último y qué recogió cada uno en la última hora. Así se ve si la lista está quieta o si no cayó nada. */
    private fun textoDeHallazgos(): String {
        val ahora = System.currentTimeMillis()
        val cada = (listOf(nombrePersonaje) + Acompanantes.lista.map { it.nombre }).filter { it.isNotBlank() }.distinct()
            .joinToString(", ") { n -> recogidos.enLaHora(n, ahora).let { "$n ${it.objetos} (${it.hallazgos} hallazgos)" } }
        return hallazgos.enPalabras(ahora) + (if (cada.isEmpty()) "" else " · recogido en la última hora: $cada") +
            (if (hallazgosDeAlla.isEmpty()) "" else " · del otro teléfono, ${hallazgosDeAlla.size}") +
            (if (hallazgosRotos == 0) "" else " · no pude anotar $hallazgosRotos ($porQueRoto)")
    }
    /** Saca la munición de los hallazgos guardados (v1.376: ya no se anota; esto es lo que quedó de antes). */
    fun sinMunicionEnHallazgos(): Int = hallazgos.quitar { h -> datos.objeto(h.itemId)?.let(roidle.nucleo.Hallazgos::esMunicion) == true }
    @Volatile var activo = false
    @Volatile var paso: Paso = Paso.DETENIDO
    @Volatile var ficha: String = ""
    @Volatile var motivoDeParada: String = ""
    /** La línea de seguridad del informe (v1.267): cómo están guardadas las cuentas, la app, la llave y lo que dijo el juego ([Seguridad]). */
    @Volatile var seguridad: String = ""
    /** El Álbum de Cartas de tu principal en una línea (registradas y bonos). */
    @Volatile var albumTexto = ""
    /** El álbum de la cuenta principal (lo pone el servicio): para no vender una carta que todavía no tiene. */
    @Volatile var albumPrincipal: roidle.nucleo.AlbumDeCartas? = null
    @Volatile var mapaActual: String = ""

    // Bot
    @Volatile var bot: EstadoBot? = null
    @Volatile var config: JSONObject? = null
    /** La primera config que se vio en esta instalación de la app: para «volver a la de antes». */
    @Volatile var configOriginal: JSONObject? = null
    @Volatile var pociones: List<PocionDelBot> = emptyList()
    @Volatile var skills: List<SkillDelBot> = emptyList()
    /** El grupo como lo ve el bot de la principal (ids de personaje, para dirigir buffs) y lo que le falta a sus habilidades. */
    @Volatile var grupoDelBot: List<roidle.nucleo.MiembroDelBot> = emptyList()
    /** Su bot deja elegir a quién sigue quien solo apoya (`capacidades.quemSeguir`, v1.392); null = todavía no se sabe. */
    @Volatile var eligeAQuienSeguir: Boolean? = null
    @Volatile var faltas: List<roidle.nucleo.FaltaDelBot> = emptyList()
    @Volatile var limitesDelBot: Map<String, Int> = emptyMap()
    /** La cuenta de la principal tiene VIP y su bot usa la Asa de Mosca solo (v1.228; [EstadoBot.asaVip]). Null = aún no se sabe. */
    @Volatile var asaVip: Boolean? = null
    @Volatile var monstruos: List<MonstruoDelBot> = emptyList()
    @Volatile var abatesSesion: Int? = null
    // Contador local de avisos propios, separado del diagnóstico acumulado del servidor.
    @Volatile var abatesPropiosHistorial: Int = 0
        private set
    /** Las muertes desde que abrió la app (v1.235; para el progreso del día: solo crece). */
    @Volatile var muertesSesion = 0
        private set
    /** El progreso de cada día por personaje (v1.235; [roidle.nucleo.ProgresoDiario]). */
    val progreso = roidle.nucleo.ProgresoDiario()
    /** Lo que cada personaje se pone según el mapa (v1.236; [roidle.nucleo.EquipoDelMapa.Memoria]). */
    val equipoDelMapa = roidle.nucleo.EquipoDelMapa.Memoria()
    /** Lo que la app le quitó a cada uno para ponerle otra pieza (v1.356; [roidle.nucleo.RecienQuitadas]): no vuelve en 24 h. */
    val recienQuitadas = roidle.nucleo.RecienQuitadas()

    /** Hasta cuándo no se le vuelve a poner [o] a [nombre] porque la app se la quitó hace poco (v1.356); null = ya se puede. */
    fun quitadaHasta(nombre: String, o: roidle.nucleo.EnMochila, mochila: List<roidle.nucleo.EnMochila>, build: roidle.nucleo.Build?, nivel: Int): Long? =
        recienQuitadas.hasta(nombre, o, mochila, build, nivel, datos, System.currentTimeMillis())
    private val guardadasCache = java.util.concurrent.ConcurrentHashMap<String, Triple<Int, Long, Set<Int>>>()

    /**
     * Las piezas que [nombre] guarda para sus mapas (v1.236; [roidle.nucleo.EquipoDelMapa.Memoria.guardar]): no se venden ni van al armazém
     * mientras quepan en el 10 % de su peso máximo. Se pregunta por cada objeto de la mochila: se recuerda 2 s.
     */
    fun guardadasPorMapa(nombre: String, mochilaDe: List<roidle.nucleo.EnMochila>, pesoMaximo: Long?): Set<Int> {
        if (nombre.isBlank() || !Autopiloto.progresionEquipo) return emptySet()
        val ahora = System.currentTimeMillis()
        val v = equipoDelMapa.version
        guardadasCache[nombre]?.let { (ver, en, s) -> if (ver == v && ahora - en in 0L..2_000L) return s }
        val s = equipoDelMapa.guardar(nombre, mochilaDe, datos, pesoMaximo, ahora)
        guardadasCache[nombre] = Triple(v, ahora, s)
        return s
    }
    @Volatile var catalogo: Catalogo? = null

    /**
     * ¿Se caza en [mapa] (tiene bot)? Sí si está en los datos con monstruos o en el catálogo del servidor (los mapas
     * con bot); no si el catálogo ya llegó y no está (ciudades); null si aún no se sabe.
     */
    fun esMapaDeCaza(mapa: String): Boolean? {
        val b = mapa.substringBefore('@').removeSuffix(".gat").lowercase()
        if (b.isBlank()) return null
        if (datos.mapas[b]?.spawn?.isNotEmpty() == true) return true
        val cat = catalogo ?: return null
        return cat.mapas.any { it.id.substringBefore('@').equals(b, ignoreCase = true) }
    }
    /**
     * ¿En [mapa] los monstruos tardan en volver (la Guarida de los Jefes: de 10 a 20 min)? Ahí los que vuelven se reparten entre los
     * del canal, así que se sigue entrando al más vacío y no al de más gente (v1.366; [roidle.nucleo.Sesion.tardanEnVolver]).
     */
    fun tardanEnVolver(mapa: String): Boolean =
        (datos.mapas[mapa.substringBefore('@').removeSuffix(".gat").lowercase()]?.reaparicionSeg ?: 0) > 0
    @Volatile var misiones: roidle.nucleo.ListaDeMisiones? = null
    @Volatile var atributos: roidle.nucleo.Atributos? = null
    @Volatile var puntosAtributo = 0
    @Volatile var puntosHabilidad = 0
    /** Nombre del personaje principal conectado (la build se guarda por personaje). */
    @Volatile var nombrePersonaje: String = ""
    /** Id de clase del personaje (0 = Aprendiz…), de la lista de personajes. */
    @Volatile var clase: Int? = null
    /** El objeto que se está buscando (Cazar o misión): avisa cuando cae. */
    @Volatile var objetoBuscado: Int? = null
    /** El piloto de misiones: las que eligió el jugador y qué está haciendo ahora. */
    val piloto = roidle.nucleo.PilotoDeMisiones()
    @Volatile var pilotoTexto: String = ""
    /** La misión que el piloto atiende ahora (un curso del grupo es «grupo:ranura:curso»): para decir en Estado de quién es. */
    @Volatile var pilotoMision: String? = null
    /** El cambio de clase de cada personaje (nombre en minúsculas → qué está haciendo o qué espera). */
    val cambioDeClase = java.util.concurrent.ConcurrentHashMap<String, String>()
    /** El pase de batalla de la principal (sus misiones), lo que está haciendo el piloto del pase y su monstruo. */
    @Volatile var pase: roidle.nucleo.EstadoDelPase? = null
    @Volatile var paseTexto: String = ""
    @Volatile var paseFormacionDiagnostico: String = ""
    @Volatile var paseVerificacion: String = ""
    @Volatile var paseCanalDiagnostico: String = ""
    @Volatile var paseManualDiagnostico: String = ""
    /** Mientras no es null, el piloto del pase decide el mapa (el autopiloto no lo cambia). */
    @Volatile var paseObjetivo: Int? = null
    /** El objetivo del piloto es una carta (farmear cartas), no una misión del pase: cambia la etiqueta en pantalla. */
    @Volatile var objetivoDeCarta: Boolean = false
    /** El monstruo de una misión del pase que caza el grupo (v1.355): null si caza por una carta o por «Farmear el equipo». */
    fun objetivoDelPase(): Int? = paseObjetivo?.takeIf { !objetivoDeCarta && FarmeoDeEquipo.salida == null }
    /** La Historia del juego y la escena abierta, ya traducidas. */
    @Volatile var historia: roidle.nucleo.Historia? = null
    @Volatile var escena: roidle.nucleo.Escena? = null

    /** La Historia del servidor con sus textos en español (la de la principal y, desde v1.264, la de cada acompañante). */
    fun historiaEs(h: roidle.nucleo.Historia?): roidle.nucleo.Historia? = h?.let { x -> x.copy(capitulo = tr.texto(x.capitulo), pasos = x.pasos.map {
        it.copy(titulo = tr.texto(it.titulo), mapaNombre = it.mapa?.let { m -> tr.mapa(m, it.mapaNombre) }, recusa = it.recusa?.let { r -> tr.texto(r) },
            recusaViaje = it.recusaViaje?.let { r -> tr.texto(r) }, partes = it.partes.map { pt -> pt.copy(rotulo = tr.texto(pt.rotulo)) })
    }) }

    /** La escena abierta de la Historia con sus textos en español. */
    fun escenaEs(e: roidle.nucleo.Escena?): roidle.nucleo.Escena? = e?.let { x -> x.copy(npc = tr.texto(x.npc), falas = x.falas.map { tr.texto(it) },
        pregunta = x.pregunta?.let { tr.texto(it) }, opciones = x.opciones.map { it.first to tr.texto(it.second) }) }

    /** Lo que lleva el personaje (puesto y en la mochila), según el servidor. */
    @Volatile var mochila: List<roidle.nucleo.EnMochila> = emptyList()
    val botin = roidle.nucleo.Botin()
    @Volatile var misionesCrudo: String = ""
    @Volatile var misionesNuevasCrudo: String = ""
    /** Sube cada vez que llega una config nueva: el bot del juego de la ficha se rearma solo entonces. */
    @Volatile var versionConfig = 0

    // Sesión
    @Volatile var conectadoDesde = 0L
    private val parametros = LinkedHashMap<String, Long>()
    @Volatile var nivelInicial: Long? = null
        private set
    @Volatile var zenyInicial: Long? = null
        private set
    /** EXP base ganada desde que conectó (con las subidas de nivel): la EXP por hora real de la principal. */
    @Volatile var expGanada = 0.0
        private set

    val datos: DatosDelJuego by lazy { DatosDelJuego.delRecurso() }
    /** Lo que manda el servidor en portugués, en español. */
    // La traducción del propio juego (v1.242): en la pantalla, solo si ya está leída (si no, el traductor de la app mientras tanto);
    // fuera de ella (lo que llega del servidor), la espera.
    val tr: roidle.nucleo.TraducirServidor by lazy {
        roidle.nucleo.TraducirServidor(datos) {
            if (roidle.caza.Plataforma.pantalla.enSuHilo()) roidle.nucleo.CatalogoOficial.siEstaListo() else roidle.nucleo.CatalogoOficial.compartido
        }
    }

    // ── Motor de caza ────────────────────────────────────────────────────────────────────────────
    /** Cuánto se estira el tiempo entre abates según lo medido cazando (1 = sin medir). La guarda el servicio. */
    @Volatile var calibracion = 1.0
    @Volatile var alCalibrar: ((Double) -> Unit)? = null
    /** Lo último medido de verdad, para «Estado». */
    @Volatile var ritmoReal: String = ""
    /** Abates por hora medidos (con el bot encendido en el mismo mapa) y lo que el cálculo esperaba. */
    @Volatile var abatesHoraReal: Double? = null
    @Volatile var abatesHoraCalculado: Double? = null

    /** La simulación del mapa donde está ahora, con la config del bot. */
    fun rendimientoActual(): roidle.nucleo.Rendimiento? {
        val mapa = mapaActual.ifBlank { return null }
        val yo = luchador() ?: return null
        // Se guarda mientras no cambie nada que lo mueva (la pantalla lo pide en cada repintado). La clave se compara por valor, sin
        // pasarla a texto (v1.186: antes convertía en cada repintado tu config entera y tus números a un texto largo); la config va por
        // identidad (cada cambio llega como un objeto nuevo).
        val clave = listOf<Any?>(mapa, yo, System.identityHashCode(config), calibracion, reglasDeVenta, versionDeVenta(), misiones, skills, System.identityHashCode(catalogo),
            roidle.nucleo.MotorDeCaza.viajes?.let { Triple((it.pesoLibre / 500).toInt(), it.segundosPorViaje.toInt(), (it.pesoMax / 500).toInt()) },
            roidle.nucleo.DropsDelServidor.version)
        cacheRend?.takeIf { it.first == clave }?.let { return it.second }
        val r = rendimientoCon(yo)
        cacheRend = clave to r
        return r
    }

    /** Lo que rendiría en su mapa con estos números (v1.341: para probar una poción de velocidad) o con [spExtraHora] de sus pociones de SP (v1.380); no se guarda. */
    fun rendimientoCon(yo: roidle.nucleo.Luchador, spExtraHora: Double = 0.0): roidle.nucleo.Rendimiento? {
        val mapa = mapaActual.ifBlank { return null }
        val evitar = config?.let { roidle.nucleo.EditarConfig.evitadosDe(it).toSet() } ?: emptySet()
        return roidle.nucleo.MotorDeCaza.rendimiento(mapa, yo, datos, catalogo, evitar, pocion(), calibracion, null, habilidadesConfiguradas(), spMax(), spExtraHora = spExtraHora)
    }

    @Volatile private var cacheRend: Pair<List<Any?>, roidle.nucleo.Rendimiento?>? = null

    /**
     * [yo] cazando en [mapa], uno que no es el de ahora, con la munición que la app le pondría ahí (v1.357; [roidle.nucleo.ArmaQueCae.conSuMunicion]).
     */
    fun enElMapa(yo: roidle.nucleo.Luchador, mapa: String, ignorar: Set<Int> = emptySet()): roidle.nucleo.Luchador =
        roidle.nucleo.ArmaQueCae.conSuMunicion(yo, mochila, mochila, mapa, datos, ignorar, parametro("Zeny")).first

    /** Nombre de la clase en español (los ids del juego). */
    fun claseNombre(): String? = clase?.let { claseNombre(it) }
    // Las trascendidas con su nombre del juego (Lord Caballero, Principiante T.…), no el de su clase base (v1.185). Desde la v1.242, todas
    // como las ve quien juega en español (juego.json › clases › n, del catálogo del juego): «Principiante», «Comerciante».
    fun claseNombre(id: Int): String? = datos.clases.values.firstOrNull { it.job == id }?.nombreEs ?: CLASES_ES[id] ?: roidle.nucleo.SeguirBuild.CLASES[id]

    /**
     * El de [claseNombre] sin leer los datos del juego (v1.377): la pantalla de conectar dice la clase de tus cuentas guardadas antes de que haga falta
     * cargarlos (tardan). Una que no esté en la tabla, de los datos.
     */
    fun claseNombreSinDatos(id: Int): String? = CLASES_ES[id] ?: claseNombre(id)

    /** Los mismos de `juego.json` › clases › n (`CuentasPorPersonajeV377Test` avisa si el juego cambia uno). */
    private val CLASES_ES = mapOf(
        0 to "Principiante", 1 to "Espadachín", 2 to "Mago", 3 to "Arquero", 4 to "Acólito", 5 to "Comerciante", 6 to "Ladrón",
        7 to "Caballero", 8 to "Sacerdote", 9 to "Hechicero", 10 to "Herrero", 11 to "Cazador", 12 to "Asesino",
        14 to "Cruzado", 15 to "Monje", 16 to "Sabio", 17 to "Pícaro", 18 to "Alquimista", 19 to "Bardo", 20 to "Bailarina",
        23 to "Superprincipiante", 24 to "Pistolero", 25 to "Ninja", 4046 to "Taekwon", 4047 to "Maestro de Taekwon", 4049 to "Vinculador de Almas",
        4001 to "Principiante T.", 4002 to "Espadachín T.", 4003 to "Mago T.", 4004 to "Arquero T.", 4005 to "Acólito T.", 4006 to "Comerciante T.", 4007 to "Ladrón T.",
        4008 to "Lord Caballero", 4009 to "Sumo Sacerdote", 4010 to "Gran Hechicero", 4011 to "Maestro Herrero", 4012 to "Francotirador", 4013 to "Asesino Cruzado",
        4015 to "Paladín", 4016 to "Campeón", 4017 to "Erudito", 4018 to "Perseguidor", 4019 to "Bioquímico", 4020 to "Ministril", 4021 to "Gitana",
    )
    private var medidaMapa: String? = null
    private var medidaAbates = 0
    private var medidaDesde = 0L

    @Synchronized fun parametrosCopia(): Map<String, Long> = HashMap(parametros)

    /** Los buffs que tienes puestos (icono del juego → nivel), para no contarlos dos veces. */
    @Volatile var estados: Map<Int, Int> = emptyMap()

    /** Tus números con tus propios buffs (los que te pones tú; los que tenías de otro y nadie mantiene, fuera). */
    fun luchador(): roidle.nucleo.Luchador? = luchadorSinAjuste()?.let { roidle.nucleo.AjusteMedido.aplicar(it, medidor.factores) }

    /** Como [luchador], sin el daño medido de cada habilidad ([medidor]). */
    fun luchadorSinAjuste(): roidle.nucleo.Luchador? = luchadorBase()?.let { roidle.nucleo.Buffs.propios(it, buffsQueDa(), estados) }

    /** Tus números como estás ahora, con los buffs que tienes puestos (v1.355): contra esto se mide el daño que se ve en el juego. */
    fun luchadorComoEsta(): roidle.nucleo.Luchador? = luchadorBase()?.let { roidle.nucleo.Buffs.comoEsta(it, buffsQueDa(), estados) }
        ?.let { roidle.nucleo.PatadasDeTaekwon.conCompaneros(it, grupo?.juntoAMi ?: 0) }

    /** Lo medido en el juego: daño de cada habilidad, golpe básico y daño recibido (v1.192–v1.193). Lo actualiza el autopiloto. */
    @Volatile var medidor = roidle.nucleo.MedidorDeCombate()
    @Volatile var medidorDe = ""

    /** Lo que das de buffs con tu bot (para el grupo). */
    fun buffsQueDa(): Map<Int, roidle.nucleo.Buffs.Dado> = roidle.nucleo.Buffs.queDa(config, skills.associate { it.id to it.nivel })

    /** Tus números de combate sin buffs de apoyo: los del servidor y, si faltan, estimados con atributos y equipo. */
    fun luchadorBase(): roidle.nucleo.Luchador? {
        val nivel = parametro("Nivel base")?.toInt() ?: catalogo?.nivel ?: return null
        val base = atributos ?: return null
        val hp = parametro("HP máximo")?.toInt() ?: return null
        val extra = roidle.nucleo.Atributos.NOMBRES.map { parametro("$it extra")?.toInt() ?: 0 }
        val atr = roidle.nucleo.Atributos(base.str + extra[0], base.agi + extra[1], base.vit + extra[2], base.int + extra[3], base.dex + extra[4], base.luk + extra[5])
        // Montado en el Peco Peco (v1.240): el ícono de estado «Riding» que manda el juego. Y su poción de velocidad (v1.341), si lleva una.
        val base0 = roidle.nucleo.PocionesDeVelocidad.conLaPuesta(
            roidle.nucleo.Luchador.armar(nivel, atr, hp, parametrosCopia(), mochila, datos, roidle.nucleo.AjustesDelJuego.clase(clase),
                base = base, nivelClase = parametro("Nivel de clase")?.toInt() ?: 0)
                .copy(montado = roidle.nucleo.Maestrias.EFST_MONTADO in estados), estados.keys)
        // Maestrías y buffs: lo que el servidor no muestra en ATK/ASPD.
        return roidle.nucleo.Maestrias.aplicar(base0, skills.associate { it.id to it.nivel }, roidle.nucleo.Maestrias.queUsaElBot(config), datos,
            roidle.nucleo.PatadasDeTaekwon.encendidas(config))
            .conAlbum(albumPrincipal)
    }

    val telemetria = roidle.nucleo.TelemetriaCombate()
    private var firmaMedida: String? = null

    // ── Medición real (ventana de 5 min, junto con los abates) ──────────────────────────────────
    private var expVentana = 0.0
    private var botinVentana = 0.0
    private var zenyDirectoVentana = 0.0
    private var pocionesVentana = 0
    private var ultimaExp: Long? = null
    private var ultimoZeny: Long? = null
    private var ultimasPociones: Int? = null

    private fun reiniciarVentana() { expVentana = 0.0; botinVentana = 0.0; zenyDirectoVentana = 0.0; pocionesVentana = 0 }

    /** Lo que gana o gasta de verdad mientras caza: EXP, zeny que cae, pociones que bebe. */
    private fun medirParametro(nombre: String, valor: Long) {
        when (nombre) {
            "EXP base" -> {
                val antes = ultimaExp; ultimaExp = valor
                if (antes == null) return
                // Si bajó, subió de nivel (lo que faltaba del nivel anterior más lo de ahora) o murió (v1.235: el juego quita el 1 % de la
                // EXP del nivel; antes contaba como subir de nivel). La curva de su clase (v1.188: los renacidos siguen la de la
                // transclase, 4 veces la original desde el 50).
                val ganada = roidle.nucleo.ExpGanada.entre(antes, valor, (parametros["Nivel base"] ?: 1L).toInt(),
                    datos.curvaDe(clase?.let { roidle.nucleo.Trascendidas.CLASES.containsKey(it) } == true))
                expVentana += ganada
                expGanada += ganada
            }
            "Zeny" -> {
                val antes = ultimoZeny; ultimoZeny = valor
                if (antes != null && valor > antes && !tiendaEnCurso) zenyDirectoVentana += (valor - antes).toDouble()
            }
        }
    }

    private fun medirPociones(objetos: List<roidle.nucleo.EnMochila>) {
        val n = objetos.filter { it.itemId in roidle.nucleo.Pociones.CURA }.sumOf { it.cantidad }
        val antes = ultimasPociones; ultimasPociones = n
        if (antes != null && n < antes && !tiendaEnCurso) pocionesVentana += antes - n
    }

    /** Lo que se puede cargar de botín antes de ir a vender: 70 % del máximo menos lo que no se vende. */
    fun actualizarViajes() {
        viajesDe(parametros["Peso"], parametros["Peso máximo"], mochila) { sePuedeVender(it) }?.let { roidle.nucleo.MotorDeCaza.viajes = it }
    }

    /** Los viajes a vender y el peso de un personaje (la principal o un acompañante); null si aún no se sabe su peso. */
    fun viajesDe(peso: Long?, pesoMax: Long?, mo: List<roidle.nucleo.EnMochila>, vende: (roidle.nucleo.EnMochila) -> Boolean): roidle.nucleo.Viajes? {
        val pm = pesoMax?.takeIf { it > 0 } ?: return null
        val p = peso ?: return null
        val vendible = mo.filter(vende).sumOf { (datos.objeto(it.itemId)?.peso ?: 0).toLong() * it.cantidad }
        val libre = pm * 0.7 - (p - vendible)
        return roidle.nucleo.Viajes(maxOf(1.0, libre), Autopiloto.segundosPorViaje, pm.toDouble())
    }

    /** Tus habilidades de ataque que el motor sabe simular (null = el bot aún no las mandó). */
    fun habilidades(): List<roidle.nucleo.HabilidadOfensiva>? {
        val l = skills.takeIf { it.isNotEmpty() } ?: return null
        return l.filter { it.nivel > 0 && it.sirveParaAtacar }.mapNotNull { datos.habilidad(it.id, it.nivel, it.nombre, it.clave) }
    }

    fun spMax(): Int = parametro("SP máximo")?.toInt() ?: 0

    /** Lo que el bot dice que le falta para sus habilidades, en español. */
    fun textoFaltas(l: List<roidle.nucleo.FaltaDelBot>, skills: List<SkillDelBot>): List<String> =
        roidle.nucleo.AvisosDelBot.faltas(l, { id -> skills.firstOrNull { it.id == id }?.nombre }, { id -> datos.objeto(id)?.nombre })
    fun habilidadesConfiguradas(): List<roidle.nucleo.HabilidadOfensiva>? =
        habilidades()?.filter { it.id in roidle.nucleo.LecturaCombate.ataques(config) }
    fun resumenObservado(): roidle.nucleo.LecturaCombate.Medida? = roidle.nucleo.LecturaCombate.total(combateObservado,mapaActual)
    fun perfilHistorial(): String = roidle.nucleo.HistorialRendimiento.perfil(nombrePersonaje,parametro("Nivel base"),Autopiloto.build?.id,atributos,config,skills,mochila)
    /**
     * El perfil del grupo cazando con la principal, para lo medido de cada mapa; null si ahora no se puede medir (alguien fuera del mapa). Sin
     * quiénes cazan su zona ([perfilGrupoHistorial]).
     */
    fun perfilDelGrupo(): String? = losQueSeMiden()?.let { comps ->
        (listOf(perfilHistorial()) + comps.map { it.perfilHistorial() }).sorted().joinToString("|") + "|exp:" + grupo?.exp
    }

    private fun losQueSeMiden(): List<Acompanante>? {
        val g = grupo?.takeIf { it.enGrupo } ?: return null
        val comps = Acompanantes.cazando().filter { g.apoyoDisponible(it.nombre) }
        if (comps.isEmpty() || g.miembros.count { it.online } != comps.size + 1) return null
        return comps.takeIf { l -> l.none { it.mapa != mapaActual || it.botLigado != true } }
    }

    /**
     * [perfilDelGrupo] como cazan ahora (v1.375): con los que tienen «Farmear por mi cuenta» en su Bot, cada uno en su zona, lo medido va aparte
     * ([roidle.nucleo.HistorialRendimiento.conZonas]).
     */
    fun perfilGrupoHistorial(): String? = perfilDelGrupo()?.let { p ->
        roidle.nucleo.HistorialRendimiento.conZonas(p, losQueSeMiden().orEmpty()
            .filter { a -> a.config?.let { roidle.nucleo.EditarConfig.modoNoGrupoDe(it) } == roidle.nucleo.EditarConfig.FARMAR }.map { it.quien() })
    }
    /** Todas las piezas que pide [build] en alguna fase (v1.236: lo puesto por el mapa que no es de ellas no se refina). */
    fun piezasDeLaBuild(build: roidle.nucleo.Build?): Set<Int> = build?.equipoCompleto?.flatMap { f -> f.piezas.flatMap { it.todas } }?.toSet().orEmpty()

    /** El día de hoy en el teléfono («2026-12-14»): el progreso se suma por día (v1.235). */
    fun hoy(): String = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())

    /** Si [nombre] caza en grupo en [mapa] (v1.235): con el grupo armado y otro de los tuyos cazando en ese mapa. */
    private fun cazaEnGrupo(nombre: String, mapa: String): Boolean {
        if (grupo?.enGrupo != true || mapa.isBlank()) return false
        return (listOf(nombrePersonaje to mapaActual) + Acompanantes.lista.map { it.nombre to it.mapa })
            .any { (n, m) -> n.isNotBlank() && !n.equals(nombre, ignoreCase = true) && m == mapa }
    }

    /**
     * El grupo del autopiloto caza por un objetivo (el pase, las cartas, «Farmear el equipo» o una misión): el bot busca solo algunos monstruos. Mientras el
     * grupo lo lleva el otro teléfono (v1.385), no: lo que tiene el piloto espera el turno de este.
     */
    fun cazaPorObjetivo(): Boolean = paseObjetivo != null || piloto.activo && !ConOtroTelefono.sigue

    /**
     * Lo mismo para [a] (v1.355): quien va con el grupo, el del grupo; quien juega por su cuenta o en otro de tus grupos, lo suyo o lo de quien
     * lo lleva. Antes todos miraban lo del grupo del autopiloto, aunque cazaran aparte.
     */
    fun cazaPorObjetivo(a: Acompanante): Boolean {
        if (!a.independiente) return cazaPorObjetivo()
        val lleva = a.sigueA?.let { r -> Acompanantes.lista.firstOrNull { it.ranura == r } } ?: a
        return lleva.mapaDeSuObjetivo != null || lleva.piloto.activo
    }

    /**
     * Una foto de cada personaje para el progreso del día (v1.235; cada 15 s, con el historial): si caza, dónde, con qué equipo, si en
     * grupo, y su EXP ganada, sus abates propios, sus muertes y sus pociones de cura. Lo que caza por un objetivo cuenta en el día, aparte
     * (v1.355; [roidle.nucleo.ProgresoDiario.Clave.dirigido]): antes no contaba y, con «Farmear el equipo» sin límite de tiempo, el día se
     * quedaba en «0 min cazando». true si sumó algo.
     */
    fun anotarProgreso(): Boolean {
        val ahora = System.currentTimeMillis()
        val dia = hoy()
        fun pociones(m: List<roidle.nucleo.EnMochila>) = m.filter { it.itemId in roidle.nucleo.Pociones.CURA && !it.equipado }.sumOf { it.cantidad }
        var sumo = false
        if (nombrePersonaje.isNotBlank()) {
            val caza = paso == Paso.CAZANDO && bot?.ligado == true && !tiendaEnCurso && mapaActual.isNotBlank()
            sumo = progreso.anotar(nombrePersonaje, dia, roidle.nucleo.ProgresoDiario.Foto(ahora, caza, mapaActual,
                roidle.nucleo.ProgresoDiario.firma(mochila), cazaEnGrupo(nombrePersonaje, mapaActual), expGanada, abatesPropiosHistorial,
                muertesSesion, pociones(mochila), cazaPorObjetivo()))
        }
        for (a in Acompanantes.lista) {
            if (a.nombre.isBlank()) continue
            val caza = a.paso == Paso.CAZANDO && a.botLigado == true && a.mapa.isNotBlank()
            sumo = progreso.anotar(a.nombre, dia, roidle.nucleo.ProgresoDiario.Foto(ahora, caza, a.mapa, roidle.nucleo.ProgresoDiario.firma(a.mochila),
                cazaEnGrupo(a.nombre, a.mapa), a.expGanada, a.abatesPropiosHistorial, a.muertesSesion, pociones(a.mochila), cazaPorObjetivo(a))) || sumo
        }
        return sumo
    }

    /**
     * Las líneas del progreso de [x] en el panel (v1.235): lo de hoy (y el último día anterior con datos) y, en su mapa, lo que rinde con
     * su equipo de ahora frente al anterior.
     */
    private fun lineasDeProgreso(x: Personaje): List<Pair<String, String>> {
        val l = ArrayList<Pair<String, String>>()
        val hoy = hoy()
        val dia = progreso.delDia(x.nombre, hoy)
        val antes = progreso.dias(x.nombre).firstOrNull { it < hoy }?.let { it to progreso.delDia(x.nombre, it) }
        if (dia.segundos > 0 || dia.muertes > 0 || antes != null)
            l += "Hoy" to (if (dia.segundos > 0 || dia.muertes > 0) roidle.nucleo.ProgresoDiario.texto(dia) else "todavía sin cazar") +
                (antes?.let { (d, s) -> " · el $d: ${roidle.nucleo.ProgresoDiario.texto(s)}" } ?: "")
        if (x.mapa.isNotBlank()) progreso.comparar(x.nombre, x.mapa, roidle.nucleo.ProgresoDiario.firma(x.mochila), cazaEnGrupo(x.nombre, x.mapa))?.let { c ->
            l += "Con su equipo" to roidle.nucleo.ProgresoDiario.texto(c, datos.mapas[c.mapa]?.nombre ?: c.mapa) { id ->
                roidle.nucleo.EquipoDeBuild.nombreConRanuras(datos.objeto(id), id) }
        }
        return l
    }

    @Synchronized fun capturarHistorial(ahora: Long): Boolean {
        val mapa = mapaActual
        var cambio = false
        val grupoKey = perfilGrupoHistorial()
        fun captura(m: roidle.nucleo.LecturaCombate.Medida, ab: Int?, z: Long?, botin: Long, sp: Long?) =
            roidle.nucleo.HistorialRendimiento.Captura(m.dano,m.curacion,m.inicios,m.efectos,ab?.toLong(),z,botin,sp)
        val m = resumenObservado()
        // Con el pase o el piloto de misiones el bot caza solo a un monstruo: no es lo que rinde el mapa y no se mezcla con
        // lo normal (las comparaciones de mapas y builds usan este historial).
        if (!cazaPorObjetivo() && paso == Paso.CAZANDO && bot?.ligado == true && !tiendaEnCurso && nombrePersonaje.isNotBlank() && m != null && mapa.isNotBlank()) {
            val c = captura(m,abatesPropiosHistorial,parametros["Zeny"],botin.zeny(datos).toLong(),parametros["SP"])
            cambio = historial.capturar("principal",perfilHistorial() + "|grupo:" + (grupoKey ?: "solo/no medido"),nombrePersonaje,mapa,ahora,c) || cambio
            if (grupoKey != null) {
                val comps = Acompanantes.cazando().filter { grupo?.apoyoDisponible(it.nombre) == true }
                val cs = comps.mapNotNull { a -> a.resumenObservado()?.let { captura(it,a.abatesPropiosHistorial,a.parametro("Zeny"),a.botin.zeny(datos).toLong(),a.parametro("SP")) } }
                if (cs.size == comps.size) cambio = historial.capturar("grupo",grupoKey,roidle.nucleo.HistorialRendimiento.GRUPO,mapa,ahora,(listOf(c)+cs).reduce { x,y -> x+y }) || cambio
                else historial.interrumpir("grupo")
            } else historial.interrumpir("grupo")
        } else { historial.interrumpir("principal"); historial.interrumpir("grupo") }
        Acompanantes.lista.forEach { a ->
            val am = a.resumenObservado()
            val id = "acompanante:${a.ranura}"
            if (!cazaPorObjetivo(a) && a.paso == Paso.CAZANDO && a.botLigado == true && a.nombre.isNotBlank() && a.mapa.isNotBlank() && am != null)
                cambio = historial.capturar(id,a.perfilHistorial()+"|grupo:"+(grupoKey ?: "no medido"),a.nombre,a.mapa,ahora,captura(am,a.abatesPropiosHistorial,a.parametro("Zeny"),a.botin.zeny(datos).toLong(),a.parametro("SP"))) || cambio
            else historial.interrumpir(id)
        }
        return cambio
    }

    /**
     * La config para cazar: ignora a [evitar] (si viene) y pone el modo de ataque que decidió el motor
     * (solo básico, o la habilidad elegida más el básico). Con las patadas del Taekwon, nunca «solo básico» (v1.388): en ese modo el Bot no
     * enciende las posturas que las sueltan.
     */
    fun configPara(base: org.json.JSONObject?, evitar: List<Int>?, estrategia: roidle.nucleo.Estrategia?): org.json.JSONObject? {
        var c = base ?: return null
        if (evitar != null) c = roidle.nucleo.EditarConfig.evitar(c, evitar)
        if (estrategia != null) {
            val h = estrategia.habilidad
            c = if (estrategia.usarHabilidades && h != null) {
                val actuales = roidle.nucleo.EditarConfig.skillsDe(c)
                roidle.nucleo.EditarConfig.skills(roidle.nucleo.EditarConfig.modoDeAtaque(c, "skills-e-basico"), listOf(h.id) + (actuales - h.id))
            } else roidle.nucleo.EditarConfig.modoDeAtaque(c,
                if (roidle.nucleo.PatadasDeTaekwon.leSalen(roidle.nucleo.AjustesDelJuego.clase(clase), skills.associate { it.id to it.nivel }).isEmpty()) "apenas-basico" else "skills-e-basico")
        }
        return c
    }

    /**
     * Qué guarda el jugador en vez de venderlo, además de lo que se guarda siempre (lo de su build elegida y lo que usa su bot: ver
     * [sePuedeVender]). Por omisión (v1.203, Angel: «solo eran las de refinamiento y la build seleccionada») solo el refino; las
     * cartas que ya tiene el álbum y lo raro se venden.
     */
    data class ReglasDeVenta(
        val guardarCartas: Boolean = false,
        val guardarRaros: Boolean = false,
        /** Materiales de refino: Oridecon, Elunium y sus minerales (v1.197: ya no los del Eden ni los de la forja). */
        val guardarRefino: Boolean = true,
        /** Lo que pide cualquier misión, aunque no la tengas aceptada. */
        val guardarParaMisiones: Boolean = false,
        /**
         * Materiales de [PRECIO_VALIOSO] z o más. Por omisión se venden (v1.150): son casi la mitad del valor del botín
         * de los mapas de nivel 20–70 (la venta al NPC es la renta principal del juego) y guardarlos llenaba la mochila.
         */
        val guardarValiosos: Boolean = false,
        /** Por omisión se vende el equipo que no es de su build elegida (v1.203; antes, el que no era de ninguna build ni de su clase). */
        val venderEquipoSinBuild: Boolean = true,
    )

    @Volatile var reglasDeVenta = ReglasDeVenta()
    /** El interruptor de la Culinária (v1.209): encendido, lo de la cocina no se vende ni va al armazém ([sePuedeVender]). */
    @Volatile var culinariaActiva = true

    /** Las cartas que el motor eligió para el arma de cada uno (v1.342; por nombre, [roidle.nucleo.CartasDeArma]): no se venden. */
    val cartasDeArma = java.util.concurrent.ConcurrentHashMap<String, roidle.nucleo.CartasDeArma.Eleccion>()
    fun cartasDeArmaDe(nombre: String): Set<Int> = cartasDeArma[nombre.trim().lowercase()]?.cartas.orEmpty()

    /**
     * Las cartas de la build que se le eligió a cada uno y acabarían puestas (v1.384; por nombre en minúsculas, [roidle.nucleo.CartasDeBuild]), con
     * «Farmear cartas» encendido para él. Las pone [Caza].
     */
    val cartasDeBuild = java.util.concurrent.ConcurrentHashMap<String, roidle.nucleo.CartasDeBuild.Eleccion>()
    /** Las que [nombre] busca para su equipo con lo que tiene ahora, por carta: las de su build y la que el motor eligió para su arma. */
    fun cartasParaSuEquipo(nombre: String, mochilaDe: List<roidle.nucleo.EnMochila>): Map<Int, roidle.nucleo.CartasDeBuild.Una> =
        nombre.trim().lowercase().let { roidle.nucleo.CartasDeBuild.paraSuEquipo(cartasDeBuild[it], cartasDeArma[it], mochilaDe) }
    /** Lo mismo en una línea, con las que no busca y por qué. Null si no se calculó (las cartas apagadas para él, sin build). */
    fun textoDeSusCartas(nombre: String, mochilaDe: List<roidle.nucleo.EnMochila>): String? {
        val e = cartasDeBuild[nombre.trim().lowercase()] ?: return null
        return roidle.nucleo.CartasDeBuild.texto(cartasParaSuEquipo(nombre, mochilaDe).values, e.no, datos).ifBlank { "ya tiene todas las que pide su build" }
    }
    /**
     * Las de una build que irían antes que la carta que se busca ahora y todavía no se pueden buscar, y por qué ([roidle.nucleo.PilotoDeCartas.porQueNo]),
     * por quien elige: vacío, el grupo de la principal; si no, quien caza por su cuenta.
     */
    val cartasQueEsperan = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** Las pociones de velocidad de cada personaje (v1.341; por nombre en minúsculas): las que le convienen en su mapa. Las pone [Caza]. */
    val velocidades = java.util.concurrent.ConcurrentHashMap<String, roidle.nucleo.PocionesDeVelocidad.Eleccion>()
    fun velocidadDe(nombre: String): roidle.nucleo.PocionesDeVelocidad.Eleccion? = velocidades[nombre.trim().lowercase()]
    /**
     * El juego dijo que [nombre] no puede tomar [noPuede] (v1.345): si alguna era de las suyas, no compra ni guarda más ninguna hasta que se elija
     * otra vez en su mapa, ya sin esa. true si tenía alguna.
     */
    fun quitarVelocidadQueNoPuede(nombre: String, noPuede: Set<Int>): Boolean {
        if (pocionesDeVelocidadDe(nombre).none { it in noPuede }) return false
        velocidades.remove(nombre.trim().lowercase())
        return true
    }
    /** Las que [nombre] guarda en la mochila porque las toma. */
    fun pocionesDeVelocidadDe(nombre: String): Set<Int> = velocidadDe(nombre)?.sirven?.map { it.id }?.toSet().orEmpty()
    /** Lo que [nombre] no vende porque es para él: sus pociones de velocidad y las cartas para su arma. */
    fun paraEl(nombre: String): Set<Int> = pocionesDeVelocidadDe(nombre) + cartasDeArmaDe(nombre)

    /**
     * Lo de velocidad de su viaje a [tienda]: (la poción, cuántas tener) o null si no toma ninguna, la tienda no la vende, ya lleva o no le
     * alcanza sin tocar la reserva. [gastoExtra]: lo que gasta el mismo viaje en una pieza.
     */
    fun compraDeVelocidad(nombre: String, tienda: roidle.nucleo.Tienda, zeny: Long, mochilaDe: List<roidle.nucleo.EnMochila>, gastoExtra: Long = 0): Pair<Int, Int>? {
        val e = velocidadDe(nombre) ?: return null
        val libre = zeny - gastoExtra - roidle.nucleo.DirectorDeEquipo.reservaReal(zeny, Autopiloto.reserva)
        val n = roidle.nucleo.PocionesDeVelocidad.cuantoTener(e, tienda.items[e.comprar.id], libre, mochilaDe)
        return if (n > 0) e.comprar.id to n else null
    }

    /**
     * [rapida] con lo demás de la lista de compra: primero si queda lugar de sobra (son 8 como mucho, y las de HP se llevan todo el peso libre);
     * con la mochila casi llena, después de las de HP (con menos de una tanda volvería a la tienda a los 10 min).
     */
    private fun conLaRapida(rapida: Pair<Int, Int>?, pociones: List<Pair<Int, Int>>, libre: Long): List<Pair<Int, Int>> {
        rapida ?: return pociones
        val pesa = (datos.objeto(rapida.first)?.peso ?: 0).toLong() * rapida.second
        return if (libre - pesa >= 2 * tandaMinima(pociones.firstOrNull()?.first)) listOf(rapida) + pociones else pociones + rapida
    }

    /**
     * ¿Va a la tienda solo por sus pociones de velocidad? Si no le queda ninguna de las que le sirven, no lleva una puesta que dure y le alcanza
     * para 2 h o más. Cuándo se puede ir lo mira quien pregunta ([roidle.nucleo.PocionesDeVelocidad.PAUSA_DEL_VIAJE_MS]).
     */
    fun faltaVelocidad(nombre: String, zeny: Long?, mochilaDe: List<roidle.nucleo.EnMochila>, puestos: Set<Int>): Boolean {
        val e = velocidadDe(nombre) ?: return false
        if (zeny == null || mochilaDe.isEmpty() || roidle.nucleo.PocionesDeVelocidad.puesta(puestos) > 0 || roidle.nucleo.PocionesDeVelocidad.cuantas(e, mochilaDe) > 0) return false
        val tienda = tiendaDelMandado() ?: return false
        return (compraDeVelocidad(nombre, tienda, zeny, mochilaDe)?.second ?: 0) >= 2 * roidle.nucleo.PocionesDeVelocidad.POR_HORA
    }

    /** La cuenta de SP de cada uno en su mapa (v1.380; por nombre en minúsculas; [roidle.nucleo.PocionesDeSp]). La pone [Caza]; quien apoya no tiene. */
    val cuentasDeSp = java.util.concurrent.ConcurrentHashMap<String, roidle.nucleo.PocionesDeSp.Cuenta>()
    fun cuentaDeSp(nombre: String): roidle.nucleo.PocionesDeSp.Cuenta? = cuentasDeSp[nombre.trim().lowercase()]
    /** Los que usan una habilidad que el motor no sabe simular: sin cuenta, su reserva de siempre. Quien no está ni aquí ni en [cuentasDeSp], todavía no se calculó. */
    val sinCuentaDeSp: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()
    /** Cuándo salió cada uno a comprar pociones de SP por última vez (v1.380): se compran las del tiempo que pasó. */
    private val salioPorSp = java.util.concurrent.ConcurrentHashMap<String, Long>()
    fun desdeLasDeSp(nombre: String, ahora: Long = System.currentTimeMillis()): Long? = salioPorSp[nombre.trim().lowercase()]?.let { (ahora - it).coerceAtLeast(0L) }
    fun anotarComproSp(nombre: String, ahora: Long = System.currentTimeMillis()) { nombre.trim().lowercase().takeIf { it.isNotEmpty() }?.let { salioPorSp[it] = ahora } }

    /** Lo que hace falta de un personaje para sus pociones de SP: el acompañante [a] o, si es null, la principal. */
    private class DeSp(val a: Acompanante?) {
        val nombre: String = a?.nombre ?: nombrePersonaje
        val apoya: Boolean = if (a != null) a.esApoyoPuro() || a.rol?.rol?.let { roidle.nucleo.ConfigDeRol.apoya(it) } == true
            else Autopiloto.roles[nombrePersonaje]?.rol?.let { roidle.nucleo.ConfigDeRol.apoya(it) } == true
        val suConfig = if (a != null) a.config else config
        val sp = if (a != null) a.parametro("SP") else parametro("SP")
        val spMax = a?.spMax() ?: spMax()
        val suMochila = a?.mochila ?: mochila
        val peso = if (a != null) a.parametro("Peso") else parametro("Peso")
        val pesoMax = if (a != null) a.parametro("Peso máximo") else parametro("Peso máximo")
        private fun cuanto(o: roidle.nucleo.EnMochila) = cuantoVender(o, if (a != null) a.misiones else misiones)
        private fun vende(o: roidle.nucleo.EnMochila) = a?.sePuedeVender(o) ?: sePuedeVender(o)
        /** Su zeny y lo que vende en el mismo viaje. */
        val dinero: Long by lazy { ((if (a != null) a.parametro("Zeny") else parametro("Zeny")) ?: 0L) + valorVendible(suMochila, { cuanto(it) }) { vende(it) } }
        /** El peso que le queda para pociones al salir de la tienda, ya vendido lo que vende; null = no se sabe. */
        val libre: Long? by lazy {
            if (peso == null || pesoMax == null || pesoMax <= 0) null
            else libreParaPociones(peso, pesoMax, 505) + pesoVendible(suMochila, { cuanto(it) }) { vende(it) }
        }
    }

    /**
     * Las pociones de SP que se lleva en su viaje a [tienda] el acompañante [a] (null = la principal). Quien apoya, las de siempre: lo mayor entre lo que
     * pide su [estrategia] de ataque y su reserva para curar. Quien ataca (v1.380), las que dice la cuenta de su mapa ([roidle.nucleo.PocionesDeSp]);
     * sin cuenta (usa una habilidad que el motor no sabe simular), una reserva si le faltan. [hp]: las de HP del mismo viaje, que llevan su lugar.
     */
    fun compraDeSp(a: Acompanante?, tienda: roidle.nucleo.Tienda, estrategia: roidle.nucleo.Estrategia?, hp: roidle.nucleo.CompraDePociones.Compra?,
                   ahora: Long = System.currentTimeMillis()): roidle.nucleo.CompraDePociones.Compra? {
        val x = DeSp(a)
        val nombre = { id: Int -> datos.objeto(id)?.nombre ?: "Objeto $id" }
        if (x.apoya) return listOfNotNull(roidle.nucleo.CompraDePociones.sp(tienda, estrategia, nombre, x.spMax),
            roidle.nucleo.CompraDePociones.spApoyo(tienda, x.spMax, nombre)).maxByOrNull { it.cantidad }
        val c = cuentaDeSp(x.nombre)
            ?: return if (roidle.nucleo.CompraDePociones.faltaSp(x.suConfig, false, x.sp, x.spMax, x.suMochila)) roidle.nucleo.CompraDePociones.spReserva(tienda, x.spMax, nombre) else null
        val e = c.compra ?: return null
        val n = cuantasDeSp(x, e, tienda, hp, ahora)
        if (n <= 0) return null
        // Lo que se pide a la tienda es cuántas tener: las que ya lleva de esa y las nuevas.
        val tiene = x.suMochila.filter { it.itemId == e.id }.sumOf { it.cantidad }
        return roidle.nucleo.CompraDePociones.Compra(e.id, tiene + n, "${e.nombre}: ${c.para} " +
            "(sin ellas, su SP le alcanza para el ${(c.alcanza * 100).toInt()} %); le convienen ${e.texto}")
    }

    private fun cuantasDeSp(x: DeSp, e: roidle.nucleo.PocionesDeSp.Eleccion, tienda: roidle.nucleo.Tienda, hp: roidle.nucleo.CompraDePociones.Compra?, ahora: Long): Int =
        roidle.nucleo.PocionesDeSp.cuantasComprar(e, tienda.items[e.id], x.dinero, x.suMochila, datos.objeto(e.id)?.peso ?: 0, x.pesoMax,
            roidle.nucleo.PocionesDeSp.pesoLibre(x.libre, hp, hp?.let { datos.objeto(it.id)?.peso } ?: 0), desdeLasDeSp(x.nombre, ahora))

    /**
     * ¿Le hacen falta pociones de SP al acompañante [a] (null = la principal) como para ir a la tienda por ellas (y antes que comprar equipo o refinar)?
     * Quien apoya, con menos de 10 encima, como siempre. Quien ataca, solo si el viaje se paga ([roidle.nucleo.PocionesDeSp.valeElViaje], v1.380): antes iba
     * cada 10 min con el SP al 30 % o menos, que gastando su habilidad con todos es lo normal.
     */
    fun necesitaSp(a: Acompanante?, ahora: Long = System.currentTimeMillis()): Boolean {
        val x = DeSp(a)
        if (x.suMochila.isEmpty()) return false
        val desde = desdeLasDeSp(x.nombre, ahora)
        val c = if (x.apoya) null else cuentaDeSp(x.nombre)
        // Recién conectado, con la cuenta sin hacer, no se va por si acaso.
        if (c == null) return (x.apoya || x.nombre.trim().lowercase() in sinCuentaDeSp) &&
            roidle.nucleo.CompraDePociones.faltaSp(x.suConfig, x.apoya, x.sp, x.spMax, x.suMochila) &&
            (x.apoya || desde == null || desde >= roidle.nucleo.PocionesDeSp.PAUSA_DEL_VIAJE_MS)
        val tienda = tiendaDelMandado() ?: return false
        return roidle.nucleo.PocionesDeSp.valeElViaje(c, x.sp, x.spMax, x.suMochila, desde) { c.compra?.let { cuantasDeSp(x, it, tienda, null, ahora) } ?: 0 }
    }

    /** ¿Le viene bien aprovechar el viaje de otro para las suyas (v1.380)? Le quedan pocas, se le pagan solas y hace rato que no compra. */
    fun leVienenBienDeSp(a: Acompanante): Boolean {
        val e = cuentaDeSp(a.nombre)?.compra ?: return false
        return roidle.nucleo.PocionesDeSp.lleva(a.mochila, e.id) < roidle.nucleo.PocionesDeSp.POCAS && (desdeLasDeSp(a.nombre) ?: Long.MAX_VALUE) >= roidle.nucleo.PocionesDeSp.PAUSA_DEL_VIAJE_MS
    }

    /** Los tuyos que el líder quiere en el grupo y no están, cada uno con por qué (lo pone la sesión del líder; v1.210). */
    @Volatile var faltanEnGrupo: List<String> = emptyList()
    /** Por qué el líder todavía no tiene grupo: con qué nombre lo pide y qué contestó el juego (lo pone la sesión del líder; v1.285). Vacío = tiene. */
    @Volatile var grupoSinArmar: String = ""

    /** Materiales de refino y sus minerales (Fracon, Emveretarcon, Oridecon, Elunium; y los «de la cuenta»). */
    private val MATERIALES_REFINO = setOf(1010, 1011, 984, 985, 756, 757, 7619, 7620, 6223, 6224)
    /**
     * Lo que gastan las habilidades (el servidor lo cobra de la mochila): gemas, Agua Bendita, trampas del Cazador, frascos del
     * Alquimista y piedras del Ninja. Desde la v1.203 se guarda solo lo que gastan las habilidades de su build o de su config
     * ([GASTAN]); toda esta lista, solo sin build elegida (como antes).
     */
    val CATALIZADORES = setOf(523, 715, 716, 717, 1065, 7135, 7136, 7137, 7138, 7139, 7521, 7522, 7523, 7524)

    /**
     * Lo que gasta de la mochila cada habilidad del jugador (v1.203): id de habilidad → objetos, de la descripción de cada una en la
     * wiki del juego (contenido 252: «Consome 1 Gema Azul»…). Antes las gemas, las trampas y los frascos se guardaban para todas las
     * clases (la Gema Amarilla en la mochila de un Pistolero). En este servidor el Santuario, Magnus Exorcismus, el Portal y
     * Resucitar no gastan gemas (su descripción no las pide); el Pilar de Fuego, la Gema Azul solo desde el nivel 6.
     */
    private val GASTAN: Map<Int, Set<Int>> = buildMap {
        put(12, setOf(717)); put(16, setOf(716)); put(80, setOf(717)); put(68, setOf(523))          // Escudo Mágico, Maldición Pétrea, Pilar de Fuego, Aspersio
        // Volcán, Diluvio y Vendaval: solo la Amarilla (v1.381; la descripción lo dice bien desde la 1.2.8). Área de Protección, las dos.
        listOf(285, 286, 287).forEach { put(it, setOf(715)) }; put(288, setOf(715, 717))
        put(289, setOf(715)); put(290, setOf(715))                                                   // Disipar, Abracadabra
        put(362, setOf(715, 716, 717, 523)); put(483, setOf(715, 717)); put(484, setOf(717))        // Basílica, Ganbantein, Gravitación
        put(140, setOf(716)); put(141, setOf(716)); put(220, setOf(716))                             // Polvo Venenoso, Explosión Tóxica, Grafiti
        listOf(115, 116, 117, 118, 119, 120, 121, 122, 123, 125).forEach { put(it, setOf(1065)) }   // las trampas del Cazador
        put(229, setOf(7135)); put(230, setOf(7136)); put(232, setOf(7137)); put(233, setOf(7138))  // Fuego Griego, Terror Ácido, Planta, Esfera Marina
        listOf(234, 235, 236, 237, 479).forEach { put(it, setOf(7139)) }                             // Revestimientos
        put(490, setOf(7135, 7136)); put(243, setOf(7142))                                           // Demostración Ácida, Llamar Homúnculo (Embrión)
        put(535, setOf(7521)); put(536, setOf(7521)); put(538, setOf(7522)); put(539, setOf(7522))  // piedras del Ninja
        put(541, setOf(7523)); put(542, setOf(7523)); put(532, setOf(7524))
        put(523, (13250..13254).toSet()); put(524, (13255..13259).toSet())                           // Shuriken y Kunai
        put(1004, setOf(1771)); put(378, setOf(678)); put(405, setOf(1025))                          // Cuchillo Envenenado, Encantar con Veneno Mortal, Telaraña
        put(280, setOf(990)); put(281, setOf(991)); put(282, setOf(992)); put(283, setOf(993))      // armas encantadas del Sabio
    }

    /** Lo que gastan las habilidades [ids] ([nivelDe]: su nivel, para el Pilar de Fuego; null = no se sabe, se guarda). */
    private fun gastanLas(ids: Collection<Int>, nivelDe: (Int) -> Int?): Set<Int> =
        ids.flatMap { h -> if (h == 80 && (nivelDe(h) ?: 10) < 6) emptySet() else GASTAN[h].orEmpty() }.toSet()

    /** Las que piden uno cualquiera de su lista, no todos: Arrojar Shuriken y Arrojar Kunai (cualquier shuriken, cualquier kunai). */
    private val PIDEN_UNO = setOf(523, 524)

    /**
     * Las habilidades de [habilidades] (id → nivel) que gastan un objeto que no está en [mochila], con el nombre de lo que les falta
     * (v1.304, [roidle.nucleo.PerfilDeCombate.sinObjeto]): no van a la config del bot, porque el servidor no las deja salir. Antes
     * GrinSluner llevaba la Trampa Congelante en su lista de ataques sin ninguna Trampa. Con la mochila sin llegar (vacía), ninguna: no
     * se sabe. Al conseguir lo que falta, vuelven en la revisión siguiente de la config.
     */
    fun sinObjetoPara(habilidades: Map<Int, Int>, mochila: List<roidle.nucleo.EnMochila>): Map<Int, String> {
        if (mochila.isEmpty()) return emptyMap()
        val lleva = mochila.filter { it.cantidad > 0 }.map { it.itemId }.toSet()
        return habilidades.mapNotNull { (id, nivel) ->
            if (nivel <= 0) return@mapNotNull null
            val pide = gastanLas(listOf(id)) { nivel }
            val faltan = if (id in PIDEN_UNO) pide.takeIf { p -> p.none { it in lleva } }?.take(1).orEmpty() else pide.filter { it !in lleva }
            if (faltan.isEmpty()) null else id to faltan.joinToString(" y ") { datos.objeto(it)?.nombre ?: "objeto $it" }
        }.toMap()
    }

    /** Toda la munición (flechas, balas, esferas, shurikens, kunais y el Cuchillo Envenenado): se guarda solo la que usa (v1.203). */
    private val MUNICIONES: Set<Int> by lazy {
        roidle.nucleo.Municion.FLECHAS.keys + roidle.nucleo.Municion.BALAS.keys + roidle.nucleo.Municion.ESFERAS.keys + (13250..13259) + 1771
    }

    /**
     * Lo que pide la build elegida de un personaje (v1.203): su equipo por fase (con las alternativas), sus cartas, la munición de sus
     * armas y lo que gastan sus habilidades. Antes se guardaba lo de cualquier build (la de otros estilos y otras clases).
     */
    class DeLaBuild(val build: roidle.nucleo.Build, val objetos: Set<Int>, val municion: Set<Int>, val gastan: Set<Int>)

    /** Las últimas builds vistas (la de la principal y las de los acompañantes), por identidad: armarlas en cada objeto era caro. */
    @Volatile private var buildsVistas: List<DeLaBuild> = emptyList()

    fun deLaBuild(b: roidle.nucleo.Build): DeLaBuild {
        buildsVistas.firstOrNull { it.build === b }?.let { return it }
        val objetos = (b.equipo.flatMap { it.objetos } + b.cartas.map { it.id } +
            b.equipoCompleto.flatMap { f -> f.piezas.flatMap { it.todas } + f.cartas.map { it.item } }).toSet()
        val municion = objetos.flatMap { id -> datos.objeto(id)?.equipo?.armaTipo?.takeIf { it.isNotBlank() }?.let { roidle.nucleo.Municion.familia(it)?.keys }.orEmpty() }.toSet()
        val gastan = gastanLas(b.habilidades.map { it.id }) { h -> b.habilidades.filter { it.id == h }.maxOfOrNull { it.nivel } }
        return DeLaBuild(b, objetos, municion, gastan).also { n -> buildsVistas = (listOf(n) + buildsVistas.filter { it.build !== b }).take(8) }
    }

    /** La comida del homúnculo (Ración para Bichito, Garleta, Scell, Zargonio): la guarda la línea del Alquimista. */
    private val COMIDA_HOMUNCULO = setOf(537, 910, 911, 912)
    private val CLASES_CON_HOMUNCULO = setOf("Alchemist", "Creator", "Biochemist", "Genetic")

    /**
     * Los objetos que usa el bot de esa cuenta: cualquiera de las listas de su config en «sobrevivencia» y «consumiveis»
     * (pociones de HP y SP, curar estados, comidas de evento, buffs…; la app agrega a su config las pociones que compra) y lo que
     * gastan las habilidades de su config de ataque y de apoyo ([GASTAN], v1.203). Antes solo se miraban las pociones y se
     * vendían la Poción Verde, la Panacea o las comidas de evento que el bot sí usa.
     */
    fun objetosDelBot(config: JSONObject?): Set<Int> {
        config ?: return emptySet()
        cacheObjetosDelBot[config]?.let { return it }
        val out = HashSet<Int>()
        fun recorrer(v: Any?) {
            when (v) {
                is JSONObject -> v.keys().forEach { k -> recorrer(v.opt(k)) }
                is org.json.JSONArray -> for (i in 0 until v.length()) recorrer(v.opt(i))
                is Number -> v.toInt().takeIf { it >= 500 && datos.objeto(it) != null }?.let { out += it }
            }
        }
        listOf("sobrevivencia", "consumiveis").forEach { recorrer(config.opt(it)) }
        val apoyos = config.optJSONObject("suporte")?.optJSONArray("lista")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optInt("skillId") } }.orEmpty()
        out += gastanLas(roidle.nucleo.EditarConfig.skillsDe(config) + apoyos) { null }
        cacheObjetosDelBot[config] = out
        return out
    }
    /** Por config (cada cuenta tiene la suya; cada config nueva es otro objeto). */
    private val cacheObjetosDelBot = java.util.Collections.synchronizedMap(java.util.WeakHashMap<JSONObject, Set<Int>>())

    /** Cuántos de [id] piden las misiones aceptadas (se guardan hasta entregarlas; lo que sobra se vende). */
    fun pedidoPorMisiones(id: Int, misiones: roidle.nucleo.ListaDeMisiones?): Long =
        misiones?.misiones?.filter { it.aceptada }?.sumOf { m -> m.objetivos.filter { it.itemId == id }.sumOf { it.total ?: 0L } } ?: 0L

    /**
     * Cuántos de la pila [o] se venden: todos, menos lo que piden las misiones aceptadas. (Los topes de la v1.194–v1.198 —30 de comida
     * de mascota, la Naturaleza Grandiosa del Herrero y la Botella Vacía del Alquimista— se fueron en la v1.203: el juego no tiene
     * mascotas y el bot no forja ni prepara pociones; la comida del homúnculo la guarda entera la línea del Alquimista.)
     */
    fun cuantoVender(o: roidle.nucleo.EnMochila, misiones: roidle.nucleo.ListaDeMisiones?): Int =
        (o.cantidad - pedidoPorMisiones(o.itemId, misiones)).coerceIn(0L, o.cantidad.toLong()).toInt()

    const val PRECIO_VALIOSO = 200

    /** Lo que respondió el juego al último cupón, por personaje. */
    val cupones = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** El grupo del personaje principal y si en él es miembro (el líder es otro: el autopiloto no cambia de mapa). */
    @Volatile var grupo: roidle.nucleo.EstadoDeGrupo? = null
    @Volatile private var deOtroLider = false
    /** También mientras el grupo lo lleva el otro teléfono (v1.385, [ConOtroTelefono.sigue]): cambia sola con los turnos. */
    var grupoMiembro: Boolean
        get() = deOtroLider || ConOtroTelefono.sigue
        set(v) { deOtroLider = v }
    /** El autopiloto de este teléfono elige el mapa de siempre. No si el grupo es de otro líder, ni si lo calcula el otro teléfono (v1.385). */
    val eligeElMapa: Boolean get() = !grupoMiembro && !ConOtroTelefono.soloLoSuyo
    /**
     * En el grupo de un líder que no es de los tuyos: eso le frena también sus mandados. Con quien lleva el grupo en tu otro teléfono (v1.385) no: hace los
     * suyos como las demás de aquí y vuelve con él.
     */
    val enGrupoAjeno: Boolean get() = deOtroLider

    /** Para guardar los ajustes del autopiloto desde el núcleo (lo pone el servicio). */
    @Volatile var alGuardarAutopiloto: (() -> Unit)? = null

    /** Si hay un mandado de tienda en curso (lo pone el servicio). */
    @Volatile var tiendaEnCurso = false
    /** Qué mandado tiene a la principal («en la tienda», «en la Praça de EXP»…); vacío = ninguno. */
    @Volatile var mandadoTexto = ""

    /** La tienda para vender y comprar pociones: la de la plaza de Prontera (al aire libre) que vende la poción. */
    fun tiendaDePociones(id: Int): roidle.nucleo.Tienda? =
        datos.tiendas.filter { id in it.items && !it.mapa.contains("_in") && !it.mapa.contains("church") }.minByOrNull { if (it.mapa == "prontera") 0 else 1 }
            ?: datos.tiendas.firstOrNull { id in it.items }

    /**
     * ¿Este objeto se vende al NPC con tus reglas? (para el zeny por hora: lo que se guarda no entra). Lo mismo que
     * [sePuedeVender] pero por objeto, sin mirar si está puesto.
     */
    fun seVendeId(id: Int): Boolean {
        // Se guarda mientras no cambien tus reglas, la config (pociones del bot) ni las misiones (el ranking lo pide miles de veces).
        versionDeVenta()
        synchronized(cacheVende) {
            // Con su build elegida (v1.203: lo que guarda es lo de esa build, no lo de cualquiera); sin la mochila (cambia a cada rato y
            // el cálculo no se puede rehacer por eso): la munición que cuenta es la de las armas de su build.
            return cacheVende.getOrPut(id) { sePuedeVender(roidle.nucleo.EnMochila(-1, id, 0, 1, 0, 0), config, misiones, albumPrincipal, clasesVende, null, Autopiloto.build) }
        }
    }

    /**
     * Tus reglas de venta y lo que las mueve (la config, las misiones, la progresión de equipo, la clase, la build, el álbum) en un
     * número, sin armar texto (v1.186: el motor pregunta por cada objeto de cada monstruo en cada cálculo, cientos de miles de veces por
     * vuelta, y antes cada pregunta armaba un texto largo).
     */
    private fun firmaVenta(): Int {
        var h = reglasDeVenta.hashCode()
        h = 31 * h + System.identityHashCode(config)
        h = 31 * h + System.identityHashCode(misiones)
        h = 31 * h + (if (Autopiloto.progresionEquipo) 1 else 0)
        h = 31 * h + (clase ?: -1)
        h = 31 * h + System.identityHashCode(Autopiloto.build)
        h = 31 * h + (albumPrincipal?.registradas?.size ?: -1)
        h = 31 * h + (if (albumPrincipal?.disponible == true) 1 else 0)
        h = 31 * h + roidle.nucleo.DropsDelServidor.version
        return h
    }

    /** La versión de tus reglas de venta: sube cada vez que cambian (va en lo que guarda el motor y en el cálculo de la pantalla). */
    fun versionDeVenta(): Int {
        val f = firmaVenta()
        synchronized(cacheVende) {
            if (!firmaRevisada || f != firmaVende) { cacheVende.clear(); firmaVende = f; clasesVende = clasesParaVenta(); firmaRevisada = true; versionVenta++ }
            return versionVenta
        }
    }
    private val cacheVende = HashMap<Int, Boolean>()
    private var firmaVende = 0
    private var clasesVende: List<String> = emptyList()
    private var firmaRevisada = false
    private var versionVenta = 0

    init {
        roidle.nucleo.MotorDeCaza.seVende = { seVendeId(it) }
        roidle.nucleo.MotorDeCaza.versionVenta = { versionDeVenta() }
    }

    /** ¿La principal vende [o] en la tienda? Con su config, sus misiones, su álbum, su mochila y su build elegida (ver la de abajo). */
    fun sePuedeVender(o: roidle.nucleo.EnMochila): Boolean = motivoParaGuardar(o) == null

    /**
     * Por qué la principal guarda [o] (null = lo vende): lo que dice su mochila (v1.265). Con [conPrecio] en false (v1.369, los hallazgos), sin
     * mirar si la tienda lo compra: «la tienda no lo compra» tapaba que además era de su build.
     */
    fun motivoParaGuardar(o: roidle.nucleo.EnMochila, conPrecio: Boolean = true): String? = motivoParaGuardar(o, config, misiones, albumPrincipal, clasesParaVenta(), mochila,
        Autopiloto.build, conPrecio = conPrecio, cocinero = cocinero(parametro("Nivel base"), atributos),
        guardadas = guardadasPorMapa(nombrePersonaje, mochila, parametro("Peso máximo")), paraEl = paraEl(nombrePersonaje),
        renacido = clase in roidle.nucleo.Trascendidas.CLASES)

    /** Quien cocina, para la chance de la Culinária (v1.211); null sin sus atributos. */
    fun cocinero(nivelBase: Long?, a: roidle.nucleo.Atributos?): roidle.nucleo.Culinaria.Cocinero? =
        a?.let { roidle.nucleo.Culinaria.Cocinero((nivelBase ?: 1L).toInt(), it.dex, it.luk) }

    /**
     * Las clases cuyo equipo se guarda con la progresión de equipo: la de ahora y las que le siguen en su build (un Arquero
     * de bardo guarda lo de Arquero y lo de Bardo; lo de otras clases se vende). Sin build, la de ahora.
     */
    fun clasesParaVenta(): List<String> = clasesParaVenta(clase, Autopiloto.build)
    fun clasesParaVenta(claseId: Int?, build: roidle.nucleo.Build?): List<String> {
        // Las transclases usan el equipo de su clase base (Lorde → Caballero, Criador → Alquimista…).
        val actual = claseId?.let { roidle.nucleo.SeguirBuild.CLASES[it] ?: TRANSCLASES[it] } ?: return emptyList()
        val camino = build?.camino.orEmpty()
        val i = camino.indexOf(actual)
        return (if (i >= 0) camino.drop(i) else listOf(actual)).distinct()
    }

    /** Los ids de transclase del juego y la clase base cuyo equipo usan. */
    private val TRANSCLASES = mapOf(4001 to "Novice", 4002 to "Swordman", 4003 to "Mage", 4004 to "Archer", 4005 to "Acolyte", 4006 to "Merchant",
        4007 to "Thief", 4008 to "Knight", 4009 to "Priest", 4010 to "Wizard", 4011 to "Blacksmith", 4012 to "Hunter", 4013 to "Assassin",
        4014 to "Knight", 4015 to "Crusader", 4016 to "Monk", 4017 to "Sage", 4018 to "Rogue", 4019 to "Alchemist", 4020 to "Bard",
        4021 to "Dancer", 4022 to "Crusader")

    /** Lo que pagaría el NPC por lo que se vende de [mochila] (el viaje vende primero: ese zeny cuenta para comprar). [cuanto]: cuántos de cada pila. */
    fun valorVendible(mochila: List<roidle.nucleo.EnMochila>, cuanto: (roidle.nucleo.EnMochila) -> Int = { it.cantidad }, vender: (roidle.nucleo.EnMochila) -> Boolean): Long =
        mochila.filter { !it.equipado && it.cantidad > 0 && vender(it) }.sumOf { (datos.objeto(it.itemId)?.ventaNpc ?: 0).toLong() * minOf(it.cantidad, cuanto(it)) }

    /** Cuánto pesa (como lo cuenta el servidor) lo que la tienda compraría de [mochila]. */
    fun pesoVendible(mochila: List<roidle.nucleo.EnMochila>, cuanto: (roidle.nucleo.EnMochila) -> Int = { it.cantidad }, vender: (roidle.nucleo.EnMochila) -> Boolean): Long =
        mochila.filter { !it.equipado && vender(it) }.sumOf { (datos.objeto(it.itemId)?.peso ?: 0).toLong() * minOf(it.cantidad, cuanto(it)) }

    /**
     * «Próximas mejoras» (v1.234; [roidle.nucleo.EquipoDeBuild.proximasMejoras]): las 5 que más rinden por zeny, con lo que la forja y el
     * viaje a la tienda ven (su zeny, la reserva, el turno del refino y el límite de cada pieza); lo que cae, al final. null si no hay.
     */
    private fun proximasMejoras(x: Personaje, r: roidle.nucleo.EquipoDeBuild.Revision, nivel: Int, clase: String?, c: roidle.caza.Almacenes?): String? {
        val z = x.parametro("Zeny")
        val res = z?.let { roidle.nucleo.DirectorDeEquipo.reservaReal(it, Autopiloto.reserva) } ?: 0L
        val apoyo = x.esApoyoPuro()
        val compraria: (roidle.nucleo.EquipoDeBuild.Linea) -> Boolean = { l ->
            z != null && Autopiloto.progresionEquipo && l.precio > 0 && z - l.precio >= res && l.precio <= z * 6 / 10 }
        val prep = roidle.nucleo.ArmaQueCae.con(roidle.nucleo.EquipoDeBuild.preparacion(r, datos, compraria),
            Autopiloto.planesEquipo[x.nombre]?.armaPorPreparar, x.mochila, datos)
        val primero = if (Autopiloto.refinoPorIgual) null else roidle.nucleo.EquipoDeBuild.refinoPrimero(r.build, nivel, apoyo, datos)
        val limite: (roidle.nucleo.EnMochila) -> Int = { p -> c?.let { Preferencias.hastaQueRefino(it, x.nombre, p) } ?: roidle.nucleo.CartasQuePierden.limite(p) }
        // Lo puesto por el mapa que no es de su build no se refina (v1.236), como en la forja.
        val sinRefinar = equipoDelMapa.sinRefinar(x.nombre, x.mochila, piezasDeLaBuild(r.build))
        val pasos = roidle.nucleo.PlanDeRefino.evaluar(x.mochila, datos, z ?: 0L, res, apoyo, prep.piezas, prep.reemplazar or sinRefinar, limite, primero)
        val zenyHora = if (apoyo) null else x.rendimiento()?.zenyHora
        val m = roidle.nucleo.EquipoDeBuild.proximasMejoras(r, nivel, clase, x.mochila, datos, z, Autopiloto.reserva, pasos, Autopiloto.fueraDeLaBuild, zenyHora)
        if (m.isEmpty()) return null
        val medido = roidle.nucleo.Runas.perfilDe(r.build, datos).pesos != null
        return m.take(5).mapIndexed { i, it -> "${i + 1}) ${it.resumen()}" }.joinToString("  ") +
            if (medido) "  (lo que rinde: 1 ≈ 1 % de EXP por hora, medido con el motor)" else "  (lo que rinde, en puntos de DEF: falta medirlo con el motor)"
    }

    /**
     * El panel «Progresión» de un personaje (v1.185): lo siguiente de cada parte de su progreso y qué lo frena, con lo que la app ya
     * calcula (la revisión de la build, la forja, las runas, el Codex, el álbum, la Jornada, el peso). [x]: el principal o un acompañante.
     */
    fun progresion(x: Personaje, c: roidle.caza.Almacenes? = null): List<Pair<String, String>> {
        // Lo mismo durante 5 s (la pantalla se repinta seguido; revisar la build y lo que pesa no es gratis).
        val clave = "${x.nombre}|${System.identityHashCode(x.mochila)}|${x.nivel}|${x.claseId}"
        progresionCache[x.nombre]?.let { (cuando, k, l) -> if (k == clave && System.currentTimeMillis() - cuando < 5_000) return l }
        val l = ArrayList<Pair<String, String>>()
        val nombre = x.nombre
        // La clase que tiene de verdad (v1.346): con ella se revisa el equipo (lo que es solo para trascendidas).
        val clase = roidle.nucleo.DirectorDeEquipo.claseDe(x.claseId)
        val nivel = x.nivel?.toInt() ?: 0
        val s = Caza.sesionDe(nombre)
        // La clase: lo que dice el cambio de clase; con la 2ª clase, cuándo renace.
        val cambio = cambioDeClase[nombre.lowercase()].orEmpty()
        val real = x.claseId?.let { roidle.nucleo.Trascendidas.nombre(it) }
        val renace = x.build?.let { b -> real?.let { roidle.nucleo.PlanDeClase.siguiente(b, it) } } == "Novice_High"
        l += "Clase" to when {
            cambio.isNotBlank() -> cambio
            renace -> "a Base 99 y Job 50 renace con la Valquiria (ahora ${x.nivel ?: "?"} / ${x.nivelClase ?: "?"}), si su build la elegiste tú"
            x.build == null -> "sin build: el cambio de clase no se hace solo"
            else -> "nada pendiente"
        }
        // Con lo mejor de fuera de la build (v1.230), lo compre o no: las líneas, las de la build (la compra de fuera la decide el director
        // con el motor); lo de fuera, en su propia línea.
        val r = roidle.nucleo.EquipoDeBuild.revisar(x.build, nivel, clase, x.mochila, datos, calcularFuera = true)
        if (r != null) {
            val falta = r.lineas.firstOrNull { it.estado !in setOf(roidle.nucleo.EquipoDeBuild.Estado.PUESTO, roidle.nucleo.EquipoDeBuild.Estado.SE_QUEDA, roidle.nucleo.EquipoDeBuild.Estado.LO_DECIDE_EL_ARMA) }
            // Lo que la app le quitó hace poco para ponerle otra (v1.356) espera: se dice hasta cuándo.
            val espera = falta?.takeIf { it.estado == roidle.nucleo.EquipoDeBuild.Estado.EN_MOCHILA }?.let { f -> x.mochila.firstOrNull { it.indice == f.indice && it.itemId == f.objeto } }
                ?.let { quitadaHasta(nombre, it, x.mochila, x.build, nivel) }
            l += "Equipo" to (r.titulo().substringAfter(": ") + (falta?.let { " · ${it.texto}" } ?: "") +
                (espera?.let { " Espera hasta ${SimpleDateFormat("d/M HH:mm", Locale.ROOT).format(Date(it))}: la app se la quitó hace poco para ponerle otra, y no cambia de una a otra todo el día." } ?: ""))
            val cartas = r.cartas.filterNot { "ya está puesta" in it }
            // Primero la que tiene suelta: dónde va a ir o qué espera (v1.382).
            l += "Cartas" to if (r.cartas.isEmpty()) "su build no pide cartas" else if (cartas.isEmpty()) "las de la fase, encajadas"
                else cartas.firstOrNull { "la tienes" in it } ?: cartas.first()
            // Las que busca al farmear cartas (v1.384), para qué pieza, y las que no y por qué.
            textoDeSusCartas(nombre, x.mochila)?.let { l += "Cartas que busca" to it }
            // Lo mejor de fuera de la build que rinde claramente más (v1.230), y si lo busca.
            if (r.fuera.isNotEmpty()) l += "Fuera de la build" to (r.fuera.joinToString(" · ") { roidle.nucleo.EquipoDeBuild.textoFuera(it, datos) } +
                if (Autopiloto.fueraDeLaBuild) "" else " (no lo busca: «Solo la build» en Comprar y refinar equipo)")
            // Lo de la fase siguiente que compra de antemano (v1.233), con lo que sobre después de lo de la fase de ahora.
            if (r.adelanto.isNotEmpty()) l += "De antemano" to r.adelanto.joinToString(" · ") { it.texto.substringAfter("): ") } +
                " (fase ${r.build.equipoCompleto.firstOrNull { it.desde > r.fase.hasta }?.let { "${it.nombre}, desde el nivel ${it.desde}" } ?: "siguiente"})"
            // Las próximas mejoras (v1.234): lo que compra y lo que refina, con lo que rinde, lo que cuesta y cuándo.
            proximasMejoras(x, r, nivel, clase, c)?.let { l += "Próximas mejoras" to it }
        } else l += "Equipo" to if (x.build == null) "sin build" else "sin revisión todavía"
        // El progreso del día (v1.235): lo de hoy y lo que rinde con su equipo de ahora frente al anterior, en su mapa.
        l += lineasDeProgreso(x)
        // El equipo según el mapa (v1.236): lo que se pone en cada mapa y lo que guarda para ellos.
        equipoDelMapa.texto(x.nombre, datos, x.mochila)?.let { l += "Equipo según el mapa" to it }
        val forja = s?.historialForja?.resumen { id -> datos.objeto(id)?.nombre ?: "objeto $id" }.orEmpty()
        l += "Refino" to listOfNotNull(Autopiloto.textoForja().takeIf { x is PersonajePrincipal && it.isNotBlank() }, forja.ifBlank { null }).joinToString(" · ").ifBlank { "sin intentos en esta sesión" }
        l += "Runas" to textoRunas(x.mochila) { x.sePuedeVender(it) }.ifBlank { "lo puesto no trae runas (solo el equipo que cae las trae)" }
        // Los conjuntos del juego (v1.229): los completos, los que se completan con lo de la mochila y a los que les falta una pieza.
        roidle.nucleo.Conjuntos.resumen(x.mochila, datos, clase).takeIf { it.isNotBlank() }?.let { l += "Conjuntos" to it }
        s?.puntosDelCodex?.let { l += "Codex" to roidle.nucleo.PuntosDelCodex.resumen(it) }
        if (x.albumTexto.isNotBlank()) l += "Álbum" to x.albumTexto.removePrefix("Álbum de Cartas: ")
        if (x is PersonajePrincipal) Autopiloto.jornadaPendiente.takeIf { it.isNotEmpty() }?.let { j ->
            l += "Jornada" to ((j[mapaActual]?.let { "aquí ${roidle.nucleo.Jornada.texto(it)}" } ?: "aquí nada pendiente") + " · ${j.size} mapas con misiones")
        }
        val p = x.parametro("Peso"); val pm = x.parametro("Peso máximo")
        if (p != null && pm != null && pm > 0) {
            val pct = p * 100 / pm
            l += "Peso" to "$pct %" + (if (pct >= 40) loQueMasPesa(x.mochila, pm, 3) { x.sePuedeVender(it) }.takeIf { it.isNotBlank() }?.let { " · lo que más pesa sin venderse: $it" } ?: "" else "")
        }
        // Lo que el juego mide de verdad (v1.208) y lo que hay en su armazém (v1.207).
        medidaDe(nombre)?.let { l += "Medidor del juego" to it }
        armazemTexto[nombre]?.let { l += "Almacén" to it }
        // Lo que comió y cocinó en esta sesión (v1.209).
        cocinaDe(nombre)?.let { l += "Cocina" to it }
        progresionCache[x.nombre] = Triple(System.currentTimeMillis(), clave, l)
        return l
    }
    private val progresionCache = java.util.concurrent.ConcurrentHashMap<String, Triple<Long, String, List<Pair<String, String>>>>()

    /** Lo que dice el medidor del grupo del juego de [nombre] en la sesión de caza de ahora (v1.208); null si no llegó nada. */
    fun medidaDe(nombre: String): String? {
        val s = Caza.sesionDe(nombre) ?: return null
        val m = s.miMedida() ?: return null
        return s.medidor.texto(m, System.currentTimeMillis())
    }

    /** Lo que comió y cocinó [nombre] en esta sesión (v1.209); null si todavía nada. */
    fun cocinaDe(nombre: String): String? = Caza.sesionDe(nombre)?.cocina?.texto(System.currentTimeMillis(), ::nombreDeCocina)

    /** El nombre de un objeto de la Culinária (v1.209): el Portátil y el Caseiro no vienen en la lista de objetos de la wiki. */
    fun nombreDeCocina(id: Int): String = datos.objeto(id)?.nombre ?: roidle.nucleo.Culinaria.NOMBRES[id] ?: "objeto $id"

    /** Lo de la última visita al armazém de cada personaje y lo que vio adentro (lo pone el servicio; v1.207). */
    val armazemTexto = java.util.concurrent.ConcurrentHashMap<String, String>()

    /**
     * Las runas de lo puesto, pieza por pieza, y las piezas de la mochila que las traen buenas (v1.185): cuántas se guardan y cuántas
     * se venden ([vender]: la regla de venta de ese personaje; v1.187, las que no puede usar se venden); vacío si nada trae runas.
     * «Gibão +4: HP máx. +250 (Legendaria) · DEF +3 (Rara); … · en la mochila, 5 piezas con runas Raras o Legendarias: 2 se guardan y
     * 3 que no puede usar se venden».
     */
    fun textoRunas(mochila: List<roidle.nucleo.EnMochila>, vender: (roidle.nucleo.EnMochila) -> Boolean): String {
        val puestas = mochila.filter { it.equipado && it.runas.isNotEmpty() }.sortedBy { roidle.nucleo.Ranura.orden(it.puesto) }
            .joinToString("; ") { "${datos.objeto(it.itemId)?.nombre ?: "objeto ${it.itemId}"}${if (it.refino > 0) " +${it.refino}" else ""}: ${roidle.nucleo.Runas.lista(it.runas)}" }
        val buenas = mochila.filter { !it.equipado && roidle.nucleo.Runas.buenas(it.runas) }
        val seVenden = buenas.count { vender(it) }
        val seGuardan = buenas.size - seVenden
        fun piezas(n: Int) = "$n pieza${if (n > 1) "s" else ""}"
        // Una pieza con runas buenas que se puede poner nunca se vende: las que se venden son las que no puede usar.
        val enMochila = when {
            buenas.isEmpty() -> null
            seVenden == 0 -> "en la mochila, ${piezas(seGuardan)} con runas Raras o Legendarias (se guardan)"
            seGuardan == 0 -> "en la mochila, ${piezas(seVenden)} con runas Raras o Legendarias que no puede usar (se venden: las runas no se pasan a otra pieza)"
            else -> "en la mochila, ${piezas(buenas.size)} con runas Raras o Legendarias: $seGuardan se guarda${if (seGuardan > 1) "n" else ""} y $seVenden que no puede usar se vende${if (seVenden > 1) "n" else ""}"
        }
        return listOfNotNull(puestas.ifBlank { null }, enMochila).joinToString(" · ")
    }

    /**
     * Lo que más pesa y no se vende (v1.185): para saber qué llena la mochila (Stravline iba al 65 % con el 1 % vendible). En
     * porcentaje del peso máximo; vacío si no hay nada que pese.
     */
    fun loQueMasPesa(mochila: List<roidle.nucleo.EnMochila>, pesoMax: Long, cuantos: Int = 4, vender: (roidle.nucleo.EnMochila) -> Boolean): String {
        if (pesoMax <= 0) return ""
        return mochila.filter { !it.equipado && !vender(it) }
            .groupBy { it.itemId }.map { (id, l) -> id to l.sumOf { (datos.objeto(id)?.peso ?: 0).toLong() * it.cantidad } to l.sumOf { it.cantidad } }
            .filter { it.first.second > 0 }.sortedByDescending { it.first.second }.take(cuantos)
            .joinToString(", ") { (p, n) -> "${datos.objeto(p.first)?.nombre ?: "objeto ${p.first}"} ×$n (${"%.1f".format(p.second * 100.0 / pesoMax)} %)" }
    }

    /** ¿Se vende [o] en la tienda? (la de [motivoParaGuardar], que además dice por qué se guarda: v1.265, para la mochila). */
    fun sePuedeVender(o: roidle.nucleo.EnMochila, config: JSONObject?, misiones: roidle.nucleo.ListaDeMisiones?, album: roidle.nucleo.AlbumDeCartas? = null,
                      clases: Collection<String> = emptyList(),
                      mochilaDe: List<roidle.nucleo.EnMochila>? = null, build: roidle.nucleo.Build? = null,
                      reglas: ReglasDeVenta = reglasDeVenta, conPrecio: Boolean = true,
                      cocinero: roidle.nucleo.Culinaria.Cocinero? = null, guardadas: Set<Int> = emptySet(), paraEl: Set<Int> = emptySet()): Boolean =
        motivoParaGuardar(o, config, misiones, album, clases, mochilaDe, build, reglas, conPrecio, cocinero, guardadas, paraEl) == null

    /**
     * Por qué se guarda [o] en vez de venderlo en la tienda; null = se vende (v1.265: lo dice la mochila de cada uno; antes solo «guardar»).
     * (v1.203, Angel: «Hay demasiadas cosas que se guardan y solo eran las de refinamiento y la build seleccionada».) Se guarda:
     * - lo de su build elegida ([deLaBuild]): su equipo por fase (con las alternativas) y sus cartas, si se lo puede poner y no sobra
     *   ([roidle.nucleo.Sobrante]); antes, lo de cualquier build y, con la progresión de equipo, todo el equipo de su clase;
     * - el refino: con «Refino», el Oridecon, el Elunium y sus minerales; con la progresión, lo que gasta el plan de la forja;
     * - lo que usa su bot: las pociones y consumibles de su config, la munición de su arma y de las armas de su build, lo que gastan las
     *   habilidades de su build y de su config ([GASTAN]) y la comida del homúnculo (la línea del Alquimista);
     * - lo que es solo para clases trascendidas y le rendirá más que lo que lleva (v1.374; [roidle.nucleo.Sobrante.paraRenacer]);
     * - las cartas que le faltan a su álbum (el bot las registra) y lo que piden sus misiones aceptadas, hasta entregarlo;
     * - lo puesto, lo refinado o con cartas, lo de la cuenta y lo que el NPC no compra;
     * - y lo que se marque en «Reglas de venta» (por omisión, solo el refino).
     * Lo demás se vende. Antes se guardaba todo lo de «Curación», «Usable», «Consumible» y «Munición» (hierbas, carne, pergaminos,
     * Analgésico, comida de mascota: el juego no tiene mascotas), las gemas y frascos de todas las clases, las cartas y lo raro, y la
     * mochila de Stravline se veía entera en «guardar». Sin build elegida, el equipo, las gemas y la munición, como antes de la v1.203.
     * [clases]: su clase y las que le siguen en su build; [mochilaDe] y [build]: su mochila y su build elegida.
     */
    fun motivoParaGuardar(o: roidle.nucleo.EnMochila, config: JSONObject?, misiones: roidle.nucleo.ListaDeMisiones?, album: roidle.nucleo.AlbumDeCartas? = null,
                      clases: Collection<String> = emptyList(),
                      mochilaDe: List<roidle.nucleo.EnMochila>? = null, build: roidle.nucleo.Build? = null,
                      /** Las «Reglas de venta» con que se mira (v1.207: [paraElArmazem] mira sin ellas). */
                      reglas: ReglasDeVenta = reglasDeVenta,
                      /** false: también lo que el NPC no compra (v1.207, para [paraElArmazem]). */
                      conPrecio: Boolean = true,
                      /** Quien cocina: la Culinária guarda solo los ingredientes de lo que cocinaría (v1.211). */
                      cocinero: roidle.nucleo.Culinaria.Cocinero? = null,
                      /** Lo que guarda para sus mapas (v1.236; [guardadasPorMapa]): no se vende. */
                      guardadas: Set<Int> = emptySet(),
                      /** Las pociones de velocidad que toma (v1.341) y las cartas para su arma (v1.342; [Registro.paraEl]). */
                      paraEl: Set<Int> = emptySet(),
                      /** Ya renació (v1.374): solo cambia cómo se dice lo que guarda para su clase trascendida. */
                      renacido: Boolean = false): String? {
        val id = o.itemId
        val r = reglas
        // Las monedas de la Praça de Zeny solo sirven para vendérselas al NPC (y son del servidor: 9.003.000 y siguientes).
        if (id in roidle.nucleo.Praca.MONEDAS) return when { o.equipado -> "lo lleva puesto"; o.cantidad > 0 -> null; else -> "no le queda" }
        // Lo puesto, lo de la cuenta y lo refinado o con cartas (se perdería lo invertido) no se venden nunca; tampoco lo que el NPC no compra.
        if (o.equipado) return "lo lleva puesto"
        if (id >= 9_000_000) return "es de la cuenta"
        if (o.refino > 0) return "está refinado"
        if (o.cartas.any { it > 0 }) return "lleva cartas"
        // Lo que se pone en alguno de sus mapas (v1.236), mientras quepa en el peso.
        if (id in guardadas) return "se lo pone en alguno de sus mapas"
        val obj = datos.objeto(id) ?: return "no lo conozco"
        // Lo que es solo para clases trascendidas y le rendirá más que lo que lleva (v1.374): para cuando renazca y llegue a su nivel.
        if (obj.equipo?.soloTrascendidas == true && mochilaDe != null)
            roidle.nucleo.Sobrante.paraRenacer(o, mochilaDe, datos, build, clases)?.let {
                return if (renacido) "para cuando llegue al nivel ${obj.equipo?.nivelMinimo}" else "para cuando sea ${datos.clases[it]?.nombreEs ?: it}"
            }
        if (conPrecio && obj.ventaNpc <= 0) return "la tienda no lo compra"
        // Con runa Legendaria o 4 runas, el NPC no la compra (juego 1.2.7; v1.363): contarla como vendible mandaba a la tienda por nada. La que
        // no usa va al almacén ([paraElArmazem]).
        if (conPrecio && o.protegidaDelNpc) return "la tienda no la compra (runa Legendaria o 4 runas)"
        val esCarta = id in 4001..4999 || "carta" in sinAcentos(obj.tipo)
        val suBuild = build?.let { deLaBuild(it) }
        // ¿Se la puede poner, ahora o con la clase que sigue en su build? (v1.187) Lo que su build pide para otra clase (la de Aprendiz
        // al cambiar de clase) es peso muerto.
        val leSirve = roidle.nucleo.Sobrante.leSirve(obj.equipo, clases)
        // Lo que sobra con la progresión de equipo (v1.200): rinde igual o menos que lo puesto y su build no lo pide, o es otra copia de una
        // pieza puesta que no rinde más (se vende aunque su build la pida: ya la lleva puesta).
        val sobra = obj.equipo != null && Autopiloto.progresionEquipo && mochilaDe != null && r.venderEquipoSinBuild &&
            !(roidle.nucleo.Runas.buenas(o.runas) && leSirve) && roidle.nucleo.Sobrante.es(o, mochilaDe, datos, build, clases)
        // Lo de su build elegida (sin build, lo de cualquier build, como antes).
        if ((if (suBuild != null) id in suBuild.objetos else id in datos.objetosDeBuilds) && leSirve && !sobra) return if (suBuild != null) "es de su build" else "es de una build"
        // El refino.
        if ((Autopiloto.progresionEquipo && id in roidle.nucleo.PlanDeRefino.protegidos) || (r.guardarRefino && id in MATERIALES_REFINO)) return "para refinar"
        // Lo que usa su bot.
        val delBot = objetosDelBot(config)
        if (id in delBot) return "lo usa su bot"
        if (id in paraEl) return if (esCarta) "es para su arma" else "la toma para pegar más rápido"
        // La Culinária (v1.209): los kits y los libros de cocina, las comidas que come (las de los libros 1 a 6 de los atributos de su
        // build) y los ingredientes de lo que tiene completo para cocinar (con la reserva de lo que usa su bot, como la sesión). Desde
        // la v1.206 la app los conocía y las reglas los vendían.
        if (culinariaActiva && roidle.nucleo.Culinaria.guarda(id, mochilaDe.orEmpty(), datos.recetas, comeDeLaCulinaria(build), delBot, cocinero)) return "para la Cocina"
        if (if (suBuild != null) id in suBuild.gastan else id in CATALIZADORES) return "lo gastan sus habilidades"
        if (id in MUNICIONES && usaLaMunicion(id, mochilaDe, suBuild)) return "es su munición"
        // La comida del homúnculo, para la línea del Alquimista (si se le acaba, pierde intimidad hasta irse).
        if (id in COMIDA_HOMUNCULO && (clases.isEmpty() || clases.any { it in CLASES_CON_HOMUNCULO })) return "comida del homúnculo"
        // Una carta que el álbum de esa cuenta todavía no tiene vale más registrada (bono para siempre) que vendida; sin el álbum todavía
        // (no llegó), no se sabe cuáles faltan: no se vende ninguna. Con «Cartas», todas.
        if (esCarta) {
            if (r.guardarCartas) return "Reglas de venta: cartas"
            if (album == null || !album.disponible) return "todavía no llega su álbum"
            if (id !in album.registradas) return "falta en su álbum"
        }
        // Lo que pide una misión aceptada se guarda hasta entregarla (el servidor cuenta lo que hay en la mochila: al juntar el
        // número, el viaje siguiente lo vendía y volvía a cero); lo que sobra sí se vende ([cuantoVender]), para no llenar la
        // mochila de algo que un acompañante sin piloto no entrega. Las no aceptadas, solo con «Lo que piden misiones».
        val pedido = pedidoPorMisiones(id, misiones)
        if (pedido > 0 && o.cantidad <= pedido) return "la pide una misión"
        val equipo = obj.equipo
        if (equipo != null) {
            // «Equipo sin build» marcado (✓): se guarda todo el equipo.
            if (!r.venderEquipoSinBuild) return "Reglas de venta: equipo sin build"
            // Sin build elegida, como antes de la v1.203: las runas Raras o Legendarias que se puede poner (v1.185) y, con la progresión,
            // el equipo de su clase que no sobra (sin saber su clase, todo). Con build, el que no es de ella se vende (Angel); el que
            // rinde más que lo puesto se lo pone el bot al caer, antes de ir a la tienda.
            if (suBuild == null) {
                if (roidle.nucleo.Runas.buenas(o.runas) && leSirve) return "runas buenas y se lo puede poner"
                if (Autopiloto.progresionEquipo && (clases.isEmpty() || clases.any { c -> roidle.nucleo.DirectorDeEquipo.algunaVez(equipo, c) }) && !sobra) return "equipo de su clase"
            }
        }
        // Lo que se marque en «Reglas de venta».
        if (r.guardarParaMisiones && id in datos.paraMisiones) return "Reglas de venta: lo que piden misiones"
        if (r.guardarValiosos && !esCarta && equipo == null && obj.ventaNpc >= PRECIO_VALIOSO) return "Reglas de venta: materiales valiosos"
        // «Raros» no guarda equipo que no se puede poner (v1.187): casi todo el equipo que cae sale con menos del 1 % y esta regla
        // guardaba el de otras clases (con o sin runas) para siempre.
        if (r.guardarRaros && !esCarta && leSirve && !sobra && (datos.mejorProbabilidad(id) ?: 1.0) < 0.01) return "Reglas de venta: raros"
        return null
    }

    /**
     * ¿Usa esta munición? (v1.203) La de su arma puesta y la de las armas de su build (y la que gastan sus habilidades: shurikens, kunais).
     * Sin build ni arma conocida, toda, como antes.
     */
    private fun usaLaMunicion(id: Int, mochilaDe: List<roidle.nucleo.EnMochila>?, suBuild: DeLaBuild?): Boolean {
        if (suBuild != null && (id in suBuild.municion || id in suBuild.gastan)) return true
        val arma = mochilaDe?.firstOrNull { it.equipado && it.puesto and 2L != 0L }?.let { datos.objeto(it.itemId)?.equipo?.armaTipo }
        if (arma != null && roidle.nucleo.Municion.familia(arma)?.containsKey(id) == true) return true
        return suBuild == null && arma == null
    }

    /**
     * Los atributos cuyas comidas de la Culinária come y cocina (v1.209): los de la última fase de su build que llegan a la mitad del
     * más alto; sin build, null (todos). Lo mismo para la sesión ([Caza]) y para las reglas de venta.
     */
    fun comeDeLaCulinaria(build: roidle.nucleo.Build?): Set<String>? = roidle.nucleo.Culinaria.queUsa(build?.fases?.lastOrNull()?.objetivo)

    /** Sin ninguna de las «Reglas de venta» (ni el refino): lo que se guarda igual es lo que usa o necesita el personaje. */
    private val SIN_REGLAS = ReglasDeVenta(guardarRefino = false)

    /**
     * Cuántos de la pila [o] van al armazém de la Kafra (v1.207; 0 = se quedan en la mochila o se venden):
     * - el refino: en la mochila queda lo que dice [roidle.nucleo.RefinoDelArmazem] de cada material que usa la forja ([usa]: los puros;
     *   sus minerales brutos van con ellos) y lo que va a gastar si de la Kafra sigue a la forja ([quiere], v1.383); lo demás se guarda; lo que la
     *   forja no usa, entero;
     * - lo que se guarda solo por tus «Reglas de venta» (cartas que el álbum ya tiene, lo raro, lo valioso, lo de misiones no
     *   aceptadas, el equipo sin build) o porque el NPC no lo compra, menos lo que piden las misiones aceptadas.
     * Nunca lo que se vende, lo puesto, lo refinado o con cartas, lo de la cuenta, las monedas de la praça ni lo que usa o necesita el
     * personaje: lo de su build, lo que usa su bot, la munición, las cartas que le faltan al álbum.
     */
    fun paraElArmazem(o: roidle.nucleo.EnMochila, config: JSONObject?, misiones: roidle.nucleo.ListaDeMisiones?, album: roidle.nucleo.AlbumDeCartas?,
                      clases: Collection<String>, mochilaDe: List<roidle.nucleo.EnMochila>, build: roidle.nucleo.Build?, usa: Set<Int>,
                      cocinero: roidle.nucleo.Culinaria.Cocinero? = null, guardadas: Set<Int> = emptySet(), paraEl: Set<Int> = emptySet(),
                      quiere: Map<Int, Int> = emptyMap()): Int {
        val id = o.itemId
        if (o.equipado || o.cantidad <= 0 || id >= 9_000_000 || o.refino > 0 || o.cartas.any { it > 0 } || id in roidle.nucleo.Praca.MONEDAS) return 0
        datos.objeto(id) ?: return 0
        if (sePuedeVender(o, config, misiones, album, clases, mochilaDe, build, cocinero = cocinero, guardadas = guardadas, paraEl = paraEl)) return 0
        if (id in MATERIALES_REFINO || id in roidle.nucleo.PlanDeRefino.protegidos) return roidle.nucleo.RefinoDelArmazem.sobrante(o, mochilaDe, usa, datos, quiere)
        if (!sePuedeVender(o, config, misiones, album, clases, mochilaDe, build, SIN_REGLAS, conPrecio = false, cocinero = cocinero, guardadas = guardadas, paraEl = paraEl)) return 0
        return cuantoVender(o, misiones)
    }

    /** Lo de la principal que va al armazém (ver la de arriba); [mochilaDe]: su mochila (la de la sesión, ya en la Kafra). */
    fun paraElArmazem(o: roidle.nucleo.EnMochila, usa: Set<Int>, mochilaDe: List<roidle.nucleo.EnMochila> = mochila, quiere: Map<Int, Int> = emptyMap()): Int =
        paraElArmazem(o, config, misiones, albumPrincipal, clasesParaVenta(), mochilaDe, Autopiloto.build, usa, cocinero(parametro("Nivel base"), atributos),
            guardadasPorMapa(nombrePersonaje, mochilaDe, parametro("Peso máximo")), paraEl(nombrePersonaje), quiere)

    /** Cuánto pesa lo que iría al armazém de [mochila] con [cuanto] (de cada pila). */
    fun pesoParaElArmazem(mochila: List<roidle.nucleo.EnMochila>, cuanto: (roidle.nucleo.EnMochila) -> Int): Long =
        mochila.filter { !it.equipado }.sumOf { (datos.objeto(it.itemId)?.peso ?: 0).toLong() * cuanto(it).coerceAtLeast(0) }

    private fun sinAcentos(s: String) = roidle.nucleo.sinAcentos(s)

    /** Qué compraría ahora: poción de HP (por rendimiento) y, si hace falta, de SP. */
    fun comprasDePociones(tienda: roidle.nucleo.Tienda): List<roidle.nucleo.CompraDePociones.Compra> {
        val yo = luchador()
        val r = rendimientoActual()
        val curaActual = pocion().curaProm * (1 + (yo?.atributos?.vit ?: 1) * 0.02)
        val hpPorHora = (r?.pocionesHora ?: 0.0) * curaActual
        val danoPorSeg = r?.peleas?.maxOfOrNull { it.danoRecibido / maxOf(0.1, it.segundos) } ?: 0.0
        val nombre = { id: Int -> datos.objeto(id)?.nombre ?: "Objeto $id" }
        val hp = roidle.nucleo.CompraDePociones.hp(tienda, yo?.hpMax ?: (parametro("HP máximo")?.toInt() ?: 100), yo?.atributos?.vit ?: 1, hpPorHora, danoPorSeg, yo?.curaPocionPct ?: 0, nombre)
        return listOfNotNull(hp, compraDeSp(null, tienda, r?.estrategia, hp))
    }

    /** La tienda de munición para [armaTipo]: la de la plaza de Prontera (al aire libre) si la vende ([roidle.nucleo.Municion.tienda]). */
    fun tiendaDeMunicion(armaTipo: String): roidle.nucleo.Tienda? = roidle.nucleo.Municion.tienda(armaTipo, datos)

    /** La tienda del mandado: la de la plaza de Prontera, que vende pociones de HP y SP. */
    fun tiendaDelMandado(): roidle.nucleo.Tienda? = tiendaDePociones(501) ?: datos.tiendas.firstOrNull { t -> t.items.keys.any { it in roidle.nucleo.Pociones.CURA } }

    /** El mandado: vender lo que se puede, reponer pociones (HP por rendimiento, SP si hace falta) y volver al mapa. */
    /**
     * [extra]: además, comprar una pieza de equipo en su tienda (tienda, objeto, dónde va) y ponérsela;
     * [gastoExtra]: su precio, que se suma al tope de gasto.
     */
    /** [volverA]: el mapa (con su canal, «mapa@c2») al que vuelve a cazar; null = el mapa actual. */
    fun planDeTienda(extra: Triple<roidle.nucleo.Tienda, Int, Int>? = null, gastoExtra: Long = 0, volverA: String? = null): roidle.nucleo.MandadoDeTienda? {
        val tienda = extra?.first ?: tiendaDelMandado() ?: return null
        // Si el viaje es por SP (y de HP le quedan), primero las de SP: con poco lugar, las de HP se lo llevaban todo. Quien ataca, siempre (v1.380):
        // las suyas ya van con su parte del zeny y del peso, y lo demás queda para las de HP.
        val spPrimero = !DeSp(null).apoya || (pocionesQuedan().second >= 8 && necesitaSp(null))
        val compras = comprasDePociones(tienda).sortedBy { if (spPrimero && it.id in roidle.nucleo.Pociones.SP) 0 else 1 }
        compras.forEach { anotar("Tienda: compraré hasta ${it.cantidad} — ${it.razon}.") }
        if (compras.any { it.id in roidle.nucleo.Pociones.SP }) anotarComproSp(nombrePersonaje)
        // El bot solo toma lo que tiene en su config: se agrega lo que se compra.
        var c = config
        compras.forEach { cp ->
            val cual = if (cp.id in roidle.nucleo.Pociones.SP) "pocoesSp" else "pocoesHp"
            // Si en la tienda se cambia por otra poción, el bot también debe usarla: van todas las que vende la tienda, la elegida primero.
            val mismas = tienda.items.keys.filter { if (cual == "pocoesSp") it in roidle.nucleo.Pociones.SP else it in roidle.nucleo.Pociones.CURA }
            c = c?.let { cfg -> val (act, um) = roidle.nucleo.EditarConfig.pocionesDe(cfg, cual); roidle.nucleo.EditarConfig.pociones(cfg, cual, (listOf(cp.id) + act + mismas).distinct(), um) }
        }
        val zeny = parametro("Zeny") ?: 0
        val peso = parametro("Peso"); val pesoMax = parametro("Peso máximo")
        // Con una pieza de equipo en el mismo viaje, el 68 % de siempre; solo pociones, también una tanda mínima hasta el 75 %.
        val libre = if (extra != null) { if (peso != null && pesoMax != null && pesoMax > 0) pesoMax * 68 / 100 - peso else Long.MAX_VALUE }
            else libreParaPociones(peso, pesoMax, compras.firstOrNull()?.id)
        // Con su canal: al volver sin él, el viaje elegía el canal más vacío y podía separarlo del grupo.
        val mapa = (volverA?.takeIf { it.isNotBlank() } ?: mapaActual).ifBlank { null }?.takeIf { it.substringBefore('@') != tienda.mapa }
        // Con lo que vende primero en el mismo viaje (antes, con 200 z vendía 20.000 y gastaba 500: 2 pociones de 30).
        val dinero = zeny + valorVendible(mochila, { cuantoVender(it, misiones) }) { sePuedeVender(it) }
        val pocionesTope = if (extra == null) maxOf(500L, dinero / 2) else maxOf(0L, minOf(zeny / 2, zeny - Autopiloto.reserva - gastoExtra))
        // Las de velocidad (v1.341).
        val rapida = compraDeVelocidad(nombrePersonaje, tienda, zeny, mochila, gastoExtra)
        rapida?.let { anotar("Tienda: llevaré ${it.second} × ${datos.objeto(it.first)?.nombre} para pegar más rápido: ${velocidadDe(nombrePersonaje)?.texto}.") }
        val lista = (if (extra != null) listOf(extra.second to 1) else emptyList()) + conLaRapida(rapida, compras.map { it.id to it.cantidad }, libre)
        return roidle.nucleo.MandadoDeTienda(tienda, { sePuedeVender(it) }, lista, pocionesTope + gastoExtra, mapa, c,
            { id -> datos.objeto(id)?.peso ?: 0 }, libre,
            elegirHp = { real -> comprasDePociones(real).firstOrNull { it.id in roidle.nucleo.Pociones.CURA } },
            nombreDe = { id -> datos.objeto(id)?.nombre ?: "objeto $id" },
            equipar = extra?.let { listOf(it.second to it.third) } ?: emptyList(),
            alNoPoderPonerse = { id -> Autopiloto.descartadas = Autopiloto.descartadas + id; alGuardarAutopiloto?.invoke() },
            reservaZeny = if (extra != null) roidle.nucleo.DirectorDeEquipo.reservaReal(zeny,Autopiloto.reserva) else roidle.nucleo.DirectorDeEquipo.reservaOperativa(zeny),
            preciosMaximos = extra?.let { mapOf(it.second to gastoExtra.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()) }.orEmpty(),
            cuantoVender = { cuantoVender(it, misiones) },
            // v1.220: si el peso aprieta, completa con Pociones Compactas sin tocar la reserva del equipo y del refino.
            reservaCompactas = roidle.nucleo.DirectorDeEquipo.reservaReal(zeny, Autopiloto.reserva))
    }

    /** Una tanda útil de pociones: 8 de [pocion], en peso (×10). */
    private fun tandaMinima(pocion: Int?): Long = 8L * ((pocion?.let { datos.objeto(it)?.peso } ?: 0).toLong().takeIf { it > 0 } ?: 70L)

    /**
     * El peso libre para comprar pociones: hasta el 68 % (por debajo del 70 % que vuelve a mandar a vender), y si con eso no
     * entra ni una tanda útil (la mochila al 69 % de lo que guardas), esa tanda hasta el 75 %. Antes con el 68 % solo no compraba
     * nada y el viaje se repetía cada 10 min. Más alto no: con el botín que junta hasta el siguiente viaje (10 % vendible)
     * podría pasar del 90 %, donde ya no ataca.
     */
    fun libreParaPociones(peso: Long?, pesoMax: Long?, pocion: Int?): Long {
        if (peso == null || pesoMax == null || pesoMax <= 0) return Long.MAX_VALUE
        return maxOf(pesoMax * 68 / 100 - peso, minOf(tandaMinima(pocion), pesoMax * 75 / 100 - peso))
    }

    /**
     * El peso que le queda para pociones al salir de la tienda (v1.248, para [roidle.nucleo.PlanDeFarmeo.Integrante.pesoLibre]): hasta el 68 %
     * de [pesoMax], como compra la tienda ([libreParaPociones]), después de vender lo que [vender] deja y sin contar las pociones de HP que ya
     * lleva (se compran hasta completar la tanda). null si no se sabe su peso.
     */
    fun pesoParaPociones(peso: Long?, pesoMax: Long?, mochila: List<roidle.nucleo.EnMochila>, cuanto: (roidle.nucleo.EnMochila) -> Int,
                         vender: (roidle.nucleo.EnMochila) -> Boolean): Long? {
        if (peso == null || pesoMax == null || pesoMax <= 0) return null
        val pociones = mochila.filter { !it.equipado && it.itemId in roidle.nucleo.Pociones.CURA }.sumOf { (datos.objeto(it.itemId)?.peso ?: 0).toLong() * it.cantidad }
        val vendible = pesoVendible(mochila, cuanto) { it.itemId !in roidle.nucleo.Pociones.CURA && vender(it) }
        return maxOf(0L, pesoMax * 68 / 100 - (peso - pociones - vendible))
    }

    /**
     * ¿Cabe una tanda útil de pociones (8 de [pocion], hasta el 75 %) después de vender lo vendible? Si no, no se va a la tienda
     * por pociones: volvería sin nada y lo repetía cada 10 min.
     */
    fun cabenPociones(peso: Long?, pesoMax: Long?, vendible: Long, pocion: Int): Boolean {
        if (peso == null || pesoMax == null || pesoMax <= 0) return true
        return pesoMax * 75 / 100 - peso + vendible >= tandaMinima(pocion)
    }

    /**
     * El mandado del acompañante: en la misma tienda que la principal, vende lo suyo con las mismas
     * reglas y compra pociones para su HP, su daño recibido y sus habilidades. No vuelve solo: lo lleva
     * el grupo al mapa del líder.
     */
    fun planDeTiendaAcompanante(acomp: Acompanante, tienda: roidle.nucleo.Tienda?, volverA: String? = null): roidle.nucleo.MandadoDeTienda? {
        val t = tienda ?: tiendaDelMandado() ?: return null
        val yo = acomp.luchador(datos) ?: return null
        val cfgA = acomp.config
        val evitar = cfgA?.let { roidle.nucleo.EditarConfig.evitadosDe(it).toSet() } ?: emptySet()
        val pocA = roidle.nucleo.Pociones.de(cfgA?.let { roidle.nucleo.EditarConfig.pocionesDe(it, "pocoesHp").first } ?: emptyList(), datos)
        // Con las habilidades que su bot usa (las configuradas), no todas las aprendidas: si no, la estrategia de SP era otra.
        val configuradas = roidle.nucleo.LecturaCombate.ataques(cfgA)
        val r = acomp.mapa.ifBlank { null }?.let { roidle.nucleo.MotorDeCaza.rendimiento(it, yo, datos, catalogo, evitar, pocA, calibracion, null,
            acomp.habilidades(datos).filter { h -> h.id in configuradas }, acomp.spMax()) }
        val cura = pocA.curaProm * yo.multPocion
        val nombre = { id: Int -> datos.objeto(id)?.nombre ?: "Objeto $id" }
        // El mismo daño por segundo en el plan y al elegir en la tienda (con 0 en la tienda compraba una más chica).
        val danoPorSeg = r?.peleas?.maxOfOrNull { it.danoRecibido / maxOf(0.1, it.segundos) } ?: 0.0
        val hp = roidle.nucleo.CompraDePociones.hp(t, yo.hpMax, yo.atributos.vit, (r?.pocionesHora ?: 0.0) * cura, danoPorSeg, yo.curaPocionPct, nombre)
        val sp = compraDeSp(acomp, t, r?.estrategia, hp)
        // Si el viaje es por SP (y de HP le quedan), primero las de SP (con poco lugar, las de HP se lo llevaban todo). Quien ataca, siempre (v1.380).
        val hpQuedan = acomp.mochila.filter { it.itemId in roidle.nucleo.Pociones.CURA }.sumOf { it.cantidad }
        val spPrimero = !DeSp(acomp).apoya || (hpQuedan >= 8 && necesitaSp(acomp))
        val compras = listOfNotNull(hp, sp).sortedBy { if (spPrimero && it.id in roidle.nucleo.Pociones.SP) 0 else 1 }
        if (sp != null) { anotar("[${acomp.quien()}] Tienda: comprará hasta ${sp.cantidad} — ${sp.razon}."); anotarComproSp(acomp.nombre) }
        var c = cfgA
        compras.forEach { cp ->
            val cual = if (cp.id in roidle.nucleo.Pociones.SP) "pocoesSp" else "pocoesHp"
            val mismas = t.items.keys.filter { if (cual == "pocoesSp") it in roidle.nucleo.Pociones.SP else it in roidle.nucleo.Pociones.CURA }
            c = c?.let { cfg -> val (act, um) = roidle.nucleo.EditarConfig.pocionesDe(cfg, cual); roidle.nucleo.EditarConfig.pociones(cfg, cual, (listOf(cp.id) + act + mismas).distinct(), um) }
        }
        val zeny = acomp.parametro("Zeny") ?: 0
        val peso = acomp.parametro("Peso"); val pesoMax = acomp.parametro("Peso máximo")
        val libre = libreParaPociones(peso, pesoMax, compras.firstOrNull()?.id)
        val dinero = zeny + valorVendible(acomp.mochila, { cuantoVender(it, acomp.misiones) }) { acomp.sePuedeVender(it) }
        val rapida = compraDeVelocidad(acomp.nombre, t, zeny, acomp.mochila)
        rapida?.let { anotar("[${acomp.quien()}] Tienda: llevará ${it.second} × ${nombre(it.first)} para pegar más rápido: ${velocidadDe(acomp.nombre)?.texto}.") }
        return roidle.nucleo.MandadoDeTienda(t, { acomp.sePuedeVender(it) }, conLaRapida(rapida, compras.map { it.id to it.cantidad }, libre), maxOf(500L, dinero / 2), volverA, c,
            { id -> datos.objeto(id)?.peso ?: 0 }, libre,
            elegirHp = { real -> roidle.nucleo.CompraDePociones.hp(real, yo.hpMax, yo.atributos.vit, (r?.pocionesHora ?: 0.0) * cura, danoPorSeg, yo.curaPocionPct, nombre) },
            nombreDe = nombre, reservaZeny = roidle.nucleo.DirectorDeEquipo.reservaOperativa(zeny),
            cuantoVender = { cuantoVender(it, acomp.misiones) },
            reservaCompactas = roidle.nucleo.DirectorDeEquipo.reservaReal(zeny, Autopiloto.reserva))
    }

    /** La poción que el mandado repone y cuántas quedan en la mochila. */
    fun pocionesQuedan(): Pair<Int, Int> {
        val hp = config?.let { roidle.nucleo.EditarConfig.pocionesDe(it, "pocoesHp").first }.orEmpty()
        val ids = hp.filter { it < 9_000_000 }.ifEmpty { listOf(501) }
        // Las de la cuenta (Roja 9000120, Blanca 9000112) también cuentan: el bot las bebe y no se compran.
        val cuentan = (hp + ids).toSet()
        return ids.first() to mochila.filter { it.itemId in cuentan }.sumOf { it.cantidad }
    }

    /** La poción de HP que usa el bot (la primera de su config que se conozca). */
    fun pocion(): roidle.nucleo.Pocion =
        roidle.nucleo.Pociones.de(config?.let { roidle.nucleo.EditarConfig.pocionesDe(it, "pocoesHp").first } ?: emptyList(), datos)

    /**
     * En el grupo del juego con alguien más en línea (sea o no de tus acompañantes, esté donde esté) no se mide el ritmo de cazar
     * solo ([medir]); el autopiloto lo usa para no proponer probar mapas que así nunca se medirían.
     */
    fun sinMedidaSolo(): Boolean = grupo?.let { g -> g.enGrupo && g.miembros.count { it.online } > 1 } == true

    /** Mide abates reales en el mapa actual (con el bot encendido) y ajusta la calibración cada 5 min. */
    private var horasGrupoMapa = ""
    private var horasGrupoDesde = 0L

    private fun medir() {
        val ab = abatesPropiosHistorial
        val mapa = mapaActual
        val ahora = System.currentTimeMillis()
        if (paso != Paso.CAZANDO || bot?.ligado != true || tiendaEnCurso || mapa.isBlank()) { medidaMapa = null; horasGrupoMapa = ""; return }
        // En grupo no se mide: los demás también matan (menos abates tuyos) y la EXP se reparte; compararlo con el
        // cálculo de cazar solo enseñaría al motor que el mapa es peor (o mejor) de lo que es.
        val enGrupo = sinMedidaSolo()
        if (enGrupo) {
            if (medidaMapa != null) ritmoReal = "En grupo no se mide el ritmo (los demás también matan y la EXP se reparte)."
            medidaMapa = null
            // Las horas cazando sí cuentan (para que una muerte en grupo se olvide con el tiempo, como cazando solo).
            if (horasGrupoMapa != mapa) { horasGrupoMapa = mapa; horasGrupoDesde = ahora }
            else if (ahora - horasGrupoDesde >= 300_000) {
                Autopiloto.memoria.horasCazando(mapa, (ahora - horasGrupoDesde) / 60_000.0)
                horasGrupoDesde = ahora
                Autopiloto.alGuardarMemoria?.invoke()
            }
            return
        }
        horasGrupoMapa = ""
        val firma = roidle.nucleo.TelemetriaCombate.clave(nombrePersonaje, mapa, parametros["Nivel base"], Autopiloto.build?.id, config, skills, mochila)
        if (firmaMedida != firma || medidaMapa != mapa || ab < medidaAbates) { firmaMedida = firma; abatesHoraReal = null; abatesHoraCalculado = null; medidaMapa = mapa; medidaAbates = ab; medidaDesde = ahora; reiniciarVentana(); return }
        val abates = ab - medidaAbates
        val seg = (ahora - medidaDesde) / 1000.0
        if (seg < 300 || abates < 15) return
        val real = seg / abates
        val evitar = config?.let { roidle.nucleo.EditarConfig.evitadosDe(it).toSet() } ?: emptySet()
        // Contra el cálculo puro (sin lo aprendido ni viajes): así cada medida corrige sin realimentarse.
        val r = luchador()?.let { roidle.nucleo.MotorDeCaza.rendimiento(mapa, it, datos, catalogo, evitar, pocion(), calibracion, null, habilidadesConfiguradas(), spMax(), corregir = false) }
        abatesHoraReal = 3600 / real
        abatesHoraCalculado = r?.abatesHora
        ritmoReal = "En ${datos.mapas[mapa]?.nombre ?: mapa}: ${"%,.0f".format(3600 / real)} monstruos/h de verdad" +
            (r?.let { " (el cálculo decía ${"%,.0f".format(it.abatesHora)})" } ?: "")
        if (r != null) {
            // v1.243: en la Guarida, con otros en el canal y matando bastante menos de lo que podrías solo, lo que faltó se lo llevaron
            // los demás: la medida va al reparto de ese mapa ([roidle.nucleo.MemoriaDeMapas.medirReparto]) y no al ritmo del mapa ni a la
            // calibración, que son de lo que tardas en matar (antes los torcía).
            val reparto = if (r.ofertaSolo > 0 && r.otrosEnElCanal > 0)
                Autopiloto.medirReparto(mapa, 3600 / real, r.abatesSinEspera, r.ofertaSolo, r.otrosEnElCanal, seg / 60.0) else null
            // Para la memoria por mapa: abates reales contra los calculados sin calibrar.
            if (reparto == null) Autopiloto.medir(mapa, 3600 / real, r.abatesHora * calibracion, seg / 60.0)
            else anotar("Guarida: ${"%,.0f".format(3600 / real)} monstruos/h de los ${"%,.0f".format(r.ofertaSolo)} que vuelven, con " +
                "${r.otrosEnElCanal} más en el canal: cada uno se llevó ~${"%.0f".format(reparto * 100)}% de lo que tú.")
            // EXP y botín por abate, y pociones por hora, reales contra el cálculo.
            val mem = Autopiloto.memoria
            val porAbateCalc = { v: Double -> if (r.abatesHora > 0) v / r.abatesHora else 0.0 }
            if (expVentana > 0 && porAbateCalc(r.expHora) > 0) mem.medirExtra(mapa, roidle.nucleo.MemoriaDeMapas.Medida.EXP, expVentana / abates, porAbateCalc(r.expHora))
            if (porAbateCalc(r.zenyBrutoHora) > 0) mem.medirExtra(mapa, roidle.nucleo.MemoriaDeMapas.Medida.BOTIN, (botinVentana + zenyDirectoVentana) / abates, porAbateCalc(r.zenyBrutoHora))
            mem.medirExtra(mapa, roidle.nucleo.MemoriaDeMapas.Medida.POCIONES, pocionesVentana / (seg / 3600) + 0.5, r.pocionesHora + 0.5)
            anotar("Motor: en 5 min, real contra cálculo — EXP/monstruo %.0f/%.0f, botín/monstruo %.0f/%.0f z, pociones/h %.1f/%.1f.".format(
                expVentana / abates, porAbateCalc(r.expHora), (botinVentana + zenyDirectoVentana) / abates, porAbateCalc(r.zenyBrutoHora), pocionesVentana / (seg / 3600), r.pocionesHora))
            Autopiloto.alGuardarMemoria?.invoke()
            if (reparto == null) {
                calibracion = roidle.nucleo.MotorDeCaza.calibrar(calibracion, real, r.segPorAbate)
                alCalibrar?.invoke(calibracion)
                anotar("Motor: ${"%.1f".format(real)} s por monstruo medidos contra ${"%.1f".format(r.segPorAbate)} calculados; calibración ${"%.2f".format(calibracion)}.")
            }
        }
        medidaAbates = ab; medidaDesde = ahora; reiniciarVentana()
    }

    private val lineas = ArrayDeque<String>()
    private val hora = SimpleDateFormat("HH:mm:ss", Locale.US)
    private var oyente: (() -> Unit)? = null
    /** Se pone desde el hilo del servicio y se suelta en el principal (v1.202: visible entre los dos). */
    @Volatile private var avisoPendiente = false

    fun escuchar(o: (() -> Unit)?) { oyente = o }

    @Synchronized
    fun anotar(texto: String) {
        lineas.addLast(hora.format(Date()) + "  " + texto)
        while (lineas.size > MAX_LINEAS) lineas.removeFirst()
        automatismoDe(texto)?.let { (clave, quien, t) -> ultimas[clave] = Ultima(System.currentTimeMillis(), quien ?: nombrePersonaje, t) }
        avisar()
    }

    /** Lo último que hizo un interruptor de Ajustes › Lo que hace solo (v1.258): cuándo, quién y la línea sin su prefijo. */
    class Ultima(val en: Long, val quien: String, val texto: String)

    /**
     * Lo último de cada interruptor (por su clave), aparte de las 400 líneas del registro: con 4 personajes cazando, esas se van en
     * menos de una hora y un interruptor que actúa cada tanto (la Torre, una vez por día) parecía no haber hecho nada.
     */
    private val ultimas = java.util.concurrent.ConcurrentHashMap<String, Ultima>()
    fun ultimaDe(clave: String): Ultima? = ultimas[clave]
    fun olvidarUltimas() = ultimas.clear()

    /**
     * De qué interruptor es una línea del registro (v1.258) y de quién: «[Bruma] Culinária: como …» es de Bruma (la línea de un
     * acompañante lleva su nombre delante), «Compra [Bruma]: …» también (lo lleva detrás del prefijo); sin nombre, de la principal
     * (null). Devuelve la clave, quién y el texto sin el prefijo; null si no es de ninguno.
     */
    fun automatismoDe(linea: String): Triple<String, String?, String>? {
        var quien: String? = null
        var t = linea
        if (t.startsWith("[")) {
            val f = t.indexOf("] ")
            if (f > 1) { quien = t.substring(1, f); t = t.substring(f + 2) }
        }
        // «Compra [Bruma]: voy a comprar …»: el nombre entre corchetes después del prefijo.
        fun conNombre(prefijo: String, clave: String): Triple<String, String?, String>? {
            if (!t.startsWith("$prefijo [")) return null
            val f = t.indexOf("]: ", prefijo.length + 2)
            if (f < 0) return null
            return Triple(clave, t.substring(prefijo.length + 2, f), t.substring(f + 3))
        }
        fun sin(prefijo: String, clave: String): Triple<String, String?, String>? =
            if (t.startsWith(prefijo)) Triple(clave, quien, t.substring(prefijo.length).trimStart()) else null
        // Los comienzos con el nombre del juego en español (v1.252): «Almacén», «Cocina», «Plaza de …», «Torre sin Fin».
        return (conNombre("Almacén", "armazem") ?: sin("Almacén:", "armazem")
            ?: sin("Cocina:", "culinaria")
            // Las pociones de velocidad (v1.341): «Velocidad: Poción Berserk puesta (…).».
            ?: sin("Velocidad:", "velocidad")
            // El Peco Peco (v1.279): «Peco Peco: me subo (…).».
            ?: sin("Peco Peco:", "montura")
            ?: sin("Álbum de Cartas:", "album")
            ?: sin("Codex:", "codex")
            // La plaza va con su nombre («Plaza de EXP: adentro …»): son dos (o tres) y la línea sola no dice cuál.
            ?: (if (t.startsWith("Plaza de ")) Triple("pracas", quien, t) else null)
            // La Moneda de MVP (v1.335): «Sala de MVP: elijo a …».
            ?: sin("Sala de MVP:", "monedas")
            ?: sin("Torre sin Fin:", "torre") ?: sin("Torre:", "torre")
            // Lo que el piloto toma solo (v1.275): «Misiones solas: el contrato «…» va al piloto de misiones.».
            ?: sin("Misiones solas:", "misiones")
            ?: sin("Pase:", "pase")
            ?: sin("Cartas: farmeo", "cartas")?.let { Triple(it.first, it.second, "Farmeo " + it.third) }
            // Las de su build (v1.384): «[Ana] Cartas: de su build, ya puede llevar …», «Cartas: de su build, todavía no: …».
            ?: sin("Cartas: de su build", "cartas")?.let { Triple(it.first, it.second, "De su build" + it.third) }
            // Quien juega por su cuenta (v1.274): «[Ana] Cartas: busca Carta Poring de Poring en …», «[Ana] Cartas: dejo Poring: ya tiene …».
            ?: sin("Cartas: busca", "cartas")?.let { Triple(it.first, it.second, "Busca " + it.third) }
            ?: sin("Cartas: dejo", "cartas")?.let { Triple(it.first, it.second, "Dejo " + it.third) }
            // Las cartas esperan a las misiones (v1.277): «Cartas: espero: las misiones van antes …».
            ?: sin("Cartas: espero", "cartas")?.let { Triple(it.first, it.second, "Espero" + it.third) }
            ?: conNombre("Compra", "equipo") ?: conNombre("Forja", "equipo") ?: conNombre("Progresión", "equipo")
            // Cómo le fue en la forja (v1.383): «Forja: purifiqué e hice 7 intentos en 3 piezas (5 logrados) en un solo viaje; …».
            ?: sin("Forja:", "equipo")
            ?: sin("Cartas: encaj", "equipo")?.let { Triple(it.first, it.second, "Encaj" + it.third) }
            // La carta del arma, elegida con el motor (v1.342): «[Ana] Cartas: para su Alabarda [1], …».
            ?: sin("Cartas: para su", "equipo")?.let { Triple(it.first, it.second, "Para su " + it.third) }
            ?: sin("Cartas: no encaj", "equipo")?.let { Triple(it.first, it.second, "No encaj" + it.third) }
            ?: sin("Autopiloto: compro", "equipo")?.let { Triple(it.first, it.second, "Compro " + it.third) }
            ?: sin("Equipo:", "farmeo"))
            ?.let { (c, q, x) -> Triple(c, q, x.replaceFirstChar { it.uppercase() }) }
            ?.takeIf { it.third.isNotBlank() }
    }

    @Synchronized
    fun aplicar(e: Evento) {
        if (e is Evento.Json && e.tipo == roidle.nucleo.CombateObservado.TIPO) {
            combateObservado = runCatching { JSONObject(e.texto) }.getOrNull()
            return
        }
        when (e) {
            is Evento.Linea -> { anotar(e.texto); return }
            is Evento.CambioDePaso -> {
                paso = e.paso
                if (e.paso != Paso.CAZANDO) { medidaMapa = null; telemetria.limpiar(); historial.interrumpir("principal"); historial.interrumpir("grupo") }
                if (e.paso == Paso.CAZANDO && conectadoDesde == 0L) conectadoDesde = System.currentTimeMillis()
                anotar("Paso: ${e.paso.texto}")
                return
            }
            is Evento.Ficha -> with(e.personaje) {
                this@Registro.clase = clase
                this@Registro.nombrePersonaje = nombre
                ficha = "$nombre · nivel $nivelBase/$nivelClase\nFUE $str · AGI $agi · VIT $vit · INT $int · DES $dex · SUE $luk"
            }
            is Evento.Parametro -> {
                medirParametro(e.nombre, e.valor)
                parametros[e.nombre] = e.valor
                if (e.nombre == "Peso" || e.nombre == "Peso máximo") actualizarViajes()
                if (e.nombre == "Nivel base" && nivelInicial == null) nivelInicial = e.valor
                if (e.nombre == "Zeny" && zenyInicial == null) zenyInicial = e.valor
            }
            is Evento.Abate -> {
                abatesSesion = maxOf(abatesSesion ?: 0, e.total)
                if (!e.compartido) abatesPropiosHistorial++
            }
            is Evento.Json -> { anotar("${e.tipo}: ${e.texto.length} caracteres"); return }
            is Evento.Detenida -> { motivoDeParada = e.motivo; anotar("Detenida: ${e.motivo}"); return }
            // Lo que el juego dijo de la cuenta (v1.267): lo anota y lo avisa la caza (`Caza`; en el celular, en Ajustes › Seguridad), con quién es.
            is Evento.AlertaDeCuenta -> return
            // La guarda la caza (v1.385: a quién sacó del grupo), y el registro ya lo dijo.
            is Evento.SacadoDelGrupo -> return
            is Evento.Album -> { if (albumTexto != e.resumen) { albumTexto = e.resumen; anotar(e.resumen) }; return }
            is Evento.MapaActual -> {
                if (mapaActual != e.mapa) { medidaMapa = null; historial.interrumpir("principal"); historial.interrumpir("grupo") }
                mapaActual = e.mapa
            }
            is Evento.Canal -> Autopiloto.alCanal(e.mapa, e.jugadores, e.total, e.masGente)
            is Evento.Muerte -> {
                muertesSesion++; Autopiloto.murio(e.mapa)
                // Si ignoraba agresivos de ese mapa, ahí se cuida de más (v1.271).
                Autopiloto.murioIgnorando(Autopiloto.nombrePrincipal().ifBlank { "principal" }, e.mapa, config)
            }
            is Evento.Grupo -> grupo = e.estado
            is Evento.Estados -> estados = e.activos
            is Evento.Codex -> return // lo procesa la caza (`Caza`: lo usa en los cálculos y lo guarda)
            is Evento.Pase -> pase = e.estado
            is Evento.Cupon -> cupones[ficha.substringBefore(" · ").ifBlank { "Tu cuenta" }] = (if (e.ok) "✓ " else "✕ ") + e.texto
            is Evento.CatalogoListo -> catalogo = tr.catalogo(e.catalogo)
            // Para medir contra el cálculo: solo lo que se vende (igual que el zeny por hora).
            is Evento.Recogido -> {
                botin.agregar(e.itemId, e.cantidad); if (seVendeId(e.itemId)) botinVentana += (datos.objeto(e.itemId)?.ventaNpc ?: 0) * e.cantidad.toDouble()
                if (paso == Paso.CAZANDO) anotarPieza(e.itemId, e.runas, nombrePersonaje, clase, mapaActual)
                // Lo que vale la pena mirar, aparte del registro (v1.369).
                anotarHallazgo(e.itemId, e.cantidad, e.runas, nombrePersonaje, mapaActual) { o, conPrecio -> motivoParaGuardar(o, conPrecio) }
            }
            is Evento.Mochila -> { mochila = e.objetos; medirPociones(e.objetos) }
            is Evento.Historia -> { historia = historiaEs(e.historia); escena = escenaEs(e.escena) }
            is Evento.Puntos -> { atributos = e.atributos; puntosAtributo = e.puntosAtributo; puntosHabilidad = e.puntosHabilidad }
            is Evento.MisionRechazada -> Unit
            // Solo la sesión de «Crear personaje» (v1.256), que no pasa por aquí.
            is Evento.Creacion, is Evento.Creando -> Unit
            // Los de la cuenta (v1.377): los guarda la caza con ella (`Caza.anotarQuienEs`).
            is Evento.Personajes -> Unit
            is Evento.Misiones -> {
                if (e.nuevas) misionesNuevasCrudo = e.texto
                else roidle.nucleo.LectorDeMisiones.leer(e.texto)?.let { misiones = tr.misiones(it); misionesCrudo = e.texto }
                    ?: run { if (misionesCrudo.isEmpty()) misionesCrudo = e.texto }
            }
            is Evento.Bot -> {
                val b = tr.bot(e.estado)
                bot = if (b.tipo == "status") (bot?.let { it.copy(ligado = b.ligado ?: it.ligado, estado = b.estado, objetivo = b.objetivo, situacion = b.situacion ?: it.situacion, mapaNombre = b.mapaNombre ?: it.mapaNombre, patadas = b.patadas ?: it.patadas,
                    siguiendoA = b.siguiendoA, elegidoFuera = b.elegidoFuera) } ?: b) else b
                b.eligeAQuienSeguir?.let { eligeAQuienSeguir = it }
                b.config?.let {
                    config = it
                    if (configOriginal == null) configOriginal = it
                    versionConfig++
                }
                b.pociones?.let { pociones = it }
                b.skills?.let { skills = it }
                b.monstruos?.let { monstruos = it }
                b.grupo?.let { grupoDelBot = it }
                b.limites?.let { limitesDelBot = it }
                b.asaVip?.let { asaVip = it }
                b.faltas?.let { nuevas ->
                    if (nuevas != faltas) {
                        faltas = nuevas
                        if (nuevas.isNotEmpty()) anotar("El bot avisa: " + textoFaltas(nuevas, skills).joinToString("; ") + ".")
                    }
                }
                if (b.avisos.isNotEmpty()) anotar("El bot guardó la config con avisos: " + b.avisos.joinToString(" · ") { tr.texto(it) })
                b.abatesSesion?.let { abatesSesion = maxOf(abatesSesion ?: 0, it) }
                medir()
            }
        }
        val clave = if (paso == Paso.CAZANDO && bot?.ligado == true && mapaActual.isNotBlank()) roidle.nucleo.TelemetriaCombate.clave(nombrePersonaje, mapaActual, parametros["Nivel base"], Autopiloto.build?.id, config, skills, mochila) else null
        telemetria.observar(clave, roidle.caza.Plataforma.ahora(), parametros["HP"], parametros["SP"], estados.keys, e)
        avisar()
    }

    @Synchronized
    fun nuevaSesion() {
        parametros.clear()
        combateObservado = null
        telemetria.limpiar(); historial.interrumpirTodo(); firmaMedida = null; medidaMapa = null
        abatesHoraReal = null; abatesHoraCalculado = null
        nivelInicial = null; zenyInicial = null; expGanada = 0.0
        pilotoTexto = ""; pilotoMision = null
        conectadoDesde = 0; abatesSesion = null; abatesPropiosHistorial = 0
        motivoDeParada = ""; bot = null; mapaActual = ""; estados = emptyMap()
        botin.vaciar()
        mochila = emptyList()
        ultimaExp = null; ultimoZeny = null; ultimasPociones = null; reiniciarVentana()
    }

    @Synchronized fun parametro(n: String): Long? = parametros[n]

    @Synchronized
    fun resumenSesion(): String {
        val partes = ArrayList<String>()
        if (conectadoDesde > 0) {
            val min = (System.currentTimeMillis() - conectadoDesde) / 60000
            partes += if (min < 60) "$min min conectada" else "${min / 60} h ${min % 60} min conectada"
        }
        val n = parametros["Nivel base"]
        if (n != null) partes += "Nivel $n" + (nivelInicial?.let { if (n > it) " (+${n - it})" else "" } ?: "")
        parametros["Nivel de clase"]?.let { partes += "Nv clase $it" }
        if (puntosAtributo > 0 || puntosHabilidad > 0) partes += "libres: $puntosAtributo atrib. · $puntosHabilidad hab."
        abatesSesion?.let { partes += "$it monstruos" }
        val z = parametros["Zeny"]
        if (z != null) partes += "%,d z".format(z) + (zenyInicial?.let { if (z != it) " (%+,d)".format(z - it) else "" } ?: "")
        val hp = parametros["HP"]; val hpm = parametros["HP máximo"]
        if (hp != null && hpm != null) partes += "HP " + roidle.nucleo.LecturaCombate.recurso(hp,hpm)
        val p = parametros["Peso"]; val pm = parametros["Peso máximo"]
        if (p != null && pm != null && pm > 0) partes += "peso ${p * 100 / pm}%"
        return partes.joinToString(" · ")
    }

    /** «23 objetos · ≈ 1,250 z (Jellopy ×15, …)» */
    @Synchronized
    fun resumenBotin(max: Int): String {
        val l = botin.lineas(datos)
        return "${botin.objetos} objetos · ≈ %,d z al NPC".format(botin.zeny(datos)) +
            if (l.isEmpty()) "" else " (" + l.take(max).joinToString(", ") { "${it.nombre} ×${it.cantidad}" } + (if (l.size > max) ", …" else "") + ")"
    }

    @Synchronized fun lineasBotin(): List<roidle.nucleo.Botin.Linea> = botin.lineas(datos)

    /** Las últimas líneas que contienen [texto] (p. ej. las del acompañante). */
    @Synchronized fun lineasCon(texto: String, ultimas: Int): List<String> = lineas.filter { texto in it }.takeLast(ultimas)

    @Synchronized fun bitacora(ultimas: Int): String = lineas.toList().takeLast(ultimas).joinToString("\n")

    /** Resumen para compartir; la exportación técnica conserva los datos detallados. */
    @Synchronized
    fun todo(detallado: Boolean = false): String = buildString {
        appendLine("RO Idle · versión ${BuildConfigLite.version} · " + if (detallado) "diagnóstico técnico" else "resumen")
        if (seguridad.isNotBlank()) appendLine(seguridad)
        appendLine("── Cuenta 1 · lleva el autopiloto ──")
        appendLine("${nombrePersonaje.ifBlank { "Sin personaje" }} · Base ${parametros["Nivel base"] ?: "—"} / Job ${parametros["Nivel de clase"] ?: "—"} · ${claseNombre() ?: "clase no informada"}")
        appendLine(roidle.nucleo.BitacoraCompacta.atributos(atributos))
        appendLine("${paso.texto} · ${bot?.frase() ?: "bot sin datos"} · mapa $mapaActual")
        appendLine(resumenSesion())
        appendLine("Build: ${Autopiloto.build?.nombre ?: "sin build"}")
        Caza.sesionDe(nombrePersonaje)?.textoDeEspacios?.let { appendLine(it) }
        appendLine("Autopiloto: ${Autopiloto.modo.texto} · progresión de equipo ${if (Autopiloto.progresionEquipo) "activa" else "desactivada"}")
        appendLine(Autopiloto.textoMapa())
        // La Jornada de Midgard (v1.185): lo que falta aquí y los mapas con más EXP pendiente.
        Autopiloto.jornadaPendiente.takeIf { it.isNotEmpty() }?.let { j ->
            val aqui = j[mapaActual]?.let { "aquí ${roidle.nucleo.Jornada.texto(it)}" } ?: "aquí nada pendiente"
            val otros = j.entries.filter { it.key != mapaActual }.sortedByDescending { it.value.expBase }.take(3)
                .joinToString(", ") { "${datos.mapas[it.key]?.nombre ?: it.key} (${it.value.misiones}, +${"%,d".format(it.value.expBase)})" }
            appendLine("Jornada: $aqui" + (if (otros.isNotBlank()) " · con más pendiente: $otros" else ""))
        }
        if (Autopiloto.estadoProgresion.isNotBlank()) appendLine("Equipo: ${Autopiloto.estadoProgresion}")
        if (Autopiloto.estadoForja.isNotBlank()) appendLine("Forja: ${Autopiloto.textoForja()}")
        // Para qué se guarda el zeny (v1.185): la reserva que nunca se gasta y lo que el refino y las compras pueden usar.
        parametro("Zeny")?.let { z -> val res = roidle.nucleo.DirectorDeEquipo.reservaReal(z, Autopiloto.reserva)
            appendLine("Zeny: ${"%,d".format(z)} · reserva ${"%,d".format(res)} (la mayor entre tu mínimo de ${"%,d".format(Autopiloto.reserva)} y el 25 %): no la toca nada · " +
                "cada refino usa lo que sobra, hasta ${"%,d".format(minOf((z - res).coerceAtLeast(0), z / 4))} · una compra, hasta el 60 % del saldo sin bajar de la reserva · " +
                "runas y removedor de cartas: nunca") }
        // El plan a largo plazo (v1.272): lo que vale el zeny de cada uno al elegir el mapa y por qué.
        Autopiloto.precioZeny?.let { p -> appendLine("Plan: " + p.texto() + (p.textoRuta().takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")) }
        Autopiloto.preciosZeny.filterKeys { it != nombrePersonaje.lowercase() }.forEach { (n, p) ->
            val nombre = Acompanantes.cazando().firstOrNull { it.nombre.equals(n, true) }?.nombre ?: n
            appendLine("Plan · $nombre: " + p.texto())
        }
        if (detallado) Autopiloto.precioZeny?.compras?.takeIf { it.isNotEmpty() }?.let { l ->
            appendLine("Plan · por el camino: " + l.take(12).joinToString(", ") { "${it.inversion.nombre} (Nv %.0f)".format(it.nivel) } + (if (l.size > 12) " y ${l.size - 12} más" else ""))
        }
        // Todo lo puesto, pieza por pieza (v1.337); las runas, en la línea siguiente.
        roidle.nucleo.EquipoPuesto.texto(mochila, datos).takeIf { it.isNotBlank() }?.let { appendLine("Equipo puesto · $it") }
        textoRunas(mochila) { sePuedeVender(it) }.takeIf { it.isNotBlank() }?.let { appendLine("Runas · $it") }
        run {
            val p = parametro("Peso"); val pm = parametro("Peso máximo")
            if (p != null && pm != null && pm > 0 && p * 100 / pm >= 40)
                loQueMasPesa(mochila, pm) { sePuedeVender(it) }.takeIf { it.isNotBlank() }?.let { appendLine("Peso: ${p * 100 / pm}% · lo que más pesa sin venderse: $it") }
        }
        if (albumTexto.isNotBlank()) appendLine(albumTexto)
        // El medidor del juego y el armazém, de todos los conectados (v1.208).
        (listOf(nombrePersonaje) + armazemTexto.keys).filter { it.isNotBlank() }.distinct().forEach { n ->
            medidaDe(n)?.let { appendLine("Medidor del juego · $n: $it") }
            armazemTexto[n]?.let { appendLine("Almacén · $n: $it") }
        }
        // La Culinária de cada conectado (v1.209): lo que comió y cocinó.
        Caza.estadoCulinaria().forEach { (n, t) -> appendLine("Cocina · $n: $t") }
        Caza.estadoPracas().forEach { (n, t) -> appendLine("Plazas · $n: $t") }
        Caza.estadoMvp().forEach { (n, t) -> appendLine("MVP · $n: $t") }
        Caza.estadoCodex().forEach { (n, t) -> appendLine("Codex · $n: $t") }
        Caza.estadoHistorialForja().forEach { (n, t) -> appendLine("Forja · $n: $t") }
        Caza.estadoGuardadosConfig().forEach { (n, t) -> appendLine("Config · $n: $t") }
        Caza.estadoMunicion().forEach { (n, t) -> appendLine("Munición · $n: $t") }
        Caza.estadoVelocidad().forEach { (n, t) -> appendLine("Velocidad · $n: $t") }
        Caza.estadoSp().forEach { (n, t) -> appendLine("SP · $n: $t") }
        Caza.estadoDelBono().forEach { (n, t) -> appendLine("Bono de botín · $n: $t") }
        Caza.estadoRecogidas().forEach { (n, t) -> appendLine("Recogidas · $n: $t") }
        appendLine("Hallazgos: ${textoDeHallazgos()}")
        // Lo que se decidió con los agresivos ignorados (v1.271): a quién mata además el bot y de quién cuidarse.
        Autopiloto.ignoradosDecididos.forEach { (clave, t) -> appendLine("Ignorados · ${clave.substringBefore('|')}: $t") }
        cambioDeClase.forEach { (n, t) -> if (t.isNotBlank()) appendLine("Cambio de clase · $n: $t") }
        Autopiloto.planesEquipo[nombrePersonaje]?.notas?.take(if (detallado) 6 else 2)?.forEach { appendLine("Progresión equipo: $it") }
        val l = luchador()
        l?.let { appendLine("Combate: ${it.armaTipo} · ATQ ${it.atkStatus} atributos + ${it.atkArma} arma + ${it.atkRefino} refino (el servidor manda ${parametros["ATK"] ?: "?"} + ${parametros["ATK arma"] ?: "?"}) · HIT ${it.hit} · ASPD ${it.aspd} · SP ${roidle.nucleo.LecturaCombate.recurso(parametros["SP"],parametros["SP máximo"])}") }
        val aprendidas = skills.filter { it.nivel > 0 }
        if (aprendidas.isNotEmpty()) appendLine("Aprendidas: " + aprendidas.joinToString(" · ") { "${it.nombre} Nv ${it.nivel}" })
        // v1.185: las aprendidas que no sirven con el arma de ahora (solo se avisa: el reset cuesta 1.000.000 de zeny o un voto).
        l?.let { lu -> roidle.nucleo.Maestrias.inutilesConArma(aprendidas.associate { it.id to it.nivel }, lu.armaTipo) { id -> aprendidas.firstOrNull { it.id == id }?.nombre ?: "habilidad $id" } }
            ?.takeIf { it.isNotEmpty() }?.let { appendLine("Habilidades que no sirven con ${l.armaTipo}: ${it.joinToString(", ")} (se quedan: el reset cuesta 1.000.000 de zeny o un voto; nunca lo hago solo).") }
        appendLine(roidle.nucleo.BitacoraCompacta.configuracion(config, skills))
        bot?.patadas?.let { appendLine("Patadas que contó el juego: ${it.texto()}.") }
        telemetria.ultimo()?.let { r ->
            appendLine(if (detallado) "Telemetría: ${r.texto()}" else "Ventana ${"%.0f".format(r.segundos)} s · ${r.abates} monstruos (${r.abates-r.compartidos} propios, ${r.compartidos} compartidos) · ${r.muertes} muertes · HP +${r.hpSube}/-${r.hpBaja} · SP +${r.spSube}/-${r.spBaja} (variaciones)")
        }
        appendLine(combateObservado?.optString(if (detallado) "diagnostico" else "resumen") ?: "Combate observado: aún sin muestra (se actualiza cada 15 s).")
        resumenObservado()?.let { appendLine("Métricas: " + it.texto()) }
        roidle.nucleo.LecturaCombate.avisos(Autopiloto.build, l?.armaTipo, false, telemetria.ultimo(), parametros["SP"], parametros["SP máximo"], clase).forEach { appendLine("Aviso: $it") }
        Autopiloto.planPrincipal?.let { appendLine("Decisión del motor: ${it.razon}") }
        if (medidor.texto.isNotBlank()) appendLine("Daño medido: ${medidor.texto}")
        if (faltas.isNotEmpty()) appendLine("El bot avisa que le falta: " + textoFaltas(faltas, skills).joinToString("; "))
        config?.let { c -> roidle.nucleo.AvisosDelBot.deLaConfig(c, skills, l?.armaTipo ?: "Unknown", grupoDelBot.count { !it.yo }).forEach { appendLine("No va a salir: $it") } }
        if (motivoDeParada.isNotEmpty()) appendLine("Detenida: $motivoDeParada")
        grupo?.takeIf { it.enGrupo }?.let { g ->
            val n = g.elegibles
            appendLine("Grupo: ${g.miembros.size} miembros · elegibles ${n ?: "?"} · bono ${n?.let { g.bonoPorElegibles[it] }?.let { "+$it%" } ?: "no informado"} · EXP " + when (g.exp) { 0 -> "para quien mata"; 1 -> "repartida"; else -> "no informada" } +
                // Quién puede entrar solo (v1.379): en «Público», cualquiera.
                roidle.nucleo.VisibilidadDelGrupo.texto(g.visibilidad).let { if (it.isEmpty()) "" else " · «$it»: ${roidle.nucleo.VisibilidadDelGrupo.quienEntra(g.visibilidad)}" })
        }
        // Lo que le toca a cada uno cazando juntos (v1.266): lo que muestra la pantalla hasta que hay 10 min de lo ganado de verdad.
        Autopiloto.grupoAqui?.let { gr ->
            appendLine("EXP del grupo calculada (${gr.mapa}): " + gr.expHora.entries.joinToString(" · ") { "${it.key} %,.0f/h".format(it.value) } +
                if (gr.repartida) " · repartida: la misma parte para todos" else " · según el daño de cada uno")
        }
        // Por qué todavía no hay grupo (v1.285) y los tuyos que no están en él y por qué, según el líder (v1.210).
        if (grupoSinArmar.isNotBlank()) appendLine("Grupo · $grupoSinArmar")
        faltanEnGrupo.forEach { appendLine("Grupo · falta $it") }
        // Cómo caza el grupo (v1.375): con «Farmear por mi cuenta», quiénes cazan su zona en la caza de siempre o por qué van juntos; y lo que rinde
        // el grupo de cada forma en su mejor mapa.
        // En dos teléfonos (v1.385): con quiénes, a quién le toca y desde cuándo.
        if (ConOtroTelefono.enDos) appendLine("Grupo en dos teléfonos · ${ConOtroTelefono.enPalabras()}")
        if (Preferencias.porSuCuentaCache) appendLine("Grupo · cómo caza: «Farmear por mi cuenta»" + FarmeoDeEquipo.comoCazan.let { if (it.isBlank()) "" else " · $it" })
        Autopiloto.formasDeCazar?.let { f -> appendLine("Grupo · cada forma en su mejor mapa · " + roidle.nucleo.ComoCazaElGrupo.texto(f) { datos.mapas[it]?.nombre ?: it }) }
        if (paseTexto.isNotBlank()) appendLine("${if (FarmeoDeEquipo.salida != null) "Equipo" else if (objetivoDeCarta) "Cartas" else "Pase"}: $paseTexto")
        else if (FarmeoDeEquipo.texto.isNotBlank()) appendLine("Equipo: ${FarmeoDeEquipo.texto}")
        // Las cartas que busca cada uno para su equipo (v1.384): para qué pieza, y las que no y por qué.
        (listOf(nombrePersonaje to mochila) + Acompanantes.lista.map { it.nombre to it.mochila }).filter { it.first.isNotBlank() }.forEach { (n, m) ->
            textoDeSusCartas(n, m)?.let { appendLine("Cartas para su equipo · $n: $it") } }
        cartasQueEsperan.toSortedMap().forEach { (q, t) -> appendLine("Cartas" + (if (q.isEmpty()) " · $t" else " · $q: $t")) }
        // La recogida dirigida (v1.372): quién recoge ahora, a quién se le apagó y lo que se midió que le llega a cada uno.
        if (FarmeoDeEquipo.recogida.isNotBlank() && System.currentTimeMillis() - FarmeoDeEquipo.recogidaEn < 120_000L) appendLine("Recogida: ${FarmeoDeEquipo.recogida}")
        if (FarmeoDeEquipo.recogidaMedida.isNotBlank()) appendLine("Recogida · lo medido: ${FarmeoDeEquipo.recogidaMedida}")
        FarmeoDeEquipo.recogidaMedidaCon.forEach { (forma, medido) -> appendLine("Recogida · lo medido $forma: $medido") }
        // Lo medido en el juego (v1.375): ninguna opción del Bot le pasa a uno lo de otro. Recogen todos y no se prueba más.
        if (!roidle.nucleo.RecogidaDirigida.dirige()) appendLine("Recogida: recogen todos. Medido en el juego: con la recogida apagada les sigue llegando igual, " +
            "y lo que va a sus «Objetos ignorados» no le llega a nadie. Con la Bolsa común, lo de cada baja va por turnos entre los del grupo.")
        // Lo que ya se sabe de cada forma de quitarle la recogida a quien no le toca (v1.373), y lo que falta probar.
        else roidle.nucleo.RecogidaDirigida.sabido.takeIf { it.isNotEmpty() }?.let { s ->
            appendLine("Recogida · probado: " + roidle.nucleo.RecogidaDirigida.Forma.values().joinToString(" · ") { f ->
                f.nombre + ": " + when (s[f]) {
                    roidle.nucleo.RecogidaDirigida.Resultado.PASA -> "lo suyo le llega a quien recoge (se usa)"
                    roidle.nucleo.RecogidaDirigida.Resultado.SE_PIERDE -> "lo suyo no le llega a nadie (no se usa)"
                    roidle.nucleo.RecogidaDirigida.Resultado.NO_CAMBIA -> "les sigue llegando igual"
                    null -> if (roidle.nucleo.RecogidaDirigida.porProbar().contains(f)) "sin probar" else "no hizo falta"
                }
            })
        }
        // Lo que dejó la última salida de «Farmear el equipo» (v1.226).
        if (FarmeoDeEquipo.ultimoInforme.isNotBlank()) appendLine("Equipo · última salida: ${FarmeoDeEquipo.ultimoInforme}")
        if (paseFormacionDiagnostico.isNotBlank()) appendLine("Pase 2+2: $paseFormacionDiagnostico")
        if (paseVerificacion.isNotBlank()) appendLine("Verificación real del pase:\n$paseVerificacion")
        if (paseCanalDiagnostico.isNotBlank()) appendLine("Prueba otro canal: $paseCanalDiagnostico")
        if (paseManualDiagnostico.isNotBlank()) appendLine("Caza independiente: $paseManualDiagnostico")
        Acompanantes.lista.filter { it.nombre.isNotBlank() || it.paso != Paso.DETENIDO }.forEach { a ->
            appendLine()
            appendLine("── ${a.quien()} ──")
            appendLine("Base ${a.nivel ?: "—"} / Job ${a.parametro("Nivel de clase") ?: "—"} · ${a.rol?.rol?.texto ?: if (a.soloApoyo) "solo apoyo" else "rol no asignado"} · ${a.paso.texto} · mapa ${a.mapa}")
            if (a.albumTexto.isNotBlank()) appendLine(a.albumTexto)
            appendLine(roidle.nucleo.BitacoraCompacta.atributos(a.atributos))
            val pesoA = a.parametro("Peso"); val pesoMaxA = a.parametro("Peso máximo")
            appendLine("HP ${roidle.nucleo.LecturaCombate.recurso(a.hp,a.hpMax)} · SP ${roidle.nucleo.LecturaCombate.recurso(a.parametro("SP"),a.parametro("SP máximo"))} · monstruos ${a.abatesSesion ?: "—"} · zeny ${a.parametro("Zeny") ?: "—"}" +
                (if (pesoA != null && pesoMaxA != null && pesoMaxA > 0) " · peso ${pesoA * 100 / pesoMaxA}% (vendible ${Registro.pesoVendible(a.mochila, { cuantoVender(it, a.misiones) }) { a.sePuedeVender(it) } * 100 / pesoMaxA}%)" else ""))
            if (pesoA != null && pesoMaxA != null && pesoMaxA > 0 && pesoA * 100 / pesoMaxA >= 40)
                loQueMasPesa(a.mochila, pesoMaxA) { a.sePuedeVender(it) }.takeIf { it.isNotBlank() }?.let { appendLine("Peso: lo que más pesa sin venderse: $it") }
            appendLine("Build: ${a.build?.nombre ?: "sin build"}")
            // El espacio de las builds de puntos que usa y el que pide la app (v1.290): el apoyo, el de pelea cuando caza sola.
            Caza.sesionDe(a.nombre)?.textoDeEspacios?.let { appendLine(it) }
            if (a.medidor.texto.isNotBlank()) appendLine("Daño medido: ${a.medidor.texto}")
            roidle.nucleo.EquipoPuesto.texto(a.mochila, datos).takeIf { it.isNotBlank() }?.let { appendLine("Equipo puesto · $it") }
            textoRunas(a.mochila) { a.sePuedeVender(it) }.takeIf { it.isNotBlank() }?.let { appendLine("Runas · $it") }
            a.luchador(datos)?.armaTipo?.let { arma -> roidle.nucleo.Maestrias.inutilesConArma(a.skills.filter { it.nivel > 0 }.associate { it.id to it.nivel }, arma) { id -> a.skills.firstOrNull { it.id == id }?.nombre ?: "habilidad $id" }
                .takeIf { it.isNotEmpty() }?.let { appendLine("Habilidades que no sirven con $arma: ${it.joinToString(", ")} (se quedan; el reset nunca lo hago solo).") } }
            if (a.soloApoyo) appendLine("Preferencia explícita: solo apoyo (desactivar para permitir ataques de una build ofensiva).")
            if (a.faltas.isNotEmpty()) appendLine("Su bot avisa que le falta: " + textoFaltas(a.faltas, a.skills).joinToString("; "))
            a.config?.let { c -> roidle.nucleo.AvisosDelBot.deLaConfig(c, a.skills, a.luchador(datos)?.armaTipo ?: "Unknown", a.grupoDelBot.count { !it.yo }).forEach { appendLine("No va a salir: $it") } }
            Autopiloto.planesEquipo[a.nombre]?.notas?.take(if (detallado) 6 else 2)?.forEach { appendLine("Progresión equipo: $it") }
            if (a.skills.any { it.id == 500 && it.nivel > 0 }) {
                appendLine("Monedas: ataque #502 anunciado por servidor ${a.skills.any { it.id == 502 && it.sirveParaAtacar }}; #500/#506 gestión nativa sin contador confirmado.")
            }
            val mano = a.mochila.firstOrNull { it.equipado && it.puesto and 0x02L != 0L }
            appendLine("Arma: " + (mano?.let { "${datos.objeto(it.itemId)?.nombre ?: "desconocida"} #${it.itemId} +${it.refino} (ranura ${it.puesto})" + if (datos.armaEsReferencia(it.itemId)) " [referencia]" else "" } ?: if (a.mochila.isEmpty()) "inventario pendiente" else "sin arma equipada reconocida") + " · " + (a.luchador(datos)?.armaTipo ?: "sin datos"))
            val hab = a.skills.filter { it.nivel > 0 }
            if (hab.isNotEmpty()) appendLine("Aprendidas: " + hab.joinToString(" · ") { "${it.nombre} Nv ${it.nivel}" })
            appendLine(roidle.nucleo.BitacoraCompacta.configuracion(a.config, a.skills))
            a.bot?.patadas?.let { appendLine("Patadas que contó el juego: ${it.texto()}.") }
            a.telemetria.ultimo()?.let { r -> appendLine(if (detallado) "Telemetría: ${r.texto()}" else "Ventana ${"%.0f".format(r.segundos)} s · ${r.abates} monstruos (${r.abates-r.compartidos} propios, ${r.compartidos} compartidos) · ${r.muertes} muertes · HP +${r.hpSube}/-${r.hpBaja} · SP +${r.spSube}/-${r.spBaja} (variaciones)") }
            appendLine(a.combateObservado?.optString(if (detallado) "diagnostico" else "resumen") ?: "Combate observado: aún sin muestra.")
            a.resumenObservado()?.let { appendLine("Métricas: " + it.texto()) }
            roidle.nucleo.LecturaCombate.avisos(a.build,a.luchador(datos)?.armaTipo,a.soloApoyo,a.telemetria.ultimo(),a.parametro("SP"),a.parametro("SP máximo"),a.claseId).forEach { appendLine("Aviso: $it") }
            // Los buffs de cada uno y a quién sigue quien solo apoya (v1.392).
            ApoyoDelGrupo.buffsDe(a.nombre, a.grupo)?.let { appendLine(it.texto()) }
            ApoyoDelGrupo.vista(a.nombre)?.let { appendLine("A quién sigue: ${it.texto}" + (a.bot?.siguiendoA?.let { id -> a.grupoDelBot.firstOrNull { m -> m.personajeId == id } }
                ?.let { m -> " (el juego dice que ahora sigue a ${m.nombre})" } ?: "")) }
            if (a.falta.isNotBlank()) appendLine("Pendiente: ${a.falta}")
            if (a.avisoEntrada.isNotBlank()) appendLine("Grupo: ${a.avisoEntrada}")
            if (a.motivo.isNotBlank()) appendLine("Detenida: ${a.motivo}")
            if (detallado) {
                roidle.nucleo.ReglasHabilidades.diagnostico(hab, datos, a.luchador(datos)?.armaTipo ?: "desconocida", a.config, a.combateObservado).forEach { appendLine("  $it") }
                appendLine("Estados: ${a.estados}")
                a.config?.let { appendLine("Config: $it") }
            }
        }
        ApoyoDelGrupo.buffsDe(nombrePersonaje, grupo)?.let { appendLine("$nombrePersonaje · ${it.texto()}") }
        ApoyoDelGrupo.vista(nombrePersonaje)?.let { appendLine("$nombrePersonaje · a quién sigue: ${it.texto}") }
        Caza.estadoEnVivo()?.let { appendLine("Ver en vivo: $it") }
        appendLine("Historial local: ${historial.cantidad()} ventanas guardadas")
        historial.resumen(nombrePersonaje).take(5).forEach { appendLine("  $it") }
        appendLine("Armas reconocidas: ${datos.armasReconocidas} · ${datos.armasDeReferencia} de referencia externa (no confirmadas para compra/drop)")
        val conocimiento = roidle.nucleo.ConocimientoHabilidades.local
        appendLine()
        appendLine("Referencia: ${conocimiento.skills.size} habilidades · ${catalogo?.mapas?.size ?: 0} mapas")
        if (!botin.vacio) appendLine("Botín: " + resumenBotin(5))
        if (detallado) {
            appendLine("Fuente: ${conocimiento.fuente}")
            appendLine("Diagnóstico de la cuenta 1:")
            roidle.nucleo.ReglasHabilidades.diagnostico(aprendidas, datos, l?.armaTipo ?: "desconocida", config, combateObservado).forEach { appendLine("  $it") }
            appendLine("Estados recibidos: $estados")
        }
        appendLine()
        appendLine("── Eventos ${if (detallado) "técnicos" else "relevantes"} ──")
        val logs = lineas.toList()
        (if (detallado) logs.takeLast(150) else roidle.nucleo.BitacoraCompacta.seleccionar(logs)).forEach { appendLine(it) }
        if (detallado) {
            config?.let { appendLine(); appendLine("── Config de la cuenta 1 ──"); appendLine(it.toString()) }
            if (misionesCrudo.isNotEmpty()) { appendLine(); appendLine("── Misiones ──"); appendLine(misionesCrudo.take(6000)) }
            if (misionesNuevasCrudo.isNotEmpty()) { appendLine(); appendLine("── Misiones v2 ──"); appendLine(misionesNuevasCrudo.take(3000)) }
        }
    }

    fun avisarPantalla() = avisar()

    private fun avisar() {
        if (avisoPendiente) return
        avisoPendiente = true
        roidle.caza.Plataforma.pantalla.despues(400) { avisoPendiente = false; oyente?.invoke() }
    }
}
