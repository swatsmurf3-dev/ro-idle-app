# Grupo sacerdote: informe

Seis builds, todas con `"reemplaza": true` y el mismo id que tienen hoy en la app: `sacerdote-suporte`, `sacerdote-tu`, `sacerdote-magnus`, `sacerdote-batalha`, `sacerdote-critico` y `sacerdote-fastcast`.

Validador: `node validar.mjs salida/sacerdote.json` da **0 errores y 2 avisos**. Los dos avisos dicen lo mismo: en la fase de equipo «Acólito» (1–26) de `sacerdote-batalha` y `sacerdote-critico`, el Mangual Pesado se usa desde el nivel 14. Se quedan así. Ninguna maza se puede usar desde el nivel 1: la Clava y la Maza piden el 2 y el Mangual Pesado el 14. Además, hasta el ~10 el personaje es Aprendiz. Las alternativas de esa pieza son Maza y Clava, y la app toma la primera que pueda usar.

Scripts y resultados en `BUILDS/trabajo-sacerdote/`. Las fases salen de `calculos.mjs` y el JSON de `generar.mjs`, con `ordenes.mjs` (habilidades) y `equipo.mjs`. Las comparaciones son `c-apoyo-final.mjs`, `c-tu2.mjs`, `c-batalla.mjs` y, de la sesión anterior, `c-sup-atr`, `c-exo-atr`, `c-exo-surv`, `t-exo-*`, `t-bat-armas`, `t-cartas-def` y `t-kyrie`. Las salidas están en `res-*.txt` y `res-calculos.json`. El estado y las decisiones están en `estado.txt`.

## Métrica
- **Daño**: `simularSustentado` del motor. «ab/min» son los abates por minuto de una hora: es la estimación del propio motor cuando el SP no alcanza, y si el SP sobra coincide con el primer minuto. Para pelear cuerpo a cuerpo es el golpe normal, que no gasta SP.
- **Supervivencia**: corridas con el monstruo pegando y Poción Amarilla (antes del 70) o Blanca al 50 % de HP. Se cuentan las «caídas», corridas de 4 semillas por monstruo en las que muere, y las pociones por minuto. En los apoyos se mide además en cuántos segundos cae si un monstruo la elige y no se cura.
- **Apoyo** (`apoyo.mjs`, con las fórmulas del motor): un grupo de 4 (ella, un tanque, uno cuerpo a cuerpo y uno a distancia), con la lista que arma la app. Bendición ×4 y Aumentar Agilidad ×3, cada 240 s. Angelus, Magnificat y Gloria al grupo. Impositio ×2 cada 60 s. Kyrie al tanque cada 15 s. Al SP que recupera (natural, doblado por Magnificat, más Aumentar Recuperación de SP, que en este juego da el doble) se le resta el de los buffs, y lo que queda va a Curar 10. El tiempo del bot es la conjuración ×0,6 del servidor ×0,7 del Sacerdote, con al menos 1 s por habilidad. **HPS** es la curación sostenida en HP/s. Comprobado contra el motor: la fórmula de Curar, `floor((BaseLv+INT)/8)·(4+8·nv)`, y la conjuración ×0,42 (`t-cast.mjs`).
- **Lo que el motor no hace como dicen las guías**: no aplica ningún «golpe básico ×10» al Sacerdote. Con los mismos atributos y la misma maza pega igual que el Acólito (`res-prueba4.txt`). Por eso todo se citó con los números del motor.

## 1. sacerdote-suporte (apoyo puro)
**Lo que pesa**: en grupo el bot no se queda sin tiempo. Ocupa 22–26 s de cada minuto en buffs. Lo que se acaba es el SP.

| nivel | reparto | atributos | HPS | SP/min | HP | cae (s) |
|---|---|---|---|---|---|---|
| 70 | **elegido (INT/VIT, DEX 30)** | 1/1/53/77/30/1 | **479** | 1.002 | 3.798 | 10,8 / 5,0 |
| | INT/VIT, DEX 10 | 1/1/58/81/10/1 | 508 | 1.044 | 3.911 | 11,4 / 5,2 |
| | VIT/INT | 1/1/65/70/25/1 | 445 | 987 | 4.069 | 12,0 / 5,5 |
| | INT/DEX 55 | 1/1/30/76/55/1 | 479 | 1.002 | 3.279 | 8,9 / 4,4 |
| | build anterior de la app | 1/1/59/73/30/1 | 211 | 615 | 3.933 | 11,4 / 5,2 |
| 85 | **elegido** | 1/1/65/95/30/1 | **704** | 1.203 | 5.758 | 7,8 / 24,3 |
| | DEX 10 | 1/1/70/98/10/1 | 746 | 1.218 | 5.919 | 8,6 / 25,1 |
| | anterior | 1/1/71/88/37/1 | 304 | 828 | 5.951 | 8,3 / 25,4 |
| 99 | **elegido** | 1/1/88/99/40/1 | **872** | 1.323 | 8.510 | 28,4 / 54,3 |
| | anterior | 1/1/80/99/40/1 (sobran 79 puntos) | 794 | 1.323 | 8.169 | 27,1 / 50,8 |

«cae» son los segundos hasta caer si la elige un monstruo sin curarse: Dullahan / Kavach Icarus al 70, Kavach / Zumbi Dilacerado al 85 y Zakudam / Necromante al 99. Para todos se usó el mismo Bastón del Superviviente y el equipo de la plaza (`res-c-apoyo-final.txt`).

- **El orden de habilidades es lo que más cambia**: +127 % de curación al 70 y +132 % al 85. La anterior tenía Recuperación de SP 4 y Santuario 7 al 70. Santuario la app no lo usa sola, porque cree que gasta una Gema Azul. También tenía Gloria 1, que cuesta 120 SP/min de mantenimiento contra 40 de Gloria 5, y Lex Divina y Lex Aeterna, que un apoyo puro en grupo nunca lanza.
- **INT sobre VIT**: el reparto VIT/INT cura un 12 % menos y solo aguanta medio segundo más.
- **DEX 30–40 en vez de 10** cuesta un 6 % de curación entre el 70 y el 85 y nada al 99. Se eligió por el acompañante.
- **Compatibilidad con SWATSKN (nivel 65)**:
  - El Acólito es idéntico a la build anterior: Curar 10, Protección Divina 5, Bendición 10, Aumentar Agilidad 10, Angelus 4, Revelación, Medicar, Aqua Benedicta, Teletransporte 2, Portal 4 y Pneuma.
  - En Sacerdote la lista empieza igual (Recuperación de SP 4, Recuperar Estado, Magnificat 5, Kyrie 4, Impositio 3) y luego sube Recuperación de SP 10, Kyrie 10, Resurrección 4, Gloria 5, Impositio 5, Angelus 10 y Suffragium 3.
  - Si ya gastó 7 puntos en Santuario, al final le faltarán los 7 últimos (Suffragium 3 y 4 niveles de Angelus).
  - Sus atributos de hoy (VIT 47–59, INT 57–73, DEX 25–30) no superan las metas nuevas salvo, quizá, unos pocos de VIT sobre la fase 56–70 (VIT 53). Esos se absorben en la fase 71–85 (VIT 65). No pierde puntos.
- **Sola**: la app la manda a la Praça de Zeny. Con el bastón mata 62–64 Porings por minuto según el motor, sin contar lo que camina.

## 2. sacerdote-fastcast (apoyo de lanzamiento rápido)
La anterior no curaba casi nada (5, 17, 90 y 357 HP/s al 55, 70, 85 y 99): Escudo Mágico 7 y Santuario 7, que la app no usa, y Recuperación de SP 3. La nueva es un apoyo que **en grupo cura y da buffs** (la app no la deja atacar) y que **sola caza con Magnus 10**, para no pegarle a Porings. Para eso se recorre el camino del Magnus (26 puntos), con Magnificat 5, Kyrie 8 al tanque y Recuperación de SP 4.

| nivel | reparto | HPS | Magnus sola (ab/min) | HP | cae (s) |
|---|---|---|---|---|---|
| 85 | **elegido (INT 90 / DEX 68 / VIT 37)** | 404 | 10,7 / 9,6 | 4.859 | 6,7 / 21,6 |
| | INT 88 / DEX 79 / VIT 20 | 387 | 10,6 / 10,4 | 4.313 | 5,7 / 19,4 |
| 99 | **elegido (INT 99 / DEX 76 / VIT 58)** | 510 | 6,2 / 6,5 | 7.234 | 24,1 / 48,0 |
| | INT 99 / DEX 92 / VIT 31 | 510 | 6,6 / 6,8 | 6.085 | 19,7 / 39,8 |

La tabla usa el mismo bastón para todos los repartos, los objetivos de Magnus son Zumbi Dilacerado y Druida Maligno al 85 y Necromante y Banshee al 99, y cae ante Kavach o Zakudam y el Zumbi o el Necromante. Con el Cetro de la build, al 99 sostiene 529 HP/s, el 61 % de la de apoyo puro, y mata 6,5/min a la Banshee y 9,4 al Massacre con Magnus.
- DEX 76 más Bendición más el bono de clase dan 90 de DEX. Con eso el Magnus conjura en 1,3 s, contra 4,2 s con DEX 1. La DEX 92 solo añade un 5 % de abates y pierde 1.150 de HP.
- Hasta el ~73 no hay Magnus, y sola caza con Curar a los muertos vivientes: 5,8/min al 55 y 4,1–5,5 al 70.

## 3. sacerdote-magnus (exorcista)
Se partió de lo que midió la sesión anterior y se completó la supervivencia (`res-c-exo-atr.txt`, `res-c-exo-surv-85/99.txt`, `res-t-exo-*.txt`).

| nivel | reparto (con Magnus 10) | ab/min en 5 mapas | mapas sin caer (sin poción) |
|---|---|---|---|
| 85 | **INT 85 / DEX 60 / VIT 56** | 19,9 · 10,2 · 19,6 · 20,1 · 14,6 | **2** |
| | INT 85 / DEX 70 / VIT 44 | 18 · 9,6 · 18,4 · 18,9 · 15,3 | 0 |
| | INT 85 / DEX 80 / VIT 25 | 19,5 · 9,9 · 18,9 · 19,6 · 17,3 | 0 |
| 99 | **INT 99 / DEX 60 / VIT 72** | 20 · 14,7 · 20 · 19,7 · 20 | **4** |
| | INT 99 / DEX 80 / VIT 53 | 19 · 14,6 · 19,1 · 19,1 · 19 | 3 |
| | INT 99 / DEX 90 / VIT 41 | 20,2 · 13,7 · 20 · 20,3 · 20 | 2 |

Los cinco mapas tienen Alma Penada, Druida Maligno, Zumbi Prisionero, Dullahan y Mascarado. Dullahan la tumba con todos los repartos.

- **Orden**: Magnificat 5 y Recuperación de SP 7 antes del camino. Sumando los abates del 50 al 85 da 95,9, contra 92,5 si va directo a Magnus (+4 %). Antes de Magnus caza con Curar, que pega el 100 % de la cura a los muertos vivientes: 9 ab/min sostenidos al 55. Magnus 1 llega a los 35 puntos de Sacerdote, hacia el 76.
- **Armas al 78 y al 99** (`res-t-exo-armas.txt`): Princípios de la Magia rinde un +1–4 % sobre el Cetro, y el Bastón del Superviviente queda igual que el Cetro (±2 %). La Cruz Divina (dos manos, cae al 89+) es la mejor al 99: +2 % sobre el Cetro, y cae en 2 de 16 corridas contra 4. Queda como alternativa del arma en la fase final.
- La **Carta Fen** (la conjuración no se interrumpe, +25 % de conjuración) resta un 5–12 % de abates, porque en el motor el Magnus no se cortó ninguna vez (`res-t-checks.txt`). Queda fuera.
- **Con la build final** (`res-calculos.json`), al 85 mata 10,7 ab/min de media (Zumbi Dilacerado, Druida Maligno, Loli Ruri), con Poción Blanca y sin caer. Al 99 mata 7,6 ab/min (Banshee, Massacre, Necromante), pero la Banshee la tumba en 4 de 4 corridas y el Massacre en 2 de 4. Es un aviso en `cuidados`, porque el motor no cuenta el Curar que el bot se echa a sí mismo.

## 4. sacerdote-tu (Esconjurar)
**La caza sostenida del motor no sirve con Esconjurar.** Tras el primer exorcismo se traba: 2 usos por minuto, «157 millones» de daño y 1 abate por minuto en todas las corridas (`res-c-tu.txt`, `sonda-tu.mjs`). Por eso se calculó con las fórmulas del propio motor (`c-tu2.mjs`):
- La probabilidad por uso es `(20·nv + BaseLv + INT + SUERTE + 200 − 200·HP/HPmáx)/1000`, con tope 70 %.
- El fallo hace `BaseLv + INT + 10·nv` de daño, y se lleva la cuenta del HP que bajan los fallos.
- El ciclo por uso sale de `simularSkill`.
- El **Necromante es inmune** (`StatusImmune` en los datos del motor): nunca se exorciza.

| nivel | reparto | probabilidad | ab/min (Zumbi Dilacerado · Massacre) | HP | HPS de grupo |
|---|---|---|---|---|---|
| 85 | **INT 90 / SUERTE 50 / VIT** | 48,2 % | 5,0 · 5,0 | 5.566 | 662 |
| | INT 99 / VIT | 44,2 % | 4,8 · 4,8 | 5.598 | 726 |
| | INT 80 / SUERTE 80 | 50,2 % | 5,2 · 5,2 | 4.827 | 574 |
| | anterior de la app | 46,0 % | 5,2 · 5,2 | 5.116 | 445 |
| 99 | **INT 90 / SUERTE 50 / VIT** | 49,7 % | 5,2 · 5,2 | 8.637 | 808 |
| | INT 99 / VIT | 45,7 % | 5,0 · 5,0 | 8.978 | 893 |

- INT y SUERTE suman lo mismo a la probabilidad, pero el costo de cada punto crece. Repartir da +4 % de exorcismos y cuesta un 9–10 % de curación de grupo. INT 80 / SUERTE 80 da +8 %, pero con 13 % menos de HP. La anterior dejaba 112 puntos sin gastar al 99.
- La DEX no rinde: el ciclo es 0,42 s de conjuración más 3 s de espera.
- **Esconjurar frente a Curar** (caza sostenida del motor):
  - Al 60–70 empatan: 4,4–4,5 contra 3,6–5,8.
  - Contra muertos vivientes de mucho HP gana Esconjurar: Massacre (34.400 HP), 5,0 contra 3,2.
  - Esconjurar gasta 216 SP/min y el personaje recupera 645 al 70.
- **Habilidades**: Esconjurar 10 a los 19 puntos de Sacerdote, después Magnificat 5, Kyrie 10, Gloria 5 (SUERTE +30, +3 % de probabilidad), Recuperación de SP 10, Resurrección 4 e Impositio 1. En grupo la app la deja atacar y dar todo el apoyo.

## 5. sacerdote-batalha (maza)
`c-batalla.mjs`, con el Atordoador +5 y Poción Amarilla o Blanca al 50 %. Los objetivos son los de la ruta oficial: Pirámides y Prisión al 55, Laboratorio Biológico 2 al 70 y 85, y Calabozo de Schwarzwald al 99.

| nivel | reparto | ab/min | caídas | pociones/min |
|---|---|---|---|---|
| 55 | **FUE/AGI, DEX 20, VIT 24 (elegido)** | 3,3 | 0/12 | 12,7 |
| | FUE/AGI/DEX, VIT 1 | 3,7 | 1/12 | 17,6 |
| | anterior | 3,4 | 0/12 | 13,5 |
| 70 | **elegido (VIT 25)** | 3,1 | 7/12 | 27,2 |
| | VIT 10 | 3,2 | 11/12 | 12,8 |
| | VIT 35 | 2,9 | 5/12 | 26,2 |
| | anterior / oficial | 3,0 / 2,8 | 4/12 / 4/12 | 28,6 / 31,9 |
| 85 | **elegido** | **3,7** | 0/12 | 11,8 |
| | anterior / oficial | 3,4 / 3,4 | 0/12 | 11,2 / 8,9 |
| 99 | **elegido** | **1,4** | 0/8 | 2,5 |
| | anterior / oficial | 1,3 / 1,2 | 0/8 | 2,8 / 2,3 |

- **FUE antes que AGI** y DEX justa: es un +8 % sobre la anterior y la oficial al 85, y un +8–17 % al 99.
- El Laboratorio Biológico 2 al 70 tumba a todos los repartos: Egnigem Cenia gana en 4 de 4 corridas. Queda escrito en `cuidados`.
- **Armas al 70 y al 99**, frente al Atordoador +5 (`res-t-bat-armas.txt`):
  - La Maza Espada +5 y la Maza Larga rinden igual.
  - La Maza de Guerra [1] con Esqueleto Obrero da +6 %.
  - La Maza de Guerra [2] con dos Esqueleto Obrero da +20 % al 70 y +11 % al 99.
  - La Maza de Oro y la Nemesis dan +5–11 %, pero son de jefe.
- **Habilidades**: el Acólito como la oficial, más Pericia con Maza 10 e Impositio 5 primero. Los últimos 3 puntos van a Curar 10 (antes Curar 7), para curarse sola. Aspersio quedó fuera: gasta Agua Bendita y el motor no la aplica (mismos abates con y sin ella).

## 6. sacerdote-critico (crítico con Gloria)

| nivel | reparto | ab/min | crítico | caídas |
|---|---|---|---|---|
| 85 | **SUERTE 45, DEX 25, VIT 30 (elegido)** | 3,5 | 21 % | 1/12 |
| | SUERTE 60, VIT 25 | 3,5 | 20–24 % | 1/12 |
| | SUERTE 80, VIT 15 | 3,5 | 24–28 % | 0/12 |
| | anterior (SUERTE 52) | 3,4 | 23–25 % | 0/12 |
| | la de batalla | 3,7 | 6–9 % | 0/12 |
| 99 | **elegido** | 1,4 | 18 % | 0/8 |
| | con Clava con Espetos +4 | **1,5** | 46–59 % | 0/8 |
| | la de batalla | 1,4 | 0–10 % | 0/8 |

- Con maza de tienda, el crítico rinde un 95–100 % de la de batalla.
- Con la **Clava con Espetos** (CRIT +40) mata un +8 % al 85 y un +7 % al 99, y pasa a la de batalla. Es un drop del 0,03 % (Jing Guai, Errende Ebecee), así que queda como objetivo del arma en las fases 46+, con el Atordoador +5 de alternativa.
- Contra DEF alta el crítico ayuda poco: al Hell Apocalypse (DEF 40) le pega 254 por golpe, contra 247 de la de batalla.
- **Habilidades**: Gloria a los 13 puntos de Sacerdote, y después lo mismo que la de batalla.

## Equipo y cartas (las dos familias)
- **Lanzadores** (suporte, fastcast, magnus, tu), cuatro fases:
  - **1–23**: Bastón y luego Báculo, Solideo, Ropa de Baño (DEF 4 por 2.000 z), Broquel, Sobrepeliz, Zapatos, y Broche o Rosario.
  - **24–45**: Cetro, o el Bastón del Superviviente en la de apoyo, más Manto Sagrado de la plaza (DEF 6, DEFM 5) y dos Rosarios.
  - **46–64**: las mismas piezas con ranura que caen en su ruta (Solideo [1], Manto Sagrado [1], Broquel [1], Sobrepeliz [1], Zapatos [1]) y Cinturones.
  - **65–99**: Princípios de la Magia, Velo de Morpheu (SP +10 %) en los apoyos y en Esconjurar, Botas de Vidar y Anillo Espiritual.
  - Cartas: Sauce Anciano (INT +2), PecoPeco, Huevo de Andre o Sapo de Thara, Raydric y Sohee (SP +15 %, recuperación +3 %). Raydric y Cría de Orc reducen igual (`res-t-cartas-def.txt`). Deviling es mejor, pero sale del Covil dos Chefes.
- **Maza** (batalha, critico):
  - **1–26**: Mangual Pesado [2].
  - **27+**: Atordoador +5, Solideo y después Sombrero de Corsario (VIT +1) y de Magni (FUE +2), Manto Sagrado, Broquel, Botas de Vidar y Cinturones.
  - Cartas: Esqueleto Obrero, Hidra en las fases de Humanoides (Laboratorio, Zakudam), Sapo de Thara (−30 % de Humanoides), Raydric, Matyr y Louva-a-Dios (Zerom en la crítica).
- Todo lo de las fases tempranas se vende en la plaza de Prontera, porque la app solo compra ahí. Lo demás es objetivo, con su mapa y probabilidad en el «por qué».

## Supuestos y lo que no se simuló
- **Nivel de clase**: Acólito job 45 al 40, y cambio de clase hacia el 45 con los 49 puntos gastados. Sacerdote job 13 al 55, 20 al 60, 30 al 70, 45 al 85 y 50 al 90+.
- **Refino seguro**: +5 en armas de nivel 3. El equipo de los cálculos es el de la plaza; las mejoras por drops están medidas aparte.
- **El motor pelea 1 contra 1 y sin caminar**:
  - No mide el tiempo entre monstruos ni el Magnus sobre varios a la vez.
  - El apoyo es capacidad de curación (cuánto puede curar), no el daño real que recibe el grupo.
  - No se simula el Curar que el bot se echa a sí mismo: por eso la supervivencia usa pociones.
- **Datos que no salen del motor**:
  - Que los Porings de la Praça de Zeny son el Poring normal (1002).
  - Cómo arma la app la lista de apoyo, leído de `Roles.kt`: Santuario y Revelación no se automatizan, Suffragium solo va a magos, y con 25 % de SP o menos se pausan los buffs prescindibles.
- **No medible con el motor**: Esconjurar en caza sostenida (bug descrito arriba) y Aspersio como estado (no se aplica).
