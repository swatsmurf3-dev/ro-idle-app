// La parte de Gran Hechicero de las dos builds de Hechicero (v1.373), medida con el motor del juego.
//
//   node hechicero.mjs medir            → salida/numeros-hechicero.json (los números; medio minuto por nivel, los cuatro a la vez)
//   node hechicero.mjs escribir         → salida/hechicero.json y .md
//
// El motor simula un duelo contra un monstruo. Un hechicero de área vive de lo que junta, así que aquí el mapa se cuenta entero: contra cada
// monstruo, la habilidad que menos segundos le cuesta por presa, con N por lanzamiento de las de suelo (3 si el mapa tiene 200 monstruos o
// más, 2 con 100 o más, 1,5 con menos), 4 s de búsqueda entre grupos y el SP que recupera solo (sin Poción Azul).
import fs from 'fs';
import { spawn } from 'child_process';
import { B, pt } from './arnes.mjs';
import { ajustar, sobrantes } from './fases.mjs';
import { atributosAl, JOB_T } from './numeros.mjs';


const RAIZ = process.env.REPO ?? '/home/user/ro-idle-app';
const JUEGO = JSON.parse(fs.readFileSync(`${RAIZ}/nucleo/src/main/resources/roidle/nucleo/juego.json`, 'utf8'));

// ── Los atributos ─────────────────────────────────────────────────────────────────────────────────────────────────────
// [desde, hasta, STR, AGI, VIT, INT, DEX, LUK]: los de la build base, de su guía.
const GUIA = JSON.parse(fs.readFileSync(`${RAIZ}/herramientas/builds-calculadas/salida/hechicero.json`, 'utf8')).builds;
export const BASE = Object.fromEntries(['bruxo-aoe', 'bruxo-jupitel'].map(id => [id, GUIA.find(b => b.id === id).fases]));
// Los 52 puntos de más: a INT; con el INT a 99, a DEX.
export const TRANS = Object.fromEntries(Object.keys(BASE).map(id => [id, ajustar(BASE[id], [['int', 99], ['dex', 99], ['vit', 99]])]));

// ── Las habilidades ───────────────────────────────────────────────────────────────────────────────────────────────────
const MAGO_T = [['NV_BASIC', 9], ['MG_FIREBOLT', 4], ['MG_SRECOVERY', 10], ['MG_FIREBOLT', 10], ['MG_COLDBOLT', 10], ['MG_LIGHTNINGBOLT', 4],
  ['MG_NAPALMBEAT', 1], ['MG_FROSTDIVER', 1], ['MG_THUNDERSTORM', 1], ['MG_SIGHT', 1], ['MG_LIGHTNINGBOLT', 5]];
export const ORDEN = {
  'bruxo-aoe': [...MAGO_T, ['WZ_JUPITEL', 3], ['WZ_STORMGUST', 10], ['HW_MAGICPOWER', 10], ['WZ_SIGHTRASHER', 2], ['WZ_METEOR', 10], ['WZ_JUPITEL', 5],
    ['WZ_VERMILION', 10], ['WZ_JUPITEL', 10], ['MG_NAPALMBEAT', 4], ['MG_SOULSTRIKE', 7], ['HW_SOULDRAIN', 2], ['MG_LIGHTNINGBOLT', 10]],
  'bruxo-jupitel': [...MAGO_T, ['WZ_JUPITEL', 10], ['HW_MAGICPOWER', 10], ['WZ_STORMGUST', 10], ['WZ_SIGHTRASHER', 2], ['WZ_METEOR', 10],
    ['MG_NAPALMBEAT', 4], ['MG_SOULSTRIKE', 7], ['HW_SOULDRAIN', 10], ['MG_LIGHTNINGBOLT', 10], ['MG_FROSTDIVER', 3]],
};
// Lo de la build base al nivel de clase de cada nivel (hechicero.json › etapas).
const ORDEN_BASE = Object.fromEntries(GUIA.filter(b => BASE[b.id]).map(b => [b.id, b.etapas.map(([id, n]) => [B.SKILL_COD.get(id), n])]));
/** Los niveles de habilidad tras gastar [puntos] (sin las Habilidades Básicas) en ese orden. */
export function aprendido(orden, puntos) {
  const n = {};
  for (const [c, hasta] of orden) { if (c === 'NV_BASIC') continue; while ((n[c] ?? 0) < hasta && puntos > 0) { n[c] = (n[c] ?? 0) + 1; puntos--; } }
  return n;
}
// Hechicero (hechicero.md › Nivel de clase); al 40 todavía es Mago, job 45 (44 puntos), y cambia con los 49 gastados.
const JOB_N = { 40: 45, 55: 15, 70: 30, 85: 45, 99: 50 };

// ── El equipo ─────────────────────────────────────────────────────────────────────────────────────────────────────────
// Uno que se consigue de los que la app les pone por nivel (juego.json › equipoMedido), el mismo para las dos: el arma a +7 y lo demás a +4.
const EQUIPO = L => L >= 90
  ? [{ id: 1620, refino: 7 }, { id: 2114, refino: 4 }, { id: 5122, refino: 4 }, { id: 5090 }, { id: 2353, refino: 4 }, { id: 2517, refino: 4 }, { id: 2405, refino: 4 }, { id: 2717 }, { id: 2617 }]
  : [{ id: 1620, refino: 7 }, { id: 2101, refino: 4 }, { id: 2252, refino: 4 }, { id: 2316, refino: 4 }, { id: 2505, refino: 4 }, { id: 2405, refino: 4 }, { id: 2602 }, { id: 2617 }];

// ── La medida ─────────────────────────────────────────────────────────────────────────────────────────────────────────
const UNO = ['MG_FIREBOLT', 'MG_COLDBOLT', 'MG_LIGHTNINGBOLT', 'WZ_JUPITEL'], SUELO = ['WZ_STORMGUST', 'WZ_METEOR', 'WZ_VERMILION'];
const FICHA = new Map(B.D.tabelas.habilidades.map(h => [h.nome, h]));
const valor = (x, lv) => x?.uniforme ? x.valorUnico : x?.porNivel?.[lv - 1];
const spDe = (cod, nv) => valor(FICHA.get(cod).requisitos?.custoSp, nv) ?? 0;
// La espera después de lanzar una de suelo (wiki del juego). El motor cuenta para la Ventisca y los Meteoros los 10 s de su medida.
const ESPERA = { WZ_STORMGUST: 5, WZ_METEOR: 7, WZ_VERMILION: 5 };
// Lo que dura la Amplificación Mística 10 en el juego (wiki, 240 s; la tabla del motor dice 30).
const SP_DE_AMPLIFICAR = (10 + 4 * 10) / 240;
const BUSQUEDA = 4;
/** Hasta [cuantos] mapas donde caza ese nivel, repartidos: los de monstruos comunes de nivel medio L−15 a L+5, con 40 o más. */
export function mapasDe(L, cuantos = 10) {
  const l = Object.entries(JUEGO.mapas).filter(([, x]) => (x.sp ?? []).length && !x.cv && (x.ab ?? 0) <= L).map(([m, x]) => {
    const s = x.sp.filter(y => B.ficha(y[0]) && !B.ficha(y[0]).mvp), t = s.reduce((a, y) => a + y[1], 0);
    return { mapa: m, t, medio: s.reduce((a, y) => a + y[1] * B.ficha(y[0]).nivel, 0) / t, s };
  }).filter(x => x.t >= 40 && x.medio >= L - 15 && x.medio <= L + 5).sort((a, b) => (a.mapa < b.mapa ? -1 : 1));
  const paso = Math.max(1, Math.floor(l.length / cuantos));
  return l.filter((_, i) => i % paso === 0).slice(0, cuantos);
}
const memoria = new Map();
function golpe(p, clave, m, cod, nv, amplifica) {
  const k = `${clave}|${m}|${cod}|${nv}|${amplifica}`;
  if (!memoria.has(k)) memoria.set(k, B.motor.simularSkill({ snapshot: p, alvo: m, status: amplifica ? [{ status: 'Magicpower', nivel: 10 }] : [], skill: cod, nivel: nv, sementes: [1000, 8919, 16838] }));
  return memoria.get(k);
}
/** Lo que mata por hora en [x] (un mapa de [mapasDe]) quien va con [atr] y [skills]; [area]: con las de suelo. */
function caza({ job, nivel, jobNivel, atr, skills }, x, area) {
  const clave = JSON.stringify([job, nivel, jobNivel, atr, skills]);
  const p = B.personaje({ job, nivel, jobNivel, atr, equipo: EQUIPO(nivel), skills });
  const juntos = x.t >= 200 ? 3 : x.t >= 100 ? 2 : 1.5, amplifica = (skills.HW_MAGICPOWER ?? 0) === 10, dren = skills.HW_SOULDRAIN ?? 0;
  let seg = 0, hp = 0, sp = 0, vuelve = 0; const uso = {};
  for (const [m, n] of x.s) {
    const f = B.ficha(m); let mejor = null;
    for (const cod of area ? [...UNO, ...SUELO] : UNO) {
      const nv = skills[cod]; if (!nv) continue;
      const r = golpe(p, clave, m, cod, nv, amplifica); if (!r.ok || !(r.media > 0)) continue;
      hp = r.stats.hp; sp = r.stats.sp; vuelve = r.stats.regenSp;
      const suelo = SUELO.includes(cod), usos = Math.max(1, Math.ceil(f.hp / (r.media * 0.98))), ciclo = suelo ? r.tempoPorUso.conjuracao + ESPERA[cod] : r.tempoPorUso.ciclo;
      const gasta = usos * spDe(cod, nv) - (suelo || !dren ? 0 : f.nivel * (95 + 15 * dren) / 100);
      const s = Math.max(usos * ciclo + BUSQUEDA, gasta / Math.max(0.1, vuelve - (amplifica ? SP_DE_AMPLIFICAR : 0))) / (suelo ? juntos : 1);
      if (!mejor || s < mejor.s) mejor = { s, cod };
    }
    if (!mejor) { seg += n / x.t * 200; continue; }
    seg += n / x.t * mejor.s; uso[mejor.cod] = (uso[mejor.cod] ?? 0) + n / x.t;
  }
  return { hora: 3600 / seg, hp, sp, vuelve, uso };
}
const media = l => Math.exp(l.reduce((a, x) => a + Math.log(x), 0) / l.length);
export function medirEn(quien, mapas) {
  const con = mapas.map(x => caza(quien, x, true)), sin = mapas.map(x => caza(quien, x, false));
  const uso = {}; for (const c of con) for (const [k, v] of Object.entries(c.uso)) uso[k] = (uso[k] ?? 0) + v / con.length;
  return { atr: quien.atr, jobNivel: quien.jobNivel, area: media(con.map(x => x.hora)), uno: media(sin.map(x => x.hora)), hp: con[0].hp, sp: con[0].sp, vuelve: con[0].vuelve * 60, uso };
}
/** El Gran Hechicero o el Hechicero de la build [id] a nivel [L], con lo que ya aprendió. */
export function quienEs(id, L, trans, fases = null, cambia = s => s) {
  const jobNivel = (trans ? JOB_T : JOB_N)[L], orden = trans ? ORDEN[id] : ORDEN_BASE[id];
  const mago = !trans && L < 45;
  return { job: trans ? 'High_Wizard' : mago ? 'Mage' : 'Wizard', nivel: L, jobNivel, atr: atributosAl(fases ?? (trans ? TRANS : BASE)[id], L, trans),
    skills: Object.fromEntries(Object.entries(cambia(aprendido(orden, (trans ? 39 : mago ? 0 : 49) + jobNivel - 1))).filter(([, v]) => v > 0)) };
}
const NIV = [55, 70, 85, 99];
// Los monstruos que citan los textos, por nivel, con la habilidad que se mira.
const CITAS = { 55: [[1282, 'WZ_STORMGUST'], [1882, 'MG_LIGHTNINGBOLT']], 70: [[1652, 'WZ_STORMGUST'], [1652, 'MG_COLDBOLT'], [1652, 'WZ_JUPITEL']],
  85: [[1668, 'WZ_STORMGUST'], [1679, 'WZ_JUPITEL'], [1679, 'MG_LIGHTNINGBOLT']], 99: [[1668, 'WZ_STORMGUST'], [1979, 'MG_COLDBOLT'], [1979, 'WZ_JUPITEL']] };
function citas(q) {
  const p = B.personaje({ job: q.job, nivel: q.nivel, jobNivel: q.jobNivel, atr: q.atr, equipo: EQUIPO(q.nivel), skills: q.skills }), clave = JSON.stringify([q.job, q.nivel, q.jobNivel, q.atr, q.skills]);
  return CITAS[q.nivel].filter(([, c]) => q.skills[c]).map(([m, c]) => { const r = golpe(p, clave, m, c, q.skills[c], q.skills.HW_MAGICPOWER === 10);
    return { m, cod: c, nv: q.skills[c], dano: Math.round(r.media ?? 0), hp: B.ficha(m).hp, conjuracion: r.tempoPorUso?.conjuracao }; });
}
function nivel(L) {
  const mapas = mapasDe(L), out = { mapas: mapas.map(x => x.mapa) };
  for (const id of Object.keys(BASE)) {
    const b = quienEs(id, L, false);
    out[id] = { base: { ...medirEn(b, mapas), citas: citas(b) } };
    const t = quienEs(id, L, true), sin = cambia => medirEn(quienEs(id, L, true, null, cambia), mapas);
    Object.assign(out[id], { trans: { ...medirEn(t, mapas), citas: citas(t) }, sinAmplificar: sin(s => ({ ...s, HW_MAGICPOWER: 0 })), sinDrenaje: sin(s => ({ ...s, HW_SOULDRAIN: 0 })) });
  }
  return out;
}
const SALIDA = 'salida/numeros-hechicero.json';
if (process.argv[2] === 'nivel') process.stdout.write(JSON.stringify(nivel(Number(process.argv[3]))));
if (process.argv[2] === 'medir') {
  const corre = L => new Promise((si, no) => { let t = ''; const h = spawn(process.execPath, [process.argv[1], 'nivel', String(L)], { stdio: ['ignore', 'pipe', 'inherit'] });
    h.stdout.on('data', d => { t += d; }); h.on('close', c => (c ? no(new Error(`nivel ${L}`)) : si([L, JSON.parse(t)]))); });
  fs.writeFileSync(SALIDA, JSON.stringify(Object.fromEntries(await Promise.all(NIV.map(corre))), null, 1) + '\n');
}
if (process.argv[2] === 'fases') for (const id of Object.keys(BASE)) console.log(id, '\n base', JSON.stringify(BASE[id]), '\n trans', JSON.stringify(TRANS[id]), 'sobran', sobrantes(TRANS[id]).join(' '));

// ── Los textos ────────────────────────────────────────────────────────────────────────────────────────────────────────
if (process.argv[2] === 'escribir') {
  const N = JSON.parse(fs.readFileSync(SALIDA, 'utf8')), T = [55, 70, 85, 99];
  const es = x => Math.round(x).toLocaleString('es-ES', { useGrouping: 'always' });
  const pct = (a, b) => `${a >= b ? '+' : '−'}${Math.round(Math.abs(a / b - 1) * 100)} %`;
  const rango = l => { const v = l.map(x => Math.round(x * 100)); return Math.min(...v) === Math.max(...v) ? `${v[0]} %` : `${Math.min(...v)}–${Math.max(...v)} %`; };
  const oficial = c => JUEGO.nombresHabilidades[B.SKILL_ID.get(c)];
  const monstruo = m => JUEGO.monstruos[m][0], ficha = a => `${a.join('/')} (FUE/AGI/VIT/INT/DES/SUE)`;
  const lista = l => l.join(', ').replace(/, ([^,]*)$/, ' y $1');
  const sube = (id, k, contra = 'base') => rango(T.map(L => N[L][id].trans[k] / N[L][id][contra][k] - 1));
  const porNivel = f => lista(T.map(L => `${f(N[L])} al ${L}`));
  const reparte = u => lista(Object.entries(u).sort((a, b) => b[1] - a[1]).filter(([, v]) => v >= 0.05).slice(0, 3).map(([c, v]) => `${oficial(c)} con el ${Math.round(v * 100)} %`));
  const golpes = (q, L) => q.citas.map(c => `${oficial(c.cod)} ${c.nv} a ${monstruo(c.m)}: ${es(c.dano)} por uso (tiene ${es(c.hp)} de HP)`).join('; ');
  const cita = (L, id, k, m, c) => N[L][id][k].citas.find(x => x.m === m && x.cod === c);
  const JOBS = (id, cod, nv) => { let p = 0; const n = {}; for (const [c, h] of ORDEN[id]) { if (c === 'NV_BASIC') continue; while ((n[c] ?? 0) < h) { n[c] = (n[c] ?? 0) + 1; p++; if (c === cod && n[c] === nv) return p - 39 + 1; } } };
  const orden = pasos => { const etapas = pasos.map(([c, n]) => [B.SKILL_ID.get(c), n]), final = new Map(), llega = new Map();
    for (const [c, n] of pasos) final.set(c, Math.max(final.get(c) ?? 0, n));
    pasos.forEach(([c, n], i) => { if (n === final.get(c) && !llega.has(c)) llega.set(c, i); });
    return { etapas, habilidades: [...final.keys()].sort((a, b) => llega.get(a) - llega.get(b)).map(c => [B.SKILL_ID.get(c), final.get(c), oficial(c), c]) }; };
  const ARCANA = 'Haz la misión de Protección Arcana del Mago (no cuesta puntos de habilidad): baja lo que te quita cada golpe mientras tengas SP, y la app la mantiene puesta sola si la aprendiste. La app no hace esa misión por ti.';
  const DE_DONDE = 'Los números son del motor de combate del juego en hasta diez mapas de cada nivel: 1,5 a 3 monstruos por lanzamiento de área según lo lleno que esté el mapa, 4 s buscando y solo el SP que recupera (sin Poción Azul). Comparan una build con otra; en el juego depende del mapa.';

  // ── Gran Hechicero ──
  const comparado = id => `Contra el Hechicero de la misma build al mismo nivel, monstruos por hora en área: ${porNivel(x => `${es(x[id].trans.area)} contra ${es(x[id].base.area)} (${pct(x[id].trans.area, x[id].base.area)})`)}. De uno en uno: ${porNivel(x => pct(x[id].trans.uno, x[id].base.uno))}. Y con más HP: ${porNivel(x => `${es(x[id].trans.hp)} contra ${es(x[id].base.hp)}`)}.`;
  const amplifica = id => `Amplificación Mística 10 (+20 % de MATQ) va en cuanto tiene la habilidad con que caza: sin ella mata un ${rango(T.map(L => 1 - N[L][id].sinAmplificar.area / N[L][id].trans.area))} menos en área y un ${rango(T.map(L => 1 - N[L][id].sinAmplificar.uno / N[L][id].trans.uno))} menos de uno en uno. En este juego dura 4 minutos y vale para todo lo que lances, así que sale a 12 SP por minuto.`;
  const calculosT = id => T.map(L => { const t = N[L][id].trans, b = N[L][id].base;
    return `Nv ${L} · ${N[L].mapas.length} mapas de su nivel · con Amplificación Mística 10 y Báculo de Sobreviviente +7 · ${es(t.area)} monstruos por hora en área (${reparte(t.uso)}) y ${es(t.uno)} de uno en uno; atributos ${ficha(t.atr)}, Gran Hechicero job ${t.jobNivel}; HP ${es(t.hp)}, SP ${es(t.sp)}, ${es(t.vuelve)} SP por minuto; ${golpes(t, L)}. El Hechicero de la misma build (job ${b.jobNivel}, ${b.atr.join('/')}): ${es(b.area)} y ${es(b.uno)}`; });
  const de = id => GUIA.find(b => b.id === id);
  const trans = [{
    id: 'bruxo-aoe', nombre: 'Gran Hechicero — Ventisca con Amplificación Mística (área)',
    resumen: `Lo que sigue al renacer de «${de('bruxo-aoe').nombre}»: la misma caza de grupos con Ventisca, Tormenta de Meteoros e Ira de Thor, ahora con Amplificación Mística 10 (+20 % de MATQ). Los puntos de más van a INT. Mata un ${sube('bruxo-aoe', 'area')} más en área y un ${sube('bruxo-aoe', 'uno')} más de uno en uno que el Hechicero al mismo nivel.`,
    porque: [comparado('bruxo-aoe'), amplifica('bruxo-aoe'),
      `Habilidades: del Mago T, Lanzas de Fuego 4, Aumentar Recuperación de SP 10, Lanzas de Fuego y de Hielo a 10, Relámpago 5 y un punto en lo que piden las de Hechicero (los 39 de antes del cambio). Del Gran Hechicero: Trueno de Jupitel 3 y Ventisca 10 (job ${JOBS('bruxo-aoe', 'WZ_STORMGUST', 10)}), Amplificación Mística 10 (job ${JOBS('bruxo-aoe', 'HW_MAGICPOWER', 10)}), Tormenta de Meteoros 10 (job ${JOBS('bruxo-aoe', 'WZ_METEOR', 10)}), Ira de Thor 10 (job ${JOBS('bruxo-aoe', 'WZ_VERMILION', 10)}) y Trueno de Jupitel 10. Lo último (Golpe de Alma, Drenaje de Almas 2, Relámpago 10) es relleno.`,
      'Los 52 puntos de más van a INT (daño y SP) y, con el INT a 99, a DES. Medido con la caza de la app en doce compañías (solo, en pareja y en grupo), 10 puntos más de VIT solo ganan yendo solo o con el Sacerdote de apoyo nada más.',
      `Drenaje de Almas devuelve SP solo con las habilidades de un objetivo: en la caza de área no cambia nada, por eso va a 2. Vulcano Napalm no va: suma menos de un 1 %.`],
    cuidados: ['Ventisca, Tormenta de Meteoros e Ira de Thor rinden con 2 o 3 monstruos juntos; de uno en uno van las Lanzas y el Trueno de Jupitel.',
      `Ventisca 10 llega en el job ${JOBS('bruxo-aoe', 'WZ_STORMGUST', 10)} de Gran Hechicero. Hasta ahí caza con las Lanzas: el Mago T empieza de cero en el nivel 1.`,
      ARCANA, 'Sigue siendo de poca vida: si muere seguido en un mapa, que la app cambie a otro.', 'El plan de equipo y cartas por nivel es el de la build del Hechicero. ' + DE_DONDE],
  }, {
    id: 'bruxo-jupitel', nombre: 'Gran Hechicero — Trueno de Jupitel con Amplificación Mística (objetivo único)',
    resumen: `Lo que sigue al renacer de «${de('bruxo-jupitel').nombre.replace('Trueno de Júpiter', 'Trueno de Jupitel')}»: mata uno a uno con la Lanza del elemento contrario y el Trueno de Jupitel, ahora con Amplificación Mística 10 (+20 % de MATQ) y Drenaje de Almas 10, que le devuelve SP con cada monstruo que tumba así. Los puntos de más van a INT y, con el INT a 99, a DES. Mata un ${sube('bruxo-jupitel', 'uno')} más de uno en uno que el Hechicero al mismo nivel.`,
    porque: [comparado('bruxo-jupitel'), amplifica('bruxo-jupitel'),
      `Drenaje de Almas 10 sube el SP máximo un 20 % (${es(N[99]['bruxo-jupitel'].trans.sp)} contra ${es(N[99]['bruxo-jupitel'].sinDrenaje.sp)} al 99) y devuelve SP por cada monstruo que tumba una habilidad de un objetivo: el nivel del monstruo por 2,45 (unos 208 SP con uno de nivel 85). Hasta el 85 lo que limita es el tiempo de lanzar y no el SP, y matar, mata lo mismo sin él; al 99, que lanza más rápido, son ${es(N[99]['bruxo-jupitel'].trans.uno)} monstruos por hora de uno en uno contra ${es(N[99]['bruxo-jupitel'].sinDrenaje.uno)} sin él. Por eso va, y va al final.`,
      `Habilidades: del Mago T, lo mismo que en la build de área. Del Gran Hechicero: Trueno de Jupitel 10 (job ${JOBS('bruxo-jupitel', 'WZ_JUPITEL', 10)}), Amplificación Mística 10 (job ${JOBS('bruxo-jupitel', 'HW_MAGICPOWER', 10)}), Ventisca 10 (job ${JOBS('bruxo-jupitel', 'WZ_STORMGUST', 10)}), Tormenta de Meteoros 10 (job ${JOBS('bruxo-jupitel', 'WZ_METEOR', 10)}) y Drenaje de Almas 10 con lo que pide (job ${JOBS('bruxo-jupitel', 'HW_SOULDRAIN', 10)}). Relámpago 10 y Congelación 3 son relleno.`,
      'La Ventisca va también aquí porque en los mapas llenos sigue siendo lo que más mata.',
      `Los 52 puntos de más van a INT hasta 99 y después a DES: el Trueno no tiene espera después de lanzar, así que la DES se nota. Con 10 puntos más de VIT la caza de la app da casi lo mismo en grupo.`],
    cuidados: ['Del cambio de clase al job ' + JOBS('bruxo-jupitel', 'WZ_JUPITEL', 10) + ' el Trueno de Jupitel sube de 1 a 10; mientras tanto caza con las Lanzas.',
      'Es normal ver más Lanzas que Truenos: con el elemento contrario pegan más y cuestan 30 SP en vez de 47.', ARCANA, 'Sigue siendo de poca vida: si le llegan dos a la vez o muere seguido, que la app cambie a un mapa menos poblado.',
      'El plan de equipo y cartas por nivel es el de la build del Hechicero. ' + DE_DONDE],
  }].map(b => ({ id: b.id, clase: 'High_Wizard', camino: ['Novice_High', 'Mage_High', 'High_Wizard'], nombre: b.nombre, resumen: b.resumen, fases: TRANS[b.id], ...orden(ORDEN[b.id]), cuidados: b.cuidados, porque: b.porque, calculos: calculosT(b.id) }));
  fs.writeFileSync('salida/hechicero.json', JSON.stringify({ grupo: 'hechicero', builds: trans }, null, 1) + '\n');

  // ── El informe ──
  const md = ['# Gran Hechicero', '', 'La parte trascendida de las dos builds de Hechicero (v1.373), hecha con `hechicero.mjs`. ' + DE_DONDE, '',
    'Mapas medidos: ' + T.map(L => `al ${L}, ${N[L].mapas.map(m => JUEGO.mapas[m].n).join(', ')}`).join('; ') + '.', ''];
  for (const b of trans) {
    md.push(`## ${b.nombre}`, '', `\`${b.id}\` · ${b.camino.join(' › ')}`, '', b.resumen, '', '| Niveles | FUE | AGI | VIT | INT | DES | SUE |', '|---|---|---|---|---|---|---|', ...b.fases.map(f => `| ${f[0]}–${f[1]} | ${f.slice(2).join(' | ')} |`), '',
      '**Orden de las habilidades**: ' + ORDEN[b.id].map(([c, n]) => `${oficial(c)} ${n}`).join(' → '), '', '| Nivel | Área: Gran Hechicero | Hechicero | Uno a uno: Gran Hechicero | Hechicero | Sin Amplificación (área / uno) | Sin Drenaje (área / uno) |', '|---|---|---|---|---|---|---|',
      ...T.map(L => { const x = N[L][b.id]; return `| ${L} | ${es(x.trans.area)} | ${es(x.base.area)} | ${es(x.trans.uno)} | ${es(x.base.uno)} | ${es(x.sinAmplificar.area)} / ${es(x.sinAmplificar.uno)} | ${es(x.sinDrenaje.area)} / ${es(x.sinDrenaje.uno)} |`; }), '',
      '**Por qué**', '', ...b.porque.map(x => `- ${x}`), '', '**Cuidados**', '', ...b.cuidados.map(x => `- ${x}`), '', '**Cálculos**', '', ...b.calculos.map(x => `- ${x}`), '');
  }
  fs.writeFileSync('salida/hechicero.md', md.join('\n'));
}
