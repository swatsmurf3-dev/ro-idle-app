# Lo que midieron medir.mjs y equipo.mjs, en texto: python3 -I resumen.py <carpeta de trabajo> [ficheros de sale/ sin .json]
# Con nombres (monge-combo, combo_monge-combo), solo el detalle de esos. EXP en millones por hora: F, los dos mapas tranquilos; D, los dos duros.
import glob, json, os, sys
w = sys.argv[1]; J = json.load(open(w + '/juego.json', encoding='utf8'))
HID = {h['nome']: h['id'] for h in json.load(open(w + '/cliente-nuevo/motor-dados.json', encoding='utf8'))['tabelas']['habilidades']}
hab = lambda c: {None: 'golpe normal', 'normal': 'golpe normal', 'lista': 'LISTA'}.get(c) or J['nombresHabilidades'].get(str(HID.get(c)), c)
F, D = ['nyd_dun01', 'spl_fild02'], ['abbey03', 'schg_dun01']

def val(f, mapas):
    ms = [m for m in f['mapas'] if m['mapa'] in mapas and m['ok']]
    if len(ms) < len(mapas): return None
    r = {k: sum(m[k] for m in ms) / len(ms) for k in ('exp', 'azulH', 'blancaH', 'zenyH', 'ammoZH')}
    return dict(r, cae=max(m['cae'] for m in ms), sin=max(m['sin'] for m in ms))
def fila(v, sk, azul): return next((f for f in v['filas'] if f['sk'] == sk and (sk is None or f['azul'] == azul)), None)
def lista(v, azul, mapas=F): return val(fila(v, 'lista', azul), mapas)
def m(x): return '   —  ' if not x else '%5.2f%s' % (x['exp'] / 1e6, '†' if x['cae'] >= .5 else '~' if x['sin'] >= .5 else ' ')
def pct(a, b): return '—' if not a or not b else '%+.0f %%' % ((b['exp'] / a['exp'] - 1) * 100)

def detalle(r):
    print('\n== %s · %s' % (r['id'], r['job']))
    for v in r['variantes']:
        print('  %s · atributos %s · HP %s SP %s · %s +%s %s' % (v['nombre'], v['atr'], v['hp'], v['sp'], v['equipo'][0]['nombre'], v['equipo'][0]['refino'], v['equipo'][0]['cartas']))
        for sk in dict.fromkeys(f['sk'] for f in v['filas']):
            f0 = fila(v, sk, False); f1 = fila(v, sk, True); b = val(f1, F); d = v['danos'].get(sk or 'normal') if sk != 'lista' else None
            print('    %-30s daño %7s | F sin Azul %s con %s (%4.0f Azules, %7.0f z de la habilidad, %6.0f z de munición) | D sin %s con %s' % (hab(sk) + (' (no aprendida)' if f0['falta'] else ''), '' if d is None else d, m(val(f0, F)), m(b), b['azulH'] if b else 0, b['zenyH'] if b else 0, b['ammoZH'] if b else 0, m(val(f0, D)), m(val(f1, D))))
        for mapa in [x['mapa'] for x in v['filas'][0]['mapas'] if x['mapa'] not in F + D] and [x['mapa'] for x in v['filas'][0]['mapas']]:
            print('    · %-32s %s' % (J['mapas'][mapa]['n'], ' | '.join('%s %s/%s' % (hab(sk), *(m(val(fila(v, sk, a), [mapa])) for a in (False, True))) for sk in dict.fromkeys(f['sk'] for f in v['filas']))))
    if r['err']: print('  avisos:', ' | '.join(r['err']))

if sys.argv[2:]:
    print('† cae contra la mitad o más de los monstruos · ~ el golpe no mata a la mitad o más y los termina el golpe normal')
    for i in sys.argv[2:]: detalle(json.load(open('%s/sale/%s.json' % (w, i), encoding='utf8')))
    sys.exit()

app = {b['id']: b for b in json.load(open(w + '/sale-app.json', encoding='utf8'))}
R = {i: json.load(open('%s/sale/%s.json' % (w, i), encoding='utf8')) for i in app if os.path.exists('%s/sale/%s.json' % (w, i))}
print('LAS BUILDS CON EL MOTOR DEL JUEGO (nivel 95, su mejor golpe contra cada monstruo) Y LO QUE CALCULA LA APP\n')
PESO = {'SEGURO': 1, 'POCIONES': 1, 'ARRIESGADO': .5}
filas = []
for i, r in R.items():
    v = r['variantes'][0]; ms = {x['mapa']: x for d in app[i]['detalle'] for x in d['mapas']}; hay = all(k in ms for k in F)
    filas.append((i, lista(v, False), lista(v, True), lista(v, False, D), lista(v, True, D), sum(ms[k]['expG'] for k in F) / 2 if hay else None, sum(ms[k]['expG'] * PESO.get(ms[k]['riesgoG'], 0) for k in F) / 2 if hay else None, app[i].get('horas')))
for i, a, b, c, d, g, _, h in sorted(filas, key=lambda x: -(x[2]['exp'] if x[2] else 0)):
    print('  %-24s F %s con Azul %s (%4.0f) | D %s con Azul %s | la app F %s, motor ÷ app %s | horas %s' % (i, m(a), m(b), b['azulH'] if b else 0, m(c), m(d), '%5.2f' % (g / 1e6) if g else '  —  ', '%.1f' % (a['exp'] / g) if a and g else '—', h))

def rangos(d): return {k: n for n, k in enumerate(sorted(d, key=lambda k: -d[k]))}
def orden(a, b):
    ks = [k for k in a if k in b]; n = len(ks)
    if n < 3: return None
    x, y = rangos({k: a[k] for k in ks}), rangos({k: b[k] for k in ks})
    return round(1 - 6 * sum((x[k] - y[k]) ** 2 for k in ks) / (n * (n * n - 1)), 2)
sin, con = {x[0]: x[1]['exp'] for x in filas if x[1]}, {x[0]: x[2]['exp'] for x in filas if x[2]}
print('\n¿ORDENAN IGUAL? (1: el mismo orden; 0: nada que ver; −1: al revés) · contra el motor sin Azul / con Azul')
for n, d in (('la app en esos mapas, sin su riesgo', {x[0]: x[5] for x in filas if x[5]}), ('la app en esos mapas, con su riesgo', {x[0]: x[6] for x in filas if x[5]}), ('los tiers (horas hasta el 99)', {x[0]: -x[7] for x in filas if x[7]})):
    print('  %-38s %s / %s' % (n, orden(d, sin), orden(d, con)))

print('\nLOS ATRIBUTOS DE LA COMUNIDAD EN LUGAR DE LOS DE LA APP (EXP en los mapas tranquilos)')
for i, r in R.items():
    v0 = r['variantes'][0]
    for v in r['variantes'][1:]:
        if v['de']: print('  %-24s %-22s %s: sin Azul %s, con Azul %s' % (i, v['nombre'], v['atr'], pct(lista(v0, False), lista(v, False)), pct(lista(v0, True), lista(v, True))))

E = [json.load(open(f, encoding='utf8')) for f in sorted(glob.glob(w + '/eq/*.json'))]
if E:
    p = [(r, v) for r in E for v in r['vars'] if not v.get('error')]; n = [x for x in p if not x[1].get('igual')]
    s = lambda x: '—' if x is None else '%+.0f %%' % x
    print('\nLAS PIEZAS DE LA COMUNIDAD EN LUGAR DE LAS DE LA APP: %d probadas, %d iguales · las que suben el daño o la EXP 3 %% o más' % (len(n), len(p) - len(n)))
    for r, v in n:
        if max(v['dF'] or 0, v['dDano'] or 0) >= 3: print('  %-24s %s (%d %%) por %s: daño %s, EXP F %s, D %s' % (r['id'], v['nombre'], v['pct'], v['por'] or 'nada', s(v['dDano']), s(v['dF']), s(v['dD'])))
    print('\nLAS RUNAS TÍPICAS DE LA COMUNIDAD, PUESTAS')
    for r in E: print('  %-24s %s: daño %s, EXP F %s, D %s' % (r['id'], hab(r['golpe']), s(r['runas'].get('dDano')), s(r['runas'].get('dF')), s(r['runas'].get('dD'))))
print('\nDetalle de una build, golpe por golpe: resumen.py <carpeta> <build>')
for r in R.values():
    if r['err']: print('  avisos de %s: %s' % (r['id'], ' | '.join(r['err'])[:300]))
