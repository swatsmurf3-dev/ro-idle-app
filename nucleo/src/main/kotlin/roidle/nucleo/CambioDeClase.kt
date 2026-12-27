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

/**
 * Una clase del juego: su id (como en las builds: Swordman, Knight…), su número (job), su nombre en portugués (el del servidor: con él se
 * reconocen el Mestre y su menú) y su cambio. [nombreEs]: como la ve quien juega en español («Cruzado», «Bailarina», «Lord Caballero»;
 * juego.json › clases › n, del catálogo del juego; v1.242), para lo que se muestra.
 */
data class ClaseDelJuego(val id: String, val job: Int, val nombre: String, val de: List<String>, val para: List<String>, val troca: TrocaDeClaseDato?,
                         val nombreEs: String = nombre) {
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
            val nombre = texto(o, "nome") ?: id
            return ClaseDelJuego(id, o.optInt("job", -1), nombre, lista(o.optJSONArray("de")), lista(o.optJSONArray("para")), troca, texto(o, "n") ?: nombre)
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

/**
 * La troca de ahora (`marco.troca`): troca-de-classe, segunda-profissao, renascimento…; disponivel o bloqueada. [faltasCodigo]: el código de cada
 * falta, en su orden (v1.284; `pontos-de-habilidade` = gastar los puntos de habilidad que sobran, como lo lee el cliente).
 */
data class TrocaDeClase(val id: String, val estado: String, val recusa: String?, val faltas: List<String>, val renacer: Boolean, val ofertas: List<OfertaDeClase>,
                        val faltasCodigo: List<String> = emptyList())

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
                    },
                    t.optJSONArray("faltasCodigo")?.let { a -> (0 until a.length()).map { if (a.isNull(it)) "" else a.optString(it) } } ?: emptyList())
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
 * definitivo). Solo se hace la prueba de esa clase y solo se va con su Mestre. Desde la v1.185 también el renacimiento con la
 * Valquiria y las clases trascendidas de su misma línea.
 */
object PlanDeClase {
    private fun clave(s: String) = sinAcentos(s).replace("_", "").replace(" ", "").replace("-", "")
    fun igual(a: String?, b: String?): Boolean = a != null && b != null && a.isNotBlank() && clave(a) == clave(b)

    /**
     * La clase que sigue a [clase] en el camino de [build] (null si ya es la última o si la build no pasa por ella). Desde la v1.185
     * con el renacimiento: después de la 2ª clase, Aprendiz T, la 1ª clase T y la 2ª trascendida ([Trascendidas.camino]).
     */
    fun siguiente(build: Build, clase: String): String? {
        val camino = Trascendidas.camino(build)
        val i = camino.indexOfFirst { igual(it, clase) }
        return if (i < 0) null else camino.getOrNull(i + 1)
    }

    /**
     * El nivel de clase en que quien sigue [build] deja [clase]: el [minimo] que pide el juego (40 las segundas clases) o, si su guía dice que se quede en la
     * primera hasta el 50 ([GuiaOficial.cambiaEn], v1.388), ese. El Maestro de Taekwon necesita los 49 puntos de Taekwon para tener las cuatro patadas con sus
     * posturas: cambiando en el 40 se quedaba sin la que suelta la Contrapatada.
     */
    private fun nivelDelCambio(build: Build, clase: String, minimo: Int): Int =
        maxOf(minimo, build.guiaOficial?.cambiaEn?.takeIf { build.camino.size > 2 && igual(build.camino[1], clase) } ?: 0)

    /**
     * Si el siguiente cambio de clase de [build] pide gastar todos los puntos de habilidad y ya tiene el nivel de clase para él
     * (las segundas clases, el Justiceiro, el Ninja): entonces se gastan los que sobran aunque la build no los pida.
     */
    fun pideGastarPuntos(build: Build?, clase: String?, nivelClase: Int, clases: Map<String, ClaseDelJuego>, marco: MarcoDeClase? = null): Boolean {
        build ?: return false; clase ?: return false
        val sig = siguiente(build, clase) ?: return false
        // También el renacimiento (v1.185): el juego pide gastar todos los puntos de habilidad antes de renacer.
        val troca = clases.values.firstOrNull { igual(it.id, sig) }?.troca ?: return false
        // v1.284: también si el Marco del servidor lo pone entre lo que falta (aunque la enciclopedia diga que esa clase no lo pide).
        return (troca.gastarPuntos || pidePuntos(marco?.troca)) && nivelClase >= nivelDelCambio(build, clase, troca.nivelClase)
    }

    /**
     * Si la troca del Marco pide gastar los puntos de habilidad que sobran (v1.284): su código `pontos-de-habilidade` o, sin códigos, el texto
     * («gastar os 3 pontos de habilidade que sobram», «Você ainda tem 3 pontos de habilidade»).
     */
    fun pidePuntos(t: TrocaDeClase?): Boolean {
        t ?: return false
        if (t.faltasCodigo.any { it == "pontos-de-habilidade" }) return true
        return t.faltas.any { "pontos de habilidade" in sinAcentos(it) }
    }

    /** Si [clase] es la última del camino de [build] (con el renacimiento): ahí los puntos de habilidad que la build no pide ya no sirven para otra clase. */
    fun esLaUltima(build: Build?, clase: String?): Boolean {
        build ?: return false; clase ?: return false
        val camino = Trascendidas.camino(build)
        val i = camino.indexOfFirst { igual(it, clase) }
        return i >= 0 && i == camino.lastIndex
    }

    /** Los nombres (portugués e id) de las otras clases a las que se puede ir desde [clase]: las que un menú podría ofrecer. */
    fun otras(clase: String, destino: String, clases: Map<String, ClaseDelJuego>): List<String> =
        clases.values.filter { c -> c.de.any { igual(it, clase) } && !igual(c.id, destino) }.flatMap { listOf(it.nombre, it.id.replace('_', ' ')) }.distinct()

    /**
     * [puntosHabilidad]: los puntos de habilidad sin gastar (v1.284). Si el cambio pide gastarlos (las segundas clases, el renacimiento, o lo dice
     * el Marco), con alguno sin gastar no va con el Mestre: espera a gastarlos. Antes iba igual, con los
     * puntos sin gastar (en un mandado la sesión no los reparte): el Mestre no la cambiaba y la visita contaba como fallida.
     */
    fun decidir(build: Build?, buildTuya: Boolean, clase: String?, nivelClase: Int, nivelBase: Int, marco: MarcoDeClase?, clases: Map<String, ClaseDelJuego>,
                avisos: List<DestinoDeClase> = emptyList(), puntosHabilidad: Int = 0): PasoDeClase {
        clase ?: return PasoDeClase.Esperar("Todavía no sé su clase.")
        if (nivelClase <= 0) return PasoDeClase.Esperar("Todavía no sé su nivel de clase.")
        if (build == null) {
            val nivel = clases.values.filter { c -> c.troca != null && c.de.any { igual(it, clase) } && !c.id.endsWith("_High") }.mapNotNull { it.troca?.nivelClase }.minOrNull()
            return if (nivel != null && nivelClase >= nivel) PasoDeClase.FaltaBuild("Ya puede cambiar de clase: elige su build en Ajustes › Guía de builds (de ella sale a qué clase va).")
                else PasoDeClase.Nada("Sin build.")
        }
        val sig = siguiente(build, clase)
            ?: return PasoDeClase.Nada(if (Trascendidas.camino(build).any { igual(it, clase) }) "Ya es la última clase de su build." else "Su build («${build.nombre}») no pasa por $clase.")
        val datos = clases.values.firstOrNull { igual(it.id, sig) }
        val troca = datos?.troca ?: return PasoDeClase.Nada("No conozco el cambio a $sig.")
        // v1.185: el renacimiento (Aprendiz T) y las trascendidas se hacen solas, como los demás cambios (Angel: «automático está bien»).
        val alLlegar = nivelDelCambio(build, clase, troca.nivelClase)
        if (nivelClase < alLlegar) return PasoDeClase.Nada("Le faltan ${alLlegar - nivelClase} niveles de clase para ${datos.nombreEs}.")
        if (troca.nivelBase != null && nivelBase in 1 until troca.nivelBase) return PasoDeClase.Nada("${datos.nombreEs} pide nivel base ${troca.nivelBase}.")
        if (!buildTuya) return PasoDeClase.FaltaBuild("Ya puede ser ${datos.nombreEs}: confirma su build en Ajustes › Guía de builds (el cambio de clase es definitivo y solo sigue la que elijas tú).")
        marco ?: return PasoDeClase.Esperar("Esperando el Marco de Classe del servidor.")
        val t = marco.troca
        val oferta = t?.ofertas?.firstOrNull { igual(it.clase, datos.id) }
        // La prueba: la que bloquea su oferta o, si no vino, la de la enciclopedia (Bardo y Odalisca comparten la suya).
        val prueba = marco.prueba(oferta?.pruebaId) ?: marco.prueba(troca.prueba)
        if (prueba != null && prueba.estado != "concluida") {
            return if (prueba.estado == "bloqueada" && prueba.acao == null) PasoDeClase.Esperar("${prueba.titulo}: ${prueba.recusa ?: "bloqueada todavía"}.")
                else PasoDeClase.Prueba(prueba.id, prueba.titulo, datos.nombreEs)
        }
        if (t == null || oferta == null) return PasoDeClase.Esperar("El servidor todavía no ofrece ${datos.nombreEs}" + (t?.recusa?.let { " ($it)" } ?: "") + ".")
        if (t.estado != "disponivel") return PasoDeClase.Esperar("${datos.nombreEs}: " + (t.faltas.firstOrNull() ?: t.recusa ?: "todavía no disponible") + ".")
        // El renacimiento viene «disponible» aunque le falte algo (gastar los puntos de habilidad, bajarse del Peco…): el juego no deja
        // ir con la Valquiria hasta cumplirlo (esconde el botón). v1.200: antes se iba igual, no renacía y se reintentaba cada 10 min.
        if (t.renacer && t.faltas.isNotEmpty()) return PasoDeClase.Esperar("${datos.nombreEs}: falta " + t.faltas.joinToString("; ") + ".")
        if (puntosHabilidad > 0 && (troca.gastarPuntos || pidePuntos(t)))
            return PasoDeClase.Esperar("${datos.nombreEs}: antes de ir con el Maestro gasto los $puntosHabilidad puntos de habilidad que sobran (el cambio de clase lo pide).")
        val aviso = avisos.firstOrNull { igual(it.clase, datos.id) || igual(it.nombre, datos.nombre) || igual(it.nombre, oferta.nombre) }
        val mapa = oferta.mapa ?: aviso?.mapa ?: troca.mestre?.mapa ?: return PasoDeClase.Esperar("No sé dónde está el Maestro de ${datos.nombreEs}.")
        return PasoDeClase.IrAlMestre(datos, oferta.nombre.ifBlank { datos.nombre }, troca.mestre, oferta.mestre ?: aviso?.mestre, mapa, oferta.viagem ?: aviso?.viagem)
    }
}

// ── Hablar con el Mestre y escoger la clase ───────────────────────────────────────────────────────────────────────────────

/**
 * La visita al Mestre: viaja con la clave de viaje del servidor (la del «Ir até o NPC» del juego, que deja al lado del Mestre)
 * o a su mapa, lo encuentra, le habla y en su menú escoge solo la opción que nombra la clase de la build. Si el menú nombra otra
 * clase, o no nombra ninguna y lo que dijo el Mestre no habla de esta, no elige nada: cierra, avisa con los textos y vuelve a
 * cazar (el cambio es definitivo). Termina bien cuando el servidor cambia la clase del personaje ([tic] recibe la clase actual).
 *
 * El Mestre se reconoce por su nombre; si no, por pistas (palabras de su nombre o de la clase, las coordenadas de la
 * enciclopedia o el NPC más cercano a donde dejó la clave de viaje). Con un NPC por pistas no se confirma nada sin que su diálogo
 * hable de la clase o del cambio, y si no era el Mestre se prueba otro (hasta 4) en vez de rendirse.
 */
class MandadoDeClase(val destino: ClaseDelJuego, val nombre: String, private val mestre: MestreDeClase?, private val nombreMestre: String?,
                     private val mapa: String, private val viagem: String?, val regreso: String, otrasDadas: List<String>) {
    enum class Fase { PAUSAR, VIAJAR, NPC, DIALOGO, CONFIRMAR, LISTO }
    var fase = Fase.PAUSAR
        private set
    val terminado get() = fase == Fase.LISTO
    var exito = false
        private set
    var motivo = ""
        private set
    /** Terminó porque se cortó la conexión (no porque el Mestre no saliera): no cuenta como intento fallido. */
    var interrumpida = false
        private set
    /** Lo que dijo el Mestre y lo que ofreció (para el registro si no se pudo). */
    val dialogo = ArrayList<String>()
    private var desde = -1L
    private var npc = 0L
    private var npcNombre = ""
    private var ultimoPaso = -1L
    private var ultimoViaje = -1L
    private var siguientes = 0
    private var elegidas = 0
    private var dialogoCerrado = false
    /** El NPC mostró un menú que la app no contestó (v1.211): al soltarlo se cancela con 255, no se cierra. */
    private var menuPendiente = false
    /** Llegó algo del NPC al que se le habló (si no contesta, no era el Mestre: un portal, un adorno). */
    private var contesto = false
    /** El NPC de ahora se encontró por pistas, no por su nombre: si no es el Mestre, se prueba otro. */
    private var porPistas = false
    /**
     * El NPC de ahora lleva el nombre del Mestre pero puede ser otro que se llama igual (v1.205: en izlude_in hay tres «Swordman»):
     * no está donde lo pone la enciclopedia o, sin ese dato, hay otros con su nombre a la vista. Si no resulta, se prueba otro.
     */
    private var dudoso = false
    private val probados = HashSet<Long>()
    /** A cuántos NPCs encontrados por pistas se les habló (hasta [MAX_PROBADOS]); los que no se alcanzan no cuentan. */
    private var hablados = 0
    /** El NPC hacia el que camina y desde cuándo (si no se acerca en 25 s, se deja: una pared, otro piso). */
    private var rumbo = 0L
    private var rumboDesde = -1L
    /** Veces que salió del mapa del Mestre mientras lo buscaba. */
    private var salidas = 0
    /** Dónde quedó al llegar con la clave de viaje (al lado del Mestre) y dónde estaba al pedir el viaje. */
    private var llegada: Pair<Int, Int>? = null
    private var antesDelViaje: Pair<Int, Int>? = null
    private var reviajes = 0
    /** Es el renacimiento (v1.185): la Valquiria pregunta si quiere «renascer» y avisa que recomienza en el nivel 1. */
    val renacer = destino.id == "Novice_High"
    private val objetivo = (listOf(nombre, destino.nombre, destino.id.replace('_', ' ')) +
        if (renacer) listOf("Renascer", "Renascimento", "Rebirth", "Reborn") else emptyList()).distinct()
    /** Las otras clases que un menú podría nombrar; al renacer, también las trascendidas (sus guías están en el mapa de la Valquiria). */
    private val otras: List<String> = otrasDadas + if (renacer) TRASCENDIDAS_NOMBRES else emptyList()
    private val nombres = (listOfNotNull(nombreMestre) + (mestre?.nombres ?: emptyList())).filter { it.isNotBlank() }.distinct()
    /** Palabras que delatan al Mestre en el nombre de un NPC («Espadachins», «Cavalaria», «Swordman»…), sin las genéricas. */
    private val pistas: Set<String> = (nombres + objetivo).flatMap { norm(it).split(' ') }.filter { it.length >= 4 && it !in GENERICAS }.toSet()
    /** Dónde lo pone la enciclopedia, si es en este mapa. */
    private val lugar: Pair<Int, Int>? = mestre?.takeIf { PlanDeClase.igual(it.mapa, mapa) }?.let { it.x to it.y }
    private fun conSuNombre(n: Entidad) = nombres.any { PlanDeClase.igual(it, n.nombre) }

    private fun pasar(m: ManosDelMandado, f: Fase) { fase = f; desde = m.ahora }
    private fun enMapa(m: ManosDelMandado) = m.mapaActual.substringBefore('@').equals(mapa.substringBefore('@'), true)
    private fun viajar(m: ManosDelMandado) { ultimoViaje = m.ahora; antesDelViaje = m.posicion; llegada = null; m.viajar(viagem ?: mapa) }
    /**
     * Ya llegó del viaje: saltó de lugar (la clave de viaje puede dejarla en el mismo mapa) o pasaron 6 s. Un paso o dos (el bot
     * que se acaba de apagar todavía camina) no es llegar: la «llegada» quedaba donde estaba antes del salto.
     */
    private fun llego(m: ManosDelMandado): Boolean {
        val antes = antesDelViaje
        val p = m.posicion
        return ultimoViaje < 0 || antes == null || (p != null && dist(antes, p.first, p.second) > 3) || m.ahora - ultimoViaje >= 6_000
    }
    private fun dist(a: Pair<Int, Int>, x: Int, y: Int) = maxOf(kotlin.math.abs(a.first - x), kotlin.math.abs(a.second - y))

    /**
     * Suelta el diálogo del NPC: un menú sin contestar se cancela como el cliente (255); si no, se cierra (v1.211). Antes se cerraba
     * siempre, y con el menú abierto el servidor podía tomarlo como su última opción (otra clase, «desistir»).
     */
    private fun soltarDialogo(m: ManosDelMandado) {
        if (npc != 0L && !dialogoCerrado) m.enviar(if (menuPendiente) TiendaPaquetes.cancelarMenu(npc) else TiendaPaquetes.cerrarDialogo(npc))
        menuPendiente = false
    }

    private fun terminar(m: ManosDelMandado, ok: Boolean, texto: String) {
        if (terminado) return
        soltarDialogo(m)
        exito = ok; motivo = texto; fase = Fase.LISTO
        m.linea("Cambio de clase: $texto." + if (!ok && dialogo.isNotEmpty()) " Lo que dijo el Maestro: " + dialogo.takeLast(6).joinToString(" / ") else "")
        // Renació (nivel 1, el equipo en la mochila): al Campo de Prontera, no al mapa de antes (el autopiloto elige después).
        m.volverACazar(if (ok && renacer) MAPA_TRAS_RENACER else regreso, null)
    }

    /** Los NPCs que se ven, para el registro cuando no se encuentra al Mestre (así se sabe cómo se llama en este servidor). */
    private fun vistos(m: ManosDelMandado): String {
        val p = m.posicion
        val l = m.entidades().filter { it.esNpc }.sortedBy { n -> p?.let { dist(it, n.x, n.y) } ?: 0 }.take(8)
        return if (l.isEmpty()) "; no vi ningún NPC cerca" else "; NPCs a la vista: " + l.joinToString(", ") { n ->
            (n.nombre.ifBlank { "sin nombre" }) + " (" + (p?.let { "${dist(it, n.x, n.y)} casillas" } ?: "${n.x},${n.y}") + ")" }
    }

    /** Los NPCs a los que se les puede hablar: sin los ya probados, ni portales o NPCs invisibles. */
    private fun candidatos(m: ManosDelMandado) = m.entidades().filter { it.esNpc && it.gid !in probados && it.especie !in NO_SON_NPC && it.nombre.isNotBlank() }

    /**
     * El Mestre entre los que se ven y si salió por pistas: su nombre; si no, el que está en las coordenadas de la enciclopedia;
     * después el más cercano con palabras de su nombre o de la clase, y al final el más cercano a donde dejó el viaje. Las
     * coordenadas van antes que las palabras: cuatro guardias «Cavaleiro de Prontera» tapaban al Capitão de la Cavalaria (en
     * el orden de la lista, no el más cercano) y se gastaban con ellos todos los intentos.
     *
     * v1.205: varios pueden llevar el nombre del Mestre (en izlude_in hay tres «Swordman»: el Mestre en 74,172 y otros en 62,170
     * y 30,175). Se toma el más cercano a las coordenadas de la enciclopedia (o a donde dejó la clave de viaje). Antes, el primero
     * de la lista, que sale de un HashMap: siempre el mismo y no siempre el Mestre (iba con otro «Swordman», casi enfrente de él).
     * Si el de su nombre está lejos de esas coordenadas y ella también, primero camina hasta ahí (hasta 20 s): puede ser otro que
     * se llama igual y el Mestre todavía no se ve.
     */
    private fun buscar(m: ManosDelMandado): Pair<Entidad, Boolean>? {
        val npcs = candidatos(m)
        val c = lugar
        val ref = c ?: llegada ?: m.posicion
        val p = m.posicion
        val porNombre = npcs.filter(::conSuNombre).minByOrNull { n -> ref?.let { dist(it, n.x, n.y) } ?: 0 }
        val antesAlLugar = porNombre != null && c != null && dist(c, porNombre.x, porNombre.y) > 3 &&
            p != null && dist(c, p.first, p.second) > VISTA_DEL_LUGAR && m.ahora - desde < 20_000
        if (porNombre != null && !antesAlLugar) return porNombre to false
        c?.let { l -> npcs.filter { dist(l, it.x, it.y) <= 3 }.minByOrNull { dist(l, it.x, it.y) }?.let { return it to true } }
        // Sin nadie en el lugar todavía: camina hacia él (el NPC con su nombre de lejos espera).
        if (antesAlLugar) return null
        npcs.filter { n -> norm(n.nombre).split(' ').any { it in pistas } }.minByOrNull { n -> ref?.let { dist(it, n.x, n.y) } ?: 0 }?.let { return it to true }
        val l = llegada ?: return null
        return npcs.filter { dist(l, it.x, it.y) <= 7 }.minByOrNull { dist(l, it.x, it.y) }?.let { it to true }
    }

    /**
     * Un NPC con el nombre del Mestre del que no se puede estar segura: lejos de las coordenadas de la enciclopedia o, sin ellas,
     * con otros de su nombre a la vista.
     */
    private fun esDudoso(m: ManosDelMandado, n: Entidad): Boolean {
        val c = lugar
        return if (c != null) dist(c, n.x, n.y) > 3 else candidatos(m).any { it.gid != n.gid && conSuNombre(it) }
    }

    fun tic(m: ManosDelMandado, bot: Boolean?, claseActual: Int) {
        if (terminado) return
        if (desde < 0) { desde = m.ahora; if (fase == Fase.PAUSAR) m.apagarBot() }
        if (claseActual == destino.job && destino.job >= 0) { exitoso(m); return }
        val edad = m.ahora - desde
        when (fase) {
            // Con la clave de viaje se viaja aunque ya esté en su mapa: deja junto al Mestre (como «Ir até o NPC» del juego).
            Fase.PAUSAR -> if (bot == false || edad > 8_000) { pasar(m, Fase.VIAJAR); if (!enMapa(m) || viagem != null) viajar(m) }
            Fase.VIAJAR -> when {
                enMapa(m) && llego(m) -> { if (viagem != null && ultimoViaje >= 0) llegada = m.posicion; pasar(m, Fase.NPC) }
                edad > 90_000 -> terminar(m, false, "no llegué al mapa del Maestro ($mapa; ahora en ${m.mapaActual})")
                // El pedido de viaje pudo perderse: se repite cada 20 s.
                ultimoViaje < 0 || m.ahora - ultimoViaje >= 20_000 -> viajar(m)
            }
            Fase.NPC -> {
                // Salió del mapa del Mestre (murió, otro salto): vuelve con la clave de viaje; las pistas de este mapa no valen en otro.
                if (!enMapa(m)) {
                    if (++salidas > 3) { terminar(m, false, "salí del mapa del Maestro varias veces (ahora en ${m.mapaActual})"); return }
                    m.linea("Cambio de clase: ya no estoy en el mapa del Maestro (${m.mapaActual}); vuelvo."); pasar(m, Fase.VIAJAR); viajar(m); return
                }
                if (edad > 60_000) {
                    // Una vez más con la clave de viaje (deja al lado del Mestre) antes de rendirse.
                    if (viagem != null && reviajes < 1) { reviajes++; m.linea("Cambio de clase: no veo al Maestro; viajo otra vez con su clave de viaje."); pasar(m, Fase.VIAJAR); viajar(m); return }
                    terminar(m, false, "no encontré al Maestro (${nombres.joinToString(" o ").ifBlank { "sin nombre" }}) en $mapa" + vistos(m)); return
                }
                val p = m.posicion ?: return
                val encontrado = buscar(m)
                val n = encontrado?.first
                if (n != null && dist(p, n.x, n.y) <= 3) {
                    npc = n.gid; npcNombre = n.nombre; porPistas = encontrado.second; contesto = false
                    dudoso = !porPistas && esDudoso(m, n)
                    probados += n.gid
                    if (porPistas || dudoso) hablados++
                    rumbo = 0L; rumboDesde = -1L
                    pasar(m, Fase.DIALOGO)
                    m.linea("Cambio de clase: hablo con ${n.nombre} (${n.x},${n.y})" + when {
                        porPistas -> " (por pistas: no tiene el nombre del Maestro)"
                        dudoso -> " (tiene el nombre del Maestro pero " + (if (lugar != null) "no está donde lo pone la enciclopedia, ${lugar.first},${lugar.second}" else "hay otros que se llaman igual") + ")"
                        else -> ""
                    } + " para ser $nombre.")
                    m.enviar(TiendaPaquetes.hablar(npc)); return
                }
                // Camina hacia el mismo NPC 25 s sin llegar (una pared, otro piso): se deja y se busca otro.
                if (n != null) {
                    if (n.gid != rumbo) { rumbo = n.gid; rumboDesde = m.ahora }
                    else if (m.ahora - rumboDesde > 25_000) {
                        probados += n.gid; rumbo = 0L; rumboDesde = -1L
                        m.linea("Cambio de clase: no llego hasta ${n.nombre}; busco otro."); return
                    }
                }
                if (ultimoPaso >= 0 && m.ahora - ultimoPaso < 2_500) return
                val (x, y) = n?.let { it.x to it.y } ?: mestre?.takeIf { PlanDeClase.igual(it.mapa, mapa) }?.let { it.x to it.y } ?: return
                ultimoPaso = m.ahora
                val cas = m.casillas(m.mapaActual)
                val fin = cas?.let { Camino.buscar(it, p, x to y, cerca = 3)?.take(10)?.lastOrNull() } ?: (x to y)
                m.enviar(TiendaPaquetes.mover(fin.first, fin.second))
            }
            Fase.DIALOGO -> when {
                // Un NPC por pistas (o uno dudoso con su nombre) que no contesta en 8 s no era el Mestre (un portal, un adorno): otro.
                (porPistas || dudoso) && !contesto && edad > 8_000 -> { if (!otroNpc(m, "$npcNombre no contestó")) terminar(m, false, "el NPC no contestó") }
                edad > 45_000 -> if (!otroNpc(m, "$npcNombre no terminó su diálogo")) terminar(m, false, "el Maestro no terminó su diálogo")
            }
            Fase.CONFIRMAR -> if (edad > 20_000 && !otroNpc(m, "hablé con $npcNombre y la clase no cambió")) terminar(m, false, "hablé con el Maestro pero la clase no cambió")
            Fase.LISTO -> Unit
        }
    }

    /**
     * Con un NPC encontrado por pistas (o uno dudoso con el nombre del Mestre) que no resultó el Mestre: cierra su diálogo y vuelve
     * a buscar con los que quedan (hasta 4 probados). False si era el del nombre del Mestre en su lugar (no se prueba otro: algo
     * más falló) o ya se probaron 4.
     */
    private fun otroNpc(m: ManosDelMandado, porQue: String): Boolean {
        if (!(porPistas || dudoso) || hablados >= MAX_PROBADOS) return false
        soltarDialogo(m)
        m.linea("Cambio de clase: $porQue; pruebo con otro NPC.")
        npc = 0L; npcNombre = ""; dialogoCerrado = false; siguientes = 0; elegidas = 0; contesto = false; porPistas = false; dudoso = false
        pasar(m, Fase.NPC)
        return true
    }

    private fun exitoso(m: ManosDelMandado) = terminar(m, true, "ahora es $nombre")

    /**
     * Se cortó la conexión a mitad de la visita: termina sin contar como intento fallido (la sesión retoma la vuelta a cazar).
     * Antes seguía «en curso» y, al reconectar, sus relojes y su NPC de antes la daban por fallida (el diálogo o la confirmación
     * vencidos): sumaba un fallo y la app esperaba 10 min para volver con el Mestre.
     */
    fun interrumpir() {
        if (terminado) return
        interrumpida = true; motivo = "se cortó la conexión"; fase = Fase.LISTO
    }

    /**
     * El servidor abrió el diálogo de un NPC sin que la app le hablara (al entregar la prueba lleva al Mestre y puede abrirlo
     * él): la visita lo toma y lo contesta con la misma regla. Antes ese diálogo se quedaba abierto y había que entrar a aceptar.
     */
    fun adoptar(m: ManosDelMandado, gid: Long) {
        if (terminado || (npc != 0L && npc != gid)) return
        // Un paquete tardío del NPC que ya se descartó (se buscaba otro) no lo vuelve a tomar.
        if (npc == 0L && gid in probados) return
        // Solo uno que puede ser el Mestre: en su mapa o con su nombre (v1.211). Antes, en el camino, tomaba el diálogo de cualquier NPC
        // (uno que se abre al pasar, uno de evento), contestaba su menú con la regla de la clase y la visita contaba como fallida.
        val enSuMapa = PlanDeClase.igual(m.mapaActual, mapa.substringBefore('@')) || PlanDeClase.igual(m.mapaActual, mestre?.mapa)
        if (npc == 0L && !enSuMapa && m.entidades().firstOrNull { it.gid == gid }?.let { conSuNombre(it) } != true) return
        if (npc == 0L) m.linea("Cambio de clase: el servidor abrió el diálogo de un NPC; lo contesto para ser $nombre.")
        if (npc != gid) { npcNombre = m.entidades().firstOrNull { it.gid == gid }?.nombre ?: "el NPC"; porPistas = false; dudoso = false; probados += gid; menuPendiente = false }
        npc = gid; contesto = true; fase = Fase.DIALOGO; desde = m.ahora
    }

    fun dialogoTexto(gid: Long, texto: String) { if (gid == npc && !terminado) { contesto = true; limpiar(texto).takeIf { it.isNotBlank() }?.let { dialogo += it } } }

    /** Ya le habla al Mestre: su diálogo está abierto o se cerró y se espera el cambio (v1.284). */
    val hablando: Boolean get() = !terminado && (fase == Fase.DIALOGO || fase == Fase.CONFIRMAR)

    /**
     * La ventana de confirmación del juego (ZC_RAGIDLE_CONFIRMAR, v1.284) mientras habla con el Mestre: true = contestar que sí. Solo si
     * habla del cambio o de esta clase (y de ninguna otra) y no es para dejar algo; si no, que no (como cerrarla en el juego). Antes la app no
     * la contestaba: si el Mestre preguntaba así, su diálogo se cerraba, la clase no cambiaba y la visita contaba como fallida.
     */
    fun pregunta(m: ManosDelMandado, texto: String): Boolean {
        if (!hablando) return false
        val t = limpiar(texto)
        dialogo += "Pregunta: $t"
        val si = confirma(t, objetivo, otras, renacer)
        m.linea("Cambio de clase: el juego pregunta «$t»; " + if (si) "contesto que sí." else "contesto que no (no es para ser $nombre).")
        // Lo que se espera tras la confirmación cuenta desde ahora (el servidor cambia la clase al contestar).
        if (si) { contesto = true; if (fase == Fase.CONFIRMAR) desde = m.ahora }
        return si
    }

    /** Lo último que dijo el Mestre (y su menú), para el aviso cuando no se pudo (v1.284). Vacío si no dijo nada. */
    fun loQueDijo(n: Int = 3): String = dialogo.takeLast(n).joinToString(" / ")

    /** El NPC espera «siguiente» (hasta 20 veces en toda la charla). */
    fun siguiente(m: ManosDelMandado, gid: Long) {
        if (gid != npc || terminado || siguientes >= 20) return
        contesto = true; menuPendiente = false
        siguientes++; m.enviar(Escritor(6).u16(185).u32(gid).bytes())
    }

    fun menu(m: ManosDelMandado, gid: Long, texto: String) {
        if (gid != npc || terminado) return
        contesto = true; menuPendiente = true
        dialogo += "Menú: " + opciones(texto).joinToString(" | ")
        // Un NPC por pistas solo cuenta si lo que dijo o su menú hablan de la clase o del cambio (si no, un «Sim» podía ser otra
        // cosa: un teletransporte, guardar el punto…).
        val deLaClase = !porPistas || nombra(dialogo.joinToString(" ") + " " + texto, objetivo) || PALABRAS_DEL_CAMBIO.any { it in norm(dialogo.joinToString(" ") + " " + texto) }
        val op = if (elegidas < 3 && deLaClase) opcion(texto, objetivo, otras, dialogo, renacer) else null
        if (op == null) {
            if (!opciones(texto).any { nombra(it, otras) } && otroNpc(m, "$npcNombre no es el Maestro (su menú: ${opciones(texto).joinToString(" | ")})")) return
            terminar(m, false, "el menú del Maestro no nombra a $nombre con claridad; no elegí nada"); return
        }
        elegidas++; menuPendiente = false
        m.linea("Cambio de clase: elijo «${opciones(texto)[op - 1]}».")
        m.enviar(Escritor(7).u16(184).u32(npc).u8(op).bytes())
    }

    fun cerrado(m: ManosDelMandado, gid: Long) {
        if (gid != npc || terminado) return
        contesto = true; menuPendiente = false
        m.enviar(TiendaPaquetes.cerrarDialogo(gid)); dialogoCerrado = true
        if (fase == Fase.DIALOGO) pasar(m, Fase.CONFIRMAR)
    }

    companion object {
        /** Palabras de nombres de NPC que no delatan a ningún Mestre en particular. */
        // «high» y «alto» (v1.185): en el mapa de la Valquiria están los guías de todas las trascendidas (High Priest, High Wizard…).
        private val GENERICAS = setOf("mestre", "master", "guilda", "guild", "guildsman", "senior", "veterano", "guia", "classe", "class", "capitao", "captain",
            "high", "alto", "aprendiz", "novice")
        /** A cuántos NPCs encontrados por pistas se les habla como mucho antes de rendirse. */
        const val MAX_PROBADOS = 4
        /**
         * A cuántas casillas del lugar de la enciclopedia lo que haya ahí ya se ve (el servidor manda lo que está a unas 14): más
         * lejos, un NPC con el nombre del Mestre fuera de ese lugar espera a que se acerque (v1.205).
         */
        private const val VISTA_DEL_LUGAR = 9
        /** A dónde va tras renacer (nivel 1): el Campo de Prontera de los Poring. */
        const val MAPA_TRAS_RENACER = "prt_fild08"
        /** Los nombres de las trascendidas (en portugués y en inglés), para no confirmar al guía de otra en el mapa de la Valquiria. */
        private val TRASCENDIDAS_NOMBRES = listOf("Lorde", "Lord Knight", "Paladino", "Paladin", "Sumo Sacerdote", "High Priest", "Mestre", "Champion",
            "Arquimago", "High Wizard", "Professor", "Scholar", "Mestre-Ferreiro", "Whitesmith", "MasterSmith", "Criador", "Creator", "Biochemist",
            "Atirador de Elite", "Sniper", "Menestrel", "Clown", "Minstrel", "Cigana", "Gypsy", "Algoz", "Assassin Cross", "Desordeiro", "Stalker")
        /**
         * Lo que un diálogo dice cuando habla de cambiar de clase (para confiar en un NPC encontrado por pistas). Frases del cambio,
         * no palabras sueltas: «prova», «troca» o «classe» solas también salen en el examinador de la prueba («¿quiere desistir
         * de la prueba?») y un «Sim» ahí la abandonaba.
         */
        private val PALABRAS_DEL_CAMBIO = listOf("mudar de classe", "trocar de classe", "troca de classe", "mudanca de classe", "nova classe",
            "mudar de profissao", "trocar de profissao", "tornar se", "evoluir", "evolucao")
        /** Una pregunta para dejar o perder algo: nunca se le contesta con un «Sim» a secas. */
        private val PELIGRO = listOf("desist", "abandon", "recomec", "cancel", "reinici", "perder", "apagar", "esquec", "resetar", "redefin")
        /** Lo que la Valquiria avisa al renacer (vuelve al nivel 1): ahí no frena. */
        private val PELIGRO_DEL_RENACER = setOf("recomec", "reinici", "perder", "resetar", "redefin")
        /** Nombres de trascendidas que también son palabras comunes (Champion, Scholar y Creator en portugués). */
        private val PALABRAS_COMUNES = setOf("mestre", "professor", "criador")
        /** Especies de «NPC» que no son personas: portales (45, 139) e invisibles (111, 844, 32767). */
        private val NO_SON_NPC = setOf(45, 139, 111, 844, 32767)

        /** Palabras que confirman (raíces: «Mudar de classe», «Troca», «Evoluir», «Quero», «Aceito», «Continuar»…). */
        private val AFIRMA = listOf("sim", "si", "quer", "aceit", "confirm", "torn", "pront", "vamos", "claro", "mud", "troc", "evolu", "desej",
            "continu", "prossegu", "avanc", "comecar", "iniciar", "yes", "ok")
        private val NIEGA = listOf("nao", "no", "cancel", "sair", "depois", "desist", "voltar", "talvez", "nunca", "fechar", "adeus", "tchau",
            "esquec", "outra hora", "agora nao", "ainda nao")

        fun limpiar(s: String): String = s.replace(Regex("\\^[0-9a-fA-F]{6}"), "").replace("\u0000", "").trim()

        /**
         * Si una pregunta del juego (la ventana de confirmación) es la del cambio a [objetivo] (v1.284): nombra la clase o el cambio (o, al
         * renacer, el renacimiento), no nombra otra de las que se pueden elegir y no es para dejar algo (desistir, cancelar…; al renacer,
         * volver al nivel 1 sí es lo que se busca).
         */
        fun confirma(texto: String, objetivo: List<String>, otras: List<String>, renacer: Boolean = false): Boolean {
            val t = " " + norm(texto) + " "
            if (PELIGRO.any { w -> t.contains(" $w") && !(renacer && w in PELIGRO_DEL_RENACER) }) return false
            val delCambio = PALABRAS_DEL_CAMBIO.any { it in t }
            // Al renacer (como en el menú de la Valquiria): «Renascer» lo dice todo; si no, que no cuente otras trascendidas.
            if (renacer) return nombra(texto, objetivo) || (delCambio && !nombra(texto, otras.filter { norm(it) !in PALABRAS_COMUNES }))
            if (nombra(texto, otras)) return false
            return nombra(texto, objetivo) || delCambio
        }

        /** El nivel de clase volvió a 1 (de 2 o más) hablando con el Mestre: es la clase nueva (v1.284; el juego empieza cada clase en el 1). */
        fun cambioPorNivel(antes: Int, ahora: Int): Boolean = antes >= 2 && ahora == 1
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
        fun opcion(menu: String, objetivo: List<String>, otras: List<String>, dialogo: List<String>, renacer: Boolean = false): Int? {
            val ops = opciones(menu)
            val conObjetivo = ops.withIndex().filter { (_, o) -> nombra(o, objetivo) && !nombra(o, otras) && !niega(o) }
            if (conObjetivo.size == 1) return conObjetivo[0].index + 1
            if (conObjetivo.size > 1 || ops.any { nombra(it, otras) || nombra(it, objetivo) }) return null
            val si = ops.withIndex().filter { (_, o) -> afirma(o) && !niega(o) }
            if (si.size != 1) return null
            // Lo que preguntó justo antes de este menú: si es para dejar algo (desistir de la prueba, cancelar, perder…), un «Sim»
            // a secas no se manda nunca.
            val pregunta = dialogo.dropLastWhile { it.startsWith("Menú: ") }.takeLastWhile { !it.startsWith("Menú: ") }.joinToString(" ")
            val p = " " + norm(pregunta) + " "
            // Al renacer la Valquiria avisa que «recomeça» del nivel 1 (que pierde los niveles, que se reinician): eso es lo que se busca
            // (v1.200: antes solo «recomeça»; con «perderá» o «reinicia» no confirmaba nunca). Desistir, abandonar o cancelar siguen frenando.
            if (PELIGRO.any { w -> p.contains(" $w") && !(renacer && w in PELIGRO_DEL_RENACER) }) return null
            val dijo = dialogo.filterNot { it.startsWith("Menú: ") }.joinToString(" ")
            // Al renacer (v1.200): se confirma si lo que dijo habla de renacer, o si no nombra otra clase sin contar «mestre», «professor»
            // ni «criador», que también son palabras. Antes la Valquiria que contaba las trascendidas («podrá ser Lorde, Paladino…») o
            // decía «mestre» no se contestaba nunca.
            if (renacer) return if (nombra(dijo, objetivo) || !nombra(dijo, otras.filter { norm(it) !in PALABRAS_COMUNES })) si[0].index + 1 else null
            // Ninguna opción nombra una clase: es el Mestre de esta (la oferta del servidor llevó con él), así que se confirma,
            // salvo que lo que dijo hable de otra clase de las que se pueden elegir (el Mestre del Espadachín no preguntaba con
            // el nombre de la clase y la app no confirmaba: había que entrar a aceptar).
            return if (!nombra(dijo, otras)) si[0].index + 1 else null
        }
    }
}
