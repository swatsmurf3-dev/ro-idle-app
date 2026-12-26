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
     * El pase con cada uno en su zona (v1.371): quiénes cazan su zona con «Farmar por conta própria» ([farmean]), cuántos del monstruo de la
     * misión matan por hora entre todos ([abatesHora]; juntos, [juntos]) y el riesgo del que más se arriesga. Desde la v1.375, también la EXP
     * por hora de cada uno así ([expHora], [CazaEnGrupo.expEnZonas]) y el zeny del grupo ([zenyHora]; de quien caza su zona, menos sus
     * pociones): con eso elige el mapa el autopiloto con «Farmear por mi cuenta».
     */
    data class Zonas(val farmean: Set<String>, val abatesHora: Double, val juntos: Double, val riesgo: Riesgo,
                     val expHora: Map<String, Double> = emptyMap(), val zenyHora: Double = 0.0)

    /**
     * Con «Farmear por mi cuenta» elegido, cada uno caza su zona si entre todos no matan menos que juntos (v1.375). Hasta la v1.373 pedía un 20 %
     * más, porque lo que mide el motor supone que su zona está tan llena como el mapa; lo medido en el juego dice lo contrario (26-dic, el grupo
     * de Angel en el Sótano de la Torre del Reloj F2: ≈ 1.800 por hora separados, donde el motor calcula ≈ 1.170 así y ≈ 910 juntos).
     */
    const val MEJORA_EN_ZONAS = 1.0
    /**
     * Ya separados, siguen así aunque la cuenta baje hasta aquí (v1.375): con la cuenta justo en el límite, cada 15 min se juntaban y se volvían a
     * separar (y cada vez se les cambia el «No grupo» del Bot).
     */
    const val MEJORA_PARA_SEGUIR = 0.9

    /**
     * Las misiones del pase con cada uno en su zona (v1.371; Angel, 25-dic: «también lo de las misiones del pase o temporada es buena
     * información»). El asistente del juego: en el Pase de Batalla la baja en grupo vale para cada miembro, también con «Farmar por conta
     * própria»; tienen que estar en el mismo mapa y canal (ese modo usa el canal del líder), vivos, despiertos y haber peleado hace poco,
     * y no hace falta pegarle al mismo monstruo. Así que para la misión da igual quién mate: separados matan más, y cuenta para todos.
     *
     * En el mapa que ya eligió el grupo ([juntos], para cazar solo a [mob]), cazan su zona los que no son el líder ni apoyan (ni el que se
     * queda con el Sacerdote líder), tienen «Farmar» en su bot y cazan ahí solos con el mismo filtro del grupo ([PilotoDelPase.Mapa.ignorar]:
     * a [mob] y a los agresivos que el grupo no deja juntarse), sin más riesgo que «con pociones». Los demás siguen con el líder, y ese
     * grupo también tiene que aguantar. Null si nadie puede, si los del líder no aguantan sin ellos o si entre todos matarían menos que
     * juntos ([MEJORA_EN_ZONAS]): entonces van juntos, como siempre (v1.162: separarlos sin que rinda solo lo hacía más lento).
     */
    fun enZonas(mob: Int?, juntos: Mapa, integrantes: List<PlanDeFarmeo.Integrante>, grupo: List<CazaEnGrupo.Miembro>, datos: DatosDelJuego,
                catalogo: Catalogo?, expRepartida: Boolean, calibracion: Double = 1.0, yaSeparados: Boolean = false): Zonas? =
        repartir(mob, juntos, integrantes, grupo, datos, catalogo, expRepartida, calibracion, yaSeparados).zonas

    /** Lo que resuelve [repartir] (v1.375): las [zonas] o, si van juntos, por qué ([porQueJuntos], para decirlo en el registro). */
    data class Reparto(val zonas: Zonas?, val porQueJuntos: String = "")

    /**
     * [enZonas], con el porqué cuando van juntos (v1.375). Vale igual para la caza de siempre (por la EXP y el zeny, [mob] null: todo lo que
     * el grupo no ignora en el mapa que eligió el autopiloto), las cartas, el pase y las misiones: «Farmear por mi cuenta» en todo (Angel,
     * 26-dic: «un interruptor para todo que pueda elegir entre grupo o farmear por su cuenta»).
     */
    fun repartir(mob: Int?, juntos: Mapa, integrantes: List<PlanDeFarmeo.Integrante>, grupo: List<CazaEnGrupo.Miembro>, datos: DatosDelJuego,
                 catalogo: Catalogo?, expRepartida: Boolean, calibracion: Double = 1.0,
                 /** Ya cazan así en este mapa: siguen con [MEJORA_PARA_SEGUIR]. */
                 yaSeparados: Boolean = false,
                 /** Los que murieron dos veces en una hora cazando solos en este mapa (en minúsculas): ahí van con el grupo, diga lo que diga el motor. */
                 sinZona: Set<String> = emptySet()): Reparto {
        if (integrantes.size < 2 || grupo.size < 2) return Reparto(null, "no hay nadie más cazando con quien lleva el grupo")
        val mapa = juntos.mapa
        val lider = integrantes.firstOrNull { it.lider } ?: integrantes.first()
        val conElSacerdote = if (!lider.apoyo) null else integrantes.filter { it !== lider && !it.apoyo }
            .let { l -> l.firstOrNull { it.tanque } ?: l.maxByOrNull { it.yo.hpMax } }
        // El mismo filtro para todos: los del grupo y los que cazan su zona (la verificación del pase compara el de cada uno con ese).
        val ignora = juntos.ignorar.toSet()
        val parte = parteDe(mob, mapa, ignora, datos)
        val farmean = LinkedHashSet<String>()
        // La EXP de cada uno en su zona (v1.375), sin repartir.
        val propia = LinkedHashMap<String, Double>()
        var zeny = 0.0
        var abates = 0.0
        var riesgo = Riesgo.SEGURO
        val pueden = integrantes.filter { it !== lider && !it.apoyo && it !== conElSacerdote }
        if (pueden.isEmpty()) return Reparto(null, "los demás apoyan a quien lleva el grupo")
        val conFarmar = pueden.filter { it.farmarPorConta }
        if (conFarmar.isEmpty()) return Reparto(null, "el Bot de ${pueden.joinToString(", ") { it.nombre }} no ofrece «Farmear por mi cuenta»")
        for (c in conFarmar) {
            if (c.nombre.trim().lowercase() in sinZona) continue
            val solo = CazaEnGrupo.Miembro(c.nombre, c.yo, habilidades = c.habilidades, spMax = c.spMax, pocion = c.pocion, mochila = c.mochila, zeny = c.zeny)
                .en(mapa, datos, ignora)
            val pocion = c.pocion ?: Pociones.de(emptyList(), datos)
            val r = MotorDeCaza.rendimiento(mapa, solo.yo, datos, catalogo, ignora, pocion, calibracion, null, c.habilidades, c.spMax) ?: continue
            if (r.abatesHora * parte <= 0 || r.riesgo.orden > Riesgo.POCIONES.orden) continue
            farmean += c.nombre; abates += r.abatesHora; propia[c.nombre] = r.expHora; zeny += r.zenyHora
            if (r.riesgo.orden > riesgo.orden) riesgo = r.riesgo
        }
        if (farmean.isEmpty()) return Reparto(null, "${conFarmar.joinToString(", ") { it.nombre }} no aguanta${if (conFarmar.size > 1) "n" else ""} ahí sin el grupo")
        val quedan = grupo.filter { m -> farmean.none { it.equals(m.nombre, ignoreCase = true) } }
        val sinEllos = "los que se quedan con quien lleva el grupo no aguantan sin ${farmean.joinToString(", ")}"
        // La regla de los 15 niveles es de todo el grupo: los que cazan su zona también cuentan (v1.228, [PlanDeFarmeo.enSuZona]).
        val niveles = integrantes.map { it.yo.nivel }
        val repartida = expRepartida && niveles.max() - niveles.min() <= 15
        val rq = CazaEnGrupo.rendimiento(mapa, quedan, datos, catalogo, repartida, calibracion, ignora) ?: return Reparto(null, sinEllos)
        if (rq.riesgo.orden > Riesgo.POCIONES.orden) return Reparto(null, sinEllos)
        if (rq.riesgo.orden > riesgo.orden) riesgo = rq.riesgo
        // Entre todos no matan más de los que vuelven (v1.375): cada uno se mide como si el mapa fuera suyo.
        val sinTope = abates + rq.abatesHora
        val queda = if (sinTope <= 0) 0.0 else tope(mapa, sinTope, ignora, datos, catalogo) / sinTope
        val total = sinTope * queda * parte
        val mejora = if (yaSeparados) MEJORA_PARA_SEGUIR else MEJORA_EN_ZONAS
        return if (total < juntos.abatesHora * mejora)
            Reparto(null, "separados matarían menos (≈ ${total.toInt()} por hora; juntos, ≈ ${juntos.abatesHora.toInt()})")
        else Reparto(Zonas(farmean, total, juntos.abatesHora, riesgo,
            CazaEnGrupo.expEnZonas(propia, rq, quedan.map { it.nombre }).mapValues { it.value * queda }, (zeny + rq.zenyHoraGrupo) * queda))
    }

    /** Lo que tarda en volver un monstruo común, en segundos (de 40 a 60, sin los de la Guarida de los Jefes): para el tope de [repartir]. */
    private const val VUELVEN_EN = 50

    /**
     * De [abates] por hora entre todos los que cazan [mapa], los que de verdad hay (v1.375): no pasan de los que vuelven
     * ([MotorDeCaza.conReaparicion]). Con uno solo no se nota (el motor ya lo cuenta en lo que tarda en encontrar al siguiente); con cada uno en
     * su zona, un mapa de once monstruos daba para todos.
     */
    private fun tope(mapa: String, abates: Double, ignora: Set<Int>, datos: DatosDelJuego, catalogo: Catalogo?): Double {
        val info = datos.mapas[mapa] ?: return abates
        val hay = info.spawn.sumOf { (id, n) -> if (id in ignora || datos.monstruos[id]?.jefe == true) 0 else n }
        val lento = info.reaparicionSeg > 0
        return MotorDeCaza.conReaparicion(abates, if (lento) info.reaparicionSeg else VUELVEN_EN, hay.toDouble(), if (lento) MotorDeCaza.otrosEnElCanal(mapa, catalogo) else 0)
    }

    /**
     * El grupo junto cazando a [mob] en [mapa] con el filtro [ignorar] (v1.371), para compararlo con [enZonas]: lo que mata por hora de él
     * ([mob] null: de todo lo que no ignora) y su riesgo. Es la cuenta del pase para un mapa ya elegido: el de una misión del piloto. Null
     * si el motor no lo puede medir.
     */
    fun juntos(mob: Int?, mapa: String, ignorar: List<Int>, grupo: List<CazaEnGrupo.Miembro>, datos: DatosDelJuego, catalogo: Catalogo?,
               expRepartida: Boolean, calibracion: Double = 1.0): Mapa? {
        val r = CazaEnGrupo.rendimiento(mapa, grupo, datos, catalogo, expRepartida, calibracion, ignorar.toSet()) ?: return null
        val abates = r.abatesHora * parteDe(mob, mapa, ignorar.toSet(), datos)
        return if (abates <= 0) null else Mapa(mapa, abates, ignorar.sorted(), r.riesgo)
    }

    /**
     * La parte de [mob] en lo que se mata en [mapa] ignorando a [ignorar] (v1.271): por cuántos hay de cada uno, sin los MVP (como
     * [MotorDeCaza.rendimiento]). 1 si solo se lo mata a él.
     */
    fun parteDe(mob: Int?, mapa: String, ignorar: Set<Int>, datos: DatosDelJuego): Double {
        // Sin un monstruo (lo que pide juntar una misión cae de varios): cuenta todo lo que no se ignora.
        if (mob == null) return 1.0
        val atacados = datos.mapas[mapa]?.spawn.orEmpty().filter { (id, _) -> id !in ignorar && datos.monstruo(id, mapa)?.jefe != true }
        val total = atacados.sumOf { it.second }
        val suyo = atacados.filter { it.first == mob }.sumOf { it.second }
        return if (total <= 0 || suyo <= 0) 1.0 else suyo.toDouble() / total
    }
}
