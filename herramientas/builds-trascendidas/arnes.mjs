// Arnés para las builds trascendidas: puntos con los +52 del renacimiento, medida «hora» del motor con el monstruo pegando
// y Poción Blanca al 50 %, y el costo de los buffs propios cobrado a mano (el motor no lo cobra cuando van como estado).
import * as B from '../builds/base.mjs';
export { B };
export const EXTRA = 52;
export const pt = n => B.puntos(n) + EXTRA;
export const sobranT = (a, n) => pt(n) - B.costo(a);
export function prioridadT(n, prio, resto = null) {
  const K = ['str', 'agi', 'vit', 'int', 'dex', 'luk'];
  const a = { str: 1, agi: 1, vit: 1, int: 1, dex: 1, luk: 1 };
  let libres = pt(n) - B.costo(a);
  const subir = (k, hasta) => { while (a[k] < hasta) { const c = Math.floor((a[k] - 1) / 10) + 2; if (c > libres) return false; libres -= c; a[k]++; } return true; };
  for (const [k, hasta] of prio) if (!subir(k, hasta)) break;
  if (resto) subir(resto, 99);
  return K.map(k => a[k]);
}
// Costo de mantener un buff propio (SP por minuto), con el SP y la duración del motor.
const COD = { Aurablade: 'LK_AURABLADE', Concentration: 'LK_CONCENTRATION', Reflectshield: 'CR_REFLECTSHIELD', Autoguard: 'CR_AUTOGUARD',
  Truesight: 'SN_SIGHT', Windwalk: 'SN_WINDWALK', Concentrate: 'AC_CONCENTRATION', Endure: 'SM_ENDURE', Twohandquicken: 'KN_TWOHANDQUICKEN',
  Spearquicken: 'CR_SPEARQUICKEN', Assumptio: 'HP_ASSUMPTIO' };
const valor = (x, lv) => x?.uniforme ? x.valorUnico : x?.porNivel?.[lv - 1];
export function costoBuff(status, nivel) {
  const h = B.D.tabelas.habilidades.find(y => y.nome === COD[status]);
  if (!h) return 0;
  const sp = valor(h.requisitos?.custoSp, nivel) ?? 0, dur = valor(h.duracao1, nivel) ?? 0;
  return dur > 0 ? sp * 60000 / dur : 0;
}
export const mantenimiento = (status = []) => status.reduce((s, x) => s + (x.gratis ? 0 : costoBuff(x.status, x.nivel)), 0);

/** Mide una configuración contra [alvo]: abates por hora (régimen sin SP corregido por el costo de los buffs), daño por uso, pociones. */
// montado (v1.278): en el Peco Peco (el bit «Riding» del personaje, `CharacterSnapshot.montado` del motor).
export function medir({ job, nivel, jobNivel, atr, equipo, skills, status = [], skill = null, nv = null, alvo, municion = null, pocion = 'White_Potion', montado = false }) {
  // Las cartas solo donde hay ranuras (si no, el motor rechaza la montaje).
  const eq = equipo.map(e => { const it = B.ITEM.get(e.id); const n = it?.slots ?? 0; return { ...e, cartas: (e.cartas ?? []).slice(0, n) }; });
  const sk = Object.fromEntries(Object.entries(skills).filter(([, v]) => v > 0));
  const p = B.personaje({ job, nivel, jobNivel, atr, equipo: eq, skills: sk, municion, extra: montado ? { montado: true } : {} });
  const st = status.map(({ status, nivel }) => ({ status, nivel }));
  const r = B.motor.simularSustentado({ snapshot: p, alvo, status: st, ...(skill ? { skill, nivel: nv } : {}), monstroAtaca: true, pocaoDeHp: pocion, limiarDeHp: 50 });
  if (!r.ok) return { ok: false, error: r.erro ?? r.mensagem ?? JSON.stringify(r).slice(0, 200) };
  const x = r.comHabilidade ?? r.soBasico;
  const basico = r.soBasico;
  const U = mantenimiento(status);
  let hora = x.hora ?? null;
  let abatesHora, segPorAbate, golesHp, usosMin, danoUso = null;
  if (skill) { const hb = B.habilidad(p, alvo, skill, nv, st); danoUso = hb.media; }
  if (hora) {
    const s = hora.semSp; const R = s.spQueVoltaPorMinuto;
    const f = R > 0 ? Math.max(0, (R - U) / R) : 0;
    const dBas = basico.dps, dSem = s.dps;
    const dCorr = dBas + (dSem - dBas) * f;
    const segSem = s.segundosPorAbate * (dSem / Math.max(1, dCorr));
    // La hora del motor: el primer minuto con SP lleno y el resto sin SP; se escala la parte sin SP.
    abatesHora = hora.abatesNaHora * (s.segundosPorAbate / segSem);
    segPorAbate = 3600 / abatesHora; usosMin = s.usosPorMinuto * f; golesHp = hora.golesDeHpPorMinuto;
  } else {
    // Sin hora (no se acaba el SP o solo golpe): abates por hora = 3600 / s por abate; el costo de buffs no cambia nada si sobra SP.
    const spLibre = (x.sp?.regeneradoPorMinuto ?? 0) - (x.sp?.gastoPorMinuto ?? 0);
    segPorAbate = x.abate?.segundosPorAbate; abatesHora = segPorAbate ? 3600 / segPorAbate : 0;
    if (U > 0 && skill && spLibre < U) { abatesHora *= 0.9; }
    usosMin = x.usosDaHabilidadePorMinuto; golesHp = x.pocoes?.hp?.porMinuto ?? null;
  }
  const dr = x.danoRecebido;
  return { ok: true, abatesHora: Math.round(abatesHora * 10) / 10, segPorAbate: B.r1(segPorAbate), danoUso: B.r1(danoUso), usosMin: B.r1(usosMin),
    golesHp: golesHp, hp: x.hp?.maximo, sp: x.sp?.maximo, regen: x.sp?.regeneradoPorMinuto, mant: Math.round(U), basicoDps: B.r1(basico.dps),
    cae: dr?.caiuEm ?? 0, hora: !!hora, regenSemSp: hora?.semSp?.spQueVoltaPorMinuto ?? null, stats: null };
}
export const sum = l => l.reduce((a, b) => a + b, 0);
