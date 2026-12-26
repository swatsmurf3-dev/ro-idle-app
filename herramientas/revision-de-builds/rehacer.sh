#!/usr/bin/env bash
# La revisión de las builds de la app con el motor del juego, otra vez: bash herramientas/revision-de-builds/rehacer.sh /tmp/cliente/wiki <carpeta de trabajo>
# IDS=una,otra: solo esas. SOLO=preparar|medir|equipo|resumen: solo ese paso (en ese orden; cada uno usa lo que dejó el anterior en la
# carpeta). Qué es cada cosa y las medidas aparte: LEEME.md. No cambia nada de la app. El motor es código bajado del sitio del juego: corre con
# los permisos de Node (solo lee, y escribe en la carpeta de trabajo).
set -euo pipefail
WIKI=$(realpath "$1"); W=$(mkdir -p "$2" && realpath "$2"); AQUI=$(cd "$(dirname "$0")" && pwd); RAIZ=$(cd "$AQUI/../.." && pwd)
toca() { [ -z "${SOLO:-}" ] || [ "$SOLO" = "$1" ]; }
mkdir -p "$W"/{builds,motor,cliente-nuevo,registro}
cp "$AQUI"/*.mjs "$W/"; cp -r "$AQUI/variantes" "$W/"

if toca preparar; then
  python3 -I "$AQUI/preparar.py" "$WIKI" "$W"
  cp "$RAIZ/herramientas/builds-calculadas/base.mjs" "$W/builds/"; echo '[]' > "$W/builds/builds-de-la-app.json"
  cp "$RAIZ/nucleo/src/main/resources/roidle/nucleo/juego.json" "$W/juego.json"
  cd "$RAIZ"; gradle ${GRADLE_OPCIONES:-} -p nucleo -q cpDelArnes; CP=$(cat nucleo/build/arnes-en-vivo.cp)
  java -cp "$CP" roidle.nucleo.ElegirEquipo volcar "$W/juego.json" "$W/builds.json"
  java -cp "$CP" roidle.nucleo.RevisarBuilds "$W/juego.json" todas "$W/sale-app.json"
fi

# Un programa en cuatro partes a la vez; si una falla, falla el paso.
partes() {
  local n=4 pids=() mal=0; [ -n "${IDS:-}" ] && n=1
  for i in $(seq 0 $((n - 1))); do (cd "$W" && node --permission --allow-fs-read='*' --allow-fs-write="$W/" "$1.mjs" "$i" $n "${IDS:-}" > "$W/registro/$1_$i.txt" 2>&1) & pids+=($!); done
  for p in "${pids[@]}"; do wait "$p" || mal=1; done
  cat "$W"/registro/"$1"_*.txt; return $mal
}
if toca medir; then PERFILES=1 partes medir; fi
if toca equipo; then partes equipo; fi
if toca resumen; then python3 -I "$AQUI/resumen.py" "$W" > "$W/resumen.txt"; echo "Listo: $W/resumen.txt"; fi
