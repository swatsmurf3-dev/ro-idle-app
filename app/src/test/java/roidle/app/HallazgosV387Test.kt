package roidle.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import roidle.app.MandoEntreTelefonos.Alla
import roidle.app.ui.DestinoHallazgo
import roidle.app.ui.FilaDeHallazgos
import roidle.app.ui.HallazgoVista
import roidle.app.ui.RecogidoVista
import roidle.app.ui.TipoHallazgo
import roidle.app.ui.UTILES_A_LA_VISTA
import roidle.app.ui.VistaActividad
import roidle.app.ui.hallazgosEnUnRenglon
import roidle.app.ui.hallazgosPorDia
import roidle.app.ui.ultimaHoraEnPalabras
import roidle.nucleo.Atributos
import roidle.nucleo.CuentaCompartida
import roidle.nucleo.EnMochila
import roidle.nucleo.Hallazgos
import roidle.nucleo.Hallazgos.Hallazgo
import roidle.nucleo.Paso
import roidle.nucleo.Runa
import roidle.nucleo.TusGrupos.OtroTelefono
import java.util.Calendar
import java.util.TimeZone

/**
 * v1.387, con la app de verdad (Angel: «me estoy dando cuenta que en los hallazgos después de un tiempo deja de refrescarse o actualizarse»). La lista llena de lo que
 * les sirve sigue moviéndose, los números de arriba cuentan todo y no solo las filas que se ven, se dice cuánto recogieron en la última hora, y en el teléfono que lleva
 * un grupo en dos salen los de los cuatro. Y ordenados («trata de hacerlo organizado, si no solo se llenará y no se mirará bien»): por día, lo útil primero, lo
 * repetido en una fila y lo de la tienda en un renglón.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w396dp-h1500dp-xhdpi")
class HallazgosV387Test : DosTelefonosEnLaApp() {
    private val BROQUEL = 2103
    private val ahora = System.currentTimeMillis()
    private val zona = TimeZone.getDefault()

    /** Con el reloj de aquí al mediodía: «Hoy» no cambia a media prueba. */
    @Before fun alMediodia() = TimeZone.setDefault(TimeZone.getTimeZone("GMT%+03d:00".format(12 - Calendar.getInstance(TimeZone.getTimeZone("UTC")).get(Calendar.HOUR_OF_DAY))))
    @After fun suHora() = TimeZone.setDefault(zona)

    override fun deCero() {
        super.deCero()
        MandoEntreTelefonos.olvidar(); LosDeAlla.fichas = emptyList(); LosDeAlla.sinLeer = false
        Registro.hallazgos.vaciar(); Registro.hallazgosDeAlla = emptyList(); Registro.recogidos.vaciar(); Registro.mochila = emptyList(); Registro.objetoBuscado = null
    }

    /** Arkan y Bruma cazan en este teléfono, que lleva el grupo. */
    private fun cazan() {
        cuatro()
        Preferencias.guardarReparto(ctx, reparto().conEdicion(1, "Los Pibes", listOf(0, 1), 0, true, true, listOf(0, 1, 2, 3), OtroTelefono.LLEVA, "482913"))
        Registro.activo = true; Registro.paso = Paso.CAZANDO; Registro.nombrePersonaje = "Arkan"; Registro.clase = 7; Registro.mapaActual = "pay_fild01"
        Acompanantes.lista += Acompanante(0).apply { nombre = "Bruma"; paso = Paso.CAZANDO; mapa = "pay_fild01" }
    }

    private var n = 0
    private fun pieza(quien: String, cuando: Long, motivo: String? = null, item: Int = BROQUEL) = Registro.datos.objeto(item)!!.let { o ->
        Hallazgos.de(o, 1, if (Hallazgos.esCarta(o)) emptyList() else listOf(Runa(1, ++n, n % 3)), null, motivo, false, quien, "pay_fild01", cuando)!!
    }
    private fun capturar(act: MainActivity, nombre: String) = act.window.decorView.captureRoboImage("build/capturas/$nombre.png")

    @Test fun `con la lista llena de lo que les sirve, lo que cae sigue saliendo arriba`() {
        cazan()
        repeat(Hallazgos.TOPE) { Registro.hallazgos.anotar(pieza("Arkan", ahora - 60 * 3_600_000L + it * 60_000L, "es de su build")) }
        val (act, nav) = abrir(); val c = act.controlador
        nav.verHallazgos(); esperar()
        val antes = c.vista.hallazgos
        assertEquals("Cuenta todo lo guardado", Hallazgos.TOPE, antes.size); assertTrue("Todos · ${Hallazgos.TOPE}" in textos(act))
        repeat(3) { i ->
            Thread.sleep(3)
            Registro.anotarHallazgo(BROQUEL, 1, listOf(Runa(1, 5000 + i, 0)), "Bruma", "prt_fild08") { _, _ -> null }
            c.refrescarYa(); esperar()
            val primero = c.vista.hallazgos.first()
            assertEquals("Bruma" to DestinoHallazgo.VENDE, primero.quien to primero.destino); assertTrue(primero.hoy)
            assertEquals(i + 1, c.vista.hallazgos.count { it.quien == "Bruma" })
            assertTrue(textos(act).toString(), textos(act).containsAll(listOf("Hoy · ${i + 1}", "Nada que les sirva.", "A la tienda · ${i + 1}")))
        }
        assertEquals(antes.first().clave, c.vista.hallazgos[3].clave)
        sinErrores()
    }

    @Test fun `en el que lleva el grupo salen los de los cuatro, por su hora`() {
        cazan()
        val demo = roidle.app.ui.Demo.personajes().associateBy { it.nombre }
        LosDeAlla.fichas = listOf(demo.getValue("Vesper").copy(clave = "p", ranura = null, lugar = 0, lider = false, ultimaHora = RecogidoVista(310, 1)),
            demo.getValue("Lumen").copy(clave = "a0", ranura = 0, lugar = 1, ultimaHora = RecogidoVista(1_100, 2)))
        MandoEntreTelefonos.ver(Alla.LISTO, false)
        val puesta = pieza("Lumen", ahora - 30_000)
        // Lo de Lumen y Vesper, como lo manda su teléfono; Lumen ya se puso la suya (lo dice su mochila, que llega para cazar juntos).
        fun deAlla(vararg mas: Hallazgo) { Registro.hallazgosDeAlla = mas.toList() + listOf(puesta, pieza("Vesper", ahora - 90_000, "falta en su álbum", 4001)) }
        deAlla()
        ConOtroTelefono.contar(true, listOf(CuentaCompartida("Lumen", CuentaCompartida.Numeros(1, 8, 71, 5000, Atributos(1, 1, 1, 1, 1, 1)),
            mochila = listOf(EnMochila(1, BROQUEL, 4, 1, 0x20L, 0, emptyList(), puesta.runas)))), null, setOf("Arkan", "Bruma"))
        Registro.hallazgos.anotar(pieza("Arkan", ahora - 120_000)); Registro.hallazgos.anotar(pieza("Bruma", ahora - 60_000))
        repeat(40) { Registro.recogidos.anotar("Arkan", 1, ahora) }
        val (act, nav) = abrir(); val c = act.controlador
        val hs = c.vista.hallazgos
        assertEquals(listOf("Lumen", "Bruma", "Vesper", "Arkan"), hs.map { it.quien })
        assertEquals(DestinoHallazgo.PUESTO, hs[0].destino); assertEquals(DestinoHallazgo.LE_SIRVE, hs[2].destino); assertTrue(hs.all { it.nuevo })
        // En Inicio, con de quién es cada uno.
        assertTrue(textos(act).toString(), "HALLAZGOS · 2 NUEVOS" in textos(act)); assertTrue(textos(act).toString(), textos(act).any { it.startsWith("Vesper · ") })
        nav.verHallazgos(); esperar()
        capturar(act, "hallazgos-v387-los-cuatro")
        assertTrue(textos(act).toString(), textos(act).containsAll(listOf("Todos", "Arkan", "Bruma", "Vesper", "Lumen", "Hoy · 4", "Última hora: 1.450 objetos recogidos, 3 para esta lista.")))
        assertTrue("al abrirla se dan por vistos, también los de allá", c.vista.hallazgos.none { it.nuevo })
        // De uno del otro teléfono; su registro se lee en el suyo.
        nav.quienActividad = "Lumen"; esperar()
        assertTrue(textos(act).toString(), textos(act).containsAll(listOf("Todos · 1", "Última hora: 1.100 objetos recogidos, 2 para esta lista.")))
        nav.vistaActividad = VistaActividad.REGISTRO; esperar(); assertFalse(textos(act).toString(), "Lumen" in textos(act)); assertTrue("Bruma" in textos(act))
        // Lo que recoge después llega y sale arriba, sin ver (el reloj del otro teléfono va unos segundos adelante).
        nav.verHallazgos(); esperar(); nav.pestana = roidle.app.ui.Pestana.GRUPO; esperar()
        val nueva = pieza("Vesper", System.currentTimeMillis() + 5_000)
        deAlla(nueva); c.refrescarYa(); esperar()
        assertEquals(listOf("Vesper"), c.vista.hallazgos.filter { it.nuevo }.map { it.quien }); assertEquals("Vesper", c.vista.hallazgos.first().quien)
        nav.verHallazgos(); esperar(); assertTrue(c.vista.hallazgos.none { it.nuevo })
        // Hace rato que su teléfono no contesta: lo que ya había caído se queda, y dice de quién es aunque aquí juegue uno solo.
        MandoEntreTelefonos.ver(Alla.NADA, false); Acompanantes.lista.clear(); c.refrescarYa(); esperar()
        assertEquals(listOf("Arkan"), c.vista.todos.map { it.nombre }); assertEquals(5, c.vista.hallazgos.size)
        assertTrue(textos(act).toString(), textos(act).any { it.startsWith("Lumen · ") && it.endsWith(" · Bosque de Payon") })
        // El grupo ya no va en dos teléfonos.
        Registro.hallazgosDeAlla = emptyList(); c.refrescarYa(); esperar()
        assertEquals(listOf("Bruma", "Arkan"), c.vista.hallazgos.map { it.quien })
        sinErrores()
    }

    /** Cuatro días de las cuatro cuentas: 60 piezas por día para la tienda, algo que guardan y, hoy, lo que les sirve (Arkan, tres veces la misma pieza). */
    private fun cuatroDias() {
        val deTienda = listOf(1101, 2301, 1207, 1601, 2104)
        val hora = 3_600_000L
        for (dia in 3 downTo 0) {
            val fin = ahora - dia * 24 * hora
            repeat(60) { i -> Registro.hallazgos.anotar(pieza(listOf("Arkan", "Bruma")[i % 2], fin - 5 * hora + i * 300_000L, item = deTienda[i % 5])) }
            Registro.hallazgos.anotar(pieza("Bruma", fin - 2 * hora, "la tienda no lo compra", 4006))
            if (dia != 1) Registro.hallazgos.anotar(pieza("Bruma", fin - hora, "falta en su álbum", 4001 + dia))
        }
        repeat(3) { Registro.hallazgos.anotar(pieza("Arkan", ahora - (3 - it) * 600_000L, "es de su build")) }
    }

    @Test fun `ordenados, cada dia en su tarjeta con lo util primero y lo de la tienda en un renglon`() {
        cazan(); cuatroDias()
        Registro.hallazgos.marcarVistos(ahora)
        val (act, nav) = abrir(); val c = act.controlador
        // En Inicio, lo de hoy en un renglón: la pieza que cayó tres veces, una sola vez.
        assertTrue(textos(act).toString(), textos(act).containsAll(listOf("HALLAZGOS DE HOY", "Broquel ×3 (Arkan) · Carta Poring (Bruma) y 61 más.")))
        nav.verHallazgos(); esperar()
        capturar(act, "hallazgos-v387-ordenados")
        fun dice(vararg t: String) = assertTrue("${t.toList() - textos(act).toSet()} en ${textos(act)}", textos(act).containsAll(t.toList()))
        fun calla(vararg t: String) = assertEquals(emptyList<String>(), textos(act).filter { x -> t.any { x.startsWith(it) } })
        val dias = c.vista.hallazgos.map { it.dia }.distinct()
        assertEquals(4, dias.size); assertEquals(listOf("Hoy", "Ayer"), dias.take(2))
        // Hoy, abierto: la pieza que cayó tres veces, en una fila; lo que guarda y lo de la tienda, cerrado.
        dice("Todos · 250", "Hoy · 65", "Broquel ×3", "Ver las 3 veces", "Carta Poring", "Lo guardan · 1", "Carta Lunática", "A la tienda · 60", "Broquel [1] ×12, Varita [3] ×12 y 3 más")
        // Los de antes, en un renglón, con lo que les sirvió.
        dice("Ayer · 61", "Nada que les sirva.", "${dias[2]} · 62", "${dias[3]} · 62", "Carta Pupa", "Carta Drops")
        assertTrue("todo a la vista en un par de pantallas, no 250 filas: ${textos(act).size}", textos(act).size < 60)
        val runas = c.vista.hallazgos.filter { it.nombre == "Broquel" }.map { it.runas.single().texto }
        assertEquals(3, runas.size); dice(runas.first()); calla(runas[1], runas[2])
        // Al tocarla, cada una con su hora y sus runas; lo que guardan, por qué; lo de la tienda, una fila por pieza, con quiénes.
        tocarCon(act, "Ver las 3 veces"); dice("Ver menos", *runas.toTypedArray())
        tocarCon(act, "Lo guardan · 1"); assertTrue(textos(act).toString(), textos(act).any { it.startsWith("Bruma · ") && it.endsWith(" · La tienda no lo compra") })
        tocarCon(act, "A la tienda · 60"); dice("Broquel [1] ×12", "Varita [3] ×12", "Main Gauche [3] ×12", "Espada [3] ×12", "Camisa de Algodón ×12")
        assertEquals(5, textos(act).count { it.startsWith("Arkan, Bruma · ") })
        tocarCon(act, "${dias[2]} · 62"); dice("Carta Pupa", "Falta en su álbum")
        capturar(act, "hallazgos-v387-abiertos")
        // Lo que cae mientras miras no cierra lo que abriste.
        Registro.anotarHallazgo(BROQUEL, 1, listOf(Runa(1, 900, 3)), "Arkan", "pay_fild01") { _, _ -> "es de su build" }; c.refrescarYa(); esperar()
        dice("Broquel ×4", "HP máx. +900", "Ver menos", "Broquel [1] ×12", "Hoy · 66")
        tocarCon(act, "${dias[2]} · 62"); tocarCon(act, "Hoy · 66"); calla("Lo guardan", "Broquel [1]"); dice("Hoy · 66", "Broquel ×4, Carta Poring")
        // De uno, sin decir de quién es cada cosa.
        nav.quienActividad = "Bruma"; esperar(); tocarCon(act, "Hoy · 32"); dice("Lo guarda · 1", "${horaDe(ahora - 3_600_000L)} · Bosque de Payon")
        sinErrores()
    }

    private fun horaDe(t: Long) = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date(t))

    /** Toca la fila o la tarjeta que tiene ese texto entre los suyos. */
    private fun tocarCon(act: MainActivity, que: String) {
        val n = nodos(act).lastOrNull { it.config.contains(SemanticsActions.OnClick) && it.config.getOrNull(SemanticsProperties.Text).orEmpty().any { t -> t.text == que } }
            ?: error("No está «$que»: ${textos(act)}")
        n.config[SemanticsActions.OnClick].action!!.invoke(); esperar(700)
    }

    @Test fun `los utiles que no viste quedan a la vista aunque sean de ayer`() {
        cazan()
        val otras = listOf(2305, 2220, 2505, 2302, 2201, 2203, 1202, 1158, 1602, 1210, 2607, 2608)
        otras.forEachIndexed { i, x -> Registro.hallazgos.anotar(pieza("Arkan", ahora - 26 * 3_600_000L + i * 60_000L, "es de su build", x)) }
        repeat(5) { Registro.hallazgos.anotar(pieza("Bruma", ahora - 25 * 3_600_000L + it * 60_000L)) }
        Registro.hallazgos.anotar(pieza("Bruma", ahora, "es de su build", 2402)); Registro.hallazgos.anotar(pieza("Bruma", ahora))
        repeat(2) { Registro.hallazgos.anotar(pieza("Bruma", ahora, "es de su build", 2402)) }
        val (act, nav) = abrir()
        assertTrue(textos(act).toString(), textos(act).containsAll(listOf("HALLAZGOS · 15 NUEVOS", "Sandalias [1] ×3", "Rosario", "Clip [1]", "Y 10 más sin ver.")))
        capturar(act, "hallazgos-v387-inicio")
        nav.verHallazgos(); esperar()
        capturar(act, "hallazgos-v387-ayer")
        val t = textos(act)
        assertTrue(t.toString(), t.containsAll(listOf("Hoy · 4", "Sandalias [1] ×3", "Ayer · 17", "Rosario", "Ver ${otras.size - UTILES_A_LA_VISTA} más")))
        assertEquals("Hoy y ayer, abiertos", 2, t.count { it.startsWith("A la tienda") }); assertEquals(1 + UTILES_A_LA_VISTA, t.count { it == "Es de su build" })
        tocar(act, "Ver ${otras.size - UTILES_A_LA_VISTA} más"); assertTrue("Ver menos" in textos(act)); assertEquals(1 + otras.size, textos(act).count { it == "Es de su build" })
        // Al volver, ya vistos: ayer, en su renglón.
        nav.pestana = roidle.app.ui.Pestana.GRUPO; esperar(); nav.verHallazgos(); esperar()
        assertEquals(1, textos(act).count { it.startsWith("A la tienda") })
        sinErrores()
    }

    @Test fun `por dia, lo repetido de uno junto y lo util aparte`() {
        fun h(clave: String, dia: String, quien: String, nombre: String, destino: DestinoHallazgo, util: Boolean = destino == DestinoHallazgo.LE_SIRVE, cuantos: Int = 1) =
            HallazgoVista(clave, "10:00", dia, quien, nombre, cuantos, TipoHallazgo.EQUIPO, destino, "", null, destacado = util)
        val dias = hallazgosPorDia(listOf(
            h("1", "Hoy", "Arkan", "Broquel [1]", DestinoHallazgo.VENDE), h("2", "Hoy", "Bruma", "Broquel [1]", DestinoHallazgo.VENDE),
            h("3", "Hoy", "Arkan", "Mandoble [2]", DestinoHallazgo.LE_SIRVE), h("4", "Hoy", "Arkan", "Broquel [1]", DestinoHallazgo.VENDE, cuantos = 2),
            h("5", "Hoy", "Arkan", "Mandoble [2]", DestinoHallazgo.PUESTO, util = true), h("6", "Hoy", "Arkan", "Gorro", DestinoHallazgo.GUARDA),
            h("7", "Hoy", "Bruma", "Gorro", DestinoHallazgo.GUARDA, util = true), h("8", "Hoy", "Bruma", "Manto", DestinoHallazgo.VENDE), h("9", "Hoy", "Bruma", "Jur", DestinoHallazgo.VENDE),
            h("10", "Ayer", "Arkan", "Broquel [1]", DestinoHallazgo.VENDE)))
        fun claves(l: List<FilaDeHallazgos>) = l.map { f -> f.todos.joinToString("+") { it.clave } }
        val hoy = dias[0]
        assertEquals(listOf("Hoy" to 9, "Ayer" to 1), dias.map { it.dia to it.cuantos })
        assertEquals(listOf("3+5", "7"), claves(hoy.utiles)); assertEquals("se muestra la que lleva puesta", "5", hoy.utiles[0].uno.clave)
        assertEquals(listOf("6"), claves(hoy.guardan)); assertEquals("lo de la tienda, de todos", listOf("1+2+4", "8", "9"), claves(hoy.venden))
        assertEquals(listOf("Broquel [1] ×4", "Manto", "Jur"), hoy.venden.map { it.nombre })
        assertEquals("Broquel [1] ×4, Manto y 1 más", hallazgosEnUnRenglon(hoy.venden)); assertEquals("Mandoble [2] ×2, Gorro", hallazgosEnUnRenglon(hoy.utiles))
    }

    @Test fun `lo de la ultima hora, en palabras`() {
        val ps = roidle.app.ui.Demo.personajes()
        fun dice(quien: String?, vararg de: Pair<String, RecogidoVista>) = ultimaHoraEnPalabras(ps.map { p -> p.copy(ultimaHora = de.toMap()[p.nombre]) }, quien)
        assertEquals("", dice(null)); assertEquals("", dice("Bruma", "Arkan" to RecogidoVista(4, 1)))
        assertEquals("Última hora: 412 objetos recogidos, ninguno para esta lista.", dice(null, "Arkan" to RecogidoVista(400, 0), "Bruma" to RecogidoVista(12, 0)))
        assertEquals("Última hora: 1 objeto recogido, 1 para esta lista.", dice("Bruma", "Arkan" to RecogidoVista(400, 0), "Bruma" to RecogidoVista(1, 1)))
    }
}
