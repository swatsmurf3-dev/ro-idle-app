#!/usr/bin/env python3
"""Importa metadata factual de la wiki archivada; no ejecuta JS ni descarga código ejecutable."""
import argparse, json, pathlib, re
p=argparse.ArgumentParser()
p.add_argument("db",type=pathlib.Path)
p.add_argument("output",type=pathlib.Path)
a=p.parse_args()
raw=a.db.read_text(encoding="utf-8").strip()
match=re.fullmatch(r"window\.DB\s*=\s*(\{.*\})\s*;?",raw,re.S)
if not match: raise SystemExit("Formato de DB no reconocido")
d=json.loads(match.group(1))
skills=d["skills"]
if len(skills)<400: raise SystemExit("Catálogo incompleto")
status={"ok":"combate","fora":"fuera","nao":"no_implementada"}
out={"fuente":"Luscaswolf/Ragnarokwiki@1717e603ac8c58ef2776cee52883e1097fb0fb10","skills":{},"clases":{}}
for k,v in skills.items():
    out["skills"][str(int(k))]={"codigo":str(v.get("code","")),"nombre":str(v.get("n","")),"max":int(v.get("max") or 0),"estado":status.get(v.get("st"),"desconocido")}
for k,c in d["classes"].items():
    tree=c.get("tree") or []
    names={skills.get(str(row[0]),{}).get("n"):row[0] for row in tree if row and row[0] is not None}
    reqs={}
    for row in tree:
        if len(row)<3 or row[0] is None: continue
        sid,_,pre=row[:3]
        resolved=[]
        for part in str(pre or "").split(","):
            m=re.fullmatch(r"\s*(.*?)\s+(\d+)\s*",part)
            if m and m.group(1) in names and names[m.group(1)] is not None:
                resolved.append([int(names[m.group(1)]),int(m.group(2))])
        reqs[str(int(sid))]={"requisitos":resolved,"texto":str(pre or "")}
    out["clases"][str(k)]=reqs
a.output.parent.mkdir(parents=True,exist_ok=True)
tmp=a.output.with_suffix(".tmp")
tmp.write_text(json.dumps(out,ensure_ascii=False,separators=(",",":")),encoding="utf-8")
tmp.replace(a.output)
print(f"Importadas {len(out['skills'])} habilidades y {len(out['clases'])} árboles")
