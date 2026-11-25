package roidle.nucleo

/** Observación aislada: el participante no mata mientras sus compañeros matan en otro canal. */
class PruebaCreditoCanal(private val mob: Int) {
    private var base: Map<FormacionDelPase.Contador,Int>? = null
    private var baseEn = 0L
    private var ultimaLecturaEn = 0L
    private var remotasEnLectura = 0
    private var claves = emptySet<FormacionDelPase.Contador>()
    var remotas = 0; private set
    var propias = 0; private set
    var avance = 0; private set
    var lecturas = 0; private set
    var invalida = false; private set
    fun abate(especie: Long, propio: Boolean) {
        if (base == null) return
        if (propio) { propias++; invalida = true }
        else if (especie == mob.toLong()) remotas++
    }
    fun pase(nombre: String, estado: EstadoDelPase, ahora: Long) {
        val muestra = FormacionDelPase.muestra(mapOf(nombre to estado),mob) ?: return
        val anterior = base
        if (anterior == null) {
            claves = FormacionDelPase.activos(muestra)
            if (claves.isEmpty()) { invalida = true; return }
            base = muestra; baseEn = ahora; ultimaLecturaEn = ahora; lecturas = 1
            return
        }
        val cambio = FormacionDelPase.avance(anterior,muestra,claves)
        if (cambio == null) { invalida = true; return }
        avance = cambio.values.sum(); lecturas++; ultimaLecturaEn = ahora; remotasEnLectura = remotas
    }
    fun resultado(ahora: Long): String? = when {
        invalida -> "no concluyente: muestra contaminada o misión cambió"
        base == null -> null
        lecturas >= 2 && ultimaLecturaEn-baseEn >= 60_000 && remotasEnLectura > 0 && avance > 0 && propias == 0 -> "crédito entre canales observado: +$avance con $remotasEnLectura bajas remotas y 0 propias"
        lecturas >= 2 && ultimaLecturaEn-baseEn >= 60_000 && remotasEnLectura >= 10 && avance == 0 -> "no se observó crédito entre canales: $remotasEnLectura bajas remotas y +0"
        else -> null
    }
    fun texto() = "$remotas bajas remotas · $propias propias durante observación · +$avance crédito · $lecturas lecturas"
}
