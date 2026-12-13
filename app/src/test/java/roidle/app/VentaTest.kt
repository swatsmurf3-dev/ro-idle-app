package roidle.app

import android.content.Context
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import roidle.nucleo.AlbumDeCartas
import roidle.nucleo.Build
import roidle.nucleo.EnMochila
import roidle.nucleo.ListaDeMisiones
import roidle.nucleo.Mision
import roidle.nucleo.Objetivo

/**
 * v1.203 (Angel, con la Mochila de Stravline entera en «guardar»: «Hay demasiadas cosas que se guardan y solo eran las de refinamiento
 * y la build seleccionada»). Se guarda lo de su build elegida, el refino y lo que usa su bot; lo demás se vende.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VentaTest {
    private val datos get() = Registro.datos
    private fun build(id: String): Build = datos.builds.first { it.id == id }
    private fun pila(id: Int, cantidad: Int = 1, puesto: Long = 0L, refino: Int = 0, cartas: List<Int> = emptyList(), indice: Int = id) =
        EnMochila(indice, id, 0, cantidad, puesto, refino, cartas)

    /** Su bot cura con Poción Roja y Poción Azul (lo que la app compra se agrega aquí). */
    private val config = JSONObject("""{"sobrevivencia":{"pocoesHp":{"itens":[501],"abaixoDe":50},"pocoesSp":{"itens":[505],"abaixoDe":30}}}""")

    /** El álbum ya tiene la Carta Poring y la Esqueleto Obrero. */
    private fun album() = AlbumDeCartas().apply { recibir("""{"v":1,"tipo":"oi","registradas":[4001,4092]}""") }

    private val rifle get() = build("justiceiro-rifle-crit")
    private val pistolero = listOf("Gunslinger")

    private fun vende(o: EnMochila, b: Build?, clases: List<String>, mochila: List<EnMochila> = listOf(o),
                      misiones: ListaDeMisiones? = null, cfg: JSONObject? = config, a: AlbumDeCartas? = album()) =
        Registro.sePuedeVender(o, cfg, misiones, a, clases, mochila, b)

    private fun nombre(id: Int) = datos.objeto(id)?.nombre ?: "objeto $id"

    @Before fun antes() {
        Registro.reglasDeVenta = Registro.ReglasDeVenta()
        Registro.culinariaActiva = true
        Autopiloto.progresionEquipo = true
    }

    @After fun despues() {
        Registro.reglasDeVenta = Registro.ReglasDeVenta()
        Registro.culinariaActiva = true
        Autopiloto.progresionEquipo = true
        Autopiloto.build = null
        Registro.config = null
        Registro.clase = null
        Registro.misiones = null
        Registro.albumPrincipal = null
    }

    @Test fun elPistoleroDeRifleVendeLoQueSeVeiaEnGuardar() {
        // Lo de la captura y lo que tampoco es refino, ni de su build, ni lo usa su bot.
        val seVenden = listOf(
            507, 511, 517, 512,  // Hierba Roja, Hierba Verde, Carne, Manzana (Curación: su bot cura con pociones)
            605, 692, 601,       // Analgésico, Relámpago Nivel 3, Ala de Mosca
            715, 716, 717, 1065, // las gemas y la Trampa: ninguna habilidad de su build las gasta
            7135,                // un frasco del Alquimista
            1061,                // Arena Estelar de Bruja
            537, 528,            // comida de mascota (el juego no tiene mascotas; no es Alquimista)
            997, 713,            // Naturaleza Grandiosa y Botella Vacía (el bot no forja ni prepara pociones)
            13203, 13250,        // esferas y shurikens: su arma usa balas
            2601, 2602,          // Anillo y Brinco: su clase se los puede poner, pero su build no los pide
            13102,               // Rayo Rojo: un revólver, no es de su build de rifle
        )
        val mal = seVenden.filter { !vende(pila(it, if (datos.objeto(it)?.equipo != null) 1 else 5), rifle, pistolero) }
        assertTrue("se guardaban: " + mal.joinToString { nombre(it) }, mal.isEmpty())
    }

    @Test fun elPistoleroDeRifleGuardaLoDeSuBuildElRefinoYLoQueUsaSuBot() {
        val seGuardan = listOf(
            984, 985, 756, 757, 1010, 1011, // refino
            501, 505,                       // las pociones de su config
            13201, 13202,                   // balas: su arma de rifle las usa
            2405, 13165,                    // Botas y Carabina: de su build (sin otra copia)
            4092,                           // Carta Esqueleto Obrero: de su build, aunque el álbum ya la tenga
            4002,                           // Carta Fabre: le falta al álbum (el bot la registra)
        )
        val mal = seGuardan.filter { vende(pila(it, if (datos.objeto(it)?.equipo != null) 1 else 3), rifle, pistolero) }
        assertTrue("se vendían: " + mal.joinToString { nombre(it) }, mal.isEmpty())
        // Lo puesto, lo refinado y lo que tiene cartas no se vende nunca, aunque no sea de su build.
        assertFalse(vende(pila(2601, puesto = 8L), rifle, pistolero))
        assertFalse(vende(pila(2601, refino = 4), rifle, pistolero))
        assertFalse(vende(pila(2601, cartas = listOf(4001, 0, 0, 0)), rifle, pistolero))
    }

    @Test fun lasCartasYaNoSeVendenAlNpcYLasRepetidasVanAlArmazem() {
        // v1.218: desde el juego 1.0.7 el NPC no compra cartas (la wiki las da a 0 z; la app creía 10 y se las ofrecía). La que el álbum ya
        // tiene y su build no pide va al armazém de la cuenta (para el Mercado o el Bazar), entera.
        assertEquals(0, datos.objeto(4001)?.ventaNpc)
        val poring = pila(4001, 5)
        assertFalse(vende(poring, rifle, pistolero))
        assertEquals(5, Registro.paraElArmazem(poring, config, null, album(), pistolero, listOf(poring), rifle, emptySet()))
        // La que le falta al álbum sigue en la mochila (el bot la registra).
        val fabre = pila(4002, 1)
        assertEquals(0, Registro.paraElArmazem(fabre, config, null, album(), pistolero, listOf(fabre), rifle, emptySet()))
    }

    @Test fun lasCasillasDeVentaSiguenMandando() {
        // «Cartas» guarda también las que el álbum ya tiene; «Equipo sin build» marcado guarda todo el equipo.
        Registro.reglasDeVenta = Registro.ReglasDeVenta(guardarCartas = true, venderEquipoSinBuild = false)
        assertFalse(vende(pila(4001), rifle, pistolero))
        assertFalse(vende(pila(2601), rifle, pistolero))
        assertFalse(vende(pila(13102), rifle, pistolero))
        // Sin «Refino» el Oridecon se vende (la progresión de equipo apagada: sin plan de la forja que lo pida).
        Autopiloto.progresionEquipo = false
        Registro.reglasDeVenta = Registro.ReglasDeVenta(guardarRefino = false)
        assertTrue(vende(pila(984), rifle, pistolero))
    }

    @Test fun lasGemasYLaMunicionSoloSiSuBuildLasGasta() {
        // El Sacerdote con Escudo Mágico y Aspersio guarda la Gema Azul y el Agua Bendita; la Gema Amarilla, no.
        val sacerdote = datos.builds.first { b -> b.camino.lastOrNull() == "Priest" && b.habilidades.any { it.id == 12 } && b.habilidades.any { it.id == 68 } }
        assertFalse(vende(pila(717), sacerdote, listOf("Priest")))
        assertFalse(vende(pila(523), sacerdote, listOf("Priest")))
        assertTrue(vende(pila(715), sacerdote, listOf("Priest")))
        // El Sabio con Volcán y compañía guarda la Gema Amarilla.
        val sabio = datos.builds.first { b -> b.camino.lastOrNull() == "Sage" && b.habilidades.any { it.id in 285..290 } }
        assertFalse(vende(pila(715), sabio, listOf("Sage")))
        // El Cazador de trampas guarda la Trampa.
        val cazador = datos.builds.first { b -> b.camino.lastOrNull() == "Hunter" && b.habilidades.any { it.id in 115..123 } }
        assertFalse(vende(pila(1065), cazador, listOf("Hunter")))
        // El Ninja que lanza shurikens los guarda.
        val ninja = datos.builds.first { b -> b.camino.lastOrNull() == "Ninja" && b.habilidades.any { it.id == 523 } }
        assertFalse(vende(pila(13250), ninja, listOf("Ninja")))
        // El Pistolero de granadas guarda las esferas.
        assertFalse(vende(pila(13203), build("justiceiro-granadas"), pistolero))
        // La línea del Alquimista guarda la comida del homúnculo.
        assertFalse(vende(pila(537, 80), null, listOf("Alchemist")))
        // Lo que gasta una habilidad que el jugador puso en su config, aunque su build no la tenga.
        val conEscudo = JSONObject(config.toString()).put("skills", JSONObject().put("geral", org.json.JSONArray().put(JSONObject().put("skillId", 12))))
        assertFalse(vende(pila(717), rifle, pistolero, cfg = conEscudo))
    }

    @Test fun loQuePideUnaMisionAceptadaSeGuardaHastaEntregarlo() {
        val m = ListaDeMisiones(listOf(Mision("m1", "Arena", "", "", "em-andamento", true, false, true, false, 0, "", null,
            listOf(Objetivo("o1", "Juntar 10", 3, 10, null, null, 1061)), emptyList())), null, 1)
        assertFalse(vende(pila(1061, 7), rifle, pistolero, misiones = m))
        // Lo que sobra sí se vende.
        assertTrue(vende(pila(1061, 15), rifle, pistolero, misiones = m))
        assertEquals(5, Registro.cuantoVender(pila(1061, 15), m))
        // Sin topes: la comida de mascota se vende entera.
        assertEquals(326, Registro.cuantoVender(pila(537, 326), null))
    }

    @Test fun sinBuildElEquipoYLaMunicionComoAntes() {
        // Sin build elegida: con la progresión, el equipo de su clase se guarda (como antes de la v1.203)…
        assertFalse(vende(pila(2601), null, pistolero))
        // …las gemas también (no se sabe qué habilidades usará)…
        assertFalse(vende(pila(715), null, pistolero))
        // …la munición de su arma puesta sí, la de otra familia no; sin arma ni build, toda. (La que pide alguna build la guarda
        // «lo de cualquier build», como antes: se prueba con una que ninguna pide.)
        val ajena = (13203..13207) + (13250..13259) + 1771
        val ninguna = ajena.firstOrNull { it !in datos.objetosDeBuilds && (datos.objeto(it)?.ventaNpc ?: 0) > 0 }
        val conRifle = listOf(pila(13165, puesto = 34L, indice = 1))
        assertFalse(vende(pila(13201), null, pistolero, mochila = conRifle + pila(13201)))
        assertTrue("toda la munición vendible la pide alguna build", ninguna != null)
        assertTrue(nombre(ninguna!!), vende(pila(ninguna), null, pistolero, mochila = conRifle + pila(ninguna)))
        assertFalse(nombre(ninguna), vende(pila(ninguna), null, pistolero, mochila = listOf(pila(ninguna))))
        // Pero la Curación, el Analgésico y la comida de mascota se venden igual: no son de ninguna build ni los usa su bot.
        assertTrue(vende(pila(507), null, pistolero))
        assertTrue(vende(pila(605), null, pistolero))
        assertTrue(vende(pila(528, 100), null, pistolero))
    }

    @Test fun elCalculoDelZenyUsaLaBuildElegida() {
        Registro.config = config
        Registro.clase = 24
        Autopiloto.build = rifle
        // Lo que cae: lo que se vende cuenta como zeny; lo de su build y sus balas, no.
        assertTrue(Registro.seVendeId(715))
        assertTrue(Registro.seVendeId(507))
        assertTrue(Registro.seVendeId(13102))
        assertFalse(Registro.seVendeId(13165))
        assertFalse(Registro.seVendeId(13201))
        assertFalse(Registro.seVendeId(984))
        // Con otra build cambia: la de granadas guarda las esferas.
        assertTrue(Registro.seVendeId(13203))
        Autopiloto.build = build("justiceiro-granadas")
        assertFalse(Registro.seVendeId(13203))
    }

    @Test fun lasCasillasNuevasValenAunqueAntesLasHubierasTocado() {
        val c: Context = RuntimeEnvironment.getApplication()
        // Las claves de antes (v1.150) con Cartas y Raros marcados: ya no cuentan.
        c.getSharedPreferences("preferencias", Context.MODE_PRIVATE).edit().putBoolean("nv_cartas", true).putBoolean("nv_raros", true)
            .putBoolean("nv_refino", false).putBoolean("v_equipo_v150", false).commit()
        assertEquals(Registro.ReglasDeVenta(), Preferencias.reglasDeVenta(c))
        assertEquals(Registro.ReglasDeVenta(guardarCartas = false, guardarRaros = false, guardarRefino = true, guardarParaMisiones = false,
            guardarValiosos = false, venderEquipoSinBuild = true), Preferencias.reglasDeVenta(c))
        // Lo que toques después, sí.
        val tuyas = Registro.ReglasDeVenta(guardarCartas = true, guardarValiosos = true)
        Preferencias.guardarReglasDeVenta(c, tuyas)
        assertEquals(tuyas, Preferencias.reglasDeVenta(c))
    }

    /**
     * v1.209: con la Culinária encendida no se venden (ni van al armazém) los kits y los libros de cocina, las comidas que come (libros
     * 1 a 6 de los atributos de su build) ni los ingredientes de lo que tiene completo para cocinar. Desde la v1.206 la app los
     * conocía y las reglas los vendían.
     */
    @Test fun laCulinariaGuardaLoDeLaCocina() {
        val kit = pila(12127); val libro = pila(7472); val fuerza = pila(12041); val inteligencia = pila(12046); val cara = pila(12072)
        val pierna = pila(940, 5); val sarten = pila(7031); val oleo = pila(7457)
        val mochila = listOf(kit, libro, fuerza, inteligencia, cara, pierna, sarten, oleo)
        fun seVende(o: EnMochila, b: Build? = null, m: List<EnMochila> = mochila) = vende(o, b, emptyList(), m)
        // Apagada, todo eso se vende (el NPC lo compra).
        Registro.culinariaActiva = false
        for (o in mochila) assertTrue("apagada, ${nombre(o.itemId)} se vende", seVende(o))
        Registro.culinariaActiva = true
        // Sin build come de todos los atributos: guarda el kit, el libro y las dos comidas; la de 20.000 z se vende.
        for (o in listOf(kit, libro, fuerza, inteligencia)) assertFalse("${nombre(o.itemId)} se guarda", seVende(o))
        assertTrue("la de 20.000 z se vende", seVende(cara))
        // Con kit, libro e ingredientes (Pernas de Gafanhoto Fritas: 5 Pernas, Frigideira y Óleo) se guardan para cocinar.
        for (o in listOf(pierna, sarten, oleo)) assertFalse("${nombre(o.itemId)} es ingrediente", seVende(o))
        // Sin el kit, no tiene con qué cocinar: los ingredientes se venden.
        val sinKit = mochila - kit
        for (o in listOf(pierna, sarten, oleo)) assertTrue("sin kit, ${nombre(o.itemId)} se vende", seVende(o, m = sinKit))
        // Con una que falte (4 Pernas) tampoco.
        val pocas = mochila - pierna + pila(940, 4)
        assertTrue(seVende(sarten, m = pocas))
        // Un Bruxo de Júpiter (come INT y DES, no FOR): guarda la de INT y vende la de FOR y lo que solo sirve para cocinarla. Su
        // build es la calculada con el motor del juego (la última fase manda: la de AoE, con VIT 53, también come VIT).
        val bruxo = build("bruxo-jupitel")
        val come = Registro.comeDeLaCulinaria(bruxo)
        assertTrue("come $come", come != null && come.containsAll(setOf("int", "dex")) && "str" !in come)
        assertFalse(seVende(inteligencia, bruxo))
        assertTrue(seVende(fuerza, bruxo))
        assertTrue(seVende(pierna, bruxo))
        assertFalse("los kits y los libros, siempre", seVende(kit, bruxo) || seVende(libro, bruxo))
        // v1.211: sabiendo quién cocina, solo lo que cocinaría. Nivel 90, DES 40, SOR 10: el Profissional da 54 % (cocina) y el Portátil
        // 30 % (no cocina nunca: antes sus ingredientes se guardaban para siempre).
        val yo = roidle.nucleo.Culinaria.Cocinero(90, 40, 10)
        assertFalse(Registro.sePuedeVender(pierna, config, null, album(), emptyList(), mochila, null, cocinero = yo))
        val conPortatil = mochila - kit + pila(12125)
        for (o in listOf(pierna, sarten, oleo)) assertTrue("con el Portátil, ${nombre(o.itemId)} se vende",
            Registro.sePuedeVender(o, config, null, album(), emptyList(), conPortatil, null, cocinero = yo))
        assertFalse("el kit, siempre", Registro.sePuedeVender(conPortatil.last(), config, null, album(), emptyList(), conPortatil, null, cocinero = yo))
    }
}
