# Plan de mejora · progresión de los personajes

Escrito el 29-nov-2026 sobre la v1.184, con el diagnóstico de la v1.183 y la wiki interna del juego (rama `cliente-del-juego`,
cliente 2.0.0-20261128115509). Pedido de Angel: «un plan detallado… que se centre en las progresiones de los personajes, no solo en
cazar: refinamiento, runas y lo que ya tenemos; corregir errores si existen, mejorar lo implementado e implementar más si hace falta».

Cada punto dice **qué**, **por qué** (la evidencia), **cómo** y **cómo se comprueba**. Cada fase sale en una o más versiones,
con pruebas, APK y una línea nueva en el diagnóstico para verlo en vivo.

> **Estado (29-nov):** Angel pidió todas las fases juntas («que no gaste en runas; el renacimiento automático está bien»). La
> **v1.185** hizo las fases 1, 2, 3, 4, 5 y 7; los puntos llevan su marca (✓ hecho, ✗ no se hizo y por qué). Queda la fase 6 (MVP) y
> verlo todo en vivo (fase 0 y los «Comprobar»).

---

## 0. Lo que ya hace la app

| Área | Qué hace solo | Desde |
|---|---|---|
| Caza y mapa | Elige el mapa por EXP/h y riesgo, con el canal con más gente (ahí el juego pone más monstruos; v1.366) y el grupo junto; con un bono de EXP para aprovechar, el que más EXP da, y ahí (y en la Plaza de EXP) cada uno usa sus objetos de EXP; al cazar a uno solo, el bot también mata a los agresivos que le harían daño y vence (los demás ignorados cuentan en el riesgo) | v1.17x, v1.264, v1.271 |
| Grupo | Reparto de EXP, nadie fuera de los 15 niveles, el apoyo que se atrasa sube aparte (el Acólito, con el espacio de pelea de las builds de puntos), la praça de EXP espera y se sale de ella al pasar 10 arriba del de menor nivel; las cuentas son iguales: cada una en uno de hasta 3 grupos (con su nombre, su líder y sus reglas), sola o apagada, en Ajustes › Cuentas y grupos (cada grupo se crea y se edita en su hoja: nombre, cuentas, líder y reglas; la tarjeta dice cómo se llama en el juego y por qué no se llama como le pusiste; vacío, el de su líder); la que juega sola: su mapa, sus misiones con su piloto y su tienda, y también su Pase de Batalla, las cartas que le faltan a su cuenta y las piezas de su build; la líder de cada grupo, lo mismo para todas las de su grupo; si el juego no deja el nombre, el líder prueba otro y Cuentas y grupos dice por qué no hay grupo; los 15 niveles se cuentan dentro de cada grupo; el líder no se queda en un mapa donde su apoyo no entra; el apoyo caza sola y entra a sus plazas con el espacio de pelea por su build, sin hacer falta «Solo apoyo»; el que solo apoya se queda con el grupo aunque vaya muy por encima de quien lo lleva | v1.177–178, v1.244, v1.269, v1.274, v1.282, v1.285, v1.287, v1.289, v1.290, v1.292, v1.294, v1.301, v1.314 |
| Grupo en dos teléfonos | Un grupo repartido en dos teléfonos con un código, sincronizados por el wifi (o por turnos si no se encuentran); los dos se manejan desde el que lleva el grupo, que muestra también lo que recogen los del otro | v1.385–387 |
| Roles y habilidades | Rol por personaje, ataques y apoyos por monstruo, pociones | — |
| Equipo de la build | Compra en Prontera, se pone lo de la mochila, compara con el Eden | v1.15x–167 |
| Refino | Todo lo puesto hasta +10 (o hasta el límite que elijas para cada pieza) y la purificación, con su propio reloj: al juntar el mínimo de minerales que elijas, en un solo viaje | v1.172–181, v1.201, v1.383 |
| Pieza nueva | Se refina en la mochila hasta superar a la puesta y entonces se pone | v1.184 |
| Clase | 1ª y 2ª clase solas (prueba, Mestre, build); entre varios NPCs con el nombre del Mestre, el de su lugar; no va con puntos de habilidad sin gastar si el cambio los pide, contesta la confirmación del juego y nota el cambio también por el nivel de clase | v1.16x, v1.205, v1.284 |
| Misiones | Piloto de misiones, cursos del Eden, pase de batalla; compra en el NPC lo que se entrega; cada tipo del juego (Tablón, Historia, Álbum, vagas por tipo) sin trabarse; elige en las escenas, vuelve a «Aventura completa» y saca del armazém lo guardado; el curso del Eden de cada acompañante compra con lo suyo; la Historia y las misiones de cada acompañante, con su piloto y con todo el grupo cazando, por turnos (una de cada uno; o, por su cuenta, las caza él); toma solo la Historia, el Prólogo, los contratos del Tablón y las misiones de habilidad que puede hacer, las páginas del Álbum y, cuando no hay otra cosa que cazar, la Jornada (un mapa a la vez) y los contratos que se repiten; las cartas del álbum van aparte, después de las misiones | —, v1.213, v1.214, v1.215, v1.216, v1.264, v1.269, v1.275, v1.276, v1.277, v1.278, v1.283 |
| Praças | EXP y Zeny de a uno; la principal entra también con el piloto de misiones cazando (menos en una prueba de cambio de clase) | v1.13x, v1.280 |
| Álbum | Registra las cartas comunes y reclama hitos | v1.13x |
| Codex | Gasta los puntos según el papel | v1.182 |
| Cartas | Farmear las del álbum que faltan (con el grupo, o cada uno las de su cuenta), aparte de las misiones: después del pase y del piloto de misiones | v1.179, v1.274, v1.277 |
| Juego | Copia automática del cliente y la wiki cada 6 h; issue de aviso si el motor del juego cambia y la app no | 28-nov, v1.206 |
| Daño | El balance de cada habilidad por clase y lo que suma según el blanco, del motor del juego (contenido 271); el motor de la app revisado fórmula por fórmula contra el del juego | v1.206, v1.213, v1.217 |
| App | Se actualiza sola desde Releases (con la llave de GitHub); lo automático, en un solo lugar (Bot › Lo que hace la app), y en la ficha de cada uno lo suyo (se apaga para él solo); el APK sale solo si pasan sus pruebas | v1.204, v1.206, v1.281 |

---

## Fase 0 · Comprobar en vivo lo último (sin código)

Con el próximo diagnóstico confirmar:

- **v1.181, la forja con su reloj:** que aparezcan líneas «Forja [nombre]: voy a refinar…» y que la Lanza y el Turbante suban.
- **v1.182, los puntos del Codex:** ya se vio funcionar. Falta Redingo, que aparecía «todavía sin leer» al reconectar.
- **v1.184, preparar en la mochila:** cuando la build pida otra pieza, que salga «Refino … (en la mochila, antes de ponérsela)» y
  después «me la pongo».
- **v1.179, farmear cartas:** si está encendido, la línea «CARTAS · …» en Estado.

---

## Fase 1 · Errores y huecos que se ven en los diagnósticos

1. ✓ v1.185 · **La config de combate podría reaplicarse en cada vuelta.**
   - *Evidencia:* la v1.180 decía «Esta vuelta aplicó primero la config de combate…» y la noche sin refino.
   - *Cómo:* contar por personaje cuántas veces por hora se guarda su config. Si pasa de un tope, anotar qué campo cambia entre una y
     otra y corregir el que oscila (el filtro del pase contra el del autopiloto, una poción, un apoyo que pausa).
   - *Comprobar:* una línea «Config: N guardados/h · cambia: …» en el diagnóstico.
2. ✓ v1.185 · **La probabilidad de carta está mal en los cálculos.**
   - *Evidencia:* la wiki dice que la común cae al 0,005 % (1 de cada 20.000); la app usa 0,01 %. Cambia lo que muestra
     «Cartas: farmeo …», no qué carta elige. Faltan también el monstruo Elite (1 de cada 100, triple de drop) y los bonos de drop.
   - *Cómo:* 0,005 % cuando el Codex del servidor no da la tasa, más el factor Elite.
   - *Comprobar:* prueba con la tasa nueva.
3. ✓ v1.185 · **El álbum gasta cartas que la build quiere encajar.**
   - *Evidencia:* `paraRegistrar` registra toda carta común no registrada. Si cae la carta de la build (por ejemplo, la del arma), la
     consume el álbum, y el bono del álbum es mucho menor que el de la carta encajada.
   - *Cómo:* no registrar las cartas que pide la build mientras su pieza no la tenga encajada. Va junto con la Fase 2.2.
   - *Comprobar:* prueba, y el registro dice «la guardo para encajarla en …».
4. ✓ v1.185 (v1.200: con todas las fases cumplidas, los que sobran van a los de la última fase, y en la última clase los de
   habilidad sobrantes a las útiles) · **Puntos de atributo sin usar.**
   - *Evidencia:* KnightSkuner tiene 1 libre y Redingo «guardo 4 puntos… ya llegaste a lo que pide la fase».
   - *Cómo:* al llegar a lo que pide la fase, seguir con lo que pide la fase siguiente, en el mismo orden. Solo guardar si el siguiente
     punto cuesta más de lo que tiene.
   - *Comprobar:* prueba con la fase cumplida.
5. ✓ v1.185 · **Peso de lo que no se vende.** (Se dice qué pesa y se vende el equipo de su clase que sobra; ver 5.1.)
   - *Evidencia:* Stravline va al 65 % de peso con solo el 1 % vendible, y SarenixX al 62 % con 0 %. Con peso alto se caza peor y
     llegan los viajes inútiles a la tienda.
   - *Cómo:* decir en el diagnóstico qué pesa (minerales, monedas, cartas, equipo con runas). Después usar el almacén de la Kafra
     (Fase 5.1) o vender el sobrante.
   - *Comprobar:* «Peso · nombre: lo que más pesa …».
6. ✓ v1.185 · **La línea «Forja:» queda vieja.**
   - *Evidencia:* decía «espera a tener el HP sobre el 70 %» con el HP ya en 74 % y 85 %.
   - *Cómo:* guardar la hora del estado y rehacerlo al mostrarlo si es viejo.
7. ✓ v1.185 · **«Pase verificación: filtros incorrectos» justo después de guardar la config.**
   - *Cómo:* verificar solo con la config ya confirmada por el servidor.
8. ✓ v1.185 · **Invitación de más:** «essa pessoa já está num grupo» cuando el acompañante ya entra con la contraseña.
   - *Cómo:* no invitar al que está entrando con la contraseña.
9. ✓ v1.185 · **Codex: Acierto y Esquiva con números reales.**
   - *Cómo:* si ya acierta casi siempre, el Acierto no vale nada; usar el HIT/FLEE contra los monstruos del mapa para pesarlos.
     Stravline tiene Acierto Nv 7.
10. ✗ **Codex: el «Resgatar» de EXP o Zeny de algunas entradas.** (El cliente no tiene esa acción para el Codex.)
    - *Cómo:* buscar en la copia del cliente si ya existe la acción. Si existe, reclamarla sola.
11. ✓ v1.185, v1.188, v1.190 · **Bonos del álbum, del Codex y de las runas en los cálculos de daño y defensa** (era la tarea pendiente #45). Los fijos ya venían en los números del servidor; las runas cuentan al probar piezas; desde la v1.188 también las cartas y el equipo (sus % contra raza, tamaño, elemento y clase, las reducciones y la EXP por raza, del motor del juego). Desde la v1.190 también los % del álbum (raza, tamaño, elemento, crítico, distancia y reducciones).
    - *Por qué:* hoy el motor no los cuenta, así que elige mapas y equipo con números más bajos que los reales.
12. ✓ v1.210 · **Una cuenta que nunca entra al grupo.**
    - *Evidencia:* Stravline caza en el mapa del grupo con todos sus abates propios (ninguno compartido); el grupo queda en 3 con
      +40 % en vez de 4 con +50 %. El líder no leía lo que el juego contesta a cada invitación.
    - *Cómo:* el líder lee la respuesta y la dice en palabras; el invitado enciende sus invitaciones si el juego las tiene apagadas
      («Não receber») y contesta la invitación que quedó colgada; un viaje que no llegó ya no la deja «viajando» para el líder; cada
      nombre cuenta una vez.
    - *Comprobar:* en el diagnóstico, «Grupo · falta Stravline: …» con lo último que se sabe, y en los eventos, «Grupo: el juego
      contesta a la invitación: …».
13. ✓ v1.211 · **Lo que el juego deja esperando a que alguien lo recoja.**
    - *Evidencia:* lo de los cupones, el kit, los minerales de la Kafra y lo que no cupo quedaban en el correo; la Presença del día, los
      premios liberados del pase (con el piloto apagado) y las misiones y baúles de los eventos, sin «Resgatar».
    - *Cómo:* cada personaje los recoge solo, con la conexión estable y escalonado (correo con «Recoger todos» y sin el 70 % de peso).
    - *Comprobar:* en el diagnóstico, «Recogidas · <personaje>: …».
14. ✓ v1.211 · **Revisión a fondo** (v1.204–v1.210, la sesión, la economía y Android): menús cancelados como el cliente, el refino y las
    visitas que no quedan colgadas, el armazém que no vuelve por lo que no entra, la Culinária que guarda solo lo que cocinaría, el
    servicio que se reinicia bien y el actualizador que no baja para siempre el APK que no sirve. Detalle en `ESPECIFICACION.md`, sección v1.211.
15. ✓ v1.212 · **Segunda revisión** (autopiloto, grupo, misiones y praças): el plan de equipo que no se traba en una pieza ya intentada,
    el mapa de «Cazar aquí» que se suelta al morir seguido (con sus ignorados), la principal en el grupo de otro de tus personajes sin ir
    y venir con el piloto, la Jornada rechazada y la entrada directa que esperan más, y las invitaciones por el nombre entero. Detalle
    en `ESPECIFICACION.md`, sección v1.212.
16. ✓ v1.213 · **Misiones que piden comprar algo en un NPC.**
    - *Evidencia:* Angel: «muchas misiones piden comprar un item con algún NPC, o entregarlo… y eso da error y para la misión». El
      piloto solo sabía cazar: lo que vende un NPC salía como «hazlo dentro del juego» y la misión quedaba parada; un botín raro que
      el NPC vende barato se cazaba horas. Entregar ya era solo (el servidor cuenta la mochila; no hay NPC).
    - *Cómo:* las tiendas de la wiki del juego (lo que vende cada NPC y su precio); el piloto compra lo que se entrega cuando no
      conviene cazarlo, con el zeny sobre el 10 % que se guarda, todo lo de una tienda en un viaje, y lo deja 30 min tras dos salidas
      sin nada. Espera (y dice por qué) si falta zeny o nivel.
    - *Comprobar:* en los eventos, «Misión «…»: voy a <tienda> a comprar …» y después la misión entregada. Detalle en
      `ESPECIFICACION.md`, sección v1.213.
17. ✓ v1.214 · **Todas las misiones del juego, tipo por tipo.**
    - *Evidencia:* Angel: «revises todas las misiones diferentes para que no se escape o tenga error ninguna».
      - El tablero: atacaba a todo el mapa (sin `mobId`); «cazar y entregar» perdía la caza; los contratos listos que aceptó «Upar com
        o Quadro» no se recibían y ocupaban la vaga.
      - Las vagas se contaban en total: tres contratos dejaban sin vaga al Eden y a las pruebas.
      - Los rechazos del servidor (nivel, recarga, vagas) avisaban «falta algo dentro del juego».
      - La Historia salía de la cola al terminar un capítulo.
      - El Álbum de Memorias no se leía.
    - *Cómo:* el contrato completo (monstruo, título, caza y entrega, EXP); vagas por tipo; el rechazo se espera con su porqué; la Historia
      espera el capítulo siguiente y lo hace; las páginas del Álbum son misiones sin vaga. Solos: la Jornada, los contratos y las
      páginas listos se reciben, y las páginas que caen se aceptan.
    - *Comprobar:* en los eventos, «Tablero: recibo el contrato «…»» y «Álbum de Memorias: acepto la página «…»». En la cola, la
      Historia con «el capítulo N abre en el nivel X». Detalle en `ESPECIFICACION.md`, sección v1.214.
18. ✓ v1.215 · **Las misiones sin esperar al jugador.**
    - *Evidencia:* Angel: «quiero que pueda hacer todo tipo de misiones automáticamente, que detecte que item debe comprar y a quien
      entregarlo… que no haya problema con ninguna misión». Y «La 1»: que el piloto elija en las escenas. Lo que paraba:
      - la elección de la escena;
      - la Historia y el Prólogo en el estilo «Só itens»;
      - lo que no se vende ni cae, aunque estuviera guardado en el armazém;
      - las pruebas de clase del Mestre, que avisaban «habla con un NPC».
    - *Cómo:*
      - el piloto elige la primera opción de la escena;
      - pasa las misiones a «Aventura completa»;
      - saca del armazém lo que tienes guardado antes de comprarlo;
      - deja las pruebas de clase al cambio de clase de la app.
      - La quest de la Culinária (Charles Orleans) queda a mano: sus NPC no vienen en nada que la app pueda leer.
    - *Comprobar:* en los eventos, «Historia: «…» → elijo «…»», «Misiones: … las paso a «Aventura completa»» y «Misión «…»: voy al
      armazém de la Kafra a sacar …». Detalle en `ESPECIFICACION.md`, sección v1.215.
19. ✓ v1.216 · **Los cursos del Eden del grupo compran lo que piden.**
    - *Evidencia:* captura de Angel: «Mazmorra de Hielo (de SarenixX)»: no encuentro un mapa con «Entregar 1 Salsa Dulce (compre en la
      tienda Ingredientes, en Comodo)» que abra para todo el grupo; el panel mostraba «grupo:0:eden-eq-4-gelo». Los objetivos de
      entregar del Eden no traen el id del objeto: ni la principal lo compraba, y lo juntado no quedaba reservado.
    - *Cómo:* el objeto sale del texto del objetivo; el curso de cada acompañante cuenta en su mochila y lo compra él (el mandado de
      tienda de siempre, con su zeny); el panel muestra el nombre con su dueño.
    - *Comprobar:* en los eventos, «[SarenixX] Misión «Mazmorra de Hielo (de SarenixX)»: voy a Ingredientes (Comodo) a comprar 1 ×
      Salsa Dulce». Detalle en `ESPECIFICACION.md`, sección v1.216.
20. ✓ v1.217 · **El motor de la app, revisado contra el del juego.**
    - *Evidencia:* pedido de Angel («que esté haciendo todos los cálculos bien»); 25 personajes armados igual en la app y en la
      calculadora del motor (contenido 271). Había clases con el golpe básico multiplicado (Templario 65: 587 en vez de 176), la
      esquiva de los monstruos sin su factor (Dríade: 66 % en vez de 92 %), Terror Ácido, Demostración y Gran Cruz mal contados.
    - *Cómo:* datos de los monstruos del motor, fórmulas del motor y su wiki, el ritmo del bot del juego y las oleadas de las de
      suelo; lo medido con el cálculo viejo se olvida una vez.
    - *Comprobar:* los mapas y habilidades que elige y el riesgo de cada mapa contra lo que pasa cazando. Detalle en
      `ESPECIFICACION.md`, sección v1.217.
21. ✓ v1.218 · **El refinador «Refino» y lo que piden las notas de parche del servidor.**
    - *Evidencia:* Angel: «mis personajes no encuentran el NPC para refinar». Desde el juego 1.1.7 (07-dic) el servidor llama a los NPC
      de servicio por lo que hacen: el refinador es «Refino» (antes Hollgrehenn) y el purificador «Purificar Minério» (antes Dietrich).
      La app buscaba los nombres de antes. Las 25 notas del servidor (21-nov al 11-dic) traían además:
      - las cartas fuera de la venta al NPC;
      - el equipo que se rompe.
      (El HIT y la FLEE ×1,35 por nivel ya los puso la v1.217.)
    - *Cómo:*
      - el NPC por su nombre de ahora o el de antes, el más cercano;
      - el precio de venta al NPC sale de la wiki (cartas a 0, equipo de monstruo a 15);
      - la pieza rota no se pide poner, se avisa y se elige la siguiente sana;
      - la copia del juego trae las notas del servidor.
    - *Comprobar:* en los eventos vuelve «Refino: +N → +M logrado». Ninguna carta sale en lo vendido. Si algo se rompe, «… está
      rota …». Detalle en `ESPECIFICACION.md`, sección v1.218.
22. ✓ v1.219 · **Las 33 builds oficiales y las armas del Éden del motor 271.**
    - *Evidencia:* Angel: «4» (poner al día las builds oficiales, la Torre, las Pociones Compactas y la Despensa). La wiki de
      diciembre trae 33 builds (la app tenía 27) y quitó la que usaba el Arruaceiro. La herramienta de las builds borraba el bono del
      equipo del Éden. La app elegía equipo con el MATK fijo de los cajados del Éden, que desde el juego 1.0.8 dan +15 %.
    - *Cómo:*
      - la herramienta solo toca lo que la wiki lista;
      - las 33 builds, y el Arruaceiro, el Super Aprendiz mago y el Ninja de arremesso con su oficial nueva;
      - el equipo del Éden del motor 271, con sus efectos y la Lança do Éden I.
    - *Comprobar:* el Arruaceiro arma lo de «Ataque Duplo». Entre bastones, la app elige por la INT, la DEX y el ATK, no por un MATK
      fijo que el juego ya no da. Detalle en `ESPECIFICACION.md`, sección v1.219.
23. ✓ v1.220 · **Las Pociones Compactas cuando el peso aprieta.**
    - *Evidencia:* guía «Poções» (2-dic): curan lo mismo, pesan de 4 a 5 veces menos y cuestan de 6 a 10 veces más por HP. La app nunca
      las compraba y, con la mochila llena de lo que guarda, volvía a la tienda enseguida.
    - *Cómo:*
      - solo si con las normales que caben volvería a la tienda en menos de 20 min de caza;
      - completa hasta 30 min con la mezcla más barata;
      - en Compactas, como mucho la mitad de lo de las pociones y sin tocar la reserva del equipo y del refino;
      - la Compacta entra en la lista del bot después de su normal y sale cuando se acaba.
    - *Comprobar:* en el registro, «completo con N × Poción … Compacta» solo con la mochila muy llena. El personaje deja de ir y volver
      de la tienda cada pocos minutos. Detalle en `ESPECIFICACION.md`, sección v1.220.
24. ✓ v1.221 · **La Despensa del homúnculo.**
    - *Evidencia:* página del Bot y ventana del homúnculo (9-dic): una reserva sin peso de 1.000 comidas, de donde la alimentación
      automática come primero. La app cargaba toda la comida del homúnculo en la mochila.
    - *Cómo:*
      - solo la línea del Alquimista, y solo si el juego la anuncia;
      - cada 30 min cazando: saca lo que piden las misiones y guarda la comida del homúnculo que sobra (deja 10 y lo de las
        misiones);
      - un pedido a la vez, y al terminar la cierra; avisa si la comida alcanza para menos de 2 h.
    - *Comprobar:* en el registro del Alquimista, «Despensa del homúnculo: guardé N …» y el panel «Homúnculo: intimidad …». La mochila
      pesa menos. Detalle en `ESPECIFICACION.md`, sección v1.221.
25. ✓ v1.222 · **La subida gratis de la Torre sem Fim.** (v1.249: por día, punto 36.)
    - *Evidencia:* página de la Torre (11-dic): 1 entrada gratis por semana y por personaje, en grupo de 4 de líneas distintas, con
      premios la primera vez en cada hito y el Baú do Topo cada semana. La app no la conocía.
    - *Cómo:*
      - el líder del grupo (de la app) revisa cada hora: los 4 en la app y libres, nivel 50, 4 líneas y fuera de 01:00–09:00;
      - pregunta al juego de lejos y van los 4 a Alberta; inicia con nivel 0 desde el piso 1, y cada uno acepta solo si es gratis;
      - adentro caza el bot (sin vetadas) y nadie vuelve al punto de guardado; al salir reclama los premios y vuelve a cazar;
      - nunca paga: ni tickets, ni niveles de amenaza, ni saltos de piso. Interruptor «Subir la Torre sin Fin (gratis)».
    - *Comprobar:* el lunes (o cuando estén los 4), «Torre sem Fim: los 4 tienen la entrada gratis…», «Torre: piso N…» y «Torre:
      reclamé los premios…». Si no sube, «Torre sem Fim: no subo ahora: …» dice por qué. Detalle en `ESPECIFICACION.md`, sección
      v1.222.
26. ✓ v1.223 · **Las runas con el motor, la chance de las cartas y «Farmear el equipo».**
    - *Evidencia:* el estudio `FARMEO_DE_EQUIPO.md`:
      - la app contaba el doble la chance de las cartas (sección 6);
      - valoraba las runas con pesos fijos que ponían la Defesa primero, y las de SP no contaban (sección 9.7);
      - no usaba «Farmar por conta própria» (sección 5.2).
    - *Cómo:*
      - la carta de un monstruo común, al 0,5 por cada 10.000, como el Álbum;
      - las runas de SP y lo que el servidor no muestra (Recuperação, Custo de SP, Conjuração), en el motor;
      - lo que vale cada runa para cada uno, medido con el motor en su mapa. La defensa vale entera para quien recibe los golpes;
      - cada pieza que cae se anota con sus runas, y lo medido sale en Diagnóstico;
      - el interruptor «Farmear el equipo», apagado de fábrica y fuera de «Todo automático»:
        - salidas con tope por día a donde caen las piezas de la build que faltan;
        - «En grupo» (solo los monstruos de las piezas) o «Cada uno solo» («Farmar por conta própria» y «Quem pega, fica»);
        - el líder no se separa, y el Sacerdote siempre va con alguien.
    - *Comprobar:*
      - en Diagnóstico, el panel «RUNAS» con lo que vale cada runa y lo que cae;
      - encendido el farmeo, «Equipo: salgo a …» y, en «Cada uno solo», «[X] Equipo: farmea su zona…»;
      - al acabar el tope, «Equipo: termina la salida…», y todos vuelven a seguir al líder.

      Detalle en `ESPECIFICACION.md`, sección v1.223.
27. ✓ v1.224 · **La lista completa de cada uno.**
    - *Evidencia:* la lista de «Farmear el equipo» tomaba solo lo que la guía de la build marcaba «cae», y casi nunca salía nada: la guía
      compra la alternativa de la plaza. Y, cuando algo caía, la guía no cambiaba una pieza de la build puesta por otra de la build:
      quedaba en la mochila. Un recorrido de las 52 builds del 12 al 99 lo mostró, con compras de más (el Manteau, los Cinturones [1]).
    - *Cómo:*
      - la lista: las piezas de la build que solo caen y la guía se pondría (con las cartas que ya tiene, de la fase siguiente si ya se
        pueden poner, la principal del arma del que apoya), cada una con por qué;
      - la guía compara las piezas de la build entre sí (lo que rinden y el orden de la lista) y se pone lo que cayó;
      - las compras siguen el orden de la build, y no se compra lo que solo gana por el orden ni lo que espera su carta;
      - los accesorios: el mismo resultado en cualquiera de los dos lugares, una carta para un solo lugar (también en el mismo viaje), la
        ranura libre para lo que más rinde;
      - las cartas también en una alternativa que la guía deja puesta; una carta de la build nunca resta en la cuenta.
    - *Comprobar:*
      - al empezar una salida, «Equipo: por qué esas piezas — …» con lo que farmea cada uno;
      - lo que cae, puesto en la vuelta siguiente, y su carta encajada;
      - sin salida, el porqué («ningún mapa donde caen deja al grupo a salvo» o «nadie tiene piezas de la build por farmear»).

      Detalle en `ESPECIFICACION.md`, sección v1.224.
28. ✓ v1.225 · **Las piezas y las cartas con el motor.**
    - *Evidencia:* el valor de una pieza contaba un punto de cualquier atributo como uno de DEF, para todos. El Cazador de DEX se quedaba
      con dos Rosarios en lugar del Cinturón [1] con la Carta Zerom, y el Sacerdote de apoyo, con el Rosario en lugar del Cinturón [1]
      con la Espora (v1.224, «Lo que hay que saber»).
    - *Cómo:*
      - lo que vale un punto de cada atributo, medido con el motor como las runas (el promedio con 5, 10, 20 y 30 puntos de más); la
        VIT y la AGI, al menos lo que protegen; el que solo apoya, estimado;
      - un punto de DEF vale entero para quien recibe los golpes y la cuarta parte para los demás: la DEF, el refino, los encajes y la
        preferencia de la build, también;
      - lo usan la guía de la build, el encaje, la lista de farmeo y lo que se vende (que sobra solo si sobra también con la cuenta de
        siempre);
      - la guía compra una pieza que la build pone después si recibe ahora una carta que ya tiene y rinde más de verdad;
      - un accesorio de la mochila va a la ranura vacía aunque otro puesto sea de las dos listas (el Broche [1] del Ninja).
    - *Resultado:* el Cazador y el Sacerdote compran el Cinturón [1] y encajan su carta. El Asesino se sigue quedando con la Armadura de
      Goibne (VIT +2 y DEF 7 frente a AGI +1 y DEF 6 del Traje de Ladrón [1]), y la PecoPeco espera.
    - *Comprobar:* en Diagnóstico, el panel «RUNAS Y ATRIBUTOS» con «[X], un punto de: …»; en el informe del equipo, «Lo que vale un
      punto de cada atributo…»; el Cazador con el Cinturón [1] y la Zerom encajada.

      Detalle en `ESPECIFICACION.md`, sección v1.225.
29. ✓ v1.226 · **La vista previa y el informe de cada salida.**
    - *Evidencia:* «Farmear el equipo» se encendía a ciegas: no se sabía a dónde iría, qué buscaría cada uno ni cuánta EXP costaría. Al
      terminar, el registro solo decía «termina la salida».
    - *Cómo:*
      - apagado, debajo del interruptor, lo que haría con las opciones elegidas: el mapa, qué busca cada uno y cada cuánto le cae, las
        piezas por hora y por día con el tope, y la EXP del grupo mientras dura frente a la de ahora. Las opciones se ven también apagado;
      - al terminar cada salida (o al cambiar de mapa), lo que dejó: lo que cayó y a quién, si se la puso, las cartas encajadas, la EXP
        del grupo frente a la de antes de salir y el zeny.
    - *Comprobar:* en Bot, debajo de «Farmear el equipo» apagado, «Si lo enciendes, saldría a …»; al terminar una salida, «Equipo: informe
      de la salida a …» en el registro y «Última salida: …» debajo del interruptor.

      Detalle en `ESPECIFICACION.md`, sección v1.226.
30. ✓ v1.227 · **Por qué no salen a farmear, pieza por pieza.**
    - *Evidencia:* Angel encendió «Cada uno solo» y todos seguían en el mismo mapa. El resumen decía «Por farmear: SarenixX: Anillo
      Espiritual · Stravline: Guantes. Pero ningún mapa…», sin decir cuánto faltaba. El Anillo Espiritual solo cae de MVP (el bot no
      los ataca), y la opción hacía pensar en mapas distintos.
    - *Cómo:*
      - lo que solo sueltan los MVP no se farmea, y la guía ya no dice «cae en…»;
      - sin salida, cada pieza dice lo más que caería, dónde y cómo;
      - la opción pasa a llamarse «Cada uno en su zona»: es el mapa del líder, como en el juego.
    - *Comprobar:* en Bot, debajo de «Farmear el equipo», «Por farmear: Stravline: Guantes (lo más, una cada … h: Pirámides de Morocc
      (F3), en grupo)…»; la opción, «Cada uno en su zona»; el Anillo Espiritual ya no sale.
    - *Pendiente de Angel:* si quiere que los que farmean vayan a otro mapa. Siguen en el grupo, pero allá no dividen la EXP ni
      cuentan para el bono.

      Detalle en `ESPECIFICACION.md`, sección v1.227.
31. **«Farmar por conta própria», revisado el 14-dic** (sin versión: estudio). Está en `NOVEDADES_WIKI.md`, sección 14. Desde la v1.371 (26-dic), con lo que contestó el asistente
    del juego sobre el botín y las bajas: ahí, «Lo que contestó el asistente del juego».
    - *Lo que salió:*
      - para subir de nivel no conviene, porque con el grupo de Angel pierde de 5 a 44 % de EXP donde suben;
      - para piezas, cartas y misiones de matar puede servir, en mapas fáciles donde cada uno aguanta solo;
      - la Asa del líder se lleva a los que farmean, según las reglas escritas.
    - *Los arreglos* (Angel pidió los tres primeros: «Haz los tres arreglos»):
      1. ✓ v1.228: la EXP de «Cada uno en su zona» como la reparte el juego (un fondo, la misma parte para cada uno con el bono de
         todos); antes quedaba de 11 a 24 % abajo;
      2. ✓ v1.228: la app lee la Asa automática del líder (y si la cuenta tiene VIP) y avisa; no la cambia;
      3. ✓ v1.228: en su zona cada uno caza solo los monstruos de sus piezas (nunca jefes): los Guantes, una cada 11,7 h en vez de
         25,1 h;
      4. no pedido: que apague «Copiar caçada do líder» al que farmea. La v1.228 solo avisa si la tiene encendida (con ella, el filtro
         del arreglo 3 no serviría).
    - *Comprobar:* con «Cada uno en su zona», la vista previa y «Ahora» dicen «Redingo (solo Momia)»; el registro, «[Redingo] Equipo:
      en su zona caza solo Momia…»; con la Asa automática de la principal encendida, «Ojo: el Bot de … tiene encendida la Asa de
      Mosca automática…».

      Detalle en `ESPECIFICACION.md`, sección v1.228.
32. ✓ v1.243 · **La velocidad de ataque y la Guarida, lo que dejó la v1.240.**
    - *Lo que pasaba:*
      - montado sin la Maestría de Caballería, Mandoble Acelerado daba un 30 % más de velocidad (en el juego, un 20 %);
      - si el servidor ya lo traía puesto, la app lo contaba dos veces;
      - en la Guarida con gente, la app suponía que cada uno de los demás se lleva lo mismo que tú.
    - *Cómo:*
      - la velocidad de ataque sale de una sola suma, como en el juego: la montura con la Maestría de Caballería, Mandoble Acelerado,
        la Ráfaga de Adrenalina, la del grupo y la de las piezas;
      - lo que te toca en la Guarida se aprende de lo que matas ahí: cuánto se lleva cada uno de los demás del canal.
    - *Comprobar:*
      - un Caballero montado con Mandoble Acelerado y sin la Maestría de Caballería: la nota «ataque 20% más rápido (buff)»;
      - en la Guarida con gente: el registro «Guarida: … cada uno se llevó ~N% de lo que tú.».

      Detalle en `ESPECIFICACION.md`, sección v1.243.
33. ✓ v1.244 · **El sacerdote que no alcanza al grupo.** Angel: «Ya me sacan 20 niveles o más al sacerdote… Piensa en una
    solución.»
    - *Lo que pasaba:*
      - con sus atributos de apoyo (INT 35, VIT 12) Darilk casi no mata: medido con el motor, 14 mil EXP/h a nivel 20, sola y en la
        praça;
      - los demás entraban a la Praça de EXP con menos de 10 de diferencia y adentro subían varios niveles de una.
    - *Cómo:*
      - cazando sola (fuera del reparto, con el mapa del líder cerrado o en su praça) usa el espacio 2 de las «Builds de puntos» del
        juego, con FUE y DES: 58 mil EXP/h a nivel 20 y 153 mil a nivel 25. Con el grupo, el espacio 1 con sus puntos de apoyo;
      - adentro de la Praça de EXP, quien queda 10 o más arriba del de menor nivel sale y vuelve con el grupo;
      - vuelve al grupo a 14 niveles (antes 12); los puntos se reparten también adentro de la praça.
    - *Comprobar:*
      - en el registro de Darilk: «Builds de puntos: paso al espacio 2 (cazo sola para alcanzar al grupo…)» y «ya estoy en el espacio
        2»; en el juego, el espacio 2 con FUE y DES y el 1 con INT 35;
      - su EXP por hora cazando sola, de 4 a 5 veces la de antes;
      - en la praça con el grupo, los de arriba salen al quedar 10 por encima de ella.

      Detalle en `ESPECIFICACION.md`, sección v1.244.
34. ✓ v1.247 · **Las zonas de riesgo, con las pociones del juego.** Angel: «… hay zonas que dicen que morirán y mis personajes aguantan
    sin problema si entran».
    - *Lo que pasaba:* el riesgo sumaba todo lo que te quitan en la peor pelea y lo comparaba con tu vida, sin las pociones, lo que
      recuperas ni lo que te curan: una pelea larga contra uno que pega poco salía «te puede matar».
    - *Cómo:* cada pelea como la juega el ayudante del juego (un trago cada 0,8 s bajo el 50 %), solo y en grupo con la poción del
      tanque; «te puede matar» solo si la poción no alcanza o un golpe se lleva lo que queda; donde ya cazaste una hora sin morir, como
      mucho «arriesgado».
    - *Comprobar:* en la lista de mapas, las notas «Te puede matar: …», «Arriesgado: …» y «Lo medido: …». Detalle en
      `ESPECIFICACION.md`, sección v1.247.
35. ✓ v1.248 · **Los mini jefes: que también busquen su equipo.** Angel: «necesito volver al plan de los mini jefes para que también
    busquen su equipo».
    - *Lo que pasaba:* «Farmear el equipo» solo salía hasta «con pociones», y donde hay un mini jefe el tanque toma más de 400 pociones
      por hora: esas piezas no se buscaban nunca. Además la app trataba a los mini jefes como monstruos comunes (el juego les da la clase
      «Boss») y la Poción Blanca costaba 1.200 z en vez de 200.
    - *Cómo:* contra un mini jefe la salida puede ser «arriesgada» solo por las pociones, si cada pelea se aguanta, el que más toma las
      repone a tiempo (hasta ~1.440 por hora, o lo que le deje cargar su peso) y las paga, y nadie murió ahí hace poco; la primera muerte
      termina la salida. Los mini jefes, con su clase «Boss»; los precios de las tiendas, los de la wiki; el informe dice por qué no sirve
      cada mapa.
    - *Comprobar:* en «Farmear el equipo», «arriesgado solo por las pociones: … toma ~… por hora (≈ … z)» y, sin salida, la razón de
      cada mapa. Detalle en `ESPECIFICACION.md`, sección v1.248.
36. ✓ v1.249 · **La Torre sem Fim por día y el motor 274.** Angel: «Continua buscando y corrigiendo errores o mejorando».
    - *Lo que pasaba:* desde la 1.1.16 la entrada gratis de la Torre es por día y la subida dura 1 h; la app subía una vez por semana
      (perdía 6 de cada 7), aceptaba sin decir con cuál entraba y no empezaba de 01:00 a 09:00. Faltaban el motor 274 y los drops
      reducidos de la 1.1.17.
    - *Cómo:* una subida por día (o por semana si el juego vuelve a eso), aceptando con `pagaCom: "gratis"` solo si la gratis está
      disponible y sin costo; no empieza de 07:00 a 09:00; la que pasa la medianoche cuenta para el día en que empezó. Los datos, del
      contenido 274.
    - *Comprobar:* cada día, «Torre sem Fim: los 4 tienen la entrada gratis de hoy…». Detalle en `ESPECIFICACION.md`, sección v1.249.
37. ✓ v1.255 · **El tanque no se queda solo en la tienda** (lo que quedaba de la v1.248). Angel: «Continua buscando y corrigiendo errores o
    mejorando».
    - *Lo que pasaba:* en la salida «arriesgada» por las pociones el tanque iba solo a la tienda (cada ~10 min, unos 2,5 min) y los demás
      seguían cazando sin él en el mapa del mini jefe; la primera muerte terminaba la salida. Y el que no buscaba piezas podía irse a su
      Plaza de EXP en plena salida.
    - *Cómo:* si cualquiera del grupo del líder necesita la tienda, va todo el grupo del líder a la misma y vuelve junto: cada uno, al
      terminar de comprar, espera junto al NPC a los que siguen comprando (como mucho 90 s). Mientras dura la salida, nadie del grupo del
      líder va a su Plaza de EXP. Los que farmean solos en su zona van por su cuenta, como antes.
    - *Comprobar:* «Equipo: … en la salida arriesgada va todo el grupo a la tienda y vuelve junto…», «Grupo: … va también a la tienda
      (vuelven juntos).» y «Tienda: espero a … para volver juntos a cazar.». Detalle en `ESPECIFICACION.md`, sección v1.255.
38. ✓ v1.264 · **Las misiones de los acompañantes, con todo el grupo.** Angel: «Necesito que te asegures que al hacer las misiones etc
    también se hagan las misiones de los compañeros, que se ayuden entre si para que no las hagan solos».
    - *Lo que pasaba:* el piloto de misiones solo llevaba lo de la principal. La Historia de los acompañantes no avanzaba nunca y sus
      misiones había que hacerlas a mano; solo sus cursos del Eden y sus pruebas de clase se cazaban con el grupo.
    - *Cómo:* cada acompañante tiene su piloto, que hace lo mismo que la principal: su Historia y, de lo que elegiste para ella, lo que
      él también tiene. Acepta, entrega, abre sus escenas, elige el arma y compra él. Lo que hay que cazar entra a la cola de la principal
      detrás de lo mismo de ella, y el grupo lo caza junto (lo que matan cuenta para todos). La Historia, por turnos: un paso cada uno.
      Lo que ya aceptó sigue hasta entregarlo. Además, el motor del contenido 276 (la 1.1.18: los MVP con 1 millón de vida como mínimo).
    - *Comprobar:* en los eventos, «[Ana] Piloto de misiones: sigo mi Historia con el grupo, como la principal.» y «Piloto: el grupo caza
      «Historia: … (de Ana)» cuando le toque.»; en Misiones de Ana, «En su piloto de misiones». Detalle en `ESPECIFICACION.md`, sección
      v1.264.
39. ✓ v1.271 · **Los agresivos que el bot ignora ya no se juntan hasta matarte.** Angel: «Entiendo que ignore mounstros y se centre en el
    indicado o en lo que depende de misión o drop, Pero a veces por ignorar a muchos otros se juntan y termina muriendo el personaje».
    - *Lo que pasaba:* para cazar a uno solo (misión, Pase, carta, equipo, un objeto) el bot ignoraba a todas las demás especies. Un
      agresivo ignorado ataca igual y nadie lo mata: se juntaban y pegaban todo el rato. La app lo contaba como uno que a veces se suma.
    - *Cómo:* de la lista salen los agresivos que hacen daño y se vencen (tú, o el grupo junto): el bot también los mata. Los que no hacen
      daño siguen ignorados. Los que no se vencen también, pero cuentan en el riesgo del mapa (hasta 3 encima todo el rato), y el Pase,
      las cartas y el equipo eligen otro mapa si lo hay. Donde se murió ignorando agresivos, 6 h se defiende también de los que pegan poco.
      Al ignorar tú un agresivo en BOT, avisa.
    - *Comprobar:* en Actividad, «Ignorados en …: el bot también mata a …»; en Mapas, la nota «Agresivos: el bot ignora a …». Detalle en
      `ESPECIFICACION.md`, sección v1.271.
40. ✓ v1.275 · **Las misiones que el piloto toma solo.** Angel: «En las misiones automáticas, solo hace la historia, faltan las de la
    jornada, tablero entre otras...».
    - *Lo que pasaba:* el piloto solo hacía lo que le ponías y la Historia con «Hacer la Historia». Del Tablón solo recibía los contratos
      listos, nunca aceptaba uno. La Jornada no se acepta ni se recibe (el juego la paga sola), pero la app la «recibía» igual, el
      servidor lo rechazaba y lo volvía a pedir cada vez más espaciado.
    - *Cómo:* cada 15 s el piloto toma solo lo que puede hacer: el paso del Prólogo o de la Historia, los contratos del Tablón en sus
      cupos (primero los que se entregan ya y los del mapa donde caza) y una misión de habilidad a la vez. «Puede hacer»: sus mapas abren
      para su nivel y lo que se entrega lo tiene, lo vende una tienda o cae. Lo que eliges tú manda: no toma lo que abandonaste ni lo que
      le quitas, ni la Historia con tus misiones en «Só itens»; un contrato entregado no lo repite solo hasta la renovación de las 04:00,
      como «Subir con el Tablón». Interruptor «Hacer las misiones solas» en Lo que hace solo; los acompañantes
      por su cuenta toman lo suyo. La Jornada avanza sola cazando; con «Hacer», el piloto la caza en su mapa sin aceptarla. El Quadro
      se llama como en el juego: «Tablón».
    - *Comprobar:* en Actividad, «Misiones solas: el contrato «Cazar …» va al piloto de misiones.» y después «Aceptando «Cazar …»»; ya no
      «Jornada de Midgard: recibo …». Detalle en `ESPECIFICACION.md`, sección v1.275.
41. ✓ v1.276 · **Todas las misiones que puede hacer, solas.** Angel: «Sigue sin hacerlas, debo seleccionar una por una...».
    - *Lo que pasaba:* la Jornada, los contratos ya entregados, las demás misiones de habilidad y las páginas del Álbum seguían con
      «Hacer», de a una; «Para empezar» las mostraba todas.
    - *Cómo:* el piloto tiene dos niveles. Primero lo de antes más todas las misiones de habilidad y las páginas del Álbum. Después, de
      relleno, la Jornada (un mapa a la vez: el que hace, el de donde caza o el de más nivel sin riesgo, sin los MVP) y, sin Jornada, los
      contratos de cazar que el juego deja aceptar de nuevo. Lo de relleno cede al pase, a las cartas y al farmeo del equipo, y deja 6 h
      un mapa donde se muere 2 veces en una hora o no avanza en 30 min. «Para empezar» muestra solo lo que necesita algo tuyo, y la
      Jornada queda en una línea debajo del piloto.
    - *Comprobar:* en Actividad, «Misiones solas: la Jornada en … (N misiones) va al piloto de misiones…»; en la ficha, «La Jornada de
      Midgard: faltan …». Detalle en `ESPECIFICACION.md`, sección v1.276.
42. ✓ v1.277 · **Las cartas, aparte de las misiones.** Angel: «Las cartas deben ser aparte, no en misiones».
    - *Lo que pasaba:* las cartas del álbum iban antes que el pase, y lo de relleno del piloto (la Jornada, los contratos que se repiten)
      les cedía el mapa. Como casi siempre falta alguna carta, ni el pase ni la Jornada tenían turno.
    - *Cómo:* el orden es el primer nivel del piloto, el farmeo del equipo, el pase, lo de relleno y, al final, las cartas: solo cuando ni
      el pase ni el piloto de misiones tienen nada que cazar. Si cazaban una carta cuando le toca a lo de relleno, la dejan y el piloto se
      queda con el mapa. Al entrar, las cartas esperan hasta 2 min el estado del pase. «Ahora» ya no dice «POR UNA MISIÓN» con el pase
      cazando. Los acompañantes por su cuenta, igual con lo suyo.
    - *Comprobar:* en Actividad, «Cartas: dejo … por ahora: las misiones van antes…» o «Cartas: espero: …»; la tarjeta del piloto ya no
      dice «primero las cartas del álbum». Detalle en `ESPECIFICACION.md`, sección v1.277.
43. ✓ v1.279 · **El Peco Peco: subirse solo cuando conviene.** Angel: «He visto que algunos traen una montura, ¿puedes investigar si se
    puede implementar el conseguirla y usarla?».
    - *Lo que dice el juego:* la única montura es el Peco Peco (Caballero, Cruzado, Lord Caballero, Paladín). No se alquila: viene con
      Montar Peco Peco (pide Aguante 1) y se sube gratis con el botón «Montar» de la mochila (`CZ_RAGIDLE_MONTAR_PECO`, 4003). Montado:
      +1.000 de peso, camina más rápido, con lanza pega más, Blandir Lanza sale; pero el golpe tarda un 50 % más, menos un 10 % por nivel
      de Maestría de Caballería.
    - *Cómo:* se sube sola si sabe Montar Peco Peco y montado no pega más lento (Maestría de Caballería 5) o su bot usa Blandir Lanza;
      con el bot cazando, fuera de mandados y sin ir a renacer; se apaga en Ajustes › Lo que hace solo («Subirse al Peco Peco»). Con el
      motor: con Caballería 5 nunca mata menos, con lanza hasta +15 %.
    - *Conseguirla* (Angel: «Sí, cambia la build del Caballero y mide la del Cruzado»): la build de lanza del Caballero aprende Aguante 1,
      Montar Peco Peco 1 y Maestría de Caballería 5 en vez de Mandoble Acelerado 10 (+0 a +4 % contra Grandes, +12 a +14 % contra
      Medianos), y su Lord Caballero también (+1 a +3 %). El Cruzado de lanza (Angel: «Si»), sin Flagelo del Demonio y con Protección
      Divina 2 (Fe 10 se queda): mata lo mismo de media (+7 % contra el Necromante, −6,5 % contra el Duque Coruja) y carga 1.000 más.
    - *Comprobar:* en Actividad, «Peco Peco: me subo (…)». Detalle en `ESPECIFICACION.md`, sección v1.279.
44. ✓ v1.304 · **Lo que mostró el informe de Glast Heim.** Angel: «¿Está funcionando bien?» y «Verifica que el monje esté usando sus
    armas y habilidades correctamente».
    - *Evidencia:* Draus con «Golpe básico ×0,64 (medido 284 contra 898)»; GrinSluner con 6.325 flechas por hora calculadas contra unas
      1.000 (y 56.913 encima) y la Trampa Congelante en su lista de ataques sin Trampas; las habilidades de los acompañantes en portugués.
    - *Cómo:* el golpe básico medido se compara con el golpe normal, sin la Golpe Trifecta Furiosa; las flechas, con los golpes normales
      que de verdad hace y lo que gasta cada uso de la habilidad (con instrumento o látigo, solo la habilidad); lo que gasta un objeto que
      no lleva no va ni de ataque ni de apoyo; los acompañantes guardan sus habilidades traducidas. El Monje usa bien su arma (la maza rinde
      como el Puño en gl_step) y sus habilidades.
    - *Comprobar:* `ArreglosDelInformeV304Test`; en el informe, el factor del golpe básico de Draus cerca de 1 y las flechas de GrinSluner
      cerca de lo que gasta. Detalle en `ESPECIFICACION.md`, sección v1.304.
45. ✓ v1.305 · **El bot del Monje, parado en Kunlun.** Angel: «Revisa a fondo por qué el bot del monje se ha estado parando solo».
    - *Evidencia:* Draus (nivel 59) en Kunlun con el bot apagado y 0 monstruos; el piloto de misiones «activo» con lo que cazaba en
      Ruande, la cueva del norte (F2), que abre en el 60; «Golpe básico ×0,50 (medido 183 contra 820 calculado)».
    - *Causa:* lo que elegiste tú iba al mapa de la misión aunque no abriera para quien viaja (v1.289); el juego no deja ir, el viaje se
      pedía cada 90 s y, con el piloto activo, el autopiloto no movía a Draus. El ×0,50 era de antes de la v1.304 (contra el golpe con la
      Trifecta) y no se rehacía.
    - *Cómo:* lo que no abre para quien viaja espera sin el turno; tres viajes seguidos que no llegan al mismo mapa dejan de pedirse 30 min;
      parada en una ciudad con el bot apagado, el autopiloto cambia de mapa ya; las 55 ciudades del juego; el golpe básico guardado antes,
      en quien tiene la Trifecta, se vuelve a medir.
    - *Comprobar:* `BotParadoEnLaCiudadV305Test`, `ParadaEnLaCiudadV305Test`; en Actividad, «abre en el nivel 60 y tengo 59» o «El viaje a
      … no llegó 3 veces seguidas» en vez del bot apagado en la ciudad. Detalle en `ESPECIFICACION.md`, sección v1.305.
46. ✓ v1.306 · **El grupo 2 se deshacía al jugar a mano a su líder.** Angel: «Si entro a una cuenta manualmente del grupo 2, se disuelve el
    grupo».
    - *Causa:* la líder a mano salía de la app y las que la seguían jugaban solas hasta que volviera (v1.292); jugando sola, cada una salía
      del grupo del juego por estar con otra de tus cuentas (v1.269), y el apoyo atacaba.
    - *Cómo:* la siguen como al líder en el navegador (`ConfigDeGrupo.conLiderAMano`): siguen en el grupo, van a su mapa y su canal, le
      devuelven la corona y el apoyo sigue de apoyo; no eligen mapa ni hacen sus misiones. El cambio va al soltarla, sin esperar un segundo.
    - *Comprobar:* `GrupoConLiderAManoV306Test`, `AppRealTest.laQueSigueALaLiderAManoSigueEnSuGrupo`; en la ficha, «Grupo 2 · sigue a …, que
      juegas a mano» y el grupo entero en el juego. Detalle en `ESPECIFICACION.md`, sección v1.306.
47. ✓ v1.311 · **La revisión de errores cada 6 h.** Angel: «Cada 6 hrs a partir de ahora, buscarás errores y los corregirás en la aplicación».
    - *Cómo:* una tarea programada despierta la sesión «Corrección de errores aplicación» a las :26 de 0, 6, 12 y 18 UTC; corrige lo seguro
      con su prueba en un PR a `main` y anota lo dudoso (`REVISION_DE_ERRORES.md`, `CLAUDE.md` «La revisión de errores»).
    - *Lo de la primera:* el código 6 al entrar es el mantenimiento del juego (vuelve a intentar, sin el aviso de cuenta suspendida; antes se
      detenía con todas las cuentas); la cuenta que agregas donde quitaste otra ya no lleva el grupo; la hoja de un grupo sigue a sus cuentas
      si la app las cambia de lugar al reconectar; «Que lo lleve» no sale en la que ya lo lleva.
    - *Comprobar:* `MantenimientoV311Test`, `CuentaQuitadaV311Test`; en Actividad, tras un mantenimiento, «el servidor está en mantenimiento
      (código 6)» y «Reintento en …» en vez de la app detenida. Detalle en `ESPECIFICACION.md`, sección v1.311.
    - ✓ v1.312 · *Lo de la segunda* (Angel: «Da una pasada más»): el botín del Codex se pide en cada conexión; el lugar vencido en la fila de
      entrada vuelve a entrar; el código 106 dice que se alcanzó el límite de 4 cuentas por persona; la tabla de tamaños trae los paquetes
      nuevos del cliente; el diagnóstico cuenta solo los guardados de la última hora; «Solo objetos» en vez de «Só itens». *Pendiente de
      Angel:* la app deja configurar 6 cuentas y el juego acepta 4 por persona (avisar, o no detenerlas todas por un 106).
      *Comprobar:* `CodexPorConexionV312Test`, `ReconexionV312Test`, `TamanosDelClienteV312Test`, `EstiloSoloObjetosV312Test`; en
      Actividad, «Pido al Codex del servidor el botín de cada monstruo.» también después de cada reconexión. Detalle en `ESPECIFICACION.md`,
      sección v1.312.
    - ✓ v1.313 · *El combate contra el motor* (la corrida de las 00:26 del 21-dic): las 5 balas de elemento; la Gran Cruz no hiere a los
      sagrados 2 a 4; el Terror Ácido sin el % de las cartas y con el sobre-refino; el Doble Ataque antes que el crítico; la Investigación
      de Armamento sin el HIT dos veces y con su acierto; lo que curan las hierbas y las frutas; una poción cada 0,8 s en el riesgo; la EXP
      de clase con la Percepción Mental; la observación del combate no se llena. Con eso se rehicieron los tiers de las builds.
      *Comprobar:* `CombateV313Test`, `TiersDeBuildsV298Test`; con un Pistolero, que compre y se ponga la bala de elemento que más hiere
      en su mapa. Detalle en `ESPECIFICACION.md`, sección v1.313.

---

## Fase 2 · Equipo: la progresión principal

### 2.1 Runas (nuevo) · ✓ v1.185, pasos 1 y 2 (el 3, resortear, no: pedido de Angel); v1.189: la copia igual con mejores runas también reemplaza a la pieza de la build puesta, y dos copias con runas distintas ya no frenan el refino; v1.223: lo que vale cada runa, medido con el motor (con las de SP), y lo que cae, anotado

- **Cómo son en el juego** (wiki del 27-nov):
  - Todo equipo que cae de monstruos trae de 1 a 4 runas: HP, SP, ATK, DEF, Precisión, Esquiva, Crítico, ATK mágico %,
    recuperación de SP, ASPD, conjuración, costo de SP.
  - Hay 4 rarezas: Común, Incomún, Raro y Legendario. Por ejemplo, HP va de +10–30 en Común a +220–400 en Legendario.
  - El equipo de tienda no trae runas.
  - Resortear cuesta 2.000.000 de zeny (o 5 RO Cash) en el Mestre das Runas (Prontera 158,179). Quedarse con las de antes cuesta
    250.000 más. Un Selo de Runa protege una runa del resorteo.
- **Qué falta en la app:** la lista de la mochila ya trae las 5 «opciones» de cada pieza (índice, valor, parámetro) y la app se las
  salta. El cliente las lee y resortea con el paquete `RAGIDLE_RUNAS` y la acción `rerolar`.
- **Paso 1, leerlas:**
  - sacar del cliente la tabla de runas (número a bono y rareza);
  - leer las runas de cada pieza y mostrarlas en el diagnóstico.
- **Paso 2, que cuenten:**
  - meter las runas en el valor de la pieza, para que una pieza que cayó con buenas runas le gane a la de tienda y se ponga;
  - no vender equipo con runas Raras o Legendarias. (v1.203: con build elegida, solo si la pieza es de su build; sin build, como antes.)
- **Paso 3, resortear (opcional y apagado por omisión):**
  - solo para la pieza final de la build;
  - solo con zeny de sobra sobre una reserva alta;
  - quedarse con las de antes si las nuevas salen peores.
- **Decisión tuya:** ver «Decisiones», punto 1.

### 2.2 Cartas en el equipo (nuevo) · ✓ v1.185

- **Hoy:** la app nunca encaja cartas («no insertar automáticamente»).
- **En el juego:** cada carta va en un tipo de pieza con ranura [n]. Encajarla es irreversible salvo el Removedor de Cartas
  (100.000 zeny, falla la mitad de las veces, con la pieza puesta). El cliente usa los paquetes estándar `ITEMCOMPOSITION_LIST` e
  `ITEMCOMPOSITION`.
- **Cómo:**
  - encajar en su pieza las cartas que pide la build, si la pieza tiene ranura libre y es la definitiva de esa fase;
  - registrar en el álbum las repetidas y las que la build no usa (arregla 1.3);
  - el removedor no se usa (Angel, 26-dic).
- **Comprobar:** prueba del protocolo con el formato del cliente. El registro dice «Encajo Carta X en Y».

### 2.3 Piezas que solo caen de monstruos · ✓ v1.185 (suman al valor del mapa donde caen)

- **Evidencia:** los tres personajes tienen «fase Final: faltan 1 piezas», y el diagnóstico dice «18 candidatos… sin fuente 12».
- **Cómo:** ofrecerle al piloto la pieza de la build que falta como objetivo. Es la misma idea del farmeo de cartas, pero con la
  probabilidad del equipo, que es mucho más alta que la de una carta. También la alternativa más cercana que sí se consigue.
- **Comprobar:** la línea «Equipo: farmeo X de Y en Z (≈ N por hora)».

### 2.4 Refino, ajustes · ✓ v1.185 (el historial de la forja)

- Ver en vivo la v1.181 y la v1.184.
- Agregar el historial de la forja al diagnóstico: últimos intentos, logrados, fallidos y niveles perdidos.
- Pasos arriesgados (arriba del nivel seguro) solo con material de sobra, para no gastar en subir y bajar. Hoy KnightSkuner tiene 88
  Oridecon y 90 Elunium, así que hay de sobra.
- Se mantiene la regla «todo a +10 por igual». ✓ v1.201: salvo la pieza a la que le pongas «Refina sola hasta» en su detalle (el
  límite es por personaje y objeto; en el tope vuelve a +10). Desde el mismo detalle, «Intentar» hace un solo intento a mano.

### 2.5 Un solo valor para comparar piezas · ✓ v1.185 (con runas; una pieza con cartas sigue sin cambiarse); v1.225: cada atributo y cada bono valen lo que mide el motor para cada uno

- Hoy el valor de una pieza suma defensa, refino y bonos.
- Agregar runas (2.1), cartas encajadas (2.2) y si es la pieza de la build o del Eden.
- Así no se cambia una pieza buena con runas por una de tienda.

---

## Fase 3 · El personaje: puntos, habilidades y clase

1. ✓ v1.185 · **Atributos:** nunca sin usar (1.4). La función «Builds de pontos» del juego (5 ranuras, la 1 y la 2 gratis) no hace falta por
   ahora.
2. ✓ v1.185 · **Habilidades que no sirven con el arma de ahora.** (Se avisan en el diagnóstico.)
   - *Evidencia:* KnightSkuner tiene Rapidez con Dos Manos Nv 6, que pide espada de dos manos, y usa lanza.
   - *Cómo:* detectarlas y avisar. Un reset de habilidades cuesta 1 voto en la tienda de votos (llega por correo) o 1.000.000 de
     zeny en el Hipnotizador. Nunca resetear solo.
3. ✓ v1.185, automático (v1.200: espera lo que el juego pide antes, se baja sola del Peco Peco y contesta a la Valquiria aunque
   avise que pierde los niveles; el grupo no baja con ella a los mapas de nivel 1) · **Renacimiento (Base 99 y Job 50).**
   - *Hoy:* las misiones ya muestran el camino (Aprendiz T → Espadachín T → Lord).
   - *Cómo:* automatizar como el cambio de clase, pero con tu OK: sale del grupo, la Valquiria y la build trascendida.
   - Cuando alguien se acerque a 99.
   - ✓ v1.239 · La build trascendida: ver la fase 9.

---

## Fase 4 · EXP: aprovechar lo que el juego ya paga

1. ✓ v1.185 · **Jornada de Midgard en la elección de mapa.**
   - *En el juego:* hay una misión por cada monstruo en cada mapa. Paga 600, 3.000 o 9.000 de EXP base (400, 2.000 o 6.000 de
     clase) según el nivel del mapa. La meta es la cantidad de ese monstruo que vive en el mapa, y la wiki aconseja ir cambiando de
     mapa.
   - *Hoy:* la app solo la muestra.
   - *Cómo:* sumar al EXP/h de cada mapa lo que paga lo que falta de su Jornada, y rotar al completar.
   - *Comprobar:* la línea «Mapa: … + Jornada N EXP pendiente».
2. ✓ v1.185 · **Monstruos Elite:** (en la tasa de cartas; en la EXP por hora se compensa con su HP) triple de EXP y de drop en 1 de cada 100 monstruos. Sumarlo a los cálculos; sube un poco todo.
3. **Praça de MVP** (Base 70, con VIP 1 h al día o con ticket). Ver si las cuentas tienen VIP o tickets. Si los tienen, ir con el
   grupo. Ahí morir no quita EXP y caen cartas de MVP. Va en la Fase 6.
   - ✓ v1.334 · la app ya lee y muestra sus boletos y los jefes de la semana, y compra 2 boletos por cuenta con Campanas. Entrar, en la Fase 6.
4. ✓ v1.264 · **Los objetos de EXP donde más EXP dan.** Angel: «si tienen ítems o artefactos que dan bonificación de exp etc que se usen
   en el mapa que más les da exp».
   - *Lo que pasaba:* la app no los usaba; quedaban en la mochila hasta que los usaras tú, en cualquier mapa.
   - *Cómo:* si alguien del grupo tiene un bono de EXP puesto o un objeto de EXP para usar, el autopiloto elige el mapa por la EXP (con
     la Jornada; el zeny solo desempata). Ahí, y en la Plaza de EXP, cada uno usa los suyos: los manuales de experiencia (de base y de
     clase, 6 h), la Bonificación de EXP y la de Daño (1 h), las comidas de Halloween y los paquetes con los manuales. Nunca dos del
     mismo efecto, ni la EXP que ya no sube (nivel tope o nivel de clase máximo).
   - *Comprobar:* «Mapa: … · por la EXP (bonos de EXP de …)» y «Manual de experiencia: lo uso en …, el que más EXP da (…)». Detalle en
     `ESPECIFICACION.md`, sección v1.264.
5. ✓ v1.366 · **El canal con más gente.** Angel (25-dic): «en los canales de caza entre más gente había en el canal más mounstros había, investiga si es en
   todos los mapas y de ser así, mejor que seleccione el canal con más gente».
   - *En el juego:* «quanto mais gente caçando no canal, mais monstros nascem para todos» (nota 1.0.6; la misma regla en todos los canales desde la 1.1.4) y «o
     canal 1 nunca fica abaixo da quantidade normal do mapa» (wiki): un canal extra con poca gente puede tener menos monstruos que el mapa normal. No hay
     excepción por mapa; el tope lo manda el servidor con la ficha del mapa («População base 140 (até 280)»).
   - *Lo que pasaba:* la app entraba siempre al canal más vacío y, cazando, se iba a otro si tenía bastante menos gente.
   - *Cómo:* entra al de más gente que no esté lleno y se pasa a otro si tiene bastante más. En la Guarida de los Jefes (los monstruos tardan en volver y se
     reparten) y donde el servidor diga que la población no crece, el más vacío. Lee la ficha del mapa y anota la población de su canal.
   - *Comprobar:* «Canales de …: 1: 30 (lleno) · 2: 22 · 3: 12. Elijo el 2, el de más gente…» y «Población de … (canal 1): 168 monstruos con 12 jugador(es); la
     base del mapa es 140 y llega hasta 280.» Detalle en `ESPECIFICACION.md`, sección v1.366.
   - *Para decidir:* con las líneas «Población de…» de unas horas de caza se ve cuántos monstruos pone el juego por jugador; si hace falta, se afina la elección.

---

## Fase 5 · Economía y mochila

1. ✓ v1.207 · **Almacén de la Kafra.** No con el bot del servidor (el cliente lo borra de la config y no trae cómo configurarlo):
   la app va a la Kafra de Prontera y guarda en lote, como «Selecionar vários» de la ventana del armazém (RAGIDLE_ARMAZEM_LOTE).
   - *Qué guarda:* el refino que sobra (en la mochila quedan 10 de cada material que usa la forja y 10 de su bruto) y lo que se guarda
     sin usarse (lo de «Reglas de venta» y lo que el NPC no compra). Las cartas de la build y las que le faltan al álbum se quedan.
   - *Cuándo:* mochila al 60 % o más con el 10 % o más guardable, o la forja sin un material que el armazém tiene. Trae lo que le falta
     a la forja. Interruptor en Bot › Lo que hace la app.
   - *Comprobar:* el peso baja sin viajes a la tienda; «Armazém: listo (guardé …)» en el registro.
2. ✓ v1.185 · **Reserva de zeny por objetivos:** refino, runas (si se encienden) y removedor. Decir en el diagnóstico para qué se guarda.
3. ✓ v1.203 · **Vender todo menos el refino y la build elegida** (Angel: «solo eran las de refinamiento y la build seleccionada»).
   - Se guarda lo de su build elegida, el refino y lo que usa su bot (pociones de su config, munición de su arma, lo que gastan sus
     habilidades, comida del homúnculo), más las cartas que le faltan al álbum y lo de sus misiones aceptadas.
   - v1.209: con la Culinária encendida (Bot › Lo que hace la app), también los kits y los libros de cocina, las comidas que come
     (libros 1 a 6 de los atributos de su build) y los ingredientes de lo que tiene completo para cocinar.
   - «Reglas de venta» vuelve a empezar con solo «Refino» marcado.

---

## Fase 6 · MVP (pedido del 24-dic: «La número 6 me interesa»)

Praça o Sala de MVP con el grupo a partir de nivel 70. Necesita VIP o tickets y una evaluación de riesgo aparte.

1. ✓ v1.334 · **Juntar con qué.** Las Campanas de la Navidad, después del mineral y la Galleta, compran por cuenta 3 Boletos de la Plaza
   de EXP, 2 Monedas de MVP y 2 Boletos de la Plaza de MVP antes que la Colección (hasta el 10-ene; en los últimos 3 días ya no guarda
   para lo que no alcanza). Llegan por el correo.
2. ✓ v1.334 · **Usar los Boletos de la Plaza de EXP.** Con el tiempo de hoy acabado y boletos, entra con uno (30 min más), con las reglas
   de las plazas. Falta verlo en vivo: la conversación de la Guardiana no se conoce; si no encuentra la opción, no gasta y lo deja escrito.
3. ✓ v1.334 · **Que se vea.** La línea PLAZAS con los boletos y las Monedas de MVP; el diagnóstico, con la Plaza de MVP y los 5 jefes
   de la semana.
4. ✓ v1.335 · **La Moneda de MVP** (Angel, 24-dic: «que usen las monedas y seleccionen el mvp»). Cada personaje con una moneda elige con
   el motor al MVP de la semana que más fácil le resulta (nunca sin el nivel que indica el juego, ni uno al que no hiere o casi no le
   acierta, ni el que ya le ganó), va a Prontera, la usa, lo elige en el menú (si no sirve ninguno cancela y la moneda queda), pelea y
   vuelve. Si muere no paga por revivir. Interruptor «Usar las Monedas de MVP», encendido.
   - *Falta verlo en vivo:* el menú lo escribe el servidor; la primera visita deja en el registro lo que dijo el juego, y cuánto duró
     la pelea contra lo que la app calculaba con la vida del campo (la Sala la baja y esos números no están en los datos).
   - *Queda por decidir:* ¿pagar el millón de zeny por revivir cuando al MVP le queda poco? Hoy nunca.
5. **La Plaza de MVP** (nivel 70, con boleto): los MVP ahí tienen su vida entera. Solo si el motor dice que el personaje los mata y
   aguanta; si no, guardar los boletos.

---

## Fase 7 · Pantalla y diagnóstico

- ✓ v1.185 · **Panel «Progresión» por personaje:** lo siguiente en atributos, habilidades, equipo, refino, runas, cartas, Codex y álbum, y qué
  lo frena.
- ✓ v1.185 · **Diagnóstico:** guardados de config por hora (1.1), historial de la forja (2.4), qué pesa (1.5) y runas de lo puesto (2.1).
- ✓ v1.201 · **La app con el diseño «noche y oro»:**
  - arriba, los retratos de tus personajes;
  - la barra de abajo: Personaje, Mapas, Pausar todo, Bot y Registro;
  - el detalle de cada pieza con su refino, su límite y la compra;
  - los paneles de antes (Progresión y Diagnóstico incluidos), en Cuentas › Más ajustes.

  Detalle en `ESPECIFICACION.md`, sección v1.201.
- ✓ v1.202 · **La pantalla nueva carga los datos** aunque haya una pieza visual puesta (antes se quedaba en HP 0/0 y sin equipo). Si una
  parte falla, lo demás se sigue viendo y el Registro dice qué parte y dónde. Detalle en `ESPECIFICACION.md`, sección v1.202.
- ✓ v1.240, v1.242, v1.251, v1.252, v1.253 · **Los nombres como en el juego en español** (la traducción del propio juego, de la copia del cliente):
  - v1.240: los objetos, monstruos, mapas y tiendas, y las habilidades de las builds;
  - v1.242: las clases, las notas del combate y de los buffs, los textos de las guías (se corrigen al cargarse) y lo que manda el
    servidor (misiones, avisos), con el catálogo del juego en el teléfono;
  - v1.251: los atributos como los abrevia el juego (FUE, AGI, VIT, INT, DES, SUE) en las guías, los bonos de las piezas, las comidas,
    las runas y el registro; y lo que quedaba en portugués en las guías que se ven.
  - v1.252: los sistemas del juego (la Torre sin Fin y su Guardián, el Cofre de la Cumbre, las Plazas y su Guardiana, el almacén,
    la Cocina, el Maestro de la clase, la Asistencia, el Pase de Batalla, «Recoger todos», «No recibir», «Copiar la caza del líder»);
    el medidor con sus «Derrotas» y «monstruos» en lugar de «abates»; lo que se recoge (correo, Asistencia, eventos), con el catálogo.
  - v1.253: el ataque como lo abrevia el juego: ATQ, MATQ y MDEF (en las guías, los bonos, las runas, las maestrías y el equipo).
  - *Comprobar en vivo:* una misión sale como en el juego («Cazar 20 Lunatic»); la prueba de clase, «Prueba de Vocación: Espadachín».
- ✓ v1.250 · **Todo el grupo de un vistazo** (pedido del 16-dic): la pestaña Grupo, la de inicio, con lo que caza el grupo y para qué
  misión, una tarjeta por personaje, las misiones de todos con cada objetivo (qué, cuánto, dónde y cuánto falta), el pase y el combate
  de cada uno (daño, recibido, cura, abates y muertes). La barra de abajo: Grupo, Mapas, Pausar todo, Bot y Registro. Detalle en
  `ESPECIFICACION.md`, sección v1.250.
- ✓ v1.256 · **Crear cuenta y personaje desde la pantalla de inicio** (pedido del 16-dic): «Crear cuenta» abre la página oficial de
  registro dentro de la app; «Crear personaje» lo crea en la cuenta escrita arriba (el nombre con las reglas del juego, el sexo, el
  peinado y el color) y ofrece entrar con él. Una cuenta sin personajes ya no reintenta para siempre. Detalle en `ESPECIFICACION.md`,
  sección v1.256.
- ✓ v1.257 · **Mapas más clara** (pedido del 16-dic): arriba, «Ahora» (dónde cazan, por qué, lo que rinden, su puesto en la lista y
  qué hará el autopiloto); cada mapa con sus niveles y sus monstruos; al abrirlo, lo que rinde por hora, la EXP de cada uno, cada
  monstruo, el riesgo explicado y «Fijar aquí» (el autopiloto no los mueve hasta soltarlo). Detalle en `ESPECIFICACION.md`, sección
  v1.257.
- ✓ v1.258 · **Bot más clara** (pedido del 16-dic): dos partes. En «Lo que hace la app», la tarjeta del autopiloto dice dónde cazan y qué
  hará, lo que espera tu OK sale con «Hazlo» y «Ahora no», y los interruptores van en grupos, cada uno con lo último que hizo y qué hace.
  En «Bot del juego», los 4 de un vistazo y el elegido por secciones, con los nombres del juego. Detalle en `ESPECIFICACION.md`, sección
  v1.258.
- ✓ v1.259 · **Crear cuenta con datos inventados** (pedido del 16-dic): un botón inventa nombre, teléfono (de los reservados para la
  ficción), usuario, contraseña y personaje, y los guarda; el correo es el del jugador (el juego pide uno de verdad) y la app lo
  recuerda. La página oficial se abre ya escrita: la persona toca «Registrarme» (y la casilla de Cloudflare si sale) y la app hace lo
  demás: crea el personaje y lo pone a cazar, de principal o de acompañante. Detalle en `ESPECIFICACION.md`, sección v1.259.
- ✓ v1.260 · **La creación del personaje ya no se queda trabada** (pedido del 16-dic): en una cuenta nueva la lista de personajes
  llega vacía o con el número nuevo de página (0x0b72), y sin el estado del PIN la app no pedía nunca el personaje. Ahora lo pide, dice
  en qué paso va, usa el personaje si ya estaba y nunca pasa de 3 minutos fuera de la fila. Mientras crea: «Cancelar» y «Crear otra
  cuenta» (su personaje va después, solo). Detalle en `ESPECIFICACION.md`, sección v1.260.
- ✓ v1.261 · **Copiar y pegar las cuentas, ordenadas** (pedido del 16-dic): cada dato se copia con un toque (en Cuentas y en las creadas
  con la app); «Guardar tus cuentas» copia todas, una por usuario, como lista para las notas o como tabla para una hoja de cálculo;
  «Pegar» en la pantalla de inicio y en «Agregar cuenta» pone lo copiado en los campos. Las contraseñas van marcadas como sensibles.
  Detalle en `ESPECIFICACION.md`, sección v1.261.
- ✓ v1.265 · **Todos los personajes de un vistazo: el diseño «Tablero»** (pedido del 17-dic). Cuatro pestañas: Grupo, Mapas, Actividad
  y Ajustes.
  - En Grupo: lo que necesita tu atención, cada cosa con su botón (los avisos, lo que espera tu OK, las misiones listas y quien va 10
    niveles atrás), y el tablero de todos con 5 lentes (estado, misiones, daño, niveles y equipo).
  - La ficha de cada uno: lo que hace ahora, lo de hoy y sus partes plegables, con el bot del juego dentro.
  - Actividad: lo de hoy y de quién es cada línea.
  - Ajustes: lo que estaba en Bot y en Cuentas.
  - El tema, lila con la letra Inter.

  Detalle en `ESPECIFICACION.md`, sección v1.265.
- ✓ v1.266 · **La EXP del grupo, la misma para todos** (pregunta del 17-dic: «¿por qué no están ganando la misma EXP?»). Sí ganaban lo
  mismo (el juego reparte en partes iguales); la app, los primeros 10 min, mostraba lo que ganaría cada uno cazando solo y «sin EXP» al
  que solo apoya. Ahora, cazando con el grupo, la parte de cada uno (la misma con la EXP repartida, con «≈» mientras es calculada) y
  «midiendo» a quien aún no tiene cifra; en Mapas, «Ahora» suma solo la EXP de los que están en ese mapa. Detalle en
  `ESPECIFICACION.md`, sección v1.266.
- ✓ v1.267 · **La seguridad de la app y de tus cuentas** (pedido del 17-dic):
  - las contraseñas inventadas salen de un azar criptográfico;
  - la contraseña solo va a un puente cifrado del juego;
  - lo que el juego dice de una cuenta (otro entró con ella, la contraseña ya no sirve, la bloqueó o la suspendió) se avisa y queda en
    Ajustes › Seguridad;
  - no se puede capturar la pantalla con una contraseña a la vista;
  - el APK de Releases ya no se puede depurar;
  - las cuentas no pasan a otro teléfono.

  Nada de esto busca que el juego no detecte la app. Detalle en `ESPECIFICACION.md`, sección v1.267.
- ✓ v1.270 · **El foco en cada personaje** (pedido del 18-dic: «un mejor control y enfoque de cada personaje con todo lo nuevo… algo
  compacto»):
  - la barra del grupo, fija arriba: un toque pasa a otro personaje en la misma parte de la ficha;
  - la ficha en una pantalla: la cabecera con la misión que lleva, el control (cómo juega, su piloto, quién lo juega), su mapa y las
    partes en una cuadrícula, una abierta a la vez;
  - los avisos, solo por lo que la app no puede hacer sola: sin balas y yendo a comprarlas ya no pide tu atención (solo si le falta zeny
    o peso, o no hay tienda que las venda); «Pocas pociones» tampoco.

  Detalle en `ESPECIFICACION.md`, sección v1.270.
- ✓ v1.348 · **«Ver en vivo»** (pedido del 25-dic: «ver la pantalla como si fuera el juego y ver todo lo que hacen… solo quiero mirar en
  vivo»): en la ficha de cada personaje conectado, el juego oficial en pantalla mientras la app lo sigue llevando.
  - el juego deja una sola conexión por cuenta, así que la página del juego no se conecta: muestra lo que el servidor le manda a la app (un
    espejo de su conexión) y de la pantalla al servidor no pasa nada;
  - para que el servidor mande todo desde el principio, la app vuelve a entrar al mapa una vez (unos segundos), nunca con algo a medias, y
    si esa reentrada no resulta entra con la cuenta: mirar nunca deja la sesión detenida;
  - si Android cierra el motor de la página por falta de memoria, la pantalla se cierra y la app sigue (antes de esta versión, jugando a
    mano, eso cerraba la app entera: «Jugar a mano», crear la cuenta y el motor de la wiki también lo atienden desde ahora);
  - probado con la página real del juego en Chromium contra un servidor de mentira (`herramientas/en-vivo/probar.js`); **falta probarlo en
    vivo** con una cuenta de prueba (decisión 20).

  Detalle en `ESPECIFICACION.md`, sección v1.348.
- ✓ v1.349 · **El mejor equipo, calculado** (pedido del 25-dic: «algunos tienen mayormente piezas del Edén y la app dice que ya tienen su
  equipo completo»): con el motor del juego, pieza por pieza y conjunto por conjunto, para los cuatro personajes.
  - «equipo completo» solo sin piezas del Edén; si no, dice cuáles lleva y que lo mejor cae de monstruos;
  - el arco cuenta con el conjunto que hace con su flecha, al medirlo y al comprar la flecha;
  - el arma de la build que solo cae entra en «Farmear el equipo» si rinde un 5 % más, y se refina en la mochila antes de ponérsela;
  - las guías del Cazador, el Bardo de ASPD, el Monje y el Sacerdote crítico, con lo que mide mejor.

  Detalle en `ESPECIFICACION.md`, sección v1.349.
- ✓ v1.350 · **El equipo de las 54 builds, medido** (pedido del 25-dic: «enfócate en los demás personajes, que las builds y equipamiento sean los
  indicados, calcula todos los efectos, efectos de conjuntos»): cada ranura con el motor del juego y después con la EXP por hora de la app.
  - la mitad de las builds gana más de un 32 % de EXP por hora con el equipo conseguido; las que más, Ninja mágico, Alquimista y Asesino;
  - los Sacerdotes que curan piden el conjunto del Anillo espiritual con el Rosario (recuperación de SP +9 % y Magnus Exorcismus +30 %; no «Curación +50 %»,
    como decía aquí: v1.354), no dos anillos;
  - atributos: cambian tres builds (los dos Superprincipiantes y el Herrero de zeny); las demás ya estaban bien repartidas;
  - lo que cae y es de una build se guarda siempre.

  Detalle en `ESPECIFICACION.md`, sección v1.350.
- ✓ v1.351 · **Lo que sube el botín, en las salidas de «Farmear el equipo»** (pedido del 25-dic): Bonificación de Drop (1 hora), Goma de mascar y Bendición de la
  Fortuna, de a uno porque entre ellos no se suman; el VIP se suma y el evento del servidor multiplica. Y quien farmea su zona ya no ignora lo que le cae cuando
  el grupo va sin bolsa común.
  - **Hecho en la v1.352** (Angel: «Sí a las dos»): las salidas cuentan el VIP, el objeto de botín, los votos, Twitch y el Evento de Botín al
    elegir mapa, y lo dicen. Y sin límite de tiempo (Angel: «hay que quitarle el límite de tiempo»): sin tope por día, para el grupo y para quien
    caza por su cuenta.

  Detalle en `ESPECIFICACION.md`, sección v1.351.
- ✓ v1.353 · **La Bendición que no se usó y la pieza que le falta al otro** (pedidos del 25-dic): la Bonificación de Drop (1 hora) es otro bono (+15 %, el de Twitch)
  y ya no frena a la Bendición; la de EXP (+10 %) se suma con los manuales; cada uno usa lo suyo por el mapa donde está. Y una pieza que buscan varios se busca
  hasta que la tengan todos.
  - Descartado: guardar el repetido para otro personaje (Angel, 25-dic: «No, porque solo es de vip y no tengo en todas las cuentas»).

  Detalle en `ESPECIFICACION.md`, sección v1.353.
- ✓ v1.354 · **Todos los bonos de cada pieza** (pedido del 25-dic: «¿si tomaste en cuenta todos los beneficios de los atributos de los equipos?»): la cuenta de la app
  suma lo que depende del refino, de la clase, del nivel y de los atributos (118 piezas y cartas), el crítico contra una raza, la esquiva perfecta y el daño contra
  un grupo de monstruos, igual que el motor del juego. Con eso cambia una pieza en 16 de las 54 builds.
  - Queda fuera lo que solo pasa a veces: habilidades que se lanzan solas, estados al golpear, objetos extra.

  Detalle en `ESPECIFICACION.md`, sección v1.354.
- ✓ v1.355 · **El informe de la v307** (pedido del 25-dic: «Revisa el reporte a ver si todo está bien ahora»): el día cuenta también lo que se caza por un objetivo (salía
  «0 min cazando»), la verificación del pase ya no corre sobre las salidas del equipo, el daño medido se compara con los apoyos puestos (el grupo los sumaba dos
  veces) e Impositio Manus cuenta como ATQ del arma, que con arco vale el triple.
  - Queda por mirar: la EXP por hora calculada del grupo sale bastante más baja que la real (1,24 M contra 2,25 M).

  Detalle en `ESPECIFICACION.md`, sección v1.355.
- ✓ v1.356 · **La pieza que ya cayó, «Solo la build» y el arco equivocado** (pedidos del 25-dic):
  - «el manto de vali ya le cayó a GrinSluner desde hace rato y siguen cazando buscando ese item»: qué buscar se elegía solo cada 15 minutos; ahora, en cuanto la pieza le cae a su
    dueño, en el grupo del autopiloto y en los que llevan lo suyo.
  - «se siguen poniendo y cambiando equipamiento apesar de tener seleccionado solo build»: la opción manda también en lo que se pone, y lo que la app quita no vuelve en 24 horas.
  - «Se acaba de equipar esto..» (un Arco +5 en lugar del Arco del Edén III): el cálculo ya no cuenta a los monstruos que no puede herir, y un arma se cambia por lo que rinde en sus
    mapas, no solo en el de ahora.
  - Los tres números de Límites, explicados en su pantalla.

  Detalle en `ESPECIFICACION.md`, sección v1.356.
- ✓ v1.357 · **Lo que cuesta buscar una pieza y el mapa con su flecha** (pedido del 25-dic: «Solo para que veas desde hace cuánto tiempo sigue farmeandonel mismo equipo y cuánto
  tardo el otro grupo en cambiar de mapa»):
  - se busca solo lo que mejora de verdad (la segunda Correa de Matyr de Draus no) y si lo que mejora devuelve en 150 horas de caza la EXP que cuesta buscarlo. No es un límite de tiempo;
  - cada mapa se mide con la flecha que la app le pondría ahí, y no con la que lleva puesta;
  - se cambia de mapa a los 10 minutos si el otro rinde al menos un 50 % más (antes, siempre media hora);
  - el informe de la salida cuenta solo a los de su grupo.
  - La cuenta del riesgo no mira a los MVP que viven en el mapa (en el Lago del abismo (F3), Detardeurus los mató a los dos en 90 segundos con el mapa en «seguro»). Decidido por Angel el 25-dic: «No
    quiero que huya de los mvp». Se queda así.

  Detalle en `ESPECIFICACION.md`, sección v1.357.
- ✓ v1.358 · **Cada uno con su papel al valorar su equipo** (pedido del 25-dic: «revisa a fondo el porque la app menciona "a ninguno de su grupo le falta una pieza de su build"»;
  «Pero grin es arquero, no tanke»): en los grupos que lleva otra de tus cuentas, las piezas se valoraban como si cada uno recibiera los golpes, y a GrinSluner le pesaba más una DEF +3 que
  la Dactilera. Ahora cuenta el papel de cada uno, y lo que se elige al conectar se vuelve a elegir en cuanto se mide lo que vale cada pieza.
  - Para decidir (Angel): en un grupo sin tanque la app no cuenta lo que cura el Sacerdote, y los mapas le parecen más peligrosos de lo que son. Contarlo llevaría a GrinSluner y MordeSlime a
    mapas más difíciles, con más EXP: el Monasterio maldito (3), unos 6 millones por hora entre los dos, contra 2,7 a 4,5 del mejor que hoy aguantan según la cuenta.

  Detalle en `ESPECIFICACION.md`, sección v1.358.
- ✓ v1.360 · **«Farmear el equipo»: salen los dos grupos y no dejan la búsqueda** (pedido del 25-dic, con la v311: «al activar la opción de farmear equipo en los 2 grupos solo 1 grupo
  va a hacerlo. Pero dejan de conseguir el equipo tras cierto tiempo y deberían dejar de hacerlo hasta conseguirlo en el personaje indicado»; «si los 2 grupos tienen esa opción activada
  es que vayan los 2 grupos a conseguir sus cosas, no de uno en uno»):
  - para salir ya no hace falta una pieza cada 5 h (basta una al día) ni que la salida «compense» (v1.357): eran las dos reglas que dejaban a GrinSluner y MordeSlime sin salir;
  - del mapa donde ya se busca no se sale porque la cuenta del riesgo pase a «arriesgado» (a Draus y SandSliner los sacó de la Fábrica de Robots (2) a los 15 minutos, sin muertes), ni
    por otro mapa que rinde casi igual. Se sale cuando cae la pieza, si alguien muere ahí, si la cuenta dice «te puede matar» o si no alcanza el zeny para las pociones;
  - el mapa que se deja por una muerte vuelve a contar a las 6 horas (antes, hasta reiniciar la app).
  - Las ramas del repositorio, revisadas: no se publicó ninguna versión anterior. Quedan sin unir el PR #22 (45 commits de correcciones) y la v1.359 de otra sesión.
  - Para decidir (Angel): si quiere que se busquen y se pongan las piezas de la build que rinden menos que lo que ya lleva (el Uniforme del Edén IV, la Diadema de Fricca).

  Detalle en `ESPECIFICACION.md`, sección v1.360.
- ✓ v1.364 · **Las builds, con sus conjuntos completos según la clase** (pedido del 25-dic: «hay equipos que dan stats específicos con sets completos, que tomes en cuenta la clase
  del personaje y los stats que más les benefician y así diseñes las builds de las clases»):
  - el equipo de cada build se mide ahora también con lo de los mini jefes y la Guarida de los Jefes (los conjuntos de Goibne y de la Bendición de Odín) y se prueba cada conjunto entero
    con la medida de caza de la app: un conjunto va entero o no va. 50 de las 54 builds llevan delante un conjunto completo: el de la Bufanda de halcón los que esquivan, el de las Botas de Vidar y el Manto de Vali los que aguantan con VIT, Goibne los Caballeros de lanza y de Impacto de Tyr, el del Gorro de Magni los de magia;
  - la app busca entero el conjunto que su build pone delante, aunque cada pieza sola rinda menos que lo puesto, si entero rinde más; el panel lo dice como objetivo y no como «se queda».
  - Para decidir (Angel): con el Uniforme del Edén IV y lo refinado que llevan hoy GrinSluner y Draus, la cuenta dice que el conjunto entero no les rinde más y no lo buscan (la pregunta de
    la v1.360); los de magia, si prefieren el Báculo de caballero con la Galera de mago delante.

  Detalle en `ESPECIFICACION.md`, sección v1.364.
- ✓ v1.365 · **Los conjuntos, también ya refinados** (Angel, antes de publicar la v1.364: «¿calculaste cómo rinden los conjuntos también ya refinados?»):
  - el diseño de las builds ya los medía refinados; la cuenta de la app para un personaje de verdad, no: frente al equipo del Edén, que no se refina, la pieza nueva contaba a +0. Ahora cuenta
    con su refino seguro (+4), que es como la guía la deja en la mochila antes de ponérsela. Con el equipo del informe, Draus busca entero el conjunto del Broquel de piedra, la Bendición de
    Odín y el Gorro de Magni; medido con el motor, sus dos conjuntos a +0 no le suben nada al grupo y a +4, un 16 %.
  - el panel dice por qué («a +4, con pasos seguros, rinde más que Manto del Edén II, que no se refina») y, si la pieza ya cayó y falta el material, qué pide.
  - Para decidir (Angel): GrinSluner sigue sin buscar su conjunto: el motor de caza dice que le rinde un 10 % más al grupo y la cuenta por pieza de la app, que no. Habría que medir los
    conjuntos enteros con el motor de caza para cada personaje, como las armas.

  Detalle en `ESPECIFICACION.md`, sección v1.365.
- ✓ v1.368 · **Los conjuntos, medidos con el motor de caza para cada personaje** (Angel, a lo que quedó para decidir en la v1.365: «Si mide los conjuntos»):
  - cada conjunto que la build pone delante se mide con el grupo cazando en los mapas de su nivel (`ConjuntosMedidos`), entero y con sus piezas a su refino seguro, contra lo que
    lleva; los dos que comparten una pieza, también juntos. Con el equipo del informe: a GrinSluner con su Sacerdote el suyo le sube un 10 % (por los pesos salía peor que su Manto de
    Vali +5 y sus Botas de Vidar +5 y no lo buscaba), a Draus sus dos conjuntos juntos un 16 % y a SandSliner ninguno.
  - se sale a buscar desde un 5 % (lo empezado se termina desde un 3 %); con todas las piezas se lo pone entero de una vez (o lo refina antes en la mochila) y el que lleva entero no se
    desarma pieza por pieza; el panel y el diagnóstico dicen cuánto sube.
  - Para decidir (Angel): las piezas sueltas siguen con los pesos y pueden salir antes que las de un conjunto (medirlas también con el motor es el paso siguiente); el que caza con
    alguien que no lleva la app no se mide; los umbrales.

  Detalle en `ESPECIFICACION.md`, sección v1.368.
- ✓ v1.369 · **Inicio con lo que hace cada grupo, y los hallazgos aparte** (Angel: «saber perfectamente si cayó un equipo o objeto raro o útil al personaje… en la ventana principal
  saber qué y qué hace cada grupo en específico no solo lo de 1 grupo»):
  - los hallazgos: cada pieza de equipo, cada carta y cada objeto raro que recogen la principal y los acompañantes, con quién, dónde, sus runas y qué se hizo con él (le sirve, lo
    lleva puesto, lo guarda o se vende); los útiles que no viste van en Inicio, en la pestaña Actividad y en un aviso del teléfono; la lista entera, en Actividad › Hallazgos;
  - Inicio (antes «Grupo»): una tarjeta por grupo y por cuenta sola con lo que hace ahora (la misión, el pase, una pieza, las cartas, el mapa fijado o la EXP), dónde, cuánto lleva y
    lo que suma; debajo, las suyas con la lente elegida;
  - Actividad, en dos partes: «Hallazgos» y «Registro».
  - Para decidir (Angel): el aviso en el teléfono, qué cuenta como raro, las solas una por tarjeta, y qué pantalla sigue.

  Detalle en `ESPECIFICACION.md`, sección v1.369.
- ✓ v1.371 · **El botín y las bajas del grupo, como los reparte el juego** (Angel, 25 y 26-dic, con lo que le contestó el asistente del juego: «Está información nos ayuda mucho para
  mejorar los grupos»; «También lo de las misiones del pase»; «Aplica la misma regla para misiones en grupo y para cuando uno tenga que hacer sus misiones del eden»):
  - con «Bolsa común» el turno del botín salta al que tiene la recogida apagada: buscando una pieza recogen solo los que la buscan (y el que tiene menos de 200.000 z), y lo que mata
    cualquiera del grupo les toca a ellos; a los demás se les apaga mientras dura y se les devuelve al terminar. La app comprueba en vivo que de verdad no les llegue nada; si les
    llega, vuelve al reparto de antes;
  - «Cada uno en su zona» con Bolsa común ya no cambia la regla: cazan su zona todos los que aguantan solos (desde la v1.378, todos), solo a los monstruos de las piezas;
  - con «Quien recoge, gana», la pieza es de quien más daño le hace al monstruo (por la parte del daño de cada uno);
  - lo que pide juntar una misión del grupo o el curso del Eden de uno lo recogen solo los que lo juntan;
  - el Pase de Batalla y las misiones del piloto, con «Cada uno en su zona» como opción (apagada por omisión): las bajas cuentan para todos los que están en el mismo mapa.
  - Para decidir (Angel): si las dos opciones vienen encendidas, los 200.000 z y el 20 %; y nada de esto se probó todavía en el juego.

  Detalle en `ESPECIFICACION.md`, sección v1.371.
- ✓ v1.372 · **La recogida se apaga a quien no le corresponde, y queda apagada** (Angel, 26-dic, con la v1.371 puesta y su informe: «si activan la opción de farmear por su cuenta,
  pero no desactivan la opción de recoger ítems a quien no le corresponde»):
  - el autopiloto ya no vuelve a encender la recogida del acompañante cada vez que guarda su config (a la tercera, la búsqueda de piezas dejaba de apagarla);
  - lo que se mide en vivo ya no enciende la recogida de nadie: compara al de la recogida apagada con el que recoge, lo anota en el registro y en el informe («Recogida»), y solo
    cambia entre cuántos se cuentan las piezas;
  - sigue recogiendo solo quien se quedó con menos de 20.000 z (eran 200.000), y la salida lo dice.
  - Queda por saber, con el próximo informe: si el juego de verdad salta el turno de quien tiene apagado «Coletar itens do chão».

  Detalle en `ESPECIFICACION.md`, sección v1.372.
- ✓ v1.373 · **La recogida apagada no basta: se prueban las otras formas del Bot, y no se devuelve con el líder fuera** (Angel, 26-dic, con la v1.372 y su informe: «A pesar de
  estar apagado recogen los ítems… solamente para probar trata de que también ignoren los ítems», «un soporte salió a refinar y al regresar al mapa no desactivó la recogida»):
  - su informe lo midió: con la recogida apagada a los tres les llegaba como a quien recoge. Apagar «Recoger objetos del suelo» no cambia a quién le llega lo de los monstruos;
  - la app prueba, de a una, las otras formas: además lo que sueltan los monstruos del mapa en sus «Objetos ignorados», con la recogida apagada y después encendida. De cada una
    mide si lo de los demás le pasa a quien recoge (queda así), no le llega a nadie (se deshace) o les sigue llegando igual, contra lo que le llegaba antes por cada 100 monstruos;
  - la recogida ya no se devuelve porque quien lleva el grupo esté a mano en el juego, reconectándose o en su plaza: sigue mientras cace ahí alguno de los que recogen;
  - la medida concluye con la ronda entera (todos mirados y medidos 3 min) y de nuevo cuando a uno le cambia la recogida; el informe dice lo medido con cada forma y lo ya probado.
  - Queda por saber, con el próximo informe: si los «Objetos ignorados» cambian a quién le llega el botín que va directo a la mochila.
    ✓ v1.375: lo dijo su informe: lo que uno ignora no le llega a nadie.

  Detalle en `ESPECIFICACION.md`, sección v1.373.
- ✓ v1.375 · **«Cómo caza el grupo»: un interruptor para todo, y la recogida como siempre** (Angel, 26-dic, con la v1.373 y su informe: «Al parecer no funcionó… déjalo así normal que
  farmen por su cuenta y también en autopiloto normal cuando van a cazar solo por experiencia o zeny… un interruptor para todo que pueda elegir entre grupo o farmear por su cuenta»;
  «me refiero a cuando automáticamente van cambiando de mapa que el bot calcula»):
  - ninguna opción del Bot le pasa a uno lo que le toca a otro (medidas las tres): recogen todos, y al actualizar se devuelve la recogida y los «Objetos ignorados» que la app había
    cambiado;
  - Ajustes › Autopiloto › «Cómo caza el grupo»: «En grupo» o «Farmear por mi cuenta», una vez para todo: la EXP y el zeny en el mapa que calcula el autopiloto, las piezas, las cartas, el
    Pase de Batalla y las misiones. Reemplaza las tres opciones de antes; quien tenía alguna en «Cada uno en su zona» sigue así;
  - con «Farmear por mi cuenta», el autopiloto elige entre los mapas donde alguien aguanta sin el grupo; quien muere dos veces en una hora en su zona vuelve con el grupo 6 h en ese mapa
    (las dos cosas, hasta la v1.377: desde la v1.378 cada uno caza su zona siempre); su equipo y sus conjuntos se valoran como los de quien caza solo;
  - debajo del selector, lo que rinde el grupo de cada forma (con el de Angel: por su cuenta, un 34 % menos de EXP y un 52 % más de monstruos).
  - Para decidir (Angel): que la app ponga «Quien recoge, gana» mientras dura una búsqueda si las derrotas que mide el juego dicen que a quien busca le tocaría claramente más.

  Detalle en `ESPECIFICACION.md`, sección v1.375.
- ✓ v1.376 · **La munición fuera de Actividad › Hallazgos** (Angel, 26-dic: «muchas flechas se recogieron y me hace demasiado spam»): ninguna munición es un hallazgo, ni la de su build
  (por eso salían como «le sirve»); las que ya estaban en la lista se sacan solas. Detalle en `ESPECIFICACION.md`, sección v1.376.
- ✓ v1.377 · **Las cuentas, los grupos y los perfiles, por personaje** (Angel, 26-dic: «aparezcan mejor por qué personaje es su nivel y clase»): cada cuenta guardada se ve con el icono de
  su clase, su personaje, su clase y su nivel, también sin conectar: al conectar, en Cuentas y grupos, en los perfiles, en lo que se copia y se pega y mientras entra. Se sabe desde la
  primera vez que cada una entra con esta versión. Detalle en `ESPECIFICACION.md`, sección v1.377.
- ✓ v1.378 · **«Farmear por mi cuenta»: cada uno en su zona, siempre** (Angel, 26-dic: «Quita lo de si no aguantan sigan al líder»; «actualmente es este grupo», con su informe de la 1.321):
  - ni el cálculo ni las muertes mandan a nadie con quien lleva el grupo, en nada de lo que cazan; siguen juntos solo por su papel (quien lleva el grupo y quien solo apoya);
  - a cambio, el mapa se elige por cómo le va a cada uno solo (arriesgado cuenta la mitad; donde lo pueden matar, solo si no hay otro) y se dice a quién le cuesta. También el del monstruo
    del pase o de una carta;
  - si mueren seguido, cambia el mapa o el monstruo; en una misión no se puede (el mapa es el de la misión);
  - con su grupo de ahora (nivel 33 a 38) se separan los tres que seguían al líder, y el mapa elegido pasa a uno donde aguantan todos: 716 k de EXP y 2.488 monstruos por hora entre todos,
    contra 572 k y 1.136 juntos ahí mismo.

  Detalle en `ESPECIFICACION.md`, sección v1.378.
- ✓ v1.379 · **El grupo de tus cuentas no queda en «Público»** (Angel, 26-dic, con su informe: «busca porque entraron 2 ajenos al grupo»): la app no miraba quién puede entrar solo por el
  Buscador de Grupos. Ahora lo pasa a «Privado», con contraseña (y si el juego insiste, a «Cerrado»), y saca a quien entró solo; a quien invites tú con el grupo cerrado, no. El informe y
  Cuentas y grupos dicen cómo está. Detalle en `ESPECIFICACION.md`, sección v1.379.
- ✓ v1.380 · **Usan su habilidad mientras tengan SP, y la Poción Azul se calcula** (Angel, 26-dic, con su informe: «la mayoría no está usando habilidades»; «revisa si se calcula el uso de
  pociones azules»): a los monstruos que no pagaba el SP que se recupera solo, la app les ponía golpe normal siempre, aunque el SP estuviera lleno.
  - La habilidad va contra todos mientras tenga SP; el propio Bot guarda el SP de los buffs («Guardar SP para los buffs»).
  - Cada uno tiene su cuenta en su mapa: lo que gasta, lo que recupera, lo que de verdad le da cada Poción Azul y cuántas se pagan solas. Con eso compra y con eso decide el viaje.
  - Pendiente: contarlas también al elegir mapa, en los tiers y en el equipo medido (decisión 1 de `REVISION_DE_BUILDS.md`).

  Detalle en `ESPECIFICACION.md`, sección v1.380.
- ✓ v1.382 · **La carta que es de su build va a su equipo, no al Álbum** (Angel, 26-dic: «si la carta que llega es de su build que no la registre, que la use en el equipamiento como debe ser»): de las
  871 cartas que piden las fases de las 54 builds, 215 se registraban aunque la fase las pedía. Ahora ninguna que su build pida desde su nivel se registra; se encaja en la pieza que lleva, también en
  una de paso (que se cambia después como cualquier otra, con su carta en la mochila), y si todavía no tiene dónde, espera y la app dice por qué. Detalle en `ESPECIFICACION.md`, sección v1.382.
  La app no le paga al NPC «Quitar Cartas» para pasar la carta de la pieza de paso a la nueva (Angel, 26-dic: «No así está bien»): la carta se queda en la pieza que se quita.
- ✓ v1.383 · **A la forja con un mínimo de minerales, y todo en un solo viaje** (Angel, 26-dic: «que no vaya cuando tenga exactamente las cantidades para hacerlo 1 vez… Agrega una opción para yo
  poner cuántos minerales mínimo se ocupan para ir»): salía con 2 minerales, purificar y refinar eran dos viajes y cada visita era de una sola pieza. Ahora va al juntar 10 (o los que elijas, de 2 a
  100, en «Comprar y refinar equipo»), contando los del almacén, y en el mismo viaje pasa por la Kafra, purifica y refina todo lo que alcance. Detalle en `ESPECIFICACION.md`, sección v1.383.
- ✓ v1.384 · **«Farmear cartas» busca primero las de la build de cada personaje** (Angel, 26-dic: «primero se enfocará en las de las builds de los personajes para usarlas en equipamiento y después
  las del álbum»; «que busquen de acuerdo a la build [que] se selecciono a cada personaje»): la misma opción, con el orden 1) las que ya puede llevar, 2) las demás de su build, que se guardan hasta tener la
  pieza, y 3) las del Álbum. Solo las que la guía acabaría poniéndole, y dice cuáles, para qué pieza y por qué no las otras. Detalle en `ESPECIFICACION.md`, sección v1.384.
- ✓ v1.385 · **Un grupo en dos teléfonos** (Angel, 26-dic: «para poder usar 2 cuentas en uno y otras 2 en otro en un solo grupo, y mi cel no sufra tanto»; «poner un código en las dos app para que se
  sincronicen entre ellas»): «Parte del grupo en otro teléfono» da un código y «Unirme con un código» lo usa en el otro. En el mismo wifi va un solo piloto con todas las cuentas, como si estuvieran en un
  teléfono; si no se encuentran, por turnos. Falta verlo con dos teléfonos de verdad. Detalle en `ESPECIFICACION.md`, sección «Un grupo en dos teléfonos (v1.385)».
- ✓ v1.385 · **La Guía de builds: la de cada personaje, las hechas para ti y las oficiales** (Angel, 26-dic: «también pueda seleccionar la de cada personaje ahí y actualices las builds oficiales»): se
  elige ahí mismo, también sin conectar; las 33 oficiales del juego, enteras y sin medir, con las dos trascendidas y la segunda daga del Asesino Cruzado; y cada una en su lado.
- ✓ v1.385 · **El Pistolero de rifle, sin Desperado** (Angel, 26-dic: «creo esa no debería usar desesperado»): sus dos builds llevan solo lo que sale con rifle, y la cuenta de la app da lo mismo que el
  motor del juego. Los tiers se midieron otra vez. Queda la decisión 21.
- ✓ v1.386 · **Los dos teléfonos se manejan desde el que lleva el grupo** (Angel, 27-dic: «no hay forma que desde el teléfono del líder pueda configurar incluso lo de sus personajes?»; «que al conectarlo así,
  las opciones del otro teléfono … se desabiliten»; «quiero todo el panel»): en él salen los cuatro, cada uno con su ficha, y lo que se toca en la de uno del otro lo hace su teléfono. Las opciones generales son
  las suyas en los dos; en el otro quedan apagadas mientras van juntos. Detalle en `ESPECIFICACION.md`, sección «Los dos teléfonos se manejan desde el que lleva el grupo (v1.386)».
- ✓ v1.387 · **Los hallazgos, al día y ordenados** (Angel, 27-dic: «después de un tiempo deja de refrescarse o actualizarse»; «trata de hacerlo organizado si no solo se llenará»): lo último que cae ya no se
  borra cuando la lista se llena de cosas útiles, los números cuentan todo, y en el teléfono que lleva el grupo salen los de los cuatro. Un día por tarjeta, con lo que les sirve primero, lo repetido en una fila y lo
  de la tienda en un renglón. Detalle en `ESPECIFICACION.md`, sección «Los hallazgos, al día y ordenados (v1.387)».

---

## Fase 8 · Que cada uno llegue al mejor equipo (pedido del 14-dic)

Angel: «¿Qué se debería hacer para que el bot pueda armar, escoger o saber dónde y cómo obtener los mejores equipos para su build o su
clase, y que progresivamente vayan mejorando?»; y después: «Trabaja y arma todos los pasos a excepción de lo que necesita VIP». Lo que
pide VIP queda fuera: el Mercado Central, la troca y depositar en el Armazém da Família.

- ✓ v1.229 · **8.0 El motor del juego al día** (contenido 271 → 273): con las tres herramientas de siempre.
- ✓ v1.229 · **8.1 Conjuntos del juego** (los «combos» del motor):
  - se suman al pegar y al proyectar;
  - cuentan al elegir el equipo con lo que tiene;
  - la pieza que falta se farmea, también fuera de la build;
  - el panel «Progresión» los nombra.
- ✓ v1.230 · **8.2 Lo mejor alcanzable, también fuera de la build** (opción «Lo que rinda más» de «Comprar y refinar equipo»):
  - por ranura, lo de la plaza de Prontera o de un monstruo común (en un mapa que ya abre) que rinde claramente más que lo de la build,
    con lo que vale cada bono para él medido con el motor;
  - lo de la plaza se compra si el motor no lo ve peor en su mapa; lo que cae, se farmea; el panel lo muestra siempre;
  - la proyección cuenta la VIT, el HP % y las piezas que solo traen bonos;
  - los accesorios siguen con la build (sus dos lugares).
- ✓ v1.231 · **8.3 El que apoya** (Sacerdote): lo que valen sus curas y su SP frente al daño que recibe el grupo; el % de cura cuenta.
  - su Curar cuenta lo puesto (curación %, costo de SP, SP);
  - lo que le hace falta al tanque en su mapa, con el grupo;
  - INT, curación %, Recuperação de SP, SP y costo de SP valen lo que suben lo que cura, por la parte que hace falta (la más alta del
    último día).
- ✓ v1.232 · **8.4 Fuentes que faltan:**
  - la Goma de Mascar: la usan los que pegan al llegar al mapa de una salida a farmear, si no hay ya un bono de drop;
  - el Cartão de Drop, no: es un bono de la tienda de votos (5 votos) y la app no gasta votos (con ellos se compra también el VIP);
  - la carta de la Torre (pisos 40 y 50): sale sorteada entre los comunes de la Torre y no se puede buscar; la Torre ya la cobra;
  - la Oficina de Chapéus, todavía no: es del 11-dic, sus sombreros no están en el contenido del juego y no se sabe dónde está su NPC.
    Queda para cuando el juego la publique (sin runas).
- ✓ v1.234 · **8.5 Plan de mejoras por personaje:**
  - ✓ v1.234 · ganancia, costo y cuándo, la mejor relación primero;
  - ✓ v1.233 · comprar lo de la fase siguiente antes de llegar (a 3 niveles o menos, con lo que sobra de lo de su fase), puesto y
    refinado con los pasos seguros;
  - ✓ v1.233 · el refino arriesgado primero en el arma y en lo definitivo (con «Refino: todo por igual», como antes);
  - ✓ v1.234 · «Próximas mejoras» en el panel «Progresión» (las 5 primeras).
- ✓ v1.235 · **8.6 Medir que mejoran:** un registro diario por personaje (EXP/h, abates, muertes y pociones en el mismo mapa, contra los
  cambios de equipo). En el panel «Progresión»: «Hoy» y «Con su equipo» (el de ahora frente al anterior en su mapa, 30 min o más con
  cada uno). La EXP que quita el juego al morir ya no cuenta como subir de nivel.
- ✓ v1.236 · **8.7 Equipo según el mapa:** lo de la mochila (con su refino, sus cartas y sus runas) que en el mapa donde caza rinde más,
  medido con el motor (+3 % de EXP por hora o, para quien recibe los golpes, menos riesgo o un 15 % menos de pociones), se lo pone y se
  recuerda para ese mapa: ahí la revisión de la build no se lo quita; en otro mapa vuelve lo de la build. Lo que rinde más en sus mapas
  de siempre se guarda (no se vende ni va al armazém) mientras quepa en el 10 % del peso máximo; la forja no lo refina.
- ✓ v1.346 · **8.8 Quién se pone qué, como en el juego.** Angel, con la captura de GrinSluner («El servidor no dejó ponerse el objeto
  2390»): «Revisa a fondo que no haya conflictos con los objetos que pueden ponerse las clases».
  - Las 90 piezas que el juego deja solo a las clases trascendidas (la Malla Mejorada, el Ala de Ixion, lo de Diabolus) ya no se las
    pone, compra ni farmea una clase normal, y sí la trascendida. Para guardar y vender cuentan como de su clase si va a renacer (las
    reglas de venta no cambian).
  - Las 845 piezas, contra la tabla del motor: trabajos, nivel, género, lugar, encajes, arma, ataque y defensa. Queda como diga el
    motor en cada adaptación (`datos-del-motor.py`).
  - Las guías, sin lo que nadie de su clase puede ponerse (el Manto del Hechicero, el Yelmo del Herrero…).
  - El aviso dice el nombre y el motivo («El servidor no dejó ponerse Malla Mejorada (es solo para clases trascendidas)»), los del
    refinado también van con nombres, y si el servidor sigue diciendo que no la app insiste cada vez menos (1 h, 2 h, 4 h… hasta una vez
    al día; antes, cada hora para siempre).
  - ✓ v1.374 · Lo de trascendidas que cae antes de renacer y no es de su build se vendía como cualquier otra pieza. Angel: «haz que
    guarde las piezas para cuando renazca». Ahora guarda en la mochila, de cada lugar, la que le rendirá más que lo que lleva.

---

## Fase 9 · Builds trascendidas (pedido del 14-dic)

Angel: «Todavía falta detallar las builds para el renacimiento etc, correcto?» y «Si agregala, haz las builds que uso actualmente y una
de arquero». Desde la v1.185 el renacimiento es automático, pero el renacido seguía la build de su clase base. Así no usaba sus 52
puntos de atributo de más, las habilidades de su clase trascendida ni los 20 puntos de habilidad de más del job 70.

- ✓ v1.239 · **9.1 La parte trascendida de una build.** Cada build puede traer la suya (`juego.json › buildsTrascendidas`). La arma
  `herramientas/builds-trascendidas.py` desde `herramientas/builds-trascendidas/salida/`.
  - Lleva el mismo camino, equipo y cartas de la base, más:
    - sus atributos por fase, con 52 puntos más;
    - su orden de habilidades: Aprendiz T 9 puntos, la 1ª clase T 39 (hasta el job 40) y la 2ª trascendida 69;
    - su porqué, sus cuidados y sus cálculos con el motor del juego.
  - Desde Aprendiz T, la app reparte sola los puntos con esa parte. La build elegida no cambia: es la misma, con el mismo id.
  - En Builds se ve con el selector «Antes de renacer / Trascendida». En BOT, el nombre y las fases son los de la parte que sigue.
- ✓ v1.239 · **9.2 Las habilidades trascendidas en el bot:**
  - Aura de Espada, Escudo Reflectante y Visión Total, como apoyo propio.
  - Assumptio, al tanque como Kyrie. Con Assumptio, Kyrie no va: el juego quita una al poner la otra.
  - Berserk y Sacrificio del Mártir no van solas en el bot ni se aprenden de relleno.
  - Bloqueo sigue solo para el tanque del grupo: sola, la app no lo pone.
- ✓ v1.239 · **9.3 Las builds que se usan hoy y una de arquero** (abates por hora contra la base al mismo nivel, del 55 al 99):
  - KnightSkuner, «Caballero — Lanza y Perforar» → Lord Caballero, con Perforar y Aura de Espada 5: +20–35 %.
  - Redingo, «Cruzado — Crux Divinum» → Paladín, con Escudo Reflectante 10: +14–57 %.
  - SarenixX, «Sacerdote — Apoyo de grupo» → Sumo Sacerdote, con Assumptio 5 y Meditatio 10. Curar, +6–25 % por uso; el SP que
    recupera con Magnificat, +18–45 %.
  - «Cazador — DEX/AGI» → Francotirador, con Visión Total 10: +31–42 %.
  - Stravline (Justiceiro) no renace: el Justiceiro no tiene clase trascendida.
- ✓ v1.241 · **El Bardo del grupo nuevo** (espadachín, arquero, Sacerdote y Bardo). Angel: «Detalla la builds del bardo entonces que
  sería la faltante para el grupo».
  - «Bardo — Apoyo con instrumento» → Ministril, con Poema de Bragi 10 (el Bardo llega a 4): −54 % de conjuración y −81 % de
    retraso para el grupo.
  - Sola, +10–26 % de abates por hora.
  - Sin Volcán de Flechas: mientras canta, el juego no la deja usar.
- ✓ v1.245 · **La Bailarina del grupo** (el personaje del Bardo quedó mujer: solo puede ser Bailarina). Angel: «Haz la parte trascendida
  de la Bailarina (Gitana)».
  - «Bailarina — Híbrida (látigo, Flecha Honda 1 y danzas)» → Gitana, con las mismas danzas a 10: para el grupo no hay danza nueva (la
    Bailarina ya tiene las tres a 10) y LUK 11 al 99 para que Beso de Diosa dé lo mismo.
  - Sola, +13–38 % de abates por hora y un 23–25 % más de HP.
  - Sin Volcán Flecha: mientras baila, el juego no la deja usar.
- ✓ v1.254 · **La pareja de Percepción Mental y el dúo en el bot.** Angel: «La mejor build de bardo y bailarina full soporte…» y
  «Si y sus trascendencias».
  - «Bardo — Percepción Mental» (Percepción Mental 5) y «Bailarina — Percepción Mental» (1: el dúo sale con el nivel del Bardo), con
    su Ministril y su Gitana. El dúo en el nivel de clase 23. En grupo, +50 % de EXP con los aliados matando lo mismo.
  - Con la pareja en el grupo, la app pone el dúo en la rotación del bot del Bardo, como el perfil «Percepción Mental» del juego.
- ✓ v1.262 · **La pareja de daño: Tambor Ensordecedor.** Angel: «Quiero que sean independientes, me interesa mucho más la de daño que
  la de exp».
  - «Bardo — Tambor Ensordecedor» (Tambor Ensordecedor 5) y «Bailarina — Tambor Ensordecedor» (1), con su Ministril y su Gitana. El
    dúo en el nivel de clase 20 (a 5 en el 24). Al arquero, +24–76 % de abates sobre solo y +19–31 % sobre la pareja de EXP, con un
    12–21 % menos de EXP.
  - La de Percepción Mental sigue aparte: cada pareja sabe su dúo y el bot del Bardo toca el suyo.
- ✓ v1.263 · **Sin las builds del Ensemble.** Angel: «Entonces porque hay otra builds que dicen duo?» y, a quitarlas, «Si..».
  - `bardo-ensemble` y `odalisca-ensemble` se quitan: tocaban el mismo Tambor Ensordecedor que la pareja de daño, en peor. Quien las
    seguía pasa a la de Tambor Ensordecedor (elegida igual que antes) y el registro lo dice una vez.
  - Quedan dos parejas con dúo: la de daño (Tambor Ensordecedor) y la de EXP (Percepción Mental).
- ✓ v1.374 · **Los dos Hechiceros.** Angel: «empieza con los renacimientos de los hechiceros solamente, revisa que sus builds estén
  optimizadas ya».
  - «Hechicero — Ventisca / Meteoros» y «Hechicero — Trueno de Jupitel» → Gran Hechicero, con Amplificación Mística 10 (la app la
    mantiene puesta y la cuenta); el de un objetivo, también con Drenaje de Almas 10. Contra el Hechicero al mismo nivel, del 55 al 99:
    +10–22 % de monstruos por hora en área y +41–113 % de uno en uno la del Trueno.
  - Las de antes de renacer ya estaban optimizadas: con más VIT solo ganan yendo solas o con el Sacerdote de apoyo nada más, y en las otras diez
    compañías medidas pierden o empatan. Se quedan como estaban.
- **9.4 Las demás builds** (pendiente): faltan 29 de las 41 que pueden renacer. Se hacen con las mismas herramientas
  (`herramientas/builds-trascendidas/LEEME.md`). Cuando alguien se acerque a 99 con otra build, primero esa.
- **Comprobar en vivo:**
  - al renacer, el registro dice «Build: sigo «Lord Caballero — …», lo que sigue a «Caballero — …» después del renacimiento»;
  - los atributos siguen la tabla trascendida;
  - con Assumptio, Kyrie no aparece en el bot del Sumo Sacerdote;
  - el Ministril en grupo canta las cuatro canciones y tira Flecha Melódica, nunca Lluvia de Flechas ni Tarot del Destino;
  - la Gitana en grupo baila las tres danzas y tira Flecha Honda, nunca Lluvia de Flechas, Nomeolvides ni Tarot del Destino;
  - con el Bardo y la Bailarina de Percepción Mental en el grupo, el Bardo toca Percepción Mental (primera en su rotación) y el grupo
    gana +50 % de EXP por abate.
  - con el Bardo y la Bailarina de Tambor Ensordecedor en el grupo, el Bardo toca Tambor Ensordecedor (primero en su rotación) y los del
    grupo, menos él, tienen ATQ de arma +150.
  - el Gran Hechicero lleva puesta la Amplificación Mística todo el rato y su bot no la repite antes de los 4 minutos;
  - un personaje que seguía el Ensemble sigue la de Tambor Ensordecedor y, al entrar, el registro lo dice una vez.

## Fase 10 · Inteligencia (pedido del 18-dic)

Angel: «Es posible llevar el motor o su inteligencia al nivel de una inteligencia artificial?» y, de lo propuesto, «Haz la 1 y 3, quiero que
sea lo más inteligente posible no solo en decisiones, si no en todo lo demas».

- ✓ v1.272 · **10.1 El plan a largo plazo decide** (`PlanALargoPlazo`). El zeny vale las horas de ruta al 99 que adelanta lo que la app
  compra y refina con él (antes, 1 zeny = 10 EXP siempre). Con ese precio:
  - se elige el mapa: solo, en grupo (el promedio de los que pegan) y quien juega por su cuenta;
  - se compran primero las piezas que más suben la EXP por zeny;
  - el Pase de Batalla mide si una misión compensa.
  La ruta al 99 muestra lo que se compra por el camino y las horas con eso.
  ✓ v1.337 · un refino arriesgado cuesta también lo de recuperar cada nivel que baja (de +8 a +9, 25 veces más), y el del arma da MATQ.
- ✓ v1.273 · **10.2 La app se adapta sola cuando cambia el juego** (`herramientas/adaptar.py`, `CLAUDE.md` «La sesión
  automática»). Cada 6 h una sesión de Claude mira la copia nueva del cliente. Si cambió algo, pasa los datos, corrige las pruebas,
  adapta la app a las reglas nuevas y deja un PR para que lo apruebes. Nunca publica sola. La primera adaptación: el motor 278 y la
  1.1.19 (la Costurera y el Fragmento de Catalizador de Runa quedan como propuesta).
- **10.3 Lo aprendido de un mapa, a los parecidos sin medir** (propuesto, no pedido): hoy un mapa sin medir parte de la calibración
  general. Queda para cuando lo pidas.
- ✓ v1.274 · **10.4 Lo del grupo, también por su cuenta** (pedido del 18-dic: «hay muchas opciones para el grupo y ahora ya no solo es
  grupo si no también individual, revisa todo»):
  - quien juega por su cuenta hace su Pase de Batalla y busca las cartas que le faltan a su cuenta y las piezas de su build, él solo y
    con sus números, en el mismo orden que la principal con su grupo (`CazaPorSuCuenta`);
  - el mapa fijado se recuerda al cerrar la app;
  - el plan a largo plazo de cada uno, en su ficha;
  - los textos, para los dos modos (la Torre dice por qué no sube sin el grupo de 4).

  Quedan como propuesta: la Torre sin Fin con «Cada uno por su cuenta» (un grupo solo para subir) y un modo del autopiloto por
  personaje. Detalle en `ESPECIFICACION.md`, sección v1.274.
- ✓ v1.278 · **10.5 Lo de cada uno, para todos** (pedido del 18-dic: «si activo algunas opciones solo las está aplicando a la
  principal… y ahora también es individual»):
  - los interruptores (Pase, Cartas, Farmear el equipo, «Recalcular ahora») llegan a los acompañantes sin la principal en la app;
  - el equipo de cada uno espera solo por lo suyo, y sin la principal en la app se calcula el de cada acompañante
    (`EquipoDeCadaUno`);
  - «en el grupo de otro líder» frena solo a la principal;
  - los acompañantes del grupo toman sus misiones solos;
  - las plazas «de a uno» cuentan solo a los del grupo;
  - lo que pides en la ficha de uno ya no le cae a otro.

  Quedan para decidir: la principal y sus plazas con las misiones solas (sí: v1.280, 10.6), y los del grupo con el líder en el
  navegador. Detalle en `ESPECIFICACION.md`, sección v1.278.
- ✓ v1.280 · **10.6 La principal, a sus plazas con el piloto de misiones** (Angel: «Sí, deja que la principal vaya a sus plazas»): entra
  aunque el piloto tenga algo, como los acompañantes, y la misión sigue al volver; solo una prueba de cambio de clase va primero
  (`LoDeCadaUno.pilotoYLaPlaza`). Detalle en `ESPECIFICACION.md`, sección v1.280.
- ✓ v1.281 · **10.7 Lo que hace solo, elegido para cada uno** (Angel: «Aunque la principal esté en la app, necesito poder seleccionar entre
  cada uno que haga automáticamente»): en la ficha de cada uno, «Hace solo» con cada interruptor de Ajustes menos la Torre. El de Ajustes
  manda (apagado ahí, nadie); encendido, cada uno lo hace salvo que se lo apagues en su ficha. Se guarda por nombre
  (`LoQueHaceCadaUno`). Detalle en `ESPECIFICACION.md`, sección v1.281.
- ✓ v1.285 · **10.8 El grupo se arma aunque el juego no deje el nombre** (Angel: «No se están haciendo los grupos, cambio el nombre y
  tampoco»): el líder lee lo que contesta el juego al crear el grupo y, si el nombre está en uso o no lo acepta, prueba el siguiente (el del
  líder, con « 2», « 3»); con la principal en el navegador, los tuyos aceptan la invitación del grupo con el nombre de Tu grupo; y Tu grupo
  dice por qué todavía no hay grupo (`RespuestaAlCrear`, `CoordinadorDeGrupo.nombresParaCrear`). Detalle en `ESPECIFICACION.md`, sección
  v1.285.
- ✓ v1.287 · **10.9 La que solo apoya ya no sale del grupo por quien juega por su cuenta** (Angel: «¿Por qué si solo es de apoyo aparece
  atacando?»): la regla de los 15 niveles cuenta solo a los que van con el grupo (antes, el de 56 por su cuenta sacaba a la Acólita de 38 con
  la principal en 44, y sola atacaba). Su tarjeta dice por qué caza aparte («Sube aparte en …»), «N atrás» se mide con los del grupo y Tu grupo
  no da por faltante al que juega por su cuenta (`ApoyoAtrasado.nivelesDelReparto`, `ApoyoAtrasado.aparte`). Detalle en
  `ESPECIFICACION.md`, sección v1.287.
- ✓ v1.289 · **10.10 El líder ya no se queda donde su apoyo no entra** (Angel: «Revisa el porque ahora no está curando al lider»): lo que
  el piloto tomó solo en un mapa que no abre para el de menor nivel del grupo ya no lo retiene ahí. La Jornada de ese mapa sale de la cola
  enseguida y el plan elige una que abre para todos; lo demás espera sin el turno y no se acepta. Al revivir va al mapa del piloto o a uno
  que abre para todos (`PilotoDeMisiones`, `PlanDeMisiones.soltar`). Detalle en `ESPECIFICACION.md`, sección v1.289.
- ✓ v1.290 · **10.11 El apoyo caza sola con el espacio de pelea aunque no tenga «Solo apoyo»** (Angel: «revisa en general que los
  soportes cambien de build o de página de atributos cuando cazen solos o cuando entren a la plaza exp o zeny»): si es el apoyo lo dice
  también su build (la línea del Acólito sin una build de daño), no solo su papel de ahora, que sola es «apoyo y ataque». Aparte, con el
  mapa del grupo cerrado, por su cuenta y en sus plazas usa el espacio de pelea; el diagnóstico dice qué espacio usa cada uno y por qué
  (`VagaDePelea.esApoyo`, `Sesion.textoDeEspacios`). Detalle en `ESPECIFICACION.md`, sección v1.290.
- ✓ v1.292 · **10.12 Cuentas iguales y varios grupos** (Angel: «No trates a la primer cuenta como cuenta principal. Se deberá poder hacer
  más de un grupo […] y poder seleccionar a qué grupo pertenece cada uno»; «Necesito que rediseñes la app y adaptes todos para que sea simple»; «Revisa a detalle
  que todos los cálculos se hagan correctamente»): hasta 6 cuentas iguales, cada una en un grupo (hasta 3, con su nombre, su líder y sus
  reglas), sola o apagada. El autopiloto completo lo lleva la líder del primer grupo; la de cada otro grupo elige su mapa con lo que rinde
  su grupo. Ajustes empieza por «Cuentas y grupos»; Inicio va por grupos. Sin «principal» ni «acompañante» en lo que ve el jugador. Los
  cálculos con varios grupos, revisados uno por uno: 12 corregidos (`TusGrupos`). Detalle en `ESPECIFICACION.md`, sección v1.292.
- **10.13 Lo que el juego tiene y la app no usa, estudiado el 19-dic** (sin versión: estudio; Angel: «investigar, comprender y aprender
  todo sobre el juego, lo que no estamos usando, lo que no sabemos como usar aún»). Está en `ESTUDIO_DEL_JUEGO.md`. Lo que salió, por
  lo que daría:
  1. ✓ v1.293 · la Tienda de Campanas: 500 Oridecon y 500 Elunium de la Cuenta por cuenta, por 1.500 Campanas, hasta el 10-ene. Las
     Campanas se iban a la Colección, que no da atributos (decisión 12). Ahora van primero al mineral, después a las Galletas y a la
     Colección;
  2. el cambio a la 2.ª clase en el nivel de clase 50: 10 niveles de habilidad más hasta renacer, sin atrasar el renacer (decisión 13);
  3. ✓ v1.293 · la Galleta de jengibre: ya llega 1 por día con el contrato y no se comía (la propuesta de la v1.288), hasta el 10-ene.
     Ahora la app la come donde más EXP da;
  4. ✓ v1.293 · la Torre: la salida a los 30 min en un piso, que ahora dura 20 min (ahora, a los 45: dos intentos enteros), y el límite
     semanal que la app no leía (ahora lee `regras.limite`, como el cliente);
  5. «Desaprender» en la ventana de Habilidades, si el servidor lo tiene encendido: arreglaría a KnightSkuner sin el reset;
  6. Dormir en vez de salir cuando Android cierra la app (decisión 16);
  7. la config del bot: las habilidades de área «Solo con 2 o más enemigos», «Guardar SP para los buffs», el nivel de uso, «Solo cuando
     termine el efecto» y «Objetos que quitan estados»;
  8. la Moneda de MVP (decisión 14), los boletos ya pagados (decisión 15), las pociones de velocidad (✓ v1.341 y v1.345), los hitos del Codex, lo que el
     servidor ya mide, lo que cuesta de verdad el refino +8 a +10 (✓ v1.337) y los votos (el VIP).
- ✓ v1.294 · **10.14 El pase, las cartas y el equipo de cada grupo** (decisión 11; Angel: «Se supone que la app es para que todo se
  automatice»): la líder de cada uno de tus grupos caza el Pase de Batalla, las cartas del Álbum y las piezas de la build de todas las de su
  grupo, con lo que rinde el grupo entero y las reglas de su grupo (`CazaPorSuCuenta.elegirEnGrupo`). Las que la siguen van con ella,
  ignoran lo mismo y, buscando las piezas, las que pegan usan su Goma de Mascar. Ajustes ya no dice que no hay Torre sin Fin cuando el
  grupo de 4 es otro que el primero. Detalle en `ESPECIFICACION.md`, sección v1.294.
- ✓ v1.295 · **10.15 Las builds que van juntas** (Angel: «es en general en todo, que se complementen para todo»): en cada grupo, la build
  de cada cuenta que mejor deja al grupo en todos los mapas de su nivel, no en el mejor (`BuildsQueVanJuntas`), con «Usar estas builds» y
  «La que mejor va con su grupo» en Elegir build. Detalle en `ESPECIFICACION.md`, sección v1.295.
- ✓ v1.296 · **10.16 La build que va con las de su grupo** (Angel: «si seleccióno la builds de uno, en el otro personaje me aparezcan
  las mejores para hacer su combinación»): Elegir build ordena las de su clase por cómo van con las que siguen las demás de su grupo, con
  su tier (SSS a F), y «Builds que van juntas» deja las que elegiste tú y elige las demás alrededor. Detalle en `ESPECIFICACION.md`,
  sección v1.296.
- ✓ v1.298 · **10.17 Los tiers en la app** (Angel: «Lleva los tiers a la pestaña de builds de la app»): la Guía de builds las agrupa de SSS
  a F por Sola, En pareja o En grupo, cada una con sus tres tiers y, en su ficha, por qué (horas, etapas, mejor pareja y mejores grupos);
  Elegir build y la ficha del personaje también los llevan. Los mismos de la guía, hechos con `gradle -p nucleo tiersDeBuilds`
  (`TiersDeBuilds`). Detalle en `ESPECIFICACION.md`, sección v1.298.
- ✓ v1.300 · **10.18 Los tiers, corregidos, y las mejores combinaciones** (Angel: «Haz todas las correcciones y entrégame las mejores
  combinaciones»): la medida cuenta la mitad de los mapas de cada nivel donde mejor le va (no todos) y la munición de cada mapa (antes los
  arcos y las armas de fuego iban sin); cada tier se mira con otros supuestos (el riesgo un paso menor, lo arriesgado a la cuarta parte, el
  equipo hasta +4) y lleva «≈» si cambia más de uno; la Guía de builds tiene «Combos»: las mejores parejas y grupos de 3, 4 y 5. Detalle en
  `ESPECIFICACION.md`, sección v1.300.
- ✓ v1.303 · **10.19 Las habilidades como las usa el bot del juego** (Angel: «revisa que el bot y la aplicación detecten y usen todas las
  habilidades correctamente»):
  - las de costo solo con su opción encendida en el bot (como el juego);
  - el arma que el servidor dice que no sirve;
  - los combos del Monje y del Maestro encadenados como el kit del juego;
  - la Acción Triple fuera con la Secuencia Frenética;
  - el apoyo con los gatillos del menú del juego (campos del Sabio contra MVP, intercambio de SP en grupo);
  - en la medida, el Golpe Trifecta Furiosa pasivo y sin lanzar lo que no es golpe (tiers rehechos).

  Detalle en `ESPECIFICACION.md`, sección v1.303.
- ✓ v1.314 · **10.20 El que solo apoya se queda con el personaje nuevo** (Angel: «de acompañante le puse al bardo nivel 60 […] el objetivo es
  que lo apoye (sin experiencia compartida, que el más nuevo mate y gane exp) hasta tener su nivel»): a más de 30 niveles por encima de quien
  lleva el grupo ya no sale el que solo apoya, porque no mata y la EXP de lo que mata el nuevo es toda suya; sale solo si con él adentro los
  demás dejan de repartir la EXP. No cuenta para el reparto de los demás y el registro ya no dice «renació» (`ApoyoAtrasado.arriba`).
  *Comprobar:* `ApoyoDesdeArribaV314Test`; en Actividad, «… pero solo apoyo: me quedo con el grupo». Detalle en `ESPECIFICACION.md`,
  sección v1.314.

## Fase 11 · El servidor opcional, con Google Cloud (pedido del 21-dic)

Angel: «Sigo queriendo la opción de poder usar un servidor opcionalmente y verlo en el celular» y «Hazlo con Google cloud». Antes había
contado que su otro celular «se alenta demasiado con la aplicación».

**La idea.** Cada cuenta corre en el celular o en el servidor:
- **en el servidor**, un programa sin pantalla, en una máquina de Google Cloud, juega con esas cuentas: se conecta al juego y hace los
  cálculos (el autopiloto, el mapa, el combate, las builds, las misiones, la tienda). Sigue jugando con el celular apagado;
- **en el celular**, la app las muestra en un apartado «En el servidor» y les manda órdenes;
- **Firebase** hace de puente entre los dos.

**El límite del juego.** El cliente lo dice así: «Limite de 4 contas por pessoa atingido (mesma rede ou mesmo aparelho, contando as que
dormem)». Es por persona: entre el celular y el servidor caben 4 cuentas, contando las que duermen. La app no deja poner una quinta.

**Lo que hay hoy en el código** (v1.306):

| Archivo | Líneas | Con Android | Qué es |
|---|---|---|---|
| `ServicioCaza.kt` | 7.813 | 61 | El servicio: conecta las cuentas y lleva el autopiloto, las misiones, la tienda y el refino |
| `Registro.kt` | 1.648 | 7 | El estado de cada cuenta, lo que ve la pantalla |
| `Autopiloto.kt` | 1.642 | 1 | El mapa y las decisiones de cada grupo |
| `Acompanante.kt` | 393 | 1 | Las cuentas que no llevan el autopiloto |
| `RedOkHttp.kt` | 122 | 0 | La conexión con el juego |
| `Preferencias.kt` | 595 | 107 | Lo guardado (SharedPreferences) |
| `Credenciales.kt` | 324 | 50 | Las cuentas guardadas, cifradas por Android |

- **Lo de Android es poco y siempre lo mismo:** guardar, el reloj (`SystemClock`), los avisos, el wake lock y el hilo de la pantalla. El
  resto es Kotlin que correría en cualquier lado, pero hoy solo compila con el SDK de Android, que no está en las sesiones de Claude.
- **La memoria** (medida el 21-dic): los datos del juego (`juego.json`) ocupan 6 MB cargados y la traducción oficial 11 MB, unos 20 MB en
  total. Falta lo de Java y lo de las 4 conexiones: se mide en la 11.2.

### 11.1 La caza sin Android · ✓ v1.307 a v1.310: el módulo `caza/`, la conexión y lo guardado; el reloj, la pantalla y tus cuentas; el servicio partido en dos; la mudanza

- *Qué:* pasar la caza a un módulo nuevo, `caza/`, de Kotlin puro como `nucleo/` (con `includeBuild`). Se mueven la caza (`Caza`, que
  hasta la v1.308 era `ServicioCaza`), `Registro`, `Autopiloto`, `Acompanante`, `FarmeoDeEquipo`, los personajes, lo que hace solo
  (`LoQueHaceLaApp`), las casillas de los mapas, `Preferencias`, `Credenciales` y `RedOkHttp`. En la app quedan la pantalla, el cifrado de
  tus cuentas (`CuentasCifradas`, v1.308) y el servicio de Android (`ServicioCaza`, v1.309), reducido a lo que arranca la caza.
- *Por qué:* el servidor tiene que cazar igual que el celular, no con una copia que se separe. Además, así la caza se compila y se prueba en
  las sesiones de Claude sin el SDK de Android (antes, solo en «Pruebas»).
- *Cómo:*
  - lo de Android pasa por piezas que la caza pide y cada lado da a su manera: `Guardado` y `Almacenes` (lo de `Preferencias` y tus
    cuentas), `Plataforma` (el reloj, el hilo de la pantalla y la prioridad de fondo) y `LadoDeLaCaza` (la notificación fija y los avisos,
    mantenerse despierto, cerrarse, las versiones nuevas y las alertas de Seguridad: en el celular, el servicio de Android; en el servidor,
    su programa);
  - por partes. El servicio, el registro, el autopiloto y lo guardado se usan en círculo (el registro y el autopiloto le preguntan al
    servicio; lo guardado lee y escribe el autopiloto), así que no se mudan de a uno: primero todo pasa a las piezas, todavía dentro de la
    app, y al final se mudan juntos:
    - ✓ v1.307: el módulo `caza/` (con sus pruebas en «Pruebas»), la conexión con el juego (`RedOkHttp`) y lo guardado (`Guardado` y
      `Almacenes`: 92 de las 99 funciones de `Preferencias`; en el servidor, `AlmacenesEnArchivos`);
    - ✓ v1.308: el reloj y el hilo de la pantalla (`Plataforma`, que en el celular pone la app al arrancar) y tus cuentas (`Credenciales`,
      con `Almacenes.secreto`: en el celular, cifradas como siempre). Sin Android: el registro, el autopiloto, los acompañantes, el farmeo
      de equipo, los personajes, lo que hace solo y todo `Preferencias`. Solo el servicio sigue con Android;
    - ✓ v1.309: el servicio partido en dos: la caza (`Caza`, sin Android: se arranca, se detiene y se cierra con lo que pide su lado) y
      lo de Android (`ServicioCaza`, que es su lado en el celular: la notificación fija, los avisos, el wake lock, arrancar y parar con lo
      que pide la pantalla);
    - ✓ v1.310: la mudanza a `caza/` de lo demás (10 archivos), con su mismo paquete (`roidle.app`): la pantalla y las pruebas de la app no
      cambian. Sus pruebas también corren en la JVM, sin Android (`LaCazaEnLaJvmTest`), y `adaptar.py --pruebas` las corre con las del
      núcleo;
  - cada versión deja la app igual que antes, porque los teléfonos se actualizan solos desde Releases.
- *Cómo se comprueba:* las pruebas de la app («Pruebas», con Robolectric) siguen en verde sin tocarlas. Las de la caza corren aquí con una
  red de mentira: desde las pruebas no se conecta ninguna cuenta. Desde la v1.307, también la app se compila y se prueba en las sesiones de
  Claude (con el SDK de Android, ver `CLAUDE.md`).
- Es la parte grande: varias versiones.

### 11.2 El programa del servidor

- *Qué:* `servidor/`, un programa de Java sin pantalla que usa `caza/`:
  - lee las cuentas y los grupos de un archivo, los mismos de «Cuentas y grupos» (`TusGrupos`);
  - guarda en archivos lo que el celular guarda en `Preferencias`;
  - escribe su registro en un archivo.
- *Cómo:*
  - sale como un solo archivo, `roidle-servidor.jar`. En la máquina corre como servicio del sistema (`systemd`): arranca al prenderla y
    vuelve solo si se cae;
  - con Java 17 y la memoria acotada, para que entre en el GB de la e2-micro;
  - las contraseñas del juego quedan solo en la máquina (decisión 18);
  - se actualiza como el celular: con un Release nuevo, baja el `.jar` y se reinicia (decisión 19).
- *Cómo se comprueba:*
  - aquí, con la red de mentira, las 4 cuentas cazando juntas, y la memoria que usan. Si no entra en 1 GB, hace falta una máquina de pago;
  - en vivo, Angel con una cuenta primero.
- *Comprobar en vivo:* que el juego acepta la conexión desde Google Cloud. El juego corre detrás de Cloudflare (`ConfigDelJuego`), y desde un
  centro de datos puede no ser igual que desde una casa.

### 11.3 El puente con Firebase

- *Qué:* Firebase Realtime Database entre el servidor y el celular.
- *Cómo:*
  - el servidor escribe el estado de sus cuentas, lo que hoy muestra la ficha: nivel, mapa, EXP/h, HP, peso, zeny y lo último del registro.
    Solo lo que cambió, como mucho cada 5 s por cuenta, y un latido cada minuto;
  - el celular escribe las órdenes: conectar, apagar, el mapa fijado, la config, jugar a mano. El servidor las lee al momento;
  - los dos entran con un usuario de Firebase de Angel (correo y contraseña de Firebase, no del juego). Las reglas de la base solo dejan leer
    y escribir a ese usuario;
  - por la API web de Firebase, con OkHttp (el que ya usa la app) y sin el SDK de Firebase: el APK no crece y la compilación no necesita el
    plugin de Google;
  - las contraseñas del juego no pasan por Firebase.
- *Cuánto cuesta:* el plan gratis de Firebase (Spark). Sus límites de la Realtime Database se revisan con lo que se escriba de verdad.
- *Cómo se comprueba:* con una base de mentira en las pruebas: lo que escribe el servidor llega igual al celular, y cada orden llega una vez.

### 11.4 El apartado en la app

- **«Dónde corre».** En «Cuentas y grupos», al tocar una cuenta, además de «Dónde juega»: Celular o Servidor. Sin servidor configurado no
  aparece.
- **«En el servidor»,** en Inicio:
  - las cuentas del servidor, cada una con su tarjeta como las del celular;
  - «Servidor: sin noticias hace 7 min» si falta el latido;
  - lo que tocas en sus fichas va como orden al servidor.
- **Las 4.** La app no deja poner una quinta, sumando el celular y el servidor, conectadas o durmiendo.
- **Los grupos.** Un grupo va entero en un lado. Mezclar un grupo entre el celular y el servidor queda para después.
- **Jugar a mano** una cuenta del servidor: el servidor la suelta (como hoy con «a mano») y la retoma al terminar.
- **La notificación:** «2 cuentas en la app · 2 en el servidor».
- *Cómo se comprueba:* «Pruebas» (pantallas, Robolectric).

### 11.5 Lo que hace Angel

1. **Google Cloud:** crear la cuenta. Pide una tarjeta aunque lo gratis no se cobre: conviene poner una alerta de presupuesto en 1 USD.
2. **La máquina** (Compute Engine › Crear instancia):
   - tipo **e2-micro**;
   - región **us-east1** (Carolina del Sur): de las tres gratis, la más cercana al juego, que es de Brasil;
   - disco **estándar** de 30 GB: el que viene marcado (equilibrado) no entra en lo gratis;
   - Debian o Ubuntu.
3. **Firebase,** con la misma cuenta de Google: un proyecto con Authentication (correo y contraseña, un solo usuario) y Realtime Database.
   Las reglas salen en la 11.3.
4. **Sin abrir puertos:** el servidor no recibe conexiones, solo las hace.

Lo gratis de Google Cloud incluye 1 GB al mes de datos de salida. Lo que el bot manda al juego es poco; se mide en la 11.2.

### Orden

11.1 (varias versiones) → 11.2 → 11.3 → 11.4. La 11.5 se puede hacer en cualquier momento, antes de probar la 11.2 en vivo.

---

## Orden recomendado

| Versión | Contenido |
|---|---|
| v1.185 | Fase 1: puntos 1, 2, 4, 6, 7 y 8 |
| v1.186 | Runas, pasos 1 y 2: leerlas, que cuenten, no vender las buenas |
| v1.187 | Cartas en el equipo y álbum contra build (2.2 y 1.3) |
| v1.188 | Jornada en el mapa y Elite (Fase 4.1 y 4.2) |
| v1.189 | Peso: qué pesa y almacén de la Kafra (1.5 y 5.1) |
| v1.190 | Piezas que solo caen de monstruos (2.3) y valor único (2.5) |
| Después | Bonos en los cálculos (1.11), Codex con HIT/FLEE (1.9), renacimiento, resortear runas, MVP |

---

## Decisiones que necesito de ti

1. **Runas:** ¿la app puede gastar 2.000.000 de zeny por resorteo? Recomiendo que no por ahora: solo leerlas y usarlas para elegir y
   no vender equipo. El resorteo, con interruptor apagado y para la pieza final.
2. **Cartas:** ¿encajo solo las cartas de la build en su pieza? Es irreversible sin el removedor. Recomiendo que sí, solo en la pieza
   definitiva de la fase.
3. **Álbum contra encajar:** las cartas de la build se encajan y las demás van al álbum. ¿De acuerdo?
4. ✓ v1.185, automático («el renacimiento automático está bien»); v1.239, con su build trascendida (fase 9) · **Renacimiento a 99:**
   ¿automático o con aviso? Recomiendo con aviso y tu OK.
5. ✓ v1.207 · **Almacén de la Kafra:** resuelto sin el bot del servidor (lo pediste con «Haz todos los arreglos»): la app guarda en
   lote en la Kafra lo que no se vende ni se usa. Se apaga en Bot › Lo que hace la app › «Guardar en el almacén de la Kafra».
6. ✓ v1.275, sí (Angel: «faltan las de la jornada, tablero entre otras») · **Misiones que el piloto toma solo** (pregunta de v1.214;
   en v1.215 no se tomó): ¿pone la Historia y los contratos del tablero en su cola sin que se lo pidas? Toma solo el Prólogo, la Historia,
   los contratos del Tablón que puede hacer (en sus cupos) y una misión de habilidad a la vez; se apaga en Lo que hace solo › «Hacer las
   misiones solas». La Jornada no se toma: avanza sola cazando y el juego la paga. v1.276 (Angel: «Sigue sin hacerlas»): también todas
   las de habilidad, las páginas del Álbum y, de relleno (cuando no hay otra cosa que cazar), la Jornada y los contratos que se repiten.
   v1.277 (Angel: «Las cartas deben ser aparte, no en misiones»): lo de relleno ya no espera a las cartas; ellas van después de las misiones.
7. **La quest de la Culinária** (Charles Orleans, Madeleine Chu y Chulsoo): para hacerla sola, la app necesita dónde está cada uno
   (mapa y coordenadas) y qué se contesta en cada diálogo. No viene en nada que la app pueda leer (v1.215).
8. **Reparar sola la pieza rota** (v1.218). Hoy la app la detecta, no se la pone y avisa. ¿Que vaya sola al NPC Conserto (o use el
   Consertar Arma de un Ferreiro del grupo) y pague? Recomiendo que sí, cuando se vea en vivo la primera pieza rota, para conocer el
   diálogo y el precio.
9. ✗ no (Angel, 18-dic: «No») · **El reset de habilidades gratis hasta el 10/01/2027** (juego 1.1.12, en el Hipnotizador, para todo
   personaje que ya existía el 11-dic). Sirve para rehacer las habilidades que no sirven con su arma (fase 3.2: KnightSkuner, Rapidez con
   Dos Manos Nv 6 y lanza). La app no lo hace sola (como dice la fase 3.2: nunca resetear sola). Si lo haces tú en el Hipnotizador, la
   app vuelve a gastar los puntos con el orden de su build. Después de esa fecha vuelve a costar 1.000.000 de zeny.
10. ✓ v1.279, sí (Angel: «Si») · **El Peco Peco en el Cruzado de lanza.** El Caballero de lanza ya lo aprende (Angel lo pidió). El
   Cruzado deja Flagelo del Demonio 5 y un nivel de Protección Divina para Montar Peco Peco 1 y Maestría de Caballería 5; Fe 10 se queda
   (la propuesta bajaba Fe a 9, −218 de HP; medido, Protección Divina 2 da lo mismo sin perder HP). Montado mata lo mismo de media y
   carga 1.000 más. KnightSkuner (Mandoble Acelerado 6) y un Cruzado que ya aprendió Flagelo necesitan el reset, a mano (decisión 9).
11. ✓ v1.294, sí (Angel: «Se supone que la app es para que todo se automatice») · **El pase, las cartas y el equipo de los otros
   grupos.** En la v1.292, mientras una cuenta iba con un grupo que no era el del autopiloto, eso esperaba (sus misiones y las del Eden sí
   se cazaban: las lleva su líder). Ahora la líder de cada grupo lo caza para todas las de su grupo, como el primero: las piezas de todas,
   el monstruo del pase que más de ellas necesitan y la carta que más rinde al grupo, con lo que rinde el grupo entero.
12. ✓ v1.293, sí (Angel: «compra primero el mineral») · **La Tienda de Campanas** (hasta el 10-ene; `ESTUDIO_DEL_JUEGO.md`, 1.1). Hoy la app gasta las Campanas en lo más barato de la
    Colección de Navidad, que no da atributos. ¿Cambio el orden? Primero los 5 Oridecon y los 5 Elunium de la Cuenta (1.500 Campanas
    por cuenta: 500 de cada uno, el único mineral que se compra), después las Galletas, y la Colección con lo que sobre. Recomiendo que
    sí, ya: cada canje de hoy en la Colección es mineral que no se compra.
13. **El cambio a la 2.ª clase** (`ESTUDIO_DEL_JUEGO.md`, 1.3). La app cambia en el nivel de clase 40 y deja 88 puntos de habilidad; las
    builds de dos clases piden de 94 a 98. ¿Que espere al 50 cuando la build pide más de 88? Recomiendo que sí: son unos 20 niveles de
    base más como 1.ª clase, a cambio de 10 niveles de habilidad durante el resto del juego, y el renacer no se atrasa. Le toca ya al
    Arquero y a la Acólita. v1.388: la oficial del Maestro de Taekwon ya espera al 50, porque su guía lo pide y en el 40 se quedaba sin una de
    sus cuatro patadas. La oficial del Vinculador de Almas también lo pide (para tener Viento Suave), pero sigue
    cambiando en el 40 (Angel, 27-dic: «No»).
14. **Las Monedas de MVP** (`ESTUDIO_DEL_JUEGO.md`, 2.3). ✓ v1.334 (Angel, 24-dic: «La número 6 me interesa»): la app las muestra y
    compra 2 por cuenta con Campanas. ✓ v1.335 (Angel: «que usen las monedas y seleccionen el mvp»): las usa sola y elige al MVP. Queda
    por decidir: ¿pagar 1.000.000 de zeny por revivir adentro cuando falta poco? Hoy nunca.
15. **Los boletos ya pagados** (`ESTUDIO_DEL_JUEGO.md`, 2.4). ✓ v1.334 los de la Plaza de EXP: los compra con Campanas y los usa. Queda
    el de la Torre del piso 10 (una subida más con los cuatro): ¿lo uso?
16. **Desconectar** (`ESTUDIO_DEL_JUEGO.md`, 2.1). ¿Que «Desconectar» mande a dormir (70 % de la EXP del mapa, hasta 4 h) en vez de
    sacar al personaje? Y cuando Android cierra la app, que no lo saque. Recomiendo que sí, con una opción para salir del todo.
17. **El Colmillo Sombrío y el Asalto** (v1.303). La app no los elige sola: el Colmillo Sombrío desde que el Asesino pasó 185 s escondido
    dando Colmillos de nivel 2, y el Asalto desde la v1.303. El bot del juego se esconde para ellos: desde la 1.1.18 elige para el Asalto el sitio donde el área pega a más monstruos, y su menú
    tiene «Colmillo Sombrío hasta el X % de SP». ¿Los pruebo en vivo con el Pícaro y el Asesino y, si rinden, que la app los ponga?
    Recomiendo que sí.
18. **Cómo llegan tus cuentas al servidor** (fase 11). Dos maneras:
    - a mano: copias tus cuentas con Cuentas › «Guardar tus cuentas» (v1.261) y las pegas en un archivo de la máquina;
    - cifradas por Firebase, con una clave que solo tienen tu celular y el servidor.

    Recomiendo la primera para empezar: las contraseñas solo están en tu celular y en tu máquina.
19. **Que el servidor se actualice solo** (fase 11.2). Necesita una llave de GitHub en la máquina, porque el repositorio es privado, y que el
    workflow que publica el APK publique también el `.jar`. Recomiendo que sí: si no, cada versión la subes tú a mano.
20. **«Ver en vivo», en vivo** (v1.348). Está probado con la página real del juego contra un servidor de mentira, no con el juego: ¿lo
    pruebas con una cuenta de prueba? Lo que hay que mirar: que entre al mapa, cuánto tarda la reentrada (unos segundos si el servidor
    acepta la misma sesión; si no, entra con la cuenta, más lento), que la caza siga igual después y qué ventanas del juego quedan vacías.
    Si algo no anda, «Copiar todo» trae la línea «Ver en vivo: …». Después se puede agregar: empezar a mirar a mitad de una Plaza o de la
    Torre sin Fin (hoy espera a que termine), varios personajes a la vez, una ventana flotante o, si en tu teléfono la app llegara a cerrarse
    mirando, la pantalla del juego en un proceso propio.
21. **«Pánico de Pistolero», sola** (v1.385). Hoy se enciende a mano en el Bot del juego: gasta 2 monedas, da 30 de esquiva y quita 30 de precisión. Medido con el rifle AGI/DES al 85, contra cuatro monstruos que
    pegan, bebe entre 40 % y 98 % menos Pociones Blancas matando lo mismo; al 99 baja de 2,8 a 0,1 por minuto contra Pinguicula, pero contra Cecil Damon mata un 7 % menos y contra Hell Apocalypse un 26 %. ¿Que
    la app la encienda en los mapas donde le ahorra pociones y la apague donde falla más? Recomiendo que sí.
22. ✗ no (Angel, 27-dic: «No») · **La Protección Lunar 1 del Maestro de Taekwon** (v1.388). Es el último punto de su guía oficial. Al nivel 1 dura 80 s y cuesta 70 de SP: pide 3.150 de SP por hora y él recupera unos 2.700, que son para
    sus patadas. Sin pociones de SP casi no se renueva; con pociones se lleva entre un quinto y casi la mitad del SP que gasta, según el mapa. A cambio baja el daño que recibe entre 0 y 48 %, según el mapa. Hoy se
    queda, como dice la guía. ¿Que la app la encienda solo donde le ahorra más en pociones de HP de lo que cuesta en SP? No: siempre, como en su guía.
