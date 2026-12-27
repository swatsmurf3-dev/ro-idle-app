package roidle.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import roidle.nucleo.Atributos
import roidle.nucleo.BonoDeDrop
import roidle.nucleo.CodigoDelGrupo
import roidle.nucleo.Compartido
import roidle.nucleo.CuentaCompartida
import roidle.nucleo.CuentaCompartida.CazaPedida
import roidle.nucleo.DecisionCompartida
import roidle.nucleo.DecisorDeRoles
import roidle.nucleo.EditarConfig
import roidle.nucleo.EnMochila
import roidle.nucleo.EstadoDelPase
import roidle.nucleo.MisionDelPase
import roidle.nucleo.Objetivo
import roidle.nucleo.PlanDeFarmeo
import roidle.nucleo.QueLeToca
import roidle.nucleo.RedLocal
import roidle.nucleo.Riesgo
import roidle.nucleo.Rol
import roidle.nucleo.SkillDelBot
import roidle.nucleo.TusGrupos.OtroTelefono
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * v1.385 (Angel: «poner un código en las dos app para que se sincronicen entre ellas … así ya no sería por turnos … a sincronizar me refiero a que el piloto
 * se sincronicen», con los dos teléfonos en el mismo wifi): un solo piloto para las cuentas de los dos. El que lleva el grupo caza también lo que piden las
 * del otro; el otro le cuenta cómo están las suyas y hace lo que él decidió.
 */
class SincroniaEnLaCazaV385Test : DosTelefonos() {

    // ── Las cuentas del otro teléfono, como las cuenta él ──

    private fun deAlla(lugar: Int, quien: String, suyos: Atributos, hp: Int, sp: Int, puesto: List<EnMochila>, claseMotor: String, build: String, ataque: SkillDelBot?,
                       cazas: List<CazaPedida> = emptyList(), pase: EstadoDelPase? = null, cartas: CuentaCompartida.CartasPedidas? = null,
                       piezas: List<PlanDeFarmeo.Pieza>? = null, conElGrupo: Boolean = true, enSuPlaza: Boolean = false, clase: Int = clases.getValue(quien)): CuentaCompartida {
        val suyo = numeros(niveles.getValue(quien), suyos, hp, sp, 500_000, puesto, claseMotor)
        return CuentaCompartida(quien, CuentaCompartida.Numeros(lugar, clase, niveles.getValue(quien), suyo.getValue("HP máximo").toInt(), suyos, suyo, conElGrupo = conElGrupo,
            build = build, farmarPorConta = true, pesoLibre = 3000, enSuPlaza = enSuPlaza, expHora = 1_000_000.0, soloApoyo = quien == "MordeSlime"),
            listOfNotNull(ataque), config(ataque = ataque?.id).toString(), puesto, cazas = cazas, pase = pase, cartas = cartas, piezas = piezas)
    }
    private fun grin(cazas: List<CazaPedida> = emptyList(), pase: EstadoDelPase? = null, cartas: CuentaCompartida.CartasPedidas? = null, piezas: List<PlanDeFarmeo.Pieza>? = null,
                     conElGrupo: Boolean = true, enSuPlaza: Boolean = false, clase: Int = 11) =
        deAlla(0, "GrinSluner", Atributos(1, 90, 10, 20, 99, 10), 7200, 500, listOf(p(1718, 34, 7), p(1752, 32768, cantidad = 5000), pz(EDEN), pz(2571), p(2404, 64, 5)), "Hunter",
            "cacador-dex", SkillDelBot(46, "", "Doble Flechazo", 10, true), cazas, pase, cartas, piezas, conElGrupo, enSuPlaza, clase)
    private fun morde(cazas: List<CazaPedida> = emptyList(), pase: EstadoDelPase? = null) =
        deAlla(1, "MordeSlime", Atributos(1, 20, 60, 99, 70, 1), 6400, 900, listOf(p(1504, 2, 7), p(2103, 32, 5), pz(EDEN), pz(2571), p(2404, 64, 5)), "Priest",
            "sacerdote-suporte", null, cazas, pase)
    private fun matar(mision: String, nombre: String, mapa: String, mob: Int, que: CazaPedida.Que = CazaPedida.Que.MISION) =
        CazaPedida(mision, que, nombre, Objetivo("matar-$mob", "Derrota 30", 3, 30, mapa, d.mapas[mapa]?.nombre, null))
    private fun elPase(vararg mobs: Int) = EstadoDelPase(3, 50, 10, 100, mobs.map { MisionDelPase("d$it", "Derrota", it, 100, 10, false, true, false, true, "") }, 0, null, null)

    /** Lo que llegó por el wifi, como si los dos teléfonos ya se hablaran. */
    private fun Telefono.contaron(vararg c: CuentaCompartida, decidio: DecisionCompartida? = null) =
        ConOtroTelefono.contar(true, c.toList(), decidio, setOf("Draus", "SandSliner"))
    /** El grupo llegó de su viaje (al mapa al que iba). */
    private fun Telefono.llega() {
        val a = s.leer("cazarAlLlegar") as String?; s.poner("cazarAlLlegar", null); s.poner("canalPedido", null)
        a?.let { roidle.nucleo.Lugar.base(it) }?.let { s.poner("mapa", "$it.gat"); Registro.mapaActual = it }
    }
    /** Todo lo que sale por su cuenta, apagado en este teléfono. */
    private fun Telefono.nadaDeAqui() { Preferencias.guardarPaseActivo(caza, false); Preferencias.guardarFarmearCartas(caza, false); Preferencias.guardarFarmearEquipo(caza, false); Preferencias.guardarUsarPracas(caza, false) }
    private fun Telefono.decision() = caza.llamar("decisionDeAhora") as DecisionCompartida
    @Suppress("UNCHECKED_CAST") private fun Telefono.lasDeAqui(ahora: Long = System.currentTimeMillis()) = caza.llamar("lasDeAqui", s, ahora) as List<CuentaCompartida>

    // ── El que lleva el grupo ──

    @Test fun `las del otro telefono cuentan con sus numeros, su build y su mochila de verdad`() {
        val t = Telefono(OtroTelefono.LLEVA)
        t.ve(grupo("Draus")); t.contaron(grin(), morde())
        assertEquals(listOf(10, 11), ConOtroTelefono.compartidas.map { it.ranura }); assertTrue(ConOtroTelefono.supuestas().isEmpty())
        val (con, integrantes) = Autopiloto.grupoParaFarmear(Registro.luchador()!!, presentes = false)!!
        assertEquals(setOf("Draus", "SandSliner", "GrinSluner", "MordeSlime"), con.map { it.nombre }.toSet())
        val g = integrantes.first { it.nombre == "GrinSluner" }
        assertEquals("cacador-dex", g.build?.id); assertEquals(listOf(46), g.habilidades?.map { it.id }); assertEquals(3000L, g.pesoLibre); assertTrue(g.farmarPorConta)
        assertTrue("en su teléfono no farmea el equipo", !g.buscaPiezas); assertTrue(g.mochila.any { it.itemId == 1718 && it.equipado })
        assertEquals(Rol.APOYO, ConOtroTelefono.papeles(emptyList()).let { Autopiloto.llamar("calcularYa"); Autopiloto.roles.getValue("MordeSlime").rol })
        // La EXP del grupo suma la de ellas, como la cuenta su teléfono.
        val sinEllas = t.caza.llamar("expHoraDelGrupo") as Double
        t.contaron(); assertEquals(sinEllas - 2_000_000.0, (t.caza.llamar("expHoraDelGrupo") as Double?) ?: 0.0, 1.0)
        // La que ya renació sigue la parte trascendida de su build, como en su teléfono.
        t.contaron(grin(clase = 4012))
        assertSame(build("cacador-dex").trascendida, ConOtroTelefono.compartidas.single().build); assertNotNull(build("cacador-dex").trascendida)
        // La que está en su plaza o en su prueba no caza con el grupo; la que juega aquí no se cuenta dos veces.
        t.contaron(grin(conElGrupo = false), morde()); assertEquals(listOf("MordeSlime"), ConOtroTelefono.conElGrupo().map { it.nombre })
        ConOtroTelefono.contar(true, listOf(grin(), morde()), null, setOf("Draus", "GrinSluner")); assertEquals(listOf("MordeSlime"), ConOtroTelefono.compartidas.map { it.nombre })
    }

    @Test fun `el grupo sale por el pase de una del otro telefono aunque aqui este apagado`() {
        val t = Telefono(OtroTelefono.LLEVA); t.nadaDeAqui()
        t.ve(grupo("Draus")); t.contaron(grin(), morde())
        t.caza.llamar("pasear", t.s); assertNull("nadie pide nada", Registro.paseObjetivo)
        assertEquals("", t.decision().texto); assertFalse(t.decision().conObjetivo)
        t.contaron(grin(pase = elPase(1077)), morde())
        t.caza.llamar("pasear", t.s)
        assertEquals(registro(), 1077, Registro.paseObjetivo)
        val dice = t.decision()
        assertTrue(dice.conObjetivo); assertEquals(setOf("GrinSluner"), dice.quienes); assertTrue(dice.texto, dice.texto.startsWith("hace el Pase de Batalla en "))
        // Lo que decidió viaja entero.
        assertEquals(dice, DecisionCompartida.de(org.json.JSONObject(dice.aJson().toString())))
        // Las dos piden lo mismo: es para las dos. Al dejar de pedirlo, el grupo lo deja.
        t.llega(); t.contaron(grin(pase = elPase(1077)), morde(pase = elPase(1077, 1002))); t.caza.llamar("pasear", t.s)
        assertEquals(setOf("GrinSluner", "MordeSlime"), t.decision().quienes)
        t.llega(); t.contaron(grin(), morde()); t.caza.llamar("pasear", t.s)
        assertNull(Registro.paseObjetivo); assertFalse(t.decision().conObjetivo)
    }

    @Test fun `y por sus cartas`() {
        val t = Telefono(OtroTelefono.LLEVA); t.nadaDeAqui()
        t.ve(grupo("Draus"))
        // La carta de un monstruo que el grupo vence en un mapa de su nivel.
        val mob = 1077; val carta = d.monstruos[mob]!!.drops.first { (i, _) -> d.objeto(i)?.tipo == "Carta" }.first
        t.contaron(grin(cartas = CuentaCompartida.CartasPedidas(album = setOf(carta))), morde())
        t.caza.llamar("pasear", t.s)
        assertEquals(registro() + Registro.paseTexto, mob, Registro.paseObjetivo); assertTrue(Registro.objetivoDeCarta)
        assertTrue(Registro.paseTexto, "GrinSluner" in Registro.paseTexto)
        assertTrue(t.decision().texto, t.decision().texto.startsWith("farmea cartas en ")); assertEquals(setOf("GrinSluner"), t.decision().quienes)
        t.llega(); t.contaron(grin(), morde()); t.caza.llamar("pasear", t.s); assertNull(Registro.paseObjetivo)
    }

    @Test fun `las misiones de los dos telefonos van en una sola cola`() {
        val t = Telefono(OtroTelefono.LLEVA); t.nadaDeAqui()
        Registro.misiones = lista(cazar("m1", TORRE, 1269)); Registro.piloto.cola += "m1"
        t.ve(grupo("Draus")); t.contaron(grin(listOf(matar("eden-9", "Curso de Esporas", OTRO, 1077))), morde())
        t.caza.llamar("pilotear", t.s)
        assertEquals(listOf("m1", "grupo:10:eden-9"), Registro.piloto.cola.toList())
        assertTrue(registro(), "Piloto: el grupo caza «Curso de Esporas (de GrinSluner)» cuando le toque." in registro())
        assertEquals("", t.decision().mision)
        // La de aquí terminó: ahora la de ella, y su teléfono lo sabe.
        Registro.misiones = lista(); Registro.piloto.cola.remove("m1")
        t.caza.llamar("pilotear", t.s)
        assertEquals(OTRO, t.caza.leer("mapaDelPiloto"))
        assertEquals(listOf("eden-9", "GrinSluner"), t.decision().let { listOf(it.mision, it.misionDe) }); assertEquals("hace misiones en ${d.mapas[OTRO]!!.nombre}", t.decision().texto)
        // La entregó en su teléfono: sale de lo que pide y de la cola.
        t.contaron(grin(), morde()); t.caza.llamar("pilotear", t.s)
        assertTrue(Registro.piloto.cola.toString(), Registro.piloto.cola.none { it.startsWith("grupo:") }); assertEquals("", t.decision().mision)
    }

    @Test fun `la Historia va por turnos entre las cuentas de los dos telefonos`() {
        val t = Telefono(OtroTelefono.LLEVA); t.nadaDeAqui()
        val historia = CazaPedida.Que.HISTORIA
        fun pasos(deGrin: String, deMorde: String) = t.contaron(grin(listOf(matar("historia", deGrin, OTRO, 1077, historia))), morde(listOf(matar("historia", deMorde, TORRE, 1269, historia))))
        Registro.misiones = lista(); t.ve(grupo("Draus"))
        pasos("Paso 1", "Paso 4"); t.caza.llamar("pilotear", t.s)
        assertEquals(listOf("grupo:10:historia", "grupo:11:historia"), Registro.piloto.cola.toList())
        // GrinSluner entregó su paso: ahora le toca a MordeSlime.
        pasos("Paso 2", "Paso 4"); t.caza.llamar("pilotear", t.s)
        assertEquals(registro(), listOf("grupo:11:historia", "grupo:10:historia"), Registro.piloto.cola.toList())
        assertEquals("MordeSlime", t.decision().misionDe)
    }

    @Test fun `a la plaza van de a uno entre los dos telefonos`() {
        val t = Telefono(OtroTelefono.LLEVA); t.nadaDeAqui()
        t.ve(grupo("Draus")); t.contaron(grin(), morde())
        assertEquals(false, t.caza.llamar("otraEnSuPlazaAlla"))
        t.contaron(grin(conElGrupo = false, enSuPlaza = true), morde()); assertEquals(true, t.caza.llamar("otraEnSuPlazaAlla"))
        // En el que lo sigue, lo que caza el grupo y a quién le hace falta lo dice el que lo lleva.
        deCero()
        val otro = Telefono(OtroTelefono.SE_UNE); otro.ve(grupo("GrinSluner"))
        assertEquals(false, otro.caza.llamar("conObjetivoDelGrupo"))
        otro.contaron(grin(), morde(), decidio = DecisionCompartida("hace el Pase de Batalla", setOf("SandSliner"), conObjetivo = true))
        assertEquals(true, otro.caza.llamar("conObjetivoDelGrupo")); assertEquals(setOf("SandSliner"), otro.caza.llamar("quienesLoNecesitan"))
    }

    @Test fun `en dos telefonos no se sale a un mini jefe que pide ir juntos a la tienda`() {
        // Con las pociones de un mini jefe (más de 400 por hora) el grupo va y vuelve junto de la tienda; en dos teléfonos no puede.
        val pocion = roidle.nucleo.Pocion(504, "Poción Blanca", 365, 1200)
        fun porQue(enDos: Boolean, riesgo: Riesgo = Riesgo.ARRIESGADO) =
            PlanDeFarmeo.noSale(riesgo, true, 450.0, true, TORRE, "el grupo", "Draus", null, pocion, d, enDosTelefonos = enDos)
        assertNull(porQue(false)); assertTrue(porQue(true)!!, "en dos teléfonos, el grupo no va junto a la tienda" in porQue(true)!!)
        assertNull("con pociones de sobra, sale igual", porQue(true, Riesgo.POCIONES))
    }

    // ── El que sigue ──

    @Test fun `cuenta como estan las suyas y que quiere cazar cada una`() {
        val t = Telefono(OtroTelefono.SE_UNE); t.nadaDeAqui()
        Registro.misiones = lista(cazar("m1", OTRO, 1077), entregar("m2")); Registro.piloto.cola += listOf("m1", "m2")
        t.ve(grupo("GrinSluner")); t.contaron(grin(), morde())
        val (draus, sand) = t.lasDeAqui()
        assertEquals(listOf("Draus", "SandSliner"), listOf(draus.nombre, sand.nombre)); assertEquals(listOf(0, 1), listOf(draus.numeros.lugar, sand.numeros.lugar))
        assertEquals(listOf(15, 86, "monge-combo"), draus.numeros.run { listOf(clase, nivel, build) }); assertEquals(listOf(19, 85, "bardo-aspd"), sand.numeros.run { listOf(clase, nivel, build) })
        assertTrue(draus.numeros.conElGrupo && sand.numeros.conElGrupo); assertTrue(sand.numeros.farmarPorConta); assertTrue("HP" !in draus.numeros.parametros)
        // De la cola, lo que hay que cazar; lo que solo se entrega lo hace él.
        assertEquals(listOf(Triple("m1", CazaPedida.Que.MISION, "Cazar en $OTRO")), draus.cazas.map { Triple(it.mision, it.que, it.nombre) })
        assertEquals(OTRO, draus.cazas.single().objetivo.mapa); assertTrue(sand.cazas.isEmpty())
        // Con todo apagado no pide el pase, ni cartas, ni piezas.
        assertFalse(draus.saleAlgo || sand.saleAlgo)
        // Con los números que cuenta sale el mismo luchador que aquí.
        val alla = Acompanante(10).apply { contada(sand, d) }
        assertEquals(t.sand.luchador(d), alla.luchador(d)); assertEquals(t.sand.esApoyoPuro(), alla.esApoyoPuro())
        assertEquals(Registro.luchador(), Acompanante(10).apply { contada(draus, d) }.luchador(d))
    }

    @Test fun `solo vuelve a contar lo que cambio`() {
        val t = Telefono(OtroTelefono.SE_UNE); t.nadaDeAqui()
        t.ve(grupo("GrinSluner")); t.contaron(grin(), morde())
        val dicho = Compartido(); var ahora = System.currentTimeMillis()
        assertEquals(3, dicho.cambios(t.lasDeAqui(ahora)).size); assertTrue(dicho.contado)
        ahora += 3000; assertEquals(emptyList<Any>(), dicho.cambios(t.lasDeAqui(ahora)))
        // Gana zeny y EXP con cada monstruo: eso, cada 30 segundos.
        Registro.aplicar(roidle.nucleo.Evento.Parametro("Zeny", 1_200_500)); Registro.mochila = Registro.mochila + p(501, 0, cantidad = 20)
        ahora += 3000; assertEquals(emptyList<Any>(), dicho.cambios(t.lasDeAqui(ahora)))
        ahora += 30_000; assertEquals(setOf("n", "m"), dicho.cambios(t.lasDeAqui(ahora)).single().getJSONObject("s").keySet())
        // Se pone algo o sube de nivel: ya.
        t.sand.mochila = t.sand.mochila.map { if (it.itemId == 2103) it.copy(refino = 9) else it }
        ahora += 3000; dicho.cambios(t.lasDeAqui(ahora)).single().let { assertEquals("SandSliner", it.getString("q")); assertEquals(setOf("m"), it.getJSONObject("s").keySet()) }
        t.sand.aplicar(roidle.nucleo.Evento.Parametro("Nivel base", 86))
        ahora += 3000; assertEquals(setOf("n"), dicho.cambios(t.lasDeAqui(ahora)).single().getJSONObject("s").keySet())
    }

    @Test fun `pide el pase, las cartas y las piezas de las que los tienen encendidos`() {
        val t = Telefono(OtroTelefono.SE_UNE); t.nadaDeAqui()
        t.ve(grupo("GrinSluner")); t.contaron(grin(), morde())
        Registro.pase = elPase(1077); t.sand.pase = elPase(1002)
        Preferencias.guardarPaseActivo(t.caza, true)
        assertEquals(listOf(1077, 1002), t.lasDeAqui().map { it.pase?.misiones?.single()?.mobId })
        Preferencias.guardarDeCadaUno(t.caza, "SandSliner", "pase", false)
        assertEquals(listOf(1077, null), t.lasDeAqui().map { it.pase?.misiones?.single()?.mobId })
        // Las piezas de su build que le faltan, como las ve su teléfono.
        Preferencias.guardarFarmearEquipo(t.caza, true)
        val piezas = t.lasDeAqui().map { it.piezas }
        assertTrue("$piezas", piezas.all { it != null }); assertTrue(piezas[0]!!.all { it.quien == "Draus" } && piezas[1]!!.all { it.quien == "SandSliner" })
        // El que lleva el grupo no pide: ya lo decide su piloto.
        t.repartir(OtroTelefono.LLEVA); t.caza.llamar("aplicarGrupo"); t.ve(grupo("Draus"))
        assertTrue(t.lasDeAqui().none { it.pideAlgo })
        Registro.pase = null
    }

    @Test fun `cada uno caza a los monstruos de sus piezas en la zona que dijo el otro, y al terminar vuelve a lo suyo`() {
        val t = Telefono(OtroTelefono.SE_UNE); t.nadaDeAqui()
        Registro.config = EditarConfig.evitar(config(), listOf(1002)); Registro.bot = Registro.bot!!.copy(farmarPorConta = true)
        val alla = Enlazados(t, listOf(grin(), morde()))
        // Siguiendo al otro copian la caza de su líder.
        alla.decide(DecisionCompartida()); assertEquals(true, EditarConfig.copiaLaCazaDelLider(t.guardo(t.s)!!))
        Registro.config = EditarConfig.copiarLaCazaDelLider(Registro.config!!, true)
        // Sale a buscar piezas, cada uno en su zona de TORRE: Draus y SandSliner, a los de las suyas.
        val salida = DecisionCompartida("busca equipo en ${d.mapas[TORRE]!!.nombre}", setOf("Draus", "SandSliner"), TORRE, setOf("Draus", "SandSliner"),
            mapOf("Draus" to listOf(1002, 1269), "SandSliner" to listOf(1189)), TORRE, BonoDeDrop.Contados(setOf("draus", "sandsliner", "grinsluner"), setOf("mordeslime")),
            porSuCuenta = true, conObjetivo = true)
        // Entre un pedido y el siguiente pasa medio minuto.
        fun decide(x: DecisionCompartida) {
            (t.caza.leer("pedidosDeCopia") as MutableMap<*, *>).clear(); t.caza.poner("filtroDevueltoEn", 0L)
            listOf("pedidoDeZona", "pedidoDeFiltro").forEach { t.caza.leer(it)!!.poner("ultimo", 0L) }
            alla.decide(x)
        }
        decide(salida)
        assertEquals(TORRE, FarmeoDeEquipo.alSeguir!!.mapa); assertEquals(setOf("Draus", "SandSliner"), FarmeoDeEquipo.alSeguir!!.farmean)
        assertEquals(listOf(1189), FarmeoDeEquipo.filtroDe("SandSliner")); assertTrue(FarmeoDeEquipo.cazaSolo("Draus"))
        // Primero deja de copiar, después su zona y después su lista; lo que ignoraba se guarda.
        t.guardo(t.s)!!.let { assertEquals(false, EditarConfig.copiaLaCazaDelLider(it)); Registro.config = it }
        decide(salida); t.guardo(t.s)!!.let { assertEquals(EditarConfig.FARMAR, EditarConfig.modoNoGrupoDe(it)); Registro.config = it }
        decide(salida); t.guardo(t.s)!!.let { assertEquals(setOf(1002, 1269), EditarConfig.evitadosDe(it).toSet()); Registro.config = it }
        assertEquals(listOf(1002), Preferencias.evitarAntesDeSuZona(t.caza, "Draus")); assertEquals(listOf(1002), t.caza.llamar("evitadosDeSiempre"))
        decide(salida); assertNull("ya está", t.guardo(t.s))
        // Los que pegan usan lo que sube el botín en su salida.
        t.s.poner("mapa", "$TORRE.gat"); t.caza.llamar("marcarBonoDeDrop", t.s); assertTrue(t.s.frenoDelBono.orEmpty(), t.s.quiereBonoDeDrop)
        // Terminó la salida: el grupo va junto otra vez.
        decide(DecisionCompartida()); assertNull(FarmeoDeEquipo.alSeguir)
        val vuelve = generateSequence { decide(DecisionCompartida()); t.guardo(t.s)?.also { Registro.config = it } }.take(4).toList()
        assertTrue("${vuelve.size}", vuelve.isNotEmpty())
        Registro.config!!.let { assertEquals(true, EditarConfig.copiaLaCazaDelLider(it)); assertEquals(EditarConfig.SEGUIR, EditarConfig.modoNoGrupoDe(it)); assertEquals(listOf(1002), EditarConfig.evitadosDe(it)) }
        assertNull(Preferencias.evitarAntesDeSuZona(t.caza, "Draus"))
        t.caza.llamar("marcarBonoDeDrop", t.s); assertFalse(t.s.quiereBonoDeDrop)
    }

    @Test fun `los papeles los reparte el que lleva el grupo, y las misiones dicen cuando se cazan`() {
        val t = Telefono(OtroTelefono.SE_UNE); t.nadaDeAqui()
        Registro.misiones = lista(cazar("m1", OTRO, 1077)); Registro.piloto.cola += "m1"
        val alla = Enlazados(t, listOf(grin(), morde()))
        val papeles = mapOf("Draus" to DecisorDeRoles.Asignacion(Rol.TANQUE, "aguanta", null), "SandSliner" to DecisorDeRoles.Asignacion(Rol.APOYO_ATAQUE, "canta", null),
            "GrinSluner" to DecisorDeRoles.Asignacion(Rol.DISTANCIA, "lejos", null), "MordeSlime" to DecisorDeRoles.Asignacion(Rol.APOYO, "cura", null))
        alla.decide(DecisionCompartida(papeles = papeles))
        Autopiloto.llamar("calcularYa"); assertEquals("", Autopiloto.ultimoError)
        assertEquals(papeles.mapValues { it.value.rol }, Autopiloto.roles.mapValues { it.value.rol })
        t.caza.llamar("pilotear", t.s); assertTrue(t.misiones(), t.misiones().endsWith("cuando le toque (el grupo lo lleva GrinSluner, en el otro teléfono)"))
        alla.decide(DecisionCompartida("hace misiones en ${d.mapas[OTRO]!!.nombre}", papeles = papeles, mision = "m1", misionDe = "Draus"))
        t.caza.llamar("pilotear", t.s); assertTrue(t.misiones(), t.misiones().endsWith("ahora (el grupo lo lleva GrinSluner, en el otro teléfono)"))
        // El otro teléfono lo cuenta como lo que hace el grupo.
        assertTrue(ConOtroTelefono.espera!!, "ahora: hace misiones en" in ConOtroTelefono.espera!!)
    }

    // ── El enlace ──

    private class Wifi(var hay: Boolean = true) : RedLocal {
        override fun difusion(): List<InetAddress> = if (hay) listOf(InetAddress.getByName("127.0.0.1")) else emptyList()
        override fun vecinas(): List<InetAddress> = emptyList()
    }
    private val abiertos = ArrayList<Sincronia>()
    @After fun cerrar() { abiertos.forEach { it.olvidar() }; roidle.caza.Plataforma.redLocal = null }
    private val puertos by lazy { List(2) { DatagramSocket(0) }.map { s -> s.localPort.also { s.close() } } }
    private fun telefono(version: String = "1.385", red: RedLocal = Wifi()) = Sincronia({ red }, puertos, 10) { version }.also { abiertos += it }
    private val codigo = CodigoDelGrupo.Leido("Los Pibes", "445566")
    private fun hasta(que: String, ms: Long = 10_000, listo: () -> Boolean) {
        val fin = System.currentTimeMillis() + ms
        while (!listo()) { if (System.currentTimeMillis() > fin) error("no pasó: $que"); Thread.sleep(15) }
    }

    /** El otro teléfono de [t], enlazado de verdad: lleva el grupo, cuenta [suyas] y lo que decide. */
    private inner class Enlazados(val t: Telefono, val suyas: List<CuentaCompartida>) {
        val otro = telefono()
        private var ahora = 1_000_000L
        private var dice = DecisionCompartida()
        init { t.caza.poner("sincronia", telefono()) }
        /** Decide [x] y el de aquí ya lo sabe: el segundo siguiente de la caza va con eso. */
        fun decide(x: DecisionCompartida) {
            dice = x; val yaIban = ConOtroTelefono.sincronizados
            hasta("sabe lo que decidió") {
                ahora += 3000; otro.tic(codigo, true, ahora, { suyas }) { dice }
                // Lo que hace la caza con lo que llega, solo cuando ya llegó: si no, haría lo de antes.
                (t.caza.leer("sincronia") as Sincronia).run { tic(codigo, false, System.currentTimeMillis(), { t.lasDeAqui() }) { null }; quien != null && suDecision == dice && alla.size == suyas.size }
            }
            t.ve(grupo("GrinSluner")); assertTrue(ConOtroTelefono.sincronizados); if (!yaIban) t.ve(grupo("GrinSluner"))
        }
    }

    @Test fun `los dos telefonos se encuentran, se cuentan sus cuentas y van juntos`() {
        val a = telefono(); val b = telefono(); var ahora = 1_000_000L
        var dice = DecisionCompartida("hace misiones en la Torre"); var suyas = listOf(grin(), morde())
        val deB = listOf(deAlla(0, "Draus", Atributos(85, 70, 15, 15, 35, 1), 6000, 602, listOf(p(1807, 2, 10)), "Monk", "monge-combo", null))
        fun tic() { a.tic(codigo, true, ahora, { suyas }) { dice }; b.tic(codigo, false, ahora, { deB }) { null } }
        tic(); assertEquals(Sincronia.Estado.BUSCA, b.vista.estado); assertNull(b.quien)
        hasta("van juntos") { tic(); a.quien != null && b.quien != null && b.suDecision != null }
        assertEquals(listOf("Draus", "GrinSluner"), listOf(a.quien, b.quien)); assertEquals(Sincronia.Estado.JUNTOS, a.vista.estado); assertEquals("1.385", b.vista.suVersion)
        hasta("sabe de las dos") { tic(); b.alla.size == 2 }
        assertEquals(listOf("GrinSluner", "MordeSlime"), b.alla.map { it.nombre }); assertEquals(suyas[0].numeros, b.alla[0].numeros); assertEquals(dice, b.suDecision)
        // Cambia lo que decide y una cuenta: al otro le llega.
        dice = DecisionCompartida("farmea cartas"); suyas = listOf(grin()); ahora += 3000
        hasta("lo nuevo") { tic(); b.suDecision == dice && b.alla.size == 1 }
        // Se apaga el otro teléfono: sigue con lo último un rato y después, por turnos.
        a.olvidar(); hasta("se cortó") { b.tic(codigo, false, ahora, { deB }) { null }; b.vista.estado == Sincronia.Estado.SE_CORTO }
        assertEquals("GrinSluner", b.quien); assertTrue(b.vista.juntos)
        ahora += Sincronia.AGUANTA_MS; assertTrue(b.tic(codigo, false, ahora, { deB }) { null }); assertNull(b.quien); assertEquals(Sincronia.Estado.NO_APARECE, b.vista.estado)
        // Vuelve: juntos otra vez, y le cuenta todo de nuevo.
        hasta("vuelven") { tic(); a.quien != null && b.quien != null }
        // El grupo ya no va en dos teléfonos.
        assertTrue(a.tic(null, true, ahora, { suyas }) { dice }); assertNull(a.quien); assertEquals(Sincronia.Estado.APAGADA, a.vista.estado)
    }

    @Test fun `si no se pueden sincronizar dice por que`() {
        var ahora = 1_000_000L
        // Sin wifi.
        val solo = telefono(red = Wifi(false)); fun uno() = solo.tic(codigo, true, ahora, { listOf(grin()) }) { null }
        hasta("sin wifi") { uno(); solo.vista.estado == Sincronia.Estado.SIN_WIFI }; assertTrue(solo.vista.problema && "no está en un wifi" in solo.vista.texto)
        solo.olvidar()
        // Los dos crearon el grupo (o los dos se unieron).
        val a = telefono(); val b = telefono()
        fun dos(llevaB: Boolean) { a.tic(codigo, true, ahora, { listOf(grin()) }) { null }; b.tic(codigo, llevaB, ahora, { listOf(morde()) }) { null } }
        hasta("mismo papel") { dos(true); a.vista.estado == Sincronia.Estado.MISMO_PAPEL && b.vista.estado == Sincronia.Estado.MISMO_PAPEL }
        assertNull(a.quien)
        a.olvidar(); b.olvidar()
        // Nadie del otro lado.
        a.tic(codigo, true, ahora, { listOf(grin()) }) { null }; ahora += Sincronia.NO_APARECE_MS; a.tic(codigo, true, ahora, { listOf(grin()) }) { null }
        assertEquals(Sincronia.Estado.NO_APARECE, a.vista.estado); assertTrue(a.vista.texto, "el mismo wifi" in a.vista.texto)
    }

    @Test fun `con el enlace de verdad, las de aqui siguen al otro sin turnos`() {
        val t = Telefono(OtroTelefono.SE_UNE); t.nadaDeAqui()
        val otro = telefono(); val red = Wifi()
        t.caza.poner("sincronia", Sincronia({ red }, puertos, 10) { "1.385" }.also { abiertos += it })
        Registro.misiones = lista(cazar("m1", OTRO, 1077)); Registro.piloto.cola += "m1"
        var ahora = 1_000_000L
        fun pasa(lider: String = "GrinSluner") { otro.tic(codigo, true, ahora, { listOf(grin(), morde()) }) { DecisionCompartida("busca equipo") }; t.ve(grupo(lider), 0) }
        hasta("van juntos") { pasa(); ConOtroTelefono.sincronizados && otro.quien != null && ConOtroTelefono.compartidas.size == 2 }
        assertEquals("Draus", otro.quien); assertEquals(QueLeToca.SEGUIR, ConOtroTelefono.leToca)
        // El otro sabe qué misión quiere Draus.
        hasta("su misión") { pasa(); ahora += 3000; otro.alla.firstOrNull()?.cazas?.singleOrNull()?.mision == "m1" }
        assertTrue(registro(), "Grupo en dos teléfonos: Sincronizados por el wifi" in registro())
        assertTrue(ConOtroTelefono.enPalabras(), "enlace: juntos" in ConOtroTelefono.enPalabras())
        // La corona cae aquí (quien lo lleva se desconectó un momento): no es un turno, se la devuelve.
        t.ve(grupo("Draus")); assertEquals(QueLeToca.DEVOLVER, ConOtroTelefono.leToca)
        assertFalse(registro(), "445566" in registro())
        // Se detiene la caza: el enlace también.
        t.caza.llamar("olvidarElOtroTelefono"); assertFalse(ConOtroTelefono.sincronizados)
        hasta("el otro lo nota") { otro.tic(codigo, true, ahora, { listOf(grin(), morde()) }) { null }; otro.vista.estado == Sincronia.Estado.SE_CORTO }
    }
}
