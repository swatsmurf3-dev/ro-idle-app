# Grupo sabio: informe

Se entregan **`sabio-bolt`** y **`sabio-suporte`**, las dos con `"reemplaza": true` y el mismo id que tienen hoy en la app.

Validador: `node validar.mjs salida/sabio.json` da **0 errores y 0 avisos**.

Scripts en `BUILDS/trabajo-sabio/`:
- `generar.mjs` arma el JSON y calcula los `calculos` (`--recalcular` rehace la caché `res-generar.json`).
- `plan.mjs` tiene las fases, el orden de habilidades, el equipo por nivel y una réplica de cómo reparte la app los puntos (`SeguirBuild.siguienteAtributo`: sube el atributo al que más le falta en proporción).
- Comparaciones, con su salida en `res-*.txt`: `compara.mjs` (plan, oficial y app), `bolt-grid.mjs`, `bolt-trans.mjs`, `dex-scan.mjs`, `sobrev.mjs`, `vit-medio.mjs`, `magias-vs.mjs`, `armas2.mjs`, `cartas.mjs`, `explorar3.mjs`, `explorar5.mjs`, `fc-test.mjs`, `campo-test.mjs`, `desejo-*.mjs` y `suporte-valor.mjs`.

## Métrica
Se usó `simularSustentado` del motor del juego. Todas las cifras de «abates/min» de este informe son el ritmo de la proyección de una hora del propio motor (`hora.segundosPorAbate`), que cuenta el SP real. «60 s» es el primer minuto, empezando con el SP lleno.

Para la supervivencia se corrió con el monstruo pegando y Poción Amarilla (antes del 60) o Blanca (desde el 60) al 50 % del HP. «Caídas» son las corridas de 60 s en las que muere, de 4 por objetivo.

El motor pone al monstruo pegando desde el primer segundo. Para un mago que lanza a 9 casillas es pesimista, pero en el Laboratorio Biológico 2 todos atacan primero, así que se usó como medida relativa, igual que en la build modelo del bardo.

## 1. Hallazgos que cambian la build
| hallazgo | dato del motor |
|---|---|
| Las Lanzas del Sabio llevan un ajuste ×2 y desde el nivel 4 tardan lo mismo: 2,5 s de conjuración y 1,5 s de espera, en `tempoConjuracao` y `atrasoDeAcao`. | Sabio job 1 contra Mago job 50, con los mismos atributos y equipo: 7.403 contra 5.518 por Lanzas de Fuego 10 a la Señora Orc. |
| Columna de Piedra, Furia de la Tierra y Espíritus Ancianos pierden contra las Lanzas en todos los objetivos (`magias-vs.mjs`). | Kavach Icarus (Viento 2): Lanzas de Fuego 10, 22 abates/min; Columna de Piedra 5, 9,9; Furia 5, 8,9. Laurell Weinder (Fantasma 2): Lanzas 11,9; Espíritus Ancianos 10, 9,8. Zakudam: Lanzas 10,5; Columna 2,2. |
| Lanzamiento Libre no cambia nada en el motor (`fc-test.mjs`). | Mismo ciclo (2,75 / 2 / 1,82 s) y los mismos abates con nivel 0, 1, 4 o 10. |
| Deseo Arcano resta a quien lanza Lanzas: las Lanzas automáticas gastan 2/3 de su SP. Se simuló con `motor-as.mjs`, una copia que solo añade la elección de magia que el juego da desde el servidor. | Al 70, Lanzas 10 con golpe normal: 24 abates en el primer minuto; con Deseo, 20,6 y el SP se acaba a los 255 s. Al 99, 7,5 contra 7,2. El Sabio de golpe con Deseo «puro» mata 5,8–7,5/min al 85–99, contra 26–30 del de Lanzas. |
| Aumentar Recuperación de SP 10 es obligatoria (`explorar3.mjs`). | Mago 40: 18,2 abates/min con nivel 10, 10,7 con nivel 5 y 3,4 sin ella. Sabio 70: 17,2, 12,3 y 5,1. |
| Hay un umbral de DES 60. El bot mete golpes normales entre lanzamientos: con DES < 60 caben 2 y con DES ≥ 60, 1 (`dex-scan.mjs` al 85). | El ciclo baja de 2,68 a 2,02 s: de 22–23 a 30 abates/min contra lo que cae de un lanzamiento. |

## 2. Atributos
Cuadrículas VIT × DES con el resto en INT (AGI, STR y SOR en 1) al 40, 55, 70, 85 y 99 (`grid-bolt.txt` y `res-bolt-grid-70.txt`). Los mejores de cada nivel:

| nivel | mejor (VIT/INT/DES) | abates/min | notas |
|---|---|---|---|
| 40 (Mago) | 10/56/20 | 18,3 | con DES 30 o más se acaba el SP (17,3 → 11,9) |
| 55 | 1/76/30 · 15/72/30 | 19,0 · 18,6 | VIT 25 cuesta un 7 % |
| 70 | 20/92/35 · **30/88/35** | 22,0 · 21,9 | mata casi todo de un lanzamiento; VIT 35 cuesta un 10 % |
| 85 | 1/99/65 · 25/99/60 | 30,8 · 29,8 | DES 60 da +30 % (22,9 → 29,8) |
| 99 | 30/99/90 · **42/99/85** | 17,5 · 17,9 | la VIT casi no cuesta: ya sobra para INT 99 (`sobrev.mjs`, 4 objetivos) |

La transición (`bolt-trans.mjs`) muestra cuándo conviene DES 60: al 74, 23,9 contra 22,0; al 78, **28,2 contra 22,0**; al 82, 30 contra 22. La app reparte en proporción a lo que falta y llegaba a DES 60 recién al 84. Por eso hay una fase propia **71–79 que solo sube DES**, que llega a 60 al 79.

Supervivencia (`sobrev.mjs` y `vit-medio.mjs`, Laboratorio Biológico 2):

| nivel | atributos | abates/min | caídas |
|---|---|---|---|
| 70 | 1/20/92/35 | 22,0 | 12/16 |
| 70 | **1/30/88/35** | **21,9** | **7/16** |
| 70 | 1/35/86/35 | 19,9 | 5/16 |
| 85 | 1/99/65 · 25/99/60 · 35/94/60 | 27,4 · 26,6 · 26,3 | 8 · 7 · 4 /16 |
| 99 | todos los repartos | | 0/16 |

VIT 30 al 70 sale gratis y baja las caídas de 12 a 7.

### Fases (todas caben; a ninguna le sobran más de 8 puntos)

`sabio-bolt`:

| niveles | STR/AGI/VIT/INT/DES/SOR |
|---|---|
| 1–25 | 1/1/1/40/14/1 |
| 26–40 | 1/1/10/56/20/1 |
| 41–55 | 1/1/15/72/30/1 |
| 56–70 | 1/1/30/88/35/1 |
| 71–79 | 1/1/30/88/60/1 |
| 80–86 | 1/1/35/97/62/1 |
| 87–99 | 1/1/45/99/85/1 |

`sabio-suporte`:

| niveles | STR/AGI/VIT/INT/DES/SOR |
|---|---|
| 1–25 | 1/1/5/39/13/1 |
| 26–40 | 1/1/15/54/20/1 |
| 41–55 | 1/1/25/68/30/1 |
| 56–70 | 1/1/35/86/35/1 |
| 71–79 | 1/1/35/86/60/1 |
| 80–86 | 1/1/40/95/62/1 |
| 87–99 | 1/1/52/99/80/1 |

### Contra la oficial y la de la app
Mismo equipo de la plaza, mismas habilidades (las del plan a ese nivel) y mismos objetivos de la ruta oficial (`compara.mjs`). Los atributos de cada build son los que tendría a ese nivel repartiendo como la app. Cifras en abates/min; las caídas van entre paréntesis, de 16 corridas.

| nivel | bolt (plan) | suporte (plan) | oficial Sage/magia | app sabio-bolt | app sabio-suporte |
|---|---|---|---|---|---|
| 20 | **13,6** | 13,6 | 13,3 | 13,7 | 13,3 |
| 30 | **15,1** | 14,5 | 13,8 | 12,4 | 12,1 |
| 40 | **19,0** | 19,0 | 17,9 | 18,2 | 17,9 |
| 50 | **15,5** | 14,2 | 13,2 | 12,6 | 11,5 |
| 60 | **22,0** | 22,0 | 20,2 | 20,0 | 16,3 |
| 70 | **21,9** (7) | 19,9 (5) | 19,9 (8) | 17,7 (8) | 15,8 (4) |
| 80 | **28,6** (4) | 27,8 (4) | 27,7 (4) | 25,2 (4) | 20,9 (4) |
| 85 | **26,6** (4) | 26,3 (4) | — | 25,4 (4) | 22,5 (2) |
| 90 | 16,3 | 15,4 | **16,4** | 13,9 | 11,4 |
| 99 | **17,9** | 17,4 | 16,4 | 17,9 | 14,7 |

Al 90 la oficial empata porque ya tiene INT 99, mientras el plan está subiendo DES y VIT. La de apoyo de la app de hoy mata entre un 15 y un 30 % menos del 50 al 90.

## 3. Habilidades
- **Mago (49 puntos):** Lanzas de Fuego 3 → Recuperación 5 → Lanzas de Fuego 5 → Recuperación 10 → Lanzas de Fuego 10 → Relámpago 10 → Lanzas de Hielo 10 → Petrificar 1 → Ráfaga Congelante 1 → Tormenta de Rayos 7.
  - Ese orden temprano es el que más mata del 14 al 35 (`explorar5.mjs`): 14,9 de media, contra 14,4 (Fuego 5 → Rec. 10 → Fuego 10), 14,3, 13,6 y 11,1 (Fuego 10 primero).
  - Relámpago va antes que Hielo por los mapas del 16 al 30 (Agua 13 % contra Fuego 8 %) y el Esporo de la ruta.
  - Petrificar 1 abre Encantar con Terremoto.
  - Los últimos 8 puntos (Ráfaga 1 y Tormenta 7) no suman en el motor (es 1 contra 1), pero hay que gastarlos antes del cambio de clase.
- **Sabio, `sabio-bolt` (49):** Estudio de Libros 9 → Dragonología 5 → Llama 2 → Volcán 5 → Escarcha 2 → Diluvio 5 → Vendaval 2 → Huracán 5 → Estudio de Libros 10 → Llama 5 → Escarcha 5 → Vendaval 5 → Terremoto 4.
  - Primero lo que siempre suma: Dragonología da +1 % al 85 y +13 % al 99 (INT 99 + 3 cruza un umbral contra Zakudam).
  - Después los campos para su propio daño: +3 % al 85 y +14 % al 99 si el bot pelea encima.
  - Lo que sobra va a los encantos (para el grupo).
- **Sabio, `sabio-suporte` (49):** Estudio de Libros 5 → Llama 4 → Escarcha 4 → Terremoto 4 → Vendaval 4 → Volcán 5 → Diluvio 5 → Huracán 5 → los cuatro encantos a 5 → Estudio de Libros 9 → Dragonología 5.
  - Nivel 4 es el primero que no falla (100 %); el 5 dura 30 minutos en vez de 20.
  - El orden de los encantos sigue lo que más se caza: Tierra (Llama), Fuego (Escarcha), Viento (Terremoto) y Agua (Vendaval).

Valor para el grupo (`suporte-valor.mjs`, con los compañeros de ejemplo del motor), en dps:

| compañero | Tierra, con Llama | Fuego, con Escarcha |
|---|---|---|
| Caballero de lanza | 318 → 636 (+100 %) contra el Wood Goblin; +140 % con Volcán | 361 → 632 (+75 %) contra la Egnigem Cenia; +110 % con Diluvio |
| Asesino de katar | +50 % (Tierra 1) a +100 % (Tierra 3) | +75 % |
| Cazador de arco | +42 % (Tierra 1) a +81 % (Tierra 3) | +60 % |

## 4. Equipo y cartas (motor)
Armas, con los atributos del plan (`armas2.mjs`), en abates/min:

| nivel | Cetro | Báculo | Biblia | Principios | B. Arcano (jefe) |
|---|---|---|---|---|---|
| 30 | 16,3 (+8 %) | 15,1 | — | — | 16,7 |
| 55 | 19,7 | 19,5 | 19,5 | — | 20,0 |
| 62 | 22 | 22 | **25 (+14 %)** | **25 (+14 %)** | 22 |
| 70 | 21,9 | 21,6 | 22,9 (+6 %) | **25 (+16 %)** | 21,8 |
| 80 | **28,6** | 27,8 | 25,5 | 27,0 | 28,5 |
| 85 | **26,6** | 26,3 | 23,6 | 24,2 | 26,6 |
| 99 | **17,9 (+7 %)** | 16,8 | 13,3 | 15,4 | 18,1 |

El libro gana mientras todo cae de un lanzamiento y la DES no llega a 60, porque su golpe normal intercalado acorta el ciclo. Con DES 60 vuelve a mandar el MATQ del báculo. Por eso:
- `sabio-bolt` usa la **Biblia** de la plaza (120.000 z) del 46 al 78 y el **Cetro** desde el 79.
- `sabio-suporte`, con menos INT, no gana con la Biblia (99 % al 70) y usa el Cetro; Principios rinde un +17 % al 70 si cae.

Plaza de Prontera:
- Tiara (DEF 3, DEFM 3).
- Ropa Interior (DEF 4 por 2.000 z) y después Abrigo (DEF 5).
- Vembrasa (el báculo es de una mano).
- Capucha y Sobrepeliz.
- Sandalias y Zapatos.
- Cinturón con ranura para la Zerom.

Drops alcanzables:
- Abrigo de Piel [1] del Armeyer Dinze, en el propio Laboratorio Biológico 2.
- Botas de Vidar, en la Torre de Thanatos 2.
- Vembrasa [1] de la Laurell Weinder, en el Laboratorio Biológico 1.

Cartas (`cartas.mjs`):

| nivel | carta o combinación | efecto en el motor |
|---|---|---|
| 70 | Sapo de Thara | caídas de 7 a 3 de 16 |
| 70 | Raydric | caídas de 7 a 4 |
| 70 | PecoPeco | caídas de 7 a 5 |
| 70 | Verit | caídas de 7 a 6 |
| 70 | las cuatro juntas | 0 caídas |
| 70 | cartas de daño | 0 %: ya mata de un lanzamiento |
| 85 | Zerom ×2 | +3 % de abates (26,6 → 27,5) |
| 85 | Sapo de Thara | 0 caídas |
| 85 | Sauce Anciano, Drops, Sohee | 0 % |

## Supuestos y lo que no se simuló
- **Nivel de clase:** Mago job 40 al base 38 y job 50 al 46, cuando cambia a Sabio con los 49 puntos gastados. Sabio job 1 al 46, 20 al 60, 40 al 80 y 50 al 90.
- **Equipo de los cálculos:** el de la plaza y sin refinar. Los cálculos se hicieron sin cartas, salvo en la prueba de cartas.
- **Elección de Lanza:** la app elige la Lanza por monstruo. Aquí se tomó la que más abates da en la hora contra cada uno, igual que su plan «por monstruo».
- **Combate 1 contra 1:** el motor no mide caminar ni grupos de monstruos. Por eso la Tormenta de Rayos y las magias de área no se pudieron valorar.
- **Campos:** el motor los modela como estado. En el juego quedan en el suelo (7×7) y solo cuentan si el bot pelea encima. No se pudo comprobar si el bot del juego los mantiene: la app solo automatiza los encantos (en mapas donde ganan ≥ 5 %).
- **Deseo Arcano:** solo se pudo simular con la copia del motor que inyecta la magia elegida (`motor-as.mjs`). El motor oficial no la elige.
- **Supervivencia:** con el monstruo pegando desde el principio, la Egnigem Cenia tumba a cualquier reparto razonable al 70. Que la app prefiera otro mapa si muere ahí.
