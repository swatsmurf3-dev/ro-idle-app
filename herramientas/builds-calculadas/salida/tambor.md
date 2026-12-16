# Grupo tambor: informe

Dos builds nuevas (`"reemplaza": false`), la pareja de daño: tocan el dúo Tambor Ensordecedor junto a un arquero o a cualquiera que
pegue. La de EXP es aparte: la de Percepción Mental (`percepcion-mental.md`). Cada pareja toca su dúo. Desde la v1.263 reemplazan
a la pareja del Ensemble (`bardo-ensemble` y `odalisca-ensemble`), que se quitó: quien la seguía pasa a estas.

| id | nombre |
|---|---|
| `bardo-tambor` | Bardo — Tambor Ensordecedor (Poema de Bragi 10 y Ataque Musical 1) |
| `odalisca-tambor` | Bailarina — Tambor Ensordecedor (Servicio para Ti 10 y Beso de Diosa 10) |

Validador: `node validar.mjs salida/tambor.json` da **0 errores y 0 avisos**. Las partes trascendidas (Ministril y Gitana) están en
`herramientas/builds-trascendidas/salida/trascendidas.json`.

## Lo que dicen el juego y su motor del dúo

- Tambor Ensordecedor (BD_DRUMBATTLEFIELD, id 309), nivel máximo 5: ATQ de arma +50/75/100/125/150 y DEF +4/6/8/10/12 a los del
  grupo en su área (9×9), menos a quien lo empieza; 40/45/50/55/60 SP, 60 s. Los atributos de quienes tocan no lo cambian.
- Requisito: Manzanas de Idun 10 al Bardo y Servicio para Ti 10 a la Bailarina.
- Como Percepción Mental, en el motor (`motor.js`, el mismo del servidor) sale con el **nivel de quien lo toca**: a la pareja solo
  se le pide ser del otro tipo de artista, del mismo lado, viva, con instrumento o látigo, saber el dúo (a cualquier nivel) y no
  estar ya en otro dúo. Por eso la Bailarina se queda en Tambor Ensordecedor 1, y ella también recibe el ATQ +150.
- El dúo suena a la vez que las canciones y danzas solas de cada uno.
- La app lo pone en el bot del Bardo desde la v1.254 (`Actuaciones.duoDelBot`): con esta pareja en el grupo, el único dúo que saben
  los dos es Tambor Ensordecedor. Con un Bardo de una pareja y la Bailarina de la otra no hay dúo: no saben el mismo.

## Habilidades (49 puntos de 2ª clase cada una)

- **bardo-tambor**: Lecciones de Música 10, Ataque Musical 1, Sutileza 1, Disonancia 3, Manzanas de Idun 10, Tambor Ensordecedor 5,
  Poema de Bragi 10, Asesino del Desierto 8, Una más 1. Orden: Lecciones 3 → Ataque Musical 1 → Sutileza 1 → Disonancia 3 →
  Manzanas de Idun 10 (clase 19) → Tambor Ensordecedor 1–5 (20–24) → Poema de Bragi 10 (34) → Lecciones 10 (41) → Asesino del
  Desierto 8 (49) → Una más 1 (50). Contra Full Bragi (`bardo-bragi`): Tambor Ensordecedor 5 y Una más 1 en vez de Tablatura
  Perfecta 4 y 2 puntos de Asesino del Desierto.
- **odalisca-tambor**: Lecciones de Baile 10, Flecha Honda 1, Sutileza 1, Baile Feo 3, Servicio para Ti 10, Tambor Ensordecedor 1,
  Beso de Diosa 10, Ballet en Foco 10, Una más 1, Nomeolvides 2. Orden: Lecciones de Baile 3 → Flecha Honda 1 → Sutileza 1 → Baile
  Feo 3 → Servicio para Ti 10 (clase 19) → Tambor Ensordecedor 1 (20) → Lecciones de Baile 10 (27) → Beso de Diosa 10 (37) → Ballet
  en Foco 10 (47) → Una más 1 (48) → Nomeolvides 2 (50). Contra Full SP (`odalisca-sp`): Tambor Ensordecedor 1 en vez de un punto
  de Nomeolvides, y Servicio para Ti y el dúo primero.
- Las dos llegan al dúo en el nivel de clase 20: la pareja lo tiene a la vez (a 5 en el 24, con el nivel del Bardo).
- Lecciones de Baile 10 antes que Beso de Diosa: con el motor, al 55 el Cazador de DEX mata 948 abates por hora así y 937 al revés.
  Con Tablatura Perfecta en vez de Asesino del Desierto, los que pegan con espada o lanza matan menos; más INT o LUK en la Bailarina
  no le suma al arquero.
- Una más 1 en las dos: desde la 1.1.13 el bot del juego la usa solo para renovar la última canción o danza a mitad de SP.
- Ataque Musical y Flecha Honda se quedan en 1: el bot las usa al nivel aprendido, la 1 cuesta 1 SP y tocar no deja que el SP vuelva
  solo. Con el 2, al 55, el Bardo mata un 39 % menos y la Bailarina un 41 % menos.
- Atributos y equipo: los de Full Bragi y Full SP. El Bardo toma la fase «Aprendiz» (1–9) de la Bailarina para que el Arco
  Compuesto entre en el 10.

## Números (motor de combate actual)

Caza sola (`simularSustentado`, campo `hora`; Mejorar Concentración 10; la mejor flecha para cada monstruo; el ayudante toma
Poción Amarilla hasta el 62 y Blanca después, al 50 % del HP):

| nivel | objetivo | bardo-bragi | bardo-njord | bardo-tambor | odalisca-sp | odalisca-njord | odalisca-tambor |
|---|---|---|---|---|---|---|---|
| 62 (clase 22) | Grand Orc | 862 | 836 | 836 (Lecciones 3) | 775 | 736 | 766 (Lecciones 5) |
| 85 (clase 45) | Kavach Icarus | 1.622 | 1.622 | 1.622 | 1.706 | 1.706 | 1.706 |
| 99 (clase 50) | Zakudam | 398 | 398 | 398 | 378 | 378 | 378 |

Los atributos de cada nivel, con el reparto de la app nivel por nivel: al 62, 1/28/26/38/66/1; al 85, 1/40/30/50/93/1 el Bardo y
1/52/30/50/86/1 la Bailarina; al 99, 1/59/30/65/99/1.

En grupo: abates por hora en el mapa (2,4 s de búsqueda por abate) de los aliados (calculadas de la app) con las canciones, danzas y
el dúo de cada pareja. «Ensemble» es la pareja `bardo-ensemble` + `odalisca-ensemble` (también toca Tambor Ensordecedor 5; se quitó en la v1.263) y «PM»,
la de Percepción Mental:

| aliado | objetivo al 85 | Full Bragi + Full SP | PM | Ensemble | esta pareja | contra Ensemble | contra Full |
|---|---|---|---|---|---|---|---|
| Cazador de DEX (`cacador-dex`) | Kavach Icarus | 708 | 708 | 840 | **840** | +0 % | +19 % |
| Cazador de halcón (`cacador-falcao`) | Kavach Icarus | 734 | 734 | 866 | **872** | +0,7 % | +19 % |
| Cazador de trampas (`cacador-armadilha`) | Kavach Icarus | 876 | 876 | 876 | **876** | +0 % | +0 % |
| Caballero de lanza (`cavaleiro-lanca`) | Archdam | 709 | 707 | 779 | **780** | +0,1 % | +10 % |
| Caballero de AGI (`cavaleiro-agi`) | Dimik (Viento) | 262 | 262 | 291 | **305** | +5 % | +16 % |
| Cruzado (`templario-crux`) | Massacre | 164 | 163 | 189 | **197** | +5 % | +20 % |
| Hechicero (`bruxo-jupitel`) | Venatu (Agua) | 930 | 930 | 661 | **930** | +41 % | +0 % |
| Pistolero (`justiceiro-rifle-crit`) | Pasana | 275 | 275 | 346 | **344** | −0,5 % | +25 % |

| aliado | objetivo al 99 | Full Bragi + Full SP | PM | Ensemble | esta pareja | contra Ensemble | contra Full |
|---|---|---|---|---|---|---|---|
| Cazador de DEX | Zakudam | 346 | 346 | 452 | **454** | +0,4 % | +31 % |
| Cazador de halcón | Zakudam | 365 | 365 | 443 | **448** | +1 % | +23 % |
| Cazador de trampas | Zakudam | 397 | 397 | 415 | **418** | +0,6 % | +5 % |
| Caballero de lanza | Zakudam | 569 | 570 | 639 | **644** | +0,8 % | +13 % |
| Caballero de AGI | Zakudam | 204 | 204 | 234 | **247** | +5 % | +21 % |
| Cruzado | Necromante | 251 | 250 | 287 | **287** | −0,2 % | +14 % |
| Hechicero | Zakudam | 709 | 709 | 252 | **709** | +181 % | +0 % |
| Pistolero | Pinguicula | 231 | 231 | 348 | **345** | −0,9 % | +50 % |

- Contra la pareja del Ensemble, que también toca Tambor Ensordecedor 5: los Cazadores matan lo mismo (de +0 % a +1 %), el
  Hechicero mucho más (Poema de Bragi: +41 % al 85 y casi el triple al 99), los Caballeros y el Cruzado de −0,2 % a +5 % y el
  Pistolero un poco menos (−0,5 % y −0,9 %). Del 55 al 99, a los que pegan, de −1 % a +9 %.
- Contra Full Bragi + Full SP, de 0 % a +50 %: el Tambor no le sirve al Hechicero (su daño es mágico) ni a las trampas (el Cazador de
  trampas, +0 % y +5 %).
- Sin Percepción Mental, todo el grupo gana menos EXP que con la pareja de EXP: con esta pareja el Cazador de DEX mata un 19–31 % más,
  pero gana un 12–21 % menos de EXP por hora.

## El arquero: pareja de daño, de EXP o del Ensemble

Abates por hora en el mapa del Cazador de la app con Disparo Doble 10 (`cacador-dex`) con lo que tocan los dos:

| nivel | objetivo | solo | Full Bragi + Full SP | pareja de EXP (PM, EXP ×1,5) | Ensemble (Tambor 5) | pareja de daño |
|---|---|---|---|---|---|---|
| 55 | Senhora Orc | 762 | 841 (+10 %) | 798 (EXP como 1.198) | 912 (+20 %) | **948** (+24 %) |
| 70 | Grand Orc | 396 | 529 (+34 %) | 529 (EXP como 794) | 633 (+60 %) | **645** (+63 %) |
| 85 | Kavach Icarus | 587 | 708 (+21 %) | 708 (EXP como 1.063) | 840 (+43 %) | **840** (+43 %) |
| 99 | Zakudam | 258 | 346 (+34 %) | 346 (EXP como 519) | 452 (+75 %) | **454** (+76 %) |

- Lo que le sirve al Cazador: Servicio para Ti (lo que lo frena es el SP del Disparo Doble) y Tambor Ensordecedor. Del 70 al 99
  mataría un 14–24 % menos sin Servicio para Ti y un 16–24 % menos sin el Tambor. Beso de Diosa, de 0 % a +2 %. Poema de Bragi,
  Ballet en Foco, Manzanas de Idun y Tablatura Perfecta no le suben el daño; Asesino del Desierto no sirve con arco.
- Con la pareja de daño mata un 19–31 % más que con la de EXP (y saca ese tanto más de botín); con la de EXP gana un 14–26 % más de
  EXP por hora, y el resto del grupo también.
- El de halcón (`cacador-falcao`), del 70 al 99: con la pareja de EXP +24–46 % de abates sobre solo, con la de daño +48–60 %. El de
  trampas (`cacador-armadilha`): +34–67 % y +34–78 % (al 85, el Tambor no le suma: lo mismo con las dos).

No está medido en el juego.
