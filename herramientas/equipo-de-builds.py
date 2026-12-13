#!/usr/bin/env python3
"""Agrega a nucleo/src/main/resources/roidle/nucleo/juego.json el equipo completo de las builds oficiales del juego.

Uso:
    python3 herramientas/equipo-de-builds.py CARPETA

CARPETA trae los JSON que sirve el propio juego en https://play.roclassicidle.com.br/ragidle/wiki/ (builds.json e
itens.json). Las builds oficiales (27, una o dos por clase) dicen, por fase (Inicio, Medio y Final, con sus niveles), qué
va en cada ranura: arma, munición, casco de arriba, del medio y de abajo, armadura, escudo, capa, calzado y los dos
accesorios, con alternativas, y qué carta va en cada ranura. La app asocia cada una de sus builds a la oficial de su
clase y completa con eso lo que les faltaba (las de la app solo traían algunas piezas sueltas por fase).

Guarda:
  · buildsOficiales: [{id, classe, nome, fases: [{nome, de, ate, equipo: [[ranura, objeto, [alternativas], porqué]],
    cartas: [[ranura, carta, porqué]]}]}] con los textos traducidos al español;
  · el bono de cada objeto que la wiki lista (índice 10 de cada objeto: {"des": 2}, {"sor": 2, "mdef": 5}…), tal cual lo da el
    juego. Los que la wiki no lista (el equipo del Éden y del Valhalla, que pone eden-del-motor.py con los datos del motor) quedan
    como están: antes se les borraba el bono (v1.219).
Se puede correr las veces que haga falta.
"""
import json
import pathlib
import re
import sys

sys.path.insert(0, str(pathlib.Path(__file__).parent))
from traductor import traducir  # noqa: E402

if len(sys.argv) != 2:
    sys.exit(__doc__)
carpeta = pathlib.Path(sys.argv[1])
destino = pathlib.Path(__file__).resolve().parent.parent / "nucleo/src/main/resources/roidle/nucleo/juego.json"
juego = json.loads(destino.read_text(encoding="utf-8"))

builds = json.loads((carpeta / "builds.json").read_text(encoding="utf-8"))["builds"]
itens = {x["id"]: x for x in json.loads((carpeta / "itens.json").read_text(encoding="utf-8"))["itens"]}
objetos = juego["objetos"]
por_id = {o[0]: o for o in objetos}

RANURAS = {"arma", "municao", "topo", "meio", "baixo", "armadura", "escudo", "capa", "calcado", "acessorio"}

# Lo que el traductor general deja en portugués o con otro trato en estos textos cortos (de tú, como la app).
AJUSTES = [
    (r"\bencaixes\b", "ranuras"), (r"\bEncaixes\b", "Ranuras"), (r"\bencaixe\b", "ranura"), (r"\bEncaixe\b", "Ranura"),
    (r"\bcomezo\b", "comienzo"), (r"\bMucho acerto\b", "Mucha precisión"), (r"\bacerto\b", "precisión"),
    (r"\bótimo\b", "excelente"), (r"Un poco de defensa a más", "Un poco más de defensa"), (r" a más\b", " extra"),
    (r"\bmelhores\b", "mejores"), (r"\bmelhor\b", "mejor"), (r"\bdeixa\b", "deja"), (r"\bsofrem\b", "sufren"),
    (r"\ba efectos ruins\b", "efectos malos"), (r"\bruins\b", "malos"), (r"\bmás una\b", "otra"), (r"\bcoloque otra carta de STR nele\b", "ponle otra carta de STR"),
    (r"\bnele\b", "en él"), (r"\bhasta el fim\b", "hasta el final"), (r"\bfim\b", "final"), (r"\bmaioria\b", "mayoría"),
    (r"\bsaindo\b", "saliendo"), (r"\bSe achar un\b", "Si encuentras un"), (r"\brende\b", "rinde"), (r"\bbaixa\b", "baja"),
    (r"\bse caer\b", "si cae"), (r"\bSe caer\b", "Si cae"), (r"\bsi cae un\b", "si cae uno"), (r"\bse usar\b", "si usas"),
    (r"\bpara el Bot aguantar el día intero\b", "para que el Bot aguante el día entero"), (r"\baguenta\b", "aguanta"),
    (r"\baguentar\b", "aguantar"), (r"\bbatem\b", "pegan"), (r"\bbate más\b", "pega más"), (r"\bMantém\b", "Mantiene"),
    (r"\bcresce junto con usted\b", "crece contigo"), (r"\bcresce\b", "crece"), (r"\bintero\b", "entero"),
    (r"\bSandália\b", "Sandalia"), (r"\bDefende\b", "Defiende"), (r"\bde gracia\b", "gratis"), (r"\blevado\b", "recibido"),
    (r"\bRobos\b", "Robots"), (r"\bla Bosque\b", "el Bosque"), (r"\bel Meseta\b", "la Meseta"), (r"\bel Alcantarilla\b", "la Alcantarilla"),
    (r"\bla Pasaje\b", "el Pasaje"), (r"\bde la arma\b", "del arma"), (r"\bla arma\b", "el arma"), (r"\bla la distancia\b", "a distancia"),
    (r"\bque hace usted errar\b", "que te hace fallar"), (r"\bque usted lleva\b", "que recibes"), (r"\bcon usted\b", "contigo"),
    (r"\bpara usted\b", "para ti"), (r"\busted muere menos\b", "mueres menos"), (r"\bque usted tenga\b", "que tengas"),
    (r"\bdónde usted caza\b", "donde cazas"), (r"\bdónde usted va cazar\b", "donde vas a cazar"), (r"\bpuede causar en usted\b", "puede causarte"),
    (r"\bdónde\b", "donde"), (r"\bSigue sendo\b", "Sigue siendo"), (r"\bvalendo\b", "valiendo"),
    (r"\bCompre cuando sobrar zeny\b", "Cómpralo cuando te sobre zeny"), (r"\bun topo de INT\b", "un casco de arriba de INT"),
    (r"\bdobra\b", "duplica"), (r"\bda para usar escudo\b", "permite usar escudo"), (r"\bél cabe\b", "sí cabe"), (r"\btira un poco\b", "quita un poco"),
    (r"\bvira a su\b", "se vuelve tu"), (r"\bBien menos\b", "Mucho menos"), (r"\bCambie\b", "Cambia"), (r"\bcambie\b", "cambia"),
    (r"\bUse dos\b", "Usa dos"), (r"\bUse\b", "Usa"), (r"\buse\b", "usa"), (r"\bColoque\b", "Pon"), (r"\bContinue\b", "Sigue"),
    (r"\bConfira\b", "Revisa"), (r"\bél da INT\b", "da INT"), (r"\bél acepta\b", "acepta"), (r"\bes rara: si cae, excelente\b", "es rara: si cae, mejor"),
    (r"\bdonde usted va upar\b", "donde vas a subir de nivel"), (r"\bque usted caza\b", "que cazas"), (r"\bque usted gana\b", "que ganas"),
    (r"\bmientras usted chuta\b", "mientras pateas"), (r"\bsi no caer, siga sin ella\b", "si no cae, sigue sin ella"),
    (r"\bque usted compra\b", "que compras"), (r"\bque usted usa\b", "que usas"), (r"\bUsted ya tiene de la misión\b", "Ya lo tienes de la misión"),
    (r"\bfácil de achar\b", "fácil de conseguir"), (r"\btopo\b", "casco de arriba"), (r"\bSolo se cambiar\b", "Solo si cambias"),
    (r"\bManteña a\b", "Mantén el"), (r"\bManteña el\b", "Mantén el"), (r"\bManteña\b", "Mantén"), (r"\bEl ranura\b", "La ranura"),
    (r"\bel ranura\b", "la ranura"), (r"\bun ranura\b", "una ranura"), (r"\bMismo gafas\b", "Las mismas gafas"), (r"\bsofre\b", "sufre"),
    (r"\btrava sus skills\b", "bloquea tus habilidades"), (r"\bskills\b", "habilidades"), (r"\bque tenga\b", "que tengas"),
    # v1.219: los textos de la wiki de diciembre («La misma del Início», «las mesmas»).
    (r"\bInício\b", "Inicio"), (r"\bmesmas\b", "mismas"), (r"\bmesmos\b", "mismos"), (r"\bcomezando\b", "empezando"),
    (r"\bLanzamiento Rápida\b", "Lanzamiento Rápido"), (r"\bAsesino cruz\b", "Asesino Cruz"), (r"\bestá en su ruta\b", "está en tu ruta"),
]


def ajustar(t):
    for a, b in AJUSTES:
        t = re.sub(a, b, t)
    return t


def es(t):
    return ajustar(traducir(t or ""))


FASES = {"Início": "Inicio", "Meio": "Medio", "Fim": "Final"}

faltan = set()
oficiales = []
for b in builds:
    fases = []
    for f in b["fases"]:
        equipo = []
        for e in f.get("equipamento") or []:
            if e["slot"] not in RANURAS:
                sys.exit(f"Ranura desconocida en {b['id']}: {e['slot']}")
            ids = [e["item"]] + list(e.get("alternativas") or [])
            faltan.update(i for i in ids if i not in por_id)
            equipo.append([e["slot"], e["item"], list(e.get("alternativas") or []), es(e.get("porque"))])
        cartas = []
        for c in f.get("cartas") or []:
            faltan.update([c["item"]] if c["item"] not in por_id else [])
            cartas.append([c["slot"], c["item"], es(c.get("porque"))])
        de, ate = f["niveis"]
        fases.append({"nome": FASES.get(f["nome"], es(f["nome"])), "de": de, "ate": ate, "equipo": equipo, "cartas": cartas})
    oficiales.append({"id": b["id"], "classe": b["classe"], "nome": es(b["nome"]), "fases": fases})

if faltan:
    print(f"Aviso: {len(faltan)} objetos de las builds no están en juego.json: {sorted(faltan)[:20]}")

# El bono de cada objeto (índice 10). Los objetos van como arreglos posicionales: se rellenan los índices que falten.
# Solo el de los objetos que la wiki lista: los demás (el Éden y el Valhalla, del motor) se dejan como están (v1.219).
con_bono = 0
for o in objetos:
    if o[0] not in itens:
        continue
    bono = (itens.get(o[0]) or {}).get("bonus") or {}
    bono = {k: int(v) for k, v in bono.items() if isinstance(v, (int, float)) and v != 0}
    while len(o) < 10:
        o.append(0 if len(o) in (5, 8, 9) else None)
    if len(o) == 10:
        o.append(bono or None)
    else:
        o[10] = bono or None
    if bono:
        con_bono += 1

juego["buildsOficiales"] = oficiales
destino.write_text(json.dumps(juego, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
piezas = sum(len(f["equipo"]) for b in oficiales for f in b["fases"])
print(f"Builds oficiales: {len(oficiales)} ({piezas} piezas por fase y ranura). Objetos con bono: {con_bono}.")
