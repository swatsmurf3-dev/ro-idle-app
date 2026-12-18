package roidle.nucleo

/**
 * Lo que el piloto de misiones toma solo (v1.275). Antes solo los cursos del Eden ([PlanDeEden]) y la prueba de clase: la Historia había que
 * ponerla con «Hacer la Historia» y los contratos del tablero, el Prólogo y las misiones de habilidad, uno por uno con «Hacer». Como el juego
 * (wiki «Missões»: cada tipo tiene sus vagas):
 * - **El Prólogo y la Historia** (comparten la vaga de la Historia: un paso a la vez), salvo que tus misiones estén en el estilo «Só itens»:
 *   así lo elegiste y no se cambia (lo que pones tú con «Hacer la Historia» sí lo cambia, como antes).
 * - **Los contratos del Quadro do Éden**, hasta llenar sus vagas (3, o 1 en las faixas de un contrato a la vez): los que el piloto puede hacer
 *   (su mapa abre para su nivel; lo que piden entregar ya lo tiene, está en el almacén, lo vende una tienda o cae en un mapa abierto), primero
 *   los que se entregan ya (un encargo, o con lo que piden en la mochila) y los del mapa donde caza. También los que ya están en curso (los
 *   aceptaste en el juego o los tomó «Upar com o Quadro»). Nunca uno que abandonaste (el juego tampoco lo retoma solo) ni uno que ya
 *   entregaste: como «Subir con el Tablón», no lo repite hasta la renovación de las 04:00 (hora de Brasilia). Si no, repetía los mismos
 *   contratos sin fin y el pase, las cartas y el farmeo del equipo, que esperan al piloto, no tenían turno.
 * - **Las misiones de habilidad de su clase** (Habilidades de quest), una a la vez, si se pueden hacer.
 *
 * Nunca lo que quitaste tú de la cola ([PilotoDeMisiones.quitadasPorTi]). Lo que toma va al final de la cola, detrás de lo que elegiste.
 *
 * La Jornada de Midgard no: no se acepta ni se entrega, avanza sola con cada monstruo que cazas en su mapa y el juego la paga al completarla
 * (la elección de mapa ya suma lo que falta en cada uno: [Jornada]). Pondría al piloto a cazar para siempre (hay una misión por monstruo de
 * cada mapa) y el pase, las cartas y el autopiloto no tendrían turno. Taekwon (solo su clase), las de arma (no se aceptan desde la ventana)
 * y los eventos (los recoge la app) tampoco.
 */
object PlanDeMisiones {
    /**
     * Lo de quien toma las misiones: [nivel] (el suyo o, con el grupo, el de menor nivel: el mapa tiene que abrirles a todos), el [catalogo] de
     * caza, las [tiendas] de NPC, cuántos de cada objeto tiene en la mochila ([enMochila], sin lo puesto) y en el almacén ([enArmazem]; null =
     * no se sabe o no va) y el mapa donde caza ([mapaActual]).
     */
    class Quien(
        val nivel: Int,
        val catalogo: Catalogo?,
        val tiendas: List<Tienda> = emptyList(),
        val enMochila: ((Int) -> Int)? = null,
        val enArmazem: ((Int) -> Int)? = null,
        val mapaActual: String? = null,
    )

    /** Lo que entra a la cola: el id y en palabras, para el registro («el contrato «Cazar 30× Zangão»»). */
    data class Toma(val id: String, val texto: String)

    /** Las vagas del tablero si el servidor no las dice: 3 contratos a la vez (wiki «Missões»). */
    private const val VAGAS_DEL_TABLERO = 3

    /** Lo que el piloto toma ahora, en orden: el Prólogo, la Historia, los contratos del tablero y una misión de habilidad. */
    fun tomar(lista: ListaDeMisiones?, historia: Historia?, piloto: PilotoDeMisiones, quien: Quien): List<Toma> {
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
            r += contratos(lista, piloto, quien)
            r += habilidades(lista, piloto, quien)
        }
        return r
    }

    /**
     * Lo que tomó solo y ya no puede hacer (los ids a quitar de la cola): la Historia si pasaste al estilo «Só itens» (si no, el piloto la
     * pasaba a «Aventura completa»), y lo que todavía no aceptó y ya no se acepta (otro contrato llenó la vaga, «uno a la vez», un rechazo, lo
     * abandonaste). Lo aceptado sigue hasta entregarlo; lo ya entregado lo saca el piloto.
     */
    fun soltar(lista: ListaDeMisiones?, historia: Historia?, piloto: PilotoDeMisiones): List<String> {
        val r = ArrayList<String>()
        for (id in piloto.cola.toList()) {
            if (id !in piloto.solas) continue
            if (id == PilotoDeMisiones.HISTORIA) { if (historia?.pausada == true) r += id; continue }
            // Si falta de la lista (entregada, o la lista llega por partes), lo resuelve el piloto.
            val m = lista?.misiones?.firstOrNull { it.id == id } ?: continue
            if (m.aceptada || m.lista) continue
            // Ya entregado (v1.275): lo saca el piloto, que sabe que lo entregó; aquí diría «ya no se puede aceptar».
            if (m.entregada || m.estado == "recarga") continue
            if (!m.sePuedeAceptar || m.abandonada || lista.sinVagaPara(m)) r += id
        }
        return r
    }

    /** El paso del Prólogo de ahora (en su orden): el aceptado o listo; si no, el primero que se puede aceptar y tiene vaga. */
    private fun prologo(lista: ListaDeMisiones): Mision? {
        val pasos = ListaDeMisiones.PROLOGO.mapNotNull { id -> lista.misiones.firstOrNull { it.id == id } }
        return pasos.firstOrNull { it.aceptada || it.lista }
            ?: pasos.firstOrNull { it.sePuedeAceptar && !lista.sinVagaPara(it) }
    }

    /**
     * Los contratos del tablero: los que ya están en curso y, en las vagas libres, los que se pueden hacer (los más rápidos primero); no los
     * abandonados ni los ya entregados hoy (vuelven con la renovación de las 04:00).
     */
    private fun contratos(lista: ListaDeMisiones, piloto: PilotoDeMisiones, quien: Quien): List<Toma> {
        val cola = piloto.cola.toList()
        val tablero = lista.misiones.filter { it.origen == "tablero" }
        val r = ArrayList<Toma>()
        // En curso: el piloto los caza y los entrega. Los listos los recibe [MisionesSolas].
        for (m in tablero) if (m.aceptada && !m.lista && m.id !in cola && m.id !in piloto.quitadasPorTi && factible(m, quien))
            r += Toma(m.id, "el contrato en curso «${m.nombre}»")
        val (usadas, max) = lista.vagas["quadro"] ?: (tablero.count { it.aceptada } to VAGAS_DEL_TABLERO)
        // Lo que ya va a aceptar (en la cola, sin aceptar todavía) ocupa su vaga.
        var libres = max - usadas - tablero.count { !it.aceptada && !it.lista && it.id in cola }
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
     * Las misiones de habilidad de su clase: las que ya están en curso (las aceptaste en el juego) y, si no queda otra sin terminar en la cola,
     * la primera que se puede hacer: una a la vez (no ocupan vaga; si no, las aceptaba todas de una).
     */
    private fun habilidades(lista: ListaDeMisiones, piloto: PilotoDeMisiones, quien: Quien): List<Toma> {
        val cola = piloto.cola.toList()
        val de = lista.misiones.filter { it.id.startsWith("habilidade-") }
        val r = ArrayList<Toma>()
        for (m in de) if (m.aceptada && !m.lista && m.id !in cola && m.id !in piloto.quitadasPorTi && factible(m, quien))
            r += Toma(m.id, "la misión de habilidad en curso «${m.nombre}»")
        if (r.isEmpty() && de.none { it.id in cola && !it.lista })
            de.firstOrNull { !it.aceptada && !it.lista && it.sePuedeAceptar && it.id !in cola && it.id !in piloto.quitadasPorTi && factible(it, quien) }
                ?.let { r += Toma(it.id, "la misión de habilidad «${it.nombre}»") }
        return r
    }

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
     * del tablero («Llevar el encargo»: se acepta y se entrega); de otra sin objetivos no se sabe qué pide.
     */
    fun factible(m: Mision, quien: Quien): Boolean =
        if (m.objetivos.isEmpty()) m.origen == "tablero" else m.objetivos.all { it.completo || objetivoFactible(it, quien) }

    private fun objetivoFactible(o: Objetivo, q: Quien): Boolean {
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
            return abre(mp, q.nivel)
        }
        // «Chegue ao nível 10»: se cumple cazando (el piloto espera mientras el bot caza).
        val mob = o.monstruo ?: return PilotoDeMisiones.esDeNivel(o.texto)
        cat ?: return false
        return cat.mapas.any { mp -> mp.nivelMedio > 0 && abre(mp, q.nivel) && mp.monstruos.any { it.id == mob } }
    }

    private fun abre(mp: MapaDelCatalogo, nivel: Int) = nivel <= 0 || mp.nivelQueAbre <= nivel

    private fun mapaDe(o: Objetivo): String? = o.mapa?.substringBefore('@')?.takeIf { it.isNotBlank() }
}
