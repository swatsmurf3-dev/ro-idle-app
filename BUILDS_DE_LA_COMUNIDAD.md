# Las builds de la comunidad (estudio, 25-dic-2026)

Pedido de Angel: «actualmente en la wiki en la sección de builds hay un apartado nuevo de la comunidad, quiero que analices cómo es
que enfocan sus builds, los equipos que usan, los stats y bonificaciones y el porqué las usan y cómo ayudan al personaje y a la clase
específica».

Fuentes: la copia del 25-dic de la rama `cliente-del-juego` (cliente 2.0.0-20261225115505, wiki 39932b2c66, motor contenido 289):

- el apartado nuevo, «Builds da comunidade» (nota de parche 1.2.5, del 23-dic): su índice (`wiki/comunidade.json`) y las 46 fichas por
  clase, que la copia no trae y se bajan aparte (ver el punto 5.1);
- las fichas de los objetos y las habilidades (`wiki/itens.json.gz`, `wiki/skills.json.gz`) y lo que hace cada pieza en el motor
  (`wiki/motor-dados.json.gz`);
- las guías del juego: Atributos, Cómo se suman los bonos, Lanzamiento y DES, Equipo, Refino, Cartas, Runas y Jugar en grupo
  (`wiki/editorial.json.gz`);
- los nombres, como los ve quien juega en español (`i18n/es/catalogo.json.gz` y `nombresHabilidades` de `juego.json`).

El estudio no cambia nada de la app. Sirve para entender cómo arma sus personajes la gente que juega, y por qué. Los porcentajes son
los del juego, medidos el 24-dic. El porqué de cada pieza sale de su ficha y del motor, no de memoria del Ragnarok clásico: este
servidor cambió varias reglas y se dice dónde.

---

## En corto

1. **Es una estadística, no una guía.** El juego cuenta qué llevan puestos los personajes de verdad (23.541 de nivel 40 o más; 6.377
   de nivel 90 a 99), sin nombres: atributos, equipo y cartas por espacio, runas, habilidades y lo que tienen puesto en el Bot.
2. **La habilidad del Bot manda.** Cada clase tiene un golpe que casi todos usan, y los atributos, el arma y las cartas se eligen para
   ese golpe: Golpe Expansivo, Impacto Sónico, Disparo Doble, Embestida de Carreta Veloz, Bomba Ácida, Patada Voladora.
3. **Dos atributos al máximo y uno de apoyo.** Nadie reparte parejo. El de daño va a 90-99; el segundo sale de lo que pide el golpe
   (AGI si pega con ataque normal, DES si lanza o falla, VIT si recibe los golpes del grupo).
4. **El arma se elige por lo que le suma al golpe, no por su ATQ.** Un arma que da +10 % a +20 % a la habilidad, o que tiene 3 o 4
   ranuras, le gana a una de más ataque. El Guante de Combo tiene 30 de ATQ y es el arma del Campeón.
5. **El cuerpo se viste con conjuntos.** La Bendición de Odín es la armadura más llevada del juego (975 personajes) porque entra en
   tres conjuntos. Lo mismo los Zapatos de marea con la Bufanda de lana, el Chaleco con el Manto de Dragón y el conjunto de Goibne.
6. **Los espacios «vacíos» son para las runas.** El accesorio más llevado es el Anillo de plata (1.859 personajes) y abajo en la cabeza
   el Gruñido de Enojo (1.647): ninguno tiene efecto. Caen seguido y, como todo lo que cae, traen de 1 a 4 runas.
7. **Las runas hacen el ajuste fino**, y casi todos eligen las mismas dos: ATQ y Velocidad de ataque quien pega; ATQ mágico y
   Lanzamiento quien lanza; Recuperación y Costo de SP quien apoya; DEF y HP quien aguanta.
8. **Las cartas son pocas.** Caen 1 vez cada 20.000 monstruos: solo 1 de cada 4 trascendidos tiene carta en el arma. Las que hay son
   las que sirven en cualquier mapa (Raydric, Peco Peco, las de tamaño) y las de jefes (Caballero abismal, Alice).
9. **Se juega en grupo.** El Sacerdote es la segunda clase con más personajes de 90+, y su Bot no pega: cura y da los buffs, que aquí
   cubren a todo el grupo. El Vinculador de Almas le pone el Espíritu al Asesino y el Bardo toca Poema de Bragi.
10. **Trascender es vestirse.** Dos de cada tres trascendidos llevan armadura, capa y calzado propios; en las segundas clases de 90+,
    poco más de uno de cada tres (el resto sigue con lo del Edén, que no entra en la cuenta), y casi sin cartas ni refino.

---

## 1. Qué es el apartado y cómo se lee

En la wiki del juego, dentro de Builds, cada clase tiene ahora una página «Lo que más usan los jugadores de esta clase». Dice arriba:
«Basado en N personajes de nivel 90 a 99 · nivel típico 96 · Actualizado el 24/12 · Sin contar las piezas del Edén», y para una guía
explicada manda a las Builds listas (las 33 de siempre).

- **Dos bandas:** «Nivel 90+» (90 a 99) y «Nivel 40+» (40 o más). La de 90+ es la que muestra por defecto en las segundas clases y las
  trascendidas; en las primeras clases casi no hay nadie de 90+ y solo vale la de 40+.
- **Mínimos:** una clase con menos de 20 personajes en la banda no muestra nada («para no inventar una recomendación con una muestra
  chica»); una pieza o una habilidad con menos de 5 personajes no sale y va a «otros».
- **Cinco bloques por clase:**
  - *Atributos:* el reparto típico de los puntos de base. El perfil principal con su % y hasta dos perfiles más.
  - *Equipo y cartas:* la pieza y la carta más puestas en cada espacio, con su refino típico y de dónde sale. Cuánta gente llena ese
    espacio y cuánta le puso carta.
  - *Runas:* los atributos de runa más comunes, en el arma y en el resto del equipo, con la suma típica de todo lo puesto y sin la rareza.
  - *Habilidades:* las que tienen puntos, con su nivel típico.
  - *Bot:* los golpes y los buffs más comunes entre quienes cambiaron el menú del Bot.
- **Cómo leer un porcentaje.** El de la pieza es sobre los que llevan algo en ese espacio que no sea del Edén. «Arma (76 %): Pilar 23 %»
  quiere decir que 76 de cada 100 llevan un arma propia y, de esos, 23 de cada 100 llevan el Pilar.
- **Lo que no dice.** Lo más usado no es lo mejor: es lo que la gente consiguió. Una pieza rara y buena sale con poco %, y una fácil y
  floja con mucho. Por eso al lado de cada una va de dónde cae.

### Cuánta gente hay en cada clase (nivel 90 a 99)

| Clase | Personajes | En el 99 | | Clase | Personajes | En el 99 |
|---|---|---|---|---|---|---|
| Maestro de Taekwon | 658 | 437 | | Hechicero | 121 | 8 |
| Sacerdote | 557 | 126 | | Maestro Herrero | 119 | 37 |
| Francotirador | 513 | 114 | | Campeón | 115 | 31 |
| Sumo Sacerdote | 473 | 94 | | Herrero | 108 | 15 |
| Cazador | 440 | 75 | | Monje | 107 | 17 |
| Lord Caballero | 360 | 90 | | Pícaro | 104 | 15 |
| Asesino Cruzado | 325 | 75 | | Pistolero | 99 | 48 |
| Caballero | 311 | 58 | | Bailarina | 93 | 36 |
| Asesino | 240 | 16 | | Perseguidor | 79 | 16 |
| Vinculador de Almas | 213 | 105 | | Alquimista | 76 | 10 |
| Bardo | 194 | 64 | | Erudito | 64 | 10 |
| Bioquímico | 181 | 52 | | Gitana | 57 | 10 |
| Paladín | 172 | 47 | | Sabio | 50 | 4 |
| Ministril | 169 | 38 | | Ninja | 43 | 25 |
| Gran Hechicero | 137 | 30 | | Superprincipiante | 42 | 23 |
| Cruzado | 125 | 28 | | Taekwon | 21 | 11 |

Trascendidos: 2.764 personajes (644 en el 99). Segundas clases y las de fuera del árbol: 3.602 (1.121 en el 99). El Maestro de Taekwon
es la clase con más gente arriba y dos de cada tres están en el 99; el Sacerdote y el Sumo Sacerdote, juntos, pasan de mil.

---

## 2. Cómo enfoca la comunidad sus builds

### 2.1 Primero el golpe, después todo lo demás

En cada clase el Bot de casi todos tiene el mismo golpe. Ese golpe decide los atributos, el arma, las cartas y las runas.

| Clase | El golpe del Bot | Lo que ese golpe pide |
|---|---|---|
| Lord Caballero | Golpe Expansivo 66 % (dos golpes al blanco; en el Lord Caballero, en 5×5, con 30 % menos de SP y 0,2 s de espera) | FUE; VIT para aguantar al grupo de monstruos; DES para acertar |
| Cruzado y Paladín | Cruz Sagrada 84 % y 60 % (con lanza de dos manos sube 70 % por nivel y no 35 %: 1.600 % en el 10) | Una lanza de dos manos, aunque pierda el escudo |
| Asesino Cruzado | Impacto Sónico 80 % con Imbuir Veneno Mortal 76 % (×4) | FUE; una katar con muchas ranuras, porque las cartas multiplican después del veneno |
| Perseguidor | Puñalada por la Espalda 61 % (1.400 %, nunca falla, aquí no hace falta estar detrás) | La Daga de Cazador, que le da +20 % |
| Francotirador | Disparo Doble 88 % | DES 99 y AGI 91; el arco que le da +10 % |
| Gran Hechicero | Ventisca 58 %, Trueno de Jupitel 49 %, Lanzas 43 % | INT 99 y DES 99: aquí solo la DES acorta el lanzamiento |
| Erudito | Lanzas de Hielo 88 %, de Fuego 78 %, Relámpago 75 %, con Duplicar Lanza 94 % | Cartas que suben una lanza +25 % |
| Campeón | Golpe Furioso Cuádruple 81 % y Remate Furioso 79 % | El Guante de Combo (+15 % y +20 %) y mucho SP |
| Maestro Herrero | Embestida de Carreta Veloz 73 % (1,65 × el peso de la carreta ÷ (16 − nivel), en %: 2.750 % con la carreta llena) | ATQ fijo de donde salga: el % es tan alto que cada punto rinde |
| Bioquímico | Bomba Ácida 88 % (no usa el ATQ ni el arma: usa la INT) | INT 99 y ATQ mágico, que le suma hasta +50 % |
| Maestro de Taekwon | Patada Voladora 78 % (tras un bloqueo del Desplante, 4 % por nivel de base: 396 % en el 99) | FUE; DES y SUE, que suben sus Furias y su velocidad |
| Pistolero | Secuencia Frenética 92 % (2.000 % en 5 tiros) y Desperado 55 % | DES 99 y AGI 80 |
| Sumo Sacerdote | No pega: Lex Aeterna 62 % (el golpe siguiente pega el doble) | INT, DES para lanzar rápido y VIT para no morir |

### 2.2 Los atributos: dos al máximo y uno de apoyo

La guía del juego lo dice («en el 99 da para tener unos dos atributos al máximo») y la comunidad lo hace. Lo que cambia entre perfiles
de una misma clase es el tercero.

| Estilo | Principal | Segundo | Tercero | Quiénes |
|---|---|---|---|---|
| Pega con una habilidad de cerca | FUE 90-99 | VIT 64-90 | DES 38-60 | Lord Caballero, Caballero, Paladín, Cruzado |
| Pega con ataque normal o combo | FUE 90-99 | AGI 80-90 | DES 30-40 | Asesino Cruzado, Campeón, Monje, Maestro Herrero, Pícaro, Perseguidor |
| De lejos | DES 99 | AGI 80-91 | casi nada | Francotirador (83 % igual), Cazador, Pistolero |
| Magia | INT 99 | DES 88-99 | VIT 10-30 | Gran Hechicero (96 % igual), Hechicero, Erudito, Bioquímico, Vinculador, Ninja |
| Apoyo | INT 90-99 | DES 70 o VIT 68-90 | el otro | Sumo Sacerdote y Sacerdote (tres perfiles) |
| Canciones y bailes | DES 96-99 | INT 90 (SP y la espera del Bragi) o AGI 70-80 | VIT | Ministril, Bardo, Gitana, Bailarina |
| Crítico | AGI 90 | SUE 60-67 | FUE 62 | Uno de cada cuatro Asesinos; uno de cada diez Asesinos Cruzados |

Cuatro cosas que se ven en los números:

- **La AGI solo la sube quien pega con ataque normal.** El Lord Caballero lleva AGI 11: su Golpe Expansivo tiene espera propia y la
  velocidad no lo acelera. El Asesino Cruzado, que entre un Impacto Sónico y otro pega con la katar, lleva AGI 90.
- **La VIT es de quien recibe.** Cada punto es +1 % de HP. La llevan alta el Paladín (90), el Cruzado (82), el Lord Caballero (66-79) y
  el Sumo Sacerdote (68-90). Los que pegan de lejos la dejan en 1 a 10.
- **La SUE casi no se usa.** El crítico es de pocos. La excepción es uno de cada tres Maestros de Taekwon, que la suben a 60 por otra
  razón (punto 3.7).
- **Hay perfiles armados sobre una pieza.** El Asesino Cruzado típico lleva FUE 91 y AGI 90: el Tesoro del Pícaro da Precisión +10 y
  Esquiva +10 con FUE de base 90, y ATQ +10 y Crítico +10 con AGI de base 90. El Maestro Herrero lleva FUE 99: el Hacha gigante da
  Precisión +10 y Velocidad de ataque +3 % con FUE de base 95.

### 2.3 El equipo

**El arma.** Se elige por una de estas tres cosas, en este orden:

1. *Le suma a la habilidad.* Asalto del Halcón (+10 % a Disparo Doble y Tiro Certero), Guante de Combo (+15 % a los combos y +20 % al
   Remate), Daga de Cazador (+20 % a la Puñalada), Hacha gigante (+15 % a la Embestida), Laúd oriental (+10 % a Volcán Flecha), Báculo
   de curación (+1,5 % de cura por refino). La guía del juego explica por qué rinde: ese +10 % multiplica la habilidad entera (800 %
   pasa a 880 %, no a 810 %).
2. *Tiene ranuras.* Jur Especializado [4] (ATQ 90), Espada elemental [3], Violín [3] y [4], Cuerda [3]. Con cartas de tipos distintos
   cada una multiplica a la otra.
3. *Hace conjunto con la munición.* El Cazador casi no lleva otra cosa: Arco de cazador con Flecha de Caza (+20 % al daño de lejos),
   Arco de Arquero orco con Flecha de acero (+50 %) y Arco ardiente con Flecha de fuego (+25 %).

**Los conjuntos.** Lo que se repite en casi todas las clases:

| Conjunto | Qué da entero | Quién lo lleva |
|---|---|---|
| Broquel de piedra + Bendición de Odín + Gorro de Magni | FUE +2, DEF +5 (+11 el Espadachín y los suyos), MDEF +5; el Gorro solo ya da FUE +2 | Maestro de Taekwon (8 de cada 10), Campeón, Perseguidor, y suelto en casi todos |
| Bendición de Odín + Bufanda de halcón + Calzado de Fricco | AGI +3, HP y SP +5 %; la Bufanda sola da Esquiva +15 y el Calzado AGI +2 | Maestro de Taekwon, Pistolero |
| Bendición de Odín + Botas de Vidar + Manto de Vali | VIT +5, recuperación +10 %; las Botas solas HP y SP +9 %, el Manto −15 % de daño Neutro | Sueltas, en todas las clases |
| Zapatos de marea + Bufanda de lana | HP +10 % | Lord Caballero, Paladín, Campeón y todos los que lanzan |
| Chaleco de Dragón + Manto de Dragón | AGI +5, Esquiva +15 | Francotirador (6 de cada 10), Asesino Cruzado, Perseguidor |
| Las cuatro de Goibne | VIT +5, HP +15 %, SP +5 %, DEF +5, MDEF +15, −10 % de Agua, Tierra, Fuego y Viento | Paladín y Cruzado |
| Las cinco Angelicales | HP +900, SP +100 y Assumptio solo al recibir golpes | Superprincipiante (6 a 9 de cada 10) |
| Ropa Interior + Camiseta Interior | AGI +5, Esquiva +10 (la Ropa Interior cuesta 2.000 zeny) | Asesino, Pícaro, Cazador: el conjunto del que aún no trascendió |
| Grilletes + Bola de Hierro Sangrienta | ATQ +50 de la Bola y +50 del conjunto | Maestro Herrero |

Las piezas de Goibne caen en la Guarida de los Jefes III y las Angelicales en la Guarida de los Jefes I, todas con 10 % de chance: por
eso son tan comunes.

**Las piezas sin efecto.** Es lo que más llama la atención y lo que más enseña:

- Accesorio: Anillo de plata (1.859 personajes), Anillo de oro (1.037), Anillo de calavera (686), Anillo de diamantes (216). Ninguno
  da nada. El primer accesorio con efecto, el Guante de Orleans, lo llevan 259.
- Abajo en la cabeza: Gruñido de Enojo (1.647, sin efecto) y Hoja romántica (1.048, −3 % del daño de las plantas). En el medio: Gafas
  de sol (541, 5 % de resistencia a la ceguera) y Mascarada (422, sin efecto).

El juego no dice por qué; la explicación que dan los datos está en la guía de Runas: «todo equipo que cae de un monstruo nace con 1 a 4
runas», y el de tienda y el del Edén no traen ninguna. El Edén da arma, casco, capa, botas y armadura, y nada para el accesorio, el
escudo, el medio ni abajo de la cabeza: esos espacios se llenan con lo que cae. Y lo que cae seguido son esos anillos (de 2 % a 7,5 %;
el Guante de Orleans, 0,1 %) y el Gruñido de Enojo (1 %). Cada uno llega con sus runas: entre muchos se queda el de mejores runas, y el
NPC Runas las vuelve a sortear por 2.000.000 de zeny. Se ve en los números: 9 de cada 10 personajes tienen runas en el equipo aunque
solo 4 de cada 10 de las segundas clases lleven una armadura propia. Las Gafas de sol son otra cosa: se compran por 10.000 zeny y las de
tienda no traen runas (las de la Caja Antigua Azul, sí); están para no dejar el espacio vacío.

**El refino.** Aquí nada se rompe y todo es seguro hasta +4. Cada + del arma da ATQ (+2 en un arma de nivel 1, +5 en una de nivel 3,
+7 en una de nivel 4) y cada + de la armadura da 0,7 de DEF. La comunidad hace lo que dicen esos números: el arma típica del
trascendido está en +7 (Pilar, Libro de tapa dura, Báculo perforante, Guante de Combo), +8 (Asalto del Halcón) o +9 (Jur
Especializado, Hacha gigante), y la armadura en +0, salvo las piezas de conjunto, que andan en +4 a +6.

### 2.4 Las runas

Las runas del resto del equipo son donde más se parecen todos los de una clase. La cifra es la suma típica de todo lo puesto.

| Quién | Las dos que casi todos tienen | Las que siguen |
|---|---|---|
| Pega de cerca (Lord Caballero, Maestro Herrero, Campeón, Maestro de Taekwon) | ATQ +13 a +21 (7 a 8 de cada 10) · Velocidad de ataque +4 % (6 a 8 de cada 10) | Precisión, DEF, HP |
| Katar y crítico (Asesino Cruzado) | ATQ +13 · Velocidad de ataque +4 % | Crítico +6 (66 %), Esquiva +5 |
| De lejos (Francotirador, Pistolero) | ATQ +7 a +11 · Velocidad de ataque +2 % a +5 % | Crítico, Precisión, Recuperación de SP |
| Magia (Gran Hechicero, Erudito, Bioquímico) | ATQ mágico +14 % a +26 % (8 a 9 de cada 10) · Lanzamiento −12 % (8 de cada 10) | Recuperación y Costo de SP |
| Apoyo (Sumo Sacerdote) | Lanzamiento −7 % · Recuperación de SP +24 % | ATQ mágico, Costo de SP, DEF, SP máximo |
| Aguanta (Paladín) | ATQ +9 · DEF +9 · HP +128 | Lanzamiento, Velocidad de ataque |
| Gasta mucho SP (Campeón, Gitana, Ministril) | SP máximo +8 % y +36 · Costo de SP −5 % · Recuperación de SP +28 % a +45 % | lo de su daño |

La segunda clase lleva las mismas runas pero con la mitad de valor (ATQ +5 donde el trascendido tiene +13) y con las de SP más arriba:
todavía no le alcanza el SP para su golpe.

### 2.5 Las cartas

La carta de un monstruo común cae 1 vez cada 20.000. Con eso, tienen carta en el arma el 24 % de los trascendidos y el 11 % de las
segundas clases; en la capa, el 20 % y el 4 %. Las que más hay, en todo el juego:

| Espacio | Las más puestas (personajes) | Por qué esas |
|---|---|---|
| Arma | Caballero abismal 122 · Soldado de juguete 96 · Esqueleto Arquero 81 · Mosca cazadora 55 · Papel 46 · Minorous 36 · Oso Zipper 27 | +25 % a jefes · el conjunto del arquero · +10 % de lejos · roba vida · +20 % al crítico · +15 % a grandes · ATQ +30 |
| Escudo | Alice 100 · Hodremlin 22 | −40 % del daño de los jefes (y +40 % del de los comunes) |
| Armadura | Porcellio 113 · Anolian 101 · Peco Peco 60 · Deleter Terrestre 36 | ATQ +25 · el conjunto del arquero · HP +10 % · +10 de SP por monstruo |
| Capa | Raydric 148 · Cola de dragón 124 · Salamandra 20 | −20 % de daño Neutro · el conjunto del arquero · +40 % a Tormenta de Meteoros |
| Calzado | Tritón 90 · Acidus Dorado 65 · Ferus verde 37 · Matyr 22 | el conjunto del arquero · HP y SP +4 % u +8 % · HP +10 % |
| Accesorio | Mantis 98 · Cocodrilo 89 · Zerom 85 · Siroma 22 | FUE +3 · el conjunto del arquero · DES +3 · +25 % a Lanzas de Hielo |

Lo que enseñan:

- **Sirven en cualquier mapa.** La carta de tamaño (Minorous, Esqueleto trabajador) vale contra todo monstruo de ese tamaño; la de
  raza, solo contra esa raza. La guía del juego lo mide: dos de raza y una de tamaño le ganan a tres de raza, porque abren un tipo vacío.
- **Los jefes.** La carta de arma más puesta es la del Caballero abismal y la de escudo es Alice: las dos son solo para jefes. La gente
  se arma para la Guarida de los Jefes, la Sala de MVP y la Torre sin Fin, que es de donde salen las piezas buenas.
- **Un conjunto de cartas entero.** El Francotirador es la única clase que lo junta: Soldado de juguete, Anolian, Cola de dragón, Tritón
  y Cocodrilo dan AGI +5, DES +3, +20 % al daño de lejos y +20 % de acierto perfecto.
- **Un bono que no existe.** La guía avisa que el «ATQ +X %» de un objeto vale cero en este juego. La Carta Byorgue, que dice ATQ +10 %,
  sí funciona: en el motor es +10 % de daño físico contra todos los monstruos, para el Pícaro y el Perseguidor.

### 2.6 El grupo

El grupo es de hasta 10 y da hasta +100 % de EXP a cada uno. La Bendición, el Aumentar AGI y el Assumptio cubren al grupo entero. Con
eso se entiende el reparto de clases y lo que hace cada Bot:

- **Sacerdote y Sumo Sacerdote** (1.030 personajes): Curar 100 %, Aumentar AGI 99 %, Bendición 99 %, Impositio Manus 93 %, Magníficat
  92 % y, el Sumo Sacerdote, Assumptio 93 % (la mitad del daño recibido, para todo el grupo). De golpe, Lex Aeterna: el siguiente golpe
  de otro pega el doble.
- **Vinculador de Almas:** su apoyo más puesto es el Espíritu de Asesino (71 %), que le sube 75 % el Impacto Sónico al Asesino
  o al Asesino Cruzado del grupo y le parte a la mitad la espera. Después Kaizel (revive) y los demás espíritus.
- **Bardo y Ministril:** Poema de Bragi (9 de cada 10: menos lanzamiento y menos espera para todos), Manzanas de Idun (más HP y cura) y
  Asesino del Desierto (más velocidad de ataque). **Bailarina y Gitana:** Servicio para Ti (más SP y menos gasto) y Beso de Diosa
  (más crítico). Entre los dos, Percepción Mental, el dueto que da hasta +50 % de EXP de los monstruos que mueren en su área.
- **Paladín:** Provocar 38 %, Guardia, Escudo Reflectante y las runas de DEF y HP. Es el que recibe.

---

## 3. Clase por clase

Los datos son de la banda de 90 a 99. Entre paréntesis en cada espacio, cuánta gente lleva ahí una pieza que no es del Edén. En los
atributos, el reparto de puntos de base.

### 3.1 La familia del Espadachín

### Lord Caballero · 360 personajes de nivel 90 a 99 (90 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **FUE/VIT/DES 29 %** (FUE 94, AGI 11, VIT 66, INT 1, DES 60, SUE 1) · FUE/VIT 21 % (FUE 98, AGI 21, VIT 79, INT 1, DES 40, SUE 1) · FUE/DES 16 % (FUE 99, AGI 25, VIT 41, INT 1, DES 79, SUE 1) |
| Bot, golpes | Golpe Expansivo 66 % · Provocar 24 % · Espiral Perforante 21 % · Perforar 12 % · Golpe Fulminante 9 % |
| Bot, apoyo | Aura de Espada 84 % · Lanza Dínamo 83 % · Mandoble Acelerado 69 % · Aguante 65 % · Instinto de Supervivencia 44 % · Desvío 39 % |
| Arma (76 %) | Pilar [1] +7 23 % · Claymore +6 21 % · Claymore [2] +8 7 % — cartas (las lleva el 27 %): Minorous 29 % · Esqueleto trabajador 27 % · Caballero abismal 23 % |
| Escudo (10 %) | Broquel de piedra [1] +6 80 % — cartas (las lleva el 31 %): Alice 55 % |
| Cabeza, arriba (69 %) | Gorro de Magni 26 % · Yelmo [1] +2 22 % · Yelmo de Morrigane 13 % — cartas (las lleva el 10 %): Seyren Windsor 27 % · Vanberk 27 % |
| Cabeza, medio (62 %) | Gafas de sol 19 % · Mascarada 16 % · Yelmo de aletas 11 % |
| Cabeza, abajo (71 %) | Gruñido de Enojo 44 % · Hoja romántica 22 % · Caín de hierro 15 % |
| Armadura (71 %) | Bendición de Odín [1] 20 % · Armadura de placas de meteoro [1] +6 18 % · Enlace vital [1] 14 % — cartas (las lleva el 26 %): Peco Peco 38 % · Porcellio 26 % · Deleter Terrestre 8 % |
| Capa (66 %) | Bufanda de lana [1] +6 25 % · Manto [1] 24 % · Manto de Dragón [1] +5 12 % — cartas (las lleva el 19 %): Raydric 76 % |
| Calzado (61 %) | Zapatos de marea [1] +5 24 % · Grilletes 14 % · Botas de Vidar +6 13 % — cartas (las lleva el 19 %): Acidus Dorado 45 % · Matyr 19 % · Ferus verde 19 % |
| Accesorio (88 %) | Anillo de plata 37 % · Anillo de oro 22 % · Anillo de calavera 18 % — cartas (las lleva el 13 %): Mantis 68 % |
| Runas del arma (78 %) | ATQ +6 (43 %) · Velocidad de ataque +3% (28 %) · Precisión +3 (21 %) · Crítico +2 (17 %) |
| Runas del resto (96 %) | ATQ +13 (71 %) · Velocidad de ataque +4% (63 %) · Lanzamiento -5% (50 %) · HP máximo +66 (48 %) · DEF +5 (48 %) · Costo de SP -4% (47 %) |

**El porqué.** El Golpe Expansivo es su golpe: le da dos veces al blanco y una a los que lo rodean, y en el Lord Caballero pega en
5×5, gasta 30 % menos de SP y espera 0,2 s. Como la espera es de la habilidad, la AGI no lo acelera y por eso la dejan en 11 a 25: los
puntos van a FUE, a VIT (aguanta al grupo de monstruos que junta) y a DES (cada golpe del Expansivo tiene su propia chance de
acertar). Los buffs suman lo que el % no da: Aura de Espada pone +100 fijos por golpe que no pasan por la defensa (+200 en el blanco
del Expansivo), y Lanza Dínamo da ATQ +25 % y Precisión +50. El Pilar es la lanza del Lord Caballero: pesa 560, y la Espiral
Perforante (2 de cada 10 la usan) pega con el 80 % del peso del arma. La Claymore es para quien usa Mandoble Acelerado y Desvío. En el
cuerpo buscan vida: Zapatos de marea con Bufanda de lana (HP +10 %), Peco Peco (HP +10 %), Raydric (−20 % de Neutro). Para pegar:
Porcellio (ATQ +25), Mantis (FUE +3) y Seyren Windsor en un Yelmo refinado (da tanta FUE como refino tenga, menos 6: rinde con el
casco en +7 o más).

### Caballero · 311 personajes de nivel 90 a 99 (58 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **FUE/VIT 24 %** (FUE 99, AGI 5, VIT 71, INT 1, DES 40, SUE 1) · FUE/VIT/DES 21 % (FUE 90, AGI 25, VIT 64, INT 1, DES 59, SUE 1) · FUE/AGI 19 % (FUE 95, AGI 78, VIT 20, INT 1, DES 39, SUE 1) |
| Bot, golpes | Golpe Expansivo 81 % · Provocar 21 % · Golpe Fulminante 17 % · Perforar 15 % · Impacto Explosivo 13 % |
| Bot, apoyo | Mandoble Acelerado 73 % · Aguante 57 % · Instinto de Supervivencia 16 % · Primeros Auxilios 3 % |
| Arma (47 %) | Claymore 23 % · Mandoble [2] +5 16 % · Ahlspiess +7 12 % |
| Escudo (5 %) | Broquel de piedra [1] 65 % |
| Cabeza, arriba (39 %) | Gorro de Magni 17 % · Yelmo de Morrigane 13 % · Yelmo [1] +7 6 % |
| Cabeza, medio (43 %) | Gafas de sol 23 % · Mascarada 13 % · Máscara de Duende 7 % |
| Cabeza, abajo (49 %) | Gruñido de Enojo 28 % · Hoja romántica 27 % · Caín de hierro 16 % |
| Armadura (34 %) | Cota de malla [1] 17 % · Bendición de Odín [1] 17 % · Armadura de placas [1] +6 8 % — cartas (las lleva el 11 %): Deleter Terrestre 67 % |
| Capa (30 %) | Manto [1] 29 % · Capucha [1] 19 % · Manto de Vali 16 % |
| Calzado (24 %) | Botas de Vidar 26 % · Sandalias [1] 24 % · Calzado de Fricco 13 % |
| Accesorio (84 %) | Anillo de plata 29 % · Anillo de oro 22 % · Anillo de calavera 18 % |
| Runas del arma (41 %) | ATQ +5 (15 %) · Velocidad de ataque +2% (12 %) · Precisión +3 (12 %) · Crítico +3 (10 %) |
| Runas del resto (92 %) | ATQ +5 (49 %) · Recuperación de SP +18% (41 %) · Velocidad de ataque +2% (41 %) · Costo de SP -4% (38 %) · SP máximo +3% (36 %) · DEF +4 (36 %) |

**El porqué.** Es el mismo personaje antes de renacer, con menos de todo: 8 de cada 10 usan Golpe Expansivo, pero sin el 30 % menos de
SP del Lord Caballero. Por eso sus runas son de SP (Recuperación +18 %, Costo −4 %) y la única carta de armadura que tienen es la del
Deleter Terrestre, que devuelve 10 de SP por monstruo. Uno de cada cinco va con FUE y AGI: pega con ataque normal y Mandoble Acelerado
(+30 % de velocidad). Arriba de la mitad sigue con el equipo del Edén.

### Paladín · 172 personajes de nivel 90 a 99 (47 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **FUE/VIT 25 %** (FUE 90, AGI 7, VIT 90, INT 1, DES 38, SUE 1) · FUE/AGI 13 % (FUE 95, AGI 82, VIT 2, INT 1, DES 40, SUE 1) · FUE/VIT/DES 13 % (FUE 94, AGI 1, VIT 70, INT 1, DES 66, SUE 1) |
| Bot, golpes | Cruz Sagrada 60 % · Provocar 38 % · Impacto Rápido 27 % · Golpe Fulminante 13 % · Escudo Bumerán 5 % |
| Bot, apoyo | Aguante 84 % · Guardia 58 % · Instinto de Supervivencia 51 % · Escudo Reflectante 42 % · Medicar 39 % · Aceleración de Lanza 37 % |
| Arma (87 %) | Espada elemental [3] 16 % · Lance +5 13 % · Ahlspiess +8 12 % — cartas (las lleva el 18 %): Hidra 26 % · Caballero abismal 26 % · Andre 19 % |
| Escudo (56 %) | Broquel de piedra [1] +7 60 % · Escudo potente [1] +8 20 % — cartas (las lleva el 29 %): Alice 43 % |
| Cabeza, arriba (83 %) | Yelmo de Goibne +6 29 % · Gorro de Magni +2 27 % · Yelmo [1] +7 14 % — cartas (las lleva el 8 %): Permeter 50 % |
| Cabeza, medio (65 %) | Mascarada 14 % · Gafas de sol 13 % · Cintas pequeñas 13 % |
| Cabeza, abajo (67 %) | Gruñido de Enojo 45 % · Hoja romántica 22 % · Caín de hierro 19 % |
| Armadura (80 %) | Armadura de Goibne +6 28 % · Bendición de Odín [1] +4 23 % · Enlace vital [1] 13 % — cartas (las lleva el 19 %): Peco Peco 50 % |
| Capa (78 %) | Bufanda de lana [1] +6 28 % · Hombreras de Goibne +6 26 % · Manto de Vali +4 13 % — cartas (las lleva el 15 %): Raydric 80 % |
| Calzado (80 %) | Grebas de Goibne +6 28 % · Zapatos de marea [1] +5 28 % · Botas de Vidar +4 10 % — cartas (las lleva el 15 %): Ferus verde 40 % · Congelador 30 % |
| Accesorio (94 %) | Anillo de plata 41 % · Anillo de diamantes 18 % · Anillo de oro 17 % — cartas (las lleva el 12 %): Mantis 53 % · Calentador 26 % |
| Runas del arma (73 %) | ATQ +6 (31 %) · Velocidad de ataque +2% (26 %) · Precisión +4 (19 %) · Crítico +2 (17 %) |
| Runas del resto (97 %) | ATQ +9 (71 %) · DEF +9 (68 %) · HP máximo +128 (61 %) · Lanzamiento -5% (60 %) · Velocidad de ataque +3% (60 %) · Recuperación de SP +17% (57 %) |

**El porqué.** Es el que aguanta en el grupo: VIT 90, el conjunto de Goibne (HP +15 %, DEF, MDEF y −10 % de cuatro elementos), el
Broquel de piedra +7 con Alice y las runas de DEF +9 y HP +128. Pega con Cruz Sagrada, que en este servidor sube el doble con una
lanza de dos manos (1.600 % contra 900 % en el nivel 10): de ahí que el Lance y la Ahlspiess estén entre sus armas aunque dejen sin
escudo. El que conserva el escudo usa Impacto Rápido y Guardia. La Espada elemental tiene 3 ranuras.

### Cruzado · 125 personajes de nivel 90 a 99 (28 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **FUE/VIT 28 %** (FUE 90, AGI 9, VIT 82, INT 5, DES 38, SUE 1) · FUE/AGI 27 % (FUE 97, AGI 89, VIT 5, INT 1, DES 30, SUE 1) · FUE/VIT/DES 8 % (FUE 83, AGI 16, VIT 83, INT 12, DES 53, SUE 1) |
| Bot, golpes | Cruz Sagrada 84 % · Provocar 34 % · Golpe Fulminante 28 % · Impacto Explosivo 11 % · Gran Cruz 8 % |
| Bot, apoyo | Aguante 78 % · Aceleración de Lanza 45 % · Guardia 43 % · Medicar 38 % · Instinto de Supervivencia 22 % · Encoger 21 % |
| Arma (61 %) | Lance 36 % · Ahlspiess +7 17 % |
| Escudo (42 %) | Broquel de piedra [1] 37 % · Escudo 17 % · Escudo espejado +3 10 % |
| Cabeza, arriba (52 %) | Yelmo de Goibne +6 17 % · Gorro de Magni 12 % · Yelmo de Morrigane 11 % |
| Cabeza, medio (46 %) | Gafas de sol 18 % · Máscara de grito 14 % · Mascarada 12 % |
| Cabeza, abajo (51 %) | Hoja romántica 34 % · Gruñido de Enojo 31 % · Máscara antigripal 14 % |
| Armadura (48 %) | Armadura de Goibne +7 22 % · Bendición de Odín [1] 20 % · Coraza de Furia Llameante 13 % |
| Capa (46 %) | Manto [1] 21 % · Hombreras de Goibne +6 19 % · Manto 12 % |
| Calzado (38 %) | Grebas de Goibne +6 26 % · Botas de Vidar 19 % · Calzado de Fricco 13 % |
| Accesorio (85 %) | Anillo de plata 36 % · Anillo de calavera 25 % · Anillo de oro 25 % |
| Runas del arma (38 %) | Crítico +1 (14 %) · Precisión +4 (12 %) · ATQ +2 (11 %) · Velocidad de ataque +1% (9 %) |
| Runas del resto (93 %) | ATQ +5 (48 %) · Recuperación de SP +17% (46 %) · Lanzamiento -3% (42 %) · DEF +5 (42 %) · Crítico +2 (42 %) · HP máximo +69 (41 %) |

**El porqué.** La Cruz Sagrada con lanza de dos manos es casi todo (84 %): el arma más puesta es el Lance de tienda (120.000 zeny),
con Aceleración de Lanza. Hay dos repartos parejos: FUE y VIT, para aguantar, y FUE y AGI, para el que pega con ataque normal entre
cruces.

### 3.2 La familia del Ladrón

### Asesino Cruzado · 325 personajes de nivel 90 a 99 (75 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **FUE/AGI 41 %** (FUE 91, AGI 90, VIT 12, INT 1, DES 26, SUE 14) · FUE/AGI/DES 16 % (FUE 90, AGI 70, VIT 23, INT 1, DES 56, SUE 1) · AGI/SUE/FUE 11 % (FUE 62, AGI 90, VIT 12, INT 1, DES 21, SUE 67) |
| Bot, golpes | Impacto Sónico 80 % · Robar 11 % · Destructor de Almas 11 % · Asalto Meteórico 4 % · Estallido Venenoso 3 % |
| Bot, apoyo | Imbuir Veneno Mortal 76 % · Desintoxicación 41 % · Reacción Venenosa 14 % · Imbuir Veneno 6 % · Ocultamiento 4 % · Primeros Auxilios 4 % |
| Arma (86 %) | Jur Especializado [4] +9 20 % · Infiltrado +7 17 % · Escama Dracónica +6 9 % — cartas (las lleva el 35 %): Papel 47 % · Esqueleto soldado 16 % · Caballero abismal 16 % |
| Mano izquierda (6 %) | Espada elemental [3] +7 35 % · Bisturí [3] +7 30 % |
| Cabeza, arriba (79 %) | Yelmo de Morrigane 39 % · Gorro de Magni 15 % · Diadema de Fricca 5 % |
| Cabeza, medio (66 %) | Mascarada 31 % · Gafas de sol 14 % · Orejas élficas 10 % |
| Cabeza, abajo (76 %) | Gruñido de Enojo 49 % · Hoja romántica 26 % · Máscara de asesino 7 % |
| Armadura (74 %) | Chaleco de Dragón [1] +6 31 % · Bendición de Odín [1] 15 % · Ropa Interior 10 % — cartas (las lleva el 24 %): Porcellio 48 % · Picky 12 % |
| Capa (77 %) | Manto de Dragón [1] +5 31 % · Manto [1] 16 % · Camiseta Interior +2 10 % — cartas (las lleva el 12 %): Raydric 39 % · Aliot 23 % |
| Calzado (68 %) | Grilletes +4 14 % · Calzado [1] 14 % · Zapatos de marea [1] +5 12 % — cartas (las lleva el 15 %): Matyr 26 % · Soldado arcabucero 26 % · Acidus Dorado 26 % |
| Accesorio (95 %) | Tesoro del Pícaro 40 % · Anillo de plata 25 % · Anillo de diamantes 12 % — cartas (las lleva el 6 %): Mantis 68 % |
| Runas del arma (82 %) | ATQ +6 (42 %) · Velocidad de ataque +2% (33 %) · Crítico +3 (29 %) · Precisión +3 (21 %) |
| Runas del resto (97 %) | ATQ +13 (74 %) · Velocidad de ataque +4% (68 %) · Crítico +6 (66 %) · Esquiva +5 (50 %) · Recuperación de SP +16% (48 %) · Precisión +5 (47 %) |

**El porqué.** Impacto Sónico (920 % en el nivel 10 para él; 1.012 % con Aceleración Sónica) con Imbuir Veneno Mortal: el veneno
multiplica el golpe por 4 y las cartas multiplican después. Por eso el arma más puesta es la Jur Especializado, de solo 90 de ATQ pero
con 4 ranuras y refinada a +9 (es de nivel 1: el refino más barato). La katar duplica el crítico, y entre un Impacto y otro pegan con
ataque normal: de ahí la AGI 90, la Carta Papel (+20 % al daño crítico), el Yelmo de Morrigane (SUE +2, ATQ +3) y las runas de Crítico
+6. El reparto FUE 91 y AGI 90 es el del Tesoro del Pícaro, que con las dos en 90 da Precisión +10, Esquiva +10, ATQ +10 y Crítico
+10. Chaleco y Manto de Dragón (AGI +5, Esquiva +15) porque no lleva escudo y vive de esquivar. El Infiltrado da +50 % contra
humanoides.

### Asesino · 240 personajes de nivel 90 a 99 (16 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **FUE/AGI 46 %** (FUE 92, AGI 84, VIT 1, INT 1, DES 31, SUE 2) · AGI/FUE/SUE 24 % (FUE 63, AGI 90, VIT 12, INT 1, DES 30, SUE 60) · FUE/AGI/DES 15 % (FUE 84, AGI 73, VIT 20, INT 1, DES 55, SUE 1) |
| Bot, golpes | Impacto Sónico 91 % · Robar 17 % · Envenenamiento 11 % · Polvo de Veneno 9 % · Estallido Venenoso 8 % |
| Bot, apoyo | Desintoxicación 35 % · Reacción Venenosa 22 % · Imbuir Veneno 18 % · Primeros Auxilios 7 % · Ocultamiento 6 % |
| Arma (66 %) | Jamadhar +5 28 % · Jur [2] 12 % · Infiltrado +5 12 % — cartas (las lleva el 17 %): Esqueleto soldado 22 % · Crótalo 19 % |
| Cabeza, arriba (53 %) | Yelmo de Morrigane 25 % · Gorro de Magni 15 % · Bandana 5 % |
| Cabeza, medio (52 %) | Gafas de sol 38 % · Cara de póker 11 % · Gafas de friki 7 % |
| Cabeza, abajo (52 %) | Gruñido de Enojo 29 % · Hoja romántica 28 % · Máscara antigripal 20 % |
| Armadura (38 %) | Ropa Interior 33 % · Bendición de Odín [1] 16 % · Traje de Trotamundos [1] 9 % |
| Capa (39 %) | Camiseta Interior 34 % · Manto [1] 15 % · Bufanda de halcón 13 % |
| Calzado (31 %) | Tacones de cristal 24 % · Calzado de Fricco 19 % · Sandalias [1] 16 % |
| Accesorio (85 %) | Anillo de plata 27 % · Anillo de calavera 18 % · Tesoro del Pícaro 18 % |
| Runas del arma (43 %) | Velocidad de ataque +2% (15 %) · Precisión +2 (15 %) · Crítico +2 (13 %) · ATQ +4 (13 %) |
| Runas del resto (96 %) | Crítico +3 (50 %) · Velocidad de ataque +3% (46 %) · ATQ +5 (46 %) · Esquiva +4 (42 %) · Precisión +5 (41 %) · DEF +4 (34 %) |

**El porqué.** Lo mismo sin el veneno: Impacto Sónico en 9 de cada 10. El arma es la Jamadhar de tienda (74.400 zeny) y el cuerpo, el
conjunto barato de Ropa Interior y Camiseta Interior (AGI +5, Esquiva +10). Uno de cada cuatro es de crítico (AGI 90, SUE 60): pega
solo con ataque normal y no depende del SP.

### Perseguidor · 79 personajes de nivel 90 a 99 (16 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **FUE/AGI 32 %** (FUE 93, AGI 91, VIT 11, INT 1, DES 36, SUE 1) · FUE/AGI/DES 23 % (FUE 83, AGI 70, VIT 20, INT 1, DES 60, SUE 1) · INT/DES 15 % (FUE 1, AGI 1, VIT 5, INT 99, DES 96, SUE 1) |
| Bot, golpes | Puñalada por la Espalda 61 % · Robar Moneda 20 % · Patada Voladora 19 % · Robar 15 % · Bomba Ácida 15 % |
| Bot, apoyo | Preservar 65 % · Desintoxicación 47 % · Sigilo 29 % · Contrainstinto 18 % |
| Arma (89 %) | Daga de Cazador [3] +7 64 % · Bisturí [3] +7 9 % · Espada elemental [3] +6 9 % — cartas (las lleva el 21 %): Minorous 47 % |
| Escudo (78 %) | Broquel de piedra [1] 76 % · Vambrace [1] 13 % |
| Cabeza, arriba (82 %) | Gorro de Magni 31 % · Yelmo de Morrigane 17 % · Diadema de Fricca 8 % |
| Cabeza, medio (68 %) | Mascarada 20 % · Orejas élficas 15 % · Cintas pequeñas 13 % |
| Cabeza, abajo (76 %) | Gruñido de Enojo 52 % · Hoja romántica 30 % |
| Armadura (82 %) | Bendición de Odín [1] 35 % · Chaleco de Dragón [1] +2 31 % — cartas (las lleva el 23 %): Byorgue 53 % |
| Capa (85 %) | Manto de Dragón [1] +4 34 % · Bufanda de halcón 18 % · Manto [1] 15 % |
| Calzado (63 %) | Calzado de Fricco 22 % · Sandalias [1] 14 % · Calzado [1] 12 % |
| Accesorio (94 %) | Anillo de plata 34 % · Anillo de oro 16 % · Tesoro del Pícaro 15 % |
| Runas del arma (89 %) | Velocidad de ataque +2% (47 %) · ATQ +5 (41 %) · Precisión +5 (25 %) · Crítico +2 (19 %) |
| Runas del resto (97 %) | Velocidad de ataque +4% (71 %) · ATQ +12 (70 %) · Crítico +3 (62 %) · Costo de SP -5% (59 %) · SP máximo +4% (56 %) · Lanzamiento -4% (54 %) |

**El porqué.** La Puñalada por la Espalda nunca falla y aquí no pide estar detrás: 1.400 % en el nivel 10. La Daga de Cazador le suma
20 %, tiene 3 ranuras y suelta sola un Golpe Fulminante; la lleva el 64 %. La Carta Byorgue es +10 % de daño físico solo para ellos.
Lleva escudo, así que entra el conjunto del Broquel de piedra con la Bendición de Odín y el Gorro de Magni. Preservar (65 %) es para
no perder la habilidad copiada con Plagio, que aquí se elige gratis con el NPC Aprender Plagio, en Prontera: un 15 % va con INT 99 y
DES 96 y pega con Bomba Ácida copiada (está en el 15 % de los Bots), y un 19 % tiene Patada Voladora.

### Pícaro · 104 personajes de nivel 90 a 99 (15 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **AGI/FUE 39 %** (FUE 88, AGI 90, VIT 5, INT 1, DES 35, SUE 1) · AGI/FUE/DES 25 % (FUE 80, AGI 90, VIT 8, INT 1, DES 53, SUE 1) · DES/AGI 13 % (FUE 1, AGI 86, VIT 13, INT 1, DES 99, SUE 1) |
| Bot, golpes | Puñalada por la Espalda 61 % · Robar Moneda 27 % · Robar 19 % · Disparo Doble 13 % |
| Bot, apoyo | Desintoxicación 28 % · Primeros Auxilios 5 % |
| Arma (34 %) | Gladius [3] +7 23 % · Arco de Gakkung [1] 17 % · Arco ardiente [1] +6 14 % |
| Escudo (59 %) | Broquel de piedra [1] 54 % · Broquel [1] 21 % · Vambrace [1] 11 % |
| Cabeza, arriba (45 %) | Gorro de Magni 17 % · Manzana de Arquero 13 % |
| Cabeza, medio (43 %) | Gafas de sol 27 % · Máscara de grito 18 % · Mascarada 13 % |
| Cabeza, abajo (58 %) | Hoja romántica 45 % · Gruñido de Enojo 23 % · Máscara antigripal 22 % |
| Armadura (40 %) | Ropa Interior 50 % · Bendición de Odín [1] 14 % |
| Capa (45 %) | Camiseta Interior 45 % · Manto [1] 19 % · Capucha [1] 11 % |
| Accesorio (85 %) | Anillo de plata 25 % · Anillo de calavera 20 % · Anillo de oro 20 % |
| Runas del arma (34 %) | ATQ +5 (14 %) · Crítico +2 (10 %) · Precisión +3 (9 %) · Velocidad de ataque +2% (7 %) |
| Runas del resto (95 %) | Velocidad de ataque +4% (59 %) · ATQ +8 (55 %) · Esquiva +6 (50 %) · SP máximo +4% (42 %) · Costo de SP -3% (42 %) · HP máximo +54 (38 %) |

**El porqué.** Puñalada por la Espalda (61 %) con una Gladius de 3 ranuras, o arco con Disparo Doble (el reparto DES y AGI, 13 %).
Casi todo lo demás es el conjunto de Ropa Interior y Camiseta Interior y las runas de Velocidad de ataque y Esquiva.

### 3.3 La familia del Arquero

### Francotirador · 513 personajes de nivel 90 a 99 (114 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **DES/AGI 83 %** (FUE 1, AGI 91, VIT 10, INT 1, DES 99, SUE 1) · DES/AGI/SUE 5 % (FUE 1, AGI 80, VIT 1, INT 1, DES 86, SUE 65) · DES/INT 2 % (FUE 7, AGI 36, VIT 1, INT 71, DES 99, SUE 6) |
| Bot, golpes | Disparo Doble 88 % · Tiro Certero 27 % · Asalto del Halcón 6 % · Bombardeo Feroz 5 % · Flecha de Empuje 4 % |
| Bot, apoyo | Mejorar Concentración 99 % · Visión Total 98 % · Caminante del Viento 97 % · Primeros Auxilios 1 % |
| Arma (84 %) | Asalto del Halcón [2] +8 56 % · Arco de Arquero orco +7 23 % · Arco de cazador +7 10 % — cartas (las lleva el 41 %): Soldado de juguete 55 % · Esqueleto Arquero 47 % · Caballero abismal 16 % |
| Cabeza, arriba (82 %) | Manzana de Arquero +3 67 % · Yelmo de Morrigane 8 % · Gorro de Ulle [1] +7 3 % — cartas (las lleva el 4 %): Regalo Misterioso 44 % |
| Cabeza, medio (80 %) | Binoculares 60 % · Gafas de sol 9 % · Mascarada 7 % |
| Cabeza, abajo (82 %) | Gruñido de Enojo 45 % · Hoja romántica 25 % · Máscara de mafioso 9 % |
| Armadura (77 %) | Chaleco de Dragón [1] +6 58 % · Mallas [1] +4 14 % · Malla Mejorada [1] +4 8 % — cartas (las lleva el 40 %): Anolian 64 % · Porcellio 18 % · Venatu 4 % |
| Capa (76 %) | Manto de Dragón [1] +6 64 % · Bufanda de lana [1] +6 13 % · Camiseta Interior 6 % — cartas (las lleva el 39 %): Cola de dragón 81 % · Baphomet Jr. 5 % · Raydric 5 % |
| Calzado (67 %) | Zapatos de marea [1] 31 % · Grilletes 15 % · Calzado de Fricco 14 % — cartas (las lleva el 32 %): Tritón 82 % · Acidus Dorado 10 % · Matyr 5 % |
| Accesorio (97 %) | Guante de Orleans [1] 29 % · Anillo de plata 27 % · Anillo de oro 15 % — cartas (las lleva el 29 %): Cocodrilo 62 % · Zerom 38 % · Kukre 7 % |
| Runas del arma (78 %) | Velocidad de ataque +2% (29 %) · ATQ +5 (27 %) · Crítico +2 (19 %) · Precisión +3 (19 %) |
| Runas del resto (99 %) | ATQ +11 (77 %) · Velocidad de ataque +5% (74 %) · Crítico +4 (58 %) · Recuperación de SP +18% (52 %) · Esquiva +5 (51 %) · Costo de SP -4% (50 %) |

**El porqué.** Es la clase donde todos hacen lo mismo: 83 % con DES 99 y AGI 91, Disparo Doble en el Bot y los tres buffs puestos
(Visión Total da +5 a todos los atributos, ATQ +20 %, Crítico +10 y Precisión +30). Con arco, la DES ocupa el lugar de la FUE en el
ataque, así que cada pieza suma DES: Manzana de Arquero (+3), Binoculares (+1), Guante de Orleans (+2) con Zerom (+3). El Asalto del
Halcón da +10 % al Disparo Doble y tiene 2 ranuras: una para el Soldado de juguete, que cierra el conjunto de cartas del arquero
(+20 % de lejos), y otra para el Esqueleto Arquero (+10 % de lejos). Chaleco y Manto de Dragón por la AGI +5.

### Cazador · 440 personajes de nivel 90 a 99 (75 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **DES/AGI 74 %** (FUE 1, AGI 86, VIT 1, INT 1, DES 99, SUE 1) · DES/AGI/FUE 9 % (FUE 59, AGI 70, VIT 20, INT 1, DES 99, SUE 1) · AGI/DES/SUE 5 % (FUE 1, AGI 79, VIT 1, INT 32, DES 65, SUE 60) |
| Bot, golpes | Disparo Doble 96 % · Bombardeo Feroz 28 % · Lluvia de Flechas 22 % · Flecha de Empuje 8 % · Flecha Ilusoria 6 % |
| Bot, apoyo | Mejorar Concentración 96 % · Primeros Auxilios 3 % |
| Arma (51 %) | Arco de cazador +4 43 % · Arco de Arquero orco +6 28 % · Arco ardiente [1] +5 17 % |
| Cabeza, arriba (42 %) | Manzana de Arquero 47 % · Yelmo de Morrigane 11 % · Sombrero [1] 4 % |
| Cabeza, medio (46 %) | Gafas de sol 31 % · Binoculares 24 % · Máscara de grito 8 % |
| Cabeza, abajo (53 %) | Gruñido de Enojo 36 % · Hoja romántica 27 % · Máscara antigripal 17 % |
| Armadura (27 %) | Ropa Interior 32 % · Mallas [1] 27 % · Bendición de Odín [1] 13 % |
| Capa (22 %) | Camiseta Interior 45 % · Bufanda de halcón 14 % · Manto de Ragamuffin 11 % |
| Calzado (21 %) | Calzado de Fricco 26 % · Sandalias [1] 23 % · Calzado [1] 11 % |
| Accesorio (83 %) | Anillo de plata 31 % · Anillo de oro 19 % · Anillo de calavera 16 % — cartas (las lleva el 3 %): Zerom 50 % |
| Runas del arma (34 %) | Velocidad de ataque +2% (10 %) · ATQ +3 (10 %) · Crítico +2 (8 %) · Precisión +3 (7 %) |
| Runas del resto (91 %) | Velocidad de ataque +2% (44 %) · ATQ +5 (43 %) · Precisión +4 (37 %) · Recuperación de SP +16% (35 %) · Crítico +2 (34 %) · Costo de SP -3% (32 %) |

**El porqué.** El mismo plan con lo que hay antes de renacer: arco que hace conjunto con su flecha. El Arco de cazador es de tienda
(128.000 zeny) y con la Flecha de Caza da +20 %; el Arco de Arquero orco con la Flecha de acero da +50 %, pero cae con 0,04 %. Tres de
cada cuatro siguen con armadura, capa y calzado del Edén.

### Ministril · 169 personajes de nivel 90 a 99 (38 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **DES/INT 28 %** (FUE 1, AGI 1, VIT 13, INT 91, DES 98, SUE 1) · DES/AGI 22 % (FUE 1, AGI 79, VIT 30, INT 2, DES 99, SUE 1) · DES/INT/VIT 10 % (FUE 1, AGI 2, VIT 63, INT 70, DES 90, SUE 1) |
| Bot, golpes | Volcán Flecha 51 % · Disparo Doble 21 % · Ataque Musical 20 % · Percepción Mental 15 % · Disonancia 5 % |
| Bot, apoyo | Mejorar Concentración 92 % · Poema de Bragi 92 % · Manzanas de Idun 73 % · Asesino del Desierto 69 % · Tablatura Perfecta 24 % · Beso de Diosa 8 % |
| Arma (76 %) | Laúd oriental +5 34 % · Arpa [1] 16 % · Bajo [1] +4 8 % |
| Escudo (71 %) | Broquel de piedra [1] 57 % · Vambrace [1] 13 % · Servidor de Orleans [1] 13 % |
| Cabeza, arriba (62 %) | Manzana de Arquero 25 % · Diadema de Fricca 15 % · Gorro de Magni 8 % |
| Cabeza, medio (44 %) | Binoculares 27 % · Mascarada 14 % · Cintas pequeñas 11 % |
| Cabeza, abajo (61 %) | Gruñido de Enojo 48 % · Hoja romántica 38 % · Máscara antigripal 5 % |
| Armadura (50 %) | Mallas [1] 22 % · Bendición de Odín [1] 20 % · Malla Mejorada [1] 16 % |
| Capa (48 %) | Bufanda de lana [1] 28 % · Manto de Vali 12 % · Capucha [1] 11 % — cartas (las lleva el 9 %): Raydric 71 % |
| Calzado (51 %) | Zapatos de marea [1] 31 % · Calzado [1] 13 % · Botas de Vidar 13 % |
| Accesorio (91 %) | Anillo de plata 48 % · Anillo de oro 22 % · Anillo de calavera 20 % |
| Runas del arma (75 %) | ATQ +4 (30 %) · Velocidad de ataque +2% (28 %) · Precisión +4 (18 %) · Crítico +2 (15 %) |
| Runas del resto (99 %) | Recuperación de SP +28% (59 %) · DEF +6 (55 %) · Lanzamiento -4% (53 %) · SP máximo +18 (51 %) · HP máximo +66 (50 %) · ATQ +8 (50 %) |

**El porqué.** Dos personajes distintos. El de DES e INT (28 %) pega con Volcán Flecha (1.800 % en el nivel 10 para el Ministril) y el
Laúd oriental, que le da +10 %; la INT es su SP y además acorta la espera del Poema de Bragi (1 % cada 5 de INT). El de DES y AGI
(22 %) pega con Disparo Doble. Los dos tocan para el grupo: Bragi 92 %, Manzanas de Idun 73 %, Asesino del Desierto 69 %. Sus runas
son de SP (Recuperación +28 %).

### Bardo · 194 personajes de nivel 90 a 99 (64 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **DES/AGI 28 %** (FUE 1, AGI 71, VIT 30, INT 26, DES 99, SUE 1) · DES/INT 26 % (FUE 1, AGI 1, VIT 7, INT 91, DES 96, SUE 1) · DES/INT/VIT 11 % (FUE 1, AGI 1, VIT 67, INT 73, DES 80, SUE 1) |
| Bot, golpes | Disparo Doble 40 % · Ataque Musical 34 % · Disonancia 16 % · Percepción Mental 6 % |
| Bot, apoyo | Poema de Bragi 89 % · Mejorar Concentración 84 % · Manzanas de Idun 69 % · Asesino del Desierto 67 % · Tablatura Perfecta 23 % · Servicio para Ti 7 % |
| Arma (74 %) | Violín [3] 29 % · Laúd oriental 13 % · Violín [4] 12 % |
| Escudo (36 %) | Broquel de piedra [1] 77 % · Vambrace [1] 13 % · Broquel [1] 7 % |
| Cabeza, arriba (50 %) | Manzana de Arquero 16 % · Gorro de Magni 9 % · Flor Elegante 8 % |
| Cabeza, medio (31 %) | Gafas de sol 13 % · Máscara de Duende 13 % · Mascarada 12 % |
| Cabeza, abajo (45 %) | Gruñido de Enojo 36 % · Hoja romántica 33 % · Máscara de mafioso 9 % |
| Armadura (31 %) | Sobretodo 23 % · Bendición de Odín [1] 20 % · Mallas [1] 18 % |
| Capa (21 %) | Camiseta Interior 25 % · Capucha [1] 20 % · Manto de Vali 18 % |
| Calzado (21 %) | Sandalias [1] 27 % · Tacones de cristal 15 % · Botas de Vidar 15 % |
| Accesorio (81 %) | Anillo de plata 39 % · Anillo de calavera 24 % · Anillo de oro 21 % |
| Runas del arma (42 %) | ATQ +4 (15 %) · Precisión +4 (12 %) · Velocidad de ataque +2% (10 %) · Crítico +3 (10 %) |
| Runas del resto (92 %) | Recuperación de SP +28% (47 %) · Velocidad de ataque +2% (43 %) · Costo de SP -4% (41 %) · DEF +4 (38 %) · ATQ +3 (37 %) · SP máximo +6% (37 %) |

**El porqué.** Igual que el Ministril, sin Volcán Flecha: pega con Disparo Doble y Ataque Musical y toca Bragi (89 %). El arma es un
Violín de 3 o 4 ranuras, porque no hay otra mejor a mano antes de renacer.

### Gitana · 57 personajes de nivel 90 a 99 (10 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **DES/INT 26 %** (FUE 1, AGI 1, VIT 1, INT 90, DES 99, SUE 1) · DES/VIT/INT 12 % (FUE 1, AGI 1, VIT 75, INT 60, DES 78, SUE 1) · DES/AGI 11 % (FUE 1, AGI 84, VIT 38, INT 1, DES 99, SUE 1) |
| Bot, golpes | Percepción Mental 33 % · Volcán Flecha 32 % · Disparo Doble 21 % · Flecha Honda 18 % · Baile Feo 12 % |
| Bot, apoyo | Mejorar Concentración 91 % · Servicio para Ti 88 % · Beso de Diosa 79 % · Ballet en Foco 35 % |
| Arma (63 %) | Látigo de zanahoria +2 22 % · Cuerda [3] 14 % · Látigo de Rante 14 % |
| Escudo (60 %) | Broquel de piedra [1] 68 % |
| Cabeza, arriba (53 %) | Manzana de Arquero 17 % |
| Cabeza, abajo (56 %) | Gruñido de Enojo 38 % · Hoja romántica 25 % |
| Armadura (40 %) | Mallas [1] 22 % · Chaleco de Dragón [1] 22 % |
| Capa (47 %) | Bufanda de lana [1] 30 % · Manto de Dragón [1] 26 % · Manto de Vali 19 % |
| Calzado (37 %) | Zapatos de marea [1] 24 % |
| Accesorio (91 %) | Anillo de plata 63 % · Anillo de calavera 23 % · Anillo de oro 19 % |
| Runas del arma (49 %) | ATQ +4 (30 %) · Precisión +3 (19 %) · Crítico +2 (12 %) · Velocidad de ataque +2% (11 %) |
| Runas del resto (96 %) | Costo de SP -5% (68 %) · Recuperación de SP +45% (58 %) · HP máximo +70 (56 %) · ATQ +7 (49 %) · Velocidad de ataque +2% (46 %) · Crítico +3 (44 %) |

**El porqué.** DES e INT para Volcán Flecha (1.140 % en el nivel 10 para ella) y para el SP. Baila Servicio para Ti (88 %) y Beso de
Diosa (79 %), y un tercio pone en el Bot Percepción Mental, el dueto de EXP con el Bardo. Las runas son las de quien no le alcanza el
SP: Costo −5 %, Recuperación +45 %.

### Bailarina · 93 personajes de nivel 90 a 99 (36 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **DES/AGI 30 %** (FUE 1, AGI 72, VIT 26, INT 21, DES 99, SUE 1) · DES/INT 22 % (FUE 1, AGI 1, VIT 1, INT 89, DES 92, SUE 1) · INT/DES/VIT 17 % (FUE 1, AGI 2, VIT 66, INT 80, DES 72, SUE 1) |
| Bot, golpes | Flecha Honda 38 % · Disparo Doble 32 % · Percepción Mental 27 % · Baile Feo 16 % · Nomeolvides 10 % |
| Bot, apoyo | Mejorar Concentración 83 % · Servicio para Ti 77 % · Beso de Diosa 67 % · Ballet en Foco 34 % · Poema de Bragi 8 % · Manzanas de Idun 5 % |
| Arma (65 %) | Cuerda [3] 42 % · Cuerda [4] 12 % · Látigo de Llamas Rojas 8 % |
| Escudo (29 %) | Broquel de piedra [1] 63 % · Vambrace [1] 22 % |
| Cabeza, arriba (33 %) | Manzana de Arquero 16 % |
| Cabeza, medio (19 %) | Gafas de sol 39 % |
| Cabeza, abajo (41 %) | Hoja romántica 39 % · Gruñido de Enojo 32 % · Máscara antigripal 13 % |
| Armadura (27 %) | Bendición de Odín [1] 20 % |
| Accesorio (68 %) | Anillo de plata 49 % · Anillo de calavera 24 % · Anillo de oro 16 % |
| Runas del arma (31 %) | ATQ +7 (11 %) · Crítico +1 (10 %) · Velocidad de ataque +2% (9 %) · Precisión +3 (8 %) |
| Runas del resto (87 %) | Recuperación de SP +18% (40 %) · Esquiva +4 (35 %) · ATQ +3 (34 %) · Costo de SP -5% (32 %) · HP máximo +57 (31 %) · Lanzamiento -4% (29 %) |

**El porqué.** Pega con Flecha Honda y Disparo Doble, con una Cuerda de 3 ranuras. Casi sin equipo propio: es un personaje de apoyo
que se lleva en el grupo por sus bailes.

### 3.4 La familia del Mago

### Gran Hechicero · 137 personajes de nivel 90 a 99 (30 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **INT/DES 96 %** (FUE 1, AGI 1, VIT 20, INT 99, DES 99, SUE 1) |
| Bot, golpes | Ventisca 58 % · Trueno de Jupitel 49 % · Lanzas de Fuego 43 % · Lanzas de Hielo 39 % · Tormenta de Meteoros 24 % |
| Bot, apoyo | Amplificación Mística 96 % · Protección Arcana 87 % · Barrera de Protección 17 % · Visión 8 % · Destello de Visión 4 % · Primeros Auxilios 4 % |
| Arma (89 %) | Báculo perforante +7 39 % · Varita de hueso de Lich [2] +8 34 % · Varita [4] 6 % — cartas (las lleva el 20 %): Nigromante 75 % |
| Escudo (84 %) | Broquel de piedra [1] 42 % · Servidor de Orleans [1] 33 % · Vambrace [1] 14 % |
| Cabeza, arriba (79 %) | Diadema de Fricca 32 % · Manzana de Arquero 15 % · Cinta de Morpheus 9 % — cartas (las lleva el 13 %): Kathryne Keyron 64 % |
| Cabeza, medio (65 %) | Mascarada 25 % · Cintas pequeñas 18 % · Orejas élficas 15 % |
| Cabeza, abajo (71 %) | Gruñido de Enojo 48 % · Hoja romántica 32 % · Nariz de payaso 6 % |
| Armadura (71 %) | Túnica de Seda [1] 22 % · Túnica de plata [1] 13 % · Bendición de Odín [1] 13 % |
| Capa (69 %) | Bufanda de lana [1] 36 % · Capucha [1] 15 % · Manto de Ragamuffin 11 % — cartas (las lleva el 27 %): Salamandra 77 % |
| Calzado (69 %) | Zapatos de marea [1] 34 % · Sandalias [1] 17 % · Calzado [1] 15 % — cartas (las lleva el 16 %): Acidus Dorado 67 % |
| Accesorio (94 %) | Anillo de plata 43 % · Guante de Orleans [1] 34 % · Anillo de oro 22 % — cartas (las lleva el 14 %): Zerom 61 % |
| Runas del arma (91 %) | ATQ mágico +6% (56 %) · Lanzamiento -4% (45 %) · Costo de SP -3% (24 %) · Recuperación de SP +12% (14 %) |
| Runas del resto (96 %) | ATQ mágico +20% (87 %) · Lanzamiento -12% (85 %) · Recuperación de SP +14% (55 %) · Costo de SP -4% (48 %) · DEF +3 (45 %) · SP máximo +16 (44 %) |

**El porqué.** 96 % con INT 99 y DES 99. En este juego solo la DES acorta el lanzamiento (la barra dura (150 − DES) ÷ 150 del tiempo
de base) y la INT es el daño. Lo que el equipo suma va a esas dos cosas: runas de ATQ mágico +20 % y Lanzamiento −12 %, Amplificación
Mística (+20 %), Guante de Orleans con Zerom (DES +5), Diadema de Fricca (INT +2), la Carta Kathryne Keyron (−1 % de lanzamiento por
refino del casco). El Báculo perforante ignora 10 % de la MDEF y 1 % más por refino; la Varita de hueso de Lich da ATQ mágico +20 % y
2 ranuras. Lleva escudo porque el báculo es de una mano. La Salamandra en la capa es +40 % a Tormenta de Meteoros. La Manzana de
Arquero (DES +3) no es solo del arquero: la llevan también los que lanzan. La VIT queda en 20: la guía del juego midió que con DES 99
la Ventisca sale 18 % más veces que con DES 70, a cambio de un tercio de la vida y el doble de pociones, y llama a DES 90 el punto
medio. La comunidad eligió el daño.

### Hechicero · 121 personajes de nivel 90 a 99 (8 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **INT/DES 89 %** (FUE 1, AGI 1, VIT 11, INT 99, DES 91, SUE 1) · INT/DES/VIT 6 % (FUE 1, AGI 1, VIT 62, INT 95, DES 70, SUE 1) |
| Bot, golpes | Lanzas de Fuego 60 % · Ventisca 59 % · Lanzas de Hielo 50 % · Trueno de Jupitel 38 % · Relámpago 31 % |
| Bot, apoyo | Protección Arcana 41 % · Destello de Visión 12 % · Visión 8 % · Primeros Auxilios 7 % · Barrera de Protección 7 % · Barrera de Hielo 5 % |
| Arma (39 %) | Báculo [3] 15 % · Liberación de deseo +2 13 % · Varita [4] 11 % |
| Escudo (67 %) | Broquel de piedra [1] 46 % · Vambrace [1] 25 % · Vambrace 22 % |
| Cabeza, arriba (51 %) | Diadema de Fricca 27 % · Manzana de Arquero 10 % · Cinta de Morpheus 8 % |
| Cabeza, medio (42 %) | Gafas de sol 41 % |
| Cabeza, abajo (55 %) | Gruñido de Enojo 37 % · Hoja romántica 36 % · Máscara antigripal 13 % |
| Armadura (36 %) | Túnica de Seda [1] 23 % · Bendición de Odín [1] 19 % · Túnica de plata [1] 14 % |
| Capa (26 %) | Manto de Ragamuffin 22 % · Manto de Vali 19 % · Camiseta Interior 16 % |
| Calzado (25 %) | Sandalias [1] 27 % · Botas de Vidar 23 % · Calzado [1] 17 % |
| Accesorio (93 %) | Anillo de plata 45 % · Anillo de calavera 28 % · Anillo de oro 27 % |
| Runas del arma (38 %) | Lanzamiento -4% (14 %) · ATQ mágico +4% (11 %) · Recuperación de SP +12% (8 %) · SP máximo +2% (6 %) |
| Runas del resto (97 %) | ATQ mágico +7% (71 %) · Lanzamiento -6% (69 %) · Recuperación de SP +20% (44 %) · Costo de SP -3% (41 %) · HP máximo +60 (37 %) · SP máximo +16 (35 %) |

**El porqué.** El mismo reparto (89 % INT y DES) con un báculo cualquiera: Lanzas de Fuego y de Hielo y Ventisca. Dos de cada tres
llevan escudo. Las runas, las mismas, con la mitad o menos del valor (ATQ mágico +7 %, Lanzamiento −6 %).

### Erudito · 64 personajes de nivel 90 a 99 (10 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **INT/DES 70 %** (FUE 1, AGI 1, VIT 25, INT 99, DES 93, SUE 1) · AGI/INT 13 % (FUE 1, AGI 99, VIT 24, INT 93, DES 11, SUE 1) · INT/DES/VIT 11 % (FUE 1, AGI 1, VIT 65, INT 99, DES 70, SUE 1) |
| Bot, golpes | Lanzas de Hielo 88 % · Lanzas de Fuego 78 % · Relámpago 75 % · Pico de Tierra 16 % · Desencantar 14 % |
| Bot, apoyo | Duplicar Lanza 94 % · Protección Arcana 91 % · Exhalación del Alma 28 % · Diluvio 27 % · Área de Protección 23 % · Previsión 23 % |
| Arma (91 %) | Principios de Magia [2] +7 45 % · Báculo perforante +7 21 % · Varita de hueso de Lich [2] +4 16 % — cartas (las lleva el 29 %): Cecil Damon 41 % · Nigromante 29 % |
| Escudo (95 %) | Broquel de piedra [1] 49 % · Servidor de Orleans [1] +4 28 % · Vambrace [1] 11 % |
| Cabeza, arriba (88 %) | Diadema de Fricca +2 29 % · Cinta de Morpheus 16 % · Gorro de Magni 9 % |
| Cabeza, medio (66 %) | Mascarada 29 % · Cintas pequeñas 21 % · Orejas élficas 14 % |
| Cabeza, abajo (86 %) | Gruñido de Enojo 62 % · Hoja romántica 27 % |
| Armadura (81 %) | Bendición de Odín [1] +4 17 % · Chaleco de Dragón [1] 17 % · Túnica de Seda [1] 15 % — cartas (las lleva el 25 %): Agav 38 % |
| Capa (77 %) | Bufanda de lana [1] 24 % · Manto de Dragón [1] 20 % · Manto de Vali +4 12 % |
| Calzado (73 %) | Zapatos de marea [1] 28 % · Sandalias [1] +4 19 % · Calzado [1] 19 % |
| Accesorio (97 %) | Guante de Orleans [1] 39 % · Anillo de plata 27 % · Anillo de oro 19 % — cartas (las lleva el 40 %): Siroma 68 % · Diablillo 32 % |
| Runas del arma (91 %) | ATQ mágico +6% (64 %) · Lanzamiento -6% (27 %) · SP máximo +2% (19 %) · Costo de SP -2% (14 %) |
| Runas del resto (98 %) | ATQ mágico +26% (91 %) · Lanzamiento -12% (78 %) · HP máximo +44 (53 %) · Velocidad de ataque +2% (53 %) · DEF +3 (52 %) · Esquiva +3 (52 %) |

**El porqué.** Lanzas con Duplicar Lanza (80 % de chance de que la lanza salga dos veces). Como pega siempre con las mismas tres
habilidades, usa las cartas que suben una sola: Siroma (+25 % de daño y −25 % de lanzamiento a Lanzas de Hielo) y Diablillo (lo mismo
a Lanzas de Fuego). El libro Principios de Magia da ATQ mágico +20 % e INT +3. Es la clase con más ATQ mágico en runas (+26 %). Un
13 % va con AGI 99 e INT 93: pega de cerca con el libro y las lanzas salen solas; para ese es la Carta Cecil Damon (+5 % de
velocidad).

### Sabio · 50 personajes de nivel 90 a 99 (4 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **INT/DES 58 %** (FUE 1, AGI 1, VIT 10, INT 99, DES 88, SUE 1) · AGI/INT 20 % (FUE 1, AGI 99, VIT 5, INT 90, DES 27, SUE 1) · INT/AGI/DES 10 % (FUE 1, AGI 70, VIT 9, INT 90, DES 52, SUE 1) |
| Bot, golpes | Lanzas de Hielo 69 % · Lanzas de Fuego 67 % · Relámpago 67 % · Pico de Tierra 24 % · Furia Terrenal 16 % |
| Bot, apoyo | Protección Arcana 35 % · Dotar Tsunami 20 % · Dotar Brasa 12 % · Dotar Tornado 12 % · Volcán 12 % · Dotar Terremoto 10 % |
| Arma (72 %) | Principios de Magia [2] 44 % |
| Escudo (64 %) | Broquel de piedra [1] 44 % · Vambrace [1] 34 % |
| Cabeza, arriba (60 %) | Diadema de Fricca 17 % |
| Cabeza, abajo (64 %) | Gruñido de Enojo 44 % · Hoja romántica 31 % |
| Armadura (56 %) | Bendición de Odín [1] 18 % |
| Capa (38 %) | Manto de Ragamuffin 32 % · Camiseta Interior 26 % |
| Accesorio (88 %) | Anillo de plata 57 % · Anillo de oro 30 % · Anillo de calavera 14 % |
| Runas del arma (74 %) | ATQ mágico +3% (36 %) · Lanzamiento -6% (20 %) · SP máximo +16 (18 %) · Velocidad de ataque +2% (12 %) |
| Runas del resto (96 %) | ATQ mágico +8% (70 %) · Lanzamiento -10% (66 %) · Crítico +1 (46 %) · Costo de SP -3% (44 %) · SP máximo +19 (40 %) · Recuperación de SP +14% (38 %) |

**El porqué.** Como el Erudito sin Duplicar Lanza. Uno de cada cinco es el Sabio de batalla (AGI 99 e INT 90).

### 3.5 La familia del Acólito

### Sumo Sacerdote · 473 personajes de nivel 90 a 99 (94 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **INT/DES/VIT 40 %** (FUE 1, AGI 1, VIT 68, INT 90, DES 70, SUE 1) · INT/DES 29 % (FUE 1, AGI 1, VIT 33, INT 99, DES 85, SUE 1) · INT/VIT 26 % (FUE 1, AGI 1, VIT 90, INT 99, DES 40, SUE 1) |
| Bot, golpes | Lex Aeterna 62 % · Luz Sagrada 19 % · Magnus Exorcismus 9 % · Lex Divina 8 % · Exorcizar 3 % |
| Bot, apoyo | Curar 100 % · Aumentar AGI 99 % · Bendición 99 % · Impositio Manus 93 % · Assumptio 93 % · Magníficat 92 % |
| Arma (73 %) | Báculo de curación +7 40 % · Varita de hueso de Lich [2] 10 % · Báculo de Sobreviviente [1] 7 % |
| Escudo (82 %) | Broquel de piedra [1] 59 % · Vambrace [1] 13 % · Broquel [1] 11 % — cartas (las lleva el 8 %): Alice 33 % · Hodremlin 18 % |
| Cabeza, arriba (70 %) | Diadema de Fricca 20 % · Gorro de Magni 13 % · Bandana 11 % |
| Cabeza, medio (40 %) | Gafas de sol 15 % · Cintas pequeñas 15 % · Orejas élficas 11 % |
| Cabeza, abajo (65 %) | Gruñido de Enojo 47 % · Hoja romántica 27 % · Nariz de payaso 8 % |
| Armadura (55 %) | Bendición de Odín [1] 30 % · Túnica de Seda [1] 15 % · Armadura de Goibne +4 9 % — cartas (las lleva el 11 %): Peco Peco 32 % · Marc 18 % |
| Capa (53 %) | Bufanda de lana [1] 34 % · Manto de Vali 17 % · Hombreras de Goibne 8 % — cartas (las lleva el 7 %): Raydric 65 % |
| Calzado (53 %) | Zapatos de marea [1] 34 % · Botas de Vidar +4 14 % · Calzado [1] 10 % — cartas (las lleva el 8 %): Ferus verde 47 % · Acidus Dorado 26 % |
| Accesorio (93 %) | Anillo de plata 39 % · Anillo de calavera 23 % · Anillo de oro 22 % |
| Runas del arma (76 %) | Lanzamiento -4% (25 %) · ATQ mágico +4% (22 %) · Recuperación de SP +13% (18 %) · SP máximo +4% (15 %) |
| Runas del resto (99 %) | Lanzamiento -7% (68 %) · Recuperación de SP +24% (63 %) · ATQ mágico +6% (60 %) · Costo de SP -4% (55 %) · DEF +6 (55 %) · SP máximo +5% (53 %) |

**El porqué.** Su Bot no pega: mantiene al grupo. Hay tres repartos (40 %, 29 % y 26 %) y los tres llevan INT 90 a 99 (cura y SP); lo
que cambia es cuánto va a DES (lanzar los buffs más rápido) y cuánto a VIT (no morir, porque si muere él muere el grupo). El Báculo de
curación da +1,5 % de cura por refino (+10,5 % en +7). Runas de Lanzamiento, Recuperación y Costo de SP. De golpe, Lex Aeterna: dobla
el golpe siguiente de quien pega fuerte.

### Sacerdote · 557 personajes de nivel 90 a 99 (126 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **INT/DES/VIT 31 %** (FUE 1, AGI 1, VIT 64, INT 90, DES 66, SUE 1) · INT/DES 29 % (FUE 1, AGI 1, VIT 30, INT 99, DES 80, SUE 1) · INT/VIT 28 % (FUE 1, AGI 1, VIT 82, INT 99, DES 30, SUE 1) |
| Bot, golpes | Lex Aeterna 48 % · Luz Sagrada 20 % · Lex Divina 12 % · Magnus Exorcismus 8 % · Exorcizar 5 % |
| Bot, apoyo | Curar 100 % · Aumentar AGI 99 % · Bendición 99 % · Impositio Manus 92 % · Magníficat 91 % · Ángelus 90 % |
| Arma (49 %) | Báculo de curación +5 23 % · Maza para principiantes [3] 10 % · Varita [4] 10 % |
| Escudo (55 %) | Broquel de piedra [1] 54 % · Vambrace [1] 16 % · Vambrace 15 % |
| Cabeza, arriba (54 %) | Bandana 21 % · Birreta [1] 10 % · Diadema de Fricca 9 % |
| Cabeza, medio (27 %) | Gafas de sol 34 % · Máscara de grito 9 % · Mascarada 9 % |
| Cabeza, abajo (43 %) | Gruñido de Enojo 34 % · Hoja romántica 23 % · Máscara antigripal 22 % |
| Armadura (32 %) | Escapulario 22 % · Túnica de Seda [1] 14 % · Bendición de Odín [1] 12 % |
| Capa (24 %) | Capucha [1] 17 % · Manto de Ragamuffin 17 % · Capucha 15 % |
| Calzado (24 %) | Sandalias [1] 26 % · Botas de Vidar 19 % · Sandalias 15 % |
| Accesorio (79 %) | Anillo de plata 32 % · Anillo de calavera 27 % · Anillo de oro 19 % |
| Runas del arma (47 %) | ATQ mágico +4% (12 %) · Lanzamiento -3% (12 %) · Recuperación de SP +17% (11 %) · Costo de SP -3% (10 %) |
| Runas del resto (92 %) | Lanzamiento -5% (48 %) · Recuperación de SP +19% (47 %) · Costo de SP -4% (42 %) · ATQ mágico +4% (42 %) · SP máximo +5% (37 %) · SP máximo +19 (34 %) |

**El porqué.** Lo mismo que el Sumo Sacerdote, sin Assumptio y con el equipo del Edén. Es la segunda clase con más personajes arriba
de 90: casi todo grupo lleva uno.

### Campeón · 115 personajes de nivel 90 a 99 (31 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **FUE/AGI 48 %** (FUE 93, AGI 86, VIT 21, INT 1, DES 39, SUE 1) · FUE/AGI/DES 13 % (FUE 89, AGI 70, VIT 29, INT 1, DES 60, SUE 1) · FUE/AGI/VIT 11 % (FUE 90, AGI 60, VIT 54, INT 27, DES 50, SUE 1) |
| Bot, golpes | Golpe Furioso Cuádruple 81 % · Remate Furioso 79 % · Combo Demoledor 63 % · Puño Glaciar 42 % · Puño Supremo de Asura 14 % |
| Bot, apoyo | Zen 92 % · Aumentar AGI 89 % · Bendición 89 % · Furia 73 % · Curar 63 % · Ángelus 21 % |
| Arma (63 %) | Guante de Combo [4] +7 37 % · Puño +5 14 % · Garra de Hati [1] +7 8 % — cartas (las lleva el 34 %): Caballero abismal 48 % · Minorous 28 % · Esqueleto trabajador 20 % |
| Escudo (88 %) | Broquel de piedra [1] 74 % · Broquel [1] +4 9 % · Servidor de Orleans [1] +5 7 % — cartas (las lleva el 24 %): Alice 58 % |
| Cabeza, arriba (76 %) | Gorro de Magni +5 34 % · Cinta de Morpheus 15 % · Muñeca de Marioneta [1] +7 8 % — cartas (las lleva el 14 %): Carat 50 % |
| Cabeza, medio (63 %) | Mascarada 32 % · Gafas de sol 15 % · Cintas pequeñas 11 % |
| Cabeza, abajo (75 %) | Gruñido de Enojo 53 % · Hoja romántica 23 % · Nariz de payaso 7 % |
| Armadura (69 %) | Bendición de Odín [1] +2 41 % · Túnica diabólica [1] +7 13 % · Chaleco de Dragón [1] 10 % — cartas (las lleva el 25 %): Porcellio 40 % |
| Capa (64 %) | Bufanda de lana [1] +6 23 % · Manto de Morfeo 19 % · Manto de Dragón [1] 15 % — cartas (las lleva el 16 %): Raydric 67 % |
| Calzado (70 %) | Zapatos de marea [1] +5 28 % · Botas de Vidar 23 % · Sandalias [1] 13 % — cartas (las lleva el 30 %): Sohee 54 % |
| Accesorio (90 %) | Anillo de plata 38 % · Anillo de oro 21 % · Anillo de calavera 17 % — cartas (las lleva el 15 %): Mantis 50 % |
| Runas del arma (59 %) | ATQ +5 (25 %) · Velocidad de ataque +2% (23 %) · Precisión +4 (12 %) · Crítico +1 (12 %) |
| Runas del resto (96 %) | SP máximo +8% (69 %) · Velocidad de ataque +4% (69 %) · ATQ +14 (68 %) · SP máximo +36 (61 %) · DEF +5 (53 %) · Precisión +4 (49 %) |

**El porqué.** El combo entero en el Bot: Cuádruple, Remate, Demoledor y Puño Glaciar. El Guante de Combo tiene 30 de ATQ, pero suma
15 % y 20 % a los golpes del combo y tiene 4 ranuras. El combo gasta SP sin parar y por eso sus runas son las de SP máximo (+8 % y
+36), la Carta Sohee (SP +15 %) y la Carat (INT +2, y +150 de SP con el casco en +9). Zen (92 %) le pone todas las esferas de una vez.
Lleva escudo: el conjunto del Broquel de piedra entero.

### Monje · 107 personajes de nivel 90 a 99 (17 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **FUE/AGI 66 %** (FUE 90, AGI 82, VIT 10, INT 1, DES 33, SUE 1) · FUE/AGI/VIT 12 % (FUE 84, AGI 60, VIT 50, INT 28, DES 45, SUE 1) · FUE/AGI/DES 8 % (FUE 90, AGI 70, VIT 13, INT 1, DES 50, SUE 1) |
| Bot, golpes | Golpe Furioso Cuádruple 94 % · Remate Furioso 91 % · Absorber Esferas Espirituales 10 % · Palma del Dolor 9 % · Puño Supremo de Asura 7 % |
| Bot, apoyo | Bendición 91 % · Aumentar AGI 90 % · Invocar Esfera Espiritual 90 % · Curar 81 % · Furia 44 % · Ángelus 12 % |
| Arma (46 %) | Guante de Combo [4] +4 33 % · Aturdidor +6 12 % · Puño +6 12 % |
| Escudo (63 %) | Broquel de piedra [1] 54 % · Vambrace [1] 18 % · Broquel [1] 12 % |
| Cabeza, arriba (41 %) | Gorro de Magni 27 % |
| Cabeza, medio (43 %) | Gafas de sol 39 % |
| Cabeza, abajo (47 %) | Hoja romántica 42 % · Gruñido de Enojo 32 % · Máscara antigripal 12 % |
| Armadura (33 %) | Bendición de Odín [1] 34 % · Traje de Trotamundos 17 % |
| Capa (28 %) | Camiseta Interior 23 % · Manto de Morfeo 17 % |
| Calzado (23 %) | Sandalias [1] 36 % · Calzado [1] 20 % · Botas de Vidar 20 % |
| Accesorio (78 %) | Anillo de plata 37 % · Anillo de calavera 23 % · Anillo de oro 20 % |
| Runas del arma (41 %) | Velocidad de ataque +2% (21 %) · Precisión +4 (13 %) · ATQ +2 (10 %) · Crítico +1 (8 %) |
| Runas del resto (91 %) | Velocidad de ataque +3% (59 %) · ATQ +4 (51 %) · SP máximo +13 (36 %) · Crítico +3 (36 %) · DEF +4 (35 %) · Lanzamiento -5% (34 %) |

**El porqué.** Golpe Furioso Cuádruple y Remate Furioso (9 de cada 10) con FUE 90 y AGI 82; se da solo Bendición, Aumentar AGI y
Curar.

### 3.6 La familia del Comerciante

### Maestro Herrero · 119 personajes de nivel 90 a 99 (37 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **FUE/AGI 34 %** (FUE 99, AGI 81, VIT 29, INT 1, DES 38, SUE 1) · FUE/AGI/VIT 14 % (FUE 95, AGI 61, VIT 60, INT 1, DES 39, SUE 1) · FUE/VIT 14 % (FUE 98, AGI 40, VIT 72, INT 1, DES 41, SUE 1) |
| Bot, golpes | Embestida de Carreta Veloz 73 % · Revolución Rodante 33 % |
| Bot, apoyo | Rugido de Batalla 99 % · Ráfaga de Adrenalina 98 % · Perfección de Arma 98 % · Potenciador de Carreta 98 % · Propulsión Máxima 89 % · Poder Maximizado 89 % |
| Arma (81 %) | Hacha gigante [1] +9 33 % · Berdysz [2] +7 19 % · Hacha de Dos Manos [2] +7 17 % — cartas (las lleva el 40 %): Oso Zipper 71 % |
| Cabeza, arriba (76 %) | Gorro de Magni 36 % · Muñeca de Marioneta [1] +6 19 % · Yelmo de Morrigane 17 % — cartas (las lleva el 17 %): Seyren Windsor 40 % |
| Cabeza, medio (65 %) | Mascarada 23 % · Gafas de sol 17 % · Orejas élficas 10 % |
| Cabeza, abajo (71 %) | Gruñido de Enojo 60 % · Hoja romántica 25 % · Cigarrillo 7 % |
| Armadura (75 %) | Bendición de Odín [1] +6 26 % · Armadura de placas de meteoro [1] +6 17 % · Armadura diabólica [1] +7 15 % — cartas (las lleva el 28 %): Porcellio 52 % · Peco Peco 24 % |
| Capa (71 %) | Manto [1] +2 26 % · Bufanda de lana [1] +7 21 % · Manto de Vali +7 9 % — cartas (las lleva el 28 %): Raydric 71 % |
| Calzado (68 %) | Grilletes +7 41 % · Zapatos de marea [1] 20 % · Calzado de Fricco 11 % |
| Accesorio (95 %) | Anillo de plata 30 % · Bola de Hierro Sangrienta 27 % · Anillo [1] 25 % — cartas (las lleva el 12 %): Mantis 62 % |
| Runas del arma (84 %) | ATQ +6 (49 %) · Velocidad de ataque +3% (27 %) · Precisión +3 (14 %) · Crítico +2 (14 %) |
| Runas del resto (98 %) | ATQ +21 (82 %) · Velocidad de ataque +4% (79 %) · Precisión +4 (59 %) · DEF +7 (53 %) · SP máximo +3% (52 %) · HP máximo +78 (50 %) |

**El porqué.** La Embestida de Carreta Veloz pega según el peso de la carreta: llena (10.000 de peso), 2.750 % en el nivel 10. Con
un % así, lo que rinde es sumar ATQ fijo antes de multiplicar, y eso es todo su equipo: Hacha gigante (330 de ATQ y +15 % a la
Embestida) en +9, Oso Zipper (ATQ +30), Porcellio (ATQ +25), Grilletes con la Bola de Hierro Sangrienta (ATQ +100) y la suma de ATQ en
runas más alta del juego (+21). Casi todos tienen los seis buffs en el Bot.

### Herrero · 108 personajes de nivel 90 a 99 (15 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **FUE/AGI 44 %** (FUE 98, AGI 78, VIT 24, INT 1, DES 30, SUE 1) · FUE 13 % (FUE 99, AGI 40, VIT 40, INT 1, DES 43, SUE 1) · DES/SUE 9 % (FUE 1, AGI 1, VIT 1, INT 1, DES 99, SUE 99) |
| Bot, golpes | Revolución Rodante 71 % · Martillo de Thor 21 % · Mammonita 6 % |
| Bot, apoyo | Ráfaga de Adrenalina 96 % · Propulsión Máxima 95 % · Perfección de Arma 94 % · Rugido de Batalla 80 % · Poder Maximizado 67 % · Codicia 44 % |
| Arma (56 %) | Hacha de Dos Manos [2] +6 45 % · Hacha de Dos Manos [1] 23 % |
| Escudo (6 %) | Broquel de piedra [1] 83 % |
| Cabeza, arriba (51 %) | Yelmo de Morrigane 15 % · Gorro de Magni 13 % · Manzana de Arquero 9 % |
| Cabeza, medio (52 %) | Gafas de sol 23 % · Mascarada 11 % · Máscara de Duende 11 % |
| Cabeza, abajo (50 %) | Gruñido de Enojo 48 % · Hoja romántica 28 % · Cigarrillo 13 % |
| Armadura (37 %) | Bendición de Odín [1] 25 % · Ropa Interior 18 % |
| Capa (31 %) | Manto [1] 27 % · Camiseta Interior 21 % |
| Calzado (28 %) | Grilletes 40 % |
| Accesorio (84 %) | Anillo de plata 34 % · Anillo de calavera 24 % · Anillo de oro 19 % |
| Runas del arma (45 %) | ATQ +9 (19 %) · Velocidad de ataque +1% (17 %) · Precisión +3 (11 %) · Crítico +2 (9 %) |
| Runas del resto (94 %) | ATQ +7 (57 %) · Velocidad de ataque +3% (52 %) · Recuperación de SP +17% (45 %) · Crítico +3 (41 %) · DEF +4 (39 %) · Precisión +3 (33 %) |

**El porqué.** Sin la Embestida, pega con Revolución Rodante y ataque normal con Ráfaga de Adrenalina: FUE 98 y AGI 78, y un Hacha de
Dos Manos de 2 ranuras. Uno de cada diez no pelea: DES 99 y SUE 99 es el reparto del que forja (el arma forjada también nace con
runas).

### Bioquímico · 181 personajes de nivel 90 a 99 (52 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **INT/DES 64 %** (FUE 1, AGI 1, VIT 25, INT 99, DES 90, SUE 1) · INT/DES/VIT 15 % (FUE 1, AGI 1, VIT 60, INT 99, DES 68, SUE 1) · INT/DES/FUE 6 % (FUE 61, AGI 1, VIT 10, INT 90, DES 69, SUE 1) |
| Bot, golpes | Bomba Ácida 88 % · Resurrección de Homúnculo 68 % · Invocar Homúnculo 21 % · Terror Ácido 13 % · Revolución Rodante 8 % |
| Bot, apoyo | Rugido de Batalla 79 % · Lanzar Poción 47 % · Protección Química Total 20 % · Lanzar Poción Concentrada 17 % · Protección Química (Escudo) 4 % · Protección Química (Armadura) 4 % |
| Arma (90 %) | Espada elemental [3] +6 83 % · Erde [2] 4 % — cartas (las lleva el 18 %): Cecil Damon 38 % · Larva de escolopendra 31 % |
| Escudo (86 %) | Broquel de piedra [1] 60 % · Servidor de Orleans [1] 26 % · Vambrace [1] 6 % — cartas (las lleva el 19 %): Alice 47 % · Hodremlin 23 % |
| Cabeza, arriba (82 %) | Diadema de Fricca 38 % · Cinta de Morpheus 24 % · Gorro de Magni 9 % |
| Cabeza, medio (71 %) | Mascarada 21 % · Orejas élficas 13 % · Cintas pequeñas 13 % |
| Cabeza, abajo (73 %) | Gruñido de Enojo 52 % · Hoja romántica 28 % · Nariz de payaso 7 % |
| Armadura (78 %) | Bendición de Odín [1] 25 % · Ropa Noble [1] 23 % · Túnica de Seda [1] 12 % — cartas (las lleva el 23 %): Peco Peco 21 % · Cría de lobo de desierto 18 % · Druida del mal 15 % |
| Capa (76 %) | Bufanda de lana [1] +2 33 % · Manto [1] 23 % · Manto de Vali 13 % — cartas (las lleva el 14 %): Raydric 79 % |
| Calzado (72 %) | Zapatos de marea [1] 44 % · Calzado [1] 10 % · Botas de Vidar 8 % — cartas (las lleva el 17 %): Ferus verde 55 % · Acidus Dorado 23 % |
| Accesorio (95 %) | Guante de Orleans [1] 28 % · Anillo de plata 24 % · Anillo de oro 17 % — cartas (las lleva el 12 %): Zerom 75 % |
| Runas del arma (92 %) | ATQ mágico +4% (22 %) · Velocidad de ataque +2% (22 %) · ATQ +3 (22 %) · Precisión +2 (17 %) |
| Runas del resto (97 %) | Lanzamiento -12% (78 %) · ATQ mágico +14% (76 %) · DEF +4 (57 %) · HP máximo +69 (54 %) · SP máximo +5% (52 %) · Recuperación de SP +19% (51 %) |

**El porqué.** La Bomba Ácida no usa el ATQ ni el arma: usa la INT del que la tira y la VIT del blanco, y nunca falla. El ATQ mágico
del equipo y de las runas le suma hasta +50 % (5 % por cada 10 %). Por eso es un personaje de magia aunque sea Comerciante: INT 99 y
DES 90, runas de Lanzamiento −12 % y ATQ mágico +14 %, y la Espada elemental (INT +4, DES +1, ATQ mágico +5 % y 3 ranuras) en 8 de
cada 10. El juego ayuda: al Alquimista y al Bioquímico el arma les cae con más chance de runa de ATQ mágico.

### Alquimista · 76 personajes de nivel 90 a 99 (10 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **FUE/DES 33 %** (FUE 99, AGI 1, VIT 30, INT 21, DES 82, SUE 1) · FUE/DES/INT 16 % (FUE 81, AGI 1, VIT 36, INT 60, DES 67, SUE 1) · FUE/VIT/DES 14 % (FUE 90, AGI 1, VIT 60, INT 28, DES 60, SUE 1) |
| Bot, golpes | Terror Ácido 70 % · Resurrección de Homúnculo 62 % · Revolución Rodante 42 % · Invocar Homúnculo 24 % · Evaporización 11 % |
| Bot, apoyo | Rugido de Batalla 63 % · Lanzar Poción 50 % |
| Arma (41 %) | Hacha de Dos Manos [2] 48 % · Hacha de Dos Manos [1] +2 19 % |
| Escudo (26 %) | Broquel de piedra [1] 70 % |
| Cabeza, arriba (50 %) | Gorro de Magni 16 % · Yelmo de Morrigane 16 % |
| Cabeza, medio (37 %) | Gafas de sol 29 % · Máscara enfadada 18 % |
| Cabeza, abajo (50 %) | Hoja romántica 39 % · Gruñido de Enojo 29 % · Máscara antigripal 18 % |
| Armadura (37 %) | Bendición de Odín [1] 36 % |
| Capa (25 %) | Manto [1] 42 % |
| Accesorio (72 %) | Anillo de plata 29 % · Anillo de oro 22 % · Rosario 15 % |
| Runas del arma (36 %) | ATQ +4 (13 %) · Crítico +3 (12 %) · Velocidad de ataque +2% (11 %) · Precisión +3 (9 %) |
| Runas del resto (89 %) | ATQ +8 (47 %) · Lanzamiento -4% (47 %) · ATQ mágico +4% (38 %) · SP máximo +22 (37 %) · SP máximo +5% (37 %) · Costo de SP -4% (36 %) |

**El porqué.** Antes de la Bomba Ácida el golpe es Terror Ácido, que ignora la defensa y la esquiva pero sí usa el ATQ: FUE 99 y DES
82, y el homúnculo al lado.

### 3.7 Las de fuera del árbol

### Maestro de Taekwon · 658 personajes de nivel 90 a 99 (437 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **FUE/AGI 26 %** (FUE 93, AGI 79, VIT 32, INT 1, DES 40, SUE 8) · FUE/DES/SUE 24 % (FUE 92, AGI 1, VIT 31, INT 1, DES 61, SUE 60) · FUE/SUE 10 % (FUE 99, AGI 1, VIT 42, INT 1, DES 50, SUE 60) |
| Bot, golpes | Patada Voladora 78 % · Calor Solar 30 % · Calor Estelar 24 % · Calor Lunar 19 % |
| Bot, apoyo | Protección Estelar 83 % · Protección Solar 67 % · Protección Lunar 60 % · Desplante 47 % · Primeros Auxilios 4 % |
| Arma (71 %) | Libro de tapa dura [1] +7 71 % · Enciclopedia [2] +7 14 % · Libro [3] +8 2 % — cartas (las lleva el 29 %): Mosca cazadora 41 % · Caballero abismal 32 % · Lobo del desierto 12 % |
| Escudo (91 %) | Broquel de piedra [1] +5 79 % · Vambrace 13 % · Vambrace [1] 6 % — cartas (las lleva el 13 %): Alice 57 % · Hodremlin 12 % · Duraznero encantado 9 % |
| Cabeza, arriba (79 %) | Gorro de Magni +4 58 % · Yelmo de Morrigane 15 % · Diadema de Fricca 6 % — cartas (las lleva el 4 %): Regalo Misterioso 41 % · Vanberk 32 % · Cramp 23 % |
| Cabeza, medio (55 %) | Mascarada 24 % · Gafas de sol 13 % · Cintas pequeñas 13 % |
| Cabeza, abajo (59 %) | Gruñido de Enojo 47 % · Hoja romántica 29 % · Nariz de payaso 6 % |
| Armadura (80 %) | Bendición de Odín [1] +5 80 % · Ropa Interior 6 % · Sobretodo 3 % — cartas (las lleva el 18 %): Deleter Terrestre 24 % · Porcellio 19 % · Deleter Volador 11 % |
| Capa (69 %) | Bufanda de halcón +4 34 % · Manto [1] +6 27 % · Manto de Vali +6 13 % — cartas (las lleva el 6 %): Raydric 82 % |
| Calzado (67 %) | Calzado de Fricco +4 34 % · Grilletes +7 28 % · Calzado [1] 9 % — cartas (las lleva el 2 %): Acidus Dorado 60 % |
| Accesorio (91 %) | Anillo de oro 28 % · Anillo de plata 27 % · Anillo de diamantes 24 % — cartas (las lleva el 9 %): Mantis 61 % · Barón búho 18 % |
| Runas del arma (69 %) | ATQ +4 (25 %) · Velocidad de ataque +2% (17 %) · Precisión +3 (15 %) · Crítico +2 (14 %) |
| Runas del resto (97 %) | ATQ +15 (74 %) · Velocidad de ataque +4% (66 %) · DEF +8 (60 %) · Crítico +4 (54 %) · Esquiva +4 (50 %) · Recuperación de SP +16% (47 %) |

**El porqué.** Es la clase con más gente arriba. Pega con Patada Voladora después de cada bloqueo del Desplante (396 % en el 99) y con
los Calores. Hay dos maneras de armarlo. Uno de cada cuatro va con FUE y AGI, como cualquiera que pega de cerca. Uno de cada tres deja
la AGI en 1 y sube DES y SUE a 60, y no es por crítico: sus Furias (Solar, Lunar y Estelar, cada una contra su tipo de monstruo) suben
el daño (nivel de base + DES + SUE) ÷ 3, en % (99, 61 y 60 dan +73 %), y la Protección Estelar sube la velocidad de ataque con la
misma suma ÷ 10 (+22 %), sin AGI. Usa libros: el Libro de tapa dura (140 de ATQ, arma de nivel 4, FUE +3 y DES +2) en 7 de cada 10.
Lleva dos conjuntos a la vez sobre la misma armadura: el del Broquel de piedra con el Gorro de Magni y el de la Bufanda de halcón con
el Calzado de Fricco. La Mosca cazadora le devuelve vida al pegar.

### Vinculador de Almas · 213 personajes de nivel 90 a 99 (105 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **INT/DES 58 %** (FUE 1, AGI 1, VIT 28, INT 99, DES 88, SUE 1) · INT/DES/VIT 17 % (FUE 1, AGI 1, VIT 63, INT 92, DES 70, SUE 1) · INT/VIT 7 % (FUE 1, AGI 1, VIT 88, INT 99, DES 25, SUE 1) |
| Bot, golpes | Estun 54 % · Esma 54 % · Estin 31 % · Eske 9 % · Patada Voladora 4 % |
| Bot, apoyo | Espíritu de Asesino 71 % · Kaizel 62 % · Espíritu de Vinculador de Almas 59 % · Espíritu de Sacerdote 54 % · Espíritu de Sabio 54 % · Espíritu de Monje 49 % |
| Arma (57 %) | Báculo [3] 15 % · Varita [4] 14 % · Báculo de Sobreviviente [1] 14 % |
| Escudo (87 %) | Vambrace 46 % · Broquel de piedra [1] 39 % · Vambrace [1] 14 % |
| Cabeza, arriba (57 %) | Diadema de Fricca 16 % · Cinta de Morpheus 13 % · Gorro de Magni 8 % |
| Cabeza, medio (23 %) | Mascarada 16 % · Máscara de grito 14 % · Gafas de sol 12 % |
| Cabeza, abajo (44 %) | Gruñido de Enojo 49 % · Hoja romántica 19 % · Máscara antigripal 12 % |
| Armadura (51 %) | Bendición de Odín [1] 21 % · Túnica de Seda [1] 18 % · Sobretodo 11 % |
| Capa (35 %) | Capucha [1] 27 % · Manto de Vali 12 % · Manto de Ragamuffin 9 % |
| Calzado (35 %) | Sandalias [1] 27 % · Calzado [1] 22 % · Botas de Vidar 18 % |
| Accesorio (85 %) | Anillo de flores 39 % · Anillo de plata 33 % · Anillo de oro 22 % |
| Runas del arma (54 %) | ATQ mágico +4% (20 %) · Lanzamiento -4% (15 %) · Costo de SP -2% (13 %) · SP máximo +3% (9 %) |
| Runas del resto (92 %) | Lanzamiento -5% (52 %) · ATQ mágico +7% (50 %) · Recuperación de SP +20% (50 %) · Costo de SP -4% (47 %) · SP máximo +4% (43 %) · DEF +4 (40 %) |

**El porqué.** Sube como Taekwon y al cambiar pasa a INT y DES: Estun para abrir y Esma para matar (cada círculo pega 1,2 × (40 +
nivel de base) %). Pero su papel es el del grupo: Espíritu de Asesino en 7 de cada 10 Bots, Kaizel y los demás espíritus. Es de las
clases peor vestidas (el escudo más puesto es el de la misión) y aun así la mitad está en el 99: sube en grupo.

### Pistolero · 99 personajes de nivel 90 a 99 (48 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **DES/AGI 69 %** (FUE 10, AGI 80, VIT 22, INT 2, DES 99, SUE 4) · DES/VIT 9 % (FUE 1, AGI 22, VIT 81, INT 24, DES 99, SUE 1) · DES/FUE 5 % (FUE 90, AGI 9, VIT 13, INT 1, DES 99, SUE 1) |
| Bot, golpes | Secuencia Frenética 92 % · Desperado 55 % · Acción Triple 10 % · Seguimiento 10 % · Bala Mágica 6 % |
| Bot, apoyo | Primeros Auxilios 5 % |
| Arma (62 %) | El proscrito de Wasteland [2] +7 49 % · Garrison [1] +6 43 % |
| Cabeza, arriba (53 %) | Manzana de Arquero +1 42 % · Yelmo de Morrigane 13 % |
| Cabeza, medio (52 %) | Gafas de sol 33 % · Gafas de friki 14 % · Máscara de grito 12 % |
| Cabeza, abajo (48 %) | Gruñido de Enojo 33 % · Hoja romántica 23 % · Nariz de payaso 15 % |
| Armadura (32 %) | Bendición de Odín [1] 47 % · Abrigo [1] 19 % |
| Capa (33 %) | Bufanda de halcón +1 52 % |
| Calzado (30 %) | Calzado de Fricco 30 % · Botas de Vidar 23 % · Grilletes 17 % |
| Accesorio (87 %) | Anillo de plata 29 % · Anillo de oro 22 % · Anillo de calavera 20 % |
| Runas del arma (65 %) | ATQ +4 (29 %) · Velocidad de ataque +2% (24 %) · Crítico +2 (19 %) · Precisión +4 (18 %) |
| Runas del resto (94 %) | ATQ +7 (53 %) · Velocidad de ataque +2% (51 %) · Precisión +4 (48 %) · HP máximo +68 (38 %) · SP máximo +5% (36 %) · Crítico +2 (35 %) |

**El porqué.** Secuencia Frenética (2.000 %) y Desperado alrededor, con revólver. DES 99 y AGI 80 como el arquero, y sus mismas
piezas: Manzana de Arquero y el conjunto de la Bendición de Odín con la Bufanda de halcón y el Calzado de Fricco.

### Ninja · 43 personajes de nivel 90 a 99 (25 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **INT/DES 56 %** (FUE 1, AGI 1, VIT 9, INT 99, DES 92, SUE 1) · FUE/AGI 16 % (FUE 99, AGI 82, VIT 11, INT 1, DES 45, SUE 1) |
| Bot, golpes | Lanza Gélida 53 % · Pétalos de Fuego 51 % · Espada de Viento 37 % · Arrojar Kunai 30 % · Dragón Explosivo 16 % |
| Bot, apoyo | Aura de Ninja 91 % · Muda de Cigarra 74 % · Clone de Sombra 19 % |
| Arma (81 %) | Asura [2] 43 % · Asura [3] +7 20 % |
| Escudo (40 %) | Broquel de piedra [1] 41 % · Vambrace [1] 29 % |
| Cabeza, arriba (70 %) | Cinta de Morpheus 17 % |
| Cabeza, abajo (44 %) | Gruñido de Enojo 42 % · Hoja romántica 26 % |
| Armadura (49 %) | Bendición de Odín [1] 33 % |
| Accesorio (84 %) | Anillo de plata 33 % · Anillo de diamantes 22 % · Faja de Shinobi 19 % |
| Runas del arma (47 %) | ATQ +2 (21 %) · Precisión +4 (16 %) · Velocidad de ataque +2% (14 %) |
| Runas del resto (93 %) | ATQ mágico +7% (63 %) · Lanzamiento -9% (60 %) · Velocidad de ataque +2% (47 %) · Recuperación de SP +14% (42 %) · SP máximo +4% (37 %) · DEF +2 (37 %) |

**El porqué.** Más de la mitad es mágico (INT 99, DES 92): Lanza Gélida, Pétalos de Fuego y Espada de Viento según el monstruo, con la
daga Asura (ATQ mágico +10 %, 2 o 3 ranuras). El de FUE y AGI arroja Kunai.

### Superprincipiante · 42 personajes de nivel 90 a 99 (23 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **INT/DES 57 %** (FUE 1, AGI 1, VIT 9, INT 99, DES 98, SUE 1) · AGI/FUE 19 % (FUE 80, AGI 90, VIT 25, INT 1, DES 35, SUE 1) |
| Bot, golpes | Lanzas de Hielo 57 % · Lanzas de Fuego 50 % · Relámpago 31 % · Golpe de Alma 19 % · Golpe Fulminante 12 % |
| Bot, apoyo | Mejorar Concentración 93 % · Aumentar AGI 86 % · Bendición 86 % · Curar 74 % · Ángelus 33 % · Medicar 19 % |
| Arma (90 %) | Báculo de Hipnotizador [2] +6 71 % |
| Escudo (98 %) | Guardia Angelical [1] 63 % · Escudo principiante especial [1] 20 % |
| Cabeza, arriba (88 %) | Beso de Ángel [1] +2 70 % · Sombrero de Superprincipiante [1] 16 % |
| Cabeza, medio (52 %) | Cintas pequeñas 27 % |
| Cabeza, abajo (57 %) | Gruñido de Enojo 79 % |
| Armadura (71 %) | Protección Angelical [1] 87 % |
| Capa (69 %) | Cárdigan Angelical [1] 86 % |
| Calzado (71 %) | Reencarnación del Ángel [1] 90 % |
| Accesorio (95 %) | Clip [1] 45 % · Anillo de calavera 30 % · Anillo de plata 25 % — cartas (las lleva el 28 %): Siroma 45 % |
| Runas del arma (90 %) | ATQ mágico +5% (43 %) · Recuperación de SP +9% (21 %) · Costo de SP -3% (21 %) · ATQ +7 (19 %) |
| Runas del resto (95 %) | ATQ mágico +10% (64 %) · SP máximo +23 (60 %) · Velocidad de ataque +2% (57 %) · Recuperación de SP +15% (55 %) · SP máximo +6% (52 %) · Precisión +4 (52 %) |

**El porqué.** Lanzas con el Báculo de Hipnotizador (ATQ mágico +25 %) y las cinco piezas Angelicales (cuatro caen con 10 % en la
Guarida de los Jefes I y el escudo sale de una misión), que le dan HP +900 y Assumptio solo. Se da sus propios buffs de Acólito y de
Arquero (Mejorar Concentración).

### Taekwon · 21 personajes de nivel 90 a 99 (11 en el 99)

| | Lo que más llevan |
|---|---|
| Atributos | **FUE/AGI 57 %** (FUE 89, AGI 88, VIT 28, INT 1, DES 40, SUE 1) · AGI/FUE/DES 24 % (FUE 86, AGI 88, VIT 17, INT 1, DES 50, SUE 1) |
| Bot, golpes | Patada Voladora 62 % |
| Bot, apoyo | Desplante 52 % |
| Escudo (81 %) | Broquel de piedra [1] 65 % · Vambrace 29 % |
| Cabeza, arriba (71 %) | Gorro de Magni 33 % |
| Cabeza, medio (71 %) | Gafas de sol 40 % |
| Cabeza, abajo (81 %) | Hoja romántica 41 % · Gruñido de Enojo 29 % |
| Armadura (71 %) | Bendición de Odín [1] +6 40 % |
| Capa (67 %) | Camiseta Interior 36 % |
| Accesorio (95 %) | Anillo de plata 40 % · Anillo de oro 30 % |
| Runas del resto (95 %) | Velocidad de ataque +5% (86 %) · ATQ +10 (76 %) · Crítico +3 (71 %) · Precisión +9 (62 %) · Recuperación de SP +10% (52 %) · Esquiva +5 (52 %) |

**El porqué.** Son 21: el Taekwon que no cambió de clase. FUE y AGI parejas y todo en runas de Velocidad de ataque.

---

## 4. Las primeras clases (nivel 40 o más)

Solo tienen la banda de 40+, con nivel típico 50. Sirve para ver cómo suben:

- **Un solo atributo.** Espadachín FUE 59; Mago INT 65; Acólito INT 68; Comerciante FUE 60; Arquero DES 50 y AGI 40; Ladrón AGI 46 y
  FUE 40. El segundo atributo llega con la segunda clase.
- **El arma del kit.** En cinco de las seis la más puesta es la de principiante que da el cambio de clase (de 46 % a 70 %), y solo de 2
  a 5 de cada 10 llevan un arma que no sea del Edén.
- **Un golpe.** Golpe Fulminante 87 %, Lanzas de Fuego 81 %, Disparo Doble 89 %, Envenenamiento 42 %. El Acólito ya es de apoyo: Curar
  94 %, Bendición 90 %, Aumentar AGI 87 %.
- **El accesorio ya es para runas.** Entre los que llevan uno que no sea del Edén (3 de cada 10), el más puesto es el Anillo de
  calavera (de 54 % a 73 %), por delante del Clip de la misión. Su mejor fuente es un mapa que abre en el nivel 72: lo más probable es
  que se lo haya pasado otro personaje de la cuenta.

---

## 5. Lo que esto le dice a la app

Son observaciones para decidir. Nada de esto se cambió.

### 5.1 La copia del cliente trae el índice y no las fichas

`wiki/comunidade.json` está en la copia, pero es solo el índice: por clase, cuánta gente hay, el perfil más común y el
nombre de su archivo (`comunidade-Lord_Knight.json`) con su revisión. Las 46 fichas no están en el manifiesto de la wiki y
`herramientas/cliente-del-juego.py` baja solo lo del manifiesto. Para este estudio se bajaron de
`https://play.roclassicidle.com.br/ragidle/wiki/comunidade-<Clase>.json?rev=<revArquivo>` (de 1 a 32 KB cada una, 1 MB entre todas).
Si la app va a seguir estos datos, la herramienta de la copia tendría que bajarlas también.

### 5.2 Dónde la guía de la app y la comunidad eligen distinto

Se comparó el equipo medido de la app (`equipoMedido` de `juego.json`, lo de nivel 95 de sus 54 builds) con las tres piezas más puestas
por la comunidad en la misma clase y el mismo espacio. Son 353 espacios:

| Espacio | Comparados | La primera de la app está entre las tres de la comunidad |
|---|---|---|
| Escudo | 29 | 29 |
| Armadura | 51 | 42 |
| Calzado | 34 | 22 |
| Capa | 40 | 15 |
| Cabeza, arriba | 49 | 14 |
| Arma | 22 | 6 |
| Cabeza, medio | 26 | 0 |
| Accesorio | 100 | 1 |

- **Coinciden en lo que hace conjunto** (el escudo, la armadura, el calzado): la app también llegó a la Bendición de Odín y al Broquel
  de piedra, midiendo.
- **El accesorio y el medio de la cabeza son al revés.** La app propone farmear accesorios con atributo (Broche, Guante, Correa de
  Matyr, Faja de Shinobi); la comunidad lleva anillos sin efecto que caen decenas de veces más seguido y traen runas. La app ya cuenta las
  runas de una pieza cuando la tiene en la mano (desde la v1.185). No revisé si la lista de qué farmear tiene en cuenta que una pieza
  que cae mucho es también una pieza con muchas tiradas de runas: es lo primero que miraría.
- **Arriba en la cabeza, el arquero.** Para el Cazador la app pone primero el Yelmo de Goibne, por el aguante; la comunidad lleva la
  Manzana de Arquero (DES +3), por el daño.
- **El arma.** La comunidad elige la que le suma a su habilidad o la que tiene ranuras; en la comparación coinciden 6 de 22. Habría que
  mirar caso por caso antes de sacar una conclusión: varias armas de la comunidad son de clases trascendidas.

### 5.3 Lo que más se juega arriba y las builds de la app

En `juego.json` hay 35 guías y 39 calculadas, y 10 de ellas tienen su parte trascendida (lo que sigue después de renacer, v1.239):
Lord Caballero de lanza, Paladín de Cruz Sagrada, Sumo Sacerdote de apoyo, Francotirador y las de Ministril y Gitana.

- **Maestro de Taekwon**, la clase con más gente: la app tiene una sola build, la de patadas (`taekwon-chutes`). El reparto con DES y
  SUE para las Furias (uno de cada tres) no está.
- **Sin parte trascendida, y la comunidad las juega:** Asesino Cruzado (Impacto Sónico con Imbuir Veneno Mortal), Maestro Herrero
  (Embestida de Carreta Veloz), Bioquímico (Bomba Ácida), Gran Hechicero, Erudito (Duplicar Lanza), Campeón (el combo con el Guante de
  Combo) y Perseguidor (Puñalada con la Daga de Cazador). En las dos del Comerciante, lo que cambia al renacer es el golpe entero.
- **Lord Caballero:** la parte trascendida de la app es la de lanza; el Bot de la comunidad es Golpe Expansivo en 2 de cada 3.
- **Vinculador de Almas y los Espíritus:** la app ya conoce el Espíritu de Asesino (`Actuaciones`, v1.325: +75 % a Impacto Sónico). La
  comunidad confirma que es el apoyo más puesto del Vinculador (71 %): se arma pensando en el Asesino del grupo.

### 5.4 Reglas que la comunidad confirma y sirven para decidir

- El tercer atributo sale del golpe: AGI solo si pega con ataque normal, VIT solo si recibe.
- Un +10 % a la habilidad en el arma, o una ranura más, vale más que el ATQ del arma.
- Una pieza de conjunto se mide con el conjunto entero (la app ya lo hace desde la v1.364).
- En accesorio, abajo y medio de la cabeza, lo que cae seguido con runas le gana a lo raro con un atributo.
- El arma se refina primero y más allá del +4; la armadura suelta, no.
- Las cartas que valen la pena buscar son las que sirven en todos los mapas y las de jefes.
