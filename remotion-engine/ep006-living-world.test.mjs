import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {OrthographicCamera,Vector3} from 'three';
import {checkProjectedBounds,checkLabelClearance,resolvePortRoute,sampleRoute} from './src/components/architectural-thinking/ATPremiumBehaviorV1.mjs';
import {ZONES,NODES,CONTROL_BOUNDARY,SHOT01_BODIES,WORLD_PORTS,ROUTES,PURCHASE_INTENT,SHOT01_ANCHORS,validateShot01Clock,shot01State,shot01CameraPose,shot01FieldTransits,shot01AgentCloseup} from './src/components/architectural-thinking/EP006LivingWorldModel.mjs';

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
 for(let f=0;f<duration;f++){const a=shot01CameraPose(f,cue,duration);assert.ok(a.position.every(Number.isFinite));assert.ok(a.target.every(Number.isFinite));assert.ok(a.zoom>=109&&a.zoom<=185);assert.deepEqual(a,shot01CameraPose(f,cue,duration));}
});

test('all 1169 frames stay inside projected safe area (fixture subcues, not production alignment)',()=>{
 const clock={open:14,intent:175,destination:230,departure:250,budget:310,fees:370,booking:410,confirm:499,close:566,higherQuestion:822,higherPrice:918,limitQuestion:965,followMoney:1082};
 const W=1920,H=1080;
 const overlap=(a,b)=>a.left<b.right&&a.right>b.left&&a.top<b.bottom&&a.bottom>b.top;
 for(let f=0;f<1169;f++){
  const pose=shot01CameraPose(f,clock,1169),s=shot01State(f,clock,1169);
  const camera=new OrthographicCamera(-W/2,W/2,H/2,-H/2,.1,100);
  camera.position.set(...pose.position);camera.zoom=pose.zoom;camera.lookAt(...pose.target);camera.updateProjectionMatrix();camera.updateMatrixWorld();
  const box=(id,p,size)=>{const points=[];for(const x of [-1,1])for(const y of [-1,1])for(const z of [-1,1]){
    const v=new Vector3(p[0]+x*size[0]/2,p[1]+y*size[1]/2,p[2]+z*size[2]/2).project(camera);points.push([(v.x+1)*W/2,(1-v.y)*H/2]);}
    return {id,left:Math.min(...points.map(p=>p[0])),right:Math.max(...points.map(p=>p[0])),top:Math.min(...points.map(p=>p[1])),bottom:Math.max(...points.map(p=>p[1]))};};
  const phone=box('phone',NODES[0].position,SHOT01_BODIES.phone),intent=box('intent',NODES[1].position,SHOT01_BODIES.intent),agent=box('agent',NODES[2].position,SHOT01_BODIES.agent),boundary=box('boundary',CONTROL_BOUNDARY.position,SHOT01_BODIES.boundary);
  const label=(b,w,below=false)=>({id:b.id+'-label',ownerId:b.id,left:(b.left+b.right-w)/2,right:(b.left+b.right+w)/2,top:below?b.bottom+8:b.top-44,bottom:below?b.bottom+44:b.top-8});
  const closeup=shot01AgentCloseup(f,clock);
  const bodies=[...(closeup?[]:[phone]),...(s.intentVisible?[intent]:[]),...(s.agentVisible?[agent]:[]),...(s.boundaryVisible?[boundary]:[])];
  const labels=[...(s.phoneState==='CLOSED'&&!closeup?[label(phone,210)]:[]),...(s.intentVisible?[label(intent,250)]:[]),...(s.agentVisible?[label(agent,200)]:[]),...(s.boundaryVisible?[label(boundary,210,true)]:[]),...(s.higherOfferVisible?[{id:'comparison',left:500,right:1580,top:70,bottom:245}]:[]),...(f<clock.intent?[{id:'hero',left:1010,right:1810,top:220,bottom:760}]:[]),...(closeup?[{id:'focus-caption',left:200,right:1720,top:962,bottom:1010}]:[])];
  assert.ok(checkProjectedBounds([...bodies,...labels],W,H,24).fits,'bounds frame '+f);
  assert.ok(checkLabelClearance(labels,bodies).clear,'clearance frame '+f);
  bodies.forEach((b,i)=>bodies.slice(i+1).forEach(a=>assert.ok(!overlap(a,b),'body overlap frame '+f)));
 }
});

test('each extracted field travels on the exact shared route at its actual spoken cue, never after confirmation',()=>{const fields=shot01FieldTransits(cue);assert.equal(fields.length,6);assert.deepEqual(fields.map(t=>t.startFrame),[cue.intent,cue.destination,cue.departure,cue.budget,cue.fees,cue.booking]);for(const token of fields){assert.ok(token.endFrame<=cue.confirm);assert.ok(token.endFrame>token.startFrame);}});

test('agent close-up is a bounded matched view after phone lock, not a separate topology',()=>{const c={open:14,intent:175,destination:230,departure:250,budget:310,fees:370,booking:410,confirm:499,close:566,higherQuestion:822,higherPrice:918,limitQuestion:965,followMoney:1082};assert.equal(shot01AgentCloseup(c.close+23,c),false);assert.equal(shot01AgentCloseup(c.close+24,c),true);assert.ok(shot01CameraPose(c.close+24,c,1169).zoom>=170);assert.equal(shot01AgentCloseup(c.higherQuestion-36,c),false);assert.equal(shot01State(c.close+24,c,1169).agentProcessing,true);assert.equal(shot01State(c.close+24,c,1169).intent.maxMinorUnits,50000);assert.equal(shot01AgentCloseup(1168,c),false);});
