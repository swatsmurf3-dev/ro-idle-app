package roidle.app.ui

import androidx.compose.runtime.Immutable

/**
 * Lo que dibuja la Guía de builds (v1.385; Angel: «en la sección de guías de builds, también pueda seleccionar la de cada personaje ahí […] y este mejor
 * organizado para saber cuáles son las que tú me hiciste y cuáles las oficiales»). Lo arma [roidle.app.GuiaParaPantalla].
 */
@Immutable data class GuiaVista(
    /** Las hechas para él: medidas con el motor de combate del juego, por eso llevan tier. */
    val tuyas: List<BuildDeLista> = emptyList(),
    /** Las de la wiki del juego, por clase (con su trascendida): van como las publica, sin medir. */
    val oficiales: List<GrupoDeOficiales> = emptyList(),
    /** Las clases para filtrar: la primera de cada camino («Arquero», «Pistolero»…). */
    val ramas: List<RamaDeBuilds> = emptyList(),
    /** Las mejores parejas y los mejores grupos de 3, 4 y 5 (v1.300), con su título. */
    val combos: List<GrupoDeCombos> = emptyList(),
    val notaDeCombos: String = "",
)

@Immutable data class RamaDeBuilds(val id: String, val nombre: String)

/** Una build en las listas de la guía. */
@Immutable data class BuildDeLista(
    val id: String,
    val nombre: String,
    val oficial: Boolean,
    /** Las clases que la siguen: «Cazador y Francotirador» (antes y después de renacer). */
    val clases: String,
    /** La clase con que se filtra ([RamaDeBuilds.id]). */
    val rama: String,
    /** Los tiers y los puntos de cada columna (sola, en pareja, en grupo); null en las oficiales: no se miden. */
    val tiers: TiersVista? = null,
    val puntos: List<Int> = emptyList(),
    /** Una hecha para él, con su parte para después de renacer; una oficial, de una clase trascendida (empieza al renacer). */
    val trascendida: Boolean = false,
    /** «La recomienda el juego», «Fácil», «Costo medio»: de la wiki. */
    val datos: List<String> = emptyList(),
    val recomendada: Boolean = false,
    /** Qué pasa al renacer, si hay algo que decir. */
    val nota: String = "",
)

/** Las oficiales de una clase y su trascendida: «Cruzado y Paladín». [nota]: qué usa la trascendida, como lo dice la wiki. */
@Immutable data class GrupoDeOficiales(val titulo: String, val rama: String, val nota: String, val builds: List<BuildDeLista>)

@Immutable data class GrupoDeCombos(val titulo: String, val combos: List<ComboVista>)

/** Una de las mejores combinaciones: [ids], sus builds (para marcar las que tienen la de uno de tus personajes). */
@Immutable data class ComboVista(val tier: String, val nombre: String, val detalle: String, val firme: Boolean, val ids: List<String>)

/**
 * Uno de tus personajes y la build que sigue, conectado o no. [clave]: a quién se le pide el cambio («p», «a0»; sin conectar, su [lugar]: «l3»).
 * [puede]: se le puede elegir (de una cuenta que nunca entró todavía no se sabe quién es).
 */
@Immutable data class QuienSigueBuild(
    val clave: String,
    val lugar: Int,
    val nombre: String,
    /** «Cazador · Nv 72». */
    val detalle: String,
    val icono: String,
    /** Su clase como en el camino de las builds («Hunter»; una trascendida, la suya de antes) y si ya renació. */
    val clase: String?,
    val renacido: Boolean,
    val nivel: Int?,
    val buildId: String?,
    val build: String?,
    val oficial: Boolean,
    /** «La elegiste tú», «La eligió la app», «Repartes tú los puntos»… */
    val nota: String,
    val conectado: Boolean,
    val puede: Boolean = true,
) {
    /** Puede seguir una build de ese [camino]. */
    fun puedeSeguir(camino: List<String>): Boolean = puede && clase != null && clase in camino
}

/** Una build de la guía, entera: lo que se ve al abrirla. */
@Immutable data class FichaDeBuild(
    val id: String,
    val nombre: String,
    val oficial: Boolean,
    /** «Principiante › Arquero › Cazador». */
    val camino: String,
    /** Las clases que pueden seguirla, como en [QuienSigueBuild.clase]. */
    val clasesDelCamino: List<String>,
    val clases: String,
    val datos: List<String>,
    val recomendada: Boolean,
    val resumen: String,
    /** Tiene una parte propia para después de renacer: se elige cuál se mira. [renacida]: la que se ve. */
    val conRenacimiento: Boolean,
    val renacida: Boolean,
    /** Qué hace la app al renacer. */
    val alRenacer: String,
    val tiers: TiersDeLaFicha?,
    /** Por qué funciona (en las oficiales, a favor) y con qué tener cuidado (en contra). */
    val aFavor: List<String>,
    val cuidados: List<String>,
    /** Lo que calculó el motor del juego, en las hechas para él. */
    val calculos: List<String>,
    /** Qué se busca en cada tramo, en las oficiales: («Inicio · Nv 1 a 45», «Volverte Arquero…»). */
    val tramos: List<Pair<String, String>>,
    val notaDeAtributos: String,
    /** Los atributos al llegar a cada nivel, en el orden de [ATRIBUTOS_DE_LA_FICHA]. */
    val atributos: List<MetaDeNivel>,
    val habilidades: List<TramoDeHabilidades>,
    val equipo: List<FaseDeLaFicha>,
    val notaDelEquipo: String,
)

val ATRIBUTOS_DE_LA_FICHA: List<String> = roidle.nucleo.Atributos.NOMBRES_DEL_JUEGO

@Immutable data class MetaDeNivel(val nivel: Int, val valores: List<Int>)

/** Las habilidades que se aprenden seguidas en la misma clase, en el orden en que la app las aprende. */
@Immutable data class TramoDeHabilidades(val titulo: String, val pasos: List<PasoDeHabilidad>)

/** Un paso: hasta qué nivel sube la habilidad y por qué (lo que dice la wiki; vacío en las hechas para él). */
@Immutable data class PasoDeHabilidad(val numero: Int, val nombre: String, val nivel: Int, val porque: String)

@Immutable data class FaseDeLaFicha(val nombre: String, val desde: Int, val hasta: Int, val piezas: List<PiezaDeLaFicha>)

/** Quién tiene una pieza o cómo se consigue, por su color: la tiene alguien tuyo, se compra, cae de monstruos u otra cosa. */
enum class ComoSeConsigue { LA_TIENE, TIENDA, CAE, OTRA }

@Immutable data class PiezaDeLaFicha(
    val id: Int,
    /** «Arma», «Carta · Armadura». */
    val ranura: String,
    val nombre: String,
    val estado: String,
    val como: ComoSeConsigue,
    val porque: String,
    /** Lo que se ve al tocarla: lo que da, las alternativas, dónde se compra y dónde cae. */
    val detalles: List<String>,
    /** Para «Buscar dónde cae» en Mapas; null si no cae de monstruos comunes. */
    val buscar: ObjetoBuscable?,
)

/** Los tiers de una build por dentro (v1.298): por qué está donde está. */
@Immutable data class TiersDeLaFicha(
    val lineas: List<LineaDeTier>,
    /** Sola, por etapas: («10–30», «S»). */
    val etapas: List<Pair<String, String>>,
    val mejoresGrupos: List<String>,
    /** Con otros supuestos (v1.300): si es firme o depende, y el tier con cada variante. */
    val supuestos: List<LineaDeSupuesto>,
    val nota: String,
)

@Immutable data class LineaDeTier(val tier: String, val texto: String)
@Immutable data class LineaDeSupuesto(val texto: String, val firme: Boolean)
