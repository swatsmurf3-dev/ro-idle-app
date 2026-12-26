package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * La plaza de Prontera del juego, para probar un viaje entero a la forja (v1.383): la Kafra con su almacén, el NPC Purificar Mineral y el refinador, el
 * bot que se enciende y se apaga y los viajes. Contesta cada pedido de la sesión como el servidor y lleva lo suyo aparte: la mochila, el almacén, el zeny
 * y el diálogo abierto. Con un diálogo sin cerrar, hablarle a otro NPC no hace nada: queda en [ignorados]. Y el diálogo se cierra solo cuando el NPC ya se
 * despidió (como en rAthena, donde un «cerrar» antes de tiempo solo hace seguir al NPC).
 */
class ServidorDeForjaFalso(private val mapaDeCaza: String, var zeny: Long) {
    data class Pieza(val indice: Int, val itemId: Int, var cantidad: Int, var puesto: Long = 0L, var refino: Int = 0, val equipo: Boolean = false)

    val mochila = ArrayList<Pieza>()
    val almacen = ArrayList<Pieza>()
    var mapa = mapaDeCaza
    var bot = true
    /** El NPC cuyo diálogo sigue abierto, y si ya se despidió (espera que se lo cierren). */
    var hablaCon = 0L
        private set
    private var despedido = false
    /** El purificador se despide más tarde que los minerales: queda en [tarde] hasta que la prueba lo entregue. */
    var despedidaTarde = false
    private val tarde = ArrayList<Long>()
    val ignorados = ArrayList<Long>()
    /** Con quién habló, en orden: «Kafra», «Purificar», «Refino». */
    val visitas = ArrayList<String>()
    /** Los intentos: objeto, de qué refino, a cuál quedó. */
    val intentos = ArrayList<Triple<Int, Int, Int>>()
    val viajes = ArrayList<String>()
    /** A qué refino queda la pieza desde ese refino (por defecto, sube). */
    var suerte: (Int) -> Int = { it + 1 }
    /** El purificador hace su trabajo; si no, cierra el diálogo sin nada. */
    var purifica = true
    /** La forja se abre al hablarle al refinador. */
    var forjaAbre = true
    /** Deja viajar a Prontera; si no, el pedido no se contesta. */
    var dejaIr = true
    private var ventana = false
    private var elegida = -1

    fun suelto(id: Int) = mochila.filter { it.itemId == id && it.puesto == 0L }.sumOf { it.cantidad }
    fun guardado(id: Int) = almacen.filter { it.itemId == id }.sumOf { it.cantidad }

    /** La mochila entera, como llega al entrar a un mapa. */
    fun listas(): ByteArray = lista(0, mochila)

    private fun lista(tipo: Int, cuales: List<Pieza>): ByteArray {
        val otros = cuales.filter { !it.equipo }
        val e = Escritor(1 + 34 * otros.size).u8(tipo)
        otros.forEach { o -> e.u16(o.indice).u32(o.itemId.toLong()).u8(3).u16(o.cantidad).u32(0).u32(0).u32(0).u32(0).u32(0).u32(0).u8(0) }
        val eq = cuales.filter { it.equipo }
        val q = Escritor(1 + 68 * eq.size).u8(tipo)
        eq.forEach { o ->
            q.u16(o.indice).u32(o.itemId.toLong()).u8(5).u32(o.puesto).u32(o.puesto)
            repeat(4) { q.u32(0) }
            q.u32(0).u16(0).u16(0).u8(0).crudo(ByteArray(25)).u8(o.refino).u8(0).u8(1)
        }
        return ServidorFalso.variable(Id.ZC_SPLIT_ITEMLIST_NORMAL, e.bytes()) + ServidorFalso.variable(Id.ZC_SPLIT_ITEMLIST_EQUIP2, q.bytes())
    }

    private fun npc(gid: Long, nombre: String, x: Int, y: Int): ByteArray {
        val e = Escritor(104).u8(6).u32(gid).u32(0)
        repeat(59 - 9) { e.u8(0) }
        TiendaPaquetes.escribirPos(e, x, y)
        e.u8(0).u8(0).u8(0).u16(0).u16(0).u32(0).u32(0).u8(0).u16(0).cadena(nombre, 24)
        return ServidorFalso.variable(TiendaPaquetes.ZC_NOTIFY_STANDENTRY11, e.bytes())
    }

    private fun texto(id: Int, gid: Long, t: String): ByteArray {
        val b = t.toByteArray(Charsets.UTF_8) + 0
        return ServidorFalso.variable(id, Escritor(4 + b.size).u32(gid).crudo(b).bytes())
    }

    fun despedida(gid: Long): ByteArray { despedido = true; return ServidorFalso.fijo(0x00b6, Escritor(4).u32(gid).bytes()) }

    /** Los NPC que se despiden tarde: se entregan con [despedida]. */
    fun quienesTarde(): List<Long> = tarde.toList().also { tarde.clear() }

    /** Se cortó la conexión: el servidor suelta el diálogo y la ventana de la forja. */
    fun cortada() { hablaCon = 0L; despedido = false; ventana = false; tarde.clear() }

    private fun habla(gid: Long) { hablaCon = gid; despedido = false }

    private fun recibe(id: Int, n: Int): ByteArray {
        val ya = mochila.firstOrNull { it.itemId == id && it.puesto == 0L && !it.equipo }
        val p = ya ?: Pieza((mochila.maxOfOrNull { it.indice } ?: 1) + 1, id, 0).also { mochila += it }
        p.cantidad += n
        val e = Escritor(69).u16(Id.ZC_ITEM_PICKUP_ACK7).u16(p.indice).u16(n).u32(id.toLong()).u8(1).u8(0).u8(0)
        repeat(4) { e.u32(0) }
        e.u32(0).u8(3).u8(0).u32(0).u16(0)
        repeat(5) { e.u16(0).u16(0).u8(0) }
        return e.u8(0).u16(0).bytes()
    }

    /** Se gastan o se guardan [n] de la pila [p]. */
    private fun pierde(p: Pieza, n: Int): ByteArray {
        p.cantidad -= n
        if (p.cantidad <= 0) mochila -= p
        return ServidorFalso.fijo(Id.ZC_DELETE_ITEM_FROM_BODY, Escritor(6).u16(0).u16(p.indice).u16(n).bytes())
    }

    private fun pierde(id: Int, n: Int): List<ByteArray> {
        var faltan = n
        return mochila.filter { it.itemId == id && it.puesto == 0L }.toList().mapNotNull { p ->
            val x = minOf(faltan, p.cantidad); faltan -= x
            if (x > 0) pierde(p, x) else null
        }
    }

    private fun estadoDelBot(pedido: Int) = ServidorFalso.json(Id.ZC_RAGIDLE_BOT,
        """{"v":1,"tipo":"resposta","requestId":$pedido,"ok":true,"erro":null,"problemas":[],"revisao":1,"ligado":$bot,"config":{"v":1,"cacar":true}}""")

    /** Lo que contesta a lo que mandó la sesión ([b]). */
    fun contesta(b: ByteArray): List<ByteArray> {
        val r = Lector(b)
        when (r.u16()) {
            Id.CZ_RAGIDLE_BOT_ACAO -> {
                val j = JSONObject(Lector(b, 4).resto())
                when (j.optString("verbo")) { "ligar" -> bot = true; "desligar" -> bot = false }
                return listOf(estadoDelBot(j.optInt("requestId")))
            }
            Id.CZ_RAGIDLE_VIAJAR -> {
                val destino = r.cadena(16).substringBefore('@')
                if (destino == "prontera" && !dejaIr) return emptyList()
                mapa = destino; viajes += mapa; cortada(); bot = false
                val llega = ServidorFalso.cambioDeMapa("$mapa.gat", 161, 192)
                return if (mapa != "prontera") listOf(llega, listas())
                    else listOf(llega, listas(), npc(KAFRA, "Funcionária Kafra", 160, 192), npc(PURIFICAR, "Purificar Minério", 164, 193), npc(REFINO, "Refino", 163, 193))
            }
            TiendaPaquetes.CZ_CONTACTNPC -> {
                val gid = r.u32()
                if (hablaCon != 0L) { ignorados += gid; return emptyList() }
                visitas += when (gid) { KAFRA -> "Kafra"; PURIFICAR -> "Purificar"; else -> "Refino" }
                when (gid) {
                    KAFRA -> { habla(gid); return listOf(texto(TiendaPaquetes.ZC_SAY_DIALOG, gid, "[Kafra] Olá!"), texto(TiendaPaquetes.ZC_MENU_LIST, gid, "Salvar:Usar o Armazém:Cancelar")) }
                    PURIFICAR -> { habla(gid); return listOf(texto(TiendaPaquetes.ZC_SAY_DIALOG, gid, "[Purificar] Trouxe minério?"), texto(TiendaPaquetes.ZC_MENU_LIST, gid, "Purificar tudo:Cancelar")) }
                    else -> { if (forjaAbre) { ventana = true; return listOf(ServidorFalso.fijo(RefinoServidor.ABRIR, ByteArray(0))) } }
                }
            }
            TiendaPaquetes.CZ_CHOOSE_MENU -> {
                val gid = r.u32(); val opcion = r.u8()
                if (gid != hablaCon) return emptyList()
                if (opcion == 255) { hablaCon = 0L; return emptyList() }
                if (gid == KAFRA && opcion == 2)
                    return listOf(ServidorFalso.variable(Id.ZC_SPLIT_ITEMLIST_SET, Escritor(25).u8(2).cadena("Armazém", 24).bytes()), lista(2, almacen),
                        ServidorFalso.fijo(Id.ZC_NOTIFY_STOREITEM_COUNTINFO, Escritor(4).u16(almacen.size).u16(600).bytes()), despedida(gid))
                if (gid == PURIFICAR && opcion == 1) {
                    val out = ArrayList<ByteArray>()
                    if (purifica) for ((bruto, puro) in listOf(756 to 984, 757 to 985)) {
                        val n = suelto(bruto) / 5
                        if (n > 0) { out += pierde(bruto, n * 5); out += recibe(puro, n) }
                    }
                    // Tras los minerales, el NPC todavía se despide: el diálogo sigue abierto hasta que se le contesta.
                    out += texto(TiendaPaquetes.ZC_SAY_DIALOG, gid, "[Purificar] Pronto!")
                    if (despedidaTarde) tarde += gid else out += despedida(gid)
                    return out
                }
            }
            TiendaPaquetes.CZ_CLOSE_DIALOG -> if (r.u32() == hablaCon && despedido) hablaCon = 0L
            LoteDelArmazem.CZ -> return lote(JSONObject(Lector(b, 4).resto()))
            Id.CZ_CLOSE_STORE -> return listOf(ServidorFalso.fijo(Id.ZC_CLOSE_STORE, ByteArray(0)))
            171 -> {
                val i = r.u16(); val p = mochila.first { it.indice == i }; val donde = p.puesto; p.puesto = 0L
                return listOf(ServidorFalso.fijo(0x099a, Escritor(7).u16(p.indice).u32(donde).u8(0).bytes()))
            }
            TiendaPaquetes.CZ_REQ_WEAR_EQUIP -> {
                val i = r.u16(); val donde = r.u32(); val p = mochila.first { it.indice == i }; p.puesto = donde
                return listOf(ServidorFalso.fijo(0x0999, Escritor(9).u16(i).u32(donde).u16(0).u8(0).bytes()))
            }
            2721 -> { elegida = r.u16(); return if (ventana) listOf(ficha()) else emptyList() }
            2723 -> return if (ventana && r.u16() == elegida) refinar() else emptyList()
            2724 -> { ventana = false; elegida = -1 }
        }
        return emptyList()
    }

    private fun lote(j: JSONObject): List<ByteArray> {
        if (j.getString("acao") == "motivos") return listOf(ServidorFalso.json(LoteDelArmazem.ZC, """{"v":1,"tipo":"motivos","mochila":[],"armazem":[],"teto":20}"""))
        val items = j.getJSONArray("itens"); val out = ArrayList<ByteArray>()
        for (k in 0 until items.length()) {
            val x: JSONArray = items.getJSONArray(k); val i = x.getInt(0); val n = x.getInt(1)
            if (j.getString("acao") == "guardar") {
                val p = mochila.first { it.indice == i }
                (almacen.firstOrNull { it.itemId == p.itemId } ?: Pieza((almacen.maxOfOrNull { it.indice } ?: 0) + 1, p.itemId, 0).also { almacen += it }).cantidad += n
                out += pierde(p, n)
            } else {
                val a = almacen.first { it.indice == i }; a.cantidad -= n; if (a.cantidad <= 0) almacen -= a
                out += ServidorFalso.fijo(Id.ZC_DELETE_ITEM_FROM_STORE, Escritor(6).u16(i).u32(n.toLong()).bytes()); out += recibe(a.itemId, n)
            }
        }
        return out + ServidorFalso.json(LoteDelArmazem.ZC, """{"v":1,"tipo":"resultado","pedido":${j.getInt("pedido")},"feitos":${items.length()}}""")
    }

    private fun ficha(): ByteArray {
        val p = mochila.first { it.indice == elegida }
        return ServidorFalso.json(RefinoServidor.FICHA, """{"v":1,"indice":${p.indice},"itemId":${p.itemId},"refino":${p.refino},"motivo":"${if (p.puesto != 0L) "esta-vestida" else "pode"}",
            "degrau":{"materialId":985,"materialPrecisa":2,"materialTem":${suelto(985)},"preco":2000,"taxa":${if (p.refino < 4) 10000 else 5000}},"zeny":$zeny}""")
    }

    private fun refinar(): List<ByteArray> {
        val p = mochila.first { it.indice == elegida }; val de = p.refino
        check(p.puesto == 0L && suelto(985) >= 2 && zeny >= 2000) { "pidió refinar sin poder" }
        val out = ArrayList(pierde(985, 2)); zeny -= 2000; out += ServidorFalso.parametro(20, zeny)
        p.refino = suerte(de); intentos += Triple(p.itemId, de, p.refino)
        out += ServidorFalso.fijo(Id.ZC_ACK_ITEMREFINING, Escritor(6).u16(if (p.refino > de) 0 else 1).u16(p.indice).u16(p.refino).bytes())
        return out
    }

    companion object { const val KAFRA = 77L; const val PURIFICAR = 88L; const val REFINO = 99L }
}
