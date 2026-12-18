import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readReviewScene} from './src/cinematic-agent/contract.ts';
import {compileMotionScene} from './src/cinematic-motion/timeline.ts';
const path=process.env.PHASE4_SCENE_PLAN||'test-fixtures/cinematic-agent-scene.json';
const plan=JSON.parse(readFileSync(path,'utf8'));
const digest=p=>createHash('sha256').update(p.compositionPayloadJson).digest('hex');
test('Java preflight and batch output is exactly consumed by native timeline',()=>{
 assert.equal(digest(plan),plan.compositionSha256);
 const spec=readReviewScene(plan),compiled=compileMotionScene(spec);
 assert.equal(compiled.durationInFrames,240);
 assert.equal(spec.nodes.length,2);assert.equal(spec.links.length,1);
 for(const cue of spec.cues) {
  const events=spec.events.filter(e=>e.cueId===cue.id);
  for(const event of events)if(event.preset==='request-travel@1'||event.preset==='response-return@1'){
   const middle=Math.floor((cue.startFrame+cue.endFrame)/2);
   const state=compiled.evaluate(middle);
   assert.equal(state.flows.length,1);assert.equal(state.flows[0].preset,event.preset);
   assert.equal(compiled.evaluate(cue.endFrame).flows.length,0);
  }
 }
 assert.deepEqual(compiled.evaluate(101),compiled.evaluate(101));
});
test('tampered payload, dispatch, release, blocked plans and take duration fail closed',()=>{
 for(const patch of [{providerDispatchEnabled:true},{productionReleaseAllowed:true},{status:'BLOCKED_NO_COMPOSITION'},{compositionPayloadJson:'[]'}])
  assert.throws(()=>readReviewScene({...plan,...patch}));
 const altered=structuredClone(plan);altered.sceneSpec.nodes[0].assetId='enterprise-server@3';
 assert.throws(()=>readReviewScene(altered),/PLAN_PAYLOAD_MISMATCH/);
 const duration=structuredClone(plan);duration.binding.measuredAudioSeconds='1.0';duration.compositionPayloadJson=JSON.stringify([duration.binding,duration.reuse,duration.sceneSpec]);
 assert.throws(()=>readReviewScene(duration),/MEASURED_AUDIO_DURATION_MISMATCH/);
});
test('native compiler rejects invalid explicit flow port even when payload is internally consistent',()=>{
 const altered=structuredClone(plan);altered.sceneSpec.links[0].from.port='out-3';
 altered.compositionPayloadJson=JSON.stringify([altered.binding,altered.reuse,altered.sceneSpec]);
 assert.throws(()=>readReviewScene(altered),/UNKNOWN_OR_UNSUPPORTED_PORT/);
});
