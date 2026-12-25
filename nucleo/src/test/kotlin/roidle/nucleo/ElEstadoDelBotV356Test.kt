package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals

/**
 * v1.356: la línea del estado del bot ([EstadoBot.frase]) con los 36 códigos que el cliente del juego sabe decir (su tabla de estados,
 * 2.0.0-20261224115506). Doce no los conocía la app y salían con el código en portugués («Indo ao armazem», «Suspenso manual»,
 * «Voltando a caca»); ahora van como los dice el juego en español (su catálogo: «Yendo al almacén», «Pausado por el control manual»…).
 */
class ElEstadoDelBotV356Test {
    private fun frase(codigo: String) = EstadoBot.leer("""{"ligado":true,"status":{"codigo":"$codigo"}}""")!!.frase()

    @Test fun `los doce estados que faltaban salen como en el juego en espanol`() {
        val nuevos = mapOf(
            "suspenso-manual" to "Pausado por el control manual",
            "sentado" to "Descansando",
            "falha-operacional" to "Falla operativa",
            "preparando-municao" to "Cambiando de flecha",
            "flecha-fixa-indisponivel" to "La flecha elegida se acabó",
            "habilidade-vetada-na-area" to "Habilidad vetada en el área",
            "indo-ao-armazem" to "Yendo al almacén",
            "guardando-itens" to "Guardando objetos en el almacén",
            "comprando" to "Comprando en la tienda",
            "voltando-a-caca" to "Volviendo a la caza",
            "armazem-indisponivel" to "Almacén no disponible",
            "usando-asa-de-mosca" to "Usando Ala de mosca",
        )
        for ((codigo, texto) in nuevos) assertEquals(texto, frase(codigo), codigo)
    }

    @Test fun `los que ya conocia siguen igual`() {
        val antes = mapOf(
            "controle-manual" to "Control manual", "procurando-alvo" to "Buscando objetivo", "patrulhando" to "Recorriendo el mapa",
            "indo-ate-alvo" to "Yendo al objetivo", "atacando" to "Atacando", "sem-alvo-valido" to "Sin objetivo válido",
            "sem-acao-viavel" to "Sin ataque posible (falta SP o munición)", "caca-desligada" to "Caza apagada en la config", "morto" to "Murió",
            "alvo-inalcancavel" to "Objetivo fuera de alcance", "recuperando-hp" to "Tomando poción de HP", "recuperando-sp" to "Tomando poción de SP",
            "curando" to "Curando", "mantendo-buffs" to "Renovando buffs", "descansando" to "Descansando", "coletando" to "Recogiendo",
            "sem-municao-compativel" to "Sin munición que hiera al objetivo", "alvo-imune" to "Objetivo inmune a su ataque",
            "sem-sp-para-habilidade" to "Sin SP para la habilidad", "habilidade-em-recarga" to "Habilidad en recarga",
            "seguindo-lider" to "Siguiendo al líder", "apoiando" to "Apoyando al grupo",
            "mantendo-pocao-de-velocidade" to "Tomando poción de velocidad", "mapa-sem-bot" to "Ciudad: aquí no hay bot",
        )
        for ((codigo, texto) in antes) assertEquals(texto, frase(codigo), codigo)
        // Con el monstruo, como antes.
        assertEquals("Atacando Poring", EstadoBot.leer("""{"ligado":true,"status":{"codigo":"atacando","alvo":{"nome":"Poring"}}}""")!!.frase())
    }
}
