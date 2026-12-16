package roidle.nucleo

import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Una tienda de NPC de la wiki: dónde está y qué vende (precio base). */
data class Tienda(val id: String, val nombre: String, val npc: String, val mapa: String, val x: Int, val y: Int, val items: Map<Int, Int>) {
    companion object {
        fun leer(o: JSONObject): Tienda {
            val its = o.optJSONArray("items")
            val m = LinkedHashMap<Int, Int>()
            if (its != null) for (i in 0 until its.length()) its.optJSONArray(i)?.let { m[it.getInt(0)] = it.optInt(1) }
            return Tienda(o.optString("id"), o.optString("nombre"), o.optString("npc"), o.optString("mapa"), o.optInt("x"), o.optInt("y"), m)
        }
    }
}

/** Algo visible en el mapa (NPC, jugador, monstruo) según ZC_NOTIFY_STANDENTRY11 / NEWENTRY11. */
data class Entidad(val gid: Long, val tipo: Int, val nombre: String, val x: Int, val y: Int, val especie: Int = 0) {
    /** Un NPC (como el cliente del juego: TYPE_NPC 6, TYPE_NPC2 12, TYPE_NPC_ABR 13), no un jugador ni un monstruo. */
    val esNpc: Boolean get() = tipo == 6 || tipo == 12 || tipo == 13
}

/** Paquetes de la tienda, el caminar y lo visible en el mapa (formatos del cliente del juego, packetver 20211103). */
object TiendaPaquetes {
    const val ZC_NOTIFY_MOVEENTRY11 = 0x09fd
    const val ZC_NOTIFY_STANDENTRY11 = 0x09ff
    const val ZC_NOTIFY_NEWENTRY11 = 0x09fe
    const val ZC_NOTIFY_VANISH = 0x0080
    const val ZC_NOTIFY_PLAYERMOVE = 0x0087
    const val ZC_STOPMOVE = 0x0088
    const val ZC_SELECT_DEALTYPE = 0x00c4
    const val ZC_PC_PURCHASE_ITEMLIST = 0x00c6
    const val ZC_PC_SELL_ITEMLIST = 0x00c7
    /** La lista de compra nueva (ITID, precio, con descuento, tipo, vista, ubicación: 19 bytes). */
    const val ZC_PC_PURCHASE_ITEMLIST2 = 0x0b77
    const val ZC_PC_PURCHASE_RESULT = 0x00ca
    const val ZC_PC_SELL_RESULT = 0x00cb
    const val ZC_SAY_DIALOG = 0x00b4
    const val ZC_MENU_LIST = 0x00b7
    const val CZ_REQUEST_MOVE2 = 0x035f
    const val CZ_CONTACTNPC = 0x0090
    const val CZ_ACK_SELECT_DEALTYPE = 0x00c5
    const val CZ_PC_PURCHASE_ITEMLIST = 0x00c8
    const val CZ_PC_SELL_ITEMLIST = 0x00c9
    const val CZ_CLOSE_DIALOG = 0x0146
    const val CZ_CHOOSE_MENU = 0x00b8
    /** Ponerse una pieza: índice en la mochila y dónde (máscara u32). */
    const val CZ_REQ_WEAR_EQUIP = 0x0998

    /** Posición empaquetada en 3 bytes (x 10 bits, y 10 bits, dirección 4). */
    fun leerPos(r: Lector): Pair<Int, Int> {
        val b0 = r.u8(); val b1 = r.u8(); val b2 = r.u8()
        return ((b0 shl 2) or (b1 shr 6)) to (((b1 and 0x3f) shl 4) or (b2 shr 4))
    }

    fun escribirPos(e: Escritor, x: Int, y: Int): Escritor = e.u8((x shr 2) and 0xff).u8(((x % 4) shl 6 or (y shr 4)) and 0xff).u8(((y % 16) shl 4) and 0xff)

    /** STANDENTRY11 (108 con nombre) y NEWENTRY11 (sin el byte `state`). */
    fun entidad(p: Fragmento.Paquete): Entidad {
        val r = p.lector(variable = true)
        val tipo = r.u8(); val gid = r.u32()
        r.saltar(4 + 2 + 2 + 2 + 4)
        val especie = r.u16()
        r.saltar(2 + 4 + 4 + 2 * 7 + 4 + 2 + 2 + 4 + 1 + 1 + (if (p.id == ZC_NOTIFY_MOVEENTRY11) 4 else 0))
        val (x, y) = if (p.id == ZC_NOTIFY_MOVEENTRY11) destinoEmpaquetado(r) else leerPos(r)
        r.saltar(2 + (if (p.id == ZC_NOTIFY_STANDENTRY11) 1 else 0) + 2 + 2 + 4 + 4 + 1 + 2)
        return Entidad(gid, tipo, r.restoNombre().substringBefore('#').trim(), x, y, especie)
    }

    /** ZC_NOTIFY_PLAYERMOVE: a dónde camina el personaje (destino). */
    fun destino(p: Fragmento.Paquete): Pair<Int, Int> {
        val r = p.lector(variable = false)
        r.saltar(4)
        return destinoEmpaquetado(r)
    }

    /** Movimiento visible de un actor. El registro añade el tiempo de inicio antes de MoveData. */
    fun movimientoVisible(p: Fragmento.Paquete): Pair<Long, Pair<Int, Int>> {
        val r = p.lector(variable = true)
        r.u8()
        val aid = r.u32()
        r.saltar(4 + 2 + 2 + 2 + 4 + 2 + 2 + 4 + 4 + 2 * 7 + 4 + 2 + 2 + 4 + 1 + 1 + 4)
        return aid to destinoEmpaquetado(r)
    }

    private fun destinoEmpaquetado(r: Lector): Pair<Int, Int> {
        val b = IntArray(6) { r.u8() }
        // pos2: x0 = b0<<2|b1>>6, y0 = (b1&63)<<4|b2>>4, x1 = (b3&252)>>2|(b2&15)<<6, y1 = (b3&3)<<8|b4
        val xd = ((b[3] and 0xfc) shr 2) or ((b[2] and 0x0f) shl 6)
        val yd = ((b[3] and 3) shl 8) or b[4]
        return xd to yd
    }

    /** Online.js REQUEST_ACT2: ataque continuo (acción 7), únicamente a un GID de monstruo visible. */
    fun atacar(gid: Long): ByteArray = Escritor(7).u16(0x0437).u32(gid).u8(7).bytes()
    fun habilidad(gid: Long, id: Int, nivel: Int): ByteArray = Escritor(10).u16(0x0438).u16(nivel).u16(id).u32(gid).bytes()
    fun usarObjeto(indice: Int, aid: Long): ByteArray = Escritor(8).u16(0x0439).u16(indice).u32(aid).bytes()
    /** CZ_NPC_TRADE_QUIT (0x09d4): cerrar el trato con la tienda, como el cliente al cerrar su ventana. */
    fun cerrarTrato(): ByteArray = Escritor(2).u16(0x09d4).bytes()
    fun recoger(gid: Long): ByteArray = Escritor(6).u16(0x0362).u32(gid).bytes()
    fun mover(x: Int, y: Int): ByteArray = escribirPos(Escritor(5).u16(CZ_REQUEST_MOVE2), x, y).bytes()
    fun hablar(gid: Long): ByteArray = Escritor(7).u16(CZ_CONTACTNPC).u32(gid).u8(1).bytes()
    fun elegirTrato(gid: Long, vender: Boolean): ByteArray = Escritor(7).u16(CZ_ACK_SELECT_DEALTYPE).u32(gid).u8(if (vender) 1 else 0).bytes()
    fun ponerse(indice: Int, donde: Int): ByteArray = Escritor(8).u16(CZ_REQ_WEAR_EQUIP).u16(indice).u32(donde.toLong()).bytes()
    fun cerrarDialogo(gid: Long): ByteArray = Escritor(6).u16(CZ_CLOSE_DIALOG).u32(gid).bytes()
    /**
     * Cancelar un menú de NPC sin elegir nada (v1.211): CZ_CHOOSE_MENU con 255, como el cliente del juego (`onSelectMenu`). El cliente
     * manda CZ_CLOSE_DIALOG solo tras ZC_CLOSE_DIALOG; con un menú abierto, en un servidor como rAthena cerrar el diálogo vuelve a
     * correr el menú y puede elegir su última opción.
     */
    fun cancelarMenu(gid: Long): ByteArray = Escritor(7).u16(CZ_CHOOSE_MENU).u32(gid).u8(255).bytes()

    fun comprar(lista: List<Pair<Int, Int>>): ByteArray {
        val e = Escritor(4 + 6 * lista.size).u16(CZ_PC_PURCHASE_ITEMLIST).u16(4 + 6 * lista.size)
        lista.forEach { (item, cant) -> e.u16(cant).u32(item.toLong()) }
        return e.bytes()
    }

    fun vender(lista: List<Pair<Int, Int>>): ByteArray {
        val e = Escritor(4 + 4 * lista.size).u16(CZ_PC_SELL_ITEMLIST).u16(4 + 4 * lista.size)
        lista.forEach { (indice, cant) -> e.u16(indice).u16(cant) }
        return e.bytes()
    }

    /** ZC_PC_SELL_ITEMLIST: (índice en la mochila, precio). */
    fun listaDeVenta(p: Fragmento.Paquete): List<Pair<Int, Int>> {
        val r = p.lector(variable = true)
        val l = ArrayList<Pair<Int, Int>>()
        // Como el cliente: lo que paga de verdad es el precio con Overcharge (el segundo; si viene en 0, el primero).
        while (r.restante >= 10) { val i = r.u16(); val precio = r.i32(); val conOvercharge = r.i32(); l += i to (if (conOvercharge > 0) conOvercharge else precio) }
        return l
    }

    /** ZC_PC_PURCHASE_ITEMLIST2: (objeto, precio con descuento). */
    fun listaDeCompra2(p: Fragmento.Paquete): List<Pair<Int, Int>> {
        val r = p.lector(variable = true)
        val l = ArrayList<Pair<Int, Int>>()
        while (r.restante >= 19) { val id = r.u32().toInt(); r.saltar(4); val desc = r.i32(); r.saltar(1 + 2 + 4); l += id to desc }
        return l
    }

    /** ZC_PC_PURCHASE_ITEMLIST: (objeto, precio con descuento). */
    fun listaDeCompra(p: Fragmento.Paquete): List<Pair<Int, Int>> {
        val r = p.lector(variable = true)
        val l = ArrayList<Pair<Int, Int>>()
        while (r.restante >= 13) { r.saltar(4); val desc = r.i32(); r.saltar(1); l += r.u32().toInt() to desc }
        return l
    }
}

/** Lo que el mandado necesita de la sesión. */
interface ManosDelMandado {
    val ahora: Long
    val mapaActual: String
    val posicion: Pair<Int, Int>?
    val zeny: Long
    fun entidades(): Collection<Entidad>
    fun mochila(): Mochila
    fun enviar(b: ByteArray)
    fun viajar(mapa: String)
    fun apagarBot()
    fun volverACazar(mapa: String, config: JSONObject?)
    fun linea(t: String)
    /** Por dónde se camina en [mapa]; null mientras se baja o si no se pudo (se camina a ciegas). */
    fun casillas(mapa: String): MapaDeCasillas? = null
    /** true si ya se sabe que no habrá casillas para [mapa] (falló la descarga). */
    fun sinCasillas(mapa: String): Boolean = true
    /** Guardar la config sin viajar (mandado sin vuelta: la vuelta la decide el grupo). */
    fun guardarConfig(config: JSONObject) {}
    /** Encender el bot (adentro de una praça). */
    fun encenderBot() {}
    /** ¿Se caza en [mapa]? (lo que diga la app; null = no se sabe). */
    fun esMapaDeCaza(mapa: String): Boolean? = null
}

/**
 * Va a una tienda de NPC, vende lo que [venderEsto] acepte y compra [comprar] (objeto, cantidad
 * deseada), con un tope de gasto, y vuelve a cazar a [volverA]. Como un jugador: viaja a la
 * ciudad, camina hasta estar cerca del NPC, le habla, elige vender y luego comprar.
 */
class MandadoDeTienda(
    val tienda: Tienda,
    private val venderEsto: (EnMochila) -> Boolean,
    private val comprar: List<Pair<Int, Int>>,
    private val topeDeGasto: Long,
    private val volverA: String?,
    private val configAlVolver: JSONObject?,
    /** Peso (como lo cuenta el servidor, ×10) de cada objeto, y cuánto peso se puede cargar antes de vender. */
    private val pesoDe: (Int) -> Int = { 0 },
    private val pesoLibre: Long = Long.MAX_VALUE,
    /** Vuelve a elegir la poción de HP con lo que la tienda vende de verdad (su lista y sus precios). */
    private val elegirHp: ((Tienda) -> CompraDePociones.Compra?)? = null,
    private val nombreDe: (Int) -> String = { "objeto $it" },
    /** Lo que se compra para ponérselo: (objeto, dónde va). */
    private val equipar: List<Pair<Int, Int>> = emptyList(),
    /** Si el servidor no deja ponerse algo (clase, nivel): para no volver a comprarlo. */
    private val alNoPoderPonerse: (Int) -> Unit = {},
    private val reservaZeny: Long = 0,
    private val preciosMaximos: Map<Int, Int> = emptyMap(),
    /** Cuántos de cada pila se venden (lo que pide una misión aceptada se guarda: se vende solo lo que sobra). */
    private val cuantoVender: (EnMochila) -> Int = { it.cantidad },
    /**
     * El zeny que las Pociones Compactas no tocan (v1.220; la reserva del equipo y del refino): con esto, si el peso aprieta, completa
     * la poción de HP con su Compacta ([CompraDePociones.conCompactas]). Null = solo normales.
     */
    private val reservaCompactas: Long? = null,
) {
    private var pesoVendido = 0L
    /** La config con la que vuelve: la de [configAlVolver], con la Compacta en la lista del bot si se compró (v1.220). */
    private var configDeVuelta: JSONObject? = configAlVolver

    /**
     * A quién espera para volver a cazar (v1.255; null o que devuelva null = a nadie): en una salida «arriesgada» solo por las pociones el
     * grupo del líder va junto a la tienda y vuelve junto ([TiendaEnGrupo]). Al terminar de vender y comprar espera junto al NPC, con el bot
     * apagado, como mucho [TiendaEnGrupo.ESPERA_MAX_MS].
     */
    var esperarA: (() -> String?)? = null
    /** A quién está esperando ahora (para decirlo una vez por persona). */
    private var esperandoA: String? = null
    /** Ya cerró el trato con el NPC y dijo lo que hizo (en la fase de volver). */
    private var cerrado = false
    /** No pudo terminar en el viaje del grupo (v1.257): espera a los demás como si hubiera terminado y al volver queda como fallida. */
    private var fallada = false
    /** A dónde vuelve a cazar al terminar (y con qué config): si la conexión se corta a medias, la sesión lo retoma. */
    val regreso: Pair<String, JSONObject?>? get() = volverA?.let { it to configDeVuelta }
    enum class Fase { VIAJAR, CAMINAR, HABLAR_VENDER, VENDER, HABLAR_COMPRAR, COMPRAR, EQUIPAR, VOLVER, LISTO, FALLO }

    var fase = Fase.VIAJAR
        private set
    var vendidoZ = 0L
        private set
    var comprado = 0
        private set
    private var desde = 0L
    private var esperaHasta = 0L
    private var viajePedido = 0L
    private var npc: Long = 0
    private var intentosPaso = 0
    private var ultimoPaso = 0L
    private var llegaEn = 0L
    private var precios: Map<Int, Int> = emptyMap()
    private var resumen = ArrayList<String>()

    val terminado: Boolean get() = fase == Fase.LISTO || fase == Fase.FALLO

    /** Zeny al mandar la venta o la compra: si cambia, se hizo aunque no llegue el resultado. */
    private var zenyAlPedir: Long? = null
    private var compraPendiente = emptyMap<Int,Int>()
    private var ventaPendiente = emptyMap<Int,Int>()
    private var costePendiente = 0L

    private fun pasar(m: ManosDelMandado, f: Fase) { fase = f; desde = m.ahora; intentosPaso = 0; zenyAlPedir = null
        compraPendiente=emptyMap();ventaPendiente=emptyMap();costePendiente=0L }

    /** Un viaje nuevo manda: se deja la compra sin volver (el viaje nuevo ya lleva a otro lado). */
    fun abandonar(m: ManosDelMandado, motivo: String) {
        if (terminado) return
        if (npc != 0L) m.enviar(TiendaPaquetes.cerrarTrato())
        m.linea("Tienda: dejo la compra ($motivo).")
        fase = Fase.FALLO
    }

    /** Se cortó la conexión: queda como fallida sin mandar nada (la conexión ya no está; el regreso lo retoma la sesión). */
    fun cortar() { if (!terminado) fase = Fase.FALLO }

    private fun fallar(m: ManosDelMandado, motivo: String) {
        if (npc != 0L) { m.enviar(TiendaPaquetes.cerrarTrato()); npc = 0 }
        // En el viaje del grupo (v1.257) no vuelve solo: espera a los que siguen comprando y vuelven juntos (como mucho 90 s), como al
        // terminar bien. Antes volvía apenas fallaba y, si no era el tanque, cazaba sin él en el mapa del mini jefe.
        if (volverA != null && esperarA != null) {
            m.linea("Tienda: no pude terminar ($motivo); vuelvo con el grupo.")
            fallada = true; cerrado = true
            pasar(m, Fase.VOLVER)
            return
        }
        m.linea("Tienda: no pude terminar ($motivo). Vuelvo a cazar.")
        fase = Fase.FALLO
        volverA?.let { m.volverACazar(it, configDeVuelta) } ?: configDeVuelta?.let { m.guardarConfig(it) }
    }

    fun tic(m: ManosDelMandado) {
        if (desde == 0L) { desde = m.ahora; m.linea("Tienda: voy a ${tienda.nombre} (${tienda.mapa} ${tienda.x},${tienda.y}) a vender y comprar."); m.apagarBot() }
        if (m.ahora - desde > 90_000 && fase != Fase.VOLVER && !terminado) { fallar(m, "se tardó demasiado en ${fase.name.lowercase()}"); return }
        when (fase) {
            Fase.VIAJAR -> {
                if (m.mapaActual == tienda.mapa) { pasar(m, Fase.CAMINAR); return }
                if (m.ahora - viajePedido > 20_000) { viajePedido = m.ahora; m.viajar(tienda.mapa) }
            }
            Fase.CAMINAR -> caminar(m)
            Fase.HABLAR_VENDER, Fase.HABLAR_COMPRAR -> if (m.ahora - desde > 6_000) fallar(m, "el NPC no abrió la tienda")
            Fase.VENDER, Fase.COMPRAR -> {
                // Este servidor no siempre manda el resultado: el zeny dice si salió (sube al vender, baja al comprar).
                val z = zenyAlPedir
                when {
                    z != null && fase == Fase.VENDER && ventaPendiente.isNotEmpty() &&
                        m.zeny-z == vendidoZ && ventaPendiente.all{(i,n)->(m.mochila().objeto(i)?.cantidad ?: 0)<=n} -> {
                        m.linea("Tienda: venta confirmada por inventario y saldo."); alVender(m,0) }
                    z != null && fase == Fase.COMPRAR && compraPendiente.isNotEmpty() &&
                        z-m.zeny == costePendiente && compraPendiente.all{(id,n)->m.mochila().cantidad(id)>=n} -> {
                        m.linea("Tienda: compra confirmada por inventario y saldo."); alComprar(m,0) }
                    z == null && fase == Fase.COMPRAR && cambioDirecto && !rehablado && m.ahora - desde > 4_000 -> {
                        // No llegó la lista con el cambio directo: se cierra y se le habla otra vez.
                        rehablado = true; cambioDirecto = false
                        m.linea("Tienda: la lista de compra no llegó; le hablo otra vez al NPC.")
                        m.enviar(TiendaPaquetes.cerrarDialogo(npc))
                        m.enviar(TiendaPaquetes.hablar(npc))
                        pasar(m, Fase.HABLAR_COMPRAR)
                    }
                    m.ahora - desde > 8_000 -> fallar(m, if(z==null) "la tienda no mandó su lista de ${if(fase==Fase.VENDER) "venta" else "compra"}" else "operación sin confirmación; no se repite ni se inicia otra compra")
                }
            }
            Fase.EQUIPAR -> equiparTic(m)
            Fase.VOLVER -> {
                if (!cerrado) {
                    cerrado = true
                    if (npc != 0L) { m.enviar(TiendaPaquetes.cerrarTrato()); npc = 0 }
                    m.linea("Tienda: listo" + (if (resumen.isNotEmpty()) ": " + resumen.joinToString(" · ") else "") + ".")
                }
                // Vuelve junto con el grupo (v1.255): espera a los que siguen comprando, como mucho [TiendaEnGrupo.ESPERA_MAX_MS].
                val falta = if (volverA != null && m.ahora - desde < TiendaEnGrupo.ESPERA_MAX_MS) esperarA?.invoke() else null
                if (falta != null) {
                    if (falta != esperandoA) { esperandoA = falta; m.linea("Tienda: espero a $falta para volver juntos a cazar.") }
                    return
                }
                if (esperandoA != null) m.linea(if (m.ahora - desde >= TiendaEnGrupo.ESPERA_MAX_MS)
                    "Tienda: esperé ${TiendaEnGrupo.ESPERA_MAX_MS / 1000} s a $esperandoA; vuelvo a cazar." else "Tienda: ya terminaron todos; vuelvo a cazar.")
                // Terminada antes de volver: la vuelta es un viaje nuevo y no debe soltar esta compra como «a medias». La que no pudo terminar
                // en el viaje del grupo queda como fallida (las compras de equipo se reintentan en 1 h).
                fase = if (fallada) Fase.FALLO else Fase.LISTO
                volverA?.let { m.volverACazar(it, configDeVuelta) } ?: configDeVuelta?.let { m.guardarConfig(it) }
            }
            Fase.LISTO, Fase.FALLO -> Unit
        }
    }

    private fun distancia(a: Pair<Int, Int>, x: Int, y: Int) = max(abs(a.first - x), abs(a.second - y))

    private var avisoPos = false
    private var fallosSeguidos = 0
    private var pasoPedido = 0L
    private var pasoConfirmado = true

    private fun caminar(m: ManosDelMandado) {
        val pos = m.posicion ?: return
        if (m.ahora < llegaEn) return
        if (!avisoPos) { avisoPos = true; m.linea("Tienda: estoy en ${tienda.mapa} ${pos.first},${pos.second}; el NPC está en ${tienda.x},${tienda.y} (${distancia(pos, tienda.x, tienda.y)} casillas).") }
        if (distancia(pos, tienda.x, tienda.y) <= 7) {
            // Solo NPCs: un jugador parado junto a la tienda no es a quien hablarle.
            val n = m.entidades().filter { it.esNpc && distancia(it.x to it.y, tienda.x, tienda.y) <= 4 }
                .minByOrNull { (if (nombreParecido(it.nombre)) 0 else 100) + distancia(it.x to it.y, tienda.x, tienda.y) }
            if (n == null) { if (m.ahora - desde > 8_000) fallar(m, "no veo al NPC ${tienda.npc} cerca de ${tienda.x},${tienda.y}"); return }
            npc = n.gid
            m.linea("Tienda: hablo con ${n.nombre.ifBlank { tienda.npc }}.")
            m.enviar(TiendaPaquetes.hablar(npc))
            pasar(m, Fase.HABLAR_VENDER)
            return
        }
        if (m.ahora - ultimoPaso < 2_500) return
        val cas = m.casillas(tienda.mapa)
        if (cas == null && !m.sinCasillas(tienda.mapa) && m.ahora - desde < 25_000) return // se está bajando el mapa
        if (cas != null) { caminarConMapa(m, pos, cas); return }
        // Sin mapa de casillas: un tramo de hasta 12 casillas hacia el NPC; si el anterior no avanzó, se desvía a un lado.
        intentosPaso++
        if (intentosPaso > 12) { fallar(m, "no encontré camino hasta el NPC"); return }
        val dx = tienda.x - pos.first; val dy = tienda.y - pos.second
        val d = sqrt((dx * dx + dy * dy).toDouble()).coerceAtLeast(1.0)
        val tramo = minOf(12.0, d - 3)
        var tx = pos.first + (dx / d * tramo).roundToInt(); var ty = pos.second + (dy / d * tramo).roundToInt()
        if (intentosPaso % 3 == 0) { tx += (-dy / d * 6).roundToInt(); ty += (dx / d * 6).roundToInt() }
        ultimoPaso = m.ahora
        m.enviar(TiendaPaquetes.mover(tx, ty))
    }

    private var caminoAvisado = false

    /** Con el mapa de casillas: el camino real hasta el NPC, en tramos cortos que el servidor acepta. */
    private fun caminarConMapa(m: ManosDelMandado, pos: Pair<Int, Int>, cas: MapaDeCasillas) {
        if (pasoPedido > 0 && !pasoConfirmado) fallosSeguidos++
        if (fallosSeguidos >= 6) { fallar(m, "el servidor no me deja caminar desde ${pos.first},${pos.second} (6 pasos sin respuesta)"); return }
        val camino = Camino.buscar(cas, pos, tienda.x to tienda.y, cerca = 3)
        if (camino == null) { fallar(m, "no hay camino en el mapa desde ${pos.first},${pos.second} hasta ${tienda.x},${tienda.y}"); return }
        if (!caminoAvisado) { caminoAvisado = true; m.linea("Tienda: camino de ${camino.size} casillas hasta el NPC.") }
        if (camino.isEmpty()) { llegaEn = m.ahora + 300; return }
        val largo = if (fallosSeguidos == 0) 10 else maxOf(2, 10 - 2 * fallosSeguidos)
        val (tx, ty) = camino[minOf(largo, camino.size) - 1]
        ultimoPaso = m.ahora; pasoPedido = m.ahora; pasoConfirmado = false
        m.enviar(TiendaPaquetes.mover(tx, ty))
    }

    private fun nombreParecido(n: String): Boolean {
        val a = sinAcentos(n); val b = sinAcentos(tienda.npc)
        return a.isNotBlank() && b.isNotBlank() && (a.contains(b) || b.contains(a) || a.split(" ").any { it.length > 3 && b.contains(it) })
    }

    /** El servidor confirmó que el personaje camina: se espera a que llegue. */
    fun alCaminar(m: ManosDelMandado, distanciaCasillas: Int) {
        llegaEn = m.ahora + distanciaCasillas * 160L + 400; intentosPaso = 0
        pasoConfirmado = true; fallosSeguidos = 0
    }

    fun alElegirTrato(m: ManosDelMandado, gid: Long) {
        if (gid != npc) return
        when (fase) {
            Fase.HABLAR_VENDER -> { m.enviar(TiendaPaquetes.elegirTrato(npc, vender = true)); pasar(m, Fase.VENDER) }
            Fase.HABLAR_COMPRAR -> { m.enviar(TiendaPaquetes.elegirTrato(npc, vender = false)); pasar(m, Fase.COMPRAR) }
            else -> Unit
        }
    }

    fun alListaDeVenta(m: ManosDelMandado, lista: List<Pair<Int, Int>>) {
        if (fase != Fase.VENDER || zenyAlPedir != null) return
        val mo = m.mochila()
        val venta = lista.distinctBy { it.first }.mapNotNull { (i, precio) -> mo.objeto(i)?.takeIf { !it.equipado && it.cantidad>0 && precio>0 && venderEsto(it) }
            ?.let { o -> minOf(o.cantidad, cuantoVender(o)).coerceAtMost(65535).takeIf { it > 0 }?.let { n -> Triple(i, n, precio) } } }
        if (venta.isEmpty()) { m.linea("Tienda: nada que vender."); siguienteCompra(m); return }
        vendidoZ = venta.sumOf { it.second.toLong() * it.third }
        pesoVendido = venta.sumOf { v -> (mo.objeto(v.first)?.let { pesoDe(it.itemId) } ?: 0).toLong() * v.second }
        m.linea("Tienda: vendo ${venta.size} tipos de objeto por ≈ ${"%,d".format(vendidoZ)} z.")
        zenyAlPedir = m.zeny; desde = m.ahora
        ventaPendiente=venta.associate{v->v.first to ((mo.objeto(v.first)?.cantidad ?: 0)-v.second)}
        m.enviar(TiendaPaquetes.vender(venta.map { it.first to it.second }))
    }

    fun alVender(m: ManosDelMandado, resultado: Int) {
        if (fase != Fase.VENDER || zenyAlPedir == null) return
        if (resultado == 0) resumen += "vendí por ≈ ${"%,d".format(vendidoZ)} z" else { pesoVendido=0; vendidoZ=0; m.linea("Tienda: la venta no se hizo (código $resultado).") }
        siguienteCompra(m)
    }

    /** true si se pasó de vender a comprar sin volver a hablarle (como el cliente: «el otro lado» de la tienda). */
    private var cambioDirecto = false
    private var rehablado = false

    private fun siguienteCompra(m: ManosDelMandado) {
        if (comprar.none { it.second > 0 }) { pasar(m, Fase.VOLVER); return }
        m.enviar(TiendaPaquetes.elegirTrato(npc, vender = false))
        pasar(m, Fase.COMPRAR)
        cambioDirecto = true
    }

    /** Mientras se habla con la tienda: paquetes que la app no conoce, para saber qué contestó el servidor. */
    val enTienda: Boolean get() = fase == Fase.HABLAR_VENDER || fase == Fase.VENDER || fase == Fase.HABLAR_COMPRAR || fase == Fase.COMPRAR

    fun alListaDeCompra(m: ManosDelMandado, lista: List<Pair<Int, Int>>) {
        if (fase != Fase.COMPRAR || zenyAlPedir != null) return
        precios = lista.toMap()
        var presupuesto = minOf(topeDeGasto, (m.zeny - reservaZeny).coerceAtLeast(0))
        var peso = if (pesoLibre == Long.MAX_VALUE) Long.MAX_VALUE else pesoLibre + pesoVendido
        // La poción de HP se elige otra vez con la lista real: la de la wiki puede no estar o costar otra cosa.
        var porHoraHp = 0.0
        val deseado = comprar.map { (item, quiero) ->
            if (item in Pociones.CURA && elegirHp != null) {
                val real = elegirHp.invoke(tienda.copy(items = precios))
                if (real != null) porHoraHp = real.porHora
                if (real != null && real.id != item) {
                    m.linea("Tienda: ${if (item in precios) "con los precios de la tienda conviene" else "esta tienda no vende ${nombreDe(item)}; compro"} ${nombreDe(real.id)} (${precios[real.id]} z).")
                    real.id to real.cantidad
                } else item to quiero
            } else item to quiero
        }
        val compra = ArrayList<Pair<Int, Int>>()
        val porQueNo = ArrayList<String>()
        val presupuestoInicial = presupuesto
        for ((item, quiero) in deseado.groupBy { it.first }.map { (id,ls)->id to (ls.maxOf { it.second }) }) {
            val precio = precios[item]
            if (precio == null || precio <= 0) { porQueNo += "${nombreDe(item)}: la tienda no la vende"; continue }
            if (preciosMaximos[item]?.let { precio > it } == true) { porQueNo += "${nombreDe(item)}: precio real $precio supera el autorizado"; continue }
            val tengo = m.mochila().cantidad(item)
            // v1.220: si el peso no deja llevar normales ni para 20 min de caza, completa con su Compacta (sin tocar la reserva).
            val compacta = Pociones.COMPACTA[item]?.takeIf { reservaCompactas != null && peso != Long.MAX_VALUE && (precios[it] ?: 0) > 0 }
            if (compacta != null && reservaCompactas != null) {
                val tengoC = m.mochila().cantidad(compacta)
                // Con lo que ya se compra en esta vuelta (una pieza de equipo, la poción de SP) descontado del zeny.
                val tope = minOf(presupuesto / 2, (m.zeny - (presupuestoInicial - presupuesto) - reservaCompactas).coerceAtLeast(0))
                val mezcla = CompraDePociones.conCompactas(item, compacta, quiero - tengo - tengoC, porHoraHp, peso.coerceAtLeast(0), presupuesto, tope, precios, pesoDe)
                if (mezcla != null) {
                    val (n, c) = mezcla
                    val pc = precios.getValue(compacta)
                    m.linea("Tienda: con el peso libre no llevo ${nombreDe(item)} ni para 20 min de caza: completo con $c × ${nombreDe(compacta)} " +
                        "(pesa ${pesoDe(compacta) / 10.0} en vez de ${pesoDe(item) / 10.0}; $pc z en vez de $precio z).")
                    if (n > 0) { compra += item to n; presupuesto -= n.toLong() * precio; peso -= n.toLong() * pesoDe(item) }
                    compra += compacta to c; presupuesto -= c.toLong() * pc; peso -= c.toLong() * pesoDe(compacta)
                    // El bot toma solo las 6 primeras de su lista: la Compacta justo después de la normal, para que la beba.
                    configDeVuelta = configDeVuelta?.let { EditarConfig.conPocion(it, "pocoesHp", item, compacta) }
                    continue
                }
            }
            val porPeso = pesoDe(item).takeIf { it > 0 && peso != Long.MAX_VALUE }?.let { (peso.coerceAtLeast(0) / it).coerceAtMost(Int.MAX_VALUE.toLong()).toInt() } ?: Int.MAX_VALUE
            val porZeny = (presupuesto / precio).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
            val cant = minOf(quiero - tengo, porZeny, porPeso, 65535) // cantidad u16 del protocolo
            if (cant <= 0) {
                porQueNo += "${nombreDe(item)}: " + when {
                    quiero - tengo <= 0 -> "ya tienes $tengo (querías $quiero)"
                    porZeny <= 0 -> "no alcanza el zeny (quedan ${"%,d".format(presupuesto)} z del tope, cuesta $precio z)"
                    else -> "no cabe en la mochila (peso libre ${maxOf(0L, peso) / 10}, pesa ${pesoDe(item) / 10.0} c/u)"
                }
                continue
            }
            if (cant < quiero - tengo) porQueNo += "${nombreDe(item)}: solo $cant de ${quiero - tengo} (" + (if (cant == porZeny) "zeny" else "peso") + ")"
            compra += item to cant; presupuesto -= cant.toLong() * precio
            if (peso != Long.MAX_VALUE) peso -= cant.toLong() * pesoDe(item)
        }
        if (porQueNo.isNotEmpty()) m.linea("Tienda: " + porQueNo.joinToString(" · ") + ".")
        if (compra.isEmpty()) {
            m.linea("Tienda: no compro nada. La tienda vende: " + precios.entries.take(12).joinToString(", ") { "${nombreDe(it.key)} ${it.value} z" } + ".")
            pasar(m, Fase.VOLVER); return
        }
        comprado = compra.sumOf { it.second }
        m.linea("Tienda: compro " + compra.joinToString(", ") { "${it.second} × ${nombreDe(it.first)} (${precios[it.first]} z)" } + ".")
        zenyAlPedir = m.zeny; desde = m.ahora
        compraPendiente=compra.associate{(id,n)->id to (m.mochila().cantidad(id)+n)}
        costePendiente=compra.sumOf{(id,n)->n.toLong()*precios.getValue(id)}
        m.enviar(TiendaPaquetes.comprar(compra))
    }

    fun alComprar(m: ManosDelMandado, resultado: Int) {
        if (fase != Fase.COMPRAR || zenyAlPedir == null) return
        when (resultado) {
            0 -> resumen += "compré $comprado"
            1 -> m.linea("Tienda: no alcanzó el zeny para la compra.")
            2 -> m.linea("Tienda: la compra pesaba demasiado.")
            else -> m.linea("Tienda: la compra no se hizo (código $resultado).")
        }
        pasar(m, if (resultado == 0 && equipar.isNotEmpty()) Fase.EQUIPAR else Fase.VOLVER)
    }

    /** Por cada pedido de [equipar] (por su posición: puede haber dos del mismo objeto, como dos accesorios iguales). */
    private val pedidoPonerse = HashMap<Int, Long>()
    private val indicePedido = HashMap<Int, Int>()
    private val terminados = HashSet<Int>()

    private fun equiparTic(m: ManosDelMandado) {
        val mo = m.mochila().todo()
        for ((n, par) in equipar.withIndex()) {
            val (id, donde) = par
            if (n in terminados) continue
            val idx = indicePedido[n]
            // Ya puesta: la copia que se pidió (por su lugar en la mochila) o, si es una sola, cualquiera puesta.
            if ((idx != null && mo.any { it.indice == idx && it.equipado }) ||
                (idx == null && equipar.count { it.first == id } == 1 && mo.any { it.itemId == id && it.equipado } && mo.none { it.itemId == id && !it.equipado })) {
                terminados += n; resumen += "me puse ${nombreDe(id)}"; m.linea("Tienda: me puse ${nombreDe(id)}."); continue
            }
            if (idx == null) {
                val o = mo.firstOrNull { it.itemId == id && !it.equipado && it.indice !in indicePedido.values }
                if (o == null) {
                    if (m.ahora - desde > 8_000) { terminados += n; m.linea("Tienda: no encontré ${nombreDe(id)} en la mochila para ponérmelo.") }
                    return
                }
                indicePedido[n] = o.indice; pedidoPonerse[n] = m.ahora
                m.enviar(TiendaPaquetes.ponerse(o.indice, donde))
                return
            }
            if (m.ahora - (pedidoPonerse[n] ?: m.ahora) > 6_000) {
                terminados += n; alNoPoderPonerse(id)
                m.linea("Tienda: el servidor no me dejó ponerme ${nombreDe(id)} (clase, nivel o lugar); no la vuelvo a comprar.")
            }
            return // de una en una
        }
        pasar(m, Fase.VOLVER)
    }

    /** El NPC abrió un diálogo en vez de la tienda: no se maneja, se cierra y se vuelve. */
    fun alDialogo(m: ManosDelMandado) {
        if (fase == Fase.HABLAR_VENDER || fase == Fase.HABLAR_COMPRAR) { m.enviar(TiendaPaquetes.cerrarDialogo(npc)); fallar(m, "el NPC abrió un diálogo en lugar de la tienda") }
    }
}

/**
 * Qué pociones comprar y cuántas. HP: la más barata por punto de HP entre las que la tienda vende y
 * que curan al menos el 10 % de tu HP y 2 s del daño que recibes (para no beber a cada rato), y no
 * más del 60 % (para no desperdiciar). SP: Poción Azul cuando el motor usa habilidades y tu SP no
 * alcanza para todos los abates. Cantidad: lo que se gasta en 1,5 h, entre 30 y 300 (HP) o hasta 200 (SP).
 */
object CompraDePociones {
    /**
     * Lo más que compra de pociones de HP en un viaje a la tienda: las de 1,5 h de caza, entre 30 y esto. Con lo que tarda en volver (como
     * mucho cada 10 min), da el tope de pociones por hora de una salida a un mini jefe ([PlanDeFarmeo.TOPE_POCIONES_HORA], v1.248).
     */
    const val TANDA_MAX = 300

    /** [porHora]: cuántas de [id] bebe por hora (0 = no se sabe); con eso la tienda decide si completa con Compactas (v1.220). */
    data class Compra(val id: Int, val cantidad: Int, val razon: String, val porHora: Double = 0.0)

    /** [extraPct]: lo que suman a cada poción sus habilidades ([Luchador.curaPocionPct]). */
    fun hp(tienda: Tienda, hpMax: Int, vit: Int, hpPorHora: Double, danoPorSeg: Double, extraPct: Int = 0, nombre: (Int) -> String): Compra? {
        val bono = Pociones.bono(vit, extraPct)
        val candidatas = tienda.items.filter { (id, precio) -> id in Pociones.CURA && id < 9_000_000 && precio > 0 }.map { (id, precio) -> Triple(id, Pociones.CURA.getValue(id) * bono, precio) }
        if (candidatas.isEmpty()) return null
        // El tamaño justo para su HP: entre el 12 % y el 40 % de su HP máximo, y al menos lo que le pegan en 2 s.
        val r = Pociones.rango(hpMax, danoPorSeg * 2)
        val minimo = r.start
        val buenas = candidatas.filter { it.second in r }
        val p = buenas.minByOrNull { it.third / it.second }
            ?: candidatas.filter { it.second >= minimo }.minByOrNull { it.second }
            ?: candidatas.maxByOrNull { it.second }!!
        val cant = (if (hpPorHora > 0) Math.ceil(hpPorHora * 1.5 / p.second).toInt() else 0).coerceIn(30, TANDA_MAX)
        return Compra(p.first, cant, "${nombre(p.first)}: cura ~${p.second.toInt()} HP por ${p.third} z (${"%.1f".format(p.second / p.third)} HP/z)" +
            (if (buenas.isEmpty()) "" else "; la más barata que cura lo suficiente para tu HP y el daño del mapa"), maxOf(0.0, hpPorHora) / p.second)
    }

    /**
     * Con menos de estas pociones el personaje vuelve a la tienda: las de 20 min de caza, 8 como mínimo (lo mismo que miran
     * ServicioCaza y Acompanante para ir a reponer).
     */
    fun umbralDeViaje(porHora: Double): Int = maxOf(8, (porHora / 3).toInt())

    /**
     * Las Pociones Compactas cuando el peso aprieta (v1.220; guía «Poções»: curan lo mismo y pesan mucho menos, pero cuestan más:
     * «Vale a pena quando o peso é o problema»). Cuestan de 6 a 10 veces más por HP y el viaje a la tienda es corto, así que solo
     * entran cuando con las normales que caben en [libre] (peso ×10) el personaje volvería a la tienda en menos de 20 min de caza
     * (lo de [umbralDeViaje] a [porHora]). Entonces completa hasta 30 min de caza, con todas las normales que quepan junto a
     * ellas: la mezcla más barata. En Compactas gasta como mucho [topeCompactas]; con todo, no más de [presupuesto].
     *
     * [falta]: cuántas quiere todavía (lo de 1,5 h menos lo que lleva). Devuelve (normales, compactas), o null si no hacen falta o
     * no se pueden pagar: entonces compra solo normales, como siempre.
     */
    fun conCompactas(normal: Int, compacta: Int, falta: Int, porHora: Double, libre: Long, presupuesto: Long, topeCompactas: Long,
                     precios: Map<Int, Int>, peso: (Int) -> Int): Pair<Int, Int>? {
        val pN = precios[normal]?.toLong() ?: return null
        val pC = precios[compacta]?.toLong() ?: return null
        val wN = peso(normal).toLong(); val wC = peso(compacta).toLong()
        if (pN <= 0 || pC <= 0 || wN <= 0 || wC <= 0 || wC >= wN || porHora <= 0 || falta <= 0 || libre <= 0) return null
        val caben = minOf(libre / wN, falta.toLong(), presupuesto / pN).toInt()
        // Las de 20 min de caza: con menos, volvería a la tienda enseguida. Si las normales llegan (o es todo lo que falta), como siempre.
        if (caben >= minOf(falta, umbralDeViaje(porHora))) return null
        val objetivo = minOf(falta, maxOf(umbralDeViaje(porHora), Math.ceil(porHora / 2).toInt()))
        // La mezcla más barata que llega al objetivo: las Compactas justas para que lo demás quepa en normales. Si no llega, las más.
        var mejor: Pair<Int, Int>? = null
        for (total in objetivo downTo caben + 1) {
            val c = maxOf(1L, Math.ceil((total * wN - libre).toDouble() / (wN - wC)).toLong()).coerceAtMost(total.toLong()).toInt()
            val n = total - c
            if (n * wN + c * wC > libre) continue
            if (c * pC > topeCompactas || n * pN + c * pC > presupuesto) continue
            mejor = n to c
            break
        }
        return mejor
    }

    /**
     * SP para quien apoya (cura y buffs): su gasto no lo cuenta la estrategia de ataque. Lo de ~8 veces su SP máximo
     * (entre 40 y 150), la más barata que la tienda venda.
     */
    /** La poción de SP del tamaño justo para [spMax] (12–40 % de su SP) y, entre esas, la de más SP por zeny; si ninguna, la más grande. */
    fun spJusta(tienda: Tienda, spMax: Int): Int? {
        val venta = tienda.items.filter { (id, precio) -> id in Pociones.SP && id < 9_000_000 && precio > 0 }
        if (venta.isEmpty()) return null
        val r = Pociones.rango(spMax)
        return (venta.filter { Pociones.SP.getValue(it.key).toDouble() in r }.ifEmpty { null }
            ?.minByOrNull { it.value.toDouble() / Pociones.SP.getValue(it.key) }
            ?: venta.maxByOrNull { Pociones.SP.getValue(it.key) }!!).key
    }

    /** La reserva de SP sigue siendo necesaria aunque la rotación esté temporalmente en básico. */
    fun faltaSp(cfg: org.json.JSONObject?, apoyo: Boolean, sp: Long?, max: Int, mochila: List<EnMochila>): Boolean {
        if (sp == null || max <= 0 || sp !in 0L..max.toLong()) return false
        val usa = apoyo || cfg?.optBoolean("curaComoAtaque") == true || LecturaCombate.ataques(cfg, incluirPausados = true).isNotEmpty()
        if (!usa) return false
        val disponibles = mochila.filter { it.itemId in Pociones.SP && it.cantidad > 0 }.sumOf { it.cantidad.toLong() }
        return disponibles < 10 && (apoyo || sp * 100 <= max.toLong() * 30)
    }

    /** Reserva moderada de recuperación; no presupone un coste por habilidad que no se midió. */
    fun spReserva(tienda: Tienda, spMax: Int, nombre: (Int) -> String): Compra? {
        if (spMax <= 0) return null
        val id = spJusta(tienda, spMax) ?: return null
        val cant = Math.ceil(spMax * 3.0 / Pociones.SP.getValue(id)).toInt().coerceIn(10, 60)
        return Compra(id, cant, "${nombre(id)}: reserva para recuperar SP y reanudar habilidades")
    }

    fun spApoyo(tienda: Tienda, spMax: Int, nombre: (Int) -> String): Compra? {
        val id = spJusta(tienda, spMax) ?: return null
        val cant = Math.ceil(maxOf(spMax, 100) * 8.0 / Pociones.SP.getValue(id)).toInt().coerceIn(40, 150)
        return Compra(id, cant, "${nombre(id)}: SP para curar y dar buffs al grupo")
    }

    fun sp(tienda: Tienda, estrategia: Estrategia?, nombre: (Int) -> String, spMax: Int = 0): Compra? {
        val e = estrategia ?: return null
        if (!e.usarHabilidades || e.alcanzaSp >= 0.95 || e.alcanzaSp <= 0) return null
        // También del tamaño justo para su SP (antes, la primera que vendiera la tienda).
        val id = spJusta(tienda, spMax) ?: return null
        val completo = e.spPorHora / e.alcanzaSp
        val falta = completo * (1 - e.alcanzaSp)
        val cant = Math.ceil(falta * 1.5 / Pociones.SP.getValue(id)).toInt().coerceIn(0, 200)
        if (cant <= 0) return null
        return Compra(id, cant, "${nombre(id)}: para usar ${e.habilidad?.nombre ?: "la habilidad"} con todos los monstruos (tu SP solo alcanza para el ${(e.alcanzaSp * 100).toInt()}%)")
    }
}

