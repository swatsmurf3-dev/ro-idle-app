// Arma salida/trascendidas.json y salida/trascendidas.md: la parte trascendida de seis builds de la app, con los números del
// motor del juego que dejó variantes.mjs en salida/numeros.json (y el Sumo Sacerdote, las canciones del Ministril y las danzas de la
// Gitana, que se calculan aquí).
import fs from 'fs';
import { B } from './arnes.mjs';
import { FASES, BASE, CASOS, atributosAl, JOB_T, JOB_N } from './numeros.mjs';

const N = JSON.parse(fs.readFileSync('salida/numeros.json', 'utf8'));
const NOMBRES = { LK_AURABLADE: 'Aura de Espada', CR_SHIELDCHARGE: 'Golpe de Escudo', CR_SHIELDBOOMERANG: 'Escudo Bumerán', CR_REFLECTSHIELD: 'Escudo Reflectante',
  KN_SPEARBOOMERANG: 'Lanza Bumerán', SN_SIGHT: 'Visión Total', SN_SHARPSHOOTING: 'Tiro Certero', SN_FALCONASSAULT: 'Asalto del Halcón',
  CG_TAROTCARD: 'Tarot del Destino' };
const nombre = c => NOMBRES[c] ?? B.nombreHabilidad(c);
// Los nombres del juego en español (juego.json › nombresHabilidades, de la traducción oficial): la Gitana (v1.245) ya va con ellos.
const JUEGO = JSON.parse(fs.readFileSync('/home/user/ro-idle-app/nucleo/src/main/resources/roidle/nucleo/juego.json', 'utf8'));
const OFICIAL = new Map(Object.entries(JUEGO.nombresHabilidades ?? {}).map(([id, n]) => [Number(id), n]));
const oficial = c => OFICIAL.get(B.SKILL_ID.get(c)) ?? nombre(c);
/** [[CODIGO, nivel], …] en el orden de aprender → etapas [id, nivel] y habilidades [id, nivelFinal, nombre, código]. */
function orden(pasos, nombre_ = nombre) {
  const etapas = pasos.map(([c, n]) => { const id = B.SKILL_ID.get(c); if (!id) throw new Error('sin id ' + c); return [id, n]; });
  const final = new Map();
  for (const [c, n] of pasos) final.set(c, Math.max(final.get(c) ?? 0, n));
  const llega = new Map(); pasos.forEach(([c, n], i) => { if (n === final.get(c) && !llega.has(c)) llega.set(c, i); });
  const habilidades = [...final.keys()].sort((a, b) => llega.get(a) - llega.get(b)).map(c => [B.SKILL_ID.get(c), final.get(c), nombre_(c), c]);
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
    return t.por.map((x, i) => [`Nv ${L}`, `${x.nombre} (${x.alvo})`, x.soloGolpe ? 'golpe normal (la habilidad no le gana)' : skillTxt(L), arma(L, x.alvo),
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
    // v1.279: el Peco Peco (Montar Peco Peco pide Aguante 1, y Aguante, Provocar 5) en vez de Mandoble Acelerado 10, que con lanza no sale.
    ['SM_PROVOKE', 5], ['SM_ENDURE', 1], ['KN_RIDING', 1], ['KN_CAVALIERMASTERY', 5],
    ['SM_MAGNUM', 10], ['SM_PROVOKE', 8], ['KN_SPEARBOOMERANG', 5], ['KN_AUTOCOUNTER', 5], ['KN_SPEARSTAB', 10], ['KN_BRANDISHSPEAR', 3]], oficial);
  const V = N.lorde, t99 = N.base.lorde[99].t, esp = V[99].espiral;
  // Montado contra la misma a pie (v1.279): por nivel y por monstruo.
  const T = L => N.base.lorde[L].t, monta = L => pct(T(L).total, V[L].aPie.total);
  const montaEn = (L, i) => `${pct(T(L).por[i].abatesHora, V[L].aPie.por[i].abatesHora)} contra ${T(L).por[i].nombre}`;
  const mejor = ['masSTR', 'masDEX', 'masVIT', 'masINT'].map(k => V[99][k]).reduce((a, c) => (c.total > a.total ? c : a));
  builds.push({ id: 'cavaleiro-lanca', clase: 'Lord_Knight', camino: ['Novice_High', 'Swordman_High', 'Lord_Knight'],
    nombre: 'Lord Caballero — Lanza, Perforar y Aura de Espada (en Peco Peco)',
    resumen: `Lo que sigue al renacer de «Caballero — Lanza y Perforar con INT (en Peco Peco)»: el mismo Perforar sostenido con INT, más Aura de Espada 5, los 52 puntos de atributo de más y los 69 puntos de habilidad del Lord Caballero (20 más que el Caballero), y otra vez en el Peco Peco desde la Maestría de Caballería 5. Mata un ${rango('lorde')} más que el Caballero al mismo nivel.`,
    fases: FASES.lorde, ...o,
    porque: [
      `Perforar sigue siendo el ataque: 7 SP y 3 golpes contra Grandes. Perforar en Espiral 5 cuesta 30 SP y contra Grandes no pega más (${es(esp.por[0].danoUso)} por uso contra Zakudam al 99; Perforar, ${es(t99.por[0].danoUso)}): con el SP que regenera, el Lord Caballero mata con ella menos de la mitad (${es(esp.total)} contra ${es(t99.total)} abates/hora al 99, sumando Zakudam y Archdam).`,
      `Aura de Espada 5 cuesta 25 SP por minuto y suma 100 de daño a cada golpe: contra el Grand Orc al 70, Perforar pasa de ${es(V[70].sinAura.por[0].danoUso)} a ${es(N.base.lorde[70].t.por[0].danoUso)} por uso. Abates: ${pct(N.base.lorde[70].t.total, V[70].sinAura.total)} al 70, ${pct(N.base.lorde[85].t.total, V[85].sinAura.total)} al 85 y ${pct(t99.total, V[99].sinAura.total)} al 99. Lanza Dínamo no compensa: sus 40 SP por minuto salen de Perforar y baja la DEF (${pct(V[70].dedicacion.total, N.base.lorde[70].t.total)} al 70, ${pct(V[85].dedicacion.total, N.base.lorde[85].t.total)} al 85, ${pct(V[99].dedicacion.total, t99.total)} al 99).`,
      `Los 52 puntos de más: DEX 30 hasta el 20 (rinde un 4 % más que STR 40), STR 45 y DEX 35 al 40, INT 49 al 55 y STR después. Al 99, AGI 54 (el Caballero, 45) rinde el ${Math.round(t99.total / mejor.total * 100)} % del mejor reparto probado (${mejor.atr.join('/')}) con un ${Math.round((1 - pot(t99) / pot(mejor)) * 100)} % menos de Pociones Blancas (${es(pot(t99), 1)} contra ${es(pot(mejor), 1)} por minuto).`,
      `En el Peco Peco (Montar Peco Peco 1 y Maestría de Caballería 5 en vez de Mandoble Acelerado 10, que con lanza no sale): el golpe va igual de rápido que a pie, la Maestría de Lanza da 5 por nivel en vez de 4 y al Mediano le pega como al Grande. Contra la misma build a pie (abates por hora): ${monta(70)} al 70 (${montaEn(70, 1)}), ${monta(85)} al 85 (${montaEn(85, 1)}) y ${monta(99)} al 99 (${montaEn(99, 0)} y ${montaEn(99, 1)}). Además carga 1.000 más.`,
      `Contra el Caballero de la misma build (misma lanza y objetivos, los dos en el Peco Peco desde la Maestría de Caballería 5; abates por hora): ${comp('lorde')}.`,
      'Habilidades: Espadachín T con los 39 puntos de antes del cambio (Pericia con Espada, Golpe Fulminante, Aumentar Recuperación de HP, Impacto Explosivo 5 y Pericia con Espada de Dos Manos 4, que con Golpe Fulminante 5 son lo que pide Aura de Espada). Del Lord Caballero: Pericia con Lanza 1 y Perforar 10 primero (job 1–11), Pericia con Lanza 10, Aura de Espada 5, Provocar 5, Aguante 1, Montar Peco Peco 1 y Maestría de Caballería 5 (hacia el job 38) y después relleno que el bot no usa mal.',
    ],
    cuidados: [
      'No aprende Perforar en Espiral, Lanza Dínamo ni Berserk, a propósito: las dos primeras gastan el SP de Perforar, y Berserk no deja beber pociones y deja el HP al mínimo al terminar (la app no la pone en el bot).',
      'En el Peco Peco desde la Maestría de Caballería 5 (Lord Caballero job 38, hacia el 62): la app la sube sola, gratis, como el botón «Montar» de la mochila; antes caza a pie. Aguante 1 está solo porque Montar Peco Peco lo pide: la app no lo usa (es para los tanques).',
      'Aura de Espada la mantiene el bot puesta como apoyo propio (25 SP por minuto).',
      'Perforar llega a 10 hacia el 52 (Lord Caballero job 11); antes caza con Golpe Fulminante o con Perforar a medias.',
      'Al renacer el equipo queda en la mochila: la Alabarda pide nivel 33 y la Armadura Metálica el 40. El plan de equipo y cartas por nivel es el de la build del Caballero.',
      'Calculada con el motor de combate del juego: monstruo pegando y Pociones Blancas al 50 % del HP, y el SP de Aura de Espada descontado. ' + NOTA_JOB('Espadachín'),
    ],
    calculos: calculos('lorde', 'Lord Caballero', 'El Caballero', L => L >= 70 ? 'Perforar 10 con Aura de Espada 5, en el Peco Peco' : 'Perforar 10 con Aura de Espada 5', L => `Alabarda +5 con ${L >= 85 ? 'Hidra' : 'Esqueleto Obrero'}`) });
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
{ // ── Menestrel (Ministril, v1.241): la del Bardo de grupo ──
  const o = orden([['NV_BASIC', 9], ['AC_OWL', 10], ['AC_VULTURE', 1], ['AC_CONCENTRATION', 1], ['AC_DOUBLE', 10], ['AC_CONCENTRATION', 10], ['AC_VULTURE', 9],
    ['BA_MUSICALLESSON', 3], ['BA_MUSICALSTRIKE', 1], ['BA_MUSICALLESSON', 10], ['BD_ADAPTATION', 1], ['BA_DISSONANCE', 3],
    ['BA_ASSASSINCROSS', 10], ['BA_APPLEIDUN', 10], ['BA_WHISTLE', 10], ['BA_POEMBRAGI', 10], ['AC_VULTURE', 10], ['AC_SHOWER', 10], ['CG_TAROTCARD', 3]]);
  const V = N.menestrel, T = L => N.base.menestrel[L].t, Bb = L => N.base.menestrel[L].b;
  // Lo que dan sus canciones al grupo: las fórmulas del juego (motor: skill_unitsetting; Actuaciones.kt) con la ficha del motor al 99.
  const ficha = trans => {
    const c = CASOS.menestrel[trans ? 'trans' : 'base'](99), atr = atributosAl(trans ? FASES.menestrel : BASE.menestrel, 99, trans);
    const equipo = c.equipo.map(e => ({ ...e, cartas: (e.cartas ?? []).slice(0, B.ITEM.get(e.id)?.slots ?? 0) }));
    const p = B.personaje({ job: c.job, nivel: 99, jobNivel: (trans ? JOB_T : JOB_N)[99], atr, equipo, skills: c.skills, municion: 1752 });
    return B.motor.simularBasico({ snapshot: p, alvo: 1668, status: c.status }).stats.atributos;
  };
  const q = Math.trunc, lec = 10;
  const canta = (a, bragi) => ({ crep: 15 + q(a.agi / 20) + lec / 2, idun: 25 + q(a.vit / 10) + lec / 2, cura: 80 + q(a.vit / 2) + 5 * lec,
    flee: 10 + q(a.agi / 10) + lec / 2, lanza: 3 * bragi + q(a.dex / 10) + lec, espera: (bragi >= 10 ? 50 : 3 * bragi) + q(a.int / 5) + 2 * lec });
  const ft = ficha(true), fb = ficha(false), ct = canta(ft, 10), cb = canta(fb, 4);
  const hp = NIV.map(L => sube(T(L).por[0].hp, Bb(L).por[0].hp));
  builds.push({ id: 'bardo-suporte', clase: 'Clown', camino: ['Novice_High', 'Archer_High', 'Clown'],
    nombre: 'Ministril — Apoyo con instrumento (Flecha Melódica 1 y Poema de Bragi 10)',
    resumen: `Lo que sigue al renacer de «Bardo — Apoyo con instrumento (Flecha Melódica 1 y canciones)»: las mismas canciones y la Flecha Melódica 1, con Poema de Bragi 10 (el Bardo llega a 4): −${ct.lanza} % de conjuración y −${ct.espera} % de retraso tras la habilidad para el grupo. Los puntos de más van a DEX hasta el 72 y a AGI después. Mata un ${rango('menestrel')} más que el Bardo al mismo nivel y tiene un ${Math.min(...hp)}–${Math.max(...hp)} % más de HP.`,
    fases: FASES.menestrel, ...o,
    porque: [
      `Poema de Bragi 10 es lo que más cambia para el grupo: al Bardo sus 49 puntos solo le dan para la 4; con los 69 del Ministril van las cuatro canciones a 10. Con la ficha del 99 (AGI ${ft.agi}, VIT ${ft.vit}, DEX ${ft.dex}, INT ${ft.int} y Lecciones de Música 10): Poema de Bragi −${ct.lanza} % de conjuración y −${ct.espera} % de retraso tras la habilidad (el Bardo con la 4: −${cb.lanza} % y −${cb.espera} %), Crepúsculo Sangriento +${ct.crep} % de velocidad de ataque (no con arco ni pistola; el Bardo, +${cb.crep} %), Manzanas de Idun +${ct.idun} % de HP máximo y ${ct.cura} HP cada 6 s, y Asovio +${ct.flee} de FLEE (el Bardo, +${cb.flee}).`,
      'Volcán de Flechas no va: mientras canta, el juego solo deja usar Flecha Melódica, Calentamiento, Lanzar Flecha y Anhelo de Libertad, y en grupo canta todo el tiempo. Si la app la eligiera contra un monstruo, el Ministril se quedaría sin pegarle. Anhelo de Libertad pide un dúo en curso (con una Gitana), Control de Marionetas no deja usar otra habilidad mientras dura, Báculo de Hermode pide estar cerca de un Portal y Dicha Protectora es un dúo: ninguna sirve en este grupo.',
      `Los 52 puntos de más: DEX primero hasta el 72 (al 55, ${es(T(55).total)} abates/hora contra ${es(V[55].agiDex.total)} con AGI primero) y AGI desde el 73 (al 85, ${es(T(85).total)} contra ${es(V[85].dexAgi.total)} con DEX hasta el final). Al 99, AGI 80 y DEX 97 en vez de 77 y 99: ${es(T(99).total)} contra ${es(V[99].fin99.total)}, y la ficha pasa de 100 de AGI (Crepúsculo y Asovio, +1). INT 50 y VIT 30, como el Bardo.`,
      `Contra el Bardo de la misma build (mismo instrumento, flechas y objetivos; sola, con Flecha Melódica y golpe normal; abates por hora): ${comp('menestrel')}. HP al 99: ${es(T(99).por[0].hp)} contra ${es(Bb(99).por[0].hp)}.`,
      'Habilidades: del Arquero T, Ojos de Búho 10, Concentrar 10, Ráfaga de Flechas 10 y Ojos de Águila 9 (los 39 puntos de antes del cambio). Del Ministril: las del Bardo (Lecciones de Música 10, Flecha Melódica 1, Calentamiento, Disonancia 3, Crepúsculo Sangriento 10, Manzanas de Idun 10 y Asovio 10) con Poema de Bragi 10, Ojos de Águila 10 y de relleno Lluvia de Flechas 10 y Tarot del Destino 3.',
    ],
    cuidados: [
      'Flecha Melódica se queda en 1, como en el Bardo: el bot la usa al nivel aprendido y la 1 cuesta 1 SP.',
      'En grupo canta todo el tiempo y no da golpe normal: solo sale la Flecha Melódica, una por punto de SP. Sola no canta y pega también con el instrumento.',
      'Hasta el ~51 sigue siendo Arquero T, con arco y Ráfaga de Flechas: la Guitarra y el Laúd Oriental (solo Bardo y Ministril) esperan al cambio de clase, y la Flecha Melódica, a Lecciones de Música 3 (job 4).',
      `Sola, Kavach Icarus sigue costando unas ${es(T(85).por[0].golesHp, 0)} Pociones Blancas por minuto al 85 (${es(Bb(85).por[0].golesHp, 0)} el Bardo); en grupo los golpes van al tanque.`,
      'Ojos de Águila 10 llega hacia el 80 (job 57). Lluvia de Flechas (solo sale con arco) y Tarot del Destino (el bot del juego la trae apagada) son relleno: el bot no las usa. El plan de equipo y cartas por nivel es el de la build del Bardo.',
      'Calculada con el motor de combate del juego: sola, monstruo pegando y Pociones Blancas al 50 % del HP; Concentrar 10 puesto y la flecha del elemento de cada monstruo. Las canciones, con las fórmulas del juego y la ficha del motor. ' + NOTA_JOB('Arquero'),
    ],
    calculos: [...calculos('menestrel', 'Ministril', 'El Bardo', () => 'Flecha Melódica 1', (L, alvo) => `${L >= 70 ? 'Laúd Oriental +4' : 'Guitarra +5'} con ${B.nombreObjeto(CASOS.menestrel.trans(L).municion(alvo))}`),
      `Nv 99 · canciones para el grupo · ficha AGI ${ft.agi}, VIT ${ft.vit}, DEX ${ft.dex}, INT ${ft.int} (el Bardo: ${fb.agi}, ${fb.vit}, ${fb.dex}, ${fb.int}) · Crepúsculo Sangriento 10: +${ct.crep} % de velocidad de ataque (+${cb.crep} %) · Manzanas de Idun 10: +${ct.idun} % de HP y ${ct.cura} HP cada 6 s (+${cb.idun} % y ${cb.cura}) · Asovio 10: +${ct.flee} de FLEE (+${cb.flee}) · Poema de Bragi 10: −${ct.lanza} % de conjuración y −${ct.espera} % de retraso (la 4 del Bardo: −${cb.lanza} % y −${cb.espera} %)`] });
}
{ // ── Cigana (Gitana, v1.245): la de la Bailarina, la artista del grupo cuando el personaje es mujer ──
  const o = orden([['NV_BASIC', 9], ['AC_OWL', 10], ['AC_VULTURE', 1], ['AC_CONCENTRATION', 1], ['AC_DOUBLE', 10], ['AC_CONCENTRATION', 10], ['AC_VULTURE', 9],
    ['DC_DANCINGLESSON', 3], ['DC_THROWARROW', 1], ['DC_DANCINGLESSON', 10], ['BD_ADAPTATION', 1], ['DC_UGLYDANCE', 3],
    ['DC_SERVICEFORYOU', 10], ['DC_FORTUNEKISS', 10], ['DC_HUMMING', 10], ['DC_DONTFORGETME', 4], ['AC_VULTURE', 10], ['DC_DONTFORGETME', 10], ['AC_SHOWER', 10], ['CG_TAROTCARD', 3]], oficial);
  const V = N.gitana, T = L => N.base.gitana[L].t, Bb = L => N.base.gitana[L].b;
  // Lo que dan sus danzas al grupo: las fórmulas del juego (motor: skill_unitsetting; Actuaciones.kt) con la ficha del motor al 99.
  const ficha = trans => {
    const c = CASOS.gitana[trans ? 'trans' : 'base'](99), atr = atributosAl(trans ? FASES.gitana : BASE.gitana, 99, trans);
    const equipo = c.equipo.map(e => ({ ...e, cartas: (e.cartas ?? []).slice(0, B.ITEM.get(e.id)?.slots ?? 0) }));
    const p = B.personaje({ job: c.job, nivel: 99, jobNivel: (trans ? JOB_T : JOB_N)[99], atr, equipo, skills: c.skills, municion: 1752 });
    return B.motor.simularBasico({ snapshot: p, alvo: 1668, status: c.status }).stats.atributos;
  };
  const q = Math.trunc, lec = 10, nv = 10;
  const baila = a => ({ sp: 15 + nv + q(a.int / 10) + lec / 2, uso: 20 + 3 * nv + q(a.int / 10) + lec / 2, crit: 10 + nv + q(a.luk / 10) + lec / 2,
    hit: 1 + 2 * nv + q(a.dex / 10) + lec });
  const ft = ficha(true), fb = ficha(false), ct = baila(ft), cb = baila(fb), c7 = baila({ ...ft, luk: ft.luk - (T(99).atr[5] - V[99].luk7.atr[5]) });
  const hp = NIV.map(L => sube(T(L).por[0].hp, Bb(L).por[0].hp));
  const arma = L => L >= 70 ? 'Látigo de la Reina +4' : 'Látigo de Rante +5';
  builds.push({ id: 'odalisca-suporte', clase: 'Gypsy', camino: ['Novice_High', 'Archer_High', 'Gypsy'],
    nombre: 'Gitana — Híbrida (látigo, Flecha Honda 1 y danzas)',
    resumen: `Lo que sigue al renacer de «Bailarina — Híbrida (látigo, Flecha Honda 1 y danzas)»: las mismas danzas a 10 (Servicio para Ti, Beso de Diosa y Ballet en Foco) y la misma Flecha Honda 1. Para el grupo no hay danza nueva: la Bailarina ya tiene las tres a 10. Lo que gana es lo suyo: mata un ${rango('gitana')} más que la Bailarina al mismo nivel y tiene un ${Math.min(...hp)}–${Math.max(...hp)} % más de HP. Los puntos de más van a DEX hasta el 58 y a AGI después.`,
    fases: FASES.gitana, ...o,
    porque: [
      `Las danzas no suben: a la Bailarina sus 49 puntos ya le alcanzan para Servicio para Ti, Beso de Diosa y Ballet en Foco a 10, y de las habilidades nuevas de la Gitana ninguna sirve en este grupo. Lo que cambia es la ficha. Al 99 (AGI ${ft.agi}, DEX ${ft.dex}, INT ${ft.int}, LUK ${ft.luk} y Lecciones de Baile 10) da ${ct.sp === cb.sp && ct.uso === cb.uso ? 'lo mismo que la Bailarina' : `casi lo mismo que la Bailarina (+${cb.sp} % y −${cb.uso} %)`} con Servicio para Ti (+${ct.sp} % de SP máximo y −${ct.uso} % de SP por habilidad) y ${ct.crit === cb.crit ? 'lo mismo' : `+${ct.crit} contra +${cb.crit}`} con Beso de Diosa (+${ct.crit} de crítico), y con Ballet en Foco, +${ct.hit} de precisión contra +${cb.hit}: su clase le da más DEX.`,
      'Volcán Flecha no va: mientras baila, el juego solo le deja usar Flecha Honda, Sutileza y Anhelo de Libertad, y en grupo baila todo el tiempo. Si la app la eligiera contra un monstruo, la Gitana se quedaría sin pegarle. Anhelo de Libertad pide un dúo en curso (con un Bardo o un Ministril), Control de Marionetas no deja usar otra habilidad mientras dura, Báculo de Hermode pide estar cerca de un Portal y Dicha Protectora es un dúo: ninguna sirve en este grupo.',
      `Los 52 puntos de más: DEX primero hasta el 58 (al 55, ${es(T(55).total)} abates/hora contra ${es(V[55].agiDex.total)} con AGI primero) y AGI desde el 59 (al 70, ${es(T(70).total)} contra ${es(V[70].comoMenestrel.total)} con DEX hasta el 72 como el Ministril, y menos Pociones Blancas: ${es(pot(T(70)), 1)} contra ${es(pot(V[70].comoMenestrel), 1)} por minuto). Al 99, LUK ${T(99).atr[5]} (la Bailarina, ${Bb(99).atr[5]}): su clase le da +2 de LUK y la de la Bailarina +8, y con 10 o más en la ficha Beso de Diosa da +${ct.crit} de crítico, como el de la Bailarina; con LUK ${V[99].luk7.atr[5]} y AGI ${V[99].luk7.atr[1]} daría +${c7.crit}, por ${es(V[99].luk7.total)} abates/hora contra ${es(T(99).total)}. INT 50 y VIT 30, como la Bailarina.`,
      `Contra la Bailarina de la misma build (mismo látigo, flechas y objetivos; sola, con Flecha Honda y golpe normal; abates por hora): ${comp('gitana')}. HP al 99: ${es(T(99).por[0].hp)} contra ${es(Bb(99).por[0].hp)}.`,
      'Habilidades: del Arquero T, Ojo de Búho 10, Mejorar Concentración 10, Disparo Doble 10 y Ojo de Buitre 9 (los 39 puntos de antes del cambio). De la Gitana: las de la Bailarina (Lecciones de Baile 10, Flecha Honda 1, Sutileza, Baile Feo 3, Servicio para Ti 10, Beso de Diosa 10, Ballet en Foco 10 y Nomeolvides 4) con Ojo de Buitre 10, Nomeolvides 10 y de relleno Lluvia de Flechas 10 y Tarot del Destino 3.',
    ],
    cuidados: [
      'Flecha Honda se queda en 1, como en la Bailarina: el bot la usa al nivel aprendido y la 1 cuesta 1 SP.',
      'En grupo baila todo el tiempo y no da golpe normal: solo sale la Flecha Honda, una por punto de SP. Sola no baila y pega también con el látigo.',
      'Hasta el ~51 sigue siendo Arquero T, con arco y Disparo Doble: los látigos (solo Bailarina y Gitana) esperan al cambio de clase, y la Flecha Honda, al job 5 (pide Lecciones de Baile 3).',
      `Sola, Kavach Icarus sigue costando unas ${es(T(85).por[0].golesHp, 0)} Pociones Blancas por minuto al 85 (${es(Bb(85).por[0].golesHp, 0)} la Bailarina); en grupo los golpes van al tanque.`,
      'Ojo de Buitre 10 llega hacia el 74 (job 51). Nomeolvides (de control: la app no la programa), Lluvia de Flechas (solo sale con arco) y Tarot del Destino (el bot del juego la trae apagada) son relleno: el bot no las usa. El plan de equipo y cartas por nivel es el de la build de la Bailarina.',
      'Calculada con el motor de combate del juego: sola, monstruo pegando y Pociones Blancas al 50 % del HP; Mejorar Concentración 10 puesto y la flecha del elemento de cada monstruo. Las danzas, con las fórmulas del juego y la ficha del motor. ' + NOTA_JOB('Arquero'),
    ],
    calculos: [...calculos('gitana', 'Gitana', 'La Bailarina', () => 'Flecha Honda 1', (L, alvo) => `${arma(L)} con ${B.nombreObjeto(CASOS.gitana.trans(L).municion(alvo))}`),
      `Nv 99 · danzas para el grupo · ficha AGI ${ft.agi}, DEX ${ft.dex}, INT ${ft.int}, LUK ${ft.luk} (la Bailarina: ${fb.agi}, ${fb.dex}, ${fb.int}, ${fb.luk}) · Servicio para Ti 10: +${ct.sp} % de SP y −${ct.uso} % de SP por habilidad (+${cb.sp} % y −${cb.uso} %) · Beso de Diosa 10: +${ct.crit} de crítico (+${cb.crit}) · Ballet en Foco 10: +${ct.hit} de precisión (+${cb.hit})`] });
}
fs.writeFileSync('salida/trascendidas.json', JSON.stringify({ grupo: 'trascendidas', builds }, null, 1) + '\n');
// ── El informe ──
const md = ['# Builds trascendidas', '', 'La parte trascendida de las builds que se usan hoy (KnightSkuner, Redingo, SarenixX), una de arquero, la del Bardo de grupo (v1.241) y la de la Bailarina de grupo (v1.245). Cada una sigue a su build base después del renacimiento:',
  'Aprendiz T (9 puntos), la 1ª clase T hasta el job 40 (39 puntos) y la 2ª trascendida (69 puntos); 52 puntos de atributo más que la base en cada nivel. Números del motor de combate del juego (salida/numeros.json).', ''];
for (const b of builds) {
  md.push(`## ${b.nombre}`, '', `\`${b.id}\` · ${b.camino.join(' › ')}`, '', b.resumen, '', '**Atributos por fase** (STR/AGI/VIT/INT/DEX/LUK)', '');
  md.push('| Niveles | STR | AGI | VIT | INT | DEX | LUK |', '|---|---|---|---|---|---|---|', ...b.fases.map(f => `| ${f[0]}–${f[1]} | ${f.slice(2).join(' | ')} |`), '');
  const nh = new Map(b.habilidades.map(h => [h[0], h[2]]));
  md.push('**Orden de las habilidades**', '', b.etapas.map(([id, nv]) => `${nh.get(id) ?? nombre(B.SKILL_COD.get(id))} ${nv}`).join(' → '), '', '**Por qué**', '', ...b.porque.map(x => `- ${x}`), '', '**Cuidados**', '', ...b.cuidados.map(x => `- ${x}`), '', '**Cálculos**', '', ...b.calculos.map(x => `- ${x}`), '');
}
fs.writeFileSync('salida/trascendidas.md', md.join('\n'));
for (const b of builds) console.log(b.id, '→', b.nombre, '|', b.habilidades.length, 'habilidades,', b.etapas.length, 'etapas');
for (const b of builds) { console.log('\n#', b.id); console.log(b.resumen); for (const x of b.porque) console.log(' -', x); }
