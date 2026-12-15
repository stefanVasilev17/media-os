import test from 'node:test';
import assert from 'node:assert/strict';
import {premiumMotion} from './src/episodes/ep0072/premiumMotion.ts';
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
