# Grupo pistolero: informe

Se entregan las 7 builds del grupo, todas con `"reemplaza": true` y el id de la app (`justiceiro-rifle` no se toca):

| id | nombre | estilo en una línea |
|---|---|---|
| `justiceiro-pistola` | Revólver híbrido (Desperado y golpe normal) | DEX/AGI, desde el 56 VIT 11 e INT 11–31 |
| `justiceiro-autoataque` | Revólver AGI/DEX (golpe normal) | pasivas primero, AGI casi a la par de la DEX, INT 8–12, VIT 1 |
| `justiceiro-desperado` | Desperado de área (VIT e INT a la par) | para 3+ monstruos pegados, VIT = INT (24 al 70, 38 al 99) |
| `justiceiro-rifle-crit` | Rifle de ataque sostenido (AGI/DEX) | Ciclón → Carabina; el crítico se probó y pierde |
| `justiceiro-gatling` | Ametralladora con Ataque Gatling | revólver hasta el 55, Errante con Gatling 5 (a mano) |
| `justiceiro-escopeta` | Escopeta (Control de Multitud y Ataque Total) | Control 10 y Ataque Total 5, AGI/DEX |
| `justiceiro-granadas` | Lanzagranadas con esferas elementales | escopeta hasta el 51, Destruidora 52, Inferno 65 |

Validador: `node validar.mjs salida/pistolero.json` → **0 errores, 0 avisos**. (Cada build tiene una fase de equipo «Aprendiz» 1–9 con `"clase": "Novice"`: el Aprendiz no puede usar armas de fuego, y así el arma de la fase 10–24 ya no pide un nivel mayor que el inicio de su fase.)

Scripts y resultados: `BUILDS/trabajo-pistolero/`. Sesión 1 (se reutilizó): `res/` (pistola, desperado de área, gatling). Sesión 2: `def2.mjs` (órdenes y métrica), `comparar2.mjs` (repartos), `variantes2.mjs` (armas, cartas, equipo), `orden2.mjs` (orden temprano), `sobrevive.mjs` (supervivencia), `medir.mjs` + `generar.mjs` (arman el JSON con los cálculos), resultados en `res2/` y los hallazgos de las sondas en `res2/hallazgos.txt`.

## Métrica

- **EXP/h efectivo** (la de la sesión 1, ampliada): para cada mapa abierto al nivel (monstruos con 10 o más en el mapa, nivel medio entre nivel−32 y nivel+12, sin covils de jefes) se suman los abates por hora del motor (`simularSustentado`, campo `hora`: caza larga sin SP de sobra) y la EXP de cada monstruo según cuántos hay; se multiplica por `min(1, barra/4)`, donde **barra** = monstruos que mata antes de caer sin pociones contra el peor monstruo del mapa. La puntuación es la media de los 3 mejores mapas. Contra cada monstruo se usa el ataque que más abates por hora da (como el plan de la app, que elige por monstruo la habilidad que más tiempo ahorra por SP).
- **Desperado de área**: escenario aparte de la sesión 1 (`aoe.mjs`): 3 monstruos pegados, el daño medio del Desperado a cada uno multiplicado por 3, y el daño que llega de los 3 con la esquiva que baja un 10 % por atacante desde el tercero.
- **Supervivencia** (`sobrevive.mjs`, como el modelo del bardo): el monstruo pega, Poción Blanca al 50 % de HP, 4 corridas de 60 s; «cae x/4».
- Equipo de las comparaciones: el de la plaza a +0 (Turbante, Cuatro-Ojos, Abrigo, Sobrepeliz, Botas, 2 Cinturones), sin cartas. La lista de mapas de cada corrida se arma con el primer reparto y los demás se miden en esos mapas.
- Nivel de clase supuesto: Aprendiz job 10 al base 10; Pistolero job 4 al 12, 20 al 25, 35 al 40, 45 al 55, 55 al 70, 63 al 85 y 70 al 99.

## Hallazgos que valen para todo el grupo

1. **En la caza larga manda el golpe normal.** Con INT 1 el SP de las habilidades se acaba a los 1–10 s y el resto de la hora es golpe normal: contra un solo monstruo, al 55, Ráfaga Certera 10 suma un 3 % y Desperado 10 un 6 % sobre el golpe normal solo (Zumbi: 1.494 → 1.539 → 1.580 abates/h). Por eso **DEX y AGI** ganan en casi todos los estilos, y las pasivas (Reacción en Cadena, Ataque Concentrado) van antes que los ataques.
2. **Desperado gana a Ráfaga Certera también contra uno solo**: +3 a +14 % de abates/h (al 70: Raydric 96 → 109; Guerrero Wootan 226 → 242; Wood Goblin 127 → 145). Daño por uso al 70 contra Raydric: Ráfaga 2.713, Desperado 4.897 (3,4 ondas).
3. **Multiplicadores de este juego** (`ajustes-por-clase.json` del motor): Ráfaga, Desperado y Rastrear ×2; Control de Multitud, Ataque Total, Disparo Espalhado, Mina y Ataque Triple solo ×1,1. Por eso la escopeta queda muy por debajo.
4. **La ametralladora tiene la misma velocidad base que el revólver** en el motor (0,82 golpes/s con AGI 1) y pega 82 contra 122 del Rayo Rojo (el revólver suma Reacción en Cadena). Ataque Gatling 10: daño ×2,1, +12 de ASPD y FLEE −50.
5. **Lo que la app hace con el Pistolero** (lectura de `Roles.kt`, sin tocar nada): elige por monstruo la habilidad que más tiempo ahorra por SP; Ataque Triple aprendido entra en las listas y **apaga Aumentar Precisión**, igual que Bala Mágica, Tiro Bombiña y Atirar Moedas si los elige; Ataque Gatling, Resistencia Final y Pánico se encienden **a mano**; Mina del Pistolero, Desarmar y Ataque Certero no se simulan y la app no los pone. → Ninguna build aprende Triple, Bala Mágica, Tiro Bombiña ni Atirar Moedas.
6. **Disparo Espalhado no sale con lanzagranadas** (los requisitos del juego piden escopeta), aunque la app lo considere compatible.
7. **El crítico no paga**: con rifle, la LUK rinde menos que la AGI (−10 % al 85, −9 % al 99) y los rifles de crítico no superan a la Carabina (abajo).
8. **Munición**: la app la elige y compra; en `municao` va Proyectil (13200) con Plata y Sanguinario de alternativas, y las Esferas en el lanzagranadas. Las Balas de la Cuenta (9000136/9000137) no están en la lista de objetos de la wiki y el validador las rechaza: se nombran en el texto.

## 1. `justiceiro-pistola` — Revólver híbrido

Fases: 1–25 `1/8/3/1/43/1` · 26–40 `1/14/7/1/60/1` · 41–55 `1/28/11/1/75/1` · 56–70 `1/49/11/11/85/1` · 71–85 `1/64/11/16/99/1` · 86–99 `1/90/11/31/99/1` (sobran 0–5 puntos).

| nivel | reparto | EXP/h efectivo | |
|---|---|---|---|
| 55 | **1/28/11/1/75/1** | **293.521** | elegido |
| | 1/32/1/1/75/1 | 293.210 | igual |
| | 1/28/1/11/75/1 | 287.369 | el INT aún no paga |
| 70 | **1/49/11/11/85/1** | **553.403** | elegido |
| | 1/50/1/16/85/1 | 530.470 | −4 % |
| | 1/55/1/1/85/1 | 459.498 | −17 % |
| | 1/62/1/1/80/1 (mejor de la sesión 1, que medía con Ráfaga) | 410.852 | −26 % |
| | app 1/45/27/27/75/7 | 433.417 | −22 % |
| | oficial 14/50/35/1/70/14 | 306.371 | −45 % |
| 85 | **1/64/11/16/99/1** | **806.569** | elegido |
| | 1/71/1/1/99/1 | 683.721 | −15 % |
| | app 1/57/34/34/88/10 · oficial 17/60/42/1/85/17 | 636.045 · 463.471 | |
| 99 | **1/90/11/31/99/1** | **1.499.756** | elegido |
| | 1/96/1/20/99/1 | 1.458.886 | −3 % |
| | 1/92/1/31/99/1 | 1.348.234 | −10 % (sin VIT) |
| | 1/98/11/1/99/1 | 1.172.288 | −22 % (sin INT) |
| | app 1/65/40/40/99/10 (deja 55 puntos) · oficial 20/70/50/1/99/20 | 1.001.136 · 673.995 | |

Orden de habilidades (`orden2.mjs`, 8 mejores mapas): Reacción en Cadena 10 primero da 44.053 al 20 (13 puntos) contra 33.929 con Ráfaga primero (+30 %); al 28, 72.545 (Cadena + Concentrado) contra 50.875; al 40 y al 50 las variantes quedan a menos de un 5 %. Orden final: Concentrado 1 → Cadena 10 → Ráfaga 5 → Desperado 10 → Concentrado 10 → Ráfaga 10 → Ojos 10 → Cara o Cruz 4 → Aumentar Precisión → Cara o Cruz 5 → relleno (Rastrear 8, Herir 5).

Armas y cartas (`variantes2.mjs`):

| nivel 55 (1/28/11/1/75/1) | vs Rayo Rojo +0 | nivel 85 (1/71/1/1/99/1) | vs Rayo Rojo +0 |
|---|---|---|---|
| Rayo Rojo + Andre | **+14,6 %** | Rayo Rojo + Esqueleto Obrero | **+15,4 %** |
| Rayo Rojo + Esqueleto Arquero | +11,1 % | Rayo Rojo + Andre | +9,8 % |
| Rayo Rojo +5 | +11,8 % | Rayo Rojo + Hidra / + Esq. Arquero | +9,1 % / +8,8 % |
| Rayo Rojo + Lobo del Desierto / Esq. Obrero | +8,9 % / +8,7 % | Rayo Rojo + Zipper (gasta SP) | −3,2 % |
| Garrison +0 / + Esq. Obrero | +15,4 % / +26,3 % | Garrison +0 / + Esq. Obrero | +14,7 % / +30,8 % |
| Pistola de Seis Tiros | −6,4 % | Desbravadora + 2 Esq. Obrero | **+70 %** |

Equipo (70, Rayo Rojo + Esqueleto Obrero): 2 Zerom +4,1 %; Manzana de Guillermo Tell +2,2 %; Abrigo con ranura + Pupa +1,9 % (PecoPeco 0 %); Sobrepeliz del Halcón, o Cóndor o Kavach Icarus en capa con ranura, +4,8 % cada una (suben la barra por encima de 4); Matyr +0,8 %; Faraón +1,4 %; Botas de Vidar −0,2 %; todo junto +25,8 %.

## 2. `justiceiro-autoataque` — Revólver AGI/DEX

Fases: 1–25 `1/10/1/1/43/1` · 26–40 `1/18/1/1/60/1` · 41–55 `1/29/1/8/75/1` · 56–70 `1/59/1/11/80/1` · 71–85 `1/73/1/11/95/1` · 86–99 `1/98/1/12/99/1`.

| nivel | elegido | app (AGI/DEX + INT 8–9) | híbrida | oficial |
|---|---|---|---|---|
| 70 | **478.157** (1/59/1/11/80/1) | 453.283 (1/67/1/8/74/1) | 553.403 | 306.371 |
| 85 | **832.683** (1/73/1/11/95/1) | 717.086 (1/83/1/9/87/1) | 806.569 | 463.471 |
| 99 | **1.311.711** (1/98/1/12/99/1) | 1.171.561 (1/99/1/9/99/1) | 1.499.756 | 673.995 |

- La primera cuadrícula (INT 1) dio 1/55/1/1/85/1 (459.498) al 70, por debajo de la build de la app; un poco de INT (8–12) la supera: al 55 1/29/1/8/75/1 da 292.384 contra 280.574 sin INT. La LUK no paga (al 85, 1/69/1/1/90/36 rinde −21 % frente a 1/82/1/1/90/1) y la VIT tampoco en este estilo (al 70, 1/49/18/1/85/1 da 425.380).
- Al 40, 1/18/1/1/60/1 da 171.024, a un 2 % del mejor (1/13/5/1/60/5, 174.832): se elige para no arrastrar VIT ni LUK.
- Frente a la híbrida rinde −14 % al 70 y −13 % al 99 (al 85, +3 %): gasta menos SP y balas y esquiva más.
- Orden: todas las pasivas primero (Cadena 10, Concentrado 10, Ojos 10, monedas, Aumentar Precisión) y después Ráfaga 5 → Desperado 10 → Ráfaga 10 → relleno.

## 3. `justiceiro-desperado` — Desperado de área

Fases: 1–25 `1/4/8/7/40/1` · 26–40 `1/9/15/14/55/1` · 41–55 `1/38/21/20/60/1` · 56–70 `1/44/24/23/80/1` · 71–85 `1/68/35/35/80/1` · 86–99 `1/76/38/38/99/1`.

Escenario de 3 pegados (EXP/h efectivo «área») y contra uno solo («uno»):

| nivel | elegido (área / uno) | INT/VIT puro (área / uno) | app DEX/VIT/INT | oficial |
|---|---|---|---|---|
| 40 | 335.181 / 132.317 | 1/1/1/27/55/1: 448.562 / 129.935 | — | — |
| 55 | 517.299 / 217.604 | 1/1/23/45/60/1: 661.727 / 157.271 | — | — |
| 70 | **467.904 / 347.703** | 1/1/32/61/70/1: 450.626 / 97.019 | 412.218 / 142.683 | 196.040 / 273.875 |
| 85 | **726.520 / 578.207** | 1/1/36/69/90/1: 736.536 / 209.449 | 648.038 / 243.112 | 228.038 / 379.098 |
| 99 | **1.557.099 / 945.160** | 1/1/45/85/99/1: 1.554.543 / 372.419 | 1.133.111 / 328.383 | 390.430 / 611.493 |

- La sesión 1 había encontrado que el INT/VIT puro gana con 3 pegados antes del 70. Desde el 70 el reparto con AGI y DEX da lo mismo con 3 pegados y 2,5–3,6 veces más contra uno solo, y como los puntos no se devuelven se eligió el camino que gana del 70 al 99 (al 40–55 cede un 20–25 % en área).
- Es la única del grupo que no cae contra ningún monstruo duro probado (abajo).
- Orden: Concentrado 1 → Cadena 3 → Ráfaga 5 → **Desperado 10** (con 19 puntos, hacia el 25) → Cadena 10 → Concentrado 10 → Ráfaga 10 → Ojos 10 → monedas → relleno.

## 4. `justiceiro-rifle-crit` — Rifle de ataque sostenido

Fases: 1–25 `1/8/3/1/43/1` · 26–40 `1/15/6/1/60/1` · 41–55 `1/26/14/1/75/1` · 56–70 `1/49/18/1/85/1` · 71–85 `1/64/23/1/99/1` · 86–99 `1/95/23/1/99/2`.

| nivel | elegido | otros | app (LUK 21–40) | oficial |
|---|---|---|---|---|
| 40 | 184.633 (1/15/6/1/60/1) | 1/18/1/1/60/1: 186.801 | — | — |
| 55 | **278.907** (1/26/14/1/75/1, el mejor) | 1/25/9/1/75/9: 270.427 | — | — |
| 70 | 527.489 (1/49/18/1/85/1) | 1/55/1/1/85/1: 541.078 · 1/44/16/1/85/16: 534.284 | 449.638 | 416.900 |
| 85 | **918.714** (1/64/23/1/99/1, el mejor) | 1/68/24/1/90/24: 829.981 (−10 %) | 799.085 | 691.942 |
| 99 | 1.700.753 (1/95/23/1/99/1) | 1/99/1/1/99/1: 1.723.856 · 1/92/32/1/90/32: 1.484.611 | 1.167.302 (deja 79) | 1.159.764 |

Rifles al 85 (1/71/1/1/99/1, frente a la Carabina +0, 914.553): Carabina +5 +12,8 %; Rifle de Alcance con ranura + Esq. Obrero +3,6 %; Calibre 12 + 2 Esq. Obrero −1,5 %; Calibre 12 + 2 Esq. Arquero −6,1 %; Calibre 12 + 2 Goblin a Vapor (daño crítico) −14,8 %; Calibre 12 + 2 Esq. Soldado (crítico +9) −17,9 %; Rifle de Alcance de tienda −8,1 %; Crepúsculo + Esq. Obrero −13,7 %; Ciclón −26 %.
Al 55 (Ciclón +0 = 258.891): + Esq. Arquero +14,7 %, + Andre +13,8 %, +5 +10,4 %, + Esq. Obrero +9,5 %, + Hidra +8,2 %; Ciclón de dos ranuras con Andre y Esq. Arquero +23,3 %; Branch −30,2 %.

El nombre deja de decir «crítico»: el motor dice que la LUK y los rifles de crítico pierden. El rifle rinde más que el revólver desde el 85 (918.714 contra 806.569; al 99, 1.700.753 contra 1.499.756). Orden: Concentrado 10 → Rastrear 10 → Ojos 10 → monedas → Herir 5 → el relleno de la build de rifle de la app (Cadena, Ráfaga 7, Desperado 5, Gatling 10, Resistencia Final, que se enciende a mano).

**Desde la v1.385 ese relleno no va** (Angel: «creo esa no debería usar desesperado»): Reacción en Cadena, Ráfaga Certera, Desperado y Gatling no salen con rifle. En `pistolero.json` quedan las 9 que
usa el rifle, 47 puntos: Concentrado 1 → Rastrear 10 → Concentrado 10 → Ojos 10 → monedas → Aumentar Precisión → Herir 5 → Desarme 5 → Pánico. Los 22 que sobran se guardan.

## 5. `justiceiro-gatling` — Ametralladora

Fases: 1–25 `1/10/1/1/43/1` · 26–40 `1/18/1/1/60/1` · 41–55 `1/41/1/1/70/1` · 56–70 `1/73/1/1/70/1` · 71–85 `1/91/1/1/80/1` · 86–99 `1/99/9/1/99/1`.

| nivel | elegido (Errante, Gatling 5) | otros | app | oficial |
|---|---|---|---|---|
| 70 | **298.941** (1/73/1/1/70/1) | 1/70/11/1/70/1: 281.427 · 1/52/11/1/85/1: 217.062 | 232.037 | 181.507 |
| 85 | **393.697** (1/91/1/1/80/1) | 1/89/11/1/80/1: 365.250 · 1/68/11/1/99/1: 218.766 | 273.267 | 189.170 |
| 99 | **588.276** (1/99/9/1/99/1) | 1/96/21/1/99/1: 555.616 | 371.394 | 272.175 |

Ataque Gatling con los mismos atributos: al 70, Gatling 5 298.941; sin Gatling 202.327 (−32 %); Gatling 10 269.315 (−10 %, por el FLEE); el **Rayo Rojo** 350.379 (+17 %) y con Esq. Obrero 402.760. Al 85: 393.697 / 219.996 (−44 %) / 297.594 (−24 %) / Rayo Rojo 527.874 (+34 %), con Esq. Obrero 685.476. Con mucha DEX y poca AGI (1/71/1/1/99/1) el Gatling 10 sí gana al 5 (+10,5 %), pero ese reparto da la mitad.
Cartas en la Errante (85): Esq. Obrero +33,6 %, Esq. Arquero +19 %, Andre +15,7 %; Retalhadora con ranura + Esq. Obrero +58,7 %.

Es un estilo que rinde menos que el revólver: se entrega optimizado (frente a la de la app, +29 % al 70, +44 % al 85, +58 % al 99) y con el aviso de que el Gatling se enciende a mano. Orden: Cadena 10 → Ráfaga 7 → Desperado 5 → Concentrado 10 → Desperado 10 → **Gatling 5** (hacia el 51) → Ojos 10 → monedas → Ráfaga 10 → relleno.

## 6. `justiceiro-escopeta` — Escopeta

Fases: 1–25 `1/10/1/1/43/1` · 26–40 `1/18/1/1/60/1` · 41–55 `1/48/1/1/65/1` · 56–70 `1/67/1/1/75/1` · 71–85 `1/71/1/1/99/1` · 86–99 `1/99/9/1/99/1`.

| nivel | elegido | INT/VIT | app DEX/VIT/INT | oficial |
|---|---|---|---|---|
| 40 | 107.281 (1/18/1/1/60/1, el mejor) | 1/11/1/11/60/1: 106.122 | — | — |
| 55 | 143.394 (1/48/1/1/65/1, el mejor) | 1/28/14/27/65/1: 141.527 | — | — |
| 70 | **231.024** (1/67/1/1/75/1) | 1/45/1/44/75/1: 174.379 | 92.232 | 102.293 |
| 85 | **332.468** (1/71/1/1/99/1) | 1/55/1/54/90/1: 218.394 | 113.325 | 126.669 |
| 99 | **563.519** (1/99/9/1/99/1) | 1/68/1/67/99/1: 489.713 | 213.038 | 263.326 |

- Ataque Total queda en 5: al 70 con INT 62, contra el Guerrero Wootan, el 5 da 168 abates/h y el 10, 124 (el bot lo usa al nivel aprendido y el 10 cuesta 65 SP). Control de Multitud 10 es el otro ataque que elige la app.
- Armas al 85 (Rosa Negra +0 = 332.468): León de Chácara +50,9 %; Rosa Negra + Esq. Obrero +18,6 %; Guardián del Pasaje +17,2 %; + Esq. Arquero +12,9 %; + Hidra +7,7 %; + Andre +6,3 %; +5 +5,6 %; Trovoada + Esq. Obrero −31,5 %; Rolling Stone −26,4 %. Al 55: + Esq. Obrero / Arquero +6,9 %, + Andre +5,1 %, Rolling Stone −18,5 %.
- Es el estilo que menos rinde (las habilidades de escopeta solo tienen ×1,1): al 85, 332.468 contra 806.569 de la híbrida.

## 7. `justiceiro-granadas` — Lanzagranadas

Fases: las de la escopeta (comparte la fase de escopeta y, desde el 52, todo es golpe normal).

| nivel | arma | elegido | otros | app | oficial (escopeta) |
|---|---|---|---|---|---|
| 55 | Destruidora | 250.386 (1/48/1/1/65/1) | 1/28/11/1/75/1: 262.544 (mejor, −5 %) | — | — |
| 70 | Inferno | **497.321** (1/67/1/1/75/1, el mejor) | 1/55/1/1/85/1: 478.268 | 369.992 | 230.418 |
| 85 | Inferno | **654.440** (1/71/1/1/99/1, el mejor) | 1/74/26/1/90/1: 639.513 | 319.378 | 157.956 |
| 99 | Inferno | **1.190.190** (1/99/9/1/99/1) | 1/92/31/1/99/1: 1.118.678 | 274.802 (deja 243) | 283.923 |

- Esferas: se prueba cada esfera por mapa y se queda la mejor (la app elige la munición por mapa). Contra un monstruo de su mismo elemento la esfera no hace nada (0 contra el Guerrero Wootan con Llamas).
- Armas: Destruidora +79 % sobre la Rosa Negra al 55 (262.544 contra 146.556); con ranura y Andre +8,1 %. Inferno +22,7 % sobre la Destruidora al 85; con Esq. Obrero +17,1 %, Esq. Arquero +15,3 %, Andre +11,1 %, Hidra +7,5 %.
- Con el lanzagranadas el bot solo pega golpe normal: Disparo Espalhado no sale y la app no configura la Mina (queda aprendida, 10, para ponerla a mano). Ataque Triple no se aprende (apagaría Aumentar Precisión y el motor no lo simula).

## Supervivencia contra monstruos duros (Poción Blanca al 50 %, caídas en 4 corridas de 60 s)

| build (reparto de la fase) | Raydric 70 | Kavach Icarus 85 | Egnigem Cenia 85 | Alice / Minorous 85 | 99 (Acidus Dourado, Bode, Rybio, Draco) |
|---|---|---|---|---|---|
| pistola | 3/4 | 2/4 | 2/4 | 0 / 0 | 0 |
| autoataque | 4/4 | 3/4 | 4/4 | 0 / 0 | 0 |
| desperado | **0/4** | **0/4** | **0/4** | 0 / 0 | 0 |
| rifle | 2/4 | 0/4 | 2/4 | 0 / 0 | 0 |
| gatling (Gatling 5) | 4/4 | 3/4 | 4/4 | 0 / 0 | 0 |
| escopeta | 4/4 | 3/4 | 2/4 | 0 / 0 | 0 |
| granadas | 3/4 | 4/4 | 4/4 | 0 / 0 | 0 |

Contra los objetivos de los cálculos (Lobo, Guerrero Wootan, Pasana, Pinguicula, Senhora Orc) ninguna cae. Las builds de VIT 1–11 viven del FLEE: el Raydric (Caballería de Glast Heim 2) y los del Laboratorio Biológico 1–2 las tumban; está escrito en el primer «cuidado» de cada build. Subir VIT hasta aguantarlos (≈25, como la de Desperado) costaría un 10–15 % de EXP/h en los mapas que la métrica elige.

## Equipo común (todas)

- **Aprendiz 1–9** (clase Novice): Cuchillo/Puñal, Sombrero, Roupa de Bajo, Capucha, Sandalias, Broche con ranura si cae.
- **Inicio 10–24**: arma de la build; Sombrero → Turbante; Cuatro-Ojos; Roupa de Bajo (DEF 4 por 2.000 z) → Túnica con ranura (para Pupa) → Abrigo; Capucha → Sobrepeliz; Sandalias → Zapatos → Botas; Broche → Rosario (desde el 20). Cartas: Andre en el arma (Esq. Arquero en la del rifle), Pupa en la armadura.
- **Medio 25–69**: Turbante (Manzana si ya la tienes), Cuatro-Ojos, Abrigo (con ranura para Pupa), Sobrepeliz (capa con ranura para Cóndor), Botas (Sandalias con ranura para Matyr), 2 Cinturones para 2 Zerom.
- **Final 70–99**: Manzana de Guillermo Tell, Abrigo/Abrigo de Piel, Sobrepeliz del Halcón, Botas de Vidar, 2 Cinturones. En la fase final la lista no repite la pieza de tienda de la fase anterior: la app conserva la pieza puesta si pertenece a la fase o a una siguiente, y así cambia a la de drop en cuanto la tiene.
- Cartas: Pupa siempre (más vida que PecoPeco con HP bajo), Cóndor y después Kavach Icarus en la capa, Matyr, Zerom ×2; en el arma Andre antes del 70 y Esqueleto Obrero después (dos en la Desbravadora). La app no inserta cartas: son objetivo.

## Supuestos y lo que no se pudo simular

- El motor pelea uno contra uno y sin caminar: no mide el tiempo entre monstruos ni el área de Disparo Espalhado, del golpe de la escopeta ni del lanzagranadas (por eso Disparo Espalhado casi no lo elige la app). El área del Desperado se midió con el escenario de 3 pegados.
- Monedas: el motor no aplica Aumentar Precisión (no cambia los atributos aunque esté aprendida) ni simula Ataque Triple, Bala Mágica, Resistencia Final o Pánico.
- Ataque Gatling se simula como estado siempre activo; en el juego hay que encenderlo a mano y dura un tiempo.
- No se cuentan el costo de la munición ni de las pociones (las esferas, 290.000–400.000 z/h; avisado en la build) ni la regla de la app de comprar solo lo que cuesta menos del 25 % del zeny, que retrasa la Errante (160.000 z), la Destruidora (220.000), el Inferno (460.000) y la Carabina (112.000).
- Refino: las comparaciones son a +0 (la app aún no refina sola); los +5 están medidos aparte como objetivo.
- Las listas de mapas se arman con el primer reparto de cada corrida; los de la app y la oficial se midieron en los mapas del reparto elegido. Las diferencias encontradas (+15 a +150 %) son mucho mayores que ese sesgo.
