package roidle.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Lo que se está mirando en la Guía de builds (v1.385). */
@Stable
class EstadoGuia {
    /** Cuáles: 0 las hechas para ti · 1 las oficiales del juego. */
    var lista by mutableIntStateOf(TUYAS)
    /** Las hechas para ti, ordenadas por cómo van: 0 sola · 1 en pareja · 2 en grupo · 3 las mejores combinaciones. */
    var orden by mutableIntStateOf(0)
    /** Solo las de esa clase ([RamaDeBuilds.id]); null = todas. */
    var rama by mutableStateOf<String?>(null)
    /** La build abierta; null = las listas. [deLasListas]: se abrió desde ellas («Atrás» vuelve ahí), no desde la ficha o al elegir. */
    var build by mutableStateOf<String?>(null)
    var deLasListas = true
        private set
    /** De la abierta, su parte de después de renacer; null = la que le toca a quien la sigue. */
    var renacida by mutableStateOf<Boolean?>(null)
    /** De la abierta: 0 qué es · 1 sus puntos (atributos y habilidades) · 2 su equipo. */
    var parte by mutableIntStateOf(0)
    /** La fase del equipo que se mira (su nivel de inicio); null = la del nivel de quien la sigue. */
    var fase by mutableStateOf<Int?>(null)
    /** La pieza abierta, para ver cómo se consigue. */
    var pieza by mutableStateOf<String?>(null)

    fun abrir(id: String, deLasListas: Boolean = true) {
        this.deLasListas = deLasListas
        build = id; renacida = null; parte = 0; fase = null; pieza = null
    }
    fun cerrar() { build = null; pieza = null }

    companion object {
        const val TUYAS = 0
        const val OFICIALES = 1
        const val COMBOS = 3
    }
}

private val TIERS = listOf("SSS", "SS", "S", "A", "B", "C", "D", "F")

/** El color de cada origen, igual en toda la app: violeta las hechas para él, oro las oficiales. */
private fun colorDeOrigen(oficial: Boolean, c: EsquemaRo): Color = if (oficial) c.oro else c.lila

/** «Oficial del juego» o «Hecha para ti» (corta: «Oficial»). */
@Composable
fun PildoraDeOrigen(oficial: Boolean, corta: Boolean = false, modifier: Modifier = Modifier) {
    PildoraTexto(if (!oficial) "Hecha para ti" else if (corta) "Oficial" else "Oficial del juego", colorDeOrigen(oficial, ro), modifier, tam = 11f,
        relleno = PaddingValues(horizontal = 8.dp, vertical = 3.dp))
}

/**
 * La Guía de builds (Ajustes › Guía de builds; v1.385, Angel: «también pueda seleccionar la de cada personaje ahí […] y este mejor organizado para saber
 * cuáles son las que tú me hiciste y cuáles las oficiales»): arriba, la build de cada personaje, conectado o no, para cambiarla ahí mismo; debajo, las
 * hechas para él (medidas, con su tier) y las oficiales de la wiki del juego (sin medir, por clase con su trascendida), por separado. Al tocar una se abre
 * entera ([PaginaDeBuild]), con «Usar con…» para quien pueda seguirla.
 */
@Composable
fun GuiaDeBuilds(control: ControlUi, nav: EstadoNav) {
    val guia = control.guia()
    // Por fuera de las dos vistas: al volver de una build, la lista sigue donde estaba.
    val listas = rememberLazyListState()
    if (guia == null) { Box(Modifier.padding(16.dp)) { Vacio("Cargando las builds…") }; return }
    // Con cada aviso del juego se vuelve a leer: mientras diga lo mismo, la misma lista (así no se dibuja todo otra vez).
    val leido = control.quienesSiguenBuild()
    val guardado = remember { arrayOf(leido) }
    if (guardado[0] != leido) guardado[0] = leido
    val quienes = guardado[0]
    val abierta = nav.guia.build
    if (abierta == null) ListasDeBuilds(guia, quienes, nav, listas) else key(abierta) { PaginaDeBuild(abierta, quienes, control, nav) }
}

// ── Las listas ─────────────────────────────────────────────────────────────

@Composable
private fun ListasDeBuilds(guia: GuiaVista, quienes: List<QuienSigueBuild>, nav: EstadoNav, estado: LazyListState) {
    val g = nav.guia
    LazyColumn(Modifier.fillMaxSize(), estado, PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item("quienes") { LaDeCadaUno(quienes, nav) }
        item("cuales") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RotuloDeSeccion("Todas las builds")
                ControlSegmentado(listOf("Hechas para ti", "Oficiales del juego"), g.lista) { g.lista = it }
            }
        }
        if (g.lista == EstadoGuia.TUYAS) tuyas(guia, quienes, nav) else oficiales(guia, quienes, nav)
    }
}

/** La build de cada personaje (v1.385): se cambia ahí mismo, aunque no esté conectado. */
@Composable
private fun LaDeCadaUno(quienes: List<QuienSigueBuild>, nav: EstadoNav) {
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        RotuloDeSeccion("La build de cada personaje")
        if (quienes.isEmpty()) { Vacio("Agrega tus cuentas en Cuentas y grupos y aquí eliges la build de cada una."); return@Column }
        TarjetaLista {
            quienes.forEachIndexed { i, q ->
                if (i > 0) Separador()
                Row(Modifier.fillMaxWidth().heightIn(min = 68.dp).then(if (q.puede) Modifier.filaTocable { nav.elegirBuildDe = q.lugar } else Modifier)
                    .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icono(q.icono, if (q.conectado) c.tintaSuave else c.apagado, 21f)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Texto(listOf(q.nombre, q.detalle).filter { it.isNotBlank() }.joinToString(" · "), letra(12.5f, 600, c.tinta2), lineas = 1)
                        Texto(q.build ?: "Sin build", letra(15f, 600, if (q.build != null) c.tinta else c.ambar), lineas = 2)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (q.build != null) PildoraDeOrigen(q.oficial, corta = true)
                            if (q.nota.isNotBlank()) Texto(q.nota, letra(12f, 500, c.tinta3, alto = 1.3f), lineas = 2)
                        }
                    }
                    if (q.puede) Texto(if (q.build != null) "Cambiar" else "Elegir", letra(13f, 600, c.enlace), lineas = 1)
                }
            }
        }
    }
}

/** Los chips de las clases: solo las de [ramas], y «Todas». */
@Composable
private fun ChipsDeClase(ramas: List<RamaDeBuilds>, elegida: String?, alElegir: (String?) -> Unit) {
    Row(Modifier.sangrado(16.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Chip("Todas", elegida == null, relleno = PaddingValues(horizontal = 14.dp, vertical = 9.dp)) { alElegir(null) }
        ramas.forEach { r -> Chip(r.nombre, elegida == r.id, relleno = PaddingValues(horizontal = 14.dp, vertical = 9.dp)) { alElegir(r.id) } }
    }
}

/** Las hechas para él, de SSS a F por la columna elegida, o las mejores combinaciones entre ellas (v1.298 y v1.300). */
private fun LazyListScope.tuyas(guia: GuiaVista, quienes: List<QuienSigueBuild>, nav: EstadoNav) {
    val g = nav.guia
    item("tuyas") {
        val c = ro
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Texto("Armadas para ti y medidas con el motor de combate del juego: por eso llevan tier, de SSS (la mejor) a F.", letra(13f, 500, c.tinta2, alto = 1.4f))
            ControlSegmentado(listOf("Sola", "En pareja", "En grupo", "Combos"), g.orden, tam = 13f) { g.orden = it }
            Texto(when (g.orden) {
                0 -> "Cazando sola del 10 al 99, en la mitad de los mapas de su nivel donde mejor le va: las horas hasta el 99 frente a la más rápida."
                1 -> "Con la pareja que mejor le va, frente a la mejor pareja de todas, en la mitad de los mapas de su nivel donde mejor les va."
                2 -> "Cuánto más rápido suben los mejores grupos de 3, 4 y 5 al sumarla (sin otra de su clase). F: los hace más lentos."
                else -> "Las mejores parejas y grupos de 3, 4 y 5 entre las hechas para ti: las horas hasta el 99 cazando juntas, en la mitad de los mapas de su nivel " +
                    "donde mejor les va. En violeta, las que llevan la build de uno de tus personajes."
            }, letra(12.5f, 500, c.tinta3, alto = 1.4f))
        }
    }
    if (g.orden == EstadoGuia.COMBOS) {
        if (guia.combos.isEmpty()) item("sinCombos") { Vacio("Las combinaciones no están calculadas.") }
        val siguen = quienes.mapNotNull { it.buildId }.toSet()
        guia.combos.forEach { gr -> item("combos-${gr.titulo}") { TarjetaDeCombos(gr, siguen) } }
        if (guia.notaDeCombos.isNotBlank()) item("notaDeCombos") { Texto(guia.notaDeCombos, letra(12f, 500, ro.tinta3, alto = 1.4f)) }
        return
    }
    item("clasesTuyas") { ChipsDeClase(guia.ramas.filter { r -> guia.tuyas.any { it.rama == r.id } }, g.rama) { g.rama = it } }
    val porTier = guia.tuyas.filter { g.rama == null || it.rama == g.rama }.groupBy { it.tiers?.columna(g.orden) }
    if (porTier.isEmpty()) item("ninguna") { Vacio("No hay ninguna de esa clase.") }
    (TIERS + null).forEach { t ->
        val bs = porTier[t]?.sortedByDescending { it.puntos.getOrElse(g.orden) { -1 } } ?: return@forEach
        item("tier-$t") {
            val c = ro
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (t != null) PildoraTexto(t, colorDeTier(t, c), tam = 13f)
                    Texto(if (t == null) "Sin tier: la app no las arma a cada nivel" else if (bs.size == 1) "1 build" else "${bs.size} builds", letra(12f, 600, c.tinta3), lineas = 1)
                }
                TarjetaLista { bs.forEachIndexed { i, b -> if (i > 0) Separador(); FilaDeBuild(b, quienes, g.orden) { g.abrir(b.id) } } }
            }
        }
    }
    if (guia.tuyas.any { it.tiers?.todosFirmes == false }) item("aprox") {
        Texto("≈: con otros supuestos (el riesgo, el refino) el tier cambia más de uno.", letra(12f, 500, ro.tinta3, alto = 1.4f))
    }
}

/** Las oficiales, por clase con su trascendida («Cruzado y Paladín»), como las da la wiki del juego. */
private fun LazyListScope.oficiales(guia: GuiaVista, quienes: List<QuienSigueBuild>, nav: EstadoNav) {
    val g = nav.guia
    item("oficiales") {
        Texto("Las de la wiki del juego, como las publica: la app las sigue igual que a las otras, pero no las mide, y por eso no llevan tier.",
            letra(13f, 500, ro.tinta2, alto = 1.4f))
    }
    item("clasesOficiales") { ChipsDeClase(guia.ramas.filter { r -> guia.oficiales.any { it.rama == r.id } }, g.rama) { g.rama = it } }
    val grupos = guia.oficiales.filter { g.rama == null || it.rama == g.rama }
    if (grupos.isEmpty()) item("ninguna") { Vacio("No hay ninguna de esa clase.") }
    grupos.forEach { gr ->
        item("oficial-${gr.titulo}") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RotuloDeSeccion(gr.titulo, color = ro.oro)
                TarjetaLista { gr.builds.forEachIndexed { i, b -> if (i > 0) Separador(); FilaDeBuild(b, quienes, null) { g.abrir(b.id) } } }
                if (gr.nota.isNotBlank()) Texto(gr.nota, letra(12f, 500, ro.tinta3, alto = 1.4f), Modifier.padding(horizontal = 4.dp))
            }
        }
    }
}

/** El tier de la columna [i]: 0 sola, 1 en pareja, 2 en grupo. */
private fun TiersVista.columna(i: Int): String = when (i) { 0 -> sola; 1 -> enPareja; else -> enGrupo }

/** Una build en una lista. [columna]: la que ordena las hechas para él (sus puntos van a la derecha). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilaDeBuild(b: BuildDeLista, quienes: List<QuienSigueBuild>, columna: Int?, alTocar: () -> Unit) {
    val c = ro
    val siguen = quienes.filter { it.buildId == b.id }.map { it.nombre }
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).filaTocable(alTocar = alTocar).padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Texto(b.nombre, letra(15f, 600, c.tinta))
            b.tiers?.let { FilaDeTiers(it) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (siguen.isNotEmpty()) PildoraChica((if (siguen.size == 1) "La sigue " else "La siguen ") + siguen.joinToString(", "), c.verde)
                if (b.recomendada) PildoraChica("La recomienda el juego", c.oro)
                if (b.trascendida) PildoraChica(if (b.oficial) "Trascendida" else "Con su parte trascendida", c.azul)
                b.datos.forEach { PildoraChica(it, c.tinta3) }
            }
            if (b.nota.isNotBlank()) Texto(b.nota, letra(12f, 500, c.tinta3, alto = 1.35f))
        }
        if (columna != null) b.puntos.getOrNull(columna)?.takeIf { it > 0 }?.let { Texto("$it", cifra(13f, c.tinta3), lineas = 1) }
        Icono("chevron-right", c.apagado2, 15f, trazo = 2.4f)
    }
}

@Composable
private fun PildoraChica(texto: String, color: Color) = PildoraTexto(texto, color, tam = 11f, relleno = PaddingValues(horizontal = 8.dp, vertical = 3.dp))

@Composable
private fun TarjetaDeCombos(gr: GrupoDeCombos, siguen: Set<String>) {
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RotuloDeSeccion(gr.titulo)
        TarjetaLista {
            gr.combos.forEachIndexed { i, x ->
                if (i > 0) Separador()
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PildoraTexto(x.tier, colorDeTier(x.tier, c), anchoMin = 44.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        // En violeta, las que llevan la build de uno de tus personajes.
                        Texto(x.nombre, letra(14f, 600, if (x.ids.any { it in siguen }) c.enlace else c.tinta, alto = 1.3f))
                        Texto(x.detalle, letra(12f, 500, if (x.firme) c.tinta3 else c.ambar, alto = 1.35f))
                    }
                }
            }
        }
    }
}

// ── Una build ─────────────────────────────────────────────────────────────

private val PARTES = listOf("Qué es", "Puntos", "Equipo")

/** Una build entera: de quién es, para quién sirve («Usar con…»), y en tres partes: qué es, sus puntos (atributos y habilidades) y su equipo por nivel. */
@Composable
private fun PaginaDeBuild(id: String, quienes: List<QuienSigueBuild>, control: ControlUi, nav: EstadoNav) {
    val g = nav.guia
    val siguen = quienes.filter { it.buildId == id }
    // De entrada, la parte que le toca a quien la sigue; si nadie, la que decide la guía (la trascendida, si empieza ahí).
    val renacida = g.renacida ?: siguen.firstOrNull()?.renacido
    val ficha = remember(id, renacida, quienes) { control.fichaDeBuild(id, renacida) }
    if (ficha == null) { LaunchedEffect(Unit) { g.cerrar() }; return }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item("volver") { BotonSecundario("Todas las builds", alto = 40f, icono = "chevron-left") { g.cerrar() } }
        item("cabeza") { CabezaDeBuild(ficha, quienes, control, nav) }
        if (ficha.conRenacimiento) item("renacer") {
            ControlSegmentado(listOf("Antes de renacer", "Trascendida"), if (ficha.renacida) 1 else 0) { g.renacida = it == 1; g.fase = null; g.pieza = null }
        }
        item("partes") { ControlSegmentado(PARTES, g.parte) { g.parte = it } }
        when (g.parte) {
            0 -> queEs(ficha)
            1 -> puntos(ficha)
            else -> equipo(ficha, siguen, nav, control)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CabezaDeBuild(f: FichaDeBuild, quienes: List<QuienSigueBuild>, control: ControlUi, nav: EstadoNav) {
    val c = ro
    Tarjeta(borde = colorDeOrigen(f.oficial, c).al(0.45f), espacio = 10f) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PildoraDeOrigen(f.oficial)
            if (f.recomendada) PildoraChica("La recomienda el juego", c.oro)
            f.datos.forEach { PildoraChica(it, c.tinta3) }
        }
        Texto(f.nombre, cifra(21f, c.tinta, peso = 700, alto = 1.2f))
        Texto(f.camino, letra(12.5f, 500, c.tinta3, alto = 1.35f))
        if (f.resumen.isNotBlank()) Texto(f.resumen, letra(13.5f, 500, c.tinta2, alto = 1.45f))
        val pueden = quienes.filter { it.puedeSeguir(f.clasesDelCamino) }
        if (pueden.isEmpty()) Texto("Ninguno de tus personajes puede seguirla ahora: es de ${f.clases}.", letra(12.5f, 500, c.tinta3, alto = 1.35f))
        pueden.forEach { q ->
            if (q.buildId == f.id) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icono("check", c.verde, 17f, trazo = 2.6f)
                Texto("${q.nombre} la sigue", letra(14f, 600, c.verde), lineas = 1)
            } else BotonPrincipal("Usar con ${q.nombre}", Modifier.fillMaxWidth(), alto = 46f) { nav.aviso.mostrar(control.elegirBuild(q.clave, f.id)) }
        }
    }
}

/** Un bloque con su rótulo y sus renglones. */
@Composable
private fun Bloque(titulo: String, renglones: List<String>, icono: String? = null, color: Color = ro.tinta3) {
    val c = ro
    if (renglones.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RotuloDeSeccion(titulo)
        Tarjeta(relleno = PaddingValues(14.dp), espacio = 9f) {
            renglones.forEach { t ->
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    if (icono != null) Icono(icono, color, 15f, Modifier.padding(top = 2.dp), trazo = 2.4f) else Texto("·", letra(13f, 700, color))
                    Texto(t, letra(13f, 500, c.tinta2, alto = 1.45f), Modifier.weight(1f))
                }
            }
        }
    }
}

private fun LazyListScope.queEs(f: FichaDeBuild) {
    if (f.oficial) item("oficial") {
        Texto("De la wiki del juego, como la publica: la app no la mide y por eso no lleva tier. Lo que dice de configurar el Bot ya lo hace la app.",
            letra(12.5f, 500, ro.tinta3, alto = 1.4f))
    }
    if (f.alRenacer.isNotBlank()) item("alRenacer") {
        Row(Modifier.padding(horizontal = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono("star", ro.azul, 15f, Modifier.padding(top = 2.dp), trazo = 2.2f)
            Texto(f.alRenacer, letra(12.5f, 500, ro.tinta2, alto = 1.4f), Modifier.weight(1f))
        }
    }
    f.tiers?.let { t -> item("tiers") { TarjetaDeTiers(t) } }
    item("aFavor") { Bloque(if (f.oficial) "A favor" else "Por qué funciona", f.aFavor, "check", ro.verde) }
    item("cuidados") { Bloque(if (f.oficial) "En contra" else "Con cuidado", f.cuidados, "triangle-alert", ro.ambar) }
    if (f.tramos.isNotEmpty()) item("tramos") {
        val c = ro
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RotuloDeSeccion("Qué se busca en cada tramo")
            Tarjeta(relleno = PaddingValues(14.dp), espacio = 11f) {
                f.tramos.forEach { (cuando, que) ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Texto(cuando, letra(12.5f, 700, c.tinta))
                        Texto(que, letra(13f, 500, c.tinta2, alto = 1.45f))
                    }
                }
            }
        }
    }
    item("calculos") { Bloque("Cálculos con el motor del juego", f.calculos) }
}

/** Sus tiers por dentro (v1.298): por qué está donde está, sola (y por etapas), en pareja y en grupo; y si dependen de lo que se supone (v1.300). */
@Composable
private fun TarjetaDeTiers(t: TiersDeLaFicha) {
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RotuloDeSeccion("Tiers")
        Tarjeta(relleno = PaddingValues(14.dp), espacio = 10f) {
            t.lineas.forEachIndexed { i, l ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PildoraTexto(l.tier, colorDeTier(l.tier, c), anchoMin = 44.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Texto(l.texto, letra(13f, 500, c.tinta, alto = 1.4f))
                        if (i == 0) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            t.etapas.forEach { (cuando, tier) ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Texto(cuando, letra(11.5f, 500, c.tinta3), lineas = 1)
                                    PildoraTexto(tier, colorDeTier(tier, c), tam = 11f, relleno = PaddingValues(horizontal = 7.dp, vertical = 2.dp))
                                }
                            }
                        }
                    }
                }
            }
            t.mejoresGrupos.forEach { Texto(it, letra(12.5f, 500, c.tinta2, alto = 1.4f)) }
            if (t.supuestos.isNotEmpty()) {
                Texto("Con otros supuestos", letra(12.5f, 700, c.tinta))
                t.supuestos.forEach { Texto(it.texto, letra(12.5f, 500, if (it.firme) c.tinta3 else c.ambar, alto = 1.4f)) }
            }
            Texto(t.nota, letra(12f, 500, c.tinta3, alto = 1.4f))
        }
    }
}

private fun LazyListScope.puntos(f: FichaDeBuild) {
    item("atributos") {
        val c = ro
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RotuloDeSeccion("Atributos al llegar a cada nivel")
            TarjetaLista {
                RenglonDeAtributos("Nv", ATRIBUTOS_DE_LA_FICHA, c.tinta3, c.tinta3)
                f.atributos.forEach { m -> Separador(); RenglonDeAtributos("${m.nivel}", m.valores.map { "$it" }, c.tinta2, c.tinta) }
            }
            if (f.notaDeAtributos.isNotBlank()) Texto(f.notaDeAtributos, letra(12.5f, 500, c.tinta2, alto = 1.45f), Modifier.padding(horizontal = 4.dp))
        }
    }
    item("ordenDeHabilidades") { RotuloDeSeccion("Habilidades, en el orden en que las aprende") }
    f.habilidades.forEachIndexed { n, t ->
        item("tramo-$n") {
            val c = ro
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (t.titulo.isNotBlank()) Texto(t.titulo, letra(13f, 700, c.tinta), Modifier.padding(horizontal = 4.dp))
                TarjetaLista {
                    t.pasos.forEachIndexed { i, p ->
                        if (i > 0) Separador()
                        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Texto("${p.numero}", cifra(13f, c.tinta3), Modifier.width(22.dp), lineas = 1)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Texto(p.nombre, letra(14f, 600, c.tinta))
                                if (p.porque.isNotBlank()) Texto(p.porque, letra(12.5f, 500, c.tinta3, alto = 1.4f))
                            }
                            Texto("Nv ${p.nivel}", cifra(13.5f, c.oro), lineas = 1)
                        }
                    }
                }
            }
        }
    }
    item("notaDePuntos") {
        Texto("La app gasta los puntos en este orden a medida que sube; el servidor decide qué se puede aprender. Los puntos ya usados no se reinician.",
            letra(12f, 500, ro.tinta3, alto = 1.4f))
    }
}

@Composable
private fun RenglonDeAtributos(nivel: String, valores: List<String>, colorNivel: Color, color: Color) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Texto(nivel, cifra(13f, colorNivel), Modifier.width(34.dp), lineas = 1)
        valores.forEach { Texto(it, cifra(13f, color), Modifier.weight(1f), lineas = 1, alinear = TextAlign.End) }
    }
}

private fun LazyListScope.equipo(f: FichaDeBuild, siguen: List<QuienSigueBuild>, nav: EstadoNav, control: ControlUi) {
    val g = nav.guia
    val nivel = siguen.firstNotNullOfOrNull { it.nivel }
    val fase = f.equipo.firstOrNull { it.desde == g.fase } ?: f.equipo.firstOrNull { nivel != null && nivel in it.desde..it.hasta } ?: f.equipo.firstOrNull()
    item("notaDelEquipo") { Texto(f.notaDelEquipo, letra(12.5f, 500, ro.tinta3, alto = 1.4f)) }
    if (fase == null) return
    item("fases") {
        Row(Modifier.sangrado(16.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            f.equipo.forEach { x ->
                Chip("Nv ${x.desde} a ${x.hasta}", x === fase, relleno = PaddingValues(horizontal = 14.dp, vertical = 9.dp)) { g.fase = x.desde; g.pieza = null }
            }
        }
    }
    item("piezas-${fase.desde}") {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RotuloDeSeccion(fase.nombre)
            TarjetaLista {
                fase.piezas.forEachIndexed { i, p ->
                    val clave = "${fase.desde}|$i|${p.id}"
                    if (i > 0) Separador()
                    FilaDePieza(p, g.pieza == clave, control.vista.activa, nav) { g.pieza = if (g.pieza == clave) null else clave }
                }
            }
        }
    }
}

/** Una pieza del equipo de la build: su lugar, su nombre y quién la tiene o cómo se consigue; al tocarla, lo que da y dónde se consigue. */
@Composable
private fun FilaDePieza(p: PiezaDeLaFicha, abierta: Boolean, conectada: Boolean, nav: EstadoNav, alTocar: () -> Unit) {
    val c = ro
    Column(Modifier.fillMaxWidth().filaTocable(alTocar = alTocar).padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Texto(p.ranura, letra(12f, 600, c.tinta3), Modifier.weight(1f), lineas = 1)
            Texto(p.estado, letra(12f, 600, when (p.como) {
                ComoSeConsigue.LA_TIENE -> c.verde
                ComoSeConsigue.TIENDA -> c.oro
                ComoSeConsigue.CAE -> c.enlace
                ComoSeConsigue.OTRA -> c.tinta3
            }), Modifier.widthIn(max = 190.dp), lineas = 1)
        }
        Texto(p.nombre, letra(15f, 600, c.tinta))
        if (p.porque.isNotBlank()) Texto(p.porque, letra(12.5f, 500, c.tinta2, alto = 1.4f))
        if (abierta) {
            p.detalles.forEach { Texto(it, letra(12.5f, 500, c.tinta3, alto = 1.4f)) }
            p.buscar?.let { b ->
                if (conectada) BotonSecundario("Buscar dónde cae", Modifier.padding(top = 5.dp), alto = 40f, icono = "search") {
                    nav.avanzado = null; nav.cuentas = false; nav.buscarObjeto(b)
                } else Texto("Conéctate para buscar el mejor mapa para farmearla.", letra(12.5f, 500, c.tinta3))
            }
        }
    }
}

// ── Elegir ─────────────────────────────────────────────────────────────────

/** La hoja «Elegir build» de [EstadoNav.elegirBuildDe], por encima de todo: se abre desde su ficha y desde la Guía de builds. */
@Composable
fun HojaDeElegirBuild(control: ControlUi, nav: EstadoNav) {
    val lugar = nav.elegirBuildDe
    val quien = if (lugar == null) null else control.quienesSiguenBuild().firstOrNull { it.lugar == lugar }
    // Si en ese lugar ya hay otro (la app cambió de lugar las cuentas al conectar) o ninguno (se quitó), se cierra: no se le elige a quien no es.
    val alAbrir = remember(lugar) { quien?.nombre }
    LaunchedEffect(lugar, quien?.nombre) { if (lugar != null && (quien == null || quien.nombre != alAbrir)) nav.elegirBuildDe = null }
    // La última que se vio, para que no se vacíe mientras se cierra.
    val ultima = remember { arrayOfNulls<QuienSigueBuild>(1) }
    if (quien != null) ultima[0] = quien
    HojaInferior(abierta = quien != null, alCerrar = { nav.elegirBuildDe = null }) {
        (quien ?: ultima[0])?.let { q -> key(q.lugar) { HojaBuilds(q, control, nav) } }
    }
}

/**
 * «Elegir build» de un personaje: las hechas para él y las oficiales, por separado (v1.385), con la que sigue marcada; tocar una la elige y «Ver» la abre
 * en la guía. Con su grupo (v1.296), las hechas para él van ordenadas por cómo van con las builds que siguen las demás, cada una con su tier.
 */
@Composable
private fun HojaBuilds(q: QuienSigueBuild, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val todas = remember(q.clave, q.buildId, q.clase, q.renacido) { control.builds(q.clave) }
    val conSuGrupo = control.buildsConSuGrupo(q.clave)
    val enOrden = conSuGrupo?.opciones.orEmpty()
    // Un Principiante puede ser cualquier cosa: por clase.
    val ramas = remember(todas) { todas.filter { it.id != null }.map { it.rama }.distinct() }
    var rama by remember(q.lugar) { mutableStateOf<String?>(null) }
    val nombres = control.guia()?.ramas.orEmpty()
    val vistas = todas.filter { rama == null || it.rama == rama || it.id == null }
    val tuyas = vistas.filter { it.id != null && !it.oficial }.let { l -> if (enOrden.isEmpty()) l else l.sortedBy { o -> enOrden[o.id]?.orden ?: Int.MAX_VALUE } }
    val oficiales = vistas.filter { it.oficial }
    CuerpoDeHoja {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Texto("BUILD DE ${q.nombre.uppercase()}", rotulo(c.acento))
                Texto("Elegir build", cifra(28f, c.tinta, alto = 1.1f))
                if (q.detalle.isNotBlank()) Texto(q.detalle, letra(13f, 500, c.tinta2))
            }
            BotonIcono("x", color = c.tinta, descripcion = "Cerrar") { nav.elegirBuildDe = null }
        }
        if (!q.conectado) Texto("No está conectado: la empieza a seguir cuando entre.", letra(13f, 500, c.tinta2, alto = 1.4f))
        if (ramas.size > 2) Row(Modifier.sangrado(18.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("Todas", rama == null, relleno = PaddingValues(horizontal = 14.dp, vertical = 9.dp)) { rama = null }
            nombres.filter { it.id in ramas }.forEach { r -> Chip(r.nombre, rama == r.id, relleno = PaddingValues(horizontal = 14.dp, vertical = 9.dp)) { rama = r.id } }
        }
        if (tuyas.isEmpty() && oficiales.isEmpty()) Vacio("No conozco builds de su clase todavía.")
        if (tuyas.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RotuloDeSeccion("Hechas para ti", color = colorDeOrigen(false, c))
            conSuGrupo?.let { g ->
                val texto = when {
                    g.con.isBlank() -> "Cuando las demás de su grupo sigan una build, aquí salen ordenadas por cómo van con ellas."
                    g.calculando -> "Calculando cómo va cada una con ${g.con}…"
                    else -> "Ordenadas por cómo van con ${g.con}, en la mitad de los mapas de su nivel donde mejor les va."
                }
                Texto(texto, letra(13f, 500, c.tinta2, alto = 1.4f))
                if (g.sinContar.isNotEmpty()) Texto("Sin contar a ${g.sinContar.joinToString(", ")}: no sigue build o no está conectada.", letra(12f, 500, c.ambar, alto = 1.35f))
            }
            // v1.300: el «≈» de los tiers que cambian con otros supuestos.
            if (tuyas.any { o -> o.tiers?.todosFirmes == false }) Texto("≈: con otros supuestos (el riesgo, el refino) el tier cambia más de uno.",
                letra(12f, 500, c.tinta3, alto = 1.35f))
            TarjetaLista { tuyas.forEachIndexed { i, o -> if (i > 0) Separador(); FilaParaElegir(q, o, o.id?.let { enOrden[it] }, control, nav) } }
        }
        if (oficiales.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RotuloDeSeccion("Oficiales del juego", color = colorDeOrigen(true, c))
            Texto("De la wiki del juego. La app no las mide: por eso no llevan tier.", letra(12.5f, 500, c.tinta3, alto = 1.35f))
            TarjetaLista { oficiales.forEachIndexed { i, o -> if (i > 0) Separador(); FilaParaElegir(q, o, o.id?.let { enOrden[it] }, control, nav) } }
        }
        todas.firstOrNull { it.id == null }?.let { o -> TarjetaLista { FilaParaElegir(q, o, null, control, nav) } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilaParaElegir(q: QuienSigueBuild, o: OpcionBuild, conSuGrupo: OpcionConSuGrupo?, control: ControlUi, nav: EstadoNav) {
    val c = ro
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).filaTocable { nav.aviso.mostrar(control.elegirBuild(q.clave, o.id)); nav.elegirBuildDe = null }
        .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (o.elegida) Icono("check", c.acento, 17f, trazo = 2.6f)
                Texto(o.nombre, letra(15f, 600, if (o.elegida) c.acento else c.tinta), Modifier.weight(1f, fill = false))
            }
            if (o.detalle.isNotBlank()) Texto(o.detalle, letra(12f, 500, c.tinta3))
            if (o.nota.isNotBlank()) Texto(o.nota, letra(12f, 500, c.tinta3, alto = 1.35f))
            // Sus tiers de la guía (v1.298): sola, en pareja y en grupo.
            o.tiers?.let { FilaDeTiers(it, Modifier.padding(top = 3.dp)) }
            if (o.datos.isNotEmpty()) FlowRow(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                o.datos.forEach { PildoraChica(it, if (it.startsWith("La recomienda")) c.oro else c.tinta3) }
            }
            conSuGrupo?.let { g ->
                Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PildoraTexto(g.tier, colorDeTier(g.tier, c))
                    Texto(g.texto, letra(12f, 600, if (g.orden == 0) c.verde else c.tinta3), Modifier.weight(1f, fill = false))
                }
            }
        }
        o.id?.let { id ->
            Box(Modifier.heightIn(min = 44.dp).widthIn(min = 48.dp).filaTocable { nav.elegirBuildDe = null; nav.verBuild(id) }, contentAlignment = Alignment.Center) {
                Texto("Ver", letra(13f, 600, c.enlace), lineas = 1)
            }
        }
    }
}
