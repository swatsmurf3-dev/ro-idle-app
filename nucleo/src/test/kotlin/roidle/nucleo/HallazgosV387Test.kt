package roidle.nucleo

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.387 (Angel: «me estoy dando cuenta que en los hallazgos después de un tiempo deja de refrescarse o actualizarse»). La lista guardaba 400 y los útiles no se
 * iban nunca antes que lo demás: llena de útiles, lo que caía para la tienda se borraba al anotarlo, y en un mapa donde nada les sirve no cambiaba más. Lo último
 * que cayó ahora se queda siempre, sea lo que sea.
 */
class HallazgosV387Test {
    private val d = DatosDelJuego.delRecurso()
    private val broquel = d.objeto(2103)!!
    private val ahora = 1_800_000_000_000L
    private val minuto = 60_000L
    private var n = 0
    /** Cada pieza con su runa: dos con runas nunca van en la misma fila. */
    private fun pieza(motivo: String?, cuando: Long, quien: String = "Arkan") =
        Hallazgos.de(broquel, 1, listOf(Runa(1, 1 + n++, 0)), d.mejorProbabilidad(broquel.id), motivo, false, quien, "pay_fild01", cuando)!!
    private fun carta(cuando: Long, quien: String) = Hallazgos.de(d.objeto(4001)!!, 1, emptyList(), null, "falta en su álbum", false, quien, "pay_dun00", cuando)!!

    @Test fun `con la lista llena de utiles, lo que cae para la tienda sigue saliendo arriba`() {
        val h = Hallazgos()
        repeat(Hallazgos.TOPE + 50) { h.anotar(pieza("es de su build", ahora + it * minuto)) }
        assertEquals(Hallazgos.TOPE, h.cuantos)
        for (i in 1..Hallazgos.ULTIMOS + 100) {
            val cuando = ahora + (Hallazgos.TOPE + 50 + i) * minuto
            h.anotar(pieza(null, cuando))
            assertEquals("La número $i no salió", cuando, h.recientes().first().cuando)
            assertEquals(Hallazgos.TOPE, h.cuantos)
        }
        // De los útiles de antes quedan los más nuevos, y todos los que caben sin quitarle el lugar a lo último.
        val l = h.recientes()
        assertTrue(l.take(Hallazgos.ULTIMOS).none { it.destacado })
        assertTrue(l.drop(Hallazgos.ULTIMOS).all { it.destacado })
        assertEquals(ahora + (Hallazgos.TOPE + 49) * minuto, l[Hallazgos.ULTIMOS].cuando)
    }

    @Test fun `lo ultimo que cayo esta entero y en su orden, y de lo de antes quedan los utiles`() {
        val h = Hallazgos()
        // Cinco días de caza: 16 piezas por hora para la tienda y una útil cada hora y media.
        val todos = (0 until 5 * 24 * 60).filter { it % 4 == 0 }.map { pieza(if (it % 88 == 0) "falta en su álbum" else null, ahora + it * minuto) }
        todos.forEach { h.anotar(it) }
        val l = h.recientes()
        assertEquals(todos.takeLast(Hallazgos.ULTIMOS).reversed(), l.take(Hallazgos.ULTIMOS))
        val utiles = todos.filter { it.destacado }
        assertTrue("${utiles.size}", utiles.size < Hallazgos.TOPE - Hallazgos.ULTIMOS)
        assertEquals("Ninguna útil se perdió", utiles.size, l.count { it.destacado })
    }

    @Test fun `una lista guardada por la app de antes, llena de utiles, vuelve a moverse`() {
        val antes = Hallazgos()
        repeat(Hallazgos.TOPE) { antes.anotar(pieza("es de su build", ahora + it * minuto)) }
        val h = Hallazgos(); h.cargar(antes.aTexto())
        assertEquals(Hallazgos.TOPE, h.cuantos)
        val nueva = pieza(null, ahora + 3_000 * minuto, "Bruma")
        assertTrue(h.anotar(nueva))
        assertEquals(nueva, h.recientes().first()); assertEquals(1, h.nuevos().coerceAtMost(1))
        val otra = Hallazgos(); otra.cargar(h.aTexto())
        assertEquals(h.recientes(), otra.recientes())
    }

    @Test fun `cuanto recogio cada uno en la ultima hora`() {
        val r = Hallazgos.Recogidos()
        fun de(quien: String, min: Int) = r.enLaHora(quien, ahora + min * minuto).let { it.objetos to it.hallazgos }
        assertEquals(0 to 0, de("Arkan", 0))
        // Dos objetos por minuto y, cada 40, una pieza.
        repeat(120) { r.anotar("Arkan", 2, ahora + it * minuto); if (it % 40 == 0) { r.anotar("Arkan", 1, ahora + it * minuto); r.anotarHallazgo("Arkan", 1, ahora + it * minuto) } }
        r.anotar("Bruma", 5, ahora + 119 * minuto); r.anotar("", 9, ahora + 119 * minuto); r.anotar("Bruma", 0, ahora + 119 * minuto)
        assertEquals("Solo los últimos 60 minutos", 121 to 1, de("Arkan", 119))
        assertEquals(5 to 0, de("bruma ", 119))
        assertEquals("Sin recoger nada más, va bajando", 60 to 0, de("Arkan", 149))
        assertEquals(0 to 0, de("Arkan", 300))
        // El reloj del teléfono se atrasó: no cuenta lo que todavía no pasó.
        r.anotar("Arkan", 3, ahora + 10 * minuto)
        assertEquals(3 to 0, de("Arkan", 10))
        assertEquals(0 to 0, de("Lumen", 10))
    }

    @Test fun `para el informe, cuantos hay y hace cuanto cayo el ultimo`() {
        val h = Hallazgos()
        assertEquals("ninguno guardado", h.enPalabras(ahora))
        h.anotar(pieza("es de su build", ahora)); h.anotar(pieza(null, ahora + 5 * minuto))
        assertEquals("2 guardados (1 útiles), el último hace 7 min", h.enPalabras(ahora + 12 * minuto + 30_000))
        assertEquals("2 guardados (1 útiles), el último hace 0 min", h.enPalabras(ahora))
    }

    // ── Con el grupo en dos teléfonos: lo que recogen los del otro se ve en el que lo lleva ──

    private fun viaja(o: JSONObject) = JSONObject(o.toString())
    private fun saludo() = Compartido().saludo("1.387").put("m", MandoDelGrupo.ENTIENDE)

    @Test fun `lo que recogen los del otro telefono llega al que lleva el grupo, y solo cuando cae algo`() {
        val lider = MandoDelGrupo(lleva = true, hora = { ahora }); val otro = MandoDelGrupo(lleva = false, hora = { ahora })
        val suyos = Hallazgos().apply { anotar(pieza("es de su build", ahora - 40 * minuto, "Lumen")); anotar(carta(ahora - 3 * minuto, "Vesper")) }
        assertNull("Todavía no se saludaron", otro.contar(suyos))
        lider.recibir(viaja(saludo())); otro.recibir(viaja(saludo()))
        assertEquals(MandoDelGrupo.Llego.Recogieron, lider.recibir(viaja(otro.contar(suyos)!!)))
        assertEquals("Con sus runas, su motivo y su hora", suyos.recientes(), lider.hallazgos)
        assertNull("No cayó nada más", otro.contar(suyos))
        suyos.anotar(pieza(null, ahora, "Lumen"))
        lider.recibir(viaja(otro.contar(suyos)!!))
        assertEquals(suyos.recientes(), lider.hallazgos)
        // Cada uno a lo suyo: el que lleva el grupo no cuenta los de aquí, y al que sigue no le llegan.
        assertNull(lider.contar(suyos))
        assertEquals(MandoDelGrupo.Llego.Nada, otro.recibir(viaja(JSONObject().put("t", "hallazgos").put("h", suyos.ultimos()))))
        assertTrue(otro.hallazgos.isEmpty())
        // Se cortó y volvió: se cuentan otra vez.
        otro.recibir(viaja(saludo())); assertNotNull(otro.contar(suyos))
    }

    @Test fun `viajan solo los ultimos, y con una app de antes nada`() {
        val otro = MandoDelGrupo(lleva = false, hora = { ahora })
        val suyos = Hallazgos().apply { repeat(Hallazgos.TOPE) { anotar(pieza(null, ahora + it * minuto)) } }
        otro.recibir(viaja(Compartido().saludo("1.385"))); assertNull(otro.contar(suyos))
        otro.recibir(viaja(saludo()))
        val o = viaja(otro.contar(suyos)!!)
        val lider = MandoDelGrupo(lleva = true, hora = { ahora }).apply { recibir(viaja(saludo())) }
        // Lo que no se entiende (una app más nueva) se deja pasar.
        o.getJSONArray("h").put("algo nuevo").put(org.json.JSONArray().put(ahora).put("Lumen").put("m").put(2103).put(1).put(99).put(0))
        lider.recibir(o)
        assertEquals(suyos.recientes().take(Hallazgos.ULTIMOS), lider.hallazgos)
        assertEquals(MandoDelGrupo.Llego.Nada, lider.recibir(JSONObject().put("t", "hallazgos")))
        assertEquals(Hallazgos.ULTIMOS, lider.hallazgos.size)
    }

    @Test fun `la hora es la del reloj del telefono que los muestra`() {
        var aqui = ahora; var alla = ahora
        val lider = MandoDelGrupo(lleva = true, hora = { aqui }); val otro = MandoDelGrupo(lleva = false, hora = { alla })
        lider.recibir(viaja(saludo())); otro.recibir(viaja(saludo()))
        val suyos = Hallazgos()
        fun cae(): Long { suyos.anotar(pieza(null, alla, "Lumen")); lider.recibir(viaja(otro.contar(suyos)!!)); return lider.hallazgos.first().cuando }
        // Van casi igual: las horas no se tocan, así cada fila sigue siendo la misma.
        alla = ahora - 4_000; assertEquals(alla, cae())
        // El otro va una hora atrasado: aquí se ve a la hora de aquí, y lo que tarda en llegar no la mueve.
        alla = ahora - 60 * minuto; val primera = cae(); assertEquals(aqui, primera)
        alla += minuto; aqui += minuto + 300; assertEquals(primera + minuto, cae())
        assertEquals(primera, lider.hallazgos[1].cuando)
        // Le arreglaron la hora: otra vez como vienen.
        aqui += minuto; alla = aqui + 200; assertEquals(alla, cae())
    }
}
