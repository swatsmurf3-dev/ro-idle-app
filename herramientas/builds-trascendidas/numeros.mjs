// Los números de las builds trascendidas (y de su build base al mismo nivel) con el motor del juego.
import { B, medir, pt, mantenimiento } from './arnes.mjs';
import { ajustar } from './fases.mjs';

/** Atributos que tiene a nivel [L] quien sigue [fases] como la app (nivel por nivel, el que más le falta en proporción). */
export function atributosAl(fases, L, trans = true) {
  const a = [1, 1, 1, 1, 1, 1]; let gastado = 0;
  const costo = v => Math.floor((v - 1) / 10) + 2;
  for (let n = 1; n <= L; n++) {
    let libres = (trans ? pt(n) : B.puntos(n)) - gastado;
    const fi = fases.findIndex(f => n >= f[0] && n <= f[1]);
    const lista = fases.slice(fi < 0 ? fases.length - 1 : fi);
    for (;;) {
      let elegido = null;
      for (const f of lista) {
        const obj = f.slice(2);
        const faltan = [0, 1, 2, 3, 4, 5].filter(i => a[i] < obj[i] && a[i] < 99);
        if (!faltan.length) continue;
        const pueden = faltan.filter(i => costo(a[i]) <= libres);
        elegido = pueden.length ? pueden.reduce((x, y) => ((obj[y] - a[y]) / obj[y] > (obj[x] - a[x]) / obj[x] ? y : x)) : -1;
        break;
      }
      if (elegido == null || elegido < 0) break;
      libres -= costo(a[elegido]); gastado += costo(a[elegido]); a[elegido]++;
    }
  }
  return a;
}

export const FASES = {
  lorde: ajustar([[1, 20, 30, 1, 8, 1, 30, 1], [21, 40, 45, 1, 15, 20, 35, 1], [41, 55, 49, 1, 20, 49, 35, 1], [56, 70, 65, 1, 30, 60, 35, 1], [71, 85, 68, 20, 30, 83, 35, 1], [86, 99, 74, 54, 30, 90, 35, 1]], [['str', 99], ['vit', 99]]),
  paladino: ajustar([[1, 20, 19, 1, 19, 13, 26, 1], [21, 35, 33, 1, 21, 23, 26, 1], [36, 46, 44, 1, 24, 30, 26, 1], [47, 60, 57, 1, 29, 39, 33, 1], [61, 75, 71, 1, 36, 49, 41, 1], [76, 89, 85, 1, 41, 58, 49, 1], [90, 99, 98, 1, 48, 65, 54, 1]], (i, a) => [['str', a[0] + 5], ['int', a[3] + 6], ['vit', 99]]),
  atirador: ajustar([[1, 20, 1, 8, 1, 1, 46, 1], [21, 33, 1, 18, 5, 4, 48, 1], [34, 45, 1, 32, 15, 7, 54, 1], [46, 58, 1, 41, 15, 12, 59, 27], [59, 72, 1, 62, 25, 14, 59, 36], [73, 86, 1, 73, 25, 14, 79, 42], [87, 99, 1, 78, 30, 14, 99, 45]], (i, a) => i < 3 ? [['dex', 99], ['agi', 99]] : [['luk', 99], ['agi', 99]]),
  sumo: ajustar([[1, 20, 1, 1, 12, 35, 1, 1], [21, 40, 1, 1, 25, 54, 10, 1], [41, 55, 1, 1, 40, 62, 25, 1], [56, 70, 1, 1, 53, 77, 30, 1], [71, 85, 1, 1, 65, 95, 30, 1], [86, 99, 1, 1, 88, 99, 40, 1]], [['int', 99], ['vit', 99], ['dex', 99]]),
  // Ministril (v1.241): las del Bardo, con DEX primero hasta el 72 y AGI desde el 73; al 99, AGI 80 y DEX 97 (la ficha pasa de 100 de AGI).
  menestrel: ajustar([[1, 20, 1, 1, 1, 1, 40, 1], [21, 33, 1, 18, 8, 1, 48, 1], [34, 45, 1, 18, 10, 21, 58, 1], [46, 58, 1, 20, 18, 38, 66, 1], [59, 72, 1, 33, 30, 44, 76, 1], [73, 86, 1, 46, 30, 50, 91, 1], [87, 99, 1, 80, 30, 50, 97, 4]],
    (i, a) => i < 5 ? [['dex', 99], ['agi', 99]] : i < 6 ? [['agi', 99], ['dex', 99]] : [['agi', 99], ['dex', 99], ['luk', 99]]),
  // Gitana (v1.245): las de la Bailarina, con DEX primero hasta el 58 y AGI desde el 59; al 99, LUK 8 o más (con el +2 de su clase,
  // 10: Beso de Diosa da lo mismo que el de la Bailarina, que trae +8 de LUK de la suya).
  gitana: ajustar([[1, 20, 1, 1, 1, 1, 40, 1], [21, 33, 1, 18, 8, 1, 48, 1], [34, 45, 1, 18, 10, 21, 58, 1], [46, 58, 1, 20, 18, 38, 66, 1], [59, 72, 1, 33, 30, 44, 76, 1], [73, 86, 1, 53, 30, 50, 87, 1], [87, 99, 1, 72, 30, 50, 99, 8]],
    (i, a) => i < 4 ? [['dex', 99], ['agi', 99]] : [['agi', 99], ['dex', 99], ['luk', 99]]),
};
export const BASE = {
  lorde: [[1, 20, 30, 1, 8, 1, 16, 1], [21, 40, 36, 1, 15, 20, 35, 1], [41, 55, 49, 1, 20, 40, 35, 1], [56, 70, 58, 1, 30, 60, 35, 1], [71, 85, 65, 20, 30, 80, 35, 1], [86, 99, 74, 45, 30, 90, 35, 1]],
  paladino: [[1, 20, 19, 1, 19, 13, 11, 1], [21, 35, 33, 1, 21, 23, 19, 1], [36, 46, 44, 1, 24, 30, 25, 1], [47, 60, 57, 1, 29, 39, 33, 1], [61, 75, 71, 1, 36, 49, 41, 1], [76, 89, 85, 1, 41, 58, 49, 1], [90, 99, 94, 1, 48, 64, 54, 1]],
  atirador: [[1, 20, 1, 8, 1, 1, 37, 1], [21, 33, 1, 18, 5, 4, 48, 1], [34, 45, 1, 32, 15, 7, 54, 1], [46, 58, 1, 41, 15, 12, 59, 27], [59, 72, 1, 62, 25, 14, 59, 36], [73, 86, 1, 73, 25, 14, 79, 36], [87, 99, 1, 78, 30, 14, 99, 36]],
  sumo: [[1, 20, 1, 1, 12, 35, 1, 1], [21, 40, 1, 1, 25, 54, 10, 1], [41, 55, 1, 1, 40, 62, 25, 1], [56, 70, 1, 1, 53, 77, 30, 1], [71, 85, 1, 1, 65, 95, 30, 1], [86, 99, 1, 1, 88, 99, 40, 1]],
  menestrel: [[1, 20, 1, 1, 1, 1, 40, 1], [21, 33, 1, 18, 8, 1, 48, 1], [34, 45, 1, 18, 10, 21, 58, 1], [46, 58, 1, 20, 18, 38, 66, 1], [59, 72, 1, 33, 30, 44, 76, 1], [73, 86, 1, 46, 30, 50, 91, 1], [87, 99, 1, 72, 30, 50, 99, 4]],
  gitana: [[1, 20, 1, 1, 1, 1, 40, 1], [21, 33, 1, 18, 8, 1, 48, 1], [34, 45, 1, 18, 10, 21, 58, 1], [46, 58, 1, 20, 18, 38, 66, 1], [59, 72, 1, 33, 30, 44, 76, 1], [73, 86, 1, 53, 30, 50, 87, 1], [87, 99, 1, 72, 30, 50, 99, 4]],
};
// Nivel de clase esperado por nivel base (simulación con la ruta del juego y la EXP de clase de sus monstruos).
export const JOB_T = { 55: 30, 70: 47, 85: 62, 99: 70 }, JOB_N = { 55: 28, 70: 45, 85: 50, 99: 50 };

const EQ_LANZA = c => [{ id: 1463, refino: 5, cartas: [c] }, { id: 2228 }, { id: 2242 }, { id: 2316 }, { id: 2505 }, { id: 2405 }, { id: 2627, cartas: [4064] }, { id: 2627, cartas: [4064] }];
const EQ_CRUZ = [{ id: 1129, refino: 5 }, { id: 2106, refino: 4 }, { id: 2228 }, { id: 2242 }, { id: 2316, refino: 4 }, { id: 2505 }, { id: 2405 }, { id: 2627, cartas: [4079] }, { id: 2627, cartas: [4079] }];
const EQ_ARCO = [{ id: 1718 }, { id: 2224 }, { id: 2330, cartas: [4031] }, { id: 2503, cartas: [4133] }, { id: 2405 }, { id: 2608, cartas: [4064] }, { id: 2608, cartas: [4064] }];
// El del Bardo (bardo-suporte): Guitarra +5 del 46 al 69 y Laúd Oriental +4, Sobrepeliz del Halcón y Botas de Vidar desde el 70.
const EQ_BARDO = L => [L >= 70 ? { id: 1918, refino: 4 } : { id: 1907, refino: 5 }, { id: 2224 }, { id: 2330, cartas: [4031] }, { id: 2103, cartas: [4058] },
  { id: L >= 70 ? 2516 : 2503, cartas: [4133] }, { id: L >= 70 ? 2418 : 2405, cartas: [4097] }, { id: 2627, cartas: [4064] }, { id: 2627, cartas: [4064] }];
// La Flecha Melódica usa solo el elemento de la flecha: Cristal contra los de Fuego, Fuego contra los de Tierra, Piedra contra los de Viento.
const FLECHA_BARDO = { 1213: 1754, 1189: 1752, 1072: 1754, 1656: 1756, 1668: 1752, 1979: 1752 };
// El de la Bailarina (odalisca-suporte): Látigo de Rante +5 del 46 al 69 y Látigo de la Reina +4, Bufanda de halcón y Botas de Vidar desde el 70.
const EQ_BAILARINA = L => [L >= 70 ? { id: 1970, refino: 4 } : { id: 1956, refino: 5 }, { id: 2224 }, { id: 2330, cartas: [4031] }, { id: 2103, cartas: [4058] },
  { id: L >= 70 ? 2516 : 2503, cartas: [4133] }, { id: L >= 70 ? 2418 : 2405, cartas: [4097] }, { id: 2627, cartas: [4064] }, { id: 2627, cartas: [4064] }];
const SK_BAILARINA = { AC_OWL: 10, AC_VULTURE: 10, AC_CONCENTRATION: 10, AC_DOUBLE: 10, DC_DANCINGLESSON: 10, DC_THROWARROW: 1, BD_ADAPTATION: 1, DC_UGLYDANCE: 3 };
const SK_BARDO = { AC_OWL: 10, AC_VULTURE: 10, AC_CONCENTRATION: 10, AC_DOUBLE: 10, BA_MUSICALLESSON: 10, BA_MUSICALSTRIKE: 1, BD_ADAPTATION: 1, BA_DISSONANCE: 3, BA_ASSASSINCROSS: 10 };

export const CASOS = {
  lorde: {
    objetivos: { 55: [1213, 1276], 70: [1213, 1072], 85: [1668, 1670], 99: [1979, 1668] },
    // v1.278: en el Peco Peco con Maestría de Caballería 5 (el golpe igual de rápido que a pie). El Lord Caballero la tiene hacia el job
    // 38 (después de Aura de Espada): al 55 (job 30) todavía caza a pie. El Caballero, hacia el job 27: al 55 (job 28) ya montado.
    trans: L => ({ job: 'Lord_Knight', equipo: EQ_LANZA(L >= 85 ? 4035 : 4092), skill: 'KN_PIERCE', nv: 10, montado: L >= 70,
      skills: { SM_SWORD: 10, SM_BASH: 10, SM_RECOVERY: 10, SM_MAGNUM: 5, SM_TWOHAND: 5, KN_SPEARMASTERY: 10, KN_PIERCE: 10, LK_AURABLADE: 5,
        ...(L >= 70 ? { SM_PROVOKE: 5, SM_ENDURE: 1, KN_RIDING: 1, KN_CAVALIERMASTERY: 5, SM_MAGNUM: 10 } : {}) },
      status: [{ status: 'Aurablade', nivel: 5 }] }),
    base: L => ({ job: 'Knight', equipo: EQ_LANZA(L >= 85 ? 4035 : 4092), skill: 'KN_PIERCE', nv: 10, montado: true,
      skills: { SM_SWORD: 10, SM_BASH: 10, SM_RECOVERY: 10, SM_MAGNUM: 10, SM_TWOHAND: 1, SM_PROVOKE: 7, SM_ENDURE: 1, KN_SPEARMASTERY: 10, KN_PIERCE: 10, KN_RIDING: 1, KN_CAVALIERMASTERY: 5 }, status: [] }),
  },
  paladino: {
    objetivos: { 55: [1196, 1117], 70: [1117, 1213], 85: [1864, 1668], 99: [1870, 1668] },
    trans: L => ({ job: 'Paladin', equipo: EQ_CRUZ, skill: 'CR_HOLYCROSS', nv: 10,
      // Con el nivel de clase de cada punto (Paladino job 30 al 55: Fe 10, Crux 10 y Bloqueo 9; job 47 al 70: hasta Curar 7).
      skills: L >= 85 ? { SM_SWORD: 10, SM_BASH: 10, SM_RECOVERY: 10, SM_MAGNUM: 9, CR_TRUST: 10, CR_HOLYCROSS: 10, CR_AUTOGUARD: 10, AL_HEAL: 10, AL_CURE: 1, AL_DP: 3, AL_DEMONBANE: L >= 99 ? 9 : 5, CR_SHIELDCHARGE: 3, CR_SHIELDBOOMERANG: 3, CR_REFLECTSHIELD: 10 }
        : L >= 70 ? { SM_SWORD: 10, SM_BASH: 10, SM_RECOVERY: 10, SM_MAGNUM: 9, CR_TRUST: 10, CR_HOLYCROSS: 10, CR_AUTOGUARD: 10, AL_HEAL: 7, AL_CURE: 1, AL_DP: 3, AL_DEMONBANE: 5 }
        : { SM_SWORD: 10, SM_BASH: 10, SM_RECOVERY: 10, SM_MAGNUM: 9, CR_TRUST: 10, CR_HOLYCROSS: 10, CR_AUTOGUARD: 9 },
      status: L >= 85 ? [{ status: 'Autoguard', nivel: 10 }, { status: 'Reflectshield', nivel: 10 }] : [{ status: 'Autoguard', nivel: L >= 70 ? 10 : 9 }] }),
    base: L => ({ job: 'Crusader', equipo: EQ_CRUZ, skill: 'CR_HOLYCROSS', nv: 10,
      skills: { SM_SWORD: 10, SM_BASH: 10, SM_RECOVERY: 10, SM_MAGNUM: 10, SM_PROVOKE: 5, SM_ENDURE: 4, CR_TRUST: 10, CR_HOLYCROSS: 10, CR_AUTOGUARD: 10, AL_CURE: 1, AL_DP: 3, AL_DEMONBANE: 5, AL_HEAL: L >= 85 ? 10 : 0 },
      status: [{ status: 'Autoguard', nivel: 10 }] }),
  },
  atirador: {
    objetivos: { 55: [1213, 1189], 70: [1213, 1072], 85: [1656, 1668], 99: [1979, 1668] },
    trans: L => ({ job: 'Sniper', equipo: EQ_ARCO, skill: 'AC_DOUBLE', nv: 10, municion: 1774,
      // Flagelo de las Fieras 10 recién al ~75 (job 47): antes, 1 (no cambia nada contra estos objetivos: no son bestias ni insectos).
      skills: { AC_OWL: 10, AC_VULTURE: 10, AC_CONCENTRATION: 10, AC_DOUBLE: 10, HT_BEASTBANE: L >= 85 ? 10 : 1, HT_FALCON: 1, HT_BLITZBEAT: 5, HT_STEELCROW: 10, SN_SIGHT: 10, ...(L >= 70 ? { AC_SHOWER: 10 } : {}) },
      status: [{ status: 'Concentrate', nivel: 10 }, { status: 'Truesight', nivel: 10 }] }),
    base: L => ({ job: 'Hunter', equipo: EQ_ARCO, skill: 'AC_DOUBLE', nv: 10, municion: 1774,
      skills: { AC_OWL: 10, AC_VULTURE: 10, AC_CONCENTRATION: 10, AC_DOUBLE: 10, HT_BEASTBANE: 10, HT_FALCON: 1, HT_BLITZBEAT: 5, HT_STEELCROW: 10 },
      status: [{ status: 'Concentrate', nivel: 10 }] }),
  },
  // Sola: Flecha Melódica 1 y golpe normal (en grupo canta y solo sale la Flecha Melódica). Ojos de Águila 10 recién al ~75 (job 56).
  menestrel: {
    objetivos: { 55: [1213, 1189], 70: [1213, 1072], 85: [1656, 1668], 99: [1979, 1668] },
    trans: L => ({ job: 'Clown', equipo: EQ_BARDO(L), skill: 'BA_MUSICALSTRIKE', nv: 1, municion: a => FLECHA_BARDO[a],
      skills: { ...SK_BARDO, AC_VULTURE: L >= 85 ? 10 : 9 }, status: [{ status: 'Concentrate', nivel: 10 }] }),
    base: L => ({ job: 'Bard', equipo: EQ_BARDO(L), skill: 'BA_MUSICALSTRIKE', nv: 1, municion: a => FLECHA_BARDO[a],
      skills: { ...SK_BARDO, AC_SHOWER: 9 }, status: [{ status: 'Concentrate', nivel: 10 }] }),
  },
  // Sola: Flecha Honda 1 y golpe normal con el látigo (en grupo baila y solo sale la Flecha Honda). Ojo de Buitre 10 hacia el ~74 (job 51).
  gitana: {
    objetivos: { 55: [1213, 1189], 70: [1213, 1072], 85: [1656, 1668], 99: [1979, 1668] },
    trans: L => ({ job: 'Gypsy', equipo: EQ_BAILARINA(L), skill: 'DC_THROWARROW', nv: 1, municion: a => FLECHA_BARDO[a],
      skills: { ...SK_BAILARINA, AC_VULTURE: L >= 85 ? 10 : 9 }, status: [{ status: 'Concentrate', nivel: 10 }] }),
    base: L => ({ job: 'Dancer', equipo: EQ_BAILARINA(L), skill: 'DC_THROWARROW', nv: 1, municion: a => FLECHA_BARDO[a],
      skills: { ...SK_BAILARINA, AC_SHOWER: 9 }, status: [{ status: 'Concentrate', nivel: 10 }] }),
  },
};

/** Abates por hora de un caso a nivel L contra sus objetivos (Visão Real cobrada con su tiempo arriba según el SP). */
export function medirCaso(nombre, L, cual) {
  const c = CASOS[nombre], cfg = c[cual](L), trans = cual === 'trans';
  const atr = atributosAl(trans ? FASES[nombre] : BASE[nombre], L, trans);
  const jobNivel = (trans ? JOB_T : JOB_N)[L];
  const por = c.objetivos[L].map(alvo => {
    const municion = typeof cfg.municion === 'function' ? cfg.municion(alvo) : (cfg.municion ?? null);
    const m = (skill, status) => medir({ job: cfg.job, nivel: L, jobNivel, atr, equipo: cfg.equipo, skills: cfg.skills, status, ...(skill ? { skill, nv: cfg.nv } : {}), alvo, municion, montado: !!cfg.montado });
    let con = m(cfg.skill, cfg.status), sin = m(null, cfg.status);
    // Buffs que el SP no alcanza a mantener (Visión Real del Atirador): arriba solo una parte del tiempo.
    const caros = cfg.status.filter(s => s.status === 'Truesight');
    if (caros.length) {
      const R = con.regenSemSp ?? 0, U = mantenimiento(cfg.status), sinCaros = cfg.status.filter(s => !caros.includes(s));
      const u = U > 0 ? Math.min(1, R / U) : 1;
      if (u < 1) {
        const s0 = m(null, sinCaros), c0 = m(cfg.skill, sinCaros);
        const k0 = Math.max(s0.abatesHora, c0.abatesHora);
        const k1 = m(null, cfg.status.map(s => ({ ...s, gratis: true })));
        sin = { ...k1, abatesHora: B.r1(k0 + (k1.abatesHora - k0) * u), uptime: u };
        con = { ...con, abatesHora: Math.min(con.abatesHora, sin.abatesHora) };
      }
    }
    return { alvo, nombre: B.MONS.get(alvo)?.nome, ...(con.abatesHora >= sin.abatesHora ? con : { ...sin, soloGolpe: true }), conHab: con };
  });
  return { L, jobNivel, atr, por, total: por.reduce((s, x) => s + x.abatesHora, 0) };
}

if (process.argv[1]?.endsWith('numeros.mjs')) {
  for (const n of Object.keys(CASOS)) for (const L of [55, 70, 85, 99]) {
    const t = medirCaso(n, L, 'trans'), b = medirCaso(n, L, 'base');
    console.log(n, L, 'T', t.atr.join('/'), 'job', t.jobNivel, t.por.map(x => `${x.nombre} ${x.abatesHora}/h uso ${x.danoUso} ${x.usosMin}/min pot ${x.golesHp} hp ${x.hp} sp ${x.sp}${x.soloGolpe ? ' (golpe)' : ''}`).join(' | '),
      '\n      B', b.atr.join('/'), 'job', b.jobNivel, b.por.map(x => `${x.nombre} ${x.abatesHora}/h uso ${x.danoUso} pot ${x.golesHp}`).join(' | '), `→ ${Math.round((t.total / b.total - 1) * 100)}%`);
  }
  for (const [n, f] of Object.entries(FASES)) console.log(n, JSON.stringify(f));
}
