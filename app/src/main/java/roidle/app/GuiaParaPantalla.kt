package roidle.app

import roidle.app.ui.BuildDeLista
import roidle.app.ui.ComboVista
import roidle.app.ui.ComoSeConsigue
import roidle.app.ui.FaseDeLaFicha
import roidle.app.ui.FichaDeBuild
import roidle.app.ui.GrupoDeCombos
import roidle.app.ui.GrupoDeOficiales
import roidle.app.ui.GuiaVista
import roidle.app.ui.LineaDeSupuesto
import roidle.app.ui.LineaDeTier
import roidle.app.ui.MetaDeNivel
import roidle.app.ui.ObjetoBuscable
import roidle.app.ui.OpcionBuild
import roidle.app.ui.PasoDeHabilidad
import roidle.app.ui.PiezaDeLaFicha
import roidle.app.ui.RamaDeBuilds
import roidle.app.ui.TiersDeLaFicha
import roidle.app.ui.TiersVista
import roidle.app.ui.TipoObjeto
import roidle.app.ui.TramoDeHabilidades
import roidle.nucleo.AsesorDeBuild
import roidle.nucleo.Atributos
import roidle.nucleo.Build
import roidle.nucleo.BuildsOficiales
import roidle.nucleo.DatosDelJuego
import roidle.nucleo.EnMochila
import roidle.nucleo.EquipoDeBuild
import roidle.nucleo.RanuraDeBuild
import roidle.nucleo.SeguirBuild
import roidle.nucleo.TiersDeBuilds
import roidle.nucleo.Trascendidas
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * De los datos del juego a lo que dibuja la Guía de builds (v1.385; [roidle.app.ui.GuiaDeBuilds]): las listas, la ficha de cada build y las que puede
 * elegir un personaje. Sin Android ni nada guardado: solo cuenta lo que hay en [DatosDelJuego] y en [TiersDeBuilds].
 */
object GuiaParaPantalla {
    /** Lo que lleva y guarda uno de tus personajes conectados, para decir en la ficha quién tiene cada pieza. */
    data class Mochila(val quien: String, val clase: String?, val cosas: List<EnMochila>)

    /** La primera clase de cada camino, en el orden en que se ven. */
    private val RAMAS = listOf("Swordman", "Mage", "Archer", "Acolyte", "Merchant", "Thief", "Supernovice", "Gunslinger", "Ninja", "Taekwon")

    private fun rama(b: Build): String = b.camino.getOrElse(1) { b.camino.firstOrNull().orEmpty() }
    private fun ordenDeRama(r: String): Int = RAMAS.indexOf(r).let { if (it < 0) RAMAS.size else it }

    /** El nombre de una clase como la ve quien juega en español («Lord_Knight» → «Lord Caballero»). */
    private fun clase(d: DatosDelJuego, id: String): String = d.clases[id]?.nombreEs ?: id

    /** Las clases de [b]: «Cazador y Francotirador» (antes y después de renacer); de una que empieza al renacer, solo la trascendida. */
    private fun clases(d: DatosDelJuego, b: Build): String {
        val ultima = b.camino.lastOrNull() ?: return ""
        val trascendida = Trascendidas.de(ultima)
        return if (b.empiezaAlRenacer && trascendida != null) clase(d, trascendida) else listOfNotNull(ultima, trascendida).joinToString(" y ") { clase(d, it) }
    }

    /** El nombre de una build sin lo de entre paréntesis del final: «Bardo — AGI/DES». */
    fun nombreCorto(b: Build): String = b.nombre.replace(Regex("\\s*\\([^()]*\\)\\s*$"), "").trim()

    private fun nombreCorto(d: DatosDelJuego, id: String, propia: String = ""): String = if (id == propia) "esta" else d.build(id)?.let { nombreCorto(it) } ?: id

    /** Los tiers de [b] (v1.298); null en las oficiales, que no se miden, y en las que la app no arma a cada nivel. */
    fun tiersDe(d: DatosDelJuego, b: Build?): TiersVista? {
        val x = TiersDeBuilds.tabla?.get(b?.id)?.takeUnless { b?.oficial == true } ?: return null
        val par = x.mejorPareja.builds.firstOrNull { it != x.id } ?: x.id
        return TiersVista(x.sola.tier, x.pareja.tier, x.grupo.tier, d.build(par)?.let { nombreCorto(it) }, (0..2).map { x.firme(it) })
    }

    // ── Las listas ─────────────────────────────────────────────────────────

    private var hecha: Pair<DatosDelJuego, GuiaVista>? = null

    /** La guía entera. Sale solo de los datos: se arma una vez. */
    @Synchronized fun guia(d: DatosDelJuego): GuiaVista = hecha?.takeIf { it.first === d }?.second ?: armar(d).also { hecha = d to it }

    private fun armar(d: DatosDelJuego): GuiaVista {
        val oficiales = d.oficiales.groupBy { it.camino.last() }.entries.sortedBy { (_, bs) -> ordenDeRama(rama(bs.first())) }.map { (ultima, bs) ->
            val trascendida = Trascendidas.de(ultima)
            val nota = when {
                trascendida == null -> ""
                // La wiki, en la página de cada trascendida sin builds propias: «usa las de Cruzado: el mismo árbol y las mismas armas, con más puntos».
                bs.none { it.trascendida != null } -> "${clase(d, trascendida)}: al renacer usa estas mismas, con el mismo árbol de habilidades, las mismas armas y más puntos."
                else -> "${clase(d, trascendida)}: tiene la suya, marcada «Trascendida». Las demás siguen igual al renacer, con más puntos."
            }
            GrupoDeOficiales(listOfNotNull(ultima, trascendida).joinToString(" y ") { clase(d, it) }, rama(bs.first()), nota, bs.map { deLista(d, it) })
        }
        val tabla = TiersDeBuilds.tabla
        fun combo(c: TiersDeBuilds.Combinacion): ComboVista {
            val (mejor, peor) = c.rango()
            return ComboVista(c.tier, c.grupo.builds.joinToString(" + ") { nombreCorto(d, it) }, "${c.grupo.puntos} pts · ${horas(c.grupo.horas)} hasta el 99 · " +
                (if (c.firme) "firme" else "≈ depende de los supuestos: de $mejor a $peor"), c.firme, c.grupo.builds)
        }
        val combos = if (tabla == null || tabla.parejas.isEmpty()) emptyList() else listOf(GrupoDeCombos("Parejas", tabla.parejas.take(10).map(::combo))) +
            tabla.grupos.toSortedMap().map { (n, cs) -> GrupoDeCombos("Grupos de $n", cs.take(5).map(::combo)) }
        return GuiaVista(d.builds.map { deLista(d, it) }, oficiales,
            (d.builds + d.oficiales).map { rama(it) }.distinct().sortedBy { ordenDeRama(it) }.map { RamaDeBuilds(it, clase(d, it)) }, combos,
            if (tabla == null) "" else "Firme: con otros supuestos (${tabla.variantes.joinToString("; ")}) no cambia más de un tier. Se repiten builds: dos personajes con la " +
                "misma también cuentan.")
    }

    private fun horas(h: Double): String = "${ControladorUi.miles(h.toLong())} h"

    /** Lo que la wiki dice de una oficial, en palabras cortas. */
    private fun datosDe(b: Build): List<String> = b.guiaOficial?.let { g -> listOf(g.dificultad, g.costo.ifBlank { null }?.let { "Costo ${it.lowercase()}" }.orEmpty()) }
        .orEmpty().filter { it.isNotBlank() }

    /** Qué pasa con una oficial al renacer, si hay otra de por medio. */
    private fun notaDe(b: Build): String = when {
        b.empiezaAlRenacer -> "Empieza al renacer; hasta entonces sigue «${b.guiaOficial!!.nombre}»."
        b.oficial && b.trascendida != null -> "Al renacer sigue con «${b.trascendida!!.nombre}»."
        else -> ""
    }

    private fun deLista(d: DatosDelJuego, b: Build): BuildDeLista {
        val x = TiersDeBuilds.tabla?.get(b.id)?.takeUnless { b.oficial }
        return BuildDeLista(b.id, b.nombre, b.oficial, clases(d, b), rama(b), tiersDe(d, b), x?.let { t -> (0..2).map { t.columna(it).puntos } }.orEmpty(),
            if (b.oficial) b.empiezaAlRenacer else b.trascendida != null, datosDe(b), b.guiaOficial?.recomendada == true, notaDe(b))
    }

    // ── Las que puede elegir uno ─────────────────────────────────────────────

    /**
     * Las builds para elegirle a un personaje: las de su clase, primero las hechas para él y después las oficiales, y «No seguir build». [clase]: el
     * número de la suya (null si todavía no se sabe: todas); [atributos] y [habilidades], si está conectado, para decir cuál se le parece más; [actual],
     * la que sigue; [sinBuild], si le pediste no seguir ninguna.
     */
    fun opciones(d: DatosDelJuego, clase: Int?, nivel: Int, atributos: Atributos?, habilidades: Map<Int, Int>, actual: Build?, sinBuild: Boolean): List<OpcionBuild> {
        val n = clase?.let { SeguirBuild.CLASES[it] }
        val suyas = d.todasLasBuilds.filter { n == null || n in it.camino }.let { l ->
            if (clase == null || clase !in Trascendidas.CLASES) return@let l
            // Ya renacido, la oficial que empieza ahí y la de antes que sigue con ella son la misma: va una sola vez, la que ya sigue si es una de las dos.
            val dobles = l.filter { it.empiezaAlRenacer }.mapNotNull { t -> l.firstOrNull { !it.empiezaAlRenacer && it.oficial && it.trascendida?.nombre == t.trascendida?.nombre }?.let { t to it } }
            val sobran = dobles.map { (t, antes) -> if (antes.id == actual?.id) t.id else antes.id }.toSet()
            l.filter { it.id !in sobran }
        }
        val afin = atributos?.let { a -> runCatching { AsesorDeBuild.ordenar(suyas, clase, nivel, a, habilidades).firstOrNull()?.build?.id }.getOrNull() }
        return suyas.map { b ->
            // Ya renacido, con el nombre de la parte trascendida si la build la trae (v1.239).
            val v = b.paraClase(clase)
            OpcionBuild(b.id, v.nombre, if (b.id == afin) "La más parecida a los puntos que ya tiene" else "", b.id == actual?.id, tiersDe(d, b), b.oficial, rama(b), if (v === b) notaDe(b) else "",
                datosDe(b).let { x -> if (b.guiaOficial?.recomendada == true) listOf("La recomienda el juego") + x else x })
        } + OpcionBuild(null, "No seguir build", "Repartes tú los puntos", actual == null && sinBuild)
    }

    // ── La ficha ─────────────────────────────────────────────────────────

    /**
     * La build [id] entera, en su parte de después de renacer si [renacida] y la trae (null: en la suya, si empieza al renacer). [mochilas]: lo que llevan
     * tus personajes conectados; se mira en las de quienes pueden seguirla.
     */
    fun ficha(d: DatosDelJuego, id: String, renacida: Boolean? = null, mochilas: List<Mochila> = emptyList()): FichaDeBuild? {
        val b = d.build(id) ?: return null
        val otra = b.trascendida
        val v = otra?.takeIf { renacida ?: b.empiezaAlRenacer } ?: b
        val guia = v.guiaOficial
        val trascendida = b.camino.lastOrNull()?.let { Trascendidas.de(it) }
        val camino = if (v !== b) Trascendidas.camino(b).takeLast(3) else b.camino
        val alRenacer = when {
            trascendida == null -> ""
            otra == null -> "Al renacer (${clase(d, trascendida)}) la sigue igual: las mismas habilidades y las mismas armas, con más puntos."
            b.empiezaAlRenacer && v === b -> "Hasta renacer sigue la oficial «${b.guiaOficial!!.nombre}»; después la app cambia sola a la parte trascendida."
            else -> "Al renacer la app sigue sola la parte trascendida: 52 puntos de atributo más y las habilidades del camino trascendido."
        }
        val suyas = mochilas.filter { it.clase != null && it.clase in b.camino }
        return FichaDeBuild(b.id, v.nombre, b.oficial, camino.joinToString(" › ") { clase(d, it) }, b.camino,
            clases(d, b), datosDe(v) + guia?.papel.orEmpty(), guia?.recomendada == true, v.resumen, otra != null, v !== b, alRenacer,
            TiersDeBuilds.tabla?.get(b.id)?.takeUnless { b.oficial }?.let { tiersDeLaFicha(d, it) }, v.porque, v.cuidados, v.calculos,
            guia?.fases.orEmpty().filter { it.objetivo.isNotBlank() }.map { "${it.nombre} · Nv ${it.desde} a ${it.hasta}" to it.objetivo }, guia?.atributos.orEmpty(),
            v.fases.map { MetaDeNivel(it.hasta, it.objetivo.lista()) }, habilidades(d, v, camino),
            v.equipoCompleto.map { f ->
                FaseDeLaFicha(f.nombre, f.desde, f.hasta, f.piezas.map { pieza(d, it.item, it.ranura.nombre, it.porque, it.alternativas, suyas) } +
                    f.cartas.map { pieza(d, it.item, "Carta · ${it.ranura.nombre}", it.porque, emptyList(), suyas) })
            },
            when {
                b.oficial -> "El equipo que da la wiki del juego para esta build."
                b.calculada -> "Equipo elegido con el motor del juego para esta build."
                else -> "Equipo según la build oficial del juego para su clase" + (d.build(b.buildOficial)?.let { ": «${it.nombre}»." } ?: ".")
            } + " La app pone lo de la mochila y compra en la Plaza de Prontera; lo que cae de monstruos queda de objetivo." +
                // Angel creía que la segunda daga era la katar (v1.385).
                if (v.equipoCompleto.any { f -> f.piezas.any { it.ranura == RanuraDeBuild.SEGUNDA_ARMA } }) " Son dos dagas, una en cada mano, y la app pone las dos. No es la " +
                    "katar, que es una sola arma y ocupa las dos manos: esa es la del Asesino de Katar." else "")
    }

    /** Por la clave de su habilidad («AC_DOUBLE»), si es de la primera clase. */
    private val DE_LA_PRIMERA = setOf("NV", "SM", "MG", "AC", "AL", "MC", "TF", "TK")
    private const val BASICA = 1

    /** Las habilidades de [v] en el orden en que la app las aprende, por clase; al final, las que en las oficiales van solo si sobran puntos. */
    private fun habilidades(d: DatosDelJuego, v: Build, camino: List<String>): List<TramoDeHabilidades> {
        val pasos = SeguirBuild.ordenDeAprendizaje(v).filter { it.first.id != BASICA }
            // Quien se queda en su primera clase hasta el nivel de clase 50 aprende ahí todo lo de esa clase (v1.388): lo que su orden deja para el final es
            // por quien ya había cambiado en el 40.
            .let { l -> if (v.guiaOficial?.cambiaEn == null) l else l.sortedBy { (h, _) -> h.codigo.substringBefore('_') !in DE_LA_PRIMERA } }
        val firmes = pasos.size - BuildsOficiales.siSobran(v)
        val dosClases = camino.size > 2
        val r = ArrayList<Pair<String, ArrayList<PasoDeHabilidad>>>()
        pasos.forEachIndexed { i, (h, nivel) ->
            val titulo = when {
                i >= firmes -> "Si sobran puntos" + if (v.camino.last().let { Trascendidas.de(it) } != null && camino.first() == "Novice") " (al renacer sobran)" else ""
                !dosClases -> ""
                h.codigo.substringBefore('_') in DE_LA_PRIMERA -> "De ${clase(d, camino[1])}" + (v.guiaOficial?.cambiaEn?.let { " (hasta el nivel de clase $it)" } ?: "")
                else -> "De ${clase(d, camino[2])}"
            }
            val mision = v.guiaOficial?.mision(h.id)?.let { (base, deClase) -> "Se aprende con su misión (nivel $base, nivel de clase $deClase)." }
            val paso = PasoDeHabilidad(i + 1, h.nombre.ifBlank { "Habilidad ${h.id}" }, nivel, listOfNotNull(mision, v.guiaOficial?.porque(h.id, nivel)?.ifBlank { null }).joinToString(" "))
            if (r.lastOrNull()?.first != titulo) r += titulo to ArrayList()
            r.last().second += paso
        }
        return r.map { (t, l) -> TramoDeHabilidades(t, l) }
    }

    /** Una pieza o carta del equipo de una build: quién la tiene o cómo se consigue y, por dentro, lo que da, sus alternativas, las tiendas y los mapas. */
    private fun pieza(d: DatosDelJuego, id: Int, ranura: String, porque: String, alternativas: List<Int>, mochilas: List<Mochila>): PiezaDeLaFicha {
        val o = d.objeto(id)
        val puesta = mochilas.filter { m -> m.cosas.any { it.equipado && (it.itemId == id || id in it.cartas) } }.map { it.quien }
        val guardada = mochilas.filter { m -> m.quien !in puesta && m.cosas.any { !it.equipado && (it.itemId == id || id in it.cartas) } }.map { it.quien }
        val cae = o?.dondeCae?.filter { !it.legendario }.orEmpty()
        val legendario = o?.dondeCae?.any { it.legendario } == true
        val tiendas = o?.tiendas.orEmpty()
        val (estado, como) = when {
            puesta.isNotEmpty() -> (if (puesta.size == 1) "La lleva " else "La llevan ") + ControladorUi.unir(puesta) to ComoSeConsigue.LA_TIENE
            guardada.isNotEmpty() -> (if (guardada.size == 1) "La tiene " else "La tienen ") + ControladorUi.unir(guardada) to ComoSeConsigue.LA_TIENE
            tiendas.isNotEmpty() -> "Tienda" to ComoSeConsigue.TIENDA
            cae.isNotEmpty() -> (if (cae.size == 1) "Cae en 1 mapa" else "Cae en ${cae.size} mapas") to ComoSeConsigue.CAE
            legendario -> "Legendaria" to ComoSeConsigue.OTRA
            else -> "Misión o cofre" to ComoSeConsigue.OTRA
        }
        val e = o?.equipo
        val detalles = ArrayList<String>()
        listOfNotNull(e?.atk?.takeIf { it > 0 }?.let { "ATQ $it" }, e?.def?.takeIf { it > 0 }?.let { "DEF $it" }, EquipoDeBuild.bonosTexto(o).ifBlank { null },
            e?.nivel?.takeIf { e.grupo == "Weapon" && it > 0 }?.let { "arma de nivel $it" }, e?.nivelMinimo?.takeIf { it > 1 }?.let { "desde Nv $it" },
            // Lo que el juego deja solo a las clases trascendidas (v1.346): se dice, para que no se busque antes de renacer.
            if (e?.soloTrascendidas == true) "solo clases trascendidas" else null).takeIf { it.isNotEmpty() }?.let { detalles += it.joinToString(" · ").replaceFirstChar { c -> c.uppercase() } + "." }
        val otras = alternativas.mapNotNull { a -> d.objeto(a)?.let { EquipoDeBuild.nombreConRanuras(it) } }.distinct()
        if (otras.isNotEmpty()) detalles += "Si no: ${otras.joinToString(", ")}."
        if (tiendas.isNotEmpty()) detalles += "Se compra en: " + tiendas.take(3).joinToString("; ") + (o?.precioCompra?.takeIf { it > 0 }?.let { " (≈ ${ControladorUi.miles(it.toLong())} z)" } ?: "") + "."
        if (cae.isNotEmpty()) {
            detalles += "Cae en: " + cae.sortedByDescending { it.por100 }.distinctBy { it.mapa }.take(3).joinToString(" · ") { c ->
                (d.mapas[c.mapa]?.nombre ?: c.mapa) + if (c.estimado) "" else " (${"%.2f".format(Locale.US, c.por100).replace('.', ',')} cada 100)"
            } + "."
            if (cae.all { it.estimado }) detalles += "El juego no publica la probabilidad de las cartas: se calcula con 1 de cada 10.000 veces que derrotas a ese monstruo."
        } else if (tiendas.isEmpty()) detalles += if (legendario) "Solo cae como drop legendario, muy raro: no vale la pena farmearla." else
            "No cae de monstruos comunes ni se vende en tienda: es de una misión, un cofre, un jefe o un evento."
        return PiezaDeLaFicha(id, ranura, EquipoDeBuild.nombreConRanuras(o, id), estado, como, porque, detalles,
            o?.takeIf { cae.isNotEmpty() }?.let { ObjetoBuscable(it.id, it.nombre, if (it.tipo == "Carta") TipoObjeto.CARTA else TipoObjeto.EQUIPO) })
    }

    /** Los tiers por dentro (v1.298 y v1.300): por qué está donde está, sola (y por etapas), en pareja y en grupo, y con otros supuestos. */
    private fun tiersDeLaFicha(d: DatosDelJuego, x: TiersDeBuilds.DeBuild): TiersDeLaFicha {
        val par = x.mejorPareja.builds.firstOrNull { it != x.id }
        val media = x.aporte.values.average()
        val variantes = TiersDeBuilds.tabla?.variantes.orEmpty()
        return TiersDeLaFicha(
            listOf(
                LineaDeTier(x.sola.tier, "Sola: ${horas(x.horas)} hasta el 99" +
                    (if (x.sinMapa > 0) "; en ${x.sinMapa} tramo${if (x.sinMapa == 1) "" else "s"} de niveles no le queda ningún mapa" else "") +
                    "; en el ${(x.aguanta * 100).roundToInt()} % de esos mapas caza segura o con pociones."),
                LineaDeTier(x.pareja.tier, "En pareja: mejor con ${if (par == null) "otra igual" else nombreCorto(d, par, x.id)}, ${horas(x.mejorPareja.horas)} hasta el 99."),
                LineaDeTier(x.grupo.tier, "En grupo: los mejores grupos de 3, 4 y 5 sin otra de su clase suben un ${(abs(media) * 100).roundToInt()} % más " +
                    (if (media >= 0) "rápido" else "lento") + " al sumarla."),
            ),
            TiersDeBuilds.ETAPAS.zip(x.etapas).map { (e, t) -> "${e.first}–${e.second}" to t.tier },
            x.mejores.toSortedMap().map { (n, g) -> "Mejor grupo de $n con ella: ${g.builds.joinToString(" + ") { nombreCorto(d, it, x.id) }} · ${horas(g.horas)}" },
            if (x.variantes.isEmpty() || variantes.size != x.variantes.size) emptyList() else listOf("Sola", "En pareja", "En grupo").mapIndexed { i, que ->
                val (mejor, peor) = x.rango(i)
                val cada = variantes.zip(x.conVariantes(i)).joinToString("; ") { (n, t) -> "$n, ${t.tier}" }.replaceFirstChar { it.uppercase() }
                LineaDeSupuesto("$que: " + (if (x.firme(i)) "firme" else "≈ depende") + (if (mejor == peor) "" else " (de $mejor a $peor)") + ". $cada.", x.firme(i))
            },
            "Medido del 10 al 99, en la mitad de los mapas de su nivel donde mejor le va. SSS desde 90 puntos (100 = la mejor) · SS 75 · S 60 · A 45 · B 30 · C 15 · D, " +
                "menos · F: en algún tramo no le queda ningún mapa (en grupo, los hace más lentos).")
    }
}
