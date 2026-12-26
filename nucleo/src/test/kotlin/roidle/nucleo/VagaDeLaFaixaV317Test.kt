package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.317: en las faixas del Tablón de un contrato a la vez («Uma missão por vez nesta faixa · até 3 no total», `vagaDaFaixa` del juego), la
 * vaga de la faixa la ocupan solo sus contratos en curso o listos. Los que siguen de la faixa anterior (`faixaDeOrigem`) cuentan para el total.
 * Antes la app contaba el total contra 1: al subir de faixa con un contrato de la anterior en curso, el piloto no tomaba ninguno nuevo y la
 * ficha decía «sin vaga» hasta entregarlo.
 */
class VagaDeLaFaixaV317Test {
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[
        {"mapa":"mjolnir_06","rotulo":"Mjolnir 06","nivelQueAbre":1,"nivelMedio":45,"monstros":[
          {"mobId":1004,"nome":"Zangão","drops":[518]},{"mobId":1052,"nome":"Rocker","drops":[]}]}]}""")))
    private val quien = PlanDeMisiones.Quien(nivel = 41, catalogo = cat, mapaActual = "mjolnir_06")

    /** El de la faixa anterior (26 a 40), todavía en curso. */
    private val anterior = """{"id":1,"estado":"em-curso","alvoNome":"Zangão","mobId":1004,"atual":12,"total":30,"mapa":"mjolnir_06","faixaDeOrigem":"26-40"}"""
    /** Uno de esta faixa (41 a 55) que se puede aceptar. */
    private val ofrecido = """{"id":2,"estado":"oferecida","acao":"aceitar","alvoNome":"Rocker","mobId":1052,"total":20,"mapa":"mjolnir_06"}"""
    private val enCurso = """{"id":3,"estado":"em-curso","alvoNome":"Rocker","mobId":1052,"atual":5,"total":20,"mapa":"mjolnir_06"}"""

    private fun lista(usadas: Int, vararg contratos: String): ListaDeMisiones {
        val e = EstadoMisionesV2()
        e.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[],"execucao":{"maximo":3,"aceitas":[]}}""")
        e.aplicar("""{"v":1,"tipo":"quadro","faixa":"41-55","simultaneidade":"uma","vagas":{"usadas":$usadas,"max":3},"missoes":[${contratos.joinToString(",")}]}""")
        return LectorDeMisiones.leer(e.comoLista())!!
    }

    @Test
    fun `el contrato que sigue de la faixa anterior no ocupa la vaga de la nueva`() {
        val l = lista(1, anterior, ofrecido)
        assertEquals(0 to 1, l.vagas["quadro"])
        assertFalse(l.sinVagaPara(l.misiones.first { it.id == "quadro-2" }))
        // El piloto sigue con el de antes y toma el nuevo.
        assertEquals(listOf("quadro-1", "quadro-2"), PlanDeMisiones.tomar(l, null, PilotoDeMisiones(), quien).map { it.id })
    }

    @Test
    fun `uno de esta faixa en curso o el total lleno ocupan la vaga`() {
        // Uno de esta faixa en curso: no entra otro.
        val conUno = lista(1, enCurso, ofrecido)
        assertEquals(1 to 1, conUno.vagas["quadro"])
        assertTrue(conUno.sinVagaPara(conUno.misiones.first { it.id == "quadro-2" }))
        assertEquals(listOf("quadro-3"), PlanDeMisiones.tomar(conUno, null, PilotoDeMisiones(), quien).map { it.id })
        // Tres en curso de la anterior: el tablero está lleno («até 3 no total»).
        val lleno = lista(3, anterior, anterior.replace("\"id\":1", "\"id\":4"), anterior.replace("\"id\":1", "\"id\":5"), ofrecido)
        assertEquals(1 to 1, lleno.vagas["quadro"])
        assertTrue(lleno.sinVagaPara(lleno.misiones.first { it.id == "quadro-2" }))
        // Sin contratos en curso: una vaga, como en la v1.275.
        assertEquals(0 to 1, lista(0, ofrecido).vagas["quadro"])
    }

    @Test
    fun `sin las vagas del tablero la faixa sigue siendo de uno a la vez`() {
        // Como el juego: sin `vagas`, el tablero cuenta 0 de 3 y la faixa sigue con su vaga de uno. Antes no había tope: el piloto tomaba
        // el ofrecido con uno de esta faixa en curso, y el servidor lo rechazaba («uno a la vez»).
        val e = EstadoMisionesV2()
        e.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[],"execucao":{"maximo":3,"aceitas":[]}}""")
        e.aplicar("""{"v":1,"tipo":"quadro","faixa":"41-55","simultaneidade":"uma","missoes":[$enCurso,$ofrecido]}""")
        val l = LectorDeMisiones.leer(e.comoLista())!!
        assertEquals(1 to 1, l.vagas["quadro"])
        assertEquals(listOf("quadro-3"), PlanDeMisiones.tomar(l, null, PilotoDeMisiones(), quien).map { it.id })
    }
}
