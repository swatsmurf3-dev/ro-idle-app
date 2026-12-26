package roidle.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.377 (Angel, 26-dic: «que al guardar los grupos o cuentas etc aparezcan mejor por qué personaje es su nivel y clase, se me hace más sencillo»):
 * los personajes de cada cuenta como los mostró el juego, y las cuentas, los perfiles y la lista para copiar por su personaje, su clase y su nivel.
 */
class CuentasPorPersonajeV377Test {
    private fun pj(ranura: Int, nombre: String, clase: Int, nivel: Int, gid: Long = 100L + ranura) =
        Personaje(gid, ranura, nombre, clase, nivel, 40, 0, "prontera", 1, 1, 1, 1, 1, 1)
    private val clases = mapOf(0 to "Principiante", 7 to "Caballero", 8 to "Sacerdote", 11 to "Cazador", 19 to "Bardo", 4001 to "Principiante T.")
    private fun quien(v: PersonajesVistos) = { c: Cuenta -> QuienEs.de(c, v) { clases[it] } }

    @Test fun `la cuenta se encuentra como esta guardada - por nombre, por espacio o el primero`() {
        val v = PersonajesVistos().conLista("Draus_01", listOf(pj(2, "Bruma", 8, 55), pj(0, "Draus", 7, 78)), entera = true)
        assertEquals("Draus", v.de("draus_01", "")!!.nombre)
        assertEquals("Bruma", v.de("DRAUS_01", " 2 ")!!.nombre)
        assertEquals(PersonajesVistos.Visto(0, "Draus", 7, 78), v.de("draus_01", "dRaUs"))
        assertNull("un personaje que no está", v.de("draus_01", "Nadie")); assertNull(v.de("draus_01", "5")); assertNull(v.de("otra", ""))
        assertNull(PersonajesVistos().de("draus_01", ""))
    }

    @Test fun `por paginas se suma lo que llega, y con la lista entera sale el que ya no esta`() {
        val todos = listOf(pj(0, "Draus", 7, 78), pj(1, "Bruma", 8, 55), pj(2, "Vesper", 11, 60))
        val v = PersonajesVistos().conLista("draus", todos, entera = true)
        // Una página sola: los demás quedan.
        val pagina = v.conLista("draus", listOf(pj(1, "Bruma", 8, 56)), entera = false)
        assertEquals(56, pagina.de("draus", "bruma")!!.nivel); assertEquals("Vesper", pagina.de("draus", "2")!!.nombre)
        // Otro en su espacio: el de antes ya no está.
        assertNull(v.conLista("draus", listOf(pj(1, "Lumen", 19, 3)), entera = false).de("draus", "Bruma"))
        // La lista entera sin Draus: el primero pasa a ser Bruma.
        assertEquals("Bruma", v.conLista("draus", todos.drop(1), entera = true).de("draus", "")!!.nombre)
        // Lo mismo otra vez: nada que guardar.
        assertSame(v, v.conLista("draus", todos, entera = true)); assertSame(v, v.conLista("draus", emptyList(), entera = true)); assertSame(v, v.conLista("", todos, true))
    }

    @Test fun `sube de nivel, cambia de clase y renace`() {
        var v = PersonajesVistos().conLista("draus", listOf(pj(0, "Draus", 1, 40), pj(1, "Bruma", 8, 55)), entera = true)
        v = v.conNivel("draus", "Draus", 41).conNivel("draus", "draus", 58)
        assertEquals(58, v.de("draus", "")!!.nivel)
        // El cambio de clase llega con la ficha de cuando entró (nivel 40): el nivel de ahora no se pierde.
        v = v.conFicha("draus", pj(0, "Draus", 7, 40))
        assertEquals(PersonajesVistos.Visto(0, "Draus", 7, 58), v.de("draus", ""))
        assertEquals("los demás, igual", 55, v.de("draus", "Bruma")!!.nivel)
        // Renace: otra clase y nivel 1.
        v = v.conFicha("draus", pj(0, "Draus", 4001, 40)).conNivel("draus", "Draus", 1)
        assertEquals("Draus · Principiante T. · Nv 1", quien(v)(Cuenta("draus", "x", "")).renglon)
        // Uno del que no se sabía nada (la lista no llegó) entra con su ficha; un nivel sin su personaje, no.
        assertEquals(33, PersonajesVistos().conFicha("lumen", pj(0, "Lumen", 19, 33)).de("lumen", "")!!.nivel)
        assertTrue(PersonajesVistos().conNivel("lumen", "Lumen", 33).vacio); assertSame(v, v.conNivel("draus", "Draus", 0))
    }

    @Test fun `se guarda y vuelve igual, y de la cuenta que ya no esta no queda nada`() {
        val v = PersonajesVistos().conLista("draus", listOf(pj(0, "Draus", 7, 78)), true).conLista("sand", listOf(pj(1, "SandSliner", 19, 76)), true)
            .conCreado("nueva_1", "Wynlavain", 0)
        assertEquals(v, PersonajesVistos.leer(v.aTexto()))
        assertEquals("Wynlavain · Principiante · Nv 1", quien(v)(Cuenta("nueva_1", "x", "")).renglon)
        assertSame("de Draus ya se sabía más", v, v.conCreado("draus", "Draus", 0))
        val s = v.solo(listOf("Draus ", ""))
        assertEquals("Draus", s.de("draus", "")!!.nombre); assertNull(s.de("sand", "")); assertFalse("sand" in s.aTexto().lowercase())
        assertSame(v, v.solo(listOf("draus", "sand", "nueva_1", "otra")))
        for (mal in listOf(null, "", "{roto", "[]", "{\"draus\":7}", "{\"draus\":[{\"r\":0}]}")) assertTrue("$mal", PersonajesVistos.leer(mal).vacio)
    }

    @Test fun `la sesion avisa todos los personajes de la cuenta, tambien los de una pagina que llega despues de entrar`() {
        val red = RedFalsa(); val eventos = ArrayList<Evento>(); val aid = 2000001L
        val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
        fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
        sesion.iniciar(Cuenta("draus_01", "secreta", ""), ConfigServidor(), 1_000_000L)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(2), ServidorFalso.estadoDelPin(0, aid))
        var v = PersonajesVistos()
        fun anotar() { eventos.filterIsInstance<Evento.Personajes>().last().let { v = v.conLista("draus_01", it.lista, it.entera) } }
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001L, 0, "Draus", 78, 7, "prontera"), ServidorFalso.bloquePersonaje(150002L, 1, "Bruma", 55, 8, "prontera")))
        anotar()
        assertFalse("falta una página", eventos.filterIsInstance<Evento.Personajes>().last().entera)
        assertEquals(PersonajesVistos.Visto(0, "Draus", 7, 78), v.de("draus_01", ""))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150003L, 4, "Vesper", 60, 11, "prontera")))
        anotar()
        assertTrue(eventos.filterIsInstance<Evento.Personajes>().last().entera)
        assertEquals("Vesper", v.de("draus_01", "4")!!.nombre); assertEquals("Bruma", v.de("draus_01", "bruma")!!.nombre)
        // Entra con el mismo que muestra: el primero.
        llega(ServidorFalso.mapaAsignado(150001L, "prontera", "127.0.0.1", 5121))
        assertEquals("Draus", eventos.filterIsInstance<Evento.Ficha>().last().personaje.nombre)
    }

    @Test fun `quien es - su personaje, su clase y su nivel, y mientras no se sabe su nombre o su usuario`() {
        val v = PersonajesVistos().conLista("draus_01", listOf(pj(0, "Draus", 7, 78)), true)
        val q = quien(v)(Cuenta("Draus_01", "secreta", ""))
        assertEquals("Draus", q.nombre); assertEquals("Caballero · Nv 78", q.detalle); assertEquals("Draus · Caballero · Nv 78", q.renglon)
        assertEquals("Draus (Caballero Nv 78)", q.enFrase); assertFalse(q.porUsuario)
        val escrita = quien(v)(Cuenta("sand_7", "secreta", "SandSliner"))
        assertEquals("SandSliner", escrita.renglon); assertEquals("SandSliner", escrita.enFrase); assertFalse(escrita.porUsuario)
        for (campo in listOf("", "2")) quien(v)(Cuenta("sand_7", "secreta", campo)).let { assertEquals("sand_7", it.renglon); assertTrue(it.porUsuario) }
    }

    @Test fun `el perfil muestra cada cuenta por su personaje, por su grupo y con quien lo lleva primero`() {
        val v = PersonajesVistos().conLista("draus", listOf(pj(0, "Draus", 7, 78)), true).conLista("sand", listOf(pj(0, "SandSliner", 19, 76)), true)
            .conLista("morde", listOf(pj(0, "MordeSlime", 8, 77)), true)
        val vacia = Cuenta("", "", "")
        fun perfil(r: TusGrupos.Reparto) = Perfiles.Perfil("Farm", Cuenta("sand", "s1", "SandSliner"), listOf(Cuenta("draus", "s2", ""), Cuenta("morde", "s3", "MordeSlime"),
            Cuenta("grin_99", "s4", ""), vacia, vacia), emptyList(), null, reparto = r)
        // Los cuatro en un grupo que lleva Draus.
        val uno = perfil(TusGrupos.Reparto().conLider(1))
        assertEquals("1 grupo de 4", uno.reparte())
        assertEquals(listOf(Perfiles.Seccion("", listOf(1, 0, 2, 3), 1)), uno.conTitulo())
        assertEquals("•  Draus · Caballero · Nv 78 · lleva el grupo\n•  SandSliner · Bardo · Nv 76\n•  MordeSlime · Sacerdote · Nv 77\n•  grin_99", uno.renglones(quien(v)))
        assertFalse(listOf("s1", "s2", "s3", "s4").any { it in uno.renglones(quien(v)) })
        // Un grupo con su nombre, una sola y una apagada: cada parte con su título.
        val r = TusGrupos.Reparto(listOf(1, 1, TusGrupos.SOLA, TusGrupos.APAGADA, 1, 1)).conGrupo(TusGrupos.Grupo(1, "Los de Payon", 0))
        assertEquals(listOf(Perfiles.Seccion("Los de Payon", listOf(0, 1), 0), Perfiles.Seccion("Sola", listOf(2)), Perfiles.Seccion("No se conecta", listOf(3))), perfil(r).secciones())
        assertEquals("Los de Payon\n•  SandSliner · Bardo · Nv 76 · lleva el grupo\n•  Draus · Caballero · Nv 78\nSola\n•  MordeSlime · Sacerdote · Nv 77\nNo se conecta\n•  grin_99",
            perfil(r).renglones(quien(v)))
        // Solo un grupo con nombre: el nombre se ve. Sin cuentas, se dice.
        assertEquals("Los de Payon", perfil(TusGrupos.Reparto().conGrupo(TusGrupos.Grupo(1, "Los de Payon"))).conTitulo().single().titulo)
        val nada = Perfiles.Perfil("Nada", vacia, emptyList(), emptyList(), null)
        assertEquals("Sin cuentas", nada.reparte()); assertEquals("", nada.renglones(quien(v)))
    }

    @Test fun `la lista para copiar no le pone a uno la clase de otro personaje de su cuenta`() {
        val app = ListaDeCuentas.Fila("draus", "x", "Draus", "Cuenta 1 · Grupo 1")
        val enPerfil = ListaDeCuentas.Fila("draus", "x", "Bruma", "En el perfil «Noche»", clase = "Sacerdote", nivel = 55)
        ListaDeCuentas.juntar(listOf(app, enPerfil)).single().let { assertEquals("Draus", it.personaje); assertEquals("", it.clase); assertEquals(0, it.nivel) }
        // La misma en las dos: lo que le falte, de la otra. Y con solo su espacio, el personaje de la otra con lo suyo.
        ListaDeCuentas.juntar(listOf(app, enPerfil.copy(personaje = "draus", clase = "Caballero", nivel = 78))).single()
            .let { assertEquals("Draus", it.personaje); assertEquals("Caballero", it.clase); assertEquals(78, it.nivel) }
        ListaDeCuentas.juntar(listOf(app.copy(personaje = "2"), enPerfil)).single().let { assertEquals("Bruma", it.personaje); assertEquals("Sacerdote", it.clase) }
        // Lo copiado vuelve igual, con la clase y el nivel en medio.
        val filas = listOf(app.copy(clase = "Caballero", nivel = 78), ListaDeCuentas.Fila("sand", "0042", "", "Cuenta 2 · Los de Payon", clase = "", nivel = 0))
        val leidas = listOf(ListaDeCuentas.Leida("draus", "x", "Draus"), ListaDeCuentas.Leida("sand", "0042", ""))
        assertEquals(leidas, ListaDeCuentas.leer(ListaDeCuentas.lista(filas))); assertEquals(leidas, ListaDeCuentas.leer(ListaDeCuentas.tabla(filas)))
    }
}
