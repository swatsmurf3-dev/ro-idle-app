// Arma salida/trascendidas.json y salida/trascendidas.md: la parte trascendida de cuatro builds de la app, con los números del
// motor del juego que dejó variantes.mjs en salida/numeros.json (y el Sumo Sacerdote, que se calcula aquí).
import fs from 'fs';
import { B } from './arnes.mjs';
import { FASES, BASE, atributosAl, JOB_T, JOB_N } from './numeros.mjs';

const N = JSON.parse(fs.readFileSync('salida/numeros.json', 'utf8'));
const NOMBRES = { LK_AURABLADE: 'Aura de Espada', CR_SHIELDCHARGE: 'Golpe de Escudo', CR_SHIELDBOOMERANG: 'Escudo Bumerán', CR_REFLECTSHIELD: 'Escudo Reflectante',
  KN_SPEARBOOMERANG: 'Lanza Bumerán', SN_SIGHT: 'Visión Total', SN_SHARPSHOOTING: 'Tiro Certero', SN_FALCONASSAULT: 'Asalto del Halcón' };
const nombre = c => NOMBRES[c] ?? B.nombreHabilidad(c);
/** [[CODIGO, nivel], …] en el orden de aprender → etapas [id, nivel] y habilidades [id, nivelFinal, nombre, código]. */
function orden(pasos) {
  const etapas = pasos.map(([c, n]) => { const id = B.SKILL_ID.get(c); if (!id) throw new Error('sin id ' + c); return [id, n]; });
  const final = new Map();
  for (const [c, n] of pasos) final.set(c, Math.max(final.get(c) ?? 0, n));
  const llega = new Map(); pasos.forEach(([c, n], i) => { if (n === final.get(c) && !llega.has(c)) llega.set(c, i); });
  const habilidades = [...final.keys()].sort((a, b) => llega.get(a) - llega.get(b)).map(c => [B.SKILL_ID.get(c), final.get(c), nombre(c), c]);
  return { etapas, habilidades };
}
const es = (x, d = 0) => Number(x).toLocaleString('es-ES', { minimumFractionDigits: d, maximumFractionDigits: d, useGrouping: 'always' });
const pct = (a, b) => `${a >= b ? '+' : '−'}${Math.round(Math.abs(a / b - 1) * 100)} %`;
const NIV = [55, 70, 85, 99];
const tot = (n, L, k) => N.base[n][L][k].total;
const comp = n => NIV.map(L => `${es(tot(n, L, 't'))} contra ${es(tot(n, L, 'b'))} al ${L} (${pct(tot(n, L, 't'), tot(n, L, 'b'))})`).join(', ').replace(/, ([^,]*)$/, ' y $1');
const rango = n => { const v = NIV.map(L => Math.round((tot(n, L, 't') / tot(n, L, 'b') - 1) * 100)); return `${Math.min(...v)}–${Math.max(...v)} %`; };
const pot = m => m.por.reduce((s, x) => s + (x.golesHp ?? 0), 0);
const sube = (a, b) => Math.round((a / b - 1) * 100);
const ATR = '(STR/AGI/VIT/INT/DEX/LUK)';
function calculos(n, clase, claseBase, skillTxt, arma) {
  return NIV.flatMap(L => {
    const { t, b } = N.base[n][L];
    return t.por.map((x, i) => [`Nv ${L}`, `${x.nombre} (${x.alvo})`, x.soloGolpe ? 'golpe normal (la habilidad no le gana)' : skillTxt(L), arma(L),
      x.soloGolpe || !x.danoUso ? null : `${es(x.danoUso)} por uso`, `${es(x.abatesHora / 60, 1)} abates por minuto`,
      `${es(x.abatesHora)} abates por hora; atributos ${t.atr.join('/')} ${ATR}, ${clase} job ${t.jobNivel}; HP ${es(x.hp)}, SP ${es(x.sp)}; ` +
      `${es(x.golesHp ?? 0, 1)} Pociones Blancas/min con el monstruo pegando. ${claseBase} de la misma build (job ${b.jobNivel}, ${b.atr.join('/')}): ` +
      `${es(b.por[i].abatesHora)} abates por hora, ${es(b.por[i].golesHp ?? 0, 1)} pociones/min`].filter(Boolean).join(' · '));
  });
}
const NOTA_JOB = cl => `Nivel de clase simulado con la ruta de caza: ${cl} T job 40 hacia el 51; la 2ª trascendida job 30 al 55, 47 al 70, 62 al 85 y 70 hacia el 95.`;

// ── Sumo Sacerdote: Curar y SP con el motor (Bendición y Magnificat puestos) ─────────────────────────────────────────────
const EQ_SUMO = [{ id: 1619 }, { id: 2217 }, { id: 2243 }, { id: 2326 }, { id: 2104 }, { id: 2504 }, { id: 2404 }, { id: 2627 }, { id: 2627 }];
const MED = { 55: 0, 70: 6, 85: 10, 99: 10 };   // Meditatio con el orden de la build y el job de cada nivel (job 47 al 70: 46 puntos)
function sumo(L, trans) {
  const atr = atributosAl(trans ? FASES.sumo : BASE.sumo, L, trans);
  const job = trans ? 'High_Priest' : 'Priest', jobNivel = (trans ? JOB_T : JOB_N)[L], med = trans ? MED[L] : 0;
  const skills = { AL_DP: 5, AL_BLESSING: 10, AL_HEAL: 10, AL_INCAGI: 10, PR_MAGNIFICAT: 5, MG_SRECOVERY: 10, ...(med ? { HP_MEDITATIO: med } : {}) };
  const p = B.personaje({ job, nivel: L, jobNivel, atr, equipo: EQ_SUMO, skills });
  const r = B.motor.simularSustentado({ snapshot: p, alvo: 1015, status: [{ status: 'Blessing', nivel: 10 }, { status: 'Magnificat', nivel: 5 }], skill: 'AL_HEAL', nivel: 10 });
  const x = r.comHabilidade, intTotal = atr[3] + B.bonoDeJob(job, jobNivel).int + 10;
  return { atr, jobNivel, med, cura: Math.floor(Math.floor((L + intTotal) / 8) * 84 * (1 + 0.02 * med)), sp: x.sp.maximo, regen: x.hora?.semSp?.spQueVoltaPorMinuto ?? x.sp.regeneradoPorMinuto, hp: x.hp.maximo };
}
const S = {}; for (const L of NIV) S[L] = { t: sumo(L, true), b: sumo(L, false) };

const builds = [];
{ // ── Lorde ──
  const o = orden([['NV_BASIC', 9], ['SM_SWORD', 10], ['SM_BASH', 5], ['SM_RECOVERY', 10], ['SM_BASH', 10], ['SM_MAGNUM', 5], ['SM_TWOHAND', 4],
    ['KN_SPEARMASTERY', 1], ['KN_PIERCE', 10], ['KN_SPEARMASTERY', 10], ['SM_TWOHAND', 5], ['LK_AURABLADE', 5],
    ['SM_MAGNUM', 10], ['SM_PROVOKE', 8], ['KN_SPEARBOOMERANG', 5], ['KN_AUTOCOUNTER', 5], ['KN_TWOHANDQUICKEN', 10], ['KN_SPEARSTAB', 10]]);
  const V = N.lorde, t99 = N.base.lorde[99].t, esp = V[99].espiral;
  const mejor = ['masSTR', 'masDEX', 'masVIT', 'masINT'].map(k => V[99][k]).reduce((a, c) => (c.total > a.total ? c : a));
  builds.push({ id: 'cavaleiro-lanca', clase: 'Lord_Knight', camino: ['Novice_High', 'Swordman_High', 'Lord_Knight'],
    nombre: 'Lord Caballero — Lanza, Perforar y Aura de Espada (a pie)',
    resumen: `Lo que sigue al renacer de «Caballero — Lanza y Perforar con INT (a pie)»: el mismo Perforar sostenido con INT, más Aura de Espada 5, los 52 puntos de atributo de más y los 69 puntos de habilidad del Lord Caballero (20 más que el Caballero). Mata un ${rango('lorde')} más que el Caballero al mismo nivel.`,
    fases: FASES.lorde, ...o,
    porque: [
      `Perforar sigue siendo el ataque: 7 SP y 3 golpes contra Grandes. Perforar en Espiral 5 (pide además Montar Peco Peco) cuesta 30 SP y contra Grandes no pega más (${es(esp.por[0].danoUso)} por uso contra Zakudam al 99; Perforar, ${es(t99.por[0].danoUso)}): con el SP que regenera, el Lord Caballero mata con ella menos de la mitad (${es(esp.total)} contra ${es(t99.total)} abates/hora al 99, sumando Zakudam y Archdam).`,
      `Aura de Espada 5 cuesta 25 SP por minuto y suma 100 de daño a cada golpe: contra el Grand Orc al 70, Perforar pasa de ${es(V[70].sinAura.por[0].danoUso)} a ${es(N.base.lorde[70].t.por[0].danoUso)} por uso. Abates: ${pct(N.base.lorde[70].t.total, V[70].sinAura.total)} al 70, ${pct(N.base.lorde[85].t.total, V[85].sinAura.total)} al 85 y ${pct(t99.total, V[99].sinAura.total)} al 99. Lanza Dínamo no compensa: sus 40 SP por minuto salen de Perforar y baja la DEF (${pct(V[70].dedicacion.total, N.base.lorde[70].t.total)} al 70, ${pct(V[85].dedicacion.total, N.base.lorde[85].t.total)} al 85, ${pct(V[99].dedicacion.total, t99.total)} al 99).`,
      `Los 52 puntos de más: DEX 30 hasta el 20 (rinde un 4 % más que STR 40), STR 45 y DEX 35 al 40, INT 49 al 55 y STR después. Al 99, AGI 54 (el Caballero, 45) rinde el ${Math.round(t99.total / mejor.total * 100)} % del mejor reparto probado (${mejor.atr.join('/')}) con un ${Math.round((1 - pot(t99) / pot(mejor)) * 100)} % menos de Pociones Blancas (${es(pot(t99), 1)} contra ${es(pot(mejor), 1)} por minuto).`,
      `Contra el Caballero de la misma build (misma lanza y objetivos, abates por hora): ${comp('lorde')}.`,
      'Habilidades: Espadachín T con los 39 puntos de antes del cambio (Pericia con Espada, Golpe Fulminante, Aumentar Recuperación de HP, Impacto Explosivo 5 y Pericia con Espada de Dos Manos 4, que con Golpe Fulminante 5 son lo que pide Aura de Espada). Del Lord Caballero: Pericia con Lanza 1 y Perforar 10 primero (job 1–11), Pericia con Lanza 10, Aura de Espada 5 y después relleno que el bot no usa mal.',
    ],
    cuidados: [
      'No aprende Perforar en Espiral, Lanza Dínamo ni Berserk, a propósito: las dos primeras gastan el SP de Perforar, y Berserk no deja beber pociones y deja el HP al mínimo al terminar (la app no la pone en el bot). Tampoco Montar Peco Peco: la app no alquila el Peco Peco.',
      'Aura de Espada la mantiene el bot puesta como apoyo propio (25 SP por minuto).',
      'Perforar llega a 10 hacia el 52 (Lord Caballero job 11); antes caza con Golpe Fulminante o con Perforar a medias.',
      'Al renacer el equipo queda en la mochila: la Alabarda pide nivel 33 y la Armadura Metálica el 40. El plan de equipo y cartas por nivel es el de la build del Caballero.',
      'Calculada con el motor de combate del juego: monstruo pegando y Pociones Blancas al 50 % del HP, y el SP de Aura de Espada descontado. ' + NOTA_JOB('Espadachín'),
    ],
    calculos: calculos('lorde', 'Lord Caballero', 'El Caballero', () => 'Perforar 10 con Aura de Espada 5', L => `Alabarda +5 con ${L >= 85 ? 'Hidra' : 'Esqueleto Obrero'}`) });
}
{ // ── Paladino ──
  const o = orden([['NV_BASIC', 9], ['SM_BASH', 5], ['SM_SWORD', 10], ['SM_BASH', 10], ['SM_RECOVERY', 10], ['SM_MAGNUM', 9],
    ['CR_TRUST', 7], ['CR_HOLYCROSS', 10], ['CR_TRUST', 10], ['CR_AUTOGUARD', 10], ['AL_CURE', 1], ['AL_DP', 3], ['AL_DEMONBANE', 5], ['AL_HEAL', 10],
    ['CR_SHIELDCHARGE', 3], ['CR_SHIELDBOOMERANG', 3], ['CR_REFLECTSHIELD', 10], ['AL_DEMONBANE', 9]]);
  const V = N.paladino, T = L => N.base.paladino[L].t;
  const refl = L => T(L).por.map((x, i) => `${pct(x.abatesHora, V[L].sinReflector.por[i].abatesHora)} contra ${i ? '' : 'el '}${x.nombre}`).join(' y ');
  const dif = k => [70, 85, 99].flatMap(L => V[L][k].por.map((x, i) => (x.abatesHora / T(L).por[i].abatesHora - 1) * 100));
  const ch = dif('choque'), mg = [70, 85].flatMap(L => V[L].magnum.por.map((x, i) => (x.abatesHora / T(L).por[i].abatesHora - 1) * 100)).concat([(V[99].magnum.por[1].abatesHora / T(99).por[1].abatesHora - 1) * 100]);
  const gl = [70, 85, 99].map(L => (V[L].gloria.total / T(L).total - 1) * 100);
  const r4 = L => V[L].r4crux.por.reduce((s, x, i) => s + Math.max(x.abatesHora, V[L].r4magnum.por[i].abatesHora), 0);
  const r = (l, f = Math.round) => `${f(Math.min(...l)) > 0 ? '+' : '−'}${Math.abs(f(Math.min(...l)))} % y ${f(Math.max(...l)) >= 0 ? '+' : '−'}${Math.abs(f(Math.max(...l)))} %`;
  builds.push({ id: 'templario-crux', clase: 'Paladin', camino: ['Novice_High', 'Swordman_High', 'Paladin'],
    nombre: 'Paladín — Crux Divinum y Escudo Reflectante',
    resumen: `Lo que sigue al renacer de «Cruzado — Crux Divinum (espada y escudo)»: caza no muertos y demonios con Crux Divinum 10, aguanta con Bloqueo 10, Fe 10 y Curar 10, y con los puntos de más suma Escudo Reflectante 10 (devuelve el 40 % del daño cuerpo a cuerpo). Mata un ${rango('paladino')} más que el Cruzado al mismo nivel.`,
    fases: FASES.paladino, ...o,
    porque: [
      `Escudo Reflectante 10 (16 SP por minuto) es lo que más suma: devuelve el 40 % de cada golpe cuerpo a cuerpo. Al 85, ${refl(85)}; al 99, ${refl(99)}.`,
      `Los otros ataques del Paladín, probados con el motor: Impacto Rápido rinde casi como Crux Divinum (entre ${r(ch)} según el monstruo) y Gloria Domini (2.000 fijos por uso) mata un ${Math.round(-Math.max(...gl))}–${Math.round(-Math.min(...gl))} % menos. Crux Magnum cuesta HP en cada uso y solo gana contra el Necromante al 99 (${es(V[99].magnum.por[0].abatesHora)} contra ${es(T(99).por[0].abatesHora)} abates/hora); para que quepan sus 10 puntos el Escudo Reflectante queda en 4: ${pct(r4(85), T(85).total)} de abates al 85 y ${pct(r4(99), T(99).total)} al 99, todo por el Necromante.`,
      `Los 52 puntos de más: DEX 26 desde el principio (al 20 rinde un 8 % más que STR 32) y STR 5 por encima de la base en cada fase; lo que sobra, a INT y VIT. Al 99, ${T(99).atr.join('/')} (el Cruzado: ${N.base.paladino[99].b.atr.join('/')}).`,
      `Contra el Cruzado de la misma build (mismo equipo y objetivos, abates por hora): ${comp('paladino')}.`,
      'Habilidades: Espadachín T con Golpe Fulminante, Pericia con Espada, Aumentar Recuperación de HP e Impacto Explosivo 9; sin Provocar ni Aguante (solo hay 39 puntos antes del cambio, y Aguante gasta SP si el personaje queda de tanque). Del Paladín, el orden del Cruzado (Fe 7, Crux Divinum 10, Fe 10, Bloqueo 10, Medicar, Protección Divina 3, Flagelo del Mal 5, Curar 10), después Golpe de Escudo 3 y Escudo Bumerán 3 (los pide el Escudo Reflectante), Escudo Reflectante 10 y Flagelo del Mal hasta 9.',
    ],
    cuidados: [
      `Massacre sigue siendo el que más castiga: unas ${es(T(85).por[0].golesHp, 0)} Pociones Blancas por minuto al 85 (${es(N.base.paladino[85].b.por[0].golesHp, 0)} el Cruzado). El Escudo Reflectante le devuelve daño, pero no le quita golpes.`,
      'El Escudo Reflectante lo mantiene el bot puesto como apoyo propio (16 SP por minuto). Bloqueo (6 SP por minuto), solo cuando en el grupo le toca de tanque: sola, la app no lo pone. Los cálculos son con Bloqueo, como los del Cruzado.',
      'Crux Divinum pide Fe 7: del 51 al ~52 (Paladín job 1–7) caza con Golpe Fulminante.',
      'Hasta el ~51 sigue siendo Espadachín T: la Flamberge (solo Caballero y Cruzado, y sus trascendidas) espera al cambio de clase. El plan de equipo y cartas por nivel es el de la build del Cruzado.',
      'Calculada con el motor de combate del juego: monstruo pegando y Pociones Blancas al 50 % del HP, y el SP de Bloqueo y del Escudo Reflectante descontado. ' + NOTA_JOB('Espadachín'),
    ],
    calculos: calculos('paladino', 'Paladín', 'El Cruzado', L => L >= 85 ? 'Crux Divinum 10 con Bloqueo 10 y Escudo Reflectante 10' : 'Crux Divinum 10 con Bloqueo', () => 'Flamberge +5 y Escudo +4') });
}
{ // ── Sumo Sacerdote ──
  const o = orden([['NV_BASIC', 9], ['AL_HEAL', 3], ['AL_DP', 5], ['AL_BLESSING', 10], ['AL_INCAGI', 1], ['AL_HEAL', 10], ['AL_INCAGI', 10], ['AL_CURE', 1], ['AL_ANGELUS', 3],
    ['PR_MAGNIFICAT', 5], ['MG_SRECOVERY', 4], ['PR_STRECOVERY', 1], ['PR_IMPOSITIO', 3], ['HP_ASSUMPTIO', 5], ['ALL_RESURRECTION', 4], ['MG_SRECOVERY', 10], ['PR_IMPOSITIO', 5],
    ['AL_HOLYWATER', 1], ['AL_RUWACH', 1], ['PR_ASPERSIO', 3], ['PR_LEXDIVINA', 5], ['HP_MEDITATIO', 10], ['PR_KYRIE', 4], ['PR_GLORIA', 5], ['AL_ANGELUS', 10], ['PR_SUFFRAGIUM', 3]]);
  const t99 = S[99].t, b99 = S[99].b;
  builds.push({ id: 'sacerdote-suporte', clase: 'High_Priest', camino: ['Novice_High', 'Acolyte_High', 'High_Priest'],
    nombre: 'Sumo Sacerdote — Apoyo de grupo con Assumptio y Meditatio',
    resumen: 'Lo que sigue al renacer de «Sacerdote — Apoyo de grupo»: los mismos buffs y curas, con Assumptio 5 al tanque (en lugar de Kyrie: el juego quita una al poner la otra) y Meditatio 10 (+20 % a Curar y +30 % a la recuperación de SP). INT 99 desde el 85 y lo que sobra a VIT.',
    fases: FASES.sumo, ...o,
    porque: [
      `Lo que más cambia es el SP: la trascendencia da un 25 % más de SP máximo y Meditatio 10 suma un 10 % más, un 30 % a la recuperación y un 20 % a Curar. Al 99, Curar pasa de ${es(b99.cura)} a ${es(t99.cura)} por uso, el SP máximo de ${es(b99.sp)} a ${es(t99.sp)} y lo que recupera por minuto con Magnificat de ${es(b99.regen)} a ${es(t99.regen)} (${pct(t99.regen, b99.regen)}).`,
      'Assumptio 5 (60 SP cada 100 s) reduce a la mitad el daño que recibe el tanque. Reemplaza a Kyrie Eleison: el juego quita Kyrie al poner Assumptio y al revés, así que Kyrie 4 queda solo como requisito de Gloria y la app no la pone en el bot mientras haya Assumptio.',
      `Los 52 puntos de más van primero a INT (99 al 85; el Sacerdote, 95) y después a VIT (${t99.atr[2]} al 99, contra ${b99.atr[2]}): HP ${es(t99.hp)} contra ${es(b99.hp)}.`,
      `Contra el Sacerdote de la misma build (Curar por uso / SP que recupera por minuto con Magnificat): ${NIV.map(L => `${es(S[L].t.cura)}/${es(S[L].t.regen)} contra ${es(S[L].b.cura)}/${es(S[L].b.regen)} al ${L}`).join(', ').replace(/, ([^,]*)$/, ' y $1')}.`,
      'Orden: del Acólito T, lo mismo que la base sin Teletransporte, Portal ni Pneuma (solo hay 39 puntos antes del cambio). Del Sumo Sacerdote: Magnificat, Assumptio y Resurrección primero; Meditatio (con Aqua Benedicta, Revelación, Aspersio 3 y Lex Divina 5, que pide) antes que Gloria, Angelus 10 y Suffragium.',
    ],
    cuidados: [
      'La app deja Kyrie fuera del bot cuando hay Assumptio: con las dos, una quitaría a la otra en cada vuelta y se iría el SP.',
      'Aspersio y Lex Divina están solo por ser requisitos de Meditatio.',
      'Sigue siendo apoyo puro: en grupo cura y da buffs; sola caza poco.',
      'El plan de equipo y cartas por nivel es el de la build del Sacerdote.',
      'Calculada con el motor de combate del juego: Curar con Bendición 10 y Meditatio; SP con Magnificat y Aumentar Recuperación de SP 10. ' + NOTA_JOB('Acólito'),
    ],
    calculos: NIV.map(L => { const { t, b } = S[L]; return `Nv ${L} · Curar 10 · ${es(t.cura)} por uso (el Sacerdote: ${es(b.cura)}) · SP ${es(t.sp)} (${es(b.sp)}), recupera ${es(t.regen)} por minuto con Magnificat (${es(b.regen)}) · HP ${es(t.hp)} (${es(b.hp)}) · atributos ${t.atr.join('/')} ${ATR}, Sumo Sacerdote job ${t.jobNivel}, Meditatio ${t.med}`; }) });
}
{ // ── Atirador de Elite ──
  const o = orden([['NV_BASIC', 9], ['AC_OWL', 10], ['AC_VULTURE', 1], ['AC_CONCENTRATION', 10], ['AC_DOUBLE', 10], ['AC_VULTURE', 9],
    ['AC_VULTURE', 10], ['HT_BEASTBANE', 1], ['HT_FALCON', 1], ['HT_BLITZBEAT', 5], ['HT_STEELCROW', 10], ['SN_SIGHT', 10],
    ['AC_SHOWER', 10], ['HT_BEASTBANE', 10], ['SN_SHARPSHOOTING', 5], ['SN_FALCONASSAULT', 5],
    ['HT_SKIDTRAP', 1], ['HT_LANDMINE', 1], ['HT_FLASHER', 1], ['HT_SANDMAN', 1], ['HT_FREEZINGTRAP', 1], ['HT_ANKLESNARE', 1], ['HT_SHOCKWAVE', 1], ['HT_BLASTMINE', 1], ['HT_CLAYMORETRAP', 4]]);
  const V = N.atirador, T = L => N.base.atirador[L].t;
  const vs = (k, L) => pct(T(L).total, V[L][k].total);
  const vientos = [70, 85, 99].map(L => -(V[L].viento.total / T(L).total - 1) * 100);
  builds.push({ id: 'cacador-dex', clase: 'Sniper', camino: ['Novice_High', 'Archer_High', 'Sniper'],
    nombre: 'Francotirador — DEX/AGI con Visión Total y halcón',
    resumen: `Lo que sigue al renacer de «Cazador — DEX/AGI con Ráfaga de Flechas y halcón»: el mismo arco con golpe normal, halcón automático y Ráfaga de Flechas, más Visión Total 10 (+5 a todos los atributos, +20 % de daño y +10 de crítico). Los puntos de más van a DEX y AGI al principio y a LUK después (más halcón). Mata un ${rango('atirador')} más que el Cazador al mismo nivel.`,
    fases: FASES.atirador, ...o,
    porque: [
      `Visión Total es lo que más suma: ${vs('vr0', 70)} de abates al 70, ${vs('vr0', 85)} al 85 y ${vs('vr0', 99)} al 99. Con INT 14 recupera 52–75 SP por minuto y Visión Total 10 con Concentrar 10 piden 97,5: no alcanza a tenerla siempre puesta, pero igual rinde más que la 4 (50 SP por minuto, casi siempre puesta): ${[70, 85, 99].map(L => `${es(T(L).total)} contra ${es(V[L].vr4.total)} al ${L}`).join(', ').replace(/, ([^,]*)$/, ' y $1')}.`,
      `Tiro Certero y Asalto del Halcón no le ganan a la Ráfaga por SP (al 99, sin Visión Total: ${es(V[99].tiroSinVR.total)} y ${es(V[99].asaltoSinVR.total)} abates/hora contra ${es(V[99].rafagaSinVR.total)}) y Caminante del Viento resta un ${Math.round(Math.min(...vientos))}–${Math.round(Math.max(...vientos))} % (15 SP por minuto): las dos primeras son relleno y Caminante del Viento no va.`,
      'Los 52 puntos de más: DEX y AGI hasta el 45 (al 20, DEX 46 rinde un 16 % más que AGI 25) y desde el 46 a LUK, que llega a 45 (el Cazador, 36): el halcón sale más.',
      `Contra el Cazador de la misma build (mismo arco y objetivos, abates por hora): ${comp('atirador')}.`,
      'Habilidades: del Arquero T, Ojos de Búho 10, Concentrar 10, Ráfaga de Flechas 10 y Ojos de Águila 9 (los 39 puntos de antes del cambio). Del Francotirador: Ojos de Águila 10, el halcón (Flagelo de las Fieras 1, Adiestrar Ave, Ataque Aéreo 5, Garras de Acero 10), Visión Total 10, Lluvia de Flechas 10, Flagelo de las Fieras 10, Tiro Certero 5, Asalto del Halcón 5 y trampas de relleno.',
    ],
    cuidados: [
      'Visión Total la mantiene el bot como apoyo propio y la vuelve a poner cuando le alcanza el SP; con poco SP rinde el golpe normal con el halcón y la Ráfaga sale con lo que sobra.',
      `Kavach Icarus sigue costando unas ${es(T(85).por[0].golesHp, 0)} Pociones Blancas por minuto al 85 (${es(N.base.atirador[85].b.por[0].golesHp, 0)} el Cazador).`,
      'Visión Total llega a 10 hacia el 55 (Francotirador job 29); antes, el halcón y Garras de Acero.',
      'Hasta el ~51 sigue siendo Arquero T: el Arco de Caza (solo Cazador y Francotirador) espera al cambio de clase. Las trampas son relleno (el bot no las pone solo). El plan de equipo y cartas por nivel es el de la build del Cazador.',
      'Calculada con el motor de combate del juego: monstruo pegando y Pociones Blancas al 50 % del HP; Visión Total puesta el tiempo que el SP alcanza. ' + NOTA_JOB('Arquero'),
    ],
    calculos: calculos('atirador', 'Francotirador', 'El Cazador', () => 'Ráfaga de Flechas 10 con Visión Total 10', () => 'Arco de Caza con Flecha de Caza') });
}
fs.writeFileSync('salida/trascendidas.json', JSON.stringify({ grupo: 'trascendidas', builds }, null, 1) + '\n');
// ── El informe ──
const md = ['# Builds trascendidas', '', 'La parte trascendida de las builds que se usan hoy (KnightSkuner, Redingo, SarenixX) y una de arquero. Cada una sigue a su build base después del renacimiento:',
  'Aprendiz T (9 puntos), la 1ª clase T hasta el job 40 (39 puntos) y la 2ª trascendida (69 puntos); 52 puntos de atributo más que la base en cada nivel. Números del motor de combate del juego (salida/numeros.json).', ''];
for (const b of builds) {
  md.push(`## ${b.nombre}`, '', `\`${b.id}\` · ${b.camino.join(' › ')}`, '', b.resumen, '', '**Atributos por fase** (STR/AGI/VIT/INT/DEX/LUK)', '');
  md.push('| Niveles | STR | AGI | VIT | INT | DEX | LUK |', '|---|---|---|---|---|---|---|', ...b.fases.map(f => `| ${f[0]}–${f[1]} | ${f.slice(2).join(' | ')} |`), '');
  md.push('**Orden de las habilidades**', '', b.etapas.map(([id, nv]) => `${nombre(B.SKILL_COD.get(id))} ${nv}`).join(' → '), '', '**Por qué**', '', ...b.porque.map(x => `- ${x}`), '', '**Cuidados**', '', ...b.cuidados.map(x => `- ${x}`), '', '**Cálculos**', '', ...b.calculos.map(x => `- ${x}`), '');
}
fs.writeFileSync('salida/trascendidas.md', md.join('\n'));
for (const b of builds) console.log(b.id, '→', b.nombre, '|', b.habilidades.length, 'habilidades,', b.etapas.length, 'etapas');
for (const b of builds) { console.log('\n#', b.id); console.log(b.resumen); for (const x of b.porque) console.log(' -', x); }
