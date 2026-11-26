package roidle.nucleo

/** Decisiones conservadoras: los datos de referencia identifican, no autorizan gastos. */
object DirectorDeEquipo {
    // Refino seguro y purificación automáticos. Protocolo comprobado contra el cliente 2.0.0-20261125 (Online.js): la forja
    // de Hollgrehenn (plaza de Prontera 163,193) abre con 2720, se elige la pieza con 2721, el servidor manda la lista
    // (2722) y su ficha (4051: motivo «pode», tasa 10000 = 100 %), se refina con 2723 y el resultado llega en 392. La pieza
    // puesta no entra (motivo «esta-vestida»): se quita antes y se vuelve a poner. Hasta +10: fallar no rompe, puede bajar un nivel.
    const val forjaAutomaticaValidada = true
    /** [cambioDeBuild]: un arma de otro tipo, el que pide la build (por ejemplo, del revólver al rifle). */
    data class Plan(val personaje: String, val firma: String, val objeto: DatosDelJuego.Objeto,
        val indice: Int?, val tienda: Tienda?, val precio: Int, val mejora: Double,
        val reserva: Long, val retorno: Double?, val razon: String, val cambioDeBuild: Boolean = false)
    data class Informe(val plan: Plan?, val notas: List<String>, val refinos: List<PlanDeRefino.Paso> = emptyList(), val purificacion: PlanDeRefino.Purificacion? = null)
    fun reservaReal(zeny: Long, minimo: Long): Long = maxOf(minimo.coerceAtLeast(0), zeny.coerceAtLeast(0) / 4)
    /** Consumibles esenciales pueden usar parte de la reserva de equipo, pero nunca todo el saldo. */
    fun reservaOperativa(zeny: Long): Long = zeny.coerceAtLeast(0) / 10
    fun firma(nombre: String, nivel: Int, clase: String?, build: Build?, mapa: String, mochila: List<EnMochila>): String =
        listOf(nombre, nivel, clase, build?.id, mapa, mochila.filter { it.equipado }.sortedBy { it.indice }
            .joinToString(";") { "${it.indice}:${it.itemId}:${it.puesto}:${it.refino}:${it.cartas.joinToString(",")}" }).joinToString("|")
    fun claseValida(e: DatosDelJuego.Equipo, clase: String?, nivel: Int): Boolean {
        if (clase == null || e.clases.isEmpty() || e.nivelMinimo > nivel) return false
        val equivalente = when (clase) {
            "Bard", "Dancer" -> "BardDancer"
            "Supernovice" -> "SuperNovice"
            "Star_Gladiator" -> "StarGladiator"
            "Soul_Linker" -> "SoulLinker"
            else -> clase
        }
        if (clase !in e.clases && equivalente !in e.clases) return false
        return e.genero.isEmpty() || (clase == "Bard" && e.genero == "M") || (clase == "Dancer" && e.genero == "F")
    }
    private val ranuras = setOf(1,2,4,16,32,34,64,256,512)
    /**
     * [cambioDeBuild]: el arma nueva es del tipo que pide la build. Solo entonces se puede dejar un arma identificada por
     * referencia externa (como los revólveres del Edén): el cálculo usa su ATK de referencia y la vieja queda en la mochila.
     */
    fun reemplazoSeguro(o: DatosDelJuego.Objeto, mochila: List<EnMochila>, datos: DatosDelJuego, indiceNuevo: Int? = null, cambioDeBuild: Boolean = false): Boolean {
        val e = o.equipo ?: return false
        if (e.donde !in ranuras || datos.armaEsReferencia(o.id)) return false
        val puestos = mochila.filter { it.equipado }
        val sale = Proyeccion.quita(puestos,e.donde)
        val nueva = indiceNuevo?.let { i -> mochila.firstOrNull { it.indice == i && it.itemId == o.id && !it.equipado && it.cantidad > 0 && it.cartas.none { c -> c > 0 } } }
        if (indiceNuevo != null && nueva == null) return false
        // Una pieza refinada sí se puede reemplazar por otra mejor: la proyección ya descuenta el refino que se pierde y la
        // vieja se guarda (nunca se vende, por refinada). Antes no se reemplazaba nunca: un Branch +4 frenaba un Ciclón que
        // rinde +22 % EXP/h. Con cartas, no (sus efectos no se modelan); y una copia igual solo si tiene más refino.
        if (sale.any { (nueva != null && nueva.itemId == it.itemId && nueva.refino <= it.refino) || it.cartas.any { c -> c > 0 } || datos.objeto(it.itemId)?.equipo == null ||
                    (datos.armaEsReferencia(it.itemId) && !(cambioDeBuild && e.donde and 2 != 0)) || it.puesto.toInt() != e.donde }) return false
        if (e.donde == 32 && puestos.any { it.puesto and 34L == 34L }) return false
        if (e.donde and 2 != 0 && puestos.any { it.puesto and 2L != 0L && it.puesto.toInt() != e.donde }) return false
        return true
    }
    /** Solo objetos con ranura, clase y efectos básicos modelables. El retorno es proyectado, nunca observado. */
    fun evaluar(nombre: String, yo: Luchador, clase: String?, build: Build?, apoyo: Boolean,
        mapa: String, mochila: List<EnMochila>, datos: DatosDelJuego, cat: Catalogo?,
        zeny: Long, reservaMin: Long, topeHoras: Double, minimoPct: Int, evitar: Set<Int>,
        pocion: Pocion, calibracion: Double, habilidades: List<HabilidadOfensiva>?, spMax: Int,
        aprendidas: List<HabilidadOfensiva>? = null): Informe {
        val notas = ArrayList<String>()
        val reserva = reservaReal(zeny,reservaMin)
        val firma = firma(nombre,yo.nivel,clase,build,mapa,mochila)
        val preferidas = LecturaCombate.armasPreferidas(build,apoyo)
        val tengo = mochila.map { it.itemId }.toSet()
        val puestos = mochila.filter { it.equipado }
        val antes = if (apoyo) null else MotorDeCaza.rendimiento(mapa,yo,datos,cat,evitar,pocion,calibracion,null,habilidades,spMax)
        val meta = build?.equipo.orEmpty().flatMap { it.objetos }.distinct()
        for (id in meta.filter { it !in tengo }.take(12)) {
            val o = datos.objeto(id) ?: continue
            val e = o.equipo ?: continue
            val compra = AsesorDeEquipo.dondeComprar(id,datos)
            val drop = o.dondeCae.filter { !it.legendario && !it.estimado && it.por100 > 0 && (datos.mapas[it.mapa]?.abre ?: Int.MAX_VALUE) <= yo.nivel }.maxByOrNull { it.por100 }
            val fuente = when {
                datos.armaEsReferencia(id) -> "referencia externa, adquisición no confirmada"
                compra != null -> "NPC ${compra.first.nombre}, ${compra.second} z (verificar en tienda)"
                drop != null -> "drop en ${datos.mapas[drop.mapa]?.nombre ?: drop.mapa} (estimación del catálogo)"
                else -> "misión/mercado u otra fuente por verificar"
            }
            notas += "${o.nombre}: Nv ${e.nivelMinimo} · $fuente"
        }
        build?.cartas.orEmpty().filter { it.id !in tengo }.take(5).forEach { c ->
            notas += "Carta ${datos.objeto(c.id)?.nombre ?: "#${c.id}"} · ${c.ranura}: ${c.porque} (no insertar automáticamente)"
        }
        val refinos = PlanDeRefino.evaluar(mochila, datos, zeny, reserva, apoyo)
        val purificacion = PlanDeRefino.purificar(mochila)
        val notasRefino = refinos.take(3).map { it.texto(datos) }.toMutableList()
        if (purificacion != null) notasRefino += purificacion.texto()
        if (notasRefino.isNotEmpty()) notasRefino += if(forjaAutomaticaValidada) "Refino y purificación: solos, hasta +10, con materiales que ya tengas y sin tocar la reserva de zeny; arriba del nivel seguro puede fallar y bajar un nivel (nunca se rompe)." else "Refino/purificación: ejecución bloqueada hasta validar protocolo y restauración en vivo."
        if (nombre.isBlank() || clase == null || mochila.isEmpty() || mapa !in datos.mapas || (!apoyo && antes == null))
            return Informe(null,listOf("Faltan datos de personaje, mochila o mapa") + notasRefino + notas, refinos, purificacion)
        val candidatos = ArrayList<Plan>()
        fun propia(o: DatosDelJuego.Objeto) = mochila.filter { it.itemId == o.id && !it.equipado && it.cantidad > 0 && it.cartas.none { c -> c > 0 } }.maxByOrNull { it.refino }
        var sinFuente = 0; var sinRetorno = 0; var sinMejora = 0; var fueraPresupuesto = 0
        // Si el arma puesta no es del tipo que pide la build (o no hay arma), se buscan también las de ese tipo: así un
        // Pistolero con build de rifle puede pasar del revólver al rifle cuando el cálculo dice que rinde más.
        val haciaLaBuild = !apoyo && preferidas.isNotEmpty() && yo.armaTipo !in preferidas
        fun deLaBuild(e: DatosDelJuego.Equipo) = haciaLaBuild && e.donde and 2 != 0 && e.armaTipo in preferidas
        val opciones = datos.objetos.filter { o ->
            val e = o.equipo ?: return@filter false
            e.grupo in setOf("Weapon","Armor") && (e.atk > 0 || e.def > 0) && claseValida(e,clase,yo.nivel) &&
                reemplazoSeguro(o,mochila,datos,propia(o)?.indice,deLaBuild(e)) && puestos.none { it.itemId == o.id && (propia(o)?.refino ?: -1) <= it.refino } &&
                (e.donde and 2 == 0 || (!apoyo && yo.armaTipo != "Unknown" &&
                    (deLaBuild(e) || e.armaTipo == yo.armaTipo && (preferidas.isEmpty() || e.armaTipo in preferidas))))
        }
        for (o in opciones) {
            val e = o.equipo!!
            val propia = propia(o)
            val cambio = deLaBuild(e) && e.armaTipo != yo.armaTipo
            // No comprar duplicados, ni piezas cuyo precio/fuente solo es una referencia.
            if (propia == null && o.id in tengo) continue
            val compra = if (propia == null) AsesorDeEquipo.dondeComprar(o.id,datos) ?: run { sinFuente++; null } else null
            if (propia == null && compra == null) continue
            val precio = compra?.second ?: 0
            // La reserva (la mayor entre la configurada y el 25 % del saldo) queda siempre; una sola compra hasta el 60 % del
            // saldo (antes el 25 %: con 104 mil no compraba un Ciclón de 35 mil que se paga en 8 h).
            if (compra != null && (precio <= 0 || zeny-precio < reserva || precio > zeny * 6 / 10 ||
                    compra.first.mapa != "prontera" || compra.first.npc.isBlank() || compra.first.x <= 0 || compra.first.y <= 0)) { fueraPresupuesto++; continue }
            // La proyección existente no modela cartas, runas ni todos los scripts.
            val l0 = Proyeccion.conPieza(yo,mochila,o,datos) ?: continue
            val ref = propia?.refino ?: 0
            val l = if (e.donde and 2 != 0) l0.copy(atkRefino = ref * Luchador.refinoArma(e.nivel))
                else l0.copy(defEquipo = l0.defEquipo + (ref * 0.7).toInt())
            if (l.defEquipo < yo.defEquipo) continue
            val defensa = (l.defEquipo-yo.defEquipo).coerceAtLeast(0)
            // Con un arma de otro tipo cambian las habilidades que sirven (Rastrear con rifle, Lluvia de Balas solo con
            // revolver): se prueba con todas las aprendidas y el motor usa solo las que esa arma permite. Después del cambio,
            // la config de combate se recalcula sola con el arma nueva.
            val despues = if (apoyo) null else MotorDeCaza.rendimiento(mapa,l,datos,cat,evitar,pocion,calibracion,null,
                if (cambio) aprendidas ?: habilidades else habilidades,spMax)
            if (!apoyo && (despues == null || antes == null || despues.riesgo.orden > antes.riesgo.orden)) continue
            val exp = if (antes != null && despues != null && antes.expHora > 0) 100*(despues.expHora/antes.expHora-1) else 0.0
            val ahorro = if (antes != null && despues != null) despues.zenyHora-antes.zenyHora else 0.0
            val mejora = maxOf(exp, defensa * 100.0 / (100-yo.defEquipo.coerceIn(0,90)))
            if (mejora < minimoPct || exp < -0.01) { sinMejora++; continue }
            val retorno = if (precio == 0) 0.0 else if (ahorro > 0) precio / ahorro else null
            // Apoyo: no simular abates ficticios. Compra defensiva pequeña; conserva armas/instrumentos.
            if (precio > 0 && (if (apoyo) defensa < 3 || precio > minOf(25_000L,zeny/10) else retorno == null || retorno > topeHoras)) { sinRetorno++; continue }
            val razon = "${o.nombre} · ${if (propia != null) "mochila" else "NPC ${compra?.first?.nombre}, $precio z"} · " +
                (if (apoyo) "+$defensa DEF base" else "+${"%.1f".format(exp)}% EXP/h estimada, +$defensa DEF") +
                (retorno?.takeIf { precio > 0 }?.let { " · retorno ~${"%.1f".format(it)} h" } ?: "") +
                (if (cambio) " · pasa de ${yo.armaTipo} a ${e.armaTipo}, como pide la build" else "") +
                " · conserva lo reemplazado"
            candidatos += Plan(nombre,firma,o,propia?.indice,compra?.first,precio,mejora,reserva,retorno,razon,cambio)
        }
        val mejor = candidatos.sortedWith(compareBy<Plan>({ it.precio != 0 }, { -(it.mejora / (1 + it.precio/10000.0)) }, { it.precio })).firstOrNull()
        return Informe(mejor,listOf(if (mejor != null) mejor.razon else "Sin mejora automática verificable; se mantiene el equipo") + listOf("Equipo: ${opciones.size} candidatos compatibles; sin fuente $sinFuente, fuera de presupuesto/tienda $fueraPresupuesto, mejora insuficiente $sinMejora, retorno insuficiente $sinRetorno; referencias, cartas y piezas protegidas no se sustituyen a ciegas.") + notasRefino + notas, refinos, purificacion)
    }
}
