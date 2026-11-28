package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * La revisión del autopiloto de la principal (v1.172). Las pruebas del grupo que no vuelve a explorar, de las horas que se olvidan,
 * de la firma con pociones y del umbral fallan con el código de antes; la del tope tras morir y la del papel de un apoyo que caza
 * solo dejan fijo lo que usan esos arreglos de la app.
 */
class AutopilotoRevisionV172Test {

    // ── El grupo no vuelve a explorar lo que ya midió ─────────────────────────────────────────────────────────────────────

    private val historial = HistorialRendimiento()
    private var reloj = 0L

    /** [minutos] de caza de la corriente [nombre] con [perfil] en [mapa]: una muestra por minuto, 20 abates cada una. */
    private fun cazar(nombre: String, perfil: String, mapa: String, minutos: Int) {
        reloj += 200_000 // una pausa: la ventana anterior no se une con esta
        var abates = 0L
        historial.capturar(nombre, perfil, nombre, mapa, reloj, HistorialRendimiento.Captura(0, 0, 0, 0, abates, 0, 0, 0))
        repeat(minutos) {
            reloj += 60_000; abates += 20
            assertTrue(historial.capturar(nombre, perfil, nombre, mapa, reloj, HistorialRendimiento.Captura(0, 0, 0, 0, abates, 0, 0, 0)))
        }
    }

    @Test
    fun `en grupo un mapa medido con otro perfil cuenta como probado y no se explora otra vez`() {
        val grupo = HistorialRendimiento.GRUPO
        // El grupo midió «a» con su perfil de antes (P1); subió de nivel (P2) y ahora caza en «b».
        cazar(grupo, "P1", "a", 12)
        cazar(grupo, "P2", "b", 12)
        val a = historial.creencia("P2", "a", 1200.0, corriente = grupo)
        assertEquals(2, a.muestras)          // 12 min = 2 ventanas de 5 min, aunque fueran con P1
        assertEquals(1.0, a.ratio, 1e-9)     // el ajuste no pasa de un perfil a otro
        assertEquals(0, historial.creencia("P2", "a", 1200.0).muestras) // sin corriente, como antes: solo el perfil exacto
        fun opciones(corriente: String?) = listOf(
            EleccionDeMapa.Opcion("a", 105.0, historial.creencia("P2", "a", 1200.0, corriente), 0, 0.0),
            EleccionDeMapa.Opcion("b", 100.0, historial.creencia("P2", "b", 1200.0, corriente), 0, 0.0),
        )
        // Ahora: «a» ya se probó y no gana por más del 15 %: se queda en «b».
        val d = assertNotNull(EleccionDeMapa.decidir(opciones(grupo), "b"))
        assertEquals("b", d.mapa); assertFalse(d.explorar)
        // Antes (solo el perfil exacto): «a» quedaba «sin medir», parecía rendir un 42 % más y se exploraba.
        val antes = assertNotNull(EleccionDeMapa.decidir(opciones(null), "b"))
        assertEquals("a", antes.mapa); assertTrue(antes.explorar)
        // Lo que cazó la principal sola (otra corriente) no cuenta como probado por el grupo.
        cazar("Ana", "Ana-solo", "c", 12)
        assertEquals(0, historial.creencia("P2", "c", 1200.0, corriente = grupo).muestras)
    }

    // ── Las muertes por hora miran las horas recientes ───────────────────────────────────────────────────────────────────

    @Test
    fun `dos muertes recientes en un mapa de muchas horas lo descartan`() {
        val m = MemoriaDeMapas()
        repeat(100 * 12) { m.horasCazando("largo", 5.0) } // 100 h cazando ahí
        assertTrue(m.de("largo")!!.horas <= MemoriaDeMapas.HORAS_MAX + 0.1, "${m.de("largo")!!.horas}")
        // Dos muertes en la última hora. Antes: 2 / (100 + 2) < 0,02 y el mapa seguía «seguro».
        m.murio("largo"); repeat(6) { m.horasCazando("largo", 5.0) }
        m.murio("largo"); repeat(6) { m.horasCazando("largo", 5.0) }
        val porHora = m.muertesPorHora("largo", 0.0)
        assertTrue(porHora > EleccionDeMapa.TOPE_MUERTES, "$porHora")
        val sinDuda = MemoriaDeMapas.Creencia(1.0, 0.0, 2)
        val d = assertNotNull(EleccionDeMapa.decidir(listOf(
            EleccionDeMapa.Opcion("largo", 100.0, sinDuda, 0, porHora),
            EleccionDeMapa.Opcion("otro", 80.0, sinDuda, 0, 0.0),
        ), "largo"))
        assertEquals("otro", d.mapa)
        // Al revivir se cambia con el mismo tope con que la elección lo descarta.
        assertTrue(m.peligroso("largo", 0.0))
    }

    @Test
    fun `tras morir se cambia de mapa con el mismo tope que usa la elección`() {
        val m = MemoriaDeMapas()
        m.murio("x")
        assertFalse(m.peligroso("x", 0.0))          // una sola muerte: se vuelve al mismo
        m.murio("x")
        assertTrue(m.peligroso("x", 0.0))           // dos seguidas: a uno más seguro
        assertFalse(m.peligroso("desconocido", 0.0))
        // La elección descarta por encima del mismo tope.
        val sinDuda = MemoriaDeMapas.Creencia(1.0, 0.0, 2)
        assertEquals(null, EleccionDeMapa.decidir(listOf(EleccionDeMapa.Opcion("y", 100.0, sinDuda, 0, EleccionDeMapa.TOPE_MUERTES + 0.001)), null))
        assertEquals("y", EleccionDeMapa.decidir(listOf(EleccionDeMapa.Opcion("y", 100.0, sinDuda, 0, EleccionDeMapa.TOPE_MUERTES)), null)?.mapa)
    }

    @Test
    fun `las horas guardadas por una version de antes no diluyen una muerte reciente`() {
        val viejo = MemoriaDeMapas.leer("""{"k":0.004,"mapas":{"x":{"muertes":1.0,"horas":150.0,"m":[]}}}""")
        assertEquals(MemoriaDeMapas.HORAS_MAX, viejo.de("x")!!.horas, 1e-9)
        // Antes: 1 / (150 + 2) ≈ 0,007 por hora y el mapa seguía «seguro».
        assertTrue(viejo.muertesPorHora("x", 0.0) > EleccionDeMapa.TOPE_MUERTES)
        // Un mapa de pocas horas queda igual.
        val poco = MemoriaDeMapas.leer("""{"mapas":{"z":{"muertes":0.0,"horas":3.0,"m":[]}}}""")
        assertEquals(3.0, poco.de("z")!!.horas, 1e-9)
    }

    // ── Las pociones no se pierden con la config descartada ──────────────────────────────────────────────────────────────

    @Test
    fun `la firma de los reenvios de la config cuenta las pociones`() {
        val base = JSONObject("""{"cacar":true,"postura":{"tipo":"melee-dps"},"especiesVetadas":[1002]}""")
        val a = EditarConfig.pociones(base, "pocoesHp", listOf(501, 502), 35)
        val b = EditarConfig.pociones(base, "pocoesHp", listOf(501, 502), 40)
        val c = EditarConfig.pociones(a, "pocoesSp", listOf(505), 40)
        assertEquals(ConfigDeRol.firma(a), ConfigDeRol.firma(b)) // la firma de siempre no mira las pociones
        assertNotEquals(ConfigDeRol.firmaConPociones(a), ConfigDeRol.firmaConPociones(b))
        assertNotEquals(ConfigDeRol.firmaConPociones(a), ConfigDeRol.firmaConPociones(c))
        // El servidor reordena o agrega campos: misma firma.
        assertEquals(ConfigDeRol.firmaConPociones(a), ConfigDeRol.firmaConPociones(JSONObject(a.toString()).put("extra", 1)))
    }

    @Test
    fun `una subida de 5 en el umbral de pociones se hace y una bajada de 5 no`() {
        // En grupo el mínimo es 35 y la simulación (de 10 en 10) pide 40: antes no se subía nunca.
        val piso = ConfigDeRol.umbralMinimoDePocion(Rol.CUERPO, true)
        assertEquals(35, piso)
        assertTrue(ConfigDeRol.cambiarUmbral(piso, maxOf(40, piso)))
        // El tanque solo: de 45 a 50.
        assertTrue(ConfigDeRol.cambiarUmbral(ConfigDeRol.umbralMinimoDePocion(Rol.TANQUE, false), 50))
        // Bajar sigue pidiendo 10 o más (para no ir y venir).
        assertFalse(ConfigDeRol.cambiarUmbral(40, 35))
        assertTrue(ConfigDeRol.cambiarUmbral(50, 40))
        assertFalse(ConfigDeRol.cambiarUmbral(40, 40))
    }

    // ── El viaje sin papeles calculados ──────────────────────────────────────────────────────────────────────────────────

    @Test
    fun `una build de apoyo que caza sola tambien ataca con los papeles repartidos`() {
        val bardo = PerfilDeCombate("Lira", 19, 60, Atributos(10, 40, 20, 60, 50, 10), 3000, "Musical", emptyMap(), buildId = "bardo-bragi")
        // Su papel natural (lo que usaba el viaje sin papeles calculados) es solo apoyo: viajaba sin atacar.
        assertEquals(Rol.APOYO, DecisorDeRoles.rolNatural(bardo).first)
        // Repartidos (como en rolesDelPase), sola también ataca.
        assertEquals(Rol.APOYO_ATAQUE, DecisorDeRoles.asignar(listOf(bardo))[bardo.nombre]!!.rol)
    }
}
