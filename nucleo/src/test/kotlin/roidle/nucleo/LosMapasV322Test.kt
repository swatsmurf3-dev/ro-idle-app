package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.322, la revisión de errores de los mapas: la salida de farmeo que se cortaba con un mapa mejor a mano, la ruta del grupo que decía
 * «EXP por daño» en todo un tramo donde casi siempre se repartía, y la Torre sin Fin con sus pisos y sus líneas de clase como el cliente.
 */
class LosMapasV322Test {
    private val d = DatosDelJuego.delRecurso()

    @After fun volverALaWiki() { DropsDelServidor.limpiar(); MotorDeCaza.olvidarCalculos() }

    // El Knight 70 de CazaPorSuCuentaV274Test, que busca las Sandalias (2402: los Cocos de Mjolnir, del Campo de Ayothaya…).
    private val pocion = Pociones.de(listOf(504, 503, 505), d)
    private fun pieza(i: Int, id: Int, donde: Long) = EnMochila(i, id, if (donde == 2L) 4 else 5, 1, donde, 4)
    private val eqKnight = listOf(pieza(1, 1463, 0x02L), pieza(2, 2316, 0x10L), pieza(3, 2505, 0x04L))
    private val knight = Luchador.armar(70, Atributos(79, 9, 48, 1, 31, 1), HpDeClase.estimar("Knight", 70, 48).toInt(), emptyMap(), eqKnight, d, "Knight")
    private val habKnight = listOf(56 to 10, 57 to 10, 5 to 10).mapNotNull { (id, n) -> d.habilidad(id, n, "") }
    private val spKnight = SpDeClase.estimar("Knight", 70, 1).toInt()
    private val bKnight = Build("knight", "knight", listOf("Knight"), "", emptyList(), emptyList(),
        equipoCompleto = listOf(EquipoDeFase("prueba", 60, 80, listOf(PiezaDeBuild(RanuraDeBuild.CALZADO, 2402, emptyList(), "")), emptyList())))
    private val integrantes = listOf(PlanDeFarmeo.Integrante("Redingo", knight, "Knight", bKnight, eqKnight, lider = true, habilidades = habKnight,
        spMax = spKnight, pocion = pocion))
    private val grupo = listOf(CazaEnGrupo.Miembro("Redingo", knight, ataca = true, habilidades = habKnight, spMax = spKnight))
    private fun evaluar(actual: String?, calibracion: Double) =
        PlanDeFarmeo.evaluar(integrantes, grupo, PlanDeFarmeo.Modo.GRUPO, botinComun = true, nivelMin = 70, datos = d, catalogo = null,
            expRepartida = true, calibracion = calibracion, actual = actual)

    @Test fun `la salida de farmeo no se corta cuando el mapa de ahora baja del minimo y otro llega`() {
        // El Codex del servidor da las Sandalias a 4 de cada 10.000 (la wiki, 50) y el grupo mata 5,75 veces más lento de lo calculado (la
        // calibración): los mapas quedan cerca de una pieza al día ([PlanDeFarmeo.MINIMO_PIEZAS_HORA] desde la v1.360; hasta la v1.359, una cada
        // 5 h con 1,15), unos arriba y otros abajo.
        val calibracion = 5.75
        val sueltan = d.quienesLoSueltan(2402)
        assertTrue(sueltan.isNotEmpty())
        DropsDelServidor.poner(sueltan.associate { m ->
            m.id to m.dropsWiki.map { (item, ch) -> DropsDelServidor.Drop(item, if (item == 2402) 4 else ch, ch <= 1) }
        }, d)
        MotorDeCaza.olvidarCalculos()
        val sinSalida = evaluar(null, calibracion)
        val mejor = assertNotNull(sinSalida.salida, PlanDeFarmeo.porQueNo(sinSalida, integrantes, d))
        assertTrue(mejor.piezasHora >= PlanDeFarmeo.MINIMO_PIEZAS_HORA)
        println(sinSalida.opciones.sortedByDescending { it.piezasHora }.map { it.mapa to "%.4f".format(it.piezasHora) })
        // El mapa de ahora ya no llega al mínimo y el mejor da menos de 1,5 veces lo suyo. Hasta la v1.321 se quedaba en él, no llegaba y la
        // salida se terminaba («…tiene que dar al menos una pieza cada 5 h»), aunque el mejor sí llegaba; la v1.322 lo mandaba al mejor. Desde la
        // v1.360 sigue en el de ahora: la búsqueda se deja cuando cae la pieza, no porque la cuenta baje un poco. No se corta.
        val bajo = sinSalida.opciones.filter {
            it.piezasHora > 0 && it.piezasHora < PlanDeFarmeo.MINIMO_PIEZAS_HORA && mejor.piezasHora < it.piezasHora * PlanDeFarmeo.CAMBIO
        }
        assertTrue(bajo.isNotEmpty(), "falta un mapa por debajo del mínimo y a menos de 1,5 veces del mejor")
        for (a in bajo) {
            val e = evaluar(a.mapa, calibracion)
            assertEquals(a.mapa, e.salida?.mapa, "desde ${a.mapa} (%.4f por hora): ".format(a.piezasHora) + PlanDeFarmeo.porQueNo(e, integrantes, d))
        }
        // Si el de ahora llega al mínimo, sigue en él mientras el mejor no dé 1,5 veces más (como antes).
        val sigue = sinSalida.opciones.filter {
            it.mapa != mejor.mapa && it.piezasHora >= PlanDeFarmeo.MINIMO_PIEZAS_HORA && mejor.piezasHora < it.piezasHora * PlanDeFarmeo.CAMBIO
        }
        assertTrue(sigue.isNotEmpty())
        for (b in sigue) assertEquals(b.mapa, evaluar(b.mapa, calibracion).salida?.mapa)
    }

    @Test fun `la ruta del grupo no junta lo repartido con lo que va por dano`() {
        // El Knight 49 de RutaDeGrupoTest y un Herrero 16 niveles abajo: al principio la EXP va según el daño (se llevan más de 15); el Herrero
        // sube más rápido y en cuanto se llevan 15 se reparte. Antes los pasos en el mismo mapa iban a un solo tramo con lo del primero: toda
        // la ruta (unas 100 h) decía «EXP por daño».
        val kn = Luchador.armar(49, Atributos(52, 10, 30, 1, 30, 1), 1518, emptyMap(), listOf(EnMochila(1, 1116, 5, 1, 34, 0), EnMochila(2, 2307, 4, 1, 16, 0)), d)
        val herrero = Luchador.armar(33, Atributos(40, 20, 20, 1, 25, 1), 900, emptyMap(), listOf(EnMochila(1, 1354, 5, 1, 34, 0), EnMochila(2, 2307, 4, 1, 16, 0)), d)
        val r = RutaDeGrupo.planear(listOf(
            RutaDeGrupo.Integrante("Spacing", kn, "Swordman", BuildsDePrueba.deLaComunidad("cavaleiro-tyr"), tanque = true),
            RutaDeGrupo.Integrante("Herrero", herrero, "Merchant", BuildsDePrueba.deLaComunidad("ferreiro-zeny")),
        ), d, null, expRepartida = true, calibracion = 1.0, hasta = 60)
        fun diferencia(t: RutaDeGrupo.Tramo, fin: Boolean) = t.niveles.values.map { if (fin) it.second else it.first }.let { it.max() - it.min() }
        println(r.tramos.map { "${it.mapa} ${it.niveles} repartida=${it.repartida} ${"%.1f".format(it.horas)} h" })
        assertFalse(r.tramos.first().repartida, "empiezan 16 niveles aparte")
        assertTrue(r.tramos.last().repartida, "terminan los dos en el 60: ${r.tramos.last()}")
        for (t in r.tramos) {
            // En cada paso la diferencia cambia a lo más en uno: un tramo por daño (todos sus pasos empiezan a más de 15) termina a 15 o más;
            // uno repartido, a 16 o menos.
            if (t.repartida) assertTrue(diferencia(t, false) <= 15 && diferencia(t, true) <= 16, t.toString())
            else assertTrue(diferencia(t, false) > 15 && diferencia(t, true) >= 15, t.toString())
        }
        assertTrue(r.notas.any { it.startsWith("Cuando la diferencia de nivel pasa de 15") })
    }

    // ── La Torre sin Fin ─────────────────────────────────────────────────────────────────────────

    @Test fun `la Torre reconoce sus pisos como el cliente`() {
        // `ehAndarDaTorre` del cliente: 1@tower y 2@tower, con lo que siga a otra «@», con .gat o con .rsw. Antes `1@tower@c1` y `.rsw` no
        // contaban como la Torre (y sí `3@tower`, que el cliente no cuenta).
        for (m in listOf("1@tower", "2@tower", "2@tower.gat", "1@tower.rsw", "1@tower@c1", "2@TOWER@3", " 1@tower "))
            assertTrue(Torre.esMapaDeLaTorre(m), m)
        for (m in listOf("alberta", "tower", "3@tower", "11@tower", "1@towerx", "1@tower.gatx", "prt_fild08"))
            assertFalse(Torre.esMapaDeLaTorre(m), m)
    }

    private val tarde = Instant.parse("2026-12-14T15:00:00Z").toEpochMilli()
    private val mios = listOf("Lider", "Cura", "Alqui", "Sombra")

    /** Un miembro de la ventana de la Torre, como en TorreTest; [clase] null: sin `classeId`. */
    private fun miembro(nombre: String, id: Long, clase: Int?, lider: Boolean = false) =
        JSONObject().put("personagemId", id).put("nome", nombre).put("classe", "x").put("nivel", 60).put("lider", lider)
            .put("gratisDisponivel", true).put("ticketsNaMochila", 0).put("ticketsUsadosNaSemana", 0).put("andarAlcancadoNaSemana", 0)
            .put("nivelMaximoPagavel", 0).put("motivos", JSONArray()).apply { clase?.let { put("classeId", it) } }

    private fun janela(membros: List<JSONObject>): Torre.Janela = Torre.leer(JSONObject().put("v", 1).put("tipo", "janela").put("modo", "todos")
        .put("membros", JSONArray(membros)).put("motivosDoGrupo", JSONArray()).put("corridaEmAndamento", false)
        .put("regras", JSONObject().put("gratisPorDia", 1).put("ticketsPorDia", 2).put("zenyPorDia", 1).put("precoDaEntradaEmZeny", 35_000_000)
            .put("nivelMinimo", 50).put("grupoMaximo", 4).put("serverSave", JSONObject().put("inicio", "10:30").put("fim", "12:00")))
        .toString()) as Torre.Janela

    @Test fun `la Torre no cuenta como una misma linea a los que no se sabe su clase`() {
        // En la ventana, Alqui sin `classeId` y Sombra con -1: el cliente (`repeticoesDoGrupo`) no los cuenta. Antes la app los juntaba como
        // una misma línea, no subía y el líder esperaba de 6 a 24 h para volver a probar.
        val sinClase = janela(listOf(miembro("Lider", 101, 7, lider = true), miembro("Cura", 102, 8), miembro("Alqui", 103, null), miembro("Sombra", 104, -1)))
        assertNull(Torre.motivoParaNoSubir(sinClase, "Lider", mios, tarde, lejos = true)?.texto)
        // Los que sí se sabe, como siempre: el Knight (7) y el Lord Knight (4008) son la misma línea.
        val repetida = janela(listOf(miembro("Lider", 101, 7, lider = true), miembro("Cura", 102, 8), miembro("Alqui", 103, 4008), miembro("Sombra", 104, -1)))
        assertEquals("Lider y Alqui son de la misma línea de clase (en la Torre cuenta como la misma)",
            Torre.motivoParaNoSubir(repetida, "Lider", mios, tarde, lejos = true)?.texto)
        // Lo que revisa la app antes de preguntar: con la clase todavía en -1 (recién conectado), tampoco.
        fun m(nombre: String, yo: Boolean = false, lider: Boolean = false) = MiembroDeGrupo(nombre, "prt_fild08", true, true, lider, yo, 0, 60, 0, 0)
        val g = EstadoDeGrupo(true, true, listOf(m("Lider", yo = true, lider = true), m("Cura"), m("Alqui"), m("Sombra")), null, null)
        val app = mapOf("cura" to Torre.Personaje("Cura", 55, 4009), "alqui" to Torre.Personaje("Alqui", 70, -1), "sombra" to Torre.Personaje("Sombra", 50, -1))
        assertNull(Torre.motivoLocal(g, Torre.Personaje("Lider", 60, 7)) { app[it.lowercase()] })
        assertEquals("Lider y Alqui son de la misma línea de clase (en la Torre cuenta como la misma)",
            Torre.motivoLocal(g, Torre.Personaje("Lider", 60, 7)) { app[it.lowercase()]?.let { p -> if (p.nombre == "Alqui") p.copy(clase = 4008) else p } })
    }
}
