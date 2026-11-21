package roidle.nucleo

/** Lo que el piloto de misiones decide hacer ahora. */
sealed class PasoPiloto {
    data class Aceptar(val mision: String) : PasoPiloto()
    data class Entregar(val mision: String) : PasoPiloto()
    /** Ir a [mapa] y cazar para [objetivo]: el bot ignora a [ignorar]; [itemId] si hay que juntar un objeto. */
    data class Cazar(val mision: String, val objetivo: Objetivo, val mapa: String, val ignorar: List<Int>, val itemId: Int?) : PasoPiloto()
    data class Esperar(val texto: String) : PasoPiloto()
    /** Se termina hablando con un NPC dentro del juego: la app no habla con NPCs. */
    data class Npc(val mision: String, val texto: String) : PasoPiloto()
    object Listo : PasoPiloto()
}

/**
 * Hace las misiones que eligió el jugador, en orden: la acepta si hace falta, va al mapa del primer
 * objetivo sin cumplir y caza solo a quien sirve (como «Ir a cazar»), pasa al siguiente objetivo
 * cuando el servidor lo marca cumplido, y la entrega cuando está lista. Lógica pura: el servicio le
 * pasa la lista de misiones y el mapa, y ejecuta lo que devuelve [decidir].
 */
class PilotoDeMisiones {
    val cola = ArrayList<String>()
    var pausado = false

    /** Misiones que el piloto aceptó o empezó a cazar: cuando salen como terminadas, se quitan. */
    private val tocadas = HashSet<String>()

    fun agregar(id: String) { if (id !in cola) cola += id }
    fun quitar(id: String) { cola -= id; tocadas -= id }
    fun limpiar() { cola.clear(); tocadas.clear() }
    val activo: Boolean get() = cola.isNotEmpty() && !pausado
    val actual: String? get() = cola.firstOrNull()

    fun decidir(lista: ListaDeMisiones, catalogo: Catalogo?, mapaActual: String?): PasoPiloto {
        if (pausado) return PasoPiloto.Esperar("En pausa.")
        while (cola.isNotEmpty()) {
            val id = cola.first()
            val m = lista.misiones.firstOrNull { it.id == id }
            if (m == null) { cola.removeAt(0); tocadas -= id; continue }
            val terminada = m.estado == "concluida" && !m.aceptada && !m.lista
            if (terminada && (id in tocadas || !m.repetible)) { cola.removeAt(0); tocadas -= id; continue }
            return decidirUna(m, lista, catalogo, mapaActual)
        }
        return PasoPiloto.Listo
    }

    private fun decidirUna(m: Mision, lista: ListaDeMisiones, catalogo: Catalogo?, mapaActual: String?): PasoPiloto {
        if (m.lista) return PasoPiloto.Entregar(m.id)
        if (!m.aceptada) {
            return when {
                m.estado == "bloqueada" -> PasoPiloto.Esperar("«${m.nombre}» está bloqueada todavía.")
                !m.ejecutable -> PasoPiloto.Npc(m.id, "«${m.nombre}» se hace hablando con un NPC dentro del juego" + (m.npc?.let { " ($it)" } ?: "") + ".")
                m.esperaSeg > 0 -> PasoPiloto.Esperar("«${m.nombre}» se puede repetir en ${m.esperaSeg / 60} min.")
                lista.sinVaga -> PasoPiloto.Esperar("Sin vaga para aceptar «${m.nombre}»: entrega o abandona otra.")
                m.sePuedeAceptar -> { tocadas += m.id; PasoPiloto.Aceptar(m.id) }
                else -> PasoPiloto.Esperar("«${m.nombre}» no se puede aceptar ahora (${m.estado}).")
            }
        }
        tocadas += m.id
        val obj = m.destino
        if (obj != null) {
            val (_, ignorar) = LectorDeMisiones.aQuienAtacar(obj, catalogo)
            return PasoPiloto.Cazar(m.id, obj, obj.mapa!!.substringBefore('@'), ignorar.map { it.id }, obj.itemId)
        }
        val sinMapa = m.objetivos.firstOrNull { !it.completo }
        return if (sinMapa != null) PasoPiloto.Npc(m.id, "Falta «${sinMapa.texto}» en «${m.nombre}»: eso no es cazar; hazlo dentro del juego.")
        else PasoPiloto.Esperar("«${m.nombre}»: objetivos cumplidos, esperando que el servidor la marque lista.")
    }
}
