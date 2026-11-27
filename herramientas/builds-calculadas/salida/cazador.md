# Grupo cazador: informe

Se entregan las tres builds del Cazador, todas con `"reemplaza": true` y el id que ya tiene la app:

| id | nombre |
|---|---|
| `cacador-dex` | Cazador — DEX/AGI con Ráfaga de Flechas y halcón |
| `cacador-falcao` | Cazador — Halcón automático (LUK/INT/AGI) |
| `cacador-armadilha` | Cazador — Trampero (INT/DEX, trampas y halcón) |

Validador: `node validar.mjs salida/cazador.json` da **0 errores y 3 avisos**. Los tres avisos son el mismo: el Arco Compuesto pide nivel 4 y la fase «Inicio» empieza en el 1. Se quedan, igual que en el modelo del bardo: todos los arcos piden nivel 4 o más y hasta el ~10 el personaje es Aprendiz y no puede usar arco. Poner un cuchillo como pieza principal quitaría el aviso, pero dejaría al Arquero sin Ráfaga.

Scripts y resultados en `BUILDS/trabajo-cazador/`. `generar.mjs` arma el JSON. Las comparaciones son `e10-atras.mjs` (atributos), `e11-orden-arq.mjs` y `e14-orden-cazador.mjs` (habilidades), `e12-armas.mjs` (arcos), `e13-comparar.mjs` (contra la oficial y la app), `e15-falcao99.mjs` (LUK del halcón) y `e17-cartas.mjs` (accesorios y cartas). Cada uno guarda su `res-*.json` y su `res-*.txt`. De la sesión anterior se reutilizaron `sim.mjs` (supuesto de nivel de clase, equipo base) y la idea de optimizar hacia atrás. Su resultado parcial del halcón (`log-falcao.txt`) se rehízo con la métrica corregida.

## Métrica

- **ab/h**: abates por hora con `simularSustentado` del motor. La habilidad sale mientras hay SP y después golpe normal, como el bot con «skills-e-basico». El motor arma la hora con el tramo de SP lleno hasta que se acaba más el resto al ritmo «sin SP», y no usa pociones de SP.
- **Concentrar cobrado.** El bot mantiene Concentrar 10 (70 SP cada 240 s = 17,5 SP/min) y el motor no lo cobra. Aquí se descuenta del SP que vuelve a la habilidad y adelanta el momento en que se acaba (`lib2.mjs`, función `hora`). Con INT baja pesa mucho: la DEX/AGI oficial pasa de 189 a 177 abates/h al 99 contra Zakudam.
- **ab/min60**: el primer minuto con el SP lleno. Como el bot caza horas, se eligió por ab/h.
- **Varios objetivos**: media geométrica de ab/h contra 3–5 monstruos de los mapas que abren a ese nivel, con la flecha que más hiere a cada uno (`res-flechas.json`, la que compraría la app).
- **Supervivencia**: el monstruo pega desde el primer segundo, con poción al 50 % del HP (Roja hasta el 20, Naranja al 33–45, Amarilla al 58–72, Blanca al 86+). «Caídas» son las corridas de 60 s en que muere, de 4 semillas por objetivo. Es pesimista para un arquero, que en el juego pega antes de que llegue el monstruo.

## Hallazgos que cambian las tres builds

1. **En una hora manda el SP, no la Ráfaga.** La Ráfaga del Cazador pega mucho (×2 en este juego: 2.623 por uso al 99 contra Zakudam), pero cuesta 12 SP. Con INT 1 el SP (300–480) se acaba a los 10–15 s y después sale 3 veces por minuto. El resto de la hora es golpe normal, y ahí el que pega es el **halcón automático**. Sale con probabilidad según la LUK en cada golpe normal con arco y pega (DEX/10 + INT/2 + Garras×3 + 40) × 2 × 2,2 por golpe, hasta 5 golpes, ignorando DEF y FLEE. Mismo equipo al 99 (`res-t-lib2.txt`):

   | reparto al 99 | Zakudam ab/h (motor / Concentrar cobrado) | Egnigem Cenia ab/h | SP se acaba |
   |---|---|---|---|
   | DEX/AGI oficial 1/80/53/1/99/1 | 189 / 177 | 369 / 344 | 12 s |
   | halcón 1/88/30/26/60/70 | 340 / 339 | 632 / 630 | 16 s |

   Por eso las tres llevan el halcón primero en el Cazador y algo de LUK, incluso la de DEX.
2. **La app no puede usar las trampas de daño ni el Ataque Aéreo.** Su tabla de habilidades (`juego.json` → `habilidades`) solo tiene, del Arquero y el Cazador, Ráfaga (46), Lluvia de Flechas (47), Trampa Congelante (121), Disparo Violento (148) y Flecha Ilusoria (1009). Faltan Trampa Aturdidora (116), Instalar Mina (122), Trampa Explosiva (123) y Ataque Aéreo (129), y la tabla de respaldo devuelve `null` para el 129. `HabilidadesPorMonstruo.elegir` solo reparte lo que puede simular, así que **hoy el bot nunca pone trampas de daño**. La build de trampas se diseñó para rendir también así (ver abajo). Para que use trampas hay que agregarlas a esa tabla.
3. **La estimación propia de la app no cuenta el halcón automático** (no hay nada del 129 en `nucleo/`). El juego sí lo aplica: lo que se mata no cambia, pero la app ve las peleas más lentas, y eso puede torcer la elección de mapa y del plan de SP de las builds de halcón.
4. **Disparo Violento y Flecha Ilusoria son de misión.** Estaban en las tres builds de la app y se quitaron: no gastan puntos y la app no hace esas misiones.

## Supuestos

- Nivel de clase (`sim.mjs`): Arquero = nivel + 5 hasta 50 (cambio al 45 con los 49 puntos gastados). Cazador 1 al 45, 20 al 60, 40 al 80 y 50 al 90+ (22 al 62, 32 al 72, 45 al 85). El halcón da (nivel de clase + 9) / 10 golpes, hasta 5.
- Equipo de las comparaciones: el de la plaza de Prontera sin cartas ni refino (Gakkung o Arco de Caza, Gafas de Protección, Abrigo o Malla, Sobrepeliz, Botas, Rosario y Cinturón). Los cálculos del JSON usan dos Rosarios.
- Habilidades completas a cada nivel según el orden de cada build. Concentrar 10 siempre activo y cobrado.

## Atributos: optimización hacia atrás

`e10-atras.mjs`: búsqueda local que mueve 40, 16 y 6 puntos entre atributos mientras mejore la media geométrica de ab/h, multiplicada por (1 − 0,5 × caídas / corridas). Va del 99 al 20 (99 → 86 → 72 → 58 → 45 → 33 → 20). Cada nivel tiene como tope el reparto del nivel siguiente, así que las fases nunca bajan. VIT mínima: 30 al 99, 25 al 86, 20 al 72, 12 al 58, 6 al 45. La de DEX, con DEX 99 al final. Las fases del JSON son esas metas (1–20, 21–33, 34–45, 46–58, 59–72, 73–86, 87–99) y a ninguna le sobran más de 2 puntos.

| fin de fase | DEX/AGI (`cacador-dex`) | halcón (`cacador-falcao`) | trampas (`cacador-armadilha`) |
|---|---|---|---|
| 20 | 1/8/1/1/37/1 | 1/8/1/1/37/1 | 1/1/1/1/40/1 |
| 33 | 1/18/5/4/48/1 | 1/18/3/3/49/1 | 1/1/6/1/52/11 |
| 45 | 1/32/15/7/54/1 | 1/27/6/5/57/13 | 1/1/6/28/57/14 |
| 58 | 1/41/15/12/59/27 | 1/27/12/30/58/32 | 1/2/16/42/64/21 |
| 72 | 1/62/25/14/59/36 | 1/42/25/41/59/40 | 1/2/20/71/64/21 |
| 86 | 1/73/25/14/79/36 | 1/55/25/41/60/65 | 1/14/30/76/81/21 |
| 99 | 1/78/30/14/99/36 | 1/79/30/44/60/70 | 1/14/30/86/98/21 |

(STR/AGI/VIT/INT/DEX/LUK.) Objetivos por nivel: al 20, Esporo, Jiboia y Bebé Salvaje; al 33, Señora Orc, Guerrero Orc, Metaling y Caramelo; al 45, Gato de Hoja, Encouraçado, Nereida y Presente; al 58, Wood Goblin, Baba Yaga, Grand Orc y Minorous; al 72, Egnigem Cenia, Kavach Icarus, Wickebine Tres y Agressor; al 86, Egnigem Cenia, Congelador, Bode, Nepenthes y Zakudam; al 99, Zakudam, Hell Apocalypse, Agressor y Egnigem Cenia.

**Al 72 todos caen.** La Egnigem Cenia y el Agressor les quitan 15–17 % del HP por golpe. Con este modelo matan a cualquier reparto: a la oficial con VIT 34, a VIT 35 y con más AGI, aun con Pociones Blancas (`res-riesgo72.txt`). Unos puntos de VIT no lo arreglan, así que no se forzó más VIT. Se avisa en «cuidados»: el Laboratorio Biológico 2 es peligroso del 64 al 85 y la app ya evita los mapas donde su simulación dice que muere.

### Contra la oficial y la de la app (mismo equipo, objetivos y cálculo; `e13-comparar.mjs`)

A un nivel intermedio cada build tiene lo que la app habría repartido hacia la meta de su fase (proporcional entre la meta anterior y la siguiente).

**DEX/AGI** (ab/h, media geométrica):

| nivel | calculada | oficial | app | ganancia sobre oficial / app |
|---|---|---|---|---|
| 40 | 385 (1/26/11/6/51/1) | 339 (1/37/20/1/40/1) | 386 (8/33/8/1/47/1) | +14 % / 0 % |
| 60 | 408 (1/44/16/13/59/28) | 341 (1/51/30/1/60/1) | 388 (10/49/12/1/67/4) | +20 % / +5 % |
| 70 | 418 (1/58/24/14/59/35) | 325 (1/60/34/1/70/1) | 366 (10/56/12/1/78/5) | +29 % / +14 % |
| 90 | 511 (1/75/27/14/84/36) | 351 (1/78/40/1/90/1) | 423 (14/73/29/1/93/17) | +46 % / +21 % |
| 99 | 398 (1/78/30/14/99/36) | 250 (1/80/53/1/99/1) | 326 (15/80/35/1/99/21) | +59 % / +22 % |

La oficial tiene más HP (7.345 contra 6.255 al 99) y el mismo FLEE. Ninguna cae al 90 ni al 99.

**Halcón**:

| nivel | calculada | oficial | app | ganancia sobre oficial / app |
|---|---|---|---|---|
| 40 | 376 (1/23/5/5/53/7) | 286 (1/30/10/20/30/25) | 339 (1/19/8/16/45/19) | +32 % / +11 % |
| 60 | 445 (1/29/13/31/59/33) | 390 (1/47/10/30/40/40) | 431 (1/29/12/24/65/29) | +14 % / +3 % |
| 70 | 441 (1/40/23/39/59/39) | 398 (1/50/20/40/40/50) | 465 (1/34/14/31/74/34) | +11 % / −5 % |
| 90 | 569 (1/62/27/42/60/67) | 567 (1/70/20/50/55/60) | 562 (1/46/19/44/91/45) | 0 % / +1 % |
| 99 | 454 (1/79/30/44/60/70) | 427 (1/80/37/50/60/60) | 428 (1/50/21/50/98/50) | +6 % / +6 % |

Al 70 gana la de la app porque lleva DEX 74 y VIT 14: esta ya puso VIT 23 para el 86+. La de la app cae en 2 de 16 corridas al 99. LUK 70 es el óptimo de verdad, no un óptimo local (`e15-falcao99.mjs`):

| al 99 | ab/h | caídas |
|---|---|---|
| **1/79/30/44/60/70 (elegido)** | **454** | 0/16 |
| LUK 80: 1/75/30/40/55/80 | 443 | 1/16 |
| LUK 90: 1/71/30/35/50/90 | 410 | 1/16 |
| LUK 99: 1/65/30/30/45/99 | 395 | 1/16 |
| INT 60: 1/71/30/60/55/70 | 424 | 2/16 |
| AGI 90: 1/90/30/30/55/70 | 437 | 0/16 |
| DEX 80: 1/74/30/35/80/60 | 436 | 2/16 |
| oficial 1/80/37/50/60/60 | 427 | 0/16 |
| app 1/53/21/50/98/50 | 434 | 3/16 |

**Trampas** (con trampas = la mejor de las tres por monstruo; sin trampas = Ráfaga y halcón, lo que hace hoy la app):

| nivel | calculada con / sin trampas | oficial con / sin | app con / sin |
|---|---|---|---|
| 40 (Arquero) | 362 (1/1/6/18/55/13) | 328 (1/15/20/25/44/1) | 352 (9/25/10/17/45/1) |
| 60 | 403 / **418** (1/2/17/46/64/21) | 368 / 389 | 382 / 398 |
| 70 | **475** / 425 (1/2/20/66/64/21) | 406 / 372 | 417 / 387 |
| 90 | **466** / 444 (1/14/30/79/86/21) | 396 / 375 | 404 / 397 |
| 99 | **426** / 337 (1/14/30/86/98/21) | 366 / 274 | 363 / 286 |

Con trampas gana un 9–18 % a la oficial y un 3–17 % a la de la app. Sin trampas también gana: +8 % a +23 % a la oficial sin trampas y +5 % a +18 % a la de la app sin trampas. La INT alta paga más Ráfagas por hora y sube el halcón. Al 60 rinde más sin trampas: con solo la Trampa Aturdidora, la Ráfaga gana contra el Grand Orc y los demás de Fuego. Al 99 sin trampas da el 79 % de lo que daría con ellas, y el 74 % de la de halcón.

## Habilidades

- **Arquero (49 puntos, las tres)**: Búho 10 → Águila 1 → Concentrar 10 → Ráfaga 10 → Águila 10 → Lluvia de Flechas 9 (`e11-orden-arq.mjs`). Con poco SP casi todo es golpe normal: la DEX de Búho y el +12 % de DEX/AGI de Concentrar valen más que la Ráfaga temprana.

  | nivel (puntos) | Búho > Águila 1 > Concentrar 10 > Ráfaga | Ráfaga primero | Búho > Ráfaga > Águila > Concentrar (oficial) |
  |---|---|---|---|
  | 10 (14) | **733** | 619 | 718 |
  | 15 (19) | **835** | 762 | 764 |
  | 20 (24) | **1.429** | 1.360 | 1.360 |
  | 27 (31) | **516** | 481 | 481 |
  | 33 (37) | **697** | 681 | 681 |

- **Cazador, DEX/AGI y halcón (49)**: Flagelo 1 → Adiestrar Ave → Ataque Aéreo 5 → Garras 10 → Flagelo 10 (26), y después los 23 que sobran en trampas (Aturdidora 5, Resbaladiza 3, Luminosa, Sonífera, Congelante, Mina 5, Instalar Trampa, Extenuante y Explosiva 5). Esas trampas no cambian nada hoy y servirán si la app las agrega. La Congelante (la única trampa que la app tiene) nunca le gana a la Ráfaga en su plan: 0,85 del ATQ por 10 SP contra 6,46 por 12 SP. Halcón primero contra Flagelo 10 primero (`e14-orden-cazador.mjs`): 262 contra 261 al 50, 355 contra 355 al 55, **396 contra 388 al 60**, **384 contra 378 al 65**, igual al 72.
- **Cazador, trampas (49)**: halcón y Garras 10 primero, luego las trampas (Aturdidora 5 → Resbaladiza, Luminosa, Sonífera y Congelante 1 → Mina 5 → Instalar Trampa y Extenuante 1 → Explosiva 5), Flagelo 10 y Resbaladiza 3. Gana incluso midiendo con trampas:

  | nivel | halcón > Garras > trampas: con / sin trampas | Aturdidora 5 > halcón > trampas > Garras | trampas > halcón > Garras |
  |---|---|---|---|
  | 50 | **314** / 314 | 303 / 303 | 300 / 300 |
  | 55 | **380** / 380 | 378 / 376 | 347 / 347 |
  | 60 | 406 / **406** | 407 / 395 | 370 / 364 |
  | 65 | **431** / **385** | 422 / 369 | 400 / 343 |
  | 72 | **547** / **467** | 540 / 457 | 540 / 457 |

## Equipo y cartas (motor)

Fases de equipo, iguales en las tres salvo accesorios y cartas: Inicio 1–19, Arquero 20–32, Gakkung 33–45, Cazador 46–70 y Final 71–99. Cada pieza lleva alternativas en orden: primero lo de la plaza, después los drops que abren antes del final de la fase. Sin escudo: el arco es de dos manos.

**Arcos** (`e12-armas.mjs`, ab/h con el reparto de cada build; en la de trampas, sin trampas):

| nivel | arco | DEX/AGI | halcón | trampas (sin) |
|---|---|---|---|---|
| 20 | Arco Compuesto +0 / Arco Grande +0 / Bestia +0 / Bestia +6 | 1.363 / 1.709 / 1.930 / 1.996 | igual | — / — / — / 1.924 |
| 33 | Bestia +6 / Gakkung +0 / Gakkung +5 / Arbaleste +5 / Gakkung +5 con carta | 639 / 731 / 853 / 782 / 906–910 | 645 / 737 / 861 / 787 / 908–911 | 622 / 704 / 814 / — / 855–858 |
| 45 | Gakkung +0 / +5 / +5 con Esqueleto Arquero / Arbaleste +5 | 461 / 505 / 548 / 470 | 454 / 512 / 540 / 477 | 437 / 490 / 520 / — |
| 72 | Arco de Caza +0 / +5 / Gakkung +5 / Gakkung +5 con Hidra / Arco de Orc +5 / Gakkung[2] con 2 Hidras | 468 / 493 / 442 / 500 / 489 / 551 | 501 / 520 / 474 / 529 / 516 / 591 | 467 / 489 / 434 / 491 / — / 545 |
| 99 | Arco de Caza +0 / +5 / Gakkung +5 con Hidra / Balista +4 / Gakkung[2] con 2 Hidras | 398 / 413 / 403 / 418 / 434 | 454 / 470 / 451 / 487 / 482 | 337 / 357 / 342 / — / 370 |

Elegidos: Arco Compuesto (5.000 z) para empezar, Bestia (34.000 z) desde el 18, Gakkung (84.000 z) desde el 33 y **Arco de Caza (128.000 z) desde el 46**, con Flecha de Caza (+20 % a distancia con ese arco). El Gakkung con Hidra rinde lo mismo pero necesita la carta. El de 2 ranuras sale de un MVP (Lady Tanee) y la Balista también (Drácula, 0,05 %). Refinar a +5 da +4–5 %. Contra elementos rinde más la flecha del elemento (Cristal contra Fuego +17–28 %, Piedra contra Viento +19–24 %, Viento contra Agua +17 %): la app la elige por mapa.

**Accesorios y cartas** (`e17-cartas.mjs`, diferencia de ab/h contra Rosario + Cinturón con Zerom; Arco de Caza, Malla, Gafas de Protección, Botas, Sobrepeliz):

| al 72 / al 99 | DEX/AGI | halcón | trampas |
|---|---|---|---|
| Rosario ×2 | 0 % / +1 % | 0 % / **+1 %** | **+1 %** / 0 % |
| Cinturón + Zerom ×2 | **+5 % / +4 %** | **+3 %** / −1 % | 0 % / **+4 %** |
| Cinturón + Kukre ×2 | 0 % / 0 % | −2 % / +1 % | −1 % / 0 % |
| Capucha[1] + Raydric | 0 % / 0 % (−19 % de daño recibido) | 0 % / 0 % (−19 %) | 0 % / 0 % (−20 %) |
| Capucha[1] + Bafomé Jr. | +4 % / +2 % | +2 % / +3 % | +1 % / +2 % |
| Abrigo[1] + PecoPeco | −1 % / 0 % (−8 % de daño por HP) | 0 % / 0 % | 0 % / −1 % |
| Abrigo[1] + Poring (LUK +2) | 0 % / +1 % | +1 % / +1 % | +1 % / 0 % |
| Sandalias[1] + Matyr | +2 % / 0 % | +1 % / +1 % | +1 % / 0 % |
| Sandalias[1] + Verit | 0 % / +2 % | 0 % / 0 % | 0 % / +2 % |
| Sandalias[1] + Eggyra (SP +15 %) | 0 % / +2 % | +2 % / +2 % | **+6 % / +6 %** |
| Manzana de Guillermo Tell (topo) | +6 % / +5 % | +5 % / +1 % | +1 % / +6 % |

- **Accesorios**: dos Rosarios de la plaza (LUK +2, 30.000 z) en las tres. Sin cartas, un Cinturón no da nada y el Rosario rinde lo mismo que un Cinturón con Zerom. Con dos Cartas Zerom, la de DEX y la de trampas pasan a Cinturones (+3–5 %; trampas, desde el 86). En la Inicio va el Broche con ranura, porque Rosario y Cinturón piden nivel 20 y 25.
- **Capa**: Raydric en las tres. Baja el daño Neutro un 19–20 % sin perder abates, y es lo que más baja las caídas al 72 (6 de 16 contra 8 en la de DEX; 8 contra 14 en la de trampas). Bafomé Jr. da +2–4 % de abates si no hace falta.
- **Zapatos**: Matyr en la de DEX al 46–70 (+2 %), Verit al 71+ (+2 %); Eggyra en la de trampas (+6 %, el SP es su límite) y en la de halcón (+2 %).
- **Armadura**: PecoPeco en la de DEX y la de trampas (vida); Poring (LUK +2) en la de halcón.
- **Arma**: Drops en el Arco Compuesto y la Bestia (la de 2 ranuras: +1 % por carta); Esqueleto Arquero en el Gakkung (+8 % al 45; la Hidra solo rinde contra Orcos y humanoides). El Arco de Caza no tiene ranura.
- **Plaza de Prontera**: Gafas de Protección (DEF 5 por 40 z; ocupan arriba y en medio), Ropa de Baño (DEF 4, 2.000 z), Abrigo (DEF 5), Malla (DEF 6, DEX +1, desde el 45), Capucha, Sobrepeliz, Sandalias, Botas, Rosario y Cinturón.

## Cálculos del motor (los del JSON)

Equipo de la fase sin cartas ni refino, dos Rosarios, Concentrar cobrado. «ab/h» va con Concentrar cobrado.

**DEX/AGI**

| nivel | objetivo | atributos | habilidad | daño/uso | golpe normal | halcón por salida | ab/min60 | ab/h | SP se acaba | HP / FLEE (95 % pide) | % HP por golpe · pociones/min · caídas |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 40 | Senhora Orc | 1/26/11/6/51/1 | Ráfaga 10 | 1.195 | 350 × 1/s | — | 15,2 | 718 | 4,3 s | 725 / 91 (175) | 10,2 % · 24,5 Naranjas · 0/4 |
| 62 | Grand Orc | 1/47/18/13/59/30 | Ráfaga 10 | 2.486 | 344 × 1,3/s | 1.122 (3 golpes) | 14,4 | 433 | 11 s | 2.387 / 149 (209) | 10,2 % · 19,3 Amarillas · 0/4 |
| 85 | Kavach Icarus | 1/72/25/14/77/36 | Ráfaga 10 | 4.007 | 619 × 1,7/s | 1.936 (5) | 29 | 865 | 13,1 s | 4.531 / 213 (253) | 9 % · 30,5 Blancas · 0/4 |
| 99 | Zakudam | 1/78/30/14/99/36 | Ráfaga 10 | 2.623 | 405 × 1,9/s | 2.024 (5) | 9,6 | 299 | 14,2 s | 6.255 / 242 (237) | 3,6 % · 0 · 0/4 |

**Halcón**

| nivel | objetivo | atributos | habilidad | daño/uso | golpe normal | halcón por salida | ab/min60 | ab/h | SP se acaba | HP / FLEE (95 % pide) | % HP por golpe · pociones/min · caídas |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 40 | Senhora Orc | 1/23/5/5/53/7 | Ráfaga 10 | 1.210 | 355 × 1/s | — | 15,5 | 714 | 3,7 s | 686 / 88 (175) | 11,5 % · 29,5 · 0/4 |
| 62 | Grand Orc | 1/31/15/33/59/34 | Ráfaga 10 | 2.496 | 348 × 1,2/s | 1.254 (3) | 16,2 | 478 | 14,4 s | 2.326 / 131 (209) | 10,5 % · 28 · 0/4 |
| 85 | Kavach Icarus | 1/54/25/41/60/63 | Ráfaga 10 | 3.481 | 547 × 1,4/s | 2.200 (5) | 33 | 929 | 19,4 s | 4.531 / 193 (253) | 9 % · 45,5 · 0/4 |
| 99 | Zakudam | 1/79/30/44/60/70 | Ráfaga 10 | 1.838 | 295 × 1,7/s | 2.266 (5) | 9,2 | 347 | 19,7 s | 6.255 / 243 (237) | 3,5 % · 0 · 0/4 |

**Trampas**

| nivel | objetivo | atributos | habilidad | daño/uso | golpe normal | halcón por salida | ab/min60 | ab/h | SP se acaba | HP / FLEE (95 % pide) | % HP por golpe · pociones/min · caídas |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 40 | Senhora Orc | 1/1/6/18/55/13 | Ráfaga 10 | 1.226 | 360 × 0,9/s | — | 14,4 | 658 | 4,8 s | 693 / 63 (175) | 11,2 % · 31,5 · 0/4 |
| 62 | Grand Orc | 1/2/18/50/64/21 | Ráfaga 10 (la Aturdidora 4 rinde menos contra Fuego) | 2.586 | 357 × 1/s | 1.358 (3) | 16,5 | 434 | 19,2 s | 2.387 / 98 (209) | 10,2 % · 32 · 0/4 |
| 85 | Kavach Icarus | 1/13/29/76/79/21 | Trampa Aturdidora 5 | 5.792 | 648 × 1,1/s | 2.640 (5) | 34,9 | 1.079 (sin trampas 793) | no | 4.674 / 147 (253) | 8,7 % · 56,5 · 0/4 |
| 99 | Zakudam | 1/14/30/86/98/21 | Trampa Aturdidora 5 | 3.952 | 393 × 1,2/s | 2.816 (5) | 8,7 | 339 (sin trampas 250) | no | 6.255 / 170 (237) | 3,3 % · 19,8 · 0/4 |

## Lo que no se pudo simular

- El motor pelea 1 contra 1 y sin caminar: no mide el tiempo entre monstruos, el área de la Lluvia de Flechas, la Mina y la Explosiva, ni el salpicón del halcón (3×3). Las trampas de área y el halcón rinden más en mapas con grupos de lo que dicen estas cifras.
- La colocación de trampas la modela el motor (ciclo ~1,8 s, una onda por uso). Cómo las colocaría el bot del servidor no se pudo comprobar, porque hoy la app no se las configura.
- El costo de Concentrar se descuenta con una aproximación (proporción del SP que vuelve a la habilidad), no con una simulación que lo lance.
- La supervivencia es pesimista: el monstruo pega desde el primer segundo, 1 contra 1. Al 72 nadie sobrevive a la Egnigem Cenia ni al Agressor en este modelo. No se midieron varios monstruos a la vez.
- Refino, cartas y drops raros son objetivos: los cálculos van sin cartas ni refino y los arcos de MVP (Gakkung de 2 ranuras, Balista) quedan fuera de lo recomendado.
- Pendiente para quien integra: agregar las trampas de daño y el Ataque Aéreo a la tabla de habilidades de la app (para que la de trampas las use), y que su estimación cuente el halcón automático.
