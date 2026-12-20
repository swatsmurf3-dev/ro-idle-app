# La revisión de errores (cada 6 h)

La hace la sesión de Claude Code «Corrección de errores aplicación», que despierta la tarea programada «RO Idle · buscar y corregir
errores» (a las :26 de 0, 6, 12 y 18 UTC). El procedimiento está en `CLAUDE.md` («La revisión de errores»). Aquí queda hasta dónde llegó,
qué área le toca a la corrida siguiente y lo que vio sin corregir.

## Hasta dónde llegó

- **`main` revisado hasta:** `f3e1ed2` (v1.306, 20-dic-2026): los cambios de la v1.300 a la v1.306.
- **Próxima área de la rotación:** 2.
- **Última corrida:** 20-dic-2026, la primera (v1.307).

## La rotación

Un área por corrida, además de lo nuevo de `main`. Al terminar la última se vuelve a la 1.

| # | Área | Archivos | Revisada |
|---|---|---|---|
| 1 | La sesión: conexión, mapa y viajes | `Sesion.kt` (hasta la línea 2200) | 20-dic-2026 (v1.307) |
| 2 | La sesión: el vigía, la config y los mandados | `Sesion.kt` (desde la 2200) | — |
| 3 | El protocolo | `Paquetes`, `Bytes`, `Bot`, `ConfigDelJuego`, `Recogidas`, `Casillas`, `Seguridad`, `VersionDelCliente`, `Catalogo*`, `Traductor` | — |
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
