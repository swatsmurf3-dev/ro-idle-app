# El equipo de cada uno: dónde sale y cómo farmearlo (propuesta, 13-dic)

Angel pidió tres cosas antes de cambiar nada:
- aprender el meta del juego y qué suelta cada monstruo;
- calcular dónde consigue cada personaje lo mejor para su build;
- usar «Farmar por conta própria» para que cada uno mejore su equipo, y explicar primero cómo quedaría.

**Este documento no cambia nada de la app.** Las fuentes son tres:
- La wiki del juego (copia del 13-dic): las guías «Equipamentos», «Cartas», «Refino», «Rota de up», «Como ganhar zeny»,
  «Mercado e troca» y «Jogar em grupo», y las páginas de Runas y VIP.
- Los monstruos, mapas y objetos que usa la app (motor 271).
- El motor de caza de la app: `MotorDeCaza.rendimiento` para uno solo y `CazaEnGrupo.rendimiento` para el grupo junto.

Cada personaje lleva su build oficial, el equipo de tienda de esa build refinado a +4, sus habilidades y las Poções Branca, Amarela y
Azul. No sé en qué nivel están hoy, así que calculé en 60, 70 y 80, siempre con los atributos de la build. Los números salen del
modelo de la app, no de una medición. La [sección 14 del estudio de la wiki](NOVEDADES_WIKI.md#14-farmar-por-conta-própria-6-dic)
explica qué es «Farmar».

## En corto

- **La chance de drop es la misma en cualquier nivel.** Lo dice la guía «Rota de up»: «Para caçar um item, pode voltar a um mapa
  fácil sem perder drop». Lo que cambia es cuántos monstruos matas por hora.
- **En el mapa donde sube el grupo ya caen piezas de la build, sin perder EXP.** Según el modelo, a nivel 70 el mejor mapa del grupo
  es el Laboratorio Biológico (2), con unos 500 mil de EXP por hora por cabeza. Ahí le cae al grupo:
  - un Sabre[3] para Redingo cada 2 h;
  - unas Sandálias[1] cada 1,3 h;
  - un Solidéu[1] y un Manto Sagrado[1] para SarenixX cada 8 h.
- **Pero solos se mueren ahí.** Para los cuatro, farmear solos en ese mapa es «te puede matar» a nivel 70. A nivel 80, el Caballero y
  el Cruzado ya aguantan («arriesgado»). El Sacerdote y el Pistolero siguen sin aguantar.
- **En mapas fáciles las piezas caen rápido, pero la EXP baja más de un 80 %.** Una hora de salida cuesta casi una hora de subir.
- **Las cartas no se farmean.** Cae 1 de cada 20.000 abates. Cada carta de la build le tarda a cada personaje de 20 a 500 horas.
- **El problema más grande es a quién le cae la pieza.** Sin VIP, las cuentas no se pasan objetos. Con la «Bolsa comum», que la app
  pone de fábrica, la pieza le toca a cualquiera de los cuatro.
- **La app ya calcula casi todo esto, pero no lo hace sola.** El Asesor calcula, para el personaje principal, qué pieza de drop le
  conviene, dónde cae y en cuántas horas se paga. Hoy la app solo lo muestra, con un botón para ir a farmearla.

## 1. De dónde sale el equipo

- **Las fuentes:**
  - el kit inicial y las misiones del Prólogo;
  - los conjuntos del Éden: I (12–25), II (26–39) y III (40+) llegan a +5, y el IV (60+) llega a +0;
  - el kit del cambio de clase;
  - las tiendas de la plaza de Prontera y sus copias en Payon, Geffen, Morroc y Alberta;
  - las cajas y la forja;
  - los monstruos. Dice la guía «Equipamentos»: «Equipamento costuma ser raro, mas é aí que estão as melhores peças».
- **Las runas:**
  - El equipo que cae de un monstruo, y el de las cajas Velha Caixa Azul, Velha Caixa Roxa y Caixa de Presente, trae de 1 a 4 runas
    al azar.
  - Hay cuatro rarezas: Comum, Incomum, Raro y Lendário. Por ejemplo, la de HP va de +10–30 (Comum) a +220–400 (Lendário), la de ataque
    de +1–2 a +12–20, y la de velocidad de ataque de +1 % a +4–5 %.
  - La pieza de tienda no trae runas.
  - Volver a sortearlas cuesta 2.000.000 z, y Angel no quiere gastar en eso.
- **Lo que no se pasa:** las piezas del kit, de las misiones y del kit de clase quedan atadas al personaje.
- **Cuánto cae:**
  - La chance no depende del nivel.
  - Un Elite sale 1 de cada 100 monstruos y suelta el triple.
  - Lo suben el VIP (+20 % en objetos y +10 % en cartas), la Bênção da Fortuna o la Goma de Mascar (+100 %), el Cartão de Drop del voto
    (+10 % por 2 h), la Twitch (+15 %) y algunos equipos y cartas.
  - La Torre sem Fim da 1 Goma de Mascar la primera vez que se pasa el piso 35. La app hoy no la usa.
- **Las cartas:**
  - La de un monstruo común cae con 0,005 % (1 de cada 20.000 abates).
  - Sacar una carta de una pieza cuesta 100.000 z y falla la mitad de las veces.
  - Registrarla en el Álbum la gasta.
- **El refino:** ninguna tienda vende minerales. El Elunium bruto cae del Esqueleto Operário, y el Oridecon bruto del Zenorc y del
  Soldadinho de Chumbo. Con 5 brutos se hace 1 puro.
- **Pasar objetos entre cuentas pide VIP:**
  - entre dos VIP, los dos dan;
  - de un VIP a otro sin VIP, solo da el VIP;
  - entre dos sin VIP, no se puede.

  El Mercado Central y las tiendas de jugadores también son solo para VIP. No sé si alguna de las cuatro cuentas tiene VIP. **Sin VIP,
  cada uno tiene que conseguir lo suyo.**

## 2. Lo que busca cada uno

Son las piezas de su build oficial (fase media, de 47 a 70, y final, de 71 a 99) que solo caen de monstruos, y las cartas de la build.
Para cada una: el mapa donde más rápido le cae **cazando solo** y su riesgo ahí, a nivel 70. Las horas de las cartas ya van con la
chance real (ver la [sección 6](#6-un-error-las-cartas-en-los-objetos-por-hora)).

Muchas son la versión con ranura de una pieza de tienda: Sandálias[1], Cota de Malha[1], Manteau[1], Escudo[1], Broquel[1],
Sobrepeliz[1], Solidéu[1], Manto Sagrado[1], Sapatos[1] y Casaco[1]. Dan lo mismo que la de tienda. Valen por la ranura, que sirve si
hay una carta para ponerle, y por las runas.

**KnightSkuner, Caballero de lanza** (`Knight/lanca`). Nivel 70: 6.109 de HP.

| Pieza | Qué da | Dónde cae más rápido | Una cada | Solo ahí | EXP/h solo ahí |
|---|---|---|---|---|---|
| Sandálias[1] | Ranura | Desierto de Sograt, PecoPecos (moc_fild02) | 12 min | Seguro | 59 mil |
| Cota de Malha[1] | Ranura | Laboratorio Biológico (2) (lhz_dun02) | 7 h | Arriesgado | 377 mil |
| Botas de Vidar | HP y SP +9 % (nivel 65) | Torre de Thanatos (F3) (tha_t03) | 5 h | Te puede matar | 85 mil |
| Manteau[1] | Ranura | Cementerio de Glast Heim (gl_chyard) | 14 h | Te puede matar | 106 mil |
| Alabarda[2] | Arma con 2 ranuras | Laberinto de Prontera (F3) (prt_maze03) | 15 h | Te puede matar | 119 mil |

Cartas: PecoPeco cada 22 h, Louva-a-Deus 54 h, Esqueleto Operário 56 h, Matyr 63 h, Minorous 112 h, Raydric 165 h.

**Redingo, Cruzado** (supuse la build `Crusader/fe`). Nivel 70: 5.576 de HP.

| Pieza | Qué da | Dónde cae más rápido | Una cada | Solo ahí | EXP/h solo ahí |
|---|---|---|---|---|---|
| Sandálias[1] | Ranura | Desierto de Sograt, PecoPecos (moc_fild02) | 12 min | Seguro | 47 mil |
| Sabre[3] | Arma con 3 ranuras | Laboratorio Biológico (2) (lhz_dun02) | 1,5 h | Te puede matar | 217 mil |
| Escudo[1] | Ranura | Túnel Submarino (2) (iz_dun02) | 2 h | Seguro | 32 mil |
| Botas de Vidar | HP y SP +9 % | Torre de Thanatos (F3) (tha_t03) | 6,5 h | Te puede matar | 61 mil |
| Cota de Malha[1] | Ranura | Laboratorio Biológico (2) (lhz_dun02) | 10 h | Arriesgado | 278 mil |
| Manteau[1] | Ranura | Cementerio de Glast Heim (gl_chyard) | 21 h | Te puede matar | 69 mil |

Cartas: PecoPeco cada 27 h, Esqueleto Operário 62 h, Louva-a-Deus 67 h, Matyr 84 h, Minorous 248 h, Raydric 276 h. La Ursinho no cae
en ningún mapa abierto a nivel 70; a nivel 80, cada 507 h.

**SarenixX, Sacerdote exorcista** (supuse la build `Priest/exorcista`). Nivel 70: 3.459 de HP.

| Pieza | Qué da | Dónde cae más rápido | Una cada | Solo ahí | EXP/h solo ahí |
|---|---|---|---|---|---|
| Sapatos[1] | Ranura | Cueva de Payon (2) (pay_dun02) | 36 min | Te puede matar | 91 mil |
| Manto Sagrado[1] | Ranura | Túnel Submarino (2) (iz_dun02) | 3,5 h | Arriesgado | 24 mil |
| Broquel[1] | Ranura | Alrededores de Geffen (11) (gef_fild11) | 4 h | Con pociones | 44 mil |
| Botas de Vidar | HP y SP +9 % | Torre de Thanatos (F3) (tha_t03) | 8 h | Te puede matar | 52 mil |
| Sobrepeliz[1] | Ranura | Cueva de Payon (F3) (pay_dun03) | 10 h | Te puede matar | 19 mil |
| Solidéu[1] | Ranura | Laboratorio Biológico (2) (lhz_dun02) | 16 h | Te puede matar | 76 mil |
| Princípios da Magia | Libro: INT +3, ATK mágico +20 %, 2 ranuras | Subsuelo de la Torre del Reloj (3) (alde_dun03) | 44 h | Te puede matar | 51 mil |

Cartas: Esporo cada 26 h, Filhote de Orc 33 h, PecoPeco 35 h, Ovo de Andre 38 h, Salgueiro Ancião 42 h, Sohee 310 h, Raydric 481 h.

**Stravline, Pistolero de rifle** (la build de la app `justiceiro-rifle`). Nivel 70: 2.433 de HP.

| Pieza | Qué da | Dónde cae más rápido | Una cada | Solo ahí | EXP/h solo ahí |
|---|---|---|---|---|---|
| Casaco[1] | Ranura | Monte Mjolnir (1) (mjolnir_01) | 1,4 h | Con pociones | 50 mil |
| Maçã de Guilherme Tell | DEX +3 | Cueva de Payon (1) (pay_dun01) | 3,2 h | Con pociones | 67 mil |
| Botas de Vidar | HP y SP +9 % | Torre de Thanatos (F3) (tha_t03) | 3,2 h | Te puede matar | 123 mil |
| Sobrepeliz do Falcão | Esquiva perfecta +5, esquiva +15 | Fábrica de Robos (2) (kh_dun02), cerrado a nivel 70 | A nivel 80: 11 h | Te puede matar | 156 mil |
| Rifle Calibre 12 | Precisión +20, crítico +50, 2 ranuras | Gefenia (1) (gefenia01) | No mata ahí a nivel 70 | Te puede matar | — |

Cartas: Andre cada 26 h, PecoPeco 29 h, Zerom 31 h, Esqueleto Arqueiro 57 h, Remover 114 h.

## 3. Las cuentas

### 3.1 En el mapa donde sube el grupo, las piezas caen solas

Según el modelo, el mejor mapa del grupo junto a nivel 70 es el Laboratorio Biológico (2): 502 mil de EXP por hora por cabeza, 513
abates por hora, «arriesgado». Lo que cae ahí de las builds, sin hacer nada distinto:

| Para quién | Pieza | Una cada |
|---|---|---|
| Redingo | Sabre[3] | 1,9 h |
| KnightSkuner y Redingo | Sandálias[1] | 1,3 h |
| SarenixX | Solidéu[1] | 7,6 h |
| SarenixX | Manto Sagrado[1] | 7,6 h |
| KnightSkuner y Redingo | Cota de Malha[1] | 19 h |
| SarenixX | Sapatos[1] | 19 h |
| SarenixX | Sobrepeliz[1] | 38 h |

Stravline no tiene nada en ese mapa. A nivel 80 los números son casi iguales. A nivel 60 el grupo todavía no entra a ese mapa. En sus
10 mejores mapas a ese nivel solo cae una Maçã para Stravline cada 35 h, en la Mazmorra de Amatsu (F2).

### 3.2 Pero solos no aguantan ahí

Cada uno solo en el Laboratorio Biológico (2), con pociones. «Te puede matar» quiere decir que una pelea, con un agresivo que se suma o
un Elite, le saca al menos el 90 % del HP.

| | Nivel 70 | Nivel 80 |
|---|---|---|
| KnightSkuner | Te puede matar (con solo los monstruos de sus piezas: arriesgado) | Arriesgado |
| Redingo | Te puede matar | Arriesgado |
| SarenixX | Te puede matar | Te puede matar |
| Stravline | Te puede matar | Te puede matar |

Por eso, a nivel 70, «Farmar» en el mapa donde suben no sirve: el que se separa pierde las curas y el tanque. Puede empezar a servir
cerca del 80, solo para el Caballero y el Cruzado.

### 3.3 En mapas fáciles caen rápido, pero se pierde EXP

Nivel 70, cada uno farmeando solo lo suyo. La EXP por cabeza es la suma de la EXP de los cuatro, repartida con el +50 % del grupo.
Supone que la zona de cada uno está tan llena como el mapa entero, que es lo mejor que puede pasar.

| Salida | Lo que saca cada uno por hora | EXP por cabeza | Contra el Laboratorio (2) |
|---|---|---|---|
| Monte Mjolnir (1) | KnightSkuner 4,7 Sandálias[1] · Redingo 4,3 Sandálias[1] · Stravline 0,7 Casaco[1] · SarenixX nada | 47 mil | −91 % |
| Desierto de Sograt, PecoPecos | KnightSkuner 5,5 Sandálias[1] · Redingo 4,4 Sandálias[1] · los cuatro, la carta PecoPeco cada 22–35 h | 72 mil | −86 % |
| Túnel Submarino (2) | Redingo 0,5 Escudo[1] · SarenixX 0,3 Manto Sagrado[1] (arriesgado) | 69 mil | −86 % |
| Cueva de Payon (1) | Stravline 0,3 Maçã de Guilherme Tell · los otros tres, todo el mapa | 88 mil | −82 % |

Una hora de salida le quita a cada uno entre 415 y 455 mil de EXP, casi una hora de subir.

Un ejemplo con la Maçã, que le da a Stravline +3 de DEX:
- Con ella, la EXP del grupo junto en el Laboratorio Biológico (2) sube un 0,9 %: de 502 a 506 mil por cabeza.
- Ir a buscarla son unas 3 h en la Cueva de Payon (1), y cada uno pierde 1,3 millones de EXP.
- Esa EXP perdida se recupera en unas 300 horas de caza.

En EXP, una pieza se paga solo si mejora mucho, como un arma nueva con sus cartas.

### 3.4 Las cartas

Con 1 de cada 20.000, cada carta de la build tarda de 20 a 500 horas por personaje (sección 2), y además tiene que caerle al que la
necesita. No conviene farmearlas a propósito. Mejor dejarlas para:
- el azar, en el mapa donde suben;
- la Torre, que da 1 carta sorteada en los pisos 40 y 50;
- el piloto del Álbum, que ya farmea las que le faltan.

### 3.5 Lo que todavía no se alcanza

- **Botas de Vidar** (las cuatro builds): solo en la Torre de Thanatos. A nivel 70 y 80 es «te puede matar» incluso con el grupo junto.
- **Princípios da Magia** (SarenixX): en el Subsuelo de la Torre del Reloj (3), una cada 44 h, y solo se muere.
- **Rifle Calibre 12** (Stravline): en Gefenia (1), a nivel 70 no mata ahí.
- **Sobrepeliz do Falcão** (Stravline): en la Fábrica de Robos (2), que todavía no abre a nivel 70. A nivel 80, una cada 11 h, y solo se
  muere.

## 4. A quién le cae: la regla del botín

El líder elige la regla del botín del grupo (en la app: BOT › Grupo, «Botín en bolsa común», encendido de fábrica):
- **«Bolsa comum»:** lo que cae va por turnos a cada uno. Como cae mucho botín común, una pieza rara le toca a cualquiera de los
  cuatro: la del Sacerdote le llega al Sacerdote más o menos 1 de cada 4 veces. Las otras veces, el que la recibe no la usa, no la puede
  pasar y la vende.
- **«Quem pega, fica»:** cada uno se queda con lo que suelta el monstruo que mata. Con el grupo junto, el Sacerdote, que no ataca, no se
  queda con nada: ni piezas ni lo que vende para tener zeny.

Por eso hace falta «Farmar» con «Quem pega, fica» para farmear dirigido: cada uno mata solo los monstruos de su pieza, y lo que sueltan
es suyo.

## 5. Cómo quedaría

### 5.1 Lo que ya hace la app

- **El Asesor** (`AsesorDeEquipo.recomendar`): para el personaje principal, prueba cada pieza que no tiene. Si le sube la EXP o el zeny
  por hora, busca dónde cae más rápido (solo donde aguanta) y calcula las horas de farmeo y en cuánto se paga. El Autopiloto lo
  muestra como «Hazlo: ir a farmearla». Si tocas el botón, el personaje va solo al mapa.
- **La guía de la build** tiene, en cada pieza que cae de monstruos, el botón «Farmearla aquí».
- **Con el equipo que ya tiene**, la app compra en tienda, prueba las piezas con sus runas, se pone la mejor, encaja las cartas de la
  fase y vende lo que sobra.
- **El piloto del Álbum**, si lo enciendes, farmea con el grupo las cartas que le faltan al Álbum.

Nada de esto separa al grupo, cambia la regla del botín ni reparte los monstruos entre los cuatro.

### 5.2 La propuesta

Un interruptor nuevo, **«Farmear el equipo de cada uno»**, apagado de fábrica. Con él encendido:

1. **La lista de cada uno.** Para cada personaje, la app arma la lista de lo que le sirve:
   - las piezas de drop que le mejoran algo (la cuenta del Asesor, hecha para los cuatro);
   - las piezas con ranura, solo si ya tiene la carta para ponerles;
   - las piezas únicas: Maçã, Princípios da Magia, Botas de Vidar, Sobrepeliz do Falcão…

   Las cartas no van en la lista (sección 3.4).
2. **Primero, el mapa donde ya están.** Cuando a alguien le cae ahí algo de su lista y aguanta solo («seguro» o «con pociones»), pasa a
   «Farmar» y caza solo los monstruos que sueltan su pieza. Los demás siguen juntos. El Sacerdote que solo apoya y el tanque nunca se
   separan. A nivel 70, en el Laboratorio Biológico (2), esto no le toca a nadie (sección 3.2).
3. **Salidas con un tope que eliges tú.** Por ejemplo, «hasta 1 hora por día para equipo». Dentro del tope, la app elige el mapa fácil
   que más da a los cuatro juntos (sección 3.3). El líder lleva al grupo, todos pasan a «Farmar», cada uno con su lista, y el que no
   tiene nada ahí caza todo el mapa. Al acabar el tiempo, vuelven a subir.
4. **El botín.** Mientras alguien farmea su lista, el líder pone «Quem pega, fica». Al terminar, vuelve a la regla que tengas elegida.
5. **Cuando cae la pieza**, la app hace lo de siempre: se la pone si es mejor (con sus runas), le encaja la carta si la tiene y vende lo
   que sobra.
6. **Siempre juntos** («Seguir o líder») para el MVP, la Torre, el pase y al terminar cada salida.

**Una variante para probar donde nadie aguanta solo.** El grupo sigue junto, con «Quem pega, fica», y a cada monstruo que suelta una
pieza de alguien solo lo ataca ese alguien (los demás lo ignoran). Por ejemplo, a los Egnigem Cenia del Sabre solo les pega Redingo. Así
siguen las curas y el tanque, y la pieza es de quien la necesita. Hay que probar si los bots de los demás se defienden igual cuando
ese monstruo les pega.

**Otra opción: las runas.** Las Sandálias[1] caen unas 5 veces por hora en el Desierto de Sograt. Cada una sale con runas nuevas: es
como volver a sortear las runas gratis, en vez de pagar los 2.000.000 z. La app ya se pone la copia con mejores runas y vende lo que
sobra.

### 5.3 Lo que habría que agregar a la app

1. Leer `capacidades.farmarPorConta` y poner `modoNoGrupo` en el bot de cada uno, como dice la sección 14.
2. La lista de cada uno: hoy el Asesor corre solo para el principal. Habría que correrlo para los cuatro y medirlo contra la EXP del
   grupo junto, no contra la de cada uno solo.
3. Elegir quién farmea en el mapa de ahora y a qué salida ir, con el tope de tiempo.
4. La regla del botín por un rato. Hoy la app vuelve a poner la tuya cada minuto.
5. La lista de monstruos de cada uno (ya existe: los que ignora cada bot).
6. Medir con el historial de rendimiento y el Medidor: EXP, piezas, muertes y pociones de cada uno.

## 6. Un error: las cartas en los «objetos por hora»

- La wiki da la chance de las cartas como 0,5 por cada 10.000 (0,005 %, 1 de cada 20.000).
- `herramientas/wiki-oficial.py` guarda la chance en números enteros por cada 10.000, con `max(1, round(chance))`. El 0,5 queda en 1:
  1 de cada 10.000.
- `herramientas/armar-juego.py` usa también 1 de cada 10.000 para las cartas sin chance («estimado»).
- **El Álbum ya está bien:** usa 0,5 cuando ve un 1.
- **Lo que sale el doble de optimista** con las cartas:
  - las horas de farmeo del Asesor;
  - la meta «Objeto» de la pestaña Cazar;
  - el «uno cada…» de la guía de la build.
- **El arreglo:** usar 0,5 también ahí (como el Álbum), o guardar la chance con más precisión. Las pruebas que fijan números se
  revisan después.

## 7. Lo que no se sabe

- **Qué tan grande es la zona de cada uno en «Farmar».** Todas las cuentas de la sección 3.3 suponen que es tan llena como el mapa.
- **En qué nivel está cada uno hoy** y con qué equipo. Usé el de la build oficial.
- **Si alguna cuenta tiene VIP.** Con VIP, la pieza que le cae al que no la necesita se puede pasar (de un VIP a cualquiera), y casi
  todo este problema desaparece.
- **Qué tan seguido sale una runa Rara o Lendária.**
- **Si el líder también farmea su zona** o caza normal (sección 14).

## 8. Recomendación

1. **Arreglar el error de las cartas** (sección 6). Es corto y no cambia ninguna decisión del grupo.
2. **Antes de hacer más, saber dos cosas de ti:** el nivel de cada uno y si alguna cuenta tiene VIP.
3. **No farmear cartas a propósito.** Que sigan saliendo al azar, por la Torre y por el piloto del Álbum.
4. **Una prueba medida de una hora** en el Monte Mjolnir (1), donde los cuatro aguantan solos:
   - los cuatro en «Farmar»;
   - «Quem pega, fica»;
   - KnightSkuner y Redingo solo con los Koko (Sandálias[1]), Stravline solo con los Caramelo (Casaco[1]) y SarenixX con todo el mapa.

   Contando las Sandálias que saca cada uno, se sabe qué tan grande es la zona. Viendo quién se queda con qué, se confirma la regla del
   botín. Con eso se decide el tope de las salidas.
5. **Después, solo si la prueba sale bien:** el interruptor de la sección 5.2, apagado de fábrica, con el tope que tú elijas.
