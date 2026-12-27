package roidle.nucleo

import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import roidle.nucleo.TusGrupos.OtroTelefono

/**
 * v1.385 (Angel: «poder conectar un grupo en 2 teléfonos diferente, añadiendo el nombre del grupo y su contraseña etc, para poder usar 2 cuentas en uno y
 * otras 2 en otro en un solo grupo»; «el mapa del equipo igual con que 1 teléfono lo calculé estaría bien … los turnos serían en las misiones, el pase,
 * farmeo de equipo y cartas»): dos teléfonos con la app de verdad ([Sesion]) contra un juego de mentira ([JuegoDeGrupos]).
 */
class EntreTelefonosV385Test {
    @Before @After fun limpiar() { CoordinadorDeGrupo.entrada = null; EntreTelefonos.conocidos.clear() }

    private val juego = JuegoDeGrupos()
    /** El que lo lleva: Escudo va delante y Vara cura; el que se une: Arco delante y Llama con él. */
    private val a = juego.telefono("A", OtroTelefono.LLEVA, Triple("Escudo", 60, 7), Triple("Vara", 55, 8))
    private val b = juego.telefono("B", OtroTelefono.SE_UNE, Triple("Arco", 58, 11), Triple("Llama", 57, 9))
    private val cuatro = setOf("Escudo", "Vara", "Arco", "Llama")
    private fun juntos() = juego.grupos.size == 1 && juego.conQuien(a.primera) == cuatro
    private fun enElMismoLugar() = (a.gente + b.gente).filter { it.conectada }.map { it.lugar }.toSet().size == 1
    private val lider get() = juego.grupoDe(a.primera)!!.lider.nombre

    @Test fun `con el nombre y la contrasena las cuatro quedan en un grupo, encienda primero el que encienda`() {
        a.encender(); juego.pasar(20_000); b.encender()
        val tardo = juego.hasta(3 * 60_000) { juntos() && enElMismoLugar() }
        assertNotNull(tardo, a.lineas() + "\n" + b.lineas())
        assertTrue(tardo <= 90_000, "tardó $tardo ms")
        val g = juego.grupos.single()
        assertEquals("Los Pibes", g.nombre); assertEquals("445566", g.senha); assertEquals("Escudo", g.lider.nombre)
        assertEquals(QueLeToca.SEGUIR, b.leToca); assertEquals(QueLeToca.TODO, a.leToca)
        assertEquals("Escudo", b.adentro { b.primera.sesion.liderDelOtroTelefono() })
        assertNull(a.adentro { a.primera.sesion.liderDelOtroTelefono() })
        juego.pasar(2 * 60_000)
        assertEquals(1, g.exp); assertEquals(1, g.itens); assertTrue(g.llama)
        // Las reglas las pone el que lo lleva; el que se une cuenta con las que tiene el juego.
        assertNull(a.primera.sesion.reglasDelOtroTelefono()); assertEquals<Pair<Boolean?, Boolean?>?>(true to true, b.primera.sesion.reglasDelOtroTelefono())
        // El mapa de siempre lo eligió el que lo lleva y los cuatro cazan ahí, en el mismo canal.
        assertEquals(setOf("pay_fild10@c1"), (a.gente + b.gente).map { it.lugar }.toSet())
        assertTrue(juego.expulsiones.isEmpty(), juego.expulsiones.toString())
    }

    @Test fun `el que se une espera al otro sin moverse y, si no llega, arma el grupo para las suyas`() {
        b.encender(); juego.pasar(70_000)
        assertTrue(juego.grupos.isEmpty(), b.lineas()); assertEquals(QueLeToca.ESPERAR, b.leToca)
        assertEquals(0, b.primera.viajes)
        assertTrue("No aparece el grupo «Los Pibes»" in b.nota!!.texto, b.nota!!.texto)
        // El otro enciende a los 2 minutos: el grupo lo crea él y entran las dos.
        juego.pasar(60_000); a.encender()
        assertNotNull(juego.hasta(2 * 60_000) { juntos() && enElMismoLugar() }, a.lineas() + "\n" + b.lineas())
        assertEquals("Escudo", lider)
    }

    @Test fun `el que se une ya habia armado el grupo cuando llega el que lo lleva`() {
        b.encender()
        assertNotNull(juego.hasta(6 * 60_000) { juego.conQuien(b.primera) == setOf("Arco", "Llama") }, b.lineas())
        assertEquals(QueLeToca.TODO, b.leToca)
        juego.pasar(10 * 60_000); a.encender()
        assertNotNull(juego.hasta(3 * 60_000) { juntos() }, a.lineas())
        // Sin nada pendiente de las suyas, se la deja al que lo lleva.
        assertNotNull(juego.hasta(3 * 60_000) { lider == "Escudo" && enElMismoLugar() }, juego.coronas.toString())
        assertEquals(QueLeToca.TODO, a.leToca); assertEquals(QueLeToca.SEGUIR, b.leToca)
    }

    @Test fun `sin nada pendiente la corona vuelve enseguida y nadie se mueve`() {
        a.encender(); b.encender(); juego.pasar(3 * 60_000)
        assertTrue(juntos())
        val viajes = (a.gente + b.gente).associate { it.nombre to it.viajes }
        var conElOtro = 0L
        juego.pasar(4 * 3_600_000L) { if (lider == "Arco") conElOtro += 1000 }
        // La mira a los 5 minutos y después una vez por hora, menos de medio minuto cada vez.
        assertTrue(juego.coronas.count { it == "Escudo→Arco" } in 3..5, juego.coronas.toString())
        assertEquals(juego.coronas.count { it == "Escudo→Arco" }, juego.coronas.count { it == "Arco→Escudo" })
        assertTrue(conElOtro <= 5 * 40_000L, "$conElOtro ms")
        assertEquals(viajes, (a.gente + b.gente).associate { it.nombre to it.viajes }, "nadie viaja por eso")
        assertEquals("Escudo", lider)
    }

    @Test fun `con algo pendiente en los dos van por turnos de una hora`() {
        a.leFalta = { LoSuyo.ALGO to "moc_fild12" }; b.leFalta = { LoSuyo.ALGO to "gef_fild05" }
        a.encender(); b.encender(); juego.pasar(3 * 60_000)
        assertTrue(juntos()); assertEquals("moc_fild12", b.primera.mapa)
        var deA = 0L; var deB = 0L; var separados = 0L
        juego.pasar(6 * 3_600_000L) {
            if (lider in setOf("Arco", "Llama")) deB += 1000 else deA += 1000
            if (!enElMismoLugar()) separados += 1000
        }
        assertTrue(deA in 160 * 60_000L..200 * 60_000L, "A: ${deA / 60_000} min"); assertTrue(deB in 160 * 60_000L..200 * 60_000L, "B: ${deB / 60_000} min")
        // En cada turno los cuatro cazan juntos en lo de ese teléfono.
        assertTrue(separados <= 3 * 60_000L, "separados $separados ms")
        assertEquals(if (lider == "Arco") "gef_fild05" else "moc_fild12", a.primera.mapa)
        assertTrue(juego.expulsiones.isEmpty())
    }

    @Test fun `solo al que se une le falta algo, entre turno y turno se caza el mapa de siempre`() {
        var hecho = 0L
        // Le queda hora y media de lo suyo.
        b.leFalta = { if (hecho < 90 * 60_000L) LoSuyo.ALGO to "gef_fild05" else LoSuyo.NADA to "" }
        a.encender(); b.encender(); juego.pasar(3 * 60_000); assertEquals("pay_fild10", b.primera.mapa)
        juego.pasar(4 * 3_600_000L) { if (lider == "Arco" && a.primera.mapa == "gef_fild05") hecho += 1000 }
        assertTrue(hecho >= 90 * 60_000L, "$hecho")
        // Con lo suyo terminado, todos en el mapa que calcula el que lo lleva.
        assertEquals("Escudo", lider); assertEquals(setOf("pay_fild10@c1"), (a.gente + b.gente).map { it.lugar }.toSet())
        // Con el turno acabado por tiempo y nada pendiente en el que lo lleva, le vuelve a tocar enseguida: no se pasa por el mapa de siempre.
        val antes = juego.coronas.indexOf("Arco→Escudo")
        assertEquals("Escudo→Arco", juego.coronas[antes + 1])
    }

    @Test fun `si se cae el que la tiene los demas siguen, la piden a los 15 minutos y el turno vuelve cuando regresa`() {
        a.encender(); b.encender(); juego.pasar(3 * 60_000); assertTrue(juntos())
        val lugar = b.primera.lugar
        a.apagar()
        juego.pasar(2 * 60_000)
        assertEquals(QueLeToca.SEGUIR, b.leToca, "reconectándose: aquí siguen donde están"); assertEquals(lugar, b.primera.lugar)
        assertTrue("fuera del juego" in b.nota!!.texto, b.nota!!.texto)
        juego.pasar(2 * 60_000)
        assertEquals(QueLeToca.TODO, b.leToca, "si no vuelve, elige el mapa")
        b.mapaNormal = "gef_fild05"
        juego.pasar(60_000); assertEquals(setOf("gef_fild05@c1"), b.gente.map { it.lugar }.toSet())
        assertEquals("Escudo", lider)
        juego.pasar(13 * 60_000); assertEquals("Arco", lider)
        // Vuelve a los 40 minutos: los mismos cuatro, y otra vez lo lleva él.
        juego.pasar(20 * 60_000); a.reiniciar()
        assertNotNull(juego.hasta(3 * 60_000) { juntos() && lider == "Escudo" && enElMismoLugar() }, juego.coronas.toString() + a.lineas())
        juego.pasar(60_000); assertEquals("pay_fild10@c1", b.primera.lugar)
    }

    private fun enlazar() { a.enlazadoCon = b; b.enlazadoCon = a }
    private fun cortar() { a.enlazadoCon = null; b.enlazadoCon = null }

    @Test fun `sincronizados no hay turnos, el que lo lleva va a lo de los dos telefonos`() {
        var hecho = 0L
        b.leFalta = { if (hecho < 90 * 60_000L) LoSuyo.ALGO to "gef_fild05" else LoSuyo.NADA to "" }
        enlazar(); a.encender(); b.encender()
        assertNotNull(juego.hasta(3 * 60_000) { juntos() && enElMismoLugar() }, a.lineas() + "\n" + b.lineas())
        juego.pasar(60_000)
        assertEquals(setOf("gef_fild05@c1"), (a.gente + b.gente).map { it.lugar }.toSet(), "van a lo que le falta a una del otro teléfono")
        assertEquals(QueLeToca.TODO, a.leToca); assertEquals(QueLeToca.SEGUIR, b.leToca)
        assertTrue("sincronizados" in a.nota!!.texto && "sincronizados" in b.nota!!.texto && "Escudo elige el mapa" in b.nota!!.texto, a.nota!!.texto + " / " + b.nota!!.texto)
        juego.pasar(4 * 3_600_000L) { if (a.primera.mapa == "gef_fild05" && enElMismoLugar()) hecho += 1000 }
        assertTrue(hecho >= 90 * 60_000L, "$hecho")
        // Al terminarlo, el mapa de siempre; la corona no se movió nunca.
        assertEquals(setOf("pay_fild10@c1"), (a.gente + b.gente).map { it.lugar }.toSet())
        assertEquals(emptyList(), juego.coronas); assertEquals("Escudo", lider)
    }

    @Test fun `si se enlazan en el turno del otro, la corona vuelve enseguida`() {
        b.leFalta = { LoSuyo.ALGO to "gef_fild05" }
        a.encender(); b.encender(); juego.pasar(3 * 60_000)
        assertNotNull(juego.hasta(15 * 60_000) { lider == "Arco" && b.primera.mapa == "gef_fild05" }, juego.coronas.toString())
        enlazar(); juego.pasar(1_000)
        assertEquals(QueLeToca.DEVOLVER, b.leToca); assertFalse(b.leToca!!.lleva)
        assertTrue("le devuelvo la corona a Escudo" in b.nota!!.texto, b.nota!!.texto)
        val tardo = juego.hasta(2 * 60_000) { lider == "Escudo" }
        assertNotNull(tardo, juego.coronas.toString()); assertTrue(tardo <= 40_000, "tardó $tardo ms")
        val coronas = juego.coronas.size
        juego.pasar(3 * 3_600_000L)
        assertEquals(coronas, juego.coronas.size, juego.coronas.toString())
        assertEquals("gef_fild05", b.primera.mapa)
    }

    @Test fun `si se corta el enlace siguen por turnos, sin apuro`() {
        b.leFalta = { LoSuyo.ALGO to "gef_fild05" }
        enlazar(); a.encender(); b.encender(); juego.pasar(3 * 3_600_000L)
        assertEquals(emptyList(), juego.coronas)
        cortar()
        // No enseguida (el wifi puede volver), pero le toca a los 5 minutos: a las del otro les falta algo.
        juego.pasar(4 * 60_000); assertEquals("Escudo", lider)
        assertNotNull(juego.hasta(3 * 60_000) { lider == "Arco" }, juego.coronas.toString())
        juego.pasar(60_000); assertEquals("gef_fild05", a.primera.mapa)
        assertFalse("sincronizados" in a.nota!!.texto, a.nota!!.texto)
        // Vuelve el wifi.
        enlazar(); assertNotNull(juego.hasta(60_000) { lider == "Escudo" }, juego.coronas.toString())
    }

    @Test fun `sincronizados, si se desconecta quien lo lleva el otro sigue y se lo devuelve cuando vuelve`() {
        enlazar(); a.encender(); b.encender(); juego.pasar(3 * 60_000); assertTrue(juntos())
        // Se cae solo la cuenta que lleva el grupo; su teléfono sigue enlazado.
        a.primera.conectada = false; a.primera.fueraDesde = juego.reloj
        juego.pasar(60_000); assertEquals(QueLeToca.SEGUIR, b.leToca)
        juego.pasar(3 * 60_000); assertEquals(QueLeToca.TODO, b.leToca, "nadie decide allá: elige el mapa")
        juego.pasar(13 * 60_000); assertEquals("Arco", lider); assertEquals(QueLeToca.TODO, b.leToca, "la corona no se le pasa a quien no lleva el grupo")
        assertEquals(emptyList(), juego.coronas)
        a.reiniciar()
        assertNotNull(juego.hasta(2 * 60_000) { lider == "Escudo" }, juego.coronas.toString() + b.lineas())
        assertEquals(listOf("Arco→Escudo"), juego.coronas)
    }

    @Test fun `sin enlace, si solo falta la que lleva el grupo la corona no va a otra que no decide`() {
        a.encender(); b.encender(); juego.pasar(3 * 60_000); assertTrue(juntos())
        a.primera.conectada = false; a.primera.fueraDesde = juego.reloj
        juego.pasar(17 * 60_000); assertEquals("Arco", lider); assertEquals(QueLeToca.TODO, b.leToca)
        // La juegas en otra parte tres horas: lo lleva este, y con Vara (que no elige mapas) se prueba como mucho una vez por hora.
        var sinNadie = 0L
        b.mapaNormal = "gef_fild05"
        juego.pasar(3 * 3_600_000L) { if (lider == "Vara") sinNadie += 1000 }
        assertTrue(sinNadie <= 6 * 60_000L, "$sinNadie ms sin que nadie elija: ${juego.coronas}")
        assertEquals("gef_fild05", b.primera.mapa)
        a.reiniciar()
        assertNotNull(juego.hasta(3 * 60_000) { lider == "Escudo" && enElMismoLugar() }, juego.coronas.toString())
    }

    @Test fun `sincronizados, si se cae el que se une el que lo lleva sigue igual`() {
        enlazar(); a.encender(); b.encender(); juego.pasar(3 * 60_000)
        b.apagar(); juego.pasar(20 * 60_000)
        assertEquals("Escudo", lider); assertEquals(QueLeToca.TODO, a.leToca)
        assertTrue("fuera del juego" in a.nota!!.texto, a.nota!!.texto)
        b.reiniciar(); assertNotNull(juego.hasta(2 * 60_000) { juntos() && enElMismoLugar() })
        assertEquals(emptyList(), juego.coronas)
    }

    @Test fun `un corte corto no cambia nada`() {
        a.encender(); b.encender(); juego.pasar(3 * 60_000)
        val viajes = b.gente.sumOf { it.viajes }
        a.apagar(); juego.pasar(90_000); a.reiniciar(); juego.pasar(2 * 60_000)
        assertTrue(juntos()); assertEquals("Escudo", lider); assertEquals(viajes, b.gente.sumOf { it.viajes }); assertTrue(enElMismoLugar())
    }

    @Test fun `se cae el que se une y el que lo lleva sigue igual`() {
        a.encender(); b.encender(); juego.pasar(3 * 60_000)
        b.apagar(); juego.pasar(30 * 60_000)
        assertEquals("Escudo", lider); assertEquals(QueLeToca.TODO, a.leToca)
        assertTrue("fuera del juego" in a.nota!!.texto, a.nota!!.texto)
        assertTrue(juego.expulsiones.isEmpty(), "a los del otro teléfono no se les saca")
        b.reiniciar(); assertNotNull(juego.hasta(2 * 60_000) { enElMismoLugar() })
        assertTrue(juntos())
    }

    @Test fun `con otra contrasena no entra, lo dice y no insiste hasta que el juego lo frene`() {
        b.contrasena = "111111"
        a.encender(); b.encender(); juego.pasar(20 * 60_000)
        assertFalse(juntos())
        val n = b.nota!!
        assertTrue(n.problema && "no es la contraseña" in n.texto, n.texto)
        // Pocas pruebas, lejos de las que hacen que el juego la frene; y sin dejar el suyo a cada rato para volver a probar.
        val pedidos = b.primera.red.enviados.count { (_, p) -> Lector(p).u16() == GrupoPaquetes.CZ_RAGIDLE_LFG_ACAO && "\"entrar\"" in String(p, 4, p.size - 4) }
        assertTrue(pedidos in 1..3, "$pedidos"); assertEquals(setOf("Arco", "Llama"), juego.conQuien(b.primera))
        // La corriges y entran.
        b.contrasena = "445566"; b.configurar()
        // (Mientras tanto las suyas armaron el suyo: se pasan al del otro.)
        assertNotNull(juego.hasta(6 * 60_000) { juntos() && enElMismoLugar() }, b.lineas())
    }

    @Test fun `los dos lo crean a la vez y terminan en uno`() {
        // Al segundo no le sale en la lista el del primero: cada teléfono arma el suyo.
        juego.noVe = { p, g -> p.telefono === b && g.nombre == "Los Pibes" }
        a.encender(); juego.pasar(2 * 60_000)
        b.encender(); assertNotNull(juego.hasta(6 * 60_000) { juego.grupos.size == 2 }, b.lineas())
        assertEquals("Los Pibes 2", juego.grupoDe(b.primera)!!.nombre)
        juego.noVe = { _, _ -> false }
        assertNotNull(juego.hasta(10 * 60_000) { juntos() && enElMismoLugar() }, a.lineas() + "\n" + b.lineas())
        assertEquals("Escudo", lider)
    }

    @Test fun `el grupo de otra gente con el mismo nombre no se toca`() {
        val otros = juego.telefono("C", OtroTelefono.LLEVA, Triple("Ajeno", 60, 7)); otros.contrasena = "999999"
        otros.encender(); juego.pasar(60_000)
        a.encender(); b.encender()
        assertNotNull(juego.hasta(10 * 60_000) { juego.conQuien(a.primera) == cuatro && enElMismoLugar() }, a.lineas() + "\n" + b.lineas())
        assertEquals("Los Pibes 2", juego.grupoDe(a.primera)!!.nombre)
        assertEquals(setOf("Ajeno"), juego.conQuien(otros.primera))
    }

    @Test fun `con la lista del juego cortada lo encuentra con los filtros`() {
        juego.ajenosDelante = 400
        a.encender(); juego.pasar(60_000); b.encender()
        assertNotNull(juego.hasta(3 * 60_000) { juntos() }, b.lineas())
    }

    @Test fun `en los dos elegiste que lo lleve el otro, igual cazan juntos y lo dice`() {
        val c = juego.telefono("C", OtroTelefono.SE_UNE, Triple("Uno", 60, 7), Triple("Dos", 60, 8)); val d = juego.telefono("D", OtroTelefono.SE_UNE, Triple("Tres", 60, 11))
        c.encender(); juego.pasar(30_000); d.encender()
        assertNotNull(juego.hasta(8 * 60_000) { juego.conQuien(c.primera).size == 3 }, c.lineas())
        juego.pasar(10 * 60_000)
        val antes = juego.coronas.size
        juego.pasar(2 * 3_600_000L)
        assertTrue(juego.coronas.size - antes <= 8, "no se la pasan sin parar: ${juego.coronas}")
        assertEquals("pay_fild10", d.primera.mapa, "alguno calcula el mapa de siempre")
        assertTrue(listOf(c, d).any { it.nota?.problema == true }, "${c.nota?.texto} / ${d.nota?.texto}")
    }

    @Test fun `en los dos elegiste que lo lleve este, tambien terminan juntos`() {
        val c = juego.telefono("C", OtroTelefono.LLEVA, Triple("Uno", 60, 7), Triple("Dos", 60, 8)); val d = juego.telefono("D", OtroTelefono.LLEVA, Triple("Tres", 60, 11), Triple("Cuatro", 60, 9))
        c.encender(); d.encender()
        assertNotNull(juego.hasta(20 * 60_000) { juego.grupos.size == 1 && juego.conQuien(c.primera).size == 4 }, juego.grupos.map { it.nombre }.toString() + c.lineas() + d.lineas())
    }

    @Test fun `la que no entra por su nivel lo dice y las otras cazan juntas`() {
        val baja = juego.telefono("C", OtroTelefono.SE_UNE, Triple("Peque", 20, 0), Triple("Dora", 58, 8))
        a.encender(); baja.encender()
        assertNotNull(juego.hasta(5 * 60_000) { "Dora" in juego.conQuien(a.primera) }, baja.lineas())
        assertFalse("Peque" in juego.conQuien(a.primera))
        juego.pasar(60_000)
        assertTrue(baja.adentro { baja.primera.sesion.fueraDelGrupoPorNivel() })
        assertTrue("acepta del nivel 45 al 70: Peque no entra" in baja.nota!!.texto, baja.nota!!.texto)
    }

    @Test fun `al quitarlo en el que se une, sus cuentas salen y arman el suyo, y las del otro siguen juntas`() {
        a.encender(); b.encender()
        assertNotNull(juego.hasta(3 * 60_000) { juntos() && enElMismoLugar() })
        juego.pasar(60_000)
        // (El nombre era del grupo del otro teléfono: [TusGrupos.Reparto.conEdicion] lo deja en blanco.)
        b.otro = OtroTelefono.NO; b.elGrupo = ""; b.configurar()
        assertNull(b.leToca)
        assertNotNull(juego.hasta(5 * 60_000) { juego.grupos.size == 2 && juego.conQuien(b.primera) == setOf("Arco", "Llama") }, b.lineas())
        assertEquals(setOf("Escudo", "Vara"), juego.conQuien(a.primera))
        juego.pasar(30 * 60_000)
        assertEquals(setOf("Escudo", "Vara"), juego.conQuien(a.primera)); assertEquals(QueLeToca.TODO, a.leToca)
        assertEquals(setOf("Arco", "Llama"), juego.conQuien(b.primera))
        // Y al volver a ponerlo, otra vez las cuatro.
        b.otro = OtroTelefono.SE_UNE; b.elGrupo = "Los Pibes"; b.configurar()
        assertNotNull(juego.hasta(5 * 60_000) { juntos() && enElMismoLugar() }, a.lineas() + "\n" + b.lineas())
    }

    /** Las cuatro en el teléfono A sin el otro, y dos pasan al B: la app de A las saca por desconectadas, y el juego no las deja volver con la contraseña. */
    private fun pasarDosAlOtro() {
        a.encender(); b.encender()
        assertNotNull(juego.hasta(3 * 60_000) { juntos() && enElMismoLugar() })
        juego.pasar(60_000); b.apagar(); juego.pasar(60_000)
        a.otro = OtroTelefono.NO; a.configurar(); juego.pasar(2 * 60_000)
        assertEquals(setOf("Arco", "Llama"), juego.expulsiones.toSet()); assertEquals(setOf("Escudo", "Vara"), juego.conQuien(a.primera))
        a.otro = OtroTelefono.LLEVA; a.configurar(); juego.pasar(5 * 60_000)
    }

    @Test fun `las cuentas que la app saco del grupo antes de pasarlas al otro telefono vuelven invitadas`() {
        pasarDosAlOtro()
        b.reiniciar()
        val tardo = juego.hasta(20 * 60_000) { juntos() && enElMismoLugar() }
        assertNotNull(tardo, a.lineas() + "\n" + b.lineas()); assertTrue(tardo <= 3 * 60_000, "tardó $tardo ms")
        assertTrue("Grupo: me invitan a «Los Pibes»; acepto (es tu grupo)." in b.lineas(), b.lineas())
        assertEquals("Escudo", lider); assertEquals(2, juego.expulsiones.size)
        // Mientras el otro teléfono estaba apagado las invitó cada 2 minutos, y lo dijo una vez por cada una.
        assertEquals(1, a.lineas().lines().count { it == "Grupo: invito a Arco." }, a.lineas())
    }

    @Test fun `a la que saco otro del grupo se lo dice, y las de aqui no quedan sueltas`() {
        a.olvidadizo = true
        pasarDosAlOtro()
        b.reiniciar(); juego.pasar(5 * 60_000)
        assertTrue(juego.conQuien(b.primera).isEmpty())
        assertTrue("había sacado a Arco" in b.nota!!.texto && "otro nombre" in b.nota!!.texto && b.nota!!.problema, b.nota!!.texto)
        // A los 10 minutos arman el suyo, para compartir la EXP.
        assertNotNull(juego.hasta(8 * 60_000) { juego.conQuien(b.primera) == setOf("Arco", "Llama") }, b.lineas())
        // Con otro nombre en los dos teléfonos es otro grupo, y ahí entran.
        listOf(a, b).forEach { it.elGrupo = "Los Pibes de Angel"; it.configurar() }
        assertNotNull(juego.hasta(10 * 60_000) { juntos() && enElMismoLugar() }, a.lineas() + "\n" + b.lineas())
        assertEquals("Los Pibes de Angel", juego.grupos.single().nombre)
    }

    @Test fun `si ninguna de aqui entra por su nivel, cazan juntas en el suyo`() {
        val alta = juego.telefono("C", OtroTelefono.SE_UNE, Triple("Alba", 90, 7), Triple("Brisa", 88, 8))
        a.encender(); alta.encender()
        assertNotNull(juego.hasta(6 * 60_000) { juego.conQuien(alta.primera) == setOf("Alba", "Brisa") }, alta.lineas())
        juego.pasar(30 * 60_000)
        assertEquals(setOf("Alba", "Brisa"), juego.conQuien(alta.primera)); assertEquals(setOf("Escudo", "Vara"), juego.conQuien(a.primera))
        assertEquals(QueLeToca.TODO, alta.leToca)
    }

    @Test fun `la contrasena nunca sale en el registro ni en el texto de la config`() {
        a.encender(); b.encender(); juego.pasar(10 * 60_000)
        for (t in listOf(a, b)) {
            assertFalse("445566" in t.lineas(), t.lineas())
            assertFalse("445566" in t.primera.sesion.configDeGrupo.toString())
            assertFalse("445566" in (t.nota?.texto ?: ""))
        }
        val r = TusGrupos.Reparto().conGrupo(TusGrupos.Grupo(1, "Los Pibes", otroTelefono = OtroTelefono.LLEVA, contrasena = "445566"))
        assertFalse("445566" in r.toString(), r.toString())
    }
}
