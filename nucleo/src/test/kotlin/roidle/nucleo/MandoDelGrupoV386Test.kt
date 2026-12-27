package roidle.nucleo

import org.json.JSONObject
import roidle.nucleo.MandoDelGrupo.Ficha
import roidle.nucleo.MandoDelGrupo.Llego
import roidle.nucleo.MandoDelGrupo.Respuesta
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Lo que se dicen los dos teléfonos para manejar las cuentas de los dos desde el que lleva el grupo (v1.386). */
class MandoDelGrupoV386Test {
    /** Como viaja: escrito como texto y leído otra vez. */
    private fun viaja(o: JSONObject) = JSONObject(o.toString())
    private fun saludo(entiende: Int = MandoDelGrupo.ENTIENDE) = Compartido().saludo("1.386").put("m", entiende)
    private val lider = MandoDelGrupo(lleva = true, numero = 100)
    private val otro = MandoDelGrupo(lleva = false)
    private fun seSaludan() { assertNull(lider.recibir(viaja(saludo()))); assertNull(otro.recibir(viaja(saludo()))) }
    private fun ficha(nombre: String, vararg partes: Pair<String, String>) = Ficha(nombre, partes.toMap())
    private fun cuentan(vararg f: Ficha) = otro.cambios(f.toList()).map { viaja(it) }.also { l -> l.forEach { lider.recibir(it) } }
    private fun opciones(vararg o: Pair<String, Any>) = JSONObject().apply { o.forEach { (k, v) -> put(k, v) } }

    @Test fun `las opciones del que lleva el grupo llegan al otro, y solo cuando cambian`() {
        assertNull(lider.ajustes(opciones("pase" to true)), "todavía no se saludaron")
        seSaludan()
        val m = assertNotNull(lider.ajustes(opciones("pase" to true, "reserva" to 50_000)))
        assertEquals(Llego.Cambio, otro.recibir(viaja(m)))
        assertTrue(otro.ajustes!!.getBoolean("pase")); assertEquals(50_000, otro.ajustes!!.getInt("reserva"))
        assertNull(lider.ajustes(opciones("pase" to true, "reserva" to 50_000)), "ya las tiene")
        assertEquals(Llego.Nada, otro.recibir(viaja(m)))
        assertEquals(Llego.Cambio, otro.recibir(viaja(lider.ajustes(opciones("pase" to false, "reserva" to 50_000))!!)))
        assertFalse(otro.ajustes!!.getBoolean("pase"))
        // El otro cerró y volvió a abrir la app: se le dicen otra vez.
        lider.recibir(viaja(saludo()))
        assertNotNull(lider.ajustes(opciones("pase" to false, "reserva" to 50_000)))
        // El que sigue no pone opciones, y las que le manden al que lleva el grupo no cuentan.
        assertNull(otro.ajustes(opciones("pase" to true)))
        assertEquals(Llego.Nada, lider.recibir(viaja(m))); assertNull(lider.ajustes)
    }

    @Test fun `con una app de antes no se le pide nada`() {
        lider.recibir(viaja(Compartido().saludo("1.385"))); otro.recibir(viaja(Compartido().saludo("1.385")))
        assertFalse(lider.seEntienden)
        assertNull(lider.ajustes(opciones("pase" to true))); assertNull(lider.mira(true, 0)); assertEquals(emptyList(), otro.cambios(listOf(ficha("Lola", "hp" to "1"))))
        // Lo de siempre no es de esto: le toca a [Compartido].
        for (t in listOf("hola", "cuenta", "cuentas", "decision", "algo nuevo", "")) assertNull(lider.recibir(JSONObject().put("t", t)), t)
    }

    @Test fun `las fichas llegan enteras la primera vez y despues solo lo que cambio`() {
        seSaludan()
        val lola = ficha("Lola", "hp" to "100", "nombre" to "\"Lola «la» \\\"rápida\\\"\"", "mochila" to """[{"n":"Poción Blanca","c":3}]""")
        assertEquals(3, cuentan(lola, ficha("Beto", "hp" to "80")).size)
        assertEquals(listOf("Lola", "Beto"), lider.fichas.map { it.nombre })
        assertEquals(lola.partes, lider.fichas[0].partes)
        assertEquals(emptyList(), cuentan(lola, ficha("Beto", "hp" to "80")))
        val m = cuentan(ficha("Lola", "hp" to "90", "nombre" to lola.partes.getValue("nombre"), "mochila" to lola.partes.getValue("mochila")), ficha("Beto", "hp" to "80")).single()
        assertEquals(setOf("hp"), m.getJSONObject("s").keySet())
        assertEquals("90", lider.fichas[0].partes["hp"]); assertEquals(lola.partes["mochila"], lider.fichas[0].partes["mochila"])
        // Cambió el orden y se fue uno.
        cuentan(ficha("Beto", "hp" to "80"), ficha("Lola", "hp" to "90")); assertEquals(listOf("Beto", "Lola"), lider.fichas.map { it.nombre })
        cuentan(ficha("Beto", "hp" to "80")); assertEquals(listOf("Beto"), lider.fichas.map { it.nombre })
        // Y si vuelve, viene entera.
        cuentan(ficha("Beto", "hp" to "80"), ficha("Lola", "hp" to "5", "zeny" to "9")); assertEquals(mapOf("hp" to "5", "zeny" to "9"), lider.fichas.last().partes)
    }

    @Test fun `al enlazarse de nuevo se cuenta todo, y unas partes sueltas de una que no se conoce no valen`() {
        seSaludan()
        cuentan(ficha("Lola", "hp" to "100", "zeny" to "7"))
        // El que lleva el grupo cerró la app: no sabe nada. Antes de su saludo, al otro se le escapa solo lo que cambió.
        val nuevo = MandoDelGrupo(lleva = true)
        val suelta = otro.cambios(listOf(ficha("Lola", "hp" to "99", "zeny" to "7"))).single()
        assertEquals(Llego.Nada, nuevo.recibir(viaja(suelta))); assertEquals(emptyList(), nuevo.fichas)
        otro.recibir(viaja(saludo()))
        otro.cambios(listOf(ficha("Lola", "hp" to "98", "zeny" to "7"))).forEach { nuevo.recibir(viaja(it)) }
        assertEquals(mapOf("hp" to "98", "zeny" to "7"), nuevo.fichas.single().partes)
        // Algo no salió: también entero.
        otro.repetir(); assertEquals(2, otro.cambios(listOf(ficha("Lola", "hp" to "98", "zeny" to "7"))).size)
    }

    @Test fun `solo cuenta sus fichas mientras la app esta a la vista en el que lleva el grupo`() {
        seSaludan(); var ahora = 1_000_000L
        assertNull(lider.mira(false, ahora)); assertFalse(otro.loMiran(ahora))
        otro.recibir(viaja(lider.mira(true, ahora)!!)); assertTrue(otro.loMiran(ahora))
        assertNull(lider.mira(true, ahora + 3_000), "ya lo sabe")
        ahora += MandoDelGrupo.REPITE_MS
        otro.recibir(viaja(lider.mira(true, ahora)!!)); assertTrue(otro.loMiran(ahora)); assertTrue(otro.loMiran(ahora + MandoDelGrupo.MIRA_MS - 1))
        // Se cerró sin avisar: vence sola.
        assertFalse(otro.loMiran(ahora + MandoDelGrupo.MIRA_MS))
        ahora += 60_000
        otro.recibir(viaja(lider.mira(true, ahora)!!)); assertTrue(otro.loMiran(ahora))
        otro.recibir(viaja(lider.mira(false, ahora + 1)!!)); assertFalse(otro.loMiran(ahora + 1)); assertNull(lider.mira(false, ahora + 2))
    }

    @Test fun `lo que se toca se hace en el otro telefono, y su respuesta vuelve a quien lo toco`() {
        seSaludan()
        val dijeron = ArrayList<String>()
        val a = lider.pedir("Lola", "solo", opciones("p" to "pase", "h" to false), 0) { dijeron += "a:${it.salio}:${it.texto}" }
        val b = lider.pedir("Beto", "piloto", opciones("p" to true), 0) { dijeron += "b:${it.salio}:${it.texto}" }
        val pa = assertIs<Llego.Pide>(otro.recibir(viaja(a))).pedido; val pb = assertIs<Llego.Pide>(otro.recibir(viaja(b))).pedido
        assertEquals(listOf("Lola", "solo", "pase", false), listOf(pa.quien, pa.que, pa.datos.getString("p"), pa.datos.getBoolean("h")))
        for ((p, r) in listOf(pb to Respuesta(false, "Esa misión ya no está."), pa to Respuesta(true, "Listo."))) {
            val c = assertIs<Llego.Contesta>(lider.recibir(viaja(MandoDelGrupo.respuesta(p, r))))
            c.a(c.respuesta)
        }
        assertEquals(listOf("b:false:Esa misión ya no está.", "a:true:Listo."), dijeron)
        // Una sola vez cada una, y la de un pedido que no es de ahora no es de nadie.
        assertEquals(Llego.Nada, lider.recibir(viaja(MandoDelGrupo.respuesta(pa, Respuesta(true, "Otra vez")))))
        assertEquals(emptyList(), lider.sinRespuesta(Long.MAX_VALUE))
        // Al que lleva el grupo no se le pide nada.
        assertEquals(Llego.Nada, lider.recibir(viaja(a)))
        assertEquals(Llego.Nada, otro.recibir(JSONObject("""{"t":"pedido","n":1}""")))
    }

    @Test fun `un refino contesta que va y despues como salio`() {
        seSaludan()
        val dijeron = ArrayList<Respuesta>()
        val p = assertIs<Llego.Pide>(otro.recibir(viaja(lider.pedir("Lola", "refinar", opciones("i" to 4), 0) { dijeron += it }))).pedido
        fun contesta(r: Respuesta) = assertIs<Llego.Contesta>(lider.recibir(viaja(MandoDelGrupo.respuesta(p, r)))).let { it.a(it.respuesta) }
        contesta(Respuesta(true, "", sigue = true))
        assertEquals(emptyList(), lider.sinRespuesta(5 * 60_000L), "todavía va a la forja")
        contesta(Respuesta(true, "¡Salió!", opciones("n" to 7)))
        assertEquals(listOf("", "¡Salió!"), dijeron.map { it.texto }); assertEquals(7, dijeron[1].datos!!.getInt("n"))
    }

    @Test fun `si el otro no contesta o se corta el enlace, se sabe`() {
        seSaludan()
        val sin = ArrayList<String>()
        fun pide(quien: String, ahora: Long) = lider.pedir(quien, "solo", opciones(), ahora) { sin += quien }
        pide("Lola", 0); pide("Beto", 5_000)
        assertEquals(0, lider.sinRespuesta(MandoDelGrupo.ESPERA_MS - 1).size)
        lider.sinRespuesta(MandoDelGrupo.ESPERA_MS).forEach { it(Respuesta(false, "")) }; assertEquals(listOf("Lola"), sin)
        lider.sinRespuesta(5_001, cortado = true).forEach { it(Respuesta(false, "")) }; assertEquals(listOf("Lola", "Beto"), sin)
        assertEquals(0, lider.sinRespuesta(Long.MAX_VALUE).size)
    }

    @Test fun `lo que no se entiende se deja pasar`() {
        seSaludan()
        for (t in listOf("""{"t":"ficha"}""", """{"t":"ficha","q":"X"}""", """{"t":"ficha","q":" ","s":{},"e":true}""", """{"t":"fichas"}""", """{"t":"hecho","n":7}"""))
            assertEquals(Llego.Nada, lider.recibir(JSONObject(t)), t)
        for (t in listOf("""{"t":"ajustes"}""", """{"t":"ajustes","a":3}""", """{"t":"pedido","q":"X","a":""}""", """{"t":"ficha","q":"X","s":{"a":"1"},"e":true}"""))
            assertEquals(Llego.Nada, otro.recibir(JSONObject(t)), t)
        assertEquals(emptyList(), lider.fichas); assertEquals(emptyList(), otro.fichas); assertNull(otro.ajustes)
    }
}
