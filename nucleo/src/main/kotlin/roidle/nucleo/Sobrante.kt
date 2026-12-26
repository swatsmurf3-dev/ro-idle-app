package roidle.nucleo

/**
 * El equipo de su clase que sobra (v1.185). Con la progresión de equipo, todo lo que su clase (o la siguiente de su build) puede usar
 * se guardaba para ponérselo; pero una armadura, casco, capa, calzado, escudo o accesorio que rinde igual o menos que lo que ya lleva
 * en esa ranura (con refino y runas) y que la build no pide nunca, no se va a poner: llenaba la mochila (Stravline al 65 % con el 1 %
 * vendible). Eso se vende. Se guarda lo que rinde más que lo puesto (aunque todavía no se lo pueda poner), lo de la build, lo que
 * va en una ranura vacía y las armas (las elige el cálculo de EXP por hora, no este valor).
 */
object Sobrante {
    /**
     * ¿Se la puede poner? (v1.187) Con su clase de ahora o con alguna de las que le siguen en su build ([clases]), a cualquier
     * nivel (el nivel lo alcanza). Sin saber sus clases (o un Aprendiz sin build: no se sabe a qué clase va), sin dato de qué
     * clases la usan o si no es equipo: sí (se guarda como antes). Una pieza que ninguna de sus clases usa es peso muerto aunque
     * traiga runas buenas: las runas no se pasan a otra pieza (solo se resortean en la misma) y la app no usa el almacén de la
     * Kafra para dársela a otro personaje. Lo que es solo para clases trascendidas (v1.346) le sirve a la clase normal: se lo pone
     * al renacer ([DirectorDeEquipo.algunaVez]); hasta entonces se guarda, pero no se lo pone.
     */
    fun leSirve(e: DatosDelJuego.Equipo?, clases: Collection<String>): Boolean =
        e == null || clases.isEmpty() || clases.all { it == "Novice" } || e.clases.isEmpty() || clases.any { DirectorDeEquipo.algunaVez(e, it) }

    /** Lo de la última build vista (por identidad: el hash de la build entera es caro): sus piezas y cómo pega. */
    @Volatile private var ultima: Triple<Build, Set<Int>, Pair<Boolean, Boolean>>? = null

    private fun deLaBuild(build: Build, datos: DatosDelJuego): Triple<Build, Set<Int>, Pair<Boolean, Boolean>> =
        ultima?.takeIf { it.first === build } ?: Triple(build, build.equipoCompleto.flatMap { f -> f.piezas.flatMap { it.todas } }.toSet(),
            Runas.perfil(build, datos)).also { ultima = it }

    /**
     * Si [o] (en la mochila, sin poner) sobra: ver la descripción del objeto. [clases]: la de ahora y las que siguen en su build; una
     * pieza puesta que alguna de ellas no puede usar cuenta como ranura vacía (la de Aprendiz deja de servir al cambiar de clase).
     */
    fun es(o: EnMochila, mochila: List<EnMochila>, datos: DatosDelJuego, build: Build?, clases: Collection<String> = emptyList()): Boolean {
        if (o.equipado || o.cantidad != 1) return false
        // Sin el equipo de la build por fases, la armadura la elige el cálculo de EXP y DEF (no este valor): no se vende nada.
        if (build == null || build.equipoCompleto.isEmpty()) return false
        val e = datos.objeto(o.itemId)?.equipo ?: return false
        // Solo las ranuras de siempre (no los visuales: 1024 en adelante), sin armas ni munición.
        if (e.grupo != "Armor" || e.donde == 0 || e.donde and 0x3FF.inv() != 0 || e.donde and 2 != 0) return false
        val (_, piezas, fijo) = deLaBuild(build, datos)
        // Con lo que vale cada runa para él, medido con el motor si ya se midió (v1.223; [PesosDeRunas]).
        val perfil = PerfilDeRunas(fijo.first, fijo.second, PesosDeRunas.de(build.id))
        val puestos = mochila.filter { it.equipado }
        // Con un arma de dos manos el escudo no se compara (la build puede volver a una mano).
        if (e.donde == 32 && puestos.any { it.puesto and 34L == 34L }) return false
        // Con lo que vale cada bono de la pieza para él (v1.225; [EquipoDeBuild.valor]) y con la cuenta de siempre (sus bonos con pesos
        // fijos): vender no tiene vuelta, y lo medido cambia con el mapa y el grupo (el que hoy no recibe los golpes puede cazar solo
        // mañana). Sobra solo si sobra con las dos.
        val medida = { x: EnMochila -> EquipoDeBuild.valorDe(x, datos, perfil) }
        val fija = { x: EnMochila -> EquipoDeBuild.valor(datos.objeto(x.itemId), x.refino) + Runas.valor(x.runas, perfil) }
        val cuentas = if (perfil.pesos == null) listOf(medida) else listOf(medida, fija)
        if (o.itemId in piezas) {
            // Cuántas pide a la vez alguna de sus fases (dos accesorios iguales): con menos copias que eso, la que falta es esta.
            val pide = if (e.donde == 136) build.equipoCompleto.maxOfOrNull { f -> f.piezas.count { it.ranura == RanuraDeBuild.ACCESORIO && o.itemId in it.todas } } ?: 1 else 1
            if (mochila.count { it.indice != o.indice && it.itemId == o.itemId && it.cantidad > 0 } < maxOf(1, pide)) return false
            // La copia con encaje para una carta suelta de su build que no cabe en la puesta, que ya lleva otra (v1.382; la guía la cambia por esta).
            val susCartas = build.equipoCompleto.flatMap { f -> f.cartas.filter { it.ranura.mascara and e.donde != 0 } }.map { it.item }.toSet()
            if (e.huecos > 0 && puestos.any { it.itemId == o.itemId && it.cartasPuestas.size >= e.huecos } &&
                mochila.any { !it.equipado && it.cantidad > 0 && it.itemId in susCartas }) return false
            return cuentas.all { v -> copiaQueSobra(o, e, puestos, v) { Runas.valor(it.runas, perfil) } }
        }
        fun sirveDespues(x: EnMochila) = datos.objeto(x.itemId)?.equipo?.let { eq -> clases.all { c -> DirectorDeEquipo.algunaVez(eq, c) } } ?: false
        // Accesorio: va en cualquiera de las dos; se compara con el que menos rinde (con una libre, se pondría ahí).
        val acc = puestos.filter { it.puesto.toInt() and 136 != 0 }
        val ocupan = puestos.filter { it.puesto.toInt() and e.donde != 0 }
        if (e.donde == 136) {
            if (acc.size < 2 || acc.any { !sirveDespues(it) }) return false
        } else {
            if (ocupan.isEmpty() || ocupan.any { !sirveDespues(it) }) return false
            // Lo puesto ocupa más ranuras que esta pieza (un casco de arriba, medio y abajo): al cambiarlo, esta podría ir en la que
            // queda libre. Se guarda.
            if (ocupan.any { it.puesto.toInt() and e.donde.inv() and 0x3FF != 0 }) return false
        }
        return cuentas.all { v -> v(o) <= (if (e.donde == 136) acc.minOf { v(it) } else ocupan.sumOf { v(it) }) + 0.01 }
    }

    /** Las ranuras de siempre (sin los visuales, de 1024 en adelante). */
    private const val DE_SIEMPRE = 0x3FF

    /**
     * ¿[o] (en la mochila, sin poner) es solo para clases trascendidas y le rendirá más que lo que lleva? (v1.374, Angel, por la Malla
     * Mejorada de un Cazador que será Francotirador: «haz que guarde las piezas para cuando renazca».) El nombre de la clase que se la
     * pondrá («Sniper»), o null si no la guarda por esto. Desde la v1.346 la app ya sabía que no puede ponérsela todavía, pero con su build
     * elegida la vendía, porque la build no la pide.
     *
     * - Le sirve a la última clase de su build ([clases] termina en ella) cuando renazca; las que no renacen no guardan nada.
     * - Tiene que rendir más que lo puesto en su ranura (o no llevar nada ahí), con lo que vale cada bono para él o con la cuenta de siempre:
     *   vender no tiene vuelta. Mientras no esté medido lo que vale cada bono para él ([PesosDeRunas]: recién abierta la app), se guarda, salvo
     *   que lo puesto ya sea de trascendidas y mejor. El arma, solo si es del tipo de las de su build, por lo que pega ([golpe]).
     * - De cada ranura, solo la mejor que tenga (dos accesorios): las demás se venden.
     *
     * Ya renacido también: empieza en el nivel 1 y la Malla Mejorada pide el 75. Hasta entonces la sigue guardando; cuando se la pone (o
     * lleva algo mejor), las demás vuelven a las reglas de siempre.
     */
    fun paraRenacer(o: EnMochila, mochila: List<EnMochila>, datos: DatosDelJuego, build: Build?, clases: Collection<String>): String? {
        if (o.equipado || o.cantidad <= 0 || build == null || build.equipoCompleto.isEmpty()) return null
        val e = datos.objeto(o.itemId)?.equipo ?: return null
        val final = clases.lastOrNull() ?: return null
        if (!sirveAlRenacer(e, final)) return null
        val clase = Trascendidas.de(final) ?: return null
        val (magia, distancia) = deLaBuild(build, datos).third
        val puestos = mochila.filter { it.equipado }
        val ocupan = puestos.filter { it.puesto.toInt() and e.donde != 0 }
        val caben = if (e.donde == 136) 2 else 1
        val rivales = mochila.filter { x -> !x.equipado && x.cantidad > 0 && x.indice != o.indice && datos.objeto(x.itemId)?.equipo?.let { it.donde == e.donde && sirveAlRenacer(it, final) } == true }
        val cuentas: List<(EnMochila) -> Double>
        var sinMedir = false
        if (e.donde and 2 != 0) {
            val tipos = build.equipoCompleto.flatMap { f -> f.piezas.filter { it.ranura == RanuraDeBuild.ARMA }.flatMap { it.todas } }
                .mapNotNull { datos.objeto(it)?.equipo?.armaTipo }.toSet()
            if (e.armaTipo !in tipos) return null
            cuentas = listOf { x -> golpe(x, datos, magia, distancia) }
        } else {
            val perfil = PerfilDeRunas(magia, distancia, PesosDeRunas.de(build.id))
            val fija = { x: EnMochila -> EquipoDeBuild.valor(datos.objeto(x.itemId), x.refino) + Runas.valor(x.runas, magia, distancia) }
            sinMedir = perfil.pesos == null && ocupan.none { x -> datos.objeto(x.itemId)?.equipo?.soloTrascendidas == true }
            cuentas = if (perfil.pesos == null) listOf(fija) else listOf({ x -> EquipoDeBuild.valorDe(x, datos, perfil) }, fija)
        }
        val guarda = cuentas.any { v ->
            val suyo = v(o)
            // Lo que tiene que pasar: lo puesto en esa ranura (de los accesorios, el que menos rinde; con una libre, nada).
            val puesto = when {
                e.donde and 2 != 0 -> ocupan.filter { it.puesto.toInt() and 2 != 0 }.maxOfOrNull(v) ?: 0.0
                caben == 2 -> if (ocupan.size < 2) 0.0 else ocupan.minOf(v)
                else -> ocupan.sumOf(v)
            }
            (sinMedir || suyo > puesto + 0.01) && rivales.count { x -> v(x) > suyo + 1e-9 || (Math.abs(v(x) - suyo) <= 1e-9 && x.indice < o.indice) } < caben
        }
        return clase.takeIf { guarda }
    }

    private fun sirveAlRenacer(e: DatosDelJuego.Equipo, clase: String): Boolean =
        e.soloTrascendidas && e.donde != 0 && e.donde and DE_SIEMPRE.inv() == 0 && DirectorDeEquipo.algunaVez(e, clase)

    /**
     * Lo que pega un arma, para comparar dos del mismo estilo sin salir a cazar ([paraRenacer]): con magia, su % de MATQ y su INT (un punto
     * sube el MATQ cerca de un 1,5 % con 100 de INT); si no, su ATQ con el refino y sus bonos. Con sus runas y sus ranuras.
     */
    private fun golpe(o: EnMochila, datos: DatosDelJuego, magia: Boolean, distancia: Boolean): Double {
        val x = datos.objeto(o.itemId) ?: return 0.0
        val e = x.equipo ?: return 0.0
        val b = x.bonusDe(o.refino, null)
        return Runas.valor(o.runas, magia, distancia) + e.huecos * 0.5 + if (magia) (b["matk%"] ?: 0) + (b["int"] ?: 0) * 1.5
            else e.atk + o.refino * Luchador.refinoArma(e.nivel).toDouble() + EquipoDeBuild.valorDeBonos(b)
    }

    /**
     * Una copia de una pieza de la build que ya lleva puesta (v1.200): sobra si rinde igual o menos que la puesta y sus runas no son
     * mejores (con runas iguales o peores, cualquier refino que se le diera se le puede dar a la puesta, que ya va adelante). Antes se
     * guardaban todas: pesaban y, con runas iguales, la forja no sabía cuál subir y no refinaba la puesta. Accesorio: solo con las dos
     * ranuras ocupadas y si no rinde más que el peor de los dos (si no, va en esa). Con cartas o refino nunca se vende (lo dice la regla).
     */
    private fun copiaQueSobra(o: EnMochila, e: DatosDelJuego.Equipo, puestos: List<EnMochila>, v: (EnMochila) -> Double, runas: (EnMochila) -> Double): Boolean {
        if (o.cartas.any { it > 0 } || o.refino > 0) return false
        val iguales = puestos.filter { it.itemId == o.itemId }
        if (iguales.isEmpty()) return false
        if (e.donde == 136) {
            val acc = puestos.filter { it.puesto.toInt() and 136 != 0 }
            if (acc.size < 2 || v(o) > acc.minOf { v(it) } + 0.01) return false
        }
        return iguales.any { p -> v(o) <= v(p) + 0.01 && runas(o) <= runas(p) + 0.01 }
    }
}
