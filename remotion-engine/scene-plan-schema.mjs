// Strict data-only contract. Model source is never imported, evaluated or bundled.
const ids=Object.freeze(["enterprise-server@4","network-gateway@4","traffic-router@4","database@1","memory-cache@1","message-broker@1","object-storage@1","dns-resolver@1","network-firewall@1","rate-limiter@1","circuit-breaker@1","scheduler@1","identity-provider@1","credential-vault@1","payment-terminal@1","payment-card@1","bank-issuer@1","transaction-ledger@1","risk-engine@1","monitoring-dashboard@1","container-orchestrator@1"]);
export const PLAN_PREFIX="import React from 'react';\nimport {Shot04PlanVisual} from '../../../shot04-plan-visual';\nimport type {shot04State} from './shot04Timing';\nconst PLAN = ";
export const PLAN_SUFFIX=";\nexport function Shot04CreativeVisual({frame,s}:{frame:number;s:ReturnType<typeof shot04State>}){return <Shot04PlanVisual plan={PLAN} frame={frame} s={s}/>;}\n";
export function validatePlan(p){
 const fail=()=>{throw Error("SCENE_PLAN_INVALID")};
 const keys=(o,k)=>{if(!o||typeof o!=="object"||Array.isArray(o)||Object.keys(o).sort().join(",")!==k.split(",").sort().join(","))fail()};
 const int=(v,a,b)=>{if(!Number.isInteger(v)||v<a||v>b)fail()};
 const num=(v,a,b)=>{if(typeof v!=="number"||!Number.isFinite(v)||v<a||v>b)fail()};
 const color=v=>{if(typeof v!=="string"||!/^#[0-9a-fA-F]{6}$/.test(v))fail()};
 const label=v=>{if(typeof v!=="string"||v.length<1||v.length>100||/[\u0000-\u001f\u007f]/.test(v)||!v.trim())fail()};
 const range=o=>{int(o.start,0,6);int(o.end,o.start,6)};
 const array=(v,min,max)=>{if(!Array.isArray(v)||v.length<min||v.length>max)fail()};
 if(p?.version===7||p?.version===8){
  const width=p.version===8&&Object.prototype.hasOwnProperty.call(p,"resultWidth");
  keys(p,"version,background,accent,layout,heading,flowStyle,modules"+(width?",resultWidth":""));
  if(width)int(p.resultWidth,340,400);
  const expected=p.version===8?syntheticSimpleProofPlan():syntheticReferenceArchitecturePlan();
  for(const key of ["background","accent","layout","heading","flowStyle"])if(p[key]!==expected[key])fail();
  array(p.modules,3,3);
  for(let i=0;i<3;i++){keys(p.modules[i],"title,detail");if(p.modules[i].title!==expected.modules[i].title||p.modules[i].detail!==expected.modules[i].detail)fail();}
  return p;
 }
 if(p?.version===2||p?.version===3||p?.version===4||p?.version===5||p?.version===6){
  keys(p,"version,background,accent,layout,heading,flowStyle,modules");
  color(p.background);color(p.accent);
  if(!["hero","balanced"].includes(p.layout)||!["packets","pulse"].includes(p.flowStyle))fail();
  const short=(v,n)=>{label(v);if(v.length>n)fail()};
  short(p.heading,48);array(p.modules,3,3);
  for(const m of p.modules){keys(m,"title,detail");short(m.title,21);short(m.detail,27);}
  return p;
 }
 keys(p,"version,background,accent,assets,links,labels");if(p.version!==1)fail();color(p.background);color(p.accent);
 array(p.assets,1,12);array(p.links,0,18);array(p.labels,1,24);
 for(const a of p.assets){keys(a,"id,x,y,scale,rotation,start,end,state");if(!ids.includes(a.id)||!["quiet","active","success","waiting","failure"].includes(a.state))fail();int(a.x,120,1800);int(a.y,160,770);num(a.scale,0.3,2.4);array(a.rotation,3,3);for(const n of a.rotation)num(n,-3.15,3.15);range(a)}
 for(const l of p.links){keys(l,"from,to,color,start,end,label");int(l.from,0,p.assets.length-1);int(l.to,0,p.assets.length-1);if(l.from===l.to||(p.assets[l.from].x===p.assets[l.to].x&&p.assets[l.from].y===p.assets[l.to].y))fail();color(l.color);label(l.label);range(l)}
 for(const l of p.labels){keys(l,"text,x,y,width,size,color,start,end");label(l.text);int(l.x,20,1800);int(l.y,20,950);int(l.width,80,1880);if(l.x+l.width>1900)fail();int(l.size,18,76);color(l.color);range(l)}
 return p;
}
export function parsePlanSource(source){if(typeof source!=='string'||source.length>56000||!source.startsWith(PLAN_PREFIX)||!source.endsWith(PLAN_SUFFIX))throw Error('SCENE_PLAN_ENVELOPE');return validatePlan(JSON.parse(source.slice(PLAN_PREFIX.length,-PLAN_SUFFIX.length)));}
export const syntheticPlan=()=>({"version":1,"background":"#0A1722","accent":"#86EAF2","assets":[{"id":"payment-card@1","x":380,"y":440,"scale":1.6,"rotation":[0.25,-0.34,0.06],"start":0,"end":6,"state":"quiet"},{"id":"payment-terminal@1","x":1540,"y":440,"scale":1.4,"rotation":[0.28,-0.29,-0.04],"start":0,"end":6,"state":"active"}],"links":[{"from":0,"to":1,"color":"#86EAF2","start":1,"end":6,"label":"Challenge / proof"}],"labels":[{"text":"Signing without sharing the secret","x":160,"y":80,"width":1600,"size":60,"color":"#F2F6FA","start":0,"end":6}]});

export const syntheticArchitecturePlan=()=>({"version":2,"background":"#0A1722","accent":"#68E5FF","layout":"hero","heading":"HOW A CARD PROVES ITS IDENTITY","flowStyle":"packets","modules":[{"title":"Signed Proof","detail":"RSA signature"},{"title":"Verification","detail":"Public key"},{"title":"Trust Decision","detail":"Signature validity"}]});

export const syntheticPremiumArchitecturePlan=()=>({...syntheticArchitecturePlan(),version:3});

export const syntheticHighFidelityArchitecturePlan=()=>({...syntheticArchitecturePlan(),version:4,modules:[{title:'Signed Proof',detail:'RSA signature'},{title:'Verification',detail:'Check signature'},{title:'Trust Decision',detail:'Fresh proof only'}]});

export const syntheticCinematicArchitecturePlan=()=>({...syntheticHighFidelityArchitecturePlan(),version:5,background:'#142B4D',accent:'#00DFFF'});

export const syntheticLuxuryArchitecturePlan=()=>({...syntheticCinematicArchitecturePlan(),version:6,background:'#0B1423',accent:'#76CBDD'});

// Fixed Director reference; only its trusted native renderer owns the geometry.
export const syntheticReferenceArchitecturePlan=()=>({...syntheticHighFidelityArchitecturePlan(),version:7,background:'#00102A',accent:'#70F2F6',flowStyle:'pulse'});

export const syntheticSimpleProofPlan=()=>({"version":8,"background":"#00132F","accent":"#4FEFF2","layout":"balanced","heading":"ONE CHECKER, MANY CARDS","flowStyle":"packets","modules":[{"title":"Card sends proof","detail":"Secret stays in chip"},{"title":"System checks","detail":"Check the signature"},{"title":"Card verified","detail":"Fresh proof only"}]});
