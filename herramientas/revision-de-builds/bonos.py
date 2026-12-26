# Todo lo que le sube el daño a una habilidad concreta según el motor del juego (piezas, cartas, conjuntos), quién lo lleva y de dónde sale, y los
# conjuntos que suben todo golpe a distancia: python3 -I bonos.py <carpeta de trabajo>
import collections, json, re, sys
w = sys.argv[1]; leer = lambda f: json.load(open('%s/%s' % (w, f), encoding='utf8'))
T = leer('cliente-nuevo/motor-dados.json')['tabelas']; J = leer('juego.json'); W = {i['id']: i for i in leer('cliente-nuevo/itens.json')['itens']}
its = dict(T['itens']); NOM = {o[0]: o[1] for o in J['objetos']}; HID = {h['nome']: h['id'] for h in T['habilidades']}
hab = lambda c: J['nombresHabilidades'].get(str(HID.get(c)), c)
nom = lambda it: NOM.get(it['id'], it['name'])
lleva = collections.defaultdict(list)
for b in leer('sale-app.json'):
    for e in b['detalle'][0]['equipo']:
        for i in {e[0], *e[2]}: lleva[i].append(b['id'])

def fuente(i):
    f = (W.get(i) or {}).get('fontes') or {}; out = ['tienda %s z' % l.get('preco') for l in (f.get('lojas') or [])[:1]]
    for d in sorted(f.get('drops') or [], key=lambda d: -d.get('chance', 0))[:2]:
        mapas = sorted(d.get('mapas') or [], key=lambda m: m.get('nivelQueAbre', 0))
        out.append('%s %g %%%s' % (d.get('nome'), d.get('chance', 0) / 100, ' (%s)' % mapas[0].get('mapa') if mapas else ''))
    if f.get('missoes'): out.append('misión')
    out += ['%s' % (c if isinstance(c, str) else c.get('nome') or c.get('id')) for c in (f.get('caixas') or [])[:1]]
    return ' · '.join(out) or 'no sale de ningún lado'

por = collections.defaultdict(list)
for it in its.values():
    s = it.get('script') or ''
    for m in re.finditer(r'bonus2\s+bSkillAtk\s*,\s*"([A-Z0-9_]+)"\s*,\s*([^;]+);', s):
        si = re.findall(r'if\s*\(([^{;]*)\)\s*\{?[^}]*$', s[:m.start()])
        por[m.group(1)].append((m.group(2).strip(), it, ' si ' + si[-1].strip()[:60] if si else ''))
for sk in sorted(por, key=hab):
    print('== %s' % hab(sk))
    for v, it, si in por[sk]:
        tipo = 'carta' if it['type'] == 'Card' else it.get('weaponType') or '/'.join(it.get('locations') or [])
        print('   +%s %%%s · %s [%s] (%s, nivel %s%s) · %s · %s' % (v, si, nom(it), it.get('slots') or 0, tipo, it.get('equipLevelMin') or 1, '' if 'Normal' in (it.get('classes') or ['Normal']) else ', solo trascendidos', fuente(it['id']),
              'la llevan: ' + ', '.join(lleva[it['id']]) if lleva[it['id']] else 'no la lleva ninguna build'))
print('\n%d bonos en %d objetos, para %d habilidades' % (sum(map(len, por.values())), len({x[1]['id'] for v in por.values() for x in v}), len(por)))
print('\n== Conjuntos')
for c in T['combos']:
    e = (c.get('efeito') or {}).get('efeitos') or {}; out = []
    if e.get('danoADistanciaEmPorcento'): out.append('todo golpe a distancia %+d %%' % e['danoADistanciaEmPorcento'])
    out += ['%s %+d %%' % (hab(x['habilidade']), x['porcentagem']) for x in e.get('danoPorHabilidade') or []]
    if out: print('   %s: %s' % (' + '.join(nom(its[p]) if p in its else p for p in c['pecas']), ', '.join(out)))
