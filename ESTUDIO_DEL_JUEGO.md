# Lo que el juego tiene y la app no usa (estudio, 19-dic-2026)

Pedido de Angel: «Tu trabajo ahora será investigar, comprender y aprender todo sobre el juego, lo que no estamos usando, lo que no
sabemos como usar aún, y todo lo que podría beneficiar».

Fuentes: la copia del 19-dic de la rama `cliente-del-juego` (cliente 2.0.0-20261219011734, wiki d13375ce9a, motor contenido 281):

- las guías, los sistemas y la FAQ de la wiki (`wiki/editorial.json.gz`) y sus tablas (`wiki/tabelas.json`);
- las 34 notas de parche del servidor (de la 1.0.1 del 21-nov a la 1.2.1 del 18-dic) y las 6 viejas de la wiki;
- el código del cliente (`cliente/Online.js.gz`): los paquetes, la ventana del bot y sus textos;
- el motor (`wiki/motor-dados.json.gz`), las fichas de los objetos (`datos/`) y la traducción oficial (`i18n/es/catalogo.json.gz`);
- el código de la app en la v1.291.

El estudio no cambia nada de la app. Sirve para leer y decidir. Nada se probó en vivo, porque esta sesión no tiene el juego: lo que
depende de lo que manda el servidor dice «sin comprobar». Las decisiones nuevas (12 a 16) también están en `PLAN_PROGRESION.md`.

**Después del estudio.** La v1.293 hizo el 1 (el mineral primero, decisión 12), el 3 (la Galleta) y el 4 (la Torre). Angel: «Sí, haz
la Galleta y la Torre; compra primero el mineral».

---

## En corto

| # | Qué | Qué se gana | Qué hace falta |
|---|---|---|---|
| 1 | La Tienda de Campanas (1.1) | 500 Oridecon y 500 Elunium de la Cuenta por cuenta, por 1.500 Campanas: el único mineral que se compra. Hoy las Campanas se van a la Colección, que no da atributos | Decisión 12 y un cambio chico. Hasta el 10-ene |
| 2 | El cambio a la 2.ª clase en el 40 o en el 50 (1.3) | 10 niveles de habilidad más hasta renacer: las builds de dos clases piden de 94 a 98 puntos, y con el cambio en el 40 se llega a 88 | Decisión 13. El Arquero y la Acólita van hacia ese cambio |
| 3 | La Galleta de jengibre (1.2) | +20 % de EXP de base por 30 min. Ya llega 1 por día con el contrato y no se come | Un cambio chico. Hasta el 10-ene |
| 4 | Dos reglas viejas de la Torre (1.4) | No rendirse a mitad del segundo intento de un piso, y saber si las entradas son del día o de la semana | Un arreglo chico, antes del lunes 21-dic |
| 5 | «Desaprender» (1.5) | Arreglar a KnightSkuner y al Cruzado con Flagelo sin el reset, que es gratis solo hasta el 10-ene | Mirar en el juego si aparecen los botones |
| 6 | Dormir en vez de salir (2.1) | Cuando Android cierra la app: 1 h más de caza y hasta 4 h al 70 % de la EXP, por personaje | Decisión 16 y un cambio medio |
| 7 | La config del bot (2.2) | Que el bot haga lo que la app calcula: el área solo con 2 o más, el SP guardado sin retraso, menos SP por golpe y curar estados | Cambios medios, comprobar en vivo |
| 8 | La Moneda de MVP (2.3) | Un MVP a elegir, solo, desde el nivel 70. Las que cayeron siguen en la mochila | Decisión 14 |
| 9 | Los boletos ya pagados (2.4) | Una subida más a la Torre con el boleto del piso 10, y 30 min de Plaza de EXP por boleto | Decisión 15 |
| 10 | Las pociones de velocidad (2.5) | De 10 a 20 % menos de espera entre ataques | Medir con el motor si pagan el zeny |
| 11 | Los hitos del Codex (2.6) | Puntos de atributos para toda la cuenta, eligiendo el mapa | Un cambio medio |
| 12 | Lo que el servidor ya mide (2.7) | La EXP por hora, el riesgo y el Status, calculados por el servidor | Leer. Sin riesgo |
| 13 | Lo que cuesta de verdad el refino +8 a +10 (2.8) | «Próximas mejoras» muestra el +10 unas 148 veces más barato de lo que es | Un arreglo de cálculo |
| 14 | Votar (2.9) | El VIP: +30 % de EXP, +20 % de drop y pasar objetos entre las cuentas | Lo decide Angel, a mano |

---

## 1. Lo que tiene fecha

### 1.1 La Tienda de Campanas (se gasta hasta el 10-ene)

**En el juego.** La ventana de la Navidad tiene dos tiendas que se pagan con Campanas de Lutie. Las Campanas salen del Contrato del
día: 175 al completar la mitad y 175 más al completarlo.

- La **Colección de Navidad**: 12 objetos de la cuenta (visuales, disfraces, el título y el marco). La wiki lo dice claro: «não mudam
  atributos». Los 9 de ahora suman 4.850 Campanas. Los 3 últimos llegan el 25-dic, sin precio todavía.
- La **Tienda de Campanas**, en la misma ventana, con objetos de juego y límite por cuenta:

| Objeto | Campanas | Límite | Para qué sirve |
|---|---|---|---|
| 100 Oridecon de la Cuenta | 150 | 5 en el evento | Refinar armas de nivel 3 y 4 (2 por intento). La forja los gasta primero |
| 100 Elunium de la Cuenta | 150 | 5 en el evento | Refinar armadura, casco, capa, calzado y escudo (2 por intento) |
| Galleta de jengibre | 15 | 3 por día | +20 % de EXP de base por 30 min (ver 1.2) |
| Boleto de la Plaza de EXP | 250 | 3 en el evento | 30 min más de Plaza de EXP. Sus minutos no caducan |
| Boleto de la Plaza de MVP | 350 | 2 en el evento | 30 min de Plaza de MVP (nivel de base 70) |
| Moneda de MVP | 675 | 2 en el evento | Un MVP a elegir en una sala propia (ver 2.3) |
| Sello de Runa | 100 | 5 en el evento | Quedarse con la runa vieja al resortear (la app no resortea) |

Todo llega por el correo, atado a la cuenta (la Galleta, al personaje). La tienda entera cuesta 4.800 Campanas, más 45 por día de
Galletas.

**Cuánto hay.** Con todos los contratos completos son 5.950 Campanas por cuenta (17 días de 350, del 18-dic al 3-ene), más la meta
semanal desde el 21-dic, que todavía no tiene número. No alcanza para todo: la Colección pide 4.850 y la tienda, 4.800.

**El mineral es lo que más vale.** «Nenhuma loja vende minério»: el Oridecon y el Elunium solo caen de monstruos o se purifican de 5
brutos. La forja gasta primero los de la Cuenta (`PlanDeRefino.DE_LA_CUENTA`: 984 → 9000124 y 985 → 9000125), y la app no los vende
(id de 9.000.000 o más: «es de la cuenta»). Con la tabla de refino del juego (100 % hasta +4; 48, 32, 32, 16, 16 y 8 % del +5 al +10,
y al fallar puede bajar un nivel), llevar una pieza de +0 a +7 cuesta en promedio 44 minerales; a +8, 126; a +9, 482; a +10, unos
4.200. Los 500 de cada uno alcanzan para unas 11 piezas a +7 o 4 a +8.

**La app hoy (v1.286).** Reclama los premios y, cada 30 min, gasta las Campanas en el objeto **más barato de la Colección**
(`CampanasDeLutie.alColeccion`). No lee la Tienda de Campanas, aunque el servidor la manda en el mismo bloque (`lojaDeSinos`: clave,
objeto, cantidad, precio, límite y restantes; la Galleta, en `loja`) y se compra con el mismo pedido (`trocar` con la clave). Así,
cada día, unas 350 Campanas de cada cuenta se van a visuales sin atributos. Lo ya canjeado sale en Actividad: «Navidad: canjeo …».

**Propuesta (decisión 12).** Un orden de compra por cuenta:
1. los 5 Oridecon y los 5 Elunium de la Cuenta (1.500 Campanas);
2. las Galletas que se vayan a comer;
3. la Colección, con lo que sobre.

Los boletos y las Monedas de MVP, solo con las decisiones 14 y 15. El Sello de Runa no sirve mientras la app no resortee (decisión 1).
El cambio es chico: leer `lojaDeSinos` y `loja` del mismo bloque, elegir por la lista y canjear con el pedido de siempre. Cuanto
antes, más Campanas quedan para el mineral.

### 1.2 La Galleta de jengibre (se come hasta el 10-ene)

- **En el juego.** +20 % de EXP de base por 30 min (estado 1935, «Gingerbread»). Una a la vez: la segunda se rechaza y no se gasta.
  El tiempo corre aunque no cace. «O Bot não usa o Biscoito». Solo se come hasta el 10-ene y queda atada al personaje.
- **Su nombre.** En el juego en español, el objeto (12232) sale como «Galleta bien horneada»: la traducción oficial usa para
  «Biscoito de Gengibre» el mismo texto que para la galleta 538. El estado se llama «Galleta de jengibre». Hay que reconocerla por el
  id, no por el nombre.
- **De dónde sale.** Del Contrato del día (la segunda parte da 175 Campanas **y 1 Galleta**) y de la Tienda de Campanas (3 por día, a
  15 Campanas).
- **La app hoy.** Reclama el contrato, así que **ya le llega 1 Galleta por día a cada cuenta**, y no la come: el objeto no está en sus
  datos ni en sus bonos de EXP (`BonoDeExp`). Tampoco la vende, porque lo que no conoce no se vende. Se van juntando en la mochila
  hasta que dejen de servir: hasta 17 por cuenta.
- **Propuesta** (ya hecha en la v1.288). Sumarla a los objetos de EXP de la v1.264: comerla en el mapa que más EXP da, una a la vez,
  mirando el estado 1935 para no repetir. Con 1 por día son 30 min de +20 %; con las 3 de la tienda, 2 h por día.

### 1.3 El cambio a la 2.ª clase: en el nivel de clase 40 o en el 50

- **En el juego.** La guía «Troca de classe»: «Você pode trocar no nível de classe 40, mas pode esperar até o 50. Cada nível de classe
  dá um ponto de habilidade. Quem troca no 50 leva mais habilidades da 1ª classe para sempre». Las builds oficiales piden el 50 para
  el Cazador, el Bardo y la Odalisca (la Lluvia de Flechas 9: «São os últimos pontos: suba até o nível de classe 50 antes de trocar»),
  el Hechicero, el Sabio y la línea del Taekwon.
- **La app.** Cambia en cuanto llega al 40 (`CambioDeClase.decidir`: `nivelClase < troca.nivelClase` es la única espera). Con el
  cambio en el 40, la 1.ª clase deja 39 puntos y la 2.ª, 49: 88 en total. En el 50 son 98. **Todas las builds de dos clases de la app
  piden de 94 a 98** (sin las habilidades de misión). Con el cambio en el 40, el personaje va con 10 puntos menos desde el cambio hasta
  renacer, y al final le faltan de 6 a 10 niveles de su build: los últimos de su orden.
- **Lo que cuesta esperar.** Del 40 al 50 de la 1.ª clase son 2.998.406 de EXP de clase, cuatro veces lo del 1 al 40 (755.215). Los
  monstruos dan de EXP de clase, en la mediana, el 61 % de la de base (niveles 30 a 85), así que esperar es como ir del nivel de base
  45 a cerca del 65 todavía de 1.ª clase.
- **Lo que no cuesta.** El renacer no se atrasa: el 50 de la 2.ª clase pide 16,5 millones de EXP de clase y el 99 de base, 405
  millones, así que el 50 llega mucho antes. Del 65 al 99 está el 99 % de la EXP de base: es la mayor parte del juego.
- **Por qué urge.** El Arquero (nivel de base 45, la líder) y la Acólita (39) van hacia ese cambio.
- **Propuesta (decisión 13).** Que espere al 50 cuando la build pide más de 88 puntos (hoy, todas las de dos clases). Como mínimo, que
  el panel diga qué niveles de habilidad se pierden al cambiar en el 40.

### 1.4 La Torre sin Fin: dos reglas viejas

**El piso trabado.**
- **En el juego.** Desde la 1.2.0 (18-dic), cada piso dura **20 min** (eran 12) y la subida entera, 1h30 (`tabelas.json`:
  `minutosPorAndar: 20`, `minutosPorTentativa: 90`). Si se acaba el tiempo del piso, falla y vuelve a empezar.
- **La app.** Se sale a los 30 min en el mismo piso (`Torre.kt:713-715`: «30 min en el mismo piso (12 min por intento)»). Con pisos de
  12 min eran 2,5 intentos; ahora es 1,5. Si un piso (por ejemplo uno de MVP, cada 5) no sale al primer intento, la app se rinde a
  mitad del segundo, y la entrada ya está gastada.
- **Arreglo.** 45 min (dos intentos enteros), o contar los reinicios del piso con lo que la app ya lee de la corrida (`fase:
  "recomecando"` y `restanteDoAndarMs`, `Torre.kt:342-344`).

**Por día o por semana.**
- **En el juego.** Desde la 1.1.18 (16-dic) la Torre es semanal: 2 entradas gratis, 2 con boleto y 1 por zeny, que vuelven cada lunes
  a las 00:00 de Brasilia. El cliente decide «día o semana» con `regras.limite === "semana"`.
- **La app.** Decide con `gratisPorDia` o `gratisPorSemana` y no lee `limite` (`Torre.kt:318`). Si el servidor manda `gratisPorDia`
  con `limite: "semana"` (sin comprobar), la app escribe «del día» y sube el lunes y el martes con las dos gratis. La v1.264 prometía
  otra cosa: «la segunda gratis queda para ti».
- **Arreglo.** Leer `limite` como el cliente: si viene, `diaria = limite != "semana"`.

La semana nueva empieza el lunes 21-dic: las entradas gratis que no se usen el sábado y el domingo se pierden.

### 1.5 El reset gratis y «Desaprender»

- **El reset.** La 1.1.12 dio un reset de habilidades gratis en el Hipnotizador a todo personaje que existía el 11-dic, hasta el
  10/01/2027. Angel dijo que la app no lo haga (decisión 9). Queda como recordatorio: es la última vez gratis para los que tienen
  habilidades que no sirven con su arma (KnightSkuner, con Mandoble Acelerado 6 y lanza; un Cruzado que ya aprendió Flagelo del
  Demonio). Después cuesta 1.000.000 de zeny (500.000 con VIP) o 1 voto. Si se hace a mano, la app vuelve a gastar los puntos con el
  orden de su build.
- **«Desaprender», sin reset.** El cliente de hoy tiene, en la ventana de Habilidades, los botones «▼ Um nível» («Devolve 1 ponto e
  baixa um nível») y «Desaprender» («Desaprender … e recuperar N pontos?»). Mandan `RAGIDLE_APRENDER` con `{acao: "esquecer",
  skillId, niveis: 1 | "tudo"}`. Solo aparecen si el servidor manda `desaprender: true`, y solo para los niveles por encima de
  `pisoDeGraca`. El cliente no muestra ningún costo. La nota de la wiki del 08-sep lo anunciaba: «dá pra descer o nível de uma
  habilidade que você comprou e recuperar os pontos, sem precisar zerar a árvore inteira».
- **Para Angel.** Mirar en el juego si aparecen esos botones junto a Mandoble Acelerado. Si aparecen, se arregla una habilidad sola, sin
  tocar las demás, también después del 10-ene. La app no lo usa (no hay `esquecer` en el código).

### 1.6 Lo que viene en la Navidad

| Fecha | Qué abre | Lo que se sabe |
|---|---|---|
| 21-dic | Fábrica de Regalos, la meta de la semana, la historia y recuperar días | La Fábrica convierte los materiales del Regalo Maligno en regalos («guarde os seus»). Recuperar un día y el Contrato extra se pagan con dinero real: no |
| 25-dic | Árbol de Lutie, el juego de cartas de Papá Noel y los 3 últimos de la Colección | Nada más |
| 28-dic al 3-ene | Guarida de Navidad, solo o en grupo de hasta 4 | Las entradas extra son con RO Cash; «toda entrada rende o mesmo prêmio» |
| 3-ene, 23:59 | Fin de los encuentros y los contratos | Las Campanas que no se ganaron |
| 10-ene | Último día para gastar Campanas, comer Galletas y el reset gratis | Lo que sobre |

El cliente de hoy solo trae `estado`, `resgatar`, `trocar`, `retirar` y los dos pedidos de pago: lo nuevo llega con otro cliente, y la
sesión automática lo verá en el historial de la copia. Los materiales del Regalo Maligno (Papel de Regalo, Lazo de Regalo, Cristal
Cantor y Calcetín Agujereado) son contadores del evento, no objetos de la mochila: no hay nada que guardar. Un contrato completo y no
reclamado sigue valiendo, y dormir no cuenta para el contrato.

---

## 2. Lo que la app no usa y conviene

### 2.1 Dormir y la salida

- **En el juego** («Caça automática»). Si el cliente se cierra con la X, el personaje sale «na hora e não ganha mais nada». Si la app
  queda en segundo plano o se corta internet, sigue **1 h cazando de verdad** y después **duerme**: 70 % de la EXP por hora de ese
  mapa, solo EXP, hasta 4 h (8 con VIP), no en las Plazas. «Antes de sair, aperte o botão Dormir».
- **El pedido.** `RAGIDLE_SONO_ACAO` (4036, `{"acao": "iniciar"}`), con la respuesta en `RAGIDLE_SONO` (4037). Pide 10 min cazando con
  EXP en ese mapa, estar vivo, fuera de las Plazas, y un solo personaje dormido por cuenta. Los bonos de EXP no cuentan dormido.
- **La app.** No usa Dormir. Al detenerse manda la salida (`Sesion.detener` → `Armar.czSalir`: «el servidor suelta al personaje ya»), y
  lo hace también cuando **Android cierra el servicio** (`ServicioCaza.onDestroy`). Ahí nadie pidió salir: se pierden la hora de caza
  y las 4 h de sueño de cada personaje.
- **Un riesgo que hoy no se ve.** Si un personaje queda 30 min quieto en una ciudad, el servidor lo manda a dormir («Você ficou 30
  minutos parado na cidade, e seu personagem foi dormir…»). Y desde la 1.1.10, el que está sin bot 30 min en un mapa de caza vuelve a
  su punto guardado. La app no lee el paquete del sueño (4037): lo creería cazando.
- **Propuesta.**
  1. Cuando la parada no la pidió Angel (Android cerró el servicio), cerrar sin mandar la salida: el servidor sigue con la sesión
     desatendida.
  2. En «Desconectar», mandar Dormir antes de cerrar si lleva 10 min cazando con EXP (decisión 16).
  3. Anotar el sueño que manda el servidor y despertar al personaje (`{"acao": "acordar"}`), como el cliente.

  Hay que medir cómo convive con el reintento del código 8 («la cuenta seguía conectada») al volver.

### 2.2 La config del bot: lo que el juego trae y la app no escribe

La app escribe la config del bot de cada personaje (`ConfigDeRol`, `EditarConfig`). En su código no aparecen nunca `condicoes`,
`guardarSp` (desde la v1.380, sí), `soSemOEfeito`, `consumiveis.limpeza`, `descanso` ni `atacarSemDano`. Por orden de lo que darían:

1. **Las habilidades de área, «Solo con 2 o más enemigos» (alta).**
   - La app calcula la EXP por hora de cada mapa suponiendo que el bot usa las habilidades de área solo con 2 o más monstruos juntos
     (v1.188, `Habilidades.kt:217`; su explicación dice «la usa con 2 o más juntos»).
   - Esa regla es del kit del juego, y la lista de la app lo reemplaza: «Monte a sua lista: ela sempre vale no lugar da padrão». En
     una lista propia, una habilidad sin condición «entra no rodízio sempre que estiver pronta» (cliente). Así el bot la gasta también
     contra uno solo, y el SP se va antes de lo calculado.
   - Con `skills.porSkill[id].condicoes = {inimigosMin: 2}`, y una de un objetivo detrás en la lista, el bot haría lo que calculó la
     app: «Se a condição não vale agora, o Bot pula só esta habilidade e usa a próxima». Los perfiles listos del juego lo hacen así
     («Crux Divinum, e o Impacto Explosivo quando 2 ou mais monstros lutam com você»).
   - Las listas por monstruo de la app llevan 0 o 1 habilidad (`Roles.kt:734-736`); el juego deja hasta 5.
   - Le toca al Caballero (Golpe Expansivo, Blandir Lanza, Impacto Explosivo), al Cruzado (Gran Cruz) y al Arquero (Lluvia de
     Flechas).
   - Riesgos: con «Preferir la habilidad que más daño hace al objetivo» (la app la enciende con 2 o más en una lista), el área podría
     no salir nunca. Se evita poniendo a la de un objetivo la condición contraria («Solo con hasta 1 enemigo», `inimigosMax: 1`): así
     nunca compiten. Hay que sumar `porSkill` a lo que la app compara (`ConfigDeRol.partes`) y ver en vivo que el servidor acepta la
     entrada.
2. **«Guardar SP para los buffs» (alta).**
   - `ConfigDeRol.reservarSp` (`Roles.kt:659-679`) pasa a «solo golpe básico» con el 20 % de SP y vuelve con el 45 %. Cada cambio es
     un `aplicar`, que llega con hasta ~5 min de retraso (lo dice su comentario).
   - El juego trae lo mismo del lado del servidor, en cada lanzamiento: `guardarSp {ligado, porcento}` (de 5 a 95 %), «o SP fica para
     os buffs e as curas, que continuam normalmente». Los perfiles listos lo usan con el 35, el 60 y el 70 %.
   - Propuesta: quien mantiene apoyos o cura, `guardarSp` con el % que ya calcula `configDeRol`. `reservarApoyo` sigue.
   - Sin comprobar: si también frena «Curar como ataque», que hoy la app apaga.
   - **Hecho a medias (v1.380):** quien ataca y mantiene un buff caro va con `guardarSp` (el % que cubre ese buff). Quien cura o apoya
     sigue con `reservarSp` y `reservarApoyo`.
3. **El nivel de uso (media).**
   - La app pone siempre `"nivel": "aprendido"`. El juego deja un nivel fijo por entrada: «Nivel de uso: un nivel menor gasta menos
     SP».
   - Ejemplo: Golpe Fulminante cuesta 8 SP del nivel 1 al 5 y 15 del 6 al 10. El 5 da 250 % por 8 SP y el 10, 400 % por 15: 31 %
     contra 27 % por punto de SP. Gran Cruz va de 37 a 100 SP, y Magnus Exorcismus de 40 a 58.
   - `HabilidadesPorMonstruo` ya reparte el SP según lo que ahorra cada punto: podría probar los niveles bajos como opciones.
   - No para los apoyos: sus efectos duran según el nivel.
4. **«Solo cuando termine el efecto» (media).** `soSemOEfeito`, en las habilidades que el servidor marca `renovavel` o
   `relancaPelaArea`. Sirve para no relanzar Impacto Explosivo con su bono de fuego puesto, ni un área de suelo que todavía dura. Va en
   la misma entrada que el punto 1.
5. **«Objetos que quitan estados» (media, riesgo bajo).** `consumiveis.limpeza` viene apagado y vacío. El servidor manda en
   `consumiveis.limpezas[]` los objetos de la mochila que sirven (Poción Verde, Panacea…). Encendido, el que queda silenciado o
   envenenado bebe y vuelve a actuar. Hoy el bot nunca los usa y, como no están en ninguna lista del bot, la app no los protege de la
   venta (`Registro.objetosDelBot`).
6. **Lo que dice el bot y la app no lee (media).**
   - `status.detalhe` dice por qué no ataca: la condición de la habilidad, el SP guardado para los buffs, silenciado, falta un objeto.
   - Hay estados que la app no traduce: sentado, Ala de mosca, poción de velocidad y los del almacén.
   - Los `avisos`: desde la 1.1.12, al guardar, el bot avisa «quando a rotação gasta mais SP do que recupera».
   - Con los puntos 1, 2 y 5 hace falta para explicar en el diagnóstico por qué el bot no ataca.
7. **Los objetos de EXP (baja).** El servidor dice si las comidas de Halloween todavía dan EXP (`consumiveis.eventoDoHalloween`) y qué
   objetos de EXP valen ahora (`consumiveis.exps[]`). La app lo aprende comiendo una y esperando 15 s (`BonoDeExp.kt:148-190`): fuera
   del evento, gasta una de vez en cuando. No conviene encender los objetos de EXP del bot: la app elige mejor dónde comerlos.
8. **Menores.**
   - **Perfiles** (`perfil-salvar`, `perfil-pronto`, `perfil-voltar`): guardar la config de Angel como perfil antes de la primera de la
     app sería una red de seguridad («usar um perfil nunca liga o Bot»). Ojo: `RAGIDLE_PERFIL` (4106 a 4108) es la tarjeta pública del
     jugador, no los perfiles del bot, que van por 4016.
   - **«Sentarse para recuperar SP»** (`descanso`): solo para quien caza solo o el líder, y midiendo antes.
   - **«Atacar aunque no cause daño»**: para que el tanque del grupo sujete al monstruo que su arma no hiere.
   - **Las flechas elementales automáticas** son VIP.
   - **El viaje del bot a la ciudad** (`armazem`, `cidades`): el cliente lo borra antes de guardar y no tiene pantalla, pero sí los
     textos de estado («A mochila pesou… o Bot está indo à cidade que você escolheu»). Si el servidor lo enciende, chocaría con los
     mandados de la app. Hay que vigilarlo en las próximas copias.

Nada de esto choca con lo decidido: la Ala de mosca automática sigue siendo de Angel, y lo que tiene costo (las transclases, el Ninja,
las monedas del Pistolero) lo sigue encendiendo él a mano.

### 2.3 La Moneda de MVP

**En el juego** (wiki «Sala de MVP»):
- Cae 1 de cada 20.000 monstruos derrotados en los mapas de caza, igual para todos (el VIP, los eventos y la suerte no la cambian). No
  cae en las Plazas, la Sala de Entrenamiento ni la Sala de MVP, ni de monstruos invocados.
- En Prontera, doble clic en la moneda: sale la lista de los MVP de los mapas que ya abrió por nivel, del más débil al más fuerte.
  Elegido uno, va a una sala solo suya y el MVP nace enfrente. Hay 30 min para ganarle.
- La pelea está ajustada para que «um personagem médio do nível 70 em diante», solo, tarde de 25 a 28 min. El botín es el del MVP,
  cartas incluidas.
- La moneda se gasta solo cuando nace el MVP. Si se cae el servidor, vuelve por el correo. Si muere adentro, se puede revivir ahí
  pagando zeny unas pocas veces, o salir y perderla.
- Los Fantasma (Serpiente Suprema, Pesar Nocturno y Memoria de Thanatos) no reciben golpe neutro: el menú avisa.

**La app hoy.** No la cuenta, no la muestra y no la usa. Pesa 0, no se vende, y la app deja en la mochila todo lo de id 9.000.000 o
más, así que **las que cayeron desde noviembre siguen ahí**. Cuenta cualquier monstruo: a 500 monstruos por hora entre los cuatro, es
una cada 40 h de caza.

**Propuesta (decisión 14).**
1. Mostrar las Monedas de MVP de cada uno en su panel. Es barato y sin riesgo.
2. Guardarlas hasta el nivel 70. Que Angel elija el MVP por el botín que le sirve a la build (la wiki: «guarde a moeda para o chefe
   que tem a carta ou o item que sua build precisa») y use una a mano, con la app registrando el menú.
3. Después, si conviene: que la app la use sola en el personaje de nivel 70 o más que el motor dé ganador con margen.

### 2.4 Los boletos

- **Plaza de EXP.** Los 30 min del día ya los usa la app. El Boleto de la Plaza de EXP suma 30 min más, y sus minutos no caducan. Cada
  personaje usa hasta 2 por día. En esta Navidad se compran con Campanas (3 por cuenta).
- **Torre sin Fin.** El piso 10 da la primera vez 1 Boleto de la Torre sin Fin, atado al personaje, y los cuatro lo ganan a la vez.
  Con boleto, el grupo también puede empezar en un piso que los cuatro ya alcanzaron.
- **Plaza de MVP.** Una Morroc propia con 8 MVP que vuelven 1 min después de morir; base 70; sin VIP, solo con boleto. Es la Fase 6
  del plan («más adelante»).
- **La app hoy.** No usa ningún boleto: cuando la Guardiana ofrece usarlo, contesta que no, porque «se compran con dinero real»
  (`Plazas.kt:29`). Ya no es siempre así. La Torre tampoco usa el suyo.
- **Propuesta (decisión 15).** Usar los boletos que ya están en la mochila, cualquiera sea su origen, porque ya están pagados: en la
  Plaza de EXP, en el personaje y el piso que más EXP dan; en la Torre, una subida más con los cuatro.

### 2.5 Las pociones de velocidad de ataque

- **En el juego.** Se venden en las tiendas de Prontera. Poción de Concentración (−10 % de espera entre ataques, todas las clases,
  800 z), Poción para Despertar (−15 %, nivel 40, 1.500 z; no la usan el Acólito, el Sacerdote, el Bardo ni la Odalisca) y Poción
  Berserk (−20 %, nivel 85, 3.000 z; de las clases de los personajes, solo el Caballero y el Cruzado). Solo cuenta la más fuerte. El bot
  del juego las mantiene puestas si se marcan en «Pociones de velocidad y Agua Maldita» (`consumiveis.buffs`, hasta 32 objetos), «só
  com o Auto Caça ligado».
- **La app.** No las compra ni las marca. Su motor ya calcula la espera entre ataques.
- **Propuesta.** Medir con el motor cuánto sube la EXP por hora del que pega con el golpe normal y cuánto zeny cuesta por hora. Si
  gana, comprarlas y marcarlas en su bot. La duración no viene en los datos (en el clásico, 30 min).

### 2.6 Los hitos del Codex al elegir mapa

- **En el juego.** Cada especie da puntos del Codex por hito: 300, 1.000, 5.000 y 20.000 monstruos (los comunes); 200, 5.000 y 10.000
  (los mini jefes); 2, 10 y 20 (los MVP). El servidor manda cuántos puntos da cada hito (`porDegrau`) y suma aparte las entradas
  completas. Los puntos compran 12 atributos de la cuenta: ATQ, MATQ, DEF, MDEF y HP máximo +0,5 % por nivel, SP máximo +1 %,
  recuperación de HP y SP +3 %, velocidad de ataque +0,25 %, recarga −0,5 %, FLEE +1 y acierto +1,5 (hasta el nivel 20).
- **La app hoy.** Gasta los puntos (v1.182) y lee del Codex el botín de cada especie. El servidor también manda, por especie, los
  monstruos derrotados y sus hitos (`abates`, `degraus`, `garantidos`), y la app no los lee. La elección de mapa suma la Jornada
  (v1.185), no el Codex.
- **Propuesta.** Sumar a cada mapa los puntos del Codex que tiene cerca, como la Jornada, o al menos como desempate. Los primeros 300
  de cada especie nueva son un punto rápido, para siempre y para toda la cuenta.

### 2.7 Lo que el servidor ya mide y la app no lee

Todo esto es solo lectura: no mueve al personaje ni gasta nada.

| Paquete | Qué trae | Para qué le serviría a la app |
|---|---|---|
| Caza medida (`RAGIDLE_CACA_MEDIDA`: se pide con 4020, llega por 4021) | Por personaje y mapa: minutos, EXP de base y de clase por hora, zeny por hora, pociones por hora, muertes y monstruos por hora, y el sello Seguro (7 golpes o más del peor monstruo), Cuidado (de 4 a 6) o Arriesgado (de 1 a 3), con el equipo de ahora | Aprender también de lo que pasó cuando no miraba (en el navegador, en la hora sin conexión) y contrastar su riesgo. «Explorar» no: mueve al personaje |
| La ficha (`RAGIDLE_PEDIR_FICHA` 4095, llega por 4079) | El Status que calcula el servidor: ATQ y MATQ por partes, DEF, MDEF, HIT, CRIT, FLEE, ASPD, modificadores y resistencias | Comprobar la calculadora antes de cazar. Hoy se corrige con lo medido en combate |
| Comparar (`RAGIDLE_ITEM_ACAO` `comparar`, 4056 → 4057) | Qué cambia si se equipa una pieza | Comprobar la elección del equipo sin ponérsela |
| `RAGIDLE_BOT` (ya lo lee) | `contexto.mapaElegivelParaDormir`, `faltamMsParaDormir`, `bonusTemporariosAtivos`, `morteVoltaPara` | Dormir (2.1) y los bonos activos. Hoy lee solo `rotuloDoMapa` y `ehCidade` |
| `RAGIDLE_RELATORIO_OFFLINE` 4092 (hoy solo lo anota) | Lo que ganó sin conexión, y si la sesión desatendida llegó al tope | Mostrárselo a Angel |
| `RAGIDLE_REINICIO` 4008 (hoy solo lo anota) | Cuándo vuelve el servidor tras el reinicio, y cada cuánto probar | Reconectar a tiempo |
| `RAGIDLE_LOG` 4066 | Los avisos del sistema en el chat («sem Gema Azul», el homúnculo…) | Diagnóstico |

### 2.8 El refino: lo que cuesta de verdad

- **La guía** («Refino»): «+8 a +10 é para depois… Faça isso numa peça que você vai usar por muito tempo». Nunca se rompe: al fallar,
  se pierden el mineral y la tasa, y puede bajar un nivel.
- **Lo que cuesta**, con la tabla del juego y contando las caídas:

  | Paso | Intentos del paso | Desde +0 |
  |---|---|---|
  | +4 → +5 | 2,5 | 6,5 |
  | +5 → +6 | 5,5 | 12,0 |
  | +6 → +7 | 9,8 | 21,8 |
  | +7 → +8 | 41,3 | 63,1 |
  | +8 → +9 | 177,7 | 240,8 |
  | +9 → +10 | 1.851 | **2.092** |

  Una armadura a +10 son unos 4.200 Elunium y 6,4 millones de tasas. El 99 % del costo de un +10 está entre el +7 y el +10.
- **La app.** `PlanDeRefino` sigue lo que pidió Angel («todo a +10»), con un tope de zeny por paso. El tope frena el zeny, no el mineral,
  que es lo escaso.
- **Un cálculo que se queda corto.** «Próximas mejoras» toma el costo de un refino como `intento / chance` y no cuenta volver a subir
  después de caer (`EquipoDeBuild.kt:1288-1306`). Subestima el +8 unas 6,6 veces y el +10 unas 148. `PlanALargoPlazo` sí cuenta las
  caídas. Solo afecta a lo que se muestra.
- **Propuesta.** Usar en «Próximas mejoras» el mismo cálculo que `PlanALargoPlazo`. Y que Angel vea la cifra: «+10 en todo» son unos
  2.100 intentos por pieza; con «+7 en lo que se cambia pronto» se gasta cerca del 1 % de eso.

### 2.9 Votar

Votar es gratis, pero la app no vota ni avisa. Se gana 1 Vote Cash por voto en cada sitio, y la tienda de votos da la Tarjeta de EXP
(+25 % de EXP de base y de clase por 2 h) por 2, el VIP de 7 días por 45 y el de 30 días por 90.

El VIP es lo más grande que queda («VIP e RO Shop»):
- +30 % de EXP de base y de clase, +20 % de drop y +10 % de cartas;
- 8 h de Dormir; 60 min de Plaza de EXP y de Zeny (y 300.000 z de tesoro); Plaza de MVP todos los días;
- la vaga 3 de Builds de puntos;
- y, sobre todo, **pasar objetos entre las cuentas**: en un intercambio entrega el lado VIP, y en el Almacén de la Familia guarda el VIP
  y retira cualquiera. Con una sola cuenta VIP, la pieza que le cae al que no la usa llega al que sí. Es el «problema más grande» de
  `FARMEO_DE_EQUIPO.md`.

Votar es en sitios de fuera: la app no puede votar. El servidor sí le dice cuántos votos hay libres (`RAGIDLE_VOTO`, `liberados`) y el
enlace de cada sitio, así que podría avisar. Gastar los votos sigue siendo de Angel (`PLAN_PROGRESION.md`, 8.4).

### 2.10 Menores

- **Los bonos del equipo del juego.** El equipo del juego enciende por unas horas bonos de drop, de reaparición o de EXP, con un ícono
  de estado («fique caçando enquanto ele dura: vale para o Bot também»). La app conoce los estados (`BonoDeExp`, `BonoDeDrop`), pero
  no cambia de plan con ellos. Con uno encendido, podría no salir a los mandados que se pueden posponer y elegir el mapa que lo
  aprovecha.
- **«Objetos ignorados».** La app usa esa lista de la recogida (hasta 300) solo para repartir el botín dentro del grupo. Ignorar lo que vale poco por peso y no sirve para misiones, cartas ni refino daría menos viajes a vender.
- **El Pase de Batalla.** Las semanales son 15.000 monstruos de hasta 20 niveles menos que el tuyo, y avanzan solas cazando. Al farmear
  en mapas mucho más bajos no cuentan, y la app no lo pesa. Cambiar una diaria por otro monstruo (`trocar-missao`, 100.000 z) serviría
  con una diaria de un monstruo al que no se llega.
- **La Cocina y el peso.** «Se o prato pronto não couber na sua carga, ele se perde» (1.1.3). La app cocina sin mirar el peso libre
  (`Sesion.ticCocina`). El riesgo es bajo, y el arreglo, barato.
- **Los canales con gente.** «Quanto mais gente caçando no canal, mais monstros nascem para todos» (1.0.6). ✓ v1.366: la app entra al
  canal con más gente que no esté lleno (en la Guarida de los Jefes, al más vacío) y anota la población que manda el servidor
  («Población de … : 168 monstruos con 12 jugador(es); la base del mapa es 140 y llega hasta 280»). La cuenta de la caza sigue contando
  a la gente solo como competencia: con esos números se podrá poner los monstruos que hay de verdad.
- **Pedir el liderazgo** (`pedir-coroa`): si la líder queda 15 min sin jugar, otro del grupo puede pedir el liderazgo para que el grupo
  siga, y la líder tiene 10 s para negarse. La app no lo usa.

---

## 3. Lo que todavía no sabemos usar

| Qué | Qué falta saber | Cómo se aprende |
|---|---|---|
| «Desaprender» (1.5) | Si el servidor lo tiene encendido y si cobra algo | Mirar la ventana de Habilidades en el juego |
| La Torre por semana (1.4) | Qué manda el servidor en `regras` (`limite`, `gratisPorDia` o `gratisPorSemana`) | El registro de la app en la próxima subida |
| El menú de la Moneda de MVP (2.3) | Cómo viene la lista de MVP, qué se contesta y cuánto baja el MVP en la sala | Usar una a mano con la app registrando el diálogo |
| La Plaza de MVP | Los 8 MVP de la semana (los dice el NPC) y cuánto aguanta cada personaje | El diálogo del NPC y la evaluación de riesgo de la Fase 6 |
| Las fases nuevas de la Navidad (21, 25 y 28-dic) | Sus pedidos y premios no están en el cliente de hoy | Llegan con el cliente nuevo; la sesión automática los ve |
| La quest de la Cocina (decisión 7) | Dónde está cada NPC y qué se contesta. La wiki ya trae los pasos: Charles Orleans pide base 50 y no ser Aprendiz, Madeleine Chu da el libro 1 y 10 kits, el Paquete de comida va a Chulsoo, en Payon | Hacerla a mano una vez, con la app registrando |
| Reparar la pieza rota (decisión 8) | El diálogo y el precio del NPC de reparación | La primera pieza rota que se vea en vivo |
| «Guardar SP para los buffs» (2.2) | Si también frena «Curar como ataque» | Probarlo en un personaje, con el estado del bot a la vista |
| El viaje del bot a la ciudad (2.2) | Si el servidor lo enciende y cómo se configura | Las próximas copias del cliente |
| Morir: `RAGIDLE_RENASCER` o `CZ_RESTART` | El cliente manda `RENASCER` («Voltar para …»); quizá respeta la vuelta a la entrada de una Plaza o una sala y el de la app no | Comparar en vivo dónde aparece cada uno |

---

## 4. Lo que el juego tiene y no conviene (y por qué)

| Sistema | Qué da | Por qué no |
|---|---|---|
| VIP | Mercado, intercambio y tienda de jugador; guardar en el Almacén de la Familia; el Ala de mosca automática; Plaza de MVP y de EXP más largas | Las cuentas no tienen VIP. Con votos sí se puede (2.9) |
| RO Cash | Boletos de la Torre (5 cada uno), impulsos del Pase, resorteo de runas, entradas extra de la Guarida de Navidad, recuperar días de la Navidad, el Contrato extra | Sin dinero real |
| Cofre de la Ciudad | Donar 100.000 z da de +10 a +50 % de EXP de base y de +2 a +15 % de cartas por 2 h | Angel: no donar zeny |
| Resortear y lapidar runas | Otra rareza y otro valor: 2.000.000 z (+250.000 para quedarse con la vieja); el Catalizador asegura la Legendaria en la 25.ª | Lo decide Angel (decisión 1); la app no lo hace |
| Reset en el Hipnotizador | Devolver los puntos: 1.000.000 z (gratis el de habilidades hasta el 10-ene) | Decisión 9: no lo hace la app. Ver «Desaprender» (1.5) |
| Títulos y la Colección de Navidad | Aspecto, marco y título | «Só visual: não dá bônus de atributo» |
| Álbum de Disfraces y la Costurera | Puntos de colección y títulos | Sin atributos; cada receta pide 5 Hilos, 15 Retazos y 10.000.000 z |
| Removedor de Cartas | Sacar una carta de una pieza | 100.000 z y 50 % de fallar |
| Descartar las piezas del Edén | Liberar la mochila de lo que el NPC no compra | Es irreversible |
| Objetos de la Plaza de Zeny | Moneda y Bolsa de Monedas de Poring, Barra de Midgard, Cofre del Rey Poring | Solo se venden al NPC; la app ya los vende |
| Temple Rúnico, Instinto del Aprendiz, Sabiduría Extrema | Pasivas que se aprenden con una quest, sin gastar puntos | Solo para Herrero, Superaprendiz y Profesor. Si un personaje llega a esa clase, basta con aceptar la quest a mano: el piloto la sigue solo |
| El balcón del Herrero (`meu-refino`) | +3 % por refino hasta +10 en las piezas propias | Solo el Maestro Herrero |
| Mirar transmisiones (`LIVE`) | Puntos y +15 % de drop | Simular que se mira es hacer trampa |

---

## 5. Lo que la app ya aprovecha (para no volver a proponerlo)

| Del juego | En la app |
|---|---|
| Plaza de EXP y Plaza de Zeny (30 min por día cada una) | Sí, cada uno a la suya (desde el 26-nov; v1.280, también con misiones) |
| Torre sin Fin | La subida gratis con el grupo de 4 (v1.222, v1.249 y v1.286), sin pagar nunca |
| Álbum de Cartas | Registra las comunes que le faltan; las de MVP y mini jefe las decide Angel (v1.190) |
| Cocina | Come y cocina (v1.209) |
| Codex | Gasta los puntos (v1.182) y lee el botín de cada especie |
| Pase de Batalla | Sus misiones en la elección de mapa y los premios (v1.274) |
| Jornada de Midgard | En la elección de mapa (v1.185) |
| Misiones del Tablón, la Historia, las de habilidad y las páginas del Álbum | Las toma solas (v1.275 a v1.277) |
| Asistencia, correo y cupones | Los recoge |
| Builds de puntos | El espacio de pelea para quien apoya y caza sola (v1.244 y v1.290) |
| Objetos de EXP (manuales, bonificaciones, comidas de Halloween) | En el mapa que más EXP da (v1.264) |
| Refino, Purificar Mineral, Oridecon y Elunium de la Cuenta | Todo a +10, con reserva de zeny |
| Despensa del homúnculo y Ración Alquímica | v1.221 |
| Fragmentos de Catalizador | Los cambia solos (v1.291) |
| Monstruos Elite | En los cálculos (v1.185) |
| Almacén de la Kafra | Guarda en lote (v1.207) |
| Farmear por mi cuenta y Copiar la caza del líder | «Cada uno en su zona» al farmear equipo (v1.223, v1.227 y v1.228) |
| Renacimiento | Automático, con la build trascendida (v1.185 y v1.239) |
| Navidad | Reclama el contrato y canjea la Colección (v1.286; ver 1.1) |

Las reglas de las notas de parche que tocan a la app (precios del refino y las pociones, balas a 6 z, regeneración hasta el 70 % de
peso, castigo de EXP, venta mínima, músicos, runas, vida de los MVP, drops, nombres prohibidos, grupo privado, la Torre de la 1.2.0) ya
las cumple.

---

## 6. Textos y documentos con datos viejos

| Dónde | Qué dice | Qué es hoy |
|---|---|---|
| `Torre.kt:8-11` (cabecera) | «1 entrada gratis por día» | Semanal desde la 1.1.18: 2 gratis por semana |
| `Torre.kt:29` | La amenaza «cobra de 50 a 250 millones» | De 15 a 100 millones (la app nunca la paga) |
| `Torre.kt:713-716` | «12 min por intento», «el de las reglas (1 h)» | 20 min por piso y 1h30 (ver 1.4) |
| `Plazas.kt:7-8` | «El tiempo es por cuenta» | Por personaje (1.0.2) |
| `Plazas.kt:29` | Los boletos «se compran con dinero real» | También con Campanas y con el premio del piso 10 de la Torre |
| `ESPECIFICACION.md:104` | La build sigue las «órdenes `DISTRIBUIR` y `APRENDER`» | La app usa los paquetes estándar (0x00bb y 0x0112) |
| `ESPECIFICACION.md:10935` (v1.286) | La Tienda de Campanas son «consumibles con límite por día» | Solo la Galleta tiene límite por día; dos objetos son mineral de refino |
| `Roles.kt:111` | Colmillo Sombrío «solo sale estando escondido» | El bot tiene «Colmillo Sombrío invisible» (`assassino.tocaiaAteSpPorcento`). Solo importa con un Asesino |

Las guías del juego también se contradicen entre ellas:
- **El peso al 90 %.** «Como ganhar zeny» y la FAQ dicen que el bot «não usa habilidades». El glosario y el cliente dicen que sigue
  atacando y usando habilidades, sin regenerar ni recoger. La app vende al 70 %: no le afecta.
- **El bono del grupo.** La guía «Grupo» dice de +13 % (2) a +50 % (10), y su propia tabla, de +26 % a +100 %. La app usa la tabla, que
  es lo que el juego dio en vivo.
- **El ataque básico por clase.** «Escolhendo sua classe» da multiplicadores por clase que el motor ya no tiene (solo el Aprendiz, ×2).
  La app sigue el motor.

---

## 7. Decisiones para Angel

12. **La Tienda de Campanas** (hasta el 10-ene). ¿Cambio el orden de las Campanas? Primero los 5 Oridecon y los 5 Elunium de la Cuenta
    (1.500 por cuenta), después las Galletas, y la Colección con lo que sobre. Recomiendo que sí, ya: cada canje de hoy en la
    Colección es mineral que no se compra.
13. **El cambio a la 2.ª clase.** ¿Que espere al nivel de clase 50 cuando la build pide más de 88 puntos (hoy, todas las de dos
    clases)? Recomiendo que sí: unos 20 niveles de base más como 1.ª clase, a cambio de 10 niveles de habilidad durante el resto del
    juego, y el renacer no se atrasa.
14. **Las Monedas de MVP.** ¿Las muestro y las guardo hasta el nivel 70? La primera la usarías tú, con la app registrando el menú;
    después, si conviene, la usaría sola. Recomiendo mostrarlas ya.
15. **Los boletos ya pagados.** ¿Uso los que ya están en la mochila: el de la Torre del piso 10 (una subida más con los cuatro) y los de
    la Plaza de EXP, si compras con Campanas? Recomiendo que sí.
16. **Desconectar.** ¿Que «Desconectar» mande a dormir (70 % de la EXP del mapa, hasta 4 h) en vez de sacar al personaje? Cuando
    Android cierra la app, que no lo saque. Recomiendo que sí, con una opción para salir del todo.

Para mirar en el juego (sin decisión): si en la ventana de Habilidades aparecen «▼ Um nível» y «Desaprender» (1.5).

---

## 8. Fechas (hoy, sábado 19-dic; horas de Brasilia)

| Cuándo | Qué | Qué se pierde si no se usa |
|---|---|---|
| Cada día, a las 00:00 | Contrato de Navidad: 175 + 175 Campanas y 1 Galleta | Nada si se cumple: el contrato completo sin reclamar sigue valiendo. El día sin cumplir solo se recupera pagando |
| **Lunes 21-dic, 00:00** | Vuelven las entradas de la Torre de la semana; el piso alcanzado vuelve a 0 | Las entradas gratis de esta semana que no se usen |
| 21 al 24-dic | Fábrica de Regalos y meta semanal (la app reclama `semanal`) | — |
| 25 al 27-dic | Árbol de Lutie, el juego de cartas y los 3 últimos de la Colección | — |
| 28-dic al 3-ene | Guarida de Navidad, todavía no en el cliente | Sin comprobar: la entrada gratis de cada día |
| 3-ene, 23:59 | Fin de los encuentros y los contratos | Las Campanas que no se ganaron |
| **10-ene** | Último día para gastar Campanas (Colección y Tienda), comer Galletas y el reset gratis | Las Campanas que sobren; las Galletas; el reset pasa a 1.000.000 (500.000 con VIP) o 1 voto |
