package roidle.nucleo

/**
 * Las cartas de su build que le faltan a un personaje y en qué pieza irían (v1.384; Angel: que «Farmear cartas» «primero se enfocará en las de
 * las builds de los personajes para usarlas en equipamiento y después las del álbum», «de acuerdo a la build [que] se selecciono a cada
 * personaje»). Hasta la v1.383 solo adelantaba la carta del arma ([CartasDeArma]): las demás de la build contaban como cualquiera del Álbum.
 *
 * Una carta común cae 1 vez cada 20.000 monstruos: son horas de caza por una. Por eso no se busca todo lo que nombra la build, sino lo que
 * acabaría puesto, y para saberlo se le pregunta a la guía del equipo como si la carta ya hubiera caído:
 * - [Etapa.YA]: la pieza ya es suya: se encajaría en algo que lleva ([Encaje.siguiente], lo mismo que hace la sesión cuando cae) o en una de la
 *   mochila que, con ella, la guía le pondría;
 * - [Etapa.DESPUES]: con ella en la mochila, la guía le compraría o buscaría una pieza con ranura que la recibe ([EquipoDeBuild.revisar],
 *   [EquipoDeBuild.paraFarmear]), o se la pondría en una fase siguiente de su build. Hasta entonces, la carta se guarda ([Encaje.reservadas]);
 * - ninguna de las dos ([Eleccion.no]): no se busca, y se dice por qué.
 *
 * El orden en que se cazan (con el grupo o cada uno por su cuenta) lo pone [PilotoDeCartas.elegir].
 */
object CartasDeBuild {
    /**
     * En qué orden se buscan. [peso]: lo que cuenta cada personaje que la necesita al comparar dos cartas de la misma etapa, en cartas del Álbum
     * ([PilotoDeCartas.vale]).
     */
    enum class Etapa(val peso: Double) {
        /** Ya la puede llevar: la pieza (o el arma) es suya. */
        YA(CartasDeArma.PESO),
        /** Es de su build, para una pieza que todavía no tiene o para más adelante: se guarda hasta entonces. */
        DESPUES(2.0),
        /** Le falta al Álbum de su cuenta. */
        ALBUM(1.0),
    }

    /**
     * Una carta para su equipo que le falta. [pieza]: en cuál iría (la suya, o la que le falta); [desde]: el nivel al que se la pondría, si es más
     * adelante (0 = a su nivel ya); [tenia]: cuántas tenía al calcularlo, sueltas o encajadas (con una más, le cayó); [deArma]: la que el motor
     * eligió para su arma ([CartasDeArma]); [en]: cuándo se calculó ([Eleccion.sinSoltar]).
     */
    data class Una(val carta: Int, val etapa: Etapa, val pieza: Int, val desde: Int = 0, val tenia: Int = 0, val deArma: Boolean = false, val en: Long = 0L) {
        /** Lo que cuenta frente a otra de su etapa: la que se pondría más adelante, la mitad. */
        val peso: Double get() = if (desde > 0) etapa.peso / 2 else etapa.peso
    }

    /** Las que busca, por carta, y las que su build nombra y no se buscan ([no]: la carta y por qué). */
    data class Eleccion(val buscar: Map<Int, Una> = emptyMap(), val no: Map<Int, String> = emptyMap()) {
        /** Las que le siguen faltando con la [mochila] de ahora: la que cayó después de calcularlo, ya no. */
        fun faltan(mochila: List<EnMochila>): Map<Int, Una> = buscar.filterValues { cuantasTiene(it.carta, mochila) <= it.tenia }

        /**
         * Lo mismo, sin soltar una carta que se está cazando ([cazan]) porque esta cuenta la quite o la deje para después, si [antes] (la cuenta
         * anterior, con la misma build) la buscaba y su build se la sigue pidiendo ([pide]): hasta [FIRME_MS] después de la última que la dio. Lo que
         * vale cada bono se mide en el mapa donde caza y cambia un poco de uno a otro: una pieza que casi empata con la puesta entra en un mapa y
         * sale en el otro, y se iría de carta en carta sin acercarse a ninguna.
         */
        fun sinSoltar(antes: Eleccion?, cazan: Set<Int>, pide: Set<Int>, mochila: List<EnMochila>, ahora: Long): Eleccion {
            val siguen = antes?.faltan(mochila).orEmpty().filter { (c, u) ->
                c in cazan && c in pide && ahora - u.en in 0L until FIRME_MS && (buscar[c]?.etapa ?: Etapa.ALBUM) > u.etapa
            }
            return if (siguen.isEmpty()) this else Eleccion(buscar + siguen, no - siguen.keys)
        }
    }

    /** Lo que se sigue con la carta que se caza aunque una cuenta nueva ya no la dé ([Eleccion.sinSoltar]). */
    const val FIRME_MS = 2 * 3_600_000L

    /** Cuántas copias de la [carta] tiene: sueltas y encajadas. */
    fun cuantasTiene(carta: Int, mochila: List<EnMochila>): Int = sueltas(carta, mochila) + mochila.sumOf { o -> o.cartasPuestas.count { it == carta } }

    private fun sueltas(carta: Int, mochila: List<EnMochila>): Int = mochila.filter { it.itemId == carta && !it.equipado }.sumOf { it.cantidad }

    /** Las que su build le pide desde su nivel y todavía no tiene, ni encajadas ni guardadas ([Encaje.reservadas]). */
    fun lePide(build: Build?, nivel: Int, mochila: List<EnMochila>, datos: DatosDelJuego): Set<Int> =
        Encaje.reservadas(build, nivel, mochila, datos).filter { (c, n) -> n > sueltas(c, mochila) }.keys

    /** El índice de la carta que se prueba como si ya hubiera caído (el juego no usa negativos). */
    private const val PRUEBA = -7_384

    /**
     * Lo que le falta a quien sigue [build] a [nivel] siendo [clase], con lo que lleva y guarda en la [mochila]. [armaConMotor]: la carta del arma que
     * la build ya no cambia la elige el motor (con «Lo que rinda más»), no la build. [armaPorCambiar]: el Director le va a cambiar el arma. [ahora]:
     * cuándo se calcula ([Una.en]).
     */
    fun elegir(build: Build?, nivel: Int, clase: String?, mochila: List<EnMochila>, datos: DatosDelJuego, armaConMotor: Boolean = false,
               armaPorCambiar: Boolean = false, ahora: Long = 0L): Eleccion {
        val deAhora = build?.equipoEn(nivel) ?: return Eleccion()
        val lePiden = lePide(build, nivel, mochila, datos).sorted()
        if (lePiden.isEmpty()) return Eleccion()
        val fases = listOf(deAhora) + build.equipoCompleto.filter { it.desde > deAhora.desde }.sortedBy { it.desde }
        // El arma que la build ya no cambia, si la tiene: con [armaConMotor], su carta no la pone la build.
        val delMotor = if (!armaConMotor) emptySet() else mochila.filter { it.itemId == Encaje.definitiva(build, nivel, RanuraDeBuild.ARMA) }.map { it.indice }.toSet()
        val buscar = LinkedHashMap<Int, Una>()
        val no = LinkedHashMap<Int, String>()
        for (c in lePiden) {
            if (!datos.caeDeComunes(c)) { no[c] = "no cae de monstruos comunes, que son los que caza la app"; continue }
            val con = mochila + EnMochila(PRUEBA, c, 6, 1, 0L, 0)
            val tenia = cuantasTiene(c, mochila)
            val ya = Encaje.siguiente(build, nivel, con, datos, clase, armaPorCambiar = armaPorCambiar) { carta, pieza -> carta != c || pieza in delMotor }
            if (ya != null) { buscar[c] = Una(c, Etapa.YA, ya.pieza.itemId, tenia = tenia, en = ahora); continue }
            var motivo = ""
            // A su nivel y, más adelante, al empezar cada fase que la pide y cuando ya se puede poner una pieza de esa fase que la llevaría.
            busca@ for (f in fases) {
                val ranuras = f.cartas.filter { it.item == c }.map { it.ranura }.toSet()
                if (ranuras.isEmpty()) continue
                val desde = maxOf(nivel, f.desde)
                val alSubir = f.piezas.filter { it.ranura in ranuras }.flatMap { it.todas }.mapNotNull { datos.objeto(it)?.equipo }
                    .filter { it.huecos > 0 && it.nivelMinimo in desde + 1..f.hasta }.map { it.nivelMinimo }
                for (n in (alSubir + desde).distinct().sorted()) {
                    val donde = pondria(build, f, n, if (n == nivel) clase else claseEn(build, n, clase), c, con, datos, delMotor) { if (motivo.isEmpty()) motivo = it } ?: continue
                    buscar[c] = Una(c, if (n == nivel && donde.suya) Etapa.YA else Etapa.DESPUES, donde.pieza, if (n > nivel) n else 0, tenia, en = ahora)
                    break@busca
                }
            }
            if (c !in buscar) no[c] = motivo.ifEmpty { "sin lugar en su equipo" }
        }
        return Eleccion(buscar, no)
    }

    /** La pieza donde iría una carta; [suya]: ya la tiene, puesta o en la mochila. */
    private class Donde(val pieza: Int, val suya: Boolean)

    /**
     * La pieza con ranura que la fase [f] le haría llevar para la carta [c], que ya está en la mochila [con]; null si ninguna, con su [motivo]. Con más
     * copias que lugares (ya guarda una para el único Cinturón [1]), tampoco. El arma no se supone: la elige el cálculo de EXP por hora, así que su
     * carta se busca cuando lleve una con ranura libre y que no vaya a cambiar.
     */
    private fun pondria(build: Build, f: EquipoDeFase, nivel: Int, clase: String?, c: Int, con: List<EnMochila>, datos: DatosDelJuego, delMotor: Set<Int>,
                        motivo: (String) -> Unit): Donde? {
        fun nombre(id: Int) = EquipoDeBuild.nombreConRanuras(datos.objeto(id), id)
        fun huecos(id: Int) = datos.objeto(id)?.equipo?.huecos ?: 0
        val vale by lazy { EquipoDeBuild.valorDeCartas(build, nivel, clase, datos) }
        val lineas by lazy { EquipoDeBuild.revisar(build, nivel, clase, con, datos)?.lineas.orEmpty() }
        val porBuscar by lazy { EquipoDeBuild.paraFarmear(build, nivel, clase, con, datos) }
        for (r in f.cartas.filter { it.item == c }.map { it.ranura }.distinct()) {
            val conRanura = f.piezas.filter { it.ranura == r }.flatMap { it.todas }.filter { huecos(it) > 0 }.distinct()
            if (conRanura.isEmpty()) { motivo("ninguna pieza de su build para ese lugar (${r.nombre.lowercase()}) lleva cartas"); continue }
            if (r == RanuraDeBuild.ARMA) {
                val suya = con.firstOrNull { it.indice in delMotor && huecos(it.itemId) > 0 }
                motivo(if (suya != null) "la carta de su ${nombre(suya.itemId)} la elige el motor de caza, por la EXP que le da"
                    else "hasta que lleve un arma con ranura libre y que no vaya a cambiar")
                continue
            }
            if (r == RanuraDeBuild.ESCUDO && con.any { it.equipado && it.puesto and 34L == 34L }) { motivo("con su arma de dos manos no lleva escudo"); continue }
            if (r == RanuraDeBuild.SEGUNDA_ARMA && !DosArmas.enLugarDelEscudo(f, clase, con, datos)) { motivo("hasta que lleve una daga en cada mano"); continue }
            val aqui = Encaje.EnRanura(build, nivel, r, con, datos)
            // Las cartas sueltas de ese lugar, repartidas entre lo que la guía le haría llevar, como se encajan ([Encaje.siguiente]).
            val quedan = (aqui.ahora + aqui.finales).distinct().flatMap { x -> List(sueltas(x, con)) { x } }.toMutableList()
            var ultima: Donde? = null
            /** Le da a [id] ([suya]: con las [encajadas]) las que le tocan; true si con eso no queda ninguna copia de [c] sin lugar. */
            fun reparte(id: Int, encajadas: List<Int> = emptyList(), suya: Boolean = false): Boolean {
                val van = aqui.recibe(id, encajadas, quedan) { vale(it) }
                van.forEach { quedan.remove(it) }
                if (c in van) ultima = Donde(id, suya)
                return ultima != null && c !in quedan
            }
            val delLugar = lineas.filter { it.ranura == r }
            val puestas = con.filter { it.equipado && it.puesto.toInt() and r.mascara != 0 }.toMutableList()
            for (l in delLugar) {
                val suya = when (l.estado) {
                    EquipoDeBuild.Estado.PUESTO, EquipoDeBuild.Estado.SE_QUEDA -> puestas.firstOrNull { it.itemId == l.objeto }?.also { puestas.remove(it) } ?: continue
                    in LA_PONDRIA -> con.firstOrNull { it.indice == l.indice && it.itemId == l.objeto }
                    else -> continue
                }
                if (reparte(l.objeto, suya?.cartasPuestas.orEmpty(), suya != null)) return ultima
            }
            for (o in porBuscar) if (o.ranura == r && delLugar.none { it.objeto == o.itemId && it.estado in LA_PONDRIA } && reparte(o.itemId)) return ultima
            val noLaConsigue = delLugar.firstOrNull { l -> l.estado == EquipoDeBuild.Estado.OTRA_FUENTE && c in aqui.recibe(l.objeto, emptyList(), listOf(c)) { vale(it) } }?.objeto
            val mejor = delLugar.map { it.objeto }.filter { it !in conRanura }.distinct()
            // A la fase le quedan pocos niveles: lo suyo ya no se gasta ([Encaje.EnRanura]). Si una siguiente también la pide, el motivo es el de esa.
            val siguientes = build.equipoCompleto.filter { it.desde > f.desde }
            val termina = siguientes.isNotEmpty() && f.hasta - nivel <= EquipoDeBuild.ADELANTO_NIVELES
            if (termina && ultima == null && noLaConsigue == null && siguientes.any { s -> s.cartas.any { it.item == c } }) continue
            motivo(when {
                ultima != null -> "ya guarda una para ${nombre(ultima!!.pieza)} y no le toca otra pieza donde ponerla"
                noLaConsigue != null -> "su lugar es ${nombre(noLaConsigue)}, que la app no consigue sola (no se vende en la plaza de Prontera ni cae de monstruos comunes)"
                termina -> "de una etapa de su build que termina al nivel ${f.hasta}"
                mejor.isNotEmpty() -> "en ese lugar (${r.nombre.lowercase()}) le rinde más ${mejor.take(2).joinToString(" y ") { nombre(it) }} que " +
                    "${conRanura.take(2).joinToString(" o ") { nombre(it) }} con su carta"
                else -> "lo que lleva en ese lugar (${r.nombre.lowercase()}) no recibe cartas en esta etapa de su build"
            })
        }
        return null
    }

    /** Lo que la guía le haría llevar: lo de la mochila, lo que prepara en la forja, lo que compra y lo que cae. */
    private val LA_PONDRIA = setOf(EquipoDeBuild.Estado.EN_MOCHILA, EquipoDeBuild.Estado.PREPARAR, EquipoDeBuild.Estado.COMPRAR, EquipoDeBuild.Estado.CAE)

    /** La clase con la que llegará a [nivel]: la de su build a ese nivel (renacido, su trascendida), o la que tiene si ya va más adelante. */
    private fun claseEn(build: Build, nivel: Int, clase: String?): String {
        val suya = BuildsQueVanJuntas.claseEn(build, nivel).first
        clase ?: return suya
        val entonces = if (Trascendidas.es(clase)) Trascendidas.de(suya) ?: suya else suya
        val camino = Trascendidas.camino(build)
        return if (camino.indexOf(clase) > camino.indexOf(entonces)) clase else entonces
    }

    /**
     * Las que busca para su equipo: las de su build que le siguen faltando ([deBuild]) y las que el motor eligió para su arma ([deArma],
     * [CartasDeArma.quiere]).
     */
    fun paraSuEquipo(deBuild: Eleccion?, deArma: CartasDeArma.Eleccion?, mochila: List<EnMochila>): Map<Int, Una> =
        deBuild?.faltan(mochila).orEmpty() + CartasDeArma.quiere(deArma, mochila).associateWith { Una(it, Etapa.YA, deArma!!.arma, deArma = true) }

    /**
     * De las que [faltan] en el Álbum de su cuenta, las que se registrarían al caer: sin las que pide su build, que se guardan para su equipo
     * ([Encaje.reservadas], v1.382). Una de esas que no acabaría puesta ([Eleccion.no]) no se busca para nada.
     */
    fun delAlbum(faltan: Set<Int>, build: Build?, nivel: Int, mochila: List<EnMochila>, datos: DatosDelJuego): Set<Int> =
        faltan - Encaje.reservadas(build, nivel, mochila, datos).keys

    // ── Los textos ──

    private fun carta(id: Int, datos: DatosDelJuego) = datos.objeto(id)?.nombre ?: "carta $id"

    /** «su Calzado [1]», «sus Sandalias [1]», «su arma, Alabarda [1]», «Cinturón [1]» (le falta) o «Bendición de Odín [1], desde el nivel 71». */
    private fun pieza(u: Una, datos: DatosDelJuego): String {
        val nombre = EquipoDeBuild.nombreConRanuras(datos.objeto(u.pieza), u.pieza)
        val suya = when {
            u.deArma -> "su arma, "
            u.etapa != Etapa.YA -> ""
            nombre.substringBefore(' ').let { it.endsWith("as") || it.endsWith("os") || it.endsWith("es") } -> "sus "
            else -> "su "
        }
        return suya + nombre + (if (u.desde > 0) ", desde el nivel ${u.desde}" else "")
    }

    /** Para qué la busca, detrás de su nombre: «su Calzado [1]», «su arma, Alabarda [1]», «la guarda para Cinturón [1]». */
    fun donde(u: Una, datos: DatosDelJuego): String = (if (u.etapa == Etapa.YA) "" else "la guarda para ") + pieza(u, datos)

    /**
     * Lo que busca uno para su equipo, para su ficha y el informe: «ya puede llevar Carta Matyr (su Calzado [1]) · guardaría Carta Mantis (Cinturón [1])
     * · no busca Carta Hidra: hasta que lleve un arma…». Vacío sin ninguna.
     */
    fun texto(buscar: Collection<Una>, no: Map<Int, String>, datos: DatosDelJuego): String {
        fun lista(etapa: Etapa) = buscar.filter { it.etapa == etapa }.joinToString(", ") { "${carta(it.carta, datos)} (${pieza(it, datos)})" }
        return listOf(lista(Etapa.YA).let { if (it.isEmpty()) "" else "ya puede llevar $it" }, lista(Etapa.DESPUES).let { if (it.isEmpty()) "" else "guardaría $it" })
            .plus(no.entries.filter { (c, _) -> buscar.none { it.carta == c } }.groupBy({ it.value }, { it.key }).map { (porque, cs) -> "no busca ${cs.joinToString(", ") { carta(it, datos) }}: $porque" })
            .filter { it.isNotEmpty() }.joinToString(" · ")
    }
}
