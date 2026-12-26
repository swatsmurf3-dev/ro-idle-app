package roidle.nucleo

/**
 * Los paquetes que usa la app, tal como los arma y los lee el cliente del juego (roBrowser, packetver
 * 20211103). Cada id y cada tamaño se sacaron de `Online.js` el 20-nov-2026.
 */
object Id {
    // Cliente → servidor de cuentas
    const val CA_LOGIN = 0x0064
    const val CA_CONNECT_INFO_CHANGED = 0x0200
    const val CA_RAGIDLE_VOLTAR_A_FILA = 4117
    const val CA_RAGIDLE_SAIR_DA_FILA = 4118

    // Servidor de cuentas → cliente
    const val AC_ACCEPT_LOGIN = 0x0069
    const val AC_REFUSE_LOGIN = 0x006a
    const val AC_ACCEPT_LOGIN3 = 0x0ac4
    const val AC_REFUSE_LOGIN3 = 0x09a5
    const val AC_RAGIDLE_FILA_DE_ENTRADA = 4114
    const val AC_RAGIDLE_FICHA_DA_FILA = 4119

    // Cliente → servidor de personajes
    const val CH_ENTER = 0x0065
    const val CH_SELECT_CHAR = 0x0066
    const val CH_CHARLIST_REQ = 0x09a1
    /** Crear un personaje (36 bytes, packetver >= 20151001; v1.256). */
    const val CH_MAKE_CHAR3 = 0x0a39
    const val CZ_PING = 0x0187

    // Servidor de personajes → cliente
    const val HC_ACCEPT_ENTER_NEO_UNION = 0x006b
    const val HC_REFUSE_ENTER = 0x006c
    const val HC_ACCEPT_ENTER_NEO_UNION_HEADER = 0x082d
    const val HC_ACCEPT_ENTER_NEO_UNION_LIST = 0x099d
    /**
     * La misma página de la lista con el número nuevo (0x0b72, `ACCEPT_ENTER_NEO_UNION_LIST2` del cliente, que la lee igual). Sin ella
     * (v1.260), una cuenta sin personajes se quedaba esperando la lista y no creaba el personaje.
     */
    const val HC_ACCEPT_ENTER_NEO_UNION_LIST2 = 0x0b72
    const val HC_CHARLIST_NOTIFY = 0x09a0
    const val HC_SECOND_PASSWD_LOGIN = 0x08b9
    const val HC_NOTIFY_ZONESVR2 = 0x0ac5
    const val HC_REFUSE_SELECTCHAR = 0x02ca
    /** El personaje creado (177 bytes: un bloque de personaje) y el viejo, con su bloque de antes (157). */
    const val HC_ACCEPT_MAKECHAR = 0x0b6f
    const val HC_ACCEPT_MAKECHAR_NEO_UNION = 0x006d
    /** No se pudo crear (3 bytes: el código; ver [CrearPersonaje.textoDelRechazo]). */
    const val HC_REFUSE_MAKECHAR = 0x006e

    // Cliente → servidor de mapa
    const val CZ_ENTER2 = 0x0436
    const val CZ_NOTIFY_ACTORINIT = 0x007d
    const val CZ_REQUEST_TIME2 = 0x0360
    const val CZ_PING_LIVE = 0x0b1c
    const val CZ_RAGIDLE_BOT_ACAO = 4016
    const val CZ_RAGIDLE_PEDIR_CATALOGO = 4080
    const val CZ_RAGIDLE_VIAJAR = 4082
    const val CZ_RAGIDLE_PEDIR_MISSOES = 4076
    const val CZ_RAGIDLE_MISSAO_ACAO = 4075
    const val CZ_RAGIDLE_PEDIR_MONSTROS = 4065
    const val CZ_RAGIDLE_MISSOES_V2_PEDIR = 4105
    const val CZ_RAGIDLE_MISSOES_V2_ACAO = 4110
    const val CZ_STATUS_CHANGE = 0x00bb
    const val CZ_UPGRADE_SKILLLEVEL = 0x0112

    // Servidor de mapa → cliente
    const val ZC_ACCEPT_ENTER = 0x0073
    const val ZC_REFUSE_ENTER = 0x0074
    const val ZC_ACCEPT_ENTER2 = 0x02eb
    const val ZC_ACCEPT_ENTER3 = 0x0a18
    const val ZC_NOTIFY_TIME = 0x007f
    const val SC_NOTIFY_BAN = 0x0081
    const val ZC_NPCACK_MAPMOVE = 0x0091
    const val ZC_NPCACK_SERVERMOVE = 0x0092
    const val ZC_NPCACK_SERVERMOVE2 = 0x0ac7
    const val CZ_REQ_DISCONNECT = 0x018a
    const val ZC_PAR_CHANGE = 0x00b0
    const val ZC_LONGPAR_CHANGE = 0x00b1
    const val ZC_LONGLONGPAR_CHANGE = 0x0acb
    const val ZC_PING_LIVE = 0x0b1d
    const val ZC_STATUS = 0x00bd
    const val ZC_STATUS_CHANGE_ACK = 0x00bc
    const val ZC_COUPLESTATUS = 0x0141
    const val ZC_SKILLINFO_LIST = 0x010f
    const val ZC_SKILLINFO_UPDATE = 0x010e
    const val ZC_ADD_SKILL = 0x0111
    const val ZC_ITEM_PICKUP_ACK7 = 0x0a37
    const val ZC_ITEM_PICKUP_ACK8 = 0x0b41
    const val ZC_SPLIT_ITEMLIST_NORMAL = 0x0b09
    const val ZC_SPLIT_ITEMLIST_EQUIP = 0x0b0a
    const val ZC_SPLIT_ITEMLIST_EQUIP2 = 0x0b39
    const val ZC_USE_ITEM_ACK2 = 0x01c8
    const val ZC_DELETE_ITEM_FROM_BODY = 0x07fa
    const val ZC_ITEM_THROW_ACK = 0x00af
    const val ZC_REQ_WEAR_EQUIP_ACK2 = 0x08d0
    const val ZC_REQ_TAKEOFF_EQUIP_ACK2 = 0x08d1
    const val ZC_ACK_ITEMREFINING = 0x0188
    /**
     * La ficha de un objeto con sus runas (48 bytes: índice, dañado, 4 cartas, 5 runas, refino y grado). El cliente solo la usa para
     * mostrar la ficha (una vista previa): la app la lee pero no la aplica a la mochila.
     */
    const val ZC_CHANGE_ITEM_OPTION = 0x0b43
    const val ZC_RAGIDLE_ABATE = 4015
    const val ZC_RAGIDLE_MONSTROS = 4064
    const val ZC_RAGIDLE_BOT = 4017
    const val ZC_RAGIDLE_CATALOGO = 4081
    const val ZC_RAGIDLE_MISSOES = 4077
    const val ZC_RAGIDLE_MISSOES_V2 = 4111
    const val ZC_RAGIDLE_CONFIG = 4084
    const val ZC_RAGIDLE_RELATORIO_OFFLINE = 4092
    const val ZC_RAGIDLE_REINICIO = 4008
    /** El Álbum de Cartas (25-nov-2026): pedido y respuesta, ambos JSON v1. */
    const val CZ_RAGIDLE_ALBUM = 4122
    /** Acciones de la pestaña de caza (aquí: ir a una praça y avisar que se llegó). */
    const val CZ_RAGIDLE_CACA_ACAO = 4058
    /** La fila de la Praça de EXP (llena): tu lugar, tu turno o fuera. */
    const val ZC_RAGIDLE_FILA_DA_PRACA = 4124
    /** «Você já pode evoluir de classe»: JSON v1 {destinos:[{nomePt, mestre, mapa, viagem}]} (ClassChangeNotice del cliente). */
    const val ZC_RAGIDLE_MUDANCA_DE_CLASSE = 4078
    /**
     * La ventana de confirmación del juego (v1.284): JSON {id, texto, sim, nao} (o del removedor de cartas, con `removedor`); se contesta con
     * CZ (4050): id (u32) y la respuesta (u8: 1 sí, 0 no), como `RagidleConfirmarEngine` del cliente.
     */
    const val ZC_RAGIDLE_CONFIRMAR = 4049
    const val CZ_RAGIDLE_CONFIRMAR = 4050
    /** El botón de la ventana de la muerte del cliente («Voltar para a cidade»; en la Sala de MVP, «Sair da sala»): 2 bytes (v1.335). */
    const val CZ_RAGIDLE_RENASCER = 4093
    /** ZC_SPRITE_CHANGE (el aspecto, con el valor en un byte): el tipo 0 es la clase, como en ZC_SPRITE_CHANGE2 (0x01d7). */
    const val ZC_SPRITE_CHANGE = 0x00c3
    const val ZC_SPRITE_CHANGE2 = 0x01d7
    const val CZ_RAGIDLE_FILA_DA_PRACA = 4125
    const val ZC_RAGIDLE_ALBUM = 4123
    /** Lo trabado y lo que no se vende al NPC (JSON v1); la app lee de ahí las protecciones de runas ([Runas.proteccionesDe], v1.363). */
    const val ZC_RAGIDLE_TRAVAS = 4033
    // El armazém de la Kafra (v1.207): las listas llegan como las de la mochila, con invType 2, entre SET (0x0b08) y RESULT (0x0b0b).
    const val ZC_SPLIT_ITEMLIST_SET = 0x0b08
    const val ZC_SPLIT_ITEMLIST_RESULT = 0x0b0b
    /** Cuántos lugares ocupa el armazém y cuántos tiene (llega al abrirlo, después de sus listas). */
    const val ZC_NOTIFY_STOREITEM_COUNTINFO = 0x00f2
    const val ZC_ADD_ITEM_TO_STORE4 = 0x0b44
    const val ZC_DELETE_ITEM_FROM_STORE = 0x00f6
    const val CZ_CLOSE_STORE = 0x00f7
    const val ZC_CLOSE_STORE = 0x00f8
    /** Guardar y retirar en lote con el armazém abierto (JSON v1). */
    const val CZ_RAGIDLE_ARMAZEM_LOTE = LoteDelArmazem.CZ
    const val ZC_RAGIDLE_ARMAZEM_LOTE = LoteDelArmazem.ZC
    const val CZ_RAGIDLE_MEDIDOR = Medidor.CZ
    const val ZC_RAGIDLE_MEDIDOR = Medidor.ZC
    /** La lista de la cocina (y de la forja) que abre un kit de Culinária (v1.209). */
    const val ZC_MAKINGITEM_LIST = Culinaria.ZC_LISTA
}

/** Lo que se le manda al servidor. Los tamaños son los del cliente; [Escritor.bytes] lo comprueba. */
object Armar {
    fun caLogin(usuario: String, contrasena: String, version: Long, clientType: Int): ByteArray =
        Escritor(55).u16(Id.CA_LOGIN).u32(version).cadena(usuario, 24).cadena(contrasena, 24).u8(clientType).bytes()

    fun caConnectInfoChanged(usuario: String): ByteArray =
        Escritor(26).u16(Id.CA_CONNECT_INFO_CHANGED).cadena(usuario, 24).bytes()

    fun chEnter(aid: Long, authCode: Long, userLevel: Long, clientType: Int, sexo: Int): ByteArray =
        Escritor(17).u16(Id.CH_ENTER).u32(aid).u32(authCode).u32(userLevel).u16(clientType).u8(sexo).bytes()

    fun chCharlistReq(): ByteArray = Escritor(2).u16(Id.CH_CHARLIST_REQ).bytes()

    fun chSelectChar(ranura: Int): ByteArray = Escritor(3).u16(Id.CH_SELECT_CHAR).u8(ranura).bytes()

    /**
     * CH_MAKE_CHAR3 (36 bytes), como `PACKET_CH_MAKE_CHAR3` del juego: el nombre (24 bytes en UTF-8), el espacio, el color de pelo,
     * el peinado, la raza (0 = humano), dos ceros y el sexo.
     */
    fun chMakeChar3(nombre: String, ranura: Int, colorDePelo: Int, peinado: Int, raza: Int, sexo: Int): ByteArray =
        Escritor(36).u16(Id.CH_MAKE_CHAR3).cadena(nombre, 24).u8(ranura).u16(colorDePelo).u16(peinado).u16(raza).u8(0).u8(0).u8(sexo).bytes()

    fun czPing(aid: Long): ByteArray = Escritor(6).u16(Id.CZ_PING).u32(aid).bytes()

    /** packetver >= 20210630: lleva 4 bytes más antes del sexo (23 en total). */
    fun czEnter2(aid: Long, gid: Long, authCode: Long, horaCliente: Long, sexo: Int): ByteArray =
        Escritor(23).u16(Id.CZ_ENTER2).u32(aid).u32(gid).u32(authCode).u32(horaCliente).u32(0).u8(sexo).bytes()

    fun czNotifyActorInit(): ByteArray = Escritor(2).u16(Id.CZ_NOTIFY_ACTORINIT).bytes()

    fun czRequestTime2(horaCliente: Long): ByteArray =
        Escritor(6).u16(Id.CZ_REQUEST_TIME2).u32(horaCliente).bytes()

    /** Salir del juego (como «Sair» del cliente): el servidor suelta al personaje al instante. */
    fun czSalir(): ByteArray = Escritor(4).u16(Id.CZ_REQ_DISCONNECT).u16(0).bytes()

    fun czPingLive(): ByteArray = Escritor(2).u16(Id.CZ_PING_LIVE).bytes()

    /** Los paquetes propios del juego: [id][largo][JSON en UTF-8]. */
    fun json(id: Int, json: String): ByteArray {
        val cuerpo = json.toByteArray(TEXTO)
        return Escritor(4 + cuerpo.size).u16(id).u16(4 + cuerpo.size).crudo(cuerpo).bytes()
    }

    /** Una acción de misión: iniciar, finalizar o abandonar (`mandarAcao` de la ventana del juego). */
    fun czMision(acao: String, id: String): ByteArray =
        json(Id.CZ_RAGIDLE_MISSAO_ACAO, org.json.JSONObject().put("acao", acao).put("id", id).toString())

    /** Subir un atributo: [indice] 0 = STR … 5 = LUK (ids 13 a 18 del juego). */
    fun czSubirAtributo(indice: Int, cantidad: Int = 1): ByteArray =
        Escritor(5).u16(Id.CZ_STATUS_CHANGE).u16(13 + indice).u8(cantidad).bytes()

    fun czSubirHabilidad(id: Int): ByteArray = Escritor(4).u16(Id.CZ_UPGRADE_SKILLLEVEL).u16(id).bytes()

    fun czPedirMisiones(): ByteArray = Escritor(2).u16(Id.CZ_RAGIDLE_PEDIR_MISSOES).bytes()

    /** Canal nuevo de misiones: pide el estado completo. */
    fun czPedirMisionesV2(): ByteArray = json(Id.CZ_RAGIDLE_MISSOES_V2_PEDIR, """{"v":1}""")

    /** Canal nuevo: aceitar, receber, abandonar. */
    fun czMisionV2(acao: String, id: String, arma: Int? = null): ByteArray =
        json(Id.CZ_RAGIDLE_MISSOES_V2_ACAO, org.json.JSONObject().put("v", 1).put("acao", acao).put("id", id).apply { arma?.let { put("arma", it) } }.toString())

    fun czPedirCatalogo(): ByteArray = Escritor(2).u16(Id.CZ_RAGIDLE_PEDIR_CATALOGO).bytes()
    /** La respuesta a la ventana de confirmación del juego [id] (v1.284). */
    fun czConfirmar(id: Long, si: Boolean): ByteArray = Escritor(7).u16(Id.CZ_RAGIDLE_CONFIRMAR).u32(id).u8(if (si) 1 else 0).bytes()

    /** CZ_RAGIDLE_RENASCER (2 bytes): caído, volver sin revivir donde está; en la Sala de MVP es «Sair da sala» (v1.335). */
    fun czRenascer(): ByteArray = Escritor(2).u16(Id.CZ_RAGIDLE_RENASCER).bytes()

    /** CZ_RAGIDLE_CACA_ACAO (4058): un pedido JSON de la pestaña de caza (p. ej. `{acao:"praca", praca, passo}`). */
    fun czCacaAcao(json: String): ByteArray = json(Id.CZ_RAGIDLE_CACA_ACAO, json)

    /** Salir de la fila de la Praça de EXP. */
    fun czSalirDeLaFilaDePraca(): ByteArray = json(Id.CZ_RAGIDLE_FILA_DA_PRACA, """{"v":1,"acao":"sair"}""")

    /** Una orden al bot: {v:1, requestId, verbo, …extra} (pedir, ligar, desligar, aplicar). */
    fun czBot(verbo: String, requestId: Int, extra: org.json.JSONObject? = null): ByteArray {
        val j = org.json.JSONObject().put("v", 1).put("requestId", requestId).put("verbo", verbo)
        extra?.keys()?.forEach { j.put(it, extra.get(it)) }
        return json(Id.CZ_RAGIDLE_BOT_ACAO, j.toString())
    }

    /** CZ_RAGIDLE_VIAJAR (18 bytes): el mapa, con «@cN» si se quiere un canal. */
    /** Pide los canales de [mapa] y cuánta gente hay en cada uno (como el minimapa: «mapa@c»). */
    fun czPedirCanales(mapa: String): ByteArray = Escritor(18).u16(Id.CZ_RAGIDLE_PEDIR_MONSTROS).cadena("$mapa@c", 16).bytes()
    /**
     * Pide la ficha de [mapa] (v1.366; como el Mapa de Caza del juego al tocar un mapa: el nombre solo, sin «@c»): de ahí sale la
     * población del canal ([Canales.Poblacion]).
     */
    fun czPedirPoblacion(mapa: String): ByteArray = Escritor(18).u16(Id.CZ_RAGIDLE_PEDIR_MONSTROS).cadena(mapa, 16).bytes()

    fun czViajar(mapa: String): ByteArray = Escritor(18).u16(Id.CZ_RAGIDLE_VIAJAR).cadena(mapa, 16).bytes()

    /** Pide el estado del bot (solo lectura): el verbo `pedir` del menú del bot. */
    fun czBotPedir(requestId: Int): ByteArray =
        json(Id.CZ_RAGIDLE_BOT_ACAO, """{"v":1,"requestId":$requestId,"verbo":"pedir"}""")
}

/** [ipEntero] y [puertoLista]: tal cual vienen en la lista (lo que guarda el cliente del juego para retomar la sesión). */
data class ServidorDePersonajes(val ip: String, val puerto: Int, val nombre: String, val usuarios: Int,
                                val ipEntero: Long = 0, val puertoLista: Int = puerto)

data class LoginAceptado(
    val authCode: Long,
    val aid: Long,
    val userLevel: Long,
    val sexo: Int,
    val servidores: List<ServidorDePersonajes>,
    /** El token web de la cuenta (el cliente lo guarda junto con la sesión). */
    val webToken: String = "",
)

data class Personaje(
    val gid: Long,
    val ranura: Int,
    val nombre: String,
    val clase: Int,
    val nivelBase: Int,
    val nivelClase: Int,
    val zeny: Int,
    val ultimoMapa: String,
    val str: Int, val agi: Int, val vit: Int, val int: Int, val dex: Int, val luk: Int,
)

data class MapaAsignado(val gid: Long, val mapa: String, val ip: String, val puerto: Int)

/** Lo que se lee de lo que manda el servidor. */
object Leer {
    /** AC_ACCEPT_LOGIN3 (0x0ac4), packetver >= 20170315: trae token web y servidores de 160 bytes. */
    fun loginAceptado3(p: Fragmento.Paquete): LoginAceptado {
        val r = p.lector(variable = true)
        val authCode = r.u32()
        val aid = r.u32()
        val userLevel = r.u32()
        r.saltar(4) // lastLoginIP
        r.saltar(26) // lastLoginTime
        val sexo = r.u8()
        val webToken = r.cadena(17)
        val servidores = ArrayList<ServidorDePersonajes>()
        while (r.restante >= 160) {
            val ip = r.u32()
            val puerto = r.u16()
            val nombre = r.cadena(20)
            val usuarios = r.u16()
            r.saltar(2 + 2) // state, property
            val direccion = r.cadena(128)
            servidores += if (direccion.contains(':')) {
                val (host, port) = direccion.split(':', limit = 2)
                ServidorDePersonajes(host, port.toIntOrNull() ?: puerto, nombre, usuarios, ip, puerto)
            } else {
                ServidorDePersonajes(ipDesdeEntero(ip), puerto, nombre, usuarios, ip, puerto)
            }
        }
        return LoginAceptado(authCode, aid, userLevel, sexo, servidores, webToken)
    }

    /** AC_ACCEPT_LOGIN (0x0069), por si el servidor manda el viejo: servidores de 32 bytes. */
    fun loginAceptado(p: Fragmento.Paquete): LoginAceptado {
        val r = p.lector(variable = true)
        val authCode = r.u32()
        val aid = r.u32()
        val userLevel = r.u32()
        r.saltar(4 + 26)
        val sexo = r.u8()
        val servidores = ArrayList<ServidorDePersonajes>()
        while (r.restante >= 32) {
            val ip = r.u32()
            val puerto = r.u16()
            val nombre = r.cadena(20)
            val usuarios = r.u16()
            r.saltar(4)
            servidores += ServidorDePersonajes(ipDesdeEntero(ip), puerto, nombre, usuarios, ip, puerto)
        }
        return LoginAceptado(authCode, aid, userLevel, sexo, servidores)
    }

    /** AC_REFUSE_LOGIN (0x006a, 23 bytes) y AC_REFUSE_LOGIN3 (0x09a5, 7 bytes): el código va primero. */
    fun loginRechazado(p: Fragmento.Paquete): Int = p.lector(variable = false).u8()

    /**
     * v1.267: la fecha que AC_REFUSE_LOGIN (0x006a) trae después del código (20 bytes): hasta cuándo dura la suspensión (código 6). ""
     * si no la trae (AC_REFUSE_LOGIN3 no la tiene).
     */
    fun fechaDeBloqueo(p: Fragmento.Paquete): String = try {
        if (p.datos.size < 23) "" else p.lector(variable = false).run { u8(); cadena(20) }.trim()
    } catch (e: Exception) { "" }

    data class Fila(val posicion: Long, val total: Long, val estimadoSeg: Long)

    fun fila(p: Fragmento.Paquete): Fila {
        val r = p.lector(variable = false)
        return Fila(r.u32(), r.u32(), r.u32())
    }

    fun fichaDeFila(p: Fragmento.Paquete): String = p.lector(variable = false).cadena(32)

    /** HC_CHARLIST_NOTIFY (0x09a0, 6 bytes): cuántas páginas de personajes hay que pedir. */
    fun paginasDePersonajes(p: Fragmento.Paquete): Int = p.lector(variable = false).i32()

    /** Tamaño del bloque de cada personaje para packetver 20211103 (`calculateBlockSize` del cliente). */
    const val BLOQUE_PERSONAJE = 175

    /**
     * Bloques de personaje (`parseCharList` del cliente con bloque de 175). [r] ya está parado en el
     * primer bloque.
     */
    fun personajes(r: Lector): List<Personaje> {
        val lista = ArrayList<Personaje>()
        if (r.restante <= 0) return lista
        if (r.restante % BLOQUE_PERSONAJE != 0) {
            throw FaltanBytes("la lista de personajes mide ${r.restante} bytes y no es múltiplo de $BLOQUE_PERSONAJE")
        }
        while (r.restante >= BLOQUE_PERSONAJE) {
            val gid = r.u32()
            r.saltar(8) // exp (64 bits)
            val zeny = r.i32()
            r.saltar(8) // jobexp (64 bits)
            val nivelClase = r.i32()
            r.saltar(4 * 5) // bodyState, healthState, effectState, virtue, honor
            r.saltar(2) // jobpoint
            r.saltar(8 + 8) // hp, maxhp (64 bits cada uno)
            r.saltar(8 + 8) // sp, maxsp
            r.saltar(2) // speed
            val clase = r.u16()
            r.saltar(2 + 2 + 2) // head, body, weapon
            val nivelBase = r.u16()
            r.saltar(2 * 7) // sppoint, accessory, shield, accessory2, accessory3, headpalette, bodypalette
            val nombre = r.cadena(24)
            val str = r.u8(); val agi = r.u8(); val vit = r.u8(); val int = r.u8(); val dex = r.u8(); val luk = r.u8()
            val ranura = r.u8()
            r.saltar(1) // haircolor
            r.saltar(2) // bIsChangedCharName
            val ultimoMapa = r.cadena(16)
            r.saltar(4 * 4) // DeleteDate, Robe, SlotAddon, RenameAddon
            r.saltar(1) // sex
            lista += Personaje(gid, ranura, nombre, clase, nivelBase, nivelClase, zeny, ultimoMapa, str, agi, vit, int, dex, luk)
        }
        return lista
    }

    /** HC_ACCEPT_ENTER_NEO_UNION (0x006b): 3 de ranuras + 20 de facturación, luego personajes. */
    fun personajesNeoUnion(p: Fragmento.Paquete): List<Personaje> {
        val r = p.lector(variable = true)
        r.saltar(3 + 1 + 4 + 4 + 4 + 7)
        return personajes(r)
    }

    /**
     * HC_ACCEPT_ENTER_NEO_UNION_HEADER (0x082d): cuántos espacios de personaje tiene la cuenta (`TotalSlotNum` y `PremiumStartSlot`, como
     * `vagasDaConta` del juego).
     */
    fun espaciosDeLaCuenta(p: Fragmento.Paquete): Int {
        val r = p.lector(variable = true)
        if (r.restante < 2) return CrearPersonaje.espacios(0, 0)
        val total = r.u8()
        val premium = r.u8()
        return CrearPersonaje.espacios(total, premium)
    }

    /**
     * El personaje recién creado (HC_ACCEPT_MAKECHAR, un bloque de 175). El viejo (0x006d) trae un bloque más corto: de ese solo se
     * sabe que se creó (null).
     */
    fun personajeCreado(p: Fragmento.Paquete): Personaje? {
        val r = p.lector(variable = false)
        if (r.restante != BLOQUE_PERSONAJE) return null
        return personajes(r).firstOrNull()
    }

    /** HC_ACCEPT_ENTER_NEO_UNION_LIST (0x099d) y su número nuevo (0x0b72): solo personajes. */
    fun personajesLista(p: Fragmento.Paquete): List<Personaje> = personajes(p.lector(variable = true))

    /** HC_SECOND_PASSWD_LOGIN (0x08b9): estado del PIN de personaje. 0 y 7 = no hace falta. */
    fun estadoDelPin(p: Fragmento.Paquete): Int {
        val r = p.lector(variable = false)
        r.saltar(4 + 4)
        return r.u16()
    }

    /** HC_NOTIFY_ZONESVR2 (0x0ac5, 156 bytes): a qué servidor de mapa ir. */
    fun mapaAsignado(p: Fragmento.Paquete): MapaAsignado {
        val r = p.lector(variable = false)
        val gid = r.u32()
        val mapa = r.cadena(16)
        val ip = r.u32()
        val puerto = r.u16()
        val direccion = r.cadena(128)
        if (direccion.contains(':')) {
            val (host, port) = direccion.split(':', limit = 2)
            return MapaAsignado(gid, mapa, host, port.toIntOrNull() ?: puerto)
        }
        return MapaAsignado(gid, mapa, ipDesdeEntero(ip), puerto)
    }

    fun codigo(p: Fragmento.Paquete): Int = p.lector(variable = false).u8()

    data class CambioDeMapa(val mapa: String, val x: Int, val y: Int, val ip: String?, val puerto: Int?)

    fun cambioDeMapa(p: Fragmento.Paquete): CambioDeMapa {
        val r = p.lector(variable = false)
        val mapa = r.cadena(16)
        val x = r.u16()
        val y = r.u16()
        return if (p.id == Id.ZC_NPCACK_SERVERMOVE || p.id == Id.ZC_NPCACK_SERVERMOVE2) {
            val ip = r.u32()
            val puerto = r.u16()
            val direccion = if (p.id == Id.ZC_NPCACK_SERVERMOVE2) r.cadena(128) else ""
            if (direccion.contains(':')) {
                val (host, port) = direccion.split(':', limit = 2)
                CambioDeMapa(mapa, x, y, host, port.toIntOrNull() ?: puerto)
            } else CambioDeMapa(mapa, x, y, ipDesdeEntero(ip), puerto)
        } else {
            CambioDeMapa(mapa, x, y, null, null)
        }
    }

    data class Parametro(val id: Int, val valor: Long)

    fun parametro(p: Fragmento.Paquete): Parametro {
        val r = p.lector(variable = false)
        val id = r.u16()
        val valor = if (p.id == Id.ZC_LONGLONGPAR_CHANGE) r.i64() else r.i32().toLong()
        return Parametro(id, valor)
    }

    /** ZC_STATUS (0x00bd): puntos libres y los seis atributos base. */
    fun estado(p: Fragmento.Paquete): Pair<Int, Atributos> {
        val r = p.lector(variable = false)
        val puntos = r.u16()
        val v = IntArray(6) { val x = r.u8(); r.saltar(1); x } // valor y «standard» (costo)
        return puntos to Atributos(v[0], v[1], v[2], v[3], v[4], v[5])
    }

    /**
     * Lo de combate de ZC_STATUS, tras los 6 atributos: ATK (41), ATK arma (42), MATK máx/mín (43, 44),
     * DEF (45), DEF VIT (46), MDEF (47, 48), HIT (49), FLEE (50), FLEE perfecto (51), crítico (52), ASPD
     * como amotion en ms (53). Pares (id de parámetro, valor) con los mismos ids que ZC_PAR_CHANGE.
     */
    fun combate(p: Fragmento.Paquete): List<Pair<Int, Int>> {
        val r = p.lector(variable = false)
        r.saltar(2 + 12)
        return (41..53).map { it to r.u16() }
    }

    /** El extra (equipo, bonos) de ZC_COUPLESTATUS. */
    fun atributoExtra(p: Fragmento.Paquete): Int {
        val r = p.lector(variable = false)
        r.saltar(8)
        return r.i32()
    }

    /** ZC_COUPLESTATUS (0x0141): un atributo (13..18) con su valor base y el extra. */
    fun atributo(p: Fragmento.Paquete): Pair<Int, Int> {
        val r = p.lector(variable = false)
        return r.u32().toInt() to r.i32()
    }

    /** ZC_STATUS_CHANGE_ACK (0x00bc): atributo, resultado (1 = subió), valor nuevo. */
    fun atributoSubido(p: Fragmento.Paquete): Triple<Int, Int, Int> {
        val r = p.lector(variable = false)
        return Triple(r.u16(), r.u8(), r.u8())
    }

    /** ZC_SKILLINFO_LIST (0x010f): las habilidades del árbol del personaje, con su nivel (bloques de 37). */
    fun habilidades(p: Fragmento.Paquete): Map<Int, Int> = habilidadesConSubible(p).mapValues { it.value.first }

    /** Lo mismo con si ahora se puede subir (el último byte de cada bloque). */
    fun habilidadesConSubible(p: Fragmento.Paquete): Map<Int, Pair<Int, Boolean>> {
        val r = p.lector(variable = true)
        val m = LinkedHashMap<Int, Pair<Int, Boolean>>()
        while (r.restante >= 37) {
            val id = r.u16()
            r.saltar(4) // tipo
            val nivel = r.u16()
            r.saltar(2 + 2 + 24) // sp, alcance, nombre
            m[id] = nivel to (r.u8() != 0)
        }
        return m
    }

    /** El SP que cuesta cada una a su nivel de ahora, según el servidor (los mismos bloques de ZC_SKILLINFO_LIST; v1.380). Sin las que dice 0. */
    fun spDeHabilidades(p: Fragmento.Paquete): Map<Int, Int> {
        val r = p.lector(variable = true)
        val m = LinkedHashMap<Int, Int>()
        while (r.restante >= 37) {
            val id = r.u16()
            r.saltar(4 + 2) // tipo, nivel
            val sp = r.u16()
            r.saltar(2 + 24 + 1) // alcance, nombre, si se puede subir
            if (sp > 0) m[id] = sp
        }
        return m
    }

    /** Lo mismo de una sola que cambió (ZC_SKILLINFO_UPDATE y ZC_ADD_SKILL): la habilidad y su SP; null si no vino o es 0 (v1.380). */
    fun habilidadSp(p: Fragmento.Paquete): Pair<Int, Int>? = try {
        val r = p.lector(variable = false)
        val id = r.u16()
        if (p.id == Id.ZC_ADD_SKILL) r.saltar(4)
        r.saltar(2)
        r.u16().takeIf { it > 0 }?.let { id to it }
    } catch (e: FaltanBytes) { null }

    /** ZC_SKILLINFO_UPDATE (0x010e) y ZC_ADD_SKILL (0x0111): una habilidad con su nivel nuevo. */
    fun habilidad(p: Fragmento.Paquete): Pair<Int, Int> {
        val r = p.lector(variable = false)
        val id = r.u16()
        if (p.id == Id.ZC_ADD_SKILL) r.saltar(4)
        return id to r.u16()
    }

    /** Si la habilidad se puede subir todavía (último byte de ZC_SKILLINFO_UPDATE y de ZC_ADD_SKILL); null si no vino. */
    fun habilidadSubible(p: Fragmento.Paquete): Boolean? = try {
        val r = p.lector(variable = false)
        r.saltar(2)
        if (p.id == Id.ZC_ADD_SKILL) r.saltar(4)
        r.saltar(2 + 2 + 2)
        if (p.id == Id.ZC_ADD_SKILL) r.saltar(24)
        r.u8() != 0
    } catch (e: FaltanBytes) { null }

    /** [cartas]: las que trae (vacío si ninguna); [runas]: las suyas (el 7 y el 8 las traen). */
    data class Recogido(val itemId: Int, val cantidad: Int, val resultado: Int, val indice: Int = 0, val tipo: Int = 0, val refino: Int = 0,
                        val cartas: List<Int> = emptyList(), val runas: List<Runa> = emptyList())

    /**
     * ZC_ITEM_PICKUP_ACK7 (0x0a37) y ACK8 (0x0b41): «recogiste X» (también lo que da una misión o un curso). El 7 lleva el
     * refino antes de las cartas; el 8, al final (tras el vencimiento 4, el ligado 2, las 5 opciones de 5, favorito 1 y aspecto 2;
     * después va el grado), como lee el cliente del juego. Antes el del 8 se leía siempre 0: lo que llegaba refinado (el equipo del
     * Eden viene refinado de fábrica) quedaba en +0 hasta la siguiente lista completa de la mochila. Resultado 0 = se guardó.
     */
    fun recogido(p: Fragmento.Paquete): Recogido {
        val r = p.lector(variable = false)
        val indice = r.u16()
        val cantidad = r.u16()
        val item = r.u32().toInt()
        r.saltar(2) // identificado, dañado
        val refino7 = if (p.id == Id.ZC_ITEM_PICKUP_ACK7) r.u8() else 0
        // Las cartas (antes se saltaban: una pieza con cartas recibida así parecía sin cartas y se podía cambiar).
        val cartas = List(4) { r.u32().toInt() }.takeIf { c -> c.any { it > 0 } } ?: emptyList()
        r.saltar(4) // ubicación
        val tipo = r.u8()
        val resultado = r.u8()
        // Tras el resultado, los dos traen vencimiento (4), ligado (2) y las 5 runas (25); el 8 además favorito, aspecto y el refino.
        if (r.restante < 31) return Recogido(item, cantidad, resultado, indice, tipo, refino7, cartas)
        r.saltar(4 + 2)
        val runas = Runas.leer(r)
        if (p.id != Id.ZC_ITEM_PICKUP_ACK8 || r.restante < 4) return Recogido(item, cantidad, resultado, indice, tipo, refino7, cartas, runas)
        r.saltar(1 + 2)
        return Recogido(item, cantidad, resultado, indice, tipo, r.u8(), cartas, runas)
    }

    data class CambioDeRunas(val indice: Int, val runas: List<Runa>, val refino: Int)

    /** ZC_CHANGE_ITEM_OPTION (0x0b43), como lo lee el cliente: índice, dañado, 4 cartas, las 5 runas, refino y grado. */
    fun cambioDeRunas(p: Fragmento.Paquete): CambioDeRunas {
        val r = p.lector(variable = false)
        val indice = r.u16()
        r.saltar(1 + 16)
        val runas = Runas.leer(r)
        return CambioDeRunas(indice, runas, r.u8())
    }

    data class Abate(val gid: Long, val mobId: Long, val compartido: Boolean = false)

    fun abate(p: Fragmento.Paquete): Abate {
        val r = p.lector(variable = false)
        val objetivo = r.u32(); val especie = r.u32()
        return Abate(objetivo, especie and 0x7fffffffL, especie and 0x80000000L != 0L)
    }

    fun json(p: Fragmento.Paquete): String = p.lector(variable = true).resto()

    /**
     * Las listas de la mochila (invType 0 = mochila; 1 carrito, 2 almacén se ignoran):
     * NORMAL 0x0b09 (34 bytes por objeto, con cantidad), EQUIP 0x0b0a (67, refino tras WearState) y
     * EQUIP2 0x0b39 (68, refino al final, tras las 5 opciones aleatorias). Como el cliente del juego.
     */
    fun mochila(p: Fragmento.Paquete): List<EnMochila> = lista(p).let { (tipo, l) -> if (tipo == 0) l else emptyList() }

    /** El invType de la lista (0 mochila, 1 carrito, 2 armazém) y sus objetos (v1.207: también los del armazém). */
    fun lista(p: Fragmento.Paquete): Pair<Int, List<EnMochila>> {
        val r = p.lector(variable = true)
        val tipoLista = r.u8()
        return tipoLista to objetosDeLista(p, r)
    }

    /** ZC_ADD_ITEM_TO_STORE4 (0x0b44, 58 bytes): lo que entró al armazém (índice del armazém, cantidad, objeto, cartas, runas, refino). */
    fun alArmazem(p: Fragmento.Paquete): EnMochila {
        val r = p.lector(variable = false)
        val indice = r.u16(); val cant = r.i32(); val item = r.u32().toInt(); val tipo = r.u8()
        r.saltar(2)
        val cartas = List(4) { r.u32().toInt() }
        val runas = Runas.leer(r); val refino = r.u8()
        return EnMochila(indice, item, tipo, cant, 0, refino, cartas, runas)
    }

    private fun objetosDeLista(p: Fragmento.Paquete, r: Lector): List<EnMochila> {
        val largo = when (p.id) { Id.ZC_SPLIT_ITEMLIST_NORMAL -> 34; Id.ZC_SPLIT_ITEMLIST_EQUIP -> 67; else -> 68 }
        val n = r.restante / largo
        return (0 until n).map {
            val e = r
            val indice = e.u16(); val item = e.u32().toInt(); val tipo = e.u8()
            when (p.id) {
                Id.ZC_SPLIT_ITEMLIST_NORMAL -> {
                    val cant = e.u16(); val puesto = e.u32()
                    val cartas = List(4) { e.u32().toInt() }
                    e.saltar(4 + 1)
                    EnMochila(indice, item, tipo, cant, puesto, 0, cartas)
                }
                Id.ZC_SPLIT_ITEMLIST_EQUIP -> {
                    e.saltar(4); val puesto = e.u32(); val refino = e.u8()
                    val cartas = List(4) { e.u32().toInt() }
                    // Vencimiento 4, bindOnEquip 2, sprite 2, cuántas opciones 1, las 5 runas (25) y las marcas 1: 67 en total (antes
                    // saltaba 36 y leía un byte de más por objeto: la lista entera se perdía).
                    // Las marcas: 1 identificada, 2 rota (v1.218), 4 en la pestaña Etc.
                    e.saltar(4 + 2 + 2 + 1); val runas = Runas.leer(e); val marcas = e.u8()
                    EnMochila(indice, item, tipo, 1, puesto, refino, cartas, runas, danada = marcas and 2 != 0)
                }
                else -> {
                    e.saltar(4); val puesto = e.u32()
                    val cartas = List(4) { e.u32().toInt() }
                    // Tras el refino, el grado (1) y las marcas (1): 2 = rota (v1.218), como `IsDamaged` del cliente.
                    e.saltar(4 + 2 + 2 + 1); val runas = Runas.leer(e); val refino = e.u8(); e.saltar(1); val marcas = e.u8()
                    EnMochila(indice, item, tipo, 1, puesto, refino, cartas, runas, danada = marcas and 2 != 0)
                }
            }
        }
    }
}

/**
 * Los canales de un mapa (ZC_RAGIDLE_MONSTROS con `canaisDe`): `{v:3, canaisDe, canais:[{n, jogadores, lotado, grupoEntra}]}`, y la
 * población del canal ([Poblacion]: la ficha del mapa, el mismo paquete con `mapa`).
 *
 * A qué canal se entra (v1.366): al de más gente entre los que no están llenos. El juego pone más monstruos donde hay más jugadores
 * (nota 1.0.6: «quanto mais gente caçando no canal, mais monstros nascem para todos»; desde la 1.1.4 la regla es la misma en todos
 * los canales; wiki «Canais»: «O canal com mais jogadores tem mais monstros, e o canal 1 nunca fica abaixo da quantidade normal do
 * mapa», o sea que un canal extra casi vacío puede tener menos monstruos que el mapa normal). Antes entraba al más vacío. Ese sigue
 * siendo el que conviene donde la regla no da más monstruos ([elegir] con `masGente` false): donde tardan en volver y los que vuelven
 * se reparten (la Guarida de los Jefes) y donde el servidor dice que la población del mapa no crece ([Poblacion.crece]).
 */
object Canales {
    data class Canal(val n: Int, val jugadores: Int, val lleno: Boolean)

    fun leer(texto: String): Pair<String, List<Canal>>? {
        val j = try { org.json.JSONObject(texto) } catch (e: Exception) { return null }
        val de = j.optString("canaisDe").takeIf { it.isNotBlank() } ?: return null
        val a = j.optJSONArray("canais") ?: return null
        val l = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { c ->
            val n = c.optInt("n", 0).takeIf { it in 1..99 } ?: return@mapNotNull null
            Canal(n, c.optInt("jogadores", 0), c.optBoolean("lotado") && !c.optBoolean("grupoEntra"))
        }
        return de to l
    }

    /**
     * El canal al que entrar: de los que no están llenos, el de más gente ([masGente]) o el más vacío; con la misma gente, el de número
     * más bajo (el canal 1 nunca tiene menos monstruos que el mapa normal).
     */
    fun elegir(canales: List<Canal>, masGente: Boolean): Canal? =
        canales.filter { !it.lleno }.minWithOrNull(compareBy({ if (masGente) -it.jugadores else it.jugadores }, { it.n }))

    /**
     * ¿Vale la pena pasarse del canal propio, con [aqui] jugadores más (sin contar a los nuestros), a [otro]? Solo con bastante
     * diferencia, porque cambiar cuesta unos segundos de caza: 2 o más, y el doble o más. Con [masGente], hacia donde hay más (de 0 a
     * 2, de 2 a 4 o de 5 a 10 sí; de 0 a 1 o de 3 a 5, no); si no, hacia donde hay menos (de 2 a 0, de 4 a 2 o de 10 a 5 sí; de 1 a 0
     * o de 5 a 3, no).
     */
    fun convieneCambiar(aqui: Int, otro: Canal, masGente: Boolean): Boolean =
        if (masGente) otro.jugadores - aqui >= 2 && aqui * 2 <= otro.jugadores
        else aqui - otro.jugadores >= 2 && otro.jugadores * 2 <= aqui

    /**
     * La población de un canal (v1.366), de la ficha del mapa: ZC_RAGIDLE_MONSTROS con `mapa`, `{v:3, mapa, base, ate, jogadores,
     * contagemDoCanal:{n, onde, novo}, monstros:[{quantidade}], mvp:{quantidade}}`. Es lo que el Mapa de Caza del juego muestra como
     * «População base 140 (até 280) · 12 jogadores» y, junto a cada monstruo, «×40». Los números son del canal donde está el personaje
     * ([aqui]: `onde` «aqui») o, si no está en ese mapa, del canal al que entraría sin elegir.
     *
     * [base]: los monstruos del mapa normal. [hasta]: lo más que llega a haber con gente (0 = el servidor no lo dijo). [monstruos]: los
     * que hay ahora en ese canal (0 = no lo dijo). [jugadores]: los que hay en ese canal.
     */
    data class Poblacion(val mapa: String, val base: Int, val hasta: Int, val jugadores: Int, val monstruos: Int, val canal: Int, val aqui: Boolean) {
        /**
         * ¿En este mapa hay más monstruos con más gente? Lo dice el tope: mayor que la base, sí (el juego lo muestra como «até»); igual
         * o menor, no. Null si el servidor no mandó el tope: no se sabe, y vale la regla general del juego (sí).
         */
        val crece: Boolean? get() = if (hasta <= 0) null else hasta > base

        /** Para el registro de la caza: «Población de prt_fild01 (canal 2): 168 monstruos con 12 jugadores; la base del mapa es 140 y llega hasta 280.» */
        fun texto(): String =
            "Población de $mapa" + (if (canal > 0) " (canal $canal" + (if (aqui) "" else ", al que entraría") + ")" else "") + ": " +
                (if (monstruos > 0) "$monstruos monstruos con " else "") + "$jugadores jugador(es); la base del mapa es $base" +
                when (crece) { true -> " y llega hasta $hasta."; false -> " y no crece con la gente."; null -> "." }
    }

    /** La [Poblacion] de una ficha de mapa, o null si el texto no es una ficha con su base y sus jugadores (los canales son [leer]). */
    fun leerPoblacion(texto: String): Poblacion? {
        val j = try { org.json.JSONObject(texto) } catch (e: Exception) { return null }
        if (j.optString("canaisDe").isNotBlank()) return null
        val mapa = Lugar.base(j.optString("mapa")).takeIf { it.isNotBlank() } ?: return null
        // Como el cliente (natural$1): números enteros de 0 para arriba; con otra cosa, la ficha no dice la población.
        fun natural(o: org.json.JSONObject?, k: String): Int? =
            (o?.opt(k) as? Number)?.toDouble()?.takeIf { it >= 0 && it <= 1_000_000 && it == Math.floor(it) }?.toInt()
        val base = natural(j, "base") ?: return null
        val jugadores = natural(j, "jogadores") ?: return null
        val monstruos = j.optJSONArray("monstros")?.let { a -> (0 until a.length()).sumOf { natural(a.optJSONObject(it), "quantidade") ?: 0 } } ?: 0
        val cuenta = j.optJSONObject("contagemDoCanal")
        return Poblacion(mapa, base, natural(j, "ate") ?: 0, jugadores, monstruos + (natural(j.optJSONObject("mvp"), "quantidade") ?: 0),
            natural(cuenta, "n")?.takeIf { it in 1..99 } ?: 0, cuenta?.optString("onde") == "aqui")
    }
}

