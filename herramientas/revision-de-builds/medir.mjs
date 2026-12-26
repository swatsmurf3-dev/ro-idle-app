// Cada build a nivel 95 con el motor del juego: con sus atributos y con los que usa la comunidad, cada golpe (el normal, los de la build y los del
// Bot de la comunidad) y la «lista» (el mejor golpe aprendido contra cada monstruo), sin y con Poción Azul, en dos mapas tranquilos y dos duros.
// La corre rehacer.sh: node medir.mjs <parte> <partes> [ids]. Deja sale/<ETIQ><build>.json. Lo que se le pide, por variables de entorno: LEEME.md.
import { B, fs, NIVEL, PANEL, BUILDS, HAB, REQ, PRECIO, porNivel, refino, leer, guardar, preparar, elegirMunicion, cazar, golpear } from './comun.mjs';
const env = process.env, VARS = env.VARIANTES ? leer(env.VARIANTES) : {};
const K = ['for', 'agi', 'vit', 'int', 'des', 'sor'];
const r2 = x => x == null || !isFinite(x) ? null : Math.round(x * 100) / 100;
/** Unos atributos de la comunidad llevados a los puntos del nivel, en la misma proporción; lo que sobra, al más alto que aún sube. */
function aNivel(p) {
  const pts = B.puntos(NIVEL), con = f => p.map(x => Math.max(1, Math.min(99, 1 + Math.round((x - 1) * f))));
  let lo = 0, hi = 2; for (let i = 0; i < 40; i++) { const f = (lo + hi) / 2; if (B.costo(con(f)) <= pts) lo = f; else hi = f; }
  let v = con(lo), cambio = true; const orden = p.map((x, i) => [x, i]).sort((a, b) => b[0] - a[0]).map(x => x[1]);
  while (cambio) { cambio = false; for (const i of orden) { if (p[i] <= 1 || v[i] >= 99) continue; const w = v.slice(); w[i]++; if (B.costo(w) <= pts) { v = w; cambio = true; break; } } }
  return v;
}
/** El equipo de la build sin las piezas [quita] y con las [pone] en su lugar. */
function cambiar(equipo, { quita = [], pone = [] }) {
  const eq = equipo.slice(); let en = null;
  for (const id of quita) { const i = eq.findIndex(e => e.id === id); if (i < 0) throw new Error(`la build ya no lleva la pieza ${id}: revisar la variante`); en ??= i; eq.splice(i, 1); }
  eq.splice(en ?? eq.length, 0, ...pone.map(e => ({ id: e.id, refino: e.refino ?? refino(B.ITEM.get(e.id)), cartas: e.cartas ?? [] })));
  return eq;
}
for (const b of BUILDS) {
  const t0 = Date.now(), { d, job, com, skills, jobNivel, equipo, status, extra, amm } = preparar(b), VB = VARS[b.id] ?? {};
  let golpes = [{ sk: null }];
  for (const [i, n] of b.ofensivas.map(x => x.split(':'))) { const sk = B.SKILL_COD.get(+i); if (sk) golpes.push({ sk, nv: +n }); }
  for (const [sk, nv] of Object.entries(VB.extra ?? {})) if (!golpes.some(x => x.sk === sk)) golpes.push({ sk, nv, falta: true });
  for (const { id: sk } of (com?.bot?.golpes ?? []).filter(g => g.pct >= 10).slice(0, 4)) if (!golpes.some(x => x.sk === sk) && HAB.get(sk)?.tipoAlvo === 'Attack') golpes.push({ sk, nv: skills[sk] || HAB.get(sk).nivelMaximo, falta: !skills[sk] });
  if (env.GOLPES) golpes = golpes.filter(g => !g.sk || env.GOLPES.split(',').includes(g.sk));
  const variantes = [{ nombre: 'app', atr: d.atr, equipo }];
  for (const v of VB.equipos ?? []) variantes.push({ nombre: v.nombre, flecha: v.flecha, atr: v.atr ?? d.atr, equipo: cambiar(equipo, v) });
  if (env.PERFILES && com?.atributos) for (const p of [com.atributos.principal, ...(com.atributos.outrosPerfis ?? [])].filter(p => p?.pct >= 8).slice(0, 3)) {
    const de = K.map(k => p.valores[k]); variantes.push({ nombre: `com ${p.rotulo} ${p.pct}%`, atr: aNivel(de), de, equipo }); }
  const err = new Set(), res = { id: b.id, job, jobNivel, status, golpes, variantes: [] };
  for (const v of variantes) {
    const base = { job, nivel: NIVEL, jobNivel, atr: v.atr, skills: { ...skills, ...Object.fromEntries(golpes.filter(g => g.falta).map(g => [g.sk, g.nv])) }, equipo: v.equipo, extra };
    const snap = a => B.personaje({ ...base, municion: a }), mun = elegirMunicion(amm, v.equipo, snap, status, v.flecha), cache = new Map();
    const una = (g, azul, m) => {
      const k = [g.sk, azul && !!g.sk, m.id, m.mapa].join('|'); if (cache.has(k)) return cache.get(k);
      let out = null; const nom = g.sk ?? 'normal', mu = mun.de(g, m.mapa);
      try { const x = cazar(g, snap(mu), m.id, status, azul && !!g.sk, e => err.add(`${nom}: ${e.slice(0, 110)}`));
        if (x) { const q = g.sk ? REQ(g.sk).quantidadeMunicao : 0, tiros = x.usos * (typeof q === 'number' ? q : porNivel(q, g.nv));
          out = { sk: g.sk, t: x.t, azul: x.azul, blanca: x.blanca, cae: x.cae, zeny: g.sk ? x.usos * porNivel(REQ(g.sk).custoZeny, g.nv) : 0, zAmmo: g.sk ? tiros * (PRECIO.get(mu) ?? 0) : 0 }; } }
      catch (e) { err.add(`${nom}: ${String(e.message).slice(0, 110)}`); }
      cache.set(k, out); return out;
    };
    /** En cada mapa, lo que sale con el golpe que [elige] diga contra cada monstruo. */
    const fila = elige => PANEL.map(P => {
      const s = { exp: 0, t: 0, seg: 0, azul: 0, blanca: 0, zeny: 0, zAmmo: 0, cae: 0, sin: 0 }, de = {};
      for (const m of P.mobs) { const x = elige(m); if (!x) return { mapa: P.mapa, ok: false }; const r = x.r ?? x, w = m.w;
        s.exp += w * m.exp; s.t += w * (r.t * 1.02 + P.busca); s.seg += w * r.t; if (x.sin) s.sin += w; for (const k of ['azul', 'blanca', 'zeny', 'zAmmo', 'cae']) s[k] += w * r[k]; de[r.sk ?? 'normal'] = r2((de[r.sk ?? 'normal'] ?? 0) + w); }
      const h = 3600 / s.t, H = k => Math.round(s[k] * h);
      return { mapa: P.mapa, ok: true, exp: H('exp'), abates: Math.round(h), seg: r2(s.seg), azulH: H('azul'), blancaH: H('blanca'), zenyH: H('zeny'), ammoZH: H('zAmmo'), cae: r2(s.cae), sin: r2(s.sin), de };
    });
    const filas = [];
    // Un golpe que no mata a un monstruo (inmune, sin SP) lo termina el golpe normal: cuenta en «sin».
    for (const g of golpes) for (const azul of g.sk ? [false, true] : [false]) filas.push({ sk: g.sk, nv: g.nv ?? null, falta: !!g.falta, azul, mapas: fila(m => { const r = una(g, azul, m); if (r) return r; const q = una(golpes[0], false, m); return q && { r: q, sin: true }; }) });
    for (const azul of [false, true]) filas.push({ sk: 'lista', nv: null, falta: false, azul, mapas: fila(m => golpes.filter(g => !g.falta).map(g => una(g, azul, m)).filter(Boolean).reduce((a, r) => !a || r.t < a.t ? r : a, null)) });
    // El daño: por uso de cada habilidad y por segundo del golpe normal, repartido por los monstruos de los mapas.
    const danos = {}; let stats = null;
    for (const g of golpes) { let dn = 0; for (const P of PANEL) for (const m of P.mobs) try { const r = golpear(g, snap(mun.de(g, m.mapa)), m.id, status); if (!r.ok) dn = NaN; else { dn += m.w * (g.sk ? r.media : r.dps) / PANEL.length; stats ??= r.stats; } } catch { dn = NaN; } danos[g.sk ?? 'normal'] = isNaN(dn) ? null : Math.round(dn); }
    res.variantes.push({ nombre: v.nombre, atr: v.atr, de: v.de ?? null, hp: stats?.hp, sp: stats?.sp, aspd: stats?.aspd, danos, equipo: v.equipo.map(e => ({ ...e, nombre: B.nombreObjeto(e.id), cartas: (e.cartas ?? []).map(c => B.nombreObjeto(c)) })), municion: mun.elegidas(), filas });
  }
  res.err = [...err].slice(0, 12);
  guardar(`sale/${env.ETIQ ?? ''}${b.id}.json`, res);
  console.log(`${b.id} ${job} ${res.variantes.length} variantes × ${golpes.length} golpes · ${Math.round((Date.now() - t0) / 1000)} s${res.err.length ? ' · ' + res.err.join(' | ').slice(0, 260) : ''}`);
}
