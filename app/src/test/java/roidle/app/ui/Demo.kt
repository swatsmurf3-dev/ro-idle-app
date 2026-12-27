package roidle.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Los datos de ejemplo del paquete de diseño (datos-demo.js): Arkan, Bruma, Vesper y Lumen. Solo para las capturas de verificación:
 * las pantallas se dibujan con esto y se comparan con las capturas del diseño.
 */
object Demo {
    /** «Crear cuenta» (v1.259): los datos que inventa la app, siempre los mismos en las capturas, y el correo del jugador. */
    fun cuentaNueva(femenino: Boolean = false, estado: EstadoCuentaNueva = EstadoCuentaNueva.BORRADOR, aviso: String = "", paso: String = "",
                    nombreEnUso: Boolean = false, destino: String = "Va a ser tu acompañante 2: al terminar, se conecta con tu grupo.",
                    correo: String = CORREO): CuentaNuevaVista {
        val c = roidle.nucleo.CuentasNuevas.generar(kotlin.random.Random(11), femenino, 1_765_900_000_000L, correo)
        return CuentaNuevaVista(c.generada, c.nombre, c.telefono, c.correo, c.usuario, c.contrasena, c.femenino, c.personaje, c.peinado, c.color,
            estado, paso, aviso, nombreEnUso, destino)
    }

    /** El correo de ejemplo del jugador (el mismo en todas sus cuentas). */
    const val CORREO = "tu.correo@gmail.com"

    /** Las que la app ya creó (la más nueva primero). */
    fun cuentasCreadas(): List<CuentaCreadaVista> = listOf(
        CuentaCreadaVista(3L, "lucia_gar4120", "Hq7mT2wkRz9b", "Selwyn", "Lucía García", "+1 (305) 555-0162", CORREO, "16 dic 2026", "Sin usar"),
        CuentaCreadaVista(2L, "diego_sil883", "Pn4xKf8Vt2Ms", "", "Diego Silva", "+1 (415) 555-0108", CORREO, "15 dic 2026", "Falta su personaje"),
        CuentaCreadaVista(1L, "mateo_roc2291", "Bv9dLq3Wn7Kc", "Kaelion", "Mateo Rocha", "+1 (212) 555-0147", CORREO, "12 dic 2026", "En la app · Grupo 1"),
    )

    private const val ELUNIUM = 985
    private const val ORIDECON = 984

    /** La probabilidad de ejemplo del prototipo (los valores reales salen de TablaDeRefino). */
    private fun chance(nx: Int, seg: Int): Double = if (nx <= seg) 100.0 else (listOf(60, 40, 40, 20, 20, 9).getOrNull(nx - seg - 1) ?: 9).toDouble()

    private data class Pieza(val r: String, val o: String, val ref: Int, val st: String?, val seg: Int = 4, val mat: String? = null, val costo: Long = 0,
                             val e: EstadoFila = EstadoFila.OK, val cartas: Int = 0, val nota: String? = null, val mejor: MejorOpcionVista? = null,
                             val busca: String? = null, val sug: String? = null, val comprar: Boolean = false)

    private fun fila(clave: String, j: Int, x: Pieza, mats: Map<String, Int>): FilaEquipo {
        val forja = if (x.mat != null) {
            val sig = if (x.ref >= 10) null else PasoRefinoVista(x.ref + 1, chance(x.ref + 1, x.seg), 30.0, if (x.mat == "Oridecon") ORIDECON else ELUNIUM,
                x.mat, 1, x.costo, mats[x.mat] ?: 0)
            RefinoVista(x.seg, 10, maxOf(x.seg, x.ref), sig)
        } else null
        val nombre = if (x.e == EstadoFila.VACIO && x.o == "Vacío") "Vacío" else x.o
        return FilaEquipo("$clave|$j", x.r, nombre, x.ref, 1000 + j, j, x.st, x.cartas, x.e, x.nota, forja, x.mejor,
            if (x.busca != null) SugerenciaVista(x.sug ?: x.busca, x.nota?.replaceFirstChar { it.uppercase() }?.plus(".") ?: "", 2607) else null,
            if (x.comprar) "Comprar ${x.o.lowercase()}" else null)
    }

    private fun atr(vararg l: Triple<String, Int, Int>) = l.map { AtributoVista(it.first, it.second, it.third) }
    private fun hab(n: String, nv: Int, u: UsoHabilidad) = HabilidadVista(n, nv, u)
    private fun moch(n: String, c: Int, v: String, t: EtiquetaObjeto? = null, motivo: String? = null) = FilaMochila(n, c, t, v, motivo)

    // v1.258: cada uno con lo suyo (v1.265: en Ajustes › Bot del juego se ven los 4 de un vistazo; se cambia en su ficha).
    private fun bot(skills: List<HabilidadVista>, modo: Int = 1, hp: Int = 50, sp: Int = 35, cambiado: Boolean = false,
                    disponibles: List<SkillVista> = emptyList()) = BotJuegoVista(modo, hp, sp,
        skills.filter { it.uso == UsoHabilidad.ATAQUE }.mapIndexed { i, h -> SkillVista(i, h.nombre, h.nivel) }, disponibles, true, 6,
        listOf(PocionElegible(501, "Poción roja", 142, true), PocionElegible(502, "Poción naranja", 30, false)),
        listOf(PocionElegible(505, "Poción azul", 12, true)),
        listOf(MonstruoEvitable("wolf", "Wolf", false), MonstruoEvitable("smokie", "Smokie", false), MonstruoEvitable("bigfoot", "Bigfoot", true)),
        "Bosque de Payon", cambiado = cambiado, hayOriginal = true)

    fun personajes(): List<VistaPersonaje> {
        val arkanMats = mapOf("Elunium" to 2, "Oridecon" to 1)
        val arkanHab = listOf(hab("Golpe Fulminante", 10, UsoHabilidad.ATAQUE), hab("Impacto Explosivo", 8, UsoHabilidad.ATAQUE), hab("Aguante", 2, UsoHabilidad.APOYO),
            hab("Maestría de Mandoble", 10, UsoHabilidad.PASIVA), hab("Aumentar Recuperación de HP", 5, UsoHabilidad.PASIVA), hab("Provocar", 5, UsoHabilidad.SIN_USO))
        val arkan = VistaPersonaje("p", null, "Arkan", "Espadachín", "sword", 58, 42, EstadoPj.CAZANDO, "Cazando en Bosque de Payon", null,
            3420, 4100, 180, 260, "1,24 M", "2 h 10", 64, 48,
            ResumenVista(PocionVista("Poción roja", 142, "~6 h"), 48, 1_204_330, 84_200, null, "Bosque de Payon", Riesgo.SEGURO),
            listOf(
                Pieza("Cabeza", "Casco", 4, "DEF 2", 4, "Elunium", 2000),
                Pieza("Cuerpo", "Cota de malla", 4, "DEF 5", 4, "Elunium", 2000, cartas = 1),
                Pieza("Arma", "Mandoble", 7, "ATQ 160", 6, "Oridecon", 5000),
                Pieza("Capa", "Manto", 3, "DEF 1", 4, "Elunium", 2000, EstadoFila.MEJORA, nota = "mejor en tienda",
                    mejor = MejorOpcionVista("Manto de Muffler", "32.000 z", "DEF 2 · FLEE +10", "Tienda de Prontera", 2502)),
                Pieza("Calzado", "Botas", 4, "DEF 2", 4, "Elunium", 2000),
                Pieza("Accesorio", "Anillo", 0, "FUE +2"),
                Pieza("Accesorio", "Vacío", 0, null, e = EstadoFila.VACIO, nota = "cae en Cueva de Orcos", busca = "clip", sug = "Clip"),
            ).mapIndexed { j, x -> fila("p", j, x, arkanMats) },
            BuildVista("Mandoble · FUE y AGI", true, "hasta Nv 70",
                atr(Triple("FUE", 62, 70), Triple("AGI", 48, 60), Triple("VIT", 30, 30), Triple("INT", 1, 1), Triple("DES", 25, 30), Triple("SUE", 1, 1)),
                "Aguante Nv 5 · tiene 2", 0, TiersVista("A", "S", "SS", "Sacerdote — Batalla con maza", listOf(false, true, true))),
            arkanHab,
            listOf(moch("Carta de Poring", 1, "—", EtiquetaObjeto.CARTA), moch("Elunium", 2, "guardar", EtiquetaObjeto.REFINO, "lo pide el refino de su equipo"),
                moch("Oridecon", 1, "guardar", EtiquetaObjeto.REFINO, "lo pide el refino de su arma"), moch("Jellopy", 212, "2.120 z"), moch("Pluma", 86, "1.720 z"), moch("Garra de lobo", 40, "1.200 z")),
            // v1.250: cada misión con sus objetivos, el piloto y el premio (en el orden de la app: la del piloto, las listas, su cola, el resto).
            listOf(
                MisionVista("m1", "Contrato del Tablón: Wolf", "Tablón", 34, 50, false,
                    listOf(ObjetivoVista("Cazar 50 Wolf", TipoObjetivo.CAZAR, 34, 50, "Bosque de Payon", falta = "≈ 9 min")),
                    recompensa = "4.500 z · 1.800 EXP base", piloto = PilotoMision.HACIENDO, enCola = 1),
                MisionVista("m3", "Entregar 20 Jellopy", "Tablón", 20, 20, true, listOf(ObjetivoVista("Juntar 20 Jellopy", TipoObjetivo.JUNTAR, 20, 20)),
                    recompensa = "2.000 z"),
                MisionVista("historia", "Capítulo 3 · El bosque de Payon", "Historia", 6, 20, false,
                    listOf(ObjetivoVista("Willow", TipoObjetivo.CAZAR, 6, 15, "Bosque de Payon"), ObjetivoVista("Smokie", TipoObjetivo.CAZAR, 0, 5, "Bosque de Payon")),
                    piloto = PilotoMision.EN_COLA, enCola = 2, entregable = false),
                MisionVista("m2", "Armas II", "Eden", 3, 5, false,
                    listOf(ObjetivoVista("Juntar 5 Garra de lobo", TipoObjetivo.JUNTAR, 3, 5, "Bosque de Payon", loSueltan = "Wolf")),
                    recompensa = "Una de: Espada [3] o Mandoble [2]"),
            ),
            PaseVista(14, 30, 3, 1, listOf(
                ObjetivoVista("Cazar 30 Wolf", TipoObjetivo.CAZAR, 22, 30, falta = "≈ 6 min"),
                ObjetivoVista("Cazar 40 Spore", TipoObjetivo.CAZAR, 12, 40),
                ObjetivoVista("Cazar 20 Smokie (semanal)", TipoObjetivo.CAZAR, 3, 20),
                ObjetivoVista("Cazar 25 Poring", TipoObjetivo.CAZAR, 25, 25)), "Diarias 2/5 · Semanales 1/3", "Wolf"),
            bot(arkanHab.filter { it.nombre != "Impacto Explosivo" }, cambiado = true, disponibles = listOf(SkillVista(7, "Impacto Explosivo", 8))),
            combate = CombateVista(true, danoSeg = 1_240, dano = 1_860_000, magicoPct = 0, recibido = 210_400, cura = 0, abates = 128, abatesHora = 307,
                muertes = 0, minutos = 25, ahora = "Atacando Wolf"),
            expHoraValor = 1_240_000.0, hoy = HoyVista(190, 3_910_000, 962, 0),
            piloto = PilotoVista("Caza 34 de 50 Wolf en Bosque de Payon para «Contrato del Tablón: Wolf».", enCola = 2, historia = true, hayHistoria = true,
                jornada = "La Jornada de Midgard: faltan 12 misiones en 5 mapas. El piloto las hace solo, un mapa a la vez, cuando no hay otra cosa que cazar."),
            paraEmpezar = listOf(
                MisionVista("m5", "Contrato del Tablón: Spore", "Tablón", 0, 40, false,
                    listOf(ObjetivoVista("Cazar 40 Spore", TipoObjetivo.CAZAR, 0, 40, "Bosque de Payon")), recompensa = "3.200 z · 1.100 EXP base",
                    hacer = true),
                MisionVista("m6", "Armas III", "Eden", 0, 1, false, nota = "Se acepta en el nivel 60.", hacer = true)),
            // v1.274: su plan a largo plazo, en su ficha.
            plan = PlanVista("1 zeny vale ≈ 3,20 EXP en su ruta (antes, 10 siempre)",
                "Al 99: ~310 h (12,9 días de caza) con lo que la app compra y refina por el camino (28 h menos que sin comprar nada)",
                "Esperan zeny: Manto de Muffler (≈32.000 z), Mandoble +8 (≈48.000 z)"),
            // v1.281: lo que hace solo, con lo suyo (las plazas apagadas en su ficha; la Torre no está, y el Codex apagado en Ajustes).
            haceSolo = haceSolo(apagadas = setOf("pracas"), generalApagadas = setOf("codex")))

        val brumaMats = mapOf("Elunium" to 0, "Oridecon" to 0)
        val brumaHab = listOf(hab("Golpe Fulminante", 8, UsoHabilidad.ATAQUE), hab("Provocar", 10, UsoHabilidad.APOYO), hab("Aguante", 5, UsoHabilidad.APOYO),
            hab("Maestría de Espada", 10, UsoHabilidad.PASIVA), hab("Aumentar Recuperación de HP", 10, UsoHabilidad.PASIVA))
        val bruma = VistaPersonaje("a0", 0, "Bruma", "Espadachín", "sword", 55, 40, EstadoPj.CAZANDO, "Cazando en Bosque de Payon", null,
            2980, 3800, 140, 220, "980 k", "3 h 05", 41, 66,
            ResumenVista(PocionVista("Poción roja", 96, "~4 h"), 55, 860_120, 61_400, null, "Bosque de Payon", Riesgo.SEGURO),
            listOf(
                Pieza("Cabeza", "Casco", 3, "DEF 2", 4, "Elunium", 2000),
                Pieza("Cuerpo", "Cota de malla", 4, "DEF 5", 4, "Elunium", 2000),
                Pieza("Arma", "Espada", 6, "ATQ 100", 7, "Oridecon", 5000),
                Pieza("Escudo", "Broquel", 4, "DEF 4", 4, "Elunium", 2000, cartas = 1),
                Pieza("Capa", "Manto", 2, "DEF 1", 4, "Elunium", 2000),
                Pieza("Calzado", "Sandalias", 0, "DEF 1", 4, "Elunium", 2000, EstadoFila.MEJORA, nota = "Botas en tienda",
                    mejor = MejorOpcionVista("Botas", "18.000 z", "DEF 2", "Tienda de Payon", 2403)),
                Pieza("Accesorio", "Clip", 0, "SP +10"),
            ).mapIndexed { j, x -> fila("a0", j, x, brumaMats) },
            BuildVista("Espada y escudo · VIT", false, "hasta Nv 60",
                atr(Triple("FUE", 50, 55), Triple("AGI", 20, 20), Triple("VIT", 52, 60), Triple("INT", 1, 1), Triple("DES", 22, 25), Triple("SUE", 1, 1)),
                "Recuperar HP Nv 10 · tiene 10", 2),
            brumaHab,
            listOf(moch("Oridecon bruto", 1, "guardar", EtiquetaObjeto.REFINO, "se hace Oridecon para su arma"), moch("Jellopy", 180, "1.800 z"), moch("Pluma", 64, "1.280 z"), moch("Trébol", 5, "15 z")),
            listOf(
                MisionVista("m2", "Defensa I", "Eden", 10, 10, true, listOf(ObjetivoVista("Juntar 10 Trébol", TipoObjetivo.JUNTAR, 10, 10)),
                    recompensa = "Broquel [1]"),
                MisionVista("m1", "Contrato del Tablón: Spore", "Tablón", 12, 40, false,
                    listOf(ObjetivoVista("Cazar 40 Spore", TipoObjetivo.CAZAR, 12, 40, "Bosque de Payon", falta = "≈ 24 min")),
                    recompensa = "3.200 z · 1.100 EXP base", piloto = PilotoMision.EN_COLA, enCola = 3),
            ),
            PaseVista(11, 30, 4, 0, listOf(
                ObjetivoVista("Cazar 30 Wolf", TipoObjetivo.CAZAR, 18, 30, falta = "≈ 8 min"),
                ObjetivoVista("Cazar 40 Spore", TipoObjetivo.CAZAR, 30, 40),
                ObjetivoVista("Cazar 20 Willow", TipoObjetivo.CAZAR, 0, 20),
                ObjetivoVista("Cazar 15 Smokie (semanal)", TipoObjetivo.CAZAR, 2, 15)), "Diarias 1/5 · Semanales 0/3", "Wolf"),
            bot(brumaHab, hp = 70, sp = 30),
            combate = CombateVista(true, danoSeg = 820, dano = 1_230_000, recibido = 486_000, cura = 0, abates = 84, abatesHora = 201, muertes = 1,
                minutos = 25, ahora = "Atacando Wolf"),
            expHoraValor = 980_000.0, hoy = HoyVista(190, 3_080_000, 640, 1),
            piloto = PilotoVista(enCola = 1, hayHistoria = true),
            haceSolo = haceSolo(apagadas = setOf("pase", "misiones")))

        val vesperMats = mapOf("Elunium" to 1, "Oridecon" to 0)
        val vesperHab = listOf(hab("Seguimiento", 10, UsoHabilidad.ATAQUE), hab("Acción Triple", 3, UsoHabilidad.ATAQUE), hab("Aumentar Precisión", 10, UsoHabilidad.PASIVA),
            hab("Desperado", 3, UsoHabilidad.SIN_USO), hab("Cara o Cruz", 1, UsoHabilidad.SIN_USO))
        val vesper = VistaPersonaje("a1", 1, "Vesper", "Pistolero", "crosshair", 61, 45, EstadoPj.DETENIDO, "Se quedó sin balas",
            AvisoPj("Vesper se quedó sin balas: le falta zeny o peso para comprar Bala de plata.", "Probar de nuevo",
                AccionAviso.COMPRAR_MUNICION),
            2100, 2600, 90, 310, "—", "en pausa", 77, 30,
            ResumenVista(PocionVista("Poción naranja", 38, "~2 h"), 71, 1_250, 12_300, "Balas de plata ×0", "Prontera", null),
            listOf(
                Pieza("Cabeza", "Sombrero de vaquero", 4, "DEF 3", 4, "Elunium", 2000),
                Pieza("Cuerpo", "Chaqueta de cuero", 5, "DEF 4", 4, "Elunium", 2000),
                Pieza("Arma", "Rifle", 6, "ATQ 150", 5, "Oridecon", 5000),
                Pieza("Capa", "Manto", 4, "DEF 1", 4, "Elunium", 2000),
                Pieza("Calzado", "Botas", 4, "DEF 2", 4, "Elunium", 2000),
                Pieza("Munición", "Balas de plata", 0, "ATQ +15 · Sagrado", e = EstadoFila.VACIO, nota = "se acabaron", comprar = true),
            ).mapIndexed { j, x -> fila("a1", j, x, vesperMats) },
            BuildVista("Rifle · DES y AGI", true, "hasta Nv 70",
                atr(Triple("FUE", 1, 1), Triple("AGI", 40, 50), Triple("VIT", 20, 20), Triple("INT", 1, 1), Triple("DES", 75, 80), Triple("SUE", 10, 10)),
                "Acción Triple Nv 5 · tiene 3", 0),
            vesperHab,
            listOf(moch("Elunium", 1, "guardar", EtiquetaObjeto.REFINO, "lo pide el refino de su equipo"), moch("Pólvora", 30, "guardar", motivo = "hace sus balas"), moch("Jellopy", 40, "400 z"), moch("Pluma", 12, "240 z")),
            listOf(MisionVista("m1", "Contrato del Tablón: Smokie", "Tablón", 9, 25, false,
                listOf(ObjetivoVista("Cazar 25 Smokie", TipoObjetivo.CAZAR, 9, 25, "Bosque de Payon")), recompensa = "2.800 z")),
            PaseVista(16, 30, 2, 0, listOf(ObjetivoVista("Cazar 30 Wolf", TipoObjetivo.CAZAR, 22, 30), ObjetivoVista("Cazar 40 Spore", TipoObjetivo.CAZAR, 40, 40),
                ObjetivoVista("Cazar 20 Willow", TipoObjetivo.CAZAR, 5, 20)), "Diarias 3/5 · Semanales 1/3"),
            bot(vesperHab, modo = 0, hp = 45, sp = 20), hoy = HoyVista(95, 1_420_000, 318, 0),
            piloto = PilotoVista())

        val lumenMats = mapOf("Elunium" to 3, "Oridecon" to 0)
        val lumenHab = listOf(hab("Curar", 10, UsoHabilidad.APOYO), hab("Bendición", 10, UsoHabilidad.APOYO), hab("Aumentar AGI", 10, UsoHabilidad.APOYO),
            hab("Kyrie Eleison", 6, UsoHabilidad.APOYO), hab("Magníficat", 3, UsoHabilidad.APOYO))
        val lumen = VistaPersonaje("a2", 2, "Lumen", "Sacerdote", "cross", 71, 22, EstadoPj.APOYANDO, "Apoyando al grupo", null,
            4800, 5200, 620, 980, "1,05 M", "5 h 40", 22, 15,
            ResumenVista(PocionVista("Poción azul", 210, "~9 h"), 32, 3_105_000, 40_100, null, "Bosque de Payon", Riesgo.SEGURO),
            listOf(
                Pieza("Cabeza", "Bonete", 4, "DEF 2", 4, "Elunium", 2000),
                Pieza("Cuerpo", "Túnica de santo", 5, "DEF 6", 4, "Elunium", 2000, cartas = 1),
                Pieza("Arma", "Maza", 4, "ATQ 80", 7, "Oridecon", 5000),
                Pieza("Escudo", "Broquel", 4, "DEF 4", 4, "Elunium", 2000),
                Pieza("Capa", "Manto", 4, "DEF 1", 4, "Elunium", 2000),
                Pieza("Calzado", "Botas", 4, "DEF 2", 4, "Elunium", 2000),
                Pieza("Accesorio", "Rosario", 0, "SUE +5"),
            ).mapIndexed { j, x -> fila("a2", j, x, lumenMats) },
            BuildVista("Apoyo · INT y VIT", true, "hasta Nv 80",
                atr(Triple("FUE", 1, 1), Triple("AGI", 1, 1), Triple("VIT", 40, 45), Triple("INT", 70, 80), Triple("DES", 30, 30), Triple("SUE", 1, 1)),
                "Magnificat Nv 5 · tiene 3", 0),
            lumenHab,
            listOf(moch("Elunium", 3, "guardar", EtiquetaObjeto.REFINO, "lo pide el refino de su equipo"), moch("Gema azul", 40, "guardar", motivo = "la gastan sus habilidades"), moch("Jellopy", 90, "900 z"),
                moch("Carta de Fabre", 1, "—", EtiquetaObjeto.CARTA)),
            listOf(
                MisionVista("m1", "Ofrenda a la iglesia", "Tablón", 5, 5, true, listOf(ObjetivoVista("Entregar 5 Gema azul", TipoObjetivo.JUNTAR, 5, 5)),
                    recompensa = "3.000 z"),
                MisionVista("m2", "Magia II", "Eden", 1, 5, false, listOf(ObjetivoVista("Cazar 5 Willow", TipoObjetivo.CAZAR, 1, 5, "Bosque de Payon"))),
                MisionVista("m3", "Curso de sanación", "Eden", 0, 1, false, piloto = PilotoMision.EN_COLA, enCola = 4, nota = "Se acepta en el nivel 75."),
            ),
            PaseVista(18, 30, 1, 2, listOf(ObjetivoVista("Cazar 30 Wolf", TipoObjetivo.CAZAR, 30, 30),
                ObjetivoVista("Cazar 40 Spore", TipoObjetivo.CAZAR, 26, 40, falta = "≈ 15 min")), "Diarias 4/5 · Semanales 2/3"),
            bot(emptyList(), hp = 40, sp = 20),
            combate = CombateVista(true, danoSeg = 60, dano = 90_000, magicoPct = 100, recibido = 38_200, cura = 412_000, curaSeg = 275, abates = 6,
                abatesHora = 14, muertes = 0, minutos = 25, ahora = "Curando Bruma"),
            expHoraValor = 1_050_000.0, hoy = HoyVista(190, 3_330_000, 41, 0),
            piloto = PilotoVista(pausado = true, enCola = 1))
        // Tus grupos (v1.292): Arkan lleva «Los de Payon» con Bruma y Lumen; Vesper juega sola.
        return listOf(
            arkan.copy(lugar = 0, grupo = 1, lider = true, papel = "Lidera Los de Payon · elige el mapa", ultimaHora = RecogidoVista(228, 1)),
            bruma.copy(lugar = 1, grupo = 1, papel = "Los de Payon · sigue a Arkan", ultimaHora = RecogidoVista(184, 1)),
            vesper.copy(lugar = 2, grupo = TusGruposVista.SOLA, papel = "Juega sola: su mapa, sus misiones", porSuCuenta = PorSuCuentaVista(independiente = true)),
            lumen.copy(lugar = 3, grupo = 1, papel = "Los de Payon · sigue a Arkan"),
        )
    }

    val registro = listOf(
        LineaVista("21:47", TipoLinea.ALERTA, "Vesper se quedó sin balas y no le alcanza el zeny para comprarlas.", "Vesper"),
        LineaVista("21:44", TipoLinea.BOTIN, "¡Cayó una Carta de Poring! Arkan la guardó.", "Arkan"),
        LineaVista("21:32", TipoLinea.NIVEL, "Lumen subió a nivel 71.", "Lumen"),
        LineaVista("21:15", TipoLinea.MAPA, "El grupo llegó a Bosque de Payon."),
        LineaVista("21:02", TipoLinea.TIENDA, "Bruma vendió 64 objetos por 18.400 z.", "Bruma"),
        LineaVista("20:58", TipoLinea.BOT, "Cambié de mapa: aquí rinden 18 % más."),
        LineaVista("20:41", TipoLinea.MISION, "Arkan terminó «Entregar 20 Jellopy».", "Arkan"),
        LineaVista("20:30", TipoLinea.BOT, "Bruma ahora bebe pociones bajo 45 %.", "Bruma"),
        LineaVista("20:12", TipoLinea.NIVEL, "Arkan subió a clase 42.", "Arkan"),
        LineaVista("19:55", TipoLinea.RED, "Conecté a los 4. Todo en orden."),
    )

    /**
     * Los hallazgos (v1.369): lo que le sirve a quien lo recogió (los dos primeros, sin ver), una pieza con runa Legendaria que no se puede poner,
     * lo raro que guarda para refinar y lo que va a la tienda; de hoy y de ayer.
     */
    val hallazgos = listOf(
        HallazgoVista("h1", "21:44", "Hoy", "Arkan", "Carta Poring", 1, TipoHallazgo.CARTA, DestinoHallazgo.LE_SIRVE, "Falta en su álbum", "Bosque de Payon",
            destacado = true, nuevo = true, itemId = 4001),
        HallazgoVista("h2", "21:20", "Hoy", "Bruma", "Sandalias [1]", 1, TipoHallazgo.EQUIPO, DestinoHallazgo.PUESTO, "Es de su build", "Bosque de Payon",
            listOf(RunaVista("ATQ +4 %", 2), RunaVista("HP máx. +120", 1)), destacado = true, nuevo = true, itemId = 2402),
        HallazgoVista("h3", "20:52", "Hoy", "Vesper", "Elunium", 2, TipoHallazgo.OBJETO, DestinoHallazgo.GUARDA, "Para refinar", "Cueva de Payon 1",
            raro = "1 de cada 250", itemId = 985),
        HallazgoVista("h4", "20:31", "Hoy", "Lumen", "Broquel [1]", 1, TipoHallazgo.EQUIPO, DestinoHallazgo.VENDE, "Va a la tienda", "Bosque de Payon",
            listOf(RunaVista("DEF +3", 0)), itemId = 2104),
        HallazgoVista("h5", "19:58", "Hoy", "Arkan", "Gorro de bufón [1]", 1, TipoHallazgo.EQUIPO, DestinoHallazgo.GUARDA,
            "Trae runa Legendaria", "Bosque de Payon",
            listOf(RunaVista("MATQ +6 %", 3), RunaVista("SP máx. +40", 0)), destacado = true, itemId = 5003),
        HallazgoVista("h6", "23:10", "Ayer", "Bruma", "Carta Lunática", 2, TipoHallazgo.CARTA, DestinoHallazgo.GUARDA, "La tienda no lo compra",
            "Campo de Prontera", itemId = 4006),
        HallazgoVista("h7", "22:41", "Ayer", "Vesper", "Mandoble [2]", 1, TipoHallazgo.EQUIPO, DestinoHallazgo.VENDE, "Va a la tienda", "Cueva de Payon 1",
            listOf(RunaVista("ATQ +12", 1), RunaVista("crítico +2", 0)), itemId = 1158),
    )

    /** Lo que hace Arkan con su grupo (v1.250): la misión que lleva su piloto. */
    val ahoraDeArkan = AhoraVista(FuenteCaza.MISION, "Contrato del Tablón: Wolf", null, "Arkan", "Bosque de Payon", Riesgo.SEGURO,
        listOf(ObjetivoVista("Cazar 50 Wolf", TipoObjetivo.CAZAR, 34, 50, "Bosque de Payon", falta = "≈ 9 min")))

    /** Lo que hace el Grupo 2, que lleva Lumen (v1.369): busca una pieza para Vesper. */
    val ahoraDeLumen = AhoraVista(FuenteCaza.EQUIPO, "Zombie", "Por el equipo del grupo: Botas [1] para Vesper (una cada 40 min).", null,
        "Cueva de Payon 1", Riesgo.POCIONES)

    // Desde la v1.204 el mapa y las pociones van con el modo de arriba, no con un interruptor más (era el mismo control repetido).
    val partes = listOf(
        ParteAutomatica("equipo", "Comprar y refinar equipo", true, roidle.app.LoQueHaceLaApp.EXPLICA_EQUIPO,
            opciones = listOf(OpcionesDeParte(listOf("Solo la build", "Lo que rinda más"), 0, "Qué se pone, compra y farmea"),
                OpcionesDeParte(listOf("El arma primero", "Todo por igual"), 0, "Refino arriesgado (arriba del nivel seguro)")),
            ultimo = "Hace 8 min · Arkan: Purifiqué e hice 7 intentos en 3 piezas (5 logrados) en un solo viaje; no quedan minerales para otro intento.",
            numero = NumeroDeParte(roidle.app.LoQueHaceLaApp.MINIMO_DE_MINERALES, 10, 2, 100, roidle.app.LoQueHaceLaApp.explicaMinimo(10))),
        ParteAutomatica("armazem", "Guardar en el almacén de la Kafra", true, roidle.app.LoQueHaceLaApp.EXPLICA_ARMAZEM,
            ultimo = "Hace 40 min · Bruma: Guardé 14 objetos (la mochila quedó al 38 %)."),
        ParteAutomatica("culinaria", "Comer y cocinar (la Cocina del juego)", true, roidle.app.LoQueHaceLaApp.EXPLICA_CULINARIA,
            ultimo = "Hace 12 min · Arkan: Como Ensalada de Fuerza (FUE +1 por 20 min)."),
        ParteAutomatica("velocidad", "Pociones de velocidad de ataque", true, roidle.app.LoQueHaceLaApp.EXPLICA_VELOCIDAD,
            ultimo = "Hace 9 min · Arkan: Poción Berserk puesta (+20 % de velocidad de ataque; me quedan 5)."),
        ParteAutomatica("montura", "Subirse al Peco Peco", true, roidle.app.LoQueHaceLaApp.EXPLICA_MONTURA,
            ultimo = "Hace 2 h · Arkan: Me subo (con Maestría de Caballería 5 pega igual de rápido, carga 1.000 más y camina más rápido)."),
        ParteAutomatica("album", "Registrar cartas del álbum", true, roidle.app.LoQueHaceLaApp.EXPLICA_ALBUM,
            ultimo = "Hace 2 h · Lumen: Registré Carta Poring y Carta Fabre."),
        ParteAutomatica("codex", "Gastar puntos del Codex", true, roidle.app.LoQueHaceLaApp.EXPLICA_CODEX,
            ultimo = "Encendido · todavía nada en esta sesión"),
        ParteAutomatica("pracas", "Usar las plazas de EXP y Zeny", false, roidle.app.LoQueHaceLaApp.EXPLICA_PRACAS, ultimo = "Apagado"),
        ParteAutomatica("monedas", "Usar las Monedas de MVP", true, roidle.app.LoQueHaceLaApp.EXPLICA_MONEDAS,
            ultimo = "Hace 1 día · Arkan: Vencí a Eddga en 6 min 20 s y el juego me devolvió a prontera."),
        ParteAutomatica("torre", "Subir la Torre sin Fin (gratis)", true, roidle.app.LoQueHaceLaApp.EXPLICA_TORRE,
            ultimo = "Hace 3 h · Arkan: Terminó la subida (piso 23); vuelvo a cazar."),
        ParteAutomatica("misiones", "Hacer las misiones solas", true, roidle.app.LoQueHaceLaApp.EXPLICA_MISIONES,
            ultimo = "Hace 6 min · Arkan: El contrato «Cazar 30× Zangão» va al piloto de misiones."),
        ParteAutomatica("pase", "Misiones del Pase de Batalla", true, roidle.app.LoQueHaceLaApp.EXPLICA_PASE,
            ultimo = "Hace 5 min · Arkan: Cazar Wolf rinde 1,2 M por hora y en Bosque de Payon les sirve a Bruma y Vesper."),
        ParteAutomatica("cartas", "Farmear cartas: build y álbum", false, roidle.app.LoQueHaceLaApp.EXPLICA_CARTAS, ultimo = "Apagado"),
        // Fuera de «Todo automático» (v1.223); debajo, la salida de ahora y la última (v1.226).
        ParteAutomatica("farmeo", "Farmear el equipo", true, roidle.app.LoQueHaceLaApp.EXPLICA_FARMEO, enTodo = false,
            ultimo = "Hace 25 min · Arkan: Salgo a Monte Mjolnir 06 (≈ 2,2 piezas por hora).",
            detalle = "Ahora: Monte Mjolnir (1) · cada uno en su zona: Redingo · Redingo: Sandalias [1] (una cada 27 min) · contando Redingo: VIP +20 % y Goma de mascar +100 %\n" +
                "Última salida: Depósito de la Fábrica de Juguetes (60 min en el mapa, 70 min desde que salió): cayó Sandalias [1] para " +
                "KnightSkuner (ya puesta) · encajó Carta Matyr en Sandalias [1] (KnightSkuner) · EXP del grupo: +1,70 M (cazando como antes " +
                "de salir, ≈ +3,50 M: 1,80 M menos) · zeny: +8.000."),
    )

    fun vista(pausados: Boolean = false): VistaApp {
        val ps = personajes()
        return VistaApp(true, ps, pausados, registro, BotAppVista(partes, 2, roidle.app.LoQueHaceLaApp.EXPLICA_MODO,
            listOf(PropuestaVista("c:2213", "Comprar para Arkan", "Gorro [1] (12.000 z en Tienda de Prontera): +1.240 z/h · se paga en 9,7 h")),
            "Cazan en Bosque de Payon. El autopiloto se queda aquí: sumando EXP y zeny, ningún otro rinde un 15\u00A0% más.",
            // v1.375: en grupo o «Farmear por mi cuenta», una vez para todo lo que caza el grupo.
            ComoCazaVista(true, "Ahora, en Bosque de Payon, cada uno en su zona: Bruma, Vesper (≈ 1.240 monstruos por hora entre todos; juntos, ≈ 890).",
                roidle.nucleo.ComoCazaElGrupo.texto(roidle.nucleo.ComoCazaElGrupo.Comparacion(roidle.nucleo.ComoCazaElGrupo.Forma("abyss_01", 3_420_000.0, 410.0),
                    roidle.nucleo.ComoCazaElGrupo.Forma("pay_fild02", 1_610_000.0, 1_240.0, setOf("Bruma", "Vesper")))) { if (it == "abyss_01") "Lago del Abismo (F1)" else "Bosque de Payon" },
                roidle.app.LoQueHaceLaApp.EXPLICA_COMO_CAZA)),
            ps.mapIndexed { k, p -> CuentaVista(p.clave, p.nombre, "Cuenta ${k + 1} · " + p.claseNombre, p.icono, true) },
            // v1.377: cada cuenta por su personaje, con su clase y su nivel.
            listOf(PerfilVista("gremio", "Gremio de Payon", "1 grupo de 3 · 1 sola", true, listOf(
                QuienVista("Arkan", "Espadachín · Nv 58", "sword", lider = true, titulo = "Los de Payon"), QuienVista("Bruma", "Espadachín · Nv 55", "sword"),
                QuienVista("Lumen", "Sacerdote · Nv 71", "cross"), QuienVista("Vesper", "Pistolero · Nv 61", "crosshair", titulo = "Sola"))),
                PerfilVista("solo", "Solo Arkan", "1 sola", false, listOf(QuienVista("Arkan", "Espadachín · Nv 58", "sword")))),
            version = "1.204",
            ahora = ahoraDeArkan,
            actualizacion = ActualizacionVista("Tienes la última (v1.204) · revisado a las 21:02.", sola = true, conLlave = true),
            grupos = tusGrupos(), ahoras = mapOf("p" to ahoraDeArkan), hallazgos = hallazgos)
    }

    /**
     * «Builds que van juntas» del grupo de Arkan, Bruma y Lumen (v1.295): Arkan y Lumen cambiarían; Bruma ya sigue la suya, que elegiste tú
     * (v1.296: queda fija; el grupo es SS y cambiándola subirían un 12 % más rápido). Con [calculando], mientras se calcula la primera vez.
     */
    fun buildsJuntas(calculando: Boolean = false): VistaBuildsJuntas = if (calculando) VistaBuildsJuntas(calculando = true) else VistaBuildsJuntas(
        listOf(
            FilaBuildJunta("p", "Arkan", "Espadachín", "Espada y escudo · VIT", "b", "Mandoble · FUE y AGI", true),
            FilaBuildJunta("a0", "Bruma", "Espadachín", "Mandoble · FUE y AGI", "a", "Mandoble · FUE y AGI", false, fija = true),
            FilaBuildJunta("a2", "Lumen", "Sacerdote", "Sacerdote · Batalla con maza", "s2", "Sacerdote · Apoyo de grupo", true),
        ),
        "Con estas suben un 38 % más rápido que con las de ahora y aguantan el 61 % de los mapas de su nivel (ahora, el 44 %).", 2,
        tier = "SS", sinFijar = "Cambiando también la de Bruma (a Espada y escudo · VIT), suben un 12 % más rápido.")

    /** «Elegir build» de Arkan con su grupo (v1.296): ordenadas por cómo van con Bruma y Lumen; con [calculando], todavía sin orden. */
    fun conSuGrupo(calculando: Boolean = false): VistaConSuGrupo = VistaConSuGrupo("Bruma (Mandoble · FUE y AGI) y Lumen (Sacerdote · Batalla con maza)",
        if (calculando) emptyMap() else mapOf("cavaleiro-lanca" to OpcionConSuGrupo(0, "SSS", "La que mejor va con su grupo"),
            "templario-crux" to OpcionConSuGrupo(1, "A", "Suben un 64 % más lento")),
        sinContar = listOf("Vesper"), calculando = calculando)

    /**
     * Ajustes › Guía de builds (v1.385), con builds de verdad: los cuatro de siempre (Arkan sigue una oficial; Bruma, ninguna) y, sin conectar, una
     * Paladín con la oficial de su clase de antes, un Principiante sin build y una cuenta que nunca entró.
     */
    fun quienesSiguenBuild(): List<QuienSigueBuild> {
        fun uno(clave: String, lugar: Int, nombre: String, job: Int?, nivel: Int?, icono: String, build: String?, nota: String, conectado: Boolean = true, puede: Boolean = true): QuienSigueBuild {
            val b = roidle.app.Registro.datos.build(build)?.paraClase(job)
            return QuienSigueBuild(clave, lugar, nombre, listOfNotNull(job?.let { roidle.app.Registro.claseNombre(it) }, nivel?.let { "Nv $it" }).joinToString(" · "), icono,
                job?.let { roidle.nucleo.SeguirBuild.CLASES[it] }, job != null && job in roidle.nucleo.Trascendidas.CLASES, nivel, b?.id, b?.nombre, b?.oficial == true, nota, conectado, puede)
        }
        return listOf(
            uno("p", 0, "Arkan", 1, 58, "sword", "Knight/duas-maos", "La elegiste tú"),
            uno("a0", 1, "Bruma", 1, 55, "sword", null, "Repartes tú los puntos"),
            uno("a2", 3, "Lumen", 8, 71, "cross", "sacerdote-suporte", "La eligió la app"),
            uno("a1", 2, "Vesper", 24, 61, "crosshair", "justiceiro-rifle-crit", "La elegiste tú"),
            uno("l4", 4, "Kaelion", 4015, 45, "sword", "Crusader/fe", "La elegiste tú", conectado = false),
            uno("l5", 5, "Nilo", 0, 8, "user", null, "Elígesela tú: de ella sale a qué clase va", conectado = false),
            uno("l6", 6, "diego_sil883", null, null, "user", null, "Conéctala una vez para poder elegirle build", conectado = false, puede = false),
        )
    }

    /**
     * Tus cuentas y tus grupos (v1.292): Arkan lleva «Los de Payon» con Bruma y Lumen (que solo apoya) y Vesper juega sola. Con [dosGrupos], Lumen
     * lleva el Grupo 2 con Vesper, y el Grupo 2 espera a Vesper, que fue a la ciudad.
     */
    fun tusGrupos(dosGrupos: Boolean = false): TusGruposVista {
        fun cuenta(l: Int, clave: String, nombre: String, detalle: String, icono: String, grupo: Int, lider: Boolean, queHace: String, apoyo: Boolean = false) =
            CuentaEnGruposVista(l, clave, nombre, detalle, icono, grupo, lider, queHace, conectada = true, soloApoyo = apoyo, puedeApoyar = !lider && grupo > 0,
                clase = detalle)
        val cuentas = if (!dosGrupos) listOf(
            cuenta(0, "p", "Arkan", "Espadachín · Nv 58", "sword", 1, true, "Lidera Los de Payon · elige el mapa"),
            cuenta(1, "a0", "Bruma", "Espadachín · Nv 55", "sword", 1, false, "Los de Payon · sigue a Arkan"),
            cuenta(3, "a2", "Lumen", "Sacerdote · Nv 71", "cross", 1, false, "Los de Payon · sigue a Arkan", apoyo = true),
            cuenta(2, "a1", "Vesper", "Pistolero · Nv 61", "crosshair", TusGruposVista.SOLA, false, "Juega sola: su mapa, sus misiones"),
        ) else listOf(
            cuenta(0, "p", "Arkan", "Espadachín · Nv 58", "sword", 1, true, "Lidera Los de Payon · elige el mapa"),
            cuenta(1, "a0", "Bruma", "Espadachín · Nv 55", "sword", 1, false, "Los de Payon · sigue a Arkan"),
            cuenta(3, "a2", "Lumen", "Sacerdote · Nv 71", "cross", 2, true, "Lidera Grupo 2 · elige el mapa"),
            cuenta(2, "a1", "Vesper", "Pistolero · Nv 61", "crosshair", 2, false, "Grupo 2 · sigue a Lumen"),
        )
        val grupos = listOfNotNull(
            GrupoVista(1, "Los de Payon", "Los de Payon", "Arkan", true, nombreAhora = "Los de Payon", mapa = "Bosque de Payon",
                expHora = if (dosGrupos) "1,9 M" else "2,9 M", lugarLider = 0),
            if (dosGrupos) GrupoVista(2, "", "Grupo 2", "Lumen", true, nombreAhora = "Lumen", mapa = "Cueva de Payon 1", expHora = "≈1,6 M",
                estado = "Falta Vesper: viajando o cambiando de mapa: la invito al llegar.", lugarLider = 3) else null,
        )
        return TusGruposVista(cuentas, grupos, if (dosGrupos) "2 grupos" else "1 grupo de 3 · 1 sola", titulos = listOf("Los de Payon", "Grupo 2", "Grupo 3"),
            nuevo = if (dosGrupos) 3 else 2)
    }

    /**
     * «Los de Payon» en dos teléfonos (v1.385): aquí, Arkan y Bruma; en el otro, Lumen y Vesper. [lleva]: lo lleva este; [estado]: 0, sin conectar; 1, por turnos;
     * 2, los dos pilotos sincronizados.
     */
    fun enDosTelefonos(lleva: Boolean = true, estado: Int = 2): TusGruposVista {
        val t = tusGrupos(dosGrupos = true)
        val alla = listOf(QuienVista("Lumen", "Sacerdote · Nv 71", "cross", lider = !lleva), QuienVista("Vesper", "Pistolero · Nv 61", "crosshair"))
        val notas = when (estado) {
            0 -> emptyList()
            1 -> listOf(NotaDelGrupo("Con Lumen y Vesper, del otro teléfono. " + if (lleva) "El mapa lo elige este." else "El mapa lo elige Lumen."),
                NotaDelGrupo("No encuentro el otro teléfono: pon los dos en el mismo wifi (no en el de invitados) y con RO Idle encendido. Mientras tanto se turnan.", true))
            else -> listOf(NotaDelGrupo("Con Lumen y Vesper, del otro teléfono. Los dos pilotos van sincronizados: " + if (lleva) "este elige el mapa para todos, también " +
                "para lo que buscan las del otro." else "Lumen elige el mapa para todos, también para lo que buscan las de aquí."))
        }
        val d = DosTelefonosVista(lleva, "Los de Payon#482913", "482913", if (estado == 0) emptyList() else alla, juntos = estado == 2, notas = notas)
        val aqui = t.cuentas.filter { it.grupo == 1 }.map { cu ->
            if (lleva) cu else cu.copy(lider = false, queHace = "Los de Payon · sigue al otro teléfono", puedeApoyar = cu.lugar != 0)
        }
        val g = t.grupos.first().copy(lider = if (lleva) "Arkan" else "Lumen", dosTelefonos = d, expHora = if (estado == 0) null else "1,9 M", mapa = if (estado == 0) null else "Bosque de Payon",
            nombreAhora = if (estado == 0) null else "Los de Payon")
        return t.copy(cuentas = aqui + t.cuentas.filter { it.grupo == 2 }.map { it.copy(grupo = TusGruposVista.APAGADA, lider = false, conectada = false, queHace = "No se conecta") },
            grupos = listOf(g), resumen = "1 grupo en 2 teléfonos (2 aquí) · 2 apagadas", nuevo = 2)
    }

    /** Con [v], de un grupo en dos teléfonos que lleva este (v1.386): Vesper y Lumen, del otro, como los muestra la app con lo que él contó. */
    fun conLosDeAlla(v: VistaApp, cortado: Boolean = false): VistaApp {
        roidle.app.LosDeAlla.fichas = personajes().filter { it.lugar >= 2 }.map { p -> p.copy(soloApoyo = p.nombre == "Lumen", haceSolo = p.haceSolo.ifEmpty { haceSolo() }) }
        val alla = roidle.app.LosDeAlla({}, {}, { it() }) { _, _, _, _ -> true }.vistas(1, { it != "codex" }, 1L, cortado)
        roidle.app.LosDeAlla.fichas = emptyList()
        return v.copy(deAlla = alla, grupos = v.grupos?.let { g -> g.copy(grupos = g.grupos.map { x -> x.copy(dosTelefonos = x.dosTelefonos?.copy(conFichas = true)) }) })
    }

    /**
     * Bruma por su cuenta (v1.270): caza en su mapa, con su piloto y lo que le conviene. [propuesto]: el mapa que le conviene (con «Ir»);
     * [fijado]: el que le fijaste (con «Soltar»).
     */
    fun brumaPorSuCuenta(p: VistaPersonaje, propuesto: String? = null, fijado: String? = null): VistaPersonaje {
        val aqui = fijado ?: "Cueva de Payon 1"
        val mapa = when {
            fijado != null -> "Lo fijaste: se queda en $fijado hasta que lo sueltes."
            propuesto != null -> "Le conviene $propuesto: ≈ 1,02 M EXP y 45 k z por hora. Llévala con «Ir»."
            else -> "Caza lo de su misión en $aqui; después vuelve a su mapa."
        }
        val delPiloto = "Caza 12 de 30 Zombie en $aqui para «Contrato del Tablón: Zombie»."
        val mision = MisionVista("m7", "Contrato del Tablón: Zombie", "Tablón", 12, 30, false,
            listOf(ObjetivoVista("Cazar 30 Zombie", TipoObjetivo.CAZAR, 12, 30, aqui, falta = "≈ 14 min")), recompensa = "2.600 z · 900 EXP base",
            piloto = PilotoMision.HACIENDO, enCola = 1, nota = delPiloto, quitar = true)
        return p.copy(frase = "Caza sola en $aqui", resumen = p.resumen.copy(mapa = aqui), expHora = "1,18 M", expHoraValor = 1_180_000.0,
            combate = p.combate?.copy(ahora = "Atacando Zombie"), grupo = TusGruposVista.SOLA, lider = false, papel = "Juega sola: su mapa, sus misiones",
            porSuCuenta = PorSuCuentaVista(independiente = true, mapa = mapa, propuesto = propuesto, fijado = fijado),
            piloto = PilotoVista(delPiloto, enCola = 2, historia = true, hayHistoria = true),
            misiones = listOf(mision) + p.misiones.map { if (it.piloto == PilotoMision.EN_COLA) it.copy(piloto = PilotoMision.SU_PILOTO, enCola = 0) else it },
            paraEmpezar = listOf(MisionVista("m8", "Contrato del Tablón: Skeleton", "Tablón", 0, 25, false,
                listOf(ObjetivoVista("Cazar 25 Skeleton", TipoObjetivo.CAZAR, 0, 25, "Cueva de Payon 1")), recompensa = "2.400 z", hacer = true)))
    }

    private data class MapaDemo(val n: String, val exp: Int, val zeny: Int, val riesgo: Riesgo, val ab: Int, val aqui: Boolean = false,
                                val niveles: String, val monstruos: List<Pair<String, Int>>, val jugadores: Int, val mats: Int = 0)
    private val mapas = listOf(
        MapaDemo("Bosque de Payon", 1240, 58, Riesgo.SEGURO, 412, true, "Nv 13–25", listOf("Wolf" to 25, "Smokie" to 18, "Bigfoot" to 25, "Willow" to 8), 18, 21),
        MapaDemo("Cueva de Payon 1", 1180, 66, Riesgo.SEGURO, 388, niveles = "Nv 13–31",
            monstruos = listOf("Skeleton" to 10, "Zombie" to 15, "Archer Skeleton" to 31, "Soldier Skeleton" to 29), jugadores = 41, mats = 34),
        MapaDemo("Campos de Geffen 03", 1020, 45, Riesgo.POCIONES, 301, niveles = "Nv 12–26",
            monstruos = listOf("Mandragora" to 12, "Poporing" to 14, "Coco" to 17), jugadores = 9, mats = 12),
        MapaDemo("Cueva de Orcos", 960, 83, Riesgo.ARRIESGADO, 266, niveles = "Nv 24–28",
            monstruos = listOf("Orc Zombie" to 24, "Orc Skeleton" to 28), jugadores = 27, mats = 55),
        MapaDemo("Desierto de Sograt 03", 870, 60, Riesgo.SEGURO, 290, niveles = "Nv 19–29",
            monstruos = listOf("Scorpion" to 24, "Hode" to 26, "Desert Wolf" to 27), jugadores = 6, mats = 18),
        MapaDemo("Mina de Mjolnir", 760, 102, Riesgo.MORTAL, 198, niveles = "Nv 30–41",
            monstruos = listOf("Skeleton Worker" to 30, "Golem" to 25, "Steel Chonchon" to 30), jugadores = 3, mats = 71),
    )

    /** El grupo del ejemplo y la parte de la EXP de cada uno. */
    private val grupo = listOf("Arkan" to 0.33, "Bruma" to 0.27, "Vesper" to 0.24, "Lumen" to 0.16)

    private fun corto(v: Double): String = (if (v >= 1000) String.format(java.util.Locale.US, "%.2f", v / 1000.0) + " M"
        else String.format(java.util.Locale.US, "%.0f", v) + " k").replace('.', ',')

    fun mapas(nombre: String, meta: MetaMapa): VistaMapas {
        val exp = meta == MetaMapa.EXP
        val valor = { m: MapaDemo -> when (meta) { MetaMapa.EXP -> m.exp; MetaMapa.MEJORA -> m.mats; else -> m.zeny } }
        val l = mapas.sortedByDescending(valor)
        val unidad = when (meta) { MetaMapa.EXP -> "EXP por hora"; MetaMapa.MEJORA -> "z por hora al NPC"; else -> "Zeny por hora" }
        return VistaMapas("Para el grupo de 4 · los mueve a todos", unidad,
            l.map { m ->
                val v = valor(m)
                val txt = if (exp) corto(v.toDouble()) else "$v k z"
                val tope = grupo.first().second
                val total = m.exp.toDouble()
                val detalle = DetalleMapa(
                    porHora = listOf(corto(total) to "EXP de todos", "${m.ab}" to "monstruos", "+${m.zeny} k" to "zeny (botín)"),
                    cadaUno = grupo.map { (n, f) -> ExpDeUno(n, corto(total * f), (f / tope).toFloat()) },
                    monstruos = m.monstruos.mapIndexed { i, (n, nv) -> MonstruoDelMapa(n, nv, "~${(m.ab * listOf(0.45, 0.3, 0.17, 0.08)[i]).toInt()} por hora") },
                    materiales = if (meta == MetaMapa.MEJORA) listOf("Oridecon en bruto" to "0,4 por hora", "Elunium en bruto" to "0,9 por hora") else emptyList(),
                    riesgo = when (m.riesgo) {
                        Riesgo.SEGURO -> "Seguro: el tanque, Bruma, se recupera entre peleas sin pociones."
                        Riesgo.POCIONES -> "Con pociones: el tanque, Bruma, bebe ~60 por hora y aguanta cada pelea."
                        Riesgo.ARRIESGADO -> "Arriesgado: alguna pelea puede dejar al tanque, Bruma, con poca vida, aun con ~180 pociones por hora."
                        Riesgo.MORTAL -> "Te puede matar: hay peleas que el tanque, Bruma, no aguanta."
                    } + " ${m.jugadores} jugadores en el mapa.")
                FilaMapa(m.n, m.n, txt, v.toDouble(), m.riesgo, "${m.ab} monstruos/h", m.aqui, niveles = m.niveles,
                    monstruos = m.monstruos.joinToString(" · ") { it.first }, detalle = detalle)
            }, grupo = true, sePuedeFijar = true)
    }

    fun ahoraMapa(fijado: Boolean = false) = AhoraMapa("pay_fild01", "Bosque de Payon",
        if (fijado) "AHORA · LO FIJASTE" else "AHORA · LO ELIGE EL AUTOPILOTO", Riesgo.SEGURO,
        listOf("1,24 M" to "EXP/h", "+42 k" to "zeny/h", "412" to "monstruos/h"), medido = true,
        siguiente = if (fijado) "Se quedan aquí hasta que lo sueltes: el autopiloto no los mueve."
        else "El autopiloto se queda aquí: sumando EXP y zeny, ningún otro rinde un 15\u00A0% más.", fijado = fijado)

    private data class ObjDemo(val id: Int, val n: String, val tipo: TipoObjeto, val cerrados: String?, val mapas: List<FilaObjetoMapa>)
    private val objetos = listOf(
        ObjDemo(ORIDECON, "Oridecon", TipoObjeto.REFINO, "Glast Heim (Nv 80)", listOf(
            FilaObjetoMapa("mjo", "Mina de Mjolnir", 1.8, Riesgo.MORTAL, "Esqueleto minero · Golem"),
            FilaObjetoMapa("orc", "Cueva de Orcos", 0.9, Riesgo.ARRIESGADO, "Orco zombi · Orco esqueleto"),
            FilaObjetoMapa("pay", "Cueva de Payon 1", 0.4, Riesgo.SEGURO, "Esqueleto · Zombi"))),
        ObjDemo(ELUNIUM, "Elunium", TipoObjeto.REFINO, null, listOf(
            FilaObjetoMapa("pay", "Cueva de Payon 1", 0.7, Riesgo.SEGURO, "Esqueleto · Zombi"),
            FilaObjetoMapa("sog", "Desierto de Sograt 03", 0.5, Riesgo.SEGURO, "Hode · Escorpión"),
            FilaObjetoMapa("gef", "Campos de Geffen 03", 0.3, Riesgo.POCIONES, "Mandrágora · Pétite"))),
        ObjDemo(2607, "Clip", TipoObjeto.EQUIPO, null, listOf(
            FilaObjetoMapa("orc", "Cueva de Orcos", 0.12, Riesgo.ARRIESGADO, "Orco guerrero"),
            FilaObjetoMapa("pay", "Bosque de Payon", 0.05, Riesgo.SEGURO, "Lobo"))),
        ObjDemo(4001, "Carta de Poring", TipoObjeto.CARTA, null, listOf(FilaObjetoMapa("prt", "Campos de Prontera 08", 0.04, Riesgo.SEGURO, "Poring"))),
        ObjDemo(4029, "Carta de Lobo", TipoObjeto.CARTA, null, emptyList()),
        ObjDemo(920, "Garra de lobo", TipoObjeto.MATERIAL, null, emptyList()),
        ObjDemo(949, "Pluma", TipoObjeto.MATERIAL, null, emptyList()),
        ObjDemo(909, "Jellopy", TipoObjeto.MATERIAL, null, emptyList()),
    )

    fun buscar(texto: String): List<ObjetoBuscable> {
        val q = texto.lowercase()
        return objetos.filter { it.n.lowercase().contains(q) }.map { ObjetoBuscable(it.id, it.n, it.tipo) }
    }

    fun faltantes() = listOf(
        Faltante(2607, "Clip", "Para Arkan", TipoObjeto.EQUIPO),
        Faltante(ELUNIUM, "Elunium", "Para Bruma", TipoObjeto.REFINO),
        Faltante(ORIDECON, "Oridecon", "Para Bruma, Vesper y Lumen", TipoObjeto.REFINO),
    )

    fun objeto(id: Int, nombre: String): VistaObjeto {
        val o = objetos.first { it.id == id }
        return VistaObjeto(ObjetoBuscable(o.id, o.n, o.tipo), "Calculado con los números de $nombre", o.mapas.sortedByDescending { it.porHora }, o.cerrados)
    }
}

/** Un [ControlUi] con los datos de ejemplo: las órdenes solo devuelven el aviso del prototipo. */
/** Lo que hace solo de un personaje de la demo (v1.281): [apagadas] en su ficha, [generalApagadas] en Ajustes. */
fun haceSolo(apagadas: Set<String> = emptySet(), generalApagadas: Set<String> = emptySet()): List<InterruptorPropio> =
    roidle.nucleo.LoQueHaceCadaUno.PARTES.map { InterruptorPropio(it.clave, it.texto, it.clave !in apagadas, it.clave !in generalApagadas) }

class ControlDemo(pausados: Boolean = false, activa: Boolean = true, creacion: CreacionVista = CreacionVista(),
                  cuentaNueva: CuentaNuevaVista? = null, cuentasCreadas: List<CuentaCreadaVista> = emptyList()) : ControlUi {
    override var vista: VistaApp by mutableStateOf(if (activa) Demo.vista(pausados) else Demo.vista(pausados).copy(activa = false, personajes = emptyList()))
    override var creacion: CreacionVista by mutableStateOf(creacion)
    private fun nombre(clave: String?) = vista.todos.firstOrNull { it.clave == clave }?.nombre ?: vista.personajes.firstOrNull()?.nombre ?: ""
    override fun hallazgosVistos() { if (vista.hallazgos.any { it.nuevo }) vista = vista.copy(hallazgos = vista.hallazgos.map { it.copy(nuevo = false) }) }

    override fun mapas(clave: String?, meta: MetaMapa) = Demo.mapas(nombre(clave), meta).let { m ->
        if (!mapaFijado) m else m.copy(filas = m.filas.map { it.copy(fijado = it.aqui) })
    }
    /** El mapa de ahora está fijado (para la captura de «Fijado»). */
    var mapaFijado by mutableStateOf(false)
    override fun ahoraMapa(clave: String?) = if (vista.activa) Demo.ahoraMapa(mapaFijado) else null
    override fun fijarMapa(clave: String?, mapa: FilaMapa): String? { mapaFijado = true; return "Fijado: se quedan en ${mapa.nombre} hasta que lo sueltes." }
    override fun soltarMapa(): String? { mapaFijado = false; return "Soltado: el autopiloto vuelve a elegir el mapa." }
    override fun buscarObjetos(texto: String) = Demo.buscar(texto)
    override fun faltantes() = Demo.faltantes()
    override fun objeto(id: Int, clave: String?) = Demo.objeto(id, nombre(clave))
    /** La Guía de builds de ejemplo (v1.385), con las builds de verdad: [quienes], la que sigue cada uno. */
    var quienes: List<QuienSigueBuild> by mutableStateOf(emptyList())
    override fun quienesSiguenBuild(): List<QuienSigueBuild> { if (quienes.isEmpty()) quienes = Demo.quienesSiguenBuild(); return quienes }
    override fun guia() = roidle.app.GuiaParaPantalla.guia(roidle.app.Registro.datos)
    override fun fichaDeBuild(id: String, renacida: Boolean?) = roidle.app.GuiaParaPantalla.ficha(roidle.app.Registro.datos, id, renacida)
    override fun builds(clave: String): List<OpcionBuild> {
        val d = roidle.app.Registro.datos
        val q = quienesSiguenBuild().firstOrNull { it.clave == clave } ?: return emptyList()
        val job = q.clase?.let { c -> (if (q.renacido) roidle.nucleo.Trascendidas.de(c) else c)?.let { d.clases[it]?.job } }
        return roidle.app.GuiaParaPantalla.opciones(d, job, q.nivel ?: 1, null, emptyMap(), d.build(q.buildId), q.nota.startsWith("Repartes"))
    }
    override fun datosDeConexion() = DatosDeConexion("arkan@gremio", "secreto", "", true)

    override fun pausarTodo(pausar: Boolean): String? { vista = vista.copy(pausados = pausar); return if (pausar) "Pausé a los 4. Siguen conectados." else "¡De vuelta a cazar!" }
    override fun resolverAviso(clave: String, accion: AccionAviso) = "Miro ya la munición de ${nombre(clave)}: si puede comprarla, va a la tienda."
    override fun intentarRefino(clave: String, fila: FilaEquipo, listo: (ResultadoRefino) -> Unit): String? = null
    override fun cambiarLimite(clave: String, fila: FilaEquipo, limite: Int) {}
    override fun comprarYPoner(clave: String, fila: FilaEquipo) = "${nombre(clave)} compra y se pone ${fila.mejor?.nombre}."
    override fun comprar(clave: String, fila: FilaEquipo) = "${nombre(clave)} va a la tienda por ${fila.nombre.lowercase()}."
    override fun irACazar(clave: String?, mapa: FilaMapa) = "El grupo viaja a ${mapa.nombre}."
    override fun cazarObjeto(clave: String?, objeto: ObjetoBuscable, mapa: FilaObjetoMapa) = "Cazando ${objeto.nombre} en ${mapa.nombre}. Se quedan ahí hasta que lo cambies."
    override fun entregarMision(clave: String, mision: MisionVista) = "${nombre(clave)} entrega «${mision.nombre}»."
    override fun elegirBuild(clave: String, id: String?): String? {
        val b = roidle.app.Registro.datos.build(id)
        quienes = quienesSiguenBuild().map { if (it.clave == clave) it.copy(buildId = b?.id, build = b?.nombre, oficial = b?.oficial == true, nota = if (b == null) "Repartes tú los puntos" else "La elegiste tú") else it }
        return "Build elegida."
    }
    /** «Builds que van juntas» de ejemplo por grupo (v1.295; vacío = ninguna). */
    var juntas: Map<Int, VistaBuildsJuntas> by mutableStateOf(emptyMap())
    override fun buildsQueVanJuntas(grupo: Int) = juntas[grupo]
    /** «Elegir build» con su grupo de ejemplo por personaje (v1.296; vacío = juega sola). */
    var conSuGrupo: Map<String, VistaConSuGrupo> by mutableStateOf(emptyMap())
    override fun buildsConSuGrupo(clave: String) = conSuGrupo[clave]
    override fun usarBuildsQueVanJuntas(grupo: Int) = "Arkan sigue «Espada y escudo · VIT». Lumen sigue «Sacerdote · Batalla con maza»."
    override fun todoAutomatico(encender: Boolean) = if (encender) "Todo automático encendido." else "Ahora te pregunto antes de cada cambio."
    override fun parteAutomatica(clave: String, encender: Boolean): String? = null
    override fun haceSoloDe(clave: String, parte: String, hacer: Boolean): String? {
        vista = vista.copy(personajes = vista.personajes.map { p ->
            if (p.clave != clave) p else p.copy(haceSolo = p.haceSolo.map { if (it.clave == parte) it.copy(propio = hacer) else it })
        })
        return "${nombre(clave)}: «${roidle.nucleo.LoQueHaceCadaUno.texto(parte)}» ${if (hacer) "encendido" else "apagado"}."
    }
    override fun modoAutopiloto(modo: Int): String? = null
    override fun actualizarSola(encender: Boolean): String? = null
    override fun buscarActualizacion(): String? = null
    override fun instalarActualizacion(): String? = "Instalando la v1.205: la app se cierra un momento y se vuelve a conectar sola."
    override fun llaveDeGitHub(): String? = null
    override fun editarBotJuego(clave: String, cambio: CambioBot): String? = null
    override fun guardarBotJuego(clave: String) = "Guardado en el juego para ${nombre(clave)}."
    override fun deshacerBotJuego(clave: String): String? = null
    override fun volverAConfigOriginal(clave: String): String? = null
    override fun copiarRegistro() = "Resumen copiado. Pégalo en el chat."
    override fun conectar(usuario: String, contrasena: String, personaje: String): String? = null
    override fun revisarNombre(nombre: String): String? = roidle.nucleo.CrearPersonaje.rechazo(roidle.nucleo.CrearPersonaje.normalizar(nombre))
    override fun crearPersonaje(usuario: String, contrasena: String, nuevo: NuevoPersonajeVista): String? {
        creacion = CreacionVista(EstadoCreacion.CREANDO, "Creando personaje...", nuevo.nombre, usuario = usuario); return null
    }
    override fun olvidarCreacion() { creacion = CreacionVista() }
    var cuentaDemo by mutableStateOf<CuentaNuevaVista?>(cuentaNueva)
    var creadasDemo by mutableStateOf(cuentasCreadas)
    override val cuentaNueva: CuentaNuevaVista? get() = cuentaDemo
    override val cuentasCreadas: List<CuentaCreadaVista> get() = creadasDemo
    override fun generarCuenta(femenino: Boolean): String? { cuentaDemo = Demo.cuentaNueva(femenino); return null }
    override fun cambiarCuentaNueva(c: CuentaNuevaVista) { cuentaDemo = c }
    override fun revisarCuentaNueva(c: CuentaNuevaVista): String? = roidle.nucleo.CuentasNuevas.rechazo(
        roidle.nucleo.CuentaNueva(c.nombre, c.telefono, c.correo, c.usuario, c.contrasena, c.femenino, c.personaje, c.peinado, c.color, generada = c.id))
    override fun crearCuenta(): String? = null
    override fun crearPersonajeDeCuentaNueva(id: Long, otroNombre: Boolean): String? = null
    override fun cancelarCreacionDeCuentaNueva() {
        cuentaDemo = cuentaDemo?.takeIf { it.estado == EstadoCuentaNueva.CREANDO_PERSONAJE }
            ?.copy(estado = EstadoCuentaNueva.SIN_PERSONAJE, paso = "", aviso = "Cancelaste la creación del personaje.") ?: cuentaDemo
    }
    override fun cerrarCuentaNueva() { if (cuentaDemo?.estado == EstadoCuentaNueva.LISTA) cuentaDemo = null }
    override fun copiarCuentaCreada(id: Long) = "Copiados el usuario, la contraseña y los demás datos."
    /** Lo que hay en el portapapeles de ejemplo (v1.261): lo copiado con un toque o puesto por la prueba para «Pegar». */
    var portapapeles by mutableStateOf("")
    override fun copiarDato(texto: String, aviso: String, sensible: Boolean): String? { portapapeles = texto; return aviso }
    override fun copiarCuentas(tabla: Boolean): String? {
        val filas = vista.cuentas.mapNotNull { credencialesDe(it.clave)?.let { c -> roidle.nucleo.ListaDeCuentas.Fila(c.usuario, c.contrasena, c.personaje,
            if (it.clave == "p") "Tu principal" else "Acompañante ${it.clave.drop(1).toInt() + 1}") } }
        portapapeles = if (tabla) roidle.nucleo.ListaDeCuentas.tabla(filas) else roidle.nucleo.ListaDeCuentas.lista(filas)
        return "Copiadas tus ${filas.size} cuentas en ${if (tabla) "tabla" else "lista"}."
    }
    override fun resumenDeCuentas() = "6 cuentas: 4 en la app y 2 sin usar"
    /** Lo que el juego mostró de las creadas la última vez que entraron (v1.377); de «diego_sil883» todavía nada. */
    private val vistos = mapOf("lucia_gar4120" to QuienVista("Selwyn", "Acólito · Nv 34", "cross"), "mateo_roc2291" to QuienVista("Kaelion", "Caballero · Nv 78", "sword"))
    override fun quienEs(usuario: String, personaje: String): QuienVista = vistos[usuario] ?: super.quienEs(usuario, personaje)
    override fun cuentasParaCopiar(): List<QuienVista> = vista.grupos!!.cuentas.map { it.renglon.copy(lider = false) } +
        listOf(QuienVista("Selwyn", "Acólito · Nv 34 · sin usar", "cross"), QuienVista("diego_sil883", "falta su personaje"))
    override fun cuentasCopiadas() = leerCuentas(portapapeles)
    override fun leerCuentas(texto: String) = roidle.nucleo.ListaDeCuentas.leer(texto).map { CredencialVista(it.usuario, it.contrasena, it.personaje) }
    /** Las cuentas de ejemplo: el usuario de la pantalla de inicio para la principal y uno inventado para cada acompañante. */
    override fun credencialesDe(clave: String): CredencialVista? {
        // «l3»: la cuenta del lugar 3 (la hoja de la cuenta en Cuentas y grupos, v1.301).
        val k = if (clave.startsWith("l")) clave.drop(1).toIntOrNull()?.let { l -> vista.grupos?.cuentas?.firstOrNull { it.lugar == l }?.clave } ?: clave else clave
        val p = vista.personajes.firstOrNull { it.clave == k } ?: return null
        return if (k == "p") CredencialVista("arkan@gremio", "Rk4mWq8Tz2Lp", p.nombre)
        else CredencialVista("${p.nombre.lowercase()}_${4100 + 37 * p.nombre.length}", "Demo${p.nombre.take(3)}7Xq2", p.nombre)
    }
    override fun conectarConLiderEnNavegador(): String? = null
    override fun desconectar() = "Desconecté a los 4."
    override fun jugarAMano(clave: String): String? = null
    override fun volverAlAutomatico(ranura: Int?): String? = null
    override fun agregarCuenta(): String? = null
    override fun cargarPerfil(id: String) = "Perfil «Solo Arkan» listo para conectar."
    override fun canjearCupon(codigo: String) = "Canjeando en las 4 cuentas…"
    @Composable override fun PanelAvanzado(a: Avanzado) { Vacio("Panel «${a.titulo}».") }
}
