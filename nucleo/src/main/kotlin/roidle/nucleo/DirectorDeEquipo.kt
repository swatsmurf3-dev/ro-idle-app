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
        val reserva: Long, val retorno: Double?, val razon: String, val cambioDeBuild: Boolean = false,
        /** Del equipo de la build: otras piezas de la misma tienda en el mismo viaje, y la ranura exacta (accesorios). */
        val lote: List<Compra> = emptyList(), val ponerEn: Int = 0, val deLaBuild: Boolean = false,
        /** La firma sin el mapa: un plan de ponerse algo de la mochila sigue valiendo aunque cambie de mapa. */
        val firmaSinMapa: String = "") {
        val total: Int get() = precio + lote.sumOf { it.precio }
    }
    /** Una pieza más de un viaje a la tienda: [ponerEn] 0 = su lugar de siempre. */
    data class Compra(val objeto: DatosDelJuego.Objeto, val precio: Int, val ponerEn: Int)
    data class Informe(val plan: Plan?, val notas: List<String>, val refinos: List<PlanDeRefino.Paso> = emptyList(), val purificacion: PlanDeRefino.Purificacion? = null,
        /** El equipo de la build, ranura por ranura (null si su build no lo trae). */
        val build: EquipoDeBuild.Revision? = null)

    /**
     * Lo que hace el equipo de la build: primero ponerse lo que ya está en la mochila (gratis); si no, comprar en una tienda
     * de la plaza de Prontera lo que falta (las ranuras vacías primero y lo más barato antes), todo lo que quepa en un viaje
     * sin bajar de la reserva ni gastar más del 60 % del saldo.
     */
    /** La clave de una pieza para no repetir un intento: el objeto, y en accesorios también la ranura (dos iguales son dos piezas). */
    fun claveDeIntento(objeto: Int, ponerEn: Int): String = if (ponerEn == 8 || ponerEn == 128) "$objeto:$ponerEn" else "$objeto"

    /** [intentadas]: piezas ([claveDeIntento]) ya intentadas en las últimas 24 h: se pasa a la siguiente (antes una que el
     * servidor no dejaba poner frenaba todo el equipo de ese personaje). */
    /**
     * [conMochila] false: solo compras. Lo de la mochila lo pone [DeLaMochila] en el momento, con sus propios reintentos; si el
     * plan del autopiloto era esa pieza y el servidor no la dejaba poner, el plan se quedaba en ella y ese personaje no compraba
     * nada ni cambiaba de arma (lo que esté en la mochila no pasa por [progresarEquipo] desde la v1.167).
     */
    fun planDeLaBuild(nombre: String, firma: String, r: EquipoDeBuild.Revision, zeny: Long, reserva: Long, datos: DatosDelJuego,
                      intentadas: Set<String> = emptySet(), conMochila: Boolean = true): Plan? {
        fun intentada(l: EquipoDeBuild.Linea) = claveDeIntento(l.objeto, l.ponerEn) in intentadas
        if (conMochila) r.lineas.firstOrNull { it.estado == EquipoDeBuild.Estado.EN_MOCHILA && it.indice != null && !intentada(it) }?.let { l ->
            val o = datos.objeto(l.objeto) ?: return@let
            return Plan(nombre, firma, o, l.indice, null, 0, 0.0, reserva, null,
                if (l.fueraDeBuild) "${o.nombre} (${l.ranura.nombre.lowercase()}) · rinde más que lo puesto (no es de la build ${r.build.nombre}) · la tienes en la mochila"
                else "${o.nombre} (${l.ranura.nombre.lowercase()}) · de la build ${r.build.nombre}, fase ${r.fase.nombre} · la tienes en la mochila",
                ponerEn = l.ponerEn, deLaBuild = true)
        }
        val compras = r.lineas.filter { it.estado == EquipoDeBuild.Estado.COMPRAR && it.tienda != null && it.precio > 0 && !intentada(it) }
        if (compras.isEmpty()) return null
        val tope = minOf(zeny * 6 / 10, zeny - reserva)
        // La tienda con más piezas de la build (casi siempre el Maestro de las Armaduras de la plaza).
        val tienda = compras.groupBy { it.tienda!!.id }.maxByOrNull { it.value.size }!!.value.first().tienda!!
        val lote = ArrayList<EquipoDeBuild.Linea>()
        var total = 0L
        for (l in compras.filter { it.tienda!!.id == tienda.id }.sortedWith(compareBy({ !it.vacia }, { it.precio }))) {
            // Dos iguales en ranuras distintas (dos Cinturones) van juntos; la misma pieza dos veces, no.
            if (lote.any { it.objeto == l.objeto && it.ponerEn == l.ponerEn } || total + l.precio > tope) continue
            lote += l; total += l.precio
        }
        if (lote.isEmpty()) return null
        val piezas = lote.mapNotNull { l -> datos.objeto(l.objeto)?.let { Compra(it, l.precio, l.ponerEn) } }
        if (piezas.size != lote.size) return null
        val primera = piezas.first()
        return Plan(nombre, firma, primera.objeto, null, tienda, primera.precio, 0.0, reserva, null,
            "build ${r.build.nombre}, fase ${r.fase.nombre}: " + piezas.joinToString(", ") { "${it.objeto.nombre} (${"%,d".format(it.precio)} z)" } +
                " en ${tienda.nombre} · ${"%,d".format(total)} z en total, sin tocar la reserva",
            lote = piezas.drop(1), ponerEn = primera.ponerEn, deLaBuild = true)
    }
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
    /** Del Eden por su nombre («Espada III del Grupo Edén», «Eden Revlover I», «Guitarra I do Grupo Éden»). */
    fun esDelEden(o: DatosDelJuego.Objeto?): Boolean = o != null && "eden" in sinAcentos(o.nombre).lowercase()
    /**
     * [cambioDeBuild]: el arma nueva es del tipo que pide la build. Solo entonces se puede dejar un arma identificada por
     * referencia externa (como los revólveres del Edén): el cálculo usa su ATK de referencia y la vieja queda en la mochila.
     */
    fun reemplazoSeguro(o: DatosDelJuego.Objeto, mochila: List<EnMochila>, datos: DatosDelJuego, indiceNuevo: Int? = null, cambioDeBuild: Boolean = false): Boolean {
        val e = o.equipo ?: return false
        // Un arma de referencia (no está en la wiki del servidor) no se compra a ciegas; la que ya está en la mochila (la del Eden
        // que dio un curso) sí se puede poner, si el cálculo dice que rinde más.
        if (e.donde !in ranuras || (datos.armaEsReferencia(o.id) && indiceNuevo == null)) return false
        val puestos = mochila.filter { it.equipado }
        val sale = Proyeccion.quita(puestos,e.donde)
        val nueva = indiceNuevo?.let { i -> mochila.firstOrNull { it.indice == i && it.itemId == o.id && !it.equipado && it.cantidad > 0 && it.cartas.none { c -> c > 0 } } }
        if (indiceNuevo != null && nueva == null) return false
        // Una pieza refinada sí se puede reemplazar por otra mejor: la proyección ya descuenta el refino que se pierde y la
        // vieja se guarda (nunca se vende, por refinada). Antes no se reemplazaba nunca: un Branch +4 frenaba un Ciclón que
        // rinde +22 % EXP/h. Con cartas, no (sus efectos no se modelan); y una copia igual solo si tiene más refino.
        // El arma del tipo que pide la build puede pasar de dos manos a una (arco → instrumento) o al revés: lo que sale (el
        // arma, o el escudo si la nueva es de dos manos) queda en la mochila. Antes se exigía la misma ranura exacta y el
        // bardo nunca dejaba el arco: sin instrumento no sale ninguna canción.
        val cambioDeManos = cambioDeBuild && e.donde and 2 != 0
        // Un arma de referencia puesta solo se deja por el tipo que pide la build; la del Eden (de inicio), también por otra de su
        // mismo tipo que rinda más (la del curso siguiente o una de la tienda).
        // Solo por una de la mochila (la del curso siguiente): el ATK de referencia de algunas del Eden no es fiable (el Revlover I
        // figura con 4) y cualquiera de la tienda parecía mejor.
        fun eden(o: EnMochila) = indiceNuevo != null && datos.objeto(o.itemId).let { v -> esDelEden(v) && v?.equipo?.armaTipo == e.armaTipo }
        if (sale.any { (nueva != null && nueva.itemId == it.itemId && nueva.refino <= it.refino) || it.cartas.any { c -> c > 0 } || datos.objeto(it.itemId)?.equipo == null ||
                    (datos.armaEsReferencia(it.itemId) && !cambioDeManos && !eden(it)) || (it.puesto.toInt() != e.donde && !(cambioDeManos && it.puesto and 34L != 0L)) }) return false
        if (e.donde == 32 && puestos.any { it.puesto and 34L == 34L }) return false
        if (!cambioDeManos && e.donde and 2 != 0 && puestos.any { it.puesto and 2L != 0L && it.puesto.toInt() != e.donde }) return false
        return true
    }
    /**
     * El arma que pide la fase de la build cuando la puesta es de otro tipo y la clase ya puede usarla, para el bardo y la
     * odalisca: cantan y bailan solo con instrumento o látigo (con el arco no sale ninguna canción). No pasa por el cálculo de
     * EXP (el apoyo no simula abates): sin esa arma la build no hace su papel. Primero la de la mochila; si no, la de la plaza.
     */
    fun armaDeLaFase(nombre: String, firma: String, r: EquipoDeBuild.Revision, yo: Luchador, clase: String?, mochila: List<EnMochila>,
                     datos: DatosDelJuego, zeny: Long, reserva: Long, intentadas: Set<String> = emptySet()): Plan? {
        val pieza = r.fase.piezas.firstOrNull { it.ranura == RanuraDeBuild.ARMA } ?: return null
        val tipos = pieza.todas.mapNotNull { datos.objeto(it)?.equipo?.armaTipo }.toSet()
        if (tipos.none { it == "Musical" || it == "Whip" } || yo.armaTipo in tipos) return null
        for (id in pieza.todas) {
            if (claveDeIntento(id, 0) in intentadas) continue
            val o = datos.objeto(id) ?: continue
            val e = o.equipo ?: continue
            if (e.armaTipo !in tipos || !claseValida(e, clase, yo.nivel)) continue
            val propia = mochila.filter { it.itemId == id && !it.equipado && it.cantidad > 0 }.maxByOrNull { it.refino }
            if (!reemplazoSeguro(o, mochila, datos, propia?.indice, cambioDeBuild = true)) continue
            val porque = "de la build ${r.build.nombre}, fase ${r.fase.nombre}: con ${yo.armaTipo} no salen sus canciones"
            if (propia != null) return Plan(nombre, firma, o, propia.indice, null, 0, 0.0, reserva, null,
                "${o.nombre} · $porque · la tienes en la mochila", cambioDeBuild = true, deLaBuild = true)
            val (t, precio) = AsesorDeEquipo.dondeComprar(id, datos) ?: continue
            if (precio <= 0 || zeny - precio < reserva || precio > zeny * 6 / 10 || t.mapa != "prontera" || t.npc.isBlank() || t.x <= 0 || t.y <= 0) continue
            return Plan(nombre, firma, o, null, t, precio, 0.0, reserva, null,
                "${o.nombre} (${"%,d".format(precio)} z en ${t.nombre}) · $porque", cambioDeBuild = true, deLaBuild = true)
        }
        return null
    }

    /** Solo objetos con ranura, clase y efectos básicos modelables. El retorno es proyectado, nunca observado. */
    fun evaluar(nombre: String, yo: Luchador, clase: String?, build: Build?, apoyo: Boolean,
        mapa: String, mochila: List<EnMochila>, datos: DatosDelJuego, cat: Catalogo?,
        zeny: Long, reservaMin: Long, topeHoras: Double, minimoPct: Int, evitar: Set<Int>,
        pocion: Pocion, calibracion: Double, habilidades: List<HabilidadOfensiva>?, spMax: Int,
        aprendidas: List<HabilidadOfensiva>? = null, intentadas: Set<String> = emptySet(),
        /** false = ahora no hay viajes a la forja (misiones o el pase cazando): no se cuenta con refinar para superar al Eden. */
        refinoAhora: Boolean = true): Informe {
        val notas = ArrayList<String>()
        val reserva = reservaReal(zeny,reservaMin)
        val firma = firma(nombre,yo.nivel,clase,build,mapa,mochila)
        val firmaSinMapa = firma(nombre,yo.nivel,clase,build,"",mochila)
        fun conFirma(p: Plan?) = p?.copy(firmaSinMapa = firmaSinMapa)
        // El equipo de la build, ranura por ranura (cascos, armadura, escudo, capa, calzado y accesorios). Con él, lo genérico
        // solo decide el arma (antes elegía armaduras por defensa y nunca accesorios: no sabía de bonos como DES +2).
        val revision = EquipoDeBuild.revisar(build, yo.nivel, clase, mochila, datos, zeny, reserva, refinoAhora)
        val planBuild = revision?.let { planDeLaBuild(nombre, firma, it, zeny, reserva, datos, intentadas, conMochila = false) }
        val planArma = revision?.let { armaDeLaFase(nombre, firma, it, yo, clase, mochila, datos, zeny, reserva, intentadas) }
        revision?.let { notas += it.titulo() }
        val preferidas = LecturaCombate.armasPreferidas(build,apoyo)
        val tengo = mochila.map { it.itemId }.toSet()
        val puestos = mochila.filter { it.equipado }
        val antes = if (apoyo) null else MotorDeCaza.rendimiento(mapa,yo,datos,cat,evitar,pocion,calibracion,null,habilidades,spMax)
        val meta = if (revision != null) emptyList() else build?.equipo.orEmpty().flatMap { it.objetos }.distinct()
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
        if (revision == null) build?.cartas.orEmpty().filter { it.id !in tengo }.take(5).forEach { c ->
            notas += "Carta ${datos.objeto(c.id)?.nombre ?: "#${c.id}"} · ${c.ranura}: ${c.porque} (no insertar automáticamente)"
        }
        val refinos = PlanDeRefino.evaluar(mochila, datos, zeny, reserva, apoyo)
        val purificacion = PlanDeRefino.purificar(mochila)
        val notasRefino = refinos.take(3).map { it.texto(datos) }.toMutableList()
        if (purificacion != null) notasRefino += purificacion.texto()
        if (notasRefino.isNotEmpty()) notasRefino += if(forjaAutomaticaValidada) "Refino y purificación: solos, hasta +10, con materiales que ya tengas y sin tocar la reserva de zeny; arriba del nivel seguro puede fallar y bajar un nivel (nunca se rompe)." else "Refino/purificación: ejecución bloqueada hasta validar protocolo y restauración en vivo."
        if (nombre.isBlank() || clase == null || mochila.isEmpty() || mapa !in datos.mapas || (!apoyo && antes == null))
            return Informe(conFirma((planArma ?: planBuild)?.takeIf { clase != null && mochila.isNotEmpty() }),listOf("Faltan datos de personaje, mochila o mapa") + notasRefino + notas, refinos, purificacion, revision)
        val candidatos = ArrayList<Plan>()
        fun propia(o: DatosDelJuego.Objeto) = mochila.filter { it.itemId == o.id && !it.equipado && it.cantidad > 0 && it.cartas.none { c -> c > 0 } }.maxByOrNull { it.refino }
        var sinFuente = 0; var sinRetorno = 0; var sinMejora = 0; var fueraPresupuesto = 0
        // Si el arma puesta no es del tipo que pide la build (o no hay arma), se buscan también las de ese tipo: así un
        // Pistolero con build de rifle puede pasar del revólver al rifle cuando el cálculo dice que rinde más.
        val haciaLaBuild = !apoyo && preferidas.isNotEmpty() && yo.armaTipo !in preferidas
        fun deLaBuild(e: DatosDelJuego.Equipo) = haciaLaBuild && e.donde and 2 != 0 && e.armaTipo in preferidas
        // Las armas de referencia que ya tiene en la mochila (las del Eden que dan los cursos) también se prueban: se ponen si el
        // cálculo dice que rinden más (comprarlas no se puede).
        val referenciasPropias = mochila.filter { !it.equipado && it.cantidad > 0 && datos.armaEsReferencia(it.itemId) }
            .mapNotNull { datos.objeto(it.itemId) }.distinctBy { it.id }
        val opciones = (datos.objetos + referenciasPropias).filter { o ->
            val e = o.equipo ?: return@filter false
            e.grupo in setOf("Weapon","Armor") && (e.atk > 0 || e.def > 0) && claseValida(e,clase,yo.nivel) && (revision == null || e.donde and 2 != 0) &&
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
        val generico = candidatos.sortedWith(compareBy<Plan>({ it.precio != 0 }, { -(it.mejora / (1 + it.precio/10000.0)) }, { it.precio })).firstOrNull()
        // Primero lo gratis (ponerse lo de la mochila: la build antes que el arma); después, las piezas baratas de la build (hasta
        // el 15 % del saldo en el viaje) antes que un arma; si no, el arma que más rinde y luego lo demás de la build.
        // El arma que necesita la build para su papel (instrumento del bardo) va antes que todo lo demás.
        val mejor = planArma?.takeIf { it.indice != null } ?: planBuild?.takeIf { it.indice != null } ?: generico?.takeIf { it.precio == 0 }
            ?: planArma ?: planBuild?.takeIf { it.total <= zeny * 15 / 100 } ?: generico ?: planBuild
        return Informe(conFirma(mejor),listOf(if (mejor != null) mejor.razon else "Sin mejora automática verificable; se mantiene el equipo") + listOf("Equipo: ${opciones.size} candidatos compatibles; sin fuente $sinFuente, fuera de presupuesto/tienda $fueraPresupuesto, mejora insuficiente $sinMejora, retorno insuficiente $sinRetorno; referencias, cartas y piezas protegidas no se sustituyen a ciegas.") + notasRefino + notas, refinos, purificacion, revision)
    }
}
