package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Lo que hace la app en la revisión de las builds (`herramientas/revision-de-builds`): mide una build y sus variantes con la medida de la app
 * ([BuildsQueVanJuntas.tramos]: la EXP por hora en los mapas de cada nivel donde mejor le va, con su riesgo).
 * `RevisarBuilds <juego.json> <casos.json | todas> <salida.json>` («todas»: todas las builds como están, a nivel 95, en todos sus mapas). Un caso: 
 * {"build": id, "nombre": "...", "perfil": [6] | "fases": [[desde,hasta,6…]],
 * "piezas": {ranura: [ids]}, "quitar": [ranuras], "cartas": {ranura: [ids]}, "desde": nivel, "niveles": [95, …]}.
 */
object RevisarBuilds {
    private fun costoHasta(v: Int) = (1 until v).sumOf { SeguirBuild.costo(it) }
    private fun puntos(nivel: Int, d: DatosDelJuego) = (1..nivel).sumOf { d.puntosPorNivel.getOrElse(it) { 0 } }

    /** [perfil] (los atributos finales) con los puntos de [nivel]: todos en la misma proporción; lo que sobra, al más alto que aún sube. */
    fun objetivoEn(perfil: List<Int>, nivel: Int, d: DatosDelJuego): Atributos {
        val tengo = puntos(nivel, d)
        var lo = 0.0; var hi = 1.6
        fun con(s: Double) = perfil.map { (1 + (it - 1) * s).toInt().coerceIn(1, 99) }
        repeat(50) { val s = (lo + hi) / 2; if (con(s).sumOf { costoHasta(it) } <= tengo) lo = s else hi = s }
        val a = con(lo).toMutableList()
        var libres = tengo - a.sumOf { costoHasta(it) }
        val orden = perfil.indices.sortedByDescending { perfil[it] }
        var cambio = true
        while (cambio) {
            cambio = false
            for (i in orden) {
                if (perfil[i] <= 1 || a[i] >= 99) continue
                val c = SeguirBuild.costo(a[i])
                if (c <= libres) { a[i]++; libres -= c; cambio = true; break }
            }
        }
        return Atributos(a[0], a[1], a[2], a[3], a[4], a[5])
    }

    private fun ints(a: JSONArray?) = if (a == null) emptyList() else List(a.length()) { a.getInt(it) }

    fun variante(b: Build, c: JSONObject, d: DatosDelJuego): Build {
        var v = b.copy(id = b.id + "~" + c.optString("nombre", "x"))
        c.optJSONArray("perfil")?.let { p ->
            val perfil = ints(p)
            val cortes = (BuildsQueVanJuntas.NIVELES + ints(c.optJSONArray("niveles")) + listOf(99)).distinct().sorted()
            var antes = 0
            v = v.copy(fases = cortes.map { n -> Build.Fase(antes + 1, n, objetivoEn(perfil, n, d)).also { antes = n } })
        }
        c.optJSONArray("fases")?.let { fs ->
            v = v.copy(fases = List(fs.length()) { i -> ints(fs.getJSONArray(i)).let { f -> Build.Fase(f[0], f[1], Atributos(f[2], f[3], f[4], f[5], f[6], f[7])) } })
        }
        val desde = c.optInt("desde", 1)
        val piezas = c.optJSONObject("piezas")
        val cartas = c.optJSONObject("cartas")
        val quitar = c.optJSONArray("quitar")?.let { a -> List(a.length()) { RanuraDeBuild.de(a.getString(it))!! } }.orEmpty()
        if (piezas != null || cartas != null || quitar.isNotEmpty()) {
            v = v.copy(equipoCompleto = v.equipoCompleto.map { f ->
                if (f.hasta < desde) f else {
                    var ps = f.piezas.filter { it.ranura !in quitar }
                    var cs = f.cartas
                    piezas?.keys()?.forEach { k ->
                        val r = RanuraDeBuild.de(k)!!
                        val ids = ints(piezas.getJSONArray(k))
                        val nuevas = if (r == RanuraDeBuild.ACCESORIO) ids.map { PiezaDeBuild(r, it, emptyList(), "variante") }
                            else listOf(PiezaDeBuild(r, ids.first(), ids.drop(1), "variante"))
                        ps = nuevas + ps.filter { it.ranura != r }
                    }
                    cartas?.keys()?.forEach { k ->
                        val r = RanuraDeBuild.de(k)!!
                        cs = ints(cartas.getJSONArray(k)).map { CartaDeRanura(r, it, "variante") } + cs.filter { it.ranura != r }
                    }
                    f.copy(piezas = ps, cartas = cs)
                }
            })
        }
        return v
    }

    private fun r1(x: Double) = Math.round(x * 10) / 10.0

    fun medir(b: Build, c: JSONObject, d: DatosDelJuego): JSONObject {
        val o = JSONObject().put("id", b.id)
        val ts = BuildsQueVanJuntas.tramos(listOf(b), d, 10)
        o.put("tramos", JSONArray(ts.mapIndexed { i, t -> JSONArray(listOf(BuildsQueVanJuntas.NIVELES[i], r1(t.expHora), t.mapas, t.aguanta)) }))
        val g = BuildsQueVanJuntas.general(listOf(b), d, 10)
        if (g != null) o.put("horas", r1(g.horas)).put("aguanta", Math.round(g.aguanta * 100) / 100.0).put("sinMapa", g.sinMapa)
        val detalle = JSONArray()
        for (nivel in ints(c.optJSONArray("niveles")).ifEmpty { listOf(95) }) MotorDeCaza.aparte {
            val a = BuildsQueVanJuntas.armar(b, nivel, d)
            val base = PlanificadorDeRuta.atributosEn(Atributos(1, 1, 1, 1, 1, 1), 1, nivel, b, d)
            val y = a.yo
            val grupo = HashMap<String, Pair<Double, Riesgo>>()
            fun valor(g: Pair<Double, Riesgo>?) = if (g == null) 0.0 else when { g.second.orden <= Riesgo.POCIONES.orden -> g.first; g.second == Riesgo.ARRIESGADO -> g.first * 0.5; else -> 0.0 }
            val mapas = BuildsQueVanJuntas.mapasDelNivel(nivel, d).mapNotNull { m ->
                val x = BuildsQueVanJuntas.municionPara(a, m, d)?.let { BuildsQueVanJuntas.armar(b, nivel, d, it) } ?: a
                val g = CazaEnGrupo.rendimiento(m, listOf(CazaEnGrupo.Miembro("x", x.yo, false, true, x.habilidades, x.sp)), d, null, true)
                if (g != null) grupo[m] = (g.expHora.values.minOrNull() ?: 0.0) to g.riesgo
                MotorDeCaza.rendimiento(m, x.yo, d, null, emptySet(), Pociones.de(emptyList(), d), 1.0, null, x.habilidades, x.sp)?.takeIf { it.expHora > 0 }?.let { m to it }
            }.sortedWith(compareBy({ -valor(grupo[it.first]) }, { it.second.riesgo.orden >= Riesgo.MORTAL.orden }, { -it.second.expHora })).take(c.optInt("mapas", 8))
            detalle.put(JSONObject().put("nivel", nivel).put("clase", a.clase).put("atr", JSONArray(base.lista())).put("atrConBono", JSONArray(y.atributos.lista()))
                .put("hp", y.hpMax).put("sp", a.sp).put("arma", y.armaTipo).put("atkStatus", y.atkStatus).put("atkArma", y.atkArma).put("atkRefino", y.atkRefino)
                .put("hit", y.hit).put("flee", y.flee).put("crit", r1(y.criticoPct)).put("amotion", y.amotionMs).put("matk", JSONArray(listOf(y.matkMin, y.matkMax)))
                .put("def", JSONArray(listOf(y.defEquipo, y.defVit)))
                .put("equipo", JSONArray(a.equipo.map { JSONArray(listOf(it.itemId, it.refino, JSONArray(it.cartas), it.puesto)) }))
                .put("habilidades", JSONArray(a.habilidades.map { "${it.id}:${it.nivel}:${it.nombre}" }))
                .put("mapas", JSONArray(mapas.map { (m, r) -> JSONObject().put("mapa", m).put("exp", Math.round(r.expHora)).put("riesgo", r.riesgo.toString())
                    .put("abates", r1(r.abatesHora)).put("pociones", r1(r.pocionesHora)).put("zPociones", Math.round(r.costoPocionesHora))
                    .put("usa", r.estrategia?.takeIf { it.usarHabilidades }?.habilidad?.nombre ?: "golpe normal")
                    .put("alcanzaSp", r.estrategia?.alcanzaSp?.let { Math.round(it * 100) / 100.0 } ?: 1.0)
                    .put("porPelea", r1(r.abatesPorPelea)).put("aguanta", r.aguanta)
                    .put("expG", Math.round(grupo[m]?.first ?: 0.0)).put("riesgoG", grupo[m]?.second?.toString() ?: "-").put("seg", r1(r.segPorAbate)).put("zeny", Math.round(r.zenyBrutoHora)).put("pocH", Math.round(r.pocionesHora)).put("total", d.mapas[m]?.spawn?.sumOf { it.second } ?: 0) })))
        }
        o.put("detalle", detalle)
        return o
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val d = DatosDelJuego.desdeTexto(File(args[0]).readText())
        val porId = TiersDeBuilds.medibles(d).associateBy { it.id }
        val casos = if (args[1] == "todas") JSONArray(porId.keys.map { JSONObject().put("build", it).put("niveles", JSONArray(listOf(95))).put("mapas", 40) })
            else JSONArray(File(args[1]).readText())
        val sale = JSONArray()
        for (i in 0 until casos.length()) {
            val c = casos.getJSONObject(i)
            val b = porId[c.getString("build")] ?: run { System.err.println("sin build ${c.getString("build")}"); null } ?: continue
            val v = if (c.has("nombre")) variante(b, c, d) else b
            try { sale.put(medir(v, c, d).put("build", b.id).put("nombre", c.optString("nombre", ""))) }
            catch (e: Exception) { System.err.println("${b.id} ${c.optString("nombre")}: $e"); e.printStackTrace() }
            if (i % 10 == 9) System.err.println("… ${i + 1}/${casos.length()}")
        }
        File(args[2]).writeText(sale.toString())
    }
}
