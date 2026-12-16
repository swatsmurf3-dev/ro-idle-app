# Grupo percepcion-mental: informe

Dos builds nuevas (`"reemplaza": false`), una pareja que toca el dúo Percepción Mental:

| id | nombre |
|---|---|
| `bardo-njord` | Bardo — Percepción Mental (Poema de Bragi 10 y Ataque Musical 1) |
| `odalisca-njord` | Bailarina — Percepción Mental (Servicio para Ti 10 y Flecha Honda 1) |

Validador: `node validar.mjs salida/percepcion-mental.json` da **0 errores y 0 avisos**. Las partes trascendidas (Ministril y
Gitana) están en `herramientas/builds-trascendidas/salida/trascendidas.json`.

## Lo que dicen el juego y su motor del dúo

- Percepción Mental (BD_RICHMANKIM, id 307), nivel máximo 5: +22/29/36/43/50 % de EXP base y de clase de los monstruos de su
  área (9×9), no los jefes; 20 SP, 60 s. Desde la 1.0.12 cuenta para todo monstruo del área, también los que matan los demás
  del grupo; desde la 1.1.6 sigue después de la Ala de Mosca y la pareja sigue junto a quien lo planta.
- Requisito: Ritmo Acústico 3 (BD_SIEGFRIED), que pide Poema de Bragi 10 al Bardo y Beso de Diosa 10 a la Bailarina.
- En el motor (`motor.js`, el mismo del servidor) el dúo sale con el **nivel de quien lo toca** y la pareja recibe ese nivel:
  a la pareja solo se le pide ser del otro tipo de artista, del mismo lado, viva, con instrumento o látigo, saber el dúo (a
  cualquier nivel) y no estar ya en otro dúo. Por eso la Bailarina se queda en Percepción Mental 1.
- El dúo suena a la vez que las canciones y danzas solas de cada uno (solo no se repite la misma actuación ni dos dúos).
- El bot del juego tiene el perfil listo «Percepción Mental» (`banquete`) para el Bardo y el Ministril: el dúo con la
  Bailarina o la Gitana en el grupo y a su lado, y el Ataque Musical en el resto. A la Bailarina el juego le dice: «Con un
  Bardo o Ministril en el grupo, él toca el dueto y tú le sirves de pareja».

## Habilidades (49 puntos de 2ª clase cada una)

- **bardo-njord**: Lecciones de Música 10, Ataque Musical 1, Sutileza 1, Disonancia 3, Poema de Bragi 10, Ritmo Acústico 3,
  Percepción Mental 5, Manzanas de Idun 10, Asesino del Desierto 5, Una más 1. Orden: … Poema de Bragi 10 (clase 19) →
  Ritmo Acústico 3 (22) → Percepción Mental 1–5 (23–27) → Lecciones 10 → Idun 10 → Asesino 5 → Una más.
- **odalisca-njord**: Lecciones de Baile 10, Flecha Honda 1, Sutileza 1, Baile Feo 3, Beso de Diosa 10, Ritmo Acústico 3,
  Percepción Mental 1, Servicio para Ti 10, Ballet en Foco 9, Una más 1. Orden: … Beso de Diosa 10 (clase 19) → Ritmo
  Acústico 3 (22) → Percepción Mental 1 (23) → Servicio para Ti 10 (33) → Lecciones 10 → Ballet 9 → Una más.
- Las dos llegan al dúo en el nivel de clase 23: la pareja lo tiene a la vez.
- Una más 1 en las dos: desde la 1.1.13 el bot del juego la usa solo para renovar la última canción o danza a mitad de SP.
- Atributos y equipo: los de Full Bragi (`bardo-bragi`) y Full SP (`odalisca-sp`). El Bardo toma la fase «Aprendiz» (1–9) de
  la Bailarina para que el Arco Compuesto entre en el 10.

## Números (motor de combate actual)

Caza sola (`simularSustentado`, campo `hora`; Mejorar Concentración 10; la mejor flecha para cada monstruo; el ayudante toma
Poción Amarilla hasta el 62 y Blanca después, al 50 % del HP):

| nivel | objetivo | bardo-bragi | bardo-njord | odalisca-sp | odalisca-njord |
|---|---|---|---|---|---|
| 62 (clase 22) | Grand Orc | 862 | 836 (Lecciones 3) | 775 | 736 (Lecciones 3) |
| 85 (clase 45) | Kavach Icarus | 1.622 | 1.622 | 1.706 | 1.706 |
| 99 (clase 50) | Zakudam | 398 | 398 | 378 | 378 |

Los atributos de cada nivel, con el reparto de la app nivel por nivel (`SeguirBuild.siguienteAtributo`, el `atributosAl` de
`builds-trascendidas/numeros.mjs`): al 62, 1/28/26/38/66/1; al 85, 1/40/30/50/93/1 el Bardo y 1/52/30/50/86/1 la Bailarina.

(Los cálculos guardados de bardo-bragi y odalisca-sp son de un motor anterior y de otro reparto de puntos: 706/1.343/304 y 708/1.429/300.)

En grupo: lo que cambian las canciones y danzas de la pareja en los abates por hora de los aliados (calculadas de la app),
contra Full Bragi + Full SP:

| aliado | 85 | 99 |
|---|---|---|
| cacador-dex | 708 → 708 | 346 → 346 |
| cavaleiro-lanca | 709 → 707 | 569 → 570 |
| cavaleiro-agi | 262 → 262 | 204 → 204 |
| templario-crux | 164 → 163 | 251 → 250 |
| bruxo-jupitel | 930 → 930 | 709 → 709 |
| justiceiro-rifle-crit | 275 → 275 | 231 → 231 |

Efectos al 99: Asesino del Desierto 5 da +18 % de velocidad de ataque (el 10, +23 %); sin Tablatura Perfecta (FLEE +15); Ballet
en Foco 9, HIT +40 (el 10, +42). Con la EXP ×1,5 del dúo, el grupo gana un 49–50 % más de EXP por hora.

## El arquero: Percepción Mental o Tambor Ensordecedor (v1.254)

Percepción Mental no da daño: da EXP. El dúo que da daño es Tambor Ensordecedor 5 (ATQ de arma +150 y DEF +12 a todos menos a quien
lo empieza); se toca uno a la vez. Abates por hora en el mapa (2,4 s de búsqueda por abate) del Cazador de la app con Disparo Doble 10
(`cacador-dex`) con lo que tocan los dos:

| nivel | objetivo | solo | Full Bragi + Full SP | par PM (EXP ×1,5) | con Tambor 5 |
|---|---|---|---|---|---|
| 70 | Grand Orc | 396 | 529 (+34 %) | 529 (EXP +100 %) | 645 (+63 %) |
| 85 | Kavach Icarus | 587 | 708 (+21 %) | 708 (EXP +81 %) | 840 (+43 %) |
| 99 | Zakudam | 258 | 346 (+34 %) | 346 (EXP +101 %) | 454 (+76 %) |

- Lo que le sirve al Cazador: Servicio para Ti (+18–31 %: lo que lo frena es el SP del Disparo Doble) y Tambor Ensordecedor
  (+21–31 % solo); Beso de Diosa, 0–6 %. Poema de Bragi, Ballet en Foco, Manzanas de Idun y Tablatura Perfecta no le suben el daño;
  Asesino del Desierto no sirve con arco y Fraseo Armónico solo con armas de nivel 4 (sus arcos no lo son).
- Con Tambor mata un 19–31 % más (y saca ese tanto más de botín); con Percepción Mental gana un 14–26 % más de EXP por hora (al 85,
  708 × 1,5 = 1.062 contra 840), y el resto del grupo también.
- El de halcón (`cacador-falcao`): par PM +24–46 % de abates, con Tambor +48–60 %. El de trampas (`cacador-armadilha`): +34–67 % y
  +34–78 %. (Desde la v1.262, medidos con Mejorar Concentración 10, como el de DEX; en la v1.254 iban sin ella.)

No está medido en el juego.
