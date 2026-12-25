package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Quién lleva la pieza (v1.354): de eso dependen algunos de sus bonos. [base]: sus atributos sin lo que suman el equipo y los buffs (es lo que
 * lee el juego: «si tu FUE base es 95 o más»); [nivelClase] 0 = no se sabe.
 */
data class Quien(val clase: String, val nivel: Int, val nivelClase: Int, val base: Atributos)

/**
 * Los efectos de una pieza o carta que dependen del refino, de los atributos, del nivel, de la clase o del arma (v1.354): «Refinamiento +9 o más:
 * SP máximo +300» en la Varita de hueso de Lich, la Carta Aliot (FUE a unas clases, INT a otras), la Carta Bebé orco. El motor del juego trae su
 * texto (`herramientas/datos-del-motor.py` → juego.json `objetos[i][11].s`) y lo calcula al ponérsela; aquí igual. Antes la app no sumaba nada de
 * las 118 que son así: ni al pegar, ni al elegir qué ponerse, ni al comparar.
 *
 * Lo que solo pasa a veces (lanzar una habilidad al golpear, aturdir, el bono de unos segundos) no se cuenta, como en las demás piezas.
 */
class GuionDeEfectos private constructor(private val pasos: List<Paso>) {
    /**
     * Con qué se calcula. [refino]: el de la pieza (en una carta, el de la pieza donde va); [arma]: el tipo de la que lleva; [refinos]: el de la
     * pieza de cada parte del cuerpo (la máscara de su ranura); [puestos]: los objetos y cartas que lleva.
     */
    data class Contexto(val refino: Int, val quien: Quien?, val arma: String = "", val refinos: Map<Int, Int> = emptyMap(), val puestos: Set<Int> = emptySet())

    private val memoria = ConcurrentHashMap<Contexto, Efectos>()

    /** Lo que suma en ese caso. Sin [Contexto.quien], solo lo que no depende de quién la lleve. */
    fun efectos(c: Contexto): Efectos {
        memoria[c]?.let { return it }
        val e = runCatching { Corrida(c).also { it.correr(pasos) }.efectos() }.getOrElse { Efectos.NADA }
        if (memoria.size > 256) memoria.clear()
        memoria[c] = e
        return e
    }

    private sealed interface Paso
    private class Bono(val nombre: String, val args: List<Expr>) : Paso
    private class Pone(val variable: String, val valor: Expr) : Paso
    private class Si(val condicion: Expr, val si: List<Paso>, val no: List<Paso>) : Paso

    private sealed interface Expr
    private class Num(val v: Int) : Expr
    private class Txt(val v: String) : Expr
    private class Nombre(val v: String) : Expr
    private class Uno(val op: String, val a: Expr) : Expr
    private class Dos(val op: String, val a: Expr, val b: Expr) : Expr
    private class Tres(val si: Expr, val a: Expr, val b: Expr) : Expr
    private class Llama(val f: String, val args: List<Expr>) : Expr

    private class Corrida(val c: Contexto) {
        private val variables = HashMap<String, Int>()
        private val atributos = IntArray(6)
        private val sueltos = LinkedHashMap<String, Int>()
        private val tablas = LinkedHashMap<String, LinkedHashMap<String, Int>>()
        private val listas = LinkedHashMap<String, LinkedHashSet<String>>()

        fun correr(pasos: List<Paso>) {
            for (p in pasos) when (p) {
                is Pone -> variables[p.variable] = num(p.valor)
                is Si -> correr(if (num(p.condicion) != 0) p.si else p.no)
                is Bono -> bono(p)
            }
        }

        fun efectos(): Efectos {
            val o = JSONObject()
            if (atributos.any { it != 0 }) o.put("a", JSONArray(atributos.toList()))
            sueltos.forEach { (k, v) -> o.put(k, v) }
            tablas.forEach { (k, t) -> o.put(k, JSONObject(t as Map<*, *>)) }
            listas.forEach { (k, l) -> o.put(k, JSONArray(l.toList())) }
            return Efectos.leer(o) ?: Efectos.NADA
        }

        private fun bono(p: Bono) {
            val b = p.nombre.lowercase()
            if (p.args.size == 1) {
                val i = ATRIBUTOS.indexOf(b)
                when {
                    b == "ballstats" -> { val v = num(p.args[0]); for (x in 0 until 6) atributos[x] += v }
                    i >= 0 -> atributos[i] += num(p.args[0])
                    b == "bnosizefix" -> sueltos["sinTam"] = 1
                    b == "batkele" -> elemento(p.args[0])?.let { sueltos["elemAtk"] = it.toInt() }
                    b == "bignoredefrace" -> raza(p.args[0])?.let { listas.getOrPut("ignDefRazaTodo") { LinkedHashSet() } += it }
                    b == "bignoredefclass" -> clase(p.args[0])?.let { listas.getOrPut("ignDefClsTodo") { LinkedHashSet() } += it }
                    else -> SUELTOS[b]?.let { k -> sueltos[k] = (sueltos[k] ?: 0) + num(p.args[0]) }
                }
            } else if (p.args.size == 2) {
                val (k, tipo) = TABLAS[b] ?: return
                val x = p.args[0]
                val clave = when (tipo) {
                    'r' -> raza(x); 't' -> nombre(x)?.let { listOf("size_small", "size_medium", "size_large").indexOf(it) }?.takeIf { it >= 0 }?.toString()
                    'e' -> elemento(x); 'c' -> clase(x); 'h' -> (x as? Txt)?.v; else -> (x as? Num)?.v?.toString()
                } ?: return
                val t = tablas.getOrPut(k) { LinkedHashMap() }
                t[clave] = (t[clave] ?: 0) + num(p.args[1])
            }
        }

        private fun nombre(e: Expr) = (e as? Nombre)?.v?.lowercase()
        private fun raza(e: Expr) = (e as? Nombre)?.v?.removePrefix("RC_")?.let { if (it.equals("DemiHuman", true)) "Demihuman" else it }
        private fun clase(e: Expr) = (e as? Nombre)?.v?.removePrefix("Class_")
        private fun elemento(e: Expr) = nombre(e)?.removePrefix("ele_")?.let(ELEMENTOS::indexOf)?.takeIf { it >= 0 }?.toString()

        private fun num(e: Expr): Int = valor(e) as? Int ?: error("esperaba un número")
        private fun si(b: Boolean) = if (b) 1 else 0

        private fun valor(e: Expr): Any = when (e) {
            is Num -> e.v
            is Txt -> e.v
            is Uno -> num(e.a).let { if (e.op == "-") -it else si(it == 0) }
            is Tres -> if (num(e.si) != 0) valor(e.a) else valor(e.b)
            is Dos -> dos(e)
            is Nombre -> constante(e.v)
            is Llama -> llama(e)
        }

        private fun dos(e: Dos): Any {
            val a = valor(e.a); val b = valor(e.b)
            if (e.op == "==") return si(a == b)
            if (e.op == "!=") return si(a != b)
            val x = a as Int; val y = b as Int
            // Como el script del juego: con enteros, y la división sin decimales.
            return when (e.op) {
                "+" -> x + y; "-" -> x - y; "*" -> x * y; "/" -> x / y; "%" -> x % y
                "<" -> si(x < y); ">" -> si(x > y); "<=" -> si(x <= y); ">=" -> si(x >= y)
                "&&" -> si(x != 0 && y != 0); "||" -> si(x != 0 || y != 0)
                else -> error("operador ${e.op}")
            }
        }

        private fun constante(n: String): Any {
            variables[n]?.let { return it }
            val suya = c.quien?.clase.orEmpty().let(Trascendidas::base)
            return when (n.lowercase()) {
                "baselevel" -> c.quien?.nivel ?: 0
                "joblevel" -> c.quien?.nivelClase ?: 0
                "basejob" -> sinGuion(suya)
                "baseclass" -> sinGuion(Conjuntos.primeraClase(suya))
                "class" -> sinGuion(c.quien?.clase.orEmpty())
                else -> if (n.startsWith("Job_")) sinGuion(n.removePrefix("Job_")) else if (n.startsWith("W_")) n.removePrefix("W_").lowercase() else error("no conozco $n")
            }
        }

        private fun llama(e: Llama): Any = when (e.f.lowercase()) {
            "getrefine" -> c.refino
            "readparam" -> c.quien?.base?.lista()?.getOrNull(ATRIBUTOS.indexOf(nombre(e.args[0]))) ?: 0
            // Los niveles de sus habilidades no se saben aquí: solo cambian qué lanza sola (eso no se cuenta) y dos armas de clases trascendidas.
            "getskilllv" -> 0
            "max" -> e.args.maxOf(::num)
            "min" -> e.args.minOf(::num)
            "isequipped" -> si(e.args.all { num(it) in c.puestos })
            "getequiprefinerycnt" -> RANURAS[nombre(e.args[0])]?.let { c.refinos[it] } ?: if (c.refinos.isEmpty()) c.refino else 0
            "getequipid" -> 0
            "getiteminfo" -> c.arma.lowercase()
            else -> error("no conozco ${e.f}()")
        }

        private fun sinGuion(s: String) = s.replace("_", "").lowercase()
    }

    /** Lee el texto; [T] con lo que no sepa leer. */
    private class Lector(texto: String) {
        private val t: List<String> = TROZO.findAll(texto).map { it.value }.filter { !it.isBlank() }.toList()
        private var i = 0
        private fun mira() = t.getOrNull(i) ?: ""
        private fun toma(s: String): Boolean = (mira() == s).also { if (it) i++ }
        private fun pide(s: String) { if (!toma(s)) error("esperaba «$s» y hay «${mira()}»") }

        fun todo(): List<Paso> { val l = ArrayList<Paso>(); while (i < t.size) l += paso(); return l }

        private fun paso(): List<Paso> {
            if (toma(";")) return emptyList()
            if (toma("{")) { val l = ArrayList<Paso>(); while (!toma("}")) { if (i >= t.size) error("falta «}»"); l += paso() }; return l }
            if (toma("if")) {
                pide("("); val c = expr(); pide(")")
                val si = paso()
                return listOf(Si(c, si, if (toma("else")) paso() else emptyList()))
            }
            val n = t[i++]
            if (n.startsWith(".@")) { pide("="); val v = expr(); pide(";"); return listOf(Pone(n, v)) }
            if (n != "bonus" && n != "bonus2") {
                // Lo que solo pasa a veces (bonus3 a bonus5, autobonus…) o solo se ve (specialeffect2): no se cuenta.
                if (!n.startsWith("bonus") && !n.startsWith("autobonus") && n != "specialeffect2") error("no conozco «$n»")
                while (i < t.size && !toma(";")) i++
                return emptyList()
            }
            val nombre = t[i++]
            val args = ArrayList<Expr>()
            while (toma(",")) args += expr()
            pide(";")
            return listOf(Bono(nombre, args))
        }

        private fun expr(): Expr {
            val c = binaria(0)
            if (!toma("?")) return c
            val a = expr(); pide(":")
            return Tres(c, a, expr())
        }

        private fun binaria(nivel: Int): Expr {
            if (nivel == PRECEDENCIA.size) return unaria()
            var a = binaria(nivel + 1)
            while (mira() in PRECEDENCIA[nivel]) { val op = t[i++]; a = Dos(op, a, binaria(nivel + 1)) }
            return a
        }

        private fun unaria(): Expr {
            if (toma("-")) return Uno("-", unaria())
            if (toma("!")) return Uno("!", unaria())
            if (toma("(")) return expr().also { pide(")") }
            val x = t[i++]
            if (x[0].isDigit()) return Num(x.toInt())
            if (x[0] == '"') return Txt(x.trim('"'))
            if (!toma("(")) return Nombre(x)
            val args = ArrayList<Expr>()
            if (!toma(")")) { do args += expr() while (toma(",")); pide(")") }
            return Llama(x, args)
        }
    }

    companion object {
        /** El guion de [texto]; null si trae algo que la app no sabe leer (así no suma de menos ni de más: nada, como antes). */
        fun leer(texto: String?): GuionDeEfectos? =
            if (texto.isNullOrBlank()) null else runCatching { GuionDeEfectos(Lector(texto).todo()) }.getOrNull()

        private val TROZO = Regex("\"[^\"]*\"|\\.@\\w+|\\w+|&&|\\|\\||[<>=!]=|[-+*/%<>!?:=(){},;]|\\S")
        private val PRECEDENCIA = listOf(setOf("||"), setOf("&&"), setOf("==", "!="), setOf("<", ">", "<=", ">="), setOf("+", "-"), setOf("*", "/", "%"))
        private val ATRIBUTOS = listOf("bstr", "bagi", "bvit", "bint", "bdex", "bluk")
        private val ELEMENTOS = listOf("neutral", "water", "earth", "fire", "wind", "poison", "holy", "dark", "ghost", "undead")
        private val RANURAS = mapOf("eqi_head_top" to 256, "eqi_hand_r" to 2, "eqi_hand_l" to 32, "eqi_garment" to 4)
        /** El bono del script → la clave de juego.json ([Efectos.leer]), como `efectos()` de `datos-del-motor.py`. */
        private val SUELTOS = mapOf(
            "bbaseatk" to "atk", "bmatk" to "matk", "bmatkrate" to "matk%", "bmaxhp" to "hp", "bmaxhprate" to "hp%", "bmaxsp" to "sp",
            "bmaxsprate" to "sp%", "bdef" to "def", "bmdef" to "mdef", "bhit" to "hit", "bflee" to "flee", "bflee2" to "fleeP", "bcritical" to "crit",
            "baspdrate" to "aspd%", "baspd" to "aspd", "bcastrate" to "cast%", "bdelayrate" to "delay%", "busesprate" to "spUso%",
            "bcritatkrate" to "critDano%", "blongatkrate" to "dist%", "bshortatkrate" to "melee%", "bhprecovrate" to "regenHp%",
            "bsprecovrate" to "regenSp%", "bhealpower" to "cura%", "blongatkdef" to "rdist",
        )
        private val TABLAS = mapOf(
            "baddrace" to ("raza" to 'r'), "baddsize" to ("tam" to 't'), "baddele" to ("elem" to 'e'), "baddclass" to ("cls" to 'c'),
            "bmagicaddrace" to ("mraza" to 'r'), "bsubrace" to ("rraza" to 'r'), "bsubsize" to ("rtam" to 't'), "bsubele" to ("relem" to 'e'),
            "bsubclass" to ("rcls" to 'c'), "bskillatk" to ("hab" to 'h'), "bexpaddrace" to ("expRaza" to 'r'),
            "bignoredefracerate" to ("ignDefRaza" to 'r'), "bignoredefclassrate" to ("ignDefCls" to 'c'),
            "bignoremdefracerate" to ("ignMdefRaza" to 'r'), "bignoremdefclassrate" to ("ignMdefCls" to 'c'),
            "bcriticaladdrace" to ("critRaza" to 'r'), "badddamageclass" to ("mob" to 'm'),
        )
    }
}
