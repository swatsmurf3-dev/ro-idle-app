package roidle.app.ui

import androidx.compose.runtime.Immutable

/*
 * Lo que la interfaz muestra, ya armado (v1.201). Las pantallas solo leen esto y avisan con [ControlUi]: no tocan Registro,
 * Acompanantes ni el servicio. La app lo arma con lo que hay en vivo ([roidle.app.ControladorUi]) y las capturas de verificación,
 * con los datos de ejemplo del diseño.
 */

/** Cómo está un personaje: el color de su punto y de su píldora. */
enum class EstadoPj { CAZANDO, DETENIDO, APOYANDO, PAUSA }

/** Lo que hace el botón del aviso de un personaje. */
enum class AccionAviso { COMPRAR_MUNICION, IR_A_LA_TIENDA, ENCENDER_BOT, ELEGIR_BUILD, VOLVER_AL_AUTOMATICO, VER_REGISTRO }

@Immutable data class AvisoPj(val texto: String, val boton: String? = null, val accion: AccionAviso? = null)

enum class Riesgo(val texto: String) { SEGURO("Seguro"), POCIONES("Con pociones"), ARRIESGADO("Arriesgado"), MORTAL("Te puede matar") }

@Immutable data class PocionVista(val nombre: String, val cantidad: Int, val dura: String?)

@Immutable data class ResumenVista(
    val pocion: PocionVista?,
    /** Peso en % (null = sin dato). */
    val pesoPct: Int?,
    val zeny: Long?,
    val botinHoy: Long?,
    /** Solo si le falta: «Balas de plata ×0». */
    val municionFalta: String?,
    val mapa: String?,
    val riesgo: Riesgo?,
)

/** El siguiente refino de una pieza. */
@Immutable data class PasoRefinoVista(
    val a: Int, val chancePct: Double, val bajaPct: Double,
    val materialId: Int, val material: String, val porIntento: Int, val zeny: Long,
    /** Cuántos de ese material tiene (el común y el de la cuenta). */
    val tengo: Int,
)

@Immutable data class RefinoVista(
    val seguroHasta: Int, val tope: Int,
    /** Hasta dónde la refina sola (uno por objeto, guardado por personaje). */
    val limite: Int,
    /** null = ya está al máximo. */
    val siguiente: PasoRefinoVista?,
)

@Immutable data class MejorOpcionVista(val nombre: String, val precio: String, val datos: String, val donde: String, val itemId: Int)
@Immutable data class SugerenciaVista(val nombre: String, val nota: String, val itemId: Int?)

enum class EstadoFila { OK, MEJORA, VACIO }

@Immutable data class FilaEquipo(
    val clave: String,
    val ranura: String,
    val nombre: String,
    val refino: Int,
    val itemId: Int?,
    val indice: Int?,
    val datos: String?,
    val cartas: Int,
    val estado: EstadoFila,
    /** La nota de la derecha cuando no es la del refino («mejor en tienda», «cae en Cueva de Orcos», «se acabaron»). */
    val nota: String? = null,
    val forja: RefinoVista? = null,
    val mejor: MejorOpcionVista? = null,
    val sugerencia: SugerenciaVista? = null,
    /** Una compra directa («Comprar balas de plata»). */
    val comprar: String? = null,
    /** Hay una visita a la forja en curso con esta pieza. */
    val refinando: Boolean = false,
)

@Immutable data class AtributoVista(val nombre: String, val tiene: Int, val meta: Int)

@Immutable data class BuildVista(
    val nombre: String,
    val porTi: Boolean,
    val fase: String?,
    val atributos: List<AtributoVista>,
    val sigue: String?,
    val libres: Int,
)

enum class UsoHabilidad(val texto: String) { ATAQUE("Ataque"), APOYO("Apoyo"), PASIVA("Pasiva"), SIN_USO("Sin uso") }
@Immutable data class HabilidadVista(val nombre: String, val nivel: Int, val uso: UsoHabilidad)

enum class EtiquetaObjeto { CARTA, REFINO }
@Immutable data class FilaMochila(val nombre: String, val cantidad: Int, val etiqueta: EtiquetaObjeto?, val valor: String)

@Immutable data class MisionVista(val id: String, val nombre: String, val tipo: String, val progreso: Int, val meta: Int, val lista: Boolean)
@Immutable data class PaseVista(val nivel: Int, val de: Int, val pendientes: Int, val premios: Int)

@Immutable data class SkillVista(val id: Int, val nombre: String, val nivel: Int)
@Immutable data class PocionElegible(val id: Int, val nombre: String, val cantidad: Int, val elegida: Boolean)
@Immutable data class MonstruoEvitable(val especie: String, val nombre: String, val evitado: Boolean)

/** El bot del servidor de un personaje (lo que se edita en Bot › Bot del juego): el borrador, sin guardar hasta «Guardar en el juego». */
@Immutable data class BotJuegoVista(
    /** 0 Básico · 1 Skills + básico · 2 Solo skills. */
    val modoAtaque: Int,
    /** Bebe bajo este % (5 a 100). */
    val umbralHp: Int,
    val umbralSp: Int,
    /** Las de la rotación (hasta 5). */
    val skills: List<SkillVista>,
    /** Las de ataque que sabe y no están en la rotación. */
    val disponibles: List<SkillVista>,
    val recoger: Boolean,
    val radio: Int = 0,
    val pocionesHp: List<PocionElegible> = emptyList(),
    val pocionesSp: List<PocionElegible> = emptyList(),
    /** Los monstruos del mapa donde está (para evitarlos). */
    val monstruos: List<MonstruoEvitable> = emptyList(),
    val mapa: String = "",
    /** Hay cambios sin guardar. */
    val cambiado: Boolean = false,
    /** Hay una config de la primera conexión para volver a ella. */
    val hayOriginal: Boolean = false,
)

/** Un cambio en el borrador del bot del juego. */
sealed interface CambioBot {
    data class Ataque(val modo: Int) : CambioBot
    data class Umbral(val sp: Boolean, val pct: Int) : CambioBot
    data class Pocion(val sp: Boolean, val id: Int) : CambioBot
    data class QuitarSkill(val id: Int) : CambioBot
    data class PonerSkill(val id: Int) : CambioBot
    data class Recoger(val si: Boolean) : CambioBot
    data class Radio(val radio: Int) : CambioBot
    data class Evitar(val especie: String) : CambioBot
}

@Immutable data class VistaPersonaje(
    val clave: String,
    val ranura: Int?,
    val nombre: String,
    val claseNombre: String,
    val icono: String,
    val nivelBase: Int?,
    val nivelClase: Int?,
    val estado: EstadoPj,
    val frase: String,
    val aviso: AvisoPj?,
    val hp: Long, val hpMax: Long, val sp: Long, val spMax: Long,
    val expHora: String,
    val subeEn: String,
    val basePct: Int?,
    val clasePct: Int?,
    val resumen: ResumenVista,
    val equipo: List<FilaEquipo>,
    val build: BuildVista?,
    val habilidades: List<HabilidadVista>,
    val mochila: List<FilaMochila>,
    val misiones: List<MisionVista>,
    val pase: PaseVista?,
    val botJuego: BotJuegoVista?,
    val conectado: Boolean = true,
    /** Lo juegas a mano en el navegador o en la pantalla del juego. */
    val aMano: Boolean = false,
)

// ── Bot › Lo que hace la app (global) ───────────────────────────────────────────────────────────

/**
 * Un interruptor de «Lo que hace la app»: cada uno manda solo en lo suyo (v1.204), sin depender del modo del autopiloto. [opciones]: lo que
 * se elige debajo cuando está encendido (v1.223: «Farmear el equipo», en grupo o cada uno solo, y el tope del día; v1.226: también apagado).
 */
@Immutable data class ParteAutomatica(val clave: String, val texto: String, val encendida: Boolean, val explicacion: String = "",
                                      val opciones: List<OpcionesDeParte> = emptyList(),
                                      /** Lo enciende «Todo automático» (v1.223: «Farmear el equipo» no, porque cuesta EXP). */
                                      val enTodo: Boolean = true,
                                      /**
                                       * Una línea debajo (v1.226, «Farmear el equipo»): apagado, lo que haría si lo enciendes; encendido, la salida
                                       * de ahora; y lo que dejó la última salida.
                                       */
                                      val detalle: String = "",
                                      /** Sus opciones se ven también apagado (v1.226: para elegirlas viendo la vista previa antes de encenderlo). */
                                      val opcionesApagado: Boolean = false)

/** Una fila de opciones de un interruptor: los textos y cuál está elegida. */
@Immutable data class OpcionesDeParte(val textos: List<String>, val elegida: Int)

/**
 * «Lo que hace la app» (v1.204: el único lugar con estos controles; antes la rueda › Ajustes del autopiloto tenía otra copia de cada
 * interruptor y del modo, y aquí «Elegir mapa y pociones» era el mismo modo dos veces).
 */
@Immutable data class BotAppVista(
    val partes: List<ParteAutomatica>,
    /** El modo del mapa, las pociones y las habilidades: 0 Apagado · 1 Me pregunta · 2 Automático. */
    val modo: Int,
    /** Qué hace cada modo (para «¿Qué hace cada uno?»). */
    val explicacionModo: String = "",
) {
    /** «Todo automático»: el modo en Automático y cada interruptor encendido. */
    val todo: Boolean get() = modo == 2 && partes.filter { it.enTodo }.all { it.encendida }
}

// ── Cuentas › Actualizaciones ──────────────────────────────────────────────────────────────────

/** Las versiones nuevas de la app (v1.204), de las Releases del repositorio. */
@Immutable data class ActualizacionVista(
    /** La línea de estado: «Tienes la última (v1.204) · revisado a las 21:02», «Bajando la v1.206… 40 %», «Sin la llave de GitHub…». */
    val estado: String = "",
    /** La versión nueva, si hay («1.206»): el botón dice «Actualizar a v1.206». */
    val nueva: String? = null,
    /** «Actualizar sola»: la baja apenas sale y la instala en un momento tranquilo. */
    val sola: Boolean = false,
    /** Hay una llave de GitHub guardada (el repositorio es privado: sin ella no se ven las versiones). */
    val conLlave: Boolean = false,
    /** Buscando, bajándola o pasándosela a Android ahora. */
    val ocupada: Boolean = false,
)

// ── Registro ───────────────────────────────────────────────────────────────────────────────────

enum class TipoLinea(val icono: String) {
    ALERTA("triangle-alert"), BOTIN("gem"), TIENDA("coins"), NIVEL("arrow-up"), MAPA("map-pin"), BOT("bot"), MISION("scroll-text"), RED("check")
}
@Immutable data class LineaVista(val hora: String, val tipo: TipoLinea, val texto: String)

// ── Mapas ─────────────────────────────────────────────────────────────────────────────────────

enum class MetaMapa { EXP, ZENY, OBJETO, MEJORA }

@Immutable data class FilaMapa(
    val id: String, val nombre: String,
    /** El valor ya escrito («1,24 M», «210 k z»). */
    val valor: String,
    /** Para el largo de la barra. */
    val cifra: Double,
    val riesgo: Riesgo,
    val abates: String?,
    val aqui: Boolean,
)

@Immutable data class VistaMapas(
    val paraQuien: String,
    val unidad: String,
    val filas: List<FilaMapa>,
    val calculando: Boolean = false,
    val vacio: String? = null,
)

enum class TipoObjeto(val texto: String) { REFINO("Refino"), CARTA("Carta"), EQUIPO("Equipo"), MATERIAL("Material") }

@Immutable data class ObjetoBuscable(val id: Int, val nombre: String, val tipo: TipoObjeto)
@Immutable data class Faltante(val id: Int, val nombre: String, val para: String, val tipo: TipoObjeto)

@Immutable data class FilaObjetoMapa(
    val mapa: String, val nombre: String,
    /** Cuántos caen por hora. */
    val porHora: Double,
    val riesgo: Riesgo,
    val loSueltan: String,
)

@Immutable data class VistaObjeto(
    val objeto: ObjetoBuscable,
    val paraQuien: String,
    val filas: List<FilaObjetoMapa>,
    val cerrados: String?,
    val calculando: Boolean = false,
)

// ── Cuentas ────────────────────────────────────────────────────────────────────────────────────

@Immutable data class CuentaVista(val clave: String, val nombre: String, val rol: String, val icono: String, val conectada: Boolean)
@Immutable data class PerfilVista(val id: String, val nombre: String, val detalle: String, val enUso: Boolean)

/** Quién juegas a mano (con su «Volver al automático»). */
@Immutable data class AManoVista(val nombre: String, val ranura: Int?)

@Immutable data class VistaApp(
    /** La app tiene una conexión (o la está armando). */
    val activa: Boolean,
    val personajes: List<VistaPersonaje>,
    val pausados: Boolean,
    val registro: List<LineaVista>,
    val botApp: BotAppVista,
    val cuentas: List<CuentaVista>,
    val perfiles: List<PerfilVista>,
    val aMano: List<AManoVista> = emptyList(),
    val version: String = "",
    /** Por qué se detuvo la última vez (para la pantalla de conectar). */
    val motivoParada: String = "",
    /** Líder en el navegador: el nombre del líder (null = la principal va con la app). */
    val liderEnNavegador: String? = null,
    val actualizacion: ActualizacionVista = ActualizacionVista(),
)

/** Una build para elegir en la lista «Elegir build». */
@Immutable data class OpcionBuild(val id: String?, val nombre: String, val detalle: String, val elegida: Boolean)

/** Lo que dejó un intento de refino manual. */
@Immutable data class ResultadoRefino(val logrado: Boolean, val nuevo: Int, val texto: String)

/** Los datos guardados para conectar (la pantalla de conectar). */
@Immutable data class DatosDeConexion(val usuario: String, val contrasena: String, val personaje: String, val hayAcompanantes: Boolean)
