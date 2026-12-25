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
    lanzamiento, % por habilidad, EXP extra por raza…). Solo los efectos que el motor da por «aceito». Los que dependen del refino,
    de los atributos, del nivel o de la clase llevan su texto en "s" (v1.354; la app lo calcula como el juego: GuionDeEfectos.kt, y
    EfectosDelRefinoV354Test avisa si trae algo que no sabe leer). La munición, que depende del arma, queda fuera («ef?»).
  · mapas[k].pc: casillas pisables del mapa (de su .gat, el mismo archivo que baja el cliente de
    assets.roclassicidle.com.br/data/<mapa>.gat), para saber cuántos monstruos quedan cerca en una habilidad de área.
    Solo si se pasa CARPETA_GAT con los .gat.
  · monstruosMotor (v1.217): por monstruo, la animación de su golpe (pega cada la mayor entre su espera y esto), la parte de su
    esquiva que cuenta (0,8 en casi la mitad), el corte del daño que te hace (0,15 en los Acidus…) y lo que cambia en algunos
    mapas (HP, corte y esquiva).
  · conjuntos (v1.229): los conjuntos del juego (combos: «Bênção de Odin + Botas de Vidar + Manteau de Vali», «Carta PecoPeco + Carta
    Grand Peco»…). Con todas sus piezas puestas suman lo suyo, con el mismo formato que objetos[i][11]: {"p": [ids], "e": {…}}. Los que
    el motor da por «depende-da-classe» se leen de su script: lo que suma siempre en "e" y lo que suma según la clase en "c"
    ({"Swordman": {…}}: la 1ª clase, BaseClass, o la clase misma, BaseJob). Lo que depende del refino o de otra cosa queda fuera.
  · objetos[i][6], quién se pone cada pieza (v1.346): de la tabla de objetos del motor, los trabajos que la usan (jobs), el nivel
    mínimo, el género, dónde va (locationMask) y a quiénes de esos trabajos les toca (classes): con «Upper» y sin «Normal», solo a las
    clases trascendidas (la Malla Mejorada, lo de Valquiria, lo de Diabolus). Va en [11] del equipo: 1 solo trascendidas, 2 solo normales.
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


GRUPOS = {}
for _m in motor["monstros"]:
    for _g in _m["snapshot"].get("gruposDeRaca") or []:
        GRUPOS.setdefault(_g, []).append(_m["snapshot"]["mobId"])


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
        ("ignorarMdefPorRaca", "ignMdefRaza", "raca", lambda x: x),
        ("ignorarMdefPorClasse", "ignMdefCls", "classe", lambda x: x),
    ):
        t = tabla(e.get(k), clave, conv)
        if t:
            ef[n] = t
    for k, n in (("ignoraDefesaPorRaca", "ignDefRazaTodo"), ("ignoraDefesaPorClasse", "ignDefClsTodo")):
        v = e.get(k)
        if isinstance(v, list) and v:
            ef[n] = [x for x in v if isinstance(x, str)]
    # El crítico contra una raza viene en milésimas (v1.354): aquí, en %.
    if "critRaza" in ef:
        ef["critRaza"] = {k: v / 10 if v % 10 else v // 10 for k, v in ef["critRaza"].items()}
    # Contra un monstruo y contra los de un grupo (orcos, duendes…), por el id del monstruo (v1.354).
    t = {str(x["mobId"]): x["porcentagem"] for x in e.get("danoPorMonstro") or [] if x.get("porcentagem")}
    if t:
        ef["mob"] = t
    t = {str(i): x["valor"] for x in e.get("bonusPorGrupoDoAlvo") or [] for i in GRUPOS.get(x.get("grupo"), [])}
    if t:
        ef["grupo"] = t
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
        # Los de la pieza o la carta: el texto con que el juego los calcula al ponérsela (v1.354; la app lo lee con GuionDeEfectos.kt).
        if es.get("estado") == "depende-do-refino" and x.get("script"):
            o[11]["s"] = " ".join(x["script"].split())
        dinamicos += 1

# ── Quién se pone cada pieza (v1.346) ───────────────────────────────────────────────────────────────────────────────
# El equipo es objetos[i][6]: [grupo, nivel, refinable, atk, def, tipo de arma, dónde, clases, encajes, nivel mínimo, género] y, desde
# ahora, [11] quiénes. De la tabla de objetos del motor (la del servidor) salen los trabajos (`jobs`: Hunter, BardDancer…), el nivel
# mínimo, el género, dónde va y la marca de `classes`: con «Upper» y sin «Normal», solo las clases trascendidas. Antes los trabajos se
# copiaban una sola vez, al agregar el objeto, y esa marca no se leía: la app le ponía al Cazador la malla del Francotirador («El
# servidor no dejó ponerse el objeto 2390») y lo que la wiki agregó con su lista de trascendidas («Lord_Knight», «Sniper») no se lo
# ponía a nadie, porque la app trata a la trascendida como su clase base. Con cada adaptación queda como diga el motor.
GENERO = {"Male": "M", "Female": "F"}
quien = {"piezas": 0, "trascendidas": 0, "normales": 0, "clases": 0, "lugar": 0, "nivel": 0, "genero": 0}
for o in juego["objetos"]:
    eq = o[6] if len(o) > 6 else None
    x = por_id.get(o[0])
    if not isinstance(eq, list) or not eq or not x or x.get("type") not in ("Weapon", "Armor"):
        continue
    while len(eq) < 11:
        eq.append([] if len(eq) == 7 else "" if len(eq) in (5, 10) else 0)
    quien["piezas"] += 1
    trabajos = [str(j) for j in x.get("jobs") or []]
    if set(trabajos) != set(eq[7]):
        quien["clases"] += 1
    eq[7] = trabajos
    lugar = int(x.get("locationMask") or 0)
    if lugar and lugar != eq[6]:
        quien["lugar"] += 1
        eq[6] = lugar
    nivel = int(x.get("equipLevelMin") or 0)
    if nivel != eq[9]:
        quien["nivel"] += 1
        eq[9] = nivel
    genero = GENERO.get(x.get("gender") or "", "")
    if genero != eq[10]:
        quien["genero"] += 1
        eq[10] = genero
    a_quienes = x.get("classes") or []
    marca = 1 if "Upper" in a_quienes and "Normal" not in a_quienes else 2 if "Normal" in a_quienes and "Upper" not in a_quienes else 0
    del eq[11:]
    if marca:
        eq.append(marca)
        quien["trascendidas" if marca == 1 else "normales"] += 1

# ── Conjuntos (combos) del juego (v1.229) ───────────────────────────────────────────────────────────────
# Las piezas van por su nombre del motor (aegis): se pasan a ids. Los «aceito» traen los efectos ya leídos; los «depende-da-classe», solo
# el script: se leen los bonos simples (bonus bStr,2; bonus2 bAddSize,Size_Medium,8; …) que suman siempre y los que van dentro de un
# «if (BaseClass == Job_X)» o «if (BaseJob == Job_X)». Un bono con cuenta (getequiprefinerycnt, readparam…) o con otra condición, fuera.
import re as _re

POR_AEGIS = {x[0]: x[1]["id"] for x in motor["tabelas"]["itens"]}
BONO_SIMPLE = {
    "bStr": ("a", 0), "bAgi": ("a", 1), "bVit": ("a", 2), "bInt": ("a", 3), "bDex": ("a", 4), "bLuk": ("a", 5),
    "bDef": "def", "bMdef": "mdef", "bMaxHP": "hp", "bMaxHPrate": "hp%", "bMaxSP": "sp", "bMaxSPrate": "sp%",
    "bMatkRate": "matk%", "bAtkRate": "atk%", "bBaseAtk": "atk", "bMatk": "matk", "bAspdRate": "aspd%", "bAspd": "aspd",
    "bHit": "hit", "bFlee": "flee", "bCritical": "crit", "bCastrate": "cast%", "bUseSPrate": "spUso%", "bUseSPRate": "spUso%",
    "bLongAtkRate": "dist%", "bHPrecovRate": "regenHp%", "bSPrecovRate": "regenSp%", "bDelayrate": "delay%",
    "bCritAtkRate": "critDano%", "bHealPower": "cura%",
}
BONO_TABLA = {"bAddSize": ("tam", "size"), "bSubSize": ("rtam", "size"), "bAddRace": ("raza", "race"), "bSubRace": ("rraza", "race"),
              "bMagicAddRace": ("mraza", "race"), "bExpAddRace": ("expRaza", "race"), "bSkillAtk": ("hab", "skill"),
              "bAddEle": ("elem", "ele"), "bSubEle": ("relem", "ele"), "bAddClass": ("cls", "class"), "bSubClass": ("rcls", "class")}
RAZA_SCRIPT = {"DemiHuman": "Demihuman", "Demihuman": "Demihuman"}
ELEM_SCRIPT = {"Ele_Neutral": 0, "Ele_Water": 1, "Ele_Earth": 2, "Ele_Fire": 3, "Ele_Wind": 4, "Ele_Poison": 5, "Ele_Holy": 6,
               "Ele_Dark": 7, "Ele_Ghost": 8, "Ele_Undead": 9}


def _clave(tipo, x):
    x = x.strip().strip('"')
    if tipo == "size":
        return {"Size_Small": "0", "Size_Medium": "1", "Size_Large": "2"}.get(x)
    if tipo == "race":
        if not x.startswith("RC_"):
            return None
        r = x[3:]
        return RAZA_SCRIPT.get(r, r)
    if tipo == "ele":
        e = ELEM_SCRIPT.get(x)
        return None if e is None else str(e)
    if tipo == "class":
        return {"Class_Boss": "Boss", "Class_Normal": "Normal", "Class_All": "All"}.get(x)
    return x  # skill: «MC_MAMMONITE»


def _sumar(ef, linea):
    """Suma a ef el bono simple de una línea de script; False si no se sabe leer."""
    m = _re.fullmatch(r"bonus\s+(\w+)\s*,\s*(-?\d+)\s*;", linea)
    if m:
        k = BONO_SIMPLE.get(m.group(1))
        if k is None:
            return False
        v = int(m.group(2))
        if isinstance(k, tuple):
            a = ef.setdefault("a", [0] * 6)
            a[k[1]] += v
        else:
            ef[k] = ef.get(k, 0) + v
        return True
    m = _re.fullmatch(r"bonus2\s+(\w+)\s*,\s*([\w\"]+)\s*,\s*(-?\d+)\s*;", linea)
    if m and m.group(1) in BONO_TABLA:
        n, tipo = BONO_TABLA[m.group(1)]
        c = _clave(tipo, m.group(2))
        if c is None:
            return False
        t = ef.setdefault(n, {})
        t[c] = t.get(c, 0) + int(m.group(3))
        return True
    return False


def del_script(script):
    """(lo que suma siempre, {clase: lo que suma además}) de un script de combo «depende-da-classe»."""
    siempre, por_clase = {}, {}
    lineas = [x.strip() for x in script.replace("{", "\n{\n").replace("}", "\n}\n").split("\n")]
    lineas = [x for x in lineas if x]
    i = 0
    while i < len(lineas):
        x = lineas[i]
        cond = _re.fullmatch(r"if\s*\((.*)\)", x)
        if cond:
            # El cuerpo: un bloque { … } o la línea siguiente.
            if i + 1 < len(lineas) and lineas[i + 1] == "{":
                fin, nivel = i + 2, 1
                while fin < len(lineas) and nivel:
                    nivel += (lineas[fin] == "{") - (lineas[fin] == "}")
                    fin += 1
                cuerpo, i = lineas[i + 2:fin - 1], fin
            else:
                cuerpo, i = lineas[i + 1:i + 2], i + 2
            mc = _re.fullmatch(r"\s*Base(?:Class|Job)\s*==\s*Job_(\w+)\s*", cond.group(1))
            if mc:
                ef = por_clase.setdefault(mc.group(1), {})
                for y in cuerpo:
                    _sumar(ef, y)
            continue
        _sumar(siempre, x)
        i += 1
    return siempre, {k: v for k, v in por_clase.items() if v}


conjuntos = []
for c in motor["tabelas"].get("combos") or []:
    ids = [POR_AEGIS.get(p) for p in c.get("pecas") or []]
    if not ids or None in ids:
        continue
    e = c.get("efeito") or {}
    if e.get("estado") == "aceito":
        ef, por_clase = efectos(e.get("efeitos") or {}), {}
    elif e.get("estado") == "depende-da-classe":
        ef, por_clase = del_script(e.get("script") or "")
    else:
        continue
    if not ef and not por_clase:
        continue
    fila = {"p": ids, "e": ef}
    if por_clase:
        fila["c"] = por_clase
    conjuntos.append(fila)
juego["conjuntos"] = conjuntos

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
print(f"Clases: {len(clases)} · objetos con efectos: {con} (dependen del refino o del arma: {dinamicos}) · conjuntos: {len(conjuntos)} · "
      f"monstruos: {len(mon_motor)} ({sum(1 for f in mon_motor.values() if len(f) > 3)} con variantes por mapa) · "
      f"mapas medidos: {medidos} de {len(juego['mapas'])} · curva trascendida: {'sí' if trans else 'no'} · "
      f"quién se pone cada pieza: {quien['piezas']} piezas, {quien['trascendidas']} solo para trascendidas y {quien['normales']} solo para normales "
      f"(cambiaron las clases de {quien['clases']}, el lugar de {quien['lugar']}, el nivel de {quien['nivel']} y el género de {quien['genero']}) · "
      f"contenido del motor {motor.get('conteudoVersion')} (rev {motor.get('rev')}).")
