# Grupo caballero: informe

Se entregan las tres builds con `"reemplaza": true` y el mismo id de la app:

| id | nombre |
|---|---|
| `cavaleiro-tyr` | Caballero — Impacto de Tyr (espada de dos manos) |
| `cavaleiro-agi` | Caballero — AGI y golpe normal con Rapidez (sin gastar SP) |
| `cavaleiro-lanca` | Caballero — Lanza y Perforar con INT (en Peco Peco desde la v1.277) |

Validador: `node validar.mjs salida/caballero.json` da **0 errores y 3 avisos**, uno por build y del mismo tipo. Dicen que la Hoja (el arma de la fase «Inicio») pide nivel 2 y la fase empieza en el 1. Se quedan así: ninguna espada se puede usar al nivel 1 (todas piden nivel 2, y la Hoja también la usa el Aprendiz). Poner antes una daga solo serviría para un nivel que dura minutos.

Scripts y resultados: `BUILDS/trabajo-caballero/`. `generar.mjs` arma el JSON. `h2.mjs` es el arnés (presets y medida), `grid2.mjs` y `cand.mjs` comparan repartos, `equipo2.mjs` armas y cartas, y `final.mjs` hace la comparación con la oficial y la app. Las sondas son `sonda8`–`sonda12`. Las tablas quedaron en `grid-*.txt`, `cand-*.txt`, `equipo-*.txt`, `armas-espadachin.txt`, `orden-temprano.txt` y `comparacion-final.txt`, y el resumen en `resultados.md`. De la sesión anterior se reutilizaron los planes de `planes-*.json` (puntos de partida y marcos oficiales), `sim.mjs`, `presets.mjs` y `escaneo.mjs` (para elegir los objetivos).

## Métrica
- Se usó `simularSustentado` con el monstruo pegando y Poción Blanca al 50 % del HP, sin pociones de SP. Se midieron abates/hora sumando dos monstruos representativos de cada nivel: 40 Soldadinho de Plomo + Niebla, 55 Grand Orc + Raydric Arquero, 70 Grand Orc + Kaho, 85 Archdam + Dimik, 99 Zakudam + Archdam. Es la «hora» del motor: 60 s con SP lleno y luego 180 s sin SP, que es como caza el bot (`HabilidadesPorMonstruo` reparte el SP que se regenera).
- **Rapidez con Dos Manos cobrada a mano.** El bot la renueva (50 SP cada 300 s, 10 SP/min) y el motor no la cobra cuando va como estado. En las builds de dos manos con Impacto de Tyr se le restaron esos 10 SP/min al régimen sin SP, interpolando linealmente entre «solo golpe» y «con la habilidad».
- **Pociones en régimen estable.** La ventana del motor dura como mucho 60 s y empieza con el HP lleno, así que cuenta 2,8 pociones/min donde el régimen estable da 5,1. Se calcularon como (daño recibido con esquiva − regeneración de HP) / curación por poción.
- **Regla de desempate.** Entre repartos que quedan dentro del ~5 % del mejor, gana el que gasta un 25 % menos de pociones o más. La app compra 300 pociones de HP por viaje: con 8/min vuelve a la ciudad cada ~37 min.
- **Lo que hace la app**, leído en su código sin tocarlo:
  - el bot usa las habilidades «al nivel aprendido»;
  - Vigor solo se mantiene en el TANQUE y, a nivel 1, cuesta 60 SP/min;
  - no se reserva SP para un buff propio como la Rapidez;
  - compra Poción Azul (50 z) hasta 200 por 1,5 h si el SP no alcanza;
  - no alquila el Peco Peco (desde la v1.277 se sube sola con Montar Peco Peco y Maestría de Caballería 5: no hace falta alquilarlo).

## Hallazgos que deciden las tres builds
1. **El SP manda en las dos builds de habilidad.** Con INT 1, un Caballero al 70 regenera 22,5 SP/min: Impacto de Tyr sale 1 vez por minuto y la Rapidez se come 10 de esos 22,5. Cada 6 de INT suma +7,5 SP/min (INT 35 = 60/min, INT 60 = 105/min, INT 90 = 150/min).
2. **Perforar rinde por SP casi el doble que Impacto de Tyr.** Al 70 contra el Grand Orc hace 2.260 de daño por 7 SP (323 por SP), contra 3.794 por 22 SP (172 por SP). Por eso la de lanza sube INT hasta 90 y la de Tyr se queda en 55.
3. **Aumentar Recuperación de HP 10** reduce a la mitad las pociones (9,1 contra 18 Pociones Blancas/min al 70, con los mismos abates). Va temprano en las tres.
4. **Fase de Espadachín con espada de una mano y escudo.** Al 40, el Tsurugi +5 con Broquel y Pericia en Espada 10 da 561 abates/hora con 13,7 pociones. La Espada de Dos Manos +5 con Pericia en Dos Manos da 545 con 15,7, y la Bastarda +6, 462. Con escudo, la VIT 15–20 ya no cae contra la Niebla. Al 15 (job 12), Pericia con Espada 10 antes que Golpe Fulminante rinde +31 % (3.523 contra 2.678 abates/hora).
5. **Riesgos del bot evitados con las habilidades.**
   - La de Tyr y la de lanza no aprenden Vigor: si la app deja al personaje de tanque, Vigor 1 cuesta 60 SP/min. La AGI lo tiene en 9, como relleno (ver abajo).
   - La AGI no aprende ataques de SP, para que la Rapidez no se caiga.
   - Las habilidades de lanza de la de Tyr y la AGI son relleno que el bot no puede usar con espada.

## cavaleiro-tyr

Fases: 1–20 `30/1/8/1/16/1` · 21–40 `39/10/20/1/35/1` · 41–55 `58/15/20/20/35/1` · 56–70 `66/25/30/35/40/1` · 71–85 `78/30/35/55/40/1` · 86–99 `94/50/40/55/40/1` (STR/AGI/VIT/INT/DEX/LUK). Sobran 0, 0, 0, 3, 8 y 8 puntos.

Rejilla de repartos (`grid-tyr.txt`, STR con el resto):
- **55** (Golpe Fulminante; aún no hay Tyr): el mejor es INT 20 con VIT 20. INT 1 rinde 97 %, INT 30 96 %, y VIT 30 93 % (con 14 % menos de pociones).
- **70**: INT 35 da el máximo (586). INT 1 rinde 96 %, INT 20 98 %, INT 50 98 %.
- **85**: INT 55 da el máximo. INT 35 rinde 92 % e INT 65 96 %. Se eligió 78/30/35/55/40/1, que da el 97 % con 11,4 pociones; el mejor (86/15/30/55/40/1) gasta 13,2.
- **99**: 94/50/40/55/40/1 es el máximo de la rejilla.

Comparación con el mismo equipo, habilidades y objetivos (`comparacion-final.txt`):

| nivel | calculada | oficial | app |
|---|---|---|---|
| 40 | **561** | 516 (92 %) | 506 (90 %) |
| 55 | **501** | 453 (90 %) | — |
| 70 | **586** | 513 (88 %) | 500 (85 %) |
| 85 | **539** | 415 (77 %) | — |
| 99 | **528** | 365 (69 %) | 387 (73 %) |

Habilidades:
- **Espadachín:** Pericia con Espada 10 → Golpe Fulminante 5 → Aumentar Recuperación 10 → Golpe Fulminante 10 → Impacto Explosivo 3 → Pericia en Dos Manos 10 → Provocar 6 (los 49 puntos).
- **Caballero:** Rapidez 10 → Contraataque 5 → Impacto de Tyr 10. Después, relleno de lanza: Pericia con Lanza 10, Perforar 10, Lanza Bumerán 4. Con espada no se pueden usar y no gastan SP; la otra salida era Montura, que pide Vigor.

Golpe Fulminante 5 va antes que Recuperación porque cuesta 8 SP contra 15, y con el poco SP del principio rinde igual por punto. Impacto de Tyr 10 llega con el job ~26 de Caballero (base ~66); antes, el Caballero caza con Golpe Fulminante (×1,75 para el Caballero) y la Rapidez.

Equipo y cartas (motor, porcentajes sobre la Espada de Dos Manos +5 de la plaza en los niveles 70/85/99, `equipo-tyr.txt`):

| opción | 70 | 85 | 99 |
|---|---|---|---|
| Claymore +5 | 100 % | 103 % | 101 % |
| Zweihander +4 | 100 % | 104 % | 104 % |
| Katzbalger +4 (−30 % pociones) | 100 % | 104 % | 102 % |
| Espada Ancha +5 | 95 % | 99 % | 90 % |
| Bastarda +6 | 86 % | 87 % | 83 % |
| Carta Hidra | 107 % | 101 % | 119 % |
| Carta Esqueleto Obrero | 107 % | 107 % | 101 % |
| Carta Minorous | 104 % | 103 % | 114 % |
| Espada de Dos Manos [2] con Hidra + Minorous | 119 % | 115 % | 128 % |
| Eggyra en el calzado | 100 % | 104 % | 104 % |
| Mantis ×2 | 100 % | 105 % | 101 % |

La Carta Raydric en la capa baja las pociones un 21 %. Fases de equipo:
- **Inicio** (1–29): Hoja, Vembrasa, Gafas de Protección, Ropa de Baño, Capucha y Sandalias.
- **Espadachín** (30–45): Tsurugi, Broquel, Cota de Malla, Manteau, Botas y dos Cinturones.
- **Caballero** (46–70): Espada de Dos Manos, Yelmo, Gafas Ultravioleta, Armadura Metálica, Manteau, Botas y dos Cinturones.
- **Final** (71–99): Espada de Dos Manos [2], que cae de la Egnigem Cenia; si no, la de la plaza.

Variantes de SP (`comparacion-final.txt`):
- **Sin Rapidez** (si el bot la deja caer): −30 % al 70, −24 % al 85 y −17 % al 99.
- **Con Poción Azul.** El motor, con la mochila infinita, da ×5,4–6,5 bebiendo 13–16 por minuto. Con el tope de compra de la app (≈2,2/min), interpolando: ≈ +75–79 %.

## cavaleiro-agi

Fases: 1–20 `30/1/8/1/16/1` · 21–40 `39/15/15/1/35/1` · 41–55 `57/30/20/1/35/1` · 56–70 `75/45/20/1/35/1` · 71–85 `85/65/30/1/35/1` · 86–99 `95/80/30/1/45/1`. Sobran 0, 1, 0, 3, 2 y 8 puntos.

Rejilla (`grid-agi.txt`, `cand-agi.txt`):
- **70**: STR y AGI rinden casi igual por punto (AGI 30–60: 96–100 %), pero la AGI esquiva. Con AGI 30 se gastan 9,1 Pociones Blancas/min, con 45 6,7 y con 60 5,4. Entre los repartos con DEX 35 (que no puede bajar desde el 55), 75/45/20/1/35/1 es el máximo; el plan de la sesión anterior (73/45/25) daba 94 %.
- **85**: 85/65/30/1/35/1 rinde el 99 % del máximo con 5,3 pociones; el mejor gasta 11,8.
- **99**: 95/80/30/1/45/1 es el máximo.
- **LUK 20** no gana (96 % al 70).

| nivel | calculada | oficial (2 manos) | app |
|---|---|---|---|
| 40 | **586** | 511 (87 %) | — |
| 55 | **469** | 453 (97 %) | — |
| 70 | **547** | 490 (89 %) | — |
| 85 | **469** | 386 (82 %) | — |
| 99 | **436** | 324 (74 %) | 408 (94 %) |

Habilidades:
- **Espadachín:** Pericia con Espada 10 → Recuperación 10 → Pericia en Dos Manos 10 → Provocar 10 → Vigor 9.
- **Caballero:** Rapidez 10 → Contraataque 5, y relleno de lanza: Pericia con Lanza 10, Perforar 10, Bumerán 5, Estocada 9.

No lleva etapas: no hay niveles parciales y la lista ya va en orden. Sin Golpe Fulminante, el árbol del Espadachín solo admite 40 puntos sin ataques de SP, así que los 9 restantes van a Vigor. Solo se mantiene si la app lo deja de tanque en un grupo (riesgo anotado en «cuidados»). Con Golpe Fulminante el riesgo sería el de siempre: con INT 1, al 40 sale 0–0,5 veces/min y no aporta nada.

Equipo y cartas (`equipo-agi.txt`, porcentajes al 70/85/99):

| opción | 70 | 85 | 99 |
|---|---|---|---|
| Muramasa +4 | 111 % | 115 % | 108 % |
| Zweihander +4 | 110 % | 108 % | 107 % |
| Katzbalger +4 | 107 % | 104 % | 104 % |
| Claymore +5 | 103 % | 102 % | 102 % |
| Carta Hidra | 111 % | 109 % | 119 % |
| Carta Minorous | 110 % | 108 % | 116 % |
| Hidra + Minorous en la [2] | 123 % | 119 % | 139 % |
| Zerom ×2 | 103 % | 102 % | 102 % |

La Carta Raydric baja las pociones al 70 de 7 a 3,2 por minuto, y la Matyr suma +0–1 %.

## cavaleiro-lanca

Fases: 1–20 `30/1/8/1/16/1` · 21–40 `36/1/15/20/35/1` · 41–55 `49/1/20/40/35/1` · 56–70 `58/1/30/60/35/1` · 71–85 `65/20/30/80/35/1` · 86–99 `74/45/30/90/35/1`. Sobran 0, 1, 5, 2, 4 y 6 puntos.

Rejilla (`grid-lanca.txt`, `cand-lanca.txt`):
- **55**: INT 30–50 rinde 98–100 %. Se eligió INT 40 (98 %) y no 39/1/20/50 (100 %), para no dejar la STR en 39: con ella cabrían menos pociones en el peso.
- **70**: INT 60 da el máximo; INT 45 rinde 96 % e INT 75 91 %.
- **85**: el máximo está en INT 80–90.
- **99**: el máximo de la rejilla es 72/15/30/99/45/1 (764, con 16,7 pociones); con DEX 35, 72/30/30/99/35/1 (739, con 12,6). Se eligió 74/45/30/90/35/1, que rinde el 93 % y el 96 % de esos dos con 7,8 pociones: con AGI 45, el Archdam pasa de 2,8 a 0,6 pociones/min.

| nivel | calculada | oficial de lanza | app |
|---|---|---|---|
| 40 | **571** | 494 (87 %) | — |
| 55 | **464** | 273 (59 %) | — |
| 70 | **723** | 393 (54 %) | — |
| 85 | **611** | 299 (49 %) | — |
| 99 | **710** | 303 (43 %) | 365 (51 %) |

Habilidades:
- **Espadachín:** Pericia con Espada 10 → Golpe Fulminante 5 → Recuperación 10 → Golpe Fulminante 10 → Impacto Explosivo 10 → Pericia en Dos Manos 1 → Provocar 8.
- **Caballero:** Pericia con Lanza 1 → Perforar 10 → Pericia con Lanza 10 → Bumerán 5 → Contraataque 5 → Rapidez 10 → Estocada 9.
- **Desde la v1.277:** Espadachín con Provocar 7 y Aguante 1; Caballero: Maestría de Lanza 1 → Perforar 10 → Maestría de Lanza 10 → Montar Peco Peco 1 → Maestría de Caballería 5 → Lanza Bumerán 5 → Contraataque 5 → Puñalada de Lanza 10 → Blandir Lanza 3 (sin Mandoble Acelerado).

Perforar va antes que la maestría porque es el ataque. Pericia en Dos Manos 1 solo abre Contraataque y Rapidez, que son relleno sin costo. Sin Montura (pide Vigor), los 49 puntos del Caballero no se pueden gastar solo en lanza más Estocada.

**A pie.** Montado, Perforar haría +16 % contra Medianos (1.265 → 1.465 contra el Raydric Arquero al 70) y +2 % contra Grandes. Pero la app no alquila el Peco y Montura pide Vigor 1.

**En el Peco Peco (v1.277).** En este juego el Peco Peco no se alquila: viene con Montar Peco Peco (pide Aguante 1) y se sube gratis con el
botón «Montar» de la mochila, que la app ya usa. Montada, el golpe tarda un 50 % más, 10 % menos por nivel de Maestría de Caballería: con
la 5, igual que a pie. Los 10 puntos de Mandoble Acelerado (con lanza no sale) pasan a Montar Peco Peco 1, Maestría de Caballería 5,
Puñalada de Lanza 10 y Blandir Lanza 3; el de Aguante sale de Provocar (8 → 7). Medido con el motor de hoy (`simularSustentado`, monstruo
pegando, Poción Blanca al 50 %, el equipo de la fase con sus cartas; Caballero job 30 al 70, 45 al 85 y 50 al 99), abates por hora:

| nivel | monstruo (tamaño) | a pie | montada | |
|---|---|---|---|---|
| 70 | Grand Orc (Grande) | 457 | 457 | +0 % |
| 70 | Kaho (Mediano) | 312 | 352 | +13 % |
| 85 | Archdam (Grande) | 437 | 454 | +4 % |
| 85 | Dimik (Mediano) | 250 | 286 | +14 % |
| 85 | Choco (Pequeño) | 459 | 461 | +1 % |
| 99 | Zakudam (Grande) | 294 | 304 | +3 % |
| 99 | Archdam (Grande) | 523 | 537 | +3 % |
| 99 | Penomena (Mediano) | 560 | 624 | +12 % |

Perforar sube un 2 % por uso contra Grandes (la Maestría de Lanza da 5 por nivel en vez de 4) y un 15 % contra Medianos (les pega como a
Grandes). La misma build a pie mata igual que la de antes: Mandoble Acelerado no salía con lanza. Además carga 1.000 más.

Equipo y cartas (`equipo-lanca.txt`, porcentajes sobre la Alabarda +5 al 70/85/99):

| opción | 70 | 85 | 99 |
|---|---|---|---|
| Lanza +5 | 101 % | 101 % | 101 % |
| Gae Bolg +4 | 101 % | 100 % | 100 % |
| Tridente +5 (2 ranuras, plaza) | 95 % | 95 % | 99 % |
| Tridente con Hidra + Minorous | 101 % | 116 % | 132 % |
| Guerrillera +6 | 82 % | 90 % | 91 % |
| Carta Hidra en la Alabarda | 100 % | 109 % | 111 % |
| Carta Esqueleto Obrero | 106 % | 107 % | 100 % |
| Eggyra (+15 % de recuperación de SP = +15 % de Perforar) | 103 % | 106 % | 108 % |
| Verit | 100 % | 104 % | 104 % |

El Fuego Infernal +4 da 111 % al 85 y 105 % al 99, pero es de fuego: contra el Grand Orc y el Kaho (fuego) no sirve, así que queda fuera. La Raydric baja las pociones un 20 %.

**Con Poción Azul**: el motor, con la mochila infinita, da ×3,9–4,4 con 4,5–5,2 azules por minuto; con el tope de la app, ≈ +140–150 %.

## Supuestos y lo que no se pudo simular
- **Nivel de clase.** Espadachín: job 20 al 20, 30 al 30, 40 al 40; cambio de clase al ~45 con job 50 y los 49 puntos gastados. Caballero: job 14 al 55, 30 al 70, 45 al 85, 50 al 99.
- **Refino y equipo.** Refino seguro: +5 en armas de nivel 3, +6 en las de nivel 2 y +4 en armaduras. El equipo de los cálculos es el de la plaza, sin cartas (las cartas se midieron aparte).
- **1 contra 1, sin caminar.** El motor no cuenta el área de Impacto de Tyr ni el tiempo entre monstruos: con monstruos juntos, Tyr rinde más que lo medido.
- **Rapidez.** No se sabe si el bot del servidor da prioridad a renovar la Rapidez sobre gastar el SP en Impacto de Tyr. Se midió el caso bueno (se renueva y se cobra) y el malo (sin Rapidez: −17 % a −30 %).
- **Poción Azul.** Las cifras con Poción Azul por encima del tope de la app son una interpolación lineal, no una simulación.
- **Saltos de golpes enteros.** El Archdam (10.000 HP) y el Kaho dan saltos en los abates/hora según si un golpe más los mata (350 contra 296 entre STR 94 y 91). Por eso se eligió entre repartos dentro del 3–5 % del máximo, sin perseguir el último punto.
- **Drops y cartas.** Las cartas caen al 0,005 %: son objetivo de largo plazo. Las piezas de drop van siempre detrás de una alternativa de la plaza o con el mismo rendimiento que ella sin cartas.
