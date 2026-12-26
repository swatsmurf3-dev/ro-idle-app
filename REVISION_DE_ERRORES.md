# La revisión de errores (cada 6 h)

La hace la sesión de Claude Code «Corrección de errores aplicación», que despierta la tarea programada «RO Idle · buscar y corregir
errores» (a las :26 de 0, 6, 12 y 18 UTC). El procedimiento está en `CLAUDE.md` («La revisión de errores»). Aquí queda hasta dónde llegó,
qué área le toca a la corrida siguiente y lo que vio sin corregir.

## Hasta dónde llegó

- **`main` revisado hasta:** `ed2bef8` (25-dic-2026, la v1.369, subida directo a `main`). Se revisó en la corrida de las 00:26 del 26-dic:
  la v1.366 (el canal con más gente, `1bc18ff`), la v1.368 (los conjuntos medidos con el motor de caza: `ffeb1e6` y el merge del PR #37,
  `063809e`) y la v1.369 (Inicio con lo que hace cada grupo y los hallazgos aparte: `34b8b8b` y `ed2bef8`). Tres errores de ahí, uno de la
  v1.368 y dos de la v1.369, se corrigieron en la v1.370 (con otro igual de la v1.296); lo dudoso quedó en «Sospechas». Antes, `02563a9`
  (25-dic-2026, el merge del PR #35: la v1.360, la v1.364 y la v1.365). Se revisó en la corrida de las 18:26 del 25-dic: la v1.326 (el Taller de la Navidad, PR #27, `14e0b8a`), la v1.360 («Farmear el equipo» con los dos grupos, `44c90b6`),
  la v1.363 (la 1.2.7, PR #36, `7ca038a`), la v1.364 y la v1.365 (las builds con sus conjuntos enteros y los ya refinados: `ea7244a`,
  `c9fbaaa` y `46cb1c1`) y los merges `2f78dc6`, `888fc49`, `9df505c`, `d1cedfb` y `02563a9`. Sin regresiones: las piezas que el NPC no compra
  (`Runas.protegida`: runa Legendaria, rareza 3 o más, o 4 runas) y `ZC_RAGIDLE_TRAVAS` como el cliente (`lerRegrasDeRuna`, «Equipamentos com
  runa lendária», «com 4 runas»); «Solo contraataca» y las especies de `especiesSoRevide`, como `alternarCaca`; la fábrica del Taller
  (`Fabrica.alcanza`, `fabricaAbierta`) como `vistaDaFabrica`; y la v1.360 resuelve una sospecha de la v1.362 (el cambio de salida del plan de
  farmeo, `mejorQue`). La v1.366 (`claude/zealous-pascal-r1dfuy`, «la app entra al canal con más gente») y la v1.359
  (`claude/festive-allen-12mzvb`) son de otras sesiones, sin PR y fuera de `main`; la v1.366 tiene «Pruebas» en rojo. Antes, `06050ae`
  (25-dic-2026, la v1.358, subida directo a `main`), revisado en la corrida de las 12:26 del 25-dic: la v1.352 a la v1.358 (`5ec856b`, `dcdcbee`, `722f2ec`, `78dd916`, `f705110`, `b1d80d5`, `f11c030`, `8f8522c`, `3c52127` y `06050ae`). Dos
  errores de ahí, de la v1.354 y de la v1.356, se corrigieron en la v1.362; lo dudoso quedó en «Sospechas». Las dos pistas de la corrida
  anterior no eran errores: de los guiones de efectos, solo el de la Carta Vagabundo mira lo puesto (`isequipped`, con cuatro cartas), y lo
  que cambia ahí es un hechizo que lanza solo, que la app no cuenta; y el estado 1921 del cliente dice «+15% de drop. Soma com a Bênção da
  Fortuna e a Goma de Mascar», como lo tiene la v1.353 (el texto del +100 % del catálogo no es de ningún objeto del cliente). Antes,
  `b38715f` (25-dic-2026, la v1.351), revisado en la corrida de las 06:26 del 25-dic: la v1.348 (PR #34, «Ver en vivo») y la v1.349 a la
  v1.351, con un error de la v1.348 corregido en la v1.361 (salió como la v1.356). Antes, `e802374` (24-dic-2026, el merge del PR #33). Se
  revisó en la corrida de las 00:26 del 25-dic: la v1.337, la v1.340 a la v1.346 y la 1.2.5 y la 1.2.6 (v1.331 y v1.343). Dos errores de
  ahí, de la v1.337 y de la v1.342, se corrigieron en la v1.347; lo dudoso quedó en «Sospechas». Antes, `6fd0f47` (24-dic-2026, el merge del
  PR #29: la v1.334 y la v1.335), revisado el 24-dic a las 18:26, con su muerte en la Sala de MVP corregida en la v1.339. Antes, `525d67f`
  (23-dic-2026, el merge del PR #26: la v1.325, la 1.2.4). La v1.307 a la v1.310 (la caza sin Android) se revisaron en la corrida de las
  06:26 del 21-dic, sin regresiones; la v1.311 a la v1.314 son de esta revisión. La v1.319 (los días perdidos de la Navidad) se leyó contra
  `premiosDeAntes` y `atrasadosDoRetrato` del cliente, y la v1.325 (el Espíritu de Asesino: Impacto Sónico +75 %, la espera a la mitad)
  contra el motor 287: sin regresiones. La v1.324 (PR #25) es de otra sesión y sigue abierta.
- **Próxima área de la rotación:** 7.
- **Última corrida:** 26-dic-2026, la de las 00:26 UTC (v1.370), con lo nuevo de `main` (la v1.366, la v1.368 y la v1.369) y el área 6
  (las misiones). `main` respetó la v1.367 de esta rama: nada que renumerar. El árbol estaba limpio al empezar (sin `git stash`). Al
  juntar `main`, una prueba de esta rama (`LaCaza3V329Test`) dejaba puesto `MotorDeCaza.viajes` y hacía fallar, solo con toda la caza, la
  `LosConjuntosDeCadaUnoV368Test` de `main`: ahora lo limpia. Antes, la de las 18:26 del 25-dic (v1.367), con lo nuevo de `main` (la v1.326,
  la v1.360 y la v1.363 a la v1.365) y el área 5 (los grupos). Esta vez `main` respetó la v1.361 y la v1.362 (su `ESPECIFICACION.md` dice «Hasta la v1.362 las usa el PR #22»):
  nada que renumerar. La «Copia del cliente del juego» de las 18:52 trajo el cliente 2.0.0-20261225115505, el mismo que la adaptación de
  `main` (la v1.363) ya había bajado directo, con el motor 289 y la nota 1.2.7. Antes, la de las 12:26 (v1.362): lo nuevo de `main` (la
  v1.352 a la v1.358) y el área 4 (el combate).
- **La descripción del PR #22** va por unos 54.500 caracteres de los 65.536 que deja GitHub. Desde la v1.336, las secciones de la
  v1.315 a la v1.322 van resumidas en una lista que remite a su sección de `ESPECIFICACION.md`, desde la v1.362 también las de la
  v1.323, la v1.327 y la v1.328, y desde la v1.370 la de la v1.329. Cuando pase de unos 58.000, se resumen así las siguientes más viejas.

## La rotación

Un área por corrida, además de lo nuevo de `main`. Al terminar la última se vuelve a la 1.

| # | Área | Archivos | Revisada |
|---|---|---|---|
| 1 | La sesión: conexión, mapa y viajes | `Sesion.kt` (hasta `procesar`, la línea 2300) | 24-dic-2026 (v1.339) |
| 2 | La sesión: el vigía, la config y los mandados | `Sesion.kt` (desde `procesar`, la línea 2400) | 25-dic-2026 (v1.347) |
| 3 | El protocolo | `Paquetes`, `Bytes`, `Bot`, `ConfigDelJuego`, `Recogidas`, `Casillas`, `Seguridad`, `VersionDelCliente`, `Catalogo*`, `Traductor` | 25-dic-2026 (v1.361) |
| 4 | El combate | `Combate`, `Medidor`, `AjusteMedido`, `CombateObservado`, `LecturaCombate`, `TelemetriaCombate`, `Riesgo`, `Aguante`, `Municion`, `Buffs` | 25-dic-2026 (v1.362) |
| 5 | Los grupos | `Grupo`, `TusGrupos`, `LoDeCadaUno`, `CadaUno`, `LoQueHaceCadaUno`, `MisionesDelGrupo`, `TiendaEnGrupo`, `BuildsQueVanJuntas` | 25-dic-2026 (v1.367) |
| 6 | Las misiones | `Piloto`, `Misiones`, `PlanDeMisiones`, `MisionesSolas`, `Jornada`, `PaseDeBatalla`, `FormacionDelPase`, `VerificadorDelPase`, `Album` | 26-dic-2026 (v1.370) |
| 7 | El equipo | `EquipoDeBuild`, `DirectorDeEquipo`, `Equipo`, `EquipoDelMapa`, `EfectosDeEquipo`, `Conjuntos`, `Encaje` | 21-dic-2026 (v1.318) |
| 8 | La economía | `Tienda`, `Armazem`, `Despensa`, `Sobrante`, `DeLaMochila`, `Culinaria`, `Botin`, `Recompensas`, `RefinoServidor`, `MandadoDeRefino`, `PlanDeRefino`, `MandadoDePurificacion`, `Fragmentador`, `FragmentosDeCatalizador` | 22-dic-2026 (v1.320) |
| 9 | El personaje | `Roles`, `Habilidades`, `ReglasHabilidades`, `HabilidadesDeCosto`, `Maestrias`, `Actuaciones`, `Perfiles`, `Build`, `VagasDeAtributos`, `CambioDeClase`, `Aprendizaje`, `Codex`, `PuntosDelCodex` | 22-dic-2026 (v1.321) |
| 10 | Los mapas | `Torre`, `Plazas`, `Ruta`, `Recomendador`, `PlanDeFarmeo`, `Ignorados`, `CazaPorSuCuenta` | 22-dic-2026 (v1.322) |
| 11 | Los planes y los bonos | `PlanALargoPlazo`, `Asesor`, `BonoDeExp`, `BonoDeDrop`, `Runas`, `RegistroDeRunas`, `NatalDeLutie`, `ProgresoDiario`, `HistorialRendimiento`, `TiersDeBuilds` | 22-dic-2026 (v1.323) |
| 12 | La caza (1) | `caza/…/Caza.kt` (hasta la línea 2600; era `ServicioCaza.kt`) | 23-dic-2026 (v1.327) |
| 13 | La caza (2) | `Caza.kt` (de la 2600 a la 5200) | 23-dic-2026 (v1.328) |
| 14 | La caza (3) | `Caza.kt` (desde la 5200), y `ServicioCaza.kt`, el servicio de Android que la lleva | 23-dic-2026 (v1.329) |
| 15 | El autopiloto y las acompañantes | `Autopiloto`, `Acompanante`, `FarmeoDeEquipo`, `LoQueHaceLaApp`, `CasillasDelJuego` (en `caza/`) | 23-dic-2026 (v1.330) |
| 16 | El registro y la pantalla | `Registro` (en `caza/`), `ControladorUi`, `ui/Modelo` | 24-dic-2026 (v1.332) |
| 17 | La app por fuera | `MainActivity`, `AppRoIdle`, `Seguridad`, `Actualizador`, `JuegoActivity`, `CrearCuenta*`, `FlujoDeCuentaNueva`, `Hud`, `AlmacenesAndroid`, `CuentasCifradas`, `*ConContext`; en `caza/`: `Preferencias`, `Credenciales`, `Personajes`, `RedOkHttp`, `Plataforma`, `Guardado`, `AlmacenesEnArchivos`, `LadoDeLaCaza` | 24-dic-2026 (v1.333) |
| 18 | Las pantallas | `ui/*` | 24-dic-2026 (v1.336) |

## Lo corregido

(Cada corrida que corrige algo deja aquí una línea con su versión.)

- **v1.311** (20-dic-2026): el código 6 al entrar es el mantenimiento del juego, no una suspensión (vuelve a intentar, sin aviso; antes se
  detenía con todas las cuentas); la cuenta que agregas en el lugar de una que quitaste ya no lleva el grupo; la hoja de un grupo sigue a sus
  cuentas aunque la app las cambie de lugar al reconectar; «Que lo lleve» no sale en la cuenta que ya lo lleva.
- **v1.312** (21-dic-2026): el botín del Codex se pide otra vez en cada conexión (antes, una sola vez en la vida de la sesión) y sus páginas se
  juntan de cero; el lugar 0 de la fila de entrada (venció) vuelve a entrar en vez de esperar para siempre; el código 106 dice que se alcanzó
  el límite de 4 cuentas por persona; la tabla de tamaños trae los 9 paquetes nuevos del cliente (el resultado del Taller de Sombreros se
  tragaba lo que venía detrás) y su herramienta vuelve a encontrar la función del cliente; el diagnóstico cuenta solo los guardados de la
  config de la última hora; el estilo de misiones se llama «Solo objetos», como en el juego en español, no «Só itens».
- **v1.313** (21-dic-2026): el combate, como el motor del juego. Las 5 balas de elemento (la app no las elegía y la puesta contaba neutra);
  la Gran Cruz no hiere a los sagrados 2 a 4 (antes, dos negativos daban daño); el Terror Ácido sin el % de las cartas y con el
  sobre-refino; el Doble Ataque se tira antes que el crítico y acierta más; la Investigación de Armamento no suma dos veces el HIT y
  multiplica el acierto; la Hierba Blanca cura 95 (no 145), la Amarilla 48 y las frutas 19; el riesgo simulado toma una poción cada 0,8 s
  (antes, cada 0,5 s); la EXP de clase lleva la Percepción Mental; la observación del combate, llena, deja lugar al mapa más viejo. Los
  tiers de las builds se rehicieron.
- **v1.314** (21-dic-2026, lo pidió Angel en la sesión): el acompañante que solo apoya ya no sale del grupo por ir a más de 30 niveles por
  encima de quien lo lleva (el Bardo de 60 con el personaje nuevo): se queda apoyando, salvo que con él adentro los demás dejen de repartir
  la EXP; no cuenta para el reparto de los demás y el registro ya no dice «renació».
- **v1.315** (21-dic-2026, de lo que preguntó Angel sobre la ventana de caza y la EXP): el acompañante que sube por su cuenta (el apoyo
  atrasado y el que no entra al mapa del grupo) caza en el mapa seguro que más EXP le da por hora. Antes tomaba el primero seguro de una
  lista sin orden: con nivel 35, monstruos de nivel 3 y el 3 % de la EXP del mejor.
- **v1.316** (21-dic-2026): el líder del grupo ya no invita a la cuenta guardada en «No se conecta» (la invitaba cada 45 s y le abría la
  entrada directa con contraseña) y la tarjeta del grupo ya no dice que falta; si la juegas en el navegador y entra, sigue siendo tuya. La
  app le dice al juego su versión aunque Android la arranque sin la pantalla (antes, «RoIdleApp/?» y «versión ?» en el informe).
- **v1.317** (21-dic-2026): las misiones, como el cliente. En el Tablón, el contrato que sigue de la faixa anterior ya no ocupa la vaga de
  una faixa de uno a la vez (el piloto no tomaba ninguno nuevo hasta entregarlo), y sin las vagas del Tablón la faixa sigue con su tope de
  uno. El paso de la Troca de Classe de la Historia espera al Maestro de la clase (el piloto lo mandaba a aceptar cada 20 s y el juego no lo
  acepta ahí). La cola del piloto ya no se cae si la pantalla quita algo mientras el servicio inserta (cerraba la app o perdía la misión).
- **v1.318** (21-dic-2026): el equipo. El accesorio que cae, se queda o pide nivel lleva la mano en la que va («Próximas mejoras» lo
  comparaba con los dos accesorios a la vez). Con dos cartas distintas para los accesorios (la Siroma y la Diablillo del Superaprendiz
  de magia), cada una va en uno solo: la segunda Siroma ya no ocupa el lugar de la Diablillo. La firma de lo forjado, lo hecho por alguien
  y los huevos ya no suma como cartas (un arma forjada con dos estrellas traía el 10 % menos de daño neutro del Manto del Grupo del Edén I).
- **v1.320** (22-dic-2026): la economía. La ficha de la forja con un rechazo y sin el paso siguiente («ya está en el tope», «no acepta
  refino») se lee: queda en 0 % y la pieza ya no se planea (antes se tiraba la ficha y volvía a Prontera por esa pieza cada hora), y la
  pieza que la app creía a otro refino se corrige. La Despensa del homúnculo casi llena ya no recibe 2 o 3 comidas cada media hora: el
  mínimo de 10 vale también para lo que entra.
- **v1.321** (22-dic-2026): el personaje. El Codex llama «Precisión» al atributo que la app llamaba «Acierto», como el juego en español.
  El Mestre que vuelve a abrir su diálogo después de cerrarlo ya no se queda con el menú abierto en el servidor al terminar la visita. Lo
  que usa el bot ya no cuenta las habilidades apagadas en «Por habilidad» (el Caballero con Blandir Lanza apagada subía al Peco Peco y
  pegaba más lento). El bono de acierto de Golpe Fulminante, Perforar e Impacto Explosivo multiplica la probabilidad cruda, como el
  motor, en vez de sumarse en puntos a la ya cortada. El Espíritu de Trascendente sube cada atributo hasta el nivel − 10 (50 como
  mucho), sin sumar a todos lo mismo. Ataque Generalizado va solo con escopeta y su área crece con el nivel (de 3×3 a 9×9). Los tiers
  se rehicieron.
- **v1.322** (22-dic-2026): los mapas. La salida de farmeo ya no se termina cuando el mapa de ahora baja de una pieza cada 5 h
  y otro mapa sí llega con menos de 1,5 veces lo suyo: va a ese (antes se terminaba, con un motivo que se contradecía, y volvía a salir
  a los 15 min). Desde la v1.360 de `main` (el mínimo es una pieza por día) sigue en el de ahora hasta que cae la pieza: tampoco se termina,
  y `LosMapasV322Test` prueba eso. La ruta del grupo separa en otro tramo lo que pasa a EXP repartida en el mismo mapa (decía «EXP por daño» en toda la
  ruta). La Torre reconoce sus pisos como el cliente (`1@tower@…`, `.rsw`) y ya no junta como una misma línea de clase a los que no se
  sabe su clase (no subía y el líder esperaba de 6 a 24 h).
- **v1.323** (22-dic-2026): los planes y los bonos. Morir en el nivel 50 ya no cuenta como subir de nivel: la muerte se medía con lo
  que pedía el nivel anterior, y en el 50, donde la curva más que se duplica, sumaba de 100.000 a 228.000 de EXP que nunca se ganó
  (trascendido, de 165.000 a 844.000) en la EXP por hora, en cuánto falta para el nivel y en lo que recuerda de cada mapa. Las runas
  van con los nombres del juego («Poco común», «regeneración de SP», «lanzamiento»; antes «Incomún», «recuperación de SP» y
  «conjuración»), y en la pantalla de las runas el SP máx. fijo y el SP máx. % ya no se leen igual.
- **v1.327** (23-dic-2026): la caza (1). La acompañante que pasa a seguir a otra suelta lo de su piloto de cuando elegía su mapa (antes,
  cazando aparte del grupo, ignoraba lo de su misión de antes, y las demás de tus cuentas la contaban en el mapa de la misión). La que pasa
  al lugar 0 para llevar el grupo conserva su mapa fijado (se guardaba y se borraba enseguida). Sin saber aún el nivel de la principal, la
  acompañante que mata ya no sale del grupo por ir «59 niveles por encima» de un nivel 1 que no es.
- **v1.328** (23-dic-2026): la caza (2). La salida a farmear el equipo que pasa a otro mapa junta a todos en «Seguir al líder» hasta que el
  líder llega al nuevo (antes, los que farmeaban en su zona podían quedarse en el de antes). Apagar el pase, o las cartas con el pase
  apagado, ya no corta la salida. La que pasa a jugar sola en medio del pase del grupo recupera enseguida lo que ignoraba antes, y eso es
  lo que se le guarda como de siempre al empezar lo suyo (antes, el filtro del pase, que se le podía quedar). El aviso de lo que cayó, la
  vuelta de una Plaza de EXP a medias y el bot de la principal que se apagó solo dicen el nombre del mapa, no su código.
- **v1.329** (23-dic-2026): la caza (3). Las muertes del piloto de una acompañante que juega por su cuenta se cuentan por mapa, y lo de
  relleno aparte, como las de la principal. Antes iban en una sola lista: una muerte en el mapa de la misión de antes y dos en el de ahora
  pausaban su piloto. Las órdenes de la pantalla («Ir de compras», «Hazlo», el piloto, la vista previa de «Farmear el equipo», el cupón)
  dicen que no sin la principal en la app o sin el hilo de la caza (antes decían que sí y no las hacía nadie). La notificación de la caza
  y los avisos de muerte y de «3 min sin objetivo» dicen el nombre del mapa. La compra de una pieza sin precio ya no culpa a la reserva de
  zeny.
- **v1.330** (23-dic-2026): el autopiloto y las acompañantes. Las pociones que el autopiloto le da a elegir a la simulación del riesgo, el
  orden de la lista y la compra cuentan lo que suman Aumentar Recuperación de HP y Aprender Pociones, como el motor (antes, la VIT sola:
  dejaba fuera la Poción Naranja de quien con la habilidad le alcanza, y la compra salía al 58 %). Los textos con los nombres del juego en
  español: «Farmear por mi cuenta», «Seguir al líder» y «Quien recoge, gana» en el Registro y la ayuda de «Farmear el equipo» (decían
  «Farmar por conta própria», «Seguir o líder», «Quem pega, fica»); «Ala de mosca automática» en el aviso de la salida de cada uno en su
  zona; «Piedra de Sabio» en el panel del homúnculo. La ficha de cada acompañante y la razón del cambio de mapa del autopiloto dicen el
  nombre del mapa (decían «prt_fild08»).
- **v1.332** (24-dic-2026): el registro y la pantalla. «Volver a la config de la primera conexión» es la de cada personaje (al cambiar la
  principal sin cerrar la app le mandaba al nuevo la del anterior). Las horas cazando en grupo ya no cuentan el rato sin conexión (tras 3 h
  afuera, las muertes de todos los mapas se olvidaban como tras 3 h de caza). La venta se recalcula al encender o apagar la Cocina. Lo que
  Mapas calcula para otra de tus cuentas ya no le pone a la principal su modo de ataque ni su zeny por hora. Si la orden de viajar no
  llega, el mapa fijado y el objeto buscado quedan como estaban. La tarjeta de la que puede cambiar de clase pide que confirmes su build
  (decía que no tenía); «Ahora» dice el mapa que fijaste y la EXP de los que cazan con la principal; Mapas dice que farmean el equipo; la
  fila del equipo dice los bonos como las builds («MATQ % +15», no «MATK% +15»), que ya tienen todos su nombre; lo que juegas a mano sin su
  nombre es «Cuenta 2».
- **v1.333** (24-dic-2026): la app por fuera. La página de crear cuenta cuenta como pantalla a la vista (la versión nueva ya bajada se
  instalaba en medio del registro y la cerraba). Una bajada que falla espera el doble cada vez (siempre volvía a los 30 min, con el APK
  entero) y no deja el `.parcial`. El mapa fijado de una acompañante se olvida al cambiar la cuenta de su ranura (la nueva iba al de la de
  antes), también al cargar un perfil, y fijarlo o soltarlo sin que llegue la orden no cambia nada. Un fallo pasajero del almacén de
  llaves ya no deja que «Guardar perfil» borre los perfiles guardados. El registro de «Crear cuenta» tapa el usuario de todas tus cuentas.
  Los nombres del juego en la Guía de builds («PRINCIPIANTE › ESPADACHÍN › CABALLERO», «PUNTOS DE HABILIDAD»), en la ficha de cada
  acompañante («Postura: Apoyo y ataque · Ataque: Habilidades y ataque básico»), en las misiones («SIN CUPO», no «SIN VAGA») y en las
  notas de la build («Principiante»).
- **v1.336** (24-dic-2026): las pantallas.
  - La ficha: con «Solo habilidades» y la rotación vacía, la celda del bot dice «no ataca» (antes, «solo básico»).
  - Las misiones: la Jornada completa, que paga el juego solo, ya no sale «lista para entregar», ni en la ficha ni en la lente de Grupo.
  - La ayuda del refino dice «seguro hasta +4» como la tabla del juego; antes decía +7/+6/+5/+4 en el arma.
  - El aviso del farmeo dice «Farmear por mi cuenta», no «Farmar por conta própria».
  - La hoja de la cuenta muestra y copia la contraseña nueva después de «Cambiar datos»; antes seguía la vieja.
  - El cupón que no se canjea sigue escrito.
  - Sin conectar no hay «Ir a Ajustes»: antes no llevaba a ningún lado y dejaba la app en Ajustes.
  - El resumen de tus cuentas se rehace al borrar o cambiar un perfil.
  - «Medido aquí» cuenta las muertes de los que cazan ahí, no las de todos los personajes de la app.
  - En «Buscar», los chips de para quién siguen al volver a Mapas.
- **v1.339** (24-dic-2026): la sesión y lo nuevo de `main`.
  - Adentro de la Plaza de EXP se usa la Bonificación de EXP (1 hora), como dice la v1.264; antes no se usaba nunca.
  - Quien muere en la Sala de MVP vuelve a su mapa con su config, sin pedir después un viaje a la arena.
  - El viaje a la Valquiria (renacer, las clases trascendidas) con la cuenta en la fila de la plaza ya no cuenta como entrar a la plaza.
- **v1.347** (25-dic-2026): lo nuevo de `main` y la sesión.
  - La principal con su grupo armado revisa su canal cada 15 min, como dice la v1.176; desde la v1.292 no lo hacía nunca.
  - Lo forjado no lleva cartas en el informe del equipo ni en el límite del refino por cartas (v1.337).
  - Con el arma final puesta y llena, una copia en la mochila ya no deja del álbum todas las cartas de arma (v1.342).
  - Los tiers, calculados otra vez con la regla de la v1.321 («Ataque Generalizado», solo con escopeta).
- **v1.361** (25-dic-2026; salió como la v1.356): «Ver en vivo» y el protocolo.
  - «Ver en vivo» ya no vuelve a entrar al mapa con el personaje en la fila de la Plaza de EXP o con su turno: la reentrada los borraba.
  - La línea del estado del bot con los 12 estados del juego que salían en portugués («Indo ao armazem»), como los dice en español.
  - Los bonos de las piezas con guion (v1.354) dicen el daño crítico, el ATQ % y el retraso tras el lanzamiento en español: salían con la
    clave de los efectos («critDano% +15», la Carta Mafioso).
- **v1.362** (25-dic-2026): lo nuevo de `main` y el combate.
  - Las piezas con guion (v1.354) vuelven a contar la esquiva perfecta al valorarlas y en su texto: la Carta Kavach Icarus la había perdido,
    y la del Manto de las Valquirias y las Cartas Rosa silvestre y Calentador, que depende de la clase, no contaba nunca.
  - El arma que la app quitó hace poco no vuelve por «rinde igual o más en todo que la puesta» (v1.356): pasaba por encima de las 24 h y de
    la media de sus mapas, y el Arco del Edén III que el cálculo no ponía se ponía justo por estar recién quitado.
  - Lo medido de lo que pega se compara solo con los monstruos que el bot ataca: los que no hiere contaban con daño 0, y el factor subía
    (hasta 1,375 en la Mazmorra de la mina (F1) con un arma neutra) y valía en todos sus mapas.
  - Una pelea con habilidad cuyo ciclo cura al monstruo más de lo que le quita ya no sale con segundos negativos (la más rápida): no acaba.
- **v1.367** (25-dic-2026): los grupos. El líder ya no avisa cada 5 min «Bardo (60) y Nuevo (5) se llevan 55 niveles … Saca a uno del grupo o
  sube al bajo» del que la app deja apoyando a propósito desde muy arriba (v1.314: sin reparto, la EXP de lo que mata quien lleva el grupo es
  toda suya). Entre los demás sigue avisando, y la EXP repartida sigue sin pedirse con él adentro (el juego no la da).
- **v1.370** (26-dic-2026): lo nuevo de `main` y las misiones.
  - Un conjunto entero ya no queda a medias cuando el servidor no deja poner una de sus piezas (v1.368): mientras la que se pidió siga en la
    mochila, no se pone otra del conjunto. Antes se ponía las otras solas (a GrinSluner, la Bufanda de halcón), sin el bono del conjunto, y lo
    que llevaba no volvía en 24 h.
  - Los hallazgos del 31 de diciembre dicen «Ayer» el 1 de enero (v1.369): el día se restaba como año × 1000 + día del año y salía «31 dic».
  - La pantalla lee una sola vez lo que el hilo de la caza puede dejar en null: «Ahora» de cada acompañante (v1.369: se caía su vista) y la
    build de cada una en «Elegir build» con su grupo (v1.296: la hoja lo pide sin `try` y cerraba la app).

## Sospechas (para Angel)

Lo que parece mal pero no es seguro, o cambiaría cómo juega la app: no se tocó.

- **El grupo se mide con los viajes a vender de la principal** (`CazaEnGrupo.rendimiento`, `Ruta.kt`, ~212; v1.370, cambia qué mapa elige).
  `solo(m)` llama a `MotorDeCaza.rendimiento` sin `viajesPropios`, y cada uno del grupo cuenta los viajes y el peso de la principal
  (`MotorDeCaza.viajes`). La KDoc de `viajesPropios` (`Combate.kt`, ~1274) dice: «Un acompañante pasa los suyos (o null): antes usaba el peso
  de la principal y calculaba su regeneración y sus pociones con una mochila que no era la suya». Con la mochila de la principal casi llena,
  lo del grupo baja mucho: con el «Peso máximo» 100 que dejaba `LaCaza3V329Test`, de 3 a 9 veces menos EXP por hora en
  `LosConjuntosDeCadaUnoV368Test`. Qué debe contar el grupo (los de cada uno, los de quien lo lleva o ninguno, según si el grupo espera al que
  va a vender) cambia cómo elige el mapa: no se tocó.
- **La medida del conjunto de otro personaje** (`ConjuntosMedidos.de`, ~113, con `exacta`, ~79; v1.368). Recién cambiado lo puesto, ningún
  registro coincide con `loPuesto` y `de` da los de todos los de esa build, clase y nivel (±3), a propósito (lo dice su KDoc). Pero la KDoc de
  `exacta` dice «null si … lo medido es de otro personaje con la misma build», y solo compara las copias: si otro tiene las mismas, le da su
  medida, con su `actual` (lo que lleva puesto el otro). Con eso puede ponerse un conjunto que a él no le sube, y lo que se quita no vuelve en
  24 h, hasta que lo midan de nuevo. Cuál medida vale es una regla de la v1.368: no se tocó.
- **«Actividad › Hallazgos» da por vistos todos** (v1.369). Al abrir la lista se marcan vistos todos, también con un filtro (de un personaje o
  de un tipo) que deja otros fuera de la pantalla. Es cómo se pensó la lista: no se tocó.
- **El canal con más gente puede estar casi lleno** (`Canales.elegir` con `masGente`, v1.366). De los que no están llenos elige el de más
  gente, aunque tenga 27 a 29 jugadores y vaya un grupo de 4 (`LLENO` = 30). El cliente deja lo mismo (`podeIr`: sin `lotado`, o con
  `grupoEntra`), y lo decide el servidor: queda como nota.
- **Propuesta: la semanal del pase** (área 6, v1.370). La Temporada 2 trae la semanal por monstruos: `abates`, `abatesPorMarco`, `marcos`,
  `marcosFeitos`, `nivelMinimo` y `niveisAbaixo`. Son 15.000 en la semana y 500 de XP del pase cada 1.000, del nivel del personaje menos 20
  para arriba (wiki «Passe de Batalha»). `EstadoDelPase.leer` no la lee (no se cae) y anda sola cazando en su mapa de subir. Mostrar su
  avance en la pantalla del pase sería nuevo.

- **Reacomodar tus grupos apaga la caza** (`reiniciar`, 417–435, y la rama `Evento.Detenida` de `alEvento`, 5480; v1.329, confirmado;
  lo arregla el PR #25). Al cambiar quién lleva tu primer grupo, `reiniciar` pone `sesion = null` y detiene la sesión de la principal para
  volver a conectar a los 4 s. La sesión avisa «Detenida» en el mismo hilo. `alEvento`, sin nadie jugado a mano ni una expulsión, llama a
  `detenerTodo(null)`: `Registro.activo = false`, `instancia = null` y `lado.termino()`. La vuelta de los 4 s pide
  `instancia === this && Registro.activo`, así que no arranca: la app se apaga. Está en `main` desde la v1.292 (`254d3ef`). El PR #25
  (v1.324, de otra sesión) lo arregla con `reconectando`. No se tocó aquí para no chocar con él: conviene mergear el PR #25.
- **Girar el teléfono mientras se crea el personaje empieza otra creación** (`FlujoDeCuentaNueva`: `probadas`, `creandoId`, `alVolver`,
  131–144; v1.333, una carrera; propuesta para Angel). La pantalla principal no tiene `configChanges`: al girar se rehace, y con ella
  `ControladorUi` y su `FlujoDeCuentaNueva`, que es quien sabe cuál se está creando y cuáles ya probó. La creación de antes sigue (nadie la
  corta) y al volver (`onResume` → `alVolver`) la nueva ve la cuenta recién hecha, sin personaje y sin probar: entra otra vez con la misma
  cuenta a crearlo. Las dos se pisan (la segunda suele terminar en «nombre en uso»). Lo seguro es sacar ese estado de la pantalla (al menos
  `probadas` y la que está en marcha, en el objeto), que cambia cómo se arma el flujo: no se tocó.
- **El juego abierto de una ranura entra con la cuenta de cuando se abrió** (`JuegoActivity.onNewIntent`, 124–133; v1.333, poco). Cada
  ranura tiene su pantalla del juego (`roidle-juego://cuenta/N`). Si se vuelve a pedir con `recargar`, recarga la página con el vigía, el
  nombre y las credenciales que leyó en `onCreate`: si cambiaste la cuenta de esa ranura entretanto, entra con la de antes.
- **Poco** (v1.333):
  - `Actualizador.conLlave` guarda «hay llave» aunque se haya leído del archivo sin cifrar mientras falla el almacén de llaves (sin la
    llave): «Sin la llave de GitHub…» hasta cerrar la app o volver a guardarla. Es el mismo caso que los perfiles de la v1.333.
  - `CuentasCifradas.pasarLoSinCifrar` no borra la copia sin cifrar si la cifrada ya tiene usuario: lo escrito durante el fallo (la
    contraseña incluida) queda en ese archivo privado. Borrarla sin juntarla perdería lo que cambiaste durante el fallo.
  - Cargar un perfil (`MainActivity.cargarPerfil`, 1111) pide detener la caza y cambia las cuentas en el acto, sin esperar a que pare.
  - `Credenciales.lugaresGuardados`: una cuenta guardada entre la lectura y el guardado en memoria deja la lista vieja hasta el próximo
    cambio.
  - El APK ya bajado (`bajado`) solo se recuerda en memoria: después de cerrar la app se vuelve a bajar entero.
  - `Preferencias.resolverBuild` borra la nota de la build quitada (v1.263) también cuando no la dice: con un Principiante o si cambió de
    camino.
  - `CrearCuentaActivity`: `enviado` (lo último que la página mandó al juego) no se borra si el juego lo rechaza.
  - Girar el teléfono cierra los diálogos de la pantalla principal (la de «Cargar perfil», entre otros) sin hacer nada.
  - Un nombre con «%» en «Sin grupo, …: ~N h» (`MainActivity`, 898) rompe el `format` (como el «%» del diagnóstico del grupo, v1.332).
  - `AlmacenesEnArchivos` (el del servidor): un `Float` NaN no se puede escribir en el JSON y se pierde el archivo entero de ese guardado.
- **«Botín de hoy» es el de la sesión** (`ControladorUi.resumenDe`, 444: `botinHoy` sale de `Botin`, lo recogido en la sesión, que
  `Registro.nuevaSesion` vacía; v1.336, propuesta para Angel). La ficha («Botín de hoy: +… z») y la tarjeta «HOY, DESDE LAS 00:00» de
  Actividad lo suman con la EXP, los monstruos y las muertes del día (`ProgresoDiario`), que sí se cortan a las 00:00 y siguen al
  reconectar. El botín no se vacía a medianoche: cazando de 20:00 a 08:00, a las 08:00 suma lo de ayer. Y vuelve a cero en cada conexión:
  al reiniciarse el servicio, al reacomodar tus grupos o cuando vuelve una que jugabas a mano. Hay dos arreglos: guardar el botín por
  día, como la EXP, o llamarlo «de esta sesión». Cambia lo que se ve, y lo decide Angel.
- **La fila abierta de Mapas se recuerda por su posición** (`EstadoNav.mapaAbierto` y `objetoAbierto`, que son `Int`;
  `PantallaMapas`, `nav.mapaAbierto == i`; v1.336). El ranking se rehace cuando cambia `firmaCalculo`: con la calibración (cada ventana
  de 5 min cazando), el nivel, lo equipado o los parámetros. Si el orden cambia con un mapa abierto, queda abierto el que pasó a esa
  posición, y «Fijar aquí» o «Ir a cazar aquí» van a ese. El detalle muestra los datos del nuevo, pero su nombre solo está en la
  cabecera de la fila. Lo seguro es recordar el mapa (su id) y no la posición; cambia `EstadoNav` y las capturas que abren una fila, así
  que no se tocó.
- **«Cazar aquí» para una acompañante** (`PantallaMapas`, el texto bajo el botón; `ControladorUi.cazarObjeto`, 2666–2672; v1.336). El
  texto dice siempre «Se quedan ahí, ignorando a los que no lo sueltan, hasta que elijas otro mapa o lo sueltes.». Eso solo es cierto
  para la principal, que fija el mapa y el objeto. A una acompañante que juega por su cuenta la app no le fija nada: solo no la mueve en
  media hora (el aviso del toque ya lo dice), y no tiene «Soltar». Para decirlo bien, `VistaObjeto` tendría que saber de quién es, como
  `VistaMapas.propio`.
- **«Entrar con» el personaje recién creado entra con lo que haya en el formulario** (`PantallaConectar`, `alEntrar`: `control.conectar(
  usuario.trim(), contrasena, nombre)`; v1.336, poco). La tarjeta dice «… ya está en la cuenta X» con la cuenta donde lo creó
  (`CreacionVista.usuario`). En cambio, el botón usa los campos de arriba como estén. Si después de crearlo los vacías con la X de
  «Agregar otra cuenta», conecta tus cuentas guardadas sin él y sin avisar. Si escribes otra, la guarda con ese personaje, que no es suyo.
  La contraseña de la creación no se guarda: para arreglarlo, la creación tendría que recordarla.
- **Poco** (v1.336):
  - Dos cuentas iguales (el mismo usuario y personaje en dos lugares; solo llegan así de un perfil, porque `cargarPerfil` no mira
    duplicados): la hoja de la segunda abre la primera (`claveDe` → «u:id» → `cuenta(id)`, la primera), y lo que eliges va a la primera.
  - Una habilidad de la rotación que el personaje no tiene (no viene en sus habilidades) cuenta para el máximo de 5
    (`editarBotJuego`, «Máximo 5 habilidades.»). Pero no sale en la lista ni se puede quitar desde la app.
  - En el editor del bot, la línea «Poción de HP» sale de la config guardada y no del borrador, y la de SP sí del borrador. Sin pociones
    de HP en la config, dice la Roja («si no dice, la Roja», `Personajes.pocionesHp`).
  - «Medido en esta sesión.» bajo las cifras de «Ahora» también abarca el zeny/h, que siempre es calculado (corregido con el botín).
  - «Refina sola hasta»: el rombo marca el límite guardado y el número lo ajusta entre lo seguro y el refino de ahora; con una copia más
    refinada que el límite, no coinciden. La app no refina en ese caso.
  - Textos: «1 piezas» y la munición contada como pieza (`resumenDeEquipo`), «Todos: 1 cosas esperan tu atención» (el lector de
    pantalla), «Sin contar a Arkan, Vesper: conéctala…» en singular, y «el más alto» de un solo grupo cuando están atrás en dos.
  - La hoja de la cuenta se cierra sola al cambiarle el usuario o el personaje: su clave es ese par. El diálogo avisa que lo de antes se
    olvida, así que puede ser a propósito.
  - Si la pieza abierta en su hoja desaparece (su personaje se detiene), `nav.detalle` sigue puesto: el primer «atrás» no hace nada
    visible, y la hoja se vuelve a abrir sola si el personaje vuelve.
- **El límite de refino que eliges va por objeto, y las cartas, por pieza** (`Preferencias`, 128–136; `ControladorUi.cambiarLimite`, 2552;
  v1.337). Lo que eliges se guarda por personaje y objeto; el límite de las cartas que lo pierden, por pieza. Un +7 elegido para una Capa
  sin cartas vale también para otra con la Carta Kapha: la forja pasa de +5 y la carta pierde su MDEF +8. Elegir 5 en la de la carta borra
  lo elegido para la otra (es igual al de siempre). Y elegir lo mismo que el límite de las cartas no se guarda: si después la subes a
  mano, vuelve el tope. Cambia lo que se guarda: para Angel.
- **Poco** (v1.347, de lo nuevo de `main`):
  - El MATQ (v1.337; `Asesor`, 120; `Combate`, 463): el del refino del arma que sale se descuenta dividido solo por su %, no por el de las
    runas, y los % se truncan en cada paso. Unos pocos puntos.
  - El informe de los refinos (`DirectorDeEquipo`, 585) usa el límite de las cartas y no el que elegiste: solo el texto.
  - La carta del arma (v1.342): si el cálculo falla, guarda «ninguna» con la misma clave y no lo vuelve a intentar en 6 h (`Caza`,
    5403–5414). Y lo que llega calculando se aplica aunque mientras tanto hayas apagado «Mejorar el equipo» o puesto «Solo la build»,
    hasta 20 s.
  - `CartasDeArma.libres` no mira si el arma es forjada, como `Encaje` en «Lo firmado…»: entra en lo que se busca para ella.
  - Las pociones de velocidad (v1.341 y v1.345): la infinita (ATTHASTE_INFINITY) se toma como +20 %, que el motor no dice; con el retraso
    del servidor en su mínimo (100 ms), lo que gana la poción sale de más; y el peso de la compra mira lo que debe tener, no lo que
    compra, y puede dejar las de HP detrás. El bot del juego también puede mantenerlas (`consumiveis.buffs.itens`) y la app no mira esa
    opción; desde la 1.1.19 el servidor no gasta una igual o peor, así que no se pierde nada.
  - Las runas (v1.340): la mediana de lo que traen las piezas que caen cuenta también las que llegaron sin runas (`RunasQueCaen`, 58), y
    su KDoc dice que todas traen de 1 a 4. El accesorio de la build que se cambia por uno de runas pierde su objetivo de farmeo en esa
    revisión; la siguiente lo recupera.
  - Quién se pone qué (v1.346): el código «le falta nivel» al rechazar ponerse algo puede estar al revés (`Sesion`, 1857–1862;
    `DirectorDeEquipo`, 189 y 194): la app lee el 2 como nivel, y en rAthena el 1 es el nivel y el 2, otro fallo. El cliente muestra lo
    mismo para cualquiera, así que la copia no lo decide; solo cambia el texto.
  - La ruta del autopiloto (`Ruta`, 110) pasa la clase base: a un Francotirador no le compra en el camino las 90 piezas de trascendidas.
    Solo con «Comprar y refinar equipo» apagado.
  - Lo que recuerda de los rechazos al ponerse algo no se borra al subir de nivel (tras uno de nivel, espera hasta 24 h) ni al cambiar de
    personaje en la misma sesión.
  - El Yelmo de Diabolus ocupa ahora las tres ranuras de la cabeza (769), y el plan general ya no lo toma por un cambio seguro, como a los
    otros de varias ranuras. `sinLoAjeno` deja la razón de la pieza que reemplaza y las cartas de una ranura que se queda vacía.
  - Los mapas con el terreno de otro (v1.344; `Sesion`, 4058–4071): si el servidor la mueve al mapa hermano con el mismo terreno
    (mag_dun02 y mag_dun02_p) sin que la app lo pida, no se entera hasta la entrada siguiente al servidor de mapa.
- **Poco** (v1.347, la sesión desde `procesar`, el área 2):
  - `devolverConfigPendiente` (4151–4157) da por devuelta la config de antes del mandado antes de que el servidor la confirme: si contesta
    un error que no es el conflicto de revisión y no había que encender el bot, se pierde, con lo que ignoras. No se sabe qué errores
    manda.
  - `guardarConfig` (3393) descarta la config que no se pudo guardar al cortarse si antes sale otra; el orden no está probado.
  - Tras un corte en medio de una ronda del Codex, la primera vuelta anota «el Codex no mandó sus puntos» y cierra la ronda (4022): se
    arregla sola.
  - Un catálogo con 0 mapas se volvería a pedir cada 30 s (2362), y uno que nunca trae `mapaAtual`, en cada cambio de mapa.
  - `HC_CHARLIST_NOTIFY` se atiende una vez por conexión, y el cliente, cada vez: sin efecto mientras el servidor mande uno solo.
- **Volver a entrar con «Ver en vivo» pierde lo que se pidió al servidor y no llegó** (`Sesion.reentrar`, que pasa por `falla(…,
  reintentar = true)`, como un corte; v1.348). La v1.361 hizo que no vuelva a entrar con la fila o el turno de la Plaza de EXP. Quedan:
  - la ventana de la Torre sin Fin pedida (hasta 60 s): `torrePedidaEn` vuelve a 0 y la revisión de la semana se corre 1 h;
  - un pedido del Álbum en camino: la respuesta se pierde y la app anota «no contestó» a los 2 min;
  - `noReentrarPor` no mira si está muerto. La copia no dice qué hace el servidor con una entrada así.
  Esperar a que lleguen cambia cuándo empieza el juego en pantalla: para Angel.
- **Poco** (v1.361, «Ver en vivo», v1.348):
  - Un marco del mismo sitio que navega a otra página depende de que el guion entre al empezar el documento o de la vuelta de cada 2 s.
    Vale un caso en `herramientas/en-vivo/probar.js`.
  - Los `Worker` y el service worker de la página siguen con el `WebSocket` de verdad: la página no los usa para el juego.
  - `Caza.enServicio` (7854) anota cualquier fallo como «Grupo: …», aunque la acción no sea del grupo, y no atrapa los `Error`.
  - `Sesion.testigo` (144) no es `@Volatile`, y `EnVivo` lo cambia desde otro hilo: el de la sesión puede verlo tarde.
  - Cuando `PuenteEnVivo` suelta un canal por viejo, no se lo dice al `Espejo`.
  - `EnVivoActivity.preparar` recarga sin pasar por el tope de recargas (`MAX_RECARGAS`, 6).
  - Una expulsión con el código 2 que llega después de que el servidor acepta la reentrada cuenta como «a mano».
  - Las pruebas de `ArnesEnVivo` no cubren la recarga con el marco ya cargado ni un corte en medio de la reentrada.
- **Poco** (v1.361, el protocolo, el área 3):
  - El caché de `Traductor` (25) es un `HashMap` sin candado y lo usan varios hilos: en una carrera se pierden entradas del caché o se rompe
    el mapa. Es una línea, pero no hay una prueba que falle siempre sin ella.
  - El umbral de las pociones deja guardar 100, y el cliente lo deja entre 0 y 99.
  - Los textos de varias líneas se traducen enteros, y el cliente (`traduzir`) los traduce línea por línea: una línea conocida pegada a otra
    nueva sale sin traducir.
  - `EditarConfig.pociones` guarda hasta 6 pociones; no está en la copia cuántas deja el juego.
  - Al morir fuera de la Sala de MVP, la vuelta manda `CZ_RESTART` (tipo 0), y el cliente, solo `CZ_RAGIDLE_RENASCER`.
  - La tabla de tamaños de `Fragmentador` no se compara con la del cliente; la de `TablaDeTamanos` sí (las 1.730 iguales).
  - Siguen las de la v1.312.
- **Poco** (v1.361, de lo nuevo de `main`, la v1.349 a la v1.351):
  - El equipo medido (v1.350) deja la carta de la fase donde la pieza medida no tiene huecos: unas 150 fases (bardo-aspd 60, Correa de
    Matyr y la Carta Zerom; cacador-dex 95, Botas de Vidar y la Carta Verit; cavaleiro-agi 95, Muramasa y las Cartas Hidra y Minorous).
    `Encaje.reservadas` guarda esas cartas para la build y no las pone en el Álbum.
  - `ArmaQueCae.buscarGuardado` (100; la clave, en `PlanDeFarmeo`, 233): no lleva el zeny, que `ArmaQueCae.buscar` sí usa. Con otro zeny,
    la respuesta guardada sigue hasta 30 min.
- **Los buffs del Herrero y los espíritus se cuentan dos veces en el grupo** (`Buffs.comoEsta`, 115–118; v1.355, el área 4). `comoEsta` le
  pone al personaje lo que tiene puesto para compararlo con lo que se ve en el juego, pero solo los seis que se ven en sus números
  (Bendición, Aumentar Agilidad, Angelus, Impositio Manus, Gloria y Mejorar Concentración). Perfección de Arma (EFST 24), Propulsión Máxima
  (EFST 25) y los espíritus (EFST 149: el de Sacerdote, Cruzado y Asesino) quedan fuera: el factor medido los aprende, y el cálculo del
  grupo (`deGrupo`, `Actuaciones`) los suma otra vez. Un Caballero de lanza contra monstruos pequeños, con un Herrero que le mantiene
  Perfección de Arma: el grupo calcula ×1,78 (×1,33 dos veces) y es ×1,33. Ponerlos en `comoEsta` (cómo cuenta cada uno al propio y a los
  demás) cambia el cálculo del grupo: para Angel.
- **El medidor junta golpes de antes de un cambio de equipo** (`MedidorDeCombate.actualizar`, la firma de la ventana; el área 4). La ventana
  empieza de nuevo solo con otro mapa, otro filtro o una reconexión: tras cambiar de arma en el mismo mapa, los golpes con la de antes se
  comparan con la nueva (3.000 golpes de 300 y 500 de 450: el factor queda en 0,72, y vale en todos sus mapas). Qué debe empezar otra
  ventana (el arma, su refino, la munición, el nivel) es una decisión: para Angel.
- **Poco** (v1.362, el combate, el área 4):
  - Mejorar Concentración (`Buffs.efecto`, 224) se calcula después de Bendición y Aumentar Agilidad, y el motor la aplica antes (`E2`): con
    DES 90, Bendición 10 y Concentración 10, la app da 112 y el juego 110; al quitarlas, 88 en vez de 90. Bien hecho, se quita en un orden y
    se pone en el otro.
  - En `AjusteMedido`, lo calculado pesa cada monstruo por cuántos hay, y lo medido, por cuántos golpes se lleva cada uno (los de más HP
    pesan más).
  - Al monstruo que solo hiere con una habilidad, `calcular` le pone igual (1 − uso) de pelea con el golpe normal, que no acaba.
  - El Kyrie Eleison del tanque se puede sumar con el del grupo en `deGrupoUno`.
- **Poco** (v1.362, de lo nuevo de `main`, la v1.352 a la v1.358):
  - ~~`PlanDeFarmeo` (v1.357, 408–411): ya en una salida que se paga entre 150 y 225 h, su provecho es negativo, y `mejor.provecho <
    sigue.provecho × 1,5` no se cumple nunca: la saca cualquier otra que se pague en 150 h, por poco que dé.~~ Resuelto en `main` con la
    v1.360: `mejorQue` pide más provecho y que sus piezas valgan 1,5 veces más por hora.
  - Durante una salida, lo que cuesta se mide contra el mejor mapa de `decisionMapa` (`Autopiloto.expDelMejorMapa`, 343), que se calculó con
    la config de la salida (todo ignorado menos lo que busca): los mapas que comparten monstruos con el de la salida quedan abajo. Pasa
    también con lo que cuesta el pase (`Caza`, cerca de la 4558, desde la v1.192).
  - El cambio de mapa dice «ahí rinde mucho más» (`Autopiloto`, 740) cuando espera 10 min, y también espera 10 min cuando el mapa de ahora
    ya no es una opción (`EleccionDeMapa.espera`).
  - `MotorDeCaza.hiere` mira solo la flecha puesta. Con las flechas del bot encendidas (VIP, apagadas de fábrica, la app no las toca) el bot
    cambia a la que hiere.
  - La búsqueda por zona de `PlanDeFarmeo` (552, v1.352) no corta en el 100 % por monstruo, y `porHora` sí: hoy no cambia nada (los drops de
    más del 46,5 % son de MVP, y la zona los deja fuera).
- **Poco** (v1.367, los grupos, el área 5): al que no es tuyo, el líder lo saca del grupo «a más de 15 niveles» (`CoordinadorDeGrupo.tic`,
  `fueraDeRango`) contando también al que la app deja apoyando desde muy arriba. Con el Bardo 60 apoyando al Nuevo 5, un jugador de nivel 8
  que invitaste desde el navegador sale del grupo, aunque el reparto lo corta el Bardo, y a propósito. No contarlo ahí cambia a quién saca:
  para Angel.
- **Los boletos de la Plaza de EXP se cuentan al empezar la visita** (`Caza`, `pracaConBoleto.anotar`, cerca de la línea 2794; v1.334, de
  `main`). La app deja 2 visitas con boleto por día, como el servidor («Você já usou 2 Tickets da Praça de EXP hoje»). La anota al salir,
  aunque termine sin entrar y sin gastar el boleto: ese día le queda 1. Y la que entra con boleto desde el turno de la fila
  (`irAPracaConTurno(…, conBoleto = true)`) no se anota. Las dos son de poco, y cuándo gasta el boleto el servidor no está en la copia.
- **El diagnóstico de los MVP dice que la app elige el MVP también con las monedas apagadas** (`ResumenDePracas.mvp`, en `Plazas.kt`;
  v1.335). Con «Usar las Monedas de MVP» apagado, el diagnóstico sigue diciendo «(se usan en Prontera…; la app elige el más fácil de la
  semana, desde el nivel 70)». La sesión no conoce ese interruptor, que está en la caza: para decirlo bien hay que pasárselo.
- **Poco** (v1.339):
  - En la Sala de MVP (`SalaDeMvp.kt`, 411–413), a los 30 s de elegir con el estado de la sala ya visto (1912), la visita cuenta como
    adentro esté donde esté. Si el servidor marcara el estado antes del viaje, encendería el bot en Prontera y saldría a los 3 min sin
    cazar, con la moneda gastada.
  - Al elegir (`SalaDeMvp.kt`, 469), un mapa que la app conoce cuenta como «no entré». Si la arena se llamara como el mapa de su MVP,
    se iría con la moneda gastada y esperaría 6 h. Depende de cómo nombre el servidor la arena: en la copia es `sala_mvp`.
  - El cambio de semana (los lunes a las 12:00 UTC) con el menú abierto: la wiki dice que se abre otro menú y que la elección de antes
    no gasta la moneda; la app lo da por no entrado y espera 6 h.
  - Las esperas de la Sala de MVP y la cuenta de las visitas con boleto solo viven en memoria: al reiniciar la app se olvidan.
  - `irAPracaConTurno` (603) suelta el turno aunque solo haya empezado el cambio del espacio de la build; si después la entrada no sale,
    el lugar no se le devuelve al servidor (CZ 4125). El servidor lo suelta solo al vencer el turno.
  - `torreMapaCambiado` (1104): una subida a la Torre que terminó y no se procesó (cortada por la conexión) se reemplaza si al
    reconectar aparece en un piso; la espera de 10 min del líder no corre, y la nueva sale con `lider = false`.
  - El álbum que abre «oi» (877) queda abierto en el servidor si después se apaga el álbum o empieza un mandado.
  - El aviso de la fila (4124): un turno sin `prazoMs` se toma con 60 s (el cliente no lo toma), y el piso no se mira que sea de 1 a 4.
  - Al reconectar, una invitación pendiente de la conexión anterior se rechaza a los 5 s con un motivo que no es; y hasta el primer 4044,
    lo del grupo (quién te puede revivir, el líder) es el de la conexión anterior.
  - Un cupón sin respuesta queda en `cuponesPedidos` (no se reintenta).
- **El plan de zeny de una acompañante de apoyo se rehace cada 3 min** (`Autopiloto.calcularYa`, 1139–1145 y 1223; `precioSolo`, 931;
  v1.330, poco en el juego y bastante en la CPU). En el grupo, la que hace de apoyo según los roles (`roles[...] == Rol.APOYO`) no tiene
  plan a largo plazo: `planDe` suelta su base y no deja precio. Después, `precioSolo` corre para todas las que cazan; como no tiene precio,
  la calcula de cero con `esApoyoPuro()`, que lee el rol de la acompañante (`acomp.rol`). Los dos no coinciden en la prueba de clase (el
  apoyo pasa a apoyo y ataque), con una build de apoyo sin config o sin la principal en el cálculo. Entonces lo pesado (la ruta al 99 y las
  inversiones), que `planDe` promete cada 30 min, va en cada vuelta, y la pantalla y el diagnóstico le muestran lo que vale su zeny. Según
  su comentario, ese bucle es para «los que no entraron con el grupo». Arreglo posible: saltar en él a las del grupo (`comps`). No se
  pudo probar sin armar el cálculo entero.
- **La línea «Mapa:» no siempre dice lo que va a hacer** (`Autopiloto.textoMapa`, 637–655; `estadoMapa`, 1218;
  `ControladorUi.siguienteMapa`, 2288; v1.330, textos que casi siempre duran segundos; revisada en el área 16, v1.332):
  - Con el mapa fijado («Cazar aquí» o en Mapas) y alguien del grupo que no entra en él, «Automático» lo suelta y se va (el cambio
    urgente). Hasta que viaja, las dos dicen «se queda en … hasta que lo sueltes» y «el autopiloto no los mueve».
  - En una ciudad (v1.305), `estadoMapa` dice «estoy midiendo este mapa (15 min)», aunque el cambio ya está en la lista: le falta
    `&& !enCiudad`.
  - Parada en una ciudad con el bot apagado, dicen «en ~N min» y se va en la vuelta siguiente (`paradaEnCiudad`).

  Casi siempre el cambio va en la misma revisión; dura minutos si una acompañante está ocupada. En el área 16 (v1.332) quedó sin tocar:
  con `&& !enCiudad`, la ciudad deja de decir «estoy midiendo» y pasa a decir el «en ~N min» de la parada, que tampoco es. Conviene
  arreglar los tres juntos, con `paradaEnCiudad`.
- **«· farmeo de la build: …» cuando el mapa se eligió por la EXP** (`calcularYa`, 1205–1207; v1.330, solo el texto). Con un objeto de
  EXP, el valor de cada mapa no cuenta el farmeo de la build (`valorSolo(r, porExp = true)`), pero la razón del cambio de mapa lo suma
  igual. Su comentario dice que el farmeo solo sale donde contó. Arreglo posible: `rends.takeIf { miembrosGrupo == null && !porExp }`.
- **Más textos con el código del mapa** (v1.330 y v1.332; revisado en el área 16: una propuesta para Angel). Casi todos son de la sesión
  (`Sesion`), que no tiene los nombres de los mapas, y van al Registro tal cual:
  - «Viajo a prt_fild08.» (1228), «Grupo: voy con el líder a …» (1423), «Grupo: llamo al grupo a …» (1617), «Personaje listo. Va al
    mapa …» (2320), «Entré al mapa …» (2334), «Cambio de mapa: …» (2380) y «Cambio de mapa a otro servidor: …» (2397), «Moriste en …»
    (2436), «Ya estoy en …» (3259), «Llegué a … con el grupo.» (3968) y «Llegué a …. Enciendo el bot.» (3981). En una acompañante, la
    muerte sale además como «[Bea] murió en prt_fild08.» (`Acompanante`, 370): la misma muerte en dos líneas.
  - «Bajo el mapa de casillas de …» (`CasillasDelJuego`) y «Por mapa: …» (`RegistroDeRunas`, 78).
  - En el diagnóstico que se copia (`Registro.todo`): «· mapa …» (1478), «EXP del grupo calculada (…)» (1556), «· mapa …» de cada
    acompañante (1573) y el historial de rendimiento (`HistorialRendimiento`, 71).

  Arreglo posible, de una vez: que la sesión reciba de la caza cómo se llama cada mapa (`datos.mapas[Lugar.base(…)]?.nombre`, con el
  canal aparte) y lo use en todas; `SesionTest` cita varias («Llegué a prt_fild01. Enciendo el bot.»). De a una quedaría a medias.

  Además, el aviso de una acompañante de apoyo sin habilidades de apoyo (`calcularAcompanante`, 451–454) cita el tipo que manda el
  servidor («[cura]», «[ressurreicao]», «[limpeza]»), y las líneas del bono de drop dicen «Goma de Mascar» (en el juego, «Goma de
  mascar»).
- **Las builds de tu grupo pueden caerse si la build cambia en el medio** (`ControladorUi.buildsConSuGrupo`, 2775–2787; v1.332, raro).
  Mira `it.build != null` y después usa `it.build!!`; `build` es un getter que vuelve a leer lo guardado y `Autopiloto.build` (que
  cambia el servicio). Si cambia entre las dos lecturas, `!!` tira en la hoja del objeto (`HojaObjeto`, 269), que no lo atrapa. Arreglo:
  leerla una vez. No hay una prueba que lo haga pasar a propósito.
- **El ranking de Mapas guardado no ve todo lo que lo cambia** (`firmaCalculo`, 2018; v1.332, dudoso). La clave tiene la cuenta, el
  catálogo, el nivel, lo equipado, la calibración y los drops del servidor, pero no el reparto de EXP del grupo, los monstruos ignorados,
  la poción, las habilidades de ataque ni el SP, ni quién te sigue: después de cambiar eso en BOT o en Grupo, Mapas muestra el ranking
  de antes hasta que cambie otra cosa. Puede ser a propósito, para no recalcular tanto.
- **El mapa fijado y el pase, las cartas o el farmeo** (`Caza.cazarObjetivo`, 4306–4320; v1.332, de diseño). «Fijar» promete que se
  quedan hasta que lo sueltes, y el piloto del pase, del álbum o de «Farmear el equipo» los lleva al mapa de su monstruo («Ahora» y Mapas
  sí lo dicen). Para Angel: ¿manda el mapa fijado o el pase?
- **Poco** (v1.332):
  - El aviso de la caza que cita «la cuenta ${ranura + 1}» (`Caza`, 3483) tiene el corrimiento que tenía «Cuenta 1» en lo que juegas a
    mano (la primera acompañante es la del lugar 2). No se pudo probar sin la conexión.
  - «Hazlo» (`hacerPropuesta`) dice «Vamos a…» aunque la orden no llegue. («Soltar» de una acompañante borraba el mapa fijado guardado
    antes de saber si llegaba la orden: corregido en la v1.333.)
  - En el diagnóstico, la EXP del grupo de cada uno (`Registro.todo`, 1556) pone el nombre del personaje dentro del formato de `format`:
    un nombre con «%» lo tiraría al copiar el diagnóstico. No se sabe si el juego deja poner «%» en un nombre.
  - En BOT, la séptima poción se descarta sin aviso (`EditarConfig.pociones` toma 6) y el borrador sin guardar se pierde cuando llega
    una config nueva.
- **Poco** (v1.330):
  - «Farmear» con «Hazlo» (`hacer`, 1501) no suelta la medición del mapa de antes (`explorandoDesde`) y deja el objeto buscado sin fijar el
    mapa: al irse, `soltarFijado` no lo borra.
  - `Acompanante.reiniciar` no borra sus misiones, su pase ni su álbum de la sesión anterior (se pisan cuando llegan los nuevos).
  - Pedir una casilla después de `CasillasDelJuego.cerrar()` (al apagar) tira `RejectedExecutionException`.
  - En la prueba de clase sola, el piso de la poción de una acompañante es el del grupo (`pociones(…, true, …)`, 439). Solo la hace más
    prudente.
- **Lo que se toma por un retiro o una compra fallidos** (`retirarParaMision`, 6776–6806; `comprarParaMision`, 6819 y 6822; `pilotear`,
  7024–7034; v1.329, cambia qué hace el piloto). Según su comentario, «» quiere decir «ahora no puede: se intenta en la vuelta siguiente»,
  y otro texto, «por qué no (cuenta como visita fallida)». Pero casi todo lo que devuelve `porQueNoVaAlArmazem` dura solo un rato: está en
  su plaza, vuelve tras la reconexión, su config aún no se confirma, hace una prueba del pase, tiene turno en la fila, su bot está apagado.
  «Todavía no sé cuánto peso lleva», lo mismo. Todo eso cuenta como visita fallida (`retiroFallido`), con 6 min de espera. A la segunda, el
  piloto deja de sacar eso de la Kafra (`retiroBloqueado`) y lo compra o lo caza. En `comprarParaMision`, «todavía no sé» el zeny o el peso
  cuenta igual. Arreglo posible: devolver «» con lo que dura un rato.
- **Lo que ignoraba antes del piloto se olvida apenas se manda** (`devolverEvitadosDelPiloto`, 7264–7274; v1.329). Se borra lo guardado
  justo después de `s.guardarConfig`, aunque el servidor no la guarde o la pise otra config: entonces lo de antes del piloto ya no
  vuelve. Arreglo posible: olvidarlo solo cuando la config ya lo tiene (`EditarConfig.evitadosDe(Registro.config)`), como hace el PR #25
  con lo del pase.
- **La cola del piloto de una acompañante con su prueba de clase** (`pilotear`, 6876; v1.329, una carrera entre hilos). Con
  `p.cola.add(minOf(i, p.cola.size), m.id)`, si la pantalla quita algo de la cola entre que se mide y se inserta, `add` se cae
  (IndexOutOfBounds). Es como la que se arregló en la v1.317 (`PilotoDeMisiones.trasLoQueNoEsRelleno`). La ventana es muy corta y no se
  pudo probar sin cambiar el piloto.
- **Más textos** (v1.329). El título del paso de la Historia y de la prueba de clase sale sin traducir en 6159, 6394, 6568 y 6926
  (`«${paso.titulo}»`), mientras que 5983 y 6148 usan `Registro.tr.texto`. «Me quedan pocas pociones…» (5386) sale también cuando solo
  falta SP.
- **De la primera mitad del área 14** (5200–6500; v1.329, poco cada una):
  - `firmaPreferenciaPrincipal` (5473) se guarda antes de `s.preferenciaDeGrupo`, que no hace nada fuera de «cazando», y no se borra:
    esa preferencia no se vuelve a mandar.
  - `nivelPrincipal()` (6061) vale 1 hasta que llega «Nivel base». `planDeMisionesConElGrupo` soltaría con ese nivel lo que las
    acompañantes ya no pueden hacer. Es poco probable, porque `grupoAyudaPruebas` pide al grupo cazando y para entonces el nivel ya llegó.
  - Cada vuelta de la config de una acompañante agenda otra revisión del autopiloto a los 45 s, sin mirar si ya hay una.
  - `tiendaATodosHasta` (5397) se pone antes de ir de compras y no se borra si falla.
  - Lo que mide el viaje a la tienda sale más largo si hubo desconexiones; `viajeDesde` y `pocionesMaxPrincipal` no se reponen.
  - `solasPedidas` usa `identityHashCode` como clave y nunca se limpia.
  - `comprarPieza` vuelve sin decir nada si no está la principal.
  - Las simulaciones corren en el hilo de la red.
  - `Registro.faltanEnGrupo` puede quedar viejo.
- **La reserva de SP de la forja y las que apoyan** (`revisarForja`, 4948–4952; v1.328). Su comentario dice «para la reserva de SP,
  cualquiera que cure o dé buffs». Con la principal es así (`ConfigDeRol.apoya`), pero con una acompañante solo cuenta la de apoyo puro.
  La mejora del equipo (`progresarEquipo`, 4802) mira las dos cosas. A una acompañante que ataca y además cura o da buffs se le revisan
  las pociones de SP como a quien no apoya, antes de forjar. No se tocó: la prueba pide la forja entera (el plan de refino listo, el bot
  encendido, la vida, el SP), y cambia cuándo forja.
- **«Espera 0 min entre mejoras»** (`progresarEquipo`, 4823; v1.328, texto). Con un paso de la mejora a medias la espera es de 30 s, y el
  motivo dice «0 min». Con `Textos.duracion` diría los segundos.
- **La que caza aparte del grupo en medio del pase sigue con su filtro** (`configurarAcompanante`, 3185; `Autopiloto.calcularAcompanante`,
  389–391; v1.328, cambia cómo caza). La que se aparta por su nivel o porque el mapa no le abre (sin jugar sola) no recupera lo que
  ignoraba antes del pase hasta que vuelve con el grupo o termina el pase: su config se arma con lo que ignora la que tiene puesta, la del
  pase. Al volver, el filtro se pone otra vez (y se guarda lo de antes otra vez), así que devolvérselo mientras está aparte también
  funcionaría. Y devolver lo de antes del pase no tiene tope: si el servidor no lo deja igual, se manda cada 15 s, y su config no se vuelve
  a armar mientras tanto (el `return` va antes).
- **Los tres viajes sin llegar de la salida a farmear el equipo** (`cazarObjetivo`, 4311; v1.328, cambia qué caza). La salida caza con
  lo del pase, y al no llegar a su mapa pone a su monstruo en los descartes del pase (`paseDescartados`): el pase y las cartas también lo
  apartan, hasta que esa lista se limpia. La salida ya descarta su mapa (`farmeoMapasDescartados`).
- **La munición con turno en la Plaza de EXP** (`revisarPraca`, 2730–2752; v1.328, poco). Quien usa munición entra solo con munición
  para toda la visita, pero eso se mira al ponerse en la fila. Con el turno, entra sin mirarlo otra vez.
- **La principal que sueltas para jugarla a mano antes de saber su nombre** (`soltarPrincipal`, 3415; v1.328, poco). Se guarda como
  «La que lleva el grupo», y al volver a conectar se toma como el nombre de la líder en el navegador (`liderExterno`, 350–359): no es el
  de nadie.
- **Volver al automático a una acompañante apagada** (`retomarAcompanante`, 3471–3484; v1.328). Al arrancar (356) y al reconectar
  (875) se salta la cuenta que en tus grupos está apagada; al volver al automático, no se mira. Y «vuelvo a…» de la Plaza de EXP a medias
  (`retomarPracaPendiente`, 2645) se anota aunque ya hubiera una vuelta pendiente y no haga nada (`Sesion.retomarVuelta`).
- **Detener la caza mientras arranca** (`Caza.arrancar` e `iniciarPrincipal`, líneas 317–470; v1.327, una carrera entre hilos). La única
  mirada a «¿la detuviste?» está después de leer la config. Si la detienes mientras carga lo guardado (el historial, el autopiloto; de
  cientos de ms a 1 s en un teléfono), `detenerTodo` no ve una sesión que detener, y el arranque sigue: `sesion = s; s.iniciar(…)` abre una
  conexión que nada cierra (y puede mandar el login). Arreglo posible: mirar `hilo !== h` antes de armar la sesión y después de
  `s.iniciar`. La prueba necesita frenar el arranque a mitad y la lectura de la config por internet.
- **Lo último de las runas y del equipo de los mapas no se guarda al detener** (`Caza` 497–507, 416 y `detenerTodo`; v1.327). Al detener o
  reconectar se guarda solo si `historialSinGuardar`, y eso lo prende el reloj cada 15 s. Una pieza de runa o un cambio del equipo de un
  mapa de los últimos 15 s no se escribe, y el arranque siguiente en el mismo proceso carga lo guardado encima. Arreglo posible: guardar
  también si cambió su versión, solo en una caza que cargó lo guardado (si no, uno que nunca arrancó escribiría un historial vacío).
- **El mapa propio y lo suyo se miran con `independiente`, no con `eligeSuMapa`** (`aplicarMapaPropio` 1852, `aplicarObjetivo` 2291;
  v1.327). La que sigue a otra también es `independiente`. Hoy no se llaman para ella, pero si alguna vez se llaman, actuaría como si
  eligiera su mapa.
- **Los objetos de EXP y la Plaza de EXP en los grupos que lleva una acompañante** (`Caza` 1237, 2494, 2761; v1.327, cambia cómo juega). Los
  objetos de EXP no se usan nunca en esos grupos, y la regla de la diferencia de niveles para entrar a la Plaza de EXP no los mira.
- **El tiempo de farmeo del equipo se escribe cada segundo** (`cazarSuObjetivoYa`, 2031–2034; v1.327, rendimiento). Cada tic en el mapa
  guarda `farmeo_dia`/`farmeo_usado_ms` en las preferencias: una escritura a disco por segundo y por acompañante.
- **El mapa fijado de la principal va con el nombre escrito en la ranura** (`ponerConductoraEnSuLugar` 388, 397; `recuperarMapaFijado`
  662; v1.327). Se compara y se guarda con `Cuenta.personaje`, que puede estar vacío o ser un número de ranura («1», «2»): entonces no
  coincide con el nombre del juego y el mapa fijado se pierde. Arreglarlo pide el nombre real, que no se sabe antes de conectar.
- **Textos** (v1.327; los del área 13 que tenían prueba barata se corrigieron en la v1.328). En el registro, «ignora al recoger lo que
  sueltan los monstruos de ${a.mapa}» (2429), `porQueNoSigo` (1548), la munición («que hieran a los monstruos de $mapa», 3090) y, en la
  sesión, «Vuelvo a cazar a $base» (`Sesion` 3944) dicen el código del mapa y no su nombre (con `nombreDelMapa`, v1.328, quedarían como
  los demás). «Vuelve al automático: reconecto a la cuenta N» (`retomarAcompanante`, 3479; confirmado en la v1.328) usa `ranura + 1`; el
  resto de la app, `ranura + 2`: dice una cuenta de menos. Su prueba pide leer la config por internet. «Para alcanzar al grupo cazo en…»
  (1288) sale también cuando salió por ir muy por encima de quien lo lleva.
- **La caza que se vuelve a usar** (`arrancarSiNoAnda` 280–283; v1.327). `ranurasExternas` y `liderExterno` se ponen solo con el líder en
  el navegador y nada los borra al detener: una caza que se vuelve a arrancar seguiría en ese modo. En Android hay una caza por servicio;
  importa para el servidor.
- **La reconexión al cambiar quién lleva tu primer grupo** (`reiniciar`, 417–435; v1.327. En la corrida de las 12:26 del 23-dic se vio
  que no es solo del PR #25: está en `main` desde la v1.292, y el PR #25 le suma otro motivo; que la reconexión apaga la caza está
  arriba, en «Reacomodar tus grupos apaga la caza»). En los 4 s sin hilo `alCerrar` no detiene todo: `instancia` y
  `Registro.activo` siguen puestos, y el arranque de después correría sobre un lado ya cerrado. Suelta el `wake lock` mientras la
  reconexión espera un `postDelayed`: con la pantalla apagada puede esperar hasta que se despierte el teléfono. Y suelta el `wake lock`
  desde el hilo de la caza unas líneas después de `hilo = null`: si en ese rato llega un «Conectar» (`arrancarSiNoAnda`, en el hilo
  principal), el `despierto(false)` suelta el que acaba de tomar el arranque nuevo, y la caza sigue sin él (`ServicioCaza.despierto`
  pisa la referencia sin soltar la de antes).
- **El asesor de equipo calcula el farmeo de un drop a golpe normal** (`AsesorDeEquipo.recomendar`; v1.323, cambia qué farmea). Para
  una pieza que solo cae, el mapa y las horas de farmeo salen de `MotorDeCaza.rendimiento` sin `habilidades` ni `spMax`. El resto de
  la misma función (lo de antes y lo de después) y la ruta (v1.186) van con las habilidades. Un mago se calcula a bastonazos:
  - más horas, o el mapa descartado por el riesgo;
  - el costo (el zeny que deja de ganar) inflado, porque compara lo de antes con habilidades contra el farmeo sin ellas.

  El autopiloto farmea la primera de esas (`Accion.Farmear`), y caza con las habilidades. Con `habilidades, spMax` en esa llamada
  quedaría como dice su descripción. No se tocó porque cambia qué piezas se farmean: con un Caballero 60, un Mago 50 y un Espadachín 40
  no salió ninguna de drop, así que hoy no se pudo medir el cambio.
- **Un objeto de EXP en pausa sigue llevando al mapa de más EXP** (`BonoDeExp.quiereMasExp`; v1.323, cambia dónde caza). Cuando el bono
  de un objeto no aparece (el pedido se perdió, o el servidor no lo usa fuera de su evento), `BonoDeExp.Uso` lo pausa 30 min, o 6 h
  desde la segunda vez. `quiereMasExp` no ve esas pausas (llama a `queUsar` sin `pausados`). Mientras siga en la bolsa, el autopiloto y
  la elección del mapa (`Autopiloto.quienQuiereExp`, `Caza`) siguen eligiendo por la EXP sin el bono, en vez del farmeo de la build y
  del precio del plan. Haría falta que cada sesión diga sus pausas (desde otro hilo) y que los tres lugares las pasen.
- **La subida de nivel si la EXP llega antes que el nivel** (`ExpGanada.entre`; v1.323, poco). La subida suma lo que faltaba de
  `curva[nivel - 1]`, lo que vale si el servidor manda el «Nivel base» antes que la «EXP base» (como rAthena). Si llegara al revés, se
  perdería lo que faltaba del nivel (un monstruo). Guardar la «EXP base siguiente» que llegó con la lectura de antes lo haría exacto.
- **Los accesorios en el asesor de equipo** (`AsesorDeEquipo.recomendar`; v1.323, casi nada). Para un accesorio (136, las dos
  ranuras), lo que sale y la DEF de ahora son los dos accesorios, pero `Proyeccion.conPieza` cambia uno solo. Es lo mismo que se
  corrigió en `EquipoDeBuild` (v1.318); hoy hay 13 accesorios con DEF que solo caen.
- **El perfil del equipo con cartas vacías** (`HistorialRendimiento.perfil`; v1.323, poco). `[]` y `[0,0,0,0]` dan perfiles
  distintos con el mismo equipo (como la sospecha de `DirectorDeEquipo`), y la comparación de antes y ahora se parte en dos.
- **El reclamo de la Navidad fuera de fase** (`NatalDeLutie`; v1.323, poco). Si el servidor rechaza un reclamo con `fora-da-fase`, el
  cliente no lo intenta más; la app lo vuelve a intentar cada 30 min hasta que termina el canje. Y la app no mira `rev`: un estado
  viejo puede mostrar un rato un saldo de Campanas de antes, hasta el estado siguiente.
- **El objetivo de quien farmea en su zona puede ser un MVP** (`PlanDeFarmeo.enSuZona`; v1.322, hoy no pasa). El objetivo de la
  salida (el del registro, «a cazar…», y el del pase) es el monstruo del mapa con más piezas por su cantidad y su chance, también los
  MVP, que nadie ataca (en grupo, `juntos` cuenta lo que se mata y nunca los elige). Hoy solo pasaría con la Maligna Varita de Huesos
  en el Cementerio de Glast Heim (el Dark Lord, uno al 8 %, contra los 10 Evil Druid al 0,02 %), y ninguna build la busca. Con `comun`
  antes del `maxByOrNull` quedaría como dice su comentario.
- **La regla de una clase por grupo, siempre** (`Torre.motivoParaNoSubir`; v1.322, cambia cómo juega si el juego la apaga). El cliente
  revisa las líneas de clase solo si la ventana trae `umaClassePorGrupo` (la lista del servidor o, sin ella, la suya). La app las
  revisa siempre. Hoy la regla está (la guía de la Torre, del 16-dic); si el juego la apagara, la app no subiría con dos de la misma
  línea y esperaría de 6 a 24 h.
- **El viaje a la Torre con cualquier mapa** (`MandadoDeTorre.mapaCambiado`; v1.322, poco). Mientras viaja a Alberta, cualquier cambio
  de mapa cuenta como llegar, y en la espera y la confirmación se mira que sea Alberta. Si el personaje en pausa muere antes del viaje
  y aparece en su punto de guardado, avisa que llegó y espera ahí: el líder termina a los 3 min y los demás a los 4, sin subir. Lo
  mismo que terminar enseguida, con unos minutos perdidos.
- **Las habilidades de misión en las builds** (`Sesion.rellenoParaElCambio`; v1.321, cambia cómo juega). En la última clase, los puntos
  que sobran solo se gastan con todas las habilidades de la build en su nivel (v1.200). 24 builds traen habilidades de misión, que no
  gastan puntos y el servidor no lista hasta hacer la misión (la wiki las marca `deMissao`: «Estas skills vêm de missão: não gastam
  ponto»): `cavaleiro-tyr`, Golpe Fatal, Instinto de Supervivencia y Ataque Rápido. Sin esas misiones, los puntos que sobran no se gastan
  nunca. Es a propósito (una habilidad que todavía no está en el árbol se quedaría sin sus puntos), y `juego.json` no trae la marca.
- **El Espíritu del Cazador** (`Actuaciones`; v1.321, poco). La app dice que en este servidor no cambia nada; en el motor del juego le da
  FUE a Azote Bestial (`strNaMaestria`). No se modela.
- **El acierto de Impacto Sónico y de Impacto Rápido** (`EstrategiaDeHabilidades.danoPorUso`; v1.321, poco). En el motor, Impacto Sónico
  acierta un 50 % más con Aceleración Sónica aprendida (una de misión), e Impacto Rápido suma 20 después del tope. La app no los cuenta:
  los calcula como el golpe normal.

- **La tienda que se abandona después de comprar** (`MandadoDeTienda.abandonar`; v1.320, poco). La lista de pociones del bot con lo que
  se compró (la poción nueva, las Compactas) se guarda al volver a cazar (`configDeVuelta`). Si el mandado se abandona después de comprar
  (mientras se pone lo comprado o espera al grupo, hasta 90 s) por un viaje a mano, esa lista no se guarda: el bot no bebe la poción
  nueva hasta la próxima tienda. Los viajes automáticos esperan al mandado. Guardarla al abandonar podría pisar la del viaje nuevo.
- **El arma de la mano izquierda** (`PlanDeRefino.pasoDe`; v1.320, cambia cómo juega). Una daga en la mano izquierda (va en 2, puesta en
  32) no se refina nunca; su comentario dice «toda pieza puesta que se refina». La app casi no usa dos armas.
- **La cocina que se quema** (`Sesion.seguirCocinando`; v1.320, poco). Si a los 5 s falta cualquier ingrediente, cuenta como quemada. Si
  el bot del juego bebe una poción que es ingrediente y el servidor no cocinó, la app gasta otro kit a los 30 s (hasta 3 seguidas y una
  pausa de 1 h) en vez de la pausa de 10 min de «el servidor no la hizo».
- **El orden del refino** (`PlanDeRefino.evaluar`; v1.320, casi nunca). El comentario dice «con igual refino, el arma primero»; el orden
  pone antes la mayor probabilidad. Solo cambia algo con una tasa vista del servidor distinta para cada pieza.

- **El equipo de las clases trascendidas** (`DirectorDeEquipo.claseValida`; v1.318). **Resuelto en `main` con la v1.346** («Quién se pone
  qué», de otra sesión, a pedido de Angel): `juego.json` lleva la marca `Upper` del motor y una sola regla mira la clase de verdad. Eran
  90 piezas: 65 que se le daban a la clase normal y 25 que no se le daban a nadie.
- **Lo firmado, protegido como si llevara cartas** (`Registro.sePuedeVender`, `Registro.paraElArmazem`, `Sobrante`, `Caza` al sacar del
  almacén, `EquipoDeBuild` y `DirectorDeEquipo`; v1.318, cambia cómo juega). Desde la v1.318 la firma ya no suma como cartas, pero
  «lleva cartas» sigue mirando las cuatro palabras: un arma forjada no se vende ni se cambia, y una poción hecha por un Alquimista (254)
  no se vende, no va al almacén y no se saca de él para una misión. Para el arma puede convenir (lo invertido en la forja, y la app no
  cuenta sus estrellas); para las pociones, no. En ella no se encaja (el juego no deja), pero forjada sin estrellas ni elemento (la
  segunda palabra en 0) `Encaje` vería un hueco libre en un arma de cuatro: no se vio.
- **El accesorio que cae y las ranuras protegidas** (`EquipoDeBuild.conseguir`; v1.318, poco). Las líneas de comprar y de la mochila no
  van a una ranura con una pieza con cartas o de la build (`protegidas`); las de un accesorio que cae o que se queda, sí.
- **El sombrero de dos ranuras** (`EquipoDeBuild.mejorFuera`; v1.318, poco). Uno de arriba y del medio cuenta en las dos ranuras al
  sumar lo que deja afuera.
- **El resumen de los conjuntos** (`Conjuntos.resumen`, `EquipoDeBuild.conjuntoDeNueva`; v1.318, solo el texto y el puntaje). El que «se
  completa poniéndose X» no mira si X es de su nivel y su clase, y la pieza que completa uno cuenta a su pareja aunque esté en la mochila.
- **Lo que los efectos no leen** (`EfectosDeEquipo`; v1.318, poca certeza). La reducción a distancia (`rdist`) se lee pero no entra en
  `reduccion`; `critRaza` (17 objetos), `fleeP` (13), `splash` (6) y `atkArma` no se leen. `plus` toma el mayor `ignDef` en lugar de
  sumarlos.
- **La DEF del refino** (`Proyeccion.conPiezaPropia`; v1.318, poco). La app da `refino × 0,7` por pieza; el motor, `(Σ 70 × refino + 50)
  / 100` de todas juntas. Difiere en 1 a veces.
- **La forja sin sus estrellas** (v1.318). El motor suma el daño de las estrellas (5 cada una, 40 con tres) y el elemento de la forja; la
  app no los cuenta. Va con lo firmado, arriba.
- **La marca del equipo del mapa** (`EquipoDelMapa.Memoria.anotar`; v1.318, poco). Se anota como puesta antes de que el servidor lo
  confirme: si lo rechaza, la revisión la deja en paz hasta que cambie de mapa.
- **La huella de lo puesto** (`DirectorDeEquipo`; v1.318, poco). Compara las cartas como llegan: `[]` (lo recibido de a uno) y
  `[0, 0, 0, 0]` (la lista) dan otra huella y se vuelve a planear una vez.

- **La mochila repartida entre las misiones aceptadas** (`PilotoDeMisiones.decidirUna`, `decidirRetiro`, `decidirCompra`; v1.317, cambia
  cómo juega). Desde el parche 1.0.4 (23-nov), «os itens da mochila são repartidos entre as missões aceitas, sem contar o mesmo item duas
  vezes». El piloto mira la mochila entera para cada misión: con dos que piden 10 Jellopy y 10 en la mochila, da las dos por cumplidas.
  La segunda espera «objetivos cumplidos, esperando que el servidor la marque lista» (2 min con el turno) hasta que se entrega la primera, y
  recién ahí caza o compra lo suyo. No se traba, pero tarda. Repartirla cambiaría qué compra y cuándo sale a cazar.
- **La `execucao` de un delta** (`EstadoMisionesV2.aplicar`; v1.317, no se vio). El cliente la junta con la anterior (`execucaoDe`): sin
  `aceitas` no la toma, y las vagas, los límites y el contador que no vienen o no son válidos quedan los de antes. La app la reemplaza
  entera. Solo importaría si el servidor manda una `execucao` a medias en un delta.
- **El estado que se vuelve a pedir** (`EstadoMisionesV2.aplicar`, `pedirDeNuevo`; v1.317, poco). Con una parte del estado fuera de orden
  o un delta que no sigue a la revisión que tiene, la app vuelve a pedir el estado entero (CZ 4105) cada vez. El cliente lo pide una sola
  vez (`pediuDeNovo`) hasta que llega uno entero. Es tráfico de más, no una traba.
- **La formación del Pase de Batalla** (`FormacionDelPase.mejora`; v1.317, no se usa). Su comentario dice que nadie activo pierde crédito,
  pero deja perder hasta el 20 % a cada uno. Su único uso, `Caza.revisarFormacionPase`, no lo llama nadie.

- **Los bonos de EXP: ¿se suman o se multiplican?** (`MotorDeCaza.pelea`, `expExtra`; v1.315, poca certeza). La app multiplica la carta
  de raza por la Percepción Mental: con +10 % y +50 %, ×1,65. Los bonos personales del juego (VIP, manuales, Cofre) se suman; si estos
  también, serían ×1,60. En rAthena, en el que se basa el servidor, la Percepción Mental va antes del reparto y las cartas al recibir, o
  sea que se multiplican. El servidor no viene en la copia.
- **El redondeo de la EXP por monstruo** (v1.315, muy poco). El juego redondea hacia abajo dos veces y da al menos 1; la app no
  redondea. Solo se nota con monstruos de 1 a 3 de EXP.
- **La tabla de la diferencia de nivel en `BotTest`** (v1.315, solo la prueba). Es la captura de noviembre (`de: -31`, del 95 % al 10 %
  por debajo de tu nivel). El servidor de ahora manda la del parche 1.0.8, sin castigo por debajo. La app usa la que llega, así que no
  cambia nada.

- **Dos jugadores de fuera en tu grupo** (`CoordinadorDeGrupo.tic`, v1.316, poco probable). Para sacar del grupo al que no es tuyo por el
  nivel, y para pedir la EXP repartida, el líder compara cada nivel solo con los de tus cuentas. Con dos de fuera a más de 15 niveles entre
  ellos y cada uno a 15 o menos de los tuyos, el juego no reparte: el líder no saca a ninguno y pide la EXP repartida cada minuto.
- **El nivel que abre un mapa cuando el catálogo dice 0** (`PlanificadorDeRuta.mapasPara`, `AccesoDelGrupo.abre`; v1.316, no se vio).
  `mapasPara` (y el Pase de Batalla) toman el 0 del catálogo del servidor como «abre a todos»; `AccesoDelGrupo.abre` no lo toma y usa el
  de `juego.json`. Solo pasaría con un mapa que el servidor mande sin `nivelQueAbre`.
- **El caché de `BuildsQueVanJuntas.general`** (v1.316, hoy no pasa). Su clave corta el nivel de partida en 98: desde el 99 devolvería lo de
  desde el 98. Los tiers lo piden desde el 10, el 49 y el 80.
- **La herramienta `herramientas/con-context.py`** (v1.316, hoy no pasa). Escribe las envolturas con `Context` (`*ConContext.kt`). Un
  parámetro con `->` o `>` en su tipo (una lambda, un genérico) corta los que siguen sin avisar, y una función `internal` da una envoltura
  que no compila. Ninguna de las de ahora tiene eso.
- **Las letras de los tiers** (`TiersDeBuilds`, v1.311): la de cada build (Sola, En pareja, En grupo y sus variantes) sale de los puntos sin
  redondear y la de las combinaciones y las etapas, de los redondeados. Con 89,6 puntos una build dice «SS · 90 pts» y una combinación,
  «SSS · 90 pts». Igualarlas cambia letras de la Guía de builds (hay que rehacer `tiers-de-builds.json` y `TiersDeBuildsV298Test`).
- **El aviso de «Jugar a mano»** (`MainActivity.lideraUnGrupo`, v1.311): con el «líder en navegador», el texto del diálogo cuenta a la cuenta
  como líder de su grupo aunque el grupo lo lleve el del navegador (`Caza.liderPedido`, antes en `ServicioCaza`). Solo el texto.
- **El aviso al cambiarle el nombre a un grupo** (`ControladorUi.guardarGrupo`, v1.311): para decir si el líder lo rehace, compara con los
  personajes escritos en cada cuenta (pueden estar vacíos o ser un número de ranura), no con los nombres que dio el juego. Solo el texto.
- **Otros rechazos de la entrada** (`Sesion.procesar`, v1.311): el cliente también escucha 0x083e y 0x0b02 (el código en 4 bytes); la app,
  solo 0x006a y 0x09a5. No se vio que este servidor los mande; si los mandara, la app esperaría al vigía de 45 s y volvería a probar.
- **Detalles del combate** (v1.311, poca certeza): `AvisosDelBot` trata `herdar` distinto del cliente (solo el texto del aviso);
  `AjusteMedido.revisarBasico` borra su marca de una vez antes de que lleguen las habilidades (se corrige sola); `Municion` promedia sin el
  peso de cada aparición; `Roles` tiene el 5 fijo como tope.
- **El límite de 4 cuentas por persona** (v1.312, propuesta): el juego acepta 4 cuentas por persona (misma red o mismo dispositivo, contando
  las que duermen) y cierra las demás con el código 106; la app deja configurar 6. La quinta y la sexta se detienen. Si le tocara a la que
  lleva el autopiloto, se detendrían todas (`Caza`: la principal detenida llama a `detenerTodo`). Avisar al pasar de 4, o no
  detenerlas todas por un 106, cambia cómo juega: queda para Angel.
- **El canal en que está la cuenta** (`Sesion.recibirCanales`, `Canales.leer`, v1.312): al entrar a un mapa el juego manda
  `{canaisDe, aqui, de}` (en qué canal estás y de cuántos); su cliente lo muestra en el minimapa («Canal N»). La app solo lee la lista de
  canales (`canais`) y adivina el canal por el último viaje o el grupo (`lugarConocido`). Leerlo cambiaría adónde vuelve tras un mandado y
  cuándo cambia de canal.
- **La mochila que el servidor manda otra vez entera** (`Sesion`, v1.312): el cliente junta la lista entre su inicio y su fin y la
  reemplaza; la app la suma a lo que tiene (`mochila.poner`) y solo la vacía al entrar al mapa. Si el servidor la mandara otra vez sin un
  objeto que ya no está, ese objeto seguiría en la mochila de la app. No se vio que la mande dos veces en una conexión.
- **Una respuesta del bot con `ok` y `problemas` a la vez** (`Sesion`, v1.312): la app la toma por fallida (la config «no se guardó» y
  vuelve a intentarlo); el cliente, con `ok`, la da por guardada y muestra `avisos` (lee `problemas` solo si falla). No se vio que el
  servidor mande las dos cosas juntas.
- **Detalles del protocolo** (v1.312, poca certeza; los vieron los revisores y no se comprobaron a fondo):
  - El bot (`Bot.kt`): un `ligado` que no viene se lee como «no se sabe» y no se usa el orden por `statusRevision` del cliente; las
    habilidades se cortan en 5 (el cliente usa `limites.skillsNaListaGeral`); una poción sin `abaixoDe` vale 50 en la app y 0 en el cliente.
  - La ficha de la fila (`CA_RAGIDLE_VOLTAR_A_FILA`, 4117), con la que el cliente recupera su lugar tras un corte, no se usa: la app vuelve
    a la fila desde el final.
  - `CZ_ENTER2` lleva la marca del dispositivo en 0; `ZC_STATUS` se lee sin signo.
  - Sin texto en la app: el rechazo 250 del login (en el cliente, que la cuenta se crea con el botón «Crear cuenta») y el 80 al elegir
    personaje (el Bazar de Personajes).
  - No se leen 0x07e1 (`ZC_SKILLINFO_UPDATE2`) ni 0x0086 (`ZC_NOTIFY_MOVE`); 0x02c9 (las invitaciones) parece no llegar nunca (el servidor
    usa 0x02d9). Una invitación a grupo con el grupo apagado se descarta sin contestar.
  - Tras una caída, las habilidades y los atributos pedidos en la conexión anterior (`habPedida`, `atrPedido`) siguen pendientes: a los 4 s
    se dan por saltados. El pase se consulta cada 60 s (el cliente, cada 300 s).
  - `reintentarConfigSinGuardar` no espera a estar en un mapa de caza, y al llegar a un mapa el bot se enciende aunque haya una config sin
    guardar.
- **El tope de velocidad de ataque** (`AjustesDelJuego.AMOTION_MINIMA_MS`, `Luchador.armar`; v1.313, certeza media). En el motor, las clases
  normales llegan a ASPD 195 (`Dm` da 195 porque `tetoDeAspdDaFonte` está apagado): la ventana de estado baja hasta 50 ms. Solo el retraso
  de la acción (`tG`) se queda en 190. La app corta en 100 ms (ASPD 190) y descarta las lecturas del servidor por debajo de 100
  (`sv("ASPD")?.takeIf { it in 100..2000 }`). Pasado ASPD 190, usa la estimación por AGI y DES, sin el equipo ni las pociones. El KDoc de
  `amotionGolpeMs` ya dice «nunca por debajo de ASPD 195». Solo cambia para quien pasa de ASPD 190, y cambia los tiers.
- **La suma de las tasas del retraso** (`Luchador.tasaDelRetraso`, y `yaRapido` en `Maestrias`; v1.313, certeza media). El motor también
  suma:
  - una pasiva del Maestro de Taekwon en el nivel de clase máximo (SG_DEVIL, −30 por nivel);
  - las pociones de velocidad: la Poción de Concentración 100, la Poción para Despertar 150 y la Poción Berserk 200;
  - el Estudio y la Acción Simple (`Dg`, `JC`);
  - lo del Codex.

  Sin ellas, en la cuenta de la app el golpe sale más lento. Con una Poción Berserk y sin la Rapidez a Dos Manos, `yaRapido` puede creer que
  la Rapidez ya está puesta y no sumarla.
- **El crítico** (`MotorDeCaza.pelea`; v1.313, poca diferencia). Tres detalles del motor:
  - con arco, sube el máximo del arma como en el golpe normal (`Al`);
  - con armas de fuego, el crítico no lleva el ATK de la bala (`C1`);
  - el % de daño crítico (`Mm`) va solo sobre los atributos, el arma y el sobre-refino, no sobre el refino, las maestrías ni lo de contra
    raza.
- **El ATK de la Investigación de Armamento y de la Vinculación de Empuñadura** (`Maestrias`, `MotorDeCaza.golpe`; v1.313). El motor los
  suma después del elemento y antes de las cartas (`lO`: `bl` y BS_HILTBINDING ×4). La app suma el de la Investigación con las maestrías,
  antes del elemento, y no cuenta el de la Vinculación. Contra un fantasma con arma neutra, la Investigación 10 suma 5 en la app y 20 en el
  juego. Solo afecta al Herrero.
- **El Ojo de Buitre en el HIT estimado** (`Luchador.armar`; v1.313). El motor suma 1 de HIT por nivel con cualquier arma (`Pc`), y la
  estimación no. Solo afecta a los personajes proyectados: el conectado trae el HIT del servidor.
- **El nivel de los buffs que se leen del servidor** (`Buffs.activoNivel`, `Sesion` cerca de la línea 2506; v1.313, poca certeza). Toma el
  `val1` de ZC_MSG_STATE_CHANGE2/3 como el nivel del buff, pero el servidor manda 1 en muchos (la Bendición, por ejemplo). No se vio un
  paquete en vivo.
- **Los promedios de las tiradas** (`MotorDeCaza`; v1.313, muy poco). La app promedia el ATK del arma y el MATQ como (mín + máx) / 2; el
  motor tira entre el mínimo y el máximo − 1, medio punto menos.
