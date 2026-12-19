#!/usr/bin/env python3
"""Copia del cliente del juego (RO Classic Idle) y de su wiki interna, para leer su protocolo y su información nueva.

Uso: python3 herramientas/cliente-del-juego.py <carpeta-anterior> <carpeta-nueva>

- Lee la versión publicada del cliente (versao-do-cliente.json), la revisión de la wiki (ragidle/wiki/manifesto.json) y la fecha
  de las notas de parche del servidor (ragidle/novidades/notas.json). Si son las mismas que las de <anterior>/versao.json, no hace
  nada (cambio=no). Con FORZAR=true copia igual.
- Si cambió alguna, baja el cliente (index.html, carregar-jogo.js, Config.js, api.js, Online.js y sus pedazos), todos los
  archivos de la wiki (guías, sistemas, novedades, notas de parche, monstruos, ítems, mapas, habilidades, clases, tablas…) y el
  motor de combate del juego (motor-dados.json y motor.js; su versión va en versao.json y, si cambió, en HISTORIAL.md) y las
  notas de parche del servidor (novidades/notas.json: las que muestra la pestaña de novedades del juego; las de la wiki se quedaron
  en septiembre). Lo grande va comprimido (.gz). Guarda también el Online.js anterior (cliente-anterior/) para comparar el código.
- Baja además lo que el cliente pide aparte (EXTRAS, v1.237): las fichas de los ítems, qué clases usan cada ítem, las áreas de
  las habilidades (datos/), la traducción oficial del juego al español y al inglés (i18n/), los personajes de ejemplo y el
  manifiesto del motor (wiki/exemplos.json y wiki/motor.json, con la revisión de su código) y la última nota (novidades/ultima.json).
  Se bajan en cada vuelta: si cambia alguno, se copia aunque el cliente y la wiki sigan iguales. Si uno no se puede bajar, queda el
  de la copia anterior y el historial lo dice.
- Saca del Online.js los paquetes propios (RAGIDLE, con su número), las acciones (`acao`), los tipos de mensaje y los atributos
  del Codex (protocolo.json), y de la wiki los conteos y los títulos de guías, sistemas, novedades y notas (wiki-resumen.json).
  Lo que aparece o desaparece contra la copia anterior va arriba de HISTORIAL.md.
- Escribe RESUMEN.md y deja cambio=si|no y version=... en GITHUB_OUTPUT.

Solo usa la biblioteca estándar. La usa el workflow «Copia del cliente del juego» (.github/workflows/cliente-del-juego.yml).
"""
import datetime
import gzip
import hashlib
import json
import os
import re
import shutil
import sys
import time
import urllib.request

BASE = "https://play.roclassicidle.com.br/"
WIKI = BASE + "ragidle/wiki/"
# Las notas de parche que lee la pestaña de novedades del juego (`notasDasNovidades` del Online.js: `baseDasNovidades` + notas.json;
# solo si fallan usa las de la wiki, patch-notes.json). v1.218.
NOVIDADES = BASE + "ragidle/novidades/"
# Lo que el cliente baja aparte de la wiki y del motor (v1.237): en el servidor, en la copia y qué es. Son unos 5,5 MB por vuelta;
# su huella (sha-256) va en versao.json.
EXTRAS = (
    ("ragidle/fichas-de-item.json", "datos/fichas-de-item.json",
     "las fichas de los ítems: peso, rareza, mejor chance de drop, tipo y trabas"),
    ("ragidle/classes-dos-itens.json", "datos/classes-dos-itens.json", "qué clases usan cada ítem"),
    ("ragidle/areas-de-skill.json", "datos/areas-de-skill.json", "las áreas de las habilidades"),
    ("ragidle/i18n/es/catalogo.json", "i18n/es/catalogo.json", "la traducción oficial del juego al español"),
    ("ragidle/i18n/en/catalogo.json", "i18n/en/catalogo.json", "la traducción oficial del juego al inglés"),
    ("ragidle/wiki/exemplos.json", "wiki/exemplos.json", "los personajes de ejemplo del motor"),
    ("ragidle/wiki/motor.json", "wiki/motor.json", "el manifiesto del motor, con la revisión de su código"),
    ("ragidle/novidades/ultima.json", "novidades/ultima.json", "la última nota de parche"),
)
CABECERAS = {
    "User-Agent": "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36",
    "Cache-Control": "no-cache",
}
COMPRIMIR_DESDE = 200_000


def bajar(url, intentos=3):
    ultimo = None
    for i in range(intentos):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=CABECERAS), timeout=180) as r:
                if r.status != 200:
                    raise RuntimeError(f"HTTP {r.status}")
                return r.read()
        except Exception as e:  # noqa: BLE001 — se reintenta y al final se dice cuál falló
            ultimo = e
            time.sleep(5 * (i + 1))
    raise RuntimeError(f"no pude bajar {url}: {ultimo}")


def bajar_codigo(url):
    """Un .js o .json: si llega una página HTML (un desafío de Cloudflare, un error), es un fallo, no una copia."""
    datos = bajar(url)
    inicio = datos[:200].lstrip().lower()
    if inicio.startswith(b"<!doctype") or inicio.startswith(b"<html"):
        raise RuntimeError(f"{url} devolvió una página HTML en vez del archivo (¿bloqueo de Cloudflare?)")
    return datos


def guardar(carpeta, nombre, datos):
    comprimir = len(datos) >= COMPRIMIR_DESDE
    ruta = os.path.join(carpeta, nombre + (".gz" if comprimir else ""))
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    if comprimir:
        with gzip.GzipFile(ruta, "wb", mtime=0) as f:
            f.write(datos)
    else:
        with open(ruta, "wb") as f:
            f.write(datos)
    return os.path.relpath(ruta, carpeta), len(datos)


def leer_json(ruta):
    try:
        with open(ruta, encoding="utf-8") as f:
            return json.load(f)
    except Exception:  # noqa: BLE001 — sin copia anterior (o rota) se compara contra nada
        return None


def leer_json_o_gz(ruta):
    """[ruta] suelto o, si se guardó comprimido (guardar), [ruta].gz; None si no está o no se lee."""
    if os.path.exists(ruta + ".gz"):
        try:
            with gzip.open(ruta + ".gz", "rt", encoding="utf-8") as f:
                return json.load(f)
        except Exception:  # noqa: BLE001
            return None
    return leer_json(ruta)


def notas_por_clave(d):
    """Las notas de parche de notas.json por su slug (o su versión)."""
    return {str(n.get("slug") or n.get("versao")): n for n in (d or {}).get("notas") or [] if isinstance(n, dict)}


def lineas_de_notas(antes, ahora):
    """Lo que cambió en las notas de parche del servidor, para HISTORIAL.md."""
    if not ahora:
        return []
    actuales, previas = notas_por_clave(ahora), notas_por_clave(antes)
    orden = lambda n: (str(n.get("data") or ""), str(n.get("versao") or ""))  # noqa: E731
    if not previas:
        ultima = max(actuales.values(), key=orden, default={})
        return [f"- Notas de parche del servidor (`novidades/notas.json`): {len(actuales)}, la última {ultima.get('versao')} del "
                f"{ultima.get('data')}. La pestaña de novedades del juego las lee de ahí; las de la wiki se quedaron en septiembre."]
    lineas = [f"- Nota de parche nueva: {n.get('titulo') or n.get('versao')}. {n.get('resumo') or ''}".rstrip()
              for n in sorted((n for k, n in actuales.items() if k not in previas), key=orden)]
    cambiadas = [n for k, n in actuales.items() if k in previas and json.dumps(n, sort_keys=True) != json.dumps(previas[k], sort_keys=True)]
    if cambiadas:
        lineas.append("- Notas de parche corregidas: " + ", ".join(str(n.get("versao") or n.get("slug")) for n in sorted(cambiadas, key=orden)) + ".")
    return lineas


def huella(datos):
    return hashlib.sha256(datos).hexdigest()[:16]


def bajar_extras(ahora_ms):
    """Los archivos de EXTRAS que se pudieron bajar ({destino: datos}) y los avisos de los que no (tienen que ser JSON)."""
    bajados, avisos = {}, []
    for origen, destino, _ in EXTRAS:
        try:
            datos = bajar_codigo(f"{BASE}{origen}?t={ahora_ms // 600_000 * 600_000}")
            json.loads(datos)
            bajados[destino] = datos
        except Exception as e:  # noqa: BLE001 — el resto de la copia vale igual
            avisos.append(f"- No pude bajar {origen} ({e}): si estaba, queda el de la copia anterior.")
    return bajados, avisos


def detalle_extra(destino, datos):
    """Cuánto trae un archivo extra, para HISTORIAL.md."""
    try:
        d = json.loads(datos)
    except Exception:  # noqa: BLE001
        return ""
    miles = lambda n: f"{n:,}".replace(",", ".")  # noqa: E731
    if destino.startswith("i18n/"):
        return f"{miles(len(d.get('exatos') or {}))} frases y {miles(len(d.get('modelos') or []))} modelos"
    if destino.endswith(("fichas-de-item.json", "classes-dos-itens.json")):
        return f"{miles(len(d.get('itens') or {}))} ítems"
    if destino.endswith("areas-de-skill.json"):
        return f"{len(d.get('aneis') or {})} habilidades"
    if destino.endswith("exemplos.json"):
        return f"{len(d.get('personagens') or [])} personajes"
    if destino.endswith("motor.json"):
        return f"código {d.get('revDoCodigo')}, datos {d.get('revDosDados')}"
    if destino.endswith("ultima.json"):
        return f"{d.get('versao')} del {d.get('data')}"
    return ""


def lineas_de_extras(previas, bajados):
    """Los archivos extra que se copian por primera vez o que cambiaron, para HISTORIAL.md."""
    que = {destino: q for _, destino, q in EXTRAS}

    def texto(d):
        det = detalle_extra(d, bajados[d])
        return f"`{d}` ({que[d]}{': ' + det if det else ''})"
    nuevos = [d for d in bajados if d not in previas]
    cambiados = [d for d in bajados if d in previas and previas[d] != huella(bajados[d])]
    lineas = []
    if nuevos:
        lineas.append("- Archivos que ahora también se copian: " + "; ".join(texto(d) for d in nuevos) + ".")
    if cambiados:
        lineas.append("- Archivos extra que cambiaron: " + "; ".join(texto(d) for d in cambiados) + ".")
    return lineas


def protocolo(js):
    """Lo que dice el Online.js del protocolo propio: paquetes con su número, acciones, tipos y atributos del Codex."""
    # El objeto de los paquetes cambia de nombre al minificar (R el 20-nov, z el 28-nov): cualquier identificador.
    ns = r"[A-Za-z_$][\w$]*"
    zc = {m.group(2): int(m.group(1)) for m in re.finditer(r"(\d{4}):" + ns + r"\.ZC\.(RAGIDLE_[A-Z0-9_]+)", js)}
    # El build puede venir sin nombre o con él (`function build(){`: CONFIRMAR, PEDIR_GRUPO y GRUPO_ACAO; antes de la v1.286 se
    # quedaban fuera).
    cz = {m.group(1): int(m.group(2)) for m in
          re.finditer(ns + r"\.CZ\.(RAGIDLE_[A-Z0-9_]+)\.prototype\.build=function(?: [\w$]+)?\(\)\{.{0,400}?writeShort\((\d+)\)", js)}
    acoes = sorted(set(re.findall(r"acao:`([A-Za-z0-9_-]+)`", js)) | set(re.findall(r"acao:\"([A-Za-z0-9_-]+)\"", js)))
    tipos = sorted(set(re.findall(r"tipo===`([A-Za-z0-9_-]+)`", js)))
    eixos = {}
    m = re.search(r"\{ataque:`Ataque f[^`]*`[^}]*\}", js)
    if m:
        eixos = dict(re.findall(r"([A-Za-z]+):`([^`]*)`", m.group(0)))
    return {"zc": dict(sorted(zc.items())), "cz": dict(sorted(cz.items())), "acoes": acoes, "tipos": tipos, "eixosDoCodex": eixos}


def titulos(lista):
    out = set()
    for x in lista or []:
        if isinstance(x, dict):
            t = str(x.get("titulo") or x.get("title") or x.get("nome") or x.get("slug") or x.get("id") or "").strip()
            if t:
                out.add(t)
    return sorted(out)


def resumen_wiki(manifesto, archivos):
    ed = archivos.get("editorial") or {}
    notas = (archivos.get("patch-notes") or {}).get("notas") or []
    return {
        "rev": manifesto.get("rev"), "conteudoVersion": manifesto.get("conteudoVersion"), "geradoEm": manifesto.get("geradoEm"),
        "contagens": manifesto.get("contagens") or {},
        "guias": titulos(ed.get("guias")), "sistemas": titulos(ed.get("sistemas")), "novidades": titulos(ed.get("novidades")),
        "faq": titulos(ed.get("faq")),
        "notas": [f"{n.get('data')} · {n.get('titulo')}" for n in notas if isinstance(n, dict)],
    }


def diferencias(antes, ahora, antes_wiki, ahora_wiki):
    lineas = []
    if antes is not None:
        for k, nombre in (("zc", "Paquetes del servidor (ZC)"), ("cz", "Paquetes del cliente (CZ)")):
            a, b = antes.get(k, {}), ahora.get(k, {})
            nuevos = [f"{n} ({b[n]})" for n in b if n not in a]
            idos = [f"{n} ({a[n]})" for n in a if n not in b]
            cambiados = [f"{n} {a[n]} → {b[n]}" for n in b if n in a and a[n] != b[n]]
            if nuevos: lineas.append(f"- {nombre} nuevos: " + ", ".join(nuevos))
            if idos: lineas.append(f"- {nombre} que ya no están: " + ", ".join(idos))
            if cambiados: lineas.append(f"- {nombre} con otro número: " + ", ".join(cambiados))
        for k, nombre, nuevas in (("acoes", "Acciones (acao)", "nuevas"), ("tipos", "Tipos de mensaje", "nuevos")):
            a, b = set(antes.get(k, [])), set(ahora.get(k, []))
            if b - a: lineas.append(f"- {nombre} {nuevas}: " + ", ".join(sorted(b - a)))
            if a - b: lineas.append(f"- {nombre} que ya no están: " + ", ".join(sorted(a - b)))
        a, b = antes.get("eixosDoCodex", {}), ahora.get("eixosDoCodex", {})
        if a != b:
            lineas.append("- Atributos del Codex: " + ", ".join(f"{k} ({v})" for k, v in b.items()) +
                          (f" (antes: {', '.join(a)})" if a else ""))
    if antes_wiki is not None:
        ca, cb = antes_wiki.get("contagens", {}), ahora_wiki.get("contagens", {})
        cambios = [f"{k} {ca.get(k, 0)} → {cb.get(k, 0)}" for k in sorted(set(ca) | set(cb)) if ca.get(k) != cb.get(k)]
        if cambios: lineas.append("- Wiki, cuántos hay: " + ", ".join(cambios))
        for k, nombre in (("notas", "Notas de parche nuevas"), ("novidades", "Novedades nuevas"), ("guias", "Guías nuevas"),
                          ("sistemas", "Sistemas nuevos"), ("faq", "Preguntas frecuentes nuevas")):
            nuevos = [x for x in ahora_wiki.get(k, []) if x not in set(antes_wiki.get(k, []))]
            if nuevos: lineas.append(f"- {nombre}: " + "; ".join(nuevos))
    return lineas


def salida(**valores):
    ruta = os.environ.get("GITHUB_OUTPUT")
    for k, v in valores.items():
        # Una línea por valor (v1.267): lo que viene del juego (la versión) no puede agregar otras salidas con un salto de línea.
        v = " ".join(str(v).split())
        print(f"{k}={v}")
        if ruta:
            with open(ruta, "a", encoding="utf-8") as f:
                f.write(f"{k}={v}\n")


def main(anterior, nueva):
    forzar = os.environ.get("FORZAR", "false").lower() == "true"
    ahora_ms = int(time.time() * 1000)
    version = json.loads(bajar_codigo(f"{BASE}versao-do-cliente.json?t={ahora_ms}"))
    cliente = str(version.get("versao") or "").strip()
    if not cliente:
        raise RuntimeError(f"versao-do-cliente.json sin versión: {version}")
    manifesto = json.loads(bajar_codigo(f"{WIKI}manifesto.json?t={ahora_ms // 3_600_000 * 3_600_000}"))
    rev = str(manifesto.get("rev") or "")
    previa = leer_json(os.path.join(anterior, "versao.json")) or {}
    # Las notas de parche del servidor: si cambian, se copia aunque el cliente y la wiki sigan iguales. Si no se pueden bajar, la
    # copia sigue como antes (sin ellas) y el historial lo dice.
    notas_datos, notas, aviso_notas = None, None, None
    try:
        notas_datos = bajar_codigo(f"{NOVIDADES}notas.json?t={ahora_ms // 600_000 * 600_000}")
        notas = json.loads(notas_datos)
        if not isinstance(notas, dict) or not isinstance(notas.get("notas"), list):
            raise RuntimeError("no trae la lista «notas»")
    except Exception as e:  # noqa: BLE001
        notas_datos, notas = None, None
        aviso_notas = f"- No pude bajar las notas de parche del servidor (novidades/notas.json): {e}"
    gerado = notas.get("geradoEm") if notas else None
    # Lo que el cliente baja aparte (EXTRAS): si cambia alguno, también se copia. Los que no se pudieron bajar no cuentan.
    extras, avisos_extras = bajar_extras(ahora_ms)
    previas_extras = previa.get("extras") or {}
    extras_iguales = all(previas_extras.get(d) == huella(x) for d, x in extras.items())
    if (not forzar and previa.get("cliente") == cliente and previa.get("wiki") == rev and (gerado is None or previa.get("notas") == gerado)
            and extras_iguales):
        print(f"Sin cambios: cliente {cliente}, wiki {rev}, notas {previa.get('notas')}, extras iguales.")
        for aviso in avisos_extras:
            print(aviso)
        salida(cambio="no", version=cliente)
        return

    if os.path.exists(nueva):
        shutil.rmtree(nueva)
    os.makedirs(nueva)
    archivos = []

    # El cliente: la página, el cargador (con el «?v=» que cambia en cada versión), el Online.js y sus pedazos.
    index = bajar(BASE)
    if b"carregar-jogo.js" not in index:
        raise RuntimeError("la página del juego no trae carregar-jogo.js (¿cambió o la bloquearon?)")
    m = re.search(rb"carregar-jogo\.js\?v=(\d+)", index)
    v = m.group(1).decode() if m else str(ahora_ms)
    archivos.append(guardar(nueva, "cliente/index.html", index))
    cargador = bajar_codigo(f"{BASE}carregar-jogo.js?v={v}")
    archivos.append(guardar(nueva, "cliente/carregar-jogo.js", cargador))
    for nombre in ("Config.js", "api.js"):
        archivos.append(guardar(nueva, f"cliente/{nombre}", bajar_codigo(f"{BASE}{nombre}?v={v}")))
    online = bajar_codigo(f"{BASE}Online.js?v={v}")
    archivos.append(guardar(nueva, "cliente/Online.js", online))
    texto = online.decode("utf-8", errors="replace")
    pedazos = sorted(set(re.findall(r"pedacos/[A-Za-z0-9_-]+\.js", texto + cargador.decode("utf-8", errors="replace"))))
    for p in pedazos:
        archivos.append(guardar(nueva, f"cliente/{p}", bajar_codigo(f"{BASE}{p}")))

    # La wiki interna del juego: todos los archivos que lista su manifiesto.
    archivos.append(guardar(nueva, "wiki/manifesto.json", json.dumps(manifesto, ensure_ascii=False, indent=1).encode()))
    wiki = {}
    for clave, nombre in sorted((manifesto.get("arquivos") or {}).items()):
        for n in (nombre if isinstance(nombre, list) else [nombre]):
            datos = bajar_codigo(f"{WIKI}{n}?rev={rev}")
            wiki.setdefault(clave, json.loads(datos))
            archivos.append(guardar(nueva, f"wiki/{n}", datos))

    # El motor de combate del juego (la calculadora de la wiki, el mismo que usa su servidor; no está en el manifiesto): de aquí
    # salen el bono de clase, las tablas de HP, SP y EXP de clase y lo que hace cada pieza y carta. herramientas/datos-del-motor.py
    # lo pasa a juego.json (v1.188). Si no se puede bajar, la copia sigue y el historial lo dice.
    motor = {}
    aviso_motor = None
    try:
        dados = bajar_codigo(f"{WIKI}motor-dados.json?rev={rev}")
        m = json.loads(dados)
        motor = {"contenido": m.get("conteudoVersion"), "rev": m.get("rev"), "version": m.get("versaoDoMotor")}
        archivos.append(guardar(nueva, "wiki/motor-dados.json", dados))
        archivos.append(guardar(nueva, "wiki/motor.js", bajar_codigo(f"{WIKI}motor.js?rev={rev}")))
    except Exception as e:  # noqa: BLE001 — el resto de la copia vale igual
        aviso_motor = f"- No pude bajar el motor del juego (motor-dados.json): {e}"

    if notas_datos is not None:
        archivos.append(guardar(nueva, "novidades/notas.json", notas_datos))

    # Lo que el cliente baja aparte (EXTRAS). El que no se pudo bajar queda como en la copia anterior, con su huella.
    huellas = {}
    for _, destino, _ in EXTRAS:
        if destino in extras:
            archivos.append(guardar(nueva, destino, extras[destino]))
            huellas[destino] = huella(extras[destino])
            continue
        for ruta in (destino + ".gz", destino):
            if os.path.exists(os.path.join(anterior, ruta)):
                os.makedirs(os.path.dirname(os.path.join(nueva, ruta)), exist_ok=True)
                shutil.copy(os.path.join(anterior, ruta), os.path.join(nueva, ruta))
                if destino in previas_extras:
                    huellas[destino] = previas_extras[destino]
                break
    # La revisión del código del motor (motor.js) va con la de sus datos: puede cambiar sola.
    if motor and "wiki/motor.json" in extras:
        motor["codigo"] = json.loads(extras["wiki/motor.json"]).get("revDoCodigo")

    # El Online.js anterior, para comparar el código entre las dos últimas versiones.
    anterior_online = os.path.join(anterior, "cliente", "Online.js.gz")
    if previa.get("cliente") and previa.get("cliente") != cliente and os.path.exists(anterior_online):
        os.makedirs(os.path.join(nueva, "cliente-anterior"), exist_ok=True)
        shutil.copy(anterior_online, os.path.join(nueva, "cliente-anterior", "Online.js.gz"))
        with open(os.path.join(nueva, "cliente-anterior", "VERSION"), "w", encoding="utf-8") as f:
            f.write(previa["cliente"] + "\n")
    elif previa.get("cliente") == cliente and os.path.isdir(os.path.join(anterior, "cliente-anterior")):
        # El mismo cliente (la copia es por las notas, la wiki o lo de aparte): sigue el anterior de la copia anterior.
        shutil.copytree(os.path.join(anterior, "cliente-anterior"), os.path.join(nueva, "cliente-anterior"))

    proto = protocolo(texto)
    rwiki = resumen_wiki(manifesto, wiki)
    lineas = diferencias(leer_json(os.path.join(anterior, "protocolo.json")), proto,
                         leer_json(os.path.join(anterior, "wiki-resumen.json")), rwiki)
    motor_antes = previa.get("motor") or {}
    if motor and previa and (motor.get("contenido"), motor.get("rev")) != (motor_antes.get("contenido"), motor_antes.get("rev")):
        antes = f" (antes: contenido {motor_antes.get('contenido')}, rev {motor_antes.get('rev')})" if motor_antes else " (primera copia del motor)"
        lineas.append(f"- Motor del juego: contenido {motor.get('contenido')}, rev {motor.get('rev')}{antes}. Para pasarlo a la app: "
                      "`python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz \"\" /tmp/cliente/wiki/tabelas.json`.")
    if motor.get("codigo") and motor_antes.get("codigo") and motor["codigo"] != motor_antes["codigo"]:
        lineas.append(f"- Código del motor (`wiki/motor.js`): rev {motor['codigo']} (antes: {motor_antes['codigo']}).")
    if aviso_motor:
        lineas.append(aviso_motor)
    lineas += lineas_de_notas(leer_json_o_gz(os.path.join(anterior, "novidades", "notas.json")), notas)
    if aviso_notas:
        lineas.append(aviso_notas)
    if previa:
        lineas += lineas_de_extras(previas_extras, extras)
    lineas += avisos_extras
    fecha =datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%d %H:%M UTC")
    if not previa:
        lineas = [f"- Primera copia: {len(proto['zc'])} paquetes ZC y {len(proto['cz'])} CZ propios, {len(proto['acoes'])} acciones, "
                  f"{len(rwiki['guias'])} guías y {len(rwiki['notas'])} notas de parche en la wiki."] + lineas
    elif not lineas:
        lineas = ["- Sin cambios en lo que se compara (paquetes, acciones, tipos, atributos del Codex, conteos, guías, novedades y notas, "
                  "también las del servidor)."]
    entrada = f"## {fecha} · cliente {cliente} · wiki {rev}\n\n" + "\n".join(lineas) + "\n"

    cabecera = "# Historial del cliente del juego\n\nLo más nuevo arriba. Lo escribe herramientas/cliente-del-juego.py.\n\n"
    viejo = ""
    try:
        with open(os.path.join(anterior, "HISTORIAL.md"), encoding="utf-8") as f:
            viejo = f.read()
        viejo = viejo[len(cabecera):] if viejo.startswith(cabecera) else viejo
    except OSError:
        pass
    with open(os.path.join(nueva, "HISTORIAL.md"), "w", encoding="utf-8") as f:
        f.write(cabecera + entrada + ("\n" + viejo if viejo else ""))
    with open(os.path.join(nueva, "protocolo.json"), "w", encoding="utf-8") as f:
        json.dump(proto, f, ensure_ascii=False, indent=1)
    with open(os.path.join(nueva, "wiki-resumen.json"), "w", encoding="utf-8") as f:
        json.dump(rwiki, f, ensure_ascii=False, indent=1)
    with open(os.path.join(nueva, "versao.json"), "w", encoding="utf-8") as f:
        json.dump({"cliente": cliente, "wiki": rev, "copiadoEn": fecha, "cargador": v, "motor": motor or motor_antes,
                   "notas": gerado or previa.get("notas"), "extras": huellas}, f, ensure_ascii=False, indent=1)

    tabla = "\n".join(f"| `{r}` | {n:,} |".replace(",", ".") for r, n in archivos)
    texto_motor = f"contenido {motor.get('contenido')}, rev {motor.get('rev')}" if motor else "no se pudo bajar"
    if notas:
        ultima = max(notas_por_clave(notas).values(), key=lambda n: (str(n.get("data") or ""), str(n.get("versao") or "")), default={})
        texto_notas = f"{len(notas['notas'])}, la última {ultima.get('versao')} del {ultima.get('data')} (generadas {gerado})"
    else:
        texto_notas = "no se pudieron bajar"
    with open(os.path.join(nueva, "RESUMEN.md"), "w", encoding="utf-8") as f:
        f.write(f"""# Copia del cliente del juego

- Cliente **{cliente}** · wiki **{rev}** (contenido {manifesto.get('conteudoVersion')}, generada {manifesto.get('geradoEm')}).
- Motor del juego (`wiki/motor-dados.json.gz` y `wiki/motor.js.gz`): {texto_motor}.
  `herramientas/datos-del-motor.py` pasa a la app su bono de clase, sus tablas de clase y los efectos de cada pieza y carta.
- Notas de parche del servidor (`novidades/notas.json`, las de la pestaña de novedades del juego): {texto_notas}.
- Lo que el cliente baja aparte: `datos/` (las fichas de los ítems con peso, rareza, mejor chance de drop, tipo y trabas; qué
  clases usan cada ítem; las áreas de las habilidades), `i18n/` (la traducción oficial del juego al español y al inglés),
  `wiki/exemplos.json` (personajes de ejemplo del motor), `wiki/motor.json` (la revisión del código del motor) y
  `novidades/ultima.json`.
- Copiado el {fecha} por el workflow «Copia del cliente del juego» (cada 6 h mira si cambió).
- `HISTORIAL.md`: qué cambió entre copias (paquetes, acciones, tipos, atributos del Codex, guías, novedades y notas).
- `protocolo.json` y `wiki-resumen.json`: lo extraído de esta copia.
- Los `.gz` se leen con `zcat` (por ejemplo `zcat cliente/Online.js.gz | grep -o "acao:\\`gastar\\`.{{0,200}}"`).
- `cliente-anterior/Online.js.gz`: el de la versión anterior, para comparar funciones.

## Lo último

{entrada}
## Archivos (tamaño sin comprimir, en bytes)

| Archivo | Bytes |
|---|---|
{tabla}
""")
    print(entrada)
    salida(cambio="si", version=cliente)


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2])
