package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.304 (Angel, con el informe de sus cuatro personajes en Glast Heim: «¿Está funcionando bien?»): lo que el informe mostró mal. El golpe
 * básico del Monje medido contra uno calculado con la Golpe Trifecta Furiosa adentro («×0,64, medido 284 contra 898»), las flechas por
 * hora contadas con los golpes de cada monstruo sin la habilidad (6.325 por hora contra unas 1.000 de verdad) y la Trampa Congelante en
 * la lista de ataques de un Cazador sin ninguna Trampa.
 */
class ArreglosDelInformeV304Test {
    private val d = DatosDelJuego.delRecurso()
    private val t = d.combate!!
    private val mapa = "gl_step"
    private val arco = d.objetos.first { it.equipo?.armaTipo == "Bow" }.id
    private val instrumento = d.objetos.first { it.equipo?.armaTipo == "Musical" }.id

    private fun luchador(clase: String, nivel: Int, atr: Atributos, arma: Int, refino: Int = 0) =
        Luchador.armar(nivel, atr, 5000, emptyMap(), listOf(EnMochila(1, arma, 5, 1, 0x02, refino)), d, clase, sumarEquipo = true)

    private fun basicoMedido(dano: Long, impactos: Long) = AjusteMedido.totales(JSONObject().put("filas", JSONArray().put(JSONObject()
        .put("mapa", mapa).put("id", 0).put("sentido", "ataque básico propio").put("dano", dano).put("impactos", impactos))), mapa)

    // ── El golpe básico del Monje ───────────────────────────────────────────────────────────────

    @Test fun elGolpeBasicoMedidoSeComparaConElGolpeNormalSinLaTrifecta() {
        // Draus: Monje 57 con la Maza del Edén II +5 y la Golpe Trifecta Furiosa Nv 4 (sale en el 70 % de los golpes).
        val monje = Maestrias.aplicar(luchador("Monk", 57, Atributos(60, 41, 10, 1, 31, 1), 16005, 5), mapOf(Maestrias.TRIPLE to 4), emptySet(), d)
        assertNotNull(monje.tripleAtaque)
        assertEquals(0.7, monje.probTriple, 1e-9)
        val normal = monje.copy(tripleAtaque = null, probTriple = 0.0)
        // La pelea sí cuenta la Trifecta: más daño por golpe que el golpe normal.
        val m = d.monstruos.getValue(d.mapas.getValue(mapa).spawn.maxBy { it.second }.first)
        assertTrue(MotorDeCaza.pelea(monje, m, t, 1.0, 100) { 0 }.danoPorGolpe > MotorDeCaza.pelea(normal, m, t, 1.0, 100) { 0 }.danoPorGolpe * 1.5)
        // Lo medido son solo los golpes normales (la Trifecta llega aparte, como #263): se compara con el golpe normal.
        val calculado = AjusteMedido.factores(monje, emptyList(), basicoMedido(1_000_000, 1000), mapa, d).single().calculado
        assertEquals(AjusteMedido.factores(normal, emptyList(), basicoMedido(1_000_000, 1000), mapa, d).single().calculado, calculado, 1e-9)
        // Midiendo lo mismo que el golpe normal calculado, el factor queda en 1 (antes bajaba hacia 0,5).
        val f = AjusteMedido.factores(monje, emptyList(), basicoMedido((calculado * 1000).toLong(), 1000), mapa, d).single()
        assertEquals(AjusteMedido.BASICO, f.skill)
        assertEquals(1.0, f.factor, 0.01)
    }

    // ── Las flechas por hora ───────────────────────────────────────────────────────────────────

    /** Lo de antes: los golpes normales que pide cada monstruo sin la habilidad, por los monstruos por hora con ella. */
    private fun comoAntes(r: Rendimiento) = r.abatesHora * maxOf(1.0, r.peleas.sumOf { it.golpes } / r.peleas.size)

    @Test fun lasFlechasPorHoraSonLosGolpesNormalesMasLosUsosDeLaHabilidad() {
        val cazador = luchador("Hunter", 75, Atributos(1, 80, 10, 20, 70, 1), arco)
        val r = assertNotNull(MotorDeCaza.rendimiento(mapa, cazador, d, null, habilidades = listOf(d.habilidad(46, 10, "Disparo Doble")!!), spMax = 600))
        val e = assertNotNull(r.estrategia)
        assertTrue(e.usarHabilidades && e.habilidad?.id == 46, e.toString())
        // Con la habilidad, menos golpes normales por pelea y un Disparo Doble (1 flecha) por uso.
        assertTrue(r.peleas.all { it.usos > 0 && it.basicos < it.golpes }, r.peleas.toString())
        val porPelea = r.peleas.sumOf { it.basicos + it.usos } / r.peleas.size
        assertEquals(r.abatesHora / r.abatesPorPelea * porPelea, Municion.tirosHora(r, "Bow"), 1e-6)
        assertTrue(Municion.tirosHora(r, "Bow") < comoAntes(r) * 0.8, "${Municion.tirosHora(r, "Bow")} contra ${comoAntes(r)}")
        // Sin habilidad, como siempre: un tiro por golpe.
        val solo = assertNotNull(MotorDeCaza.rendimiento(mapa, cazador, d, null))
        assertEquals(comoAntes(solo), Municion.tirosHora(solo, "Bow"), 1e-6)
    }

    @Test fun dondeLaHabilidadNoHiereSoloCuentanLosGolpesNormales() {
        // En gl_sew01 el Whisper es un fantasma: la Lluvia de Flechas no lo hiere. Antes de corregirlo, 0 × ∞ daba NaN en 16 mapas y el
        // cálculo caía a 600 por hora.
        val cazador = luchador("Hunter", 75, Atributos(1, 80, 10, 20, 70, 1), arco)
        val habilidades = listOf(d.habilidad(46, 10, "Disparo Doble")!!, d.habilidad(47, 10, "Lluvia de Flechas")!!)
        val r = assertNotNull(MotorDeCaza.rendimiento("gl_sew01", cazador, d, null, habilidades = habilidades, spMax = 600, saltarInmunes = false))
        assertTrue(r.estrategia?.usarHabilidades == true, r.estrategia.toString())
        assertTrue(r.peleas.all { it.usos.isFinite() && it.basicos.isFinite() }, r.peleas.map { it.monstruo.nombre to it.usos }.toString())
        val fantasma = r.peleas.first { it.monstruo.nombre == "Whisper" }
        assertEquals(0.0, fantasma.usos)
        assertEquals(fantasma.golpes, fantasma.basicos)
        val tiros = Municion.tirosHora(r, "Bow")
        assertTrue(tiros.isFinite() && tiros > 0, tiros.toString())
        // Desde la v1.356, cazando solo, el bot lo deja y busca otro (sin flecha con elemento no le hace nada): la cuenta ya no se para con él.
        val solo = assertNotNull(MotorDeCaza.rendimiento("gl_sew01", cazador, d, null, habilidades = habilidades, spMax = 600))
        assertTrue(solo.peleas.isNotEmpty() && solo.peleas.none { it.monstruo.nombre == "Whisper" })
        assertTrue(solo.notas.any { "No le haces daño a Whisper con lo que llevas: el bot busca otro." in it }, solo.notas.toString())
        assertTrue(solo.expHora > r.expHora)
        // En ningún mapa sale NaN.
        val sinNumero = d.mapas.keys.filter { m ->
            MotorDeCaza.rendimiento(m, cazador, d, null, habilidades = habilidades, spMax = 600)?.let { !Municion.tirosHora(it, "Bow").isFinite() } == true
        }
        assertEquals(emptyList(), sinNumero)
    }

    @Test fun conInstrumentoSoloGastaFlechaElAtaqueMusical() {
        val bardo = luchador("Bard", 59, Atributos(1, 60, 10, 30, 50, 1), instrumento)
        val r = assertNotNull(MotorDeCaza.rendimiento(mapa, bardo, d, null, habilidades = listOf(d.habilidad(316, 5, "Ataque Musical")!!), spMax = 500))
        assertEquals(316, r.estrategia?.takeIf { it.usarHabilidades }?.habilidad?.id)
        val usos = r.peleas.sumOf { it.usos } / r.peleas.size
        assertEquals(r.abatesHora / r.abatesPorPelea * usos, Municion.tirosHora(r, "Musical"), 1e-6)
        // El golpe normal con instrumento no gasta flecha: antes se contaban todos (SandSliner, 5.205 por hora contra unas 1.100).
        assertTrue(Municion.tirosHora(r, "Musical") < comoAntes(r) * 0.2, "${Municion.tirosHora(r, "Musical")} contra ${comoAntes(r)}")
        // Sin la habilidad, con instrumento no gasta ninguna.
        assertEquals(0.0, Municion.tirosHora(MotorDeCaza.rendimiento(mapa, bardo, d, null), "Musical"))
    }

    @Test fun cadaUsoGastaLaMunicionQueDiceElMotor() {
        fun h(id: Int, nivel: Int, clave: String) = HabilidadOfensiva(id, clave, nivel, 10, 1.0, false, null, 0.0, 0.0, clave = clave)
        assertEquals(1, Municion.porUso(d.habilidad(46, 10, "Disparo Doble")!!))
        assertEquals(1, Municion.porUso(d.habilidad(316, 5, "Ataque Musical")!!))
        assertEquals(5, Municion.porUso(h(515, 10, "GS_RAPIDSHOWER")))
        assertEquals(10, Municion.porUso(h(516, 10, "GS_DESPERADO")))
        assertEquals(4, Municion.porUso(h(519, 3, "GS_FULLBUSTER")))
        // Sin clave, por el id.
        assertEquals(1, Municion.porUso(h(47, 10, "")))
        // Las trampas gastan Trampa, no flechas.
        assertEquals(0, Municion.porUso(d.habilidad(121, 1, "Trampa Congelante")!!))
    }

    // ── Lo que gasta un objeto que no lleva ────────────────────────────────────────────────────

    @Test fun laTrampaCongelanteSinTrampaNoVaEnLaListaDeAtaques() {
        val cazador = luchador("Hunter", 75, Atributos(1, 80, 10, 20, 70, 1), arco)
        val doble = d.habilidad(46, 10, "Disparo Doble")!!
        val trampa = d.habilidad(121, 1, "Trampa Congelante")!!
        val p = PerfilDeCombate("GrinSluner", 11, 75, cazador.atributos, 5000, "Bow", mapOf(46 to 10, 121 to 1))
        // Con Trampa en la mochila, va de respaldo de otro elemento en la lista general (lo que se vio en GrinSluner).
        val con = assertNotNull(HabilidadesPorMonstruo.elegir(mapa, cazador, d, null, emptySet(), listOf(doble, trampa), 600, perfil = p))
        assertEquals(listOf(46, 121), con.general.map { it.id })
        // Sin ninguna Trampa no sale: ni en la lista general ni contra un monstruo.
        val sinTrampa = p.copy(sinObjeto = mapOf(121 to "Trampa"))
        assertFalse(HabilidadesPorMonstruo.permitida(trampa, "Bow", sinTrampa))
        assertEquals("gasta Trampa y no lleva", HabilidadesPorMonstruo.porQueNo(trampa, "Bow", sinTrampa))
        val sin = assertNotNull(HabilidadesPorMonstruo.elegir(mapa, cazador, d, null, emptySet(), listOf(doble, trampa), 600, perfil = sinTrampa))
        assertEquals(listOf(46), sin.general.map { it.id })
        assertTrue(sin.porMonstruo.values.none { it?.id == 121 })
        assertTrue(HabilidadesPorMonstruo.permitida(doble, "Bow", sinTrampa))
    }

    @Test fun laBarreraDeProteccionSinGemaAzulNoVaDeApoyo() {
        // MordeSlime: el juego anuncia la Barrera de Protección como buff; sin Gema Azul el servidor no la deja salir.
        val p = PerfilDeCombate("MordeSlime", 8, 75, Atributos(1, 1, 30, 80, 30, 1), 4000, "Mace", mapOf(12 to 1, 34 to 10),
            apoyosDelJuego = mapOf(12 to ("buff" to false), 34 to ("buff" to true)))
        assertEquals(listOf(34, 12), ConfigDeRol.apoyos(p, Rol.APOYO, true, false).map { it.getInt("skillId") })
        assertEquals(listOf(34), ConfigDeRol.apoyos(p.copy(sinObjeto = mapOf(12 to "Gema Azul")), Rol.APOYO, true, false).map { it.getInt("skillId") })
    }
}
