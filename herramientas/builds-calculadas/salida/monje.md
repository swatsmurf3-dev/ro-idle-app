# Grupo monje: informe

Se entrega **`monge-combo`** (`"reemplaza": true`, el mismo id que tiene la app). No se agregó una segunda build (ver «Palma Asura» al final).

Validador: `node validar.mjs salida/monje.json` → **0 errores, 0 avisos**.

Scripts y resultados en `BUILDS/trabajo-monje/`. `generar.mjs` arma el JSON a partir de `fases-monje.json` y `calculos-*.json`. Las comparaciones:
- `orden2.mjs`, `atributos2.mjs`, `calculos.mjs`, `mazas.mjs` y `capa.mjs`;
- con salida en `res-orden2.txt`, `res-atr-{25,40,55,70,85,99}.txt`, `res-calculos-*.txt`, `res-mazas.txt` y `res-capa.txt`;
- el resumen de decisiones, en `res-decisiones-sesion2.txt`.

Lo de ayer (`res-armas.txt`, `res-cartas-arma.txt`, `res-grid*.txt`, `res-orden.txt`, `res-sobrantes.txt`) se usó como punto de partida y no se repitió.

## Métrica
El daño del monje es una cadena: Combo Triple (sale solo del golpe normal) → Combo Cuádruple → El Último Dragón. El simulador del juego solo admite una habilidad. Por eso se usó una copia del motor (`parchear-motor2.mjs` → `motor-rot2.mjs`) con el mismo código de combate y cuatro cambios:
- la lista de prioridad del bot acepta varias habilidades (apoyo y ataque, como las recorre la IA del motor);
- cazas largas;
- una función que corre la misma simulación sostenida en ventanas de 10 minutos;
- **la reserva de SP de la app** (`Roles.kt`, `reservarSp`). Con Curar en el apoyo, la app pausa los ataques al 20 % de SP y los reanuda al 45 %; los buffs y la cura siguen.

Se mide la caza del minuto 2 al 10 (el SP inicial ya se gastó), con 3 semillas y Bendición y Aumentar Agilidad en el bot. Hay tres escenarios:
- **app**: SP natural con la reserva. Es la métrica principal: lo que se sostiene horas.
- **app hoy**: lo mismo sin El Último Dragón en la lista, que es lo que arma la app hoy (ver hallazgo 2).
- **azul**: con Poción Azul al 30 % de SP. Es el techo si la app comprara pociones sin límite.

Supervivencia: el simulador del juego con el monstruo pegando, 60 s y 4 semillas, bebiendo poción de HP al 50 % (Amarilla para el Acólito, Blanca para el Monje). Se cuentan las caídas, el % del HP por golpe, las pociones por minuto y el HP perdido por abate.

## 1. Hallazgos clave
1. **Sin la reserva, el combo se come el SP de los buffs** (`res-reserva.txt`, nivel 85 contra el Agressor). Con el bot del motor tal cual:
   - sale el Combo Cuádruple 4 veces por minuto;
   - Bendición y Aumentar Agilidad no se vuelven a lanzar;
   - El Último Dragón no sale nunca;
   - resultado: 11,3 abates/min.

   Con la reserva de la app, Cuádruple 2,5/min + Final 2,4/min y los buffs se sostienen: 12,8 abates/min. Sin combos, 11,8.
2. **La app hoy no pone El Último Dragón en el bot.** `HabilidadesPorMonstruo.permitida` (Roles.kt) descarta los combos que no nacen del golpe normal, y El Último Dragón nace del Combo Cuádruple. Sin él:
   - con SP natural se pierde poco: 26,0 contra 26,9 abates/min al 86, y 21,9 contra 22,5 al 99;
   - con Poción Azul se pierde un tercio: 18,5 contra 27,1 al 85.

   **Sugerencia para quien integre:** meter `MO_COMBOFINISH` en la lista general justo después de `MO_CHAINCOMBO`. `AvisosDelBot.noSale` ya sabe que sale si el anterior está en la lista.
3. **Furia Interior queda fuera.** En este juego corta la regeneración natural de SP mientras dura (descripción de la habilidad), y la app la pondría en el apoyo. Al 86 (`res-calculos-furia.txt`) baja de 26,9 a 24,2 abates/min (−10 %); con Poción Azul queda igual (58,5 contra 58,8). La oficial con Furia en el bot no llega a usar el combo con SP natural.
4. **El Combo Triple es el motor.** No gasta SP y sale ~55–60 veces por minuto. Al 62, Combo Triple 6 mata 28,9 abates/min y Combo Triple 1 con Puños de Hierro 10 solo 19,2.
5. **Otros descartes:**
   - Meditação solo regenera sentado y el bot no se sienta.
   - Angelus dura 30 s por nivel: gasto de SP fijo para un +5 % de DEF de VIT.
   - Impacto Psíquico ya restaba ayer en el bot (`res-sobrantes.txt`).

## 2. Atributos
Σ = suma de abates/min contra 3 objetivos (escenario app; azul cuando hay combos). Equipo de la plaza: Solideo, Manto Sagrado (Abrigo en el Acólito), Broquel, Sobrepeliz y Zapatos.

**40, Acólito job 42, Atordoador +5** (contra Munak, Bongun y Zenorc; aguante contra el Zenorc):

| reparto | Σ | aguante Zenorc |
|---|---|---|
| 39/30/1/1/30/1 | **16,7** | cae 1 de 4 · 18,7 % por golpe · 17,3 pociones/min |
| 40/30/10/1/25/1 | 16,2 (97 %) | 0 de 4 · 15,9 % · 15,3 |
| 38/20/20/1/30/1 | 15,9 (95 %) | 0 de 4 · 13,5 % · 12,8 |

Con VIT 1 se cae, así que se pone VIT 10. Al 25 manda FUE/DES: 25/10/1/1/30 da 52,4 y la VIT 10 cuesta un 5 %.

**55, Monje job 15, Puño +5, sin Combo Triple aún** (contra Orc Arqueiro, Les y Grand Orc):

| reparto | Σ | Grand Orc pegando |
|---|---|---|
| 57/40/10/1/30/1 | **14,5** | 0 caídas · 12,4 % · 15,3 Pociones Blancas/min |
| 57/30/10/1/40/1 | 14,1 (97 %) | 18 /min |
| 60/30/20/1/30/1 | 13,8 (95 %) | 15 /min |
| 57/30/25/1/30/1 | 13,7 (94 %) | 13,5 /min |

El Raydric la tumba al 55 con cualquier reparto (3–4 de 4).

**70, job 30, Combo Triple 10 sin combos** (48 repartos contra Vanberk, Raydric y Grand Orc):

| reparto | Σ | Raydric pegando |
|---|---|---|
| 84/40/10/1/30/1 | **40,1** | 19,5 Pociones Blancas/min |
| 77/50/10/1/30/1 | 38,5 (96 %) | 16,5 /min |
| 64/60/10/1/40/1 | 38,1 (95 %) | 7 /min |
| 84/30/25/1/30/1 | 38,0 (95 %) | 26 /min |

El Laboratorio Biológico 2 (Egnigem Cenia, Kavach Icarus) la tumba en 3–4 de 4 corridas con todos los repartos.

**85, job 45, con combos** (27 repartos contra Agressor, Solidificador y Kavach Icarus):

| reparto | app Σ | azul Σ | Agressor pegando |
|---|---|---|---|
| 94/60/10/15/30/1 | **42,0** | 82,0 (95 %) | cae 3 de 4 · 11,5 /min |
| 97/60/10/1/30/1 | 41,0 (98 %) | 82,2 | cae 3 de 4 |
| 86/75/10/1/30/1 | 39,4 (94 %) | **86,0** | cae 1 de 4 · 9 /min (Kavach: 17,5 contra 32) |
| 90/60/25/15/30/1 | 39,0 (93 %) | 79,5 | cae 3 de 4 |
| 96/45/40/1/30/1 | 38,9 (93 %) | 75,2 | cae 3 de 4 |

La VIT no evita las caídas contra el Agressor; la AGI sí las baja. La fase usa **88/70/10/15/32/1** al 86, entre los dos mejores.

**99, job 50** (contra Zakudam, Hell Apocalypse y Medusa):

| reparto | app Σ | azul Σ |
|---|---|---|
| **99/80/10/15/45/1** | **22,5** | **50,2** |
| 99/70/18/15/55/1 | 22,2 | 48,5 |
| 99/80/26/15/35/1 | 21,9 | 48,2 |
| 99/70/44/15/35/1 | 20,8 | 45,6 |

Ninguno cae.

**Fases** (`res-fases.txt`, a ningún corte le sobran más de 3 puntos):

| niveles | FUE/AGI/VIT/INT/DES/SOR |
|---|---|
| 1–12 | 23/1/1/1/15/1 |
| 13–25 | 26/16/1/1/24/1 |
| 26–45 | 49/30/10/1/25/1 |
| 46–58 | 61/42/10/1/31/1 |
| 59–72 | 75/58/10/1/31/1 |
| 73–86 | 88/70/10/15/32/1 |
| 87–99 | 99/80/10/15/45/1 |

## 3. Habilidades
- **Acólito (49):** Protección Divina 5 › Bendición 10 › Curar 3 › Aumentar Agilidad 10 › Protección Divina 10 › Flagelo del Mal 10 › Curar 9. Bendición antes que Aumentar Agilidad da **+18 %** al 20: 64,2 contra 54,2 con el orden oficial (`res-calculos-acolito.txt`).
- **Monje (49):** Puños de Hierro 5 › Esferas 5 › Pétalos 5 › **Combo Triple 10** › Puños de Hierro 10 › Combo Cuádruple 5 › El Último Dragón 5 › Pétalos 10 › Curar 10 › Medicar 1 › Revelación 1 › Teletransporte 1.

`res-orden2.txt`, con la reserva:

| job (puntos) | orden | app Σ | app sin Final | azul Σ |
|---|---|---|---|---|
| 22 (21) | Triple 6 | **28,9** | — | 28,9 |
| | Triple 5 + Cuádruple 1 | 25,9 | — | 36,2 |
| | Puños 10 + Triple 1 | 19,2 | — | 19,2 |
| 30 (29) | **Puños 9 + Triple 10** (el de la build) | **38,0** | 38,0 | 38,0 |
| | Triple 10 + Cuádruple 4 | 36,3 | 36,3 | 54,5 |
| | Triple 10 + Cuádruple 3 + Final 1 | 35,9 | 35,6 | 59,6 |
| | Triple 5 + Cuádruple 5 + Final 4 (como la oficial) | 26,5 | 27,2 | 67,7 |
| 40 (39) | **Puños 10 + Triple 10 + Cuádruple 5 + Final 4** (el de la build) | **32,0** | 31,3 | 65,9 |
| | Puños 5 + Pétalos 9 + Triple 10 + Cuádruple 5 + Final 5 | 31,1 | 30,7 | 67,2 |
| | Puños 10 + Pétalos 9 + Triple 10 + Cuádruple 5 | 31,6 | 31,6 | 52,9 |

Con SP natural, los combos antes de Puños de Hierro 10 cuestan un 4–10 % entre el job 22 y el 30; con Poción Azul ganan. Se eligió lo que se sostiene sin pociones, y los combos llegan del job 31 al 40.

Los 4 puntos que sobran del Monje:
- Curar 10 y Medicar van al apoyo: Curar con gatillo de HP es lo que activa la reserva.
- Revelación y Teletransporte no los usa el bot (la app nunca pone Revelación). Se gastan para no dejar puntos libres sin efecto en la caza.

## 4. Equipo y cartas (motor)
**Armas al 86** (88/70/10/15/32, job 46; contra Zakudam, Agressor y Solidificador; `res-calculos-armas.txt`):

| arma | app Σ | azul Σ |
|---|---|---|
| Puño de Magma +4 (Golem de Lava, abre al 79) | 29,9 (111 %) | 62,7 (107 %) |
| Dedos Afilados +5 con Carta Hidra | **29,6 (110 %)** | **64,0 (109 %)** |
| Dedos Afilados +5 con Esqueleto Obrero | 29,3 (109 %) | 61,9 (106 %) |
| Garra de Hatii +4 (cae de un MVP) | 28,5 (106 %) | 61,4 (105 %) |
| Puño +5 | 26,9 (100 %) | 58,5 (100 %) |
| Dedos Afilados +5 sin carta | 26,4 (98 %) | 57,9 (99 %) |
| Garra +5 (solo en Einbroch) | 26,2 (97 %) | 57,6 (98 %) |
| Atordoador +5 (maza: sin Puños de Hierro) | 26,0 (97 %) | 53,2 (91 %) |
| Soco Inglés +6 | 24,8 (92 %) | 54,6 (93 %) |

El Puño de Magma gana solo por el Solidificador, que es de Tierra (12,2 contra 8,3 abates/min). En la fase final la primera arma es Dedos Afilados (para la Hidra) y le sigue el Puño; antes del 71 va primero el Puño, que no depende de una carta.

**Mazas del Acólito al 40** (`res-mazas.txt`):

| maza | Σ |
|---|---|
| Atordoador +5 | **16,2** |
| Maza de Guerra +5 con Andre | 16,1 |
| Mangual Pesado +6 con 2 Andre | 15,8 |
| Maza Espada +5 | 15,4 |
| Mangual Pesado +6 | 12,9 |
| Maza +7 | 10,8 |

**Cartas de defensa al 86** (`res-calculos-cartas.txt`, % del HP por golpe del Agressor y pociones por minuto):

| equipo | Agressor | Kavach Icarus |
|---|---|---|
| plaza sin cartas | cae 1 de 4 · 12,8 % · 9,3 | 17,3 |
| Broquel [1] + Sapo de Thara | 8,9 % · 5,3 | 10,5 |
| Sobrepeliz [1] + Raydric | 10,2 % · 7 | 13,5 |
| Manto Sagrado [1] + PecoPeco | 11,6 % · 9 | 16,5 |
| Zapatos [1] + Matyr | 11,4 % · 8 | 15,8 |
| las cuatro | **0 caídas · 5,8 % · 4** | **6,3** |

Con las cuatro cartas, la Sobrepeliz del Halcón (FLEE +15) baja aún más las pociones: Agressor de 4 a 0/min, Kavach de 6,3 a 1/min (`res-capa.txt`). Por eso va primera en la capa de la fase final.

Las cartas de arma se compararon ayer al 70 (`res-cartas-arma.txt`): Hidra contra Humanoides (Orcos, Raydric, Vanberk, Agressor, Zakudam) y Esqueleto Obrero contra los medianos.

Lo que vende la plaza y la Monje puede usar:
- Solideo (DEF 4), Manto Sagrado (DEF 6, DEF mágica 5) o Abrigo, Broquel y Sobrepeliz;
- Zapatos: las Botas no las usa la Monje;
- Cinturón con ranura para la Louva-a-Dios (FUE +3);
- Puño y Dedos Afilados.

La fase de Aprendiz (1–9) usa equipo del Aprendiz (Cuchillo, Bandana, Jubón) para que ninguna pieza pida más nivel que el inicio de su fase.

## 5. Contra la oficial y la de la app
Mismo equipo de la plaza y mismos objetivos. La oficial va con sus marcos interpolados y su orden: combos antes de Puños de Hierro 10, y Absorber + Furia 5 + Pétalos 8 con la Furia en el apoyo del bot.

| nivel | build | atributos | app Σ | azul Σ | HP / FLEE | aguante |
|---|---|---|---|---|---|---|
| 45 | calculada | 49/30/10/1/25/1 | **17,2** | 17,2 | 761 / 99 | Zenorc: 0 caídas, 12,3 Amarillas/min |
| | oficial | 42/32/22/6/18/1 | 15,6 | 15,6 | 842 / 101 | 0 caídas, 9,5 /min |
| 58 | calculada | 61/42/10/1/31/1 | **32,2** | 32,2 | 2.168 / 139 | Grand Orc: 0 caídas, 13 Blancas/min |
| | oficial | 52/39/29/9/26/1 | 28,0 | 28,0 | 2.540 / 136 | 0 caídas, 9,5 /min |
| 72 | calculada | 75/58/10/1/31/1 | **36,9** | 47,3 | 3.244 / 178 | Raydric: 0 caídas, 5,5 /min |
| | oficial | 64/46/36/16/35/1 | 32,6 | **58,1** | 3.990 / 166 | 0 caídas, 9,5 /min |
| 86 | calculada | 88/70/10/15/32/1 | **26,9** (hoy 26,0) | **58,5** | 4.599 / 221 | Agressor: 1 de 4, 9,3 /min |
| | oficial | 78/53/43/23/43/1 | 21,2 | 50,6 | 5.907 / 196 | Agressor: 3 de 4 |
| 99 | calculada | 99/80/10/15/45/1 | **22,5** (hoy 21,9) | **50,2** | 5.958 / 250 | Hell Apocalypse: 0 caídas, 1,8 /min |
| | oficial | 90/60/50/30/50/1 | 18,1 | 42,2 | 8.013 / 227 | 0 caídas, 4,8 /min |
| | app hoy | 82/82/32/10/56/1 | 19,4 | 46,6 | 7.089 / 244 | 0 caídas, 1 /min |

Con SP natural la calculada gana en todos los cortes, de +10 % a +27 %. Con Poción Azul gana al 86 y al 99 (+16–19 %). Al 72 con azul gana la oficial (+23 %), porque ya tiene Cuádruple 5 y Final 1 cuando la calculada recién tiene Cuádruple 1. Es el costo de no depender de las pociones.

Al 99, la de la app hoy con nuestras habilidades (sin Furia ni Angelus) sube de 19,4 a 20,6. El resto de la diferencia con nuestros 22,5 es el reparto: su DES 56 y su VIT 32 son FUE que falta.

## Supuestos y lo que no se simuló
- **Nivel de clase:**
  - Acólito: job 19 al 20, 24 al 25, 42 al 40 y 50 al 45 (cambio de clase con los 49 puntos gastados).
  - Monje: job 15 al 55, 18 al 58, 30 al 70, 32 al 72, 40 al 80, 45–46 al 85–86 y 50 al 90+.
- **Refino seguro:** +5 en armas de nivel 3, +6 en el Mangual (nivel 2), +7 en la Maza (nivel 1) y +4 en las de nivel 4. Armaduras +0 de tienda.
- **Curar en el apoyo** se modela solo por la reserva de SP que activa; la cura en sí no entra (la supervivencia se mide con pociones).
- **Límites del motor:** pelea 1 contra 1 y sin caminar, así que no mide el tiempo entre monstruos ni el botín. La columna «azul» supone pociones sin límite; la app compra hasta 200 por viaje, que con 14–15 por minuto duran ~14 min.
- **El Último Dragón** depende del cambio en la app que se describe en el hallazgo 2.
- **Los mapas** los elige la app. Para ella quedan como datos los que tumban a la build (Laboratorio Biológico 2 al 70, Raydric al 55, Agressor sin cartas al 86) y los que rinden (Les al 49–60, Grand Orc y Vanberk al 61–75, Medusa y Zakudam al 86+).
- **Palma Asura (`monge-…` nueva):** no se agregó. Ayer quedó solo la sonda (`sonda-asura.mjs`), sin resultados, y hoy se priorizó cerrar `monge-combo`. Por diseño, Asura gasta todo el SP y 5 esferas, con 2–4 s de conjuración. La reserva de la app la dejaría salir solo con el SP sobre el 45 % y después la pausaría, así que no promete caza sostenida, pero no está medido.
