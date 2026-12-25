package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.273: la app se adapta sola cuando cambia el juego (PLAN_PROGRESION.md, fase 10.2; `herramientas/adaptar.py` y la sesión automática
 * de CLAUDE.md). La primera adaptación hecha con la herramienta: el motor del contenido 278 (la 1.1.19 del juego, 17-dic-2026) y la
 * traducción del juego con la Costurera, el Fragmento de Catalizador de Runa, el aviso de la venta y el del efecto que todavía dura.
 */
class AdaptacionV273Test {
    private val datos = DatosDelJuego.delRecurso()
    private val juego = JSONObject(DatosDelJuego::class.java.getResourceAsStream("/roidle/nucleo/juego.json")!!.readBytes().toString(Charsets.UTF_8))

    /** La raíz del repositorio: la carpeta con herramientas/adaptar.py, subiendo desde donde corren las pruebas (nucleo/). */
    private val raiz: File = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "herramientas/adaptar.py").exists() }

    @Test fun `la app queda marcada con la copia de la que salen sus datos`() {
        // Si se pasan los datos de otra copia sin marcarla, la sesión automática adaptaría otra vez lo mismo (y al revés, marcar sin
        // pasarlos la dejaría atrás sin aviso).
        val como = "pasa los datos y marca la copia: python3 -I herramientas/adaptar.py --aplicar --marcar"
        val copia = JSONObject(File(raiz, "herramientas/adaptacion/estado.json").readText()).getJSONObject("copia").getJSONObject("motor")
        val app = juego.getJSONObject("motor")
        assertEquals(app.getInt("contenido"), copia.getInt("contenido"), como)
        assertEquals(app.getString("rev"), copia.getString("rev"), como)
        // Los textos del código de ese motor, para ver la próxima vez qué mecánicas cambiaron.
        val textos = JSONObject(File(raiz, "herramientas/adaptacion/motor-textos.json").readText())
        assertEquals(copia.getString("codigo"), textos.getString("codigo"), como)
        assertTrue(textos.getJSONArray("textos").length() > 100)
    }

    @Test fun `desde el motor 278 las balas de elemento vuelven a ir segun el arma`() {
        // El contenido 276 las daba sin depender del arma (v1.264); el 278 las vuelve a marcar «depende-da-arma»: su efecto no se suma. El 279 (v1.286) el 281 (v1.288) y el 283 (v1.302) siguen igual; el 287 (v1.325) y el 288 (v1.343) y el 289 (v1.363), también.
        assertEquals(289, juego.getJSONObject("motor").getInt("contenido"))
        val objetos = juego.getJSONArray("objetos")
        val balas = (0 until objetos.length()).map { objetos.getJSONArray(it) }.filter { it.getInt(0) in 13228..13232 }
        assertEquals(5, balas.size)
        balas.forEach { assertEquals("depende-da-arma", it.getJSONObject(11).getString("ef?"), it.getString(1)) }
        (13228..13232).forEach { assertNull(datos.objeto(it)!!.efectos, "bala $it") }
    }

    @Test fun `lo nuevo que manda el servidor sale como en el juego en espanol`() {
        val cat = assertNotNull(CatalogoOficial.compartido, "falta roidle/nucleo/catalogo-es.json")
        // 1.1.19: el juego rechaza un objeto si su efecto ya está puesto con la misma fuerza o más, y dice cuánto falta.
        assertEquals("El efecto de Manual de experiencia todavía dura 45 min. Úsalo de nuevo cuando termine.",
            cat.traducir("O efeito de Manual de Experiência ainda dura 45 min. Use de novo quando acabar."))
        assertEquals("El efecto de Poción Amarilla todavía dura 30 s. Úsalo de nuevo cuando termine.",
            cat.traducir("O efeito de Poção Amarela ainda dura 30 s. Use de novo quando acabar."))
        // La venta al NPC: «Marcar todo» ya no marca lo que usa el Bot, y el aviso los cuenta.
        assertEquals("Atención: incluye 3 consumibles que usa tu Bot.", cat.traducir("Atenção: inclui 3 consumíveis que o seu Bot usa."))
        assertEquals("Usado por el Bot", cat.traducir("Usado pelo Bot"))
        // El Fragmento de Catalizador de Runa (20 y zeny, un Catalizador) y la Costurera.
        assertEquals("¡Encontraste un Fragmento de Catalizador de Runa! Junta 20 y cámbialos por un Catalizador de Runa (doble clic en el fragmento).",
            cat.traducir("Você encontrou um Fragmento de Catalisador de Runa! Junte 20 e troque por um Catalisador de Runa (duplo clique no fragmento)."))
        assertEquals("Te faltan 5 fragmentos para cambiar por 1 Catalizador de Runa.",
            cat.traducir("Faltam 5 fragmentos para trocar por 1 Catalisador de Runa."))
        assertEquals("Tareas del día completas: 3 Hilos de Seda te esperan con la Costurera, en Prontera.",
            cat.traducir("Tarefas do dia completas: 3 Fios de Seda esperam por você na Costureira, em Prontera."))
    }
}
