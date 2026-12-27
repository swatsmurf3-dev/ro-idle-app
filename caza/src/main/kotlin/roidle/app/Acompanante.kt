package roidle.app

import roidle.nucleo.Evento
import roidle.nucleo.Paso
import roidle.nucleo.conAlbum

/** Las cuentas acompañantes del grupo (hasta [MAX]), cada una con su sesión. */
object Acompanantes {
    const val MAX = 5
    val lista = java.util.concurrent.CopyOnWriteArrayList<Acompanante>()
    fun conectados(): List<Acompanante> = lista.filter { it.paso != Paso.DETENIDO }
    fun cazando(): List<Acompanante> = lista.filter { it.paso == Paso.CAZANDO }
    fun de(ranura: Int): Acompanante? = lista.firstOrNull { it.ranura == ranura }
    /** De quién es lo que el piloto de quien lleva el grupo caza para [ranura], también si va en el otro teléfono (v1.385); null si no está. */
    fun quienEs(ranura: Int): String? = (de(ranura) ?: ConOtroTelefono.de(ranura))?.quien()
}

/**
 * Una cuenta acompañante del grupo: entra junto con la principal, acepta su grupo, va a donde caza el
 * líder y deja cazar al bot del servidor. Lo que pasa se anota en el Registro con su nombre delante.
 */
class Acompanante(val ranura: Int) {
    @Volatile var soloApoyo = false
    /**
     * Caza por su cuenta, fuera del grupo: el apoyo atrasado que quedó fuera del reparto de EXP (vuelve cuando queda a 14 niveles o menos del
     * más alto; v1.244) o el que juega por su cuenta ([independiente], v1.269). Mientras tanto no limita los mapas del grupo (no va con él).
     */
    @Volatile var porSuCuenta = false
    /**
     * Por qué caza aparte aunque juegue con el grupo (v1.287, [roidle.nucleo.ApoyoAtrasado.aparte]): su nivel o el mapa del grupo cerrado
     * para él; null = va con el grupo (o juega por su cuenta). Lo pone el servicio cada segundo. En su tarjeta va en vez de «Apoyando al grupo».
     */
    @Volatile var aparte: roidle.nucleo.ApoyoAtrasado.Aparte? = null
    /** Lo marcaste «Por su cuenta» (v1.269; lo guardado en su ranura): con «Juntos en grupo», él juega aparte. */
    @Volatile var marcadoPorSuCuenta = false
    /**
     * Juega por su cuenta (v1.269, [roidle.nucleo.CadaUno]): con «Cada uno por su cuenta», o marcado [marcadoPorSuCuenta] con el grupo. Lo
     * pone el servicio cada segundo. No entra al grupo de tus personajes ni sigue al líder: elige su mapa, hace sus misiones con su piloto
     * ([piloto]) y va sola a la tienda.
     */
    @Volatile var independiente = false
    /**
     * Tus grupos (v1.292, [roidle.nucleo.TusGrupos]): el número de su grupo (null = juega sola), si lo lleva ella ([lideraGrupo]: elige el mapa
     * del grupo, lo arma en el juego y lleva sus misiones) y, si lo lleva otra de tus acompañantes, cuál ([sigueA], su ranura; null = la cuenta
     * del lugar 0 o ninguna). Con el grupo que lleva la cuenta del lugar 0 (la que lleva el autopiloto), [independiente] es false; en los
     * demás grupos es true: no cuenta para ese grupo y su líder decide. Lo pone el servicio.
     */
    @Volatile var numeroDeGrupo: Int? = null
    @Volatile var lideraGrupo = false
    @Volatile var sigueA: Int? = null
    /**
     * La que lleva su grupo es otra de tus acompañantes y la juegas a mano (v1.306): su nombre. La sigue como a la principal en el navegador
     * (su coordinador de grupo la lleva a su mapa y canal, y sigue en el grupo del juego) y no elige mapa ni hace sus misiones. Antes jugaba
     * sola y salía del grupo del juego: el grupo se deshacía. Lo pone el servicio.
     */
    @Volatile var liderAMano: String? = null
    /** Va en un grupo que lleva una de tus acompañantes (v1.292): lo lleva ella o sigue a otra (v1.306: también a la que juegas a mano). */
    val enOtroGrupo: Boolean get() = lideraGrupo || sigueA != null || liderAMano != null
    /**
     * Elige su mapa y lleva lo suyo (v1.292): juega sola o lleva un grupo que no es el de la cuenta del lugar 0. La que sigue a otra de tus
     * cuentas no: va a donde la lleva su líder ([sigueA], o [liderAMano] si la juegas a mano), y su mapa y sus cálculos son los de su grupo.
     */
    val eligeSuMapa: Boolean get() = independiente && sigueA == null && liderAMano == null
    /** Llevando su grupo (v1.292): quién falta en él y por qué, y por qué todavía no lo tiene en el juego (para su tarjeta y el diagnóstico). */
    @Volatile var faltanEnSuGrupo: List<String> = emptyList()
    @Volatile var porQueNoHaySuGrupo = ""
    /**
     * El mapa que le fijaste mientras juega por su cuenta (v1.269): se queda ahí hasta soltarlo (también su pase, sus cartas y su equipo
     * esperan). Desde la v1.274 se guarda en su ranura ([Credenciales.mapaFijado]) y sigue al volver a abrir la app.
     */
    @Volatile var mapaFijado: String? = null
    /** Su mapa mientras juega por su cuenta, en palabras: dónde caza y por qué, o qué propone (v1.269); «» = nada todavía. */
    @Volatile var mapaPropioTexto = ""
    /** El mapa que propone su elección de mapa (con el autopiloto en «Me pregunta» o apagado): «Ir» lo lleva. */
    @Volatile var mapaPropuesto: String? = null
    /** El mapa donde caza lo de su piloto de misiones mientras juega por su cuenta (v1.269; null = ninguno): ahí manda su misión. */
    @Volatile var mapaDeSuMision: String? = null
    /**
     * Lo que caza por su cuenta antes que su mapa (v1.274, [roidle.nucleo.CazaPorSuCuenta]): el mapa ([mapaDeSuObjetivo]; null = nada), por
     * qué ([tipoDeSuObjetivo]: «EQUIPO», «CARTAS» o «PASE») y el monstruo ([mobDeSuObjetivo]). Con los interruptores encendidos y nada que
     * cazar, por qué ([objetivoMotivo]).
     */
    @Volatile var mapaDeSuObjetivo: String? = null
    @Volatile var tipoDeSuObjetivo = ""
    @Volatile var mobDeSuObjetivo: Int? = null
    /** Lo de ahora lo eligió para su grupo (v1.294: lleva otro de tus grupos y lo caza con las que la siguen), no para ella sola. */
    @Volatile var objetivoDelGrupo = false
    @Volatile var objetivoMotivo = ""
    /** Por qué aún no se configuró su bot (para mostrarlo). */
    @Volatile var falta: String = ""
    @Volatile var paso: Paso = Paso.DETENIDO
    @Volatile var nombre: String = ""
    @Volatile var mapa: String = ""
    /** Su pase de batalla (sus misiones), si el piloto del pase está encendido. */
    @Volatile var pase: roidle.nucleo.EstadoDelPase? = null
    @Volatile var nivel: Long? = null
    @Volatile var hp: Long? = null
    @Volatile var hpMax: Long? = null
    @Volatile var botLigado: Boolean? = null
    @Volatile var avisoEntrada: String = ""
    @Volatile var motivo: String = ""
    /** Lo que hace fuera de la caza («en la tienda», «con el Mestre»…; vacío = nada): lo pone el servicio cada segundo. */
    @Volatile var ocupacion: String = ""
    /** Su Álbum de Cartas en una línea (cada acompañante es otra cuenta, con su propio álbum). */
    @Volatile var albumTexto = ""
    /** Su álbum (lo pone el servicio): para no vender una carta que todavía no tiene. */
    @Volatile var album: roidle.nucleo.AlbumDeCartas? = null
    @Volatile var grupo: roidle.nucleo.EstadoDeGrupo? = null
    @Volatile var claseId: Int? = null
    @Volatile var atributos: roidle.nucleo.Atributos? = null
    @Volatile var config: org.json.JSONObject? = null
    @Volatile var skills: List<roidle.nucleo.SkillDelBot> = emptyList()
    /** El grupo como lo ve su bot (ids de personaje, para dirigir buffs) y lo que le falta a sus habilidades. */
    @Volatile var grupoDelBot: List<roidle.nucleo.MiembroDelBot> = emptyList()
    @Volatile var faltas: List<roidle.nucleo.FaltaDelBot> = emptyList()
    @Volatile var limitesDelBot: Map<String, Int> = emptyMap()
    /** Su bot ofrece «Farmar por conta própria» (`capacidades.farmarPorConta`, v1.223); null = todavía no se sabe. */
    @Volatile var farmarPorConta: Boolean? = null
    /** Su bot deja elegir a quién sigue quien solo apoya (`capacidades.quemSeguir`, v1.392); null = todavía no se sabe. */
    @Volatile var eligeAQuienSeguir: Boolean? = null
    @Volatile var mochila: List<roidle.nucleo.EnMochila> = emptyList()
    private val parametros = java.util.concurrent.ConcurrentHashMap<String, Long>()
    /** Lo último que la app decidió para él (para mostrarlo). */
    @Volatile var rol: roidle.nucleo.DecisorDeRoles.Asignacion? = null
    @Volatile var planTexto: String = ""
    /** La build que sigue (la suya, guardada con su nombre). */
    @Volatile var build: roidle.nucleo.Build? = null
    // Para su pantalla de Estado.
    @Volatile var bot: roidle.nucleo.EstadoBot? = null
    @Volatile var abatesSesion: Int? = null
    @Volatile var abatesPropiosHistorial: Int = 0
        private set
    /** Sus muertes desde que abrió la app (v1.235; para el progreso del día: solo crece). */
    @Volatile var muertesSesion = 0
        private set
    @Volatile var conectadoDesde = 0L
    @Volatile var puntosAtributo = 0
    @Volatile var puntosHabilidad = 0
    val botin = roidle.nucleo.Botin()
    @Volatile var zenyInicial: Long? = null
    @Volatile var nivelInicial: Long? = null
    /** EXP ganada desde que conectó (con las subidas de nivel). */
    @Volatile var expGanada = 0.0
    private var ultimaExp: Long? = null

    fun reiniciar() {
        combateObservado = null; telemetria.limpiar(); estados = emptyMap()
        paso = Paso.DETENIDO; nombre = ""; mapa = ""; nivel = null; hp = null; hpMax = null; botLigado = null; motivo = ""; avisoEntrada = ""; grupo = null; ocupacion = ""
        aparte = null
        claseId = null; atributos = null; config = null; skills = emptyList(); mochila = emptyList(); parametros.clear(); rol = null; planTexto = ""; build = null
        bot = null; abatesSesion = null; abatesPropiosHistorial = 0; conectadoDesde = 0; puntosAtributo = 0; puntosHabilidad = 0; botin.vaciar()
        zenyInicial = null; nivelInicial = null; expGanada = 0.0; ultimaExp = null
        pocionesMax = 0; cacheRend = null
        historia = null; escena = null; pilotoTexto = ""; pilotoTextos = emptyMap(); cazasDelGrupo = emptyList()
        mapaPropioTexto = ""; mapaPropuesto = null
        mapaDeSuObjetivo = null; tipoDeSuObjetivo = ""; mobDeSuObjetivo = null; objetivoMotivo = ""; objetivoDelGrupo = false
    }

    @Volatile var estados: Map<Int, Int> = emptyMap()

    /**
     * Es una cuenta del otro teléfono, como la cuenta él por el enlace (v1.385, [ConOtroTelefono.compartidas]): con sus números de verdad entra en los
     * cálculos del grupo como las de aquí. No tiene sesión ni está en [Acompanantes.lista]: lo que se le hace a una cuenta (comprar, forjar, ponerse equipo)
     * se lo hace su teléfono. Null en las de este.
     */
    @Volatile var compartida: roidle.nucleo.CuentaCompartida? = null
        private set

    /** Lo último que contó de ella su teléfono ([compartida]). Lo que no cambió desde la vez anterior no se vuelve a leer. */
    fun contada(c: roidle.nucleo.CuentaCompartida, datos: roidle.nucleo.DatosDelJuego) {
        val antes = compartida
        val n = c.numeros
        nombre = c.nombre
        nivel = n.nivel.takeIf { it > 0 }?.toLong(); hpMax = n.hpMax.takeIf { it > 0 }?.toLong(); hp = hpMax
        claseId = n.clase; atributos = n.atributos; estados = n.estados
        parametros.keys.retainAll(n.parametros.keys); parametros.putAll(n.parametros)
        if (n.medidos != antes?.numeros?.medidos) medidor.contado(n.medidos)
        soloApoyo = n.soloApoyo; farmarPorConta = n.farmarPorConta; expGanada = n.expGanada
        // La que sigue de verdad: la parte trascendida, si ya renació y su build la trae.
        val suya = datos.build(n.build)?.paraClase(n.clase)
        if (build !== suya) build = suya
        skills = c.habilidades; mochila = c.mochila; pase = c.pase
        if (c.config !== antes?.config) config = if (c.config.isBlank()) null else runCatching { org.json.JSONObject(c.config) }.getOrNull()
        if (c.album !== antes?.album) album = roidle.nucleo.AlbumDeCartas.conBonos(c.album)
        compartida = c
        // Sin su nivel o su HP todavía no se puede contar con ella.
        paso = if (nivel != null && hpMax != null) Paso.CAZANDO else Paso.DETENIDO
    }

    /** Sus números con sus propios buffs (como los de la principal). */
    fun luchador(datos: roidle.nucleo.DatosDelJuego): roidle.nucleo.Luchador? = luchadorSinAjuste(datos)?.let { roidle.nucleo.AjusteMedido.aplicar(it, medidor.factores) }

    fun luchadorSinAjuste(datos: roidle.nucleo.DatosDelJuego): roidle.nucleo.Luchador? = luchadorBase(datos)?.let { roidle.nucleo.Buffs.propios(it, buffsQueDa(), estados) }

    /** Sus números como está ahora, con los buffs que tiene puestos (v1.355): contra esto se mide el daño que se ve en el juego. */
    fun luchadorComoEsta(datos: roidle.nucleo.DatosDelJuego): roidle.nucleo.Luchador? = luchadorBase(datos)?.let { roidle.nucleo.Buffs.comoEsta(it, buffsQueDa(), estados) }
        ?.let { roidle.nucleo.PatadasDeTaekwon.conCompaneros(it, grupo?.juntoAMi ?: 0) }

    /** Lo medido en el juego de este personaje (v1.192–v1.193; ver [Registro.medidor]). */
    @Volatile var medidor = roidle.nucleo.MedidorDeCombate()

    fun buffsQueDa(): Map<Int, roidle.nucleo.Buffs.Dado> = roidle.nucleo.Buffs.queDa(config, skills.associate { it.id to it.nivel })

    /** Sus números con maestrías y sin buffs de apoyo. */
    fun luchadorBase(datos: roidle.nucleo.DatosDelJuego): roidle.nucleo.Luchador? {
        val n = nivel?.toInt() ?: return null
        val a0 = atributos ?: return null
        val h = hpMax?.toInt() ?: return null
        // Con lo que suma el equipo (y los buffs puestos), como la principal: «STR extra»…
        val ex = roidle.nucleo.Atributos.NOMBRES.map { parametros["$it extra"]?.toInt() ?: 0 }
        val a = roidle.nucleo.Atributos(a0.str + ex[0], a0.agi + ex[1], a0.vit + ex[2], a0.int + ex[3], a0.dex + ex[4], a0.luk + ex[5])
        val base = roidle.nucleo.PocionesDeVelocidad.conLaPuesta(
            roidle.nucleo.Luchador.armar(n, a, h, HashMap(parametros), mochila, datos, roidle.nucleo.AjustesDelJuego.clase(claseId),
                base = a0, nivelClase = parametros["Nivel de clase"]?.toInt() ?: 0)
                .copy(montado = roidle.nucleo.Maestrias.EFST_MONTADO in estados), estados.keys)
        return roidle.nucleo.Maestrias.aplicar(base, skills.associate { it.id to it.nivel }, roidle.nucleo.Maestrias.queUsaElBot(config), datos,
            roidle.nucleo.PatadasDeTaekwon.encendidas(config))
            .conAlbum(album)
    }

    fun habilidades(datos: roidle.nucleo.DatosDelJuego): List<roidle.nucleo.HabilidadOfensiva> =
        skills.filter { it.nivel > 0 && it.sirveParaAtacar }.mapNotNull { datos.habilidad(it.id, it.nivel, it.nombre, it.clave) }

    fun spMax(): Int = parametros["SP máximo"]?.toInt() ?: 0
    fun esApoyoPuro(): Boolean = soloApoyo || rol?.rol == roidle.nucleo.Rol.APOYO
    fun resumenObservado() = roidle.nucleo.LecturaCombate.total(combateObservado,mapa)
    fun perfilHistorial() = roidle.nucleo.HistorialRendimiento.perfil(quien(),nivel,build?.id,atributos,config,skills,mochila)

    @Volatile private var cacheRend: Pair<List<Any?>, roidle.nucleo.Rendimiento?>? = null

    /** Su simulación en su mapa (guardada mientras no cambien su mapa, sus números ni su config). */
    fun rendimiento(datos: roidle.nucleo.DatosDelJuego): roidle.nucleo.Rendimiento? {
        val l = luchador(datos) ?: return null
        val m = mapa.ifBlank { return null }
        // Sus viajes y su peso (no los de la principal): su regeneración y sus pociones dependen de su mochila.
        val vi = Registro.viajesDe(parametros["Peso"], parametros["Peso máximo"], mochila) { sePuedeVender(it) }
        // Comparada por valor, sin pasarla a texto (v1.186: convertía su config entera a texto en cada consulta).
        val clave = listOf<Any?>(m, l, System.identityHashCode(config), skills, Registro.calibracion, Registro.versionDeVenta(), System.identityHashCode(Registro.catalogo),
            roidle.nucleo.DropsDelServidor.version, vi?.let { Triple((it.pesoLibre / 500).toInt(), it.segundosPorViaje.toInt(), (it.pesoMax / 500).toInt()) })
        cacheRend?.takeIf { it.first == clave }?.let { return it.second }
        val r = simular(m, l, datos, vi)
        cacheRend = clave to r
        return r
    }

    private fun simular(m: String, l: roidle.nucleo.Luchador, datos: roidle.nucleo.DatosDelJuego, vi: roidle.nucleo.Viajes?, spExtraHora: Double = 0.0): roidle.nucleo.Rendimiento? {
        val evitar = config?.let { roidle.nucleo.EditarConfig.evitadosDe(it).toSet() } ?: emptySet()
        val poc = roidle.nucleo.Pociones.de(config?.let { roidle.nucleo.EditarConfig.pocionesDe(it,"pocoesHp").first }.orEmpty(),datos)
        val hab = habilidades(datos).filter { it.id in roidle.nucleo.LecturaCombate.ataques(config) }
        return roidle.nucleo.MotorDeCaza.rendimiento(m, l, datos, Registro.catalogo, evitar, poc, Registro.calibracion, null, hab, spMax(), viajesPropios = vi, spExtraHora = spExtraHora)
    }

    /** [yo] cazando en [mapa], uno que no es el de ahora, con la munición que la app le pondría ahí (v1.357; como [Registro.enElMapa]). */
    fun enElMapa(yo: roidle.nucleo.Luchador, mapa: String, datos: roidle.nucleo.DatosDelJuego, ignorar: Set<Int> = emptySet()): roidle.nucleo.Luchador =
        roidle.nucleo.ArmaQueCae.conSuMunicion(yo, mochila, mochila, mapa, datos, ignorar, parametro("Zeny")).first

    /** Lo que rendiría en su mapa con estos números (v1.341: para probar una poción de velocidad) o con [spExtraHora] de sus pociones de SP (v1.380); no se guarda. */
    fun rendimientoCon(l: roidle.nucleo.Luchador, datos: roidle.nucleo.DatosDelJuego, spExtraHora: Double = 0.0): roidle.nucleo.Rendimiento? =
        simular(mapa.ifBlank { return null }, l, datos, Registro.viajesDe(parametros["Peso"], parametros["Peso máximo"], mochila) { sePuedeVender(it) }, spExtraHora)
    fun parametro(n: String): Long? = parametros[n]
    fun parametrosCopia(): Map<String, Long> = HashMap(parametros)

    /** Las pociones de HP más altas que se le vieron (para saber si de verdad las gasta). */
    @Volatile private var pocionesMax = 0

    /**
     * ¿Necesita ir a la tienda? Mochila al 70 %, o casi sin pociones de HP si de verdad las gasta (se le vieron más)
     * y tiene zeny para comprar: si no, el grupo iría a la tienda cada 10 min para nada.
     */
    fun necesitaTienda(): String? {
        val p = parametros["Peso"]; val pm = parametros["Peso máximo"]
        // Llena, y con algo que vender de verdad (si es todo lo que guarda, ir a la tienda no la vacía).
        if (p != null && pm != null && pm > 0 && p * 100 / pm >= 70 &&
            Registro.pesoVendible(mochila, { Registro.cuantoVender(it, misiones) }) { sePuedeVender(it) } * 100 / pm >= 10) return "mochila al ${p * 100 / pm}%"
        if (mochila.isEmpty()) return null
        // Las monedas de la Praça de Zeny pesan 0 (nunca llenan la mochila): se venden cuando valen el viaje.
        val monedas = roidle.nucleo.Praca.valorMonedas(mochila, Registro.datos)
        if (monedas >= roidle.nucleo.Praca.VENDER_MONEDAS_DESDE) return "lleva ≈ ${"%,d".format(monedas)} z en monedas de la Plaza de Zeny"
        // Las de la cuenta (Roja 9000120, Blanca 9000112) cuentan si su bot las bebe (están en su lista de pociones).
        val suLista = config?.let { roidle.nucleo.EditarConfig.pocionesDe(it, "pocoesHp").first }.orEmpty()
        val quedan = mochila.filter { it.itemId in roidle.nucleo.Pociones.CURA && (it.itemId < 9_000_000 || it.itemId in suLista) }.sumOf { it.cantidad }
        if (quedan > pocionesMax) pocionesMax = quedan
        // Las gasta: se le vieron más, o el cálculo dice que bebe 3 o más por hora en su mapa (p. ej. un tanque sin ninguna).
        val porHora = (try { rendimiento(Registro.datos)?.pocionesHora } catch (e: Exception) { null } ?: 0.0)
        // (v1.190: 1 por hora, o ninguna con pociones en su lista; con 3 el apoyo del grupo bajaba el cálculo y no iba nunca.)
        val gasta = pocionesMax > quedan || porHora >= 1 || (quedan == 0 && suLista.isNotEmpty())
        // Con lo que vende primero en el mismo viaje: con 350 z y 8.000 de botín no iba y cazaba sin pociones. (Solo si hace
        // falta: esto corre cada segundo.)
        val zeny by lazy { (parametros["Zeny"] ?: 0) + Registro.valorVendible(mochila, { Registro.cuantoVender(it, misiones) }) { sePuedeVender(it) } }
        // Antes de quedarse sin nada: con menos de lo de 20 min de caza (mínimo 8).
        val umbral = maxOf(8, (porHora / 3).toInt())
        // Sin lugar para una tanda útil ni vendiendo lo vendible, no va por pociones: volvía sin nada cada 10 min, y mientras
        // «necesitaba tienda» no compraba equipo ni refinaba.
        val caben by lazy {
            Registro.cabenPociones(p, pm, Registro.pesoVendible(mochila, { Registro.cuantoVender(it, misiones) }) { sePuedeVender(it) }, suLista.firstOrNull { it < 9_000_000 } ?: 501)
        }
        fun sinLugar(): Boolean {
            if (caben) return false
            val ahora = System.currentTimeMillis()
            if (ahora - avisoSinLugar > 1_800_000) { avisoSinLugar = ahora; Registro.anotar("[${quien()}] Le quedan pocas pociones, pero con la mochila al ${if (p != null && pm != null && pm > 0) p * 100 / pm else 0}% (casi todo lo que guarda) no cabe una tanda: no va a la tienda por eso.") }
            return true
        }
        if (quedan < umbral && gasta && zeny >= 400 && !sinLugar()) return "le quedan $quedan pociones"
        // Quien apoya gasta SP en curar y buffs: con menos de 10 pociones de SP (si alguna vez llevó o nunca tuvo). Quien ataca, si el viaje se paga (v1.380).
        if (Registro.necesitaSp(this) && zeny >= 400 && !sinLugar())
            return "necesita pociones de SP"
        return null
    }
    @Volatile private var avisoSinLugar = 0L

    /**
     * Cuando otro del grupo ya va a la tienda: le conviene ir también si le quedan menos pociones de HP que el doble de su mínimo (y las
     * gasta) o lleva algo que vender que pese el 5 % o más (v1.190).
     */
    fun aprovechaViaje(): Boolean {
        if (mochila.isEmpty()) return false
        val suLista = config?.let { roidle.nucleo.EditarConfig.pocionesDe(it, "pocoesHp").first }.orEmpty()
        val quedan = mochila.filter { it.itemId in roidle.nucleo.Pociones.CURA && (it.itemId < 9_000_000 || it.itemId in suLista) }.sumOf { it.cantidad }
        val porHora = (try { rendimiento(Registro.datos)?.pocionesHora } catch (e: Exception) { null } ?: 0.0)
        if ((pocionesMax > quedan || porHora >= 1 || suLista.isNotEmpty()) && quedan < 2 * maxOf(8, (porHora / 3).toInt())) return true
        if (Registro.leVienenBienDeSp(this)) return true
        val pm = parametros["Peso máximo"] ?: return false
        return pm > 0 && Registro.pesoVendible(mochila, { Registro.cuantoVender(it, misiones) }) { sePuedeVender(it) } * 100 / pm >= 5
    }

    /** Su nombre o, sin él todavía, «la cuenta N» por su lugar (v1.292: antes «acompañante N»). */
    fun quien() = nombre.ifBlank { "la cuenta ${ranura + 2}" }

    /** Sus misiones (lo que piden las aceptadas no se vende hasta entregarlas). */
    @Volatile var misiones: roidle.nucleo.ListaDeMisiones? = null
    /** Su Historia y la escena abierta, ya traducidas (v1.264: su piloto de misiones la sigue con el grupo). */
    @Volatile var historia: roidle.nucleo.Historia? = null
    @Volatile var escena: roidle.nucleo.Escena? = null
    /**
     * Su piloto de misiones (v1.264): lo que hace la principal, él también (su Historia mientras ella hace la suya y, de lo que elegiste
     * para ella, lo que él también tiene). Acepta, entrega, abre sus escenas y compra él; lo de cazar lo caza el grupo con la principal
     * ([roidle.nucleo.MisionesDelGrupo]). Sigue al reconectarse la misma cuenta y personaje en su ranura (v1.278: su cola, su pausa y lo que
     * quitaste; antes se perdía al cambiar de modo, soltarlo a mano y volver, o detener y volver a conectar).
     */
    @Volatile var piloto = roidle.nucleo.PilotoDeMisiones()
    /** Lo que hace su piloto ahora, en palabras (para la pantalla); «» = nada. */
    @Volatile var pilotoTexto = ""
    /** Lo de cada misión de su piloto, en palabras (id → «acepto…», «lo caza el grupo…»), para la pantalla. */
    @Volatile var pilotoTextos: Map<String, String> = emptyMap()
    /** Lo suyo que hay que cazar ahora (cada una, una misión del piloto de la principal: «grupo:ranura:id»), sin el «de quién». */
    @Volatile var cazasDelGrupo: List<roidle.nucleo.Mision> = emptyList()

    /** ¿Se vende este objeto suyo? Con su config, sus misiones, su álbum y su clase. */
    fun sePuedeVender(o: roidle.nucleo.EnMochila): Boolean = motivoParaGuardar(o) == null

    /** Por qué guarda [o] (null = lo vende): lo que dice su mochila (v1.265). [conPrecio] en false (v1.369): sin mirar si la tienda lo compra. */
    fun motivoParaGuardar(o: roidle.nucleo.EnMochila, conPrecio: Boolean = true): String? = Registro.motivoParaGuardar(o, config, misiones, album,
        Registro.clasesParaVenta(claseId, build), mochila, build, conPrecio = conPrecio, cocinero = Registro.cocinero(nivel, atributos),
        guardadas = Registro.guardadasPorMapa(nombre, mochila, parametro("Peso máximo")), paraEl = Registro.paraEl(nombre),
        renacido = claseId in roidle.nucleo.Trascendidas.CLASES)

    /** Cuántos de este objeto suyo van al armazém de la Kafra (v1.207); [usa]: los materiales que usa su forja; [quiere]: los que se lleva a ella ahora. */
    fun paraElArmazem(o: roidle.nucleo.EnMochila, usa: Set<Int>, mochilaDe: List<roidle.nucleo.EnMochila> = mochila, quiere: Map<Int, Int> = emptyMap()): Int =
        Registro.paraElArmazem(o, config, misiones, album, Registro.clasesParaVenta(claseId, build), mochilaDe, build, usa, Registro.cocinero(nivel, atributos),
            Registro.guardadasPorMapa(nombre, mochilaDe, parametro("Peso máximo")), Registro.paraEl(nombre), quiere)

    @Volatile var combateObservado: org.json.JSONObject? = null
    val telemetria = roidle.nucleo.TelemetriaCombate()
    fun aplicar(e: Evento) {
        if (e is Evento.Json && e.tipo == roidle.nucleo.CombateObservado.TIPO) {
            combateObservado = runCatching { org.json.JSONObject(e.texto) }.getOrNull()
            return
        }
        when (e) {
            is Evento.Linea -> if (!e.texto.startsWith("Del mapa llegaron")) Registro.anotar("[${quien()}] ${e.texto}")
            is Evento.CambioDePaso -> { paso = e.paso; if (e.paso != Paso.CAZANDO) { telemetria.limpiar(); Registro.historial.interrumpir("acompanante:$ranura"); Registro.historial.interrumpir("grupo") }; if (e.paso == Paso.CAZANDO && conectadoDesde == 0L) conectadoDesde = System.currentTimeMillis() }
            is Evento.Recogido -> {
                botin.agregar(e.itemId, e.cantidad); if (paso == Paso.CAZANDO) Registro.anotarPieza(e.itemId, e.runas, nombre, claseId, mapa)
                // Lo que vale la pena mirar, aparte del registro (v1.369).
                Registro.anotarHallazgo(e.itemId, e.cantidad, e.runas, nombre, mapa) { o, conPrecio -> motivoParaGuardar(o, conPrecio) }
            }
            is Evento.Ficha -> with(e.personaje) { this@Acompanante.nombre = nombre; claseId = clase; atributos = roidle.nucleo.Atributos(str, agi, vit, int, dex, luk) }
            is Evento.Puntos -> { e.atributos?.let { atributos = it }; puntosAtributo = e.puntosAtributo; puntosHabilidad = e.puntosHabilidad }
            is Evento.Mochila -> mochila = e.objetos
            is Evento.MapaActual -> {
                if (mapa != e.mapa) { Registro.historial.interrumpir("acompanante:$ranura"); Registro.historial.interrumpir("grupo") }
                mapa = e.mapa
            }
            is Evento.Pase -> pase = e.estado
            is Evento.Misiones -> if (!e.nuevas) roidle.nucleo.LectorDeMisiones.leer(e.texto)?.let { misiones = Registro.tr.misiones(it) }
            is Evento.Historia -> { historia = Registro.historiaEs(e.historia); escena = Registro.escenaEs(e.escena) }
            is Evento.Parametro -> {
                if (e.nombre == "EXP base") {
                    val antes = ultimaExp; ultimaExp = e.valor
                    // Si bajó, subió de nivel o murió (v1.235: al morir no se cuenta como subir de nivel).
                    if (antes != null) expGanada += roidle.nucleo.ExpGanada.entre(antes, e.valor, (nivel ?: 1L).toInt(),
                        Registro.datos.curvaDe(claseId?.let { roidle.nucleo.Trascendidas.CLASES.containsKey(it) } == true))
                }
                if (e.nombre == "Zeny" && zenyInicial == null) zenyInicial = e.valor
                if (e.nombre == "Nivel base" && nivelInicial == null) nivelInicial = e.valor
                parametros[e.nombre] = e.valor
                when (e.nombre) { "Nivel base" -> nivel = e.valor; "HP" -> hp = e.valor; "HP máximo" -> hpMax = e.valor }
            }
            is Evento.Bot -> {
                val b = Registro.tr.bot(e.estado)
                bot = if (b.tipo == "status") (bot?.let { it.copy(ligado = b.ligado ?: it.ligado, estado = b.estado, objetivo = b.objetivo, situacion = b.situacion ?: it.situacion, mapaNombre = b.mapaNombre ?: it.mapaNombre, patadas = b.patadas ?: it.patadas,
                    siguiendoA = b.siguiendoA, elegidoFuera = b.elegidoFuera) } ?: b) else b
                // Las habilidades, ya con el nombre del juego en español (v1.304), como las de la principal: antes se guardaban las de
                // `e.estado`, sin traducir, y el informe de los acompañantes decía «Rajada de Flechas» o «Armadilha Congelante».
                e.estado.ligado?.let { botLigado = it }; e.estado.config?.let { config = it }; b.skills?.let { skills = it }
                e.estado.grupo?.let { grupoDelBot = it }
                e.estado.limites?.let { limitesDelBot = it }
                e.estado.farmarPorConta?.let { farmarPorConta = it }
                e.estado.eligeAQuienSeguir?.let { eligeAQuienSeguir = it }
                e.estado.faltas?.let { nuevas ->
                    if (nuevas != faltas) {
                        faltas = nuevas
                        if (nuevas.isNotEmpty()) Registro.anotar("[${quien()}] Su bot avisa: " + Registro.textoFaltas(nuevas, b.skills ?: skills).joinToString("; ") + ".")
                    }
                }
                if (e.estado.avisos.isNotEmpty()) Registro.anotar("[${quien()}] Su bot guardó la config con avisos: " + e.estado.avisos.joinToString(" · ") { Registro.tr.texto(it) })
                b.abatesSesion?.let { abatesSesion = maxOf(abatesSesion ?: 0, it) }
            }
            is Evento.Grupo -> { grupo = e.estado; avisoEntrada = e.avisoEntrada }
            is Evento.Detenida -> { motivo = e.motivo; Registro.anotar("[${quien()}] Detenida: ${e.motivo}") }
            is Evento.Album -> if (albumTexto != e.resumen) { albumTexto = e.resumen; Registro.anotar("[${quien()}] ${e.resumen}") }
            is Evento.Abate -> {
                abatesSesion = maxOf(abatesSesion ?: 0, e.total)
                if (!e.compartido) abatesPropiosHistorial++
            }
            is Evento.Muerte -> {
                muertesSesion++
                Registro.anotar("[${quien()}] murió en ${e.mapa}.")
                // Murió en el mapa donde caza tu principal (con el grupo): cuenta como muerte de ese mapa al elegir mapa. Antes
                // solo se anotaba y las muertes de los acompañantes nunca llegaban a la elección de mapa del grupo. El que juega por su
                // cuenta (v1.269) no: no caza con el grupo (lo suyo lo cuenta su propia elección de mapa).
                if (!independiente && e.mapa.isNotBlank() && Registro.paso == Paso.CAZANDO && e.mapa == Registro.mapaActual) Autopiloto.murio(e.mapa)
                // Si ignoraba agresivos de ese mapa, ahí él (y el grupo con él) se cuida de más (v1.271).
                if (e.mapa.isNotBlank()) Autopiloto.murioIgnorando(quien(), e.mapa, config)
            }
            is Evento.Estados -> estados = e.activos
            is Evento.Cupon -> Registro.cupones[quien()] = (if (e.ok) "✓ " else "✕ ") + e.texto
            else -> Unit
        }
        val clave = if (paso == Paso.CAZANDO && botLigado == true && mapa.isNotBlank()) roidle.nucleo.TelemetriaCombate.clave(quien(), mapa, nivel, build?.id, config, skills, mochila) else null
        telemetria.observar(clave, roidle.caza.Plataforma.ahora(), hp, parametros["SP"], estados.keys, e)
        Registro.avisarPantalla()
    }

    fun resumen(): String = when {
        paso == Paso.DETENIDO -> if (motivo.isNotEmpty()) "Detenido: $motivo" else "Sin conectar"
        paso != Paso.CAZANDO -> paso.texto
        else -> listOfNotNull(nombre.ifBlank { null }, nivel?.let { "Nv $it" }, mapa.ifBlank { null },
            if (hp != null && hpMax != null) "HP $hp/$hpMax" else null, when (botLigado) { true -> "bot encendido"; false -> "bot apagado"; null -> null }).joinToString(" · ")
    }
}
