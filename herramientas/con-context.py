"""Las funciones de lo guardado con el Context de Android (v1.308, fase 11.1 del plan).

`Preferencias`, `Credenciales` y `LoQueHaceLaApp` guardan con `roidle.caza.Almacenes` (lo que el celular y el servidor comparten). La
pantalla y el servicio de Android las llaman con el Context: por cada función pública que toma `Almacenes` primero, otra con el mismo
nombre y el Context, que le pasa `contexto.almacenes` (las SharedPreferences de siempre). Al agregar o cambiar una de esas funciones:

    python3 -I herramientas/con-context.py

Vuelve a escribir los archivos de SALIDAS (sin cambios si ya estaban al día) y dice cuántas funciones tiene cada uno.
"""
import pathlib
import re
import sys

RAIZ = pathlib.Path(__file__).resolve().parent.parent
APP = RAIZ / "app/src/main/java/roidle/app"
# Lo guardado y tus cuentas están en la caza (v1.310); las funciones con el Context, en la app.
CAZA = RAIZ / "caza/src/main/kotlin/roidle/app"

# El archivo que se escribe, su comentario y, por cada object, su archivo y cómo se llamaba el parámetro con el Context.
SALIDAS = [
    (APP / "PreferenciasConContext.kt",
     """// Lo guardado de la app con el Context de Android (v1.307 y v1.308, fase 11.1 del plan): [Preferencias] y [LoQueHaceLaApp] usan
// [roidle.caza.Almacenes], que en el celular son las SharedPreferences de siempre ([AlmacenesAndroid]). Estas son las mismas funciones
// con el Context, para que la pantalla y el servicio las sigan llamando igual que antes. Las escribe herramientas/con-context.py: una
// por cada una, con los mismos nombres.""",
     [(CAZA / "Preferencias.kt", "c"), (CAZA / "LoQueHaceLaApp.kt", "c")]),
    (APP / "CredencialesConContext.kt",
     """// Tus cuentas con el Context de Android (v1.308, fase 11.1 del plan): [Credenciales] usa [roidle.caza.Almacenes.secreto], que en el
// celular son las preferencias cifradas de siempre ([CuentasCifradas]). Estas son las mismas funciones con el Context, para que la
// pantalla y el servicio las sigan llamando igual que antes. Las escribe herramientas/con-context.py: una por cada una, con los mismos
// nombres.""",
     [(CAZA / "Credenciales.kt", "contexto")]),
]


def parametros(texto):
    """La lista de parámetros, partida por las comas de primer nivel."""
    partes, nivel, actual = [], 0, ""
    for ch in texto:
        if ch in "(<[{":
            nivel += 1
        elif ch in ")>]}":
            nivel -= 1
        if ch == "," and nivel == 0:
            partes.append(actual)
            actual = ""
        else:
            actual += ch
    if actual.strip():
        partes.append(actual)
    return [re.sub(r"\s+", " ", p).strip() for p in partes if p.strip()]


def funciones(ruta, contexto):
    """Las líneas con el Context de las funciones del object de [ruta], y los nombres que pueden hacer falta importar."""
    t = ruta.read_text(encoding="utf-8")
    objeto = re.search(r"^object (\w+) \{", t, re.M).group(1)
    anidadas = set(re.findall(r"^    (?:data |enum |sealed )?class (\w+)", t, re.M))
    importables = {}
    for m in re.finditer(r"^import ([\w.]+)$", t, re.M):
        if m.group(1) != "roidle.caza.Almacenes":
            importables[m.group(1).rsplit(".", 1)[1]] = m.group(1)
    pkg = re.search(r"^package ([\w.]+)", t, re.M).group(1)
    for n in anidadas:
        importables[n] = f"{pkg}.{objeto}.{n}"
    lineas = []
    for m in re.finditer(r"^    ((?:@\w+ )*)((?:private |internal |public )?)(?:inline )?fun (\w+)\(", t, re.M):
        visibilidad = m.group(2).strip()
        if visibilidad == "private":
            continue
        nombre = m.group(3)
        i = j = m.end()
        nivel = 1
        while nivel:
            if t[j] == "(":
                nivel += 1
            elif t[j] == ")":
                nivel -= 1
            j += 1
        ps = parametros(t[i:j - 1])
        primero = re.match(r"(\w+): (Almacenes\??)(?: = .*)?$", ps[0]) if ps else None
        if not primero:
            continue
        anulable = primero.group(2).endswith("?")
        resto = ps[1:]
        nombres = [re.match(r"(?:vararg )?(\w+):", p).group(1) for p in resto]
        decl = ", ".join([f"{contexto}: Context" + ("?" if anulable else "")] + resto)
        llamada = ", ".join([contexto + ("?." if anulable else ".") + "almacenes"] + nombres)
        pre = visibilidad + " " if visibilidad else ""
        lineas.append(f"{pre}fun {objeto}.{nombre}({decl}) = {nombre}({llamada})")
    return objeto, lineas, importables


def main():
    for salida, comentario, fuentes in SALIDAS:
        bloques, importar = [], {"android.content.Context"}
        total = 0
        for ruta, contexto in fuentes:
            objeto, lineas, importables = funciones(ruta, contexto)
            texto = "\n".join(lineas)
            for simple, completo in importables.items():
                if re.search(r"\b" + re.escape(simple) + r"\b", texto):
                    importar.add(completo)
            bloques.append(texto)
            total += len(lineas)
            print(f"{salida.name}: {objeto}, {len(lineas)} funciones")
        nuevo = ("package roidle.app\n\n" + "\n".join(f"import {i}" for i in sorted(importar)) + "\n\n" + comentario + "\n\n"
                 + "\n\n".join(bloques) + "\n")
        if not salida.exists() or salida.read_text(encoding="utf-8") != nuevo:
            salida.write_text(nuevo, encoding="utf-8")
            print(f"  escrito ({total} funciones)")
        else:
            print("  sin cambios")
    return 0


if __name__ == "__main__":
    sys.exit(main())
