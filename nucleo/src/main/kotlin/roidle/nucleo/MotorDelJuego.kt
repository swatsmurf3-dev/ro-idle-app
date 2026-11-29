package roidle.nucleo

import org.json.JSONObject
import kotlin.math.max

/**
 * Lo que la wiki no publica y el motor del propio juego sí (v1.188; `herramientas/datos-del-motor.py` → juego.json `clasesMotor`), por
 * clase: el bono de atributos de cada nivel de clase, la EXP de cada nivel de clase y el HP y el SP base de cada nivel de base.
 *
 * El bono es la tabla clásica (idéntica en las 46 clases): el ejemplo de la guía «Como funciona o dano» —un Espadachín de nivel de clase
 * 10 pega 46, crítico 115 y acierta el 83 %— sale exacto con STR +1 y DEX +1 de esa tabla. Lo que el servidor manda de un personaje
 * conectado ya lo trae («STR extra»…); esto es para lo que se proyecta (la ruta, otro nivel, el análisis de builds).
 */
class ClaseMotor(val nombre: String, val nivelMax: Int, val trans: Boolean, private val bono: List<IntArray>, val expClase: List<Long>,
                 private val hpBase: List<Int>, private val spBase: List<Int>) {
    /** El bono de atributos en el nivel de clase [nivelClase] (la suma de todos los niveles hasta ese). */
    fun bonoEn(nivelClase: Int): Atributos {
        val s = IntArray(6)
        for (b in bono) if (b[0] <= nivelClase) s[b[1].coerceIn(0, 5)] += b[2]
        return Atributos(s[0], s[1], s[2], s[3], s[4], s[5])
    }

    /** HP y SP base del nivel de base [nivel] (sin VIT, INT, transclase ni equipo); null sin dato. */
    fun hpBaseEn(nivel: Int): Int? = hpBase.getOrNull(nivel.coerceIn(1, 99) - 1)
    fun spBaseEn(nivel: Int): Int? = spBase.getOrNull(nivel.coerceIn(1, 99) - 1)

    /** EXP para pasar del nivel de clase [nivel] al siguiente; null en el máximo o sin dato. */
    fun expParaSubir(nivel: Int): Long? = if (nivel >= nivelMax) null else expClase.getOrNull(nivel - 1)?.takeIf { it in 1 until 999_999_999 }

    companion object {
        fun leer(nombre: String, o: JSONObject): ClaseMotor {
            fun enteros(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optInt(it) } } ?: emptyList()
            val bono = o.optJSONArray("bono")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONArray(it) }.map { intArrayOf(it.optInt(0), it.optInt(1), it.optInt(2)) } } ?: emptyList()
            val exp = o.optJSONArray("expC")?.let { a -> (0 until a.length()).map { a.optLong(it) } } ?: emptyList()
            return ClaseMotor(nombre, o.optInt("max", 50), o.optInt("trans") == 1, bono, exp, enteros("hp"), enteros("sp"))
        }
    }
}

object ClasesDelMotor {
    /** Las clases del motor del juego por nombre (Novice, Priest, High_Priest…); la pone [DatosDelJuego] al leer juego.json. */
    @Volatile var tabla: Map<String, ClaseMotor> = emptyMap()

    /** Los nombres de la app que el motor escribe de otra forma. */
    private val EQUIVALENTES = mapOf("SuperNovice" to "Supernovice", "StarGladiator" to "Star_Gladiator", "SoulLinker" to "Soul_Linker")

    fun de(clase: String?): ClaseMotor? = clase?.let { tabla[it] ?: tabla[EQUIVALENTES[it] ?: it] }

    /** El nombre de la transclase de [clase] (Priest → High_Priest, Acolyte → Acolyte_High); null si no tiene. */
    fun trans(clase: String): String? = TRANS[clase]?.takeIf { de(it) != null }

    private val TRANS = mapOf("Novice" to "Novice_High", "Swordman" to "Swordman_High", "Mage" to "Mage_High", "Archer" to "Archer_High",
        "Acolyte" to "Acolyte_High", "Merchant" to "Merchant_High", "Thief" to "Thief_High", "Knight" to "Lord_Knight", "Priest" to "High_Priest",
        "Wizard" to "High_Wizard", "Blacksmith" to "Whitesmith", "Hunter" to "Sniper", "Assassin" to "Assassin_Cross", "Crusader" to "Paladin",
        "Monk" to "Champion", "Sage" to "Professor", "Rogue" to "Stalker", "Alchemist" to "Creator", "Bard" to "Clown", "Dancer" to "Gypsy")

    /** El bono de atributos de [clase] en [nivelClase] (cero sin dato). */
    fun bono(clase: String?, nivelClase: Int): Atributos = de(clase)?.bonoEn(nivelClase) ?: Atributos(0, 0, 0, 0, 0, 0)

    /**
     * HP máximo pre-renovación como lo calcula el motor: HP base del nivel × (1 + VIT/100), × 1,25 en transclase («As classes T têm 25%
     * a mais de HP e SP máximos»), más el HP fijo del equipo, por el % del equipo. Null sin la tabla de esa clase.
     */
    fun hp(clase: String?, nivel: Int, vit: Int, trans: Boolean = false, fijo: Int = 0, pct: Int = 0): Int? {
        val c = de(clase) ?: return null
        val base = c.hpBaseEn(nivel) ?: return null
        val conVit = base * (100 + max(1, vit)) / 100
        val t = if (trans || c.trans) conVit * 125 / 100 else conVit
        return max(1, (t + fijo) * (100 + pct) / 100)
    }

    /** SP máximo, igual con la INT. */
    fun sp(clase: String?, nivel: Int, int: Int, trans: Boolean = false, fijo: Int = 0, pct: Int = 0): Int? {
        val c = de(clase) ?: return null
        val base = c.spBaseEn(nivel) ?: return null
        val conInt = base * (100 + max(1, int)) / 100
        val t = if (trans || c.trans) conInt * 125 / 100 else conInt
        return max(1, (t + fijo) * (100 + pct) / 100)
    }

    fun leerTodas(o: JSONObject?): Map<String, ClaseMotor> = o?.keys()?.asSequence()?.associateWith { ClaseMotor.leer(it, o.getJSONObject(it)) } ?: emptyMap()
}
