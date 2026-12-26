package roidle.nucleo

/**
 * Las clases trascendidas (v1.185, renacimiento automático). Con Base 99 y Job 50 en la 2ª clase de su build, el personaje renace
 * con la Valquiria (Aprendiz T, niveles a 1, el equipo a la mochila) y sigue el camino trascendido de su misma clase: la 1ª clase T
 * (Espadachín T) y la 2ª trascendida (Lorde). El juego lo ofrece en el Marco de Classe («renascimento», «troca-de-classe-t»,
 * «transcendencia»). Para todo lo demás (equipo, tablas, build) una trascendida es su clase base.
 */
object Trascendidas {
    /** Los números del juego de las trascendidas, con su nombre (los ids de la enciclopedia del juego). */
    val CLASES = mapOf(4001 to "Novice_High", 4002 to "Swordman_High", 4003 to "Mage_High", 4004 to "Archer_High", 4005 to "Acolyte_High",
        4006 to "Merchant_High", 4007 to "Thief_High", 4008 to "Lord_Knight", 4009 to "High_Priest", 4010 to "High_Wizard",
        4011 to "Whitesmith", 4012 to "Sniper", 4013 to "Assassin_Cross", 4014 to "Lord_Knight", 4015 to "Paladin", 4016 to "Champion",
        4017 to "Professor", 4018 to "Stalker", 4019 to "Creator", 4020 to "Clown", 4021 to "Gypsy", 4022 to "Paladin")

    /** La clase base de cada trascendida. */
    private val BASE = mapOf("Novice_High" to "Novice", "Swordman_High" to "Swordman", "Mage_High" to "Mage", "Archer_High" to "Archer",
        "Acolyte_High" to "Acolyte", "Merchant_High" to "Merchant", "Thief_High" to "Thief", "Lord_Knight" to "Knight",
        "High_Priest" to "Priest", "High_Wizard" to "Wizard", "Whitesmith" to "Blacksmith", "Sniper" to "Hunter",
        "Assassin_Cross" to "Assassin", "Paladin" to "Crusader", "Champion" to "Monk", "Professor" to "Sage", "Stalker" to "Rogue",
        "Creator" to "Alchemist", "Clown" to "Bard", "Gypsy" to "Dancer")

    /** La clase base de [clase] (ella misma si no es trascendida). */
    fun base(clase: String): String = BASE[clase] ?: clase

    /** ¿[clase] es una trascendida (por su nombre: «Sniper», «Archer_High», «Novice_High»)? */
    fun es(clase: String): Boolean = clase in BASE

    /** La 1ª o 2ª clase trascendida en que se convierte [clase] al renacer (v1.373: «Hunter» → «Sniper»); ella misma si ya lo es, null si no renace. */
    fun de(clase: String): String? = if (es(clase)) clase else BASE.entries.firstOrNull { it.value == clase }?.key

    /**
     * ¿[clase] es trascendida o lo será al renacer? Las que no tienen trascendida en el juego (Superprincipiante, Pistolero, Ninja,
     * Taekwon, Maestro de Taekwon y Vinculador de Almas) no: una pieza solo para trascendidas nunca les sirve.
     */
    fun renace(clase: String): Boolean = clase in BASE || clase in BASE.values

    /** La clase real del número [job] del juego (con las trascendidas por su nombre): la que usa el cambio de clase. */
    fun nombre(job: Int): String? = CLASES[job] ?: SeguirBuild.CLASES[job]

    /**
     * El camino completo de la build: el suyo y, si termina en una 2ª clase con trascendida, el renacimiento (Aprendiz T), la 1ª
     * clase T y la 2ª trascendida. Caballero: … → Knight → Novice_High → Swordman_High → Lord_Knight.
     */
    fun camino(build: Build): List<String> {
        val c = build.camino
        val segunda = c.lastOrNull() ?: return c
        if (c.any { it in BASE }) return c
        val trans = BASE.entries.firstOrNull { it.value == segunda && !it.key.endsWith("_High") }?.key ?: return c
        val primera = c.getOrNull(c.size - 2)?.takeIf { it != "Novice" } ?: return c
        val primeraT = BASE.entries.firstOrNull { it.value == primera && it.key.endsWith("_High") }?.key ?: return c
        return c + listOf("Novice_High", primeraT, trans)
    }
}
