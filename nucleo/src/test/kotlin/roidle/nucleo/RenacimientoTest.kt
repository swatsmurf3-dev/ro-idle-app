package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.185: el renacimiento automático (Angel: «automático está bien»). Con Base 99 y Job 50 en la 2ª clase de la build, la Valquiria;
 * después la 1ª clase T y la 2ª trascendida de la misma línea. Para lo demás una trascendida es su clase base.
 */
class RenacimientoTest {
    private val datos = DatosDelJuego.delRecurso()
    private val build = datos.builds.first { it.id == "cavaleiro-tyr" }

    private fun marcoRenacer(estado: String = "disponivel", faltas: String = "") = MarcoDeClase.leer(JSONObject("""
        {"v":1,"tipo":"marco","troca":{"id":"renascimento","estado":"$estado","titulo":"Renascimento","renascer":true,"faltas":[$faltas],
          "ofertas":[{"classe":"Novice_High","nomePt":"Aprendiz T","mestre":"Valquíria","cidade":"Valhalla","mapa":"valkyrie","viagem":"valquiria"}]},
         "provas":[],"caminho":[]}"""))

    @Test fun `el camino sigue despues de la segunda clase con el renacimiento`() {
        assertEquals(listOf("Novice", "Swordman", "Knight", "Novice_High", "Swordman_High", "Lord_Knight"), Trascendidas.camino(build))
        assertEquals("Novice_High", PlanDeClase.siguiente(build, "Knight"))
        assertEquals("Swordman_High", PlanDeClase.siguiente(build, "Novice_High"))
        assertEquals("Lord_Knight", PlanDeClase.siguiente(build, "Swordman_High"))
        assertNull(PlanDeClase.siguiente(build, "Lord_Knight"))
        // Las clases sin trascendida (Pistolero, Ninja, Taekwon) no cambian.
        val pistolero = datos.builds.first { it.camino.lastOrNull() == "Gunslinger" }
        assertEquals(pistolero.camino, Trascendidas.camino(pistolero))
    }

    @Test fun `las trascendidas se tratan como su clase base salvo para el cambio de clase`() {
        assertEquals("Knight", SeguirBuild.CLASES[4008]); assertEquals("Novice", SeguirBuild.CLASES[4001])
        assertEquals("Lord_Knight", Trascendidas.nombre(4008)); assertEquals("Knight", Trascendidas.nombre(7))
        assertEquals("Swordman", Trascendidas.base("Swordman_High")); assertEquals("Knight", Trascendidas.base("Knight"))
    }

    @Test fun `con 99 y 50 va con la Valquiria, y espera si falta algo`() {
        val p = PlanDeClase.decidir(build, true, "Knight", 50, 99, marcoRenacer(), datos.clases)
        val ir = assertIs<PasoDeClase.IrAlMestre>(p, p.toString())
        assertEquals("Novice_High", ir.destino.id); assertEquals("valkyrie", ir.mapa); assertEquals("valquiria", ir.viagem)
        // Sin el nivel base: nada todavía.
        assertIs<PasoDeClase.Nada>(PlanDeClase.decidir(build, true, "Knight", 50, 98, marcoRenacer(), datos.clases))
        // Con un requisito pendiente (el carrito, los puntos): espera y lo dice.
        val espera = PlanDeClase.decidir(build, true, "Knight", 50, 99, marcoRenacer("bloqueada", "\"Gaste todos os pontos de habilidade\""), datos.clases)
        assertTrue(espera is PasoDeClase.Esperar && "pontos" in espera.texto, espera.toString())
        // Antes de renacer gasta los puntos de habilidad que sobran.
        assertTrue(PlanDeClase.pideGastarPuntos(build, "Knight", 50, datos.clases))
    }

    @Test fun `en el menu de la Valquiria elige renascer aunque avise que recomienza`() {
        val objetivo = listOf("Aprendiz T", "Novice High", "Renascer", "Renascimento", "Rebirth", "Reborn")
        assertEquals(1, MandadoDeClase.opcion("Renascer:Agora não", objetivo, emptyList(), listOf("Você recomeça no nível 1 como Aprendiz T.")))
        // Un «Sim» a secas tras «recomeça»: solo si es el renacimiento.
        assertEquals(1, MandadoDeClase.opcion("Sim:Não", objetivo, emptyList(), listOf("Quer recomeçar a jornada?"), renacer = true))
        assertNull(MandadoDeClase.opcion("Sim:Não", objetivo, emptyList(), listOf("Quer recomeçar a jornada?")))
        // Desistir sigue sin contestarse.
        assertNull(MandadoDeClase.opcion("Sim:Não", objetivo, emptyList(), listOf("Quer desistir?"), renacer = true))
    }
}
