#!/usr/bin/env python3
"""Agrega a nucleo/src/main/resources/roidle/nucleo/juego.json el cambio de clase de cada clase del juego (juego.json › clases).

Uso:
    python3 herramientas/clases-del-juego.py RUTA/classes.json

classes.json viene con el cliente web del juego (la enciclopedia: «Evoluções e troca de classe»). Por clase se guarda lo
que necesita el cambio de clase automático: el id (como en las builds: Swordman, Knight…), el número de clase del
juego (job), el nombre en portugués, de qué clase sale y a cuáles va, y su troca: nivel de clase y de base que pide, si
hay que gastar todos los puntos de habilidad, el Mestre (nombre, nombre dentro del juego, mapa y posición) y la prueba
(id de la misión, título y lo que pide). Se puede correr las veces que haga falta (reemplaza la lista).
"""
import json
import pathlib
import sys

if len(sys.argv) != 2:
    sys.exit(__doc__)
destino = pathlib.Path(__file__).resolve().parent.parent / "nucleo/src/main/resources/roidle/nucleo/juego.json"
juego = json.loads(destino.read_text(encoding="utf-8"))
origen = json.loads(pathlib.Path(sys.argv[1]).read_text(encoding="utf-8"))

clases = []
for c in origen.get("classes", []):
    t = c.get("troca") or None
    troca = None
    if t:
        m = t.get("mestre") or {}
        p = t.get("prova") or {}
        troca = {
            "nivelClasse": t.get("nivelClasse"), "nivelBase": t.get("nivelBase"), "pontosGastos": bool(t.get("pontosGastos")),
            "mestre": {"nome": m.get("nome"), "nomeNoJogo": m.get("nomeNoJogo"), "mapa": m.get("mapa"), "x": m.get("x"), "y": m.get("y")},
            "prova": {"missao": p.get("missao"), "titulo": p.get("titulo"), "pede": p.get("pede") or []} if p else None,
        }
    clases.append({"id": c["id"], "job": c.get("job"), "nome": c.get("nome"), "de": c.get("de") or [], "para": c.get("para") or [], "troca": troca})

juego["clases"] = clases
destino.write_text(json.dumps(juego, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
con = [c["id"] for c in clases if c["troca"]]
print(f"Clases: {len(clases)} ({len(con)} con cambio de clase).")
