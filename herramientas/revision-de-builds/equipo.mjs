// El equipo de la app contra el que más usa la comunidad, pieza por pieza, y las runas típicas: cada build a nivel 95 con sus atributos, el golpe
// que gana en la lista con Poción Azul (lo dejó medir.mjs) y Poción Azul, en los cuatro mapas. node equipo.mjs <parte> <partes> [ids]. Deja eq/<build>.json.
import { B, NIVEL, PANEL, BUILDS, leer, guardar, preparar, refino, elegirMunicion, cazar, golpear } from './comun.mjs';
const POS = { Right_Hand: 'arma', Left_Hand: 'escudo', Both_Hand: 'arma', Head_Top: 'topo', Head_Mid: 'meio', Head_Low: 'baixo', Armor: 'armadura', Garment: 'capa', Shoes: 'calcado', Right_Accessory: 'acessorio', Left_Accessory: 'acessorio', Both_Accessory: 'acessorio' };
const DOS = /2h|Bow|Katar|Rifle|Gatling|Shotgun|Grenade|Huuma|Musical|Whip|Revolver/;
/** Dónde va una pieza; un arma de dos manos lleva además «dosmanos». */
const ocupa = it => { const l = it.locations ?? [], s = new Set(l.map(x => POS[x]).filter(Boolean)); if (it.type !== 'Weapon') return s;
  s.delete('escudo'); s.add('arma'); if (l.includes('Both_Hand') || (l.includes('Right_Hand') && l.includes('Left_Hand') && DOS.test(it.weaponType ?? ''))) s.add('dosmanos'); return s; };
const r1 = x => x == null || !isFinite(x) ? null : Math.round(x * 10) / 10;
const pct = (a, b) => a && b ? r1((a / b - 1) * 100) : null;
for (const b of BUILDS) {
  const t0 = Date.now(), { d, job, com, skills, jobNivel, equipo, status, extra, amm } = preparar(b), rev = leer(`sale/${b.id}.json`), de = {};
  for (const m of rev.variantes[0].filas.find(f => f.sk === 'lista' && f.azul).mapas) if (m.ok) for (const [k, w] of Object.entries(m.de)) de[k] = (de[k] ?? 0) + w;
  const gana = Object.entries(de).sort((a, c) => c[1] - a[1])[0]?.[0] ?? 'normal';
  const g = gana === 'normal' ? { sk: null } : { sk: gana, nv: rev.golpes.find(x => x.sk === gana)?.nv ?? skills[gana] };
  const medir = (eq, runas) => {
    const snap = a => { const s = B.personaje({ job, nivel: NIVEL, jobNivel, atr: d.atr, skills, extra, equipo: eq, municion: a }); let arma = false, cuerpo = false;
      if (runas) s.equipment.forEach((e, i) => { const it = B.ITEM.get(eq[i].id);
        if (it.type === 'Weapon' && !arma && runas.arma.length) { e.options = runas.arma; arma = true; } else if ((it.locations ?? []).includes('Armor') && !cuerpo && runas.armadura.length) { e.options = runas.armadura; cuerpo = true; } });
      return s; };
    const mun = elegirMunicion(amm, eq, snap, status); let hp = null, sp = null, dano = 0;
    const out = PANEL.map(P => { const s = { exp: 0, t: 0, azul: 0, sin: 0, cae: 0 };
      for (const m of P.mobs) { const caza = q => { try { return cazar(q, snap(mun.de(q, P.mapa)), m.id, status, true); } catch { return null; } };
        let x = caza(g); if (!x && g.sk) { s.sin += m.w; x = caza({ sk: null }); } if (!x) return null;
        s.exp += m.w * m.exp; s.t += m.w * (x.t * 1.02 + P.busca); s.azul += m.w * x.azul; s.cae += m.w * x.cae; }
      return { exp: 3600 * s.exp / s.t, azul: s.azul * 3600 / s.t, sin: s.sin, cae: s.cae }; });
    for (const P of PANEL) for (const m of P.mobs) try { const r = golpear(g, snap(mun.de(g, P.mapa)), m.id, status); if (r.ok) { dano += m.w * (g.sk ? r.media : r.dps) / PANEL.length; hp ??= r.stats?.hp ?? null; sp ??= r.stats?.sp ?? null; } } catch {}
    const med = (i, k) => out[i] && out[i + 1] ? (out[i][k] + out[i + 1][k]) / 2 : null;
    return { F: med(0, 'exp'), D: med(2, 'exp'), azF: med(0, 'azul'), dano, hp, sp, sin: Math.max(...out.map(o => o?.sin ?? 0)), caeD: Math.max(out[2]?.cae ?? 0, out[3]?.cae ?? 0) };
  };
  const base = medir(equipo), dif = r => ({ dF: pct(r.F, base.F), dD: pct(r.D, base.D), dDano: pct(r.dano, base.dano), hp: r.hp, sp: r.sp, azF: Math.round(r.azF ?? 0), sin: r1(r.sin), caeD: r1(r.caeD) });
  const pos = equipo.map(e => ocupa(B.ITEM.get(e.id))), dosManos = pos.some(x => x.has('dosmanos')), vars = [];
  const escudo = (com?.equipamento ?? []).find(x => x.slot === 'escudo')?.principal;
  for (const sl of com?.equipamento ?? []) { if (sl.slot === 'municao' || (sl.slot === 'escudo' && dosManos)) continue;
    for (const p of [sl.principal, ...(sl.alternativas ?? [])].filter(p => p?.pct >= 8).slice(0, 2)) {
      const it = B.ITEM.get(p.id); if (!it) continue; const oc = ocupa(it), v = { slot: sl.slot, id: p.id, nombre: B.nombreObjeto(p.id), pct: p.pct }; vars.push(v);
      if (equipo.some(e => e.id === p.id)) { v.igual = true; continue; }
      let eq, quita, ya = false;
      if (sl.slot === 'acessorio') { quita = pos.map(x => x.has('acessorio')); eq = equipo.filter((_, i) => !quita[i]).concat([0, 1].map(() => ({ id: p.id, refino: 0, cartas: [] }))); }
      else {
        quita = pos.map(x => { if (sl.slot !== 'arma') return [...oc].some(k => k !== 'dosmanos' && x.has(k)) || (sl.slot === 'escudo' && x.has('dosmanos')); if (x.has('arma') && !ya) return ya = true; return oc.has('dosmanos') && (x.has('escudo') || x.has('arma')); });
        const viejo = equipo.find((_, i) => quita[i] && pos[i].has(sl.slot === 'arma' ? 'arma' : [...oc][0]));
        eq = equipo.filter((_, i) => !quita[i]).concat([{ id: p.id, refino: refino(it), cartas: (viejo?.cartas ?? []).slice(0, it.slots ?? 0) }]);
        if (sl.slot === 'arma' && dosManos && !oc.has('dosmanos') && escudo && B.ITEM.get(escudo.id)) eq.push({ id: escudo.id, refino: 4, cartas: [] });
      }
      v.por = equipo.filter((_, i) => quita[i]).map(e => B.nombreObjeto(e.id)).join(' + ');
      try { Object.assign(v, dif(medir(eq))); } catch (e) { v.error = String(e.message).slice(0, 80); }
    } }
  // Las runas típicas de la comunidad: las que tiene el 30 % o más en el cuerpo y el 10 % o más en el arma, con su valor típico.
  const num = s => Math.abs(parseFloat(String(s).replace(',', '.').replace(/[^0-9.\-]/g, ''))) || 0;
  const ru = (k, min) => [...(com?.runas?.[k]?.principais ?? []), ...(com?.runas?.[k]?.alternativas ?? [])].filter(x => x.pct >= min).map(x => ({ index: x.id, value: num(x.valorTipico), param: 0 }));
  let runas = { arma: ru('arma', 10), armadura: ru('armadura', 30) }; try { runas = { ...runas, ...dif(medir(equipo, runas)) }; } catch (e) { runas.error = String(e.message).slice(0, 100); }
  guardar(`eq/${b.id}.json`, { id: b.id, job, golpe: g.sk, base: { F: Math.round(base.F), D: base.D && Math.round(base.D), azF: Math.round(base.azF ?? 0), hp: base.hp, sp: base.sp }, vars, runas });
  console.log(`${b.id} ${job} ${g.sk ?? 'normal'} · ${vars.length} piezas · ${Math.round((Date.now() - t0) / 1000)} s`);
}
