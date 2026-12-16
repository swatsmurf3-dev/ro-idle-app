# Grupo bardo-bailarina: informe

Se entregan cinco builds de bardo, todas con «reemplaza»: true y el mismo id de la app:
- `bardo-suporte` — Bardo — Apoyo con instrumento (Flecha Melódica 1 y canciones). Es de la sesión anterior y va sin cambios (la app ya la usa); su informe sigue abajo tal cual.
- `bardo-aspd` — Bardo — AGI/DEX (ASPD y farmeo con Flecha Melódica 1).
- `bardo-bragi` — Bardo — Full Bragi (Poema de Bragi 10 y Flecha Melódica 1).
- `bardo-defensivo` — Bardo — Full Support defensivo (Idun, Asovio y Flecha Melódica 1).
- `bardo-ensemble` — Bardo — Ensemble (dúos: Tambores de Guerra y Nibelungos). **Se quitó en la v1.263**: la reemplaza `bardo-tambor`
  (`tambor.json`), que toca el mismo Tambor Ensordecedor 5 con Poema de Bragi; quien la seguía pasa a esa.

Las builds de odalisca no van en este archivo: las hace otro agente.

Validador: `node validar.mjs salida/bardo-bailarina.json` da **0 errores y 5 avisos**, los cinco iguales: el Arco Compuesto pide nivel 4 y la fase «Inicio» empieza en el 1. Se quedan, porque todos los arcos piden nivel 4 o más y hasta el ~10 el personaje es Aprendiz y no puede usar arco. El tramo de Arquero es el mismo en las cinco builds.

Scripts, en `BUILDS/trabajo-bardo-bailarina/`:
- Sesión anterior (bardo-suporte): `generar.mjs` y las comparaciones `comparar.mjs`, `bardo-ms-nivel.mjs`, `bardo-sup-grade.mjs`, `sobrev-grade.mjs`, `armas.mjs` y `arq-orden2.mjs`.
- Las cuatro nuevas, en `v2/`: `generar2.mjs` agrega las cuatro builds; lee bardo-suporte del archivo y la escribe tal cual. Las mediciones están en `comun.mjs`, `grade2.mjs`, `planos.mjs`, `comparar2.mjs`, `q1-aspd.mjs`, `q2-cancoes.mjs`, `q3-cancoes-armas.mjs` y `q4-bragi-int.mjs`, y sus resultados en `v2/res-*.txt`.

# bardo-suporte (sin cambios)

## Métrica
Se usó `simularSustentado` del motor. «ab/min60» son los abates por minuto en 60 s empezando con el SP lleno. «ab/h» es la estimación de una hora del propio motor (campo `hora`: 180 s empezando sin SP, mezclados con el primer tramo). Como el bot caza durante horas, se eligió por ab/h. Para la supervivencia se corrió con el monstruo pegando y Poción Amarilla o Blanca al 50 % del HP («caídas» = corridas en las que muere, de 4 semillas por objetivo).

## 1. Hallazgo clave: Flecha Melódica a nivel 1
La app configura el bot con `"nivel": "aprendido"`, así que el nivel que aprende la build es el que el bot usa. La Flecha Melódica 1 cuesta 1 SP (la 5 cuesta 9 y pega 2,6 veces más).

| nivel (reparto DEX/INT/AGI) | MS1 ab/h | MS2 | MS3 | MS5 | MS1 ab/min60 | MS5 ab/min60 |
|---|---|---|---|---|---|---|
| 62 (1/31/15/40/68/1) | **780** | 490 | 446 | 385 | 14,6 | 22,0 |
| 70 (1/30/15/44/80/1) | **758** | 488 | 415 | 350 | 13,8 | 22,6 |
| 85 (1/40/15/50/98/1) | **1.083** | 698 | 612 | 561 | 18,1 | 30,8 |
| 99 (1/78/15/50/99/1) | **217** | 169 | 161 | 153 | 3,8 | 7,0 |

En el primer minuto con el SP lleno gana la 5. En una hora gana la 1, con +42 % a +103 %. Los 4 puntos que ahorra van a Poema de Bragi 4.

## 2. Atributos
Se hizo una cuadrícula INT × VIT × DEX (AGI con el resto) a 55, 70, 85 y 99, contra Wood Goblin y Les; Grand Orc y Wood Goblin; Egnigem Cenia y Kavach Icarus (más Errende Ebecee al 85); y Zakudam y Hell Apocalypse. Después, una segunda cuadrícula con supervivencia.
- **La INT gana a la AGI hasta el ~85** porque paga el SP de la Flecha 1. El óptimo queda en DEX > INT 40–50 > AGI. La AGI sube al final: al 99 el SP ya sobra y lo que limita es la velocidad.
- **VIT 30 desde el 70.** Con VIT 15 cae en 12 de 16 corridas contra Grand Orc, Raydric, Egnigem Cenia y Kavach Icarus. Con VIT 30 cae en 4 o 5 (solo con la Egnigem Cenia), a cambio de un 2–4 % menos de abates. Al 85, el reparto 1/46/30/50/90/1 no cae en ninguna corrida y da el 97 % del mejor.

Fases finales: 1–20 `1/1/1/1/40/1` · 21–33 `1/18/8/1/48/1` · 34–45 `1/18/10/21/58/1` · 46–58 `1/20/18/38/66/1` · 59–72 `1/33/30/44/76/1` · 73–86 `1/46/30/50/91/1` · 87–99 `1/72/30/50/99/4`. A ningún corte le sobran más de 10 puntos.

Comparación con el mismo equipo y los mismos objetivos (`comparar.mjs`):

| nivel | build | atributos | ab/h | ab/min60 | HP / FLEE |
|---|---|---|---|---|---|
| 40 (Arquero) | calculada | 1/18/8/11/55/1 | **521** | 11,0 | 706 / 82 |
| | oficial | 1/34/20/10/40/1 | 439 (84 %) | 9,7 | 784 / 100 |
| | app | 1/34/16/14/38/1 | 462 (89 %) | 10,0 | 758 / 100 |
| 60 | calculada (MS1) | 1/20/18/42/67/1 | **755** | 13,7 | 1.896 / 115 |
| | oficial (MS5) | 1/50/30/10/59/1 | 280 (37 %) | 14,8 | 2.088 / 149 |
| | oficial con MS1 | 1/50/30/10/59/1 | 489 (65 %) | 14,1 | |
| | app (MS5) | 1/47/21/19/53/1 | 253 (33 %) | 14,1 | 1.944 / 146 |
| 70 | calculada | 1/29/30/42/76/1 | **753** | 13,7 | 2.773 / 143 |
| | oficial MS5 / MS1 | 1/56/30/20/70/1 | 316 / 549 | 16,4 / 13,9 | 2.773 / 173 |
| 90 | calculada | 1/46/30/50/99/1 | **1.222** | 20,3 | 4.504 / 194 |
| | oficial MS5 / MS1 | 1/70/40/26/90/1 | 526 / 976 | 28,5 / 21,4 | 4.843 / 221 |
| 99 | calculada | 1/72/30/50/99/1 | **213** | 3,7 | 5.394 / 236 |
| | oficial MS5 / MS1 | 1/70/53/30/99/1 | 132 / 185 | 6,2 / 3,7 | 6.327 / 234 |

La oficial y la de la app reciben menos daño por abate (más AGI y FLEE), pero matan entre un 13 % y un 67 % menos por hora.

## 3. Habilidades
- **Arquero:** Ojos de Búho 10 → Ojos de Águila 1 → Concentrar 1 → Ráfaga 10 → Concentrar 10 → Ojos de Águila 10 → Lluvia de Flechas 9. Búho primero rinde +34 % de ab/h al 13 y +27 % al 16 frente a Ráfaga primero. Con poco SP casi todo es golpe normal. Concentrar antes que Águila da +7 % al 30.
- **Bardo (49 puntos):** Lecciones 3 → Flecha Melódica 1 → Lecciones 10 → Calentamiento → Disonancia 3 → Crepúsculo 10 → Manzanas de Idun 10 → Asovio 10 → Bragi 4. Lecciones de 3 a 10 da +8 % de daño a la Flecha.

## 4. Equipo y cartas (motor)
- Instrumentos al 60: Gumoongoh +5 con Hidra 100 %, Guitarra +5 94 %, Gumoongoh sin carta 93 %, Arpa +5 89 %, Laúd +6 83 %, Guitarra +0 85 %. Al 85 y al 99, el Laúd Oriental +4 da +8 % y +12 % sobre la Guitarra +5.
- Arquero: Gakkung +5 da +28 % sobre la Bestia +6. Con Hidra suma +12 % frente a Humanoides.
- Plaza de Prontera: Gafas de Protección (DEF 5 por 40 z), Ropa de Baño (DEF 4 por 2.000 z), Abrigo, Malla, Broquel (el instrumento es de una mano), Sobrepeliz, Botas, Cinturón para la Zerom.
- La Flecha Melódica solo toma el elemento de la flecha, no su ATQ: 409 de daño con flecha normal, de acero o de oricón contra Zakudam. La app ya elige la flecha por mapa.

## 5. Canciones para el grupo (status del motor con la ficha del bardo al 99: AGI 88, VIT 33, DEX 133, INT 55, Lecciones 10)
- Crepúsculo Sangriento 10: +24 % de velocidad de ataque. Un Asesino de katar pasa de 446 a 607 de dps. No sirve con arco ni con armas de fuego.
- Manzanas de Idun 10: +33 % de HP máximo (4.882 → 6.493) y 146 HP cada 6 s.
- Asovio 10: +23 de FLEE (250 → 273) y +7 de Esquiva Perfecta.
- Poema de Bragi 4: −35 % de conjuración y −43 % de retraso tras la habilidad (fórmula del motor; no cambia los stats de un Asesino).

## Supuestos y lo que no se simuló
- Nivel de clase: Arquero job 42 al 40 y job 50 al 45 (cambio de clase con los 49 puntos gastados). Bardo job 15 al 55, 22 al 62, 30 al 70, 45 al 85 y 50 al 90+.
- Concentrar 10 se supone siempre activo (su costo de 70 SP cada 4 min no entra en la cuenta de SP). Refino seguro: +5 en armas de nivel 3, +4 en las de nivel 4.
- El motor pelea 1 contra 1 y sin caminar, así que no mide el tiempo entre monstruos. Las canciones sí se pueden medir como status, pero el motor no simula cuándo las activa el bot ni la pérdida de golpe normal mientras canta.
- Los mapas del Laboratorio Biológico 2 (64–85) tumban esta build contra la Egnigem Cenia, y Kavach Icarus exige unas 48 Pociones Blancas/min. Que la app prefiera otros mapas.

## Notas de las tres builds no entregadas (ya medido)
- La odalisca de látigo tiene el mismo óptimo: Estilingue 1 (1 SP) gana en ab/h a todos los niveles. El reparto es el mismo; Látigo de la Reina +4 da +10 % sobre el Azorrague +5.
- Bardo y odalisca con arco: AGI/DEX con VIT 30 e INT 20–40 (al 99, 1/79/30/40/99/1). Matan alrededor de la mitad por hora que las de instrumento o látigo (Ráfaga cuesta 12 SP), pero con mucho más FLEE. Balista +4 da +43 % sobre el Gakkung +5 al 85.

# Las cuatro builds nuevas

La nota de arriba sobre `bardo-aspd` con arco queda superada: con instrumento y Flecha Melódica 1 rinde más que con arco y además deja cantar (tabla de Q1, abajo).

## Lo común a las cuatro

- **Cazan solas con Flecha Melódica 1 e instrumento**, como bardo-suporte: el bot usa la habilidad al nivel aprendido y la 1 cuesta 1 SP. Las canciones solo suenan en grupo, así que el estilo de cada build está en qué canciones aprende primero y en el reparto, no en otra forma de cazar.
- **Tramo de Arquero (1–45) igual que bardo-suporte**: mismas fases (`1/1/1/1/40/1`, `1/18/8/1/48/1`, `1/18/10/21/58/1`), mismo orden (Búho 10 → Águila 1 → Concentrar 1 → Ráfaga 10 → Concentrar 10 → Águila 10 → Lluvia 9) y mismo equipo. Esos repartos llevan hacia las cuatro metas sin gastar en nada que después sobre.
- **Supuestos**: los de bardo-suporte. Nivel de clase: Arquero job 42 al 40 y job 50 al 45. Bardo job 15 al 55, 22 al 62, 30 al 70, 45 al 85 y 50 al 90+. Concentrar 10 activo. Guitarra +5 en las cuadrículas, Laúd Oriental +4 al 99. Objetivos por nivel: 55 Wood Goblin y Les; 62 Grand Orc, Raydric y Wood Goblin; 70 Grand Orc, Raydric, Egnigem Cenia y Kavach Icarus; 85 Egnigem Cenia, Errende Ebecee, Kavach Icarus y Raydric; 99 Zakudam y Hell Apocalypse. Supervivencia con el monstruo pegando: Poción Amarilla (55–62) o Blanca (70+) al 50 % del HP, 4 corridas por objetivo. En la plaza la Poción Blanca cuesta 150 z.

### Q1. Instrumento contra arco (`q1-aspd.mjs`, `v2/res-q1-aspd.txt`)

Abates por hora con el mismo personaje (Guitarra +5 o Laúd Oriental +4 contra Gakkung +5 o Balista +4).

| nivel | reparto | instrumento, golpe | instrumento + Flecha 1 | arco, golpe | arco + Ráfaga 10 |
|---|---|---|---|---|---|
| 55 | AGI/DEX `1/49/15/1/60/1` | 375 | **704** | 595 | 604 |
| 55 | DEX/INT `1/20/10/38/64/1` | 320 | **1.220** | 507 | 658 |
| 70 | AGI/DEX `1/60/30/1/72/1` | 239 | **444** | 301 | 347 |
| 70 | DEX/INT `1/29/30/42/76/1` | 211 | **788** | 272 | 446 |
| 85 | AGI/DEX `1/80/30/1/83/1` | 365 | **677** | 566 | 626 |
| 85 | DEX/INT `1/46/30/50/90/1` | 304 | **1.196** | 486 | 761 |
| 99 | AGI/DEX `1/92/30/1/99/1` | 126 | **181** | 116 | 142 |
| 99 | DEX/INT `1/72/30/50/99/1` | 105 | **237** | 96 | 162 |

El golpe normal con instrumento pega la mitad que el del arco (291 contra 546 al 55), pero no gasta flechas. Con la Flecha 1 en medio, el instrumento gana en todos los niveles, también con AGI alta. Por eso ninguna de las cuatro usa arco después del 45.

### VIT contra FLEE (`v2/res-def-85.txt`, `res-vit-70.txt`, `res-ens-85.txt`)

| al 85 (INT 45, DEX 85) | VIT 30 · AGI 58 | VIT 45 · AGI 46 | VIT 60 · AGI 26 |
|---|---|---|---|
| abates/h | 903 | 881 | 836 |
| HP / FLEE | 4.044 / 198 | 4.500 / 185 | 4.956 / 162 |
| Pociones Blancas/min | **17,4** | 21,6 | 30,0 |

- La VIT sube el HP, pero cada punto que se le quita a la AGI hace recibir más golpes. Al final se beben **más** pociones, no menos.
- Al 70, con INT 42 y DEX 70, la VIT 30, 40 o 50 cae igual en las 4 corridas contra la Egnigem Cenia (4 de 16) y pierde de 668 a 630 abates/h.
- Por eso ninguna build pasa de VIT 50. Las builds anteriores de la app llevaban VIT 60–80.

## bardo-aspd — AGI/DEX (ASPD y farmeo con Flecha Melódica 1)

**Estilo**: AGI y DEX parejas (AGI ≥ DEX − 15 desde el 59), instrumento, golpe normal rápido con Flecha 1 en medio. Crepúsculo Sangriento y Asovio crecen con la AGI (AGI/20 y AGI/10).

**Cuadrícula** (`grade2.mjs`, `v2/res-aspd-55/70/85/99.txt`). Se fijan INT, VIT y DEX y el resto va a AGI. La INT es la palanca principal incluso en un reparto de AGI, porque paga la Flecha 1.

| nivel | INT 1 | INT 15 | INT 30 | INT 45 | reparto elegido (AGI ≈ DEX) |
|---|---|---|---|---|---|
| 55 (VIT 10, DEX 58) | 654 | 770 | **1.022** | — | `1/30/18/30/61/1` |
| 70 (VIT 30, DEX 68) | 408 | 524 | 579 | **681** | `1/48/30/45/62/1` |
| 85 (VIT 30, DEX 85) | 586 | 721 | 781 | **903** | `1/66/30/45/78/1` |
| 99 (VIT 30, DEX 99) | 171 | 185 | 196 | **211** | `1/86/30/45/90/1` |

- Los abates del reparto elegido están en la tabla de comparación de abajo (otros objetivos).
- VIT 30 desde el 70: con VIT 15, al 70 cae en 5–11 de 16 corridas; con 30, en 3–5.
- Fases: `1–20 1/1/1/1/40/1` · `21–33 1/18/8/1/48/1` · `34–45 1/18/10/21/58/1` · `46–58 1/30/18/37/62/1` · `59–72 1/52/30/45/63/1` · `73–86 1/69/30/45/78/1` · `87–99 1/86/30/45/90/1` (sobran 0–3 puntos).

**Contra bardo-suporte y contra la de la app** (`comparar2.mjs`, `v2/res-comparar-aspd.txt`; el 62 contra Grand Orc y Wood Goblin, el 70 contra Grand Orc, Egnigem y Kavach, el 85 contra Egnigem, Errende y Kavach, el 99 contra Zakudam y Hell Apocalypse):

| nivel | aspd (ab/h · poc/min · FLEE) | suporte | app (Flecha 5) | app con Flecha 1 |
|---|---|---|---|---|
| 62 | 670 · 14 · 141 | 773 · 22,5 · 118 | (su fase no cabe al 62) | — |
| 70 | 702 · 23 · 164 (cae 5/12) | 788 · 24,2 · 143 (5/12) | 361 (8/12) | 639 |
| 85 | 933 · 16,3 · 207 | 1.106 · 33,3 · 185 | 500 | 893 |
| 99 | 199 · 1,8 · 252 | 213 · 3,8 · 236 | 143 | 194 |

- Frente a bardo-suporte mata un 7–16 % menos y bebe la mitad de pociones al 85 y al 99. Al 70 bebe casi lo mismo.
- Frente a la de la app mata entre +39 y +94 %, casi todo por la Flecha 1 en vez de la 5, y tiene un 18–19 % más de HP.

**Habilidades (Bardo)**: Lecciones 3 → Flecha 1 → Lecciones 10 → Calentamiento → Disonancia 3 → Crepúsculo 10 → Asovio 10 → Idun 10 → Bragi 4. Lecciones 10 va pronto porque es parte del ataque. Las canciones que crecen con AGI van primero.

**Equipo y cartas** (`q3-cancoes-armas.mjs armas`, `v2/res-q3-armas.txt`, al 85 con estos atributos):

| arma | ab/h |
|---|---|
| Guitarra +5 | 857 |
| Laúd Oriental +4 | 970 (+13 %) |
| Gumoongoh +5 con Hidra | 993 (+16 %) |

| capa al 85 | Pociones Blancas/min |
|---|---|
| sin carta | 12,5 |
| Raydric | 9,9 |
| Cóndor | 9,1 |
| **Susurro** (FLEE +20) | **7,5** |

- Susurro hace recibir +50 % de daño Fantasma: en mapas de fantasmas, Raydric.
- Al 70+: Sombrero de Ulle (AGI +1, DEX +2) y Sobrepeliz del Halcón (FLEE +15).

**Canciones** (ficha al 99: AGI 104, DEX 123, Lecciones 10; status del motor):
- Crepúsculo 10: +25 %. Un Asesino de katar de nivel 80 pasa de 446 a 617 de dps; con la ficha de bardo-suporte, 607.
- Asovio 10: +25 de FLEE y +7 de Esquiva Perfecta.
- Idun 10: +33 % de HP y 146 HP cada 6 s.
- Bragi 4: −34 % de conjuración y −42 % de retraso.

**Cálculos de la build** (`v2/res-generar2.txt`):

| nivel | objetivo | por disparo | abates/h | pociones/min |
|---|---|---|---|---|
| 40 | Senhora Orc, Ráfaga 10 | 1.210 | 750 | — |
| 62 | Grand Orc | 586 | 626 | — |
| 85 | Kavach Icarus | 967 | 1.160 | 33 |
| 99 | Zakudam | 539 | 293 | 0,3 |

## bardo-bragi — Full Bragi (Poema de Bragi 10 y Flecha Melódica 1)

**Fórmula del motor** (ficha de quien canta; las dos columnas de Bragi 10 usan la misma ficha cambiando solo la INT, `v2/res-q4-bragi-int.txt`):
- conjuración = 3 × nivel + DEX/10 + Lecciones;
- retraso = (nivel < 10 ? 3 × nivel : 50) + INT/5 + 2 × Lecciones.

El nivel 10 casi duplica el retraso quitado (de 27 a 50 más los extras). Lecciones 10 también suma a Bragi.

**Lo que da a un aliado** (Bruxo de nivel 80 contra Egnigem Cenia; `v2/res-q2-cancoes.txt` y `res-q3-cancoes.txt`):

| habilidad del Bruxo | sin Bragi | Bragi 4 | Bragi 10, INT 55 en la ficha (INT 50 de base) | Bragi 10, INT 70 (esta build, INT 65) |
|---|---|---|---|---|
| Trueno de Júpiter 10 (dps) | 2.471 | 3.804 | 5.262 | 5.262 |
| Pico de Tierra 5 | 153 | 251 | 542 | **583** (+8 %) |
| Impacto Celestial 5 | 181 | 251 | 525 | **545** (+4 %) |
| Rayo de Hielo 10 | 2.704 | 4.395 | 11.739 | 11.739 |
| cazando con Júpiter (abates/min) | 13,5 | 18 | 18 | 18 |

- Lo que quita conjuración (DEX) le sirve a Júpiter y a Rayo de Hielo.
- Lo que quita retraso (INT) le sirve a Pico de Tierra e Impacto Celestial.

**INT** (`v2/res-bragi-85/99.txt`). DEX 99 y el resto a AGI.

| al 99 | INT 50 | INT 65 | INT 80 | INT 95 |
|---|---|---|---|---|
| retraso quitado | 81 % | 84 % | 87 % | 90 % |
| abates/h (VIT 30; VIT 15 para INT 95) | 212,5 | 204,6 (−4 %) | 182 (−14 %) | 161,6 (−25 %) |

- Al 85, con DEX 92 y VIT 30, la INT 65 ya cuesta un 12 % (885 contra 1.004) y cae en 4 corridas en vez de 2.
- Por eso la build sigue los atributos de bardo-suporte hasta el 72, pone DEX 95 antes que AGI del 73 al 86 y sube la INT a 65 solo del 87 al 99, cuando el SP ya no limita.
- Fases: `46–58 1/20/18/38/66/1` · `59–72 1/33/30/44/76/1` · `73–86 1/40/30/50/95/1` · `87–99 1/59/30/65/99/1` (sobran 1–5 puntos).

**Habilidades (Bardo)**: Lecciones 3 → Flecha 1 → Calentamiento → Disonancia 3 → **Bragi 10** → Lecciones 10 → Idun 10 → Crepúsculo 10 → Asovio 4.
- Bragi 10 llega en el nivel de clase 19 en vez del 26.
- Costo de cazar con Lecciones 6 al 62: 706 contra 729 abates/h (−3 %).

**Armas al 99** con estos atributos:

| arma | ab/h |
|---|---|
| Laúd Oriental +4 | 230 |
| Guitarra +5 | 205 |
| Arpa +5 (INT +2) | 193 |

El Arpa no compensa: su INT +2 da +0,4 % de retraso. Para más INT, mejor el casco: Diadema o Corona, con INT +2.

**Contra la de la app** (VIT 60, INT 85, DEX 90, sin Flecha Melódica: solo golpe normal):

| nivel | bragi | app | app con Flecha 1 |
|---|---|---|---|
| 70 | 788 | 149 | 623 |
| 85 | 1.075 | 195 | 760 |
| 99 | 205 | 58 | 138 |

**Cálculos**:

| nivel | objetivo | por disparo | abates/h | pociones/min |
|---|---|---|---|---|
| 62 | Grand Orc | 631 | 706 | — |
| 85 | Kavach Icarus | 1.116 | 1.343 | 53,5 |
| 99 | Zakudam | 585 | 304 | — |

Al 85 contra Kavach Icarus bebe 53,5 Pociones Blancas/min.

## bardo-defensivo — Full Support defensivo (Idun, Asovio y Flecha Melódica 1)

**Qué protege cada canción** (fórmulas del motor):
- Idun: HP % = 5 + 2 × nivel + VIT/10 + Lecciones/2; curación = 30 + 5 × nivel + 5 × Lecciones + VIT/2. La VIT pesa poco: con VIT 53 en la ficha da +35 % y 156 HP cada 6 s; con VIT 93 serían +39 % y 176.
- Asovio: FLEE = nivel + AGI/10 + Lecciones/2.

Con eso y la tabla VIT contra FLEE, la versión calculada lleva VIT 45–50 y AGI 60, no VIT 80.

**Cuadrícula** (`v2/res-def-85/99.txt`, INT 45):

| al 85 | VIT 30 · DEX 92 | VIT 45 · DEX 92 | **VIT 45 · DEX 75 · AGI 60** | VIT 60 · DEX 75 | VIT 75 · DEX 75 |
|---|---|---|---|---|---|
| abates/h | 966 | 939 | **851** | 813 | 754 |
| Pociones Blancas/min | 25,4 | 31,0 | **12,6** | 18,6 | 28,3 |
| HP | 4.044 | 4.500 | **4.500** | 4.956 | 5.412 |

| al 99 (DEX 99) | VIT 30 | **VIT 50** | VIT 70 | VIT 90 (INT 35) |
|---|---|---|---|---|
| abates/h | 210,5 | **201,1** | 184,2 | 154,8 |
| pociones/min | 3,7 | **4,9** | 8,7 | 12,5 |
| HP | 5.394 | **6.205** | 7.016 | 7.828 |

Fases: `46–58 1/27/20/38/62/1` · `59–72 1/40/40/42/68/1` · `73–86 1/60/45/45/77/1` · `87–99 1/63/50/45/99/1` (sobran 1–5 puntos).

**Contra bardo-suporte y la app** (`v2/res-comparar-defensivo.txt`):

| nivel | defensivo (ab/h · poc/min · HP) | suporte | app (sin Flecha) | app con Flecha 1 |
|---|---|---|---|---|
| 62 | 667 · 15,4 · 2.217 | 773 · 22,5 · 2.014 | — | — |
| 70 | 718 · 27,3 · 2.900 (cae 4/12) | 788 · 24,2 · 2.773 (5/12) | 147 | 603 |
| 85 | 927 · 16,8 · 4.500 | 1.106 · 33,3 · 4.044 | 196 | 740 (28,7 poc/min) |
| 99 | 201 · 4,9 · 6.205 | 213 · 3,8 · 5.394 | 55 | 130 |

**Equipo de Goibne al 99** (Yelmo VIT +3, Armadura VIT +2 y HP +10 %, Grevas; cae al 80+): sube el HP de 6.205 a 7.375 y baja las pociones de 4,9 a 3,9 por minuto con los mismos 224 abates/h (`v2/res-q3-armas.txt`).

**Habilidades (Bardo)**: Lecciones 3 → Flecha 1 → Calentamiento → Disonancia 3 → **Idun 10** → Lecciones 10 → **Asovio 10** → Bragi 10 → Crepúsculo 4.
- Con Lecciones 6 al 62: 598 contra 623 abates/h (−4 %).

**Canciones** (ficha al 99: AGI 78, VIT 53, INT 50, DEX 133):
- Idun 10: +35 % de HP (un Asesino de 4.882 pasa a 6.590) y 156 HP cada 6 s.
- Asovio 10: +22 de FLEE y +7 de Esquiva Perfecta.
- Bragi 10: −53 % de conjuración y −80 % de retraso.
- Crepúsculo 4: +17 % (446 → 551 de dps).

**Cálculos**:

| nivel | objetivo | por disparo | abates/h | pociones/min |
|---|---|---|---|---|
| 62 | Grand Orc | 558 | 598 | — |
| 85 | Kavach Icarus | 959 | 1.153 | 29,8 |
| 99 | Zakudam | 585 | 296 | 1,8 |

Contra Kavach Icarus bardo-suporte bebe 47,8 pociones/min y bardo-bragi 53,5.

## bardo-ensemble — Ensemble (dúos: Tambores de Guerra y Nibelungos)

**Se quitó en la v1.263** (ya no está en `bardo-bailarina.json`): la reemplaza `bardo-tambor`. Lo que sigue queda como registro.

**Lo que dan los dúos** (status del motor, `v2/res-q3-cancoes-ensemble.txt`):
- **Tambores de Guerra 5**: ATQ +150 y DEF +12 para todos. Un Asesino de katar pasa de 446 a 586 de dps (+31 %).
- **Anillo de Nibelungos 5**: ATQ +175, solo con armas de nivel 4. Un Asesino con Escama Invertida +4 pasa de 439 a 590; con los dos dúos, a 741 (+69 %).
- El valor de los dos sale solo del nivel. En el motor: Tambores = (nivel + 1) × 25 de ATQ y (nivel + 1) × 2 de DEF; Nibelungos = (nivel + 2) × 25.
- Canción de Cuna (dormir) y Hacia el Abismo (sin costo de gemas) no tienen número en el motor.

**Atributos**: como los dúos no dependen de atributos, la build usa los que más cazan, los de bardo-suporte, hasta el 86. Del 87 al 99, VIT 40 en vez de AGI 72 (`v2/res-ens-85/99.txt`):

| reparto | abates/h | HP |
|---|---|---|
| al 99, VIT 30 (`1/72/30/50/99/1`) | 212,5 | 5.394 |
| al 99, **VIT 40** (`1/66/40/50/99/4`) | **207,3** (−2,5 %) | **5.800** |
| al 99, VIT 50 | 203,3 | — |
| al 85, VIT 40 | −4 % | — |

- La VIT 40 entra solo en la última fase porque al 85 ya cuesta un 4 %.
- La razón de esa VIT no se simula: en las reglas clásicas, quien toca un dúo no se mueve, y con varios monstruos encima la FLEE baja.
- Fases: `46–58 1/20/18/38/66/1` · `59–72 1/33/30/44/76/1` · `73–86 1/46/30/50/91/1` · `87–99 1/66/40/50/99/4`.

**Habilidades (Bardo)**: Lecciones 3 → Flecha 1 → Calentamiento → Disonancia 3 → Idun 10 (requisito) → **Tambores 5** → Lecciones 10 → **Nibelungos 5** → Asovio 10 (requisito) → Canción de Cuna → Hacia el Abismo → Crepúsculo 2.
- Con Lecciones 3 al 62: 657 contra 729 abates/h (−10 %).
- Crepúsculo 2 da +16 % de velocidad (446 → 543 de dps del Asesino), dos tercios del nivel 10 por 2 puntos.

**Contra la de la app** (VIT 60–80, sin Flecha Melódica):

| nivel | ensemble | app | app con Flecha 1 |
|---|---|---|---|
| 70 | 788 | 147 | 603 |
| 85 | 1.106 | 196 | 740 |
| 99 | 207 | 55 | 130 |

**Equipo**: el de bardo-suporte, porque los atributos son los mismos y su cálculo de armas vale.

**Cálculos**:

| nivel | objetivo | por disparo | abates/h | pociones/min |
|---|---|---|---|---|
| 62 | Grand Orc (Lecciones 3) | 607 | 657 | — |
| 85 | Kavach Icarus | 1.106 | 1.379 | 47,8 |
| 99 | Zakudam | 585 | 307 | 0,8 |

## Lo que no se simuló (las cuatro)

- El motor pelea 1 contra 1 y sin caminar. No ve la baja de FLEE con varios monstruos encima ni el tiempo entre abates.
- Las canciones y los dúos se midieron como status con la ficha de quien canta. No se simula cuándo los activa el bot.
- La app programa las canciones sola (con grupo e instrumento). Los dúos, desde la v1.254: con la bailarina en el grupo, Tambor Ensordecedor en la rotación del bot del Bardo (Fraseo Armónico no).
- La Egnigem Cenia (Laboratorio Biológico 2) tumba a todos los bardos al 70, sea cual sea el reparto (la VIT no lo arregla). Que la app prefiera otros mapas si muere ahí.
- Los objetos que caen (Laúd Oriental, Goibne, Sombrero de Ulle, Sobrepeliz del Halcón, Diadema) y las cartas son objetivo: la app no los compra.
