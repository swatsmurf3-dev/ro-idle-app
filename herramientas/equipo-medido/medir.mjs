// El mejor equipo de cada build, medido con el motor del juego (v1.350). La corre rehacer.sh: node medir.mjs <parte> <partes> <nivel> [fuentes] [ids] [ms]
// Por build: parte del equipo de su guía y prueba en cada ranura todo lo que su clase se puede poner (fuentes: 2 = plaza, Edén y lo que cae de
// monstruos comunes de mapas abiertos a su nivel al 0,02 % o más; 3 = también lo de los mini jefes y la Guarida de los Jefes, v1.364: ahí caen
// los conjuntos de Goibne y la Bendición de Odín; 4 = también de los MVP) y los conjuntos completos de golpe, con todo lo demás
// puesto y con sus efectos, contra los monstruos de los seis mapas donde más caza. La nota: el daño, lo que aguanta (HP frente al golpe que recibe,
// con la esquiva) y el SP, con el peso de su papel. Deja c_<nivel>_<parte>.json: lo mejor, y por ranura cuánto pierde cada pieza frente a esa.
import * as B from './builds/base.mjs';
import fs from 'fs';
const POCOS=20;
const J_=JSON.parse(fs.readFileSync(process.env.JUEGO??new URL('./juego.json',import.meta.url),'utf8'));
// De dónde sale un objeto para uno de ese nivel: la plaza, otra tienda, un monstruo común de un mapa ya abierto (cae), uno que abre después, un jefe…
function fuente(id,nivel){
  const w=B.WIKI.get(id); const f=w?.fontes??{}; const out=[];
  let tipo='ninguna', pct=0, abre=999, txt='';
  const lojas=(f.lojas??[]);
  if(lojas.length){tipo='tienda'; const l=lojas.find(l=>l.mapa==='prontera')??lojas[0]; txt=`${l.loja} (${l.mapa}) ${l.preco} z`; return {tipo:l.mapa==='prontera'?'plaza':'tienda',txt,precio:l.preco,abre:0,pct:100};}
  // Los mini jefes se cazan (v1.248) y sueltan las piezas de los conjuntos de Goibne y de la Bendición de Odín (v1.364): cuentan, detrás de los
  // comunes. Los MVP no: el bot no los ataca.
  for(const d of f.drops??[]){ const mo=B.MONS.get(d.mob??d.id); const mvp=d.tipoMob==='mvp', mini=d.tipoMob==='mini';
    for(const m of d.mapas??[]){ out.push({n:d.nome,p:d.chance/100,mapa:m.mapa,rot:m.rotulo,ab:m.nivelQueAbre,mvp,mini}); }
    if(!(d.mapas??[]).length) out.push({n:d.nome,p:d.chance/100,mapa:null,rot:'(sin mapa)',ab:999,mvp,mini}); }
  const ok=out.filter(x=>!x.mvp&&x.mapa).sort((a,b)=>((a.ab<=nivel)?0:1)-((b.ab<=nivel)?0:1)||(a.mini?1:0)-(b.mini?1:0)||b.p-a.p);
  if(ok.length){const x=ok[0]; return {tipo:x.ab<=nivel?(x.mini?'mini':'cae'):'cae-luego',txt:`${x.n} ${x.p}% en ${J_.mapas[x.mapa]?.n??x.rot} (${x.mapa}, abre ${x.ab})`,abre:x.ab,pct:x.p};}
  if(out.length) return {tipo:'mvp',txt:out.slice(0,3).map(x=>`${x.n} ${x.p}%`).join(', '),abre:999,pct:out[0].p};
  if((f.missoes??[]).length) return {tipo:'mision',txt:f.missoes.map(m=>m.titulo).join(', '),abre:0,pct:0};
  if((f.caixas??[]).length) return {tipo:'caja',txt:JSON.stringify(f.caixas).slice(0,120),abre:0,pct:0};
  return {tipo:'ninguna',txt:JSON.stringify(f).slice(0,100),abre:999,pct:0};
}
const [,,parte='0',partes='1',nv='95',nf='2',ids='',ms='55000']=process.argv; const NF=+nf, NIVEL=+nv;
const TODAS=JSON.parse(fs.readFileSync(new URL('./builds.json',import.meta.url),'utf8')).filter(b=>b.nivel===NIVEL);
const LISTA=ids?TODAS.filter(b=>ids.split(',').includes(b.id)):TODAS.filter((_,i)=>i%+partes===+parte);
const CLASE_ITEM={Bard:'BardDancer',Dancer:'BardDancer',Supernovice:'SuperNovice'};
const LOC={Right_Hand:'arma',Left_Hand:'escudo',Both_Hand:'arma',Head_Top:'topo',Head_Mid:'meio',Head_Low:'baixo',Armor:'armadura',Garment:'capa',Shoes:'calcado',Right_Accessory:'ac',Left_Accessory:'ac'};
const SL=['arma','escudo','topo','meio','baixo','armadura','capa','calcado','ac1','ac2'];
const RAN={ARMA:'arma',ESCUDO:'escudo',ARRIBA:'topo',MEDIO:'meio',ABAJO:'baixo',ARMADURA:'armadura',CAPA:'capa',CALZADO:'calcado',ACCESORIO:'ac',MUNICION:'municao'};
const PESOS={APOYO:[.25,1,.35],APOYO_ATAQUE:[.7,.7,.2],CUERPO:[1,.5,.08],DISTANCIA:[1,.5,.08],MAGO:[1,.35,.35],TANQUE:[.6,1,.1]};
const SEM=n=>Array.from({length:n},(_,i)=>1000+i*7919);
const locs=it=>{const l=[...new Set((it.locations??[]).map(x=>LOC[x]).filter(Boolean))]; const dos=(it.locations??[]).includes('Both_Hand')||((it.locations??[]).includes('Right_Hand')&&(it.locations??[]).includes('Left_Hand')); return dos?[...new Set([...l,'arma','escudo'])]:l;};
const nom=(id,r=0)=>B.nombreObjeto(id)+(r?' +'+r:'');
const pct=(a,b)=>{const x=(Math.exp(a-b)-1)*100; return (x>=0?'+':'')+x.toFixed(1)+'%';};
const salida=[];
for(const b of LISTA){
  const t0=Date.now(), LIM=+ms;
  const job=b.clase, clItem=CLASE_ITEM[job]??job; const genero=job==='Dancer'?'Male':'Female';
  const jobNivel=(B.CLASES.get(job)?.nivelClasseMax)??50; const jl=NIVEL>=90?jobNivel:Math.min(jobNivel,Math.round(jobNivel*.8));
  const skills={}; for(const [i,n] of Object.entries(b.niveles)){const c=B.SKILL_COD.get(+i); if(c&&c!=='NV_BASIC') skills[c]=n;}
  const ofen=b.ofensivas.map(x=>x.split(':')).map(([i,n])=>[B.SKILL_COD.get(+i),+n]).filter(x=>x[0]);
  const mw=new Map(); for(const [m,exp,rg,sp] of b.mapas){ const tot=sp.reduce((s,x)=>s+x[1],0)||1; for(const [id,n] of sp) mw.set(id,(mw.get(id)??0)+n/tot/b.mapas.length); }
  let mobs=[...mw].filter(([id])=>B.ficha(id)).sort((x,y)=>y[1]-x[1]).slice(0,7); const sw=mobs.reduce((s,x)=>s+x[1],0); mobs=mobs.map(([i,w])=>[i,w/sw]);
  const [WD,WR,WS]=PESOS[b.rol]??[1,.5,.1];
  const base0={job,nivel:NIVEL,jobNivel:jl,atr:b.atr,skills};
  const amm=b.municion.length?b.municion:[null];
  const PORMATQ=job==='Priest'&&b.atr[3]>=60&&!ofen.some(x=>x[0]==='PR_MAGNUS'); let skillDe=null; const ammoDe=new Map(); const mem=new Map(); const err={};
  const pega=(p,m,sk,seeds)=>sk?B.motor.simularSkill({snapshot:p,alvo:m,status:[],skill:sk[0],nivel:sk[1],sementes:SEM(seeds)}):B.motor.simularBasico({snapshot:p,alvo:m,status:[],sementes:SEM(6),janelaMs:15000});
  function medir(eq){
    const k=JSON.stringify(eq.map(e=>[e.id,e.refino||0,e.cartas||[]]).sort()); if(mem.has(k)) return mem.get(k); mem.set(k,null);
    const armaId=(eq.find(e=>B.ITEM.get(e.id).type==='Weapon')||{}).id; let ld=0,lr=0,st=null;
    for(const [m,w] of mobs){
      let g=0,ga=null; const ka=armaId+':'+m; const conj=eq.some(e=>e.id===armaId); const li=ammoDe.has(ka)?[ammoDe.get(ka)]:amm;
      for(const a of li){ try{ const p=B.personaje({...base0,equipo:eq,municion:a}); const r=pega(p,m,skillDe,3); if(!r.ok){err[r.recusa??r.motivo??'?']=1;continue;} if(r.dps>g||!st){g=Math.max(g,r.dps);ga=a;st=r.stats??st;} }catch(e){err[e.message]=1;} }
      if(PORMATQ){ const q=st?.matq??st?.matk; g=Array.isArray(q)?(q[0]+q[1])/2:typeof q==='object'?((q.min??0)+(q.max??0))/2:q; } if(!(g>0)) g=1; ammoDe.set(ka,ga); ld+=w*Math.log(g);
      try{ const p=B.personaje({...base0,equipo:eq,municion:ga}); const q=B.motor.simularBasico({snapshot:p,alvo:m,status:[],monstroAtaca:true,sementes:SEM(4)}); if(!q.ok){err[q.recusa??'?']=1;return null;} st=st??q.stats; const d=q.danoRecebido, f=B.ficha(m);
        const pg=d?.porGolpe?.media>0?d.porGolpe.media:null; if(pg==null){ lr+=w*Math.log(q.stats.hp/300); } else { const e=x=>Math.min(95,Math.max(0,x))/100; const rec=Math.max(1,pg*(.5*(1-e(d.chanceDeEsquiva))+.5*(1-e(d.chanceDeEsquiva-30)))); lr+=w*Math.log(q.stats.hp/rec); } st={...st,hp:q.stats.hp,sp:q.stats.sp}; }catch(e){err[e.message]=1;return null;}
    }
    const r={ld,lr,ls:Math.log(Math.max(1,st?.sp??1)),hp:st?.hp,sp:st?.sp}; r.s=WD*ld+WR*lr+WS*r.ls; mem.set(k,r); return r;
  }
  // El equipo de la guía: la primera pieza que puede usar de cada ranura, en la fase de este nivel.
  const usa=id=>{const i=B.ITEM.get(id); if(!i||(i.type!=='Weapon'&&i.type!=='Armor')) return false; if(!i.jobs.includes(clItem)&&!i.jobs.includes(job)) return false; if((i.equipLevelMin??0)>NIVEL) return false; const c=i.classes??['All']; if(!c.includes('All')&&!c.includes('Normal')) return false; return !(i.gender===genero); };
  const f=b.fases.find(x=>NIVEL>=x.desde&&NIVEL<=x.hasta)??b.fases.at(-1);
  const WTs=new Set(f.piezas.filter(p=>p[0]==='ARMA').flatMap(p=>[p[1],...p[2]]).map(i=>B.ITEM.get(i)?.weaponType).filter(Boolean)); if(!WTs.size) WTs.add('Fist');
  const esRef=it=>it.refineable!==false; const ref=(id)=>{const it=B.ITEM.get(id); if(!esRef(it)) return 0; const l=locs(it); if(it.type==='Weapon') return 7; return l.some(x=>['ac','meio','baixo'].includes(x))&&!l.includes('topo')?0:4;};
  const poner=(sel,id,sl)=>{const n={...sel}; const l=locs(B.ITEM.get(id)); if(l.includes('ac')){ n[sl??(!n.ac1?'ac1':'ac2')]=id; return n; } for(const x of l){ const v=n[x]; if(v) for(const k of SL) if(!k.startsWith('ac')&&n[k]===v) delete n[k]; } for(const x of l) n[x]=id; return n;};
  let sel={}; for(const [r,it,alt] of f.piezas){ const s=RAN[r]; if(!s||s==='municao') continue; const id=[it,...alt].find(usa); if(!id) continue; if(s!=='ac'&&sel[s]) continue; sel=poner(sel,id); }
  const guia={...sel};
  const aEq=s=>{const v=new Set(),r=[]; for(const k of SL){const id=s[k]; if(!id||(!k.startsWith('ac')&&v.has(id))) continue; v.add(id); r.push({id,refino:ref(id)});} return r;};
  // La habilidad que más pega con lo de la guía (o el golpe normal).
  { let mejor=-1,sk0=null; for(const sk of [null,...ofen]){ let s=0; for(const [m,w] of mobs.slice(0,4)){ let g=0; for(const a of amm.slice(0,3)){ try{const r=pega(B.personaje({...base0,equipo:aEq(guia),municion:a}),m,sk,3); if(r.ok&&r.dps>g) g=r.dps;}catch(e){} } s+=w*Math.log(Math.max(1,g)); } if(s>mejor+ (sk?0.05:0)){mejor=s;sk0=sk;} } skillDe=PORMATQ?null:sk0; }
  // De dónde sale para esta medida: 'cae' de un común de un mapa abierto que no es la Guarida; 'mini' de un mini jefe o de la Guarida (v1.364).
  const F=new Map(); const fu=id=>{ if(!F.has(id)){ const n=nom(id); let x=/Ed[ée]n|Éden/.test((B.WIKI.get(id)?.nome??'')+n)?{tipo:'eden',txt:'Edén',pct:100}:fuente(id,NIVEL);
    if(x.tipo==='cae'||x.tipo==='mini'){ const dr=(B.WIKI.get(id)?.fontes?.drops??[]).filter(d=>d.tipoMob!=='mvp').flatMap(d=>(d.mapas??[]).filter(m=>m.nivelQueAbre<=NIVEL).map(m=>({p:d.chance/100,dificil:d.tipoMob==='mini'||!!J_.mapas[m.mapa]?.cv,pocos:d.tipoMob==='mini'&&d.chance<100&&(m.quantidade??0)<POCOS,t:`${d.nome} ${d.chance/100}% en ${J_.mapas[m.mapa]?.n??m.rotulo} (${m.mapa}, abre ${m.nivelQueAbre})`}))).sort((a,b)=>b.p-a.p);
      // Un mini jefe del que hay un par en el mapa y suelta la pieza menos de 1 de cada 100 veces no cuenta: no caería en semanas (la Piel de
      // Ventus, 0,03 % de las dos Encarnaciones de Morocc de la Guarida IV). Los que pueblan su mapa (60 Salamandras) sí, como un común.
      const o=dr.filter(y=>!y.dificil), mi=dr.filter(y=>y.dificil&&!y.pocos);
      x=o.length&&o[0].p>=0.02?{tipo:'cae',txt:o[0].t,pct:o[0].p}:mi.length?{tipo:'mini',txt:mi[0].t,pct:mi[0].p}:o.length?{tipo:'cae',txt:o[0].t,pct:o[0].p}:{...x,tipo:'mvp'}; }
    F.set(id,x); } return F.get(id); };
  const ok=id=>{const x=fu(id); return ['plaza','tienda','eden'].includes(x.tipo)||(NF>=2&&x.tipo==='cae'&&x.pct>=0.02)||(NF>=3&&x.tipo==='mini'&&x.pct>=0.02)||(NF>=4&&x.tipo!=='ninguna'&&x.tipo!=='caja');};
  const it0=[...B.ITEM.values()].filter(i=>usa(i.id)&&ok(i.id));
  const nada=i=>i.efeitoDeScript?.estado==='sem-script';
  const por={}; for(const k of ['arma','escudo','topo','meio','baixo','armadura','capa','calcado','ac']){ let l=it0.filter(i=>locs(i).includes(k)); if(k==='arma') l=l.filter(i=>i.type==='Weapon'&&WTs.has(i.weaponType)); else l=l.filter(i=>i.type==='Armor');
    if(k==='arma'){ const v=new Map(); for(const i of l){ const kk=nada(i)?`${i.weaponType}|${i.weaponLevel}|${locs(i)}`:i.id; if(!v.has(kk)||(v.get(kk).attack+ (v.get(kk).slots??0)*4)<(i.attack+(i.slots??0)*4)) v.set(kk,i);} l=[...v.values()]; }
    else { const mx=Math.max(0,...l.filter(i=>nada(i)&&locs(i).length===1).map(i=>i.defense+ref(i.id)*.7)); const v=new Set(); l=l.filter(i=>{ if(nada(i)&&!(i.defense+ref(i.id)*.7>=mx&&i.defense>0||locs(i).length>1&&i.defense>=5)) return false; const kk=nada(i)?`${i.defense}|${locs(i)}`:JSON.stringify(i.efeitoDeScript?.efeitos??i.id)+i.defense+locs(i); if(v.has(kk)) return false; v.add(kk); return true;}); }
    por[k]=l.map(i=>i.id); }
  const g0=medir(aEq(guia)); if(!g0){ salida.push({id:b.id,error:Object.keys(err)}); console.log('== '+b.id+' ERROR '+Object.keys(err).join(' / ')); continue; }
  let mejor=g0, L=[]; const C=()=>Date.now()-t0>LIM;
  const intentar=(n,que)=>{const r=medir(aEq(n)); return r&&r.s>mejor.s+0.004?{n,r,que}:null;};
  for(let v=0;v<3&&!C();v++){ let cambio=false;
    for(const k of SL){ let g=null; for(const id of por[k.startsWith('ac')?'ac':k]){ if(sel[k]===id||C()) continue; const x=intentar(poner(sel,id,k.startsWith('ac')?k:undefined),`${nom(id,ref(id))} (${fu(id).tipo}: ${fu(id).txt.slice(0,70)})`); if(x&&(!g||x.r.s>g.r.s)) g=x; }
      if(g){ L.push(`  ${k}: ${sel[k]?nom(sel[k]):'—'} → ${g.que}: daño ${pct(g.r.ld,mejor.ld)}, aguante ${pct(g.r.lr,mejor.lr)}, SP ${pct(g.r.ls,mejor.ls)}`); sel=g.n; mejor=g.r; cambio=true; } }
    // Los conjuntos completos, de golpe.
    let g=null; for(const c of J_.conjuntos){ if(C()) break; const ps=c.p.filter(i=>B.ITEM.has(i)&&!locs(B.ITEM.get(i)).length===false); if(c.p.some(i=>B.ITEM.get(i)?.type==='Weapon'&&!WTs.has(B.ITEM.get(i).weaponType))) continue; const eqs=c.p.filter(i=>['Weapon','Armor'].includes(B.ITEM.get(i)?.type)); if(eqs.length<2||eqs.length!==c.p.length||!eqs.every(i=>usa(i)&&ok(i))) continue; if(eqs.every(i=>Object.values(sel).includes(i))) continue; let n=sel,a=1; for(const i of eqs) n=poner(n,i,locs(B.ITEM.get(i)).includes('ac')?'ac'+(a++>1?2:1):undefined); const x=intentar(n,'CONJUNTO '+eqs.map(i=>nom(i)).join(' + ')); if(x&&(!g||x.r.s>g.r.s)) g=x; }
    if(g){ L.push(`  ${g.que}: daño ${pct(g.r.ld,mejor.ld)}, aguante ${pct(g.r.lr,mejor.lr)}, SP ${pct(g.r.ls,mejor.ls)}`); sel=g.n; mejor=g.r; cambio=true; }
    if(!cambio) break; }
  // Lo que se pierde al volver a la pieza de la guía en cada ranura, desde lo mejor.
  const D=[]; for(const k of SL){ if((sel[k]??0)===(guia[k]??0)) continue; const n={...sel}; if(guia[k]){ const m=poner(n,guia[k],k.startsWith('ac')?k:undefined); const r=medir(aEq(m)); if(r) D.push([k,guia[k],sel[k]??null,+(Math.exp(mejor.ld-r.ld)*100-100).toFixed(1),+(Math.exp(mejor.lr-r.lr)*100-100).toFixed(1),+(mejor.s-r.s).toFixed(3)]); } else D.push([k,null,sel[k],null,null,null]); }
  const RK={}; for(const k of ['arma','escudo','topo','meio','baixo','armadura','capa','calcado','ac1']){ const kk=k==='ac1'?'ac':k; const suyas=f.piezas.filter(p=>RAN[p[0]]===kk).flatMap(p=>[p[1],...p[2]]).filter(usa); const l=[...new Set([...por[kk],...suyas,...(sel[k]?[sel[k]]:[]),...(kk==='ac'&&sel.ac2?[sel.ac2]:[])])]; if(!l.length) continue; const sin={...sel}; const q=sin[k]; if(!k.startsWith('ac')) { for(const z of SL) if(!z.startsWith('ac')&&sin[z]===q&&q) delete sin[z]; } else delete sin.ac1; const r0=medir(aEq(sin)); const F0=r0??mejor; const o=[]; for(const id of l){ const r=medir(aEq(poner(k==='ac1'?{...sel,ac1:undefined}:sel,id,k==='ac1'?'ac1':undefined))); if(r) o.push({id,n:nom(id),ref:ref(id),f:fu(id).tipo,t:fu(id).txt,d:+((Math.exp(r.ld-mejor.ld)-1)*100).toFixed(1),a:+((Math.exp(r.lr-mejor.lr)-1)*100).toFixed(1),s:+(r.s-mejor.s).toFixed(4),guia:suyas.indexOf(id)}); } o.sort((x,y)=>y.s-x.s); RK[k]={sin:+(F0.s-mejor.s).toFixed(4),l:o.filter((x,i)=>i<8||x.guia>=0||['plaza','eden'].includes(x.f)&&i<30)}; }
  const puestos=new Set(Object.values(sel)); const CJ=J_.conjuntos.map((c,i)=>[i,c.p]).filter(([i,p])=>p.length>1&&p.every(x=>puestos.has(x))).map(([i,p])=>({i,p}));
  salida.push({id:b.id,nivel:NIVEL,fuentes:NF,rol:b.rol,skill:skillDe,guia,mejor:sel,conjuntos:CJ,dano:+((Math.exp(mejor.ld-g0.ld)-1)*100).toFixed(1),aguante:+((Math.exp(mejor.lr-g0.lr)-1)*100).toFixed(1),hp:[g0.hp,mejor.hp],sp:[g0.sp,mejor.sp],ranuras:D,clasificacion:RK,pormatq:PORMATQ,mobs:mobs.map(([i,w])=>[B.MONS.get(i)?.nome,+w.toFixed(2)]),cortado:C(),ms:Date.now()-t0,err:Object.keys(err).slice(0,3)});
  console.log(`== ${b.id} (${job} ${NIVEL}, ${b.rol}) con ${skillDe?skillDe.join(' '):'golpe normal'} · fuentes ${NF} · ${mem.size} equipos ${Date.now()-t0} ms${C()?' CORTADO':''}\n  guía: ${SL.map(k=>guia[k]?k+'='+nom(guia[k]):'').filter(Boolean).join(' · ')}\n${L.join('\n')}\n  FINAL daño ${pct(mejor.ld,g0.ld)} aguante ${pct(mejor.lr,g0.lr)} hp ${g0.hp}→${mejor.hp} sp ${g0.sp}→${mejor.sp} · ${SL.map(k=>sel[k]?k+'='+nom(sel[k]):'').filter(Boolean).join(' · ')}${Object.keys(err).length?'\n  avisos: '+Object.keys(err).slice(0,3).join(' / '):''}`);
}
// c_: con lo de monstruos comunes; j_: también con lo de los mini jefes.
fs.writeFileSync(new URL(`./${NF>=3?'j':'c'}_${NIVEL}_${ids?'x'+ids.split(',')[0]:parte}.json`,import.meta.url),JSON.stringify(salida));
