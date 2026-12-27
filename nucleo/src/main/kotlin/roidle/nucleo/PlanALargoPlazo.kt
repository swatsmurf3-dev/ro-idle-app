package roidle.nucleo

import kotlin.math.max
import kotlin.math.min

/**
 * El plan a largo plazo (v1.272; PLAN_PROGRESION.md, fase 10.1): una sola meta, llegar antes al 99 con lo que la app compra y refina por
 * el camino. Hasta la v1.271 el mapa valía el zeny más la décima parte de la EXP: una tasa fija (1 zeny = 10 EXP), la misma a nivel 10 que
 * a nivel 90, con equipo por comprar o sin nada en qué gastarlo; y la ruta al 99 solo se mostraba. Ahora el zeny vale las horas que
 * adelanta lo que se compra con él:
 *
 * - [inversiones]: lo que falta pagar y cuánto sube la EXP por hora cada cosa, medido con el motor en su mapa. Las piezas de su build por
 *   comprar, las de su fase y las de las [FASES_ADELANTE] que vienen (cada una frente a lo que tendría puesto para entonces); los refinos
 *   del arma que se pagan con zeny (con el material en la mochila o que vende un NPC; los que esperan Oridecon o Elunium no: ahí el zeny no
 *   apura nada); sin equipo de build, las compras del asesor de equipo.
 * - [simular]: la ruta al 99 sin compras (lo que tarda cada tramo y el zeny que deja) y, por el camino, cada compra en cuanto se puede
 *   (nivel) y alcanza el zeny; cada una acelera lo que queda.
 * - [precio]: lo mismo con un poco más de zeny ahora. Lo que esperaba zeny llega antes (lo que espera nivel, no): de ahí las horas que
 *   ahorra cada zeny ([Precio.horasPorZeny]) y lo que vale en EXP ([Precio.expPorZeny]).
 *
 * Cazar una hora en un mapa vale su EXP más su zeny por [Precio.expPorZeny] ([BonoDeExp.valorDelMapa]).
 */
object PlanALargoPlazo {
    /** Lo más que puede pesar el zeny en una hora de caza en el mapa de la ruta (el resto es la EXP): un tope por si el cálculo se pasa. */
    const val PARTE_MAX = 0.75
    /** Una compra, hasta el 60 % del saldo (la regla de [DirectorDeEquipo]). */
    const val PARTE_DE_UNA_COMPRA = 0.6
    /** Cada intento de refino, hasta un cuarto del saldo ([PlanDeRefino]). */
    const val PARTES_POR_INTENTO = 4
    /** El zeny de más con que se mide lo que vale: el de estas horas cazando en el mapa de la ruta. */
    const val HORAS_DE_MAS = 2.0
    /** Las fases de equipo de la build que se miran además de la de ahora. */
    const val FASES_ADELANTE = 3
    /** Lo que tiene que subir la EXP por hora para nombrarlo entre lo que espera zeny (0,2 %). */
    const val GANANCIA_MIN = 0.002
    /** Lo que valía 1 zeny en EXP hasta la v1.271 (el mapa valía el zeny más la décima parte de la EXP). */
    const val EXP_POR_ZENY_ANTES = 10.0
    /** Lo menos que vale 1 zeny en EXP aunque nada lo espere: lo justo para desempatar (como con un bono de EXP puesto). */
    const val EXP_POR_ZENY_MIN = 0.01
    /** Por debajo de esto (1 zeny = 0,05 EXP), el zeny «casi no adelanta la ruta» en lo que se lee. */
    const val CASI_NADA = 0.05

    enum class Tipo(val texto: String) { PIEZA("pieza de la build"), REFINO("refino"), COMPRA("compra") }

    /**
     * Algo por pagar: [costo] en zeny (en el refino, lo que se espera gastar contando los intentos que fallan), [ganancia] lo que sube la EXP
     * por hora (0,06 = +6 %; 0 si no la sube: se paga igual), desde el nivel [nivel] (0 = ya). [saldoMinimo]: el saldo con que la app lo paga
     * (una compra, hasta el 60 % del saldo; un intento de refino, hasta un cuarto). [cadena] y [paso]: los refinos de una pieza, en orden.
     */
    data class Inversion(val nombre: String, val tipo: Tipo, val costo: Long, val ganancia: Double, val nivel: Int = 0,
                         val saldoMinimo: Long = 0, val cadena: String? = null, val paso: Int = 0,
                         /** Para no confundir dos iguales (dos accesorios iguales, uno en cada mano). */
                         val id: Int = 0,
                         /** El objeto (en una pieza o una compra; 0 en un refino). */
                         val itemId: Int = 0) {
        val rindePorZeny: Double get() = if (costo <= 0) 0.0 else ganancia / costo
    }

    /** Un tramo de la ruta sin compras: [horas] de caza, el zeny por hora que deja y sus niveles. */
    data class Tramo(val horas: Double, val zenyHora: Double, val desde: Int, val hasta: Int)

    /** Una compra de la simulación: a las [hora] horas de caza (con lo ya comprado), en el nivel [nivel]. */
    data class Compra(val inversion: Inversion, val hora: Double, val nivel: Double)

    /** Lo que tarda la ruta con las compras ([horas]) y cuándo se hace cada una. */
    data class Simulacion(val horas: Double, val compras: List<Compra>)

    /**
     * Lo que vale el zeny para un personaje. [expPorZeny]: un zeny en EXP (hasta la v1.271, 10 siempre); [horasPorZeny]: las horas de
     * ruta que ahorra un zeny de más ahora; [expRef] y [zenyRef]: la EXP y el zeny por hora del mapa de la ruta para su nivel; [parteZeny]:
     * lo que pesa el zeny en una hora de caza ahí (0 a [PARTE_MAX]); [esperanZeny]: lo que se compraría antes con zeny de más, en orden;
     * [compras]: lo que se compra por el camino y cuándo; [horas] y [horasSinCompras]: la ruta al 99 con esas compras y sin ninguna.
     */
    data class Precio(
        val expPorZeny: Double,
        val horasPorZeny: Double,
        val expRef: Double,
        val zenyRef: Double,
        val parteZeny: Double,
        val esperanZeny: List<Inversion>,
        val compras: List<Compra>,
        val pendientes: List<Inversion>,
        val horas: Double,
        val horasSinCompras: Double,
    ) {
        /** Los minutos de ruta que adelantan [zeny] zeny de más ahora. */
        fun minutosPor(zeny: Long): Double = horasPorZeny * zeny * 60

        /** Una línea: lo que vale el zeny y por qué. */
        fun texto(): String {
            val utiles = esperanZeny.filter { it.ganancia >= GANANCIA_MIN }
            if (utiles.isEmpty() || expPorZeny < CASI_NADA)
                return "el zeny casi no adelanta la ruta: nada de lo que falta pagar espera zeny (ya alcanza, o espera nivel o material); manda la EXP (hasta la v1.271, 1 zeny = 10 EXP siempre)"
            val vale = "1 zeny vale ≈ ${numero(expPorZeny)} EXP (hasta la v1.271, 10 siempre)"
            val lista = utiles.take(3).joinToString(", ") { "${it.nombre} (≈${"%,d".format(it.costo)} z, +${"%.1f".format(it.ganancia * 100)} % EXP/h)" } +
                (if (utiles.size > 3) " y ${utiles.size - 3} más" else "")
            val min = minutosPor(10_000)
            val adelanta = if (min >= 1) "%.0f min".format(min) else "%.0f s".format(min * 60)
            return "$vale: esperan zeny $lista; cada 10.000 z de más adelantan la ruta ≈ $adelanta"
        }

        /** Las horas al 99 con lo que compra por el camino, en una frase (vacío sin ruta). */
        fun textoRuta(): String {
            if (horas <= 0 || horasSinCompras <= 0) return ""
            fun h(x: Double) = if (x >= 48) "%.0f h (%.1f días)".format(x, x / 24) else "%.0f h".format(x)
            val ahorro = horasSinCompras - horas
            return "Con lo que la app compra y refina por el camino: ~${h(horas)}" + (if (ahorro >= 1) " (${h(ahorro)} menos que sin comprar nada)" else "")
        }

        private fun numero(x: Double): String = when {
            x >= 100 -> "%,.0f".format(x)
            x >= 10 -> "%.1f".format(x)
            else -> "%.2f".format(x)
        }
    }

    /**
     * La ruta con las compras: por cada tramo, el zeny que deja (por hora de caza a su ritmo sin compras: lo que se compra mata más rápido y
     * suelta lo mismo por nivel) y lo que tarda con lo ya comprado. Se compra lo que ya se puede (nivel) y alcanza ([Inversion.saldoMinimo] y
     * el costo sin bajar de [reserva]): lo que más rinde por zeny primero; los refinos de una pieza, en orden.
     */
    fun simular(tramos: List<Tramo>, zeny: Double, reserva: Double, inversiones: List<Inversion>): Simulacion {
        val pendientes = inversiones.filter { it.costo > 0 && it.ganancia >= 0 && it.ganancia.isFinite() }.toMutableList()
        val compras = ArrayList<Compra>()
        var z = zeny
        var mult = 1.0
        var t = 0.0
        fun necesita(i: Inversion) = max(i.costo + reserva, i.saldoMinimo.toDouble())
        fun abierta(i: Inversion, nivel: Double) = i.nivel <= nivel + 1e-9 && (i.cadena == null || pendientes.none { it.cadena == i.cadena && it.paso < i.paso })
        var vueltas = 0
        for (tr in tramos) {
            if (tr.horas <= 0 || !tr.horas.isFinite()) continue
            if (pendientes.isEmpty()) { t += tr.horas / mult; continue }
            val zh = if (tr.zenyHora.isFinite()) tr.zenyHora.coerceAtLeast(0.0) else 0.0
            val niveles = (tr.hasta + 1 - tr.desde).coerceAtLeast(1)
            var x = 0.0
            while (vueltas++ < 20_000) {
                val nivel = tr.desde + niveles * (x / tr.horas)
                while (true) {
                    val i = pendientes.filter { abierta(it, nivel) && z >= necesita(it) - 1e-6 }
                        .maxWithOrNull(compareBy<Inversion>({ it.rindePorZeny }, { -it.costo })) ?: break
                    z -= i.costo; mult *= 1 + i.ganancia; pendientes.remove(i); compras += Compra(i, t, nivel)
                }
                if (x >= tr.horas - 1e-9) break
                if (pendientes.isEmpty()) { t += (tr.horas - x) / mult; break }
                // Hasta lo siguiente que pasa: que alcance el zeny para algo que ya se puede, que se llegue al nivel de algo, o el fin del tramo.
                var dx = tr.horas - x
                for (i in pendientes) {
                    if (abierta(i, nivel)) {
                        val falta = necesita(i) - z
                        if (falta > 0 && zh > 0) dx = min(dx, falta / zh)
                    } else if (i.nivel > nivel) {
                        val xi = (i.nivel - tr.desde).toDouble() / niveles * tr.horas
                        if (xi > x + 1e-9) dx = min(dx, xi - x)
                    }
                }
                dx = max(dx, 1e-6)
                z += zh * dx; t += dx / mult; x += dx
            }
        }
        return Simulacion(t, compras)
    }

    /**
     * Lo que vale el zeny con la ruta sin compras ([tramos]), el saldo de ahora ([zeny], sin tocar la [reserva]) y lo que falta pagar
     * ([inversiones]); [expRef] y [zenyRef], la EXP y el zeny por hora del mapa de la ruta para su nivel. Null sin ruta, sin EXP o sin
     * zeny en ese mapa (no hay con qué medirlo: se usa lo de siempre).
     *
     * Una hora en un mapa con EXP e y zeny z ahorra, frente al de la ruta, (1 − parte)·e/expRef + horasPorZeny·z (parte = zenyRef ×
     * horasPorZeny: la EXP de la ruta trae su zeny, que ya cuenta); en EXP, e + z·expPorZeny con expPorZeny = expRef × horasPorZeny /
     * (1 − parte).
     */
    fun precio(tramos: List<Tramo>, zeny: Long, reserva: Long, inversiones: List<Inversion>, expRef: Double, zenyRef: Double): Precio? {
        if (tramos.none { it.horas > 0 } || !expRef.isFinite() || expRef <= 0 || !zenyRef.isFinite() || zenyRef < 1) return null
        val z0 = zeny.coerceAtLeast(0).toDouble()
        val res = reserva.coerceAtLeast(0).toDouble()
        val base = simular(tramos, z0, res, inversiones)
        val mas = max(1_000.0, zenyRef * HORAS_DE_MAS)
        val conMas = simular(tramos, z0 + mas, res, inversiones)
        val horasPorZeny = ((base.horas - conMas.horas) / mas).takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
        val parte = (zenyRef * horasPorZeny).coerceIn(0.0, PARTE_MAX)
        val acotado = parte / zenyRef
        val expPorZeny = expRef * acotado / (1 - parte)
        // Lo que espera zeny: lo que con zeny de más se compra antes, o que solo se compra con él.
        val antes = conMas.compras.associate { it.inversion to it.hora }
        val compradas = base.compras.map { it.inversion }.toSet()
        val esperan = base.compras.filter { c -> antes[c.inversion]?.let { it < c.hora - 1e-6 } == true }.map { it.inversion } +
            conMas.compras.map { it.inversion }.filter { it !in compradas }
        return Precio(expPorZeny, acotado, expRef, zenyRef, parte, esperan, base.compras,
            inversiones.filter { it.costo > 0 }, base.horas, tramos.filter { it.horas > 0 && it.horas.isFinite() }.sumOf { it.horas })
    }

    /**
     * El plan en la ficha de cada personaje (v1.274; antes solo en el informe): lo que vale su zeny ([vale]), lo que tarda al 99 ([al99]; null
     * sin ruta) y lo que espera zeny ([esperan]; null si nada). Para todos: la principal, los del grupo y los que juegan por su cuenta.
     */
    data class Ficha(val vale: String, val al99: String?, val esperan: String?)

    /** [p] en la ficha; [conCompras]: la app compra y refina por el camino («Comprar y refinar equipo» encendido). */
    fun ficha(p: Precio, conCompras: Boolean): Ficha {
        fun horas(x: Double) = if (x >= 48) "%.0f h (%.1f días de caza)".format(x, x / 24) else "%.0f h".format(x)
        val vale = if (p.expPorZeny < CASI_NADA) "Su zeny casi no adelanta su ruta: manda la EXP"
            else "1 zeny vale ≈ ${if (p.expPorZeny >= 10) "%.0f".format(p.expPorZeny) else "%.2f".format(p.expPorZeny)} EXP en su ruta (antes, 10 siempre)"
        val ahorro = p.horasSinCompras - p.horas
        val al99 = when {
            conCompras && p.compras.isNotEmpty() && p.horas > 0 && p.horasSinCompras > 0 ->
                "Al 99: ~${horas(p.horas)} con lo que la app compra y refina por el camino" + (if (ahorro >= 1) " (${horas(ahorro)} menos que sin comprar nada)" else "")
            p.horasSinCompras > 0 -> "Al 99: ~${horas(p.horasSinCompras)} a su ritmo de ahora"
            else -> null
        }
        val utiles = p.esperanZeny.filter { it.ganancia >= GANANCIA_MIN }
        val esperan = utiles.takeIf { it.isNotEmpty() && p.expPorZeny >= CASI_NADA && conCompras }?.let { l ->
            "Esperan zeny: " + l.take(3).joinToString(", ") { "${it.nombre} (≈${"%,d".format(it.costo)} z)" } + (if (l.size > 3) " y ${l.size - 3} más" else "")
        }
        return Ficha(vale, al99, esperan)
    }

    /** Lo que vale el zeny en una frase corta (la razón del mapa). */
    fun textoCorto(expPorZeny: Double): String =
        if (expPorZeny < CASI_NADA) "el zeny casi no adelanta tu ruta: manda la EXP"
        else "1 zeny ≈ ${if (expPorZeny >= 10) "%.0f".format(expPorZeny) else "%.2f".format(expPorZeny)} EXP según tu plan (antes, 10)"

    /** Lo que vale el zeny para el grupo, en EXP: el promedio de lo que vale para cada uno de los que tienen plan; null si nadie tiene. */
    fun expPorZenyDelGrupo(precios: List<Precio?>): Double? = precios.filterNotNull().map { it.expPorZeny }.takeIf { it.isNotEmpty() }?.average()

    /**
     * Lo que sube la EXP por hora cada objeto por comprar de [inversiones] (0,06 = +6 %; el mayor si está dos veces): con esto la app compra
     * primero lo que más adelanta la ruta por cada zeny ([DirectorDeEquipo.planDeLaBuild]).
     */
    fun ganancias(inversiones: List<Inversion>): Map<Int, Double> =
        inversiones.filter { it.itemId > 0 && it.tipo != Tipo.REFINO }.groupBy { it.itemId }.mapValues { (_, l) -> l.maxOf { it.ganancia } }

    /** Los tramos de [ruta] para [simular]. */
    fun tramos(ruta: PlanificadorDeRuta.Ruta): List<Tramo> = ruta.tramos.map { Tramo(it.horas, it.zenyHora, it.desde, it.hasta) }

    /**
     * Lo que falta pagar para [yo] y cuánto sube su EXP por hora cada cosa: lo mejor que rinde con el motor entre [mapas] (los de su nivel;
     * solo los seguros, como la ruta), así cuenta también la armadura que deja cazar en un mapa mejor. Las piezas de [build] por comprar
     * (fase de ahora y las [FASES_ADELANTE] siguientes; cada una frente a lo que tendría puesto para entonces; el arma que «decide el
     * cálculo de armas», si se vende), los refinos del arma que se pagan con zeny y, sin equipo de build, lo mejor de [recomendaciones] por
     * ranura. Vacío para quien solo apoya (el motor no mide lo que cura) o si el motor no da EXP en ningún mapa seguro.
     */
    fun inversiones(
        yo: Luchador, mapas: List<String>, build: Build?, clase: String?, mochila: List<EnMochila>, datos: DatosDelJuego, cat: Catalogo?,
        evitar: Set<Int>, pocion: Pocion, calibracion: Double, habilidades: List<HabilidadOfensiva>?, spMax: Int,
        apoyo: Boolean = false, recomendaciones: List<AsesorDeEquipo.Recomendacion> = emptyList(),
        /** Hasta qué refino se lleva cada pieza (el límite que eliges en su detalle; v1.201). */
        limiteRefino: (EnMochila) -> Int = { Int.MAX_VALUE },
        /** La progresión de equipo encendida (la build y el refino); apagada, la app solo compra lo automático del asesor. */
        progresion: Boolean = true,
    ): List<Inversion> {
        val donde = mapas.filter { it in datos.mapas }.distinct()
        if (apoyo || donde.isEmpty()) return emptyList()
        if (!progresion) return compras(recomendaciones.filter { it.automatica }).mapIndexed { i, x -> x.copy(id = i + 1) }
        val rinde = { l: Luchador -> mejor(l, donde, datos, cat, evitar, pocion, calibracion, habilidades, spMax) }
        val base = rinde(yo) ?: return emptyList()
        val out = ArrayList<Inversion>()
        out += piezas(yo, base, build, clase, mochila, datos, rinde)
        out += refinosDelArma(yo, base, mochila, datos, limiteRefino, rinde)
        if (build?.equipoCompleto.isNullOrEmpty()) out += compras(recomendaciones)
        return out.mapIndexed { i, x -> x.copy(id = i + 1) }
    }

    /** Lo mejor que rinde [l] entre [mapas]: el de más EXP por hora sin riesgo de muerte (como elige la ruta); null si no hay ninguno. */
    fun mejor(l: Luchador, mapas: List<String>, datos: DatosDelJuego, cat: Catalogo?, evitar: Set<Int>, pocion: Pocion, calibracion: Double,
              habilidades: List<HabilidadOfensiva>?, spMax: Int): Rendimiento? =
        mapas.mapNotNull { MotorDeCaza.rendimiento(it, l, datos, cat, evitar, pocion, calibracion, null, habilidades, spMax) }
            .filter { it.riesgo.orden <= Riesgo.POCIONES.orden && it.expHora > 0 && it.expHora.isFinite() }.maxByOrNull { it.expHora }

    /**
     * Las piezas de la build por comprar, fase por fase, cada una frente a lo que tendría puesto para entonces: lo que la guía dice comprar y
     * el arma que elige el cálculo de armas (la de la build), si la vende un NPC.
     */
    private fun piezas(yo: Luchador, base: Rendimiento, build: Build?, clase: String?, mochila: List<EnMochila>, datos: DatosDelJuego,
                       rinde: (Luchador) -> Rendimiento?): List<Inversion> {
        build ?: return emptyList()
        val actual = build.equipoEn(yo.nivel) ?: return emptyList()
        val fases = listOf(actual) + build.equipoCompleto.filter { it.desde > actual.desde }.sortedBy { it.desde }.take(FASES_ADELANTE)
        val out = ArrayList<Inversion>()
        var lu = yo
        var r = base
        var eq = mochila
        var falso = -1_000
        for (f in fases) {
            val ahora = f === actual
            val rev = EquipoDeBuild.revisar(build, if (ahora) yo.nivel else f.desde, clase, eq, datos) ?: continue
            for (l in rev.lineas) {
                val precio = when (l.estado) {
                    EquipoDeBuild.Estado.COMPRAR -> l.precio
                    // El arma la elige el cálculo de armas (DirectorDeEquipo): se cuenta la de la build si se vende y no es la puesta.
                    EquipoDeBuild.Estado.LO_DECIDE_EL_ARMA -> if (eq.any { it.equipado && it.itemId == l.objeto }) 0
                        else AsesorDeEquipo.dondeComprar(l.objeto, datos)?.second ?: 0
                    else -> 0
                }
                if (precio <= 0) continue
                val o = datos.objeto(l.objeto) ?: continue
                val e = o.equipo ?: continue
                // La daga de la mano izquierda (v1.385; [DosArmas]) va en el lugar del escudo: no cambia la de la derecha.
                val pedida = if (l.ponerEn != 0 && (l.ponerEn and e.donde == l.ponerEn || l.ranura == RanuraDeBuild.SEGUNDA_ARMA)) l.ponerEn else e.donde
                // Un accesorio que va en cualquier mano: en la que está libre (si no, en la primera).
                val donde = if (pedida != 136) pedida else listOf(8, 128).firstOrNull { m -> eq.none { it.equipado && it.puesto.toInt() and m != 0 } } ?: 8
                val obj = if (donde == e.donde) o else o.copy(equipo = e.copy(donde = donde))
                val nuevo = Proyeccion.conPieza(lu, eq, obj, datos)
                val r2 = nuevo?.let(rinde)
                val g = if (r2 == null || r.expHora <= 0) 0.0 else (r2.expHora / r.expHora - 1).coerceAtLeast(0.0)
                out += Inversion(o.nombre, Tipo.PIEZA, precio.toLong(), if (g.isFinite()) g else 0.0, if (ahora) 0 else f.desde,
                    saldoMinimo = (precio / PARTE_DE_UNA_COMPRA).toLong(), itemId = o.id)
                // Lo que viene se mide con esta puesta (la build se la pone igual).
                val salen = if (donde and 2 != 0) eq.filter { it.equipado && it.puesto.toInt() and (2 or (if (donde and 32 != 0) 32 else 0)) != 0 }
                    else Proyeccion.quita(eq, donde)
                eq = eq.filter { it !in salen } + EnMochila(falso--, o.id, 5, 1, donde.toLong(), 0)
                if (nuevo != null && r2 != null && r2.expHora > 0) { lu = nuevo; r = r2 }
            }
        }
        return out
    }

    private fun suelta(mochila: List<EnMochila>, id: Int): Int = mochila.filter { it.itemId == id && !it.equipado }.sumOf { it.cantidad.coerceAtLeast(0) }

    /**
     * Los refinos del arma puesta que se pagan con zeny, en orden hasta el tope (o el límite que elegiste): con el material de la mochila
     * (los puros, los de la cuenta y los brutos, 5 por 1) mientras alcance para los intentos que se esperan, o con el que vende un NPC
     * (Phracon, Emveretarcon). El primero que espera material que no se compra (Oridecon) corta la cadena: ese y los de después no los
     * apura el zeny. El costo y el material son los que se esperan gastar, con lo que cuesta recuperar cada nivel que baja
     * ([TablaDeRefino.esperado]). v1.337: antes el primer paso no contaba esa recuperación (de +8 a +9, 212.500 z en vez de 5,4 millones) y
     * el material, nunca; y lo que sube el refino, sin su MATQ ([Luchador.conRefinoDelArma]).
     */
    private fun refinosDelArma(yo: Luchador, base: Rendimiento, mochila: List<EnMochila>, datos: DatosDelJuego, limite: (EnMochila) -> Int,
                               rinde: (Luchador) -> Rendimiento?): List<Inversion> {
        val tabla = datos.refino ?: return emptyList()
        val arma = mochila.firstOrNull { it.equipado && it.puesto.toInt() and 2 != 0 } ?: return emptyList()
        val e = datos.objeto(arma.itemId)?.equipo ?: return emptyList()
        if (arma.cantidad != 1 || datos.armaEsReferencia(arma.itemId)) return emptyList()
        if (Luchador.refinoArma(e.nivel) <= 0) return emptyList()
        val hasta = min(tabla.tope, limite(arma))
        val nombre = datos.objeto(arma.itemId)?.nombre ?: "el arma"
        val material = HashMap<Int, Double>()
        fun enMano(m: Int): Double = material.getOrPut(m) {
            val puros = suelta(mochila, m) + (PlanDeRefino.deLaCuenta(m)?.let { suelta(mochila, it) } ?: 0)
            val brutos = tabla.brutos[m]?.let { suelta(mochila, it) } ?: 0
            (puros + brutos / 5).toDouble()
        }
        val out = ArrayList<Inversion>()
        var ref = arma.refino
        var lu = yo
        var r = base
        while (ref < hasta) {
            val p = tabla.siguiente(e, ref)?.let { RefinoServidor.conCostoVisto(arma.itemId, it) } ?: break
            val gasto = tabla.esperado(e, arma.itemId, ref) ?: break
            val necesita = gasto.material
            val tengo = enMano(p.material)
            val precioMaterial = AsesorDeEquipo.dondeComprar(p.material, datos)?.second
            // Lo de un intento y lo que se espera gastar en total.
            val (intento, k) = when {
                tengo >= necesita -> { material[p.material] = tengo - necesita; p.zeny.toDouble() to gasto.zeny }
                precioMaterial != null && precioMaterial > 0 -> p.zeny + precioMaterial.toDouble() * p.porIntento to gasto.zeny + precioMaterial * necesita
                else -> break
            }
            val nuevo = lu.conRefinoDelArma(ref, ref + 1)
            val r2 = rinde(nuevo)
            val g = if (r2 == null || r.expHora <= 0) 0.0 else (r2.expHora / r.expHora - 1).coerceAtLeast(0.0)
            out += Inversion("$nombre +$ref → +${ref + 1}", Tipo.REFINO, max(1L, k.toLong()), if (g.isFinite()) g else 0.0, 0,
                saldoMinimo = (intento * PARTES_POR_INTENTO).toLong(), cadena = "arma", paso = ref)
            if (r2 != null && r2.expHora > 0) { lu = nuevo; r = r2 }
            ref++
        }
        return out
    }

    /** Sin equipo de build: lo mejor de cada ranura entre las [recomendaciones] del asesor que se compran en una tienda. */
    private fun compras(recomendaciones: List<AsesorDeEquipo.Recomendacion>): List<Inversion> =
        recomendaciones.filter { it.tienda != null && it.precio > 0 && it.deltaExpPct > 0 }
            .groupBy { it.objeto.equipo?.donde ?: 0 }.values.mapNotNull { l -> l.maxByOrNull { it.deltaExpPct } }
            .map { rec ->
                Inversion(rec.objeto.nombre, Tipo.COMPRA, (rec.precio - rec.ventaViejo).coerceAtLeast(1).toLong(), rec.deltaExpPct / 100, 0,
                    saldoMinimo = (rec.precio / PARTE_DE_UNA_COMPRA).toLong(), itemId = rec.objeto.id)
            }
}
