package roidle.nucleo

/**
 * Los textos de las guías con los nombres que ve quien juega en español (v1.242).
 *
 * Las guías (las builds de juego.json, las calculadas, las trascendidas, las del Pistolero y las de [BuildsClases]) se escribieron con
 * los nombres que usaba la app antes de tener la traducción del propio juego (v1.240): «Ráfaga de Flechas», «Tirachinas», «Crux
 * Divinum», «Pericia con Lanza», «Odalisca», «Bruxo». Al cargarlas, cada nombre viejo de habilidad o de clase pasa al del juego:
 * [HABILIDADES] y [CLASES] dicen de qué habilidad o clase es cada uno, y el nombre sale de `nombresHabilidades` y de `clases[].n` de
 * juego.json (los de la traducción del juego; si cambian allí, las guías los siguen). El artículo de delante cambia con el género del
 * nombre nuevo ([GENERO]: «la Ráfaga de Flechas» → «el Disparo Doble», «del Crux Magnum» → «de la Gran Cruz»; a los que son un verbo,
 * como «Mejorar Concentración», el juego no les pone artículo: «el Concentrar» → «Mejorar Concentración»).
 *
 * Tres abreviaturas se resuelven por la build ([ABREVIADAS]): «Ráfaga» es el Disparo Doble en la del Arquero y la Secuencia Frenética en
 * la del Pistolero; si la build no tiene ninguna de las dos (o tiene las dos), queda como está. En los cálculos del motor, los códigos
 * de habilidad («AC_DOUBLE 10», «habilidades SRECOVERY 4, KYRIE 2») y los monstruos con su número («Senhora Orc (1273)») también
 * pasan al nombre del juego. Y los atributos, como los abrevia el juego ([ATRIBUTOS], v1.251): «STR +2» → «FUE +2», «DEX» → «DES»; y
 * el ataque ([ATAQUE], v1.253): «ATK» → «ATQ», «MATK» → «MATQ».
 *
 * Los nombres de objetos, monstruos y mapas sueltos en el texto («Carta Sapo de Thara», «el Grand Orc») quedan como están: el juego
 * llama a la carta de un monstruo distinto que al monstruo («Carta Rana Thara», «Thara Frog»), y la palabra sola no dice cuál es.
 */
class NombresDelJuego(
    /** Id de habilidad → nombre del juego en español (`nombresHabilidades`). */
    private val habilidades: Map<Int, String>,
    /** Job de la clase → nombre del juego en español (`clases[].n`). */
    private val clases: Map<Int, String>,
    /** El nombre del juego del monstruo de ese número, si se sabe. */
    private val monstruo: (Int) -> String? = { null },
) {
    /** Un cambio en un texto: [articulo] el que tenía delante (null si ninguno), [viejo] → [nuevo]. */
    data class Cambio(val articulo: String?, val viejo: String, val nuevo: String)

    /** Cada nombre que se reconoce → el que queda (los del juego quedan iguales: así no se corrige un pedazo de uno de ellos). */
    private val queda: Map<String, String>
    /** Primera palabra → los nombres que empiezan con ella, del más largo al más corto. */
    private val porPrimera: Map<String, List<String>>

    init {
        val m = HashMap<String, String>()
        for (n in habilidades.values) if (n.isNotBlank()) m[n] = n
        for (n in clases.values) if (n.isNotBlank()) m[n] = n
        for ((viejo, id) in HABILIDADES) { val n = habilidades[id] ?: continue; if (viejo !in m) m[viejo] = n }
        for ((viejo, job) in CLASES) { val n = clases[job] ?: continue; if (viejo !in m) m[viejo] = n }
        for (k in ABREVIADAS.keys) if (k !in m) m[k] = k
        for (k in QUEDAN) m[k] = k
        for ((frase, ids) in FRASES) { val ns = ids.map { habilidades[it] }; if (ns.all { !it.isNullOrBlank() }) m[frase] = ns.joinToString(" y ") }
        queda = m
        porPrimera = m.keys.groupBy { primera(it, 0) }.mapValues { (_, l) -> l.sortedByDescending { it.length } }
    }

    /** [texto] con los nombres del juego. [ids]: las habilidades de la build (para las [ABREVIADAS]). */
    fun corregir(texto: String, ids: Set<Int> = emptySet()): String {
        val partes = buscar(texto, ids)
        if (partes.isEmpty()) return abreviaturas(texto)
        val sb = StringBuilder(texto.length + 16)
        var i = 0
        for (p in partes) { sb.append(texto, i, p.desde); sb.append(p.texto); i = p.hasta }
        sb.append(texto, i, texto.length)
        return abreviaturas(sb.toString())
    }

    /** Lo que [corregir] cambiaría en [texto]. */
    fun cambios(texto: String, ids: Set<Int> = emptySet()): List<Cambio> = buscar(texto, ids).map { it.cambio }

    /**
     * Las [builds] con los textos corregidos: nombre, resumen, cuidados, por qué, equipo, cartas y cálculos, también los de su parte
     * trascendida. Los códigos de habilidad de los cálculos se leen de las listas de habilidades de todas las builds.
     */
    fun corregir(builds: List<Build>): List<Build> {
        val codigos = HashMap<String, Int>()
        fun junta(b: Build) { for (h in b.habilidades) if (h.codigo.isNotBlank()) codigos.putIfAbsent(h.codigo, h.id); b.trascendida?.let(::junta) }
        builds.forEach(::junta)
        // Los cálculos de algunas builds traen solo la parte del código que sigue al prefijo («KYRIE» por «PR_KYRIE»): si es de una sola.
        val sufijos = codigos.entries.groupBy({ it.key.substringAfter('_') }, { it.value }).filterValues { it.toSet().size == 1 }.mapValues { it.value.first() }
        return builds.map { corregir(it, emptySet(), codigos, sufijos) }
    }

    private fun corregir(b: Build, deBase: Set<Int>, codigos: Map<String, Int>, sufijos: Map<String, Int>): Build {
        val ids = deBase + b.habilidades.map { it.id }
        fun t(s: String) = corregir(s, ids)
        fun c(s: String) = monstruos(codigosEn(t(s), codigos, sufijos))
        return b.copy(
            nombre = t(b.nombre), resumen = t(b.resumen),
            equipo = b.equipo.map { it.copy(nombre = t(it.nombre), porque = t(it.porque)) },
            cartas = b.cartas.map { it.copy(porque = t(it.porque)) },
            cuidados = b.cuidados.map(::t), porque = b.porque.map(::t),
            equipoCompleto = b.equipoCompleto.map { f ->
                f.copy(nombre = t(f.nombre), piezas = f.piezas.map { it.copy(porque = t(it.porque)) }, cartas = f.cartas.map { it.copy(porque = t(it.porque)) })
            },
            calculos = b.calculos.map(::c),
            trascendida = b.trascendida?.let { corregir(it, ids, codigos, sufijos) },
        )
    }

    /** «AC_DOUBLE 10» → «Disparo Doble 10»; «habilidades SRECOVERY 4, KYRIE 2» → «habilidades Aumentar Recuperación de SP 4, Kyrie Eleison 2». */
    private fun codigosEn(s: String, codigos: Map<String, Int>, sufijos: Map<String, Int>): String {
        var r = CODIGO.replace(s) { m -> codigos[m.value]?.let { habilidades[it] } ?: m.value }
        r = LISTA_DE_CODIGOS.replace(r) { m ->
            m.groupValues[1] + SUFIJO.replace(m.groupValues[2]) { x -> sufijos[x.groupValues[1]]?.let { habilidades[it] }?.let { it + " " + x.groupValues[2] } ?: x.value }
        }
        return r
    }

    /**
     * «· Senhora Orc (1273) ·» → «· Orc Lady (1273) ·»: el monstruo de los cálculos, por su número; y el mismo nombre más adelante en
     * esa línea («Señora Orc: 1600 de HP»).
     */
    private fun monstruos(s: String): String {
        val cambios = LinkedHashMap<String, String>()
        var r = MONSTRUO.replace(s) { m ->
            m.groupValues[2].toIntOrNull()?.let(monstruo)?.takeIf { it.isNotBlank() }?.let { cambios[m.groupValues[1]] = it; "· $it (${m.groupValues[2]})" } ?: m.value
        }
        for ((viejo, nuevo) in cambios) if (viejo != nuevo && viejo !in nuevo)
            r = Regex("(?<!\\p{L})" + Regex.escape(viejo) + "(?!\\p{L})").replace(r, Regex.escapeReplacement(nuevo))
        return r
    }

    private class Parte(val desde: Int, val hasta: Int, val texto: String, val cambio: Cambio)

    private fun buscar(texto: String, ids: Set<Int>): List<Parte> {
        val partes = ArrayList<Parte>()
        var i = 0
        val n = texto.length
        while (i < n) {
            if (!texto[i].isLetter() || (i > 0 && texto[i - 1].isLetter())) { i++; continue }
            val candidatos = porPrimera[primera(texto, i)]
            val clave = candidatos?.firstOrNull { k -> texto.startsWith(k, i) && (i + k.length >= n || !texto[i + k.length].isLetter()) }
            if (clave == null) { i++; continue }
            val nuevo = ABREVIADAS[clave]?.let { posibles -> posibles.filter { it in ids }.singleOrNull()?.let { habilidades[it] } } ?: queda.getValue(clave)
            var hasta = i + clave.length
            if (nuevo != clave) {
                // Y las que siguen tras «/» con la misma primera parte: «Encantar con Llama/Escarcha/Vendaval/Terremoto» →
                // «Dotar Brasa/Tsunami/Tornado/Terremoto».
                val (lista, fin) = conBarras(texto, clave, nuevo, hasta)
                hasta = fin
                val viejo = texto.substring(i, hasta)
                // El artículo, si no quedó dentro de lo que ya se cambió.
                val a = articuloAntes(texto, i)?.takeIf { it >= (partes.lastOrNull()?.hasta ?: 0) }
                val g = GENERO[nuevo]
                if (a != null && g != null) {
                    val art = texto.substring(a, i - 1)
                    val otro = adaptar(art, g)
                    partes += Parte(a, hasta, if (otro.isEmpty()) lista else "$otro $lista", Cambio(art, viejo, lista))
                } else partes += Parte(i, hasta, lista, Cambio(a?.let { texto.substring(it, i - 1) }, viejo, lista))
            }
            i = hasta
        }
        return partes
    }

    /**
     * [nuevo] y, si a [clave] le siguen desde [desde] «/Palabra» que con su primera parte son otro nombre conocido, esos también, sin
     * repetir lo que tienen en común: «Pericia con Mano Derecha/Izquierda» → «Maestría de Mano Derecha/Izquierda». Con dónde termina.
     */
    private fun conBarras(texto: String, clave: String, nuevo: String, desde: Int): Pair<String, Int> {
        val primeraParte = clave.substringBeforeLast(' ', "")
        if (primeraParte.isEmpty()) return nuevo to desde
        val otros = ArrayList<String>()
        var j = desde
        while (j + 1 < texto.length && texto[j] == '/' && texto[j + 1].isLetter()) {
            var k = j + 1
            while (k < texto.length && texto[k].isLetter()) k++
            otros += queda["$primeraParte ${texto.substring(j + 1, k)}"] ?: break
            j = k
        }
        if (otros.isEmpty()) return nuevo to desde
        val comun = (listOf(nuevo) + otros).reduce { x, y -> x.commonPrefixWith(y) }.let { it.substring(0, it.lastIndexOf(' ') + 1) }
        return nuevo + otros.joinToString("") { "/" + it.removePrefix(comun) } to j
    }

    companion object {
        /**
         * Las abreviaturas de los atributos como las muestra el juego en español (v1.251; su catálogo: «FOR» y «STR» → «FUE», «DEX» →
         * «DES», «SOR» y «LUK» → «SUE»), las mismas de la pantalla de la build. Las guías traían las del inglés y algunas, las del portugués.
         */
        val ATRIBUTOS: Map<String, String> = mapOf("STR" to "FUE", "FOR" to "FUE", "DEX" to "DES", "LUK" to "SUE", "SOR" to "SUE")

        /**
         * El ataque como lo abrevia el juego en español (v1.253; su catálogo: «ATK +%d%%» → «ATQ +%d%%», «MATK +%d» → «MATQ +%d», «Bônus
         * de ATQM» → «Bono de MATQ»). Las guías traían el del inglés y alguna, el del portugués.
         */
        val ATAQUE: Map<String, String> = mapOf("ATK" to "ATQ", "MATK" to "MATQ", "ATQM" to "MATQ")
        private val ABREVIATURAS = ATRIBUTOS + ATAQUE
        private val ABREVIATURA = Regex("(?<![\\p{L}\\p{N}_])(STR|FOR|DEX|LUK|SOR|MATK|ATK|ATQM)(?![\\p{L}\\p{N}_])")

        /** «STR +2», «DEX/AGI», «LUK 99», «+20 de ATK», «MATK +15 %» → «FUE +2», «DES/AGI», «SUE 99», «+20 de ATQ», «MATQ +15 %». */
        fun abreviaturas(s: String): String = if (!ABREVIATURA.containsMatchIn(s)) s else ABREVIATURA.replace(s) { ABREVIATURAS.getValue(it.value) }

        /** Los nombres de habilidad que usaba la app (y algunos en portugués del servidor) → el id de la habilidad. */
        val HABILIDADES: Map<String, Int> = mapOf(
            "Habilidades Básicas" to 1, "Habilidades básicas" to 1, "Maestría en Espada" to 2, "Pericia con Espada" to 2,
            "Pericia en Espada" to 2, "Maestría a Dos Manos" to 3, "Maestría en Dos Manos" to 3, "Pericia con Espada de Dos Manos" to 3,
            "Pericia en Dos Manos" to 3, "Recuperación de HP" to 4, "Vigor" to 8, "Recuperación de SP" to 9, "Llama Reveladora" to 10,
            "Ataque Espiritual" to 11, "Escudo Mágico" to 12, "Espíritus Ancianos" to 13, "Ráfaga Congelante" to 15,
            "Bolas de Fuego" to 17, "Tormenta de Rayos" to 21, "Flagelo del Mal" to 23, "Teletransporte" to 26,
            "Aumentar Agilidad" to 29, "Angelus" to 33, "Cura de estados" to 35, "Aumentar Capacidad de Carga" to 36,
            "Superfaturar" to 38, "Usar Carrito" to 39, "Ojos de Búho" to 43, "Ojos de Águila" to 44, "Concentrar" to 45,
            "Ráfaga de Flechas" to 46, "Ataque Doble" to 48, "Pericia en Esquiva" to 49, "Hurto" to 50, "Escondite" to 51,
            "Envenenar" to 52, "Desintoxicar" to 53, "Resurrección" to 54, "Maestría en Lanza" to 55, "Pericia con Lanza" to 55,
            "Estocada" to 58, "Lanza Bumerangue" to 59, "Rapidez con Dos Manos" to 60, "Impacto de Tyr" to 62, "Montura" to 63,
            "Pericia en Montura" to 64, "Maestría en Maza" to 65, "Pericia con Maza" to 65, "B.S Sacramenti" to 69, "Santuário" to 70,
            "Retardar Veneno" to 71, "Gracia Divina" to 72, "Recuperar Estado" to 72, "Recuperar estado" to 72, "Magnificat" to 74,
            "Esconjurar" to 77, "Columna de Fuego" to 80, "Supernova" to 81, "Lluvia de Meteoros" to 83, "Trueno de Júpiter" to 84,
            "Esfera d'Agua" to 86, "Columna de Piedra" to 90, "Furia de la Tierra" to 91, "Pantano de los Muertos" to 92,
            "Trabajar Hierro" to 94, "Trabajar Acero" to 95, "Puño Firme" to 105, "Encontrar Mineral" to 106,
            "Pericia en Armamento" to 107, "Consertar Armas" to 108, "Resistencia al Fuego" to 109, "Adrenalina Pura" to 111,
            "Manejo Perfecto" to 112, "Fuerza Violenta" to 113, "Amplificar Poder" to 114, "Trampa Resbaladiza" to 115,
            "Trampa Aturdidor" to 116, "Trampa Aturdidora" to 116, "Instalar Trampa" to 117, "Trampa Extenuante" to 118,
            "Trampa Sonífera" to 119, "Trampa Luminosa" to 120, "Instalar Mina" to 122, "Flagelo de las Feras" to 126,
            "Flagelo de las Fieras" to 126, "Adiestrar Ave" to 127, "Garras de Acero" to 128, "Ataque Aéreo" to 129, "Alerta" to 130,
            "Pericia con Mano Derecha" to 132, "Pericia con Mano Izquierda" to 133, "Maestría en Katar" to 134,
            "Pericia con Katar" to 134, "Hojas Destructoras" to 136, "Lâminas Destruidoras" to 136, "Emboscada" to 137,
            "Envenenar Arma" to 138, "Reflejar Veneno" to 139, "Niebla Tóxica" to 140, "Explosión Tóxica" to 141, "Ataque Fatal" to 145,
            "Disparo Violento" to 148, "Patear Arena" to 149, "Lanzar Piedra" to 152, "Caballo-de-Palo" to 153,
            "Grito de Guerra" to 155, "Luz Divina" to 156, "Capa de Energía" to 157, "Manos Ligeros" to 210, "Afanar" to 211,
            "Apuñalar" to 212, "Túnel de Fuga" to 213, "Ataque Sorpresa" to 214, "Quitar Casco" to 218, "Secuestro" to 219,
            "Graffiti" to 220, "Faxina" to 222, "Picardía" to 223, "Extorquir" to 224, "Plágio" to 225, "Maestría en Hacha" to 226,
            "Pericia con Hacha y Espada" to 226, "Investigación de Pociones" to 227, "Preparar Poción" to 228, "Fuego Grego" to 229,
            "Crear Monstruo Planta" to 232, "Crear Esfera Marina" to 233, "Revestir Escudo" to 235, "Revestir Casco" to 237,
            "Despertar Homunculus" to 243, "Vaporizar" to 244, "Resucitar Homunculus" to 247, "Bloqueo" to 249,
            "Guardia automática" to 249, "Castigo Divina" to 250, "Escudo Bumerangue" to 251, "Escudo Reflector" to 252,
            "Crux Divinum" to 253, "Crux Magnum" to 254, "Divina Providencia" to 256, "Aura Sagrada" to 257, "Rapidez con Lanza" to 258,
            "Puño de Hierro" to 259, "Absorver Esferas Espirituales" to 262, "Combo Triple" to 263, "Caer de las Pétalos" to 265,
            "Impacto Psíquico" to 266, "Furia Interior" to 270, "Combo Cuádruple" to 272, "El Último Dragón" to 273,
            "Estudio de Libros" to 274, "Cancelar magia" to 275, "Desconcentrar" to 277, "Deseo Arcano" to 279,
            "Encantar con Llama" to 280, "Encantar con Escarcha" to 281, "Encantar con Geada" to 281, "Encantar con Vendaval" to 282,
            "Encantar con Ventania" to 282, "Encantar con Terremoto" to 283, "Dragonologia" to 284, "Huracán" to 287,
            "Proteger Terreno" to 288, "Calentamiento" to 304, "Bis" to 305, "Banquete de Njord" to 307, "Rufar dos Tambores" to 309,
            "Tambores de Guerra" to 309, "Anel dos Nibelungos" to 310, "Anillo de Nibelungos" to 310, "Hacia el Abismo" to 312,
            "Flecha Melódica" to 316, "Asovio" to 319, "Assovio" to 319, "Silbido" to 319, "Crepúsculo Sangrento" to 320,
            "Crepúsculo Sangriento" to 320, "Maçãs de Idun" to 322, "Lecciones de Danza" to 323, "Tirachinas" to 324,
            "Danza del Vientre" to 325, "Grito" to 326, "Sibilo" to 327, "No Me Abandones" to 328, "Beijo da Sorte" to 329,
            "Beso de la Suerte" to 329, "Danza Gitana" to 330, "Dança Cigana" to 330, "Meditatio" to 363, "Esmagamento Mágico" to 365,
            "Sacrifício del Mártir" to 368, "Golpe de la Palma en Furia" to 370, "Puño del Tigre" to 371, "Combo Aplastante" to 372,
            "Encantar con Veneno Mortal" to 378, "Destruidor de Almas" to 379, "Tiro Necesario" to 382, "Volcán de Flechas" to 394,
            "Perforar en Espiral" to 397, "Ataque Vital" to 399, "Volcán Napalm" to 400, "Impacto Meteoro" to 406, "Carrera" to 411,
            "Postura del Tornado" to 412, "Patada del Tornado" to 413, "Postura de la Patada Voladora" to 414,
            "Postura de la Zancadilla" to 416, "Zancadilla" to 417, "Postura del Contrachute" to 418, "Contrachute" to 419,
            "Cambalhota" to 420, "Patada Aéreo" to 421, "Trégua Rápida" to 422, "Retiro Rápido" to 423, "Adrenalina Concentrada" to 459,
            "Choque Rápido" to 480, "Choque de Carrito" to 485, "Misión Taekwon" to 493, "Rapidez com Uma Mão" to 495,
            "Rapidez con Uma Mão" to 495, "Rapidez con Una Mano" to 495, "Cara o Corona" to 500, "Atirar Moedas" to 501,
            "Atirar Monedas" to 501, "Ataque Triple" to 502, "Ataque Certero" to 503, "Resistencia Final" to 504,
            "Resistência Final" to 504, "Panico del Pistolero" to 505, "Tiro Bombiña" to 508, "Ataque Concentrado" to 509,
            "Reacción en Cadeia" to 511, "Reacción en Cadena" to 511, "Rastrear el Objetivo" to 512, "Desarmar" to 513,
            "Ferir Objetivo" to 514, "Herir Objetivo" to 514, "Ráfaga Certera" to 515, "Ataque Gatling" to 517, "Gatling Fever" to 517,
            "Control de Multidón" to 518, "Control de Multitud" to 518, "Ataque Total" to 519, "Disparo Espalhado" to 520,
            "Mina del Pistolero" to 521, "Pericia con Shuriken" to 522, "Lanzar Shuriken" to 523, "Lanzar Kunai" to 524,
            "Lanzar Huuma" to 525, "Virar Tatami" to 527, "Corte de la Niebla" to 528, "Salto de las Sombras" to 529,
            "Corte de las Sombras" to 530, "Intercambio de Piel" to 531, "Pericia Ninja" to 533, "Pétalos Llameantes" to 534,
            "Escudo de Llamas" to 535, "Lanza Congelante" to 537, "Grande Floco de Nieve" to 539, "Hoja de Viento" to 540,
            "Descarga Elétrica" to 541, "Brisa Cortante" to 542, "Aura Ninja" to 543, "Ataque Mortal" to 544, "Avanzo Ofensivo" to 1001,
            "Submisión" to 1002, "Hojas Aceleradas" to 1003, "Cuchillo Envenenada" to 1004, "Confinamento" to 1005,
            "Explosión Protectora" to 1006, "Flecha Ilusória" to 1009, "Venta Duvidosa" to 1012, "Ganancia" to 1013,
            "Puños Intensos" to 1016
        )

        /** Los nombres de clase en portugués (los del servidor) y los que usaba la app → el job. Sin «Mestre», «Ferreiro», «Sábio» ni
         *  «Arqueiro» sueltos: así se llaman también el NPC del cambio de clase, el del refino, la Pedra do Sábio y monstruos («Orc Arqueiro»). */
        val CLASES: Map<String, Int> = mapOf(
            "Aprendiz" to 0, "Espadachim" to 1, "Noviço" to 4, "Mercador" to 5, "Mercader" to 5, "Gatuno" to 6, "Cavaleiro" to 7, "Bruxo" to 9,
            "Caçador" to 11, "Assassino" to 12, "Templário" to 14, "Monge" to 15, "Arruaceiro" to 17, "Odalisca" to 20, "Super Aprendiz" to 23,
            "Superaprendiz" to 23, "Justiceiro" to 24, "Aprendiz T" to 4001, "Aprendiz T." to 4001, "Espadachim T" to 4002, "Espadachim T." to 4002,
            "Mago T" to 4003, "Arqueiro T" to 4004, "Arqueiro T." to 4004, "Noviço T" to 4005, "Noviço T." to 4005,
            "Mercador T" to 4006, "Mercador T." to 4006, "Gatuno T" to 4007, "Gatuno T." to 4007, "Lorde" to 4008, "Arquimago" to 4010,
            "Mestre-Ferreiro" to 4011, "Atirador de Elite" to 4012, "Algoz" to 4013, "Paladino" to 4015, "Professor" to 4017, "Desordeiro" to 4018,
            "Criador" to 4019, "Menestrel" to 4020, "Cigana" to 4021, "Mestre Taekwon" to 4047, "Gladiador Estelar" to 4047, "Espiritualista" to 4049,
        )

        /**
         * Nombres del juego que empiezan con un nombre viejo de clase y son otra cosa: las tiendas del Mercader (v1.251). Quedan como
         * están: «el Mercader de Herramientas de Geffen» no es el Comerciante.
         */
        val QUEDAN: Set<String> = setOf("Mercader de Herramientas", "Mercader de Flechas", "Mercader de Principiantes", "Mercader Sepulcral")

        /** Abreviaturas que dependen de la build: la habilidad que es, entre las que puede ser (la que tenga la build, si es una sola). */
        val ABREVIADAS: Map<String, List<Int>> = mapOf("Ráfaga" to listOf(46, 515), "Reacción" to listOf(511), "Rastrear" to listOf(512))

        /**
         * Frases «A y B» con un nombre viejo que en el juego es el de otra habilidad: las habilidades que nombran, en orden. «Redención»
         * era la Devoción (255) del Cruzado; en el juego, «Redención» es otra (1014, la del Sacerdote).
         */
        val FRASES: Map<String, List<Int>> = mapOf("Redención y Divina Providencia" to listOf(255, 256))

        /**
         * Género y número de los nombres del juego que pueden quedar detrás de un artículo: «ms», «fs», «mp», «fp»; «v» los que son un
         * verbo (van sin artículo, como en el juego). Solo se usa cuando el nombre cambia: el artículo pasa a este género.
         */
        val GENERO: Map<String, String> = mapOf(
            "Acción Simple" to "fs", "Acción Triple" to "fs", "Acción en Cadena" to "fs", "Acechar" to "v",
            "Aceleración de Lanza" to "fs", "Aceleración de Una Mano" to "fs", "Acorde Potente" to "ms", "Aguante" to "ms",
            "Aprendizaje de Pociones" to "ms", "Arrebatador" to "ms", "Auto Hechizo" to "ms", "Asesino del Desierto" to "ms",
            "Ataque Generalizado" to "ms", "Ataque Musical" to "ms", "Ataque Rápido" to "ms", "Ataque de Arena" to "ms",
            "Aumentar AGI" to "v", "Aumentar Límite de Peso" to "v", "Aumentar Recuperación de HP" to "v",
            "Aumentar Recuperación de SP" to "v", "Azote Bestial" to "ms", "Bailarina" to "fs", "Baile Feo" to "ms",
            "Ballet en Foco" to "ms", "Barrera de Protección" to "fs", "Beso de Diosa" to "ms", "Bomba" to "fs",
            "Bombardeo Feroz" to "ms", "Canción de Cuna" to "fs", "Chiste Congelante" to "ms", "Codicia" to "fs", "Comerciante" to "ms",
            "Congelación" to "fs", "Contraataque" to "ms", "Cruz Sagrada" to "fs", "Cuervo de Acero" to "ms", "Defensor" to "ms",
            "Devoción" to "fs", "Descarga" to "fs", "Descubrimiento de Minerales" to "ms", "Desintoxicación" to "fs",
            "Deslumbrante" to "ms", "Destello de Visión" to "ms", "Disonancia" to "fs", "Disparo Doble" to "ms",
            "Disparo Dominante" to "ms", "Disparo Lacerante" to "ms", "Doble Ataque" to "ms", "Dotar Brasa" to "v",
            "Dotar Terremoto" to "v", "Dotar Tornado" to "v", "Dotar Tsunami" to "v", "Envenenamiento" to "ms",
            "Escudo Bumerán" to "ms", "Escudo Reflectante" to "ms", "Estudio" to "ms", "Evaporización" to "fs",
            "Evasión Mejorada" to "fs", "Exorcizar" to "v", "Explosión Total" to "fs", "Explosión de Llamas" to "fs",
            "Extorsionar" to "v", "Flecha Honda" to "fs", "Flecha de Empuje" to "fs", "Fraseo Armónico" to "ms", "Furia" to "fs",
            "Furia Terrenal" to "fs", "Gitana" to "fs", "Golpe Expansivo" to "ms", "Golpe Fatal" to "ms",
            "Golpe Furioso Cuádruple" to "ms", "Golpe Napalm" to "ms", "Golpe Trifecta Furiosa" to "ms", "Golpe de Alma" to "ms",
            "Golpe de Escudo" to "ms", "Grafiti" to "ms", "Gran Cruz" to "fs", "Guardia" to "fs", "Habilidad Básica" to "fs",
            "Hechicero" to "ms", "Hombre de Arena" to "ms", "Imbuir Veneno Mortal" to "v", "Impacto Oculto" to "ms",
            "Impacto Sónico" to "ms", "Intimidación" to "fs", "Investigación de Armamento" to "fs", "Invocar Homúnculo" to "v",
            "Lanzamiento de Monedas" to "ms", "Lanzamiento de Piedras" to "ms", "Lecciones de Baile" to "fp", "Luz Sagrada" to "fs",
            "Maestría de Caballería" to "fs", "Maestría de Espada" to "fs", "Maestría de Hacha" to "fs", "Maestría de Katar" to "fs",
            "Maestría de Lanza" to "fs", "Maestría de Mano Derecha" to "fs", "Maestría de Mano Izquierda" to "fs",
            "Maestría de Mandoble" to "fs", "Maestría de Maza" to "fs", "Maestría de Ninja" to "fs", "Maestría en Ave de Presa" to "fs",
            "Maestría en Esquivar" to "fs", "Magníficat" to "ms", "Mago T." to "ms", "Mandoble Acelerado" to "ms", "Manzanas de Idun" to "fp",
            "Medicar" to "v", "Meditación" to "fs", "Mejorar Concentración" to "v", "Metralleta en Frenesí" to "fs",
            "Misión de Taekwon" to "fs", "Mina Explosiva" to "fs", "Mina Terrestre" to "fs", "Mina de Pistolero" to "fs",
            "Montar Peco Peco" to "v", "Nomeolvides" to "ms", "Ocultarse" to "v", "Ojo de Buitre" to "ms", "Ojo de Búho" to "ms",
            "Pantano" to "ms", "Paraíso de Mafiosos" to "ms", "Percepción Mental" to "fs", "Perfección de Arma" to "fs",
            "Pico de Tierra" to "ms", "Plagio" to "ms", "Preparación de Pociones" to "fs", "Principiante" to "ms",
            "Propulsión Máxima" to "fs", "Protección Arcana" to "fs", "Providencia" to "fs", "Punteo Clásico" to "ms",
            "Puñalada de Lanza" to "fs", "Puñalada por la Espalda" to "fs", "Puños de Hierro" to "mp", "Recuperación" to "fs",
            "Remate Furioso" to "ms", "Removedor" to "ms", "Reparar Arma" to "v", "Resucitar" to "v",
            "Resurrección de Homúnculo" to "fs", "Revolución Rodante" to "fs", "Ritmo Acústico" to "ms", "Ritmo Lento" to "ms",
            "Robar" to "v", "Robar Moneda" to "v", "Rugido de Batalla" to "ms", "Ráfaga de Adrenalina" to "fs",
            "Ráfaga de Adrenalina Avanzada" to "fs", "Secuencia Frenética" to "fs", "Seguimiento" to "ms", "Servicio para Ti" to "ms",
            "Sobreprecio" to "ms", "Superprincipiante" to "ms", "Sutileza" to "fs", "Tablatura Perfecta" to "fs",
            "Tambor Ensordecedor" to "ms", "Teletransportación" to "fs", "Templado de Piel" to "ms", "Tiro Certero" to "ms",
            "Tormenta de Meteoros" to "fs", "Tormenta de Rayo" to "fs", "Trampa de Drenaje" to "fs", "Trampa de Empuje" to "fs",
            "Trampa de Luz" to "fs", "Trampa de Tobillo" to "fs", "Trueno de Jupitel" to "ms", "Una más" to "fs",
            "Uso de Carreta" to "ms", "Velocidad" to "fs", "Vendaval" to "ms", "Vinculación de Empuñadura" to "fs", "Visión" to "fs",
            "Volcán Flecha" to "ms", "Ángelus" to "ms", "Última Línea" to "fs"
        )

        private val CODIGO = Regex("\\b[A-Z]{2,4}_[A-Z0-9_]+\\b")
        private val LISTA_DE_CODIGOS = Regex("(habilidades )((?:[A-Z][A-Z0-9_]+ \\d+(?:, )?)+)")
        private val SUFIJO = Regex("\\b([A-Z][A-Z0-9_]+) (\\d+)")
        private val MONSTRUO = Regex("· ([^·()]+?) \\((\\d{3,5})\\)")

        /** Los artículos que se cambian con el nombre, de los más largos a los más cortos. */
        private val FORMAS = mapOf(
            "def" to mapOf("ms" to "el", "fs" to "la", "mp" to "los", "fp" to "las"),
            "de" to mapOf("ms" to "del", "fs" to "de la", "mp" to "de los", "fp" to "de las"),
            "a" to mapOf("ms" to "al", "fs" to "a la", "mp" to "a los", "fp" to "a las"),
            "un" to mapOf("ms" to "un", "fs" to "una", "mp" to "unos", "fp" to "unas"),
            "este" to mapOf("ms" to "este", "fs" to "esta", "mp" to "estos", "fp" to "estas"),
            "ese" to mapOf("ms" to "ese", "fs" to "esa", "mp" to "esos", "fp" to "esas"),
        )
        private val TIPO: Map<String, String> = FORMAS.flatMap { (t, f) -> f.values.map { it to t } }.toMap()
        private val ARTICULOS: List<String> = TIPO.keys.sortedByDescending { it.length }
        /** Lo que queda de cada artículo delante de un verbo: nada, «de» o «a». */
        private val SIN_ARTICULO = mapOf("def" to "", "de" to "de", "a" to "a")

        /** La primera palabra de lo que empieza en [i] (las letras seguidas). */
        private fun primera(s: String, i: Int): String {
            var j = i
            while (j < s.length && s[j].isLetter()) j++
            return s.substring(i, j)
        }

        /** Dónde empieza el artículo que está justo antes de [i] (separado por un espacio), o null. */
        private fun articuloAntes(t: String, i: Int): Int? {
            if (i < 2 || t[i - 1] != ' ') return null
            for (a in ARTICULOS) {
                val s = i - 1 - a.length
                if (s < 0 || !t.regionMatches(s, a, 0, a.length, ignoreCase = true)) continue
                if (s > 0 && t[s - 1].isLetter()) continue
                return s
            }
            return null
        }

        /** [art] en el género [g], con la mayúscula si la tenía. */
        private fun adaptar(art: String, g: String): String {
            val tipo = TIPO[art.lowercase()] ?: return art
            val n = (if (g == "v") SIN_ARTICULO[tipo] else null) ?: FORMAS.getValue(tipo)[if (g == "v") "ms" else g] ?: return art
            return if (n.isNotEmpty() && art[0].isUpperCase()) n.replaceFirstChar { it.uppercaseChar() } else n
        }
    }
}
