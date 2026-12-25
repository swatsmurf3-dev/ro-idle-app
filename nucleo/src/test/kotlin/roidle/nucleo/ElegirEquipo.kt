package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.exp
import kotlin.math.ln

/**
 * Lo que hace la app en el equipo medido (v1.350, `herramientas/equipo-medido/rehacer.sh`). `volcar <juego.json> <salida>`: cada build a los
 * niveles 95 y 60 (atributos, habilidades, mapas donde más caza y equipo de su guía) para que `medir.mjs` la mida con el motor del juego.
 * `elegir <candidatos> <salida> <parte> <partes>`: el segundo filtro. Lo que midió el motor pasa por la medida de la app
 * ([BuildsQueVanJuntas.tramos]: la EXP por hora en cada tramo de niveles, cazando donde mejor le va; cuenta también qué mapas aguanta y las
 * cartas de la guía). En cada ranura queda delante la que mejor sale (con menos de [CASI] de diferencia, la del motor), y si con todo
 * sale peor que la guía, no entra nada (o solo lo de uno de los dos niveles, si con eso no pierde: v1.356). Después prueba los conjuntos que
 * la build puede llevar enteros en su fase final (v1.363; [paquetes]): un conjunto va con todas sus piezas delante o no va.
 * La salida: `{"build": [[nivel, ranura, [ids], porqué], …]}`.
 */
object ElegirEquipo {
    private const val CASI = 0.03
    /** Lo elegido entra aunque la app lo mida igual que la guía (el motor ya le midió más daño o más aguante); perdiendo más que esto, no. */
    private const val EMPATE = 0.01
    /** Lo más que cuenta un tramo (el triple de rápido, o tener mapa donde el otro no): que uno solo no decida por todos. */
    private val TOPE = ln(3.0)

    /** Una fila de los candidatos: la pieza y el porqué de cada objeto. */
    private class Fila(val pieza: EquipoMedido.Pieza, val porques: JSONObject?) {
        fun con(ids: List<Int>) = pieza.copy(objetos = ids, porque = porques?.optString(ids.first())?.ifBlank { null } ?: pieza.porque)
        /** El porqué medido de [id], si esta fila lo trae. */
        fun porque(id: Int): String? = porques?.optString(id)?.ifBlank { null }
        private fun JSONObject.optString(id: Int) = optString(id.toString())
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val j = JSONObject(File(args[1]).readText())
        val candidatos = j.optJSONObject("equipoMedido")
        j.remove("equipoMedido")
        val d = DatosDelJuego.desdeTexto(j.toString())
        if (args[0] == "volcar") File(args[2]).writeText(volcar(d).toString()) else elegir(candidatos!!, d, File(args[2]), args[3].toInt(), args[4].toInt())
    }

    /** Las builds de las guías (sin lo medido) como las lee `medir.mjs`. */
    private fun volcar(d: DatosDelJuego): JSONArray {
        val sale = JSONArray()
        val pociones = Pociones.de(emptyList(), d)
        for (b in TiersDeBuilds.medibles(d)) for (nivel in listOf(95, 60)) {
            val a = BuildsQueVanJuntas.armar(b, nivel, d)
            val atributos = PlanificadorDeRuta.atributosEn(Atributos(1, 1, 1, 1, 1, 1), 1, nivel, b, d)
            val mapas = BuildsQueVanJuntas.mapasDelNivel(nivel, d)
                .mapNotNull { m -> MotorDeCaza.rendimiento(m, a.yo, d, null, emptySet(), pociones, 1.0, null, a.habilidades, a.sp)?.takeIf { it.expHora > 0 }?.let { m to it } }
                .sortedWith(compareBy({ it.second.riesgo == Riesgo.MORTAL }, { -it.second.expHora })).take(6)
            val tienda = Municion.tienda(a.yo.armaTipo, d)
            sale.put(JSONObject().put("id", b.id).put("nivel", nivel).put("clase", a.clase).put("atr", JSONArray(atributos.lista())).put("rol", a.rol.toString())
                .put("niveles", JSONObject(a.niveles.mapKeys { it.key.toString() })).put("ofensivas", JSONArray(a.habilidades.map { "${it.id}:${it.nivel}:${it.nombre}" }))
                .put("mapas", JSONArray(mapas.map { (m, r) -> JSONArray(listOf(m, r.expHora, r.riesgo.toString(), JSONArray(d.mapas[m]!!.spawn.map { JSONArray(listOf(it.first, it.second)) }))) }))
                .put("municion", JSONArray(Municion.familia(a.yo.armaTipo).orEmpty().values.filter { (tienda?.items?.get(it.id) ?: 0) > 0 }.map { it.id }))
                .put("fases", JSONArray(b.equipoCompleto.map { f -> JSONObject().put("desde", f.desde).put("hasta", f.hasta)
                    .put("piezas", JSONArray(f.piezas.map { JSONArray(listOf(it.ranura.toString(), it.item, JSONArray(it.alternativas))) })) })))
        }
        return sale
    }

    private fun elegir(candidatos: JSONObject, d: DatosDelJuego, salida: File, parte: Int, partes: Int) {
        val sale = JSONObject()
        for ((k, b) in TiersDeBuilds.medibles(d).withIndex()) {
            if (k % partes != parte) continue
            val a = candidatos.optJSONArray(b.id) ?: continue
            val piezas = EquipoMedido.leer(JSONObject().put(b.id, a)).getValue(b.id)
            val filas = piezas.mapIndexed { i, p -> Fila(p, a.getJSONArray(i).optJSONObject(4)) }
            val quedan = elegir(b, filas, d)
            if (quedan.isNotEmpty()) sale.put(b.id, JSONArray(quedan.map { JSONArray().put(it.nivel).put(it.ranura.clave).put(JSONArray(it.objetos)).put(it.porque) }))
        }
        salida.writeText(sale.toString())
    }

    private var cuenta = 0

    private fun medir(b: Build, piezas: List<EquipoMedido.Pieza>, desde: Int, d: DatosDelJuego): List<BuildsQueVanJuntas.Tramo> {
        // Otro id cada vez: lo medido se guarda por build.
        val con = (if (piezas.isEmpty()) b else EquipoMedido.aplicar(listOf(b), mapOf(b.id to piezas)).single()).copy(id = "${b.id}~${cuenta++}")
        return BuildsQueVanJuntas.tramos(listOf(con), d, desde)
    }

    /** Cuánto más rápido va [x] que [y], de media por tramo (logaritmo: 0,1 ≈ un 10 %). */
    private fun ventaja(x: List<BuildsQueVanJuntas.Tramo>, y: List<BuildsQueVanJuntas.Tramo>): Double = x.indices.map { i ->
        val (a, b) = x[i].expHora to y[i].expHora
        when { a <= 0 && b <= 0 -> 0.0; b <= 0 -> TOPE; a <= 0 -> -TOPE; else -> ln(a / b).coerceIn(-TOPE, TOPE) }
    }.average()

    private fun elegir(b: Build, filas: List<Fila>, d: DatosDelJuego): List<EquipoMedido.Pieza> {
        val desde = filas.minOf { f -> b.equipoEn(f.pieza.nivel)!!.desde }
        val guia = medir(b, emptyList(), desde, d)
        // Lo que lleva cada fila ahora: null = lo de la guía.
        val ahora = filas.map { it.pieza as EquipoMedido.Pieza? }.toMutableList()
        val conTodo = medir(b, ahora.filterNotNull(), desde, d)
        var mejor = conTodo
        for (vuelta in 1..2) {
            var cambio = false
            for (i in filas.indices.sortedByDescending { filas[it].pieza.nivel }) {
                val f = filas[i]
                // Las que no traen el porqué de cada una están fijas: el conjunto de los Sacerdotes que curan (cazar no mide la Curación).
                if (f.porques == null) continue
                val opciones = listOf<EquipoMedido.Pieza?>(null) + f.pieza.objetos.map { x -> f.con(listOf(x) + f.pieza.objetos.filter { it != x }) }
                val puesta = ahora[i]
                for (o in opciones) {
                    if (o?.objetos == ahora[i]?.objetos) continue
                    val antes = ahora[i]
                    ahora[i] = o
                    val g = medir(b, ahora.filterNotNull(), desde, d)
                    if (ventaja(g, mejor) > CASI) mejor = g else ahora[i] = antes
                }
                if (ahora[i]?.objetos != puesta?.objetos) cambio = true
            }
            if (!cambio) break
        }
        var fin = ahora.filterNotNull()
        fun mas(x: List<BuildsQueVanJuntas.Tramo>) = 100 * (exp(ventaja(x, guia)) - 1)
        // Los conjuntos enteros (v1.363): cada conjunto que la build puede llevar (y los de a dos), con todas sus piezas delante. Entra el que
        // mejor caza si le gana a lo elegido por más de [CASI], o si no pierde y lo elegido ya tenía delante alguna de sus piezas: un conjunto va
        // entero o no va.
        var conjunto = ""
        val final = b.equipoEn(NIVEL_FINAL)!!
        paquetes(b, d).mapNotNull { p ->
            val v = conPaquete(fin, p, filas, b, d)
            // Un escudo no va con un arma de dos manos: ese conjunto no se puede llevar entero.
            val delante = EquipoMedido.aplicar(listOf(b), mapOf(b.id to v)).single().equipoEn(NIVEL_FINAL)!!.piezas
            val dosManos = delante.firstOrNull { it.ranura == RanuraDeBuild.ARMA }?.let { d.objeto(it.item)?.equipo?.donde?.let { m -> m and 34 == 34 } } == true
            if (dosManos && p.any { ranura(it, d) == RanuraDeBuild.ESCUDO }) return@mapNotNull null
            if (v.map { it.objetos } == fin.map { it.objetos }) null else Triple(p, v, medir(b, v, desde, d))
        }.maxByOrNull { ventaja(it.third, mejor) }?.let { (p, v, g) ->
            val gana = ventaja(g, mejor)
            val empezado = p.any { id -> fin.any { it.nivel in final.desde..final.hasta && it.objetos.first() == id } }
            if (gana > CASI || empezado && gana > -EMPATE) {
                conjunto = " · conjunto %s (%+.1f %%)".format(p.joinToString(" + ") { d.objeto(it)?.nombre ?: "$it" }, 100 * (exp(gana) - 1))
                fin = v; mejor = g
            }
        }
        println("%-24s desde %2d: motor %+.1f %% · elegido %+.1f %% [%s] · %s".format(b.id, desde, mas(conTodo), mas(mejor),
            mejor.indices.joinToString(" ") { i -> "%.0f/%.0f".format(mejor[i].expHora / 1000, guia[i].expHora / 1000) },
            filas.indices.filter { ahora[it]?.objetos != filas[it].pieza.objetos }.joinToString { i ->
                "${filas[i].pieza.nivel} ${filas[i].pieza.ranura.clave}: ${d.objeto(filas[i].pieza.objetos.first())?.nombre} → ${ahora[i]?.objetos?.first()?.let { d.objeto(it)?.nombre } ?: "guía"}" } + conjunto))
        if (ventaja(mejor, guia) > -EMPATE) return sinConjuntosAMedias(b, fin, d)
        // Con todo sale peor que la guía: queda lo de un solo nivel, si por separado no pierde (v1.356: al Monje de combos un tramo bajo le quitaba
        // también lo de su último tramo, que gana).
        return filas.indices.groupBy { filas[it].pieza.nivel }.values.map { g -> g.mapNotNull { ahora[it] } }.filter { it.isNotEmpty() && it.size < fin.size }
            .map { it to ventaja(medir(b, it, desde, d), guia) }.filter { it.second > -EMPATE }.maxByOrNull { it.second }?.first.orEmpty()
            .also { println("%-24s por niveles: %s".format(b.id, it.joinToString { p -> "${p.nivel} ${p.ranura.clave}" }.ifBlank { "nada" })) }
            .let { sinConjuntosAMedias(b, it, d) }
    }

    /** El nivel de la fase final: ahí se prueban los conjuntos enteros (v1.363). */
    private const val NIVEL_FINAL = 95
    /** Menos de estos en un mapa son pocos para una pieza que sueltan menos de 1 de cada 100 veces. */
    private const val POCOS = 20

    private fun ranura(id: Int, d: DatosDelJuego): RanuraDeBuild? = d.objeto(id)?.equipo?.let { e ->
        RanuraDeBuild.values().firstOrNull { it != RanuraDeBuild.MUNICION && it.mascara and e.donde != 0 } }

    /**
     * Los conjuntos que la build puede llevar enteros a [NIVEL_FINAL] (v1.363): de piezas (sin cartas ni armas: el arma la elige la medida, fila
     * por fila) que su clase se pone y que se consiguen, de la plaza o de un monstruo que no es MVP (los mini jefes cuentan) en un mapa ya abierto,
     * al 0,02 % o más. Solos y de a dos cuando no chocan de ranura (los de la Bendición de Odín comparten la armadura).
     */
    private fun paquetes(b: Build, d: DatosDelJuego): List<List<Int>> {
        val clase = BuildsQueVanJuntas.claseEn(b, NIVEL_FINAL).first
        // Como en medir.mjs: un mini jefe del que hay un par en el mapa y la suelta menos de 1 de cada 100 veces no cuenta.
        fun cae(id: Int) = d.quienesLoSueltan(id).any { m -> !m.jefe && m.drops.any { x -> x.first == id && x.second >= 2 &&
            d.mapas.values.any { i -> (i.abre ?: Int.MAX_VALUE) <= NIVEL_FINAL && i.spawn.any { s -> s.first == m.id && (!m.mini || x.second >= 100 || s.second >= POCOS) } } } }
        fun sirve(id: Int): Boolean {
            val o = d.objeto(id) ?: return false
            val e = o.equipo ?: return false
            if (o.tipo == "Carta" || e.donde and 2 != 0 || ranura(id, d) == null) return false
            if (e.nivelMinimo > NIVEL_FINAL || !DirectorDeEquipo.claseValida(e, clase, NIVEL_FINAL)) return false
            return EquipoDeBuild.tiendaEnProntera(id, d) != null || cae(id)
        }
        fun cabe(p: List<Int>) = p.groupBy { ranura(it, d)!! }.all { (r, l) -> l.size <= if (r == RanuraDeBuild.ACCESORIO) 2 else 1 }
        val solos = d.conjuntos.map { it.piezas }.filter { p -> p.size >= 2 && p.distinct().size == p.size && p.all(::sirve) && cabe(p) }
        val pares = solos.flatMapIndexed { i, x -> solos.drop(i + 1).map { y -> (x + y).distinct() } }.filter(::cabe)
        return (solos + pares).distinct()
    }

    /**
     * [piezas] con las de [paquete] delante en sus ranuras de la fase final: en la fila que ya la tenía, en la primera de su ranura o en una
     * nueva. El porqué de cada una dice con cuáles hace conjunto.
     */
    private fun conPaquete(piezas: List<EquipoMedido.Pieza>, paquete: List<Int>, filas: List<Fila>, b: Build, d: DatosDelJuego): List<EquipoMedido.Pieza> {
        val fase = b.equipoEn(NIVEL_FINAL)!!
        val sale = piezas.toMutableList()
        val tomadas = HashSet<Int>()
        for (id in paquete) {
            val r = ranura(id, d)!!
            val suyas = sale.indices.filter { sale[it].ranura == r && sale[it].nivel in fase.desde..fase.hasta && it !in tomadas }
            val i = suyas.firstOrNull { sale[it].objetos.first() == id } ?: suyas.firstOrNull { id in sale[it].objetos } ?: suyas.firstOrNull()
            val otras = d.conjuntos.filter { c -> id in c.piezas && paquete.containsAll(c.piezas) }.map { c -> c.piezas.filter { it != id }.map { d.objeto(it)?.nombre ?: "$it" } }
                .joinToString(" y con ") { n -> if (n.size == 1) n[0] else n.dropLast(1).joinToString(", ") + " y " + n.last() }
            val medida = filas.firstNotNullOfOrNull { f -> f.porque(id)?.takeIf { f.pieza.nivel in fase.desde..fase.hasta } }?.replace(HACE_CONJUNTO, "")
                ?: "Elegida con la medida de caza de la app a nivel $NIVEL_FINAL, con el conjunto entero puesto."
            val porque = "$medida Hace conjunto con $otras: la medida es con todas puestas."
            if (i != null) { sale[i] = sale[i].copy(objetos = listOf(id) + sale[i].objetos.filter { it != id }, porque = porque); tomadas += i }
            else { sale += EquipoMedido.Pieza(NIVEL_FINAL, r, listOf(id), porque); tomadas += sale.lastIndex }
        }
        return sale
    }

    private val HACE_CONJUNTO = Regex(" Hace conjunto con [^:]+: la medida es con todas puestas\\.")

    /**
     * Lo elegido sin decir «hace conjunto» de una pieza cuyo conjunto no quedó entero delante (v1.363): la medida de la app puede haber puesto
     * otra pieza primero en una de sus ranuras, y la build no pide un conjunto a medias.
     */
    private fun sinConjuntosAMedias(b: Build, piezas: List<EquipoMedido.Pieza>, d: DatosDelJuego): List<EquipoMedido.Pieza> {
        if (piezas.none { HACE_CONJUNTO.containsMatchIn(it.porque) }) return piezas
        val con = EquipoMedido.aplicar(listOf(b), mapOf(b.id to piezas)).single()
        return piezas.map { p ->
            val delante = con.equipoEn(p.nivel)!!.piezas.map { it.item }.groupingBy { it }.eachCount()
            if (d.conjuntosDe(p.objetos.first()).any { it.completo(delante) }) p else p.copy(porque = p.porque.replace(HACE_CONJUNTO, ""))
        }
    }
}
