import test from 'node:test';
import assert from 'node:assert/strict';
import {premiumMotion,recoveryStages,readerActivation,TOY_RSA,physicalLayout,editorialBeat,v6Traffic,v6TrafficSegments,v6Recovery,v6NearField,v7Diagram,V7_RSA_X,V7_REQUEST,V7_RESPONSE,V7_RACK_POINTS,V7_RACK_ROUTE,V7_TERMINAL_PORTS,v7PacketState,V8_DARK_GRADE,v10ApprovalBoundary,V10_PRIVATE_KEY_EXTRA_FRAMES,reveal,ease} from './src/episodes/ep0072/premiumMotion.ts';
const cues=[12,94,210,345,480,620,740,850],duration=929;
const at=(f,c=cues,d=duration)=>premiumMotion(f,c,d);
test('semantic reveals never anticipate the verified provider cue',()=>{
 const keys=['c','tap','threat','keys','verdict','ask','boundary','handoff'];
 for(let i=0;i<8;i++){
  assert.equal(at(cues[i]-1)[keys[i]],0);
  assert.equal(at(cues[i])[keys[i]],0);
  assert.equal(at(cues[i]+40)[keys[i]],1);
 }
 assert.equal(at(cues[1]-1).pos,0);
 assert.equal(at(cues[1]-1).flow,0);
});
test('checkout objects stagger and crossfade into RSA, approval and handoff',()=>{
 assert.equal(at(150).checkout,1);assert.equal(at(150).rsa,0);
 assert.ok(at(220).checkout>0&&at(220).rsa>0);
 assert.equal(at(400).rsa,1);assert.equal(at(400).result,0);
 assert.equal(at(490).rsa,1);assert.equal(at(490).result,0);
 assert.ok(at(550).rsa>0&&at(550).result>0);
 assert.equal(at(600).result,1);assert.equal(at(600).rsa,0);
 assert.equal(at(849).handoffAlpha,0);
 assert.ok(at(860).handoffAlpha>0&&at(860).result>0);
 assert.equal(at(928).handoffAlpha,1);
});
test('all frames are finite, bounded and camera is continuous',()=>{
 for(let f=0;f<duration;f++){
  const a=at(f);
  for(const [k,v] of Object.entries(a)){
   assert.ok(Number.isFinite(v),k);
   if(!['stage','cameraX','cameraY','cameraScale'].includes(k))assert.ok(v>=0&&v<=1,k);
  }
  if(f>0){assert.ok(Math.abs(a.cameraX-at(f-1).cameraX)<6);assert.ok(Math.abs(a.cameraScale-at(f-1).cameraScale)<.01);}
 }
});
test('final reveal works with only two frames remaining and invalid cues reject',()=>{
 const c=[0,1,2,3,26,111,112,927];
 assert.equal(at(927,c).handoff,0);assert.equal(at(928,c).handoff,1);
 assert.throws(()=>at(0,[0,0,2,3,4,5,6,7]));
 assert.throws(()=>at(929));
});

test('RSA toy arithmetic is accurate and stages reveal in order',()=>{
 const {p,q,n,e,phi,d}=TOY_RSA;
 assert.equal(p*q,n);
 assert.equal((p-1)*(q-1),phi);
 assert.equal((e*d)%phi,1);
 assert.deepEqual(recoveryStages(0),{split:0,derive:0,output:0});
 assert.equal(recoveryStages(.37).derive,0);
 assert.equal(recoveryStages(.77).output,0);
 for(let i=0;i<=100;i++){
  const a=recoveryStages(i/100);
  assert.ok(a.split>=a.derive&&a.derive>=a.output);
 }
 const done=recoveryStages(1);
 assert.ok(done.split===1&&done.derive===1&&done.output>.999999);
});
test('contactless reader lights only after card approach and terminal reveal',()=>{
 assert.equal(readerActivation(.45,1),0);
 assert.equal(readerActivation(1,0),0);
 assert.ok(readerActivation(.7,1)>0&&readerActivation(.7,1)<1);
 assert.equal(readerActivation(1,1),1);
 for(let f=0;f<duration;f++){
  const s=at(f);
  assert.ok(readerActivation(s.tap,s.pos)>=0&&readerActivation(s.tap,s.pos)<=1);
  if(f<cues[1])assert.equal(readerActivation(s.tap,s.pos),0);
 }
});

test('3D layout preserves the eight cue gates and continuous bounded transforms',()=>{
 for(let f=0;f<duration;f++){
  const l=physicalLayout(f,at(f));
  for(const name of ['cup','card','terminal','rsa','rack']){
   const p=l[name];
   assert.ok(p.position.every(Number.isFinite)&&p.rotation.every(Number.isFinite));
   assert.ok(p.scale>0&&p.alpha>=0&&p.alpha<=1);
  }
  if(f<cues[1]){assert.equal(l.card.alpha,0);assert.equal(l.terminal.alpha,0);assert.equal(l.reader,0);}
  if(f<cues[2])assert.equal(l.rsa.alpha,0);
  if(f<cues[7])assert.equal(l.rack.alpha,0);
  assert.ok(l.camera.zoom>=110&&l.camera.zoom<=120);
 }
 assert.equal(physicalLayout(150,at(150)).reader,1);
 assert.equal(physicalLayout(400,at(400)).rsa.alpha,1);
 assert.equal(physicalLayout(600,at(600)).terminal.alpha,1);
 assert.equal(physicalLayout(928,at(928)).rack.alpha,1);
});

test('scope narration cue holds TRUST continuously without an additional visual beat',()=>{
 const before=editorialBeat(cues[6]-1,cues,duration,at(cues[6]-1));
 const on=editorialBeat(cues[6],cues,duration,at(cues[6]));
 assert.deepEqual(before,{stage:5,alpha:1});assert.deepEqual(on,before);
 assert.equal(editorialBeat(cues[7]-20,cues,duration,at(cues[7]-20)).stage,5);
 assert.equal(editorialBeat(cues[7],cues,duration,at(cues[7])).stage,7);
});
test('checkout card is clear of terminal chassis at full approach and final rack has separate lanes',()=>{
 const l=physicalLayout(170,at(170));
 const cardRight=l.card.position[0]+1.82*l.card.scale;
 const terminalLeft=l.terminal.position[0]-1.46*l.terminal.scale;
 assert.ok(terminalLeft-cardRight>.28,'card intrudes into the terminal base');
 const end=physicalLayout(928,at(928));
 assert.ok(end.rack.position[0]-2.98*end.rack.scale-(end.terminal.position[0]+1.52*end.terminal.scale)>2.0);
 for(let f=0;f<duration;f++){
  const p=physicalLayout(f,at(f));
  for(const name of ['cup','card','terminal','rsa','rack']){
   assert.ok(p[name].scale>=.005&&p[name].scale<=1.5);
  }
 }
});

test('V6 transport progresses in causal order and does not start before follow cue',()=>{
 const keys=['request','ingress','compute','egress','response'];
 let last=v6Traffic(0,cues,duration);
 for(let f=0;f<duration;f++){
  const t=v6Traffic(f,cues,duration);
  for(let i=0;i<keys.length;i++){
   const k=keys[i];assert.ok(t[k]>=last[k]&&t[k]>=0&&t[k]<=1);
   if(i>0&&t[k]>0)assert.equal(t[keys[i-1]],1);
   if(f<=cues[7])assert.equal(t[k],0);
  }
  last=t;
 }
 for(const k of keys)assert.equal(last[k],1);
});
test('V6 RSA visual stages follow recovery cue and finish before approval',()=>{
 for(let f=0;f<duration;f++){
  const r=v6Recovery(f,cues);
  if(f<=cues[3])assert.deepEqual(r,{input:0,split:0,derive:0,output:0});
  assert.ok(r.input>=r.split&&r.split>=r.derive&&r.derive>=r.output);
 }
 assert.deepEqual(v6Recovery(cues[4]-1,cues),{input:1,split:1,derive:1,output:1});
});
test('V6 near-field exchange is gated by card proximity and checkout window',()=>{
 for(let f=0;f<duration;f++){
  const s=at(f),n=v6NearField(f,cues,physicalLayout(f,s).reader);
  assert.ok(n.alpha>=0&&n.alpha<=1&&n.phase>=0&&n.phase<=1);
  if(f<=cues[1]||f>=cues[2])assert.equal(n.alpha,0);
 }
 assert.ok(v6NearField(170,cues,1).alpha>.5);
});

test('single packet has exactly ordered internal path segments and a visible return interval',()=>{
 let activeReturn=0;
 for(let f=0;f<duration;f++){
  const p=v6TrafficSegments(v6Traffic(f,cues,duration));
  for(let i=1;i<p.length;i++)if(p[i]>0)assert.equal(p[i-1],1);
  assert.ok(p.filter(n=>n>0&&n<1).length<=1);
  if(p[8]>0&&p[8]<1)activeReturn++;
 }
 assert.ok(activeReturn>=12);
});

test('V7 readable four-stage RSA diagram stays within safe horizontal spacing and cue bounds',()=>{
 assert.equal(V7_RSA_X.length,4);
 assert.ok(V7_RSA_X[0]-137>=100&&V7_RSA_X[3]+137<=1820);
 assert.ok(V7_RSA_X.slice(1).every((x,i)=>x-V7_RSA_X[i]>=400));
 for(let f=0;f<duration;f++){
  const d=v7Diagram(f,cues);
  if(f<cues[3])assert.deepEqual(d,{active:0,known:1,split:0,derive:0,recovered:0});
  assert.ok(d.split>=d.derive&&d.derive>=d.recovered);
 }
 assert.equal(v7Diagram(cues[4]-1,cues).recovered,1);
});
test('V7 transport uses saturated distinct lane colors, continuous path endpoints and bounded packet state',()=>{
 assert.equal(V7_REQUEST,'#27CFF5');assert.equal(V7_RESPONSE,'#46DBA2');
 assert.equal(V7_RACK_ROUTE[0],V7_RACK_POINTS.intake);
 assert.equal(V7_RACK_ROUTE[7],V7_RACK_POINTS.outlet);
 assert.equal(V7_RACK_ROUTE.length,8);
 assert.ok(V7_RACK_ROUTE.every(p=>p.length===3&&p.every(Number.isFinite)));
 assert.ok(V7_TERMINAL_PORTS.request[1]>V7_TERMINAL_PORTS.response[1]);
 for(let f=0;f<duration;f++){
  const segments=v6TrafficSegments(v6Traffic(f,cues,duration));
  const packet=segments.map(v7PacketState);
  assert.ok(packet.filter(p=>p.active).length<=1);
  assert.ok(packet.every(p=>p.head>=0&&p.head<=1&&p.rail>=.64&&p.rail<=.90));
 }
});

test('V8 local cinematic grade is near black with controlled tonal depth and high accent contrast',()=>{
 const rgb=h=>[1,3,5].map(i=>parseInt(h.slice(i,i+2),16));
 const lum=h=>rgb(h).map(v=>{const s=v/255;return s<=.04045?s/12.92:((s+.055)/1.055)**2.4;}).reduce((n,v,i)=>n+v*[.2126,.7152,.0722][i],0);
 const {base,mid,focus}=V8_DARK_GRADE;
 assert.ok(rgb(base).every(v=>v>=3&&v<=12));
 assert.ok(lum(base)<lum(mid)&&lum(mid)<lum(focus));
 assert.ok(lum(focus)<lum('#12283A'));
 for(const accent of ['#E4EBF2','#FFB06A',V7_REQUEST,V7_RESPONSE,'#81D6E8','#85D4A7']){
  assert.ok((lum(accent)+.05)/(lum(focus)+.05)>7,accent);
 }
});

test('V10 extends the completed green RSA diagram by exactly 60 frames, not the recovery animation or terminal approval',()=>{
 const fixtures=[cues,[12,94,210,345,480,565,740,850],[12,94,210,430,480,590,740,850]];
 for(const c of fixtures){
  const before=[...c],boundary=v10ApprovalBoundary(c);
  assert.equal(V10_PRIVATE_KEY_EXTRA_FRAMES,60);
  assert.equal(boundary,c[4]+60);
  const oldEditorial=(f,s)=>{
   const stage=s.stage===6?5:s.stage;
   if(stage<0)return {stage,alpha:0};
   const start=c[stage],end=stage===5?c[7]:c[stage+1]??duration;
   return {stage,alpha:reveal(f,start,end,12)*(stage===7?1:ease((end-f)/Math.max(1,Math.min(10,end-start-1))))};
  };
  let rsa8=0,rsa10=0,approval8=0,approval10=0,recoveryTitle8=0,recoveryTitle10=0;
  for(let f=0;f<duration;f++){
   const s=at(f,c),l=physicalLayout(f,s),old=oldEditorial(f,s),now=editorialBeat(f,c,duration,s);
   const completed=v7Diagram(f,c).recovered===1;
   const oldRsa=s.threat*(1-s.verdict);
   if(completed&&oldRsa===1)rsa8++;
   if(completed&&l.rsa.alpha===1)rsa10++;
   if(old.stage===4&&old.alpha===1)approval8++;
   if(now.stage===4&&now.alpha===1)approval10++;
   if(old.stage===3&&old.alpha===1)recoveryTitle8++;
   if(now.stage===3&&now.alpha===1)recoveryTitle10++;
   if(f<c[4]-10||f>=c[5])assert.deepEqual(now,old);
   if(f<=c[4]||f>=boundary+24)assert.equal(s.visualVerdict,s.verdict);
   if(f>=c[4]&&f<=boundary){
    assert.equal(completed,true);
    assert.equal(l.rsa.alpha,1);
    assert.equal(l.terminal.alpha,0);
    assert.equal(s.visualVerdict,0);
   }
   if(f>=c[4]&&f<=boundary-10)assert.deepEqual(now,{stage:3,alpha:1});
   if(f>=boundary&&f<=boundary+24)assert.equal(s.visualVerdict,reveal(f-60,c[4],c[5],24));
   if(f>=c[5])assert.equal(l.terminal.alpha,1);
  }
  assert.equal(rsa10-rsa8,60);
  assert.equal(approval8-approval10,60);
  assert.equal(recoveryTitle10-recoveryTitle8,60);
  assert.equal(editorialBeat(boundary,c,duration,at(boundary,c)).stage,4);
  assert.equal(at(boundary+24,c).visualVerdict,1);
  assert.equal(at(c[4],c).stage,4);
  assert.equal(at(c[5],c).stage,5);
  assert.deepEqual(c,before);
 }
});
test('V10 preserves the original 24-frame smooth terminal crossfade, camera continuity and completed recovery progression',()=>{
 const b=v10ApprovalBoundary(cues);
 for(let f=b;f<=b+24;f++){
  const s=at(f),prev=at(f-1),layout=physicalLayout(f,s),oldLayout=physicalLayout(f-1,prev);
  assert.ok(s.visualVerdict>=prev.visualVerdict);
  assert.ok(Math.abs(layout.terminal.position[0]-oldLayout.terminal.position[0])<.3);
  assert.ok(Math.abs(layout.camera.zoom-oldLayout.camera.zoom)<.1);
  assert.equal(v7Diagram(f,cues).recovered,1);
  assert.ok(Math.abs(layout.rsa.alpha+layout.terminal.alpha-1)<1e-10);
 }
});
test('V10 refuses insufficient real approval windows before altering any provider timing',()=>{
 assert.throws(()=>v10ApprovalBoundary([12,94,210,345,480,564,740,850]),/EP0072_V10_EDITORIAL_WINDOW_TOO_SHORT/);
 assert.throws(()=>v10ApprovalBoundary([12,94,210,458,480,620,740,850]),/EP0072_V10_EDITORIAL_WINDOW_TOO_SHORT/);
 assert.equal(v10ApprovalBoundary([12,94,210,345,480,565,740,850]),540);
});
