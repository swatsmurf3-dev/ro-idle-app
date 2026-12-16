# Grupo odalisca: informe

Cinco builds, todas con `"reemplaza": true` y el id que ya tiene la app:

| id | nombre |
|---|---|
| `odalisca-suporte` | Odalisca — Híbrida (látigo, Tirachinas 1 y danzas) |
| `odalisca-battle` | Odalisca — Battle AGI/DEX (látigo y Tirachinas 1) |
| `odalisca-sp` | Odalisca — Full SP (Danza Gitana 10 y Tirachinas 1) |
| `odalisca-control` | Odalisca — Control y resistencia (VIT 45–50, AGI 60 y Tirachinas 1) |
| `odalisca-ensemble` | Odalisca — Ensemble (dúos: Tambores de Guerra y Nibelungos) · **se quitó en la v1.263** |

`odalisca-ensemble` ya no está en `odalisca.json`: la reemplaza `odalisca-tambor` (`tambor.json`), que hace de pareja del mismo Tambor
Ensordecedor con Beso de Diosa 10; quien la seguía pasa a esa. Lo que dice de ella abajo queda como registro.

Validador: `node validar.mjs salida/odalisca.json` da **0 errores y 0 avisos**. El único aviso que salía (el Arco Compuesto pide nivel 4 y la fase empezaba en el 1, el mismo que tiene bardo-suporte) se corrigió con una fase de equipo «Aprendiz» (1–9, clase Novice): Cuchillo de la plaza, Sombrero, Ropa de Baño, Capucha, Sandalias y Broche. El Aprendiz no puede usar arco ni Gafas de Protección.

Scripts y resultados en `BUILDS/trabajo-odalisca/`:
- `od.mjs`: lo común (objetivos, supuestos, `evalAtr`);
- `planos.mjs`: listas de prioridad y fases;
- `q1.mjs`, `cuad.mjs`, `armas.mjs`, `equipo.mjs`, `danzas.mjs`, `comparar.mjs`: las comparaciones;
- `generar.mjs`: arma el JSON y mide los `calculos`.

Cada script guarda su `res-*.txt`.

## Métrica y supuestos (los mismos del bardo, para poder comparar)

- **Abates/hora** (ab/h): la estimación de una hora del propio motor (`simularSustentado`, campo `hora`), que mezcla el tramo con SP y el tramo sin SP. Como el bot caza durante horas, se elige por ab/h. «ab/min60» son los abates del primer minuto con el SP lleno.
- **Supervivencia**: el monstruo pega y el ayudante toma Poción Amarilla (hasta el 62) o Blanca (70+) al 50 % del HP. «Cae» = corridas en las que muere, de 4 por objetivo.
- **Objetivos** (ruta oficial de la odalisca):
  - 55: Wood Goblin y Les;
  - 62: Grand Orc, Raydric y Wood Goblin;
  - 70: Grand Orc, Raydric, Egnigem Cenia y Kavach Icarus;
  - 85: Egnigem Cenia, Errende Ebecee, Kavach Icarus y Raydric;
  - 99: Zakudam y Hell Apocalypse.

  Flecha del elemento que más hiere a cada uno.
- **Nivel de clase**: Arquero job 42 al 40 y 50 al 45 (cambio con los 49 puntos gastados). Odalisca job 15 al 55, 22 al 62, 30 al 70, 45 al 85 y 50 al 90+.
- **Concentrar 10** siempre activo (la app lo mantiene como buff).
- **Refino seguro**: +5 en armas de nivel 3 (Azorrague, Látigo, Chibata), +4 en las de nivel 4 y +6 en el Azoite (nivel 2).
- **Equipo de la plaza** en las cuadrículas: Gafas de Protección, Abrigo (Malla desde el 70), Broquel, Sobrepeliz, Botas y Azorrague (+5 desde el 60).

## Lo que se confirmó en la app y en el motor (sin tocar nada)

- La app configura el bot con `"nivel": "aprendido"` (Bot.kt, Roles.kt): **el nivel que aprende la build es el que el bot usa**.
- `ReglasHabilidades.compatibleArma`: la Tirachinas y las danzas (324, 325, 327–330) solo salen **con látigo**; la Ráfaga y la Lluvia de Flechas, solo con arco.
- La app programa las danzas (Sibilo, Beso de la Suerte, Danza Gitana) solo **en grupo** y con látigo. El control (Danza del Vientre, Grito, No Me Abandones) **no lo programa nunca**; los dúos (306–314), desde la v1.254, los pone en el bot del Bardo que los empieza, con ella en el grupo de pareja.
- En grupo, `odalisca-sp`, `odalisca-control` y `odalisca-ensemble` hacen de apoyo puro; solas, también cazan.
- En el motor:
  - la Tirachinas de la odalisca va ×1,8 y la Ráfaga de la odalisca ×0,85 × 2,0 = ×1,7;
  - la Tirachinas cuesta 1/3/5/7/9 SP y conjura 1,5 s (la DEX lo baja);
  - toma **solo el elemento** de la flecha: normal, de acero y de oricón pegan lo mismo, y la de fuego hace 0 al Grand Orc;
  - el golpe normal con látigo no usa ni gasta flechas (dato confirmado del juego, y el motor da el mismo golpe con o sin flecha).

## 1. Látigo contra arco, y Tirachinas 1 contra 2, 3 y 5 (`q1.mjs`, `res-q1-*.txt`)

Abates por hora, mismo personaje. Arma: Azorrague o Gakkung al 55 y 70; Látigo de la Reina +4 o Balista +4 al 85 y 99.

| nivel | reparto | látigo, golpe | **látigo + Tirachinas 1** | arco, golpe | arco + Ráfaga 10 |
|---|---|---|---|---|---|
| 55 | AGI/DEX `1/49/15/1/60/1` | 372 | **741** | 542 | 601 |
| 55 | DEX/INT `1/20/10/38/64/1` | 318 | **1.298** | 481 | 619 |
| 70 | AGI/DEX `1/60/30/1/72/1` | 228 | **465** | 301 | 347 |
| 70 | DEX/INT `1/29/30/42/76/1` | 200 | **875** | 272 | 442 |
| 85 | AGI/DEX `1/80/30/1/83/1` | 365 | **757** | 560 | 599 |
| 85 | DEX/INT `1/46/30/50/90/1` | 286 | **1.320** | 442 | 700 |
| 99 | AGI/DEX `1/92/30/1/99/1` | 106 | **172** | 110 | 136 |
| 99 | DEX/INT `1/72/30/50/99/1` | 89 | **239** | 91 | 155 |

- El látigo con Tirachinas 1 gana al arco en todos los niveles: +23–34 % con AGI/DEX y +54–110 % con DEX/INT. Gana más que el instrumento del bardo, porque la Tirachinas va ×1,8 y la Flecha Melódica ×1,5.
- Por eso **ninguna de las cinco usa arco después del 45**, tampoco `odalisca-battle` (en la app era de arco). Es el mismo paso que dio `bardo-aspd`. Con arco no salen ni la Tirachinas ni las danzas.

| DEX/INT | Tirachinas 1 | 2 | 3 | 5 | ab/min60 con la 1 / la 5 |
|---|---|---|---|---|---|
| 55 | **1.298** | 779 | 656 | 579 | 26,5 / 42,4 |
| 70 | **875** | 525 | 463 | 387 | 15,7 / 24,3 |
| 85 | **1.320** | 821 | 711 | 602 | 22,0 / 38,0 |
| 99 | **239** | 169 | 154 | 143 | 4,2 / 7,8 |

La 5 gana en el primer minuto. En una hora la 1 da un 41–67 % más que la 2 y un 67–126 % más que la 5, porque cuesta 1 SP y la 5 cuesta 9. Las cinco builds aprenden la Tirachinas a nivel 1 y no la suben nunca.

## 2. Atributos (`cuad.mjs`, `res-cuad-*.txt`)

Se fijan INT, VIT y DEX y el resto va a AGI. El tramo de Arquero (1–45) es el de los bardos: `1/1/1/1/40/1` · `1/18/8/1/48/1` · `1/18/10/21/58/1`. En su cuadrícula de Arquero da 521 abates/h al 40 contra 439 de la oficial, y lleva a las cinco metas sin gastar en nada que después sobre.

**suporte** (DEX > INT > AGI):

| nivel | mejor | segundo | INT baja |
|---|---|---|---|
| 55 | INT 45 · DEX 64: 1.333 | INT 38 · DEX 64: 1.298 (97 %) | INT 25: 1.140–1.148 (86 %) |
| 70 (VIT 30) | INT 50 · DEX 76: 802 (cae 7/16) | **INT 42 · DEX 76: 791 (cae 4/16)** | INT 35: 723–725 (87 %) |
| 85 (VIT 30) | INT 50 · DEX 95: 1.136 (cae 2, 30 poc/min) | **INT 50 · DEX 85 · AGI 53: 1.120 (cae 0, 20 poc/min)** | DEX 90 · AGI 46: 1.085 (cae 2) |
| 99 | **INT 50 · VIT 30: 215** | INT 60: 214 | VIT 40: 211 · INT 40: 202 |

- Al 70, VIT 15 mata un 3 % más, pero Kavach Icarus la tumba en las 4 corridas (cae en 10–11 de 16). Con VIT 30 solo la tumba la Egnigem Cenia.
- Al 85, la odalisca rinde mejor con DEX 85 y AGI 53 que con DEX 90 y AGI 46 (la del bardo). La lista de suporte cambia ahí.

**battle** (AGI ≈ DEX). La INT es la palanca también aquí, porque paga la Tirachinas:

| nivel | INT 1 | INT 15 | INT 30 | INT 45 (38 al 55) |
|---|---|---|---|---|
| 55 (VIT 10, DEX 58) | 678 | 872 | 1.184 | **1.274** |
| 70 (VIT 30, DEX 68) | 425 | 556 | 630 | **750** |
| 85 (VIT 30, DEX 75–80) | 590 | 745–765 | 823–829 | **973–978** |
| 99 (VIT 30, DEX 99) | 160 | 177 | 192 | **212** |

Al 99, DEX 90 con AGI 86 da 198 abates/h con 1,3 pociones/min, contra 212 y 3,5 con DEX 99. Se eligió la primera: es el estilo AGI/DEX.

**sp** (cuánto cuesta la INT):

| nivel | INT 50 | INT 65 | INT 80 | INT 95 |
|---|---|---|---|---|
| 85 (DEX 85–92) | 1.120–1.150 | 1.016–1.020 (−9–11 %) | — | — |
| 99 (DEX 99) | 215 | 207 (−4 %) | 185 (−14 %) | — (no cabe con VIT 30) |

**control** (VIT contra AGI, INT 45):

| al 85 | VIT 30 · DEX 92 | VIT 45 · DEX 92 | **VIT 45 · DEX 75 · AGI 60** | VIT 60 · DEX 75 | VIT 75 · DEX 75 |
|---|---|---|---|---|---|
| abates/h | 1.107 | 1.082 | **958** | 923 | 847 |
| Pociones Blancas/min | 24,6 | 31,4 | **12,0** | 18,0 | 28,7 |
| HP / FLEE | 4.044 / 186 | 4.500 / 170 | **4.500 / 200** | 4.956 / 184 | 5.412 / 155 |

| al 99 (DEX 99) | VIT 30 | **VIT 50** | VIT 70 | VIT 90 (INT 35) |
|---|---|---|---|---|
| abates/h | 212 | **204** | 188 | 157 |
| pociones/min | 3,5 | **4,6** | 8,7 | 12,2 |
| HP | 5.394 | **6.205** | 7.016 | 7.828 |

La VIT sube el HP, pero cada punto quitado a la AGI hace recibir más golpes. Al 70, la Egnigem Cenia tumba igual con VIT 30, 40, 50 o 60 (4 de 4 corridas; 3 con VIT 60). Es la misma conclusión que `bardo-defensivo`.

**Fases elegidas** (sobran 0–7 puntos en cada corte; nunca baja nada):

| fase | suporte | battle | sp | control | ensemble |
|---|---|---|---|---|---|
| 1–20 | 1/1/1/1/40/1 | = | = | = | = |
| 21–33 | 1/18/8/1/48/1 | = | = | = | = |
| 34–45 | 1/18/10/21/58/1 | = | = | = | = |
| 46–58 | 1/20/18/38/66/1 | 1/30/18/37/62/1 | 1/20/18/38/66/1 | 1/27/20/38/62/1 | 1/20/18/38/66/1 |
| 59–72 | 1/33/30/44/76/1 | 1/52/30/45/63/1 | 1/33/30/44/76/1 | 1/40/40/42/68/1 | 1/33/30/44/76/1 |
| 73–86 | 1/53/30/50/87/1 | 1/69/30/45/78/1 | 1/53/30/50/87/1 | 1/60/45/45/77/1 | 1/53/30/50/87/1 |
| 87–99 | 1/72/30/50/99/4 | 1/86/30/45/90/2 | 1/59/30/65/99/1 | 1/63/50/45/99/1 | 1/66/40/50/99/4 |

## 3. Habilidades

**Arquero** (las cinco): Ojos de Búho 10 → Ojos de Águila 1 → Concentrar 1 → Ráfaga 10 → Concentrar 10 → Ojos de Águila 10 → Lluvia de Flechas 9. Búho primero rinde +27–34 % al 13–16, según el cálculo del bardo, que va por el mismo camino de Arquero.

**Odalisca** (49 puntos). Base: Lecciones de Danza 3 → Tirachinas 1 → (Lecciones 10) → Calentamiento → Danza del Vientre 3.

| build | después de la base | por qué |
|---|---|---|
| suporte | Danza Gitana 10 → Beso de la Suerte 10 → Sibilo 10 → No Me Abandones 4 | las tres danzas que la app programa en grupo; los 4 que sobran, a No Me Abandones (a mano) |
| battle | Beso 10 → Sibilo 10 → Gitana 10 → No Me Abandones 4 | Beso primero: es la que más da a un grupo de golpe físico |
| sp | **Gitana 10 antes de Lecciones 10** → Beso 10 → Sibilo 10 → Bis 1 → No Me Abandones 3 | Gitana llega en el nivel de clase 19 en vez del 26. Con Lecciones 6 al 62: 708 contra 783 abates/h (−10 %) |
| control | No Me Abandones 10 → Bis 1 → Grito 5 → Gitana 10 → Beso 8 | el control primero; Beso 8 da +23 de crítico (el 10 daría +25) |
| ensemble | Gitana 10 (requisito) → Tambores 5 → Lecciones 10 → Nibelungos 5 → Sibilo 10 (requisito) → Canción de Cuna → Hacia el Abismo → Beso 2 | los mismos dúos que `bardo-ensemble`. Con Lecciones 3 al 62: 694 contra 783 (−11 %) |

En suporte, battle y control, Lecciones 10 va justo después de la Tirachinas porque es parte del ataque.

**Lo que dan las danzas** (`danzas.mjs`, `res-danzas.txt`). Status del motor con la ficha de quien baila al 99 (suporte: DEX 128, INT 55, LUK 12; Lecciones 10). Aliados de nivel 80, contra la Egnigem Cenia:

| danza | efecto (fórmula del motor) | en un aliado |
|---|---|---|
| Beso de la Suerte 10 | +26 de crítico | Asesino de katar: de 446 a **789** de dps (+77 %); Caballero de lanza +17 % |
| Beso de la Suerte 2 | +18 de crítico | Asesino: 696 (+56 %) |
| Danza Gitana 10 | SP máx +35 %, SP por habilidad −60 % | Bruxo de Trueno de Júpiter: de 435 a **831** abates/h (SP 1.416 → 1.911) |
| Sibilo 10 | +43 de HIT | nada en estos mapas: los aliados ya aciertan el 100 % |
| No Me Abandones 10 | −57 % de velocidad de ataque y −53 % de movimiento a los monstruos de su área | no se simula sobre el monstruo; solo la fórmula |
| Tambores de Guerra 5 | ATQ +150, DEF +12 | Asesino 446 → 586 (+31 %) (medido en `bardo-ensemble`; depende solo del nivel) |
| Anillo de Nibelungos 5 | ATQ +175 con armas de nivel 4 | katar de nivel 4: 439 → 590; con los dos dúos, 741 (medido en `bardo-ensemble`) |

- La INT casi no pesa en la Danza Gitana. Con INT 55, 70 o 104 en la ficha va de +35/−60 % a +40/−65 %, y el Bruxo mata lo mismo (831).
- Por eso `odalisca-sp` no lleva INT 99 como la de la app: sube a 65 solo en la última fase.

## 4. Equipo y cartas (`armas.mjs`, `equipo.mjs`)

**Látigos**, con el reparto de suporte (abates/h; % sobre el Azorrague +5):

| arma | 62 | 85 | 99 |
|---|---|---|---|
| Azorrague +5 (plaza, 64.000 z) | 726 | 1.120 | 215 |
| Látigo +5 sin carta (plaza, 76.000 z) | 698 (96 %) | 1.034 (92 %) | 211 (98 %) |
| **Látigo +5 con Hidra** | 778 (107 %) | 1.235 (110 %) | 240 (111 %) |
| Látigo +5 con Esqueleto Arquero (+10 % a distancia) | 776 (107 %) | 1.190 (106 %) | 231 (107 %) |
| **Azoite +6 con 2 Hidras** (plaza, 35.000 z) | 766 (106 %) | 1.329 (119 %) | 248 (115 %) |
| Chibata +5 con Hidra | 746 (103 %) | 1.232 (110 %) | 233 (108 %) |
| **Látigo de la Reina +4** (nv 65, Jirtas) | — | 1.235 (110 %) | 239 (111 %) |
| Látigo Hoja +4 / Chemeti +4 / Serpiente +4 | 768 / 765 / 739 | 1.120 / 1.120 / 1.031 | 218 / 217 / 225 |

- En la plaza, el Azorrague. Si cae una Hidra, el Látigo con ella; con dos Hidras, el Azoite.
- De drop, el Látigo de la Reina +4, que no pide carta.
- La Hidra sirve porque casi todo lo del 52 al 99 es Humanoide: Grand Orc, Raydric, el Laboratorio Biológico y Zakudam.

**Defensa y apoyo** (abates/h iguales salvo donde se dice):

| build y nivel | cambio | Pociones Blancas/min | otro dato |
|---|---|---|---|
| battle 85 | Sobrepeliz sin carta → con **Susurro** (FLEE +20) | 13,1 → **7,5** | Raydric 10,3; Sobrepeliz del Halcón 8,0 |
| battle 85 | Azorrague → Chemeti +4 (FLEE +10) | 13,1 → 9,3 | — |
| battle 85 | Azorrague → Látigo de la Reina +4 | igual | +14 % de abates (1.117 contra 978) |
| control 99 | plaza → Raydric + Sapo de Thara + PecoPeco | 4,6 → **2,5** | HP 6.205 → 6.826 |
| control 99 | plaza → Goibne (Yelmo, Armadura, Grevas) + esas cartas | 4,6 → **2,2** | HP 7.375 |
| sp 99 | Gafas y Botas → Diadema (INT +2) + Botas de Vidar | 8,3 → 7,9 | SP 1.026 → **1.134** (Verit en Sandalias: 1.108) |

- **Plaza de Prontera**:
  - Azorrague, Látigo, Azoite y Cordame (Maestro de Arcos y Música);
  - Gafas de Protección (DEF 5 por 40 z), Malla (DEF 6, DEX +1, desde el 45), Broquel (el látigo es de una mano), Sobrepeliz, Botas y Cinturón (para la Carta Zerom).
- La Carta Sapo de Thara pide el Broquel con ranura (cae; el de la plaza no tiene ranura).
- Las piezas que caen y las cartas son objetivo: la app no las compra ni inserta cartas.

## 5. Contra las builds de la app (`comparar.mjs`, `res-comparar-*.txt`)

Mismos objetivos y equipo. Al 70: Grand Orc, Egnigem y Kavach. Al 85: Egnigem, Errende y Kavach. Al 99: Zakudam y Hell Apocalypse.

| build | 70 calculada / app / app con Tirachinas 1 | 85 | 99 |
|---|---|---|---|
| suporte (app: Tirachinas 5) | **875** / 374 / 837 | **1.235** / 517 / 1.083 | **239** / 127 / 197 |
| battle (app: arco y Ráfaga 10) | **777** / 398 / 739 (cae 8/12) | **1.081** / 788 / 1.086 (cae 7/12) | **223** / 154 / 228 |
| sp (app: sin Tirachinas, golpe normal) | **875** / 107 / 524 | **1.235** / 139 / 643 | **229** / 35 / 111 |
| control (app: sin Tirachinas) | **785** / 127 / 591 | **1.068** / 172 / 760 | **227** / 44 / 132 |
| ensemble (app: sin Tirachinas) | **875** / 136 / 662 | **1.235** / 185 / 842 | **234** / 47 / 143 |

- Tres builds de la app (sp, control, ensemble) **no aprenden la Tirachinas** y cazan solo con golpe normal: matan entre un 11 % y un 20 % de lo que matan las calculadas.
- La de battle con arco mata un 51–73 % de lo que mata la calculada.
- Con VIT 1, battle de la app y Tirachinas 1 mataría lo mismo, pero cae en 8 de 12 corridas al 70 y en 7 de 12 al 85; la calculada, en 4 y en 0.

## 6. Cálculos de cada build (`generar.mjs`, `res-generar.txt`)

Arma: Azorrague +5 al 62 y al 85, Látigo de la Reina +4 al 99; equipo de la plaza.

| nivel · objetivo | suporte | battle | sp | control | ensemble |
|---|---|---|---|---|---|
| 40 · Senhora Orc (Arquero, Ráfaga 10, Gakkung) | 1.210 / 750 | = | = | = | = |
| 62 · Grand Orc (Cristal) | 694 / 783 | 607 / 634 | 656 / 708 (Lecciones 6) | 610 / 634 | 627 / 694 (Lecciones 3) |
| 85 · Kavach Icarus (Piedra) | 1.224 / 1.429 · 40 poc/min | 1.139 / 1.355 · 33 | 1.224 / 1.429 · 40 | 1.126 / 1.345 · **30** | 1.224 / 1.429 · 40 |
| 99 · Zakudam (Sagrada) | 599 / 314 | 547 / 294 | 597 / 300 | 597 / 298 | 599 / 308 |

Cada celda es daño por disparo / abates por hora. Ninguna cae en las 4 corridas de 60 s de estos cálculos.

## Lo que no se simuló

- El motor pelea 1 contra 1 y sin caminar. No ve el tiempo entre abates ni la baja de FLEE con varios monstruos encima.
- **La Egnigem Cenia** (Laboratorio Biológico 2) tumba a todas al 70, con cualquier reparto. Kavach Icarus exige unas 30–40 Pociones Blancas/min al 85 con el equipo de la plaza. Que la app prefiera otros mapas si muere ahí.
- **Danzas y dúos**:
  - se midieron como status con la ficha de quien baila; no se simula cuándo los activa el bot;
  - solo hay una danza activa a la vez;
  - mientras baila no da golpe normal, pero la Tirachinas sí sale (la habilidad lo permite).
- No Me Abandones, Grito, Bis, Canción de Cuna, Hacia el Abismo y los dúos se usan a mano. Para No Me Abandones solo hay fórmula; los demás no tienen número en el motor.
- Los dúos de `odalisca-ensemble` son los de `bardo-ensemble` (Tambores 5, Nibelungos 5, Canción de Cuna, Hacia el Abismo). Solo suenan con ese bardo al lado y ninguno de los dos se mueve mientras dura.
- El refino por encima del seguro no se consideró.
