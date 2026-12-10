#!/usr/bin/env python3
"""Regenera nucleo/src/main/resources/roidle/nucleo/tamanos-<packetver>.txt desde el cliente del juego.

Uso:
    curl -o /tmp/Online.js https://play.roclassicidle.com.br/Online.js
    python3 herramientas/generar-tamanos.py /tmp/Online.js 20211103

Saca del cliente la función que arma la tabla de tamaños de 2021 (`init$15`), la corre en Node con
el packetver pedido y escribe la tabla. Si el juego cambia de packetver o agrega paquetes propios,
se corre de nuevo y sale un APK nuevo. Necesita Node.
"""
import json
import pathlib
import subprocess
import sys
import tempfile

if len(sys.argv) != 3:
    sys.exit(__doc__)

cliente, packetver = sys.argv[1], int(sys.argv[2])
fuente = pathlib.Path(cliente).read_text(encoding="utf-8")

inicio = fuente.find("function init$15(e){")
# El nombre del arreglo cambia con cada compilación del cliente (`j` hasta noviembre, `M` en diciembre de 2026): se lee de
# «return M[100]=…» y la función termina en «,M}var ».
import re
nombre = re.match(r"function init\$15\(e\)\{return ([A-Za-z_$][\w$]*)\[", fuente[inicio:inicio + 60]) if inicio >= 0 else None
fin = fuente.find(f",{nombre.group(1)}}}var ", inicio) if nombre else -1
if inicio < 0 or fin < 0:
    sys.exit("No encontré la tabla de tamaños de 2021 (init$15) en el cliente: cambió el armado.")
arreglo = nombre.group(1)
funcion = fuente[inicio:fin + len(f",{arreglo}}}")]

script = (
    f"var {arreglo}=[];" + funcion + "\n"
    f"const t=init$15({packetver});const o={{}};"
    "t.forEach((v,i)=>{if(v!==undefined)o[i]=v});process.stdout.write(JSON.stringify(o));"
)
with tempfile.NamedTemporaryFile("w", suffix=".js", delete=False) as f:
    f.write(script)
salida = subprocess.run(["node", f.name], capture_output=True, text=True, check=True).stdout
tabla = json.loads(salida)

destino = (pathlib.Path(__file__).resolve().parent.parent / "nucleo/src/main/resources/roidle/nucleo"
           / f"tamanos-{packetver}.txt")
lineas = [
    f"# Tamaño de cada paquete que manda el servidor (packetver {packetver}).",
    "# -1 = tamaño variable (viene en los bytes 2-3). Generado por herramientas/generar-tamanos.py.",
]
lineas += [f"{k} {v}" for k, v in sorted(tabla.items(), key=lambda x: int(x[0]))]
destino.write_text("\n".join(lineas) + "\n", encoding="utf-8")
print(f"{len(tabla)} paquetes → {destino}")
