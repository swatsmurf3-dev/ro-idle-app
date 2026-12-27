package roidle.app

import roidle.caza.Almacenes

/**
 * Los interruptores de Ajustes › Lo que hace solo (antes Bot › Lo que hace la app) y «Todo automático» (v1.204): cómo se aplican y qué hace cada uno.
 *
 * Están en un solo lugar de la pantalla. Antes había otra copia en la rueda › Más ajustes › Ajustes del autopiloto (con otros nombres y
 * el modo repetido) y en Bot el interruptor «Elegir mapa y pociones» era el mismo modo que el control de abajo. Con ese interruptor
 * apagado («Me pregunta») la compra y el refino, ponerse lo de la mochila, encajar cartas y la praça de la principal se frenaban sin
 * decirlo, aunque su interruptor siguiera encendido: parecía que había que apagar o encender todo en los dos lados.
 *
 * Ahora cada interruptor manda solo en lo suyo, con cualquier modo, y se aplica en el momento a todas las cuentas conectadas. El modo
 * (Apagado · Me pregunta · Automático) decide solo el mapa, las pociones y las habilidades.
 */
object LoQueHaceLaApp {
    /**
     * Los interruptores que enciende «Todo automático», en el orden de la pantalla (v1.223: «Farmear el equipo» va aparte: cuesta EXP; v1.275,
     * «Hacer las misiones solas»; v1.279, «Subirse al Peco Peco»; v1.341, «Pociones de velocidad de ataque»).
     */
    val CLAVES = listOf("equipo", "armazem", "culinaria", "velocidad", "montura", "album", "codex", "pracas", "monedas", "torre", "misiones", "pase", "cartas")

    fun encendida(c: Almacenes, clave: String): Boolean = when (clave) {
        "equipo" -> Autopiloto.progresionEquipo
        "armazem" -> Preferencias.armazemAutomatico(c)
        "culinaria" -> Preferencias.culinariaAutomatica(c)
        "velocidad" -> Preferencias.velocidadAutomatica(c)
        "montura" -> Preferencias.montarSolo(c)
        "album" -> Preferencias.albumAutomatico(c)
        "codex" -> Preferencias.codexAutomatico(c)
        "pracas" -> Preferencias.usarPracas(c)
        "monedas" -> Preferencias.usarMonedas(c)
        "torre" -> Preferencias.usarTorre(c)
        "misiones" -> Preferencias.misionesSolas(c)
        "pase" -> Preferencias.paseActivo(c)
        "cartas" -> Preferencias.farmearCartas(c)
        "farmeo" -> Preferencias.farmearEquipo(c)
        else -> false
    }

    /** El nombre de [clave], como en Ajustes. */
    fun nombre(clave: String): String = if (clave == "torre") "Subir la Torre sin Fin (gratis)" else roidle.nucleo.LoQueHaceCadaUno.texto(clave)

    /** Enciende o apaga [clave], lo guarda y lo aplica ya en lo que esté conectado (las praças las revisa el reloj cada segundo). */
    fun cambiar(c: Almacenes, clave: String, encender: Boolean) = cambiar(c, mapOf(clave to encender))

    /** Varios a la vez. Primero se guarda todo y después se aplica: el pase y el farmeo de cartas se miran uno al otro al apagarse. */
    fun cambiar(c: Almacenes, cuales: Map<String, Boolean>) {
        cuales.forEach { (clave, encender) -> guardar(c, clave, encender) }
        cuales.forEach { (clave, encender) -> aplicar(clave, encender) }
    }

    /**
     * «Todo automático»: encendido, el modo en Automático, el mapa sin fijar y todo encendido; apagado, el modo en «Me pregunta» (el
     * mapa, las pociones y las habilidades te los propone con «Hazlo») y todo apagado.
     */
    fun todo(c: Almacenes, encender: Boolean) {
        Autopiloto.modo = if (encender) Autopiloto.Modo.AUTO else Autopiloto.Modo.CONFIRMAR
        if (encender) Autopiloto.mapaFijado = null
        // «Farmear el equipo» (v1.223) no se enciende con todo, pero sí se apaga: «Todo apagado» deja todo apagado.
        cambiar(c, (if (encender) CLAVES else CLAVES + "farmeo").associateWith { encender })
    }

    private fun guardar(c: Almacenes, clave: String, encender: Boolean) {
        when (clave) {
            // Con el equipo se guarda también el modo (van juntos en las preferencias del autopiloto): «Todo automático» lo cambia antes.
            "equipo" -> { Autopiloto.progresionEquipo = encender; Preferencias.guardarAutopiloto(c) }
            "armazem" -> Preferencias.guardarArmazemAutomatico(c, encender)
            "culinaria" -> Preferencias.guardarCulinariaAutomatica(c, encender)
            "velocidad" -> Preferencias.guardarVelocidadAutomatica(c, encender)
            "montura" -> Preferencias.guardarMontarSolo(c, encender)
            "album" -> Preferencias.guardarAlbumAutomatico(c, encender)
            "codex" -> Preferencias.guardarCodexAutomatico(c, encender)
            "pracas" -> Preferencias.guardarUsarPracas(c, encender)
            "monedas" -> Preferencias.guardarUsarMonedas(c, encender)
            "torre" -> Preferencias.guardarUsarTorre(c, encender)
            "misiones" -> Preferencias.guardarMisionesSolas(c, encender)
            "pase" -> Preferencias.guardarPaseActivo(c, encender)
            "cartas" -> Preferencias.guardarFarmearCartas(c, encender)
            "farmeo" -> Preferencias.guardarFarmearEquipo(c, encender)
        }
    }

    private fun aplicar(clave: String, encender: Boolean) {
        when (clave) {
            "album" -> Caza.aplicarAlbum(encender)
            "codex" -> Caza.aplicarCodex(encender)
            "pase" -> Caza.aplicarPaseYa()
            "cartas" -> Caza.aplicarCartasYa()
            "farmeo" -> Caza.aplicarEquipoYa()
            // Apagada, quien va de camino a la Torre vuelve a cazar ya; quien está adentro termina la subida.
            "torre" -> Caza.aplicarTorre(encender)
            // Apagado, lo que el piloto tomó solo sale de su cola (lo que elegiste tú sigue); encendido, vuelve a tomar en la próxima vuelta.
            "misiones" -> Caza.aplicarMisionesSolas(encender)
            // Las reglas de venta dejan de guardar (o vuelven a guardar) lo de la cocina en el momento; las sesiones dejan de comer y de
            // cocinar (o empiezan) ya.
            "culinaria" -> { Registro.culinariaActiva = encender; Caza.aplicarCulinariaYa() }
            // Apagadas, las sesiones dejan de tomarlas y las reglas de venta de guardarlas ya.
            "velocidad" -> { if (!encender) Registro.velocidades.clear(); Caza.aplicarVelocidadYa() }
            // El equipo, el armazém, las praças, las Monedas de MVP y el Peco Peco se leen en vivo en cada revisión.
        }
    }

    // ── Qué hace cada uno (la ayuda de cada uno en Ajustes › Lo que hace solo) ──────────────────────────────────────────────

    const val EXPLICA_MODO = "Automático cambia de mapa cuando conviene (como mucho cada 30 min, o cada 10 si otro mapa rinde al menos un " +
        "50 % más; antes si alguien del grupo no puede entrar o si ahí se muere seguido), elige la poción y el umbral más baratos que lo mantienen a salvo y reparte papeles y " +
        "habilidades según el monstruo. «Me pregunta» calcula lo mismo cada 3 min y te deja cada cambio con «Hazlo». Apagado no cambia " +
        "nada de eso. Quien juega por su cuenta elige su mapa con el mismo modo, para él solo (con «Me pregunta» o apagado, te lo " +
        "propone en su ficha con «Ir»). Mientras el farmeo del equipo, el de cartas, el pase o el piloto de misiones cazan algo, ellos " +
        "eligen el mapa (también el de quien juega por su cuenta, salvo que le fijes uno). Los interruptores de abajo no dependen del modo."

    /** «Cómo caza el grupo» (v1.375): en grupo o «Farmear por mi cuenta», para todo lo que caza. */
    const val EXPLICA_COMO_CAZA = "Vale para todo lo que caza el grupo: la EXP y el zeny (en el mapa que elige el autopiloto), las piezas del equipo, las " +
        "cartas, el Pase de Batalla y las misiones. «En grupo»: van todos juntos, con quien lleva el grupo. «Farmear por mi cuenta»: en el " +
        "mismo mapa y canal, cada uno caza su propia zona, siempre; quien lleva el grupo no se separa y el que solo apoya va con él. Así " +
        "matan más monstruos por hora y caen más objetos; la EXP puede subir o bajar, según tu grupo (se pierde el bono por matar entre " +
        "varios). El mapa se elige por cómo le va a cada uno solo: donde a alguien lo pueden matar, solo si no hay otro, y donde gastaría " +
        "muchas pociones, cuenta menos. La app no manda a nadie de vuelta con quien lleva el grupo: si mueren seguido, cambia de mapa o de " +
        "monstruo (en una misión no puede: el mapa es el de la misión). Recogen todos: con la «Bolsa común», lo de cada monstruo va por turnos " +
        "entre los del grupo."

    const val EXPLICA_EQUIPO = "Completa cada ranura según la fase de su build (cascos, armadura, escudo, capa, calzado y los dos " +
        "accesorios): se pone lo que ya tenga, compra en la plaza de Prontera lo que falte (varias piezas en un viaje, sin tocar la " +
        "reserva) y lo que cae de monstruos queda de objetivo. Compara con el equipo del Eden: si la pieza de la tienda refinada con " +
        "pasos seguros le gana, la refina y se la pone. Encaja las cartas que pide la build en las piezas de la build que lleva, también en las " +
        "de paso: al cambiarlas por otra mejor quedan en la mochila con su carta, porque encajada no sale sola (la saca el NPC Quitar Cartas de " +
        "Prontera: 100.000 z por intento, y falla la mitad de las veces; la app no lo usa). La carta que todavía no tiene dónde ir " +
        "espera en la mochila. La del arma que ya no va a cambiar la elige el motor (salvo con «Solo la build»): la común que más EXP por hora le " +
        "da en sus mapas; una que da mucho menos que la mejor no la encaja. Refina con el NPC Refinado " +
        "de Prontera hasta +10 (o hasta el límite que elijas en el detalle de cada pieza) con materiales que ya tengas: arriba de +4 en " +
        "armadura o de +7/+6/+5/+4 en arma puede fallar y bajar un nivel, nunca se rompe. Va a la forja cuando junta los minerales de " +
        "«Mínimo de minerales para ir a la forja» (los de la mochila y los que guarda en el almacén; 5 brutos cuentan como 1) y el zeny le " +
        "alcanza sin tocar la reserva; en un solo viaje los trae de la Kafra, purifica los brutos con el NPC Purificar Mineral y refina pieza " +
        "tras pieza todo lo que alcance. Con un mínimo alto, deja encendido «Guardar en el almacén de la Kafra»: si no, los lleva todos encima. " +
        "El refino arriesgado va primero al arma y a lo que su build deja hasta el final (lo que cambia en una fase siguiente, después); " +
        "con «Refino: todo por igual», a la pieza de menor refino. " +
        "Con «Lo que rinda más» también compra en la plaza y farmea lo de fuera de la build que rinde claramente más (un punto de DEF o el " +
        "10 % más que lo de la build en esa ranura, con lo que vale cada bono para él medido con el motor); con «Solo la build», se pone, compra y " +
        "farmea solo lo suyo: lo de fuera que ya tenga va solo en un lugar vacío, y lo del Edén mientras ahí no lleve nada de la build (el arma del " +
        "Edén, si rinde más). Una pieza que quitó para ponerle otra no vuelve en 24 horas, y un arma se cambia por lo que rinde en los mapas de su " +
        "nivel, no solo en el de ahora. " +
        "Lo que es solo para clases trascendidas y le rendirá más que lo que lleva lo guarda en la mochila para cuando renazca (de cada lugar, la mejor). " +
        "Reserva por cuenta: la mayor entre la reserva configurada (Límites ›) y el 25 % del saldo. Va con cualquier modo. Apagado, no " +
        "compra, no refina, no encaja ni se pone nada solo."

    /** «Mínimo de minerales para ir a la forja» (v1.383): qué significa el que elegiste. */
    const val MINIMO_DE_MINERALES = "Mínimo de minerales para ir a la forja"
    fun explicaMinimo(n: Int): String = (n / 2).let { "Para $it intento${if (it == 1) "" else "s"}" } + " de Elunium u Oridecon. 5 brutos cuentan como 1."

    const val EXPLICA_ARMAZEM = "Con la mochila al 60 % o más y lo que se puede guardar pesando el 10 % o más, el personaje viaja " +
        "gratis a la Kafra de Prontera, abre «Usar el almacén» (el de la cuenta, nunca el de la familia) y guarda de una vez: el refino " +
        "que sobra (en la mochila quedan 10 de cada material que usa la forja y 10 de su mineral bruto; lo que la forja no usa va " +
        "entero) y lo que guardas sin usarlo (lo de «Reglas de venta» y lo que el NPC no compra). Nunca guarda lo que se vende, lo " +
        "puesto, lo de su build, lo que se pondrá al renacer, lo que usa su bot, la munición, las cartas que le faltan al álbum ni lo que piden sus misiones. Si a la " +
        "forja le falta material y en el almacén hay, lo trae (el bruto solo si no hay puro) y, si con eso junta el mínimo para ir, sigue a la " +
        "forja, que está al lado. Como mucho cada 30 min y vuelve a su mapa. Apagado, no va."

    const val EXPLICA_CULINARIA = "Cada personaje come las comidas de la Cocina (suben un atributo por 20 min) de los libros 1 a 6 " +
        "y de los atributos que usa su build (sin build, de todos) cuando no tiene ese efecto puesto. Si lleva un kit de cocina, el " +
        "libro de la receta y todos sus ingredientes, cocina hasta tener 2 de cada una con el kit más barato que dé 40 % o más (el " +
        "Fantástico, el último): el kit se gasta al abrir la lista y los ingredientes, salga o no. De lo que usa su bot (las Pociones " +
        "Rojas) cocina solo si le quedan 10. No vende ni guarda en el almacén los kits, los libros, lo que come ni los " +
        "ingredientes de lo que tiene completo; las de 20.000 z o más se venden como siempre. Una comida que no pone su efecto la deja " +
        "30 min; tras 3 quemadas seguidas, 1 h sin cocinar. No hace la quest del chef Charles Orleans (los kits y los libros los " +
        "consigues tú) ni junta ingredientes. Apagado, no come, no cocina y vende según las reglas."

    const val EXPLICA_VELOCIDAD = "Toma la Poción de Concentración (10 % más de velocidad de ataque, desde el nivel 1), la Poción para " +
        "Despertar (15 %, nivel 40; el Monje sí, el Sacerdote y el Bardo no) o la Poción Berserk (20 %, nivel 85; ni Sacerdote, ni Monje, ni Cazador, " +
        "ni Asesino), según su clase, mientras caza en su mapa o adentro de las plazas. Si el juego dice que no la puede tomar, no la compra más. " +
        "Cada 10 min el motor calcula cuál le conviene ahí: lo que sube su EXP y su zeny por hora, menos lo que cuestan 2 por hora. Si ninguna " +
        "lo paga (quien pega con magia, un nivel muy bajo o quien solo apoya), no toma. Las compra en la plaza de Prontera, hasta 8, en el mismo " +
        "viaje de las pociones de HP, con el 20 % de lo que le sobra de la reserva como mucho; si se queda sin ninguna va solo por ellas, " +
        "cada 2 h como mucho. Toma también las que le caen, si le sirven, y esas no las vende. Duran 30 min, también si muere; espera al " +
        "menos 10 min entre una y otra. Apagado, no compra ni toma, y las que lleve se venden según las reglas."

    const val EXPLICA_MONTURA = "Para el Caballero, el Cruzado, el Lord Caballero y el Paladín. El Peco Peco no se alquila: viene con " +
        "la habilidad Montar Peco Peco (pide Aguante 1) y se sube gratis, como con el botón «Montar» de la mochila del juego. Montado carga " +
        "1.000 más y camina más rápido; con lanza, la Maestría de Lanza da 5 por nivel y al mediano le pega como al grande; Blandir Lanza " +
        "solo sale así. Pero el golpe tarda un 50 % más, 10 % menos por nivel de Maestría de Caballería. Por eso se sube solo con la " +
        "Maestría de Caballería 5 (pega igual que a pie) o si su bot usa Blandir Lanza; con el bot cazando, fuera de la plaza, la Torre y " +
        "los demás viajes, y nunca cuando va a renacer (el juego pide bajarse). Si no sube, lo pide otra vez a los 10, 20 y 40 min y luego " +
        "cada hora. Apagado, no se sube; si ya va montado, sigue montado."

    const val EXPLICA_ALBUM = "Cada cuenta registra en su álbum 1 copia de cada carta común que todavía no tenga (sale de la mochila y " +
        "no vuelve; el bono vale para todos los personajes de esa cuenta, para siempre) y reclama los premios de los hitos. Las que pide " +
        "la build de ese personaje, a su nivel o más adelante, no se registran: son para su equipo. «Comprar y refinar equipo» las encaja en lo " +
        "que lleva y, si todavía no tiene dónde, esperan en la mochila (la app dice por qué). De esas solo se registra la copia que sobra. Las de " +
        "MVP y mini jefe nunca las gasta: te avisa y las registras tú."

    const val EXPLICA_CODEX = "Cada 20 min, cada personaje abre su Codex y gasta los puntos que ganó en los atributos que sirven a su " +
        "papel: el que pega con armas, Ataque físico y Velocidad de ataque; el de magia, Ataque mágico, Reducción de recarga y SP " +
        "máximo; el tanque, HP máximo y Defensa física; el de apoyo, SP y HP máximos, defensas y Reducción de recarga. Reparte entre " +
        "esos atributos (cada nivel cuesta más que el anterior) y, si el que más conviene cuesta más de lo que tiene, guarda los " +
        "puntos. Lo gastado no se recupera."

    const val EXPLICA_PRACAS = "Cuando un personaje tiene tiempo libre hoy en su Plaza de EXP (primero) o en la de Zeny, va solo (cada " +
        "uno a la suya: el grupo no puede entrar), caza adentro hasta que el servidor termine su tiempo y vuelve a su mapa; los demás " +
        "siguen cazando. Con el piloto de misiones cazando, va igual y la misión sigue al volver; solo una prueba de cambio de clase va " +
        "primero. Cuando se acaba el tiempo de hoy y el personaje tiene Boletos de la Plaza de EXP (los de la Tienda de Campanas llegan " +
        "por el correo), entra con uno: 30 minutos más, hasta 2 por día. Nunca compra boletos con dinero real. Un apoyo puro va solo si es de la línea " +
        "del Acólito (a la de no muertos, curando como ataque). Al apagarlo, quien está en la fila la deja; quien ya está adentro " +
        "termina su tiempo."

    const val EXPLICA_MONEDAS = "Cuando un personaje tiene una Moneda de MVP en la mochila, la app mira los 5 MVP de la semana (los de la " +
        "Plaza de MVP; cambian los lunes) y calcula con el motor de combate a cuál le gana más fácil. Va solo con uno que el juego indica " +
        "para su nivel (70, o el nivel que abre el mapa de ese MVP), nunca con uno al que sus ataques no hieren (los de elemento " +
        "Fantasma con golpe neutro) o al que casi no le acierta, ni con uno que ya le ganó en la Sala (o uno más difícil que ese) " +
        "hasta subir 5 niveles; con menos nivel, solo si lo vence hasta con su fuerza del campo. Si esta semana ninguno sirve, guarda la moneda (no vence) y lo dice. Para ir pausa el bot, " +
        "viaja a Prontera, usa la moneda, elige ese MVP en el menú del juego (si el menú no lo ofrece, cancela y la moneda queda), " +
        "pelea en su arena con el bot hasta 30 minutos y vuelve a su mapa. Lleva al menos 20 pociones y munición para la pelea. Si " +
        "muere adentro, sale: nunca paga el millón de zeny por revivir, y nunca compra monedas. Los demás siguen cazando. Apagado, " +
        "guarda las monedas."

    const val EXPLICA_TORRE = "Una vez por día sube la Torre sin Fin con la entrada gratis de tus 4 personajes (vuelve a medianoche de " +
        "Brasilia; si el juego vuelve a darla por semana, una vez por semana). Tienen que estar " +
        "los 4 cazando en la app, en un grupo de exactamente 4 con uno de ellos de líder, con nivel 50 o más y de 4 líneas de clase " +
        "distintas (Caballero y Lord Caballero cuentan como la misma): con «Cada uno por su cuenta», o con alguno de los 4 jugando por su " +
        "cuenta, no hay grupo de 4 y no sube (debajo lo dice). El líder lo revisa cada hora; si se puede, los 4 pausan el bot, viajan con " +
        "el Guardián de la Torre a Alberta y el líder la inicia con nivel de amenaza 0 desde el piso 1. Cada uno acepta solo si la " +
        "confirmación dice gratis y 0 zeny, y entra con la gratis: nunca usa tickets ni la entrada por zeny, ni paga niveles de amenaza " +
        "ni saltos de piso. Adentro caza el bot (sin " +
        "monstruos ignorados: el piso se pasa matándolos a todos) y quien cae espera a que lo levanten o termine el piso. Al salir " +
        "reclama los premios de los hitos y el Cofre de la Cumbre y vuelve a su mapa. La subida dura hasta 1 h 30 min: no empieza de 06:00 a " +
        "09:00 (Brasilia), porque la entrada cierra a las 07:30 por el Server Save. Apagado, no va; quien va de camino vuelve a cazar y quien " +
        "ya está adentro termina la subida."

    const val EXPLICA_MISIONES = "El piloto de misiones toma solo lo que puede hacer, detrás de lo que elijas tú: el paso de la Historia " +
        "(y el del Prólogo), los contratos del Tablón hasta llenar sus cupos (los que se entregan ya y los del mapa donde caza, primero; " +
        "también los que aceptaste en el juego), las misiones de habilidad de su clase y las páginas del Álbum de Memorias. Solo lo que puede " +
        "hacer: el mapa abre para su nivel (con el grupo, para el de menor nivel) y lo que piden entregar ya lo tiene, está en el almacén, lo " +
        "vende una tienda o cae en un mapa abierto. Cuando no le queda otra cosa que cazar, hace de relleno la Jornada de Midgard, un mapa a la " +
        "vez (primero el mapa donde caza; si no, el de más nivel que abre para su nivel y se caza sin riesgo; nunca contra un MVP) y, sin " +
        "Jornada que hacer, repite los contratos de cazar que ya entregaste y el juego deja aceptar de nuevo. Lo de relleno cede al pase y " +
        "al farmeo del equipo (van antes); las cartas van aparte, después de las misiones. Si muere dos veces en una hora en ese mapa, o " +
        "en media hora no avanza nada, deja ese mapa 6 h y sigue con otro. Nunca un contrato que abandonaste ni lo que quitas de su cola " +
        "(vuelve si le das «Hacer»). Si tus misiones " +
        "están en el estilo «Solo objetos», no toca la Historia ni el Prólogo (lo que pones tú con «Hacer la Historia» sí pasa a «Aventura " +
        "completa»). Mientras el piloto caza lo que no es de relleno, él elige el mapa: el farmeo del equipo, el pase y las cartas esperan " +
        "(también los de quien juega por su cuenta). Apagado, lo que tomó solo sale de su cola; lo que elegiste tú, los cursos del Eden y la " +
        "prueba de clase siguen. Con el grupo, lo que se mata en el mismo mapa cuenta para las misiones de todos (y para los cursos del Eden " +
        "de cada uno). Si van juntos o cada uno en su zona, lo eliges en «Cómo caza el grupo», arriba; lo que pide juntar un objeto, cada uno en " +
        "su zona solo con la «Bolsa común»: sin ella, el objeto es de quien más daño le hizo al monstruo y a quien lo junta no le llegaría."

    const val EXPLICA_PASE = "Hace las misiones de matar monstruos del Pase de Batalla de tus personajes. Con el grupo, junta las de " +
        "todos los que van juntos y las hace una por una: primero el monstruo que más personajes necesitan; el grupo va al mapa donde " +
        "más rápido lo matan sin riesgo y el bot caza solo a ese monstruo; cuando nadie lo necesita, sigue con el siguiente. Con «Farmear por " +
        "mi cuenta» en «Cómo caza el grupo», en el mapa de la misión cada uno caza su propia zona, porque en el Pase de " +
        "Batalla la baja de uno le cuenta a todos los del grupo que están en el mismo mapa y canal, vivos y peleando (no hace falta pegarle " +
        "al mismo monstruo). Quien juega " +
        "por su cuenta hace las suyas él solo, en el mapa de su nivel donde más rápido lo mata sin riesgo, si le conviene: si ahí gana " +
        "menos del 40 % de lo que le da su mejor mapa (la EXP y el zeny, a lo que valen en su plan), ese monstruo espera 1 h; sin un mapa " +
        "donde lo cace solo sin riesgo, o si en 20 min ahí no avanza, 6 h. Al terminar o al apagarlo, los monstruos ignorados vuelven a " +
        "como estaban y el modo de arriba elige el mapa otra vez. Los premios que el pase ya liberó los recoge sola mientras caza (como " +
        "«Recoger todos»), esté encendido o no."

    const val EXPLICA_CARTAS = "Busca cartas para tus personajes en este orden: primero, las de la build que le elegiste a cada uno y que ya " +
        "puede llevar (tiene la pieza con ranura), y la que le conviene a su arma; después, las demás de su build, que se guardan hasta tener la " +
        "pieza; y al final, las comunes que le faltan al Álbum de Cartas. Las de su build no se registran en el Álbum: van a su equipo. Si le " +
        "cambias la build a uno, busca las de la nueva. La que no acabaría puesta no la busca: en Objetivos y progresión, «Cartas que busca» dice " +
        "cuáles y por qué no las otras. " +
        "De las que van juntas elige la que más sirve por hora: la probabilidad con las tasas del servidor, cuántos de ese monstruo se matan " +
        "por hora en el mapa más rápido y seguro, y a cuántos les sirve; y no cambia de carta salvo que otra caiga al menos 1,5 veces más rápido. " +
        "Una carta común cae 1 vez de cada 20.000 monstruos: cada una lleva muchas horas, y la de una build que tardaría más de 100 h espera con " +
        "las del Álbum. Las de jefes no las busca. Con el grupo, el grupo va a ese mapa y el bot caza solo a ese monstruo hasta que nadie la necesite " +
        "(con «Farmear por mi cuenta» en «Cómo caza el grupo», cada uno en su zona: con más monstruos por hora caen más). Quien juega por su " +
        "cuenta busca él solo las suyas, en el mapa de su nivel donde más le caen sin riesgo. Va aparte de las misiones: busca cartas cuando no " +
        "hay misiones que cazar, ni las del pase ni las del piloto de misiones (tampoco la Jornada de Midgard); mientras tanto espera."

    const val EXPLICA_FARMEO = "Cada 15 min mira qué piezas de la build le faltan a cada uno y caen de monstruos (las cartas no: " +
        "caen 1 de cada 20.000 y van aparte, en «Farmear cartas»; tampoco lo que solo sueltan los MVP, porque el bot no los ataca) y lleva al grupo al mapa abierto " +
        "para todos donde lo que les cae por hora mejora más su equipo. Solo sale por una pieza que mejora de verdad lo que llevan, y si " +
        "lo que mejora devuelve en 150 h de caza la EXP que cuesta buscarla; esa la busca hasta que cae. Con «En grupo» en «Cómo caza el grupo» van " +
        "todos juntos y cazan solo a los monstruos que las sueltan, con curas y tanque. Con «Farmear por mi cuenta», en el mismo mapa que el " +
        "líder, cada uno caza su propia zona, también solo a esos monstruos (así es en el juego: no van a mapas distintos). " +
        "Recogen todos, con tu regla de botín: con la «Bolsa común», lo de cada monstruo va por turnos entre los del grupo, y con «Quien " +
        "recoge, gana» es de quien más daño le hizo. Que recoja solo quien busca la pieza no sirve: se midió en el juego y, con la recogida de " +
        "los demás apagada o con esos objetos en sus «Objetos ignorados», su turno no le pasa a quien la busca. Con cada uno en su zona y la «Bolsa común», " +
        "si con «Quien recoge, gana» caen claramente más piezas (varios buscando piezas distintas), el botín pasa a esa regla mientras dura: " +
        "lo que cae en la zona de cada uno es suyo (quien no busca nada ahí caza todo el mapa en la suya). El líder nunca se separa y el Sacerdote " +
        "siempre acompaña a alguien: sigue al líder (si el Sacerdote es el líder, se queda con él el tanque). Las salidas cuestan EXP (en mapas fáciles se " +
        "sube mucho menos): por eso «Todo automático» no lo enciende (apagarlo, sí lo apaga). No tienen límite de tiempo: siguen mientras " +
        "a alguien le falte una pieza que caiga en un mapa que sirva (si la buscan varios y le cae a uno, siguen hasta que la tengan todos), y mientras tanto el pase y las cartas esperan. Quien juega por su cuenta busca sus piezas él solo: en el mapa de su nivel donde más le " +
        "caen sin riesgo (al menos una al día; lo que cae es suyo), sin límite de tiempo; " +
        "también antes que su pase y sus cartas. En el mapa de la salida, los que pegan usan solos lo que tengan para subir el botín: la " +
        "Goma de mascar o la Bendición de la Fortuna (+100 %; de a una, porque entre ellas no se suman) y, además, la Bonificación de Drop " +
        "(1 hora) (+15 %, que se suma). También se suma el VIP, y el Evento de Botín del servidor lo multiplica todo. Quien está por ir a " +
        "su plaza no empieza uno antes: adentro de la de EXP no cae nada. Al terminar, todos vuelven a seguir al líder, el botín a tu regla y el autopiloto elige " +
        "el mapa. Lo que cae se lo pone quien le sirve, con sus runas, y lo que sobra se vende. Para salir, el mapa tiene que dar al " +
        "menos una pieza al día entre todos, contando el VIP, el objeto de botín que usarían y el Evento de Botín del servidor (del mapa " +
        "donde ya buscan no salen por eso, ni porque la cuenta del riesgo pase a «arriesgado»: salen cuando cae la pieza, cuando otro mapa rinde claramente más, " +
        "o si alguien muere ahí o no alcanza el zeny para las pociones: ese mapa se deja 6 h); si no, dice cada cuánto le caería cada pieza en el mejor mapa seguro. Con dos grupos, cada uno busca lo suyo a la vez. Apagado, debajo " +
        "dice lo que haría con lo elegido (a dónde, qué busca cada uno y cada cuánto le cae, y cuánta EXP costaría); " +
        "después de cada salida, lo que dejó (lo que cayó y a quién, lo que se puso, las cartas encajadas, la EXP y el zeny)."
}
