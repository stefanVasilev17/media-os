import test from 'node:test';
import assert from 'node:assert/strict';
import {premiumMotion,recoveryStages,readerActivation,TOY_RSA,physicalLayout} from './src/episodes/ep0072/premiumMotion.ts';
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
 assert.ok(at(490).rsa>0&&at(490).result>0);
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
 const c=[0,1,2,3,4,5,6,927];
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
