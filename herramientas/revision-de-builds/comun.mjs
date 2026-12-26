// Lo que comparten medir.mjs y equipo.mjs: las builds de la app, la comunidad, los mapas de prueba y la munición. rehacer.sh lo copia a la
// carpeta de trabajo, junto al motor del juego y sus datos (builds/base.mjs es el de herramientas/builds-calculadas).
import * as B from './builds/base.mjs';
import fs from 'fs';
export { B, fs };
const AQUI = new URL('./', import.meta.url), env = process.env;
export const leer = p => JSON.parse(fs.readFileSync(new URL(p, AQUI), 'utf8'));
export const guardar = (p, x) => { const u = new URL(p, AQUI); fs.mkdirSync(new URL('./', u), { recursive: true }); fs.writeFileSync(u, JSON.stringify(x)); };

export const NIVEL = +(env.NIVEL ?? 95), SEM = [20260905, 20260906], JAN = 30000;
export const MAPAS = (env.MAPAS ?? 'nyd_dun01,spl_fild02,abbey03,schg_dun01').split(',');   // dos tranquilos y dos duros
const [,, parte = '0', partes = '1', ids = ''] = process.argv;
// BUILD: una build de fuera de la app, como variantes/francotirador.json ({build, detalle}); sin ella, las que volcó ElegirEquipo.
const suelta = env.BUILD ? leer(env.BUILD) : null;
const todas = suelta ? [suelta.build] : leer('builds.json').filter(b => b.nivel === 95);
export const BUILDS = ids ? todas.filter(b => ids.split(',').includes(b.id)) : todas.filter((_, i) => i % +partes === +parte);
export const BASE = suelta ? new Map([[suelta.build.id, suelta.detalle]]) : new Map(leer('sale-app.json').map(x => [x.id, x.detalle[0]]));
export const comunidad = clase => { try { return leer(`comunidad/${clase}.json`).faixas['90-99'] ?? null; } catch { return null; } };

const JUEGO = leer('juego.json');
export const HAB = new Map(B.D.tabelas.habilidades.map(h => [h.nome, h]));
export const REQ = s => { const h = HAB.get(s); return !h ? {} : typeof h.requisitos === 'string' ? JSON.parse(h.requisitos) : (h.requisitos ?? {}); };
export const porNivel = (v, nv) => v == null ? 0 : ((v.uniforme ? v.valorUnico : v.porNivel?.[nv - 1]) ?? 0);

/** Los monstruos de cada mapa con su peso (sin los que hay menos de 5) y lo que tarda la app en encontrar uno. */
export const PANEL = MAPAS.map(m => {
  const sp = (JUEGO.mapas[m].sp ?? []).filter(([id, n]) => n >= 5 && B.ficha(id)), total = sp.reduce((s, x) => s + x[1], 0);
  return { mapa: m, busca: 1.5 + 90 / total, mobs: sp.map(([id, n]) => ({ id, mapa: m, w: n / total, exp: B.MONS.get(id)?.exp?.base ?? 0 })) };
});

/** Los buffs propios que van encendidos (los que la build aprendió). «Imbuir Veneno», no: no hiere a los muertos vivientes. */
const BUFFS = new Set(`KN_TWOHANDQUICKEN CR_SPEARQUICKEN LK_CONCENTRATION LK_AURABLADE BS_ADRENALINE BS_OVERTHRUST BS_WEAPONPERFECT BS_MAXIMIZE MC_LOUD
  AC_CONCENTRATION SN_SIGHT SN_WINDWALK ASC_EDP HW_MAGICPOWER AL_BLESSING AL_INCAGI PR_GLORIA PR_IMPOSITIO PR_MAGNIFICAT AL_ANGELUS MO_EXPLOSIONSPIRITS
  GS_MADNESSCANCEL GS_ADJUSTMENT GS_INCREASING GS_GATLINGFEVER NJ_NEN PF_DOUBLECASTING MG_ENERGYCOAT WS_CARTBOOST WS_OVERTHRUSTMAX`.split(/\s+/));
const NINJA = [13250, 13251, 13252, 13253, 13254, 13255, 13256, 13257, 13258, 13259];
/** El refino de herramientas/equipo-medido: arma +7, cuerpo y arriba de la cabeza +4, accesorios y lo demás de la cabeza +0. */
export const refino = it => { if (it.refineable === false) return 0; if (it.type === 'Weapon') return 7; const l = it.locations ?? []; return l.some(x => /Accessory|Head_Mid|Head_Low/.test(x)) && !l.includes('Head_Top') ? 0 : 4; };

/** La build como la arma la app: clase, habilidades, equipo, buffs y munición posible. */
export function preparar(b) {
  const d = BASE.get(b.id), job = d.clase;
  const skills = {}; for (const [i, n] of Object.entries(b.niveles)) { const c = B.SKILL_COD.get(+i); if (c && c !== 'NV_BASIC') skills[c] = n; }
  return { d, job, com: comunidad(job), skills, jobNivel: +(env.JOBNIVEL ?? 0) || (B.CLASES.get(job)?.nivelClasseMax ?? 50),
    equipo: d.equipo.map(([id, , cartas]) => ({ id, refino: refino(B.ITEM.get(id)), cartas })),
    status: Object.keys(skills).filter(s => BUFFS.has(s) && HAB.get(s)?.status).map(s => { const e = HAB.get(s).status; return { status: e[0].toUpperCase() + e.slice(1).toLowerCase(), nivel: skills[s] }; }),
    extra: /Merchant|Blacksmith|Alchemist|Whitesmith|Creator/.test(job) ? { temCarrinho: true, pesoDoCarrinho: 8000 } : {},
    amm: (b.municion.length ? b.municion : [null]).concat(/Ninja/.test(job) ? NINJA : []) };
}

// La regla de compra de la app (Municion.kt): la barata de la plaza (hasta 8 z), una cara que hace conjunto con el arma, o cualquiera si no
// hay barata. Si cambia esa regla, cambiarla acá.
export const PRECIO = new Map();
for (const t of JUEGO.tiendas) if (t.mapa === 'prontera') for (const [i, p] of t.items) if (p > 0 && (!PRECIO.has(i) || p < PRECIO.get(i))) PRECIO.set(i, p);
const BARATA = 8, CONJ = B.D.tabelas.combos.filter(c => (c.efeito?.efeitos?.danoADistanciaEmPorcento ?? 0) > 0);
const haceConjunto = (a, eq) => { const n = B.ITEM.get(a)?.aegisName, s = new Set(eq.map(e => B.ITEM.get(e.id)?.aegisName)); return CONJ.some(c => c.pecas.includes(n) && c.pecas.every(x => x === n || s.has(x))); };

// LISTAS: habilidades que van detrás de otra (un combo): {"MO_COMBOFINISH":[["MO_CHAINCOMBO",5],["MO_CALLSPIRITS",5]]}. La calculadora del motor
// prueba una por vez; rehacer.sh le deja pasar el resto por __LISTA.
const LISTAS = env.LISTAS ? JSON.parse(env.LISTAS) : {};
export const conLista = g => { globalThis.__LISTA = (g?.sk && LISTAS[g.sk]) || []; };

/** El daño de un golpe [g] ({sk, nv}; sk null: el normal) contra un monstruo, con la calculadora del motor. */
export const golpear = (g, snapshot, alvo, status) => { conLista(g); return g.sk
  ? B.motor.simularSkill({ snapshot, alvo, status, skill: g.sk, nivel: g.nv, sementes: [SEM[0]] })
  : B.motor.simularBasico({ snapshot, alvo, status, sementes: [SEM[0]], janelaMs: 10000 }); };

/** Una munición por mapa y por golpe: la que antes mata a sus monstruos entre las que la app compraría. [snap] arma al personaje con ella. */
export function elegirMunicion(amm, equipo, snap, status, fija = null) {
  const ya = new Map();
  const de = (g, mapa) => {
    const k = (g.sk ?? '') + '|' + mapa; if (ya.has(k)) return ya.get(k);
    const tipos = g.sk ? (REQ(g.sk).municoes ?? []) : [];
    const validas = amm.filter(a => { const tp = a ? B.ITEM.get(a)?.ammoType : null; return tipos.length ? tipos.includes(tp) : !/Shuriken|Kunai/.test(tp ?? ''); });
    const baratas = validas.filter(a => a == null || (PRECIO.get(a) ?? Infinity) <= BARATA || haceConjunto(a, equipo));
    const cand = fija ? validas.filter(a => a === fija) : baratas.length ? baratas : validas;
    let best = cand[0] ?? null, bs = Infinity;
    if (cand.length > 1) for (const a of cand) {
      let t = 0;
      for (const x of PANEL.find(p => p.mapa === mapa).mobs) { let dps = 0; try { const r = golpear(g, snap(a), x.id, status); if (r.ok) dps = r.dps; } catch {} t += x.w * (B.MONS.get(x.id).hp / Math.max(dps, 0.001)); }
      if (t < bs) { bs = t; best = a; }
    }
    ya.set(k, best); return best;
  };
  return { de, elegidas: () => Object.fromEntries([...ya].map(([k, a]) => [k, a ? B.nombreObjeto(a) : null])) };
}

/** Una cacería de 30 s contra un monstruo: null si no lo mata. Con Poción Blanca al 50 % de HP y, si [azul], Poción Azul al 30 % de SP. */
export function cazar(g, snapshot, alvo, status, azul, aviso = () => {}) {
  conLista(g);
  const r = B.motor.simularSustentado({ snapshot, alvo, status, ...(g.sk ? { skill: g.sk, nivel: g.nv } : {}), monstroAtaca: true, pocaoDeHp: 'White_Potion', limiarDeHp: 50,
    ...(azul ? { pocaoDeSp: 'Blue_Potion', limiarDeSp: 30 } : {}), janelaMs: JAN, sementes: SEM });
  if (!r.ok) { aviso(String(r.recusa ?? r.motivo ?? JSON.stringify(r))); return null; }
  const c = g.sk ? r.comHabilidade : r.soBasico, t = c?.abate ? (c.hora?.segundosPorAbate ?? c.abate.segundosPorAbate) : 0;
  if (!(t > 0)) { aviso('no lo mata'); return null; }
  return { c, t, stats: c.stats ?? r.stats ?? null, azul: t * (c.hora?.golesDeSpPorMinuto ?? c.pocoes?.sp?.porMinuto ?? 0) / 60, blanca: t * (c.hora?.golesDeHpPorMinuto ?? c.pocoes?.hp?.porMinuto ?? 0) / 60,
    usos: c.hora?.usosPorAbate ?? c.abate.usosPorAbate ?? 0, cae: c.danoRecebido?.caiuEm > 0 ? 1 : 0 };
}
