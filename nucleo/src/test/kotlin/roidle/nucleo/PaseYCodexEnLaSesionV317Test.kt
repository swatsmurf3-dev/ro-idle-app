package roidle.nucleo

import org.json.JSONObject
import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.317, en la sesión: el cambio de una misión del Pase de Batalla («Trocar missão», CZ 4026) con lo que contestó el juego en el
 * registro, y los escalones del Codex de cada especie guardados con el nombre del personaje al leer el retrato (ZC 4067).
 */
class PaseYCodexEnLaSesionV317Test {
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L

    @After fun limpiar() { HitosDelCodex.olvidarTodo() }

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto }
    private fun pedidos(id: Int) = red.enviados.map { it.second }.filter { Lector(it).u16() == id }
        .map { JSONObject(String(it, 4, it.size - 4, Charsets.UTF_8)) }

    private fun entrar() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Angelito", 12, 0, "prontera")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "prontera", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    private fun temporada(rev: Int, mision: String, resultado: String = "") = ServidorFalso.json(4027, """{"v":2,"rev":$rev,$resultado
        "passe":{"nivel":3,"niveis":50,"xpNoNivel":10,"xpPorNivel":100,"diarias":{"objetivos":[$mision],"concluidas":0,"queContam":3},
        "trocaDeMissao":{"precoZeny":50000,"pode":true}}}""")

    private val texto = "la misión «Derrote 30 Baphomet» de Angelito por otro monstruo (es un jefe y el bot no los caza; 50.000 z)"

    @Test fun `cambia la mision y dice lo que contesto el juego`() {
        entrar()
        // Sin la temporada todavía, no hay con qué pedirlo.
        assertFalse(sesion.cambiarMisionDelPase("d1", texto))
        llega(temporada(5, """{"id":"d1","texto":"Derrote 30 Baphomet","mobId":1039,"alvo":30,"progresso":0,"trocavel":true}"""))
        assertTrue(sesion.cambiarMisionDelPase("d1", texto))
        assertTrue("Pase de Batalla: cambio $texto." in lineas(), lineas())
        val p = pedidos(4026).last()
        assertEquals("trocar-missao", p.getString("acao")); assertEquals("d1", p.getString("id")); assertEquals(5, p.getInt("base"))
        // Mientras espera la respuesta, no pide otro.
        assertFalse(sesion.cambiarMisionDelPase("d1", texto))
        llega(temporada(6, """{"id":"d1","texto":"Derrote 30 Poring","mobId":1002,"alvo":30,"progresso":0,"trocavel":true}""",
            """"resultado":{"acao":"trocar-missao","ok":true},"""))
        assertTrue("Pase de Batalla: cambié $texto; ahora: Derrote 30 Poring." in lineas(), lineas())
    }

    @Test fun `si el juego no deja cambiarla lo dice`() {
        entrar()
        llega(temporada(5, """{"id":"d1","texto":"Derrote 30 Baphomet","mobId":1039,"alvo":30,"progresso":0,"trocavel":true}"""))
        assertTrue(sesion.cambiarMisionDelPase("d1", texto))
        llega(temporada(6, """{"id":"d1","texto":"Derrote 30 Baphomet","mobId":1039,"alvo":30,"progresso":0,"trocavel":true}""",
            """"resultado":{"acao":"trocar-missao","ok":false,"texto":"Zeny insuficiente"},"""))
        assertTrue("Pase de Batalla: no pude cambiar $texto (Zeny insuficiente)." in lineas(), lineas())
        // Ya contestó: se puede volver a pedir.
        assertTrue(sesion.cambiarMisionDelPase("d1", texto))
    }

    @Test fun `los escalones del Codex quedan con el nombre del personaje`() {
        entrar()
        llega(ServidorFalso.json(4067, """{"v":2,"rev":4,"pontos":{"disponiveis":0},"tetoDeNivel":20,
            "eixos":[{"eixo":"ataque","nivel":3,"custoDoProximo":4,"recusa":"sem-ponto","porNivel":100}],
            "especies":[{"mobId":1002,"abates":900,"degraus":1}],
            "ganhoDePontos":{"porDegrau":1,"degrausPorCategoria":{"comum":[300,1000,5000,20000]}}}"""))
        val h = assertNotNull(HitosDelCodex.de("Angelito"))
        assertEquals(HitosDelCodex.Especie(900, 1), h.especies[1002])
        // Con los pesos de quien pega con armas: el Ataque físico, 1 % por nivel a 4 puntos.
        assertEquals(0.25, h.rindePunto, 1e-9)
        // Un parcial suma las especies nuevas.
        llega(ServidorFalso.json(4067, """{"v":3,"de":4,"rev":5,"especies":[{"mobId":1063,"abates":300,"degraus":1}]}"""))
        assertEquals(HitosDelCodex.Especie(300, 1), assertNotNull(HitosDelCodex.de("Angelito")).especies[1063])
        assertEquals(HitosDelCodex.Especie(900, 1), assertNotNull(HitosDelCodex.de("Angelito")).especies[1002])
    }
}
