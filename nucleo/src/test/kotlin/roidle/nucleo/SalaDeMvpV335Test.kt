package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.335 (Angel: «Quiero que hagas el siguiente paso, que usen las monedas y seleccionen el mvp»): con una Moneda de MVP el personaje va
 * a Prontera, la usa, elige en el menú del juego el MVP de la semana que más fácil le resulta según el motor de combate y pelea en su
 * arena. Nunca con uno al que no hiere, ni sin el nivel que indica el juego (salvo que lo venza hasta con su fuerza del campo), ni otra
 * vez con el que ya le ganó. Si ninguno sirve cancela el menú y la moneda queda. Si muere adentro no paga por revivir.
 */
class SalaDeMvpV335Test {
    private val d = DatosDelJuego.delRecurso()
    private val espada = d.objetos.first { it.equipo?.armaTipo == "1hSword" || it.equipo?.armaTipo == "Sword" }.id
    private fun jefe(pt: String) = d.monstruos.values.first { it.jefe && it.nombrePt == pt }
    private val osiris = jefe("Osíris")
    private val eddga = jefe("Eddga")
    private val abelha = jefe("Abelha-Rainha")
    private val serpente = jefe("Serpente Suprema")
    private val ifrit = jefe("Ifrit")
    private val atroce = jefe("Atroce")

    private fun luchador(nivel: Int, atr: Atributos = Atributos(90, 60, 50, 1, 50, 1), hp: Int = 9000) =
        Luchador.armar(nivel, atr, hp, emptyMap(), listOf(EnMochila(1, espada, 5, 1, 0x02, 7)), d, "knight", sumarEquipo = true)
    private val pocion = Pocion(504, "Poción Blanca", 400, 1200)
    private fun juzgar(nivel: Int, m: MonstruoInfo, yo: Luchador = luchador(nivel), apoyo: Boolean = false) =
        SalaDeMvp.juzgar(yo, nivel, m, d, null, null, 200, pocion, apoyo)

    // ── Reconocer a los MVP por su nombre ──────────────────────────────────────────────────────

    @Test fun `un texto del juego se compara sin colores, acentos ni signos`() {
        assertEquals("osiris nv 78", SalaDeMvp.limpio("^FF0000Osíris^000000 (Nv. 78)"))
        assertEquals("besouro ladrao dourado", SalaDeMvp.limpio("Besouro-Ladrão Dourado"))
    }

    @Test fun `reconoce al MVP que nombra una opcion y no confunde a los de nombre parecido`() {
        assertEquals(osiris.id, SalaDeMvp.jefeDe("^FF0000Osíris^000000 (Nv. 78)", d)?.id)
        assertEquals(jefe("Senhor dos Orcs").id, SalaDeMvp.jefeDe("Senhor dos Orcs", d)?.id)
        assertEquals(jefe("Orc Herói").id, SalaDeMvp.jefeDe("Invocar Orc Herói", d)?.id)
        assertEquals(jefe("Besouro-Ladrão Dourado").id, SalaDeMvp.jefeDe("Besouro-Ladrão Dourado", d)?.id)
        // Con su nombre del juego en español también.
        assertEquals(abelha.id, SalaDeMvp.jefeDe(abelha.nombre, d)?.id)
        // Lo que no nombra a un MVP (un monstruo común, un texto cualquiera), nada.
        assertNull(SalaDeMvp.jefeDe("Poring", d))
        assertNull(SalaDeMvp.jefeDe("Ver quem ainda vai sair", d))
        // Los 37 se reconocen por su propio nombre, sin confundirse entre ellos.
        val jefes = d.monstruos.values.filter { it.jefe }
        assertEquals(37, jefes.size)
        jefes.forEach { j -> assertEquals(j.id, SalaDeMvp.jefeDe(j.nombrePt, d)?.id, j.nombrePt) }
    }

    @Test fun `los MVP de la semana salen de los nombres que manda el catalogo de las plazas`() {
        assertEquals(listOf(osiris.id, eddga.id), SalaDeMvp.deLaSemana(listOf("Osíris", "Algo que no existe", "Eddga", "Osíris"), d).map { it.id })
        assertTrue(SalaDeMvp.deLaSemana(emptyList(), d).isEmpty())
    }

    @Test fun `del menu de la moneda solo son ofertas las opciones que llaman a un MVP`() {
        val o = SalaDeMvp.ofertas(listOf("Osíris", "Eddga - Abre no nível 61.", "Abelha-Rainha (Vento)", "Ver quem ainda vai sair", "Cancelar"), d)
        // El cerrado para su nivel no es una oferta; el número es el lugar en el menú.
        assertEquals(listOf(1 to osiris.id, 3 to abelha.id), o.map { it.numero to it.jefe.id })
        // Dos opciones que nombran al mismo: no se sabe cuál lo llama, ninguna.
        assertTrue(SalaDeMvp.ofertas(listOf("Osíris", "Ver os drops de Osíris"), d).isEmpty())
        // Una compra nunca es una oferta.
        assertTrue(SalaDeMvp.ofertas(listOf("Comprar moeda para Osíris"), d).isEmpty())
        assertTrue(SalaDeMvp.ofertas(listOf("Ver quem ainda vai sair", "Fechar"), d).isEmpty())
    }

    // ── El nivel que indica el juego ───────────────────────────────────────────────────────────

    @Test fun `el nivel indicado es 70 o el que abre el mapa del MVP si es mayor`() {
        // La tabla de la guía «Sala de MVP»: Osíris 70 (su mapa abre en el 47), Tao Gunka 79, Ifrit 91.
        assertEquals(70, SalaDeMvp.nivelIndicado(osiris, d, null))
        assertEquals(47, SalaDeMvp.nivelQueLoAbre(osiris, d, null))
        assertEquals(79, SalaDeMvp.nivelIndicado(jefe("Tao Gunka"), d, null))
        assertEquals(91, SalaDeMvp.nivelIndicado(ifrit, d, null))
        // Atroce vive en dos mapas: cuenta el que abre antes (31).
        assertEquals(31, SalaDeMvp.nivelQueLoAbre(atroce, d, null))
        assertEquals(70, SalaDeMvp.nivelIndicado(atroce, d, null))
    }

    // ── A cuál le gana ─────────────────────────────────────────────────────────────────────────

    @Test fun `sin el nivel que indica el juego no va`() {
        val j = juzgar(45, osiris)
        assertFalse(j.puede)
        // Su mapa abre en el 47: el menú ni lo ofrece.
        assertEquals("el menú de la moneda lo abre en el nivel 47 y tiene 45", j.porque)
        assertEquals("el juego lo indica desde el nivel 70 y tiene 60", juzgar(60, osiris, luchador(60).copy(hit = 300)).porque)
        // El Ifrit, desde el 91 (el nivel que abre su mapa): con 80 el menú ni lo ofrece.
        assertEquals("el menú de la moneda lo abre en el nivel 91 y tiene 80", juzgar(80, ifrit).porque)
        assertEquals("Osiris: no (el juego lo indica desde el nivel 70 y tiene 60)", juzgar(60, osiris, luchador(60).copy(hit = 300)).texto())
    }

    @Test fun `con el nivel indicado va, y dice con que le pega`() {
        val j = juzgar(75, eddga)
        assertTrue(j.puede, j.porque)
        assertTrue(j.porNivel)
        assertTrue(j.dps > 0 && j.segundosCampo.isFinite() && j.dificultad.isFinite())
        assertNull(j.con) // sin habilidades: a golpes
        assertNotNull(j.aguante)
        assertEquals("Eddga: sí", j.texto())
    }

    @Test fun `nunca con uno al que sus ataques no hieren`() {
        // Golpe neutro contra el elemento Fantasma 3: no lo hiere («golpe neutro não fere»).
        val j = juzgar(80, serpente)
        assertFalse(j.puede)
        assertEquals("es de elemento Fantasma y sus ataques no lo hieren", j.porque)
    }

    @Test fun `el apoyo no pelea solo con un MVP`() {
        assertEquals("es de apoyo: no pelea sola con un MVP", juzgar(90, eddga, apoyo = true).porque)
    }

    @Test fun `entre los que puede elige el mas facil, y ninguno si no puede con ninguno`() {
        // A nivel 75, de Osíris (17,9 M de vida en el campo), Atroce (28,7 M), Eddga (9,5 M) y la Serpente Suprema (Fantasma): Eddga, la que
        // menos tardaría en caer y menos le quita mientras tanto.
        val juicios = listOf(osiris, atroce, eddga, serpente).map { juzgar(75, it) }
        val mejor = SalaDeMvp.elegir(juicios)
        assertEquals(eddga.id, mejor?.jefe?.id)
        fun dif(m: MonstruoInfo) = juicios.first { it.jefe.id == m.id }.dificultad
        assertTrue(dif(eddga) < dif(osiris) && dif(osiris) < dif(atroce), "${dif(eddga)} ${dif(osiris)} ${dif(atroce)}")
        // Con 60, ninguno de esos: la moneda se guarda.
        assertNull(SalaDeMvp.elegir(listOf(osiris, atroce, serpente).map { juzgar(60, it) }))
        assertNull(SalaDeMvp.elegir(emptyList()))
    }

    @Test fun `nunca con uno al que casi no le acierta`() {
        // La Abelha-Rainha esquiva mucho (AGI alta): a este Caballero le entra 1 golpe de cada 20, tenga la Sala la vida que tenga.
        val j = juzgar(75, abelha)
        assertFalse(j.puede)
        assertEquals("casi no le acierta (5 % de sus golpes)", j.porque)
        // Con puntería de sobra, sí.
        assertTrue(juzgar(75, abelha, luchador(75).copy(hit = 400)).puede)
    }

    @Test fun `con menos nivel solo va si lo vence hasta con su fuerza del campo`() {
        // Un personaje de nivel 65 normal contra Eddga como está en el campo (9.500.000 de vida): ni cerca de vencerla en 18 min.
        val normal = juzgar(65, eddga)
        assertFalse(normal.puede)
        assertEquals("el juego lo indica desde el nivel 70 y tiene 65", normal.porque)
        // El mismo con un golpe enorme, que casi no recibe daño: la vence hasta como está en el campo, así que va (y lo dice).
        val fuerte = luchador(65, hp = 60_000).copy(atkArma = 60_000, hit = 500, flee = 500, defEquipo = 95)
        val j = juzgar(65, eddga, fuerte)
        assertTrue(j.puede, "${j.porque} · ${j.segundosCampo} s · ${j.aguante}")
        assertFalse(j.porNivel)
        assertTrue(j.segundosCampo <= SalaDeMvp.SEGUNDOS_SEGUROS)
        assertEquals("Eddga: sí (lo vence hasta con su fuerza del campo)", j.texto())
    }

    // ── La semana y la memoria ─────────────────────────────────────────────────────────────────

    @Test fun `los MVP cambian los lunes a las 9 de Brasilia`() {
        // Jueves 24-dic-2026: el próximo cambio es el lunes 28 a las 12:00 UTC.
        val jueves = Instant.parse("2026-12-24T15:00:00Z").toEpochMilli()
        assertEquals(Instant.parse("2026-12-28T12:00:00Z").toEpochMilli(), SalaDeMvp.proximoCambio(jueves))
        // El lunes a las 11:59 UTC todavía no cambió; a las 12:00 ya es otra semana.
        val antes = Instant.parse("2026-12-28T11:59:00Z").toEpochMilli()
        assertEquals(Instant.parse("2026-12-28T12:00:00Z").toEpochMilli(), SalaDeMvp.proximoCambio(antes))
        assertEquals(SalaDeMvp.semana(jueves), SalaDeMvp.semana(antes))
        assertEquals(SalaDeMvp.semana(jueves) + 1, SalaDeMvp.semana(Instant.parse("2026-12-28T12:00:00Z").toEpochMilli()))
    }

    @Test fun `con el MVP que le gano no vuelve a gastar una moneda hasta subir 5 niveles`() {
        val m = SalaDeMvp.Memoria()
        assertTrue(m.vacia)
        m.anotar(osiris.id, SalaDeMvp.Memoria.Paso("MUERTE", 72, 240, 1L))
        m.anotar(eddga.id, SalaDeMvp.Memoria.Paso("TIEMPO", 71, 1800, 2L))
        m.anotar(abelha.id, SalaDeMvp.Memoria.Paso("VENCIO", 70, 300, 3L))
        assertEquals("ya la mató en la Sala con nivel 72; vuelve a intentarlo desde el 77", m.motivo(osiris.id, 74))
        assertNull(m.motivo(osiris.id, 77))
        assertEquals("con nivel 71 no alcanzó a vencerlo en los 30 min; vuelve a intentarlo desde el 76", m.motivo(eddga.id, 75))
        // Al que venció puede volver; y uno con el que nunca peleó, también.
        assertNull(m.motivo(abelha.id, 70))
        assertNull(m.motivo(ifrit.id, 95))
        // Perdió con uno que le resultaba más fácil: con uno igual o más difícil tampoco va, hasta subir 5 niveles; con uno más fácil, sí.
        val n = SalaDeMvp.Memoria()
        n.anotar(eddga.id, SalaDeMvp.Memoria.Paso("MUERTE", 72, 240, 1L, dificultad = 100_000.0, nombre = "Eddga"))
        assertEquals("con nivel 72 perdió en la Sala con Eddga, que le resultaba más fácil; vuelve a intentarlo desde el 77", n.motivo(osiris.id, 74, 250_000.0))
        assertNull(n.motivo(osiris.id, 74, 60_000.0))
        assertNull(n.motivo(osiris.id, 77, 250_000.0))
        assertEquals(n.motivo(osiris.id, 74, 250_000.0), SalaDeMvp.Memoria.leer(n.texto()).motivo(osiris.id, 74, 250_000.0))
        // Se guarda y se lee igual; lo que no se entiende, vacía.
        val otra = SalaDeMvp.Memoria.leer(m.texto())
        assertEquals(m.de(osiris.id), otra.de(osiris.id))
        assertEquals(m.motivo(eddga.id, 75), otra.motivo(eddga.id, 75))
        assertTrue(SalaDeMvp.Memoria.leer("no es json").vacia)
        assertTrue(SalaDeMvp.Memoria.leer(null).vacia)
    }

    @Test fun `las duraciones en palabras`() {
        assertEquals("35 s", SalaDeMvp.duracion(35.4))
        assertEquals("4 min 10 s", SalaDeMvp.duracion(250.0))
        assertEquals("30 min", SalaDeMvp.duracion(1800.0))
        assertEquals("2 h 5 min", SalaDeMvp.duracion(7500.0))
        assertEquals("nunca", SalaDeMvp.duracion(Double.POSITIVE_INFINITY))
    }

    // ── La visita ──────────────────────────────────────────────────────────────────────────────

    private class Manos(var mapa: String = "prt_fild08") : ManosDelMandado {
        override var ahora = 1_000_000L
        override val mapaActual: String get() = mapa
        override val posicion: Pair<Int, Int>? = null
        override val zeny = 5_000_000L
        val bolsa = Mochila()
        val enviados = ArrayList<ByteArray>()
        val lineas = ArrayList<String>()
        val viajes = ArrayList<String>()
        var apagados = 0
        var encendidos = 0
        var vuelta: Pair<String, JSONObject?>? = null
        val guardadas = ArrayList<JSONObject>()
        override fun entidades(): Collection<Entidad> = emptyList()
        override fun mochila(): Mochila = bolsa
        override fun enviar(b: ByteArray) { enviados += b }
        override fun viajar(mapa: String) { viajes += mapa }
        override fun apagarBot() { apagados++ }
        override fun volverACazar(mapa: String, config: JSONObject?) { vuelta = mapa to config }
        override fun linea(t: String) { lineas += t }
        override fun guardarConfig(config: JSONObject) { guardadas += config }
        override fun encenderBot() { encendidos++ }
        fun texto() = lineas.joinToString("\n")
        /** Las opciones de menú contestadas (CZ_CHOOSE_MENU, 184). */
        fun elegidas(): List<Int> = enviados.filter { Lector(it).u16() == 184 }.map { Lector(it, 6).u8() }
        fun usos(): List<Int> = enviados.filter { Lector(it).u16() == 0x0439 }.map { Lector(it, 2).u16() }
        fun confirmaciones(): Int = enviados.count { Lector(it).u16() == Id.CZ_RAGIDLE_CONFIRMAR }
    }

    private val npc = 110_000_123L
    private val adentro = JSONObject().put("cacar", true).put("especiesVetadas", org.json.JSONArray())
    private val alVolver = JSONObject().put("cacar", true).put("especiesVetadas", org.json.JSONArray().put(1038))

    /** Hasta el menú: pausa el bot, viaja a Prontera y usa la moneda. [juicio]: lo que «calcula» de cada MVP. */
    private fun hastaElMenu(m: Manos, juicio: (MonstruoInfo) -> SalaDeMvp.Juicio = { juzgar(75, it) }): MandadoDeMoneda {
        m.bolsa.poner(listOf(EnMochila(7, Praca.MONEDA_DE_MVP, 3, 2, 0, 0)))
        val v = MandadoDeMoneda("prt_fild08@c2", 2000001L, d, juicio, adentro, alVolver)
        v.tic(m, true)
        assertEquals(1, m.apagados)
        assertEquals(2, v.monedasAntes)
        v.tic(m, false)
        assertEquals(listOf("prontera"), m.viajes)
        assertEquals(MandadoDeMoneda.Fase.IR, v.fase)
        m.mapa = "prontera"; v.mapaCambiado(m, "prontera")
        assertEquals(MandadoDeMoneda.Fase.USAR, v.fase)
        // Espera a que cargue el mapa (3 s) y usa la moneda de la mochila: su índice y la cuenta, como el cliente.
        m.ahora += 1_000; v.tic(m, false)
        assertTrue(m.usos().isEmpty())
        m.ahora += 3_000; v.tic(m, false)
        assertEquals(listOf(7), m.usos())
        assertEquals(MandadoDeMoneda.Fase.MENU, v.fase)
        return v
    }

    @Test fun `la visita entera - usa la moneda, elige al mas facil, pelea y vuelve`() {
        val m = Manos()
        val v = hastaElMenu(m)
        v.dialogo(m, npc, "^0000FFMVPs desta semana^000000")
        v.siguiente(m, npc)
        v.menu(m, npc, "Osíris:Atroce:Eddga:Serpente Suprema (Fantasma):Ver quem ainda vai sair:Cancelar")
        // De los que ofrece, Eddga es la más fácil para este personaje: la tercera opción.
        assertEquals(listOf(3), m.elegidas())
        assertEquals(eddga.id, v.elegido?.jefe?.id)
        assertEquals(MandadoDeMoneda.Fase.ENTRAR, v.fase)
        assertEquals(4, v.juicios.size)
        assertTrue("elijo a Eddga («Eddga»)" in m.texto(), m.texto())
        assertTrue("Sala de MVP — menú del juego: «Osíris» / «Atroce»" in m.texto(), m.texto())
        assertTrue("${serpente.nombre}: no (es de elemento Fantasma y sus ataques no lo hieren)" in m.texto(), m.texto())
        // La arena: enciende el bot con la config de adentro (sin monstruos ignorados).
        m.mapa = "sala_mvp01"; v.mapaCambiado(m, "sala_mvp01")
        assertTrue(v.adentro)
        assertEquals(1, m.encendidos)
        assertEquals(listOf(adentro), m.guardadas)
        assertNull(m.vuelta)
        // Pelea 4 min: el bot sigue encendido y la visita no hace nada más.
        repeat(24) { m.ahora += 10_000; v.tic(m, true) }
        assertTrue(v.adentro)
        // Cae uno de los monstruos que el MVP invoca (un Bigfoot): la pelea sigue.
        v.alAbate(m, d.monstruos.values.first { !it.jefe && it.nombrePt == "Pé-Grande" }.id.toLong())
        m.ahora += 70_000; v.tic(m, true)
        assertTrue(v.adentro)
        m.ahora -= 70_000
        // Cae el MVP y el juego lo devuelve solo.
        v.alAbate(m, eddga.id.toLong())
        m.ahora += 5_000; v.tic(m, true)
        m.mapa = "prontera"; v.mapaCambiado(m, "prontera")
        assertTrue(v.terminado)
        assertEquals(MandadoDeMoneda.Resultado.VENCIO, v.resultado)
        assertEquals("prt_fild08@c2" to alVolver, m.vuelta)
        assertTrue("¡derroté a Eddga en 4 min!" in m.texto(), m.texto())
        assertEquals(245, v.segundosAdentro)
        // Nunca contestó una confirmación de pago.
        assertEquals(0, m.confirmaciones())
    }

    @Test fun `si ninguno sirve cancela el menu y la moneda queda`() {
        val m = Manos()
        val v = hastaElMenu(m) { juzgar(60, it) }
        v.menu(m, npc, "Osíris:Atroce:Ver quem ainda vai sair:Cancelar")
        // Elige «Cancelar» (la cuarta), nunca un MVP.
        assertEquals(listOf(4), m.elegidas())
        assertEquals(MandadoDeMoneda.Resultado.SIN_JEFE, v.resultado)
        assertNull(v.elegido)
        assertEquals("prt_fild08@c2", m.vuelta?.first)
        assertTrue("cancelo el menú y la moneda queda en la mochila" in m.texto(), m.texto())
        assertEquals(0, m.encendidos)
    }

    @Test fun `un menu sin MVP para su nivel se cancela, aunque no tenga la opcion de salir`() {
        val m = Manos()
        val v = hastaElMenu(m)
        v.dialogo(m, npc, "O próximo MVP do seu nível chega em 2 semanas.")
        v.menu(m, npc, "Ver quem ainda vai sair:Eddga - Abre no nível 61.")
        // Sin «Cancelar» en el menú: 255, como el cliente al cerrar.
        assertEquals(listOf(255), m.elegidas())
        assertEquals(MandadoDeMoneda.Resultado.SIN_JEFE, v.resultado)
        assertTrue("O próximo MVP do seu nível chega em 2 semanas." in v.detalle.orEmpty(), v.detalle)
    }

    @Test fun `si muere adentro no paga por revivir y la visita termina al salir`() {
        val m = Manos()
        val v = hastaElMenu(m)
        v.menu(m, npc, "Eddga:Cancelar")
        assertEquals(listOf(1), m.elegidas())
        m.mapa = "sala_mvp01"; v.mapaCambiado(m, "sala_mvp01")
        m.ahora += 90_000; v.tic(m, true)
        v.alMorir(m)
        assertTrue("Revivir adentro cuesta 1.000.000 de zeny: no lo pago" in m.texto(), m.texto())
        // Muerto, la visita no intenta nada (la sesión pide volver al punto de guardado, como en cualquier muerte).
        val antes = m.enviados.size
        repeat(3) { m.ahora += 10_000; v.tic(m, false) }
        assertEquals(antes, m.enviados.size)
        assertEquals(0, m.confirmaciones())
        // La pregunta del juego por revivir no se contesta.
        assertNull(v.pregunta(m, "Reviver por 1.000.000 zeny?"))
        // Si el juego no lo saca (ni al pedirlo ni a los 30 min), a los 33 vuelve por su cuenta, y cuenta como derrota.
        val m4 = Manos()
        val v4 = hastaElMenu(m4)
        v4.menu(m4, npc, "Eddga:Cancelar")
        m4.mapa = "sala_mvp01"; v4.mapaCambiado(m4, "sala_mvp01")
        v4.alMorir(m4)
        m4.ahora += SalaDeMvp.LIMITE_MS + 181_000; v4.tic(m4, false)
        assertEquals(MandadoDeMoneda.Resultado.MUERTE, v4.resultado)
        assertEquals("prt_fild08@c2", m4.vuelta?.first)
        m.mapa = "prontera"; v.mapaCambiado(m, "prontera")
        assertEquals(MandadoDeMoneda.Resultado.MUERTE, v.resultado)
        assertEquals("prt_fild08@c2", m.vuelta?.first)
        assertTrue("Eddga me mató a los" in v.detalle.orEmpty(), v.detalle)
    }

    @Test fun `la confirmacion de la invocacion se acepta, una compra nunca`() {
        // Tras elegir, el juego pide confirmar con otro menú: «Sim».
        val m = Manos()
        val v = hastaElMenu(m)
        v.menu(m, npc, "Eddga:Cancelar")
        v.dialogo(m, npc, "Invocar Eddga? A moeda será gasta.")
        v.menu(m, npc, "Sim:Não")
        assertEquals(listOf(1, 1), m.elegidas())
        assertEquals(MandadoDeMoneda.Fase.ENTRAR, v.fase)
        // O con su ventana de confirmación: sí si habla del MVP elegido o de la Sala; de comprar, no se contesta.
        assertEquals(true, v.pregunta(m, "Invocar Eddga na Sala de MVP?"))
        assertNull(v.pregunta(m, "Comprar 10 Moedas de MVP por 50 Cash?"))
        // Ni algo que cueste zeny, aunque nombre al MVP.
        assertNull(v.pregunta(m, "Invocar Eddga por 500.000 zeny?"))
        assertNull(v.pregunta(m, "Trocar de classe?"))

        // Un menú que habla de comprar después de elegir: se cancela y no entra.
        val m2 = Manos()
        val v2 = hastaElMenu(m2)
        v2.menu(m2, npc, "Eddga:Cancelar")
        v2.dialogo(m2, npc, "Você não tem a moeda. Deseja comprar na loja?")
        v2.menu(m2, npc, "Sim:Não")
        assertEquals(listOf(1, 2), m2.elegidas())
        assertEquals(MandadoDeMoneda.Resultado.NO_ENTRO, v2.resultado)
        // Fuera de esa espera (antes de elegir) ninguna pregunta es de la visita.
        val m3 = Manos()
        assertNull(hastaElMenu(m3).pregunta(m3, "Invocar Eddga na Sala de MVP?"))
    }

    @Test fun `si el menu no se abre o el viaje falla, la moneda queda y vuelve a cazar`() {
        val m = Manos()
        val v = hastaElMenu(m)
        repeat(3) { m.ahora += 10_000; v.tic(m, false) }
        assertEquals(MandadoDeMoneda.Resultado.NO_ABRIO, v.resultado)
        assertTrue(m.elegidas().isEmpty())
        assertEquals("prt_fild08@c2", m.vuelta?.first)
        // El viaje lo dejó en otra ciudad.
        val m2 = Manos()
        m2.bolsa.poner(listOf(EnMochila(7, Praca.MONEDA_DE_MVP, 3, 1, 0, 0)))
        val v2 = MandadoDeMoneda("prt_fild08", 2000001L, d, { juzgar(75, it) })
        v2.tic(m2, true); v2.tic(m2, false)
        v2.mapaCambiado(m2, "geffen")
        assertEquals(MandadoDeMoneda.Resultado.NO_ABRIO, v2.resultado)
        assertTrue(m2.usos().isEmpty())
    }

    @Test fun `tras elegir, un mapa que no es la arena no cuenta como adentro`() {
        // Lo devolvió a un mapa de caza conocido (o a una ciudad): no entró.
        val m = Manos()
        val v = hastaElMenu(m)
        v.menu(m, npc, "Eddga:Cancelar")
        v.mapaCambiado(m, "moc_pryd04")
        assertEquals(MandadoDeMoneda.Resultado.NO_ENTRO, v.resultado)
        assertEquals(0, m.encendidos)
        // Con el estado «Sala de MVP» puesto sin cambio de mapa todavía, espera; al cambiar, adentro.
        val m2 = Manos()
        val v2 = hastaElMenu(m2)
        v2.menu(m2, npc, "Eddga:Cancelar")
        v2.estado(m2, true)
        assertEquals(MandadoDeMoneda.Fase.ENTRAR, v2.fase)
        m2.mapa = "1@mvp"; v2.mapaCambiado(m2, "1@mvp")
        assertTrue(v2.adentro)
    }

    @Test fun `a los 30 minutos sin vencerlo termina como tiempo, y un corte no cuenta contra el MVP`() {
        val m = Manos()
        val v = hastaElMenu(m)
        v.menu(m, npc, "Eddga:Cancelar")
        m.mapa = "sala_mvp01"; v.mapaCambiado(m, "sala_mvp01")
        m.ahora += SalaDeMvp.LIMITE_MS - 20_000; v.tic(m, true)
        m.mapa = "prontera"; v.mapaCambiado(m, "prontera")
        assertEquals(MandadoDeMoneda.Resultado.TIEMPO, v.resultado)
        // Un corte de conexión en plena pelea: la sesión retoma la vuelta; el resultado dice que fue un corte.
        val m2 = Manos()
        val v2 = hastaElMenu(m2)
        v2.menu(m2, npc, "Eddga:Cancelar")
        m2.mapa = "sala_mvp01"; v2.mapaCambiado(m2, "sala_mvp01")
        v2.interrumpir()
        assertEquals(MandadoDeMoneda.Resultado.CORTE, v2.resultado)
        assertNull(m2.vuelta)
    }

    @Test fun `el interruptor es de cada personaje y lleva su nombre`() {
        assertTrue(LoQueHaceCadaUno.esDeCadaUno("monedas"))
        assertEquals("Usar las Monedas de MVP", LoQueHaceCadaUno.texto("monedas"))
    }
}
