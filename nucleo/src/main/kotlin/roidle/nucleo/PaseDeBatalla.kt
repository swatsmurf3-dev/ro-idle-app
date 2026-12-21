package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max

/**
 * Una misión del pase de batalla de la temporada (ZC_RAGIDLE_TEMPORADA 4027: `passe.diarias.objetivos` y
 * `passe.semanais.objetivos`, como `renderObjetivoHtml` del cliente): matar [alvo] de [mobId].
 * [paga] = false: ya se completaron las que cuentan ese día o bloque, esta no suma XP.
 */
data class MisionDelPase(
    val id: String, val texto: String, val mobId: Int?, val alvo: Int, val progreso: Int,
    val concluida: Boolean, val paga: Boolean, val semanal: Boolean,
    /** El botón «Caçar» del juego: null si no lo trae; false con [cazarMotivo] (p. ej. nivel insuficiente). */
    val cazarPuede: Boolean?, val cazarMotivo: String,
    /** El juego deja cambiarla por otro monstruo («Trocar missão», `trocavel`; v1.317), al precio de [EstadoDelPase.cambio]. */
    val trocable: Boolean = false,
) {
    val faltan: Int get() = max(0, alvo - progreso)
    val pendiente: Boolean get() = !concluida && faltan > 0
}

data class EstadoDelPase(
    val nivel: Int, val niveles: Int, val xpNoNivel: Int, val xpPorNivel: Int,
    val misiones: List<MisionDelPase>,
    /** Premios de nivel listos para recoger («Resgatar» / «Coletar todos» del juego). */
    val premiosListos: Int,
    /** «X de Y concluídas» de las diarias y de las semanales (Y = las que suman XP). */
    val diarias: Pair<Int, Int>?, val semanales: Pair<Int, Int>?,
    /** Lo que cuesta cambiar una misión y si alcanza el zeny (`trocaDeMissao`; v1.317). */
    val cambio: CambioDeMision? = null,
    /** Las semanales por derrotas (`semanais` con `meta`; v1.317), si son de ese tipo. */
    val semanalPorDerrotas: SemanalPorDerrotas? = null,
) {
    /** «Trocar missão»: [precio] en zeny; [puede] = false si no alcanza (el juego lo dice: «Zeny insuficiente»). */
    data class CambioDeMision(val precio: Long, val puede: Boolean)

    /**
     * Las semanales por derrotas (`ehSemanalPorAbates` del cliente): «Abates na semana» [derrotas] de [meta]; cada [porMarco] derrotas, un
     * marco que da [xpPorMarco] de XP del pase. «Contam os monstros do nível [nivelMinimo] para cima (até [nivelesAbajo] níveis abaixo do
     * seu)»: los de más abajo no suman.
     */
    data class SemanalPorDerrotas(val meta: Int, val derrotas: Int, val porMarco: Int, val marcos: Int, val marcosHechos: Int,
                                  val xpPorMarco: Int?, val nivelMinimo: Int?, val nivelesAbajo: Int?) {
        val pendiente: Boolean get() = derrotas < meta && marcosHechos < marcos

        /**
         * La parte de lo que se mata en [mapa] (sin [evitar] ni los jefes, por cuántos hay de cada uno, como [MotorDeCaza.rendimiento]) que
         * suma a la semana: la de los monstruos de nivel [nivelMinimo] o más. 1 si no dice el nivel.
         */
        fun parteQueCuenta(mapa: String, evitar: Set<Int>, datos: DatosDelJuego): Double {
            val min = nivelMinimo ?: return 1.0
            val atacados = datos.mapas[mapa]?.spawn.orEmpty().filter { (id, _) -> id !in evitar && datos.monstruo(id, mapa)?.jefe != true }
            val total = atacados.sumOf { it.second }
            if (total <= 0) return 1.0
            return atacados.filter { (id, _) -> (datos.monstruo(id, mapa)?.nivel ?: 0) >= min }.sumOf { it.second }.toDouble() / total
        }

        fun texto(): String = "semana: ${"%,d".format(derrotas).replace(',', '.')} de ${"%,d".format(meta).replace(',', '.')} derrotas" +
            (nivelMinimo?.let { " (cuentan desde el nivel $it)" } ?: "")

        companion object {
            /** Como `corpoDasSemanaisPorAbatesHtml` del cliente; null si no es de este tipo (sin `meta`). */
            fun leer(b: JSONObject?): SemanalPorDerrotas? {
                if (b == null) return null
                val meta = b.optDouble("meta", Double.NaN).takeIf { it.isFinite() && it > 0 }?.toInt() ?: return null
                fun entero(k: String): Int? = b.optDouble(k, Double.NaN).takeIf { it.isFinite() }?.toInt()
                val marcos = max(0, entero("marcos") ?: 0)
                return SemanalPorDerrotas(max(1, meta), (entero("abates") ?: 0).coerceIn(0, max(1, meta)), max(1, entero("abatesPorMarco") ?: 1),
                    marcos, (entero("marcosFeitos") ?: 0).coerceIn(0, marcos), entero("xpPorObjetivo"), entero("nivelMinimo")?.let { max(1, it) },
                    entero("niveisAbaixo"))
            }
        }
    }

    companion object {
        fun leer(passe: JSONObject): EstadoDelPase {
            val l = ArrayList<MisionDelPase>()
            fun bloque(b: JSONObject?, semanal: Boolean): Pair<Int, Int>? {
                b ?: return null
                val a = b.optJSONArray("objetivos") ?: JSONArray()
                for (i in 0 until a.length()) {
                    val o = a.optJSONObject(i) ?: continue
                    val c = o.optJSONObject("cacar")
                    l += MisionDelPase(
                        o.optString("id"), o.optString("texto"), o.optInt("mobId", 0).takeIf { it > 0 },
                        max(1, o.optInt("alvo", 1)), max(0, o.optInt("progresso", 0)), o.optBoolean("concluido", false),
                        o.opt("paga") != false, semanal, c?.let { if (it.has("pode")) it.optBoolean("pode") else null }, c?.optString("texto").orEmpty(),
                        trocable = o.opt("trocavel") == true,
                    )
                }
                return if (b.has("concluidas") && b.has("queContam")) b.optInt("concluidas") to b.optInt("queContam") else null
            }
            val d = bloque(passe.optJSONObject("diarias"), false)
            val s = bloque(passe.optJSONObject("semanais"), true)
            val premios = passe.optJSONArray("premios")?.let { a -> (0 until a.length()).count { a.optJSONObject(it)?.optString("situacao") == "AVAILABLE" } } ?: 0
            val cambio = passe.optJSONObject("trocaDeMissao")?.let { t ->
                t.optDouble("precoZeny", Double.NaN).takeIf { it.isFinite() && it >= 0 }?.let { CambioDeMision(it.toLong(), t.opt("pode") == true) }
            }
            return EstadoDelPase(passe.optInt("nivel"), max(1, passe.optInt("niveis", 1)), passe.optInt("xpNoNivel"), max(1, passe.optInt("xpPorNivel", 1)), l, premios, d, s,
                cambio, SemanalPorDerrotas.leer(passe.optJSONObject("semanais")))
        }
    }
}

/**
 * El estado de la temporada como lo guarda el cliente (`onTemporadaRecebida`): completo (v 2 o 3, con `rev`) o
 * parcial (v 4: `de`, `rev`, `trocas` = [[camino], valor]) sobre el anterior. Se pide con CZ 4026 {acao: pedir, base: rev}.
 */
class TemporadaDelServidor {
    var estado: JSONObject? = null
        private set
    val rev: Int? get() = estado?.opt("rev")?.let { (it as? Number)?.toInt() }

    enum class Resultado { ACTUALIZADO, PEDIR_ENTERO, NADA }

    fun recibir(texto: String): Resultado {
        val t = try { JSONObject(texto) } catch (e: Exception) { return Resultado.NADA }
        when (t.optInt("v")) {
            2, 3 -> { estado = t; return Resultado.ACTUALIZADO }
            4 -> {
                val e = estado ?: return Resultado.PEDIR_ENTERO
                val de = (t.opt("de") as? Number)?.toInt()
                val trocas = t.optJSONArray("trocas")
                if (de == null || de != rev || trocas == null) return Resultado.PEDIR_ENTERO
                val nuevo = aplicarTrocas(e, trocas) ?: return Resultado.PEDIR_ENTERO
                nuevo.put("rev", t.opt("rev") ?: JSONObject.NULL)
                nuevo.put("resultado", t.opt("resultado") ?: JSONObject.NULL)
                estado = nuevo
                return Resultado.ACTUALIZADO
            }
            else -> return Resultado.NADA
        }
    }

    /** El pase de batalla del estado (null si no llegó o no trae). */
    fun pase(): EstadoDelPase? = estado?.optJSONObject("passe")?.let { EstadoDelPase.leer(it) }

    /** Lo que contestó el servidor a la última acción (`resultado`), si trae. */
    fun resultado(): JSONObject? = estado?.optJSONObject("resultado")

    /**
     * Recoger todos los premios del pase que ya están liberados (v1.211): el «Resgatar todos» de la ventana de la Temporada (CZ 4026
     * {acao: resgatar-todos, base: rev}). «O passe é da conta. Prêmio liberado fica esperando você resgatar na janela», y la temporada
     * tiene fecha de fin.
     */
    fun resgatarTodos(): ByteArray {
        val o = JSONObject().put("acao", "resgatar-todos")
        rev?.let { o.put("base", it) }
        return Armar.json(CZ_ACAO, o.toString())
    }

    /**
     * Cambiar la misión [id] por otro monstruo (v1.317): el «Trocar missão» de la ventana de la Temporada (CZ 4026 {acao: trocar-missao,
     * id, base: rev}). «Um novo monstro é sorteado e o progresso dela volta a zero»; cuesta el zeny de `trocaDeMissao`.
     */
    fun trocarMision(id: String): ByteArray {
        val o = JSONObject().put("acao", "trocar-missao").put("id", id)
        rev?.let { o.put("base", it) }
        return Armar.json(CZ_ACAO, o.toString())
    }

    companion object {
        const val CZ_ACAO = 4026
    }

    private fun aplicarTrocas(base: JSONObject, trocas: JSONArray): JSONObject? {
        val raiz = JSONObject().put("r", JSONObject(base.toString()))
        for (i in 0 until trocas.length()) {
            val troca = trocas.optJSONArray(i) ?: return null
            val camino = troca.optJSONArray(0) ?: return null
            val valor = if (troca.length() > 1) troca.opt(1) else JSONObject.NULL
            var cont: Any = raiz
            var llave: Any = "r"
            for (j in 0 until camino.length()) {
                val k = camino.get(j)
                if (k == "__proto__" || k == "constructor" || k == "prototype") return null
                val sig = leer(cont, llave)
                if (sig !is JSONObject && sig !is JSONArray) return null
                cont = sig; llave = k
            }
            if (!poner(cont, llave, valor)) return null
        }
        return raiz.optJSONObject("r")
    }

    private fun indice(k: Any): Int? = (k as? Number)?.toInt() ?: (k as? String)?.toIntOrNull()
    private fun leer(c: Any, k: Any): Any? = when (c) {
        is JSONObject -> c.opt(k.toString())
        is JSONArray -> indice(k)?.let { c.opt(it) }
        else -> null
    }
    private fun poner(c: Any, k: Any, v: Any?): Boolean = try {
        when (c) {
            is JSONObject -> { c.put(k.toString(), v ?: JSONObject.NULL); true }
            is JSONArray -> indice(k)?.let { c.put(it, v ?: JSONObject.NULL); true } ?: false
            else -> false
        }
    } catch (e: Exception) { false }
}

/**
 * Las misiones de cazar del pase, una a la vez con todo el grupo: se elige un monstruo (el que más personajes
 * necesitan), el grupo va al mapa donde más rápido lo matan sin riesgo y caza solo a ese monstruo; cuando nadie lo
 * necesita, sigue con el siguiente.
 */
object PilotoDelPase {
    data class Pendiente(val quien: String, val mision: MisionDelPase)
    data class Objetivo(val mobId: Int, val pendientes: List<Pendiente>) {
        val faltan: Int get() = pendientes.sumOf { it.mision.faltan }
    }

    /** Lo que cuenta: misiones de matar sin terminar que suman XP, sin jefes (el bot no los caza) ni [descartados]. */
    fun pendientes(porPersonaje: Map<String, EstadoDelPase?>, descartados: Set<Int>, datos: DatosDelJuego): List<Pendiente> =
        porPersonaje.flatMap { (quien, e) ->
            e?.misiones.orEmpty().filter { m ->
                m.pendiente && m.paga && m.mobId != null && m.mobId !in descartados && datos.monstruos[m.mobId]?.jefe != true
            }.map { Pendiente(quien, it) }
        }

    /**
     * El monstruo a cazar: se sigue con [actual] mientras alguien lo necesite (misión por misión); si no, el que más
     * personajes necesitan, luego el de alguna diaria (se reinician antes), luego el que menos falta.
     */
    fun elegir(porPersonaje: Map<String, EstadoDelPase?>, actual: Int?, descartados: Set<Int>, datos: DatosDelJuego): Objetivo? {
        val porMob = pendientes(porPersonaje, descartados, datos).groupBy { it.mision.mobId!! }
        if (porMob.isEmpty()) return null
        actual?.let { a -> porMob[a]?.let { return Objetivo(a, it) } }
        val (mob, l) = porMob.entries.sortedWith(compareBy<Map.Entry<Int, List<Pendiente>>>(
            { e -> -e.value.map { it.quien }.distinct().size },
            { e -> if (e.value.any { !it.mision.semanal }) 0 else 1 },
            { e -> e.value.sumOf { it.mision.faltan } },
            { e -> e.key },
        )).first().toPair()
        return Objetivo(mob, l)
    }

    /**
     * Lo que se prefiere un mapa donde todo lo que se mata suma a la semanal por derrotas que falta (v1.317): un desempate entre mapas que
     * rinden parejo, para no cazar la semana entera monstruos de nivel tan bajo que no cuentan.
     */
    const val PREFERENCIA_SEMANAL = 0.02

    /** El factor del valor de [mapa] por la semanal por derrotas de [e] (1 si no la hay, ya se terminó o no se sabe). */
    fun factorSemanal(e: EstadoDelPase?, mapa: String, evitar: Set<Int>, datos: DatosDelJuego): Double {
        val s = e?.semanalPorDerrotas?.takeIf { it.pendiente } ?: return 1.0
        return 1.0 + PREFERENCIA_SEMANAL * s.parteQueCuenta(mapa, evitar, datos)
    }

    /** Como mucho esta parte del zeny que sobra de la reserva se gasta en cambiar una misión (v1.317). */
    const val PARTE_DEL_ZENY_PARA_CAMBIAR = 0.1

    /**
     * La misión de [e] que conviene cambiar por otro monstruo (v1.317, «Trocar missão»): una que suma XP, sin terminar, que el juego deja
     * cambiar y que no se puede hacer ([imposible]: un jefe, que el bot no caza, o un monstruo sin un mapa abierto y seguro). Solo si el
     * juego dice que alcanza el zeny y el precio es como mucho [PARTE_DEL_ZENY_PARA_CAMBIAR] de lo que sobra de la reserva ([zenyLibre]).
     * Primero las diarias (se reinician antes).
     */
    fun paraCambiar(e: EstadoDelPase, zenyLibre: Long, imposible: (MisionDelPase) -> Boolean): MisionDelPase? {
        val c = e.cambio ?: return null
        if (!c.puede || c.precio > zenyLibre * PARTE_DEL_ZENY_PARA_CAMBIAR) return null
        return e.misiones.filter { it.trocable && it.pendiente && it.paga && it.mobId != null && it.id.isNotBlank() && imposible(it) }
            .minByOrNull { if (it.semanal) 1 else 0 }
    }

    /** [abatesHora]: los de ese monstruo por hora (sin los demás que el bot mata para defenderse, v1.271). */
    data class Mapa(val mapa: String, val abatesHora: Double, val ignorar: List<Int>, val riesgo: Riesgo)

    /**
     * El mapa para cazar [mob]: donde aparece (catálogo del servidor y wiki), que el de menor nivel ya abre ([nivelMin]),
     * con el riesgo dentro de lo que cubren las pociones; el que más de ese monstruo mata por hora ([simular]: abates por
     * hora y riesgo cazando solo a ese monstruo, ignorando a los demás). Null si no hay ninguno seguro.
     *
     * [proteger] (v1.271, [Ignorados.proteger]): de los que se ignorarían, quita los agresivos que hacen daño y se vencen (el bot también
     * los mata para que no se junten); de lo que se mata por hora, a [mob] le toca su parte ([parteDe]).
     */
    fun mapaPara(mob: Int, nivelMin: Int, datos: DatosDelJuego, catalogo: Catalogo?,
                 proteger: ((mapa: String, ignorar: Set<Int>) -> Set<Int>)? = null,
                 simular: (mapa: String, ignorar: Set<Int>) -> Pair<Double, Riesgo>?): Mapa? {
        val candidatos = (datos.mapas.filter { (_, i) -> i.spawn.any { it.first == mob } }.keys +
            catalogo?.mapas?.filter { m -> m.monstruos.any { it.id == mob } }?.map { it.id }.orEmpty()).distinct()
            .filter { m -> datos.mapas[m]?.spawn?.isNotEmpty() == true }
            .filter { m -> (catalogo?.mapa(m)?.nivelQueAbre ?: datos.mapas[m]?.abre ?: 1) <= nivelMin }
        val opciones = candidatos.mapNotNull { m ->
            val todos = (datos.mapas[m]?.spawn.orEmpty().map { it.first } + catalogo?.mapa(m)?.monstruos.orEmpty().map { it.id }).toSet() - mob
            val ignorar = proteger?.invoke(m, todos)?.minus(mob) ?: todos
            simular(m, ignorar)?.let { (abates, riesgo) -> Mapa(m, abates * parteDe(mob, m, ignorar, datos), ignorar.sorted(), riesgo) }
        }.filter { it.abatesHora > 0 }
        return opciones.filter { it.riesgo.orden <= Riesgo.POCIONES.orden }.maxByOrNull { it.abatesHora }
    }

    /**
     * La parte de [mob] en lo que se mata en [mapa] ignorando a [ignorar] (v1.271): por cuántos hay de cada uno, sin los MVP (como
     * [MotorDeCaza.rendimiento]). 1 si solo se lo mata a él.
     */
    fun parteDe(mob: Int, mapa: String, ignorar: Set<Int>, datos: DatosDelJuego): Double {
        val atacados = datos.mapas[mapa]?.spawn.orEmpty().filter { (id, _) -> id !in ignorar && datos.monstruo(id, mapa)?.jefe != true }
        val total = atacados.sumOf { it.second }
        val suyo = atacados.filter { it.first == mob }.sumOf { it.second }
        return if (total <= 0 || suyo <= 0) 1.0 else suyo.toDouble() / total
    }
}
