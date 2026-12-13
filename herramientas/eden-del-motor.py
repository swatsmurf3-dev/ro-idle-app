#!/usr/bin/env python3
"""Agrega a nucleo/src/main/resources/roidle/nucleo/juego.json el equipo del Grupo Éden (Valhalla) con los datos del motor del juego:
armaduras, capas, calzado, cascos y armas.

Uso:
    python3 herramientas/eden-del-motor.py RUTA/motor-dados.json

El catálogo de la wiki no trae el equipo del Eden (las recompensas de sus cursos). El motor del juego (motor-dados.json del
cliente web, la calculadora del propio juego) sí: ataque, ataque mágico, defensa, nivel, clases que lo usan, género, dónde va,
ranuras y los bonos de su script (HP, SP, DEF mágica…). Sin esto la app le daba valor 0 y lo cambiaba por cualquier pieza de la
tienda. No se vende al NPC (venta 0). Se puede correr las veces que haga falta (agrega o actualiza esas piezas).

Las armas (v1.172): antes solo iban 15 de las 32, como «armas de referencia» y sin el ataque mágico; faltaban las de Iniciante e
Intermedio de casi todos los tipos y la Guitarra I, así que la app no sabía qué eran, no las comparaba y nunca se las ponía. Lo del
Eden viene refinado de fábrica y no se puede refinar más (confirmado en el juego: no da la opción), aunque el motor marque como
refinables los dos sombreros. El refino que trae cada pieza lo lee la app de la mochila.

v1.219: al actualizar una pieza se conservan sus efectos del motor (índice 11, de datos-del-motor.py); antes se perdían. Con el
motor 271, los cajados del Éden y del Valhalla dan ATQ mágico +15 % en vez del fijo (juego 1.0.8), el diccionario, las dagas y la
shuriken no traen ATQ mágico, y entra la Lança do Éden I de dos manos (juego 1.0.9).
"""
import json
import pathlib
import sys

if len(sys.argv) != 2:
    sys.exit(__doc__)
destino = pathlib.Path(__file__).resolve().parent.parent / "nucleo/src/main/resources/roidle/nucleo/juego.json"
juego = json.loads(destino.read_text(encoding="utf-8"))
motor = json.loads(pathlib.Path(sys.argv[1]).read_text(encoding="utf-8"))

piezas = {}


def recorrer(o):
    if isinstance(o, dict):
        n = o.get("name")
        # Armaduras, capas, calzado, cascos y armas (las armas del Grupo Éden se llaman también «Eden Group Foxtail…»).
        if "aegisName" in o and isinstance(n, str) and ("Éden" in n or "Valhalla" in n or "Eden" in n) and o.get("type") in ("Armor", "Weapon"):
            piezas.setdefault(o["id"], o)
        for v in o.values():
            recorrer(v)
    elif isinstance(o, list):
        for v in o:
            recorrer(v)


recorrer(motor)

# Los efectos del script del motor → los bonos como los lee la app (EquipoDeBuild.valor y bonosTexto).
BONOS = {"maxHp": "hp", "maxSp": "sp", "maxHpEmPorcento": "hp%", "maxSpEmPorcento": "sp%", "mdef": "mdef", "def": "def",
         "flee": "flee", "hit": "hit", "critico": "crit", "eatk": "atk", "matkEmPorcento": "matk%", "taxaDeAspdDeItem": "aspd%",
         "str": "for", "agi": "agi", "vit": "vit", "int": "int", "dex": "des", "luk": "sor",
         "forca": "for", "agilidade": "agi", "vitalidade": "vit", "inteligencia": "int", "destreza": "des", "sorte": "sor",
         # La regeneración de HP y SP: es lo único que separa las Botas Valhalla de Iniciante, Intermedias y Avanzadas (DEF 2
         # las tres). Sin esto la app las veía iguales y nunca se ponía las de un curso más alto.
         "regenDeHpEmPorcento": "hpreg%", "regenDeSpEmPorcento": "spreg%"}


#: Primera palabra del arma en portugués → en español (como las nombraba armas-referencia.json: «Maza III del Grupo Edén»).
ARMAS_ES = [("Machado de 2 Mãos", "Hacha de dos manos"), ("Maça", "Maza"), ("Cajado", "Bastón"), ("Adaga", "Daga"), ("Sabre", "Sable"),
            ("Lança", "Lanza"), ("Garra", "Puño"), ("Chicote", "Látigo"), ("Dicionário", "Diccionario")]


def nombre_es(pt):
    for a, b in ARMAS_ES:
        if pt.startswith(a + " "):
            pt = b + pt[len(a):]
    return (pt.replace("do Grupo Éden", "del Grupo Edén").replace("do Éden", "del Edén").replace("Valhalla Iniciantes", "Valhalla de Iniciante")
            .replace("Valhalla Iniciante", "Valhalla de Iniciante").replace("Intermediárias", "Intermedias").replace("Intermediária", "Intermedia")
            .replace("Intermediário", "Intermedio").replace("Avançadas", "Avanzadas").replace("Avançado", "Avanzado"))


por_id = {o[0]: i for i, o in enumerate(juego["objetos"])}
agregadas, actualizadas = [], []
for pid, o in sorted(piezas.items()):
    efectos = ((o.get("efeitoDeScript") or {}).get("efeitos") or {})
    bonus = {}
    for k, v in efectos.items():
        if k in BONOS and isinstance(v, (int, float)) and v:
            bonus[BONOS[k]] = int(v)
    # Los atributos vienen aparte ({"atributos": {"str": 1, ...}}): antes se perdían (la Armadura del Grupo Éden da STR, INT
    # y DEX +1; las Botas IV, AGI y VIT +1).
    for k, v in (efectos.get("atributos") or {}).items():
        if k in BONOS and isinstance(v, (int, float)) and v:
            bonus[BONOS[k]] = bonus.get(BONOS[k], 0) + int(v)
    # Menos daño de golpes neutros (las capas del Eden: -10 %; casi todo golpe físico de monstruo es neutro).
    for r in efectos.get("reducaoPorElementoDoGolpe") or []:
        if isinstance(r, dict) and r.get("elemento") == "Neutral" and r.get("reducao"):
            bonus["neutro%"] = bonus.get("neutro%", 0) + int(r["reducao"])
    if o.get("magicAttack"):
        bonus["matk"] = int(o["magicAttack"])
    arma = o["type"] == "Weapon"
    genero = {"Male": "M", "Female": "F"}.get(o.get("gender") or "", "")
    # Nada del Eden se refina: viene refinado de fábrica (la Guitarra I a +5) y en el juego no da la opción de subirlo (confirmado).
    # El refino que trae lo lee la app de la mochila. El motor marca como refinables los dos sombreros (Chapéu Valhalla y Chapéu II):
    # no se le hace caso, para que la app no vaya a la forja por ellos.
    refinable = False
    equipo = ["Weapon" if arma else "Armor", max(1, int(o.get("weaponLevel") or o.get("armorLevel") or 1)), 1 if refinable else 0,
              int(o.get("attack") or 0), int(o.get("defense") or 0), (o.get("weaponType") or "") if arma else "", int(o.get("locationMask") or 0),
              list(o.get("jobs") or []), int(o.get("slots") or 0), int(o.get("equipLevelMin") or 0), genero]
    fila = [pid, nombre_es(o["name"]), o["name"], "Arma" if arma else "Armadura", [], 0, equipo, [], 0, int(o.get("weight") or 0), bonus]
    if pid in por_id:
        # Lo que va después del bono (los efectos del motor, índice 11) lo pone otra herramienta: se conserva.
        fila += juego["objetos"][por_id[pid]][11:]
        juego["objetos"][por_id[pid]] = fila
        actualizadas.append(o["name"])
    else:
        juego["objetos"].append(fila)
        agregadas.append(o["name"])

destino.write_text(json.dumps(juego, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
print(f"Equipo del Eden: {len(agregadas)} agregadas, {len(actualizadas)} actualizadas.")
for n in agregadas + actualizadas:
    print("  " + n)
