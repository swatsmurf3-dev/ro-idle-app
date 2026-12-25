#!/usr/bin/env bash
# El equipo medido de cada build (v1.350), otra vez: bash herramientas/equipo-medido/rehacer.sh /tmp/cliente/wiki <carpeta de trabajo vacía>
# Hace falta cuando cambian los objetos, los drops, el balance o las guías. Unos 45 minutos con 4 núcleos (GRADLE_OPCIONES: lo que haya que
# pasarle a gradle). Solo algunas: IDS=cavaleiro-lanca,ninja-magico (las demás quedan como estaban). El motor es código bajado del sitio del juego: corre con los permisos de Node (solo lee, y escribe en la carpeta de trabajo).
# Después: gradle -p nucleo tiersDeBuilds, y las pruebas.
set -euo pipefail
WIKI=$(realpath "$1"); W=$(mkdir -p "$2" && realpath "$2"); AQUI=$(cd "$(dirname "$0")" && pwd); RAIZ=$(cd "$AQUI/../.." && pwd)
JUEGO="$RAIZ/nucleo/src/main/resources/roidle/nucleo/juego.json"
mkdir -p "$W"/{builds,motor,cliente-nuevo,medido,elegido}
zcat "$WIKI/motor.js.gz" > "$W/motor/motor.mjs"
for f in builds classes itens mapas monstros motor-dados skills tabelas; do
  if [ -f "$WIKI/$f.json.gz" ]; then zcat "$WIKI/$f.json.gz" > "$W/cliente-nuevo/$f.json"; else cp "$WIKI/$f.json" "$W/cliente-nuevo/"; fi
done
cp "$RAIZ/herramientas/builds-calculadas/base.mjs" "$W/builds/"; echo '[]' > "$W/builds/builds-de-la-app.json"
cp "$AQUI/medir.mjs" "$W/"; cp "$JUEGO" "$W/juego.json"
cd "$RAIZ"; gradle ${GRADLE_OPCIONES:-} -p nucleo -q cpDelArnes; CP=$(cat nucleo/build/arnes-en-vivo.cp)
java -cp "$CP" roidle.nucleo.ElegirEquipo volcar "$JUEGO" "$W/builds.json"
# Dos medidas por nivel: con lo de monstruos comunes (2) y también con lo de los mini jefes y la Guarida (3, v1.363: los conjuntos enteros de
# Goibne y de la Bendición de Odín). candidatos.py pone delante lo de los mini jefes que quedó en lo mejor y detrás lo de los comunes.
for fuentes in 2 3; do
  for nivel in 95 60; do
    for i in $([ -n "${IDS:-}" ] && echo 0 || echo 0 1 2 3); do
      (cd "$W" && node --permission --allow-fs-read='*' --allow-fs-write="$W/" medir.mjs $i 4 $nivel $fuentes "${IDS:-}" "${MS:-240000}" > "$W/medido/t${fuentes}_${nivel}_$i.txt") &
    done; wait
  done
done
mv "$W"/[cj]_*.json "$W/medido/"
python3 -I "$AQUI/candidatos.py" "$W/medido" "$W/candidatos.json"
for i in 0 1 2 3; do java -Dstdout.encoding=UTF-8 -Xmx2g -cp "$CP" roidle.nucleo.ElegirEquipo elegir "$W/candidatos.json" "$W/elegido/e$i.json" $i 4 > "$W/elegido/t$i.txt" & done; wait
sort "$W"/elegido/t?.txt
python3 -I "$AQUI/candidatos.py" ${IDS:+--sumar} --juntar "$W"/elegido/e?.json
