# Para retomar en otra sesión (2-ene-2027)

Sube a la sesión nueva este zip (o el de tu repositorio, que es lo más fiel) y di: «Lee CONTINUAR.md y sigue».
Lee también CLAUDE.md y las últimas secciones de ESPECIFICACION.md.

## Objetivo
«RO Control» (`app/src/main/java/roidle/app/ControlRemotoActivity.kt`): desde un celular, leer y manejar el juego abierto en Chrome
en el otro equipo (depuración inalámbrica), con el motor de `nucleo/` decidiendo.

## Hecho
- Motor y datos al contenido 296.
- «Ver personaje y config»: recomendación de puntos y habilidad (`MiradaDeTablet.recomendacion`).
- «Mapa según tu nivel» y «Mapas automáticos» (`MapaSegunNivel`).
- «Sugerencia del motor»: monstruos, poción de HP y habilidades de ataque (`SugerenciaDelBot`).
- Ya estaba: config, monstruos, habilidades, orden, viajar, repartir atributos y habilidades (`ClicksEnElBot`).

## Estado
- Angel confirmó el 2-ene que las pruebas pasaron con una entrega anterior a la parte de habilidades de la sugerencia.
- No consta que se haya probado contra el juego: viajar y sugerencia (el cliente no pide confirmar tras «Ir»).

- Mapas y sugerencia calculan con equipo, atributos y habilidades reales (`MiradaDeTablet.real`).

## Apertura de ventanas (2-ene-2027)
- Fallaba abrir Estado y Habilidades. Causa probable: `POR_SELECTOR` aceptaba botones ocultos o tapados y `abrir` no
  llegaba a tocar «Menu».
- Arreglo en `ControlRemotoActivity.kt`: para tocar, el botón debe estar visible, recibir el toque y estar quieto;
  `abrir` reintenta una vez y dice en qué paso falló.
- Probado solo el script, en un navegador con un menú simulado. Sin compilar ni probar contra el juego.
- «Viajar» también comprueba que la ventana de caza abrió y reintenta una vez.
- Con la copia del cliente: en vertical el menú se abre con `.tm-fab` (la app solo tocaba `.tm-toggle`). Ya toca el que
  esté a la vista y, si hace falta, «Mais» (`.tm-mais`).
- Antes de abrir otra ventana (o la de caza) cierra las que estén encima con su X (`.ri-close`).
- Si algo tapa «Menu» o «Caçar», el mensaje dice qué ventana y sus botones.
- «Viajar»: si la tarjeta no trae «Ir», usa `.hm-btn-go` (el selector anterior podía tocar la estrella de favorito) y
  comprueba que la ventana se cerró.
- Funciones grabadas: ahora anotan el botón (no su icono) y al repetirlas solo tocan lo visible y sin tapar. Conviene
  grabarlas de nuevo.
- Por probar: «Repartir atributos» y «Repartir habilidades» con las ventanas cerradas.

## Falta
1. Probar en el juego y corregir los toques que fallen.
2. Orden de las habilidades y condiciones por habilidad.
3. SP, sentarse y recoger en la sugerencia.
4. Equipo, compras y refino.
5. Comprobar en el juego que mapas y sugerencia leen el equipo real (ya programado; sin equipo leído usan el ideal).
6. Revisar las notas de parche y el código nuevo del motor (la app se marcó como adaptada al 296 sin revisar reglas).

## Ojo
- El zip no trae `nucleo/src/main/resources/roidle/nucleo/tiers-de-builds.json` para no pisar el recalculado en GitHub: **no lo borres**.
  Si cambian los datos del motor: Actions › «Recalcular tiers».
- El porcentaje de la poción (50/70) es regla fija de la app, no del motor.
- En el entorno de Claude no hay SDK de Android ni Maven: solo se compila `nucleo` (kotlinc + org.json); la app la compila GitHub.

## Revisión parcial del juego (2-ene-2027)
- Los 51 selectores que usan los clicks aparecen en el cliente 2.0.0-20270101143301 (solo que existen, no que se comporten igual).
- Sin modelar: nerf 1.3.0 a la Fúria del Mestre Taekwon (contra monstruos comunes crece con el nivel de clase: 0 hasta 20, 30 % al 30,
  60 % al 40, 90 % al 50). La app probablemente sobrestima su daño (`PatadasDeTaekwon.iraPct`).
- Las notas 1.2.9 a 1.3.0 se leyeron solo en parte.
