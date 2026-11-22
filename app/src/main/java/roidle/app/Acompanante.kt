package roidle.app

import roidle.nucleo.Evento
import roidle.nucleo.Paso

/**
 * La segunda cuenta del grupo: entra junto con la principal, acepta su grupo, va a donde caza el líder
 * y deja cazar al bot del servidor. Lo que pasa se anota en el Registro con su nombre delante.
 */
object Acompanante {
    @Volatile var paso: Paso = Paso.DETENIDO
    @Volatile var nombre: String = ""
    @Volatile var mapa: String = ""
    @Volatile var nivel: Long? = null
    @Volatile var hp: Long? = null
    @Volatile var hpMax: Long? = null
    @Volatile var botLigado: Boolean? = null
    @Volatile var motivo: String = ""
    @Volatile var grupo: roidle.nucleo.EstadoDeGrupo? = null

    fun reiniciar() { paso = Paso.DETENIDO; nombre = ""; mapa = ""; nivel = null; hp = null; hpMax = null; botLigado = null; motivo = ""; grupo = null }

    private fun quien() = nombre.ifBlank { "acompañante" }

    fun aplicar(e: Evento) {
        when (e) {
            is Evento.Linea -> if (!e.texto.startsWith("Del mapa llegaron")) Registro.anotar("[${quien()}] ${e.texto}")
            is Evento.CambioDePaso -> paso = e.paso
            is Evento.Ficha -> nombre = e.personaje.nombre
            is Evento.MapaActual -> mapa = e.mapa
            is Evento.Parametro -> when (e.nombre) { "Nivel base" -> nivel = e.valor; "HP" -> hp = e.valor; "HP máximo" -> hpMax = e.valor }
            is Evento.Bot -> e.estado.ligado?.let { botLigado = it }
            is Evento.Grupo -> grupo = e.estado
            is Evento.Detenida -> { motivo = e.motivo; Registro.anotar("[${quien()}] Detenida: ${e.motivo}") }
            is Evento.Muerte -> Registro.anotar("[${quien()}] murió en ${e.mapa}.")
            else -> Unit
        }
        Registro.avisarPantalla()
    }

    fun resumen(): String = when {
        paso == Paso.DETENIDO -> if (motivo.isNotEmpty()) "Detenido: $motivo" else "Sin conectar"
        paso != Paso.CAZANDO -> paso.texto
        else -> listOfNotNull(nombre.ifBlank { null }, nivel?.let { "Nv $it" }, mapa.ifBlank { null },
            if (hp != null && hpMax != null) "HP $hp/$hpMax" else null, when (botLigado) { true -> "bot encendido"; false -> "bot apagado"; null -> null }).joinToString(" · ")
    }
}
