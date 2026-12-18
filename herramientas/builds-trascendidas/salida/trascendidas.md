# Builds trascendidas

La parte trascendida de las builds que se usan hoy (KnightSkuner, Redingo, SarenixX), una de arquero, la del Bardo de grupo (v1.241), la de la Bailarina de grupo (v1.245), la pareja de Percepción Mental, Ministril y Gitana (v1.254), y la de Tambor Ensordecedor (v1.262); números de esas dos sesiones con el motor actual y el reparto de puntos de la app, no en numeros.json. Cada una sigue a su build base después del renacimiento:
Aprendiz T (9 puntos), la 1ª clase T hasta el job 40 (39 puntos) y la 2ª trascendida (69 puntos); 52 puntos de atributo más que la base en cada nivel. Números del motor de combate del juego (salida/numeros.json).

## Lord Caballero — Lanza, Perforar y Aura de Espada (en Peco Peco)

`cavaleiro-lanca` · Novice_High › Swordman_High › Lord_Knight

Lo que sigue al renacer de «Caballero — Lanza y Perforar con INT (en Peco Peco)»: el mismo Perforar sostenido con INT, más Aura de Espada 5, los 52 puntos de atributo de más y los 69 puntos de habilidad del Lord Caballero (20 más que el Caballero), y otra vez en el Peco Peco desde la Maestría de Caballería 5. Mata un 18–30 % más que el Caballero al mismo nivel.

**Atributos por fase** (STR/AGI/VIT/INT/DEX/LUK)

| Niveles | STR | AGI | VIT | INT | DEX | LUK |
|---|---|---|---|---|---|---|
| 1–20 | 30 | 1 | 8 | 1 | 30 | 1 |
| 21–40 | 45 | 1 | 16 | 20 | 35 | 1 |
| 41–55 | 49 | 1 | 21 | 49 | 35 | 1 |
| 56–70 | 65 | 1 | 30 | 60 | 35 | 1 |
| 71–85 | 68 | 20 | 30 | 83 | 35 | 1 |
| 86–99 | 74 | 54 | 30 | 90 | 35 | 1 |

**Orden de las habilidades**

Habilidad Básica 9 → Maestría de Espada 10 → Golpe Fulminante 5 → Aumentar Recuperación de HP 10 → Golpe Fulminante 10 → Impacto Explosivo 5 → Maestría de Mandoble 4 → Maestría de Lanza 1 → Perforar 10 → Maestría de Lanza 10 → Maestría de Mandoble 5 → Aura de Espada 5 → Provocar 5 → Aguante 1 → Montar Peco Peco 1 → Maestría de Caballería 5 → Impacto Explosivo 10 → Provocar 8 → Lanza Bumerán 5 → Contraataque 5 → Puñalada de Lanza 10 → Blandir Lanza 3

**Por qué**

- Perforar sigue siendo el ataque: 7 SP y 3 golpes contra Grandes. Perforar en Espiral 5 cuesta 30 SP y contra Grandes no pega más (3.585 por uso contra Zakudam al 99; Perforar, 4.054): con el SP que regenera, el Lord Caballero mata con ella menos de la mitad (472 contra 1.038 abates/hora al 99, sumando Zakudam y Archdam).
- Aura de Espada 5 cuesta 25 SP por minuto y suma 100 de daño a cada golpe: contra el Grand Orc al 70, Perforar pasa de 2.732 a 3.302 por uso. Abates: +1 % al 70, +10 % al 85 y +6 % al 99. Lanza Dínamo no compensa: sus 40 SP por minuto salen de Perforar y baja la DEF (−16 % al 70, −10 % al 85, −3 % al 99).
- Los 52 puntos de más: DEX 30 hasta el 20 (rinde un 4 % más que STR 40), STR 45 y DEX 35 al 40, INT 49 al 55 y STR después. Al 99, AGI 54 (el Caballero, 45) rinde el 95 % del mejor reparto probado (89/42/30/83/35/1) con un 44 % menos de Pociones Blancas (7,3 contra 13,0 por minuto).
- En el Peco Peco (Montar Peco Peco 1 y Maestría de Caballería 5 en vez de Mandoble Acelerado 10, que con lanza no sale): el golpe va igual de rápido que a pie, la Maestría de Lanza da 5 por nivel en vez de 4 y al Mediano le pega como al Grande. Contra la misma build a pie (abates por hora): +3 % al 70 (+1 % contra Kaho), +3 % al 85 (+4 % contra Dimik (Vento)) y +1 % al 99 (+2 % contra Zakudam y +0 % contra Archdam). Además carga 1.000 más.
- Contra el Caballero de la misma build (misma lanza y objetivos, los dos en el Peco Peco desde la Maestría de Caballería 5; abates por hora): 774 contra 643 al 55 (+20 %), 967 contra 821 al 70 (+18 %), 978 contra 750 al 85 (+30 %) y 1.038 contra 841 al 99 (+23 %).
- Habilidades: Espadachín T con los 39 puntos de antes del cambio (Pericia con Espada, Golpe Fulminante, Aumentar Recuperación de HP, Impacto Explosivo 5 y Pericia con Espada de Dos Manos 4, que con Golpe Fulminante 5 son lo que pide Aura de Espada). Del Lord Caballero: Pericia con Lanza 1 y Perforar 10 primero (job 1–11), Pericia con Lanza 10, Aura de Espada 5, Provocar 5, Aguante 1, Montar Peco Peco 1 y Maestría de Caballería 5 (hacia el job 38) y después relleno que el bot no usa mal.

**Cuidados**

- No aprende Perforar en Espiral, Lanza Dínamo ni Berserk, a propósito: las dos primeras gastan el SP de Perforar, y Berserk no deja beber pociones y deja el HP al mínimo al terminar (la app no la pone en el bot).
- En el Peco Peco desde la Maestría de Caballería 5 (Lord Caballero job 38, hacia el 62): la app la sube sola, gratis, como el botón «Montar» de la mochila; antes caza a pie. Aguante 1 está solo porque Montar Peco Peco lo pide: la app no lo usa (es para los tanques).
- Aura de Espada la mantiene el bot puesta como apoyo propio (25 SP por minuto).
- Perforar llega a 10 hacia el 52 (Lord Caballero job 11); antes caza con Golpe Fulminante o con Perforar a medias.
- Al renacer el equipo queda en la mochila: la Alabarda pide nivel 33 y la Armadura Metálica el 40. El plan de equipo y cartas por nivel es el de la build del Caballero.
- Calculada con el motor de combate del juego: monstruo pegando y Pociones Blancas al 50 % del HP, y el SP de Aura de Espada descontado. Nivel de clase simulado con la ruta de caza: Espadachín T job 40 hacia el 51; la 2ª trascendida job 30 al 55, 47 al 70, 62 al 85 y 70 hacia el 95.

**Cálculos**

- Nv 55 · Grand Orc (1213) · Perforar 10 con Aura de Espada 5 · Alabarda +5 con Esqueleto Obrero · 2.768 por uso · 6,3 abates por minuto · 381 abates por hora; atributos 49/1/21/49/35/1 (STR/AGI/VIT/INT/DEX/LUK), Lord Caballero job 30; HP 4.112, SP 328; 8,6 Pociones Blancas/min con el monstruo pegando. El Caballero de la misma build (job 28, 49/1/21/40/35/1): 304 abates por hora, 8,2 pociones/min
- Nv 55 · Raydric Arqueiro (1276) · Perforar 10 con Aura de Espada 5 · Alabarda +5 con Esqueleto Obrero · 1.839 por uso · 6,6 abates por minuto · 394 abates por hora; atributos 49/1/21/49/35/1 (STR/AGI/VIT/INT/DEX/LUK), Lord Caballero job 30; HP 4.112, SP 328; 11,6 Pociones Blancas/min con el monstruo pegando. El Caballero de la misma build (job 28, 49/1/21/40/35/1): 339 abates por hora, 11,4 pociones/min
- Nv 70 · Grand Orc (1213) · Perforar 10 con Aura de Espada 5, en el Peco Peco · Alabarda +5 con Esqueleto Obrero · 3.302 por uso · 9,0 abates por minuto · 538 abates por hora; atributos 65/1/30/60/35/1 (STR/AGI/VIT/INT/DEX/LUK), Lord Caballero job 47; HP 7.017, SP 442; 7,0 Pociones Blancas/min con el monstruo pegando. El Caballero de la misma build (job 45, 58/2/30/60/35/1): 458 abates por hora, 6,7 pociones/min
- Nv 70 · Kaho (1072) · Perforar 10 con Aura de Espada 5, en el Peco Peco · Alabarda +5 con Esqueleto Obrero · 2.715 por uso · 7,2 abates por minuto · 430 abates por hora; atributos 65/1/30/60/35/1 (STR/AGI/VIT/INT/DEX/LUK), Lord Caballero job 47; HP 7.017, SP 442; 5,0 Pociones Blancas/min con el monstruo pegando. El Caballero de la misma build (job 45, 58/2/30/60/35/1): 364 abates por hora, 5,0 pociones/min
- Nv 85 · Archdam (1668) · Perforar 10 con Aura de Espada 5, en el Peco Peco · Alabarda +5 con Hidra · 4.338 por uso · 9,7 abates por minuto · 585 abates por hora; atributos 68/21/30/83/35/1 (STR/AGI/VIT/INT/DEX/LUK), Lord Caballero job 62; HP 10.209, SP 609; 8,9 Pociones Blancas/min con el monstruo pegando. El Caballero de la misma build (job 50, 65/21/30/80/35/1): 458 abates por hora, 9,6 pociones/min
- Nv 85 · Dimik (Vento) (1670) · Perforar 10 con Aura de Espada 5, en el Peco Peco · Alabarda +5 con Hidra · 2.055 por uso · 6,6 abates por minuto · 394 abates por hora; atributos 68/21/30/83/35/1 (STR/AGI/VIT/INT/DEX/LUK), Lord Caballero job 62; HP 10.209, SP 609; 7,3 Pociones Blancas/min con el monstruo pegando. El Caballero de la misma build (job 50, 65/21/30/80/35/1): 292 abates por hora, 7,5 pociones/min
- Nv 99 · Zakudam (1979) · Perforar 10 con Aura de Espada 5, en el Peco Peco · Alabarda +5 con Hidra · 4.054 por uso · 6,2 abates por minuto · 374 abates por hora; atributos 74/54/30/90/35/1 (STR/AGI/VIT/INT/DEX/LUK), Lord Caballero job 70; HP 13.762, SP 736; 7,1 Pociones Blancas/min con el monstruo pegando. El Caballero de la misma build (job 50, 74/45/30/90/35/1): 304 abates por hora, 10,9 pociones/min
- Nv 99 · Archdam (1668) · Perforar 10 con Aura de Espada 5, en el Peco Peco · Alabarda +5 con Hidra · 4.437 por uso · 11,1 abates por minuto · 664 abates por hora; atributos 74/54/30/90/35/1 (STR/AGI/VIT/INT/DEX/LUK), Lord Caballero job 70; HP 13.762, SP 736; 0,3 Pociones Blancas/min con el monstruo pegando. El Caballero de la misma build (job 50, 74/45/30/90/35/1): 537 abates por hora, 4,2 pociones/min

## Paladín — Crux Divinum y Escudo Reflectante

`templario-crux` · Novice_High › Swordman_High › Paladin

Lo que sigue al renacer de «Cruzado — Crux Divinum (espada y escudo)»: caza no muertos y demonios con Crux Divinum 10, aguanta con Bloqueo 10, Fe 10 y Curar 10, y con los puntos de más suma Escudo Reflectante 10 (devuelve el 40 % del daño cuerpo a cuerpo). Mata un 14–57 % más que el Cruzado al mismo nivel.

**Atributos por fase** (STR/AGI/VIT/INT/DEX/LUK)

| Niveles | STR | AGI | VIT | INT | DEX | LUK |
|---|---|---|---|---|---|---|
| 1–20 | 20 | 1 | 19 | 13 | 26 | 1 |
| 21–35 | 38 | 1 | 21 | 24 | 26 | 1 |
| 36–46 | 49 | 1 | 25 | 33 | 26 | 1 |
| 47–60 | 62 | 1 | 29 | 42 | 33 | 1 |
| 61–75 | 76 | 1 | 36 | 50 | 41 | 1 |
| 76–89 | 90 | 1 | 41 | 58 | 49 | 1 |
| 90–99 | 98 | 1 | 48 | 65 | 54 | 1 |

**Orden de las habilidades**

Habilidades Básicas 9 → Golpe Fulminante 5 → Pericia con Espada 10 → Golpe Fulminante 10 → Aumentar Recuperación de HP 10 → Impacto Explosivo 9 → Fe 7 → Cruz Sagrada 10 → Fe 10 → Bloqueo 10 → Medicar 1 → Protección Divina 3 → Flagelo del Mal 5 → Curar 10 → Golpe de Escudo 3 → Escudo Bumerán 3 → Escudo Reflectante 10 → Flagelo del Mal 9

**Por qué**

- Escudo Reflectante 10 (16 SP por minuto) es lo que más suma: devuelve el 40 % de cada golpe cuerpo a cuerpo. Al 85, +29 % contra el Massacre y +34 % contra Archdam; al 99, +9 % contra el Necromante y +30 % contra Archdam.
- Los otros ataques del Paladín, probados con el motor: Impacto Rápido rinde casi como Crux Divinum (entre −8 % y +8 % según el monstruo) y Gloria Domini (2.000 fijos por uso) mata un 16–29 % menos. Crux Magnum cuesta HP en cada uso y solo gana contra el Necromante al 99 (158 contra 61 abates/hora); para que quepan sus 10 puntos el Escudo Reflectante queda en 4: −13 % de abates al 85 y +17 % al 99, todo por el Necromante.
- Los 52 puntos de más: DEX 26 desde el principio (al 20 rinde un 8 % más que STR 32) y STR 5 por encima de la base en cada fase; lo que sobra, a INT y VIT. Al 99, 98/1/48/65/54/1 (el Cruzado: 94/1/48/64/54/1).
- Contra el Cruzado de la misma build (mismo equipo y objetivos, abates por hora): 362 contra 319 al 55 (+14 %), 425 contra 370 al 70 (+15 %), 363 contra 230 al 85 (+57 %) y 397 contra 266 al 99 (+49 %).
- Habilidades: Espadachín T con Golpe Fulminante, Pericia con Espada, Aumentar Recuperación de HP e Impacto Explosivo 9; sin Provocar ni Aguante (solo hay 39 puntos antes del cambio, y Aguante gasta SP si el personaje queda de tanque). Del Paladín, el orden del Cruzado (Fe 7, Crux Divinum 10, Fe 10, Bloqueo 10, Medicar, Protección Divina 3, Flagelo del Mal 5, Curar 10), después Golpe de Escudo 3 y Escudo Bumerán 3 (los pide el Escudo Reflectante), Escudo Reflectante 10 y Flagelo del Mal hasta 9.

**Cuidados**

- Massacre sigue siendo el que más castiga: unas 31 Pociones Blancas por minuto al 85 (37 el Cruzado). El Escudo Reflectante le devuelve daño, pero no le quita golpes.
- El Escudo Reflectante lo mantiene el bot puesto como apoyo propio (16 SP por minuto). Bloqueo (6 SP por minuto), solo cuando en el grupo le toca de tanque: sola, la app no lo pone. Los cálculos son con Bloqueo, como los del Cruzado.
- Crux Divinum pide Fe 7: del 51 al ~52 (Paladín job 1–7) caza con Golpe Fulminante.
- Hasta el ~51 sigue siendo Espadachín T: la Flamberge (solo Caballero y Cruzado, y sus trascendidas) espera al cambio de clase. El plan de equipo y cartas por nivel es el de la build del Cruzado.
- Calculada con el motor de combate del juego: monstruo pegando y Pociones Blancas al 50 % del HP, y el SP de Bloqueo y del Escudo Reflectante descontado. Nivel de clase simulado con la ruta de caza: Espadachín T job 40 hacia el 51; la 2ª trascendida job 30 al 55, 47 al 70, 62 al 85 y 70 hacia el 95.

**Cálculos**

- Nv 55 · Esqueleto Prisioneiro (1196) · Crux Divinum 10 con Bloqueo · Flamberge +5 y Escudo +4 · 3.649 por uso · 4,3 abates por minuto · 258 abates por hora; atributos 57/1/27/39/31/1 (STR/AGI/VIT/INT/DEX/LUK), Paladín job 30; HP 6.089, SP 475; 4,6 Pociones Blancas/min con el monstruo pegando. El Cruzado de la misma build (job 28, 52/1/27/36/30/1): 216 abates por hora, 5,4 pociones/min
- Nv 55 · Druida Maligno (1117) · Crux Divinum 10 con Bloqueo · Flamberge +5 y Escudo +4 · 3.229 por uso · 1,7 abates por minuto · 105 abates por hora; atributos 57/1/27/39/31/1 (STR/AGI/VIT/INT/DEX/LUK), Paladín job 30; HP 6.089, SP 475; 1,9 Pociones Blancas/min con el monstruo pegando. El Cruzado de la misma build (job 28, 52/1/27/36/30/1): 103 abates por hora, 2,5 pociones/min
- Nv 70 · Druida Maligno (1117) · Crux Divinum 10 con Bloqueo · Flamberge +5 y Escudo +4 · 4.253 por uso · 2,7 abates por minuto · 164 abates por hora; atributos 71/1/34/47/39/1 (STR/AGI/VIT/INT/DEX/LUK), Paladín job 47; HP 8.306, SP 639; 0,3 Pociones Blancas/min con el monstruo pegando. El Cruzado de la misma build (job 45, 66/1/34/46/38/1): 149 abates por hora, 1,4 pociones/min
- Nv 70 · Grand Orc (1213) · Crux Divinum 10 con Bloqueo · Flamberge +5 y Escudo +4 · 1.940 por uso · 4,4 abates por minuto · 262 abates por hora; atributos 71/1/34/47/39/1 (STR/AGI/VIT/INT/DEX/LUK), Paladín job 47; HP 8.306, SP 639; 1,4 Pociones Blancas/min con el monstruo pegando. El Cruzado de la misma build (job 45, 66/1/34/46/38/1): 221 abates por hora, 3,0 pociones/min
- Nv 85 · Massacre (1864) · Crux Divinum 10 con Bloqueo 10 y Escudo Reflectante 10 · Flamberge +5 y Escudo +4 · 4.717 por uso · 1,1 abates por minuto · 66 abates por hora; atributos 86/1/40/55/47/1 (STR/AGI/VIT/INT/DEX/LUK), Paladín job 62; HP 11.208, SP 823; 30,8 Pociones Blancas/min con el monstruo pegando. El Cruzado de la misma build (job 50, 81/1/40/55/47/1): 43 abates por hora, 36,5 pociones/min
- Nv 85 · Archdam (1668) · Crux Divinum 10 con Bloqueo 10 y Escudo Reflectante 10 · Flamberge +5 y Escudo +4 · 2.462 por uso · 5,0 abates por minuto · 297 abates por hora; atributos 86/1/40/55/47/1 (STR/AGI/VIT/INT/DEX/LUK), Paladín job 62; HP 11.208, SP 823; 2,6 Pociones Blancas/min con el monstruo pegando. El Cruzado de la misma build (job 50, 81/1/40/55/47/1): 188 abates por hora, 4,6 pociones/min
- Nv 99 · Necromante (1870) · Crux Divinum 10 con Bloqueo 10 y Escudo Reflectante 10 · Flamberge +5 y Escudo +4 · 7.082 por uso · 1,0 abates por minuto · 61 abates por hora; atributos 98/1/48/65/54/1 (STR/AGI/VIT/INT/DEX/LUK), Paladín job 70; HP 14.799, SP 1.021; 5,7 Pociones Blancas/min con el monstruo pegando. El Cruzado de la misma build (job 50, 94/1/48/64/54/1): 43 abates por hora, 6,4 pociones/min
- Nv 99 · Archdam (1668) · Crux Divinum 10 con Bloqueo 10 y Escudo Reflectante 10 · Flamberge +5 y Escudo +4 · 2.791 por uso · 5,6 abates por minuto · 336 abates por hora; atributos 98/1/48/65/54/1 (STR/AGI/VIT/INT/DEX/LUK), Paladín job 70; HP 14.799, SP 1.021; 0,0 Pociones Blancas/min con el monstruo pegando. El Cruzado de la misma build (job 50, 94/1/48/64/54/1): 223 abates por hora, 3,0 pociones/min

## Sumo Sacerdote — Apoyo de grupo con Assumptio y Meditatio

`sacerdote-suporte` · Novice_High › Acolyte_High › High_Priest

Lo que sigue al renacer de «Sacerdote — Apoyo de grupo»: los mismos buffs y curas, con Assumptio 5 al tanque (en lugar de Kyrie: el juego quita una al poner la otra) y Meditatio 10 (+20 % a Curar y +30 % a la recuperación de SP). INT 99 desde el 85 y lo que sobra a VIT.

**Atributos por fase** (STR/AGI/VIT/INT/DEX/LUK)

| Niveles | STR | AGI | VIT | INT | DEX | LUK |
|---|---|---|---|---|---|---|
| 1–20 | 1 | 1 | 12 | 45 | 1 | 1 |
| 21–40 | 1 | 1 | 25 | 61 | 11 | 1 |
| 41–55 | 1 | 1 | 40 | 69 | 25 | 1 |
| 56–70 | 1 | 1 | 53 | 83 | 30 | 1 |
| 71–85 | 1 | 1 | 67 | 99 | 30 | 1 |
| 86–99 | 1 | 1 | 93 | 99 | 40 | 1 |

**Orden de las habilidades**

Habilidades Básicas 9 → Curar 3 → Protección Divina 5 → Bendición 10 → Aumentar Agilidad 1 → Curar 10 → Aumentar Agilidad 10 → Medicar 1 → Angelus 3 → Magnificat 5 → Aumentar Recuperación de SP 4 → Recuperar Estado 1 → Impositio Manus 3 → Assumptio 5 → Resurrección 4 → Aumentar Recuperación de SP 10 → Impositio Manus 5 → Aqua Benedicta 1 → Revelación 1 → Aspersio 3 → Lex Divina 5 → Meditatio 10 → Kyrie Eleison 4 → Gloria 5 → Angelus 10 → Suffragium 3

**Por qué**

- Lo que más cambia es el SP: la trascendencia da un 25 % más de SP máximo y Meditatio 10 suma un 10 % más, un 30 % a la recuperación y un 20 % a Curar. Al 99, Curar pasa de 2.184 a 2.721 por uso, el SP máximo de 1.734 a 2.460 y lo que recupera por minuto con Magnificat de 1.323 a 1.923 (+45 %).
- Assumptio 5 (60 SP cada 100 s) reduce a la mitad el daño que recibe el tanque. Reemplaza a Kyrie Eleison: el juego quita Kyrie al poner Assumptio y al revés, así que Kyrie 4 queda solo como requisito de Gloria y la app no la pone en el bot mientras haya Assumptio.
- Los 52 puntos de más van primero a INT (99 al 85; el Sacerdote, 95) y después a VIT (93 al 99, contra 88): HP 10.935 contra 8.510.
- Contra el Sacerdote de la misma build (Curar por uso / SP que recupera por minuto con Magnificat): 1.428/987 contra 1.344/840 al 55, 1.975/1.290 contra 1.680/1.029 al 70, 2.520/1.722 contra 2.016/1.203 al 85 y 2.721/1.923 contra 2.184/1.323 al 99.
- Orden: del Acólito T, lo mismo que la base sin Teletransporte, Portal ni Pneuma (solo hay 39 puntos antes del cambio). Del Sumo Sacerdote: Magnificat, Assumptio y Resurrección primero; Meditatio (con Aqua Benedicta, Revelación, Aspersio 3 y Lex Divina 5, que pide) antes que Gloria, Angelus 10 y Suffragium.

**Cuidados**

- La app deja Kyrie fuera del bot cuando hay Assumptio: con las dos, una quitaría a la otra en cada vuelta y se iría el SP.
- Aspersio y Lex Divina están solo por ser requisitos de Meditatio.
- Sigue siendo apoyo puro: en grupo cura y da buffs; sola caza poco.
- El plan de equipo y cartas por nivel es el de la build del Sacerdote.
- Calculada con el motor de combate del juego: Curar con Bendición 10 y Meditatio; SP con Magnificat y Aumentar Recuperación de SP 10. Nivel de clase simulado con la ruta de caza: Acólito T job 40 hacia el 51; la 2ª trascendida job 30 al 55, 47 al 70, 62 al 85 y 70 hacia el 95.

**Cálculos**

- Nv 55 · Curar 10 · 1.428 por uso (el Sacerdote: 1.344) · SP 1.053 (798), recupera 987 por minuto con Magnificat (840) · HP 2.929 (2.403) · atributos 1/1/40/69/25/1 (STR/AGI/VIT/INT/DEX/LUK), Sumo Sacerdote job 30, Meditatio 0
- Nv 70 · Curar 10 · 1.975 por uso (el Sacerdote: 1.680) · SP 1.534 (1.107), recupera 1.290 por minuto con Magnificat (1.029) · HP 4.701 (3.866) · atributos 1/1/53/83/30/1 (STR/AGI/VIT/INT/DEX/LUK), Sumo Sacerdote job 47, Meditatio 6
- Nv 85 · Curar 10 · 2.520 por uso (el Sacerdote: 2.016) · SP 2.098 (1.464), recupera 1.722 por minuto con Magnificat (1.203) · HP 7.243 (5.790) · atributos 1/1/67/99/30/1 (STR/AGI/VIT/INT/DEX/LUK), Sumo Sacerdote job 62, Meditatio 10
- Nv 99 · Curar 10 · 2.721 por uso (el Sacerdote: 2.184) · SP 2.460 (1.734), recupera 1.923 por minuto con Magnificat (1.323) · HP 10.935 (8.510) · atributos 1/1/93/99/40/1 (STR/AGI/VIT/INT/DEX/LUK), Sumo Sacerdote job 70, Meditatio 10

## Francotirador — DEX/AGI con Visión Total y halcón

`cacador-dex` · Novice_High › Archer_High › Sniper

Lo que sigue al renacer de «Cazador — DEX/AGI con Ráfaga de Flechas y halcón»: el mismo arco con golpe normal, halcón automático y Ráfaga de Flechas, más Visión Total 10 (+5 a todos los atributos, +20 % de daño y +10 de crítico). Los puntos de más van a DEX y AGI al principio y a LUK después (más halcón). Mata un 31–42 % más que el Cazador al mismo nivel.

**Atributos por fase** (STR/AGI/VIT/INT/DEX/LUK)

| Niveles | STR | AGI | VIT | INT | DEX | LUK |
|---|---|---|---|---|---|---|
| 1–20 | 1 | 9 | 1 | 1 | 46 | 1 |
| 21–33 | 1 | 22 | 5 | 4 | 54 | 1 |
| 34–45 | 1 | 35 | 15 | 7 | 59 | 1 |
| 46–58 | 1 | 43 | 15 | 12 | 59 | 36 |
| 59–72 | 1 | 64 | 25 | 14 | 59 | 42 |
| 73–86 | 1 | 73 | 25 | 14 | 79 | 45 |
| 87–99 | 1 | 78 | 30 | 14 | 99 | 45 |

**Orden de las habilidades**

Habilidades Básicas 9 → Ojos de Búho 10 → Ojos de Águila 1 → Concentrar 10 → Disparo Doble 10 → Ojos de Águila 9 → Ojos de Águila 10 → Flagelo de las Fieras 1 → Adiestrar Ave 1 → Ataque Aéreo 5 → Garras de Acero 10 → Visión Total 10 → Lluvia de Flechas 10 → Flagelo de las Fieras 10 → Tiro Certero 5 → Asalto del Halcón 5 → Trampa Resbaladiza 1 → Trampa Aturdidora 1 → Trampa Luminosa 1 → Trampa Sonífera 1 → Trampa Congelante 1 → Instalar Trampa 1 → Trampa Extenuante 1 → Instalar Mina 1 → Trampa Explosiva 4

**Por qué**

- Visión Total es lo que más suma: +12 % de abates al 70, +11 % al 85 y +21 % al 99. Con INT 14 recupera 52–75 SP por minuto y Visión Total 10 con Concentrar 10 piden 97,5: no alcanza a tenerla siempre puesta, pero igual rinde más que la 4 (50 SP por minuto, casi siempre puesta): 1.337 contra 1.302 al 70, 1.548 contra 1.522 al 85 y 1.209 contra 1.164 al 99.
- Tiro Certero y Asalto del Halcón no le ganan a la Ráfaga por SP (al 99, sin Visión Total: 961 y 958 abates/hora contra 998) y Caminante del Viento resta un 2–3 % (15 SP por minuto): las dos primeras son relleno y Caminante del Viento no va.
- Los 52 puntos de más: DEX y AGI hasta el 45 (al 20, DEX 46 rinde un 16 % más que AGI 25) y desde el 46 a LUK, que llega a 45 (el Cazador, 36): el halcón sale más.
- Contra el Cazador de la misma build (mismo arco y objetivos, abates por hora): 863 contra 650 al 55 (+33 %), 1.337 contra 1.019 al 70 (+31 %), 1.548 contra 1.149 al 85 (+35 %) y 1.209 contra 848 al 99 (+42 %).
- Habilidades: del Arquero T, Ojos de Búho 10, Concentrar 10, Ráfaga de Flechas 10 y Ojos de Águila 9 (los 39 puntos de antes del cambio). Del Francotirador: Ojos de Águila 10, el halcón (Flagelo de las Fieras 1, Adiestrar Ave, Ataque Aéreo 5, Garras de Acero 10), Visión Total 10, Lluvia de Flechas 10, Flagelo de las Fieras 10, Tiro Certero 5, Asalto del Halcón 5 y trampas de relleno.

**Cuidados**

- Visión Total la mantiene el bot como apoyo propio y la vuelve a poner cuando le alcanza el SP; con poco SP rinde el golpe normal con el halcón y la Ráfaga sale con lo que sobra.
- Kavach Icarus sigue costando unas 30 Pociones Blancas por minuto al 85 (43 el Cazador).
- Visión Total llega a 10 hacia el 55 (Francotirador job 29); antes, el halcón y Garras de Acero.
- Hasta el ~51 sigue siendo Arquero T: el Arco de Caza (solo Cazador y Francotirador) espera al cambio de clase. Las trampas son relleno (el bot no las pone solo). El plan de equipo y cartas por nivel es el de la build del Cazador.
- Calculada con el motor de combate del juego: monstruo pegando y Pociones Blancas al 50 % del HP; Visión Total puesta el tiempo que el SP alcanza. Nivel de clase simulado con la ruta de caza: Arquero T job 40 hacia el 51; la 2ª trascendida job 30 al 55, 47 al 70, 62 al 85 y 70 hacia el 95.

**Cálculos**

- Nv 55 · Grand Orc (1213) · Ráfaga de Flechas 10 con Visión Total 10 · Arco de Caza con Flecha de Caza · 2.822 por uso · 6,8 abates por minuto · 406 abates por hora; atributos 1/39/15/12/59/32 (STR/AGI/VIT/INT/DEX/LUK), Francotirador job 30; HP 2.450, SP 342; 16,1 Pociones Blancas/min con el monstruo pegando. El Cazador de la misma build (job 28, 1/39/15/12/55/26): 295 abates por hora, 18,5 pociones/min
- Nv 55 · Orc Arqueiro (1189) · Ráfaga de Flechas 10 con Visión Total 10 · Arco de Caza con Flecha de Caza · 3.524 por uso · 7,6 abates por minuto · 457 abates por hora; atributos 1/39/15/12/59/32 (STR/AGI/VIT/INT/DEX/LUK), Francotirador job 30; HP 2.450, SP 342; 9,9 Pociones Blancas/min con el monstruo pegando. El Cazador de la misma build (job 28, 1/39/15/12/55/26): 355 abates por hora, 10,7 pociones/min
- Nv 70 · Grand Orc (1213) · Ráfaga de Flechas 10 con Visión Total 10 · Arco de Caza con Flecha de Caza · 2.872 por uso · 11,5 abates por minuto · 691 abates por hora; atributos 1/61/25/14/59/41 (STR/AGI/VIT/INT/DEX/LUK), Francotirador job 47; HP 4.123, SP 442; 5,2 Pociones Blancas/min con el monstruo pegando. El Cazador de la misma build (job 45, 1/59/24/14/59/34): 524 abates por hora, 8,7 pociones/min
- Nv 70 · Kaho (1072) · Ráfaga de Flechas 10 con Visión Total 10 · Arco de Caza con Flecha de Caza · 3.600 por uso · 10,8 abates por minuto · 646 abates por hora; atributos 1/61/25/14/59/41 (STR/AGI/VIT/INT/DEX/LUK), Francotirador job 47; HP 4.123, SP 442; 3,7 Pociones Blancas/min con el monstruo pegando. El Cazador de la misma build (job 45, 1/59/24/14/59/34): 495 abates por hora, 7,0 pociones/min
- Nv 85 · Kavach Icarus (1656) · Ráfaga de Flechas 10 con Visión Total 10 · Arco de Caza con Flecha de Caza · 4.290 por uso · 16,0 abates por minuto · 960 abates por hora; atributos 1/72/25/14/78/45 (STR/AGI/VIT/INT/DEX/LUK), Francotirador job 62; HP 5.931, SP 538; 30,3 Pociones Blancas/min con el monstruo pegando. El Cazador de la misma build (job 50, 1/72/25/14/77/36): 719 abates por hora, 43,0 pociones/min
- Nv 85 · Archdam (1668) · Ráfaga de Flechas 10 con Visión Total 10 · Arco de Caza con Flecha de Caza · 3.642 por uso · 9,8 abates por minuto · 588 abates por hora; atributos 1/72/25/14/78/45 (STR/AGI/VIT/INT/DEX/LUK), Francotirador job 62; HP 5.931, SP 538; 4,0 Pociones Blancas/min con el monstruo pegando. El Cazador de la misma build (job 50, 1/72/25/14/77/36): 431 abates por hora, 7,3 pociones/min
- Nv 99 · Zakudam (1979) · Ráfaga de Flechas 10 con Visión Total 10 · Arco de Caza con Flecha de Caza · 4.101 por uso · 7,2 abates por minuto · 435 abates por hora; atributos 1/78/30/14/99/45 (STR/AGI/VIT/INT/DEX/LUK), Francotirador job 70; HP 8.174, SP 629; 0,0 Pociones Blancas/min con el monstruo pegando. El Cazador de la misma build (job 50, 1/78/30/14/99/36): 304 abates por hora, 3,6 pociones/min
- Nv 99 · Archdam (1668) · golpe normal (la habilidad no le gana) · Arco de Caza con Flecha de Caza · 12,9 abates por minuto · 774 abates por hora; atributos 1/78/30/14/99/45 (STR/AGI/VIT/INT/DEX/LUK), Francotirador job 70; HP 8.174, SP 629; 0,0 Pociones Blancas/min con el monstruo pegando. El Cazador de la misma build (job 50, 1/78/30/14/99/36): 545 abates por hora, 0,0 pociones/min

## Ministril — Apoyo con instrumento (Flecha Melódica 1 y Poema de Bragi 10)

`bardo-suporte` · Novice_High › Archer_High › Clown

Lo que sigue al renacer de «Bardo — Apoyo con instrumento (Flecha Melódica 1 y canciones)»: las mismas canciones y la Flecha Melódica 1, con Poema de Bragi 10 (el Bardo llega a 4): −54 % de conjuración y −81 % de retraso tras la habilidad para el grupo. Los puntos de más van a DEX hasta el 72 y a AGI después. Mata un 10–26 % más que el Bardo al mismo nivel y tiene un 22–25 % más de HP.

**Atributos por fase** (STR/AGI/VIT/INT/DEX/LUK)

| Niveles | STR | AGI | VIT | INT | DEX | LUK |
|---|---|---|---|---|---|---|
| 1–20 | 1 | 3 | 1 | 1 | 48 | 1 |
| 21–33 | 1 | 18 | 8 | 1 | 55 | 1 |
| 34–45 | 1 | 18 | 10 | 21 | 65 | 1 |
| 46–58 | 1 | 22 | 18 | 38 | 72 | 1 |
| 59–72 | 1 | 33 | 30 | 44 | 82 | 1 |
| 73–86 | 1 | 55 | 30 | 50 | 91 | 1 |
| 87–99 | 1 | 80 | 30 | 50 | 97 | 5 |

**Orden de las habilidades**

Habilidades Básicas 9 → Ojos de Búho 10 → Ojos de Águila 1 → Concentrar 1 → Disparo Doble 10 → Concentrar 10 → Ojos de Águila 9 → Lecciones de Música 3 → Ataque Musical 1 → Lecciones de Música 10 → Calentamiento 1 → Disonancia 3 → Crepúsculo Sangriento 10 → Manzanas de Idun 10 → Asovio 10 → Poema de Bragi 10 → Ojos de Águila 10 → Lluvia de Flechas 10 → Tarot del Destino 3

**Por qué**

- Poema de Bragi 10 es lo que más cambia para el grupo: al Bardo sus 49 puntos solo le dan para la 4; con los 69 del Ministril van las cuatro canciones a 10. Con la ficha del 99 (AGI 103, VIT 32, DEX 143, INT 55 y Lecciones de Música 10): Poema de Bragi −54 % de conjuración y −81 % de retraso tras la habilidad (el Bardo con la 4: −36 % y −43 %), Crepúsculo Sangriento +25 % de velocidad de ataque (no con arco ni pistola; el Bardo, +24 %), Manzanas de Idun +33 % de HP máximo y 146 HP cada 6 s, y Asovio +25 de FLEE (el Bardo, +23).
- Volcán de Flechas no va: mientras canta, el juego solo deja usar Flecha Melódica, Calentamiento, Lanzar Flecha y Anhelo de Libertad, y en grupo canta todo el tiempo. Si la app la eligiera contra un monstruo, el Ministril se quedaría sin pegarle. Anhelo de Libertad pide un dúo en curso (con una Gitana), Control de Marionetas no deja usar otra habilidad mientras dura, Báculo de Hermode pide estar cerca de un Portal y Dicha Protectora es un dúo: ninguna sirve en este grupo.
- Los 52 puntos de más: DEX primero hasta el 72 (al 55, 1.724 abates/hora contra 1.601 con AGI primero) y AGI desde el 73 (al 85, 2.726 contra 2.640 con DEX hasta el final). Al 99, AGI 80 y DEX 97 en vez de 77 y 99: 1.388 contra 1.372, y la ficha pasa de 100 de AGI (Crepúsculo y Asovio, +1). INT 50 y VIT 30, como el Bardo.
- Contra el Bardo de la misma build (mismo instrumento, flechas y objetivos; sola, con Flecha Melódica y golpe normal; abates por hora): 1.724 contra 1.393 al 55 (+24 %), 3.031 contra 2.401 al 70 (+26 %), 2.726 contra 2.474 al 85 (+10 %) y 1.388 contra 1.237 al 99 (+12 %). HP al 99: 7.294 contra 5.879.
- Habilidades: del Arquero T, Ojos de Búho 10, Concentrar 10, Ráfaga de Flechas 10 y Ojos de Águila 9 (los 39 puntos de antes del cambio). Del Ministril: las del Bardo (Lecciones de Música 10, Flecha Melódica 1, Calentamiento, Disonancia 3, Crepúsculo Sangriento 10, Manzanas de Idun 10 y Asovio 10) con Poema de Bragi 10, Ojos de Águila 10 y de relleno Lluvia de Flechas 10 y Tarot del Destino 3.

**Cuidados**

- Flecha Melódica se queda en 1, como en el Bardo: el bot la usa al nivel aprendido y la 1 cuesta 1 SP.
- En grupo canta todo el tiempo y no da golpe normal: solo sale la Flecha Melódica, una por punto de SP. Sola no canta y pega también con el instrumento.
- Hasta el ~51 sigue siendo Arquero T, con arco y Ráfaga de Flechas: la Guitarra y el Laúd Oriental (solo Bardo y Ministril) esperan al cambio de clase, y la Flecha Melódica, a Lecciones de Música 3 (job 4).
- Sola, Kavach Icarus sigue costando unas 38 Pociones Blancas por minuto al 85 (44 el Bardo); en grupo los golpes van al tanque.
- Ojos de Águila 10 llega hacia el 80 (job 57). Lluvia de Flechas (solo sale con arco) y Tarot del Destino (el bot del juego la trae apagada) son relleno: el bot no las usa. El plan de equipo y cartas por nivel es el de la build del Bardo.
- Calculada con el motor de combate del juego: sola, monstruo pegando y Pociones Blancas al 50 % del HP; Concentrar 10 puesto y la flecha del elemento de cada monstruo. Las canciones, con las fórmulas del juego y la ficha del motor. Nivel de clase simulado con la ruta de caza: Arquero T job 40 hacia el 51; la 2ª trascendida job 30 al 55, 47 al 70, 62 al 85 y 70 hacia el 95.

**Cálculos**

- Nv 55 · Grand Orc (1213) · Flecha Melódica 1 · Guitarra +5 con Flecha de cristal · 973 por uso · 13,9 abates por minuto · 836 abates por hora; atributos 1/21/18/37/68/1 (STR/AGI/VIT/INT/DEX/LUK), Ministril job 30; HP 2.024, SP 594; 18,2 Pociones Blancas/min con el monstruo pegando. El Bardo de la misma build (job 28, 1/19/18/37/62/1): 692 abates por hora, 18,4 pociones/min
- Nv 55 · Orc Arqueiro (1189) · Flecha Melódica 1 · Guitarra +5 con Flecha de fuego · 1.051 por uso · 14,8 abates por minuto · 888 abates por hora; atributos 1/21/18/37/68/1 (STR/AGI/VIT/INT/DEX/LUK), Ministril job 30; HP 2.024, SP 594; 9,8 Pociones Blancas/min con el monstruo pegando. El Bardo de la misma build (job 28, 1/19/18/37/62/1): 701 abates por hora, 9,9 pociones/min
- Nv 70 · Grand Orc (1213) · Flecha Melódica 1 · Laúd Oriental +4 con Flecha de cristal · 1.239 por uso · 22,5 abates por minuto · 1.351 abates por hora; atributos 1/32/29/43/80/1 (STR/AGI/VIT/INT/DEX/LUK), Ministril job 47; HP 3.749, SP 861; 7,0 Pociones Blancas/min con el monstruo pegando. El Bardo de la misma build (job 45, 1/32/30/43/74/1): 1.182 abates por hora, 8,6 pociones/min
- Nv 70 · Kaho (1072) · Flecha Melódica 1 · Laúd Oriental +4 con Flecha de cristal · 1.713 por uso · 28,0 abates por minuto · 1.680 abates por hora; atributos 1/32/29/43/80/1 (STR/AGI/VIT/INT/DEX/LUK), Ministril job 47; HP 3.749, SP 861; 5,1 Pociones Blancas/min con el monstruo pegando. El Bardo de la misma build (job 45, 1/32/30/43/74/1): 1.218 abates por hora, 6,9 pociones/min
- Nv 85 · Kavach Icarus (1656) · Flecha Melódica 1 · Laúd Oriental +4 con Flecha de piedra · 1.779 por uso · 33,9 abates por minuto · 2.035 abates por hora; atributos 1/54/30/50/90/1 (STR/AGI/VIT/INT/DEX/LUK), Ministril job 62; HP 5.469, SP 1.091; 38,2 Pociones Blancas/min con el monstruo pegando. El Bardo de la misma build (job 50, 1/46/30/50/90/1): 1.882 abates por hora, 44,4 pociones/min
- Nv 85 · Archdam (1668) · Flecha Melódica 1 · Laúd Oriental +4 con Flecha de fuego · 873 por uso · 11,5 abates por minuto · 691 abates por hora; atributos 1/54/30/50/90/1 (STR/AGI/VIT/INT/DEX/LUK), Ministril job 62; HP 5.469, SP 1.091; 6,6 Pociones Blancas/min con el monstruo pegando. El Bardo de la misma build (job 50, 1/46/30/50/90/1): 591 abates por hora, 8,6 pociones/min
- Nv 99 · Zakudam (1979) · Flecha Melódica 1 · Laúd Oriental +4 con Flecha de fuego · 849 por uso · 7,9 abates por minuto · 477 abates por hora; atributos 1/80/30/50/97/5 (STR/AGI/VIT/INT/DEX/LUK), Ministril job 70; HP 7.294, SP 1.275; 0,0 Pociones Blancas/min con el monstruo pegando. El Bardo de la misma build (job 50, 1/72/30/50/99/4): 426 abates por hora, 0,3 pociones/min
- Nv 99 · Archdam (1668) · Flecha Melódica 1 · Laúd Oriental +4 con Flecha de fuego · 946 por uso · 15,2 abates por minuto · 911 abates por hora; atributos 1/80/30/50/97/5 (STR/AGI/VIT/INT/DEX/LUK), Ministril job 70; HP 7.294, SP 1.275; 0,0 Pociones Blancas/min con el monstruo pegando. El Bardo de la misma build (job 50, 1/72/30/50/99/4): 811 abates por hora, 0,0 pociones/min
- Nv 99 · canciones para el grupo · ficha AGI 103, VIT 32, DEX 143, INT 55 (el Bardo: 88, 33, 140, 55) · Crepúsculo Sangriento 10: +25 % de velocidad de ataque (+24 %) · Manzanas de Idun 10: +33 % de HP y 146 HP cada 6 s (+33 % y 146) · Asovio 10: +25 de FLEE (+23) · Poema de Bragi 10: −54 % de conjuración y −81 % de retraso (la 4 del Bardo: −36 % y −43 %)

## Gitana — Híbrida (látigo, Flecha Honda 1 y danzas)

`odalisca-suporte` · Novice_High › Archer_High › Gypsy

Lo que sigue al renacer de «Bailarina — Híbrida (látigo, Flecha Honda 1 y danzas)»: las mismas danzas a 10 (Servicio para Ti, Beso de Diosa y Ballet en Foco) y la misma Flecha Honda 1. Para el grupo no hay danza nueva: la Bailarina ya tiene las tres a 10. Lo que gana es lo suyo: mata un 13–38 % más que la Bailarina al mismo nivel y tiene un 23–25 % más de HP. Los puntos de más van a DEX hasta el 58 y a AGI después.

**Atributos por fase** (STR/AGI/VIT/INT/DEX/LUK)

| Niveles | STR | AGI | VIT | INT | DEX | LUK |
|---|---|---|---|---|---|---|
| 1–20 | 1 | 3 | 1 | 1 | 48 | 1 |
| 21–33 | 1 | 18 | 8 | 1 | 55 | 1 |
| 34–45 | 1 | 18 | 10 | 21 | 65 | 1 |
| 46–58 | 1 | 22 | 18 | 38 | 72 | 1 |
| 59–72 | 1 | 43 | 30 | 44 | 76 | 1 |
| 73–86 | 1 | 61 | 30 | 50 | 87 | 2 |
| 87–99 | 1 | 76 | 30 | 50 | 99 | 11 |

**Orden de las habilidades**

Habilidad Básica 9 → Ojo de Búho 10 → Ojo de Buitre 1 → Mejorar Concentración 1 → Disparo Doble 10 → Mejorar Concentración 10 → Ojo de Buitre 9 → Lecciones de Baile 3 → Flecha Honda 1 → Lecciones de Baile 10 → Sutileza 1 → Baile Feo 3 → Servicio para Ti 10 → Beso de Diosa 10 → Ballet en Foco 10 → Nomeolvides 4 → Ojo de Buitre 10 → Nomeolvides 10 → Lluvia de Flechas 10 → Tarot del Destino 3

**Por qué**

- Las danzas no suben: a la Bailarina sus 49 puntos ya le alcanzan para Servicio para Ti, Beso de Diosa y Ballet en Foco a 10, y de las habilidades nuevas de la Gitana ninguna sirve en este grupo. Lo que cambia es la ficha. Al 99 (AGI 100, DEX 147, INT 55, LUK 13 y Lecciones de Baile 10) da lo mismo que la Bailarina con Servicio para Ti (+35 % de SP máximo y −60 % de SP por habilidad) y lo mismo con Beso de Diosa (+26 de crítico), y con Ballet en Foco, +45 de precisión contra +44: su clase le da más DEX.
- Volcán Flecha no va: mientras baila, el juego solo le deja usar Flecha Honda, Sutileza y Anhelo de Libertad, y en grupo baila todo el tiempo. Si la app la eligiera contra un monstruo, la Gitana se quedaría sin pegarle. Anhelo de Libertad pide un dúo en curso (con un Bardo o un Ministril), Control de Marionetas no deja usar otra habilidad mientras dura, Báculo de Hermode pide estar cerca de un Portal y Dicha Protectora es un dúo: ninguna sirve en este grupo.
- Los 52 puntos de más: DEX primero hasta el 58 (al 55, 1.671 abates/hora contra 1.623 con AGI primero) y AGI desde el 59 (al 70, 3.077 contra 3.037 con DEX hasta el 72 como el Ministril, y menos Pociones Blancas: 10,8 contra 12,4 por minuto). Al 99, LUK 11 (la Bailarina, 4): su clase le da +2 de LUK y la de la Bailarina +8, y con 10 o más en la ficha Beso de Diosa da +26 de crítico, como el de la Bailarina; con LUK 7 y AGI 77 daría +25, por 1.287 abates/hora contra 1.285. INT 50 y VIT 30, como la Bailarina.
- Contra la Bailarina de la misma build (mismo látigo, flechas y objetivos; sola, con Flecha Honda y golpe normal; abates por hora): 1.671 contra 1.331 al 55 (+26 %), 3.077 contra 2.235 al 70 (+38 %), 2.796 contra 2.464 al 85 (+13 %) y 1.285 contra 1.066 al 99 (+21 %). HP al 99: 7.294 contra 5.879.
- Habilidades: del Arquero T, Ojo de Búho 10, Mejorar Concentración 10, Disparo Doble 10 y Ojo de Buitre 9 (los 39 puntos de antes del cambio). De la Gitana: las de la Bailarina (Lecciones de Baile 10, Flecha Honda 1, Sutileza, Baile Feo 3, Servicio para Ti 10, Beso de Diosa 10, Ballet en Foco 10 y Nomeolvides 4) con Ojo de Buitre 10, Nomeolvides 10 y de relleno Lluvia de Flechas 10 y Tarot del Destino 3.

**Cuidados**

- Flecha Honda se queda en 1, como en la Bailarina: el bot la usa al nivel aprendido y la 1 cuesta 1 SP.
- En grupo baila todo el tiempo y no da golpe normal: solo sale la Flecha Honda, una por punto de SP. Sola no baila y pega también con el látigo.
- Hasta el ~51 sigue siendo Arquero T, con arco y Disparo Doble: los látigos (solo Bailarina y Gitana) esperan al cambio de clase, y la Flecha Honda, al job 5 (pide Lecciones de Baile 3).
- Sola, Kavach Icarus sigue costando unas 31 Pociones Blancas por minuto al 85 (40 la Bailarina); en grupo los golpes van al tanque.
- Ojo de Buitre 10 llega hacia el 74 (job 51). Nomeolvides (de control: la app no la programa), Lluvia de Flechas (solo sale con arco) y Tarot del Destino (el bot del juego la trae apagada) son relleno: el bot no las usa. El plan de equipo y cartas por nivel es el de la build de la Bailarina.
- Calculada con el motor de combate del juego: sola, monstruo pegando y Pociones Blancas al 50 % del HP; Mejorar Concentración 10 puesto y la flecha del elemento de cada monstruo. Las danzas, con las fórmulas del juego y la ficha del motor. Nivel de clase simulado con la ruta de caza: Arquero T job 40 hacia el 51; la 2ª trascendida job 30 al 55, 47 al 70, 62 al 85 y 70 hacia el 95.

**Cálculos**

- Nv 55 · Grand Orc (1213) · Flecha Honda 1 · Látigo de Rante +5 con Flecha de cristal · 890 por uso · 13,1 abates por minuto · 784 abates por hora; atributos 1/21/18/37/68/1 (STR/AGI/VIT/INT/DEX/LUK), Gitana job 30; HP 2.024, SP 590; 18,2 Pociones Blancas/min con el monstruo pegando. La Bailarina de la misma build (job 28, 1/19/18/37/62/1): 631 abates por hora, 18,4 pociones/min
- Nv 55 · Orc Arqueiro (1189) · Flecha Honda 1 · Látigo de Rante +5 con Flecha de fuego · 1.074 por uso · 14,8 abates por minuto · 887 abates por hora; atributos 1/21/18/37/68/1 (STR/AGI/VIT/INT/DEX/LUK), Gitana job 30; HP 2.024, SP 590; 9,8 Pociones Blancas/min con el monstruo pegando. La Bailarina de la misma build (job 28, 1/19/18/37/62/1): 700 abates por hora, 9,9 pociones/min
- Nv 70 · Grand Orc (1213) · Flecha Honda 1 · Látigo de la Reina +4 con Flecha de cristal · 1.132 por uso · 22,8 abates por minuto · 1.368 abates por hora; atributos 1/42/30/43/74/1 (STR/AGI/VIT/INT/DEX/LUK), Gitana job 47; HP 3.778, SP 855; 6,0 Pociones Blancas/min con el monstruo pegando. La Bailarina de la misma build (job 45, 1/32/30/43/74/1): 1.010 abates por hora, 8,6 pociones/min
- Nv 70 · Kaho (1072) · Flecha Honda 1 · Látigo de la Reina +4 con Flecha de cristal · 1.742 por uso · 28,5 abates por minuto · 1.709 abates por hora; atributos 1/42/30/43/74/1 (STR/AGI/VIT/INT/DEX/LUK), Gitana job 47; HP 3.778, SP 855; 4,8 Pociones Blancas/min con el monstruo pegando. La Bailarina de la misma build (job 45, 1/32/30/43/74/1): 1.225 abates por hora, 6,9 pociones/min
- Nv 85 · Kavach Icarus (1656) · Flecha Honda 1 · Látigo de la Reina +4 con Flecha de piedra · 1.816 por uso · 35,5 abates por minuto · 2.129 abates por hora; atributos 1/60/30/49/86/2 (STR/AGI/VIT/INT/DEX/LUK), Gitana job 62; HP 5.469, SP 1.091; 31,0 Pociones Blancas/min con el monstruo pegando. La Bailarina de la misma build (job 50, 1/52/30/50/86/1): 1.905 abates por hora, 39,8 pociones/min
- Nv 85 · Archdam (1668) · Flecha Honda 1 · Látigo de la Reina +4 con Flecha de fuego · 816 por uso · 11,1 abates por minuto · 667 abates por hora; atributos 1/60/30/49/86/2 (STR/AGI/VIT/INT/DEX/LUK), Gitana job 62; HP 5.469, SP 1.091; 4,2 Pociones Blancas/min con el monstruo pegando. La Bailarina de la misma build (job 50, 1/52/30/50/86/1): 559 abates por hora, 4,9 pociones/min
- Nv 99 · Zakudam (1979) · Flecha Honda 1 · Látigo de la Reina +4 con Flecha de fuego · 816 por uso · 7,6 abates por minuto · 454 abates por hora; atributos 1/76/30/50/99/11 (STR/AGI/VIT/INT/DEX/LUK), Gitana job 70; HP 7.294, SP 1.275; 0,0 Pociones Blancas/min con el monstruo pegando. La Bailarina de la misma build (job 50, 1/72/30/50/99/4): 372 abates por hora, 0,3 pociones/min
- Nv 99 · Archdam (1668) · Flecha Honda 1 · Látigo de la Reina +4 con Flecha de fuego · 908 por uso · 13,9 abates por minuto · 831 abates por hora; atributos 1/76/30/50/99/11 (STR/AGI/VIT/INT/DEX/LUK), Gitana job 70; HP 7.294, SP 1.275; 0,0 Pociones Blancas/min con el monstruo pegando. La Bailarina de la misma build (job 50, 1/72/30/50/99/4): 695 abates por hora, 0,0 pociones/min
- Nv 99 · danzas para el grupo · ficha AGI 100, DEX 147, INT 55, LUK 13 (la Bailarina: 88, 135, 55, 12) · Servicio para Ti 10: +35 % de SP y −60 % de SP por habilidad (+35 % y −60 %) · Beso de Diosa 10: +26 de crítico (+26) · Ballet en Foco 10: +45 de precisión (+44)

## Ministril — Percepción Mental (Poema de Bragi 10 y Ataque Musical 1)

`bardo-njord` · Novice_High › Archer_High › Clown

Lo que sigue al renacer de «Bardo — Percepción Mental (Poema de Bragi 10 y Ataque Musical 1)»: el mismo dúo con la Gitana o la Bailarina (Percepción Mental 5: +50 % de EXP para el grupo), las mismas canciones y el Ataque Musical 1. Con los 20 puntos de habilidad de más, Asesino del Desierto 10 y Tablatura Perfecta 10 para el grupo. Los puntos de atributo de más van a DEX hasta el 72 y a AGI después. Mata un 2–22 % más que el Bardo al mismo nivel y tiene un 22–25 % más de HP.

**Atributos por fase** (STR/AGI/VIT/INT/DEX/LUK)

| Niveles | STR | AGI | VIT | INT | DEX | LUK |
|---|---|---|---|---|---|---|
| 1–20 | 1 | 3 | 1 | 1 | 48 | 1 |
| 21–33 | 1 | 18 | 8 | 1 | 55 | 1 |
| 34–45 | 1 | 18 | 10 | 21 | 65 | 1 |
| 46–58 | 1 | 22 | 18 | 38 | 72 | 1 |
| 59–72 | 1 | 33 | 30 | 44 | 82 | 1 |
| 73–86 | 1 | 49 | 30 | 50 | 95 | 1 |
| 87–99 | 1 | 65 | 31 | 65 | 99 | 2 |

**Orden de las habilidades**

Habilidad Básica 9 → Ojo de Búho 10 → Ojo de Buitre 1 → Mejorar Concentración 1 → Disparo Doble 10 → Mejorar Concentración 10 → Ojo de Buitre 9 → Lecciones de Música 3 → Ataque Musical 1 → Sutileza 1 → Disonancia 3 → Poema de Bragi 10 → Ritmo Acústico 3 → Percepción Mental 5 → Lecciones de Música 10 → Manzanas de Idun 10 → Asesino del Desierto 10 → Una más 1 → Tablatura Perfecta 10 → Ojo de Buitre 10 → Lluvia de Flechas 4

**Por qué**

- El dúo no cambia: Percepción Mental ya estaba en 5 (el máximo) y lo sigue tocando él, con la Gitana de odalisca-njord o con una Bailarina que lo sepa: +50 % de EXP base y de clase de los monstruos de su área para todo el grupo, no los jefes.
- Los 69 puntos del Ministril (el Bardo tiene 49) completan las canciones: Asesino del Desierto 10, +23 % de velocidad de ataque con la ficha del 99 (el Bardo, con el 5, +18 %), y Tablatura Perfecta 10, +22 de FLEE. Poema de Bragi 10 (−52 % de conjuración y −84 % de retraso tras la habilidad) y Manzanas de Idun 10 (+33 % de HP y 146 HP cada 6 s) quedan igual.
- Volcán Flecha no va: mientras canta, el juego solo deja usar Ataque Musical, Sutileza, Flecha Honda y Anhelo de Libertad, y en grupo canta todo el tiempo. Anhelo de Libertad deja moverse y atacar durante el dúo pero triplica el SP de las actuaciones, y Dicha Protectora es otro dúo: el bot toca uno a la vez, y aquí es Percepción Mental.
- Los 52 puntos de atributo de más: DEX primero hasta el 72 y AGI desde el 73, como el Ministril de apoyo; INT 65 al final, como Full Bragi (suma al retraso que quita Poema de Bragi).
- Contra el Bardo de la misma build (solo, con Ataque Musical 1, el mismo instrumento y la flecha del elemento; abates por hora): 888 contra 727 al 55 contra el Grand Orc (+22 %), 1.539 contra 1.513 al 70 (+2 %), 2.195 contra 2.046 al 85 contra Kavach Icarus (+7 %) y 469 contra 398 al 99 contra Zakudam (+18 %). HP al 99: 7.349 contra 5.879.
- Habilidades: del Arquero T, Ojo de Búho 10, Mejorar Concentración 10, Disparo Doble 10 y Ojo de Buitre 9 (los 39 puntos de antes del cambio). Del Ministril: las del Bardo (Lecciones de Música 10, Ataque Musical 1, Sutileza 1, Disonancia 3, Poema de Bragi 10, Ritmo Acústico 3, Percepción Mental 5, Manzanas de Idun 10, Asesino del Desierto 5 y Una más 1) con Asesino del Desierto 10, Tablatura Perfecta 10, Ojo de Buitre 10 y de relleno Lluvia de Flechas 4.

**Cuidados**

- El dúo solo suena con la pareja en el grupo y a su lado: la Gitana de odalisca-njord o una Bailarina con Percepción Mental. La app lo pone en la rotación de su bot cuando el servidor dice que el bot lo usa.
- Ataque Musical se queda en 1, como en el Bardo: el bot la usa al nivel aprendido y la 1 cuesta 1 SP.
- Hasta el ~51 sigue siendo Arquero T, con arco y Disparo Doble: la Guitarra y el Laúd Oriental esperan al cambio de clase, y el Ataque Musical, a Lecciones de Música 3 (job 4). El dúo vuelve en el nivel de clase 23 al 27, como en el Bardo.
- Tocar gasta SP y no deja que el SP vuelva solo: lleva pociones de SP.
- Lluvia de Flechas (solo sale con arco) es relleno: el bot no la usa. El plan de equipo y cartas por nivel es el de la build del Bardo.
- Calculada con el motor de combate del juego, no medida en el juego: solo, con Mejorar Concentración 10 y la flecha del elemento de cada monstruo; las pociones, con el monstruo pegando y Pociones Blancas al 50 % del HP. Nivel de clase simulado con la ruta de caza: la 2ª trascendida job 30 al 55, 47 al 70, 62 al 85 y 70 al 99; el Bardo, 28, 45 y 50.

**Cálculos**

- Nv 55 · Grand Orc (1213) · Ataque Musical 1 · Guitarra +5 con Flecha de cristal · 844 por uso · 17 abates por minuto · 888 abates por hora; atributos 1/21/18/37/68/1 (STR/AGI/VIT/INT/DEX/LUK), Ministril job 30; HP 2.024, SP 594; 18,2 Pociones Blancas/min con el monstruo pegando. El Bardo de la misma build (job 28, 1/19/18/37/62/1): 727 abates por hora, 18,4 pociones/min
- Nv 70 · Grand Orc (1213) · Ataque Musical 1 · Laúd oriental +4 con Flecha de cristal · 1.225 por uso · 25 abates por minuto · 1.539 abates por hora; atributos 1/32/29/43/80/1 (STR/AGI/VIT/INT/DEX/LUK), Ministril job 47; HP 3.749, SP 875; 12,3 Pociones Blancas/min con el monstruo pegando. El Bardo de la misma build (job 45, 1/32/30/43/74/1): 1.513 abates por hora, 12,1 pociones/min
- Nv 85 · Kavach Icarus (1656) · Ataque Musical 1 · Laúd oriental +4 con Flecha de piedra · 1.779 por uso · 36 abates por minuto · 2.195 abates por hora; atributos 1/49/30/50/93/1 (STR/AGI/VIT/INT/DEX/LUK), Ministril job 62; HP 5.469, SP 1.107; 53,1 Pociones Blancas/min con el monstruo pegando. El Bardo de la misma build (job 50, 1/40/30/50/93/1): 2.046 abates por hora, 61,1 pociones/min
- Nv 99 · Zakudam (1979) · Ataque Musical 1 · Laúd oriental +4 con Flecha de Caza · 847 por uso · 7 abates por minuto · 469 abates por hora; atributos 1/65/31/65/99/2 (STR/AGI/VIT/INT/DEX/LUK), Ministril job 70; HP 7.349, SP 1.417; 7,3 Pociones Blancas/min con el monstruo pegando. El Bardo de la misma build (job 50, 1/59/30/65/99/1): 398 abates por hora, 13,8 pociones/min
- Nv 99 · canciones y dúo para el grupo · ficha AGI 77, VIT 33, DEX 124, INT 70 (el Bardo: 66, 33, 119, 70) · Percepción Mental 5: +50 % de EXP base y de clase (con la pareja) · Poema de Bragi 10: −52 % de conjuración y −84 % de retraso (−51 % y −84 %) · Asesino del Desierto 10: +23 % de velocidad de ataque (el 5 del Bardo: +18 %) · Manzanas de Idun 10: +33 % de HP y 146 HP cada 6 s (igual) · Tablatura Perfecta 10: +22 de FLEE (el Bardo no la tiene)

## Gitana — Percepción Mental (Servicio para Ti 10 y Flecha Honda 1)

`odalisca-njord` · Novice_High › Archer_High › Gypsy

Lo que sigue al renacer de «Bailarina — Percepción Mental (Servicio para Ti 10 y Flecha Honda 1)»: la misma pareja del dúo (le basta Percepción Mental 1: lo toca el Ministril o el Bardo con su nivel), las mismas danzas y la Flecha Honda 1. Con los 20 puntos de habilidad de más, Ballet en Foco 10 y relleno. Los puntos de atributo de más van a DEX hasta el 58 y a AGI después. Mata un 10–29 % más que la Bailarina al mismo nivel y tiene un 23–25 % más de HP.

**Atributos por fase** (STR/AGI/VIT/INT/DEX/LUK)

| Niveles | STR | AGI | VIT | INT | DEX | LUK |
|---|---|---|---|---|---|---|
| 1–20 | 1 | 3 | 1 | 1 | 48 | 1 |
| 21–33 | 1 | 18 | 8 | 1 | 55 | 1 |
| 34–45 | 1 | 18 | 10 | 21 | 65 | 1 |
| 46–58 | 1 | 22 | 18 | 38 | 72 | 1 |
| 59–72 | 1 | 43 | 30 | 44 | 76 | 1 |
| 73–86 | 1 | 61 | 30 | 50 | 87 | 2 |
| 87–99 | 1 | 64 | 30 | 65 | 99 | 8 |

**Orden de las habilidades**

Habilidad Básica 9 → Ojo de Búho 10 → Ojo de Buitre 1 → Mejorar Concentración 1 → Disparo Doble 10 → Mejorar Concentración 10 → Ojo de Buitre 9 → Lecciones de Baile 3 → Flecha Honda 1 → Sutileza 1 → Baile Feo 3 → Beso de Diosa 10 → Ritmo Acústico 3 → Percepción Mental 1 → Servicio para Ti 10 → Lecciones de Baile 10 → Ballet en Foco 10 → Una más 1 → Ojo de Buitre 10 → Nomeolvides 10 → Lluvia de Flechas 8

**Por qué**

- El dúo no cambia: lo toca el Ministril (o el Bardo) de bardo-njord con su nivel y ella le sirve de pareja con Percepción Mental 1: +50 % de EXP base y de clase de los monstruos de su área para todo el grupo, no los jefes.
- Las danzas: Ballet en Foco sube a 10, +43 de precisión con la ficha del 99 (la Bailarina, con el 9, +40); Servicio para Ti 10 (+37 % de SP máximo y −62 % de SP por habilidad) y Beso de Diosa 10 (+26 de crítico) quedan igual. Ninguna habilidad nueva de la Gitana sirve en este grupo: Nomeolvides (de control: la app no la programa) y Lluvia de Flechas (solo con arco) son relleno.
- Volcán Flecha no va: mientras baila, el juego solo le deja usar Flecha Honda, Sutileza y Anhelo de Libertad, y en grupo baila todo el tiempo. Anhelo de Libertad deja moverse y atacar durante el dúo pero triplica el SP de las actuaciones.
- Los 52 puntos de atributo de más: DEX primero hasta el 58 y AGI desde el 59, como la Gitana de apoyo; al 99, INT 65 como Full SP y LUK 8: con la LUK que le da su clase llega a 10 en la ficha y Beso de Diosa suma uno más de crítico.
- Contra la Bailarina de la misma build (sola, con Flecha Honda 1, el mismo látigo y la flecha del elemento; abates por hora): 792 contra 613 al 55 contra el Grand Orc (+29 %), 1.615 contra 1.259 al 70 (+28 %), 2.338 contra 2.128 al 85 contra Kavach Icarus (+10 %) y 453 contra 378 al 99 contra Zakudam (+20 %). HP al 99: 7.294 contra 5.879.
- Habilidades: del Arquero T, Ojo de Búho 10, Mejorar Concentración 10, Disparo Doble 10 y Ojo de Buitre 9 (los 39 puntos de antes del cambio). De la Gitana: las de la Bailarina (Lecciones de Baile 10, Flecha Honda 1, Sutileza 1, Baile Feo 3, Beso de Diosa 10, Ritmo Acústico 3, Percepción Mental 1, Servicio para Ti 10, Ballet en Foco 9 y Una más 1) con Ballet en Foco 10, Ojo de Buitre 10 y de relleno Nomeolvides 10 y Lluvia de Flechas 8.

**Cuidados**

- Solo hace de pareja: el dúo lo empieza el Ministril o el Bardo de bardo-njord, en el grupo y a su lado. La app no le pone el dúo en el bot.
- Flecha Honda se queda en 1, como en la Bailarina: el bot la usa al nivel aprendido y la 1 cuesta 1 SP.
- Hasta el ~51 sigue siendo Arquero T, con arco y Disparo Doble: los látigos esperan al cambio de clase, y la Flecha Honda, al job 5 (pide Lecciones de Baile 3). Percepción Mental vuelve en el nivel de clase 23, como en la Bailarina.
- Bailar gasta SP y no deja que el SP vuelva solo: lleva pociones de SP.
- El plan de equipo y cartas por nivel es el de la build de la Bailarina.
- Calculada con el motor de combate del juego, no medida en el juego: sola, con Mejorar Concentración 10 y la flecha del elemento de cada monstruo; las pociones, con el monstruo pegando y Pociones Blancas al 50 % del HP. Nivel de clase simulado con la ruta de caza: la 2ª trascendida job 30 al 55, 47 al 70, 62 al 85 y 70 al 99; la Bailarina, 28, 45 y 50.

**Cálculos**

- Nv 55 · Grand Orc (1213) · Flecha Honda 1 · Látigo de Rante +5 con Flecha de cristal · 778 por uso · 14 abates por minuto · 792 abates por hora; atributos 1/21/18/37/68/1 (STR/AGI/VIT/INT/DEX/LUK), Gitana job 30; HP 2.024, SP 590; 18,2 Pociones Blancas/min con el monstruo pegando. La Bailarina de la misma build (job 28, 1/19/18/37/62/1): 613 abates por hora, 18,4 pociones/min
- Nv 70 · Grand Orc (1213) · Flecha Honda 1 · Látigo de la Reina +4 con Flecha de cristal · 1.118 por uso · 27 abates por minuto · 1.615 abates por hora; atributos 1/42/30/43/74/1 (STR/AGI/VIT/INT/DEX/LUK), Gitana job 47; HP 3.778, SP 869; 7,9 Pociones Blancas/min con el monstruo pegando. La Bailarina de la misma build (job 45, 1/32/30/43/74/1): 1.259 abates por hora, 12,1 pociones/min
- Nv 85 · Kavach Icarus (1656) · Flecha Honda 1 · Látigo de la Reina +4 con Flecha de piedra · 1.710 por uso · 39 abates por minuto · 2.338 abates por hora; atributos 1/60/30/49/86/2 (STR/AGI/VIT/INT/DEX/LUK), Gitana job 62; HP 5.469, SP 1.107; 43,4 Pociones Blancas/min con el monstruo pegando. La Bailarina de la misma build (job 50, 1/52/30/50/86/1): 2.128 abates por hora, 52,3 pociones/min
- Nv 99 · Zakudam (1979) · Flecha Honda 1 · Látigo de la Reina +4 con Flecha de Caza · 808 por uso · 7 abates por minuto · 453 abates por hora; atributos 1/64/30/65/99/8 (STR/AGI/VIT/INT/DEX/LUK), Gitana job 70; HP 7.294, SP 1.417; 7,7 Pociones Blancas/min con el monstruo pegando. La Bailarina de la misma build (job 50, 1/59/30/65/99/1): 378 abates por hora, 13,6 pociones/min
- Nv 99 · danzas y dúo para el grupo · ficha AGI 78, DEX 126, INT 70, LUK 10 (la Bailarina: 66, 115, 70, 9) · Percepción Mental 1, de pareja (el dúo sale con el nivel del Ministril o el Bardo) · Servicio para Ti 10: +37 % de SP y −62 % de SP por habilidad (igual) · Beso de Diosa 10: +26 de crítico (+25) · Ballet en Foco 10: +43 de precisión (el 9 de la Bailarina: +40)

## Ministril — Tambor Ensordecedor (Poema de Bragi 10 y Ataque Musical 1)

`bardo-tambor` · Novice_High › Archer_High › Clown

Lo que sigue al renacer de «Bardo — Tambor Ensordecedor (Poema de Bragi 10 y Ataque Musical 1)»: el mismo dúo con la Gitana o la Bailarina (Tambor Ensordecedor 5: ATQ de arma +150 y DEF +12 para el grupo), las mismas canciones y el Ataque Musical 1. Con los 20 puntos de habilidad de más, Asesino del Desierto 10 y Tablatura Perfecta 10 para el grupo. Los puntos de atributo de más van a DEX hasta el 72 y a AGI después. Mata un 2–18 % más que el Bardo al mismo nivel y tiene un 22–25 % más de HP.

**Atributos por fase** (STR/AGI/VIT/INT/DEX/LUK)

| Niveles | STR | AGI | VIT | INT | DEX | LUK |
|---|---|---|---|---|---|---|
| 1–20 | 1 | 3 | 1 | 1 | 48 | 1 |
| 21–33 | 1 | 18 | 8 | 1 | 55 | 1 |
| 34–45 | 1 | 18 | 10 | 21 | 65 | 1 |
| 46–58 | 1 | 22 | 18 | 38 | 72 | 1 |
| 59–72 | 1 | 33 | 30 | 44 | 82 | 1 |
| 73–86 | 1 | 49 | 30 | 50 | 95 | 1 |
| 87–99 | 1 | 65 | 31 | 65 | 99 | 2 |

**Orden de las habilidades**

Habilidad Básica 9 → Ojo de Búho 10 → Ojo de Buitre 1 → Mejorar Concentración 1 → Disparo Doble 10 → Mejorar Concentración 10 → Ojo de Buitre 9 → Lecciones de Música 3 → Ataque Musical 1 → Sutileza 1 → Disonancia 3 → Manzanas de Idun 10 → Tambor Ensordecedor 5 → Poema de Bragi 10 → Lecciones de Música 10 → Asesino del Desierto 8 → Una más 1 → Asesino del Desierto 10 → Tablatura Perfecta 10 → Ojo de Buitre 10 → Lluvia de Flechas 7

**Por qué**

- El dúo no cambia: Tambor Ensordecedor ya estaba en 5 (el máximo) y lo sigue tocando él, con la Gitana de odalisca-tambor o con una Bailarina que lo sepa: ATQ de arma +150 y DEF +12 a los del grupo en su área, menos a él.
- Los 69 puntos del Ministril (el Bardo tiene 49) completan las canciones: Asesino del Desierto 10, +23 % de velocidad de ataque con la ficha del 99 (el Bardo, con el 8, +21 %), y Tablatura Perfecta 10, +22 de FLEE. Poema de Bragi 10 (−52 % de conjuración y −84 % de retraso tras la habilidad) y Manzanas de Idun 10 (+33 % de HP y 146 HP cada 6 s) quedan igual.
- Volcán Flecha no va: mientras canta, el juego solo deja usar Ataque Musical, Sutileza, Flecha Honda y Anhelo de Libertad, y en grupo canta todo el tiempo. Anhelo de Libertad deja moverse y atacar durante el dúo pero triplica el SP de las actuaciones, y Dicha Protectora es otro dúo: el bot toca uno a la vez, y aquí es Tambor Ensordecedor.
- Los 52 puntos de atributo de más: DEX primero hasta el 72 y AGI desde el 73, como el Ministril de apoyo; INT 65 al final, como Full Bragi (suma al retraso que quita Poema de Bragi).
- Contra el Bardo de la misma build (solo, con Ataque Musical 1, el mismo instrumento y la flecha del elemento; abates por hora): 841 contra 717 al 55 contra el Grand Orc (+17 %), 1.538 contra 1.513 al 70 (+2 %), 2.195 contra 2.045 al 85 contra Kavach Icarus (+7 %) y 469 contra 398 al 99 contra Zakudam (+18 %). HP al 99: 7.349 contra 5.879.
- Habilidades: del Arquero T, Ojo de Búho 10, Mejorar Concentración 10, Disparo Doble 10 y Ojo de Buitre 9 (los 39 puntos de antes del cambio). Del Ministril: las del Bardo (Lecciones de Música 10, Ataque Musical 1, Sutileza 1, Disonancia 3, Manzanas de Idun 10, Tambor Ensordecedor 5, Poema de Bragi 10, Asesino del Desierto 8 y Una más 1) con Asesino del Desierto 10, Tablatura Perfecta 10, Ojo de Buitre 10 y de relleno Lluvia de Flechas 7.

**Cuidados**

- El dúo solo suena con la pareja en el grupo y a su lado: la Gitana de odalisca-tambor o una Bailarina con Tambor Ensordecedor. La app lo pone en la rotación de su bot cuando el servidor dice que el bot lo usa.
- Ataque Musical se queda en 1, como en el Bardo: el bot la usa al nivel aprendido y la 1 cuesta 1 SP.
- Hasta el ~51 sigue siendo Arquero T, con arco y Disparo Doble: la Guitarra y el Laúd Oriental esperan al cambio de clase, y el Ataque Musical, a Lecciones de Música 3 (job 4). El dúo vuelve en el nivel de clase 20 al 24, como en el Bardo.
- Tocar gasta SP y no deja que el SP vuelva solo: lleva pociones de SP.
- Lluvia de Flechas (solo sale con arco) es relleno: el bot no la usa. El plan de equipo y cartas por nivel es el de la build del Bardo.
- Calculada con el motor de combate del juego, no medida en el juego: solo, con Mejorar Concentración 10 y la flecha del elemento de cada monstruo; las pociones, con el monstruo pegando y Pociones Blancas al 50 % del HP. Nivel de clase simulado con la ruta de caza: la 2ª trascendida job 30 al 55, 47 al 70, 62 al 85 y 70 al 99; el Bardo, 28, 45 y 50.

**Cálculos**

- Nv 55 · Grand Orc (1213) · Ataque Musical 1 · Guitarra +5 con Flecha de cristal · 802 por uso · 17 abates por minuto · 841 abates por hora; atributos 1/21/18/37/68/1 (STR/AGI/VIT/INT/DEX/LUK), Ministril job 30; HP 2.024, SP 594; 18,2 Pociones Blancas/min con el monstruo pegando. El Bardo de la misma build (job 28, 1/19/18/37/62/1): 717 abates por hora, 18,4 pociones/min
- Nv 70 · Grand Orc (1213) · Ataque Musical 1 · Laúd oriental +4 con Flecha de cristal · 1.225 por uso · 25 abates por minuto · 1.538 abates por hora; atributos 1/32/29/43/80/1 (STR/AGI/VIT/INT/DEX/LUK), Ministril job 47; HP 3.749, SP 875; 12,3 Pociones Blancas/min con el monstruo pegando. El Bardo de la misma build (job 45, 1/32/30/43/74/1): 1.513 abates por hora, 12,1 pociones/min
- Nv 85 · Kavach Icarus (1656) · Ataque Musical 1 · Laúd oriental +4 con Flecha de piedra · 1.779 por uso · 36 abates por minuto · 2.195 abates por hora; atributos 1/49/30/50/93/1 (STR/AGI/VIT/INT/DEX/LUK), Ministril job 62; HP 5.469, SP 1.107; 53,1 Pociones Blancas/min con el monstruo pegando. El Bardo de la misma build (job 50, 1/40/30/50/93/1): 2.045 abates por hora, 61,1 pociones/min
- Nv 99 · Zakudam (1979) · Ataque Musical 1 · Laúd oriental +4 con Flecha de Caza · 847 por uso · 7 abates por minuto · 469 abates por hora; atributos 1/65/31/65/99/2 (STR/AGI/VIT/INT/DEX/LUK), Ministril job 70; HP 7.349, SP 1.417; 7,3 Pociones Blancas/min con el monstruo pegando. El Bardo de la misma build (job 50, 1/59/30/65/99/1): 398 abates por hora, 13,8 pociones/min
- Nv 99 · canciones y dúo para el grupo · ficha AGI 77, VIT 33, DEX 124, INT 70 (el Bardo: 66, 33, 119, 70) · Tambor Ensordecedor 5: ATQ de arma +150 y DEF +12 (con la pareja; igual) · Poema de Bragi 10: −52 % de conjuración y −84 % de retraso (−51 % y −84 %) · Asesino del Desierto 10: +23 % de velocidad de ataque (el 8 del Bardo: +21 %) · Manzanas de Idun 10: +33 % de HP y 146 HP cada 6 s (igual) · Tablatura Perfecta 10: +22 de FLEE (el Bardo no la tiene)

## Gitana — Tambor Ensordecedor (Servicio para Ti 10 y Beso de Diosa 10)

`odalisca-tambor` · Novice_High › Archer_High › Gypsy

Lo que sigue al renacer de «Bailarina — Tambor Ensordecedor (Servicio para Ti 10 y Beso de Diosa 10)»: la misma pareja del dúo (le basta Tambor Ensordecedor 1: lo toca el Ministril o el Bardo con su nivel), las mismas danzas y la Flecha Honda 1. Con los 20 puntos de habilidad de más, Ojo de Buitre 10 y relleno: sus danzas ya estaban completas. Los puntos de atributo de más van a DEX hasta el 58 y a AGI después. Mata un 10–28 % más que la Bailarina al mismo nivel y tiene un 23–25 % más de HP.

**Atributos por fase** (STR/AGI/VIT/INT/DEX/LUK)

| Niveles | STR | AGI | VIT | INT | DEX | LUK |
|---|---|---|---|---|---|---|
| 1–20 | 1 | 3 | 1 | 1 | 48 | 1 |
| 21–33 | 1 | 18 | 8 | 1 | 55 | 1 |
| 34–45 | 1 | 18 | 10 | 21 | 65 | 1 |
| 46–58 | 1 | 22 | 18 | 38 | 72 | 1 |
| 59–72 | 1 | 43 | 30 | 44 | 76 | 1 |
| 73–86 | 1 | 61 | 30 | 50 | 87 | 2 |
| 87–99 | 1 | 64 | 30 | 65 | 99 | 8 |

**Orden de las habilidades**

Habilidad Básica 9 → Ojo de Búho 10 → Ojo de Buitre 1 → Mejorar Concentración 1 → Disparo Doble 10 → Mejorar Concentración 10 → Ojo de Buitre 9 → Lecciones de Baile 3 → Flecha Honda 1 → Sutileza 1 → Baile Feo 3 → Servicio para Ti 10 → Tambor Ensordecedor 1 → Lecciones de Baile 10 → Beso de Diosa 10 → Ballet en Foco 10 → Una más 1 → Nomeolvides 2 → Ojo de Buitre 10 → Nomeolvides 10 → Lluvia de Flechas 10 → Tambor Ensordecedor 2

**Por qué**

- El dúo no cambia: lo toca el Ministril (o el Bardo) de bardo-tambor con su nivel y ella le sirve de pareja: ATQ de arma +150 y DEF +12 a los del grupo en su área, también a ella.
- Las danzas quedan igual: Servicio para Ti 10 (+37 % de SP máximo y −62 % de SP por habilidad), Beso de Diosa 10 (+26 de crítico con la ficha del 99; la Bailarina, +25) y Ballet en Foco 10 (+43 de precisión; la Bailarina, +42). Ninguna habilidad nueva de la Gitana sirve en este grupo: Nomeolvides (de control: la app no la programa), Lluvia de Flechas (solo con arco) y Tambor Ensordecedor 2 (el dúo sale con el nivel de quien lo empieza) son relleno.
- Volcán Flecha no va: mientras baila, el juego solo le deja usar Flecha Honda, Sutileza y Anhelo de Libertad, y en grupo baila todo el tiempo. Anhelo de Libertad deja moverse y atacar durante el dúo pero triplica el SP de las actuaciones.
- Los 52 puntos de atributo de más: DEX primero hasta el 58 y AGI desde el 59, como la Gitana de apoyo; al 99, INT 65 como Full SP y LUK 8: con la LUK que le da su clase llega a 10 en la ficha y Beso de Diosa suma uno más de crítico.
- Contra la Bailarina de la misma build (sola, con Flecha Honda 1, el mismo látigo y la flecha del elemento; abates por hora): 889 contra 697 al 55 contra el Grand Orc (+28 %), 1.615 contra 1.259 al 70 (+28 %), 2.338 contra 2.128 al 85 contra Kavach Icarus (+10 %) y 453 contra 378 al 99 contra Zakudam (+20 %). HP al 99: 7.294 contra 5.879.
- Habilidades: del Arquero T, Ojo de Búho 10, Mejorar Concentración 10, Disparo Doble 10 y Ojo de Buitre 9 (los 39 puntos de antes del cambio). De la Gitana: las de la Bailarina (Lecciones de Baile 10, Flecha Honda 1, Sutileza 1, Baile Feo 3, Servicio para Ti 10, Tambor Ensordecedor 1, Beso de Diosa 10, Ballet en Foco 10, Una más 1 y Nomeolvides 2) con Ojo de Buitre 10 y de relleno Nomeolvides 10, Lluvia de Flechas 10 y Tambor Ensordecedor 2.

**Cuidados**

- Solo hace de pareja: el dúo lo empieza el Ministril o el Bardo de bardo-tambor, en el grupo y a su lado. La app no le pone el dúo en el bot.
- Flecha Honda se queda en 1, como en la Bailarina: el bot la usa al nivel aprendido y la 1 cuesta 1 SP.
- Hasta el ~51 sigue siendo Arquero T, con arco y Disparo Doble: los látigos esperan al cambio de clase, y la Flecha Honda, al job 5 (pide Lecciones de Baile 3). Tambor Ensordecedor vuelve en el nivel de clase 20, como en la Bailarina.
- Bailar gasta SP y no deja que el SP vuelva solo: lleva pociones de SP.
- El plan de equipo y cartas por nivel es el de la build de la Bailarina.
- Calculada con el motor de combate del juego, no medida en el juego: sola, con Mejorar Concentración 10 y la flecha del elemento de cada monstruo; las pociones, con el monstruo pegando y Pociones Blancas al 50 % del HP. Nivel de clase simulado con la ruta de caza: la 2ª trascendida job 30 al 55, 47 al 70, 62 al 85 y 70 al 99; la Bailarina, 28, 45 y 50.

**Cálculos**

- Nv 55 · Grand Orc (1213) · Flecha Honda 1 · Látigo de Rante +5 con Flecha de cristal · 876 por uso · 17 abates por minuto · 889 abates por hora; atributos 1/21/18/37/68/1 (STR/AGI/VIT/INT/DEX/LUK), Gitana job 30; HP 2.024, SP 590; 18,2 Pociones Blancas/min con el monstruo pegando. La Bailarina de la misma build (job 28, 1/19/18/37/62/1): 697 abates por hora, 18,4 pociones/min
- Nv 70 · Grand Orc (1213) · Flecha Honda 1 · Látigo de la Reina +4 con Flecha de cristal · 1.117 por uso · 27 abates por minuto · 1.615 abates por hora; atributos 1/42/30/43/74/1 (STR/AGI/VIT/INT/DEX/LUK), Gitana job 47; HP 3.778, SP 869; 7,9 Pociones Blancas/min con el monstruo pegando. La Bailarina de la misma build (job 45, 1/32/30/43/74/1): 1.259 abates por hora, 12,1 pociones/min
- Nv 85 · Kavach Icarus (1656) · Flecha Honda 1 · Látigo de la Reina +4 con Flecha de piedra · 1.710 por uso · 39 abates por minuto · 2.338 abates por hora; atributos 1/60/30/49/86/2 (STR/AGI/VIT/INT/DEX/LUK), Gitana job 62; HP 5.469, SP 1.107; 43,4 Pociones Blancas/min con el monstruo pegando. La Bailarina de la misma build (job 50, 1/52/30/50/86/1): 2.128 abates por hora, 52,3 pociones/min
- Nv 99 · Zakudam (1979) · Flecha Honda 1 · Látigo de la Reina +4 con Flecha de Caza · 808 por uso · 7 abates por minuto · 453 abates por hora; atributos 1/64/30/65/99/8 (STR/AGI/VIT/INT/DEX/LUK), Gitana job 70; HP 7.294, SP 1.417; 7,7 Pociones Blancas/min con el monstruo pegando. La Bailarina de la misma build (job 50, 1/59/30/65/99/1): 378 abates por hora, 13,6 pociones/min
- Nv 99 · danzas y dúo para el grupo · ficha AGI 78, DEX 126, INT 70, LUK 10 (la Bailarina: 66, 115, 70, 9) · Tambor Ensordecedor, de pareja (el dúo sale con el nivel del Ministril o el Bardo) · Servicio para Ti 10: +37 % de SP y −62 % de SP por habilidad (igual) · Beso de Diosa 10: +26 de crítico (+25) · Ballet en Foco 10: +43 de precisión (+42)
