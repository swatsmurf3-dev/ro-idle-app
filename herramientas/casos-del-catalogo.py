"""Los casos de `CatalogoOficialV242Test` (v1.242): textos traducidos con `catalogo_oficial.py`, el algoritmo del cliente.

La prueba compara `CatalogoOficial.kt` (la traducción del juego en el teléfono) con esta herramienta, sobre el mismo catálogo:
`nucleo/src/main/resources/roidle/nucleo/catalogo-es.json`, el que pone `wiki-oficial.py` desde la copia del cliente. Si el catálogo
cambia, la prueba puede fallar en casos que ya no están: volver a armarlos con

    python3 -I herramientas/casos-del-catalogo.py

y correr la prueba. Salen textos exactos (algunos con espacios de más), modelos con huecos (números, nombres del catálogo y nombres
propios), segmentos, listas y lo que el juego deja tal cual (null). Siempre los mismos para el mismo catálogo (semilla fija).
"""
import json
import pathlib
import random
import re
import sys

RAIZ = pathlib.Path(__file__).resolve().parent.parent
sys.path.insert(0, str(RAIZ / "herramientas"))
import catalogo_oficial as co  # noqa: E402

CATALOGO = RAIZ / "nucleo/src/main/resources/roidle/nucleo/catalogo-es.json"
CASOS = RAIZ / "nucleo/src/test/resources/roidle/nucleo/catalogo-oficial-casos.json"


def main():
    cat = co.cargar(str(CATALOGO))
    crudo = json.loads(CATALOGO.read_text(encoding="utf-8"))
    azar = random.Random(242)
    exactos = list(crudo["exatos"].keys())
    nombres = [k for k in exactos if 3 <= len(k) <= 24 and re.match(r"^[A-ZÀ-Ý][\wÀ-ÿ' -]+$", k)]
    casos = []
    # Exactos, algunos con espacios de más.
    casos += azar.sample(exactos, 150)
    casos += ["  " + k.replace(" ", "   ", 1) + "  " for k in azar.sample(exactos, 30)]
    # Modelos con los huecos llenos: números, nombres del catálogo, nombres propios y cantidades.
    modelos = [m for m in crudo["modelos"] if isinstance(m.get("pt"), str) and "{" in m["pt"]]

    def llenar(_):
        r = azar.random()
        if r < 0.35:
            return str(azar.randint(1, 999))
        if r < 0.75:
            return azar.choice(nombres)
        if r < 0.9:
            return azar.choice(["Poring", "Lunatic", "Prontera", "Valkyrie Randgris", "Angel"])
        return azar.choice(["10%", "1.500", "+5"])

    casos += [re.sub(r"\{(\d+)\}", llenar, m["pt"]) for m in azar.sample(modelos, 260)]
    # Segmentos y listas.
    for _ in range(60):
        a, b, c = azar.sample(nombres, 3)
        casos.append(azar.choice([f"{a} · {b}", f"{a}: {b} (3)", f"{a} | {b} / {c}", f"2x {a}, 3x {b}, 1x {c}", f"{a}, {b}, {c}",
                                  f"5x {a}", f"{a} + {b} + {c}", f"[{a}] {b}"]))
    # Lo que el juego deja tal cual.
    casos += ["Isto não está no catálogo de jeito nenhum", "Poring", "123", "", "   ", "Zzzz Qqqq 12",
              "^ff0000Andarilho^000000 também seja uma boa arma,"]
    salida = [[t, cat.traducir(t)] for t in casos]
    CASOS.parent.mkdir(parents=True, exist_ok=True)
    CASOS.write_text(json.dumps(salida, ensure_ascii=False, indent=0) + "\n", encoding="utf-8")
    print(f"{len(salida)} casos ({sum(1 for _, r in salida if r is None)} sin traducción) en {CASOS.relative_to(RAIZ)}")


if __name__ == "__main__":
    main()
