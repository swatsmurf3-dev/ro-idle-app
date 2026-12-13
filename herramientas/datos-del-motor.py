#!/usr/bin/env python3
"""Agrega a nucleo/src/main/resources/roidle/nucleo/juego.json lo que la wiki no publica y el motor del juego sí (v1.188).

Uso:
    python3 herramientas/datos-del-motor.py RUTA/motor-dados.json [CARPETA_GAT] [RUTA/tabelas.json]

motor-dados.json es la calculadora del propio juego (https://play.roclassicidle.com.br/ragidle/wiki/motor-dados.json, el
mismo motor que usa su servidor; la copia del cliente lo guarda en wiki/motor-dados.json.gz). Acepta los archivos con o sin .gz.
De ahí salen:
  · clasesMotor: por clase (Novice, Priest, High_Priest…), el nivel de clase máximo, si es transclase, el bono de
    atributos de cada nivel de clase (la tabla clásica: el ejemplo de la guía «Como funciona o dano» —Espadachim de
    nivel de clase 10: golpe 46, crítico 115, acierto 83 %— sale exacto con ella), la EXP de cada nivel de clase y el
    HP y el SP base de cada nivel de base (sin VIT ni INT; la transclase suma su 25 % aparte).
  · objetos[i][11]: lo que suma cada pieza y cada carta puesta, ya leído de su script por el motor (atributos, ATK y
    MATK, % contra raza, tamaño, elemento y clase del monstruo, reducciones, HP/SP, HIT, FLEE, crítico, velocidad,
    lanzamiento, % por habilidad, EXP extra por raza…). Solo los efectos que el motor da por «aceito»; los que dependen
    del refino o del arma quedan fuera (los marca «ef?»).
  · mapas[k].pc: casillas pisables del mapa (de su .gat, el mismo archivo que baja el cliente de
    assets.roclassicidle.com.br/data/<mapa>.gat), para saber cuántos monstruos quedan cerca en una habilidad de área.
    Solo si se pasa CARPETA_GAT con los .gat.
  · monstruosMotor (v1.217): por monstruo, la animación de su golpe (pega cada la mayor entre su espera y esto), la parte de su
    esquiva que cuenta (0,8 en casi la mitad), el corte del daño que te hace (0,15 en los Acidus…) y lo que cambia en algunos
    mapas (HP, corte y esquiva).
  · motor: la versión del motor de donde salió todo (contenido y rev), para saber con qué versión del juego calcula la app.
  · expBaseTrans: la EXP de cada nivel de base de la transclase, de la tabla oficial de la wiki (tabelas.json, curvaDeExp.transclasse):
    desde el 50 pide 4 veces la curva original (la normal, el doble). Solo si se pasa tabelas.json.
Se puede correr las veces que haga falta (reemplaza lo suyo).
"""
import gzip
import json
import pathlib
import struct
import sys

if len(sys.argv) not in (2, 3, 4):
    sys.exit(__doc__)


def leer_json(ruta):
    datos = pathlib.Path(ruta).read_bytes()
    return json.loads(gzip.decompress(datos) if datos[:2] == b"\x1f\x8b" else datos)


motor = leer_json(sys.argv[1])
carpeta_gat = pathlib.Path(sys.argv[2]) if len(sys.argv) >= 3 and sys.argv[2] else None
tabelas = leer_json(sys.argv[3]) if len(sys.argv) == 4 else None
destino = pathlib.Path(__file__).resolve().parent.parent / "nucleo/src/main/resources/roidle/nucleo/juego.json"
juego = json.loads(destino.read_text(encoding="utf-8"))

ATRIB = ["str", "agi", "vit", "int", "dex", "luk"]
ELEM = {"Neutral": 0, "Water": 1, "Earth": 2, "Fire": 3, "Wind": 4, "Poison": 5, "Holy": 6, "Dark": 7, "Shadow": 7, "Ghost": 8, "Undead": 9}
TAM = {"Small": 0, "Medium": 1, "Large": 2}
TRANS_SEGUNDA = {"Lord_Knight", "High_Priest", "High_Wizard", "Whitesmith", "Sniper", "Assassin_Cross", "Paladin", "Champion",
                 "Professor", "Stalker", "Creator", "Clown", "Gypsy"}

# ── Clases ──────────────────────────────────────────────────────────────────────────────────────────────
clases = {}
for j in motor["tabelas"]["jobs"]["jobs"]:
    nombre = j["nome"]
    maximo = int(j.get("nivelClasseMaximo") or 50)
    bono = []
    for x in j.get("bonusPorNivel") or []:
        for k, v in (x.get("ganhos") or {}).items():
            i = ATRIB.index(k.lower())
            bono.append([int(x["nivel"]), i, int(v)])
    bono.sort()
    exp_clase = [int(v) for v in (j.get("expClasse") or {}).get("valores", [])][: max(0, maximo - 1)]
    hp = [int(v) for v in (j.get("hpBase") or {}).get("valores", [])][:99]
    sp = [int(v) for v in (j.get("spBase") or {}).get("valores", [])][:99]
    clases[nombre] = {"max": maximo, "trans": 1 if nombre.endswith("_High") or nombre in TRANS_SEGUNDA else 0,
                      "bono": bono, "expC": exp_clase, "hp": hp, "sp": sp}
juego["clasesMotor"] = clases


# ── Efectos de equipo y cartas ──────────────────────────────────────────────────────────────────────────
def numero(d):
    for k in ("bonus", "valor", "reducao", "porcentagem", "milesimos"):
        if isinstance(d.get(k), (int, float)):
            return d[k]
    return 0


def tabla(lista, clave, conv=lambda x: x):
    out = {}
    for d in lista or []:
        if not isinstance(d, dict) or d.get(clave) is None:
            continue
        k = conv(d[clave])
        if k is None:
            continue
        out[str(k)] = out.get(str(k), 0) + numero(d)
    return {k: v for k, v in out.items() if v}


def efectos(e):
    ef = {}
    a = e.get("atributos") or {}
    s = [int(a.get(k, 0) or 0) for k in ATRIB]
    if any(s):
        ef["a"] = s
    simples = {
        "eatk": "atk", "ematk": "matk", "atkEmPorcento": "atk%", "matkEmPorcento": "matk%", "maxHp": "hp", "maxHpEmPorcento": "hp%",
        "maxSp": "sp", "maxSpEmPorcento": "sp%", "def": "def", "mdef": "mdef", "hit": "hit", "flee": "flee",
        "taxaDeAspdDeItem": "aspd%", "aspdAddDeItem": "aspd", "taxaDeConjuracaoDeItem": "cast%", "atrasoDeHabilidadeDeItem": "delay%",
        "taxaDeUsoDeSp": "spUso%", "danoDeCriticoEmPorcento": "critDano%", "danoADistanciaEmPorcento": "dist%",
        "danoCorpoACorpoEmPorcento": "melee%", "regenDeHpEmPorcento": "regenHp%", "regenDeSpEmPorcento": "regenSp%",
        "curaEmPorcento": "cura%", "reducaoDeDanoADistancia": "rdist", "atkDeArma": "atkArma", "raioDeSplash": "splash",
    }
    for k, n in simples.items():
        v = e.get(k)
        if isinstance(v, (int, float)) and v:
            ef[n] = v
    if e.get("criEmMilesimos"):
        ef["crit"] = e["criEmMilesimos"] / 10
    if e.get("flee2EmMilesimos"):
        ef["fleeP"] = e["flee2EmMilesimos"] / 10
    if e.get("semCorrecaoDeTamanho"):
        ef["sinTam"] = 1
    if e.get("elementoDeAtaque") in ELEM:
        ef["elemAtk"] = ELEM[e["elementoDeAtaque"]]
    for k, n, clave, conv in (
        ("bonusPorRacaDoAlvo", "raza", "raca", lambda x: x),
        ("bonusPorTamanhoDoAlvo", "tam", "tamanho", lambda x: TAM.get(x)),
        ("bonusPorElementoDoAlvo", "elem", "elemento", lambda x: ELEM.get(x)),
        ("bonusPorClasseDoAlvo", "cls", "classe", lambda x: x),
        ("bonusMagicoPorRacaDoAlvo", "mraza", "raca", lambda x: x),
        ("reducaoPorRacaDoAtacante", "rraza", "raca", lambda x: x),
        ("reducaoPorTamanhoDoAtacante", "rtam", "tamanho", lambda x: TAM.get(x)),
        ("reducaoPorElementoDoGolpe", "relem", "elemento", lambda x: ELEM.get(x)),
        ("reducaoPorClasseDoAtacante", "rcls", "classe", lambda x: x),
        ("danoPorHabilidade", "hab", "habilidade", lambda x: x),
        ("expExtraPorRacaDoAlvo", "expRaza", "raca", lambda x: x),
        ("ignorarDefesaPorRaca", "ignDefRaza", "raca", lambda x: x),
        ("ignorarDefesaPorClasse", "ignDefCls", "classe", lambda x: x),
        ("criticoExtraPorRacaDoAlvo", "critRaza", "raca", lambda x: x),
    ):
        t = tabla(e.get(k), clave, conv)
        if t:
            ef[n] = t
    for k, n in (("ignoraDefesaPorRaca", "ignDefRazaTodo"), ("ignoraDefesaPorClasse", "ignDefClsTodo")):
        v = e.get(k)
        if isinstance(v, list) and v:
            ef[n] = [x for x in v if isinstance(x, str)]
    if isinstance(e.get("reducaoDeTodoElemento"), (int, float)) and e["reducaoDeTodoElemento"]:
        ef["rtodo"] = e["reducaoDeTodoElemento"]
    return ef


por_id = {x[1]["id"]: x[1] for x in motor["tabelas"]["itens"]}
con, dinamicos = 0, 0
for o in juego["objetos"]:
    while len(o) < 12:
        o.append(None)
    x = por_id.get(o[0])
    o[11] = None
    if not x:
        continue
    es = x.get("efeitoDeScript") or {}
    if es.get("estado") == "aceito":
        ef = efectos(es.get("efeitos") or {})
        if ef:
            o[11] = ef
            con += 1
    elif es.get("estado") in ("depende-do-refino", "depende-da-arma"):
        o[11] = {"ef?": es.get("estado")}
        dinamicos += 1

# ── Casillas pisables de cada mapa ──────────────────────────────────────────────────────────────────────
medidos = 0
if carpeta_gat:
    for k, m in juego["mapas"].items():
        ruta = carpeta_gat / f"{k}.gat"
        if not ruta.exists():
            continue
        d = ruta.read_bytes()
        if d[:4] != b"GRAT":
            continue
        w, h = struct.unpack_from("<II", d, 6)
        if len(d) < 14 + w * h * 20:
            continue
        pis = 0
        for i in range(w * h):
            t = struct.unpack_from("<I", d, 14 + i * 20 + 16)[0]
            if t not in (1, 5):
                pis += 1
        m["pc"] = pis
        medidos += 1

# ── Lo de cada monstruo que la wiki no publica (v1.217) ─────────────────────────────────────────────────
# monstruosMotor[id] = [animación del golpe (ms), parte de la esquiva que cuenta, corte del daño que hace, variantes por mapa]
#   · animación (attackMotion): entre dos golpes suyos pasa la mayor entre su espera (attackDelay, la de la wiki) y esto; 108
#     monstruos tienen la animación más larga (la Dríade espera 950 y pega cada 2.520).
#   · esquiva (fatorDeFlee): su FLEE es (nivel + AGI) × esto; 0,8 en casi la mitad de los monstruos de este juego.
#   · corte (corteDeDanoDaEscadaAlta): lo que queda del daño que te hace (0,15 en los Acidus, 0,0227 en los de Thor).
#   · variantes: [[mapas], HP, corte, esquiva] en esos mapas (sin corte o sin esquiva = 1): el Laboratorio 2 tiene la mitad de HP
#     y otro corte, la Mosca Caçadora esquiva menos en la prisión…
mon_motor = {}
for x in motor.get("monstros") or []:
    s = x["snapshot"]
    b = s["base"]
    fila = [int(b.get("attackMotion") or 0), float(b.get("fatorDeFlee") or 1), float(s.get("corteDeDanoDaEscadaAlta") or 1)]
    variantes = [[sorted(v["mapas"]), int(v["hp"]), float(v.get("corteDeDano") or 1), float(v.get("fatorDeFlee") or 1)]
                 for v in x.get("variantes") or []]
    if variantes:
        fila.append(variantes)
    mon_motor[str(s["mobId"])] = fila
juego["monstruosMotor"] = mon_motor

trans = None
if tabelas:
    trans = [int(x) for x in tabelas["curvaDeExp"]["transclasse"]]
    juego["expBaseTrans"] = trans

juego["motor"] = {"contenido": motor.get("conteudoVersion"), "rev": motor.get("rev")}
destino.write_text(json.dumps(juego, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
print(f"Clases: {len(clases)} · objetos con efectos: {con} (dependen del refino o del arma: {dinamicos}) · "
      f"monstruos: {len(mon_motor)} ({sum(1 for f in mon_motor.values() if len(f) > 3)} con variantes por mapa) · "
      f"mapas medidos: {medidos} de {len(juego['mapas'])} · curva trascendida: {'sí' if trans else 'no'} · "
      f"contenido del motor {motor.get('conteudoVersion')} (rev {motor.get('rev')}).")
