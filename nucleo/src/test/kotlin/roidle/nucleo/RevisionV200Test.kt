package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** v1.200: la revisión a fondo del bot automático (copias que sobran, renacer con faltas, muertes, piloto, compras cortadas). */
class RevisionV200Test {
    private val d = DatosDelJuego.delRecurso()
    private val tyr = d.builds.first { it.id == "cavaleiro-tyr" }
    private fun conFase(vararg piezas: PiezaDeBuild) = tyr.copy(equipoCompleto = listOf(EquipoDeFase("Prueba", 1, 99, piezas.toList(), emptyList())))

    // ── Lo que sobra: otra copia de una pieza puesta ─────────────────────────────────────────────

    @Test fun `otra copia de la pieza de la build que no rinde mas sobra, salvo con mejores runas, refino o cartas`() {
        val build = conFase(PiezaDeBuild(RanuraDeBuild.CALZADO, 2406, emptyList(), "prueba"))
        val puesta = EnMochila(1, 2406, 5, 1, 64L, 0)
        val copia = EnMochila(2, 2406, 5, 1, 0L, 0)
        assertTrue(Sobrante.es(copia, listOf(puesta, copia), d, build))
        // La puesta con una runa y la copia sin nada: la copia rinde menos, sobra.
        val puestaConRuna = puesta.copy(runas = listOf(Runa(20, 3, 2)))
        assertTrue(Sobrante.es(copia, listOf(puestaConRuna, copia), d, build))
        // Con mejores runas que la puesta: se guarda (la revisión del equipo se la pone).
        val mejor = copia.copy(runas = listOf(Runa(20, 3, 2)))
        assertFalse(Sobrante.es(mejor, listOf(puesta, mejor), d, build))
        // Refinada o con cartas, nunca.
        assertFalse(Sobrante.es(copia.copy(refino = 2), listOf(puesta, copia.copy(refino = 2)), d, build))
        assertFalse(Sobrante.es(copia.copy(cartas = listOf(4001)), listOf(puesta, copia.copy(cartas = listOf(4001))), d, build))
        // Sin la pieza de la build puesta (otras botas en el calzado): es la que falta, se guarda.
        val otras = EnMochila(1, 2405, 5, 1, 64L, 0)
        assertFalse(Sobrante.es(copia, listOf(otras, copia), d, build))
    }

    @Test fun `dos accesorios iguales que pide la build no se venden hasta tener los dos`() {
        val acc = d.objetos.first { it.equipo?.let { e -> e.donde == 136 && e.grupo == "Armor" && (e.clases.isEmpty() || "Knight" in e.clases) } == true }.id
        val otro = d.objetos.first { it.id != acc && it.equipo?.let { e -> e.donde == 136 && e.grupo == "Armor" } == true }.id
        val build = conFase(PiezaDeBuild(RanuraDeBuild.ACCESORIO, acc, emptyList(), "a"), PiezaDeBuild(RanuraDeBuild.ACCESORIO, acc, emptyList(), "b"))
        val uno = EnMochila(1, acc, 5, 1, 8L, 0)
        val copia = EnMochila(3, acc, 5, 1, 0L, 0)
        // Uno puesto y otro accesorio en la segunda ranura: la copia es la segunda que pide la build.
        assertFalse(Sobrante.es(copia, listOf(uno, EnMochila(2, otro, 5, 1, 128L, 0), copia), d, build))
        // Los dos puestos: la tercera sobra.
        assertTrue(Sobrante.es(copia, listOf(uno, EnMochila(2, acc, 5, 1, 128L, 0), copia), d, build))
    }

    // ── Compras ya decididas: lo que van a reemplazar no se refina ───────────────────────────────

    @Test fun `la ranura de una compra decidida entra en lo que se va a reemplazar`() {
        val rifle = d.builds.first { it.id == "justiceiro-rifle" }
        val mochila = listOf(
            EnMochila(1, 13152, 4, 1, 34L, 4),      // Ciclón +4 puesto (dos manos)
            EnMochila(2, 2220, 5, 1, 256L, 0),      // Sombrero puesto
            EnMochila(4, 2301, 5, 1, 16L, 0),       // Camisa de Algodón puesta: la armadura de la build la reemplaza
        )
        val r = EquipoDeBuild.revisar(rifle, 27, "Gunslinger", mochila, d)!!
        val armadura = r.lineas.first { it.ranura == RanuraDeBuild.ARMADURA }
        assertEquals(EquipoDeBuild.Estado.COMPRAR, armadura.estado, armadura.texto)
        assertFalse(armadura.vacia)
        assertEquals(0L, EquipoDeBuild.preparacion(r, d).reemplazar and 16L)
        assertEquals(16L, EquipoDeBuild.preparacion(r, d) { it.ranura == RanuraDeBuild.ARMADURA }.reemplazar and 16L)
    }

    @Test fun `una compra cortada queda fallida`() {
        val tienda = Tienda("shop-11", "Maestro de los Consumibles", "Mestre dos Consumíveis", "prontera", 156, 195, mapOf(501 to 15))
        val m = MandadoDeTienda(tienda, venderEsto = { false }, comprar = emptyList(), topeDeGasto = 0, volverA = null, configAlVolver = null)
        assertFalse(m.terminado)
        m.cortar()
        assertEquals(MandadoDeTienda.Fase.FALLO, m.fase)
        assertTrue(m.terminado)
    }

    // ── Muertes por mapa ──────────────────────────────────────────────────────────────────────

    @Test fun `una muerte sola no cambia la eleccion y otro principal olvida las muertes pero no lo medido`() {
        val m = MemoriaDeMapas()
        m.horasCazando("pay_fild04", 120.0)
        m.murio("pay_fild04")
        assertEquals(0.005, m.muertesParaElegir("pay_fild04", 0.005), 1e-9)
        m.murio("pay_fild04")
        assertTrue(m.muertesParaElegir("pay_fild04", 0.005) > EleccionDeMapa.TOPE_MUERTES)
        assertEquals(0.005, m.muertesParaElegir("otro_mapa", 0.005), 1e-9)
        m.medirExtra("pay_fild04", MemoriaDeMapas.Medida.EXP, 2.0, 1.0)
        m.olvidarMuertes()
        assertEquals(0.005, m.muertesParaElegir("pay_fild04", 0.005), 1e-9)
        assertEquals(0.0, m.de("pay_fild04")!!.horas, 1e-9)
        assertEquals(1, m.factor("pay_fild04", MemoriaDeMapas.Medida.EXP).second)
    }

    // ── Renacimiento ───────────────────────────────────────────────────────────────────────────

    private fun marcoRenacer(estado: String, faltas: String) = MarcoDeClase.leer(JSONObject("""
        {"v":1,"tipo":"marco","troca":{"id":"renascimento","estado":"$estado","titulo":"Renascimento","renascer":true,"faltas":[$faltas],
          "ofertas":[{"classe":"Novice_High","nomePt":"Aprendiz T","mestre":"Valquíria","cidade":"Valhalla","mapa":"valkyrie","viagem":"valquiria"}]},
         "provas":[],"caminho":[]}"""))

    @Test fun `renacer disponible con faltas espera y la ultima clase es la del final del camino`() {
        // El juego la marca «disponivel» con faltas y esconde el botón de ir: antes la app iba igual y fallaba cada 10 min.
        val p = PlanDeClase.decidir(tyr, true, "Knight", 50, 99, marcoRenacer("disponivel", "\"Desmonte do Peco Peco\""), d.clases)
        assertTrue(p is PasoDeClase.Esperar && "Peco" in p.texto, p.toString())
        // Sin faltas, va.
        assertTrue(PlanDeClase.decidir(tyr, true, "Knight", 50, 99, marcoRenacer("disponivel", ""), d.clases) is PasoDeClase.IrAlMestre)
        assertTrue(PlanDeClase.esLaUltima(tyr, "Lord_Knight"))
        assertFalse(PlanDeClase.esLaUltima(tyr, "Knight"))
        assertFalse(PlanDeClase.esLaUltima(null, "Lord_Knight"))
    }

    @Test fun `la Valquiria se contesta aunque avise que pierde los niveles o nombre las trascendidas`() {
        val objetivo = listOf("Aprendiz T", "Novice High", "Renascer", "Renascimento", "Rebirth", "Reborn")
        val otras = listOf("Lorde", "Paladino", "Mestre", "Professor", "Criador")
        assertEquals(1, MandadoDeClase.opcion("Sim:Não", objetivo, otras,
            listOf("Ao renascer você perderá seus níveis; tudo reinicia no nível 1. Deseja renascer?"), renacer = true))
        assertEquals(1, MandadoDeClase.opcion("Sim:Não", objetivo, otras, listOf("Depois você poderá ser Lorde ou Paladino. Quer o Renascimento?"), renacer = true))
        assertEquals(1, MandadoDeClase.opcion("Sim:Não", objetivo, otras, listOf("Você já é um mestre na sua classe. Quer continuar?"), renacer = true))
        // Otra clase sin hablar de renacer, o cancelar: no.
        assertNull(MandadoDeClase.opcion("Sim:Não", objetivo, otras, listOf("Quer ser Paladino agora?"), renacer = true))
        assertNull(MandadoDeClase.opcion("Sim:Não", objetivo, otras, listOf("Quer cancelar o renascimento?"), renacer = true))
        // Fuera del renacimiento, «perder» sigue frenando.
        assertNull(MandadoDeClase.opcion("Sim:Não", listOf("Cavaleiro"), listOf("Templário"), listOf("Você vai perder a prova?")))
    }

    // ── Piloto de misiones: dónde juntar un objeto ────────────────────────────────────────────────

    @Test fun `el piloto junta el objeto donde cae a buen ritmo y entre esos el mapa mas tranquilo`() {
        fun mapa(id: String, nivel: Double, mob: Int) = MapaDelCatalogo(id, id, "r", 1, nivel.toInt(), nivel, nivel.toInt() + 5,
            listOf(MonstruoDelMapa(mob, "m$mob", listOf(909))), 0.0, 0.0, false)
        val mapas = listOf(mapa("alto", 30.0, 3), mapa("medio", 20.0, 2), mapa("bajo", 10.0, 1))
        val antes = PilotoDeMisiones.probabilidadDeDrop
        try {
            PilotoDeMisiones.probabilidadDeDrop = null
            assertEquals("bajo", PilotoDeMisiones.mapaParaJuntar(mapas, 909)?.id)
            // 0,01 % en el bajo, 50 % en el medio, 40 % en el alto: el medio.
            PilotoDeMisiones.probabilidadDeDrop = { mob, _ -> when (mob) { 1 -> 0.0001; 2 -> 0.5; else -> 0.4 } }
            assertEquals("medio", PilotoDeMisiones.mapaParaJuntar(mapas, 909)?.id)
            // Parecidas (30 % y 50 %): el más tranquilo.
            PilotoDeMisiones.probabilidadDeDrop = { mob, _ -> when (mob) { 1 -> 0.3; 2 -> 0.5; else -> 0.1 } }
            assertEquals("bajo", PilotoDeMisiones.mapaParaJuntar(mapas, 909)?.id)
            // Sin dato de nadie: como antes.
            PilotoDeMisiones.probabilidadDeDrop = { _, _ -> 0.0 }
            assertEquals("bajo", PilotoDeMisiones.mapaParaJuntar(mapas, 909)?.id)
        } finally { PilotoDeMisiones.probabilidadDeDrop = antes }
    }

    // ── Grupo: los que cazan aparte por el nivel, la corona y la llamada ─────────────────────────

    @Test fun `el que quedo muy por encima de la principal renacida caza aparte hasta que ella se acerque`() {
        assertTrue(ApoyoAtrasado.adelantado(false, 60, 25))   // 35 por encima: aparte
        assertFalse(ApoyoAtrasado.adelantado(false, 50, 25))  // 25: con el grupo
        assertTrue(ApoyoAtrasado.adelantado(true, 40, 25))    // ya aparte: sigue hasta quedar a 14 o menos (v1.244; antes 12)
        assertFalse(ApoyoAtrasado.adelantado(true, 37, 25))
        assertTrue(ApoyoAtrasado.adelantado(true, 0, 25)); assertFalse(ApoyoAtrasado.adelantado(false, 60, 0)) // sin niveles: como estaba
    }

    @Test fun `el que caza aparte sale del grupo y el lider no lo invita, no lo llama ni lo cuenta para repartir`() {
        val cfg = ConfigDeGrupo(true, "Spacing", setOf("Spacing", "Herrerito", "Cura"), expRepartida = true, aparte = setOf("Cura"))
        val lider = MiembroDeGrupo("Spacing", "pay_dun00", true, true, true, false, cuenta = 1, nivel = 70)
        val cura = MiembroDeGrupo("Cura", "prt_fild08", true, true, false, true, cuenta = 3, nivel = 20)
        // Cura, dentro del grupo: sale (una vez por minuto) y no se va con el líder.
        val c = CoordinadorDeGrupo(cfg)
        val a = c.tic(1_000_000, "Cura", "prt_fild08", EstadoDeGrupo(true, false, listOf(lider, cura), 1, 1), false)
        assertTrue(a.any { it is CoordinadorDeGrupo.Accion.SalirDelGrupo }, a.toString())
        assertTrue(a.none { it is CoordinadorDeGrupo.Accion.IrAlLider || it is CoordinadorDeGrupo.Accion.ViajarAlLider }, a.toString())
        assertTrue(c.tic(1_030_000, "Cura", "prt_fild08", EstadoDeGrupo(true, false, listOf(lider, cura), 1, 1), false).none { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
        // Con la corona (el juego se la dio): también sale, y así pasa al siguiente; no se la queda esperando.
        val conCorona = CoordinadorDeGrupo(cfg).tic(1_000_000, "Cura", "prt_fild08", EstadoDeGrupo(true, true, listOf(lider.copy(lider = false), cura.copy(lider = true)), 1, 1), false)
        assertTrue(conCorona.any { it is CoordinadorDeGrupo.Accion.SalirDelGrupo }, conCorona.toString())
        // Fuera del grupo no hace nada, no acepta la invitación y a la llamada contesta que no (callar es ir).
        val fuera = CoordinadorDeGrupo(cfg).tic(1_000_000, "Cura", "prt_fild08", EstadoDeGrupo(false, false, emptyList(), null, null), false)
        assertTrue(fuera.all { it == CoordinadorDeGrupo.Accion.PedirEstado }, fuera.toString())
        assertFalse(CoordinadorDeGrupo(cfg).aceptarInvitacion("RO Idle Spacing", "Cura"))
        assertEquals("cazo aparte por el nivel", CoordinadorDeGrupo(cfg).contestarLlamada("""{"fase":"aberto","pedido":3,"lider":"Spacing","mapa":"pay_dun00"}""", "Cura")?.noVoy)
        // El líder: no lo invita, no lo llama aunque siga en el grupo en otro mapa, y pide la EXP repartida (Cura está 50 abajo, pero aparte).
        val yo = lider.copy(yo = true); val herrerito = MiembroDeGrupo("Herrerito", "pay_dun00", true, true, false, false, cuenta = 2, nivel = 65)
        val l = CoordinadorDeGrupo(cfg).tic(1_000_000, "Spacing", "pay_dun00", EstadoDeGrupo(true, true, listOf(yo, herrerito), 0, 1, llamaAlViajar = false), false)
        assertTrue(l.none { it is CoordinadorDeGrupo.Accion.Invitar }, l.toString())
        assertTrue(l.contains(CoordinadorDeGrupo.Accion.ReglaExp(true)), l.toString())
        val l2 = CoordinadorDeGrupo(cfg).tic(1_000_000, "Spacing", "pay_dun00", EstadoDeGrupo(true, true, listOf(yo, herrerito, cura.copy(yo = false)), 1, 1, llamaAlViajar = false), false)
        assertTrue(l2.none { it == CoordinadorDeGrupo.Accion.Llamar }, l2.toString())
    }

    @Test fun `solo se va con la llamada de su lider y a las demas contesta que no`() {
        val cfg = ConfigDeGrupo(true, "Spacing", setOf("Spacing", "Herrerito", "Cura"))
        val c = CoordinadorDeGrupo(cfg)
        assertNull(c.contestarLlamada("""{"fase":"aberto","pedido":4,"lider":"Spacing","mapa":"pay_dun00"}""", "Cura")?.noVoy)
        // La corona cayó en Herrerito: su llamada no arrastra a los demás, ni al líder elegido.
        assertEquals("Herrerito no es tu líder (Spacing)", c.contestarLlamada("""{"fase":"aberto","pedido":5,"lider":"Herrerito","mapa":"prt_fild01"}""", "Cura")?.noVoy)
        assertEquals("el líder que elegiste soy yo", c.contestarLlamada("""{"fase":"aberto","pedido":6,"lider":"Herrerito","mapa":"prt_fild01"}""", "Spacing")?.noVoy)
        // Sin pedido o ya cerrada: no hay nada que contestar.
        assertNull(c.contestarLlamada("""{"fase":"aberto","lider":"Spacing","mapa":"x"}""", "Cura"))
    }

    // ── Refino: lo que cobra de verdad la forja y su tasa ────────────────────────────────────────

    @Test fun `el plan de refino usa lo que cobra de verdad la forja`() {
        val antes = RefinoServidor.tasasTexto()
        try {
            // Zapatos +4 puestos y 10 Elunium: la guía planea +4 → +5.
            val zapatos = EnMochila(1, 2403, 5, 1, 64L, 4)
            val m = listOf(zapatos, EnMochila(3, 985, 3, 10, 0L, 0))
            val guia = PlanDeRefino.evaluar(m, d, 100_000, 0, false).single { it.indice == 1 }
            // La forja cobra 2 por intento y 7.000 z. Con el paso de la guía, «coste o material distinto»: antes, cada hora un viaje así.
            val ficha = RefinoServidor.Ficha(1, 2403, 4, "pode", 985, 2, 10, 7_000, 6000, null, null, 100_000, false)
            RefinoServidor.anotarTasa(ficha)
            val quitada = zapatos.copy(puesto = 0L)
            assertEquals("coste o material distinto", RefinoServidor.impedimento(ficha, guia, quitada, m, 100_000, 0))
            // Ahora el plan pide lo del servidor y la forja ya no se rechaza.
            val visto = PlanDeRefino.evaluar(m, d, 100_000, 0, false).single { it.indice == 1 }
            assertEquals(2, visto.paso.porIntento); assertEquals(7_000, visto.paso.zeny); assertEquals(guia.paso.material, visto.paso.material)
            assertNull(RefinoServidor.impedimento(ficha, visto, quitada, m, 100_000, 0))
        } finally { RefinoServidor.olvidarTasas(); RefinoServidor.cargarTasas(antes) }
    }

    @Test fun `la revision no prepara una pieza con un paso que la forja dio por debajo del 100 por ciento`() {
        val antes = RefinoServidor.tasasTexto()
        try {
            // Como la prueba de la v1.184: Zapatos +4 puestos y las Botas de la build en la mochila, que refinadas los superan.
            val build = conFase(PiezaDeBuild(RanuraDeBuild.CALZADO, 2405, emptyList(), "prueba"))
            val m = listOf(EnMochila(1, 2403, 5, 1, 64L, 4), EnMochila(2, 2405, 5, 1, 0L, 0), EnMochila(3, 985, 3, 10, 0L, 0))
            fun calzado() = EquipoDeBuild.revisar(build, 20, "Swordman", m, d)!!.lineas.first { it.ranura == RanuraDeBuild.CALZADO }
            assertEquals(EquipoDeBuild.Estado.PREPARAR, calzado().estado)
            // La forja dijo 90 % para las Botas de +0 a +1: ese paso no es seguro y no se cuenta con él (antes quedaba «para preparar»
            // y la forja, que solo sube la de la mochila con pasos seguros, nunca la refinaba).
            RefinoServidor.anotarTasa(RefinoServidor.Ficha(2, 2405, 0, "pode", 985, 1, 10, 2_000, 9000, null, null, 100_000, false))
            assertEquals(EquipoDeBuild.Estado.SE_QUEDA, calzado().estado, calzado().texto)
        } finally { RefinoServidor.olvidarTasas(); RefinoServidor.cargarTasas(antes) }
    }
}
