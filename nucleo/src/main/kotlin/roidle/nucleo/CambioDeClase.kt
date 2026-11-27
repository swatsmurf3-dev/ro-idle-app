package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

// ── El cambio de clase según la enciclopedia del juego (juego.json › clases, de classes.json del cliente) ─────────────────

/** El Mestre que hace el cambio: su nombre, el que lleva dentro del juego (el del mapa) y dónde está. */
data class MestreDeClase(val nombre: String, val nombreEnJuego: String?, val mapa: String, val x: Int, val y: Int) {
    /** Los nombres con que puede aparecer en el mapa (el del juego primero). */
    val nombres: List<String> get() = listOfNotNull(nombreEnJuego, nombre).filter { it.isNotBlank() }.distinct()
}

/** Lo que pide el cambio a una clase: nivel de clase (y de base), si hay que gastar los puntos, el Mestre y la prueba. */
data class TrocaDeClaseDato(val nivelClase: Int, val nivelBase: Int?, val gastarPuntos: Boolean, val mestre: MestreDeClase?, val prueba: String?, val pruebaTitulo: String?, val pide: List<String>)

/** Una clase del juego: su id (como en las builds: Swordman, Knight…), su número (job), su nombre en portugués y su cambio. */
data class ClaseDelJuego(val id: String, val job: Int, val nombre: String, val de: List<String>, val para: List<String>, val troca: TrocaDeClaseDato?) {
    companion object {
        private fun lista(a: JSONArray?) = a?.let { x -> (0 until x.length()).mapNotNull { x.optString(it).takeIf { s -> s.isNotBlank() } } } ?: emptyList()
        private fun texto(o: JSONObject?, k: String) = o?.takeIf { !it.isNull(k) }?.optString(k)?.takeIf { it.isNotBlank() }

        fun leer(o: JSONObject): ClaseDelJuego? {
            val id = texto(o, "id") ?: return null
            val t = o.optJSONObject("troca")
            val troca = t?.let {
                val m = it.optJSONObject("mestre")
                val p = it.optJSONObject("prova")
                TrocaDeClaseDato(it.optInt("nivelClasse", 10), it.takeIf { x -> !x.isNull("nivelBase") }?.optInt("nivelBase"), it.optBoolean("pontosGastos"),
                    m?.let { x -> texto(x, "mapa")?.let { mapa -> MestreDeClase(texto(x, "nome") ?: "", texto(x, "nomeNoJogo"), mapa, x.optInt("x"), x.optInt("y")) } },
                    texto(p, "missao"), texto(p, "titulo"), lista(p?.optJSONArray("pede")))
            }
            return ClaseDelJuego(id, o.optInt("job", -1), texto(o, "nome") ?: id, lista(o.optJSONArray("de")), lista(o.optJSONArray("para")), troca)
        }

        fun leerTodas(a: JSONArray?): Map<String, ClaseDelJuego> =
            a?.let { x -> (0 until x.length()).mapNotNull { x.optJSONObject(it)?.let(::leer) }.associateBy { it.id } } ?: emptyMap()
    }
}

// ── Lo que manda el servidor: el Marco de Classe (ZC 4111 `tipo:"marco"`) y el aviso de evolución (ZC 4078) ──────────────

/** Una prueba de vocación o de especialización (`marco.provas[]`): se acepta y se entrega como una misión del canal nuevo. */
data class PruebaDeClase(val id: String, val titulo: String, val tipo: String, val estado: String, val acao: String?, val recusa: String?, val llevaAlMestre: Boolean)

/** Una clase que ofrece la troca (`marco.troca.ofertas[]`): a dónde ir y qué prueba la bloquea. */
data class OfertaDeClase(val clase: String, val nombre: String, val mestre: String?, val ciudad: String?, val mapa: String?, val viagem: String?, val pruebaId: String?)

/** La troca de ahora (`marco.troca`): troca-de-classe, segunda-profissao, renascimento…; disponivel o bloqueada. */
data class TrocaDeClase(val id: String, val estado: String, val recusa: String?, val faltas: List<String>, val renacer: Boolean, val ofertas: List<OfertaDeClase>)

/**
 * El Marco de Classe, como `aplicarMensagemDoFioNovo` del cliente: `{tipo:"marco", troca:{id, estado, titulo, recusa, faltas,
 * renascer, ofertas:[{classe, nomePt, mestre, cidade, mapa, viagem, bloqueadaPorId, bloqueadaPor, nivelBaseExigido,
 * nivelDeClasseExigido}]} | null, provas:[{id, titulo, tipo: vocacao|especializacao, estado, acao:{acao}, objetivos, recusa,
 * levaAoMestre}], caminho}`.
 */
data class MarcoDeClase(val troca: TrocaDeClase?, val pruebas: List<PruebaDeClase>) {
    fun prueba(id: String?): PruebaDeClase? = id?.let { i -> pruebas.firstOrNull { it.id == i } }

    companion object {
        private fun texto(o: JSONObject?, k: String) = o?.takeIf { !it.isNull(k) }?.optString(k)?.takeIf { it.isNotBlank() }

        fun leer(j: JSONObject?): MarcoDeClase? {
            j ?: return null
            val pr = j.optJSONArray("provas") ?: return null
            val pruebas = (0 until pr.length()).mapNotNull { pr.optJSONObject(it) }.mapNotNull { p ->
                val id = texto(p, "id") ?: return@mapNotNull null
                PruebaDeClase(id, texto(p, "titulo") ?: id, if (p.optString("tipo") == "especializacao") "especializacao" else "vocacao",
                    texto(p, "estado") ?: "", p.optJSONObject("acao")?.let { texto(it, "acao") }, texto(p, "recusa"), p.optBoolean("levaAoMestre"))
            }
            val troca = j.optJSONObject("troca")?.let { t ->
                val of = t.optJSONArray("ofertas") ?: JSONArray()
                TrocaDeClase(texto(t, "id") ?: "", texto(t, "estado") ?: "", texto(t, "recusa"),
                    t.optJSONArray("faltas")?.let { a -> (0 until a.length()).mapNotNull { a.optString(it).takeIf { s -> s.isNotBlank() } } } ?: emptyList(),
                    t.optBoolean("renascer"),
                    (0 until of.length()).mapNotNull { of.optJSONObject(it) }.mapNotNull { o ->
                        val clase = texto(o, "classe") ?: return@mapNotNull null
                        OfertaDeClase(clase, texto(o, "nomePt") ?: clase, texto(o, "mestre"), texto(o, "cidade"), texto(o, "mapa"), texto(o, "viagem"), texto(o, "bloqueadaPorId"))
                    })
            }
            return MarcoDeClase(troca, pruebas)
        }
    }
}

/** Un destino del aviso «Você já pode evoluir de classe» (ZC 4078 `{v:1, destinos:[{nomePt, mestre, mapa, viagem}]}`). */
data class DestinoDeClase(val clase: String?, val nombre: String, val mestre: String?, val mapa: String, val viagem: String?) {
    companion object {
        fun leer(texto: String): List<DestinoDeClase>? {
            val j = try { JSONObject(texto) } catch (e: Exception) { return null }
            if (j.optInt("v") != 1) return null
            val a = j.optJSONArray("destinos") ?: return emptyList()
            return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { d ->
                val mapa = d.optString("mapa").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                DestinoDeClase(d.optString("classe").takeIf { it.isNotBlank() }, d.optString("nomePt").ifBlank { d.optString("classe") },
                    d.optString("mestre").takeIf { it.isNotBlank() }, mapa, d.optString("viagem").takeIf { it.isNotBlank() })
            }
        }
    }
}

// ── Qué toca hacer para llegar a la clase siguiente de la build ───────────────────────────────────────────────────────────

sealed class PasoDeClase {
    /** Nada que hacer: ya es la última clase de su build, le faltan niveles, la build no es de su camino… */
    data class Nada(val texto: String) : PasoDeClase()
    /** Ya podría cambiar de clase pero la build no la eligió el jugador (la elección es definitiva). */
    data class FaltaBuild(val texto: String) : PasoDeClase()
    /** Algo que espera al servidor (el Marco, la troca bloqueada, la prueba bloqueada…). */
    data class Esperar(val texto: String) : PasoDeClase()
    /** Hacer la prueba [id] de [destino]: aceptarla, cazar lo que pide y entregarla (como una misión del canal nuevo). */
    data class Prueba(val id: String, val titulo: String, val destino: String) : PasoDeClase()
    /** Ir con el Mestre y escoger [destino] en su diálogo. */
    data class IrAlMestre(val destino: ClaseDelJuego, val nombre: String, val mestre: MestreDeClase?, val nombreMestre: String?, val mapa: String, val viagem: String?) : PasoDeClase()
}

/**
 * La clase siguiente sale del camino de la build que eligió el jugador (nunca de una que eligió la app sola: el cambio es
 * definitivo). Solo se hace la prueba de esa clase y solo se va con su Mestre; el renacimiento no se automatiza.
 */
object PlanDeClase {
    private fun clave(s: String) = sinAcentos(s).replace("_", "").replace(" ", "").replace("-", "")
    fun igual(a: String?, b: String?): Boolean = a != null && b != null && a.isNotBlank() && clave(a) == clave(b)

    /** La clase que sigue a [clase] en el camino de [build] (null si ya es la última o si la build no pasa por ella). */
    fun siguiente(build: Build, clase: String): String? {
        val i = build.camino.indexOfFirst { igual(it, clase) }
        return if (i < 0) null else build.camino.getOrNull(i + 1)
    }

    /** Los nombres (portugués e id) de las otras clases a las que se puede ir desde [clase]: las que un menú podría ofrecer. */
    fun otras(clase: String, destino: String, clases: Map<String, ClaseDelJuego>): List<String> =
        clases.values.filter { c -> c.de.any { igual(it, clase) } && !igual(c.id, destino) }.flatMap { listOf(it.nombre, it.id.replace('_', ' ')) }.distinct()

    fun decidir(build: Build?, buildTuya: Boolean, clase: String?, nivelClase: Int, nivelBase: Int, marco: MarcoDeClase?, clases: Map<String, ClaseDelJuego>,
                avisos: List<DestinoDeClase> = emptyList()): PasoDeClase {
        clase ?: return PasoDeClase.Esperar("Todavía no sé su clase.")
        if (nivelClase <= 0) return PasoDeClase.Esperar("Todavía no sé su nivel de clase.")
        if (build == null) {
            val nivel = clases.values.filter { c -> c.troca != null && c.de.any { igual(it, clase) } && !c.id.endsWith("_High") }.mapNotNull { it.troca?.nivelClase }.minOrNull()
            return if (nivel != null && nivelClase >= nivel) PasoDeClase.FaltaBuild("Ya puede cambiar de clase: elige su build en BOT (de ella sale a qué clase va).")
                else PasoDeClase.Nada("Sin build.")
        }
        val sig = siguiente(build, clase)
            ?: return PasoDeClase.Nada(if (build.camino.any { igual(it, clase) }) "Ya es la última clase de su build." else "Su build («${build.nombre}») no pasa por $clase.")
        val datos = clases.values.firstOrNull { igual(it.id, sig) }
        val troca = datos?.troca ?: return PasoDeClase.Nada("No conozco el cambio a $sig.")
        if (datos.id.endsWith("_High")) return PasoDeClase.Nada("El renacimiento se hace a mano.")
        if (nivelClase < troca.nivelClase) return PasoDeClase.Nada("Le faltan ${troca.nivelClase - nivelClase} niveles de clase para ${datos.nombre}.")
        if (troca.nivelBase != null && nivelBase in 1 until troca.nivelBase) return PasoDeClase.Nada("${datos.nombre} pide nivel base ${troca.nivelBase}.")
        if (!buildTuya) return PasoDeClase.FaltaBuild("Ya puede ser ${datos.nombre}: confirma su build en BOT (el cambio de clase es definitivo y solo sigue la que elijas tú).")
        marco ?: return PasoDeClase.Esperar("Esperando el Marco de Classe del servidor.")
        val t = marco.troca
        val oferta = t?.ofertas?.firstOrNull { igual(it.clase, datos.id) }
        // La prueba: la que bloquea su oferta o, si no vino, la de la enciclopedia (Bardo y Odalisca comparten la suya).
        val prueba = marco.prueba(oferta?.pruebaId) ?: marco.prueba(troca.prueba)
        if (prueba != null && prueba.estado != "concluida") {
            return if (prueba.estado == "bloqueada" && prueba.acao == null) PasoDeClase.Esperar("${prueba.titulo}: ${prueba.recusa ?: "bloqueada todavía"}.")
                else PasoDeClase.Prueba(prueba.id, prueba.titulo, datos.nombre)
        }
        if (t == null || oferta == null) return PasoDeClase.Esperar("El servidor todavía no ofrece ${datos.nombre}" + (t?.recusa?.let { " ($it)" } ?: "") + ".")
        if (t.estado != "disponivel") return PasoDeClase.Esperar("${datos.nombre}: " + (t.faltas.firstOrNull() ?: t.recusa ?: "todavía no disponible") + ".")
        if (t.renacer) return PasoDeClase.Nada("El renacimiento se hace a mano.")
        val aviso = avisos.firstOrNull { igual(it.clase, datos.id) || igual(it.nombre, datos.nombre) || igual(it.nombre, oferta.nombre) }
        val mapa = oferta.mapa ?: aviso?.mapa ?: troca.mestre?.mapa ?: return PasoDeClase.Esperar("No sé dónde está el Mestre de ${datos.nombre}.")
        return PasoDeClase.IrAlMestre(datos, oferta.nombre.ifBlank { datos.nombre }, troca.mestre, oferta.mestre ?: aviso?.mestre, mapa, oferta.viagem ?: aviso?.viagem)
    }
}

// ── Hablar con el Mestre y escoger la clase ───────────────────────────────────────────────────────────────────────────────

/**
 * La visita al Mestre: viaja a su mapa (con la clave de viaje del servidor si la dio), camina hasta él, le habla y en su
 * menú escoge solo la opción que nombra la clase de la build. Si el menú nombra otra clase, o no nombra ninguna y lo que
 * dijo el Mestre no habla de esta, no elige nada: cierra, avisa con los textos y vuelve a cazar (el cambio es definitivo).
 * Termina bien cuando el servidor cambia la clase del personaje ([tic] recibe la clase actual).
 */
class MandadoDeClase(val destino: ClaseDelJuego, val nombre: String, private val mestre: MestreDeClase?, private val nombreMestre: String?,
                     private val mapa: String, private val viagem: String?, val regreso: String, private val otras: List<String>) {
    enum class Fase { PAUSAR, VIAJAR, NPC, DIALOGO, CONFIRMAR, LISTO }
    var fase = Fase.PAUSAR
        private set
    val terminado get() = fase == Fase.LISTO
    var exito = false
        private set
    var motivo = ""
        private set
    /** Lo que dijo el Mestre y lo que ofreció (para el registro si no se pudo). */
    val dialogo = ArrayList<String>()
    private var desde = -1L
    private var npc = 0L
    private var ultimoPaso = -1L
    private var ultimoViaje = -1L
    private var siguientes = 0
    private var elegidas = 0
    private var dialogoCerrado = false
    private val objetivo = listOf(nombre, destino.nombre, destino.id.replace('_', ' ')).distinct()
    private val nombres = (listOfNotNull(nombreMestre) + (mestre?.nombres ?: emptyList())).filter { it.isNotBlank() }.distinct()

    private fun pasar(m: ManosDelMandado, f: Fase) { fase = f; desde = m.ahora }
    private fun enMapa(m: ManosDelMandado) = m.mapaActual.substringBefore('@').equals(mapa.substringBefore('@'), true)
    private fun viajar(m: ManosDelMandado) { ultimoViaje = m.ahora; m.viajar(viagem ?: mapa) }

    private fun terminar(m: ManosDelMandado, ok: Boolean, texto: String) {
        if (terminado) return
        if (npc != 0L && !dialogoCerrado) m.enviar(TiendaPaquetes.cerrarDialogo(npc))
        exito = ok; motivo = texto; fase = Fase.LISTO
        m.linea("Cambio de clase: $texto." + if (!ok && dialogo.isNotEmpty()) " Lo que dijo el Mestre: " + dialogo.takeLast(6).joinToString(" / ") else "")
        m.volverACazar(regreso, null)
    }

    /** El NPC del Mestre entre los que se ven: por su nombre; si no, el NPC más cercano a donde dice la enciclopedia. */
    private fun buscar(m: ManosDelMandado): Entidad? {
        val npcs = m.entidades().filter { it.esNpc }
        npcs.firstOrNull { n -> nombres.any { PlanDeClase.igual(it, n.nombre) } }?.let { return it }
        val x = mestre?.takeIf { enMapa(m) && PlanDeClase.igual(it.mapa, mapa) } ?: return null
        return npcs.filter { maxOf(kotlin.math.abs(it.x - x.x), kotlin.math.abs(it.y - x.y)) <= 2 }.minByOrNull { maxOf(kotlin.math.abs(it.x - x.x), kotlin.math.abs(it.y - x.y)) }
    }

    fun tic(m: ManosDelMandado, bot: Boolean?, claseActual: Int) {
        if (terminado) return
        if (desde < 0) { desde = m.ahora; if (fase == Fase.PAUSAR) m.apagarBot() }
        if (claseActual == destino.job && destino.job >= 0) { exitoso(m); return }
        val edad = m.ahora - desde
        when (fase) {
            Fase.PAUSAR -> if (bot == false || edad > 8_000) { pasar(m, Fase.VIAJAR); if (!enMapa(m)) viajar(m) }
            Fase.VIAJAR -> when {
                enMapa(m) -> pasar(m, Fase.NPC)
                edad > 90_000 -> terminar(m, false, "no llegué al mapa del Mestre ($mapa)")
                // El pedido de viaje pudo perderse: se repite cada 20 s.
                ultimoViaje < 0 || m.ahora - ultimoViaje >= 20_000 -> viajar(m)
            }
            Fase.NPC -> {
                if (edad > 60_000) { terminar(m, false, "no encontré al Mestre (${nombres.joinToString(" o ").ifBlank { "sin nombre" }}) en $mapa"); return }
                val p = m.posicion ?: return
                val n = buscar(m)
                if (n != null && maxOf(kotlin.math.abs(p.first - n.x), kotlin.math.abs(p.second - n.y)) <= 3) {
                    npc = n.gid; pasar(m, Fase.DIALOGO); m.linea("Cambio de clase: hablo con ${n.nombre} para ser $nombre."); m.enviar(TiendaPaquetes.hablar(npc)); return
                }
                if (ultimoPaso >= 0 && m.ahora - ultimoPaso < 2_500) return
                val (x, y) = n?.let { it.x to it.y } ?: mestre?.takeIf { PlanDeClase.igual(it.mapa, mapa) }?.let { it.x to it.y } ?: return
                ultimoPaso = m.ahora
                val cas = m.casillas(m.mapaActual)
                val fin = cas?.let { Camino.buscar(it, p, x to y, cerca = 3)?.take(10)?.lastOrNull() } ?: (x to y)
                m.enviar(TiendaPaquetes.mover(fin.first, fin.second))
            }
            Fase.DIALOGO -> if (edad > 45_000) terminar(m, false, "el Mestre no terminó su diálogo")
            Fase.CONFIRMAR -> if (edad > 20_000) terminar(m, false, "hablé con el Mestre pero la clase no cambió")
            Fase.LISTO -> Unit
        }
    }

    private fun exitoso(m: ManosDelMandado) = terminar(m, true, "ahora es $nombre")

    /**
     * El servidor abrió el diálogo de un NPC sin que la app le hablara (al entregar la prueba lleva al Mestre y puede abrirlo
     * él): la visita lo toma y lo contesta con la misma regla. Antes ese diálogo se quedaba abierto y había que entrar a aceptar.
     */
    fun adoptar(m: ManosDelMandado, gid: Long) {
        if (terminado || (npc != 0L && npc != gid)) return
        if (npc == 0L) m.linea("Cambio de clase: el servidor abrió el diálogo de un NPC; lo contesto para ser $nombre.")
        npc = gid; fase = Fase.DIALOGO; desde = m.ahora
    }

    fun dialogoTexto(gid: Long, texto: String) { if (gid == npc && !terminado) limpiar(texto).takeIf { it.isNotBlank() }?.let { dialogo += it } }

    /** El NPC espera «siguiente» (hasta 20 veces en toda la charla). */
    fun siguiente(m: ManosDelMandado, gid: Long) {
        if (gid != npc || terminado || siguientes >= 20) return
        siguientes++; m.enviar(Escritor(6).u16(185).u32(gid).bytes())
    }

    fun menu(m: ManosDelMandado, gid: Long, texto: String) {
        if (gid != npc || terminado) return
        dialogo += "Menú: " + opciones(texto).joinToString(" | ")
        val op = if (elegidas < 3) opcion(texto, objetivo, otras, dialogo) else null
        if (op == null) { terminar(m, false, "el menú del Mestre no nombra a $nombre con claridad; no elegí nada"); return }
        elegidas++
        m.linea("Cambio de clase: elijo «${opciones(texto)[op - 1]}».")
        m.enviar(Escritor(7).u16(184).u32(npc).u8(op).bytes())
    }

    fun cerrado(m: ManosDelMandado, gid: Long) {
        if (gid != npc || terminado) return
        m.enviar(TiendaPaquetes.cerrarDialogo(gid)); dialogoCerrado = true
        if (fase == Fase.DIALOGO) pasar(m, Fase.CONFIRMAR)
    }

    companion object {
        /** Palabras que confirman (raíces: «Mudar de classe», «Troca», «Evoluir», «Quero», «Aceito», «Continuar»…). */
        private val AFIRMA = listOf("sim", "si", "quer", "aceit", "confirm", "torn", "pront", "vamos", "claro", "mud", "troc", "evolu", "desej",
            "continu", "prossegu", "avanc", "comecar", "iniciar", "yes", "ok")
        private val NIEGA = listOf("nao", "no", "cancel", "sair", "depois", "desist", "voltar", "talvez", "nunca", "fechar", "adeus", "tchau",
            "esquec", "outra hora", "agora nao", "ainda nao")

        fun limpiar(s: String): String = s.replace(Regex("\\^[0-9a-fA-F]{6}"), "").replace("\u0000", "").trim()
        fun opciones(menu: String): List<String> = menu.trimEnd('\u0000').split(':').map { limpiar(it) }
        private fun norm(s: String) = sinAcentos(s).replace(Regex("[^a-z0-9]+"), " ").trim()

        /** Si [texto] nombra alguna de [nombres] (palabra entera; de 6 letras o más vale también el plural: «Espadachins»). */
        fun nombra(texto: String, nombres: List<String>): Boolean {
            val t = " ${norm(texto)} "
            return nombres.map { norm(it) }.filter { it.length >= 3 }.any { n ->
                if (" $n " in t) true
                else n.length >= 6 && Regex("""(^| )${Regex.escape(n.dropLast(1))}[a-z]{1,3}( |$)""").containsMatchIn(t.trim())
            }
        }

        private fun niega(o: String): Boolean {
            val t = norm(o); val w = t.split(' ')
            return NIEGA.any { n -> if (' ' in n) " $n " in " $t " else w.any { it == n || (n.length >= 4 && it.startsWith(n)) } }
        }
        private fun afirma(o: String): Boolean { val w = norm(o).split(' '); return AFIRMA.any { a -> w.any { it == a || (a.length >= 3 && it.startsWith(a)) } } }

        /**
         * La opción (1..n) que lleva a [objetivo], o null si no es segura: la única que nombra a la clase de la build (y a
         * ninguna de [otras]); si ninguna nombra una clase, la única que confirma («Sim», «Quero»…) y solo si lo que dijo el
         * Mestre ([dialogo]) habla de esta clase y de ninguna otra. Si alguna opción nombra otra clase, nunca se confirma a ciegas.
         */
        fun opcion(menu: String, objetivo: List<String>, otras: List<String>, dialogo: List<String>): Int? {
            val ops = opciones(menu)
            val conObjetivo = ops.withIndex().filter { (_, o) -> nombra(o, objetivo) && !nombra(o, otras) && !niega(o) }
            if (conObjetivo.size == 1) return conObjetivo[0].index + 1
            if (conObjetivo.size > 1 || ops.any { nombra(it, otras) || nombra(it, objetivo) }) return null
            val si = ops.withIndex().filter { (_, o) -> afirma(o) && !niega(o) }
            if (si.size != 1) return null
            // Ninguna opción nombra una clase: es el Mestre de esta (la oferta del servidor llevó con él), así que se confirma,
            // salvo que lo que dijo hable de otra clase de las que se pueden elegir (el Mestre del Espadachín no preguntaba con
            // el nombre de la clase y la app no confirmaba: había que entrar a aceptar).
            val dijo = dialogo.filterNot { it.startsWith("Menú: ") }.joinToString(" ")
            return if (!nombra(dijo, otras)) si[0].index + 1 else null
        }
    }
}
