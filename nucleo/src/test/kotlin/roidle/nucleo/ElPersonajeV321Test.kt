package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.321, la revisión de errores del personaje: el Codex con el nombre del juego, el diálogo del Mestre que se vuelve a abrir, lo que usa
 * el bot sin lo apagado, el acierto de las habilidades, el espíritu de los Transcendentales y el Ataque Generalizado, como el cliente,
 * el motor y la wiki del juego.
 */
class ElPersonajeV321Test {
    private val datos = DatosDelJuego.delRecurso()
    private val t = datos.combate!!

    @Test fun `el Codex llama a cada atributo como el juego en espanol`() {
        val catalogo = CatalogoOficial.delRecurso()!!
        // Los nombres del cliente (`PN` de Online.js) y su traducción oficial: «Acerto» es «Precisión» (la app decía «Acierto»).
        val delCliente = mapOf("ataque" to "Ataque físico", "ataqueMagico" to "Ataque mágico", "defesa" to "Defesa física",
            "defesaMagica" to "Defesa mágica", "regenHp" to "Recuperação de HP", "regenSp" to "Recuperação de SP", "hpMax" to "HP máximo",
            "spMax" to "SP máximo", "aspd" to "Velocidade de ataque", "recarga" to "Redução de recarga", "esquiva" to "Esquiva", "acerto" to "Acerto")
        for ((eje, pt) in delCliente) assertEquals(catalogo.traducir(pt), PuntosDelCodex.nombre(eje), eje)
        assertEquals("Precisión", PuntosDelCodex.nombre("acerto"))
        val resumen = PuntosDelCodex.resumen(PuntosDelCodex.Estado(null, 0, listOf(PuntosDelCodex.Eje("acerto", 3, 4, null, 100, "pontos")), 20))
        assertTrue("Precisión Nv 3" in resumen, resumen)
    }

    /** Manos de prueba (como las de [CambioDeClaseTest]): anotan lo enviado. */
    private class Manos : ManosDelMandado {
        var t = 1_000_000L
        override val ahora get() = t
        override var mapaActual = "prt_fild08"
        override var posicion: Pair<Int, Int>? = 50 to 50
        override val zeny = 0L
        var npcs: List<Entidad> = emptyList()
        val enviados = ArrayList<ByteArray>()
        val viajes = ArrayList<String>()
        override fun entidades(): Collection<Entidad> = npcs
        override fun mochila() = Mochila()
        override fun enviar(b: ByteArray) { enviados += b }
        override fun viajar(mapa: String) { viajes += mapa }
        override fun apagarBot() {}
        override fun volverACazar(mapa: String, config: JSONObject?) {}
        override fun linea(t: String) {}
        fun ids() = enviados.map { (it[0].toInt() and 0xff) or ((it[1].toInt() and 0xff) shl 8) }
    }

    @Test fun `el Mestre que vuelve a abrir su dialogo despues de cerrarlo no se queda con el menu abierto`() {
        val esp = datos.clases.getValue("Swordman")
        val v = MandadoDeClase(esp, "Espadachim", esp.troca?.mestre, "Mestre dos Espadachins", "izlude_in", "mestre-espadachim", "prt_fild08",
            PlanDeClase.otras("Novice", "Swordman", datos.clases))
        val m = Manos()
        v.tic(m, false, 0)
        m.mapaActual = "izlude_in"; m.posicion = 74 to 170; m.npcs = listOf(Entidad(5001, 6, "Swordman", 74, 172))
        m.t += 1_000; v.tic(m, false, 0); m.t += 1_000; v.tic(m, false, 0)
        assertEquals(MandadoDeClase.Fase.DIALOGO, v.fase); assertTrue(TiendaPaquetes.CZ_CONTACTNPC in m.ids())
        v.dialogoTexto(5001, "Deseja se tornar um Espadachim?")
        v.menu(m, 5001, "Sim:Não")
        v.cerrado(m, 5001)
        assertEquals(MandadoDeClase.Fase.CONFIRMAR, v.fase)
        // El mismo NPC abre otro diálogo (la sesión pasa cada paquete primero por adoptar) con un menú que no nombra su clase.
        val antes = m.enviados.size
        v.adoptar(m, 5001)
        v.menu(m, 5001, "Quero ser Mago:Sair")
        assertTrue(v.terminado); assertFalse(v.exito)
        // Lo suelta como el cliente: cancela el menú (255). Antes lo daba por cerrado y el menú se quedaba abierto en el servidor.
        val despues = m.enviados.drop(antes)
        assertEquals(1, despues.count { (it[0].toInt() and 0xff) == 184 && (it[6].toInt() and 0xff) == 255 })
    }

    @Test fun `lo que usa el bot no cuenta lo apagado y el Caballero no sube al Peco Peco por una habilidad apagada`() {
        val apagada = JSONObject("""{"skills":{"geral":[{"skillId":57},{"skillId":5}],"porSkill":{"57":{"ativa":false,"especies":null},
            "62":{"ativa":true,"especies":null}}},"suporte":{"lista":[{"skillId":34}]}}""")
        val usa = Maestrias.queUsaElBot(apagada)
        assertFalse(Maestrias.BRANDIR_LANZA in usa, "Blandir Lanza está apagada: el bot la salta")
        assertTrue(5 in usa); assertTrue(62 in usa); assertTrue(34 in usa)
        val niveles = mapOf(Maestrias.MONTARIA to 1, Maestrias.BRANDIR_LANZA to 5)
        assertNull(Montura.porQue(niveles, usa))
        // Encendida, sí: solo sale montado.
        val encendida = JSONObject(apagada.toString().replace("\"ativa\":false", "\"ativa\":true"))
        assertTrue(Maestrias.BRANDIR_LANZA in Maestrias.queUsaElBot(encendida))
        assertNotNull(Montura.porQue(niveles, Maestrias.queUsaElBot(encendida)))
    }

    @Test fun `el bono de acierto de la habilidad multiplica la probabilidad cruda como el motor`() {
        val espada = EnMochila(1, 1101, 4, 1, 0x02, 0)
        val camisa = EnMochila(2, 2301, 4, 1, 0x10, 0)
        val yo = Luchador.armar(40, Atributos(50, 20, 20, 1, 30, 1), 1500, emptyMap(), listOf(espada, camisa), datos, "Swordman")
        val m = datos.monstruos.getValue(1023)
        // [crudo] = 80 + HIT − esquiva del monstruo. Lo que acierta la habilidad: su daño por uso contra el mismo con un HIT que siempre acierta.
        fun acierto(h: HabilidadOfensiva, crudo: Int, investigacion: Int = 0): Double {
            val l = yo.copy(hit = m.flee - 80 + crudo, nivelInvestigacion = investigacion)
            val seguro = yo.copy(hit = m.flee + 1_000, nivelInvestigacion = investigacion)
            val p = MotorDeCaza.pelea(l, m, t, 1.0, 100) { 0 }
            val ps = MotorDeCaza.pelea(seguro, m, t, 1.0, 100) { 0 }
            return EstrategiaDeHabilidades.danoPorUso(l, p, h, t) / EstrategiaDeHabilidades.danoPorUso(seguro, ps, h, t)
        }
        val golpe = datos.habilidad(5, 10, "")!!      // Golpe Fulminante 10: +50 %
        val impacto = datos.habilidad(7, 10, "")!!    // Impacto Explosivo 10: +100 %
        val perforar = datos.habilidad(56, 10, "")!!  // Perforar 10: +50 %
        assertEquals(50, golpe.hitExtra); assertEquals(100, impacto.hitExtra); assertEquals(50, perforar.hitExtra)
        // Al 40 %: 40 + 20 = 60 % (antes 40 + 50 puntos = 90 %).
        assertEquals(0.60, acierto(golpe, 40), 1e-9)
        assertEquals(0.60, acierto(perforar, 40), 1e-9)
        assertEquals(0.80, acierto(impacto, 40), 1e-9)
        // Contra uno que esquiva casi todo: −20 − 10, el piso de 5 % (antes 5 % + 50 = 55 %).
        assertEquals(0.05, acierto(golpe, -20), 1e-9)
        // 90 + 45: el tope.
        assertEquals(1.0, acierto(golpe, 90), 1e-9)
        // La Investigación de Armamento 10 va después del bono: 60 × 1,2 = 72 % (antes 48 % + 50 = 98 %).
        assertEquals(0.72, acierto(golpe, 40, investigacion = 10), 1e-9)
        // El golpe normal no cambia: 40 % y con la Investigación 48 %.
        assertEquals(40.0, MotorDeCaza.pelea(yo.copy(hit = m.flee - 40), m, t, 1.0, 100) { 0 }.aciertoPct, 1e-9)
        assertEquals(48.0, MotorDeCaza.pelea(yo.copy(hit = m.flee - 40, nivelInvestigacion = 10), m, t, 1.0, 100) { 0 }.aciertoPct, 1e-9)
    }

    private fun luchador(clase: String, arma: Int, atr: Atributos, nivel: Int): Luchador =
        Luchador.armar(nivel, atr, 5000, emptyMap(), listOf(EnMochila(1, arma, 5, 1, 0x02, 0)), datos, clase, sumarEquipo = true)

    private fun persona(nombre: String, yo: Luchador, da: Map<Int, Int> = emptyMap(), niveles: Map<Int, Int> = emptyMap()) =
        Buffs.Persona(nombre, yo, da.mapValues { Buffs.Dado(it.value, true) }, emptyMap(), false, 300, niveles + da)

    private fun Atributos.lista() = listOf(str, agi, vit, int, dex, luk)

    @Test fun `el espiritu de los Transcendentales sube cada atributo hasta el nivel menos 10`() {
        val sl = persona("SL", luchador("Soul_Linker", 1601, Atributos(1, 1, 1, 90, 50, 1), 80), niveles = mapOf(Actuaciones.ESP_TRANSCENDENTAIS to 1))
        // Nivel 60: hasta 50. La FUE de 50 no sube; los demás, hasta 50 (antes +50 a todos: FUE 100).
        val e60 = persona("E", luchador("Swordman_High", 1101, Atributos(50, 30, 30, 1, 20, 1), 60))
        val (l60, nota) = Actuaciones.espiritu(e60, listOf(e60, sl))!!
        assertEquals(e60.yo.atributos.lista().map { maxOf(it, 50) }, l60.atributos.lista())
        assertTrue("hasta 50" in nota, nota)
        // Nivel 30: hasta 20.
        val e30 = persona("E", luchador("Swordman_High", 1101, Atributos(50, 30, 30, 1, 20, 1), 30))
        assertEquals(e30.yo.atributos.lista().map { maxOf(it, 20) }, Actuaciones.espiritu(e30, listOf(e30, sl))!!.first.atributos.lista())
        // Con todo ya arriba, nada.
        val alto = persona("E", luchador("Swordman_High", 1101, Atributos(60, 60, 60, 60, 60, 60), 60))
        assertNull(Actuaciones.espiritu(alto, listOf(alto, sl)))
        // Mira los de base, sin los buffs del grupo: con la Bendición de un Sacerdote (+10 FUE), la FUE de 45 queda en 45 + 5 + 10 = 60.
        val e45 = persona("E", luchador("Swordman_High", 1101, Atributos(45, 30, 30, 1, 20, 1), 60))
        val sacerdote = persona("P", luchador("Priest", 1501, Atributos(1, 1, 1, 80, 50, 1), 80), da = mapOf(Buffs.BENDICION to 10))
        val conBendicion = Buffs.deGrupo(listOf(e45, sl, sacerdote)).getValue("E")
        assertEquals(e45.yo.atributos.str + 5 + 10, conBendicion.atributos.str)
    }

    @Test fun `Ataque Generalizado solo con escopeta`() {
        assertTrue(ReglasHabilidades.compatibleArma(520, "Shotgun"))
        assertFalse(ReglasHabilidades.compatibleArma(520, "Grenade"), "«Apenas com Espingardas»")
        assertTrue(ReglasHabilidades.compatibleArma(521, "Grenade"))
    }

    @Test fun `el area de Ataque Generalizado segun el nivel`() {
        // 3×3 en los niveles 1 a 3, 5×5 en 4 a 6, 7×7 en 7 a 9 y 9×9 en el 10 (antes, 9×9 en todos).
        assertEquals(listOf(9, 9, 9, 25, 25, 25, 49, 49, 49, 81), (1..10).map { DanoEnArea.casillas(datos.habilidad(520, it, "")!!) })
    }
}
