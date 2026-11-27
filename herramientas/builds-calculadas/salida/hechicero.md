# Grupo hechicero: informe

Se entregan dos builds, las dos con `"reemplaza": true`:
- `bruxo-aoe`: «Hechicero — Ventisca / Meteoros (área)»
- `bruxo-jupitel`: «Hechicero — Trueno de Júpiter (objetivo único)»

Validador: `node validar.mjs salida/hechicero.json` da **0 errores y 0 avisos**.

Scripts y resultados: `BUILDS/trabajo-hechicero/`.
- `generar.mjs` arma el JSON.
- `calculos.mjs` hace los cálculos finales (`res-calculos.json`).
- Las comparaciones: `comparar-aoe2.mjs`, `comparar-jt2.mjs`, `comparar-jt3.mjs`, `orden-mago2.mjs`, `comparar-equipo.mjs` (resultados en `res-*.json` y `res-*.txt`).
- `notas-sesion2.txt` resume todo lo medido.

## 0. Para quien integra: la app hoy no usaría la Ventisca

El planificador de la app (`HabilidadesPorMonstruo`, en Roles.kt) elige la habilidad de cada monstruo con un modelo de **un objetivo**. Además, `juego.json` define la Ventisca 10 como **un golpe de 500 % del MATK**.

El motor del juego la cuenta de otra forma: ~10 golpes (4,6 s de duración, uno cada 0,45 s), a todos los monstruos del área.

Comparación con los números de la app:

| Habilidad | MATK por uso | SP |
|---|---|---|
| Lanzas 10 (×1,25 para Hechicero) | 12,5 | 30 |
| Ventisca 10 | 5 | 78 |

Así, la app escogerá Lanzas (y Trueno) para casi todo. La Ira de Thor y los Meteoros tienen el mismo problema.

La build de área está calculada con el motor del juego y con un modelo de área explícito (ver §1). Para que rinda lo que dice:
- el planificador tendría que contar las habilidades de área como área;
- o el jugador tendría que poner la Ventisca a mano en la lista del bot (lo dice el primer «cuidado»).

La build de objetivo único no depende de esto.

## Métrica y supuestos

**Objetivo único.** Se usó `simularSustentado` del motor:
- «1.er min»: abates en 60 s empezando con el SP lleno.
- «hora»: la estimación de una hora del propio motor, que incluye el tramo sin SP. El bot caza horas, así que se eligió por la hora.

Para comparar repartos se usó `comparar-jt2`: la mejor habilidad por monstruo (Trueno o la Lanza del elemento), con 0/5/10 s de búsqueda entre presas. La regeneración de SP también cuenta mientras busca.

**Área.** El motor simula un objetivo, así que se usó un modelo explícito, el mismo de la sesión anterior:
- N monstruos por lanzamiento según la densidad del mapa: ≥200 monstruos → 3; 100–199 → 2.
- Daño por lanzamiento con DEX 1, para contar los 10 golpes completos.
- k = lanzamientos para tumbar al grupo.
- Lanzamientos/min = mín(60/ciclo, (SP máx/60 + SP que vuelve)/costo).
- Margen = segundos para caer con N encima ÷ segundos hasta congelarlos (Ventisca) o tumbarlos. Margen < 1 quiere decir que caes antes.

**Nivel de clase.** Mago job 45 al 40; job 50 hacia el 45 (cambio con los 49 puntos gastados). Hechicero job 15 al 55, 30 al 70, 45 al 85 y 50 al 90+.

**Equipo de las comparaciones.** El de la plaza: Bastón del Superviviente INT, Vembrasa, Tiara, Abrigo, Sobrepeliz y Zapatos. El Cetro en los cálculos de objetivo único y al 40.

**Reglas del motor medidas:**
- Lanzamiento = base × 0,6 × (1 − DEX/130).
- Lanzas Nv ≥4: 2,5 s base y 1,5 s de espera.
- Trueno 10: 7 s base y sin espera.
- Ventisca: 10,5 s + 2 s.
- El SP vuelve sin pociones: 714/min al 55, 851 al 70 y 1.101 al 99, con Recuperación de SP 10.
- Recuperación de SP 10 da +66 % de SP por minuto frente a la 5.

## 1. bruxo-aoe (área)

### Atributos

Se compararon cinco repartos en el mejor mapa denso de cada tramo:
- 55: Campo de Comodo 08
- 70: Laboratorio Biológico 2
- 85 y 99: Núcleo de Juperos

Los repartos (A–F son los nombres de la sesión anterior):
- **F**, el elegido: INT:DEX:VIT = 3:2:0,9, con DEX tope 80 desde el 85.
- **A**: VIT baja.
- **B**: la oficial.
- **C**: el de la app.
- **E**: VIT media.

Abates/min en una hora (y, entre paréntesis, el margen peor):

| nivel | F (elegido) | A | B oficial | C app | E | HP F / C |
|---|---|---|---|---|---|---|
| 40 (Mago) | 18,2 (5,8) | 18,2 (5,4) | 18,1 (6,4) | 18,2 (5,4) | 18,1 (6,6) | 555 / 531 |
| 55 | 18,3 (1,1) | **18,7** (1,2) | 18,1 (1,2) | 18,4 (1,1) | 17,8 (1,3) | 1.678 / 1.620 |
| 70 | **32,7** (1,0) | 32,7 (1,0) | 31,0 (1,0) | 32,7 (1,1) | 31,6 (1,2) | 2.473 / 2.421 |
| 85 | 31,6 (0,6) | 32,2 (0,6) | 31,5 (0,7) | **32,7** (0,7) | 30,4 (0,7) | 3.513 / 3.513 |
| 99 | **37,1** (1,1) | 35,7 (0,6) | 33,8 (1,1) | 37,1 (1,0) | 35,8 (1,1) | 5.311 / 4.757 |

**Qué ganó.** F queda a menos de un 4 % del mejor reparto en cada nivel y llega al 99 con un 12 % más de HP que el de la app. A la oficial le gana un 5 % al 70 y un 10 % al 99.

**Por qué el reparto importa poco aquí.** La Ventisca tumba de un lanzamiento a todos los de esos mapas (k = 1). Por eso el ritmo lo ponen el lanzamiento y el SP:
- al 70 llegan casi juntos al límite: 10,9 lanzamientos/min por tiempo y 11,2 por SP;
- al 99 limita el SP.

**Cómo quedan las fases.** Repartos calculados en los cortes 12/25/40/55/70/85/99. Las cinco últimas coinciden con los niveles medidos. A ningún corte le sobran más de 3 puntos.

`1/1/8/20/14/1` · `1/1/11/32/22/1` · `1/1/15/47/32/1` · `1/1/19/64/42/1` · `1/1/24/80/53/1` · `1/1/29/96/65/1` · `1/1/53/99/80/1`

### Habilidades

**Mago, 49 puntos** (igual en las dos builds; `orden-mago2.mjs`). El orden que gana es Lanzas de Fuego 4 → Recuperación de SP 10 → Fuego 10 → Hielo 10 → Relámpago 10, y después los requisitos:
- Ataque Espiritual 1
- Ráfaga Congelante 1
- Tormenta de Rayos 1
- Llama Reveladora 1
- Petrificar 1
- Ráfaga Congelante hasta 5

Comparación de órdenes (abates/min en una hora en cada punto, nivel / job):

| orden | 14/10 | 18/16 | 22/21 | 26/27 | 30/33 | 35/40 | 40/45 | suma |
|---|---|---|---|---|---|---|---|---|
| **FB4 → SRec10 → FB10 → CB10 → LB10** | **11,9** | 13,3 | 10,0 | 12,8 | 16,6 | 16,8 | 18,2 | **99,6** |
| FB5 → SRec10 → FB10 → LB10 → CB10 | 9,3 | 13,3 | 10,0 | 12,8 | 16,4 | 16,7 | 18,2 | 96,7 |
| oficial (FB5 CB5 LB5 SRec5 FB10 … SRec10) | 4,9 | 4,0 | 5,5 | 7,6 | 9,4 | 9,6 | 18,2 | 59,2 |
| app (CB10 FB10 LB10 … SRec10 al final) | 4,5 | 3,6 | 1,7 | 2,0 | 2,6 | 4,1 | 12,2 | 30,7 |

Por qué gana:
- Con poco SP pesa más la Recuperación que una Lanza alta: al 18, 13,3 contra 4,0.
- Lanzas 4 antes que 5 porque los monstruos del 10–15 caen igual y cuesta 18 SP en vez de 20.
- Hielo antes que Relámpago por los mapas de Fuego del 25–35 (Escorpión, Metaller).

**Hechicero, 49 puntos.** Trueno 3 → Ventisca 10 → Supernova 2 → Lluvia de Meteoros 10 → Trueno 5 → Ira de Thor 10 → Trueno 10 → Columna de Piedra 5 → Furia de la Tierra 2.
- Los Meteoros van antes que la Ira de Thor porque contra Tierra la superan: al 70, contra el Armeyer Dinze (Tierra 3), Meteoros 17.882 y Ventisca 14.043 (mismo personaje del reparto F al 70). Los mapas de Tierra son más que los de Agua.
- La Ira de Thor solo sirve contra Agua. La Ventisca hace 25 % a Agua.

**Los 7 últimos puntos no miden nada en el motor.** Columna de Piedra y Furia de la Tierra quedan muy por debajo de las Lanzas: contra el Tallo de Gusano, 2.245 por uso frente a 3.744 de las Lanzas de Fuego. Las otras opciones son peores:
- Supernova la rechaza el motor: pide Llama Reveladora activa.
- Bola de Agua pide agua.
- Pilar de Fuego da 0 a la mayoría.

Van ahí solo para no dejar puntos sin usar (el validador avisa).

### Equipo y cartas (`comparar-equipo.mjs`, al 70 y al 99)

**Armas.** Al 70 todas las varas dan 32,7. Al 99:

| arma | abates/min | por qué |
|---|---|---|
| Apertura de la Sabiduría | **38,6** | con su efecto devuelve 1.497 SP/min en vez de 1.101 |
| Báculo Esfíngico (2 manos) | 37,8 | cae al 0,03–0,05 % de jefes y quita el escudo |
| Cetro | 37,4 | |
| Báculo Cabalístico (2 manos) | 37,4 | cae al 0,03–0,05 % de jefes y quita el escudo |
| Bastón del Superviviente INT | 37,1 | HP +300 |

- Lo que se compra en la plaza: el Cetro de 25 a 49 y el Bastón del Superviviente INT desde el 50, por su HP para cuando se juntan tres.
- La Apertura de la Sabiduría (Baba Yaga, 0,3 %, Mazmorra de Moscovia F2, abre al 45) es el objetivo desde el 50.

**Supervivencia al 70** (margen peor / promedio):

| pieza o carta | margen |
|---|---|
| base | 1,0 / 1,3 |
| Sapo de Thara (todos los del Laboratorio Biológico 2 son Humanoides) | **1,5 / 1,9** |
| Abrigo de Piel [1] + Quitar | 1,4 / 1,8 |
| Manto Plateado [1] + Quitar o Pupa | 1,3 / 1,7 |
| Raydric | 1,2 / 1,5 |

Al 99, la Raydric sube el margen peor de 1,1 a 1,3.

**Velocidad.** Zerom ×2 da 33,5 contra 32,7 al 70, y 41,5 contra 38,6 el primer minuto al 99.

**Las cartas caen al 0,005 %**: van como objetivos.

### Cálculos finales (`res-calculos.json`)

| nivel | mapa | habilidad | daño por uso | abates/min (1.er min → hora) | margen peor |
|---|---|---|---|---|---|
| 40 | Villa de los Orcs | Lanzas de Fuego 10 | 2.775 | 20 → 18,2 | (cae en 6,4 s si la alcanzan) |
| 55 | Campo de Comodo 08 (N=2) | Ventisca 10 | 12.988 | 19,0 → 18,3 | 1,1 |
| 70 | Laboratorio Biológico 2 (N=3) | Ventisca 10 | 23.381 | 32,7 → 32,7 | 1,0 |
| 85 | Núcleo de Juperos (N=3) | Ventisca 10 / Ira de Thor | 18.758 | 32,5 → 31,6 | **0,6** (Dimik (Agua): dos Iras de Thor) |
| 99 | Núcleo de Juperos (N=3) | Ventisca 10 | 20.631 | 38,6 → 37,1 | 1,1 |

## 2. bruxo-jupitel (objetivo único)

### Atributos

Se compararon seis repartos en mapas de monstruos sueltos:
- 55: Mazmorra de Moscovia F1
- 70: Laboratorio Biológico 2
- 85: Ruinas de Juperos 2
- 99: Calabozo del Clan de Schwarzwald

Los repartos (J1–J5 son los nombres de la sesión anterior):
- **J1**, el elegido: INT:DEX:VIT = 3:2:0,6.
- **J3**: el de la app.
- **J4**: INT = DEX.
- **J5**: más DEX.
- La oficial.
- F, el de la build de área.

Abates/min con 0 / 5 / 10 s de búsqueda por presa:

| nivel | J1 (elegido) | J3 app | oficial | J4 INT=DEX | J5 más DEX | F (área) |
|---|---|---|---|---|---|---|
| 55 | **10,1** / 6,0 / 4,0 | 9,0 / 5,7 / 3,8 | 9,1 / 5,7 / 3,8 | 5,6 / 4,3 / 3,1 | 8,9 / 5,7 / 3,8 | 9,1 / 5,7 / 3,9 |
| 70 | **29,3** / 10,3 / 5,5 | 28,1 / 10,0 / 5,4 | 29,0 / 10,2 / 5,5 | 27,4 / 9,8 / 5,4 | 28,1 / 10,1 / 5,4 | 29,0 / 10,3 / 5,5 |
| 85 | **19,6** / 8,0 / 4,8 | 16,4 / 7,6 / 4,7 | 16,8 / 7,5 / 4,6 | 16,3 / 8,0 / 4,8 | 16,8 / 7,7 / 4,7 | 17,2 / 7,6 / 4,7 |
| 99 | 7,6 / 5,0 / 4,0 | 7,6 / 5,0 / 4,0 | 5,3 / 4,4 / 3,2 | 6,4 / 4,9 / 4,1 | **7,8** / 5,1 / 4,2 | 5,4 / 4,8 / 3,5 |

**Qué ganó.** J1 gana al 55, al 70 y al 85, y al 99 queda a un 3 % de J5.

**El 85 es un punto de corte.** Con INT 98, el Trueno tumba al Venatu (Agua) de un lanzamiento (10.332 de daño contra 9.840 de HP). Con INT 87–92 hacen falta dos.

**Contra la oficial:** +11 % al 55, +17 % al 85 y +43 % al 99.

**Cómo quedan las fases:**

`1/1/5/21/15/1` · `1/1/7/33/23/1` · `1/1/11/49/32/1` · `1/1/14/65/43/1` · `1/1/17/82/54/1` · `1/1/21/98/66/1` · `1/1/29/99/93/1`

### Habilidades

El Mago es el mismo que en la build de área.

**Hechicero.** Trueno 10 primero, luego Ventisca 10 → Supernova 2 → Meteoros 10 → Ira de Thor 10 → Columna 5 → Furia 2.

**El Trueno no siempre gana.** En la caza de una hora, las Lanzas (×1,25, 30 SP) superan al Trueno (×1,10, 47 SP), salvo en los puntos de corte:

| nivel | objetivo | Lanza (1.er min → hora) | Trueno (1.er min → hora) |
|---|---|---|---|
| 55 | Baba Yaga | Relámpago 7,25 → 449/h | 7 → 322/h |
| 70 | Egnigem Cenia | Hielo 22 → 1.319/h | 17 → 704/h |
| 85 | Venatu (Agua) | Relámpago 15,25 → 921/h | **22,75** → 898/h |
| 99 | Zakudan | Hielo 7,5 → 469/h | **13,75** → 353/h |

Por eso la build tiene las tres Lanzas a 10 y el Trueno a 10: la app elige por monstruo la que más rinde por SP.

### Equipo y cartas

Al 70 (abates/min con 0 s de búsqueda):

| pieza o carta | abates/min |
|---|---|
| base | 29,3 |
| Carta Sohee | **31,5** |
| Apertura de la Sabiduría | 31,4 |
| Verit | 30,4 |

Al 99:

| pieza o carta | abates/min |
|---|---|
| base | 7,6 |
| Cabalístico o Esfíngico | 8,0 (no compensan) |
| Zerom ×2 | 7,9 |
| Sauce Anciano | 7,9 |
| Bastón sin INT | 6,5 (se pierde el corte) |

El arma de tienda es el Cetro (90.000 z, INT +3, 1 ranura). Desde el 50, la Apertura es el objetivo.

### Cálculos finales

| nivel | objetivo | habilidad | daño por uso | abates/min (1.er min → hora) | % del HP por golpe recibido |
|---|---|---|---|---|---|
| 40 | Señora Orc | Lanzas de Fuego 10 | 2.815 | 20 → 18,2 | 14,0 % |
| 55 | Baba Yaga | Relámpago 10 | 2.300 | 7,25 → 7,5 | 12,5 % |
| 70 | Egnigem Cenia | Lanzas de Hielo 10 | 7.076 | 22 → 22,0 | 4,0 % |
| 85 | Venatu (Agua) | Trueno de Júpiter 10 | 10.332 | 22,75 → 15,0 | 19,6 % |
| 99 | Zakudan | Lanzas de Hielo 10 | 4.468 | 7,5 → 7,8 | 5,0 % |

## 3. Equipo por fases (las dos builds)

| fase | niveles | piezas | origen |
|---|---|---|---|
| Aprendiz | 1–11 | Bastón, Vembrasa, Sombrero, Roupa de Bajo, Capucha, Sandalias, Broche | todo de la plaza menos el Broche (objetivo) |
| Mago | 12–24 | Báculo, Tiara, Sobrepeliz, Zapatos; Rosario desde el 20 | la plaza |
| Mago avanzado | 25–49 | Cetro, Abrigo, Cinturón ×2 para Zerom | la plaza |
| Hechicero | 50–70 | objetivos: Apertura de la Sabiduría, Abrigo de Piel [1] (Armeyer Dinze, en el mismo Laboratorio Biológico 2), Vembrasa [1], Capucha [1], Sandalias [1] | drops; la tienda queda de respaldo |
| Final | 71–99 | además: Botas de Vidar; en la build de área Yelmo y Armadura de Goibne, en la de objetivo único la Diadema de Fricca | drops de jefes del Covil dos Chefes III y del Templo de Odín, como alternativas |

En las fases tempranas, cada pieza lleva alternativas que se compran en la plaza.

## Lo que no se pudo simular

- **Cuántos monstruos entran en cada Ventisca.** N se puso por la densidad del mapa (3/2), no medido. El motor pelea 1 contra 1 y sin caminar.
- **El tiempo entre presas.** Se cubrió con 0/5/10 s de búsqueda en la de objetivo único.
- **Las habilidades de control.** La congelación de la Ventisca se usa solo en el margen (lanzamiento + 1,35 s hasta congelar). Ráfaga Congelante, Pantano y Barrera de Hielo no entran en el motor.
- **Concentrar y Llama Reveladora.** No hay buffs propios que mantener; Supernova pediría Llama Reveladora activa y por eso no se usa.
- **Cuándo cambia la app de mapa.** La build da las cifras para mapas concretos. En el 85 de área (Núcleo de Juperos) el margen 0,6 frente al Dimik (Agua) es el riesgo principal: queda en los «cuidados».
