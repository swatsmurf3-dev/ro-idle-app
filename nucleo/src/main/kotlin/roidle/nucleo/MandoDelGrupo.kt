package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * Lo que deja manejar las cuentas de los dos teléfonos desde el que lleva el grupo (v1.386; Angel: «no hay forma que desde el teléfono del líder pueda configurar
 * incluso lo de sus personajes … verlos también aquí» y «que al conectarlo así, las opciones del otro teléfono … se desabiliten y pueda modificar o usar las
 * configuraciones mías»). Va por el mismo enlace cifrado ([EnlaceDeTelefonos]), en mensajes que una app de antes deja pasar:
 *
 * - «ajustes»: las opciones generales del que lleva el grupo. El otro caza con esas.
 * - «mira»: la app está a la vista en el que lo lleva. Mientras lo esté, el otro le cuenta cómo están sus personajes; si no, nada.
 * - «fichas» y «ficha»: cuáles son, y la ficha de cada uno como la muestra su app. Van por partes y solo las que cambiaron; aquí no se miran por dentro.
 * - «pedido» y «hecho»: algo que se toca en una de esas fichas, y lo que contestó el otro teléfono, que lo hace como si se tocara en él.
 * - «hallazgos» (v1.387): lo último que recogieron los del otro que vale la pena ([Hallazgos]), también mientras la app esté a la vista en el que lo lleva.
 *
 * Nunca viaja un usuario, una contraseña ni el código del grupo. Lo del wifi entra por los hilos del enlace y lo demás por el de la caza o el de la pantalla:
 * por eso todo va con candado.
 */
class MandoDelGrupo(
    /** Este teléfono lleva el grupo: pone las opciones, ve las fichas y pide. El otro usa esas opciones, cuenta las suyas y hace lo que le piden. */
    val lleva: Boolean,
    /** Los números de los pedidos siguen desde aquí: lo que conteste el otro a uno de antes de cerrar la app no se toma por la respuesta de uno de ahora. */
    private var numero: Long = System.currentTimeMillis(),
    private val hora: () -> Long = System::currentTimeMillis,
) {
    /** La ficha de un personaje del otro teléfono: cada parte, como la escribió su app. */
    class Ficha(val nombre: String, val partes: Map<String, String>)

    /** Lo que se toca en la ficha de [quien]: [que] se pide y con qué [datos]. */
    class Pedido(val numero: Long, val quien: String, val que: String, val datos: JSONObject)

    /** Lo que contestó el otro: si [salio], qué decir en pantalla y, si hace falta, algo más. [sigue]: todavía falta cómo termina, que llega aparte (un refino). */
    class Respuesta(val salio: Boolean, val texto: String, val datos: JSONObject? = null, val sigue: Boolean = false)

    /** Lo que hay que hacer con lo que llegó ([recibir]). */
    sealed interface Llego {
        /** Cambió algo de lo que se sabe del otro: sus fichas o sus opciones. */
        object Cambio : Llego
        /** Hay que hacer [pedido] aquí y contestarlo con [respuesta]. */
        class Pide(val pedido: Pedido) : Llego
        /** El otro contestó: se le dice a quien lo pidió. */
        class Contesta(val respuesta: Respuesta, val a: (Respuesta) -> Unit) : Llego
        /** Llegó lo que recogieron los del otro ([MandoDelGrupo.hallazgos]). */
        object Recogieron : Llego
        /** Es de esto, pero no cambia nada. */
        object Nada : Llego
    }

    /** Qué versión de esto entiende el otro ([ENTIENDE]); 0, una app de antes o todavía no se presentó. */
    @Volatile var entiende = 0
        private set
    val seEntienden: Boolean get() = entiende > 0

    /** Con cada conexión el otro puede haberse reiniciado: se le dice todo otra vez. Lo que él contó se queda hasta que lo cuente de nuevo. */
    private fun deNuevo() { ajustesDichos = null; planDicho = null; planActual = null; miraba = null; contadas.clear(); quienes = null; hallazgosDichos = null }

    /** Algo de lo dicho no salió: la próxima vez, entero. */
    @Synchronized fun repetir() = deNuevo()

    /** Lo que mandó el otro; null si no es de esto (o si también le toca a [Compartido], como el saludo). Lo que no se entiende se deja pasar. */
    @Synchronized fun recibir(o: JSONObject): Llego? = when (o.optString("t")) {
        HOLA -> { deNuevo(); entiende = o.optInt("m"); null }
        AJUSTES -> if (lleva) Llego.Nada else o.optJSONObject("a")?.let { a ->
            if (a.toString() == ajustes?.toString()) Llego.Nada else { ajustes = a; Llego.Cambio } } ?: Llego.Nada
        MIRA -> { if (!lleva) { mirando = o.optBoolean("s"); llegoMira = true }; Llego.Nada }
        PEDIDO -> pedidoDe(o)?.takeIf { !lleva }?.let { Llego.Pide(it) } ?: Llego.Nada
        FICHA -> if (lleva && llegoFicha(o)) Llego.Cambio else Llego.Nada
        FICHAS -> if (lleva && llegoQuienes(o)) Llego.Cambio else Llego.Nada
        HECHO -> if (lleva) contestaron(o) else Llego.Nada
        HALLAZGOS -> if (lleva && llegaronHallazgos(o)) Llego.Recogieron else Llego.Nada
        PLAN -> if (!lleva) leerPlan(o.optJSONObject("p"))?.let { nuevo ->
            if (nuevo == planActual) Llego.Nada else { planActual = nuevo; Llego.Cambio }
        } ?: Llego.Nada else Llego.Nada
        else -> null
    }

    // ── En el que lleva el grupo ─────────────────────────────────────────────────────────────

    /** Las fichas de los personajes del otro teléfono, en su orden. */
    @Volatile var fichas: List<Ficha> = emptyList()
        private set
    /** Lo último que recogieron los del otro teléfono, del más nuevo al más viejo, con la hora del reloj de este. */
    @Volatile var hallazgos: List<Hallazgos.Hallazgo> = emptyList()
        private set
    /** Cuánto adelanta el reloj de este al del otro teléfono, si se nota ([RELOJES_MS]). */
    private var adelanta = 0L
    private var ajustesDichos: String? = null
    private var miraba: Boolean? = null
    private var miraEn = 0L

    private class Espera(val alContestar: (Respuesta) -> Unit, var hasta: Long)
    private val esperan = LinkedHashMap<Long, Espera>()

    /** Las opciones generales de este, si el otro no las sabe; null si ya las tiene o no las entiende. */
    @Synchronized fun ajustes(a: JSONObject): JSONObject? {
        if (!lleva || !seEntienden) return null
        val t = a.toString()
        if (t == ajustesDichos) return null
        ajustesDichos = t
        return JSONObject().put("t", AJUSTES).put("a", JSONObject(t))
    }

    /** Que la app está (o dejó de estar) a la vista en este: al cambiar y, mientras lo esté, cada [REPITE_MS]. */
    @Synchronized fun mira(si: Boolean, ahora: Long): JSONObject? {
        if (!lleva || !seEntienden) return null
        if (si == (miraba ?: false) && (!si || ahora - miraEn in 0 until REPITE_MS)) return null
        miraba = si; miraEn = ahora
        return JSONObject().put("t", MIRA).put("s", si)
    }

    /** Algo que se toca en la ficha de [quien]. [alContestar] se llama una vez con lo que diga el otro (dos si lo que se pide tarda: [Respuesta.sigue]). */
    @Synchronized fun pedir(quien: String, que: String, datos: JSONObject, ahora: Long, alContestar: (Respuesta) -> Unit): JSONObject {
        val n = ++numero
        esperan[n] = Espera(alContestar, ahora + ESPERA_MS)
        return JSONObject().put("t", PEDIDO).put("n", n).put("q", quien).put("a", que).put("d", datos)
    }

    /** El pedido [o] no salió: no va a tener respuesta. */
    @Synchronized fun noSalio(o: JSONObject) { esperan.remove(o.optLong("n")) }

    /** A quiénes no les contestó a tiempo ([cortado]: a ninguno; se cortó el enlace): hay que decírselo. */
    @Synchronized fun sinRespuesta(ahora: Long, cortado: Boolean = false): List<(Respuesta) -> Unit> {
        if (esperan.isEmpty()) return emptyList()
        val van = esperan.filterValues { cortado || ahora >= it.hasta }
        van.keys.forEach { esperan.remove(it) }
        return van.values.map { it.alContestar }
    }

    private fun contestaron(o: JSONObject): Llego {
        val n = o.optLong("n")
        val e = esperan[n] ?: return Llego.Nada
        val r = Respuesta(o.optBoolean("s"), o.optString("x"), o.optJSONObject("d"), o.optBoolean("g"))
        // Falta cómo termina: ir a la forja y volver tarda unos minutos.
        if (r.sigue) e.hasta += ESPERA_LARGA_MS else esperan.remove(n)
        return Llego.Contesta(r, e.alContestar)
    }

    private fun llegoFicha(o: JSONObject): Boolean {
        val quien = o.optString("q").trim().ifEmpty { return false }
        val s = o.optJSONObject("s") ?: return false
        val i = fichas.indexOfFirst { clave(it.nombre) == clave(quien) }
        // De una que no se conoce, solo entera: con unas partes sueltas no hay ficha.
        if (i < 0 && !o.optBoolean("e")) return false
        val nuevas = s.keys().asSequence().toList().associateWith { s.optString(it) }
        val f = Ficha(quien, if (i < 0 || o.optBoolean("e")) nuevas else fichas[i].partes + nuevas)
        fichas = if (i < 0) fichas + f else fichas.toMutableList().also { it[i] = f }
        return true
    }

    private fun llegoQuienes(o: JSONObject): Boolean {
        val a = o.optJSONArray("q") ?: return false
        val orden = (0 until a.length()).map { clave(a.optString(it)) }
        val nuevas = fichas.filter { clave(it.nombre) in orden }.sortedBy { orden.indexOf(clave(it.nombre)) }
        if (nuevas == fichas) return false
        fichas = nuevas
        return true
    }

    private fun llegaronHallazgos(o: JSONObject): Boolean {
        val filas = o.optJSONArray("h") ?: return false
        // Dos relojes nunca van iguales: se corrige solo lo que se nota, y siempre con lo mismo, para que cada fila siga siendo la misma en la pantalla.
        val ahora = hora()
        val dif = ahora - o.optLong("r", ahora)
        if (Math.abs(dif - adelanta) > RELOJES_MS) adelanta = if (Math.abs(dif) > RELOJES_MS) dif else 0L
        hallazgos = Hallazgos.leer(filas).map { if (adelanta == 0L) it else it.copy(cuando = it.cuando + adelanta) }.reversed()
        return true
    }

    // ── En el otro ─────────────────────────────────────────────────────────────

    /** Las opciones generales del que lleva el grupo; null si no las mandó. */
    @Volatile var ajustes: JSONObject? = null
        private set

    /** Publica el plan recomendado para el personaje remoto; se envía solo si cambió. */
    @Synchronized fun plan(p: Plan): JSONObject? {
        if (!lleva || !seEntienden || !p.valido()) return null
        val json = p.aJson()
        val texto = json.toString()
        if (texto == planDicho) return null
        planDicho = texto
        return JSONObject().put("t", PLAN).put("p", json)
    }
    private var mirando = false
    private var llegoMira = false
    private var miranHasta = 0L
    private val contadas = HashMap<String, Map<String, String>>()
    private var quienes: List<String>? = null
    private var hallazgosDichos: Int? = null
    /** Último plan de build y mapa recibido del teléfono líder. Es una recomendación estructurada; no ejecuta acciones en el juego. */
    @Volatile var planActual: Plan? = null
        private set
    private var planDicho: String? = null

    /** La app está a la vista en el que lleva el grupo: hay que contarle cómo están las de aquí. Vence sola si se cierra sin avisar. */
    @Synchronized fun loMiran(ahora: Long): Boolean {
        if (llegoMira) { llegoMira = false; miranHasta = if (mirando) ahora + MIRA_MS else 0L }
        return ahora < miranHasta
    }

    /** Lo que hay que mandarle para que vea las [fichas] de aquí: de cada una lo que cambió desde la última vez, y quiénes son si cambiaron. */
    @Synchronized fun cambios(fichas: List<Ficha>): List<JSONObject> {
        if (lleva || !seEntienden) return emptyList()
        val r = ArrayList<JSONObject>()
        for (f in fichas) {
            val antes = contadas[clave(f.nombre)]
            val nuevas = if (antes == null) f.partes else f.partes.filter { (k, v) -> antes[k] != v }
            if (nuevas.isEmpty()) continue
            contadas[clave(f.nombre)] = f.partes
            r += JSONObject().put("t", FICHA).put("q", f.nombre).put("s", JSONObject().apply { nuevas.forEach { (k, v) -> put(k, v) } }).apply { if (antes == null) put("e", true) }
        }
        val nombres = fichas.map { it.nombre }
        if (nombres != quienes) {
            quienes = nombres
            contadas.keys.retainAll(nombres.map { clave(it) }.toSet())
            r += JSONObject().put("t", FICHAS).put("q", JSONArray().apply { nombres.forEach { put(it) } })
        }
        return r
    }

    /** Lo último que recogieron los de aquí ([h]), si hay algo que el otro no sepa. Va entero: son unos pocos KB y cambia cada varios minutos. */
    @Synchronized fun contar(h: Hallazgos): JSONObject? {
        val v = h.version
        if (lleva || !seEntienden || v == hallazgosDichos) return null
        hallazgosDichos = v
        return JSONObject().put("t", HALLAZGOS).put("r", hora()).put("h", h.ultimos())
    }

    private fun pedidoDe(o: JSONObject): Pedido? {
        val quien = o.optString("q").trim(); val que = o.optString("a")
        return if (quien.isEmpty() || que.isEmpty()) null else Pedido(o.optLong("n"), quien, que, o.optJSONObject("d") ?: JSONObject())
    }

    companion object {
        /** Lo que entiende esta versión, en el saludo. Sube si una app con la de antes leería mal las fichas o los pedidos. */
        const val ENTIENDE = 1
        /** Cada cuánto se repite que la app está a la vista, y hasta cuándo vale lo último que se dijo. */
        const val REPITE_MS = 8_000L
        const val MIRA_MS = 20_000L
        /** Cuánto se espera la respuesta de un pedido; y la de uno que tarda (ir a la forja), desde que dijo que lo hacía. */
        const val ESPERA_MS = 8_000L
        const val ESPERA_LARGA_MS = 11 * 60_000L
        /** Con menos diferencia que esta entre los relojes de los dos teléfonos, las horas quedan como vienen. */
        const val RELOJES_MS = 10_000L

        private const val HOLA = "hola"
        private const val AJUSTES = "ajustes"
        private const val MIRA = "mira"
        private const val FICHA = "ficha"
        private const val FICHAS = "fichas"
        private const val PEDIDO = "pedido"
        private const val HECHO = "hecho"
        private const val HALLAZGOS = "hallazgos"
        private const val PLAN = "plan"
        private fun clave(nombre: String) = nombre.trim().lowercase()

        /** Datos de estrategia que el líder comparte: build objetivo y mapa recomendado. No contiene coordenadas ni secuencias de toques. */
        data class Plan(
            val personaje: String,
            val clase: String,
            val nivel: Int,
            val mapaId: String,
            val mapaNombre: String,
            val atributos: Map<String, Int>,
            val habilidades: Map<String, Int>,
            val revision: Long,
        ) {
            fun valido(): Boolean = personaje.isNotBlank() && personaje.length <= 48 &&
                clase.isNotBlank() && clase.length <= 48 && nivel in 1..999 &&
                mapaId.isNotBlank() && mapaId.length <= 80 && mapaNombre.isNotBlank() && mapaNombre.length <= 80 &&
                revision >= 0 && valoresValidos(atributos) && valoresValidos(habilidades)

            fun aJson(): JSONObject = JSONObject().put("personaje", personaje).put("clase", clase).put("nivel", nivel)
                .put("mapaId", mapaId).put("mapaNombre", mapaNombre).put("atributos", objeto(atributos))
                .put("habilidades", objeto(habilidades)).put("revision", revision)

            companion object {
                private fun valoresValidos(m: Map<String, Int>) = m.size <= 24 &&
                    m.all { (k, v) -> k.isNotBlank() && k.length <= 40 && v in 0..999 }
                private fun objeto(m: Map<String, Int>) = JSONObject().apply { m.forEach { (k, v) -> put(k, v) } }

                fun leer(o: JSONObject?): Plan? = runCatching {
                    o ?: return null
                    fun numeros(nombre: String): Map<String, Int> {
                        val j = o.optJSONObject(nombre) ?: return emptyMap()
                        return j.keys().asSequence().associateWith { j.getInt(it) }
                    }
                    Plan(o.getString("personaje"), o.getString("clase"), o.getInt("nivel"),
                        o.getString("mapaId"), o.getString("mapaNombre"), numeros("atributos"),
                        numeros("habilidades"), o.getLong("revision")).takeIf { it.valido() }
                }.getOrNull()
            }
        }

        private fun leerPlan(o: JSONObject?): Plan? = Plan.leer(o)

        /** La respuesta a [p], para mandársela a quien la pidió. */
        fun respuesta(p: Pedido, r: Respuesta): JSONObject = JSONObject().put("t", HECHO).put("n", p.numero).put("s", r.salio).put("x", r.texto)
            .apply { if (r.sigue) put("g", true); r.datos?.let { put("d", it) } }
    }
}
