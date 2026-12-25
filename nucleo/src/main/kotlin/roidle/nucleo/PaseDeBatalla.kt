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
) {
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
                    )
                }
                return if (b.has("concluidas") && b.has("queContam")) b.optInt("concluidas") to b.optInt("queContam") else null
            }
            val d = bloque(passe.optJSONObject("diarias"), false)
            val s = bloque(passe.optJSONObject("semanais"), true)
            val premios = passe.optJSONArray("premios")?.let { a -> (0 until a.length()).count { a.optJSONObject(it)?.optString("situacao") == "AVAILABLE" } } ?: 0
            return EstadoDelPase(passe.optInt("nivel"), max(1, passe.optInt("niveis", 1)), passe.optInt("xpNoNivel"), max(1, passe.optInt("xpPorNivel", 1)), l, premios, d, s)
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
 * Las misiones de cazar del pase, una a la vez con todo el grupo: se elige un monstruo (el que antes termina misiones, [elegir]), el grupo
 * va al mapa donde más rápido lo matan sin riesgo y caza solo a ese monstruo; cuando nadie lo necesita, sigue con el siguiente. Ninguna se
 * salta por lo que rinda su mapa (v1.359).
 */
object PilotoDelPase {
    data class Pendiente(val quien: String, val mision: MisionDelPase)
    data class Objetivo(val mobId: Int, val pendientes: List<Pendiente>) {
        val faltan: Int get() = pendientes.sumOf { it.mision.faltan }
        /** De la misión diaria de alguno (se reinician antes que las semanales). */
        val diaria: Boolean get() = pendientes.any { !it.mision.semanal }
        /**
         * Lo que cuesta cada misión, en horas, matando [abatesHora] por hora: en grupo cada baja les cuenta a todos los que la necesitan, así
         * que en lo que tarda la del que más le falta se terminan todas.
         */
        fun horasPorMision(abatesHora: Double): Double = pendientes.maxOf { it.mision.faltan } / abatesHora / pendientes.size
    }

    /** Lo que eligió [elegir]: qué cazar y dónde (null = nada ahora) y, de lo que miró, lo que no tiene un mapa seguro ([sinMapa]). */
    data class Eleccion(val elegido: Pair<Objetivo, Mapa>?, val sinMapa: List<Int> = emptyList())

    /** Lo que cuenta: misiones de matar sin terminar que suman XP, sin jefes (el bot no los caza) ni [descartados]. */
    fun pendientes(porPersonaje: Map<String, EstadoDelPase?>, descartados: Set<Int>, datos: DatosDelJuego): List<Pendiente> =
        porPersonaje.flatMap { (quien, e) ->
            e?.misiones.orEmpty().filter { m ->
                m.pendiente && m.paga && m.mobId != null && m.mobId !in descartados && datos.monstruos[m.mobId]?.jefe != true
            }.map { Pendiente(quien, it) }
        }

    /**
     * El monstruo a cazar y dónde ([mapaDe]: [mapaPara] con los que cazan). Se sigue con [actual] mientras alguien lo necesite (misión por
     * misión); si no, primero los de alguna diaria (se reinician antes) y, de esos, el que menos horas cuesta por misión: el que más rápido se
     * mata, menos falta y más personajes necesitan ([Objetivo.horasPorMision]). Así se terminan más en el día.
     *
     * Ninguno se salta por lo que rinde: el lento va después. Hasta la v1.358 se dejaba 1 h al que daba menos del 40 % de su mejor mapa, y como
     * cazar a uno solo casi siempre da menos, quien juega por su cuenta podía dejarlos todos sin empezar ninguno (Angel, 25-dic).
     */
    fun elegir(porPersonaje: Map<String, EstadoDelPase?>, actual: Int?, descartados: Set<Int>, datos: DatosDelJuego, mapaDe: (Int) -> Mapa?): Eleccion {
        val sinMapa = ArrayList<Int>()
        fun donde(o: Objetivo): Pair<Objetivo, Mapa>? {
            val m = mapaDe(o.mobId)
            if (m == null) sinMapa += o.mobId
            return m?.let { o to it }
        }
        val (elActual, otros) = pendientes(porPersonaje, descartados, datos).groupBy { it.mision.mobId!! }.map { (mob, l) -> Objetivo(mob, l) }
            .partition { it.mobId == actual }
        elActual.firstOrNull()?.let { donde(it) }?.let { return Eleccion(it) }
        return Eleccion(otros.mapNotNull { donde(it) }.minWithOrNull(compareBy<Pair<Objetivo, Mapa>>(
            { (o, _) -> if (o.diaria) 0 else 1 },
            { (o, m) -> o.horasPorMision(m.abatesHora) },
            { (o, _) -> o.mobId },
        )), sinMapa)
    }

    /** Los de [mobs], que no tienen un mapa seguro, y por qué ([donde], con «lo» o «los»): «Draco y Succubus: ningún mapa… donde los cace…». */
    fun textoSinMapa(mobs: List<Int>, datos: DatosDelJuego, donde: (lo: String) -> String): String =
        nombres(mobs, datos) + ": " + donde(if (mobs.size == 1) "lo" else "los")

    fun nombres(mobs: List<Int>, datos: DatosDelJuego): String = Ignorados.enLista(mobs.map { datos.monstruos[it]?.nombre ?: "monstruo $it" })

    /**
     * [abatesHora]: los de ese monstruo por hora (sin los demás que el bot mata para defenderse, v1.271). [juicio]: lo decidido con los agresivos
     * de ese mapa, de donde sale [ignorar] (null si no se juzgó).
     */
    data class Mapa(val mapa: String, val abatesHora: Double, val ignorar: List<Int>, val riesgo: Riesgo, val juicio: Ignorados.Juicio? = null)

    /**
     * El mapa para cazar [mob]: donde aparece (catálogo del servidor y wiki), que el de menor nivel ya abre ([nivelMin]),
     * con el riesgo dentro de lo que cubren las pociones; el que más de ese monstruo mata por hora ([simular]: abates por
     * hora y riesgo cazando solo a ese monstruo, ignorando a los demás). Null si no hay ninguno seguro.
     *
     * [proteger] (v1.271, [Ignorados.proteger]): de los que se ignorarían, quita los agresivos que hacen daño y se vencen (el bot también
     * los mata para que no se junten); de lo que se mata por hora, a [mob] le toca su parte ([parteDe]). Con las dos formas de cazar en un mapa
     * (con la mejor munición contra [mob] o con la que sirve contra todos, [Ignorados.Juicio.peleando]), la que más de [mob] mata sin riesgo.
     */
    fun mapaPara(mob: Int, nivelMin: Int, datos: DatosDelJuego, catalogo: Catalogo?,
                 proteger: ((mapa: String, ignorar: Set<Int>) -> Ignorados.Juicio)? = null,
                 simular: (mapa: String, ignorar: Set<Int>) -> Pair<Double, Riesgo>?): Mapa? {
        val candidatos = (datos.mapas.filter { (_, i) -> i.spawn.any { it.first == mob } }.keys +
            catalogo?.mapas?.filter { m -> m.monstruos.any { it.id == mob } }?.map { it.id }.orEmpty()).distinct()
            .filter { m -> datos.mapas[m]?.spawn?.isNotEmpty() == true }
            .filter { m -> (catalogo?.mapa(m)?.nivelQueAbre ?: datos.mapas[m]?.abre ?: 1) <= nivelMin }
        val opciones = candidatos.flatMap { m ->
            val todos = (datos.mapas[m]?.spawn.orEmpty().map { it.first } + catalogo?.mapa(m)?.monstruos.orEmpty().map { it.id }).toSet() - mob
            (proteger?.invoke(m, todos)?.let { listOfNotNull(it, it.peleando) } ?: listOf(null)).mapNotNull { j ->
                val ignorar = j?.ignorar?.toSet()?.minus(mob) ?: todos
                simular(m, ignorar)?.let { (abates, riesgo) -> Mapa(m, abates * parteDe(mob, m, ignorar, datos), ignorar.sorted(), riesgo, j) }
            }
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
