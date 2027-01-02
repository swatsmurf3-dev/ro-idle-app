package roidle.nucleo

import org.json.JSONObject

/**
 * Lo que se sabe del personaje mirando el tráfico de la pestaña del juego (eventos `Network.webSocket*` de DevTools).
 * No manda nada.
 *
 * El flujo solo se puede partir en paquetes desde su primer byte: una conexión que ya estaba abierta al engancharse no
 * se lee ([hayQueRecargar]); al recargar el juego en la tablet, las nuevas sí.
 */
class MiradaDeTablet(private val tabla: TablaDeTamanos, private val datos: DatosDelJuego? = null) {
    private class Conexion(tabla: TablaDeTamanos) {
        val fragmentador = Fragmentador(tabla)
        var presentada = false
    }

    private val conexiones = HashMap<String, Conexion>()
    private var lista: List<Personaje> = emptyList()

    var personaje: Personaje? = null
        private set
    var mapa = ""
        private set
    var nivelBase = 0
        private set
    var nivelClase = 0
        private set
    var hp = 0L
        private set
    var hpMax = 0L
        private set
    var sp = 0L
        private set
    var spMax = 0L
        private set
    var zeny = 0L
        private set
    var puntosAtributo: Int? = null
        private set
    var puntosHabilidad: Int? = null
        private set
    var atributos: Atributos? = null
        private set
    var botEncendido: Boolean? = null
        private set
    /** La config del Bot como la manda el servidor; llega al abrir la ventana del Bot o al entrar al mapa. */
    var config: JSONObject? = null
        private set
    /** Habilidades del árbol (id → nivel) y las que el servidor dice que todavía se pueden subir. */
    private val habilidades = HashMap<Int, Int>()
    private val subibles = HashSet<Int>()
    var hayQueRecargar = false
        private set
    var mensajes = 0
        private set

    /** Un evento de DevTools (`{method, params}`). */
    fun evento(e: JSONObject) {
        val metodo = e.optString("method")
        val p = e.optJSONObject("params") ?: return
        val id = p.optString("requestId")
        when (metodo) {
            "Network.webSocketCreated" -> { conexiones[id] = Conexion(tabla); hayQueRecargar = false }
            "Network.webSocketClosed" -> conexiones.remove(id)
            "Network.webSocketFrameSent", "Network.webSocketFrameReceived" -> {
                val r = p.optJSONObject("response") ?: return
                if (r.optInt("opcode") != 2) return // el juego habla en binario
                val c = conexiones[id]
                if (c == null) { hayQueRecargar = true; return }
                val datos = try { java.util.Base64.getDecoder().decode(r.optString("payloadData")) }
                    catch (x: IllegalArgumentException) { return }
                mensajes++
                if (metodo.endsWith("Sent")) enviado(c, datos) else recibido(c, datos)
            }
        }
    }

    private fun enviado(c: Conexion, d: ByteArray) {
        if (d.size < 2) return
        val id = (d[0].toInt() and 0xFF) or ((d[1].toInt() and 0xFF) shl 8)
        // El servidor de personajes contesta primero con el AID, sin cabecera.
        if (!c.presentada && id == Id.CH_ENTER) c.fragmentador.esperarCrudo(4)
        c.presentada = true
        if (id == Id.CH_SELECT_CHAR && d.size >= 3) {
            val ranura = d[2].toInt() and 0xFF
            val elegido = lista.firstOrNull { it.ranura == ranura }
            olvidar()
            personaje = elegido
            elegido?.let {
                nivelBase = it.nivelBase; nivelClase = it.nivelClase
                atributos = Atributos(it.str, it.agi, it.vit, it.int, it.dex, it.luk)
            }
        }
    }

    private fun olvidar() {
        personaje = null; mapa = ""; nivelBase = 0; nivelClase = 0; hp = 0; hpMax = 0; sp = 0; spMax = 0; zeny = 0
        puntosAtributo = null; puntosHabilidad = null; atributos = null; botEncendido = null; config = null
        habilidades.clear(); subibles.clear()
    }

    private fun recibido(c: Conexion, d: ByteArray) {
        for (f in c.fragmentador.alimentar(d)) {
            if (f !is Fragmento.Paquete) continue
            // Un paquete que no se entiende no detiene lo demás.
            try { paquete(f) } catch (x: Exception) { }
        }
    }

    private fun paquete(p: Fragmento.Paquete) {
        when (p.id) {
            Id.HC_ACCEPT_ENTER_NEO_UNION -> lista = Leer.personajesNeoUnion(p)
            Id.HC_ACCEPT_ENTER_NEO_UNION_LIST, Id.HC_ACCEPT_ENTER_NEO_UNION_LIST2 ->
                lista = (lista + Leer.personajesLista(p)).associateBy { it.ranura }.values.toList()
            Id.HC_NOTIFY_ZONESVR2 -> mapa = Leer.mapaAsignado(p).mapa
            Id.ZC_NPCACK_MAPMOVE, Id.ZC_NPCACK_SERVERMOVE, Id.ZC_NPCACK_SERVERMOVE2 -> mapa = Leer.cambioDeMapa(p).mapa
            Id.ZC_PAR_CHANGE, Id.ZC_LONGPAR_CHANGE, Id.ZC_LONGLONGPAR_CHANGE -> {
                val (id, v) = Leer.parametro(p)
                when (id) {
                    5 -> hp = v
                    6 -> hpMax = v
                    7 -> sp = v
                    8 -> spMax = v
                    9 -> puntosAtributo = v.toInt()
                    11 -> nivelBase = v.toInt()
                    12 -> puntosHabilidad = v.toInt()
                    20 -> zeny = v
                    55 -> nivelClase = v.toInt()
                }
            }
            Id.ZC_STATUS -> Leer.estado(p).let { (pts, atr) -> puntosAtributo = pts; atributos = atr }
            Id.ZC_STATUS_CHANGE_ACK -> {
                val (tipo, ok, valor) = Leer.atributoSubido(p)
                if (tipo in 13..18 && ok == 1) atributos = atributos?.con(tipo - 13, valor)
            }
            Id.ZC_SKILLINFO_LIST -> {
                val l = Leer.habilidadesConSubible(p)
                habilidades.clear(); habilidades.putAll(l.mapValues { it.value.first })
                subibles.clear(); subibles.addAll(l.filterValues { it.second }.keys)
            }
            Id.ZC_SKILLINFO_UPDATE, Id.ZC_ADD_SKILL -> {
                val (hab, nivel) = Leer.habilidad(p)
                habilidades[hab] = nivel
                Leer.habilidadSubible(p)?.let { if (it) subibles += hab else subibles -= hab }
            }
            Id.ZC_RAGIDLE_BOT -> EstadoBot.leer(Leer.json(p))?.let { e ->
                e.ligado?.let { botEncendido = it }
                e.config?.let { config = it }
            }
        }
    }

    /**
     * Qué haría el motor con lo leído: la build de su clase que más se parece a su reparto, en qué gastar los puntos libres y
     * la próxima habilidad. Solo texto: no manda nada a la tablet. Null mientras falte saber la clase o los atributos.
     */
    fun recomendacion(): String? {
        val d = datos ?: return null
        val pj = personaje ?: return null
        val atr = atributos ?: return null
        val clase = SeguirBuild.CLASES[pj.clase] ?: Trascendidas.nombre(pj.clase)?.let(Trascendidas::base)
        val build = SeguirBuild.mejorPara(d.builds, clase, nivelBase, atr)?.paraClase(pj.clase)
            ?: return "El motor no tiene una build para esta clase."
        return buildString {
            appendLine("Build más parecida a tu reparto: ${build.nombre}")
            val libres = puntosAtributo
            if (libres == null) appendLine("Atributos: todavía no leo tus puntos libres.")
            else if (libres == 0) appendLine("Atributos: no tienes puntos libres.")
            else {
                var a: Atributos = atr
                var quedan: Int = libres
                while (quedan > 0) {
                    val i = SeguirBuild.siguienteAtributo(build, nivelBase, a, quedan) ?: break
                    val v = a.lista()[i]
                    quedan -= SeguirBuild.costo(v)
                    a = a.con(i, v + 1)
                }
                val cambios = (0 until 6).filter { a.lista()[it] > atr.lista()[it] }
                    .joinToString(" · ") { "${Atributos.NOMBRES_DEL_JUEGO[it]} ${atr.lista()[it]} → ${a.lista()[it]}" }
                if (cambios.isEmpty()) appendLine("Atributos: guarda tus $libres puntos; aún no alcanzan para lo que sigue.")
                else appendLine("Sube: $cambios" + if (quedan > 0) " (quedan $quedan)" else "")
            }
            if ((puntosHabilidad ?: 0) > 0 && habilidades.isNotEmpty()) {
                val h = SeguirBuild.siguienteHabilidad(build, habilidades, habilidades.keys - subibles)
                if (h == null) appendLine("Habilidad: la build no pide ninguna que puedas subir ahora.")
                else appendLine("Siguiente habilidad: ${h.nombre} (la tienes en ${habilidades[h.id] ?: 0}, meta ${h.nivel})")
            }
        }.trim()
    }

    /** Lo leído, en palabras, para la pantalla. */
    fun resumen(): String = buildString {
        if (hayQueRecargar) appendLine("⚠ El juego ya estaba conectado: recarga la pestaña en la tablet y vuelve a entrar.\n")
        val pj = personaje
        if (pj == null && mapa.isEmpty() && config == null) {
            appendLine("Enganchada a la pestaña. Entra al juego en la tablet (o recárgalo).")
            appendLine("Mensajes leídos: $mensajes")
            return@buildString
        }
        appendLine("Personaje: ${pj?.nombre ?: "(se sabrá al elegirlo)"}")
        if (mapa.isNotEmpty()) appendLine("Mapa: ${mapa.removeSuffix(".gat")}")
        appendLine("Nivel: $nivelBase / clase $nivelClase")
        appendLine("HP: $hp/$hpMax · SP: $sp/$spMax · Zeny: $zeny")
        atributos?.let { a ->
            appendLine(listOf(a.str, a.agi, a.vit, a.int, a.dex, a.luk).mapIndexed { i, v -> "${Atributos.NOMBRES_DEL_JUEGO[i]} $v" }.joinToString(" · "))
        }
        appendLine("Puntos libres: ${puntosAtributo ?: "?"} de atributo · ${puntosHabilidad ?: "?"} de habilidad")
        appendLine("Bot: ${when (botEncendido) { true -> "encendido"; false -> "apagado"; null -> "?" }}")
        recomendacion()?.let { appendLine("\nRecomendación:\n$it") }
        val c = config
        if (c == null) appendLine("\nConfig del Bot: abre la ventana del Bot en la tablet para leerla.")
        else appendLine("\nConfig del Bot:\n${c.toString(2)}")
    }
}
