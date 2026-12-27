# Revisión de las builds de la app con el criterio de la comunidad (26-dic-2026)

Pedido de Angel: «Lo que quiero es que veas cómo las eligen y el porqué, y pienses de esa forma para revisar si las builds nuestras son
eficientes o realmente se pueden mejorar».

Es la segunda parte de `BUILDS_DE_LA_COMUNIDAD.md`. Allá está cómo arma sus personajes la gente que juega; acá se usa esa manera de
pensar para revisar las 54 builds de la app (las de la guía, las calculadas y sus variantes, con su equipo medido). No cambia nada de la
app: es una revisión, con lo que se puede mejorar y lo que queda para que decidas.

**Segunda pasada, el mismo día,** por dos preguntas de Angel. La primera: si se habían mirado las piezas y las cartas que le suben el
daño a una habilidad (su ejemplo, el «Guante de Combo»). Es el punto 5.1, nuevo. La segunda: si el +50 % a distancia del «Arco de
Arquero orco» con la «Flecha de acero» entra en «Disparo Doble» o solo en el golpe normal. Entra (5.1). Al comprobarlo salió un defecto
de la primera pasada: a las builds de flecha, de bala y de lanzamiento se les había probado solo una parte de su munición. Están
medidas de nuevo y sus cifras, corregidas en todo el documento; qué cambió, en el punto 9.

Dos varas, las dos con los datos del 25-dic:

- **el motor de combate del juego** (el de su servidor, `wiki/motor.js.gz`, revisión e3cd16511e): cada build a nivel 95, con el equipo que
  la app le arma, contra los monstruos de cuatro mapas de ese nivel, con el Bot bebiendo Poción Blanca y, en una de las dos pasadas,
  Poción Azul;
- **la medida de la app** (la que arma los tiers, el equipo medido y elige el mapa): las mismas builds, tal cual, con sus horas a 99.

Cómo se midió y hasta dónde vale, en el punto 9.

---

## En corto

1. **Los atributos y el equipo de nuestras builds están bien.** Con el motor del juego, pasar a los atributos que más usa la comunidad
   mueve la EXP por hora entre −10 % y +14 %, y en la mayoría menos de 8 %. De 671 comparaciones de pieza (las dos más usadas por la
   comunidad en cada espacio, build por build), en 134 la comunidad lleva la misma que la app y solo unas veinte suben el daño 3 % o
   más, casi todas con tres piezas. Las armas de la app le ganan a las más usadas por la comunidad casi siempre: lo más usado no es lo
   mejor, es lo que la gente consiguió. Y donde hay una pieza que le sube el daño a la habilidad de la build y se consigue, la app ya
   la pone: el laúd de los Bardos, el látigo de las Bailarinas, la «Muñeca de hierro» de los Herreros, el arco que hace conjunto con
   su flecha de los Cazadores (punto 5.1). Una pieza no es mejor por decir «daño de tal habilidad +X %»: el «Guante de Combo» y el
   «Asalto del Halcón», sin cartas, rinden igual o menos que lo que la app ya pone. Lo que decide son sus ranuras.
2. **Lo que sí se puede mejorar es poco y concreto** (puntos 4 y 5):
   - el Cruzado de «Cruz Sagrada» va con espada y escudo, y ese golpe pega entre 59 % y 81 % más con lanza de dos manos;
   - el Herrero y el Alquimista cazan con «Mammonita», que gasta zeny en cada golpe: de 560.000 a 780.000 por hora si se usa con
     todos los monstruos, de 2 a 4 veces lo que deja el mapa a ese ritmo. La app no cuenta ese gasto;
   - el Ninja de lanzamiento es, para el motor, la build que más EXP saca sin Poción Azul, y la app la tiene en el puesto 41 de 54;
     además rinde 40 % más con «Arrojar Kunai» que con «Arrojar Shuriken» por el mismo zeny, y la app no le compra ni uno ni otro;
   - los Sacerdotes de apoyo cazan con el golpe normal, y con «Luz Sagrada» (habilidad de misión, no gasta puntos) cazan 10 veces
     más rápido;
   - los Bardos y las Bailarinas tienen su golpe a nivel 1; más de la mitad de la comunidad lo lleva a nivel 5 (2,35 veces el daño);
   - al Monje la app lo estima a golpe normal, y la comunidad lo lleva con el combo entero. El «Remate Furioso» (91 % en su Bot), que la
     app ya manda, no lo cuentan ni su estimación ni la calculadora del juego con la que se mide el equipo; con el combo entero y Poción
     Azul saca 10 % más que con «Golpe Furioso Cuádruple» solo y 49 % más que a golpe normal (punto 5.1);
   - las cartas que suben una habilidad nunca entran al equipo medido, porque caen 1 vez cada 20.000 monstruos: la «Carta Siroma» o la
     «Carta Diablillo» le darían al Sabio de lanzas de 21 % a 26 % más de EXP en los mapas duros (punto 5.1);
   - piezas sueltas: el revólver «El proscrito de Wasteland» para el Pistolero de pistola (+11 %), el libro «Principios de Magia» para el
     Sabio (+4 % a +5 %), la «Manzana de Arquero» para quien pega con DES y no lleva conjunto en la cabeza (+5 % a +7 %);
   - faltan builds para lo que más se juega arriba: el Maestro de Taekwon (la clase con más personajes de nivel 90 a 99), el Vinculador
     de Almas y siete de las trece clases trascendidas.
3. **Lo más grande no está en las builds sino en la vara con que la app las mide** (punto 7). Donde las dos miden lo mismo (los mismos
   mapas, sin riesgo y sin pociones de SP), la app y el motor del juego ordenan las builds casi igual: el cálculo del golpe está bien.
   Pero el orden de los tiers casi no tiene relación con el del motor, por tres cosas: la regla de riesgo, que deja en «mortal» mapas
   enteros, sobre todo a quien pega en área; que la estimación nunca cuenta la Poción Azul, aunque la app la compra (con ella las builds
   que viven de un golpe sacan entre 2 y 3,5 veces más EXP); y unas pocas builds que calcula muy por debajo (los Ninjas, los Sacerdotes
   de «Magnus Exorcismus» y los Pistoleros de rifle y de ametralladora). Por eso arriba quedan las que pegan con el golpe normal y
   aguantan (Monje, Sacerdote de batalla, Caballero AGI) y abajo las que el motor pone primeras (Pistoleros de revólver, Ninja de
   lanzamiento, Cruzado de lanza, Caballero de Golpe Expansivo). Y por eso las guías cargan INT en builds de cuerpo a cuerpo, que la
   comunidad y las guías oficiales del juego dejan en 1.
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
abajo son de los dos tranquilos salvo que se diga otra cosa. El golpe se elige por monstruo, como las listas del Bot. La munición, una
por mapa y con la regla de compra de la app: de la que vende la plaza hasta 8 zeny, la que antes mata a sus monstruos (una más cara
solo si hace conjunto con el arma o si no hay otra, como las esferas y los Kunai). No cuenta el daño en área a varios monstruos ni que
ataquen varios a la vez: mide bien el golpe, los atributos y las piezas; mide de menos a quien pega en área y de más cuánto aguanta.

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
| Cazador `cacador-dex` | 1 76 28 14 92 36 | DES/AGI (74 %): 1 92 1 1 99 1 | +3 % | +7 % | ×1,1 | Bien: da 3 % a 7 % por 25 % más de HP |
| Cazador de halcón `cacador-falcao` | 1 71 28 43 60 68 | DES/AGI (74 %) | +14 % | +10 % | ×1,2 | Mejorable: DES 60 es poca |
| Cazador de trampas `cacador-armadilha` | 1 14 30 82 92 21 | DES/AGI (74 %) | +12 % | +6 % | ×2,7 | Mejorable mientras cace con el arco |
| Bardos y Bailarinas (12) | DES 86 a 97, AGI 53 a 80, INT 45 a 60 | DES/AGI (28 % y 30 %): 1 75 32 27 99 1 | +5 % a +13 % | −14 % a −1 % | casi nada | Bien para su papel: la INT paga las canciones |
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
| Pícaro de arco `arruaceiro-arco` | 19 78 28 1 95 20 | DES/AGI (13 %): 1 90 13 1 99 1 | +2 % | +19 % | ×0,8 | Bien |
| Superprincipiante `superaprendiz` · mago `superaprendiz-mago` | 79 86 40 1 40 1 · 1 1 67 96 63 1 | AGI/FUE (19 %) · INT/DES (57 %) | +3 % · −1 % | +8 % · −5 % | ×1,0 | Bien |
| Pistoleros (8) | DES 93 a 99 con AGI (el de rifle, con INT 81) | DES/AGI (69 %): 11 84 23 2 99 4 | −4 % a +7 % | −23 % a +16 % | ×0,8 a ×2,3 | Bien |
| Ninja mágico `ninja-magico` | 1 24 34 96 78 1 | INT/DES (56 %): 1 1 9 98 92 1 | +7 % | +4 % | ×1,2 | Bien (algo más de DES rinde 7 %) |
| Ninja de lanzamiento `ninja-arremesso` | 58 58 29 1 96 2 | FUE/AGI (16 %): 95 79 11 1 44 1 | +3 % | +2 % | ×0,4 | Bien |
| Taekwon `taekwon-chutes` | 72 86 35 1 54 2 | FUE/AGI (57 %): 86 86 27 1 39 1 | +10 % | +11 % | — | Algo mejorable: más FUE, menos DES y VIT |

Lo que se lee:

- **Los atributos no son el problema.** Con Poción Azul, el reparto de la comunidad queda entre −10 % y +14 % del nuestro, y en la
  mayoría a menos de 8 %; menos de 5 % es ruido de la medida. Los que pasan de +10 %: el Caballero de lanza (+14 % a +17 %), los dos
  Cazadores que no son de arco puro (+12 % y +14 %), el Taekwon (+10 % a +13 %) y, por poco, tres de los Bardos y Bailarinas (+11 % a
  +13 %).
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
| Ninja de lanzamiento `ninja-arremesso` | «Arrojar Shuriken» | «Arrojar Kunai» 30 % (el resto es mágico) | «Arrojar Shuriken» 3,44 M con el Shuriken de 8 zeny (3,85 M con el de 200, que cuesta más de 630.000 zeny por hora); «Arrojar Kunai» 4,77 M sin pociones y 6,04 M con 55 Azules; en los mapas duros 15,2 M | **Mejorable y mal medida** (ver abajo) |
| Sacerdotes de apoyo `sacerdote-suporte`, `sacerdote-tu` | golpe normal | «Lex Aeterna» 48 %, «Luz Sagrada» 20 % (suben en grupo) | Golpe normal 0,29 M y 0,24 M; con «Luz Sagrada» 2,94 M y 2,77 M (8,4 M y 7,9 M en los duros) | **Mejorable y mal medida** |
| Sacerdotes de batalla `sacerdote-batalha`, `sacerdote-critico` | golpe normal con maza | nadie lleva FUE | 1,31 M y 1,32 M: menos de la mitad que un Sacerdote de apoyo con «Luz Sagrada» | Sobrevaloradas por la app (tier A, puestos 2 y 3) |
| Monje `monge-combo` | golpe normal | «Golpe Furioso Cuádruple» 94 %, «Remate Furioso» 91 % | Golpe normal 3,53 M; con «Golpe Furioso Cuádruple» 3,76 M sin Azul y 4,77 M con 289 Azules (+35 %; +52 % en los duros); con el combo entero («Remate Furioso» y sus esferas, punto 5.1), 5,25 M con 406 Azules (+49 %) | Bien; con pociones conviene el combo entero |
| Caballero AGI `cavaleiro-agi` | golpe normal (no aprende otro) | «Golpe Expansivo» 81 % | Golpe normal 1,81 M; con «Golpe Expansivo» sacaría 5,44 M con 956 Azules | Es lo que dice ser, «sin SP»: rinde un tercio de la otra |
| Caballero de lanza `cavaleiro-lanca` | «Perforar» | «Perforar» 15 % | «Perforar» 4,52 M con 125 Azules; con «Golpe Expansivo» sacaría 5,48 M | Bien en lo suyo |
| Bardos y Bailarinas | «Ataque Musical» y «Flecha Honda» **nivel 1** | 53 % y 58 % los tienen a nivel 5; en su Bot, «Disparo Doble» (con arco) 40 % y 32 %, «Ataque Musical» 34 %, «Flecha Honda» 38 % | Nivel 1: 3,9 M a 4,4 M. A nivel 5 el daño es 2,35 veces (con 861 Azules por hora de pelea); a nivel 3, 1,67 veces (444). Con arco no se midió | **Mejorable** si sobran puntos |
| Cazador de halcón `cacador-falcao` | «Disparo Doble» (la guía la arma para el halcón) | «Disparo Doble» 96 %, «Bombardeo Feroz» 28 % | «Disparo Doble» 6,27 M; «Bombardeo Feroz» 3,36 M | Caza bien; el halcón solo no alcanza |
| Pistoleros de pistola | «Desperado» | «Secuencia Frenética» 92 %, «Desperado» 55 % | «Secuencia Frenética» 6,97 M (790 Azules); «Desperado» 7,01 M (394 Azules) y en área | Bien: tienen los dos |
| Pistolero de ametralladora `justiceiro-gatling` | golpe normal | — | 2,75 M: con esa arma no sale ninguna habilidad | Floja: con revólver la misma clase saca 7,0 M. (Corrección, v1.385: sí salen «Metralleta en Frenesí» y el golpe doble de «Acción en Cadena», y la app no contaba el segundo) |
| Pistolero de granadas `justiceiro-granadas` | «Ataque Generalizado» | — | Para el motor ese golpe no hace nada con lanzagranadas; «Mina de Pistolero» da 3,01 M gastando 2.361 Azules y 535.000 zeny en esferas por hora | Floja |
| Taekwon `taekwon-chutes` | «Patada Remolino» | «Patada Voladora» 62 % | «Patada Remolino» 1,70 M; «Patada Voladora» 0,95 M a 1,17 M con 1.962 Azules | Bien: la app elige mejor que la comunidad |

Lo que se lee:

- **«Mammonita» es el error más claro.** Gasta de 20 a 200 zeny por golpe según el nivel (140 a nivel 7, 200 a nivel 10). La guía del
  juego la deja fuera de la lista del Bot «porque gasta zeny», y la usa el 6 % de los Herreros. La app la trata como un golpe de 5 de SP
  y no le cuenta el zeny (`zenyHora` resta las pociones y nada más). Según la propia app, cada monstruo de los mejores mapas del Herrero
  deja de 175 a 360 zeny; matarlo a «Mammonitas» cuesta de 750 a 1.000 (5 a 7 golpes). En una hora, usándola con todos, son 590.000 a
  780.000 zeny de gasto contra los 136.000 a 280.000 que deja el mapa a ese ritmo. Hoy al Herrero el SP le alcanza para usarla en uno de
  cada cinco monstruos (dos de cada cinco al de carrito), pero la app le compra Poción Azul justamente «para usar la habilidad con
  todos». Y al Alquimista le pasa ya sin pociones, porque su INT le paga el 80 % de los monstruos: 216.000 a 302.000 zeny por hora
  contra 77.000 a 122.000 que deja el mapa. En el cliente del juego «Mammonita» no es de las que el Bot deja apagadas hasta que las
  enciendes (eso es solo para dos del Ninja): si está en la lista, la usa. Una build que se llama «Farmador de Zeny» no puede cazar con
  eso.
- **El Ninja de lanzamiento está mal medido y caza con el golpe más flojo.** La app le calcula los lanzamientos sin el ATQ ni el
  elemento de lo que lanza (para ella solo usan munición el arco y las armas de fuego: `Luchador.CON_MUNICION`). En Raíz de Yggdrasil
  (1) la app le da el 42 % de la EXP del Monje, y el motor le da el 96 % con el Shuriken de 8 zeny y el 118 % con Kunai. Para el
  motor es la primera de las 54 builds sin Poción Azul y la undécima con ella; para la app, la 41 (11.730 horas). El Kunai no sale más
  caro: cuesta 20 zeny contra 8 del Shuriken, pero caen con 2 Kunai los monstruos que piden de 6 a 8 Shuriken. Son de 40 a 49 zeny por
  monstruo con Kunai y de 47 a 68 con Shuriken; por hora, de 27.000 a 42.000 zeny con cualquiera de los dos, contra los 175 a 360 que
  deja cada monstruo. La guía oficial del Ninja de lanzamiento también va con Kunai. Y hay algo más: no encontré que la app compre
  Shuriken ni Kunai (su compra de munición es de flechas, balas y esferas). Si el personaje no lleva, la app saca el lanzamiento de la
  lista y caza a golpe normal, que para el motor son 0,61 M.
- **«Luz Sagrada» no gasta puntos:** la wiki del juego la marca como habilidad de misión, de un solo nivel, y la guía oficial del
  Sacerdote Exorcista la trae en sus tres fases. Ninguna build de Sacerdote de la app la tiene en su plan, así que la medida los hace
  cazar a golpes de bastón.
- **Lo que se va en munición** (por hora, en los mapas tranquilos y con Poción Azul; solo lo que gastan las habilidades). Los tres
  Pistoleros de revólver, de 26.000 a 32.000 zeny en balas («Desperado» gasta 10 por uso y «Secuencia Frenética» 5): cerca de una décima
  parte de lo que deja el mapa a ese ritmo. Los Cazadores, de 14.000 a 18.000 zeny en flechas; los Bardos y las Bailarinas, de 18.000 a
  21.000; el Ninja con Kunai, unos 41.000. El Pistolero de granadas, 535.000 zeny en esferas (160 cada una): de 3 a 7 veces lo que deja
  el mapa. Lo que deja el mapa es la cuenta de la app: unos 173 zeny por monstruo en Raíz de Yggdrasil (1) y 357 en Campo de Splendide
  (02).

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
| Cazador | «Arco de Arquero orco» con «Flecha de acero» (el segundo de la comunidad, 28 %) | «Arco de cazador» (43 %) | −5 %, cada arco con su mejor flecha en cada mapa (punto 5.1) |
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

### 5.1 Lo que le sube el daño a una habilidad: piezas, cartas y conjuntos

Segunda pasada. La pregunta de Angel: si se miraron las piezas que le suben el daño a una habilidad, con el «Guante de Combo» de ejemplo
(«Daño del [Remate Furioso] +20 %. Daño del [Golpe Trifecta Furiosa] y [Golpe Furioso Cuádruple] +15 %»).

**Qué estaba hecho y qué no.** El motor del juego cuenta esos bonos, así que todo lo del punto 5 se midió con ellos, y el «Guante de
Combo» fue una de las 671 comparaciones: al Monje le sube 1 % el daño de «Golpe Furioso Cuádruple». Lo que faltaba era buscarlos uno por
uno. El punto 5 probó solo las dos piezas más usadas de cada espacio, sin cartas ni ranuras, y nunca midió el «Remate Furioso». Esto es
esa búsqueda.

**Hay dos clases de bono y no hacen lo mismo.**

- «Daño de [una habilidad] +X %» sube solo esa habilidad. No toca el golpe normal ni las demás.
- «Daño físico a distancia +X %» sube todo golpe físico que se da de lejos: el golpe normal del arco y también sus habilidades («Disparo
  Doble», «Tiro Certero», «Lluvia de Flechas»).
- Si hay de los dos, se multiplican.

Un Francotirador de nivel 95 contra un Draco, un uso de cada golpe con la calculadora del motor (arcos +7):

| Arco y flecha | Golpe normal | «Disparo Doble» | «Tiro Certero» | «Lluvia de Flechas» |
|---|---|---|---|---|
| «Arco de Arquero orco» con «Flecha de hierro» (sin conjunto) | 791 | 5.741 | 7.009 | 1.749 |
| «Arco de Arquero orco» con «Flecha de acero» (conjunto: a distancia +50 %) | 1.185 | 8.545 | 10.430 | 2.603 |
| «Asalto del Halcón» con «Flecha de hierro» | 715 | 5.687 | 6.946 | 1.576 |
| «Asalto del Halcón» [Carta Esqueleto Arquero], la misma flecha | 782 | 6.224 | 7.602 | 1.725 |
| «Asalto del Halcón» [Carta Esqueleto Arquero ×2], la misma flecha | 850 | 6.761 | 8.257 | 1.874 |

El conjunto sube los cuatro golpes 49 % a 50 %, igual el normal que las habilidades. El «Asalto del Halcón» tiene menos ATQ (100 contra
120): su golpe normal y su «Lluvia de Flechas» pegan 10 % menos, y su +10 % deja «Disparo Doble» y «Tiro Certero» donde los tiene el
otro arco sin conjunto (−1 %). Cada «Carta Esqueleto Arquero» (a distancia +10 %) sube los cuatro golpes 9 %.

**El +50 % del «Arco de Arquero orco» entra en «Disparo Doble»: confirmado con el motor del juego, no visto en vivo.** Tres pruebas. En
los datos del motor el conjunto es «daño a distancia +50 %», sin nombrar ninguna habilidad. Su código lo aplica según el alcance del
golpe, sea normal o de habilidad. Y la cuenta de arriba: 8.545 contra 5.741. La página de «Disparo Doble» en la wiki del juego también
pone las piezas de «daño a distancia» entre lo que la mejora, aparte de las que le suben el daño a ella sola. Lo que no hay es una pelea
en vivo. Se comprueba en un minuto: con el «Arco de Arquero orco» puesto, tirarle «Disparo Doble» al mismo monstruo con «Flecha de
acero» y con «Flecha de hierro». Con la de acero tiene que pegar cerca de la mitad más.

**El arco del Francotirador, mapa por mapa.** Francotirador de nivel 95 con el equipo de `cacador-dex`, cazando con «Disparo Doble», y
cada arco con la flecha que más le rinde en ese mapa. EXP por hora en millones, sin Poción Azul / con Poción Azul. Entre paréntesis, la
flecha que elige el arco de la app:

| Mapa | «Arco de Arquero orco» +7 (el de la app) | «Asalto del Halcón» +7 sin cartas | «Asalto del Halcón» +7 [Carta Esqueleto Arquero ×2] | «Asalto del Halcón» +8 [Carta Soldado de juguete + Carta Esqueleto Arquero] | «Arco de cazador» +7 |
|---|---|---|---|---|---|
| Raíz de Yggdrasil (1) (acero) | 3,76 / 6,28 | 3,18 / 6,12 | 3,35 / 6,28 | 3,34 / 6,28 | 3,49 / 6,28 |
| Campo de Splendide (02) (fuego) | 4,22 / 7,87 | 4,11 / 7,87 | 4,45 / 7,87 | 4,38 / 7,87 | 4,24 / 7,87 |
| Monasterio maldito (3) (sagrada) | 5,14 / 18,66 | 4,90 / 18,46 | 5,55 / 20,61 | 5,34 / 19,71 | 5,21 / 18,96 |
| Mazmorra de gremio subterránea (acero) | 9,43 / 23,57 | 7,80 / 20,97 | 8,43 / 21,62 | 8,26 / 21,58 | 8,58 / 21,58 |
| Volcán Thor (F1) (cristal) | 8,07 / 27,20 | 7,73 / 27,20 | 8,76 / 28,62 | 8,41 / 28,38 | 8,19 / 27,20 |
| Volcán Thor (F3) (cristal) | 7,54 / 31,74 | 7,19 / 32,37 | 8,05 / 35,18 | 7,88 / 34,15 | 7,67 / 32,37 |

- **Sin cartas, el «Asalto del Halcón» no le gana al «Arco de Arquero orco» en ninguno de los seis mapas:** sin Poción Azul queda de 3 %
  a 17 % abajo; con ella, entre 11 % abajo y 2 % arriba.
- **Con dos «Carta Esqueleto Arquero» gana de 5 % a 9 %** (hasta 11 % con Poción Azul) en los cuatro mapas donde manda una flecha de
  elemento, y pierde 11 % sin Poción Azul y hasta 8 % con ella en los dos donde lo mejor es la «Flecha de acero».
- **Por qué.** El +50 % del arco orco solo existe con la «Flecha de acero», que es neutra. Donde los monstruos son débiles a un
  elemento, la flecha de ese elemento le da lo mismo o más a cualquier arco, y el arco orco tiene que soltar su conjunto: en cuatro de
  los seis mapas él mismo prefiere la flecha de elemento. Ahí el «Asalto del Halcón» pone encima su +10 % y sus dos cartas. Donde no hay
  debilidad que aprovechar (monstruos neutros o de elementos mezclados), el conjunto no tiene rival.
- **La comunidad:** el 56 % de los Francotiradores lleva el «Asalto del Halcón» (refino típico +8) y el 23 % el arco orco. Lleva cartas
  el 41 % de sus armas: «Carta Soldado de juguete» el 55 % y «Carta Esqueleto Arquero» el 47 %. Con ese armado típico gana 4 % a 5 % en
  los mapas de flecha de elemento y pierde 11 % a 12 % en los otros dos.
- **Para la app.** Los Cazadores sin trascender no pueden llevar el «Asalto del Halcón» (es solo para trascendidos), así que sus cuatro
  builds de arco siguen bien con el arco orco: contra el «Arco de cazador» de la tienda (128.000 z; con «Flecha de Caza», a distancia
  +20 %) le saca 5 % de daño, de 8 % a 9 % de EXP en los mapas de «Flecha de acero» y nada en los de flecha de elemento. La parte
  trascendida de `cacador-dex` no tiene equipo propio (su texto lo dice: «El plan de equipo y cartas por nivel es el de la build del
  Cazador»), así que al Francotirador nunca se le compara el «Asalto del Halcón».
- **Un detalle de la guía del Cazador:** pide la «Carta Esqueleto Arquero» y dice que va en la capa o en un accesorio. En el motor es
  carta de arma, y ni el arco orco ni el «Arco de cazador» tienen ranura: hoy no tiene dónde ir.

**Qué piezas hay.** En el motor son 62 bonos de este tipo en 36 objetos, para 41 habilidades: 9 piezas de segunda clase (3 no salen de
ningún lado), 17 cartas y 10 armas que solo llevan los trascendidos. Aparte van seis conjuntos: cinco de un arco con su flecha, que
suben todo golpe a distancia (+50 % el del arco orco, +25 % los tres de elemento y +20 % el del «Arco de cazador»), y el del «Anillo
espiritual». Lo de segunda clase que se consigue:

| Pieza | Qué sube | De dónde sale | Builds de la app que la llevan |
|---|---|---|---|
| «Laúd oriental» (ATQ 150, sin ranuras, nivel 65) | «Ataque Musical» +10 % | Evil Nymph 0,20 % (Mazmorra de Gonryun (F2)) y Caja Antigua Azul | los 6 Bardos |
| «Látigo de la Reina» (ATQ 150, sin ranuras, nivel 65) | «Flecha Honda» +10 % | Zealotus 1 % (Guarida de los Jefes III) y Caja Antigua Azul | las 6 Bailarinas |
| «Muñeca de hierro» (accesorio, nivel 50) | «Golpe Fulminante» y «Mammonita» +6 % | Wood Goblin 0,10 % (Mazmorra de Moscovia (F2)) | los 2 Herreros |
| «Arco de Arquero orco» con «Flecha de acero» (conjunto) | todo golpe a distancia +50 % | Orc Archer 0,04 %; la flecha, 8 z en la plaza | los 3 Cazadores y el Pícaro de arco |
| «Anillo espiritual» con «Rosario» o «Clip» (conjunto) | «Magnus Exorcismus» +30 % y «Curar» +50 % | el anillo, de jefes: Ifrit 30 %, Fallen Bishop Hibram 5 % | los 4 Sacerdotes de apoyo y de magia |
| «Huuma de tranquilidad» [2] (ATQ 112, nivel 70) | «Arrojar Huuma Shuriken» +30 % | Kapha 0,40 % (Mazmorra de Geffen (1)) y Caja Antigua Azul | el Ninja de lanzamiento (que caza con otro golpe: abajo) |
| «Guante de Combo» [4] (ATQ 30, nivel 60) | «Golpe Trifecta Furiosa» y «Golpe Furioso Cuádruple» +15 %, «Remate Furioso» +20 % | Roween 0,04 % (Campo de Rachel (04)), Caja Antigua Azul y Caja Antigua Morada | ninguna (abajo) |
| «Escudo cruzado» [1] (nivel 80) | «Escudo Bumerán» e «Impacto Rápido» +30 % | Incarnation of Morocc 0,15 % (Guarida de los Jefes IV) | ninguna (abajo) |

Las cartas (todas caen 0,005 %, una cada 20.000 monstruos, y salen del Álbum Antiguo de Cartas): «Carta Siroma» («Lanzas de Hielo» +25 %
y se lanza 25 % más rápido), «Carta Diablillo» (lo mismo para «Lanzas de Fuego»), «Carta Galleta Verde» («Luz Sagrada» +10 %), «Carta
Cola de dragón» («Disparo Doble» y «Lluvia de Flechas» +5 %), «Carta Zealotus» («Ataque Musical» y «Flecha Honda» +10 %), «Carta
Salamandra» («Tormenta de Meteoros» y «Pilar de Fuego» +40 %), «Carta Viento de la Colina» («Trueno de Jupitel», «Ira de Thor» y
«Tormenta de Rayo» +5 %), «Carta Laurell Weinder» («Ventisca» y «Congelar» +3 %), «Carta Tamruan» («Escudo Bumerán» y «Golpe de Escudo»
+10 %), «Carta Congelador» («Golpe Fulminante» +10 % con refino +9) y siete más de menos peso.

Las de trascendidos: «Asalto del Halcón» («Tiro Certero», «Disparo Doble» y «Flecha de Empuje» +10 %), «Hacha gigante» («Embestida de
Carreta Veloz» +15 %), «Hacha Vecer» («Mammonita» +15 % con DES o SUE de 90), «Daga de Cazador» y «Krieg» («Puñalada por la Espalda»
+20 % y +15 %), «Erde» y «Bolso rojo cuadrado» («Terror Ácido» y «Bomba» +20 %), «Chakram» («Asalto Meteórico» +20 %), «Krishna»
(«Colmillo Sombrío» +10 %) y «Vara La'cryma» («Ventisca», según el refino).

No hay ninguna pieza para «Golpe Expansivo», «Perforar», «Cruz Sagrada», «Gran Cruz», «Impacto Sónico», «Revolución Rodante», «Secuencia
Frenética», «Desperado», «Arrojar Kunai», «Arrojar Shuriken» ni las patadas del Taekwon. A esas builds les vale el ATQ, las cartas y el
conjunto, que es lo que ya mira el punto 5.

**Las builds que tienen una pieza para su golpe y se consigue, ya la llevan:** Bardos, Bailarinas, Herreros, Cazadores, el Pícaro de
arco y los Sacerdotes. Lo que queda:

**El «Guante de Combo» vale por sus cuatro ranuras, no por su bono.** Monje de nivel 95, armas +7 salvo donde dice. EXP por hora en
millones en los mapas tranquilos:

| Arma | Daño: golpe normal · «Golpe Furioso Cuádruple» · «Remate Furioso» | A golpe normal | Con «Golpe Furioso Cuádruple» y Poción Azul | Con el combo entero y Poción Azul | Combo entero en Mazmorra de gremio subterránea |
|---|---|---|---|---|---|
| «Dedo» [Carta Hidra] (el de la app; tienda, 116.000 z) | 2.401 · 2.883 · 3.855 | 3,53 | 4,77 | 5,25 | 15,5 |
| «Guante de Combo» [Carta Hidra] | 2.390 · 2.913 · 4.058 | 3,51 | 4,79 | 5,28 | 15,8 |
| «Guante de Combo» +4 sin cartas (como lo lleva la comunidad) | 2.240 · 2.736 · 3.820 | 3,38 | 4,73 | 5,19 | 15,0 |
| «Dedo» de dos ranuras [Carta Andre ×2] | 2.628 · 3.163 · 4.230 | 3,73 | 5,06 | 5,36 | 16,1 |
| «Guante de Combo» [Carta Andre ×2] | 2.652 · 3.241 · 4.517 | 3,72 | 5,07 | 5,38 | 16,4 |
| «Guante de Combo» [Carta Andre ×3] | 2.808 · 3.438 · 4.792 | 3,81 | 5,14 | 5,53 | 16,8 |
| «Guante de Combo» [Carta Andre ×4] | 2.966 · 3.635 · 5.067 | 3,97 | 5,22 | 5,80 | 17,3 |

- Con las mismas cartas rinden igual. El +15 % y el +20 % apenas compensan que el «Guante de Combo» tiene 30 de ATQ y el «Dedo» 97: el
  «Golpe Furioso Cuádruple» sube 1 % a 3 %, el «Remate Furioso» 5 % a 7 % y el golpe normal queda igual. En EXP, nada.
- Lo que vale son la tercera y la cuarta ranura. Con cuatro «Carta Andre» saca de 9 % a 12 % más EXP que la build de hoy, y de 3 % a 8 %
  más que un «Dedo» de dos ranuras con dos. Esa carta cae una vez cada 20.000 monstruos.
- La comunidad lo lleva casi siempre vacío: el 33 % de los Monjes (refino típico +4; con carta, el 4 % de sus armas) y el 37 % de los
  Campeones (+7; con carta, el 34 %). Así rinde de 1 % a 4 % menos que el «Dedo» +7 de la tienda. La guía oficial del Monje de combo
  termina con el «Puño» y deja el «Guante de Combo» de alternativa.

**El «Remate Furioso» no lo cuenta nadie.** La app sí lo manda: desde la v1.303 lo pone en la lista del Bot detrás del «Golpe Furioso
Cuádruple» (`ConfigDeRol.conCombos`). Pero su estimación lo deja fuera de los golpes (`ReglasHabilidades.noSonGolpes`), y la calculadora
del juego, con la que se mide el equipo, prueba cada habilidad suelta: el «Remate Furioso» solo sale detrás del «Golpe Furioso
Cuádruple» y gastando una esfera, así que ahí no cuenta. Acá se le dio al motor la lista entera: «Golpe Furioso Cuádruple», «Invocar
Esfera Espiritual» y «Remate Furioso». Con Poción Azul el combo entero saca 5,25 M con 406 Azules por hora: 10 % más que con «Golpe
Furioso Cuádruple» solo (4,77 M con 289) y 49 % más que a golpe normal (3,53 M). Sin Poción Azul da lo mismo que el «Golpe Furioso
Cuádruple» (3,79 M contra 3,76 M). En la comunidad, el 91 % de los Monjes lo tiene en su Bot y el 90 % tiene «Invocar Esfera Espiritual»
entre sus apoyos.

**El Ninja de lanzamiento lleva una pieza para un golpe con el que no caza.** El equipo medido se eligió con «Arrojar Huuma Shuriken»
(por eso la «Huuma de tranquilidad», que le da +30 %), la app caza con «Arrojar Shuriken» y la comunidad con «Arrojar Kunai». «Arrojar
Huuma Shuriken» no conviene: da 1,89 M sin Poción Azul y 6,03 M con 846 por hora, lo mismo que «Arrojar Kunai» con 55 (6,04 M). Con
Kunai el arma cambia poco: sin Poción Azul rinden 7 % a 8 % más los dos Huuma de más ATQ («Shuriken Huuma Alado», de la tienda a
180.000 z, y «Shuriken Huuma Ardiente»), y con Poción Azul rinde 10 % más una daga con ranuras y las mismas dos cartas («Bisturí» o
«Damasco»: 6,62 M; en los mapas duros, de 13 % a 18 % más), porque ataca más rápido. La guía oficial del Ninja de lanzamiento va con
daga («Gladius») y esas dos cartas.

**Las cartas que suben una habilidad nunca entran.** El equipo medido cambia piezas y deja las cartas que trae la guía, y de todos modos
no prueba nada que caiga menos de 0,02 %. Ninguna guía nuestra de Sabio, Sacerdote o Hechicero trae una de estas cartas (el
Superprincipiante mago sí lleva la «Carta Siroma»). Medidas en un «Clip» en lugar de un accesorio de la build:

| Build | Carta | Daño del golpe | EXP por hora, mapas tranquilos | EXP por hora, mapas duros |
|---|---|---|---|---|
| Sabio `sabio-bolt` | «Carta Siroma» | «Lanzas de Hielo» +24 % | +1 % | +21 % (7,39 M a 8,91 M) |
| Sabio `sabio-bolt` | «Carta Diablillo» | «Lanzas de Fuego» +23 % | +1 % | +26 % (7,39 M a 9,31 M) |
| Sabio de apoyo `sabio-suporte` | «Carta Siroma» | «Lanzas de Hielo» +30 % | 0 % | +16 % (7,41 M a 8,60 M) |
| Sacerdote de apoyo `sacerdote-suporte`, cazando con «Luz Sagrada» | «Carta Galleta Verde» en un «Rosario» con ranura | «Luz Sagrada» +11 % | +6 % (2,94 M a 3,13 M) | +9 % (8,40 M a 9,12 M) |

En los mapas tranquilos los monstruos del Sabio ya caen de un lanzamiento y la carta casi no cambia nada; en los duros es donde rinde.
Las demás cartas de la lista no se midieron.

**El «Escudo cruzado» no alcanza.** Le sube 48 % el daño a «Escudo Bumerán» (753 a 1.115), pero cazando con ese golpe el Cruzado saca
2,50 M con Poción Azul contra 4,71 M con «Cruz Sagrada».

**Con qué golpe se mide el equipo.** La herramienta del equipo medido elige las piezas con el golpe que más daño por segundo da en la
calculadora del motor, y en doce builds ese no es el golpe con que la app caza: el Monje («Golpe Furioso Cuádruple» contra golpe
normal), los tres Alquimistas («Terror Ácido» contra «Mammonita»), los tres Pistoleros de revólver («Secuencia Frenética» contra
«Desperado»), el de granadas («Mina de Pistolero» contra «Ataque Generalizado»), el Ninja de lanzamiento, los dos Hechiceros («Ventisca»
contra las lanzas y «Trueno de Jupitel») y el Superprincipiante mago. Solo importa donde una pieza sube un golpe y no el otro; hoy, en
el Ninja.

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
| Cazador `cacador-dex` | 8 · 1.928 | 3,23 | 6,94 | 369 |
| Cruzado de Cruz Sagrada `templario-crux` | 10 · 2.085 | 1,44 | 4,71 | 502 |
| Hechicero `bruxo-aoe` | 12 · 2.307 | 4,47 | 4,50 | 1 |
| Herrero `ferreiro-zeny` | 15 · 2.533 | 1,89 | 4,99 | 452 |
| Asesino de katar `assassino-katar` | 17 · 2.697 | 1,62 | 3,47 | 754 |
| Cruzado de lanza `templario-lanca` | 25 · 5.350 | 1,97 | 6,49 | 516 |
| Caballero de Golpe Expansivo `cavaleiro-tyr` | 28 · 7.588 | 1,81 | 5,59 | 443 |
| Ninja mágico `ninja-magico` | 32 · 8.887 | 3,49 | 4,78 | 81 |
| Ninja de lanzamiento `ninja-arremesso` | 41 · 11.730 | 4,77 | 6,04 | 55 |
| Pistolero de pistola `justiceiro-pistola` | 43 · 13.266 | 2,79 | 7,02 | 545 |

Los dos Sacerdotes de batalla, que la app tiene segundo y tercero, están para el motor entre los cinco últimos de 54. Los tres
Pistoleros de revólver, que la app tiene en los puestos 30, 42 y 43, son para el motor los tres primeros con Poción Azul (con el
gasto en balas y pociones del punto 4). El Ninja de lanzamiento, puesto 41 para la app, es el primero sin Poción Azul.

Para ponerle número se usa la coincidencia de orden (correlación de rangos: 1 es el mismo orden, 0 ninguna relación, −1 el orden
inverso), con las 54 builds.

**Primero, lo que sí coincide.** Puestas a medir lo mismo (los dos mapas tranquilos, cada build sola, sin mirar el riesgo y sin Poción
Azul), la app y el motor ordenan las builds casi igual: **0,76**. Y la EXP del motor es de 1,8 a 3,3 veces la de la app en 46 de las
54, alrededor de las 2,5 veces que corresponden a la regla del 40 %. El cálculo del golpe de la app está bien.

**Después, lo que las separa.** El orden final de los tiers (las horas a 99) contra el motor a nivel 95 da −0,37 sin Poción Azul y
0,09 con ella: ninguna relación, y sin pociones algo al revés. Entre 0,76 y eso hay siete cosas, las tres primeras grandes.

**7.1 La regla de riesgo.** Un mapa «arriesgado» cuenta la mitad y uno «mortal» no cuenta. Solo con aplicar esa regla a los dos mapas
tranquilos, la coincidencia con el motor baja de 0,76 a 0,62; con los cuatro mapas, de 0,56 a 0,03. En los dos mapas duros la app da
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
que lo que la propia app hace. (Corrección, v1.380: hasta la v1.379 la lista por monstruo dejaba con golpe normal a los que el SP que se
recupera no pagaba; con todos mientras haya SP, desde la v1.380.) Si el motor usa Poción Azul, la coincidencia de orden con la app baja de 0,76 a 0,27. Con Poción Azul
el Caballero de Golpe Expansivo pasa de 312 monstruos por hora a 874 en Raíz de Yggdrasil (1), gastando unas 380 pociones: 19.000 zeny
y 1.900 de peso por hora (5 cada una), dos viajes a la ciudad con el tope de hoy. Casi triplica la EXP y también lo que recoge. Este
es el motivo de que las guías lleven INT en builds de cuerpo a cuerpo y de que el equipo medido y los conjuntos se elijan pensando en
un personaje sin SP.

**7.3 Calcula muy por debajo a ocho builds.** En 46 de las 54 la EXP del motor es de 1,8 a 3,3 veces la de la app (los Bardos, las
Bailarinas, el Cazador de halcón y los Pistoleros de revólver, de 2,7 a 3,3). Las otras ocho: los dos Pistoleros de rifle y el de
ametralladora (4,0 a 5,0), el Ninja mágico (4,2), el Alquimista que fabrica pociones (4,7), el Ninja de lanzamiento (6,9) y los dos
Sacerdotes de «Magnus Exorcismus» (7,4 y 8,5). La causa del Ninja de lanzamiento está en el punto 4 (lo que lanza no le suma). La de los
Pistoleros de rifle y de ametralladora no la encontré. La de «Magnus Exorcismus» puede ser del motor, que mide un duelo y ese hechizo es
de suelo: no lo comprobé.

**Encontrada y corregida en la v1.385** la de los Pistoleros. La app le acortaba a Seguimiento el lanzamiento con la DES (en el juego son 1,8 s
fijos) y en grupo le daba el triple de tiros; le restaba la defensa a Disparo Lacerante, que la ignora; al armar una build desde cero no
contaba las pasivas que el servidor ya trae sumadas (30 de HIT en el Pistolero, 10 en el Cazador, 40 de FLEE en el Pícaro, 10 de DES por Ojo de Búho); y no le contaba
a la ametralladora el golpe doble de Acción en Cadena. Con eso, el rifle de la app da lo mismo que el motor (×1,00) y los tiers se midieron otra vez.
Al comparar las demás quedaron estas diferencias, sin tocar: Ventisca ×0,84 (la app la lanza cada 8,3 s y el motor cada 10), Magnus Exorcismus ×0,72,
Pilar de Fuego ×0,71 (cada 1,1 s contra 1,7), Espiral Perforante ×0,89 (×0,62 contra Cecil Damon) y el golpe normal del Sacerdote de Magnus, de ×1,24 a ×1,38.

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

Nada de esto está hecho, salvo la parte de Gran Hechicero del punto 12 (v1.374). En esa versión se volvieron a mirar los dos Hechiceros: con más
VIT ganan solo yendo solos o con el Sacerdote de apoyo nada más; en grupo pierden o empatan, y se quedaron como estaban. Van en el orden en que rinden:

1. **¿La app cuenta la Poción Azul al estimar?** Es la decisión que mueve todo: los tiers, el equipo medido, el mapa que elige y si las
   guías llevan INT. Recomiendo que sí, con su costo en zeny, en peso y en viajes, un tope de pociones por hora, y que la build diga
   cuántas necesita. Es lo que hacen la comunidad y las guías oficiales del juego. Si prefieres que los personajes cacen sin gastar en
   Poción Azul, entonces las builds de hoy ya son las correctas para eso, y lo que cambia es lo de los puntos 2 a 7.
   *(v1.380, 26-dic: hecha la mitad, la de cazar. En el mapa donde está, cada uno tiene su cuenta de SP: cuántas Pociones Azules se le
   pagan solas, con su costo, su peso y su zeny, y con eso compra. Los tiers, el equipo medido y la elección de mapa siguen sin
   contarla: eso es lo que queda por decidir.)*
2. **«Mammonita».** Contarle el zeny en la estimación y sacarla del Herrero y del Alquimista: «Revolución Rodante» para el Herrero (pide
   llevar carrito y rinde con el carrito cargado), «Terror Ácido» y «Bomba» para el Alquimista. Recomiendo que sí, ya: hoy el Alquimista
   pierde zeny.
3. **El golpe de área: que la lista y la estimación digan lo mismo** (7.4). Si se cuenta la Poción Azul, usarlo con todos donde rinda;
   si no, ponerle a la lista la condición de 2 o más enemigos, que es lo que la estimación supone. Recomiendo que sí.
4. **El Cruzado de «Cruz Sagrada» con lanza de dos manos.** Enseñarle la regla al motor de la app y rehacer su equipo. Recomiendo que sí.
5. **«Luz Sagrada» en las builds de Sacerdote** y, en general, contar las habilidades de misión. Recomiendo que sí.
6. **El Ninja de lanzamiento con Kunai**: que sus lanzamientos cuenten lo que lanza, que la app le compre los Kunai y que su equipo se
   mida con el golpe con que caza (hoy se mide con «Arrojar Huuma Shuriken»; con Kunai le rinde más una daga con ranuras, punto 5.1).
   Recomiendo que sí.
7. **El riesgo de quien pega en área.** Recomiendo medirlo en vivo con un Caballero o un Pistolero antes de tocar la regla: es la que
   decide si un mapa se pisa o no.
8. **Las ocho builds que la app calcula muy por debajo** (7.3): los Pistoleros de rifle y de ametralladora, los dos Ninjas, «Magnus
   Exorcismus» y el Alquimista que fabrica pociones. Recomiendo buscar la causa en los de rifle, que es donde no la encontré. ✓ v1.385, los
   de rifle y el de ametralladora (punto 7.3); las otras cinco siguen igual. Los
   Pistoleros de revólver, que para el motor son los primeros con Poción Azul, no están mal calculados: los bajan la regla de riesgo y
   la Poción Azul (puntos 1 y 7).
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
    solo las usa para completar el equipo de las builds que tiene. ✓ v1.385 en parte (Angel: «actualices las builds oficiales ya que hay unas
    trascendidas»): esas tres, y las otras 30 oficiales, se pueden seguir enteras, y la app ya sabe llevar la segunda daga. No se miden y la app no las
    elige sola. Hechas y medidas para esas clases sigue sin haber.
13. **Las runas en la medida del equipo.** Primero para los magos (+8 % a +13 %). Es lo último.

De la segunda pasada (punto 5.1):

14. **El «Remate Furioso» y sus esferas, en la estimación y en el equipo medido.** La app ya lo manda desde la v1.303 y no lo cuenta. Va
    detrás del punto 1: sin Poción Azul no cambia nada, y con ella es 10 % más que el «Golpe Furioso Cuádruple» solo. Recomiendo que sí.
15. **Las cartas que suben el golpe de la build, en lo que la app te propone buscar:** «Carta Siroma» y «Carta Diablillo» para los
    Sabios (+16 % a +26 % en los mapas duros) y «Carta Galleta Verde» para el Sacerdote que cace con «Luz Sagrada» (+6 % a +9 %). Caen
    una vez cada 20.000 monstruos: son una meta larga, no para armar la build con ellas. Tú decides si vale mostrarlas.
16. **El «Guante de Combo» para el Monje: no.** Con una carta o dos rinde igual que el «Dedo» de la tienda. Conviene solo con tres o
    cuatro cartas de arma puestas.
17. **El equipo de las partes trascendidas** (va con el punto 12). Hoy usan el plan de equipo de la segunda clase, así que nunca se les
    prueban las diez armas que solo llevan los trascendidos, y casi todas le suben el daño justo a su golpe («Asalto del Halcón», «Daga
    de Cazador», «Erde», «Chakram»). Recomiendo medirlas con el motor cuando se arme ese equipo, con sus ranuras y cartas y mapa por
    mapa: el «Asalto del Halcón» gana o pierde según la flecha que pida el mapa.
18. **Un texto de la guía del Cazador:** dice que la «Carta Esqueleto Arquero» va en la capa o en un accesorio, y es carta de arma. Con
    el arco orco o el «Arco de cazador», que no tienen ranura, no hay dónde ponerla.

Lo que **no** recomiendo: copiar los atributos de la comunidad build por build, ni cambiar piezas por las más usadas, ni elegir una
pieza porque diga «daño de tal habilidad +X %» sin medirla con sus ranuras. Lo medido dice que ahí la app ya está igual o mejor.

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
- **La munición (segunda pasada).** Una por mapa y por golpe: la que antes mata a sus monstruos entre las que la app compraría
  (`Municion.kt`). Son las de la plaza de hasta 8 zeny, una más cara si completa un conjunto con el arma puesta («Flecha de Caza») y las
  caras solo si no hay otra para ese golpe (Kunai a 20 zeny, esferas a 160). La primera pasada probaba solo las cuatro primeras
  municiones de cada build y elegía por monstruo. Al corregirlo cambiaron las 26 builds de flecha, de bala y de lanzamiento. En los
  mapas tranquilos los Bardos y las Bailarinas suben 21 % a 25 %, los Cazadores 6 % a 9 % y el Pícaro de arco 7 % a 13 %; los Pistoleros
  bajan hasta 10 % (el de granadas, 10 % a 23 %) y el Ninja de lanzamiento 2 % a 3 %. Las conclusiones no cambiaron.
- **El combo del Monje.** La calculadora del motor prueba una habilidad por vez. Para el combo entero se usó una copia del motor con una
  línea cambiada, que le pasa a su simulador la lista de tres habilidades en lugar de una (el simulador ya acepta listas). Con el
  combo, el motor marca que el Monje cae contra dos de cada tres monstruos del Monasterio maldito (3): ese mapa no se usó.
- **Las cartas y las ranuras.** Cada carta se probó con una sola copia, en un «Clip» o un «Rosario» con ranura en lugar de un accesorio
  de la build. Las ranuras del arma, con «Carta Andre» (ATQ +20) y con las cartas que más usa la comunidad.
- **Las partes trascendidas no se revisaron,** salvo el arco del Francotirador (5.1).
- **Otras correcciones a la primera pasada.** La coincidencia de orden entre los tiers y el motor estaba escrita con el signo cambiado.
  El gasto de «Mammonita» por hora estaba comparado con lo que deja el mapa al ritmo de la app; al ritmo del motor el mapa deja más, y
  la diferencia es de 2 a 4 veces, no de casi 10 (la cuenta por monstruo no cambió). El «Arco de cazador» frente al arco orco figuraba
  con −18 % y es −5 %. Y con la munición corregida los Pistoleros de revólver ya no quedan entre los que la app calcula muy por debajo.
- **La comunidad no es la verdad:** es lo que la gente consiguió y dejó puesto. Por eso acá cada cosa suya se probó con el motor antes
  de darla por buena, y varias perdieron («Patada Voladora», casi todas las armas más usadas).
- Los programas de la medida quedaron en la sesión, no en el repositorio. Si quieres repetir la revisión cuando cambie el juego, se
  pueden dejar en `herramientas/`.
