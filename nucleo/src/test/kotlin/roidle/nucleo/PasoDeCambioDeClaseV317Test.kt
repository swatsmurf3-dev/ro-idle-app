package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.317: el paso «Troca de Classe» de la Historia no se acepta ahí. En el juego, tocar «aceitar» en ese paso abre la pestaña del
 * Maestro de la clase y no le manda nada al servidor (`tratarToqueDaCronica`: `a==='aceitar'&&o===fje`, `fje='troca-de-classe'`);
 * el piloto mandaba «aceitar» con ese id por el canal de las misiones cada 20 s, y cada 10 min después del rechazo.
 */
class PasoDeCambioDeClaseV317Test {
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[{"mapa":"prt_fild08","rotulo":"Campo","regiao":"Prontera","nivelQueAbre":1,"nivelMedio":2,"nivelMinimo":1,"nivelMaximo":3,
        "monstros":[{"mobId":1002,"nome":"Poring","drops":[909]}],"expMedia":[3,2]}]}""")))

    private fun historia(id: String) = LectorDeHistoria.historia(JSONObject("""{"v":1,"tipo":"historia","capitulos":[{"numero":1}],"vaga":{},"atual":{"numero":2,"titulo":"O Caminho","passos":[
        {"numero":1,"id":"$id","tipo":"missao","titulo":"Troca de Classe","estado":"atual","acao":"aceitar"},
        {"numero":2,"id":"m1","tipo":"cacar","titulo":"Caçar Porings","estado":"a-seguir","mapa":"prt_fild08","atual":0,"total":10}]}}"""))!!

    @Test
    fun `el paso de la troca de classe espera al Maestro de la clase y no se manda`() {
        val p = PilotoDeMisiones(); p.agregar(PilotoDeMisiones.HISTORIA)
        val l = LectorDeMisiones.leer("""{"v":1,"missoes":[]}""")!!
        val paso = p.decidir(l, cat, null, historia(PilotoDeMisiones.PASO_DE_CAMBIO_DE_CLASE), null)
        assertTrue(paso is PasoPiloto.Esperar, "se mandaba: $paso")
        assertTrue(paso.texto.contains("Maestro de la clase"), paso.texto)
        // Ni con la tarjeta de la troca en la lista (no ejecutable, como la manda el servidor).
        val conTarjeta = LectorDeMisiones.leer("""{"v":1,"missoes":[{"id":"troca-de-classe","titulo":"Troca de Classe","estado":"disponivel","executavel":false,
            "aceita":false,"pronta":false,"objetivos":[{"id":"escolher-classe","descricao":"Fale com um Mestre","progresso":0,"alvo":1}],"recompensas":[]}]}""")!!
        assertTrue(p.decidir(conTarjeta, cat, null, historia(PilotoDeMisiones.PASO_DE_CAMBIO_DE_CLASE), null) is PasoPiloto.Esperar)
    }

    @Test
    fun `los demas pasos de aceptar se siguen mandando`() {
        val p = PilotoDeMisiones(); p.agregar(PilotoDeMisiones.HISTORIA)
        val l = LectorDeMisiones.leer("""{"v":1,"missoes":[]}""")!!
        assertEquals(PasoPiloto.AccionHistoria("aceitar", "segunda-profissao", "Troca de Classe"), p.decidir(l, cat, null, historia("segunda-profissao"), null))
        assertEquals(PasoPiloto.AccionHistoria("aceitar", "m0", "Troca de Classe"), p.decidir(l, cat, null, historia("m0"), null))
    }
}
