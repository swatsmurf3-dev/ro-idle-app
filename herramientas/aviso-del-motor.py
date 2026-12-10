#!/usr/bin/env python3
"""Avisa con un issue del repositorio cuando el motor del juego es otro que el de la app.

Uso (lo corre el workflow «Copia del cliente del juego» después de copiar):
    python3 herramientas/aviso-del-motor.py CARPETA-NUEVA CARPETA-ANTERIOR

Lee la versión del motor de combate del juego de versao.json (la de CARPETA-NUEVA si hubo copia nueva; si no, la de
CARPETA-ANTERIOR) y la compara con la que tiene la app (clave «motor» de nucleo/src/main/resources/roidle/nucleo/juego.json).
  · Si es otra: abre un issue con lo que hay que correr para ponerla al día (o actualiza el que ya está abierto).
  · Si es la misma: cierra el issue abierto, si hay uno.
Con el motor cambian el balance de las habilidades por clase, los efectos de las piezas y cartas y las tablas de clase; sin
el aviso, la app seguía calculando con el de antes (v1.206: estuvo con el contenido 246 mientras el juego iba por el 265).
Necesita GITHUB_TOKEN (permiso issues: write) y GITHUB_REPOSITORY; sin ellos solo dice lo que haría.
"""
import json
import os
import pathlib
import sys
import urllib.request

TITULO = "El motor del juego cambió y la app sigue con el anterior"
RAIZ = pathlib.Path(__file__).resolve().parent.parent
JUEGO = RAIZ / "nucleo/src/main/resources/roidle/nucleo/juego.json"
PASOS = """```
git fetch origin cliente-del-juego && rm -rf /tmp/cliente && mkdir -p /tmp/cliente && git archive FETCH_HEAD | tar -x -C /tmp/cliente
python3 herramientas/wiki-oficial.py /tmp/cliente/wiki
python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json
python3 herramientas/pesos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz
gradle -p nucleo test
```"""


def version(carpeta):
    v = pathlib.Path(carpeta) / "versao.json"
    if not v.exists():
        return None
    m = json.loads(v.read_text(encoding="utf-8")).get("motor") or {}
    return (m.get("contenido"), m.get("rev")) if m.get("contenido") else None


def api(metodo, ruta, datos=None):
    req = urllib.request.Request(
        f"https://api.github.com/repos/{os.environ['GITHUB_REPOSITORY']}{ruta}", method=metodo,
        data=json.dumps(datos).encode("utf-8") if datos is not None else None,
        headers={"Authorization": f"Bearer {os.environ['GITHUB_TOKEN']}", "Accept": "application/vnd.github+json",
                 "X-GitHub-Api-Version": "2022-11-28", "User-Agent": "ro-idle-aviso-del-motor"})
    with urllib.request.urlopen(req, timeout=30) as r:
        cuerpo = r.read()
    return json.loads(cuerpo) if cuerpo else None


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    juego = version(sys.argv[1]) or version(sys.argv[2])
    if not juego:
        print("No hay versión del motor en la copia: nada que comparar.")
        return
    m = json.loads(JUEGO.read_text(encoding="utf-8")).get("motor") or {}
    app = (m.get("contenido"), m.get("rev"))
    atrasada = juego != app
    texto = (f"El juego va por el motor **contenido {juego[0]}, rev {juego[1]}** y la app tiene el **contenido {app[0]}, rev {app[1]}** "
             "(`juego.json`, clave `motor`). Con el motor cambian el balance de cada habilidad por clase, los efectos de las piezas "
             "y cartas y las tablas de clase: hasta ponerla al día, la app calcula el daño con los números de antes.\n\n"
             "Para ponerla al día (y después revisar las pruebas que fijan números del balance, la sección en `ESPECIFICACION.md` y la versión):\n\n"
             f"{PASOS}\n\nEste aviso lo abre y lo cierra solo el workflow «Copia del cliente del juego» (`herramientas/aviso-del-motor.py`).")
    print(f"Motor del juego {juego}, de la app {app}: {'atrasada' if atrasada else 'al día'}.")
    if not os.environ.get("GITHUB_TOKEN") or not os.environ.get("GITHUB_REPOSITORY"):
        print("Sin GITHUB_TOKEN/GITHUB_REPOSITORY: no toco los issues.")
        return
    abiertos = [i for i in api("GET", "/issues?state=open&per_page=100") or []
                if i.get("title") == TITULO and "pull_request" not in i]
    if atrasada:
        if abiertos:
            if abiertos[0].get("body") != texto:
                api("PATCH", f"/issues/{abiertos[0]['number']}", {"body": texto})
                print(f"Actualicé el issue #{abiertos[0]['number']}.")
        else:
            nuevo = api("POST", "/issues", {"title": TITULO, "body": texto})
            print(f"Abrí el issue #{nuevo['number']}.")
    else:
        for i in abiertos:
            api("POST", f"/issues/{i['number']}/comments", {"body": f"La app ya tiene el motor del juego (contenido {app[0]}, rev {app[1]}). Lo cierro."})
            api("PATCH", f"/issues/{i['number']}", {"state": "closed", "state_reason": "completed"})
            print(f"Cerré el issue #{i['number']}.")


if __name__ == "__main__":
    main()
