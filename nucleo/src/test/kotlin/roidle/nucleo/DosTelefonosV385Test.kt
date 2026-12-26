package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import roidle.nucleo.TusGrupos.Grupo
import roidle.nucleo.TusGrupos.OtroTelefono
import roidle.nucleo.TusGrupos.Reparto

/**
 * v1.385: lo que se guarda del grupo en dos teléfonos (quién lo lleva, el nombre y la contraseña), lo que contesta el juego al entrar y cómo cuenta cada
 * teléfono a las cuentas del otro ([DelOtroTelefono]; Angel: «Y que se ayuden entre ellos? Cómo si fueran las 4 cuentas en un teléfono?»).
 */
class DosTelefonosV385Test {
    private val d = DatosDelJuego.delRecurso()
    private val A = TusGrupos.APAGADA
    private val S = TusGrupos.SOLA
    private val cuatro = listOf(0, 1, 2, 3)

    // ── Lo que se guarda ─────────────────────────────────────────────────────────────

    @Test fun `se guarda y se lee, y lo que ya estaba guardado sigue igual`() {
        val r = Reparto(listOf(1, 1, A, A, A, A)).conEdicion(1, " Los   Pibes ", listOf(0, 1), 0, true, true, cuatro, OtroTelefono.LLEVA, " 445566 ")
        val g = r.grupo(1)
        assertEquals(OtroTelefono.LLEVA, g.otroTelefono); assertEquals("445566", g.contrasena); assertTrue(g.enDosTelefonos); assertFalse(g.loLlevaElOtro)
        assertEquals(r, TusGrupos.leer(TusGrupos.aJson(r).toString()))
        // Lo guardado por una versión anterior no trae nada de esto: el grupo es el de siempre. Y el de siempre no guarda nada nuevo.
        val viejo = Reparto(listOf(1, 1, A, A, A, A), listOf(Grupo(1, "Los Pibes")))
        val texto = TusGrupos.aJson(viejo).toString()
        assertFalse("otro" in texto || "contrasena" in texto, texto)
        assertEquals(OtroTelefono.NO, TusGrupos.leer(texto)!!.grupo(1).otroTelefono)
        // Editarlo sin decir nada del otro teléfono lo deja como estaba.
        assertEquals(OtroTelefono.LLEVA, r.conEdicion(1, "Los Pibes", listOf(0, 1), 1, true, false, cuatro).grupo(1).otroTelefono)
        assertEquals("445566", r.conEdicion(1, "Los Pibes", listOf(0, 1), 1, true, false, cuatro).grupo(1).contrasena)
        // El que lo lleva deja de compartirlo: el grupo sigue siendo suyo, con su nombre. El que se unía: ese nombre es del grupo del otro, que sigue armado.
        fun sin(otro: OtroTelefono, nombre: String = "Los Pibes") = r.conEdicion(1, "Los Pibes", listOf(0, 1), 0, true, true, cuatro, otro, "445566")
            .conEdicion(1, nombre, listOf(0, 1), 0, true, true, cuatro, OtroTelefono.NO).grupo(1).nombre
        assertEquals("Los Pibes", sin(OtroTelefono.LLEVA)); assertEquals("", sin(OtroTelefono.SE_UNE)); assertEquals("Mis dos", sin(OtroTelefono.SE_UNE, "Mis dos"))
    }

    @Test fun `con una sola cuenta aqui ya es un grupo si va en dos telefonos`() {
        val una = Reparto(listOf(1, S, A, A, A, A)).conEdicion(1, "Los Pibes", listOf(0), 0, true, true, cuatro, OtroTelefono.SE_UNE, "445566")
        assertTrue(una.armado(1, cuatro))
        // Sin nombre o sin contraseña no se encuentran: es un grupo de siempre, y con una sola cuenta no se arma.
        assertFalse(una.conEdicion(1, "", listOf(0), 0, true, true, cuatro).armado(1, cuatro))
        assertFalse(una.conEdicion(1, "Los Pibes", listOf(0), 0, true, true, cuatro, OtroTelefono.SE_UNE, "").armado(1, cuatro))
    }

    @Test fun `en dos telefonos va un solo grupo y lo lleva la cuenta del autopiloto completo`() {
        // El Grupo 1, el de siempre (lugares 0 y 1); el 2 va en dos teléfonos (2 y 3).
        val r = Reparto(listOf(1, 1, 2, 2, A, A)).conEdicion(2, "Los Pibes", listOf(2, 3), 3, true, true, cuatro, OtroTelefono.LLEVA, "445566")
        assertEquals(2, r.otroEnDosTelefonos(1)); assertNull(r.otroEnDosTelefonos(2))
        assertEquals(3, TusGrupos.conductora(r, cuatro))
        // El 1 no puede ir también en dos: queda como estaba.
        val dos = r.conEdicion(1, "Otros", listOf(0, 1), 0, true, true, cuatro, OtroTelefono.SE_UNE, "112233")
        assertEquals(OtroTelefono.NO, dos.grupo(1).otroTelefono); assertEquals("Otros", dos.grupo(1).nombre); assertEquals(OtroTelefono.LLEVA, dos.grupo(2).otroTelefono)
        assertEquals(3, TusGrupos.conductora(dos, cuatro))
        // Y si llega guardado con dos (de otra versión o de un respaldo tocado), vale el primero.
        val json = TusGrupos.aJson(r)
        val gs = json.getJSONArray("grupos")
        (0 until gs.length()).map { gs.getJSONObject(it) }.first { it.getInt("n") == 1 }.put("otro", "une").put("contrasena", "1").put("nombre", "X")
        val leido = TusGrupos.leer(json.toString())!!
        assertEquals(listOf(1), (1..3).filter { leido.grupo(it).otroTelefono != OtroTelefono.NO })
        // Sin grupo en dos teléfonos, el primero armado, como siempre.
        assertEquals(0, TusGrupos.conductora(Reparto(listOf(1, 1, 2, 2, A, A)), cuatro))
    }

    @Test fun `la contrasena, como la deja escribir el juego`() {
        assertEquals("abc 123", ContrasenaDelGrupo.limpia("  abc 123\n"))
        assertEquals(16, ContrasenaDelGrupo.limpia("12345678901234567890").length)
        repeat(20) { assertTrue(ContrasenaDelGrupo.nueva().matches(Regex("\\d{6}"))) }
    }

    @Test fun `lo que contesta el juego al entrar, en portugues, con acentos o sin ellos`() {
        fun de(motivo: String) = RespuestaAlEntrar.leer(JSONObject().put("acao", "entrar").put("ok", false).put("motivo", motivo).toString())!!
        assertEquals(NoEntro.CONTRASENA, de("Senha incorreta.").porque)
        assertEquals(NoEntro.DEMASIADAS, de("Muitas senhas erradas. Espere alguns minutos.").porque)
        val nivel = de("O seu nível 20 passa do teto do grupo: aceita nível 45 a 70.")
        assertEquals(NoEntro.NIVEL, nivel.porque); assertEquals(45, nivel.nivelMin); assertEquals(70, nivel.nivelMax)
        assertEquals(NoEntro.NIVEL, de("O seu nivel 20 passa do teto do grupo: aceita nivel 45 a 70.").porque)
        assertEquals(NoEntro.EXPULSADA, de("O líder te removeu deste grupo. Só um convite dele te traz de volta.").porque)
        assertEquals(NoEntro.LLENO, de("O grupo está cheio.").porque)
        assertTrue(RespuestaAlEntrar.leer("""{"acao":"entrar","ok":true}""")!!.ok)
        assertNull(RespuestaAlEntrar.leer("""{"acao":"criar","ok":true}""")); assertNull(RespuestaAlEntrar.leer("no es json"))
    }

    @Test fun `del grupo se lee la clase y el HP de cada uno, y copiar la caza del lider se enciende y se apaga`() {
        val e = EstadoDeGrupo.leer("""{"eu":{"souLider":true},"grupo":{"nome":"Los Pibes","membros":[{"nome":"Arco","contaId":7,"nivel":58,"classe":11,"hp":900,"hpMaximo":3200,"mapa":"pay_fild10","canal":2}]}}""")!!
        val m = e.miembros.single()
        assertEquals(11, m.clase); assertEquals(3200, m.hpMax); assertEquals("pay_fild10@c2", m.lugar)
        val c = JSONObject("""{"versao":3,"copiarCacaDoLider":false,"lootear":true}""")
        assertTrue(EditarConfig.copiaLaCazaDelLider(EditarConfig.copiarLaCazaDelLider(c, true))); assertFalse(EditarConfig.copiaLaCazaDelLider(c))
        assertTrue(EditarConfig.copiarLaCazaDelLider(c, true).getBoolean("lootear"))
    }

    // ── Las misiones mientras lo lleva el otro ──

    private val mapas = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[
        {"mapa":"prt_fild08","rotulo":"Campo de Prontera 08","nivelQueAbre":1,"nivelMedio":5,"monstros":[{"mobId":1002,"nome":"Poring","drops":[909]}]},
        {"mapa":"mjolnir_06","rotulo":"Mjolnir 06","nivelQueAbre":1,"nivelMedio":30,"monstros":[{"mobId":1052,"nome":"Rocker","drops":[]}]}]}""")))
    private fun jornada(id: String, mapa: String, mob: Int, van: Int, total: Int, estado: String = "disponivel") =
        """{"id":"$id","origem":"jornada","estado":"$estado","titulo":"$id","mapa":"$mapa","mapaRotulo":"$mapa","objetivos":[{"id":"matar-$mob","progresso":$van,"alvo":$total}]}"""
    private fun misiones(vararg l: String) = LectorDeMisiones.leer(EstadoMisionesV2().apply {
        aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[],"execucao":{"maximo":3,"aceitas":[]}}""")
        aplicar("""{"v":1,"tipo":"especiais","parte":1,"partes":1,"completo":true,"jornada":{"cartoes":[${l.joinToString(",")}],"concluidas":3,"total":200,"desbloqueada":true},"armas":[]}""")
    }.comoLista())!!

    @Test fun `el piloto dice lo que puede hacer sin cazar, sin mover la cola`() {
        val p = PilotoDeMisiones().also { it.nivelPersonaje = 30 }
        listOf("caza", "lista", "otra").forEach { p.agregarSola(it, 1L, relleno = true) }
        fun m(id: String, mapa: String, mob: Int, van: Long, total: Long) = Mision(id, id, "", "", "em-andamento", true, van >= total, true, false, 0, "", null,
            listOf(Objetivo("matar-$mob", "Derrota $total", van, total, mapa, null, null)), emptyList())
        val caza = m("caza", "prt_fild08", 1002, 10, 60); val otra = m("otra", "mjolnir_06", 1052, 0, 30)
        val l = ListaDeMisiones(listOf(caza, m("lista", "mjolnir_06", 1052, 30, 30), otra), null, 3)
        val cola = p.cola.toList()
        // Lo primero que toca es cazar; sin cazar, entregar la que ya está.
        p.decidir(l, mapas, "prt_fild08", ahora = 2L).let { assertTrue(it is PasoPiloto.Cazar, "$it") }
        assertEquals<PasoPiloto?>(PasoPiloto.Entregar("lista"), p.sinCazar(l, mapas, "prt_fild08", ahora = 2L)); assertEquals(cola, p.cola.toList())
        // Solo de cazar: nada que hacer hasta que le toque.
        assertNull(p.sinCazar(ListaDeMisiones(listOf(caza, otra), null, 2), mapas, "prt_fild08", ahora = 2L))
        // En pausa, nada.
        p.pausado = true; assertNull(p.sinCazar(l, mapas, "prt_fild08", ahora = 2L))
    }

    @Test fun `en el mapa que eligio el otro, que lo de relleno no avance no lo deja por seis horas`() {
        val l = misiones(jornada("caza", "prt_fild08", 1002, 10, 60))
        fun trasUnaHora(deOtro: Boolean): PilotoDeMisiones {
            val p = PilotoDeMisiones().also { it.nivelPersonaje = 30 }
            p.agregarSola("caza", 1L, relleno = true)
            var t = 1_000L
            while (t < 2 * PilotoDeMisiones.RELLENO_SIN_AVANCE_MS) { p.decidir(l, mapas, "prt_fild08", ahora = t, mapaDeOtro = deOtro); t += 2 * 60_000L }
            return p
        }
        assertTrue(trasUnaHora(false).rellenoVetado("prt_fild08", 3 * PilotoDeMisiones.RELLENO_SIN_AVANCE_MS))
        val p = trasUnaHora(true)
        assertFalse(p.rellenoVetado("prt_fild08", 3 * PilotoDeMisiones.RELLENO_SIN_AVANCE_MS)); assertEquals(listOf("caza"), p.cola.toList()); assertTrue(p.avisos.isEmpty())
    }

    // ── Con los pilotos sincronizados: lo que uno caza se lo cuenta al que lleva el grupo ──

    private fun mision(id: String, mapa: String, mob: Int, van: Long = 0, total: Long = 60, tipo: String = "", nombre: String = id) =
        Mision(id, nombre, "", tipo, "em-andamento", true, van >= total, true, false, 0, "", null, listOf(Objetivo("matar-$mob", "Derrota $total", van, total, mapa, null, null)), emptyList())

    @Test fun `lo que hay que cazar se cuenta en su orden, sin mover la cola ni lo de relleno`() {
        val p = PilotoDeMisiones().also { it.nivelPersonaje = 30 }
        listOf("rocker", "lista", "poring").forEach { p.agregar(it) }
        p.agregarSola("sobra", 1L, relleno = true)
        val l = ListaDeMisiones(listOf(mision("poring", "prt_fild08", 1002), mision("lista", "prt_fild08", 1002, 60), mision("rocker", "mjolnir_06", 1052), mision("sobra", "prt_fild08", 1002)), null, 4)
        val cola = p.cola.toList()
        p.protegerIgnorados = { _, _ -> error("lo que se ignora lo decide el teléfono que lo caza") }
        val c = p.cazas(l, mapas, "prt_fild08", ahora = 2L)
        assertEquals(listOf("rocker" to "mjolnir_06", "poring" to "prt_fild08"), c.map { it.first to it.second.mapa })
        assertEquals(cola, p.cola.toList()); assertNotNull(p.protegerIgnorados)
        p.pausado = true; assertEquals(emptyList(), p.cazas(l, mapas, "prt_fild08", ahora = 2L))
    }

    @Test fun `cada caza va con su dueno y vuelve como mision del grupo`() {
        val p = PilotoDeMisiones().also { it.nivelPersonaje = 30 }
        val suya = MisionesDelGrupo.id(2, "arma-1"); val prueba = "grupo:3:prueba"
        val l = ListaDeMisiones(listOf(mision("kafra", "mjolnir_06", 1052, nombre = "Encargo de la Kafra"), mision("clase", "prt_fild08", 1002, tipo = "marco", nombre = "Prueba de Caballero"),
            mision(suya, "prt_fild08", 1002, tipo = MisionesDelGrupo.MISION, nombre = "El arma (vieja) (de Beto)"), mision(prueba, "prt_fild08", 1002, tipo = MisionesDelGrupo.PRUEBA, nombre = "Prueba de Sabio (de Ana)")), null, 4)
        listOf("clase", prueba, "kafra", suya).forEach { p.agregar(it) }
        val pedidas = MisionesDelGrupo.pedidas(p.cazas(l, mapas, "prt_fild08", ahora = 2L), l.misiones, "La última vela")
        fun q(x: String) = CuentaCompartida.CazaPedida.Que.valueOf(x)
        assertEquals(listOf(Triple(null, "clase", q("PRUEBA")), Triple(3, "prueba", q("PRUEBA")), Triple(null, "kafra", q("MISION")), Triple(2, "arma-1", q("MISION"))),
            pedidas.map { (r, c) -> Triple(r, c.mision, c.que) })
        assertEquals(listOf("Prueba de Caballero", "Prueba de Sabio", "Encargo de la Kafra", "El arma (vieja)"), pedidas.map { it.second.nombre })
        assertEquals("prt_fild08", pedidas.last().second.objetivo.mapa)
        // En el otro teléfono: una misión del grupo, de esa cuenta, que el piloto de allá sabe cazar en el mismo sitio.
        val alla = MisionesDelGrupo.delOtroTelefono(11, pedidas.last().second, "Beto")
        assertEquals("grupo:11:arma-1", alla.id); assertEquals("El arma (vieja) (de Beto)", alla.nombre); assertEquals(MisionesDelGrupo.MISION, alla.tipo)
        assertEquals(11, PilotoDeMisiones.ranuraDelGrupo(alla.id)); assertEquals("arma-1", MisionesDelGrupo.suya(alla.id))
        val o = PilotoDeMisiones().also { it.nivelPersonaje = 30 }; o.agregar(alla.id)
        val paso = o.decidir(ListaDeMisiones(listOf(alla), null, 1), mapas, "prt_fild08", ahora = 2L)
        assertTrue(paso is PasoPiloto.Cazar, "$paso"); assertEquals("prt_fild08", (paso as PasoPiloto.Cazar).mapa); assertEquals(1002, paso.objetivo.monstruo)
        // La Historia lleva su nombre, y la prueba de clase, su tipo.
        val h = CuentaCompartida.CazaPedida("h-9", q("HISTORIA"), "La última vela", pedidas.first().second.objetivo)
        MisionesDelGrupo.delOtroTelefono(10, h, "Ana").let { assertEquals("Historia: La última vela (de Ana)", it.nombre); assertEquals(MisionesDelGrupo.HISTORIA, it.tipo) }
        assertEquals(MisionesDelGrupo.PRUEBA, MisionesDelGrupo.delOtroTelefono(10, pedidas.first().second, "Ana").tipo)
    }

    @Test fun `la Historia de quien va delante se cuenta con su titulo`() {
        val o = Objetivo("matar-1002", "Derrota 20", 3, 20, "prt_fild08", null, null)
        val cazar = PasoPiloto.Cazar(PilotoDeMisiones.HISTORIA, o, "prt_fild08", null, 909)
        val (r, c) = MisionesDelGrupo.pedidas(listOf(PilotoDeMisiones.HISTORIA to cazar), emptyList(), "La última vela").single()
        assertNull(r); assertEquals(CuentaCompartida.CazaPedida.Que.HISTORIA, c.que); assertEquals("La última vela", c.nombre); assertEquals(909, c.objetivo.itemId)
        // Sin título todavía, lo que pide.
        assertEquals("Derrota 20", MisionesDelGrupo.pedidas(listOf(PilotoDeMisiones.HISTORIA to cazar), emptyList(), null).single().second.nombre)
    }

    @Test fun `las piezas que ya miro su telefono valen aqui tal cual, y de su Album lo que suma`() {
        val a = assertNotNull(DelOtroTelefono.suponer(m("Lola", 11, 60, 4321), d))
        val i = a.paraFarmear(a.paraCazar(null, Pociones.de(emptyList(), d)), false)
        val suyas = listOf(PlanDeFarmeo.Pieza("Lola", 2701, "Orleans's Glove", "para tu build", 4.25))
        assertEquals(suyas, PlanDeFarmeo.piezas(i.copy(buscaPiezas = true, yaMiradas = suyas), d))
        assertEquals(emptyList(), PlanDeFarmeo.piezas(i.copy(buscaPiezas = true, yaMiradas = emptyList()), d))
        assertEquals(emptyList(), PlanDeFarmeo.piezas(i.copy(buscaPiezas = false, yaMiradas = suyas), d))
        val bonos = listOf(AlbumDeCartas.Bono("danoRaca:Brute", 5.0, 2), AlbumDeCartas.Bono("hp", 100.0))
        val l = a.yo
        assertEquals(5, assertNotNull(l.conAlbum(AlbumDeCartas.conBonos(bonos)).album).raza["Brute"])
        assertEquals(l, l.conAlbum(AlbumDeCartas.conBonos(emptyList())))
    }

    // ── Las del otro teléfono en los cálculos ────────────────────────────────────────────

    private fun m(nombre: String, clase: Int, nivel: Int, hp: Int = 0, mapa: String = "pay_fild10", online: Boolean = true, yo: Boolean = false, vivo: Boolean = true) =
        MiembroDeGrupo(nombre, mapa, online, vivo, false, yo, 1, nivel, 1, 0, clase, hp)

    @Test fun `de cada clase se supone una build suya, con el HP que dice el juego`() {
        for ((id, clase) in SeguirBuild.CLASES) {
            if (d.builds.none { clase in it.camino && it.equipoCompleto.isNotEmpty() }) continue
            val x = assertNotNull(DelOtroTelefono.suponer(m("X", id, 60, 4321), d), clase)
            assertTrue(clase in x.armado.build.camino, "$clase: ${x.armado.build.id}")
            assertEquals(4321, x.yo.hpMax); assertEquals(4321, x.perfil.hpMax); assertEquals(id, x.perfil.claseId); assertEquals(60, x.yo.nivel)
            assertTrue(x.perfil.habilidades.keys.none { it in Actuaciones.DUOS }, clase)
        }
        // Lo que el juego no dijo no se inventa.
        assertNull(DelOtroTelefono.suponer(m("X", 0, 0), d)); assertNull(DelOtroTelefono.suponer(m("X", 9999, 60), d)); assertNull(DelOtroTelefono.suponer(m("", 7, 60), d))
    }

    @Test fun `el HP dice cual de las builds de su clase es`() {
        // La clase con builds de HP más distinto a ese nivel.
        val porClase = SeguirBuild.CLASES.entries.distinctBy { it.value }.associate { (id, c) ->
            id to d.builds.filter { c in it.camino && it.equipoCompleto.isNotEmpty() && !DecisorDeRoles.soloApoyaEnGrupo(c, it.id) }.map { BuildsQueVanJuntas.armar(it, 70, d) } }.filterValues { it.size > 1 }
        val (clase, builds) = porClase.maxByOrNull { (_, l) -> l.maxOf { it.yo.hpMax }.toDouble() / l.minOf { it.yo.hpMax } }!!
        val mas = builds.maxByOrNull { it.yo.hpMax }!!; val menos = builds.minByOrNull { it.yo.hpMax }!!
        assertTrue(mas.yo.hpMax > menos.yo.hpMax * 1.25, "${SeguirBuild.CLASES[clase]}: ${mas.yo.hpMax} ${menos.yo.hpMax}")
        fun de(hp: Int) = DelOtroTelefono.suponer(m("K", clase, 70, hp), d)!!.armado.yo.hpMax
        assertTrue(abs(de(mas.yo.hpMax) - mas.yo.hpMax) < abs(de(mas.yo.hpMax) - menos.yo.hpMax))
        assertTrue(abs(de(menos.yo.hpMax) - menos.yo.hpMax) < abs(de(menos.yo.hpMax) - mas.yo.hpMax))
    }

    @Test fun `el Sacerdote del otro telefono cura y bufa, y el que esta en su plaza o desconectado no cuenta`() {
        val sacerdote = DelOtroTelefono.suponer(m("Vara", 8, 60, 3000), d)!!
        val asign = DelOtroTelefono.asignar(listOf(PerfilDeCombate("Arco", 11, 58, Atributos(1, 70, 10, 10, 60, 10), 2600, "bow", emptyMap())), listOf(sacerdote), listOf(m("Arco", 11, 58, 2600), m("Vara", 8, 60, 3000)), d)
        assertEquals(Rol.APOYO, asign.getValue("Vara").rol); assertEquals(Rol.DISTANCIA, asign.getValue("Arco").rol)
        val para = sacerdote.paraCazar(Rol.APOYO, null)
        assertFalse(para.ataca); assertTrue(para.habilidades.isNotEmpty()); assertTrue(para.spMax > 0)
        // Con él, el grupo aguanta más que sin nadie: lo que antes solo pasaba con las cuatro en un teléfono.
        assertEquals(listOf("Vara"), DelOtroTelefono.suponer(listOf(m("Vara", 8, 60, 3000), m("Caza", 11, 60, 2500, mapa = "praca_exp01"), m("Off", 7, 60, 5000, online = false)), d).map { it.nombre })
    }

    /** Los cuatro como los sabe su teléfono: sus atributos, su equipo y sus habilidades de verdad (aquí, los de una build cualquiera de su clase). */
    private fun real(m: MiembroDeGrupo, cual: Int): PerfilDeCombate {
        val clase = SeguirBuild.CLASES.getValue(m.clase)
        val b = d.builds.filter { clase in it.camino && it.equipoCompleto.isNotEmpty() }.sortedBy { it.id }.let { it[cual % it.size] }
        val a = BuildsQueVanJuntas.armar(b, m.nivel, d)
        return PerfilDeCombate(m.nombre, m.clase, m.nivel, a.yo.atributos, m.hpMax, a.yo.armaTipo, a.niveles, buildId = b.id)
    }

    @Test fun `los dos telefonos eligen el mismo tanque, uno solo`() {
        val nombres = listOf("Ana", "Beto", "Ciro", "Dina")
        val clases = SeguirBuild.CLASES.entries.filter { (_, c) -> d.builds.any { b -> c in b.camino && b.equipoCompleto.isNotEmpty() } }.distinctBy { it.value }.map { it.key }.sorted()
        var conTanque = 0; var enUno = 0; var losDos = 0
        for (i in 0 until 120) {
            val todos = nombres.mapIndexed { k, n ->
                val clase = clases[(i * 7 + k * 5 + i / 9 * k) % clases.size]
                m(n, clase, 50 + (i + k * 3) % 20).let { x -> x.copy(hpMax = (real(x.copy(hpMax = 1), i + k).let { p -> BuildsQueVanJuntas.armar(d.builds.first { it.id == p.buildId }, x.nivel, d).yo.hpMax } * (90 + (i * 13 + k * 7) % 25) / 100)) }
            }
            val aqui = todos.take(2); val alla = todos.drop(2)
            val enA = DelOtroTelefono.asignar(aqui.mapIndexed { k, x -> real(x, i + k) }, DelOtroTelefono.suponer(alla, d), todos, d)
            val enB = DelOtroTelefono.asignar(alla.mapIndexed { k, x -> real(x, i + 2 + k) }, DelOtroTelefono.suponer(aqui, d), todos, d)
            val enUnTelefono = DecisorDeRoles.asignar(todos.mapIndexed { k, x -> real(x, i + k) }).values.any { it.rol == Rol.TANQUE }
            // De cada teléfono salen los papeles de las suyas: entre los dos, un tanque como mucho.
            val tanques = aqui.map { it.nombre }.filter { enA.getValue(it).rol == Rol.TANQUE } + alla.map { it.nombre }.filter { enB.getValue(it).rol == Rol.TANQUE }
            assertTrue(tanques.size <= 1, "$i: $tanques ${todos.map { it.nombre + ":" + SeguirBuild.CLASES[it.clase] }}")
            if (tanques.size == 1) conTanque++
            if (enUnTelefono) enUno++
            if (enUnTelefono && tanques.size == 1) losDos++
        }
        // Y cuando en un teléfono habría tanque, casi siempre lo hay también en dos.
        assertTrue(losDos * 10 >= enUno * 9, "$losDos de $enUno (con tanque en dos: $conTanque)")
    }

    @Test fun `sin nadie del otro telefono todo sigue igual`() {
        val p = listOf(m("Ana", 7, 60, 6000), m("Beto", 8, 60, 3000)).mapIndexed { k, x -> real(x, k) }
        assertEquals(DecisorDeRoles.asignar(p), DelOtroTelefono.asignar(p, emptyList(), emptyList(), d))
    }
}
