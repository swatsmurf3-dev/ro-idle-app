# Grupo cruzado: informe

Entrego las tres builds del Cruzado, todas con `"reemplaza": true` y el mismo id que en la app:

| id | nombre |
|---|---|
| `templario-crux` | Cruzado — Crux Divinum (espada y escudo) |
| `templario-gc` | Cruzado — Crux Magnum (INT/VIT) |
| `templario-lanca` | Cruzado — Lanza de dos manos en Peco Peco (Rapidez con Lanza y Crux Divinum) |

Validador: `node validar.mjs salida/cruzado.json` da **0 errores y 0 avisos**.

Los scripts están en `BUILDS/trabajo-cruzado/`. Cada comparación tiene su `.mjs` y su resultado en un `.txt` con el mismo nombre. `comun.mjs` evalúa con el motor y guarda en `cache.json`. El JSON lo arman `def-final.mjs`, `calculos.mjs` (que deja `calculos.json`) y `generar.mjs`.

## Método
- Se usó `simularSustentado` del motor, con 4 semillas por objetivo y 3 objetivos por nivel.
- «ab/h» es la estimación de una hora del propio motor (campo `hora`). Como el bot caza durante horas, se eligió por ab/h. «ab/min» son los abates del primer minuto, con el SP lleno.
- «Con el monstruo pegando» es la misma caza recibiendo golpes, con Poción Blanca al 50 % (Naranja hasta el 46). «Caídas» cuenta las corridas en las que muere.
- Bloqueo y Rapidez con Lanza los mantiene la app sola (son apoyo), así que entran como status.
- Objetivos por nivel (de mapas que abren a ese nivel o antes):

| nivel | objetivos |
|---|---|
| 40 | Zenorc, Orco Esqueleto, Presente |
| 55 | Esqueleto Prisionero, Injustiçado, Isis |
| 70 | Druida Maligno, Khalitzburg, Alma Penada |
| 85 | Massacre, Kavach Icarus, Duque Búho |
| 99 | Zakudam, Hell Apocalypse, Necromante |

- Supuestos de nivel de clase:
  - Espadachín: job 50 al 46 (los 49 puntos gastados); Cruzado desde el 47.
  - Cruzado: job 1 al 47, 13 al 55, 20 al 60, 30 al 70, 40 al 80, 45 al 85 y 50 desde el 90.
- Refino seguro: armas de nivel 2 a +6 y de nivel 3 a +5; armadura y escudo a +4.
- Los cálculos van sin cartas: las cartas son objetivo y la app no las pone.
- El bot usa cada habilidad al nivel aprendido.

## Común a las tres: Espadachín (1–46)
- **Habilidades (49):** Golpe Fulminante 5 → Pericia con Espada 10 → Golpe Fulminante 10 → Recuperación de HP 10 → Impacto Explosivo 10 → Provocar 5 → Vigor 4.
- **Atributos de Espadachín** (`fase1d-sw`, ab/h sumando 20, 30, 40 y 46):

  | reparto | ab/h |
  |---|---|
  | STR/DEX/INT (el que se usa) | 2.170 |
  | oficial | 2.046 |
  | con AGI 0,3 × nivel | 2.215 (+2 %) |

  La AGI se queda fuera porque nunca baja y después no sirve en el Crux Divinum.
- **Arma de 27 a 46** (`fase3c-sw-armas`, ab/h sumando 30, 40 y 46):

  | arma | ab/h |
  |---|---|
  | Tsurugi +5 | 1.213 (+14,6 %) |
  | Sable de Impacto +6 | 1.059 |

  La Flamberge da un 5 % más en el motor, pero el Espadachín no la puede usar (lo marcó el validador). Entra en el 47.
- **Escudo:** el Escudo (112.000 z) y el Broquel dan los mismos ab/h; el Escudo solo ahorra un 3 % de pociones. Hasta el 46 va el Broquel.
- **Equipo de la plaza** (5 fases para que ninguna pieza pida más nivel del que empieza su fase):
  - Main Gauche (1–13), Sable de Impacto (14–26) y Tsurugi (27–46).
  - Gafas de Protección (DEF 5 por 40 z), Ropa de Baño y luego Cota de Malla, Sobrepeliz, Botas y Cinturón con ranura para la Carta Mantis.

## templario-crux
**Atributos** (`fase3b-crux-atr`: Flamberge +5, Bloqueo puesto, sumando 70, 85 y 99):

| reparto | al 99 | ab/h | con el monstruo pegando | Pociones Blancas/min (suma) | caídas |
|---|---|---|---|---|---|
| **elegido** (STR 0,95 · DEX 0,55 · INT 0,65 × nivel, VIT con lo que sobra) | 94/1/48/64/54/1 | **397,3** | **346,6** | 32,3 | 0 |
| VIT 0,6 × nivel | 94/1/59/54/54/1 | 368,4 | 328,7 | 29,6 | 0 |
| VIT 0,7 × nivel | 94/1/69/46/50/1 | 350,7 | 317,1 | 26,9 | 0 |
| oficial | 80/20/90/25/50/1 | 270,2 | 248,1 | 18,0 | 0 |

- **Cuadrícula previa** (`fase1b`/`fase1c`: Tsurugi, sin Bloqueo, sumando 55, 70, 85 y 99):
  - oficial 384; STR/INT 472; STR 0,95 · DEX 0,5 · INT 0,6 → 512; STR 0,95 · DEX 0,6 · INT 0,7 → 560.
  - El elegido queda entre los dos mejores, con algo más de VIT.
- **Por qué INT:** no sube el daño (3.267 por uso al 70 con INT 1 o 39), pero paga el SP. Al 70, STR/VIT con INT 1 mata 70,8 por hora y STR/INT 98,3 (+39 %).
- **Fases (7):**

  | niveles | metas (STR/AGI/VIT/INT/DEX/LUK) |
  |---|---|
  | 1–20 | 19/1/19/13/11/1 |
  | 21–35 | 33/1/21/23/19/1 |
  | 36–46 | 44/1/24/30/25/1 |
  | 47–60 | 57/1/29/39/33/1 |
  | 61–75 | 71/1/36/49/41/1 |
  | 76–89 | 85/1/41/58/49/1 |
  | 90–99 | 94/1/48/64/54/1 |

  A ningún corte le sobran más de 3 puntos.

**Puntos del Cruzado** (`fase3-crux-hab`, ab/h y con el monstruo pegando, sumando 62, 70, 78, 85 y 99):

| opción | ab/h | con el monstruo pegando |
|---|---|---|
| **A: Fe 10, Crux 10, Bloqueo 10, Medicar 1, Protección Divina 3, Flagelo 5, Curar 10** | **618,8** | 543,6 |
| B: Escudo Reflector 10 en lugar de la rama de Curar | 605,1 | 555,7 |
| B2: Reflector + Flagelo 2 (Fe 7) | 606,7 | 556,0 |
| C: Flagelo 10 + Curar 5 | 621,6 | 548,8 |

- A, B y C empatan (±2 %). Gana A porque Curar sostiene sin pociones y el motor no lo cuenta. Es lo que hace la oficial.
- **Crux Divinum al 10:** gana en las horas a los niveles 5, 7 y 8 (al 70: 146,9 / 140,2 / 142,6 contra 136,6 del 5).
- **Bloqueo 10:** con el Druida, el daño por minuto baja de 4.980 a 3.750; con el Khalitzburg, de 16.521 a 11.362. Las pociones bajan un 35–45 % (`sonda15`).
- **Flagelo del Mal 5:** +9 % de ab/h contra no-muertos y demonios al 70 (`sonda16`).
- **Orden:** Fe 7 → Crux Divinum 10 → Fe 10 → Bloqueo 10 → Medicar → Protección Divina 3 → Flagelo 5 → Curar 10.

**Armas** (`fase2`, ab/h sumando 55, 70, 85 y 99):

| arma | ab/h |
|---|---|
| Flamberge +5 (la plaza, sin ranura) | **570,9** |
| Tsurugi +5 | 546 |
| Haedonggum +5 | 542,4 |
| Sable +5 | 535,7 |
| Sable de Impacto +6 | 488 |

- **Con cartas** (`fase2b`):

  | arma y cartas | ab/h |
  |---|---|
  | Sable +5 con Andre y Andre | **628,3** (+10 %) |
  | Sable +5 con Andre e Hidra | 614 |
  | Tsurugi con Esqueleto Obrero | 604 |
  | Tsurugi con Andre | 597 |
  | Tsurugi con Minorous | 595 |
  | Tsurugi con Hidra | 581 |
  | Tsurugi con Strouf | 558 |

  La Carta Zipper (chupa SP) baja a 446–478.
- **Defensa** (`fase2c`):
  - Raydric en la capa: −21 % de daño al 70 y −15 % al 99. Es la mejor.
  - Hodremlin en el escudo: −14 %. Sapo de Thara: −10 % al 99.
  - Dos Mantis: +4,4 % de ab/h al 70. Dos Zerom: +2,9 %.
  - Las Sandalias con Matyr, Verit o Sohee y las Botas de Vidar casi no cambian los abates.

## templario-gc
**Atributos** (`fase1-gc` y `fase1b-gc`: Crux Magnum 10, sumando 70, 85 y 99):

| reparto | al 99 | ab/h | con el monstruo pegando | caídas |
|---|---|---|---|---|
| **elegido** (VIT 0,9 · INT 0,75 · DEX 0,35 × nivel, STR 35) | 35/1/89/90/35/1 | **463,7** | 379,6 | **0** |
| VIT 0,8 · INT 0,85 | 35/1/79/99/35/1 | 545,1 | 386,1 | 3 (al 85) |
| VIT 0,75 · INT 0,9 | 35/1/74/99/35/1 | 610,6 | 404,5 | 4 (al 85) |
| INT 0,95 · DEX 0,45 | 35/1/79/94/45/1 | 556,5 | 395,2 | 4 (al 85) |
| oficial | 35/1/90/73/60/1 | 326,1 | 302,2 | 0 |
| app | 40/1/82/80/58/3 | 348,0 | 297,8 | 0 |

- Con más INT mata más, pero cae al 85. El elegido es el que más mata sin caer.
- **Fases:**

  | niveles | metas (STR/AGI/VIT/INT/DEX/LUK) |
  |---|---|
  | 1–20 | 20/1/18/15/8/1 |
  | 21–35 | 35/1/28/17/14/1 |
  | 36–46 | 35/1/37/33/18/1 |
  | 47–60 | 35/1/54/46/21/1 |
  | 61–75 | 35/1/68/63/26/1 |
  | 76–89 | 35/1/80/79/31/1 |
  | 90–99 | 35/1/89/90/35/1 |

- **Crux Magnum contra Crux Divinum 6** (`calculos`, media de 3 objetivos):

  | nivel | Crux Magnum | Crux Divinum 6 |
  |---|---|---|
  | 62 (Crux Magnum 5) | 139,7 | 92,4 |
  | 70 | 155,9 | 93,6 |
  | 85 | 187,5 | 106,5 |
  | 99 | 127,8 | 58 |

  Con Crux Magnum, al 85 un uso pega 35.074 a Massacre (6 golpes). Cuesta unos 3.640 HP de 10.468 y 100 SP (`fase2-gc-def`, `sonda18`).
- **Orden:** Fe 7 → Crux Divinum 6 → Fe 10 → Crux Magnum 10 (~67) → Bloqueo 4 → Medicar → Protección Divina 3 → Flagelo 5 → Curar 10. Es la oficial con Bloqueo 4 adelantado: bloquea desde el ~71 en lugar del 90.
- **Arma:** Flamberge +5 ≥ Haedonggum +5 por un 1–1,5 % (al 70 y al 85; `sonda17`). La Lanza de dos manos pega más por uso, pero deja sin escudo ni Bloqueo.
- **Equipo** (al 85, `fase2-gc-def`):
  - Sohee en las Sandalias con ranura: +5,6 % de ab/h (190 contra 180).
  - Dos Cinturones con Espora: +4,4 % con el monstruo pegando y −5 % de pociones.
  - Raydric: −21 % de daño. Hodremlin: −14 %.
  - Escudo Espejado, Vestido de Boda y Manto de Seda: más MDEF, pero menos abates y más daño recibido.
  - Angeling: baja el HP por uso (3.639 a 2.086), pero los ab/h caen de 180 a 144. Se descartó.

## templario-lanca
**Atributos** (`fase1-lanca`: Lanza +5, sumando 55, 70, 85 y 99):

| reparto | al 99 | ab/h | con el monstruo pegando |
|---|---|---|---|
| STR 0,9 · AGI 0,5 · DEX 0,5 · INT 0,45 | 89/50/51/45/50/1 | 641,4 | 549,0 |
| STR 0,95 · DEX 0,55 · INT 0,6 (sin AGI) | 94/1/54/59/54/1 | 639,5 | 539,0 |
| STR 0,9 · AGI 0,6 · DEX 0,35 · INT 0,4 | 89/59/58/40/35/1 | 605,1 | 545,6 |
| app (AGI/STR) | 80/80/44/1/58/3 | 580,1 | 478,9 |
| STR 0,9 · AGI 0,8 sin INT | 89/79/54/1/35/1 | 572,5 | 479,5 |

- El elegido (STR 0,9 · AGI 0,6 · DEX 0,45 · INT 0,45 × nivel; 89/59/45/45/45/1 al 99) queda entre los dos primeros con AGI. Con INT, el Crux Divinum sale más veces.
- **Fases:**

  | niveles | metas (STR/AGI/VIT/INT/DEX/LUK) |
  |---|---|
  | 1–20 | 18/12/17/9/9/1 |
  | 21–35 | 32/21/17/16/16/1 |
  | 36–46 | 41/28/22/21/21/1 |
  | 47–60 | 54/36/26/27/27/1 |
  | 61–75 | 68/45/32/34/34/1 |
  | 76–89 | 80/53/41/40/40/1 |
  | 90–99 | 89/59/45/45/45/1 |

- **Supervivencia** (`fase3b-lanca-vit`):
  - Al 78, Massacre la tumba en 3 de 4 corridas. Al 85 y al 99 no cae.
  - Con VIT 0,55 × nivel no cae al 78, pero mata un 7–9 % menos al 85 y un 11–12 % menos al 99.
  - Se queda el reparto elegido y el riesgo va en los cuidados.
- **Orden** (`fase2-lanca`):

  | nivel | Crux Divinum 10 primero (orden B) | Pericia y Rapidez con Lanza primero (orden A) |
  |---|---|---|
  | 55 | **135** | 100 |
  | 58 | **160,9** | 100 |
  | 62 | **183,8** | 120 |
  | 66 | **197,7** | 135 |
  | 70 | 210,8 | 237,5 |

  Al 70 el orden A gana unos niveles; desde el ~78 los dos tienen lo mismo. Poner Crux Divinum solo al 5 primero (orden E, `fase3-lanca`) empata en ab/h y pierde un 2 % con el monstruo pegando.
- **Cambio de arma** (orden B, `fase3-lanca`, ab/h):

  | nivel | Flamberge + Escudo | Lanza +5 |
  |---|---|---|
  | 58 | 164 | 160,9 |
  | 62 | 126,2 | 144,7 |
  | 66 | 144,3 | 200 |
  | 70 | 127,3 | 176,8 |

  Por eso hay espada y escudo hasta el 59 y Lanza desde el 60 (empieza Pericia con Lanza).
- **Lanzas** (sumando 70, 85 y 99):

  | lanza | ab/h | con el monstruo pegando |
  |---|---|---|
  | Lanza +5 (la plaza, sin ranura) | 538,3 | 484,8 |
  | Alabarda +5 | 517,8 | 472,0 |
  | Alabarda +5 con Minorous | **564,9** | **515,3** |
  | Tridente +5 con dos Andre | 564,4 | 510,4 |
  | Alabarda +5 con Andre | 547,6 | 491,4 |

- **Contra templario-crux** (mismos objetivos al 70, 85 y 99): mata un 35 % más por hora (538 contra 397) y un 40 % más con el monstruo pegando (485 contra 347). A cambio no tiene Bloqueo ni Curar.

- **En el Peco Peco (v1.279).** Para Montar Peco Peco 1 y Maestría de Caballería 5 (6 puntos) deja Flagelo del Demonio 5 y un nivel
  de Protección Divina (3 → 2); Fe 10 se queda, así no pierde HP (con Fe 9 perdería 218 al 99). Aguante ya lo tenía (4). Orden del
  Cruzado desde Rapidez con Lanza 10: Fe 10, Medicar 1, Montar Peco Peco 1, Maestría de Caballería 5 (nivel de clase 48) y Protección
  Divina 2. Medido con el motor de hoy (`simularSustentado`, monstruo pegando, Poción Blanca al 50 %, Rapidez con Lanza 10 puesta),
  abates por hora contra la de antes con todo aprendido:

  | nivel | monstruo (tamaño, raza) | antes, a pie | en el Peco Peco | |
  |---|---|---|---|---|
  | 85 | Massacre (mediano, no-muerto) | 85 | 85 | +0,5 % |
  | 85 | Kavach Icarus (mediano) | 451 | 448 | −0,7 % |
  | 85 | Duque Coruja (grande, demonio) | 155 | 145 | −6,5 % |
  | 99 | Zakudam (grande) | 205 | 206 | +0,4 % |
  | 99 | Hell Apocalypse (grande) | 83 | 85 | +1,6 % |
  | 99 | Necromante (mediano, no-muerto) | 54 | 57 | +6,8 % |

  Sumando los seis, lo mismo (+0,3 %); contra el Archdam al 99, +6 %. Contra no-muertos y demonios a pie mataría menos que antes (sin
  Flagelo: −10 % contra Massacre y el Duque Coruja al 85, −4 % contra el Necromante al 99); montada lo recupera, salvo contra los
  demonios. Al 85 de verdad (nivel de clase 45) la de antes aún no tenía Flagelo y la nueva aún va a pie: matan lo mismo y la nueva
  bebe 0,7 Pociones Blancas/min más contra Massacre (le falta Protección Divina). A favor: carga 1.000 más y camina más rápido. Los
  números de la tabla de abajo son los de antes (a pie).

## Cálculos del JSON (motor, media de 3 objetivos por nivel)

| build | 40 | 55/62 | 70 | 85 | 99 |
|---|---|---|---|---|---|
| crux, ab/h | 273 (Golpe Fulminante, Tsurugi +5) | 173,6 | 146,9 | 159 | 96,2 |
| gc, ab/h | 237,5 | 139,7 (al 62, Crux Magnum 5) | 155,9 | 187,5 | 127,8 |
| lanza, ab/h | 280 | 172,9 | 176,8 | 223,2 | 143 |
| crux, Pociones Blancas/min | 9,9 (Naranjas) | 11,9 | 5,8 | 20,6 | 5,8 |
| gc, Pociones Blancas/min | 8,1 (Naranjas) | 10,8 | 7,0 | 20,1 | 10,8 |
| lanza, Pociones Blancas/min | 9,1 (Naranjas) | 10,9 | 7,6 | 20,2 | 5,9 |

Ninguna cae en estos objetivos. Cada cálculo del JSON da contra un monstruo concreto el daño por uso, el dps de una hora, el dps del primer minuto, los abates por minuto y por hora, cuándo se acaba el SP, el HP, SP, FLEE y HIT, y las pociones.

## Lo que no se pudo simular
- **Curar.** El motor no cura con habilidades. La app lo pone en apoyo, cura bajo el 50 % de HP y gasta SP del ataque.
- **Golpes en área.** El motor pelea uno contra uno y sin caminar. Crux Magnum e Impacto Explosivo golpean a todos los que rodean al personaje, así que su ventaja en grupos está subestimada.
- **Poción Azul** (50 z en la plaza). Los cálculos van sin pociones de SP.
- **Bloqueo en el Espadachín.** No hay Bloqueo antes del 47 y por eso no entra en los cálculos del 40.
- **Vigor y Provocar.** No cambian nada en el motor. Están por prerrequisito y para cerrar los 49 puntos.
- **Cartas.** Son objetivo: la app no las inserta. Los cálculos van con el equipo de la plaza, más las Botas de Vidar y el Manteau con ranura en la fase final, que también son objetivo.
