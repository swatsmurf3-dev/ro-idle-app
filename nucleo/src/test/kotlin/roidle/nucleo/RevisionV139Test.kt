package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Lo que corrigió la revisión del modo automático (v139). */
class RevisionV139Test {
    @Test fun `al vender cuenta el precio con Overcharge, como el cliente`() {
        // ZC_PC_SELL_ITEMLIST: índice, precio, precio con Overcharge (0 = sin la habilidad).
        val cuerpo = Escritor(20).u16(5).u32(100).u32(124).u16(6).u32(50).u32(0).bytes()
        val p = Fragmento.Paquete(0x00c7, Escritor(4 + cuerpo.size).u16(0x00c7).u16(4 + cuerpo.size).crudo(cuerpo).bytes())
        assertEquals(listOf(5 to 124, 6 to 50), TiendaPaquetes.listaDeVenta(p))
    }

    @Test fun `NPC son los tipos 6, 12 y 13 del juego`() {
        assertTrue(Entidad(1, 6, "a", 0, 0).esNpc && Entidad(1, 12, "a", 0, 0).esNpc && Entidad(1, 13, "a", 0, 0).esNpc)
        assertTrue(!Entidad(1, 0, "a", 0, 0).esNpc && !Entidad(1, 5, "a", 0, 0).esNpc)
    }

    @Test fun `una carta sin rareza no se registra sola`() {
        val a = AlbumDeCartas()
        a.recibir("""{"v":1,"tipo":"oi","catalogo":"c1"}""")
        a.recibir("""{"v":1,"tipo":"catalogo","versao":"c1","de":1,"parte":1,"cartas":[{"id":4001,"nome":"Carta Poring","raridade":"comum"},{"id":4999,"nome":"Carta Rara"}]}""")
        a.recibir("""{"v":1,"tipo":"estado","catalogo":"c1","total":2,"registradas":{},"bonus":[],"marcos":[]}""")
        val mochila = listOf(EnMochila(1, 4001, 6, 1, 0, 0), EnMochila(2, 4999, 6, 1, 0, 0))
        assertEquals(listOf(4001), a.paraRegistrar(mochila))
        assertEquals(listOf(4999), a.rarasEnMochila(mochila).map { it.id })
    }

    @Test fun `el líder no invita ni llama a los tuyos que juegas a mano`() {
        val c = ConfigDeGrupo(true, "Redingo", setOf("Redingo", "SWATSKN", "Relekr"), aMano = setOf("Relekr"))
        assertTrue(c.esMio("Relekr")) // sigue siendo tuyo: nunca se le saca del grupo
        assertTrue(c.esAMano("relekr") && !c.esAMano("SWATSKN"))
    }
}

class PracasTest {
    private val json = """[{"id":"exp","nome":"Praça de EXP","nivelMinimo":10,"minutosFree":30,"minutosVip":60,"vip":false,"restanteMs":1800000,"bilhetes":0,"motivo":null,
        "faixas":[{"romano":"I","nivelMinimo":10,"aberta":true,"bonusPct":50},{"romano":"II","nivelMinimo":30,"aberta":true,"bonusPct":50},{"romano":"III","nivelMinimo":50,"aberta":false,"bonusPct":50}]},
        {"id":"zeny","nome":"Praça de Zeny","nivelMinimo":25,"minutosFree":30,"restanteMs":0,"motivo":"sem-saldo","tesouro":{"valor":100000,"teto":100000}},
        {"id":"mvp","nome":"Praça de MVP","nivelMinimo":70,"motivo":"nivel"},{"id":"exp","nome":"repetida"},{"id":"otra"}]"""

    @Test fun `lee las praças del catálogo como el cliente`() {
        val l = Praca.leer(org.json.JSONArray(json))!!
        assertEquals(listOf("exp", "zeny", "mvp"), l.map { it.id })
        val exp = l[0]
        assertTrue(exp.libre); assertEquals(1_800_000L, exp.restanteMs); assertEquals("II", exp.piso?.romano)
        val zeny = l[1]
        assertTrue(!zeny.libre); assertEquals(100_000L to 100_000L, zeny.tesouro)
        assertTrue("se acabó el tiempo de hoy" in zeny.texto())
        // Y el catálogo las trae.
        val cat = ArmadorDeCatalogo.armar(listOf(org.json.JSONObject("""{"mapas":[],"pracas":$json}""")))
        assertEquals(3, cat.pracas?.size)
    }

    @Test fun `elige entrar en la Guardiã y nunca con ticket`() {
        assertEquals(1, Praca.opcion(listOf("Entrar na Praça de Zeny", "Agora não"), "zeny", null, false))
        assertEquals(2, Praca.opcion(listOf("Entrar na Praça de Zeny", "Praça de Zeny dos Mortos-Vivos", "Agora não"), "zeny", null, true))
        assertEquals(1, Praca.opcion(listOf("Entrar na Praça de Zeny", "Praça de Zeny dos Mortos-Vivos", "Agora não"), "zeny", null, false))
        val pisos = listOf("Praça de EXP I", "Praça de EXP II", "Praça de EXP III", "Praça de EXP dos Mortos-Vivos", "Agora não")
        assertEquals(2, Praca.opcion(pisos, "exp", "II", false))
        assertEquals(3, Praca.opcion(pisos, "exp", "III", false))
        assertEquals(1, Praca.opcion(pisos, "exp", "I", false))
        assertEquals(4, Praca.opcion(pisos, "exp", "II", true))
        // Tras elegir la de mortos-vivos, el menú de pisos (ya no es el primero).
        assertEquals(2, Praca.opcion(listOf("Praça de EXP I", "Praça de EXP II", "Cancelar"), "exp", "II", true, primerMenu = false))
        // v1.154: en el primer menú sin la de mortos-vivos, el apoyo puro no entra a la común (ahí Curar no hiere).
        assertEquals(null, Praca.opcion(listOf("Praça III · ^2E7D32+50% de EXP (sua)", "Praça II · +25% de EXP", "Agora não"), "exp", "III", true))
        // La conversación de «chegou» ya es de esa praça: una confirmación genérica también vale.
        assertEquals(1, Praca.opcion(listOf("Entrar", "Agora não"), "zeny", null, false))
        assertEquals(1, Praca.opcion(listOf("Sim", "Não"), "exp", "II", false))
        // Dos genéricas que no se distinguen: ninguna.
        assertEquals(null, Praca.opcion(listOf("Entrar", "Entrar agora", "Agora não"), "zeny", null, false))
        // Con ticket, nunca.
        assertEquals(null, Praca.opcion(listOf("Usar um Ticket da Praça de Zeny", "Agora não"), "zeny", null, false))
        assertEquals(null, Praca.opcion(listOf("Entrar com ticket", "Agora não"), "zeny", null, false))
        assertEquals(2, Praca.opcionSalir(listOf("Usar um Ticket da Praça de Zeny", "Agora não")))
    }
}
