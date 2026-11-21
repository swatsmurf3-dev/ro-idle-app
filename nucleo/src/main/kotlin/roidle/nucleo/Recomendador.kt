package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/** Lo que trae la app de la wiki (herramientas/armar-juego.py → juego.json). */
class DatosDelJuego(
    val mapas: Map<String, InfoMapa>,
    val objetos: List<Objeto>,
    val builds: List<Build> = emptyList(),
    val refino: TablaDeRefino? = null,
) {
    /** Arma o armadura: grupo de refino (Weapon/Armor), nivel de arma (1–4) y si se refina. */
    data class Equipo(val grupo: String, val nivel: Int, val refinable: Boolean)

    data class InfoMapa(val nombre: String, val hpPromedio: Int, val zenyPor100: Int, val abre: Int?)
    data class DondeCae(val mapa: String, val por100: Double, val partePct: Double, val legendario: Boolean)
    data class Objeto(val id: Int, val nombre: String, val nombrePt: String, val tipo: String, val dondeCae: List<DondeCae>, val ventaNpc: Int = 0,
        val equipo: Equipo? = null, val tiendas: List<String> = emptyList(),
    ) {
        val claveBusqueda: String = sinAcentos("$nombre $nombrePt")
    }

    private val porId: Map<Int, Objeto> by lazy { objetos.associateBy { it.id } }
    fun objeto(id: Int): Objeto? = porId[id]

    /** Lo que deja cada objeto vendido al NPC en [mapa], por cada 100 monstruos, de más a menos. */
    fun ventaPorMapa(mapa: String): List<Pair<Objeto, Double>> = porMapa[mapa].orEmpty()

    private val porMapa: Map<String, List<Pair<Objeto, Double>>> by lazy {
        val m = HashMap<String, ArrayList<Pair<Objeto, Double>>>()
        objetos.filter { it.ventaNpc > 0 }.forEach { o ->
            o.dondeCae.filter { !it.legendario && it.por100 > 0 }.forEach { m.getOrPut(it.mapa) { ArrayList() } += o to it.por100 * o.ventaNpc }
        }
        m.mapValues { (_, l) -> l.sortedByDescending { it.second } }
    }

    fun buscar(texto: String, max: Int = 12): List<Objeto> {
        val t = sinAcentos(texto).trim()
        if (t.length < 2) return emptyList()
        val partes = t.split(Regex("\\s+"))
        return objetos.asSequence()
            .filter { o -> o.dondeCae.isNotEmpty() && partes.all { o.claveBusqueda.contains(it) } }
            .sortedWith(compareBy({ !sinAcentos(it.nombre).startsWith(t) && !sinAcentos(it.nombrePt).startsWith(t) }, { it.nombre.length }))
            .take(max).toList()
    }

    companion object {
        fun delRecurso(): DatosDelJuego {
            val texto = DatosDelJuego::class.java.getResourceAsStream("/roidle/nucleo/juego.json")?.bufferedReader()?.readText()
                ?: error("No viene juego.json dentro de la app")
            return desdeTexto(texto)
        }

        fun desdeTexto(texto: String): DatosDelJuego {
            val j = JSONObject(texto)
            val mapas = HashMap<String, InfoMapa>()
            j.optJSONObject("mapas")?.let { m ->
                m.keys().forEach { k ->
                    val o = m.getJSONObject(k)
                    mapas[k] = InfoMapa(o.optString("n", k), o.optInt("hp"), o.optInt("zn"), if (o.isNull("ab")) null else o.optInt("ab"))
                }
            }
            val objs = ArrayList<Objeto>()
            val a = j.optJSONArray("objetos") ?: JSONArray()
            for (i in 0 until a.length()) {
                val o = a.getJSONArray(i)
                val donde = o.optJSONArray(4)?.let { d ->
                    (0 until d.length()).map { x -> d.getJSONArray(x).let { DondeCae(it.getString(0), it.optDouble(1), it.optDouble(2), it.optInt(3) == 1) } }
                } ?: emptyList()
                val equipo = o.optJSONArray(6)?.let { e -> Equipo(e.getString(0), e.optInt(1, 1), e.optInt(2) == 1) }
                val tiendas = o.optJSONArray(7)?.let { t -> (0 until t.length()).map { t.getString(it) } } ?: emptyList()
                objs += Objeto(o.getInt(0), o.optString(1), o.optString(2), o.optString(3), donde, o.optInt(5, 0), equipo, tiendas)
            }
            val builds = j.optJSONArray("builds")?.let { b -> (0 until b.length()).map { Build.leer(b.getJSONObject(it)) } } ?: emptyList()
            return DatosDelJuego(mapas, objs, builds, TablaDeRefino.leer(j.optJSONObject("refino")))
        }
    }
}

fun sinAcentos(s: String): String =
    java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

/**
 * Elige mapas para un objetivo, entre los que tu nivel ya abre. Usa el catálogo del servidor (nivel
 * que abre, EXP promedio, tabla de EXP por diferencia de nivel, jugadores en el mapa) y lo que trae
 * la app de la wiki (HP promedio, zeny por 100 monstruos, dónde cae cada objeto).
 *
 * No sabe tu build ni tu equipo: ordena por lo que rinde cada golpe (EXP o zeny frente al HP de los
 * monstruos) y castiga los mapas con monstruos muy por encima de tu nivel.
 */
object Recomendador {
    enum class Meta { EXP, ZENY, OBJETO }

    data class Sugerencia(
        val mapa: String,
        val nombre: String,
        val puntaje: Double,
        val valor: String,
        val detalle: String,
        val dificultad: String,
        val jugadores: Int,
    )

    fun dificultad(nivelMedio: Double, nivel: Int): String {
        val d = nivelMedio - nivel
        return when {
            d <= -10 -> "muy fácil"
            d <= 3 -> "parejo"
            d <= 6 -> "exigente"
            else -> "difícil"
        }
    }

    private fun castigo(nivelMedio: Double, nivel: Int): Double {
        val d = nivelMedio - nivel
        return when {
            d <= 3 -> 1.0
            d <= 6 -> 0.6
            else -> 0.2
        }
    }

    private fun castigoPorGente(jugadores: Int): Double = when {
        jugadores >= 300 -> 0.75
        jugadores >= 100 -> 0.9
        else -> 1.0
    }

    fun sugerir(meta: Meta, nivel: Int, catalogo: Catalogo, datos: DatosDelJuego, objetoId: Int? = null, max: Int = 10): List<Sugerencia> {
        val abiertos = catalogo.mapas.filter { it.nivelQueAbre <= nivel && it.monstruos.isNotEmpty() && !it.region.startsWith("Covil") }
        val lista = when (meta) {
            Meta.EXP, Meta.ZENY -> abiertos.mapNotNull { m ->
                val info = datos.mapas[m.id] ?: return@mapNotNull null
                val hp = info.hpPromedio.takeIf { it > 0 } ?: return@mapNotNull null
                val gente = catalogo.jugadores[m.id] ?: 0
                val tasa = catalogo.tasaExp(Math.round(m.nivelMedio - nivel).toInt())
                val expReal = m.expBase * tasa / 100.0
                val base = if (meta == Meta.EXP) expReal / hp else (info.zenyPor100 / 100.0) / hp
                if (base <= 0) return@mapNotNull null
                Sugerencia(
                    mapa = m.id, nombre = m.nombre,
                    puntaje = base * castigo(m.nivelMedio, nivel) * castigoPorGente(gente),
                    valor = if (meta == Meta.EXP) "${fmt(expReal)} EXP por monstruo" else "≈ ${fmt(info.zenyPor100.toDouble())} z por 100 monstruos (vendiendo el botín al NPC)",
                    detalle = "Monstruos Nv ${m.nivelMin}–${m.nivelMax} · HP prom. $hp · " + if (meta == Meta.EXP) "recibes el $tasa% de su EXP"
                        else "más deja: " + datos.ventaPorMapa(m.id).take(3).joinToString(", ") { (o, z) -> "${o.nombre} ${fmt(z)} z" }.ifEmpty { "—" },
                    dificultad = dificultad(m.nivelMedio, nivel), jugadores = gente,
                )
            }
            Meta.OBJETO -> {
                val obj = datos.objetos.firstOrNull { it.id == objetoId } ?: return emptyList()
                obj.dondeCae.mapNotNull { dc ->
                    val m = catalogo.mapa(dc.mapa) ?: return@mapNotNull null
                    if (m.nivelQueAbre > nivel) return@mapNotNull null
                    val gente = catalogo.jugadores[m.id] ?: 0
                    val base = if (dc.legendario) dc.partePct / 1000.0 else dc.por100
                    Sugerencia(
                        mapa = m.id, nombre = m.nombre,
                        puntaje = base * castigo(m.nivelMedio, nivel) * castigoPorGente(gente),
                        valor = if (dc.legendario) "${fmt(dc.partePct)}% del mapa lo suelta (legendario)" else "${fmt(dc.por100)} por cada 100 monstruos",
                        detalle = "Monstruos Nv ${m.nivelMin}–${m.nivelMax} · abre en Nv ${m.nivelQueAbre}",
                        dificultad = dificultad(m.nivelMedio, nivel), jugadores = gente,
                    )
                }
            }
        }
        return lista.sortedByDescending { it.puntaje }.take(max)
    }

    /**
     * Para buscar un objeto en un mapa: qué monstruos de ese mapa lo sueltan (atacar) y cuáles no
     * (ignorar), según el catálogo del servidor.
     */
    fun quienLoSuelta(catalogo: Catalogo, mapa: String, objetoId: Int): Pair<List<MonstruoDelMapa>, List<MonstruoDelMapa>> {
        val m = catalogo.mapa(mapa) ?: return emptyList<MonstruoDelMapa>() to emptyList()
        return m.monstruos.partition { objetoId in it.drops }
    }

    private fun fmt(v: Double): String = if (v >= 100) "%,.0f".format(v) else if (v >= 1) "%.1f".format(v) else "%.2f".format(v)
}
