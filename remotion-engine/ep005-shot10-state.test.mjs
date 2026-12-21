import test from 'node:test';
import assert from 'node:assert/strict';
import {PREVIEW,shot10State,validateShot10,PREDECESSOR_SOURCE} from './src/episodes/ep005/Shot10State.ts';
import {shot09State} from './src/episodes/ep005/Shot09State.ts';
test('exact inherited state, camera and viable destination at frame zero',()=>{
 const old=shot09State(PREVIEW.previousProps.durationInFrames-1,PREVIEW.previousProps),s=shot10State(0,PREVIEW);
 assert.deepEqual(s.prior,old);assert.deepEqual(s.pose,old.pose);assert.equal(s.transition,0);assert.deepEqual(old.eligible,[false,false,true]);validateShot10(PREVIEW);
});
test('production rejects preview and missing actual predecessor image',()=>{
 assert.throws(()=>validateShot10(PREVIEW,true));assert.throws(()=>validateShot10({...PREVIEW,previewOnly:false,previousSourceCommit:PREDECESSOR_SOURCE},true));
});
