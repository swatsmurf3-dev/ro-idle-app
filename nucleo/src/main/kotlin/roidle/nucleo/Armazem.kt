package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/**
 * Lo que hay en el armazém de la cuenta (v1.207), como lo manda el servidor al abrirlo: las listas de objetos con invType 2
 * (SPLIT_SEND_ITEMLIST_NORMAL / EQUIP / EQUIP2), cuántos lugares ocupa (ZC_NOTIFY_STOREITEM_COUNTINFO) y lo que entra o sale
 * con él abierto (ZC_ADD_ITEM_TO_STORE4, ZC_DELETE_ITEM_FROM_STORE). Los índices son los del armazém, no los de la mochila.
 */
class Armazem {
    private val porIndice = LinkedHashMap<Int, EnMochila>()
    private val llegando = ArrayList<EnMochila>()
    /** Abierto ahora (llegó el conteo y no se cerró). */
    var abierto = false
        private set
    var ocupados = 0
        private set
    var capacidad = 0
        private set
    /** Cuándo se vio por última vez (al abrirlo y cada cambio con él abierto); 0 = nunca en esta conexión. */
    var vistoEn = 0L
        private set

    /** Llegó el comienzo de una lista (al abrir): el próximo conteo la toma entera. */
    private var listaNueva = false

    /** ZC_SPLIT_SEND_ITEMLIST_SET con invType 2: empieza una lista nueva. */
    fun empezarLista() { llegando.clear(); listaNueva = true }

    fun agregarLista(objetos: List<EnMochila>) { llegando += objetos }

    /**
     * ZC_NOTIFY_STOREITEM_COUNTINFO. Al abrir, la lista que llegó antes es la de ahora. Con el armazém ya abierto, el servidor lo vuelve a
     * mandar al guardar algo en un lugar nuevo y al vaciar uno (como rAthena): ahí solo cambian los números (v1.211; antes vaciaba la copia
     * de la app y la forja ya no retiraba nada, ni el panel mostraba lo que hay).
     */
    fun abrir(ocupados: Int, capacidad: Int, ahora: Long) {
        if (listaNueva || !abierto) {
            porIndice.clear()
            llegando.forEach { porIndice[it.indice] = it }
        }
        llegando.clear(); listaNueva = false
        this.ocupados = ocupados; this.capacidad = capacidad
        abierto = true; vistoEn = ahora
    }

    fun cerrar() { abierto = false }

    /** Entró algo (guardado): se suma a la pila de ese índice o es una pila nueva. */
    fun entro(o: EnMochila, ahora: Long) {
        val antes = porIndice[o.indice]
        porIndice[o.indice] = if (antes != null && antes.itemId == o.itemId) antes.copy(cantidad = antes.cantidad + o.cantidad) else o
        vistoEn = ahora
    }

    /** Salió algo (retirado). */
    fun salio(indice: Int, cantidad: Int, ahora: Long) {
        val o = porIndice[indice] ?: return
        if (o.cantidad - cantidad <= 0) porIndice.remove(indice) else porIndice[indice] = o.copy(cantidad = o.cantidad - cantidad)
        vistoEn = ahora
    }

    fun todo(): List<EnMochila> = porIndice.values.toList()
    fun cantidad(itemId: Int): Int = porIndice.values.filter { it.itemId == itemId }.sumOf { it.cantidad }
    /** Objeto → cuántos (para recordarlo entre conexiones). */
    fun resumen(): Map<Int, Int> = porIndice.values.groupBy { it.itemId }.mapValues { (_, l) -> l.sumOf { it.cantidad } }
}

/** El pedido en lote del armazém (RAGIDLE_ARMAZEM_LOTE, CZ 4132 / ZC 4133, JSON v1), como la ventana del armazém del juego. */
object LoteDelArmazem {
    const val CZ = 4132
    const val ZC = 4133
    /** Cuántos objetos por pedido si el servidor no dice otra cosa (`TETO_PADRAO` del cliente). */
    const val TETO = 20
    /** Si el servidor está ocupado: se repite el mismo pedazo a los 400 ms, hasta 5 veces. */
    const val ESPERA_OCUPADO_MS = 400L
    const val TENTATIVAS_OCUPADO = 5

    /** Pide los motivos por los que algo no puede entrar o salir (la ventana lo pide al marcar «Selecionar vários»). */
    fun motivos(): ByteArray = Armar.json(CZ, JSONObject().put("v", 1).put("acao", "motivos").toString())

    /** guardar: índices de la mochila; retirar: índices del armazém. Cada par: (índice, cantidad). */
    fun pedir(acao: String, pedido: Int, itens: List<Pair<Int, Int>>): ByteArray {
        val a = JSONArray()
        itens.forEach { (i, n) -> a.put(JSONArray().put(i).put(n)) }
        return Armar.json(CZ, JSONObject().put("v", 1).put("acao", acao).put("pedido", pedido).put("itens", a).toString())
    }

    data class Recusa(val indice: Int, val codigo: String, val rotulo: String, val frase: String)

    sealed class Respuesta {
        /** Lo que no puede entrar (mochila) o salir (armazém), por índice, con su motivo corto; y cuántos por pedido. */
        data class Motivos(val mochila: Map<Int, String>, val armazem: Map<Int, String>, val teto: Int) : Respuesta()
        data class Resultado(val pedido: Int, val ocupado: Boolean, val feitos: Int, val recusados: List<Recusa>) : Respuesta()
    }

    fun leer(texto: String): Respuesta? {
        val o = try { JSONObject(texto) } catch (e: Exception) { return null }
        if (o.optInt("v") != 1) return null
        return when (o.optString("tipo")) {
            "motivos" -> Respuesta.Motivos(motivosDe(o.optJSONArray("mochila")), motivosDe(o.optJSONArray("armazem")),
                o.optInt("teto", TETO).takeIf { it > 0 } ?: TETO)
            "resultado" -> {
                val r = o.optJSONArray("recusados")
                val recusas = (0 until (r?.length() ?: 0)).mapNotNull { k ->
                    val x = r?.optJSONObject(k) ?: return@mapNotNull null
                    if (!x.has("i")) return@mapNotNull null
                    Recusa(x.optInt("i"), x.optString("c"), x.optString("m"), x.optString("f"))
                }
                Respuesta.Resultado(o.optInt("pedido", -1), o.optBoolean("ocupado"), o.optInt("feitos").coerceAtLeast(0), recusas)
            }
            else -> null
        }
    }

    private fun motivosDe(a: JSONArray?): Map<Int, String> {
        val m = LinkedHashMap<Int, String>()
        for (k in 0 until (a?.length() ?: 0)) {
            val x = a?.optJSONObject(k) ?: continue
            if (x.has("i")) m[x.optInt("i")] = x.optString("m").ifBlank { x.optString("f") }
        }
        return m
    }

    /**
     * La opción del menú de la Kafra que abre el armazém de la cuenta («Usar o Armazém»): la única que dice «armazém» sin «família»;
     * si hay varias, la que además dice «usar». null si no se reconoce (no se elige nada).
     */
    fun opcionArmazem(texto: String): Int? {
        val opciones = texto.trimEnd('\u0000').split(':').map { sinAcentos(it).lowercase().trim() }
        val armazem = opciones.withIndex().filter { (_, s) -> "armaz" in s && "famil" !in s }
        val elegida = armazem.singleOrNull() ?: armazem.filter { (_, s) -> "usar" in s }.singleOrNull() ?: return null
        return (elegida.index + 1).takeIf { it in 1..254 }
    }
}

/**
 * Una visita al armazém de la Kafra (v1.207; si después va a la forja, sigue en el mismo viaje: [ViajeALaForja]). Viaja a [ciudad] (el «Viajar»
 * del juego deja junto a su Kafra), le habla a la Kafra
 * (un NPC con «Kafra» en el nombre, cerca de [kafraX],[kafraY]), elige «Usar o Armazém» y, con el armazém abierto, guarda lo que
 * diga [guardarDe] con la mochila de ese momento y retira lo que diga [retirarDe] con lo que hay en el armazém, en pedidos de hasta
 * 20 (RAGIDLE_ARMAZEM_LOTE). Lo que el servidor dice que no entra no se pide. Cierra el armazém y vuelve a cazar a [regreso].
 * Nunca repite un pedido que no respondió (podría haberse hecho): lo da por terminado y cierra.
 */
class MandadoDeArmazem(
    val regreso: String,
    private val guardarDe: (List<EnMochila>) -> List<Pair<Int, Int>>,
    private val retirarDe: (mochila: List<EnMochila>, armazem: List<EnMochila>) -> List<Pair<Int, Int>> = { _, _ -> emptyList() },
    val ciudad: String = "prontera",
    private val kafraX: Int = 160,
    private val kafraY: Int = 192,
    private val nombreDe: (Int) -> String = { "objeto $it" },
) {
    enum class Fase { PAUSAR, VIAJAR, KAFRA, MENU, ABRIR, MOTIVOS, GUARDAR, RETIRAR, CERRAR, LISTO }
    var fase = Fase.PAUSAR
        private set
    val terminado get() = fase == Fase.LISTO
    /** Cuántas pilas guardó y retiró (lo que el servidor dijo que hizo). */
    var guardados = 0
        private set
    var retirados = 0
        private set
    /** Abrió el armazém (aunque después no pudiera guardar nada): lo visto adentro vale para la próxima. */
    var abrio = false
        private set
    /** Abierto ahora (para cerrarlo al terminar). */
    private var abiertoAhora = false
    /** Lo que no entró o no salió, con su motivo («Carta Poring: preso ao personagem»). */
    val recusados = ArrayList<String>()
    /**
     * Los objetos (ids) que el servidor no deja guardar: los de sus motivos y los que rechazó al guardar. La app no los cuenta para volver
     * (v1.211: con la mochila pesada de algo que no entra, iba cada 30 min a no guardar nada).
     */
    val noGuardables = LinkedHashSet<Int>()
    /** Por qué terminó, en palabras. */
    var motivo = ""
        private set
    /** La app ya tomó el resultado (se toma una sola vez). */
    var resultadoTomado = false

    private var desde = -1L
    private var ultimoPaso = -1L
    private var ultimoViaje = -1L
    private var npc = 0L
    private var siguientes = 0
    private var elegido = false
    private var dialogoCerrado = false
    /** La Kafra mostró un menú que la app no contestó (v1.211): al terminar se cancela con 255 (cerrarlo podía elegir la última opción). */
    private var menuPendiente = false
    private var teto = LoteDelArmazem.TETO
    private var noEntran: Map<Int, String> = emptyMap()
    private var noSalen: Map<Int, String> = emptyMap()
    private var pedazos: List<List<Pair<Int, Int>>> = emptyList()
    private var pedazo = 0
    private var pedido = 0
    private var tentativas = 0
    private var reenviarEn = -1L
    private var acaoEnCurso = ""
    private var armazemDe: () -> List<EnMochila> = { emptyList() }

    private fun pasar(m: ManosDelMandado, f: Fase) { fase = f; desde = m.ahora }

    private fun terminar(m: ManosDelMandado, porque: String) {
        if (terminado) return
        motivo = porque
        val hizo = listOfNotNull(
            "guardé $guardados".takeIf { guardados > 0 }, "retiré $retirados".takeIf { retirados > 0 },
            ("no pudieron: " + recusados.take(4).joinToString(", ") + (if (recusados.size > 4) " y ${recusados.size - 4} más" else "")).takeIf { recusados.isNotEmpty() })
        m.linea("Almacén: $porque" + (if (hizo.isNotEmpty()) " (${hizo.joinToString("; ")})" else "") + ".")
        fase = Fase.LISTO
        m.volverACazar(regreso, null)
    }

    /** Cerrar el armazém (si se abrió) y el diálogo de la Kafra (si sigue abierto), y terminar. */
    private fun cerrarYTerminar(m: ManosDelMandado, porque: String) {
        if (abiertoAhora) m.enviar(Escritor(2).u16(Id.CZ_CLOSE_STORE).bytes())
        if (npc != 0L && !dialogoCerrado) m.enviar(if (menuPendiente) TiendaPaquetes.cancelarMenu(npc) else TiendaPaquetes.cerrarDialogo(npc))
        menuPendiente = false
        terminar(m, porque)
    }

    /** Terminó porque se cortó la conexión (no cuenta como visita fallida). */
    var cortada = false
        private set

    /** Se cortó la conexión: termina sin mandar nada (la vuelta la retoma la sesión). */
    fun cortar() { if (!terminado) { fase = Fase.LISTO; motivo = "se cortó la conexión"; cortada = true } }

    fun tic(m: ManosDelMandado, bot: Boolean?, armazem: () -> List<EnMochila>) {
        if (terminado) return
        armazemDe = armazem
        if (desde < 0) { desde = m.ahora; if (fase == Fase.PAUSAR) m.apagarBot() }
        val edad = m.ahora - desde
        when (fase) {
            Fase.PAUSAR -> if (bot == false) {
                pasar(m, Fase.VIAJAR)
                if (m.mapaActual != ciudad) { ultimoViaje = m.ahora; m.viajar(ciudad) }
            } else if (edad > 10_000) terminar(m, "no se confirmó la pausa del bot; sigo cazando")
            Fase.VIAJAR -> if (m.mapaActual == ciudad) pasar(m, Fase.KAFRA)
                else if (edad > 60_000) terminar(m, "no llegué a ${ciudad.replaceFirstChar { it.uppercase() }}")
                else if (ultimoViaje < 0 || m.ahora - ultimoViaje >= 20_000) { ultimoViaje = m.ahora; m.viajar(ciudad) }
            Fase.KAFRA -> caminar(m, edad)
            Fase.MENU -> if (edad > 15_000) cerrarYTerminar(m, "la Kafra no mostró la opción del almacén")
            Fase.ABRIR -> if (edad > 15_000) cerrarYTerminar(m, "el almacén no se abrió (¿zeny para la Kafra?)")
            Fase.MOTIVOS -> if (edad > 5_000) {
                // Sin la lista de motivos se guarda igual: lo que no entra, el servidor lo rechaza con su motivo.
                m.linea("Almacén: el servidor no mandó los motivos; guardo igual (lo que no entre lo rechaza).")
                empezarAGuardar(m)
            }
            Fase.GUARDAR, Fase.RETIRAR -> {
                if (reenviarEn in 0..m.ahora) { reenviarEn = -1; mandarPedazo(m) }
                else if (reenviarEn < 0 && edad > 10_000) cerrarYTerminar(m, "un pedido no tuvo respuesta; no lo repito")
            }
            Fase.CERRAR -> if (edad > 5_000) terminar(m, "listo")
            Fase.LISTO -> Unit
        }
    }

    private fun distancia(a: Pair<Int, Int>, x: Int, y: Int) = maxOf(abs(a.first - x), abs(a.second - y))

    /** La Kafra: un NPC con «Kafra» en el nombre cerca de donde dice la wiki; si ninguno lo dice, el que está justo ahí. */
    private fun kafra(m: ManosDelMandado): Entidad? {
        val npcs = m.entidades().filter { it.esNpc && distancia(it.x to it.y, kafraX, kafraY) <= 6 }
        return npcs.filter { "kafra" in sinAcentos(it.nombre).lowercase() }.minByOrNull { distancia(it.x to it.y, kafraX, kafraY) }
            ?: npcs.filter { distancia(it.x to it.y, kafraX, kafraY) <= 1 }.singleOrNull()
    }

    private fun caminar(m: ManosDelMandado, edad: Long) {
        if (edad > 45_000) { terminar(m, "no veo a la Kafra o no hay camino"); return }
        val p = m.posicion ?: return
        val k = kafra(m)
        if (k != null && distancia(p, k.x, k.y) <= 3) {
            npc = k.gid; pasar(m, Fase.MENU)
            m.linea("Almacén: le hablo a ${k.nombre.ifBlank { "la Kafra" }}.")
            m.enviar(TiendaPaquetes.hablar(npc)); return
        }
        if (ultimoPaso >= 0 && m.ahora - ultimoPaso < 2_500) return
        val (x, y) = if (k != null) k.x to k.y else kafraX to kafraY
        val cas = m.casillas(m.mapaActual) ?: return
        val camino = Camino.buscar(cas, p, x to y, cerca = 2) ?: return
        val fin = camino.take(10).lastOrNull() ?: return
        ultimoPaso = m.ahora; m.enviar(TiendaPaquetes.mover(fin.first, fin.second))
    }

    /** La Kafra espera «siguiente»: antes del menú y tras elegir (hasta 4 veces en total). */
    fun siguiente(m: ManosDelMandado, gid: Long) {
        if (gid != npc || terminado || siguientes >= 4) return
        if (fase == Fase.MENU || fase == Fase.ABRIR) { siguientes++; menuPendiente = false; m.enviar(Escritor(6).u16(185).u32(gid).bytes()) }
    }

    fun menu(m: ManosDelMandado, gid: Long, texto: String) {
        if (gid != npc || terminado) return
        // Un menú fuera de lugar (ya se eligió): queda sin contestar y se cancela al terminar.
        if (fase != Fase.MENU || elegido) { menuPendiente = true; return }
        val opcion = LoteDelArmazem.opcionArmazem(texto)
        if (opcion == null) { menuPendiente = true; cerrarYTerminar(m, "no reconocí la opción del almacén en el menú de la Kafra (${texto.take(80)})"); return }
        elegido = true; menuPendiente = false; pasar(m, Fase.ABRIR)
        m.enviar(Escritor(7).u16(184).u32(npc).u8(opcion).bytes())
    }

    /**
     * La Kafra cerró su diálogo: se le contesta, también con la visita ya terminada (v1.383: si de ahí sigue a la forja, con un diálogo sin cerrar el
     * juego no deja hablarle al NPC siguiente). Sin haber elegido, no hay armazém.
     */
    fun cerrado(m: ManosDelMandado, gid: Long) {
        if (gid != npc) return
        m.enviar(TiendaPaquetes.cerrarDialogo(gid)); dialogoCerrado = true; menuPendiente = false
        if (fase == Fase.MENU) terminar(m, "la Kafra cerró sin mostrar el menú")
    }

    /** Se abrió el armazém (llegó su conteo). */
    fun abierto(m: ManosDelMandado, ocupados: Int, capacidad: Int) {
        if (terminado || fase != Fase.ABRIR) return
        abrio = true; abiertoAhora = true
        m.linea("Almacén: abierto ($ocupados de $capacidad lugares).")
        pasar(m, Fase.MOTIVOS)
        m.enviar(LoteDelArmazem.motivos())
    }

    /** El servidor cerró el armazém. */
    fun cerradoElArmazem(m: ManosDelMandado) {
        if (terminado) return
        abiertoAhora = false
        when (fase) {
            Fase.CERRAR -> terminar(m, "listo")
            Fase.MOTIVOS, Fase.GUARDAR, Fase.RETIRAR -> cerrarYTerminar(m, "el servidor cerró el almacén a mitad")
            else -> Unit
        }
    }

    /** ZC_RAGIDLE_ARMAZEM_LOTE. */
    fun respuesta(m: ManosDelMandado, r: LoteDelArmazem.Respuesta) {
        if (terminado) return
        when (r) {
            is LoteDelArmazem.Respuesta.Motivos -> if (fase == Fase.MOTIVOS) {
                teto = r.teto; noEntran = r.mochila; noSalen = r.armazem
                val bolsa = m.mochila().todo()
                r.mochila.keys.forEach { i -> bolsa.firstOrNull { it.indice == i }?.let { noGuardables += it.itemId } }
                empezarAGuardar(m)
            }
            is LoteDelArmazem.Respuesta.Resultado -> {
                if ((fase != Fase.GUARDAR && fase != Fase.RETIRAR) || r.pedido != pedido) return
                if (r.ocupado) {
                    if (tentativas >= LoteDelArmazem.TENTATIVAS_OCUPADO) { cerrarYTerminar(m, "el servidor siguió ocupado; lo dejo para la próxima"); return }
                    tentativas++; reenviarEn = m.ahora + LoteDelArmazem.ESPERA_OCUPADO_MS; desde = m.ahora
                    return
                }
                if (fase == Fase.GUARDAR) guardados += r.feitos else retirados += r.feitos
                val lado = if (fase == Fase.GUARDAR) m.mochila().todo() else armazemDe()
                r.recusados.forEach { x ->
                    val o = lado.firstOrNull { it.indice == x.indice }
                    if (fase == Fase.GUARDAR && o != null) noGuardables += o.itemId
                    recusados += "${o?.let { nombreDe(it.itemId) } ?: "índice ${x.indice}"}: ${x.rotulo.ifBlank { x.frase }}"
                }
                pedazo++; tentativas = 0
                if (pedazo < pedazos.size) mandarPedazo(m) else if (fase == Fase.GUARDAR) empezarARetirar(m) else cerrarArmazem(m)
            }
        }
    }

    private fun empezarAGuardar(m: ManosDelMandado) {
        val lista = guardarDe(m.mochila().todo()).filter { (i, n) -> n >= 1 && i !in noEntran }
        if (lista.isEmpty()) { empezarARetirar(m); return }
        empezar(m, Fase.GUARDAR, "guardar", lista)
    }

    private fun empezarARetirar(m: ManosDelMandado) {
        val lista = retirarDe(m.mochila().todo(), armazemDe()).filter { (i, n) -> n >= 1 && i !in noSalen }
        if (lista.isEmpty()) { cerrarArmazem(m); return }
        empezar(m, Fase.RETIRAR, "retirar", lista)
    }

    private fun empezar(m: ManosDelMandado, f: Fase, acao: String, lista: List<Pair<Int, Int>>) {
        pasar(m, f); acaoEnCurso = acao
        pedazos = lista.chunked(teto.coerceAtLeast(1)); pedazo = 0; tentativas = 0; reenviarEn = -1
        mandarPedazo(m)
    }

    private fun mandarPedazo(m: ManosDelMandado) {
        pedido++; desde = m.ahora
        m.enviar(LoteDelArmazem.pedir(acaoEnCurso, pedido, pedazos[pedazo]))
    }

    private fun cerrarArmazem(m: ManosDelMandado) {
        pasar(m, Fase.CERRAR)
        m.enviar(Escritor(2).u16(Id.CZ_CLOSE_STORE).bytes())
        if (npc != 0L && !dialogoCerrado) { m.enviar(TiendaPaquetes.cerrarDialogo(npc)); dialogoCerrado = true }
    }
}

/**
 * El refino entre la mochila y el armazém (v1.207). De cada material que usa la forja (el del siguiente paso de lo puesto y de lo que se prepara)
 * quedan en la mochila [DEJAR] y otros [DEJAR] de su mineral bruto; lo demás va al armazém, y lo que la forja no usa va entero (pesan 20 cada uno). Al
 * volver a la Kafra, si a la mochila le falta de lo que usa la forja, se retira hasta [DEJAR]: primero el puro; el bruto solo si con el puro no llega. Si
 * de la Kafra sigue a la forja en el mismo viaje (v1.383), lo que ese viaje va a gastar ([ReglasDeForja.quiere]), con los brutos que falten para eso.
 */
object RefinoDelArmazem {
    const val DEJAR = 10

    /** Cuántos puros de [material] se quedan en la mochila. */
    private fun dejarPuros(material: Int, quiere: Map<Int, Int>) = maxOf(DEJAR, quiere[material] ?: 0)

    /** Cuántos brutos, con [puros] puros en la mochila: si sigue a la forja, los que completan los que va a gastar. */
    private fun dejarBrutos(material: Int, puros: Int, quiere: Map<Int, Int>): Int =
        maxOf(DEJAR, ((quiere[material] ?: 0) - puros) * PlanDeRefino.PROPORCION)

    /** Los materiales del siguiente paso de cada pieza puesta que se refina (hasta su [limite]). */
    fun enUso(mochila: List<EnMochila>, datos: DatosDelJuego, limite: (EnMochila) -> Int = { Int.MAX_VALUE }): Set<Int> {
        val tabla = datos.refino ?: return emptySet()
        return mochila.filter { it.equipado && it.cantidad == 1 && it.refino < limite(it) && !datos.armaEsReferencia(it.itemId) }
            .mapNotNull { p ->
                val eq = datos.objeto(p.itemId)?.equipo?.takeIf { it.grupo == "Armor" || it.grupo == "Weapon" } ?: return@mapNotNull null
                tabla.siguiente(eq, p.refino)?.material
            }.toSet()
    }

    private fun suelto(mochila: List<EnMochila>, id: Int) = mochila.filter { it.itemId == id && !it.equipado }

    /**
     * Cuántos de la pila [o] (un material de refino) van al armazém: lo que pasa de lo que se deja si la forja lo usa ([usa]: los puros;
     * sus brutos van con ellos), todo si no. Lo que se deja cuenta el material de la cuenta (la forja lo gasta primero) y se queda en
     * las primeras pilas. [quiere]: los puros que va a gastar si de la Kafra sigue a la forja.
     */
    fun sobrante(o: EnMochila, mochila: List<EnMochila>, usa: Set<Int>, datos: DatosDelJuego, quiere: Map<Int, Int> = emptyMap()): Int {
        if (o.equipado || o.cantidad <= 0) return 0
        val brutos = datos.refino?.brutos.orEmpty()
        val material = if (o.itemId in usa) o.itemId else usa.firstOrNull { brutos[it] == o.itemId } ?: return o.cantidad
        val deLaCuenta = PlanDeRefino.deLaCuenta(material)?.let { c -> suelto(mochila, c).sumOf { it.cantidad } } ?: 0
        var quedan = if (o.itemId == material) dejarPuros(material, quiere) - deLaCuenta
            else dejarBrutos(material, suelto(mochila, material).sumOf { it.cantidad } + deLaCuenta, quiere)
        for (p in (suelto(mochila, o.itemId).filter { it.indice != o.indice } + o).sortedBy { it.indice }) {
            val deja = quedan.coerceIn(0, p.cantidad)
            if (p.indice == o.indice) return p.cantidad - deja
            quedan -= deja
        }
        return 0
    }

    /**
     * Qué retirar del [armazem] (índice del armazém, cantidad) para que la mochila tenga lo que se deja de cada material que usa la forja
     * ([usa]) y lo que va a gastar si sigue a la forja ([quiere]): primero el puro; el bruto solo si con el puro no llega (y si puede purificarlo,
     * [conBrutos]). Sin pasar de [pesoLibre] (con el peso de cada uno).
     */
    fun retirar(mochila: List<EnMochila>, armazem: List<EnMochila>, usa: Set<Int>, datos: DatosDelJuego, pesoLibre: Long,
                quiere: Map<Int, Int> = emptyMap(), conBrutos: Boolean = true): List<Pair<Int, Int>> {
        val out = ArrayList<Pair<Int, Int>>()
        var libre = pesoLibre
        fun tiene(id: Int) = suelto(mochila, id).sumOf { it.cantidad }
        fun sacar(id: Int, cuantos: Int): Int {
            val peso = (datos.objeto(id)?.peso ?: 0).toLong()
            var sacados = 0
            for (a in armazem.filter { it.itemId == id && it.cantidad > 0 }.sortedBy { it.indice }) {
                val porPeso = if (peso > 0) (libre / peso).coerceIn(0, Int.MAX_VALUE.toLong()).toInt() else Int.MAX_VALUE
                val n = minOf(cuantos - sacados, a.cantidad, porPeso)
                if (n <= 0) break
                out += a.indice to n; sacados += n; libre -= n * peso
            }
            return sacados
        }
        for (m in usa.sorted()) {
            val meta = dejarPuros(m, quiere)
            var puros = tiene(m) + (PlanDeRefino.deLaCuenta(m)?.let { tiene(it) } ?: 0)
            if (puros < meta) puros += sacar(m, meta - puros)
            if (puros >= meta || !conBrutos) continue
            val bruto = datos.refino?.brutos?.get(m) ?: continue
            val faltan = dejarBrutos(m, puros, quiere) - tiene(bruto)
            if (faltan > 0) sacar(bruto, faltan)
        }
        return out
    }
}
