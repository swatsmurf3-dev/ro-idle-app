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
