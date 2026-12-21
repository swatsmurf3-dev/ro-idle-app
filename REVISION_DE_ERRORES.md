# La revisión de errores (cada 6 h)

La hace la sesión de Claude Code «Corrección de errores aplicación», que despierta la tarea programada «RO Idle · buscar y corregir
errores» (a las :26 de 0, 6, 12 y 18 UTC). El procedimiento está en `CLAUDE.md` («La revisión de errores»). Aquí queda hasta dónde llegó,
qué área le toca a la corrida siguiente y lo que vio sin corregir.

## Hasta dónde llegó

- **`main` revisado hasta:** `f3e1ed2` (v1.306, 20-dic-2026): los cambios de la v1.300 a la v1.306. El 21-dic no tenía commits nuevos.
- **Próxima área de la rotación:** 4.
- **Última corrida:** 21-dic-2026, la segunda (v1.308; Angel: «Da una pasada más»), con las áreas 2 y 3.

## La rotación

Un área por corrida, además de lo nuevo de `main`. Al terminar la última se vuelve a la 1.

| # | Área | Archivos | Revisada |
|---|---|---|---|
| 1 | La sesión: conexión, mapa y viajes | `Sesion.kt` (hasta la línea 2200) | 20-dic-2026 (v1.307) |
| 2 | La sesión: el vigía, la config y los mandados | `Sesion.kt` (desde la 2200) | 21-dic-2026 (v1.308) |
| 3 | El protocolo | `Paquetes`, `Bytes`, `Bot`, `ConfigDelJuego`, `Recogidas`, `Casillas`, `Seguridad`, `VersionDelCliente`, `Catalogo*`, `Traductor` | 21-dic-2026 (v1.308) |
| 4 | El combate | `Combate`, `Medidor`, `AjusteMedido`, `CombateObservado`, `LecturaCombate`, `TelemetriaCombate`, `Riesgo`, `Aguante`, `Municion`, `Buffs` | — |
| 5 | Los grupos | `Grupo`, `TusGrupos`, `LoDeCadaUno`, `CadaUno`, `LoQueHaceCadaUno`, `MisionesDelGrupo`, `TiendaEnGrupo`, `BuildsQueVanJuntas` | — |
| 6 | Las misiones | `Piloto`, `Misiones`, `PlanDeMisiones`, `MisionesSolas`, `Jornada`, `PaseDeBatalla`, `FormacionDelPase`, `VerificadorDelPase`, `Album` | — |
| 7 | El equipo | `EquipoDeBuild`, `DirectorDeEquipo`, `Equipo`, `EquipoDelMapa`, `EfectosDeEquipo`, `Conjuntos`, `Encaje` | — |
| 8 | La economía | `Tienda`, `Armazem`, `Despensa`, `Sobrante`, `DeLaMochila`, `Culinaria`, `Botin`, `Recompensas`, `RefinoServidor`, `MandadoDeRefino`, `PlanDeRefino`, `MandadoDePurificacion`, `Fragmentador`, `FragmentosDeCatalizador` | — |
| 9 | El personaje | `Roles`, `Habilidades`, `ReglasHabilidades`, `HabilidadesDeCosto`, `Maestrias`, `Actuaciones`, `Perfiles`, `Build`, `VagasDeAtributos`, `CambioDeClase`, `Aprendizaje`, `Codex`, `PuntosDelCodex` | — |
| 10 | Los mapas | `Torre`, `Plazas`, `Ruta`, `Recomendador`, `PlanDeFarmeo`, `Ignorados`, `CazaPorSuCuenta` | — |
| 11 | Los planes y los bonos | `PlanALargoPlazo`, `Asesor`, `BonoDeExp`, `BonoDeDrop`, `Runas`, `RegistroDeRunas`, `NatalDeLutie`, `ProgresoDiario`, `HistorialRendimiento`, `TiersDeBuilds` | — |
| 12 | El servicio (1) | `ServicioCaza.kt` (hasta la línea 2600) | — |
| 13 | El servicio (2) | `ServicioCaza.kt` (de la 2600 a la 5200) | — |
| 14 | El servicio (3) | `ServicioCaza.kt` (desde la 5200) | — |
| 15 | El autopiloto y las acompañantes | `Autopiloto`, `Acompanante`, `FarmeoDeEquipo`, `LoQueHaceLaApp` | — |
| 16 | El registro y la pantalla | `Registro`, `ControladorUi`, `ui/Modelo` | — |
| 17 | La app por fuera | `MainActivity`, `Preferencias`, `Credenciales`, `Seguridad`, `Actualizador`, `RedOkHttp`, `JuegoActivity`, `CrearCuenta*`, `FlujoDeCuentaNueva`, `Personajes`, `Hud` | — |
| 18 | Las pantallas | `ui/*` | — |

## Lo corregido

(Cada corrida que corrige algo deja aquí una línea con su versión.)

- **v1.307** (20-dic-2026): el código 6 al entrar es el mantenimiento del juego, no una suspensión (vuelve a intentar, sin aviso; antes se
  detenía con todas las cuentas); la cuenta que agregas en el lugar de una que quitaste ya no lleva el grupo; la hoja de un grupo sigue a sus
  cuentas aunque la app las cambie de lugar al reconectar; «Que lo lleve» no sale en la cuenta que ya lo lleva.
- **v1.308** (21-dic-2026): el botín del Codex se pide otra vez en cada conexión (antes, una sola vez en la vida de la sesión) y sus páginas se
  juntan de cero; el lugar 0 de la fila de entrada (venció) vuelve a entrar en vez de esperar para siempre; el código 106 dice que se alcanzó
  el límite de 4 cuentas por persona; la tabla de tamaños trae los 9 paquetes nuevos del cliente (el resultado del Taller de Sombreros se
  tragaba lo que venía detrás) y su herramienta vuelve a encontrar la función del cliente; el diagnóstico cuenta solo los guardados de la
  config de la última hora; el estilo de misiones se llama «Solo objetos», como en el juego en español, no «Só itens».

## Sospechas (para Angel)

Lo que parece mal pero no es seguro, o cambiaría cómo juega la app: no se tocó.

- **Las letras de los tiers** (`TiersDeBuilds`, v1.307): la de cada build (Sola, En pareja, En grupo y sus variantes) sale de los puntos sin
  redondear y la de las combinaciones y las etapas, de los redondeados. Con 89,6 puntos una build dice «SS · 90 pts» y una combinación,
  «SSS · 90 pts». Igualarlas cambia letras de la Guía de builds (hay que rehacer `tiers-de-builds.json` y `TiersDeBuildsV298Test`).
- **El aviso de «Jugar a mano»** (`MainActivity.lideraUnGrupo`, v1.307): con el «líder en navegador», el texto del diálogo cuenta a la cuenta
  como líder de su grupo aunque el grupo lo lleve el del navegador (`ServicioCaza.liderPedido`). Solo el texto.
- **El aviso al cambiarle el nombre a un grupo** (`ControladorUi.guardarGrupo`, v1.307): para decir si el líder lo rehace, compara con los
  personajes escritos en cada cuenta (pueden estar vacíos o ser un número de ranura), no con los nombres que dio el juego. Solo el texto.
- **Otros rechazos de la entrada** (`Sesion.procesar`, v1.307): el cliente también escucha 0x083e y 0x0b02 (el código en 4 bytes); la app,
  solo 0x006a y 0x09a5. No se vio que este servidor los mande; si los mandara, la app esperaría al vigía de 45 s y volvería a probar.
- **Detalles del combate** (v1.307, poca certeza): `AvisosDelBot` trata `herdar` distinto del cliente (solo el texto del aviso);
  `AjusteMedido.revisarBasico` borra su marca de una vez antes de que lleguen las habilidades (se corrige sola); `Municion` promedia sin el
  peso de cada aparición; `Roles` tiene el 5 fijo como tope.
- **El límite de 4 cuentas por persona** (v1.308, propuesta): el juego acepta 4 cuentas por persona (misma red o mismo dispositivo, contando
  las que duermen) y cierra las demás con el código 106; la app deja configurar 6. La quinta y la sexta se detienen. Si le tocara a la que
  lleva el autopiloto, se detendrían todas (`ServicioCaza`: la principal detenida llama a `detenerTodo`). Avisar al pasar de 4, o no
  detenerlas todas por un 106, cambia cómo juega: queda para Angel.
- **El canal en que está la cuenta** (`Sesion.recibirCanales`, `Canales.leer`, v1.308): al entrar a un mapa el juego manda
  `{canaisDe, aqui, de}` (en qué canal estás y de cuántos); su cliente lo muestra en el minimapa («Canal N»). La app solo lee la lista de
  canales (`canais`) y adivina el canal por el último viaje o el grupo (`lugarConocido`). Leerlo cambiaría adónde vuelve tras un mandado y
  cuándo cambia de canal.
- **La mochila que el servidor manda otra vez entera** (`Sesion`, v1.308): el cliente junta la lista entre su inicio y su fin y la
  reemplaza; la app la suma a lo que tiene (`mochila.poner`) y solo la vacía al entrar al mapa. Si el servidor la mandara otra vez sin un
  objeto que ya no está, ese objeto seguiría en la mochila de la app. No se vio que la mande dos veces en una conexión.
- **Una respuesta del bot con `ok` y `problemas` a la vez** (`Sesion`, v1.308): la app la toma por fallida (la config «no se guardó» y
  vuelve a intentarlo); el cliente, con `ok`, la da por guardada y muestra `avisos` (lee `problemas` solo si falla). No se vio que el
  servidor mande las dos cosas juntas.
- **Detalles del protocolo** (v1.308, poca certeza; los vieron los revisores y no se comprobaron a fondo):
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
