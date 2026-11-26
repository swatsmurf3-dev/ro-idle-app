# Grupo bardo-bailarina: informe

Por un cambio de alcance se entrega **solo `bardo-suporte`** (`"reemplaza": true`). Las otras tres (`bardo-aspd`, `odalisca-suporte`, `odalisca-battle`) no van en el JSON; abajo quedan las notas ya medidas por si se retoman.

Validador: `node validar.mjs salida/bardo-bailarina.json`: **0 errores, 1 aviso**. El aviso dice que el Arco Compuesto pide nivel 4 y la fase «Inicio» empieza en el 1. Se queda: todos los arcos piden nivel 4 o más, y hasta el ~10 el personaje es Aprendiz y no puede usar arco.

Scripts: `BUILDS/trabajo-bardo-bailarina/` (`generar.mjs` arma el JSON; `comparar.mjs`, `bardo-ms-nivel.mjs`, `bardo-sup-grade.mjs`, `sobrev-grade.mjs`, `armas.mjs`, `arq-orden2.mjs` son las comparaciones).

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
