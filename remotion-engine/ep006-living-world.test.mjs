import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {resolvePortRoute,sampleRoute} from './src/components/architectural-thinking/ATPremiumBehaviorV1.mjs';
import {ZONES,NODES,WORLD_PORTS,ROUTES,PURCHASE_INTENT,SHOT01_ANCHORS,validateShot01Clock,shot01State,shot01CameraPose} from './src/components/architectural-thinking/EP006LivingWorldModel.mjs';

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
 for(let f=0;f<duration;f++){const a=shot01CameraPose(f,cue,duration);assert.ok(a.position.every(Number.isFinite));assert.ok(a.target.every(Number.isFinite));assert.ok(a.zoom>=125&&a.zoom<=190);assert.deepEqual(a,shot01CameraPose(f,cue,duration));}
});
