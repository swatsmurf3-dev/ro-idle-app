package roidle.nucleo

/**
 * Lo que el piloto de misiones toma solo (v1.275; desde la v1.276, todo lo que puede hacer). Antes solo los cursos del Eden ([PlanDeEden]) y la
 * prueba de clase; en la v1.275, el Prólogo, la Historia, los contratos nuevos y una misión de habilidad, y la Jornada, los contratos ya
 * entregados y las demás misiones de habilidad seguían de a una con «Hacer». Como el juego (wiki «Missões»: cada tipo tiene sus vagas):
 * - **El Prólogo y la Historia** (comparten la vaga de la Historia: un paso a la vez), salvo que tus misiones estén en el estilo «Só itens»:
 *   así lo elegiste y no se cambia (lo que pones tú con «Hacer la Historia» sí lo cambia, como antes).
 * - **Los contratos del Tablón que nunca entregaste**, hasta llenar sus vagas (3, o 1 en los rangos de un contrato a la vez): los que el piloto
 *   puede hacer (su mapa abre para su nivel; lo que piden entregar ya lo tiene, está en el almacén, lo vende una tienda o cae en un mapa
 *   abierto), primero los que se entregan ya (un encargo, o con lo que piden en la mochila) y los del mapa donde caza. También los que ya
 *   están en curso (los aceptaste en el juego o los tomó «Subir con el Tablón»). Nunca uno que abandonaste (el juego tampoco lo retoma solo).
 * - **Las misiones de habilidad de su clase** que puede hacer (no ocupan vaga; v1.275: de a una).
 * - **Las páginas del Álbum de Memorias** que ya aceptó ([MisionesSolas] las acepta y las entrega): el piloto caza lo que piden.
 * - **De relleno** (v1.276, [PilotoDeMisiones.relleno]): el piloto lo hace solo cuando lo de arriba no tiene nada que hacer y el pase, las
 *   cartas o el farmeo del equipo no cazan. **La Jornada de Midgard**, un mapa a la vez ([jornada]) y, sin Jornada que hacer, **los contratos
 *   que ya entregaste** y el juego deja aceptar de nuevo («Aceptar de nuevo»), hasta llenar las vagas ([repetidos]). En los mapas que se cazan
 *   sin riesgo.
 *
 * Nunca lo que quitaste tú de la cola ([PilotoDeMisiones.quitadasPorTi]). Lo que toma va detrás de lo que elegiste. La Taekwon (solo su clase),
 * las de arma (se empiezan con un NPC) y los eventos (los recoge la app) no; las pruebas de clase las hace el cambio de clase ([PlanDeClase]).
 */
object PlanDeMisiones {
    /**
     * Lo de quien toma las misiones: [nivel] (el suyo o, con el grupo, el de menor nivel: el mapa tiene que abrirles a todos), el [catalogo] de
     * caza, las [tiendas] de NPC, cuántos de cada objeto tiene en la mochila ([enMochila], sin lo puesto) y en el almacén ([enArmazem]; null =
     * no se sabe o no va) y el mapa donde caza ([mapaActual]). Para lo de relleno (v1.276): si un mapa se caza sin riesgo ([seguro]; null = por
     * nivel: el nivel medio del mapa no pasa el suyo) y cuáles son MVP ([esMvp]: el bot no los ataca).
     */
    class Quien(
        val nivel: Int,
        val catalogo: Catalogo?,
        val tiendas: List<Tienda> = emptyList(),
        val enMochila: ((Int) -> Int)? = null,
        val enArmazem: ((Int) -> Int)? = null,
        val mapaActual: String? = null,
        val seguro: ((String) -> Boolean)? = null,
        val esMvp: ((Int) -> Boolean)? = null,
    )

    /**
     * Lo que entra a la cola: el id y en palabras, para el registro («el contrato «Cazar 30× Zangão»»); si es de [relleno] y, de la Jornada,
     * el nombre de su [mapa] (el registro lo dice una vez por mapa).
     */
    data class Toma(val id: String, val texto: String, val relleno: Boolean = false, val mapa: String? = null)

    /** Las vagas del tablero si el servidor no las dice: 3 contratos a la vez (wiki «Missões»). */
    private const val VAGAS_DEL_TABLERO = 3

    /**
     * Lo que el piloto toma ahora, en orden: el Prólogo, la Historia, los contratos del Tablón, las misiones de habilidad, las páginas del
     * Álbum y, de relleno, la Jornada o los contratos que se repiten.
     */
    fun tomar(lista: ListaDeMisiones?, historia: Historia?, piloto: PilotoDeMisiones, quien: Quien, ahora: Long = System.currentTimeMillis()): List<Toma> {
        val cola = piloto.cola.toList()
        fun libre(id: String) = id !in cola && id !in piloto.quitadasPorTi
        val r = ArrayList<Toma>()
        // «Só itens» (la Historia parada por el estilo): ni el Prólogo ni la Historia.
        val soloItens = historia?.pausada == true
        if (!soloItens && lista != null && cola.none { it in ListaDeMisiones.PROLOGO })
            prologo(lista)?.takeIf { libre(it.id) && factible(it, quien) }?.let { r += Toma(it.id, "el Prólogo: «${it.nombre}»") }
        val paso = historia?.actual
        if (historia != null && !historia.terminada && !historia.pausada && paso != null && libre(PilotoDeMisiones.HISTORIA))
            r += Toma(PilotoDeMisiones.HISTORIA, "la Historia: «${paso.titulo}»")
        if (lista != null) {
            val contratos = contratos(lista, piloto, quien)
            r += contratos
            r += habilidades(lista, piloto, quien)
            r += album(lista, piloto, quien)
            val jornada = jornada(lista, piloto, quien, ahora)
            r += jornada
            // Los contratos se repiten cuando la Jornada no tiene nada que hacer (si no, el piloto no salía nunca del Tablón).
            val conJornada = jornada.isNotEmpty() || cola.any { id -> id in piloto.relleno && lista.misiones.any { it.id == id && it.origen == "jornada" } }
            if (!conJornada) r += repetidos(lista, piloto, quien, ahora, contratos.count { t -> lista.misiones.any { it.id == t.id && !it.aceptada } })
        }
        return r
    }

    /**
     * Lo que tomó solo y ya no puede hacer (los ids a quitar de la cola): la Historia si pasaste al estilo «Só itens» (si no, el piloto la
     * pasaba a «Aventura completa»), y lo que todavía no aceptó y ya no se acepta (otro contrato llenó la vaga, «uno a la vez», un rechazo, lo
     * abandonaste) o, con [quien] (v1.288), ya no se puede hacer con su nivel de ahora ([factible]: con el grupo, el de menor nivel; lo tomó
     * mientras ese no contaba porque lo jugabas a mano). Lo aceptado sigue hasta entregarlo; lo ya entregado lo saca el piloto.
     */
    fun soltar(lista: ListaDeMisiones?, historia: Historia?, piloto: PilotoDeMisiones, quien: Quien? = null): List<String> {
        val r = ArrayList<String>()
        for (id in piloto.cola.toList()) {
            if (id !in piloto.solas) continue
            if (id == PilotoDeMisiones.HISTORIA) { if (historia?.pausada == true) r += id; continue }
            // Si falta de la lista (entregada, o la lista llega por partes), lo resuelve el piloto.
            val m = lista?.misiones?.firstOrNull { it.id == id } ?: continue
            if (m.aceptada || m.lista) continue
            // La Jornada no se acepta (v1.275): sale cuando se completa (el piloto) o si se bloquea.
            if (m.origen == "jornada") { if (m.estado == "bloqueada") r += id; continue }
            val noPuede = quien != null && !factible(m, quien, enOtroMapa = true)
            // Un contrato que se repite (v1.276): mientras el juego lo deje aceptar de nuevo y haya vaga.
            if (id in piloto.relleno) { if (!m.sePuedeAceptar || m.abandonada || lista.sinVagaPara(m) || noPuede) r += id; continue }
            // Ya entregado (v1.275): lo saca el piloto, que sabe que lo entregó; aquí diría «ya no se puede aceptar».
            if (m.entregada || m.estado == "recarga") continue
            if (!m.sePuedeAceptar || m.abandonada || lista.sinVagaPara(m) || noPuede) r += id
        }
        return r
    }

    /** El paso del Prólogo de ahora (en su orden): el aceptado o listo; si no, el primero que se puede aceptar y tiene vaga. */
    private fun prologo(lista: ListaDeMisiones): Mision? {
        val pasos = ListaDeMisiones.PROLOGO.mapNotNull { id -> lista.misiones.firstOrNull { it.id == id } }
        return pasos.firstOrNull { it.aceptada || it.lista }
            ?: pasos.firstOrNull { it.sePuedeAceptar && !lista.sinVagaPara(it) }
    }

    /** Las vagas libres del Tablón: las que el servidor dice libres menos lo que el piloto ya va a aceptar (en la cola, sin aceptar). */
    private fun vagasLibres(lista: ListaDeMisiones, cola: List<String>): Int {
        val tablero = lista.misiones.filter { it.origen == "tablero" }
        val (usadas, max) = lista.vagas["quadro"] ?: (tablero.count { it.aceptada } to VAGAS_DEL_TABLERO)
        return max - usadas - tablero.count { !it.aceptada && !it.lista && it.id in cola }
    }

    /**
     * Los contratos del tablero: los que ya están en curso y, en las vagas libres, los que nunca entregaste y se pueden hacer (los más rápidos
     * primero); no los abandonados. Los ya entregados se repiten de relleno ([repetidos]).
     */
    private fun contratos(lista: ListaDeMisiones, piloto: PilotoDeMisiones, quien: Quien): List<Toma> {
        val cola = piloto.cola.toList()
        val tablero = lista.misiones.filter { it.origen == "tablero" }
        val r = ArrayList<Toma>()
        // En curso: el piloto los caza y los entrega. Los listos los recibe [MisionesSolas].
        for (m in tablero) if (m.aceptada && !m.lista && m.id !in cola && m.id !in piloto.quitadasPorTi && factible(m, quien))
            r += Toma(m.id, "el contrato en curso «${m.nombre}»")
        var libres = vagasLibres(lista, cola)
        if (libres <= 0) return r
        val candidatos = tablero.withIndex().filter { (_, m) ->
            !m.aceptada && !m.lista && m.sePuedeAceptar && !m.abandonada && !m.entregada && m.id !in cola && m.id !in piloto.quitadasPorTi &&
                !lista.sinVagaPara(m) && factible(m, quien)
        }
        for ((_, m) in candidatos.sortedWith(compareBy({ prioridad(it.value, quien) }, { it.index }))) {
            if (libres <= 0) break
            r += Toma(m.id, "el contrato «${m.nombre}»")
            libres--
        }
        return r
    }

    /**
     * Un contrato del Tablón que nunca entregaste y que el piloto va a tomar (v1.276): se puede aceptar ya o solo le falta una vaga. Mientras
     * quede alguno, los entregados no se repiten.
     */
    fun contratoNuevo(m: Mision, lista: ListaDeMisiones, quien: Quien): Boolean =
        m.origen == "tablero" && !m.aceptada && !m.lista && !m.abandonada && !m.entregada && (m.sePuedeAceptar || m.esperaVaga(lista)) &&
            factible(m, quien)

    /**
     * Los contratos que ya entregaste y el juego deja aceptar de nuevo (v1.276, de relleno: «Aceptar de nuevo»): los de cazar (los de entregar
     * objetos no, que gastarían lo tuyo, ni los encargos, que se repetirían sin parar), que el piloto puede hacer y en un mapa sin riesgo,
     * hasta llenar las vagas; primero los que se entregan ya y los del mapa donde caza. Solo sin contratos nuevos por tomar ([contratoNuevo]):
     * esos van primero. Antes (v1.275) no se repetía ninguno y había que ponerlos de a uno con «Hacer».
     */
    private fun repetidos(lista: ListaDeMisiones, piloto: PilotoDeMisiones, quien: Quien, ahora: Long, yaTomados: Int): List<Toma> {
        if (quien.nivel <= 0) return emptyList()
        val cola = piloto.cola.toList()
        val tablero = lista.misiones.filter { it.origen == "tablero" }
        if (tablero.any { it.id !in piloto.quitadasPorTi && contratoNuevo(it, lista, quien) }) return emptyList()
        var libres = vagasLibres(lista, cola) - yaTomados
        if (libres <= 0) return emptyList()
        val candidatos = tablero.withIndex().filter { (_, m) ->
            !m.aceptada && !m.lista && m.entregada && m.sePuedeAceptar && !m.abandonada && m.id !in cola && m.id !in piloto.quitadasPorTi &&
                !lista.sinVagaPara(m) && m.objetivos.any { it.monstruo != null } && factible(m, quien) &&
                m.objetivos.mapNotNull { mapaDe(it) }.all { mapa -> !piloto.rellenoVetado(mapa, ahora) && seguro(mapa, quien) }
        }
        val r = ArrayList<Toma>()
        for ((_, m) in candidatos.sortedWith(compareBy({ prioridad(it.value, quien) }, { it.index }))) {
            if (libres <= 0) break
            r += Toma(m.id, "el contrato «${m.nombre}» otra vez", relleno = true)
            libres--
        }
        return r
    }

    /**
     * Las misiones de habilidad de su clase: primero las que ya están en curso (las aceptaste en el juego) y después las que se pueden hacer
     * (v1.276: todas; no ocupan vaga y el piloto las hace de a una, en orden. Antes se tomaba una sola y las demás iban con «Hacer»).
     */
    private fun habilidades(lista: ListaDeMisiones, piloto: PilotoDeMisiones, quien: Quien): List<Toma> {
        val cola = piloto.cola.toList()
        val de = lista.misiones.filter {
            it.id.startsWith("habilidade-") && !it.lista && it.id !in cola && it.id !in piloto.quitadasPorTi && factible(it, quien)
        }
        return de.filter { it.aceptada }.map { Toma(it.id, "la misión de habilidad en curso «${it.nombre}»") } +
            de.filter { !it.aceptada && it.sePuedeAceptar }.map { Toma(it.id, "la misión de habilidad «${it.nombre}»") }
    }

    /**
     * Las páginas rasgadas del Álbum de Memorias ya aceptadas (v1.276): [MisionesSolas] las acepta en cuanto caen y las finaliza; el piloto
     * caza lo que piden (más de esa especie, en el mapa más tranquilo donde vive). Antes quedaban a medias si el bot no cazaba esa especie.
     */
    private fun album(lista: ListaDeMisiones, piloto: PilotoDeMisiones, quien: Quien): List<Toma> {
        val cola = piloto.cola.toList()
        return lista.misiones.filter { it.origen == "album" && it.aceptada && !it.lista && it.id !in cola && it.id !in piloto.quitadasPorTi && factible(it, quien) }
            .map { Toma(it.id, "la página del Álbum «${it.nombre}»") }
    }

    /** Una misión de la Jornada que falta, con el mapa donde cuenta y su monstruo. */
    private class DeLaJornada(val m: Mision, val mapa: String, val mapaNombre: String, val mob: Int?)

    /**
     * Lo que falta de la Jornada de Midgard que el piloto puede hacer (v1.276): abierta (después de elegir profesión), sin completar, con su
     * mapa y su meta, sin los MVP (el bot no los ataca) ni los monstruos que el catálogo no tiene en ese mapa; ni lo que quitaste tú.
     */
    private fun pendientesDeLaJornada(lista: ListaDeMisiones, piloto: PilotoDeMisiones, quien: Quien): List<DeLaJornada> =
        lista.misiones.mapNotNull { m -> if (m.id in piloto.quitadasPorTi) null else deLaJornada(m, quien) }

    /**
     * [m], si es de la Jornada y el piloto la puede hacer, ahora o cuando su mapa le abra: sin completar ni bloqueada, con su mapa en el catálogo
     * y su meta, que no sea un MVP ni un monstruo que el catálogo no tiene en ese mapa. Lo mismo para tomarla ([jornada]) y para la pantalla
     * ([loHaceSolo]): la que no hace sola sale en «Para empezar» con «Hacer».
     */
    private fun deLaJornada(m: Mision, quien: Quien): DeLaJornada? {
        val cat = quien.catalogo ?: return null
        if (m.origen != "jornada" || m.lista || m.estado == "bloqueada" || m.estado == "concluida") return null
        val o = m.objetivos.firstOrNull { !it.completo && !it.mapa.isNullOrBlank() && (it.total ?: 0) > 0 } ?: return null
        val mapa = mapaDe(o) ?: return null
        val mp = cat.mapa(mapa) ?: return null
        val mob = o.monstruo
        if (mob != null && quien.esMvp?.invoke(mob) == true) return null
        if (mob != null && mp.monstruos.isNotEmpty() && mp.monstruos.none { it.id == mob }) return null
        return DeLaJornada(m, mapa, o.mapaNombre ?: mp.nombre, mob)
    }

    /**
     * La Jornada de Midgard (v1.276, de relleno): las misiones de un mapa a la vez, todas juntas (el piloto caza a la vez a todos los que faltan
     * ahí). Sigue con el mapa que ya está en la cola; si no, el mapa donde caza, si le falta algo; si no, el de más nivel de los que abren para
     * su nivel y se cazan sin riesgo (más EXP cazando y un premio mayor: 600, 3.000 o 9.000 de EXP de base según el nivel del mapa). Nunca un
     * mapa donde se murió hace poco haciéndola ([PilotoDeMisiones.vetarRelleno]). Antes (v1.275) no se tomaba: se ponía de a una con «Hacer».
     */
    private fun jornada(lista: ListaDeMisiones, piloto: PilotoDeMisiones, quien: Quien, ahora: Long): List<Toma> {
        if (quien.nivel <= 0) return emptyList()
        val cola = piloto.cola.toList()
        val pendientes = pendientesDeLaJornada(lista, piloto, quien)
        if (pendientes.isEmpty()) return emptyList()
        val porMapa = pendientes.groupBy { it.mapa }
        fun sirve(mapa: String) = !piloto.rellenoVetado(mapa, ahora) && abreMapa(mapa, quien) && seguro(mapa, quien)
        val enCola = pendientes.firstOrNull { it.m.id in cola && it.m.id in piloto.relleno }?.mapa
        val aqui = quien.mapaActual?.substringBefore('@')?.takeIf { it.isNotBlank() }
        val mapa = enCola?.takeIf { sirve(it) }
            ?: aqui?.takeIf { it in porMapa && sirve(it) }
            ?: porMapa.keys.sortedByDescending { quien.catalogo?.mapa(it)?.nivelMedio ?: 0.0 }.firstOrNull { sirve(it) }
            ?: return emptyList()
        val deEse = porMapa[mapa].orEmpty()
        val nombre = deEse.firstOrNull()?.mapaNombre ?: mapa
        return deEse.filter { it.m.id !in cola }.map { Toma(it.m.id, "la Jornada en $nombre: «${it.m.nombre}»", relleno = true, mapa = nombre) }
    }

    /**
     * Si el piloto toma [m] solo, ahora o cuando le toque (v1.276, para la pantalla: no sale en «Para empezar» con «Hacer»): la Jornada (sin
     * las de los MVP ni las de un mapa o un monstruo que el catálogo no tiene: [deLaJornada]), los contratos del Tablón que puede hacer (los que
     * nunca entregaste; de los entregados, los de cazar que el juego deja aceptar de nuevo), las misiones de habilidad, las páginas del Álbum y
     * el Prólogo que puede hacer. Lo que quitaste tú, no.
     */
    fun loHaceSolo(m: Mision, lista: ListaDeMisiones, piloto: PilotoDeMisiones, quien: Quien): Boolean {
        if (m.lista || m.estado == "bloqueada" || m.estado == "concluida" || m.id in piloto.quitadasPorTi) return false
        return when {
            m.origen == "jornada" -> deLaJornada(m, quien) != null
            m.origen == "tablero" -> !m.abandonada && factible(m, quien) &&
                (if (m.entregada) m.sePuedeAceptar && m.objetivos.any { it.monstruo != null } else m.aceptada || m.sePuedeAceptar || m.esperaVaga(lista))
            m.id.startsWith("habilidade-") -> (m.aceptada || m.sePuedeAceptar) && factible(m, quien)
            m.origen == "album" -> factible(m, quien)
            m.id in ListaDeMisiones.PROLOGO -> factible(m, quien)
            else -> false
        }
    }

    /** Cuántas misiones de la Jornada faltan y en cuántos mapas (v1.276, para la pantalla): sin las de los MVP ni las bloqueadas. */
    fun jornadaPendiente(lista: ListaDeMisiones?, piloto: PilotoDeMisiones, quien: Quien): Pair<Int, Int> {
        val p = pendientesDeLaJornada(lista ?: return 0 to 0, piloto, quien)
        return p.size to p.map { it.mapa }.distinct().size
    }

    /** Si el mapa se caza sin riesgo para lo de relleno: lo que diga la app ([Quien.seguro]) o, sin eso, su nivel medio no pasa el suyo. */
    private fun seguro(mapa: String, quien: Quien): Boolean =
        quien.seguro?.invoke(mapa) ?: quien.catalogo?.mapa(mapa)?.let { quien.nivel > 0 && it.nivelMedio <= quien.nivel } ?: false

    /** Si el mapa está en el catálogo y abre para su nivel. */
    private fun abreMapa(mapa: String, quien: Quien): Boolean = quien.catalogo?.mapa(mapa)?.let { abre(it, quien.nivel) } ?: false

    /** 0: se entrega ya (un encargo, o lo que pide ya está en la mochila); 1: se caza en el mapa donde está; 2: lo demás. */
    private fun prioridad(m: Mision, quien: Quien): Int {
        val falta = m.objetivos.filter { o -> !o.completo && !(o.itemId != null && o.total != null && (quien.enMochila?.invoke(o.itemId) ?: 0) >= o.total) }
        if (falta.isEmpty()) return 0
        val aqui = quien.mapaActual?.substringBefore('@')?.takeIf { it.isNotBlank() } ?: return 2
        return if (falta.all { mapaDe(it) == aqui }) 1 else 2
    }

    /**
     * Si el piloto puede hacer [m]: cada objetivo sin cumplir se caza en su mapa (que abre para su nivel) o, si no trae mapa, donde vive su
     * monstruo; lo que pide entregar ya lo tiene (mochila y almacén), lo vende una tienda o cae en un mapa abierto; o se cumple subiendo de
     * nivel. Lo que no es cazar, juntar, comprar ni subir de nivel (hablar con alguien) no: eso queda para ti. Sin objetivos, solo el encargo
     * del tablero («Llevar el encargo»: se acepta y se entrega); de otra sin objetivos no se sabe qué pide. [enOtroMapa] (v1.288, para
     * [soltar]): un monstruo cuyo mapa no abre también vale si vive en otro que sí (el piloto lo caza ahí, [PilotoDeMisiones]); para tomar algo
     * nuevo, no.
     */
    fun factible(m: Mision, quien: Quien, enOtroMapa: Boolean = false): Boolean =
        if (m.objetivos.isEmpty()) m.origen == "tablero" else m.objetivos.all { it.completo || objetivoFactible(it, quien, enOtroMapa) }

    private fun objetivoFactible(o: Objetivo, q: Quien, enOtroMapa: Boolean = false): Boolean {
        val cat = q.catalogo
        val item = o.itemId
        if (item != null) {
            val total = o.total?.takeIf { it > 0 } ?: return true
            val tengo = (q.enMochila?.invoke(item) ?: 0).toLong() + (q.enArmazem?.invoke(item) ?: 0)
            if (tengo >= total) return true
            if (PilotoDeMisiones.tiendaPara(q.tiendas, item) != null) return true
            // Sin catálogo no se sabe dónde cae: se intenta (como el piloto, que caza en su mapa).
            cat ?: return mapaDe(o) != null
            return cat.mapas.any { mp -> mp.nivelMedio > 0 && abre(mp, q.nivel) && mp.monstruos.any { item in it.drops } }
        }
        val mapa = mapaDe(o)
        if (mapa != null) {
            // Un mapa que no está en el catálogo: el servidor lo ofreció para su nivel; se intenta.
            val mp = cat?.mapa(mapa) ?: return true
            if (abre(mp, q.nivel)) return true
            // Su monstruo también vive en otro mapa que abre (v1.288, [soltar]): el piloto lo caza ahí ([PilotoDeMisiones]).
            if (!enOtroMapa || o.monstruo == null) return false
        }
        // «Chegue ao nível 10»: se cumple cazando (el piloto espera mientras el bot caza).
        val mob = o.monstruo ?: return PilotoDeMisiones.esDeNivel(o.texto)
        cat ?: return false
        return cat.mapas.any { mp -> mp.nivelMedio > 0 && abre(mp, q.nivel) && mp.monstruos.any { it.id == mob } }
    }

    private fun abre(mp: MapaDelCatalogo, nivel: Int) = nivel <= 0 || mp.nivelQueAbre <= nivel

    private fun mapaDe(o: Objetivo): String? = o.mapa?.substringBefore('@')?.takeIf { it.isNotBlank() }
}
