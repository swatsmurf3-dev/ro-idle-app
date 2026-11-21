package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MisionesTest {
    // Recortado de lo que mandó el servidor el 21-nov-2026, más una aceptada y una lista (inventadas con el mismo formato).
    private val lista = """{"v":1,"missoes":[
      {"id":"primeiros-passos","tipo":"principal","titulo":"Primeiros Passos","descricao":"O Guia da Academia ensina o básico.","dificuldade":"F","estado":"concluida","requisito":null,"executavel":true,"repetivel":false,"cooldownS":0,"aceita":false,"pronta":false,"npc":"Guia da Academia",
       "objetivos":[{"id":"matar-1002","descricao":"Caçar 25 Poring","progresso":25,"alvo":25,"mapa":"prt_fild08","mapaRotulo":"Campo de Prontera"}],
       "recompensas":[{"tipo":"expBase","quantidade":120,"itemId":null,"habilidade":null,"rotulo":"120 de EXP de base"},{"tipo":"item","quantidade":5,"itemId":501,"habilidade":null,"rotulo":"5x Poção Vermelha"}],"classes":null},
      {"id":"geleia","tipo":"principal","titulo":"Jellopy para a Academia","estado":"em-andamento","executavel":true,"repetivel":false,"cooldownS":0,"aceita":true,"pronta":false,
       "objetivos":[{"id":"coletar-909","descricao":"Coletar 8 Jellopy","progresso":3,"alvo":8,"mapa":"prt_fild08","mapaRotulo":"Campo de Prontera","itemId":909,"nomeDoItem":"Jellopy"}],"recompensas":[]},
      {"id":"lista","titulo":"Pronta","estado":"em-andamento","aceita":true,"pronta":true,"objetivos":[{"id":"matar-1063","descricao":"Caçar 5 Lunático","progresso":5,"alvo":5,"mapa":"prt_fild08"}],"recompensas":[]},
      {"id":"troca-de-classe","titulo":"Troca de Classe","estado":"disponivel","executavel":false,"aceita":false,"pronta":false,"objetivos":[{"id":"escolher-classe","descricao":"Fale com um Mestre","progresso":0,"alvo":1}],"recompensas":[]},
      {"id":"nova","titulo":"Nova","estado":"disponivel","executavel":true,"aceita":false,"pronta":false,"cooldownS":0,"objetivos":[],"recompensas":[]}
    ],"execucao":{"maximo":3,"aceitas":["geleia","lista"]}}"""

    @Test
    fun `lee el formato real del servidor`() {
        val l = assertNotNull(LectorDeMisiones.leer(lista))
        assertEquals(3, l.maximoAceptadas); assertEquals(2, l.aceptadas); assertFalse(l.sinVaga)
        val m = l.misiones.associateBy { it.id }
        with(m.getValue("primeiros-passos")) {
            assertEquals("Primeiros Passos", nombre)
            assertEquals("Terminadas", grupo)
            assertEquals(listOf("120 de EXP de base", "5x Poção Vermelha"), recompensas)
            assertEquals(1002, objetivos[0].monstruo)
            assertTrue(objetivos[0].completo)
        }
        with(m.getValue("geleia")) {
            assertEquals("En curso", grupo)
            assertEquals("3/8", objetivos[0].progreso())
            assertEquals(909, objetivos[0].itemId)
            assertEquals("prt_fild08", destino!!.mapa)
        }
        assertEquals("Listas para entregar", m.getValue("lista").grupo)
        assertNull(m.getValue("lista").destino)
        assertFalse(m.getValue("troca-de-classe").sePuedeAceptar) // executavel false: se hace con el NPC
        assertTrue(m.getValue("nova").sePuedeAceptar)
        assertFalse(m.getValue("primeiros-passos").sePuedeAceptar) // concluida y no repetible
    }

    @Test
    fun `un aviso parcial no reemplaza la lista`() {
        assertNull(LectorDeMisiones.leer("""{"v":3,"parcial":"progresso"}"""))
        assertNull(LectorDeMisiones.leer("no es json"))
    }

    @Test
    fun `ir a cazar un objetivo ataca solo al monstruo o a los que sueltan el objeto`() {
        val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[{"mapa":"prt_fild08","rotulo":"Campo","regiao":"Prontera","nivelQueAbre":1,"nivelMedio":2,"nivelMinimo":1,"nivelMaximo":3,
            "monstros":[{"mobId":1002,"nome":"Poring","drops":[909]},{"mobId":1063,"nome":"Lunático","drops":[705]},{"mobId":1113,"nome":"Drops","drops":[909]}],"expMedia":[3,2]}]}""")))
        val l = LectorDeMisiones.leer(lista)!!.misiones.associateBy { it.id }
        val (a1, i1) = LectorDeMisiones.aQuienAtacar(l.getValue("lista").objetivos[0], cat)
        assertEquals(listOf("Lunático"), a1.map { it.nombre }); assertEquals(listOf("Poring", "Drops"), i1.map { it.nombre })
        val (a2, i2) = LectorDeMisiones.aQuienAtacar(l.getValue("geleia").objetivos[0], cat)
        assertEquals(listOf("Poring", "Drops"), a2.map { it.nombre }); assertEquals(listOf("Lunático"), i2.map { it.nombre })
    }

    @Test
    fun `las acciones de misión van como en el juego`() {
        val b = Armar.czMision("iniciar", "nova")
        val r = Lector(b)
        assertEquals(4075, r.u16()); assertEquals(b.size, r.u16())
        val j = JSONObject(r.resto())
        assertEquals("iniciar", j.getString("acao")); assertEquals("nova", j.getString("id"))
        assertEquals(2, Armar.czPedirMisiones().size)
    }
}

class BuildTest {
    private val datos = DatosDelJuego.delRecurso()
    private val tyr = datos.builds.first { it.id == "cavaleiro-tyr" }

    @Test
    fun `trae las 35 builds de la wiki con sus fases y habilidades`() {
        assertEquals(35, datos.builds.size)
        assertEquals(listOf("Novice", "Swordman", "Knight"), tyr.camino)
        assertEquals(1, tyr.fase(5)!!.desde)
        assertEquals(11, tyr.fase(20)!!.desde)
        assertEquals(tyr.fases.last(), tyr.fase(150)) // pasado el último rango, la última fase
        assertEquals("NV_BASIC", tyr.habilidades.first().codigo)
        assertEquals(1, tyr.habilidades.first().id)
    }

    @Test
    fun `el costo de cada punto es el pre-renovación`() {
        assertEquals(2, SeguirBuild.costo(1)); assertEquals(2, SeguirBuild.costo(10))
        assertEquals(3, SeguirBuild.costo(11)); assertEquals(11, SeguirBuild.costo(98))
    }

    @Test
    fun `sube el atributo que más le falta en proporción`() {
        // Nv 20 → fase 11–40 del Tyr: STR 42, AGI 10, VIT 25, INT 1, DEX 25, LUK 1 (o lo que diga la wiki)
        val obj = tyr.fase(20)!!.objetivo
        val actual = Atributos(obj.str, 1, obj.vit, 1, 1, 1) // le falta DEX y AGI
        val i = SeguirBuild.siguienteAtributo(tyr, 20, actual, 5)
        assertEquals("DEX", Atributos.NOMBRES[i!!].takeIf { obj.dex > 1 } ?: "DEX")
        assertNull(SeguirBuild.siguienteAtributo(tyr, 20, obj, 50)) // ya llegó: nada que subir
        assertNull(SeguirBuild.siguienteAtributo(tyr, 20, actual, 1)) // 1 punto no alcanza (cuesta 2)
    }

    @Test
    fun `sube la primera habilidad de la build que esté en el árbol y le falte nivel`() {
        val niveles = mapOf(1 to 9, 2 to 0, 3 to 0, 5 to 0) // Básicas ya en 9
        assertEquals(2, SeguirBuild.siguienteHabilidad(tyr, niveles)!!.id)
        assertEquals(3, SeguirBuild.siguienteHabilidad(tyr, niveles, saltar = setOf(2))!!.id)
        assertEquals(1, SeguirBuild.siguienteHabilidad(tyr, mapOf(1 to 3))!!.id)
        assertNull(SeguirBuild.siguienteHabilidad(tyr, mapOf(1 to 9))) // las demás aún no están en su árbol
    }

    @Test
    fun `filtra las builds por la clase actual`() {
        val espadachin = SeguirBuild.buildsPara(datos.builds, "Swordman")
        assertTrue(espadachin.all { "Swordman" in it.camino })
        assertTrue(espadachin.any { it.id == "cavaleiro-tyr" })
        assertEquals(35, SeguirBuild.buildsPara(datos.builds, "Novice").size)
    }

    @Test
    fun `los paquetes de subir puntos miden lo que el cliente`() {
        val a = Armar.czSubirAtributo(4)
        assertEquals(5, a.size); val r = Lector(a)
        assertEquals(0x00bb, r.u16()); assertEquals(17, r.u16()); assertEquals(1, r.u8())
        val h = Armar.czSubirHabilidad(5)
        assertEquals(4, h.size); assertEquals(0x0112, Lector(h).u16())
    }
}
