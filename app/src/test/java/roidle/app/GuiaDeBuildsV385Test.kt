package roidle.app

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer
import roidle.app.ui.Avanzado
import roidle.app.ui.ComoSeConsigue
import roidle.app.ui.EstadoGuia
import roidle.app.ui.EstadoNav
import roidle.app.ui.FichaDeBuild
import roidle.app.ui.LocalQuieto
import roidle.app.ui.RoApp
import roidle.app.ui.RoTheme
import roidle.nucleo.Cuenta
import roidle.nucleo.EnMochila
import roidle.nucleo.Paso
import roidle.nucleo.Personaje
import roidle.nucleo.TiersDeBuilds
import roidle.nucleo.Trascendidas
import roidle.nucleo.TusGrupos
import java.time.Duration

/**
 * La Guía de builds (v1.385; Angel: «también pueda seleccionar la de cada personaje ahí […] y este mejor organizado para saber cuáles son las que tú me hiciste
 * y cuáles las oficiales»): lo que dice con las builds de verdad y la pantalla con la app de verdad, sin conectar y conectada.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w396dp-h3400dp-xhdpi")
class GuiaDeBuildsV385Test {
    private val d get() = Registro.datos
    private val ctx get() = RuntimeEnvironment.getApplication()
    private var abierta: ActivityController<MainActivity>? = null

    private val CUENTAS = listOf("Arkan" to 7, "Kaelion" to 4015, "Vesper" to 24, "Nilo" to 0)

    private fun deCero() {
        Registro.activo = false; Registro.paso = Paso.DETENIDO; Registro.nombrePersonaje = ""; Registro.clase = null; Registro.mochila = emptyList()
        Acompanantes.lista.clear()
        Autopiloto.build = null
        (0 until TusGrupos.CUENTAS).forEach { Credenciales.borrarCuenta(ctx, it) }
        Credenciales.anotarPersonajes(ctx) { roidle.nucleo.PersonajesVistos() }
    }

    @Before fun antes() = deCero()

    @After fun despues() {
        abierta?.let { runCatching { it.pause().stop().destroy() } }
        abierta = null
        shadowOf(Looper.getMainLooper()).idle()
        deCero()
    }

    // ── Lo que dice ─────────────────────────────────────────────────────────

    /** Las hechas para él y las oficiales, cada una una vez y sin mezclarse: las oficiales no llevan tier (no se miden: «son las oficiales»). */
    @Test
    fun lasSuyasYLasOficialesPorSeparado() {
        val g = GuiaParaPantalla.guia(d)
        assertEquals(d.builds.map { it.id }, g.tuyas.map { it.id })
        assertEquals(g.tuyas.size, g.tuyas.distinctBy { it.id }.size)
        assertTrue(g.tuyas.none { it.oficial })
        assertEquals("con sus tiers, las que se miden", TiersDeBuilds.tabla!!.builds.keys, g.tuyas.filter { it.tiers != null && it.puntos.size == 3 }.map { it.id }.toSet())
        val oficiales = g.oficiales.flatMap { it.builds }
        assertEquals(d.oficiales.map { it.id }.toSet(), oficiales.map { it.id }.toSet())
        assertEquals(d.oficiales.size, oficiales.size)
        assertTrue(oficiales.all { it.oficial && it.tiers == null && it.puntos.isEmpty() && it.datos.size == 2 })
        assertTrue("cada grupo, en un chip de clase", g.oficiales.all { gr -> g.ramas.any { it.id == gr.rama } } && g.tuyas.all { b -> g.ramas.any { it.id == b.rama } })
        assertEquals(listOf("Espadachín", "Mago", "Arquero", "Acólito", "Comerciante", "Ladrón", "Superprincipiante", "Pistolero", "Ninja", "Taekwon"), g.ramas.map { it.nombre })
    }

    /** Angel: «si después de la transición hay una más para el caballero que es paladín»: la clase trascendida sale con las suyas, y se dice qué pasa al renacer. */
    @Test
    fun lasOficialesDicenLaTrascendida() {
        val grupos = GuiaParaPantalla.guia(d).oficiales.associateBy { it.titulo }
        val paladin = grupos.getValue("Cruzado y Paladín")
        assertEquals(listOf("Crusader/fe", "Crusader/crux-magnum"), paladin.builds.map { it.id })
        assertEquals("Paladín: al renacer usa estas mismas, con el mismo árbol de habilidades, las mismas armas y más puntos.", paladin.nota)
        // Las dos que la wiki escribió para una trascendida: Francotirador y Asesino Cruzado.
        assertEquals(setOf("Sniper/arco", "Assassin_Cross/duas-adagas"), grupos.values.flatMap { it.builds }.filter { it.trascendida }.map { it.id }.toSet())
        val francotirador = grupos.getValue("Cazador y Francotirador")
        assertTrue(francotirador.nota, francotirador.nota.startsWith("Francotirador: tiene la suya, marcada «Trascendida»"))
        assertEquals("Al renacer sigue con «Francotirador de Arco (DES y AGI)».", francotirador.builds.first { it.id == "Hunter/arco" }.nota)
        assertEquals("Empieza al renacer; hasta entonces sigue «Cazador de Arco (DES y AGI)».", francotirador.builds.first { it.id == "Sniper/arco" }.nota)
        assertEquals("sin renacimiento, sin nota", "", grupos.getValue("Pistolero").nota)
        // Las 13 clases trascendidas del juego tienen su grupo.
        val titulos = grupos.keys.joinToString(" ")
        d.oficiales.mapNotNull { Trascendidas.de(it.camino.last()) }.distinct().forEach { t ->
            val nombre = d.clases.getValue(t).nombreEs
            assertTrue("$nombre en $titulos", " y $nombre" in titulos)
        }
        assertEquals(13, grupos.keys.count { " y " in it })
    }

    private fun partes(f: FichaDeBuild) = listOf(f.nombre, f.camino, f.resumen, f.alRenacer, f.notaDeAtributos, f.notaDelEquipo) + f.datos + f.aFavor + f.cuidados + f.calculos +
        f.tramos.flatMap { listOf(it.first, it.second) } + f.habilidades.flatMap { t -> listOf(t.titulo) + t.pasos.flatMap { listOf(it.nombre, it.porque) } } +
        f.equipo.flatMap { e -> listOf(e.nombre) + e.piezas.flatMap { p -> listOf(p.ranura, p.nombre, p.estado, p.porque) + p.detalles } }

    /** Todas las fichas, antes y después de renacer: con sus atributos hasta el 99, sus habilidades y su equipo, y sin ningún código en lugar de un nombre. */
    @Test
    fun todasLasFichasSeLeen() {
        val raro = Regex("""\b[Oo]bjeto \d|Habilidad \d|\bnull\b|\bNaN\b|\b(AC|SM|KN|CR|PR|MO|WZ|SA|HT|AS|RG|BS|AM|BA|DC|GS|NJ|SL|SG|TK|LK|PA|HP|CH|HW|PF|SN|ASC|ST|WS|CG)_[A-Z]{3,}""")
        for (b in d.todasLasBuilds) for (renacida in listOf(false, true)) {
            val f = GuiaParaPantalla.ficha(d, b.id, renacida)!!
            val quien = "${b.id}${if (renacida) " (renacida)" else ""}"
            assertEquals(quien, b.oficial, f.oficial)
            assertEquals(quien, renacida && b.trascendida != null, f.renacida)
            assertTrue(quien, f.nombre.isNotBlank() && f.resumen.isNotBlank() && f.camino.contains(" › "))
            assertEquals(quien, 99, f.atributos.last().nivel)
            assertTrue(quien, f.atributos.all { it.valores.size == 6 && it.valores.all { v -> v in 1..99 } })
            assertTrue(quien, f.habilidades.sumOf { it.pasos.size } >= 5 && f.habilidades.all { t -> t.pasos.all { it.nivel in 1..10 } })
            assertTrue(quien, f.equipo.size >= 3 && f.equipo.all { it.piezas.isNotEmpty() } && f.equipo.last().hasta == 99)
            assertEquals(quien, f.oficial, f.tiers == null && f.tramos.isNotEmpty() || f.oficial)
            partes(f).firstOrNull { raro.containsMatchIn(it) }?.let { throw AssertionError("$quien: $it") }
            f.equipo.flatMap { it.piezas }.forEach { p ->
                assertTrue("$quien: ${p.nombre}", p.estado.isNotBlank() && p.detalles.isNotEmpty())
                assertEquals("$quien: ${p.nombre}", p.buscar != null, p.detalles.any { it.startsWith("Cae en: ") })
            }
        }
    }

    /** Angel: «¿la segunda daga es la katar?». Son dos builds: en la de dos dagas se dice que va una en cada mano y que no es la katar. */
    @Test
    fun dosDagasNoEsLaKatar() {
        val dos = GuiaParaPantalla.ficha(d, "Assassin_Cross/duas-adagas")!!
        assertTrue(dos.notaDelEquipo, "Son dos dagas, una en cada mano, y la app pone las dos. No es la katar, que es una sola arma y ocupa las dos manos" in dos.notaDelEquipo)
        val medio = dos.equipo.first { it.nombre == "Medio" }.piezas
        assertEquals(listOf("Arma", "Arma de la mano izquierda"), medio.take(2).map { it.ranura })
        val katar = GuiaParaPantalla.ficha(d, "Assassin/katar-critico")!!
        assertFalse(katar.notaDelEquipo, "dagas" in katar.notaDelEquipo)
        assertTrue(katar.equipo.all { e -> e.piezas.none { it.ranura == "Arma de la mano izquierda" } })
    }

    /** v1.388: la del Maestro de Taekwon se queda en su primera clase hasta el nivel de clase 50, y la guía lo dice. A las demás, nada: cambian en cuanto pueden. */
    @Test
    fun elMaestroDeTaekwonEsperaAl50() {
        val tramos = GuiaParaPantalla.ficha(d, "Star_Gladiator/chutes")!!.habilidades
        assertEquals(listOf("De Taekwon (hasta el nivel de clase 50)", "De Maestro de Taekwon"), tramos.map { it.titulo })
        assertEquals("las cuatro patadas con su postura, antes de cambiar", listOf("Velocidad", "Patada Torbellino", "Postura Torbellino", "Patada de Talón", "Postura de Patada de Talón",
            "Patada Remolino", "Postura de Patada Remolino", "Contrapatada", "Postura de Contrapatada", "Kihop", "Descanso Tranquilo"), tramos.first().pasos.map { it.nombre })
        for (b in d.oficiales) if (b.id != "Star_Gladiator/chutes") assertTrue(b.id, GuiaParaPantalla.ficha(d, b.id)!!.habilidades.none { "hasta el nivel de clase" in it.titulo })
    }

    /** Quién tiene cada pieza: quien la lleva puesta, quien la guarda; si nadie, cómo se consigue. Solo cuenta quien puede seguir esa build. */
    @Test
    fun laFichaDiceQuienTieneCadaPieza() {
        fun arma(mochilas: List<GuiaParaPantalla.Mochila>) =
            GuiaParaPantalla.ficha(d, "Crusader/fe", mochilas = mochilas)!!.equipo.first().piezas.first { it.ranura == "Arma" }
        val sola = arma(emptyList())
        assertEquals("Tienda" to ComoSeConsigue.TIENDA, sola.estado to sola.como)
        fun con(quien: String, clase: String, puesta: Boolean) = GuiaParaPantalla.Mochila(quien, clase, listOf(EnMochila(1, sola.id, 5, 1, if (puesta) 2L else 0L, 0)))
        assertEquals("La lleva Kaelion", arma(listOf(con("Kaelion", "Crusader", true))).estado)
        assertEquals("La tiene Kaelion", arma(listOf(con("Kaelion", "Crusader", false))).estado)
        assertEquals("Tienda", arma(listOf(con("Lumen", "Priest", true))).estado)
    }

    /** Las que puede elegir cada uno: las de su clase, primero las hechas para él. Renacido, las de su clase con el nombre de la parte trascendida. */
    @Test
    fun lasQuePuedeElegirCadaUno() {
        fun opciones(clase: Int?, actual: String? = null, sin: Boolean = false) = GuiaParaPantalla.opciones(d, clase, 60, null, emptyMap(), d.build(actual), sin)
        val paladin = opciones(4015, "Crusader/fe")
        assertTrue(paladin.filter { it.id != null }.all { "Crusader" in d.build(it.id)!!.camino })
        assertEquals(listOf("Crusader/fe", "Crusader/crux-magnum"), paladin.filter { it.oficial }.map { it.id })
        assertEquals("primero las hechas para él", paladin.sortedBy { if (it.id == null) 2 else if (it.oficial) 1 else 0 }.map { it.id }, paladin.map { it.id })
        assertEquals("Paladín — Cruz Sagrada y Escudo Reflectante", paladin.first { it.id == "templario-crux" }.nombre)
        assertEquals(listOf("Crusader/fe"), paladin.filter { it.elegida }.map { it.id })
        assertTrue("sin tier las oficiales", paladin.filter { it.oficial }.all { it.tiers == null } && paladin.filter { it.id != null && !it.oficial }.all { it.tiers != null })
        assertEquals("No seguir build", paladin.last().nombre)
        // La del Cazador que al renacer pasa a ser la del Francotirador es la misma: ya renacido sale una vez, la que sigue.
        assertEquals(listOf("Sniper/arco"), opciones(4012).map { it.id }.filter { it == "Sniper/arco" || it == "Hunter/arco" })
        assertEquals(listOf("Hunter/arco"), opciones(4012, "Hunter/arco").map { it.id }.filter { it == "Sniper/arco" || it == "Hunter/arco" })
        assertEquals(listOf("Hunter/arco", "Sniper/arco"), opciones(11).map { it.id }.filter { it == "Sniper/arco" || it == "Hunter/arco" })
        // Quien empieza puede ser cualquiera.
        assertEquals(d.todasLasBuilds.map { it.id }.toSet() + null, opciones(0).map { it.id }.toSet())
        assertEquals(d.todasLasBuilds.size + 1, opciones(null).size)
        // Sin una hecha para él, las oficiales.
        for (clase in listOf(4047, 4049)) assertTrue("$clase", opciones(clase).filter { it.id != null }.let { l -> l.isNotEmpty() && l.all { it.oficial } })
        assertTrue(opciones(7, null, true).last().elegida)
        assertFalse(opciones(7, null, false).last().elegida)
    }

    // ── La pantalla ─────────────────────────────────────────────────────────

    /** Deja correr la pantalla y la acomoda: lo que va en una lista se arma al medirla, y aquí nadie la dibuja. */
    @OptIn(ExperimentalComposeUiApi::class)
    private fun esperar(ms: Long = 1200) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
        abierta?.get()?.window?.decorView?.let { raiz(it) }?.measureAndLayoutForTest()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
    }

    private fun raiz(v: View): ViewRootForTest? = when (v) {
        is ViewRootForTest -> v
        is ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { raiz(v.getChildAt(it)) }
        else -> null
    }

    private fun abrir(): Pair<MainActivity, EstadoNav> {
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val ctl = Robolectric.buildActivity(MainActivity::class.java).create()
        val act = ctl.get()
        val nav = EstadoNav()
        act.setContent { CompositionLocalProvider(LocalQuieto provides true) { RoTheme { RoApp(act.controlador, nav) } } }
        ctl.start().postCreate(null).resume().visible()
        abierta = ctl
        esperar()
        return act to nav
    }

    /** Abre Ajustes › Guía de builds y espera a que se lean los datos (se leen aparte). */
    private fun abrirGuia(act: MainActivity, nav: EstadoNav) {
        nav.avanzado = Avanzado.BUILDS; esperar()
        for (i in 0 until 200) { if (act.controlador.guia() != null) break; Thread.sleep(50); esperar(50) }
        assertNotNull(act.controlador.guia())
        esperar()
    }

    private fun nodos(act: MainActivity, unidos: Boolean = true): List<SemanticsNode> {
        val todos = ArrayList<SemanticsNode>()
        fun recorrer(n: SemanticsNode) { todos += n; n.children.forEach { recorrer(it) } }
        raiz(act.window.decorView)?.semanticsOwner?.let { recorrer(if (unidos) it.rootSemanticsNode else it.unmergedRootSemanticsNode) }
        return todos
    }
    private fun suTexto(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString(" ") { it.text }
    private fun suDescripcion(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString(" ")
    private fun textos(act: MainActivity) = nodos(act, unidos = false).map { suTexto(it) }.filter { it.isNotEmpty() }
    private fun tocar(act: MainActivity, que: String) {
        val n = nodos(act).lastOrNull { it.config.contains(SemanticsActions.OnClick) && (suTexto(it) == que || suDescripcion(it) == que) }
            ?: error("No está «$que»: ${textos(act)}")
        n.config[SemanticsActions.OnClick].action!!.invoke(); esperar(700)
    }
    /** Toca la fila que dice [que] (y más cosas). */
    private fun tocarFila(act: MainActivity, que: String) {
        val n = nodos(act).lastOrNull { it.config.contains(SemanticsActions.OnClick) && que in suTexto(it) } ?: error("No está la fila «$que»: ${textos(act)}")
        n.config[SemanticsActions.OnClick].action!!.invoke(); esperar(700)
    }
    private fun sinErrores() = assertEquals(emptyList<String>(), Registro.bitacora(400).lines().filter { "Pantalla:" in it })

    private fun conCuentas() = CUENTAS.forEachIndexed { i, (nombre, clase) ->
        Credenciales.guardarCuenta(ctx, i, Cuenta("cuenta$i", "x$i", nombre))
        Credenciales.anotarPersonajes(ctx) { it.conLista("cuenta$i", listOf(Personaje(100L + i, 0, nombre, clase, if (clase == 0) 8 else 60 + i, 40, 0, "prontera", 1, 1, 1, 1, 1, 1)), entera = true) }
    }

    /** Sin conectar a nadie: la de cada personaje se elige en la guía, queda guardada para él y desde su ficha se cambia por otra. */
    @Test
    fun seEligeSinConectar() {
        conCuentas()
        Credenciales.guardarCuenta(ctx, 4, Cuenta("nueva_07", "x", ""))
        val (act, nav) = abrir()
        abrirGuia(act, nav)
        var l = textos(act)
        for (t in listOf("Arkan · Caballero · Nv 60", "Kaelion · Paladín · Nv 61", "Vesper · Pistolero · Nv 62", "Nilo · Principiante · Nv 8", "nueva_07")) assertTrue("$t: ${l.take(40)}", t in l)
        assertEquals(5, l.count { it == "Sin build" })
        assertEquals("a quien nunca entró no se le puede elegir: no se sabe quién es", 4, l.count { it == "Elegir" })
        for (t in listOf("Conéctala una vez para poder elegirle build", "Elígesela tú: de ella sale a qué clase va", "La app le elige una cuando entre")) assertTrue("$t: $l", t in l)
        // Kaelion, ya Paladín: las suyas y las oficiales por separado, y se elige una oficial.
        tocarFila(act, "Kaelion · Paladín")
        assertEquals(1, nav.elegirBuildDe)
        l = textos(act)
        assertTrue(l.toString(), "BUILD DE KAELION" in l && "No está conectado: la empieza a seguir cuando entre." in l && "Paladín — Cruz Sagrada y Escudo Reflectante" in l)
        tocarFila(act, "Cruzado de Escudo (Cruz Sagrada)")
        assertNull("se cierra al elegir", nav.elegirBuildDe)
        assertEquals("Crusader/fe", Preferencias.build(ctx, "Kaelion"))
        assertTrue(Preferencias.buildElegidaPorTi(ctx, "Kaelion"))
        l = textos(act)
        assertTrue(l.toString(), "Kaelion va a seguir «Cruzado de Escudo (Cruz Sagrada)» cuando se conecte." in l && "Cruzado de Escudo (Cruz Sagrada)" in l && "La elegiste tú" in l && "Oficial" in l)
        assertNull("las demás siguen igual", Preferencias.build(ctx, "Arkan"))
        // «Ver» en la hoja de elegir la abre en la guía, y desde ahí se usa con quien pueda seguirla.
        tocarFila(act, "Vesper · Pistolero")
        nodos(act).filter { it.config.contains(SemanticsActions.OnClick) && suTexto(it) == "Ver" }.let { ver ->
            val cual = act.controlador.builds("l2").indexOfFirst { it.id == "justiceiro-rifle-crit" }
            ver[cual].config[SemanticsActions.OnClick].action!!.invoke(); esperar(700)
        }
        assertNull(nav.elegirBuildDe)
        assertEquals("justiceiro-rifle-crit", nav.guia.build)
        l = textos(act)
        assertTrue(l.toString(), "Hecha para ti" in l && "Usar con Vesper" in l && "Usar con Nilo" in l && "Usar con Arkan" !in l)
        tocar(act, "Usar con Vesper")
        assertEquals("justiceiro-rifle-crit", Preferencias.build(ctx, "Vesper"))
        assertTrue("Vesper la sigue" in textos(act))
        sinErrores()
    }

    /** Las listas en pantalla: cada una en su lado, una vez, y por clase. «Atrás» vuelve de la build a la lista y de la lista a Ajustes. */
    @Test
    fun lasListasYElBotonDeAtras() {
        conCuentas()
        val (act, nav) = abrir()
        abrirGuia(act, nav)
        val propias = d.builds.map { it.nombre }.toSet()
        val oficiales = d.oficiales.map { it.nombre }.toSet()
        for ((lado, suyas, otras) in listOf(Triple("Hechas para ti", propias, oficiales), Triple("Oficiales del juego", oficiales, propias))) {
            tocar(act, lado)
            val vistas = act.controlador.guia()!!.ramas.flatMap { r -> nav.guia.rama = r.id; esperar(400); textos(act).filter { it in suyas || it in otras } }
            assertEquals(lado, suyas, vistas.toSet())
            assertEquals("$lado: cada una una vez", suyas.size, vistas.size)
            nav.guia.rama = null; esperar(300)
        }
        assertTrue(textos(act).toString(), "CRUZADO Y PALADÍN" in textos(act))
        tocarFila(act, "Cruzado de Gran Cruz (INT y VIT)")
        assertEquals("Crusader/crux-magnum", nav.guia.build)
        assertTrue(textos(act).toString(), "Al renacer (Paladín) la sigue igual: las mismas habilidades y las mismas armas, con más puntos." in textos(act))
        for (parte in listOf("Puntos", "Equipo", "Qué es")) tocar(act, parte)
        act.onBackPressedDispatcher.onBackPressed(); esperar()
        assertNull("a la lista", nav.guia.build)
        assertEquals(Avanzado.BUILDS, nav.avanzado)
        act.onBackPressedDispatcher.onBackPressed(); esperar()
        assertNull("y fuera de la guía", nav.avanzado)
        sinErrores()
    }

    /** Las hechas para él, de SSS a F por la columna elegida, y las mejores combinaciones (v1.298 y v1.300). */
    @Test
    fun porTierYLasCombinaciones() {
        val t = TiersDeBuilds.tabla!!
        val (act, nav) = abrir()
        abrirGuia(act, nav)
        assertTrue("sin cuentas, se dice dónde agregarlas", textos(act).any { it.startsWith("Agrega tus cuentas en Cuentas y grupos") })
        val nombres = d.builds.associate { it.nombre to it.id }
        fun primera() = nombres.getValue(textos(act).first { it in nombres })
        val porTier = setOf("SSS", "SS", "S", "A", "B", "C", "D", "F")
        assertEquals("el primer tier, SSS", "SSS", textos(act).first { it in porTier })
        assertEquals("la primera, la más rápida sola", t.builds.values.maxBy { it.sola.puntos }.id, primera())
        tocar(act, "En pareja")
        assertEquals(t.builds.values.maxOf { it.pareja.puntos }, t.builds.getValue(primera()).pareja.puntos)
        tocar(act, "En grupo")
        assertEquals("la que más suma a los grupos", t.builds.values.maxBy { it.grupo.puntos }.id, primera())
        tocar(act, "Combos")
        val l = textos(act)
        assertTrue(l.toString(), listOf("PAREJAS", "GRUPOS DE 3", "GRUPOS DE 4", "GRUPOS DE 5").all { it in l })
        assertTrue("sin la lista de builds", l.none { it in nombres })
        assertEquals(10 + 3 * 5, l.count { " h hasta el 99 · " in it })
        assertEquals("los que cambian de tier con otros supuestos", t.parejas.take(10).count { !it.firme } + t.grupos.values.sumOf { g -> g.take(5).count { !it.firme } },
            l.count { "≈ depende de los supuestos" in it })
        assertTrue(l.contains(t.parejas.first().grupo.builds.joinToString(" + ") { id -> GuiaParaPantalla.nombreCorto(d.build(id)!!) }))
        // La ficha de una medida: por qué está donde está y con otros supuestos.
        nav.guia.orden = 0; esperar(400)
        val x = t.builds.getValue(primera())
        tocarFila(act, d.build(x.id)!!.nombre)
        val f = textos(act)
        assertTrue(f.toString(), "TIERS" in f && "Con otros supuestos" in f)
        listOf("Sola", "En pareja", "En grupo").forEachIndexed { i, que ->
            val linea = f.single { it.startsWith("$que: firme") || it.startsWith("$que: ≈ depende") }
            assertEquals(linea, x.firme(i), linea.startsWith("$que: firme"))
            t.variantes.forEach { v -> assertTrue("$linea: $v", linea.contains(v, ignoreCase = true)) }
        }
        assertTrue(f.any { it.startsWith("Sola: ") && " h hasta el 99" in it } && f.any { it.startsWith("En pareja: mejor con ") })
        assertTrue(f.any { it.startsWith("En grupo: los mejores grupos de 3, 4 y 5") } && f.any { it.startsWith("Mejor grupo de 5 con ella: ") && "esta" in it })
        assertEquals(EstadoGuia.TUYAS, nav.guia.lista)
        sinErrores()
    }

    /** Conectada: la guía dice la que sigue ahora y al cambiarla la app la sigue enseguida. */
    @Test
    fun conectadaLaSigueEnseguida() {
        Credenciales.guardarCuenta(ctx, 0, Cuenta("cuenta0", "x", "Prueba"))
        Registro.activo = true; Registro.paso = Paso.CAZANDO; Registro.nombrePersonaje = "Prueba"; Registro.clase = 7
        synchronized(Registro) { parametros().putAll(mapOf("Nivel base" to 58L, "Nivel de clase" to 42L, "HP" to 3420L, "HP máximo" to 4100L)) }
        val (act, nav) = abrir()
        abrirGuia(act, nav)
        assertTrue(textos(act).toString(), "Prueba · Caballero · Nv 58" in textos(act))
        tocarFila(act, "Prueba · Caballero")
        assertTrue("está conectada", textos(act).none { it.startsWith("No está conectado") })
        tocarFila(act, "Caballero de Lanza (Perforar)")
        assertEquals("Knight/lanca", Autopiloto.build?.id)
        assertEquals("Knight/lanca", Preferencias.build(ctx, "Prueba"))
        val suya = act.controlador.quienesSiguenBuild().single()
        assertEquals(listOf("Knight/lanca", true, true, "La elegiste tú"), listOf(suya.buildId, suya.oficial, suya.conectado, suya.nota))
        // «No seguir build» también se elige ahí.
        tocarFila(act, "Prueba · Caballero")
        tocarFila(act, "No seguir build")
        assertNull(Autopiloto.build)
        assertEquals("Repartes tú los puntos", act.controlador.quienesSiguenBuild().single().nota)
        sinErrores()
    }

    @Suppress("UNCHECKED_CAST")
    private fun parametros(): MutableMap<String, Long> =
        Registro::class.java.getDeclaredField("parametros").apply { isAccessible = true }.get(null) as MutableMap<String, Long>
}
