package roidle.nucleo

import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.271 · Los agresivos que el bot ignora (Angel: «a veces por ignorar a muchos otros se juntan y termina muriendo el personaje»). El bot
 * del juego no ataca a una especie desmarcada aunque te pegue: un agresivo ignorado no se va y se juntan. Al cazar a uno solo, la app saca
 * de la lista a los agresivos que hacen daño y se vencen (el bot también los mata); los que no hacen daño y los que no se vencen siguen
 * ignorados, y estos últimos cuentan en el riesgo del mapa (se te juntan, hasta 3).
 */
class IgnoradosV271Test {
    private val datos = DatosDelJuego.delRecurso()
    private val espada = EnMochila(1, 1101, 4, 1, 0x02, 0)
    private val camisa = EnMochila(2, 2301, 4, 1, 0x10, 0)
    private fun espadachin(nivel: Int = 30, hp: Int = 900, vit: Int = 20) =
        Luchador.armar(nivel, Atributos(50, 20, vit, 1, 20, 1), hp, emptyMap(), listOf(espada, camisa), datos)
    private fun novato() = Luchador.armar(5, Atributos(5, 5, 5, 1, 5, 1), 120, emptyMap(), emptyList(), datos)
    private fun fuerte() = Luchador.armar(80, Atributos(80, 40, 60, 1, 50, 1), 8000, emptyMap(), listOf(espada, camisa), datos)
    private fun quien(nombre: String, yo: Luchador) = listOf(CazaEnGrupo.Miembro(nombre, yo))

    /** Campo de Geffen (02): Coco, Smokie y Yoyo (pasivos), 60 Orc Warrior (agresivo) y el Orc Hero (MVP, agresivo). */
    private val geffen = "gef_fild02"
    private val coco = 1104; private val smokie = 1056; private val orco = 1023; private val yoyo = 1057; private val heroe = 1087
    private val todosMenosYoyo = listOf(coco, smokie, orco, heroe)

    @Before fun antes() = Ignorados.olvidar()
    @After fun despues() { Ignorados.olvidar(); MotorDeCaza.olvidarCalculos() }

    @Test fun `el bot tambien mata a los agresivos que hacen dano y vence`() {
        val yo = espadachin()
        val m = assertNotNull(datos.monstruo(orco, geffen))
        println("Orc Warrior contra el espadachín 30: ${MotorDeCaza.dpsContra(yo, m)} HP/s; recupera ${MotorDeCaza.regenNatural(yo)}")
        val j = Ignorados.juzgar(todosMenosYoyo, geffen, quien("Ana", yo), datos)
        assertEquals(listOf(orco), j.defender.map { it.id })
        // Los pasivos y el MVP quedan como estaban, en el mismo orden.
        assertEquals(listOf(coco, smokie, heroe), j.ignorar)
        assertTrue(j.peligrosos.isEmpty() && j.inofensivos.isEmpty())
        val texto = assertNotNull(j.texto())
        println(texto)
        assertTrue("el bot también mata a Orc Warrior" in texto && "es agresivo" in texto, texto)
        // Con la lista protegida, ya no hay ninguno que se te junte.
        val r = assertNotNull(MotorDeCaza.rendimiento(geffen, yo, datos, null, j.ignorar.toSet()))
        assertTrue(r.ignoradosEncima.vacia)
        assertTrue(r.notas.none { "se te juntan" in it }, r.notas.toString())
    }

    @Test fun `los que no hacen dano aunque se junten siguen ignorados`() {
        // La Alcantarilla de Prontera (F1): el Familiar es agresivo, pero a uno de nivel 80 con VIT 60 le quita 1 por golpe.
        val yo = fuerte()
        val familiar = assertNotNull(datos.monstruo(1005, "prt_sewb1"))
        assertFalse(Ignorados.haceDano(yo, familiar), "${MotorDeCaza.dpsContra(yo, familiar)} contra ${MotorDeCaza.regenNatural(yo)}")
        val j = Ignorados.juzgar(listOf(1005, 1175), "prt_sewb1", quien("Ana", yo), datos)
        assertEquals(listOf(1005, 1175), j.ignorar)
        assertEquals(listOf(1005), j.inofensivos.map { it.id })
        assertFalse(j.dice)
        assertEquals(null, j.texto())
    }

    @Test fun `los que hacen dano y no vence siguen ignorados y suben el riesgo del mapa`() {
        val yo = novato()
        val j = Ignorados.juzgar(todosMenosYoyo, geffen, quien("Ana", yo), datos)
        assertEquals(listOf(orco), j.peligrosos.map { it.id })
        assertEquals(todosMenosYoyo, j.ignorar)
        assertTrue("ojo con Orc Warrior" in assertNotNull(j.texto()))
        // En el riesgo: se le juntan 3 (hay 60) y le pegan todo el rato.
        val r = assertNotNull(MotorDeCaza.rendimiento(geffen, yo, datos, null, j.ignorar.toSet()))
        assertEquals(3, r.ignoradosEncima.monstruos.size)
        assertEquals(3 * MotorDeCaza.dpsContra(yo, datos.monstruo(orco, geffen)!!), r.ignoradosEncima.dps, 1e-9)
        assertEquals(Riesgo.MORTAL, r.riesgo)
        val nota = r.notas.firstOrNull { "se te juntan" in it }
        println(r.notas.joinToString("\n"))
        assertTrue(nota != null && nota.startsWith("Agresivos: el bot ignora a Orc Warrior") && "(3 Orc Warrior)" in nota, r.notas.toString())
    }

    @Test fun `en grupo lo vencen entre los que pegan y basta que a uno le haga dano`() {
        // El novato no vence al Orc Warrior, el espadachín sí: la lista del líder vale para todos, el grupo lo mata (entre los dos; el que
        // recibe los golpes es el de más vida). Los Skeggiold del Santuario de Odín (3) no los vence ninguno solo y el grupo sí:
        // MiniJefesV248Test.
        val grupo = listOf(CazaEnGrupo.Miembro("Ana", espadachin()), CazaEnGrupo.Miembro("Bea", novato()))
        assertEquals(listOf(orco), Ignorados.juzgar(todosMenosYoyo, geffen, grupo, datos).defender.map { it.id })
        // El que solo apoya no pega: no lo vence.
        val apoyo = listOf(CazaEnGrupo.Miembro("Ana", espadachin(), ataca = false), CazaEnGrupo.Miembro("Bea", novato()))
        assertEquals(listOf(orco), Ignorados.juzgar(todosMenosYoyo, geffen, apoyo, datos).peligrosos.map { it.id })
        // Sin nadie, la lista tal cual.
        assertEquals(todosMenosYoyo, Ignorados.juzgar(todosMenosYoyo, geffen, emptyList(), datos).ignorar)
    }

    @Test fun `al ignorar a mano a un agresivo que hace dano avisa`() {
        val aviso = assertNotNull(Ignorados.avisoAlIgnorar(orco, geffen, novato(), datos))
        println(aviso)
        assertTrue(aviso.startsWith("Ojo: Orc Warrior es agresivo: ignorado, te ataca igual y no se va; con 3 encima te quitan ~"), aviso)
        // Los pasivos, el MVP y los que no hacen daño aunque se junten, no.
        assertEquals(null, Ignorados.avisoAlIgnorar(coco, geffen, novato(), datos))
        assertEquals(null, Ignorados.avisoAlIgnorar(heroe, geffen, novato(), datos))
        assertEquals(null, Ignorados.avisoAlIgnorar(1005, "prt_sewb1", fuerte(), datos))
        // Sin saber el mapa, cuenta 3.
        assertTrue("con 3 encima" in assertNotNull(Ignorados.avisoAlIgnorar(orco, null, novato(), datos)))
    }

    /** Un mapa de prueba: el Poring (el que se caza) y [otro] agresivo, con [cuantos]. */
    private fun mapaCon(otro: MonstruoInfo, cuantos: Int): DatosDelJuego {
        val base = datos.monstruos.getValue(1002)
        val info = DatosDelJuego.InfoMapa("Prueba", 100, 100, 1, listOf(base.id to 60, otro.id to cuantos))
        return DatosDelJuego(mapOf("prueba" to info), datos.objetos, monstruos = mapOf(base.id to base, otro.id to otro), combate = datos.combate)
    }

    @Test fun `la pila son hasta 3 de los que mas pegan y no mas de los que hay`() {
        val yo = espadachin()
        val fuerte = datos.monstruos.values.filter { it.ataca && !it.jefe && it.nivel in 40..60 && it.atkMax in 150..400 }.maxBy { it.atkMax }
        val otro = fuerte.copy(id = 990001, agresivo = true)
        val muchos = assertNotNull(MotorDeCaza.rendimiento("prueba", yo, mapaCon(otro, 40), null, setOf(990001)))
        assertEquals(3, muchos.ignoradosEncima.monstruos.size)
        val dos = assertNotNull(MotorDeCaza.rendimiento("prueba", yo, mapaCon(otro, 2), null, setOf(990001)))
        assertEquals(2, dos.ignoradosEncima.monstruos.size)
        assertTrue(dos.ignoradosEncima.dps < muchos.ignoradosEncima.dps)
        // En cada pelea, lo suyo durante la pelea.
        assertTrue(muchos.peleas.all { it.extraAgresivos >= muchos.ignoradosEncima.dps * it.segundos - 1e-6 })
        // Si no lo ignora, no hay pila: el bot lo mata (y a veces se suma a una pelea).
        val sinIgnorar = assertNotNull(MotorDeCaza.rendimiento("prueba", yo, mapaCon(otro, 40), null))
        assertTrue(sinIgnorar.ignoradosEncima.vacia)
        // Uno pasivo ignorado no se junta.
        val pasivo = assertNotNull(MotorDeCaza.rendimiento("prueba", yo, mapaCon(otro.copy(agresivo = false), 40), null, setOf(990001)))
        assertTrue(pasivo.ignoradosEncima.vacia)
        assertTrue(muchos.pocionesHora > pasivo.pocionesHora, "${muchos.pocionesHora} contra ${pasivo.pocionesHora}")
        assertTrue(muchos.riesgo.orden > pasivo.riesgo.orden)
    }

    @Test fun `el simulador de riesgo cuenta la pila entre pelea y pelea`() {
        val yo = espadachin(hp = 1500, vit = 20)
        val debil = datos.monstruos.getValue(1005).copy(id = 990002, agresivo = true, atkMin = 30, atkMax = 31)
        val roja = Pociones.de(listOf(501), datos)
        val con = assertNotNull(SimuladorDeRiesgo.simular("prueba", yo, mapaCon(debil, 40), null, setOf(990002), roja, 50, horas = 2.0))
        val sin = assertNotNull(SimuladorDeRiesgo.simular("prueba", yo, mapaCon(debil.copy(agresivo = false), 40), null, setOf(990002), roja, 50, horas = 2.0))
        println("simulador · con la pila: ${con.pocionesHora} pociones/h, ${con.muertesPorHora} muertes/h; sin: ${sin.pocionesHora}, ${sin.muertesPorHora}")
        assertTrue(con.pocionesHora > sin.pocionesHora + 10 || con.muertesPorHora > sin.muertesPorHora)
    }

    @Test fun `donde ya murio ignorando agresivos se defiende tambien de los que pegan menos`() {
        val yo = espadachin()
        val regen = MotorDeCaza.regenNatural(yo)
        // Uno que con 3 encima no pasa de lo que recupera, pero con 8 sí.
        val base = datos.monstruos.getValue(1005)
        val medio = listOf(1, 20, 30, 40).asSequence().flatMap { atk -> (300..20_000 step 50).asSequence().map { iv ->
            base.copy(id = 990003, agresivo = true, atkMin = atk, atkMax = atk, intervaloMs = iv) } }
            .first { m -> MotorDeCaza.dpsContra(yo, m).let { it * Ignorados.JUNTOS <= regen && it * Ignorados.JUNTOS_CAUTELA > regen } }
        val d = mapaCon(medio, 40)
        val ahora = 1_000_000L
        assertEquals(listOf(990003), Ignorados.proteger(listOf(990003), "prueba", quien("Ana", yo), d, ahora).ignorar)
        // Murió ahí ignorándolo: durante 6 h se cuenta con 8 juntos y el bot lo mata.
        assertTrue(Ignorados.murio("Ana", "prueba@2", listOf(990003), d, ahora))
        assertTrue(Ignorados.enCautela("ana", "prueba", ahora + 1))
        val j = Ignorados.proteger(listOf(990003), "prueba", quien("Ana", yo), d, ahora + 1)
        assertEquals(emptyList(), j.ignorar)
        assertTrue(j.cautela && "ya se murió aquí" in assertNotNull(j.texto()))
        // En grupo basta con que uno haya muerto ahí.
        assertTrue(Ignorados.proteger(listOf(990003), "prueba", quien("Bea", yo) + quien("Ana", yo), d, ahora + 1).cautela)
        assertFalse(Ignorados.enCautela("Ana", "prueba", ahora + Ignorados.CAUTELA_MS))
        // Sin agresivos de ese mapa en su lista, no cuenta.
        assertFalse(Ignorados.murio("Bea", "prueba", listOf(1002), d, ahora))
        assertFalse(Ignorados.murio("Bea", "otro", listOf(990003), d, ahora))
    }

    @Test fun `lo juzgado se recuerda una hora y la lista sale en el orden que llega`() {
        val ahora = 5_000_000L
        val j = Ignorados.proteger(todosMenosYoyo, geffen, quien("Ana", espadachin()), datos, ahora)
        assertEquals(listOf(coco, smokie, heroe), j.ignorar)
        // El mismo personaje (nombre, nivel y clase) con otro HP: lo de antes, sin cambiar la config a cada buff.
        val conBuff = espadachin(hp = 9000, vit = 90)
        assertEquals(listOf(orco), Ignorados.proteger(todosMenosYoyo.reversed(), geffen, quien("Ana", conBuff), datos, ahora + 60_000).defender.map { it.id })
        assertEquals(listOf(heroe, smokie, coco), Ignorados.proteger(todosMenosYoyo.reversed(), geffen, quien("Ana", conBuff), datos, ahora + 60_000).ignorar)
        // Pasado el rato, se vuelve a juzgar con lo de ahora.
        val despues = Ignorados.proteger(todosMenosYoyo, geffen, quien("Ana", conBuff), datos, ahora + Ignorados.VIGENCIA_MS)
        println("con más HP y VIT: ${despues.texto()} · inofensivos ${despues.inofensivos.map { it.nombre }}")
        // Otro nivel no usa lo recordado.
        val otroNivel = Ignorados.proteger(todosMenosYoyo, geffen, quien("Ana", novato()), datos, ahora + 60_000)
        assertEquals(listOf(orco), otroNivel.peligrosos.map { it.id })
    }

    @Test fun `el piloto de misiones caza con la lista protegida`() {
        fun mapa(id: String, vararg mobs: Int) = MapaDelCatalogo(id, id, "", 20, 20, 22.0, 30, mobs.map { MonstruoDelMapa(it, "m$it", emptyList()) }, 100.0, 100.0, false)
        val catalogo = Catalogo(listOf(mapa(geffen, coco, smokie, orco, yoyo, heroe)), 0, emptyList(), emptyMap(), null, null)
        val mision = Mision("yoyo", "Yoyos", "", "caca", "em-andamento", true, false, true, false, 0, "", null,
            listOf(Objetivo("matar-$yoyo", "Caçar 10 Yoyo", 2, 10, geffen, "Campo de Geffen", null, mob = yoyo)), emptyList())
        val lista = ListaDeMisiones(listOf(mision), null, 0)
        val p = PilotoDeMisiones().apply { agregar("yoyo"); nivelPersonaje = 30 }
        val antes = p.decidir(lista, catalogo, "prontera", ahora = 1_000L) as PasoPiloto.Cazar
        assertEquals(setOf(coco, smokie, orco, heroe), antes.ignorar!!.toSet())
        val pedidos = ArrayList<Pair<String, List<Int>>>()
        p.protegerIgnorados = { m, l -> pedidos += m to l; Ignorados.proteger(l, m, quien("Ana", espadachin()), datos).ignorar }
        val paso = p.decidir(lista, catalogo, "prontera", ahora = 2_000L) as PasoPiloto.Cazar
        assertEquals(setOf(coco, smokie, heroe), paso.ignorar!!.toSet())
        assertEquals(geffen, pedidos.single().first)
        // Lo que no se sabe (null) no se toca.
        val sinMapa = PilotoDeMisiones().apply { agregar("yoyo"); protegerIgnorados = { _, _ -> error("no se llama") } }
        val vacio = Catalogo(emptyList(), 0, emptyList(), emptyMap(), null, null)
        assertEquals(null, (sinMapa.decidir(lista, vacio, "prontera", ahora = 1_000L) as PasoPiloto.Cazar).ignorar)
    }

    @Test fun `el pase cuenta solo los de su monstruo entre los que mata`() {
        val yo = espadachin()
        // Solo el Campo de Geffen (02), con 100 abates por hora y seguro: lo que cambia es la lista y la parte del Yoyo.
        val simular = { m: String, _: Set<Int> -> if (m == geffen) 100.0 to Riesgo.SEGURO else null }
        val sin = assertNotNull(PilotoDelPase.mapaPara(yoyo, 30, datos, null, simular = simular))
        assertEquals(geffen, sin.mapa)
        assertEquals(100.0, sin.abatesHora, 1e-9)
        assertTrue(orco in sin.ignorar)
        val con = assertNotNull(PilotoDelPase.mapaPara(yoyo, 30, datos, null, proteger = { m, l -> Ignorados.proteger(l, m, quien("Ana", yo), datos).ignorar.toSet() },
            simular = simular))
        // Se defiende del Orc Warrior: el Yoyo es 10 de los 70 que mata (Coco y Smokie, ignorados; el Orc Hero es MVP).
        assertEquals(listOf(coco, smokie, heroe).sorted(), con.ignorar)
        assertEquals(100.0 * 10 / 70, con.abatesHora, 1e-9)
        assertEquals(10.0 / 70.0, PilotoDelPase.parteDe(yoyo, geffen, setOf(coco, smokie, heroe), datos), 1e-9)
        assertEquals(1.0, PilotoDelPase.parteDe(yoyo, geffen, setOf(coco, smokie, orco, heroe), datos), 1e-9)
    }
}
