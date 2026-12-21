import test from 'node:test';
import assert from 'node:assert/strict';
import {PREVIEW,shot07State} from './src/episodes/ep005/Shot07State.ts';
import {SOURCE_SHA} from './src/episodes/ep005/Shot03State.ts';
import {SHOT08_PREDECESSOR,lockedShot07End,inheritedFrameImage} from './src/episodes/ep005/Shot08Continuity.ts';

const L=SHOT08_PREDECESSOR;
const fixture={
 previousRenderId:L.renderId,previousSourceCommit:L.sourceCommit,previousFrameCount:L.frames,
 previousLastEncodedFrame:L.lastFrame,previousVideoSha256:'a'.repeat(64),
 previousLastFrameDataUri:'data:image/png;base64,AAAA',
 previousProps:{...PREVIEW,durationInFrames:1730,previewOnly:false,directorCpuApproved:true,
  sourceSha256:SOURCE_SHA,expectedSourceCommit:L.sourceCommit,voiceTakeId:'test-fixture',
  cueFrames:{SHOT07_B01:2,SHOT07_B02:226,SHOT07_B03:427,SHOT07_B04:569,SHOT07_B05:896,SHOT07_B06:1183,SHOT07_B07:1396,SHOT07_B08:1584},
  termStartFrame:427,manifestStartFrame:617,percentFrame:139,dropFrame:192,verifiedStartFrame:1078}
};

test('SHOT08 exact locked predecessor metadata and inherited final world',()=>{
 assert.equal(L.renderId,'c53ac399-d60b-4a1c-aa2e-429c06fd6688');
 assert.equal(L.lastFrame,1729);assert.equal(L.frames,1730);
 const s=lockedShot07End(fixture);
 assert.deepEqual(s,shot07State(1729,fixture.previousProps));
 assert.equal(s.verified,200);assert.equal(s.remaining,0);assert.equal(s.traceTravel,1);
 assert.equal(s.replayOnly,true);assert.equal(s.outage,false);
});

test('reject wrong render version, source, frame count, hash shape or unapproved prior input',()=>{
 for(const bad of [{previousRenderId:'f9c5850d-ee47-4967-9cca-cbb5693646dd'},{previousSourceCommit:'a53edddb94842aabd3a9d4c4cf2ea9d95dbf2972'},{previousFrameCount:1728},{previousLastEncodedFrame:1728},{previousVideoSha256:'unknown'},{previousLastFrameDataUri:'data:image/jpeg;base64,AAAA'}]){
  assert.throws(()=>lockedShot07End({...fixture,...bad}),/SHOT08_EXACT_DIRECTOR_LOCKED/);
 }
 assert.throws(()=>lockedShot07End({...fixture,previousProps:{...fixture.previousProps,previewOnly:true}}),/SHOT08_EXACT_DIRECTOR_LOCKED/);
});

test('encoded predecessor image only appears at frame zero, never a frozen overlay',()=>{
 assert.equal(inheritedFrameImage(0,fixture),fixture.previousLastFrameDataUri);
 for(let f=1;f<120;f++)assert.equal(inheritedFrameImage(f,fixture),null);
 assert.throws(()=>inheritedFrameImage(-1,fixture));
});
