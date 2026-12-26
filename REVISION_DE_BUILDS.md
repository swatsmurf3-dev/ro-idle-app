# Revisión de las builds de la app con el criterio de la comunidad (26-dic-2026)

Pedido de Angel: «Lo que quiero es que veas cómo las eligen y el porqué, y pienses de esa forma para revisar si las builds nuestras son
eficientes o realmente se pueden mejorar».

Es la segunda parte de `BUILDS_DE_LA_COMUNIDAD.md`. Allá está cómo arma sus personajes la gente que juega; acá se usa esa manera de
pensar para revisar las 54 builds de la app (las de la guía, las calculadas y sus variantes, con su equipo medido). No cambia nada de la
app: es una revisión, con lo que se puede mejorar y lo que queda para que decidas.

Dos varas, las dos con los datos del 25-dic:

- **el motor de combate del juego** (el de su servidor, `wiki/motor.js.gz`, revisión e3cd16511e): cada build a nivel 95, con el equipo que
  la app le arma, contra los monstruos de cuatro mapas de ese nivel, con el Bot bebiendo Poción Blanca y, en una de las dos pasadas,
  Poción Azul;
- **la medida de la app** (la que arma los tiers, el equipo medido y elige el mapa): las mismas builds, tal cual, con sus horas a 99.

Cómo se midió y hasta dónde vale, en el punto 9.

---

## En corto

1. **Los atributos y el equipo de nuestras builds están bien.** Con el motor del juego, pasar a los atributos que más usa la comunidad
   mueve la EXP por hora entre −10 % y +15 %, y en la mayoría menos de 8 %. De 671 comparaciones de pieza (las dos más usadas por la
   comunidad en cada espacio, build por build), en 134 la comunidad lleva la misma que la app y solo unas veinte suben el daño 3 % o
   más, casi todas con tres piezas. Las armas de la app le ganan a las más usadas por la comunidad casi siempre: lo más usado no es lo
   mejor, es lo que la gente consiguió.
2. **Lo que sí se puede mejorar es poco y concreto** (puntos 4 y 5):
   - el Cruzado de «Cruz Sagrada» va con espada y escudo, y ese golpe pega entre 59 % y 81 % más con lanza de dos manos;
   - el Herrero y el Alquimista cazan con «Mammonita», que gasta zeny en cada golpe: de 590.000 a 1.040.000 por hora si se usa con
     todos los monstruos, cuando el mapa deja de 62.000 a 122.000. La app no cuenta ese gasto;
   - el Ninja de lanzamiento es, para el motor, la build que más EXP saca sin Poción Azul, y la app la tiene en el puesto 41 de 54;
     además rinde 40 % más con «Arrojar Kunai» que con «Arrojar Shuriken» por el mismo zeny, y la app no le compra ni uno ni otro;
   - los Sacerdotes de apoyo cazan con el golpe normal, y con «Luz Sagrada» (habilidad de misión, no gasta puntos) cazan 10 veces
     más rápido;
   - los Bardos y las Bailarinas tienen su golpe a nivel 1; más de la mitad de la comunidad lo lleva a nivel 5 (2,35 veces el daño);
   - piezas sueltas: el revólver «El proscrito de Wasteland» para el Pistolero de pistola (+11 %), el libro «Principios de Magia» para el
     Sabio (+4 % a +5 %), la «Manzana de Arquero» para quien pega con DES y no lleva conjunto en la cabeza (+5 % a +7 %);
   - faltan builds para lo que más se juega arriba: el Maestro de Taekwon (la clase con más personajes de nivel 90 a 99), el Vinculador
     de Almas y siete de las trece clases trascendidas.
3. **Lo más grande no está en las builds sino en la vara con que la app las mide** (punto 7). Donde las dos miden lo mismo (los mismos
   mapas, sin riesgo y sin pociones de SP), la app y el motor del juego ordenan las builds casi igual: el cálculo del golpe está bien.
   Pero el orden de los tiers casi no tiene relación con el del motor, por tres cosas: la regla de riesgo, que deja en «mortal» mapas
   enteros, sobre todo a quien pega en área; que la estimación nunca cuenta la Poción Azul, aunque la app la compra (con ella las builds
   que viven de un golpe sacan entre 2 y 3,5 veces más EXP); y tres familias que calcula muy por debajo (Pistoleros, Ninjas y Sacerdotes
   de «Magnus Exorcismus»). Por eso arriba quedan las que pegan con el golpe normal y aguantan (Monje, Sacerdote de batalla, Caballero
   AGI) y abajo las que el motor pone primeras (Pistoleros de revólver, Ninja de lanzamiento, Cruzado de lanza, Caballero de Golpe
   Expansivo). Y por eso las guías cargan INT en builds de cuerpo a cuerpo, que la comunidad y las guías oficiales del juego dejan en 1.
4. **Lo que te toca decidir** está en el punto 8. La primera decisión es la que mueve todo lo demás: si la app debe contar la Poción Azul
   al estimar.

---

## 1. La manera de pensar de la comunidad, hecha preguntas

De `BUILDS_DE_LA_COMUNIDAD.md` salen seis preguntas, en este orden. Con ellas se revisó cada build:

| # | La pregunta | Cómo se contestó acá |
|---|---|---|
| 1 | ¿Con qué golpe caza el Bot? Ese golpe decide todo lo demás. | El golpe que la app elige contra el que la comunidad pone en su Bot, los dos medidos con el motor. |
| 2 | ¿Los atributos sirven a ese golpe? Dos al máximo y un tercero según cómo pega (AGI si es golpe normal, DES si lanza, VIT si recibe). | La build con sus atributos y con los repartos más usados de su clase, llevados a los puntos del nivel 95. |
| 3 | ¿El arma le suma al golpe? | El arma de la app contra las dos más usadas por la comunidad. |
| 4 | ¿El cuerpo va con conjuntos? | Cada pieza de la app contra las dos más usadas en ese espacio. |
| 5 | ¿Lo de abajo y el medio de la cabeza y los accesorios son piezas fáciles con buenas runas? | Lo mismo, y aparte cuánto suman las runas típicas de la clase. |
| 6 | ¿De dónde sale el SP para el golpe? | Cada golpe sin y con Poción Azul, con cuántas pociones por hora. |

La comunidad contesta la sexta con pociones, runas de SP y jugar en grupo, y casi nunca con INT: todas las clases que pegan con armas
tienen INT 1 en su reparto más usado. Las guías oficiales del juego van por el mismo lado. De sus builds que pegan con armas, las que no
usan la INT para el daño la llevan entre 1 y 37; solo pasan de ahí las de «Gran Cruz», halcón y trampas (donde la INT es daño), el
Alquimista de «Terror Ácido» (50) y el Pistolero de escopeta (54). Catorce de sus 33 guías dicen de llevar Poción Azul, y la del Ninja
de lanzamiento lo dice con todas las letras: «la INT casi no entra: el SP viene de la Poción Azul».

## 2. Qué mide cada vara

**El motor del juego** simula un duelo: el personaje contra un monstruo, con el monstruo devolviendo el golpe, y el Bot bebiendo Poción
Blanca cuando la vida baja del 50 % y, si se le da, Poción Azul cuando el SP baja del 30 %. De ahí sale cuánto tarda en caer cada
monstruo, cuántas pociones se van y si el personaje muere. Con eso se armó la EXP por hora en cuatro mapas de nivel 95: dos tranquilos
(Raíz de Yggdrasil (1) y Campo de Splendide (02)) y dos duros (Monasterio maldito (3) y Mazmorra de gremio subterránea). Las cifras de
abajo son de los dos tranquilos salvo que se diga otra cosa. El golpe se elige por monstruo, como las listas del Bot. No cuenta el daño
en área a varios monstruos ni que ataquen varios a la vez: mide bien el golpe, los atributos y las piezas; mide de menos a quien pega
en área y de más cuánto aguanta.

Las cifras del motor son la EXP de la ficha del monstruo. El juego después la multiplica por 40 % (niveles 50 a 99) y por la penalidad
de nivel, igual para todas las builds: sirven para comparar una build con otra, no para compararlas con las horas de la app.

**La medida de la app** mide catorce niveles, del 15 al 97, en la mitad de los mapas donde mejor le va a cada build, y saca las horas
a 99. Un mapa cuenta entero si el riesgo es bajo, la mitad si es «arriesgado» y nada si es «mortal». Cuenta el daño en área y el
riesgo de varios atacantes, pero paga las habilidades solo con el SP que se recupera solo (punto 7).

Los precios, de la tienda del juego: Poción Azul 50 z (pesa 5), Poción Blanca 200 z (pesa 10), Kunai 20 z, Shuriken 8 z.

## 3. Los atributos: están bien

Cada fila compara la build de la app con el reparto más usado de su clase en la comunidad (nivel 90 a 99). «Con Azul» y «Sin Azul» es
cuánta EXP por hora más o menos saca el reparto de la comunidad puesto en nuestra build. «Azules» es cuántas veces más Poción Azul gasta.

| Build de la app | Sus atributos (FUE AGI VIT INT DES SUE) | Reparto de la comunidad | Con Azul | Sin Azul | Azules | Cómo queda |
|---|---|---|---|---|---|---|
| Caballero de Golpe Expansivo `cavaleiro-tyr` | 89 44 38 55 40 1 | FUE/VIT (24 %): 99 6 76 1 43 1 | +1 % | −26 % | ×2,1 | Bien |
| Caballero AGI `cavaleiro-agi` | 92 75 30 1 42 1 | FUE/AGI (19 %): 96 78 20 1 39 1 | +1 % | +1 % | — | Bien: es el mismo reparto |
| Caballero de lanza `cavaleiro-lanca` | 71 37 30 87 35 1 | FUE/VIT/DES (21 %): 92 25 65 1 60 1 · FUE/AGI (19 %) | +14 % · +17 % | −31 % · −22 % | ×2,9 · ×3,3 | Mejorable si hay Poción Azul: INT 87 es mucha (ver abajo) |
| Cruzado de Cruz Sagrada `templario-crux` | 90 1 45 61 52 1 | FUE/VIT (28 %): 92 9 85 5 39 1 | +1 % | −28 % | ×2,0 | Bien |
| Cruzado de lanza `templario-lanca` | 85 56 43 43 43 1 | FUE/VIT (28 %) · FUE/AGI (27 %) | −5 % · +2 % | −22 % · +1 % | ×1,6 · ×1,8 | Bien |
| Cruzado de Gran Cruz `templario-gc` | 35 1 85 85 33 1 | FUE/VIT (28 %; es para otro golpe) | −10 % | −17 % | ×2,4 | Bien |
| Hechiceros `bruxo-aoe`, `bruxo-jupitel` | 1 1 46 98 75 1 · 1 1 26 98 85 1 | INT/DES (89 %): 1 1 13 98 91 1 | +4 % · +2 % | +1 % · +4 % | no gastan | Bien: dan 2 % a 4 % por 21 % y 9 % más de HP |
| Sabios `sabio-bolt`, `sabio-suporte` | 1 1 41 98 77 1 · 1 1 48 97 74 1 | INT/DES (58 %): 1 1 13 99 90 1 | −5 % | −5 % | no gastan | Bien |
| Cazador `cacador-dex` | 1 76 28 14 92 36 | DES/AGI (74 %): 1 92 1 1 99 1 | +4 % | +6 % | ×1,1 | Bien: da 4 % a 6 % por 25 % más de HP |
| Cazador de halcón `cacador-falcao` | 1 71 28 43 60 68 | DES/AGI (74 %) | +15 % | +7 % | ×1,4 | Mejorable: DES 60 es poca |
| Cazador de trampas `cacador-armadilha` | 1 14 30 82 92 21 | DES/AGI (74 %) | +14 % | +4 % | ×2,8 | Mejorable mientras cace con el arco |
| Bardos y Bailarinas (12) | DES 86 a 97, AGI 53 a 80, INT 45 a 60 | DES/AGI (28 % y 30 %): 1 75 32 27 99 1 | +6 % a +14 % | −12 % a +1 % | casi nada | Bien para su papel: la INT paga las canciones |
| Sacerdotes de apoyo y de magia (4) | INT 90 a 97 con VIT o DES | INT/DES/VIT (31 %), INT/DES (29 %) e INT/VIT (28 %) | −7 % a +6 % (los dos de magia) | igual | no gastan | Bien: son los mismos repartos |
| Sacerdotes de batalla `sacerdote-batalha`, `sacerdote-critico` | 92 73 33 1 43 1 · 89 71 30 1 25 42 | (ningún reparto de la comunidad lleva FUE) | — | — | — | Sin comparación: ver el punto 4 |
| Monje `monge-combo` | 95 76 10 15 41 1 | FUE/AGI (66 %): 94 85 11 1 35 1 | +2 % | 0 % | ×1,3 | Bien |
| Herrero `ferreiro-zeny` | 77 86 36 1 44 1 | FUE/AGI (44 %): 98 78 24 1 31 1 | +5 % | +2 % | ×0,9 | Bien |
| Herrero de carrito `ferreiro-carrinho` | 86 28 54 20 66 1 | FUE/AGI (44 %) | +9 % | +25 % | ×1,5 | Mejorable: AGI 28 en una clase cuyos buffs son de velocidad |
| Alquimistas `alquimista-acido`, `alquimista-homunculus` | 77 19 52 42 70 2 · 72 15 57 42 73 1 | FUE/DES (33 %): 97 1 30 21 81 1 | +8 % · +9 % | +12 % · +13 % | ×1,0 · ×0,9 | Algo mejorable: más FUE y DES, menos INT (con 14 % a 16 % menos de HP) |
| Alquimista que fabrica pociones `alquimista-potter` | 1 1 8 1 95 94 | FUE/DES (33 %) | +38 % | +59 % | ×0,7 | Es para fabricar, no para cazar |
| Asesino de katar `assassino-katar` | 76 86 24 9 48 1 | FUE/AGI (46 %): 95 87 1 1 32 4 | +2 % | +20 % | ×1,1 | Bien con pociones; el de la comunidad lleva 18 % menos de HP |
| Asesino crítico `assassino-critico` | 67 86 19 1 33 50 | FUE/AGI (46 %) · AGI/FUE/SUE (24 %, el suyo) | +7 % · −2 % | +23 % · +2 % | ×1,0 | Igual al crítico de la comunidad; el de FUE rinde algo más |
| Pícaro `arruaceiro-farm` | 69 77 30 1 62 21 | AGI/FUE (39 %): 89 91 6 1 36 1 | +7 % | +30 % | ×0,8 | Bien: el de la comunidad pega más, pero con 18 % menos de HP y cae en los mapas duros |
| Pícaro de arco `arruaceiro-arco` | 19 78 28 1 95 20 | DES/AGI (13 %): 1 90 13 1 99 1 | +3 % | +23 % | ×0,8 | Bien |
| Superprincipiante `superaprendiz` · mago `superaprendiz-mago` | 79 86 40 1 40 1 · 1 1 67 96 63 1 | AGI/FUE (19 %) · INT/DES (57 %) | +3 % · −1 % | +8 % · −5 % | ×1,0 | Bien |
| Pistoleros (8) | DES 93 a 99 con AGI (el de rifle, con INT 81) | DES/AGI (69 %): 11 84 23 2 99 4 | −4 % a +6 % | −26 % a +19 % | ×0,9 a ×2,3 | Bien |
| Ninja mágico `ninja-magico` | 1 24 34 96 78 1 | INT/DES (56 %): 1 1 9 98 92 1 | +7 % | +4 % | ×1,2 | Bien (algo más de DES rinde 7 %) |
| Ninja de lanzamiento `ninja-arremesso` | 58 58 29 1 96 2 | FUE/AGI (16 %): 95 79 11 1 44 1 | +2 % | +2 % | ×1,0 | Bien |
| Taekwon `taekwon-chutes` | 72 86 35 1 54 2 | FUE/AGI (57 %): 86 86 27 1 39 1 | +10 % | +11 % | — | Algo mejorable: más FUE, menos DES y VIT |

Lo que se lee:

- **Los atributos no son el problema.** Con Poción Azul, el reparto de la comunidad queda entre −10 % y +15 % del nuestro, y en la
  mayoría a menos de 8 %; menos de 5 % es ruido de la medida. Los que pasan de +10 %: el Caballero de lanza (+14 % a +17 %), los dos
  Cazadores que no son de arco puro (+14 % y +15 %), el Taekwon (+10 % a +13 %) y, por poco, tres de los Bardos y Bailarinas (+11 % a
  +14 %).
- **La INT de las builds físicas no está tirada: es un cambio.** El Caballero de Golpe Expansivo con INT 55 saca hasta 5 % menos EXP
  que los de la comunidad con INT 1 cuando hay Poción Azul, pero gasta la mitad (443 por hora contra 930 a 975). Sin pociones es al
  revés: los de la comunidad sacan 4 % a 26 % menos. A cambio, el nuestro lleva 14 % a 19 % menos HP que los dos que suben VIT. La
  comunidad eligió la otra punta: INT 1, más VIT o DES, y que el SP lo pongan las pociones y las runas. Las dos sirven; cuál conviene
  depende de si la app cuenta con la Poción Azul (decisión 1).
- **El Caballero de lanza es el caso extremo:** INT 87 y FUE 71. Con Poción Azul, los repartos de la comunidad le sacan +6 % a +17 %
  (hasta +23 % en los mapas duros) gastando 350 a 410 pociones por hora, que son 17.500 a 20.500 zeny. Sin pociones pierden 22 % a
  38 %. Si se cuentan las pociones, le sobra INT.
- **Donde la app reparte en un tercer o cuarto atributo** (SUE 36 del Cazador, VIT 28 a 30 de los que pegan de lejos, DES 62 del Pícaro)
  paga 3 % a 7 % de EXP y gana 12 % a 25 % de HP. Para un personaje que caza solo y sin nadie mirando, es una buena compra.

## 4. El golpe: dónde la app caza distinto que la comunidad

En casi todas la app elige el mismo golpe que la comunidad pone en su Bot: «Golpe Expansivo» (Caballero, 81 %), «Cruz Sagrada» (Cruzado,
84 %), «Disparo Doble» (Cazador, 96 %), «Impacto Sónico» (Asesino, 91 %), «Puñalada por la Espalda» (Pícaro, 61 %), las lanzas y la
«Ventisca» de los magos. Donde difiere, esto dice el motor (EXP por hora en millones, a nivel 95):

| Build | La app caza con | La comunidad pone en su Bot | Lo que mide el motor | Cómo queda |
|---|---|---|---|---|
| Herrero `ferreiro-zeny` | «Mammonita» | «Revolución Rodante» 71 %, «Mammonita» 6 % | «Mammonita» 4,99 M con 452 Azules **y 666.000 zeny por hora**; «Revolución Rodante» (carrito lleno) 4,28 M con 1.212 Azules y 0 zeny, y además pega a los de al lado; golpe normal 1,86 M | **Mejorable**: la comunidad tiene razón |
| Herrero de carrito `ferreiro-carrinho` | «Mammonita» | lo mismo | «Mammonita» 5,22 M con 238 Azules y 699.000 zeny por hora; «Revolución Rodante» 3,92 M con 777 Azules | **Mejorable**: la build se llama por «Revolución Rodante» y caza con «Mammonita» |
| Alquimistas `alquimista-acido`, `-homunculus` (y `-potter`) | «Mammonita» | «Terror Ácido» 70 % | Con Azul: «Terror Ácido» 5,11 M (348 Azules, 0 zeny) contra «Mammonita» 5,02 M (96 Azules y 594.000 zeny). Sin Azul: «Mammonita» 2,36 M (225.000 zeny por hora), «Bomba» 2,29 M (0 zeny) | **Mejorable**: hoy pierde zeny cazando |
| Ninja de lanzamiento `ninja-arremesso` | «Arrojar Shuriken» | «Arrojar Kunai» 30 % (el resto es mágico) | «Arrojar Shuriken» 3,44 M con el Shuriken de 8 zeny (3,85 M con el de 200, que cuesta más de 630.000 zeny por hora); «Arrojar Kunai» 4,91 M sin pociones y 6,25 M con 56 Azules; en los mapas duros 15,2 M | **Mejorable y mal medida** (ver abajo) |
| Sacerdotes de apoyo `sacerdote-suporte`, `sacerdote-tu` | golpe normal | «Lex Aeterna» 48 %, «Luz Sagrada» 20 % (suben en grupo) | Golpe normal 0,29 M y 0,24 M; con «Luz Sagrada» 2,94 M y 2,77 M (8,4 M y 7,9 M en los duros) | **Mejorable y mal medida** |
| Sacerdotes de batalla `sacerdote-batalha`, `sacerdote-critico` | golpe normal con maza | nadie lleva FUE | 1,31 M y 1,32 M: menos de la mitad que un Sacerdote de apoyo con «Luz Sagrada» | Sobrevaloradas por la app (tier A, puestos 2 y 3) |
| Monje `monge-combo` | golpe normal | «Golpe Furioso Cuádruple» 94 %, «Remate Furioso» 91 % | Golpe normal 3,53 M; con «Golpe Furioso Cuádruple» 3,76 M sin Azul y 4,77 M con 289 Azules (+35 %; +52 % en los duros) | Bien; con pociones conviene el combo |
| Caballero AGI `cavaleiro-agi` | golpe normal (no aprende otro) | «Golpe Expansivo» 81 % | Golpe normal 1,81 M; con «Golpe Expansivo» sacaría 5,44 M con 956 Azules | Es lo que dice ser, «sin SP»: rinde un tercio de la otra |
| Caballero de lanza `cavaleiro-lanca` | «Perforar» | «Perforar» 15 % | «Perforar» 4,52 M con 125 Azules; con «Golpe Expansivo» sacaría 5,48 M | Bien en lo suyo |
| Bardos y Bailarinas | «Ataque Musical» y «Flecha Honda» **nivel 1** | 53 % y 58 % los tienen a nivel 5; en su Bot, «Disparo Doble» (con arco) 40 % y 32 %, «Ataque Musical» 34 %, «Flecha Honda» 38 % | Nivel 1: 3,3 M a 3,6 M. A nivel 5 el daño es 2,35 veces (con 861 Azules por hora de pelea); a nivel 3, 1,67 veces (444). Con arco no se midió | **Mejorable** si sobran puntos |
| Cazador de halcón `cacador-falcao` | «Disparo Doble» (la guía la arma para el halcón) | «Disparo Doble» 96 %, «Bombardeo Feroz» 28 % | «Disparo Doble» 5,93 M; «Bombardeo Feroz» 3,31 M | Caza bien; el halcón solo no alcanza |
| Pistoleros de pistola | «Desperado» | «Secuencia Frenética» 92 %, «Desperado» 55 % | «Secuencia Frenética» 7,17 M (669 Azules); «Desperado» 7,13 M (360 Azules) y en área | Bien: tienen los dos |
| Pistolero de ametralladora `justiceiro-gatling` | golpe normal | — | 2,89 M: con esa arma no sale ninguna habilidad | Floja: con revólver la misma clase saca 7,2 M |
| Pistolero de granadas `justiceiro-granadas` | «Ataque Generalizado» | — | Para el motor ese golpe no hace nada con lanzagranadas; «Mina de Pistolero» da 3,33 M gastando 2.168 Azules por hora | Floja |
| Taekwon `taekwon-chutes` | «Patada Remolino» | «Patada Voladora» 62 % | «Patada Remolino» 1,70 M; «Patada Voladora» 0,95 M a 1,17 M con 1.962 Azules | Bien: la app elige mejor que la comunidad |

Lo que se lee:

- **«Mammonita» es el error más claro.** Gasta de 20 a 200 zeny por golpe según el nivel (140 a nivel 7, 200 a nivel 10). La guía del
  juego la deja fuera de la lista del Bot «porque gasta zeny», y la usa el 6 % de los Herreros. La app la trata como un golpe de 5 de
  SP y no le cuenta el zeny (`zenyHora` resta las pociones y nada más). Según la propia app, cada monstruo de los mejores mapas del
  Herrero deja de 175 a 360 zeny; matarlo a «Mammonitas» cuesta de 750 a 1.000 (5 a 7 golpes). En una hora son 590.000 a 975.000 zeny
  de gasto contra 62.000 a 98.000 de lo recogido. Hoy al Herrero el SP le alcanza para usarla en uno de cada cinco monstruos (dos de
  cada cinco al de carrito), pero la app le compra Poción Azul justamente «para usar la habilidad con todos». Y al Alquimista le pasa
  ya sin pociones, porque su INT le paga el 80 % de los monstruos: 216.000 a 302.000 zeny por hora contra 77.000 a 122.000 que deja el
  mapa. En el cliente del juego «Mammonita» no es de las que el Bot deja apagadas hasta que las enciendes (eso es solo para dos del
  Ninja): si está en la lista, la usa. Una build que se llama «Farmador de Zeny» no puede cazar con eso.
- **El Ninja de lanzamiento está mal medido y caza con el golpe más flojo.** La app le calcula los lanzamientos sin el ATQ ni el
  elemento de lo que lanza (para ella solo usan munición el arco y las armas de fuego: `Luchador.CON_MUNICION`). En Raíz de Yggdrasil
  (1) la app le da el 42 % de la EXP del Monje, y el motor le da el 101 % con el Shuriken de 8 zeny y el 132 % con Kunai. Para el
  motor es la primera de las 54 builds sin Poción Azul y la séptima con ella; para la app, la 41 (11.730 horas). El Kunai no sale más
  caro: cuesta 20 zeny contra 8 del Shuriken, pero caen con 2 Kunai los monstruos que piden de 6 a 8 Shuriken. Son unos 40 zeny por
  monstruo con Kunai y de 47 a 68 con Shuriken; por hora, de 27.000 a 40.000 zeny con cualquiera de los dos, contra los 175 a 360 que
  deja cada monstruo. La guía oficial del Ninja de lanzamiento también va con Kunai. Y hay algo más: no encontré que la app compre
  Shuriken ni Kunai (su compra de munición es de flechas, balas y esferas). Si el personaje no lleva, la app saca el lanzamiento de la
  lista y caza a golpe normal, que para el motor son 0,61 M.
- **«Luz Sagrada» no gasta puntos:** la wiki del juego la marca como habilidad de misión, de un solo nivel, y la guía oficial del
  Sacerdote Exorcista la trae en sus tres fases. Ninguna build de Sacerdote de la app la tiene en su plan, así que la medida los hace
  cazar a golpes de bastón.

## 5. El equipo: la app elige bien

Se probaron 671 comparaciones: en cada build, cada pieza de la app contra cada una de las dos más usadas por la comunidad en ese
espacio, con el mismo refino. En 134 la comunidad lleva la misma pieza que la app. Se miró el daño del golpe y la EXP por hora.

**Lo que mejora.** Unas veinte suben el daño 3 % o más; sin las repetidas son estas:

| Build | Pieza de la comunidad | En lugar de | Daño | EXP por hora (tranquilos y duros) | Por qué |
|---|---|---|---|---|---|
| Cruzado de Cruz Sagrada `templario-crux` | «Lance» (36 % de los Cruzados) | «Flamígera» + «Broquel de piedra» | +59 % | +15 % y +14 % | «Cruz Sagrada» suma 70 % por nivel con lanza de dos manos y 35 % con cualquier otra arma (lo dice el motor del juego). La app no conoce esa regla |
| | «Ahlspiess» (17 %) | lo mismo | +81 % | +16 % y +24 % | lo mismo |
| Cruzado de Gran Cruz `templario-gc` | «Ahlspiess» | lo mismo | +7 % | +1 % y +8 % | |
| Pistolero de pistola `justiceiro-pistola` | «El proscrito de Wasteland» (49 %) | «Rayo carmesí» | +11 % | +3 % y +8 % | los otros dos Pistoleros de revólver ya la llevan |
| | «Garrison» (43 %) | «Rayo carmesí» | +9 % | +3 % y +4 % | |
| Sabio de apoyo `sabio-suporte` | «Principios de Magia» (44 %) | «Báculo de caballero» | +5 % | +16 % y +12 % | |
| | «Diadema de Fricca» (17 %) | «Gorro de Magni» | +5 % | +10 % y −1 % | |
| Sabio `sabio-bolt` | «Principios de Magia» | «Báculo de caballero» | +4 % | −1 % y +9 % | |
| Bardos `bardo-bragi`, `bardo-aspd`, `bardo-suporte` y Bailarina `odalisca-control` | «Manzana de Arquero» (16 %) | «Gorro de Magni» | +5 % a +6 % | +3 % a +4 % | DES para quien pega con DES |
| Pistolero de ametralladora `justiceiro-gatling` | «Manzana de Arquero» (42 %) | «Yelmo de Goibne» | +7 % | +4 % y +5 % | |
| Cazador de halcón `cacador-falcao` | «Manzana de Arquero» (47 %) | «Yelmo de Goibne» | +6 % | +2 % y −1 % | |
| | «Binoculares» (24 %) · «Mallas» (27 %) | «Máscara de Jefe duende» · «Bendición de Odín» | +5 % | +1 % a +2 % | |
| Herrero `ferreiro-zeny` | «Gorro de Magni» (13 %) | «Cuerno de Íncubo» | +5 % | +2 % | |
| Ninja mágico `ninja-magico` | «Cinta de Morpheus» (17 %) | «Gorro de Magni» | +6 % | 0 % y +6 % | |

Dos suben el daño pero no la EXP y no cuentan: el «Aturdidor» del Monje (+10 % de daño, −3 % de EXP en los mapas duros) y la «Asura»
del Ninja mágico (+4 %, −6 % de EXP).

La prueba de la lanza está también en la propia app: su Cruzado de lanza (`templario-lanca`), con el mismo golpe, saca 6,49 M donde el
de espada y escudo saca 4,71 M (+38 %), y 19,3 M contra 13,5 M en los mapas duros. La app, que no conoce la regla, lo tiene al revés:
2.085 horas el de espada y escudo, 5.350 el de lanza.

**Lo que confirma que la app elige bien.** Las armas de la app contra la más usada de la comunidad, en daño del golpe:

| Build | Arma de la app | La más usada por la comunidad | Con la de la comunidad |
|---|---|---|---|
| Caballero de Golpe Expansivo | «Katzbalger» | «Claymore» (23 %), «Mandoble» (16 %) | −5 % y −8 % |
| Cazador | «Arco de Arquero orco» (el segundo de la comunidad, 28 %) | «Arco de cazador» (43 %) | −18 % |
| Bardos | «Laúd oriental» (13 %) | «Violín» (29 %) | −36 % |
| Bailarinas | «Látigo de la Reina» | «Cuerda» (42 %) | −36 % a −38 % |
| Asesinos | «Infiltrado» | «Jamadhar» (28 %), «Jur» (12 %) | −7 % y −18 % |
| Ninja de lanzamiento | «Huuma de tranquilidad» | «Asura» (43 %) | −28 % |
| Herrero | «Gran hacha» | «Hacha de Dos Manos» (45 %) | −4 % |
| Pistoleros de rifle | «Carabina de selva» | (la comunidad va con revólver) | −28 % a −29 % |

De las 89 armas de la comunidad probadas, la del medio le quita 13 % de daño a la build.

En armadura, capa, calzado y escudo las piezas de la comunidad quedan iguales o peores: entre +2 % y −6 % en los mapas tranquilos. En
los duros la diferencia llega a −20 % y −33 % cuando el cambio rompe un conjunto del que vive el personaje (el Caballero AGI sin su
«Bendición de Odín», su «Calzado de Fricco» o sus dos «Broche»). En lo de abajo y el medio de la cabeza, las piezas sin efecto que usa
la comunidad («Gafas de sol» y parecidas) dan lo mismo que las de la app en los mapas tranquilos (0 % a +2 %). En los accesorios pasa
igual para casi todos los que pegan con armas («Anillo de plata», «Anillo de oro» y «Anillo de calavera» dan de 0 % a −6 %): confirma
que ahí la pieza casi no importa y lo que vale es la runa. Para los magos no: esos anillos le quitan 33 % del daño a los Sacerdotes de
«Magnus Exorcismus» (que llevan «Anillo espiritual» y «Rosario») y 23 % al Superprincipiante mago.

## 6. Las runas: poco en la segunda clase, más en los magos

La medida de la app no cuenta runas. Para saber cuánto se pierde de vista, se le pusieron a cada build las runas típicas de su clase
en la comunidad (las que tiene el 30 % o más en el cuerpo y el 10 % o más en el arma, con su valor típico):

- los que pegan con armas ganan +1 % a +5 % de daño (hasta +7 % el Pistolero de ametralladora) y gastan hasta 20 % menos Poción Azul,
  la mayoría entre 3 % y 12 % (Caballero: ATQ +5, Velocidad de ataque +2 %, Recuperación de SP +18 %, Costo de SP −4 %; 443 Azules
  por hora bajan a 417);
- los magos ganan +8 % a +13 % de daño (ATQ mágico y Lanzamiento): Sacerdotes de magia +8 %, Ninja mágico +9 %, Hechiceros +10 %,
  Sabios +12 %, Superprincipiante mago +13 %.

Son los valores de la segunda clase; los trascendidos llevan más del doble (`BUILDS_DE_LA_COMUNIDAD.md`, 2.4). Como la app no cuenta
ninguna runa, no se equivoca al elegir entre dos piezas, pero tampoco puede preferir una pieza fácil con buena runa a una rara sin
runa, que es justo lo que hace la comunidad en accesorios y cabeza. Vale la pena para los magos antes que para nadie.

## 7. La vara: por qué los tiers no coinciden con el motor del juego

Horas a 99 según la app contra la EXP de ficha por hora que mide el motor a nivel 95 (millones; mapas tranquilos). Lo que se compara
es el orden:

| Build | Puesto y horas a 99 (app) | Motor, sin Poción Azul | Motor, con Poción Azul | Azules por hora |
|---|---|---|---|---|
| Monje `monge-combo` | 1 · 644 | 3,76 | 4,77 | 289 |
| Sacerdote crítico `sacerdote-critico` | 2 · 1.234 | 1,32 | 1,32 | 0 |
| Sacerdote de batalla `sacerdote-batalha` | 3 · 1.400 | 1,31 | 1,31 | 0 |
| Caballero AGI `cavaleiro-agi` | 4 · 1.561 | 1,86 | 1,86 | 0 |
| Pícaro `arruaceiro-farm` | 5 · 1.567 | 2,22 | 6,18 | 836 |
| Cazador `cacador-dex` | 8 · 1.928 | 3,00 | 6,54 | 435 |
| Cruzado de Cruz Sagrada `templario-crux` | 10 · 2.085 | 1,44 | 4,71 | 502 |
| Hechicero `bruxo-aoe` | 12 · 2.307 | 4,47 | 4,50 | 1 |
| Herrero `ferreiro-zeny` | 15 · 2.533 | 1,89 | 4,99 | 452 |
| Asesino de katar `assassino-katar` | 17 · 2.697 | 1,62 | 3,47 | 754 |
| Cruzado de lanza `templario-lanca` | 25 · 5.350 | 1,97 | 6,49 | 516 |
| Caballero de Golpe Expansivo `cavaleiro-tyr` | 28 · 7.588 | 1,81 | 5,59 | 443 |
| Ninja mágico `ninja-magico` | 32 · 8.887 | 3,49 | 4,78 | 81 |
| Ninja de lanzamiento `ninja-arremesso` | 41 · 11.730 | 4,91 | 6,25 | 56 |
| Pistolero de pistola `justiceiro-pistola` | 43 · 13.266 | 3,06 | 7,23 | 421 |

Los dos Sacerdotes de batalla, que la app tiene segundo y tercero, están para el motor entre los cinco últimos de 54. Los tres
Pistoleros de revólver, que la app tiene en los puestos 30, 42 y 43, son para el motor los tres primeros con Poción Azul. El Ninja de
lanzamiento, puesto 41 para la app, es el primero sin Poción Azul.

Para ponerle número se usa la coincidencia de orden (correlación de rangos: 1 es el mismo orden, 0 ninguna relación, −1 el orden
inverso), con las 54 builds.

**Primero, lo que sí coincide.** Puestas a medir lo mismo (los dos mapas tranquilos, cada build sola, sin mirar el riesgo y sin Poción
Azul), la app y el motor ordenan las builds casi igual: **0,74**. Y la EXP del motor es de 1,8 a 2,8 veces la de la app en casi
todas, que es lo que corresponde a la regla del 40 %. El cálculo del golpe de la app está bien.

**Después, lo que las separa.** El orden final de los tiers (las horas a 99) contra el motor a nivel 95 da 0,27 sin Poción Azul y
−0,19 con ella: casi ninguna relación. Entre 0,74 y eso hay siete cosas, las tres primeras grandes.

**7.1 La regla de riesgo.** Un mapa «arriesgado» cuenta la mitad y uno «mortal» no cuenta. Solo con aplicar esa regla a los dos mapas
tranquilos, la coincidencia con el motor baja de 0,74 a 0,55; con los cuatro mapas, de 0,50 a −0,04. En los dos mapas duros la app da
«mortal» en ambos a 31 de las 54 builds. De los doce mapas de nivel 95, le salen «mortal» 3 a los Sacerdotes de batalla y 5 al Monje y
al Caballero AGI, que son los de arriba de la lista; 9 al Caballero de Golpe Expansivo y al Taekwon, y 10 a los tres Pistoleros de
revólver y al Ninja de lanzamiento. Acá ninguna de las dos varas tiene toda la razón: el motor mide de a un monstruo y con pociones que
no se acaban (al Caballero le cuenta 2.100 Pociones Blancas por hora en el Monasterio maldito (3)), y la app puede pasarse para el
otro lado.

Donde hay una prueba de que la app se pasa es con quien pega en área. Al revisar el riesgo, la medida de caza (`MotorDeCaza` y
`CazaEnGrupo`) multiplica lo que le quitan por segundo por los atacantes, hasta 3, cuando el golpe es de área. Al Caballero de Golpe
Expansivo a nivel 64 le quedan en «mortal» todos los mapas de ese nivel menos dos: en los diez mejores caza con «Golpe Expansivo», y
los dos que se salvan, y le cuentan a la mitad, son los que caza con «Golpe Fulminante». Ese tramo le vale 9.000 de EXP por hora. Al
Caballero AGI sus doce mejores mapas le salen «arriesgado» (seis son de los mismos donde el otro queda en «mortal»), y el tramo le
vale 111.000: doce veces más. El motor del juego, en dos de ellos (Sótano de la Torre del Reloj (F2) y
Glast Heim (02)) a nivel 64, dice que al de «Golpe Expansivo» cada golpe recibido le quita 2 % a 3 % de la vida, que no muere nunca y
que gasta unas 90 Pociones Blancas por hora; sin Poción Azul saca lo mismo que el Caballero AGI y con ella 3 veces más. Aun con tres
monstruos encima son 9 % de la vida por ronda. El número justo está en el medio, y es lo primero que habría que mirar con un registro
en vivo.

**7.2 No cuenta la Poción Azul.** `EstrategiaDeHabilidades.elegir` deja usar la habilidad solo hasta donde alcanza el SP que se recupera
solo: según la propia app, para el 25 % a 32 % de los monstruos del Cazador, el 18 % a 22 % de los del Herrero y el 13 % a 43 % de los
de los Pistoleros de pistola. Pero la app sí compra Poción Azul (`CompraDePociones.sp`, hasta 200 por viaje, «para usar la habilidad
con todos los monstruos»), y la lista que le escribe al Bot usa la habilidad con todos mientras haya SP. La estimación es más pesimista
que lo que la propia app hace. Si el motor usa Poción Azul, la coincidencia de orden con la app baja de 0,74 a 0,25. Con Poción Azul
el Caballero de Golpe Expansivo pasa de 312 monstruos por hora a 874 en Raíz de Yggdrasil (1), gastando unas 380 pociones: 19.000 zeny
y 1.900 de peso por hora (5 cada una), dos viajes a la ciudad con el tope de hoy. Casi triplica la EXP y también lo que recoge. Este
es el motivo de que las guías lleven INT en builds de cuerpo a cuerpo y de que el equipo medido y los conjuntos se elijan pensando en
un personaje sin SP.

**7.3 Calcula muy por debajo a tres familias.** En casi todas las builds la EXP del motor es de 1,8 a 2,8 veces la de la app. En los
Pistoleros es de 2,8 a 5,3 veces (más de 3 en siete de los ocho); en el Ninja mágico, 4,2; en el Ninja de lanzamiento, 7; en los
dos Sacerdotes de «Magnus Exorcismus», 7,4 y 8,5. La causa del Ninja de lanzamiento está en el punto 4 (lo que lanza no le suma). La
de los Pistoleros no la encontré. La de «Magnus Exorcismus» puede ser del motor, que mide un duelo y ese hechizo es de suelo: no lo
comprobé.

**7.4 El golpe de área lo estima de una forma y lo manda de otra.** La estimación cuenta el golpe de área solo en las peleas con 2 o
más monstruos, como hace la lista por defecto del Bot. Pero la lista que la app le escribe al Bot no lleva esa condición
(«Enemigos en lucha contigo: como mínimo», `inimigosMin` en el cliente), así que el Bot lo usa con cada monstruo mientras tenga SP.
Usado así, con el SP natural rinde poco: para el motor, el Caballero saca 1,81 M sin pociones (1,37 M a golpe normal) y 5,59 M con
Poción Azul. La app le estima que el SP le alcanza para el 90 % a 100 % de lo que cuenta y casi no le compra Poción Azul.

**7.5 No cuenta las habilidades de misión.** «Luz Sagrada» no está en el plan de ninguna build de Sacerdote, y la medida los hace cazar
con el golpe normal (punto 4).

**7.6 No cuenta el zeny de «Mammonita»** (punto 4).

**7.7 Le falta la regla de «Cruz Sagrada» con lanza de dos manos** (punto 5): la app la calcula igual con cualquier arma.

## 8. Lo que propongo y lo que decides

Nada de esto está hecho. Van en el orden en que rinden:

1. **¿La app cuenta la Poción Azul al estimar?** Es la decisión que mueve todo: los tiers, el equipo medido, el mapa que elige y si las
   guías llevan INT. Recomiendo que sí, con su costo en zeny, en peso y en viajes, un tope de pociones por hora, y que la build diga
   cuántas necesita. Es lo que hacen la comunidad y las guías oficiales del juego. Si prefieres que los personajes cacen sin gastar en
   Poción Azul, entonces las builds de hoy ya son las correctas para eso, y lo que cambia es lo de los puntos 2 a 7.
2. **«Mammonita».** Contarle el zeny en la estimación y sacarla del Herrero y del Alquimista: «Revolución Rodante» para el Herrero (pide
   llevar carrito y rinde con el carrito cargado), «Terror Ácido» y «Bomba» para el Alquimista. Recomiendo que sí, ya: hoy el Alquimista
   pierde zeny.
3. **El golpe de área: que la lista y la estimación digan lo mismo** (7.4). Si se cuenta la Poción Azul, usarlo con todos donde rinda;
   si no, ponerle a la lista la condición de 2 o más enemigos, que es lo que la estimación supone. Recomiendo que sí.
4. **El Cruzado de «Cruz Sagrada» con lanza de dos manos.** Enseñarle la regla al motor de la app y rehacer su equipo. Recomiendo que sí.
5. **«Luz Sagrada» en las builds de Sacerdote** y, en general, contar las habilidades de misión. Recomiendo que sí.
6. **El Ninja de lanzamiento con Kunai**: que sus lanzamientos cuenten lo que lanza y que la app le compre los Kunai. Recomiendo que
   sí.
7. **El riesgo de quien pega en área.** Recomiendo medirlo en vivo con un Caballero o un Pistolero antes de tocar la regla: es la que
   decide si un mapa se pisa o no.
8. **Los Pistoleros.** Buscar por qué la app los calcula a un tercio de lo que da el motor (7.3). Recomiendo mirarlo: son las builds
   que más EXP sacan con Poción Azul y la app las tiene en la mitad de abajo.
9. **Bardos y Bailarinas: ¿«Ataque Musical» y «Flecha Honda» a nivel 5?** Son 4 puntos que hoy van a canciones. Depende de para qué
   los quieres: si acompañan a un grupo, como están; si suben solos, a nivel 5.
10. **Atributos, solo retoques:** menos INT y más FUE en el Caballero de lanza (si se cuenta la Poción Azul), más DES en el Cazador de
    halcón, más AGI en el Herrero de carrito, más FUE en el Taekwon y en los Alquimistas. Son +9 % a +17 % cada uno.
11. **Piezas sueltas** (punto 5): «El proscrito de Wasteland», «Principios de Magia», «Manzana de Arquero». Salen solas al rehacer el
    equipo medido si se hace el punto 1; a mano no vale la pena.
12. **Builds que faltan.** El Maestro de Taekwon es la clase con más personajes de nivel 90 a 99 (658) y la app no tiene build; tampoco
    para el Vinculador de Almas (213), ni la parte trascendida de Asesino Cruzado (325), Bioquímico (181), Maestro Herrero, Gran
    Hechicero, Erudito, Campeón y Perseguidor, ni el Lord Caballero de «Golpe Expansivo» (el que hay es de lanza). El Taekwon de hoy a
    nivel 95 saca 1,7 M: su camino es cambiar de clase. Para tres hay de dónde partir: el juego trae guía oficial del Maestro de Taekwon
    de patadas, del Vinculador de Almas de «Esma» y del Asesino Cruzado de dos dagas, y la app ya las guarda (`buildsOficiales`), pero
    solo las usa para completar el equipo de las builds que tiene.
13. **Las runas en la medida del equipo.** Primero para los magos (+8 % a +13 %). Es lo último.

Lo que **no** recomiendo: copiar los atributos de la comunidad build por build, ni cambiar piezas por las más usadas. Lo medido dice
que ahí la app ya está igual o mejor.

## 9. Cómo se midió y hasta dónde vale

- **Las builds:** las 54 de `juego.json` con su equipo medido, a nivel 95, armadas por la propia app (`BuildsQueVanJuntas.armar`). El
  equipo, con el refino de `herramientas/equipo-medido/medir.mjs`: arma +7; lo de arriba de la cabeza, armadura, capa, calzado y escudo
  +4; accesorios y lo de abajo y el medio de la cabeza +0; con las cartas de la guía. Los buffs propios encendidos («Mandoble
  Acelerado», «Concentración», los del Herrero, los del Sacerdote, etc.); «Imbuir Veneno» apagado, porque con él el Asesino no puede
  herir a los muertos vivientes ni a los de veneno.
- **La comunidad:** las fichas del 24-dic (6.377 personajes de nivel 90 a 99). Los repartos de atributos con 8 % o más de uso, llevados
  a los 1.185 puntos del nivel 95 con la misma proporción. Los golpes de su Bot con 10 % o más. Las dos piezas más usadas de cada
  espacio (con 8 % o más).
- **El motor:** `simularSustentado`, 30 segundos por monstruo, dos semillas, el monstruo devuelve el golpe, Poción Blanca al 50 % de
  vida y Poción Azul al 30 % de SP. La EXP por hora de un mapa sale de sus monstruos según cuántos hay de cada uno, con el tiempo de
  buscar de la app (1,5 s + 90 ÷ los monstruos del mapa). Es EXP de ficha: sin el 40 % de los niveles 50 a 99 ni la penalidad de
  nivel, que son iguales para todas.
- **La app:** lo que mide para los tiers, build por build, con el detalle por mapa a nivel 95 (con qué caza, el riesgo, para qué parte
  de los monstruos le alcanza el SP, el zeny) y los catorce tramos de nivel.
- **Lo que no mide el motor:** el daño en área a varios monstruos (deja cortos a «Golpe Expansivo», «Revolución Rodante», «Desperado»,
  la «Ventisca»), varios atacantes a la vez, el grupo, ni otro nivel que el 95 (salvo el Caballero a nivel 64). Las pociones no se
  acaban: el peso y los viajes a la ciudad van aparte, y en los mapas duros eso lo vuelve optimista. Diferencias de menos de 5 % son
  ruido; en los mapas duros, donde el personaje a veces cae, de menos de 10 %.
- **La comunidad no es la verdad:** es lo que la gente consiguió y dejó puesto. Por eso acá cada cosa suya se probó con el motor antes
  de darla por buena, y varias perdieron («Patada Voladora», casi todas las armas más usadas).
- Los programas de la medida quedaron en la sesión, no en el repositorio. Si quieres repetir la revisión cuando cambie el juego, se
  pueden dejar en `herramientas/`.
