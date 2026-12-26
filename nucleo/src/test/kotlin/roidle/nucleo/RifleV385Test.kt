package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * La revisión de la build de Pistolero con rifle (v1.385; Angel: «quiero que revises también una build que me hiciste la de pistolero francotirador,
 * quiero que revises si es correcta actualmente y creo esa no debería usar desesperado»): sus habilidades, y lo que la app calculaba distinto del
 * motor del juego al medirla.
 */
class RifleV385Test {
    private val datos = DatosDelJuego.delRecurso()
    private val rifles = datos.builds.filter { it.id.startsWith("justiceiro-rifle") }

    // ── Las habilidades ──────────────────────────────────────────────────────

    @Test fun `las dos de rifle solo aprenden lo que sirve con rifle`() {
        assertEquals(2, rifles.size)
        for (b in rifles) {
            assertTrue(b.habilidades.none { it.id in setOf(504, 511, 515, 516, 517) }, "${b.id}: ${b.habilidades.map { it.nombre }}")
            assertEquals(47, b.habilidades.filter { it.id != 1 }.sumOf { it.nivel }, b.id)
            assertTrue(b.habilidades.all { ReglasHabilidades.compatibleArma(it.id, "Rifle") }, b.id)
            // Ni el texto la nombra como algo que use: solo para decir que no la aprende.
            assertTrue(b.porque.none { "Desperado" in it } && b.resumen.contains("Seguimiento"), b.id)
            assertTrue(b.cuidados.any { "Desperado" in it && "no las aprende" in it }, b.cuidados.joinToString("\n"))
        }
    }

    @Test fun `ninguna build del Pistolero aprende una habilidad que no sirve con su arma ni la pide otra`() {
        // Las de Bardo y Bailarina sí llevan una de arco: la usan de Arquero, y para cambiar de clase hay que gastar todos los puntos.
        val malas = datos.builds.flatMap { b ->
            LecturaCombate.armasPreferidas(b, false).map { arma ->
                val niveles = b.habilidades.associate { it.id to it.nivel }
                Triple(b.id, arma, Maestrias.inutilesConArma(niveles, arma) { id -> b.habilidades.first { it.id == id }.nombre })
            }
        }.filter { it.third.isNotEmpty() && it.first.startsWith("justiceiro") }
        assertEquals(emptyList(), malas)
    }

    @Test fun `cada paso de las del Pistolero cumple lo que pide el arbol`() {
        // Lo que pide cada una (wiki del juego, `preReq`).
        val pide = mapOf(511 to mapOf(509 to 1), 512 to mapOf(509 to 5), 514 to mapOf(512 to 5), 513 to mapOf(512 to 7), 506 to mapOf(500 to 2, 510 to 10),
            505 to mapOf(500 to 4, 513 to 5), 515 to mapOf(511 to 3), 516 to mapOf(515 to 5), 517 to mapOf(515 to 7, 516 to 5), 518 to mapOf(509 to 5),
            519 to mapOf(518 to 3), 520 to mapOf(519 to 5), 521 to mapOf(520 to 7))
        for (b in datos.builds.filter { it.id.startsWith("justiceiro") }) {
            val niveles = HashMap<Int, Int>()
            for ((h, nv) in SeguirBuild.ordenDeAprendizaje(b)) {
                pide[h.id]?.forEach { (otra, n) -> assertTrue((niveles[otra] ?: 0) >= n, "${b.id}: ${h.nombre} pide $otra en $n") }
                niveles[h.id] = nv
            }
        }
    }

    @Test fun `los puntos que sobran no van a habilidades de otra arma`() {
        val b = rifles.first()
        for (id in listOf(504, 511, 515, 516, 517, 518, 519, 520, 521)) assertFalse(LecturaCombate.sirveDeRelleno(b, id) && !ReglasHabilidades.compatibleArma(id, "Rifle"), "$id")
        for (id in listOf(511, 515, 516, 517, 501, 502, 503, 507, 508)) assertFalse(LecturaCombate.sirveDeRelleno(b, id), "$id")
        assertTrue(LecturaCombate.sirveDeRelleno(b, 513))
        // Una build sin arma fija, como siempre.
        assertTrue(LecturaCombate.sirveDeRelleno(datos.builds.first { it.id == "cavaleiro-agi" }, 55) && LecturaCombate.sirveDeRelleno(null, 516))
    }

    // ── La sesión: lo que sobra se guarda ────────────────────────────────────

    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    private var reloj = 1_000_000L
    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun subidas() = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_UPGRADE_SKILLLEVEL }.map { Lector(it, 2).u16() }
    private fun entrar() {
        val aid = 2000001L; val gid = 150001L
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Stravline", 99, 24, "prontera")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "prontera", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    @Test fun `con la build de rifle completa los puntos que sobran no suben Desperado y se guardan`() {
        entrar()
        val b = rifles.first { it.id == "justiceiro-rifle-crit" }
        sesion.seguirBuild(b)
        sesion.gastarPuntosSobrantes = true
        // Todo lo de la build en su nivel; el servidor deja subir Acción en Cadena, Bala Mágica y Desperado. Le sobran 22 puntos.
        val hechas = b.habilidades.map { Triple(it.id, it.nivel, false) }
        llega(ServidorFalso.habilidadesSubibles(*(hechas + listOf(Triple(511, 0, true), Triple(507, 0, true), Triple(516, 0, true))).toTypedArray()), ServidorFalso.parametro(12, 22))
        pasar(3_000)
        assertEquals(emptyList(), subidas())
        assertTrue(eventos.filterIsInstance<Evento.Linea>().any { "guardo los 22 puntos que sobran" in it.texto }, eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto })
        // Con otra que sí sirve con rifle, va a ella (como siempre).
        val sinDesarme = b.copy(habilidades = b.habilidades.filter { it.id != 513 && it.id != 505 })
        sesion.seguirBuild(sinDesarme)
        sesion.gastarPuntosSobrantes = true // seguir otra build lo apaga: la app lo dice de nuevo
        llega(ServidorFalso.habilidadesSubibles(*(hechas.filter { it.first != 513 && it.first != 505 } + listOf(Triple(516, 0, true), Triple(513, 0, true))).toTypedArray()), ServidorFalso.parametro(12, 23))
        pasar(3_000)
        assertEquals(listOf(513), subidas().distinct())
    }

    // ── El cálculo, como el motor del juego ──────────────────────────────────

    private fun pistolero(dex: Int, arma: String = "Rifle") =
        Luchador.armar(85, Atributos(1, 64, 23, 1, dex, 1), 4000, emptyMap(), emptyList(), datos, "Gunslinger").copy(armaTipo = arma, criticoPct = 0.0, atkArma = 170, aDistancia = true)

    @Test fun `Seguimiento tarda siempre 1,8 s`() {
        val seguimiento = datos.habilidad(512, 10, "Seguimiento")!!
        assertEquals(HabilidadOfensiva.SIN_DES + HabilidadOfensiva.SIN_ESTADOS, seguimiento.marcas)
        for (dex in listOf(1, 60, 99, 150)) for (bragi in listOf(0, -50))
            assertEquals(1.8, EstrategiaDeHabilidades.ritmo(pistolero(dex).copy(lanzamientoPct = bragi), seguimiento).lanzamiento, 1e-9, "DES $dex, Bragi $bragi")
        // Las demás, como siempre: con DES 75, la mitad; con 150, nada; y el Poema de Bragi las acorta.
        val lacerante = datos.habilidad(514, 5, "Disparo Lacerante")!!
        assertEquals(HabilidadOfensiva.SIN_DEFENSA, lacerante.marcas)
        val entero = EstrategiaDeHabilidades.ritmo(pistolero(0), lacerante).lanzamiento
        assertEquals(entero / 2, EstrategiaDeHabilidades.ritmo(pistolero(75), lacerante).lanzamiento, 1e-9)
        assertEquals(entero / 4, EstrategiaDeHabilidades.ritmo(pistolero(75).copy(lanzamientoPct = -50), lacerante).lanzamiento, 1e-9)
        assertEquals(0.0, EstrategiaDeHabilidades.ritmo(pistolero(150), lacerante).lanzamiento, 1e-9)
    }

    @Test fun `Accion en Cadena tambien dobla con ametralladora y ese golpe lleva su 10 por ciento`() {
        val m = datos.monstruos.values.first { it.hp > 5000 && it.nivel in 60..80 && it.ataca }
        fun golpe(arma: String, nv: Int) = MotorDeCaza.pelea(Maestrias.aplicar(pistolero(99, arma).copy(hitDelServidor = true, hit = 400), mapOf(511 to nv), emptySet()), m, datos.combate!!, 1.0, 100) { 0 }.danoPorGolpe
        // Motor del juego: con el nivel 10, la mitad de los golpes son dos golpes al 110 %: ×1,6.
        for (arma in listOf("Revolver", "Gatling")) assertEquals(1.6, golpe(arma, 10) / golpe(arma, 0), 1e-6, arma)
        assertEquals(1.0, golpe("Rifle", 10) / golpe("Rifle", 0), 1e-6)
    }

    @Test fun `a Disparo Lacerante la defensa no le quita nada`() {
        // Motor del juego (`IgnoreDefense`): el mismo daño contra uno blando y uno duro; antes contaba como un golpe con su %.
        val base = datos.monstruos.values.first { it.hp > 5000 && it.nivel in 60..80 && it.ataca && it.elemento == 0 }
        val yo = pistolero(99).copy(hitDelServidor = true, hit = 400)
        fun pega(id: Int, nv: Int, def: Int, vit: Int): Double {
            val m = base.copy(def = def, vit = vit)
            return EstrategiaDeHabilidades.danoPorUso(yo, MotorDeCaza.pelea(yo, m, datos.combate!!, 1.0, 100) { 0 }, datos.habilidad(id, nv, "")!!, datos.combate!!)
        }
        assertEquals(pega(514, 5, 0, 0), pega(514, 5, 60, 80), 1e-6)
        assertTrue(pega(512, 10, 60, 80) < pega(512, 10, 0, 0) * 0.5) // a Seguimiento sí
        assertTrue(pega(514, 5, 60, 80) > 0)
    }

    @Test fun `quien se arma desde cero lleva lo que dan sus pasivas`() {
        // Los números de la descripción de cada una en la wiki del juego.
        assertEquals(Maestrias.DeCero(30, 0, -50), Maestrias.deCero(mapOf(509 to 10, 510 to 10), "Rifle", "Gunslinger"))
        assertEquals(Maestrias.DeCero(0, 0, 0), Maestrias.deCero(mapOf(509 to 10, 510 to 10), "Dagger", "Gunslinger"))
        assertEquals(listOf(-10, -10, -20, -20, -30, -30, -40, -40, -50, -50), (1..10).map { Maestrias.deCero(mapOf(509 to it), "Rifle", "Gunslinger").tasa })
        assertEquals(10, Maestrias.deCero(mapOf(44 to 10), "Bow", "Hunter").hit)
        assertEquals(listOf(30, 40, 40, 30), listOf("Thief", "Assassin", "Rogue", "Supernovice").map { Maestrias.deCero(mapOf(49 to 10), "Dagger", it).flee })
        assertEquals(listOf(1, 3, 4, 6, 7, 9, 10, 12, 13, 15), (1..10).map { Maestrias.deCero(mapOf(265 to it), "Knuckle", "Monk").flee })
        assertEquals(listOf(2, 2, 4, 4, 6), (1..5).map { Maestrias.atributosDeCero(mapOf(284 to it)).int })
        assertEquals(Atributos(1, 0, 0, 0, 10, 0), Maestrias.atributosDeCero(mapOf(43 to 10, 105 to 1)))
        // El de la build al 60, como el motor del juego: precisión 220 (antes 190).
        val a = BuildsQueVanJuntas.armar(rifles.first { it.id == "justiceiro-rifle-crit" }, 60, datos)
        assertTrue(a.yo.notasHabilidades.any { "+30 HIT" in it }, a.yo.notasHabilidades.toString())
        // Conectado, su HIT, su FLEE y su velocidad ya las traen: no se suman otra vez.
        val vivo = pistolero(99).copy(hitDelServidor = true, hit = 245, flee = 180, amotionMs = 800)
        val con = Maestrias.aplicar(vivo, mapOf(509 to 10, 510 to 10, 49 to 10), emptySet())
        assertEquals(listOf(245, 180, 800), listOf(con.hit, con.flee, con.amotionMs))
    }
}
