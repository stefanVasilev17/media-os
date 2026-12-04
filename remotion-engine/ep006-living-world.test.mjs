import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {OrthographicCamera,Vector3} from 'three';
import {checkProjectedBounds,checkLabelClearance,resolvePortRoute,sampleRoute} from './src/components/architectural-thinking/ATPremiumBehaviorV1.mjs';
import {ZONES,NODES,CONTROL_BOUNDARY,SHOT01_BODIES,WORLD_PORTS,ROUTES,PURCHASE_INTENT,SHOT01_ANCHORS,validateShot01Clock,shot01State,shot01CameraPose,shot01FieldTransits,shot01AgentCloseup,shot01View,shot01HandoffFrame,shot01SignalSamples,shot01DecisionModel,shot01ExtractionCurve,shot01BezierPoint} from './src/components/architectural-thinking/EP006LivingWorldModel.mjs';

const cue={open:3,intent:15,destination:22,departure:29,budget:35,fees:44,booking:52,confirm:61,close:78,higherQuestion:100,higherPrice:115,limitQuestion:128,followMoney:150};
const duration=180;
const state=f=>shot01State(f,cue,duration);

test('all anchors occur literally and in order in the exact locked shot narration',()=>{
 const data=JSON.parse(readFileSync(new URL('../docs/episodes/ep006/EP006_Director_Locked_Episode_Package_v1.json',import.meta.url),'utf8'));
 const narration=data.shots[0].narration;
 let previous=-1;
 for(const anchor of Object.values(SHOT01_ANCHORS)){const index=narration.indexOf(anchor);assert.ok(index>previous,anchor);previous=index;}
});
test('clock rejects missing, extra, unordered, fractional and out-of-range cues',()=>{
 assert.equal(validateShot01Clock(cue,duration),true);
 const {close,...missing}=cue;
 for(const bad of [missing,{...cue,unknown:20},{...cue,close:61},{...cue,budget:35.5},{...cue,followMoney:duration}])assert.throws(()=>validateShot01Clock(bad,duration));
 assert.throws(()=>shot01State(duration,cue,duration));
});
test('six stable zones, three initial nodes and unique physical ports',()=>{
 assert.equal(ZONES.length,6);assert.equal(new Set(ZONES.map(z=>z.id)).size,6);
 assert.equal(NODES.length,3);assert.equal(new Set(WORLD_PORTS.map(p=>p.id)).size,WORLD_PORTS.length);
 for(const route of Object.values(ROUTES)){const pts=resolvePortRoute(WORLD_PORTS,route);assert.deepEqual(pts[0],WORLD_PORTS.find(p=>p.id===route.from).position);assert.deepEqual(pts.at(-1),WORLD_PORTS.find(p=>p.id===route.to).position);}
});
test('opening contains only the human anchor, no invented financial result',()=>{
 const s=state(0);assert.equal(s.phoneState,'EDITING');assert.equal(s.intentVisible,false);assert.equal(s.agentVisible,false);assert.equal(s.paymentExecuted,false);
});
test('intent extraction before confirmation never submits to the agent',()=>{
 const s=state(cue.intent+1);assert.equal(s.intentVisible,true);assert.equal(s.extractionVisible,true);assert.ok(s.extractionTransit);assert.equal(s.submissionVisible,false);assert.equal(s.submissionTransit,null);assert.equal(s.agentVisible,false);
 assert.deepEqual(state(cue.confirm).extractionTransit.position,resolvePortRoute(WORLD_PORTS,ROUTES.extraction).at(-1));
});
test('budget appears at the spoken budget anchor, no higher offer yet',()=>{
 assert.equal(state(cue.budget-1).budgetVisible,false);assert.equal(state(cue.budget).budgetVisible,true);assert.equal(state(cue.budget).higherOfferVisible,false);
});
test('submission uses the same physical endpoints and processing waits for arrival',()=>{
 const route=resolvePortRoute(WORLD_PORTS,ROUTES.submission);
 assert.deepEqual(state(cue.confirm).submissionTransit.position,route[0]);
 assert.equal(state(cue.confirm).agentProcessing,false);
 assert.deepEqual(state(cue.close).submissionTransit.position,route.at(-1));
 assert.equal(state(cue.close).agentProcessing,true);
 assert.equal(state(cue.close+1).submissionTransit,null);
 assert.equal(state(cue.close).phoneState,'CLOSED');
});
test('hypothetical offer does not modify the authorized budget or cause real payment',()=>{
 assert.equal(state(cue.higherPrice-1).hypotheticalOffer,null);
 const s=state(cue.higherPrice);assert.equal(s.hypotheticalOffer.totalMinorUnits,60000);assert.equal(s.hypotheticalOffer.hypothetical,true);
 assert.equal(s.intent.maxMinorUnits,50000);assert.equal(s.intent.feesIncluded,true);assert.ok(Object.isFrozen(PURCHASE_INTENT));
 for(let f=0;f<duration;f++){const a=state(f);assert.equal(a.paymentExecuted,false);assert.equal(a.ticketIssued,false);assert.equal(a.mandateCreated,false);}
});
test('final state retains human context and live agent for SHOT02',()=>{
 const s=state(duration-1);assert.equal(s.focus,'AGENT_HANDOFF');assert.equal(s.phoneState,'CLOSED');assert.equal(s.intentVisible,true);assert.equal(s.agentProcessing,true);
});

test('potential path stays hypothetical and the comparison clears at handoff',()=>{
 assert.equal(state(cue.higherQuestion).boundaryVisible,true);
 assert.equal(state(cue.followMoney).higherOfferVisible,false);
 assert.equal(state(cue.followMoney).hypotheticalOffer,null);
 assert.equal(state(duration-1).paymentExecuted,false);
});
test('camera pose is deterministic, finite and remains in the initial world',()=>{
 for(let f=0;f<duration;f++){const a=shot01CameraPose(f,cue,duration);assert.ok(a.position.every(Number.isFinite));assert.ok(a.target.every(Number.isFinite));assert.ok(a.zoom>=119&&a.zoom<=178);assert.deepEqual(a,shot01CameraPose(f,cue,duration));}
});

test('V3 reference-scale views stay inside safe lanes across all 1169 fixture frames',()=>{
 const clock={open:14,intent:175,destination:230,departure:250,budget:310,fees:370,booking:410,confirm:499,close:566,higherQuestion:822,higherPrice:918,limitQuestion:965,followMoney:1082};
 const W=1920,H=1080;
 const overlap=(a,b)=>a.left<b.right&&a.right>b.left&&a.top<b.bottom&&a.bottom>b.top;
 for(let f=0;f<1169;f++){
  const v=shot01View(f,clock,1169),pose=v.camera;
  const camera=new OrthographicCamera(-W/2,W/2,H/2,-H/2,.1,100);
  camera.position.set(...pose.position);camera.zoom=pose.zoom;camera.lookAt(...pose.target);camera.updateProjectionMatrix();camera.updateMatrixWorld();
  const box=(id,p,size)=>{const points=[];for(const x of [-1,1])for(const y of [-1,1])for(const z of [-1,1]){
    const q=new Vector3(p[0]+x*size[0]/2,p[1]+y*size[1]/2,p[2]+z*size[2]/2).project(camera);points.push([(q.x+1)*W/2,(1-q.y)*H/2]);}
    return {id,left:Math.min(...points.map(p=>p[0])),right:Math.max(...points.map(p=>p[0])),top:Math.min(...points.map(p=>p[1])),bottom:Math.max(...points.map(p=>p[1]))};};
  const nodes=[...NODES,CONTROL_BOUNDARY];
  const bodies=v.bodyIds.map(id=>box(id,nodes.find(n=>n.id===id).position,SHOT01_BODIES[id]));
  const labels=v.phase==='REQUEST'?[]:bodies.map(b=>{const w={phone:260,intent:300,agent:240,boundary:260}[b.id],x=(b.left+b.right)/2;return {id:b.id+'-label',ownerId:b.id,left:x-w/2,right:x+w/2,top:b.bottom+8,bottom:b.bottom+48}});
  const overlays=[v.panel,v.heading,v.caption].filter(Boolean);
  assert.ok(checkProjectedBounds([...bodies,...labels,...overlays],W,H,24).fits,'bounds frame '+f);
  assert.ok(checkLabelClearance([...labels,...overlays],bodies).clear,'clearance frame '+f);
  bodies.forEach((b,i)=>bodies.slice(i+1).forEach(a=>assert.ok(!overlap(a,b),'body overlap frame '+f)));
  if(v.phase==='REQUEST'){assert.ok(bodies[0].bottom-bodies[0].top>=800);assert.ok(v.panel.right-v.panel.left>=730);}
  if(v.phase==='PROCESS'){const agent=bodies.find(b=>b.id==='agent');assert.ok(agent.right-agent.left>=750);}
  if(v.phase==='RISK'){assert.ok(v.panel.right-v.panel.left>=680);}
 }
});
test('each extracted field travels on the exact shared route at its actual spoken cue, never after confirmation',()=>{const fields=shot01FieldTransits(cue);assert.equal(fields.length,6);assert.deepEqual(fields.map(t=>t.startFrame),[cue.intent,cue.destination,cue.departure,cue.budget,cue.fees,cue.booking]);for(const token of fields){assert.ok(token.endFrame<=cue.confirm);assert.ok(token.endFrame>token.startFrame);}});

test('agent close-up is a bounded matched view after phone lock, not a separate topology',()=>{const c={open:14,intent:175,destination:230,departure:250,budget:310,fees:370,booking:410,confirm:499,close:566,higherQuestion:822,higherPrice:918,limitQuestion:965,followMoney:1082};assert.equal(shot01AgentCloseup(c.close+23,c),false);assert.equal(shot01AgentCloseup(c.close+24,c),true);assert.ok(shot01CameraPose(c.close+24,c,1169).zoom>=162);assert.equal(shot01AgentCloseup(c.higherQuestion,c),false);assert.equal(shot01State(c.close+24,c,1169).agentProcessing,true);assert.equal(shot01State(c.close+24,c,1169).intent.maxMinorUnits,50000);assert.equal(shot01AgentCloseup(1168,c),false);});

test('matched views follow the exact semantic cues and return to the same living world',()=>{const c={open:14,intent:175,destination:230,departure:250,budget:310,fees:370,booking:410,confirm:499,close:566,higherQuestion:822,higherPrice:918,limitQuestion:965,followMoney:1082};assert.equal(shot01View(0,c,1169).phase,'REQUEST');assert.equal(shot01View(c.confirm,c,1169).phase,'TRANSFER');assert.equal(shot01View(c.close+24,c,1169).phase,'PROCESS');assert.equal(shot01View(c.higherQuestion,c,1169).phase,'RISK');assert.equal(shot01View(shot01HandoffFrame(c,1169),c,1169).phase,'HANDOFF');assert.deepEqual(shot01View(1168,c,1169).bodyIds,['phone','intent','agent']);});

test('V4 signal heads and trails use exact physical route and never leak before or after their cue',()=>{for(const r of Object.values(ROUTES)){const pts=resolvePortRoute(WORLD_PORTS,r);assert.deepEqual(shot01SignalSamples(pts,9,10,40),[]);assert.deepEqual(shot01SignalSamples(pts,41,10,40),[]);assert.deepEqual(shot01SignalSamples(pts,10,10,40)[0].position,pts[0]);assert.deepEqual(shot01SignalSamples(pts,40,10,40)[0].position,pts.at(-1));for(let f=10;f<=40;f++){const a=shot01SignalSamples(pts,f,10,40);assert.equal(a.filter(x=>x.head).length,1);assert.deepEqual(a[0].position,sampleRoute(pts,(f-10)/30).position);assert.ok(a.every(x=>x.opacity>0&&x.opacity<=1&&x.scale>0&&x.scale<=1));for(const trail of a.slice(1))assert.deepEqual(trail.position,sampleRoute(pts,trail.progress).position);}}});
test('V4 reuses the actual EP001 iPhone shell structure without modifying locked source; no projected intent text',()=>{const old=readFileSync(new URL('./src/components/architectural-thinking/ATVisualPrimitives.tsx',import.meta.url),'utf8'),phone=readFileSync(new URL('./src/episodes/ep006/Shot01IPhone.tsx',import.meta.url),'utf8'),scene=readFileSync(new URL('./src/episodes/ep006/Shot01GeneratedScene.tsx',import.meta.url),'utf8'),world=readFileSync(new URL('./src/episodes/ep006/EP006LivingWorld.tsx',import.meta.url),'utf8');for(const snippet of ["borderRadius:70","left:-6,top:147,width:6,height:66","right:-6,top:202,width:6,height:142","width:116,height:34","linear-gradient(145deg,#DCE8F2 0%,#7893AA 9%,#1B2A39 24%"]){assert.ok(old.includes(snippet));assert.ok(phone.includes(snippet));}assert.ok(scene.includes('<EP001IPhoneShell'));assert.ok(!scene.includes('face(camera,[NODES[1]'));assert.ok(!world.includes('ATPortRouteV1'));assert.ok(!world.includes('ATTrafficPathV3'));assert.ok(phone.includes('ep006airBody'));assert.ok(phone.includes('ep006spark'));});

test('V5 structured record follows spoken fields and immutable amount; model never invents a real booking or policy result',()=>{
 for(let f=0;f<duration;f++){const a=shot01DecisionModel(f,cue);assert.equal(a.limitMinorUnits,50000);assert.equal(a.policyOutcome,null);assert.equal(a.paymentExecuted,false);assert.equal(a.bookingExecuted,false);assert.equal(a.arrived,f>=cue.close);for(const field of a.fields)assert.equal(field.revealed,f>=cue[field.cue]);if(f<cue.confirm)assert.equal(a.stage,'WAIT');else if(f<cue.close)assert.equal(a.stage,'RECEIVE');}
 assert.equal(shot01DecisionModel(cue.higherPrice,cue).offeredMinorUnits,60000);
 assert.equal(shot01DecisionModel(cue.followMoney,cue).offeredMinorUnits,null);
 const stages=Array.from({length:cue.higherQuestion-cue.close},(_,i)=>shot01DecisionModel(cue.close+i,cue).stage);
 assert.deepEqual([...new Set(stages)],['PLAN','SEARCH','COMPARE','EVALUATE']);
});
test('V5 request bridge has exact endpoints, monotonic x and no excursions beyond the reserved gap',()=>{
 const curve=shot01ExtractionCurve([720,610],[1098,390]);assert.deepEqual(shot01BezierPoint(curve,0),[720,610]);assert.deepEqual(shot01BezierPoint(curve,1),[1098,390]);let prev=720;for(let i=1;i<=100;i++){const [x,y]=shot01BezierPoint(curve,i/100);assert.ok(x>=prev&&x<=1098&&y>=390&&y<=610);prev=x;}
});
test('V5 screen displays have their own bounded recessed surfaces, no arbitrary projected text or random blink state',()=>{
 const scene=readFileSync(new URL('./src/episodes/ep006/Shot01GeneratedScene.tsx',import.meta.url),'utf8'),world=readFileSync(new URL('./src/episodes/ep006/EP006LivingWorld.tsx',import.meta.url),'utf8');
 for(const name of ['ExtractionBridge','IntentRecord','AgentDecisionDisplay','CONTROL MUST VERIFY'])assert.ok(scene.includes(name));
 assert.ok(!world.includes('Math.floor(phase/8)+i'));assert.ok(!world.includes("v.phase==='REQUEST'||v.phase==='TRANSFER'"));assert.ok(scene.includes('No payment or policy result shown.'));
});
