package roidle.nucleo

/**
 * Arma los paquetes que mandaría el servidor, con el formato que lee el cliente del juego. En los «test fixtures» del núcleo (v1.312): lo usan
 * sus pruebas y las del servidor (el juego de mentira).
 */
object ServidorFalso {
    fun variable(id: Int, cuerpo: ByteArray): ByteArray =
        Escritor(4 + cuerpo.size).u16(id).u16(4 + cuerpo.size).crudo(cuerpo).bytes()

    fun fijo(id: Int, cuerpo: ByteArray): ByteArray = Escritor(2 + cuerpo.size).u16(id).crudo(cuerpo).bytes()

    fun ip(texto: String): Long {
        val b = texto.split('.').map { it.toLong() }
        return b[0] or (b[1] shl 8) or (b[2] shl 16) or (b[3] shl 24)
    }

    fun loginAceptado3(aid: Long, authCode: Long, sexo: Int, ipChar: String, puerto: Int): ByteArray {
        val cuerpo = Escritor(4 + 4 + 4 + 4 + 26 + 1 + 17 + 160)
            .u32(authCode).u32(aid).u32(0).u32(0).cadena("2026-11-20 20:00:00", 26).u8(sexo).cadena("", 17)
            .u32(ip(ipChar)).u16(puerto).cadena("Rag Idle", 20).u16(321).u16(0).u16(0).cadena("", 128)
            .bytes()
        return variable(Id.AC_ACCEPT_LOGIN3, cuerpo)
    }

    fun rechazo(codigo: Int): ByteArray = fijo(Id.AC_REFUSE_LOGIN, Escritor(21).u8(codigo).cadena("", 20).bytes())

    fun fila(posicion: Long, total: Long, segundos: Long): ByteArray =
        fijo(Id.AC_RAGIDLE_FILA_DE_ENTRADA, Escritor(12).u32(posicion).u32(total).u32(segundos).bytes())

    fun cabeceraDePersonajes(): ByteArray = variable(Id.HC_ACCEPT_ENTER_NEO_UNION_HEADER, ByteArray(25))

    fun paginas(n: Int): ByteArray = fijo(Id.HC_CHARLIST_NOTIFY, Escritor(4).u32(n.toLong()).bytes())

    fun bloquePersonaje(gid: Long, ranura: Int, nombre: String, nivel: Int, clase: Int, mapa: String): ByteArray =
        Escritor(Leer.BLOQUE_PERSONAJE)
            .u32(gid)
            .u32(1234).u32(0) // exp
            .u32(5000) // zeny
            .u32(0).u32(0) // jobexp
            .u32(7) // nivel de clase
            .u32(0).u32(0).u32(0).u32(0).u32(0) // estados, virtue, honor
            .u16(0) // jobpoint
            .u32(100).u32(0).u32(100).u32(0) // hp, maxhp
            .u32(20).u32(0).u32(20).u32(0) // sp, maxsp
            .u16(150) // speed
            .u16(clase)
            .u16(0).u16(0).u16(0) // head, body, weapon
            .u16(nivel)
            .u16(0).u16(0).u16(0).u16(0).u16(0).u16(0).u16(0)
            .cadena(nombre, 24)
            .u8(9).u8(8).u8(7).u8(6).u8(5).u8(4)
            .u8(ranura).u8(0)
            .u16(0)
            .cadena(mapa, 16)
            .u32(0).u32(0).u32(0).u32(0)
            .u8(0)
            .bytes()

    fun listaDePersonajes(vararg bloques: ByteArray): ByteArray =
        variable(Id.HC_ACCEPT_ENTER_NEO_UNION_LIST, bloques.fold(ByteArray(0)) { a, b -> a + b })

    fun estadoDelPin(estado: Int, aid: Long): ByteArray =
        fijo(Id.HC_SECOND_PASSWD_LOGIN, Escritor(10).u32(0).u32(aid).u16(estado).bytes())

    fun mapaAsignado(gid: Long, mapa: String, ipMapa: String, puerto: Int): ByteArray =
        fijo(Id.HC_NOTIFY_ZONESVR2, Escritor(154).u32(gid).cadena(mapa, 16).u32(ip(ipMapa)).u16(puerto).cadena("", 128).bytes())

    fun entradaAceptada3(): ByteArray = fijo(Id.ZC_ACCEPT_ENTER3, ByteArray(12))

    fun pingLive(): ByteArray = fijo(Id.ZC_PING_LIVE, ByteArray(0))

    fun abate(gid: Long, mobId: Long): ByteArray = fijo(Id.ZC_RAGIDLE_ABATE, Escritor(8).u32(gid).u32(mobId).bytes())

    fun json(id: Int, texto: String): ByteArray = variable(id, texto.toByteArray(Charsets.UTF_8))

    fun cambioDeMapa(mapa: String, x: Int = 150, y: Int = 150): ByteArray =
        fijo(Id.ZC_NPCACK_MAPMOVE, Escritor(20).cadena(mapa, 16).u16(x).u16(y).bytes())

    fun cambioDeServidor(mapa: String, ip: String, puerto: Int): ByteArray =
        fijo(Id.ZC_NPCACK_SERVERMOVE2, Escritor(154).cadena(mapa, 16).u16(100).u16(100).u32(ip(ip)).u16(puerto).cadena("", 128).bytes())

    fun estado(puntos: Int, a: Atributos): ByteArray {
        val e = Escritor(42).u16(puntos)
        a.lista().forEach { e.u8(it).u8(SeguirBuild.costo(it)) }
        repeat(14) { e.u16(0) }
        return fijo(Id.ZC_STATUS, e.bytes())
    }

    fun atributoSubido(tipo: Int, ok: Int, valor: Int): ByteArray = fijo(Id.ZC_STATUS_CHANGE_ACK, Escritor(4).u16(tipo).u8(ok).u8(valor).bytes())

    fun habilidades(vararg idNivel: Pair<Int, Int>): ByteArray {
        val e = Escritor(37 * idNivel.size)
        idNivel.forEach { (id, nv) -> e.u16(id).u32(0).u16(nv).u16(0).u16(1).cadena("x", 24).u8(1) }
        return variable(Id.ZC_SKILLINFO_LIST, e.bytes())
    }

    /** La lista de habilidades con si cada una se puede subir ahora (id, nivel, subible). */
    fun habilidadesSubibles(vararg h: Triple<Int, Int, Boolean>): ByteArray {
        val e = Escritor(37 * h.size)
        h.forEach { (id, nv, sube) -> e.u16(id).u32(0).u16(nv).u16(0).u16(1).cadena("x", 24).u8(if (sube) 1 else 0) }
        return variable(Id.ZC_SKILLINFO_LIST, e.bytes())
    }

    fun habilidadSubida(id: Int, nivel: Int): ByteArray = fijo(Id.ZC_SKILLINFO_UPDATE, Escritor(9).u16(id).u16(nivel).u16(0).u16(1).u8(1).bytes())

    fun expulsion(codigo: Int): ByteArray = fijo(Id.SC_NOTIFY_BAN, Escritor(1).u8(codigo).bytes())

    fun parametro(id: Int, valor: Long): ByteArray = fijo(Id.ZC_PAR_CHANGE, Escritor(6).u16(id).u32(valor).bytes())
}

/** Una red que anota lo que se abre y se manda, y deja simular lo que llega. */
class RedFalsa : Red {
    val abiertas = ArrayList<String>()
    val enviados = ArrayList<Pair<Int, ByteArray>>()
    val cerradas = ArrayList<Int>()
    private var siguiente = 1
    var ultima = 0
        private set

    override fun abrir(url: String): Int {
        abiertas += url
        ultima = siguiente++
        return ultima
    }

    override fun enviar(conexion: Int, datos: ByteArray) {
        enviados += conexion to datos
    }

    override fun cerrar(conexion: Int) {
        cerradas += conexion
    }

    fun idsEnviados(conexion: Int = ultima): List<Int> =
        enviados.filter { it.first == conexion }.map { Lector(it.second).u16() }

    fun ultimoEnviado(): ByteArray = enviados.last().second
}
